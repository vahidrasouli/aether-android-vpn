//go:build linux

package internet

import (
	"bytes"
	"context"
	"errors"
	"io"
	"net"
	"runtime"
	"sync"
	"sync/atomic"
	"testing"
	"time"

	"golang.org/x/sys/unix"
)
func TestDpiEvasionDecoyVerdictFinRule(t *testing.T) {
	att := &decoyAttempt{
		decoyLen:    100,
		hasBaseline: true,
		base: tcpBaseline{
			bytesAcked:    10,
			bytesRetrans:  0,
			totalRetrans:  0,
			bytesReceived: 50,
		},
	}
	// During closing state (BPF_TCP_CLOSE), Bytes_acked == base + decoyLen is NOT enough (1-byte FIN rule).
	infoNoFin := &unix.TCPInfo{State: bpfTcpClose, Bytes_acked: 110, Bytes_received: 50}
	if reached, answered, terminal := decoyVerdict(infoNoFin, att, false, true); reached || answered || !terminal {
		t.Fatalf("expected 1-byte FIN rule to reject acked=110 on close, got reached=%t answered=%t terminal=%t", reached, answered, terminal)
	}
	infoWithFin := &unix.TCPInfo{State: bpfTcpCloseWait, Bytes_acked: 111, Bytes_received: 50}
	if reached, _, terminal := decoyVerdict(infoWithFin, att, false, true); !reached || !terminal {
		t.Fatalf("expected 1-byte FIN rule to accept acked=111 on close_wait, got reached=%t terminal=%t", reached, terminal)
	}
	infoEst := &unix.TCPInfo{State: bpfTcpEstablished, Bytes_acked: 110, Bytes_received: 60}
	if reached, answered, terminal := decoyVerdict(infoEst, att, false, false); !reached || !answered || terminal {
		t.Fatalf("expected established acked=110 received=60 -> reached=true answered=true terminal=false, got %t %t %t", reached, answered, terminal)
	}
}

type fakeFastPathConn struct {
	net.Conn
	readCount  atomic.Int32
	writeCount atomic.Int32
	readBuf    []byte
}

func (f *fakeFastPathConn) Read(p []byte) (int, error) {
	f.readCount.Add(1)
	n := copy(p, f.readBuf)
	return n, nil
}

func (f *fakeFastPathConn) Write(p []byte) (int, error) {
	f.writeCount.Add(1)
	return len(p), nil
}

func (f *fakeFastPathConn) Close() error { return nil }

func (f *fakeFastPathConn) RemoteAddr() net.Addr {
	return &net.TCPAddr{IP: net.ParseIP("172.64.155.209"), Port: 443}
}

func TestDpiEvasionPostHandshakeFastPath(t *testing.T) {
	// Case 1: phase == 2 with active attempt flips fastPath once Read completes ServerHello/data check.
	base := &fakeFastPathConn{readBuf: []byte{0x17, 0x03, 0x03, 0x00, 0x01}} // non-handshake record
	c := &decoySniConn{
		Conn: base,
	}
	c.phase.Store(1)
	c.attempt.Store(&decoyAttempt{
		host:     "172.64.155.209:443",
		drop:     "ttl",
		ttl:      10,
		decoySid: []byte{1, 2, 3, 4},
	})

	if c.fastPath.Load() {
		t.Fatalf("expected fastPath false before phase==2")
	}
	// First Read sets answered/verdictDone/respChecked, still phase==1 so fastPath remains false.
	buf := make([]byte, 32)
	if _, err := c.Read(buf); err != nil {
		t.Fatalf("unexpected read error: %v", err)
	}
	if !c.respChecked.Load() || !c.verdictDone.Load() {
		t.Fatalf("expected respChecked and verdictDone after non-handshake Read")
	}
	if c.fastPath.Load() {
		t.Fatalf("expected fastPath false while phase==1")
	}

	// Non-CCS Write advances phase 1 -> 2 and activates fastPath.
	if n, err := c.Write([]byte("app-data")); err != nil || n != len("app-data") {
		t.Fatalf("unexpected write result: n=%d err=%v", n, err)
	}
	if c.phase.Load() != 2 || !c.fastPath.Load() {
		t.Fatalf("expected phase==2 and fastPath==true, got phase=%d fastPath=%t", c.phase.Load(), c.fastPath.Load())
	}

	// Subsequent Read/Write bypass inspection and forward directly to underlying conn.
	beforeR, beforeW := base.readCount.Load(), base.writeCount.Load()
	if _, err := c.Read(buf); err != nil {
		t.Fatalf("unexpected fast-path read error: %v", err)
	}
	if _, err := c.Write([]byte("more-data")); err != nil {
		t.Fatalf("unexpected fast-path write error: %v", err)
	}
	if base.readCount.Load() != beforeR+1 || base.writeCount.Load() != beforeW+1 {
		t.Fatalf("expected direct forwarding on fast path")
	}

	// Case 2: phase == 2 with no attempt (e.g. fallback) enables fastPath on Write.
	base2 := &fakeFastPathConn{}
	c2 := &decoySniConn{Conn: base2}
	c2.phase.Store(1)
	if _, err := c2.Write([]byte("plain")); err != nil {
		t.Fatalf("unexpected write error: %v", err)
	}
	if !c2.fastPath.Load() {
		t.Fatalf("expected fastPath true after phase==2 with nil attempt")
	}

	// Case 3: Close sets fastPath and stops verdictTimer.
	base3 := &fakeFastPathConn{}
	c3 := &decoySniConn{Conn: base3}
	c3.verdictTimer.Store(time.AfterFunc(10*time.Second, func() {}))
	if err := c3.Close(); err != nil {
		t.Fatalf("unexpected close error: %v", err)
	}
	if !c3.fastPath.Load() {
		t.Fatalf("expected fastPath true after Close")
	}
	if c3.verdictTimer.Load() != nil {
		t.Fatalf("expected verdictTimer cleared after Close")
	}
}

func TestDpiEvasionWatchDecoyAfterFunc(t *testing.T) {
	// Case 1: Timeout fires verdictTimer and resolves verdictDone.
	c1 := &decoySniConn{Conn: &fakeFastPathConn{}}
	att1 := &decoyAttempt{
		host:        "203.0.113.10:443",
		sni:         "example.com",
		drop:        "ttl",
		ttl:         10,
		decoyLen:    100,
		hasBaseline: true,
		base:        tcpBaseline{bytesAcked: 10},
	}
	c1.attempt.Store(att1)
	c1.watchDecoyAfter(nil, att1, 15*time.Millisecond, func() *unix.TCPInfo {
		return &unix.TCPInfo{State: bpfTcpEstablished, Bytes_acked: 110}
	})
	if c1.verdictTimer.Load() == nil {
		t.Fatalf("expected verdictTimer to be scheduled")
	}
	deadline := time.Now().Add(500 * time.Millisecond)
	for !c1.verdictDone.Load() && time.Now().Before(deadline) {
		time.Sleep(5 * time.Millisecond)
	}
	if !c1.verdictDone.Load() {
		t.Fatalf("expected verdictDone true after AfterFunc timeout")
	}
	if !c1.reached.Load() {
		t.Fatalf("expected reached true when Bytes_acked >= base+decoyLen")
	}
	if c1.verdictTimer.Load() != nil {
		t.Fatalf("expected verdictTimer cleared after firing")
	}

	// Case 2: Read() stops pending verdictTimer immediately and resolves verdictDone.
	c2 := &decoySniConn{Conn: &fakeFastPathConn{readBuf: []byte("ok")}}
	att2 := &decoyAttempt{
		host:        "203.0.113.11:443",
		sni:         "example.com",
		drop:        "ttl",
		ttl:         10,
		decoyLen:    100,
		hasBaseline: true,
	}
	c2.attempt.Store(att2)
	c2.watchDecoyAfter(nil, att2, 10*time.Second, func() *unix.TCPInfo {
		t.Errorf("timer callback should not fire after Read resolves verdict")
		return nil
	})
	if c2.verdictTimer.Load() == nil {
		t.Fatalf("expected verdictTimer armed before Read")
	}
	buf := make([]byte, 32)
	if _, err := c2.Read(buf); err != nil {
		t.Fatalf("unexpected Read error: %v", err)
	}
	if !c2.verdictDone.Load() || c2.verdictTimer.Load() != nil {
		t.Fatalf("expected Read to resolve verdictDone and stop verdictTimer")
	}

	// Case 3: Close() stops timer and evaluates FIN rule (Bytes_acked >= base+decoyLen+1).
	c3 := &decoySniConn{Conn: &fakeFastPathConn{}}
	att3 := &decoyAttempt{
		host:        "203.0.113.12:443",
		sni:         "example.com",
		drop:        "ttl",
		ttl:         10,
		decoyLen:    50,
		hasBaseline: true,
		base:        tcpBaseline{bytesAcked: 20},
	}
	c3.attempt.Store(att3)
	c3.closing.Store(&unix.TCPInfo{State: bpfTcpCloseWait, Bytes_acked: 71})
	c3.watchDecoyAfter(nil, att3, 10*time.Second, nil)
	if err := c3.Close(); err != nil {
		t.Fatalf("unexpected Close error: %v", err)
	}
	if c3.verdictTimer.Load() != nil {
		t.Fatalf("expected Close to stop verdictTimer")
	}
	if !c3.verdictDone.Load() || !c3.reached.Load() {
		t.Fatalf("expected Close FIN rule to mark verdictDone and reached")
	}
}

func TestDpiEvasionReadDoesNotCallWorkedOnDecoyServerHello(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "198.51.100.77"
	decoySid := []byte{1, 2, 3, 4}
	realSid := []byte{9, 8, 7, 6}

	// Case 1: Echoed decoy session ID marks reached and must NOT call worked().
	dpiEvasionDropCache.failedWithCaps(host, "ttl", false, false, false)
	c1 := &decoySniConn{Conn: &fakeFastPathConn{readBuf: buildTestServerHello(decoySid)}}
	c1.attempt.Store(&decoyAttempt{
		host:     host,
		sni:      "example.com",
		drop:     "ttl",
		ttl:      10,
		decoySid: decoySid,
		realSid:  realSid,
		sentAt:   time.Now(),
	})
	buf := make([]byte, 128)
	if _, err := c1.Read(buf); err != nil {
		t.Fatalf("unexpected Read error: %v", err)
	}
	if !c1.reached.Load() || !c1.verdictDone.Load() {
		t.Fatalf("expected decoy ServerHello to set reached=true and verdictDone=true, got reached=%t verdictDone=%t",
			c1.reached.Load(), c1.verdictDone.Load())
	}
	dpiEvasionDropCache.mu.Lock()
	e := dpiEvasionDropCache.entries[host]
	badAfterDecoy, ttlFailsAfterDecoy, reachedAfterDecoy := e.bad, e.ttlFails, e.reachedCount
	dpiEvasionDropCache.mu.Unlock()
	if badAfterDecoy != 1 || ttlFailsAfterDecoy != 1 || reachedAfterDecoy != 1 {
		t.Fatalf("worked() must not clear counters on decoy ServerHello: bad=%d ttlFails=%d reached=%d",
			badAfterDecoy, ttlFailsAfterDecoy, reachedAfterDecoy)
	}

	// Case 2: sidLen == 0 after a swap decoy with empty decoySid is treated as decoy-reached.
	host2 := "198.51.100.78"
	dpiEvasionDropCache.failedWithCaps(host2, "ttl", false, false, false)
	c2 := &decoySniConn{Conn: &fakeFastPathConn{readBuf: buildTestServerHello(nil)}}
	c2.attempt.Store(&decoyAttempt{
		host:     host2,
		sni:      "example.com",
		drop:     "ttl",
		ttl:      10,
		decoySid: nil,
		realSid:  realSid,
		sentAt:   time.Now(),
	})
	if _, err := c2.Read(buf); err != nil {
		t.Fatalf("unexpected Read error: %v", err)
	}
	if !c2.reached.Load() || !c2.verdictDone.Load() {
		t.Fatalf("expected sidLen==0 decoy ServerHello to set reached=true and verdictDone=true")
	}
	dpiEvasionDropCache.mu.Lock()
	e2 := dpiEvasionDropCache.entries[host2]
	bad2, ttlFails2, reached2 := e2.bad, e2.ttlFails, e2.reachedCount
	dpiEvasionDropCache.mu.Unlock()
	if bad2 != 1 || ttlFails2 != 1 || reached2 != 1 {
		t.Fatalf("worked() must not clear counters on sidLen==0 decoy ServerHello: bad=%d ttlFails=%d reached=%d",
			bad2, ttlFails2, reached2)
	}

	// Case 3: Matching real session ID does NOT call worked() on the bare ServerHello alone,
	// and calls worked() once subsequent non-EOF handshake progress arrives.
	host3 := "198.51.100.79"
	dpiEvasionDropCache.failedWithCaps(host3, "ttl", false, false, false)
	c3 := &decoySniConn{Conn: &fakeFastPathConn{readBuf: buildTestServerHello(realSid)}}
	c3.attempt.Store(&decoyAttempt{
		host:     host3,
		sni:      "example.com",
		drop:     "ttl",
		ttl:      10,
		decoySid: decoySid,
		realSid:  realSid,
		sentAt:   time.Now(),
	})
	if _, err := c3.Read(buf); err != nil {
		t.Fatalf("unexpected Read error: %v", err)
	}
	if c3.reached.Load() || c3.verdictDone.Load() || c3.handshakeConfirmed.Load() {
		t.Fatalf("bare real ServerHello must not confirm handshake or finalize verdict: reached=%t verdictDone=%t confirmed=%t",
			c3.reached.Load(), c3.verdictDone.Load(), c3.handshakeConfirmed.Load())
	}
	dpiEvasionDropCache.mu.Lock()
	e3Bare := dpiEvasionDropCache.entries[host3]
	bad3Bare, ttlFails3Bare, verified3Bare := e3Bare.bad, e3Bare.ttlFails, e3Bare.ttlVerified
	dpiEvasionDropCache.mu.Unlock()
	if bad3Bare != 1 || ttlFails3Bare != 1 || verified3Bare {
		t.Fatalf("bare ServerHello must not clear counters or latch ttlVerified: bad=%d ttlFails=%d verified=%t",
			bad3Bare, ttlFails3Bare, verified3Bare)
	}
	// Second small non-EOF read confirms handshake progress and stops verdict timer,
	// but must NOT call worked() before sustained progress.
	if _, err := c3.Read(buf); err != nil {
		t.Fatalf("unexpected second Read error: %v", err)
	}
	if c3.reached.Load() || !c3.verdictDone.Load() || !c3.handshakeConfirmed.Load() {
		t.Fatalf("expected post-ServerHello read to confirm handshake and set verdictDone=true")
	}
	dpiEvasionDropCache.mu.Lock()
	e3Mid := dpiEvasionDropCache.entries[host3]
	bad3Mid, ttlFails3Mid, verified3Mid := e3Mid.bad, e3Mid.ttlFails, e3Mid.ttlVerified
	dpiEvasionDropCache.mu.Unlock()
	if bad3Mid != 1 || ttlFails3Mid != 1 || verified3Mid {
		t.Fatalf("small post-ServerHello read must not call worked() before sustained progress: bad=%d ttlFails=%d verified=%t",
			bad3Mid, ttlFails3Mid, verified3Mid)
	}
	// Handshake-flight-sized RX alone (without TX >= dpiEvasionConfirmedMinTxBytes) must not call worked().
	bigBuf := make([]byte, dpiEvasionConfirmedMinRxBytes)
	c3.Conn = &fakeReadConn{data: bigBuf}
	c3.txBytes.Store(dpiEvasionConfirmedMinTxBytes)
	if _, err := c3.Read(bigBuf); err != nil {
		t.Fatalf("unexpected sustained Read error: %v", err)
	}
	c3.stopVerdictTimer()
	dpiEvasionDropCache.mu.Lock()
	e3 := dpiEvasionDropCache.entries[host3]
	bad3, ttlFails3, verified3 := e3.bad, e3.ttlFails, e3.ttlVerified
	dpiEvasionDropCache.mu.Unlock()
	if bad3 != 0 || ttlFails3 != 0 || !verified3 {
		t.Fatalf("expected worked() to clear counters and verify TTL after sustained progress: bad=%d ttlFails=%d verified=%t",
			bad3, ttlFails3, verified3)
	}
}

type seqReadConn struct {
	net.Conn
	reads []struct {
		data []byte
		err  error
	}
	idx int
}

func (s *seqReadConn) Read(p []byte) (int, error) {
	if s.idx >= len(s.reads) {
		return 0, io.EOF
	}
	r := s.reads[s.idx]
	s.idx++
	n := copy(p, r.data)
	return n, r.err
}

func (s *seqReadConn) Write(p []byte) (int, error) { return len(p), nil }
func (s *seqReadConn) Close() error                { return nil }

func TestDpiEvasionBareServerHelloThenEOFDoesNotVerify(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	host := "172.64.155.209"
	decoySid := []byte{1, 2, 3, 4}
	realSid := []byte{9, 8, 7, 6}

	// Simulate prior EOF failure on ttl=11.
	dpiEvasionDropCache.recordEOFForSNI(host, "chatgpt.com", 11)
	dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)

	c := &decoySniConn{
		Conn: &seqReadConn{
			reads: []struct {
				data []byte
				err  error
			}{
				{data: buildTestServerHello(realSid), err: nil},
				{data: nil, err: io.EOF},
			},
		},
		allowFallback: true,
	}
	c.attempt.Store(&decoyAttempt{
		host:     host,
		sni:      "chatgpt.com",
		drop:     "ttl",
		ttl:      11,
		decoySid: decoySid,
		realSid:  realSid,
		sentAt:   time.Now(),
	})

	buf := make([]byte, 256)
	if _, err := c.Read(buf); err != nil {
		t.Fatalf("unexpected error on bare ServerHello read: %v", err)
	}
	if _, err := c.Read(buf); !errors.Is(err, io.EOF) {
		t.Fatalf("expected EOF on second read, got %v", err)
	}
	if c.handshakeConfirmed.Load() {
		t.Fatalf("expected handshakeConfirmed=false after bare ServerHello + EOF")
	}
	if !c.sslFailLogged.Load() {
		t.Fatalf("expected emitSSLFail to run on post-ServerHello EOF before handshake confirmed")
	}

	dpiEvasionDropCache.mu.RLock()
	e := dpiEvasionDropCache.entries[host]
	verified, eofFails, ttlFails := e.ttlVerified, e.eofFails, e.ttlFails
	dpiEvasionDropCache.mu.RUnlock()
	if verified {
		t.Fatalf("bare ServerHello + EOF must NOT latch ttlVerified=true")
	}
	if eofFails == 0 || ttlFails == 0 {
		t.Fatalf("bare ServerHello + EOF must NOT reset eofFails/ttlFails: eofFails=%d ttlFails=%d", eofFails, ttlFails)
	}
}

func TestDecoySniConnCloseAfterUnverifiedReplyEmitsSSLFailAndFallback(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	host := "198.51.100.42"
	dpiEvasionDropCache.recordMeasuredForSNICapped(host, "chatgpt.com", 13, 10)
	beforeFail := statSslFail.Value()

	serverConn, clientConn := net.Pipe()
	defer serverConn.Close()
	c := &decoySniConn{
		Conn:          clientConn,
		host:          host,
		sni:           "chatgpt.com",
		ttl:           10,
		cfgTtl:        10,
		drop:          "ttl",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	c.answered.Store(true)
	c.rxBytes.Store(7)
	c.attempt.Store(&decoyAttempt{
		host: host,
		sni:  "chatgpt.com",
		drop: "ttl",
		ttl:  10,
		hops: 13,
	})

	_ = c.Close()

	if !c.sslFailLogged.Load() {
		t.Fatalf("expected Close() on unverified answered connection to log ssl-fail")
	}
	if statSslFail.Value() <= beforeFail {
		t.Fatalf("expected statSslFail to increment after Close() on unverified answered connection")
	}
}

func TestDpiEvasionConcurrentReadWriteCloseRaceFree(t *testing.T) {
	srv, cli := net.Pipe()
	defer srv.Close()

	c := &decoySniConn{
		Conn:     cli,
		host:     "1.2.3.4",
		sni:      "chatgpt.com",
		drop:     "ttl",
		ttl:      10,
		cfgTtl:   10,
		connID:   42,
		openedAt: time.Now(),
	}
	c.phase.Store(2)
	c.fastPath.Store(true)
	c.attempt.Store(&decoyAttempt{
		host:    "1.2.3.4",
		sni:     "chatgpt.com",
		realSni: "example.com",
		drop:    "ttl",
		ttl:     10,
		hops:    12,
		sentAt:  time.Now(),
	})

	var wg sync.WaitGroup
	wg.Add(4)
	go func() {
		defer wg.Done()
		buf := make([]byte, 32)
		for i := 0; i < 20; i++ {
			_, _ = c.Read(buf)
		}
	}()
	go func() {
		defer wg.Done()
		for i := 0; i < 20; i++ {
			_, _ = c.Write([]byte("ping"))
		}
	}()
	go func() {
		defer wg.Done()
		for i := 0; i < 20; i++ {
			_ = c.SetWriteDeadline(time.Now().Add(10 * time.Millisecond))
			_ = c.SetDeadline(time.Now().Add(20 * time.Millisecond))
			c.emitConnTrace("race_test", "none")
		}
	}()
	go func() {
		defer wg.Done()
		time.Sleep(2 * time.Millisecond)
		_ = c.Close()
	}()
	// Drain server side briefly so pipe writes don't deadlock.
	go func() {
		buf := make([]byte, 64)
		for {
			if _, err := srv.Read(buf); err != nil {
				return
			}
		}
	}()
	wg.Wait()
}

type fakeReadConn struct {
	net.Conn
	data []byte
	off  int
}

func (f *fakeReadConn) Read(p []byte) (int, error) {
	if f.off >= len(f.data) {
		return 0, io.EOF
	}
	n := copy(p, f.data[f.off:])
	f.off += n
	return n, nil
}

func (f *fakeReadConn) Write(p []byte) (int, error)       { return len(p), nil }
func (f *fakeReadConn) Close() error                      { return nil }
func (f *fakeReadConn) LocalAddr() net.Addr               { return &net.TCPAddr{IP: net.IPv4(127, 0, 0, 1), Port: 12345} }
func (f *fakeReadConn) RemoteAddr() net.Addr              { return &net.TCPAddr{IP: net.IPv4(104, 18, 32, 52), Port: 443} }
func (f *fakeReadConn) SetDeadline(time.Time) error       { return nil }
func (f *fakeReadConn) SetReadDeadline(time.Time) error   { return nil }
func (f *fakeReadConn) SetWriteDeadline(time.Time) error  { return nil }

func TestDpiEvasionSustainedProgressWorked(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	host := "104.18.32.52"
	dpiEvasionDropCache.mu.Lock()
	e := dpiEvasionDropCache.getOrCreateLocked(host)
	e.bad = 1
	e.ttlFails = 1
	dpiEvasionDropCache.mu.Unlock()

	realSid := bytes.Repeat([]byte{0x22}, 32)
	decoySid := bytes.Repeat([]byte{0x11}, 32)
	serverHello := make([]byte, tlsSessionIdOffset+1+32)
	serverHello[0] = tlsRecordHandshake
	serverHello[3] = 0
	serverHello[4] = byte(len(serverHello) - tlsRecordHeaderSize)
	serverHello[tlsRecordHeaderSize] = tlsHandshakeServerHello
	serverHello[tlsSessionIdOffset] = 32
	copy(serverHello[tlsSessionIdOffset+1:], realSid)

	// Case A: ServerHello + extra bytes (< dpiEvasionConfirmedMinRxBytes) closed immediately -> short_confirmed_close, no worked().
	cShort := &decoySniConn{
		Conn:          &fakeReadConn{data: append(append([]byte{}, serverHello...), bytes.Repeat([]byte{0xaa}, 512)...)},
		host:          host,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	cShort.attempt.Store(&decoyAttempt{
		host: host, sni: "chatgpt.com", drop: "ttl", ttl: 10, hops: 14,
		decoySid: decoySid, realSid: realSid, sentAt: time.Now(),
	})
	readBuf := make([]byte, 2048)
	if _, err := cShort.Read(readBuf); err != nil {
		t.Fatalf("unexpected Read error: %v", err)
	}
	if !cShort.handshakeConfirmed.Load() {
		t.Fatalf("expected handshakeConfirmed=true after ServerHello+extra bytes")
	}
	if cShort.workedRecorded.Load() {
		t.Fatalf("ServerHello+extra bytes alone must NOT call worked()")
	}
	_ = cShort.Close()
	if !cShort.sslFailLogged.Load() {
		t.Fatalf("expected short confirmed close to log ssl-fail")
	}
	dpiEvasionDropCache.mu.RLock()
	eAfterShort, _ := dpiEvasionDropCache.entryLocked(host)
	verifiedAfterShort := eAfterShort.ttlVerified
	winCountAfterShort := eAfterShort.failWinCount
	dpiEvasionDropCache.mu.RUnlock()
	if verifiedAfterShort {
		t.Fatalf("short confirmed close must not verify TTL")
	}
	if winCountAfterShort != 1 {
		t.Fatalf("expected single short close to record failWinCount=1 (no poison), got %d", winCountAfterShort)
	}

	// Case B: Connection alive >= 2s WITHOUT rx/tx progress must NOT call worked().
	cAlive := &decoySniConn{
		Conn:          &fakeReadConn{data: append(append([]byte{}, serverHello...), bytes.Repeat([]byte{0xbb}, 64)...)},
		host:          host,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now().Add(-(2*time.Second + 50*time.Millisecond)),
	}
	cAlive.attempt.Store(&decoyAttempt{
		host: host, sni: "chatgpt.com", drop: "ttl", ttl: 10, hops: 14,
		decoySid: decoySid, realSid: realSid, sentAt: time.Now(),
	})
	if _, err := cAlive.Read(readBuf); err != nil {
		t.Fatalf("unexpected alive Read error: %v", err)
	}
	if cAlive.workedRecorded.Load() {
		t.Fatalf("alive duration alone without rx/tx progress must NOT call worked()")
	}
	dpiEvasionDropCache.mu.RLock()
	eAfterAlive, _ := dpiEvasionDropCache.entryLocked(host)
	verifiedAfterAlive := eAfterAlive.ttlVerified
	dpiEvasionDropCache.mu.RUnlock()
	if verifiedAfterAlive {
		t.Fatalf("alive duration alone must not set ttlVerified=true")
	}

	// Case C: Stalled handshake-flight-sized RX/TX (rx=3340, tx=2000 — cellular stall pattern)
	// must NOT call worked().
	cFlight := &decoySniConn{
		Conn:          &fakeReadConn{data: append(append([]byte{}, serverHello...), bytes.Repeat([]byte{0xcc}, 3340-len(serverHello))...)},
		host:          host,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	cFlight.txBytes.Store(2000)
	cFlight.attempt.Store(&decoyAttempt{
		host: host, sni: "chatgpt.com", drop: "ttl", ttl: 10, hops: 14,
		decoySid: decoySid, realSid: realSid, sentAt: time.Now(),
	})
	defer cFlight.stopVerdictTimer()
	flightBuf := make([]byte, 8192)
	if _, err := cFlight.Read(flightBuf); err != nil {
		t.Fatalf("unexpected flight Read error: %v", err)
	}
	if cFlight.workedRecorded.Load() {
		t.Fatalf("stalled handshake-flight bytes (3340 rx / 2000 tx) must NOT call worked()")
	}

	// Case D: Real post-handshake progress (BOTH rx >= 32 KiB AND tx >= 8 KiB) confirms worked().
	cBoth := &decoySniConn{
		Conn:          &fakeReadConn{data: append(append([]byte{}, serverHello...), bytes.Repeat([]byte{0xdd}, dpiEvasionConfirmedMinRxBytes)...)},
		host:          host,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	cBoth.txBytes.Store(dpiEvasionConfirmedMinTxBytes)
	cBoth.attempt.Store(&decoyAttempt{
		host: host, sni: "chatgpt.com", drop: "ttl", ttl: 10, hops: 14,
		decoySid: decoySid, realSid: realSid, sentAt: time.Now(),
	})
	defer cBoth.stopVerdictTimer()
	bigBuf := make([]byte, dpiEvasionConfirmedMinRxBytes+len(serverHello)+64)
	if _, err := cBoth.Read(bigBuf); err != nil {
		t.Fatalf("unexpected sustained-both Read error: %v", err)
	}
	if !cBoth.workedRecorded.Load() {
		t.Fatalf("expected rx >= %d AND tx >= %d to call worked()", dpiEvasionConfirmedMinRxBytes, dpiEvasionConfirmedMinTxBytes)
	}
	dpiEvasionDropCache.mu.RLock()
	eAfterBoth, _ := dpiEvasionDropCache.entryLocked(host)
	verifiedAfterBoth := eAfterBoth.ttlVerified
	dpiEvasionDropCache.mu.RUnlock()
	if !verifiedAfterBoth {
		t.Fatalf("expected ttlVerified=true after sustained rx+tx progress")
	}
	// Ensure short-close and alive-only timers do not leak in test.
	cShort.stopVerdictTimer()
	cAlive.stopVerdictTimer()
}

func TestDpiEvasionReadErrorShortConfirmedCloseEscalatesToPlain(t *testing.T) {
	origCache := dpiEvasionDropCache
	origLogLvl := dpiEvasionLogLevelVal.Load()
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
		dpiEvasionLogLevelVal.Store(origLogLvl)
	}()

	host := "104.18.32.52"
	realSid := bytes.Repeat([]byte{0x33}, 32)
	decoySid := bytes.Repeat([]byte{0x11}, 32)
	serverHello := make([]byte, tlsSessionIdOffset+1+32)
	serverHello[0] = tlsRecordHandshake
	serverHello[3] = 0
	serverHello[4] = byte(len(serverHello) - tlsRecordHeaderSize)
	serverHello[tlsRecordHeaderSize] = tlsHandshakeServerHello
	serverHello[tlsSessionIdOffset] = 32
	copy(serverHello[tlsSessionIdOffset+1:], realSid)
	payload := append(append([]byte{}, serverHello...), bytes.Repeat([]byte{0xaa}, 128)...)

	runReadFail := func(drop string) *decoySniConn {
		c := &decoySniConn{
			Conn:          &fakeReadConn{data: payload},
			host:          host,
			sni:           "chatgpt.com",
			allowFallback: true,
			openedAt:      time.Now().Add(-3 * time.Second),
		}
		c.phase.Store(2)
		c.attempt.Store(&decoyAttempt{
			host: host, sni: "chatgpt.com", drop: drop, ttl: 10, hops: 14,
			decoySid: decoySid, realSid: realSid, sentAt: time.Now(),
		})
		buf := make([]byte, 2048)
		if _, err := c.Read(buf); err != nil {
			t.Fatalf("unexpected first Read error: %v", err)
		}
		if !c.handshakeConfirmed.Load() {
			t.Fatalf("expected handshakeConfirmed=true")
		}
		if !c.fastPath.Load() {
			t.Fatalf("expected fastPath=true after phase=2 and handshakeConfirmed")
		}
		if c.workedRecorded.Load() {
			t.Fatalf("alive>=2s without rx/tx progress must NOT mark worked")
		}
		// Second Read hits io.EOF on the fast path; must emit short_confirmed_close and conn-trace immediately.
		if _, err := c.Read(buf); !errors.Is(err, io.EOF) {
			t.Fatalf("expected io.EOF on second Read, got %v", err)
		}
		if !c.sslFailLogged.Load() {
			t.Fatalf("expected fast-path Read error to record short_confirmed_close ssl-fail")
		}
		if !c.connTraceLogged.Load() {
			t.Fatalf("expected Debug conn-trace on fast-path Read error")
		}
		return c
	}

	c1 := runReadFail("ipopt")
	_ = c1.Close()
	if bypass, _ := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); bypass {
		t.Fatalf("single short confirmed close must not trigger plain fallback")
	}
	c2 := runReadFail("ipopt")
	_ = c2.Close()
	dpiEvasionDropCache.mu.RLock()
	eAfterIPOpt, _ := dpiEvasionDropCache.entryLocked(host)
	dropAfterIPOpt := ""
	if eAfterIPOpt != nil {
		dropAfterIPOpt = eAfterIPOpt.drop
	}
	dpiEvasionDropCache.mu.RUnlock()
	if dropAfterIPOpt != "frag" {
		t.Fatalf("expected second short confirmed close on ipopt to escalate to frag, got %q", dropAfterIPOpt)
	}
	_ = runReadFail("frag").Close()
	_ = runReadFail("frag").Close()
	dpiEvasionDropCache.mu.RLock()
	eAfterFrag, _ := dpiEvasionDropCache.entryLocked(host)
	dropAfterFrag := ""
	if eAfterFrag != nil {
		dropAfterFrag = eAfterFrag.drop
	}
	dpiEvasionDropCache.mu.RUnlock()
	if dropAfterFrag != "frag_tcp" {
		t.Fatalf("expected second short confirmed close on frag to escalate to frag_tcp, got %q", dropAfterFrag)
	}
	_ = runReadFail("frag_tcp").Close()
	_ = runReadFail("frag_tcp").Close()
	dpiEvasionDropCache.mu.RLock()
	eShard, _ := dpiEvasionDropCache.entryLocked(host)
	dropAfterFragTCP := ""
	if eShard != nil {
		dropAfterFragTCP = eShard.drop
	}
	dpiEvasionDropCache.mu.RUnlock()
	if dropAfterFragTCP != "shard" {
		t.Fatalf("expected second short confirmed close on frag_tcp to escalate to shard, got %q", dropAfterFragTCP)
	}
	_ = runReadFail("shard").Close()
	_ = runReadFail("shard").Close()
	dpiEvasionDropCache.mu.RLock()
	eCombo, _ := dpiEvasionDropCache.entryLocked(host)
	dropAfterShard := ""
	if eCombo != nil {
		dropAfterShard = eCombo.drop
	}
	dpiEvasionDropCache.mu.RUnlock()
	if dropAfterShard != "combo" {
		t.Fatalf("expected second short confirmed close on shard to escalate to combo, got %q", dropAfterShard)
	}
	_ = runReadFail("combo").Close()
	_ = runReadFail("combo").Close()
	if dpiEvasionMD5Supported() {
		dpiEvasionDropCache.mu.RLock()
		e, _ := dpiEvasionDropCache.entryLocked(host)
		dropAfter := ""
		if e != nil {
			dropAfter = e.drop
		}
		dpiEvasionDropCache.mu.RUnlock()
		if dropAfter != "md5" {
			t.Fatalf("expected second short confirmed close on combo with md5 supported to escalate to md5, got %q", dropAfter)
		}
		_ = runReadFail("md5").Close()
		_ = runReadFail("md5").Close()
	}
	if bypass, reason := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); !bypass || reason != "short_confirmed_close" {
		t.Fatalf("expected short confirmed close exhaustion to escalate to plain (short_confirmed_close), got bypass=%t reason=%q", bypass, reason)
	}
}

func TestDpiEvasionConfirmedStalledTimerEscalatesWithoutClose(t *testing.T) {
	origCache := dpiEvasionDropCache
	origLogLvl := dpiEvasionLogLevelVal.Load()
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
		dpiEvasionLogLevelVal.Store(origLogLvl)
	}()

	waitForFlag := func(flag *atomic.Bool, label string) {
		t.Helper()
		deadline := time.Now().Add(500 * time.Millisecond)
		for time.Now().Before(deadline) {
			if flag.Load() {
				return
			}
			time.Sleep(5 * time.Millisecond)
		}
		t.Fatalf("timed out waiting for %s", label)
	}

	host := "104.18.32.53"
	runStalled := func(drop string) *decoySniConn {
		c := &decoySniConn{
			Conn:          &fakeReadConn{},
			host:          host,
			sni:           "chatgpt.com",
			allowFallback: true,
			openedAt:      time.Now(),
		}
		att := &decoyAttempt{
			host: host, sni: "chatgpt.com", drop: drop, ttl: 10, hops: 14,
			sentAt: time.Now(),
		}
		c.attempt.Store(att)
		c.handshakeConfirmed.Store(true)
		c.rxBytes.Store(4096)
		c.txBytes.Store(1024)
		c.recordConfirmationBaseline()
		// Lingering/half-closed connection: neither Read(err) nor Close() is called.
		c.startConfirmedProgressTimer(att, 20*time.Millisecond)
		waitForFlag(&c.sslFailLogged, "proactive ssl-fail")
		waitForFlag(&c.connTraceLogged, "proactive Debug conn-trace")
		if c.workedRecorded.Load() {
			t.Fatalf("stalled confirmed conn must not record worked")
		}
		return c
	}

	c1 := runStalled("ipopt")
	if bypass, _ := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); bypass {
		t.Fatalf("single stalled confirmed conn must not trigger plain fallback")
	}
	c2 := runStalled("ipopt")
	c3 := runStalled("frag")
	c4 := runStalled("frag")
	c3b := runStalled("frag_tcp")
	c4b := runStalled("frag_tcp")
	c3s := runStalled("shard")
	c4s := runStalled("shard")
	c3c := runStalled("combo")
	c4c := runStalled("combo")
	if dpiEvasionMD5Supported() {
		c5 := runStalled("md5")
		c6 := runStalled("md5")
		c5.stopVerdictTimer()
		c6.stopVerdictTimer()
	}
	if bypass, reason := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); !bypass || reason != "short_confirmed_close" {
		t.Fatalf("expected stalled confirmed conns to escalate to plain without Close(), got bypass=%t reason=%q", bypass, reason)
	}
	c1.stopVerdictTimer()
	c2.stopVerdictTimer()
	c3.stopVerdictTimer()
	c4.stopVerdictTimer()
	c3b.stopVerdictTimer()
	c4b.stopVerdictTimer()
	c3s.stopVerdictTimer()
	c4s.stopVerdictTimer()
	c3c.stopVerdictTimer()
	c4c.stopVerdictTimer()

	// Healthy sustained connection cancels the timer and must NOT escalate.
	healthyHost := "104.18.32.54"
	cHealthy := &decoySniConn{
		Conn:          &fakeReadConn{},
		host:          healthyHost,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	attHealthy := &decoyAttempt{
		host: healthyHost, sni: "chatgpt.com", drop: "ipopt", ttl: 10, hops: 14,
		sentAt: time.Now(),
	}
	cHealthy.attempt.Store(attHealthy)
	cHealthy.handshakeConfirmed.Store(true)
	cHealthy.startConfirmedProgressTimer(attHealthy, 25*time.Millisecond)
	cHealthy.rxBytes.Store(dpiEvasionConfirmedMinRxBytes)
	cHealthy.txBytes.Store(dpiEvasionConfirmedMinTxBytes)
	if !cHealthy.maybeRecordWorked(attHealthy, "tls_sustained_progress") {
		t.Fatalf("expected healthy sustained conn to record worked()")
	}
	time.Sleep(50 * time.Millisecond)
	if cHealthy.sslFailLogged.Load() {
		t.Fatalf("healthy sustained conn must not log ssl-fail after worked()")
	}
	if bypass, _ := dpiEvasionDropCache.shouldBypassPlain(healthyHost, "auto"); bypass {
		t.Fatalf("healthy sustained conn must not escalate to plain")
	}
}

func TestDpiEvasionIdleWsWorkedAndProgressExtendsVerdict(t *testing.T) {
	wsHost := "104.18.32.60"
	cellHost := "104.18.32.61"
	extHost := "104.18.32.62"
	defer func() {
		dpiEvasionDropCache.mu.Lock()
		delete(dpiEvasionDropCache.entries, wsHost)
		delete(dpiEvasionDropCache.entries, cellHost)
		delete(dpiEvasionDropCache.entries, extHost)
		dpiEvasionDropCache.mu.Unlock()
	}()

	// 1. Working idle/low-traffic WS opener (b245 Wi-Fi pattern: rx=10KB, tx=3KB with post-confirmation progress)
	// must be marked worked() with zero ssl-fail and no escalation.
	cWs := &decoySniConn{
		Conn:          &fakeReadConn{},
		host:          wsHost,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now().Add(-2 * time.Second),
	}
	attWs := &decoyAttempt{host: wsHost, sni: "chatgpt.com", drop: "ttl", ttl: 10, hops: 14, sentAt: time.Now()}
	cWs.attempt.Store(attWs)
	cWs.handshakeConfirmed.Store(true)
	cWs.rxBytes.Store(4096)
	cWs.txBytes.Store(1800)
	cWs.recordConfirmationBaseline()
	cWs.confirmAtNano.Store(time.Now().Add(-1500 * time.Millisecond).UnixNano())
	// Advance to 10KB RX / 3KB TX during the window.
	cWs.rxBytes.Store(10240)
	cWs.txBytes.Store(3072)
	cWs.startConfirmedProgressTimer(attWs, 20*time.Millisecond)
	time.Sleep(60 * time.Millisecond)
	cWs.closed.Store(true)
	cWs.stopVerdictTimer()
	if !cWs.workedRecorded.Load() {
		t.Fatalf("expected idle WS conn (rx=10KB, tx=3KB with post-confirm progress) to record worked()")
	}
	if cWs.sslFailLogged.Load() {
		t.Fatalf("working idle WS conn must not log ssl-fail")
	}

	// 2. Stalled cellular handshake (rx=3.3KB, tx=2.0KB, no further progress) must fail and escalate.
	cCell := &decoySniConn{
		Conn:          &fakeReadConn{},
		host:          cellHost,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	attCell := &decoyAttempt{host: cellHost, sni: "chatgpt.com", drop: "ipopt", ttl: 10, hops: 14, sentAt: time.Now()}
	cCell.attempt.Store(attCell)
	cCell.handshakeConfirmed.Store(true)
	cCell.rxBytes.Store(3340)
	cCell.txBytes.Store(2000)
	cCell.recordConfirmationBaseline()
	cCell.startConfirmedProgressTimer(attCell, 20*time.Millisecond)
	time.Sleep(60 * time.Millisecond)
	cCell.closed.Store(true)
	cCell.stopVerdictTimer()
	if cCell.workedRecorded.Load() {
		t.Fatalf("stalled cellular handshake (3.3KB/2KB) must not record worked()")
	}
	if !cCell.sslFailLogged.Load() {
		t.Fatalf("stalled cellular handshake must emit ssl-fail short_confirmed_close")
	}

	// 3. Flowing traffic below worked() threshold extends the verdict timer instead of failing.
	cExt := &decoySniConn{
		Conn:          &fakeReadConn{},
		host:          extHost,
		sni:           "chatgpt.com",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	attExt := &decoyAttempt{host: extHost, sni: "chatgpt.com", drop: "ttl", ttl: 10, hops: 14, sentAt: time.Now()}
	cExt.attempt.Store(attExt)
	cExt.handshakeConfirmed.Store(true)
	cExt.rxBytes.Store(3000)
	cExt.txBytes.Store(1500)
	cExt.recordConfirmationBaseline()
	cExt.startConfirmedProgressTimer(attExt, 30*time.Millisecond)
	// Advance bytes slightly before first expiry.
	cExt.rxBytes.Store(4500)
	time.Sleep(50 * time.Millisecond)
	cExt.closed.Store(true)
	cExt.stopVerdictTimer()
	time.Sleep(35 * time.Millisecond)
	if cExt.progressExtends.Load() < 1 {
		t.Fatalf("expected active traffic to extend verdict timer (progressExtends >= 1), got %d", cExt.progressExtends.Load())
	}
	if cExt.sslFailLogged.Load() {
		t.Fatalf("extending verdict timer must not log ssl-fail while traffic is flowing")
	}
}

func TestDpiEvasionPrewarmPoolCapTTLNetChangeAndNoLeak(t *testing.T) {
	if dpiEvasionPrewarmMaxPerKey != 0 {
		t.Fatalf("expected dpiEvasionPrewarmMaxPerKey=0 (disabled by default), got %d", dpiEvasionPrewarmMaxPerKey)
	}
	if dpiEvasionPrewarmIdleTTL != 5*time.Second {
		t.Fatalf("expected dpiEvasionPrewarmIdleTTL=5s, got %v", dpiEvasionPrewarmIdleTTL)
	}

	// Default pool (maxPerKey=0) must never prewarm speculatively.
	defaultPool := newPrewarmConnPool()
	var defaultDials atomic.Int32
	defaultDialFn := func(ctx context.Context, addr string) (net.Conn, error) {
		defaultDials.Add(1)
		c1, c2 := net.Pipe()
		_ = c2.Close()
		return c1, nil
	}
	defaultPool.registerDialer("wlan0|wifi", "198.51.100.10", "198.51.100.10:443", "dns.auto.chatgpt.com", dpiEvasionNetEpoch.Load(), defaultDialFn)
	defaultPool.markWorkedAndSchedule("wlan0|wifi", "198.51.100.10", "ttl", 10)
	time.Sleep(20 * time.Millisecond)
	if defaultDials.Load() != 0 {
		t.Fatalf("default prewarm pool must not dial when maxPerKey=0, got %d", defaultDials.Load())
	}

	baseGoroutines := runtime.NumGoroutine()
	pool := newPrewarmConnPool()
	pool.maxPerKey = 1
	pool.idleTTL = 60 * time.Millisecond
	pool.wrapFn = func(c net.Conn, spec string) net.Conn { return c }
	var aliveFlag atomic.Bool
	aliveFlag.Store(true)
	pool.validateFn = func(c net.Conn) bool { return aliveFlag.Load() }

	var dialCount atomic.Int32
	var closedCount atomic.Int32
	makeConn := func(ctx context.Context, addr string) (net.Conn, error) {
		dialCount.Add(1)
		c1, c2 := net.Pipe()
		_ = c2.Close()
		return &closeCountingConn{Conn: c1, onClose: func() { closedCount.Add(1) }}, nil
	}

	netKey := "wlan0|wifi"
	host := "198.51.100.10"
	addr := "198.51.100.10:443"
	spec := "dns.auto.chatgpt.com"
	epoch := dpiEvasionNetEpoch.Load()

	// Must not prewarm before worked().
	pool.registerDialer(netKey, host, addr, spec, epoch, makeConn)
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	time.Sleep(20 * time.Millisecond)
	if dialCount.Load() != 0 {
		t.Fatalf("expected no prewarm before worked(), got %d dials", dialCount.Load())
	}

	// Non-ttl strategies (ipopt/md5/frag/frag_tcp/plain) must never prewarm.
	for _, nonTTL := range []string{"ipopt", "md5", "frag", "frag_tcp", "plain"} {
		pool.markWorkedAndSchedule(netKey, host, nonTTL, 10)
	}
	time.Sleep(20 * time.Millisecond)
	if dialCount.Load() != 0 {
		t.Fatalf("expected no prewarm for non-ttl drops (ipopt/md5/frag/frag_tcp/plain), got %d dials", dialCount.Load())
	}

	// First worked() on ttl enables prewarm; cap must hold at maxPerKey=1.
	pool.markWorkedAndSchedule(netKey, host, "ttl", 10)
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	deadline := time.Now().Add(time.Second)
	for time.Now().Before(deadline) {
		_, _, _, _, _, poolConns := pool.stats()
		if poolConns == 1 {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	_, _, warmed, _, _, poolConns := pool.stats()
	if poolConns != 1 || dialCount.Load() != 1 {
		t.Fatalf("expected capped pool size 1 and 1 dial, got poolConns=%d dials=%d (warmed=%d)", poolConns, dialCount.Load(), warmed)
	}

	// Fresh take hits pool and leaves 0 conns (no auto-refill on hit).
	got, ok := pool.take(netKey, host, addr, spec, epoch, time.Now())
	if !ok || got == nil {
		t.Fatal("expected prewarm pool hit on fresh conn")
	}
	_ = got.Close()
	if _, _, _, _, _, rem := pool.stats(); rem != 0 {
		t.Fatalf("expected empty pool after taking cap=1 conn, got %d", rem)
	}

	// Stale (idle TTL expired) pooled conn must be discarded.
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	deadline = time.Now().Add(time.Second)
	for time.Now().Before(deadline) {
		_, _, _, _, _, poolConns = pool.stats()
		if poolConns == 1 {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	time.Sleep(80 * time.Millisecond)
	if expired, ok := pool.take(netKey, host, addr, spec, epoch, time.Now()); ok || expired != nil {
		t.Fatal("expected expired prewarm conn to be discarded")
	}
	if _, _, _, droppedTTL, _, poolConns := pool.stats(); droppedTTL < 1 || poolConns != 0 {
		t.Fatalf("expected droppedTTL>=1 and poolConns=0, got droppedTTL=%d poolConns=%d", droppedTTL, poolConns)
	}

	// Dead TCP state pooled conn must be discarded via validateFn.
	aliveFlag.Store(false)
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	deadline = time.Now().Add(time.Second)
	for time.Now().Before(deadline) {
		_, _, _, _, _, poolConns = pool.stats()
		if poolConns == 1 {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	if dead, ok := pool.take(netKey, host, addr, spec, epoch, time.Now()); ok || dead != nil {
		t.Fatal("expected dead-state prewarm conn to be discarded")
	}
	if pool.droppedState.Load() < 1 {
		t.Fatalf("expected droppedState>=1, got %d", pool.droppedState.Load())
	}
	aliveFlag.Store(true)

	// ssl-fail drains pool and stops further prewarming for that key.
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	deadline = time.Now().Add(time.Second)
	for time.Now().Before(deadline) {
		_, _, _, _, _, poolConns = pool.stats()
		if poolConns == 1 {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	beforeDrainClosed := closedCount.Load()
	pool.onSSLFail(netKey, host)
	if _, _, _, _, _, poolConns = pool.stats(); poolConns != 0 || pool.droppedSSLFail.Load() < 1 || closedCount.Load() <= beforeDrainClosed {
		t.Fatalf("expected onSSLFail to drain pool, got poolConns=%d droppedSSLFail=%d closed=%d->%d",
			poolConns, pool.droppedSSLFail.Load(), beforeDrainClosed, closedCount.Load())
	}
	dialsAfterFail := dialCount.Load()
	pool.schedulePrewarm(netKey, host, addr, spec, epoch, makeConn)
	time.Sleep(20 * time.Millisecond)
	if dialCount.Load() != dialsAfterFail {
		t.Fatalf("expected prewarming disabled after ssl-fail, got dials %d->%d", dialsAfterFail, dialCount.Load())
	}

	// Re-enable via fresh ttl worked(), then verify net-change clearAll closes idle conns.
	pool.markWorkedAndSchedule(netKey, host, "ttl", 10)
	deadline = time.Now().Add(time.Second)
	for time.Now().Before(deadline) {
		_, _, _, _, _, poolConns = pool.stats()
		if poolConns == 1 {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	beforeClearClosed := closedCount.Load()
	pool.clearAll("net_change")
	if _, _, _, _, droppedNet, poolConns := pool.stats(); poolConns != 0 || droppedNet < 1 || closedCount.Load() <= beforeClearClosed {
		t.Fatalf("expected clearAll to close idle conns, got poolConns=%d droppedNet=%d closed=%d->%d",
			poolConns, droppedNet, beforeClearClosed, closedCount.Load())
	}

	// Refill must NOT happen when workedWithReasonSource is called with fromPrewarm=true.
	origPool := dpiEvasionPrewarmPool
	dpiEvasionPrewarmPool = pool
	defer func() { dpiEvasionPrewarmPool = origPool }()
	nk := currentCacheNetKey()
	pool.registerDialer(nk, host, addr, spec, dpiEvasionNetEpoch.Load(), makeConn)
	dialsBeforePooled := dialCount.Load()
	dpiEvasionDropCache.workedWithReasonSource(host, "ttl", 10, "verified_reply", true)
	time.Sleep(20 * time.Millisecond)
	if dialCount.Load() != dialsBeforePooled {
		t.Fatalf("expected no prewarm refill from pooled conn worked(), got dials %d->%d", dialsBeforePooled, dialCount.Load())
	}

	time.Sleep(20 * time.Millisecond)
	if g := runtime.NumGoroutine(); g > baseGoroutines+1 {
		t.Fatalf("possible goroutine leak after pool clear: base=%d now=%d", baseGoroutines, g)
	}
}

type closeCountingConn struct {
	net.Conn
	onClose func()
	once    sync.Once
}

func (c *closeCountingConn) Close() error {
	err := c.Conn.Close()
	c.once.Do(func() {
		if c.onClose != nil {
			c.onClose()
		}
	})
	return err
}

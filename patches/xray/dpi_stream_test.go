//go:build linux

package internet

import (
	"bytes"
	"encoding/binary"
	"errors"
	"io"
	"math/rand"
	"net"
	"os"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

// --- Synthetic TLS ClientHello builders (no real domains or IPs) ---

func buildSyntheticClientHelloBody(sni string, withALPN, withECH bool, padLen int) []byte {
	var ext bytes.Buffer
	if sni != "" {
		var sniList bytes.Buffer
		sniList.WriteByte(0x00) // host_name
		_ = binary.Write(&sniList, binary.BigEndian, uint16(len(sni)))
		sniList.WriteString(sni)

		var sniExt bytes.Buffer
		_ = binary.Write(&sniExt, binary.BigEndian, uint16(sniList.Len()))
		sniExt.Write(sniList.Bytes())

		_ = binary.Write(&ext, binary.BigEndian, uint16(dpiStreamExtSNI))
		_ = binary.Write(&ext, binary.BigEndian, uint16(sniExt.Len()))
		ext.Write(sniExt.Bytes())
	}
	if withALPN {
		proto := "h2"
		var alpnList bytes.Buffer
		alpnList.WriteByte(byte(len(proto)))
		alpnList.WriteString(proto)

		var alpnExt bytes.Buffer
		_ = binary.Write(&alpnExt, binary.BigEndian, uint16(alpnList.Len()))
		alpnExt.Write(alpnList.Bytes())

		_ = binary.Write(&ext, binary.BigEndian, uint16(dpiStreamExtALPN))
		_ = binary.Write(&ext, binary.BigEndian, uint16(alpnExt.Len()))
		ext.Write(alpnExt.Bytes())
	}
	if withECH {
		echPayload := []byte{0x00, 0x00, 0x01, 0x00, 0x01, 0xaa, 0xbb, 0xcc, 0xdd}
		_ = binary.Write(&ext, binary.BigEndian, uint16(dpiStreamExtECH))
		_ = binary.Write(&ext, binary.BigEndian, uint16(len(echPayload)))
		ext.Write(echPayload)
	}
	if padLen > 0 {
		_ = binary.Write(&ext, binary.BigEndian, uint16(0x0015)) // padding extension
		_ = binary.Write(&ext, binary.BigEndian, uint16(padLen))
		ext.Write(bytes.Repeat([]byte{0x00}, padLen))
	}

	var body bytes.Buffer
	body.Write([]byte{0x03, 0x03})                   // legacy_version
	body.Write(bytes.Repeat([]byte{0x42}, 32))       // random
	body.WriteByte(0x20)                             // session_id length (32)
	body.Write(bytes.Repeat([]byte{0x11}, 32))       // session_id
	_ = binary.Write(&body, binary.BigEndian, uint16(4))
	body.Write([]byte{0x13, 0x01, 0x13, 0x02})       // cipher suites
	body.Write([]byte{0x01, 0x00})                   // compression methods
	_ = binary.Write(&body, binary.BigEndian, uint16(ext.Len()))
	body.Write(ext.Bytes())

	var hs bytes.Buffer
	hs.WriteByte(tlsHandshakeClientHello)
	bLen := body.Len()
	hs.Write([]byte{byte(bLen >> 16), byte(bLen >> 8), byte(bLen)})
	hs.Write(body.Bytes())
	return hs.Bytes()
}

func wrapTLSRecord(minor byte, payload []byte) []byte {
	rec := make([]byte, tlsRecordHeaderSize+len(payload))
	rec[0] = tlsRecordHandshake
	rec[1] = 0x03
	rec[2] = minor
	binary.BigEndian.PutUint16(rec[3:5], uint16(len(payload)))
	copy(rec[tlsRecordHeaderSize:], payload)
	return rec
}

func wrapTLSRecordsSplit(hs []byte, cuts ...int) []byte {
	var out bytes.Buffer
	prev := 0
	for _, c := range cuts {
		out.Write(wrapTLSRecord(0x01, hs[prev:c]))
		prev = c
	}
	out.Write(wrapTLSRecord(0x01, hs[prev:]))
	return out.Bytes()
}

// --- Fake conn & fake timer helpers ---

type streamFakeConn struct {
	mu           sync.Mutex
	buf          bytes.Buffer
	writeErr     error
	writeErrAt   int // fail after this many total bytes written (0 = ignore unless writeErrAtSet)
	writeErrSet  bool
	partialMax   int // if > 0, cap each Write return to partialMax bytes
	blockCh      chan struct{}
	writeEntered chan struct{}
	enterOnce    sync.Once
	closed       atomic.Bool
	closeCount   atomic.Int32
	writeDL      time.Time
	readDL       time.Time
}

func newStreamFakeConn() *streamFakeConn {
	return &streamFakeConn{}
}

func (f *streamFakeConn) Read(p []byte) (int, error) {
	if f.closed.Load() {
		return 0, net.ErrClosed
	}
	return 0, io.EOF
}

func (f *streamFakeConn) Write(p []byte) (int, error) {
	f.mu.Lock()
	blockCh := f.blockCh
	enterCh := f.writeEntered
	dl := f.writeDL
	f.mu.Unlock()

	if blockCh != nil {
		if enterCh != nil {
			f.enterOnce.Do(func() { close(enterCh) })
		}
		<-blockCh
		return 0, net.ErrClosed
	}

	if f.closed.Load() {
		return 0, net.ErrClosed
	}
	if !dl.IsZero() && !time.Now().Before(dl) {
		return 0, os.ErrDeadlineExceeded
	}

	f.mu.Lock()
	defer f.mu.Unlock()
	if f.closed.Load() {
		return 0, net.ErrClosed
	}
	n := len(p)
	if f.partialMax > 0 && n > f.partialMax {
		n = f.partialMax
	}
	if f.writeErrSet {
		rem := f.writeErrAt - f.buf.Len()
		if rem <= 0 {
			return 0, f.writeErr
		}
		if n > rem {
			f.buf.Write(p[:rem])
			return rem, f.writeErr
		}
	}
	f.buf.Write(p[:n])
	return n, nil
}

func (f *streamFakeConn) Close() error {
	f.closed.Store(true)
	f.closeCount.Add(1)
	f.mu.Lock()
	ch := f.blockCh
	f.blockCh = nil
	f.mu.Unlock()
	if ch != nil {
		close(ch)
	}
	return nil
}

func (f *streamFakeConn) LocalAddr() net.Addr  { return &net.TCPAddr{IP: net.IPv4(127, 0, 0, 1), Port: 12345} }
func (f *streamFakeConn) RemoteAddr() net.Addr { return &net.TCPAddr{IP: net.IPv4(127, 0, 0, 1), Port: 443} }

func (f *streamFakeConn) SetDeadline(t time.Time) error {
	f.mu.Lock()
	f.writeDL = t
	f.readDL = t
	f.mu.Unlock()
	return nil
}

func (f *streamFakeConn) SetReadDeadline(t time.Time) error {
	f.mu.Lock()
	f.readDL = t
	f.mu.Unlock()
	return nil
}

func (f *streamFakeConn) SetWriteDeadline(t time.Time) error {
	f.mu.Lock()
	f.writeDL = t
	f.mu.Unlock()
	return nil
}

func (f *streamFakeConn) written() []byte {
	f.mu.Lock()
	defer f.mu.Unlock()
	return append([]byte(nil), f.buf.Bytes()...)
}

type fakeStreamTimer struct {
	mu      sync.Mutex
	stopped bool
	fn      func()
}

func (t *fakeStreamTimer) Stop() bool {
	t.mu.Lock()
	defer t.mu.Unlock()
	wasActive := !t.stopped
	t.stopped = true
	return wasActive
}

func (t *fakeStreamTimer) isStopped() bool {
	t.mu.Lock()
	defer t.mu.Unlock()
	return t.stopped
}

func (t *fakeStreamTimer) fire() {
	t.mu.Lock()
	if t.stopped {
		t.mu.Unlock()
		return
	}
	fn := t.fn
	t.stopped = true
	t.mu.Unlock()
	if fn != nil {
		fn()
	}
}

func newIdentityStreamConn(base net.Conn, afterFn func(time.Duration, func()) streamTimer) *decoySniConn {
	c := &decoySniConn{
		Conn:          base,
		streamEnabled: true,
		streamTimeout: dpiStreamCollectTimeout,
		streamAfterFn: afterFn,
	}
	c.streamFlusher = func(buf []byte, meta streamHelloMeta) (int, error) {
		return c.writeAllUnderlying(buf)
	}
	return c
}

// --- Tests ---

func TestDpiEvasionStreamSplitEveryOffsetAndByteByByte(t *testing.T) {
	fixtures := []struct {
		name     string
		data     []byte
		wantSNI  string
		wantALPN bool
		wantECH  bool
	}{
		{
			name:     "sample_sni_alpn",
			data:     wrapTLSRecord(0x01, buildSyntheticClientHelloBody("example.test", true, false, 0)),
			wantSNI:  "example.test",
			wantALPN: true,
			wantECH:  false,
		},
		{
			name:     "no_sni",
			data:     wrapTLSRecord(0x03, buildSyntheticClientHelloBody("", false, false, 0)),
			wantSNI:  "",
			wantALPN: false,
			wantECH:  false,
		},
		{
			name:     "dummy_ech_alpn",
			data:     wrapTLSRecord(0x03, buildSyntheticClientHelloBody("ech.example.test", true, true, 0)),
			wantSNI:  "ech.example.test",
			wantALPN: true,
			wantECH:  true,
		},
		{
			name:     "padded_2kb",
			data:     wrapTLSRecord(0x01, buildSyntheticClientHelloBody("pad.example.test", true, false, 2000)),
			wantSNI:  "pad.example.test",
			wantALPN: true,
			wantECH:  false,
		},
	}

	for _, fx := range fixtures {
		// Split at every single offset (only for compact fixtures + sampled for 2KB to stay fast under -race)
		step := 1
		if len(fx.data) > 512 {
			step = 17
		}
		for split := 1; split < len(fx.data); split += step {
			base := newStreamFakeConn()
			c := newIdentityStreamConn(base, nil)
			orig := append([]byte(nil), fx.data...)

			var gotMeta streamHelloMeta
			var completeCalls int
			c.streamFlusher = func(buf []byte, meta streamHelloMeta) (int, error) {
				completeCalls++
				gotMeta = meta
				return c.writeAllUnderlying(buf)
			}

			n1, err := c.Write(fx.data[:split])
			if err != nil || n1 != split {
				t.Fatalf("%s split=%d chunk1: n=%d err=%v", fx.name, split, n1, err)
			}
			n2, err := c.Write(fx.data[split:])
			if err != nil || n2 != len(fx.data)-split {
				t.Fatalf("%s split=%d chunk2: n=%d err=%v", fx.name, split, n2, err)
			}
			if !bytes.Equal(fx.data, orig) {
				t.Fatalf("%s split=%d input mutated", fx.name, split)
			}
			if !bytes.Equal(base.written(), orig) {
				t.Fatalf("%s split=%d output mismatch: got %d bytes want %d", fx.name, split, len(base.written()), len(orig))
			}
			if completeCalls != 1 {
				t.Fatalf("%s split=%d completeCalls=%d want 1", fx.name, split, completeCalls)
			}
			if gotMeta.streamBytes != len(orig) || gotMeta.recordCount != 1 {
				t.Fatalf("%s split=%d meta=%+v", fx.name, split, gotMeta)
			}
			if gotMeta.hasALPN != fx.wantALPN || gotMeta.hasECH != fx.wantECH {
				t.Fatalf("%s split=%d flags alpn=%v ech=%v", fx.name, split, gotMeta.hasALPN, gotMeta.hasECH)
			}
			if fx.wantSNI != "" {
				if !gotMeta.hasSNI || string(orig[gotMeta.sniStart:gotMeta.sniEnd]) != fx.wantSNI {
					t.Fatalf("%s split=%d sni mismatch: has=%v got=%q want=%q",
						fx.name, split, gotMeta.hasSNI, string(orig[gotMeta.sniStart:gotMeta.sniEnd]), fx.wantSNI)
				}
			} else if gotMeta.hasSNI {
				t.Fatalf("%s split=%d unexpected hasSNI=true", fx.name, split)
			}
			if c.txBytes.Load() != int64(len(orig)) {
				t.Fatalf("%s split=%d tx=%d want %d", fx.name, split, c.txBytes.Load(), len(orig))
			}
		}

		// Byte-by-byte
		base := newStreamFakeConn()
		c := newIdentityStreamConn(base, nil)
		for i := 0; i < len(fx.data); i++ {
			n, err := c.Write(fx.data[i : i+1])
			if err != nil || n != 1 {
				t.Fatalf("%s byte=%d: n=%d err=%v", fx.name, i, n, err)
			}
		}
		if !bytes.Equal(base.written(), fx.data) {
			t.Fatalf("%s byte-by-byte output mismatch", fx.name)
		}
	}
}

func TestDpiEvasionStreamSeededRandomChunking(t *testing.T) {
	rng := rand.New(rand.NewSource(20261228))
	hs := buildSyntheticClientHelloBody("random.example.test", true, true, 1900)
	full := wrapTLSRecord(0x01, hs)
	trailing := []byte("trailing-app-bytes-after-hello")
	input := append(append([]byte(nil), full...), trailing...)

	for trial := 0; trial < 32; trial++ {
		base := newStreamFakeConn()
		c := newIdentityStreamConn(base, nil)
		pos := 0
		for pos < len(input) {
			sz := 1 + rng.Intn(256)
			if pos+sz > len(input) {
				sz = len(input) - pos
			}
			n, err := c.Write(input[pos : pos+sz])
			if err != nil || n != sz {
				t.Fatalf("trial=%d pos=%d sz=%d: n=%d err=%v", trial, pos, sz, n, err)
			}
			pos += sz
		}
		if !bytes.Equal(base.written(), input) {
			t.Fatalf("trial=%d output mismatch: got %d want %d", trial, len(base.written()), len(input))
		}
		if c.txBytes.Load() != int64(len(input)) {
			t.Fatalf("trial=%d tx=%d want %d", trial, c.txBytes.Load(), len(input))
		}
	}
}

func TestDpiEvasionStreamMultiRecordAndSNIRawOffset(t *testing.T) {
	sni := "multi.example.test"
	hs := buildSyntheticClientHelloBody(sni, true, false, 64)
	sniHSStart := bytes.Index(hs, []byte(sni))
	if sniHSStart < 0 {
		t.Fatalf("sni not found in synthetic handshake")
	}

	// Cut at every single boundary across 2 records (incl. before, inside, and after SNI).
	for cut := 1; cut < len(hs); cut++ {
		raw := wrapTLSRecordsSplit(hs, cut)
		var p clientHelloStreamParser
		st, rsn, consumed, meta := p.Feed(raw)
		if st != streamComplete || rsn != streamReasonOK || consumed != len(raw) {
			t.Fatalf("cut=%d: st=%v rsn=%v consumed=%d len=%d", cut, st, rsn, consumed, len(raw))
		}
		if meta.streamBytes != len(raw) || meta.recordCount != 2 {
			t.Fatalf("cut=%d: meta=%+v", cut, meta)
		}
		if !meta.hasSNI {
			t.Fatalf("cut=%d: expected hasSNI=true", cut)
		}
		// Compute exact expected raw offsets for first and last byte of SNI.
		mapOff := func(hsOff int) int {
			if hsOff < cut {
				return tlsRecordHeaderSize + hsOff
			}
			return tlsRecordHeaderSize + cut + tlsRecordHeaderSize + (hsOff - cut)
		}
		wantStart := mapOff(sniHSStart)
		wantEnd := mapOff(sniHSStart+len(sni)-1) + 1
		if meta.sniStart != wantStart || meta.sniEnd != wantEnd {
			t.Fatalf("cut=%d: sni raw [%d,%d) want [%d,%d)", cut, meta.sniStart, meta.sniEnd, wantStart, wantEnd)
		}
	}

	// 8 records valid, 9 records invalid.
	cuts7 := []int{10, 20, 30, 40, 50, 60, 70}
	raw8 := wrapTLSRecordsSplit(hs, cuts7...)
	var p8 clientHelloStreamParser
	st, rsn, consumed, meta := p8.Feed(raw8)
	if st != streamComplete || rsn != streamReasonOK || consumed != len(raw8) || meta.recordCount != 8 {
		t.Fatalf("8 records: st=%v rsn=%v consumed=%d/%d records=%d", st, rsn, consumed, len(raw8), meta.recordCount)
	}

	cuts8 := []int{10, 20, 30, 40, 50, 60, 70, 80}
	raw9 := wrapTLSRecordsSplit(hs, cuts8...)
	var p9 clientHelloStreamParser
	st, rsn, _, _ = p9.Feed(raw9)
	if st != streamInvalid || rsn != streamReasonInvalid {
		t.Fatalf("9 records: expected invalid, got st=%v rsn=%v", st, rsn)
	}
}

func TestDpiEvasionStreamCoalescedTrailingBytes(t *testing.T) {
	hello := wrapTLSRecord(0x01, buildSyntheticClientHelloBody("tail.example.test", true, false, 0))
	tail := []byte{0x14, 0x03, 0x03, 0x00, 0x01, 0x01, 0x17, 0x03, 0x03, 0x00, 0x04, 't', 'e', 's', 't'}
	combined := append(append([]byte(nil), hello...), tail...)

	base := newStreamFakeConn()
	var flushed []byte
	c := newIdentityStreamConn(base, nil)
	c.streamFlusher = func(buf []byte, meta streamHelloMeta) (int, error) {
		flushed = append([]byte(nil), buf...)
		return c.writeAllUnderlying(buf)
	}

	n, err := c.Write(combined)
	if err != nil || n != len(combined) {
		t.Fatalf("Write combined: n=%d err=%v", n, err)
	}
	if !bytes.Equal(flushed, hello) {
		t.Fatalf("flusher got %d bytes, want %d (hello only)", len(flushed), len(hello))
	}
	if !bytes.Equal(base.written(), combined) {
		t.Fatalf("wire output mismatch")
	}
}

func TestDpiEvasionStreamFailOpenNonTLSInvalidOversize(t *testing.T) {
	// Non-TLS immediately on first byte.
	base := newStreamFakeConn()
	c := newIdentityStreamConn(base, nil)
	nonTLS := []byte("GET / HTTP/1.1\r\nHost: example.test\r\n\r\n")
	if n, err := c.Write(nonTLS); err != nil || n != len(nonTLS) {
		t.Fatalf("nonTLS write: n=%d err=%v", n, err)
	}
	more := []byte("second-chunk")
	if n, err := c.Write(more); err != nil || n != len(more) {
		t.Fatalf("nonTLS second write: n=%d err=%v", n, err)
	}
	want := append(append([]byte(nil), nonTLS...), more...)
	if !bytes.Equal(base.written(), want) {
		t.Fatalf("nonTLS output mismatch")
	}

	// Malformed TLS version (major 3, minor 4).
	base2 := newStreamFakeConn()
	c2 := newIdentityStreamConn(base2, nil)
	badVer := []byte{0x16, 0x03, 0x04, 0x00, 0x10, 0x01, 0x00, 0x00}
	if n, err := c2.Write(badVer[:3]); err != nil || n != 3 {
		t.Fatalf("badVer part1: n=%d err=%v", n, err)
	}
	if n, err := c2.Write(badVer[3:]); err != nil || n != len(badVer)-3 {
		t.Fatalf("badVer part2: n=%d err=%v", n, err)
	}
	if !bytes.Equal(base2.written(), badVer) {
		t.Fatalf("badVer output mismatch")
	}

	// Oversize handshake length > 65536.
	base3 := newStreamFakeConn()
	c3 := newIdentityStreamConn(base3, nil)
	oversize := []byte{0x16, 0x03, 0x01, 0x40, 0x00, 0x01, 0x01, 0x00, 0x00} // hsLen = 65536 -> 4+hsLen > 65536
	if n, err := c3.Write(oversize); err != nil || n != len(oversize) {
		t.Fatalf("oversize write: n=%d err=%v", n, err)
	}
	if !bytes.Equal(base3.written(), oversize) {
		t.Fatalf("oversize output mismatch")
	}
}

func TestDpiEvasionStreamCollectTimeoutFakeTimer(t *testing.T) {
	base := newStreamFakeConn()
	var ft *fakeStreamTimer
	c := newIdentityStreamConn(base, func(d time.Duration, f func()) streamTimer {
		if d != dpiStreamCollectTimeout {
			t.Fatalf("timeout=%v want %v", d, dpiStreamCollectTimeout)
		}
		ft = &fakeStreamTimer{fn: f}
		return ft
	})

	hello := wrapTLSRecord(0x01, buildSyntheticClientHelloBody("timeout.example.test", false, false, 0))
	part := hello[:20]
	if n, err := c.Write(part); err != nil || n != len(part) {
		t.Fatalf("partial write: n=%d err=%v", n, err)
	}
	if ft == nil {
		t.Fatalf("expected collect timer armed on first byte")
	}
	if len(base.written()) != 0 {
		t.Fatalf("expected nothing flushed before timer fires")
	}

	ft.fire()
	if !bytes.Equal(base.written(), part) {
		t.Fatalf("after timeout: got %d bytes want %d", len(base.written()), len(part))
	}
	if c.txBytes.Load() != int64(len(part)) {
		t.Fatalf("after timeout: tx=%d want %d", c.txBytes.Load(), len(part))
	}

	rest := hello[20:]
	if n, err := c.Write(rest); err != nil || n != len(rest) {
		t.Fatalf("passthrough write: n=%d err=%v", n, err)
	}
	if !bytes.Equal(base.written(), hello) {
		t.Fatalf("final output mismatch after timeout passthrough")
	}
}

func TestDpiEvasionStreamCloseDuringCollectDoubleCloseAndUnblockFlush(t *testing.T) {
	// Close during collect discards buffer, stops timer, closes underlying, idempotent.
	base := newStreamFakeConn()
	var ft *fakeStreamTimer
	c := newIdentityStreamConn(base, func(d time.Duration, f func()) streamTimer {
		ft = &fakeStreamTimer{fn: f}
		return ft
	})
	hello := wrapTLSRecord(0x01, buildSyntheticClientHelloBody("close.example.test", false, false, 0))
	if _, err := c.Write(hello[:15]); err != nil {
		t.Fatalf("collect write: %v", err)
	}
	if err := c.Close(); err != nil {
		t.Fatalf("first close: %v", err)
	}
	if err := c.Close(); err != nil {
		t.Fatalf("second close: %v", err)
	}
	if base.closeCount.Load() != 1 {
		t.Fatalf("closeCount=%d want 1", base.closeCount.Load())
	}
	if !ft.isStopped() {
		t.Fatalf("expected timer stopped on Close")
	}
	if len(base.written()) != 0 {
		t.Fatalf("expected partial buffer discarded on Close, got %d bytes", len(base.written()))
	}

	// Close must unblock a stuck flush without waiting on streamWriteMu.
	stuckBase := newStreamFakeConn()
	stuckBase.blockCh = make(chan struct{})
	stuckBase.writeEntered = make(chan struct{})
	c2 := newIdentityStreamConn(stuckBase, nil)
	done := make(chan error, 1)
	go func() {
		_, err := c2.Write(hello)
		done <- err
	}()
	<-stuckBase.writeEntered

	closeDone := make(chan error, 1)
	go func() {
		closeDone <- c2.Close()
	}()
	select {
	case err := <-closeDone:
		if err != nil {
			t.Fatalf("close unblocking flush returned err: %v", err)
		}
	case <-time.After(time.Second):
		t.Fatalf("Close blocked waiting on stuck flush")
	}
	select {
	case err := <-done:
		if err == nil {
			t.Fatalf("expected stuck Write to fail after Close")
		}
	case <-time.After(time.Second):
		t.Fatalf("stuck Write did not unblock after Close")
	}
}

func TestDpiEvasionStreamPartialWriteStickyErrorAndDeadline(t *testing.T) {
	hello := wrapTLSRecord(0x01, buildSyntheticClientHelloBody("err.example.test", true, false, 0))

	// Partial writes succeed byte-exact.
	pBase := newStreamFakeConn()
	pBase.partialMax = 7
	pc := newIdentityStreamConn(pBase, nil)
	if n, err := pc.Write(hello); err != nil || n != len(hello) {
		t.Fatalf("partial write: n=%d err=%v", n, err)
	}
	if !bytes.Equal(pBase.written(), hello) || pc.txBytes.Load() != int64(len(hello)) {
		t.Fatalf("partial write mismatch: wire=%d tx=%d want=%d", len(pBase.written()), pc.txBytes.Load(), len(hello))
	}

	// Mid-flush error is sticky and tx == bytes actually on wire.
	errBoom := errors.New("boom")
	eBase := newStreamFakeConn()
	eBase.writeErr = errBoom
	eBase.writeErrAt = 23
	eBase.writeErrSet = true
	ec := newIdentityStreamConn(eBase, nil)
	if _, err := ec.Write(hello); !errors.Is(err, errBoom) {
		t.Fatalf("expected boom on triggering Write, got %v", err)
	}
	if ec.txBytes.Load() != 23 || len(eBase.written()) != 23 {
		t.Fatalf("tx=%d wire=%d want 23", ec.txBytes.Load(), len(eBase.written()))
	}
	if _, err := ec.Write([]byte("more")); !errors.Is(err, errBoom) {
		t.Fatalf("expected sticky boom on next Write, got %v", err)
	}

	// Expired write deadline bounds flush.
	dBase := newStreamFakeConn()
	dc := newIdentityStreamConn(dBase, nil)
	if err := dc.SetWriteDeadline(time.Now().Add(-time.Second)); err != nil {
		t.Fatalf("SetWriteDeadline: %v", err)
	}
	if _, err := dc.Write(hello); !errors.Is(err, os.ErrDeadlineExceeded) {
		t.Fatalf("expected ErrDeadlineExceeded, got %v", err)
	}
	if dc.txBytes.Load() != 0 || len(dBase.written()) != 0 {
		t.Fatalf("expected 0 bytes written on expired deadline, tx=%d wire=%d", dc.txBytes.Load(), len(dBase.written()))
	}
}

func TestDpiEvasionStreamConcurrentWriteCloseTimerRace(t *testing.T) {
	hello := wrapTLSRecord(0x01, buildSyntheticClientHelloBody("race.example.test", true, true, 128))
	for i := 0; i < 40; i++ {
		base := newStreamFakeConn()
		var ftMu sync.Mutex
		var ft *fakeStreamTimer
		c := newIdentityStreamConn(base, func(d time.Duration, f func()) streamTimer {
			ftMu.Lock()
			ft = &fakeStreamTimer{fn: f}
			t := ft
			ftMu.Unlock()
			return t
		})
		var wg sync.WaitGroup
		wg.Add(3)
		go func() {
			defer wg.Done()
			_, _ = c.Write(hello[:25])
			_, _ = c.Write(hello[25:])
		}()
		go func() {
			defer wg.Done()
			ftMu.Lock()
			t := ft
			ftMu.Unlock()
			if t != nil {
				t.fire()
			}
		}()
		go func() {
			defer wg.Done()
			_ = c.Close()
		}()
		wg.Wait()
	}
}

func TestDpiEvasionStreamFuzzSeeds(t *testing.T) {
	seeds := [][]byte{
		{},
		{0x16},
		{0x17, 0x03, 0x03, 0x00, 0x01},
		{0x16, 0x03, 0x00, 0x00, 0x01},
		{0x16, 0x03, 0x01, 0x00, 0x00},
		{0x16, 0x03, 0x01, 0x48, 0x01},
		wrapTLSRecord(0x01, buildSyntheticClientHelloBody("fuzz.example.test", true, true, 0)),
		wrapTLSRecord(0x03, buildSyntheticClientHelloBody("", false, false, 0)),
		wrapTLSRecordsSplit(buildSyntheticClientHelloBody("split.example.test", true, false, 16), 1, 5, 40, 80),
	}
	rng := rand.New(rand.NewSource(42))
	for _, s := range seeds {
		var p clientHelloStreamParser
		_, _, _, _ = p.Feed(s)
		for trim := 0; trim < len(s); trim++ {
			var pt clientHelloStreamParser
			_, _, _, _ = pt.Feed(s[:trim])
		}
		mut := append([]byte(nil), s...)
		for m := 0; m < 16 && len(mut) > 0; m++ {
			mut[rng.Intn(len(mut))] ^= byte(1 + rng.Intn(255))
			var pm clientHelloStreamParser
			_, _, _, _ = pm.Feed(mut)
		}
	}
}

func TestDpiEvasionStreamPoolBufferZeroed(t *testing.T) {
	bp := getStreamBuf()
	*bp = append(*bp, []byte("secret-sni.example.test")...)
	putStreamBuf(bp)
	bp2 := getStreamBuf()
	full := (*bp2)[:cap(*bp2)]
	for i, b := range full {
		if b != 0 {
			t.Fatalf("pooled buffer byte %d not zeroed: 0x%02x", i, b)
		}
	}
	putStreamBuf(bp2)
}

// --- Phase A2: ECH / no-SNI / malformed extension coverage tests ---

func findExtSlice(t *testing.T, hello []byte, targetType uint16) []byte {
	t.Helper()
	p, extEnd := helloExtensionsOffsets(hello)
	for q := p + 2; q+tlsExtensionHeaderSize <= extEnd; {
		et := binary.BigEndian.Uint16(hello[q : q+2])
		el := int(binary.BigEndian.Uint16(hello[q+2 : q+4]))
		if et == targetType {
			return hello[q : q+tlsExtensionHeaderSize+el]
		}
		q += tlsExtensionHeaderSize + el
	}
	return nil
}

func TestDpiEvasionStreamCoverageNoSNIAndECHWithoutOuterSNI(t *testing.T) {
	cases := []struct {
		name       string
		withECH    bool
		wantReason string
	}{
		{name: "no_sni", withECH: false, wantReason: "no_sni"},
		{name: "no_sni_ech", withECH: true, wantReason: "no_sni_ech"},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			hello := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("", true, tc.withECH, 16))
			orig := append([]byte(nil), hello...)
			beforeFallback := statFallback.Value()

			// Clear churn state for deterministic assertion.
			dpiEvasionChurnMu.Lock()
			clear(dpiEvasionChurnTable)
			dpiEvasionChurnMu.Unlock()

			base := newStreamFakeConn()
			c := &decoySniConn{
				Conn:          base,
				host:          "198.51.100.10",
				sni:           "example.test",
				method:        "swap",
				drop:          "ttl",
				ttl:           10,
				openedAt:      time.Now(),
				streamEnabled: true,
				streamTimeout: dpiStreamCollectTimeout,
			}

			// Feed in two splits through real production path (streamFlusher == nil).
			if n, err := c.Write(hello[:17]); err != nil || n != 17 {
				t.Fatalf("part1: n=%d err=%v", n, err)
			}
			if n, err := c.Write(hello[17:]); err != nil || n != len(hello)-17 {
				t.Fatalf("part2: n=%d err=%v", n, err)
			}
			if !c.streamHasMeta.Load() {
				t.Fatalf("expected streamHasMeta=true")
			}
			if rsn, act := classifyStreamCoverage(c.streamMeta); rsn != tc.wantReason || act != "passthrough" {
				t.Fatalf("classifyStreamCoverage=(%q,%q) want (%q,passthrough)", rsn, act, tc.wantReason)
			}
			if !c.coveragePassthrough.Load() || !c.fastPath.Load() {
				t.Fatalf("expected coveragePassthrough=true and fastPath=true")
			}
			if c.attempt.Load() != nil {
				t.Fatalf("expected nil decoyAttempt on passthrough")
			}
			if !bytes.Equal(base.written(), orig) {
				t.Fatalf("passthrough output mismatch: got %d want %d", len(base.written()), len(orig))
			}
			if c.txBytes.Load() != int64(len(orig)) {
				t.Fatalf("txBytes=%d want %d", c.txBytes.Load(), len(orig))
			}
			if statFallback.Value() != beforeFallback {
				t.Fatalf("statFallback incremented on %s passthrough", tc.name)
			}
			if err := c.Close(); err != nil {
				t.Fatalf("Close: %v", err)
			}
			dpiEvasionChurnMu.Lock()
			churnLen := len(dpiEvasionChurnTable)
			dpiEvasionChurnMu.Unlock()
			if churnLen != 0 {
				t.Fatalf("expected zero churn entries on %s passthrough close, got %d", tc.name, churnLen)
			}

			// Verify frag/frag_tcp refuse midpoint cuts when outer SNI is absent.
			if recs, _, _, _, ok := fragmentClientHelloRecords(hello); ok || recs != nil {
				t.Fatalf("expected fragmentClientHelloRecords to refuse %s", tc.name)
			}
			if segs, _, _, _, ok := segmentClientHelloRaw(hello); ok || segs != nil {
				t.Fatalf("expected segmentClientHelloRaw to refuse %s", tc.name)
			}
			capFrag := newStreamFakeConn()
			cf := &decoySniConn{Conn: capFrag, openedAt: time.Now()}
			if n, err := cf.sendFragmentedClientHello(hello, 0, 0); err != nil || n != len(hello) {
				t.Fatalf("sendFragmentedClientHello passthrough: n=%d err=%v", n, err)
			}
			if !bytes.Equal(capFrag.written(), orig) || cf.txBytes.Load() != int64(len(orig)) || cf.attempt.Load() != nil {
				t.Fatalf("frag %s passthrough invariant failed", tc.name)
			}
			capTcp := newStreamFakeConn()
			ct := &decoySniConn{Conn: capTcp, openedAt: time.Now()}
			if n, err := ct.sendTcpSegmentedClientHello(hello, 0, 0, 0); err != nil || n != len(hello) {
				t.Fatalf("sendTcpSegmentedClientHello passthrough: n=%d err=%v", n, err)
			}
			if !bytes.Equal(capTcp.written(), orig) || ct.txBytes.Load() != int64(len(orig)) || ct.attempt.Load() != nil {
				t.Fatalf("frag_tcp %s passthrough invariant failed", tc.name)
			}
		})
	}
}

func TestDpiEvasionStreamCoverageECHWithOuterSNI(t *testing.T) {
	outerSNI := "outer.example.test"
	hello := wrapTLSRecord(0x03, buildSyntheticClientHelloBody(outerSNI, true, true, 16))
	echOrig := append([]byte(nil), findExtSlice(t, hello, dpiStreamExtECH)...)
	if len(echOrig) == 0 {
		t.Fatalf("fixture missing ECH extension")
	}

	var p clientHelloStreamParser
	st, rsn, consumed, meta := p.Feed(hello)
	if st != streamComplete || rsn != streamReasonOK || consumed != len(hello) {
		t.Fatalf("parse: st=%v rsn=%v consumed=%d/%d", st, rsn, consumed, len(hello))
	}
	if covRsn, covAct := classifyStreamCoverage(meta); covRsn != "ech_outer" || covAct != "decoy" {
		t.Fatalf("classifyStreamCoverage=(%q,%q) want (ech_outer,decoy)", covRsn, covAct)
	}

	// Swap plan: same length, swaps only outer SNI, ECH extension bytes identical in real and decoy.
	plan, ok := buildDecoyPlan(hello, "swap", "decoy.test", nil, nil)
	if !ok {
		t.Fatalf("buildDecoyPlan swap failed for ECH+outer SNI")
	}
	if len(plan.real) != len(plan.decoy) || len(plan.real) == 0 {
		t.Fatalf("plan length mismatch: real=%d decoy=%d", len(plan.real), len(plan.decoy))
	}
	if !bytes.Contains(plan.decoy, []byte("decoy.test")) {
		t.Fatalf("decoy missing swapped outer SNI")
	}
	if !bytes.Contains(plan.decoy, echOrig) {
		t.Fatalf("decoy mutated or dropped ECH extension bytes")
	}
	realFull := append(append([]byte(nil), plan.real...), plan.tail...)
	// Reassemble framed TLS Handshake records in real+tail and verify exact byte-for-byte
	// inner payload equality (which guarantees ECH and every byte outside outer SNI are untouched).
	var realPayload []byte
	for off := 0; off < len(realFull); {
		if off+tlsRecordHeaderSize > len(realFull) || realFull[off] != tlsRecordHandshake {
			t.Fatalf("invalid framed record header in real/tail at offset %d", off)
		}
		rLen := int(binary.BigEndian.Uint16(realFull[off+3 : off+5]))
		if off+tlsRecordHeaderSize+rLen > len(realFull) {
			t.Fatalf("truncated framed record in real/tail at offset %d (len=%d)", off, rLen)
		}
		realPayload = append(realPayload, realFull[off+tlsRecordHeaderSize:off+tlsRecordHeaderSize+rLen]...)
		off += tlsRecordHeaderSize + rLen
	}
	if !bytes.Equal(realPayload, hello[tlsRecordHeaderSize:]) {
		t.Fatalf("real/tail inner handshake payload mismatch: got %d want %d", len(realPayload), len(hello)-tlsRecordHeaderSize)
	}
	if !bytes.Contains(realPayload, echOrig) {
		t.Fatalf("real/tail lost or mutated ECH extension bytes")
	}

	// frag: cuts strictly inside outer SNI, ECH extension stays completely contiguous in one record.
	recs, cuts, sniStart, sniEnd, sniOK := fragmentClientHelloRecords(hello)
	if !sniOK || len(recs) < 2 {
		t.Fatalf("expected frag to split ECH+outer SNI at outer SNI, ok=%v recs=%d", sniOK, len(recs))
	}
	for _, cut := range cuts {
		if cut <= sniStart || cut >= sniEnd {
			t.Fatalf("frag cut=%d outside outer SNI (%d,%d)", cut, sniStart, sniEnd)
		}
	}
	foundECHInOneRec := false
	for _, rec := range recs {
		if bytes.Contains(rec[tlsRecordHeaderSize:], echOrig) {
			foundECHInOneRec = true
			break
		}
	}
	if !foundECHInOneRec {
		t.Fatalf("frag split or altered ECH extension bytes")
	}

	// frag_tcp: cuts strictly inside outer SNI, ECH extension stays completely contiguous in one segment.
	segs, tCuts, tStart, tEnd, tOK := segmentClientHelloRaw(hello)
	if !tOK || len(segs) < 2 {
		t.Fatalf("expected frag_tcp to split ECH+outer SNI at outer SNI, ok=%v segs=%d", tOK, len(segs))
	}
	for _, cut := range tCuts {
		if cut <= tStart || cut >= tEnd {
			t.Fatalf("frag_tcp cut=%d outside outer SNI (%d,%d)", cut, tStart, tEnd)
		}
	}
	foundECHInOneSeg := false
	for _, seg := range segs {
		if bytes.Contains(seg, echOrig) {
			foundECHInOneSeg = true
			break
		}
	}
	if !foundECHInOneSeg {
		t.Fatalf("frag_tcp split or altered ECH extension bytes")
	}
}

func TestDpiEvasionStreamCoverageMalformedExtensionFailOpen(t *testing.T) {
	// Build a ClientHello whose extensions length exceeds the handshake body.
	hs := buildSyntheticClientHelloBody("bad.example.test", false, true, 0)
	// Truncate the last 6 bytes without updating record/handshake/ext lengths so it's malformed/truncated.
	truncHS := hs[:len(hs)-6]
	bad := wrapTLSRecord(0x01, truncHS)
	orig := append([]byte(nil), bad...)

	// Direct findTlsSniSpan must never panic.
	_, _, _ = findTlsSniSpan(bad)

	// Truncated extension length inside a complete-length record: force ext header len > remaining.
	good := buildSyntheticClientHelloBody("bad.example.test", false, false, 0)
	// Corrupt SNI extension's extLen to a huge value inside good.
	sniExtPos := bytes.Index(good, []byte{0x00, 0x00, 0x00, 0x15}) // fallback check below
	if sniExtPos < 0 {
		// Find ext_len field directly after compression method (0x01, 0x00).
		if idx := bytes.Index(good, []byte{0x01, 0x00}); idx >= 0 && idx+6 < len(good) {
			sniExtPos = idx + 4
		}
	}
	if sniExtPos >= 0 && sniExtPos+4 <= len(good) {
		binary.BigEndian.PutUint16(good[sniExtPos+2:sniExtPos+4], 0x0500)
	}
	malformed := wrapTLSRecord(0x01, good)
	malOrig := append([]byte(nil), malformed...)

	dpiEvasionChurnMu.Lock()
	clear(dpiEvasionChurnTable)
	dpiEvasionChurnMu.Unlock()

	base := newStreamFakeConn()
	c := &decoySniConn{
		Conn:          base,
		host:          "198.51.100.20",
		sni:           "example.test",
		openedAt:      time.Now(),
		streamEnabled: true,
		streamTimeout: dpiStreamCollectTimeout,
	}
	if n, err := c.Write(malformed); err != nil || n != len(malformed) {
		t.Fatalf("malformed Write: n=%d err=%v", n, err)
	}
	if !c.coveragePassthrough.Load() {
		t.Fatalf("expected coveragePassthrough=true on malformed extension")
	}
	if !bytes.Equal(base.written(), malOrig) {
		t.Fatalf("malformed extension fail-open output mismatch")
	}
	if c.txBytes.Load() != int64(len(malOrig)) {
		t.Fatalf("txBytes=%d want %d", c.txBytes.Load(), len(malOrig))
	}
	if err := c.Close(); err != nil {
		t.Fatalf("Close: %v", err)
	}
	dpiEvasionChurnMu.Lock()
	churnLen := len(dpiEvasionChurnTable)
	dpiEvasionChurnMu.Unlock()
	if churnLen != 0 {
		t.Fatalf("expected zero churn entries on malformed extension close, got %d", churnLen)
	}
	if !bytes.Equal(bad, orig) {
		t.Fatalf("input mutated")
	}
}

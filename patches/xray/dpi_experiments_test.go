//go:build linux

package internet

import (
	"bytes"
	"context"
	"errors"
	"io"
	"net"
	"strings"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

func withDpiExpDebug(t *testing.T) *bytes.Buffer {
	t.Helper()
	var buf bytes.Buffer
	var mu sync.Mutex
	w := ioWriterFunc(func(p []byte) (int, error) {
		mu.Lock()
		defer mu.Unlock()
		return buf.Write(p)
	})
	_ = currentDpiLogLevel()
	prevLvl := dpiEvasionLogLevelVal.Load()
	prevWriter := dpiEvasionDiagWriter.Load()
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	var iw io.Writer = w
	dpiEvasionDiagWriter.Store(&iw)
	t.Cleanup(func() {
		dpiEvasionLogLevelVal.Store(prevLvl)
		dpiEvasionDiagWriter.Store(prevWriter)
	})
	return &buf
}

type ioWriterFunc func([]byte) (int, error)

func (f ioWriterFunc) Write(p []byte) (int, error) { return f(p) }

func TestDpiEvasionExperimentsDefaultOffAndDebugGated(t *testing.T) {
	cfgDef, err := parseDpiEvasionSpec("dns.auto.chatgpt.com")
	if err != nil {
		t.Fatalf("parse default spec: %v", err)
	}
	if cfgDef.tuning.expDialRace || cfgDef.tuning.expReuse || cfgDef.tuning.expKernelDrain {
		t.Fatalf("expected all experiments default off, got race=%t reuse=%t kdrain=%t",
			cfgDef.tuning.expDialRace, cfgDef.tuning.expReuse, cfgDef.tuning.expKernelDrain)
	}
	// prewarm_max remains user tuning (default 0, user-settable to 1..4).
	if cfgDef.tuning.prewarmMaxPerKey != 0 {
		t.Fatalf("expected default prewarm_max=0, got %d", cfgDef.tuning.prewarmMaxPerKey)
	}
	cfgUser, err := parseDpiEvasionSpec("dns.auto.chatgpt.com;prewarm_max=3;exp_race=1;exp_reuse=1;exp_kdrain=1")
	if err != nil {
		t.Fatalf("parse opt-in spec: %v", err)
	}
	if cfgUser.tuning.prewarmMaxPerKey != 3 {
		t.Fatalf("expected user prewarm_max=3 preserved, got %d", cfgUser.tuning.prewarmMaxPerKey)
	}
	if !cfgUser.tuning.expDialRace || !cfgUser.tuning.expReuse || !cfgUser.tuning.expKernelDrain {
		t.Fatalf("expected exp flags parsed true")
	}

	// Non-Debug log level MUST disable all experiments even when flag=true.
	_ = currentDpiLogLevel()
	prevLvl := dpiEvasionLogLevelVal.Load()
	dpiEvasionLogLevelVal.Store(dpiLogWarn)
	defer dpiEvasionLogLevelVal.Store(prevLvl)
	if isDpiExpActive(true) {
		t.Fatalf("experiments must stay off when log level < Debug")
	}
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	if !isDpiExpActive(true) {
		t.Fatalf("experiments should be active when Debug and opted in")
	}
	if isDpiExpActive(false) {
		t.Fatalf("experiments must stay off when opted out even in Debug")
	}
}

func TestDpiEvasionExpDialRaceColdStartAndDecoyOpener(t *testing.T) {
	buf := withDpiExpDebug(t)
	r := newDpiExpDialRace()
	var calls atomic.Int32
	dialFn := func(ctx context.Context, addr string) (net.Conn, error) {
		calls.Add(1)
		c1, c2 := net.Pipe()
		_ = c2.Close()
		return c1, nil
	}

	// Cold start: never races, decoy stays opener.
	c, raced, err := r.dial(context.Background(), true, "198.51.100.1", "198.51.100.1:443", plannerStateColdStart, false, dialFn)
	if err != nil {
		t.Fatalf("cold start dial failed: %v", err)
	}
	_ = c.Close()
	if raced || calls.Load() != 1 {
		t.Fatalf("expected no race on cold start (raced=%t calls=%d)", raced, calls.Load())
	}

	// Even in escalation state, if decoy has NOT failed yet, do not race.
	calls.Store(0)
	c, raced, err = r.dial(context.Background(), true, "198.51.100.1", "198.51.100.1:443", plannerStateEscalation, false, dialFn)
	if err != nil {
		t.Fatalf("decoy-not-failed dial failed: %v", err)
	}
	_ = c.Close()
	if raced || calls.Load() != 1 {
		t.Fatalf("expected no race before decoy failure (raced=%t calls=%d)", raced, calls.Load())
	}

	att, wins, wasted := r.counters.snapshot()
	if att != 2 || wins != 2 || wasted != 0 {
		t.Fatalf("unexpected counters: attempts=%d wins=%d wasted=%d", att, wins, wasted)
	}
	out := buf.String()
	if !strings.Contains(out, "comp=exp-race") || !strings.Contains(out, "attempts=2") || !strings.Contains(out, "wins=2") {
		t.Fatalf("missing exp-race debug counters in log: %s", out)
	}
}

func TestDpiEvasionExpDialRaceCapAndImmediateCancel(t *testing.T) {
	buf := withDpiExpDebug(t)
	r := newDpiExpDialRace()
	// Attempt to raise cap beyond 2 must still be capped at 2.
	r.maxAttempts = 10

	var calls atomic.Int32
	var loserCancelled atomic.Bool
	winnerEntered := make(chan struct{}, 2)
	loserDone := make(chan struct{})

	dialFn := func(ctx context.Context, addr string) (net.Conn, error) {
		idx := calls.Add(1)
		if idx == 1 {
			winnerEntered <- struct{}{}
			c1, c2 := net.Pipe()
			_ = c2.Close()
			return c1, nil
		}
		select {
		case <-ctx.Done():
			loserCancelled.Store(true)
			close(loserDone)
			return nil, ctx.Err()
		case <-time.After(2 * time.Second):
			close(loserDone)
			return nil, errors.New("loser timed out without cancel")
		}
	}

	c, raced, err := r.dial(context.Background(), true, "198.51.100.2", "198.51.100.2:443", plannerStateEscalation, true, dialFn)
	if err != nil {
		t.Fatalf("race dial failed: %v", err)
	}
	_ = c.Close()
	if !raced {
		t.Fatalf("expected raced=true after decoy failure in escalation state")
	}

	select {
	case <-loserDone:
	case <-time.After(500 * time.Millisecond):
		t.Fatalf("loser was not cancelled promptly")
	}
	if !loserCancelled.Load() {
		t.Fatalf("expected loser context to be cancelled immediately")
	}
	if calls.Load() != 2 {
		t.Fatalf("expected hard cap of 2 parallel attempts, got %d", calls.Load())
	}

	att, wins, wasted := r.counters.snapshot()
	if att != 2 || wins != 1 || wasted <= 0 {
		t.Fatalf("unexpected race counters: attempts=%d wins=%d wasted=%d", att, wins, wasted)
	}
	out := buf.String()
	if !strings.Contains(out, "comp=exp-race") || !strings.Contains(out, "raced=true") || !strings.Contains(out, "wasted_bytes=") {
		t.Fatalf("missing exp-race debug log fields: %s", out)
	}
}

func TestDpiEvasionExpReusePoolCapExpiryAndSSLFail(t *testing.T) {
	buf := withDpiExpDebug(t)
	pool := newDpiExpReusePool(80 * time.Millisecond)
	pool.validateFn = func(net.Conn) bool { return true }
	now := time.Now()
	netKey, host, addr, spec := "wlan0|wifi", "198.51.100.3", "198.51.100.3:443", "dns.auto.chatgpt.com;exp_reuse=1"

	// Reject unproven or non-ttl transports.
	c1, c2 := net.Pipe()
	defer c2.Close()
	if pool.put(true, netKey, host, addr, spec, "ttl", false, 1, c1, now) {
		t.Fatalf("must reject unproven transport")
	}
	if pool.put(true, netKey, host, addr, spec, "ipopt", true, 1, c1, now) {
		t.Fatalf("must reject non-ttl drop=ipopt")
	}
	if pool.put(true, netKey, host, addr, spec, "frag", true, 1, c1, now) {
		t.Fatalf("must reject non-ttl drop=frag")
	}
	_ = c1.Close()

	// Accept proven ttl transport, enforce hard cap 1.
	a1, a2 := net.Pipe()
	defer a2.Close()
	b1, b2 := net.Pipe()
	defer b2.Close()
	if !pool.put(true, netKey, host, addr, spec, "ttl", true, 1, a1, now) {
		t.Fatalf("expected proven ttl transport accepted")
	}
	if pool.put(true, netKey, host, addr, spec, "ttl", true, 1, b1, now) {
		t.Fatalf("expected cap 1 to reject second transport")
	}
	_ = b1.Close()
	if pool.size() != 1 {
		t.Fatalf("expected pool size 1, got %d", pool.size())
	}

	// Hit before expiry succeeds.
	got, ok := pool.take(true, netKey, host, addr, spec, 1, now.Add(20*time.Millisecond))
	if !ok || got == nil {
		t.Fatalf("expected cache hit before idle expiry")
	}
	_ = got.Close()

	// Idle expiry discards.
	e1, e2 := net.Pipe()
	defer e2.Close()
	if !pool.put(true, netKey, host, addr, spec, "ttl", true, 1, e1, now) {
		t.Fatalf("expected put for expiry test")
	}
	if got, ok := pool.take(true, netKey, host, addr, spec, 1, now.Add(100*time.Millisecond)); ok || got != nil {
		t.Fatalf("expected idle-expired conn discarded")
	}

	// SSL failure discards immediately.
	s1, s2 := net.Pipe()
	defer s2.Close()
	if !pool.put(true, netKey, host, addr, spec, "ttl", true, 1, s1, now) {
		t.Fatalf("expected put for ssl-fail test")
	}
	pool.onSSLFail(netKey, host)
	if pool.size() != 0 {
		t.Fatalf("expected pool drained on ssl-fail, got size %d", pool.size())
	}

	att, wins, wasted := pool.counters.snapshot()
	if att != 2 || wins != 1 || wasted <= 0 {
		t.Fatalf("unexpected reuse counters: attempts=%d wins=%d wasted=%d", att, wins, wasted)
	}
	out := buf.String()
	if !strings.Contains(out, "comp=exp-reuse") || !strings.Contains(out, "reason=ssl_fail") || !strings.Contains(out, "reason=idle_expired") {
		t.Fatalf("missing exp-reuse debug logs: %s", out)
	}
}

func TestDpiEvasionExpKernelDrainPrototype(t *testing.T) {
	buf := withDpiExpDebug(t)

	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatalf("listen loopback: %v", err)
	}
	defer ln.Close()

	srvDone := make(chan struct{})
	go func() {
		defer close(srvDone)
		conn, err := ln.Accept()
		if err != nil {
			return
		}
		defer conn.Close()
		tmp := make([]byte, 256)
		_, _ = conn.Read(tmp)
	}()

	cli, err := net.DialTimeout("tcp", ln.Addr().String(), time.Second)
	if err != nil {
		t.Fatalf("dial loopback: %v", err)
	}
	defer cli.Close()

	sc := unwrapSyscallConn(cli)
	if sc == nil {
		t.Fatalf("loopback TCP conn missing syscall.Conn")
	}
	raw, err := sc.SyscallConn()
	if err != nil {
		t.Fatalf("SyscallConn: %v", err)
	}

	k := &dpiExpKernelDrain{}
	ok, werr := k.wait(true, raw, 20*time.Millisecond, 5*time.Millisecond, time.Now(), time.Now().Add(time.Second), nil, tcpBaseline{}, false, 128)
	if werr != nil || !ok {
		t.Fatalf("expected kernel drain success on loopback, got ok=%t err=%v", ok, werr)
	}
	_ = cli.Close()
	<-srvDone

	att, wins, _ := k.counters.snapshot()
	if att != 1 || wins != 1 {
		t.Fatalf("unexpected kdrain counters: attempts=%d wins=%d", att, wins)
	}
	out := buf.String()
	if !strings.Contains(out, "comp=exp-kdrain") || !strings.Contains(out, "kdrain_us=") || !strings.Contains(out, "settle_us=") || !strings.Contains(out, "delta_us=") {
		t.Fatalf("missing exp-kdrain measurement fields in log: %s", out)
	}
}

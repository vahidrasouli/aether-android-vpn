//go:build linux

package internet

import (
	"bytes"
	"context"
	"net"
	"net/netip"
	"syscall"
	"testing"
	"time"

	"golang.org/x/sys/unix"
)

type fakeIPv6RawConn struct {
	controlCalls int
}

func (f *fakeIPv6RawConn) Control(fn func(fd uintptr)) error {
	f.controlCalls++
	return nil
}

func (f *fakeIPv6RawConn) Read(fn func(fd uintptr) (done bool)) error  { return nil }
func (f *fakeIPv6RawConn) Write(fn func(fd uintptr) (done bool)) error { return nil }

type fakeIPv6SyscallConn struct {
	*streamFakeConn
	raw syscall.RawConn
}

func (f *fakeIPv6SyscallConn) SyscallConn() (syscall.RawConn, error) {
	return f.raw, nil
}

func (f *fakeIPv6SyscallConn) RemoteAddr() net.Addr {
	return &net.TCPAddr{IP: net.ParseIP("2001:db8::443"), Port: 443}
}

func TestDpiEvasionIPv6HopLimitSockOptAndInapplicableIPOpt(t *testing.T) {
	lvl6, opt6 := ttlSockOpt(true)
	if lvl6 != unix.IPPROTO_IPV6 || opt6 != unix.IPV6_UNICAST_HOPS {
		t.Fatalf("ttlSockOpt(true)=(%d,%d) want (IPPROTO_IPV6,IPV6_UNICAST_HOPS)", lvl6, opt6)
	}
	lvl4, opt4 := ttlSockOpt(false)
	if lvl4 != unix.IPPROTO_IP || opt4 != unix.IP_TTL {
		t.Fatalf("ttlSockOpt(false)=(%d,%d) want (IPPROTO_IP,IP_TTL)", lvl4, opt4)
	}

	// Defense-in-depth: sendDecoyAndSwapCtxWithTuning rejects ipopt+ipv6 before any sockopt.
	raw := &fakeIPv6RawConn{}
	dummy := []byte{1, 2, 3, 4}
	_, _, _, queued, _, _, _, err := sendDecoyAndSwapCtxWithTuning(time.Time{}, nil, raw, "2001:db8::443", dummy, dummy, "ipopt", 10, true, defaultDpiEvasionTuning())
	if err == nil || queued || raw.controlCalls != 0 {
		t.Fatalf("expected immediate ipopt+ipv6 error with 0 control calls, got err=%v queued=%v calls=%d", err, queued, raw.controlCalls)
	}

	// decoySniConn.spoof degrades ipopt on IPv6 to honest byte-exact passthrough (no fallback/churn, exact tx).
	hello := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("v6.example.test", true, false, 0))
	orig := append([]byte(nil), hello...)
	beforeFallback := statFallback.Value()

	dpiEvasionChurnMu.Lock()
	clear(dpiEvasionChurnTable)
	dpiEvasionChurnMu.Unlock()

	base := &fakeIPv6SyscallConn{
		streamFakeConn: newStreamFakeConn(),
		raw:            &fakeIPv6RawConn{},
	}
	c := &decoySniConn{
		Conn:          base,
		sc:            base,
		raw:           base.raw,
		ipv6:          true,
		host:          "2001:db8::443",
		sni:           "v6.example.test",
		drop:          "ipopt",
		method:        "swap",
		ttl:           10,
		openedAt:      time.Now(),
		streamEnabled: true,
		streamTimeout: dpiStreamCollectTimeout,
	}

	if n, err := c.Write(hello); err != nil || n != len(hello) {
		t.Fatalf("Write ipopt+ipv6: n=%d err=%v", n, err)
	}
	if !c.coveragePassthrough.Load() || !c.fastPath.Load() {
		t.Fatalf("expected coveragePassthrough=true and fastPath=true on ipopt+ipv6")
	}
	if c.attempt.Load() != nil {
		t.Fatalf("expected nil attempt on ipopt+ipv6 passthrough")
	}
	if statFallback.Value() != beforeFallback {
		t.Fatalf("statFallback incremented on ipopt+ipv6 passthrough")
	}
	if !bytes.Equal(base.written(), orig) || c.txBytes.Load() != int64(len(orig)) {
		t.Fatalf("ipopt+ipv6 passthrough mismatch: wire=%d tx=%d want=%d", len(base.written()), c.txBytes.Load(), len(orig))
	}
	if err := c.Close(); err != nil {
		t.Fatalf("Close: %v", err)
	}
	dpiEvasionChurnMu.Lock()
	churnLen := len(dpiEvasionChurnTable)
	dpiEvasionChurnMu.Unlock()
	if churnLen != 0 {
		t.Fatalf("expected zero churn entries on ipopt+ipv6 passthrough close, got %d", churnLen)
	}
}

func TestDpiEvasionIPv6PerFamilyCacheAndSNIHintsIsolation(t *testing.T) {
	// Sticky target and pinned IP isolation between IPv4 and IPv6 for same host/domain.
	now := time.Now()
	v4 := netip.MustParseAddr("198.51.100.1")
	v6 := netip.MustParseAddr("2001:db8::1")
	setStickyTargetIPForFamily("dual.example.test", false, v4, netip.Addr{}, now)
	setStickyTargetIPForFamily("dual.example.test", true, v6, netip.Addr{}, now)

	gotV4, okV4, _ := getStickyTargetIPForFamily("dual.example.test", false, now)
	gotV6, okV6, _ := getStickyTargetIPForFamily("dual.example.test", true, now)
	if !okV4 || gotV4 != v4 || !okV6 || gotV6 != v6 {
		t.Fatalf("sticky isolation failed: v4=(%v,%v) v6=(%v,%v)", gotV4, okV4, gotV6, okV6)
	}

	dpiEvasionIPCacheMu.Lock()
	clear(dpiEvasionPinnedIP)
	dpiEvasionIPCacheMu.Unlock()
	pickedV4, ok1 := pickDpiEvasionAddrForDomain("dual.example.test", []netip.Addr{v4, v6}, false)
	pickedV6, ok2 := pickDpiEvasionAddrForDomain("dual.example.test", []netip.Addr{v4, v6}, true)
	if !ok1 || pickedV4 != v4 || !ok2 || pickedV6 != v6 {
		t.Fatalf("pinned family isolation failed: v4=(%v,%v) v6=(%v,%v)", pickedV4, ok1, pickedV6, ok2)
	}

	// sniHints isolation between IPv4 and IPv6 on the same (iface, netType).
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	dpiEvasionNetMu.Lock()
	origIface, origNetType := dpiEvasionLastIface, dpiEvasionLastNetType
	dpiEvasionLastIface = "wlan0"
	dpiEvasionLastNetType = "wifi"
	dpiEvasionNetMu.Unlock()
	defer func() {
		dpiEvasionNetMu.Lock()
		dpiEvasionLastIface = origIface
		dpiEvasionLastNetType = origNetType
		dpiEvasionNetMu.Unlock()
	}()

	// Record an IPv4 measurement with SNI hint (ttl should become <= 10-2=8 or measured).
	dpiEvasionDropCache.recordMeasuredForSNICapped("198.51.100.2", "dual.example.test", 12, 10)
	// Query an unmeasured IPv6 address for the SAME SNI and SAME (iface, netType): must NOT inherit IPv4 sniHint.
	_, v6TTL, v6Hops := dpiEvasionDropCache.pickDropWithHopsForSNI("2001:db8::2", "dual.example.test", "auto", 10, true, false)
	if v6Hops != 0 || v6TTL != 10 {
		t.Fatalf("IPv6 entry poisoned by IPv4 sniHint: hops=%d ttl=%d want hops=0 ttl=10", v6Hops, v6TTL)
	}
	// Verify IPv4 key still carries the hint for another IPv4 address.
	_, _, v4Hops := dpiEvasionDropCache.pickDropWithHopsForSNI("198.51.100.99", "dual.example.test", "auto", 10, false, false)
	if v4Hops != 12 {
		t.Fatalf("expected IPv4 sniHint preserved with hops=12, got %d", v4Hops)
	}
}

func TestDpiEvasionIPv6BracketedHostPortAndPrewarmKeyIsolation(t *testing.T) {
	isTCP, ipv6 := isTcpRemoteAddr(&net.TCPAddr{IP: net.ParseIP("2001:db8::10"), Port: 443})
	if !isTCP || !ipv6 {
		t.Fatalf("expected isTCP=true ipv6=true for TCPAddr IPv6, got %v %v", isTCP, ipv6)
	}
	host, ip := remoteHostIP(&net.TCPAddr{IP: net.ParseIP("2001:db8::10"), Port: 443})
	if host != "2001:db8::10" || !ip.Is6() {
		t.Fatalf("remoteHostIP IPv6=(%q,%v)", host, ip)
	}

	if got := prewarmFamilyForAddr("[2001:db8::10]:443"); got != "v6" {
		t.Fatalf("prewarmFamilyForAddr bracketed v6=%q want v6", got)
	}
	if got := prewarmFamilyForAddr("198.51.100.10:443"); got != "v4" {
		t.Fatalf("prewarmFamilyForAddr v4=%q want v4", got)
	}
	if got := prewarmFamilyForAddr("example.test:443"); got != "host" {
		t.Fatalf("prewarmFamilyForAddr host=%q want host", got)
	}

	pool := newPrewarmConnPool()
	k4 := prewarmKey{netKey: "wlan0|wifi", host: "dual.example.test", family: prewarmFamilyForAddr("198.51.100.10:443")}
	k6 := prewarmKey{netKey: "wlan0|wifi", host: "dual.example.test", family: prewarmFamilyForAddr("[2001:db8::10]:443")}
	if k4 == k6 {
		t.Fatalf("expected distinct prewarmKey for v4 and v6")
	}
	dialNoop := func(context.Context, string) (net.Conn, error) { return newStreamFakeConn(), nil }
	pool.registerDialer("wlan0|wifi", "dual.example.test", "198.51.100.10:443", "auto.example.test", 1, dialNoop)
	pool.registerDialer("wlan0|wifi", "dual.example.test", "[2001:db8::10]:443", "auto.example.test", 1, dialNoop)
	if len(pool.strategies) != 2 {
		t.Fatalf("expected 2 isolated prewarm strategies (v4 & v6), got %d", len(pool.strategies))
	}
}

func TestDpiEvasionIPv6StreamCoverageAndExactTx(t *testing.T) {
	noSNI := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("", false, false, 0))
	base := &fakeIPv6SyscallConn{streamFakeConn: newStreamFakeConn(), raw: &fakeIPv6RawConn{}}
	c := &decoySniConn{
		Conn:          base,
		sc:            base,
		raw:           base.raw,
		ipv6:          true,
		host:          "2001:db8::443",
		sni:           "v6.example.test",
		drop:          "ttl",
		method:        "swap",
		ttl:           10,
		openedAt:      time.Now(),
		streamEnabled: true,
		streamTimeout: dpiStreamCollectTimeout,
	}
	if n, err := c.Write(noSNI[:12]); err != nil || n != 12 {
		t.Fatalf("part1: n=%d err=%v", n, err)
	}
	if n, err := c.Write(noSNI[12:]); err != nil || n != len(noSNI)-12 {
		t.Fatalf("part2: n=%d err=%v", n, err)
	}
	if !bytes.Equal(base.written(), noSNI) || c.txBytes.Load() != int64(len(noSNI)) {
		t.Fatalf("IPv6 no-SNI passthrough mismatch: wire=%d tx=%d want=%d", len(base.written()), c.txBytes.Load(), len(noSNI))
	}
	if !c.coveragePassthrough.Load() || c.attempt.Load() != nil {
		t.Fatalf("expected coveragePassthrough=true and nil attempt on IPv6 no-SNI")
	}
}

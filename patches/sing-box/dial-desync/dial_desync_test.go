//go:build linux

package dialer

import (
	"bytes"
	"context"
	"encoding/binary"
	"errors"
	"net"
	"net/netip"
	"sync"
	"syscall"
	"testing"
)

func buildTestClientHello(sni string, sidLen int) []byte {
	sniBytes := []byte(sni)
	sniExt := make([]byte, 9+len(sniBytes))
	binary.BigEndian.PutUint16(sniExt[0:2], 0)
	binary.BigEndian.PutUint16(sniExt[2:4], uint16(5+len(sniBytes)))
	binary.BigEndian.PutUint16(sniExt[4:6], uint16(3+len(sniBytes)))
	sniExt[6] = 0
	binary.BigEndian.PutUint16(sniExt[7:9], uint16(len(sniBytes)))
	copy(sniExt[9:], sniBytes)

	padding := make([]byte, 24)
	exts := append(sniExt, padding...)

	body := make([]byte, 0, 160)
	body = append(body, 0x03, 0x03) // version
	body = append(body, make([]byte, 32)...)
	body = append(body, byte(sidLen))
	if sidLen > 0 {
		body = append(body, bytes.Repeat([]byte{0x42}, sidLen)...)
	}
	body = append(body, 0x00, 0x02, 0x13, 0x01) // cipher suites
	body = append(body, 0x01, 0x00)             // compression
	extLen := make([]byte, 2)
	binary.BigEndian.PutUint16(extLen, uint16(len(exts)))
	body = append(body, extLen...)
	body = append(body, exts...)

	hs := make([]byte, 4+len(body))
	hs[0] = tlsHandshakeClientHello
	hs[1] = byte(len(body) >> 16)
	hs[2] = byte(len(body) >> 8)
	hs[3] = byte(len(body))
	copy(hs[4:], body)

	rec := make([]byte, 5+len(hs))
	rec[0] = tlsRecordHandshake
	rec[1], rec[2] = 0x03, 0x01
	binary.BigEndian.PutUint16(rec[3:5], uint16(len(hs)))
	copy(rec[5:], hs)
	return rec
}

func TestParseDialDesyncSpec(t *testing.T) {
	if cfg, err := parseDialDesyncSpec("off"); err != nil || cfg != nil {
		t.Fatalf("expected nil for off, got cfg=%v err=%v", cfg, err)
	}
	cfg, err := parseDialDesyncSpec("mode=decoy_sni;sni=chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.mode != dialDesyncDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != 10 {
		t.Fatalf("unexpected decoy_sni config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=auto;ttl=auto")
	if err != nil || cfg == nil || cfg.sni != dialDesyncDefaultSni || cfg.ttl != dialDesyncDefaultTtl {
		t.Fatalf("unexpected auto decoy_sni config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=dns.auto.chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.dnsRedirect || cfg.drop != "auto" {
		t.Fatalf("unexpected dns.auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=dns.chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.dnsRedirect || cfg.drop != "auto" {
		t.Fatalf("unexpected dns.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=chatgpt.com;ttl=10;dns=1")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.dnsRedirect {
		t.Fatalf("unexpected dns=1 config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("auto.chatgpt.com")
	if err != nil || cfg == nil || cfg.mode != dialDesyncDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != dialDesyncDefaultTtl || cfg.dnsRedirect {
		t.Fatalf("unexpected auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("dns.auto.chatgpt.com")
	if err != nil || cfg == nil || cfg.mode != dialDesyncDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != dialDesyncDefaultTtl || !cfg.dnsRedirect {
		t.Fatalf("unexpected direct dns.auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("strict.swap.17.example.com")
	if err != nil || cfg == nil || !cfg.strict || cfg.method != "swap" || cfg.ttl != 17 || cfg.sni != "example.com" {
		t.Fatalf("unexpected strict.swap.17 config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=chatgpt.com;ttl=12;method=get;drop=ipopt")
	if err != nil || cfg == nil || cfg.method != "get" || cfg.drop != "ipopt" || cfg.ttl != 12 {
		t.Fatalf("unexpected method=get drop=ipopt config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("hex.1603010004aabbccdd")
	if err != nil || cfg == nil || cfg.method != "hex" || len(cfg.raw) != 9 {
		t.Fatalf("unexpected hex config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=0x1603010004aabbccdd;method=hex")
	if err != nil || cfg == nil || cfg.method != "hex" || len(cfg.raw) != 9 {
		t.Fatalf("unexpected kv hex config: %+v err=%v", cfg, err)
	}
	if _, err := parseDialDesyncSpec("embed.ipopt.chatgpt.com"); err == nil {
		t.Fatalf("expected error for embed with ipopt drop mode")
	}
	cfg, err = parseDialDesyncSpec("oob.0,_,0")
	if err != nil || cfg == nil || cfg.mode != dialDesyncTcpOob || len(cfg.steps) != 3 || !cfg.steps[1].passthrough {
		t.Fatalf("unexpected shorthand oob config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("ttl.1,10")
	if err != nil || cfg == nil || cfg.mode != dialDesyncTtl || len(cfg.steps) != 2 || cfg.steps[0].value != 1 || cfg.steps[1].value != 10 {
		t.Fatalf("unexpected shorthand ttl config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=oob;spec=0,_,0")
	if err != nil || cfg == nil || cfg.mode != dialDesyncTcpOob || len(cfg.steps) != 3 || !cfg.steps[1].passthrough {
		t.Fatalf("unexpected oob config: %+v err=%v", cfg, err)
	}
	if _, err := parseDialDesyncSpec("mode=ttl;spec=0"); err == nil {
		t.Fatalf("expected error for ttl=0")
	}
	if _, err := parseDialDesyncSpec("mode=decoy_sni;sni=192.168.1.1"); err == nil {
		t.Fatalf("expected error for raw IP decoy domain")
	}
}

func TestBuildDecoySwapPlanLengthPreserving(t *testing.T) {
	// Shorter decoy SNI ("a.co" vs "example.org") must pad with spare extension, not ".aaa".
	rec := buildTestClientHello("example.org", 32)
	realPart, decoyPart, tailPart, ok := buildDecoySwapPlan(rec, "a.co")
	if !ok {
		t.Fatalf("expected decoy swap plan (shorter SNI) to succeed")
	}
	if len(realPart) != len(decoyPart) {
		t.Fatalf("realPart (%d) and decoyPart (%d) length mismatch", len(realPart), len(decoyPart))
	}
	if !bytes.Contains(decoyPart, []byte("a.co")) || bytes.Contains(decoyPart, []byte("a.co.a")) {
		t.Fatalf("expected clean shorter decoy SNI without .aaa padding")
	}
	if _, _, validSni := findTlsSniSpan(decoyPart); !validSni {
		t.Fatalf("decoy ClientHello SNI extension became invalid after swap")
	}
	if len(tailPart) == 0 {
		t.Fatalf("expected trailing record bytes")
	}

	// Longer decoy SNI ("sub.example.com" vs "x.io") must shrink session ID cleanly.
	recShort := buildTestClientHello("x.io", 32)
	realPart2, decoyPart2, _, ok2 := buildDecoySwapPlan(recShort, "sub.example.com")
	if !ok2 {
		t.Fatalf("expected decoy swap plan (longer SNI) to succeed")
	}
	if len(realPart2) != len(decoyPart2) {
		t.Fatalf("realPart2 (%d) and decoyPart2 (%d) length mismatch", len(realPart2), len(decoyPart2))
	}
	if !bytes.Contains(decoyPart2, []byte("sub.example.com")) {
		t.Fatalf("decoyPart2 missing longer decoy SNI")
	}
	if _, _, validSni := findTlsSniSpan(decoyPart2); !validSni {
		t.Fatalf("decoy ClientHello SNI extension became invalid after session-ID shrink")
	}
}

func TestBuildRequestAndHexPlans(t *testing.T) {
	rec := buildTestClientHello("example.org", 16)
	getPlan, ok := buildDecoyPlan(rec, "get", "chatgpt.com", nil, nil)
	if !ok || getPlan.how != "get" || !bytes.HasPrefix(getPlan.decoy, []byte("GET / HTTP/1.1\r\nHost: chatgpt.com\r\n")) {
		t.Fatalf("unexpected get plan: ok=%v how=%s", ok, getPlan.how)
	}
	if len(getPlan.real) != len(getPlan.decoy) {
		t.Fatalf("get plan length mismatch: real=%d decoy=%d", len(getPlan.real), len(getPlan.decoy))
	}

	postPlan, ok := buildDecoyPlan(rec, "post", "chatgpt.com", nil, nil)
	if !ok || postPlan.how != "post" || !bytes.HasPrefix(postPlan.decoy, []byte("POST /api HTTP/1.1\r\nHost: chatgpt.com\r\n")) {
		t.Fatalf("unexpected post plan: ok=%v how=%s", ok, postPlan.how)
	}

	rawHex := []byte{0x16, 0x03, 0x01, 0x00, 0x04, 0xaa, 0xbb, 0xcc, 0xdd}
	hexPlan, ok := buildDecoyPlan(rec, "hex", "hex", rawHex, nil)
	if !ok || hexPlan.how != "hex" || len(hexPlan.real) != len(rawHex) || len(hexPlan.decoy) != len(rawHex) {
		t.Fatalf("unexpected hex plan: ok=%v how=%s real=%d decoy=%d", ok, hexPlan.how, len(hexPlan.real), len(hexPlan.decoy))
	}
}

func TestSecondHelloDetection(t *testing.T) {
	rec := buildTestClientHello("example.org", 0)
	if at := secondHelloAt(rec); at != 0 {
		t.Fatalf("expected offset 0 for bare ClientHello, got %d", at)
	}
	ccs := []byte{0x14, 0x03, 0x03, 0x00, 0x01, 0x01}
	if !isChangeCipherSpec(ccs) {
		t.Fatalf("expected CCS record detection")
	}
	if at := secondHelloAt(append(ccs, rec...)); at != 6 {
		t.Fatalf("expected offset 6 after CCS, got %d", at)
	}
}

type fakeWrappedConn struct {
	net.Conn
}

func (f fakeWrappedConn) Upstream() any { return f.Conn }

type fakeSyscallConn struct {
	net.Conn
}

func (f fakeSyscallConn) SyscallConn() (syscall.RawConn, error) { return nil, nil }

func TestUnwrapSyscallConn(t *testing.T) {
	c1, c2 := net.Pipe()
	defer c1.Close()
	defer c2.Close()

	if sc := unwrapSyscallConn(c1); sc != nil {
		t.Fatalf("expected nil for net.Pipe, got %T", sc)
	}
	wrapped := fakeWrappedConn{Conn: fakeSyscallConn{Conn: c1}}
	if sc := unwrapSyscallConn(wrapped); sc == nil {
		t.Fatalf("expected unwrapped syscall.Conn through Upstream()")
	}
}

func TestResolveDialDesyncTarget(t *testing.T) {
	origGlobal := dialDesyncGlobal
	origOnce := dialDesyncOnce
	origLookup := dialDesyncLookupIP
	defer func() {
		dialDesyncGlobal = origGlobal
		dialDesyncOnce = origOnce
		dialDesyncLookupIP = origLookup
		dialDesyncDnsCacheMu.Lock()
		dialDesyncDnsCache = make(map[string]desyncDnsCacheEntry)
		dialDesyncDnsCacheMu.Unlock()
	}()

	resetCache := func() {
		dialDesyncDnsCacheMu.Lock()
		dialDesyncDnsCache = make(map[string]desyncDnsCacheEntry)
		dialDesyncDnsCacheMu.Unlock()
	}

	// auto.chatgpt.com (dnsRedirect=false) must NOT redirect destination IP.
	dialDesyncOnce = sync.Once{}
	dialDesyncOnce.Do(func() {})
	dialDesyncGlobal = &dialDesyncConfig{mode: dialDesyncDecoySni, sni: "chatgpt.com", ttl: 10, drop: "auto", dnsRedirect: false}
	lookupCalled := false
	dialDesyncLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		lookupCalled = true
		return []netip.Addr{netip.MustParseAddr("172.64.155.209")}, nil
	}
	if _, ok := resolveDialDesyncTarget(context.Background(), "1.2.3.4:443", false); ok || lookupCalled {
		t.Fatalf("expected no redirect and no DNS lookup when dnsRedirect=false")
	}

	// dns.auto.chatgpt.com (dnsRedirect=true) redirects to resolved matching-family IP.
	resetCache()
	dialDesyncGlobal = &dialDesyncConfig{mode: dialDesyncDecoySni, sni: "chatgpt.com", ttl: 10, drop: "auto", dnsRedirect: true}
	dialDesyncLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		if domain != "chatgpt.com" {
			t.Fatalf("unexpected lookup domain %q", domain)
		}
		return []netip.Addr{
			netip.MustParseAddr("2606:4700::6812:202f"),
			netip.MustParseAddr("172.64.155.209"),
		}, nil
	}
	if ip, ok := resolveDialDesyncTarget(context.Background(), "1.2.3.4:443", false); !ok || ip.String() != "172.64.155.209" {
		t.Fatalf("expected IPv4 redirect 172.64.155.209, got ok=%v ip=%v", ok, ip)
	}
	if ip, ok := resolveDialDesyncTarget(context.Background(), "[2001:db8::1]:443", true); !ok || ip.String() != "2606:4700::6812:202f" {
		t.Fatalf("expected IPv6 redirect 2606:4700::6812:202f, got ok=%v ip=%v", ok, ip)
	}

	// DNS failure cleanly falls back to original destination.
	resetCache()
	dialDesyncLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		return nil, errors.New("dns timeout")
	}
	if _, ok := resolveDialDesyncTarget(context.Background(), "1.2.3.4:443", false); ok {
		t.Fatalf("expected fallback (ok=false) when DNS lookup fails")
	}
}

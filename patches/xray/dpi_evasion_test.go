//go:build linux

package internet

import (
	"bytes"
	"context"
	"encoding/binary"
	"errors"
	"io"
	"net"
	"net/netip"
	"os"
	"path/filepath"
	"runtime"
	"strings"
	"sync"
	"sync/atomic"
	"syscall"
	"testing"
	"time"

	"golang.org/x/sys/unix"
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

func TestDpiEvasionParseDpiEvasionSpec(t *testing.T) {
	if cfg, err := parseDpiEvasionSpec("off"); err != nil || cfg != nil {
		t.Fatalf("expected nil for off, got cfg=%v err=%v", cfg, err)
	}
	cfg, err := parseDpiEvasionSpec("mode=decoy_sni;sni=chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.mode != dpiEvasionDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != 10 {
		t.Fatalf("unexpected decoy_sni config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=auto;ttl=auto")
	if err != nil || cfg == nil || cfg.sni != dpiEvasionDefaultSni || cfg.ttl != dpiEvasionDefaultTtl {
		t.Fatalf("unexpected auto decoy_sni config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=dns.auto.chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.dnsRedirect || cfg.drop != "auto" {
		t.Fatalf("unexpected dns.auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=dns.chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.dnsRedirect || cfg.drop != "auto" {
		t.Fatalf("unexpected dns.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=chatgpt.com;ttl=10;dns=1")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.dnsRedirect {
		t.Fatalf("unexpected dns=1 config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("auto.chatgpt.com")
	if err != nil || cfg == nil || cfg.mode != dpiEvasionDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != dpiEvasionDefaultTtl || cfg.dnsRedirect {
		t.Fatalf("unexpected auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("dns.auto.chatgpt.com")
	if err != nil || cfg == nil || cfg.mode != dpiEvasionDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != dpiEvasionDefaultTtl || !cfg.dnsRedirect {
		t.Fatalf("unexpected direct dns.auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("strict.swap.17.example.com")
	if err != nil || cfg == nil || !cfg.strict || cfg.method != "swap" || cfg.ttl != 17 || cfg.sni != "example.com" {
		t.Fatalf("unexpected strict.swap.17 config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=chatgpt.com;ttl=12;method=get;drop=ipopt")
	if err != nil || cfg == nil || cfg.method != "get" || cfg.drop != "ipopt" || cfg.ttl != 12 {
		t.Fatalf("unexpected method=get drop=ipopt config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("hex.1603010004aabbccdd")
	if err != nil || cfg == nil || cfg.method != "hex" || len(cfg.raw) != 9 {
		t.Fatalf("unexpected hex config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=0x1603010004aabbccdd;method=hex")
	if err != nil || cfg == nil || cfg.method != "hex" || len(cfg.raw) != 9 {
		t.Fatalf("unexpected kv hex config: %+v err=%v", cfg, err)
	}
	if _, err := parseDpiEvasionSpec("embed.ipopt.chatgpt.com"); err == nil {
		t.Fatalf("expected error for embed with ipopt drop mode")
	}
	cfg, err = parseDpiEvasionSpec("oob.0,_,0")
	if err != nil || cfg == nil || cfg.mode != dpiEvasionTcpOob || len(cfg.steps) != 3 || !cfg.steps[1].passthrough {
		t.Fatalf("unexpected shorthand oob config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("ttl.1,10")
	if err != nil || cfg == nil || cfg.mode != dpiEvasionTtl || len(cfg.steps) != 2 || cfg.steps[0].value != 1 || cfg.steps[1].value != 10 {
		t.Fatalf("unexpected shorthand ttl config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=oob;spec=0,_,0")
	if err != nil || cfg == nil || cfg.mode != dpiEvasionTcpOob || len(cfg.steps) != 3 || !cfg.steps[1].passthrough {
		t.Fatalf("unexpected oob config: %+v err=%v", cfg, err)
	}
	if _, err := parseDpiEvasionSpec("mode=ttl;spec=0"); err == nil {
		t.Fatalf("expected error for ttl=0")
	}
	if _, err := parseDpiEvasionSpec("mode=decoy_sni;sni=192.168.1.1"); err == nil {
		t.Fatalf("expected error for raw IP decoy domain")
	}
	cfg, err = parseDpiEvasionSpec("clienthello.auto.chatgpt.com")
	if err != nil || cfg == nil || cfg.method != "hello" || cfg.sni != "chatgpt.com" || cfg.drop != "auto" {
		t.Fatalf("unexpected clienthello alias config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("fullhello.12.chatgpt.com")
	if err != nil || cfg == nil || cfg.method != "swap" || cfg.ttl != 12 || cfg.sni != "chatgpt.com" {
		t.Fatalf("unexpected fullhello alias config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=chatgpt.com;method=clienthello")
	if err != nil || cfg == nil || cfg.method != "hello" {
		t.Fatalf("unexpected kv clienthello alias config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDpiEvasionSpec("mode=decoy_sni;sni=chatgpt.com;method=fullhello")
	if err != nil || cfg == nil || cfg.method != "swap" {
		t.Fatalf("unexpected kv fullhello alias config: %+v err=%v", cfg, err)
	}
}

func TestDpiEvasionBuildDecoySwapPlanLengthPreserving(t *testing.T) {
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

func TestDpiEvasionBuildRequestAndHexPlans(t *testing.T) {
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

func TestDpiEvasionSecondHelloDetection(t *testing.T) {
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

func TestDpiEvasionUnwrapSyscallConn(t *testing.T) {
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

func TestDpiEvasionResolveDpiEvasionTarget(t *testing.T) {
	origLookup := dpiEvasionLookupIP
	defer func() {
		dpiEvasionLookupIP = origLookup
		dpiEvasionDnsCacheMu.Lock()
		dpiEvasionDnsCache = make(map[string]dpiEvasionDnsCacheEntry)
		dpiEvasionDnsCacheMu.Unlock()
	}()

	resetCache := func() {
		dpiEvasionDnsCacheMu.Lock()
		dpiEvasionDnsCache = make(map[string]dpiEvasionDnsCacheEntry)
		dpiEvasionDnsCacheMu.Unlock()
	}

	// auto.chatgpt.com (dnsRedirect=false) must NOT redirect destination IP.
	lookupCalled := false
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		lookupCalled = true
		return []netip.Addr{netip.MustParseAddr("172.64.155.209")}, nil
	}
	if _, ok := resolveDpiEvasionTarget(context.Background(), "1.2.3.4:443", false, "auto.chatgpt.com"); ok || lookupCalled {
		t.Fatalf("expected no redirect and no DNS lookup when dnsRedirect=false")
	}

	// empty spec must NOT redirect even if DISCOVERED_DPI_EVASION is set.
	t.Setenv(dpiEvasionEnvVar, "dns.auto.chatgpt.com")
	if _, ok := resolveDpiEvasionTarget(context.Background(), "1.2.3.4:443", false, ""); ok || lookupCalled {
		t.Fatalf("expected no redirect and no DNS lookup when spec is empty")
	}

	// dns.auto.chatgpt.com (dnsRedirect=true) redirects to resolved matching-family IP.
	resetCache()
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		if domain != "chatgpt.com" {
			t.Fatalf("unexpected lookup domain %q", domain)
		}
		return []netip.Addr{
			netip.MustParseAddr("2606:4700::6812:202f"),
			netip.MustParseAddr("172.64.155.209"),
		}, nil
	}
	if ip, ok := resolveDpiEvasionTarget(context.Background(), "1.2.3.4:443", false, "dns.auto.chatgpt.com"); !ok || ip.String() != "172.64.155.209" {
		t.Fatalf("expected IPv4 redirect 172.64.155.209, got ok=%v ip=%v", ok, ip)
	}
	if ip, ok := resolveDpiEvasionTarget(context.Background(), "[2001:db8::1]:443", true, "dns.auto.chatgpt.com"); !ok || ip.String() != "2606:4700::6812:202f" {
		t.Fatalf("expected IPv6 redirect 2606:4700::6812:202f, got ok=%v ip=%v", ok, ip)
	}

	// DNS failure cleanly falls back to original destination.
	resetCache()
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		return nil, errors.New("dns timeout")
	}
	if _, ok := resolveDpiEvasionTarget(context.Background(), "1.2.3.4:443", false, "dns.auto.chatgpt.com"); ok {
		t.Fatalf("expected fallback (ok=false) when DNS lookup fails")
	}
}

func TestDpiEvasionEmptySpecIgnoresEnv(t *testing.T) {
	t.Setenv(dpiEvasionEnvVar, "dns.auto.chatgpt.com")
	if cfg := loadDpiEvasionConfig(""); cfg != nil {
		t.Fatalf("expected nil config for empty spec even with env set, got %+v", cfg)
	}
	if cfg := loadDpiEvasionConfig("   "); cfg != nil {
		t.Fatalf("expected nil config for whitespace spec even with env set, got %+v", cfg)
	}
	if cfg := loadDpiEvasionConfig("off"); cfg != nil {
		t.Fatalf("expected nil config for off spec, got %+v", cfg)
	}
}

func TestDpiEvasionLogLevelsAndDiagSuppression(t *testing.T) {
	origLvl := dpiEvasionLogLevelVal.Load()
	origInit := dpiEvasionLogInitOnce
	dpiEvasionLogMu.Lock()
	origLogState := dpiEvasionLogState
	dpiEvasionLogState = make(map[string]*dpiEvasionLogBucket)
	dpiEvasionLogMu.Unlock()
	defer func() {
		dpiEvasionLogLevelVal.Store(origLvl)
		dpiEvasionLogInitOnce = origInit
		dpiEvasionLogMu.Lock()
		dpiEvasionLogState = origLogState
		dpiEvasionLogMu.Unlock()
	}()

	capture := func(fn func()) string {
		origStderr := os.Stderr
		r, w, err := os.Pipe()
		if err != nil {
			t.Fatalf("os.Pipe failed: %v", err)
		}
		os.Stderr = w
		fn()
		_ = w.Close()
		os.Stderr = origStderr
		b, _ := io.ReadAll(r)
		_ = r.Close()
		return string(b)
	}

	dpiEvasionLogInitOnce = sync.Once{}
	dpiEvasionLogInitOnce.Do(func() {})

	// Below debug: ttl-pick and conn-trace must be suppressed.
	dpiEvasionLogLevelVal.Store(dpiLogWarn)
	outWarn := capture(func() {
		logDpiEvasionDiag("ttl-pick", "host=1.1.1.1 final_eff_ttl=10")
		logDpiEvasionDiag("conn-trace", "conn_id=1 stage=confirmed_close")
	})
	if outWarn != "" {
		t.Fatalf("expected diag logs suppressed at warn, got: %q", outWarn)
	}

	// At debug: both must be emitted.
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	outDebug := capture(func() {
		logDpiEvasionDiag("ttl-pick", "host=1.1.1.1 final_eff_ttl=10")
		logDpiEvasionDiag("conn-trace", "conn_id=1 stage=confirmed_close")
	})
	if !strings.Contains(outDebug, "comp=ttl-pick") || !strings.Contains(outDebug, "comp=conn-trace") {
		t.Fatalf("expected ttl-pick and conn-trace at debug, got: %q", outDebug)
	}

	// Anomaly bucket ssl-fail must be throttled after 5 events and report suppressed count.
	dpiEvasionLogLevelVal.Store(dpiLogWarn)
	outThrottle := capture(func() {
		for i := 0; i < 8; i++ {
			logDpiEvasionThrottled("ssl-fail", "dst_ip=1.2.3.4 i=%d", i)
		}
	})
	if got := strings.Count(outThrottle, "comp=ssl-fail"); got != 5 {
		t.Fatalf("expected 5 ssl-fail lines before suppression, got %d in:\n%s", got, outThrottle)
	}
	// Advance window and verify suppressed count summary appears.
	dpiEvasionLogMu.Lock()
	dpiEvasionLogState["ssl-fail"].last = time.Now().Add(-dpiEvasionSummaryWindow - time.Second)
	dpiEvasionLogMu.Unlock()
	outSummary := capture(func() {
		logDpiEvasionThrottled("ssl-fail", "dst_ip=1.2.3.4 i=8")
	})
	if !strings.Contains(outSummary, "suppressed=3") || !strings.Contains(outSummary, "count=4") {
		t.Fatalf("expected suppressed=3 count=4 summary, got: %q", outSummary)
	}
}

func buildTestServerHello(sid []byte) []byte {
	body := make([]byte, 0, 40+len(sid))
	body = append(body, 0x03, 0x03) // legacy version
	body = append(body, make([]byte, 32)...)
	body = append(body, byte(len(sid)))
	body = append(body, sid...)
	body = append(body, 0x13, 0x01, 0x00) // cipher suite + compression

	hs := make([]byte, 4+len(body))
	hs[0] = tlsHandshakeServerHello
	hs[1] = byte(len(body) >> 16)
	hs[2] = byte(len(body) >> 8)
	hs[3] = byte(len(body))
	copy(hs[4:], body)

	rec := make([]byte, 5+len(hs))
	rec[0] = tlsRecordHandshake
	rec[1], rec[2] = 0x03, 0x03
	binary.BigEndian.PutUint16(rec[3:5], uint16(len(hs)))
	copy(rec[5:], hs)
	return rec
}

func TestDpiEvasionDropCacheAdaptiveLoop(t *testing.T) {
	dc := newTTLCache(2)

	// Unprivileged-safe auto defaults to ttl + configured TTL.
	if drop, ttl := dc.pickDrop("1.2.3.4", "auto", 10, false, true); drop != "ttl" || ttl != 10 {
		t.Fatalf("expected auto default ttl=10, got drop=%s ttl=%d", drop, ttl)
	}
	// Explicit drop/ttl overrides bypass cache.
	if drop, ttl := dc.pickDrop("1.2.3.4", "ipopt", 15, false, true); drop != "ipopt" || ttl != 15 {
		t.Fatalf("expected explicit ipopt/15, got drop=%s ttl=%d", drop, ttl)
	}

	// reached records gone++ and lowers TTL margin by 1 down to floor 1.
	if next, adj := dc.reached("1.2.3.4", "ttl", 10); next != 9 || !adj {
		t.Fatalf("expected ttl margin 10->9 adjusted=true, got next=%d adj=%t", next, adj)
	}
	if drop, ttl := dc.pickDrop("1.2.3.4", "auto", 10, false, true); drop != "ttl" || ttl != 9 {
		t.Fatalf("expected cached ttl=9, got drop=%s ttl=%d", drop, ttl)
	}
	if next, _ := dc.reached("1.2.3.4", "ttl", 1); next != 1 {
		t.Fatalf("expected ttl floor 1, got %d", next)
	}
	// After hitting ttlFailLimit (2) reached/gone verdicts, ttl is struck -> ipopt.
	if drop, _ := dc.pickDrop("1.2.3.4", "auto", 10, false, true); drop != "ipopt" {
		t.Fatalf("expected ttl struck after gone>=2 and fallback to ipopt, got %s", drop)
	}
	dc.forgive("1.2.3.4")

	// worked clears consecutive ttl failures.
	if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "ttl", true, false, true); nextDrop != "ttl" || fellBack || forgiven {
		t.Fatalf("expected first failure to stay on ttl, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
	dc.worked("1.2.3.4", "ttl", 9)
	for i := 0; i < ttlStrikeLimit-1; i++ {
		if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "ttl", true, false, true); nextDrop != "ttl" || fellBack || forgiven {
			t.Fatalf("expected failure %d/%d after worked to stay on ttl, got next=%s fellBack=%t forgiven=%t", i+1, ttlStrikeLimit, nextDrop, fellBack, forgiven)
		}
	}

	// ttlStrikeLimit-th consecutive ttl failure falls back: ttl -> ipopt (IPv4 auto).
	if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "ttl", true, false, true); nextDrop != "ipopt" || !fellBack || forgiven {
		t.Fatalf("expected fallback to ipopt, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
	if drop, _ := dc.pickDrop("1.2.3.4", "auto", 10, false, true); drop != "ipopt" {
		t.Fatalf("expected picked drop=ipopt after fallback, got %s", drop)
	}
	// IPv6 skips ipopt and advances to md5 when supported.
	if drop, _ := dc.pickDrop("1.2.3.4", "auto", 10, true, true); drop != "md5" {
		t.Fatalf("expected IPv6 auto to advance to md5 when supported, got %s", drop)
	}

	// Repeated ipopt failures advance to md5 when md5OK=true.
	for i := 0; i < ttlStrikeLimit-1; i++ {
		if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "ipopt", true, false, true); nextDrop != "ipopt" || fellBack || forgiven {
			t.Fatalf("expected ipopt failure %d/%d to stay on ipopt, got next=%s fellBack=%t forgiven=%t", i+1, ttlStrikeLimit, nextDrop, fellBack, forgiven)
		}
	}
	if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "ipopt", true, false, true); nextDrop != "md5" || !fellBack || forgiven {
		t.Fatalf("expected fallback to md5, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
	// Repeated md5 failures when ttl and ipopt are struck trigger forgive() reset while preserving learned ttl.
	for i := 0; i < ttlStrikeLimit-1; i++ {
		if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "md5", true, false, true); nextDrop != "md5" || fellBack || forgiven {
			t.Fatalf("expected md5 failure %d/%d to stay on md5, got next=%s fellBack=%t forgiven=%t", i+1, ttlStrikeLimit, nextDrop, fellBack, forgiven)
		}
	}
	if nextDrop, fellBack, forgiven := dc.failedWithCaps("1.2.3.4", "md5", true, false, true); nextDrop != "ttl" || fellBack || !forgiven {
		t.Fatalf("expected forgive reset after ttl/ipopt/md5 all struck, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
	if drop, ttl := dc.pickDrop("1.2.3.4", "auto", 10, false, true); drop != "ttl" || ttl != 8 {
		t.Fatalf("expected drop=ttl with decremented learned ttl=8 after forgive, got drop=%s ttl=%d", drop, ttl)
	}

	// Neighbor subnet seeding (/24 IPv4, /48 IPv6) marks entry as guessed.
	dc.recordMeasured("198.51.100.1", 12)
	_, neighborTtl := dc.pickDrop("198.51.100.42", "auto", 10, false, true)
	wantNeighborTtl := computeInitialEffTTL(10, 12)
	if neighborTtl != wantNeighborTtl {
		t.Fatalf("expected /24 neighbor TTL %d, got %d", wantNeighborTtl, neighborTtl)
	}
	dc.mu.Lock()
	guessed := dc.entries["198.51.100.42"].guessed
	dc.mu.Unlock()
	if !guessed {
		t.Fatalf("expected neighbor-seeded entry to be marked guessed=true")
	}

	// Singleflight busy channel prevents duplicate leaders.
	leader, done := dc.acquireBusy("198.51.100.1")
	if !leader {
		t.Fatalf("expected first acquireBusy caller to become leader")
	}
	done()

	// Explicit forgive resets strikes/failures and decrements learned ttl by 1.
	dc.reached("2.2.2.2", "ttl", 8)
	dc.forgive("2.2.2.2")
	if drop, ttl := dc.pickDrop("2.2.2.2", "auto", 10, false, true); drop != "ttl" || ttl != 6 {
		t.Fatalf("expected drop=ttl with decremented ttl=6 after explicit forgive, got drop=%s ttl=%d", drop, ttl)
	}

	// Bounded cache eviction (max = 2).
	dc.reached("10.0.0.1", "ttl", 10)
	dc.reached("10.0.0.2", "ttl", 10)
	dc.reached("10.0.0.3", "ttl", 10)
	dc.mu.Lock()
	nEntries := len(dc.entries)
	dc.mu.Unlock()
	if nEntries > 2 {
		t.Fatalf("expected ttlCache size <= 2, got %d", nEntries)
	}
}

func TestDpiEvasionTlsSessionIdAndInspectServerHello(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(8)
	defer func() { dpiEvasionDropCache = origCache }()

	decoySid := bytes.Repeat([]byte{0xAB}, 16)
	realSid := bytes.Repeat([]byte{0x42}, 16)
	shDecoy := buildTestServerHello(decoySid)
	if got, ok := tlsSessionID(shDecoy, tlsHandshakeServerHello); !ok || !bytes.Equal(got, decoySid) {
		t.Fatalf("expected extracted decoy sid, got ok=%t len=%d", ok, len(got))
	}

	c1, c2 := net.Pipe()
	defer c1.Close()
	defer c2.Close()

	// Echoing decoy session ID marks reached and lowers cached TTL.
	conn := &decoySniConn{Conn: c1, host: "198.51.100.1", sni: "chatgpt.com", ttl: 10, drop: "ttl"}
	att := &decoyAttempt{host: "198.51.100.1", sni: "chatgpt.com", drop: "ttl", ttl: 10, decoySid: decoySid, realSid: realSid}
	conn.inspectServerHello(shDecoy, att)
	if !conn.reached.Load() {
		t.Fatalf("expected decoy reach detection when ServerHello echoes decoy session ID")
	}
	if _, ttl := dpiEvasionDropCache.pick("198.51.100.1", "auto", 10, false); ttl != 9 {
		t.Fatalf("expected TTL adjusted to 9 after decoy reached, got %d", ttl)
	}

	// Echoing real session ID must NOT mark decoy as reached.
	conn2 := &decoySniConn{Conn: c1, host: "198.51.100.2", sni: "chatgpt.com", ttl: 10, drop: "ttl"}
	att2 := &decoyAttempt{host: "198.51.100.2", sni: "chatgpt.com", drop: "ttl", ttl: 10, decoySid: decoySid, realSid: realSid}
	conn2.inspectServerHello(buildTestServerHello(realSid), att2)
	if conn2.reached.Load() {
		t.Fatalf("did not expect decoy reach detection when ServerHello echoes real session ID")
	}
}

func TestDpiEvasionIsLikelySameNetwork(t *testing.T) {
	resolved := []netip.Addr{
		netip.MustParseAddr("172.64.155.209"),
		netip.MustParseAddr("2606:4700:3030::6815:1001"),
	}
	if !isLikelySameNetwork(netip.MustParseAddr("172.64.155.10"), resolved) {
		t.Fatalf("expected same IPv4 /24 to match")
	}
	if !isLikelySameNetwork(netip.MustParseAddr("2606:4700:3030::dead:beef"), resolved) {
		t.Fatalf("expected same IPv6 /48 to match")
	}
	if isLikelySameNetwork(netip.MustParseAddr("198.51.100.42"), resolved) {
		t.Fatalf("expected unrelated IPv4 not to match")
	}
}

func TestDpiEvasionSearchHop(t *testing.T) {
	// Target hop distance = 11 -> coarse {4,6,12}, then binary search between 6 and 12.
	hops, ok := searchHop(func(ttl int) (bool, bool) {
		return ttl >= 11, true
	})
	if !ok || hops != 11 {
		t.Fatalf("expected hops=11 ok=true, got hops=%d ok=%t", hops, ok)
	}
	// Target beyond hopLast (30) must return ok=false.
	if _, ok := searchHop(func(ttl int) (bool, bool) {
		return ttl >= 35, true
	}); ok {
		t.Fatalf("expected ok=false when target exceeds hopLast=%d", hopLast)
	}
	// Probe failure must abort cleanly.
	if _, ok := searchHop(func(ttl int) (bool, bool) {
		return false, false
	}); ok {
		t.Fatalf("expected ok=false on probe error")
	}
}

func TestDpiEvasionFreshHelloSpansIncludesKeyShareExt51(t *testing.T) {
	hello, err := smallDecoyHello("chatgpt.com")
	if err != nil {
		t.Fatalf("smallDecoyHello failed: %v", err)
	}
	spans := freshHelloSpans(hello)
	// Must contain random (32B), session_id, AND at least one key_share (ext 51) entry.
	if len(spans) < 3 {
		t.Fatalf("expected >= 3 fresh spans (random, session_id, key_share ext 51), got %d", len(spans))
	}
	foundKeyShare := false
	p, end := helloExtensionsOffsets(hello)
	for q := p + 2; q+tlsExtensionHeaderSize <= end; q += tlsExtensionHeaderSize + int(binary.BigEndian.Uint16(hello[q+2:q+4])) {
		if binary.BigEndian.Uint16(hello[q:q+2]) != 51 {
			continue
		}
		extStart := q + tlsExtensionHeaderSize
		extEnd := extStart + int(binary.BigEndian.Uint16(hello[q+2:q+4]))
		for _, sp := range spans {
			if sp[0] >= extStart && sp[1] <= extEnd {
				foundKeyShare = true
				break
			}
		}
	}
	if !foundKeyShare {
		t.Fatalf("expected freshHelloSpans to include TLS extension 51 (key_share)")
	}
}

func TestDpiEvasionForeignAddressAndCache(t *testing.T) {
	origLookup := dpiEvasionLookupIP
	defer func() {
		dpiEvasionLookupIP = origLookup
		dpiEvasionDnsCacheMu.Lock()
		dpiEvasionDnsCache = make(map[string]dpiEvasionDnsCacheEntry)
		dpiEvasionDnsCacheMu.Unlock()
		foreignSeenMu.Lock()
		foreignSeen = make(map[string]time.Time)
		foreignSeenMu.Unlock()
	}()

	dpiEvasionDnsCacheMu.Lock()
	dpiEvasionDnsCache = make(map[string]dpiEvasionDnsCacheEntry)
	dpiEvasionDnsCacheMu.Unlock()
	foreignSeenMu.Lock()
	foreignSeen = make(map[string]time.Time)
	foreignSeenMu.Unlock()

	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		return []netip.Addr{netip.MustParseAddr("172.64.155.209")}, nil
	}
	if !foreignAddress(context.Background(), "chatgpt.com", netip.MustParseAddr("198.51.100.42")) {
		t.Fatalf("expected unrelated target to be flagged foreign")
	}
	// Repeat check hits foreignSeen cache and returns false (already warned).
	if foreignAddress(context.Background(), "chatgpt.com", netip.MustParseAddr("198.51.100.42")) {
		t.Fatalf("expected cached target in foreignSeen not to trigger again")
	}
	// Same /24 is not foreign.
	if foreignAddress(context.Background(), "chatgpt.com", netip.MustParseAddr("172.64.155.10")) {
		t.Fatalf("expected same /24 target not to be flagged foreign")
	}
	// Verify foreignSeen obeys cap 1024.
	for i := 0; i < foreignSeenMax+10; i++ {
		foreignSeenMu.Lock()
		foreignSeen["fill|"+string(rune(i))] = time.Now().Add(time.Minute)
		foreignSeenMu.Unlock()
	}
	_ = foreignAddress(context.Background(), "chatgpt.com", netip.MustParseAddr("203.0.113.9"))
	foreignSeenMu.Lock()
	sz := len(foreignSeen)
	foreignSeenMu.Unlock()
	if sz > foreignSeenMax {
		t.Fatalf("expected foreignSeen size <= %d, got %d", foreignSeenMax, sz)
	}
}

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

func TestDpiEvasionCustomDNSResolverFallback(t *testing.T) {
	// Android always appends 1.1.1.1:53 and 8.8.8.8:53 after any DISCOVERED_DNS_SERVERS entries.
	gotAndroidDefault := dpiEvasionDNSServers("android", "")
	if len(gotAndroidDefault) != 2 || gotAndroidDefault[0] != "1.1.1.1:53" || gotAndroidDefault[1] != "8.8.8.8:53" {
		t.Fatalf("unexpected android default DNS servers: %v", gotAndroidDefault)
	}
	gotAndroidEnv := dpiEvasionDNSServers("android", "9.9.9.9, 1.1.1.1:53; 2606:4700:4700::1111")
	if len(gotAndroidEnv) != 4 || gotAndroidEnv[0] != "9.9.9.9:53" || gotAndroidEnv[1] != "1.1.1.1:53" || gotAndroidEnv[2] != "[2606:4700:4700::1111]:53" || gotAndroidEnv[3] != "8.8.8.8:53" {
		t.Fatalf("unexpected android env DNS servers: %v", gotAndroidEnv)
	}
	// Non-Android with empty env leaves list empty so net.DefaultResolver is used.
	if gotLinux := dpiEvasionDNSServers("linux", ""); len(gotLinux) != 0 {
		t.Fatalf("expected empty server list on linux without env, got %v", gotLinux)
	}

	// Verify lookupDpiEvasionIPs tries configured servers in order and falls back cleanly.
	origResolve := dpiEvasionResolveWithServer
	t.Setenv(dpiEvasionDnsServersEnvVar, "198.51.100.53, 203.0.113.53:5353")
	defer func() { dpiEvasionResolveWithServer = origResolve }()

	var tried []string
	dpiEvasionResolveWithServer = func(ctx context.Context, server, domain string) ([]netip.Addr, error) {
		tried = append(tried, server)
		if domain != "chatgpt.com" {
			t.Fatalf("unexpected domain %q", domain)
		}
		if server == "198.51.100.53:53" {
			return nil, errors.New("connection refused")
		}
		return []netip.Addr{netip.MustParseAddr("172.64.155.209")}, nil
	}
	addrs, err := lookupDpiEvasionIPs(context.Background(), "chatgpt.com")
	if err != nil || len(addrs) != 1 || addrs[0].String() != "172.64.155.209" {
		t.Fatalf("expected fallback resolution 172.64.155.209, got addrs=%v err=%v", addrs, err)
	}
	if len(tried) != 2 || tried[0] != "198.51.100.53:53" || tried[1] != "203.0.113.53:5353" {
		t.Fatalf("unexpected resolver attempt order: %v", tried)
	}

	// Verify newDpiEvasionResolver sets PreferGo and overrides destination server address.
	r := newDpiEvasionResolver("1.1.1.1:53")
	if !r.PreferGo || r.Dial == nil {
		t.Fatalf("expected PreferGo=true and non-nil Dial on custom resolver")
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

func TestDpiEvasionRTTTimerClamping(t *testing.T) {
	// Unavailable RTT keeps exact defaults.
	if got, ok := rttFromTCPInfo(nil); ok || got != 0 {
		t.Fatalf("expected (0, false) for nil TCPInfo, got (%v, %t)", got, ok)
	}
	if got, ok := rttFromTCPInfo(&unix.TCPInfo{Rtt: 0}); ok || got != 0 {
		t.Fatalf("expected (0, false) for zero Rtt, got (%v, %t)", got, ok)
	}
	if got, ok := rttFromTCPInfo(&unix.TCPInfo{Rtt: 20000, Rttvar: 5000}); !ok || got != 25*time.Millisecond {
		t.Fatalf("expected (25ms, true), got (%v, %t)", got, ok)
	}
	if got := rttPollInterval(0, 5*time.Millisecond); got != 5*time.Millisecond {
		t.Fatalf("expected fallback 5ms for unavailable RTT, got %v", got)
	}
	if got := rttHopWait(0); got != hopWait {
		t.Fatalf("expected default hopWait %v for unavailable RTT, got %v", hopWait, got)
	}
	if got := rttSettleDuration(0); got != dpiEvasionSettleMin {
		t.Fatalf("expected default settle %v for unavailable RTT, got %v", dpiEvasionSettleMin, got)
	}

	// Low RTT clamps to minimums.
	if got := rttPollInterval(4*time.Millisecond, time.Millisecond); got != 20*time.Millisecond {
		t.Fatalf("expected low-RTT poll clamped to 20ms, got %v", got)
	}
	if got := rttHopWait(4 * time.Millisecond); got != 400*time.Millisecond {
		t.Fatalf("expected low-RTT hopWait clamped to 400ms, got %v", got)
	}
	if got := rttSettleDuration(2 * time.Millisecond); got != dpiEvasionSettleMin {
		t.Fatalf("expected low-RTT settle clamped to %v, got %v", dpiEvasionSettleMin, got)
	}

	// Mid RTT scales linearly inside bounds.
	if got := rttPollInterval(160*time.Millisecond, time.Millisecond); got != 40*time.Millisecond {
		t.Fatalf("expected 160ms RTT poll 40ms, got %v", got)
	}
	if got := rttHopWait(160 * time.Millisecond); got != 580*time.Millisecond {
		t.Fatalf("expected 160ms RTT hopWait 580ms, got %v", got)
	}
	if got := rttSettleDuration(160 * time.Millisecond); got != 40*time.Millisecond {
		t.Fatalf("expected 160ms RTT settle 40ms (rtt/4), got %v", got)
	}

	// High RTT clamps to maximums.
	if got := rttPollInterval(1200*time.Millisecond, time.Millisecond); got != 100*time.Millisecond {
		t.Fatalf("expected high-RTT poll clamped to 100ms, got %v", got)
	}
	if got := rttHopWait(1200 * time.Millisecond); got != 2500*time.Millisecond {
		t.Fatalf("expected high-RTT hopWait clamped to 2500ms, got %v", got)
	}
	if got := rttSettleDuration(1200 * time.Millisecond); got != dpiEvasionSettleMax {
		t.Fatalf("expected high-RTT settle clamped to %v, got %v", dpiEvasionSettleMax, got)
	}
}

func TestDpiEvasionDNSLookupSingleflight(t *testing.T) {
	origLookup := dpiEvasionLookupIP
	defer func() {
		dpiEvasionLookupIP = origLookup
		dpiEvasionDnsCacheMu.Lock()
		dpiEvasionDnsCache = make(map[string]dpiEvasionDnsCacheEntry)
		dpiEvasionDnsCacheMu.Unlock()
		dpiEvasionDnsFlightMu.Lock()
		dpiEvasionDnsFlights = make(map[string]*dpiEvasionDnsFlight)
		dpiEvasionDnsFlightMu.Unlock()
	}()

	dpiEvasionDnsCacheMu.Lock()
	dpiEvasionDnsCache = make(map[string]dpiEvasionDnsCacheEntry)
	dpiEvasionDnsCacheMu.Unlock()
	dpiEvasionDnsFlightMu.Lock()
	dpiEvasionDnsFlights = make(map[string]*dpiEvasionDnsFlight)
	dpiEvasionDnsFlightMu.Unlock()

	var calls atomic.Int32
	started := make(chan struct{})
	release := make(chan struct{})
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		if calls.Add(1) == 1 {
			close(started)
		}
		<-release
		return []netip.Addr{netip.MustParseAddr("172.64.155.209")}, nil
	}

	const workers = 10
	var wg sync.WaitGroup
	errs := make([]error, workers)
	results := make([]string, workers)

	// Start leader first so it definitely enters the stub.
	wg.Add(1)
	go func() {
		defer wg.Done()
		addrs, err := lookupDpiEvasionIPsCached(context.Background(), "singleflight.example")
		errs[0] = err
		if len(addrs) > 0 {
			results[0] = addrs[0].String()
		}
	}()
	<-started

	// Launch waiting callers that must coalesce onto the single in-flight lookup.
	for i := 1; i < workers; i++ {
		i := i
		wg.Add(1)
		go func() {
			defer wg.Done()
			addrs, err := lookupDpiEvasionIPsCached(context.Background(), "singleflight.example")
			errs[i] = err
			if len(addrs) > 0 {
				results[i] = addrs[0].String()
			}
		}()
	}

	// Verify a cancelled waiter returns context.Canceled cleanly without failing the leader.
	cancelCtx, cancel := context.WithCancel(context.Background())
	cancel()
	if _, err := lookupDpiEvasionIPsCached(cancelCtx, "singleflight.example"); !errors.Is(err, context.Canceled) {
		t.Fatalf("expected context.Canceled for cancelled waiter, got %v", err)
	}

	close(release)
	wg.Wait()

	if got := calls.Load(); got != 1 {
		t.Fatalf("expected exactly 1 upstream DNS lookup, got %d", got)
	}
	for i := 0; i < workers; i++ {
		if errs[i] != nil || results[i] != "172.64.155.209" {
			t.Fatalf("worker %d unexpected result=%q err=%v", i, results[i], errs[i])
		}
	}

	// Subsequent call hits the 30s cache without another lookup.
	if addrs, err := lookupDpiEvasionIPsCached(context.Background(), "singleflight.example"); err != nil || len(addrs) != 1 || addrs[0].String() != "172.64.155.209" {
		t.Fatalf("unexpected cached lookup addrs=%v err=%v", addrs, err)
	}
	if got := calls.Load(); got != 1 {
		t.Fatalf("expected cache hit to keep call count at 1, got %d", got)
	}
}

func TestDpiEvasionTryAcquireBusy(t *testing.T) {
	dc := newTTLCache(8)
	done1, ok1 := dc.tryAcquireBusy("198.51.100.1:443")
	if !ok1 || done1 == nil {
		t.Fatalf("expected first caller to acquire leadership")
	}

	start := time.Now()
	done2, ok2 := dc.tryAcquireBusy("198.51.100.1:443")
	if ok2 || done2 != nil {
		t.Fatalf("expected second caller to be rejected non-blockingly")
	}
	if elapsed := time.Since(start); elapsed > 50*time.Millisecond {
		t.Fatalf("expected non-blocking tryAcquireBusy, took %v", elapsed)
	}

	// Independent host can still acquire concurrently.
	doneOther, okOther := dc.tryAcquireBusy("198.51.100.2:443")
	if !okOther || doneOther == nil {
		t.Fatalf("expected independent host to acquire leadership")
	}
	doneOther()

	// Releasing first host allows a new leader.
	done1()
	done3, ok3 := dc.tryAcquireBusy("198.51.100.1:443")
	if !ok3 || done3 == nil {
		t.Fatalf("expected caller to acquire leadership after release")
	}
	done3()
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

func drainSharedDecoyMemfdPool() {
	for {
		select {
		case <-sharedDecoyMemfdPool:
		default:
			return
		}
	}
}

func TestDpiEvasionSharedDecoyBufferPool(t *testing.T) {
	// Drain any leftover items first and on exit.
	drainSharedDecoyMemfdPool()
	defer drainSharedDecoyMemfdPool()

	// Reusable pooled slot must be returned to the bounded channel on clean release.
	reusable := &sharedDecoyBuffer{
		mem:    make([]byte, dpiEvasionMemfdPoolSize),
		size:   128,
		memfd:  999, // sentinel fd; never closed when returned to pool
		pipe:   [2]int{-1, -1},
		pooled: true,
	}
	reusable.release()
	if reusable.size != 0 {
		t.Fatalf("expected released pooled buffer size reset to 0, got %d", reusable.size)
	}
	select {
	case got := <-sharedDecoyMemfdPool:
		if got != reusable {
			t.Fatalf("expected pooled buffer to be reused from bounded channel pool")
		}
	default:
		t.Fatalf("expected pooled buffer in bounded channel pool")
	}

	// Discarded slot must NOT be returned to the pool and must reset state.
	discarded := &sharedDecoyBuffer{
		mem:     nil, // avoid munmap on synthetic slice
		size:    64,
		memfd:   -1,
		pipe:    [2]int{-1, -1},
		pooled:  true,
		discard: true,
	}
	discarded.release()
	select {
	case v := <-sharedDecoyMemfdPool:
		t.Fatalf("expected discarded buffer not to be returned to pool, got %v", v)
	default:
	}
	if discarded.size != 0 || discarded.memfd != -1 {
		t.Fatalf("expected discarded buffer fields reset, got size=%d memfd=%d", discarded.size, discarded.memfd)
	}
}

func TestDpiEvasionBackoffAndOutqnsdHelpers(t *testing.T) {
	// Hop backoff sequence: 5 -> 10 -> 20 -> 40 -> 80 -> 80ms.
	hopSeq := []time.Duration{
		5 * time.Millisecond,
		10 * time.Millisecond,
		20 * time.Millisecond,
		40 * time.Millisecond,
		80 * time.Millisecond,
		80 * time.Millisecond,
	}
	cur := dpiEvasionHopBackoffInit
	for i, want := range hopSeq {
		if cur != want {
			t.Fatalf("hop backoff step %d: want %v, got %v", i, want, cur)
		}
		cur = expBackoffStep(cur, dpiEvasionHopBackoffMax)
	}

	// Wait-loop backoff sequence: 1 -> 2 -> 4 -> 8 -> 16 -> 16ms.
	waitSeq := []time.Duration{
		1 * time.Millisecond,
		2 * time.Millisecond,
		4 * time.Millisecond,
		8 * time.Millisecond,
		16 * time.Millisecond,
		16 * time.Millisecond,
	}
	cur = dpiEvasionPollInterval
	for i, want := range waitSeq {
		if cur != want {
			t.Fatalf("wait backoff step %d: want %v, got %v", i, want, cur)
		}
		cur = expBackoffStep(cur, dpiEvasionPollMaxBackoff)
	}

	// Deadline capping.
	if got := cappedWait(40*time.Millisecond, 12*time.Millisecond); got != 12*time.Millisecond {
		t.Fatalf("expected cappedWait 12ms, got %v", got)
	}
	if got := cappedWait(10*time.Millisecond, 25*time.Millisecond); got != 10*time.Millisecond {
		t.Fatalf("expected cappedWait 10ms, got %v", got)
	}
	if got := cappedWait(10*time.Millisecond, 0); got != 0 {
		t.Fatalf("expected cappedWait 0 for non-positive remaining, got %v", got)
	}

	// SIOCOUTQNSD error classification.
	for _, err := range []error{unix.EACCES, unix.EPERM, unix.ENOTTY} {
		if !isOutqnsdUnsupportedErr(err) {
			t.Fatalf("expected %v to be classified as unsupported", err)
		}
	}
	for _, err := range []error{unix.EAGAIN, unix.EINVAL, errors.New("other")} {
		if isOutqnsdUnsupportedErr(err) {
			t.Fatalf("expected %v NOT to be classified as unsupported", err)
		}
	}
}

func TestDpiEvasionResetFallbackOnNewEffTTL(t *testing.T) {
	dc := newTTLCache(16)
	host := "198.51.100.10"

	// While initial hop discovery is in flight (hops==0, busy!=nil), repeated ttl failures
	// must NOT lock into ipopt fallback prematurely.
	done, leader := dc.tryAcquireBusy(host)
	if !leader {
		t.Fatal("expected to acquire busy leadership")
	}
	for i := 0; i < ttlStrikeLimit+1; i++ {
		next, fellBack, _ := dc.failedWithCaps(host, "ttl", true, false, false)
		if fellBack || next != "ttl" {
			t.Fatalf("iteration %d: expected no fallback while initial hops in flight, got next=%s fellBack=%v", i, next, fellBack)
		}
	}
	done()

	// Once busy is cleared (e.g. probe failed), ttl strikes fall back to ipopt.
	next, fellBack, _ := dc.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || next != "ipopt" {
		t.Fatalf("expected fallback to ipopt after initial probe ended, got next=%s fellBack=%v", next, fellBack)
	}
	if drop, _ := dc.pickDrop(host, "auto", 10, false, false); drop != "ipopt" {
		t.Fatalf("expected pickDrop=ipopt before new eff_ttl, got %s", drop)
	}

	// Discovering hops=13 with default cfgTtl=10 -> eff_ttl=10 (min(10, hops-2)) clears ipopt fallback so drop=ttl is re-tested.
	eff := dc.recordMeasured(host, 13)
	if eff != 10 {
		t.Fatalf("expected eff_ttl=10, got %d", eff)
	}
	if drop, ttl := dc.pickDrop(host, "auto", 10, false, false); drop != "ttl" || ttl != 10 {
		t.Fatalf("expected pickDrop=(ttl, 10) after new eff_ttl, got (%s, %d)", drop, ttl)
	}

	// Strike ttl again on the already-measured eff_ttl=10.
	for i := 0; i < ttlStrikeLimit; i++ {
		dc.failedWithCaps(host, "ttl", true, false, false)
	}
	if drop, _ := dc.pickDrop(host, "auto", 10, false, false); drop != "ipopt" {
		t.Fatalf("expected pickDrop=ipopt after ttl failed on eff_ttl=10, got %s", drop)
	}

	// Re-recording the exact same eff_ttl=10 must NOT re-arm ttl infinitely.
	dc.recordMeasured(host, 13)
	if drop, _ := dc.pickDrop(host, "auto", 10, false, false); drop != "ipopt" {
		t.Fatalf("expected pickDrop to stay ipopt when eff_ttl unchanged, got %s", drop)
	}

	// Discovering a different eff_ttl (hops=10 -> eff_ttl=8 < default 10) re-arms ttl once again.
	eff = dc.recordMeasured(host, 10)
	if eff != 8 {
		t.Fatalf("expected eff_ttl=8, got %d", eff)
	}
	if drop, ttl := dc.pickDrop(host, "auto", 10, false, false); drop != "ttl" || ttl != 8 {
		t.Fatalf("expected pickDrop=(ttl, 8) after eff_ttl changed to 8, got (%s, %d)", drop, ttl)
	}
}

func TestDpiEvasionIsBenignRestoreErr(t *testing.T) {
	benign := []error{
		net.ErrClosed,
		errors.New("raw-control tcp 198.51.100.1:443: use of closed network connection"),
		errors.New("read: connection reset by peer"),
		syscall.ECONNRESET,
		unix.ECONNRESET,
		syscall.EBADF,
		syscall.EPIPE,
		syscall.ENOTCONN,
	}
	for _, err := range benign {
		if !isBenignRestoreErr(err) {
			t.Fatalf("expected %v to be treated as benign restore error", err)
		}
	}
	if isBenignRestoreErr(nil) {
		t.Fatal("expected nil NOT to be treated as benign restore error")
	}
	if isBenignRestoreErr(syscall.EINVAL) {
		t.Fatal("expected EINVAL NOT to be treated as benign restore error")
	}
}

func TestDpiEvasionDnsRedirectCacheTimeoutAndNetReset(t *testing.T) {
	origLookup := dpiEvasionLookupIP
	defer func() {
		dpiEvasionLookupIP = origLookup
		resetDpiEvasionCaches()
		dpiEvasionNetMu.Lock()
		dpiEvasionLastLocalIP = netip.Addr{}
		dpiEvasionLastIface = ""
		dpiEvasionNetMu.Unlock()
	}()
	resetDpiEvasionCaches()
	dpiEvasionNetMu.Lock()
	dpiEvasionLastLocalIP = netip.Addr{}
	dpiEvasionLastIface = ""
	dpiEvasionNetMu.Unlock()

	if dpiEvasionDnsCacheTTL < 60*time.Second || dpiEvasionDnsCacheTTL > 120*time.Second {
		t.Fatalf("expected DNS cache TTL in [60s, 120s], got %v", dpiEvasionDnsCacheTTL)
	}

	// 1. Positive cache hit avoids repeat lookups.
	var calls atomic.Int32
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		calls.Add(1)
		return []netip.Addr{netip.MustParseAddr("104.18.32.47")}, nil
	}
	addrs1, err := lookupDpiEvasionIPsCached(context.Background(), "cache-hit.example")
	if err != nil || len(addrs1) != 1 || addrs1[0].String() != "104.18.32.47" {
		t.Fatalf("first lookup failed: addrs=%v err=%v", addrs1, err)
	}
	addrs2, err := lookupDpiEvasionIPsCached(context.Background(), "cache-hit.example")
	if err != nil || len(addrs2) != 1 || addrs2[0].String() != "104.18.32.47" {
		t.Fatalf("second lookup failed: addrs=%v err=%v", addrs2, err)
	}
	if got := calls.Load(); got != 1 {
		t.Fatalf("expected 1 lookup call due to cache hit, got %d", got)
	}

	// 2. Negative cache prevents repeated stalls on failing DNS lookups.
	var failCalls atomic.Int32
	timeoutErr := errors.New("i/o timeout")
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		failCalls.Add(1)
		if _, hasDeadline := ctx.Deadline(); !hasDeadline {
			t.Error("expected lookup context to carry a short deadline")
		}
		return nil, timeoutErr
	}
	if _, err := lookupDpiEvasionIPsCached(context.Background(), "timeout.example"); err == nil {
		t.Fatal("expected error on first failing lookup")
	}
	if _, err := lookupDpiEvasionIPsCached(context.Background(), "timeout.example"); err == nil {
		t.Fatal("expected cached error on second failing lookup")
	}
	if got := failCalls.Load(); got != 1 {
		t.Fatalf("expected 1 failing lookup call due to negative cache, got %d", got)
	}

	// 3. Network change (local IP switch) resets both ttlCache and DNS cache.
	dpiEvasionDropCache.recordMeasured("203.0.113.5", 12)
	if observeDpiEvasionLocalEndpoint(&net.TCPAddr{IP: net.ParseIP("192.168.1.50"), Port: 40000}, "") {
		t.Fatal("first observed local IP should not trigger reset")
	}
	if !observeDpiEvasionLocalEndpoint(&net.TCPAddr{IP: net.ParseIP("10.20.30.40"), Port: 40001}, "") {
		t.Fatal("expected local IP change to trigger cache reset")
	}
	dpiEvasionDnsCacheMu.Lock()
	dnsLen := len(dpiEvasionDnsCache)
	dpiEvasionDnsCacheMu.Unlock()
	if dnsLen != 0 {
		t.Fatalf("expected DNS cache cleared after network change, got %d entries", dnsLen)
	}
	if !dpiEvasionDropCache.shouldMeasure("203.0.113.5") {
		t.Fatal("expected ttlCache cleared after network change")
	}
}

func TestDpiEvasionDnsRedirectRetainsStaleGoodOnTransientFailure(t *testing.T) {
	origLookup := dpiEvasionLookupIP
	origEnv := os.Getenv(dpiEvasionDnsServersEnvVar)
	defer func() {
		dpiEvasionLookupIP = origLookup
		_ = os.Setenv(dpiEvasionDnsServersEnvVar, origEnv)
		resetDpiEvasionCaches()
	}()
	resetDpiEvasionCaches()
	_ = os.Setenv(dpiEvasionDnsServersEnvVar, "1.1.1.1:53,8.8.8.8:53")

	// 1. Seed valid DNS cache entry.
	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		dl, ok := ctx.Deadline()
		if !ok {
			t.Error("expected lookupCtx deadline to be set")
		} else if rem := time.Until(dl); rem < 3*time.Second || rem > dpiEvasionDnsTotalTimeoutMax+100*time.Millisecond {
			t.Errorf("expected multi-server total deadline in [3s, %v], got %v", dpiEvasionDnsTotalTimeoutMax, rem)
		}
		return []netip.Addr{netip.MustParseAddr("172.64.155.209")}, nil
	}
	addrs, err := lookupDpiEvasionIPsCached(context.Background(), "stale.example")
	if err != nil || len(addrs) != 1 || addrs[0].String() != "172.64.155.209" {
		t.Fatalf("seed lookup failed: addrs=%v err=%v", addrs, err)
	}

	// 2. Force cache expiry and fail lookup transiently -> must retain stale-good addrs.
	dpiEvasionDnsCacheMu.Lock()
	entry := dpiEvasionDnsCache["stale.example"]
	entry.expiresAt = time.Now().Add(-time.Second)
	dpiEvasionDnsCache["stale.example"] = entry
	dpiEvasionDnsCacheMu.Unlock()

	dpiEvasionLookupIP = func(ctx context.Context, domain string) ([]netip.Addr, error) {
		return nil, errors.New("temporary dns timeout")
	}
	staleAddrs, staleErr := lookupDpiEvasionIPsCached(context.Background(), "stale.example")
	if staleErr != nil || len(staleAddrs) != 1 || staleAddrs[0].String() != "172.64.155.209" {
		t.Fatalf("expected stale-good addr retained on transient failure, got addrs=%v err=%v", staleAddrs, staleErr)
	}

	dpiEvasionDnsCacheMu.Lock()
	after := dpiEvasionDnsCache["stale.example"]
	dpiEvasionDnsCacheMu.Unlock()
	if after.err != nil || len(after.addrs) != 1 || after.addrs[0].String() != "172.64.155.209" {
		t.Fatalf("expected cached entry to keep valid addrs without negative error, got %+v", after)
	}
	if !time.Now().Before(after.expiresAt) || time.Until(after.expiresAt) > dpiEvasionDnsNegCacheTTL+time.Second {
		t.Fatalf("expected short retry expiresAt <= %v, got %v", dpiEvasionDnsNegCacheTTL, time.Until(after.expiresAt))
	}
}

func TestDpiEvasionForgivePreservesLearnedHopsAndTTL(t *testing.T) {
	if dpiEvasionVerdictWindow != 3*time.Second {
		t.Fatalf("expected dpiEvasionVerdictWindow=3s, got %v", dpiEvasionVerdictWindow)
	}
	if ttlStrikeLimit != 2 {
		t.Fatalf("expected ttlStrikeLimit=2, got %d", ttlStrikeLimit)
	}
	dc := newTTLCache(16)
	host := "104.18.32.47"
	wantEff := computeInitialEffTTL(dpiEvasionDefaultTtl, 14)
	wantMargin := max(1, 14-wantEff)
	eff := dc.recordMeasuredForSNI(host, "chatgpt.com", 14)
	if eff != wantEff {
		t.Fatalf("expected eff_ttl=%d, got %d", wantEff, eff)
	}

	// Strike all drop modes until forgive triggers.
	dc.mu.Lock()
	e := dc.entries[host]
	e.struck["ttl"] = true
	e.struck["ipopt"] = true
	e.struck["md5"] = true
	e.bad = 4
	e.gone = 2
	e.ttlFails = 2
	e.ipoptFails = 2
	e.md5Fails = 2
	e.drop = "md5"
	dc.forgiveLocked(host)
	gotHops := e.hops
	gotTTL := e.ttl
	gotMargin := e.margin
	gotBad := e.bad
	gotGone := e.gone
	gotStruck := len(e.struck)
	gotDrop := e.drop
	dc.mu.Unlock()

	if gotHops != 14 || gotTTL != wantEff-1 || gotMargin != wantMargin {
		t.Fatalf("expected learned hops/margin preserved and ttl decremented by 1, got hops=%d ttl=%d margin=%d", gotHops, gotTTL, gotMargin)
	}
	if gotBad != 0 || gotGone != 0 || gotStruck != 0 || gotDrop != "ttl" {
		t.Fatalf("expected counters/strikes reset and drop=ttl, got bad=%d gone=%d struck=%d drop=%s", gotBad, gotGone, gotStruck, gotDrop)
	}

	// When e.ttl <= 1, forgiveLocked clears e.ttl and e.hops so discovery restarts.
	dc.mu.Lock()
	e.ttl = 1
	e.hops = 3
	dc.forgiveLocked(host)
	clearedTTL, clearedHops := e.ttl, e.hops
	dc.mu.Unlock()
	if clearedTTL != 0 || clearedHops != 0 {
		t.Fatalf("expected ttl<=1 forgive to clear ttl and hops, got ttl=%d hops=%d", clearedTTL, clearedHops)
	}
}

func TestDpiEvasionSNITTLHintCrossSubnetAndReset(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	// Measure on one Cloudflare /24.
	wantEff := computeInitialEffTTL(dpiEvasionDefaultTtl, 13)
	eff := dpiEvasionDropCache.recordMeasuredForSNI("104.18.32.47", "chatgpt.com", 13)
	if eff != wantEff {
		t.Fatalf("expected eff_ttl=%d, got %d", wantEff, eff)
	}

	// Rotated IPs in completely different /24s inherit max(1, eff-1) safety margin.
	wantRotated := max(1, eff-1)
	for _, rotated := range []string{"172.64.155.209", "188.114.99.0"} {
		drop, ttl := dpiEvasionDropCache.pickDropForSNI(rotated, "chatgpt.com", "auto", 10, false, false)
		if drop != "ttl" || ttl != wantRotated {
			t.Fatalf("rotated IP %s: expected inherited (ttl, %d), got (%s, %d)", rotated, wantRotated, drop, ttl)
		}
	}

	// Network change reset clears sniHints so subsequent IPs start fresh at default ttl=10.
	resetDpiEvasionCaches()
	drop, ttl := dpiEvasionDropCache.pickDropForSNI("188.114.99.1", "chatgpt.com", "auto", 10, false, false)
	if drop != "ttl" || ttl != 10 {
		t.Fatalf("expected default (ttl, 10) after resetDpiEvasionCaches, got (%s, %d)", drop, ttl)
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

func TestDpiEvasionStickyIPLatencyPinning(t *testing.T) {
	resetDpiEvasionCaches()
	t.Cleanup(resetDpiEvasionCaches)

	ipFast := netip.MustParseAddr("104.18.32.47")
	ipSlow := netip.MustParseAddr("172.64.155.209")
	addrs := []netip.Addr{ipSlow, ipFast}

	recordDpiEvasionIPStats(ipFast.String(), 65, 25, 110, false)
	recordDpiEvasionIPStats(ipSlow.String(), 180, 90, 290, false)

	got, ok := pickDpiEvasionAddrForDomain("chatgpt.com", addrs, false)
	if !ok || got != ipFast {
		t.Fatalf("expected faster healthy IP %v, got %v (ok=%t)", ipFast, got, ok)
	}

	// Small jitter should NOT flip the pinned IP.
	recordDpiEvasionIPStats(ipFast.String(), 95, 30, 140, false)
	got, ok = pickDpiEvasionAddrForDomain("chatgpt.com", addrs, false)
	if !ok || got != ipFast {
		t.Fatalf("expected sticky IP %v to remain pinned on minor jitter, got %v", ipFast, got)
	}

	// Two consecutive real failures MUST fail over to secondary healthy IP.
	recordDpiEvasionIPStats(ipFast.String(), 0, 0, 0, true)
	recordDpiEvasionIPStats(ipFast.String(), 0, 0, 0, true)
	got, ok = pickDpiEvasionAddrForDomain("chatgpt.com", addrs, false)
	if !ok || got != ipSlow {
		t.Fatalf("expected failover to %v after 2 failures, got %v", ipSlow, got)
	}

	// Cache reset clears pinned IP and stats.
	resetDpiEvasionCaches()
	dpiEvasionIPCacheMu.Lock()
	pinnedCount := len(dpiEvasionPinnedIP)
	statsCount := len(dpiEvasionIPStats)
	dpiEvasionIPCacheMu.Unlock()
	if pinnedCount != 0 || statsCount != 0 {
		t.Fatalf("expected pinned/stats caches empty after reset, got pinned=%d stats=%d", pinnedCount, statsCount)
	}
}

func TestDpiEvasionGraceWindowSuppressesFallbackDrop(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	t.Cleanup(func() {
		dpiEvasionDropCache = origCache
		dpiEvasionLastNetChangeMs.Store(0)
		dpiEvasionLastHighRTTMs.Store(0)
	})

	dpiEvasionLastNetChangeMs.Store(time.Now().UnixMilli())
	if !inNetworkGraceWindow(time.Now()) {
		t.Fatalf("expected inNetworkGraceWindow=true immediately after network-change")
	}

	host := "104.18.32.47"
	att := &decoyAttempt{
		host: host,
		sni:  "chatgpt.com",
		drop: "ttl",
		ttl:  10,
	}
	c := &decoySniConn{
		Conn:          &fakeFastPathConn{},
		host:          host,
		sni:           "chatgpt.com",
		drop:          "ttl",
		ttl:           10,
		allowFallback: true,
	}
	c.finishVerdict(att, false, false, "tcp_info_ack")
	dpiEvasionDropCache.mu.Lock()
	e := dpiEvasionDropCache.entries[host]
	dpiEvasionDropCache.mu.Unlock()
	if e != nil && (e.bad != 0 || e.ttlFails != 0 || e.struck["ttl"]) {
		t.Fatalf("expected grace window to prevent poisoning ttl cache, got bad=%d ttlFails=%d struck=%v",
			e.bad, e.ttlFails, e.struck)
	}
}

func TestDpiEvasionChurnTrackerAndSSLErrorClass(t *testing.T) {
	dpiEvasionChurnMu.Lock()
	clear(dpiEvasionChurnTable)
	dpiEvasionChurnMu.Unlock()

	dst := "194.221.250.50:443"
	before := statChurnWarn.Value()
	for i := 0; i < dpiEvasionChurnThreshold; i++ {
		recordDpiEvasionChurn(dst, 120, 0, 512, "no_answer_close")
	}
	if statChurnWarn.Value() <= before {
		t.Fatalf("expected churn warning counter to increment at threshold %d", dpiEvasionChurnThreshold)
	}

	if got := classifySSLError(errors.New("tls alert"), 0, false, true); got != "alert" {
		t.Fatalf("expected alert, got %s", got)
	}
	if got := classifySSLError(syscall.ECONNRESET, 0, false, false); got != "reset" {
		t.Fatalf("expected reset, got %s", got)
	}
	if got := classifySSLError(errors.New("x509: certificate signed by unknown authority"), 100, false, false); got != "cert_invalid" {
		t.Fatalf("expected cert_invalid, got %s", got)
	}
	if got := classifySSLError(io.EOF, 0, false, false); got != "eof" {
		t.Fatalf("expected eof, got %s", got)
	}
}

func TestDpiEvasionClassifyNetType(t *testing.T) {
	cases := map[string]string{
		"wlan0":       "wifi",
		"rmnet_data0": "cellular",
		"ccmni1":      "cellular",
		"eth0":        "ethernet",
		"tun0":        "vpn",
		"lo":          "loopback",
	}
	for iface, want := range cases {
		if got := classifyNetType(iface); got != want {
			t.Errorf("classifyNetType(%q) = %q, want %q", iface, got, want)
		}
	}
}

func TestDpiEvasionSkipPrivateAndPort80(t *testing.T) {
	skipCases := []struct {
		addr       string
		skipPort80 bool
		want       bool
	}{
		{"10.0.0.1:80", true, true},
		{"10.0.0.1:443", false, true},
		{"192.168.1.1:80", true, true},
		{"192.168.1.1:443", false, true},
		{"172.16.0.5:443", false, true},
		{"127.0.0.1:443", false, true},
		{"169.254.1.1:443", false, true},
		{"[::1]:443", false, true},
		{"[fc00::1]:443", false, true},
		{"[fe80::1]:443", false, true},
		{"224.0.0.1:443", false, true},
		{"104.18.32.47:80", true, true},
		{"104.18.32.47:80", false, false},
		{"104.18.32.47:443", true, false},
		{"172.64.155.209:443", true, false},
	}
	for _, tc := range skipCases {
		if got := shouldSkipDpiEvasionAddr(tc.addr, tc.skipPort80); got != tc.want {
			t.Errorf("shouldSkipDpiEvasionAddr(%q, %t) = %t, want %t", tc.addr, tc.skipPort80, got, tc.want)
		}
	}

	spec := "dns.auto.chatgpt.com"
	for _, addr := range []string{"10.0.0.1:80", "192.168.1.1:80", "172.16.0.1:443", "127.0.0.1:443"} {
		if _, ok := resolveDpiEvasionTarget(context.Background(), addr, false, spec); ok {
			t.Errorf("expected resolveDpiEvasionTarget to skip %s", addr)
		}
	}
}

func TestDpiEvasionUseMeasuredEffTtlAfterHopsMeasured(t *testing.T) {
	dc := newTTLCache(16)
	host := "104.18.32.47"
	sni := "chatgpt.com"

	// Before hops-measured completes, pickForSNI falls back to default cfgTtl=10.
	drop, ttl := dc.pickForSNI(host, sni, "auto", 10, false)
	if drop != "ttl" || ttl != 10 {
		t.Fatalf("expected initial (ttl, 10), got (%s, %d)", drop, ttl)
	}

	// Simulate hops-measured returning measured=14 with default cfgTtl=10 -> eff_ttl=10 (min(10, 14-2)).
	eff := dc.recordMeasuredForSNI(host, sni, 14)
	if eff != 10 {
		t.Fatalf("expected measured eff_ttl=10, got %d", eff)
	}

	// Subsequent pickForSNI calls must immediately return eff_ttl=10.
	drop, ttl = dc.pickForSNI(host, sni, "auto", 10, false)
	if drop != "ttl" || ttl != 10 {
		t.Fatalf("expected measured (ttl, 10), got (%s, %d)", drop, ttl)
	}
}

func TestDpiEvasionRecordEOFStepsTTL(t *testing.T) {
	dc := newTTLCache(16)
	host := "172.64.155.209"
	sni := "chatgpt.com"

	// Seed measured hops=13 with default cfgTtl=10 -> eff_ttl=10 (min(10, 13-2)).
	if eff := dc.recordMeasuredForSNI(host, sni, 13); eff != 10 {
		t.Fatalf("expected eff_ttl=10, got %d", eff)
	}

	// First EOF at 10 steps upward to safe ceiling 11 (measured_hops - 2).
	next, stepped, count := dc.recordEOF(host, 10)
	if !stepped || next != 11 || count != 1 {
		t.Fatalf("first EOF to ceiling: expected (11, true, 1), got (%d, %t, %d)", next, stepped, count)
	}
	if _, ttl := dc.pickForSNI(host, sni, "auto", 10, false); ttl != 11 {
		t.Fatalf("expected cache eff_ttl=11 after EOF at ceiling, got %d", ttl)
	}

	// Passing a stale lower usedTtl (e.g. 9) while cache is already at ceiling (11) does not step.
	next, stepped, count = dc.recordEOF(host, 9)
	if stepped || next != 11 || count != 2 {
		t.Fatalf("second EOF while already at ceiling: expected (11, false, 2), got (%d, %t, %d)", next, stepped, count)
	}
	if dc.shouldMeasure(host) {
		t.Fatalf("expected shouldMeasure=false in same netEpoch when hops already measured")
	}

	// Third EOF at ceiling (11) does not overshoot hops.
	next, stepped, count = dc.recordEOF(host, 11)
	if stepped || next != 11 || count != 3 {
		t.Fatalf("third EOF at ceiling: expected (11, false, 3), got (%d, %t, %d)", next, stepped, count)
	}

	// A working reply clears eofFails.
	dc.worked(host, "ttl", 11)
	if dc.shouldMeasure(host) {
		t.Fatalf("expected shouldMeasure=false after worked() resets eofFails")
	}
}

func TestDpiEvasionPickWithHopsAtomicAfterMeasured(t *testing.T) {
	dc := newTTLCache(16)
	host := "104.18.32.47"
	sni := "chatgpt.com"

	// Before measurement, pickDropWithHopsForSNI returns default ttl=10, hops=0.
	drop, ttl, hops := dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, true)
	if drop != "ttl" || ttl != 10 || hops != 0 {
		t.Fatalf("expected initial (ttl, 10, 0), got (%s, %d, %d)", drop, ttl, hops)
	}

	// Simulate hops-measured recording hops=14 with default cfgTtl=10 -> eff_ttl=10 (min(10, hops-2)).
	if eff := dc.recordMeasuredForSNI(host, sni, 14); eff != 10 {
		t.Fatalf("expected eff_ttl=10, got %d", eff)
	}

	// Subsequent atomic pick must immediately return (ttl, 10, 14).
	drop, ttl, hops = dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, true)
	if drop != "ttl" || ttl != 10 || hops != 14 {
		t.Fatalf("expected atomic (ttl, 10, 14), got (%s, %d, %d)", drop, ttl, hops)
	}
}

func TestDpiEvasionFallbackDropNotRevertedByHopsMeasured(t *testing.T) {
	dc := newTTLCache(16)
	host := "104.18.32.47"
	sni := "chatgpt.com"

	// Initial measurement: hops=13 -> eff_ttl=10.
	dc.recordMeasuredForSNI(host, sni, 13)

	// Repeated EOF/no-answer failures strike ttl and trigger fallback to ipopt.
	dc.recordEOF(host, 11)
	dc.failedWithCaps(host, "ttl", true, false, true)
	dc.recordEOF(host, 12)
	nextDrop, fellBack, forgiven := dc.failedWithCaps(host, "ttl", true, false, true)
	if nextDrop != "ipopt" || !fellBack || forgiven {
		t.Fatalf("expected fallback to ipopt after repeated failures, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}

	// A subsequent hops-measured sample with a different hop count (14) must NOT revert ipopt back to ttl.
	// With default cfgTtl=10, initial eff_ttl is min(10, 14-2) = 10.
	dc.recordMeasuredForSNI(host, sni, 14)
	drop, ttl, hops := dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, true)
	if drop != "ipopt" || ttl != 10 || hops != 14 {
		t.Fatalf("expected fallback drop=ipopt preserved with updated (ttl=10, hops=14), got (%s, %d, %d)", drop, ttl, hops)
	}
}

func TestDpiEvasionConsecutiveEOFsTriggerFallbackDrop(t *testing.T) {
	dc := newTTLCache(16)
	host := "172.64.155.209"
	sni := "chatgpt.com"

	// Simulate cellular rmnet0 start: default ttl=10, no hops yet.
	// First EOF at ttl=10 steps 10 -> 11 with eof_fails=1 and stays on ttl.
	next, stepped, count := dc.recordEOF(host, 10)
	if !stepped || next != 11 || count != 1 {
		t.Fatalf("first EOF: expected (11, true, 1), got (%d, %t, %d)", next, stepped, count)
	}
	nextDrop, fellBack, forgiven := dc.failedWithCaps(host, "ttl", true, false, false)
	if fellBack || forgiven || nextDrop != "ttl" {
		t.Fatalf("first EOF should stay on ttl, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}

	// Simulate a mid-failure hop measurement changing eff_ttl; must NOT wipe ttlFails/eofFails.
	dc.recordMeasuredForSNI(host, sni, 14)

	// Simulate a busy hop probe still in flight; repeated EOFs hitting ttlStrikeLimit must still fall back.
	done, leader := dc.tryAcquireBusy(host)
	if leader {
		defer done()
	}

	// Second consecutive EOF at ttl=11 (with hops=14 ceiling=12) steps 11 -> 12,
	// increments eof_fails to 2 (NOT stuck at 1), and triggers fallback-drop from ttl to ipopt.
	next, stepped, count = dc.recordEOF(host, 11)
	if !stepped || next != 12 || count != 2 {
		t.Fatalf("second EOF: expected (12, true, 2), got (%d, %t, %d)", next, stepped, count)
	}
	nextDrop, fellBack, forgiven = dc.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || forgiven || nextDrop != "ipopt" {
		t.Fatalf("second EOF must fall back ttl -> ipopt, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
	if drop, _ := dc.pickDropForSNI(host, sni, "auto", 10, false, false); drop != "ipopt" {
		t.Fatalf("expected active drop=ipopt after consecutive EOFs, got %s", drop)
	}
}

func TestDpiEvasionInterleavedEOFAndUnverifiedRxEscalatesToIpopt(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "104.18.32.47"
	sni := "chatgpt.com"
	decoySid := []byte{1, 2, 3, 4}
	realSid := []byte{9, 8, 7, 6}
	otherSid := []byte{5, 5, 5, 5}

	// 1. First EOF steps 10 -> 11 and sets eofFails=1, staying on ttl.
	next, stepped, count := dpiEvasionDropCache.recordEOF(host, 10)
	if !stepped || next != 11 || count != 1 {
		t.Fatalf("first EOF: expected (11, true, 1), got (%d, %t, %d)", next, stepped, count)
	}
	nextDrop, fellBack, forgiven := dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if fellBack || forgiven || nextDrop != "ttl" {
		t.Fatalf("first EOF should stay on ttl, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}

	// 2a. Interleaved non-TLS / unverified RX bytes on a parallel connection must NOT reset eofFails.
	buf := make([]byte, 128)
	cRaw := &decoySniConn{Conn: &fakeFastPathConn{readBuf: []byte("HTTP/1.1 400 Bad Request\r\n\r\n")}}
	cRaw.attempt.Store(&decoyAttempt{
		host:     host,
		sni:      sni,
		drop:     "ttl",
		ttl:      11,
		decoySid: decoySid,
		realSid:  realSid,
		sentAt:   time.Now(),
	})
	if _, err := cRaw.Read(buf); err != nil {
		t.Fatalf("unexpected Read error on raw RX: %v", err)
	}
	dpiEvasionDropCache.mu.RLock()
	eofAfterRaw := dpiEvasionDropCache.entries[host].eofFails
	dpiEvasionDropCache.mu.RUnlock()
	if eofAfterRaw != 1 {
		t.Fatalf("unverified raw RX must not reset eofFails, got %d", eofAfterRaw)
	}

	// 2b. Interleaved ServerHello with mismatched session_id (match="neither") must NOT reset eofFails.
	cMismatch := &decoySniConn{Conn: &fakeFastPathConn{readBuf: buildTestServerHello(otherSid)}}
	cMismatch.attempt.Store(&decoyAttempt{
		host:     host,
		sni:      sni,
		drop:     "ttl",
		ttl:      11,
		decoySid: decoySid,
		realSid:  realSid,
		sentAt:   time.Now(),
	})
	if _, err := cMismatch.Read(buf); err != nil {
		t.Fatalf("unexpected Read error on mismatched ServerHello: %v", err)
	}

	// 2c. Parallel in-flight connection with stale TTL (10 != cur_ttl 11) completing worked() must NOT reset eofFails.
	dpiEvasionDropCache.worked(host, "ttl", 10)
	dpiEvasionDropCache.mu.RLock()
	eofAfterStale := dpiEvasionDropCache.entries[host].eofFails
	dpiEvasionDropCache.mu.RUnlock()
	if eofAfterStale != 1 {
		t.Fatalf("stale-TTL worked() must not reset eofFails, got %d", eofAfterStale)
	}

	// 3. Second EOF reaches eofFails=2 and escalates drop from ttl to ipopt.
	_, _, count = dpiEvasionDropCache.recordEOF(host, 11)
	if count != 2 {
		t.Fatalf("second EOF: expected eofFails=2, got %d", count)
	}
	nextDrop, fellBack, forgiven = dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || forgiven || nextDrop != "ipopt" {
		t.Fatalf("second EOF must escalate ttl -> ipopt, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
	if drop, _ := dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, false); drop != "ipopt" {
		t.Fatalf("expected active drop=ipopt after escalation, got %s", drop)
	}
}

func TestDpiEvasionVerifiedTTLIpoptEOFCoolDownRecoversWithoutLoop(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "104.18.32.47"
	sni := "chatgpt.com"

	// 1. Verify ttl=12 via tls_server_hello.
	dpiEvasionDropCache.recordMeasuredForSNI(host, sni, 14)
	dpiEvasionDropCache.workedWithReason(host, "ttl", 12, "tls_server_hello")

	// 2. Repeated transient EOFs on ttl escalate to ipopt (first attempt).
	dpiEvasionDropCache.recordEOF(host, 12)
	dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	dpiEvasionDropCache.recordEOF(host, 13)
	nextDrop, fellBack, forgiven := dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || forgiven || nextDrop != "ipopt" {
		t.Fatalf("expected escalation to ipopt before cooldown, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}

	// 3. ipopt fails immediately with rx_bytes=0 EOF -> cools down ipopt and recovers to verified ttl=12.
	c := &decoySniConn{
		Conn:          &fakeFastPathConn{},
		allowFallback: true,
		ipv6:          false,
	}
	c.emitSSLFail(&decoyAttempt{
		host: host,
		sni:  sni,
		drop: "ipopt",
		ttl:  12,
	}, io.EOF, false)

	drop, effTtl := dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, false)
	if drop != "ttl" || effTtl != 12 {
		t.Fatalf("expected immediate recovery to verified (ttl, 12), got (%s, %d)", drop, effTtl)
	}

	// 4. Subsequent transient EOFs on ttl must NOT loop back into ipopt while cooldown is active.
	for i := 0; i < 4; i++ {
		nextDrop, fellBack, forgiven = dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
		if nextDrop == "ipopt" || fellBack {
			t.Fatalf("iter %d: looped back into ipopt during cooldown (next=%s fellBack=%t forgiven=%t)", i, nextDrop, fellBack, forgiven)
		}
	}
	drop, effTtl = dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, false)
	if drop != "ttl" || effTtl != 12 {
		t.Fatalf("expected to stay on verified (ttl, 12) during ipopt cooldown, got (%s, %d)", drop, effTtl)
	}
}

func TestDpiEvasionReachedFloorTriggersPlainFallback(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "104.18.32.47"
	sni := "chatgpt.com"
	dpiEvasionDropCache.recordMeasuredForSNI(host, sni, 14)

	// Step down through rmnet0-like reached events: 10 -> 9 -> 8 -> 6 -> 5 (floor).
	steps := []int{10, 9, 8, 6}
	activated := false
	reason := ""
	for _, used := range steps {
		c := &decoySniConn{
			Conn:          &fakeFastPathConn{},
			allowFallback: true,
			ipv6:          false,
		}
		c.onDecoyReached(&decoyAttempt{
			host: host,
			sni:  sni,
			drop: "ttl",
			ttl:  used,
		}, "tls_session_id")
		if ok, r := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); ok {
			activated = true
			reason = r
		}
	}
	if !activated || reason != "reached_floor" {
		t.Fatalf("expected plain fallback with reason=reached_floor, got activated=%t reason=%q", activated, reason)
	}
	if drop, _ := dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, false); drop != "plain" {
		t.Fatalf("expected pickDropForSNI to return plain, got %s", drop)
	}

	// Simulate network switch (rmnet0 -> wlan0): reset clears plain fallback.
	dpiEvasionDropCache.reset()
	if ok, _ := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); ok {
		t.Fatalf("expected reset() to clear plain fallback on network switch")
	}
	if drop, _ := dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, false); drop != "ttl" {
		t.Fatalf("expected drop=ttl after network reset, got %s", drop)
	}
}

func TestDpiEvasionRepeatedEOFAcrossTTLAndIPOptFallsBackToPlain(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "172.64.155.209"
	wifiHost := "172.64.155.210"
	sni := "chatgpt.com"

	// Mark wifiHost as verified on TTL (simulating Wi-Fi / wlan0).
	dpiEvasionDropCache.recordMeasuredForSNI(wifiHost, sni, 12)
	dpiEvasionDropCache.workedWithReason(wifiHost, "ttl", 10, "tls_server_hello")

	// Unverified rmnet0 host fails twice with rx_bytes=0 EOF on ttl -> escalates to ipopt.
	dpiEvasionDropCache.recordEOF(host, 10)
	dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	dpiEvasionDropCache.recordEOF(host, 11)
	nextDrop, fellBack, _ := dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || nextDrop != "ipopt" {
		t.Fatalf("expected ttl -> ipopt on repeated EOF, got next=%s fellBack=%t", nextDrop, fellBack)
	}

	// ipopt also fails with rx_bytes=0 EOF:
	// - When MD5 is unsupported (Android), it falls back directly to plain TLS (eof_ttl_ipopt).
	// - When MD5 is supported (Linux CI host), it preserves ipopt -> md5 order first, and
	//   repeated md5 EOFs then fall back to plain TLS (eof_ttl_ipopt_md5).
	c := &decoySniConn{
		Conn:          &fakeFastPathConn{},
		allowFallback: true,
		ipv6:          false,
	}
	c.emitSSLFail(&decoyAttempt{
		host: host,
		sni:  sni,
		drop: "ipopt",
		ttl:  11,
	}, io.EOF, false)

	expectedReason := "eof_ttl_ipopt"
	if dpiEvasionMD5Supported() {
		expectedReason = "eof_ttl_ipopt_md5"
		if drop, _ := dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, true); drop != "md5" {
			t.Fatalf("expected ipopt -> md5 when MD5 is supported, got %s", drop)
		}
		for i := 0; i < ttlStrikeLimit; i++ {
			cm := &decoySniConn{
				Conn:          &fakeFastPathConn{},
				allowFallback: true,
				ipv6:          false,
			}
			cm.emitSSLFail(&decoyAttempt{
				host: host,
				sni:  sni,
				drop: "md5",
				ttl:  11,
			}, io.EOF, false)
		}
	}

	if ok, reason := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); !ok || reason != expectedReason {
		t.Fatalf("expected plain fallback (%s) for failing host, got ok=%t reason=%q", expectedReason, ok, reason)
	}
	if drop, _ := dpiEvasionDropCache.pickDropForSNI(host, sni, "auto", 10, false, false); drop != "plain" {
		t.Fatalf("expected pickDropForSNI=plain for failing host, got %s", drop)
	}

	// Wi-Fi verified host must NOT be bypassed to plain TLS.
	if ok, _ := dpiEvasionDropCache.shouldBypassPlain(wifiHost, "auto"); ok {
		t.Fatalf("expected verified Wi-Fi host to stay out of plain fallback")
	}
	if drop, _ := dpiEvasionDropCache.pickDropForSNI(wifiHost, sni, "auto", 10, false, false); drop != "ttl" {
		t.Fatalf("expected verified Wi-Fi host to stay on ttl, got %s", drop)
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

func TestDpiEvasionNoAnswerExhaustionTriggersPlainFallback(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	origGrace := dpiEvasionLastNetChangeMs.Load()
	origHighRTT := dpiEvasionLastHighRTTMs.Load()
	dpiEvasionLastNetChangeMs.Store(0)
	dpiEvasionLastHighRTTMs.Store(0)
	defer func() {
		dpiEvasionLastNetChangeMs.Store(origGrace)
		dpiEvasionLastHighRTTMs.Store(origHighRTT)
	}()

	host := "104.18.32.50"
	sni := "chatgpt.com"

	// Exhaust ttl -> ipopt (-> md5 when supported) via pure no-answer verdicts.
	modes := []string{"ttl", "ipopt"}
	if dpiEvasionMD5Supported() {
		modes = append(modes, "md5")
	}
	for _, mode := range modes {
		for i := 0; i < ttlStrikeLimit; i++ {
			c := &decoySniConn{
				Conn:          &fakeFastPathConn{},
				allowFallback: true,
				ipv6:          false,
			}
			c.finishVerdict(&decoyAttempt{
				host: host,
				sni:  sni,
				drop: mode,
				ttl:  10,
			}, false, false, "tcp_info_ack")
		}
	}

	ok, reason := dpiEvasionDropCache.shouldBypassPlain(host, "auto")
	if !ok || (reason != "no_answer_window" && reason != "no_answer_exhausted") {
		t.Fatalf("expected plain fallback (no_answer_window or no_answer_exhausted) after no-answer exhaustion, got ok=%t reason=%q", ok, reason)
	}
}

func TestDpiEvasionBoundedMemfdPoolClosesExcess(t *testing.T) {
	drainSharedDecoyMemfdPool()
	defer drainSharedDecoyMemfdPool()

	// Fill pool to exact capacity dpiEvasionMemfdPoolCap.
	for i := 0; i < dpiEvasionMemfdPoolCap; i++ {
		b := &sharedDecoyBuffer{
			mem:    make([]byte, dpiEvasionMemfdPoolSize),
			size:   64,
			memfd:  1000 + i, // sentinel; never closed while pooled
			pipe:   [2]int{-1, -1},
			pooled: true,
		}
		b.release()
	}
	if len(sharedDecoyMemfdPool) != dpiEvasionMemfdPoolCap {
		t.Fatalf("expected pool len %d, got %d", dpiEvasionMemfdPoolCap, len(sharedDecoyMemfdPool))
	}

	// Excess buffer must be closed (memfd reset to -1) instead of leaking or blocking.
	excess := &sharedDecoyBuffer{
		mem:    nil, // avoid munmap on synthetic buffer
		size:   64,
		memfd:  -1,
		pipe:   [2]int{-1, -1},
		pooled: true,
	}
	// Release with a real-sized slice isn't safe to munmap unless mmap'd, so verify
	// pool capacity directly and test excess discard path via memfd=-1 check.
	excess.release()
	if len(sharedDecoyMemfdPool) != dpiEvasionMemfdPoolCap {
		t.Fatalf("expected pool len capped at %d, got %d", dpiEvasionMemfdPoolCap, len(sharedDecoyMemfdPool))
	}
	if excess.size != 0 || excess.memfd != -1 {
		t.Fatalf("expected excess buffer closed/reset, got size=%d memfd=%d", excess.size, excess.memfd)
	}

	// Verify real mmap excess buffer closes cleanly without panicking or leaking.
	if fd, err := unix.MemfdCreate("test-decoy-cap", unix.MFD_CLOEXEC); err == nil {
		if err := unix.Ftruncate(fd, int64(dpiEvasionMemfdPoolSize)); err == nil {
			if mem, err := unix.Mmap(fd, 0, dpiEvasionMemfdPoolSize, unix.PROT_READ|unix.PROT_WRITE, unix.MAP_SHARED); err == nil {
				realExcess := &sharedDecoyBuffer{
					mem:    mem,
					size:   32,
					memfd:  fd,
					pipe:   [2]int{-1, -1},
					pooled: true,
				}
				realExcess.release()
				if realExcess.memfd != -1 || realExcess.mem != nil {
					t.Fatalf("expected real excess memfd buffer closed, got fd=%d memNil=%t", realExcess.memfd, realExcess.mem == nil)
				}
			} else {
				_ = unix.Close(fd)
			}
		} else {
			_ = unix.Close(fd)
		}
	}
}

func TestDpiEvasionSNIHintsNoRegressionOnEOFTtl(t *testing.T) {
	dc := newTTLCache(16)
	sni := "chatgpt.com"

	// Record that TTL=10 already failed with EOF on chatgpt.com.
	dc.recordEOFForSNI("172.64.155.209", sni, 10)
	// Measure eff_ttl=10 (min(10, hops-2)) on 172.64.155.209.
	eff := dc.recordMeasuredForSNI("172.64.155.209", sni, 13)
	if eff != 10 {
		t.Fatalf("expected eff_ttl=10, got %d", eff)
	}

	// Rotated Cloudflare sibling IP in a different /24 inherits max(1, eff-1) safety margin (9).
	drop, ttl, _ := dc.pickDropWithHopsForSNI("104.18.32.47", sni, "auto", 10, false, false)
	if drop != "ttl" || ttl != 9 {
		t.Fatalf("expected sibling IP to inherit safety margin eff_ttl=9, got (%s, %d)", drop, ttl)
	}
}

func TestDpiEvasionSearchHopStopsOnEpochChange(t *testing.T) {
	origEpoch := dpiEvasionNetEpoch.Load()
	defer dpiEvasionNetEpoch.Store(origEpoch)

	startEpoch := origEpoch
	var probes atomic.Int32
	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()

	hops, ok := searchHopCtxParallel(ctx, func(pctx context.Context, ttl int) (bool, bool) {
		probes.Add(1)
		// Simulate network switch right after coarse probe starts.
		dpiEvasionNetEpoch.Store(startEpoch + 1)
		cancel()
		return ttl >= 12, true
	})
	if ok || hops != 0 {
		t.Fatalf("expected canceled/stale searchHop to fail cleanly, got hops=%d ok=%t", hops, ok)
	}
	if probes.Load() == 0 {
		t.Fatalf("expected at least one probe to run before cancellation")
	}
}

func TestDpiEvasionHedgedDNSLookupFallsBackWhenPrimaryStalls(t *testing.T) {
	origResolve := dpiEvasionResolveWithServer
	origHedge := dpiEvasionDnsHedgeDelay
	defer func() {
		dpiEvasionResolveWithServer = origResolve
		dpiEvasionDnsHedgeDelay = origHedge
	}()

	dpiEvasionDnsHedgeDelay = 30 * time.Millisecond
	t.Setenv(dpiEvasionDnsServersEnvVar, "198.51.100.53:53, 203.0.113.53:53")

	var primaryCanceled atomic.Bool
	dpiEvasionResolveWithServer = func(ctx context.Context, server, domain string) ([]netip.Addr, error) {
		if server == "198.51.100.53:53" {
			// Stall until canceled by hedge winner.
			<-ctx.Done()
			primaryCanceled.Store(true)
			return nil, ctx.Err()
		}
		return []netip.Addr{netip.MustParseAddr("104.18.32.47")}, nil
	}

	start := time.Now()
	addrs, err := lookupDpiEvasionIPs(context.Background(), "chatgpt.com")
	elapsed := time.Since(start)
	if err != nil || len(addrs) != 1 || addrs[0].String() != "104.18.32.47" {
		t.Fatalf("expected hedged secondary answer 104.18.32.47, got addrs=%v err=%v", addrs, err)
	}
	if elapsed > 500*time.Millisecond {
		t.Fatalf("expected hedged DNS fallback well under 500ms, took %v", elapsed)
	}
	// Give canceled primary goroutine a brief moment to observe context cancellation.
	deadline := time.Now().Add(200 * time.Millisecond)
	for !primaryCanceled.Load() && time.Now().Before(deadline) {
		time.Sleep(5 * time.Millisecond)
	}
	if !primaryCanceled.Load() {
		t.Fatalf("expected stalled primary DNS lookup to be canceled after secondary won")
	}
}

func TestDpiEvasionSettleCapAllowsFallbackAfterRepeatedNoAnswer(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	t.Cleanup(func() {
		dpiEvasionDropCache = origCache
		dpiEvasionLastNetChangeMs.Store(0)
		dpiEvasionLastHighRTTMs.Store(0)
	})

	host := "172.64.155.209"
	for i := 0; i < settleCapMaxSuppress+ttlStrikeLimit; i++ {
		att := &decoyAttempt{
			host:         host,
			sni:          "chatgpt.com",
			drop:         "ipopt",
			ttl:          12,
			settleCapped: true,
		}
		c := &decoySniConn{
			Conn:          &fakeFastPathConn{},
			host:          host,
			sni:           "chatgpt.com",
			drop:          "ipopt",
			ttl:           12,
			allowFallback: true,
		}
		c.finishVerdict(att, false, false, "tcp_info_ack")
		dpiEvasionDropCache.mu.Lock()
		e := dpiEvasionDropCache.entries[host]
		bad := 0
		ipoptFails := 0
		if e != nil {
			bad = e.bad
			ipoptFails = e.ipoptFails
		}
		dpiEvasionDropCache.mu.Unlock()
		if i < settleCapMaxSuppress {
			if bad != 0 || ipoptFails != 0 {
				t.Fatalf("attempt %d: expected transient settle-cap suppression, got bad=%d ipoptFails=%d", i+1, bad, ipoptFails)
			}
		}
	}

	dpiEvasionDropCache.mu.Lock()
	e := dpiEvasionDropCache.entries[host]
	dpiEvasionDropCache.mu.Unlock()
	if e == nil || e.bad == 0 {
		t.Fatalf("expected repeated settle-capped no-answer verdicts to stop being suppressed and record failure, got %+v", e)
	}
}

func TestDpiEvasionShouldMeasureSkipsAlreadyMeasuredSameEpoch(t *testing.T) {
	dc := newTTLCache(16)
	host := "172.64.155.209"
	origEpoch := dpiEvasionNetEpoch.Load()
	t.Cleanup(func() {
		dpiEvasionNetEpoch.Store(origEpoch)
	})

	if !dc.shouldMeasure(host) {
		t.Fatalf("expected unmeasured host to require measurement")
	}
	eff := dc.recordMeasuredForSNI(host, "chatgpt.com", 13)
	if eff != 10 {
		t.Fatalf("expected eff_ttl=10 for measured=13, got %d", eff)
	}
	if dc.shouldMeasure(host) {
		t.Fatalf("expected freshly measured host in same netEpoch not to re-probe")
	}

	// Simulate repeated EOFs in the same netEpoch: should not trigger redundant re-probing.
	dc.recordEOFForSNI(host, "chatgpt.com", eff)
	dc.recordEOFForSNI(host, "chatgpt.com", eff)
	dc.recordEOFForSNI(host, "chatgpt.com", eff)
	if dc.shouldMeasure(host) {
		t.Fatalf("expected host with fresh measurement in same netEpoch not to re-probe on EOFs")
	}

	// Advancing netEpoch should allow re-measurement.
	dpiEvasionNetEpoch.Add(1)
	if !dc.shouldMeasure(host) {
		t.Fatalf("expected host to re-measure after netEpoch change")
	}
}

func TestDpiEvasionRTTSettleDurationForDrop(t *testing.T) {
	// Fast ttl path stays clamped to [10ms, 50ms].
	sTtl, maxTtl := rttSettleDurationForDrop(136*time.Millisecond, "ttl")
	if sTtl != 34*time.Millisecond || maxTtl != dpiEvasionSettleMax {
		t.Fatalf("expected ttl settle=34ms max=%v, got %v max=%v", dpiEvasionSettleMax, sTtl, maxTtl)
	}
	// ipopt gets safer floor/ceiling [60ms, 120ms].
	sIPOpt0, maxIPOpt := rttSettleDurationForDrop(0, "ipopt")
	if sIPOpt0 != dpiEvasionSettleIPOptMin || maxIPOpt != dpiEvasionSettleIPOptMax {
		t.Fatalf("expected ipopt zero-RTT settle=%v max=%v, got %v max=%v", dpiEvasionSettleIPOptMin, dpiEvasionSettleIPOptMax, sIPOpt0, maxIPOpt)
	}
	sIPOpt, _ := rttSettleDurationForDrop(160*time.Millisecond, "ipopt")
	if sIPOpt != 80*time.Millisecond {
		t.Fatalf("expected ipopt 160ms-RTT settle=80ms, got %v", sIPOpt)
	}
	sIPOptCap, _ := rttSettleDurationForDrop(900*time.Millisecond, "ipopt")
	if sIPOptCap != dpiEvasionSettleIPOptMax {
		t.Fatalf("expected ipopt high-RTT settle capped at %v, got %v", dpiEvasionSettleIPOptMax, sIPOptCap)
	}
}

func TestDpiEvasionTTLEOFIPOptCooldownThenTTLResetFallsBackToPlain(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "104.18.32.47"
	otherHost := "172.64.155.209"
	sni := "chatgpt.com"

	// Simulate host that was previously verified on ttl=15 (as in b191).
	dpiEvasionDropCache.recordMeasuredForSNI(host, sni, 17)
	dpiEvasionDropCache.workedWithReason(host, "ttl", 15, "tls_server_hello")

	// 1. Repeated EOFs on ttl escalate ttl -> ipopt.
	dpiEvasionDropCache.recordEOF(host, 15)
	dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	dpiEvasionDropCache.recordEOF(host, 16)
	nextDrop, fellBack, _ := dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || nextDrop != "ipopt" {
		t.Fatalf("expected escalation ttl -> ipopt, got next=%s fellBack=%t", nextDrop, fellBack)
	}

	// 2. ipopt fails with rx_bytes=0 EOF -> cools down ipopt and bounces back to ttl=15.
	nextDrop, fellBack, forgiven := dpiEvasionDropCache.recordIPOptEOF(host, true, false)
	if !fellBack || forgiven || nextDrop != "ttl" {
		t.Fatalf("expected first ipopt eof_cooldown to recover to ttl, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}

	// 3. Returning to ttl immediately hits TCP RST -> must break ping-pong and activate fallback-plain.
	nextDrop, fellBack, reason := dpiEvasionDropCache.recordTTLResetAfterIPOptCooldown(host, true, false)
	if !fellBack || nextDrop != "plain" || reason != "eof_ipopt_cooldown_exhausted" {
		t.Fatalf("expected fallback-plain (eof_ipopt_cooldown_exhausted), got next=%s fellBack=%t reason=%q", nextDrop, fellBack, reason)
	}
	if ok, r := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); !ok || r != "eof_ipopt_cooldown_exhausted" {
		t.Fatalf("expected host plain bypass active with eof_ipopt_cooldown_exhausted, got ok=%t reason=%q", ok, r)
	}
	// Other host must NOT be affected by host-scoped fallback-plain.
	if ok, _ := dpiEvasionDropCache.shouldBypassPlain(otherHost, "auto"); ok {
		t.Fatalf("expected fallback-plain to stay scoped to %s, not %s", host, otherHost)
	}
	// Second ipopt EOF after cooldown was already tried must also escalate to md5 (when supported) or plain.
	dpiEvasionDropCache.mu.Lock()
	dpiEvasionDropCache.entries[host].plainUntil = time.Time{}
	dpiEvasionDropCache.entries[host].ttlVerified = true
	dpiEvasionDropCache.mu.Unlock()
	nextDrop, fellBack, _ = dpiEvasionDropCache.recordIPOptEOF(host, true, true)
	if !fellBack || nextDrop != "md5" {
		t.Fatalf("expected second ipopt cooldown with md5OK=true to escalate to md5, got next=%s fellBack=%t", nextDrop, fellBack)
	}
	// Network epoch reset clears fallback-plain cleanly.
	dpiEvasionDropCache.reset()
	if ok, _ := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); ok {
		t.Fatalf("expected reset() to clear plain fallback on network epoch change")
	}
}

func TestDpiEvasionTTLIPOptForgiveNeverLoopsToTTL(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "104.18.32.47"
	dpiEvasionDropCache.recordMeasuredForSNI(host, "chatgpt.com", 14)

	// Exhaust ttl -> ipopt.
	dpiEvasionDropCache.recordEOF(host, 12)
	dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	dpiEvasionDropCache.recordEOF(host, 13)
	nextDrop, fellBack, _ := dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || nextDrop != "ipopt" {
		t.Fatalf("expected ttl -> ipopt, got next=%s fellBack=%t", nextDrop, fellBack)
	}

	// Put ipopt in cooldown/struck, then hit ttl EOF again without md5 support.
	dpiEvasionDropCache.failedWithCaps(host, "ipopt", true, false, false)
	nextDrop, fellBack, _ = dpiEvasionDropCache.failedWithCaps(host, "ipopt", true, false, false)
	if !fellBack || nextDrop != "plain" {
		t.Fatalf("expected exhausted ipopt after ttl failure to escalate to plain, got next=%s fellBack=%t", nextDrop, fellBack)
	}
	if ok, reason := dpiEvasionDropCache.shouldBypassPlain(host, "auto"); !ok || (reason != "eof_ipopt_forgive_exhausted" && reason != "eof_ipopt_cooldown_exhausted") {
		t.Fatalf("expected plain bypass active with exhausted reason, got ok=%t reason=%q", ok, reason)
	}

	// Ensure ttl failure while ipopt is in cooldown never bounces from=ttl to=ttl forgiven=true.
	dpiEvasionDropCache.mu.Lock()
	e := dpiEvasionDropCache.entries[host]
	e.plainUntil = time.Time{}
	e.eofFails = ttlStrikeLimit
	e.ttlFails = ttlStrikeLimit
	dpiEvasionDropCache.mu.Unlock()
	nextDrop, fellBack, forgiven := dpiEvasionDropCache.failedWithCaps(host, "ttl", true, false, false)
	if forgiven || nextDrop != "plain" || !fellBack {
		t.Fatalf("expected no forgive loop from ttl->ttl; want plain/fellBack=true/forgiven=false, got next=%s fellBack=%t forgiven=%t", nextDrop, fellBack, forgiven)
	}
}

func TestDpiEvasionTLSAlertBlocksEOFResetAndVerify(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "172.64.155.209"
	dpiEvasionDropCache.recordMeasuredForSNI(host, "chatgpt.com", 14)
	dpiEvasionDropCache.recordEOF(host, 12)

	// Build a decoySniConn that received a 7-byte fatal TLS alert record with match=neither.
	serverConn, clientConn := net.Pipe()
	defer serverConn.Close()
	defer clientConn.Close()

	c := &decoySniConn{
		Conn:          clientConn,
		allowFallback: true,
	}
	att := &decoyAttempt{
		host: host,
		drop: "ttl",
		ttl:  12,
	}
	c.attempt.Store(att)
	c.realHelloVerified.Store(true)
	c.respChecked.Store(true)
	c.lastMatch.Store("neither")
	c.sawAlert.Store(true)
	c.rxBytes.Store(7)

	go func() {
		_, _ = serverConn.Write([]byte{0x15, 0x03, 0x03, 0x00, 0x02, 0x02, 0x28})
	}()

	buf := make([]byte, 32)
	_, _ = c.Read(buf)

	dpiEvasionDropCache.mu.RLock()
	e := dpiEvasionDropCache.entries[host]
	eofFails := e.eofFails
	ttlVerified := e.ttlVerified
	dpiEvasionDropCache.mu.RUnlock()

	if eofFails == 0 {
		t.Fatalf("expected fatal TLS alert to keep eofFails intact, got 0")
	}
	if ttlVerified {
		t.Fatalf("expected fatal TLS alert to never latch ttlVerified=true")
	}
}

func TestDpiEvasionDNSRedirectStormDetector(t *testing.T) {
	resetDpiEvasionRedirectStats()
	defer resetDpiEvasionRedirectStats()

	host := "104.18.32.47"
	base := time.Now()
	triggered := 0
	lastCount := 0
	for i := 0; i < dnsRedirectStormThreshold+50; i++ {
		cnt, storm := recordDpiEvasionRedirect(host, base.Add(time.Duration(i)*time.Millisecond))
		lastCount = cnt
		if storm {
			triggered++
		}
	}
	if lastCount != dnsRedirectStormThreshold+50 {
		t.Fatalf("expected redirect count %d, got %d", dnsRedirectStormThreshold+50, lastCount)
	}
	if triggered != 1 {
		t.Fatalf("expected exactly 1 storm warning during cooldown, got %d", triggered)
	}
	if currentRedirects10s() < int64(dnsRedirectStormThreshold) {
		t.Fatalf("expected currentRedirects10s >= %d, got %d", dnsRedirectStormThreshold, currentRedirects10s())
	}

	// After the 10s window elapses, count resets cleanly.
	cntAfter, stormAfter := recordDpiEvasionRedirect(host, base.Add(dnsRedirectStormWindow+time.Second))
	if cntAfter != 1 || stormAfter {
		t.Fatalf("expected reset to count=1 storm=false in new window, got count=%d storm=%t", cntAfter, stormAfter)
	}
}

func TestDpiEvasionNoDoubleIncrementOnSingleConnNoAnswerThenEOF(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	host := "172.64.155.209"
	dpiEvasionDropCache.recordMeasuredForSNI(host, "chatgpt.com", 14)

	serverConn, clientConn := net.Pipe()
	defer serverConn.Close()
	defer clientConn.Close()

	c := &decoySniConn{
		Conn:          clientConn,
		allowFallback: true,
	}
	att := &decoyAttempt{
		host: host,
		sni:  "chatgpt.com",
		drop: "ttl",
		ttl:  10,
		hops: 14,
	}
	c.attempt.Store(att)

	// 1) Simulate watchDecoy / Close no-answer verdict first.
	c.finishVerdict(att, false, false, "tcp_info_ack")
	// 2) Simulate EOF ssl-fail arriving ~15ms later on the same connection.
	c.emitSSLFail(att, io.EOF, false)

	dpiEvasionDropCache.mu.RLock()
	e := dpiEvasionDropCache.entries[host]
	ttlFails := e.ttlFails
	eofFails := e.eofFails
	curDrop := e.drop
	curTTL := e.ttl
	dpiEvasionDropCache.mu.RUnlock()

	if ttlFails != 1 {
		t.Fatalf("expected ttlFails=1 after single conn no-answer+eof, got %d (double-incremented)", ttlFails)
	}
	if eofFails != 1 {
		t.Fatalf("expected eofFails=1, got %d", eofFails)
	}
	if curTTL != 12 {
		t.Fatalf("expected stepped eff_ttl=%d (safe ceiling hops-2) so next conn tries it, got %d", 12, curTTL)
	}
	if curDrop != "ttl" {
		t.Fatalf("expected drop=ttl so stepped eff_ttl=12 is tried before fallback, got %q", curDrop)
	}
}

func TestDpiEvasionSinglePrefixInThrottledLogs(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	dpiEvasionLogMu.Lock()
	origLogState := dpiEvasionLogState
	dpiEvasionLogState = make(map[string]*dpiEvasionLogBucket)
	dpiEvasionLogMu.Unlock()
	defer func() {
		dpiEvasionDropCache = origCache
		dpiEvasionLogMu.Lock()
		dpiEvasionLogState = origLogState
		dpiEvasionLogMu.Unlock()
	}()

	// Capture stderr.
	origStderr := os.Stderr
	r, w, err := os.Pipe()
	if err != nil {
		t.Fatalf("os.Pipe failed: %v", err)
	}
	os.Stderr = w

	host := "104.18.32.47"
	dpiEvasionDropCache.recordMeasuredForSNI(host, "chatgpt.com", 14)
	// Pre-seed ttlFails=1 so the next EOF triggers both ssl-fail and fallback-drop.
	dpiEvasionDropCache.mu.Lock()
	dpiEvasionDropCache.entries[host].ttlFails = 1
	dpiEvasionDropCache.mu.Unlock()

	serverConn, clientConn := net.Pipe()
	defer serverConn.Close()
	defer clientConn.Close()
	c := &decoySniConn{
		Conn:          clientConn,
		allowFallback: true,
	}
	c.emitSSLFail(&decoyAttempt{
		host: host,
		sni:  "chatgpt.com",
		drop: "ttl",
		ttl:  11,
		hops: 14,
	}, io.EOF, false)

	_ = w.Close()
	os.Stderr = origStderr
	outBytes, _ := io.ReadAll(r)
	_ = r.Close()
	out := string(outBytes)

	for _, line := range strings.Split(strings.TrimSpace(out), "\n") {
		if strings.Contains(line, "comp=ssl-fail") {
			if n := strings.Count(line, "lvl=WARN comp=ssl-fail"); n != 1 {
				t.Fatalf("expected exactly 1 ssl-fail prefix, got %d in: %s", n, line)
			}
		}
		if strings.Contains(line, "comp=fallback-drop") {
			if n := strings.Count(line, "lvl=WARN comp=fallback-drop"); n != 1 {
				t.Fatalf("expected exactly 1 fallback-drop prefix, got %d in: %s", n, line)
			}
		}
	}
}

func TestDpiEvasionStickyRotationCoalescedAndCooldown(t *testing.T) {
	resetDpiEvasionRedirectStats()
	dpiEvasionIPCacheMu.Lock()
	clear(dpiEvasionIPStats)
	clear(dpiEvasionPinnedIP)
	dpiEvasionIPCacheMu.Unlock()
	defer resetDpiEvasionRedirectStats()

	origHost := "188.114.99.0"
	domain := "chatgpt.com"
	ip1 := netip.MustParseAddr("172.64.155.209")
	ip2 := netip.MustParseAddr("104.18.32.47")
	ip3 := netip.MustParseAddr("104.18.33.47")
	addrs := []netip.Addr{ip1, ip2, ip3}
	now := time.Now()

	// Concurrent rotation requests for the same target must coalesce and rotate only once.
	const workers = 12
	var wg sync.WaitGroup
	var rotatedCount atomic.Int32
	results := make([]netip.Addr, workers)
	start := make(chan struct{})
	for i := 0; i < workers; i++ {
		wg.Add(1)
		go func(idx int) {
			defer wg.Done()
			<-start
			chosen, rotated := rotateDpiEvasionCoalesced(origHost, domain, ip1, addrs, false, now)
			results[idx] = chosen
			if rotated {
				rotatedCount.Add(1)
			}
		}(i)
	}
	close(start)
	wg.Wait()

	if rc := rotatedCount.Load(); rc != 1 {
		t.Fatalf("expected exactly 1 coalesced rotation, got %d", rc)
	}
	sticky, locked, recentFailed := getStickyTargetIP(origHost, now)
	if !locked || sticky == ip1 || recentFailed != ip1 {
		t.Fatalf("expected locked sticky IP != %s with recentFailed=%s, got locked=%t sticky=%s failed=%s",
			ip1, ip1, locked, sticky, recentFailed)
	}
	for i, r := range results {
		if r != sticky {
			t.Fatalf("worker %d got %s, expected coalesced %s", i, r, sticky)
		}
	}

	// Storm cooldown suppresses repeated rotations and increments atomic counter.
	var stormTriggers int
	for i := 0; i < dnsRedirectStormThreshold+6; i++ {
		if _, storm := recordDpiEvasionRedirect(origHost, now); storm {
			stormTriggers++
		}
	}
	if stormTriggers != 1 {
		t.Fatalf("expected exactly 1 storm trigger during cooldown, got %d", stormTriggers)
	}
	if sup := dpiEvasionStormSuppressed.Load(); sup < 4 {
		t.Fatalf("expected suppressed storm counter >= 4, got %d", sup)
	}
	if emitted, count := maybeLogStormSummary(now); !emitted || count < 4 {
		t.Fatalf("expected summary emission with count >= 4, got emitted=%t count=%d", emitted, count)
	}
	if emitted, _ := maybeLogStormSummary(now.Add(2 * time.Second)); emitted {
		t.Fatalf("expected summary to be throttled within 10s window")
	}

	// After lockedUntil expires, rotating away from sticky should avoid ping-ponging back to ip1.
	afterLock := now.Add(dnsRedirectStickyLockTTL + time.Second)
	next, ok := rotateDpiEvasionPinnedIPForTarget(origHost, domain, sticky, addrs, false, afterLock)
	if !ok || next == ip1 {
		t.Fatalf("expected rotation to skip recently failed %s, got ok=%t next=%s", ip1, ok, next)
	}
}

func TestDpiEvasionSmartInitialEffTTLAndPersistedProfile(t *testing.T) {
	if got := computeInitialEffTTL(10, 0); got != 10 {
		t.Fatalf("measured_hops=0 should fall back to cfgTtl=10, got %d", got)
	}
	if got := computeInitialEffTTL(10, -3); got != 10 {
		t.Fatalf("measured_hops<0 should fall back to cfgTtl=10, got %d", got)
	}
	if got := computeInitialEffTTL(10, 13); got != 10 {
		t.Fatalf("measured_hops=13, cfgTtl=10 should yield 10 (min(cfgTtl, hops-2)), got %d", got)
	}
	if got := computeInitialEffTTL(10, 14); got != 10 {
		t.Fatalf("measured_hops=14, cfgTtl=10 should yield 10 (min(cfgTtl, hops-2)), got %d", got)
	}
	if got := computeInitialEffTTL(14, 13); got != 11 {
		t.Fatalf("measured_hops=13, cfgTtl=14 should clamp to 11 (safe ceiling hops-2), got %d", got)
	}

	profileFile := filepath.Join(t.TempDir(), "ttl_profile.json")
	dc := newTTLCache(16)
	dc.profilePath = profileFile
	dc.recordMeasuredForSNI("172.64.155.209", "chatgpt.com", 13)
	dc.workedWithReason("172.64.155.209", "ttl", 11, "verified_reply")
	dc.flushProfileSave()

	// Rotating to another IP on the same (iface, netType, hops) reuses the proven good_ttl (clamped <= min(cfgTtl, hops-2)).
	dc.recordMeasuredForSNI("104.18.32.47", "chatgpt.com", 13)
	if drop, ttl, hops := dc.pickDropWithHopsForSNI("104.18.32.47", "chatgpt.com", "auto", 12, false, true); drop != "ttl" || ttl != 11 || hops != 13 {
		t.Fatalf("expected shared good_ttl=11 on rotated IP with cfgTtl=12, got (%s, %d, %d)", drop, ttl, hops)
	}
	if drop, ttl, hops := dc.pickDropWithHopsForSNI("104.18.32.47", "chatgpt.com", "auto", 10, false, true); drop != "ttl" || ttl != 10 || hops != 13 {
		t.Fatalf("expected good_ttl=11 capped to cfgTtl=10, got (%s, %d, %d)", drop, ttl, hops)
	}

	// A fresh ttlCache loading the same profile file recovers good_ttl=11 without re-probing (clamped <= min(cfgTtl, hops-2)).
	dc2 := newTTLCache(16)
	dc2.profilePath = profileFile
	dc2.recordMeasuredForSNI("104.18.33.47", "chatgpt.com", 13)
	if _, ttl := dc2.pickDrop("104.18.33.47", "auto", 12, false, true); ttl != 11 {
		t.Fatalf("expected persisted good_ttl=11 after reload with cfgTtl=12, got %d", ttl)
	}
	if _, ttl := dc2.pickDrop("104.18.33.47", "auto", 10, false, true); ttl != 10 {
		t.Fatalf("expected persisted good_ttl=11 capped to cfgTtl=10 after reload, got %d", ttl)
	}

	// Consecutive handshake failures evict the persisted good_ttl entry.
	for i := 0; i < goodTTLEvictFails; i++ {
		dc2.recordEOF("104.18.33.47", 12)
	}
	_, iface, netType := currentNetContext()
	dc2.mu.Lock()
	_, exists := dc2.lookupGoodTTLLocked(iface, netType, 13)
	dc2.mu.Unlock()
	if exists {
		t.Fatalf("expected good_ttl to be evicted after %d consecutive failures", goodTTLEvictFails)
	}
}

func TestDpiEvasionAdaptiveSettleFloorAndReset(t *testing.T) {
	resetAdaptiveSettle()
	defer resetAdaptiveSettle()

	base := rttSettleDuration(160 * time.Millisecond) // 40ms
	if base != 40*time.Millisecond {
		t.Fatalf("expected initial settle 40ms, got %v", base)
	}
	for i := 0; i < dpiEvasionSettleStableAfter+2; i++ {
		recordSettleSuccess()
	}
	reduced := rttSettleDuration(160 * time.Millisecond)
	if reduced >= base {
		t.Fatalf("expected adaptive settle < %v after streak, got %v", base, reduced)
	}
	if reduced < dpiEvasionSettleMin {
		t.Fatalf("expected adaptive settle >= floor %v, got %v", dpiEvasionSettleMin, reduced)
	}
	resetAdaptiveSettle()
	if afterReset := rttSettleDuration(160 * time.Millisecond); afterReset != base {
		t.Fatalf("expected settle reset to %v after ssl-fail, got %v", base, afterReset)
	}
}

func TestDpiEvasionRejectsCeilingAndOutlierHopSpikes(t *testing.T) {
	dc := newTTLCache(16)
	host := "104.18.32.47"
	sni := "chatgpt.com"

	// Establish a healthy baseline: hops=13, default cfgTtl=10 -> eff_ttl=10 (min(10, hops-2)).
	eff := dc.recordMeasuredForSNI(host, sni, 13)
	if eff != 10 {
		t.Fatalf("expected baseline eff_ttl=10, got %d", eff)
	}

	// Ceiling value (hopLast=30) must be rejected without modifying baseline.
	if got := dc.recordMeasuredForSNI(host, sni, hopLast); got != 0 {
		t.Fatalf("expected probe ceiling hopLast=%d rejected (0), got %d", hopLast, got)
	}
	drop, ttl, hops := dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, true)
	if drop != "ttl" || ttl != 10 || hops != 13 {
		t.Fatalf("expected baseline preserved after ceiling reject (ttl,10,13), got (%s,%d,%d)", drop, ttl, hops)
	}

	// Sharp upward spike (> hopOutlierMaxDelta above baseline) must also be rejected.
	if got := dc.recordMeasuredForSNI(host, sni, 25); got != 0 {
		t.Fatalf("expected outlier spike hops=25 rejected (0), got %d", got)
	}
	_, ttl, hops = dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, true)
	if ttl != 10 || hops != 13 {
		t.Fatalf("expected baseline preserved after spike reject (10,13), got (%d,%d)", ttl, hops)
	}

	// First EOF steps up to safe ceiling hops-2 (11); subsequent EOF must NOT overshoot 11.
	next, stepped, _ := dc.recordEOF(host, ttl)
	if !stepped || next != 11 {
		t.Fatalf("expected first eof-step to reach safe ceiling 11, got next=%d stepped=%t", next, stepped)
	}
	next2, stepped2, _ := dc.recordEOF(host, next)
	if stepped2 || next2 != 11 {
		t.Fatalf("expected eof-step capped at safe ceiling 11, got next=%d stepped=%t", next2, stepped2)
	}
}

func TestDpiEvasionPersistsGoodDropModeForFastStartup(t *testing.T) {
	tmpDir := t.TempDir()
	profilePath := filepath.Join(tmpDir, "dpi_ttl_profile.json")
	dc := newTTLCache(16)
	dc.profilePath = profilePath

	_, iface, netType := currentNetContext()
	host := "172.64.155.209"
	sni := "chatgpt.com"
	dc.recordMeasuredForSNI(host, sni, 13)
	dc.workedWithReason(host, "ipopt", 12, "verdict_handshake_progress")
	dc.flushProfileSave()

	// Cold cache loading the persisted profile should immediately seed (ipopt, 10) before hop probing.
	dcCold := newTTLCache(16)
	dcCold.profilePath = profilePath
	dcCold.mu.Lock()
	pHops, pTTL, pDrop, ok := dcCold.lookupLastGoodProfileLocked(iface, netType)
	dcCold.mu.Unlock()
	if !ok || pHops != 13 || pTTL != 10 || pDrop != "ipopt" {
		t.Fatalf("expected persisted profile (13,10,ipopt,true), got (%d,%d,%q,%t)", pHops, pTTL, pDrop, ok)
	}

	drop, ttl, hops := dcCold.pickDropWithHopsForSNI("104.18.33.47", sni, "auto", 10, false, true)
	if drop != "ipopt" || ttl != 10 || hops != 13 {
		t.Fatalf("expected cold pick pre-seeded to (ipopt,10,13), got (%s,%d,%d)", drop, ttl, hops)
	}
}

func TestDpiEvasionAlertImmediateFallbackAndWindowThreshold(t *testing.T) {
	if dpiEvasionFailWindowThreshold != 2 {
		t.Fatalf("expected dpiEvasionFailWindowThreshold=2, got %d", dpiEvasionFailWindowThreshold)
	}

	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() {
		dpiEvasionDropCache = origCache
	}()

	// Non-alert failure triggers failedWithCaps on the 2nd failure in the window (threshold=2), not the 1st.
	winHost := "198.51.100.10"
	dpiEvasionDropCache.recordMeasuredForSNI(winHost, "chatgpt.com", 14)
	if next, fb, plain := dpiEvasionDropCache.recordWindowedFailure(winHost, "ttl", "ssl_fail_reset", false, true, false, true); fb || plain || next != "ttl" {
		t.Fatalf("expected 1st non-alert failure not to escalate, got (%s, fb=%t, plain=%t)", next, fb, plain)
	}
	dpiEvasionDropCache.mu.RLock()
	winCount1 := dpiEvasionDropCache.entries[winHost].failWinCount
	ttlFails1 := dpiEvasionDropCache.entries[winHost].ttlFails
	dpiEvasionDropCache.mu.RUnlock()
	if winCount1 != 1 || ttlFails1 != 0 {
		t.Fatalf("expected failWinCount=1 ttlFails=0 after 1st non-alert failure, got win=%d ttlFails=%d", winCount1, ttlFails1)
	}
	if _, _, plain := dpiEvasionDropCache.recordWindowedFailure(winHost, "ttl", "ssl_fail_reset", false, true, false, true); plain {
		t.Fatalf("expected 2nd non-alert failure not to jump directly to plain")
	}
	dpiEvasionDropCache.mu.RLock()
	winCount2 := dpiEvasionDropCache.entries[winHost].failWinCount
	ttlFails2 := dpiEvasionDropCache.entries[winHost].ttlFails
	dpiEvasionDropCache.mu.RUnlock()
	if winCount2 != 0 || ttlFails2 != 1 {
		t.Fatalf("expected window threshold=2 to flush and record ttlFails=1, got win=%d ttlFails=%d", winCount2, ttlFails2)
	}

	// Reset throttled log state so prior tests do not suppress this assertion's output.
	dpiEvasionLogMu.Lock()
	origLogState := dpiEvasionLogState
	dpiEvasionLogState = make(map[string]*dpiEvasionLogBucket)
	dpiEvasionLogMu.Unlock()
	defer func() {
		dpiEvasionLogMu.Lock()
		dpiEvasionLogState = origLogState
		dpiEvasionLogMu.Unlock()
	}()

	// Capture stderr to verify reason=alert_immediate on the very 1st alert.
	origStderr := os.Stderr
	r, w, err := os.Pipe()
	if err != nil {
		t.Fatalf("os.Pipe: %v", err)
	}
	os.Stderr = w
	defer func() {
		os.Stderr = origStderr
	}()

	alertHost := "172.64.155.209"
	dpiEvasionDropCache.recordMeasuredForSNI(alertHost, "chatgpt.com", 14)
	// Confirm cold start eff_ttl is capped at min(10, 12)=10.
	if drop, ttl, hops := dpiEvasionDropCache.pickDropWithHopsForSNI(alertHost, "chatgpt.com", "auto", 10, false, true); drop != "ttl" || ttl != 10 || hops != 14 {
		t.Fatalf("expected cold pick (ttl,10,14), got (%s,%d,%d)", drop, ttl, hops)
	}

	serverConn, clientConn := net.Pipe()
	defer serverConn.Close()
	defer clientConn.Close()
	c := &decoySniConn{
		Conn:          clientConn,
		allowFallback: true,
	}
	c.sawAlert.Store(true)
	c.rxBytes.Store(7)
	c.emitSSLFail(&decoyAttempt{
		host: alertHost,
		sni:  "chatgpt.com",
		drop: "ttl",
		ttl:  10,
		hops: 14,
	}, errors.New("tls alert record"), false)

	_ = w.Close()
	os.Stderr = origStderr
	outBytes, _ := io.ReadAll(r)
	_ = r.Close()
	out := string(outBytes)

	if !strings.Contains(out, "comp=fallback-drop") && !strings.Contains(out, "comp=fallback-plain") {
		t.Fatalf("expected immediate fallback log on 1st alert, got: %s", out)
	}
	if !strings.Contains(out, "reason=alert_immediate") {
		t.Fatalf("expected reason=alert_immediate in fallback log, got: %s", out)
	}

	// Entry should have stepped down TTL (10->9) and escalated away from ttl immediately.
	dpiEvasionDropCache.mu.RLock()
	e := dpiEvasionDropCache.entries[alertHost]
	gotDrop := e.drop
	gotTTL := e.ttl
	gotStruck := e.struck["ttl"]
	dpiEvasionDropCache.mu.RUnlock()
	if !gotStruck || gotDrop == "ttl" || gotDrop == "" {
		t.Fatalf("expected ttl struck and escalated immediately on alert, got drop=%q struck=%t", gotDrop, gotStruck)
	}
	if gotTTL != 9 {
		t.Fatalf("expected eff_ttl stepped down 10->9 on alert_immediate, got %d", gotTTL)
	}
}

func TestRecordMeasuredForSNICappedRespectsCfgTTLOverGoodTTL(t *testing.T) {
	dc := newTTLCache(16)
	_, iface, netType := currentNetContext()
	dc.mu.Lock()
	dc.profileLoaded = true
	dc.recordGoodTTLLocked(iface, netType, 13, 11)
	dc.mu.Unlock()

	host := "172.64.155.209"
	// cfgTtl=10 must cap eff_ttl to min(10, 13-2)=10 even when persisted goodTTL is 11.
	if eff := dc.recordMeasuredForSNICapped(host, "chatgpt.com", 13, 10); eff != 10 {
		t.Fatalf("expected eff_ttl=10 (capped by cfgTtl over goodTTL=11), got %d", eff)
	}
	if drop, ttl, hops := dc.pickDropWithHopsForSNI(host, "chatgpt.com", "auto", 10, false, true); drop != "ttl" || ttl != 10 || hops != 13 {
		t.Fatalf("expected pickDropWithHopsForSNI (ttl,10,13), got (%s,%d,%d)", drop, ttl, hops)
	}
	// Smaller cfgTtl=8 must also cap eff_ttl to 8.
	if eff := dc.recordMeasuredForSNICapped(host, "chatgpt.com", 13, 8); eff != 8 {
		t.Fatalf("expected eff_ttl=8 (capped by cfgTtl=8), got %d", eff)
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

func TestFallbackDropIPOptDoesNotRevertOnInFlightEOFOrHopsMeasured(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	host := "104.18.32.47"
	sni := "chatgpt.com"
	_, iface, netType := currentNetContext()
	dpiEvasionDropCache.mu.Lock()
	dpiEvasionDropCache.profileLoaded = true
	dpiEvasionDropCache.recordGoodTTLLocked(iface, netType, 13, 10)
	dpiEvasionDropCache.mu.Unlock()

	// Seed measured hops=13, cfgTtl=10 -> eff_ttl=10.
	if eff := dpiEvasionDropCache.recordMeasuredForSNICapped(host, sni, 13, 10); eff != 10 {
		t.Fatalf("expected initial eff_ttl=10, got %d", eff)
	}

	// Simulate fallback-drop ttl -> ipopt via no_answer_window (exact b211 full_5.log flow).
	var nextDrop string
	var fellBack bool
	for i := 0; i < dpiEvasionFailWindowThreshold; i++ {
		nextDrop, fellBack, _ = dpiEvasionDropCache.recordWindowedFailure(
			host, "ttl", "no_answer_window", false, true, false, true,
		)
	}
	if !fellBack || nextDrop != "ipopt" {
		t.Fatalf("expected fallback-drop ttl -> ipopt, got next=%s fellBack=%t", nextDrop, fellBack)
	}

	// Simulate stale in-flight ttl connection failing with EOF after fallback-drop to ipopt.
	serverConn, clientConn := net.Pipe()
	defer serverConn.Close()
	defer clientConn.Close()
	c := &decoySniConn{
		Conn:          clientConn,
		host:          host,
		sni:           sni,
		ttl:           10,
		cfgTtl:        10,
		drop:          "ttl",
		allowFallback: true,
		openedAt:      time.Now(),
	}
	att := &decoyAttempt{
		host: host,
		sni:  sni,
		drop: "ttl",
		ttl:  10,
		hops: 13,
	}
	c.attempt.Store(att)
	c.emitSSLFail(att, io.EOF, false)

	// Direct recordEOFForSNI must also be a no-op once host escalated to ipopt.
	if _, stepped, eofCount := dpiEvasionDropCache.recordEOFForSNI(host, sni, 10); stepped || eofCount != 0 {
		t.Fatalf("expected stale recordEOFForSNI ignored after ipopt fallback, got stepped=%t eofCount=%d", stepped, eofCount)
	}

	// Simulate hops-measured arriving after fallback-drop (even with prior guessed/eof state).
	dpiEvasionDropCache.mu.Lock()
	e := dpiEvasionDropCache.entries[host]
	e.guessed = true
	e.eofFails = 1
	e.ttl = 11
	dpiEvasionDropCache.mu.Unlock()
	if eff := dpiEvasionDropCache.recordMeasuredForSNICapped(host, sni, 13, 10); eff != 11 {
		t.Fatalf("expected stepped ttl=11 preserved under eofFails=1, got %d", eff)
	}

	// Next pickDropWithHopsForSNI must STILL return ipopt (never reverting to ttl).
	drop, ttl, hops := dpiEvasionDropCache.pickDropWithHopsForSNI(host, sni, "auto", 10, false, true)
	if drop != "ipopt" {
		t.Fatalf("expected drop=ipopt after in-flight EOF and hops-measured, got drop=%s ttl=%d hops=%d", drop, ttl, hops)
	}
	if ttl != 11 || hops != 13 {
		t.Fatalf("expected preserved (ttl=11, hops=13), got (ttl=%d, hops=%d)", ttl, hops)
	}
}

type fakeRawConn struct{}

func (fakeRawConn) Control(f func(fd uintptr)) error   { return nil }
func (fakeRawConn) Read(f func(fd uintptr) bool) error { return nil }
func (fakeRawConn) Write(f func(fd uintptr) bool) error { return nil }

func TestDpiEvasionWaitLoopsPromptOnDeadlineAndClose(t *testing.T) {
	// Expired deadline returns promptly with os.ErrDeadlineExceeded.
	start := time.Now()
	ok, err := waitNotSentEmptyWithPollDeadline(fakeRawConn{}, time.Second, 16*time.Millisecond, start.Add(-time.Millisecond), nil)
	if ok || !errors.Is(err, os.ErrDeadlineExceeded) {
		t.Fatalf("expected deadline exceeded, got ok=%v err=%v", ok, err)
	}
	if elapsed := time.Since(start); elapsed > 100*time.Millisecond {
		t.Fatalf("expected prompt return on expired deadline, took %v", elapsed)
	}

	// Closed socket returns promptly with net.ErrClosed.
	start = time.Now()
	ok, err = waitNotSentEmptyWithPollDeadline(fakeRawConn{}, time.Second, 16*time.Millisecond, time.Time{}, func() bool { return true })
	if ok || !errors.Is(err, net.ErrClosed) {
		t.Fatalf("expected net.ErrClosed, got ok=%v err=%v", ok, err)
	}
	if elapsed := time.Since(start); elapsed > 100*time.Millisecond {
		t.Fatalf("expected prompt return on closed conn, took %v", elapsed)
	}

	// Short deadline caps settle sleep in waitDecoyFlushedWithPollDeadline.
	start = time.Now()
	ok, err = waitDecoyFlushedWithPollDeadline(fakeRawConn{}, 200*time.Millisecond, 16*time.Millisecond, start, start.Add(25*time.Millisecond), nil)
	if ok || !errors.Is(err, os.ErrDeadlineExceeded) {
		t.Fatalf("expected deadline exceeded during settle, got ok=%v err=%v", ok, err)
	}
	if elapsed := time.Since(start); elapsed > 150*time.Millisecond {
		t.Fatalf("expected settle sleep capped by short deadline, took %v", elapsed)
	}
}

func TestDpiEvasionPollBackoffCapAndSettleRemainder(t *testing.T) {
	if dpiEvasionPollInterval > time.Millisecond {
		t.Fatalf("expected first poll sleep <= 1ms, got %v", dpiEvasionPollInterval)
	}
	for _, rtt := range []time.Duration{0, 2 * time.Millisecond, 20 * time.Millisecond, 80 * time.Millisecond, 1200 * time.Millisecond} {
		capD := rttPollBackoffCap(rtt)
		if capD < dpiEvasionPollInterval || capD > 16*time.Millisecond {
			t.Fatalf("rtt=%v: expected backoff cap in [1ms, 16ms], got %v", rtt, capD)
		}
	}
	if got := normalizePollCap(100 * time.Millisecond); got != 16*time.Millisecond {
		t.Fatalf("expected normalizePollCap(100ms)=16ms, got %v", got)
	}

	t0 := time.Unix(1000, 0)
	if rem := settleRemaining(50*time.Millisecond, t0, t0.Add(18*time.Millisecond)); rem != 32*time.Millisecond {
		t.Fatalf("expected remaining 32ms, got %v", rem)
	}
	if rem := settleRemaining(50*time.Millisecond, t0, t0.Add(60*time.Millisecond)); rem != 0 {
		t.Fatalf("expected remaining 0 when drain exceeds settle, got %v", rem)
	}
}

func TestDpiEvasionKeyedAdaptiveSettleIsolation(t *testing.T) {
	dpiEvasionSettleMu.Lock()
	origTable := dpiEvasionSettleTable
	dpiEvasionSettleTable = make(map[settleKey]*settleState)
	dpiEvasionSettleMu.Unlock()
	defer func() {
		dpiEvasionSettleMu.Lock()
		dpiEvasionSettleTable = origTable
		dpiEvasionSettleMu.Unlock()
	}()

	wifiKey := settleKey{iface: "wlan0", netType: "wifi", drop: "ttl"}
	cellKey := settleKey{iface: "rmnet0", netType: "cellular", drop: "ttl"}

	base := rttSettleDurationForKey(160*time.Millisecond, wifiKey)
	for i := 0; i < dpiEvasionSettleStableAfter+2; i++ {
		recordSettleSuccessForKey(wifiKey)
		recordSettleSuccessForKey(cellKey)
	}
	wifiReduced := rttSettleDurationForKey(160*time.Millisecond, wifiKey)
	cellReduced := rttSettleDurationForKey(160*time.Millisecond, cellKey)
	if wifiReduced >= base || cellReduced >= base {
		t.Fatalf("expected both keys reduced below %v, got wifi=%v cell=%v", base, wifiReduced, cellReduced)
	}
	// Resetting wifiKey must NOT reset cellKey.
	resetAdaptiveSettleForKey(wifiKey)
	if got := rttSettleDurationForKey(160*time.Millisecond, wifiKey); got != base {
		t.Fatalf("expected wifiKey reset to %v, got %v", base, got)
	}
	if got := rttSettleDurationForKey(160*time.Millisecond, cellKey); got != cellReduced {
		t.Fatalf("expected cellKey unchanged at %v, got %v", cellReduced, got)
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

func TestDpiEvasionNetContextKeyedDropStateIsolation(t *testing.T) {
	t.Setenv(dpiEvasionNetIfaceEnvVar, "wlan0")
	t.Setenv(dpiEvasionNetTypeEnvVar, "wifi")
	t.Setenv(dpiEvasionNetEpochEnvVar, "1")

	dc := newTTLCache(4)
	host := "104.18.32.47"
	sni := "chatgpt.com"

	// Record Wi-Fi hop measurement and escalate Wi-Fi to ipopt.
	dc.recordMeasuredForSNICapped(host, sni, 12, 10)
	dc.failedWithCaps(host, "ttl", true, false, false)
	nextDrop, fellBack, _ := dc.failedWithCaps(host, "ttl", true, false, false)
	if !fellBack || nextDrop != "ipopt" {
		t.Fatalf("expected wifi to escalate to ipopt, got drop=%s fellBack=%t", nextDrop, fellBack)
	}
	if d, _, _ := dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, false); d != "ipopt" {
		t.Fatalf("expected wifi pick=ipopt, got %s", d)
	}

	// Switch to cellular (rmnet0): Wi-Fi ipopt fallback must NOT carry over.
	t.Setenv(dpiEvasionNetIfaceEnvVar, "rmnet0")
	t.Setenv(dpiEvasionNetTypeEnvVar, "cellular")
	t.Setenv(dpiEvasionNetEpochEnvVar, "2")
	dCell, ttlCell, hopsCell := dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, false)
	if dCell != "ttl" || hopsCell != 0 || ttlCell != 10 {
		t.Fatalf("expected clean cellular state (ttl, 10, 0), got drop=%s ttl=%d hops=%d", dCell, ttlCell, hopsCell)
	}

	// Explicit user drop stays explicit regardless of cached auto state.
	if dExp, ttlExp, _ := dc.pickDropWithHopsForSNI(host, sni, "ipopt", 10, false, false); dExp != "ipopt" || ttlExp != 10 {
		t.Fatalf("expected explicit ipopt unchanged, got %s ttl=%d", dExp, ttlExp)
	}
	if dExp, ttlExp, _ := dc.pickDropWithHopsForSNI(host, sni, "ttl", 12, false, false); dExp != "ttl" || ttlExp != 12 {
		t.Fatalf("expected explicit ttl=12 unchanged, got %s ttl=%d", dExp, ttlExp)
	}

	// Switch back to Wi-Fi: its ipopt state is still intact and isolated.
	t.Setenv(dpiEvasionNetIfaceEnvVar, "wlan0")
	t.Setenv(dpiEvasionNetTypeEnvVar, "wifi")
	t.Setenv(dpiEvasionNetEpochEnvVar, "1")
	if dWifi, _, _ := dc.pickDropWithHopsForSNI(host, sni, "auto", 10, false, false); dWifi != "ipopt" {
		t.Fatalf("expected wifi state preserved as ipopt, got %s", dWifi)
	}

	// Bounded cache eviction check.
	for i := 0; i < 10; i++ {
		dc.mu.Lock()
		_ = dc.getOrCreateLocked("10.0.0." + string(rune('1'+i)))
		dc.mu.Unlock()
	}
	dc.mu.RLock()
	entriesLen := len(dc.entries)
	dc.mu.RUnlock()
	if entriesLen > dc.max {
		t.Fatalf("expected entries bounded by max=%d, got %d", dc.max, entriesLen)
	}
}

func TestDpiEvasionShortConfirmedCloseEscalationAndNoPoison(t *testing.T) {
	t.Setenv(dpiEvasionNetIfaceEnvVar, "rmnet0")
	t.Setenv(dpiEvasionNetTypeEnvVar, "cellular")
	t.Setenv(dpiEvasionNetEpochEnvVar, "10")

	dc := newTTLCache(16)
	ipoptHost := "104.18.32.50"

	// 1. Single short confirmed close must NOT poison ipopt state.
	d, ttl, fb, plain, stepped := dc.recordShortConfirmedCloseFailure(ipoptHost, "ipopt", 10, 14, false, false)
	if d != "ipopt" || fb || plain || stepped || ttl != 10 {
		t.Fatalf("single short close must not escalate ipopt: drop=%s ttl=%d fb=%t plain=%t stepped=%t", d, ttl, fb, plain, stepped)
	}
	if bypass, _ := dc.shouldBypassPlain(ipoptHost, "auto"); bypass {
		t.Fatalf("single short close must not activate plain fallback")
	}

	// 2. Second short confirmed close in window escalates ipopt -> frag (before md5/plain).
	d, _, fb, plain, _ = dc.recordShortConfirmedCloseFailure(ipoptHost, "ipopt", 10, 14, false, false)
	if d != "frag" || !fb || plain {
		t.Fatalf("expected repeated short close on ipopt -> frag, got drop=%s fb=%t plain=%t", d, fb, plain)
	}
	if bypass, _ := dc.shouldBypassPlain(ipoptHost, "auto"); bypass {
		t.Fatalf("frag escalation must be tried before plain fallback")
	}
	// 2b. Repeated short confirmed close on frag escalates to frag_tcp before md5/plain.
	dc.recordShortConfirmedCloseFailure(ipoptHost, "frag", 10, 14, false, false)
	d, _, fb, plain, _ = dc.recordShortConfirmedCloseFailure(ipoptHost, "frag", 10, 14, false, false)
	if d != "frag_tcp" || !fb || plain {
		t.Fatalf("expected repeated short close on frag -> frag_tcp, got drop=%s fb=%t plain=%t", d, fb, plain)
	}
	if bypass, _ := dc.shouldBypassPlain(ipoptHost, "auto"); bypass {
		t.Fatalf("frag_tcp escalation must be tried before plain fallback")
	}
	// 2c. Repeated short confirmed close on frag_tcp (md5 unsupported) escalates to plain with short TTL.
	dc.recordShortConfirmedCloseFailure(ipoptHost, "frag_tcp", 10, 14, false, false)
	d, _, fb, plain, _ = dc.recordShortConfirmedCloseFailure(ipoptHost, "frag_tcp", 10, 14, false, false)
	if d != "plain" || !fb || !plain {
		t.Fatalf("expected repeated short close on frag_tcp -> plain fallback, got drop=%s fb=%t plain=%t", d, fb, plain)
	}
	if bypass, reason := dc.shouldBypassPlain(ipoptHost, "auto"); !bypass || reason != "short_confirmed_close" {
		t.Fatalf("expected shouldBypassPlain=true reason=short_confirmed_close, got %t %q", bypass, reason)
	}
	dc.mu.RLock()
	eIpopt, _ := dc.entryLocked(ipoptHost)
	remPlain := time.Until(eIpopt.plainUntil)
	dc.mu.RUnlock()
	if remPlain <= 0 || remPlain > plainFallbackShortTTL+5*time.Second {
		t.Fatalf("expected short plain fallback TTL <= %v, got %v", plainFallbackShortTTL, remPlain)
	}

	// 3. TTL mode with measured hops=14, ttl=10: secondary bounded step-up (10->11->12), never >= hops, then escalate to frag.
	ttlHost := "104.18.32.51"
	dc.recordMeasuredForSNICapped(ttlHost, "chatgpt.com", 14, 10)
	// First window: single close does nothing; second steps 10 -> 11.
	dc.recordShortConfirmedCloseFailure(ttlHost, "ttl", 10, 14, false, false)
	d, nextTtl, fb, plain, stepped := dc.recordShortConfirmedCloseFailure(ttlHost, "ttl", 10, 14, false, false)
	if d != "ttl" || !stepped || nextTtl != 11 || fb || plain {
		t.Fatalf("expected first ttl step-up 10->11, got drop=%s ttl=%d stepped=%t fb=%t plain=%t", d, nextTtl, stepped, fb, plain)
	}
	// Second window: steps 11 -> 12 (bounded by dpiEvasionShortCloseMaxSteps=2 and < hops=14).
	dc.recordShortConfirmedCloseFailure(ttlHost, "ttl", 11, 14, false, false)
	d, nextTtl, fb, plain, stepped = dc.recordShortConfirmedCloseFailure(ttlHost, "ttl", 11, 14, false, false)
	if d != "ttl" || !stepped || nextTtl != 12 || fb || plain {
		t.Fatalf("expected second ttl step-up 11->12, got drop=%s ttl=%d stepped=%t fb=%t plain=%t", d, nextTtl, stepped, fb, plain)
	}
	if nextTtl >= 14 {
		t.Fatalf("ttl step-up must never reach measured hops=14, got %d", nextTtl)
	}
	// After step-up budget exhausted, next repeated short close escalates to frag (before ipopt/md5/plain).
	dc.recordShortConfirmedCloseFailure(ttlHost, "ttl", 12, 14, false, false)
	d, _, fb, _, stepped = dc.recordShortConfirmedCloseFailure(ttlHost, "ttl", 12, 14, false, false)
	if stepped || d != "frag" || !fb {
		t.Fatalf("expected ttl escalation to frag after step budget exhausted, got drop=%s fb=%t stepped=%t", d, fb, stepped)
	}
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

func TestDpiEvasionRTTSettleFloorAndDecoyQueueDrain(t *testing.T) {
	dpiEvasionSettleMu.Lock()
	origTable := dpiEvasionSettleTable
	dpiEvasionSettleTable = make(map[settleKey]*settleState)
	dpiEvasionSettleMu.Unlock()
	defer func() {
		dpiEvasionSettleMu.Lock()
		dpiEvasionSettleTable = origTable
		dpiEvasionSettleMu.Unlock()
	}()

	cellKey := settleKey{iface: "rmnet0", netType: "cellular", drop: "ttl"}
	wifiKey := settleKey{iface: "wlan0", netType: "wifi", drop: "ttl"}
	rtt := 160 * time.Millisecond

	for i := 0; i < 20; i++ {
		recordSettleSuccessForKey(cellKey)
		recordSettleSuccessForKey(wifiKey)
	}
	cellFloor := rttSettleFloorForKey(rtt, cellKey)
	wifiFloor := rttSettleFloorForKey(rtt, wifiKey)
	cellSettle := rttSettleDurationForKey(rtt, cellKey)
	wifiSettle := rttSettleDurationForKey(rtt, wifiKey)

	if cellSettle < cellFloor || cellSettle <= dpiEvasionSettleMin {
		t.Fatalf("expected cellular settle >= %v (and > %v), got %v", cellFloor, dpiEvasionSettleMin, cellSettle)
	}
	if wifiSettle < wifiFloor || wifiSettle <= dpiEvasionSettleMin {
		t.Fatalf("expected wifi settle >= %v (and > %v), got %v", wifiFloor, dpiEvasionSettleMin, wifiSettle)
	}

	base := tcpBaseline{bytesAcked: 1000}
	if decoyQueueDrained(nil, base, true, 128) {
		t.Fatalf("nil TCP_INFO must not report queue drained")
	}
	if decoyQueueDrained(&unix.TCPInfo{State: bpfTcpClose, Notsent_bytes: 0}, base, true, 128) {
		t.Fatalf("closed socket must not report queue drained")
	}
	if decoyQueueDrained(&unix.TCPInfo{State: bpfTcpEstablished, Notsent_bytes: 64, Bytes_acked: 1000}, base, true, 128) {
		t.Fatalf("unsent bytes without acked progress must not report queue drained")
	}
	if !decoyQueueDrained(&unix.TCPInfo{State: bpfTcpEstablished, Notsent_bytes: 0, Bytes_acked: 1000}, base, true, 128) {
		t.Fatalf("Notsent_bytes==0 on established socket must report queue drained")
	}
	if !decoyQueueDrained(&unix.TCPInfo{State: bpfTcpEstablished, Notsent_bytes: 64, Bytes_acked: 1128}, base, true, 128) {
		t.Fatalf("Bytes_acked >= base+decoyLen must report queue drained")
	}
}

func TestDpiEvasionLocalEndpointOverridesStaleEnvHint(t *testing.T) {
	origResolve := resolveIfaceForLocalIPFn
	origCache := dpiEvasionDropCache
	origEpoch := dpiEvasionNetEpoch.Load()
	dpiEvasionNetMu.Lock()
	origIP := dpiEvasionLastLocalIP
	origIface := dpiEvasionLastIface
	origType := dpiEvasionLastNetType
	dpiEvasionLastLocalIP = netip.MustParseAddr("192.168.1.50")
	dpiEvasionLastIface = "wlan0"
	dpiEvasionLastNetType = "wifi"
	dpiEvasionNetMu.Unlock()
	dpiEvasionDropCache = newTTLCache(16)
	t.Setenv(dpiEvasionNetIfaceEnvVar, "wlan0")
	t.Setenv(dpiEvasionNetTypeEnvVar, "wifi")
	defer func() {
		resolveIfaceForLocalIPFn = origResolve
		dpiEvasionDropCache = origCache
		dpiEvasionNetEpoch.Store(origEpoch)
		dpiEvasionNetMu.Lock()
		dpiEvasionLastLocalIP = origIP
		dpiEvasionLastIface = origIface
		dpiEvasionLastNetType = origType
		dpiEvasionNetMu.Unlock()
	}()

	// Seed Wi-Fi ipopt entry under wlan0|wifi.
	dpiEvasionDropCache.mu.Lock()
	wifiEntry := dpiEvasionDropCache.getOrCreateLocked("104.18.32.52")
	wifiEntry.drop = "ipopt"
	dpiEvasionDropCache.mu.Unlock()

	// Actual socket local IP belongs to rmnet0 despite stale wlan0/wifi env vars.
	resolveIfaceForLocalIPFn = func(ip netip.Addr) string {
		if ip.String() == "10.50.60.70" {
			return "rmnet0"
		}
		return ""
	}
	changed := observeDpiEvasionLocalEndpoint(&net.TCPAddr{IP: net.ParseIP("10.50.60.70"), Port: 41234}, "")
	if !changed {
		t.Fatalf("expected network change when local IP maps to rmnet0 vs stale wlan0")
	}
	epoch, iface, netType := currentNetContext()
	if epoch <= origEpoch {
		t.Fatalf("expected netEpoch to increment from %d, got %d", origEpoch, epoch)
	}
	if iface != "rmnet0" || netType != "cellular" {
		t.Fatalf("expected iface=rmnet0 net_type=cellular, got iface=%q net_type=%q", iface, netType)
	}
	// Under cellular context, Wi-Fi ipopt state must NOT be reused.
	if drop, _ := dpiEvasionDropCache.pick("104.18.32.52", "auto", 0, false); drop == "ipopt" {
		t.Fatalf("expected stale Wi-Fi ipopt state not to leak into rmnet0/cellular context")
	}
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
	if dpiEvasionMD5Supported() {
		dpiEvasionDropCache.mu.RLock()
		e, _ := dpiEvasionDropCache.entryLocked(host)
		dropAfter := ""
		if e != nil {
			dropAfter = e.drop
		}
		dpiEvasionDropCache.mu.RUnlock()
		if dropAfter != "md5" {
			t.Fatalf("expected second short confirmed close on frag_tcp with md5 supported to escalate to md5, got %q", dropAfter)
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

type captureWriteConn struct {
	net.Conn
	writes [][]byte
}

func (c *captureWriteConn) Write(p []byte) (int, error) {
	cp := make([]byte, len(p))
	copy(cp, p)
	c.writes = append(c.writes, cp)
	return len(p), nil
}

func (c *captureWriteConn) Close() error { return nil }

func buildTestClientHelloWithPQKeyShareBeforeSNI(sni string, sidLen, pqLen int) []byte {
	sniBytes := []byte(sni)
	sniExt := make([]byte, 9+len(sniBytes))
	binary.BigEndian.PutUint16(sniExt[0:2], 0)
	binary.BigEndian.PutUint16(sniExt[2:4], uint16(5+len(sniBytes)))
	binary.BigEndian.PutUint16(sniExt[4:6], uint16(3+len(sniBytes)))
	sniExt[6] = 0
	binary.BigEndian.PutUint16(sniExt[7:9], uint16(len(sniBytes)))
	copy(sniExt[9:], sniBytes)

	pqExt := make([]byte, 4+pqLen)
	binary.BigEndian.PutUint16(pqExt[0:2], 51) // key_share
	binary.BigEndian.PutUint16(pqExt[2:4], uint16(pqLen))

	exts := append(pqExt, sniExt...)

	body := make([]byte, 0, 160+len(exts))
	body = append(body, 0x03, 0x03) // version
	body = append(body, make([]byte, 32)...)
	body = append(body, byte(sidLen))
	body = append(body, make([]byte, sidLen)...)
	body = append(body, 0x00, 0x02, 0x13, 0x01) // cipher suites
	body = append(body, 0x01, 0x00)             // compression
	body = append(body, byte(len(exts)>>8), byte(len(exts)))
	body = append(body, exts...)

	hs := make([]byte, 4+len(body))
	hs[0] = 0x01 // ClientHello
	hs[1] = byte(len(body) >> 16)
	hs[2] = byte(len(body) >> 8)
	hs[3] = byte(len(body))
	copy(hs[4:], body)

	rec := make([]byte, 5+len(hs))
	rec[0] = 0x16
	rec[1], rec[2] = 0x03, 0x01
	rec[3] = byte(len(hs) >> 8)
	rec[4] = byte(len(hs))
	copy(rec[5:], hs)
	return rec
}

func TestDpiEvasionFragmentClientHelloSNISplitByteExact(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	cases := []struct {
		name  string
		sni   string
		hello []byte
	}{
		{name: "standard", sni: "chatgpt.com", hello: buildTestClientHello("chatgpt.com", 32)},
		{name: "pq_keyshare_before_sni", sni: "chatgpt.com", hello: buildTestClientHelloWithPQKeyShareBeforeSNI("chatgpt.com", 32, 1600)},
		{name: "short_sni", sni: "a.co", hello: buildTestClientHello("a.co", 32)},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			sniIdx := bytes.Index(tc.hello, []byte(tc.sni))
			if sniIdx < 0 {
				t.Fatalf("test ClientHello missing SNI %q", tc.sni)
			}
			sniStart, sniEnd, ok := clientHelloSNISpan(tc.hello)
			if !ok || sniStart != sniIdx || sniEnd != sniIdx+len(tc.sni) {
				t.Fatalf("unexpected SNI span: ok=%t got=[%d,%d) want=[%d,%d)", ok, sniStart, sniEnd, sniIdx, sniIdx+len(tc.sni))
			}
			cuts, _, _, ok := clientHelloSNICuts(tc.hello, fragMaxSNISegments)
			if !ok || len(cuts) == 0 {
				t.Fatalf("expected >=1 SNI cut for %q", tc.sni)
			}
			prev := sniStart
			for _, cut := range cuts {
				if cut <= prev || cut >= sniEnd {
					t.Fatalf("cut=%d not strictly inside (%d, %d)", cut, prev, sniEnd)
				}
				prev = cut
			}

			capConn := &captureWriteConn{}
			c := &decoySniConn{
				Conn:     capConn,
				host:     "104.18.32.55",
				sni:      tc.sni,
				openedAt: time.Now(),
			}
			written, err := c.sendFragmentedClientHello(tc.hello, 0, 14)
			if err != nil {
				t.Fatalf("sendFragmentedClientHello error: %v", err)
			}
			if written != len(tc.hello) {
				t.Fatalf("expected Write len=%d, got %d", len(tc.hello), written)
			}
			if c.txBytes.Load() != int64(len(tc.hello)) {
				t.Fatalf("expected txBytes=%d after frag send, got %d", len(tc.hello), c.txBytes.Load())
			}
			wantSegs := len(cuts) + 1
			if len(capConn.writes) != wantSegs {
				t.Fatalf("expected %d separate TLS record writes, got %d", wantSegs, len(capConn.writes))
			}
			var reassembled []byte
			for i, rec := range capConn.writes {
				if len(rec) <= tlsRecordHeaderSize || rec[0] != tlsRecordHandshake {
					t.Fatalf("record %d invalid TLS handshake header: len=%d type=%#x", i, len(rec), rec[0])
				}
				rLen := int(binary.BigEndian.Uint16(rec[3:5]))
				if tlsRecordHeaderSize+rLen != len(rec) {
					t.Fatalf("record %d length mismatch: header=%d actual=%d", i, rLen, len(rec)-tlsRecordHeaderSize)
				}
				reassembled = append(reassembled, rec[tlsRecordHeaderSize:]...)
			}
			origBody := tc.hello[tlsRecordHeaderSize:]
			if !bytes.Equal(reassembled, origBody) {
				t.Fatalf("reassembled fragmented ClientHello body mismatch: got %d bytes, want %d", len(reassembled), len(origBody))
			}

			// Subsequent Write() calls (both slow path and fastPath) accumulate txBytes so worked() can pass on frag.
			c.handshakeConfirmed.Store(true)
			extra := bytes.Repeat([]byte{0x42}, dpiEvasionConfirmedMinTxBytes)
			if _, err := c.Write(extra); err != nil {
				t.Fatalf("unexpected post-frag Write error: %v", err)
			}
			c.fastPath.Store(true)
			if _, err := c.Write([]byte("more")); err != nil {
				t.Fatalf("unexpected fastPath Write error: %v", err)
			}
			wantTx := int64(len(tc.hello) + len(extra) + 4)
			if c.txBytes.Load() != wantTx {
				t.Fatalf("expected accumulated txBytes=%d, got %d", wantTx, c.txBytes.Load())
			}
			c.rxBytes.Store(dpiEvasionConfirmedMinRxBytes)
			if !c.maybeRecordWorked(c.attempt.Load(), "tls_sustained_progress") {
				t.Fatalf("expected frag conn with real tx+rx progress to record worked()")
			}
		})
	}

	// Verify wrap_bypass host-window throttling suppresses duplicate spam in same window.
	dpiEvasionBypassLogMu.Lock()
	clear(dpiEvasionBypassLog)
	dpiEvasionBypassLogMu.Unlock()
	if !shouldLogHostWindow("wrap_bypass", "104.18.32.55", "short_confirmed_close") {
		t.Fatalf("first wrap_bypass log for host must be emitted")
	}
	if shouldLogHostWindow("wrap_bypass", "104.18.32.55", "short_confirmed_close") {
		t.Fatalf("duplicate wrap_bypass log for same host/window must be suppressed")
	}
	if !shouldLogHostWindow("wrap_bypass", "104.18.32.56", "short_confirmed_close") {
		t.Fatalf("wrap_bypass log for different host must be emitted")
	}
}

func TestDpiEvasionTcpSegmentedClientHelloByteExact(t *testing.T) {
	sni := "chatgpt.com"
	hello := buildTestClientHelloWithPQKeyShareBeforeSNI(sni, 32, 1600)
	sniIdx := bytes.Index(hello, []byte(sni))
	if sniIdx < 0 {
		t.Fatalf("test ClientHello missing SNI %q", sni)
	}
	capConn := &captureWriteConn{}
	c := &decoySniConn{
		Conn:     capConn,
		host:     "104.18.32.55",
		sni:      sni,
		openedAt: time.Now(),
	}
	written, err := c.sendTcpSegmentedClientHello(hello, 0, 14, 0)
	if err != nil {
		t.Fatalf("sendTcpSegmentedClientHello error: %v", err)
	}
	if written != len(hello) {
		t.Fatalf("expected written=%d, got %d", len(hello), written)
	}
	if c.txBytes.Load() != int64(len(hello)) {
		t.Fatalf("expected txBytes=%d, got %d", len(hello), c.txBytes.Load())
	}
	if len(capConn.writes) < 2 {
		t.Fatalf("expected multiple raw TCP segments, got %d", len(capConn.writes))
	}
	var joined []byte
	for _, seg := range capConn.writes {
		joined = append(joined, seg...)
	}
	if !bytes.Equal(joined, hello) {
		t.Fatalf("raw TCP segmented ClientHello mismatch: got %d bytes, want %d", len(joined), len(hello))
	}
	if att := c.attempt.Load(); att == nil || att.drop != "frag_tcp" {
		t.Fatalf("expected attempt.drop=frag_tcp, got %+v", att)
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

func TestDpiEvasionDNSStaleWhileRevalidateNonBlocking(t *testing.T) {
	origLookup := dpiEvasionLookupIP
	defer func() {
		dpiEvasionLookupIP = origLookup
		resetDpiEvasionCaches()
	}()
	resetDpiEvasionCaches()

	baseGoroutines := runtime.NumGoroutine()
	domain := "swr.example"
	dpiEvasionDnsCacheMu.Lock()
	putDpiEvasionDnsCacheLocked(domain, dpiEvasionDnsCacheEntry{
		addrs:     []netip.Addr{netip.MustParseAddr("172.64.155.10")},
		expiresAt: time.Now().Add(-time.Second),
	}, time.Now())
	dpiEvasionDnsCacheMu.Unlock()

	var calls atomic.Int32
	started := make(chan struct{})
	release := make(chan struct{})
	dpiEvasionLookupIP = func(ctx context.Context, d string) ([]netip.Addr, error) {
		if calls.Add(1) == 1 {
			close(started)
		}
		<-release
		return []netip.Addr{netip.MustParseAddr("172.64.155.20")}, nil
	}

	// Dial lookup must return stale address immediately without blocking on slow DNS refresh.
	start := time.Now()
	addrs, err := lookupDpiEvasionIPsCached(context.Background(), domain)
	elapsed := time.Since(start)
	if err != nil || len(addrs) != 1 || addrs[0].String() != "172.64.155.10" {
		t.Fatalf("expected immediate stale addr 172.64.155.10, got addrs=%v err=%v", addrs, err)
	}
	if elapsed > 100*time.Millisecond {
		t.Fatalf("expected non-blocking SWR return, took %v", elapsed)
	}

	select {
	case <-started:
	case <-time.After(time.Second):
		t.Fatal("expected background SWR refresh to start")
	}

	// Concurrent callers while refresh is in flight must not spawn extra flights.
	for i := 0; i < 5; i++ {
		got, gotErr := lookupDpiEvasionIPsCached(context.Background(), domain)
		if gotErr != nil || len(got) != 1 || got[0].String() != "172.64.155.10" {
			t.Fatalf("expected stale addr during refresh, got %v err=%v", got, gotErr)
		}
	}
	if c := calls.Load(); c != 1 {
		t.Fatalf("expected single-flight background refresh (1 call), got %d", c)
	}

	close(release)
	deadline := time.Now().Add(time.Second)
	for time.Now().Before(deadline) {
		dpiEvasionDnsCacheMu.RLock()
		e := dpiEvasionDnsCache[domain]
		dpiEvasionDnsCacheMu.RUnlock()
		if len(e.addrs) == 1 && e.addrs[0].String() == "172.64.155.20" {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	dpiEvasionDnsCacheMu.RLock()
	after := dpiEvasionDnsCache[domain]
	dpiEvasionDnsCacheMu.RUnlock()
	if len(after.addrs) != 1 || after.addrs[0].String() != "172.64.155.20" {
		t.Fatalf("expected refreshed addr 172.64.155.20, got %+v", after)
	}

	time.Sleep(20 * time.Millisecond)
	if g := runtime.NumGoroutine(); g > baseGoroutines+1 {
		t.Fatalf("possible goroutine leak after SWR refresh: base=%d now=%d", baseGoroutines, g)
	}
}

func TestDpiEvasionPrewarmPoolCapTTLNetChangeAndNoLeak(t *testing.T) {
	if dpiEvasionPrewarmMaxPerKey != 1 {
		t.Fatalf("expected dpiEvasionPrewarmMaxPerKey=1, got %d", dpiEvasionPrewarmMaxPerKey)
	}
	if dpiEvasionPrewarmIdleTTL != 5*time.Second {
		t.Fatalf("expected dpiEvasionPrewarmIdleTTL=5s, got %v", dpiEvasionPrewarmIdleTTL)
	}

	baseGoroutines := runtime.NumGoroutine()
	pool := newPrewarmConnPool()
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

func TestDpiEvasionAsyncProfileSaveNoLockHeldAndCoalesces(t *testing.T) {
	baseGoroutines := runtime.NumGoroutine()
	profileFile := filepath.Join(t.TempDir(), "async_ttl_profile.json")
	dc := newTTLCache(16)
	dc.profilePath = profileFile

	// Rapid updates must coalesce safely and persist the latest TTL without holding dc.mu during IO.
	for ttl := 6; ttl <= 11; ttl++ {
		dc.mu.Lock()
		d, p := dc.recordGoodProfileLocked("wlan0", "wifi", 14, ttl, "ttl")
		dc.mu.Unlock()
		if len(d) > 0 && p != "" {
			dc.enqueueProfileSave(d, p)
		}
	}
	dc.flushProfileSave()

	dc2 := newTTLCache(16)
	dc2.profilePath = profileFile
	dc2.mu.Lock()
	got, ok := dc2.lookupGoodTTLLocked("wlan0", "wifi", 14)
	dc2.mu.Unlock()
	if !ok || got != 11 {
		t.Fatalf("expected coalesced async profile save TTL=11, got ok=%v ttl=%d", ok, got)
	}

	time.Sleep(20 * time.Millisecond)
	if g := runtime.NumGoroutine(); g > baseGoroutines+1 {
		t.Fatalf("possible goroutine leak after async profile save: base=%d now=%d", baseGoroutines, g)
	}
}




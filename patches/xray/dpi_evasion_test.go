//go:build linux

package internet

import (
	"context"
	"io"
	"net"
	"os"
	"strings"
	"sync"
	"syscall"
	"testing"
	"time"

	"golang.org/x/sys/unix"
)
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

func TestDpiEvasionRTTTimerClamping(t *testing.T) {
	resetAdaptiveSettle()
	defer resetAdaptiveSettle()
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
	if got := rttSettleDuration(160 * time.Millisecond); got != 20*time.Millisecond {
		t.Fatalf("expected 160ms RTT settle 20ms (floor rtt/8 with 10%% default), got %v", got)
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

func TestDpiEvasionRTTSettleDurationForDrop(t *testing.T) {
	resetAdaptiveSettle()
	defer resetAdaptiveSettle()
	// Fast ttl path stays clamped to [10ms, 50ms]; with 10% default, 136ms*10% clamps up to rtt/8=17ms floor.
	sTtl, maxTtl := rttSettleDurationForDrop(136*time.Millisecond, "ttl")
	if sTtl != 17*time.Millisecond || maxTtl != dpiEvasionSettleMax {
		t.Fatalf("expected ttl settle=17ms max=%v, got %v max=%v", dpiEvasionSettleMax, sTtl, maxTtl)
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

func TestDpiEvasionAdaptiveSettleFloorAndReset(t *testing.T) {
	resetAdaptiveSettle()
	defer resetAdaptiveSettle()

	tuning := defaultDpiEvasionTuning()
	tuning.settleRttPct = 25
	key := currentSettleKey("ttl")
	base := rttSettleDurationForKeyWithTuning(160*time.Millisecond, key, tuning) // 40ms
	if base != 40*time.Millisecond {
		t.Fatalf("expected initial settle 40ms, got %v", base)
	}
	for i := 0; i < dpiEvasionSettleStableAfter+2; i++ {
		recordSettleSuccess()
	}
	reduced := rttSettleDurationForKeyWithTuning(160*time.Millisecond, key, tuning)
	if reduced >= base {
		t.Fatalf("expected adaptive settle < %v after streak, got %v", base, reduced)
	}
	if reduced < dpiEvasionSettleMin {
		t.Fatalf("expected adaptive settle >= floor %v, got %v", dpiEvasionSettleMin, reduced)
	}
	resetAdaptiveSettle()
	if afterReset := rttSettleDurationForKeyWithTuning(160*time.Millisecond, key, tuning); afterReset != base {
		t.Fatalf("expected settle reset to %v after ssl-fail, got %v", base, afterReset)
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
	tuning := defaultDpiEvasionTuning()
	tuning.settleRttPct = 25

	base := rttSettleDurationForKeyWithTuning(160*time.Millisecond, wifiKey, tuning)
	for i := 0; i < dpiEvasionSettleStableAfter+2; i++ {
		recordSettleSuccessForKey(wifiKey)
		recordSettleSuccessForKey(cellKey)
	}
	wifiReduced := rttSettleDurationForKeyWithTuning(160*time.Millisecond, wifiKey, tuning)
	cellReduced := rttSettleDurationForKeyWithTuning(160*time.Millisecond, cellKey, tuning)
	if wifiReduced >= base || cellReduced >= base {
		t.Fatalf("expected both keys reduced below %v, got wifi=%v cell=%v", base, wifiReduced, cellReduced)
	}
	// Resetting wifiKey must NOT reset cellKey.
	resetAdaptiveSettleForKey(wifiKey)
	if got := rttSettleDurationForKeyWithTuning(160*time.Millisecond, wifiKey, tuning); got != base {
		t.Fatalf("expected wifiKey reset to %v, got %v", base, got)
	}
	if got := rttSettleDurationForKeyWithTuning(160*time.Millisecond, cellKey, tuning); got != cellReduced {
		t.Fatalf("expected cellKey unchanged at %v, got %v", cellReduced, got)
	}
}

func TestDpiEvasionTuningDefaultsClampAndInvalid(t *testing.T) {
	def := defaultDpiEvasionTuning()
	if def.settleFloor != 10*time.Millisecond || def.settleRttPct != 10 {
		t.Fatalf("expected default settle=(10ms, 10%%), got (%v, %d%%)", def.settleFloor, def.settleRttPct)
	}
	cfg, err := parseDpiEvasionSpec("dns.auto.chatgpt.com")
	if err != nil {
		t.Fatalf("parse dot spec failed: %v", err)
	}
	if cfg.tuning != def {
		t.Fatalf("expected default tuning %+v, got %+v", def, cfg.tuning)
	}

	// Out-of-range values clamp cleanly on dot-syntax + semicolon suffix.
	clampedCfg, err := parseDpiEvasionSpec("dns.auto.chatgpt.com;settle_floor_ms=1;settle_rtt_pct=99;burst_rx=10;burst_tx=999999;sustained_rx=999999;sustained_tx=1;prewarm_max=9;prewarm_idle_s=999")
	if err != nil {
		t.Fatalf("parse clamped dot spec failed: %v", err)
	}
	ct := clampedCfg.tuning
	if ct.settleFloor != dpiEvasionSettleFloorMin {
		t.Fatalf("settleFloor=%v want %v", ct.settleFloor, dpiEvasionSettleFloorMin)
	}
	if ct.settleRttPct != dpiEvasionSettleRttPctMax {
		t.Fatalf("settleRttPct=%d want %d", ct.settleRttPct, dpiEvasionSettleRttPctMax)
	}
	if ct.burstRx != dpiEvasionConfirmedMinRxMin || ct.burstTx != dpiEvasionConfirmedMinTxMax {
		t.Fatalf("burst=(%d,%d) want (%d,%d)", ct.burstRx, ct.burstTx, dpiEvasionConfirmedMinRxMin, dpiEvasionConfirmedMinTxMax)
	}
	if ct.sustainedRx != dpiEvasionConfirmedLowRxMax || ct.sustainedTx != dpiEvasionConfirmedLowTxMin {
		t.Fatalf("sustained=(%d,%d) want (%d,%d)", ct.sustainedRx, ct.sustainedTx, dpiEvasionConfirmedLowRxMax, dpiEvasionConfirmedLowTxMin)
	}
	if ct.prewarmMaxPerKey != dpiEvasionPrewarmMaxPerKeyMax || ct.prewarmIdleTTL != time.Duration(dpiEvasionPrewarmIdleMaxSec)*time.Second {
		t.Fatalf("prewarm=(%d,%v) want (%d,%ds)", ct.prewarmMaxPerKey, ct.prewarmIdleTTL, dpiEvasionPrewarmMaxPerKeyMax, dpiEvasionPrewarmIdleMaxSec)
	}

	// Invalid / non-numeric tokens are ignored and fall back to defaults.
	badCfg, err := parseDpiEvasionSpec("mode=decoy_sni;sni=chatgpt.com;settle_floor_ms=abc;burst_rx=bad;prewarm_max=nope;prewarm_idle_s=xyz")
	if err != nil {
		t.Fatalf("parse kv spec with invalid tuning failed: %v", err)
	}
	if badCfg.tuning != def {
		t.Fatalf("expected invalid tuning to fall back to defaults %+v, got %+v", def, badCfg.tuning)
	}
}

func TestDpiEvasionTuningSettleHelpersAndEffectiveLog(t *testing.T) {
	dpiEvasionSettleMu.Lock()
	origTable := dpiEvasionSettleTable
	dpiEvasionSettleTable = make(map[settleKey]*settleState)
	dpiEvasionSettleMu.Unlock()
	defer func() {
		dpiEvasionSettleMu.Lock()
		dpiEvasionSettleTable = origTable
		dpiEvasionSettleMu.Unlock()
	}()

	key := settleKey{iface: "rmnet0", netType: "cellular", drop: "ttl"}
	custom := defaultDpiEvasionTuning()
	custom.settleFloor = 25 * time.Millisecond
	custom.settleRttPct = 40
	if got := rttSettleDurationForKeyWithTuning(0, key, custom); got != 25*time.Millisecond {
		t.Fatalf("zero RTT settle=%v want 25ms", got)
	}
	if got := rttSettleDurationForKeyWithTuning(100*time.Millisecond, key, custom); got != 40*time.Millisecond {
		t.Fatalf("100ms RTT @ 40%% settle=%v want 40ms", got)
	}

	line := formatEffectiveDpiTuning(7, custom)
	for _, want := range []string{
		"cid=7",
		"settle_floor_ms=25",
		"settle_rtt_pct=40",
		"burst_rx=16384",
		"burst_tx=4096",
		"sustained_rx=4096",
		"sustained_tx=2048",
		"prewarm_max=0",
		"prewarm_idle_s=5",
	} {
		if !strings.Contains(line, want) {
			t.Fatalf("formatEffectiveDpiTuning missing %q in %q", want, line)
		}
	}
}

func TestDpiEvasionTuningPrewarmApply(t *testing.T) {
	pool := newPrewarmConnPool()
	pool.applyTuning(99, 999*time.Second)
	if pool.maxPerKey != dpiEvasionPrewarmMaxPerKeyMax {
		t.Fatalf("maxPerKey=%d want %d", pool.maxPerKey, dpiEvasionPrewarmMaxPerKeyMax)
	}
	if pool.idleTTL != time.Duration(dpiEvasionPrewarmIdleMaxSec)*time.Second {
		t.Fatalf("idleTTL=%v want %ds", pool.idleTTL, dpiEvasionPrewarmIdleMaxSec)
	}
	pool.applyTuning(-5, 0)
	if pool.maxPerKey != dpiEvasionPrewarmMaxPerKeyMin {
		t.Fatalf("maxPerKey=%d want %d", pool.maxPerKey, dpiEvasionPrewarmMaxPerKeyMin)
	}
	if pool.idleTTL != dpiEvasionPrewarmIdleTTL {
		t.Fatalf("idleTTL=%v want default %v", pool.idleTTL, dpiEvasionPrewarmIdleTTL)
	}
}

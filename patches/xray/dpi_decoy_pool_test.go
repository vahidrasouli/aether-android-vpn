//go:build linux

package internet

import (
	"bytes"
	"encoding/binary"
	"io"
	"strings"
	"sync"
	"testing"
	"time"
)

func TestDpiEvasionDecoyPoolRotationOrder(t *testing.T) {
	now := time.Unix(1700000000, 0)
	r := newDecoySNIRotator([]string{"a.example", "b.example", "c.example"})
	r.nowFn = func() time.Time { return now }

	key := makeDecoyPoolKey("wlan0", "wifi", "1.1.1.1")
	want := []string{"a.example", "b.example", "c.example", "a.example", "b.example"}
	for i, exp := range want {
		got, reason := r.pick(key, "", true)
		if got != exp {
			t.Fatalf("pick %d: got %q, want %q (reason=%s)", i, got, exp, reason)
		}
		if reason != "pool_rotate" {
			t.Fatalf("pick %d: got reason %q, want pool_rotate", i, reason)
		}
	}

	// Rotation state is isolated per iface|netType|host.
	otherKey := makeDecoyPoolKey("rmnet0", "cellular", "1.1.1.1")
	got, _ := r.pick(otherKey, "", true)
	if got != "a.example" {
		t.Fatalf("otherKey first pick: got %q, want a.example", got)
	}
}

func TestDpiEvasionDecoyPoolFailureCooldownAndExpiry(t *testing.T) {
	now := time.Unix(1700000000, 0)
	r := newDecoySNIRotator([]string{"a.example", "b.example", "c.example"})
	r.nowFn = func() time.Time { return now }

	key := makeDecoyPoolKey("wlan0", "wifi", "2.2.2.2")
	r.recordFailure(key, "a.example")
	if !r.isCoolingDown(key, "a.example") {
		t.Fatalf("expected a.example to be in cooldown after failure")
	}

	// Next picks must skip cooled-down a.example.
	for i := 0; i < 4; i++ {
		got, _ := r.pick(key, "", true)
		if got == "a.example" {
			t.Fatalf("pick %d selected cooled-down a.example", i)
		}
	}

	// Advance past base cooldown (2m): a.example becomes eligible again.
	now = now.Add(decoySNICooldownBase + time.Second)
	if r.isCoolingDown(key, "a.example") {
		t.Fatalf("expected a.example cooldown to expire")
	}

	// Repeated failure escalates cooldown exponentially (4m) and caps at 10m.
	r.recordFailure(key, "a.example")
	now = now.Add(decoySNICooldownBase + time.Second)
	if !r.isCoolingDown(key, "a.example") {
		t.Fatalf("expected second failure cooldown (4m) to remain active at +2m1s")
	}
	now = now.Add(decoySNICooldownBase + time.Second)
	if r.isCoolingDown(key, "a.example") {
		t.Fatalf("expected second failure cooldown (4m) to expire at +4m2s")
	}

	// All entries cooled down: fail-safe picks earliest expiring entry instead of empty.
	r.recordFailure(key, "b.example")
	now = now.Add(10 * time.Second)
	r.recordFailure(key, "a.example")
	r.recordFailure(key, "c.example")
	got, reason := r.pick(key, "", true)
	if got != "b.example" || reason != "all_cooled_oldest" {
		t.Fatalf("all-cooled pick: got (%q, %q), want (b.example, all_cooled_oldest)", got, reason)
	}
}

func TestDpiEvasionDecoyPoolUserSNIPriorityAndFallback(t *testing.T) {
	now := time.Unix(1700000000, 0)
	r := newDecoySNIRotator([]string{"pool1.example", "pool2.example"})
	r.nowFn = func() time.Time { return now }

	key := makeDecoyPoolKey("wlan0", "wifi", "3.3.3.3")
	// Even if a pool winner exists, user-configured SNI stays first choice when not auto.
	r.recordWin(key, "pool2.example")
	got, reason := r.pick(key, "custom.example", false)
	if got != "custom.example" || reason != "user_sni" {
		t.Fatalf("user SNI priority: got (%q, %q), want (custom.example, user_sni)", got, reason)
	}

	// Once user SNI fails and enters cooldown, pool fallback engages.
	r.recordFailure(key, "custom.example")
	got, reason = r.pick(key, "custom.example", false)
	if got != "pool2.example" || reason != "winner_after_user_cd" {
		t.Fatalf("after user cooldown with winner: got (%q, %q), want (pool2.example, winner_after_user_cd)", got, reason)
	}

	// If winner also fails, rotates to healthy pool entry (never cooled custom.example).
	r.recordFailure(key, "pool2.example")
	got, reason = r.pick(key, "custom.example", false)
	if got != "pool1.example" || reason != "pool_rotate_after_user_cd" {
		t.Fatalf("after user+winner cooldown: got (%q, %q), want (pool1.example, pool_rotate_after_user_cd)", got, reason)
	}

	// After user SNI cooldown expires, user SNI regains first priority.
	now = now.Add(decoySNICooldownBase + time.Second)
	got, reason = r.pick(key, "custom.example", false)
	if got != "custom.example" || reason != "user_sni" {
		t.Fatalf("after user cooldown expiry: got (%q, %q), want (custom.example, user_sni)", got, reason)
	}
}

func TestDpiEvasionDecoyPoolWinningMemoryPerNetAndHost(t *testing.T) {
	now := time.Unix(1700000000, 0)
	r := newDecoySNIRotator([]string{"a.example", "b.example", "c.example"})
	r.nowFn = func() time.Time { return now }

	wifiKey := makeDecoyPoolKey("wlan0", "wifi", "4.4.4.4")
	cellKey := makeDecoyPoolKey("rmnet0", "cellular", "4.4.4.4")
	otherHostKey := makeDecoyPoolKey("wlan0", "wifi", "5.5.5.5")

	r.recordWin(wifiKey, "c.example")
	if got, reason := r.pick(wifiKey, "", true); got != "c.example" || reason != "winner" {
		t.Fatalf("wifi winning SNI: got (%q, %q), want (c.example, winner)", got, reason)
	}
	// Cellular and other host must NOT inherit wlan0|4.4.4.4's winning SNI.
	if w := r.winningSNI(cellKey); w != "" {
		t.Fatalf("cellKey unexpectedly inherited winner %q", w)
	}
	if w := r.winningSNI(otherHostKey); w != "" {
		t.Fatalf("otherHostKey unexpectedly inherited winner %q", w)
	}

	// Failure on the winner clears it so next pick rotates away.
	r.recordFailure(wifiKey, "c.example")
	if w := r.winningSNI(wifiKey); w != "" {
		t.Fatalf("expected winner cleared on failure, got %q", w)
	}
	if got, _ := r.pick(wifiKey, "", true); got == "c.example" {
		t.Fatalf("expected rotation away from failed winner c.example")
	}

	// Winner expires after winnerLifetime.
	r.recordWin(wifiKey, "b.example")
	now = now.Add(decoySNIWinnerLifetime + time.Second)
	if w := r.winningSNI(wifiKey); w != "" {
		t.Fatalf("expected expired winner to be cleared, got %q", w)
	}
}

func TestDpiEvasionDecoyPoolSpecAutoModeParsing(t *testing.T) {
	cfg, err := parseDpiEvasionSpec("auto")
	if err != nil || cfg == nil {
		t.Fatalf("parse auto failed: cfg=%v err=%v", cfg, err)
	}
	if !cfg.autoSni || cfg.sni != dpiEvasionDefaultSni {
		t.Fatalf("auto spec: got autoSni=%t sni=%q, want (true, %q)", cfg.autoSni, cfg.sni, dpiEvasionDefaultSni)
	}

	cfg2, err := parseDpiEvasionSpec("dns.auto.auto")
	if err != nil || cfg2 == nil {
		t.Fatalf("parse dns.auto.auto failed: cfg=%v err=%v", cfg2, err)
	}
	if !cfg2.autoSni || !cfg2.dnsRedirect {
		t.Fatalf("dns.auto.auto: got autoSni=%t dnsRedirect=%t, want (true, true)", cfg2.autoSni, cfg2.dnsRedirect)
	}

	cfgUser, err := parseDpiEvasionSpec("dns.auto.example.com")
	if err != nil || cfgUser == nil {
		t.Fatalf("parse dns.auto.example.com failed: cfg=%v err=%v", cfgUser, err)
	}
	if cfgUser.autoSni || cfgUser.sni != "example.com" {
		t.Fatalf("user SNI spec: got autoSni=%t sni=%q, want (false, example.com)", cfgUser.autoSni, cfgUser.sni)
	}
}

func TestDpiEvasionDecoyPoolNoFragSeededFirst(t *testing.T) {
	origNet := dpiEvasionLastIface
	origType := dpiEvasionLastNetType
	dpiEvasionNetMu.Lock()
	dpiEvasionLastIface = "wlan0"
	dpiEvasionLastNetType = "wifi"
	dpiEvasionNetMu.Unlock()
	defer func() {
		dpiEvasionNetMu.Lock()
		dpiEvasionLastIface = origNet
		dpiEvasionLastNetType = origType
		dpiEvasionNetMu.Unlock()
	}()

	for _, escDrop := range []string{"frag", "frag_tcp", "shard", "combo"} {
		dc := newTTLCache(16)
		dc.profileLoaded = true
		dc.goodTTLs[goodTTLKey{iface: "wlan0", netType: "wifi", hops: 12}] = &goodTTLEntry{
			TTL:       10,
			Drop:      escDrop,
			UpdatedAt: time.Now(),
		}
		dpiEvasionPlanner.reset()
		drop, _, _ := dc.pickDropWithHopsForSNIMode("198.51.100.1", "chatgpt.com", "auto", 10, false, false, true)
		if drop == "frag" || drop == "frag_tcp" || drop == "shard" || drop == "combo" {
			t.Fatalf("cold-start seeded escalation-only %q from persisted drop %q", drop, escDrop)
		}
		if drop != "ttl" {
			t.Fatalf("cold-start with persisted %q picked %q, want ttl", escDrop, drop)
		}
	}

	// Planner seedWinner must only consider decoy as cold-start opener.
	p := newDpiPlanner()
	key := makePlannerKey("wlan0", "wifi", "198.51.100.2", false)
	for i := 0; i < 5; i++ {
		p.recordOutcome(key, plannerStrategyFrag, plannerOutcomeWin)
	}
	if _, _, _, ok := p.seedWinner(key, []string{plannerStrategyDecoy}); ok {
		t.Fatalf("expected frag wins never to seed decoy-only cold-start opener")
	}
}

func reassembleTLSRecordBodies(data []byte) []byte {
	var out []byte
	pos := 0
	for pos+tlsRecordHeaderSize <= len(data) && data[pos] == tlsRecordHandshake {
		recLen := int(binary.BigEndian.Uint16(data[pos+3 : pos+5]))
		end := pos + tlsRecordHeaderSize + recLen
		if end > len(data) {
			break
		}
		out = append(out, data[pos+tlsRecordHeaderSize:end]...)
		pos = end
	}
	if pos < len(data) {
		out = append(out, data[pos:]...)
	}
	return out
}

func TestDpiEvasionDecoyPoolTemplateFPAndByteExactRealClientHello(t *testing.T) {
	realHello, err := smallDecoyHello("real.example.com")
	if err != nil {
		t.Fatalf("smallDecoyHello real failed: %v", err)
	}
	origCopy := copyBytes(realHello)
	origBody := reassembleTLSRecordBodies(realHello)

	p0 := selectDecoyTemplateProfile(0)
	p1 := selectDecoyTemplateProfile(1)
	if p0.id == p1.id {
		t.Fatalf("expected distinct template profiles for seq 0 and 1, both got %q", p0.id)
	}

	h0, err := freshDecoyHelloWithProfile("chatgpt.com", p0)
	if err != nil {
		t.Fatalf("freshDecoyHelloWithProfile p0 failed: %v", err)
	}
	h1, err := freshDecoyHelloWithProfile("chatgpt.com", p1)
	if err != nil {
		t.Fatalf("freshDecoyHelloWithProfile p1 failed: %v", err)
	}
	// Profile 0 (http/1.1) and profile 1 (h2, http/1.1) must differ in ALPN bytes.
	if bytes.Equal(h0, h1) {
		t.Fatalf("expected template profiles %q and %q to produce distinct decoy ClientHellos", p0.id, p1.id)
	}

	// Real ClientHello bytes must remain byte-exact across swap framing.
	plan, ok := buildDecoyPlanWithFP(realHello, "swap", "cloudflare.com", nil, nil, p1)
	if !ok {
		t.Fatalf("buildDecoyPlanWithFP swap failed: %s", plan.why)
	}
	if !bytes.Equal(realHello, origCopy) {
		t.Fatalf("buildDecoyPlanWithFP mutated caller realHello buffer")
	}
	combined := append(copyBytes(plan.real), plan.tail...)
	gotBody := reassembleTLSRecordBodies(combined)
	if !bytes.Equal(gotBody, origBody) {
		t.Fatalf("real ClientHello inner handshake bytes changed after framing (got %d B, want %d B)", len(gotBody), len(origBody))
	}
}

type syncBuffer struct {
	mu  sync.Mutex
	buf bytes.Buffer
}

func (b *syncBuffer) Write(p []byte) (int, error) {
	b.mu.Lock()
	defer b.mu.Unlock()
	return b.buf.Write(p)
}

func (b *syncBuffer) String() string {
	b.mu.Lock()
	defer b.mu.Unlock()
	return b.buf.String()
}

func TestDpiEvasionDecoyPoolDebugOnlyLogging(t *testing.T) {
	prevLevel := dpiEvasionLogLevelVal.Load()
	defer dpiEvasionLogLevelVal.Store(prevLevel)

	sb := &syncBuffer{}
	var w io.Writer = sb
	prevWriter := dpiEvasionDiagWriter.Swap(&w)
	defer dpiEvasionDiagWriter.Store(prevWriter)

	dpiEvasionLogLevelVal.Store(dpiLogWarn)
	logDpiEvasionDiag("decoy-pool", "cid=1 host=1.1.1.1 chosen_sni=cloudflare.com user_sni=chatgpt.com auto=true reason=pool_rotate fp=http11_x25519")

	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	logDpiEvasionDiag("decoy-pool", "cid=2 host=1.1.1.1 chosen_sni=grok.com user_sni=chatgpt.com auto=true reason=pool_rotate fp=h2_http11_x25519")

	out := sb.String()
	if strings.Contains(out, "cloudflare.com") {
		t.Fatalf("expected decoy-pool log suppressed at Warn level, got: %s", out)
	}
	if !strings.Contains(out, "grok.com") || !strings.Contains(out, "comp=decoy-pool") {
		t.Fatalf("expected decoy-pool log emitted at Debug level, got: %s", out)
	}
}

func TestDpiEvasionDecoyPoolDefaultMembers(t *testing.T) {
	hasGrok := false
	for _, s := range defaultDecoySNIPool {
		switch s {
		case "discord.com":
			t.Fatalf("defaultDecoySNIPool must not contain filtered domain %q", s)
		case "vercel.com":
			t.Fatalf("defaultDecoySNIPool must not contain non-Cloudflare domain %q", s)
		case "grok.com":
			hasGrok = true
		}
	}
	if !hasGrok {
		t.Fatalf("defaultDecoySNIPool must contain grok.com, got %v", defaultDecoySNIPool)
	}
}

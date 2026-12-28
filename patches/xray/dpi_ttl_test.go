//go:build linux

package internet

import (
	"context"
	"errors"
	"io"
	"net"
	"net/netip"
	"os"
	"path/filepath"
	"runtime"
	"strings"
	"sync/atomic"
	"syscall"
	"testing"
	"time"
)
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
	defer dc2.flushProfileSave()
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
	// 2c. Repeated short confirmed close on frag_tcp escalates to shard before md5/plain.
	dc.recordShortConfirmedCloseFailure(ipoptHost, "frag_tcp", 10, 14, false, false)
	d, _, fb, plain, _ = dc.recordShortConfirmedCloseFailure(ipoptHost, "frag_tcp", 10, 14, false, false)
	if d != "shard" || !fb || plain {
		t.Fatalf("expected repeated short close on frag_tcp -> shard, got drop=%s fb=%t plain=%t", d, fb, plain)
	}
	if bypass, _ := dc.shouldBypassPlain(ipoptHost, "auto"); bypass {
		t.Fatalf("shard escalation must be tried before plain fallback")
	}
	// 2d. Repeated short confirmed close on shard escalates to combo before md5/plain.
	dc.recordShortConfirmedCloseFailure(ipoptHost, "shard", 10, 14, false, false)
	d, _, fb, plain, _ = dc.recordShortConfirmedCloseFailure(ipoptHost, "shard", 10, 14, false, false)
	if d != "combo" || !fb || plain {
		t.Fatalf("expected repeated short close on shard -> combo, got drop=%s fb=%t plain=%t", d, fb, plain)
	}
	if bypass, _ := dc.shouldBypassPlain(ipoptHost, "auto"); bypass {
		t.Fatalf("combo escalation must be tried before plain fallback")
	}
	// 2e. Repeated short confirmed close on combo (md5 unsupported) escalates to plain with short TTL.
	dc.recordShortConfirmedCloseFailure(ipoptHost, "combo", 10, 14, false, false)
	d, _, fb, plain, _ = dc.recordShortConfirmedCloseFailure(ipoptHost, "combo", 10, 14, false, false)
	if d != "plain" || !fb || !plain {
		t.Fatalf("expected repeated short close on combo -> plain fallback, got drop=%s fb=%t plain=%t", d, fb, plain)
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

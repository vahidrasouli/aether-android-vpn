//go:build linux

package internet

import (
	"context"
	"errors"
	"net"
	"net/netip"
	"os"
	"runtime"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)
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

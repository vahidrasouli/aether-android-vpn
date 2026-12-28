//go:build linux

package internet

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/netip"
	"os"
	"runtime"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)
const (
	dnsRedirectStormWindow          = 10 * time.Second
	dnsRedirectStormThreshold       = 400
	dnsRedirectStormCooldown        = 15 * time.Second
	dnsRedirectStormBackoffMax      = 60 * time.Second
	dnsRedirectStormSummaryInterval = 10 * time.Second
	dnsRedirectStickyLockTTL        = 60 * time.Second
	dnsRedirectFailedIPCooldown     = 45 * time.Second
)

type stickyTargetEntry struct {
	resolvedIP  netip.Addr
	lockedUntil time.Time
	failedIP    netip.Addr
	failedUntil time.Time
}

type dpiEvasionRotateFlight struct {
	done    chan struct{}
	chosen  netip.Addr
	rotated bool
}

type dnsRedirectStormBucket struct {
	windowStart   time.Time
	count         int
	lastWarn      time.Time
	cooldownUntil time.Time
	backoff       time.Duration
}

var (
	dpiEvasionRedirectMu    sync.Mutex
	dpiEvasionRedirectStats = make(map[string]*dnsRedirectStormBucket)
	dpiEvasionRedirects10s  atomic.Int64
)

// recordDpiEvasionRedirect tracks redirects per host in a 10s window and signals once
// when a reconnect storm exceeds dnsRedirectStormThreshold, enforcing storm_cooldown
// with exponential backoff. While in cooldown, callers should only bump the atomic
// suppression counter (zero allocation).
func recordDpiEvasionRedirect(host string, now time.Time) (count10s int, storm bool) {
	if host == "" {
		host = "*"
	}
	dpiEvasionRedirectMu.Lock()
	defer dpiEvasionRedirectMu.Unlock()
	if len(dpiEvasionRedirectStats) > 256 {
		for k, v := range dpiEvasionRedirectStats {
			if now.Sub(v.windowStart) > dnsRedirectStormWindow*2 && !now.Before(v.cooldownUntil) {
				delete(dpiEvasionRedirectStats, k)
			}
		}
		if len(dpiEvasionRedirectStats) > 256 {
			clear(dpiEvasionRedirectStats)
		}
	}
	b, ok := dpiEvasionRedirectStats[host]
	if !ok {
		b = &dnsRedirectStormBucket{windowStart: now}
		dpiEvasionRedirectStats[host] = b
	} else if now.Sub(b.windowStart) >= dnsRedirectStormWindow {
		// Reset backoff only after staying quiet past the cooldown window.
		if !b.cooldownUntil.IsZero() && now.After(b.cooldownUntil.Add(dnsRedirectStormWindow)) {
			b.backoff = 0
		}
		b.windowStart = now
		b.count = 0
	}
	b.count++
	count10s = b.count
	dpiEvasionRedirects10s.Store(int64(count10s))
	if b.count > dnsRedirectStormThreshold {
		if now.Before(b.cooldownUntil) {
			dpiEvasionStormSuppressed.Add(1)
			return count10s, false
		}
		if b.backoff <= 0 {
			b.backoff = dnsRedirectStormCooldown
		} else {
			b.backoff *= 2
			if b.backoff > dnsRedirectStormBackoffMax {
				b.backoff = dnsRedirectStormBackoffMax
			}
		}
		b.cooldownUntil = now.Add(b.backoff)
		b.lastWarn = now
		storm = true
	}
	return count10s, storm
}

// maybeLogStormSummary emits at most one summary line every 10s when storm redirects were suppressed.
func maybeLogStormSummary(now time.Time) (emitted bool, suppressed int64) {
	lastNs := dpiEvasionStormLastSummaryNs.Load()
	nowNs := now.UnixNano()
	if lastNs > 0 && nowNs-lastNs < int64(dnsRedirectStormSummaryInterval) {
		return false, 0
	}
	sup := dpiEvasionStormSuppressed.Load()
	if sup <= 0 {
		return false, 0
	}
	if !dpiEvasionStormLastSummaryNs.CompareAndSwap(lastNs, nowNs) {
		return false, 0
	}
	suppressed = dpiEvasionStormSuppressed.Swap(0)
	if suppressed <= 0 {
		return false, 0
	}
	logDpiEvasionEvent(dpiLogWarn, "dns-redirect-storm-summary", 0, "", "", "", 0, 0,
		"suppressed", fmt.Sprintf("suppressed_10s=%d redirects_10s=%d", suppressed, currentRedirects10s()))
	return true, suppressed
}

func currentRedirects10s() int64 {
	return dpiEvasionRedirects10s.Load()
}

func resetDpiEvasionRedirectStats() {
	dpiEvasionRedirectMu.Lock()
	clear(dpiEvasionRedirectStats)
	dpiEvasionRedirectMu.Unlock()
	dpiEvasionIPCacheMu.Lock()
	clear(dpiEvasionStickyTargets)
	dpiEvasionIPCacheMu.Unlock()
	dpiEvasionRotateMu.Lock()
	clear(dpiEvasionRotateFlights)
	dpiEvasionRotateMu.Unlock()
	dpiEvasionRedirects10s.Store(0)
	dpiEvasionStormSuppressed.Store(0)
	dpiEvasionStormLastSummaryNs.Store(0)
}

func familyKey(key string, ipv6 bool) string {
	if key == "" {
		return ""
	}
	if ipv6 {
		return key + "|v6"
	}
	return key + "|v4"
}

func getStickyTargetIP(origHost string, now time.Time) (ip netip.Addr, locked bool, recentFailed netip.Addr) {
	return getStickyTargetIPForFamily(origHost, false, now)
}

func getStickyTargetIPForFamily(origHost string, preferIPv6 bool, now time.Time) (ip netip.Addr, locked bool, recentFailed netip.Addr) {
	if origHost == "" {
		return netip.Addr{}, false, netip.Addr{}
	}
	key := familyKey(origHost, preferIPv6)
	dpiEvasionIPCacheMu.Lock()
	defer dpiEvasionIPCacheMu.Unlock()
	e, ok := dpiEvasionStickyTargets[key]
	if !ok {
		return netip.Addr{}, false, netip.Addr{}
	}
	if e.failedIP.IsValid() && now.Before(e.failedUntil) {
		recentFailed = e.failedIP
	}
	if e.resolvedIP.IsValid() && now.Before(e.lockedUntil) {
		return e.resolvedIP, true, recentFailed
	}
	return netip.Addr{}, false, recentFailed
}

func setStickyTargetIP(origHost string, resolved, failed netip.Addr, now time.Time) {
	if !resolved.IsValid() {
		return
	}
	setStickyTargetIPForFamily(origHost, resolved.Unmap().Is6(), resolved, failed, now)
}

func setStickyTargetIPForFamily(origHost string, preferIPv6 bool, resolved, failed netip.Addr, now time.Time) {
	if origHost == "" || !resolved.IsValid() {
		return
	}
	key := familyKey(origHost, preferIPv6)
	dpiEvasionIPCacheMu.Lock()
	defer dpiEvasionIPCacheMu.Unlock()
	if len(dpiEvasionStickyTargets) >= dpiEvasionDropCacheMax {
		for k, v := range dpiEvasionStickyTargets {
			if !now.Before(v.lockedUntil) && !now.Before(v.failedUntil) {
				delete(dpiEvasionStickyTargets, k)
			}
		}
		if len(dpiEvasionStickyTargets) >= dpiEvasionDropCacheMax {
			clear(dpiEvasionStickyTargets)
		}
	}
	e, ok := dpiEvasionStickyTargets[key]
	if !ok {
		e = &stickyTargetEntry{}
		dpiEvasionStickyTargets[key] = e
	}
	e.resolvedIP = resolved.Unmap()
	e.lockedUntil = now.Add(dnsRedirectStickyLockTTL)
	if failed.IsValid() {
		e.failedIP = failed.Unmap()
		e.failedUntil = now.Add(dnsRedirectFailedIPCooldown)
	}
}

// rotateDpiEvasionPinnedIP marks the failing pinned IP unhealthy and rotates to another candidate.
func rotateDpiEvasionPinnedIP(domain string, failing netip.Addr, addrs []netip.Addr, preferIPv6 bool) (netip.Addr, bool) {
	return rotateDpiEvasionPinnedIPForTarget("", domain, failing, addrs, preferIPv6, time.Now())
}

// rotateDpiEvasionPinnedIPForTarget atomically updates both the domain pin and target sticky
// cache entry while avoiding immediate ping-pong back to a recently failed IP.
func rotateDpiEvasionPinnedIPForTarget(origHost, domain string, failing netip.Addr, addrs []netip.Addr, preferIPv6 bool, now time.Time) (netip.Addr, bool) {
	if !failing.IsValid() {
		return netip.Addr{}, false
	}
	recordDpiEvasionIPStats(failing.String(), 0, 0, 0, true)
	recordDpiEvasionIPStats(failing.String(), 0, 0, 0, true)

	_, _, recentFailed := getStickyTargetIPForFamily(origHost, preferIPv6, now)
	alt := make([]netip.Addr, 0, len(addrs))
	var fallbackAlt []netip.Addr
	for _, a := range addrs {
		if !a.IsValid() {
			continue
		}
		u := a.Unmap()
		if u == failing.Unmap() {
			continue
		}
		if recentFailed.IsValid() && u == recentFailed.Unmap() {
			fallbackAlt = append(fallbackAlt, u)
			continue
		}
		alt = append(alt, u)
	}
	if len(alt) == 0 {
		alt = fallbackAlt
	}
	if len(alt) == 0 {
		dpiEvasionIPCacheMu.Lock()
		delete(dpiEvasionPinnedIP, familyKey(domain, preferIPv6))
		dpiEvasionIPCacheMu.Unlock()
		return netip.Addr{}, false
	}
	chosen, ok := pickDpiEvasionAddrForDomain(domain, alt, preferIPv6)
	if ok {
		if domain != "" {
			dpiEvasionIPCacheMu.Lock()
			dpiEvasionPinnedIP[familyKey(domain, preferIPv6)] = chosen
			dpiEvasionIPCacheMu.Unlock()
		}
		if origHost != "" {
			setStickyTargetIPForFamily(origHost, preferIPv6, chosen, failing, now)
		}
	}
	return chosen, ok
}

// evictDpiEvasionPinnedIP removes any domain pin or sticky target pointing to ipStr
// so the next dial can rotate to a fresh endpoint IP after churn or repeated failures.
func evictDpiEvasionPinnedIP(ipStr string) (evicted bool) {
	addr, err := netip.ParseAddr(strings.TrimSpace(ipStr))
	if err != nil {
		return false
	}
	target := addr.Unmap()
	dpiEvasionIPCacheMu.Lock()
	for domain, pinned := range dpiEvasionPinnedIP {
		if pinned.IsValid() && pinned.Unmap() == target {
			delete(dpiEvasionPinnedIP, domain)
			evicted = true
		}
	}
	for host, entry := range dpiEvasionStickyTargets {
		if entry != nil && entry.resolvedIP.IsValid() && entry.resolvedIP.Unmap() == target {
			delete(dpiEvasionStickyTargets, host)
			evicted = true
		}
	}
	dpiEvasionIPCacheMu.Unlock()
	return evicted
}

// rotateDpiEvasionCoalesced executes at most one rotation decision concurrently per target host.
func rotateDpiEvasionCoalesced(origHost, domain string, failing netip.Addr, addrs []netip.Addr, preferIPv6 bool, now time.Time) (netip.Addr, bool) {
	dpiEvasionRotateMu.Lock()
	if flight, ok := dpiEvasionRotateFlights[origHost]; ok {
		dpiEvasionRotateMu.Unlock()
		<-flight.done
		return flight.chosen, false
	}
	// Double-check sticky lock under flight coordination before rotating.
	if sticky, locked, _ := getStickyTargetIPForFamily(origHost, preferIPv6, now); locked {
		dpiEvasionRotateMu.Unlock()
		return sticky, false
	}
	flight := &dpiEvasionRotateFlight{done: make(chan struct{})}
	dpiEvasionRotateFlights[origHost] = flight
	dpiEvasionRotateMu.Unlock()

	chosen, rotated := rotateDpiEvasionPinnedIPForTarget(origHost, domain, failing, addrs, preferIPv6, now)
	if rotated {
		flight.chosen = chosen
	} else {
		flight.chosen = failing
	}
	flight.rotated = rotated

	dpiEvasionRotateMu.Lock()
	delete(dpiEvasionRotateFlights, origHost)
	dpiEvasionRotateMu.Unlock()
	close(flight.done)
	return flight.chosen, flight.rotated
}

// resolveDpiEvasionTarget redirects the TCP dial destination IP to the resolved IP of the
// decoy domain ONLY when the configured spec explicitly starts with "dns." (dnsRedirect=true).
// Original port and TLS SNI/WS Host remain untouched. On DNS failure or timeout it falls back
// cleanly to the original destination.
// Private/local/loopback/link-local/multicast IPs and plaintext port 80 are always skipped.
func resolveDpiEvasionTarget(ctx context.Context, origAddr string, preferIPv6 bool, spec string) (netip.Addr, bool) {
	if shouldSkipDpiEvasionAddr(origAddr, true) {
		return netip.Addr{}, false
	}
	cfg := loadDpiEvasionConfig(spec)
	if cfg == nil || cfg.mode != dpiEvasionDecoySni || !cfg.dnsRedirect || cfg.sni == "" || cfg.sni == "hex" {
		return netip.Addr{}, false
	}
	// Reset stale TTL/DNS/pinned-IP caches BEFORE the first dial on a new interface.
	observeDpiEvasionNetHint()
	origHost, port, splitErr := net.SplitHostPort(origAddr)
	if splitErr != nil || port == "" {
		origHost = origAddr
		port = "0"
	}
	now := time.Now()
	if stickyIP, locked, _ := getStickyTargetIPForFamily(origHost, preferIPv6, now); locked {
		if count10s, _ := recordDpiEvasionRedirect(origHost, now); count10s > dnsRedirectStormThreshold {
			maybeLogStormSummary(now)
		}
		return stickyIP, true
	}
	addrs, err := lookupDpiEvasionIPsCached(ctx, cfg.sni)
	if err != nil || len(addrs) == 0 {
		logDpiEvasionThrottled("dns-redirect-fail", "dns-redirect fallback target=%s sni=%s err=%v", origAddr, cfg.sni, err)
		return netip.Addr{}, false
	}
	chosen, ok := pickDpiEvasionAddrForDomain(cfg.sni, addrs, preferIPv6)
	if !ok {
		return netip.Addr{}, false
	}
	if count10s, storm := recordDpiEvasionRedirect(origHost, now); storm {
		_, _, netType := currentNetContext()
		if netType == "" {
			netType = "-"
		}
		// Keep the active pinned IP sticky during volume-only reconnect storms so
		// persistent sessions (e.g. Telegram/streaming) are not needlessly rotated.
		setStickyTargetIPForFamily(origHost, preferIPv6, chosen, netip.Addr{}, now)
		logDpiEvasionThrottled("dns-redirect-storm",
			"net_type=%s host=%s sni=%s resolved=%s redirects_10s=%d rotated=false reason=reconnect_storm",
			netType, origHost, cfg.sni, net.JoinHostPort(chosen.String(), port), count10s)
	} else if count10s > dnsRedirectStormThreshold {
		maybeLogStormSummary(now)
		return chosen, true
	}
	logDpiEvasionThrottled("dns-redirect", "dns-redirect target=%s resolved=%s sni=%s",
		origAddr, net.JoinHostPort(chosen.String(), port), cfg.sni)
	return chosen, true
}

func parseDpiEvasionDNSServers(raw string) []string {
	fields := strings.FieldsFunc(raw, func(r rune) bool {
		return r == ',' || r == ';' || r == ' ' || r == '\t' || r == '\n' || r == '\r'
	})
	seen := make(map[string]struct{}, len(fields))
	servers := make([]string, 0, len(fields))
	for _, f := range fields {
		addr := strings.TrimSpace(f)
		if addr == "" {
			continue
		}
		if _, _, err := net.SplitHostPort(addr); err != nil {
			if ip, parseErr := netip.ParseAddr(strings.Trim(addr, "[]")); parseErr == nil {
				addr = net.JoinHostPort(ip.String(), "53")
			} else {
				addr = net.JoinHostPort(addr, "53")
			}
		}
		if _, dup := seen[addr]; !dup {
			seen[addr] = struct{}{}
			servers = append(servers, addr)
		}
	}
	return servers
}

func dpiEvasionDNSServers(goos, envRaw string) []string {
	servers := parseDpiEvasionDNSServers(envRaw)
	if goos == "android" {
		for _, def := range dpiEvasionDefaultDNSServers {
			exists := false
			for _, s := range servers {
				if s == def {
					exists = true
					break
				}
			}
			if !exists {
				servers = append(servers, def)
			}
		}
	}
	return servers
}

func newDpiEvasionResolver(server string) *net.Resolver {
	dialer := &net.Dialer{Timeout: dpiEvasionDnsTimeout}
	return &net.Resolver{
		PreferGo: true,
		Dial: func(ctx context.Context, network, _ string) (net.Conn, error) {
			return dialer.DialContext(ctx, network, server)
		},
	}
}

func putDpiEvasionDnsCacheLocked(domain string, entry dpiEvasionDnsCacheEntry, now time.Time) {
	if _, exists := dpiEvasionDnsCache[domain]; !exists && len(dpiEvasionDnsCache) >= dpiEvasionDnsCacheMax {
		for k, v := range dpiEvasionDnsCache {
			if !now.Before(v.expiresAt) {
				delete(dpiEvasionDnsCache, k)
			}
		}
		if len(dpiEvasionDnsCache) >= dpiEvasionDnsCacheMax {
			var oldestKey string
			var oldestExp time.Time
			for k, v := range dpiEvasionDnsCache {
				if oldestKey == "" || v.expiresAt.Before(oldestExp) {
					oldestKey = k
					oldestExp = v.expiresAt
				}
			}
			if oldestKey != "" {
				delete(dpiEvasionDnsCache, oldestKey)
			}
		}
	}
	dpiEvasionDnsCache[domain] = entry
}

// lookupDpiEvasionIPs resolves domain using explicit pure-Go DNS servers on Android
// (where CGO_ENABLED=0 has no /etc/resolv.conf and net.DefaultResolver targets [::1]:53)
// or whenever DISCOVERED_DNS_SERVERS is configured. When multiple servers are configured,
// a hedged lookup to the next server is launched after dpiEvasionDnsHedgeDelay (or immediately
// if the primary fails), returning the first valid non-empty result and canceling the rest.
// Falls back to net.DefaultResolver on non-Android hosts.
func lookupDpiEvasionIPs(ctx context.Context, domain string) ([]netip.Addr, error) {
	servers := dpiEvasionDNSServers(runtime.GOOS, os.Getenv(dpiEvasionDnsServersEnvVar))
	if len(servers) == 0 {
		return net.DefaultResolver.LookupNetIP(ctx, "ip", domain)
	}
	if len(servers) == 1 {
		serverCtx, cancel := context.WithTimeout(ctx, dpiEvasionDnsTimeout)
		addrs, err := dpiEvasionResolveWithServer(serverCtx, servers[0], domain)
		cancel()
		if err == nil && len(addrs) > 0 {
			return addrs, nil
		}
		if runtime.GOOS != "android" {
			if defAddrs, defErr := net.DefaultResolver.LookupNetIP(ctx, "ip", domain); defErr == nil && len(defAddrs) > 0 {
				return defAddrs, nil
			} else if defErr != nil {
				err = defErr
			}
		}
		return nil, err
	}

	type hedgeResult struct {
		addrs []netip.Addr
		err   error
	}
	hedgeCtx, cancel := context.WithCancel(ctx)
	defer cancel()
	resCh := make(chan hedgeResult, len(servers))

	nextIdx := 0
	inFlight := 0
	launchNext := func() bool {
		if nextIdx >= len(servers) {
			return false
		}
		srv := servers[nextIdx]
		nextIdx++
		inFlight++
		go func(server string) {
			serverCtx, scancel := context.WithTimeout(hedgeCtx, dpiEvasionDnsTimeout)
			addrs, err := dpiEvasionResolveWithServer(serverCtx, server, domain)
			scancel()
			resCh <- hedgeResult{addrs: addrs, err: err}
		}(srv)
		return true
	}

	launchNext()
	hedgeDelay := dpiEvasionDnsHedgeDelay
	if hedgeDelay <= 0 {
		hedgeDelay = 200 * time.Millisecond
	}
	hedgeTimer := time.NewTimer(hedgeDelay)
	defer hedgeTimer.Stop()

	var lastErr error
	for inFlight > 0 || nextIdx < len(servers) {
		var timerCh <-chan time.Time
		if nextIdx < len(servers) {
			timerCh = hedgeTimer.C
		}
		select {
		case res := <-resCh:
			inFlight--
			if res.err == nil && len(res.addrs) > 0 {
				cancel()
				return res.addrs, nil
			}
			lastErr = res.err
			// Primary failed quickly: launch the next server immediately instead of waiting.
			if nextIdx < len(servers) {
				if !hedgeTimer.Stop() {
					select {
					case <-hedgeTimer.C:
					default:
					}
				}
				launchNext()
				if nextIdx < len(servers) {
					hedgeTimer.Reset(hedgeDelay)
				}
			}
		case <-timerCh:
			if launchNext() && nextIdx < len(servers) {
				hedgeTimer.Reset(hedgeDelay)
			}
		case <-ctx.Done():
			if lastErr != nil {
				return nil, lastErr
			}
			return nil, ctx.Err()
		}
	}

	if runtime.GOOS != "android" {
		if addrs, err := net.DefaultResolver.LookupNetIP(ctx, "ip", domain); err == nil && len(addrs) > 0 {
			return addrs, nil
		} else if err != nil {
			lastErr = err
		}
	}
	return nil, lastErr
}

func lookupDpiEvasionIPsCached(ctx context.Context, domain string) ([]netip.Addr, error) {
	now := time.Now()
	var staleAddrs []netip.Addr
	dpiEvasionDnsCacheMu.RLock()
	if entry, ok := dpiEvasionDnsCache[domain]; ok {
		if now.Before(entry.expiresAt) {
			cached := entry.addrs
			cachedErr := entry.err
			dpiEvasionDnsCacheMu.RUnlock()
			return cached, cachedErr
		}
		if len(entry.addrs) > 0 {
			staleAddrs = entry.addrs
		}
	}
	dpiEvasionDnsCacheMu.RUnlock()

	// Stale-while-revalidate: never block a dial on DNS lookup when a stale valid
	// entry exists. Extend expiry briefly to avoid hot-looping failed refreshes and
	// trigger a bounded, single-flight background refresh per host.
	if len(staleAddrs) > 0 {
		dpiEvasionDnsCacheMu.Lock()
		if entry, ok := dpiEvasionDnsCache[domain]; ok && !now.Before(entry.expiresAt) && len(entry.addrs) > 0 {
			staleAddrs = entry.addrs
			putDpiEvasionDnsCacheLocked(domain, dpiEvasionDnsCacheEntry{
				addrs:     staleAddrs,
				expiresAt: now.Add(dpiEvasionDnsNegCacheTTL),
			}, now)
		}
		dpiEvasionDnsCacheMu.Unlock()
		triggerDpiEvasionDnsRefresh(domain, staleAddrs)
		return staleAddrs, nil
	}

	if ctx == nil {
		ctx = context.Background()
	}

	// Singleflight deduplication: concurrent callers for the same domain share one UDP :53 lookup.
	dpiEvasionDnsFlightMu.Lock()
	if flight, ok := dpiEvasionDnsFlights[domain]; ok {
		dpiEvasionDnsFlightMu.Unlock()
		select {
		case <-flight.done:
			if flight.err != nil || len(flight.addrs) == 0 {
				return nil, flight.err
			}
			return flight.addrs, nil
		case <-ctx.Done():
			return nil, ctx.Err()
		}
	}
	flight := &dpiEvasionDnsFlight{done: make(chan struct{})}
	dpiEvasionDnsFlights[domain] = flight
	dpiEvasionDnsFlightMu.Unlock()

	defer func() {
		dpiEvasionDnsFlightMu.Lock()
		delete(dpiEvasionDnsFlights, domain)
		dpiEvasionDnsFlightMu.Unlock()
		close(flight.done)
	}()

	startEpoch := dpiEvasionNetEpoch.Load()
	addrs, err := executeDpiEvasionDnsLookup(ctx, domain, startEpoch, nil)
	flight.addrs = addrs
	flight.err = err
	return addrs, err
}

func triggerDpiEvasionDnsRefresh(domain string, staleFallback []netip.Addr) {
	// Single-flight per host.
	dpiEvasionDnsFlightMu.Lock()
	if _, ok := dpiEvasionDnsFlights[domain]; ok {
		dpiEvasionDnsFlightMu.Unlock()
		return
	}
	// Bounded background refresh concurrency.
	select {
	case dpiEvasionDnsRefreshSem <- struct{}{}:
	default:
		dpiEvasionDnsFlightMu.Unlock()
		return
	}
	flight := &dpiEvasionDnsFlight{done: make(chan struct{})}
	dpiEvasionDnsFlights[domain] = flight
	dpiEvasionDnsFlightMu.Unlock()

	startEpoch := dpiEvasionNetEpoch.Load()
	staleCopy := append([]netip.Addr(nil), staleFallback...)
	go func() {
		defer func() {
			<-dpiEvasionDnsRefreshSem
			dpiEvasionDnsFlightMu.Lock()
			delete(dpiEvasionDnsFlights, domain)
			dpiEvasionDnsFlightMu.Unlock()
			close(flight.done)
		}()
		addrs, err := executeDpiEvasionDnsLookup(context.Background(), domain, startEpoch, staleCopy)
		flight.addrs = addrs
		flight.err = err
	}()
}

func executeDpiEvasionDnsLookup(ctx context.Context, domain string, startEpoch uint64, staleFallback []netip.Addr) ([]netip.Addr, error) {
	servers := dpiEvasionDNSServers(runtime.GOOS, os.Getenv(dpiEvasionDnsServersEnvVar))
	totalTimeout := dpiEvasionDnsTimeout
	if n := len(servers); n > 1 {
		totalTimeout = dpiEvasionDnsTimeout * time.Duration(n)
		if totalTimeout > dpiEvasionDnsTotalTimeoutMax {
			totalTimeout = dpiEvasionDnsTotalTimeoutMax
		}
	}
	lookupCtx, cancel := context.WithTimeout(ctx, totalTimeout)
	defer cancel()

	addrs, err := dpiEvasionLookupIP(lookupCtx, domain)
	if dpiEvasionNetEpoch.Load() != startEpoch {
		if len(staleFallback) > 0 {
			return staleFallback, nil
		}
		return addrs, err
	}
	if err != nil || len(addrs) == 0 {
		nowErr := time.Now()
		dpiEvasionDnsCacheMu.Lock()
		prev, hasPrev := dpiEvasionDnsCache[domain]
		if hasPrev && len(prev.addrs) > 0 {
			stale := prev.addrs
			putDpiEvasionDnsCacheLocked(domain, dpiEvasionDnsCacheEntry{
				addrs:     stale,
				expiresAt: nowErr.Add(dpiEvasionDnsNegCacheTTL),
			}, nowErr)
			dpiEvasionDnsCacheMu.Unlock()
			return stale, nil
		}
		if len(staleFallback) > 0 {
			putDpiEvasionDnsCacheLocked(domain, dpiEvasionDnsCacheEntry{
				addrs:     staleFallback,
				expiresAt: nowErr.Add(dpiEvasionDnsNegCacheTTL),
			}, nowErr)
			dpiEvasionDnsCacheMu.Unlock()
			return staleFallback, nil
		}
		if ctx.Err() == nil && err != nil {
			putDpiEvasionDnsCacheLocked(domain, dpiEvasionDnsCacheEntry{
				err:       err,
				expiresAt: nowErr.Add(dpiEvasionDnsNegCacheTTL),
			}, nowErr)
		}
		dpiEvasionDnsCacheMu.Unlock()
		return nil, err
	}
	normalized := make([]netip.Addr, 0, len(addrs))
	for _, a := range addrs {
		if a.IsValid() {
			normalized = append(normalized, a.Unmap())
		}
	}
	if len(normalized) == 0 {
		return nil, errors.New("no valid IP addresses returned")
	}

	nowOk := time.Now()
	dpiEvasionDnsCacheMu.Lock()
	putDpiEvasionDnsCacheLocked(domain, dpiEvasionDnsCacheEntry{
		addrs:     normalized,
		expiresAt: nowOk.Add(dpiEvasionDnsCacheTTL),
	}, nowOk)
	dpiEvasionDnsCacheMu.Unlock()
	return normalized, nil
}

func recordDpiEvasionIPStats(ip string, rttMs, swapMs, firstRxMs int64, failed bool) {
	if ip == "" {
		return
	}
	now := time.Now()
	dpiEvasionIPCacheMu.Lock()
	st, ok := dpiEvasionIPStats[ip]
	if !ok {
		if len(dpiEvasionIPStats) >= dpiEvasionDropCacheMax {
			var oldestKey string
			var oldestTime time.Time
			for k, v := range dpiEvasionIPStats {
				if oldestKey == "" || v.lastUsed.Before(oldestTime) {
					oldestKey = k
					oldestTime = v.lastUsed
				}
			}
			if oldestKey != "" {
				delete(dpiEvasionIPStats, oldestKey)
			}
		}
		st = &ipLatencyEntry{}
		dpiEvasionIPStats[ip] = st
	}
	st.lastUsed = now
	if failed {
		st.fails++
		dpiEvasionIPCacheMu.Unlock()
		return
	}
	st.fails = 0
	st.lastOk = now
	// Exponential moving average so a single spike doesn't flip the pinned IP.
	if rttMs > 0 {
		if st.rttMs <= 0 {
			st.rttMs = rttMs
		} else {
			st.rttMs = (st.rttMs*3 + rttMs) / 4
		}
	}
	if swapMs > 0 {
		if st.swapMs <= 0 {
			st.swapMs = swapMs
		} else {
			st.swapMs = (st.swapMs*3 + swapMs) / 4
		}
	}
	if firstRxMs > 0 {
		if st.firstRxMs <= 0 {
			st.firstRxMs = firstRxMs
		} else {
			st.firstRxMs = (st.firstRxMs*3 + firstRxMs) / 4
		}
	}
	dpiEvasionIPCacheMu.Unlock()
}

func ipEffectiveLatencyMs(st *ipLatencyEntry) int64 {
	if st == nil {
		return 0
	}
	if st.rttMs > 0 {
		return st.rttMs
	}
	if st.firstRxMs > 0 {
		return st.firstRxMs
	}
	return st.swapMs
}

func pickDpiEvasionAddr(addrs []netip.Addr, preferIPv6 bool) (netip.Addr, bool) {
	return pickDpiEvasionAddrForDomain("", addrs, preferIPv6)
}

// pickDpiEvasionAddrForDomain prefers the sticky-cached healthy IP with lower RTT/latency.
// It only fails over after consecutive real failures (>= 2) or significant RTT degradation
// (>= 2x and +100ms relative to a healthy alternative) or cache reset on network-change.
func pickDpiEvasionAddrForDomain(domain string, addrs []netip.Addr, preferIPv6 bool) (netip.Addr, bool) {
	candidates := make([]netip.Addr, 0, len(addrs))
	var fallback netip.Addr
	for _, a := range addrs {
		if !a.IsValid() {
			continue
		}
		a = a.Unmap()
		if !fallback.IsValid() {
			fallback = a
		}
		if (preferIPv6 && a.Is6()) || (!preferIPv6 && a.Is4()) {
			candidates = append(candidates, a)
		}
	}
	if len(candidates) == 0 {
		return fallback, fallback.IsValid()
	}
	if len(candidates) == 1 {
		if domain != "" {
			dpiEvasionIPCacheMu.Lock()
			dpiEvasionPinnedIP[familyKey(domain, preferIPv6)] = candidates[0]
			dpiEvasionIPCacheMu.Unlock()
		}
		return candidates[0], true
	}

	const failSwitchThreshold = 2
	dpiEvasionIPCacheMu.Lock()
	defer dpiEvasionIPCacheMu.Unlock()

	var pinned netip.Addr
	var pinnedPresent bool
	pinKey := familyKey(domain, preferIPv6)
	if domain != "" {
		pinned, pinnedPresent = dpiEvasionPinnedIP[pinKey]
		if pinnedPresent {
			found := false
			for _, c := range candidates {
				if c == pinned {
					found = true
					break
				}
			}
			if !found {
				pinnedPresent = false
			}
		}
	}

	// Pick the best healthy candidate by lowest effective latency.
	best := candidates[0]
	bestSt := dpiEvasionIPStats[best.String()]
	bestHealthy := bestSt == nil || bestSt.fails < failSwitchThreshold
	bestLat := ipEffectiveLatencyMs(bestSt)
	for _, c := range candidates[1:] {
		st := dpiEvasionIPStats[c.String()]
		healthy := st == nil || st.fails < failSwitchThreshold
		lat := ipEffectiveLatencyMs(st)
		if healthy && !bestHealthy {
			best, bestHealthy, bestLat = c, healthy, lat
			continue
		}
		if healthy == bestHealthy {
			if lat > 0 && (bestLat <= 0 || lat < bestLat) {
				best, bestLat = c, lat
			}
		}
	}

	chosen := best
	if pinnedPresent {
		pst := dpiEvasionIPStats[pinned.String()]
		pinnedHealthy := pst == nil || pst.fails < failSwitchThreshold
		pinnedLat := ipEffectiveLatencyMs(pst)
		// Stick to pinned IP unless it failed consecutively or degraded sharply (>=2x and +100ms).
		degraded := best != pinned && bestHealthy && bestLat > 0 && pinnedLat > 0 &&
			pinnedLat >= bestLat*2 && pinnedLat-bestLat >= 100
		if pinnedHealthy && !degraded {
			chosen = pinned
		} else if bestHealthy {
			chosen = best
		}
	}
	if domain != "" {
		dpiEvasionPinnedIP[pinKey] = chosen
	}
	return chosen, true
}

func isLikelySameNetwork(target netip.Addr, resolved []netip.Addr) bool {
	if !target.IsValid() {
		return true
	}
	target = target.Unmap()
	for _, a := range resolved {
		if !a.IsValid() {
			continue
		}
		a = a.Unmap()
		if a == target {
			return true
		}
		if a.Is4() && target.Is4() && netip.PrefixFrom(a, 24).Contains(target) {
			return true
		}
		if a.Is6() && target.Is6() && netip.PrefixFrom(a, 48).Contains(target) {
			return true
		}
	}
	return false
}

func remoteHostIP(addr net.Addr) (host string, ip netip.Addr) {
	if addr == nil {
		return "", netip.Addr{}
	}
	switch a := addr.(type) {
	case *net.TCPAddr:
		if a.IP != nil {
			if parsed, ok := netip.AddrFromSlice(a.IP); ok {
				parsed = parsed.Unmap()
				return parsed.String(), parsed
			}
		}
	}
	h, _, err := net.SplitHostPort(addr.String())
	if err != nil {
		h = addr.String()
	}
	if parsed, err := netip.ParseAddr(h); err == nil {
		parsed = parsed.Unmap()
		return parsed.String(), parsed
	}
	return h, netip.Addr{}
}

// foreignAddress checks whether target belongs to a different network than the DNS
// records of sni (IPv4 /24, IPv6 /48) with a 3s lookup timeout and bounded foreignSeen
// cache (cap 1024), matching upstream own.go.
func foreignAddress(ctx context.Context, sni string, target netip.Addr) bool {
	if sni == "" || sni == "hex" || !target.IsValid() {
		return false
	}
	target = target.Unmap()
	key := sni + "|" + target.String()
	now := time.Now()
	foreignSeenMu.RLock()
	if exp, ok := foreignSeen[key]; ok && now.Before(exp) {
		foreignSeenMu.RUnlock()
		return false
	}
	foreignSeenMu.RUnlock()
	foreignSeenMu.Lock()
	if exp, ok := foreignSeen[key]; ok && now.Before(exp) {
		foreignSeenMu.Unlock()
		return false
	}
	if len(foreignSeen) >= foreignSeenMax {
		for k, exp := range foreignSeen {
			if !now.Before(exp) {
				delete(foreignSeen, k)
			}
		}
		for len(foreignSeen) >= foreignSeenMax {
			var oldestKey string
			var oldestExp time.Time
			for k, exp := range foreignSeen {
				if oldestKey == "" || exp.Before(oldestExp) {
					oldestKey = k
					oldestExp = exp
				}
			}
			if oldestKey == "" {
				break
			}
			delete(foreignSeen, oldestKey)
		}
	}
	foreignSeen[key] = now.Add(ttlLifetime)
	foreignSeenMu.Unlock()

	if ctx == nil {
		ctx = context.Background()
	}
	lookupCtx, cancel := context.WithTimeout(ctx, foreignLookupTimeout)
	defer cancel()

	addrs, err := lookupDpiEvasionIPsCached(lookupCtx, sni)
	if err != nil || len(addrs) == 0 {
		return false
	}
	return !isLikelySameNetwork(target, addrs)
}

func warnIfUnrelatedDecoyTarget(sni string, target netip.Addr) {
	if sni == "" || sni == "hex" || !target.IsValid() {
		return
	}
	now := time.Now()
	dpiEvasionDnsCacheMu.RLock()
	entry, ok := dpiEvasionDnsCache[sni]
	dpiEvasionDnsCacheMu.RUnlock()
	if ok && now.Before(entry.expiresAt) {
		if !isLikelySameNetwork(target, entry.addrs) {
			logDpiEvasionThrottled("unrelated-target", "warning target=%s looks unrelated to decoy sni=%s (dns_redirect=off)", target.String(), sni)
		}
		return
	}
	if !dpiEvasionWarnInflight.CompareAndSwap(false, true) {
		return
	}
	go func() {
		defer dpiEvasionWarnInflight.Store(false)
		if foreignAddress(context.Background(), sni, target) {
			logDpiEvasionThrottled("unrelated-target", "warning target=%s looks unrelated to decoy sni=%s (dns_redirect=off)", target.String(), sni)
		}
	}()
}

// subnetPrefix returns the neighbor cache prefix (/24 IPv4, /48 IPv6) for an address.
func subnetPrefix(ip netip.Addr) netip.Prefix {
	if !ip.IsValid() {
		return netip.Prefix{}
	}
	ip = ip.Unmap()
	if ip.Is4() {
		return netip.PrefixFrom(ip, 24).Masked()
	}
	return netip.PrefixFrom(ip, 48).Masked()
}

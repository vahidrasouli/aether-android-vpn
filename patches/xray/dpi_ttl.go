//go:build linux

package internet

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net"
	"net/netip"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"syscall"
	"time"

	"golang.org/x/sys/unix"
)
// hopProbeFunc runs a TTL probe for a single hop count and returns true if the packet
// appears to have reached the destination (or ICMP TTL-exceeded did not arrive).
type hopProbeFunc func(ttl int) (reached bool, ok bool)

// pollHop waits up to hopWait (+ hopGrace), using exponential backoff (5->10->20->40->80ms,
// capped by remaining deadline) and tightening the deadline from TCP_INFO RTT when available.
func pollHop(fd int, wait time.Duration) (reached bool, ok bool) {
	return pollHopCtx(context.Background(), fd, wait)
}

func pollHopCtx(ctx context.Context, fd int, wait time.Duration) (reached bool, ok bool) {
	if wait <= 0 {
		wait = hopWait
	}
	start := time.Now()
	deadline := start.Add(wait + hopGrace)
	deadlineTightened := false
	backoff := dpiEvasionHopBackoffInit
	var info unix.TCPInfo
	for {
		if ctx != nil && ctx.Err() != nil {
			return false, false
		}
		if !readTcpInfoFdInto(fd, &info) {
			return false, false
		}
		if info.State == bpfTcpEstablished {
			return true, true
		}
		if info.State == bpfTcpClose || info.State == bpfTcpCloseWait {
			return false, true
		}
		if rtt, hasRtt := rttFromTCPInfo(&info); hasRtt && !deadlineTightened {
			adjusted := start.Add(rttHopWait(rtt) + hopGrace)
			if adjusted.Before(deadline) {
				deadline = adjusted
			}
			deadlineTightened = true
		}
		remaining := time.Until(deadline)
		if remaining <= 0 {
			return false, true
		}
		sleep := cappedWait(backoff, remaining)
		if ctx != nil && ctx.Done() != nil {
			timer := time.NewTimer(sleep)
			select {
			case <-ctx.Done():
				timer.Stop()
				return false, false
			case <-timer.C:
			}
		} else {
			time.Sleep(sleep)
		}
		backoff = expBackoffStep(backoff, dpiEvasionHopBackoffMax)
	}
}

// measureHop opens a TCP probe socket copying SO_MARK and SO_BINDTODEVICE (with
// optional controller callback), sets SO_LINGER={1,0}, sets IP_TTL/IPV6_UNICAST_HOPS,
// attempts a non-blocking connect, and evaluates reach via pollHop.
func measureHop(addr netip.AddrPort, ttl, mark int, iface string, controller func(fd int)) (reached bool, ok bool) {
	return measureHopCtx(context.Background(), addr, ttl, mark, iface, controller)
}

func measureHopCtx(ctx context.Context, addr netip.AddrPort, ttl, mark int, iface string, controller func(fd int)) (reached bool, ok bool) {
	if ctx != nil && ctx.Err() != nil {
		return false, false
	}
	if !addr.IsValid() || ttl < 1 || ttl > 255 {
		return false, false
	}
	ip := addr.Addr().Unmap()
	domain := unix.AF_INET
	if ip.Is6() {
		domain = unix.AF_INET6
	}
	fd, err := unix.Socket(domain, unix.SOCK_STREAM|unix.SOCK_NONBLOCK|unix.SOCK_CLOEXEC, 0)
	if err != nil {
		return false, false
	}
	defer unix.Close(fd)

	if mark != 0 {
		if err := unix.SetsockoptInt(fd, unix.SOL_SOCKET, unix.SO_MARK, mark); err != nil {
			logDpiEvasionThrottled("hop-mark-err", "measureHop SO_MARK=%d failed on %s: %v", mark, iface, err)
		}
	}
	if iface != "" {
		_ = unix.SetsockoptString(fd, unix.SOL_SOCKET, unix.SO_BINDTODEVICE, iface)
	}
	if controller != nil {
		controller(fd)
	}
	linger := unix.Linger{Onoff: 1, Linger: 0}
	_ = unix.SetsockoptLinger(fd, unix.SOL_SOCKET, unix.SO_LINGER, &linger)

	level, opt := ttlSockOpt(ip.Is6())
	if err := unix.SetsockoptInt(fd, level, opt, ttl); err != nil {
		return false, false
	}

	var sa unix.Sockaddr
	if ip.Is4() {
		sa = &unix.SockaddrInet4{Port: int(addr.Port()), Addr: ip.As4()}
	} else {
		sa = &unix.SockaddrInet6{Port: int(addr.Port()), Addr: ip.As16()}
	}
	err = unix.Connect(fd, sa)
	if err == nil {
		return true, true
	}
	if err != unix.EINPROGRESS && err != unix.EALREADY {
		return false, false
	}
	return pollHopCtx(ctx, fd, hopWait)
}

// searchHop performs upstream coarse-then-binary hop distance discovery:
// coarse steps {4,6,12,20,24} run in parallel with early cancellation once a valid
// bracket is determined, followed by binary search with upper bound hopLast (30) and
// hopFineTries (2) confirmations per candidate hop.
func searchHop(probe hopProbeFunc) (hops int, ok bool) {
	return searchHopCtx(context.Background(), probe)
}

func searchHopCtx(ctx context.Context, probe hopProbeFunc) (hops int, ok bool) {
	if probe == nil {
		return 0, false
	}
	if ctx != nil && ctx.Err() != nil {
		return 0, false
	}
	return searchHopCtxParallel(ctx, func(_ context.Context, ttl int) (bool, bool) {
		return probe(ttl)
	})
}

func searchHopCtxParallel(ctx context.Context, probe func(ctx context.Context, ttl int) (reached bool, ok bool)) (hops int, ok bool) {
	if probe == nil {
		return 0, false
	}
	if ctx == nil {
		ctx = context.Background()
	}
	if ctx.Err() != nil {
		return 0, false
	}
	n := len(hopCoarse)
	pctx, cancel := context.WithCancel(ctx)
	defer cancel()

	type coarseRes struct {
		idx     int
		reached bool
		valid   bool
	}
	ch := make(chan coarseRes, n)
	for i, c := range hopCoarse {
		go func(idx, ttl int) {
			if pctx.Err() != nil {
				ch <- coarseRes{idx: idx, valid: false}
				return
			}
			r, v := probe(pctx, ttl)
			ch <- coarseRes{idx: idx, reached: r, valid: v}
		}(i, c)
	}

	done := make([]bool, n)
	reachedArr := make([]bool, n)
	validArr := make([]bool, n)

	lo, hi := 0, hopLast
	found := false
	for received := 0; received < n; received++ {
		if ctx.Err() != nil {
			cancel()
			return 0, false
		}
		var res coarseRes
		select {
		case <-ctx.Done():
			cancel()
			return 0, false
		case res = <-ch:
		}
		done[res.idx] = true
		reachedArr[res.idx] = res.reached
		validArr[res.idx] = res.valid

		// Check smallest prefix of coarse probes that determines a valid bracket.
		prefixComplete := true
		for i := 0; i < n; i++ {
			if !done[i] {
				prefixComplete = false
				break
			}
			if !validArr[i] {
				cancel()
				return 0, false
			}
			if reachedArr[i] {
				hi = hopCoarse[i]
				if i == 0 {
					lo = 0
				} else {
					lo = hopCoarse[i-1]
				}
				found = true
				cancel()
				break
			}
			lo = hopCoarse[i]
		}
		if found {
			break
		}
		if prefixComplete {
			break
		}
	}

	if !found {
		if ctx.Err() != nil {
			return 0, false
		}
		reached, valid := probe(ctx, hopLast)
		if !valid || !reached {
			return 0, false
		}
		hi = hopLast
	}
	for lo+1 < hi {
		if ctx.Err() != nil {
			return 0, false
		}
		mid := (lo + hi) / 2
		reached := false
		for try := 0; try < hopFineTries; try++ {
			if ctx.Err() != nil {
				return 0, false
			}
			r, valid := probe(ctx, mid)
			if !valid {
				return 0, false
			}
			if r {
				reached = true
				break
			}
		}
		if reached {
			hi = mid
		} else {
			lo = mid
		}
	}
	if hi < 1 || hi > hopLast {
		return 0, false
	}
	return hi, true
}

// sockAddrPort reads the peer netip.AddrPort from an active socket using Getsockname/Getpeername.
func sockPeerAddrPort(raw syscall.RawConn) (netip.AddrPort, bool) {
	if raw == nil {
		return netip.AddrPort{}, false
	}
	var out netip.AddrPort
	var ok bool
	_ = raw.Control(func(fd uintptr) {
		sa, err := unix.Getpeername(int(fd))
		if err != nil {
			return
		}
		switch v := sa.(type) {
		case *unix.SockaddrInet4:
			out = netip.AddrPortFrom(netip.AddrFrom4(v.Addr), uint16(v.Port))
			ok = true
		case *unix.SockaddrInet6:
			out = netip.AddrPortFrom(netip.AddrFrom16(v.Addr).Unmap(), uint16(v.Port))
			ok = true
		}
	})
	return out, ok
}

// sockLocalAddr reads the local IP via Getsockname (matching upstream hops.go).
func sockLocalAddr(raw syscall.RawConn) (netip.AddrPort, bool) {
	if raw == nil {
		return netip.AddrPort{}, false
	}
	var out netip.AddrPort
	var ok bool
	_ = raw.Control(func(fd uintptr) {
		sa, err := unix.Getsockname(int(fd))
		if err != nil {
			return
		}
		switch v := sa.(type) {
		case *unix.SockaddrInet4:
			out = netip.AddrPortFrom(netip.AddrFrom4(v.Addr), uint16(v.Port))
			ok = true
		case *unix.SockaddrInet6:
			out = netip.AddrPortFrom(netip.AddrFrom16(v.Addr).Unmap(), uint16(v.Port))
			ok = true
		}
	})
	return out, ok
}

type dropCacheEntry struct {
	hops         int
	margin       int
	ttl          int
	drop         string
	guessed      bool
	bad          int
	gone         int
	struck       map[string]bool
	expiresAt    time.Time
	retryAt      time.Time
	busy         chan struct{}
	ttlFails           int
	ipoptFails         int
	md5Fails           int
	eofFails           int
	settleCapFails     int
	shortCloseSteps    int
	measuredEpoch      uint64
	ttlVerified        bool
	verifiedTtl        int
	ipoptCooldownUntil time.Time
	ipoptCooldownCount int
	plainUntil         time.Time
	plainEpoch         uint64
	plainReason        string
	reachedCount       int
	failWinStart       time.Time
	failWinCount       int
	lastUsed           time.Time
	srcPrefix          netip.Prefix
}

const (
	ipoptCooldownBase         = 60 * time.Second
	ipoptCooldownMax          = 5 * time.Minute
	plainFallbackTTL          = 10 * time.Minute
	plainFallbackShortTTL     = 90 * time.Second
	plainFallbackReachedFloor = 5
	plainFallbackReachedLimit = 3
	settleCapMaxSuppress      = 2
)

type goodTTLKey struct {
	iface   string
	netType string
	hops    int
}

type goodTTLEntry struct {
	TTL       int       `json:"ttl"`
	Drop      string    `json:"drop,omitempty"`
	Fails     int       `json:"-"`
	UpdatedAt time.Time `json:"updated_at,omitempty"`
}

type persistedTTLProfileEntry struct {
	NetType      string    `json:"net_type"`
	Iface        string    `json:"iface"`
	MeasuredHops int       `json:"measured_hops"`
	GoodTTL      int       `json:"good_ttl"`
	GoodDrop     string    `json:"good_drop,omitempty"`
	UpdatedAt    time.Time `json:"updated_at,omitempty"`
}

// safeAutoEffTTLCeiling returns the maximum safe TTL for auto mode so decoy
// packets never reach the destination server: max(1, measuredHops-2).
func safeAutoEffTTLCeiling(measuredHops int) int {
	if measuredHops <= 0 {
		return 255
	}
	if measuredHops <= 2 {
		return 1
	}
	return measuredHops - 2
}

// computeInitialEffTTL returns a safe initial TTL capped at
// min(cfgTtl, safeAutoEffTTLCeiling(measuredHops)) when cfgTtl > 0 and measuredHops > 0.
func computeInitialEffTTL(cfgTtl, measuredHops int) int {
	if measuredHops <= 0 {
		return cfgTtl
	}
	ceiling := safeAutoEffTTLCeiling(measuredHops)
	if cfgTtl > 0 && cfgTtl < ceiling {
		return cfgTtl
	}
	return ceiling
}

func ttlProfilePath() string {
	if v, ok := dpiEvasionTTLProfilePathOverride.Load().(string); ok && v != "" {
		return v
	}
	return os.Getenv(dpiEvasionTTLProfileEnvVar)
}

type neighborCacheKey struct {
	netKey string
	prefix netip.Prefix
}

func currentCacheNetKey() string {
	_, iface, netType := currentNetContext()
	if iface == "" && netType == "" {
		return ""
	}
	return iface + "|" + netType
}

func hostCacheKey(host string) string {
	if host == "" {
		return ""
	}
	if nk := currentCacheNetKey(); nk != "" {
		return nk + "|" + host
	}
	return host
}

func sniCacheKey(sni string) string {
	if sni == "" {
		return ""
	}
	if nk := currentCacheNetKey(); nk != "" {
		return nk + "|" + sni
	}
	return sni
}

func sniCacheKeyForFamily(sni string, ipv6 bool) string {
	base := sniCacheKey(sni)
	if base == "" {
		return ""
	}
	return familyKey(base, ipv6)
}

func neighborCacheKeyFor(pref netip.Prefix) neighborCacheKey {
	return neighborCacheKey{netKey: currentCacheNetKey(), prefix: pref}
}

type ttlCache struct {
	mu            sync.RWMutex
	max           int
	entries       map[string]*dropCacheEntry
	neighbors     map[neighborCacheKey]*dropCacheEntry
	sniHints      map[string]*dropCacheEntry
	sniFailedTTLs map[string]map[int]bool
	goodTTLs      map[goodTTLKey]*goodTTLEntry
	profileLoaded bool
	profilePath   string

	profileSaveMu      sync.Mutex
	profileSavePending []byte
	profileSavePath    string
	profileSaving      bool
	profileSaveDone    chan struct{}
}

func newTTLCache(maxEntries int) *ttlCache {
	if maxEntries <= 0 {
		maxEntries = dpiEvasionDropCacheMax
	}
	return &ttlCache{
		max:           maxEntries,
		entries:       make(map[string]*dropCacheEntry),
		neighbors:     make(map[neighborCacheKey]*dropCacheEntry),
		sniHints:      make(map[string]*dropCacheEntry),
		sniFailedTTLs: make(map[string]map[int]bool),
		goodTTLs:      make(map[goodTTLKey]*goodTTLEntry),
	}
}

func (dc *ttlCache) loadProfileLocked() {
	path := dc.profilePath
	if path == "" {
		path = ttlProfilePath()
	}
	if path == "" {
		dc.profileLoaded = true
		return
	}
	dc.profileLoaded = true
	data, err := os.ReadFile(path)
	if err != nil || len(data) == 0 {
		return
	}
	var items []persistedTTLProfileEntry
	if err := json.Unmarshal(data, &items); err != nil {
		return
	}
	if dc.goodTTLs == nil {
		dc.goodTTLs = make(map[goodTTLKey]*goodTTLEntry)
	}
	for _, it := range items {
		if it.MeasuredHops < 1 || it.MeasuredHops >= hopLast || it.GoodTTL < 1 || it.GoodTTL > 255 {
			continue
		}
		k := goodTTLKey{iface: it.Iface, netType: it.NetType, hops: it.MeasuredHops}
		dc.goodTTLs[k] = &goodTTLEntry{
			TTL:       it.GoodTTL,
			Drop:      it.GoodDrop,
			UpdatedAt: it.UpdatedAt,
		}
	}
}

func (dc *ttlCache) ensureProfileLoadedLocked() {
	if !dc.profileLoaded {
		dc.loadProfileLocked()
	}
}

func (dc *ttlCache) snapshotProfileLocked() ([]byte, string) {
	path := dc.profilePath
	if path == "" {
		path = ttlProfilePath()
	}
	if path == "" {
		return nil, ""
	}
	items := make([]persistedTTLProfileEntry, 0, len(dc.goodTTLs))
	for k, v := range dc.goodTTLs {
		if v == nil || v.TTL < 1 || v.TTL > 255 || k.hops < 1 || k.hops >= hopLast {
			continue
		}
		items = append(items, persistedTTLProfileEntry{
			NetType:      k.netType,
			Iface:        k.iface,
			MeasuredHops: k.hops,
			GoodTTL:      v.TTL,
			GoodDrop:     v.Drop,
			UpdatedAt:    v.UpdatedAt,
		})
	}
	data, err := json.Marshal(items)
	if err != nil {
		return nil, ""
	}
	return data, path
}

func writeTTLProfileFileAtomic(path string, data []byte) {
	if path == "" || len(data) == 0 {
		return
	}
	dir := filepath.Dir(path)
	if err := os.MkdirAll(dir, 0o700); err != nil {
		return
	}
	tmp, err := os.CreateTemp(dir, ".ttl_profile_*.tmp")
	if err != nil {
		return
	}
	tmpName := tmp.Name()
	if _, err := tmp.Write(data); err != nil {
		_ = tmp.Close()
		_ = os.Remove(tmpName)
		return
	}
	if err := tmp.Sync(); err != nil {
		_ = tmp.Close()
		_ = os.Remove(tmpName)
		return
	}
	if err := tmp.Close(); err != nil {
		_ = os.Remove(tmpName)
		return
	}
	if err := os.Rename(tmpName, path); err != nil {
		_ = os.Remove(tmpName)
	}
}

// enqueueProfileSave schedules an atomic profile file write on a single bounded
// background goroutine without holding dc.mu during disk IO. Rapid updates
// coalesce to the latest snapshot, and the worker exits immediately once drained.
func (dc *ttlCache) enqueueProfileSave(data []byte, path string) {
	if path == "" || len(data) == 0 {
		return
	}
	dc.profileSaveMu.Lock()
	dc.profileSavePending = data
	dc.profileSavePath = path
	if dc.profileSaving {
		dc.profileSaveMu.Unlock()
		return
	}
	dc.profileSaving = true
	done := make(chan struct{})
	dc.profileSaveDone = done
	dc.profileSaveMu.Unlock()

	go func() {
		for {
			dc.profileSaveMu.Lock()
			d := dc.profileSavePending
			p := dc.profileSavePath
			dc.profileSavePending = nil
			dc.profileSavePath = ""
			if len(d) == 0 || p == "" {
				dc.profileSaving = false
				close(done)
				dc.profileSaveMu.Unlock()
				return
			}
			dc.profileSaveMu.Unlock()
			writeTTLProfileFileAtomic(p, d)
		}
	}()
}

// flushProfileSave blocks until any in-flight async profile save finishes.
func (dc *ttlCache) flushProfileSave() {
	for {
		dc.profileSaveMu.Lock()
		saving := dc.profileSaving
		done := dc.profileSaveDone
		dc.profileSaveMu.Unlock()
		if !saving || done == nil {
			return
		}
		<-done
	}
}

func (dc *ttlCache) saveProfileLocked() {
	data, path := dc.snapshotProfileLocked()
	if len(data) > 0 && path != "" {
		writeTTLProfileFileAtomic(path, data)
	}
}

func (dc *ttlCache) lookupGoodTTLLocked(iface, netType string, hops int) (int, bool) {
	if hops <= 0 {
		return 0, false
	}
	dc.ensureProfileLoadedLocked()
	if len(dc.goodTTLs) == 0 {
		return 0, false
	}
	k := goodTTLKey{iface: iface, netType: netType, hops: hops}
	if g, ok := dc.goodTTLs[k]; ok && g != nil && g.TTL >= 1 && g.TTL <= 255 {
		return g.TTL, true
	}
	return 0, false
}

func (dc *ttlCache) lookupLastGoodProfileLocked(iface, netType string) (hops int, ttl int, drop string, ok bool) {
	dc.ensureProfileLoadedLocked()
	if len(dc.goodTTLs) == 0 {
		return 0, 0, "", false
	}
	var bestTime time.Time
	for k, g := range dc.goodTTLs {
		if g == nil || g.TTL < 1 || g.TTL > 255 || k.hops < 1 || k.hops >= hopLast {
			continue
		}
		if iface != "" && k.iface != iface {
			continue
		}
		if netType != "" && k.netType != netType {
			continue
		}
		if !ok || g.UpdatedAt.After(bestTime) {
			hops = k.hops
			ttl = g.TTL
			drop = g.Drop
			bestTime = g.UpdatedAt
			ok = true
		}
	}
	return hops, ttl, drop, ok
}

func (dc *ttlCache) recordGoodTTLLocked(iface, netType string, hops, ttl int) ([]byte, string) {
	return dc.recordGoodProfileLocked(iface, netType, hops, ttl, "ttl")
}

func (dc *ttlCache) recordGoodProfileLocked(iface, netType string, hops, ttl int, drop string) ([]byte, string) {
	if hops <= 0 || hops >= hopLast || ttl < 1 || ttl > 255 {
		return nil, ""
	}
	dc.ensureProfileLoadedLocked()
	if dc.goodTTLs == nil {
		dc.goodTTLs = make(map[goodTTLKey]*goodTTLEntry)
	}
	k := goodTTLKey{iface: iface, netType: netType, hops: hops}
	cur, ok := dc.goodTTLs[k]
	if ok && cur != nil {
		cur.Fails = 0
		if cur.TTL == ttl && (drop == "" || cur.Drop == drop) {
			return nil, ""
		}
		cur.TTL = ttl
		if drop != "" {
			cur.Drop = drop
		}
		cur.UpdatedAt = time.Now()
		return dc.snapshotProfileLocked()
	}
	dc.goodTTLs[k] = &goodTTLEntry{
		TTL:       ttl,
		Drop:      drop,
		UpdatedAt: time.Now(),
	}
	return dc.snapshotProfileLocked()
}

func (dc *ttlCache) recordGoodTTLFailureLocked(iface, netType string, hops int) (evicted bool, pendingData []byte, pendingPath string) {
	if hops <= 0 {
		return false, nil, ""
	}
	dc.ensureProfileLoadedLocked()
	k := goodTTLKey{iface: iface, netType: netType, hops: hops}
	g, ok := dc.goodTTLs[k]
	if !ok || g == nil {
		return false, nil, ""
	}
	g.Fails++
	if g.Fails >= goodTTLEvictFails {
		delete(dc.goodTTLs, k)
		d, p := dc.snapshotProfileLocked()
		return true, d, p
	}
	return false, nil, ""
}

func (dc *ttlCache) entryLocked(host string) (*dropCacheEntry, bool) {
	e, ok := dc.entries[hostCacheKey(host)]
	return e, ok
}

func (dc *ttlCache) getOrCreateLocked(host string) *dropCacheEntry {
	now := time.Now()
	key := hostCacheKey(host)
	e, ok := dc.entries[key]
	if ok {
		e.lastUsed = now
		return e
	}
	if len(dc.entries) >= dc.max {
		var oldestKey string
		var oldestTime time.Time
		for k, v := range dc.entries {
			if oldestKey == "" || v.lastUsed.Before(oldestTime) {
				oldestKey = k
				oldestTime = v.lastUsed
			}
		}
		if oldestKey != "" {
			delete(dc.entries, oldestKey)
		}
	}
	e = &dropCacheEntry{
		margin:    ttlMargin,
		struck:    make(map[string]bool),
		lastUsed:  now,
		expiresAt: now.Add(ttlLifetime),
	}
	// Seed from /24 or /48 neighbor cache scoped to the current (iface, netType) when available.
	if ip, err := netip.ParseAddr(host); err == nil {
		if n, nok := dc.neighbors[neighborCacheKeyFor(subnetPrefix(ip))]; nok && now.Before(n.expiresAt) {
			e.hops = n.hops
			e.margin = n.margin
			e.ttl = n.ttl
			e.guessed = true
		}
	}
	dc.entries[key] = e
	return e
}

func (dc *ttlCache) isStruckLocked(e *dropCacheEntry, drop string) bool {
	if e.struck == nil {
		return false
	}
	return e.struck[drop]
}

func (dc *ttlCache) isIPOptInCooldownLocked(e *dropCacheEntry, now time.Time) bool {
	return !e.ipoptCooldownUntil.IsZero() && now.Before(e.ipoptCooldownUntil)
}

func (dc *ttlCache) isPlainFallbackLocked(e *dropCacheEntry, now time.Time, epoch uint64) bool {
	if e.plainUntil.IsZero() || !now.Before(e.plainUntil) {
		return false
	}
	return e.plainEpoch == 0 || epoch == 0 || e.plainEpoch == epoch
}

func (dc *ttlCache) setPlainFallbackLocked(e *dropCacheEntry, now time.Time, epoch uint64, reason string) {
	dc.setPlainFallbackWithTTLLocked(e, now, epoch, reason, plainFallbackTTL)
}

func (dc *ttlCache) setPlainFallbackWithTTLLocked(e *dropCacheEntry, now time.Time, epoch uint64, reason string, ttl time.Duration) {
	if ttl <= 0 {
		ttl = plainFallbackTTL
	}
	e.plainUntil = now.Add(ttl)
	e.plainEpoch = epoch
	e.plainReason = reason
	e.drop = "plain"
}

func (dc *ttlCache) shouldBypassPlain(host, cfgDrop string) (bool, string) {
	if host == "" || cfgDrop != "auto" {
		return false, ""
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.RLock()
	defer dc.mu.RUnlock()
	e, ok := dc.entryLocked(host)
	if !ok || !dc.isPlainFallbackLocked(e, now, epoch) {
		return false, ""
	}
	return true, e.plainReason
}

func (dc *ttlCache) activatePlainFallbackIfUnverified(host, reason string) bool {
	if host == "" {
		return false
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	if e.ttlVerified {
		return false
	}
	dc.setPlainFallbackLocked(e, now, epoch, reason)
	return true
}

func (dc *ttlCache) maybeFallbackPlainOnReached(host, drop string, newTtl int) (bool, string) {
	if host == "" || drop != "ttl" {
		return false, ""
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e, ok := dc.entryLocked(host)
	if !ok || e.ttlVerified {
		return false, ""
	}
	if e.reachedCount >= plainFallbackReachedLimit && newTtl <= plainFallbackReachedFloor {
		reason := "reached_floor"
		dc.setPlainFallbackLocked(e, now, epoch, reason)
		return true, reason
	}
	if e.reachedCount >= plainFallbackReachedLimit && dc.isIPOptInCooldownLocked(e, now) {
		reason := "reached_ipopt_cooldown"
		dc.setPlainFallbackLocked(e, now, epoch, reason)
		return true, reason
	}
	return false, ""
}

// maybeFallbackPlainOnReachedAfterCooldown handles the b191 ping-pong where a previously
// verified ttl host bounces ipopt (eof_cooldown) -> ttl and immediately hits reached again.
func (dc *ttlCache) maybeFallbackPlainOnReachedAfterCooldown(host, drop string) (bool, string) {
	if host == "" || drop != "ttl" {
		return false, ""
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e, ok := dc.entryLocked(host)
	if !ok {
		return false, ""
	}
	if (dc.isIPOptInCooldownLocked(e, now) || dc.isStruckLocked(e, "ipopt")) && e.reachedCount >= plainFallbackReachedLimit {
		e.ttlVerified = false
		e.struck["ttl"] = true
		reason := "eof_ipopt_cooldown_exhausted"
		dc.setPlainFallbackLocked(e, now, epoch, reason)
		return true, reason
	}
	return false, ""
}

func (dc *ttlCache) setIPOptCooldownLocked(e *dropCacheEntry, now time.Time) {
	shift := e.ipoptCooldownCount
	if shift > 3 {
		shift = 3
	}
	d := ipoptCooldownBase << shift
	if d > ipoptCooldownMax {
		d = ipoptCooldownMax
	}
	e.ipoptCooldownCount++
	e.ipoptCooldownUntil = now.Add(d)
}

func (dc *ttlCache) recordNeighborLocked(host string, e *dropCacheEntry) {
	if e.hops <= 0 && e.ttl <= 0 {
		return
	}
	ip, err := netip.ParseAddr(host)
	if err != nil {
		return
	}
	pref := subnetPrefix(ip)
	if !pref.IsValid() {
		return
	}
	if len(dc.neighbors) >= dc.max*2 {
		clear(dc.neighbors)
	}
	dc.neighbors[neighborCacheKeyFor(pref)] = &dropCacheEntry{
		hops:      e.hops,
		margin:    e.margin,
		ttl:       e.ttl,
		expiresAt: time.Now().Add(ttlLifetime),
		lastUsed:  time.Now(),
	}
}

// tryAcquireBusy non-blockingly claims hop measurement leadership for host.
// Returns (done, true) if the caller is the single leader, or (nil, false) if
// another goroutine is already measuring this host.
func (dc *ttlCache) tryAcquireBusy(host string) (done func(), ok bool) {
	dc.mu.Lock()
	e := dc.getOrCreateLocked(host)
	if e.busy != nil {
		dc.mu.Unlock()
		return nil, false
	}
	ch := make(chan struct{})
	e.busy = ch
	dc.mu.Unlock()
	return func() {
		dc.mu.Lock()
		if e.busy == ch {
			e.busy = nil
		}
		dc.mu.Unlock()
		close(ch)
	}, true
}

// acquireBusy implements singleflight hop measurement per destination with ttlWait timeout.
func (dc *ttlCache) acquireBusy(host string) (leader bool, done func()) {
	dc.mu.Lock()
	e := dc.getOrCreateLocked(host)
	if e.busy == nil {
		ch := make(chan struct{})
		e.busy = ch
		dc.mu.Unlock()
		return true, func() {
			dc.mu.Lock()
			if e.busy == ch {
				e.busy = nil
			}
			dc.mu.Unlock()
			close(ch)
		}
	}
	ch := e.busy
	dc.mu.Unlock()
	select {
	case <-ch:
	case <-time.After(ttlWait):
	}
	return false, func() {}
}

// recordMeasured stores measured hop distance and computes TTL with ttlMargin.
func (dc *ttlCache) recordMeasured(host string, hops int) int {
	return dc.recordMeasuredForSNI(host, "", hops)
}

// recordMeasuredForSNI stores measured hop distance, updates the /24|/48 neighbor cache,
// and optionally records a session-scoped SNI TTL hint so rotated IPs across different /24s
// inherit the measured eff_ttl.
// When initial hops arrive or eff_ttl changes from the previous value, any active
// fallback strike on "ttl" is cleared so drop=ttl is re-tested once with the new TTL.
func (dc *ttlCache) recordMeasuredForSNI(host, sni string, hops int) int {
	return dc.recordMeasuredForSNICapped(host, sni, hops, dpiEvasionDefaultTtl)
}

func (dc *ttlCache) recordMeasuredForSNICapped(host, sni string, hops, cfgTtl int) int {
	if host == "" || hops < 1 || hops >= hopLast {
		if host != "" && hops >= hopLast {
			logDpiEvasionThrottled("hops-outlier", "hops-outlier host=%s measured=%d reason=hit_probe_ceiling", host, hops)
		}
		return 0
	}
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	curEpoch := dpiEvasionNetEpoch.Load()
	if !e.guessed && e.hops > 0 && e.hops < hopLast && e.measuredEpoch == curEpoch && hops-e.hops > hopOutlierMaxDelta {
		logDpiEvasionThrottled("hops-outlier", "hops-outlier host=%s measured=%d baseline=%d eff_ttl=%d reason=sharp_spike",
			host, hops, e.hops, e.ttl)
		return 0
	}
	prevTtl := e.ttl
	prevHops := e.hops
	hadMeasured := !e.guessed && e.hops > 0
	e.hops = hops
	e.guessed = false
	e.gone = 0
	e.measuredEpoch = curEpoch
	_, iface, netType := currentNetContext()
	if e.margin < 1 {
		e.margin = 1
	}
	ceiling := computeInitialEffTTL(cfgTtl, hops)
	eff := ceiling
	cachedTTL := 0
	src := "measured"
	if goodTTL, ok := dc.lookupGoodTTLLocked(iface, netType, hops); ok {
		cachedTTL = goodTTL
		eff = goodTTL
		src = "cached"
	} else if e.eofFails > 0 {
		src = "eof"
	} else if !hadMeasured {
		src = "init"
	}
	if eff > ceiling {
		eff = ceiling
	}
	now := time.Now()
	if eff < 1 {
		eff = 1
	}
	// Preserve an eof-stepped TTL up to safeAutoEffTTLCeiling(hops) when hops were already
	// known so repeated EOFs do not loop on the same cfgTtl-capped value.
	if prevHops > 0 && e.eofFails > 0 && e.ttl > eff && e.ttl <= safeAutoEffTTLCeiling(hops) {
		eff = e.ttl
		src = "eof"
	}
	e.margin = max(2, hops-eff)
	e.ttl = eff
	logDpiEvasionDiag("hops-measured",
		"host=%s sni=%s cfg_ttl=%d measured=%d ceiling=%d cached_ttl=%d eof_fails=%d final_eff_ttl=%d src=%s prev_ttl=%d",
		host, sni, cfgTtl, hops, ceiling, cachedTTL, e.eofFails, eff, src, prevTtl)
	if e.eofFails == 0 && e.drop != "plain" && !dc.isPlainFallbackLocked(e, now, curEpoch) && (!hadMeasured || eff != prevTtl) {
		rearmTTL := e.drop == "" || ((e.drop == "ipopt" || e.drop == "md5") && eff != prevTtl)
		if e.drop == "ttl" || rearmTTL {
			delete(e.struck, "ttl")
			e.ttlFails = 0
			e.bad = 0
			e.drop = "ttl"
		}
	}
	if !hadMeasured && e.eofFails == 0 {
		e.eofFails = 0
	}
	e.expiresAt = now.Add(ttlLifetime)
	dc.recordNeighborLocked(host, e)
	if sni != "" {
		isV6 := false
		if ip, err := netip.ParseAddr(host); err == nil {
			isV6 = ip.Unmap().Is6()
		}
		sk := sniCacheKeyForFamily(sni, isV6)
		if dc.sniHints == nil {
			dc.sniHints = make(map[string]*dropCacheEntry)
		}
		if _, exists := dc.sniHints[sk]; !exists && len(dc.sniHints) >= dpiEvasionSNIHintsMax {
			for k, v := range dc.sniHints {
				if !now.Before(v.expiresAt) {
					delete(dc.sniHints, k)
					delete(dc.sniFailedTTLs, k)
				}
			}
			if len(dc.sniHints) >= dpiEvasionSNIHintsMax {
				var oldestKey string
				var oldestTime time.Time
				for k, v := range dc.sniHints {
					if oldestKey == "" || v.lastUsed.Before(oldestTime) {
						oldestKey = k
						oldestTime = v.lastUsed
					}
				}
				if oldestKey != "" {
					delete(dc.sniHints, oldestKey)
					delete(dc.sniFailedTTLs, oldestKey)
				}
			}
		}
		var srcPrefix netip.Prefix
		if ip, err := netip.ParseAddr(host); err == nil {
			srcPrefix = subnetPrefix(ip)
		}
		dc.sniHints[sk] = &dropCacheEntry{
			hops:      e.hops,
			margin:    e.margin,
			ttl:       e.ttl,
			expiresAt: now.Add(ttlLifetime),
			lastUsed:  now,
			srcPrefix: srcPrefix,
		}
	}
	return eff
}

// recordMeasureFailed defers retrying hop discovery for ttlRetry.
func (dc *ttlCache) recordMeasureFailed(host string) {
	if host == "" {
		return
	}
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	e.retryAt = time.Now().Add(ttlRetry)
}

func (dc *ttlCache) shouldMeasure(host string) bool {
	if host == "" {
		return false
	}
	now := time.Now()
	curEpoch := dpiEvasionNetEpoch.Load()
	dc.mu.RLock()
	defer dc.mu.RUnlock()
	e, ok := dc.entryLocked(host)
	if !ok {
		return true
	}
	// Do not redundantly re-probe a host that already has a fresh measurement in the same netEpoch.
	if !e.guessed && e.hops > 0 && now.Before(e.expiresAt) && e.measuredEpoch == curEpoch {
		return false
	}
	if e.eofFails >= 2 {
		if !e.retryAt.IsZero() && now.Before(e.retryAt) {
			return false
		}
		return true
	}
	if !e.guessed && e.hops > 0 && now.Before(e.expiresAt) {
		return false
	}
	if !e.retryAt.IsZero() && now.Before(e.retryAt) {
		return false
	}
	return true
}

// pickDrop resolves the effective drop mode and TTL following upstream order:
// ttl -> ipopt (IPv4) -> md5 (when supported) -> forgive() -> ttl.
func (dc *ttlCache) pickDrop(host, cfgDrop string, cfgTtl int, ipv6, md5OK bool) (drop string, ttl int) {
	return dc.pickDropForSNI(host, "", cfgDrop, cfgTtl, ipv6, md5OK)
}

// pickDropForSNI behaves like pickDrop and additionally seeds unmeasured hosts from
// the session/network-scoped sniHints map (cleared on network switch).
func (dc *ttlCache) pickDropForSNI(host, sni, cfgDrop string, cfgTtl int, ipv6, md5OK bool) (drop string, ttl int) {
	drop, ttl, _ = dc.pickDropWithHopsForSNI(host, sni, cfgDrop, cfgTtl, ipv6, md5OK)
	return drop, ttl
}

// pickDropWithHopsForSNI atomically resolves (drop, ttl, hops) under one lock so callers
// never pair a stale eff_ttl with a newer hops count from a separate cache lookup.
func (dc *ttlCache) pickDropWithHopsForSNI(host, sni, cfgDrop string, cfgTtl int, ipv6, md5OK bool) (drop string, ttl int, hops int) {
	return dc.pickDropWithHopsForSNIMode(host, sni, cfgDrop, cfgTtl, ipv6, md5OK, cfgDrop == "auto" && !ipv6)
}

func (dc *ttlCache) pickDropWithHopsForSNIMode(host, sni, cfgDrop string, cfgTtl int, ipv6, md5OK, usePlanner bool) (drop string, ttl int, hops int) {
	if cfgDrop != "auto" {
		dc.mu.RLock()
		eofFails := 0
		if e, ok := dc.entryLocked(host); ok {
			hops = e.hops
			eofFails = e.eofFails
		}
		dc.mu.RUnlock()
		logDpiEvasionDiag("ttl-pick",
			"host=%s sni=%s drop=%s cfg_ttl=%d measured=%d ceiling=%d cached_ttl=%d eof_fails=%d final_eff_ttl=%d src=init",
			host, sni, cfgDrop, cfgTtl, hops, cfgTtl, 0, eofFails, cfgTtl)
		return cfgDrop, cfgTtl, hops
	}
	now := time.Now()
	epoch, iface, netType := currentNetContext()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	if dc.isPlainFallbackLocked(e, now, epoch) {
		logDpiEvasionDiag("ttl-pick",
			"host=%s sni=%s drop=plain cfg_ttl=%d measured=%d ceiling=%d cached_ttl=%d eof_fails=%d final_eff_ttl=%d src=cached",
			host, sni, cfgTtl, e.hops, 0, e.ttl, e.eofFails, e.ttl)
		return "plain", e.ttl, e.hops
	}
	if sni != "" && e.ttl == 0 && e.hops == 0 {
		if h, ok := dc.sniHints[sniCacheKeyForFamily(sni, ipv6)]; ok && now.Before(h.expiresAt) {
			seedTTL := h.ttl
			differentSubnet := true
			if ip, err := netip.ParseAddr(host); err == nil && h.srcPrefix.IsValid() {
				differentSubnet = subnetPrefix(ip) != h.srcPrefix
			}
			// Apply -1 safety margin for cross-/24 rotation only if the lower TTL has not
			// already failed with EOF on the same SNI/epoch.
			if differentSubnet && seedTTL > 1 {
				lower := seedTTL - 1
				if !dc.isSNITTLEOFLocked(sni, lower) {
					seedTTL = lower
				}
			}
			e.hops = h.hops
			e.margin = h.margin
			e.ttl = seedTTL
			e.guessed = true
		}
	}
	// Fast startup: seed (eff_ttl, drop) from the last known working persisted profile
	// for this (iface, netType) before initial hop measurement completes.
	if e.hops == 0 && e.ttl == 0 && e.drop == "" {
		if pHops, pTTL, pDrop, ok := dc.lookupLastGoodProfileLocked(iface, netType); ok {
			e.hops = pHops
			e.ttl = pTTL
			e.guessed = true
			// Decoy is the opener: never seed escalation-only frag/frag_tcp/shard/combo as the first strategy on startup.
			if pDrop == "ttl" || (pDrop == "ipopt" && !ipv6) || (pDrop == "md5" && md5OK) {
				e.drop = pDrop
			}
		}
	}
	plannerKey := ""
	plannerSeeded := false
	plannerReason := ""
	plannerActiveCD := 0
	if usePlanner {
		plannerKey = makePlannerKey(iface, netType, host, ipv6)
		if e.drop == "" && !dc.isStruckLocked(e, "ttl") {
			// Cold-start opener is decoy only; frag/shard/combo never cold-start.
			if seeded, reason, activeCD, ok := dpiEvasionPlanner.seedWinner(plannerKey, []string{plannerStrategyDecoy}); ok {
				plannerSeeded = true
				plannerReason = reason
				plannerActiveCD = activeCD
				if seeded == plannerStrategyDecoy {
					e.drop = "ttl"
				}
			} else {
				plannerReason = reason
				plannerActiveCD = activeCD
			}
		} else if e.drop == "frag" || e.drop == "frag_tcp" || e.drop == "shard" || e.drop == "combo" || e.drop == "md5" {
			plannerReason = "escalated"
		}
	}
	hops = e.hops
	effTtl := cfgTtl
	ceiling := 0
	cachedTTL := 0
	ttlSrc := "init"
	if e.hops > 0 {
		ceiling = safeAutoEffTTLCeiling(e.hops)
		initTTL := computeInitialEffTTL(cfgTtl, e.hops)
		if !e.ttlVerified {
			if goodTTL, ok := dc.lookupGoodTTLLocked(iface, netType, e.hops); ok && e.eofFails == 0 {
				cachedTTL = goodTTL
				ttlSrc = "cached"
				effTtl = goodTTL
				if effTtl > initTTL {
					effTtl = initTTL
				}
				e.ttl = effTtl
			} else if e.guessed && e.ttl >= 1 && e.ttl <= 255 {
				cachedTTL = e.ttl
				ttlSrc = "cached"
				effTtl = e.ttl
				if effTtl > initTTL {
					effTtl = initTTL
					e.ttl = effTtl
				}
			} else {
				if e.eofFails > 0 {
					ttlSrc = "eof"
				} else {
					ttlSrc = "measured"
				}
				if e.ttl < 1 || (e.eofFails == 0 && e.ttl > initTTL) || e.ttl > ceiling {
					e.ttl = initTTL
					if e.eofFails == 0 {
						ttlSrc = "init"
					}
				}
				effTtl = e.ttl
			}
		} else if e.ttl >= 1 && e.ttl <= 255 {
			cachedTTL = e.ttl
			if e.eofFails > 0 {
				ttlSrc = "eof"
			} else {
				ttlSrc = "measured"
			}
			effTtl = e.ttl
			if effTtl > ceiling {
				effTtl = ceiling
				e.ttl = effTtl
			}
		} else {
			effTtl = initTTL
			ttlSrc = "init"
		}
	} else if e.ttl >= 1 && e.ttl <= 255 {
		cachedTTL = e.ttl
		effTtl = e.ttl
		ttlSrc = "cached"
	}
	chosenDrop := "ttl"
	if e.drop == "frag" && !dc.isStruckLocked(e, "frag") && (!usePlanner || !dpiEvasionPlanner.isCoolingDown(plannerKey, "frag")) {
		chosenDrop = "frag"
	} else if e.drop == "frag_tcp" && !dc.isStruckLocked(e, "frag_tcp") && (!usePlanner || !dpiEvasionPlanner.isCoolingDown(plannerKey, "frag_tcp")) {
		chosenDrop = "frag_tcp"
	} else if e.drop == "shard" && !dc.isStruckLocked(e, "shard") && (!usePlanner || !dpiEvasionPlanner.isCoolingDown(plannerKey, "shard")) {
		chosenDrop = "shard"
	} else if e.drop == "combo" && !dc.isStruckLocked(e, "combo") && (!usePlanner || !dpiEvasionPlanner.isCoolingDown(plannerKey, "combo")) {
		chosenDrop = "combo"
	} else if !dc.isStruckLocked(e, "ttl") && (e.drop == "" || e.drop == "ttl") {
		chosenDrop = "ttl"
	} else if !ipv6 && !dc.isStruckLocked(e, "ipopt") && !dc.isIPOptInCooldownLocked(e, now) {
		chosenDrop = "ipopt"
	} else if md5OK && !dc.isStruckLocked(e, "md5") && (!usePlanner || !dpiEvasionPlanner.isCoolingDown(plannerKey, "md5")) {
		chosenDrop = "md5"
	} else if usePlanner {
		escCands := make([]string, 0, 6)
		for _, cand := range []string{"frag", "frag_tcp", "shard", "combo"} {
			if !dc.isStruckLocked(e, cand) {
				escCands = append(escCands, cand)
			}
		}
		if md5OK && !dc.isStruckLocked(e, "md5") {
			escCands = append(escCands, "md5")
		}
		if picked, pReason, activeCD := dpiEvasionPlanner.pickEscalation(plannerKey, escCands, escCands); picked != "" {
			chosenDrop = picked
			plannerReason = pReason
			plannerActiveCD = activeCD
		} else {
			dc.forgiveLocked(host)
			chosenDrop = "ttl"
			hops = e.hops
			plannerReason = pReason
			plannerActiveCD = activeCD
		}
	} else {
		// All eligible methods struck: forgive() and restart at ttl.
		dc.forgiveLocked(host)
		chosenDrop = "ttl"
		hops = e.hops
	}
	if usePlanner {
		if plannerReason == "" {
			if plannerSeeded {
				plannerReason = "seeded_winner"
			} else if chosenDrop == "ttl" || chosenDrop == "ipopt" {
				plannerReason = "cold_start"
			} else {
				plannerReason = "escalated"
			}
		}
		// Invariant: cold_start must always choose decoy (never frag/shard/combo).
		if plannerReason == "cold_start" && chosenDrop != "ttl" && chosenDrop != "ipopt" {
			chosenDrop = "ttl"
		}
		dpiEvasionPlanner.logDecision(plannerKey, plannerStrategyForDrop(chosenDrop), plannerReason, plannerActiveCD)
	}
	logDpiEvasionDiag("ttl-pick",
		"host=%s sni=%s drop=%s cfg_ttl=%d measured=%d ceiling=%d cached_ttl=%d eof_fails=%d final_eff_ttl=%d src=%s",
		host, sni, chosenDrop, cfgTtl, hops, ceiling, cachedTTL, e.eofFails, effTtl, ttlSrc)
	return chosenDrop, effTtl, hops
}

// pickWithHopsForSNIMode resolves (drop, ttl, hops) with explicit planner enablement.
func (dc *ttlCache) pickWithHopsForSNIMode(host, sni, cfgDrop string, cfgTtl int, ipv6, usePlanner bool) (drop string, ttl int, hops int) {
	return dc.pickDropWithHopsForSNIMode(host, sni, cfgDrop, cfgTtl, ipv6, dpiEvasionMD5Supported(), usePlanner)
}

// pick preserves the 4-argument helper using live md5Supported probe.
func (dc *ttlCache) pick(host, cfgDrop string, cfgTtl int, ipv6 bool) (drop string, ttl int) {
	return dc.pickDropForSNI(host, "", cfgDrop, cfgTtl, ipv6, dpiEvasionMD5Supported())
}

// pickWithHopsForSNI atomically resolves (drop, ttl, hops) using live md5Supported probe.
func (dc *ttlCache) pickWithHopsForSNI(host, sni, cfgDrop string, cfgTtl int, ipv6 bool) (drop string, ttl int, hops int) {
	return dc.pickDropWithHopsForSNI(host, sni, cfgDrop, cfgTtl, ipv6, dpiEvasionMD5Supported())
}

// pickForSNI resolves the effective drop mode and TTL using optional SNI-scoped hints.
func (dc *ttlCache) pickForSNI(host, sni, cfgDrop string, cfgTtl int, ipv6 bool) (drop string, ttl int) {
	return dc.pickDropForSNI(host, sni, cfgDrop, cfgTtl, ipv6, dpiEvasionMD5Supported())
}

// reached records that a decoy reached the server (gone++) and lowers TTL margin/value.
func (dc *ttlCache) reached(host, drop string, usedTtl int) (newTtl int, adjusted bool) {
	if host == "" || drop != "ttl" || usedTtl < 1 {
		return usedTtl, false
	}
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	e.reachedCount++
	e.gone++
	if e.margin < ttlMaxMargin {
		e.margin++
	}
	next := usedTtl
	if usedTtl > 1 {
		next = usedTtl - 1
	}
	adjusted = e.ttl != next
	e.ttl = next
	if e.gone >= ttlFailLimit {
		e.struck["ttl"] = true
		e.drop = "ipopt"
	}
	dc.recordNeighborLocked(host, e)
	return next, adjusted
}

// worked clears the no-answer failure counter for the drop mode that received a verified reply.
func (dc *ttlCache) worked(host, drop string, usedTtl int) {
	dc.workedWithReason(host, drop, usedTtl, "verified_reply")
}

// workedWithReason clears failure counters for the drop mode that completed a verified TLS handshake.
// For drop="ttl", eofFails is only cleared when usedTtl matches the current entry TTL (or either is 0),
// preventing an in-flight connection with a stale TTL from resetting EOF tracking after eof-step.
// diagFields returns compact diagnostic counters for ssl-fail/fallback-drop/eof-reset/fallback-plain.
func (dc *ttlCache) diagFields(host string, rttMs int64, reason string) string {
	var plainRemS, ipoptCdS, ttlFails, ipoptFails, eofFails int64
	if host != "" {
		now := time.Now()
		dc.mu.RLock()
		if e, ok := dc.entryLocked(host); ok {
			if !e.plainUntil.IsZero() && now.Before(e.plainUntil) {
				plainRemS = int64(e.plainUntil.Sub(now).Seconds())
			}
			if !e.ipoptCooldownUntil.IsZero() && now.Before(e.ipoptCooldownUntil) {
				ipoptCdS = int64(e.ipoptCooldownUntil.Sub(now).Seconds())
			}
			ttlFails = int64(e.ttlFails)
			ipoptFails = int64(e.ipoptFails)
			eofFails = int64(e.eofFails)
		}
		dc.mu.RUnlock()
	}
	if reason == "" {
		reason = "-"
	}
	return fmt.Sprintf("rtt_ms=%d plain_rem_s=%d ipopt_cd_s=%d ttl_fails=%d ipopt_fails=%d eof_fails=%d redirects_10s=%d reason=%s",
		rttMs, plainRemS, ipoptCdS, ttlFails, ipoptFails, eofFails, currentRedirects10s(), reason)
}

func (dc *ttlCache) workedWithReason(host, drop string, usedTtl int, reason string) {
	dc.workedWithReasonSource(host, drop, usedTtl, reason, false)
}

func (dc *ttlCache) workedWithReasonSource(host, drop string, usedTtl int, reason string, fromPrewarm bool) {
	if host == "" {
		return
	}
	var saveData []byte
	var savePath string
	var workedNetKey string
	var triggerPrewarm bool
	dc.mu.Lock()
	e := dc.getOrCreateLocked(host)
	e.bad = 0
	e.settleCapFails = 0
	e.failWinCount = 0
	e.failWinStart = time.Time{}
	e.shortCloseSteps = 0
	delete(e.struck, drop)
	switch drop {
	case "ttl":
		e.ttlFails = 0
		e.ttlVerified = true
		verified := e.verifiedTtl
		if usedTtl >= 1 && usedTtl <= 255 {
			verified = usedTtl
			e.verifiedTtl = usedTtl
		} else if e.ttl >= 1 && e.ttl <= 255 {
			verified = e.ttl
			e.verifiedTtl = e.ttl
		}
		if e.hops > 0 && verified >= 1 && verified <= 255 {
			_, iface, netType := currentNetContext()
			saveData, savePath = dc.recordGoodTTLLocked(iface, netType, e.hops, verified)
		}
		recordSettleSuccess()
		if e.eofFails > 0 && (e.ttl == 0 || usedTtl == 0 || usedTtl == e.ttl) {
			oldEOF := e.eofFails
			e.eofFails = 0
			logDpiEvasionThrottled("eof-reset",
				"host=%s drop=%s old_eof_fails=%d used_ttl=%d cur_ttl=%d ttl_fails=%d ipopt_fails=%d eof_fails=0 redirects_10s=%d reason=%s",
				host, drop, oldEOF, usedTtl, e.ttl, e.ttlFails, e.ipoptFails, currentRedirects10s(), reason)
		}
		if e.ttl == 0 && usedTtl >= 1 && usedTtl <= 255 {
			e.ttl = usedTtl
		}
		// Prewarm ONLY for proven winning drop=ttl on a fresh (non-pooled) conn.
		if !fromPrewarm {
			workedNetKey = currentCacheNetKey()
			triggerPrewarm = true
		}
	case "ipopt":
		e.ipoptFails = 0
		e.ipoptCooldownUntil = time.Time{}
		e.ipoptCooldownCount = 0
		if e.hops > 0 && e.hops < hopLast && e.ttl >= 1 && e.ttl <= 255 {
			_, iface, netType := currentNetContext()
			saveData, savePath = dc.recordGoodProfileLocked(iface, netType, e.hops, e.ttl, "ipopt")
		}
	case "md5":
		e.md5Fails = 0
		if e.hops > 0 && e.hops < hopLast && e.ttl >= 1 && e.ttl <= 255 {
			_, iface, netType := currentNetContext()
			saveData, savePath = dc.recordGoodProfileLocked(iface, netType, e.hops, e.ttl, "md5")
		}
	}
	e.drop = drop
	dc.recordNeighborLocked(host, e)
	dc.mu.Unlock()

	if len(saveData) > 0 && savePath != "" {
		dc.enqueueProfileSave(saveData, savePath)
	}
	if triggerPrewarm && dc == dpiEvasionDropCache {
		dpiEvasionPrewarmPool.markWorkedAndSchedule(workedNetKey, host, drop, usedTtl)
	}
}

func (dc *ttlCache) shouldSuppressTransientNoAnswer(host string) (suppress bool, count int) {
	if host == "" {
		return true, 0
	}
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	e.settleCapFails++
	if e.settleCapFails <= settleCapMaxSuppress {
		return true, e.settleCapFails
	}
	count = e.settleCapFails
	e.settleCapFails = 0
	return false, count
}

// failed records a no-answer verdict (bad++). In auto mode, repeated failures advance:
// ttl -> ipopt (IPv4) -> md5 (if supported) -> forgive() -> ttl.
func (dc *ttlCache) failed(host, drop string, allowFallback bool) (nextDrop string, fellBack bool, forgiven bool) {
	return dc.failedWithCaps(host, drop, allowFallback, false, dpiEvasionMD5Supported())
}

func (dc *ttlCache) failedWithCaps(host, drop string, allowFallback, ipv6, md5OK bool) (nextDrop string, fellBack bool, forgiven bool) {
	if host == "" {
		return drop, false, false
	}
	now := time.Now()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	e.bad++
	switch drop {
	case "ttl":
		epoch, _, _ := currentNetContext()
		if dc.isPlainFallbackLocked(e, now, epoch) {
			return "plain", false, false
		}
		// Do not downgrade an already-escalated md5 drop back to ipopt/ttl from a stale in-flight ttl failure.
		if e.drop == "md5" {
			return "md5", false, false
		}
		e.ttlFails++
		if allowFallback && (e.ttlFails >= ttlStrikeLimit || e.eofFails >= ttlStrikeLimit) {
			// Avoid locking into ipopt/md5 fallback while initial hop discovery is still in flight,
			// unless repeated EOFs (rx_bytes=0) have already hit ttlStrikeLimit.
			if e.busy != nil && e.hops == 0 && e.eofFails < ttlStrikeLimit {
				return drop, false, false
			}
			// If ipopt is in cooldown after failing with rx_bytes=0, recover back to verified ttl
			// instead of dead-looping into ipopt.
			if !ipv6 && dc.isIPOptInCooldownLocked(e, now) {
				if e.ttlVerified && e.verifiedTtl >= 1 && e.eofFails < ttlStrikeLimit {
					delete(e.struck, "ttl")
					e.ttlFails = 0
					e.eofFails = 0
					e.ttl = e.verifiedTtl
					e.drop = "ttl"
					return "ttl", false, false
				}
				if md5OK && !dc.isStruckLocked(e, "md5") {
					e.struck["ttl"] = true
					e.drop = "md5"
					return "md5", true, false
				}
				epoch, _, _ := currentNetContext()
				e.ttlVerified = false
				e.struck["ttl"] = true
				dc.setPlainFallbackLocked(e, now, epoch, "eof_ipopt_cooldown_exhausted")
				return "plain", true, false
			}
			e.struck["ttl"] = true
			if !ipv6 && !dc.isStruckLocked(e, "ipopt") && !dc.isIPOptInCooldownLocked(e, now) {
				e.drop = "ipopt"
				return "ipopt", true, false
			}
			if md5OK && !dc.isStruckLocked(e, "md5") {
				e.drop = "md5"
				return "md5", true, false
			}
			if dc.isStruckLocked(e, "ipopt") || dc.isIPOptInCooldownLocked(e, now) {
				epoch, _, _ := currentNetContext()
				e.ttlVerified = false
				dc.setPlainFallbackLocked(e, now, epoch, "eof_ipopt_forgive_exhausted")
				return "plain", true, false
			}
			dc.forgiveLocked(host)
			return "ttl", false, true
		}
	case "ipopt":
		e.ipoptFails++
		if allowFallback && e.ipoptFails >= ttlStrikeLimit {
			e.struck["ipopt"] = true
			dc.setIPOptCooldownLocked(e, now)
			if md5OK && !dc.isStruckLocked(e, "md5") {
				e.drop = "md5"
				return "md5", true, false
			}
			if dc.isStruckLocked(e, "ttl") || e.ttlFails >= ttlStrikeLimit || e.eofFails >= ttlStrikeLimit {
				epoch, _, _ := currentNetContext()
				e.ttlVerified = false
				dc.setPlainFallbackLocked(e, now, epoch, "eof_ipopt_forgive_exhausted")
				return "plain", true, false
			}
			if e.ttlVerified && e.verifiedTtl >= 1 {
				delete(e.struck, "ttl")
				e.ttlFails = 0
				e.eofFails = 0
				e.ttl = e.verifiedTtl
				e.drop = "ttl"
				return "ttl", true, false
			}
			if !dc.isStruckLocked(e, "ttl") {
				e.drop = "ttl"
				return "ttl", true, false
			}
			epoch, _, _ := currentNetContext()
			e.ttlVerified = false
			dc.setPlainFallbackLocked(e, now, epoch, "eof_ipopt_forgive_exhausted")
			return "plain", true, false
		}
	case "md5":
		e.md5Fails++
		if allowFallback && e.md5Fails >= ttlStrikeLimit {
			e.struck["md5"] = true
			if !dc.isStruckLocked(e, "ttl") {
				e.drop = "ttl"
				return "ttl", true, false
			}
			if !ipv6 && !dc.isStruckLocked(e, "ipopt") && !dc.isIPOptInCooldownLocked(e, now) {
				e.drop = "ipopt"
				return "ipopt", true, false
			}
			dc.forgiveLocked(host)
			return "ttl", false, true
		}
	}
	return drop, false, false
}

// recordIPOptEOF immediately cools down ipopt when it fails with rx_bytes=0 EOF (for example
// right after switching from a verified ttl drop), recovering directly back to the last verified
// ttl without looping ipopt -> forgive -> ttl -> ipopt. When ttl was never verified and has
// already failed/been struck with EOF, falls back to plain TLS for the current network epoch.
func (dc *ttlCache) recordIPOptEOF(host string, allowFallback, md5OK bool) (nextDrop string, fellBack bool, forgiven bool) {
	if host == "" {
		return "ipopt", false, false
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e := dc.getOrCreateLocked(host)
	e.bad++
	e.ipoptFails++
	if !allowFallback {
		return "ipopt", false, false
	}
	e.struck["ipopt"] = true
	cooldownAlreadyTried := e.ipoptCooldownCount >= 1
	dc.setIPOptCooldownLocked(e, now)
	if e.ttlVerified && e.verifiedTtl >= 1 && !cooldownAlreadyTried {
		delete(e.struck, "ttl")
		e.ttlFails = 0
		e.eofFails = 0
		e.ttl = e.verifiedTtl
		e.drop = "ttl"
		return "ttl", true, false
	}
	if md5OK && !dc.isStruckLocked(e, "md5") {
		if cooldownAlreadyTried {
			e.ttlVerified = false
			e.struck["ttl"] = true
		}
		e.drop = "md5"
		return "md5", true, false
	}
	if cooldownAlreadyTried || (!e.ttlVerified && (e.eofFails >= ttlStrikeLimit || dc.isStruckLocked(e, "ttl"))) {
		e.ttlVerified = false
		e.struck["ttl"] = true
		reason := "eof_ttl_ipopt"
		if cooldownAlreadyTried {
			reason = "eof_ipopt_cooldown_exhausted"
		}
		dc.setPlainFallbackLocked(e, now, epoch, reason)
		return "plain", true, false
	}
	dc.forgiveLocked(host)
	return "ttl", false, true
}

// recordTTLResetAfterIPOptCooldown breaks the b191 ttl <-> ipopt eof_cooldown ping-pong:
// if a host already hit ipopt eof_cooldown and returning to ttl immediately fails with RST,
// escalate to md5 (if supported) or activate host/epoch-scoped plain-TLS fallback.
func (dc *ttlCache) recordTTLResetAfterIPOptCooldown(host string, allowFallback, md5OK bool) (nextDrop string, fellBack bool, reason string) {
	if host == "" || !allowFallback {
		return "ttl", false, ""
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	defer dc.mu.Unlock()
	e, ok := dc.entryLocked(host)
	if !ok {
		return "ttl", false, ""
	}
	if !dc.isIPOptInCooldownLocked(e, now) && !dc.isStruckLocked(e, "ipopt") {
		return "ttl", false, ""
	}
	e.bad++
	e.ttlFails++
	e.ttlVerified = false
	e.struck["ttl"] = true
	if md5OK && !dc.isStruckLocked(e, "md5") {
		e.drop = "md5"
		return "md5", true, "eof_ipopt_cooldown_exhausted"
	}
	dc.setPlainFallbackLocked(e, now, epoch, "eof_ipopt_cooldown_exhausted")
	return "plain", true, "eof_ipopt_cooldown_exhausted"
}

func (dc *ttlCache) isSNITTLEOFLocked(sni string, ttl int) bool {
	if sni == "" || dc.sniFailedTTLs == nil {
		return false
	}
	m := dc.sniFailedTTLs[sniCacheKey(sni)]
	return m != nil && m[ttl]
}

// recordEOF handles err_class=eof with rx_bytes=0 and rst=false on a TTL-drop attempt.
// Instead of repeating the same failing TTL, it steps eff_ttl upward (+1 on first EOF, +2 thereafter,
// bounded by measured hops when known or 255) and clears retryAt so hops can be re-measured.
func (dc *ttlCache) recordEOF(host string, usedTtl int) (nextTtl int, stepped bool, eofCount int) {
	return dc.recordEOFForSNI(host, "", usedTtl)
}

func (dc *ttlCache) recordEOFForSNI(host, sni string, usedTtl int) (nextTtl int, stepped bool, eofCount int) {
	if host == "" {
		return usedTtl, false, 0
	}
	var saveData []byte
	var savePath string
	dc.mu.Lock()
	defer func() {
		dc.mu.Unlock()
		if len(saveData) > 0 && savePath != "" {
			dc.enqueueProfileSave(saveData, savePath)
		}
	}()
	if sni != "" && usedTtl >= 1 && usedTtl <= 255 {
		sk := sniCacheKey(sni)
		if dc.sniFailedTTLs == nil {
			dc.sniFailedTTLs = make(map[string]map[int]bool)
		}
		m := dc.sniFailedTTLs[sk]
		if m == nil {
			m = make(map[int]bool)
			dc.sniFailedTTLs[sk] = m
		}
		m[usedTtl] = true
	}
	e := dc.getOrCreateLocked(host)
	// Ignore stale in-flight ttl EOFs once the host has already escalated away from ttl.
	if e.drop == "ipopt" || e.drop == "md5" || e.drop == "plain" ||
		dc.isStruckLocked(e, "ttl") || dc.isPlainFallbackLocked(e, time.Now(), dpiEvasionNetEpoch.Load()) {
		return e.ttl, false, e.eofFails
	}
	e.eofFails++
	eofCount = e.eofFails
	if e.guessed || e.hops == 0 || e.measuredEpoch != dpiEvasionNetEpoch.Load() {
		e.retryAt = time.Time{}
	}
	if usedTtl < 1 || usedTtl >= 255 {
		return usedTtl, false, eofCount
	}
	base := usedTtl
	if e.ttl > base && e.ttl <= 255 {
		base = e.ttl
	}
	resetAdaptiveSettleForKey(currentSettleKey("ttl"))
	if e.hops > 0 && e.hops < hopLast {
		_, iface, netType := currentNetContext()
		_, saveData, savePath = dc.recordGoodTTLFailureLocked(iface, netType, e.hops)
		ceiling := safeAutoEffTTLCeiling(e.hops)
		if base < ceiling {
			// Step upward to at most measured_hops - 2 so decoy never reaches the server.
			e.ttl = ceiling
			e.margin = max(2, e.hops-ceiling)
			dc.recordNeighborLocked(host, e)
			return ceiling, true, eofCount
		}
		return base, false, eofCount
	}
	step := 1
	if e.eofFails >= 2 {
		step = 2
	}
	capTTL := 255
	next := base + step
	if next > capTTL {
		next = capTTL
	}
	if next > base {
		e.ttl = next
		e.margin = ttlMargin
		dc.recordNeighborLocked(host, e)
		return next, true, eofCount
	}
	return base, false, eofCount
}

func (dc *ttlCache) forgiveLocked(host string) {
	e, ok := dc.entryLocked(host)
	if !ok {
		return
	}
	clear(e.struck)
	e.bad = 0
	e.gone = 0
	e.ttlFails = 0
	e.ipoptFails = 0
	e.md5Fails = 0
	if e.eofFails > 0 {
		oldEOF := e.eofFails
		e.eofFails = 0
		logDpiEvasionThrottled("eof-reset",
			"host=%s drop=%s old_eof_fails=%d used_ttl=0 cur_ttl=%d ttl_fails=%d ipopt_fails=%d eof_fails=0 redirects_10s=%d reason=forgive",
			host, e.drop, oldEOF, e.ttl, e.ttlFails, e.ipoptFails, currentRedirects10s())
	}
	e.drop = "ttl"
	if e.ttl > 1 {
		e.ttl--
	} else {
		e.ttl = 0
		e.hops = 0
	}
}

// forgive resets adaptive strike/failure counters for a destination while preserving
// its learned hops/margin/ttl so retries do not cold-reset back to default ttl.
func (dc *ttlCache) forgive(host string) {
	if host == "" {
		return
	}
	dc.mu.Lock()
	dc.forgiveLocked(host)
	dc.mu.Unlock()
}

// reset clears all cached hop distances, neighbor hints, SNI hints, and fallback strikes.
func (dc *ttlCache) reset() {
	dc.mu.Lock()
	clear(dc.entries)
	clear(dc.neighbors)
	clear(dc.sniHints)
	clear(dc.sniFailedTTLs)
	dc.mu.Unlock()
}

// resetDpiEvasionCaches clears ttl, planner, DNS-redirect, prewarm pool, pinned-IP latency, and foreign-address caches.
func resetDpiEvasionCaches() {
	dpiEvasionDropCache.reset()
	dpiEvasionPlanner.reset()
	dpiEvasionDecoyPool.reset()
	dpiEvasionPrewarmPool.clearAll("net_change")
	dpiEvasionExpReusePool.clearAll("net_change")
	dpiEvasionDnsCacheMu.Lock()
	clear(dpiEvasionDnsCache)
	dpiEvasionDnsCacheMu.Unlock()
	dpiEvasionIPCacheMu.Lock()
	clear(dpiEvasionIPStats)
	clear(dpiEvasionPinnedIP)
	clear(dpiEvasionStickyTargets)
	dpiEvasionIPCacheMu.Unlock()
	foreignSeenMu.Lock()
	clear(foreignSeen)
	foreignSeenMu.Unlock()
}

func inNetworkGraceWindow(now time.Time) bool {
	nowMs := now.UnixMilli()
	if last := dpiEvasionLastNetChangeMs.Load(); last > 0 && nowMs-last < dpiEvasionNetGraceWindow.Milliseconds() {
		return true
	}
	if last := dpiEvasionLastHighRTTMs.Load(); last > 0 && nowMs-last < dpiEvasionNetGraceWindow.Milliseconds() {
		return true
	}
	return false
}

var resolveIfaceForLocalIPFn = resolveIfaceForLocalIP

func resolveIfaceForLocalIP(ip netip.Addr) string {
	if !ip.IsValid() {
		return ""
	}
	ipStr := ip.String()
	now := time.Now()
	dpiEvasionIfaceCacheMu.Lock()
	if now.Sub(dpiEvasionIfaceCacheAt) < 5*time.Second {
		cached := dpiEvasionIfaceCache[ipStr]
		dpiEvasionIfaceCacheMu.Unlock()
		return cached
	}
	dpiEvasionIfaceCacheMu.Unlock()

	ifaces, err := net.Interfaces()
	if err != nil {
		return ""
	}
	next := make(map[string]string, len(ifaces))
	for _, ifc := range ifaces {
		if ifc.Flags&net.FlagUp == 0 || ifc.Flags&net.FlagLoopback != 0 {
			continue
		}
		addrs, err := ifc.Addrs()
		if err != nil {
			continue
		}
		for _, a := range addrs {
			if ipNet, ok := a.(*net.IPNet); ok && ipNet.IP != nil {
				if parsed, ok := netip.AddrFromSlice(ipNet.IP); ok {
					next[parsed.Unmap().String()] = ifc.Name
				}
			}
		}
	}
	dpiEvasionIfaceCacheMu.Lock()
	dpiEvasionIfaceCache = next
	dpiEvasionIfaceCacheAt = now
	found := next[ipStr]
	dpiEvasionIfaceCacheMu.Unlock()
	return found
}

// observeDpiEvasionNetHint checks Android-supplied DISCOVERED_NET_IFACE / DISCOVERED_NET_TYPE
// env hints before the first dial attempt so stale caches reset early.
func observeDpiEvasionNetHint() bool {
	envIface := strings.TrimSpace(os.Getenv(dpiEvasionNetIfaceEnvVar))
	if envIface == "" {
		return false
	}
	return observeDpiEvasionLocalEndpoint(nil, envIface)
}

// observeDpiEvasionLocalEndpoint detects Wi-Fi <-> Mobile / interface changes by comparing
// the bound non-loopback local IP and socket-derived interface name against the last seen values.
// DISCOVERED_NET_IFACE / DISCOVERED_NET_TYPE env vars are only used as a fallback when the
// socket local endpoint cannot be mapped to an interface, never overriding a live local IP.
// When a change is detected, stale hop/fallback, DNS-redirect, and pinned-IP caches are reset.
func observeDpiEvasionLocalEndpoint(localAddr net.Addr, iface string) bool {
	if localAddr == nil && iface == "" {
		return false
	}
	var ip netip.Addr
	if localAddr != nil {
		if _, parsed := remoteHostIP(localAddr); parsed.IsValid() {
			parsed = parsed.Unmap()
			if !parsed.IsLoopback() && !parsed.IsUnspecified() {
				ip = parsed
			}
		}
	}
	if iface == "" && ip.IsValid() {
		iface = resolveIfaceForLocalIPFn(ip)
	}
	if iface == "" {
		if envIface := strings.TrimSpace(os.Getenv(dpiEvasionNetIfaceEnvVar)); envIface != "" {
			iface = envIface
		}
	}
	if !ip.IsValid() && iface == "" {
		return false
	}
	netType := ""
	if iface != "" {
		netType = classifyNetType(iface)
	}
	if netType == "" {
		netType = strings.ToLower(strings.TrimSpace(os.Getenv(dpiEvasionNetTypeEnvVar)))
	}
	dpiEvasionNetMu.Lock()
	changed := false
	prevIP := dpiEvasionLastLocalIP
	prevIface := dpiEvasionLastIface
	if ip.IsValid() {
		if prevIP.IsValid() && prevIP != ip {
			changed = true
		}
		dpiEvasionLastLocalIP = ip
	}
	if iface != "" {
		if prevIface != "" && prevIface != iface {
			changed = true
		}
		dpiEvasionLastIface = iface
	}
	if netType != "" {
		dpiEvasionLastNetType = netType
	}
	dpiEvasionNetMu.Unlock()
	if changed {
		dpiEvasionNetEpoch.Add(1)
		dpiEvasionLastNetChangeMs.Store(time.Now().UnixMilli())
		resetDpiEvasionCaches()
		logDpiEvasionThrottled("net-reset", "network-change local=%v->%v iface=%q->%q net_type=%s; reset ttl/dns/ip caches",
			prevIP, ip, prevIface, iface, netType)
	}
	return changed
}

// recordWindowedFailure counts ssl-fail/no-answer events per host in a 12s window.
// Once dpiEvasionFailWindowThreshold is hit (or force is true, e.g. on churn), it escalates
// the drop mode (ttl -> ipopt -> md5 -> plain) and clears failWinCount for the next cycle.
func (dc *ttlCache) recordWindowedFailure(host, curDrop, reason string, force, allowFallback, ipv6, md5OK bool) (nextDrop string, fellBack bool, plainActivated bool) {
	if host == "" || !allowFallback {
		return curDrop, false, false
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	e := dc.getOrCreateLocked(host)
	if !force {
		if e.failWinStart.IsZero() || now.Sub(e.failWinStart) > dpiEvasionFailWindow {
			e.failWinStart = now
			e.failWinCount = 1
		} else {
			e.failWinCount++
		}
		if e.failWinCount < dpiEvasionFailWindowThreshold {
			dc.mu.Unlock()
			return curDrop, false, false
		}
	}
	e.failWinStart = now
	e.failWinCount = 0
	if curDrop == "" {
		curDrop = e.drop
	}
	if curDrop == "" {
		curDrop = "ttl"
	}
	if curDrop == "plain" || dc.isPlainFallbackLocked(e, now, epoch) {
		dc.mu.Unlock()
		return "plain", false, false
	}
	// Do not let a stale in-flight ttl failure re-trigger ttl escalation or downgrade md5/ipopt.
	if curDrop == "ttl" && (e.drop == "ipopt" || e.drop == "md5") {
		cur := e.drop
		dc.mu.Unlock()
		return cur, false, false
	}
	dc.mu.Unlock()

	if force {
		// On churn, immediately escalate past the failing drop mode or fall back to plain TLS.
		dc.mu.Lock()
		e = dc.getOrCreateLocked(host)
		e.struck[curDrop] = true
		if curDrop == "ttl" {
			e.ttlVerified = false
			if reason == "alert_immediate" && e.ttl > 1 {
				e.ttl--
				if e.hops > 0 {
					e.margin = max(2, e.hops-e.ttl)
				}
			}
			if !ipv6 && !dc.isStruckLocked(e, "ipopt") && !dc.isIPOptInCooldownLocked(e, now) {
				e.drop = "ipopt"
				dc.mu.Unlock()
				return "ipopt", true, false
			}
			if md5OK && !dc.isStruckLocked(e, "md5") {
				e.drop = "md5"
				dc.mu.Unlock()
				return "md5", true, false
			}
		} else if curDrop == "ipopt" {
			dc.setIPOptCooldownLocked(e, now)
			if md5OK && !dc.isStruckLocked(e, "md5") {
				e.drop = "md5"
				dc.mu.Unlock()
				return "md5", true, false
			}
		}
		e.ttlVerified = false
		dc.setPlainFallbackLocked(e, now, epoch, reason)
		dc.mu.Unlock()
		return "plain", true, true
	}

	next, fb, forgiven := dc.failedWithCaps(host, curDrop, true, ipv6, md5OK)
	if next == "plain" {
		return "plain", true, true
	}
	if forgiven {
		if dc.activatePlainFallbackIfUnverified(host, reason) {
			return "plain", true, true
		}
	}
	return next, fb || forgiven, false
}

// recordShortConfirmedCloseFailure counts confirmed connections that stall or close
// with only handshake-sized rx/tx in dpiEvasionFailWindow. A single disconnect does
// not poison state. Once dpiEvasionFailWindowThreshold is hit, auto mode escalates
// through bounded strategies before plain fallback (shorter TTL for periodic re-probe):
//   - ipopt: cools down and strikes ipopt -> frag -> md5 (if supported) -> plain (90s).
//   - ttl: bounded step-up toward hops-2 / hops-1 (max dpiEvasionShortCloseMaxSteps) -> frag -> existing ladder.
//   - frag: strikes frag -> md5 (if supported) -> plain (90s).
//   - md5: strikes md5 -> frag -> plain (90s).
func (dc *ttlCache) recordShortConfirmedCloseFailure(host, curDrop string, usedTtl, hops int, ipv6, md5OK bool) (nextDrop string, nextTtl int, fellBack bool, plainActivated bool, stepped bool) {
	if host == "" {
		return curDrop, usedTtl, false, false, false
	}
	now := time.Now()
	epoch, _, _ := currentNetContext()
	dc.mu.Lock()
	e := dc.getOrCreateLocked(host)
	if e.failWinStart.IsZero() || now.Sub(e.failWinStart) > dpiEvasionFailWindow {
		e.failWinStart = now
		e.failWinCount = 1
	} else {
		e.failWinCount++
	}
	if e.failWinCount < dpiEvasionFailWindowThreshold {
		dc.mu.Unlock()
		return curDrop, usedTtl, false, false, false
	}
	e.failWinStart = now
	e.failWinCount = 0
	if curDrop == "" {
		curDrop = e.drop
	}
	if curDrop == "" {
		curDrop = "ttl"
	}
	if curDrop == "plain" || dc.isPlainFallbackLocked(e, now, epoch) {
		dc.mu.Unlock()
		return "plain", usedTtl, false, false, false
	}
	// Do not let a stale in-flight ttl short close downgrade an already escalated strategy.
	if curDrop == "ttl" && (e.drop == "ipopt" || e.drop == "frag" || e.drop == "frag_tcp" || e.drop == "shard" || e.drop == "combo" || e.drop == "md5") {
		cur := e.drop
		dc.mu.Unlock()
		return cur, e.ttl, false, false, false
	}
	pKey := currentPlannerKey(host, ipv6)
	pickFromLadder := func(ladder []string) (string, bool) {
		var cands []string
		for _, strat := range ladder {
			if strat == "md5" && !md5OK {
				continue
			}
			if !dc.isStruckLocked(e, strat) {
				cands = append(cands, strat)
			}
		}
		if len(cands) == 0 {
			return "", false
		}
		chosen, reason, activeCD := dpiEvasionPlanner.pickEscalation(pKey, cands, cands)
		if chosen == "" {
			dpiEvasionPlanner.logDecision(pKey, "plain", reason, activeCD)
			return "", false
		}
		dpiEvasionPlanner.logDecision(pKey, chosen, reason, activeCD)
		e.drop = chosen
		return chosen, true
	}
	if curDrop == "ipopt" {
		e.struck["ipopt"] = true
		dc.setIPOptCooldownLocked(e, now)
		if next, ok := pickFromLadder([]string{"frag", "frag_tcp", "shard", "md5"}); ok {
			dc.mu.Unlock()
			return next, e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "frag" {
		e.struck["frag"] = true
		if next, ok := pickFromLadder([]string{"frag_tcp", "shard", "md5"}); ok {
			dc.mu.Unlock()
			return next, e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "frag_tcp" {
		e.struck["frag_tcp"] = true
		if next, ok := pickFromLadder([]string{"shard", "md5"}); ok {
			dc.mu.Unlock()
			return next, e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "shard" {
		e.struck["shard"] = true
		if next, ok := pickFromLadder([]string{"combo", "md5"}); ok {
			dc.mu.Unlock()
			return next, e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "combo" {
		e.struck["combo"] = true
		if next, ok := pickFromLadder([]string{"md5"}); ok {
			dc.mu.Unlock()
			return next, e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "md5" {
		e.struck["md5"] = true
		if next, ok := pickFromLadder([]string{"frag", "frag_tcp", "shard"}); ok {
			dc.mu.Unlock()
			return next, e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	// curDrop == "ttl": secondary bounded step-up toward hops-2 / hops-1 (never >= hops).
	effHops := e.hops
	if effHops <= 0 {
		effHops = hops
	}
	if effHops > 2 && e.shortCloseSteps < dpiEvasionShortCloseMaxSteps {
		maxStepTTL := effHops - 1
		if maxStepTTL > 255 {
			maxStepTTL = 255
		}
		cur := usedTtl
		if cur <= 0 {
			cur = e.ttl
		}
		if cur >= 1 && cur < maxStepTTL {
			next := cur + 1
			if next >= effHops {
				next = effHops - 1
			}
			e.shortCloseSteps++
			e.ttl = next
			e.ttlVerified = false
			dc.recordNeighborLocked(host, e)
			dc.mu.Unlock()
			return "ttl", next, false, false, true
		}
	}
	// After bounded TTL step variants are exhausted, try fragmentation before ipopt/md5/plain.
	if !dc.isStruckLocked(e, "frag") {
		e.struck["ttl"] = true
		e.drop = "frag"
		dc.mu.Unlock()
		return "frag", e.ttl, true, false, false
	}
	dc.mu.Unlock()

	next, fb, forgiven := dc.failedWithCaps(host, "ttl", true, ipv6, md5OK)
	if next == "plain" {
		return "plain", usedTtl, true, true, false
	}
	if forgiven {
		if dc.activatePlainFallbackIfUnverified(host, "short_confirmed_close") {
			return "plain", usedTtl, true, true, false
		}
	}
	return next, usedTtl, fb || forgiven, false, false
}

func hostOnlyFromAddrPort(dst string) string {
	if h, _, err := net.SplitHostPort(dst); err == nil {
		return h
	}
	if ap, err := netip.ParseAddrPort(dst); err == nil {
		return ap.Addr().Unmap().String()
	}
	return dst
}

func recordDpiEvasionChurn(dst string, durMs, rxBytes, txBytes int64, reason string) {
	if dst == "" {
		return
	}
	now := time.Now()
	var shouldWarn bool
	var cnt int
	var avgDur, totalRx, totalTx int64
	dpiEvasionChurnMu.Lock()
	if len(dpiEvasionChurnTable) >= 256 {
		clear(dpiEvasionChurnTable)
	}
	e, ok := dpiEvasionChurnTable[dst]
	if !ok || now.Sub(e.windowStart) > dpiEvasionChurnWindow {
		e = &churnEntry{windowStart: now}
		dpiEvasionChurnTable[dst] = e
	}
	e.count++
	e.totalDurMs += durMs
	e.totalRx += rxBytes
	e.totalTx += txBytes
	if reason != "" {
		e.lastReason = reason
	}
	if e.count >= dpiEvasionChurnThreshold && now.Sub(e.lastWarnAt) >= dpiEvasionChurnWindow {
		shouldWarn = true
		e.lastWarnAt = now
		cnt = e.count
		avgDur = e.totalDurMs / int64(e.count)
		totalRx = e.totalRx
		totalTx = e.totalTx
	}
	dpiEvasionChurnMu.Unlock()
	if shouldWarn {
		statChurnWarn.Add(1)
		logDpiEvasionThrottled("churn", "churn ip=%s count=%d window=%v avg_dur_ms=%d rx_bytes=%d tx_bytes=%d reason=%s",
			dst, cnt, dpiEvasionChurnWindow, avgDur, totalRx, totalTx, reason)
		host := hostOnlyFromAddrPort(dst)
		ipv6 := false
		if parsed, err := netip.ParseAddr(host); err == nil {
			ipv6 = parsed.Is6()
		}
		curDrop, _, _ := dpiEvasionDropCache.pickDropWithHopsForSNI(host, "", "auto", dpiEvasionDefaultTtl, ipv6, dpiEvasionMD5Supported())
		fbReason := "churn_" + reason
		if reason == "" {
			fbReason = "churn"
		}
		if fbReason == "churn_close" && (avgDur >= dpiEvasionChurnMaxFailDurMs || totalRx >= dpiEvasionChurnMaxFailRxBytes) {
			return
		}
		nextDrop, fellBack, plainActivated := dpiEvasionDropCache.recordWindowedFailure(
			host, curDrop, fbReason, true, true, ipv6, dpiEvasionMD5Supported(),
		)
		rotated := evictDpiEvasionPinnedIP(host)
		_, _, netType := currentNetContext()
		if plainActivated {
			logDpiEvasionThrottled("fallback-plain",
				"net_type=%s host=%s ttl_s=%d rotated=%t %s",
				netType, host, int(plainFallbackTTL.Seconds()), rotated,
				dpiEvasionDropCache.diagFields(host, 0, fbReason))
		} else if fellBack {
			logDpiEvasionThrottled("fallback-drop",
				"host=%s from=%s to=%s rotated=%t %s",
				host, curDrop, nextDrop, rotated,
				dpiEvasionDropCache.diagFields(host, 0, fbReason))
		}
	}
}

func classifySSLError(err error, rxBytes int64, rst, sawAlert bool) string {
	if sawAlert {
		return "alert"
	}
	if rst || (err != nil && (errors.Is(err, syscall.ECONNRESET) || errors.Is(err, unix.ECONNRESET) ||
		strings.Contains(strings.ToLower(err.Error()), "connection reset"))) {
		return "reset"
	}
	if err != nil {
		if ne, ok := err.(net.Error); ok && ne.Timeout() {
			return "timeout"
		}
		lower := strings.ToLower(err.Error())
		switch {
		case strings.Contains(lower, "certificate"), strings.Contains(lower, "x509"), strings.Contains(lower, "tls:"):
			return "cert_invalid"
		case strings.Contains(lower, "timeout"), strings.Contains(lower, "deadline"):
			return "timeout"
		case strings.Contains(lower, "alert"):
			return "alert"
		}
	}
	if errors.Is(err, io.EOF) || rxBytes == 0 {
		return "eof"
	}
	return "other"
}

func isBenignRestoreErr(err error) bool {
	if err == nil {
		return false
	}
	if errors.Is(err, net.ErrClosed) || errors.Is(err, syscall.ECONNRESET) ||
		errors.Is(err, unix.ECONNRESET) || errors.Is(err, syscall.EBADF) ||
		errors.Is(err, syscall.EPIPE) || errors.Is(err, syscall.ENOTCONN) {
		return true
	}
	msg := strings.ToLower(err.Error())
	return strings.Contains(msg, "use of closed network connection") ||
		strings.Contains(msg, "connection reset by peer")
}

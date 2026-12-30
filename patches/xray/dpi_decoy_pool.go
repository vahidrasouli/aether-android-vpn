//go:build linux

package internet

import (
	"crypto/tls"
	"strings"
	"sync"
	"time"
)

const (
	decoySNIPoolMaxKeys    = 256
	decoySNICooldownBase   = 2 * time.Minute
	decoySNICooldownMax    = 10 * time.Minute
	decoySNIWinnerLifetime = 6 * time.Hour
)

// defaultDecoySNIPool holds same-CDN (Cloudflare-fronted) decoy SNI candidates.
// User-configured SNI always stays first choice; this pool is used only when the
// user SNI is in failure cooldown or when explicit auto mode is requested.
var defaultDecoySNIPool = []string{
	dpiEvasionDefaultSni,
	"cloudflare.com",
	"discord.com",
	"speed.cloudflare.com",
	"workers.dev",
	"www.cloudflare.com",
}

// decoyTemplateProfile varies only stdlib crypto/tls template fields already
// refreshed by freshHelloSpans (random, session_id, key_share). No external TLS
// stack is used and real ClientHello bytes are never modified.
type decoyTemplateProfile struct {
	id     string
	alpn   []string
	curves []tls.CurveID
}

var decoyTemplateProfiles = []decoyTemplateProfile{
	{
		id:     "http11_x25519",
		alpn:   []string{"http/1.1"},
		curves: []tls.CurveID{tls.X25519},
	},
	{
		id:     "h2_http11_x25519",
		alpn:   []string{"h2", "http/1.1"},
		curves: []tls.CurveID{tls.X25519},
	},
}

func defaultDecoyTemplateProfile() decoyTemplateProfile {
	return decoyTemplateProfiles[0]
}

func selectDecoyTemplateProfile(seq uint64) decoyTemplateProfile {
	if len(decoyTemplateProfiles) == 0 {
		return decoyTemplateProfile{id: "default", alpn: []string{"http/1.1"}, curves: []tls.CurveID{tls.X25519}}
	}
	return decoyTemplateProfiles[int(seq%uint64(len(decoyTemplateProfiles)))]
}

type decoyPoolEntry struct {
	cursor        int
	lastChosen    string
	winner        string
	winnerAt      time.Time
	failCounts    map[string]int
	cooldownUntil map[string]time.Time
	lastAccess    time.Time
}

type decoySNIRotator struct {
	mu             sync.Mutex
	pool           []string
	entries        map[string]*decoyPoolEntry
	maxKeys        int
	cooldownBase   time.Duration
	cooldownMax    time.Duration
	winnerLifetime time.Duration
	nowFn          func() time.Time
}

func newDecoySNIRotator(pool []string) *decoySNIRotator {
	src := pool
	if len(src) == 0 {
		src = defaultDecoySNIPool
	}
	dedup := make([]string, 0, len(src))
	seen := make(map[string]struct{}, len(src))
	for _, s := range src {
		norm := strings.ToLower(strings.TrimSpace(s))
		if norm == "" {
			continue
		}
		if _, ok := seen[norm]; ok {
			continue
		}
		seen[norm] = struct{}{}
		dedup = append(dedup, norm)
	}
	if len(dedup) == 0 {
		dedup = []string{dpiEvasionDefaultSni}
	}
	return &decoySNIRotator{
		pool:           dedup,
		entries:        make(map[string]*decoyPoolEntry),
		maxKeys:        decoySNIPoolMaxKeys,
		cooldownBase:   decoySNICooldownBase,
		cooldownMax:    decoySNICooldownMax,
		winnerLifetime: decoySNIWinnerLifetime,
		nowFn:          time.Now,
	}
}

var dpiEvasionDecoyPool = newDecoySNIRotator(nil)

func makeDecoyPoolKey(iface, netType, host string) string {
	if iface == "" {
		iface = "-"
	}
	if netType == "" {
		netType = "-"
	}
	if host == "" {
		host = "-"
	}
	return iface + "|" + netType + "|" + host
}

func currentDecoyPoolKey(host string) string {
	_, iface, netType := currentNetContext()
	return makeDecoyPoolKey(iface, netType, host)
}

func (r *decoySNIRotator) now() time.Time {
	if r != nil && r.nowFn != nil {
		return r.nowFn()
	}
	return time.Now()
}

func (r *decoySNIRotator) reset() {
	if r == nil {
		return
	}
	r.mu.Lock()
	clear(r.entries)
	r.mu.Unlock()
}

func (r *decoySNIRotator) evictOldestLocked() {
	if r.maxKeys <= 0 || len(r.entries) < r.maxKeys {
		return
	}
	var oldestKey string
	var oldestTime time.Time
	first := true
	for k, e := range r.entries {
		if first || e.lastAccess.Before(oldestTime) {
			oldestKey = k
			oldestTime = e.lastAccess
			first = false
		}
	}
	if oldestKey != "" {
		delete(r.entries, oldestKey)
	}
}

func (r *decoySNIRotator) getOrCreateLocked(key string, now time.Time) *decoyPoolEntry {
	if e, ok := r.entries[key]; ok {
		e.lastAccess = now
		return e
	}
	r.evictOldestLocked()
	e := &decoyPoolEntry{
		failCounts:    make(map[string]int),
		cooldownUntil: make(map[string]time.Time),
		lastAccess:    now,
	}
	r.entries[key] = e
	return e
}

func (e *decoyPoolEntry) inCooldown(sni string, now time.Time) bool {
	if e == nil || sni == "" {
		return false
	}
	until, ok := e.cooldownUntil[sni]
	return ok && now.Before(until)
}

func (r *decoySNIRotator) validWinnerLocked(e *decoyPoolEntry, now time.Time) string {
	if e == nil || e.winner == "" {
		return ""
	}
	if r.winnerLifetime > 0 && !e.winnerAt.IsZero() && now.Sub(e.winnerAt) >= r.winnerLifetime {
		e.winner = ""
		e.winnerAt = time.Time{}
		return ""
	}
	if e.inCooldown(e.winner, now) {
		return ""
	}
	return e.winner
}

// pick selects the decoy SNI for key (iface|netType|host):
//   - When userSNI is non-empty and autoMode is false, userSNI stays first choice.
//     The pool is used only when userSNI is in failure cooldown.
//   - When autoMode is true (or userSNI is empty), a non-expired, non-cooled-down
//     winning SNI is reused first; otherwise the pool rotates round-robin while
//     skipping cooled-down entries.
func (r *decoySNIRotator) pick(key, userSNI string, autoMode bool) (chosen, reason string) {
	if r == nil {
		if userSNI != "" {
			return strings.ToLower(strings.TrimSpace(userSNI)), "user_sni"
		}
		return dpiEvasionDefaultSni, "default"
	}
	normUser := strings.ToLower(strings.TrimSpace(userSNI))
	now := r.now()

	r.mu.Lock()
	defer r.mu.Unlock()
	e := r.getOrCreateLocked(key, now)

	// 1. User-configured SNI always stays first choice unless in failure cooldown.
	if normUser != "" && !autoMode {
		if !e.inCooldown(normUser, now) {
			e.lastChosen = normUser
			return normUser, "user_sni"
		}
		if w := r.validWinnerLocked(e, now); w != "" && w != normUser {
			e.lastChosen = w
			return w, "winner_after_user_cd"
		}
		if cand, ok := r.rotateLocked(e, now, normUser); ok {
			e.lastChosen = cand
			return cand, "pool_rotate_after_user_cd"
		}
		e.lastChosen = normUser
		return normUser, "all_cooled_user_fallback"
	}

	// 2. Explicit auto mode: reuse winning SNI memory first if still healthy.
	if w := r.validWinnerLocked(e, now); w != "" {
		e.lastChosen = w
		return w, "winner"
	}

	// 3. Round-robin rotation through pool skipping cooled-down entries.
	if cand, ok := r.rotateLocked(e, now, ""); ok {
		e.lastChosen = cand
		return cand, "pool_rotate"
	}

	// 4. Fail-safe: pick entry with earliest cooldown expiry.
	bestIdx := e.cursor % len(r.pool)
	bestUntil := e.cooldownUntil[r.pool[bestIdx]]
	for i := 1; i < len(r.pool); i++ {
		idx := (e.cursor + i) % len(r.pool)
		u := e.cooldownUntil[r.pool[idx]]
		if u.Before(bestUntil) {
			bestIdx = idx
			bestUntil = u
		}
	}
	e.cursor = (bestIdx + 1) % len(r.pool)
	chosen = r.pool[bestIdx]
	e.lastChosen = chosen
	return chosen, "all_cooled_oldest"
}

func (r *decoySNIRotator) rotateLocked(e *decoyPoolEntry, now time.Time, skip string) (string, bool) {
	n := len(r.pool)
	if n == 0 {
		return "", false
	}
	start := e.cursor % n
	for i := 0; i < n; i++ {
		idx := (start + i) % n
		cand := r.pool[idx]
		if skip != "" && cand == skip {
			continue
		}
		if e.inCooldown(cand, now) {
			continue
		}
		e.cursor = (idx + 1) % n
		return cand, true
	}
	return "", false
}

func (r *decoySNIRotator) recordFailure(key, sni string) {
	if r == nil || key == "" {
		return
	}
	norm := strings.ToLower(strings.TrimSpace(sni))
	if norm == "" {
		return
	}
	now := r.now()
	r.mu.Lock()
	defer r.mu.Unlock()
	e := r.getOrCreateLocked(key, now)
	fails := e.failCounts[norm] + 1
	e.failCounts[norm] = fails
	shift := fails - 1
	if shift > 3 {
		shift = 3
	}
	cd := r.cooldownBase << shift
	if r.cooldownMax > 0 && cd > r.cooldownMax {
		cd = r.cooldownMax
	}
	e.cooldownUntil[norm] = now.Add(cd)
	if e.winner == norm {
		e.winner = ""
		e.winnerAt = time.Time{}
	}
}

func (r *decoySNIRotator) recordWin(key, sni string) {
	if r == nil || key == "" {
		return
	}
	norm := strings.ToLower(strings.TrimSpace(sni))
	if norm == "" {
		return
	}
	now := r.now()
	r.mu.Lock()
	defer r.mu.Unlock()
	e := r.getOrCreateLocked(key, now)
	delete(e.failCounts, norm)
	delete(e.cooldownUntil, norm)
	e.winner = norm
	e.winnerAt = now
}

func (r *decoySNIRotator) isCoolingDown(key, sni string) bool {
	if r == nil || key == "" {
		return false
	}
	norm := strings.ToLower(strings.TrimSpace(sni))
	if norm == "" {
		return false
	}
	now := r.now()
	r.mu.Lock()
	defer r.mu.Unlock()
	e, ok := r.entries[key]
	if !ok {
		return false
	}
	return e.inCooldown(norm, now)
}

func (r *decoySNIRotator) winningSNI(key string) string {
	if r == nil || key == "" {
		return ""
	}
	now := r.now()
	r.mu.Lock()
	defer r.mu.Unlock()
	e, ok := r.entries[key]
	if !ok {
		return ""
	}
	return r.validWinnerLocked(e, now)
}

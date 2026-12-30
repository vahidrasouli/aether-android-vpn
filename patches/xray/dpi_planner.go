//go:build linux

package internet

import (
	"fmt"
	"hash/fnv"
	"math"
	"sort"
	"sync"
	"time"
)

const (
	plannerStrategyDecoy   = "decoy"
	plannerStrategyFrag    = "frag"
	plannerStrategyFragTCP = "frag_tcp"
	plannerStrategyShard   = "shard"
	plannerStrategyCombo   = "combo"
	plannerStrategyMD5     = "md5"
	plannerStrategyPlain   = "plain"

	plannerOutcomeNone            = "none"
	plannerOutcomeWin             = "win"
	plannerOutcomeHandshakeFail   = "handshake_fail"
	plannerOutcomeStall           = "stall"
	plannerOutcomeShortCleanClose = "short_clean_close"

	plannerMaxEntries        = 256
	plannerHalfLife          = 15 * time.Minute
	plannerStallCooldownLong = 10 * time.Minute
	plannerStallCooldownOth  = 2 * time.Minute
	plannerStallSeedGuard    = 15 * time.Minute
	plannerSeedMinConsecWins = 3
	plannerScoreEpsilon      = 1e-4
)

type plannerState string

const (
	plannerStateColdStart     plannerState = "cold_start"
	plannerStateEscalation    plannerState = "escalation"
	plannerStateCooldown      plannerState = "cooldown"
	plannerStateFallbackPlain plannerState = "fallback_plain"
	plannerStateRecovery      plannerState = "recovery"
)

type plannerEvent string

const (
	plannerEventStart           plannerEvent = "start"
	plannerEventWin             plannerEvent = "win"
	plannerEventShortCleanClose plannerEvent = "short_clean_close"
	plannerEventHandshakeFail   plannerEvent = "handshake_fail"
	plannerEventStall           plannerEvent = "stall"
	plannerEventCooldownExpired plannerEvent = "cooldown_expired"
	plannerEventExhausted       plannerEvent = "exhausted"
	plannerEventRecover         plannerEvent = "recover"
)

type plannerTransitionResult struct {
	nextState      plannerState
	chosen         string
	reason         string
	cooldown       time.Duration
	preserveStreak bool
}

func isPlannerEscalationStrategy(strategy string) bool {
	switch strategy {
	case plannerStrategyFrag, plannerStrategyFragTCP, plannerStrategyShard, plannerStrategyCombo:
		return true
	default:
		return false
	}
}

func isPlannerOpenerStrategy(strategy string) bool {
	return strategy == plannerStrategyDecoy
}

func stallCooldownDuration(strategy string, longCD, otherCD time.Duration) time.Duration {
	if isPlannerLongCooldownStrategy(strategy) {
		return longCD
	}
	if strategy != plannerStrategyDecoy && otherCD > 0 {
		return otherCD
	}
	return 0
}

// nextPlannerTransition models the explicit DpiEvasion planner state machine:
//   - cold_start always opens with decoy (frag/frag_tcp/shard/combo are never seeded first)
//   - escalation selects from frag/frag_tcp/shard/combo only
//   - stall moves escalation strategies into cooldown (10m shard/combo, 2m other non-decoy)
//   - short_clean_close preserves win streak and never triggers escalation/cooldown
//   - fallback_plain is entered only when no eligible escalation candidate remains
//   - recovery returns to decoy opener after cooldown expiry or forgive
func nextPlannerTransition(
	state plannerState,
	event plannerEvent,
	currentStrategy string,
	hasEligibleEscalation bool,
	cooledDown bool,
	longCD, otherCD time.Duration,
) plannerTransitionResult {
	switch state {
	case plannerStateColdStart:
		switch event {
		case plannerEventStart:
			return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "cold_start"}
		case plannerEventWin:
			return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "seeded_winner"}
		case plannerEventShortCleanClose:
			return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "short_clean_close", preserveStreak: true}
		case plannerEventHandshakeFail, plannerEventStall:
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventExhausted:
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventRecover, plannerEventCooldownExpired:
			return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "cold_start"}
		}

	case plannerStateEscalation:
		switch event {
		case plannerEventStart:
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventWin:
			return plannerTransitionResult{nextState: plannerStateEscalation, chosen: currentStrategy, reason: "score_order"}
		case plannerEventShortCleanClose:
			return plannerTransitionResult{nextState: plannerStateEscalation, chosen: currentStrategy, reason: "short_clean_close", preserveStreak: true}
		case plannerEventStall:
			cd := stallCooldownDuration(currentStrategy, longCD, otherCD)
			if cd > 0 {
				return plannerTransitionResult{nextState: plannerStateCooldown, cooldown: cd, reason: "stall_cooldown"}
			}
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventHandshakeFail:
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventExhausted:
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventRecover, plannerEventCooldownExpired:
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "recovered"}
		}

	case plannerStateCooldown:
		switch event {
		case plannerEventStart:
			if cooledDown {
				return plannerTransitionResult{nextState: plannerStateCooldown, reason: "cooldown"}
			}
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "recovered"}
		case plannerEventCooldownExpired:
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "recovered"}
		case plannerEventRecover:
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "recovered"}
		case plannerEventShortCleanClose:
			return plannerTransitionResult{nextState: plannerStateCooldown, reason: "short_clean_close", preserveStreak: true}
		case plannerEventExhausted:
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventWin:
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "recovered"}
		case plannerEventHandshakeFail, plannerEventStall:
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		}

	case plannerStateFallbackPlain:
		switch event {
		case plannerEventStart, plannerEventHandshakeFail, plannerEventStall, plannerEventExhausted:
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "fallback_plain"}
		case plannerEventShortCleanClose:
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "short_clean_close", preserveStreak: true}
		case plannerEventCooldownExpired, plannerEventRecover, plannerEventWin:
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "recovered"}
		}

	case plannerStateRecovery:
		switch event {
		case plannerEventStart, plannerEventRecover, plannerEventCooldownExpired:
			return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "cold_start"}
		case plannerEventWin:
			return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "seeded_winner"}
		case plannerEventShortCleanClose:
			return plannerTransitionResult{nextState: plannerStateRecovery, chosen: plannerStrategyDecoy, reason: "short_clean_close", preserveStreak: true}
		case plannerEventHandshakeFail, plannerEventStall:
			if hasEligibleEscalation {
				return plannerTransitionResult{nextState: plannerStateEscalation, reason: "escalated"}
			}
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		case plannerEventExhausted:
			return plannerTransitionResult{nextState: plannerStateFallbackPlain, chosen: plannerStrategyPlain, reason: "all_cooled"}
		}
	}

	return plannerTransitionResult{nextState: plannerStateColdStart, chosen: plannerStrategyDecoy, reason: "cold_start"}
}

var plannerDefaultLadder = []string{
	plannerStrategyDecoy,
	plannerStrategyFrag,
	plannerStrategyFragTCP,
	plannerStrategyShard,
	plannerStrategyCombo,
	plannerStrategyMD5,
	plannerStrategyPlain,
}

type plannerStrategyScore struct {
	wins            float64
	fails           float64
	stallFails      float64
	consecutiveWins int
	lastOutcome     string
	lastUpdated     time.Time
	lastStallAt     time.Time
	cooldownUntil   time.Time
}

func (s *plannerStrategyScore) score() float64 {
	return s.wins - s.fails - 2.0*s.stallFails
}

func (s *plannerStrategyScore) hasSignal() bool {
	return s.wins > plannerScoreEpsilon || s.fails > plannerScoreEpsilon || s.stallFails > plannerScoreEpsilon
}

func (s *plannerStrategyScore) inCooldown(now time.Time) bool {
	return !s.cooldownUntil.IsZero() && now.Before(s.cooldownUntil)
}

type plannerBucket struct {
	strategies map[string]*plannerStrategyScore
	lastAccess time.Time
}

type dpiPlanner struct {
	mu                 sync.Mutex
	entries            map[string]*plannerBucket
	maxEntries         int
	halfLife           time.Duration
	stallCooldownLong  time.Duration
	stallCooldownOther time.Duration
	stallSeedGuard     time.Duration
	seedMinConsecWins  int
	nowFn              func() time.Time
}

func newDpiPlanner() *dpiPlanner {
	return &dpiPlanner{
		entries:            make(map[string]*plannerBucket),
		maxEntries:         plannerMaxEntries,
		halfLife:           plannerHalfLife,
		stallCooldownLong:  plannerStallCooldownLong,
		stallCooldownOther: plannerStallCooldownOth,
		stallSeedGuard:     plannerStallSeedGuard,
		seedMinConsecWins:  plannerSeedMinConsecWins,
		nowFn:              time.Now,
	}
}

var dpiEvasionPlanner = newDpiPlanner()

func plannerStrategyForDrop(drop string) string {
	switch drop {
	case "ttl", "ipopt", "decoy":
		return plannerStrategyDecoy
	case "frag":
		return plannerStrategyFrag
	case "frag_tcp":
		return plannerStrategyFragTCP
	case "shard":
		return plannerStrategyShard
	case "combo":
		return plannerStrategyCombo
	case "md5":
		return plannerStrategyMD5
	case "plain":
		return plannerStrategyPlain
	default:
		return ""
	}
}

func plannerFamily(ipv6 bool) string {
	if ipv6 {
		return "v6"
	}
	return "v4"
}

func makePlannerKey(iface, netType, host string, ipv6 bool) string {
	if iface == "" {
		iface = "-"
	}
	if netType == "" {
		netType = "-"
	}
	if host == "" {
		host = "-"
	}
	return iface + "|" + netType + "|" + host + "|" + plannerFamily(ipv6)
}

func currentPlannerKey(host string, ipv6 bool) string {
	_, iface, netType := currentNetContext()
	return makePlannerKey(iface, netType, host, ipv6)
}

// plannerKeyHash returns a short non-reversible hash so logs never emit raw IPs or SNIs.
func plannerKeyHash(key string) string {
	h := fnv.New32a()
	_, _ = h.Write([]byte(key))
	return fmt.Sprintf("%08x", h.Sum32())
}

func isPlannerStallGuardedStrategy(strategy string) bool {
	return strategy == plannerStrategyFrag || strategy == plannerStrategyShard || strategy == plannerStrategyCombo
}

func isPlannerLongCooldownStrategy(strategy string) bool {
	return strategy == plannerStrategyShard || strategy == plannerStrategyCombo
}

// classifyPlannerOutcome maps connection termination signals into planner outcomes:
//   - win: sustained progress verified
//   - handshake_fail: alert, decoy reached server, or non-real error
//   - stall: match=real but rx below sustained tier at verdict/close
//   - short_clean_close: clean close without error/alert/reached and not a stall (not a fail)
func classifyPlannerOutcome(match string, rx, tx, sustainedRx, sustainedTx int64, worked, reached, sawAlert, hasErr bool) string {
	if worked {
		return plannerOutcomeWin
	}
	if sawAlert || reached {
		return plannerOutcomeHandshakeFail
	}
	if match == "real" {
		if rx < sustainedRx {
			return plannerOutcomeStall
		}
		if !hasErr {
			return plannerOutcomeWin
		}
		return plannerOutcomeShortCleanClose
	}
	if hasErr {
		return plannerOutcomeHandshakeFail
	}
	return plannerOutcomeShortCleanClose
}

func (p *dpiPlanner) now() time.Time {
	if p != nil && p.nowFn != nil {
		return p.nowFn()
	}
	return time.Now()
}

func (p *dpiPlanner) reset() {
	if p == nil {
		return
	}
	p.mu.Lock()
	clear(p.entries)
	p.mu.Unlock()
}

func (p *dpiPlanner) decayLocked(s *plannerStrategyScore, now time.Time) {
	if s == nil || s.lastUpdated.IsZero() {
		if s != nil {
			s.lastUpdated = now
		}
		return
	}
	dt := now.Sub(s.lastUpdated)
	if dt <= 0 {
		return
	}
	if p.halfLife > 0 {
		factor := math.Pow(0.5, dt.Seconds()/p.halfLife.Seconds())
		s.wins *= factor
		s.fails *= factor
		s.stallFails *= factor
		if s.wins < plannerScoreEpsilon {
			s.wins = 0
		}
		if s.fails < plannerScoreEpsilon {
			s.fails = 0
		}
		if s.stallFails < plannerScoreEpsilon {
			s.stallFails = 0
		}
		if dt >= 2*p.halfLife {
			s.consecutiveWins = 0
		}
	}
	s.lastUpdated = now
}

func (p *dpiPlanner) evictOldestLocked() {
	if p.maxEntries <= 0 || len(p.entries) < p.maxEntries {
		return
	}
	var oldestKey string
	var oldestTime time.Time
	first := true
	for k, b := range p.entries {
		if first || b.lastAccess.Before(oldestTime) {
			oldestKey = k
			oldestTime = b.lastAccess
			first = false
		}
	}
	if oldestKey != "" {
		delete(p.entries, oldestKey)
	}
}

func (p *dpiPlanner) getOrCreateBucketLocked(key string, now time.Time) *plannerBucket {
	if b, ok := p.entries[key]; ok {
		b.lastAccess = now
		return b
	}
	p.evictOldestLocked()
	b := &plannerBucket{
		strategies: make(map[string]*plannerStrategyScore),
		lastAccess: now,
	}
	p.entries[key] = b
	return b
}

func (p *dpiPlanner) getOrCreateStrategyLocked(b *plannerBucket, strategy string, now time.Time) *plannerStrategyScore {
	if s, ok := b.strategies[strategy]; ok {
		p.decayLocked(s, now)
		return s
	}
	s := &plannerStrategyScore{
		lastOutcome: plannerOutcomeNone,
		lastUpdated: now,
	}
	b.strategies[strategy] = s
	return s
}

func (p *dpiPlanner) activeCooldownsLocked(b *plannerBucket, now time.Time) int {
	if b == nil {
		return 0
	}
	count := 0
	for _, s := range b.strategies {
		if s != nil && s.inCooldown(now) {
			count++
		}
	}
	return count
}

func (p *dpiPlanner) recordOutcome(key, strategy, outcome string) {
	if p == nil || key == "" || strategy == "" || outcome == "" || outcome == plannerOutcomeNone {
		return
	}
	now := p.now()
	p.mu.Lock()
	defer p.mu.Unlock()
	b := p.getOrCreateBucketLocked(key, now)
	s := p.getOrCreateStrategyLocked(b, strategy, now)
	switch outcome {
	case plannerOutcomeWin:
		s.wins += 1.0
		s.consecutiveWins++
		s.lastOutcome = plannerOutcomeWin
	case plannerOutcomeHandshakeFail:
		s.fails += 1.0
		s.consecutiveWins = 0
		s.lastOutcome = plannerOutcomeHandshakeFail
	case plannerOutcomeStall:
		s.fails += 1.0
		s.stallFails += 1.0
		s.consecutiveWins = 0
		s.lastOutcome = plannerOutcomeStall
		s.lastStallAt = now
		if cd := stallCooldownDuration(strategy, p.stallCooldownLong, p.stallCooldownOther); cd > 0 {
			s.cooldownUntil = now.Add(cd)
		}
	case plannerOutcomeShortCleanClose:
		// Short clean close is NOT a fail: preserve counters, streak, and cooldown.
		s.lastOutcome = plannerOutcomeShortCleanClose
	}
}

func (p *dpiPlanner) isCoolingDown(key, strategy string) bool {
	if p == nil || key == "" || strategy == "" {
		return false
	}
	now := p.now()
	p.mu.Lock()
	defer p.mu.Unlock()
	b, ok := p.entries[key]
	if !ok {
		return false
	}
	s, ok := b.strategies[strategy]
	if !ok {
		return false
	}
	return s.inCooldown(now)
}

// decoyFailureState reports whether decoy has recorded a failure (not merely
// a cold start or short clean close) for key, returning plannerStateEscalation
// when escalation-only experiments (such as bounded dial race) are eligible.
func (p *dpiPlanner) decoyFailureState(key string) (plannerState, bool) {
	if p == nil || key == "" {
		return plannerStateColdStart, false
	}
	now := p.now()
	p.mu.Lock()
	defer p.mu.Unlock()
	b, ok := p.entries[key]
	if !ok {
		return plannerStateColdStart, false
	}
	s, ok := b.strategies[plannerStrategyDecoy]
	if !ok {
		return plannerStateColdStart, false
	}
	p.decayLocked(s, now)
	if s.fails > plannerScoreEpsilon || s.stallFails > plannerScoreEpsilon {
		return plannerStateEscalation, true
	}
	return plannerStateColdStart, false
}

func ladderIndex(ladder []string, strategy string) int {
	for i, s := range ladder {
		if s == strategy {
			return i
		}
	}
	for i, s := range plannerDefaultLadder {
		if s == strategy {
			return len(ladder) + i
		}
	}
	return len(ladder) + len(plannerDefaultLadder)
}

// seedWinner returns a strategy to seed first on a fresh host entry ONLY when:
//   - it has >= seedMinConsecWins (3) consecutive worked() on the exact same key,
//   - it is not currently in cooldown, and
//   - for frag/shard/combo, it has no recent stall within stallSeedGuard (decoy always allowed).
func (p *dpiPlanner) seedWinner(key string, candidates []string) (chosen string, reason string, activeCD int, ok bool) {
	if p == nil || key == "" || len(candidates) == 0 {
		return "", "cold_start", 0, false
	}
	now := p.now()
	p.mu.Lock()
	defer p.mu.Unlock()
	b, exists := p.entries[key]
	if !exists {
		return "", "cold_start", 0, false
	}
	b.lastAccess = now
	activeCD = p.activeCooldownsLocked(b, now)

	type scored struct {
		name  string
		score float64
		idx   int
	}
	var eligible []scored
	for i, strat := range candidates {
		s, sok := b.strategies[strat]
		if !sok {
			continue
		}
		p.decayLocked(s, now)
		if s.inCooldown(now) {
			continue
		}
		if s.consecutiveWins < p.seedMinConsecWins {
			continue
		}
		if isPlannerStallGuardedStrategy(strat) && !s.lastStallAt.IsZero() && now.Sub(s.lastStallAt) < p.stallSeedGuard {
			continue
		}
		eligible = append(eligible, scored{name: strat, score: s.score(), idx: i})
	}
	if len(eligible) == 0 {
		return "", "cold_start", activeCD, false
	}
	sort.Slice(eligible, func(i, j int) bool {
		if math.Abs(eligible[i].score-eligible[j].score) > plannerScoreEpsilon {
			return eligible[i].score > eligible[j].score
		}
		return eligible[i].idx < eligible[j].idx
	})
	return eligible[0].name, "seeded_winner", activeCD, true
}

// pickEscalation chooses the next strategy from candidates using planner scores,
// skipping cooled-down strategies and breaking ties strictly by ladder order.
func (p *dpiPlanner) pickEscalation(key string, candidates []string, ladder []string) (chosen string, reason string, activeCD int) {
	if p == nil || len(candidates) == 0 {
		return "", "none", 0
	}
	if len(ladder) == 0 {
		ladder = candidates
	}
	now := p.now()
	p.mu.Lock()
	defer p.mu.Unlock()
	b, exists := p.entries[key]
	if !exists {
		return candidates[0], "ladder_tiebreak", 0
	}
	b.lastAccess = now
	activeCD = p.activeCooldownsLocked(b, now)

	type scored struct {
		name      string
		score     float64
		hasSignal bool
		idx       int
	}
	var eligible []scored
	anySignal := false
	for _, strat := range candidates {
		s, sok := b.strategies[strat]
		var sc float64
		var sig bool
		if sok {
			p.decayLocked(s, now)
			if s.inCooldown(now) {
				continue
			}
			sc = s.score()
			sig = s.hasSignal()
			if sig {
				anySignal = true
			}
		}
		eligible = append(eligible, scored{
			name:      strat,
			score:     sc,
			hasSignal: sig,
			idx:       ladderIndex(ladder, strat),
		})
	}
	if len(eligible) == 0 {
		return "", "all_cooled", activeCD
	}
	sort.Slice(eligible, func(i, j int) bool {
		if math.Abs(eligible[i].score-eligible[j].score) > plannerScoreEpsilon {
			return eligible[i].score > eligible[j].score
		}
		return eligible[i].idx < eligible[j].idx
	})
	reason = "ladder_tiebreak"
	if anySignal && len(eligible) > 1 && math.Abs(eligible[0].score-eligible[1].score) > plannerScoreEpsilon {
		reason = "score_order"
	} else if anySignal && eligible[0].hasSignal {
		reason = "score_order"
	}
	return eligible[0].name, reason, activeCD
}

// logDecision emits a Debug-only comp=planner log line containing only key hash,
// chosen strategy, reason, and active cooldown count (never SNI or IP values).
func (p *dpiPlanner) logDecision(key, chosen, reason string, activeCD int) {
	if chosen == "" {
		chosen = "-"
	}
	if reason == "" {
		reason = "-"
	}
	logDpiEvasionDiag("planner", "key=%s chosen=%s reason=%s cooldowns=%d",
		plannerKeyHash(key), chosen, reason, activeCD)
}

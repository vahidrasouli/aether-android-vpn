//go:build linux

package internet

import (
	"math"
	"testing"
	"time"
)

func TestDpiEvasionPlannerOutcomeClassification(t *testing.T) {
	const sustRx int64 = 4096
	const sustTx int64 = 2048

	// Worked always classifies as win.
	if got := classifyPlannerOutcome("real", sustRx, sustTx, sustRx, sustTx, true, false, false, false); got != plannerOutcomeWin {
		t.Fatalf("worked -> got %q want %q", got, plannerOutcomeWin)
	}
	// match=real with rx below sustained tier at verdict/close -> stall.
	if got := classifyPlannerOutcome("real", sustRx-1, 1024, sustRx, sustTx, false, false, false, false); got != plannerOutcomeStall {
		t.Fatalf("match=real low rx no err -> got %q want %q", got, plannerOutcomeStall)
	}
	if got := classifyPlannerOutcome("real", 512, 512, sustRx, sustTx, false, false, false, true); got != plannerOutcomeStall {
		t.Fatalf("match=real low rx with err -> got %q want %q", got, plannerOutcomeStall)
	}
	// Alert or reached -> handshake_fail (even if match=real).
	if got := classifyPlannerOutcome("real", 0, 0, sustRx, sustTx, false, false, true, true); got != plannerOutcomeHandshakeFail {
		t.Fatalf("alert -> got %q want %q", got, plannerOutcomeHandshakeFail)
	}
	if got := classifyPlannerOutcome("decoy", 0, 0, sustRx, sustTx, false, true, false, false); got != plannerOutcomeHandshakeFail {
		t.Fatalf("reached -> got %q want %q", got, plannerOutcomeHandshakeFail)
	}
	// Non-real with error -> handshake_fail.
	if got := classifyPlannerOutcome("neither", 0, 0, sustRx, sustTx, false, false, false, true); got != plannerOutcomeHandshakeFail {
		t.Fatalf("non-real err -> got %q want %q", got, plannerOutcomeHandshakeFail)
	}
	// Short clean close (no err, no alert, not reached, non-real) -> not a fail.
	if got := classifyPlannerOutcome("", 0, 0, sustRx, sustTx, false, false, false, false); got != plannerOutcomeShortCleanClose {
		t.Fatalf("short clean close -> got %q want %q", got, plannerOutcomeShortCleanClose)
	}
	// b274 device evidence: match=real + clean close + rx>=4096 -> win.
	if got := classifyPlannerOutcome("real", 4463, 2292, sustRx, sustTx, false, false, false, false); got != plannerOutcomeWin {
		t.Fatalf("rx=4463 tx=2292 match=real clean close -> got %q want %q", got, plannerOutcomeWin)
	}
	if got := classifyPlannerOutcome("real", 5983, 6052, sustRx, sustTx, false, false, false, false); got != plannerOutcomeWin {
		t.Fatalf("rx=5983 tx=6052 match=real clean close -> got %q want %q", got, plannerOutcomeWin)
	}
}

func TestDpiEvasionPlannerShortCleanCloseNotAFail(t *testing.T) {
	p := newDpiPlanner()
	now := time.Date(2026, 12, 28, 12, 0, 0, 0, time.UTC)
	p.nowFn = func() time.Time { return now }
	key := makePlannerKey("wlan0", "wifi", "1.2.3.4", false)

	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeShortCleanClose)
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)

	p.mu.Lock()
	s := p.entries[key].strategies[plannerStrategyDecoy]
	p.mu.Unlock()

	if s.fails != 0 || s.stallFails != 0 {
		t.Fatalf("short clean close must not increment fails: fails=%v stallFails=%v", s.fails, s.stallFails)
	}
	if s.consecutiveWins != 3 {
		t.Fatalf("short clean close must preserve consecutive win streak: got %d want 3", s.consecutiveWins)
	}
	if _, _, _, ok := p.seedWinner(key, []string{plannerStrategyDecoy}); !ok {
		t.Fatalf("expected decoy to seed after 3 wins interleaved with short clean close")
	}
}

func TestDpiEvasionPlannerCooldownSkipAndExpiry(t *testing.T) {
	p := newDpiPlanner()
	now := time.Date(2026, 12, 28, 12, 0, 0, 0, time.UTC)
	p.nowFn = func() time.Time { return now }
	key := makePlannerKey("wlan0", "wifi", "1.2.3.4", false)
	otherKey := makePlannerKey("rmnet0", "cellular", "1.2.3.4", false)

	// Stall on shard and combo => long cooldown for that key only.
	p.recordOutcome(key, plannerStrategyShard, plannerOutcomeStall)
	p.recordOutcome(key, plannerStrategyCombo, plannerOutcomeStall)

	if !p.isCoolingDown(key, plannerStrategyShard) || !p.isCoolingDown(key, plannerStrategyCombo) {
		t.Fatalf("expected shard and combo in cooldown after stall")
	}
	if p.isCoolingDown(otherKey, plannerStrategyShard) {
		t.Fatalf("cooldown must be scoped per iface|netType|host|family key")
	}

	ladder := []string{plannerStrategyShard, plannerStrategyCombo, plannerStrategyMD5}
	chosen, _, activeCD := p.pickEscalation(key, ladder, ladder)
	if chosen != plannerStrategyMD5 {
		t.Fatalf("expected cooled shard/combo skipped -> md5, got %q", chosen)
	}
	if activeCD != 2 {
		t.Fatalf("expected activeCD=2, got %d", activeCD)
	}

	// Still cooled down before expiry.
	now = now.Add(plannerStallCooldownLong - time.Second)
	if !p.isCoolingDown(key, plannerStrategyShard) {
		t.Fatalf("shard should still be in cooldown 1s before expiry")
	}

	// Expired after stallCooldownLong.
	now = now.Add(2 * time.Second)
	if p.isCoolingDown(key, plannerStrategyShard) || p.isCoolingDown(key, plannerStrategyCombo) {
		t.Fatalf("expected shard and combo cooldowns expired")
	}
	_, _, activeCD = p.pickEscalation(key, ladder, ladder)
	if activeCD != 0 {
		t.Fatalf("expected activeCD=0 after expiry, got %d", activeCD)
	}
}

func TestDpiEvasionPlannerSeedingGuardrails(t *testing.T) {
	p := newDpiPlanner()
	now := time.Date(2026, 12, 28, 12, 0, 0, 0, time.UTC)
	p.nowFn = func() time.Time { return now }
	key := makePlannerKey("wlan0", "wifi", "5.6.7.8", false)
	cands := []string{plannerStrategyDecoy, plannerStrategyFrag, plannerStrategyFragTCP, plannerStrategyShard, plannerStrategyCombo}

	// Cold start: < 3 consecutive wins must NOT seed.
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)
	if _, _, _, ok := p.seedWinner(key, cands); ok {
		t.Fatalf("must not seed with only 2 consecutive wins")
	}

	// 3rd consecutive win allows decoy to seed.
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)
	if got, reason, _, ok := p.seedWinner(key, cands); !ok || got != plannerStrategyDecoy || reason != "seeded_winner" {
		t.Fatalf("expected decoy seeded_winner after 3 wins, got (%q,%q,%v)", got, reason, ok)
	}

	// Stall on decoy resets streak, then 3 new consecutive wins allow decoy again (always allowed).
	p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeStall)
	if _, _, _, ok := p.seedWinner(key, []string{plannerStrategyDecoy}); ok {
		t.Fatalf("stall must reset streak and never immediately seed")
	}
	for i := 0; i < 3; i++ {
		p.recordOutcome(key, plannerStrategyDecoy, plannerOutcomeWin)
	}
	if got, _, _, ok := p.seedWinner(key, []string{plannerStrategyDecoy}); !ok || got != plannerStrategyDecoy {
		t.Fatalf("decoy must be allowed to seed after 3 fresh wins even with recent stall")
	}

	// Stall on shard/combo/frag prevents seeding even after cooldown expires and 3 consecutive wins within stallSeedGuard.
	for _, strat := range []string{plannerStrategyFrag, plannerStrategyShard, plannerStrategyCombo} {
		k := makePlannerKey("wlan0", "wifi", "9.9.9."+strat, false)
		p.recordOutcome(k, strat, plannerOutcomeStall)
		now = now.Add(plannerStallCooldownLong + time.Second)
		for i := 0; i < 3; i++ {
			p.recordOutcome(k, strat, plannerOutcomeWin)
		}
		if _, _, _, ok := p.seedWinner(k, []string{strat}); ok {
			t.Fatalf("%s must not seed with a recent stall within guard window", strat)
		}
	}
}

func TestDpiEvasionPlannerDecayAndBounds(t *testing.T) {
	p := newDpiPlanner()
	p.maxEntries = 4
	now := time.Date(2026, 12, 28, 12, 0, 0, 0, time.UTC)
	p.nowFn = func() time.Time { return now }

	// Decay test: after one half-life, wins/fails halve.
	k0 := makePlannerKey("wlan0", "wifi", "10.0.0.0", false)
	for i := 0; i < 4; i++ {
		p.recordOutcome(k0, plannerStrategyDecoy, plannerOutcomeWin)
	}
	now = now.Add(plannerHalfLife)
	p.mu.Lock()
	s := p.entries[k0].strategies[plannerStrategyDecoy]
	p.decayLocked(s, now)
	gotWins := s.wins
	p.mu.Unlock()
	if math.Abs(gotWins-2.0) > 0.01 {
		t.Fatalf("expected decayed wins ~2.0 after 1 halfLife, got %v", gotWins)
	}

	// Bounds test: inserting > maxEntries evicts oldest entries.
	for i := 1; i <= 6; i++ {
		now = now.Add(time.Second)
		k := makePlannerKey("wlan0", "wifi", "10.0.0."+string(rune('0'+i)), false)
		p.recordOutcome(k, plannerStrategyDecoy, plannerOutcomeWin)
	}
	p.mu.Lock()
	size := len(p.entries)
	_, hasOldest := p.entries[k0]
	p.mu.Unlock()
	if size > p.maxEntries {
		t.Fatalf("planner exceeded maxEntries: got %d want <= %d", size, p.maxEntries)
	}
	if hasOldest {
		t.Fatalf("expected oldest entry evicted when bounded size exceeded")
	}
}

func TestDpiEvasionPlannerLadderTieBreakUnchanged(t *testing.T) {
	p := newDpiPlanner()
	key := makePlannerKey("wlan0", "wifi", "2.2.2.2", false)
	ladder := []string{plannerStrategyFrag, plannerStrategyFragTCP, plannerStrategyShard, plannerStrategyCombo, plannerStrategyMD5}

	chosen, reason, activeCD := p.pickEscalation(key, ladder, ladder)
	if chosen != plannerStrategyFrag || reason != "ladder_tiebreak" || activeCD != 0 {
		t.Fatalf("no scores must keep ladder order verbatim: got (%q,%q,%d)", chosen, reason, activeCD)
	}

	// When a later strategy has a strictly better score, it wins over tie-break.
	p.recordOutcome(key, plannerStrategyFrag, plannerOutcomeHandshakeFail)
	p.recordOutcome(key, plannerStrategyMD5, plannerOutcomeWin)
	chosen, reason, _ = p.pickEscalation(key, ladder, ladder)
	if chosen != plannerStrategyMD5 || reason != "score_order" {
		t.Fatalf("expected higher-scoring md5 to win, got (%q,%q)", chosen, reason)
	}
}

func TestDpiEvasionPlannerForcedBypass(t *testing.T) {
	dpiEvasionPlanner.reset()
	key := currentPlannerKey("1.1.1.1", false)
	c := &decoySniConn{
		host:          "1.1.1.1",
		allowFallback: true,
		tuning: dpiEvasionTuning{
			forceStrategy: dpiForceStrategyShard,
		},
	}
	att := &decoyAttempt{host: "1.1.1.1", drop: "shard", path: "shard"}
	c.lastMatch.Store("real")
	c.rxBytes.Store(100)
	c.recordPlannerOutcome(att, true)

	dpiEvasionPlanner.mu.Lock()
	_, recorded := dpiEvasionPlanner.entries[key]
	dpiEvasionPlanner.mu.Unlock()
	if recorded {
		t.Fatalf("forced strategy must bypass planner recording entirely")
	}
	if dpiEvasionPlanner.isCoolingDown(key, plannerStrategyShard) {
		t.Fatalf("forced strategy must not create planner cooldown")
	}
}

func TestDpiEvasionShortCleanRealCloseIsWinNoEscalation(t *testing.T) {
	cases := []struct {
		name string
		rx   int64
		tx   int64
		host string
	}{
		{"b274_short_4463_2292", 4463, 2292, "198.51.100.11"},
		{"b274_short_5983_6052", 5983, 6052, "198.51.100.12"},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			dpiEvasionDropCache.reset()
			dpiEvasionPlanner.reset()
			c := &decoySniConn{
				host:          tc.host,
				allowFallback: true,
				openedAt:      time.Now().Add(-300 * time.Millisecond),
			}
			att := &decoyAttempt{host: tc.host, sni: "example.com", drop: "ttl", ttl: 10, hops: 14}
			c.attempt.Store(att)
			c.handshakeConfirmed.Store(true)
			c.lastMatch.Store("real")
			c.rxBytes.Store(tc.rx)
			c.txBytes.Store(tc.tx)

			_ = c.Close()

			if !c.workedRecorded.Load() || !c.shortCleanWin.Load() {
				t.Fatalf("expected short clean real close (rx=%d tx=%d) to record win", tc.rx, tc.tx)
			}
			if c.sslFailLogged.Load() || c.failureRecorded.Load() {
				t.Fatalf("short clean real close must not log ssl-fail or record failure")
			}
			if bypass, reason := dpiEvasionDropCache.shouldBypassPlain(tc.host, "auto"); bypass {
				t.Fatalf("short clean real close must not trigger fallback-plain (%s)", reason)
			}
			pKey := currentPlannerKey(tc.host, false)
			dpiEvasionPlanner.mu.Lock()
			s := dpiEvasionPlanner.entries[pKey].strategies[plannerStrategyDecoy]
			dpiEvasionPlanner.mu.Unlock()
			if s.wins < 1 || s.fails != 0 || s.stallFails != 0 || s.lastOutcome != plannerOutcomeWin {
				t.Fatalf("planner must record win only: wins=%v fails=%v stallFails=%v last=%q",
					s.wins, s.fails, s.stallFails, s.lastOutcome)
			}
		})
	}
}

func TestDpiEvasionPlannerColdStartAlwaysDecoyNeverFrag(t *testing.T) {
	dc := newTTLCache(dpiEvasionDropCacheMax)
	dpiEvasionPlanner.reset()
	host := "203.0.113.42"
	_, iface, netType := currentNetContext()
	pKey := makePlannerKey(iface, netType, host, false)

	// Even if frag/shard/combo have >=3 consecutive wins, cold_start MUST still choose decoy (ttl).
	for _, strat := range []string{plannerStrategyFrag, plannerStrategyShard, plannerStrategyCombo} {
		for i := 0; i < 4; i++ {
			dpiEvasionPlanner.recordOutcome(pKey, strat, plannerOutcomeWin)
		}
	}
	drop, _, _ := dc.pickDropWithHopsForSNIMode(host, "example.com", "auto", 10, false, true, true)
	if drop != "ttl" {
		t.Fatalf("cold_start must always choose decoy (ttl), never %q", drop)
	}
}

func TestDpiEvasionPlannerStateMachineTransitions(t *testing.T) {
	const (
		longCD  = plannerStallCooldownLong
		otherCD = plannerStallCooldownOth
	)
	cases := []struct {
		name            string
		state           plannerState
		event           plannerEvent
		strategy        string
		hasEscalation   bool
		cooledDown      bool
		wantState       plannerState
		wantChosen      string
		wantReason      string
		wantCooldown    time.Duration
		wantKeepStreak  bool
	}{
		{
			name:          "cold_start_opens_with_decoy",
			state:         plannerStateColdStart,
			event:         plannerEventStart,
			strategy:      plannerStrategyDecoy,
			hasEscalation: true,
			wantState:     plannerStateColdStart,
			wantChosen:    plannerStrategyDecoy,
			wantReason:    "cold_start",
		},
		{
			name:          "cold_start_win_seeds_decoy_only",
			state:         plannerStateColdStart,
			event:         plannerEventWin,
			strategy:      plannerStrategyFrag,
			hasEscalation: true,
			wantState:     plannerStateColdStart,
			wantChosen:    plannerStrategyDecoy,
			wantReason:    "seeded_winner",
		},
		{
			name:           "cold_start_short_clean_close_preserves_streak",
			state:          plannerStateColdStart,
			event:          plannerEventShortCleanClose,
			strategy:       plannerStrategyDecoy,
			hasEscalation:  true,
			wantState:      plannerStateColdStart,
			wantChosen:     plannerStrategyDecoy,
			wantReason:     "short_clean_close",
			wantKeepStreak: true,
		},
		{
			name:          "cold_start_fail_escalates_when_eligible",
			state:         plannerStateColdStart,
			event:         plannerEventHandshakeFail,
			strategy:      plannerStrategyDecoy,
			hasEscalation: true,
			wantState:     plannerStateEscalation,
			wantReason:    "escalated",
		},
		{
			name:          "cold_start_fail_fallback_plain_when_none_eligible",
			state:         plannerStateColdStart,
			event:         plannerEventHandshakeFail,
			strategy:      plannerStrategyDecoy,
			hasEscalation: false,
			wantState:     plannerStateFallbackPlain,
			wantChosen:    plannerStrategyPlain,
			wantReason:    "all_cooled",
		},
		{
			name:          "escalation_stall_shard_long_cooldown",
			state:         plannerStateEscalation,
			event:         plannerEventStall,
			strategy:      plannerStrategyShard,
			hasEscalation: true,
			wantState:     plannerStateCooldown,
			wantCooldown:  longCD,
			wantReason:    "stall_cooldown",
		},
		{
			name:          "escalation_stall_combo_long_cooldown",
			state:         plannerStateEscalation,
			event:         plannerEventStall,
			strategy:      plannerStrategyCombo,
			hasEscalation: true,
			wantState:     plannerStateCooldown,
			wantCooldown:  longCD,
			wantReason:    "stall_cooldown",
		},
		{
			name:          "escalation_stall_frag_other_cooldown",
			state:         plannerStateEscalation,
			event:         plannerEventStall,
			strategy:      plannerStrategyFrag,
			hasEscalation: true,
			wantState:     plannerStateCooldown,
			wantCooldown:  otherCD,
			wantReason:    "stall_cooldown",
		},
		{
			name:          "escalation_stall_frag_tcp_other_cooldown",
			state:         plannerStateEscalation,
			event:         plannerEventStall,
			strategy:      plannerStrategyFragTCP,
			hasEscalation: true,
			wantState:     plannerStateCooldown,
			wantCooldown:  otherCD,
			wantReason:    "stall_cooldown",
		},
		{
			name:          "escalation_exhausted_enters_fallback_plain",
			state:         plannerStateEscalation,
			event:         plannerEventExhausted,
			strategy:      plannerStrategyCombo,
			hasEscalation: false,
			wantState:     plannerStateFallbackPlain,
			wantChosen:    plannerStrategyPlain,
			wantReason:    "all_cooled",
		},
		{
			name:           "escalation_short_clean_close_preserves_streak",
			state:          plannerStateEscalation,
			event:          plannerEventShortCleanClose,
			strategy:       plannerStrategyFrag,
			hasEscalation:  true,
			wantState:      plannerStateEscalation,
			wantChosen:     plannerStrategyFrag,
			wantReason:     "short_clean_close",
			wantKeepStreak: true,
		},
		{
			name:       "cooldown_active_stays_in_cooldown",
			state:      plannerStateCooldown,
			event:      plannerEventStart,
			strategy:   plannerStrategyShard,
			cooledDown: true,
			wantState:  plannerStateCooldown,
			wantReason: "cooldown",
		},
		{
			name:          "cooldown_expired_recovers_to_decoy",
			state:         plannerStateCooldown,
			event:         plannerEventCooldownExpired,
			strategy:      plannerStrategyShard,
			hasEscalation: false,
			wantState:     plannerStateRecovery,
			wantChosen:    plannerStrategyDecoy,
			wantReason:    "recovered",
		},
		{
			name:       "fallback_plain_start_stays_plain",
			state:      plannerStateFallbackPlain,
			event:      plannerEventStart,
			strategy:   plannerStrategyPlain,
			wantState:  plannerStateFallbackPlain,
			wantChosen: plannerStrategyPlain,
			wantReason: "fallback_plain",
		},
		{
			name:       "fallback_plain_recover_returns_to_decoy",
			state:      plannerStateFallbackPlain,
			event:      plannerEventRecover,
			strategy:   plannerStrategyPlain,
			wantState:  plannerStateRecovery,
			wantChosen: plannerStrategyDecoy,
			wantReason: "recovered",
		},
		{
			name:       "recovery_start_reopens_cold_start_decoy",
			state:      plannerStateRecovery,
			event:      plannerEventStart,
			strategy:   plannerStrategyDecoy,
			wantState:  plannerStateColdStart,
			wantChosen: plannerStrategyDecoy,
			wantReason: "cold_start",
		},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			got := nextPlannerTransition(tc.state, tc.event, tc.strategy, tc.hasEscalation, tc.cooledDown, longCD, otherCD)
			if got.nextState != tc.wantState {
				t.Fatalf("nextState: got %q want %q", got.nextState, tc.wantState)
			}
			if got.chosen != tc.wantChosen {
				t.Fatalf("chosen: got %q want %q", got.chosen, tc.wantChosen)
			}
			if got.reason != tc.wantReason {
				t.Fatalf("reason: got %q want %q", got.reason, tc.wantReason)
			}
			if got.cooldown != tc.wantCooldown {
				t.Fatalf("cooldown: got %v want %v", got.cooldown, tc.wantCooldown)
			}
			if got.preserveStreak != tc.wantKeepStreak {
				t.Fatalf("preserveStreak: got %v want %v", got.preserveStreak, tc.wantKeepStreak)
			}
		})
	}

	// Verify opener/escalation classification invariants explicitly.
	if !isPlannerOpenerStrategy(plannerStrategyDecoy) {
		t.Fatalf("decoy must be opener strategy")
	}
	for _, s := range []string{plannerStrategyFrag, plannerStrategyFragTCP, plannerStrategyShard, plannerStrategyCombo} {
		if isPlannerOpenerStrategy(s) {
			t.Fatalf("%s must never be opener strategy", s)
		}
		if !isPlannerEscalationStrategy(s) {
			t.Fatalf("%s must be escalation strategy", s)
		}
	}
}

//go:build linux

package internet

import (
	"bytes"
	"errors"
	"math/rand"
	"net"
	"os"
	"strings"
	"sync"
	"testing"
	"time"
)

type shardRecordConn struct {
	*streamFakeConn
	mu        sync.Mutex
	writes    [][]byte
	failAfter int // if > 0, fail after this many total bytes
	failErr   error
}

func newShardRecordConn() *shardRecordConn {
	return &shardRecordConn{streamFakeConn: newStreamFakeConn()}
}

func (s *shardRecordConn) Write(p []byte) (int, error) {
	s.mu.Lock()
	if s.failAfter > 0 && s.buf.Len() >= s.failAfter {
		err := s.failErr
		s.mu.Unlock()
		return 0, err
	}
	if s.failAfter > 0 && s.buf.Len()+len(p) > s.failAfter {
		take := s.failAfter - s.buf.Len()
		cp := append([]byte(nil), p[:take]...)
		s.writes = append(s.writes, cp)
		s.buf.Write(cp)
		err := s.failErr
		s.mu.Unlock()
		return take, err
	}
	cp := append([]byte(nil), p...)
	s.writes = append(s.writes, cp)
	s.buf.Write(cp)
	s.mu.Unlock()
	return len(p), nil
}

func (s *shardRecordConn) writtenSlices() [][]byte {
	s.mu.Lock()
	defer s.mu.Unlock()
	out := make([][]byte, len(s.writes))
	copy(out, s.writes)
	return out
}

func TestDpiEvasionShardPlanBoundsBudgetAndMaxSegments(t *testing.T) {
	rng := rand.New(rand.NewSource(12345))
	hooks := shardHooks{randIntn: rng.Intn}

	// Normal bounds: chunk_min..chunk_max and delay_min..delay_max within budget.
	tu := defaultDpiEvasionTuning()
	tu.shardChunkMin = 3
	tu.shardChunkMax = 8
	tu.shardDelayMinMs = 2
	tu.shardDelayMaxMs = 8
	tu.shardBudgetMs = 100
	tu.shardMaxSegments = 128

	prefixLen := 45
	sizes, delays := planShardSegments(prefixLen, tu, hooks)
	total := 0
	for _, sz := range sizes {
		if sz < 3 || sz > 8 {
			t.Fatalf("segment size %d out of [3,8]", sz)
		}
		total += sz
	}
	if total != prefixLen {
		t.Fatalf("sum(sizes)=%d want %d", total, prefixLen)
	}
	if len(delays) != len(sizes)-1 {
		t.Fatalf("delays=%d want %d", len(delays), len(sizes)-1)
	}
	var sumDelay time.Duration
	for _, d := range delays {
		if d < 2*time.Millisecond || d > 8*time.Millisecond {
			t.Fatalf("delay %v out of [2ms,8ms]", d)
		}
		sumDelay += d
	}
	if sumDelay > 100*time.Millisecond {
		t.Fatalf("sumDelay=%v exceeded budget 100ms", sumDelay)
	}

	// Budget cap scaling: total delay must scale down proportionally <= budget.
	tuTight := tu
	tuTight.shardBudgetMs = 20
	tuTight.shardDelayMinMs = 10
	tuTight.shardDelayMaxMs = 10
	_, scaledDelays := planShardSegments(80, tuTight, hooks)
	var scaledSum time.Duration
	for _, d := range scaledDelays {
		scaledSum += d
	}
	if scaledSum > 20*time.Millisecond {
		t.Fatalf("scaledSum=%v exceeded tight budget 20ms", scaledSum)
	}

	// Max segments hard cap: grows chunk size to fit instead of failing.
	tuCap := tu
	tuCap.shardChunkMin = 1
	tuCap.shardChunkMax = 2
	tuCap.shardMaxSegments = 16
	capSizes, _ := planShardSegments(200, tuCap, hooks)
	if len(capSizes) > 16 {
		t.Fatalf("capSizes len=%d exceeded max_segments=16", len(capSizes))
	}
	capSum := 0
	for _, sz := range capSizes {
		capSum += sz
	}
	if capSum != 200 {
		t.Fatalf("capSum=%d want 200", capSum)
	}
}

func TestDpiEvasionShardByteExactRemainderAndECHOuterBound(t *testing.T) {
	hello := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("shard.example.test", true, true, 256))
	var p clientHelloStreamParser
	st, rsn, consumed, meta := p.Feed(hello)
	if st != streamComplete || rsn != streamReasonOK || consumed != len(hello) {
		t.Fatalf("parse failed: st=%v rsn=%v consumed=%d/%d", st, rsn, consumed, len(hello))
	}
	wantPrefix := meta.sniEnd + dpiShardAfterSNIPad
	if wantPrefix > meta.streamBytes {
		wantPrefix = meta.streamBytes
	}

	fakeNow := time.Unix(1700000000, 0)
	var sleeps []time.Duration
	hooks := shardHooks{
		nowFn: func() time.Time { return fakeNow },
		sleepFn: func(d time.Duration, deadline time.Time, isClosed func() bool) error {
			sleeps = append(sleeps, d)
			fakeNow = fakeNow.Add(d)
			return nil
		},
		randIntn: func(n int) int { return 0 }, // deterministic min chunk & delay
	}

	base := newShardRecordConn()
	c := &decoySniConn{
		Conn:          base,
		host:          "198.51.100.30",
		sni:           "shard.example.test",
		openedAt:      fakeNow,
		streamEnabled: true,
		streamTimeout: dpiStreamCollectTimeout,
	}
	n, err := c.sendShardedClientHelloWithHooks(hello, meta, 10, true, hooks)
	if err != nil || n != len(hello) {
		t.Fatalf("sendShardedClientHelloWithHooks: n=%d err=%v", n, err)
	}
	slices := base.writtenSlices()
	if len(slices) < 2 {
		t.Fatalf("expected sharded prefix + remainder writes, got %d", len(slices))
	}
	// Last write must be the entire untouched remainder after prefixEnd.
	wantRemainder := hello[wantPrefix:]
	if !bytes.Equal(slices[len(slices)-1], wantRemainder) {
		t.Fatalf("remainder write mismatch: got %d want %d bytes", len(slices[len(slices)-1]), len(wantRemainder))
	}
	if !bytes.Equal(base.written(), hello) {
		t.Fatalf("reassembled output mismatch")
	}
	if c.txBytes.Load() != int64(len(hello)) {
		t.Fatalf("txBytes=%d want %d", c.txBytes.Load(), len(hello))
	}
	if att := c.attempt.Load(); att == nil || att.drop != "shard" {
		t.Fatalf("expected attempt.drop=shard, got %+v", att)
	}
	if len(sleeps) == 0 {
		t.Fatalf("expected pacing sleeps recorded")
	}
}

func TestDpiEvasionShardNoSNIPassthroughStickyErrAndDeadline(t *testing.T) {
	// No-SNI passthrough: no sharding, no attempt, exact tx.
	noSNI := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("", false, false, 0))
	var p clientHelloStreamParser
	_, _, _, metaNoSNI := p.Feed(noSNI)
	base := newShardRecordConn()
	c := &decoySniConn{Conn: base, openedAt: time.Now()}
	if n, err := c.sendShardedClientHelloWithHooks(noSNI, metaNoSNI, 0, true, defaultShardHooks()); err != nil || n != len(noSNI) {
		t.Fatalf("no-SNI shard passthrough: n=%d err=%v", n, err)
	}
	if len(base.writtenSlices()) != 1 || !bytes.Equal(base.written(), noSNI) || c.attempt.Load() != nil {
		t.Fatalf("expected single untouched passthrough write without attempt")
	}

	// Mid-shard write error is sticky and txBytes == exact wire bytes.
	hello := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("err.example.test", true, false, 64))
	var p2 clientHelloStreamParser
	_, _, _, meta := p2.Feed(hello)
	errBoom := errors.New("shard-boom")
	errBase := newShardRecordConn()
	errBase.failAfter = 11
	errBase.failErr = errBoom
	ce := &decoySniConn{Conn: errBase, openedAt: time.Now(), streamEnabled: true}
	ce.streamState = streamStatePassthrough
	noSleep := shardHooks{
		nowFn:    time.Now,
		sleepFn:  func(time.Duration, time.Time, func() bool) error { return nil },
		randIntn: func(int) int { return 0 },
	}
	if _, err := ce.sendShardedClientHelloWithHooks(hello, meta, 0, true, noSleep); !errors.Is(err, errBoom) {
		t.Fatalf("expected shard-boom, got %v", err)
	}
	if ce.txBytes.Load() != 11 || len(errBase.written()) != 11 {
		t.Fatalf("txBytes=%d wire=%d want 11", ce.txBytes.Load(), len(errBase.written()))
	}
	if _, err := ce.Write([]byte("next")); !errors.Is(err, errBoom) {
		t.Fatalf("expected sticky shard-boom on next Write, got %v", err)
	}

	// Deadline / Close during pacing cancels immediately.
	dlBase := newShardRecordConn()
	cd := &decoySniConn{Conn: dlBase, openedAt: time.Now()}
	_ = cd.SetWriteDeadline(time.Now().Add(-time.Second))
	if _, err := cd.sendShardedClientHelloWithHooks(hello, meta, 0, true, noSleep); !errors.Is(err, os.ErrDeadlineExceeded) {
		t.Fatalf("expected ErrDeadlineExceeded on expired deadline, got %v", err)
	}

	clBase := newShardRecordConn()
	cc := &decoySniConn{Conn: clBase, openedAt: time.Now()}
	cancelSleep := shardHooks{
		nowFn: time.Now,
		sleepFn: func(time.Duration, time.Time, func() bool) error {
			cc.closed.Store(true)
			return net.ErrClosed
		},
		randIntn: func(int) int { return 0 },
	}
	if _, err := cc.sendShardedClientHelloWithHooks(hello, meta, 0, true, cancelSleep); !errors.Is(err, net.ErrClosed) {
		t.Fatalf("expected ErrClosed when Close cancels pacing, got %v", err)
	}
}

func TestDpiEvasionShardTuningParseClampAndNeverSeededFirst(t *testing.T) {
	// Parse & clamp force_strategy and shard numeric params.
	kv := map[string]string{
		"force_strategy":     "SHARD",
		"shard_chunk_min":    "0",
		"shard_chunk_max":    "999",
		"shard_delay_min_ms": "99",
		"shard_delay_max_ms": "1",
		"shard_budget_ms":    "999",
		"shard_max_segments": "4",
	}
	got := applyDpiEvasionTuningKV(defaultDpiEvasionTuning(), kv)
	if got.forceStrategy != "shard" {
		t.Fatalf("forceStrategy=%q want shard", got.forceStrategy)
	}
	if got.shardChunkMin != 1 || got.shardChunkMax != 32 {
		t.Fatalf("chunk=[%d,%d] want [1,32]", got.shardChunkMin, got.shardChunkMax)
	}
	if got.shardDelayMinMs != 20 || got.shardDelayMaxMs != 20 {
		t.Fatalf("delay=[%d,%d] want [20,20] (max clamped >= min)", got.shardDelayMinMs, got.shardDelayMaxMs)
	}
	if got.shardBudgetMs != 300 || got.shardMaxSegments != 16 {
		t.Fatalf("budget=%d maxSegs=%d want 300,16", got.shardBudgetMs, got.shardMaxSegments)
	}
	if formatted := formatEffectiveDpiTuning(7, got); !strings.Contains(formatted, "force_strategy=shard") || !strings.Contains(formatted, "shard_max_segments=16") {
		t.Fatalf("formatEffectiveDpiTuning missing shard fields: %s", formatted)
	}

	// Never seeded first: shard in lastGood profile must NOT become cold-start opener.
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	dpiEvasionDropCache.mu.Lock()
	_, _ = dpiEvasionDropCache.recordGoodProfileLocked("wlan0", "wifi", 12, 9, "shard")
	dpiEvasionDropCache.mu.Unlock()

	dpiEvasionNetMu.Lock()
	origIface, origNetType := dpiEvasionLastIface, dpiEvasionLastNetType
	dpiEvasionLastIface = "wlan0"
	dpiEvasionLastNetType = "wifi"
	dpiEvasionNetMu.Unlock()
	defer func() {
		dpiEvasionNetMu.Lock()
		dpiEvasionLastIface = origIface
		dpiEvasionLastNetType = origNetType
		dpiEvasionNetMu.Unlock()
	}()

	drop, _, _ := dpiEvasionDropCache.pickDropWithHopsForSNI("198.51.100.77", "seed.example.test", "auto", 10, false, false)
	if drop == "shard" || drop == "combo" {
		t.Fatalf("shard/combo must never be seeded as cold-start opener, got %q", drop)
	}
}

func TestDpiEvasionComboOrderingECHNoSNIAndStallTimer(t *testing.T) {
	// 1. Combo ordering (decoy strictly before sharded tail), different decoy vs real SNI length,
	// prefix_bytes == real sniEnd+4, byte-exact full wire sequence (real + tail == hello, zero bad MAC).
	hello := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("long-outer.example.test", true, true, 256))
	echOrig := findExtSlice(t, hello, dpiStreamExtECH)
	if len(echOrig) == 0 {
		t.Fatalf("fixture missing ECH extension")
	}
	var p clientHelloStreamParser
	_, _, _, meta := p.Feed(hello)
	wantPrefix := shardPrefixEnd(meta)

	base := newShardRecordConn()
	var events []string
	var decoyPlanUsed decoyPlan
	hooks := shardHooks{
		nowFn: time.Now,
		sleepFn: func(time.Duration, time.Time, func() bool) error {
			events = append(events, "sleep")
			return nil
		},
		randIntn: func(int) int { return 0 },
	}
	c := &decoySniConn{
		Conn:          base,
		host:          "198.51.100.40",
		sni:           "a.co", // intentionally much shorter than long-outer.example.test
		method:        "swap",
		drop:          "ttl",
		ttl:           10,
		openedAt:      time.Now(),
		streamEnabled: true,
		tuning:        defaultDpiEvasionTuning(),
	}
	decoyFn := func(pl decoyPlan, drop string, ttl int) (string, tcpBaseline, bool, bool, int64, int64, bool, error) {
		events = append(events, "decoy:"+drop)
		decoyPlanUsed = pl
		if len(base.written()) != 0 {
			t.Fatalf("expected decoy opener strictly before any shard writes")
		}
		return "memfd+ttl", tcpBaseline{}, false, true, 1, 1, false, nil
	}
	sent, err := c.sendComboClientHelloWithHooks(hello, meta, 12, true, hooks, decoyFn)
	c.stopVerdictTimer()
	if err != nil {
		t.Fatalf("sendComboClientHelloWithHooks: %v", err)
	}
	if len(events) == 0 || events[0] != "decoy:ttl" {
		t.Fatalf("expected decoy:ttl first, got %v", events)
	}
	if len(decoyPlanUsed.decoy) != wantPrefix || len(decoyPlanUsed.real) != wantPrefix {
		t.Fatalf("combo prefix len mismatch: decoy=%d real=%d want=%d", len(decoyPlanUsed.decoy), len(decoyPlanUsed.real), wantPrefix)
	}
	if !bytes.Contains(decoyPlanUsed.decoy, []byte("a.co")) {
		t.Fatalf("combo decoy head missing swapped outer SNI")
	}
	// Exact full wire sequence: plan.real + sharded tail == hello byte-for-byte (zero inserted headers).
	reassembled := append(append([]byte(nil), decoyPlanUsed.real...), base.written()...)
	if !bytes.Equal(reassembled, hello) {
		t.Fatalf("combo full wire sequence mismatch: got %d want %d", len(reassembled), len(hello))
	}
	if !bytes.Contains(reassembled, echOrig) {
		t.Fatalf("combo real hello lost or mutated ECH extension bytes")
	}
	if len(base.writtenSlices()) < 10 {
		t.Fatalf("expected real shard segment count (>=10) for ~%dB target, got %d", wantPrefix, len(base.writtenSlices()))
	}
	if sent != len(hello) || c.txBytes.Load() != int64(len(hello)) {
		t.Fatalf("combo tx mismatch: sent=%d tx=%d want=%d", sent, c.txBytes.Load(), len(hello))
	}
	if att := c.attempt.Load(); att == nil || att.drop != "combo" {
		t.Fatalf("expected attempt.drop=combo, got %+v", att)
	}

	// Forced combo must never escalate or activate plain fallback on short_confirmed_close.
	forcedCache := newTTLCache(16)
	origCacheForForced := dpiEvasionDropCache
	dpiEvasionDropCache = forcedCache
	cf := &decoySniConn{
		Conn:          newShardRecordConn(),
		host:          "198.51.100.42",
		sni:           "a.co",
		allowFallback: true,
		openedAt:      time.Now(),
		tuning:        dpiEvasionTuning{forceStrategy: dpiForceStrategyCombo},
	}
	attForced := &decoyAttempt{host: "198.51.100.42", sni: "a.co", drop: "combo", ttl: 10, sentAt: time.Now()}
	cf.recordShortConfirmedClose(attForced, 200, 5078, 1636)
	cf.sslFailLogged.Store(false)
	cf.recordShortConfirmedClose(attForced, 200, 5078, 1636)
	if bypass, reason := forcedCache.shouldBypassPlain("198.51.100.42", "auto"); bypass {
		t.Fatalf("forced combo poisoned cache into plain fallback (reason=%q)", reason)
	}
	dpiEvasionDropCache = origCacheForForced

	// 2. No-SNI passthrough on combo.
	noSNI := wrapTLSRecord(0x03, buildSyntheticClientHelloBody("", false, false, 0))
	var p2 clientHelloStreamParser
	_, _, _, metaNoSNI := p2.Feed(noSNI)
	nb := newShardRecordConn()
	cn := &decoySniConn{Conn: nb, openedAt: time.Now()}
	if n, err := cn.sendComboClientHelloWithHooks(noSNI, metaNoSNI, 0, true, hooks, decoyFn); err != nil || n != len(noSNI) {
		t.Fatalf("combo no-SNI: n=%d err=%v", n, err)
	}
	if cn.attempt.Load() != nil || !bytes.Equal(nb.written(), noSNI) {
		t.Fatalf("expected combo no-SNI byte-exact passthrough without attempt")
	}

	// 3. Stall verdict timer fires, logs ssl-fail, records verdictDone, and closes conn.
	sb := newShardRecordConn()
	cs := &decoySniConn{Conn: sb, host: "198.51.100.41", sni: "decoy.test", openedAt: time.Now()}
	attStall := &decoyAttempt{host: "198.51.100.41", sni: "decoy.test", drop: "combo", ttl: 10, sentAt: time.Now()}
	cs.attempt.Store(attStall)
	cs.startStallVerdictTimer(attStall, 20*time.Millisecond)
	deadline := time.Now().Add(500 * time.Millisecond)
	for time.Now().Before(deadline) && !(cs.sslFailLogged.Load() && cs.verdictDone.Load() && sb.closed.Load()) {
		time.Sleep(5 * time.Millisecond)
	}
	if !cs.sslFailLogged.Load() || !cs.verdictDone.Load() || !sb.closed.Load() {
		t.Fatalf("expected stall timer to set sslFailLogged=%v verdictDone=%v closed=%v", cs.sslFailLogged.Load(), cs.verdictDone.Load(), sb.closed.Load())
	}

	// 4. force_strategy=combo parses cleanly and combo is never cold-start seeded.
	kv := map[string]string{"force_strategy": "COMBO"}
	got := applyDpiEvasionTuningKV(defaultDpiEvasionTuning(), kv)
	if got.forceStrategy != "combo" {
		t.Fatalf("forceStrategy=%q want combo", got.forceStrategy)
	}
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()
	dpiEvasionDropCache.mu.Lock()
	_, _ = dpiEvasionDropCache.recordGoodProfileLocked("wlan0", "wifi", 12, 9, "combo")
	dpiEvasionDropCache.mu.Unlock()
	drop, _, _ := dpiEvasionDropCache.pickDropWithHopsForSNI("198.51.100.88", "seed.example.test", "auto", 10, false, false)
	if drop == "combo" {
		t.Fatalf("combo must never be seeded as cold-start opener")
	}
}

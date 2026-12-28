//go:build linux

package internet

import (
	"math/rand"
	"sync"
	"time"

	"golang.org/x/sys/unix"
)

const (
	dpiForceStrategyAuto  = "auto"
	dpiForceStrategyDecoy = "decoy"
	dpiForceStrategyShard = "shard"
	dpiForceStrategyCombo = "combo"

	dpiShardChunkMinDef    = 3
	dpiShardChunkMinLo     = 1
	dpiShardChunkMinHi     = 16
	dpiShardChunkMaxDef    = 8
	dpiShardChunkMaxHi     = 32
	dpiShardDelayMinDefMs  = 2
	dpiShardDelayMinLoMs   = 0
	dpiShardDelayMinHiMs   = 20
	dpiShardDelayMaxDefMs  = 8
	dpiShardDelayMaxHiMs   = 50
	dpiShardBudgetDefMs    = 100
	dpiShardBudgetLoMs     = 0
	dpiShardBudgetHiMs     = 300
	dpiShardMaxSegsDef     = 128
	dpiShardMaxSegsLo      = 16
	dpiShardMaxSegsHi      = 512
	dpiShardAfterSNIPad    = 4
	dpiShardSleepSliceStep = 2 * time.Millisecond
)

type shardHooks struct {
	nowFn    func() time.Time
	sleepFn  func(d time.Duration, deadline time.Time, isClosed func() bool) error
	randIntn func(n int) int
}

var (
	dpiShardRandMu sync.Mutex
	dpiShardRand   = rand.New(rand.NewSource(time.Now().UnixNano()))
)

func defaultShardHooks() shardHooks {
	return shardHooks{
		nowFn:   time.Now,
		sleepFn: defaultShardSleep,
		randIntn: func(n int) int {
			if n <= 1 {
				return 0
			}
			dpiShardRandMu.Lock()
			v := dpiShardRand.Intn(n)
			dpiShardRandMu.Unlock()
			return v
		},
	}
}

func defaultShardSleep(d time.Duration, deadline time.Time, isClosed func() bool) error {
	if d <= 0 {
		return waitDeadlineOrCloseErr(deadline, isClosed)
	}
	target := time.Now().Add(d)
	if !deadline.IsZero() && deadline.Before(target) {
		target = deadline
	}
	for {
		if err := waitDeadlineOrCloseErr(deadline, isClosed); err != nil {
			return err
		}
		rem := time.Until(target)
		if rem <= 0 {
			return nil
		}
		step := rem
		if step > dpiShardSleepSliceStep {
			step = dpiShardSleepSliceStep
		}
		time.Sleep(step)
	}
}

func normalizeForceStrategy(raw string) string {
	switch raw {
	case dpiForceStrategyDecoy:
		return dpiForceStrategyDecoy
	case dpiForceStrategyShard:
		return dpiForceStrategyShard
	case dpiForceStrategyCombo:
		return dpiForceStrategyCombo
	default:
		return dpiForceStrategyAuto
	}
}

// shardPrefixEnd returns the exclusive raw-stream byte offset through outer-SNI end + 4,
// capped at streamBytes. Returns 0 when outer SNI is absent (caller must passthrough).
func shardPrefixEnd(meta streamHelloMeta) int {
	if !meta.hasSNI || meta.sniEnd <= 0 || meta.streamBytes <= 0 {
		return 0
	}
	end := meta.sniEnd + dpiShardAfterSNIPad
	if end > meta.streamBytes {
		end = meta.streamBytes
	}
	if end > meta.streamBytes {
		return meta.streamBytes
	}
	return end
}

// planShardSegments computes prefix TCP segment lengths and inter-segment delays
// respecting chunk_min..chunk_max, max_segments (growing chunk sizes if needed),
// delay_min..delay_max, and proportional scaling to fit shard_budget_ms.
func planShardSegments(prefixLen int, t dpiEvasionTuning, hooks shardHooks) (sizes []int, delays []time.Duration) {
	if prefixLen <= 0 {
		return nil, nil
	}
	ct := clampDpiEvasionTuning(t)
	if hooks.randIntn == nil {
		hooks.randIntn = defaultShardHooks().randIntn
	}
	cMin := ct.shardChunkMin
	cMax := ct.shardChunkMax
	maxSegs := ct.shardMaxSegments

	// Grow chunk bounds upward if prefixLen cannot fit in maxSegs segments.
	if prefixLen > maxSegs*cMax {
		needed := (prefixLen + maxSegs - 1) / maxSegs
		if needed > cMax {
			cMax = needed
		}
		if cMin < needed {
			cMin = needed
		}
	}

	remaining := prefixLen
	for remaining > 0 {
		segsLeft := maxSegs - len(sizes)
		if segsLeft <= 1 {
			sizes = append(sizes, remaining)
			break
		}
		minForRest := (remaining + segsLeft - 1) / segsLeft
		lo := cMin
		if minForRest > lo {
			lo = minForRest
		}
		hi := cMax
		if hi < lo {
			hi = lo
		}
		chunk := lo
		if hi > lo {
			chunk = lo + hooks.randIntn(hi-lo+1)
		}
		if chunk > remaining {
			chunk = remaining
		}
		sizes = append(sizes, chunk)
		remaining -= chunk
	}

	if len(sizes) <= 1 {
		return sizes, nil
	}
	delays = make([]time.Duration, len(sizes)-1)
	dMin := time.Duration(ct.shardDelayMinMs) * time.Millisecond
	dMax := time.Duration(ct.shardDelayMaxMs) * time.Millisecond
	budget := time.Duration(ct.shardBudgetMs) * time.Millisecond
	if budget <= 0 {
		return sizes, delays
	}
	var total time.Duration
	for i := range delays {
		d := dMin
		if dMax > dMin {
			span := int(dMax - dMin)
			d = dMin + time.Duration(hooks.randIntn(span+1))
		}
		delays[i] = d
		total += d
	}
	if total > budget && total > 0 {
		for i := range delays {
			delays[i] = time.Duration((int64(delays[i]) * int64(budget)) / int64(total))
		}
	}
	return sizes, delays
}

func (c *decoySniConn) sendShardedClientHello(hello []byte, meta streamHelloMeta, cachedHops int, forced bool) (int, error) {
	return c.sendShardedClientHelloWithHooks(hello, meta, cachedHops, forced, defaultShardHooks())
}

func (c *decoySniConn) sendShardedClientHelloWithHooks(hello []byte, meta streamHelloMeta, cachedHops int, forced bool, hooks shardHooks) (int, error) {
	if hooks.nowFn == nil {
		hooks.nowFn = time.Now
	}
	if hooks.sleepFn == nil {
		hooks.sleepFn = defaultShardSleep
	}
	if hooks.randIntn == nil {
		hooks.randIntn = defaultShardHooks().randIntn
	}
	prefixEnd := shardPrefixEnd(meta)
	if prefixEnd <= 0 || prefixEnd > len(hello) {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		reason := "no_sni"
		if meta.hasECH {
			reason = "no_sni_ech"
		}
		c.logCoverageEvent(meta.hasECH, meta.hasSNI, reason, "passthrough")
		return c.writeAllUnderlying(hello)
	}

	ct := c.effectiveTuning()
	sizes, delays := planShardSegments(prefixEnd, ct, hooks)
	realSid, _ := tlsSessionID(hello, tlsHandshakeClientHello)

	oldNoDelay := -1
	if raw, err := c.SyscallConn(); err == nil && raw != nil {
		_ = raw.Control(func(fd uintptr) {
			if v, e := unix.GetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY); e == nil && v == 0 {
				oldNoDelay = 0
				_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 1)
			}
		})
		defer func() {
			if oldNoDelay == 0 && !c.closed.Load() {
				_ = raw.Control(func(fd uintptr) {
					_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 0)
				})
			}
		}()
	}

	start := hooks.nowFn()
	budgetDeadline := time.Time{}
	if ct.shardBudgetMs > 0 {
		budgetDeadline = start.Add(time.Duration(ct.shardBudgetMs) * time.Millisecond)
	}
	extDL := c.currentWriteDeadline()
	stopPacing := false
	written := 0

	for i, segLen := range sizes {
		seg := hello[written : written+segLen]
		n, err := c.writeAllUnderlying(seg)
		written += n
		if err != nil {
			c.setStreamStickyErr(err)
			return written, err
		}
		if i < len(delays) && !stopPacing && delays[i] > 0 {
			now := hooks.nowFn()
			if !budgetDeadline.IsZero() && !now.Before(budgetDeadline) {
				stopPacing = true
				continue
			}
			d := delays[i]
			if !budgetDeadline.IsZero() {
				rem := budgetDeadline.Sub(now)
				if rem <= 0 {
					stopPacing = true
					continue
				}
				if d > rem {
					d = rem
				}
			}
			if serr := hooks.sleepFn(d, extDL, c.closed.Load); serr != nil {
				c.setStreamStickyErr(serr)
				return written, serr
			}
		}
	}

	// Write remainder of ClientHello in one single untouched write immediately after.
	if written < len(hello) {
		n, err := c.writeAllUnderlying(hello[written:])
		written += n
		if err != nil {
			c.setStreamStickyErr(err)
			return written, err
		}
	}

	pacingMs := hooks.nowFn().Sub(start).Milliseconds()
	c.phase.Store(1)
	att := &decoyAttempt{
		host:    c.host,
		sni:     c.sni,
		realSni: c.sni,
		drop:    "shard",
		path:    "shard",
		ttl:     0,
		hops:    cachedHops,
		realSid: copyBytes(realSid),
		sentAt:  start,
	}
	c.attempt.Store(att)
	c.startStallVerdictTimer(att, dpiEvasionVerdictWindow)
	logDpiEvasionDiag("shard", "segments=%d prefix_bytes=%d pacing_ms=%d forced=%t",
		len(sizes), prefixEnd, pacingMs, forced)
	return written, nil
}

// sendShardedBytesWithHooks writes data[0:prefixLen] using the Phase B shard
// planner/pacing loop and data[prefixLen:] in one untouched write. Shared by
// both shard-only and combo paths (zero duplicated segmentation logic).
func (c *decoySniConn) sendShardedBytesWithHooks(data []byte, prefixLen int, hooks shardHooks) (written int, segments int, pacingMs int64, err error) {
	if len(data) == 0 {
		return 0, 0, 0, nil
	}
	if prefixLen <= 0 || prefixLen > len(data) {
		prefixLen = len(data)
	}
	if hooks.nowFn == nil {
		hooks.nowFn = time.Now
	}
	if hooks.sleepFn == nil {
		hooks.sleepFn = defaultShardSleep
	}
	if hooks.randIntn == nil {
		hooks.randIntn = defaultShardHooks().randIntn
	}
	ct := c.effectiveTuning()
	sizes, delays := planShardSegments(prefixLen, ct, hooks)

	oldNoDelay := -1
	if raw, rerr := c.SyscallConn(); rerr == nil && raw != nil {
		_ = raw.Control(func(fd uintptr) {
			if v, e := unix.GetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY); e == nil && v == 0 {
				oldNoDelay = 0
				_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 1)
			}
		})
		defer func() {
			if oldNoDelay == 0 && !c.closed.Load() {
				_ = raw.Control(func(fd uintptr) {
					_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 0)
				})
			}
		}()
	}

	start := hooks.nowFn()
	budgetDeadline := time.Time{}
	if ct.shardBudgetMs > 0 {
		budgetDeadline = start.Add(time.Duration(ct.shardBudgetMs) * time.Millisecond)
	}
	extDL := c.currentWriteDeadline()
	stopPacing := false

	for i, segLen := range sizes {
		seg := data[written : written+segLen]
		n, werr := c.writeAllUnderlying(seg)
		written += n
		if werr != nil {
			c.setStreamStickyErr(werr)
			return written, len(sizes), hooks.nowFn().Sub(start).Milliseconds(), werr
		}
		if i < len(delays) && !stopPacing && delays[i] > 0 {
			now := hooks.nowFn()
			if !budgetDeadline.IsZero() && !now.Before(budgetDeadline) {
				stopPacing = true
				continue
			}
			d := delays[i]
			if !budgetDeadline.IsZero() {
				rem := budgetDeadline.Sub(now)
				if rem <= 0 {
					stopPacing = true
					continue
				}
				if d > rem {
					d = rem
				}
			}
			if serr := hooks.sleepFn(d, extDL, c.closed.Load); serr != nil {
				c.setStreamStickyErr(serr)
				return written, len(sizes), hooks.nowFn().Sub(start).Milliseconds(), serr
			}
		}
	}

	if written < len(data) {
		n, werr := c.writeAllUnderlying(data[written:])
		written += n
		if werr != nil {
			c.setStreamStickyErr(werr)
			return written, len(sizes), hooks.nowFn().Sub(start).Milliseconds(), werr
		}
	}
	return written, len(sizes), hooks.nowFn().Sub(start).Milliseconds(), nil
}

type comboDecoySendFn func(plan decoyPlan, curDrop string, curTtl int) (path string, base tcpBaseline, hasBase bool, queued bool, swapMs int64, settleMs int64, settleCapped bool, err error)

// buildComboSwapPlan constructs a length-preserving decoy/real prefix swap plan
// through prefixEnd (real sniEnd + 4, capped at len(hello)) with ZERO inserted
// TLS record headers, so append(plan.real, plan.tail...) == hello byte-for-byte.
func buildComboSwapPlan(hello []byte, prefixEnd int, decoySni string) (decoyPlan, bool) {
	start, end, found := findTlsSniSpan(hello)
	if !found || prefixEnd <= end || prefixEnd > len(hello) {
		return decoyPlan{why: "combo: ClientHello missing outer SNI or invalid prefix bound"}, false
	}
	head, err := buildFakeSniDecoyHead(hello, start, end, decoySni)
	if err != nil {
		return decoyPlan{why: "combo: " + err.Error()}, false
	}
	decoyPrefix := make([]byte, len(head)+(prefixEnd-end))
	copy(decoyPrefix, head)
	copy(decoyPrefix[len(head):], hello[end:prefixEnd])
	if len(decoyPrefix) != prefixEnd {
		return decoyPlan{why: "combo: decoy prefix length mismatch"}, false
	}
	return decoyPlan{
		real:  hello[:prefixEnd],
		decoy: decoyPrefix,
		tail:  hello[prefixEnd:],
		how:   "combo",
	}, true
}

// sendComboClientHelloWithHooks runs the length-preserving decoy prefix swap
// first (synchronous ordering and settle unchanged), then shards the real hello
// prefix window (length prefixEnd, capped at len(plan.tail)) via the Phase B
// shard engine (reusing planShardSegments) and writes the remainder in one
// untouched write. Records one attempt with drop="combo".
func (c *decoySniConn) sendComboClientHelloWithHooks(
	hello []byte,
	meta streamHelloMeta,
	cachedHops int,
	forced bool,
	hooks shardHooks,
	decoySend comboDecoySendFn,
) (int, error) {
	if hooks.nowFn == nil {
		hooks.nowFn = time.Now
	}
	if !meta.hasSNI {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		reason := "no_sni"
		if meta.hasECH {
			reason = "no_sni_ech"
		}
		c.logCoverageEvent(meta.hasECH, meta.hasSNI, reason, "passthrough")
		return c.writeAllUnderlying(hello)
	}
	c.stateMu.Lock()
	curDrop := c.drop
	curTtl := c.ttl
	c.stateMu.Unlock()
	if curDrop == "" || curDrop == "shard" || curDrop == "combo" || curDrop == "frag" || curDrop == "frag_tcp" {
		curDrop = "ttl"
	}
	if curTtl < 1 || curTtl > 255 {
		curTtl = dpiEvasionDefaultTtl
	}
	if curDrop == "ipopt" && c.ipv6 {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		c.logFamilyCoverage("ipv6", "ipopt_unsupported", "passthrough")
		return c.writeAllUnderlying(hello)
	}

	prefixEnd := shardPrefixEnd(meta)
	if prefixEnd <= 0 || prefixEnd > len(hello) {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		reason := "no_sni"
		if meta.hasECH {
			reason = "no_sni_ech"
		}
		c.logCoverageEvent(meta.hasECH, meta.hasSNI, reason, "passthrough")
		return c.writeAllUnderlying(hello)
	}
	plan, ok := buildComboSwapPlan(hello, prefixEnd, c.sni)
	if !ok {
		return c.fallback(hello, plan.why)
	}

	decoySid, _ := tlsSessionID(plan.decoy, tlsHandshakeClientHello)
	realSid, _ := tlsSessionID(plan.real, tlsHandshakeClientHello)
	tStart := hooks.nowFn()
	att := &decoyAttempt{
		host:     c.host,
		sni:      c.sni,
		realSni:  c.sni,
		drop:     "combo",
		path:     "combo",
		ttl:      curTtl,
		hops:     cachedHops,
		decoyLen: len(plan.decoy),
		decoySid: copyBytes(decoySid),
		realSid:  copyBytes(realSid),
		sentAt:   tStart,
	}
	c.attempt.Store(att)

	if decoySend == nil {
		raw, rerr := c.SyscallConn()
		if rerr != nil {
			c.attempt.Store(nil)
			return c.fallback(hello, "no socket: "+rerr.Error())
		}
		decoySend = func(p decoyPlan, drop string, ttl int) (string, tcpBaseline, bool, bool, int64, int64, bool, error) {
			return sendDecoyAndSwapCtxWithTuning(c.currentWriteDeadline(), c.closed.Load, raw, c.host, p.real, p.decoy, drop, ttl, c.ipv6, c.effectiveTuning())
		}
	}

	path, base, hasBase, queued, swapMs, settleMs, settleCapped, err := decoySend(plan, curDrop, curTtl)
	attDone := *att
	if path != "" {
		attDone.path = path + "+shard"
	}
	attDone.swapMs = swapMs
	attDone.settleMs = settleMs
	attDone.settleCapped = settleCapped
	if hasBase {
		attDone.base = base
		attDone.hasBaseline = true
	}
	if err != nil {
		if !queued {
			c.attempt.Store(nil)
			return c.fallback(hello, err.Error())
		}
		c.attempt.Store(&attDone)
		c.setStreamStickyErr(err)
		c.emitSSLFail(&attDone, err, false)
		c.stopVerdictTimer()
		_ = c.Close()
		return 0, err
	}
	c.attempt.Store(&attDone)
	statSent.Add(1)
	sent := len(plan.real)
	c.txBytes.Add(int64(len(plan.real)))

	tailSegs := 0
	var tailPaceMs int64
	shardTarget := prefixEnd
	if shardTarget > len(plan.tail) {
		shardTarget = len(plan.tail)
	}
	if len(plan.tail) > 0 {
		tn, segs, pMs, terr := c.sendShardedBytesWithHooks(plan.tail, shardTarget, hooks)
		sent += tn
		tailSegs = segs
		tailPaceMs = pMs
		if terr != nil {
			c.setStreamStickyErr(terr)
			return sent, terr
		}
	}

	c.phase.Store(1)
	c.startStallVerdictTimer(&attDone, dpiEvasionVerdictWindow)
	logDpiEvasionDiag("shard", "segments=%d prefix_bytes=%d pacing_ms=%d forced=%t",
		tailSegs, prefixEnd, tailPaceMs, forced)
	return sent, nil
}

// startStallVerdictTimer arms a single reusable time.AfterFunc on verdictTimer
// for shard/combo attempts. If the attempt stalls with no sustained progress, it
// logs one Debug comp=stall line, records failure via emitSSLFail, and closes.
func (c *decoySniConn) startStallVerdictTimer(att *decoyAttempt, window time.Duration) {
	if att == nil || c.closed.Load() || c.workedRecorded.Load() || c.reached.Load() || c.verdictDone.Load() {
		return
	}
	if window <= 0 {
		window = dpiEvasionVerdictWindow
	}
	c.stopVerdictTimer()
	t := time.AfterFunc(window, func() {
		c.verdictTimer.Store(nil)
		if c.closed.Load() || c.workedRecorded.Load() || c.reached.Load() {
			return
		}
		if c.hasSustainedProgress() {
			c.maybeRecordWorked(att, "stall_timer_progress")
			return
		}
		if !c.verdictDone.CompareAndSwap(false, true) {
			return
		}
		logDpiEvasionDiag("stall", "drop=%s rx=%d tx=%d",
			att.drop, c.rxBytes.Load(), c.txBytes.Load())
		c.emitSSLFail(att, osErrStallTimeout, false)
		_ = c.Close()
	})
	c.verdictTimer.Store(t)
	if c.closed.Load() || c.workedRecorded.Load() || c.reached.Load() || c.verdictDone.Load() {
		c.stopVerdictTimer()
	}
}

var osErrStallTimeout = &stallTimeoutError{}

type stallTimeoutError struct{}

func (*stallTimeoutError) Error() string   { return "stall timeout" }
func (*stallTimeoutError) Timeout() bool   { return true }
func (*stallTimeoutError) Temporary() bool { return true }

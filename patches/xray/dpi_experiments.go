//go:build linux

package internet

import (
	"context"
	"errors"
	"net"
	"sync"
	"sync/atomic"
	"syscall"
	"time"

	"golang.org/x/sys/unix"
)

const (
	dpiExpDialRaceMaxAttempts = 2
	dpiExpReuseCapPerKey      = 1
	dpiExpReuseMaxKeys        = 32
	dpiExpReuseIdleTTL        = 5 * time.Second
	// Nominal TCP handshake/SYN overhead accounted when a losing race attempt is cancelled.
	dpiExpRaceCancelledWasteBytes = 64
	// Nominal idle pooled transport overhead accounted when discarded on ssl-fail/expiry.
	dpiExpReuseDiscardWasteBytes = 64
)

// isDpiExpActive enforces that all experimental DpiEvasion behaviors are
// strictly Debug-gated AND default off unless explicitly opted in.
func isDpiExpActive(enabled bool) bool {
	return enabled && currentDpiLogLevel() >= dpiLogDebug
}

type dpiExpCounters struct {
	attempts    atomic.Int64
	wins        atomic.Int64
	wastedBytes atomic.Int64
}

func (c *dpiExpCounters) snapshot() (attempts, wins, wastedBytes int64) {
	return c.attempts.Load(), c.wins.Load(), c.wastedBytes.Load()
}

func (c *dpiExpCounters) reset() {
	c.attempts.Store(0)
	c.wins.Store(0)
	c.wastedBytes.Store(0)
}

// --- Experiment 1: Escalation-only bounded dial race (max 2, decoy stays opener) ---

type dpiExpDialRaceResult struct {
	conn net.Conn
	err  error
	idx  int
}

type dpiExpDialRace struct {
	counters dpiExpCounters
	// Optional hook for tests to observe per-attempt cancellation.
	maxAttempts int
}

func newDpiExpDialRace() *dpiExpDialRace {
	return &dpiExpDialRace{maxAttempts: dpiExpDialRaceMaxAttempts}
}

var dpiEvasionExpDialRace = newDpiExpDialRace()

func (r *dpiExpDialRace) canRace(enabled bool, state plannerState, decoyFailed bool) bool {
	if !isDpiExpActive(enabled) {
		return false
	}
	// Never race on cold start; decoy must stay opener and must have failed first.
	return decoyFailed && state == plannerStateEscalation
}

// dial runs either a single dial (default / cold_start / decoy not failed) or
// a bounded 2-way parallel dial race during escalation after decoy failure.
// The losing attempt's context is cancelled immediately once the winner returns,
// and any late-arriving loser conn is closed immediately.
func (r *dpiExpDialRace) dial(
	ctx context.Context,
	enabled bool,
	host, dialAddr string,
	state plannerState,
	decoyFailed bool,
	dialFn func(context.Context, string) (net.Conn, error),
) (conn net.Conn, raced bool, err error) {
	if !r.canRace(enabled, state, decoyFailed) {
		c, e := dialFn(ctx, dialAddr)
		if isDpiExpActive(enabled) {
			att := r.counters.attempts.Add(1)
			wins := r.counters.wins.Load()
			if e == nil {
				wins = r.counters.wins.Add(1)
			}
			logDpiEvasionDiag("exp-race",
				"host=%s state=%s decoy_failed=%t raced=false reason=single_opener attempts=%d wins=%d wasted_bytes=%d",
				host, state, decoyFailed, att, wins, r.counters.wastedBytes.Load())
		}
		return c, false, e
	}

	limit := r.maxAttempts
	if limit <= 0 || limit > dpiExpDialRaceMaxAttempts {
		limit = dpiExpDialRaceMaxAttempts
	}

	raceCtx, cancel := context.WithCancel(ctx)
	resCh := make(chan dpiExpDialRaceResult, limit)

	var wg sync.WaitGroup
	r.counters.attempts.Add(int64(limit))
	for i := 0; i < limit; i++ {
		wg.Add(1)
		go func(idx int) {
			defer wg.Done()
			c, e := dialFn(raceCtx, dialAddr)
			resCh <- dpiExpDialRaceResult{conn: c, err: e, idx: idx}
		}(i)
	}

	var winner net.Conn
	var lastErr error
	received := 0
	for received < limit {
		res := <-resCh
		received++
		if res.err == nil && res.conn != nil && winner == nil {
			winner = res.conn
			// Immediately cancel losing attempt.
			cancel()
			break
		}
		if res.conn != nil {
			_ = res.conn.Close()
			r.counters.wastedBytes.Add(dpiExpRaceCancelledWasteBytes)
		}
		if res.err != nil {
			lastErr = res.err
		}
	}

	// Drain remaining in-flight attempt(s) asynchronously so caller returns immediately
	// with the winning connection while still closing any late loser conn cleanly.
	if received < limit {
		remaining := limit - received
		// Account for cancelled loser overhead immediately so Debug log & counters are accurate at return.
		r.counters.wastedBytes.Add(int64(remaining) * dpiExpRaceCancelledWasteBytes)
		go func() {
			for i := 0; i < remaining; i++ {
				res := <-resCh
				if res.conn != nil {
					_ = res.conn.Close()
				}
			}
			wg.Wait()
			cancel()
		}()
	} else {
		cancel()
		wg.Wait()
	}

	if winner != nil {
		wins := r.counters.wins.Add(1)
		logDpiEvasionDiag("exp-race",
			"host=%s state=%s decoy_failed=%t raced=true parallel=%d attempts=%d wins=%d wasted_bytes=%d",
			host, state, decoyFailed, limit, r.counters.attempts.Load(), wins, r.counters.wastedBytes.Load())
		return winner, true, nil
	}

	logDpiEvasionDiag("exp-race",
		"host=%s state=%s decoy_failed=%t raced=true parallel=%d result=fail attempts=%d wins=%d wasted_bytes=%d err=%v",
		host, state, decoyFailed, limit, r.counters.attempts.Load(), r.counters.wins.Load(), r.counters.wastedBytes.Load(), lastErr)
	return nil, true, lastErr
}

// --- Experiment 2: Proven-transport-only reuse pool (cap 1, idle expiry, discard on ssl-fail) ---

type dpiExpReuseEntry struct {
	conn     net.Conn
	dialAddr string
	spec     string
	drop     string
	proven   bool
	epoch    uint64
	openedAt time.Time
}

type dpiExpReusePool struct {
	mu       sync.Mutex
	idleTTL  time.Duration
	maxKeys  int
	entries  map[prewarmKey]*dpiExpReuseEntry
	proven   map[prewarmKey]bool
	counters dpiExpCounters
	// Optional validation hook for unit tests.
	validateFn func(net.Conn) bool
}

func newDpiExpReusePool(idleTTL time.Duration) *dpiExpReusePool {
	if idleTTL <= 0 {
		idleTTL = dpiExpReuseIdleTTL
	}
	return &dpiExpReusePool{
		idleTTL: idleTTL,
		maxKeys: dpiExpReuseMaxKeys,
		entries: make(map[prewarmKey]*dpiExpReuseEntry),
		proven:  make(map[prewarmKey]bool),
	}
}

var dpiEvasionExpReusePool = newDpiExpReusePool(dpiExpReuseIdleTTL)

func (p *dpiExpReusePool) isProvenDrop(drop string) bool {
	return drop == "ttl"
}

func (p *dpiExpReusePool) markProven(netKey, host, dialAddr, drop string, proven bool) {
	if host == "" {
		return
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(dialAddr)}
	p.mu.Lock()
	var toClose net.Conn
	if proven && p.isProvenDrop(drop) {
		p.proven[k] = true
	} else {
		delete(p.proven, k)
		if ent, ok := p.entries[k]; ok {
			toClose = ent.conn
			delete(p.entries, k)
		}
	}
	p.mu.Unlock()
	if toClose != nil {
		_ = toClose.Close()
		p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=discard reason=unproven host=%s net=%s attempts=%d wins=%d wasted_bytes=%d",
			host, netKey, p.counters.attempts.Load(), p.counters.wins.Load(), p.counters.wastedBytes.Load())
	}
}

// put stores at most dpiExpReuseCapPerKey (1) proven ttl transport connection.
// Excess, unproven, non-ttl, or Debug-disabled conns are rejected and NOT stored.
func (p *dpiExpReusePool) put(
	enabled bool,
	netKey, host, dialAddr, spec, drop string,
	proven bool,
	epoch uint64,
	conn net.Conn,
	now time.Time,
) bool {
	if conn == nil || !isDpiExpActive(enabled) || host == "" || dialAddr == "" || spec == "" {
		return false
	}
	if !proven || !p.isProvenDrop(drop) {
		p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=reject reason=unproven_or_nonttl host=%s drop=%s proven=%t attempts=%d wins=%d wasted_bytes=%d",
			host, drop, proven, p.counters.attempts.Load(), p.counters.wins.Load(), p.counters.wastedBytes.Load())
		return false
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(dialAddr)}
	p.mu.Lock()
	var expired []net.Conn
	for ek, ent := range p.entries {
		if now.Sub(ent.openedAt) >= p.idleTTL {
			expired = append(expired, ent.conn)
			delete(p.entries, ek)
		}
	}
	// Hard cap 1 per key: never overwrite or store a second connection for the same key.
	if _, exists := p.entries[k]; exists {
		p.mu.Unlock()
		for _, c := range expired {
			_ = c.Close()
			p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		}
		p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=reject reason=cap_1 host=%s net=%s attempts=%d wins=%d wasted_bytes=%d",
			host, netKey, p.counters.attempts.Load(), p.counters.wins.Load(), p.counters.wastedBytes.Load())
		return false
	}
	if len(p.entries) >= p.maxKeys {
		for oldK, oldEnt := range p.entries {
			expired = append(expired, oldEnt.conn)
			delete(p.entries, oldK)
			break
		}
	}
	p.proven[k] = true
	p.entries[k] = &dpiExpReuseEntry{
		conn:     conn,
		dialAddr: dialAddr,
		spec:     spec,
		drop:     drop,
		proven:   true,
		epoch:    epoch,
		openedAt: now,
	}
	p.mu.Unlock()
	for _, c := range expired {
		_ = c.Close()
		p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
	}
	return true
}

func (p *dpiExpReusePool) take(
	enabled bool,
	netKey, host, dialAddr, spec string,
	epoch uint64,
	now time.Time,
) (net.Conn, bool) {
	if !isDpiExpActive(enabled) || host == "" || dialAddr == "" || spec == "" {
		return nil, false
	}
	att := p.counters.attempts.Add(1)
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(dialAddr)}
	p.mu.Lock()
	ent, ok := p.entries[k]
	if !ok {
		p.mu.Unlock()
		return nil, false
	}
	delete(p.entries, k)
	validateFn := p.validateFn
	p.mu.Unlock()

	if !ent.proven || !p.isProvenDrop(ent.drop) || ent.epoch != epoch || ent.spec != spec || ent.dialAddr != dialAddr {
		if ent.conn != nil {
			_ = ent.conn.Close()
		}
		w := p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=discard reason=mismatch host=%s net=%s attempts=%d wins=%d wasted_bytes=%d",
			host, netKey, att, p.counters.wins.Load(), w)
		return nil, false
	}
	if now.Sub(ent.openedAt) >= p.idleTTL {
		if ent.conn != nil {
			_ = ent.conn.Close()
		}
		w := p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=discard reason=idle_expired host=%s net=%s attempts=%d wins=%d wasted_bytes=%d",
			host, netKey, att, p.counters.wins.Load(), w)
		return nil, false
	}
	alive := isPrewarmConnAlive(ent.conn)
	if validateFn != nil {
		alive = validateFn(ent.conn)
	}
	if !alive {
		if ent.conn != nil {
			_ = ent.conn.Close()
		}
		w := p.counters.wastedBytes.Add(dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=discard reason=dead host=%s net=%s attempts=%d wins=%d wasted_bytes=%d",
			host, netKey, att, p.counters.wins.Load(), w)
		return nil, false
	}
	wins := p.counters.wins.Add(1)
	logDpiEvasionDiag("exp-reuse",
		"event=hit host=%s net=%s attempts=%d wins=%d wasted_bytes=%d",
		host, netKey, att, wins, p.counters.wastedBytes.Load())
	return ent.conn, true
}

func (p *dpiExpReusePool) onSSLFail(netKey, host string) {
	if host == "" {
		return
	}
	p.mu.Lock()
	var toClose []net.Conn
	for k, ent := range p.entries {
		if k.netKey == netKey && k.host == host {
			if ent.conn != nil {
				toClose = append(toClose, ent.conn)
			}
			delete(p.entries, k)
			delete(p.proven, k)
		}
	}
	for k := range p.proven {
		if k.netKey == netKey && k.host == host {
			delete(p.proven, k)
		}
	}
	p.mu.Unlock()
	if len(toClose) > 0 {
		for _, c := range toClose {
			_ = c.Close()
		}
		w := p.counters.wastedBytes.Add(int64(len(toClose)) * dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=discard reason=ssl_fail host=%s net=%s closed=%d attempts=%d wins=%d wasted_bytes=%d",
			host, netKey, len(toClose), p.counters.attempts.Load(), p.counters.wins.Load(), w)
	}
}

func (p *dpiExpReusePool) clearAll(reason string) {
	p.mu.Lock()
	var toClose []net.Conn
	for _, ent := range p.entries {
		if ent.conn != nil {
			toClose = append(toClose, ent.conn)
		}
	}
	clear(p.entries)
	clear(p.proven)
	p.mu.Unlock()
	for _, c := range toClose {
		_ = c.Close()
	}
	if len(toClose) > 0 {
		w := p.counters.wastedBytes.Add(int64(len(toClose)) * dpiExpReuseDiscardWasteBytes)
		logDpiEvasionDiag("exp-reuse",
			"event=clear reason=%s closed=%d attempts=%d wins=%d wasted_bytes=%d",
			reason, len(toClose), p.counters.attempts.Load(), p.counters.wins.Load(), w)
	}
}

func (p *dpiExpReusePool) size() int {
	p.mu.Lock()
	defer p.mu.Unlock()
	return len(p.entries)
}

// --- Experiment 3: Kernel-event drain prototype (Debug-only, default off) ---

type dpiExpKernelDrain struct {
	counters dpiExpCounters
}

var dpiEvasionExpKernelDrain = &dpiExpKernelDrain{}

// waitDecoyFlushedKernelProto prototypes epoll-driven drain detection behind
// the Debug-gated exp_kdrain flag, recording elapsed microseconds vs the target
// settle duration. Falls back cleanly to waitDecoyFlushedWithBaselineDeadline
// whenever epoll setup fails or the fd is unavailable.
func (k *dpiExpKernelDrain) wait(
	enabled bool,
	raw syscall.RawConn,
	settle, pollCap time.Duration,
	sentAt, extDeadline time.Time,
	isClosed func() bool,
	base tcpBaseline,
	hasBase bool,
	decoyLen int,
) (bool, error) {
	if !isDpiExpActive(enabled) {
		return waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, sentAt, extDeadline, isClosed, base, hasBase, decoyLen)
	}
	att := k.counters.attempts.Add(1)
	start := time.Now()
	settleUs := settle.Microseconds()

	if raw == nil {
		w := k.counters.wastedBytes.Add(int64(max(decoyLen, 0)))
		logDpiEvasionDiag("exp-kdrain",
			"fallback=true reason=nil_raw kdrain_us=0 settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
			settleUs, -settleUs, att, k.counters.wins.Load(), w)
		return false, errors.New("kernel-event drain: nil raw conn")
	}

	var dupFD = -1
	ctrlErr := raw.Control(func(fd uintptr) {
		if f, err := unix.Dup(int(fd)); err == nil {
			dupFD = f
		}
	})
	if ctrlErr != nil || dupFD < 0 {
		ok, err := waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, sentAt, extDeadline, isClosed, base, hasBase, decoyLen)
		kdrainUs := time.Since(start).Microseconds()
		logDpiEvasionDiag("exp-kdrain",
			"fallback=true reason=dup_fd kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
			kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), k.counters.wastedBytes.Load())
		return ok, err
	}
	defer unix.Close(dupFD)

	epfd, err := unix.EpollCreate1(unix.EPOLL_CLOEXEC)
	if err != nil {
		ok, ferr := waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, sentAt, extDeadline, isClosed, base, hasBase, decoyLen)
		kdrainUs := time.Since(start).Microseconds()
		logDpiEvasionDiag("exp-kdrain",
			"fallback=true reason=epoll_create kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
			kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), k.counters.wastedBytes.Load())
		return ok, ferr
	}
	defer unix.Close(epfd)

	ev := &unix.EpollEvent{
		Events: unix.EPOLLOUT | unix.EPOLLERR | unix.EPOLLHUP,
		Fd:     int32(dupFD),
	}
	if err := unix.EpollCtl(epfd, unix.EPOLL_CTL_ADD, dupFD, ev); err != nil {
		ok, ferr := waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, sentAt, extDeadline, isClosed, base, hasBase, decoyLen)
		kdrainUs := time.Since(start).Microseconds()
		logDpiEvasionDiag("exp-kdrain",
			"fallback=true reason=epoll_ctl kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
			kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), k.counters.wastedBytes.Load())
		return ok, ferr
	}

	deadline := effectiveWaitDeadline(dpiEvasionQueueWait, extDeadline)
	var events [1]unix.EpollEvent
	var info unix.TCPInfo
	for {
		if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
			w := k.counters.wastedBytes.Add(int64(max(decoyLen, 0)))
			kdrainUs := time.Since(start).Microseconds()
			logDpiEvasionDiag("exp-kdrain",
				"fallback=false result=cancel kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
				kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), w)
			return false, err
		}
		rem := time.Until(deadline)
		if rem <= 0 {
			w := k.counters.wastedBytes.Add(int64(max(decoyLen, 0)))
			kdrainUs := time.Since(start).Microseconds()
			logDpiEvasionDiag("exp-kdrain",
				"fallback=false result=timeout kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
				kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), w)
			return false, waitDeadlineOrCloseErr(extDeadline, isClosed)
		}
		waitMs := int(rem.Milliseconds())
		if waitMs < 1 {
			waitMs = 1
		}
		if waitMs > 50 {
			waitMs = 50
		}
		n, eerr := unix.EpollWait(epfd, events[:], waitMs)
		if eerr == unix.EINTR {
			continue
		}
		if eerr != nil {
			ok, ferr := waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, sentAt, extDeadline, isClosed, base, hasBase, decoyLen)
			kdrainUs := time.Since(start).Microseconds()
			logDpiEvasionDiag("exp-kdrain",
				"fallback=true reason=epoll_wait kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
				kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), k.counters.wastedBytes.Load())
			return ok, ferr
		}
		if n > 0 && (events[0].Events&(unix.EPOLLERR|unix.EPOLLHUP) != 0) {
			w := k.counters.wastedBytes.Add(int64(max(decoyLen, 0)))
			kdrainUs := time.Since(start).Microseconds()
			logDpiEvasionDiag("exp-kdrain",
				"fallback=false result=hup kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
				kdrainUs, settleUs, kdrainUs-settleUs, att, k.counters.wins.Load(), w)
			return false, nil
		}
		if n > 0 && readTcpInfoInto(raw, &info) {
			if decoyQueueDrained(&info, base, hasBase, decoyLen) && readWmemAlloc(raw) <= 0 {
				wins := k.counters.wins.Add(1)
				kdrainUs := time.Since(start).Microseconds()
				logDpiEvasionDiag("exp-kdrain",
					"fallback=false result=drained kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
					kdrainUs, settleUs, kdrainUs-settleUs, att, wins, k.counters.wastedBytes.Load())
				return true, nil
			}
		} else if n > 0 && readWmemAlloc(raw) <= 0 {
			wins := k.counters.wins.Add(1)
			kdrainUs := time.Since(start).Microseconds()
			logDpiEvasionDiag("exp-kdrain",
				"fallback=false result=wmem_zero kdrain_us=%d settle_us=%d delta_us=%d attempts=%d wins=%d wasted_bytes=%d",
				kdrainUs, settleUs, kdrainUs-settleUs, att, wins, k.counters.wastedBytes.Load())
			return true, nil
		}
	}
}

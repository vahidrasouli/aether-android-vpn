//go:build linux

package internet

import (
	"bytes"
	"context"
	"errors"
	"fmt"
	"io"
	"net"
	"net/netip"
	"os"
	"strings"
	"sync"
	"sync/atomic"
	"syscall"
	"time"

	"golang.org/x/sys/unix"
)
type prewarmKey struct {
	netKey string
	host   string
	family string
}

func prewarmFamilyForAddr(addr string) string {
	host, _, err := net.SplitHostPort(addr)
	if err != nil {
		host = addr
	}
	host = strings.Trim(host, "[]")
	if ip, parseErr := netip.ParseAddr(host); parseErr == nil {
		if ip.Unmap().Is6() {
			return "v6"
		}
		return "v4"
	}
	return "host"
}

type prewarmConn struct {
	conn     net.Conn
	dialAddr string
	spec     string
	epoch    uint64
	openedAt time.Time
}

type prewarmStrategy struct {
	dialAddr string
	spec     string
	drop     string
	ttl      int
	worked   bool
	epoch    uint64
	dialFn   func(context.Context, string) (net.Conn, error)
}

type prewarmConnPool struct {
	mu         sync.Mutex
	maxPerKey  int
	maxKeys    int
	idleTTL    time.Duration
	conns      map[prewarmKey][]*prewarmConn
	strategies map[prewarmKey]*prewarmStrategy
	inFlight   map[prewarmKey]int
	sem        chan struct{}
	wrapFn     func(net.Conn, string) net.Conn
	validateFn func(net.Conn) bool

	hits            atomic.Int64
	misses          atomic.Int64
	warmed          atomic.Int64
	droppedTTL      atomic.Int64
	droppedNet      atomic.Int64
	droppedState    atomic.Int64
	droppedSSLFail  atomic.Int64
	droppedMismatch atomic.Int64
}

func isPrewarmConnAlive(conn net.Conn) bool {
	if conn == nil {
		return false
	}
	sc := unwrapSyscallConn(conn)
	if sc == nil {
		return true
	}
	raw, err := sc.SyscallConn()
	if err != nil {
		return false
	}
	info := readTcpInfo(raw)
	if info == nil {
		return true
	}
	return info.State == bpfTcpEstablished
}

func newPrewarmConnPool() *prewarmConnPool {
	return &prewarmConnPool{
		maxPerKey:  dpiEvasionPrewarmMaxPerKey,
		maxKeys:    dpiEvasionPrewarmMaxKeys,
		idleTTL:    dpiEvasionPrewarmIdleTTL,
		conns:      make(map[prewarmKey][]*prewarmConn),
		strategies: make(map[prewarmKey]*prewarmStrategy),
		inFlight:   make(map[prewarmKey]int),
		sem:        make(chan struct{}, dpiEvasionPrewarmMaxInFlight),
	}
}

func (p *prewarmConnPool) applyTuning(maxPerKey int, idleTTL time.Duration) {
	maxPerKey = clampInt(maxPerKey, dpiEvasionPrewarmMaxPerKeyMin, dpiEvasionPrewarmMaxPerKeyMax)
	if idleTTL <= 0 {
		idleTTL = dpiEvasionPrewarmIdleTTL
	}
	idleTTL = clampDuration(
		idleTTL,
		time.Duration(dpiEvasionPrewarmIdleMinSec)*time.Second,
		time.Duration(dpiEvasionPrewarmIdleMaxSec)*time.Second,
	)
	p.mu.Lock()
	p.maxPerKey = maxPerKey
	p.idleTTL = idleTTL
	p.mu.Unlock()
}

func (p *prewarmConnPool) closeConns(conns []net.Conn) {
	for _, c := range conns {
		if c != nil {
			_ = c.Close()
		}
	}
}

func (p *prewarmConnPool) evictExpiredLocked(now time.Time) []net.Conn {
	var toClose []net.Conn
	for k, list := range p.conns {
		kept := list[:0]
		for _, pc := range list {
			if pc == nil {
				continue
			}
			if now.Sub(pc.openedAt) >= p.idleTTL {
				toClose = append(toClose, pc.conn)
				p.droppedTTL.Add(1)
				continue
			}
			kept = append(kept, pc)
		}
		if len(kept) == 0 {
			delete(p.conns, k)
		} else {
			p.conns[k] = kept
		}
	}
	return toClose
}

func (p *prewarmConnPool) registerDialer(netKey, host, dialAddr, spec string, epoch uint64, dialFn func(context.Context, string) (net.Conn, error)) {
	if host == "" || dialAddr == "" || spec == "" || dialFn == nil {
		return
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(dialAddr)}
	p.mu.Lock()
	st, ok := p.strategies[k]
	if !ok {
		if len(p.strategies) >= p.maxKeys {
			for oldK := range p.strategies {
				if len(p.conns[oldK]) == 0 && p.inFlight[oldK] == 0 {
					delete(p.strategies, oldK)
					break
				}
			}
			if len(p.strategies) >= p.maxKeys {
				p.mu.Unlock()
				return
			}
		}
		st = &prewarmStrategy{}
		p.strategies[k] = st
	}
	st.dialAddr = dialAddr
	st.spec = spec
	st.epoch = epoch
	st.dialFn = dialFn
	p.mu.Unlock()
}

func (p *prewarmConnPool) markWorkedAndSchedule(netKey, host, drop string, usedTtl int) {
	// Prewarm strictly for proven winning drop=ttl (never ipopt/md5/frag/frag_tcp/plain).
	if host == "" || drop != "ttl" {
		return
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(host)}
	epoch := dpiEvasionNetEpoch.Load()
	p.mu.Lock()
	st, ok := p.strategies[k]
	if !ok {
		p.mu.Unlock()
		return
	}
	st.worked = true
	st.drop = drop
	st.ttl = usedTtl
	st.epoch = epoch
	dialAddr := st.dialAddr
	spec := st.spec
	dialFn := st.dialFn
	p.mu.Unlock()
	if dialFn != nil && dialAddr != "" && spec != "" {
		p.schedulePrewarm(netKey, host, dialAddr, spec, epoch, dialFn)
	}
}

func (p *prewarmConnPool) discardSummary() string {
	return fmt.Sprintf("discard_ttl=%d discard_net=%d discard_state=%d discard_ssl_fail=%d discard_mismatch=%d",
		p.droppedTTL.Load(), p.droppedNet.Load(), p.droppedState.Load(), p.droppedSSLFail.Load(), p.droppedMismatch.Load())
}

// onSSLFail immediately disables prewarming for (netKey, host) and drains any pooled idle conns.
func (p *prewarmConnPool) onSSLFail(netKey, host string) {
	if host == "" {
		return
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(host)}
	p.mu.Lock()
	if st, ok := p.strategies[k]; ok {
		st.worked = false
	}
	var toClose []net.Conn
	for _, pc := range p.conns[k] {
		if pc != nil && pc.conn != nil {
			toClose = append(toClose, pc.conn)
		}
	}
	delete(p.conns, k)
	p.mu.Unlock()
	if len(toClose) > 0 {
		p.droppedSSLFail.Add(int64(len(toClose)))
		logDpiEvasionDiag("prewarm-pool", "event=drain reason=ssl_fail host=%s net=%s closed=%d %s",
			host, netKey, len(toClose), p.discardSummary())
		p.closeConns(toClose)
	}
}

func (p *prewarmConnPool) take(netKey, host, dialAddr, spec string, epoch uint64, now time.Time) (net.Conn, bool) {
	if host == "" || dialAddr == "" || spec == "" {
		return nil, false
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(dialAddr)}
	p.mu.Lock()
	toClose := p.evictExpiredLocked(now)
	var picked net.Conn
	var discarded bool
	validateFn := p.validateFn
	list := p.conns[k]
	for len(list) > 0 {
		pc := list[0]
		list = list[1:]
		if pc == nil || pc.conn == nil {
			continue
		}
		if pc.epoch != epoch {
			toClose = append(toClose, pc.conn)
			p.droppedNet.Add(1)
			discarded = true
			continue
		}
		if now.Sub(pc.openedAt) >= p.idleTTL {
			toClose = append(toClose, pc.conn)
			p.droppedTTL.Add(1)
			discarded = true
			continue
		}
		if pc.dialAddr != dialAddr || pc.spec != spec {
			toClose = append(toClose, pc.conn)
			p.droppedMismatch.Add(1)
			discarded = true
			continue
		}
		alive := false
		if validateFn != nil {
			alive = validateFn(pc.conn)
		} else {
			alive = isPrewarmConnAlive(pc.conn)
		}
		if !alive {
			toClose = append(toClose, pc.conn)
			p.droppedState.Add(1)
			discarded = true
			continue
		}
		picked = pc.conn
		break
	}
	if len(list) == 0 {
		delete(p.conns, k)
	} else {
		p.conns[k] = list
	}
	poolLen := len(p.conns[k])
	p.mu.Unlock()

	p.closeConns(toClose)

	if discarded || len(toClose) > 0 {
		logDpiEvasionDiag("prewarm-pool", "event=discard host=%s net=%s closed=%d %s",
			host, netKey, len(toClose), p.discardSummary())
	}

	if picked != nil {
		h := p.hits.Add(1)
		m := p.misses.Load()
		rate := 0.0
		if h+m > 0 {
			rate = float64(h) / float64(h+m)
		}
		logDpiEvasionDiag("prewarm-pool", "event=hit host=%s net=%s hits=%d misses=%d hit_rate=%.2f pool=%d %s",
			host, netKey, h, m, rate, poolLen, p.discardSummary())
		return picked, true
	}
	p.misses.Add(1)
	return nil, false
}

func (p *prewarmConnPool) schedulePrewarm(netKey, host, dialAddr, spec string, epoch uint64, dialFn func(context.Context, string) (net.Conn, error)) {
	if host == "" || dialAddr == "" || spec == "" || dialFn == nil {
		return
	}
	k := prewarmKey{netKey: netKey, host: host, family: prewarmFamilyForAddr(dialAddr)}
	now := time.Now()
	p.mu.Lock()
	toClose := p.evictExpiredLocked(now)
	st := p.strategies[k]
	if st == nil || !st.worked || st.epoch != epoch {
		p.mu.Unlock()
		p.closeConns(toClose)
		return
	}
	curCount := len(p.conns[k]) + p.inFlight[k]
	if curCount >= p.maxPerKey {
		p.mu.Unlock()
		p.closeConns(toClose)
		return
	}
	if _, exists := p.conns[k]; !exists && len(p.conns) >= p.maxKeys {
		p.mu.Unlock()
		p.closeConns(toClose)
		return
	}
	select {
	case p.sem <- struct{}{}:
	default:
		p.mu.Unlock()
		p.closeConns(toClose)
		return
	}
	p.inFlight[k]++
	p.mu.Unlock()
	p.closeConns(toClose)

	go func() {
		defer func() {
			<-p.sem
			p.mu.Lock()
			if p.inFlight[k] > 1 {
				p.inFlight[k]--
			} else {
				delete(p.inFlight, k)
			}
			p.mu.Unlock()
		}()
		if dpiEvasionNetEpoch.Load() != epoch {
			return
		}
		pctx, cancel := context.WithTimeout(context.Background(), dpiEvasionPrewarmDialTimeout)
		conn, err := dialFn(pctx, dialAddr)
		cancel()
		if err != nil || conn == nil {
			if conn != nil {
				_ = conn.Close()
			}
			return
		}
		if dpiEvasionNetEpoch.Load() != epoch {
			_ = conn.Close()
			p.droppedNet.Add(1)
			return
		}
		wrapped := conn
		if p.wrapFn != nil {
			wrapped = p.wrapFn(conn, spec)
		} else {
			wrapped = wrapDpiEvasion(conn, spec)
		}
		p.mu.Lock()
		if dpiEvasionNetEpoch.Load() != epoch || len(p.conns[k]) >= p.maxPerKey {
			p.mu.Unlock()
			_ = wrapped.Close()
			return
		}
		p.conns[k] = append(p.conns[k], &prewarmConn{
			conn:     wrapped,
			dialAddr: dialAddr,
			spec:     spec,
			epoch:    epoch,
			openedAt: time.Now(),
		})
		poolLen := len(p.conns[k])
		p.mu.Unlock()
		w := p.warmed.Add(1)
		logDpiEvasionDiag("prewarm-pool", "event=warm host=%s net=%s warmed=%d pool=%d",
			host, netKey, w, poolLen)
	}()
}

func (p *prewarmConnPool) clearAll(reason string) {
	p.mu.Lock()
	var toClose []net.Conn
	for _, list := range p.conns {
		for _, pc := range list {
			if pc != nil && pc.conn != nil {
				toClose = append(toClose, pc.conn)
			}
		}
	}
	clear(p.conns)
	clear(p.strategies)
	p.mu.Unlock()
	if len(toClose) > 0 {
		p.droppedNet.Add(int64(len(toClose)))
		logDpiEvasionDiag("prewarm-pool", "event=clear reason=%s closed=%d", reason, len(toClose))
		p.closeConns(toClose)
	}
}

func (p *prewarmConnPool) stats() (hits, misses, warmed, droppedTTL, droppedNet int64, poolConns int) {
	p.mu.Lock()
	for _, list := range p.conns {
		poolConns += len(list)
	}
	p.mu.Unlock()
	return p.hits.Load(), p.misses.Load(), p.warmed.Load(), p.droppedTTL.Load(), p.droppedNet.Load(), poolConns
}

func dialDpiEvasionTCP(ctx context.Context, dialAddr, dpiSpec string, dialFn func(context.Context, string) (net.Conn, error)) (net.Conn, error) {
	cfg := loadDpiEvasionConfig(dpiSpec)
	if cfg == nil || cfg.mode != dpiEvasionDecoySni || shouldSkipDpiEvasionAddr(dialAddr, true) {
		conn, err := dialFn(ctx, dialAddr)
		if err != nil {
			return nil, err
		}
		return wrapDpiEvasion(conn, dpiSpec), nil
	}
	observeDpiEvasionNetHint()
	if cfg := loadDpiEvasionConfig(dpiSpec); cfg != nil {
		dpiEvasionPrewarmPool.applyTuning(cfg.tuning.prewarmMaxPerKey, cfg.tuning.prewarmIdleTTL)
	}
	epoch, _, _ := currentNetContext()
	netKey := currentCacheNetKey()
	host, _, splitErr := net.SplitHostPort(dialAddr)
	if splitErr != nil {
		host = dialAddr
	}
	if isDpiExpActive(cfg.tuning.expReuse) {
		if reused, ok := dpiEvasionExpReusePool.take(cfg.tuning.expReuse, netKey, host, dialAddr, dpiSpec, epoch, time.Now()); ok {
			if dc, ok := reused.(*decoySniConn); ok {
				dc.fromPrewarm.Store(true)
			}
			return reused, nil
		}
	}
	if pooled, ok := dpiEvasionPrewarmPool.take(netKey, host, dialAddr, dpiSpec, epoch, time.Now()); ok {
		dpiEvasionPrewarmPool.registerDialer(netKey, host, dialAddr, dpiSpec, epoch, dialFn)
		if dc, ok := pooled.(*decoySniConn); ok {
			dc.fromPrewarm.Store(true)
		}
		// Do NOT auto-refill on pool hit; refill only after worked() on a fresh conn.
		return pooled, nil
	}
	var conn net.Conn
	var err error
	if isDpiExpActive(cfg.tuning.expDialRace) {
		_, iface, netType := currentNetContext()
		pKey := makePlannerKey(iface, netType, host, false)
		state, decoyFailed := dpiEvasionPlanner.decoyFailureState(pKey)
		conn, _, err = dpiEvasionExpDialRace.dial(ctx, cfg.tuning.expDialRace, host, dialAddr, state, decoyFailed, dialFn)
	} else {
		conn, err = dialFn(ctx, dialAddr)
	}
	if err != nil {
		return nil, err
	}
	dpiEvasionPrewarmPool.registerDialer(netKey, host, dialAddr, dpiSpec, epoch, dialFn)
	return wrapDpiEvasion(conn, dpiSpec), nil
}

// wrapDpiEvasion wraps newly dialed TCP connections when DISCOVERED_DPI_EVASION is active.
// Called from transport/internet/system_dialer.go#DefaultSystemDialer.Dial after VpnService.protect(fd) and before
// the first TLS ClientHello write.
func wrapDpiEvasion(conn net.Conn, spec string) net.Conn {
	if conn == nil {
		return nil
	}
	isTCP, ipv6 := isTcpRemoteAddr(conn.RemoteAddr())
	if !isTCP {
		return conn
	}
	if conn.RemoteAddr() != nil && shouldSkipDpiEvasionAddr(conn.RemoteAddr().String(), false) {
		return conn
	}
	cfg := loadDpiEvasionConfig(spec)
	if cfg == nil || cfg.mode == dpiEvasionOff {
		return conn
	}
	if cfg.mode == dpiEvasionDecoySni && conn.RemoteAddr() != nil && shouldSkipDpiEvasionAddr(conn.RemoteAddr().String(), true) {
		return conn
	}
	sc := unwrapSyscallConn(conn)
	if sc == nil {
		dstHost, _ := remoteHostIP(conn.RemoteAddr())
		logDpiEvasionThrottled("skip-nosock", "skipped tcp=%v reason=underlying conn (%T) does not expose syscall.Conn", conn.RemoteAddr(), conn)
		logDpiEvasionDiag("conn-trace",
			"conn_id=0 dst_ip=%s real_sni=- drop_mode=%s cfg_ttl=%d eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=no_syscall_conn(%T)",
			dstHost, cfg.drop, cfg.ttl, conn)
		return conn
	}
	raw, err := sc.SyscallConn()
	if err != nil {
		dstHost, _ := remoteHostIP(conn.RemoteAddr())
		logDpiEvasionThrottled("skip-rawconn", "skipped tcp=%v reason=SyscallConn error: %v", conn.RemoteAddr(), err)
		logDpiEvasionDiag("conn-trace",
			"conn_id=0 dst_ip=%s real_sni=- drop_mode=%s cfg_ttl=%d eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=rawconn_err:%v",
			dstHost, cfg.drop, cfg.ttl, err)
		return conn
	}
	switch cfg.mode {
	case dpiEvasionDecoySni:
		_, sockIface := readConnMarkAndIface(raw)
		observeDpiEvasionLocalEndpoint(conn.LocalAddr(), sockIface)
		host, targetIP := remoteHostIP(conn.RemoteAddr())
		isForced := cfg.tuning.forceStrategy != dpiForceStrategyAuto
		if cfg.drop == "auto" && !ipv6 && !isForced {
			if bypass, reason := dpiEvasionDropCache.shouldBypassPlain(host, cfg.drop); bypass {
				if shouldLogHostWindow("wrap_bypass", host, reason) {
					_, iface, netType := currentNetContext()
					logDpiEvasionThrottled("fallback-plain",
						"comp=fallback-plain host=%s sni=%s iface=%s net_type=%s reason=%s ttl_s=%d",
						host, cfg.sni, iface, netType, reason, int(plainFallbackShortTTL.Seconds()))
					logDpiEvasionDiag("conn-trace",
						"conn_id=0 dst_ip=%s real_sni=- drop_mode=plain cfg_ttl=%d eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:%s",
						host, cfg.ttl, reason)
				}
				return conn
			}
		}
		chosenSNI := cfg.sni
		poolReason := "hex"
		fpProfile := defaultDecoyTemplateProfile()
		if cfg.method != "hex" {
			chosenSNI, poolReason = dpiEvasionDecoyPool.pick(currentDecoyPoolKey(host), cfg.sni, cfg.autoSni)
			fpProfile = selectDecoyTemplateProfile(dpiEvasionConnSeq.Load())
		}
		if !cfg.dnsRedirect {
			warnIfUnrelatedDecoyTarget(chosenSNI, targetIP)
		}
		cid := dpiEvasionConnSeq.Add(1)
		effDrop, effTtl, effHops := dpiEvasionDropCache.pickWithHopsForSNIMode(host, chosenSNI, cfg.drop, cfg.ttl, ipv6, cfg.drop == "auto" && !ipv6 && !isForced)
		logDpiEvasionDiag("decoy-pool", "cid=%d host=%s chosen_sni=%s user_sni=%s auto=%t reason=%s fp=%s",
			cid, host, chosenSNI, cfg.sni, cfg.autoSni, poolReason, fpProfile.id)
		logDpiEvasionThrottled("wrap-decoy", "cid=%d ip=%v mode=decoy_sni method=%s sni=%s ttl=%d drop=%s cfg_drop=%s",
			cid, conn.RemoteAddr(), cfg.method, chosenSNI, effTtl, effDrop, cfg.drop)
		logDpiEvasionDiag("tuning", "%s", formatEffectiveDpiTuning(cid, cfg.tuning))
		return &decoySniConn{
			Conn:          conn,
			sc:            sc,
			raw:           raw,
			ipv6:          ipv6,
			host:          host,
			sni:           chosenSNI,
			userSni:       cfg.sni,
			autoSni:       cfg.autoSni,
			fpProfile:     fpProfile,
			ttl:           effTtl,
			cfgTtl:        cfg.ttl,
			cachedHops:    effHops,
			hasFreshPick:  cfg.drop == "auto" && !ipv6 && !isForced,
			method:        cfg.method,
			drop:          effDrop,
			allowFallback: cfg.drop == "auto" && !ipv6 && !isForced,
			rawHex:        cfg.raw,
			fresh:         cfg.fresh,
			strict:        cfg.strict,
			tuning:        cfg.tuning,
			connID:        cid,
			openedAt:      time.Now(),
			streamEnabled: true,
			streamTimeout: dpiStreamCollectTimeout,
		}
	case dpiEvasionTcpOob, dpiEvasionTtl:
		if cfg.tuning.forceStrategy == dpiForceStrategyShard || cfg.tuning.forceStrategy == dpiForceStrategyCombo {
			logDpiEvasionDiag("coverage", "reason=step_desync_no_parser action=passthrough")
		}
		logDpiEvasionThrottled("wrap-step", "wrapped tcp=%v mode=%s steps=%d",
			conn.RemoteAddr(), cfg.mode, len(cfg.steps))
		return &stepDesyncConn{
			Conn:   conn,
			sc:     sc,
			raw:    raw,
			mode:   cfg.mode,
			steps:  cfg.steps,
			ipv6:   ipv6,
			defTtl: -1,
		}
	default:
		return conn
	}
}

type stepDesyncConn struct {
	net.Conn
	sc            syscall.Conn
	raw           syscall.RawConn
	mode          dpiEvasionMode
	steps         []dpiEvasionStep
	ipv6          bool
	idx           int
	defTtl        int
	urgentSent    bool
	writeDeadline atomic.Int64
}

func (c *stepDesyncConn) Upstream() any       { return c.Conn }
func (c *stepDesyncConn) NetConn() net.Conn   { return c.Conn }
func (c *stepDesyncConn) RawConn() net.Conn   { return c.Conn }
func (c *stepDesyncConn) SyscallConn() (syscall.RawConn, error) {
	if c.raw != nil {
		return c.raw, nil
	}
	if c.sc != nil {
		return c.sc.SyscallConn()
	}
	return nil, errors.New("underlying connection is not a syscall.Conn")
}

func (c *stepDesyncConn) SetDeadline(t time.Time) error {
	c.storeWriteDeadline(t)
	return c.Conn.SetDeadline(t)
}

func (c *stepDesyncConn) SetWriteDeadline(t time.Time) error {
	c.storeWriteDeadline(t)
	return c.Conn.SetWriteDeadline(t)
}

func (c *stepDesyncConn) storeWriteDeadline(t time.Time) {
	var d int64
	if !t.IsZero() {
		d = t.UnixNano()
	}
	c.writeDeadline.Store(d)
}

func (c *stepDesyncConn) Write(p []byte) (int, error) {
	if c.idx >= len(c.steps) {
		return c.Conn.Write(p)
	}
	stepIdx := c.idx
	step := c.steps[stepIdx]
	c.idx++
	if step.passthrough {
		return c.Conn.Write(p)
	}
	raw, err := c.SyscallConn()
	if err != nil {
		if c.mode == dpiEvasionTtl {
			logDpiEvasionThrottled("ttl-nosock", "skipped tcp=%v mode=ttl reason=%v", c.RemoteAddr(), err)
			return 0, fmt.Errorf("dpi-evasion ttl: no socket: %w", err)
		}
		logDpiEvasionThrottled("oob-nosock", "fallback tcp=%v mode=oob reason=%v", c.RemoteAddr(), err)
		return c.Conn.Write(p)
	}

	if c.mode == dpiEvasionTcpOob {
		if c.urgentSent {
			if err := c.waitAcked(raw); err != nil {
				c.idx = stepIdx
				return 0, err
			}
		}
		n, err := c.writeOob(raw, p, step.value)
		if err == nil {
			logDpiEvasionThrottled("fire-oob", "fired tcp=%v mode=oob step=%d byte=%d path=oob", c.RemoteAddr(), stepIdx, step.value)
		} else {
			logDpiEvasionThrottled("err-oob", "fallback tcp=%v mode=oob step=%d reason=%v", c.RemoteAddr(), stepIdx, err)
		}
		return n, err
	}

	// TTL Desync mode: temporarily set IP_TTL / IPV6_UNICAST_HOPS for this write only.
	if c.defTtl < 0 {
		def, err := getSockTtl(raw, c.ipv6)
		if err != nil {
			logDpiEvasionThrottled("ttl-read-err", "fallback tcp=%v mode=ttl reason=read default TTL: %v", c.RemoteAddr(), err)
			return 0, fmt.Errorf("dpi-evasion ttl: read default TTL: %w", err)
		}
		c.defTtl = def
	}
	if err := setSockTtl(raw, c.ipv6, int(step.value)); err != nil {
		logDpiEvasionThrottled("ttl-set-err", "fallback tcp=%v mode=ttl reason=set TTL %d: %v", c.RemoteAddr(), step.value, err)
		return 0, fmt.Errorf("dpi-evasion ttl: set TTL %d: %w", step.value, err)
	}
	n, err := c.Conn.Write(p)
	// Match upstream dialmode_ttl_linux.go: wait 1ms first so the low-TTL segment leaves the socket.
	if !waitStepTtlSent(raw) {
		logDpiEvasionThrottled("ttl-drain-warn", "tcp=%v mode=ttl step=%d ttl=%d not flushed within 1ms, restoring default TTL %d",
			c.RemoteAddr(), stepIdx, step.value, c.defTtl)
	}
	if rerr := setSockTtl(raw, c.ipv6, c.defTtl); rerr != nil && err == nil {
		if isBenignRestoreErr(rerr) {
			statRestoreSkipped.Add(1)
		} else {
			err = fmt.Errorf("dpi-evasion ttl: restore default TTL: %w", rerr)
		}
	}
	if err == nil {
		logDpiEvasionThrottled("fire-ttl", "fired tcp=%v mode=ttl step=%d ttl=%d path=ttl", c.RemoteAddr(), stepIdx, step.value)
	}
	return n, err
}

func waitStepTtlSent(raw syscall.RawConn) bool {
	time.Sleep(dpiEvasionPollInterval)
	info := readTcpInfo(raw)
	if info == nil {
		return true
	}
	return info.Notsent_bytes == 0
}

func (c *stepDesyncConn) writeOob(raw syscall.RawConn, p []byte, urgentByte byte) (int, error) {
	data := make([]byte, len(p)+1)
	copy(data, p)
	data[len(p)] = urgentByte

	var sent int
	var sendErr error
	ctrlErr := raw.Write(func(fd uintptr) bool {
		n, e := unix.SendmsgN(int(fd), data, nil, nil, unix.MSG_OOB)
		if e == unix.EAGAIN || e == unix.EWOULDBLOCK {
			return false
		}
		sent, sendErr = n, e
		return true
	})
	if ctrlErr != nil {
		return 0, ctrlErr
	}
	if sendErr != nil {
		return 0, sendErr
	}
	c.urgentSent = true
	if sent < len(data) {
		return min(sent, len(p)), fmt.Errorf("dpi-evasion oob: short urgent send (%d of %d bytes)", sent, len(data))
	}
	return len(p), nil
}

func (c *stepDesyncConn) waitAcked(raw syscall.RawConn) error {
	deadline := time.Now().Add(dpiEvasionAckLimit)
	for {
		info := readTcpInfo(raw)
		if info == nil {
			return nil
		}
		if info.State != tcpStateEstablishedState && info.State != tcpStateCloseWaitState {
			return nil
		}
		if info.Unacked == 0 && info.Notsent_bytes == 0 {
			return nil
		}
		now := time.Now()
		rtt, _ := rttFromTCPInfo(info)
		sleep := min(rttPollInterval(rtt, dpiEvasionAckInterval), deadline.Sub(now))
		if d := c.writeDeadline.Load(); d != 0 {
			if now.UnixNano() >= d {
				return os.ErrDeadlineExceeded
			}
			sleep = min(sleep, time.Duration(d-now.UnixNano()))
		}
		if sleep <= 0 {
			return fmt.Errorf("dpi-evasion oob: peer did not ack within %v", dpiEvasionAckLimit)
		}
		time.Sleep(sleep)
	}
}

type tcpBaseline struct {
	bytesAcked    uint64
	bytesRetrans  uint64
	totalRetrans  uint32
	bytesReceived uint64
}

type decoyAttempt struct {
	host         string
	sni          string
	realSni      string
	drop         string
	path         string
	ttl          int
	hops         int
	swapMs       int64
	settleMs     int64
	settleCapped bool
	decoyLen     int
	decoySid     []byte
	realSid      []byte
	base         tcpBaseline
	hasBaseline  bool
	sentAt       time.Time
}

type decoySniConn struct {
	net.Conn
	sc            syscall.Conn
	raw           syscall.RawConn
	ipv6          bool
	host          string
	sni           string
	userSni       string
	autoSni       bool
	fpProfile     decoyTemplateProfile
	cfgTtl        int
	method        string
	allowFallback bool
	rawHex        []byte
	fresh         [][2]int
	strict        bool
	tuning        dpiEvasionTuning
	connID        uint64
	openedAt      time.Time
	writeDeadline atomic.Int64
	closed        atomic.Bool
	rxBytes         atomic.Int64
	txBytes         atomic.Int64
	confirmAtNano   atomic.Int64
	confirmBaseRx   atomic.Int64
	confirmBaseTx   atomic.Int64
	lastProgressRx  atomic.Int64
	lastProgressTx  atomic.Int64
	progressExtends atomic.Int32
	sslFailLogged   atomic.Bool
	fromPrewarm     atomic.Bool
	connTraceLogged atomic.Bool
	failureRecorded atomic.Bool
	plannerRecorded atomic.Bool
	shortCleanWin   atomic.Bool
	sawAlert      atomic.Bool
	lastMatch     atomic.Value
	phase         atomic.Int32
	fastPath      atomic.Bool
	attempt       atomic.Pointer[decoyAttempt]
	closing       atomic.Pointer[unix.TCPInfo]
	presetHello   atomic.Pointer[[]byte]
	reached            atomic.Bool
	answered           atomic.Bool
	verdictDone        atomic.Bool
	respChecked        atomic.Bool
	realHelloVerified  atomic.Bool
	handshakeConfirmed atomic.Bool
	workedRecorded     atomic.Bool
	shRecordEnd        atomic.Int64
	// Single owner mutex for mutable pick state (drop, ttl, cachedHops, hasFreshPick).
	// Never held across network waits.
	stateMu      sync.Mutex
	drop         string
	ttl          int
	cachedHops   int
	hasFreshPick bool
	respMu        sync.Mutex
	respHead      []byte
	verdictTimer  atomic.Pointer[time.Timer]
	// First-flight TLS ClientHello stream collector (Phase A).
	streamEnabled bool
	streamFlusher func(buf []byte, meta streamHelloMeta) (int, error)
	streamAfterFn func(d time.Duration, f func()) streamTimer
	streamTimeout time.Duration
	streamWriteMu sync.Mutex
	streamMu      sync.Mutex
	streamState         streamConnState
	streamParser        clientHelloStreamParser
	streamMeta          streamHelloMeta
	streamHasMeta       atomic.Bool
	coverageLogged      atomic.Bool
	coveragePassthrough atomic.Bool
	streamBuf           *[]byte
	streamStart         time.Time
	streamTimer         streamTimer
	streamSticky        error
	streamLogged        atomic.Bool
	closeOnce           sync.Once
	closeErr            error
}

type streamTimer interface {
	Stop() bool
}

type streamConnState int

const (
	streamStateCollecting streamConnState = iota
	streamStatePassthrough
	streamStateClosed
)

func (c *decoySniConn) stopStreamTimerLocked() {
	if c.streamTimer != nil {
		c.streamTimer.Stop()
		c.streamTimer = nil
	}
}

func (c *decoySniConn) discardStreamCollector() {
	c.streamMu.Lock()
	c.stopStreamTimerLocked()
	buf := c.streamBuf
	c.streamBuf = nil
	c.streamState = streamStateClosed
	c.streamMu.Unlock()
	if buf != nil {
		putStreamBuf(buf)
	}
}

func (c *decoySniConn) armStreamTimerLocked() {
	if c.streamTimer != nil {
		return
	}
	d := c.streamTimeout
	if d <= 0 {
		d = dpiStreamCollectTimeout
	}
	after := c.streamAfterFn
	if after == nil {
		after = func(dur time.Duration, fn func()) streamTimer {
			return time.AfterFunc(dur, fn)
		}
	}
	c.streamTimer = after(d, c.onStreamCollectTimeout)
}

func (c *decoySniConn) onStreamCollectTimeout() {
	c.streamWriteMu.Lock()
	defer c.streamWriteMu.Unlock()

	c.streamMu.Lock()
	if c.streamState != streamStateCollecting || c.closed.Load() || c.streamBuf == nil || len(*c.streamBuf) == 0 {
		c.streamMu.Unlock()
		return
	}
	bufPtr := c.streamBuf
	c.streamBuf = nil
	c.streamTimer = nil
	c.streamState = streamStatePassthrough
	records := c.streamParser.recordCount
	start := c.streamStart
	c.streamMu.Unlock()

	defer putStreamBuf(bufPtr)
	data := *bufPtr
	var collectMs int64
	if !start.IsZero() {
		collectMs = time.Since(start).Milliseconds()
	}
	c.logStreamEvent("failopen", len(data), records, collectMs, streamReasonCollectTimeout)
	if _, err := c.writeAllUnderlying(data); err != nil {
		c.setStreamStickyErr(err)
	}
}

func (c *decoySniConn) setStreamStickyErr(err error) {
	if err == nil {
		return
	}
	c.streamMu.Lock()
	if c.streamSticky == nil {
		c.streamSticky = err
	}
	c.streamMu.Unlock()
}

func (c *decoySniConn) getStreamStickyErr() error {
	c.streamMu.Lock()
	err := c.streamSticky
	c.streamMu.Unlock()
	return err
}

func (c *decoySniConn) logStreamEvent(event string, bytes, records int, collectMs int64, reason streamParseReason) {
	if !c.streamLogged.CompareAndSwap(false, true) {
		return
	}
	logDpiEvasionDiag("stream", "event=%s bytes=%d records=%d collect_ms=%d reason=%s",
		event, bytes, records, collectMs, reason)
}

func (c *decoySniConn) logCoverageEvent(ech, outerSNI bool, reason, action string) {
	if !c.coverageLogged.CompareAndSwap(false, true) {
		return
	}
	logDpiEvasionDiag("coverage", "ech=%t outer_sni=%t reason=%s action=%s",
		ech, outerSNI, reason, action)
}

func (c *decoySniConn) logFamilyCoverage(family, reason, action string) {
	if !c.coverageLogged.CompareAndSwap(false, true) {
		return
	}
	logDpiEvasionDiag("coverage", "family=%s reason=%s action=%s",
		family, reason, action)
}

func (c *decoySniConn) writeAllUnderlying(data []byte) (int, error) {
	total := 0
	for total < len(data) {
		if c.closed.Load() {
			return total, net.ErrClosed
		}
		if d := c.currentWriteDeadline(); !d.IsZero() && !time.Now().Before(d) {
			return total, os.ErrDeadlineExceeded
		}
		n, err := c.Conn.Write(data[total:])
		if n > 0 {
			total += n
			c.txBytes.Add(int64(n))
		}
		if err != nil {
			return total, err
		}
		if n == 0 {
			return total, io.ErrShortWrite
		}
	}
	return total, nil
}

func (c *decoySniConn) writeStream(p []byte) (int, error) {
	c.streamWriteMu.Lock()
	defer c.streamWriteMu.Unlock()

	if err := c.getStreamStickyErr(); err != nil {
		return 0, err
	}

	c.streamMu.Lock()
	state := c.streamState
	if state == streamStateClosed || c.closed.Load() {
		c.streamMu.Unlock()
		return 0, net.ErrClosed
	}
	if state == streamStatePassthrough {
		c.streamMu.Unlock()
		if c.streamFlusher != nil {
			n, err := c.writeAllUnderlying(p)
			if err != nil {
				c.setStreamStickyErr(err)
			}
			return n, err
		}
		return c.writeDirect(p)
	}

	// streamStateCollecting
	if len(p) == 0 {
		c.streamMu.Unlock()
		return 0, nil
	}
	if c.streamStart.IsZero() {
		c.streamStart = time.Now()
		c.armStreamTimerLocked()
	}
	curLen := 0
	if c.streamBuf != nil {
		curLen = len(*c.streamBuf)
	}
	status, reason, consumed, meta := c.streamParser.Feed(p)
	if status == streamNeedMore {
		if curLen+len(p) > dpiStreamMaxFlightBytes {
			bufPtr := c.streamBuf
			c.streamBuf = nil
			c.stopStreamTimerLocked()
			c.streamState = streamStatePassthrough
			records := c.streamParser.recordCount
			start := c.streamStart
			c.streamMu.Unlock()

			return c.failOpenFlush(bufPtr, p, records, start, streamReasonOversize)
		}
		if c.streamBuf == nil {
			c.streamBuf = getStreamBuf()
		}
		*c.streamBuf = append(*c.streamBuf, p...)
		c.streamMu.Unlock()
		return len(p), nil
	}

	if status == streamComplete {
		if curLen+consumed > dpiStreamMaxFlightBytes {
			bufPtr := c.streamBuf
			c.streamBuf = nil
			c.stopStreamTimerLocked()
			c.streamState = streamStatePassthrough
			records := c.streamParser.recordCount
			start := c.streamStart
			c.streamMu.Unlock()

			return c.failOpenFlush(bufPtr, p, records, start, streamReasonOversize)
		}
		if c.streamBuf == nil {
			c.streamBuf = getStreamBuf()
		}
		*c.streamBuf = append(*c.streamBuf, p[:consumed]...)
		bufPtr := c.streamBuf
		c.streamBuf = nil
		c.stopStreamTimerLocked()
		c.streamState = streamStatePassthrough
		start := c.streamStart
		c.streamMu.Unlock()

		defer putStreamBuf(bufPtr)
		c.streamMeta = meta
		c.streamHasMeta.Store(true)
		var collectMs int64
		if !start.IsZero() {
			collectMs = time.Since(start).Milliseconds()
		}
		c.logStreamEvent("complete", meta.streamBytes, meta.recordCount, collectMs, streamReasonOK)

		covReason, covAction := classifyStreamCoverage(meta)
		if covReason != "" {
			c.logCoverageEvent(meta.hasECH, meta.hasSNI, covReason, covAction)
		}
		hello := *bufPtr
		var ferr error
		if covAction == "passthrough" {
			// Single-source coverage rule: no-SNI (with or without ECH) bypasses
			// decoy/frag/frag_tcp completely with exact tx accounting and no churn.
			c.coveragePassthrough.Store(true)
			c.fastPath.Store(true)
			if c.streamFlusher != nil {
				_, ferr = c.streamFlusher(hello, meta)
			} else {
				_, ferr = c.writeAllUnderlying(hello)
			}
		} else if c.streamFlusher != nil {
			_, ferr = c.streamFlusher(hello, meta)
		} else if c.effectiveTuning().forceStrategy == dpiForceStrategyShard {
			c.stateMu.Lock()
			cachedHops := c.cachedHops
			c.stateMu.Unlock()
			_, ferr = c.sendShardedClientHello(hello, meta, cachedHops, true)
		} else if c.effectiveTuning().forceStrategy == dpiForceStrategyCombo {
			c.stateMu.Lock()
			cachedHops := c.cachedHops
			c.stateMu.Unlock()
			_, ferr = c.sendComboClientHelloWithHooks(hello, meta, cachedHops, true, defaultShardHooks(), nil)
		} else {
			_, ferr = c.writeDirect(hello)
		}
		if ferr != nil {
			c.setStreamStickyErr(ferr)
			return 0, ferr
		}
		tail := p[consumed:]
		if len(tail) > 0 {
			tn, terr := c.writeAllUnderlying(tail)
			if terr != nil {
				c.setStreamStickyErr(terr)
				return consumed + tn, terr
			}
		}
		return len(p), nil
	}

	// streamNonTLS or streamInvalid (incl. streamReasonOversize)
	bufPtr := c.streamBuf
	c.streamBuf = nil
	c.stopStreamTimerLocked()
	c.streamState = streamStatePassthrough
	records := c.streamParser.recordCount
	start := c.streamStart
	c.streamMu.Unlock()

	return c.failOpenFlush(bufPtr, p, records, start, reason)
}

func (c *decoySniConn) failOpenFlush(bufPtr *[]byte, tail []byte, records int, start time.Time, reason streamParseReason) (int, error) {
	if bufPtr != nil {
		defer putStreamBuf(bufPtr)
	}
	var buffered []byte
	if bufPtr != nil {
		buffered = *bufPtr
	}
	var collectMs int64
	if !start.IsZero() {
		collectMs = time.Since(start).Milliseconds()
	}
	c.logStreamEvent("failopen", len(buffered)+len(tail), records, collectMs, reason)
	if reason == streamReasonInvalid {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		c.logCoverageEvent(false, false, "malformed_ext", "passthrough")
	}
	if len(buffered) > 0 {
		if _, err := c.writeAllUnderlying(buffered); err != nil {
			c.setStreamStickyErr(err)
			return 0, err
		}
	}
	if len(tail) > 0 {
		n, err := c.writeAllUnderlying(tail)
		if err != nil {
			c.setStreamStickyErr(err)
			return n, err
		}
		return n, nil
	}
	return 0, nil
}

func (c *decoySniConn) SetDeadline(t time.Time) error {
	c.storeWriteDeadline(t)
	return c.Conn.SetDeadline(t)
}

func (c *decoySniConn) SetWriteDeadline(t time.Time) error {
	c.storeWriteDeadline(t)
	return c.Conn.SetWriteDeadline(t)
}

func (c *decoySniConn) storeWriteDeadline(t time.Time) {
	if t.IsZero() {
		c.writeDeadline.Store(0)
	} else {
		c.writeDeadline.Store(t.UnixNano())
	}
}

func (c *decoySniConn) currentWriteDeadline() time.Time {
	if ns := c.writeDeadline.Load(); ns > 0 {
		return time.Unix(0, ns)
	}
	return time.Time{}
}

// TcpMaskConn returns the underlying TCP connection (upstream decoy interface).
func (c *decoySniConn) TcpMaskConn() net.Conn { return c.Conn }

// SetDecoyHello stores a pre-built ClientHello decoy payload for this connection.
func (c *decoySniConn) SetDecoyHello(hello []byte) {
	if len(hello) == 0 {
		c.presetHello.Store(nil)
		return
	}
	cp := copyBytes(hello)
	c.presetHello.Store(&cp)
}

func (c *decoySniConn) stopVerdictTimer() {
	if t := c.verdictTimer.Swap(nil); t != nil {
		t.Stop()
	}
}

func (c *decoySniConn) recordConfirmationBaseline() {
	now := time.Now().UnixNano()
	rx := c.rxBytes.Load()
	tx := c.txBytes.Load()
	c.confirmAtNano.Store(now)
	c.confirmBaseRx.Store(rx)
	c.confirmBaseTx.Store(tx)
	c.lastProgressRx.Store(rx)
	c.lastProgressTx.Store(tx)
}

func (c *decoySniConn) effectiveTuning() dpiEvasionTuning {
	if c.tuning.burstRx <= 0 {
		return defaultDpiEvasionTuning()
	}
	return clampDpiEvasionTuning(c.tuning)
}

func (c *decoySniConn) hasSustainedProgress() bool {
	t := c.effectiveTuning()
	rx := c.rxBytes.Load()
	tx := c.txBytes.Load()
	if rx >= t.burstRx && tx >= t.burstTx {
		return true
	}
	if rx >= t.sustainedRx && tx >= t.sustainedTx {
		confirmNs := c.confirmAtNano.Load()
		if confirmNs > 0 {
			progressed := rx > c.confirmBaseRx.Load() || tx > c.confirmBaseTx.Load()
			aged := time.Since(time.Unix(0, confirmNs)) >= dpiEvasionConfirmedLowMinAge || c.progressExtends.Load() > 0
			if progressed && aged {
				return true
			}
		}
	}
	return false
}

func (c *decoySniConn) recordPlannerOutcome(att *decoyAttempt, hasErr bool) {
	if att == nil || c.isForcedStrategy() || !c.allowFallback {
		return
	}
	if !c.plannerRecorded.CompareAndSwap(false, true) {
		return
	}
	strat := plannerStrategyForDrop(att.drop)
	if strat == "" {
		return
	}
	match := ""
	if v, ok := c.lastMatch.Load().(string); ok {
		match = v
	}
	t := c.effectiveTuning()
	outcome := classifyPlannerOutcome(
		match,
		c.rxBytes.Load(),
		c.txBytes.Load(),
		t.sustainedRx,
		t.sustainedTx,
		c.workedRecorded.Load(),
		c.reached.Load(),
		c.sawAlert.Load(),
		hasErr,
	)
	dpiEvasionPlanner.recordOutcome(currentPlannerKey(att.host, c.ipv6), strat, outcome)
}

func (c *decoySniConn) isShortCleanRealClose() bool {
	if !c.handshakeConfirmed.Load() || c.reached.Load() || c.sawAlert.Load() {
		return false
	}
	match, _ := c.lastMatch.Load().(string)
	if match != "real" {
		return false
	}
	t := c.effectiveTuning()
	return c.rxBytes.Load() >= t.sustainedRx
}

func (c *decoySniConn) recordShortCleanWin(att *decoyAttempt, reason string) bool {
	if att == nil || !c.isShortCleanRealClose() {
		return false
	}
	c.shortCleanWin.Store(true)
	if !c.workedRecorded.CompareAndSwap(false, true) {
		c.recordPlannerOutcome(att, false)
		return true
	}
	c.stopVerdictTimer()
	dpiEvasionDropCache.workedWithReasonSource(att.host, att.drop, att.ttl, reason, c.fromPrewarm.Load())
	if c.method != "hex" && c.allowFallback && !c.isForcedStrategy() && att.sni != "" {
		dpiEvasionDecoyPool.recordWin(currentDecoyPoolKey(att.host), att.sni)
	}
	c.recordPlannerOutcome(att, false)
	return true
}

func (c *decoySniConn) maybeRecordWorked(att *decoyAttempt, reason string) bool {
	if att == nil || c.reached.Load() || c.sawAlert.Load() || !c.hasSustainedProgress() {
		return false
	}
	if !c.workedRecorded.CompareAndSwap(false, true) {
		return false
	}
	c.stopVerdictTimer()
	dpiEvasionDropCache.workedWithReasonSource(att.host, att.drop, att.ttl, reason, c.fromPrewarm.Load())
	if c.method != "hex" && c.allowFallback && !c.isForcedStrategy() && att.sni != "" {
		dpiEvasionDecoyPool.recordWin(currentDecoyPoolKey(att.host), att.sni)
	}
	c.recordPlannerOutcome(att, false)
	return true
}

// startConfirmedProgressTimer arms a single reusable time.AfterFunc on verdictTimer
// after handshakeConfirmed. If traffic is actively advancing when the window expires,
// the timer extends (up to dpiEvasionConfirmedMaxExtends) instead of killing a working
// connection. If no progress occurred, it proactively records short_confirmed_close
// and emits one Debug conn-trace without leaking a goroutine per connection.
func (c *decoySniConn) startConfirmedProgressTimer(att *decoyAttempt, window time.Duration) {
	if att == nil || c.closed.Load() || c.workedRecorded.Load() || c.reached.Load() {
		return
	}
	if window <= 0 {
		window = dpiEvasionConfirmedProgressWindow
	}
	c.stopVerdictTimer()
	t := time.AfterFunc(window, func() {
		c.verdictTimer.Store(nil)
		if c.closed.Load() || c.workedRecorded.Load() || c.reached.Load() {
			return
		}
		if c.hasSustainedProgress() {
			c.maybeRecordWorked(att, "confirmed_timer_progress")
			return
		}
		curRx := c.rxBytes.Load()
		curTx := c.txBytes.Load()
		if (curRx > c.lastProgressRx.Load() || curTx > c.lastProgressTx.Load()) &&
			c.progressExtends.Add(1) <= dpiEvasionConfirmedMaxExtends {
			c.lastProgressRx.Store(curRx)
			c.lastProgressTx.Store(curTx)
			c.startConfirmedProgressTimer(att, window)
			return
		}
		durMs := int64(0)
		if !c.openedAt.IsZero() {
			durMs = time.Since(c.openedAt).Milliseconds()
		}
		c.recordShortConfirmedClose(att, durMs, curRx, curTx)
		c.emitConnTrace("confirmed_timeout", "short_confirmed_close")
	})
	c.verdictTimer.Store(t)
	if c.closed.Load() || c.workedRecorded.Load() || c.reached.Load() {
		c.stopVerdictTimer()
	}
}

func (c *decoySniConn) isForcedStrategy() bool {
	fs := normalizeForceStrategy(c.tuning.forceStrategy)
	return fs == dpiForceStrategyDecoy || fs == dpiForceStrategyShard || fs == dpiForceStrategyCombo
}

func (c *decoySniConn) recordShortConfirmedClose(att *decoyAttempt, durMs, rx, tx int64) {
	if att == nil {
		return
	}
	if c.sslFailLogged.CompareAndSwap(false, true) {
		resetAdaptiveSettleForKey(currentSettleKey(att.drop))
		dpiEvasionPrewarmPool.onSSLFail(currentCacheNetKey(), att.host)
		dpiEvasionExpReusePool.onSSLFail(currentCacheNetKey(), att.host)
		logDpiEvasionThrottled("ssl-fail",
			"tcp=%v sni=%s drop=%s ttl=%d rx=%d tx=%d dur_ms=%d %s",
			c.RemoteAddr(), att.sni, att.drop, att.ttl, rx, tx, durMs,
			dpiEvasionDropCache.diagFields(att.host, 0, "short_confirmed_close"))
	}
	if !c.allowFallback || c.isForcedStrategy() || !c.failureRecorded.CompareAndSwap(false, true) {
		return
	}
	c.recordPlannerOutcome(att, true)
	nextDrop, nextTtl, fellBack, plainActivated, stepped := dpiEvasionDropCache.recordShortConfirmedCloseFailure(
		att.host, att.drop, att.ttl, att.hops, c.ipv6, dpiEvasionMD5Supported(),
	)
	if plainActivated {
		_, _, netType := currentNetContext()
		logDpiEvasionThrottled("fallback-plain",
			"net_type=%s host=%s sni=%s ttl_s=%d reason=short_confirmed_close",
			netType, att.host, att.sni, int(plainFallbackShortTTL.Seconds()))
	} else if fellBack {
		logDpiEvasionThrottled("fallback-drop",
			"tcp=%v sni=%s from=%s to=%s reason=short_confirmed_close",
			c.RemoteAddr(), att.sni, att.drop, nextDrop)
	} else if stepped {
		logDpiEvasionThrottled("eof-step",
			"host=%s sni=%s from_ttl=%d to_ttl=%d hops=%d reason=short_confirmed_close",
			att.host, att.sni, att.ttl, nextTtl, att.hops)
	}
}

func (c *decoySniConn) maybeEnableFastPath() {
	if c.phase.Load() != 2 {
		return
	}
	if c.attempt.Load() == nil || c.verdictDone.Load() || c.handshakeConfirmed.Load() || c.reached.Load() {
		c.fastPath.Store(true)
	}
}

func (c *decoySniConn) emitConnTrace(stage, reason string) {
	if currentDpiLogLevel() < dpiLogDebug {
		return
	}
	if !c.connTraceLogged.CompareAndSwap(false, true) {
		return
	}
	dstIP := c.host
	realSni := "-"
	dropMode := ""
	effTtl := 0
	measuredHops := 0
	if att := c.attempt.Load(); att != nil {
		if dstIP == "" && att.host != "" {
			dstIP = att.host
		}
		if att.realSni != "" {
			realSni = att.realSni
		}
		dropMode = att.drop
		effTtl = att.ttl
		measuredHops = att.hops
	} else {
		c.stateMu.Lock()
		dropMode = c.drop
		effTtl = c.ttl
		measuredHops = c.cachedHops
		c.stateMu.Unlock()
	}
	if dstIP == "" {
		dstIP = "-"
	}
	if dropMode == "" {
		dropMode = "-"
	}
	var durMs int64
	if !c.openedAt.IsZero() {
		durMs = time.Since(c.openedAt).Milliseconds()
	}
	if reason == "" {
		reason = "none"
	}
	logDpiEvasionDiag("conn-trace",
		"conn_id=%d dst_ip=%s real_sni=%s drop_mode=%s cfg_ttl=%d eff_ttl=%d measured_hops=%d tx_bytes=%d rx_bytes=%d duration_ms=%d stage=%s err=%s",
		c.connID, dstIP, realSni, dropMode, c.cfgTtl, effTtl, measuredHops,
		c.txBytes.Load(), c.rxBytes.Load(), durMs, stage, reason)
}

func (c *decoySniConn) emitSSLFail(att *decoyAttempt, err error, rst bool) {
	if att == nil || !c.sslFailLogged.CompareAndSwap(false, true) {
		return
	}
	statSslFail.Add(1)
	_, _, netType := currentNetContext()
	if netType == "" {
		netType = "-"
	}
	match := "none"
	if v, ok := c.lastMatch.Load().(string); ok && v != "" {
		match = v
	}
	realSni := att.realSni
	if realSni == "" {
		realSni = "-"
	}
	path := att.path
	if path == "" {
		path = att.drop
	}
	rx := c.rxBytes.Load()
	errClass := classifySSLError(err, rx, rst, c.sawAlert.Load())
	if errClass == "alert" {
		c.sawAlert.Store(true)
	}
	var rttMs int64
	if info := c.closing.Load(); info != nil {
		if rtt, ok := rttFromTCPInfo(info); ok {
			rttMs = rtt.Milliseconds()
		}
	} else if c.raw != nil {
		if info := readTcpInfo(c.raw); info != nil {
			if rtt, ok := rttFromTCPInfo(info); ok {
				rttMs = rtt.Milliseconds()
			}
		}
	}
	resetAdaptiveSettleForKey(currentSettleKey(att.drop))
	dpiEvasionPrewarmPool.onSSLFail(currentCacheNetKey(), att.host)
	dpiEvasionExpReusePool.onSSLFail(currentCacheNetKey(), att.host)
	if c.method != "hex" && c.allowFallback && !c.isForcedStrategy() && att.sni != "" {
		if errClass == "alert" || errClass == "reset" || (errClass == "eof" && rx == 0) {
			dpiEvasionDecoyPool.recordFailure(currentDecoyPoolKey(att.host), att.sni)
		}
	}
	c.recordPlannerOutcome(att, true)
	diag := dpiEvasionDropCache.diagFields(att.host, rttMs, errClass)
	logDpiEvasionThrottled("ssl-fail",
		"net_type=%s conn_id=%d dst_ip=%s real_sni=%s decoy_sni=%s path=%s eff_ttl=%d hops=%d swap_ms=%d settle_ms=%d rx_bytes=%d rst=%t match=%s err_class=%s %s",
		netType, c.connID, att.host, realSni, att.sni, path, att.ttl, att.hops, att.swapMs, att.settleMs, rx, rst, match, errClass, diag)
	if errClass == "eof" && rx == 0 && !rst && c.allowFallback && !c.isForcedStrategy() {
		switch att.drop {
		case "ttl":
			nextTtl, stepped, eofCount := dpiEvasionDropCache.recordEOFForSNI(att.host, att.sni, att.ttl)
			if stepped {
				logDpiEvasionThrottled("eof-step",
					"eof-step host=%s old_ttl=%d new_ttl=%d eof_fails=%d",
					att.host, att.ttl, nextTtl, eofCount)
			}
			// Guard against double-incrementing ttl_fails when finishVerdict (no-answer)
			// already charged this same connection before EOF arrived.
			if !c.failureRecorded.CompareAndSwap(false, true) {
				break
			}
			// Escalate away from memfd+ttl on repeated EOF with rx_bytes=0 (or when TTL cannot step further).
			nextDrop, fellBack, forgiven := dpiEvasionDropCache.failedWithCaps(att.host, "ttl", true, c.ipv6, dpiEvasionMD5Supported())
			if nextDrop == "plain" {
				_, plainReason := dpiEvasionDropCache.shouldBypassPlain(att.host, "auto")
				if plainReason == "" {
					plainReason = "eof_ipopt_cooldown_exhausted"
				}
				logDpiEvasionThrottled("fallback-plain",
					"net_type=%s host=%s sni=%s ttl_s=%d %s",
					netType, att.host, att.sni, int(plainFallbackTTL.Seconds()),
					dpiEvasionDropCache.diagFields(att.host, rttMs, plainReason))
			} else if fellBack || forgiven {
				logDpiEvasionThrottled("fallback-drop",
					"tcp=%v sni=%s from=ttl to=%s forgiven=%t %s",
					c.RemoteAddr(), att.sni, nextDrop, forgiven,
					dpiEvasionDropCache.diagFields(att.host, rttMs, "eof"))
				if forgiven && dpiEvasionDropCache.activatePlainFallbackIfUnverified(att.host, "eof_ipopt_forgive_exhausted") {
					logDpiEvasionThrottled("fallback-plain",
						"net_type=%s host=%s sni=%s ttl_s=%d %s",
						netType, att.host, att.sni, int(plainFallbackTTL.Seconds()),
						dpiEvasionDropCache.diagFields(att.host, rttMs, "eof_ipopt_forgive_exhausted"))
				}
			}
		case "ipopt":
			if !c.failureRecorded.CompareAndSwap(false, true) {
				break
			}
			nextDrop, fellBack, forgiven := dpiEvasionDropCache.recordIPOptEOF(att.host, true, dpiEvasionMD5Supported())
			if nextDrop == "plain" {
				_, plainReason := dpiEvasionDropCache.shouldBypassPlain(att.host, "auto")
				if plainReason == "" {
					plainReason = "eof_ttl_ipopt"
				}
				logDpiEvasionThrottled("fallback-plain",
					"net_type=%s host=%s sni=%s ttl_s=%d %s",
					netType, att.host, att.sni, int(plainFallbackTTL.Seconds()),
					dpiEvasionDropCache.diagFields(att.host, rttMs, plainReason))
			} else if fellBack || forgiven {
				logDpiEvasionThrottled("fallback-drop",
					"tcp=%v sni=%s from=ipopt to=%s forgiven=%t %s",
					c.RemoteAddr(), att.sni, nextDrop, forgiven,
					dpiEvasionDropCache.diagFields(att.host, rttMs, "eof_cooldown"))
			}
		case "md5":
			if !c.failureRecorded.CompareAndSwap(false, true) {
				break
			}
			nextDrop, fellBack, forgiven := dpiEvasionDropCache.failedWithCaps(att.host, att.drop, true, c.ipv6, dpiEvasionMD5Supported())
			if fellBack || forgiven {
				logDpiEvasionThrottled("fallback-drop",
					"tcp=%v sni=%s from=%s to=%s forgiven=%t %s",
					c.RemoteAddr(), att.sni, att.drop, nextDrop, forgiven,
					dpiEvasionDropCache.diagFields(att.host, rttMs, "eof"))
				if forgiven && dpiEvasionDropCache.activatePlainFallbackIfUnverified(att.host, "eof_ttl_ipopt_md5") {
					logDpiEvasionThrottled("fallback-plain",
						"net_type=%s host=%s sni=%s ttl_s=%d %s",
						netType, att.host, att.sni, int(plainFallbackTTL.Seconds()),
						dpiEvasionDropCache.diagFields(att.host, rttMs, "eof_ttl_ipopt_md5"))
				}
			}
		}
	} else if c.allowFallback && !c.isForcedStrategy() && (errClass == "reset" || errClass == "alert" || errClass == "eof" || errClass == "timeout") {
		if c.failureRecorded.CompareAndSwap(false, true) {
			if rst && att.drop == "ttl" {
				nextDrop, fellBack, fbReason := dpiEvasionDropCache.recordTTLResetAfterIPOptCooldown(att.host, true, dpiEvasionMD5Supported())
				if fellBack {
					if nextDrop == "plain" {
						logDpiEvasionThrottled("fallback-plain",
							"net_type=%s host=%s sni=%s ttl_s=%d %s",
							netType, att.host, att.sni, int(plainFallbackTTL.Seconds()),
							dpiEvasionDropCache.diagFields(att.host, rttMs, fbReason))
					} else {
						logDpiEvasionThrottled("fallback-drop",
							"tcp=%v sni=%s from=ttl to=%s forgiven=false %s",
							c.RemoteAddr(), att.sni, nextDrop,
							dpiEvasionDropCache.diagFields(att.host, rttMs, fbReason))
					}
					recordDpiEvasionIPStats(att.host, 0, att.swapMs, 0, true)
					return
				}
			}
			fbReason := "ssl_fail_" + errClass
			forceImmediate := errClass == "alert"
			if forceImmediate {
				fbReason = "alert_immediate"
			}
			nextDrop, fellBack, plainActivated := dpiEvasionDropCache.recordWindowedFailure(
				att.host, att.drop, fbReason, forceImmediate, true, c.ipv6, dpiEvasionMD5Supported(),
			)
			if fellBack || plainActivated {
				rotated := evictDpiEvasionPinnedIP(att.host)
				if plainActivated {
					logDpiEvasionThrottled("fallback-plain",
						"net_type=%s host=%s sni=%s ttl_s=%d rotated=%t %s",
						netType, att.host, att.sni, int(plainFallbackTTL.Seconds()), rotated,
						dpiEvasionDropCache.diagFields(att.host, rttMs, fbReason))
				} else {
					logDpiEvasionThrottled("fallback-drop",
						"tcp=%v sni=%s from=%s to=%s rotated=%t %s",
						c.RemoteAddr(), att.sni, att.drop, nextDrop, rotated,
						dpiEvasionDropCache.diagFields(att.host, rttMs, fbReason))
				}
			}
		}
	}
	recordDpiEvasionIPStats(att.host, 0, att.swapMs, 0, true)
}

func (c *decoySniConn) Close() error {
	c.closed.Store(true)
	c.fastPath.Store(true)
	c.stopVerdictTimer()
	c.discardStreamCollector()
	c.closeOnce.Do(func() {
		var info *unix.TCPInfo
		if c.raw != nil && c.closing.Load() == nil {
			if v := readTcpInfo(c.raw); v != nil {
				c.closing.Store(v)
				info = v
			}
		} else {
			info = c.closing.Load()
		}
		closeReason := "close"
		traceStage := "no_attempt_close"
		traceErr := "clean_close"
		if att := c.attempt.Load(); att != nil {
			if att.hasBaseline && !c.verdictDone.Load() {
				reached, answered, _ := decoyVerdict(info, att, c.answered.Load(), true)
				c.finishVerdict(att, reached, answered, "tcp_info_close_fin")
			}
			if !c.handshakeConfirmed.Load() && !c.reached.Load() && !c.sslFailLogged.Load() {
				if !c.answered.Load() {
					closeReason = "no_answer_close"
				} else {
					closeReason = "unverified_handshake_close"
				}
				traceStage = closeReason
				if info != nil && info.State == bpfTcpClose && c.rxBytes.Load() == 0 {
					traceErr = "tcp_close_rx0"
				} else {
					traceErr = "io.EOF"
				}
				c.emitSSLFail(att, io.EOF, info != nil && info.State == bpfTcpClose && c.rxBytes.Load() == 0)
			} else if c.handshakeConfirmed.Load() {
				if !c.workedRecorded.Load() && c.hasSustainedProgress() && !c.reached.Load() && !c.sawAlert.Load() {
					c.maybeRecordWorked(att, "sustained_close")
					traceStage = "confirmed_close"
				} else if !c.workedRecorded.Load() && c.recordShortCleanWin(att, "short_clean_close") {
					closeReason = "short_clean_close"
					traceStage = "short_clean_close"
					traceErr = "clean_close"
				} else if !c.workedRecorded.Load() && !c.reached.Load() {
					durMs := int64(0)
					if !c.openedAt.IsZero() {
						durMs = time.Since(c.openedAt).Milliseconds()
					}
					closeReason = "short_confirmed_close"
					traceStage = "short_confirmed_close"
					traceErr = "short_confirmed_close"
					c.recordShortConfirmedClose(att, durMs, c.rxBytes.Load(), c.txBytes.Load())
				} else {
					traceStage = "confirmed_close"
				}
			} else if c.reached.Load() {
				traceStage = "reached_close"
			} else {
				traceStage = "close_after_ssl_fail"
			}
			c.recordPlannerOutcome(att, false)
		}
		if currentDpiLogLevel() >= dpiLogDebug {
			c.emitConnTrace(traceStage, traceErr)
		}
		if !c.openedAt.IsZero() && !c.coveragePassthrough.Load() && !c.shortCleanWin.Load() {
			durMs := time.Since(c.openedAt).Milliseconds()
			unhealthy := !c.handshakeConfirmed.Load() || !c.workedRecorded.Load() || c.sslFailLogged.Load() || c.reached.Load()
			if (durMs <= dpiEvasionChurnMaxFailDurMs || unhealthy) && c.RemoteAddr() != nil {
				recordDpiEvasionChurn(c.RemoteAddr().String(), durMs, c.rxBytes.Load(), c.txBytes.Load(), closeReason)
			}
		}
		if c.Conn != nil {
			c.closeErr = c.Conn.Close()
		}
	})
	return c.closeErr
}

func (c *decoySniConn) handlePostReadError(err error) {
	if err == nil {
		return
	}
	isRST := errors.Is(err, syscall.ECONNRESET) || errors.Is(err, unix.ECONNRESET)
	att := c.attempt.Load()
	shortConfirmed := false
	if !c.handshakeConfirmed.Load() && !c.reached.Load() {
		c.stopVerdictTimer()
		if att != nil {
			c.emitSSLFail(att, err, isRST)
		}
	} else if c.handshakeConfirmed.Load() && !c.workedRecorded.Load() && !c.reached.Load() && att != nil {
		c.stopVerdictTimer()
		if errors.Is(err, io.EOF) && !isRST && c.recordShortCleanWin(att, "short_clean_eof") {
			c.emitConnTrace("short_clean_close", "clean_eof")
			return
		}
		shortConfirmed = true
		durMs := int64(0)
		if !c.openedAt.IsZero() {
			durMs = time.Since(c.openedAt).Milliseconds()
		}
		c.recordShortConfirmedClose(att, durMs, c.rxBytes.Load(), c.txBytes.Load())
	}
	readStage := "read_err"
	if shortConfirmed {
		readStage = "short_confirmed_close"
	} else if errors.Is(err, io.EOF) {
		if c.handshakeConfirmed.Load() {
			readStage = "read_eof_confirmed"
		} else if c.reached.Load() {
			readStage = "read_eof_reached"
		} else {
			readStage = "read_eof"
		}
	} else if isRST {
		readStage = "read_rst"
	}
	c.emitConnTrace(readStage, err.Error())
}

func (c *decoySniConn) Read(p []byte) (int, error) {
	if c.fastPath.Load() {
		n, err := c.Conn.Read(p)
		if n > 0 {
			c.rxBytes.Add(int64(n))
			if !c.workedRecorded.Load() && c.handshakeConfirmed.Load() && err == nil {
				c.maybeRecordWorked(c.attempt.Load(), "tls_sustained_progress")
			}
		}
		if err != nil {
			c.handlePostReadError(err)
		}
		return n, err
	}
	n, err := c.Conn.Read(p)
	if n > 0 {
		c.rxBytes.Add(int64(n))
		att := c.attempt.Load()
		if att == nil {
			if c.phase.Load() >= 1 && !c.respChecked.Load() {
				c.respChecked.Store(true)
				logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
					-1, -1, 0, 0, "no_att")
			}
			return n, err
		}
		c.answered.Store(true)
		wasChecked := c.respChecked.Load()
		if !wasChecked {
			c.inspectServerHello(p[:n], att)
		}
		if c.respChecked.Load() {
			if c.reached.Load() {
				if c.verdictDone.CompareAndSwap(false, true) {
					c.stopVerdictTimer()
				}
			} else if c.realHelloVerified.Load() {
				matchStr, _ := c.lastMatch.Load().(string)
				fatalAlert := c.sawAlert.Load() || (c.rxBytes.Load() <= 16 && matchStr == "neither")
				if !fatalAlert && err == nil {
					shEnd := c.shRecordEnd.Load()
					hasExtraBytes := shEnd > 0 && c.rxBytes.Load() > shEnd
					subsequentRead := wasChecked && n > 0
					if hasExtraBytes || subsequentRead {
						newlyConfirmed := c.handshakeConfirmed.CompareAndSwap(false, true)
						c.verdictDone.Store(true)
						if newlyConfirmed {
							c.recordConfirmationBaseline()
							c.stopVerdictTimer()
						}
						if !c.maybeRecordWorked(att, "tls_handshake_progress") && newlyConfirmed {
							c.startConfirmedProgressTimer(att, dpiEvasionConfirmedProgressWindow)
						}
					}
				}
			} else if c.verdictDone.CompareAndSwap(false, true) {
				// Non-ServerHello reply (e.g. alert or app data): stop verdict timer without calling worked().
				c.stopVerdictTimer()
			}
		}
		c.maybeEnableFastPath()
	}
	if err != nil {
		c.handlePostReadError(err)
	}
	return n, err
}

func (c *decoySniConn) inspectServerHello(chunk []byte, att *decoyAttempt) {
	const maxHead = tlsSessionIdOffset + 1 + 32
	c.respMu.Lock()
	if c.respChecked.Load() {
		c.respMu.Unlock()
		return
	}
	var head []byte
	if len(c.respHead) == 0 && len(chunk) >= maxHead {
		head = chunk[:maxHead]
	} else {
		need := maxHead - len(c.respHead)
		if need > 0 {
			if len(chunk) < need {
				need = len(chunk)
			}
			c.respHead = append(c.respHead, chunk[:need]...)
		}
		head = c.respHead
	}
	if len(head) == 0 {
		c.respMu.Unlock()
		return
	}
	firstRxMs := int64(0)
	if !att.sentAt.IsZero() {
		firstRxMs = time.Since(att.sentAt).Milliseconds()
	}
	if head[0] != tlsRecordHandshake {
		c.respChecked.Store(true)
		c.respHead = nil
		c.respMu.Unlock()
		c.lastMatch.Store("neither")
		if head[0] == tlsRecordAlert {
			c.sawAlert.Store(true)
			c.emitSSLFail(att, errors.New("tls alert record"), false)
		}
		logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
			firstRxMs, -1, len(att.decoySid), len(att.realSid), "neither")
		return
	}
	if len(head) > tlsRecordHeaderSize && head[tlsRecordHeaderSize] != tlsHandshakeServerHello {
		c.respChecked.Store(true)
		c.respHead = nil
		c.respMu.Unlock()
		logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
			firstRxMs, -1, len(att.decoySid), len(att.realSid), "neither")
		return
	}
	if len(head) <= tlsSessionIdOffset {
		c.respMu.Unlock()
		return
	}
	sidLen := int(head[tlsSessionIdOffset])
	if sidLen == 0 {
		c.respChecked.Store(true)
		c.respHead = nil
		c.respMu.Unlock()
		if len(att.decoySid) == 0 || sidLen != len(att.realSid) {
			c.lastMatch.Store("decoy")
			logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
				firstRxMs, sidLen, len(att.decoySid), len(att.realSid), "decoy")
			c.onDecoyReached(att, "tls_session_id_len")
			return
		}
		c.lastMatch.Store("real")
		if len(head) >= tlsRecordHeaderSize {
			recLen := int64(head[3])<<8 | int64(head[4])
			c.shRecordEnd.Store(int64(tlsRecordHeaderSize) + recLen)
		}
		c.realHelloVerified.Store(true)
		recordDpiEvasionIPStats(att.host, 0, att.swapMs, firstRxMs, false)
		logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
			firstRxMs, sidLen, len(att.decoySid), len(att.realSid), "real")
		return
	}
	if sidLen > 32 {
		c.respChecked.Store(true)
		c.respHead = nil
		c.respMu.Unlock()
		logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
			firstRxMs, sidLen, len(att.decoySid), len(att.realSid), "neither")
		return
	}
	if len(head) < tlsSessionIdOffset+1+sidLen {
		c.respMu.Unlock()
		return
	}
	c.respChecked.Store(true)
	serverSid, ok := tlsSessionID(head, tlsHandshakeServerHello)
	c.respHead = nil
	c.respMu.Unlock()

	match := "neither"
	if ok && bytes.Equal(serverSid, att.decoySid) && !bytes.Equal(serverSid, att.realSid) {
		match = "decoy"
		c.lastMatch.Store(match)
		logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
			firstRxMs, sidLen, len(att.decoySid), len(att.realSid), match)
		c.onDecoyReached(att, "tls_session_id")
		return
	}
	if ok && len(att.realSid) > 0 && bytes.Equal(serverSid, att.realSid) {
		match = "real"
		if len(head) >= tlsRecordHeaderSize {
			recLen := int64(head[3])<<8 | int64(head[4])
			c.shRecordEnd.Store(int64(tlsRecordHeaderSize) + recLen)
		}
		c.realHelloVerified.Store(true)
		recordDpiEvasionIPStats(att.host, 0, att.swapMs, firstRxMs, false)
	} else if len(att.realSid) > 0 && sidLen != len(att.realSid) {
		match = "decoy"
		c.lastMatch.Store(match)
		logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
			firstRxMs, sidLen, len(att.decoySid), len(att.realSid), match)
		c.onDecoyReached(att, "tls_session_id_len")
		return
	}
	c.lastMatch.Store(match)
	logDpiEvasionThrottled("sh-classify", "first_rx_ms=%d srv_sid_len=%d decoy_sid_len=%d real_sid_len=%d match=%s",
		firstRxMs, sidLen, len(att.decoySid), len(att.realSid), match)
}

func (c *decoySniConn) onDecoyReached(att *decoyAttempt, reason string) {
	if !c.reached.CompareAndSwap(false, true) {
		return
	}
	c.stopVerdictTimer()
	statReached.Add(1)
	if c.method != "hex" && c.allowFallback && !c.isForcedStrategy() && att.sni != "" {
		dpiEvasionDecoyPool.recordFailure(currentDecoyPoolKey(att.host), att.sni)
	}
	newTtl, adjusted := dpiEvasionDropCache.reached(att.host, att.drop, att.ttl)
	logDpiEvasionThrottled("reached", "reached tcp=%v sni=%s drop=%s by=%s ttl=%d next_ttl=%d adjusted=%t",
		c.RemoteAddr(), att.sni, att.drop, reason, att.ttl, newTtl, adjusted)
	if c.allowFallback {
		activated, fbReason := dpiEvasionDropCache.maybeFallbackPlainOnReached(att.host, att.drop, newTtl)
		if !activated {
			activated, fbReason = dpiEvasionDropCache.maybeFallbackPlainOnReachedAfterCooldown(att.host, att.drop)
		}
		if activated {
			_, iface, netType := currentNetContext()
			logDpiEvasionThrottled("fallback-plain",
				"comp=fallback-plain host=%s sni=%s iface=%s net_type=%s reason=%s ttl=%d next_ttl=%d ttl_s=%d",
				att.host, att.sni, iface, netType, fbReason, att.ttl, newTtl, int(plainFallbackTTL.Seconds()))
		}
	}
}

// decoyVerdict evaluates TCP_INFO against baseline using upstream rules:
// - BPF_TCP_ESTABLISHED / CLOSE_WAIT / CLOSE states
// - 1-byte FIN rule (acked >= decoyLen + 1 when closing)
// Returns (reached, answered, terminal).
func decoyVerdict(info *unix.TCPInfo, att *decoyAttempt, alreadyAnswered bool, closing bool) (reached, answered, terminal bool) {
	if att == nil || !att.hasBaseline {
		return false, alreadyAnswered, false
	}
	if alreadyAnswered {
		answered = true
	}
	if info == nil {
		return false, answered, closing
	}
	if info.Bytes_received > att.base.bytesReceived {
		answered = true
	}
	targetAcked := att.base.bytesAcked + uint64(att.decoyLen)
	if att.decoyLen > 0 && info.Bytes_retrans == att.base.bytesRetrans && info.Total_retrans == att.base.totalRetrans {
		if closing && (info.State == bpfTcpClose || info.State == bpfTcpCloseWait) {
			// 1-byte FIN rule: kernel counts FIN as 1 byte in SND.UNA/Bytes_acked.
			if info.Bytes_acked >= targetAcked+1 {
				reached = true
			}
		} else if info.Bytes_acked >= targetAcked {
			reached = true
		}
	}
	if info.State == bpfTcpClose || info.State == bpfTcpCloseWait {
		terminal = true
	}
	return reached, answered, terminal
}

func (c *decoySniConn) finishVerdict(att *decoyAttempt, reached, answered bool, reason string) {
	c.stopVerdictTimer()
	defer c.maybeEnableFastPath()
	if reached {
		c.onDecoyReached(att, reason)
	}
	if answered {
		c.answered.Store(true)
		if !c.reached.Load() && c.handshakeConfirmed.Load() && !c.sawAlert.Load() {
			if c.hasSustainedProgress() && c.verdictDone.CompareAndSwap(false, true) {
				statAnswered.Add(1)
				c.maybeRecordWorked(att, "verdict_handshake_progress")
			}
		} else if !c.reached.Load() && !c.handshakeConfirmed.Load() && c.sawAlert.Load() && !c.sslFailLogged.Load() {
			c.emitSSLFail(att, errors.New("tls alert record"), false)
		}
		return
	}
	if c.verdictDone.CompareAndSwap(false, true) {
		// Suppress a bounded number of transient no-answer verdicts during network-switch/high-RTT
		// grace windows or when settle_ms hit its cap. Repeated no-answer events still escalate
		// so a dead ipopt/ttl mode cannot stall indefinitely.
		grace := inNetworkGraceWindow(time.Now())
		if grace || att.settleCapped {
			if suppress, suppressedCount := dpiEvasionDropCache.shouldSuppressTransientNoAnswer(att.host); suppress {
				logDpiEvasionThrottled("settle-cap",
					"transient no-answer ignored tcp=%v sni=%s drop=%s ttl=%d settle_capped=%t grace=%t suppressed=%d/%d",
					c.RemoteAddr(), att.sni, att.drop, att.ttl, att.settleCapped, grace, suppressedCount, settleCapMaxSuppress)
				return
			}
		}
		statNoAnswer.Add(1)
		recordDpiEvasionIPStats(att.host, 0, att.swapMs, 0, true)
		logDpiEvasionThrottled("no-answer", "no-answer tcp=%v sni=%s drop=%s ttl=%d window=%v",
			c.RemoteAddr(), att.sni, att.drop, att.ttl, dpiEvasionVerdictWindow)
		if !c.failureRecorded.CompareAndSwap(false, true) {
			return
		}
		if c.isForcedStrategy() {
			return
		}
		nextDrop, fellBack, forgiven := dpiEvasionDropCache.failedWithCaps(att.host, att.drop, c.allowFallback, c.ipv6, dpiEvasionMD5Supported())
		if fellBack || forgiven {
			logDpiEvasionThrottled("fallback-drop", "tcp=%v sni=%s from=%s to=%s forgiven=%t",
				c.RemoteAddr(), att.sni, att.drop, nextDrop, forgiven)
			if forgiven && c.allowFallback && dpiEvasionDropCache.activatePlainFallbackIfUnverified(att.host, "no_answer_exhausted") {
				_, _, netType := currentNetContext()
				logDpiEvasionThrottled("fallback-plain",
					"host=%s sni=%s net_type=%s reason=no_answer_exhausted ttl_s=%d",
					att.host, att.sni, netType, int(plainFallbackTTL.Seconds()))
			}
		} else if c.allowFallback {
			wNext, wFellBack, wPlain := dpiEvasionDropCache.recordWindowedFailure(
				att.host, att.drop, "no_answer_window", false, true, c.ipv6, dpiEvasionMD5Supported(),
			)
			if wFellBack || wPlain {
				rotated := evictDpiEvasionPinnedIP(att.host)
				_, _, netType := currentNetContext()
				if wPlain {
					logDpiEvasionThrottled("fallback-plain",
						"net_type=%s host=%s sni=%s ttl_s=%d rotated=%t reason=no_answer_window",
						netType, att.host, att.sni, int(plainFallbackTTL.Seconds()), rotated)
				} else {
					logDpiEvasionThrottled("fallback-drop",
						"tcp=%v sni=%s from=%s to=%s rotated=%t reason=no_answer_window",
						c.RemoteAddr(), att.sni, att.drop, wNext, rotated)
				}
			}
		}
	}
}

func (c *decoySniConn) watchDecoy(raw syscall.RawConn, att *decoyAttempt) {
	c.watchDecoyAfter(raw, att, dpiEvasionVerdictWindow, func() *unix.TCPInfo {
		if raw == nil {
			return nil
		}
		return readTcpInfo(raw)
	})
}

func (c *decoySniConn) watchDecoyAfter(raw syscall.RawConn, att *decoyAttempt, window time.Duration, getInfo func() *unix.TCPInfo) {
	if att == nil || !att.hasBaseline || c.verdictDone.Load() {
		return
	}
	if window <= 0 {
		window = dpiEvasionVerdictWindow
	}
	c.stopVerdictTimer()
	t := time.AfterFunc(window, func() {
		c.verdictTimer.Store(nil)
		if c.closed.Load() || c.verdictDone.Load() {
			c.maybeEnableFastPath()
			return
		}
		var info *unix.TCPInfo
		if getInfo != nil {
			info = getInfo()
		} else if raw != nil {
			info = readTcpInfo(raw)
		}
		closing := info != nil && (info.State == bpfTcpClose || info.State == bpfTcpCloseWait)
		reached, answered, _ := decoyVerdict(info, att, c.answered.Load(), closing)
		reason := "tcp_info_ack"
		if closing {
			reason = "tcp_info_state"
		}
		c.finishVerdict(att, reached, answered, reason)
	})
	c.verdictTimer.Store(t)
	if c.verdictDone.Load() {
		c.stopVerdictTimer()
	}
}

func (c *decoySniConn) Upstream() any     { return c.Conn }
func (c *decoySniConn) NetConn() net.Conn { return c.Conn }
func (c *decoySniConn) RawConn() net.Conn { return c.Conn }
func (c *decoySniConn) SyscallConn() (syscall.RawConn, error) {
	if c.raw != nil {
		return c.raw, nil
	}
	if c.sc != nil {
		return c.sc.SyscallConn()
	}
	return nil, errors.New("underlying connection is not a syscall.Conn")
}

func (c *decoySniConn) Write(p []byte) (int, error) {
	if c.streamEnabled {
		return c.writeStream(p)
	}
	return c.writeDirect(p)
}

func (c *decoySniConn) writeDirect(p []byte) (int, error) {
	if c.fastPath.Load() {
		n, err := c.Conn.Write(p)
		if n > 0 {
			c.txBytes.Add(int64(n))
			if !c.workedRecorded.Load() && c.handshakeConfirmed.Load() && err == nil {
				c.maybeRecordWorked(c.attempt.Load(), "tls_sustained_progress")
			}
		}
		return n, err
	}
	if c.phase.CompareAndSwap(0, 1) {
		return c.spoof(p, 0)
	}
	// Handle second ClientHello after HelloRetryRequest (matching upstream decoy/conn.go).
	if c.phase.Load() == 1 && !isChangeCipherSpec(p) {
		c.phase.Store(2)
		if at := secondHelloAt(p); at >= 0 {
			return c.spoof(p, at)
		}
		c.maybeEnableFastPath()
	} else {
		c.maybeEnableFastPath()
	}
	n, err := c.Conn.Write(p)
	if n > 0 {
		c.txBytes.Add(int64(n))
		if !c.workedRecorded.Load() && c.handshakeConfirmed.Load() && err == nil {
			c.maybeRecordWorked(c.attempt.Load(), "tls_sustained_progress")
		}
	}
	return n, err
}

func (c *decoySniConn) spoof(p []byte, skip int) (int, error) {
	if c.streamHasMeta.Load() && !c.streamMeta.hasSNI {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		reason := "no_sni"
		if c.streamMeta.hasECH {
			reason = "no_sni_ech"
		}
		c.logCoverageEvent(c.streamMeta.hasECH, false, reason, "passthrough")
		return c.writeAllUnderlying(p)
	}
	raw, err := c.SyscallConn()
	if err != nil {
		return c.fallback(p, "no socket: "+err.Error())
	}
	fastOpen, proto := 0, 0
	_ = raw.Control(func(fd uintptr) {
		fastOpen, _ = unix.GetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_FASTOPEN_CONNECT)
		proto, _ = unix.GetsockoptInt(int(fd), unix.SOL_SOCKET, unix.SO_PROTOCOL)
	})
	statAttempts.Add(1)
	if fastOpen != 0 {
		return c.fallback(p, "incompatible with tcp_fast_open")
	}
	if proto == unix.IPPROTO_MPTCP {
		return c.fallback(p, "incompatible with MPTCP socket")
	}
	c.stateMu.Lock()
	curDrop := c.drop
	curTtl := c.ttl
	cachedHops := c.cachedHops
	hadFreshPick := c.hasFreshPick
	if c.allowFallback && hadFreshPick {
		c.hasFreshPick = false
	}
	c.stateMu.Unlock()

	if curDrop == "frag" {
		return c.sendFragmentedClientHello(p, skip, cachedHops)
	}
	if curDrop == "frag_tcp" {
		return c.sendTcpSegmentedClientHello(p, skip, cachedHops, fragTcpSegmentDelay)
	}
	if curDrop == "shard" && c.effectiveTuning().forceStrategy != dpiForceStrategyDecoy {
		if c.streamHasMeta.Load() {
			return c.sendShardedClientHello(p[skip:], c.streamMeta, cachedHops, false)
		}
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		c.logFamilyCoverage("unknown", "shard_no_stream_meta", "passthrough")
		return c.writeAllUnderlying(p)
	}
	if curDrop == "combo" && c.effectiveTuning().forceStrategy != dpiForceStrategyDecoy {
		if c.streamHasMeta.Load() {
			return c.sendComboClientHelloWithHooks(p[skip:], c.streamMeta, cachedHops, false, defaultShardHooks(), nil)
		}
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		c.logFamilyCoverage("unknown", "combo_no_stream_meta", "passthrough")
		return c.writeAllUnderlying(p)
	}
	if curDrop == "ipopt" && c.ipv6 {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		c.logFamilyCoverage("ipv6", "ipopt_unsupported", "passthrough")
		return c.writeAllUnderlying(p)
	}
	if c.method == "embed" {
		return c.fallback(p, "embed requires TLS-layer decoy insertion")
	}

	// Reuse the pickWithHopsForSNI result fetched in wrapDpiEvasion when still fresh;
	// re-pick on HRR second ClientHello or when constructed without a fresh pick.
	if c.allowFallback && !hadFreshPick {
		effDrop, effTtl, effHops := dpiEvasionDropCache.pickWithHopsForSNI(c.host, c.sni, "auto", curTtl, c.ipv6)
		if effDrop == "plain" && !c.strict {
			if shouldLogHostWindow("spoof_bypass", c.host, "active_plain_bypass") {
				_, iface, netType := currentNetContext()
				logDpiEvasionThrottled("fallback-plain",
					"comp=fallback-plain host=%s sni=%s iface=%s net_type=%s reason=active_plain_bypass ttl_s=%d",
					c.host, c.sni, iface, netType, int(plainFallbackShortTTL.Seconds()))
				c.emitConnTrace("spoof_bypass", "active_plain_bypass")
			}
			return c.Conn.Write(p)
		}
		if effDrop != "" && effDrop != "plain" {
			curDrop = effDrop
		}
		if effTtl >= 1 && effTtl <= 255 {
			curTtl = effTtl
		}
		cachedHops = effHops
		c.stateMu.Lock()
		c.drop = curDrop
		c.ttl = curTtl
		c.cachedHops = cachedHops
		c.stateMu.Unlock()
	}

	// Trigger async bounded hop measurement in auto mode when cache needs a fresh sample.
	if c.allowFallback && dpiEvasionDropCache.shouldMeasure(c.host) {
		if peer, ok := sockPeerAddrPort(raw); ok {
			if done, leader := dpiEvasionDropCache.tryAcquireBusy(c.host); leader {
				select {
				case dpiEvasionHopSem <- struct{}{}:
					mark, iface := readConnMarkAndIface(raw)
					host := c.host
					sni := c.sni
					cfgTtl := c.cfgTtl
					if cfgTtl <= 0 {
						cfgTtl = dpiEvasionDefaultTtl
					}
					startEpoch := dpiEvasionNetEpoch.Load()
					go func() {
						defer func() {
							<-dpiEvasionHopSem
							done()
						}()
						hopCtx, hopCancel := context.WithCancel(context.Background())
						defer hopCancel()
						hops, ok := searchHopCtxParallel(hopCtx, func(pctx context.Context, ttl int) (bool, bool) {
							if dpiEvasionNetEpoch.Load() != startEpoch {
								hopCancel()
								return false, false
							}
							return measureHopCtx(pctx, peer, ttl, mark, iface, nil)
						})
						if dpiEvasionNetEpoch.Load() != startEpoch {
							return
						}
						if ok {
							statHopsMeasured.Add(1)
							if eff := dpiEvasionDropCache.recordMeasuredForSNICapped(host, sni, hops, cfgTtl); eff > 0 {
								logDpiEvasionThrottled("hops-measured", "hops host=%s measured=%d eff_ttl=%d mark=%d", host, hops, eff, mark)
							}
						} else {
							statHopsFailed.Add(1)
							dpiEvasionDropCache.recordMeasureFailed(host)
						}
					}()
				default:
					done()
				}
			}
		}
	}

	var plan decoyPlan
	var ok bool
	if preset := c.presetHello.Load(); preset != nil && len(*preset) > 0 && c.method == "hello" {
		framed := splitTlsRecord(p[skip:], len(*preset))
		if framed != nil {
			plan = decoyPlan{real: framed[:len(*preset)], decoy: copyBytes(*preset), tail: framed[len(*preset):], how: "hello"}
			ok = true
		}
	}
	if !ok {
		plan, ok = buildDecoyPlanWithFP(p[skip:], c.method, c.sni, c.rawHex, c.fresh, c.fpProfile)
	}
	if !ok {
		return c.fallback(p, plan.why)
	}
	if plan.why != "" && c.strict {
		return c.fallback(p, "strict rejected fallback to "+plan.how+": "+plan.why)
	}

	pre := p[:skip]
	sent := 0
	if len(pre) > 0 {
		n, err := c.Conn.Write(pre)
		sent += n
		if err != nil {
			c.emitConnTrace("pre_write_err", err.Error())
			return sent, err
		}
	}

	decoySid, _ := tlsSessionID(plan.decoy, tlsHandshakeClientHello)
	realSid, _ := tlsSessionID(plan.real, tlsHandshakeClientHello)
	realSni := ""
	if s, e, ok := findTlsSniSpan(p[skip:]); ok && s < e && e <= len(p[skip:]) {
		realSni = string(p[skip:][s:e])
	}
	if !c.allowFallback {
		dpiEvasionDropCache.mu.Lock()
		if e, ok := dpiEvasionDropCache.entryLocked(c.host); ok {
			cachedHops = e.hops
		}
		dpiEvasionDropCache.mu.Unlock()
		c.stateMu.Lock()
		c.cachedHops = cachedHops
		c.stateMu.Unlock()
	}
	// Publish immutable initial attempt before sending decoy so concurrent Read/Close
	// never observe partially mutated structs.
	att := &decoyAttempt{
		host:     c.host,
		sni:      c.sni,
		realSni:  realSni,
		drop:     curDrop,
		ttl:      curTtl,
		hops:     cachedHops,
		decoyLen: len(plan.decoy),
		decoySid: copyBytes(decoySid),
		realSid:  copyBytes(realSid),
		sentAt:   time.Now(),
	}
	c.attempt.Store(att)

	path, base, hasBase, queued, swapMs, settleMs, settleCapped, err := sendDecoyAndSwapCtxWithTuning(c.currentWriteDeadline(), c.closed.Load, raw, c.host, plan.real, plan.decoy, curDrop, curTtl, c.ipv6, c.effectiveTuning())
	attDone := *att
	attDone.path = path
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
			n, ferr := c.fallback(p[sent:], err.Error())
			return sent + n, ferr
		}
		c.attempt.Store(&attDone)
		logDpiEvasionThrottled("close-decoy", "closed tcp=%v method=%s drop=%s reason=%v", c.RemoteAddr(), plan.how, curDrop, err)
		c.emitSSLFail(&attDone, err, errors.Is(err, syscall.ECONNRESET) || errors.Is(err, unix.ECONNRESET))
		c.emitConnTrace("swap_err_queued", err.Error())
		c.stopVerdictTimer()
		_ = c.Conn.Close()
		return sent, err
	}
	c.attempt.Store(&attDone)
	statSent.Add(1)
	sent += len(plan.real)
	c.txBytes.Add(int64(len(plan.real)))
	logDpiEvasionThrottled("fire-decoy", "fired cid=%d tcp=%v mode=decoy_sni method=%s sni=%s ttl=%d drop=%s path=%s real_bytes=%d swap_ms=%d settle_ms=%d",
		c.connID, c.RemoteAddr(), plan.how, c.sni, curTtl, curDrop, path, len(plan.real), swapMs, settleMs)

	if hasBase {
		c.watchDecoy(raw, &attDone)
	}

	if len(plan.tail) > 0 {
		n, err := c.Conn.Write(plan.tail)
		if err != nil {
			c.emitConnTrace("tail_write_err", err.Error())
			return min(sent+n, len(p)), err
		}
	}
	return len(p), nil
}

func (c *decoySniConn) fallback(p []byte, reason string) (int, error) {
	statFallback.Add(1)
	if c.strict {
		statStrictClosed.Add(1)
		logDpiEvasionThrottled("strict-close", "strict closed tcp=%v method=%s reason=%s", c.RemoteAddr(), c.method, reason)
		c.emitConnTrace("strict_close", reason)
		_ = c.Conn.Close()
		return 0, fmt.Errorf("dpi-evasion decoy_sni strict: %s", reason)
	}
	logDpiEvasionThrottled("fallback-decoy", "fallback tcp=%v method=%s sni=%s reason=%s; sending unmodified",
		c.RemoteAddr(), c.method, c.sni, reason)
	c.emitConnTrace("spoof_fallback", reason)
	return c.Conn.Write(p)
}

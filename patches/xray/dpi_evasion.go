//go:build linux

package internet

import (
	"bufio"
	"context"
	"crypto/rand"
	"encoding/hex"
	"errors"
	"expvar"
	"fmt"
	"io"
	"net"
	"net/netip"
	"os"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/unix"
)
const (
	dpiEvasionEnvVar           = "DISCOVERED_DPI_EVASION"
	dpiEvasionDnsServersEnvVar = "DISCOVERED_DNS_SERVERS"
	dpiEvasionLogLevelEnvVar   = "DISCOVERED_DPI_LOG_LEVEL"
	dpiEvasionNetIfaceEnvVar   = "DISCOVERED_NET_IFACE"
	dpiEvasionNetTypeEnvVar    = "DISCOVERED_NET_TYPE"
	dpiEvasionNetEpochEnvVar   = "DISCOVERED_NET_EPOCH"
	dpiEvasionTTLProfileEnvVar = "DISCOVERED_TTL_PROFILE_PATH"
	dpiEvasionDefaultSni       = "chatgpt.com"
	dpiEvasionDefaultTtl     = 10
	dpiEvasionPassthrough    = "_"
	dpiEvasionQueueWait      = time.Second
	dpiEvasionPollInterval   = time.Millisecond
	dpiEvasionPollMaxBackoff = 16 * time.Millisecond
	dpiEvasionHopBackoffInit = 5 * time.Millisecond
	dpiEvasionHopBackoffMax  = 80 * time.Millisecond
	dpiEvasionMemfdPoolSize  = 4096
	dpiEvasionPollMin        = 20 * time.Millisecond
	dpiEvasionPollMax        = 100 * time.Millisecond
	dpiEvasionAckInterval    = 30 * time.Millisecond
	dpiEvasionAckLimit       = 5 * time.Second
	dpiEvasionSettleMin      = 10 * time.Millisecond
	dpiEvasionSettleMax      = 50 * time.Millisecond
	dpiEvasionSettleFloorMin = 5 * time.Millisecond
	dpiEvasionSettleFloorMax = 50 * time.Millisecond
	dpiEvasionSettleRttPctDef = 10
	dpiEvasionSettleRttPctMin = 10
	dpiEvasionSettleRttPctMax = 50
	dpiEvasionSettleIPOptMin = 60 * time.Millisecond
	dpiEvasionSettleIPOptMax = 120 * time.Millisecond
	dpiEvasionSettleStableAfter = 3
	dpiEvasionSettleStepMs      = 5
	dpiEvasionSettleMaxReduceMs = 30
	goodTTLEvictFails           = 3
	dpiEvasionNetGraceWindow = 8 * time.Second
	dpiEvasionHighRTTThresh  = 300 * time.Millisecond
	dpiEvasionSummaryWindow  = 10 * time.Second
	dpiEvasionChurnWindow         = 10 * time.Second
	dpiEvasionChurnThreshold      = 15
	dpiEvasionChurnMaxFailDurMs   = 3000
	dpiEvasionChurnMaxFailRxBytes = 65536
	dpiEvasionFailWindow              = 12 * time.Second
	dpiEvasionFailWindowThreshold     = 2
	// Two-tier post-handshake progress thresholds calibrated from b274 device logs:
	//   - High-water burst (immediate worked()): rx >= 16 KiB AND tx >= 4 KiB.
	//   - Sustained low-traffic/short WS/splithttp (b274 logs: rx 4463-5983, tx 2292-6052,
	//     match=real): rx >= 4 KiB AND tx >= 2 KiB.
	// Stalled cellular handshake flights (b237/b243 evidence: rx ~3.3 KB,
	// tx ~2.0 KB then stall) stay strictly below both tiers and still escalate.
	dpiEvasionConfirmedMinRxBytes     = 16384
	dpiEvasionConfirmedMinRxMin       = 4096
	dpiEvasionConfirmedMinRxMax       = 131072
	dpiEvasionConfirmedMinTxBytes     = 4096
	dpiEvasionConfirmedMinTxMin       = 1024
	dpiEvasionConfirmedMinTxMax       = 65536
	dpiEvasionConfirmedLowRxBytes     = 4096
	dpiEvasionConfirmedLowRxMin       = 1024
	dpiEvasionConfirmedLowRxMax       = 65536
	dpiEvasionConfirmedLowTxBytes     = 2048
	dpiEvasionConfirmedLowTxMin       = 512
	dpiEvasionConfirmedLowTxMax       = 32768
	dpiEvasionConfirmedLowMinAge      = 1 * time.Second
	dpiEvasionConfirmedMaxExtends     = 3
	// Bounded post-confirmation progress window before proactively recording
	// short_confirmed_close on stalled/half-closed connections (extended while
	// traffic is actively flowing, up to dpiEvasionConfirmedMaxExtends times).
	dpiEvasionConfirmedProgressWindow = 5 * time.Second
	dpiEvasionShortCloseMaxSteps      = 2
	dpiEvasionRequestBytes   = 1200
	dpiEvasionDnsTimeout        = 2 * time.Second
	dpiEvasionDnsTotalTimeoutMax = 5 * time.Second
	dpiEvasionDnsCacheTTL       = 90 * time.Second
	dpiEvasionDnsNegCacheTTL    = 15 * time.Second
	dpiEvasionDnsCacheMax       = 256
	dpiEvasionDnsRefreshMax     = 4
	dpiEvasionMaxHopProbes      = 2
	// Prewarm disabled by default: b276 device logs showed hit_rate=0.11, discard_ttl=3
	// and xmux/mux reuse handles connection pooling without speculative idle dials.
	// Manual/debug opt-in via ;prewarm_max=1..4 remains supported.
	dpiEvasionPrewarmMaxPerKey  = 0
	dpiEvasionPrewarmMaxPerKeyMin = 0
	dpiEvasionPrewarmMaxPerKeyMax = 4
	dpiEvasionPrewarmMaxKeys    = 32
	dpiEvasionPrewarmIdleTTL    = 5 * time.Second
	dpiEvasionPrewarmIdleMinSec = 1
	dpiEvasionPrewarmIdleMaxSec = 60
	dpiEvasionPrewarmDialTimeout = 4 * time.Second
	dpiEvasionPrewarmMaxInFlight = 2
	dpiEvasionSNIHintsMax       = 128
	dpiEvasionMemfdPoolCap      = 12
	dpiEvasionWatchInterval     = 50 * time.Millisecond
	dpiEvasionVerdictWindow     = 3 * time.Second
	dpiEvasionDropCacheMax      = 128
	dpiEvasionNoAnswerLimit     = 2
	// TLS alert content type
	tlsRecordAlert = 0x15
	// Upstream hops.go constants.
	hopLast            = 30
	hopOutlierMaxDelta = 6
	hopFineTries       = 2
	hopWait         = 2500 * time.Millisecond
	hopWaitMin      = 400 * time.Millisecond
	hopWaitMax      = 2500 * time.Millisecond
	hopGrace        = 20 * time.Millisecond
	ttlLifetime     = 6 * time.Hour
	ttlRetry        = 30 * time.Second
	ttlNearest      = 4
	ttlMargin       = 2
	ttlMaxMargin    = 8
	ttlFailLimit    = 2
	ttlStrikeLimit  = 2
	ttlWait         = 4 * time.Second
	// Upstream own.go constants.
	foreignLookupTimeout = 3 * time.Second
	foreignSeenMax       = 1024
	// Linux TCP states (include/net/tcp_states.h).
	bpfTcpEstablished = 1
	bpfTcpClose       = 7
	bpfTcpCloseWait   = 8
	tlsRecordHeaderSize      = 5
	tlsHandshakeHeaderSize   = 4
	tlsRecordHandshake       = 0x16
	tlsHandshakeClientHello  = 0x01
	tlsHandshakeServerHello  = 0x02
	tlsSessionIdOffset       = tlsRecordHeaderSize + tlsHandshakeHeaderSize + 2 + 32
	tlsExtensionHeaderSize   = 4
	tlsSniExtLenOffset       = 2
	tlsSniListLenOffset      = 4
	tlsSniNameLenOffset      = 7
	tlsSniNameOffset         = 9
	tlsBytesAfterSni         = 16
	tcpStateEstablishedState = bpfTcpEstablished
	tcpStateCloseWaitState   = bpfTcpCloseWait
)

var (
	ipOptionNops = []byte{1, 1, 1, 1}
	hopCoarse    = [...]int{4, 6, 12, 20, 24}
	// TCP_MD5SIG key matching upstream decoy implementation.
	md5SigKey = []byte("xray")
	// Neutral expvar namespace for dpi-evasion runtime counters.
	dpiEvasionStats         = expvar.NewMap("dpievasion")
	statAttempts            = expvarInt("attempts")
	statSent                = expvarInt("sent")
	statFallback            = expvarInt("fallback")
	statReached             = expvarInt("reached")
	statAnswered            = expvarInt("answered")
	statNoAnswer            = expvarInt("no_answer")
	statStrictClosed        = expvarInt("strict_closed")
	statHopsMeasured        = expvarInt("hops_measured")
	statHopsFailed          = expvarInt("hops_failed")
	statSentTTL             = expvarInt("sent_ttl")
	statSentIPOpt           = expvarInt("sent_ipopt")
	statSentMD5             = expvarInt("sent_md5")
	statSslFail             = expvarInt("ssl_fail")
	statRestoreSkipped      = expvarInt("restore_skipped")
	statSettleCapped        = expvarInt("settle_capped")
	statChurnWarn           = expvarInt("churn_warn")
	dpiEvasionMD5Supported  = sync.OnceValue(probeMD5Support)
)

func expvarInt(name string) *expvar.Int {
	v := new(expvar.Int)
	dpiEvasionStats.Set(name, v)
	return v
}

// tcpMD5Sig mirrors Linux struct tcp_md5sig (uapi/linux/tcp.h) for ARM64/AMD64:
// struct __kernel_sockaddr_storage (128 bytes, 8-byte aligned) + 8-byte header + 80-byte key = 216 bytes.
type tcpMD5Sig struct {
	_         [0]uint64
	addr      [128]byte
	flags     uint8
	prefixlen uint8
	keylen    uint16
	ifindex   int32
	key       [80]byte
}

func fillMD5Sockaddr(sig *tcpMD5Sig, ip netip.Addr) bool {
	if !ip.IsValid() {
		return false
	}
	ip = ip.Unmap()
	if ip.Is4() {
		sa := (*unix.RawSockaddrInet4)(unsafe.Pointer(&sig.addr))
		sa.Family = unix.AF_INET
		sa.Addr = ip.As4()
		return true
	}
	sa := (*unix.RawSockaddrInet6)(unsafe.Pointer(&sig.addr))
	sa.Family = unix.AF_INET6
	sa.Addr = ip.As16()
	return true
}

// setMD5 attaches or removes a TCP_MD5SIG key on fd for peer.
// Runs directly against the Linux kernel without stripping or stubbing.
func setMD5(fd int, peer netip.Addr, on bool) error {
	var sig tcpMD5Sig
	if !fillMD5Sockaddr(&sig, peer) {
		return errors.New("invalid peer IP for TCP_MD5SIG")
	}
	if on {
		sig.keylen = uint16(len(md5SigKey))
		copy(sig.key[:], md5SigKey)
	}
	_, _, errno := unix.Syscall6(
		unix.SYS_SETSOCKOPT,
		uintptr(fd),
		uintptr(unix.IPPROTO_TCP),
		uintptr(unix.TCP_MD5SIG),
		uintptr(unsafe.Pointer(&sig)),
		unsafe.Sizeof(sig),
		0,
	)
	if errno != 0 {
		return errno
	}
	return nil
}

func probeMD5Support() bool {
	fd, err := unix.Socket(unix.AF_INET, unix.SOCK_STREAM|unix.SOCK_CLOEXEC, 0)
	if err != nil {
		return false
	}
	defer unix.Close(fd)
	loopback := netip.AddrFrom4([4]byte{127, 0, 0, 1})
	if err := setMD5(fd, loopback, true); err != nil {
		return false
	}
	_ = setMD5(fd, loopback, false)
	return true
}

// readConnMarkAndIface extracts SO_MARK and SO_BINDTODEVICE from an active socket
// so hop-distance probes follow the exact same routing path / VPN protect mark.
func readConnMarkAndIface(raw syscall.RawConn) (mark int, iface string) {
	if raw == nil {
		return 0, ""
	}
	_ = raw.Control(func(fd uintptr) {
		if m, err := unix.GetsockoptInt(int(fd), unix.SOL_SOCKET, unix.SO_MARK); err == nil {
			mark = m
		}
		if name, err := unix.GetsockoptString(int(fd), unix.SOL_SOCKET, unix.SO_BINDTODEVICE); err == nil {
			iface = strings.TrimRight(name, "\x00")
		}
	})
	return mark, iface
}

type dpiEvasionMode int

const (
	dpiEvasionOff dpiEvasionMode = iota
	dpiEvasionDecoySni
	dpiEvasionTcpOob
	dpiEvasionTtl
)

func (m dpiEvasionMode) String() string {
	switch m {
	case dpiEvasionDecoySni:
		return "decoy_sni"
	case dpiEvasionTcpOob:
		return "oob"
	case dpiEvasionTtl:
		return "ttl"
	default:
		return "off"
	}
}

type dpiEvasionStep struct {
	passthrough bool
	value       byte
}

type dpiEvasionTuning struct {
	settleFloor      time.Duration
	settleRttPct     int
	burstRx          int64
	burstTx          int64
	sustainedRx      int64
	sustainedTx      int64
	prewarmMaxPerKey int
	prewarmIdleTTL   time.Duration
	forceStrategy    string
	shardChunkMin    int
	shardChunkMax    int
	shardDelayMinMs  int
	shardDelayMaxMs  int
	shardBudgetMs    int
	shardMaxSegments int
	// Debug-gated, default-off experimental flags (prewarm_max stays user tuning).
	expDialRace    bool
	expReuse       bool
	expKernelDrain bool
}

func defaultDpiEvasionTuning() dpiEvasionTuning {
	return dpiEvasionTuning{
		settleFloor:      dpiEvasionSettleMin,
		settleRttPct:     dpiEvasionSettleRttPctDef,
		burstRx:          dpiEvasionConfirmedMinRxBytes,
		burstTx:          dpiEvasionConfirmedMinTxBytes,
		sustainedRx:      dpiEvasionConfirmedLowRxBytes,
		sustainedTx:      dpiEvasionConfirmedLowTxBytes,
		prewarmMaxPerKey: dpiEvasionPrewarmMaxPerKey,
		prewarmIdleTTL:   dpiEvasionPrewarmIdleTTL,
		forceStrategy:    dpiForceStrategyAuto,
		shardChunkMin:    dpiShardChunkMinDef,
		shardChunkMax:    dpiShardChunkMaxDef,
		shardDelayMinMs:  dpiShardDelayMinDefMs,
		shardDelayMaxMs:  dpiShardDelayMaxDefMs,
		shardBudgetMs:    dpiShardBudgetDefMs,
		shardMaxSegments: dpiShardMaxSegsDef,
	}
}

func clampInt(v, minV, maxV int) int {
	if v < minV {
		return minV
	}
	if v > maxV {
		return maxV
	}
	return v
}

func clampInt64(v, minV, maxV int64) int64 {
	if v < minV {
		return minV
	}
	if v > maxV {
		return maxV
	}
	return v
}

func clampDpiEvasionTuning(t dpiEvasionTuning) dpiEvasionTuning {
	if t.settleFloor <= 0 {
		t.settleFloor = dpiEvasionSettleMin
	}
	t.settleFloor = clampDuration(t.settleFloor, dpiEvasionSettleFloorMin, dpiEvasionSettleFloorMax)
	if t.settleRttPct <= 0 {
		t.settleRttPct = dpiEvasionSettleRttPctDef
	}
	t.settleRttPct = clampInt(t.settleRttPct, dpiEvasionSettleRttPctMin, dpiEvasionSettleRttPctMax)
	if t.burstRx <= 0 {
		t.burstRx = dpiEvasionConfirmedMinRxBytes
	}
	t.burstRx = clampInt64(t.burstRx, dpiEvasionConfirmedMinRxMin, dpiEvasionConfirmedMinRxMax)
	if t.burstTx <= 0 {
		t.burstTx = dpiEvasionConfirmedMinTxBytes
	}
	t.burstTx = clampInt64(t.burstTx, dpiEvasionConfirmedMinTxMin, dpiEvasionConfirmedMinTxMax)
	if t.sustainedRx <= 0 {
		t.sustainedRx = dpiEvasionConfirmedLowRxBytes
	}
	t.sustainedRx = clampInt64(t.sustainedRx, dpiEvasionConfirmedLowRxMin, dpiEvasionConfirmedLowRxMax)
	if t.sustainedTx <= 0 {
		t.sustainedTx = dpiEvasionConfirmedLowTxBytes
	}
	t.sustainedTx = clampInt64(t.sustainedTx, dpiEvasionConfirmedLowTxMin, dpiEvasionConfirmedLowTxMax)
	t.prewarmMaxPerKey = clampInt(t.prewarmMaxPerKey, dpiEvasionPrewarmMaxPerKeyMin, dpiEvasionPrewarmMaxPerKeyMax)
	if t.prewarmIdleTTL <= 0 {
		t.prewarmIdleTTL = dpiEvasionPrewarmIdleTTL
	}
	t.prewarmIdleTTL = clampDuration(
		t.prewarmIdleTTL,
		time.Duration(dpiEvasionPrewarmIdleMinSec)*time.Second,
		time.Duration(dpiEvasionPrewarmIdleMaxSec)*time.Second,
	)
	t.forceStrategy = normalizeForceStrategy(t.forceStrategy)
	if t.shardChunkMin <= 0 {
		t.shardChunkMin = dpiShardChunkMinDef
	}
	t.shardChunkMin = clampInt(t.shardChunkMin, dpiShardChunkMinLo, dpiShardChunkMinHi)
	if t.shardChunkMax <= 0 {
		t.shardChunkMax = dpiShardChunkMaxDef
	}
	t.shardChunkMax = clampInt(t.shardChunkMax, t.shardChunkMin, dpiShardChunkMaxHi)
	if t.shardDelayMinMs < 0 {
		t.shardDelayMinMs = dpiShardDelayMinDefMs
	}
	t.shardDelayMinMs = clampInt(t.shardDelayMinMs, dpiShardDelayMinLoMs, dpiShardDelayMinHiMs)
	if t.shardDelayMaxMs < 0 {
		t.shardDelayMaxMs = dpiShardDelayMaxDefMs
	}
	t.shardDelayMaxMs = clampInt(t.shardDelayMaxMs, t.shardDelayMinMs, dpiShardDelayMaxHiMs)
	if t.shardBudgetMs < 0 {
		t.shardBudgetMs = dpiShardBudgetDefMs
	}
	t.shardBudgetMs = clampInt(t.shardBudgetMs, dpiShardBudgetLoMs, dpiShardBudgetHiMs)
	if t.shardMaxSegments <= 0 {
		t.shardMaxSegments = dpiShardMaxSegsDef
	}
	t.shardMaxSegments = clampInt(t.shardMaxSegments, dpiShardMaxSegsLo, dpiShardMaxSegsHi)
	return t
}

func applyDpiEvasionTuningKV(t dpiEvasionTuning, kv map[string]string) dpiEvasionTuning {
	parseInt := func(key string) (int, bool) {
		raw, ok := kv[key]
		if !ok || raw == "" {
			return 0, false
		}
		n, err := strconv.Atoi(strings.TrimSpace(raw))
		if err != nil {
			return 0, false
		}
		return n, true
	}
	if n, ok := parseInt("settle_floor_ms"); ok {
		t.settleFloor = time.Duration(clampInt(n, int(dpiEvasionSettleFloorMin/time.Millisecond), int(dpiEvasionSettleFloorMax/time.Millisecond))) * time.Millisecond
	}
	if n, ok := parseInt("settle_rtt_pct"); ok {
		t.settleRttPct = clampInt(n, dpiEvasionSettleRttPctMin, dpiEvasionSettleRttPctMax)
	}
	if n, ok := parseInt("burst_rx"); ok {
		t.burstRx = clampInt64(int64(n), dpiEvasionConfirmedMinRxMin, dpiEvasionConfirmedMinRxMax)
	}
	if n, ok := parseInt("burst_tx"); ok {
		t.burstTx = clampInt64(int64(n), dpiEvasionConfirmedMinTxMin, dpiEvasionConfirmedMinTxMax)
	}
	if n, ok := parseInt("sustained_rx"); ok {
		t.sustainedRx = clampInt64(int64(n), dpiEvasionConfirmedLowRxMin, dpiEvasionConfirmedLowRxMax)
	}
	if n, ok := parseInt("sustained_tx"); ok {
		t.sustainedTx = clampInt64(int64(n), dpiEvasionConfirmedLowTxMin, dpiEvasionConfirmedLowTxMax)
	}
	if n, ok := parseInt("prewarm_max"); ok {
		t.prewarmMaxPerKey = clampInt(n, dpiEvasionPrewarmMaxPerKeyMin, dpiEvasionPrewarmMaxPerKeyMax)
	}
	if n, ok := parseInt("prewarm_idle_s"); ok {
		t.prewarmIdleTTL = time.Duration(clampInt(n, dpiEvasionPrewarmIdleMinSec, dpiEvasionPrewarmIdleMaxSec)) * time.Second
	}
	if raw, ok := kv["force_strategy"]; ok && raw != "" {
		t.forceStrategy = normalizeForceStrategy(strings.ToLower(strings.TrimSpace(raw)))
	}
	if n, ok := parseInt("shard_chunk_min"); ok {
		t.shardChunkMin = clampInt(n, dpiShardChunkMinLo, dpiShardChunkMinHi)
	}
	if n, ok := parseInt("shard_chunk_max"); ok {
		t.shardChunkMax = clampInt(n, dpiShardChunkMinLo, dpiShardChunkMaxHi)
	}
	if n, ok := parseInt("shard_delay_min_ms"); ok {
		t.shardDelayMinMs = clampInt(n, dpiShardDelayMinLoMs, dpiShardDelayMinHiMs)
	}
	if n, ok := parseInt("shard_delay_max_ms"); ok {
		t.shardDelayMaxMs = clampInt(n, dpiShardDelayMinLoMs, dpiShardDelayMaxHiMs)
	}
	if n, ok := parseInt("shard_budget_ms"); ok {
		t.shardBudgetMs = clampInt(n, dpiShardBudgetLoMs, dpiShardBudgetHiMs)
	}
	if n, ok := parseInt("shard_max_segments"); ok {
		t.shardMaxSegments = clampInt(n, dpiShardMaxSegsLo, dpiShardMaxSegsHi)
	}
	parseBool := func(key string) (bool, bool) {
		raw, ok := kv[key]
		if !ok || raw == "" {
			return false, false
		}
		v := strings.ToLower(strings.TrimSpace(raw))
		return v == "1" || v == "true" || v == "yes" || v == "on", true
	}
	if b, ok := parseBool("exp_race"); ok {
		t.expDialRace = b
	}
	if b, ok := parseBool("exp_reuse"); ok {
		t.expReuse = b
	}
	if b, ok := parseBool("exp_kdrain"); ok {
		t.expKernelDrain = b
	}
	return clampDpiEvasionTuning(t)
}

func formatEffectiveDpiTuning(cid uint64, t dpiEvasionTuning) string {
	ct := clampDpiEvasionTuning(t)
	base := fmt.Sprintf(
		"cid=%d settle_floor_ms=%d settle_rtt_pct=%d burst_rx=%d burst_tx=%d sustained_rx=%d sustained_tx=%d prewarm_max=%d prewarm_idle_s=%d force_strategy=%s shard_chunk_min=%d shard_chunk_max=%d shard_delay_min_ms=%d shard_delay_max_ms=%d shard_budget_ms=%d shard_max_segments=%d",
		cid,
		int(ct.settleFloor/time.Millisecond),
		ct.settleRttPct,
		ct.burstRx,
		ct.burstTx,
		ct.sustainedRx,
		ct.sustainedTx,
		ct.prewarmMaxPerKey,
		int(ct.prewarmIdleTTL/time.Second),
		ct.forceStrategy,
		ct.shardChunkMin,
		ct.shardChunkMax,
		ct.shardDelayMinMs,
		ct.shardDelayMaxMs,
		ct.shardBudgetMs,
		ct.shardMaxSegments,
	)
	if ct.expDialRace || ct.expReuse || ct.expKernelDrain {
		return fmt.Sprintf("%s exp_race=%t exp_reuse=%t exp_kdrain=%t",
			base, ct.expDialRace, ct.expReuse, ct.expKernelDrain)
	}
	return base
}

type dpiEvasionConfig struct {
	mode        dpiEvasionMode
	sni         string
	autoSni     bool
	ttl         int
	method      string
	drop        string
	raw         []byte
	fresh       [][2]int
	dnsRedirect bool
	steps       []dpiEvasionStep
	strict      bool
	tuning      dpiEvasionTuning
}

type parsedUpstreamDecoy struct {
	sni         string
	autoSni     bool
	ttl         int
	drop        string
	method      string
	raw         []byte
	fresh       [][2]int
	strict      bool
	dnsRedirect bool
}

// parseUpstreamDecoySpec parses the dot-separated decoy token syntax:
//
//	[strict.][dns.][hello|swap|hex|get|post|embed.][auto|ipopt|md5|1..255.]<domain-or-hex>
//
// When "dns." is explicitly present, outbound TCP dials resolve the decoy domain and
// redirect the destination IP to the resolved address while preserving port and TLS SNI.
func parseUpstreamDecoySpec(spec string, fallbackTtl int) (parsedUpstreamDecoy, error) {
	trimmed := strings.TrimSpace(spec)
	out := parsedUpstreamDecoy{
		ttl:    fallbackTtl,
		drop:   "auto",
		method: "swap",
	}
	if out.ttl < 1 || out.ttl > 255 {
		out.ttl = dpiEvasionDefaultTtl
	}
	if trimmed == "" || strings.EqualFold(trimmed, "auto") {
		out.sni = dpiEvasionDefaultSni
		out.autoSni = true
		return out, nil
	}
	word, rest, _ := strings.Cut(trimmed, ".")
	lowerWord := strings.ToLower(word)
	if lowerWord == "strict" && rest != "" {
		out.strict = true
		word, rest, _ = strings.Cut(rest, ".")
		lowerWord = strings.ToLower(word)
	}
	if lowerWord == "dns" && rest != "" {
		out.dnsRedirect = true
		word, rest, _ = strings.Cut(rest, ".")
		lowerWord = strings.ToLower(word)
	}
	if isDecoyMethodWord(lowerWord) && (normalizeDecoyMethod(lowerWord) == "hex" || rest != "") {
		out.method = normalizeDecoyMethod(lowerWord)
		if rest != "" {
			word, rest, _ = strings.Cut(rest, ".")
			lowerWord = strings.ToLower(word)
		} else {
			word = ""
			lowerWord = ""
		}
	}
	name := word
	if rest != "" {
		name = word + "." + rest
		if _, err := netip.ParseAddr(name); err == nil {
			return parsedUpstreamDecoy{}, fmt.Errorf("invalid decoy domain %q", name)
		}
		switch lowerWord {
		case "auto":
			out.drop = "auto"
			name = rest
		case "ipopt":
			out.drop = "ipopt"
			name = rest
		case "md5":
			out.drop = "md5"
			name = rest
		default:
			if n, err := strconv.Atoi(word); err == nil && n >= 1 && n <= 255 && strconv.Itoa(n) == word {
				out.drop = "ttl"
				out.ttl = n
				name = rest
			}
		}
	}
	if out.method == "embed" && out.drop != "auto" && out.drop != "ttl" {
		return parsedUpstreamDecoy{}, fmt.Errorf("embed only supports auto or ttl drop mode, got %q", out.drop)
	}
	if out.method == "hex" {
		raw, err := hex.DecodeString(strings.TrimPrefix(strings.ToLower(name), "0x"))
		if err != nil || len(raw) <= tlsRecordHeaderSize {
			return parsedUpstreamDecoy{}, fmt.Errorf("invalid hex decoy payload %q", name)
		}
		out.raw = raw
		out.fresh = freshHelloSpans(raw)
		out.sni = "hex"
		return out, nil
	}
	if strings.EqualFold(name, "auto") {
		out.sni = dpiEvasionDefaultSni
		out.autoSni = true
		return out, nil
	}
	if !isValidDecoyDomain(name) {
		return parsedUpstreamDecoy{}, fmt.Errorf("invalid decoy domain %q", name)
	}
	out.sni = strings.ToLower(name)
	return out, nil
}

func isDecoyMethodWord(w string) bool {
	switch w {
	case "hello", "clienthello", "swap", "fullhello", "hex", "get", "post", "embed":
		return true
	default:
		return false
	}
}

func normalizeDecoyMethod(w string) string {
	switch w {
	case "clienthello":
		return "hello"
	case "fullhello":
		return "swap"
	default:
		return w
	}
}

func isValidDecoyDomain(name string) bool {
	if name == "" || len(name) > 253 || net.ParseIP(name) != nil {
		return false
	}
	for _, label := range strings.Split(name, ".") {
		if label == "" || len(label) > 63 {
			return false
		}
	}
	for i := 0; i < len(name); i++ {
		c := name[i]
		if !((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '.' || c == '-') {
			return false
		}
	}
	return true
}

var (
	dpiEvasionSpecMu    sync.RWMutex
	dpiEvasionSpecCache = make(map[string]*dpiEvasionConfig)
	dpiEvasionNoMemfd     atomic.Bool
	dpiEvasionNoOutqnsd   atomic.Bool
	dpiEvasionMemfdNew    = unix.MemfdCreate
	dpiEvasionDefaultDNSServers = []string{"1.1.1.1:53", "8.8.8.8:53"}
	dpiEvasionDnsHedgeDelay     = 200 * time.Millisecond
	dpiEvasionLookupIP          = lookupDpiEvasionIPs
	dpiEvasionResolveWithServer = func(ctx context.Context, server, domain string) ([]netip.Addr, error) {
		return newDpiEvasionResolver(server).LookupNetIP(ctx, "ip", domain)
	}
	dpiEvasionDnsCacheMu  sync.RWMutex
	dpiEvasionDnsCache    = make(map[string]dpiEvasionDnsCacheEntry)
	dpiEvasionDnsFlightMu sync.Mutex
	dpiEvasionDnsFlights  = make(map[string]*dpiEvasionDnsFlight)
	dpiEvasionDnsRefreshSem = make(chan struct{}, dpiEvasionDnsRefreshMax)
	dpiEvasionHopSem        = make(chan struct{}, dpiEvasionMaxHopProbes)
	dpiEvasionPrewarmPool   = newPrewarmConnPool()
	dpiEvasionLogMu       sync.Mutex
	dpiEvasionBypassLogMu sync.Mutex
	dpiEvasionBypassLog   = make(map[string]time.Time)
	dpiEvasionLogState    = make(map[string]*dpiEvasionLogBucket)
	dpiEvasionHelloCache   sync.Map // map[string]*helloTemplate
	dpiEvasionLogInterval  = 3 * time.Second
	dpiEvasionDropCache    = newTTLCache(dpiEvasionDropCacheMax)
	dpiEvasionWarnInflight atomic.Bool
	// Upstream own.go foreignSeen cache (cap 1024).
	foreignSeenMu sync.RWMutex
	foreignSeen   = make(map[string]time.Time)
	// Pooled buffered CSPRNG reader to reduce repeated getrandom syscalls in hot paths.
	dpiEvasionRandPool = sync.Pool{
		New: func() any {
			return bufio.NewReaderSize(rand.Reader, 256)
		},
	}
	// Pooled scratch byte buffers for ClientHello decoy construction / swap framing.
	dpiEvasionScratchPool = sync.Pool{
		New: func() any {
			b := make([]byte, 0, 1024)
			return &b
		},
	}
	// Network-change tracking for automatic cache invalidation.
	dpiEvasionNetMu           sync.Mutex
	dpiEvasionLastLocalIP     netip.Addr
	dpiEvasionLastIface       string
	dpiEvasionLastNetType     string
	dpiEvasionNetEpoch        atomic.Uint64
	dpiEvasionConnSeq         atomic.Uint64
	dpiEvasionLastNetChangeMs atomic.Int64
	dpiEvasionLastHighRTTMs   atomic.Int64
	dpiEvasionIfaceCacheMu    sync.Mutex
	dpiEvasionIfaceCache      = make(map[string]string)
	dpiEvasionIfaceCacheAt    time.Time
	// Sticky IP latency & health cache for dns-redirect.
	dpiEvasionIPCacheMu sync.Mutex
	dpiEvasionIPStats   = make(map[string]*ipLatencyEntry)
	dpiEvasionPinnedIP  = make(map[string]netip.Addr)
	// Per-destination connection churn tracker.
	dpiEvasionChurnMu    sync.Mutex
	dpiEvasionChurnTable = make(map[string]*churnEntry)
	// Log level toggle (error/warn/info/debug).
	dpiEvasionLogLevelVal atomic.Int32
	dpiEvasionLogInitOnce sync.Once
	dpiEvasionDiagWriter  atomic.Pointer[io.Writer]
	// Bounded keyed adaptive settle_ms reduction state per (iface, netType, drop).
	dpiEvasionSettleMu    sync.Mutex
	dpiEvasionSettleTable = make(map[settleKey]*settleState)
	// Atomic sticky target rotation cache & singleflight coalescing.
	dpiEvasionStickyTargets = make(map[string]*stickyTargetEntry)
	dpiEvasionRotateMu      sync.Mutex
	dpiEvasionRotateFlights = make(map[string]*dpiEvasionRotateFlight)
	// Zero-allocation storm logging counters.
	dpiEvasionStormSuppressed    atomic.Int64
	dpiEvasionStormLastSummaryNs atomic.Int64
	// Optional override for persisted TTL profile path (used by tests).
	dpiEvasionTTLProfilePathOverride atomic.Value
)

const (
	dpiLogError int32 = iota
	dpiLogWarn
	dpiLogInfo
	dpiLogDebug
)

type ipLatencyEntry struct {
	rttMs     int64
	swapMs    int64
	firstRxMs int64
	fails     int
	lastOk    time.Time
	lastUsed  time.Time
}

type churnEntry struct {
	windowStart time.Time
	count       int
	totalDurMs  int64
	totalRx     int64
	totalTx     int64
	lastReason  string
	lastWarnAt  time.Time
}

const dpiEvasionSettleKeysMax = 64

type settleKey struct {
	iface   string
	netType string
	drop    string
}

type settleState struct {
	streak   int64
	reduceMs int64
}

type dpiEvasionDnsCacheEntry struct {
	addrs     []netip.Addr
	err       error
	expiresAt time.Time
}

type dpiEvasionDnsFlight struct {
	done  chan struct{}
	addrs []netip.Addr
	err   error
}

func clampDuration(d, minD, maxD time.Duration) time.Duration {
	if d < minD {
		return minD
	}
	if d > maxD {
		return maxD
	}
	return d
}

func expBackoffStep(cur, maxD time.Duration) time.Duration {
	if cur <= 0 {
		return maxD
	}
	next := cur * 2
	if next > maxD {
		return maxD
	}
	return next
}

func cappedWait(step, remaining time.Duration) time.Duration {
	if remaining <= 0 {
		return 0
	}
	if step > remaining {
		return remaining
	}
	return step
}

func isOutqnsdUnsupportedErr(err error) bool {
	return errors.Is(err, unix.EACCES) || errors.Is(err, unix.EPERM) || errors.Is(err, unix.ENOTTY)
}

// rttFromTCPInfo extracts RTT (+ variance) from TCP_INFO when a positive sample exists.
func rttFromTCPInfo(info *unix.TCPInfo) (time.Duration, bool) {
	if info == nil || info.Rtt == 0 {
		return 0, false
	}
	return time.Duration(info.Rtt+info.Rttvar) * time.Microsecond, true
}

// rttPollInterval scales poll sleep from RTT, clamped to [20ms, 100ms].
// Returns fallback when RTT is unavailable (<= 0).
func rttPollInterval(rtt, fallback time.Duration) time.Duration {
	if rtt <= 0 {
		return fallback
	}
	return clampDuration(rtt/4, dpiEvasionPollMin, dpiEvasionPollMax)
}

// rttHopWait computes clamp(3*RTT + 100ms, 400ms, 2500ms).
// Returns hopWait when RTT is unavailable (<= 0).
func rttHopWait(rtt time.Duration) time.Duration {
	if rtt <= 0 {
		return hopWait
	}
	return clampDuration(3*rtt+100*time.Millisecond, hopWaitMin, hopWaitMax)
}

// rttPollBackoffCap returns an RTT-derived poll backoff cap clamped to [1ms, 16ms].
// Wait loops always begin sleeping at <= 1ms and double up to this cap.
func rttPollBackoffCap(rtt time.Duration) time.Duration {
	if rtt <= 0 {
		return dpiEvasionPollMaxBackoff
	}
	return clampDuration(rtt/4, dpiEvasionPollInterval, dpiEvasionPollMaxBackoff)
}

func currentSettleKey(drop string) settleKey {
	_, iface, netType := currentNetContext()
	if drop == "" {
		drop = "ttl"
	}
	return settleKey{iface: iface, netType: netType, drop: drop}
}

func settleReduceMsForKey(key settleKey) int64 {
	dpiEvasionSettleMu.Lock()
	defer dpiEvasionSettleMu.Unlock()
	if st, ok := dpiEvasionSettleTable[key]; ok {
		return st.reduceMs
	}
	return 0
}

// rttSettleFloorForKey returns the RTT-relative lower bound for adaptive settle
// reduction so cellular/high-RTT paths never collapse to 10ms while decoy bytes
// may still be leaving the send queue or traversing early hops.
func rttSettleFloorForKeyWithTuning(rtt time.Duration, key settleKey, tuning dpiEvasionTuning) time.Duration {
	minFloor := clampDpiEvasionTuning(tuning).settleFloor
	if rtt <= 0 {
		return minFloor
	}
	floor := rtt / 8
	if key.netType == "cellular" || rtt >= dpiEvasionHighRTTThresh {
		floor = rtt / 6
	}
	return clampDuration(floor, minFloor, dpiEvasionSettleMax)
}

func rttSettleFloorForKey(rtt time.Duration, key settleKey) time.Duration {
	return rttSettleFloorForKeyWithTuning(rtt, key, defaultDpiEvasionTuning())
}

// rttSettleDurationForKeyWithTuning clamps decoy settle time to [floor, dpiEvasionSettleMax]
// and applies the adaptive reduction learned for key only.
func rttSettleDurationForKeyWithTuning(rtt time.Duration, key settleKey, tuning dpiEvasionTuning) time.Duration {
	ct := clampDpiEvasionTuning(tuning)
	if rtt <= 0 {
		return ct.settleFloor
	}
	floor := rttSettleFloorForKeyWithTuning(rtt, key, ct)
	base := rtt * time.Duration(ct.settleRttPct) / 100
	if reduceMs := settleReduceMsForKey(key); reduceMs > 0 {
		base -= time.Duration(reduceMs) * time.Millisecond
	}
	return clampDuration(base, floor, dpiEvasionSettleMax)
}

// rttSettleDurationForKey clamps decoy settle time to [rttSettleFloorForKey, dpiEvasionSettleMax]
// and applies the adaptive reduction learned for key only.
func rttSettleDurationForKey(rtt time.Duration, key settleKey) time.Duration {
	return rttSettleDurationForKeyWithTuning(rtt, key, defaultDpiEvasionTuning())
}

// rttSettleDuration clamps decoy settle time to [dpiEvasionSettleMin, dpiEvasionSettleMax]
// and applies the adaptive reduction learned for the current (iface, netType, ttl) key.
// Returns dpiEvasionSettleMin when RTT is unavailable (<= 0).
func rttSettleDuration(rtt time.Duration) time.Duration {
	return rttSettleDurationForKey(rtt, currentSettleKey("ttl"))
}

func recordSettleSuccessForKey(key settleKey) {
	dpiEvasionSettleMu.Lock()
	defer dpiEvasionSettleMu.Unlock()
	st, ok := dpiEvasionSettleTable[key]
	if !ok {
		if len(dpiEvasionSettleTable) >= dpiEvasionSettleKeysMax {
			clear(dpiEvasionSettleTable)
		}
		st = &settleState{}
		dpiEvasionSettleTable[key] = st
	}
	st.streak++
	if st.streak < dpiEvasionSettleStableAfter {
		return
	}
	next := st.reduceMs + dpiEvasionSettleStepMs
	if next > dpiEvasionSettleMaxReduceMs {
		next = dpiEvasionSettleMaxReduceMs
	}
	st.reduceMs = next
}

func resetAdaptiveSettleForKey(key settleKey) {
	dpiEvasionSettleMu.Lock()
	defer dpiEvasionSettleMu.Unlock()
	if st, ok := dpiEvasionSettleTable[key]; ok {
		st.streak = 0
		st.reduceMs = 0
	}
}

func recordSettleSuccess() {
	recordSettleSuccessForKey(currentSettleKey("ttl"))
}

func resetAdaptiveSettle() {
	resetAdaptiveSettleForKey(currentSettleKey("ttl"))
}

// rttSettleDurationForDropWithTuning keeps fast settle timing on ttl while giving ipopt/md5
// a safer window so middleboxes and socket-option restores do not race.
func rttSettleDurationForDropWithTuning(rtt time.Duration, drop string, tuning dpiEvasionTuning) (time.Duration, time.Duration) {
	if drop == "ipopt" || drop == "md5" {
		if rtt <= 0 {
			return dpiEvasionSettleIPOptMin, dpiEvasionSettleIPOptMax
		}
		return clampDuration(rtt/2, dpiEvasionSettleIPOptMin, dpiEvasionSettleIPOptMax), dpiEvasionSettleIPOptMax
	}
	return rttSettleDurationForKeyWithTuning(rtt, currentSettleKey(drop), tuning), dpiEvasionSettleMax
}

func rttSettleDurationForDrop(rtt time.Duration, drop string) (time.Duration, time.Duration) {
	return rttSettleDurationForDropWithTuning(rtt, drop, defaultDpiEvasionTuning())
}

type dpiEvasionLogBucket struct {
	count      int
	suppressed int
	last       time.Time
	sumStart   time.Time
	sumCount   int
	sumMs      int64
}

func currentDpiLogLevel() int32 {
	dpiEvasionLogInitOnce.Do(func() {
		lvl := dpiLogWarn
		switch strings.ToLower(strings.TrimSpace(os.Getenv(dpiEvasionLogLevelEnvVar))) {
		case "error", "err", "fatal":
			lvl = dpiLogError
		case "warn", "warning", "":
			lvl = dpiLogWarn
		case "info":
			lvl = dpiLogInfo
		case "debug", "trace":
			lvl = dpiLogDebug
		}
		dpiEvasionLogLevelVal.Store(lvl)
	})
	return dpiEvasionLogLevelVal.Load()
}

func dpiLogLevelName(lvl int32) string {
	switch lvl {
	case dpiLogError:
		return "ERROR"
	case dpiLogWarn:
		return "WARN"
	case dpiLogDebug:
		return "DEBUG"
	default:
		return "INFO"
	}
}

func isAnomalyBucket(bucket string) bool {
	switch bucket {
	case "net-reset", "fallback-drop", "ssl-fail", "reconnect", "churn", "strict-close", "invalid-spec":
		return true
	default:
		return false
	}
}

func bucketDefaultLevel(bucket string) int32 {
	switch bucket {
	case "invalid-spec", "strict-close", "close-decoy":
		return dpiLogError
	case "fallback-drop", "fallback-plain", "no-answer", "net-reset", "ssl-fail", "churn", "dns-redirect-fail", "dns-redirect-storm", "settle-cap", "fallback-decoy", "unrelated-target", "eof-step", "eof-reset", "hops-outlier":
		return dpiLogWarn
	case "wrap-decoy", "fire-decoy", "sh-classify", "swap-timing", "wrap-step":
		return dpiLogDebug
	default:
		return dpiLogInfo
	}
}

func currentNetContext() (epoch uint64, iface string, netType string) {
	epoch = dpiEvasionNetEpoch.Load()
	dpiEvasionNetMu.Lock()
	iface = dpiEvasionLastIface
	netType = dpiEvasionLastNetType
	dpiEvasionNetMu.Unlock()
	if iface == "" {
		if envIface := strings.TrimSpace(os.Getenv(dpiEvasionNetIfaceEnvVar)); envIface != "" {
			iface = envIface
		}
	}
	if netType == "" {
		if envType := strings.TrimSpace(os.Getenv(dpiEvasionNetTypeEnvVar)); envType != "" {
			netType = strings.ToLower(envType)
		} else if iface != "" {
			netType = classifyNetType(iface)
		}
	}
	return epoch, iface, netType
}

func classifyNetType(iface string) string {
	lower := strings.ToLower(iface)
	switch {
	case strings.HasPrefix(lower, "wlan"), strings.HasPrefix(lower, "wifi"), strings.HasPrefix(lower, "ap"):
		return "wifi"
	case strings.HasPrefix(lower, "rmnet"), strings.HasPrefix(lower, "ccmni"), strings.HasPrefix(lower, "pdp"), strings.HasPrefix(lower, "wwan"), strings.HasPrefix(lower, "clat"):
		return "cellular"
	case strings.HasPrefix(lower, "eth"), strings.HasPrefix(lower, "en"):
		return "ethernet"
	case strings.HasPrefix(lower, "tun"), strings.HasPrefix(lower, "tap"), strings.HasPrefix(lower, "wg"):
		return "vpn"
	case lower == "lo":
		return "loopback"
	default:
		return "unknown"
	}
}

func logDpiEvasionEvent(lvl int32, comp string, cid uint64, iface, ip, path string, ttl int, ms int64, res, extra string) {
	if lvl > currentDpiLogLevel() {
		return
	}
	epoch := dpiEvasionNetEpoch.Load()
	if iface == "" {
		_, iface, _ = currentNetContext()
	}
	if iface == "" {
		iface = "-"
	}
	if ip == "" {
		ip = "-"
	}
	if path == "" {
		path = "-"
	}
	if res == "" {
		res = "-"
	}
	if extra != "" {
		fmt.Fprintf(os.Stderr, "[DpiEvasion] lvl=%s comp=%s epoch=%d cid=%d iface=%s ip=%s path=%s ttl=%d ms=%d res=%s %s\n",
			dpiLogLevelName(lvl), comp, epoch, cid, iface, ip, path, ttl, ms, res, extra)
		return
	}
	fmt.Fprintf(os.Stderr, "[DpiEvasion] lvl=%s comp=%s epoch=%d cid=%d iface=%s ip=%s path=%s ttl=%d ms=%d res=%s\n",
		dpiLogLevelName(lvl), comp, epoch, cid, iface, ip, path, ttl, ms, res)
}

func logDpiEvasionThrottled(bucket, format string, args ...any) {
	lvl := bucketDefaultLevel(bucket)
	if lvl > currentDpiLogLevel() {
		return
	}
	now := time.Now()
	dpiEvasionLogMu.Lock()
	st, ok := dpiEvasionLogState[bucket]
	if !ok {
		st = &dpiEvasionLogBucket{sumStart: now}
		dpiEvasionLogState[bucket] = st
	}
	st.count++
	if st.count > 5 && now.Sub(st.last) < dpiEvasionSummaryWindow {
		st.suppressed++
		dpiEvasionLogMu.Unlock()
		return
	}
	suppressed := st.suppressed
	st.suppressed = 0
	st.last = now
	st.sumStart = now
	dpiEvasionLogMu.Unlock()

	epoch, iface, _ := currentNetContext()
	if iface == "" {
		iface = "-"
	}
	msg := fmt.Sprintf(format, args...)
	if suppressed > 0 {
		fmt.Fprintf(os.Stderr, "[DpiEvasion] lvl=%s comp=%s epoch=%d %s count=%d suppressed=%d iface=%s\n",
			dpiLogLevelName(lvl), bucket, epoch, msg, suppressed+1, suppressed, iface)
		return
	}
	fmt.Fprintf(os.Stderr, "[DpiEvasion] lvl=%s comp=%s epoch=%d iface=%s %s\n",
		dpiLogLevelName(lvl), bucket, epoch, iface, msg)
}

func shouldLogHostWindow(bucket, host, reason string) bool {
	if host == "" {
		host = "-"
	}
	key := bucket + "|" + host + "|" + reason
	now := time.Now()
	dpiEvasionBypassLogMu.Lock()
	defer dpiEvasionBypassLogMu.Unlock()
	if len(dpiEvasionBypassLog) >= 128 {
		for k, ts := range dpiEvasionBypassLog {
			if now.Sub(ts) >= dpiEvasionSummaryWindow {
				delete(dpiEvasionBypassLog, k)
			}
		}
		if len(dpiEvasionBypassLog) >= 128 {
			clear(dpiEvasionBypassLog)
		}
	}
	if last, ok := dpiEvasionBypassLog[key]; ok && now.Sub(last) < dpiEvasionSummaryWindow {
		return false
	}
	dpiEvasionBypassLog[key] = now
	return true
}

func logDpiEvasionDiag(comp, format string, args ...any) {
	if currentDpiLogLevel() < dpiLogDebug {
		return
	}
	epoch, iface, _ := currentNetContext()
	if iface == "" {
		iface = "-"
	}
	msg := fmt.Sprintf(format, args...)
	var out io.Writer = os.Stderr
	if w := dpiEvasionDiagWriter.Load(); w != nil && *w != nil {
		out = *w
	}
	fmt.Fprintf(out, "[DpiEvasion] lvl=%s comp=%s epoch=%d iface=%s %s\n",
		dpiLogLevelName(dpiLogDebug), comp, epoch, iface, msg)
}

func loadDpiEvasionConfig(spec string) *dpiEvasionConfig {
	raw := strings.TrimSpace(spec)
	if raw == "" || strings.EqualFold(raw, "off") {
		return nil
	}
	dpiEvasionSpecMu.RLock()
	if cfg, ok := dpiEvasionSpecCache[raw]; ok {
		dpiEvasionSpecMu.RUnlock()
		return cfg
	}
	dpiEvasionSpecMu.RUnlock()

	cfg, err := parseDpiEvasionSpec(raw)
	if err != nil {
		logDpiEvasionThrottled("invalid-spec", "invalid spec=%q: %v", raw, err)
		return nil
	}
	dpiEvasionSpecMu.Lock()
	if len(dpiEvasionSpecCache) >= 64 {
		clear(dpiEvasionSpecCache)
	}
	dpiEvasionSpecCache[raw] = cfg
	dpiEvasionSpecMu.Unlock()
	if cfg != nil {
		logDpiEvasionThrottled("loaded-spec", "loaded mode=%s method=%s sni=%s ttl=%d drop=%s strict=%t dns_redirect=%t",
			cfg.mode, cfg.method, cfg.sni, cfg.ttl, cfg.drop, cfg.strict, cfg.dnsRedirect)
	}
	return cfg
}

// parseDpiEvasionSpec parses semicolon-separated key=value pairs or dot-syntax:
//   - "mode=decoy_sni;sni=chatgpt.com;ttl=10"
//   - "mode=decoy_sni;sni=chatgpt.com;ttl=10;method=hello;drop=ttl"
//   - "mode=oob;spec=0,0"
//   - "mode=ttl;spec=10"
//   - "dns.auto.chatgpt.com" / "swap.17.chatgpt.com" / "oob.0,0" / "ttl.1,10"
func parseDpiEvasionSpec(raw string) (*dpiEvasionConfig, error) {
	trimmed := strings.TrimSpace(raw)
	if trimmed == "" || strings.EqualFold(trimmed, "off") {
		return nil, nil
	}
	if !strings.Contains(trimmed, "=") {
		lower := strings.ToLower(trimmed)
		if strings.HasPrefix(lower, "oob.") {
			steps, err := parseDpiEvasionSteps(trimmed[4:], 0)
			if err != nil {
				return nil, fmt.Errorf("invalid oob spec %q: %w", trimmed, err)
			}
			return &dpiEvasionConfig{mode: dpiEvasionTcpOob, steps: steps, tuning: defaultDpiEvasionTuning()}, nil
		}
		if strings.HasPrefix(lower, "ttl.") {
			steps, err := parseDpiEvasionSteps(trimmed[4:], 1)
			if err != nil {
				return nil, fmt.Errorf("invalid ttl spec %q: %w", trimmed, err)
			}
			return &dpiEvasionConfig{mode: dpiEvasionTtl, steps: steps, tuning: defaultDpiEvasionTuning()}, nil
		}
		parsed, err := parseUpstreamDecoySpec(trimmed, dpiEvasionDefaultTtl)
		if err != nil {
			return nil, err
		}
		return &dpiEvasionConfig{
			mode:        dpiEvasionDecoySni,
			sni:         parsed.sni,
			autoSni:     parsed.autoSni,
			ttl:         parsed.ttl,
			method:      parsed.method,
			drop:        parsed.drop,
			raw:         parsed.raw,
			fresh:       parsed.fresh,
			dnsRedirect: parsed.dnsRedirect,
			strict:      parsed.strict,
			tuning:      defaultDpiEvasionTuning(),
		}, nil
	}
	// Support dot-syntax head with optional semicolon-separated tuning overrides
	// (e.g. "dns.auto.chatgpt.com;settle_floor_ms=15;prewarm_idle_s=8").
	if head, tail, hasSemi := strings.Cut(trimmed, ";"); hasSemi && !strings.Contains(head, "=") {
		head = strings.TrimSpace(head)
		tuningKV := make(map[string]string)
		for _, part := range strings.Split(tail, ";") {
			part = strings.TrimSpace(part)
			if part == "" {
				continue
			}
			k, v, ok := strings.Cut(part, "=")
			if !ok {
				continue
			}
			tuningKV[strings.ToLower(strings.TrimSpace(k))] = strings.TrimSpace(v)
		}
		tuning := applyDpiEvasionTuningKV(defaultDpiEvasionTuning(), tuningKV)
		lower := strings.ToLower(head)
		if strings.HasPrefix(lower, "oob.") {
			steps, err := parseDpiEvasionSteps(head[4:], 0)
			if err != nil {
				return nil, fmt.Errorf("invalid oob spec %q: %w", head, err)
			}
			return &dpiEvasionConfig{mode: dpiEvasionTcpOob, steps: steps, tuning: tuning}, nil
		}
		if strings.HasPrefix(lower, "ttl.") {
			steps, err := parseDpiEvasionSteps(head[4:], 1)
			if err != nil {
				return nil, fmt.Errorf("invalid ttl spec %q: %w", head, err)
			}
			return &dpiEvasionConfig{mode: dpiEvasionTtl, steps: steps, tuning: tuning}, nil
		}
		parsed, err := parseUpstreamDecoySpec(head, dpiEvasionDefaultTtl)
		if err != nil {
			return nil, err
		}
		return &dpiEvasionConfig{
			mode:        dpiEvasionDecoySni,
			sni:         parsed.sni,
			autoSni:     parsed.autoSni,
			ttl:         parsed.ttl,
			method:      parsed.method,
			drop:        parsed.drop,
			raw:         parsed.raw,
			fresh:       parsed.fresh,
			dnsRedirect: parsed.dnsRedirect,
			strict:      parsed.strict,
			tuning:      tuning,
		}, nil
	}
	kv := make(map[string]string)
	for _, part := range strings.Split(trimmed, ";") {
		part = strings.TrimSpace(part)
		if part == "" {
			continue
		}
		k, v, ok := strings.Cut(part, "=")
		if !ok {
			return nil, fmt.Errorf("expected key=value token, got %q", part)
		}
		kv[strings.ToLower(strings.TrimSpace(k))] = strings.TrimSpace(v)
	}
	tuning := applyDpiEvasionTuningKV(defaultDpiEvasionTuning(), kv)

	modeStr := strings.ToLower(kv["mode"])
	if modeStr == "" || modeStr == "off" {
		return nil, nil
	}
	strict := kv["strict"] == "1" || strings.EqualFold(kv["strict"], "true")
	dnsFlag := kv["dns"] == "1" || strings.EqualFold(kv["dns"], "true")

	switch modeStr {
	case "decoy_sni", "decoy":
		ttl := dpiEvasionDefaultTtl
		explicitTtl := false
		if rawTtl := kv["ttl"]; rawTtl != "" && !strings.EqualFold(rawTtl, "auto") {
			parsedTtl, err := strconv.Atoi(rawTtl)
			if err != nil || parsedTtl < 1 || parsedTtl > 255 {
				return nil, fmt.Errorf("invalid ttl value %q (want 1..255)", rawTtl)
			}
			ttl = parsedTtl
			explicitTtl = true
		}
		methodOverride := ""
		if m := strings.ToLower(kv["method"]); isDecoyMethodWord(m) {
			methodOverride = normalizeDecoyMethod(m)
		}
		sniSpec := kv["sni"]
		if methodOverride == "hex" && sniSpec != "" && !strings.HasPrefix(strings.ToLower(sniSpec), "hex.") {
			sniSpec = "hex." + sniSpec
		}
		parsed, err := parseUpstreamDecoySpec(sniSpec, ttl)
		if err != nil {
			return nil, err
		}
		finalTtl := parsed.ttl
		if explicitTtl && parsed.drop != "ttl" {
			finalTtl = ttl
		}
		method := parsed.method
		if methodOverride != "" {
			method = methodOverride
		}
		drop := parsed.drop
		if d := strings.ToLower(kv["drop"]); d == "auto" || d == "ttl" || d == "ipopt" || d == "md5" {
			drop = d
		}
		if method == "embed" && drop != "auto" && drop != "ttl" {
			return nil, fmt.Errorf("embed only supports auto or ttl drop mode, got %q", drop)
		}
		return &dpiEvasionConfig{
			mode:        dpiEvasionDecoySni,
			sni:         parsed.sni,
			autoSni:     parsed.autoSni,
			ttl:         finalTtl,
			method:      method,
			drop:        drop,
			raw:         parsed.raw,
			fresh:       parsed.fresh,
			dnsRedirect: parsed.dnsRedirect || dnsFlag,
			strict:      strict || parsed.strict,
			tuning:      tuning,
		}, nil

	case "oob", "tcp_oob":
		spec := kv["spec"]
		if spec == "" {
			spec = "0"
		}
		steps, err := parseDpiEvasionSteps(spec, 0)
		if err != nil {
			return nil, fmt.Errorf("invalid oob spec %q: %w", spec, err)
		}
		return &dpiEvasionConfig{
			mode:   dpiEvasionTcpOob,
			steps:  steps,
			strict: strict,
			tuning: tuning,
		}, nil

	case "ttl", "ttl_desync":
		spec := kv["spec"]
		if spec == "" {
			spec = strconv.Itoa(dpiEvasionDefaultTtl)
		}
		steps, err := parseDpiEvasionSteps(spec, 1)
		if err != nil {
			return nil, fmt.Errorf("invalid ttl spec %q: %w", spec, err)
		}
		return &dpiEvasionConfig{
			mode:   dpiEvasionTtl,
			steps:  steps,
			strict: strict,
			tuning: tuning,
		}, nil

	default:
		return nil, fmt.Errorf("unsupported dial desync mode %q", modeStr)
	}
}

func parseDpiEvasionSteps(list string, minVal int) ([]dpiEvasionStep, error) {
	if list == "" {
		return nil, errors.New("empty step list")
	}
	parts := strings.Split(list, ",")
	steps := make([]dpiEvasionStep, 0, len(parts))
	for _, p := range parts {
		p = strings.TrimSpace(p)
		if p == dpiEvasionPassthrough {
			steps = append(steps, dpiEvasionStep{passthrough: true})
			continue
		}
		n, err := strconv.Atoi(p)
		if err != nil || n < minVal || n > 255 {
			return nil, fmt.Errorf("value %q out of range [%d..255]", p, minVal)
		}
		steps = append(steps, dpiEvasionStep{value: byte(n)})
	}
	return steps, nil
}

// unwrapSyscallConn extracts the underlying syscall.Conn even when net.Conn is wrapped
// by sing-box / sing helpers (Upstream(), NetConn(), or RawConn()).
func unwrapSyscallConn(conn net.Conn) syscall.Conn {
	cur := any(conn)
	for depth := 0; depth < 8 && cur != nil; depth++ {
		if sc, ok := cur.(syscall.Conn); ok {
			return sc
		}
		switch w := cur.(type) {
		case interface{ RawConn() net.Conn }:
			cur = w.RawConn()
		case interface{ NetConn() net.Conn }:
			cur = w.NetConn()
		case interface{ Upstream() any }:
			cur = w.Upstream()
		default:
			return nil
		}
	}
	return nil
}

func isTcpRemoteAddr(addr net.Addr) (isTCP bool, ipv6 bool) {
	if addr == nil {
		return false, false
	}
	switch a := addr.(type) {
	case *net.TCPAddr:
		return true, a.IP != nil && a.IP.To4() == nil
	case *net.UDPAddr, *net.IPAddr:
		return false, false
	default:
		network := strings.ToLower(addr.Network())
		if !strings.HasPrefix(network, "tcp") {
			return false, false
		}
		host, _, err := net.SplitHostPort(addr.String())
		if err != nil {
			host = addr.String()
		}
		ip := net.ParseIP(host)
		return true, ip != nil && ip.To4() == nil
	}
}

var dpiEvasionLocalPrefixes = []netip.Prefix{
	netip.MustParsePrefix("10.0.0.0/8"),
	netip.MustParsePrefix("172.16.0.0/12"),
	netip.MustParsePrefix("192.168.0.0/16"),
	netip.MustParsePrefix("127.0.0.0/8"),
	netip.MustParsePrefix("169.254.0.0/16"),
	netip.MustParsePrefix("::1/128"),
	netip.MustParsePrefix("fc00::/7"),
	netip.MustParsePrefix("fe80::/10"),
}

// isLocalOrNonGlobalIP returns true for private, loopback, link-local, multicast, or unspecified IPs
// that must never undergo dns-redirect or decoy_sni manipulation (e.g. local router admin panels).
func isLocalOrNonGlobalIP(ip netip.Addr) bool {
	if !ip.IsValid() {
		return false
	}
	ip = ip.Unmap()
	if ip.IsPrivate() || ip.IsLoopback() || ip.IsLinkLocalUnicast() || ip.IsLinkLocalMulticast() || ip.IsMulticast() || ip.IsUnspecified() {
		return true
	}
	for _, p := range dpiEvasionLocalPrefixes {
		if p.Contains(ip) {
			return true
		}
	}
	return false
}

// shouldSkipDpiEvasionAddr returns true when addr targets a private/local/loopback/link-local/multicast IP,
// or plaintext HTTP port 80 when skipPort80 is true.
func shouldSkipDpiEvasionAddr(addr string, skipPort80 bool) bool {
	if addr == "" {
		return false
	}
	host, port, err := net.SplitHostPort(addr)
	if err != nil {
		host = strings.Trim(addr, "[]")
		port = ""
	} else {
		host = strings.Trim(host, "[]")
	}
	if skipPort80 && port == "80" {
		return true
	}
	if ip, parseErr := netip.ParseAddr(host); parseErr == nil {
		return isLocalOrNonGlobalIP(ip)
	}
	return false
}

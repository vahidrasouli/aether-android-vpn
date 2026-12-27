//go:build linux

package internet

import (
	"bufio"
	"bytes"
	"context"
	"crypto/rand"
	"crypto/tls"
	"encoding/binary"
	"encoding/hex"
	"encoding/json"
	"errors"
	"expvar"
	"fmt"
	"io"
	"net"
	"net/netip"
	"os"
	"path/filepath"
	"runtime"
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
	// Two-tier post-handshake progress thresholds calibrated from device logs:
	//   - High-water burst (immediate worked()): rx >= 16 KiB AND tx >= 4 KiB.
	//   - Sustained low-traffic/idle WebSocket (b245 Wi-Fi opener evidence:
	//     rx 8.6-11.7 KB, tx 2.8-4.6 KB, dur 1.7-5.3s, zero bad-MAC):
	//     rx >= 6 KiB AND tx >= 2.5 KiB with observed post-confirmation delta
	//     over >= 1s (or after a timer extension).
	// Stalled cellular handshake flights (b237/b243 evidence: rx ~3.3 KB,
	// tx ~2.0 KB then stall) stay strictly below both tiers and still escalate.
	dpiEvasionConfirmedMinRxBytes     = 16384
	dpiEvasionConfirmedMinTxBytes     = 4096
	dpiEvasionConfirmedLowRxBytes     = 6144
	dpiEvasionConfirmedLowTxBytes     = 2560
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
	dpiEvasionPrewarmMaxPerKey  = 1
	dpiEvasionPrewarmMaxKeys    = 32
	dpiEvasionPrewarmIdleTTL    = 5 * time.Second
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

type dpiEvasionConfig struct {
	mode        dpiEvasionMode
	sni         string
	ttl         int
	method      string
	drop        string
	raw         []byte
	fresh       [][2]int
	dnsRedirect bool
	steps       []dpiEvasionStep
	strict      bool
}

type parsedUpstreamDecoy struct {
	sni         string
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
func rttSettleFloorForKey(rtt time.Duration, key settleKey) time.Duration {
	if rtt <= 0 {
		return dpiEvasionSettleMin
	}
	floor := rtt / 8
	if key.netType == "cellular" || rtt >= dpiEvasionHighRTTThresh {
		floor = rtt / 6
	}
	return clampDuration(floor, dpiEvasionSettleMin, dpiEvasionSettleMax)
}

// rttSettleDurationForKey clamps decoy settle time to [rttSettleFloorForKey, dpiEvasionSettleMax]
// and applies the adaptive reduction learned for key only.
func rttSettleDurationForKey(rtt time.Duration, key settleKey) time.Duration {
	if rtt <= 0 {
		return dpiEvasionSettleMin
	}
	floor := rttSettleFloorForKey(rtt, key)
	base := rtt / 4
	if reduceMs := settleReduceMsForKey(key); reduceMs > 0 {
		base -= time.Duration(reduceMs) * time.Millisecond
	}
	return clampDuration(base, floor, dpiEvasionSettleMax)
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

// rttSettleDurationForDrop keeps fast settle timing on ttl while giving ipopt/md5
// a safer window so middleboxes and socket-option restores do not race.
func rttSettleDurationForDrop(rtt time.Duration, drop string) (time.Duration, time.Duration) {
	if drop == "ipopt" || drop == "md5" {
		if rtt <= 0 {
			return dpiEvasionSettleIPOptMin, dpiEvasionSettleIPOptMax
		}
		return clampDuration(rtt/2, dpiEvasionSettleIPOptMin, dpiEvasionSettleIPOptMax), dpiEvasionSettleIPOptMax
	}
	return rttSettleDurationForKey(rtt, currentSettleKey(drop)), dpiEvasionSettleMax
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
	fmt.Fprintf(os.Stderr, "[DpiEvasion] lvl=%s comp=%s epoch=%d iface=%s %s\n",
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
			return &dpiEvasionConfig{mode: dpiEvasionTcpOob, steps: steps}, nil
		}
		if strings.HasPrefix(lower, "ttl.") {
			steps, err := parseDpiEvasionSteps(trimmed[4:], 1)
			if err != nil {
				return nil, fmt.Errorf("invalid ttl spec %q: %w", trimmed, err)
			}
			return &dpiEvasionConfig{mode: dpiEvasionTtl, steps: steps}, nil
		}
		parsed, err := parseUpstreamDecoySpec(trimmed, dpiEvasionDefaultTtl)
		if err != nil {
			return nil, err
		}
		return &dpiEvasionConfig{
			mode:        dpiEvasionDecoySni,
			sni:         parsed.sni,
			ttl:         parsed.ttl,
			method:      parsed.method,
			drop:        parsed.drop,
			raw:         parsed.raw,
			fresh:       parsed.fresh,
			dnsRedirect: parsed.dnsRedirect,
			strict:      parsed.strict,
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
			ttl:         finalTtl,
			method:      method,
			drop:        drop,
			raw:         parsed.raw,
			fresh:       parsed.fresh,
			dnsRedirect: parsed.dnsRedirect || dnsFlag,
			strict:      strict || parsed.strict,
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

func getStickyTargetIP(origHost string, now time.Time) (ip netip.Addr, locked bool, recentFailed netip.Addr) {
	if origHost == "" {
		return netip.Addr{}, false, netip.Addr{}
	}
	dpiEvasionIPCacheMu.Lock()
	defer dpiEvasionIPCacheMu.Unlock()
	e, ok := dpiEvasionStickyTargets[origHost]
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
	if origHost == "" || !resolved.IsValid() {
		return
	}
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
	e, ok := dpiEvasionStickyTargets[origHost]
	if !ok {
		e = &stickyTargetEntry{}
		dpiEvasionStickyTargets[origHost] = e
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

	_, _, recentFailed := getStickyTargetIP(origHost, now)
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
		delete(dpiEvasionPinnedIP, domain)
		dpiEvasionIPCacheMu.Unlock()
		return netip.Addr{}, false
	}
	chosen, ok := pickDpiEvasionAddrForDomain(domain, alt, preferIPv6)
	if ok {
		if domain != "" {
			dpiEvasionIPCacheMu.Lock()
			dpiEvasionPinnedIP[domain] = chosen
			dpiEvasionIPCacheMu.Unlock()
		}
		if origHost != "" {
			setStickyTargetIP(origHost, chosen, failing, now)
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
	if sticky, locked, _ := getStickyTargetIP(origHost, now); locked {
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
	if stickyIP, locked, _ := getStickyTargetIP(origHost, now); locked {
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
		setStickyTargetIP(origHost, chosen, netip.Addr{}, now)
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
			dpiEvasionPinnedIP[domain] = candidates[0]
			dpiEvasionIPCacheMu.Unlock()
		}
		return candidates[0], true
	}

	const failSwitchThreshold = 2
	dpiEvasionIPCacheMu.Lock()
	defer dpiEvasionIPCacheMu.Unlock()

	var pinned netip.Addr
	var pinnedPresent bool
	if domain != "" {
		pinned, pinnedPresent = dpiEvasionPinnedIP[domain]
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
		dpiEvasionPinnedIP[domain] = chosen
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
		sk := sniCacheKey(sni)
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
		if h, ok := dc.sniHints[sniCacheKey(sni)]; ok && now.Before(h.expiresAt) {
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
			// Decoy is the opener: never seed escalation-only frag/frag_tcp as the first strategy on startup.
			if pDrop == "ttl" || (pDrop == "ipopt" && !ipv6) || (pDrop == "md5" && md5OK) {
				e.drop = pDrop
			}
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
	if e.drop == "frag" && !dc.isStruckLocked(e, "frag") {
		chosenDrop = "frag"
	} else if e.drop == "frag_tcp" && !dc.isStruckLocked(e, "frag_tcp") {
		chosenDrop = "frag_tcp"
	} else if !dc.isStruckLocked(e, "ttl") && (e.drop == "" || e.drop == "ttl") {
		chosenDrop = "ttl"
	} else if !ipv6 && !dc.isStruckLocked(e, "ipopt") && !dc.isIPOptInCooldownLocked(e, now) {
		chosenDrop = "ipopt"
	} else if md5OK && !dc.isStruckLocked(e, "md5") {
		chosenDrop = "md5"
	} else {
		// All eligible methods struck: forgive() and restart at ttl.
		dc.forgiveLocked(host)
		chosenDrop = "ttl"
		hops = e.hops
	}
	logDpiEvasionDiag("ttl-pick",
		"host=%s sni=%s drop=%s cfg_ttl=%d measured=%d ceiling=%d cached_ttl=%d eof_fails=%d final_eff_ttl=%d src=%s",
		host, sni, chosenDrop, cfgTtl, hops, ceiling, cachedTTL, e.eofFails, effTtl, ttlSrc)
	return chosenDrop, effTtl, hops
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

// resetDpiEvasionCaches clears ttl, DNS-redirect, prewarm pool, pinned-IP latency, and foreign-address caches.
func resetDpiEvasionCaches() {
	dpiEvasionDropCache.reset()
	dpiEvasionPrewarmPool.clearAll("net_change")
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
	if curDrop == "ttl" && (e.drop == "ipopt" || e.drop == "frag" || e.drop == "frag_tcp" || e.drop == "md5") {
		cur := e.drop
		dc.mu.Unlock()
		return cur, e.ttl, false, false, false
	}
	if curDrop == "ipopt" {
		e.struck["ipopt"] = true
		dc.setIPOptCooldownLocked(e, now)
		if !dc.isStruckLocked(e, "frag") {
			e.drop = "frag"
			dc.mu.Unlock()
			return "frag", e.ttl, true, false, false
		}
		if !dc.isStruckLocked(e, "frag_tcp") {
			e.drop = "frag_tcp"
			dc.mu.Unlock()
			return "frag_tcp", e.ttl, true, false, false
		}
		if md5OK && !dc.isStruckLocked(e, "md5") {
			e.drop = "md5"
			dc.mu.Unlock()
			return "md5", e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "frag" {
		e.struck["frag"] = true
		if !dc.isStruckLocked(e, "frag_tcp") {
			e.drop = "frag_tcp"
			dc.mu.Unlock()
			return "frag_tcp", e.ttl, true, false, false
		}
		if md5OK && !dc.isStruckLocked(e, "md5") {
			e.drop = "md5"
			dc.mu.Unlock()
			return "md5", e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "frag_tcp" {
		e.struck["frag_tcp"] = true
		if md5OK && !dc.isStruckLocked(e, "md5") {
			e.drop = "md5"
			dc.mu.Unlock()
			return "md5", e.ttl, true, false, false
		}
		e.ttlVerified = false
		dc.setPlainFallbackWithTTLLocked(e, now, epoch, "short_confirmed_close", plainFallbackShortTTL)
		dc.mu.Unlock()
		return "plain", e.ttl, true, true, false
	}
	if curDrop == "md5" {
		e.struck["md5"] = true
		if !dc.isStruckLocked(e, "frag") {
			e.drop = "frag"
			dc.mu.Unlock()
			return "frag", e.ttl, true, false, false
		}
		if !dc.isStruckLocked(e, "frag_tcp") {
			e.drop = "frag_tcp"
			dc.mu.Unlock()
			return "frag_tcp", e.ttl, true, false, false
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

type prewarmKey struct {
	netKey string
	host   string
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
	k := prewarmKey{netKey: netKey, host: host}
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
	k := prewarmKey{netKey: netKey, host: host}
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
	k := prewarmKey{netKey: netKey, host: host}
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
	k := prewarmKey{netKey: netKey, host: host}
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
	k := prewarmKey{netKey: netKey, host: host}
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
	epoch, _, _ := currentNetContext()
	netKey := currentCacheNetKey()
	host, _, splitErr := net.SplitHostPort(dialAddr)
	if splitErr != nil {
		host = dialAddr
	}
	if pooled, ok := dpiEvasionPrewarmPool.take(netKey, host, dialAddr, dpiSpec, epoch, time.Now()); ok {
		dpiEvasionPrewarmPool.registerDialer(netKey, host, dialAddr, dpiSpec, epoch, dialFn)
		if dc, ok := pooled.(*decoySniConn); ok {
			dc.fromPrewarm.Store(true)
		}
		// Do NOT auto-refill on pool hit; refill only after worked() on a fresh conn.
		return pooled, nil
	}
	conn, err := dialFn(ctx, dialAddr)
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
		if cfg.drop == "auto" && !ipv6 {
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
		if !cfg.dnsRedirect {
			warnIfUnrelatedDecoyTarget(cfg.sni, targetIP)
		}
		cid := dpiEvasionConnSeq.Add(1)
		effDrop, effTtl, effHops := dpiEvasionDropCache.pickWithHopsForSNI(host, cfg.sni, cfg.drop, cfg.ttl, ipv6)
		logDpiEvasionThrottled("wrap-decoy", "cid=%d ip=%v mode=decoy_sni method=%s sni=%s ttl=%d drop=%s cfg_drop=%s",
			cid, conn.RemoteAddr(), cfg.method, cfg.sni, effTtl, effDrop, cfg.drop)
		return &decoySniConn{
			Conn:          conn,
			sc:            sc,
			raw:           raw,
			ipv6:          ipv6,
			host:          host,
			sni:           cfg.sni,
			ttl:           effTtl,
			cfgTtl:        cfg.ttl,
			cachedHops:    effHops,
			hasFreshPick:  cfg.drop == "auto" && !ipv6,
			method:        cfg.method,
			drop:          effDrop,
			allowFallback: cfg.drop == "auto" && !ipv6,
			rawHex:        cfg.raw,
			fresh:         cfg.fresh,
			strict:        cfg.strict,
			connID:        cid,
			openedAt:      time.Now(),
		}
	case dpiEvasionTcpOob, dpiEvasionTtl:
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
	cfgTtl        int
	method        string
	allowFallback bool
	rawHex        []byte
	fresh         [][2]int
	strict        bool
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
	respMu       sync.Mutex
	respHead     []byte
	verdictTimer atomic.Pointer[time.Timer]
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

func (c *decoySniConn) hasSustainedProgress() bool {
	rx := c.rxBytes.Load()
	tx := c.txBytes.Load()
	if rx >= dpiEvasionConfirmedMinRxBytes && tx >= dpiEvasionConfirmedMinTxBytes {
		return true
	}
	if rx >= dpiEvasionConfirmedLowRxBytes && tx >= dpiEvasionConfirmedLowTxBytes {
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

func (c *decoySniConn) maybeRecordWorked(att *decoyAttempt, reason string) bool {
	if att == nil || c.reached.Load() || c.sawAlert.Load() || !c.hasSustainedProgress() {
		return false
	}
	if !c.workedRecorded.CompareAndSwap(false, true) {
		return false
	}
	c.stopVerdictTimer()
	dpiEvasionDropCache.workedWithReasonSource(att.host, att.drop, att.ttl, reason, c.fromPrewarm.Load())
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

func (c *decoySniConn) recordShortConfirmedClose(att *decoyAttempt, durMs, rx, tx int64) {
	if att == nil {
		return
	}
	if c.sslFailLogged.CompareAndSwap(false, true) {
		resetAdaptiveSettleForKey(currentSettleKey(att.drop))
		dpiEvasionPrewarmPool.onSSLFail(currentCacheNetKey(), att.host)
		logDpiEvasionThrottled("ssl-fail",
			"tcp=%v sni=%s drop=%s ttl=%d rx=%d tx=%d dur_ms=%d %s",
			c.RemoteAddr(), att.sni, att.drop, att.ttl, rx, tx, durMs,
			dpiEvasionDropCache.diagFields(att.host, 0, "short_confirmed_close"))
	}
	if !c.allowFallback || !c.failureRecorded.CompareAndSwap(false, true) {
		return
	}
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
	diag := dpiEvasionDropCache.diagFields(att.host, rttMs, errClass)
	logDpiEvasionThrottled("ssl-fail",
		"net_type=%s conn_id=%d dst_ip=%s real_sni=%s decoy_sni=%s path=%s eff_ttl=%d hops=%d swap_ms=%d settle_ms=%d rx_bytes=%d rst=%t match=%s err_class=%s %s",
		netType, c.connID, att.host, realSni, att.sni, path, att.ttl, att.hops, att.swapMs, att.settleMs, rx, rst, match, errClass, diag)
	if errClass == "eof" && rx == 0 && !rst && c.allowFallback {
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
	} else if c.allowFallback && (errClass == "reset" || errClass == "alert" || errClass == "eof" || errClass == "timeout") {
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
	var info *unix.TCPInfo
	if c.raw != nil && c.closing.Load() == nil {
		if v := readTcpInfo(c.raw); v != nil {
			c.closing.Store(v)
			info = v
		}
	} else {
		info = c.closing.Load()
	}
	c.fastPath.Store(true)
	c.stopVerdictTimer()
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
	}
	if currentDpiLogLevel() >= dpiLogDebug {
		c.emitConnTrace(traceStage, traceErr)
	}
	if !c.openedAt.IsZero() {
		durMs := time.Since(c.openedAt).Milliseconds()
		unhealthy := !c.handshakeConfirmed.Load() || !c.workedRecorded.Load() || c.sslFailLogged.Load() || c.reached.Load()
		if (durMs <= dpiEvasionChurnMaxFailDurMs || unhealthy) && c.RemoteAddr() != nil {
			recordDpiEvasionChurn(c.RemoteAddr().String(), durMs, c.rxBytes.Load(), c.txBytes.Load(), closeReason)
		}
	}
	return c.Conn.Close()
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
	if curDrop == "ipopt" && c.ipv6 {
		return c.fallback(p, "ipopt is IPv4-only")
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
		plan, ok = buildDecoyPlan(p[skip:], c.method, c.sni, c.rawHex, c.fresh)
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

	path, base, hasBase, queued, swapMs, settleMs, settleCapped, err := sendDecoyAndSwapCtx(c.currentWriteDeadline(), c.closed.Load, raw, c.host, plan.real, plan.decoy, curDrop, curTtl, c.ipv6)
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

func sendDecoyAndSwap(raw syscall.RawConn, realPart, decoyPart []byte, drop string, ttl int, ipv6 bool) (path string, base tcpBaseline, hasBase bool, queued bool, err error) {
	path, base, hasBase, queued, _, _, _, err = sendDecoyAndSwapCtx(time.Time{}, nil, raw, "", realPart, decoyPart, drop, ttl, ipv6)
	return
}

func sendDecoyAndSwapCtx(extDeadline time.Time, isClosed func() bool, raw syscall.RawConn, host string, realPart, decoyPart []byte, drop string, ttl int, ipv6 bool) (path string, base tcpBaseline, hasBase bool, queued bool, swapMs int64, settleMs int64, settleCapped bool, err error) {
	if len(realPart) != len(decoyPart) || len(realPart) == 0 {
		return "", base, false, false, 0, 0, false, errors.New("decoy and real payloads must have identical non-zero length")
	}
	tStart := time.Now()
	buf, err := newSharedDecoyBuffer(decoyPart)
	wmemMs := time.Since(tStart).Milliseconds()
	if err != nil {
		return "", base, false, false, 0, 0, false, err
	}
	defer buf.release()
	path = "splice"
	if buf.memfd >= 0 {
		path = "memfd"
	}

	// Batch pre-send socket inspection & setup (TCP_NODELAY, TCP_INFO, and drop-mode sockopt)
	// into a single raw.Control call when the socket send queue is already empty.
	oldNoDelay := -1
	var firstInfoBuf unix.TCPInfo
	var firstInfo *unix.TCPInfo
	var optErr error
	var undo func(int) error
	var needPeerErr bool
	switch drop {
	case "ipopt":
		path += "+ipopt"
		statSentIPOpt.Add(1)
	case "md5":
		path += "+md5"
		statSentMD5.Add(1)
	default:
		path += "+ttl"
		statSentTTL.Add(1)
	}
	if cerr := raw.Control(func(fd uintptr) {
		if v, e := unix.GetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY); e == nil && v == 0 {
			oldNoDelay = 0
			_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 1)
		}
		if readTcpInfoFdInto(int(fd), &firstInfoBuf) {
			firstInfo = &firstInfoBuf
		}
		switch drop {
		case "ipopt":
			optErr = unix.SetsockoptString(int(fd), unix.IPPROTO_IP, unix.IP_OPTIONS, string(ipOptionNops))
			undo = func(fd int) error {
				return unix.SetsockoptString(fd, unix.IPPROTO_IP, unix.IP_OPTIONS, "")
			}
		case "md5":
			sa, gerr := unix.Getpeername(int(fd))
			if gerr != nil {
				needPeerErr = true
				return
			}
			var peerAddr netip.Addr
			switch v := sa.(type) {
			case *unix.SockaddrInet4:
				peerAddr = netip.AddrFrom4(v.Addr)
			case *unix.SockaddrInet6:
				peerAddr = netip.AddrFrom16(v.Addr).Unmap()
			default:
				needPeerErr = true
				return
			}
			optErr = setMD5(int(fd), peerAddr, true)
			undo = func(fd int) error {
				return setMD5(fd, peerAddr, false)
			}
		default:
			level, opt := ttlSockOpt(ipv6)
			oldTtl, gerr := unix.GetsockoptInt(int(fd), level, opt)
			if gerr != nil {
				optErr = fmt.Errorf("read default TTL: %w", gerr)
				return
			}
			if serr := unix.SetsockoptInt(int(fd), level, opt, ttl); serr != nil {
				optErr = fmt.Errorf("set low TTL %d: %w", ttl, serr)
				return
			}
			undo = func(fd int) error {
				return unix.SetsockoptInt(fd, level, opt, oldTtl)
			}
		}
	}); cerr != nil {
		return path, base, hasBase, false, 0, 0, false, cerr
	}

	restoreNoDelayOnly := func() {
		if oldNoDelay != 0 {
			return
		}
		if isClosed != nil && isClosed() {
			return
		}
		_ = raw.Control(func(fd uintptr) {
			_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 0)
		})
	}
	if needPeerErr {
		restoreNoDelayOnly()
		return path, base, hasBase, false, 0, 0, false, errors.New("TCP_MD5SIG: failed to read peer address")
	}
	if optErr != nil {
		restoreNoDelayOnly()
		switch drop {
		case "ipopt":
			return path, base, hasBase, false, 0, 0, false, fmt.Errorf("set IP_OPTIONS: %w", optErr)
		case "md5":
			return path, base, hasBase, false, 0, 0, false, fmt.Errorf("set TCP_MD5SIG: %w", optErr)
		default:
			return path, base, hasBase, false, 0, 0, false, optErr
		}
	}

	var rtt time.Duration
	if firstInfo != nil {
		if sample, ok := rttFromTCPInfo(firstInfo); ok {
			rtt = sample
			if rtt > dpiEvasionHighRTTThresh {
				dpiEvasionLastHighRTTMs.Store(time.Now().UnixMilli())
			}
		}
	}
	settle, settleMax := rttSettleDurationForDrop(rtt, drop)
	settleMs = settle.Milliseconds()
	if settle >= settleMax {
		settleCapped = true
		statSettleCapped.Add(1)
	}
	pollCap := rttPollBackoffCap(rtt)

	var baseInfo *unix.TCPInfo
	if firstInfo != nil && firstInfo.Notsent_bytes == 0 {
		baseInfo = firstInfo
	} else {
		_, _ = waitNotSentEmptyWithPollDeadline(raw, dpiEvasionQueueWait, pollCap, extDeadline, isClosed)
		if derr := waitDeadlineOrCloseErr(extDeadline, isClosed); derr != nil {
			restoreNoDelayOnly()
			return path, base, hasBase, false, 0, 0, false, derr
		}
		var baseInfoBuf unix.TCPInfo
		if readTcpInfoInto(raw, &baseInfoBuf) {
			baseInfo = &baseInfoBuf
		}
	}
	if baseInfo != nil {
		base = tcpBaseline{
			bytesAcked:    baseInfo.Bytes_acked,
			bytesRetrans:  baseInfo.Bytes_retrans,
			totalRetrans:  baseInfo.Total_retrans,
			bytesReceived: baseInfo.Bytes_received,
		}
		hasBase = true
	}

	preMs := time.Since(tStart).Milliseconds()
	tPost := time.Now()
	err = buf.send(raw)
	if err == nil {
		okFlush, flushErr := waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, tPost, extDeadline, isClosed, base, hasBase, len(decoyPart))
		if !okFlush {
			buf.discard = true
			if flushErr != nil {
				err = flushErr
			} else {
				err = fmt.Errorf("decoy buffer did not drain within %v", dpiEvasionQueueWait)
			}
		}
	}
	if err == nil {
		var drainInfo unix.TCPInfo
		if readTcpInfoInto(raw, &drainInfo) && !decoyQueueDrained(&drainInfo, base, hasBase, len(decoyPart)) {
			buf.discard = true
			err = errors.New("decoy bytes still in send queue before mutate")
		}
	}
	if err == nil {
		copy(buf.mem[:len(realPart)], realPart)
	}
	// Restore socket options unless the socket itself is closed (even on write-deadline timeout).
	skipRestore := isClosed != nil && isClosed()
	var rerr error
	if skipRestore {
		statRestoreSkipped.Add(1)
	} else if cerr := raw.Control(func(fd uintptr) {
		var postInfo unix.TCPInfo
		if readTcpInfoFdInto(int(fd), &postInfo) && (postInfo.State == bpfTcpClose || postInfo.State == bpfTcpCloseWait) {
			skipRestore = true
			return
		}
		if undo != nil {
			rerr = undo(int(fd))
		}
		if oldNoDelay == 0 {
			_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 0)
		}
	}); cerr != nil {
		rerr = cerr
	}
	if skipRestore && (isClosed == nil || !isClosed()) {
		statRestoreSkipped.Add(1)
	}
	postMs := time.Since(tPost).Milliseconds()
	swapMs = time.Since(tStart).Milliseconds()
	if host != "" && rtt > 0 && err == nil {
		recordDpiEvasionIPStats(host, rtt.Milliseconds(), swapMs, 0, false)
	}
	logDpiEvasionThrottled("swap-timing", "swap_ms=%d settle_ms=%d settle_capped=%t rtt_ms=%d pre_ms=%d post_ms=%d wmem_ms=%d",
		swapMs, settleMs, settleCapped, rtt.Milliseconds(), preMs, postMs, wmemMs)
	if err == nil && rerr != nil {
		if isBenignRestoreErr(rerr) {
			statRestoreSkipped.Add(1)
		} else {
			err = fmt.Errorf("restore socket option after %s: %w", drop, rerr)
		}
	}
	return path, base, hasBase, true, swapMs, settleMs, settleCapped, err
}

// Bounded buffered channel pool prevents FD/4KB mmap leaks when GC would sweep sync.Pool.
var sharedDecoyMemfdPool = make(chan *sharedDecoyBuffer, dpiEvasionMemfdPoolCap)

type sharedDecoyBuffer struct {
	mem     []byte
	size    int
	memfd   int
	pipe    [2]int
	pooled  bool
	discard bool
}

func newSharedDecoyBuffer(decoy []byte) (*sharedDecoyBuffer, error) {
	if !dpiEvasionNoMemfd.Load() && len(decoy) <= dpiEvasionMemfdPoolSize {
		select {
		case b := <-sharedDecoyMemfdPool:
			if b != nil && b.memfd >= 0 && len(b.mem) == dpiEvasionMemfdPoolSize {
				b.size = len(decoy)
				b.discard = false
				copy(b.mem[:b.size], decoy)
				return b, nil
			}
			if b != nil {
				b.close()
			}
		default:
		}
	}
	b := &sharedDecoyBuffer{memfd: -1, pipe: [2]int{-1, -1}}
	allocSize := len(decoy)
	if !dpiEvasionNoMemfd.Load() {
		if fd, err := dpiEvasionMemfdNew("sb-decoy", unix.MFD_CLOEXEC); err == nil {
			b.memfd = fd
			if len(decoy) <= dpiEvasionMemfdPoolSize {
				allocSize = dpiEvasionMemfdPoolSize
				b.pooled = true
			}
		} else {
			dpiEvasionNoMemfd.Store(true)
			logDpiEvasionThrottled("memfd-fallback", "memfd_create failed (%v), switching to vmsplice/splice", err)
		}
	}
	const rw = unix.PROT_READ | unix.PROT_WRITE
	var err error
	if b.memfd >= 0 {
		if err = unix.Ftruncate(b.memfd, int64(allocSize)); err == nil {
			b.mem, err = unix.Mmap(b.memfd, 0, allocSize, rw, unix.MAP_SHARED)
		}
	} else if b.mem, err = unix.Mmap(-1, 0, allocSize, rw, unix.MAP_SHARED|unix.MAP_ANONYMOUS); err == nil {
		err = unix.Pipe2(b.pipe[:], unix.O_CLOEXEC)
	}
	if err != nil {
		b.close()
		return nil, fmt.Errorf("allocate decoy buffer: %w", err)
	}
	b.size = len(decoy)
	copy(b.mem[:b.size], decoy)
	return b, nil
}

func (b *sharedDecoyBuffer) send(raw syscall.RawConn) error {
	total := b.size
	if total <= 0 {
		total = len(b.mem)
	}
	if b.memfd >= 0 {
		var off int64
		err := writeRawAll(raw, "sendfile", func(fd int) (bool, error) {
			if off >= int64(total) {
				return true, nil
			}
			_, err := unix.Sendfile(fd, b.memfd, &off, total-int(off))
			return false, err
		})
		if err != nil {
			b.discard = true
		}
		return err
	}
	payload := b.mem[:total]
	iov := []unix.Iovec{{Base: unsafe.SliceData(payload)}}
	iov[0].SetLen(total)
	queued, err := unix.Vmsplice(b.pipe[1], iov, 0)
	if err != nil {
		b.discard = true
		return fmt.Errorf("vmsplice: %w", err)
	}
	if queued != total {
		b.discard = true
		return fmt.Errorf("vmsplice queued %d of %d bytes", queued, total)
	}
	left := total
	err = writeRawAll(raw, "splice", func(fd int) (bool, error) {
		if left <= 0 {
			return true, nil
		}
		n, err := unix.Splice(b.pipe[0], nil, fd, nil, left, unix.SPLICE_F_NONBLOCK)
		if err == nil {
			left -= int(n)
		}
		return false, err
	})
	if err != nil {
		b.discard = true
	}
	return err
}

func (b *sharedDecoyBuffer) release() {
	if b == nil {
		return
	}
	if b.pooled && !b.discard && b.memfd >= 0 && len(b.mem) == dpiEvasionMemfdPoolSize {
		b.size = 0
		select {
		case sharedDecoyMemfdPool <- b:
			return
		default:
			// Pool full: close immediately instead of leaking FD/mmap.
		}
	}
	b.close()
}

func (b *sharedDecoyBuffer) close() {
	if b.mem != nil {
		_ = unix.Munmap(b.mem)
		b.mem = nil
	}
	for _, fd := range []int{b.memfd, b.pipe[0], b.pipe[1]} {
		if fd >= 0 {
			_ = unix.Close(fd)
		}
	}
	b.memfd = -1
	b.pipe = [2]int{-1, -1}
	b.size = 0
}

func writeRawAll(raw syscall.RawConn, op string, step func(fd int) (done bool, err error)) error {
	var serr error
	err := raw.Write(func(fd uintptr) bool {
		for {
			done, e := step(int(fd))
			if e == unix.EAGAIN || e == unix.EWOULDBLOCK {
				return false
			}
			if e != nil || done {
				serr = e
				return true
			}
		}
	})
	if err != nil {
		return err
	}
	if serr != nil {
		return fmt.Errorf("%s: %w", op, serr)
	}
	return nil
}

func ttlSockOpt(ipv6 bool) (level, opt int) {
	if ipv6 {
		return unix.IPPROTO_IPV6, unix.IPV6_UNICAST_HOPS
	}
	return unix.IPPROTO_IP, unix.IP_TTL
}

func getSockTtl(raw syscall.RawConn, ipv6 bool) (int, error) {
	level, opt := ttlSockOpt(ipv6)
	var val int
	var err error
	if cerr := raw.Control(func(fd uintptr) {
		val, err = unix.GetsockoptInt(int(fd), level, opt)
	}); cerr != nil {
		return 0, cerr
	}
	return val, err
}

func setSockTtl(raw syscall.RawConn, ipv6 bool, ttl int) error {
	level, opt := ttlSockOpt(ipv6)
	var err error
	if cerr := raw.Control(func(fd uintptr) {
		err = unix.SetsockoptInt(int(fd), level, opt, ttl)
	}); cerr != nil {
		return cerr
	}
	return err
}

func readTcpInfoFdInto(fd int, out *unix.TCPInfo) bool {
	if out == nil || fd < 0 {
		return false
	}
	size := uint32(unsafe.Sizeof(*out))
	_, _, errno := unix.Syscall6(unix.SYS_GETSOCKOPT, uintptr(fd), unix.IPPROTO_TCP, unix.TCP_INFO, uintptr(unsafe.Pointer(out)), uintptr(unsafe.Pointer(&size)), 0)
	return errno == 0
}

func readTcpInfoInto(raw syscall.RawConn, out *unix.TCPInfo) bool {
	if raw == nil || out == nil {
		return false
	}
	ok := false
	_ = raw.Control(func(fd uintptr) {
		ok = readTcpInfoFdInto(int(fd), out)
	})
	return ok
}

func readTcpInfo(raw syscall.RawConn) *unix.TCPInfo {
	var info unix.TCPInfo
	if readTcpInfoInto(raw, &info) {
		return &info
	}
	return nil
}

func waitDeadlineOrCloseErr(extDeadline time.Time, isClosed func() bool) error {
	if isClosed != nil && isClosed() {
		return net.ErrClosed
	}
	if !extDeadline.IsZero() && !time.Now().Before(extDeadline) {
		return os.ErrDeadlineExceeded
	}
	return nil
}

func effectiveWaitDeadline(maxWait time.Duration, extDeadline time.Time) time.Time {
	d := time.Now().Add(maxWait)
	if !extDeadline.IsZero() && extDeadline.Before(d) {
		return extDeadline
	}
	return d
}

func normalizePollCap(pollCap time.Duration) time.Duration {
	if pollCap <= 0 {
		return dpiEvasionPollMaxBackoff
	}
	if pollCap > dpiEvasionPollMaxBackoff {
		return dpiEvasionPollMaxBackoff
	}
	if pollCap < dpiEvasionPollInterval {
		return dpiEvasionPollInterval
	}
	return pollCap
}

func waitNotSentEmpty(raw syscall.RawConn, maxWait time.Duration) bool {
	return waitNotSentEmptyWithPoll(raw, maxWait, dpiEvasionPollMaxBackoff)
}

func waitNotSentEmptyWithPoll(raw syscall.RawConn, maxWait, pollCap time.Duration) bool {
	ok, _ := waitNotSentEmptyWithPollDeadline(raw, maxWait, pollCap, time.Time{}, nil)
	return ok
}

func waitNotSentEmptyWithPollDeadline(raw syscall.RawConn, maxWait, pollCap time.Duration, extDeadline time.Time, isClosed func() bool) (bool, error) {
	deadline := effectiveWaitDeadline(maxWait, extDeadline)
	maxBackoff := normalizePollCap(pollCap)
	backoff := dpiEvasionPollInterval
	var info unix.TCPInfo
	for {
		if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
			return false, err
		}
		if !dpiEvasionNoOutqnsd.Load() {
			unsent := 0
			var ierr error
			if cerr := raw.Control(func(fd uintptr) {
				unsent, ierr = unix.IoctlGetInt(int(fd), unix.SIOCOUTQNSD)
			}); cerr == nil && ierr == nil {
				if unsent == 0 {
					return true, nil
				}
				if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
					return false, err
				}
				remaining := time.Until(deadline)
				if remaining <= 0 {
					return false, waitDeadlineOrCloseErr(extDeadline, isClosed)
				}
				time.Sleep(cappedWait(backoff, remaining))
				backoff = expBackoffStep(backoff, maxBackoff)
				continue
			} else if ierr != nil && isOutqnsdUnsupportedErr(ierr) {
				// Only cache SIOCOUTQNSD fallback on permanent permission/ioctl errors.
				dpiEvasionNoOutqnsd.Store(true)
			}
		}
		if !readTcpInfoInto(raw, &info) {
			return true, nil
		}
		if info.State == bpfTcpClose || info.State == bpfTcpCloseWait {
			return false, nil
		}
		if info.Notsent_bytes == 0 {
			return true, nil
		}
		if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
			return false, err
		}
		remaining := time.Until(deadline)
		if remaining <= 0 {
			return false, waitDeadlineOrCloseErr(extDeadline, isClosed)
		}
		time.Sleep(cappedWait(backoff, remaining))
		backoff = expBackoffStep(backoff, maxBackoff)
	}
}

func waitDecoyFlushed(raw syscall.RawConn, settle time.Duration) bool {
	return waitDecoyFlushedWithPoll(raw, settle, dpiEvasionPollMaxBackoff)
}

func waitDecoyFlushedWithPoll(raw syscall.RawConn, settle, pollCap time.Duration) bool {
	ok, _ := waitDecoyFlushedWithPollDeadline(raw, settle, pollCap, time.Now(), time.Time{}, nil)
	return ok
}

func settleRemaining(settle time.Duration, sentAt time.Time, now time.Time) time.Duration {
	if settle <= 0 {
		return 0
	}
	if sentAt.IsZero() {
		return settle
	}
	rem := settle - now.Sub(sentAt)
	if rem < 0 {
		return 0
	}
	return rem
}

// decoyQueueDrained checks TCP_INFO to confirm decoy bytes have left the kernel
// unsent queue (Notsent_bytes == 0) or have been acknowledged past the baseline.
func decoyQueueDrained(info *unix.TCPInfo, base tcpBaseline, hasBase bool, decoyLen int) bool {
	if info == nil {
		return false
	}
	if info.State == bpfTcpClose || info.State == bpfTcpCloseWait {
		return false
	}
	if info.Notsent_bytes == 0 {
		return true
	}
	if hasBase && decoyLen > 0 && info.Bytes_acked >= base.bytesAcked+uint64(decoyLen) {
		return true
	}
	return false
}

func waitDecoyFlushedWithPollDeadline(raw syscall.RawConn, settle, pollCap time.Duration, sentAt, extDeadline time.Time, isClosed func() bool) (bool, error) {
	return waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, sentAt, extDeadline, isClosed, tcpBaseline{}, false, 0)
}

func waitDecoyFlushedWithBaselineDeadline(raw syscall.RawConn, settle, pollCap time.Duration, sentAt, extDeadline time.Time, isClosed func() bool, base tcpBaseline, hasBase bool, decoyLen int) (bool, error) {
	maxBackoff := normalizePollCap(pollCap)
	var info unix.TCPInfo
	sent, serr := waitNotSentEmptyWithPollDeadline(raw, dpiEvasionQueueWait, maxBackoff, extDeadline, isClosed)
	if serr != nil {
		return false, serr
	}
	if !sent {
		if readTcpInfoInto(raw, &info) && (info.State == bpfTcpClose || info.State == bpfTcpCloseWait) {
			return false, nil
		}
	}
	deadline := effectiveWaitDeadline(dpiEvasionQueueWait, extDeadline)
	backoff := dpiEvasionPollInterval
	for {
		if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
			return false, err
		}
		mem := readWmemAlloc(raw)
		if mem <= 0 {
			break
		}
		if readTcpInfoInto(raw, &info) && (info.State == bpfTcpClose || info.State == bpfTcpCloseWait) {
			return false, nil
		}
		remaining := time.Until(deadline)
		if remaining <= 0 {
			return false, waitDeadlineOrCloseErr(extDeadline, isClosed)
		}
		time.Sleep(cappedWait(backoff, remaining))
		backoff = expBackoffStep(backoff, maxBackoff)
	}
	// Settle window begins when decoy send starts; drain time counts toward settle.
	if rem := settleRemaining(settle, sentAt, time.Now()); rem > 0 {
		if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
			return false, err
		}
		if !extDeadline.IsZero() {
			extRem := time.Until(extDeadline)
			if extRem <= 0 {
				return false, os.ErrDeadlineExceeded
			}
			if rem > extRem {
				time.Sleep(extRem)
				return false, os.ErrDeadlineExceeded
			}
		}
		time.Sleep(rem)
		if err := waitDeadlineOrCloseErr(extDeadline, isClosed); err != nil {
			return false, err
		}
	}
	if readTcpInfoInto(raw, &info) && !decoyQueueDrained(&info, base, hasBase, decoyLen) {
		return false, errors.New("decoy bytes still in send queue before mutate")
	}
	return sent, nil
}

func readWmemAlloc(raw syscall.RawConn) int {
	var m [unix.SK_MEMINFO_VARS]uint32
	size := uint32(unsafe.Sizeof(m))
	v := -1
	_ = raw.Control(func(fd uintptr) {
		_, _, e := unix.Syscall6(unix.SYS_GETSOCKOPT, fd, unix.SOL_SOCKET, unix.SO_MEMINFO, uintptr(unsafe.Pointer(&m[0])), uintptr(unsafe.Pointer(&size)), 0)
		if e == 0 {
			v = int(m[unix.SK_MEMINFO_WMEM_ALLOC])
		}
	})
	return v
}

type decoyPlan struct {
	real, decoy, tail []byte
	how, why          string
}

func buildDecoyPlan(data []byte, method, decoySni string, rawHex []byte, fresh [][2]int) (decoyPlan, bool) {
	start, end, found := findTlsSniSpan(data)
	if !found {
		return decoyPlan{why: "first write is not a complete TLS ClientHello with SNI"}, false
	}
	switch method {
	case "hello":
		p := buildHelloPlan(data, start, end, decoySni)
		return p, len(p.real) > 0
	case "get":
		p := buildRequestPlan(data, "GET", "/", "get", decoySni)
		return p, len(p.real) > 0
	case "post":
		p := buildRequestPlan(data, "POST", "/api", "post", decoySni)
		return p, len(p.real) > 0
	case "hex":
		p := buildHexPlan(data, rawHex, fresh)
		return p, len(p.real) > 0
	default:
		p := buildSwapPlan(data, start, end, decoySni)
		return p, len(p.real) > 0
	}
}

// buildSwapPlan replaces the SNI inside a TLS ClientHello using length-preserving
// extension padding / session-ID shrinking, and splits the trailing bytes into a
// separate TLS record (two cuts matching upstream swapPlan).
func buildSwapPlan(data []byte, start, end int, decoySni string) decoyPlan {
	head, err := buildFakeSniDecoyHead(data, start, end, decoySni)
	if err != nil {
		return decoyPlan{why: "swap: " + err.Error()}
	}
	recEnd := tlsRecordHeaderSize + int(binary.BigEndian.Uint16(data[3:5]))
	if len(data) < recEnd || recEnd < tlsHelloEnd(data) {
		return decoyPlan{why: "swap: ClientHello is not one complete TLS record"}
	}
	cut := end + tlsBytesAfterSni
	last := recEnd - tlsRecordHeaderSize
	var framed []byte
	if cut >= last || cut <= tlsRecordHeaderSize {
		framed = splitTlsRecord(data, (start+end)/2)
	} else {
		framed = splitTlsRecord(data, cut, last)
	}
	if framed == nil {
		return decoyPlan{why: "swap: ClientHello is too short to frame"}
	}
	whole := make([]byte, len(head)+(recEnd-end))
	copy(whole, head)
	copy(whole[len(head):], data[end:recEnd])
	return decoyPlan{real: framed[:recEnd], decoy: whole, tail: framed[recEnd:], how: "swap"}
}

// buildDecoySwapPlan preserves compatibility with existing callers/tests.
func buildDecoySwapPlan(data []byte, decoySni string) (realPart, decoyPart, tailPart []byte, ok bool) {
	p, ok := buildDecoyPlan(data, "swap", decoySni, nil, nil)
	if !ok {
		return nil, nil, nil, false
	}
	return p.real, p.decoy, p.tail, true
}

func buildHelloPlan(data []byte, start, end int, decoySni string) decoyPlan {
	decoy, err := freshDecoyHello(decoySni)
	if err != nil {
		fallback := buildSwapPlan(data, start, end, decoySni)
		fallback.why = appendReason(fallback.why, "hello: failed to generate decoy ClientHello: "+err.Error())
		return fallback
	}
	framed := splitTlsRecord(data, len(decoy))
	if framed == nil {
		fallback := buildSwapPlan(data, start, end, decoySni)
		fallback.why = appendReason(fallback.why, "hello: ClientHello is not longer than decoy")
		return fallback
	}
	return decoyPlan{real: framed[:len(decoy)], decoy: decoy, tail: framed[len(decoy):], how: "hello"}
}

func buildHexPlan(data, raw []byte, fresh [][2]int) decoyPlan {
	if len(raw) <= tlsRecordHeaderSize {
		return decoyPlan{why: "hex: payload too short"}
	}
	framed := splitTlsRecord(data, len(raw))
	if framed == nil {
		return decoyPlan{why: "hex: decoy payload is not shorter than the ClientHello"}
	}
	return decoyPlan{real: framed[:len(raw)], decoy: refreshedBytes(raw, fresh), tail: framed[len(raw):], how: "hex"}
}

func buildRequestPlan(data []byte, verb, path, how, decoySni string) decoyPlan {
	if len(data) <= 1 {
		return decoyPlan{why: how + ": write too short"}
	}
	n := min(len(data)-1, dpiEvasionRequestBytes)
	head := []byte(verb + " " + path + " HTTP/1.1\r\nHost: " + decoySni + "\r\nX-Pad: ")
	d := append(head, bytes.Repeat([]byte("a"), max(0, n-len(head)-4))...)
	d = append(d, "\r\n\r\n"...)[:n]
	return decoyPlan{real: data[:n], decoy: d, tail: data[n:], how: how}
}

func appendReason(existing, add string) string {
	if existing == "" {
		return add
	}
	return add + "; " + existing
}

func tlsHelloEnd(b []byte) int {
	return tlsRecordHeaderSize + tlsHandshakeHeaderSize + (int(b[6])<<16 | int(b[7])<<8 | int(b[8]))
}

func helloExtensionsOffsets(b []byte) (extLenAt, extEnd int) {
	p := tlsSessionIdOffset
	p += 1 + int(b[p])
	p += 2 + int(binary.BigEndian.Uint16(b[p:p+2]))
	p += 1 + int(b[p])
	return p, p + 2 + int(binary.BigEndian.Uint16(b[p:p+2]))
}

func addU16(b []byte, at, delta int) {
	binary.BigEndian.PutUint16(b[at:], uint16(int(binary.BigEndian.Uint16(b[at:]))+delta))
}

func greaseExtensionSeen(b []byte, p, end int) [16]bool {
	var seen [16]bool
	q := p + 2
	limit := min(end, len(b))
	for q+tlsExtensionHeaderSize <= limit {
		t := binary.BigEndian.Uint16(b[q : q+2])
		hi, lo := t>>8, t&0xff
		if hi == lo && (lo&0x0f) == 0x0a {
			seen[lo>>4] = true
		}
		q += tlsExtensionHeaderSize + int(binary.BigEndian.Uint16(b[q+2:q+4]))
	}
	return seen
}

func spareExtensionType(seen [16]bool) (hi, lo byte, ok bool) {
	for i := 0; i < 16; i++ {
		if !seen[i] {
			v := byte(i<<4 | 0x0a)
			return v, v, true
		}
	}
	return 0, 0, false
}

// buildFakeSniDecoyHead preserves exact byte length: a shorter decoy SNI is padded
// with a spare GREASE-style extension, while a longer decoy SNI shrinks the session ID.
func buildFakeSniDecoyHead(hello []byte, start, end int, decoySni string) (decoy []byte, err error) {
	defer func() {
		if recover() != nil {
			decoy, err = nil, errors.New("malformed ClientHello")
		}
	}()
	white := []byte(decoySni)
	shrink := (end - start) - len(white)
	sidLen := int(hello[tlsSessionIdOffset])
	extLenAt, extEnd := helloExtensionsOffsets(hello)
	extAt := start - tlsSniNameOffset
	var spareHi, spareLo byte
	fillerBody := 0
	hasFiller := false
	cut := 0
	if shrink < 0 {
		cut = -shrink
	} else if shrink > 0 {
		cut = max(0, tlsExtensionHeaderSize-shrink)
		seen := greaseExtensionSeen(hello, extLenAt, extEnd)
		var ok bool
		spareHi, spareLo, ok = spareExtensionType(seen)
		if !ok {
			return nil, errors.New("no spare extension type available")
		}
		fillerBody = max(0, shrink-tlsExtensionHeaderSize)
		hasFiller = true
	}
	if cut > sidLen {
		return nil, fmt.Errorf("session ID (%d bytes) too short for decoy SNI (%d bytes)", sidLen, len(white))
	}
	bp := dpiEvasionScratchPool.Get().(*[]byte)
	d := (*bp)[:0]
	defer func() {
		if cap(d) <= 4096 {
			*bp = d[:0]
			dpiEvasionScratchPool.Put(bp)
		}
	}()
	d = append(d, hello[:start]...)
	addU16(d, extLenAt, cut)
	for _, at := range []int{tlsSniExtLenOffset, tlsSniListLenOffset, tlsSniNameLenOffset} {
		addU16(d, extAt+at, -shrink)
	}
	d = append(d, white...)
	if hasFiller {
		d = append(d, spareHi, spareLo, byte(fillerBody>>8), byte(fillerBody))
		for i := 0; i < fillerBody; i++ {
			d = append(d, 0)
		}
	}
	d[tlsSessionIdOffset] = byte(sidLen - cut)
	from := tlsSessionIdOffset + 1 + sidLen - cut
	finalLen := len(d) - cut
	copy(d[from:], d[from+cut:])
	out := make([]byte, finalLen)
	copy(out, d[:finalLen])
	return out, nil
}

const (
	fragMaxSNISegments   = 4
	fragSegmentDelay     = 2 * time.Millisecond
	fragMaxTotalDelay    = 10 * time.Millisecond
	fragTcpSegmentDelay  = 25 * time.Millisecond
	fragTcpMaxTotalDelay = 100 * time.Millisecond
)

// clientHelloSNISpan returns the [start, end) byte offsets of the ClientHello
// SNI hostname (extension 0x0000), or (0, 0, false) if not found.
func clientHelloSNISpan(data []byte) (start, end int, ok bool) {
	if len(data) <= tlsRecordHeaderSize+4 || data[0] != tlsRecordHandshake || data[tlsRecordHeaderSize] != 0x01 {
		return 0, 0, false
	}
	recEnd := tlsRecordHeaderSize + int(binary.BigEndian.Uint16(data[3:5]))
	if recEnd > len(data) {
		return 0, 0, false
	}
	pos := tlsRecordHeaderSize + 4 + 2 + 32 // hs hdr (4) + legacy_version (2) + random (32)
	if pos >= recEnd {
		return 0, 0, false
	}
	sidLen := int(data[pos])
	pos += 1 + sidLen
	if pos+2 > recEnd {
		return 0, 0, false
	}
	csLen := int(binary.BigEndian.Uint16(data[pos : pos+2]))
	pos += 2 + csLen
	if pos+1 > recEnd {
		return 0, 0, false
	}
	cmLen := int(data[pos])
	pos += 1 + cmLen
	if pos+2 > recEnd {
		return 0, 0, false
	}
	extLen := int(binary.BigEndian.Uint16(data[pos : pos+2]))
	pos += 2
	extEnd := pos + extLen
	if extEnd > recEnd {
		extEnd = recEnd
	}
	for pos+4 <= extEnd {
		extType := binary.BigEndian.Uint16(data[pos : pos+2])
		eLen := int(binary.BigEndian.Uint16(data[pos+2 : pos+4]))
		pos += 4
		if pos+eLen > extEnd {
			return 0, 0, false
		}
		if extType == 0 && eLen >= 5 {
			nameType := data[pos+2]
			nameLen := int(binary.BigEndian.Uint16(data[pos+3 : pos+5]))
			nameStart := pos + 5
			if nameType == 0 && nameLen >= 2 && nameStart+nameLen <= pos+eLen {
				return nameStart, nameStart + nameLen, true
			}
		}
		pos += eLen
	}
	return 0, 0, false
}

// clientHelloSNIMidpoint returns a TLS-record byte offset strictly inside the
// ClientHello SNI hostname (extension 0x0000), or (0, false) if not found.
func clientHelloSNIMidpoint(data []byte) (int, bool) {
	s, e, ok := clientHelloSNISpan(data)
	if !ok {
		return 0, false
	}
	return (s + e) / 2, true
}

// clientHelloSNICuts computes strictly ascending cut offsets inside (sniStart, sniEnd)
// so the SNI hostname is split into up to fragMaxSNISegments small segments.
func clientHelloSNICuts(data []byte, maxSNISegments int) (cuts []int, sniStart, sniEnd int, ok bool) {
	sniStart, sniEnd, ok = clientHelloSNISpan(data)
	if !ok {
		return nil, 0, 0, false
	}
	sniLen := sniEnd - sniStart
	if maxSNISegments < 2 {
		maxSNISegments = 2
	}
	parts := maxSNISegments
	if sniLen < parts*2 {
		parts = sniLen / 2
	}
	if parts < 2 {
		return []int{(sniStart + sniEnd) / 2}, sniStart, sniEnd, true
	}
	for i := 1; i < parts; i++ {
		cut := sniStart + (sniLen*i)/parts
		if cut <= sniStart || cut >= sniEnd {
			continue
		}
		if len(cuts) > 0 && cut <= cuts[len(cuts)-1] {
			continue
		}
		cuts = append(cuts, cut)
	}
	if len(cuts) == 0 {
		cuts = []int{(sniStart + sniEnd) / 2}
	}
	return cuts, sniStart, sniEnd, true
}

// splitTlsRecords returns separate valid TLS Handshake records for each cut,
// preserving the exact inner handshake byte stream with zero decoy bytes.
func splitTlsRecords(data []byte, cuts ...int) [][]byte {
	if len(data) <= tlsRecordHeaderSize || data[0] != tlsRecordHandshake {
		return nil
	}
	end := tlsRecordHeaderSize + int(binary.BigEndian.Uint16(data[3:5]))
	if end > len(data) {
		return nil
	}
	body := data[tlsRecordHeaderSize:end]
	bounds := []int{0}
	for _, c := range cuts {
		c -= tlsRecordHeaderSize
		if c <= bounds[len(bounds)-1] || c >= len(body) {
			return nil
		}
		bounds = append(bounds, c)
	}
	bounds = append(bounds, len(body))
	records := make([][]byte, 0, len(bounds))
	for i := 0; i+1 < len(bounds); i++ {
		part := body[bounds[i]:bounds[i+1]]
		rec := make([]byte, tlsRecordHeaderSize+len(part))
		rec[0], rec[1], rec[2] = data[0], data[1], data[2]
		rec[3], rec[4] = byte(len(part)>>8), byte(len(part))
		copy(rec[tlsRecordHeaderSize:], part)
		records = append(records, rec)
	}
	if end < len(data) {
		records[len(records)-1] = append(records[len(records)-1], data[end:]...)
	}
	return records
}

// fragmentClientHelloRecords splits a TLS ClientHello into multiple small TLS
// Handshake records across the SNI hostname (or body midpoint fallback) with
// zero decoy bytes, preserving the exact inner handshake byte stream.
func fragmentClientHelloRecords(data []byte) (records [][]byte, cuts []int, sniStart, sniEnd int, sniOK bool) {
	if len(data) <= tlsRecordHeaderSize+16 || data[0] != tlsRecordHandshake {
		return nil, nil, 0, 0, false
	}
	cuts, sniStart, sniEnd, sniOK = clientHelloSNICuts(data, fragMaxSNISegments)
	if !sniOK {
		recLen := int(binary.BigEndian.Uint16(data[3:5]))
		if recLen < 16 || tlsRecordHeaderSize+recLen > len(data) {
			return nil, nil, 0, 0, false
		}
		cuts = []int{tlsRecordHeaderSize + recLen/2}
	}
	records = splitTlsRecords(data, cuts...)
	if len(records) < 2 {
		return nil, nil, sniStart, sniEnd, sniOK
	}
	return records, cuts, sniStart, sniEnd, sniOK
}

// fragmentClientHello splits a TLS ClientHello record at the SNI midpoint (or
// body midpoint fallback) into two valid TLS Handshake records with zero decoy
// bytes, preserving the exact inner handshake byte stream.
func fragmentClientHello(data []byte) ([]byte, int, bool) {
	if len(data) <= tlsRecordHeaderSize+16 || data[0] != tlsRecordHandshake {
		return data, 0, false
	}
	cut, ok := clientHelloSNIMidpoint(data)
	if !ok {
		recLen := int(binary.BigEndian.Uint16(data[3:5]))
		if recLen < 16 || tlsRecordHeaderSize+recLen > len(data) {
			return data, 0, false
		}
		cut = tlsRecordHeaderSize + recLen/2
	}
	split := splitTlsRecord(data, cut)
	if len(split) == 0 || cut <= tlsRecordHeaderSize || cut >= len(split) {
		return data, 0, false
	}
	return split, cut, true
}

func (c *decoySniConn) sendFragmentedClientHello(p []byte, skip, cachedHops int) (int, error) {
	if skip > 0 {
		n, err := c.Conn.Write(p[:skip])
		if n > 0 {
			c.txBytes.Add(int64(n))
		}
		if err != nil {
			return 0, err
		}
	}
	hello := p[skip:]
	realSid, _ := tlsSessionID(hello, 0x01)
	records, cuts, sniStart, sniEnd, sniOK := fragmentClientHelloRecords(hello)
	var delayTotal time.Duration
	if len(records) < 2 {
		n, err := c.Conn.Write(hello)
		if n > 0 {
			c.txBytes.Add(int64(n))
		}
		if err != nil {
			return 0, err
		}
	} else {
		if raw, err := c.SyscallConn(); err == nil {
			_ = raw.Control(func(fd uintptr) {
				_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 1)
			})
		}
		for i, rec := range records {
			if _, err := c.Conn.Write(rec); err != nil {
				return 0, err
			}
			// Tiny bounded inter-segment delay between SNI records to discourage carrier reassembly.
			if i+1 < len(records) && delayTotal+fragSegmentDelay <= fragMaxTotalDelay {
				time.Sleep(fragSegmentDelay)
				delayTotal += fragSegmentDelay
			}
		}
		c.txBytes.Add(int64(len(hello)))
	}
	c.phase.Store(1)
	att := &decoyAttempt{
		host:    c.host,
		sni:     c.sni,
		realSni: c.sni,
		drop:    "frag",
		path:    "frag",
		ttl:     0,
		hops:    cachedHops,
		realSid: copyBytes(realSid),
		sentAt:  time.Now(),
	}
	c.attempt.Store(att)
	logDpiEvasionDiag("fire-frag", "cid=%d variant=tls_rec host=%s sni=%s sni_found=%t sni_start=%d sni_end=%d cuts=%v segs=%d delay_ms=%d tx=%d bytes=%d",
		c.connID, c.host, c.sni, sniOK, sniStart, sniEnd, cuts, len(records), delayTotal.Milliseconds(), c.txBytes.Load(), len(hello))
	return len(p), nil
}

// segmentClientHelloRaw splits the exact raw ClientHello bytes (no added TLS
// record headers, zero decoy bytes) at ascending cuts inside the SNI hostname.
func segmentClientHelloRaw(data []byte) (segs [][]byte, cuts []int, sniStart, sniEnd int, sniOK bool) {
	if len(data) <= tlsRecordHeaderSize+16 || data[0] != tlsRecordHandshake {
		return nil, nil, 0, 0, false
	}
	cuts, sniStart, sniEnd, sniOK = clientHelloSNICuts(data, fragMaxSNISegments)
	if !sniOK {
		recLen := int(binary.BigEndian.Uint16(data[3:5]))
		if recLen < 16 || tlsRecordHeaderSize+recLen > len(data) {
			return nil, nil, 0, 0, false
		}
		cuts = []int{tlsRecordHeaderSize + recLen/2}
	}
	prev := 0
	for _, cut := range cuts {
		if cut <= prev || cut >= len(data) {
			return nil, nil, sniStart, sniEnd, sniOK
		}
		segs = append(segs, data[prev:cut])
		prev = cut
	}
	segs = append(segs, data[prev:])
	return segs, cuts, sniStart, sniEnd, sniOK
}

// sendTcpSegmentedClientHello writes the exact raw ClientHello stream in small
// TCP writes split strictly inside the SNI hostname with TCP_NODELAY and a
// bounded inter-segment delay (20-50ms range, total capped by fragTcpMaxTotalDelay).
func (c *decoySniConn) sendTcpSegmentedClientHello(p []byte, skip, cachedHops int, segDelay time.Duration) (int, error) {
	if skip > 0 {
		n, err := c.Conn.Write(p[:skip])
		if n > 0 {
			c.txBytes.Add(int64(n))
		}
		if err != nil {
			return 0, err
		}
	}
	hello := p[skip:]
	realSid, _ := tlsSessionID(hello, 0x01)
	segs, cuts, sniStart, sniEnd, sniOK := segmentClientHelloRaw(hello)
	var delayTotal time.Duration
	if len(segs) < 2 {
		n, err := c.Conn.Write(hello)
		if n > 0 {
			c.txBytes.Add(int64(n))
		}
		if err != nil {
			return 0, err
		}
	} else {
		if raw, err := c.SyscallConn(); err == nil {
			_ = raw.Control(func(fd uintptr) {
				_ = unix.SetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_NODELAY, 1)
			})
		}
		for i, seg := range segs {
			n, err := c.Conn.Write(seg)
			if n > 0 {
				c.txBytes.Add(int64(n))
			}
			if err != nil {
				return 0, err
			}
			if i+1 < len(segs) && segDelay > 0 && delayTotal+segDelay <= fragTcpMaxTotalDelay {
				time.Sleep(segDelay)
				delayTotal += segDelay
			}
		}
	}
	c.phase.Store(1)
	att := &decoyAttempt{
		host:    c.host,
		sni:     c.sni,
		realSni: c.sni,
		drop:    "frag_tcp",
		path:    "frag_tcp",
		ttl:     0,
		hops:    cachedHops,
		realSid: copyBytes(realSid),
		sentAt:  time.Now(),
	}
	c.attempt.Store(att)
	logDpiEvasionDiag("fire-frag", "cid=%d variant=tcp_seg host=%s sni=%s sni_found=%t sni_start=%d sni_end=%d cuts=%v segs=%d delay_ms=%d tx=%d bytes=%d",
		c.connID, c.host, c.sni, sniOK, sniStart, sniEnd, cuts, len(segs), delayTotal.Milliseconds(), c.txBytes.Load(), len(hello))
	return len(p), nil
}

func splitTlsRecord(data []byte, cuts ...int) []byte {
	if len(data) <= tlsRecordHeaderSize || data[0] != tlsRecordHandshake {
		return nil
	}
	end := tlsRecordHeaderSize + int(binary.BigEndian.Uint16(data[3:5]))
	if end > len(data) {
		return nil
	}
	body := data[tlsRecordHeaderSize:end]
	bounds := []int{0}
	for _, c := range cuts {
		c -= tlsRecordHeaderSize
		if c <= bounds[len(bounds)-1] || c >= len(body) {
			return nil
		}
		bounds = append(bounds, c)
	}
	bounds = append(bounds, len(body))
	var out []byte
	for i := 0; i+1 < len(bounds); i++ {
		part := body[bounds[i]:bounds[i+1]]
		out = append(out, data[0], data[1], data[2], byte(len(part)>>8), byte(len(part)))
		out = append(out, part...)
	}
	return append(out, data[end:]...)
}

type helloTemplate struct {
	hello []byte
	fresh [][2]int
}

func smallDecoyHello(name string) ([]byte, error) {
	client, server := net.Pipe()
	defer server.Close()
	go func() {
		c := tls.Client(client, &tls.Config{
			ServerName:         name,
			InsecureSkipVerify: true,
			CurvePreferences:   []tls.CurveID{tls.X25519},
			NextProtos:         []string{"http/1.1"},
		})
		_ = c.Handshake()
		_ = client.Close()
	}()
	_ = server.SetDeadline(time.Now().Add(2 * time.Second))
	head := make([]byte, tlsRecordHeaderSize)
	if _, err := io.ReadFull(server, head); err != nil {
		return nil, err
	}
	body := make([]byte, int(binary.BigEndian.Uint16(head[3:5])))
	if _, err := io.ReadFull(server, body); err != nil {
		return nil, err
	}
	return append(head, body...), nil
}

func freshDecoyHello(name string) ([]byte, error) {
	v, ok := dpiEvasionHelloCache.Load(name)
	if !ok {
		h, err := smallDecoyHello(name)
		if err != nil {
			return nil, err
		}
		v, _ = dpiEvasionHelloCache.LoadOrStore(name, &helloTemplate{hello: h, fresh: freshHelloSpans(h)})
	}
	t := v.(*helloTemplate)
	return refreshedBytes(t.hello, t.fresh), nil
}

func freshHelloSpans(h []byte) (spans [][2]int) {
	defer func() {
		if recover() != nil {
			spans = nil
		}
	}()
	if len(h) <= tlsSessionIdOffset || h[0] != tlsRecordHandshake || h[tlsRecordHeaderSize] != tlsHandshakeClientHello {
		return nil
	}
	add := func(from, to int) {
		_ = h[from:to]
		spans = append(spans, [2]int{from, to})
	}
	add(tlsRecordHeaderSize+tlsHandshakeHeaderSize+2, tlsSessionIdOffset)
	add(tlsSessionIdOffset+1, tlsSessionIdOffset+1+int(h[tlsSessionIdOffset]))
	p, end := helloExtensionsOffsets(h)
	for q := p + 2; q+tlsExtensionHeaderSize <= end; q += tlsExtensionHeaderSize + int(binary.BigEndian.Uint16(h[q+2:q+4])) {
		if binary.BigEndian.Uint16(h[q:q+2]) != 51 {
			continue
		}
		list := q + tlsExtensionHeaderSize + 2
		for k := list; k+4 <= list+int(binary.BigEndian.Uint16(h[list-2:list])); k += 4 + int(binary.BigEndian.Uint16(h[k+2:k+4])) {
			add(k+4, k+4+int(binary.BigEndian.Uint16(h[k+2:k+4])))
		}
	}
	return spans
}

func readCryptoRand(dst []byte) {
	if len(dst) == 0 {
		return
	}
	r := dpiEvasionRandPool.Get().(*bufio.Reader)
	_, err := io.ReadFull(r, dst)
	dpiEvasionRandPool.Put(r)
	if err != nil {
		_, _ = rand.Read(dst)
	}
}

func refreshedBytes(hello []byte, spans [][2]int) []byte {
	h := make([]byte, len(hello))
	copy(h, hello)
	for _, span := range spans {
		readCryptoRand(h[span[0]:span[1]])
	}
	return h
}

func isChangeCipherSpec(p []byte) bool {
	return len(p) == 6 && p[0] == 0x14 && p[3] == 0 && p[4] == 1
}

func tlsSessionID(data []byte, hsType byte) ([]byte, bool) {
	if len(data) <= tlsSessionIdOffset || data[0] != tlsRecordHandshake || data[tlsRecordHeaderSize] != hsType {
		return nil, false
	}
	recEnd := tlsRecordHeaderSize + int(binary.BigEndian.Uint16(data[3:5]))
	sidLen := int(data[tlsSessionIdOffset])
	if sidLen == 0 || sidLen > 32 {
		return nil, false
	}
	end := tlsSessionIdOffset + 1 + sidLen
	if end > len(data) || end > recEnd {
		return nil, false
	}
	return data[tlsSessionIdOffset+1 : end], true
}

func copyBytes(src []byte) []byte {
	if len(src) == 0 {
		return nil
	}
	dst := make([]byte, len(src))
	copy(dst, src)
	return dst
}

func secondHelloAt(p []byte) int {
	at := 0
	if len(p) > 6 && isChangeCipherSpec(p[:6]) {
		at = 6
	}
	if len(p) > at+tlsRecordHeaderSize && p[at] == tlsRecordHandshake && p[at+tlsRecordHeaderSize] == tlsHandshakeClientHello {
		return at
	}
	return -1
}

func findTlsSniSpan(b []byte) (start, end int, ok bool) {
	defer func() {
		if recover() != nil {
			start, end, ok = 0, 0, false
		}
	}()
	if len(b) <= tlsSessionIdOffset || b[0] != tlsRecordHandshake || b[tlsRecordHeaderSize] != tlsHandshakeClientHello {
		return 0, 0, false
	}
	limit := min(len(b), tlsRecordHeaderSize+int(binary.BigEndian.Uint16(b[3:5])))
	p, extEnd := helloExtensionsOffsets(b)
	for p += 2; p+tlsExtensionHeaderSize <= min(extEnd, limit); {
		extType := int(binary.BigEndian.Uint16(b[p : p+2]))
		extLen := int(binary.BigEndian.Uint16(b[p+2 : p+4]))
		if extType == 0 {
			nameLen := int(binary.BigEndian.Uint16(b[p+tlsSniNameLenOffset : p+tlsSniNameLenOffset+2]))
			nameStart := p + tlsSniNameOffset
			if nameLen > 0 && nameStart+nameLen <= limit {
				return nameStart, nameStart + nameLen, true
			}
			return 0, 0, false
		}
		p += tlsExtensionHeaderSize + extLen
	}
	return 0, 0, false
}

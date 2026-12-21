//go:build linux

package dialer

import (
	"bytes"
	"encoding/binary"
	"errors"
	"fmt"
	"net"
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
	dialDesyncEnvVar         = "DISCOVERED_DIAL_DESYNC"
	dialDesyncDefaultSni     = "chatgpt.com"
	dialDesyncDefaultTtl     = 10
	dialDesyncPassthrough    = "_"
	dialDesyncQueueWait      = time.Second
	dialDesyncPollInterval   = time.Millisecond
	dialDesyncAckInterval    = 30 * time.Millisecond
	dialDesyncAckLimit       = 5 * time.Second
	dialDesyncSettleMin      = 5 * time.Millisecond
	dialDesyncSettleMax      = 500 * time.Millisecond
	tlsRecordHeaderSize      = 5
	tlsHandshakeHeaderSize   = 4
	tlsRecordHandshake       = 0x16
	tlsHandshakeClientHello  = 0x01
	tlsSessionIdOffset       = tlsRecordHeaderSize + tlsHandshakeHeaderSize + 2 + 32
	tlsExtensionHeaderSize   = 4
	tlsSniNameOffset         = 9
	tlsSniExtLenOffset       = 2
	tlsSniListLenOffset      = 4
	tlsSniNameLenOffset      = 7
	tlsBytesAfterSni         = 16
	tcpStateEstablishedState = 1
	tcpStateCloseWaitState   = 8
)

type dialDesyncMode int

const (
	dialDesyncOff dialDesyncMode = iota
	dialDesyncDecoySni
	dialDesyncTcpOob
	dialDesyncTtl
)

type dialDesyncStep struct {
	passthrough bool
	value       byte
}

type dialDesyncConfig struct {
	mode             dialDesyncMode
	sni              string
	ttl              int
	method           string
	drop             string
	legacyDnsIgnored bool
	steps            []dialDesyncStep
	strict           bool
}

type parsedUpstreamDecoy struct {
	sni              string
	ttl              int
	drop             string
	method           string
	strict           bool
	legacyDnsIgnored bool
}

// parseUpstreamDecoySpec parses the upstream dot-separated decoy token syntax:
//   [strict.][dns.][hello|swap|hex|get|post|embed.][auto|ipopt|md5|1..255.]<domain>
// Legacy "dns." is accepted and stripped without redirecting outbound destination IPs.
func parseUpstreamDecoySpec(spec string, fallbackTtl int) (parsedUpstreamDecoy, error) {
	trimmed := strings.TrimSpace(spec)
	out := parsedUpstreamDecoy{
		ttl:    fallbackTtl,
		drop:   "auto",
		method: "swap",
	}
	if trimmed == "" || strings.EqualFold(trimmed, "auto") {
		out.sni = dialDesyncDefaultSni
		return out, nil
	}
	if out.ttl < 1 || out.ttl > 255 {
		out.ttl = dialDesyncDefaultTtl
	}
	word, rest, _ := strings.Cut(trimmed, ".")
	lowerWord := strings.ToLower(word)
	if lowerWord == "strict" && rest != "" {
		out.strict = true
		word, rest, _ = strings.Cut(rest, ".")
		lowerWord = strings.ToLower(word)
	}
	if lowerWord == "dns" && rest != "" {
		out.legacyDnsIgnored = true
		word, rest, _ = strings.Cut(rest, ".")
		lowerWord = strings.ToLower(word)
	}
	if isDecoyMethodWord(lowerWord) && rest != "" {
		out.method = normalizeDecoyMethod(lowerWord)
		word, rest, _ = strings.Cut(rest, ".")
		lowerWord = strings.ToLower(word)
	}
	name := word
	if rest != "" {
		name = word + "." + rest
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
	dialDesyncOnce     sync.Once
	dialDesyncGlobal   *dialDesyncConfig
	dialDesyncNoMemfd  atomic.Bool
	dialDesyncMemfdNew = unix.MemfdCreate
)

func loadDialDesyncConfig() *dialDesyncConfig {
	dialDesyncOnce.Do(func() {
		raw := strings.TrimSpace(os.Getenv(dialDesyncEnvVar))
		if raw == "" {
			return
		}
		cfg, err := parseDialDesyncSpec(raw)
		if err != nil {
			fmt.Fprintf(os.Stderr, "[dial-desync] invalid %s=%q: %v\n", dialDesyncEnvVar, raw, err)
			return
		}
		dialDesyncGlobal = cfg
	})
	return dialDesyncGlobal
}

// parseDialDesyncSpec parses semicolon-separated key=value pairs or upstream dot-syntax:
//   - "mode=decoy_sni;sni=chatgpt.com;ttl=10"
//   - "mode=decoy_sni;sni=dns.auto.chatgpt.com;ttl=10"
//   - "mode=oob;spec=0,0"
//   - "mode=ttl;spec=10"
//   - "dns.auto.chatgpt.com" / "swap.17.chatgpt.com" / "oob.0,0" / "ttl.1,10"
func parseDialDesyncSpec(raw string) (*dialDesyncConfig, error) {
	trimmed := strings.TrimSpace(raw)
	if trimmed == "" || strings.EqualFold(trimmed, "off") {
		return nil, nil
	}
	if !strings.Contains(trimmed, "=") {
		lower := strings.ToLower(trimmed)
		if strings.HasPrefix(lower, "oob.") {
			steps, err := parseDialDesyncSteps(trimmed[4:], 0)
			if err != nil {
				return nil, fmt.Errorf("invalid oob spec %q: %w", trimmed, err)
			}
			return &dialDesyncConfig{mode: dialDesyncTcpOob, steps: steps}, nil
		}
		if strings.HasPrefix(lower, "ttl.") {
			steps, err := parseDialDesyncSteps(trimmed[4:], 1)
			if err != nil {
				return nil, fmt.Errorf("invalid ttl spec %q: %w", trimmed, err)
			}
			return &dialDesyncConfig{mode: dialDesyncTtl, steps: steps}, nil
		}
		parsed, err := parseUpstreamDecoySpec(trimmed, dialDesyncDefaultTtl)
		if err != nil {
			return nil, err
		}
		return &dialDesyncConfig{
			mode:             dialDesyncDecoySni,
			sni:              parsed.sni,
			ttl:              parsed.ttl,
			method:           parsed.method,
			drop:             parsed.drop,
			legacyDnsIgnored: parsed.legacyDnsIgnored,
			strict:           parsed.strict,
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

	switch modeStr {
	case "decoy_sni", "decoy":
		ttl := dialDesyncDefaultTtl
		explicitTtl := false
		if rawTtl := kv["ttl"]; rawTtl != "" && !strings.EqualFold(rawTtl, "auto") {
			parsedTtl, err := strconv.Atoi(rawTtl)
			if err != nil || parsedTtl < 1 || parsedTtl > 255 {
				return nil, fmt.Errorf("invalid ttl value %q (want 1..255)", rawTtl)
			}
			ttl = parsedTtl
			explicitTtl = true
		}
		parsed, err := parseUpstreamDecoySpec(kv["sni"], ttl)
		if err != nil {
			return nil, err
		}
		finalTtl := parsed.ttl
		if explicitTtl && parsed.drop != "ttl" {
			finalTtl = ttl
		}
		method := parsed.method
		if m := strings.ToLower(kv["method"]); isDecoyMethodWord(m) {
			method = normalizeDecoyMethod(m)
		}
		drop := parsed.drop
		if d := strings.ToLower(kv["drop"]); d == "auto" || d == "ttl" || d == "ipopt" || d == "md5" {
			drop = d
		}
		return &dialDesyncConfig{
			mode:             dialDesyncDecoySni,
			sni:              parsed.sni,
			ttl:              finalTtl,
			method:           method,
			drop:             drop,
			legacyDnsIgnored: parsed.legacyDnsIgnored,
			strict:           strict || parsed.strict,
		}, nil

	case "oob", "tcp_oob":
		spec := kv["spec"]
		if spec == "" {
			spec = "0"
		}
		steps, err := parseDialDesyncSteps(spec, 0)
		if err != nil {
			return nil, fmt.Errorf("invalid oob spec %q: %w", spec, err)
		}
		return &dialDesyncConfig{
			mode:   dialDesyncTcpOob,
			steps:  steps,
			strict: strict,
		}, nil

	case "ttl", "ttl_desync":
		spec := kv["spec"]
		if spec == "" {
			spec = strconv.Itoa(dialDesyncDefaultTtl)
		}
		steps, err := parseDialDesyncSteps(spec, 1)
		if err != nil {
			return nil, fmt.Errorf("invalid ttl spec %q: %w", spec, err)
		}
		return &dialDesyncConfig{
			mode:   dialDesyncTtl,
			steps:  steps,
			strict: strict,
		}, nil

	default:
		return nil, fmt.Errorf("unsupported dial desync mode %q", modeStr)
	}
}

func parseDialDesyncSteps(list string, minVal int) ([]dialDesyncStep, error) {
	if list == "" {
		return nil, errors.New("empty step list")
	}
	parts := strings.Split(list, ",")
	steps := make([]dialDesyncStep, 0, len(parts))
	for _, p := range parts {
		p = strings.TrimSpace(p)
		if p == dialDesyncPassthrough {
			steps = append(steps, dialDesyncStep{passthrough: true})
			continue
		}
		n, err := strconv.Atoi(p)
		if err != nil || n < minVal || n > 255 {
			return nil, fmt.Errorf("value %q out of range [%d..255]", p, minVal)
		}
		steps = append(steps, dialDesyncStep{value: byte(n)})
	}
	return steps, nil
}

// wrapDialDesync wraps newly dialed TCP connections when DISCOVERED_DIAL_DESYNC is active.
// Non-TCP connections and disabled mode pass through untouched with zero allocations.
func wrapDialDesync(conn net.Conn) net.Conn {
	if conn == nil {
		return nil
	}
	cfg := loadDialDesyncConfig()
	if cfg == nil || cfg.mode == dialDesyncOff {
		return conn
	}
	addr, isTCP := conn.RemoteAddr().(*net.TCPAddr)
	if !isTCP || addr == nil {
		return conn
	}
	if _, ok := conn.(syscall.Conn); !ok {
		return conn
	}
	ipv6 := addr.IP != nil && addr.IP.To4() == nil
	switch cfg.mode {
	case dialDesyncDecoySni:
		return &decoySniConn{
			Conn:   conn,
			ipv6:   ipv6,
			sni:    cfg.sni,
			ttl:    cfg.ttl,
			strict: cfg.strict,
		}
	case dialDesyncTcpOob, dialDesyncTtl:
		return &stepDesyncConn{
			Conn:   conn,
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
	mode          dialDesyncMode
	steps         []dialDesyncStep
	ipv6          bool
	idx           int
	defTtl        int
	urgentSent    bool
	writeDeadline atomic.Int64
}

func (c *stepDesyncConn) SyscallConn() (syscall.RawConn, error) {
	if sc, ok := c.Conn.(syscall.Conn); ok {
		return sc.SyscallConn()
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
	step := c.steps[c.idx]
	c.idx++
	if step.passthrough {
		return c.Conn.Write(p)
	}
	raw, err := c.SyscallConn()
	if err != nil {
		if c.mode == dialDesyncTtl {
			return 0, fmt.Errorf("dial-desync ttl: no socket: %w", err)
		}
		return c.Conn.Write(p)
	}

	if c.mode == dialDesyncTcpOob {
		if c.urgentSent {
			if err := c.waitAcked(raw); err != nil {
				c.idx--
				return 0, err
			}
		}
		return c.writeOob(raw, p, step.value)
	}

	// TTL Desync mode: temporarily lower IP_TTL / IPV6_UNICAST_HOPS for this write only.
	if c.defTtl < 0 {
		def, err := getSockTtl(raw, c.ipv6)
		if err != nil {
			return 0, fmt.Errorf("dial-desync ttl: read default TTL: %w", err)
		}
		c.defTtl = def
	}
	if err := setSockTtl(raw, c.ipv6, int(step.value)); err != nil {
		return 0, fmt.Errorf("dial-desync ttl: set TTL %d: %w", step.value, err)
	}
	n, err := c.Conn.Write(p)
	_ = waitNotSentEmpty(raw, time.Millisecond)
	if rerr := setSockTtl(raw, c.ipv6, c.defTtl); rerr != nil && err == nil {
		err = fmt.Errorf("dial-desync ttl: restore default TTL: %w", rerr)
	}
	return n, err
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
		return min(sent, len(p)), fmt.Errorf("dial-desync oob: short urgent send (%d of %d bytes)", sent, len(data))
	}
	return len(p), nil
}

func (c *stepDesyncConn) waitAcked(raw syscall.RawConn) error {
	deadline := time.Now().Add(dialDesyncAckLimit)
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
		sleep := min(dialDesyncAckInterval, deadline.Sub(now))
		if d := c.writeDeadline.Load(); d != 0 {
			if now.UnixNano() >= d {
				return os.ErrDeadlineExceeded
			}
			sleep = min(sleep, time.Duration(d-now.UnixNano()))
		}
		if sleep <= 0 {
			return fmt.Errorf("dial-desync oob: peer did not ack within %v", dialDesyncAckLimit)
		}
		time.Sleep(sleep)
	}
}

type decoySniConn struct {
	net.Conn
	ipv6   bool
	sni    string
	ttl    int
	strict bool
	done   atomic.Bool
}

func (c *decoySniConn) SyscallConn() (syscall.RawConn, error) {
	if sc, ok := c.Conn.(syscall.Conn); ok {
		return sc.SyscallConn()
	}
	return nil, errors.New("underlying connection is not a syscall.Conn")
}

func (c *decoySniConn) Write(p []byte) (int, error) {
	if !c.done.CompareAndSwap(false, true) {
		return c.Conn.Write(p)
	}
	raw, err := c.SyscallConn()
	if err != nil {
		return c.fallback(p, "no socket")
	}
	fastOpen, proto := 0, 0
	_ = raw.Control(func(fd uintptr) {
		fastOpen, _ = unix.GetsockoptInt(int(fd), unix.IPPROTO_TCP, unix.TCP_FASTOPEN_CONNECT)
		proto, _ = unix.GetsockoptInt(int(fd), unix.SOL_SOCKET, unix.SO_PROTOCOL)
	})
	if fastOpen != 0 {
		return c.fallback(p, "incompatible with tcp_fast_open")
	}
	if proto == unix.IPPROTO_MPTCP {
		return c.fallback(p, "incompatible with MPTCP socket")
	}

	realPart, decoyPart, tailPart, ok := buildDecoySwapPlan(p, c.sni)
	if !ok {
		return c.fallback(p, "first write is not a complete TLS ClientHello with SNI")
	}
	queued, err := sendLowTtlDecoyAndSwap(raw, realPart, decoyPart, c.ttl, c.ipv6)
	if err != nil {
		if !queued {
			return c.fallback(p, err.Error())
		}
		_ = c.Conn.Close()
		return 0, err
	}
	if len(tailPart) > 0 {
		if _, err := c.Conn.Write(tailPart); err != nil {
			return min(len(realPart), len(p)), err
		}
	}
	return len(p), nil
}

func (c *decoySniConn) fallback(p []byte, reason string) (int, error) {
	if c.strict {
		_ = c.Conn.Close()
		return 0, fmt.Errorf("dial-desync decoy_sni strict: %s", reason)
	}
	fmt.Fprintf(os.Stderr, "[dial-desync] decoy_sni fallback (%s); sending unmodified\n", reason)
	return c.Conn.Write(p)
}

func sendLowTtlDecoyAndSwap(raw syscall.RawConn, realPart, decoyPart []byte, ttl int, ipv6 bool) (queued bool, err error) {
	if len(realPart) != len(decoyPart) || len(realPart) == 0 {
		return false, errors.New("decoy and real payloads must have identical non-zero length")
	}
	buf, err := newSharedDecoyBuffer(decoyPart)
	if err != nil {
		return false, err
	}
	defer buf.close()

	settle := dialDesyncSettleMin
	if info := readTcpInfo(raw); info != nil {
		rtt := time.Duration(info.Rtt+info.Rttvar) * time.Microsecond
		if rtt > settle {
			settle = min(rtt, dialDesyncSettleMax)
		}
	}

	_ = waitNotSentEmpty(raw, dialDesyncQueueWait)
	oldTtl, err := getSockTtl(raw, ipv6)
	if err != nil {
		return false, fmt.Errorf("read default TTL: %w", err)
	}
	if err := setSockTtl(raw, ipv6, ttl); err != nil {
		return false, fmt.Errorf("set low TTL %d: %w", ttl, err)
	}
	err = buf.send(raw)
	if err == nil && !waitDecoyFlushed(raw, settle) {
		err = fmt.Errorf("decoy buffer did not drain within %v", dialDesyncQueueWait)
	}
	if err == nil {
		copy(buf.mem, realPart)
	}
	rerr := setSockTtl(raw, ipv6, oldTtl)
	if err == nil && rerr != nil {
		err = fmt.Errorf("restore default TTL: %w", rerr)
	}
	return true, err
}

type sharedDecoyBuffer struct {
	mem   []byte
	memfd int
	pipe  [2]int
}

func newSharedDecoyBuffer(decoy []byte) (*sharedDecoyBuffer, error) {
	b := &sharedDecoyBuffer{memfd: -1, pipe: [2]int{-1, -1}}
	if !dialDesyncNoMemfd.Load() {
		if fd, err := dialDesyncMemfdNew("sb-decoy", unix.MFD_CLOEXEC); err == nil {
			b.memfd = fd
		} else {
			dialDesyncNoMemfd.Store(true)
		}
	}
	const rw = unix.PROT_READ | unix.PROT_WRITE
	var err error
	if b.memfd >= 0 {
		if err = unix.Ftruncate(b.memfd, int64(len(decoy))); err == nil {
			b.mem, err = unix.Mmap(b.memfd, 0, len(decoy), rw, unix.MAP_SHARED)
		}
	} else if b.mem, err = unix.Mmap(-1, 0, len(decoy), rw, unix.MAP_SHARED|unix.MAP_ANONYMOUS); err == nil {
		err = unix.Pipe2(b.pipe[:], unix.O_CLOEXEC)
	}
	if err != nil {
		b.close()
		return nil, fmt.Errorf("allocate decoy buffer: %w", err)
	}
	copy(b.mem, decoy)
	return b, nil
}

func (b *sharedDecoyBuffer) send(raw syscall.RawConn) error {
	if b.memfd >= 0 {
		var off int64
		total := len(b.mem)
		return writeRawAll(raw, "sendfile", func(fd int) (bool, error) {
			if off >= int64(total) {
				return true, nil
			}
			_, err := unix.Sendfile(fd, b.memfd, &off, total-int(off))
			return false, err
		})
	}
	iov := []unix.Iovec{{Base: unsafe.SliceData(b.mem)}}
	iov[0].SetLen(len(b.mem))
	queued, err := unix.Vmsplice(b.pipe[1], iov, 0)
	if err != nil {
		return fmt.Errorf("vmsplice: %w", err)
	}
	if queued != len(b.mem) {
		return fmt.Errorf("vmsplice queued %d of %d bytes", queued, len(b.mem))
	}
	left := len(b.mem)
	return writeRawAll(raw, "splice", func(fd int) (bool, error) {
		if left <= 0 {
			return true, nil
		}
		n, err := unix.Splice(b.pipe[0], nil, fd, nil, left, unix.SPLICE_F_NONBLOCK)
		if err == nil {
			left -= int(n)
		}
		return false, err
	})
}

func (b *sharedDecoyBuffer) close() {
	if b.mem != nil {
		_ = unix.Munmap(b.mem)
	}
	for _, fd := range []int{b.memfd, b.pipe[0], b.pipe[1]} {
		if fd >= 0 {
			_ = unix.Close(fd)
		}
	}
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

func readTcpInfo(raw syscall.RawConn) *unix.TCPInfo {
	var info *unix.TCPInfo
	_ = raw.Control(func(fd uintptr) {
		if v, err := unix.GetsockoptTCPInfo(int(fd), unix.IPPROTO_TCP, unix.TCP_INFO); err == nil {
			info = v
		}
	})
	return info
}

func waitNotSentEmpty(raw syscall.RawConn, maxWait time.Duration) bool {
	deadline := time.Now().Add(maxWait)
	for {
		info := readTcpInfo(raw)
		if info == nil || info.Notsent_bytes == 0 {
			return true
		}
		if !time.Now().Before(deadline) {
			return false
		}
		time.Sleep(dialDesyncPollInterval)
	}
}

func waitDecoyFlushed(raw syscall.RawConn, settle time.Duration) bool {
	sent := waitNotSentEmpty(raw, dialDesyncQueueWait)
	deadline := time.Now().Add(dialDesyncQueueWait)
	for {
		mem := readWmemAlloc(raw)
		if mem <= 0 {
			break
		}
		if !time.Now().Before(deadline) {
			return false
		}
		time.Sleep(dialDesyncPollInterval)
	}
	time.Sleep(settle)
	return sent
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

// buildDecoySwapPlan replaces the SNI inside a TLS ClientHello with decoySni of
// matching length (padding/truncating cleanly if needed) and frames the final bytes
// as a trailing TLS record.
func buildDecoySwapPlan(data []byte, decoySni string) (realPart, decoyPart, tailPart []byte, ok bool) {
	start, end, found := findTlsSniSpan(data)
	if !found {
		return nil, nil, nil, false
	}
	recEnd := tlsRecordHeaderSize + int(binary.BigEndian.Uint16(data[3:5]))
	if len(data) < recEnd || recEnd <= end {
		return nil, nil, nil, false
	}
	sniLen := end - start
	paddedSni := fitSniLength(decoySni, sniLen)

	decoy := make([]byte, recEnd)
	copy(decoy, data[:recEnd])
	copy(decoy[start:end], paddedSni)

	cut := end + tlsBytesAfterSni
	last := recEnd - tlsRecordHeaderSize
	if cut >= last || cut <= tlsRecordHeaderSize {
		cut = (start + end) / 2
	}
	framed := splitTlsRecord(data[:recEnd], cut)
	if framed == nil {
		return nil, nil, nil, false
	}
	tail := make([]byte, 0, len(framed)-recEnd+len(data)-recEnd)
	tail = append(tail, framed[recEnd:]...)
	tail = append(tail, data[recEnd:]...)
	return framed[:recEnd], decoy, tail, true
}

func fitSniLength(raw string, targetLen int) []byte {
	out := make([]byte, targetLen)
	if targetLen == 0 {
		return out
	}
	if len(raw) == targetLen {
		copy(out, raw)
		return out
	}
	if len(raw) > targetLen {
		copy(out, raw[:targetLen])
		return out
	}
	copy(out, raw)
	// Pad with valid DNS label filler ".a..." so length matches exactly without altering TLS header offsets.
	for i := len(raw); i < targetLen; i++ {
		if i == len(raw) {
			out[i] = '.'
		} else {
			out[i] = 'a'
		}
	}
	return out
}

func splitTlsRecord(record []byte, cutAt int) []byte {
	if len(record) <= tlsRecordHeaderSize || cutAt <= tlsRecordHeaderSize || cutAt >= len(record) {
		return nil
	}
	recType := record[0]
	verHi, verLo := record[1], record[2]
	p1 := record[tlsRecordHeaderSize:cutAt]
	p2 := record[cutAt:]
	out := make([]byte, 0, len(record)+tlsRecordHeaderSize)
	out = append(out, recType, verHi, verLo, byte(len(p1)>>8), byte(len(p1)))
	out = append(out, p1...)
	out = append(out, recType, verHi, verLo, byte(len(p2)>>8), byte(len(p2)))
	out = append(out, p2...)
	return out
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
	p := tlsSessionIdOffset
	p += 1 + int(b[p])
	p += 2 + int(binary.BigEndian.Uint16(b[p:p+2]))
	p += 1 + int(b[p])
	extEnd := p + 2 + int(binary.BigEndian.Uint16(b[p:p+2]))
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

// Unused header constants referenced by TLS extension layout documentation.
var _ = [3]int{tlsHandshakeHeaderSize, tlsSniExtLenOffset, tlsSniListLenOffset}
var _ = bytes.Equal

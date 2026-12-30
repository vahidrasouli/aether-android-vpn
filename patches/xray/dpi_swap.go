//go:build linux

package internet

import (
	"errors"
	"fmt"
	"net"
	"net/netip"
	"os"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/unix"
)
func sendDecoyAndSwap(raw syscall.RawConn, realPart, decoyPart []byte, drop string, ttl int, ipv6 bool) (path string, base tcpBaseline, hasBase bool, queued bool, err error) {
	path, base, hasBase, queued, _, _, _, err = sendDecoyAndSwapCtx(time.Time{}, nil, raw, "", realPart, decoyPart, drop, ttl, ipv6)
	return
}

func sendDecoyAndSwapCtx(extDeadline time.Time, isClosed func() bool, raw syscall.RawConn, host string, realPart, decoyPart []byte, drop string, ttl int, ipv6 bool) (path string, base tcpBaseline, hasBase bool, queued bool, swapMs int64, settleMs int64, settleCapped bool, err error) {
	return sendDecoyAndSwapCtxWithTuning(extDeadline, isClosed, raw, host, realPart, decoyPart, drop, ttl, ipv6, defaultDpiEvasionTuning())
}

func sendDecoyAndSwapCtxWithTuning(extDeadline time.Time, isClosed func() bool, raw syscall.RawConn, host string, realPart, decoyPart []byte, drop string, ttl int, ipv6 bool, tuning dpiEvasionTuning) (path string, base tcpBaseline, hasBase bool, queued bool, swapMs int64, settleMs int64, settleCapped bool, err error) {
	if len(realPart) != len(decoyPart) || len(realPart) == 0 {
		return "", base, false, false, 0, 0, false, errors.New("decoy and real payloads must have identical non-zero length")
	}
	if drop == "ipopt" && ipv6 {
		return "", base, false, false, 0, 0, false, errors.New("ipopt is IPv4-only")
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
	settle, settleMax := rttSettleDurationForDropWithTuning(rtt, drop, tuning)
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
		var okFlush bool
		var flushErr error
		if isDpiExpActive(tuning.expKernelDrain) {
			okFlush, flushErr = dpiEvasionExpKernelDrain.wait(tuning.expKernelDrain, raw, settle, pollCap, tPost, extDeadline, isClosed, base, hasBase, len(decoyPart))
		} else {
			okFlush, flushErr = waitDecoyFlushedWithBaselineDeadline(raw, settle, pollCap, tPost, extDeadline, isClosed, base, hasBase, len(decoyPart))
		}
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

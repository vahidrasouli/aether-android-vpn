//go:build linux

package internet

import (
	"errors"
	"net"
	"os"
	"syscall"
	"testing"
	"time"

	"golang.org/x/sys/unix"
)
func drainSharedDecoyMemfdPool() {
	for {
		select {
		case <-sharedDecoyMemfdPool:
		default:
			return
		}
	}
}

func TestDpiEvasionSharedDecoyBufferPool(t *testing.T) {
	// Drain any leftover items first and on exit.
	drainSharedDecoyMemfdPool()
	defer drainSharedDecoyMemfdPool()

	// Reusable pooled slot must be returned to the bounded channel on clean release.
	reusable := &sharedDecoyBuffer{
		mem:    make([]byte, dpiEvasionMemfdPoolSize),
		size:   128,
		memfd:  999, // sentinel fd; never closed when returned to pool
		pipe:   [2]int{-1, -1},
		pooled: true,
	}
	reusable.release()
	if reusable.size != 0 {
		t.Fatalf("expected released pooled buffer size reset to 0, got %d", reusable.size)
	}
	select {
	case got := <-sharedDecoyMemfdPool:
		if got != reusable {
			t.Fatalf("expected pooled buffer to be reused from bounded channel pool")
		}
	default:
		t.Fatalf("expected pooled buffer in bounded channel pool")
	}

	// Discarded slot must NOT be returned to the pool and must reset state.
	discarded := &sharedDecoyBuffer{
		mem:     nil, // avoid munmap on synthetic slice
		size:    64,
		memfd:   -1,
		pipe:    [2]int{-1, -1},
		pooled:  true,
		discard: true,
	}
	discarded.release()
	select {
	case v := <-sharedDecoyMemfdPool:
		t.Fatalf("expected discarded buffer not to be returned to pool, got %v", v)
	default:
	}
	if discarded.size != 0 || discarded.memfd != -1 {
		t.Fatalf("expected discarded buffer fields reset, got size=%d memfd=%d", discarded.size, discarded.memfd)
	}
}

func TestDpiEvasionBackoffAndOutqnsdHelpers(t *testing.T) {
	// Hop backoff sequence: 5 -> 10 -> 20 -> 40 -> 80 -> 80ms.
	hopSeq := []time.Duration{
		5 * time.Millisecond,
		10 * time.Millisecond,
		20 * time.Millisecond,
		40 * time.Millisecond,
		80 * time.Millisecond,
		80 * time.Millisecond,
	}
	cur := dpiEvasionHopBackoffInit
	for i, want := range hopSeq {
		if cur != want {
			t.Fatalf("hop backoff step %d: want %v, got %v", i, want, cur)
		}
		cur = expBackoffStep(cur, dpiEvasionHopBackoffMax)
	}

	// Wait-loop backoff sequence: 1 -> 2 -> 4 -> 8 -> 16 -> 16ms.
	waitSeq := []time.Duration{
		1 * time.Millisecond,
		2 * time.Millisecond,
		4 * time.Millisecond,
		8 * time.Millisecond,
		16 * time.Millisecond,
		16 * time.Millisecond,
	}
	cur = dpiEvasionPollInterval
	for i, want := range waitSeq {
		if cur != want {
			t.Fatalf("wait backoff step %d: want %v, got %v", i, want, cur)
		}
		cur = expBackoffStep(cur, dpiEvasionPollMaxBackoff)
	}

	// Deadline capping.
	if got := cappedWait(40*time.Millisecond, 12*time.Millisecond); got != 12*time.Millisecond {
		t.Fatalf("expected cappedWait 12ms, got %v", got)
	}
	if got := cappedWait(10*time.Millisecond, 25*time.Millisecond); got != 10*time.Millisecond {
		t.Fatalf("expected cappedWait 10ms, got %v", got)
	}
	if got := cappedWait(10*time.Millisecond, 0); got != 0 {
		t.Fatalf("expected cappedWait 0 for non-positive remaining, got %v", got)
	}

	// SIOCOUTQNSD error classification.
	for _, err := range []error{unix.EACCES, unix.EPERM, unix.ENOTTY} {
		if !isOutqnsdUnsupportedErr(err) {
			t.Fatalf("expected %v to be classified as unsupported", err)
		}
	}
	for _, err := range []error{unix.EAGAIN, unix.EINVAL, errors.New("other")} {
		if isOutqnsdUnsupportedErr(err) {
			t.Fatalf("expected %v NOT to be classified as unsupported", err)
		}
	}
}

func TestDpiEvasionIsBenignRestoreErr(t *testing.T) {
	benign := []error{
		net.ErrClosed,
		errors.New("raw-control tcp 198.51.100.1:443: use of closed network connection"),
		errors.New("read: connection reset by peer"),
		syscall.ECONNRESET,
		unix.ECONNRESET,
		syscall.EBADF,
		syscall.EPIPE,
		syscall.ENOTCONN,
	}
	for _, err := range benign {
		if !isBenignRestoreErr(err) {
			t.Fatalf("expected %v to be treated as benign restore error", err)
		}
	}
	if isBenignRestoreErr(nil) {
		t.Fatal("expected nil NOT to be treated as benign restore error")
	}
	if isBenignRestoreErr(syscall.EINVAL) {
		t.Fatal("expected EINVAL NOT to be treated as benign restore error")
	}
}

func TestDpiEvasionBoundedMemfdPoolClosesExcess(t *testing.T) {
	drainSharedDecoyMemfdPool()
	defer drainSharedDecoyMemfdPool()

	// Fill pool to exact capacity dpiEvasionMemfdPoolCap.
	for i := 0; i < dpiEvasionMemfdPoolCap; i++ {
		b := &sharedDecoyBuffer{
			mem:    make([]byte, dpiEvasionMemfdPoolSize),
			size:   64,
			memfd:  1000 + i, // sentinel; never closed while pooled
			pipe:   [2]int{-1, -1},
			pooled: true,
		}
		b.release()
	}
	if len(sharedDecoyMemfdPool) != dpiEvasionMemfdPoolCap {
		t.Fatalf("expected pool len %d, got %d", dpiEvasionMemfdPoolCap, len(sharedDecoyMemfdPool))
	}

	// Excess buffer must be closed (memfd reset to -1) instead of leaking or blocking.
	excess := &sharedDecoyBuffer{
		mem:    nil, // avoid munmap on synthetic buffer
		size:   64,
		memfd:  -1,
		pipe:   [2]int{-1, -1},
		pooled: true,
	}
	// Release with a real-sized slice isn't safe to munmap unless mmap'd, so verify
	// pool capacity directly and test excess discard path via memfd=-1 check.
	excess.release()
	if len(sharedDecoyMemfdPool) != dpiEvasionMemfdPoolCap {
		t.Fatalf("expected pool len capped at %d, got %d", dpiEvasionMemfdPoolCap, len(sharedDecoyMemfdPool))
	}
	if excess.size != 0 || excess.memfd != -1 {
		t.Fatalf("expected excess buffer closed/reset, got size=%d memfd=%d", excess.size, excess.memfd)
	}

	// Verify real mmap excess buffer closes cleanly without panicking or leaking.
	if fd, err := unix.MemfdCreate("test-decoy-cap", unix.MFD_CLOEXEC); err == nil {
		if err := unix.Ftruncate(fd, int64(dpiEvasionMemfdPoolSize)); err == nil {
			if mem, err := unix.Mmap(fd, 0, dpiEvasionMemfdPoolSize, unix.PROT_READ|unix.PROT_WRITE, unix.MAP_SHARED); err == nil {
				realExcess := &sharedDecoyBuffer{
					mem:    mem,
					size:   32,
					memfd:  fd,
					pipe:   [2]int{-1, -1},
					pooled: true,
				}
				realExcess.release()
				if realExcess.memfd != -1 || realExcess.mem != nil {
					t.Fatalf("expected real excess memfd buffer closed, got fd=%d memNil=%t", realExcess.memfd, realExcess.mem == nil)
				}
			} else {
				_ = unix.Close(fd)
			}
		} else {
			_ = unix.Close(fd)
		}
	}
}

type fakeRawConn struct{}

func (fakeRawConn) Control(f func(fd uintptr)) error   { return nil }
func (fakeRawConn) Read(f func(fd uintptr) bool) error { return nil }
func (fakeRawConn) Write(f func(fd uintptr) bool) error { return nil }

func TestDpiEvasionWaitLoopsPromptOnDeadlineAndClose(t *testing.T) {
	// Expired deadline returns promptly with os.ErrDeadlineExceeded.
	start := time.Now()
	ok, err := waitNotSentEmptyWithPollDeadline(fakeRawConn{}, time.Second, 16*time.Millisecond, start.Add(-time.Millisecond), nil)
	if ok || !errors.Is(err, os.ErrDeadlineExceeded) {
		t.Fatalf("expected deadline exceeded, got ok=%v err=%v", ok, err)
	}
	if elapsed := time.Since(start); elapsed > 100*time.Millisecond {
		t.Fatalf("expected prompt return on expired deadline, took %v", elapsed)
	}

	// Closed socket returns promptly with net.ErrClosed.
	start = time.Now()
	ok, err = waitNotSentEmptyWithPollDeadline(fakeRawConn{}, time.Second, 16*time.Millisecond, time.Time{}, func() bool { return true })
	if ok || !errors.Is(err, net.ErrClosed) {
		t.Fatalf("expected net.ErrClosed, got ok=%v err=%v", ok, err)
	}
	if elapsed := time.Since(start); elapsed > 100*time.Millisecond {
		t.Fatalf("expected prompt return on closed conn, took %v", elapsed)
	}

	// Short deadline caps settle sleep in waitDecoyFlushedWithPollDeadline.
	start = time.Now()
	ok, err = waitDecoyFlushedWithPollDeadline(fakeRawConn{}, 200*time.Millisecond, 16*time.Millisecond, start, start.Add(25*time.Millisecond), nil)
	if ok || !errors.Is(err, os.ErrDeadlineExceeded) {
		t.Fatalf("expected deadline exceeded during settle, got ok=%v err=%v", ok, err)
	}
	if elapsed := time.Since(start); elapsed > 150*time.Millisecond {
		t.Fatalf("expected settle sleep capped by short deadline, took %v", elapsed)
	}
}

func TestDpiEvasionPollBackoffCapAndSettleRemainder(t *testing.T) {
	if dpiEvasionPollInterval > time.Millisecond {
		t.Fatalf("expected first poll sleep <= 1ms, got %v", dpiEvasionPollInterval)
	}
	for _, rtt := range []time.Duration{0, 2 * time.Millisecond, 20 * time.Millisecond, 80 * time.Millisecond, 1200 * time.Millisecond} {
		capD := rttPollBackoffCap(rtt)
		if capD < dpiEvasionPollInterval || capD > 16*time.Millisecond {
			t.Fatalf("rtt=%v: expected backoff cap in [1ms, 16ms], got %v", rtt, capD)
		}
	}
	if got := normalizePollCap(100 * time.Millisecond); got != 16*time.Millisecond {
		t.Fatalf("expected normalizePollCap(100ms)=16ms, got %v", got)
	}

	t0 := time.Unix(1000, 0)
	if rem := settleRemaining(50*time.Millisecond, t0, t0.Add(18*time.Millisecond)); rem != 32*time.Millisecond {
		t.Fatalf("expected remaining 32ms, got %v", rem)
	}
	if rem := settleRemaining(50*time.Millisecond, t0, t0.Add(60*time.Millisecond)); rem != 0 {
		t.Fatalf("expected remaining 0 when drain exceeds settle, got %v", rem)
	}
}

func TestDpiEvasionRTTSettleFloorAndDecoyQueueDrain(t *testing.T) {
	dpiEvasionSettleMu.Lock()
	origTable := dpiEvasionSettleTable
	dpiEvasionSettleTable = make(map[settleKey]*settleState)
	dpiEvasionSettleMu.Unlock()
	defer func() {
		dpiEvasionSettleMu.Lock()
		dpiEvasionSettleTable = origTable
		dpiEvasionSettleMu.Unlock()
	}()

	cellKey := settleKey{iface: "rmnet0", netType: "cellular", drop: "ttl"}
	wifiKey := settleKey{iface: "wlan0", netType: "wifi", drop: "ttl"}
	rtt := 160 * time.Millisecond

	for i := 0; i < 20; i++ {
		recordSettleSuccessForKey(cellKey)
		recordSettleSuccessForKey(wifiKey)
	}
	cellFloor := rttSettleFloorForKey(rtt, cellKey)
	wifiFloor := rttSettleFloorForKey(rtt, wifiKey)
	cellSettle := rttSettleDurationForKey(rtt, cellKey)
	wifiSettle := rttSettleDurationForKey(rtt, wifiKey)

	if cellSettle < cellFloor || cellSettle <= dpiEvasionSettleMin {
		t.Fatalf("expected cellular settle >= %v (and > %v), got %v", cellFloor, dpiEvasionSettleMin, cellSettle)
	}
	if wifiSettle < wifiFloor || wifiSettle <= dpiEvasionSettleMin {
		t.Fatalf("expected wifi settle >= %v (and > %v), got %v", wifiFloor, dpiEvasionSettleMin, wifiSettle)
	}

	base := tcpBaseline{bytesAcked: 1000}
	if decoyQueueDrained(nil, base, true, 128) {
		t.Fatalf("nil TCP_INFO must not report queue drained")
	}
	if decoyQueueDrained(&unix.TCPInfo{State: bpfTcpClose, Notsent_bytes: 0}, base, true, 128) {
		t.Fatalf("closed socket must not report queue drained")
	}
	if decoyQueueDrained(&unix.TCPInfo{State: bpfTcpEstablished, Notsent_bytes: 64, Bytes_acked: 1000}, base, true, 128) {
		t.Fatalf("unsent bytes without acked progress must not report queue drained")
	}
	if !decoyQueueDrained(&unix.TCPInfo{State: bpfTcpEstablished, Notsent_bytes: 0, Bytes_acked: 1000}, base, true, 128) {
		t.Fatalf("Notsent_bytes==0 on established socket must report queue drained")
	}
	if !decoyQueueDrained(&unix.TCPInfo{State: bpfTcpEstablished, Notsent_bytes: 64, Bytes_acked: 1128}, base, true, 128) {
		t.Fatalf("Bytes_acked >= base+decoyLen must report queue drained")
	}
}

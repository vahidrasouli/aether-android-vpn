//go:build linux

package internet

import (
	"context"
	"io"
	"net"
	"testing"
	"time"
)

func BenchmarkDpiEvasionPlannerDecision(b *testing.B) {
	dc := newTTLCache(dpiEvasionDropCacheMax)
	dpiEvasionPlanner.reset()
	host := "198.51.100.77"
	_, iface, netType := currentNetContext()
	pKey := makePlannerKey(iface, netType, host, false)
	for i := 0; i < 3; i++ {
		dpiEvasionPlanner.recordOutcome(pKey, plannerStrategyDecoy, plannerOutcomeWin)
	}
	b.ReportAllocs()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		drop, _, _ := dc.pickDropWithHopsForSNIMode(host, "example.com", "auto", 10, false, true, true)
		if drop == "" {
			b.Fatal("empty drop")
		}
	}
}

func BenchmarkDpiEvasionDecoyPoolPick(b *testing.B) {
	r := newDecoySNIRotator(nil)
	key := makeDecoyPoolKey("wlan0", "wifi", "198.51.100.88")
	b.Run("auto_rotate", func(b *testing.B) {
		b.ReportAllocs()
		b.ResetTimer()
		for i := 0; i < b.N; i++ {
			chosen, _ := r.pick(key, "", true)
			if chosen == "" {
				b.Fatal("empty chosen")
			}
		}
	})
	b.Run("user_sni", func(b *testing.B) {
		b.ReportAllocs()
		b.ResetTimer()
		for i := 0; i < b.N; i++ {
			chosen, _ := r.pick(key, "example.com", false)
			if chosen == "" {
				b.Fatal("empty chosen")
			}
		}
	})
}

func BenchmarkDpiEvasionClientHelloParse(b *testing.B) {
	hs := buildSyntheticClientHelloBody("example.com", true, true, 128)
	single := wrapTLSRecord(0x03, hs)
	split := wrapTLSRecordsSplit(hs, 17, 53, 97)

	b.Run("single_record", func(b *testing.B) {
		var p clientHelloStreamParser
		b.ReportAllocs()
		b.ResetTimer()
		for i := 0; i < b.N; i++ {
			p.reset()
			st, _, _, _ := p.Feed(single)
			if st != streamComplete {
				b.Fatalf("unexpected status: %v", st)
			}
		}
	})
	b.Run("multi_record_split", func(b *testing.B) {
		var p clientHelloStreamParser
		b.ReportAllocs()
		b.ResetTimer()
		for i := 0; i < b.N; i++ {
			p.reset()
			st, _, _, _ := p.Feed(split)
			if st != streamComplete {
				b.Fatalf("unexpected status: %v", st)
			}
		}
	})
}

func BenchmarkDpiEvasionExpDialRaceColdStart(b *testing.B) {
	r := newDpiExpDialRace()
	_ = currentDpiLogLevel()
	prevLvl := dpiEvasionLogLevelVal.Load()
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	defer dpiEvasionLogLevelVal.Store(prevLvl)
	dialFn := func(ctx context.Context, addr string) (net.Conn, error) {
		return nil, nil
	}
	b.ReportAllocs()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		_, _, _ = r.dial(context.Background(), false, "198.51.100.1", "198.51.100.1:443", plannerStateColdStart, false, dialFn)
	}
}

func BenchmarkDpiEvasionExpReusePool(b *testing.B) {
	pool := newDpiExpReusePool(5 * time.Second)
	_ = currentDpiLogLevel()
	prevLvl := dpiEvasionLogLevelVal.Load()
	dpiEvasionLogLevelVal.Store(dpiLogWarn)
	defer dpiEvasionLogLevelVal.Store(prevLvl)
	now := time.Now()
	b.ReportAllocs()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		_, _ = pool.take(false, "wlan0|wifi", "198.51.100.1", "198.51.100.1:443", "dns.auto.chatgpt.com", 1, now)
	}
}

func BenchmarkDpiEvasionExpKernelDrain(b *testing.B) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		b.Fatal(err)
	}
	defer ln.Close()
	go func() {
		conn, err := ln.Accept()
		if err != nil {
			return
		}
		defer conn.Close()
		buf := make([]byte, 256)
		for {
			if _, err := conn.Read(buf); err != nil {
				return
			}
		}
	}()
	cli, err := net.DialTimeout("tcp", ln.Addr().String(), time.Second)
	if err != nil {
		b.Fatal(err)
	}
	defer cli.Close()
	sc := unwrapSyscallConn(cli)
	raw, err := sc.SyscallConn()
	if err != nil {
		b.Fatal(err)
	}
	k := &dpiExpKernelDrain{}
	_ = currentDpiLogLevel()
	prevLvl := dpiEvasionLogLevelVal.Load()
	prevWriter := dpiEvasionDiagWriter.Load()
	var discard io.Writer = io.Discard
	dpiEvasionDiagWriter.Store(&discard)
	dpiEvasionLogLevelVal.Store(dpiLogDebug)
	defer func() {
		dpiEvasionLogLevelVal.Store(prevLvl)
		dpiEvasionDiagWriter.Store(prevWriter)
	}()
	b.ReportAllocs()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		_, _ = k.wait(true, raw, 10*time.Millisecond, 5*time.Millisecond, time.Now(), time.Now().Add(time.Second), nil, tcpBaseline{}, false, 0)
	}
}

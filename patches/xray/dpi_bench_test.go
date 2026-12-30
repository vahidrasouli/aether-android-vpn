//go:build linux

package internet

import "testing"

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

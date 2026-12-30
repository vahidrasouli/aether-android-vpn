//go:build linux

package internet

import (
	"bytes"
	"testing"
)

func FuzzDpiEvasionClientHelloStream(f *testing.F) {
	// Seed corpus from existing synthetic builders.
	hsBasic := buildSyntheticClientHelloBody("example.com", true, false, 0)
	hsECH := buildSyntheticClientHelloBody("sub.example.com", true, true, 64)
	hsNoSNI := buildSyntheticClientHelloBody("", false, false, 16)
	single := wrapTLSRecord(0x03, hsBasic)
	multi := wrapTLSRecordsSplit(hsECH, 11, 47, 89)
	coalesced := append(append([]byte(nil), single...), []byte("trailing-app-data")...)

	f.Add(single, 0)
	f.Add(multi, 1)
	f.Add(multi, 7)
	f.Add(coalesced, 13)
	f.Add(wrapTLSRecord(0x01, hsNoSNI), 3)
	f.Add([]byte("GET / HTTP/1.1\r\nHost: example.com\r\n\r\n"), 5)
	f.Add([]byte{0x16, 0x03, 0x01, 0x00}, 1)

	f.Fuzz(func(t *testing.T, data []byte, splitStep int) {
		orig := append([]byte(nil), data...)

		// Whole-buffer pass.
		var pWhole clientHelloStreamParser
		stWhole, _, consWhole, metaWhole := pWhole.Feed(data)
		if !bytes.Equal(data, orig) {
			t.Fatalf("parser mutated input slice")
		}
		if consWhole < 0 || consWhole > len(data) {
			t.Fatalf("consumed out of bounds: %d len=%d", consWhole, len(data))
		}
		if stWhole == streamComplete {
			if metaWhole.streamBytes != consWhole {
				t.Fatalf("streamBytes=%d != consumed=%d", metaWhole.streamBytes, consWhole)
			}
			if metaWhole.hasSNI && (metaWhole.sniStart < 0 || metaWhole.sniEnd > metaWhole.streamBytes || metaWhole.sniStart >= metaWhole.sniEnd) {
				t.Fatalf("invalid SNI span [%d,%d) streamBytes=%d", metaWhole.sniStart, metaWhole.sniEnd, metaWhole.streamBytes)
			}
		}

		// Chunked pass: result must match whole-buffer pass (split/multi-record/coalesced byte-exact fail-open).
		step := splitStep
		if step < 0 {
			step = -step
		}
		step = (step % 23) + 1

		var pChunk clientHelloStreamParser
		totalConsumed := 0
		var stChunk streamParseStatus
		var metaChunk streamHelloMeta
		for off := 0; off < len(data); off += step {
			end := off + step
			if end > len(data) {
				end = len(data)
			}
			st, _, cons, meta := pChunk.Feed(data[off:end])
			if cons < 0 || cons > end-off {
				t.Fatalf("chunk consumed out of bounds: %d chunk=%d", cons, end-off)
			}
			totalConsumed += cons
			stChunk = st
			metaChunk = meta
			if st != streamNeedMore {
				break
			}
		}
		if !bytes.Equal(data, orig) {
			t.Fatalf("chunked parser mutated input slice")
		}
		if len(data) > 0 && stWhole != stChunk {
			t.Fatalf("split status mismatch: whole=%v chunked=%v step=%d", stWhole, stChunk, step)
		}
		if stWhole == streamComplete && stChunk == streamComplete {
			if metaWhole.streamBytes != metaChunk.streamBytes || totalConsumed != metaWhole.streamBytes {
				t.Fatalf("split streamBytes mismatch: whole=%d chunked=%d totalConsumed=%d",
					metaWhole.streamBytes, metaChunk.streamBytes, totalConsumed)
			}
			if metaWhole.hasSNI != metaChunk.hasSNI || metaWhole.sniStart != metaChunk.sniStart || metaWhole.sniEnd != metaChunk.sniEnd {
				t.Fatalf("split SNI mismatch: whole=(%v,%d,%d) chunked=(%v,%d,%d)",
					metaWhole.hasSNI, metaWhole.sniStart, metaWhole.sniEnd,
					metaChunk.hasSNI, metaChunk.sniStart, metaChunk.sniEnd)
			}
		}
	})
}

func FuzzDpiEvasionDecoySpec(f *testing.F) {
	// Seed corpus from TestDpiEvasionParseDpiEvasionSpec.
	seeds := []string{
		"off",
		"mode=decoy_sni;sni=chatgpt.com;ttl=10",
		"mode=decoy_sni;sni=auto;ttl=auto",
		"mode=decoy_sni;sni=dns.auto.chatgpt.com;ttl=10",
		"mode=decoy_sni;sni=dns.chatgpt.com;ttl=10",
		"mode=decoy_sni;sni=chatgpt.com;ttl=10;dns=1",
		"auto.chatgpt.com",
		"dns.auto.chatgpt.com",
		"strict.swap.17.example.com",
		"mode=decoy_sni;sni=chatgpt.com;ttl=12;method=get;drop=ipopt",
		"hex.1603010004aabbccdd",
		"mode=decoy_sni;sni=0x1603010004aabbccdd;method=hex",
		"embed.ipopt.chatgpt.com",
		"oob.0,_,0",
		"ttl.1,10",
		"mode=oob;spec=0,_,0",
		"mode=ttl;spec=0",
		"mode=decoy_sni;sni=192.168.1.1",
		"clienthello.auto.chatgpt.com",
		"fullhello.12.chatgpt.com",
		"mode=decoy_sni;sni=chatgpt.com;method=clienthello",
		"mode=decoy_sni;sni=chatgpt.com;method=fullhello",
		"dns.auto.chatgpt.com;settle_floor_ms=1;settle_rtt_pct=99",
		"auto",
		"dns.auto.auto",
	}
	for _, s := range seeds {
		f.Add(s)
	}

	f.Fuzz(func(t *testing.T, raw string) {
		cfg1, err1 := parseDpiEvasionSpec(raw)
		cfg2, err2 := parseDpiEvasionSpec(raw)
		if (err1 == nil) != (err2 == nil) {
			t.Fatalf("nondeterministic error for %q: err1=%v err2=%v", raw, err1, err2)
		}
		if (cfg1 == nil) != (cfg2 == nil) {
			t.Fatalf("nondeterministic nil config for %q", raw)
		}
		if err1 != nil || cfg1 == nil {
			return
		}
		if cfg1.ttl < 0 || cfg1.ttl > 255 {
			t.Fatalf("ttl out of range [0..255]: %d for %q", cfg1.ttl, raw)
		}
	})
}

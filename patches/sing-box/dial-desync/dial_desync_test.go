//go:build linux

package dialer

import (
	"bytes"
	"encoding/binary"
	"testing"
)

func TestParseDialDesyncSpec(t *testing.T) {
	if cfg, err := parseDialDesyncSpec("off"); err != nil || cfg != nil {
		t.Fatalf("expected nil for off, got cfg=%v err=%v", cfg, err)
	}
	cfg, err := parseDialDesyncSpec("mode=decoy_sni;sni=chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.mode != dialDesyncDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != 10 {
		t.Fatalf("unexpected decoy_sni config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=auto;ttl=auto")
	if err != nil || cfg == nil || cfg.sni != dialDesyncDefaultSni || cfg.ttl != dialDesyncDefaultTtl {
		t.Fatalf("unexpected auto decoy_sni config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=decoy_sni;sni=dns.auto.chatgpt.com;ttl=10")
	if err != nil || cfg == nil || cfg.sni != "chatgpt.com" || cfg.ttl != 10 || !cfg.legacyDnsIgnored || cfg.drop != "auto" {
		t.Fatalf("unexpected dns.auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("dns.auto.chatgpt.com")
	if err != nil || cfg == nil || cfg.mode != dialDesyncDecoySni || cfg.sni != "chatgpt.com" || cfg.ttl != dialDesyncDefaultTtl || !cfg.legacyDnsIgnored {
		t.Fatalf("unexpected direct dns.auto.chatgpt.com config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("strict.swap.17.example.com")
	if err != nil || cfg == nil || !cfg.strict || cfg.method != "swap" || cfg.ttl != 17 || cfg.sni != "example.com" {
		t.Fatalf("unexpected strict.swap.17 config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("oob.0,_,0")
	if err != nil || cfg == nil || cfg.mode != dialDesyncTcpOob || len(cfg.steps) != 3 || !cfg.steps[1].passthrough {
		t.Fatalf("unexpected shorthand oob config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("ttl.1,10")
	if err != nil || cfg == nil || cfg.mode != dialDesyncTtl || len(cfg.steps) != 2 || cfg.steps[0].value != 1 || cfg.steps[1].value != 10 {
		t.Fatalf("unexpected shorthand ttl config: %+v err=%v", cfg, err)
	}
	cfg, err = parseDialDesyncSpec("mode=oob;spec=0,_,0")
	if err != nil || cfg == nil || cfg.mode != dialDesyncTcpOob || len(cfg.steps) != 3 || !cfg.steps[1].passthrough {
		t.Fatalf("unexpected oob config: %+v err=%v", cfg, err)
	}
	if _, err := parseDialDesyncSpec("mode=ttl;spec=0"); err == nil {
		t.Fatalf("expected error for ttl=0")
	}
	if _, err := parseDialDesyncSpec("mode=decoy_sni;sni=192.168.1.1"); err == nil {
		t.Fatalf("expected error for raw IP decoy domain")
	}
}

func TestBuildDecoySwapPlan(t *testing.T) {
	sni := []byte("example.org")
	sniExt := make([]byte, 9+len(sni))
	binary.BigEndian.PutUint16(sniExt[0:2], 0)
	binary.BigEndian.PutUint16(sniExt[2:4], uint16(5+len(sni)))
	binary.BigEndian.PutUint16(sniExt[4:6], uint16(3+len(sni)))
	sniExt[6] = 0
	binary.BigEndian.PutUint16(sniExt[7:9], uint16(len(sni)))
	copy(sniExt[9:], sni)

	padding := make([]byte, 24)
	exts := append(sniExt, padding...)

	body := make([]byte, 0, 128)
	body = append(body, 0x03, 0x03)             // version
	body = append(body, make([]byte, 32)...)    // random
	body = append(body, 0x00)                   // session id len
	body = append(body, 0x00, 0x02, 0x13, 0x01) // cipher suites
	body = append(body, 0x01, 0x00)             // compression
	extLen := make([]byte, 2)
	binary.BigEndian.PutUint16(extLen, uint16(len(exts)))
	body = append(body, extLen...)
	body = append(body, exts...)

	hs := make([]byte, 4+len(body))
	hs[0] = tlsHandshakeClientHello
	hs[1] = byte(len(body) >> 16)
	hs[2] = byte(len(body) >> 8)
	hs[3] = byte(len(body))
	copy(hs[4:], body)

	rec := make([]byte, 5+len(hs))
	rec[0] = tlsRecordHandshake
	rec[1], rec[2] = 0x03, 0x01
	binary.BigEndian.PutUint16(rec[3:5], uint16(len(hs)))
	copy(rec[5:], hs)

	realPart, decoyPart, tailPart, ok := buildDecoySwapPlan(rec, "chatgpt.com")
	if !ok {
		t.Fatalf("expected decoy swap plan to succeed")
	}
	if len(realPart) != len(decoyPart) {
		t.Fatalf("realPart (%d) and decoyPart (%d) length mismatch", len(realPart), len(decoyPart))
	}
	if !bytes.Contains(decoyPart, []byte("chatgpt.com")) {
		t.Fatalf("decoyPart does not contain decoy SNI")
	}
	if len(tailPart) == 0 {
		t.Fatalf("expected trailing record bytes")
	}
}

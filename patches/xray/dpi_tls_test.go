//go:build linux

package internet

import (
	"bytes"
	"encoding/binary"
	"net"
	"testing"
	"time"
)
func buildTestClientHello(sni string, sidLen int) []byte {
	sniBytes := []byte(sni)
	sniExt := make([]byte, 9+len(sniBytes))
	binary.BigEndian.PutUint16(sniExt[0:2], 0)
	binary.BigEndian.PutUint16(sniExt[2:4], uint16(5+len(sniBytes)))
	binary.BigEndian.PutUint16(sniExt[4:6], uint16(3+len(sniBytes)))
	sniExt[6] = 0
	binary.BigEndian.PutUint16(sniExt[7:9], uint16(len(sniBytes)))
	copy(sniExt[9:], sniBytes)

	padding := make([]byte, 24)
	exts := append(sniExt, padding...)

	body := make([]byte, 0, 160)
	body = append(body, 0x03, 0x03) // version
	body = append(body, make([]byte, 32)...)
	body = append(body, byte(sidLen))
	if sidLen > 0 {
		body = append(body, bytes.Repeat([]byte{0x42}, sidLen)...)
	}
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
	return rec
}

func TestDpiEvasionBuildDecoySwapPlanLengthPreserving(t *testing.T) {
	// Shorter decoy SNI ("a.co" vs "example.org") must pad with spare extension, not ".aaa".
	rec := buildTestClientHello("example.org", 32)
	realPart, decoyPart, tailPart, ok := buildDecoySwapPlan(rec, "a.co")
	if !ok {
		t.Fatalf("expected decoy swap plan (shorter SNI) to succeed")
	}
	if len(realPart) != len(decoyPart) {
		t.Fatalf("realPart (%d) and decoyPart (%d) length mismatch", len(realPart), len(decoyPart))
	}
	if !bytes.Contains(decoyPart, []byte("a.co")) || bytes.Contains(decoyPart, []byte("a.co.a")) {
		t.Fatalf("expected clean shorter decoy SNI without .aaa padding")
	}
	if _, _, validSni := findTlsSniSpan(decoyPart); !validSni {
		t.Fatalf("decoy ClientHello SNI extension became invalid after swap")
	}
	if len(tailPart) == 0 {
		t.Fatalf("expected trailing record bytes")
	}

	// Longer decoy SNI ("sub.example.com" vs "x.io") must shrink session ID cleanly.
	recShort := buildTestClientHello("x.io", 32)
	realPart2, decoyPart2, _, ok2 := buildDecoySwapPlan(recShort, "sub.example.com")
	if !ok2 {
		t.Fatalf("expected decoy swap plan (longer SNI) to succeed")
	}
	if len(realPart2) != len(decoyPart2) {
		t.Fatalf("realPart2 (%d) and decoyPart2 (%d) length mismatch", len(realPart2), len(decoyPart2))
	}
	if !bytes.Contains(decoyPart2, []byte("sub.example.com")) {
		t.Fatalf("decoyPart2 missing longer decoy SNI")
	}
	if _, _, validSni := findTlsSniSpan(decoyPart2); !validSni {
		t.Fatalf("decoy ClientHello SNI extension became invalid after session-ID shrink")
	}
}

func TestDpiEvasionBuildRequestAndHexPlans(t *testing.T) {
	rec := buildTestClientHello("example.org", 16)
	getPlan, ok := buildDecoyPlan(rec, "get", "chatgpt.com", nil, nil)
	if !ok || getPlan.how != "get" || !bytes.HasPrefix(getPlan.decoy, []byte("GET / HTTP/1.1\r\nHost: chatgpt.com\r\n")) {
		t.Fatalf("unexpected get plan: ok=%v how=%s", ok, getPlan.how)
	}
	if len(getPlan.real) != len(getPlan.decoy) {
		t.Fatalf("get plan length mismatch: real=%d decoy=%d", len(getPlan.real), len(getPlan.decoy))
	}

	postPlan, ok := buildDecoyPlan(rec, "post", "chatgpt.com", nil, nil)
	if !ok || postPlan.how != "post" || !bytes.HasPrefix(postPlan.decoy, []byte("POST /api HTTP/1.1\r\nHost: chatgpt.com\r\n")) {
		t.Fatalf("unexpected post plan: ok=%v how=%s", ok, postPlan.how)
	}

	rawHex := []byte{0x16, 0x03, 0x01, 0x00, 0x04, 0xaa, 0xbb, 0xcc, 0xdd}
	hexPlan, ok := buildDecoyPlan(rec, "hex", "hex", rawHex, nil)
	if !ok || hexPlan.how != "hex" || len(hexPlan.real) != len(rawHex) || len(hexPlan.decoy) != len(rawHex) {
		t.Fatalf("unexpected hex plan: ok=%v how=%s real=%d decoy=%d", ok, hexPlan.how, len(hexPlan.real), len(hexPlan.decoy))
	}
}

func TestDpiEvasionSecondHelloDetection(t *testing.T) {
	rec := buildTestClientHello("example.org", 0)
	if at := secondHelloAt(rec); at != 0 {
		t.Fatalf("expected offset 0 for bare ClientHello, got %d", at)
	}
	ccs := []byte{0x14, 0x03, 0x03, 0x00, 0x01, 0x01}
	if !isChangeCipherSpec(ccs) {
		t.Fatalf("expected CCS record detection")
	}
	if at := secondHelloAt(append(ccs, rec...)); at != 6 {
		t.Fatalf("expected offset 6 after CCS, got %d", at)
	}
}

func buildTestServerHello(sid []byte) []byte {
	body := make([]byte, 0, 40+len(sid))
	body = append(body, 0x03, 0x03) // legacy version
	body = append(body, make([]byte, 32)...)
	body = append(body, byte(len(sid)))
	body = append(body, sid...)
	body = append(body, 0x13, 0x01, 0x00) // cipher suite + compression

	hs := make([]byte, 4+len(body))
	hs[0] = tlsHandshakeServerHello
	hs[1] = byte(len(body) >> 16)
	hs[2] = byte(len(body) >> 8)
	hs[3] = byte(len(body))
	copy(hs[4:], body)

	rec := make([]byte, 5+len(hs))
	rec[0] = tlsRecordHandshake
	rec[1], rec[2] = 0x03, 0x03
	binary.BigEndian.PutUint16(rec[3:5], uint16(len(hs)))
	copy(rec[5:], hs)
	return rec
}

func TestDpiEvasionTlsSessionIdAndInspectServerHello(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(8)
	defer func() { dpiEvasionDropCache = origCache }()

	decoySid := bytes.Repeat([]byte{0xAB}, 16)
	realSid := bytes.Repeat([]byte{0x42}, 16)
	shDecoy := buildTestServerHello(decoySid)
	if got, ok := tlsSessionID(shDecoy, tlsHandshakeServerHello); !ok || !bytes.Equal(got, decoySid) {
		t.Fatalf("expected extracted decoy sid, got ok=%t len=%d", ok, len(got))
	}

	c1, c2 := net.Pipe()
	defer c1.Close()
	defer c2.Close()

	// Echoing decoy session ID marks reached and lowers cached TTL.
	conn := &decoySniConn{Conn: c1, host: "198.51.100.1", sni: "chatgpt.com", ttl: 10, drop: "ttl"}
	att := &decoyAttempt{host: "198.51.100.1", sni: "chatgpt.com", drop: "ttl", ttl: 10, decoySid: decoySid, realSid: realSid}
	conn.inspectServerHello(shDecoy, att)
	if !conn.reached.Load() {
		t.Fatalf("expected decoy reach detection when ServerHello echoes decoy session ID")
	}
	if _, ttl := dpiEvasionDropCache.pick("198.51.100.1", "auto", 10, false); ttl != 9 {
		t.Fatalf("expected TTL adjusted to 9 after decoy reached, got %d", ttl)
	}

	// Echoing real session ID must NOT mark decoy as reached.
	conn2 := &decoySniConn{Conn: c1, host: "198.51.100.2", sni: "chatgpt.com", ttl: 10, drop: "ttl"}
	att2 := &decoyAttempt{host: "198.51.100.2", sni: "chatgpt.com", drop: "ttl", ttl: 10, decoySid: decoySid, realSid: realSid}
	conn2.inspectServerHello(buildTestServerHello(realSid), att2)
	if conn2.reached.Load() {
		t.Fatalf("did not expect decoy reach detection when ServerHello echoes real session ID")
	}
}

func TestDpiEvasionFreshHelloSpansIncludesKeyShareExt51(t *testing.T) {
	hello, err := smallDecoyHello("chatgpt.com")
	if err != nil {
		t.Fatalf("smallDecoyHello failed: %v", err)
	}
	spans := freshHelloSpans(hello)
	// Must contain random (32B), session_id, AND at least one key_share (ext 51) entry.
	if len(spans) < 3 {
		t.Fatalf("expected >= 3 fresh spans (random, session_id, key_share ext 51), got %d", len(spans))
	}
	foundKeyShare := false
	p, end := helloExtensionsOffsets(hello)
	for q := p + 2; q+tlsExtensionHeaderSize <= end; q += tlsExtensionHeaderSize + int(binary.BigEndian.Uint16(hello[q+2:q+4])) {
		if binary.BigEndian.Uint16(hello[q:q+2]) != 51 {
			continue
		}
		extStart := q + tlsExtensionHeaderSize
		extEnd := extStart + int(binary.BigEndian.Uint16(hello[q+2:q+4]))
		for _, sp := range spans {
			if sp[0] >= extStart && sp[1] <= extEnd {
				foundKeyShare = true
				break
			}
		}
	}
	if !foundKeyShare {
		t.Fatalf("expected freshHelloSpans to include TLS extension 51 (key_share)")
	}
}

type captureWriteConn struct {
	net.Conn
	writes [][]byte
}

func (c *captureWriteConn) Write(p []byte) (int, error) {
	cp := make([]byte, len(p))
	copy(cp, p)
	c.writes = append(c.writes, cp)
	return len(p), nil
}

func (c *captureWriteConn) Close() error { return nil }

func buildTestClientHelloWithPQKeyShareBeforeSNI(sni string, sidLen, pqLen int) []byte {
	sniBytes := []byte(sni)
	sniExt := make([]byte, 9+len(sniBytes))
	binary.BigEndian.PutUint16(sniExt[0:2], 0)
	binary.BigEndian.PutUint16(sniExt[2:4], uint16(5+len(sniBytes)))
	binary.BigEndian.PutUint16(sniExt[4:6], uint16(3+len(sniBytes)))
	sniExt[6] = 0
	binary.BigEndian.PutUint16(sniExt[7:9], uint16(len(sniBytes)))
	copy(sniExt[9:], sniBytes)

	pqExt := make([]byte, 4+pqLen)
	binary.BigEndian.PutUint16(pqExt[0:2], 51) // key_share
	binary.BigEndian.PutUint16(pqExt[2:4], uint16(pqLen))

	exts := append(pqExt, sniExt...)

	body := make([]byte, 0, 160+len(exts))
	body = append(body, 0x03, 0x03) // version
	body = append(body, make([]byte, 32)...)
	body = append(body, byte(sidLen))
	body = append(body, make([]byte, sidLen)...)
	body = append(body, 0x00, 0x02, 0x13, 0x01) // cipher suites
	body = append(body, 0x01, 0x00)             // compression
	body = append(body, byte(len(exts)>>8), byte(len(exts)))
	body = append(body, exts...)

	hs := make([]byte, 4+len(body))
	hs[0] = 0x01 // ClientHello
	hs[1] = byte(len(body) >> 16)
	hs[2] = byte(len(body) >> 8)
	hs[3] = byte(len(body))
	copy(hs[4:], body)

	rec := make([]byte, 5+len(hs))
	rec[0] = 0x16
	rec[1], rec[2] = 0x03, 0x01
	rec[3] = byte(len(hs) >> 8)
	rec[4] = byte(len(hs))
	copy(rec[5:], hs)
	return rec
}

func TestDpiEvasionFragmentClientHelloSNISplitByteExact(t *testing.T) {
	origCache := dpiEvasionDropCache
	dpiEvasionDropCache = newTTLCache(16)
	defer func() { dpiEvasionDropCache = origCache }()

	cases := []struct {
		name  string
		sni   string
		hello []byte
	}{
		{name: "standard", sni: "chatgpt.com", hello: buildTestClientHello("chatgpt.com", 32)},
		{name: "pq_keyshare_before_sni", sni: "chatgpt.com", hello: buildTestClientHelloWithPQKeyShareBeforeSNI("chatgpt.com", 32, 1600)},
		{name: "short_sni", sni: "a.co", hello: buildTestClientHello("a.co", 32)},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			sniIdx := bytes.Index(tc.hello, []byte(tc.sni))
			if sniIdx < 0 {
				t.Fatalf("test ClientHello missing SNI %q", tc.sni)
			}
			sniStart, sniEnd, ok := clientHelloSNISpan(tc.hello)
			if !ok || sniStart != sniIdx || sniEnd != sniIdx+len(tc.sni) {
				t.Fatalf("unexpected SNI span: ok=%t got=[%d,%d) want=[%d,%d)", ok, sniStart, sniEnd, sniIdx, sniIdx+len(tc.sni))
			}
			cuts, _, _, ok := clientHelloSNICuts(tc.hello, fragMaxSNISegments)
			if !ok || len(cuts) == 0 {
				t.Fatalf("expected >=1 SNI cut for %q", tc.sni)
			}
			prev := sniStart
			for _, cut := range cuts {
				if cut <= prev || cut >= sniEnd {
					t.Fatalf("cut=%d not strictly inside (%d, %d)", cut, prev, sniEnd)
				}
				prev = cut
			}

			capConn := &captureWriteConn{}
			c := &decoySniConn{
				Conn:     capConn,
				host:     "104.18.32.55",
				sni:      tc.sni,
				openedAt: time.Now(),
			}
			written, err := c.sendFragmentedClientHello(tc.hello, 0, 14)
			if err != nil {
				t.Fatalf("sendFragmentedClientHello error: %v", err)
			}
			if written != len(tc.hello) {
				t.Fatalf("expected Write len=%d, got %d", len(tc.hello), written)
			}
			if c.txBytes.Load() != int64(len(tc.hello)) {
				t.Fatalf("expected txBytes=%d after frag send, got %d", len(tc.hello), c.txBytes.Load())
			}
			wantSegs := len(cuts) + 1
			if len(capConn.writes) != wantSegs {
				t.Fatalf("expected %d separate TLS record writes, got %d", wantSegs, len(capConn.writes))
			}
			var reassembled []byte
			for i, rec := range capConn.writes {
				if len(rec) <= tlsRecordHeaderSize || rec[0] != tlsRecordHandshake {
					t.Fatalf("record %d invalid TLS handshake header: len=%d type=%#x", i, len(rec), rec[0])
				}
				rLen := int(binary.BigEndian.Uint16(rec[3:5]))
				if tlsRecordHeaderSize+rLen != len(rec) {
					t.Fatalf("record %d length mismatch: header=%d actual=%d", i, rLen, len(rec)-tlsRecordHeaderSize)
				}
				reassembled = append(reassembled, rec[tlsRecordHeaderSize:]...)
			}
			origBody := tc.hello[tlsRecordHeaderSize:]
			if !bytes.Equal(reassembled, origBody) {
				t.Fatalf("reassembled fragmented ClientHello body mismatch: got %d bytes, want %d", len(reassembled), len(origBody))
			}

			// Subsequent Write() calls (both slow path and fastPath) accumulate txBytes so worked() can pass on frag.
			c.handshakeConfirmed.Store(true)
			extra := bytes.Repeat([]byte{0x42}, dpiEvasionConfirmedMinTxBytes)
			if _, err := c.Write(extra); err != nil {
				t.Fatalf("unexpected post-frag Write error: %v", err)
			}
			c.fastPath.Store(true)
			if _, err := c.Write([]byte("more")); err != nil {
				t.Fatalf("unexpected fastPath Write error: %v", err)
			}
			wantTx := int64(len(tc.hello) + len(extra) + 4)
			if c.txBytes.Load() != wantTx {
				t.Fatalf("expected accumulated txBytes=%d, got %d", wantTx, c.txBytes.Load())
			}
			c.rxBytes.Store(dpiEvasionConfirmedMinRxBytes)
			if !c.maybeRecordWorked(c.attempt.Load(), "tls_sustained_progress") {
				t.Fatalf("expected frag conn with real tx+rx progress to record worked()")
			}
		})
	}

	// Verify wrap_bypass host-window throttling suppresses duplicate spam in same window.
	dpiEvasionBypassLogMu.Lock()
	clear(dpiEvasionBypassLog)
	dpiEvasionBypassLogMu.Unlock()
	if !shouldLogHostWindow("wrap_bypass", "104.18.32.55", "short_confirmed_close") {
		t.Fatalf("first wrap_bypass log for host must be emitted")
	}
	if shouldLogHostWindow("wrap_bypass", "104.18.32.55", "short_confirmed_close") {
		t.Fatalf("duplicate wrap_bypass log for same host/window must be suppressed")
	}
	if !shouldLogHostWindow("wrap_bypass", "104.18.32.56", "short_confirmed_close") {
		t.Fatalf("wrap_bypass log for different host must be emitted")
	}
}

func TestDpiEvasionTcpSegmentedClientHelloByteExact(t *testing.T) {
	sni := "chatgpt.com"
	hello := buildTestClientHelloWithPQKeyShareBeforeSNI(sni, 32, 1600)
	sniIdx := bytes.Index(hello, []byte(sni))
	if sniIdx < 0 {
		t.Fatalf("test ClientHello missing SNI %q", sni)
	}
	capConn := &captureWriteConn{}
	c := &decoySniConn{
		Conn:     capConn,
		host:     "104.18.32.55",
		sni:      sni,
		openedAt: time.Now(),
	}
	written, err := c.sendTcpSegmentedClientHello(hello, 0, 14, 0)
	if err != nil {
		t.Fatalf("sendTcpSegmentedClientHello error: %v", err)
	}
	if written != len(hello) {
		t.Fatalf("expected written=%d, got %d", len(hello), written)
	}
	if c.txBytes.Load() != int64(len(hello)) {
		t.Fatalf("expected txBytes=%d, got %d", len(hello), c.txBytes.Load())
	}
	if len(capConn.writes) < 2 {
		t.Fatalf("expected multiple raw TCP segments, got %d", len(capConn.writes))
	}
	var joined []byte
	for _, seg := range capConn.writes {
		joined = append(joined, seg...)
	}
	if !bytes.Equal(joined, hello) {
		t.Fatalf("raw TCP segmented ClientHello mismatch: got %d bytes, want %d", len(joined), len(hello))
	}
	if att := c.attempt.Load(); att == nil || att.drop != "frag_tcp" {
		t.Fatalf("expected attempt.drop=frag_tcp, got %+v", att)
	}
}

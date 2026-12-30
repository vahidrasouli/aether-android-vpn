//go:build linux

package internet

import (
	"bufio"
	"bytes"
	"crypto/rand"
	"crypto/tls"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"net"
	"time"

	"golang.org/x/sys/unix"
)
type decoyPlan struct {
	real, decoy, tail []byte
	how, why          string
}

func buildDecoyPlan(data []byte, method, decoySni string, rawHex []byte, fresh [][2]int) (decoyPlan, bool) {
	return buildDecoyPlanWithFP(data, method, decoySni, rawHex, fresh, defaultDecoyTemplateProfile())
}

func buildDecoyPlanWithFP(data []byte, method, decoySni string, rawHex []byte, fresh [][2]int, fp decoyTemplateProfile) (decoyPlan, bool) {
	start, end, found := findTlsSniSpan(data)
	if !found {
		return decoyPlan{why: "first write is not a complete TLS ClientHello with SNI"}, false
	}
	switch method {
	case "hello":
		p := buildHelloPlanWithFP(data, start, end, decoySni, fp)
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
	return buildHelloPlanWithFP(data, start, end, decoySni, defaultDecoyTemplateProfile())
}

func buildHelloPlanWithFP(data []byte, start, end int, decoySni string, fp decoyTemplateProfile) decoyPlan {
	decoy, err := freshDecoyHelloWithProfile(decoySni, fp)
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
// Handshake records strictly across the outer SNI hostname with zero decoy
// bytes, preserving the exact inner handshake byte stream. Returns nil when
// outer SNI is absent so ECH / no-SNI hellos are never cut at an arbitrary
// body midpoint.
func fragmentClientHelloRecords(data []byte) (records [][]byte, cuts []int, sniStart, sniEnd int, sniOK bool) {
	if len(data) <= tlsRecordHeaderSize+16 || data[0] != tlsRecordHandshake {
		return nil, nil, 0, 0, false
	}
	cuts, sniStart, sniEnd, sniOK = clientHelloSNICuts(data, fragMaxSNISegments)
	if !sniOK {
		return nil, nil, 0, 0, false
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
	if !sniOK {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		ech := c.streamHasMeta.Load() && c.streamMeta.hasECH
		reason := "no_sni"
		if ech {
			reason = "no_sni_ech"
		}
		c.logCoverageEvent(ech, false, reason, "passthrough")
		n, err := c.writeAllUnderlying(hello)
		if err != nil {
			return skip + n, err
		}
		return len(p), nil
	}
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
// record headers, zero decoy bytes) at ascending cuts strictly inside the outer
// SNI hostname. Returns nil when outer SNI is absent so ECH / no-SNI hellos are
// never cut at an arbitrary body midpoint.
func segmentClientHelloRaw(data []byte) (segs [][]byte, cuts []int, sniStart, sniEnd int, sniOK bool) {
	if len(data) <= tlsRecordHeaderSize+16 || data[0] != tlsRecordHandshake {
		return nil, nil, 0, 0, false
	}
	cuts, sniStart, sniEnd, sniOK = clientHelloSNICuts(data, fragMaxSNISegments)
	if !sniOK {
		return nil, nil, 0, 0, false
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
	if !sniOK {
		c.coveragePassthrough.Store(true)
		c.fastPath.Store(true)
		ech := c.streamHasMeta.Load() && c.streamMeta.hasECH
		reason := "no_sni"
		if ech {
			reason = "no_sni_ech"
		}
		c.logCoverageEvent(ech, false, reason, "passthrough")
		n, err := c.writeAllUnderlying(hello)
		if err != nil {
			return skip + n, err
		}
		return len(p), nil
	}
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

func smallDecoyHelloWithProfile(name string, fp decoyTemplateProfile) ([]byte, error) {
	alpn := fp.alpn
	if len(alpn) == 0 {
		alpn = []string{"http/1.1"}
	}
	curves := fp.curves
	if len(curves) == 0 {
		curves = []tls.CurveID{tls.X25519}
	}
	client, server := net.Pipe()
	defer server.Close()
	go func() {
		c := tls.Client(client, &tls.Config{
			ServerName:         name,
			InsecureSkipVerify: true,
			CurvePreferences:   curves,
			NextProtos:         alpn,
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

func smallDecoyHello(name string) ([]byte, error) {
	return smallDecoyHelloWithProfile(name, defaultDecoyTemplateProfile())
}

func freshDecoyHello(name string) ([]byte, error) {
	return freshDecoyHelloWithProfile(name, defaultDecoyTemplateProfile())
}

func freshDecoyHelloWithProfile(name string, fp decoyTemplateProfile) ([]byte, error) {
	cacheKey := name
	if fp.id != "" && fp.id != defaultDecoyTemplateProfile().id {
		cacheKey = name + "|" + fp.id
	}
	v, ok := dpiEvasionHelloCache.Load(cacheKey)
	if !ok {
		h, err := smallDecoyHelloWithProfile(name, fp)
		if err != nil {
			return nil, err
		}
		v, _ = dpiEvasionHelloCache.LoadOrStore(cacheKey, &helloTemplate{hello: h, fresh: freshHelloSpans(h)})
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
			if p+tlsSniNameLenOffset+2 > min(extEnd, limit) {
				return 0, 0, false
			}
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

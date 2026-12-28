//go:build linux

package internet

import (
	"encoding/binary"
	"sync"
	"time"
)

const (
	dpiStreamMaxRecordLen   = 18432
	dpiStreamMaxRecords     = 8
	dpiStreamMaxFlightBytes = 65536
	dpiStreamCollectTimeout = 300 * time.Millisecond
	dpiStreamPoolBufCap     = 4096

	dpiStreamTLSMajor = 3
	dpiStreamTLSMinV  = 1
	dpiStreamTLSMaxV  = 3

	dpiStreamExtSNI  = 0x0000
	dpiStreamExtALPN = 0x0010
	dpiStreamExtECH  = 0xfe0d

	dpiStreamMinHelloBodyLen = 2 + 32 + 1 + 2 + 1 // legacy_ver(2) + random(32) + sid_len(1) + cs_len(2) + cm_len(1)
)

type streamParseStatus int

const (
	streamNeedMore streamParseStatus = iota
	streamComplete
	streamNonTLS
	streamInvalid
)

type streamParseReason string

const (
	streamReasonOK             streamParseReason = "ok"
	streamReasonNonTLS         streamParseReason = "non_tls"
	streamReasonInvalid        streamParseReason = "invalid"
	streamReasonOversize       streamParseReason = "oversize"
	streamReasonCollectTimeout streamParseReason = "collect_timeout"
)

type streamHelloMeta struct {
	streamBytes int
	recordCount int
	sniStart    int
	sniEnd      int
	hasSNI      bool
	hasECH      bool
	hasALPN     bool
}

type streamRecordSpan struct {
	payloadStart    int
	payloadEnd      int
	rawPayloadStart int
}

type streamOuterState int

const (
	streamOuterExpectHeader streamOuterState = iota
	streamOuterRecordPayload
	streamOuterDone
)

type streamInnerState int

const (
	hsStateType streamInnerState = iota
	hsStateLen
	hsStateFixed
	hsStateSIDLen
	hsStateSID
	hsStateCSLen
	hsStateCS
	hsStateCMLen
	hsStateCM
	hsStateExtLen
	hsStateExtHeader
	hsStateExtBody
	hsStateSNIListLen
	hsStateSNIEntryHeader
	hsStateSNIEntryBody
	hsStateDone
)

// clientHelloStreamParser is a pure, zero-I/O, zero-logging incremental TLS
// ClientHello parser. It never re-parses previous chunks, never mutates input,
// and never retains SNI strings or hostname bytes.
type clientHelloStreamParser struct {
	outer        streamOuterState
	inner        streamInnerState
	recHdr       [tlsRecordHeaderSize]byte
	recHdrPos    int
	recRemaining int
	recordCount  int
	records      [dpiStreamMaxRecords]streamRecordSpan
	rawTotal     int
	payloadTotal int

	scratch      [4]byte
	scratchPos   int
	hsRemaining  int
	skipLeft     int
	extRemaining int
	extType      uint16
	extLen       int
	sniListLeft  int
	sniNameType  byte
	sniNameLeft  int

	sniPayloadStart int
	sniPayloadEnd   int
	meta            streamHelloMeta
}

func (p *clientHelloStreamParser) reset() {
	*p = clientHelloStreamParser{}
}

func (p *clientHelloStreamParser) finish(status streamParseStatus, reason streamParseReason, consumed int) (streamParseStatus, streamParseReason, int, streamHelloMeta) {
	p.outer = streamOuterDone
	p.inner = hsStateDone
	return status, reason, consumed, p.meta
}

func (p *clientHelloStreamParser) mapPayloadToRaw(payloadOff int) int {
	for i := 0; i < p.recordCount; i++ {
		r := p.records[i]
		if payloadOff >= r.payloadStart && payloadOff < r.payloadEnd {
			return r.rawPayloadStart + (payloadOff - r.payloadStart)
		}
	}
	return payloadOff
}

// Feed advances the parser over chunk without mutating chunk.
// On streamComplete, consumed is the byte offset within chunk right after the
// ClientHello raw-stream boundary (meta.streamBytes).
func (p *clientHelloStreamParser) Feed(chunk []byte) (status streamParseStatus, reason streamParseReason, consumed int, meta streamHelloMeta) {
	if p.outer == streamOuterDone {
		return streamInvalid, streamReasonInvalid, 0, p.meta
	}
	pos := 0
	for pos < len(chunk) {
		if p.outer == streamOuterExpectHeader {
			b := chunk[pos]
			if p.recordCount == 0 && p.recHdrPos == 0 && b != tlsRecordHandshake {
				return p.finish(streamNonTLS, streamReasonNonTLS, pos)
			}
			p.recHdr[p.recHdrPos] = b
			p.recHdrPos++
			pos++
			p.rawTotal++
			if p.rawTotal > dpiStreamMaxFlightBytes {
				return p.finish(streamInvalid, streamReasonOversize, pos)
			}
			if p.recHdrPos < tlsRecordHeaderSize {
				continue
			}
			p.recHdrPos = 0
			recType := p.recHdr[0]
			major := p.recHdr[1]
			minor := p.recHdr[2]
			recLen := int(binary.BigEndian.Uint16(p.recHdr[3:5]))
			if recType != tlsRecordHandshake || major != dpiStreamTLSMajor || minor < dpiStreamTLSMinV || minor > dpiStreamTLSMaxV {
				return p.finish(streamInvalid, streamReasonInvalid, pos)
			}
			if recLen <= 0 || recLen > dpiStreamMaxRecordLen {
				return p.finish(streamInvalid, streamReasonInvalid, pos)
			}
			if p.recordCount >= dpiStreamMaxRecords {
				return p.finish(streamInvalid, streamReasonInvalid, pos)
			}
			if p.rawTotal+recLen > dpiStreamMaxFlightBytes {
				return p.finish(streamInvalid, streamReasonOversize, pos)
			}
			p.records[p.recordCount] = streamRecordSpan{
				payloadStart:    p.payloadTotal,
				payloadEnd:      p.payloadTotal + recLen,
				rawPayloadStart: p.rawTotal,
			}
			p.recordCount++
			p.recRemaining = recLen
			p.outer = streamOuterRecordPayload
			continue
		}

		// streamOuterRecordPayload
		take := len(chunk) - pos
		if take > p.recRemaining {
			take = p.recRemaining
		}
		used, st, rsn := p.feedPayload(chunk[pos : pos+take])
		pos += used
		p.rawTotal += used
		p.payloadTotal += used
		p.recRemaining -= used
		if st == streamComplete {
			p.meta.streamBytes = p.rawTotal
			p.meta.recordCount = p.recordCount
			if p.meta.hasSNI {
				p.meta.sniStart = p.mapPayloadToRaw(p.sniPayloadStart)
				p.meta.sniEnd = p.mapPayloadToRaw(p.sniPayloadEnd-1) + 1
			}
			return p.finish(streamComplete, streamReasonOK, pos)
		}
		if st != streamNeedMore {
			return p.finish(st, rsn, pos)
		}
		if p.recRemaining == 0 {
			p.outer = streamOuterExpectHeader
		}
	}
	return streamNeedMore, "", pos, p.meta
}

func (p *clientHelloStreamParser) feedPayload(data []byte) (used int, status streamParseStatus, reason streamParseReason) {
	i := 0
	for i < len(data) {
		switch p.inner {
		case hsStateType:
			b := data[i]
			i++
			if b != tlsHandshakeClientHello {
				return i, streamInvalid, streamReasonInvalid
			}
			p.scratchPos = 0
			p.inner = hsStateLen

		case hsStateLen:
			n := copy(p.scratch[p.scratchPos:3], data[i:])
			p.scratchPos += n
			i += n
			if p.scratchPos < 3 {
				continue
			}
			hsLen := int(p.scratch[0])<<16 | int(p.scratch[1])<<8 | int(p.scratch[2])
			if hsLen < dpiStreamMinHelloBodyLen {
				return i, streamInvalid, streamReasonInvalid
			}
			if tlsHandshakeHeaderSize+hsLen > dpiStreamMaxFlightBytes {
				return i, streamInvalid, streamReasonOversize
			}
			p.hsRemaining = hsLen
			p.skipLeft = 2 + 32 // legacy_version + random
			p.inner = hsStateFixed

		case hsStateFixed:
			n := p.consumeSkip(data[i:])
			i += n
			if p.skipLeft == 0 {
				p.inner = hsStateSIDLen
			}

		case hsStateSIDLen:
			if p.hsRemaining < 1 {
				return i, streamInvalid, streamReasonInvalid
			}
			sidLen := int(data[i])
			i++
			p.hsRemaining--
			if sidLen > 32 || sidLen > p.hsRemaining {
				return i, streamInvalid, streamReasonInvalid
			}
			p.skipLeft = sidLen
			p.inner = hsStateSID

		case hsStateSID:
			n := p.consumeSkip(data[i:])
			i += n
			if p.skipLeft == 0 {
				p.scratchPos = 0
				p.inner = hsStateCSLen
			}

		case hsStateCSLen:
			n := p.consumeScratch(data[i:], 2)
			i += n
			if p.scratchPos < 2 {
				continue
			}
			csLen := int(binary.BigEndian.Uint16(p.scratch[:2]))
			if csLen == 0 || csLen&1 != 0 || csLen > p.hsRemaining {
				return i, streamInvalid, streamReasonInvalid
			}
			p.skipLeft = csLen
			p.inner = hsStateCS

		case hsStateCS:
			n := p.consumeSkip(data[i:])
			i += n
			if p.skipLeft == 0 {
				p.inner = hsStateCMLen
			}

		case hsStateCMLen:
			if p.hsRemaining < 1 {
				return i, streamInvalid, streamReasonInvalid
			}
			cmLen := int(data[i])
			i++
			p.hsRemaining--
			if cmLen == 0 || cmLen > p.hsRemaining {
				return i, streamInvalid, streamReasonInvalid
			}
			p.skipLeft = cmLen
			p.inner = hsStateCM

		case hsStateCM:
			n := p.consumeSkip(data[i:])
			i += n
			if p.skipLeft == 0 {
				if p.hsRemaining == 0 {
					return i, streamComplete, streamReasonOK
				}
				if p.hsRemaining < 2 {
					return i, streamInvalid, streamReasonInvalid
				}
				p.scratchPos = 0
				p.inner = hsStateExtLen
			}

		case hsStateExtLen:
			n := p.consumeScratch(data[i:], 2)
			i += n
			if p.scratchPos < 2 {
				continue
			}
			extLen := int(binary.BigEndian.Uint16(p.scratch[:2]))
			if extLen != p.hsRemaining {
				return i, streamInvalid, streamReasonInvalid
			}
			if extLen == 0 {
				return i, streamComplete, streamReasonOK
			}
			p.extRemaining = extLen
			p.scratchPos = 0
			p.inner = hsStateExtHeader

		case hsStateExtHeader:
			if p.extRemaining < 4 {
				return i, streamInvalid, streamReasonInvalid
			}
			n := p.consumeScratch(data[i:], 4)
			i += n
			if p.scratchPos < 4 {
				continue
			}
			p.extType = binary.BigEndian.Uint16(p.scratch[:2])
			p.extLen = int(binary.BigEndian.Uint16(p.scratch[2:4]))
			p.extRemaining -= 4
			if p.extLen > p.extRemaining {
				return i, streamInvalid, streamReasonInvalid
			}
			switch p.extType {
			case dpiStreamExtECH:
				p.meta.hasECH = true
			case dpiStreamExtALPN:
				p.meta.hasALPN = true
			}
			if p.extType == dpiStreamExtSNI && p.extLen > 0 {
				if p.extLen < 2 {
					return i, streamInvalid, streamReasonInvalid
				}
				p.scratchPos = 0
				p.inner = hsStateSNIListLen
			} else if p.extLen == 0 {
				if p.extRemaining == 0 && p.hsRemaining == 0 {
					return i, streamComplete, streamReasonOK
				}
				p.scratchPos = 0
				p.inner = hsStateExtHeader
			} else {
				p.skipLeft = p.extLen
				p.inner = hsStateExtBody
			}

		case hsStateExtBody:
			n := p.consumeSkipExt(data[i:])
			i += n
			if p.skipLeft == 0 {
				if p.extRemaining == 0 && p.hsRemaining == 0 {
					return i, streamComplete, streamReasonOK
				}
				p.scratchPos = 0
				p.inner = hsStateExtHeader
			}

		case hsStateSNIListLen:
			n := p.consumeScratchExt(data[i:], 2)
			i += n
			if p.scratchPos < 2 {
				continue
			}
			listLen := int(binary.BigEndian.Uint16(p.scratch[:2]))
			if listLen != p.extLen-2 {
				return i, streamInvalid, streamReasonInvalid
			}
			p.sniListLeft = listLen
			if p.sniListLeft == 0 {
				if p.extRemaining == 0 && p.hsRemaining == 0 {
					return i, streamComplete, streamReasonOK
				}
				p.scratchPos = 0
				p.inner = hsStateExtHeader
				continue
			}
			p.scratchPos = 0
			p.inner = hsStateSNIEntryHeader

		case hsStateSNIEntryHeader:
			if p.sniListLeft < 3 {
				return i, streamInvalid, streamReasonInvalid
			}
			n := p.consumeScratchExt(data[i:], 3)
			i += n
			if p.scratchPos < 3 {
				continue
			}
			p.sniNameType = p.scratch[0]
			nameLen := int(binary.BigEndian.Uint16(p.scratch[1:3]))
			p.sniListLeft -= 3
			if nameLen > p.sniListLeft {
				return i, streamInvalid, streamReasonInvalid
			}
			if p.sniNameType == 0 && nameLen > 0 && !p.meta.hasSNI {
				// Current payload offset of the first hostname byte.
				curPayload := p.payloadTotal + i
				p.sniPayloadStart = curPayload
				p.sniPayloadEnd = curPayload + nameLen
				p.meta.hasSNI = true
			}
			if nameLen == 0 {
				if p.sniListLeft == 0 {
					if p.extRemaining == 0 && p.hsRemaining == 0 {
						return i, streamComplete, streamReasonOK
					}
					p.scratchPos = 0
					p.inner = hsStateExtHeader
				} else {
					p.scratchPos = 0
					p.inner = hsStateSNIEntryHeader
				}
				continue
			}
			p.sniNameLeft = nameLen
			p.inner = hsStateSNIEntryBody

		case hsStateSNIEntryBody:
			n := len(data) - i
			if n > p.sniNameLeft {
				n = p.sniNameLeft
			}
			i += n
			p.sniNameLeft -= n
			p.sniListLeft -= n
			p.extRemaining -= n
			p.hsRemaining -= n
			if p.sniNameLeft == 0 {
				if p.sniListLeft == 0 {
					if p.extRemaining == 0 && p.hsRemaining == 0 {
						return i, streamComplete, streamReasonOK
					}
					p.scratchPos = 0
					p.inner = hsStateExtHeader
				} else {
					p.scratchPos = 0
					p.inner = hsStateSNIEntryHeader
				}
			}

		case hsStateDone:
			return i, streamComplete, streamReasonOK
		}
	}
	return i, streamNeedMore, ""
}

func (p *clientHelloStreamParser) consumeSkip(data []byte) int {
	n := len(data)
	if n > p.skipLeft {
		n = p.skipLeft
	}
	if n > p.hsRemaining {
		n = p.hsRemaining
	}
	p.skipLeft -= n
	p.hsRemaining -= n
	return n
}

func (p *clientHelloStreamParser) consumeSkipExt(data []byte) int {
	n := p.consumeSkip(data)
	p.extRemaining -= n
	return n
}

func (p *clientHelloStreamParser) consumeScratch(data []byte, want int) int {
	need := want - p.scratchPos
	if need > len(data) {
		need = len(data)
	}
	copy(p.scratch[p.scratchPos:p.scratchPos+need], data[:need])
	p.scratchPos += need
	p.hsRemaining -= need
	return need
}

func (p *clientHelloStreamParser) consumeScratchExt(data []byte, want int) int {
	n := p.consumeScratch(data, want)
	p.extRemaining -= n
	return n
}

// classifyStreamCoverage maps Phase A streamHelloMeta to the single-source
// coverage decision for Phase A2 (no second ClientHello parse).
func classifyStreamCoverage(meta streamHelloMeta) (reason, action string) {
	switch {
	case meta.hasECH && meta.hasSNI:
		return "ech_outer", "decoy"
	case meta.hasECH && !meta.hasSNI:
		return "no_sni_ech", "passthrough"
	case !meta.hasSNI:
		return "no_sni", "passthrough"
	default:
		return "", "decoy"
	}
}

// --- Pooled first-flight buffer ---

var dpiStreamBufPool = sync.Pool{
	New: func() any {
		b := make([]byte, 0, dpiStreamPoolBufCap)
		return &b
	},
}

func getStreamBuf() *[]byte {
	bp := dpiStreamBufPool.Get().(*[]byte)
	*bp = (*bp)[:0]
	return bp
}

func putStreamBuf(bp *[]byte) {
	if bp == nil {
		return
	}
	b := *bp
	// Zero full backing capacity before returning to pool (no stale hello/SNI bytes retained).
	if cap(b) > 0 && cap(b) <= dpiStreamMaxFlightBytes {
		full := b[:cap(b)]
		clear(full)
		*bp = full[:0]
		dpiStreamBufPool.Put(bp)
		return
	}
	if cap(b) > 0 {
		clear(b[:cap(b)])
	}
	*bp = nil
}

package io.aethervpn.android

import io.aethervpn.android.core.SingBoxConfigParser
import io.aethervpn.android.core.SingBoxUriEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SingBoxUriEditorTest {

    @Test
    fun vless_roundTrip_preservesUntouchedParamsAndEditsFields() {
        val raw = "vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443" +
            "?encryption=none&security=reality&sni=cdn.example.com&fp=chrome" +
            "&pbk=PUBKEY123&sid=abcd&type=ws&path=%2Fws&flow=xtls-rprx-vision&spx=%2F#Edge%20Node"

        val parsed = SingBoxUriEditor.parse(raw)
        assertTrue(parsed.supported)
        assertEquals("VLESS", parsed.protocolLabel)
        assertEquals("198.51.100.10", parsed.server)
        assertEquals(443, parsed.port)
        assertEquals("11111111-2222-3333-4444-555555555555", parsed.uuidOrPassword)
        assertEquals("xtls-rprx-vision", parsed.flow)
        assertEquals("reality", parsed.security)
        assertEquals("PUBKEY123", parsed.realityPublicKey)
        assertEquals("abcd", parsed.realityShortId)

        val edited = parsed.copy(
            remark = "HK 07",
            server = "203.0.113.7",
            port = 8443,
            sni = "new-sni.example.org",
            pathOrServiceName = "/v2"
        )
        val serialized = SingBoxUriEditor.serialize(edited)
        val reparsed = SingBoxUriEditor.parse(serialized)
        assertEquals("HK 07", reparsed.remark)
        assertEquals("203.0.113.7", reparsed.server)
        assertEquals(8443, reparsed.port)
        assertEquals("new-sni.example.org", reparsed.sni)
        assertEquals("/v2", reparsed.pathOrServiceName)
        assertEquals("11111111-2222-3333-4444-555555555555", reparsed.uuidOrPassword)
        assertEquals("PUBKEY123", reparsed.realityPublicKey)
        assertEquals("none", reparsed.extraQueryParams["encryption"])
        assertEquals("/", reparsed.extraQueryParams["spx"])
        assertTrue(SingBoxConfigParser.parse(serialized).isSuccess)
    }

    @Test
    fun trojan_roundTrip_preservesPasswordAndTransport() {
        val raw = "trojan://secretPass@example.com:443?type=grpc&serviceName=myGrpc&security=tls&sni=example.com&alpn=h2#Trojan%201"
        val parsed = SingBoxUriEditor.parse(raw)
        assertTrue(parsed.supported)
        assertEquals("Trojan", parsed.protocolLabel)
        assertEquals("secretPass", parsed.uuidOrPassword)
        assertEquals("grpc", parsed.network)
        assertEquals("myGrpc", parsed.pathOrServiceName)

        val serialized = SingBoxUriEditor.serialize(
            parsed.copy(server = "1.2.3.4", port = 2053, sni = "alt.example.com", pathOrServiceName = "grpc2")
        )
        val reparsed = SingBoxUriEditor.parse(serialized)
        assertEquals("1.2.3.4", reparsed.server)
        assertEquals(2053, reparsed.port)
        assertEquals("alt.example.com", reparsed.sni)
        assertEquals("grpc2", reparsed.pathOrServiceName)
        assertEquals("secretPass", reparsed.uuidOrPassword)
        assertEquals("h2", reparsed.alpn)
        assertTrue(SingBoxConfigParser.parse(serialized).isSuccess)
    }

    @Test
    fun hysteria2_roundTrip_editsQuicAndPreservesObfs() {
        val raw = "hy2://hy2pass@hy.example.com:443?sni=hy.example.com&obfs=salamander&obfs-password=obfspw&upmbps=50&downmbps=200#HY2"
        val parsed = SingBoxUriEditor.parse(raw)
        assertTrue(parsed.supported)
        assertTrue(parsed.isQuicProtocol)
        assertEquals("50", parsed.upMbps)
        assertEquals("200", parsed.downMbps)
        assertEquals("salamander", parsed.obfs)

        val serialized = SingBoxUriEditor.serialize(
            parsed.copy(server = "9.9.9.9", port = 4443, upMbps = "100", downMbps = "500")
        )
        val reparsed = SingBoxUriEditor.parse(serialized)
        assertEquals("9.9.9.9", reparsed.server)
        assertEquals(4443, reparsed.port)
        assertEquals("100", reparsed.upMbps)
        assertEquals("500", reparsed.downMbps)
        assertEquals("salamander", reparsed.obfs)
        assertEquals("obfspw", reparsed.obfsPassword)
        assertTrue(SingBoxConfigParser.parse(serialized).isSuccess)
    }

    @Test
    fun rawJson_returnsUnsupportedForStructuredMode() {
        val parsed = SingBoxUriEditor.parse("{\"type\":\"vless\",\"server\":\"1.1.1.1\"}")
        assertFalse(parsed.supported)
        assertEquals("JSON", parsed.protocolLabel)
    }
}

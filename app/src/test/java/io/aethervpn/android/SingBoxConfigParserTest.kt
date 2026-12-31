package io.aethervpn.android.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SingBoxConfigParserTest {

    @Test
    fun parsesVlessRealityVision() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443" +
            "?type=tcp&security=reality&pbk=pubKey123&sid=ab12&sni=www.example.com&fp=chrome&flow=xtls-rprx-vision#MyReality"
        val parsed = SingBoxConfigParser.parse(uri).getOrThrow()
        assertEquals("VLESS", parsed.protocol)
        assertEquals("MyReality", parsed.name)
        assertFalse(parsed.isFullConfig)

        val out = parsed.outboundOrFullJson
        assertEquals("vless", out.getString("type"))
        assertEquals("198.51.100.10", out.getString("server"))
        assertEquals(443, out.getInt("server_port"))
        assertEquals("xtls-rprx-vision", out.getString("flow"))

        val tls = out.getJSONObject("tls")
        assertTrue(tls.getBoolean("enabled"))
        assertEquals("www.example.com", tls.getString("server_name"))
        assertEquals("pubKey123", tls.getJSONObject("reality").getString("public_key"))
        assertEquals("ab12", tls.getJSONObject("reality").getString("short_id"))
        assertEquals("chrome", tls.getJSONObject("utls").getString("fingerprint"))
    }

    @Test
    fun parsesVlessWsAndGrpcAndHttpUpgrade() {
        val wsUri = "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@ws.example.com:8443" +
            "?type=ws&security=tls&sni=ws.example.com&host=cdn.example.com&path=%2Fws#WSNode"
        val wsOut = SingBoxConfigParser.parse(wsUri).getOrThrow().outboundOrFullJson
        assertEquals("ws", wsOut.getJSONObject("transport").getString("type"))
        assertEquals("/ws", wsOut.getJSONObject("transport").getString("path"))
        assertEquals("cdn.example.com", wsOut.getJSONObject("transport").getJSONObject("headers").getString("Host"))

        val grpcUri = "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@grpc.example.com:443" +
            "?type=grpc&security=tls&serviceName=myGrpc#gRPCNode"
        val grpcOut = SingBoxConfigParser.parse(grpcUri).getOrThrow().outboundOrFullJson
        assertEquals("grpc", grpcOut.getJSONObject("transport").getString("type"))
        assertEquals("myGrpc", grpcOut.getJSONObject("transport").getString("service_name"))

        val httpUpUri = "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@hu.example.com:443" +
            "?type=httpupgrade&security=tls&host=hu.example.com&path=/upgrade#HUNode"
        val huOut = SingBoxConfigParser.parse(httpUpUri).getOrThrow().outboundOrFullJson
        assertEquals("httpupgrade", huOut.getJSONObject("transport").getString("type"))
        assertEquals("/upgrade", huOut.getJSONObject("transport").getString("path"))
        assertEquals("hu.example.com", huOut.getJSONObject("transport").getString("host"))
    }

    @Test
    fun parsesVmessBase64Json() {
        val json = """
            {"v":"2","ps":"VMess-NL","add":"203.0.113.5","port":"443","id":"12345678-1234-1234-1234-1234567890ab","aid":"0","scy":"auto","net":"ws","host":"nl.example.com","path":"/v2","tls":"tls","sni":"nl.example.com"}
        """.trimIndent()
        val uri = "vmess://" + Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
        val parsed = SingBoxConfigParser.parse(uri).getOrThrow()
        assertEquals("VMess", parsed.protocol)
        assertEquals("VMess-NL", parsed.name)
        val out = parsed.outboundOrFullJson
        assertEquals("vmess", out.getString("type"))
        assertEquals("203.0.113.5", out.getString("server"))
        assertEquals(443, out.getInt("server_port"))
        assertEquals("ws", out.getJSONObject("transport").getString("type"))
        assertTrue(out.getJSONObject("tls").getBoolean("enabled"))
    }

    @Test
    fun parsesTrojanUri() {
        val uri = "trojan://secretPass@trojan.example.com:443?sni=sni.example.com&allowInsecure=1#TrojanDE"
        val parsed = SingBoxConfigParser.parse(uri).getOrThrow()
        assertEquals("Trojan", parsed.protocol)
        assertEquals("TrojanDE", parsed.name)
        val out = parsed.outboundOrFullJson
        assertEquals("trojan", out.getString("type"))
        assertEquals("secretPass", out.getString("password"))
        assertTrue(out.getJSONObject("tls").getBoolean("insecure"))
        assertEquals("sni.example.com", out.getJSONObject("tls").getString("server_name"))
    }

    @Test
    fun parsesShadowsocksSip002AndLegacy() {
        val sipUser = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("aes-256-gcm:myPass123".toByteArray(Charsets.UTF_8))
        val sipUri = "ss://$sipUser@198.51.100.20:8388#SS-SIP002"
        val sipParsed = SingBoxConfigParser.parse(sipUri).getOrThrow()
        assertEquals("SS", sipParsed.protocol)
        assertEquals("SS-SIP002", sipParsed.name)
        assertEquals("shadowsocks", sipParsed.outboundOrFullJson.getString("type"))
        assertEquals("aes-256-gcm", sipParsed.outboundOrFullJson.getString("method"))
        assertEquals("myPass123", sipParsed.outboundOrFullJson.getString("password"))

        val legacyPayload = Base64.getEncoder()
            .encodeToString("chacha20-ietf-poly1305:legacyPass@198.51.100.21:9000".toByteArray(Charsets.UTF_8))
        val legacyParsed = SingBoxConfigParser.parse("ss://$legacyPayload#SS-Legacy").getOrThrow()
        assertEquals("198.51.100.21", legacyParsed.outboundOrFullJson.getString("server"))
        assertEquals(9000, legacyParsed.outboundOrFullJson.getInt("server_port"))
        assertEquals("chacha20-ietf-poly1305", legacyParsed.outboundOrFullJson.getString("method"))
    }

    @Test
    fun parsesHysteria2AndHysteria1() {
        val hy2Uri = "hy2://hy2pass@hy2.example.com:8443?sni=hy2.example.com&insecure=1&obfs=salamander&obfs-password=obfspass&upmbps=50&downmbps=100#HY2-FI"
        val hy2 = SingBoxConfigParser.parse(hy2Uri).getOrThrow()
        assertEquals("HY2", hy2.protocol)
        assertEquals("HY2-FI", hy2.name)
        val out = hy2.outboundOrFullJson
        assertEquals("hysteria2", out.getString("type"))
        assertEquals("salamander", out.getJSONObject("obfs").getString("type"))
        assertEquals(50, out.getInt("up_mbps"))
        assertEquals(100, out.getInt("down_mbps"))

        val hy1Uri = "hysteria://hy1.example.com:443?auth=authstr&upmbps=20&downmbps=80&peer=hy1.example.com#HY1"
        val hy1Res = SingBoxConfigParser.parse(hy1Uri)
        assertTrue(hy1Res.isFailure)
        assertTrue(hy1Res.exceptionOrNull()?.message.orEmpty().contains("Hysteria v1", ignoreCase = true))
    }

    @Test
    fun parsesWireGuardAndSocksAndHttp() {
        val rejected = listOf(
            "wireguard://privKeyBase64@198.51.100.30:51820?address=10.0.0.2/32&publickey=pubKeyBase64#WG-Home" to "WireGuard",
            "wg://privKeyBase64@198.51.100.30:51820?publickey=pubKeyBase64#WG-Short" to "WireGuard",
            "tuic://11111111-2222-3333-4444-555555555555:pass@tuic.example.com:443#TUIC" to "TUIC",
            "ssh://user:pass@ssh.example.com:22#SSH" to "SSH",
            "socks5://user1:pass1@127.0.0.1:1080#LocalSocks" to "SOCKS",
            "socks://127.0.0.1:1080#Socks4" to "SOCKS",
            "http://proxy.example.com:8080#HttpProxy" to "HTTP",
            "https://proxy.example.com:443#HttpsProxy" to "HTTP"
        )
        for ((uri, expectedLabel) in rejected) {
            val res = SingBoxConfigParser.parse(uri)
            assertTrue("Expected rejection for $uri", res.isFailure)
            val msg = res.exceptionOrNull()?.message.orEmpty()
            assertTrue("Expected '$expectedLabel' in error '$msg'", msg.contains(expectedLabel, ignoreCase = true))
            assertTrue("Expected 'not supported' in error '$msg'", msg.contains("not supported", ignoreCase = true))
            assertEquals("UNSUPPORTED", SingBoxConfigParser.detectProtocolBadge(uri))
        }
        assertFalse(SingBoxUriEditor.parse("tuic://uuid:pass@tuic.example.com:443#TUIC").supported)
    }

    @Test
    fun rejectsEmptyOrUnknownUri() {
        assertTrue(SingBoxConfigParser.parse("").isFailure)
        assertTrue(SingBoxConfigParser.parse("ftp://example.com").isFailure)
        assertTrue(SingBoxConfigParser.parse("{}").isFailure)
    }

    @Test
    fun shadowsocksNormalizesChacha20AndXchacha20Aliases() {
        val sipUser1 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("chacha20-poly1305:pass1".toByteArray(Charsets.UTF_8))
        val parsed1 = SingBoxConfigParser.parse("ss://$sipUser1@198.51.100.20:8388#SS-Chacha").getOrThrow()
        assertEquals("chacha20-ietf-poly1305", parsed1.outboundOrFullJson.getString("method"))

        val sipUser2 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("xchacha20-poly1305:pass2".toByteArray(Charsets.UTF_8))
        val parsed2 = SingBoxConfigParser.parse("ss://$sipUser2@198.51.100.20:8388#SS-XChacha").getOrThrow()
        assertEquals("chacha20-ietf-poly1305", parsed2.outboundOrFullJson.getString("method"))

        val sipUser3 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("  CHACHA20-POLY1305  :pass3".toByteArray(Charsets.UTF_8))
        val parsed3 = SingBoxConfigParser.parse("ss://$sipUser3@198.51.100.20:8388#SS-Trim").getOrThrow()
        assertEquals("chacha20-ietf-poly1305", parsed3.outboundOrFullJson.getString("method"))

        val sipUser4 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("2022-blake3-aes-128-gcm:key123".toByteArray(Charsets.UTF_8))
        val parsed4 = SingBoxConfigParser.parse("ss://$sipUser4@198.51.100.20:8388#SS-2022").getOrThrow()
        assertEquals("2022-blake3-aes-128-gcm", parsed4.outboundOrFullJson.getString("method"))
    }

    @Test
    fun bulkMultiLineUriParsingImportsMultipleProtocolsCleanly() {
        val vmessJson = """{"v":"2","ps":"VMess-Bulk","add":"203.0.113.5","port":"443","id":"12345678-1234-1234-1234-1234567890ab","net":"tcp"}"""
        val vmessUri = "vmess://" + Base64.getEncoder().encodeToString(vmessJson.toByteArray(Charsets.UTF_8))
        val ssUser = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("chacha20-poly1305:sspass".toByteArray(Charsets.UTF_8))

        val multiLine = """
            # Comment line should be ignored
            vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443?security=tls#VlessBulk

            $vmessUri
            ss://$ssUser@198.51.100.20:8388#SSBulk
            trojan://pass@trojan.example.com:443#TrojanBulk
            hy2://hy2pass@hy2.example.com:8443#Hy2Bulk
            wg://privKey@198.51.100.30:51820?publickey=pubKey#WgBulk
            ftp://invalid-scheme.example.com:21
        """.trimIndent()

        assertEquals("7 LINES", SingBoxConfigParser.detectProtocolBadge(multiLine))
        val bulk = SingBoxConfigParser.parseBulk(multiLine)
        assertEquals(5, bulk.parsedItems.size)
        assertEquals(2, bulk.skippedCount)
        assertEquals(listOf("VLESS", "VMess", "SS", "Trojan", "HY2"), bulk.parsedItems.map { it.second.protocol })
        assertTrue(bulk.firstError.orEmpty().contains("WireGuard", ignoreCase = true))
        assertEquals("chacha20-ietf-poly1305", bulk.parsedItems[2].second.outboundOrFullJson.getString("method"))
    }

    @Test
    fun stripsAnsiEscapeCodesFromSingBoxLogs() {
        val raw = "\u001B[33mWARN\u001B[0m[0005] \u001B[1;31mconnection reset\u001B[0m"
        assertEquals("WARN[0005] connection reset", SingBoxEngineManager.stripAnsiCodes(raw))
        assertEquals(
            "FATAL[0000] decode config",
            SingBoxEngineManager.stripAnsiCodes("\u001B[31mFATAL\u001B[0m[0000] decode config")
        )
        assertEquals("plain log line", SingBoxEngineManager.stripAnsiCodes("plain log line"))
    }

    @Test
    fun cleansSingBoxLogPrefixesToReadableLabels() {
        assertEquals(
            "[Error] connection: open connection to 1.1.1.1:443: dial tcp 82.38.31.220:8080: connect: connection refused",
            SingBoxEngineManager.cleanSingBoxLogLine(
                "\u001B[31mERROR\u001B[0m[0023] [586055002 475ms] connection: open connection to 1.1.1.1:443: dial tcp 82.38.31.220:8080: connect: connection refused"
            )
        )
        assertEquals(
            "[Warn] inbound/mixed[mixed-in]: connection reset",
            SingBoxEngineManager.cleanSingBoxLogLine("WARN[0005] [123456 12ms] inbound/mixed[mixed-in]: connection reset")
        )
    }

    @Test
    fun parsesBase64AndPlainSubscriptionPayloads() {
        val vmessJson = """{"v":"2","ps":"SubVMess","add":"203.0.113.5","port":"443","id":"12345678-1234-1234-1234-1234567890ab","net":"tcp"}"""
        val vmessUri = "vmess://" + Base64.getEncoder().encodeToString(vmessJson.toByteArray(Charsets.UTF_8))
        val plainList = """
            vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443?security=tls#SubVless
            $vmessUri
            hy2://hy2pass@hy2.example.com:8443?sni=hy2.example.com#SubHy2
        """.trimIndent()

        val plainResult = SingBoxConfigParser.parseSubscriptionPayload(plainList)
        assertEquals(3, plainResult.parsedItems.size)
        assertEquals(0, plainResult.skippedCount)

        val base64Payload = Base64.getEncoder().encodeToString(plainList.toByteArray(Charsets.UTF_8))
        val b64Result = SingBoxConfigParser.parseSubscriptionPayload(base64Payload)
        assertEquals(3, b64Result.parsedItems.size)
        assertEquals(listOf("VLESS", "VMess", "HY2"), b64Result.parsedItems.map { it.second.protocol })

        val urlSafeNoPad = Base64.getUrlEncoder().withoutPadding().encodeToString(plainList.toByteArray(Charsets.UTF_8))
        val urlSafeResult = SingBoxConfigParser.parseSubscriptionPayload(urlSafeNoPad)
        assertEquals(3, urlSafeResult.parsedItems.size)
    }

    @Test
    fun splitsWsEarlyDataFromPathIntoSingBoxFields() {
        val vlessWsEd = "vless://11111111-2222-3333-4444-555555555555@cdn.example.com:443" +
            "?type=ws&security=tls&sni=cdn.example.com&host=app.example.com&path=%2Fws%3Fed%3D2048#WS-ED"
        val out = SingBoxConfigParser.parse(vlessWsEd).getOrThrow().outboundOrFullJson
        val transport = out.getJSONObject("transport")
        assertEquals("ws", transport.getString("type"))
        assertEquals("/ws", transport.getString("path"))
        assertEquals(2048, transport.getInt("max_early_data"))
        assertEquals("Sec-WebSocket-Protocol", transport.getString("early_data_header_name"))
        assertEquals("app.example.com", transport.getJSONObject("headers").getString("Host"))

        // Root path with ?ed=2048 and extra query param preservation
        val vmessJson = """
            {"v":"2","ps":"VMess-ED","add":"203.0.113.5","port":"443","id":"12345678-1234-1234-1234-1234567890ab","aid":"0","net":"ws","host":"ws.example.com","path":"/?foo=1&ed=2048","tls":"tls"}
        """.trimIndent()
        val vmessUri = "vmess://" + Base64.getEncoder().encodeToString(vmessJson.toByteArray(Charsets.UTF_8))
        val vmessTransport = SingBoxConfigParser.parse(vmessUri).getOrThrow().outboundOrFullJson.getJSONObject("transport")
        assertEquals("/?foo=1", vmessTransport.getString("path"))
        assertEquals(2048, vmessTransport.getInt("max_early_data"))
        assertEquals("Sec-WebSocket-Protocol", vmessTransport.getString("early_data_header_name"))
    }

    @Test
    fun omitsUtlsWhenFpAbsentAndEmitsWhenExplicitFpPresentAndVlessXudp() {
        // VLESS TLS without explicit fp -> omits utls and sets packet_encoding = "xudp"
        val vlessDefault = "vless://11111111-2222-3333-4444-555555555555@vless.example.com:443?type=ws&security=tls&alpn=h2,http/1.1#VlessDefault"
        val vlessOut = SingBoxConfigParser.parse(vlessDefault).getOrThrow().outboundOrFullJson
        assertEquals("xudp", vlessOut.getString("packet_encoding"))
        assertFalse("tls.utls must be omitted when fp= is absent", vlessOut.getJSONObject("tls").has("utls"))
        val alpn = vlessOut.getJSONObject("tls").getJSONArray("alpn")
        assertEquals(listOf("h2", "http/1.1"), (0 until alpn.length()).map { alpn.getString(it) })

        // VLESS TLS with explicit fp=chrome -> emits utls.fingerprint = "chrome"
        val vlessWithFp = "vless://11111111-2222-3333-4444-555555555555@vless.example.com:443?type=ws&security=tls&fp=chrome#VlessChrome"
        val vlessWithFpOut = SingBoxConfigParser.parse(vlessWithFp).getOrThrow().outboundOrFullJson
        val vlessUtls = vlessWithFpOut.getJSONObject("tls").getJSONObject("utls")
        assertTrue(vlessUtls.getBoolean("enabled"))
        assertEquals("chrome", vlessUtls.getString("fingerprint"))

        // VMess TLS with explicit fp=firefox -> utls.fingerprint = "firefox"
        val vmessJson = """
            {"v":"2","ps":"VMess-FF","add":"203.0.113.5","port":"443","id":"12345678-1234-1234-1234-1234567890ab","aid":"0","net":"ws","host":"cdn.example.com","path":"/ws","tls":"tls","fp":"firefox"}
        """.trimIndent()
        val vmessUri = "vmess://" + Base64.getEncoder().encodeToString(vmessJson.toByteArray(Charsets.UTF_8))
        val vmessOut = SingBoxConfigParser.parse(vmessUri).getOrThrow().outboundOrFullJson
        val vmessTls = vmessOut.getJSONObject("tls")
        assertEquals("cdn.example.com", vmessTls.getString("server_name"))
        assertTrue(vmessTls.getJSONObject("utls").getBoolean("enabled"))
        assertEquals("firefox", vmessTls.getJSONObject("utls").getString("fingerprint"))

        // Trojan TLS without explicit fp -> omits utls
        val trojanUri = "trojan://secret@trojan.example.com:443?sni=trojan.example.com#TrojanDefault"
        val trojanOut = SingBoxConfigParser.parse(trojanUri).getOrThrow().outboundOrFullJson
        assertFalse("tls.utls must be omitted for trojan when fp= is absent", trojanOut.getJSONObject("tls").has("utls"))

        // Trojan TLS with explicit fp=chrome -> emits utls.fingerprint = "chrome"
        val trojanWithFpUri = "trojan://secret@trojan.example.com:443?sni=trojan.example.com&fp=chrome#TrojanChrome"
        val trojanWithFpOut = SingBoxConfigParser.parse(trojanWithFpUri).getOrThrow().outboundOrFullJson
        assertTrue(trojanWithFpOut.getJSONObject("tls").getJSONObject("utls").getBoolean("enabled"))
        assertEquals("chrome", trojanWithFpOut.getJSONObject("tls").getJSONObject("utls").getString("fingerprint"))
    }

    @Test
    fun formatsSpeedCompareLogFor512KbProbe() {
        val ok = io.aethervpn.android.core.SpeedCompareResult(
            directSocks5 = Result.success(io.aethervpn.android.core.SpeedProbeResult(524_288, 250, 2048)),
            throughTun = Result.success(io.aethervpn.android.core.SpeedProbeResult(524_288, 500, 1024))
        )
        assertEquals(
            "Speed Compare (512KB): Direct SOCKS5=2048 KB/s | Through TUN=1024 KB/s",
            SingBoxEngineManager.formatSpeedCompareLog(ok)
        )
    }

}

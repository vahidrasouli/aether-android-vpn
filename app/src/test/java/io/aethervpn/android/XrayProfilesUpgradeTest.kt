package io.aethervpn.android.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class XrayProfilesUpgradeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun richProtocolBadgeFormatsProtocolTransportAndSecurity() {
        val vlessWsTls = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=ws&security=tls&path=/ws#VLESS-WS"
        assertEquals("VLESS • WS + TLS", XrayConfigParser.formatRichProtocolBadge(vlessWsTls))

        val vlessReality = "vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443?type=tcp&security=reality&pbk=abc123&sni=www.google.com#Reality"
        assertEquals("VLESS • TCP + Reality", XrayConfigParser.formatRichProtocolBadge(vlessReality))

        val trojanGrpcTls = "trojan://secret@example.com:443?type=grpc&security=tls&serviceName=grpc#Trojan-gRPC"
        assertEquals("Trojan • gRPC + TLS", XrayConfigParser.formatRichProtocolBadge(trojanGrpcTls))

        val ssTcp = "ss://YWVzLTEyOC1nY206cGFzc3dvcmQ=@198.51.100.20:8388#SS-Node"
        assertEquals("SS • TCP", XrayConfigParser.formatRichProtocolBadge(ssTcp))
    }

    @Test
    fun countryBadgeExtractsFromTraceOrProfileName() {
        assertEquals("🇩🇪 DE", XrayConfigParser.extractCountryBadge("Server 1", lastCountry = "DE"))
        assertEquals("🇺🇸 US", XrayConfigParser.extractCountryBadge("🇺🇸 New York 01", lastCountry = null))
        assertEquals("🇳🇱 NL", XrayConfigParser.extractCountryBadge("[NL] Amsterdam Fast", lastCountry = null))
    }

    @Test
    fun subscriptionGroupingAndFilteringBySubscriptionId() {
        val dir = tempFolder.newFolder("sub_tabs")

        val manual = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#ManualNode"
        ).getOrThrow()

        val sub1Payload = """
            vless://11111111-2222-3333-4444-555555555555@198.51.100.2:443?security=tls#Sub1-A
            trojan://pass@198.51.100.3:443#Sub1-B
        """.trimIndent()
        val (sub1Profiles, _) = XrayProfileRepository.addSubscriptionPayload(
            filesDir = dir,
            rawPayload = sub1Payload,
            subscriptionId = "sub-alpha",
            subscriptionName = "AlphaSub",
            subscriptionUrl = "https://alpha.example.com/sub"
        ).getOrThrow()

        val sub2Payload = "ss://YWVzLTEyOC1nY206cGFzc3dvcmQ=@198.51.100.4:8388#Sub2-A"
        val (sub2Profiles, _) = XrayProfileRepository.addSubscriptionPayload(
            filesDir = dir,
            rawPayload = sub2Payload,
            subscriptionId = "sub-beta",
            subscriptionName = "BetaSub",
            subscriptionUrl = "https://beta.example.com/sub"
        ).getOrThrow()

        val loaded = XrayProfileRepository.load(dir)
        assertEquals(4, loaded.profiles.size)

        val subs = XrayProfileRepository.extractSubscriptions(loaded)
        assertEquals(2, subs.size)
        assertEquals("AlphaSub", subs[0].name)
        assertEquals("BetaSub", subs[1].name)

        assertEquals(4, XrayProfileRepository.filterProfilesByTab(loaded.profiles, XrayProfileRepository.TAB_ALL_ID).size)

        val manualOnly = XrayProfileRepository.filterProfilesByTab(loaded.profiles, XrayProfileRepository.TAB_MANUAL_ID)
        assertEquals(1, manualOnly.size)
        assertEquals(manual.id, manualOnly.first().id)

        val alphaOnly = XrayProfileRepository.filterProfilesByTab(loaded.profiles, "sub-alpha")
        assertEquals(2, alphaOnly.size)
        assertEquals(sub1Profiles.map { it.id }, alphaOnly.map { it.id })

        val betaOnly = XrayProfileRepository.filterProfilesByTab(loaded.profiles, "sub-beta")
        assertEquals(1, betaOnly.size)
        assertEquals(sub2Profiles.first().id, betaOnly.first().id)
    }

    @Test
    fun prettyPrintedXrayJsonExportMatchesParserRuntimeConfig() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@198.51.100.55:443?type=ws&security=tls&sni=cdn.example.com&path=/ws#ExportTest"
        val cfg = VpnConfig(
            xrayLogLevel = "info"
        )
        val exported = XrayConfigParser.exportPrettyRuntimeConfig(uri, cfg).getOrThrow()
        val expected = XrayConfigBuilder.exportPrettyRuntimeConfig(uri, config = cfg).getOrThrow()

        assertEquals(expected, exported)
        assertTrue(exported.contains("\n  \""))
        assertTrue(XrayConfigBuilder.isXrayCompatible(exported))

        val root = JSONObject(exported)
        assertEquals("info", root.getJSONObject("log").getString("loglevel"))
        val proxyOutbound = root.getJSONArray("outbounds").getJSONObject(0)
        assertEquals("vless", proxyOutbound.getString("protocol"))
    }

    @Test
    fun customSpeedTestUrlFallsBackToDefaultWhenBlank() {
        val defaultCfg = VpnConfig()
        assertEquals(VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL, defaultCfg.effectiveXraySpeedTestUrl())

        val blankCfg = VpnConfig(xraySpeedTestUrl = "   ")
        assertEquals(VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL, blankCfg.effectiveXraySpeedTestUrl())

        val customUrl = "https://example.org/test-1mb.bin"
        val customCfg = VpnConfig(xraySpeedTestUrl = customUrl)
        assertEquals(customUrl, customCfg.effectiveXraySpeedTestUrl())

        val restored = VpnConfig.fromBackupJson(customCfg.toSafeBackupJson()).getOrThrow()
        assertEquals(customUrl, restored.effectiveXraySpeedTestUrl())

        val reset = customCfg.resetXrayTuningDefaults()
        assertEquals(VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL, reset.effectiveXraySpeedTestUrl())
        assertFalse(reset.effectiveXraySpeedTestUrl().isBlank())

        val parsedTarget = XrayEngineManager.parseSpeedProbeUrl(VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL)
        assertEquals("speed.cloudflare.com", parsedTarget.host)
        assertEquals(443, parsedTarget.port)
        assertEquals(1_048_576, parsedTarget.expectedBytes)
        assertTrue(parsedTarget.useTls)
    }

    @Test
    fun cloudflareSpeedTestPresetsHaveExpectedUrlsAndByteCounts() {
        assertEquals(3, VpnConfig.SPEED_TEST_URL_PRESETS.size)
        assertEquals(
            "https://speed.cloudflare.com/__down?bytes=512000",
            VpnConfig.SPEED_TEST_URL_500KB
        )
        assertEquals(
            "https://speed.cloudflare.com/__down?bytes=1048576",
            VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL
        )
        assertEquals(
            "https://speed.cloudflare.com/__down?bytes=5242880",
            VpnConfig.SPEED_TEST_URL_5MB
        )

        val expectedSizes = listOf(512_000, 1_048_576, 5_242_880)
        VpnConfig.SPEED_TEST_URL_PRESETS.forEachIndexed { idx, (_, url) ->
            val target = XrayEngineManager.parseSpeedProbeUrl(url)
            assertEquals("speed.cloudflare.com", target.host)
            assertEquals(443, target.port)
            assertTrue(target.useTls)
            assertEquals(expectedSizes[idx], target.expectedBytes)
            assertTrue(target.exactBytesRequired)
        }
    }

    @Test
    fun speedRateFormatterAlwaysIncludesExplicitKbOrMbPerSecondUnit() {
        assertEquals("0 KB/s", XrayEngineManager.formatSpeedRate(-5))
        assertEquals("0 KB/s", XrayEngineManager.formatSpeedRate(0))
        assertEquals("256 KB/s", XrayEngineManager.formatSpeedRate(256))
        assertEquals("1023 KB/s", XrayEngineManager.formatSpeedRate(1023))
        assertEquals("1.0 MB/s", XrayEngineManager.formatSpeedRate(1024))
        assertEquals("1.4 MB/s", XrayEngineManager.formatSpeedRate(1434))

        val badgeKb = XrayEngineManager.formatCompactSpeedBadge(
            Result.success(io.aethervpn.android.core.SpeedProbeResult(512_000, 2000, 256))
        )
        assertEquals("256 KB/s", badgeKb)

        val badgeMb = XrayEngineManager.formatCompactSpeedBadge(
            Result.success(io.aethervpn.android.core.SpeedProbeResult(1_048_576, 714, 1434))
        )
        assertEquals("1.4 MB/s", badgeMb)
    }

    @Test
    fun speedProbeEnforcesNoCacheHeadersAndReusableMemoryBuffer() {
        val req = XrayEngineManager.buildNoCacheSpeedProbeRequest(
            host = "speed.cloudflare.com",
            path = "/__down?bytes=1048576"
        )
        assertTrue(req.contains("Cache-Control: no-cache, no-store, max-age=0\r\n"))
        assertTrue(req.contains("Pragma: no-cache\r\n"))
        assertTrue(req.contains("Connection: close\r\n"))
        assertTrue(XrayEngineManager.SPEED_PROBE_BUFFER_BYTES in 32_768..65_536)
    }

    @Test
    fun createNewCardOnBulkPasteAndRenameGroupPersists() {
        val dir = tempFolder.newFolder("card_paste_rename")
        val bulkPayload = """
            vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443?security=tls#Germany-1
            trojan://pass@198.51.100.11:443#Germany-2
        """.trimIndent()

        val (imported, skipped, newCardId) = XrayProfileRepository.addProfilesToCard(
            filesDir = dir,
            rawInput = bulkPayload,
            newCardName = "Germany Pack"
        ).getOrThrow()

        assertEquals(2, imported.size)
        assertEquals(0, skipped)
        assertTrue(imported.all { it.subscriptionId == newCardId && it.subscriptionName == "Germany Pack" })

        val loadedAfterImport = XrayProfileRepository.load(dir)
        assertEquals(newCardId, loadedAfterImport.selectedTabId)
        assertEquals("Germany Pack", XrayProfileRepository.extractSubscriptions(loadedAfterImport).first().name)

        // Rename the new card and verify persistence on both subscription metadata and profiles
        val renamed = XrayProfileRepository.renameGroup(dir, newCardId, "DE Premium").getOrThrow()
        assertEquals("DE Premium", XrayProfileRepository.extractSubscriptions(renamed).first().name)
        assertTrue(renamed.profiles.all { it.subscriptionName == "DE Premium" })

        // Renaming TAB_ALL_ID or blank name must fail
        assertTrue(XrayProfileRepository.renameGroup(dir, XrayProfileRepository.TAB_ALL_ID, "Other").isFailure)
        assertTrue(XrayProfileRepository.renameGroup(dir, newCardId, "   ").isFailure)

        // Manual tab rename also persists
        val manualRenamed = XrayProfileRepository.renameGroup(dir, XrayProfileRepository.TAB_MANUAL_ID, "Local").getOrThrow()
        assertEquals("Local", manualRenamed.manualTabName)
    }

    @Test
    fun activeProfileIndexLookupAndScopedTestAllWithWorkerClamping() {
        val dir = tempFolder.newFolder("scoped_test_all")
        val p1 = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#Manual1"
        ).getOrThrow()
        val (cardProfiles, _, cardId) = XrayProfileRepository.addProfilesToCard(
            filesDir = dir,
            rawInput = """
                vless://11111111-2222-3333-4444-555555555555@198.51.100.2:443?security=tls#CardA
                trojan://pass@198.51.100.3:443#CardB
            """.trimIndent(),
            newCardName = "CardGroup"
        ).getOrThrow()

        val state = XrayProfileRepository.load(dir)
        val scopedCard = XrayProfileRepository.filterProfilesForTestAll(state.profiles, cardId)
        assertEquals(2, scopedCard.size)
        assertEquals(cardProfiles.map { it.id }, scopedCard.map { it.id })
        assertFalse(scopedCard.any { it.id == p1.id })

        // Active index lookup inside filtered list
        assertEquals(1, XrayProfileRepository.findActiveProfileIndex(scopedCard, cardProfiles[1].id))
        assertEquals(-1, XrayProfileRepository.findActiveProfileIndex(scopedCard, p1.id))

        // Worker clamping & persistence
        assertEquals(1, XrayProfileRepository.clampWorkerCount(0))
        assertEquals(16, XrayProfileRepository.clampWorkerCount(16))
        assertEquals(32, XrayProfileRepository.clampWorkerCount(99))
        val updatedWorkers = XrayProfileRepository.setTestAllWorkers(dir, 64)
        assertEquals(32, updatedWorkers.testAllWorkers)
        assertEquals(32, XrayProfileRepository.load(dir).testAllWorkers)

        // Core & Engine test URL reading with fallback
        val customUrl = "https://www.gstatic.com/generate_204"
        assertEquals(customUrl, VpnConfig(xraySpeedTestUrl = customUrl).effectiveXraySpeedTestUrl())
        assertEquals(VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL, VpnConfig(xraySpeedTestUrl = "").effectiveXraySpeedTestUrl())
    }
}

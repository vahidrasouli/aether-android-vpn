package io.aethervpn.android

import io.aethervpn.android.core.DialDesyncConfig
import io.aethervpn.android.core.DialDesyncMode
import io.aethervpn.android.core.DiagnosticLogBuffer
import io.aethervpn.android.core.DiagnosticSessionMetadata
import io.aethervpn.android.core.DpiEvasionTuningParams
import io.aethervpn.android.core.EngineLabPreset
import io.aethervpn.android.core.SingBoxConfigParser
import io.aethervpn.android.core.SingBoxEngineManager
import io.aethervpn.android.core.SingBoxProfile
import io.aethervpn.android.core.SingBoxProfileRepository
import io.aethervpn.android.core.SingBoxProfileStoreState
import io.aethervpn.android.core.SingBoxSubscription
import io.aethervpn.android.core.SingBoxTuningPreset
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.XrayConfigBuilder
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SingBoxTuningTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val sampleVlessUri =
        "vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443?type=tcp&security=tls#TestVless"
    private val sampleHy2Uri =
        "hy2://hy2pass@hy2.example.com:8443?sni=hy2.example.com#TestHy2"

    @Test
    fun defaultConfigMatchesBalancedSingBoxTuningPreset() {
        val cfg = VpnConfig()
        assertEquals(SingBoxTuningPreset.BALANCED, cfg.detectSingBoxTuningPreset())
        assertEquals("96MiB", cfg.sbGoMemLimit)
        assertEquals("Auto", cfg.sbGoMaxProcs)
        assertEquals("100", cfg.sbGoGc)
        assertEquals("warn", cfg.sbLogLevel)
    }

    @Test
    fun ecoBalancedTurboPresetsApplyExactValuesAndDetectCustom() {
        val eco = VpnConfig().applySingBoxTuningPreset(SingBoxTuningPreset.ECO)
        assertEquals(SingBoxTuningPreset.ECO, eco.detectSingBoxTuningPreset())
        assertEquals("48MiB", eco.sbGoMemLimit)
        assertEquals("2", eco.sbGoMaxProcs)
        assertEquals("50", eco.sbGoGc)
        assertEquals("error", eco.sbLogLevel)

        val balanced = eco.applySingBoxTuningPreset(SingBoxTuningPreset.BALANCED)
        assertEquals(SingBoxTuningPreset.BALANCED, balanced.detectSingBoxTuningPreset())
        assertEquals("96MiB", balanced.sbGoMemLimit)
        assertEquals("Auto", balanced.sbGoMaxProcs)
        assertEquals("100", balanced.sbGoGc)
        assertEquals("warn", balanced.sbLogLevel)

        val turbo = balanced.applySingBoxTuningPreset(SingBoxTuningPreset.TURBO)
        assertEquals(SingBoxTuningPreset.TURBO, turbo.detectSingBoxTuningPreset())
        assertEquals("Auto", turbo.sbGoMemLimit)
        assertEquals("Auto", turbo.sbGoMaxProcs)
        assertEquals("100", turbo.sbGoGc)
        assertEquals("warn", turbo.sbLogLevel)

        // Changing any live field switches to CUSTOM
        assertEquals(SingBoxTuningPreset.CUSTOM, turbo.copy(sbGoMemLimit = "32MiB").detectSingBoxTuningPreset())
        assertEquals(SingBoxTuningPreset.CUSTOM, turbo.copy(sbGoMaxProcs = "1").detectSingBoxTuningPreset())
        assertEquals(SingBoxTuningPreset.CUSTOM, turbo.copy(sbGoGc = "25").detectSingBoxTuningPreset())
        assertEquals(SingBoxTuningPreset.CUSTOM, turbo.copy(sbLogLevel = "info").detectSingBoxTuningPreset())

        val reset = turbo.copy(sbGoMemLimit = "24MiB", sbLogLevel = "debug").resetSingBoxTuningDefaults()
        assertEquals(SingBoxTuningPreset.BALANCED, reset.detectSingBoxTuningPreset())
        assertEquals("96MiB", reset.sbGoMemLimit)
        assertEquals("warn", reset.sbLogLevel)
    }

    @Test
    fun vpnConfigBackupJsonPersistsAllSingBoxTuningFields() {
        val original = VpnConfig()
            .applySingBoxTuningPreset(SingBoxTuningPreset.TURBO)
            .copy(
                sbGoMemLimit = "24MiB",
                sbGoMaxProcs = "Auto",
                sbGoGc = "25",
                sbLogLevel = "info",
                sbSpeedTestUrl = "https://speed.cloudflare.com/__down?bytes=2097152"
            )

        val restored = VpnConfig.fromBackupJson(original.toSafeBackupJson()).getOrThrow()
        assertEquals("24MiB", restored.sbGoMemLimit)
        assertEquals("Auto", restored.sbGoMaxProcs)
        assertEquals("25", restored.sbGoGc)
        assertEquals("info", restored.sbLogLevel)
        assertEquals("https://speed.cloudflare.com/__down?bytes=2097152", restored.sbSpeedTestUrl)
    }

    @Test
    fun legacyPersistedDeadSbPrefsAndBackupFieldsAreIgnoredSafely() {
        val legacyBackupJson = """
            {
              "sbGoMemLimit": "48MiB",
              "sbGoMaxProcs": "2",
              "sbGoGc": "50",
              "sbLogLevel": "info",
              "sbSpeedTestUrl": "https://example.com/speed",
              "sbRemoteDns": "8.8.8.8",
              "sbDirectDns": "223.5.5.5",
              "sbDnsStrategy": "prefer_ipv6",
              "sbSniffEnabled": true,
              "sbBlockQuic": "ALWAYS",
              "sbBypassPrivateIp": true,
              "sbBypassIrDomains": true,
              "sbCustomBypassDomains": "example.ir",
              "sbMultiplexEnabled": true,
              "sbConnectTimeoutSec": 25,
              "sbTcpFastOpen": true,
              "sbTlsFragment": true,
              "sbTlsFragmentFallbackDelay": "200ms",
              "sbUtlsEnabled": true,
              "sbUtlsFingerprint": "firefox",
              "sbEchEnabled": true,
              "sbEchConfig": "legacy-ech"
            }
        """.trimIndent()
        val restored = VpnConfig.fromBackupJson(legacyBackupJson).getOrThrow()
        assertEquals("48MiB", restored.sbGoMemLimit)
        assertEquals("2", restored.sbGoMaxProcs)
        assertEquals("50", restored.sbGoGc)
        assertEquals("info", restored.sbLogLevel)
        assertEquals("https://example.com/speed", restored.sbSpeedTestUrl)

        val reserialized = JSONObject(restored.toSafeBackupJson())
        assertFalse(reserialized.has("sbRemoteDns"))
        assertFalse(reserialized.has("sbDirectDns"))
        assertFalse(reserialized.has("sbDnsStrategy"))
        assertFalse(reserialized.has("sbSniffEnabled"))
        assertFalse(reserialized.has("sbBlockQuic"))
        assertFalse(reserialized.has("sbBypassPrivateIp"))
        assertFalse(reserialized.has("sbBypassIrDomains"))
        assertFalse(reserialized.has("sbCustomBypassDomains"))
        assertFalse(reserialized.has("sbMultiplexEnabled"))
        assertFalse(reserialized.has("sbConnectTimeoutSec"))
        assertFalse(reserialized.has("sbTcpFastOpen"))
        assertFalse(reserialized.has("sbTlsFragment"))
        assertFalse(reserialized.has("sbUtlsEnabled"))
        assertFalse(reserialized.has("sbEchEnabled"))

        // Old singbox_profiles.json with dead .srs flags loads safely with profiles untouched.
        val dir = tempFolder.newFolder("legacy_repo_migration")
        val legacyStoreJson = """
            {
              "activeProfileId": "p1",
              "adBlockSrsEnabled": true,
              "bypassDomesticLanEnabled": true,
              "profiles": [
                {
                  "id": "p1",
                  "name": "Kept Node",
                  "protocol": "VLESS",
                  "rawUriOrJson": "vless://11111111-2222-3333-4444-555555555555@198.51.100.10:443?security=tls&sni=example.com#Kept"
                }
              ]
            }
        """.trimIndent()
        java.io.File(dir, "singbox_profiles.json").writeText(legacyStoreJson)
        val loaded = SingBoxProfileRepository.load(dir)
        assertNull(loaded.loadError)
        assertEquals(1, loaded.profiles.size)
        assertEquals("p1", loaded.activeProfileId)
        assertEquals("Kept Node", loaded.profiles[0].name)
    }

    @Test
    fun hevTunnelManagerWritesTelegramSafeTimeoutsForSingBoxOnly() {
        val mgr = io.aethervpn.android.core.HevTunnelManager(java.io.File(System.getProperty("java.io.tmpdir") ?: "."))
        val yaml = mgr.generateYamlConfig(
            VpnConfig(
                singBoxEnabled = true,
                singBoxOnly = true,
                chainMode = io.aethervpn.android.core.ChainMode.SINGBOX_ONLY
            )
        )
        assertTrue(yaml.contains("mtu: 1500"))
        assertTrue(yaml.contains("tcp-buffer-size: 196608"))
        assertTrue(yaml.contains("max-session-count: 384"))
        assertTrue(yaml.contains("log-level: 'warn'"))
        assertTrue(yaml.contains("task-stack-size: 81920"))
        assertTrue(yaml.contains("connect-timeout: 15000"))
        assertTrue(yaml.contains("tcp-read-write-timeout: 300000"))
        assertTrue(yaml.contains("udp: 'udp'"))
        assertTrue(yaml.contains("mapdns:"))
        assertTrue(yaml.contains("address: 198.18.0.2"))
        assertTrue(yaml.contains("network: 198.18.0.0"))
        assertTrue(yaml.contains("netmask: 255.254.0.0"))
    }

    @Test
    fun bulkImport1500ConfigsDeduplicatesAndSavesAtomicallyUnderOneSecond() = kotlinx.coroutines.runBlocking {
        val dir = tempFolder.newFolder("bulk_1500")
        SingBoxProfileRepository.clearCache()

        val sb = StringBuilder(1500 * 96)
        for (i in 1..1500) {
            sb.append("vless://11111111-2222-3333-4444-555555555555@198.51.100.")
                .append((i % 250) + 1)
                .append(':')
                .append(1000 + i)
                .append("?type=tcp&security=tls#Node-")
                .append(i)
                .append('\n')
        }
        // Append 100 duplicate lines to verify O(1) HashSet deduplication
        for (i in 1..100) {
            sb.append("vless://11111111-2222-3333-4444-555555555555@198.51.100.")
                .append((i % 250) + 1)
                .append(':')
                .append(1000 + i)
                .append("?type=tcp&security=tls#Node-")
                .append(i)
                .append('\n')
        }

        val startMs = System.currentTimeMillis()
        val res = SingBoxProfileRepository.addProfilesToCardAsync(
            filesDir = dir,
            rawInput = sb.toString(),
            newCardName = "Bulk1500"
        ).getOrThrow()
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals(1500, res.first.size)
        assertTrue("Expected bulk 1500 import < 1000ms, took ${elapsedMs}ms", elapsedMs < 1000L)

        // Verify compact JSON persisted in a single file and in-memory cache returns exact same instance
        val loaded1 = SingBoxProfileRepository.load(dir)
        val loaded2 = SingBoxProfileRepository.load(dir)
        assertEquals(1500, loaded1.profiles.size)
        assertTrue(loaded1 === loaded2)
    }

    @Test
    fun dialDesyncPrecedenceResolvesConfigOverCardOverGlobalDefault() {
        val globalOff = DialDesyncConfig.DEFAULT_OFF
        val cardOob = DialDesyncConfig(mode = DialDesyncMode.TCP_OOB, param = "0,0")
        val cfgDecoy = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "chatgpt.com", decoyTtl = "10")
        val cfgOff = DialDesyncConfig.DEFAULT_OFF

        // Config > Card > Global
        assertEquals(cfgDecoy, DialDesyncConfig.resolveEffective(cfgDecoy, cardOob, globalOff))
        assertEquals(cfgOff, DialDesyncConfig.resolveEffective(cfgOff, cardOob, globalOff))
        assertEquals(cardOob, DialDesyncConfig.resolveEffective(DialDesyncConfig.INHERIT, cardOob, globalOff))
        assertEquals(cardOob, DialDesyncConfig.resolveEffective(null, cardOob, globalOff))
        assertEquals(globalOff, DialDesyncConfig.resolveEffective(null, null, globalOff))
        assertEquals(globalOff, DialDesyncConfig.resolveEffective(DialDesyncConfig.INHERIT, DialDesyncConfig.INHERIT, globalOff))
    }

    @Test
    fun dialDesyncPersistsPerCardAndPerConfigAndResolvesInRepo() {
        val dir = tempFolder.newFolder("desync_repo")
        SingBoxProfileRepository.clearCache()

        val (imported, _, cardId) = SingBoxProfileRepository.addProfilesToCard(
            filesDir = dir,
            rawInput = sampleVlessUri,
            newCardName = "DesyncCard"
        ).getOrThrow()
        val profile = imported.single()

        val cardTtl = DialDesyncConfig(mode = DialDesyncMode.TTL_DESYNC, param = "10")
        SingBoxProfileRepository.updateCardDialDesync(dir, cardId, cardTtl).getOrThrow()

        SingBoxProfileRepository.clearCache()
        val afterCard = SingBoxProfileRepository.load(dir)
        val reloadedProfile = afterCard.profiles.single { it.id == profile.id }
        assertEquals(cardTtl, SingBoxProfileRepository.resolveEffectiveDialDesync(afterCard, reloadedProfile))

        val cfgOob = DialDesyncConfig(mode = DialDesyncMode.TCP_OOB, param = "0,0")
        SingBoxProfileRepository.updateProfileDialDesync(dir, profile.id, cfgOob).getOrThrow()

        SingBoxProfileRepository.clearCache()
        val afterConfig = SingBoxProfileRepository.load(dir)
        assertEquals(cfgOob, SingBoxProfileRepository.resolveEffectiveDialDesync(afterConfig, afterConfig.profiles.single()))

        val manualDesync = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "auto", decoyTtl = "10")
        SingBoxProfileRepository.updateCardDialDesync(dir, SingBoxProfileRepository.TAB_MANUAL_ID, manualDesync).getOrThrow()
        SingBoxProfileRepository.clearCache()
        val afterManual = SingBoxProfileRepository.load(dir)
        assertEquals(manualDesync, SingBoxProfileRepository.getCardDialDesync(afterManual, SingBoxProfileRepository.TAB_MANUAL_ID))
    }

    @Test
    fun dialDesyncParsesUpstreamDotSyntaxIncludingDnsAuto() {
        val dnsAuto = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "dns.auto.chatgpt.com",
            decoyTtl = "10"
        )
        val parsedDnsAuto = dnsAuto.parsedDecoySpec()
        assertEquals("chatgpt.com", parsedDnsAuto.sni)
        assertEquals("10", parsedDnsAuto.ttl)
        assertEquals("auto", parsedDnsAuto.drop)
        assertTrue(parsedDnsAuto.dnsRedirect)
        assertEquals("dns.auto.chatgpt.com", dnsAuto.toDpiEvasionSpec())
        assertTrue(dnsAuto.summaryLabel().contains("DNS redirect"))
        assertTrue(dnsAuto.summaryLabel().contains("swap"))

        val jsonDnsAuto = dnsAuto.toJsonObject()!!
        assertEquals("chatgpt.com", jsonDnsAuto.getString("sni"))
        assertEquals("dns.auto.chatgpt.com", jsonDnsAuto.getString("spec"))
        assertTrue(jsonDnsAuto.getBoolean("dns_redirect"))
        assertTrue(dnsAuto.effectiveHelperText().contains("Dials resolved IP"))
        assertEquals("DS·SNI", dnsAuto.badgeLabel(inherited = false))
        assertEquals("DS·SNI · Card", dnsAuto.badgeLabel(inherited = true))

        val autoOnly = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "auto.chatgpt.com",
            decoyTtl = "10"
        )
        val parsedAutoOnly = autoOnly.parsedDecoySpec()
        assertEquals("chatgpt.com", parsedAutoOnly.sni)
        assertEquals("10", parsedAutoOnly.ttl)
        assertEquals("auto", parsedAutoOnly.drop)
        assertFalse(parsedAutoOnly.dnsRedirect)
        assertEquals("auto.chatgpt.com", autoOnly.toDpiEvasionSpec())
        assertFalse(autoOnly.summaryLabel().contains("DNS redirect"))
        assertTrue(autoOnly.effectiveHelperText().contains("Keeps server IP"))

        val strictSwap = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "strict.swap.17.example.com",
            decoyTtl = "10"
        )
        val parsedStrict = strictSwap.parsedDecoySpec()
        assertEquals("example.com", parsedStrict.sni)
        assertEquals("17", parsedStrict.ttl)
        assertEquals("swap", parsedStrict.method)
        assertEquals("ttl", parsedStrict.drop)
        assertTrue(parsedStrict.strict)
        assertEquals("strict.17.example.com", strictSwap.toDpiEvasionSpec())

        val oobShorthand = DialDesyncConfig(mode = DialDesyncMode.TCP_OOB, param = "oob.0,_,0")
        assertEquals("oob.0,_,0", oobShorthand.toDpiEvasionSpec())
        assertEquals("DS·OOB", oobShorthand.badgeLabel())

        val ttlShorthand = DialDesyncConfig(mode = DialDesyncMode.TTL_DESYNC, param = "ttl.1,10")
        assertEquals("ttl.1,10", ttlShorthand.toDpiEvasionSpec())
        assertEquals("DS·TTL", ttlShorthand.badgeLabel())
    }

    @Test
    fun dialDesyncMethodAndDropSpecsPreserveForRuntime() {
        val helloIpopt = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "hello.ipopt.example.com",
            decoyTtl = "10"
        )
        assertEquals(
            "hello.ipopt.example.com",
            helloIpopt.toDpiEvasionSpec()
        )

        val getDecoy = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "get.12.chatgpt.com",
            decoyTtl = "10"
        )
        assertEquals("get.12.chatgpt.com", getDecoy.toDpiEvasionSpec())

        val md5Note = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "md5.chatgpt.com",
            decoyTtl = "10"
        )
        assertTrue(md5Note.effectiveHelperText().contains("md5 needs root"))

        assertEquals(
            "strict.dns.hello.17.example.com",
            DialDesyncConfig.replaceDecoyMethod("strict.dns.swap.17.example.com", "hello")
        )
        assertEquals(
            "dns.auto.chatgpt.com",
            DialDesyncConfig.replaceDecoyMethod("dns.hello.auto.chatgpt.com", "swap")
        )
        assertEquals(
            "get.12.chatgpt.com",
            DialDesyncConfig.replaceDecoyMethod("12.chatgpt.com", "get")
        )
        assertEquals(
            "hex.1603010004aabbccdd",
            DialDesyncConfig.replaceDecoyMethod("dns.auto.chatgpt.com", "hex")
        )
    }

    @Test
    fun strictPassValidationRejectsNullZeroAndNegativeLatencies() {
        assertFalse(SingBoxProfileRepository.isHealthyLatency(null))
        assertFalse(SingBoxProfileRepository.isHealthyLatency(0L))
        assertFalse(SingBoxProfileRepository.isHealthyLatency(-1L))
        assertFalse(SingBoxProfileRepository.isHealthyLatency(SingBoxProfileRepository.FAILED_PING_MS))
        assertFalse(SingBoxProfileRepository.isHealthyLatency(-42L))

        assertTrue(SingBoxProfileRepository.isHealthyLatency(1L))
        assertTrue(SingBoxProfileRepository.isHealthyLatency(145L))

        assertFalse(SingBoxProfileRepository.isFailedLatency(null))
        assertFalse(SingBoxProfileRepository.isFailedLatency(120L))
        assertTrue(SingBoxProfileRepository.isFailedLatency(null, isMarkedFailed = true))
        assertTrue(SingBoxProfileRepository.isFailedLatency(120L, isMarkedFailed = true))
        assertTrue(SingBoxProfileRepository.isFailedLatency(0L))
        assertTrue(SingBoxProfileRepository.isFailedLatency(SingBoxProfileRepository.FAILED_PING_MS))
    }

    @Test
    fun sortProfilesBySpeedOrdersHealthyUntestedThenFailed() {
        val dsConfig = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "example.com")
        val pFailedSentinel = SingBoxProfile("f1", "FailedSentinel", "VLESS", "vless://f1", lastPingMs = SingBoxProfileRepository.FAILED_PING_MS)
        val pZeroPing = SingBoxProfile("f2", "ZeroPing", "VLESS", "vless://f2", lastPingMs = 0L)
        val pStaleMarkedFailed = SingBoxProfile("f3", "StaleMarkedFailed", "VLESS", "vless://f3", lastPingMs = 45L)
        val pUntested1 = SingBoxProfile("u1", "Untested1", "VLESS", "vless://u1", lastPingMs = null)
        val pUntested2 = SingBoxProfile("u2", "Untested2", "VLESS", "vless://u2", lastPingMs = null)
        val pSlow = SingBoxProfile("h3", "Slow", "VLESS", "vless://h3", lastPingMs = 380L)
        val pFast = SingBoxProfile("h1", "Fast", "VLESS", "vless://h1", lastPingMs = 55L, dialDesync = dsConfig)
        val pMid = SingBoxProfile("h2", "Mid", "VLESS", "vless://h2", lastPingMs = 190L)

        val sorted = SingBoxProfileRepository.sortProfilesBySpeed(
            profiles = listOf(pFailedSentinel, pUntested1, pSlow, pZeroPing, pMid, pUntested2, pFast, pStaleMarkedFailed),
            failedIds = setOf("f3")
        )

        assertEquals(
            listOf("h1", "h2", "h3", "u1", "u2", "f1", "f2", "f3"),
            sorted.map { it.id }
        )
        // Dial Desync badge config and identity remain attached to the exact profile after sorting
        assertEquals(dsConfig, sorted.first().dialDesync)
    }

    @Test
    fun sortProfilesBySpeedInTabPreservesOtherCardsAndPersistsFailedSentinel() {
        val dir = createTempDir(prefix = "singbox_sort_test_")
        try {
            SingBoxProfileRepository.clearCache()
            val profiles = listOf(
                SingBoxProfile("a1", "CardA-Untested", "VLESS", "vless://a1", lastPingMs = null, subscriptionId = "subA"),
                SingBoxProfile("b1", "CardB-Slow", "VLESS", "vless://b1", lastPingMs = 500L, subscriptionId = "subB"),
                SingBoxProfile("a2", "CardA-Failed", "VLESS", "vless://a2", lastPingMs = SingBoxProfileRepository.FAILED_PING_MS, subscriptionId = "subA"),
                SingBoxProfile("b2", "CardB-Fast", "VLESS", "vless://b2", lastPingMs = 40L, subscriptionId = "subB"),
                SingBoxProfile("a3", "CardA-Fast", "VLESS", "vless://a3", lastPingMs = 80L, subscriptionId = "subA")
            )
            val initial = SingBoxProfileStoreState(
                activeProfileId = "a1",
                profiles = profiles,
                subscriptions = listOf(
                    SingBoxSubscription("subA", "Card A"),
                    SingBoxSubscription("subB", "Card B")
                ),
                selectedTabId = "subA"
            )
            SingBoxProfileRepository.save(dir, initial)

            val sortedState = SingBoxProfileRepository.sortProfilesByPing(dir, tabId = "subA")
            val cardA = SingBoxProfileRepository.filterProfilesByTab(sortedState.profiles, "subA")
            val cardB = SingBoxProfileRepository.filterProfilesByTab(sortedState.profiles, "subB")

            assertEquals(listOf("a3", "a1", "a2"), cardA.map { it.id })
            assertEquals(listOf("b1", "b2"), cardB.map { it.id })
            assertEquals("a1", sortedState.activeProfileId)

            // Reload from disk to verify FAILED_PING_MS sentinel round-trips cleanly
            SingBoxProfileRepository.clearCache()
            val reloaded = SingBoxProfileRepository.load(dir)
            val reloadedFailed = reloaded.profiles.first { it.id == "a2" }
            assertEquals(SingBoxProfileRepository.FAILED_PING_MS, reloadedFailed.lastPingMs)
            assertTrue(SingBoxProfileRepository.isFailedLatency(reloadedFailed.lastPingMs))
            assertFalse(SingBoxProfileRepository.isHealthyLatency(reloadedFailed.lastPingMs))
        } finally {
            SingBoxProfileRepository.clearCache()
            dir.deleteRecursively()
        }
    }

    @Test
    fun xrayConfigBuilderVlessXhttpWithDpiEvasionOffAndOn() {
        val refUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443" +
            "?encryption=none&security=tls&sni=edge.example.com&fp=chrome&alpn=h2,http/1.1" +
            "&type=xhttp&mode=packet-up&host=cdn.example.com&path=/api/v1/stream#XHTTP-Ref"

        // 1. DPI Evasion OFF -> sockopt.dpiEvasion MUST be omitted
        val offJsonStr = XrayConfigBuilder.buildRuntimeConfig(
            rawUriOrJson = refUri,
            listenPort = 1819,
            dpiEvasion = DialDesyncConfig(mode = DialDesyncMode.OFF)
        ).getOrThrow()
        val offRoot = JSONObject(offJsonStr)
        val offInbound = offRoot.getJSONArray("inbounds").getJSONObject(0)
        assertEquals("socks", offInbound.getString("protocol"))
        assertEquals(1819, offInbound.getInt("port"))

        val offRoutingRules = offRoot.getJSONObject("routing").getJSONArray("rules")
        assertEquals(4, offRoutingRules.length())
        assertEquals("block", offRoutingRules.getJSONObject(0).getString("outboundTag"))
        assertEquals("10.10.34.36/32", offRoutingRules.getJSONObject(0).getJSONArray("ip").getString(0))
        assertEquals("direct", offRoutingRules.getJSONObject(1).getString("outboundTag"))
        val googleQuicRule = offRoutingRules.getJSONObject(2)
        assertEquals("field", googleQuicRule.getString("type"))
        assertEquals("udp", googleQuicRule.getString("network"))
        assertEquals("443", googleQuicRule.getString("port"))
        assertEquals("proxy", googleQuicRule.getString("outboundTag"))
        val googleDomains = googleQuicRule.getJSONArray("domain")
        assertTrue((0 until googleDomains.length()).any { googleDomains.getString(it) == "domain:googleapis.com" })
        assertTrue((0 until googleDomains.length()).any { googleDomains.getString(it) == "domain:google.com" })
        val quicBlockRule = offRoutingRules.getJSONObject(3)
        assertEquals("field", quicBlockRule.getString("type"))
        assertEquals("udp", quicBlockRule.getString("network"))
        assertEquals("443", quicBlockRule.getString("port"))
        assertEquals("block", quicBlockRule.getString("outboundTag"))

        val offProxy = offRoot.getJSONArray("outbounds").getJSONObject(0)
        assertEquals("vless", offProxy.getString("protocol"))
        val offSettings = offProxy.getJSONObject("settings")
        assertFalse(offSettings.has("vnext"))
        assertFalse(offSettings.has("servers"))
        assertEquals("example.com", offSettings.getString("address"))
        assertEquals(443, offSettings.getInt("port"))
        assertEquals("11111111-2222-3333-4444-555555555555", offSettings.getString("id"))
        assertEquals("none", offSettings.getString("encryption"))
        assertFalse(offSettings.has("flow"))
        val offStream = offProxy.getJSONObject("streamSettings")
        assertEquals("xhttp", offStream.getString("network"))
        assertEquals("tls", offStream.getString("security"))
        val offSockopt = offStream.getJSONObject("sockopt")
        assertFalse(offSockopt.has("dpiEvasion"))
        assertEquals(45, offSockopt.getInt("tcpKeepAliveInterval"))

        val offXhttp = offStream.getJSONObject("xhttpSettings")
        assertEquals("packet-up", offXhttp.getString("mode"))
        assertEquals("cdn.example.com", offXhttp.getString("host"))
        assertEquals("/api/v1/stream", offXhttp.getString("path"))

        val offTls = offStream.getJSONObject("tlsSettings")
        assertEquals("edge.example.com", offTls.getString("serverName"))
        assertEquals("chrome", offTls.getString("fingerprint"))
        val offAlpn = offTls.getJSONArray("alpn")
        assertEquals(2, offAlpn.length())
        assertEquals("h2", offAlpn.getString(0))
        assertEquals("http/1.1", offAlpn.getString(1))

        // 2. DPI Evasion INHERIT -> sockopt.dpiEvasion MUST also be omitted
        val inheritJsonStr = XrayConfigBuilder.buildRuntimeConfig(
            rawUriOrJson = refUri,
            listenPort = 1819,
            dpiEvasion = DialDesyncConfig(mode = DialDesyncMode.INHERIT)
        ).getOrThrow()
        val inheritStream = JSONObject(inheritJsonStr)
            .getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings")
        val inheritSockopt = inheritStream.getJSONObject("sockopt")
        assertFalse(inheritSockopt.has("dpiEvasion"))
        assertEquals(45, inheritSockopt.getInt("tcpKeepAliveInterval"))

        // 3. DPI Evasion ON (dns.auto.chatgpt.com) -> emit streamSettings.sockopt.dpiEvasion
        val onConfig = DialDesyncConfig(
            mode = DialDesyncMode.DECOY_SNI,
            param = "dns.auto.chatgpt.com"
        )
        val onJsonStr = XrayConfigBuilder.buildRuntimeConfig(
            rawUriOrJson = refUri,
            listenPort = 1819,
            dpiEvasion = onConfig
        ).getOrThrow()
        val onProxy = JSONObject(onJsonStr).getJSONArray("outbounds").getJSONObject(0)
        val onSettings = onProxy.getJSONObject("settings")
        assertFalse(onSettings.has("vnext"))
        assertFalse(onSettings.has("servers"))
        assertEquals("example.com", onSettings.getString("address"))
        assertEquals(443, onSettings.getInt("port"))
        assertEquals("11111111-2222-3333-4444-555555555555", onSettings.getString("id"))
        assertEquals("none", onSettings.getString("encryption"))
        val onStream = onProxy.getJSONObject("streamSettings")
        assertTrue(onStream.has("sockopt"))
        assertEquals(
            "dns.auto.chatgpt.com",
            onStream.getJSONObject("sockopt").getString("dpiEvasion")
        )
    }

    @Test
    fun xrayConfigBuilderFlatOutboundSettingsAllProtocols() {
        // VLESS with flow + upstream SOCKS detour
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@vless.example.com:443" +
            "?encryption=none&flow=xtls-rprx-vision&security=tls"
        val vlessRoot = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(vlessUri, listenPort = 1819, upstreamSocksPort = 10808).getOrThrow()
        )
        val vlessOutbounds = vlessRoot.getJSONArray("outbounds")
        val vlessSettings = vlessOutbounds.getJSONObject(0).getJSONObject("settings")
        assertFalse(vlessSettings.has("vnext"))
        assertFalse(vlessSettings.has("servers"))
        assertEquals("vless.example.com", vlessSettings.getString("address"))
        assertEquals(443, vlessSettings.getInt("port"))
        assertEquals("11111111-2222-3333-4444-555555555555", vlessSettings.getString("id"))
        assertEquals("none", vlessSettings.getString("encryption"))
        assertEquals("xtls-rprx-vision", vlessSettings.getString("flow"))

        val socksOutbound = vlessOutbounds.getJSONObject(1)
        assertEquals("socks", socksOutbound.getString("protocol"))
        assertEquals("upstream-chain", socksOutbound.getString("tag"))
        val socksSettings = socksOutbound.getJSONObject("settings")
        assertFalse(socksSettings.has("servers"))
        assertFalse(socksSettings.has("vnext"))
        assertEquals("127.0.0.1", socksSettings.getString("address"))
        assertEquals(10808, socksSettings.getInt("port"))

        // VMess
        val vmessPayload = """{"v":"2","add":"vmess.example.com","port":"8443","id":"aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee","aid":"2","scy":"auto","net":"ws","tls":"tls"}"""
        val vmessB64 = java.util.Base64.getEncoder().encodeToString(vmessPayload.toByteArray(Charsets.UTF_8))
        val vmessRoot = JSONObject(XrayConfigBuilder.buildRuntimeConfig("vmess://$vmessB64").getOrThrow())
        val vmessSettings = vmessRoot.getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
        assertFalse(vmessSettings.has("vnext"))
        assertFalse(vmessSettings.has("servers"))
        assertEquals("vmess.example.com", vmessSettings.getString("address"))
        assertEquals(8443, vmessSettings.getInt("port"))
        assertEquals("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", vmessSettings.getString("id"))
        assertEquals("auto", vmessSettings.getString("security"))
        assertEquals(2, vmessSettings.getInt("alterId"))

        // Trojan
        val trojanRoot = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig("trojan://secret-pass@trojan.example.com:443?security=tls").getOrThrow()
        )
        val trojanSettings = trojanRoot.getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
        assertFalse(trojanSettings.has("servers"))
        assertFalse(trojanSettings.has("vnext"))
        assertEquals("trojan.example.com", trojanSettings.getString("address"))
        assertEquals(443, trojanSettings.getInt("port"))
        assertEquals("secret-pass", trojanSettings.getString("password"))

        // Shadowsocks
        val ssUser = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString("aes-256-gcm:ss-pass".toByteArray(Charsets.UTF_8))
        val ssRoot = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig("ss://$ssUser@ss.example.com:8388").getOrThrow()
        )
        val ssSettings = ssRoot.getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
        assertFalse(ssSettings.has("servers"))
        assertFalse(ssSettings.has("vnext"))
        assertEquals("ss.example.com", ssSettings.getString("address"))
        assertEquals(8388, ssSettings.getInt("port"))
        assertEquals("aes-256-gcm", ssSettings.getString("method"))
        assertEquals("ss-pass", ssSettings.getString("password"))

        // Deprecated finalRules must be replaced with firewall block action
        val blockOutbound = vlessOutbounds.getJSONObject(vlessOutbounds.length() - 1)
        assertEquals("block", blockOutbound.getString("tag"))
        assertEquals("freedom", blockOutbound.getString("protocol"))
        val blockSettings = blockOutbound.getJSONObject("settings")
        assertFalse(blockSettings.has("finalRules"))
        val firewall = blockSettings.getJSONArray("firewall")
        assertEquals(1, firewall.length())
        assertEquals("block", firewall.getJSONObject(0).getString("action"))

        // Routing rules must block sinkhole IP, bypass private subnets, allow Google QUIC UDP 443 via proxy, and block remaining QUIC UDP 443
        val rules = vlessRoot.getJSONObject("routing").getJSONArray("rules")
        assertEquals(4, rules.length())
        assertEquals("block", rules.getJSONObject(0).getString("outboundTag"))
        assertEquals("10.10.34.36/32", rules.getJSONObject(0).getJSONArray("ip").getString(0))
        assertEquals("direct", rules.getJSONObject(1).getString("outboundTag"))
        val privateIps = rules.getJSONObject(1).getJSONArray("ip")
        assertTrue((0 until privateIps.length()).any { privateIps.getString(it) == "192.168.0.0/16" })
        assertTrue((0 until privateIps.length()).any { privateIps.getString(it) == "10.0.0.0/8" })
        assertEquals("proxy", rules.getJSONObject(2).getString("outboundTag"))
        assertEquals("udp", rules.getJSONObject(2).getString("network"))
        assertEquals("443", rules.getJSONObject(2).getString("port"))
        assertEquals("block", rules.getJSONObject(3).getString("outboundTag"))
        assertEquals("udp", rules.getJSONObject(3).getString("network"))
        assertEquals("443", rules.getJSONObject(3).getString("port"))
    }

    @Test
    fun xrayRoutingSelectionAndLegacyFallback() {
        val vlessXhttp = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=xhttp&security=tls"
        val vmessUri = "vmess://eyJhZGQiOiJleGFtcGxlLmNvbSJ9"
        val trojanUri = "trojan://pass@example.com:443?security=tls"
        val ssUri = "ss://YWVzLTI1Ni1nY206cGFzcw@example.com:8388"
        val xrayRawJson = """{"outbounds":[{"protocol":"vless","settings":{}}]}"""
        val singBoxRawJson = """{"outbounds":[{"type":"vless","server":"example.com"}]}"""

        // Supported standard configs route to Xray when libxray.so is present
        assertTrue(XrayConfigBuilder.isXrayCompatible(vlessXhttp))
        assertTrue(XrayConfigBuilder.isXrayCompatible("hy2://pass@example.com:443"))
        assertTrue(XrayConfigBuilder.isXrayCompatible("hysteria2://pass@example.com:443"))
        assertTrue(XrayConfigBuilder.isXrayCompatible("""{"outbounds":[{"protocol":"hysteria","settings":{"version":2}}]}"""))
        assertTrue(SingBoxEngineManager.shouldUseXray(vlessXhttp, hasXrayBinary = true))
        assertTrue(SingBoxEngineManager.shouldUseXray(vmessUri, hasXrayBinary = true))
        assertTrue(SingBoxEngineManager.shouldUseXray(trojanUri, hasXrayBinary = true))
        assertTrue(SingBoxEngineManager.shouldUseXray(ssUri, hasXrayBinary = true))
        assertTrue(SingBoxEngineManager.shouldUseXray("hy2://pass@example.com:443", hasXrayBinary = true))
        assertTrue(SingBoxEngineManager.shouldUseXray("hysteria2://pass@example.com:443", hasXrayBinary = true))
        assertTrue(SingBoxEngineManager.shouldUseXray(xrayRawJson, hasXrayBinary = true))

        // Xray-only: missing binary or unsupported protocols do not route to sing-box
        assertFalse(SingBoxEngineManager.shouldUseXray(vlessXhttp, hasXrayBinary = false))

        // Legacy/non-Xray protocols and raw sing-box JSON are rejected cleanly
        for (legacy in listOf(
            "hysteria://pass@example.com:443",
            "tuic://uuid:pass@example.com:443",
            "wg://example.com:51820",
            "wireguard://example.com:51820",
            "ssh://user@example.com:22",
            "socks5://user:pass@example.com:1080",
            "http://example.com:8080",
            singBoxRawJson,
            ""
        )) {
            assertFalse(XrayConfigBuilder.isXrayCompatible(legacy))
            assertFalse(SingBoxEngineManager.shouldUseXray(legacy, hasXrayBinary = true))
        }
        assertTrue(SingBoxEngineManager.UNSUPPORTED_PROTOCOL_ERROR.contains("Xray-core"))
    }

    @Test
    fun xrayEnvironmentAndLogLineForwarding() {
        val off = DialDesyncConfig(mode = DialDesyncMode.OFF)
        val inherit = DialDesyncConfig(mode = DialDesyncMode.INHERIT)
        val active = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")

        // Runtime env: DISCOVERED_DPI_EVASION must NEVER be set (spec flows only via sockopt JSON).
        assertFalse(SingBoxEngineManager.resolveXrayEnvironment(null).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertFalse(SingBoxEngineManager.resolveXrayEnvironment(off).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertFalse(SingBoxEngineManager.resolveXrayEnvironment(inherit).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertFalse(SingBoxEngineManager.resolveXrayEnvironment(active).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertEquals("warn", SingBoxEngineManager.resolveXrayEnvironment(active, "warn")[SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR])
        assertEquals("error", SingBoxEngineManager.resolveXrayEnvironment(active, "error")[SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR])
        assertEquals("debug", SingBoxEngineManager.resolveXrayEnvironment(active, "debug")[SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR])

        // Ephemeral env: also NEVER sets DISCOVERED_DPI_EVASION; forwards normalized log level.
        assertFalse(SingBoxEngineManager.resolveEphemeralXrayEnvironment(off).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertFalse(SingBoxEngineManager.resolveEphemeralXrayEnvironment(inherit).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertFalse(SingBoxEngineManager.resolveEphemeralXrayEnvironment(active).containsKey(XrayConfigBuilder.DPI_EVASION_ENV_VAR))
        assertEquals("warn", SingBoxEngineManager.resolveEphemeralXrayEnvironment(active, "warning")[SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR])
        assertEquals("debug", SingBoxEngineManager.resolveEphemeralXrayEnvironment(active, "trace")[SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR])

        // Log line cleanup strips ANSI codes while preserving [DpiEvasion] events
        val raw = "\u001B[32m[DpiEvasion] dns-redirect chatgpt.com -> 104.18.32.47\u001B[0m  "
        assertEquals("[DpiEvasion] dns-redirect chatgpt.com -> 104.18.32.47", SingBoxEngineManager.cleanXrayLogLine(raw))
        val spam = "2026/12/23 19:55:10 [Warning] protocol error: received DATA after END_STREAM"
        assertEquals("", SingBoxEngineManager.cleanXrayLogLine(spam))
    }

    @Test
    fun xrayResourceCapsClampAndPresetMapping() {
        // Clamp checks
        assertEquals("16MiB", SingBoxEngineManager.clampGoMemLimit("8MiB"))
        assertEquals("512MiB", SingBoxEngineManager.clampGoMemLimit("2048MiB"))
        assertEquals("96MiB", SingBoxEngineManager.clampGoMemLimit("96MB"))
        assertEquals("48MiB", SingBoxEngineManager.clampGoMemLimit("Auto"))
        assertEquals("48MiB", SingBoxEngineManager.clampGoMemLimit(""))
        assertEquals("1", SingBoxEngineManager.clampGoMaxProcs("0"))
        assertEquals("8", SingBoxEngineManager.clampGoMaxProcs("32"))
        assertNull(SingBoxEngineManager.clampGoMaxProcs("Auto"))
        assertNull(SingBoxEngineManager.clampGoMaxProcs(""))
        assertEquals("10", SingBoxEngineManager.clampGoGc("5"))
        assertEquals("200", SingBoxEngineManager.clampGoGc("500"))
        assertEquals("75", SingBoxEngineManager.clampGoGc("75%"))
        assertEquals("50", SingBoxEngineManager.clampGoGc("invalid"))

        // Preset mappings: ECO / BALANCED / TURBO
        val eco = VpnConfig().applyEngineLabPreset(EngineLabPreset.ECO)
        val ecoEnv = SingBoxEngineManager.resolveXrayEnvironment(null, "warn", eco.goMemLimit, eco.goMaxProcs, eco.goGc)
        assertEquals("32MiB", ecoEnv["GOMEMLIMIT"])
        assertEquals("1", ecoEnv["GOMAXPROCS"])
        assertEquals("25", ecoEnv["GOGC"])

        val bal = VpnConfig().applyEngineLabPreset(EngineLabPreset.BALANCED)
        val balEnv = SingBoxEngineManager.resolveXrayEnvironment(null, "warn", bal.goMemLimit, bal.goMaxProcs, bal.goGc)
        assertEquals("48MiB", balEnv["GOMEMLIMIT"])
        assertEquals("2", balEnv["GOMAXPROCS"])
        assertEquals("50", balEnv["GOGC"])

        val turbo = VpnConfig().applyEngineLabPreset(EngineLabPreset.TURBO)
        val turboEnv = SingBoxEngineManager.resolveXrayEnvironment(null, "warn", turbo.goMemLimit, turbo.goMaxProcs, turbo.goGc)
        assertEquals("64MiB", turboEnv["GOMEMLIMIT"])
        assertEquals("4", turboEnv["GOMAXPROCS"])
        assertEquals("100", turboEnv["GOGC"])
    }

    @Test
    fun xrayDeathWatcherUnexpectedExitVsIntentionalStop() {
        class FakeProcess(private val code: Int) : Process() {
            private val exitLatch = java.util.concurrent.CountDownLatch(1)
            fun triggerExit() = exitLatch.countDown()
            override fun getOutputStream() = java.io.ByteArrayOutputStream()
            override fun getInputStream() = java.io.ByteArrayInputStream(ByteArray(0))
            override fun getErrorStream() = java.io.ByteArrayInputStream(ByteArray(0))
            override fun waitFor(): Int {
                exitLatch.await()
                return code
            }
            override fun exitValue(): Int = code
            override fun destroy() {
                exitLatch.countDown()
            }
        }

        val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
        )
        try {
            // 1. Unexpected exit fires callback once with exit code.
            val unexpectedProc = FakeProcess(137)
            val unexpectedLatch = java.util.concurrent.CountDownLatch(1)
            val seenCodes = java.util.Collections.synchronizedList(mutableListOf<Int>())
            val currentGen = java.util.concurrent.atomic.AtomicLong(1L)
            SingBoxEngineManager.startDeathWatcher(
                scope = scope,
                proc = unexpectedProc,
                gen = 1L,
                currentGen = { currentGen.get() },
                intentionalStop = java.util.concurrent.atomic.AtomicBoolean(false),
                label = "xray-core"
            ) { code ->
                seenCodes.add(code)
                unexpectedLatch.countDown()
            }
            unexpectedProc.triggerExit()
            assertTrue("Expected unexpected exit callback", unexpectedLatch.await(3, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals(listOf(137), seenCodes)

            // 2. Intentional stop suppresses callback.
            val intentionalProc = FakeProcess(143)
            val intentionalFlag = java.util.concurrent.atomic.AtomicBoolean(false)
            val intentionalFired = java.util.concurrent.atomic.AtomicBoolean(false)
            val intentionalJob = SingBoxEngineManager.startDeathWatcher(
                scope = scope,
                proc = intentionalProc,
                gen = 2L,
                currentGen = { 2L },
                intentionalStop = intentionalFlag,
                label = "xray-core"
            ) { intentionalFired.set(true) }
            intentionalFlag.set(true)
            intentionalProc.destroy()
            kotlinx.coroutines.runBlocking { intentionalJob.join() }
            assertFalse("Intentional stop must not fire watchdog", intentionalFired.get())

            // 3. Generation mismatch (restart / network switch) suppresses callback.
            val staleProc = FakeProcess(1)
            val staleFired = java.util.concurrent.atomic.AtomicBoolean(false)
            val genRef = java.util.concurrent.atomic.AtomicLong(10L)
            val staleJob = SingBoxEngineManager.startDeathWatcher(
                scope = scope,
                proc = staleProc,
                gen = 10L,
                currentGen = { genRef.get() },
                intentionalStop = java.util.concurrent.atomic.AtomicBoolean(false),
                label = "xray-core"
            ) { staleFired.set(true) }
            genRef.set(11L)
            staleProc.triggerExit()
            kotlinx.coroutines.runBlocking { staleJob.join() }
            assertFalse("Stale generation exit must not fire watchdog", staleFired.get())
        } finally {
            scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        }
    }

    @Test
    fun xrayLogLevelFollowsUserSettingUriAndRawJson() {
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls"
        val rawJson = """{"log":{"loglevel":"info"},"outbounds":[{"protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"}}]}"""

        val cases = listOf("warn" to "warning", "error" to "error", "debug" to "debug", "info" to "info")
        for ((input, expected) in cases) {
            val uriOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(vlessUri, logLevel = input).getOrThrow())
            assertEquals(expected, uriOut.getJSONObject("log").getString("loglevel"))
            val rawOut = JSONObject(
                XrayConfigBuilder.buildRuntimeConfig(
                    rawJson,
                    logLevel = input,
                    dpiEvasion = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
                ).getOrThrow()
            )
            assertEquals(expected, rawOut.getJSONObject("log").getString("loglevel"))
            assertEquals(
                "dns.auto.chatgpt.com",
                rawOut.getJSONArray("outbounds").getJSONObject(0)
                    .getJSONObject("streamSettings").getJSONObject("sockopt").getString("dpiEvasion")
            )
        }
    }

    @Test
    fun toDpiEvasionSpecMatrixIncludesLegacyDecoyTtl() {
        assertNull(DialDesyncConfig(mode = DialDesyncMode.OFF).toDpiEvasionSpec())
        assertNull(DialDesyncConfig(mode = DialDesyncMode.INHERIT).toDpiEvasionSpec())
        assertEquals(
            "8.chatgpt.com",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "chatgpt.com", decoyTtl = "8").toDpiEvasionSpec()
        )
        assertEquals(
            "auto.chatgpt.com",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "chatgpt.com", decoyTtl = "10").toDpiEvasionSpec()
        )
        assertEquals(
            "dns.auto.chatgpt.com",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com", decoyTtl = "8").toDpiEvasionSpec()
        )
        assertEquals(
            "strict.hello.17.chatgpt.com",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "strict.hello.17.chatgpt.com", decoyTtl = "10").toDpiEvasionSpec()
        )
        assertEquals(
            "ipopt.chatgpt.com",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "ipopt.chatgpt.com").toDpiEvasionSpec()
        )
        assertEquals(
            "md5.chatgpt.com",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "md5.chatgpt.com").toDpiEvasionSpec()
        )
        assertEquals(
            "hex.1603010004aabbccdd",
            DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "hex.1603010004aabbccdd").toDpiEvasionSpec()
        )
    }

    @Test
    fun xrayChainModeOmitsDpiEvasionSockoptAndReportsBypass() {
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls"
        val active = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
        val chainRoot = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                vlessUri,
                logLevel = "warn",
                dpiEvasion = active,
                upstreamSocksPort = 10808
            ).getOrThrow()
        )
        val sockopt = chainRoot.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("sockopt")
        assertEquals("upstream-chain", sockopt.getString("dialerProxy"))
        assertFalse(sockopt.has("dpiEvasion"))
        assertEquals("bypassed(chain)", SingBoxEngineManager.formatStartupDpiEvasionLabel(active, 10808))
        assertEquals(active.summaryLabel(), SingBoxEngineManager.formatStartupDpiEvasionLabel(active, null))

        val rawJson = """{"outbounds":[{"protocol":"vless","settings":{},"streamSettings":{"sockopt":{"dpiEvasion":"dns.auto.chatgpt.com"}}}]}"""
        val rawChain = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(rawJson, dpiEvasion = active, upstreamSocksPort = 10808).getOrThrow()
        )
        val rawStream = rawChain.getJSONArray("outbounds").getJSONObject(0).getJSONObject("streamSettings")
        val rawSockopt = rawStream.getJSONObject("sockopt")
        assertEquals("upstream-chain", rawSockopt.getString("dialerProxy"))
        assertFalse(rawSockopt.has("dpiEvasion"))
        assertEquals(45, rawSockopt.getInt("tcpKeepAliveInterval"))
        val rawChainUpstream = rawChain.getJSONArray("outbounds").getJSONObject(1)
        assertEquals("upstream-chain", rawChainUpstream.getString("tag"))
        assertEquals("socks", rawChainUpstream.getString("protocol"))
        assertEquals(10808, rawChainUpstream.getJSONObject("settings").getInt("port"))
    }

    @Test
    fun dpiEvasionTuningSpecRoundTripAndClamp() {
        val active = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
        // Default tuning keeps exact dot-syntax spec unchanged (settle defaults 10ms / 10%).
        assertEquals(10, DpiEvasionTuningParams.DEFAULT.settleFloorMs)
        assertEquals(10, DpiEvasionTuningParams.DEFAULT.settleRttPct)
        assertEquals("dns.auto.chatgpt.com", active.toDpiEvasionSpec(DpiEvasionTuningParams.DEFAULT))
        assertEquals("dns.auto.chatgpt.com", active.toDpiEvasionSpec(DpiEvasionTuningParams(settleFloorMs = 10, settleRttPct = 10)))
        assertEquals("dns.auto.chatgpt.com", XrayConfigBuilder.formatDpiEvasionSpec(active))

        // Only overridden parameters are appended.
        val partial = DpiEvasionTuningParams(settleFloorMs = 20, prewarmIdleSecs = 12)
        assertEquals(
            "dns.auto.chatgpt.com;settle_floor_ms=20;prewarm_idle_s=12",
            active.toDpiEvasionSpec(partial)
        )

        // Out-of-range values clamp cleanly.
        val clamped = DpiEvasionTuningParams(
            settleFloorMs = 1,
            settleRttPct = 99,
            burstRxBytes = 100,
            burstTxBytes = 999999,
            sustainedRxBytes = 999999,
            sustainedTxBytes = 1,
            prewarmMaxPerKey = 9,
            prewarmIdleSecs = 999
        ).clamped()
        assertEquals(5, clamped.settleFloorMs)
        assertEquals(50, clamped.settleRttPct)
        assertEquals(4096, clamped.burstRxBytes)
        assertEquals(65536, clamped.burstTxBytes)
        assertEquals(65536, clamped.sustainedRxBytes)
        assertEquals(512, clamped.sustainedTxBytes)
        assertEquals(4, clamped.prewarmMaxPerKey)
        assertEquals(60, clamped.prewarmIdleSecs)

        // VpnConfig JSON round-trip and reset.
        val customCfg = VpnConfig(
            sbDpiSettleFloorMs = 18,
            sbDpiSettleRttPct = 30,
            sbDpiBurstRxBytes = 20480,
            sbDpiPrewarmMaxPerKey = 0,
            sbDpiPrewarmIdleSecs = 15
        )
        val restored = VpnConfig.fromBackupJson(customCfg.toSafeBackupJson()).getOrThrow()
        assertEquals(customCfg.dpiEvasionTuningParams(), restored.dpiEvasionTuningParams())
        assertEquals(DpiEvasionTuningParams.DEFAULT, restored.resetSingBoxTuningDefaults().dpiEvasionTuningParams())

        // buildRuntimeConfig embeds tuned spec into sockopt.dpiEvasion.
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls"
        val built = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                vlessUri,
                dpiEvasion = active,
                dpiTuning = partial
            ).getOrThrow()
        )
        val spec = built.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("sockopt").getString("dpiEvasion")
        assertEquals("dns.auto.chatgpt.com;settle_floor_ms=20;prewarm_idle_s=12", spec)

        // Phase B: force_strategy and shard params round-trip, default omission, and clamps.
        val shardParams = DpiEvasionTuningParams(
            forceStrategy = "SHARD",
            shardChunkMin = 0,
            shardChunkMax = 999,
            shardDelayMinMs = 99,
            shardDelayMaxMs = 1,
            shardBudgetMs = 999,
            shardMaxSegments = 4
        ).clamped()
        assertEquals("shard", shardParams.forceStrategy)
        assertEquals(1, shardParams.shardChunkMin)
        assertEquals(32, shardParams.shardChunkMax)
        assertEquals(20, shardParams.shardDelayMinMs)
        assertEquals(20, shardParams.shardDelayMaxMs)
        assertEquals(300, shardParams.shardBudgetMs)
        assertEquals(16, shardParams.shardMaxSegments)
        assertEquals(
            "dns.auto.chatgpt.com;force_strategy=shard;shard_chunk_min=1;shard_chunk_max=32;shard_delay_min_ms=20;shard_delay_max_ms=20;shard_budget_ms=300;shard_max_segments=16",
            active.toDpiEvasionSpec(shardParams)
        )
        assertEquals("auto", DpiEvasionTuningParams.normalizeForceStrategy("invalid"))
        val shardCfg = VpnConfig(
            sbDpiForceStrategy = "shard",
            sbDpiShardChunkMin = 4,
            sbDpiShardChunkMax = 10,
            sbDpiShardDelayMinMs = 3,
            sbDpiShardDelayMaxMs = 9,
            sbDpiShardBudgetMs = 150,
            sbDpiShardMaxSegments = 64
        )
        val shardRestored = VpnConfig.fromBackupJson(shardCfg.toSafeBackupJson()).getOrThrow()
        assertEquals(shardCfg.dpiEvasionTuningParams(), shardRestored.dpiEvasionTuningParams())
        assertEquals(DpiEvasionTuningParams.DEFAULT, shardRestored.resetSingBoxTuningDefaults().dpiEvasionTuningParams())
    }

    @Test
    fun forceStrategyPersistenceRoundTripAllValues() {
        val active = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls"
        val cases = listOf(
            "auto" to "dns.auto.chatgpt.com",
            "decoy" to "dns.auto.chatgpt.com;force_strategy=decoy",
            "shard" to "dns.auto.chatgpt.com;force_strategy=shard"
        )
        for ((strategy, expectedSpec) in cases) {
            val saved = VpnConfig(sbDpiForceStrategy = strategy)
            val json = saved.toSafeBackupJson()
            val reloaded = VpnConfig.fromBackupJson(json).getOrThrow()
            assertEquals("persisted strategy mismatch for $strategy", strategy, reloaded.sbDpiForceStrategy)
            assertEquals(strategy, reloaded.dpiEvasionTuningParams().forceStrategy)
            assertEquals(expectedSpec, active.toDpiEvasionSpec(reloaded.dpiEvasionTuningParams()))

            val built = JSONObject(
                XrayConfigBuilder.buildRuntimeConfig(
                    vlessUri,
                    dpiEvasion = active,
                    dpiTuning = reloaded.dpiEvasionTuningParams()
                ).getOrThrow()
            )
            val wireSpec = built.getJSONArray("outbounds").getJSONObject(0)
                .getJSONObject("streamSettings").getJSONObject("sockopt").getString("dpiEvasion")
            assertEquals("wire spec mismatch for $strategy", expectedSpec, wireSpec)
            assertEquals("auto", reloaded.resetSingBoxTuningDefaults().sbDpiForceStrategy)
        }
    }

    @Test
    fun forceStrategyAutosaveOnSelectionGuardsInitialCheck() {
        var persisted = mutableListOf<String>()
        var cfg = VpnConfig(sbDpiForceStrategy = "shard")
        var cur = cfg.dpiEvasionTuningParams()

        // Initial programmatic check() while opening the dialog must NOT persist or overwrite.
        val afterInit = DpiEvasionTuningParams.applyForceStrategyAutosave(cur, "auto", isInitializing = true) { updated ->
            persisted += updated.forceStrategy
            cfg = cfg.withDpiEvasionTuning(updated)
        }
        assertEquals("shard", afterInit.forceStrategy)
        assertEquals("shard", cfg.sbDpiForceStrategy)
        assertTrue(persisted.isEmpty())

        // Selecting auto, decoy, shard immediately persists each transition; duplicate selection is skipped.
        for (target in listOf("auto", "auto", "decoy", "shard", "shard")) {
            cur = DpiEvasionTuningParams.applyForceStrategyAutosave(cur, target, isInitializing = false) { updated ->
                persisted += updated.forceStrategy
                cfg = cfg.withDpiEvasionTuning(updated)
            }
        }
        assertEquals(listOf("auto", "decoy", "shard"), persisted)
        assertEquals("shard", cfg.sbDpiForceStrategy)

        // Persisted JSON reflects the last autosaved selection.
        val reloaded = VpnConfig.fromBackupJson(cfg.toSafeBackupJson()).getOrThrow()
        assertEquals("shard", reloaded.sbDpiForceStrategy)
    }

    @Test
    fun forceShardIndependentOfDecoyOffAndLogIdentity() {
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls"
        val decoyOff = DialDesyncConfig(mode = DialDesyncMode.OFF)
        val forceShard = DpiEvasionTuningParams(forceStrategy = "shard", shardChunkMin = 4, shardBudgetMs = 80)

        // Decoy OFF + force_strategy=shard MUST still emit pre-handshake dpiEvasion spec carrying tuning suffix.
        val builtShard = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                vlessUri,
                dpiEvasion = decoyOff,
                dpiTuning = forceShard
            ).getOrThrow()
        )
        val sockoptShard = builtShard.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").optJSONObject("sockopt")
        val shardSpec = sockoptShard?.optString("dpiEvasion").orEmpty()
        assertTrue("expected non-empty dpiEvasion spec for decoy OFF + force shard", shardSpec.contains("force_strategy=shard"))
        assertTrue("expected shard tuning params preserved", shardSpec.contains("shard_chunk_min=4") && shardSpec.contains("shard_budget_ms=80"))

        // Decoy OFF + force_strategy=auto keeps dpiEvasion omitted.
        val builtAutoOff = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                vlessUri,
                dpiEvasion = decoyOff,
                dpiTuning = DpiEvasionTuningParams.DEFAULT
            ).getOrThrow()
        )
        val sockoptAutoOff = builtAutoOff.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").optJSONObject("sockopt")
        assertTrue(sockoptAutoOff == null || !sockoptAutoOff.has("dpiEvasion"))

        // Chain mode still bypasses dpiEvasion even with force_strategy=shard.
        val builtChain = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                vlessUri,
                dpiEvasion = decoyOff,
                upstreamSocksPort = 10808,
                dpiTuning = forceShard
            ).getOrThrow()
        )
        val sockoptChain = builtChain.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").optJSONObject("sockopt")
        assertTrue(sockoptChain == null || !sockoptChain.has("dpiEvasion"))

        // Log identity slugs & summary.md line include force_strategy.
        val baseMeta = DiagnosticSessionMetadata(
            buildTag = "v1.1.0-debug-b267",
            versionName = "1.1.0",
            coreName = "Xray",
            coreVersion = "v26.12.22",
            tunnelChain = "Xray Only",
            outboundProtocol = "vless",
            profileLabel = "test",
            androidApi = 35,
            abi = "arm64-v8a",
            networkType = "wifi",
            iface = "wlan0",
            mtu = 1500
        )
        assertEquals("off", baseMeta.copy(dpiMode = "off", dpiForceStrategy = "auto").shortDpiSlug())
        assertEquals("auto", baseMeta.copy(dpiMode = "auto.chatgpt.com", dpiForceStrategy = "auto").shortDpiSlug())
        assertEquals("force-decoy", baseMeta.copy(dpiMode = "auto.chatgpt.com", dpiForceStrategy = "decoy").shortDpiSlug())
        assertEquals("force-shard", baseMeta.copy(dpiMode = "off", dpiForceStrategy = "shard").shortDpiSlug())
        assertEquals("force-combo", baseMeta.copy(dpiMode = "off", dpiForceStrategy = "combo").shortDpiSlug())

        // Decoy OFF + force_strategy=combo emits base decoy_sni spec carrying tuning suffix.
        val forceCombo = DpiEvasionTuningParams(forceStrategy = "combo", shardChunkMin = 5, shardBudgetMs = 90)
        val builtCombo = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                vlessUri,
                dpiEvasion = decoyOff,
                dpiTuning = forceCombo
            ).getOrThrow()
        )
        val comboSpec = builtCombo.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").optJSONObject("sockopt")?.optString("dpiEvasion").orEmpty()
        assertTrue("expected non-empty dpiEvasion spec for decoy OFF + force combo", comboSpec.contains("force_strategy=combo"))
        assertTrue("expected combo shard params preserved", comboSpec.contains("shard_chunk_min=5") && comboSpec.contains("shard_budget_ms=90"))

        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        val bundle = buf.buildBundle(baseMeta.copy(dpiMode = "off", dpiForceStrategy = "shard"))
        assertTrue("summary.md must include force_strategy=shard", bundle.summaryMarkdown.contains("force_strategy=`shard`"))
        val comboBundle = buf.buildBundle(baseMeta.copy(dpiMode = "off", dpiForceStrategy = "combo"))
        assertTrue("summary.md must include force_strategy=combo", comboBundle.summaryMarkdown.contains("force_strategy=`combo`"))
    }

    @Test
    fun xrayConfigBuilderAppliesConservativeReuseDefaultsAndPreservesOverrides() {
        // Prewarm defaults to disabled (0) and omits prewarm_max from spec suffix.
        assertEquals(0, DpiEvasionTuningParams.DEFAULT.prewarmMaxPerKey)
        assertEquals("", DpiEvasionTuningParams.DEFAULT.toSpecSuffix())
        assertEquals(";prewarm_max=1", DpiEvasionTuningParams(prewarmMaxPerKey = 1).toSpecSuffix())

        // splithttp / xhttp URI gets bounded xmux defaults.
        val xhttpUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=splithttp&security=tls&sni=example.com&path=/api&mode=packet-up"
        val xhttpRoot = JSONObject(XrayConfigBuilder.buildRuntimeConfig(xhttpUri).getOrThrow())
        val xhttpOut = xhttpRoot.getJSONArray("outbounds").getJSONObject(0)
        val policyLevel0 = xhttpRoot.getJSONObject("policy").getJSONObject("levels").getJSONObject("0")
        assertEquals(64, policyLevel0.getInt("bufferSize"))
        assertEquals(6, policyLevel0.getInt("handshake"))
        assertEquals(300, policyLevel0.getInt("connIdle"))
        val xmux = xhttpOut.getJSONObject("streamSettings").getJSONObject("xhttpSettings").getJSONObject("xmux")
        assertEquals(8, xmux.getInt("maxConcurrency"))
        assertFalse("xmux must never contain both maxConnections and maxConcurrency", xmux.has("maxConnections"))
        assertEquals(32, xmux.getInt("cMaxReuseTimes"))
        assertEquals("600-900", xmux.getString("hMaxRequestTimes"))
        assertEquals("1800-3000", xmux.getString("hMaxReusableSecs"))
        assertEquals(30, xmux.getInt("hKeepAlivePeriod"))
        assertEquals(45, xhttpOut.getJSONObject("streamSettings").getJSONObject("sockopt").getInt("tcpKeepAliveInterval"))
        assertFalse("xhttp should use xmux, not outbound mux", xhttpOut.has("mux"))

        // ws URI gets conservative outbound mux defaults.
        val wsUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=ws&security=tls&sni=example.com&path=/ws"
        val wsOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(wsUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        val wsMux = wsOut.getJSONObject("mux")
        assertTrue(wsMux.getBoolean("enabled"))
        assertEquals(8, wsMux.getInt("concurrency"))

        // plain tcp URI gets neither mux nor xmux.
        val tcpUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls&sni=example.com"
        val tcpOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(tcpUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertFalse(tcpOut.has("mux"))

        // URI extra.xmux override wins (default xmux must not be added).
        val customExtra = java.net.URLEncoder.encode("""{"xmux":{"maxConnections":1,"cMaxReuseTimes":4}}""", "UTF-8")
        val xhttpOverrideUri = "$xhttpUri&extra=$customExtra"
        val xhttpOverrideSettings = JSONObject(XrayConfigBuilder.buildRuntimeConfig(xhttpOverrideUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("xhttpSettings")
        assertFalse("must not inject xmux when extra.xmux is set", xhttpOverrideSettings.has("xmux"))
        val overrideXmux = xhttpOverrideSettings.getJSONObject("extra").getJSONObject("xmux")
        assertEquals(1, overrideXmux.getInt("maxConnections"))
        assertFalse("must not add maxConcurrency when user extra.xmux sets maxConnections", overrideXmux.has("maxConcurrency"))

        // Raw JSON explicit mux=false on ws + explicit policy/tcpKeepAliveInterval win over defaults.
        val rawWsJson = """
            {
              "policy": {"levels": {"0": {"bufferSize": 32}}},
              "outbounds": [
                {
                  "tag": "proxy",
                  "protocol": "vless",
                  "settings": {"address": "example.com", "port": 443, "id": "11111111-2222-3333-4444-555555555555"},
                  "streamSettings": {"network": "ws", "security": "tls", "sockopt": {"tcpKeepAliveInterval": 15}},
                  "mux": {"enabled": false, "concurrency": -1}
                }
              ]
            }
        """.trimIndent()
        val rawWsRoot = JSONObject(XrayConfigBuilder.buildRuntimeConfig(rawWsJson).getOrThrow())
        assertEquals(32, rawWsRoot.getJSONObject("policy").getJSONObject("levels").getJSONObject("0").getInt("bufferSize"))
        val rawWsOut = rawWsRoot.getJSONArray("outbounds").getJSONObject(0)
        assertEquals(15, rawWsOut.getJSONObject("streamSettings").getJSONObject("sockopt").getInt("tcpKeepAliveInterval"))
        assertFalse("raw JSON explicit mux.enabled=false must win", rawWsOut.getJSONObject("mux").getBoolean("enabled"))
        assertEquals(-1, rawWsOut.getJSONObject("mux").getInt("concurrency"))
    }

    @Test
    fun xrayConfigBuilderPresetMatrixAndCustomOverrides() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls&sni=example.com"
        val presets = listOf(
            Triple(io.aethervpn.android.core.EngineLabPreset.ECO, Triple(32, 180, 60), Pair(256, 131072)),
            Triple(io.aethervpn.android.core.EngineLabPreset.BALANCED, Triple(64, 300, 45), Pair(384, 196608)),
            Triple(io.aethervpn.android.core.EngineLabPreset.TURBO, Triple(128, 300, 30), Pair(512, 262144))
        )
        for ((preset, xrayExpected, hevExpected) in presets) {
            val cfg = VpnConfig().applyEngineLabPreset(preset)
            assertEquals(preset, cfg.detectEngineLabPreset())
            assertEquals(xrayExpected.first, cfg.xrayPolicyBufferSizeKb)
            assertEquals(xrayExpected.second, cfg.xrayPolicyConnIdleSec)
            assertEquals(xrayExpected.third, cfg.xrayTcpKeepAliveIntervalSec)
            assertEquals(hevExpected.first, cfg.hevMaxSessionCount)
            assertEquals(hevExpected.second, cfg.hevTcpBufferSizeBytes)

            val root = JSONObject(
                XrayConfigBuilder.buildRuntimeConfig(
                    rawUriOrJson = uri,
                    policyBufferSizeKb = cfg.xrayPolicyBufferSizeKb,
                    policyConnIdleSec = cfg.xrayPolicyConnIdleSec,
                    tcpKeepAliveIntervalSec = cfg.xrayTcpKeepAliveIntervalSec
                ).getOrThrow()
            )
            val level0 = root.getJSONObject("policy").getJSONObject("levels").getJSONObject("0")
            assertEquals("${preset.name} bufferSize", xrayExpected.first, level0.getInt("bufferSize"))
            assertEquals("${preset.name} connIdle", xrayExpected.second, level0.getInt("connIdle"))
            val keepAlive = root.getJSONArray("outbounds").getJSONObject(0)
                .getJSONObject("streamSettings").getJSONObject("sockopt").getInt("tcpKeepAliveInterval")
            assertEquals("${preset.name} tcpKeepAliveInterval", xrayExpected.third, keepAlive)
        }

        // Stored custom values survive builder without preset clobbering.
        val customCfg = VpnConfig(
            xrayPolicyBufferSizeKb = 96,
            xrayPolicyConnIdleSec = 240,
            xrayTcpKeepAliveIntervalSec = 20
        )
        val customRoot = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                rawUriOrJson = uri,
                policyBufferSizeKb = customCfg.xrayPolicyBufferSizeKb,
                policyConnIdleSec = customCfg.xrayPolicyConnIdleSec,
                tcpKeepAliveIntervalSec = customCfg.xrayTcpKeepAliveIntervalSec
            ).getOrThrow()
        )
        val customLevel0 = customRoot.getJSONObject("policy").getJSONObject("levels").getJSONObject("0")
        assertEquals(96, customLevel0.getInt("bufferSize"))
        assertEquals(240, customLevel0.getInt("connIdle"))
        assertEquals(
            20,
            customRoot.getJSONArray("outbounds").getJSONObject(0)
                .getJSONObject("streamSettings").getJSONObject("sockopt").getInt("tcpKeepAliveInterval")
        )
    }

    @Test
    fun xrayConfigBuilderSniffingQuicOnlyAndRuleMatches() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls&sni=example.com"
        val root = JSONObject(XrayConfigBuilder.buildRuntimeConfig(uri).getOrThrow())
        val sniffing = root.getJSONArray("inbounds").getJSONObject(0).getJSONObject("sniffing")
        assertTrue(sniffing.getBoolean("enabled"))
        assertTrue(sniffing.getBoolean("routeOnly"))
        val destOverride = sniffing.getJSONArray("destOverride")
        assertEquals(1, destOverride.length())
        assertEquals("quic", destOverride.getString(0))

        // Verify Google-QUIC allow rule stays ordered before generic UDP:443 block rule.
        val rules = root.getJSONObject("routing").getJSONArray("rules")
        var googleQuicIdx = -1
        var blockQuicIdx = -1
        for (i in 0 until rules.length()) {
            val r = rules.getJSONObject(i)
            if (r.optString("network") == "udp" && r.optString("port") == "443") {
                val domains = r.optJSONArray("domain")
                if (domains != null && r.optString("outboundTag") == "proxy") {
                    googleQuicIdx = i
                    assertTrue(domains.toString().contains("domain:google.com"))
                } else if (domains == null && r.optString("outboundTag") == "block") {
                    blockQuicIdx = i
                }
            }
        }
        assertTrue("Expected Google-QUIC UDP:443 allow rule", googleQuicIdx >= 0)
        assertTrue("Expected fallback UDP:443 block rule", blockQuicIdx > googleQuicIdx)
    }

    @Test
    fun xrayConfigBuilderHysteria2SchemaSniInsecureAndNoDpiOrMux() {
        val activeDpi = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "example.com")
        val pinHex = "aa".repeat(32)
        for (scheme in listOf("hy2", "hysteria2")) {
            val uri = "$scheme://my-secret-auth@hy2.example.com:8443?sni=cdn.example.com&insecure=1&pinSHA256=$pinHex#HY2Node"
            val configStr = XrayConfigBuilder.buildRuntimeConfig(uri, dpiEvasion = activeDpi).getOrThrow()
            assertFalse("must never emit allowInsecure", configStr.contains("allowInsecure"))
            val root = JSONObject(configStr)
            val out = root.getJSONArray("outbounds").getJSONObject(0)
            assertEquals("hysteria", out.getString("protocol"))
            val settings = out.getJSONObject("settings")
            assertEquals(2, settings.getInt("version"))
            assertEquals("hy2.example.com", settings.getString("address"))
            assertEquals(8443, settings.getInt("port"))
            assertFalse("must not force mux on Hysteria2", out.has("mux"))

            val ss = out.getJSONObject("streamSettings")
            assertEquals("hysteria", ss.getString("method"))
            assertFalse("must use method, not network, on Hysteria2", ss.has("network"))
            assertEquals("tls", ss.getString("security"))
            assertFalse("must not emit sockopt/dpiEvasion on Hysteria2 UDP", ss.has("sockopt"))

            val tls = ss.getJSONObject("tlsSettings")
            assertEquals("cdn.example.com", tls.getString("serverName"))
            assertEquals(pinHex, tls.getString("pinnedPeerCertSha256"))
            assertFalse(tls.has("allowInsecure"))

            val hs = ss.getJSONObject("hysteriaSettings")
            assertEquals(2, hs.getInt("version"))
            assertEquals("my-secret-auth", hs.getString("auth"))
        }

        // Default SNI falls back to host and allowInsecure is omitted when unset.
        val basicStr = XrayConfigBuilder.buildRuntimeConfig("hy2://pw@basic.example.com").getOrThrow()
        assertFalse(basicStr.contains("allowInsecure"))
        val basicRoot = JSONObject(basicStr)
        val basicOut = basicRoot.getJSONArray("outbounds").getJSONObject(0)
        assertEquals(443, basicOut.getJSONObject("settings").getInt("port"))
        val basicTls = basicOut.getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertEquals("basic.example.com", basicTls.getString("serverName"))
        assertFalse(basicTls.has("allowInsecure"))
    }

    @Test
    fun xrayConfigBuilderHysteria2PinSha256AndRejectsUnsupportedParamsByName() {
        val pin = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99"
        val pinRoot = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig("hy2://pw@hy2.example.com:443?pinSHA256=$pin").getOrThrow()
        )
        val pinTls = pinRoot.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertEquals(pin.replace(":", "").lowercase(), pinTls.getString("pinnedPeerCertSha256"))

        val rejectedCases = listOf(
            "hy2://pw@hy2.example.com:443?obfs=salamander&obfs-password=secret" to listOf("obfs", "obfs-password"),
            "hy2://pw@hy2.example.com:443?mport=20000-30000" to listOf("mport"),
            "hy2://pw@hy2.example.com:443?ech=ech.example.com" to listOf("ech"),
            "hy2://pw@hy2.example.com:443?pinSHA256=deadbeef" to listOf("pinSHA256")
        )
        for ((uri, expectedNames) in rejectedCases) {
            val res = XrayConfigBuilder.buildRuntimeConfig(uri)
            assertTrue("Expected failure for $uri", res.isFailure)
            val msg = res.exceptionOrNull()?.message.orEmpty()
            for (name in expectedNames) {
                assertTrue("Expected '$name' in error '$msg'", msg.contains(name, ignoreCase = true))
            }
        }
    }

    @Test
    fun xrayConfigBuilderHysteria2ChainModeRejected() {
        val res = XrayConfigBuilder.buildRuntimeConfig(
            rawUriOrJson = "hy2://pw@hy2.example.com:443?sni=hy2.example.com",
            upstreamSocksPort = 1819
        )
        assertTrue("Chain mode + hy2 must fail instead of falling back to direct", res.isFailure)
        val msg = res.exceptionOrNull()?.message.orEmpty()
        assertTrue("Expected chain mode error, got: $msg", msg.contains("Chain mode", ignoreCase = true))
        assertTrue("Expected Hysteria2 in error, got: $msg", msg.contains("Hysteria2", ignoreCase = true))

        val rawHyJson = """{"outbounds":[{"protocol":"hysteria","settings":{"version":2,"address":"hy2.example.com","port":443},"streamSettings":{"method":"hysteria","security":"tls","hysteriaSettings":{"version":2,"auth":"pw"}}}]}"""
        val rawRes = XrayConfigBuilder.buildRuntimeConfig(rawHyJson, upstreamSocksPort = 1819)
        assertTrue(rawRes.isFailure)
    }

    @Test
    fun xrayConfigBuilderTesterHysteria2Outbound() {
        val activeDpi = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "example.com")
        val pinHex = "bb".repeat(32)
        val out = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = "hy2://tester-auth@hy2.example.com:9443?sni=test.example.com&insecure=1&pcs=$pinHex",
            outboundTag = "probe-hy2-0",
            dpiEvasion = activeDpi
        ).getOrThrow()
        assertFalse("must never emit allowInsecure", out.toString().contains("allowInsecure"))
        assertEquals("probe-hy2-0", out.getString("tag"))
        assertEquals("hysteria", out.getString("protocol"))
        assertEquals(2, out.getJSONObject("settings").getInt("version"))
        assertEquals("hy2.example.com", out.getJSONObject("settings").getString("address"))
        assertEquals(9443, out.getJSONObject("settings").getInt("port"))
        assertFalse(out.has("mux"))
        val ss = out.getJSONObject("streamSettings")
        assertEquals("hysteria", ss.getString("method"))
        assertEquals("tls", ss.getString("security"))
        assertFalse(ss.has("sockopt"))
        assertEquals(2, ss.getJSONObject("hysteriaSettings").getInt("version"))
        assertEquals("tester-auth", ss.getJSONObject("hysteriaSettings").getString("auth"))
        assertEquals("test.example.com", ss.getJSONObject("tlsSettings").getString("serverName"))
        assertEquals(pinHex, ss.getJSONObject("tlsSettings").getString("pinnedPeerCertSha256"))
        assertFalse(ss.getJSONObject("tlsSettings").has("allowInsecure"))
    }

    @Test
    fun exportPrettyRuntimeConfigEmitsReimportableXrayJson() {
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?security=tls&type=ws&path=/ws#ExportVless"
        val exportedVless = XrayConfigBuilder.exportPrettyRuntimeConfig(vlessUri).getOrThrow()
        val exportedViaParser = SingBoxConfigParser.exportPrettyRuntimeConfig(vlessUri).getOrThrow()
        assertEquals(exportedVless, exportedViaParser)
        assertTrue("Exported Xray JSON must be re-importable", XrayConfigBuilder.isXrayCompatible(exportedVless))
        val firstVless = JSONObject(exportedVless).getJSONArray("outbounds").getJSONObject(0)
        assertEquals("vless", firstVless.getString("protocol"))
        assertFalse("Must emit Xray 'protocol', not sing-box 'type'", firstVless.has("type"))

        val hy2Uri = "hy2://export-auth@hy2.example.com:8443?sni=hy2.example.com#ExportHy2"
        val exportedHy2 = XrayConfigBuilder.exportPrettyRuntimeConfig(hy2Uri).getOrThrow()
        assertTrue(XrayConfigBuilder.isXrayCompatible(exportedHy2))
        val firstHy2 = JSONObject(exportedHy2).getJSONArray("outbounds").getJSONObject(0)
        assertEquals("hysteria", firstHy2.getString("protocol"))
        assertEquals("hysteria", firstHy2.getJSONObject("streamSettings").getString("method"))
        assertEquals("export-auth", firstHy2.getJSONObject("streamSettings").getJSONObject("hysteriaSettings").getString("auth"))
    }

    @Test
    fun xrayConfigBuilderAllowInsecureRemovedPcsVcnAndRawJsonStrip() {
        val pin = "01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF"
        val pinLower = pin.replace(":", "").lowercase()

        // insecure=1 / allowInsecure=true without pin or vcn rejected across all protocols.
        val rejectedUris = listOf(
            "vless://11111111-2222-3333-4444-555555555555@example.com:443?security=tls&allowInsecure=1",
            "trojan://secret@example.com:443?security=tls&insecure=1",
            "hy2://pw@example.com:443?insecure=1"
        )
        for (uri in rejectedUris) {
            val res = XrayConfigBuilder.buildRuntimeConfig(uri)
            assertTrue("Expected failure for $uri", res.isFailure)
            val msg = res.exceptionOrNull()?.message.orEmpty()
            assertTrue("Expected allowInsecure/insecure in '$msg'", msg.contains("allowInsecure", ignoreCase = true))
            assertTrue("Expected pinnedPeerCertSha256/pcs in '$msg'", msg.contains("pinnedPeerCertSha256", ignoreCase = true))
            assertTrue("Expected verifyPeerCertByName/vcn in '$msg'", msg.contains("verifyPeerCertByName", ignoreCase = true))
        }

        // pcs and vcn map cleanly and suppress allowInsecure.
        val vlessPcs = XrayConfigBuilder.buildRuntimeConfig(
            "vless://11111111-2222-3333-4444-555555555555@example.com:443?security=tls&allowInsecure=1&pcs=$pin&vcn=alt.example.com"
        ).getOrThrow()
        assertFalse(vlessPcs.contains("allowInsecure"))
        val vlessTls = JSONObject(vlessPcs).getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertEquals(pinLower, vlessTls.getString("pinnedPeerCertSha256"))
        assertEquals("alt.example.com", vlessTls.getString("verifyPeerCertByName"))

        // Invalid pcs rejected by name.
        val badPcs = XrayConfigBuilder.buildRuntimeConfig(
            "trojan://pw@example.com:443?security=tls&pcs=not-hex"
        )
        assertTrue(badPcs.isFailure)
        assertTrue(badPcs.exceptionOrNull()?.message.orEmpty().contains("pcs", ignoreCase = true))

        // Raw JSON: allowInsecure=true without pin/vcn rejected by name.
        val rawBad = """{"outbounds":[{"protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com","allowInsecure":true}}}]}"""
        val rawBadRes = XrayConfigBuilder.buildRuntimeConfig(rawBad)
        assertTrue(rawBadRes.isFailure)
        assertTrue(rawBadRes.exceptionOrNull()?.message.orEmpty().contains("allowInsecure", ignoreCase = true))
        assertTrue(XrayConfigBuilder.buildOutboundForTester(rawBad, "probe-raw-0").isFailure)

        // Raw JSON: allowInsecure=true with pinnedPeerCertSha256 strips allowInsecure cleanly.
        val rawWithPin = """{"outbounds":[{"protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com","allowInsecure":true,"pinnedPeerCertSha256":"$pinLower"}}}]}"""
        val rawStripped = XrayConfigBuilder.buildRuntimeConfig(rawWithPin).getOrThrow()
        assertFalse("raw JSON must strip allowInsecure", rawStripped.contains("allowInsecure"))
        assertEquals(
            pinLower,
            JSONObject(rawStripped).getJSONArray("outbounds").getJSONObject(0)
                .getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("pinnedPeerCertSha256")
        )
        val rawTesterOut = XrayConfigBuilder.buildOutboundForTester(rawWithPin, "probe-raw-1").getOrThrow()
        assertFalse("tester raw JSON must strip allowInsecure", rawTesterOut.toString().contains("allowInsecure"))

        // Raw JSON: allowInsecure=false is stripped cleanly even without pin/vcn.
        val rawFalse = """{"outbounds":[{"protocol":"trojan","settings":{"address":"example.com","port":443,"password":"pw"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com","allowInsecure":false}}}]}"""
        val rawFalseStripped = XrayConfigBuilder.buildRuntimeConfig(rawFalse).getOrThrow()
        assertFalse(rawFalseStripped.contains("allowInsecure"))
    }

    @Test
    fun xrayConfigBuilderRawJsonChainModeSanitizeInboundsStripApiStatsAndValidateProtocol() {
        val rawMulti = """
            {
              "api": {"tag": "api", "services": ["HandlerService"]},
              "stats": {},
              "inbounds": [
                {"tag": "http-open", "listen": "0.0.0.0", "port": 8080, "protocol": "http"},
                {"tag": "api-in", "listen": "127.0.0.1", "port": 10085, "protocol": "dokodemo-door"},
                {"tag": "user-socks", "listen": "0.0.0.0", "port": 9999, "protocol": "socks", "settings": {"auth": "password", "udp": false}}
              ],
              "outbounds": [
                {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-2222-3333-4444-555555555555"}, "streamSettings": {"network": "tcp", "security": "tls"}}
              ]
            }
        """.trimIndent()
        val built = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(rawMulti, listenPort = 1819, upstreamSocksPort = 10808).getOrThrow()
        )
        assertFalse("api must be stripped", built.has("api"))
        assertFalse("stats must be stripped", built.has("stats"))
        val inbounds = built.getJSONArray("inbounds")
        assertEquals("must keep exactly one inbound", 1, inbounds.length())
        val ib = inbounds.getJSONObject(0)
        assertEquals("socks", ib.getString("protocol"))
        assertEquals("127.0.0.1", ib.getString("listen"))
        assertEquals(1819, ib.getInt("port"))
        assertEquals("noauth", ib.getJSONObject("settings").getString("auth"))
        assertTrue(ib.getJSONObject("settings").getBoolean("udp"))

        val outbounds = built.getJSONArray("outbounds")
        assertEquals("upstream-chain", outbounds.getJSONObject(0).getJSONObject("streamSettings").getJSONObject("sockopt").getString("dialerProxy"))
        assertEquals(2, outbounds.length())
        assertEquals("upstream-chain", outbounds.getJSONObject(1).getString("tag"))
        assertEquals("socks", outbounds.getJSONObject(1).getString("protocol"))
        assertEquals("127.0.0.1", outbounds.getJSONObject(1).getJSONObject("settings").getString("address"))
        assertEquals(10808, outbounds.getJSONObject(1).getJSONObject("settings").getInt("port"))

        // Missing inbounds must force-add default loopback SOCKS inbound.
        val rawNoInbound = """{"outbounds":[{"protocol":"trojan","settings":{"address":"example.com","port":443,"password":"pw"}}]}"""
        val forced = JSONObject(XrayConfigBuilder.buildRuntimeConfig(rawNoInbound, listenPort = 2080).getOrThrow())
        assertEquals(1, forced.getJSONArray("inbounds").length())
        assertEquals("127.0.0.1", forced.getJSONArray("inbounds").getJSONObject(0).getString("listen"))
        assertEquals(2080, forced.getJSONArray("inbounds").getJSONObject(0).getInt("port"))
        assertEquals("socks", forced.getJSONArray("inbounds").getJSONObject(0).getString("protocol"))

        // Invalid outbound protocol / empty outbounds rejected inside builder.
        val rawBadProto = """{"outbounds":[{"protocol":"tuic","settings":{}}]}"""
        val badProtoRes = XrayConfigBuilder.buildRuntimeConfig(rawBadProto)
        assertTrue(badProtoRes.isFailure)
        assertTrue(badProtoRes.exceptionOrNull()?.message.orEmpty().contains("tuic", ignoreCase = true))
        assertTrue(XrayConfigBuilder.buildRuntimeConfig("""{"outbounds":[]}""").isFailure)
        assertTrue(XrayConfigBuilder.buildRuntimeConfig("""{"inbounds":[]}""").isFailure)
    }

    @Test
    fun xrayConfigBuilderShadowsocksFormsNormalizationNoTrimAndPluginReject() {
        val enc = java.util.Base64.getUrlEncoder().withoutPadding()
        // SIP002 with trailing slash + query and method alias chacha20-poly1305 + leading/trailing spaces in password.
        val userWithSpaces = enc.encodeToString("chacha20-poly1305:  p+a%ss  ".toByteArray(Charsets.UTF_8))
        val sipSlashQuery = "ss://$userWithSpaces@ss.example.com:8388/?type=tcp&security=none#SS-Slash"
        val sipOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(sipSlashQuery).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
        assertEquals("ss.example.com", sipOut.getString("address"))
        assertEquals(8388, sipOut.getInt("port"))
        assertEquals("chacha20-ietf-poly1305", sipOut.getString("method"))
        assertEquals("  p+a%ss  ", sipOut.getString("password"))

        // Legacy whole-base64 form with method alias + no password trim.
        val legacyRaw = "chacha20-poly1305: pw+1 @legacy.example.com:9443"
        val legacyUri = "ss://" + enc.encodeToString(legacyRaw.toByteArray(Charsets.UTF_8)) + "#Legacy"
        val legacyOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(legacyUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
        assertEquals("legacy.example.com", legacyOut.getString("address"))
        assertEquals(9443, legacyOut.getInt("port"))
        assertEquals("chacha20-ietf-poly1305", legacyOut.getString("method"))
        assertEquals(" pw+1 ", legacyOut.getString("password"))

        // plugin= must be rejected by name (never silent plain SS) in both builder and parser.
        val pluginUser = enc.encodeToString("aes-256-gcm:secret".toByteArray(Charsets.UTF_8))
        val pluginUri = "ss://$pluginUser@ss.example.com:8388/?plugin=obfs-local%3Bobfs%3Dhttp"
        val builderPlugin = XrayConfigBuilder.buildRuntimeConfig(pluginUri)
        assertTrue(builderPlugin.isFailure)
        assertTrue(builderPlugin.exceptionOrNull()?.message.orEmpty().contains("plugin", ignoreCase = true))
        val parserPlugin = SingBoxConfigParser.parse(pluginUri)
        assertTrue(parserPlugin.isFailure)
        assertTrue(parserPlugin.exceptionOrNull()?.message.orEmpty().contains("plugin", ignoreCase = true))
    }

    @Test
    fun xrayConfigBuilderMuxSkippedForVisionAndRawJsonUserMuxPreserved() {
        val visionWsUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=ws&security=tls&flow=xtls-rprx-vision"
        val visionOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(visionWsUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertFalse("must never force WS mux when flow=xtls-rprx-vision", visionOut.has("mux"))

        // Raw JSON without mux on ws must not get mux forced on it.
        val rawWsNoMux = """{"outbounds":[{"tag":"proxy","protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"},"streamSettings":{"network":"ws","security":"tls"}}]}"""
        val rawWsNoMuxOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(rawWsNoMux).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertFalse("raw JSON omitted mux must not be forced", rawWsNoMuxOut.has("mux"))

        // Raw JSON explicit user mux object is preserved untouched.
        val rawWsCustomMux = """{"outbounds":[{"tag":"proxy","protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"},"streamSettings":{"network":"ws","security":"tls"},"mux":{"enabled":true,"concurrency":2}}]}"""
        val rawWsCustomMuxOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(rawWsCustomMux).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertEquals(2, rawWsCustomMuxOut.getJSONObject("mux").getInt("concurrency"))
    }

    @Test
    fun xrayConfigBuilderPercentDecodeOnlyAndPortUuidValidation() {
        // Plus in password preserved; %2B decoded once; %252B NOT double-decoded.
        val trojanUri = "trojan://a+b%2Bc%252Bd@example.com:443?security=tls&sni=x+y%2Bz%252Bw"
        val trojanOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(trojanUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertEquals("a+b+c%2Bd", trojanOut.getJSONObject("settings").getString("password"))
        assertEquals("x+y+z%2Bw", trojanOut.getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("serverName"))
        val parserTrojan = SingBoxConfigParser.parse(trojanUri).getOrThrow()
        assertEquals("a+b+c%2Bd", parserTrojan.outboundOrFullJson.getString("password"))

        // Invalid ports rejected with named error in builder and parser.
        for (badPort in listOf("0", "65536")) {
            val badUri = "vless://11111111-2222-3333-4444-555555555555@example.com:$badPort?security=tls"
            val bRes = XrayConfigBuilder.buildRuntimeConfig(badUri)
            assertTrue("builder should reject port $badPort", bRes.isFailure)
            assertTrue(bRes.exceptionOrNull()?.message.orEmpty().contains("port", ignoreCase = true))
            val pRes = SingBoxConfigParser.parse(badUri)
            assertTrue("parser should reject port $badPort", pRes.isFailure)
            assertTrue(pRes.exceptionOrNull()?.message.orEmpty().contains("port", ignoreCase = true))
        }

        // Invalid UUID rejected with named error in builder and parser (VLESS + VMess).
        val badVlessUuid = "vless://not-a-uuid@example.com:443?security=tls"
        assertTrue(XrayConfigBuilder.buildRuntimeConfig(badVlessUuid).exceptionOrNull()?.message.orEmpty().contains("UUID", ignoreCase = true))
        assertTrue(SingBoxConfigParser.parse(badVlessUuid).exceptionOrNull()?.message.orEmpty().contains("UUID", ignoreCase = true))

        val badVmessJson = """{"v":"2","add":"example.com","port":"443","id":"bad-uuid","net":"tcp"}"""
        val badVmessUri = "vmess://" + java.util.Base64.getEncoder().encodeToString(badVmessJson.toByteArray(Charsets.UTF_8))
        assertTrue(XrayConfigBuilder.buildRuntimeConfig(badVmessUri).exceptionOrNull()?.message.orEmpty().contains("UUID", ignoreCase = true))
        assertTrue(SingBoxConfigParser.parse(badVmessUri).exceptionOrNull()?.message.orEmpty().contains("UUID", ignoreCase = true))
    }

    @Test
    fun xrayConfigBuilderTransportAndSecurityAllowlist() {
        val base = "vless://11111111-2222-3333-4444-555555555555@example.com:443"
        val rejectedQueries = listOf(
            "type=bogus&security=tls" to "bogus",
            "type=tcp&security=xtls" to "xtls",
            "type=http&security=tls" to "http",
            "type=h2&security=tls" to "h2",
            "type=kcp&security=none" to "kcp",
            "type=quic&security=tls" to "quic",
            "type=tcp&headerType=srtp&security=none" to "srtp"
        )
        for ((query, expectedToken) in rejectedQueries) {
            val uri = "$base?$query"
            val bRes = XrayConfigBuilder.buildRuntimeConfig(uri)
            assertTrue("builder must reject $query", bRes.isFailure)
            assertTrue("builder error for $query should mention $expectedToken", bRes.exceptionOrNull()?.message.orEmpty().contains(expectedToken, ignoreCase = true))
            val pRes = SingBoxConfigParser.parse(uri)
            assertTrue("parser must reject $query", pRes.isFailure)
            assertTrue("parser error for $query should mention $expectedToken", pRes.exceptionOrNull()?.message.orEmpty().contains(expectedToken, ignoreCase = true))
        }

        // type=tcp&headerType=http maps with tcpSettings.header instead of bare tcp.
        val tcpHttpUri = "$base?type=tcp&headerType=http&host=cdn.example.com&path=/api&security=none"
        val tcpHttpStream = JSONObject(XrayConfigBuilder.buildRuntimeConfig(tcpHttpUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0).getJSONObject("streamSettings")
        assertEquals("tcp", tcpHttpStream.getString("network"))
        val header = tcpHttpStream.getJSONObject("tcpSettings").getJSONObject("header")
        assertEquals("http", header.getString("type"))
        assertEquals("/api", header.getJSONObject("request").getJSONArray("path").getString(0))
        assertEquals("cdn.example.com", header.getJSONObject("request").getJSONObject("headers").getJSONArray("Host").getString(0))
    }

    @Test
    fun xrayPhase8DnsAndRoutingDomainStrategyPreservePrivateAndQuicRules() {
        val uri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls&sni=example.com"
        val root = JSONObject(XrayConfigBuilder.buildRuntimeConfig(uri).getOrThrow())

        val dns = root.getJSONObject("dns")
        assertEquals("UseIP", dns.getString("queryStrategy"))
        assertFalse(dns.getBoolean("disableCache"))
        assertTrue(dns.getBoolean("serveStale"))

        val routing = root.getJSONObject("routing")
        assertEquals("IPIfNonMatch", routing.getString("domainStrategy"))
        val rules = routing.getJSONArray("rules")
        assertEquals("block", rules.getJSONObject(0).getString("outboundTag"))
        assertEquals("10.10.34.36/32", rules.getJSONObject(0).getJSONArray("ip").getString(0))
        val privateRule = rules.getJSONObject(1)
        assertEquals("direct", privateRule.getString("outboundTag"))
        val privateIps = privateRule.getJSONArray("ip").toString()
        assertTrue(privateIps.contains("192.168.0.0/16"))
        assertTrue(privateIps.contains("10.0.0.0/8"))
        assertTrue(privateIps.contains("172.16.0.0/12"))
        assertTrue(privateIps.contains("127.0.0.0/8"))
        val quicAllow = rules.getJSONObject(2)
        assertEquals("udp", quicAllow.getString("network"))
        assertEquals("443", quicAllow.getString("port"))
        assertEquals("proxy", quicAllow.getString("outboundTag"))
        val quicBlock = rules.getJSONObject(3)
        assertEquals("udp", quicBlock.getString("network"))
        assertEquals("443", quicBlock.getString("port"))
        assertEquals("block", quicBlock.getString("outboundTag"))

        // Raw JSON with explicit dns object is preserved.
        val rawWithDns = """{"dns":{"queryStrategy":"UseIPv4","disableCache":true},"outbounds":[{"protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"},"streamSettings":{"network":"tcp","security":"tls"}}]}"""
        val rawBuilt = JSONObject(XrayConfigBuilder.buildRuntimeConfig(rawWithDns).getOrThrow())
        assertEquals("UseIPv4", rawBuilt.getJSONObject("dns").getString("queryStrategy"))
        assertTrue(rawBuilt.getJSONObject("dns").getBoolean("disableCache"))
    }

    @Test
    fun xrayPhase8PacketEncodingAndTlsFingerprintDefaultsRespectUserAndRaw() {
        // VLESS TLS without fp or packetEncoding -> defaults xudp + chrome.
        val vlessDefault = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls&sni=example.com"
            ).getOrThrow()
        ).getJSONArray("outbounds").getJSONObject(0)
        assertEquals("xudp", vlessDefault.getJSONObject("settings").getString("packetEncoding"))
        assertEquals("chrome", vlessDefault.getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("fingerprint"))

        // VLESS REALITY without fp -> defaults chrome; with user fp & packetEncoding -> respects both.
        val vlessRealityDefault = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=reality&sni=www.example.com&pbk=AAAA&sid=01"
            ).getOrThrow()
        ).getJSONArray("outbounds").getJSONObject(0)
        assertEquals("chrome", vlessRealityDefault.getJSONObject("streamSettings").getJSONObject("realitySettings").getString("fingerprint"))

        val vlessCustom = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(
                "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=tcp&security=tls&fp=firefox&packetEncoding=packet"
            ).getOrThrow()
        ).getJSONArray("outbounds").getJSONObject(0)
        assertEquals("packet", vlessCustom.getJSONObject("settings").getString("packetEncoding"))
        assertEquals("firefox", vlessCustom.getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("fingerprint"))

        // VMess without packetEncoding/fp -> defaults xudp + chrome.
        val vmessJson = """{"v":"2","ps":"t","add":"example.com","port":"443","id":"11111111-2222-3333-4444-555555555555","net":"ws","tls":"tls","sni":"example.com"}"""
        val vmessUri = "vmess://" + java.util.Base64.getEncoder().encodeToString(vmessJson.toByteArray(Charsets.UTF_8))
        val vmessOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(vmessUri).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertEquals("xudp", vmessOut.getJSONObject("settings").getString("packetEncoding"))
        assertEquals("chrome", vmessOut.getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("fingerprint"))

        // Raw JSON preserves explicit packetEncoding="none" and fingerprint="safari".
        val rawCustom = """{"outbounds":[{"protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555","packetEncoding":"none"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com","fingerprint":"safari"}}}]}"""
        val rawOut = JSONObject(XrayConfigBuilder.buildRuntimeConfig(rawCustom).getOrThrow())
            .getJSONArray("outbounds").getJSONObject(0)
        assertEquals("none", rawOut.getJSONObject("settings").getString("packetEncoding"))
        assertEquals("safari", rawOut.getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("fingerprint"))
    }

    @Test
    fun xrayPhase8PresetMuxAndXmuxMatrixAndVisionExclusion() {
        val wsUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=ws&security=tls&sni=example.com"
        val xhttpUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=xhttp&mode=packet-up&security=tls&sni=example.com"
        val visionUri = "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=ws&security=tls&sni=example.com&flow=xtls-rprx-vision"

        val matrix = listOf(
            Triple(EngineLabPreset.ECO, 4, 4),
            Triple(EngineLabPreset.BALANCED, 8, 8),
            Triple(EngineLabPreset.TURBO, 8, 16)
        )
        for ((preset, expectedWs, expectedXmux) in matrix) {
            val cfg = VpnConfig().applyEngineLabPreset(preset)
            assertEquals(expectedWs, cfg.xrayWsMuxConcurrency)
            assertEquals(expectedXmux, cfg.xrayXmuxMaxConcurrency)

            val wsOut = JSONObject(
                XrayConfigBuilder.buildRuntimeConfig(
                    wsUri,
                    policyBufferSizeKb = cfg.xrayPolicyBufferSizeKb,
                    policyConnIdleSec = cfg.xrayPolicyConnIdleSec,
                    tcpKeepAliveIntervalSec = cfg.xrayTcpKeepAliveIntervalSec,
                    wsMuxConcurrency = cfg.xrayWsMuxConcurrency,
                    xmuxMaxConcurrency = cfg.xrayXmuxMaxConcurrency
                ).getOrThrow()
            ).getJSONArray("outbounds").getJSONObject(0)
            assertEquals(expectedWs, wsOut.getJSONObject("mux").getInt("concurrency"))

            val xhttpOut = JSONObject(
                XrayConfigBuilder.buildRuntimeConfig(
                    xhttpUri,
                    policyBufferSizeKb = cfg.xrayPolicyBufferSizeKb,
                    policyConnIdleSec = cfg.xrayPolicyConnIdleSec,
                    tcpKeepAliveIntervalSec = cfg.xrayTcpKeepAliveIntervalSec,
                    wsMuxConcurrency = cfg.xrayWsMuxConcurrency,
                    xmuxMaxConcurrency = cfg.xrayXmuxMaxConcurrency
                ).getOrThrow()
            ).getJSONArray("outbounds").getJSONObject(0)
            assertEquals(
                expectedXmux,
                xhttpOut.getJSONObject("streamSettings").getJSONObject("xhttpSettings")
                    .getJSONObject("xmux").getInt("maxConcurrency")
            )
        }

        // Vision flow must never receive mux.
        val visionOut = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(visionUri, wsMuxConcurrency = 8, xmuxMaxConcurrency = 16).getOrThrow()
        ).getJSONArray("outbounds").getJSONObject(0)
        assertFalse("vision flow must never get mux", visionOut.has("mux"))

        // Raw JSON user mux/xmux must never be overridden.
        val rawXhttp = """{"outbounds":[{"protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-2222-3333-4444-555555555555"},"streamSettings":{"network":"xhttp","security":"tls","xhttpSettings":{"xmux":{"maxConcurrency":2}}}}]}"""
        val rawXhttpOut = JSONObject(
            XrayConfigBuilder.buildRuntimeConfig(rawXhttp, xmuxMaxConcurrency = 16).getOrThrow()
        ).getJSONArray("outbounds").getJSONObject(0)
        assertEquals(
            2,
            rawXhttpOut.getJSONObject("streamSettings").getJSONObject("xhttpSettings")
                .getJSONObject("xmux").getInt("maxConcurrency")
        )
    }
}

package io.aethervpn.android

import io.aethervpn.android.core.AetherEngineManager
import io.aethervpn.android.core.AetherProtocol
import io.aethervpn.android.core.HevMode
import io.aethervpn.android.core.IpFamily
import io.aethervpn.android.core.NoizeProfile
import io.aethervpn.android.core.PerfProfile
import io.aethervpn.android.core.ProfileLevel
import io.aethervpn.android.core.ScanMode
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.vpn.AetherVpnService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VpnConfigTest {

    @Test
    fun loopbackOnlySocksBindingIsEnforced() {
        val cfg = VpnConfig()
        assertEquals("127.0.0.1:1819", cfg.socksBindAddress)
    }

    @Test
    fun batteryEfficientDefaultUsesMasqueH3QuickReconnectAndTurboScan() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))
        val args = mgr.buildCoreArguments(VpnConfig().applyPreset(ProfileLevel.BATTERY_EFFICIENT))

        assertTrue(args.contains("--protocol"))
        assertTrue(args.contains("masque"))
        assertTrue(args.contains("--h3"))
        assertTrue(args.contains("--quick-reconnect"))
        assertTrue(args.contains("turbo"))
        assertTrue(args.contains("--perf"))
        assertTrue(args.contains("low"))
        assertTrue(args.contains("v4"))
        assertFalse(args.contains("--noize"))
        assertFalse(args.contains("--fragment"))
    }

    @Test
    fun advancedProtocolAndRoutingOptionsMapToVerifiedCliFlags() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))
        val cfg = VpnConfig(
            protocol = AetherProtocol.MASQUE_H2,
            perfProfile = PerfProfile.MEDIUM,
            hevMode = HevMode.TCP_UDP,
            manualPeer = "162.159.198.1:443",
            routeDirectRules = "domain:local,private",
            routeBlockRules = "domain:ads.example",
            noizeProfile = NoizeProfile.LIGHT,
            tlsFragmentation = true,
            masqueSni = "example.com",
            echEnabled = true,
            upstreamProxy = "socks5://127.0.0.1:1080",
            zeroTrustTeam = "acme"
        )
        val args = mgr.buildCoreArguments(cfg)

        assertTrue(args.contains("--h2"))
        assertTrue(args.contains("--h2-peer"))
        assertTrue(args.contains("162.159.198.1:443"))
        assertTrue(args.contains("--perf"))
        assertTrue(args.contains("medium"))
        assertTrue(args.contains("--route-direct"))
        assertTrue(args.contains("--route-block"))
        assertTrue(args.contains("--noize"))
        assertTrue(args.contains("light"))
        assertTrue(args.contains("--fragment"))
        assertTrue(args.contains("--masque-sni"))
        assertTrue(args.contains("--ech"))
        assertTrue(args.contains("auto"))
        assertTrue(args.contains("--upstream"))
        assertTrue(args.contains("--team"))
    }

    @Test
    fun exitLocationFlagsEmittedWhenPolicyPresent() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))
        val cfg = VpnConfig(
            exitLocation = "DE,NL,!IR",
            exitLocationSecs = 45
        )
        val args = mgr.buildCoreArguments(cfg)
        assertTrue(args.contains("--exit-loc"))
        assertTrue(args.contains("DE,NL,!IR"))
        assertTrue(args.contains("--exit-loc-secs"))
        assertTrue(args.contains("45"))
    }

    @Test
    fun exitLocationFlagsOmittedWhenEmptyOrOff() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))
        val cfg1 = VpnConfig(exitLocation = "")
        val args1 = mgr.buildCoreArguments(cfg1)
        assertFalse(args1.contains("--exit-loc"))

        val cfg2 = VpnConfig(exitLocation = "off")
        val args2 = mgr.buildCoreArguments(cfg2)
        assertFalse(args2.contains("--exit-loc"))

        val cfg3 = VpnConfig(exitLocation = "any")
        val args3 = mgr.buildCoreArguments(cfg3)
        assertFalse(args3.contains("--exit-loc"))
    }

    @Test
    fun startupTimeoutCalculatedDynamicallyBasedOnProtocolAndScanBudget() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))

        // Multi-hop protocols require full 60s scan budget
        assertEquals(60_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.GOOL)))
        assertEquals(60_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MIM)))
        assertEquals(60_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.GOOL_CLASSIC)))

        // MASQUE HTTP/3 and HTTP/2 both have a 45s Turbo scan budget -> 55s startup timeout
        assertEquals(55_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MASQUE_H3)))
        assertEquals(55_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MASQUE_H2, scanMode = ScanMode.TURBO)))

        // Balanced (120s budget), Verified (60s budget), Ironclad (180s budget), Thorough (300s budget) + 10s margin
        assertEquals(130_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MASQUE_H2, scanMode = ScanMode.BALANCED)))
        assertEquals(70_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MASQUE_H2, scanMode = ScanMode.VERIFIED)))
        assertEquals(190_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MASQUE_H2, scanMode = ScanMode.IRONCLAD)))
        assertEquals(310_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.MASQUE_H2, scanMode = ScanMode.THOROUGH)))

        // WireGuard Turbo uses 35s budget
        assertEquals(35_000L, mgr.calculateStartupTimeoutMs(VpnConfig(protocol = AetherProtocol.WIREGUARD, scanMode = ScanMode.TURBO)))
    }

    @Test
    fun granularTunnelPhaseStateProperties() {
        assertFalse(TunnelPhase.STOPPED.isVpnConnected)
        assertFalse(TunnelPhase.STOPPED.isCoreReady)
        assertTrue(TunnelPhase.SOCKS5_READY.isCoreReady)
        assertFalse(TunnelPhase.SOCKS5_READY.isVpnConnected)
        assertTrue(TunnelPhase.TUN_ACTIVE.isTunReady)
        assertFalse(TunnelPhase.TUN_ACTIVE.isVpnConnected)
        assertTrue(TunnelPhase.VPN_CONNECTED.isVpnConnected)
        assertTrue(TunnelPhase.VPN_CONNECTED.isCoreReady)
        assertTrue(TunnelPhase.VPN_CONNECTED.isTunReady)
        assertTrue(TunnelPhase.STARTING_CORE.isWorking)
        assertTrue(TunnelPhase.RECONNECTING.isWorking)
    }

    @Test
    fun goolClassicEmitsClassicFlag() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))
        val args = mgr.buildCoreArguments(VpnConfig(protocol = AetherProtocol.GOOL_CLASSIC))
        assertTrue(args.contains("--gool-classic"))
    }

    @Test
    fun backupJsonRedactsProxyCredentialsAndRoundTrips() {
        val original = VpnConfig(
            protocol = AetherProtocol.WIREGUARD,
            perfProfile = PerfProfile.LOW,
            hevMode = HevMode.TCP_ONLY,
            ipFamily = IpFamily.IPV4,
            exitLocation = "DE,NL",
            exitLocationSecs = 90,
            upstreamProxy = "socks5://user:supersecret@10.0.0.2:1080",
            routeDirectRules = "private,port:22"
        )
        val json = original.toSafeBackupJson()
        assertFalse(json.contains("supersecret"))

        val restored = VpnConfig.fromBackupJson(json).getOrThrow()
        assertEquals(AetherProtocol.WIREGUARD, restored.protocol)
        assertEquals(PerfProfile.LOW, restored.perfProfile)
        assertEquals(HevMode.TCP_ONLY, restored.hevMode)
        assertEquals(IpFamily.IPV4, restored.ipFamily)
        assertEquals("DE,NL", restored.exitLocation)
        assertEquals(90, restored.exitLocationSecs)
        assertEquals("private,port:22", restored.routeDirectRules)
        assertEquals("", restored.upstreamProxy)
    }

    @Test
    fun psiphonChainingCliFlagsAndDynamicPortRouting() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))

        // 1. Off mode: Egress port 1819, no Psiphon flags
        val cfgOff = VpnConfig(psiphonMode = io.aethervpn.android.core.PsiphonMode.OFF)
        assertEquals(1819, cfgOff.effectiveSocksPort)
        val argsOff = mgr.buildCoreArguments(cfgOff)
        assertFalse(argsOff.contains("--psiphon"))
        assertFalse(argsOff.contains("--psiphon-reverse"))
        assertFalse(argsOff.contains("--psiphon-only"))

        // 2. WARP -> Psiphon: Egress port 1821, emits --psiphon, --psiphon-bind, --psiphon-region
        val cfgChain = VpnConfig(
            psiphonMode = io.aethervpn.android.core.PsiphonMode.WARP_TO_PSIPHON,
            psiphonRegion = "DE"
        )
        assertEquals(1821, cfgChain.effectiveSocksPort)
        val argsChain = mgr.buildCoreArguments(cfgChain, psiphonBinaryPath = "/data/local/tmp/psiphon-tunnel-core")
        assertTrue(argsChain.contains("--psiphon"))
        assertTrue(argsChain.contains("--psiphon-bind"))
        assertTrue(argsChain.contains("127.0.0.1:1821"))
        assertTrue(argsChain.contains("--psiphon-region"))
        assertTrue(argsChain.contains("DE"))
        assertTrue(argsChain.contains("--psiphon-bin"))
        assertTrue(argsChain.contains("/data/local/tmp/psiphon-tunnel-core"))

        // 3. Psiphon -> WARP: Egress port 1819, emits --psiphon-reverse
        val cfgReverse = VpnConfig(
            psiphonMode = io.aethervpn.android.core.PsiphonMode.PSIPHON_TO_WARP,
            psiphonRegion = "NL"
        )
        assertEquals(1819, cfgReverse.effectiveSocksPort)
        val argsReverse = mgr.buildCoreArguments(cfgReverse)
        assertTrue(argsReverse.contains("--psiphon-reverse"))
        assertTrue(argsReverse.contains("--psiphon-region"))
        assertTrue(argsReverse.contains("NL"))

        // 4. Psiphon Only: Egress port 1821, binds directly on 1821, emits --psiphon-only
        val cfgOnly = VpnConfig(
            psiphonMode = io.aethervpn.android.core.PsiphonMode.PSIPHON_ONLY
        )
        assertEquals(1821, cfgOnly.effectiveSocksPort)
        val argsOnly = mgr.buildCoreArguments(cfgOnly)
        assertTrue(argsOnly.contains("--psiphon-only"))
        val bindIdx = argsOnly.indexOf("--bind")
        assertTrue(bindIdx >= 0 && argsOnly[bindIdx + 1] == "127.0.0.1:1821")
    }

    @Test
    fun settingsPreferenceKeysAndBackupRoundTripRemainCompatible() {
        val original = VpnConfig(
            profileLevel = ProfileLevel.ADVANCED,
            protocol = AetherProtocol.MASQUE_H2,
            psiphonMode = io.aethervpn.android.core.PsiphonMode.WARP_TO_PSIPHON,
            psiphonRegion = "DE",
            bypassIran = true,
            singBoxEnabled = true,
            chainMode = io.aethervpn.android.core.ChainMode.SINGBOX_TO_WARP
        )
        val json = original.toSafeBackupJson()
        val restored = VpnConfig.fromBackupJson(json).getOrThrow()
        assertEquals(original.profileLevel, restored.profileLevel)
        assertEquals(original.protocol, restored.protocol)
        assertEquals(original.psiphonMode, restored.psiphonMode)
        assertEquals(original.psiphonRegion, restored.psiphonRegion)
        assertEquals(original.bypassIran, restored.bypassIran)
        assertEquals(original.singBoxEnabled, restored.singBoxEnabled)
        assertEquals(original.chainMode, restored.chainMode)

        val vpnConfigFile = listOf(
            File("src/main/java/io/aethervpn/android/core/VpnConfig.kt"),
            File("app/src/main/java/io/aethervpn/android/core/VpnConfig.kt")
        ).firstOrNull { it.isFile }
        assertTrue("VpnConfig.kt not found", vpnConfigFile != null)
        val source = vpnConfigFile!!.readText()
        val legacyKeys = listOf(
            "\"profile_level\"",
            "\"protocol\"",
            "\"psiphon_mode\"",
            "\"psiphon_region\"",
            "\"psiphon_protocol\"",
            "\"sing_box_enabled\"",
            "\"chain_mode\"",
            "\"bypass_iran\"",
            "\"upstream_proxy\"",
            "\"theme_mode\""
        )
        legacyKeys.forEach { key ->
            assertTrue("Missing backward-compatible preference key $key", source.contains(key))
        }
    }

    @Test
    fun v250Nat64EmittedOnlyForGoolWhenNonAuto() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))

        val goolAuto = mgr.buildCoreArguments(
            VpnConfig(protocol = AetherProtocol.GOOL, nat64Mode = io.aethervpn.android.core.Nat64Mode.AUTO)
        )
        assertFalse(goolAuto.contains("--nat64"))

        val goolNl = mgr.buildCoreArguments(
            VpnConfig(protocol = AetherProtocol.GOOL, nat64Mode = io.aethervpn.android.core.Nat64Mode.NL)
        )
        assertTrue(goolNl.contains("--nat64"))
        assertEquals("NL", goolNl[goolNl.indexOf("--nat64") + 1])

        val h3WithNat64 = mgr.buildCoreArguments(
            VpnConfig(protocol = AetherProtocol.MASQUE_H3, nat64Mode = io.aethervpn.android.core.Nat64Mode.GB)
        )
        assertFalse(h3WithNat64.contains("--nat64"))
    }

    @Test
    fun v250HandshakeViaScopedToH3AndNonIpv6Only() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))

        val h3DeCfg = VpnConfig(
            protocol = AetherProtocol.MASQUE_H3,
            ipFamily = IpFamily.IPV4,
            handshakeViaMode = io.aethervpn.android.core.HandshakeViaMode.DE
        )
        assertTrue(h3DeCfg.requiresPsiphonBinary())
        assertFalse(h3DeCfg.requiresPsiphonBinary(overrideProtocol = AetherProtocol.MASQUE_H2))

        val psiphonPath = "/data/app/libpsiphon-tunnel-core.so"
        val h3De = mgr.buildCoreArguments(h3DeCfg, psiphonBinaryPath = psiphonPath)
        assertTrue(h3De.contains("--handshake-via"))
        assertEquals("DE", h3De[h3De.indexOf("--handshake-via") + 1])
        assertTrue(h3De.contains("--psiphon-bin"))
        assertEquals(psiphonPath, h3De[h3De.indexOf("--psiphon-bin") + 1])
        assertEquals(psiphonPath, mgr.resolveEnvironmentVariables(h3DeCfg, psiphonPath)["AETHER_PSIPHON_BIN"])
        assertNull(mgr.resolveEnvironmentVariables(h3DeCfg, null)["AETHER_PSIPHON_BIN"])

        val h3CustomCfg = VpnConfig(
            protocol = AetherProtocol.MASQUE_H3,
            ipFamily = IpFamily.BOTH,
            handshakeViaMode = io.aethervpn.android.core.HandshakeViaMode.CUSTOM,
            handshakeViaCustom = " socks5://127.0.0.1:1080 "
        )
        assertFalse(h3CustomCfg.requiresPsiphonBinary())
        val h3Custom = mgr.buildCoreArguments(h3CustomCfg)
        assertTrue(h3Custom.contains("--handshake-via"))
        assertEquals("socks5://127.0.0.1:1080", h3Custom[h3Custom.indexOf("--handshake-via") + 1])

        val h2DeCfg = VpnConfig(
            protocol = AetherProtocol.MASQUE_H2,
            ipFamily = IpFamily.IPV4,
            handshakeViaMode = io.aethervpn.android.core.HandshakeViaMode.DE
        )
        assertFalse(h2DeCfg.requiresPsiphonBinary())
        val h2De = mgr.buildCoreArguments(h2DeCfg)
        assertFalse(h2De.contains("--handshake-via"))

        val h3Ipv6Cfg = VpnConfig(
            protocol = AetherProtocol.MASQUE_H3,
            ipFamily = IpFamily.IPV6,
            handshakeViaMode = io.aethervpn.android.core.HandshakeViaMode.DE
        )
        assertFalse(h3Ipv6Cfg.requiresPsiphonBinary())
        val h3Ipv6 = mgr.buildCoreArguments(h3Ipv6Cfg)
        assertFalse(h3Ipv6.contains("--handshake-via"))
    }

    @Test
    fun v250MultiSniOpenerAndNoizeProfilesMapAccurately() {
        val mgr = AetherEngineManager(File(System.getProperty("java.io.tmpdir") ?: "."))
        assertEquals(
            "www.cloudflare.com,example.com",
            AetherEngineManager.normalizeMasqueSniList(" www.cloudflare.com , , example.com, www.CLOUDFLARE.com ")
        )

        val args = mgr.buildCoreArguments(
            VpnConfig(
                protocol = AetherProtocol.MASQUE_H3,
                masqueSni = " a.example.com , b.example.com , a.example.com ",
                noizeProfile = NoizeProfile.FIREWALL,
                h3OpenerMode = io.aethervpn.android.core.H3OpenerMode.STUN,
                tlsVerify = true
            )
        )
        assertEquals("a.example.com,b.example.com", args[args.indexOf("--masque-sni") + 1])
        assertEquals("firewall", args[args.indexOf("--noize") + 1])
        assertEquals("stun", args[args.indexOf("--opener") + 1])
        assertTrue(args.contains("--tls-verify"))

        val defaultOpenerArgs = mgr.buildCoreArguments(
            VpnConfig(
                protocol = AetherProtocol.MASQUE_H3,
                h3OpenerMode = io.aethervpn.android.core.H3OpenerMode.AUTO,
                disableQuicV2 = false
            )
        )
        assertFalse(defaultOpenerArgs.contains("--opener"))
        assertFalse(defaultOpenerArgs.contains("--no-quic-v2"))
    }

    @Test
    fun v250ClearCachedEndpointRemovesOnlyLastconnFiles() {
        val tempRoot = kotlin.io.path.createTempDirectory("aether-lastconn-test").toFile()
        try {
            val aetherDir = File(tempRoot, "aether").apply { mkdirs() }
            val identity = File(aetherDir, "aether.toml").apply { writeText("device_id = \"keep\"") }
            val lastconn = File(aetherDir, "aether-lastconn.toml").apply { writeText("peer = \"1.1.1.1:443\"") }
            val secondaryLastconn = File(aetherDir, "aether-gool-lastconn.toml").apply { writeText("peer = \"1.0.0.1:443\"") }

            val mgr = AetherEngineManager(tempRoot)
            val deleted = mgr.clearCachedEndpoint()
            assertEquals(2, deleted)
            assertTrue(identity.exists())
            assertFalse(lastconn.exists())
            assertFalse(secondaryLastconn.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun v250LogFormatterClassifiesAndExplainsStalePeerErrors() {
        assertEquals(
            io.aethervpn.android.ui.LogFormatter.LogSeverity.ERROR,
            io.aethervpn.android.ui.LogFormatter.classifySeverity("[wg] no valid data from peer 162.159.192.1:2408 in 10s; tunnel considered dead")
        )
        assertEquals(
            io.aethervpn.android.ui.LogFormatter.LogSeverity.ERROR,
            io.aethervpn.android.ui.LogFormatter.classifySeverity("connect failed: Connection refused (os error 111)")
        )
        assertTrue(
            io.aethervpn.android.ui.LogFormatter.diagnosticHint("no valid data from peer")?.contains("Clear cached endpoint") == true
        )
        assertTrue(
            io.aethervpn.android.ui.LogFormatter.diagnosticHint("Connection refused (os error 111)")?.contains("os error 111") == true
        )
    }

    @Test
    fun v250BackupRoundTripPreservesNewFields() {
        val original = VpnConfig(
            nat64Mode = io.aethervpn.android.core.Nat64Mode.FI,
            handshakeViaMode = io.aethervpn.android.core.HandshakeViaMode.CUSTOM,
            handshakeViaCustom = "socks5://127.0.0.1:1080",
            h3OpenerMode = io.aethervpn.android.core.H3OpenerMode.QUIC_V2,
            noizeProfile = NoizeProfile.FIREWALL
        )
        val restored = VpnConfig.fromBackupJson(original.toSafeBackupJson()).getOrThrow()
        assertEquals(original.nat64Mode, restored.nat64Mode)
        assertEquals(original.handshakeViaMode, restored.handshakeViaMode)
        assertEquals(original.handshakeViaCustom, restored.handshakeViaCustom)
        assertEquals(original.h3OpenerMode, restored.h3OpenerMode)
        assertEquals(original.noizeProfile, restored.noizeProfile)
    }

    @Test
    fun selectBestUnderlyingNetworkPrefersActiveCellularOverUnvalidatedWifi() {
        val unvalidatedWifi = AetherVpnService.Companion.UnderlyingNetworkCandidate(
            hasInternet = true, notVpn = true, isValidated = false,
            isWifiOrEthernet = true, isCellular = false, isActive = false
        )
        val activeUnvalidatedCellular = AetherVpnService.Companion.UnderlyingNetworkCandidate(
            hasInternet = true, notVpn = true, isValidated = false,
            isWifiOrEthernet = false, isCellular = true, isActive = true
        )
        val activeValidatedCellular = AetherVpnService.Companion.UnderlyingNetworkCandidate(
            hasInternet = true, notVpn = true, isValidated = true,
            isWifiOrEthernet = false, isCellular = true, isActive = true
        )
        val validatedWifi = AetherVpnService.Companion.UnderlyingNetworkCandidate(
            hasInternet = true, notVpn = true, isValidated = true,
            isWifiOrEthernet = true, isCellular = false, isActive = false
        )
        val validatedCellular = AetherVpnService.Companion.UnderlyingNetworkCandidate(
            hasInternet = true, notVpn = true, isValidated = true,
            isWifiOrEthernet = false, isCellular = true, isActive = false
        )
        val vpnSelf = AetherVpnService.Companion.UnderlyingNetworkCandidate(
            hasInternet = true, notVpn = false, isValidated = true,
            isWifiOrEthernet = true, isCellular = false, isActive = true
        )

        // Active cellular (even unvalidated) must win over unvalidated Wi-Fi.
        assertEquals(1, AetherVpnService.selectBestUnderlyingNetworkIndex(listOf(unvalidatedWifi, activeUnvalidatedCellular)))
        // Active validated cellular must win over non-active validated Wi-Fi.
        assertEquals(1, AetherVpnService.selectBestUnderlyingNetworkIndex(listOf(validatedWifi, activeValidatedCellular)))
        // Without active network, validated cellular beats unvalidated Wi-Fi.
        assertEquals(1, AetherVpnService.selectBestUnderlyingNetworkIndex(listOf(unvalidatedWifi, validatedCellular)))
        // Non-usable VPN/no-internet active network is skipped.
        assertEquals(1, AetherVpnService.selectBestUnderlyingNetworkIndex(listOf(vpnSelf, validatedCellular)))
        // Fallback when no active and nothing validated prefers cellular over unvalidated Wi-Fi.
        val unvalidatedCell = activeUnvalidatedCellular.copy(isActive = false)
        assertEquals(1, AetherVpnService.selectBestUnderlyingNetworkIndex(listOf(unvalidatedWifi, unvalidatedCell)))
    }
}

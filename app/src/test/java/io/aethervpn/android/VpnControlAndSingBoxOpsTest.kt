package io.aethervpn.android

import io.aethervpn.android.core.AetherProtocol
import io.aethervpn.android.core.ChainMode
import io.aethervpn.android.core.PsiphonMode
import io.aethervpn.android.core.SingBoxEngineManager
import io.aethervpn.android.core.SingBoxProfileRepository
import io.aethervpn.android.core.SoarPhase
import io.aethervpn.android.core.SoarProfile
import io.aethervpn.android.core.SoarProfileStoreState
import io.aethervpn.android.core.SoarRuntimeState
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.TunnelSnapshot
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnControlAccordionState
import io.aethervpn.android.core.VpnControlCatalog
import io.aethervpn.android.core.VpnControlSection
import io.aethervpn.android.core.VpnControlStatusBadge
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.ConcurrentHashMap

class VpnControlAndSingBoxOpsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun accordion_singleOpenBehavior() {
        var state = VpnControlAccordionState()
        assertFalse(state.isExpanded)
        assertNull(state.openSection)

        state = state.togglePanel()
        assertTrue(state.isExpanded)

        state = state.toggleSection(VpnControlSection.SINGBOX)
        assertEquals(VpnControlSection.SINGBOX, state.openSection)

        // Opening WARP automatically closes SINGBOX
        state = state.toggleSection(VpnControlSection.WARP)
        assertEquals(VpnControlSection.WARP, state.openSection)

        // Tapping open section closes it
        state = state.toggleSection(VpnControlSection.WARP)
        assertNull(state.openSection)
    }

    @Test
    fun catalog_hasExactOrderedSubmenus() {
        assertEquals(
            listOf(
                "Xray Only",
                "Xray \u2192 WARP",
                "Xray \u2192 Psiphon",
                "Xray \u2192 WARP \u2192 Psiphon",
                "Xray \u2192 Psiphon \u2192 WARP",
                "WARP \u2192 Xray",
                "Psiphon \u2192 Xray"
            ),
            VpnControlCatalog.singBoxOptions.map { it.label }
        )

        assertEquals(
            listOf(
                "Off (WARP Only)",
                "Psiphon Only",
                "WARP \u2192 Psiphon",
                "Psiphon \u2192 WARP"
            ),
            VpnControlCatalog.psiphonOptions.map { it.label }
        )

        assertEquals(
            listOf(
                "MASQUE (HTTP/3 QUIC)",
                "MASQUE (HTTP/2 TCP)",
                "WireGuard (WARP)",
                "GOOL (WireGuard over MASQUE)",
                "GOOL Classic (Nested WireGuard)",
                "MIM (Nested MASQUE)"
            ),
            VpnControlCatalog.warpOptions.map { it.label }
        )
    }

    @Test
    fun collapsedRoute_formatsAllSectionsWithoutRouteWord() {
        val soarProfile = SoarProfile(
            id = "s1",
            name = "Iran-DNS-01",
            domain = "dns.example.com",
            publicKey = "pub123"
        )
        val soarStore = SoarProfileStoreState(profiles = listOf(soarProfile), activeProfileId = "s1")

        val warpRoute = VpnControlCatalog.formatCollapsedRoute(
            config = VpnConfig(singBoxEnabled = false, psiphonMode = PsiphonMode.OFF, protocol = AetherProtocol.MASQUE_H3),
            soarState = SoarRuntimeState(),
            soarStoreState = soarStore,
            isSoarSelected = false
        )
        assertEquals(VpnControlSection.WARP, warpRoute.section)
        assertEquals("WARP > MASQUE (HTTP/3 QUIC)", warpRoute.text)
        assertFalse(warpRoute.text.contains("route", ignoreCase = true))

        val singBoxRoute = VpnControlCatalog.formatCollapsedRoute(
            config = VpnConfig(singBoxEnabled = true, chainMode = ChainMode.SINGBOX_TO_WARP),
            soarState = SoarRuntimeState(),
            soarStoreState = soarStore,
            isSoarSelected = false
        )
        assertEquals(VpnControlSection.SINGBOX, singBoxRoute.section)
        assertEquals("Xray > Xray \u2192 WARP", singBoxRoute.text)
        assertFalse(singBoxRoute.text.contains("route", ignoreCase = true))

        val psiphonRoute = VpnControlCatalog.formatCollapsedRoute(
            config = VpnConfig(singBoxEnabled = false, psiphonMode = PsiphonMode.WARP_TO_PSIPHON),
            soarState = SoarRuntimeState(),
            soarStoreState = soarStore,
            isSoarSelected = false
        )
        assertEquals(VpnControlSection.PSIPHON, psiphonRoute.section)
        assertEquals("Psiphon > WARP \u2192 Psiphon", psiphonRoute.text)
        assertFalse(psiphonRoute.text.contains("route", ignoreCase = true))

        val soarRoute = VpnControlCatalog.formatCollapsedRoute(
            config = VpnConfig(),
            soarState = SoarRuntimeState(),
            soarStoreState = soarStore,
            isSoarSelected = true
        )
        assertEquals(VpnControlSection.SOAR, soarRoute.section)
        assertEquals("SOAR > Iran-DNS-01", soarRoute.text)
        assertFalse(soarRoute.text.contains("route", ignoreCase = true))

        val emptySoarRoute = VpnControlCatalog.formatCollapsedRoute(
            config = VpnConfig(),
            soarState = SoarRuntimeState(),
            soarStoreState = SoarProfileStoreState(),
            isSoarSelected = true
        )
        assertEquals("SOAR > No SOAR configs", emptySoarRoute.text)
    }

    @Test
    fun statusBadge_reflectsRealVpnEngineStateOnly() {
        assertEquals(
            VpnControlStatusBadge.OFF,
            VpnControlCatalog.resolveStatusBadge(
                TunnelSnapshot(phase = TunnelPhase.STOPPED, tunActive = false),
                SoarRuntimeState(phase = SoarPhase.STOPPED)
            )
        )
        assertEquals(
            VpnControlStatusBadge.CONNECTING,
            VpnControlCatalog.resolveStatusBadge(
                TunnelSnapshot(phase = TunnelPhase.STARTING_CORE, tunActive = false),
                SoarRuntimeState(phase = SoarPhase.STOPPED)
            )
        )
        assertEquals(
            VpnControlStatusBadge.ON,
            VpnControlCatalog.resolveStatusBadge(
                TunnelSnapshot(phase = TunnelPhase.VPN_CONNECTED, tunActive = true),
                SoarRuntimeState(phase = SoarPhase.STOPPED)
            )
        )
    }

    @Test
    fun singBoxRepository_deleteProfiles_performsAtomicBatchDelete() {
        val dir = tempFolder.newFolder("singbox_batch_delete")
        val p1 = SingBoxProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#One"
        ).getOrThrow()
        val p2 = SingBoxProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555556@198.51.100.2:443?security=tls#Two"
        ).getOrThrow()
        val p3 = SingBoxProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.3:443#Three"
        ).getOrThrow()

        val updated = SingBoxProfileRepository.deleteProfiles(dir, setOf(p1.id, p2.id))
        assertEquals(1, updated.profiles.size)
        assertEquals(p3.id, updated.profiles.first().id)
        assertEquals(p3.id, updated.activeProfileId)

        val reloaded = SingBoxProfileRepository.load(dir)
        assertEquals(1, reloaded.profiles.size)
        assertEquals(p3.id, reloaded.profiles.first().id)
    }

    @Test
    fun singleConfigTest_progressMapAndTimeoutAreSafe() = runBlocking {
        val progressMap = ConcurrentHashMap<String, Int>()
        progressMap.remove("p1")
        progressMap["p1"] = 50
        assertEquals(50, progressMap["p1"])
        progressMap.remove("p1")
        assertNull(progressMap["p1"])

        val timedOut = withTimeoutOrNull(25L) {
            kotlinx.coroutines.delay(200L)
            Result.success("ok")
        } ?: Result.failure<String>(IllegalStateException("Config test timed out"))
        assertTrue(timedOut.isFailure)
        assertEquals("Config test timed out", timedOut.exceptionOrNull()?.message)
    }

    @Test
    fun cleanXrayLogLine_ignoresPreHandshakeSocksEOFOnly() {
        val eofLine = "proxy/socks: failed to read request > EOF"
        assertEquals("", SingBoxEngineManager.cleanXrayLogLine(eofLine, socksReady = false))
        assertEquals(eofLine, SingBoxEngineManager.cleanXrayLogLine(eofLine, socksReady = true))
        val realErr = "proxy/socks: failed to read request > connection reset by peer"
        assertEquals(realErr, SingBoxEngineManager.cleanXrayLogLine(realErr, socksReady = false))
    }

    @Test
    fun cleanXrayLogLine_quietFastPathAndAnsiHandling() {
        assertTrue(SingBoxEngineManager.isQuietLogLevel("warn"))
        assertTrue(SingBoxEngineManager.isQuietLogLevel("warning"))
        assertTrue(SingBoxEngineManager.isQuietLogLevel("error"))
        assertFalse(SingBoxEngineManager.isQuietLogLevel("info"))
        assertFalse(SingBoxEngineManager.isQuietLogLevel("debug"))

        val plain = "2026/01/01 12:00:00 [Warning] normal warning message"
        assertEquals(plain, SingBoxEngineManager.cleanXrayLogLine(plain, socksReady = true, quietLogLevel = true))

        val ansi = "\u001B[33m[Warning]\u001B[0m stripped line"
        assertEquals("[Warning] stripped line", SingBoxEngineManager.cleanXrayLogLine(ansi, socksReady = true, quietLogLevel = true))

        val spam = "protocol error: received DATA after END_STREAM"
        assertEquals("", SingBoxEngineManager.cleanXrayLogLine(spam, socksReady = true, quietLogLevel = true))

        val eofLine = "proxy/socks: failed to read request > EOF"
        assertEquals("", SingBoxEngineManager.cleanXrayLogLine(eofLine, socksReady = false, quietLogLevel = true))
        assertEquals(eofLine, SingBoxEngineManager.cleanXrayLogLine(eofLine, socksReady = true, quietLogLevel = true))
    }

    @Test
    fun diagnosticsLog_rateCapsIdenticalLinesWithCountSuffix() {
        io.aethervpn.android.core.DiagnosticsLog.clear()
        val baseMs = 1_700_000_000_000L
        repeat(50) { i ->
            io.aethervpn.android.core.DiagnosticsLog.recordInternal("Xray", "repeated identical error", baseMs + i * 5L)
        }
        val entries = io.aethervpn.android.core.DiagnosticsLog.entries()
        assertEquals(1, entries.size)
        assertTrue("Expected (x50) count suffix, got: ${entries[0]}", entries[0].endsWith("repeated identical error (x50)"))
    }
}

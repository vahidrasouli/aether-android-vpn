package io.aethervpn.android

import android.service.quicksettings.Tile
import io.aethervpn.android.core.ChainMode
import io.aethervpn.android.core.DelayBand
import io.aethervpn.android.core.DelayProbeResult
import io.aethervpn.android.core.HomeTelemetry
import io.aethervpn.android.core.PsiphonMode
import io.aethervpn.android.core.QuickSwitchMode
import io.aethervpn.android.core.RoutePipelineFormatter
import io.aethervpn.android.core.SingBoxProfile
import io.aethervpn.android.core.SoarPhase
import io.aethervpn.android.core.SoarRuntimeState
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.TunnelSnapshot
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnUiState
import io.aethervpn.android.ui.SparklineMath
import io.aethervpn.android.vpn.TileStateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

class HomeTelemetryTest {

    @Test
    fun routePipeline_formatsWarpMode() {
        val cfg = VpnConfig(singBoxEnabled = false, psiphonMode = PsiphonMode.OFF)
        val line = RoutePipelineFormatter.format(
            config = cfg,
            activeProfile = null,
            soarState = SoarRuntimeState(),
            isSoarSelected = false
        )
        assertEquals("Device ➔ WARP", line)
    }

    @Test
    fun routePipeline_formatsWarpToSingBoxWithProfile() {
        val cfg = VpnConfig(singBoxEnabled = true, chainMode = ChainMode.WARP_TO_SINGBOX)
        val profile = SingBoxProfile(
            id = "p1",
            name = "HK 07",
            protocol = "hysteria2",
            rawUriOrJson = "{}"
        )
        val line = RoutePipelineFormatter.format(
            config = cfg,
            activeProfile = profile,
            soarState = SoarRuntimeState(),
            isSoarSelected = false
        )
        assertEquals("Device ➔ WARP ➔ HK 07 (Hy2)", line)
    }

    @Test
    fun routePipeline_formatsSoarWithResolverCounts() {
        val cfg = VpnConfig()
        val soar = SoarRuntimeState(
            phase = SoarPhase.CONNECTED,
            activeResolvers = 6,
            totalResolvers = 8
        )
        val line = RoutePipelineFormatter.format(
            config = cfg,
            activeProfile = null,
            soarState = soar,
            isSoarSelected = true
        )
        assertEquals("Device ➔ Soar (6/8 DNS)", line)
    }

    @Test
    fun routePipeline_formatsPsiphonMode() {
        val cfg = VpnConfig(singBoxEnabled = false, psiphonMode = PsiphonMode.PSIPHON_ONLY)
        val line = RoutePipelineFormatter.format(
            config = cfg,
            activeProfile = null,
            soarState = SoarRuntimeState(),
            isSoarSelected = false
        )
        assertEquals("Device ➔ Psiphon", line)
    }

    @Test
    fun delayBand_classifiesGreenAmberRedAndTimeout() {
        assertEquals(DelayBand.GREEN, HomeTelemetry.classifyDelayBand(42L))
        assertEquals(DelayBand.GREEN, HomeTelemetry.classifyDelayBand(199L))
        assertEquals(DelayBand.AMBER, HomeTelemetry.classifyDelayBand(200L))
        assertEquals(DelayBand.AMBER, HomeTelemetry.classifyDelayBand(500L))
        assertEquals(DelayBand.RED, HomeTelemetry.classifyDelayBand(501L))
        assertEquals(DelayBand.RED, HomeTelemetry.classifyDelayBand(null))
        assertEquals(DelayBand.RED, HomeTelemetry.classifyDelayBand(-1L))
    }

    @Test
    fun delayProbe_handlesSuccessAndTimeoutOverLoopbackSocks5() {
        // 1. Success (HTTP 204)
        ServerSocket(0).use { server ->
            val port = server.localPort
            val worker = thread {
                server.accept().use { sock ->
                    val input = sock.getInputStream()
                    val out = sock.getOutputStream()
                    // Read greeting
                    val g = ByteArray(3)
                    input.read(g)
                    out.write(byteArrayOf(0x05, 0x00))
                    out.flush()
                    // Read CONNECT (ATYP=0x03)
                    val hdr = ByteArray(5)
                    input.read(hdr)
                    val domLen = hdr[4].toInt() and 0xFF
                    val rest = ByteArray(domLen + 2)
                    input.read(rest)
                    out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                    out.flush()
                    // Read HTTP request line and reply 204
                    val buf = ByteArray(512)
                    input.read(buf)
                    out.write("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n".toByteArray())
                    out.flush()
                }
            }
            val res = HomeTelemetry.probeGenerate204Internal(
                socksPort = port,
                timeoutMs = 2_000,
                tlsUpgrade = { raw, _ -> raw }
            )
            worker.join(2_000)
            assertNotNull(res.delayMs)
            assertNull(res.error)
            assertEquals(DelayBand.GREEN, res.band)
        }

        // 2. Timeout
        ServerSocket(0).use { silentServer ->
            val port = silentServer.localPort
            val worker = thread {
                silentServer.accept().use {
                    Thread.sleep(500)
                }
            }
            val timeoutRes = HomeTelemetry.probeGenerate204Internal(
                socksPort = port,
                timeoutMs = 150,
                tlsUpgrade = { raw, _ -> raw }
            )
            worker.join(1_000)
            assertNull(timeoutRes.delayMs)
            assertEquals(DelayBand.RED, timeoutRes.band)
            assertEquals("Timeout", HomeTelemetry.formatDelayLabel(timeoutRes))
        }
    }

    @Test
    fun formatBytes_andDuration_produceExpectedStrings() {
        assertEquals("0 B", HomeTelemetry.formatBytes(0L))
        assertEquals("512 B", HomeTelemetry.formatBytes(512L))
        assertEquals("1.5 KB", HomeTelemetry.formatBytes(1536L))
        assertEquals("2.00 MB", HomeTelemetry.formatBytes(2L * 1024L * 1024L))
        assertEquals("1.50 GB", HomeTelemetry.formatBytes(1_610_612_736L))

        assertEquals("00:00:00", HomeTelemetry.formatDuration(0L))
        assertEquals("00:01:05", HomeTelemetry.formatDuration(65L))
        assertEquals("01:02:03", HomeTelemetry.formatDuration(3723L))
    }

    @Test
    fun quickSwitchMode_mapsAndAppliesToConfig() {
        val base = VpnConfig()
        val warp = QuickSwitchMode.applyToConfig(base, QuickSwitchMode.WARP)
        assertEquals(QuickSwitchMode.WARP, QuickSwitchMode.fromConfig(warp, isSoarSelected = false))

        val warpSb = QuickSwitchMode.applyToConfig(base, QuickSwitchMode.WARP_TO_SINGBOX)
        assertEquals(QuickSwitchMode.WARP_TO_SINGBOX, QuickSwitchMode.fromConfig(warpSb, isSoarSelected = false))
        assertEquals(ChainMode.WARP_TO_SINGBOX, warpSb.chainMode)

        val psiphon = QuickSwitchMode.applyToConfig(base, QuickSwitchMode.PSIPHON)
        assertEquals(QuickSwitchMode.PSIPHON, QuickSwitchMode.fromConfig(psiphon, isSoarSelected = false))
        assertEquals(PsiphonMode.PSIPHON_ONLY, psiphon.psiphonMode)

        assertEquals(QuickSwitchMode.SOAR, QuickSwitchMode.fromConfig(base, isSoarSelected = true))
    }

    @Test
    fun tileStateMapper_mapsActiveInactiveUnavailable() {
        val cfg = VpnConfig(singBoxEnabled = false, psiphonMode = PsiphonMode.OFF)
        val active = TileStateMapper.map(
            TunnelSnapshot(phase = TunnelPhase.VPN_CONNECTED, tunActive = true),
            SoarRuntimeState(),
            cfg
        )
        assertEquals(Tile.STATE_ACTIVE, active.state)
        assertEquals("WARP", active.subtitle)

        val inactive = TileStateMapper.map(
            TunnelSnapshot(phase = TunnelPhase.STOPPED),
            SoarRuntimeState(),
            cfg
        )
        assertEquals(Tile.STATE_INACTIVE, inactive.state)

        val unavailable = TileStateMapper.map(
            TunnelSnapshot(phase = TunnelPhase.ERROR),
            SoarRuntimeState(),
            cfg
        )
        assertEquals(Tile.STATE_UNAVAILABLE, unavailable.state)
    }

    @Test
    fun speedFormatter_handlesZeroAndLiveRates() {
        assertEquals("0 B/s", HomeTelemetry.formatSpeed(0L))
        assertEquals("0 B/s", HomeTelemetry.formatSpeed(-42L))
        assertEquals("512 B/s", HomeTelemetry.formatSpeed(512L))
        assertEquals("320 KB/s", HomeTelemetry.formatSpeed(320L * 1024L))
        assertEquals("2.45 MB/s", HomeTelemetry.formatSpeed((2.45 * 1024 * 1024).toLong()))

        assertEquals(HomeTelemetry.FormattedSpeed("0", "B/s"), HomeTelemetry.formatSpeedParts(0L))
        assertEquals(HomeTelemetry.FormattedSpeed("512", "B/s"), HomeTelemetry.formatSpeedParts(512L))
        assertEquals(HomeTelemetry.FormattedSpeed("320", "KB/s"), HomeTelemetry.formatSpeedParts(320L * 1024L))
        assertEquals(
            HomeTelemetry.FormattedSpeed("2.45", "MB/s"),
            HomeTelemetry.formatSpeedParts((2.45 * 1024 * 1024).toLong())
        )
        assertEquals(
            HomeTelemetry.FormattedSpeed("1.50", "GB/s"),
            HomeTelemetry.formatSpeedParts((1.50 * 1024 * 1024 * 1024).toLong())
        )
    }

    @Test
    fun computeSafeRate_handlesCounterResetAndInvalidInputs() {
        assertEquals(1024L, HomeTelemetry.computeSafeRateBytesPerSec(2048L, 1024L, 1000L))
        assertEquals(0L, HomeTelemetry.computeSafeRateBytesPerSec(500L, 1000L, 1000L))
        assertEquals(0L, HomeTelemetry.computeSafeRateBytesPerSec(1000L, -1L, 1000L))
        assertEquals(0L, HomeTelemetry.computeSafeRateBytesPerSec(1000L, 0L, 0L))
        assertEquals(0L, HomeTelemetry.computeSafeRateBytesPerSec(1000L, 0L, -500L))
    }

    @Test
    fun miniSparkline_normalizesZeroEmptyAndLiveSamples() {
        assertEquals(emptyList<Float>(), SparklineMath.normalizeSamples(emptyList()))
        assertEquals(listOf(0f, 0f, 0f), SparklineMath.normalizeSamples(listOf(0f, -5f, Float.NaN)))
        val norm = SparklineMath.normalizeSamples(listOf(100f, 250f, 500f))
        assertEquals(3, norm.size)
        assertEquals(0.2f, norm[0], 0.001f)
        assertEquals(0.5f, norm[1], 0.001f)
        assertEquals(1.0f, norm[2], 0.001f)
    }

    @Test
    fun miniSparkline_smoothScalingPreservesNormalTrafficDuringSpikes() {
        assertEquals(emptyList<Float>(), SparklineMath.normalizeSamplesSmooth(emptyList()))
        assertEquals(
            listOf(0f, 0f, 0f, 0f),
            SparklineMath.normalizeSamplesSmooth(listOf(0f, -5f, Float.NaN, Float.POSITIVE_INFINITY))
        )
        val smooth = SparklineMath.normalizeSamplesSmooth(listOf(500f, 10_000f))
        assertEquals(2, smooth.size)
        assertEquals(0.2236f, smooth[0], 0.002f)
        assertEquals(1.0f, smooth[1], 0.001f)

        val out = FloatArray(3)
        SparklineMath.normalizeIntoSmooth(floatArrayOf(0f, 25f, 100f), 3, out)
        assertEquals(0f, out[0], 0.001f)
        assertEquals(0.5f, out[1], 0.001f)
        assertEquals(1.0f, out[2], 0.001f)
    }

    @Test
    fun countryCodeToFlagEmoji_convertsIsoAndHandlesInvalid() {
        assertEquals("\uD83C\uDDE9\uD83C\uDDEA", HomeTelemetry.countryCodeToFlagEmoji("DE"))
        assertEquals("\uD83C\uDDFA\uD83C\uDDF8", HomeTelemetry.countryCodeToFlagEmoji("us"))
        assertEquals("\uD83C\uDDEC\uD83C\uDDE7", HomeTelemetry.countryCodeToFlagEmoji(" uk "))
        assertEquals("", HomeTelemetry.countryCodeToFlagEmoji(""))
        assertEquals("", HomeTelemetry.countryCodeToFlagEmoji("   "))
        assertEquals("", HomeTelemetry.countryCodeToFlagEmoji("USA"))
        assertEquals("", HomeTelemetry.countryCodeToFlagEmoji("1A"))
    }

    @Test
    fun heroOrbSublabel_switchesBetweenTapToConnectAndLiveTimer() {
        assertEquals(
            "Tap to connect",
            HomeTelemetry.formatHeroOrbSublabel(VpnUiState.DISCONNECTED, elapsedSeconds = 99L)
        )
        assertEquals(
            "Tap to cancel",
            HomeTelemetry.formatHeroOrbSublabel(VpnUiState.CONNECTING, elapsedSeconds = 5L)
        )
        assertEquals(
            "00:24:18",
            HomeTelemetry.formatHeroOrbSublabel(VpnUiState.CONNECTED, elapsedSeconds = 24L * 60L + 18L)
        )
        assertEquals(
            "",
            HomeTelemetry.formatHeroOrbSublabel(VpnUiState.DISCONNECTING, elapsedSeconds = 12L)
        )
    }
}

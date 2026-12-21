package io.aethervpn.android.core

import java.io.BufferedReader
import java.io.EOFException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket

enum class QuickSwitchMode(val label: String) {
    WARP("WARP"),
    WARP_TO_SINGBOX("WARP → Sing-box"),
    SOAR("Soar"),
    PSIPHON("Psiphon");

    companion object {
        fun fromConfig(config: VpnConfig, isSoarSelected: Boolean): QuickSwitchMode? {
            if (isSoarSelected) return SOAR
            if (config.singBoxEnabled) {
                return if (config.chainMode == ChainMode.WARP_TO_SINGBOX) WARP_TO_SINGBOX else null
            }
            return when (config.psiphonMode) {
                PsiphonMode.OFF -> WARP
                PsiphonMode.PSIPHON_ONLY -> PSIPHON
                else -> null
            }
        }

        fun applyToConfig(base: VpnConfig, mode: QuickSwitchMode): VpnConfig {
            return when (mode) {
                WARP -> base.copy(
                    singBoxEnabled = false,
                    singBoxOnly = false,
                    psiphonMode = PsiphonMode.OFF
                )
                WARP_TO_SINGBOX -> base.copy(
                    singBoxEnabled = true,
                    singBoxOnly = false,
                    chainMode = ChainMode.WARP_TO_SINGBOX
                )
                PSIPHON -> base.copy(
                    singBoxEnabled = false,
                    singBoxOnly = false,
                    psiphonMode = PsiphonMode.PSIPHON_ONLY
                )
                SOAR -> base
            }
        }
    }
}

object RoutePipelineFormatter {
    private const val ARROW = " ➔ "

    fun shortProtocolTag(protocol: String): String {
        return when (protocol.trim().lowercase(Locale.US)) {
            "hysteria2", "hy2" -> "Hy2"
            "vless" -> "VLESS"
            "vmess" -> "VMess"
            "trojan" -> "Trojan"
            "shadowsocks", "ss" -> "SS"
            "tuic" -> "TUIC"
            "wireguard", "wg" -> "WG"
            "ssh" -> "SSH"
            "socks" -> "SOCKS"
            "http" -> "HTTP"
            else -> protocol.trim().ifBlank { "SB" }
        }
    }

    fun format(
        config: VpnConfig,
        activeProfile: SingBoxProfile?,
        soarState: SoarRuntimeState,
        isSoarSelected: Boolean
    ): String {
        if (isSoarSelected || soarState.isActive) {
            val active = soarState.activeResolvers
            val total = soarState.totalResolvers
            val soarSegment = when {
                active != null && total != null && total > 0 -> "Soar ($active/$total DNS)"
                soarState.profileName.isNotBlank() -> "Soar (${soarState.profileName})"
                else -> "Soar"
            }
            return "Device$ARROW$soarSegment"
        }

        if (config.singBoxEnabled) {
            val profileSegment = activeProfile?.let {
                "${it.name} (${shortProtocolTag(it.protocol)})"
            } ?: "Sing-box"
            return when (config.chainMode) {
                ChainMode.SINGBOX_ONLY -> "Device$ARROW$profileSegment"
                ChainMode.WARP_TO_SINGBOX -> "Device${ARROW}WARP$ARROW$profileSegment"
                ChainMode.SINGBOX_TO_WARP -> "Device$ARROW$profileSegment${ARROW}WARP"
                ChainMode.SINGBOX_TO_PSIPHON -> "Device$ARROW$profileSegment${ARROW}Psiphon"
                ChainMode.PSIPHON_TO_SINGBOX -> "Device${ARROW}Psiphon$ARROW$profileSegment"
                ChainMode.SINGBOX_TO_WARP_TO_PSIPHON ->
                    "Device$ARROW$profileSegment${ARROW}WARP${ARROW}Psiphon"
                ChainMode.SINGBOX_TO_PSIPHON_TO_WARP ->
                    "Device$ARROW$profileSegment${ARROW}Psiphon${ARROW}WARP"
            }
        }

        return when (config.psiphonMode) {
            PsiphonMode.OFF -> "Device${ARROW}WARP"
            PsiphonMode.WARP_TO_PSIPHON -> "Device${ARROW}WARP${ARROW}Psiphon"
            PsiphonMode.PSIPHON_TO_WARP -> "Device${ARROW}Psiphon${ARROW}WARP"
            PsiphonMode.PSIPHON_ONLY -> "Device${ARROW}Psiphon"
        }
    }
}

enum class DelayBand {
    GREEN,
    AMBER,
    RED
}

data class DelayProbeResult(
    val delayMs: Long?,
    val band: DelayBand,
    val error: String? = null
)

object HomeTelemetry {
    private const val PROBE_HOST = "cp.cloudflare.com"
    private const val PROBE_PORT = 443
    private const val PROBE_PATH = "/generate_204"
    private const val DEFAULT_TIMEOUT_MS = 5_000

    fun classifyDelayBand(delayMs: Long?): DelayBand {
        if (delayMs == null || delayMs < 0L) return DelayBand.RED
        return when {
            delayMs < 200L -> DelayBand.GREEN
            delayMs <= 500L -> DelayBand.AMBER
            else -> DelayBand.RED
        }
    }

    fun formatDelayLabel(result: DelayProbeResult): String {
        val ms = result.delayMs
        return if (ms != null && ms >= 0L) {
            "$ms ms"
        } else {
            "Timeout"
        }
    }

    fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        return when {
            b < 1024L -> "$b B"
            b < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", b / 1024.0)
            b < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", b / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", b / (1024.0 * 1024.0 * 1024.0))
        }
    }

    data class FormattedSpeed(val value: String, val unit: String)

    fun formatSpeedParts(bytesPerSec: Long): FormattedSpeed {
        val b = bytesPerSec.coerceAtLeast(0L)
        return when {
            b < 1024L -> FormattedSpeed("$b", "B/s")
            b < 1024L * 1024L -> FormattedSpeed(String.format(Locale.US, "%.0f", b / 1024.0), "KB/s")
            b < 1024L * 1024L * 1024L -> FormattedSpeed(String.format(Locale.US, "%.2f", b / (1024.0 * 1024.0)), "MB/s")
            else -> FormattedSpeed(String.format(Locale.US, "%.2f", b / (1024.0 * 1024.0 * 1024.0)), "GB/s")
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        val parts = formatSpeedParts(bytesPerSec)
        return "${parts.value} ${parts.unit}"
    }

    /** Computes non-negative bytes/sec rate safely, returning 0L on invalid elapsed time or counter reset. */
    fun computeSafeRateBytesPerSec(currentBytes: Long, previousBytes: Long, elapsedMs: Long): Long {
        if (previousBytes < 0L || elapsedMs <= 0L) return 0L
        val delta = (currentBytes - previousBytes).coerceAtLeast(0L)
        val dtSec = (elapsedMs / 1000.0).coerceAtLeast(0.5)
        val raw = delta / dtSec
        return if (raw.isFinite() && raw >= 0.0) raw.toLong() else 0L
    }

    fun formatDuration(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(0L)
        val s = clamped % 60L
        val m = (clamped / 60L) % 60L
        val h = clamped / 3600L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    /**
     * Converts a 2-letter ISO 3166-1 alpha-2 country code (e.g. `"DE"`, `"US"`)
     * into its regional-indicator flag emoji (e.g. `"🇩🇪"`, `"🇺🇸"`).
     * Returns `""` for invalid or blank inputs.
     */
    fun countryCodeToFlagEmoji(rawCode: String): String {
        val normalized = rawCode.trim().uppercase(Locale.US)
        val iso = if (normalized == "UK") "GB" else normalized
        if (iso.length != 2 || iso[0] !in 'A'..'Z' || iso[1] !in 'A'..'Z') return ""
        val first = Character.toChars(0x1F1E6 + (iso[0].code - 'A'.code))
        val second = Character.toChars(0x1F1E6 + (iso[1].code - 'A'.code))
        return String(first) + String(second)
    }

    /**
     * Formats the Hero Orb sublabel for the given [uiState].
     */
    fun formatHeroOrbSublabel(
        uiState: VpnUiState,
        elapsedSeconds: Long = 0L,
        disconnectedLabel: String = "Tap to connect",
        connectingLabel: String = "Tap to cancel"
    ): String {
        return when (uiState) {
            VpnUiState.DISCONNECTED -> disconnectedLabel
            VpnUiState.CONNECTING -> connectingLabel
            VpnUiState.CONNECTED -> formatDuration(elapsedSeconds)
            VpnUiState.DISCONNECTING -> ""
        }
    }

    fun probeGenerate204(
        socksPort: Int,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): DelayProbeResult {
        return probeGenerate204Internal(socksPort = socksPort, timeoutMs = timeoutMs)
    }

    internal fun probeGenerate204Internal(
        socksPort: Int,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        tlsUpgrade: (Socket, Int) -> Socket = { raw, timeout ->
            val sslFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
            (sslFactory.createSocket(raw, PROBE_HOST, PROBE_PORT, true) as SSLSocket).apply {
                soTimeout = timeout
                startHandshake()
            }
        }
    ): DelayProbeResult {
        var rawSocket: Socket? = null
        var sslSocket: Socket? = null
        val startNs = System.nanoTime()
        return try {
            rawSocket = Socket()
            rawSocket.soTimeout = timeoutMs
            rawSocket.connect(VpnConfig.loopbackSocketAddress(socksPort), timeoutMs)

            val outStream = rawSocket.getOutputStream()
            val inStream = rawSocket.getInputStream()

            // RFC 1928 Greeting (VER=5, NMETHODS=1, NO_AUTH=0x00)
            outStream.write(byteArrayOf(0x05, 0x01, 0x00))
            outStream.flush()

            val greetingReply = ByteArray(2)
            readFully(inStream, greetingReply)
            if (greetingReply[0] != 0x05.toByte() || greetingReply[1] != 0x00.toByte()) {
                return DelayProbeResult(null, DelayBand.RED, "SOCKS5 auth failed")
            }

            // RFC 1928 CONNECT to PROBE_HOST:443 (ATYP=0x03 domain)
            val hostBytes = PROBE_HOST.toByteArray(Charsets.US_ASCII)
            val connectReq = ByteArray(4 + 1 + hostBytes.size + 2)
            connectReq[0] = 0x05
            connectReq[1] = 0x01
            connectReq[2] = 0x00
            connectReq[3] = 0x03
            connectReq[4] = hostBytes.size.toByte()
            System.arraycopy(hostBytes, 0, connectReq, 5, hostBytes.size)
            connectReq[5 + hostBytes.size] = (PROBE_PORT shr 8).toByte()
            connectReq[5 + hostBytes.size + 1] = (PROBE_PORT and 0xFF).toByte()

            outStream.write(connectReq)
            outStream.flush()

            val replyHeader = ByteArray(4)
            readFully(inStream, replyHeader)
            if (replyHeader[0] != 0x05.toByte() || replyHeader[1] != 0x00.toByte()) {
                return DelayProbeResult(null, DelayBand.RED, "SOCKS5 connect error")
            }
            when (replyHeader[3].toInt() and 0xFF) {
                0x01 -> skipBytes(inStream, 4 + 2)
                0x03 -> {
                    val len = inStream.read()
                    if (len < 0) return DelayProbeResult(null, DelayBand.RED, "SOCKS5 EOF")
                    skipBytes(inStream, len + 2)
                }
                0x04 -> skipBytes(inStream, 16 + 2)
                else -> return DelayProbeResult(null, DelayBand.RED, "SOCKS5 atyp error")
            }

            sslSocket = tlsUpgrade(rawSocket, timeoutMs)
            val sslOut = sslSocket.getOutputStream()
            val sslIn = sslSocket.getInputStream()

            val request = "GET $PROBE_PATH HTTP/1.1\r\n" +
                "Host: $PROBE_HOST\r\n" +
                "User-Agent: AetherAndroid/2.4.0\r\n" +
                "Connection: close\r\n\r\n"
            sslOut.write(request.toByteArray(Charsets.US_ASCII))
            sslOut.flush()

            val reader = BufferedReader(InputStreamReader(sslIn, Charsets.UTF_8))
            val statusLine = reader.readLine()
                ?: return DelayProbeResult(null, DelayBand.RED, "Empty HTTP reply")
            val code = statusLine.split(" ", limit = 3).getOrNull(1)?.toIntOrNull() ?: 0
            if (code !in 200..299) {
                return DelayProbeResult(null, DelayBand.RED, "HTTP $code")
            }

            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            DelayProbeResult(
                delayMs = elapsedMs,
                band = classifyDelayBand(elapsedMs),
                error = null
            )
        } catch (_: SocketTimeoutException) {
            DelayProbeResult(null, DelayBand.RED, "Timeout")
        } catch (t: Throwable) {
            DelayProbeResult(null, DelayBand.RED, t.message ?: "Probe failed")
        } finally {
            runCatching { sslSocket?.close() }
            runCatching { rawSocket?.close() }
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) throw EOFException("Unexpected EOF")
            offset += read
        }
    }

    private fun skipBytes(input: InputStream, count: Int) {
        val buf = ByteArray(count)
        readFully(input, buf)
    }
}

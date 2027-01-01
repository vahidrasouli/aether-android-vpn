package io.aethervpn.android.core

import java.util.Locale

enum class ConnectBarStatus {
    IDLE,
    CONNECTING,
    CONNECTED,
    FAILED
}

data class ExitIpProof(
    val ip: String,
    val countryCode: String = "",
    val latencyMs: Long = 0L
)

data class XrayConnectBarState(
    val status: ConnectBarStatus = ConnectBarStatus.IDLE,
    val activeConfigName: String = "No profile selected",
    val connectedSinceMs: Long = 0L,
    val exitIp: String? = null,
    val countryCode: String? = null,
    val latencyMs: Long = 0L,
    val exitCheckFailed: Boolean = false,
    val errorReason: String? = null,
    val isSwitching: Boolean = false,
    val buttonLabel: String = "Connect",
    val statusLine: String = "Idle"
)

/**
 * Pure state machine and response parsers for the Xray profiles sticky connect bar
 * and lightweight exit-IP proof check.
 */
object XrayConnectBarStateMachine {
    const val EXIT_IP_TIMEOUT_MS = 5_000
    const val EXIT_IP_MAX_BYTES = 4_096
    const val EXIT_CHECK_FAILED_LABEL = "connected, exit check failed"

    /**
     * Parses a capped HTTP body from either `/cdn-cgi/trace` (`ip=`, `loc=`)
     * or a plain-text IP echo response into [ExitIpProof].
     */
    fun parseExitIpResponse(body: String, latencyMs: Long): Result<ExitIpProof> {
        val trimmed = body.take(EXIT_IP_MAX_BYTES).trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalStateException("Empty exit-IP response"))
        }

        val fields = mutableMapOf<String, String>()
        var hasKv = false
        for (rawLine in trimmed.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val idx = line.indexOf('=')
            if (idx > 0) {
                hasKv = true
                fields[line.substring(0, idx).trim().lowercase(Locale.US)] = line.substring(idx + 1).trim()
            }
        }

        val candidateIp = if (hasKv) {
            fields["ip"].orEmpty()
        } else {
            trimmed.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        }

        if (!isPlausibleIp(candidateIp)) {
            return Result.failure(IllegalStateException("Invalid exit IP: ${candidateIp.take(48)}"))
        }

        val rawCountry = fields["loc"].orEmpty().uppercase(Locale.US)
        val country = if (rawCountry.length == 2 && rawCountry.all { it in 'A'..'Z' }) rawCountry else ""
        return Result.success(
            ExitIpProof(
                ip = candidateIp,
                countryCode = country,
                latencyMs = latencyMs.coerceAtLeast(0L)
            )
        )
    }

    internal fun isPlausibleIp(value: String): Boolean {
        if (value.isEmpty() || value.length > 45) return false
        val ipv4Parts = value.split('.')
        if (ipv4Parts.size == 4) {
            return ipv4Parts.all { part ->
                part.isNotEmpty() && part.length <= 3 && part.all { it.isDigit() } &&
                    (part.toIntOrNull() ?: -1) in 0..255
            }
        }
        // IPv6 check: hex digits and colons, at least two colons.
        if (value.count { it == ':' } >= 2 && value.all { it == ':' || it == '.' || it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            return true
        }
        return false
    }

    fun formatElapsed(sinceMs: Long, nowMs: Long): String {
        if (sinceMs <= 0L || nowMs < sinceMs) return "00:00"
        val totalSec = (nowMs - sinceMs) / 1_000L
        val h = totalSec / 3_600L
        val m = (totalSec % 3_600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun derive(
        snapshot: TunnelSnapshot,
        activeProfileName: String?,
        nowMs: Long = System.currentTimeMillis(),
        exitCheckFailedOverride: Boolean? = null,
        switchErrorOverride: String? = null,
        isSwitching: Boolean = false
    ): XrayConnectBarState {
        val displayName = activeProfileName?.takeIf { it.isNotBlank() }
            ?: snapshot.gatewayLabel.takeIf { it.isNotBlank() }
            ?: "No profile selected"

        if (isSwitching) {
            return XrayConnectBarState(
                status = ConnectBarStatus.CONNECTING,
                activeConfigName = displayName,
                connectedSinceMs = snapshot.connectedSinceMs,
                isSwitching = true,
                buttonLabel = "Switching…",
                statusLine = "Switching…"
            )
        }

        return when (snapshot.phase) {
            TunnelPhase.STOPPED -> {
                if (!switchErrorOverride.isNullOrBlank()) {
                    XrayConnectBarState(
                        status = ConnectBarStatus.FAILED,
                        activeConfigName = displayName,
                        errorReason = switchErrorOverride,
                        buttonLabel = "Connect",
                        statusLine = "Failed: $switchErrorOverride"
                    )
                } else {
                    XrayConnectBarState(
                        status = ConnectBarStatus.IDLE,
                        activeConfigName = displayName,
                        buttonLabel = "Connect",
                        statusLine = "Idle"
                    )
                }
            }

            TunnelPhase.ERROR -> {
                val reason = switchErrorOverride?.takeIf { it.isNotBlank() }
                    ?: snapshot.errorMessage?.takeIf { it.isNotBlank() }
                    ?: "Connection failed"
                XrayConnectBarState(
                    status = ConnectBarStatus.FAILED,
                    activeConfigName = displayName,
                    errorReason = reason,
                    buttonLabel = "Connect",
                    statusLine = "Failed: $reason"
                )
            }

            TunnelPhase.WAITING_FOR_INTERNET,
            TunnelPhase.STARTING_CORE,
            TunnelPhase.CORE_CONNECTED,
            TunnelPhase.SOCKS5_READY,
            TunnelPhase.STARTING_HEV,
            TunnelPhase.TUN_ACTIVE,
            TunnelPhase.RECONNECTING -> XrayConnectBarState(
                status = ConnectBarStatus.CONNECTING,
                activeConfigName = displayName,
                buttonLabel = "Cancel",
                statusLine = "Connecting…"
            )

            TunnelPhase.DISCONNECTING -> XrayConnectBarState(
                status = ConnectBarStatus.CONNECTING,
                activeConfigName = displayName,
                buttonLabel = "Stopping…",
                statusLine = "Disconnecting…"
            )

            TunnelPhase.VPN_CONNECTED -> {
                val ip = snapshot.verifiedPublicIp?.takeIf { it.isNotBlank() }
                val cc = snapshot.countryCode?.takeIf { it.isNotBlank() }.orEmpty()
                val exitFailed = exitCheckFailedOverride ?: (ip == null)
                val since = formatElapsed(snapshot.connectedSinceMs, nowMs)
                val baseLine = when {
                    !switchErrorOverride.isNullOrBlank() -> "Switch failed: $switchErrorOverride"
                    exitFailed -> EXIT_CHECK_FAILED_LABEL
                    else -> {
                        val flag = if (cc.isNotEmpty()) HomeTelemetry.countryCodeToFlagEmoji(cc) else ""
                        val flagPart = if (flag.isNotEmpty()) "$flag " else ""
                        val latPart = if (snapshot.latencyMs > 0L) " • ${snapshot.latencyMs}ms" else ""
                        "Connected $since • $flagPart$ip$latPart"
                    }
                }
                XrayConnectBarState(
                    status = if (!switchErrorOverride.isNullOrBlank()) ConnectBarStatus.FAILED else ConnectBarStatus.CONNECTED,
                    activeConfigName = snapshot.gatewayLabel.takeIf { it.isNotBlank() } ?: displayName,
                    connectedSinceMs = snapshot.connectedSinceMs,
                    exitIp = ip,
                    countryCode = cc.ifBlank { null },
                    latencyMs = snapshot.latencyMs,
                    exitCheckFailed = exitFailed,
                    errorReason = switchErrorOverride,
                    buttonLabel = "Disconnect",
                    statusLine = baseLine
                )
            }
        }
    }
}

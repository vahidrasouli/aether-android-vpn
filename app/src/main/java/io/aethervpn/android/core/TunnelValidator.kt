package io.aethervpn.android.core

import java.io.BufferedReader
import java.io.EOFException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.Socket
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket

data class ValidationResult(
    val publicIp: String,
    val warpStatus: String,
    val colo: String,
    val latencyMs: Long,
    val countryCode: String = ""
)

/**
 * Real end-to-end tunnel validator through the local loopback Aether SOCKS5 endpoint.
 *
 * Implements a direct, lightweight RFC 1928 SOCKS5 client over a plain loopback TCP Socket,
 * completely bypassing Android ART/libcore's SocksSocketImpl to eliminate any possibility of
 * the platform `InetAddress.toString()` NullPointerException.
 *
 * Also provides an on-demand health check used on network transitions to avoid
 * unnecessary, battery-draining reconnects when the existing tunnel remains healthy.
 */
object TunnelValidator {
    private val TRACE_IP_BYTES = byteArrayOf(1, 1, 1, 1)
    private const val TRACE_IP_BYTES_STR = "1.1.1.1"
    private const val TRACE_HOST = "cloudflare.com"
    private const val TRACE_PORT = 443
    private const val DEFAULT_MAX_ATTEMPTS = 3
    private const val TRANSIENT_SOCKS_MAX_ATTEMPTS = 5
    private const val DEFAULT_RETRY_BACKOFF_MS = 600L
    private const val TRANSIENT_SOCKS_BASE_BACKOFF_MS = 1_000L
    private const val TRANSIENT_SSL_BASE_BACKOFF_MS = 350L
    private const val TRANSIENT_SSL_MAX_BACKOFF_MS = 2_000L

    internal class Socks5ReplyException(
        val repCode: Int,
        message: String
    ) : IllegalStateException(message)

    fun isTransientSocksFailure(error: Throwable?): Boolean {
        return error is Socks5ReplyException && error.repCode == 0x01
    }

    fun isTransientSslHandshakeFailure(error: Throwable?): Boolean {
        return error is javax.net.ssl.SSLHandshakeException
    }

    fun requiresWarpEgress(
        psiphonMode: PsiphonMode = PsiphonMode.OFF,
        chainMode: ChainMode? = null
    ): Boolean {
        if (chainMode != null) {
            return chainMode.isWarpFinalEgress
        }
        return psiphonMode == PsiphonMode.OFF || psiphonMode == PsiphonMode.PSIPHON_TO_WARP
    }

    fun verifyThroughSocks(
        socksPort: Int,
        timeoutMs: Int = 12_000,
        psiphonMode: PsiphonMode = PsiphonMode.OFF,
        maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
        retryDelayMs: Long = DEFAULT_RETRY_BACKOFF_MS,
        requireWarpOverride: Boolean? = null,
        chainMode: ChainMode? = null
    ): Result<ValidationResult> {
        return verifyThroughSocksInternal(
            socksPort = socksPort,
            timeoutMs = timeoutMs,
            psiphonMode = psiphonMode,
            maxAttempts = maxAttempts,
            retryDelayMs = retryDelayMs,
            requireWarpOverride = requireWarpOverride,
            chainMode = chainMode
        )
    }

    internal fun verifyThroughSocksInternal(
        socksPort: Int,
        timeoutMs: Int = 12_000,
        psiphonMode: PsiphonMode = PsiphonMode.OFF,
        maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
        retryDelayMs: Long = DEFAULT_RETRY_BACKOFF_MS,
        requireWarpOverride: Boolean? = null,
        chainMode: ChainMode? = null,
        tlsUpgrade: (Socket, Int) -> Socket = { raw, timeout ->
            val sslFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
            (sslFactory.createSocket(raw, TRACE_HOST, TRACE_PORT, true) as SSLSocket).apply {
                soTimeout = timeout
                startHandshake()
            }
        }
    ): Result<ValidationResult> {
        val initialAttempts = maxAttempts.coerceAtLeast(1)
        var effectiveMaxAttempts = initialAttempts
        var lastFailure: Result<ValidationResult>? = null
        var attempt = 1
        while (attempt <= effectiveMaxAttempts) {
            val attemptStartNs = System.nanoTime()
            val res = verifySingleAttempt(
                socksPort = socksPort,
                timeoutMs = timeoutMs,
                psiphonMode = psiphonMode,
                requireWarpOverride = requireWarpOverride,
                chainMode = chainMode,
                tlsUpgrade = tlsUpgrade
            )
            if (res.isSuccess) return res
            // Preserve a descriptive SOCKS/TLS failure over a subsequent ConnectException if port closed
            val err = res.exceptionOrNull()
            val durationMs = (System.nanoTime() - attemptStartNs) / 1_000_000L
            val causeDesc = err?.cause?.let { "${it::class.java.simpleName}: ${it.message}" } ?: "none"
            DiagnosticsLog.record(
                "TunnelValidator",
                "probe_fail target=$TRACE_HOST:$TRACE_PORT ($TRACE_IP_BYTES_STR) attempt=$attempt/$effectiveMaxAttempts duration_ms=$durationMs localProxy=127.0.0.1:$socksPort err=${err?.let { "${it::class.java.name}: ${it.message}" } ?: "unknown"} cause=$causeDesc"
            )
            val isTransientSocks01 = isTransientSocksFailure(err)
            val isTransientSsl = isTransientSslHandshakeFailure(err) && initialAttempts > 1
            if ((isTransientSocks01 || isTransientSsl) && initialAttempts > 1) {
                effectiveMaxAttempts = maxOf(effectiveMaxAttempts, TRANSIENT_SOCKS_MAX_ATTEMPTS)
            }
            if (lastFailure == null || err !is java.net.ConnectException) {
                lastFailure = res
            }
            if (attempt < effectiveMaxAttempts && retryDelayMs > 0L) {
                val sleepMs = if (isTransientSsl) {
                    val baseDelay = if (retryDelayMs == DEFAULT_RETRY_BACKOFF_MS) {
                        TRANSIENT_SSL_BASE_BACKOFF_MS
                    } else {
                        retryDelayMs
                    }
                    (baseDelay shl (attempt - 1)).coerceAtMost(TRANSIENT_SSL_MAX_BACKOFF_MS)
                } else if (isTransientSocks01) {
                    val baseDelay = if (retryDelayMs == DEFAULT_RETRY_BACKOFF_MS) {
                        TRANSIENT_SOCKS_BASE_BACKOFF_MS
                    } else {
                        retryDelayMs
                    }
                    baseDelay shl (attempt - 1)
                } else {
                    retryDelayMs * attempt
                }
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
            attempt++
        }
        return lastFailure ?: Result.failure(IllegalStateException("End-to-end validation failed"))
    }

    private fun verifySingleAttempt(
        socksPort: Int,
        timeoutMs: Int,
        psiphonMode: PsiphonMode,
        requireWarpOverride: Boolean? = null,
        chainMode: ChainMode? = null,
        tlsUpgrade: (Socket, Int) -> Socket
    ): Result<ValidationResult> {
        val startNs = System.nanoTime()
        var rawSocket: Socket? = null
        var sslSocket: Socket? = null

        return try {
            rawSocket = Socket()
            rawSocket.soTimeout = timeoutMs
            rawSocket.connect(VpnConfig.loopbackSocketAddress(socksPort), timeoutMs)

            val outStream = rawSocket.getOutputStream()
            val inStream = rawSocket.getInputStream()

            // 1. SOCKS5 Greeting (RFC 1928: VER 5, NMETHODS 1, METHOD 0x00 NO_AUTH)
            outStream.write(byteArrayOf(0x05, 0x01, 0x00))
            outStream.flush()

            val greetingReply = ByteArray(2)
            readFully(inStream, greetingReply)
            if (greetingReply[0] != 0x05.toByte()) {
                return Result.failure(IllegalStateException("Invalid SOCKS version: ${greetingReply[0]}"))
            }
            if (greetingReply[1] != 0x00.toByte()) {
                return Result.failure(IllegalStateException("SOCKS5 auth rejected: ${greetingReply[1]}"))
            }

            // 2. SOCKS5 CONNECT directly to 1.1.1.1:443 (VER: 5, CMD: 1 CONNECT, RSV: 0, ATYP: 1 IPv4)
            // Avoids inner DNS/mapdns timing stalls on SIM data right after tunnel startup.
            val connectReq = ByteArray(4 + 4 + 2)
            connectReq[0] = 0x05 // VER
            connectReq[1] = 0x01 // CMD: CONNECT
            connectReq[2] = 0x00 // RSV
            connectReq[3] = 0x01 // ATYP: IPv4
            System.arraycopy(TRACE_IP_BYTES, 0, connectReq, 4, 4)
            connectReq[8] = (TRACE_PORT shr 8).toByte()
            connectReq[9] = (TRACE_PORT and 0xFF).toByte()

            outStream.write(connectReq)
            outStream.flush()

            // 3. SOCKS5 Reply (VER, REP, RSV, ATYP, BND.ADDR, BND.PORT)
            val replyHeader = ByteArray(4)
            readFully(inStream, replyHeader)
            if (replyHeader[0] != 0x05.toByte()) {
                return Result.failure(IllegalStateException("Invalid SOCKS reply version: ${replyHeader[0]}"))
            }

            val repCode = replyHeader[1].toInt() and 0xFF
            if (repCode != 0x00) {
                val repDesc = when (repCode) {
                    0x01 -> "General SOCKS server failure"
                    0x02 -> "Connection not allowed by ruleset"
                    0x03 -> "Network unreachable"
                    0x04 -> "Host unreachable"
                    0x05 -> "Connection refused (upstream handshake failed)"
                    0x06 -> "TTL expired"
                    0x07 -> "Command not supported"
                    0x08 -> "Address type not supported"
                    else -> "SOCKS error code 0x%02X".format(repCode)
                }
                return Result.failure(Socks5ReplyException(repCode, "SOCKS5 CONNECT failed: $repDesc"))
            }

            // Skip BND.ADDR and BND.PORT per ATYP
            when (replyHeader[3].toInt() and 0xFF) {
                0x01 -> skipBytes(inStream, 4 + 2) // IPv4 (4) + Port (2)
                0x03 -> {
                    val len = inStream.read()
                    if (len < 0) return Result.failure(IllegalStateException("Premature EOF reading SOCKS5 domain length"))
                    skipBytes(inStream, len + 2)
                }
                0x04 -> skipBytes(inStream, 16 + 2) // IPv6 (16) + Port (2)
                else -> return Result.failure(IllegalStateException("Unknown SOCKS5 address type: ${replyHeader[3]}"))
            }

            // 4. Upgrade plain socket to TLS socket
            sslSocket = tlsUpgrade(rawSocket, timeoutMs)

            // 5. Minimal HTTP/1.1 GET /cdn-cgi/trace
            val sslOut = sslSocket.getOutputStream()
            val sslIn = sslSocket.getInputStream()

            val request = "GET /cdn-cgi/trace HTTP/1.1\r\n" +
                    "Host: $TRACE_HOST\r\n" +
                    "User-Agent: AetherAndroid/2.4.0\r\n" +
                    "Connection: close\r\n\r\n"
            sslOut.write(request.toByteArray(Charsets.US_ASCII))
            sslOut.flush()

            val reader = BufferedReader(InputStreamReader(sslIn, Charsets.UTF_8))
            val statusLine = reader.readLine()
                ?: return Result.failure(IllegalStateException("Empty response from trace endpoint"))

            val parts = statusLine.split(" ", limit = 3)
            val statusCode = parts.getOrNull(1)?.toIntOrNull() ?: 0
            if (statusCode !in 200..299) {
                return Result.failure(IllegalStateException("Tunnel trace check returned HTTP $statusCode: $statusLine"))
            }

            // Skip HTTP headers
            var line: String? = reader.readLine()
            while (!line.isNullOrEmpty()) {
                line = reader.readLine()
            }

            // Parse body fields
            val fields = mutableMapOf<String, String>()
            line = reader.readLine()
            while (line != null) {
                val idx = line.indexOf('=')
                if (idx > 0) {
                    fields[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
                }
                line = reader.readLine()
            }

            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            val ip = fields["ip"].orEmpty()
            val warp = fields["warp"].orEmpty()
            val colo = fields["colo"].orEmpty()
            val loc = fields["loc"].orEmpty()

            if (ip.isBlank()) {
                return Result.failure(IllegalStateException("Trace response missing public IP"))
            }

            val requireWarp = requireWarpOverride ?: requiresWarpEgress(psiphonMode, chainMode)
            if (requireWarp) {
                if (warp != "on" && warp != "plus") {
                    return Result.failure(
                        IllegalStateException("Traffic did not traverse Cloudflare WARP (warp=$warp)")
                    )
                }
            } else if (colo.isBlank() && loc.isBlank()) {
                return Result.failure(IllegalStateException("Trace response missing exit location"))
            }

            Result.success(
                ValidationResult(
                    publicIp = ip,
                    warpStatus = warp,
                    colo = colo.ifBlank { loc },
                    latencyMs = latencyMs,
                    countryCode = loc
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { sslSocket?.close() }
            runCatching { rawSocket?.close() }
        }
    }

    private fun readFully(inStream: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = inStream.read(buffer, offset, buffer.size - offset)
            if (read < 0) {
                throw EOFException("Premature stream end while reading SOCKS5 response (expected ${buffer.size} bytes, got $offset)")
            }
            offset += read
        }
    }

    private fun skipBytes(inStream: InputStream, count: Int) {
        var remaining = count
        while (remaining > 0) {
            val skipped = inStream.skip(remaining.toLong())
            if (skipped <= 0) {
                if (inStream.read() < 0) {
                    throw EOFException("Premature stream end while skipping SOCKS5 response bytes")
                }
                remaining--
            } else {
                remaining -= skipped.toInt()
            }
        }
    }

    /**
     * Lightweight single-shot exit-IP proof through the local SOCKS5 endpoint.
     * Timeout defaults to 5s and response body reading is strictly capped at [maxBytes] (4096 B).
     */
    fun fetchExitIpProof(
        socksPort: Int,
        timeoutMs: Int = XrayConnectBarStateMachine.EXIT_IP_TIMEOUT_MS,
        maxBytes: Int = XrayConnectBarStateMachine.EXIT_IP_MAX_BYTES,
        tlsUpgrade: (Socket, Int) -> Socket = { raw, timeout ->
            val sslFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
            (sslFactory.createSocket(raw, TRACE_HOST, TRACE_PORT, true) as SSLSocket).apply {
                soTimeout = timeout
                startHandshake()
            }
        }
    ): Result<ExitIpProof> {
        val startNs = System.nanoTime()
        var rawSocket: Socket? = null
        var sslSocket: Socket? = null
        return try {
            rawSocket = Socket()
            rawSocket.soTimeout = timeoutMs
            rawSocket.connect(VpnConfig.loopbackSocketAddress(socksPort), timeoutMs)

            val outStream = rawSocket.getOutputStream()
            val inStream = rawSocket.getInputStream()

            outStream.write(byteArrayOf(0x05, 0x01, 0x00))
            outStream.flush()
            val greetingReply = ByteArray(2)
            readFully(inStream, greetingReply)
            if (greetingReply[0] != 0x05.toByte() || greetingReply[1] != 0x00.toByte()) {
                return Result.failure(IllegalStateException("SOCKS5 greeting rejected"))
            }

            val connectReq = ByteArray(4 + 4 + 2)
            connectReq[0] = 0x05
            connectReq[1] = 0x01
            connectReq[2] = 0x00
            connectReq[3] = 0x01
            System.arraycopy(TRACE_IP_BYTES, 0, connectReq, 4, 4)
            connectReq[8] = (TRACE_PORT shr 8).toByte()
            connectReq[9] = (TRACE_PORT and 0xFF).toByte()
            outStream.write(connectReq)
            outStream.flush()

            val replyHeader = ByteArray(4)
            readFully(inStream, replyHeader)
            if (replyHeader[0] != 0x05.toByte() || replyHeader[1] != 0x00.toByte()) {
                return Result.failure(IllegalStateException("SOCKS5 CONNECT failed: 0x%02X".format(replyHeader[1].toInt() and 0xFF)))
            }
            when (replyHeader[3].toInt() and 0xFF) {
                0x01 -> skipBytes(inStream, 4 + 2)
                0x03 -> {
                    val len = inStream.read()
                    if (len < 0) return Result.failure(IllegalStateException("Premature EOF reading SOCKS5 domain"))
                    skipBytes(inStream, len + 2)
                }
                0x04 -> skipBytes(inStream, 16 + 2)
                else -> return Result.failure(IllegalStateException("Unknown SOCKS5 address type: ${replyHeader[3]}"))
            }

            sslSocket = tlsUpgrade(rawSocket, timeoutMs)
            val sslOut = sslSocket.getOutputStream()
            val sslIn = sslSocket.getInputStream()
            val request = "GET /cdn-cgi/trace HTTP/1.1\r\n" +
                "Host: $TRACE_HOST\r\n" +
                "User-Agent: AetherAndroid/2.4.0\r\n" +
                "Connection: close\r\n\r\n"
            sslOut.write(request.toByteArray(Charsets.US_ASCII))
            sslOut.flush()

            val cappedBuf = ByteArray(maxBytes.coerceIn(64, 16_384))
            var total = 0
            while (total < cappedBuf.size) {
                val n = sslIn.read(cappedBuf, total, cappedBuf.size - total)
                if (n <= 0) break
                total += n
            }
            val rawResponse = String(cappedBuf, 0, total, Charsets.UTF_8)
            val headerEnd = rawResponse.indexOf("\r\n\r\n")
            if (headerEnd < 0) {
                return Result.failure(IllegalStateException("Malformed exit-IP HTTP response"))
            }
            val statusLine = rawResponse.substringBefore("\r\n")
            val statusCode = statusLine.split(" ", limit = 3).getOrNull(1)?.toIntOrNull() ?: 0
            if (statusCode !in 200..299) {
                return Result.failure(IllegalStateException("Exit-IP check returned HTTP $statusCode"))
            }
            val body = rawResponse.substring(headerEnd + 4)
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            XrayConnectBarStateMachine.parseExitIpResponse(body, latencyMs)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { sslSocket?.close() }
            runCatching { rawSocket?.close() }
        }
    }

    /** Fast 1-shot health probe before tearing down an existing tunnel on network change. */
    fun probeHealth(
        socksPort: Int,
        psiphonMode: PsiphonMode = PsiphonMode.OFF,
        requireWarpOverride: Boolean? = null,
        chainMode: ChainMode? = null
    ): Result<ValidationResult> {
        return verifyThroughSocks(
            socksPort = socksPort,
            timeoutMs = 4_000,
            psiphonMode = psiphonMode,
            maxAttempts = 1,
            requireWarpOverride = requireWarpOverride,
            chainMode = chainMode
        )
    }

    /** Fast 1-shot health probe before tearing down an existing tunnel on network change. */
    fun isTunnelHealthy(
        socksPort: Int,
        psiphonMode: PsiphonMode = PsiphonMode.OFF,
        requireWarpOverride: Boolean? = null,
        chainMode: ChainMode? = null
    ): Boolean {
        return probeHealth(
            socksPort = socksPort,
            psiphonMode = psiphonMode,
            requireWarpOverride = requireWarpOverride,
            chainMode = chainMode
        ).isSuccess
    }
}

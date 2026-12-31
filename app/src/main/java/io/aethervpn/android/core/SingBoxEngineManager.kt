package io.aethervpn.android.core

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import java.io.BufferedReader
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket

data class SpeedProbeResult(
    val bytesDownloaded: Int,
    val elapsedMs: Long,
    val kbPerSec: Long
)

data class SpeedProbeProgress(
    val bytesRead: Long,
    val totalBytes: Long,
    val percent: Int,
    val kbPerSec: Long
)

class SpeedProbeStalledException(
    message: String,
    val bytesDownloaded: Int,
    val totalBytes: Long,
    val percentReached: Int,
    val partialKbPerSec: Long,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

data class SpeedCompareResult(
    val directSocks5: Result<SpeedProbeResult>,
    val throughTun: Result<SpeedProbeResult>
)

data class EphemeralTestWithSpeedResult(
    val validation: ValidationResult,
    val speedProbe: Result<SpeedProbeResult>,
    val isolationLogs: List<String> = emptyList()
)

/**
 * Manages the Xray-core ARM64 proxy subprocess (`libxray.so`).
 *
 * - Supports standard `vless`, `vmess`, `trojan`, `ss` URIs and raw Xray JSON.
 * - Unsupported legacy protocols (`hysteria2`, `hysteria`, `wireguard`, `tuic`, `ssh`)
 *   and raw sing-box JSON fail gracefully with a clear user-facing error.
 * Strict resource isolation:
 * - When `VpnConfig.singBoxEnabled` is false, guarantees zero subprocesses,
 *   zero config file generation, and zero RAM/CPU overhead.
 * - Forwards stdout/stderr to `DiagnosticsLog` under the `[Xray]` tag.
 */
class SingBoxEngineManager(private val privateDataDir: File) {

    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeProcess: Process? = null

    @Volatile
    private var isSocksReady: Boolean = false

    private var logReaderJob: Job? = null
    private var deathWatcherJob: Job? = null
    private var activeConfigFile: File? = null
    private val processGen = AtomicLong(0L)
    private var activeIntentionalStop = AtomicBoolean(false)

    /**
     * Invoked at most once when the active Xray process exits unexpectedly after becoming ready.
     * Never invoked on [stop], restart, or startup failure.
     */
    @Volatile
    var onUnexpectedExit: ((exitCode: Int) -> Unit)? = null

    suspend fun start(
        context: Context,
        config: VpnConfig,
        rawUriOrJson: String,
        listenPort: Int = VpnConfig.SING_BOX_SOCKS_PORT,
        upstreamSocksPort: Int? = null,
        readinessTimeoutMs: Long? = null,
        dialDesync: DialDesyncConfig? = null
    ): Result<Unit> {
        if (!config.singBoxEnabled) {
            return Result.failure(IllegalStateException("Xray core is disabled (master switch OFF)"))
        }

        val storeState = SingBoxProfileRepository.load(context.filesDir)
        val matchedProfile = storeState.profiles.firstOrNull { it.rawUriOrJson.trim() == rawUriOrJson.trim() }
            ?: storeState.activeProfile
        val effectiveDialDesync = dialDesync
            ?: SingBoxProfileRepository.resolveEffectiveDialDesync(storeState, matchedProfile)

        if (!XrayConfigBuilder.isXrayCompatible(rawUriOrJson)) {
            return Result.failure(
                IllegalStateException(UNSUPPORTED_PROTOCOL_ERROR)
            )
        }

        val binary = findXrayBinary(context)
            ?: return Result.failure(
                IllegalStateException("Xray-core binary (libxray.so) not found in nativeLibraryDir")
            )

        val effectiveReadinessTimeoutMs = readinessTimeoutMs ?: DEFAULT_READINESS_TIMEOUT_MS
        val runtimeJsonResult = XrayConfigBuilder.buildRuntimeConfig(
            rawUriOrJson = rawUriOrJson,
            listenPort = listenPort,
            logLevel = config.sbLogLevel,
            dpiEvasion = effectiveDialDesync,
            upstreamSocksPort = upstreamSocksPort,
            dpiTuning = config.dpiEvasionTuningParams()
        )
        if (runtimeJsonResult.isFailure) {
            return Result.failure(
                runtimeJsonResult.exceptionOrNull()
                    ?: IllegalStateException("Failed to build xray-core runtime config")
            )
        }

        stop()

        val stateDir = File(privateDataDir, "xray").apply { mkdirs() }
        val configFile = File(stateDir, "xray-config.json")
        val runtimeJson = runtimeJsonResult.getOrThrow()
        configFile.writeText(runtimeJson, Charsets.UTF_8)
        activeConfigFile = configFile

        val logTag = "Xray"
        val engineName = "xray-core"
        val envMap = resolveXrayEnvironment(
            dpiEvasion = effectiveDialDesync,
            logLevel = config.sbLogLevel,
            goMemLimit = config.goMemLimit,
            goMaxProcs = config.goMaxProcs,
            goGc = config.goGc
        )
        val dpiLabel = formatStartupDpiEvasionLabel(effectiveDialDesync, upstreamSocksPort)
        val ifaceLabel = activeNetIface.ifBlank { "-" }
        val netTypeLabel = activeNetType.ifBlank { "-" }
        DiagnosticsLog.record(
            "Xray",
            "Starting xray-core on 127.0.0.1:$listenPort [dpiEvasion=$dpiLabel] [iface=$ifaceLabel netType=$netTypeLabel epoch=$activeNetEpoch]"
        )
        if (normalizeDpiLogLevel(config.sbLogLevel) == "debug") {
            DiagnosticsLog.record(
                logTag,
                "lvl=DEBUG comp=env GOMEMLIMIT=${envMap["GOMEMLIMIT"] ?: "-"} GOMAXPROCS=${envMap["GOMAXPROCS"] ?: "auto"} GOGC=${envMap["GOGC"] ?: "-"}"
            )
        }

        val pb = ProcessBuilder(binary.absolutePath, "run", "-c", configFile.absolutePath)
            .directory(stateDir)
            .redirectErrorStream(true)
        pb.environment().apply {
            remove(DialDesyncConfig.ENV_VAR)
            remove(XrayConfigBuilder.DPI_EVASION_ENV_VAR)
            put(TTL_PROFILE_PATH_ENV_VAR, File(stateDir, "dpi_ttl_profile.json").absolutePath)
            envMap.forEach { (k, v) ->
                if (v != null) put(k, v) else remove(k)
            }
        }

        val proc = runCatching { pb.start() }.getOrElse { err ->
            cleanupConfigFile()
            return Result.failure(
                IllegalStateException("Failed to launch ${binary.name}: ${err.message}", err)
            )
        }
        val gen = processGen.incrementAndGet()
        val intentionalStop = AtomicBoolean(false)
        activeIntentionalStop = intentionalStop
        activeProcess = proc
        isSocksReady = false
        startLogPump(proc, logTag)

        // Allow Xray/HEV listener to bind before issuing the first SOCKS5 readiness probe.
        delay(INITIAL_READINESS_DELAY_MS)
        val deadline = System.currentTimeMillis() + effectiveReadinessTimeoutMs
        var backoffMs = 50L
        var attempts = 0
        while (System.currentTimeMillis() < deadline && attempts < MAX_READINESS_ATTEMPTS) {
            attempts++
            if (!proc.isAlive) {
                val exitCode = runCatching { proc.exitValue() }.getOrDefault(-1)
                stop()
                return Result.failure(IllegalStateException("$engineName exited prematurely (code $exitCode)"))
            }
            if (isSocks5Ready(listenPort)) {
                isSocksReady = true
                DiagnosticsLog.record(logTag, "Ready on 127.0.0.1:$listenPort")
                deathWatcherJob?.cancel()
                deathWatcherJob = startDeathWatcher(
                    scope = logScope,
                    proc = proc,
                    gen = gen,
                    currentGen = { processGen.get() },
                    intentionalStop = intentionalStop,
                    label = engineName
                ) { exitCode ->
                    isSocksReady = false
                    if (activeProcess === proc) {
                        activeProcess = null
                    }
                    DiagnosticsLog.record(
                        logTag,
                        "lvl=ERROR comp=watchdog $engineName exited unexpectedly (exitCode=$exitCode)"
                    )
                    onUnexpectedExit?.invoke(exitCode)
                }
                return Result.success(Unit)
            }
            delay(backoffMs)
            backoffMs = (backoffMs + 30L).coerceAtMost(250L)
        }

        stop()
        return Result.failure(
            IllegalStateException("Timed out waiting for $engineName listener on 127.0.0.1:$listenPort")
        )
    }

    fun isRunning(): Boolean {
        return activeProcess?.isAlive == true
    }

    fun stop() {
        activeIntentionalStop.set(true)
        processGen.incrementAndGet()
        isSocksReady = false
        deathWatcherJob?.cancel()
        deathWatcherJob = null
        val proc = activeProcess
        activeProcess = null
        logReaderJob?.cancel()
        logReaderJob = null
        if (proc != null) {
            runCatching {
                proc.destroy()
                if (!proc.waitFor(STOP_GRACE_MS, TimeUnit.MILLISECONDS)) {
                    proc.destroyForcibly()
                }
            }
        }
        cleanupConfigFile()
    }

    private fun cleanupConfigFile() {
        val f = activeConfigFile
        activeConfigFile = null
        runCatching { f?.delete() }
    }

    private fun startLogPump(proc: Process, tag: String) {
        logReaderJob?.cancel()
        logReaderJob = logScope.launch {
            runCatching {
                BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                    var line: String? = reader.readLine()
                    while (isActive && line != null) {
                        val cleaned = cleanXrayLogLine(line, socksReady = isSocksReady)
                        if (cleaned.isNotEmpty()) {
                            DiagnosticsLog.record(tag, cleaned)
                        }
                        line = reader.readLine()
                    }
                }
            }
        }
    }

    companion object {
        internal const val STOP_GRACE_MS = 150L
        internal const val INITIAL_READINESS_DELAY_MS = 50L
        internal const val MAX_READINESS_ATTEMPTS = 100
        internal const val DEFAULT_READINESS_TIMEOUT_MS = 15_000L
        internal const val REMOTE_RULESET_READINESS_TIMEOUT_MS = 40_000L
        internal const val EPHEMERAL_TEST_TIMEOUT_MS = 6_000L

        private fun isRuleSetCached(ruleSetsDir: File?, tag: String): Boolean {
            val file = ruleSetsDir?.let { File(it, "$tag.srs") } ?: return false
            return file.isFile && file.length() > 0L
        }

        internal fun hasRemoteRuleSets(
            adBlockSrsEnabled: Boolean,
            bypassDomesticLanEnabled: Boolean,
            ruleSetsDir: File? = null
        ): Boolean {
            if (adBlockSrsEnabled && !isRuleSetCached(ruleSetsDir, SingBoxRuleSetManager.TAG_ADS)) {
                return true
            }
            if (bypassDomesticLanEnabled && (
                    !isRuleSetCached(ruleSetsDir, SingBoxRuleSetManager.TAG_GEOSITE_IR) ||
                    !isRuleSetCached(ruleSetsDir, SingBoxRuleSetManager.TAG_GEOIP_IR)
                )
            ) {
                return true
            }
            return false
        }

        internal fun resolveReadinessTimeoutMs(
            adBlockSrsEnabled: Boolean,
            bypassDomesticLanEnabled: Boolean,
            ruleSetsDir: File? = null
        ): Long = if (hasRemoteRuleSets(adBlockSrsEnabled, bypassDomesticLanEnabled, ruleSetsDir)) {
            REMOTE_RULESET_READINESS_TIMEOUT_MS
        } else {
            DEFAULT_READINESS_TIMEOUT_MS
        }

        private val ANSI_ESCAPE_REGEX = Regex("\\u001B\\[[0-9;]*m")
        private val SINGBOX_PREFIX_REGEX = Regex(
            "^\\s*(TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL)\\[\\d+\\]\\s*(?:\\[\\d+\\s+[^\\]]+\\]\\s*)?(.*)$",
            RegexOption.IGNORE_CASE
        )
        private val SINGBOX_CONN_PREFIX_REGEX = Regex("^\\[\\d+\\s+[^\\]]+\\]\\s*")

        internal fun stripAnsiCodes(line: String): String {
            return ANSI_ESCAPE_REGEX.replace(line, "")
        }

        internal fun cleanSingBoxLogLine(rawLine: String): String {
            val noAnsi = stripAnsiCodes(rawLine).trim()
            if (noAnsi.isEmpty()) return ""
            val match = SINGBOX_PREFIX_REGEX.matchEntire(noAnsi)
            if (match != null) {
                val rawLevel = match.groupValues[1].uppercase(Locale.US)
                val label = when (rawLevel) {
                    "ERROR" -> "[Error]"
                    "FATAL" -> "[Fatal]"
                    "WARN", "WARNING" -> "[Warn]"
                    "INFO" -> "[Info]"
                    "DEBUG" -> "[Debug]"
                    "TRACE" -> "[Trace]"
                    else -> "[$rawLevel]"
                }
                val rest = match.groupValues[2].trim()
                return if (rest.isNotEmpty()) "$label $rest" else label
            }
            return SINGBOX_CONN_PREFIX_REGEX.replace(noAnsi, "").trim()
        }

        internal fun queryBinaryVersion(binary: File): String? {
            return runCatching {
                val proc = ProcessBuilder(binary.absolutePath, "version")
                    .redirectErrorStream(true)
                    .start()
                val finished = proc.waitFor(2, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    return@runCatching null
                }
                val output = proc.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                output.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .take(2)
                    .joinToString(" | ")
                    .takeIf { it.isNotBlank() }
            }.getOrNull()
        }

        internal const val UNSUPPORTED_PROTOCOL_ERROR =
            "Unsupported protocol or config format: Xray-core only supports vless, vmess, trojan, ss, and Xray JSON."

        fun findXrayBinary(context: Context): File? {
            val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
            val candidates = listOf(
                File(nativeLibDir, XrayConfigBuilder.BINARY_NAME),
                File(nativeLibDir, "xray"),
                File(context.filesDir, "xray")
            )
            return candidates.firstOrNull { it.exists() && it.canExecute() }
        }

        internal fun cleanXrayLogLine(rawLine: String, socksReady: Boolean = true): String {
            val cleaned = stripAnsiCodes(rawLine).trim()
            if (cleaned.contains("protocol error: received DATA after END_STREAM", ignoreCase = true)) {
                return ""
            }
            if (!socksReady && isBenignPreHandshakeSocksEOF(cleaned)) {
                return ""
            }
            return cleaned
        }

        internal fun isBenignPreHandshakeSocksEOF(line: String): Boolean {
            return line.contains("proxy/socks: failed to read request", ignoreCase = true) &&
                line.contains("EOF", ignoreCase = true)
        }

        internal fun shouldUseXray(rawUriOrJson: String, hasXrayBinary: Boolean): Boolean {
            return hasXrayBinary && XrayConfigBuilder.isXrayCompatible(rawUriOrJson)
        }

        const val NET_IFACE_ENV_VAR = "DISCOVERED_NET_IFACE"
        const val NET_TYPE_ENV_VAR = "DISCOVERED_NET_TYPE"
        const val NET_EPOCH_ENV_VAR = "DISCOVERED_NET_EPOCH"
        const val TTL_PROFILE_PATH_ENV_VAR = "DISCOVERED_TTL_PROFILE_PATH"
        const val DPI_LOG_LEVEL_ENV_VAR = "DISCOVERED_DPI_LOG_LEVEL"

        @Volatile
        private var activeNetIface: String = ""

        @Volatile
        private var activeNetType: String = ""

        @Volatile
        private var activeNetEpoch: Long = 0L

        @Volatile
        var dpiLogLevel: String = "warn"

        internal fun normalizeDpiLogLevel(raw: String?): String = when (raw?.trim()?.lowercase()) {
            "error", "err", "fatal" -> "error"
            "warn", "warning", "" -> "warn"
            "info" -> "info"
            "debug", "trace" -> "debug"
            else -> "warn"
        }

        internal fun formatStartupDpiEvasionLabel(
            dpiEvasion: DialDesyncConfig,
            upstreamSocksPort: Int?
        ): String = if (upstreamSocksPort != null && upstreamSocksPort in 1..65535) {
            "bypassed(chain)"
        } else {
            dpiEvasion.summaryLabel()
        }

        fun updateNetworkContext(iface: String, netType: String, epoch: Long) {
            activeNetIface = iface
            activeNetType = netType
            activeNetEpoch = epoch
        }

        const val MIN_GO_MEM_LIMIT_MIB = 16
        const val MAX_GO_MEM_LIMIT_MIB = 512
        const val DEFAULT_GO_MEM_LIMIT_MIB = 48
        const val MIN_GO_MAX_PROCS = 1
        const val MAX_GO_MAX_PROCS = 8
        const val MIN_GO_GC = 10
        const val MAX_GO_GC = 200
        const val DEFAULT_GO_GC = 50
        private val GO_MEM_REGEX = Regex("^\\s*(\\d+)\\s*(?:MiB|MB|M)?\\s*$", RegexOption.IGNORE_CASE)

        internal fun clampGoMemLimit(raw: String?): String {
            val match = raw?.let { GO_MEM_REGEX.matchEntire(it) }
            val parsed = match?.groupValues?.get(1)?.toIntOrNull()
            val clamped = (parsed ?: DEFAULT_GO_MEM_LIMIT_MIB).coerceIn(MIN_GO_MEM_LIMIT_MIB, MAX_GO_MEM_LIMIT_MIB)
            return "${clamped}MiB"
        }

        internal fun clampGoMaxProcs(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.equals("auto", ignoreCase = true)) return null
            val parsed = trimmed.toIntOrNull() ?: return null
            return parsed.coerceIn(MIN_GO_MAX_PROCS, MAX_GO_MAX_PROCS).toString()
        }

        internal fun clampGoGc(raw: String?): String {
            val trimmed = raw?.trim()?.removeSuffix("%")?.trim().orEmpty()
            val parsed = trimmed.toIntOrNull()
            return (parsed ?: DEFAULT_GO_GC).coerceIn(MIN_GO_GC, MAX_GO_GC).toString()
        }

        internal fun startDeathWatcher(
            scope: CoroutineScope,
            proc: Process,
            gen: Long,
            currentGen: () -> Long,
            intentionalStop: AtomicBoolean,
            label: String,
            onUnexpectedExit: (Int) -> Unit
        ): Job = scope.launch {
            val exitCode = try {
                proc.waitFor()
            } catch (_: InterruptedException) {
                return@launch
            } catch (_: Throwable) {
                return@launch
            }
            if (intentionalStop.get() || gen != currentGen()) {
                return@launch
            }
            onUnexpectedExit(exitCode)
        }

        internal fun resolveXrayEnvironment(
            dpiEvasion: DialDesyncConfig? = null,
            logLevel: String = dpiLogLevel,
            goMemLimit: String? = "48MiB",
            goMaxProcs: String? = "2",
            goGc: String? = "50"
        ): Map<String, String?> = linkedMapOf<String, String?>().apply {
            put("GOMEMLIMIT", clampGoMemLimit(goMemLimit))
            put("GOMAXPROCS", clampGoMaxProcs(goMaxProcs))
            put("GOGC", clampGoGc(goGc))
            put(NET_IFACE_ENV_VAR, activeNetIface.takeIf { it.isNotBlank() })
            put(NET_TYPE_ENV_VAR, activeNetType.takeIf { it.isNotBlank() })
            put(NET_EPOCH_ENV_VAR, activeNetEpoch.takeIf { it > 0L }?.toString())
            put(DPI_LOG_LEVEL_ENV_VAR, normalizeDpiLogLevel(logLevel))
        }

        internal fun resolveEphemeralXrayEnvironment(
            dpiEvasion: DialDesyncConfig? = null,
            logLevel: String = dpiLogLevel
        ): Map<String, String> = linkedMapOf<String, String>().apply {
            put("GOMEMLIMIT", "24MiB")
            put("GOMAXPROCS", "1")
            put("GOGC", "25")
            put(DPI_LOG_LEVEL_ENV_VAR, normalizeDpiLogLevel(logLevel))
        }

        fun isSocks5Ready(port: Int): Boolean {
            return try {
                Socket().use { sock ->
                    sock.soTimeout = 350
                    sock.connect(VpnConfig.loopbackSocketAddress(port), 350)
                    val out = sock.getOutputStream()
                    out.write(byteArrayOf(0x05, 0x01, 0x00))
                    out.flush()
                    val inStream = sock.getInputStream()
                    val response = ByteArray(2)
                    val read = inStream.read(response)
                    read == 2 && response[0] == 0x05.toByte() && response[1] == 0x00.toByte()
                }
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Runs an isolated, short-lived sing-box instance on an ephemeral localhost port,
         * performs a real HTTPS GET to https://www.cloudflare.com/cdn-cgi/trace,
         * and immediately tears down the test process and temp config.
         */
        suspend fun runEphemeralTraceTest(
            context: Context,
            config: VpnConfig,
            rawUriOrJson: String,
            timeoutMs: Long = EPHEMERAL_TEST_TIMEOUT_MS,
            dialDesync: DialDesyncConfig? = null
        ): Result<ValidationResult> {
            return withEphemeralSingBox(
                context = context,
                config = config,
                rawUriOrJson = rawUriOrJson,
                timeoutMs = timeoutMs,
                dialDesync = dialDesync
            ) { ephemeralPort, totalDeadline ->
                val remainingTimeoutMs = (totalDeadline - System.currentTimeMillis()).coerceIn(1_500L, timeoutMs).toInt()
                TunnelValidator.verifyThroughSocks(
                    socksPort = ephemeralPort,
                    timeoutMs = remainingTimeoutMs,
                    maxAttempts = 1,
                    requireWarpOverride = false
                )
            }
        }

        /**
         * Runs an isolated ephemeral sing-box instance and measures HTTP(S) response latency
         * against [testUrl] (configured in Core & Engine, defaulting to [VpnConfig.DEFAULT_SB_SPEED_TEST_URL]).
         */
        suspend fun runEphemeralUrlLatencyTest(
            context: Context,
            config: VpnConfig,
            rawUriOrJson: String,
            testUrl: String = config.effectiveSbSpeedTestUrl(),
            timeoutMs: Long = EPHEMERAL_TEST_TIMEOUT_MS,
            dialDesync: DialDesyncConfig? = null
        ): Result<Long> {
            val effectiveUrl = testUrl.trim().ifBlank { config.effectiveSbSpeedTestUrl() }
            return withEphemeralSingBox(
                context = context,
                config = config,
                rawUriOrJson = rawUriOrJson,
                timeoutMs = timeoutMs,
                dialDesync = dialDesync
            ) { ephemeralPort, totalDeadline ->
                val remainingTimeoutMs = (totalDeadline - System.currentTimeMillis()).coerceIn(1_500L, timeoutMs).toInt()
                val probe = runDirectSocks5UrlLatencyProbe(
                    socksPort = ephemeralPort,
                    testUrl = effectiveUrl,
                    timeoutMs = remainingTimeoutMs
                )
                val latencyMs = probe.getOrNull()
                if (probe.isSuccess && !SingBoxProfileRepository.isHealthyLatency(latencyMs)) {
                    Result.failure(IllegalStateException("Timeout (no valid numeric ping)"))
                } else {
                    probe
                }
            }
        }

        /**
         * Builds the ephemeral speed-test sing-box runtime JSON (direct outbound).
         */
        fun buildSpeedTestRuntimeConfig(
            rawUriOrJson: String,
            listenPort: Int,
            config: VpnConfig = VpnConfig(),
            dialDesync: DialDesyncConfig? = null
        ): Result<String> {
            return SingBoxConfigParser.buildRuntimeConfig(
                rawUriOrJson = rawUriOrJson,
                listenPort = listenPort,
                upstreamSocksPort = null,
                config = config,
                dialDesync = dialDesync
            )
        }

        /**
         * Runs an isolated ephemeral sing-box trace test followed by a direct SOCKS5
         * throughput probe while VpnService is OFF (A/B isolation vs. VPN ON).
         */
        suspend fun runEphemeralTraceAndSpeedTest(
            context: Context,
            config: VpnConfig,
            rawUriOrJson: String,
            traceTimeoutMs: Long = EPHEMERAL_TEST_TIMEOUT_MS,
            speedProbeTimeoutMs: Int = 25_000,
            dialDesync: DialDesyncConfig? = null,
            onSpeedProgress: ((SpeedProbeProgress) -> Unit)? = null
        ): Result<EphemeralTestWithSpeedResult> {
            return withEphemeralSingBox(
                context = context,
                config = config,
                rawUriOrJson = rawUriOrJson,
                timeoutMs = traceTimeoutMs,
                upstreamSocksPort = null,
                dialDesync = dialDesync
            ) { ephemeralPort, totalDeadline ->
                val remainingTimeoutMs = (totalDeadline - System.currentTimeMillis()).coerceIn(1_500L, traceTimeoutMs).toInt()
                val validationResult = TunnelValidator.verifyThroughSocks(
                    socksPort = ephemeralPort,
                    timeoutMs = remainingTimeoutMs,
                    maxAttempts = 1,
                    requireWarpOverride = false
                )
                if (validationResult.isFailure) {
                    return@withEphemeralSingBox Result.failure(
                        validationResult.exceptionOrNull() ?: IllegalStateException("Trace test failed")
                    )
                }
                val validation = validationResult.getOrThrow()
                if (!SingBoxProfileRepository.isHealthyLatency(validation.latencyMs)) {
                    return@withEphemeralSingBox Result.failure(
                        IllegalStateException("Timeout (no valid numeric ping)")
                    )
                }
                val speedResult = runDirectSocks5SpeedProbeUrl(
                    socksPort = ephemeralPort,
                    speedTestUrl = config.effectiveSbSpeedTestUrl(),
                    timeoutMs = speedProbeTimeoutMs,
                    onProgress = onSpeedProgress
                )
                Result.success(
                    EphemeralTestWithSpeedResult(
                        validation = validation,
                        speedProbe = speedResult
                    )
                )
            }
        }

        private suspend fun runStallIsolationProbes(
            context: Context,
            rawUriOrJson: String,
            timeoutMs: Int
        ): List<String> {
            val logs = mutableListOf<String>()

            // 1. Bare-bones JSON check (no DNS, no sniff, no route rules) with debug logging
            val bareConfigJson = SingBoxConfigParser.buildBareBonesConfig(
                rawUriOrJson = rawUriOrJson,
                logLevel = "debug"
            )
            if (bareConfigJson.isFailure) {
                logs += "Bare-bones proxy probe: config error (${bareConfigJson.exceptionOrNull()?.message})"
            } else {
                var capturedDebugTail: List<String> = emptyList()
                val bareResult = withEphemeralSingBoxJson(
                    context = context,
                    configJsonProvider = { port ->
                        SingBoxConfigParser.buildBareBonesConfig(
                            rawUriOrJson = rawUriOrJson,
                            listenPort = port,
                            logLevel = "debug"
                        ).getOrThrow()
                    },
                    timeoutMs = EPHEMERAL_TEST_TIMEOUT_MS,
                    maxLogLines = 30
                ) { ephemeralPort, _, recentLogs ->
                    val probeRes = runDirectSocks5SpeedProbe(
                        socksPort = ephemeralPort,
                        timeoutMs = timeoutMs
                    )
                    if (probeRes.isFailure) {
                        capturedDebugTail = recentLogs().takeLast(5)
                    }
                    probeRes
                }
                logs += "Bare-bones proxy probe: ${formatIsolationOutcome(bareResult)}"
                if (bareResult.isFailure) {
                    val tailSummary = if (capturedDebugTail.isNotEmpty()) {
                        capturedDebugTail.joinToString(" | ")
                    } else {
                        "<no debug output>"
                    }
                    logs += "Bare-bones debug tail (last ${capturedDebugTail.size}): $tailSummary"
                }
            }

            // 2. Local Xray direct-outbound check (no remote proxy)
            val directResult = withEphemeralSingBoxJson(
                context = context,
                configJsonProvider = { port ->
                    SingBoxConfigParser.buildDirectOutboundConfig(
                        listenPort = port,
                        logLevel = "warn"
                    )
                },
                timeoutMs = EPHEMERAL_TEST_TIMEOUT_MS,
                maxLogLines = 15
            ) { ephemeralPort, _, _ ->
                val primary = runDirectSocks5SpeedProbe(
                    socksPort = ephemeralPort,
                    host = SPEED_PROBE_HOST,
                    port = 80,
                    path = "/__down?bytes=$SPEED_PROBE_BYTES",
                    useTls = false,
                    timeoutMs = timeoutMs
                )
                if (primary.isSuccess || extractStalledKb(primary.exceptionOrNull()) != null) {
                    primary
                } else {
                    runDirectSocks5SpeedProbe(
                        socksPort = ephemeralPort,
                        host = "www.google.com",
                        port = 443,
                        path = "/images/branding/googlelogo/2x/googlelogo_color_272x92dp.png",
                        useTls = true,
                        exactBytesRequired = false,
                        timeoutMs = timeoutMs
                    )
                }
            }
            logs += "Direct-outbound probe: ${formatIsolationOutcome(directResult)}"

            return logs
        }

        private suspend fun <T> withEphemeralSingBox(
            context: Context,
            config: VpnConfig,
            rawUriOrJson: String,
            timeoutMs: Long,
            upstreamSocksPort: Int? = null,
            dialDesync: DialDesyncConfig? = null,
            block: suspend (ephemeralPort: Int, totalDeadline: Long) -> Result<T>
        ): Result<T> {
            if (!XrayConfigBuilder.isXrayCompatible(rawUriOrJson)) {
                return Result.failure(IllegalStateException(UNSUPPORTED_PROTOCOL_ERROR))
            }
            val xrayBinary = findXrayBinary(context)
                ?: return Result.failure(IllegalStateException("Xray-core binary (libxray.so) not found in nativeLibraryDir"))
            return withEphemeralSingBoxJson(
                context = context,
                configJsonProvider = { ephemeralPort ->
                    XrayConfigBuilder.buildRuntimeConfig(
                        rawUriOrJson = rawUriOrJson,
                        listenPort = ephemeralPort,
                        logLevel = config.sbLogLevel,
                        dpiEvasion = dialDesync,
                        upstreamSocksPort = upstreamSocksPort,
                        dpiTuning = config.dpiEvasionTuningParams()
                    ).getOrThrow()
                },
                timeoutMs = timeoutMs,
                dialDesync = dialDesync,
                xrayBinary = xrayBinary,
                logLevel = config.sbLogLevel
            ) { ephemeralPort, totalDeadline, _ ->
                block(ephemeralPort, totalDeadline)
            }
        }

        private suspend fun <T> withEphemeralSingBoxJson(
            context: Context,
            configJsonProvider: (ephemeralPort: Int) -> String,
            timeoutMs: Long,
            maxLogLines: Int = 20,
            dialDesync: DialDesyncConfig? = null,
            xrayBinary: File? = null,
            logLevel: String = dpiLogLevel,
            block: suspend (ephemeralPort: Int, totalDeadline: Long, recentLogs: () -> List<String>) -> Result<T>
        ): Result<T> {
            val engineName = "xray-core"
            val binary = xrayBinary ?: findXrayBinary(context)
                ?: return Result.failure(IllegalStateException("Xray-core binary (libxray.so) not found in nativeLibraryDir"))

            val ephemeralPort = runCatching {
                ServerSocket(0, 1, VpnConfig.LOOPBACK_INET4).use { it.localPort }
            }.getOrElse {
                return Result.failure(IllegalStateException("Failed to allocate ephemeral port: ${it.message}"))
            }

            val runtimeJson = runCatching { configJsonProvider(ephemeralPort) }.getOrElse {
                return Result.failure(it)
            }

            val testDir = File(context.cacheDir, "xray-test").apply { mkdirs() }
            val testConfig = File(testDir, "test-$ephemeralPort.json")
            testConfig.writeText(runtimeJson, Charsets.UTF_8)

            var proc: Process? = null
            var drainJob: Job? = null
            val outputTail = StringBuilder()
            val recentLines = ArrayDeque<String>()
            val envMap = resolveEphemeralXrayEnvironment(dialDesync, logLevel)
            val cancelHandle = coroutineContext[Job]?.invokeOnCompletion {
                runCatching { proc?.destroyForcibly() }
            }
            return try {
                val pb = ProcessBuilder(binary.absolutePath, "run", "-c", testConfig.absolutePath)
                    .directory(testDir)
                    .redirectErrorStream(true)
                pb.environment().apply {
                    remove(DialDesyncConfig.ENV_VAR)
                    remove(XrayConfigBuilder.DPI_EVASION_ENV_VAR)
                    putAll(envMap)
                }
                proc = pb.start()

                // Continuously drain combined stdout/stderr so a full OS pipe buffer can never deadlock the core
                drainJob = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching {
                        BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                            var line: String? = reader.readLine()
                            while (isActive && line != null) {
                                val cleaned = cleanXrayLogLine(line)
                                if (cleaned.isNotEmpty()) {
                                    if (cleaned.contains("dpievasion", ignoreCase = true)) {
                                        DiagnosticsLog.record("Xray", cleaned)
                                    }
                                    synchronized(outputTail) {
                                        if (outputTail.isNotEmpty()) outputTail.append('\n')
                                        outputTail.append(cleaned)
                                        if (outputTail.length > 600) {
                                            outputTail.delete(0, outputTail.length - 300)
                                        }
                                        recentLines.addLast(cleaned)
                                        while (recentLines.size > maxLogLines) {
                                            recentLines.removeFirst()
                                        }
                                    }
                                }
                                line = reader.readLine()
                            }
                        }
                    }
                }

                val totalDeadline = System.currentTimeMillis() + timeoutMs
                val startupBudgetMs = minOf(timeoutMs - 1_500L, 3_500L).coerceAtLeast(1_500L)
                val startupDeadline = System.currentTimeMillis() + startupBudgetMs
                var ready = false
                while (System.currentTimeMillis() < startupDeadline) {
                    if (!proc.isAlive) {
                        val output = synchronized(outputTail) { outputTail.toString().trim().takeLast(300) }
                        return Result.failure(
                            IllegalStateException(
                                if (output.isNotBlank()) "$engineName exited: $output" else "$engineName exited during test startup"
                            )
                        )
                    }
                    if (isSocks5Ready(ephemeralPort)) {
                        ready = true
                        break
                    }
                    delay(75L)
                }

                if (!ready) {
                    return Result.failure(IllegalStateException("Timed out waiting for test $engineName listener"))
                }

                val recentLogsProvider: () -> List<String> = {
                    synchronized(outputTail) { recentLines.toList() }
                }
                block(ephemeralPort, totalDeadline, recentLogsProvider)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                cancelHandle?.dispose()
                drainJob?.cancel()
                runCatching {
                    proc?.destroy()
                    if (proc != null && !proc.waitFor(400, TimeUnit.MILLISECONDS)) {
                        proc.destroyForcibly()
                    }
                }
                runCatching { testConfig.delete() }
            }
        }

        const val SPEED_PROBE_BYTES = 262_144
        const val SPEED_COMPARE_BYTES = 524_288
        const val SPEED_TEST_1MB_BYTES = 1_048_576
        internal const val SPEED_PROBE_BUFFER_BYTES = 32 * 1024
        private const val SPEED_PROBE_HOST = "speed.cloudflare.com"
        private const val SPEED_PROBE_PORT = 443
        private val STALLED_KB_REGEX = Regex("stalled at (\\d+)KB")
        private val INCOMPLETE_BYTES_REGEX = Regex("Incomplete download: (\\d+)B")

        /**
         * Formats throughput in explicit rate units (`KB/s` below 1024 KB/s, `MB/s` at or above).
         */
        fun formatSpeedRate(kbPerSec: Long): String {
            val safeKb = kbPerSec.coerceAtLeast(0L)
            return if (safeKb >= 1024L) {
                String.format(java.util.Locale.US, "%.1f MB/s", safeKb / 1024.0)
            } else {
                "$safeKb KB/s"
            }
        }

        internal fun buildNoCacheSpeedProbeRequest(host: String, path: String): String {
            return "GET $path HTTP/1.1\r\n" +
                "Host: $host\r\n" +
                "User-Agent: AetherAndroid/2.4.0\r\n" +
                "Cache-Control: no-cache, no-store, max-age=0\r\n" +
                "Pragma: no-cache\r\n" +
                "Connection: close\r\n\r\n"
        }

        fun formatSpeedProbeLog(
            result: Result<SpeedProbeResult>,
            requestedBytes: Int = SPEED_PROBE_BYTES
        ): String {
            return result.fold(
                onSuccess = { probe ->
                    val kb = (probe.bytesDownloaded / 1024).coerceAtLeast(1)
                    "Direct SOCKS5 throughput: ${kb}KB in ${probe.elapsedMs}ms (${probe.kbPerSec} KB/s)"
                },
                onFailure = { err ->
                    "Direct SOCKS5 throughput failed (${requestedBytes / 1024}KB): ${err.message ?: err.javaClass.simpleName}"
                }
            )
        }

        private fun extractStalledKb(err: Throwable?): Int? {
            val msg = err?.message.orEmpty()
            val stalledMatch = STALLED_KB_REGEX.find(msg)
            if (stalledMatch != null) {
                return stalledMatch.groupValues[1].toIntOrNull()
            }
            val incompleteMatch = INCOMPLETE_BYTES_REGEX.find(msg)
            if (incompleteMatch != null) {
                val bytes = incompleteMatch.groupValues[1].toIntOrNull() ?: 0
                return bytes / 1024
            }
            return null
        }

        private fun formatIsolationOutcome(result: Result<SpeedProbeResult>): String {
            return result.fold(
                onSuccess = { probe -> "${probe.kbPerSec} KB/s" },
                onFailure = { err ->
                    val stalledKb = extractStalledKb(err)
                    if (stalledKb != null) {
                        "stalled at $stalledKb KB"
                    } else {
                        "failed (${err.message ?: err.javaClass.simpleName})"
                    }
                }
            )
        }

        fun formatCompactSpeedBadge(result: Result<SpeedProbeResult>): String {
            return result.fold(
                onSuccess = { probe -> formatSpeedRate(probe.kbPerSec) },
                onFailure = { err ->
                    val stalledKb = extractStalledKb(err)
                    if (stalledKb != null) "stalled at $stalledKb KB" else "speed err"
                }
            )
        }

        fun formatSpeedCompareLog(
            result: SpeedCompareResult,
            requestedBytes: Int = SPEED_COMPARE_BYTES
        ): String {
            val kbLabel = (requestedBytes / 1024).coerceAtLeast(1)
            val socksText = result.directSocks5.fold(
                onSuccess = { "${it.kbPerSec} KB/s" },
                onFailure = { err -> "ERR(${err.message ?: err.javaClass.simpleName})" }
            )
            val tunText = result.throughTun.fold(
                onSuccess = { "${it.kbPerSec} KB/s" },
                onFailure = { err -> "ERR(${err.message ?: err.javaClass.simpleName})" }
            )
            return "Speed Compare (${kbLabel}KB): Direct SOCKS5=$socksText | Through TUN=$tunText"
        }

        /**
         * Manual A/B throughput check when connected in Sing-box Only mode:
         * 1. Downloads 512KB directly via 127.0.0.1:[socksPort] (bypassing HEV TUN).
         * 2. Downloads 512KB via normal tun0 (through HEV TUN -> sing-box).
         */
        fun runSocksVsTunSpeedCompare(
            socksPort: Int = VpnConfig.SING_BOX_SOCKS_PORT,
            bytesToDownload: Int = SPEED_COMPARE_BYTES,
            timeoutMs: Int = 25_000
        ): SpeedCompareResult {
            val directResult = runDirectSocks5SpeedProbe(
                socksPort = socksPort,
                bytesToDownload = bytesToDownload,
                timeoutMs = timeoutMs
            )
            val tunResult = runTunSpeedProbe(
                bytesToDownload = bytesToDownload,
                timeoutMs = timeoutMs
            )
            return SpeedCompareResult(
                directSocks5 = directResult,
                throughTun = tunResult
            )
        }

        /**
         * Downloads [bytesToDownload] bytes from `https://speed.cloudflare.com/__down?bytes=...`
         * over the active system/TUN interface (through HEV TUN -> sing-box).
         */
        fun runTunSpeedProbe(
            bytesToDownload: Int = SPEED_COMPARE_BYTES,
            timeoutMs: Int = 25_000,
            host: String = SPEED_PROBE_HOST,
            path: String = "/__down?bytes=$bytesToDownload"
        ): Result<SpeedProbeResult> {
            var conn: HttpsURLConnection? = null
            var bodyBytesRead = 0
            return try {
                val url = URL("https://$host$path")
                conn = (url.openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    useCaches = false
                    defaultUseCaches = false
                    setRequestProperty("User-Agent", "AetherAndroid/2.4.0")
                    setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("Connection", "close")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return Result.failure(IllegalStateException("HTTP $code"))
                }
                val startNs = System.nanoTime()
                val buf = ByteArray(SPEED_PROBE_BUFFER_BYTES)
                conn.inputStream.use { inStream ->
                    while (bodyBytesRead < bytesToDownload) {
                        val n = inStream.read(buf)
                        if (n < 0) break
                        bodyBytesRead += n
                    }
                }
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                if (bodyBytesRead < bytesToDownload) {
                    return Result.failure(
                        EOFException("Incomplete download: ${bodyBytesRead}B of ${bytesToDownload}B after ${elapsedMs}ms")
                    )
                }
                val kbPerSec = (bodyBytesRead.toLong() * 1000L) / (elapsedMs * 1024L)
                Result.success(
                    SpeedProbeResult(
                        bytesDownloaded = bodyBytesRead,
                        elapsedMs = elapsedMs,
                        kbPerSec = kbPerSec
                    )
                )
            } catch (e: Exception) {
                val stalledSuffix = if (bodyBytesRead > 0) {
                    " (stalled at ${bodyBytesRead / 1024}KB / ${bodyBytesRead}B)"
                } else {
                    ""
                }
                Result.failure(IllegalStateException("${e.message ?: e.javaClass.simpleName}$stalledSuffix", e))
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

        internal data class ParsedSpeedProbeTarget(
            val host: String,
            val port: Int,
            val path: String,
            val useTls: Boolean,
            val expectedBytes: Int,
            val exactBytesRequired: Boolean
        )

        internal fun parseSpeedProbeUrl(rawUrl: String): ParsedSpeedProbeTarget {
            val normalized = rawUrl.trim().ifBlank { VpnConfig.DEFAULT_SB_SPEED_TEST_URL }
            val parsed = runCatching { URL(normalized) }.getOrNull()
            if (parsed == null || parsed.host.isNullOrBlank()) {
                return ParsedSpeedProbeTarget(
                    host = SPEED_PROBE_HOST,
                    port = SPEED_PROBE_PORT,
                    path = "/__down?bytes=${SPEED_TEST_1MB_BYTES}",
                    useTls = true,
                    expectedBytes = SPEED_TEST_1MB_BYTES,
                    exactBytesRequired = true
                )
            }
            val useTls = !parsed.protocol.equals("http", ignoreCase = true)
            val port = if (parsed.port > 0) parsed.port else if (useTls) 443 else 80
            val rawPath = parsed.path.orEmpty().ifBlank { "/" }
            val query = parsed.query?.takeIf { it.isNotBlank() }
            val fullPath = if (query != null) "$rawPath?$query" else rawPath
            val bytesFromQuery = query
                ?.split('&')
                ?.firstNotNullOfOrNull { param ->
                    val kv = param.split('=', limit = 2)
                    if (kv.size == 2 && kv[0].equals("bytes", ignoreCase = true)) {
                        kv[1].toIntOrNull()?.takeIf { it > 0 }
                    } else {
                        null
                    }
                }
            return ParsedSpeedProbeTarget(
                host = parsed.host,
                port = port,
                path = fullPath,
                useTls = useTls,
                expectedBytes = bytesFromQuery ?: SPEED_TEST_1MB_BYTES,
                exactBytesRequired = bytesFromQuery != null
            )
        }

        fun runDirectSocks5SpeedProbeUrl(
            socksPort: Int,
            speedTestUrl: String = VpnConfig.DEFAULT_SB_SPEED_TEST_URL,
            timeoutMs: Int = 25_000,
            onProgress: ((SpeedProbeProgress) -> Unit)? = null
        ): Result<SpeedProbeResult> {
            val target = parseSpeedProbeUrl(speedTestUrl)
            return runDirectSocks5SpeedProbe(
                socksPort = socksPort,
                bytesToDownload = target.expectedBytes,
                timeoutMs = timeoutMs,
                host = target.host,
                port = target.port,
                path = target.path,
                useTls = target.useTls,
                exactBytesRequired = target.exactBytesRequired,
                onProgress = onProgress
            )
        }

        /**
         * Lightweight HTTP(S) latency probe through the local SOCKS5 listener on 127.0.0.1:[socksPort]
         * using [testUrl] (from Core & Engine), closing as soon as the HTTP status line is verified.
         */
        fun runDirectSocks5UrlLatencyProbe(
            socksPort: Int,
            testUrl: String = VpnConfig.DEFAULT_SB_SPEED_TEST_URL,
            timeoutMs: Int = 15_000
        ): Result<Long> {
            val target = parseSpeedProbeUrl(testUrl)
            var rawSocket: Socket? = null
            var sslSocket: Socket? = null
            val startNs = System.nanoTime()
            return try {
                rawSocket = Socket()
                rawSocket.tcpNoDelay = true
                rawSocket.soTimeout = timeoutMs
                rawSocket.connect(VpnConfig.loopbackSocketAddress(socksPort), timeoutMs)

                val outStream = rawSocket.getOutputStream()
                val inStream = rawSocket.getInputStream()

                outStream.write(byteArrayOf(0x05, 0x01, 0x00))
                outStream.flush()

                val greeting = ByteArray(2)
                readExactBytes(inStream, greeting)
                if (greeting[0] != 0x05.toByte() || greeting[1] != 0x00.toByte()) {
                    return Result.failure(IllegalStateException("SOCKS5 greeting rejected (${greeting[0]}, ${greeting[1]})"))
                }

                val hostBytes = target.host.toByteArray(Charsets.US_ASCII)
                val connectReq = ByteArray(4 + 1 + hostBytes.size + 2)
                connectReq[0] = 0x05
                connectReq[1] = 0x01
                connectReq[2] = 0x00
                connectReq[3] = 0x03
                connectReq[4] = hostBytes.size.toByte()
                System.arraycopy(hostBytes, 0, connectReq, 5, hostBytes.size)
                connectReq[5 + hostBytes.size] = (target.port shr 8).toByte()
                connectReq[6 + hostBytes.size] = (target.port and 0xFF).toByte()
                outStream.write(connectReq)
                outStream.flush()

                val replyHeader = ByteArray(4)
                readExactBytes(inStream, replyHeader)
                if (replyHeader[0] != 0x05.toByte() || replyHeader[1] != 0x00.toByte()) {
                    return Result.failure(
                        IllegalStateException("SOCKS5 CONNECT failed (rep=0x%02X)".format(replyHeader[1].toInt() and 0xFF))
                    )
                }
                when (replyHeader[3].toInt() and 0xFF) {
                    0x01 -> skipExactBytes(inStream, 6)
                    0x03 -> {
                        val len = inStream.read()
                        if (len < 0) return Result.failure(EOFException("Premature EOF reading SOCKS5 domain"))
                        skipExactBytes(inStream, len + 2)
                    }
                    0x04 -> skipExactBytes(inStream, 18)
                    else -> return Result.failure(IllegalStateException("Unknown SOCKS5 ATYP: ${replyHeader[3]}"))
                }

                val httpOut: java.io.OutputStream
                val httpIn: InputStream
                if (target.useTls) {
                    val sslFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
                    sslSocket = (sslFactory.createSocket(rawSocket, target.host, target.port, true) as SSLSocket).apply {
                        tcpNoDelay = true
                        soTimeout = timeoutMs
                        startHandshake()
                    }
                    httpOut = sslSocket.getOutputStream()
                    httpIn = sslSocket.getInputStream()
                } else {
                    httpOut = outStream
                    httpIn = inStream
                }
                val req = buildNoCacheSpeedProbeRequest(host = target.host, path = target.path)
                httpOut.write(req.toByteArray(Charsets.US_ASCII))
                httpOut.flush()

                val statusLine = readHttpLine(httpIn)
                    ?: return Result.failure(IllegalStateException("Empty HTTP response from ${target.host}"))
                val statusCode = statusLine.split(" ", limit = 3).getOrNull(1)?.toIntOrNull() ?: 0
                if (statusCode !in 200..399) {
                    return Result.failure(IllegalStateException("Test URL returned HTTP $statusCode: $statusLine"))
                }
                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                Result.success(latencyMs)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                runCatching { sslSocket?.close() }
                runCatching { rawSocket?.close() }
            }
        }

        /**
         * Downloads [bytesToDownload] bytes from [host]:[port][path] directly through
         * the local SOCKS5 listener on 127.0.0.1:[socksPort] to isolate sing-box vs HEV TUN stalls.
         */
        fun runDirectSocks5SpeedProbe(
            socksPort: Int,
            bytesToDownload: Int = SPEED_PROBE_BYTES,
            timeoutMs: Int = 20_000,
            host: String = SPEED_PROBE_HOST,
            port: Int = SPEED_PROBE_PORT,
            path: String = "/__down?bytes=$bytesToDownload",
            useTls: Boolean = true,
            exactBytesRequired: Boolean = true,
            onProgress: ((SpeedProbeProgress) -> Unit)? = null
        ): Result<SpeedProbeResult> {
            var rawSocket: Socket? = null
            var sslSocket: Socket? = null
            var bodyBytesRead = 0
            var expectedTotalBytes = bytesToDownload.toLong().coerceAtLeast(1L)
            var startNs = System.nanoTime()
            return try {
                rawSocket = Socket()
                rawSocket.tcpNoDelay = true
                rawSocket.soTimeout = timeoutMs
                rawSocket.connect(VpnConfig.loopbackSocketAddress(socksPort), timeoutMs)

                val outStream = rawSocket.getOutputStream()
                val inStream = rawSocket.getInputStream()

                // 1. SOCKS5 Greeting (VER=5, NMETHODS=1, NO_AUTH=0x00)
                outStream.write(byteArrayOf(0x05, 0x01, 0x00))
                outStream.flush()

                val greeting = ByteArray(2)
                readExactBytes(inStream, greeting)
                if (greeting[0] != 0x05.toByte() || greeting[1] != 0x00.toByte()) {
                    return Result.failure(IllegalStateException("SOCKS5 greeting rejected (${greeting[0]}, ${greeting[1]})"))
                }

                // 2. SOCKS5 CONNECT to host:port (ATYP=0x03 domain)
                val hostBytes = host.toByteArray(Charsets.US_ASCII)
                val connectReq = ByteArray(4 + 1 + hostBytes.size + 2)
                connectReq[0] = 0x05
                connectReq[1] = 0x01
                connectReq[2] = 0x00
                connectReq[3] = 0x03
                connectReq[4] = hostBytes.size.toByte()
                System.arraycopy(hostBytes, 0, connectReq, 5, hostBytes.size)
                connectReq[5 + hostBytes.size] = (port shr 8).toByte()
                connectReq[6 + hostBytes.size] = (port and 0xFF).toByte()
                outStream.write(connectReq)
                outStream.flush()

                val replyHeader = ByteArray(4)
                readExactBytes(inStream, replyHeader)
                if (replyHeader[0] != 0x05.toByte() || replyHeader[1] != 0x00.toByte()) {
                    return Result.failure(
                        IllegalStateException("SOCKS5 CONNECT failed (rep=0x%02X)".format(replyHeader[1].toInt() and 0xFF))
                    )
                }
                when (replyHeader[3].toInt() and 0xFF) {
                    0x01 -> skipExactBytes(inStream, 6)
                    0x03 -> {
                        val len = inStream.read()
                        if (len < 0) return Result.failure(EOFException("Premature EOF reading SOCKS5 domain"))
                        skipExactBytes(inStream, len + 2)
                    }
                    0x04 -> skipExactBytes(inStream, 18)
                    else -> return Result.failure(IllegalStateException("Unknown SOCKS5 ATYP: ${replyHeader[3]}"))
                }

                // 3. Optional TLS upgrade + HTTP/1.1 GET
                val httpOut: java.io.OutputStream
                val httpIn: InputStream
                if (useTls) {
                    val sslFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
                    sslSocket = (sslFactory.createSocket(rawSocket, host, port, true) as SSLSocket).apply {
                        tcpNoDelay = true
                        soTimeout = timeoutMs
                        startHandshake()
                    }
                    httpOut = sslSocket.getOutputStream()
                    httpIn = sslSocket.getInputStream()
                } else {
                    httpOut = outStream
                    httpIn = inStream
                }
                val req = buildNoCacheSpeedProbeRequest(host = host, path = path)
                httpOut.write(req.toByteArray(Charsets.US_ASCII))
                httpOut.flush()

                // Parse HTTP status and headers byte-by-byte so buffered reads don't eat body bytes
                val statusLine = readHttpLine(httpIn)
                    ?: return Result.failure(EOFException("Empty HTTP response from speed probe"))
                val statusCode = statusLine.split(" ", limit = 3).getOrNull(1)?.toIntOrNull() ?: 0
                if (statusCode !in 200..299) {
                    return Result.failure(IllegalStateException("HTTP $statusCode: $statusLine"))
                }
                var headerContentLength: Long? = null
                while (true) {
                    val hdr = readHttpLine(httpIn) ?: break
                    if (hdr.isEmpty()) break
                    if (hdr.startsWith("content-length:", ignoreCase = true)) {
                        headerContentLength = hdr.substringAfter(":").trim().toLongOrNull()?.takeIf { it > 0L }
                    }
                }
                if (headerContentLength != null) {
                    expectedTotalBytes = headerContentLength
                }

                startNs = System.nanoTime()
                var lastEmitNs = 0L
                val buf = ByteArray(SPEED_PROBE_BUFFER_BYTES)
                val targetBytes = headerContentLength?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: bytesToDownload
                while (!exactBytesRequired || bodyBytesRead < targetBytes) {
                    val n = httpIn.read(buf)
                    if (n < 0) break
                    bodyBytesRead += n
                    val nowNs = System.nanoTime()
                    if (onProgress != null && (nowNs - lastEmitNs >= 60_000_000L || bodyBytesRead >= expectedTotalBytes)) {
                        lastEmitNs = nowNs
                        val elapsedMsSoFar = ((nowNs - startNs) / 1_000_000L).coerceAtLeast(1L)
                        val kbPerSecSoFar = (bodyBytesRead.toLong() * 1000L) / (elapsedMsSoFar * 1024L)
                        val pct = ((bodyBytesRead.toLong() * 100L) / expectedTotalBytes.coerceAtLeast(1L))
                            .toInt()
                            .coerceIn(0, 100)
                        onProgress(
                            SpeedProbeProgress(
                                bytesRead = bodyBytesRead.toLong(),
                                totalBytes = expectedTotalBytes,
                                percent = pct,
                                kbPerSec = kbPerSecSoFar
                            )
                        )
                    }
                }
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                if ((exactBytesRequired && bodyBytesRead < targetBytes) || (!exactBytesRequired && bodyBytesRead == 0)) {
                    val partialKbPerSec = (bodyBytesRead.toLong() * 1000L) / (elapsedMs * 1024L)
                    val pct = ((bodyBytesRead.toLong() * 100L) / expectedTotalBytes.coerceAtLeast(1L))
                        .toInt()
                        .coerceIn(0, 99)
                    return Result.failure(
                        SpeedProbeStalledException(
                            message = "Incomplete download: ${bodyBytesRead}B of ${expectedTotalBytes}B after ${elapsedMs}ms",
                            bytesDownloaded = bodyBytesRead,
                            totalBytes = expectedTotalBytes,
                            percentReached = pct,
                            partialKbPerSec = partialKbPerSec
                        )
                    )
                }
                val kbPerSec = (bodyBytesRead.toLong() * 1000L) / (elapsedMs * 1024L)
                onProgress?.invoke(
                    SpeedProbeProgress(
                        bytesRead = bodyBytesRead.toLong(),
                        totalBytes = expectedTotalBytes.coerceAtLeast(bodyBytesRead.toLong()),
                        percent = 100,
                        kbPerSec = kbPerSec
                    )
                )
                Result.success(
                    SpeedProbeResult(
                        bytesDownloaded = bodyBytesRead,
                        elapsedMs = elapsedMs,
                        kbPerSec = kbPerSec
                    )
                )
            } catch (e: Exception) {
                if (bodyBytesRead > 0) {
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    val partialKbPerSec = (bodyBytesRead.toLong() * 1000L) / (elapsedMs * 1024L)
                    val pct = ((bodyBytesRead.toLong() * 100L) / expectedTotalBytes.coerceAtLeast(1L))
                        .toInt()
                        .coerceIn(0, 99)
                    Result.failure(
                        SpeedProbeStalledException(
                            message = "${e.message ?: e.javaClass.simpleName} (stalled at ${bodyBytesRead / 1024}KB / ${pct}%)",
                            bytesDownloaded = bodyBytesRead,
                            totalBytes = expectedTotalBytes,
                            percentReached = pct,
                            partialKbPerSec = partialKbPerSec,
                            cause = e
                        )
                    )
                } else {
                    Result.failure(IllegalStateException(e.message ?: e.javaClass.simpleName, e))
                }
            } finally {
                runCatching { sslSocket?.close() }
                runCatching { rawSocket?.close() }
            }
        }

        /**
         * Time- and byte-capped SOCKS5 download probe for the parallel config tester.
         * Stops cleanly as soon as [maxBytes] is downloaded or [timeoutMs] elapses;
         * any positive byte count is returned as success with its measured throughput.
         */
        fun runDirectSocks5SpeedProbeCapped(
            socksPort: Int,
            speedTestUrl: String = VpnConfig.DEFAULT_SB_SPEED_TEST_URL,
            timeoutMs: Int = 5_000,
            maxBytes: Int = 3 * 1024 * 1024
        ): Result<SpeedProbeResult> {
            val target = parseSpeedProbeUrl(speedTestUrl)
            val safeMaxBytes = maxBytes.coerceAtLeast(1)
            val safeTimeoutMs = timeoutMs.coerceAtLeast(500)
            val cappedPath = if (target.path.contains("__down") && target.path.contains("bytes=")) {
                target.path.replace(Regex("bytes=\\d+"), "bytes=$safeMaxBytes")
            } else {
                target.path
            }
            val result = runDirectSocks5SpeedProbe(
                socksPort = socksPort,
                bytesToDownload = safeMaxBytes,
                timeoutMs = safeTimeoutMs,
                host = target.host,
                port = target.port,
                path = cappedPath,
                useTls = target.useTls,
                exactBytesRequired = false
            )
            if (result.isSuccess) {
                return result
            }
            val stalled = result.exceptionOrNull() as? SpeedProbeStalledException
            if (stalled != null && stalled.bytesDownloaded > 0) {
                val kbPerSec = stalled.partialKbPerSec.coerceAtLeast(0L)
                val approxElapsed = if (kbPerSec > 0L) {
                    (stalled.bytesDownloaded.toLong() * 1000L) / (kbPerSec * 1024L)
                } else {
                    safeTimeoutMs.toLong()
                }
                return Result.success(
                    SpeedProbeResult(
                        bytesDownloaded = stalled.bytesDownloaded,
                        elapsedMs = approxElapsed.coerceAtLeast(1L),
                        kbPerSec = kbPerSec
                    )
                )
            }
            return result
        }

        private fun readExactBytes(inStream: InputStream, buffer: ByteArray) {
            var offset = 0
            while (offset < buffer.size) {
                val read = inStream.read(buffer, offset, buffer.size - offset)
                if (read < 0) {
                    throw EOFException("Premature EOF (expected ${buffer.size}B, got ${offset}B)")
                }
                offset += read
            }
        }

        private fun skipExactBytes(inStream: InputStream, count: Int) {
            var remaining = count
            while (remaining > 0) {
                val skipped = inStream.skip(remaining.toLong())
                if (skipped <= 0) {
                    if (inStream.read() < 0) throw EOFException("Premature EOF skipping SOCKS5 bytes")
                    remaining--
                } else {
                    remaining -= skipped.toInt()
                }
            }
        }

        private fun readHttpLine(inStream: InputStream): String? {
            val sb = StringBuilder()
            var prev = -1
            while (true) {
                val b = inStream.read()
                if (b < 0) return if (sb.isEmpty()) null else sb.toString()
                if (b == '\n'.code) {
                    if (prev == '\r'.code && sb.isNotEmpty()) {
                        sb.setLength(sb.length - 1)
                    }
                    return sb.toString()
                }
                sb.append(b.toChar())
                prev = b
            }
        }
    }
}

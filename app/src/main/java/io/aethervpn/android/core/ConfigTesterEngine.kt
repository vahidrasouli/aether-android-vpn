package io.aethervpn.android.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlin.math.ln

enum class TesterStage {
    IDLE,
    STARTING_CORE,
    LIVENESS,
    SPEED,
    DONE,
    CANCELLED
}

data class TesterOptions(
    val maxWorkers: Int = DEFAULT_MAX_WORKERS,
    val gcPercent: Int = DEFAULT_GC_PERCENT,
    val pingTimeoutMs: Long = DEFAULT_PING_TIMEOUT_MS,
    val speedTopK: Int = DEFAULT_SPEED_TOP_K,
    val speedTimeoutMs: Long = DEFAULT_SPEED_TIMEOUT_MS,
    val speedMaxBytes: Long = DEFAULT_SPEED_MAX_BYTES,
    val speedSamples: Int = DEFAULT_SPEED_SAMPLES,
    val grpcTimeoutSec: Int = DEFAULT_GRPC_TIMEOUT_SEC,
    val testUrl: String = VpnConfig.DEFAULT_SB_SPEED_TEST_URL,
    val speedTestUrl: String = VpnConfig.DEFAULT_SB_SPEED_TEST_URL,
    val logLevel: String = "warning",
    val dpiTuning: DpiEvasionTuningParams = DpiEvasionTuningParams.DEFAULT
) {
    companion object {
        const val MIN_WORKERS = 1
        const val MAX_WORKERS = 16
        const val HARD_WORKER_CAP = MAX_WORKERS
        const val DEFAULT_MAX_WORKERS = 8
        const val DEFAULT_GC_PERCENT = 100
        val GC_PERCENT_OPTIONS = listOf(50, 100, 150, 200)
        const val DEFAULT_PING_TIMEOUT_MS = 6_000L
        const val DEFAULT_SPEED_TOP_K = 10
        const val DEFAULT_SPEED_TIMEOUT_MS = 5_000L
        const val DEFAULT_SPEED_MAX_BYTES = 3L * 1024L * 1024L // 3 MB
        const val DEFAULT_SPEED_SAMPLES = 3
        const val DEFAULT_GRPC_TIMEOUT_SEC = 4
        const val LIVENESS_ESTIMATED_BYTES_PER_CONFIG = 8L * 1024L // ~8 KB TLS+HTTP probe
    }
}

data class TesterConfigItem(
    val profileId: String,
    val name: String,
    val protocol: String,
    val rawUriOrJson: String,
    val dedupeKey: String,
    val dpiEvasion: DialDesyncConfig? = null
)

data class TesterDedupeResult(
    val uniqueItems: List<TesterConfigItem>,
    val duplicatesRemoved: Int
)

data class TesterEstimate(
    val totalConfigs: Int,
    val uniqueConfigs: Int,
    val duplicatesRemoved: Int,
    val workers: Int,
    val stage2Candidates: Int,
    val estimatedTypicalBytes: Long,
    val estimatedMaxBytes: Long
) {
    fun formatLabel(): String {
        val typ = formatBytes(estimatedTypicalBytes)
        val max = formatBytes(estimatedMaxBytes)
        return "Est. data: ~$typ typical (up to $max max)"
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            val b = bytes.coerceAtLeast(0L)
            return when {
                b >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
                b >= 1024L -> String.format(Locale.US, "%.0f KB", b / 1024.0)
                else -> "$b B"
            }
        }
    }
}

data class TesterResult(
    val profileId: String,
    val name: String,
    val protocol: String,
    val outboundTag: String,
    val alive: Boolean,
    val latencyMs: Long? = null,
    val livenessError: String? = null,
    val speedSamplesKbps: List<Long> = emptyList(),
    val medianSpeedKbps: Long? = null,
    val bytesDownloaded: Long = 0L,
    val stabilityRatio: Double = 0.0,
    val compositeScore: Double = 0.0,
    val rank: Int = 0,
    val dpiLabel: String? = null
)

data class TesterProgress(
    val stage: TesterStage,
    val completed: Int,
    val total: Int,
    val aliveCount: Int,
    val speedCompleted: Int,
    val speedTotal: Int,
    val bytesUsed: Long,
    val activeWorkers: Int,
    val elapsedMs: Long,
    val currentResults: List<TesterResult> = emptyList()
)

data class TesterRunOutcome(
    val cancelled: Boolean,
    val results: List<TesterResult>,
    val totalInput: Int,
    val uniqueTested: Int,
    val duplicatesRemoved: Int,
    val bytesUsed: Long,
    val elapsedMs: Long,
    val error: String? = null
) {
    val best: TesterResult? get() = results.firstOrNull { it.alive }
}

/**
 * Abstraction over Xray's gRPC HandlerService & RoutingService API calls so unit tests
 * can verify tag lifecycle, timeouts, isolation, and leak-free cleanup without spawning Xray.
 */
interface XrayApiClient {
    suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit>
    suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit>
    suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit>
    suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit>
}

interface TesterProbeDriver {
    suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long>
    suspend fun probeSpeed(
        socksPort: Int,
        speedTestUrl: String,
        timeoutMs: Long,
        maxBytes: Long
    ): Result<SpeedProbeResult>
}

interface TesterHostLifecycle {
    suspend fun startHost(
        apiPort: Int,
        workerPorts: List<Int>,
        logLevel: String,
        gcPercent: Int = ConfigTesterEngine.DEFAULT_GC_PERCENT
    ): Result<Unit>
    fun stopHost()
}

/**
 * Scoped GC controller applied ONLY during a tester run and restored on finish/cancel/error.
 *
 * NOTE: Go's in-process `runtime/debug.SetGCPercent` is NOT directly reachable from Kotlin
 * because `libxray.so` runs as a separate subprocess (pinned for APK bsdiff determinism).
 * [TesterSubprocessGcController] applies `GOGC=<percent>` exclusively on the ephemeral tester
 * subprocess environment so live VPN and app startup are never affected.
 */
interface GcScopeController {
    val activeGcPercent: Int
    val previousGcPercent: Int?
    fun applyForTesterRun(gcPercent: Int)
    fun restorePrevious()
}

class TesterSubprocessGcController(
    private val defaultGcPercent: Int = ConfigTesterEngine.DEFAULT_GC_PERCENT
) : GcScopeController {
    @Volatile
    override var activeGcPercent: Int = ConfigTesterEngine.normalizeGcPercent(defaultGcPercent)
        private set

    @Volatile
    override var previousGcPercent: Int? = null
        private set

    override fun applyForTesterRun(gcPercent: Int) {
        val prev = activeGcPercent
        previousGcPercent = prev
        activeGcPercent = ConfigTesterEngine.normalizeGcPercent(gcPercent)
    }

    override fun restorePrevious() {
        val prev = previousGcPercent ?: ConfigTesterEngine.normalizeGcPercent(defaultGcPercent)
        activeGcPercent = prev
        previousGcPercent = null
    }
}

/**
 * Calls Xray's built-in `api` subcommand (`ado`, `rmo`, `adrules`, `rmrules`) over gRPC
 * on loopback with strict `-t <timeoutSec>` and coroutine cancellation cleanup.
 * Zero extra dependencies and zero changes to `libxray.so`.
 */
class CliXrayApiClient(
    private val xrayBinary: File,
    private val workDir: File
) : XrayApiClient {

    override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
        val wrapper = JSONObject().put("outbounds", JSONArray().put(JSONObject(outboundJson)))
        return runApiJsonCommand("ado", apiPort, wrapper.toString(), timeoutSec)
    }

    override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
        return runApiCommand(listOf("rmo", "-s", "127.0.0.1:$apiPort", "-t", "$timeoutSec", outboundTag), timeoutSec)
    }

    override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit> {
        val wrapper = JSONObject().put("routing", JSONObject().put("rules", JSONArray().put(JSONObject(ruleJson))))
        return runApiJsonCommand("adrules", apiPort, wrapper.toString(), timeoutSec)
    }

    override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit> {
        return runApiCommand(listOf("rmrules", "-s", "127.0.0.1:$apiPort", "-t", "$timeoutSec", ruleTag), timeoutSec)
    }

    private suspend fun runApiJsonCommand(
        subcommand: String,
        apiPort: Int,
        jsonPayload: String,
        timeoutSec: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        workDir.mkdirs()
        val tmpFile = File.createTempFile("xray-api-$subcommand-", ".json", workDir)
        try {
            tmpFile.writeText(jsonPayload, Charsets.UTF_8)
            runApiCommand(
                listOf(subcommand, "-s", "127.0.0.1:$apiPort", "-t", "$timeoutSec", tmpFile.absolutePath),
                timeoutSec
            )
        } finally {
            runCatching { tmpFile.delete() }
        }
    }

    private suspend fun runApiCommand(args: List<String>, timeoutSec: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            var proc: Process? = null
            val cancelHandle = coroutineContext[Job]?.invokeOnCompletion {
                runCatching { proc?.destroyForcibly() }
            }
            try {
                val cmd = ArrayList<String>(args.size + 2).apply {
                    add(xrayBinary.absolutePath)
                    add("api")
                    addAll(args)
                }
                proc = ProcessBuilder(cmd)
                    .directory(workDir)
                    .redirectErrorStream(true)
                    .start()
                val finished = proc.waitFor((timeoutSec.coerceAtLeast(1) + 2).toLong(), TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    return@withContext Result.failure(IllegalStateException("Xray API timeout (${timeoutSec}s): ${args.firstOrNull()}"))
                }
                val output = proc.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
                if (proc.exitValue() != 0) {
                    return@withContext Result.failure(
                        IllegalStateException("Xray API ${args.firstOrNull()} failed (${proc.exitValue()}): ${output.take(240)}")
                    )
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                runCatching { proc?.destroyForcibly() }
                throw e
            } catch (e: Exception) {
                runCatching { proc?.destroyForcibly() }
                Result.failure(e)
            } finally {
                cancelHandle?.dispose()
            }
        }
}

class DefaultTesterProbeDriver : TesterProbeDriver {
    override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> =
        withContext(Dispatchers.IO) {
            val res = SingBoxEngineManager.runDirectSocks5UrlLatencyProbe(
                socksPort = socksPort,
                testUrl = testUrl,
                timeoutMs = timeoutMs.coerceIn(500L, 30_000L).toInt()
            )
            res.mapCatching { ms ->
                require(ms > 0L) { "Invalid non-positive latency: $ms" }
                ms
            }
        }

    override suspend fun probeSpeed(
        socksPort: Int,
        speedTestUrl: String,
        timeoutMs: Long,
        maxBytes: Long
    ): Result<SpeedProbeResult> = withContext(Dispatchers.IO) {
        SingBoxEngineManager.runDirectSocks5SpeedProbeCapped(
            socksPort = socksPort,
            speedTestUrl = speedTestUrl,
            timeoutMs = timeoutMs.coerceIn(500L, 15_000L).toInt(),
            maxBytes = maxBytes.coerceIn(64L * 1024L, 10L * 1024L * 1024L).toInt()
        )
    }
}

class ProcessTesterHostLifecycle(
    private val xrayBinary: File,
    private val workDir: File
) : TesterHostLifecycle {
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var process: Process? = null
    private var logJob: Job? = null
    private var configFile: File? = null

    override suspend fun startHost(
        apiPort: Int,
        workerPorts: List<Int>,
        logLevel: String,
        gcPercent: Int
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            stopHost()
            workDir.mkdirs()
            val normalizedGc = ConfigTesterEngine.normalizeGcPercent(gcPercent)
            val hostJson = ConfigTesterEngine.buildTesterHostConfigJson(apiPort, workerPorts, logLevel)
            val cfg = File(workDir, "tester-host-$apiPort.json")
            cfg.writeText(hostJson, Charsets.UTF_8)
            configFile = cfg

            val pb = ProcessBuilder(xrayBinary.absolutePath, "run", "-c", cfg.absolutePath)
                .directory(workDir)
                .redirectErrorStream(true)
            pb.environment().apply {
                remove(DialDesyncConfig.ENV_VAR)
                remove(XrayConfigBuilder.DPI_EVASION_ENV_VAR)
                put("GOMEMLIMIT", "48MiB")
                // Ephemeral tester-only GOGC (debug.SetGCPercent is not exposed by libxray.so).
                put("GOGC", normalizedGc.toString())
                put(SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR, SingBoxEngineManager.normalizeDpiLogLevel(logLevel))
            }

            val proc = runCatching { pb.start() }.getOrElse { err ->
                stopHost()
                return@withContext Result.failure(err)
            }
            process = proc
            logJob = logScope.launch {
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                        var line = reader.readLine()
                        while (isActive && line != null) {
                            val cleaned = SingBoxEngineManager.cleanXrayLogLine(line, socksReady = true)
                            if (cleaned.isNotEmpty() && cleaned.contains("dpievasion", ignoreCase = true)) {
                                DiagnosticsLog.record("Xray", "[Tester] $cleaned")
                            }
                            line = reader.readLine()
                        }
                    }
                }
            }

            val deadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < deadline) {
                if (!proc.isAlive) {
                    val code = runCatching { proc.exitValue() }.getOrDefault(-1)
                    stopHost()
                    return@withContext Result.failure(IllegalStateException("Tester Xray exited early (code $code)"))
                }
                val allWorkersReady = workerPorts.all { SingBoxEngineManager.isSocks5Ready(it) }
                if (allWorkersReady) {
                    return@withContext Result.success(Unit)
                }
                delay(60L)
            }
            stopHost()
            Result.failure(IllegalStateException("Timed out waiting for tester Xray listeners"))
        }

    override fun stopHost() {
        val p = process
        process = null
        logJob?.cancel()
        logJob = null
        if (p != null) {
            runCatching {
                p.destroy()
                if (!p.waitFor(250, TimeUnit.MILLISECONDS)) {
                    p.destroyForcibly()
                }
            }
        }
        val f = configFile
        configFile = null
        runCatching { f?.delete() }
    }
}

/**
 * Pure, testable helpers for the Phase 1 in-app parallel config tester.
 */
object ConfigTesterEngine {
    const val API_INBOUND_TAG = "api-in"
    const val API_OUTBOUND_TAG = "api"
    const val DIRECT_OUTBOUND_TAG = "direct"
    const val BLOCK_OUTBOUND_TAG = "block"
    const val MIN_WORKERS = TesterOptions.MIN_WORKERS
    const val MAX_WORKERS = TesterOptions.MAX_WORKERS
    const val DEFAULT_WORKERS = TesterOptions.DEFAULT_MAX_WORKERS
    const val DEFAULT_GC_PERCENT = TesterOptions.DEFAULT_GC_PERCENT
    val GC_PERCENT_OPTIONS = TesterOptions.GC_PERCENT_OPTIONS

    fun clampTesterWorkers(workers: Int): Int =
        workers.coerceIn(MIN_WORKERS, MAX_WORKERS)

    fun normalizeGcPercent(raw: Int): Int =
        if (raw in GC_PERCENT_OPTIONS) raw else DEFAULT_GC_PERCENT

    fun workerInboundTag(workerIndex: Int): String = "tester-in-w$workerIndex"
    fun workerRuleTag(workerIndex: Int): String = "tester-rule-w$workerIndex"
    fun uniqueOutboundTag(runId: String, workerIndex: Int, seq: Int): String =
        "t-${runId.take(8)}-w$workerIndex-$seq"

    /**
     * Resolves user-selected worker count clamped to [MIN_WORKERS]..[MAX_WORKERS] (1..16)
     * and bounded by [configCount].
     */
    fun computeAdaptiveWorkers(
        requested: Int,
        configCount: Int,
        availableProcessors: Int = Runtime.getRuntime().availableProcessors()
    ): Int {
        if (configCount <= 0) return 0
        return clampTesterWorkers(requested)
            .coerceAtMost(configCount)
    }

    /**
     * Deduplicates configs by canonicalized raw config (trimmed, fragment `#name` ignored for URIs)
     * plus effective DPI evasion spec, so identical servers with different DPI configs are both tested.
     */
    fun dedupeConfigs(
        profiles: List<SingBoxProfile>,
        storeState: SingBoxProfileStoreState
    ): TesterDedupeResult {
        val seen = HashSet<String>(profiles.size)
        val unique = ArrayList<TesterConfigItem>(profiles.size)
        var duplicates = 0
        for (p in profiles) {
            if (!XrayConfigBuilder.isXrayCompatible(p.rawUriOrJson)) {
                continue
            }
            val effectiveDpi = SingBoxProfileRepository.resolveEffectiveDialDesync(storeState, p)
                .takeIf { it.isActive }
            val key = buildDedupeKey(p.rawUriOrJson, effectiveDpi)
            if (seen.add(key)) {
                unique.add(
                    TesterConfigItem(
                        profileId = p.id,
                        name = p.name,
                        protocol = p.protocol,
                        rawUriOrJson = p.rawUriOrJson,
                        dedupeKey = key,
                        dpiEvasion = effectiveDpi
                    )
                )
            } else {
                duplicates++
            }
        }
        return TesterDedupeResult(uniqueItems = unique, duplicatesRemoved = duplicates)
    }

    fun buildDedupeKey(rawUriOrJson: String, dpiEvasion: DialDesyncConfig?): String {
        val trimmed = rawUriOrJson.trim()
        val canonical = if (trimmed.startsWith("{")) {
            trimmed.replace(Regex("\\s+"), " ")
        } else {
            // Strip #remark so duplicate URIs with different display names dedupe cleanly.
            trimmed.substringBefore('#').trim()
        }
        val dpiKey = dpiEvasion?.takeIf { it.isActive }?.toDpiEvasionSpec().orEmpty()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$canonical|$dpiKey".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun estimateDataUsage(
        totalConfigs: Int,
        uniqueConfigs: Int,
        options: TesterOptions = TesterOptions()
    ): TesterEstimate {
        val workers = computeAdaptiveWorkers(options.maxWorkers, uniqueConfigs)
        val stage2Count = uniqueConfigs.coerceAtMost(options.speedTopK)
        val livenessBytes = uniqueConfigs.toLong() * TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG
        val maxPerStage2 = options.speedMaxBytes * options.speedSamples.toLong()
        val estimatedMax = livenessBytes + stage2Count.toLong() * maxPerStage2
        // Typical phone test finishes ~40% of cap (time cap or early fast completion).
        val estimatedTypical = livenessBytes + (stage2Count.toLong() * maxPerStage2 * 4L) / 10L
        return TesterEstimate(
            totalConfigs = totalConfigs,
            uniqueConfigs = uniqueConfigs,
            duplicatesRemoved = (totalConfigs - uniqueConfigs).coerceAtLeast(0),
            workers = workers,
            stage2Candidates = stage2Count,
            estimatedTypicalBytes = estimatedTypical,
            estimatedMaxBytes = estimatedMax
        )
    }

    fun median(samples: List<Long>): Long? {
        if (samples.isEmpty()) return null
        val sorted = samples.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2L
        }
    }

    /**
     * Composite score (0..100): speed (45%) + latency (35%) + stability (20%).
     * Deliberately prevents a noisy, high-latency server from beating a fast, low-latency, stable one.
     */
    fun computeCompositeScore(
        medianSpeedKbps: Long?,
        latencyMs: Long?,
        stabilityRatio: Double
    ): Double {
        if (latencyMs == null || latencyMs <= 0L) return 0.0
        val clampedStability = stabilityRatio.coerceIn(0.0, 1.0)
        // Latency score: 100ms -> ~50, 50ms -> ~66, 200ms -> ~33, 500ms -> ~16, 1500ms -> ~6
        val latencyScore = (1000.0 / (latencyMs.toDouble() + 100.0)).coerceIn(0.0, 10.0) * 10.0
        // Log-scaled speed score: 128 KB/s -> ~40, 512 KB/s -> ~56, 2 MB/s -> ~72, 10 MB/s -> ~92
        val speedScore = if (medianSpeedKbps != null && medianSpeedKbps > 0L) {
            (ln(medianSpeedKbps.toDouble() + 1.0) / ln(16_384.0) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val stabilityScore = clampedStability * 100.0
        return if (medianSpeedKbps != null && medianSpeedKbps > 0L) {
            (speedScore * 0.45 + latencyScore * 0.35 + stabilityScore * 0.20).coerceIn(0.0, 100.0)
        } else {
            // Stage 1 only (no speed samples yet): score on latency + stability.
            (latencyScore * 0.70 + stabilityScore * 0.30).coerceIn(0.0, 100.0)
        }
    }

    /**
     * Ranks alive configs by composite score desc -> latency asc -> median speed desc; dead last.
     */
    fun rankResults(results: List<TesterResult>): List<TesterResult> {
        val sorted = results.sortedWith(
            compareByDescending<TesterResult> { it.alive }
                .thenByDescending { if (it.alive) it.compositeScore else -1.0 }
                .thenBy { if (it.alive) (it.latencyMs ?: Long.MAX_VALUE) else Long.MAX_VALUE }
                .thenByDescending { if (it.alive) (it.medianSpeedKbps ?: -1L) else -1L }
        )
        return sorted.mapIndexed { idx, r -> r.copy(rank = idx + 1) }
    }

    /**
     * Builds the single Xray host config JSON with HandlerService/RoutingService API
     * and N worker SOCKS5 inbounds. No restart needed across all tested configs.
     */
    fun buildTesterHostConfigJson(
        apiPort: Int,
        workerPorts: List<Int>,
        logLevel: String = "warning"
    ): String {
        val inbounds = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("tag", API_INBOUND_TAG)
                    put("listen", "127.0.0.1")
                    put("port", apiPort)
                    put("protocol", "dokodemo-door")
                    put("settings", JSONObject().put("address", "127.0.0.1"))
                }
            )
            workerPorts.forEachIndexed { idx, port ->
                put(
                    JSONObject().apply {
                        put("tag", workerInboundTag(idx))
                        put("listen", "127.0.0.1")
                        put("port", port)
                        put("protocol", "socks")
                        put(
                            "settings",
                            JSONObject().apply {
                                put("auth", "noauth")
                                put("udp", false)
                            }
                        )
                    }
                )
            }
        }

        val outbounds = JSONArray().apply {
            put(JSONObject().put("tag", DIRECT_OUTBOUND_TAG).put("protocol", "freedom"))
            put(
                JSONObject().apply {
                    put("tag", BLOCK_OUTBOUND_TAG)
                    put("protocol", "freedom")
                    put(
                        "settings",
                        JSONObject().put(
                            "firewall",
                            JSONArray().put(JSONObject().put("action", "block"))
                        )
                    )
                }
            )
        }

        val rules = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("type", "field")
                    put("inboundTag", JSONArray().put(API_INBOUND_TAG))
                    put("outboundTag", API_OUTBOUND_TAG)
                }
            )
            // Loop-safe default: prevent worker traffic from falling into private/TUN subnets.
            put(
                JSONObject().apply {
                    put("type", "field")
                    put(
                        "ip",
                        JSONArray()
                            .put("198.18.0.0/15")
                            .put("172.19.0.0/24")
                            .put("fd00:ae7::/64")
                    )
                    put("outboundTag", BLOCK_OUTBOUND_TAG)
                }
            )
        }

        return JSONObject().apply {
            put("log", JSONObject().put("loglevel", normalizeLogLevel(logLevel)))
            put(
                "api",
                JSONObject().apply {
                    put("tag", API_OUTBOUND_TAG)
                    put("services", JSONArray().put("HandlerService").put("RoutingService"))
                }
            )
            put("inbounds", inbounds)
            put("outbounds", outbounds)
            put("routing", JSONObject().put("rules", rules))
        }.toString(2)
    }

    fun buildWorkerRouteRuleJson(ruleTag: String, inboundTag: String, outboundTag: String): String =
        JSONObject().apply {
            put("type", "field")
            put("ruleTag", ruleTag)
            put("inboundTag", JSONArray().put(inboundTag))
            put("outboundTag", outboundTag)
        }.toString()

    private fun normalizeLogLevel(raw: String): String = when (raw.trim().lowercase(Locale.US)) {
        "trace", "debug" -> "debug"
        "info" -> "info"
        "error", "fatal" -> "error"
        "none", "off" -> "none"
        else -> "warning"
    }

    fun allocateLoopbackPorts(count: Int): Result<List<Int>> = runCatching {
        val sockets = ArrayList<ServerSocket>(count)
        try {
            repeat(count) {
                sockets.add(ServerSocket(0, 1, VpnConfig.LOOPBACK_INET4))
            }
            sockets.map { it.localPort }
        } finally {
            sockets.forEach { runCatching { it.close() } }
        }
    }
}

/**
 * Orchestrates one shared Xray instance across N workers:
 * - Phase 1: parallel liveness (`pingTimeoutMs` = 6s), unique outbound tag per test
 * - Phase 2: top `speedTopK` (10) by latency, capped `5s` / `3MB` each, median of samples
 * - Full cancellation and guaranteed cleanup of all dynamic outbounds, rules, and the Xray process.
 */
class ConfigTesterRunner(
    private val hostLifecycle: TesterHostLifecycle,
    private val apiClient: XrayApiClient,
    private val probeDriver: TesterProbeDriver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val portAllocator: (Int) -> Result<List<Int>> = ConfigTesterEngine::allocateLoopbackPorts,
    private val gcController: GcScopeController = TesterSubprocessGcController()
) {
    suspend fun run(
        items: List<TesterConfigItem>,
        options: TesterOptions = TesterOptions(),
        duplicatesRemoved: Int = 0,
        onProgress: (TesterProgress) -> Unit = {}
    ): TesterRunOutcome {
        val startedAtMs = System.currentTimeMillis()
        if (items.isEmpty()) {
            return TesterRunOutcome(
                cancelled = false,
                results = emptyList(),
                totalInput = duplicatesRemoved,
                uniqueTested = 0,
                duplicatesRemoved = duplicatesRemoved,
                bytesUsed = 0L,
                elapsedMs = 0L
            )
        }

        val workerCount = ConfigTesterEngine.computeAdaptiveWorkers(options.maxWorkers, items.size)
        val ports = portAllocator(workerCount + 1).getOrElse { err ->
            return TesterRunOutcome(
                cancelled = false,
                results = emptyList(),
                totalInput = items.size + duplicatesRemoved,
                uniqueTested = 0,
                duplicatesRemoved = duplicatesRemoved,
                bytesUsed = 0L,
                elapsedMs = System.currentTimeMillis() - startedAtMs,
                error = "Failed to allocate local ports: ${err.message}"
            )
        }
        val apiPort = ports.first()
        val workerPorts = ports.drop(1)
        val runId = java.util.UUID.randomUUID().toString().replace("-", "").take(8)
        val seqGen = AtomicInteger(0)
        val bytesUsed = AtomicLong(0L)
        val resultsMap = ConcurrentHashMap<String, TesterResult>()

        onProgress(
            TesterProgress(
                stage = TesterStage.STARTING_CORE,
                completed = 0,
                total = items.size,
                aliveCount = 0,
                speedCompleted = 0,
                speedTotal = 0,
                bytesUsed = 0L,
                activeWorkers = workerCount,
                elapsedMs = 0L
            )
        )

        var cancelled = false
        val effectiveGc = ConfigTesterEngine.normalizeGcPercent(options.gcPercent)
        gcController.applyForTesterRun(effectiveGc)
        try {
            val startRes = hostLifecycle.startHost(apiPort, workerPorts, options.logLevel, effectiveGc)
            if (startRes.isFailure) {
                return TesterRunOutcome(
                    cancelled = false,
                    results = emptyList(),
                    totalInput = items.size + duplicatesRemoved,
                    uniqueTested = 0,
                    duplicatesRemoved = duplicatesRemoved,
                    bytesUsed = 0L,
                    elapsedMs = System.currentTimeMillis() - startedAtMs,
                    error = startRes.exceptionOrNull()?.message ?: "Failed to start tester Xray instance"
                )
            }

            // Phase 1: Parallel Liveness
            val completedLiveness = AtomicInteger(0)
            val aliveCount = AtomicInteger(0)
            val livenessChannel = Channel<TesterConfigItem>(Channel.UNLIMITED)
            items.forEach { livenessChannel.trySend(it) }
            livenessChannel.close()

            coroutineScope {
                (0 until workerCount).map { workerIdx ->
                    async(ioDispatcher) {
                        val inboundTag = ConfigTesterEngine.workerInboundTag(workerIdx)
                        val ruleTag = ConfigTesterEngine.workerRuleTag(workerIdx)
                        val socksPort = workerPorts[workerIdx]
                        for (item in livenessChannel) {
                            if (!isActive) break
                            val seq = seqGen.incrementAndGet()
                            val outboundTag = ConfigTesterEngine.uniqueOutboundTag(runId, workerIdx, seq)
                            val dpiLabel = item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel()

                            val result = testOneLiveness(
                                apiPort = apiPort,
                                inboundTag = inboundTag,
                                ruleTag = ruleTag,
                                socksPort = socksPort,
                                outboundTag = outboundTag,
                                item = item,
                                options = options
                            )
                            bytesUsed.addAndGet(TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG)
                            val finalRes = result.copy(dpiLabel = dpiLabel)
                            resultsMap[item.profileId] = finalRes
                            if (finalRes.alive) aliveCount.incrementAndGet()
                            val done = completedLiveness.incrementAndGet()
                            onProgress(
                                TesterProgress(
                                    stage = TesterStage.LIVENESS,
                                    completed = done,
                                    total = items.size,
                                    aliveCount = aliveCount.get(),
                                    speedCompleted = 0,
                                    speedTotal = 0,
                                    bytesUsed = bytesUsed.get(),
                                    activeWorkers = workerCount,
                                    elapsedMs = System.currentTimeMillis() - startedAtMs,
                                    currentResults = ConfigTesterEngine.rankResults(resultsMap.values.toList())
                                )
                            )
                        }
                    }
                }.awaitAll()
            }

            // Phase 2: Speed test ONLY top K alive configs by latency
            val topAlive = resultsMap.values
                .filter { it.alive && it.latencyMs != null && it.latencyMs > 0L }
                .sortedBy { it.latencyMs }
                .take(options.speedTopK.coerceAtLeast(0))
            val itemById = items.associateBy { it.profileId }

            if (topAlive.isNotEmpty() && coroutineContext.isActive) {
                val speedWorkers = workerCount.coerceAtMost(topAlive.size)
                val speedCompleted = AtomicInteger(0)
                val speedChannel = Channel<TesterResult>(Channel.UNLIMITED)
                topAlive.forEach { speedChannel.trySend(it) }
                speedChannel.close()

                coroutineScope {
                    (0 until speedWorkers).map { workerIdx ->
                        async(ioDispatcher) {
                            val inboundTag = ConfigTesterEngine.workerInboundTag(workerIdx)
                            val ruleTag = ConfigTesterEngine.workerRuleTag(workerIdx)
                            val socksPort = workerPorts[workerIdx]
                            for (candidate in speedChannel) {
                                if (!isActive) break
                                val item = itemById[candidate.profileId] ?: continue
                                val seq = seqGen.incrementAndGet()
                                val outboundTag = ConfigTesterEngine.uniqueOutboundTag(runId, workerIdx, seq)

                                val updated = testOneSpeed(
                                    apiPort = apiPort,
                                    inboundTag = inboundTag,
                                    ruleTag = ruleTag,
                                    socksPort = socksPort,
                                    outboundTag = outboundTag,
                                    baseResult = candidate,
                                    item = item,
                                    options = options,
                                    bytesUsed = bytesUsed
                                )
                                resultsMap[item.profileId] = updated
                                val sDone = speedCompleted.incrementAndGet()
                                onProgress(
                                    TesterProgress(
                                        stage = TesterStage.SPEED,
                                        completed = items.size,
                                        total = items.size,
                                        aliveCount = aliveCount.get(),
                                        speedCompleted = sDone,
                                        speedTotal = topAlive.size,
                                        bytesUsed = bytesUsed.get(),
                                        activeWorkers = speedWorkers,
                                        elapsedMs = System.currentTimeMillis() - startedAtMs,
                                        currentResults = ConfigTesterEngine.rankResults(resultsMap.values.toList())
                                    )
                                )
                            }
                        }
                    }.awaitAll()
                }
            }
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        } finally {
            gcController.restorePrevious()
            hostLifecycle.stopHost()
            val ranked = ConfigTesterEngine.rankResults(resultsMap.values.toList())
            onProgress(
                TesterProgress(
                    stage = if (cancelled || !coroutineContext.isActive) TesterStage.CANCELLED else TesterStage.DONE,
                    completed = resultsMap.size,
                    total = items.size,
                    aliveCount = resultsMap.values.count { it.alive },
                    speedCompleted = resultsMap.values.count { it.speedSamplesKbps.isNotEmpty() },
                    speedTotal = resultsMap.values.count { it.alive }.coerceAtMost(options.speedTopK),
                    bytesUsed = bytesUsed.get(),
                    activeWorkers = 0,
                    elapsedMs = System.currentTimeMillis() - startedAtMs,
                    currentResults = ranked
                )
            )
        }

        val finalRanked = ConfigTesterEngine.rankResults(resultsMap.values.toList())
        return TesterRunOutcome(
            cancelled = cancelled || !coroutineContext.isActive,
            results = finalRanked,
            totalInput = items.size + duplicatesRemoved,
            uniqueTested = resultsMap.size,
            duplicatesRemoved = duplicatesRemoved,
            bytesUsed = bytesUsed.get(),
            elapsedMs = System.currentTimeMillis() - startedAtMs
        )
    }

    private suspend fun testOneLiveness(
        apiPort: Int,
        inboundTag: String,
        ruleTag: String,
        socksPort: Int,
        outboundTag: String,
        item: TesterConfigItem,
        options: TesterOptions
    ): TesterResult {
        val outboundJson = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = item.rawUriOrJson,
            outboundTag = outboundTag,
            dpiEvasion = item.dpiEvasion,
            dpiTuning = options.dpiTuning
        ).getOrElse { err ->
            return TesterResult(
                profileId = item.profileId,
                name = item.name,
                protocol = item.protocol,
                outboundTag = outboundTag,
                alive = false,
                livenessError = err.message ?: "Invalid config"
            )
        }

        var outboundAdded = false
        var ruleAdded = false
        return try {
            val addOut = apiClient.addOutbound(apiPort, outboundJson.toString(), options.grpcTimeoutSec)
            if (addOut.isFailure) {
                return TesterResult(
                    profileId = item.profileId,
                    name = item.name,
                    protocol = item.protocol,
                    outboundTag = outboundTag,
                    alive = false,
                    livenessError = addOut.exceptionOrNull()?.message ?: "AddOutbound failed"
                )
            }
            outboundAdded = true

            val ruleJson = ConfigTesterEngine.buildWorkerRouteRuleJson(ruleTag, inboundTag, outboundTag)
            val addRule = apiClient.addRouteRule(apiPort, ruleJson, options.grpcTimeoutSec)
            if (addRule.isFailure) {
                return TesterResult(
                    profileId = item.profileId,
                    name = item.name,
                    protocol = item.protocol,
                    outboundTag = outboundTag,
                    alive = false,
                    livenessError = addRule.exceptionOrNull()?.message ?: "AddRule failed"
                )
            }
            ruleAdded = true

            val probeRes = withTimeoutOrNull(options.pingTimeoutMs) {
                probeDriver.probeLatency(socksPort, options.testUrl, options.pingTimeoutMs)
            }
            if (probeRes == null) {
                TesterResult(
                    profileId = item.profileId,
                    name = item.name,
                    protocol = item.protocol,
                    outboundTag = outboundTag,
                    alive = false,
                    livenessError = "Timeout (${options.pingTimeoutMs}ms)"
                )
            } else {
                val latency = probeRes.getOrNull()
                if (probeRes.isSuccess && latency != null && latency > 0L) {
                    TesterResult(
                        profileId = item.profileId,
                        name = item.name,
                        protocol = item.protocol,
                        outboundTag = outboundTag,
                        alive = true,
                        latencyMs = latency,
                        stabilityRatio = 1.0,
                        compositeScore = ConfigTesterEngine.computeCompositeScore(null, latency, 1.0)
                    )
                } else {
                    TesterResult(
                        profileId = item.profileId,
                        name = item.name,
                        protocol = item.protocol,
                        outboundTag = outboundTag,
                        alive = false,
                        livenessError = probeRes.exceptionOrNull()?.message ?: "Probe failed"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TesterResult(
                profileId = item.profileId,
                name = item.name,
                protocol = item.protocol,
                outboundTag = outboundTag,
                alive = false,
                livenessError = e.message ?: "Unexpected error"
            )
        } finally {
            // Guaranteed leak-free cleanup even on cancel/timeout/error.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                if (ruleAdded) {
                    runCatching { apiClient.removeRouteRule(apiPort, ruleTag, options.grpcTimeoutSec) }
                }
                if (outboundAdded) {
                    runCatching { apiClient.removeOutbound(apiPort, outboundTag, options.grpcTimeoutSec) }
                }
            }
        }
    }

    private suspend fun testOneSpeed(
        apiPort: Int,
        inboundTag: String,
        ruleTag: String,
        socksPort: Int,
        outboundTag: String,
        baseResult: TesterResult,
        item: TesterConfigItem,
        options: TesterOptions,
        bytesUsed: AtomicLong
    ): TesterResult {
        val outboundJson = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = item.rawUriOrJson,
            outboundTag = outboundTag,
            dpiEvasion = item.dpiEvasion,
            dpiTuning = options.dpiTuning
        ).getOrElse {
            return baseResult
        }

        var outboundAdded = false
        var ruleAdded = false
        val samples = ArrayList<Long>(options.speedSamples)
        var downloadedTotal = 0L
        var attempted = 0

        return try {
            val addOut = apiClient.addOutbound(apiPort, outboundJson.toString(), options.grpcTimeoutSec)
            if (addOut.isFailure) return baseResult.copy(stabilityRatio = 0.0)
            outboundAdded = true

            val ruleJson = ConfigTesterEngine.buildWorkerRouteRuleJson(ruleTag, inboundTag, outboundTag)
            val addRule = apiClient.addRouteRule(apiPort, ruleJson, options.grpcTimeoutSec)
            if (addRule.isFailure) return baseResult.copy(stabilityRatio = 0.0)
            ruleAdded = true

            for (i in 0 until options.speedSamples.coerceAtLeast(1)) {
                if (!coroutineContext.isActive) break
                attempted++
                val res = withTimeoutOrNull(options.speedTimeoutMs + 500L) {
                    probeDriver.probeSpeed(
                        socksPort = socksPort,
                        speedTestUrl = options.speedTestUrl,
                        timeoutMs = options.speedTimeoutMs,
                        maxBytes = options.speedMaxBytes
                    )
                }
                val ok = res?.getOrNull()
                if (ok != null && ok.bytesDownloaded > 0) {
                    samples.add(ok.kbPerSec)
                    downloadedTotal += ok.bytesDownloaded.toLong()
                    bytesUsed.addAndGet(ok.bytesDownloaded.toLong())
                }
            }

            val medianKbps = ConfigTesterEngine.median(samples)
            val stability = if (attempted > 0) samples.size.toDouble() / attempted.toDouble() else 0.0
            val composite = ConfigTesterEngine.computeCompositeScore(
                medianSpeedKbps = medianKbps,
                latencyMs = baseResult.latencyMs,
                stabilityRatio = stability
            )
            baseResult.copy(
                outboundTag = outboundTag,
                speedSamplesKbps = samples,
                medianSpeedKbps = medianKbps,
                bytesDownloaded = downloadedTotal,
                stabilityRatio = stability,
                compositeScore = composite
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val medianKbps = ConfigTesterEngine.median(samples)
            val stability = if (attempted > 0) samples.size.toDouble() / attempted.toDouble() else 0.0
            baseResult.copy(
                outboundTag = outboundTag,
                speedSamplesKbps = samples,
                medianSpeedKbps = medianKbps,
                bytesDownloaded = downloadedTotal,
                stabilityRatio = stability,
                compositeScore = ConfigTesterEngine.computeCompositeScore(medianKbps, baseResult.latencyMs, stability)
            )
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                if (ruleAdded) {
                    runCatching { apiClient.removeRouteRule(apiPort, ruleTag, options.grpcTimeoutSec) }
                }
                if (outboundAdded) {
                    runCatching { apiClient.removeOutbound(apiPort, outboundTag, options.grpcTimeoutSec) }
                }
            }
        }
    }
}

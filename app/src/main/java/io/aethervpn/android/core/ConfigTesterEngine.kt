package io.aethervpn.android.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.math.ln

enum class TesterStage {
    IDLE,
    STARTING_CORE,
    LIVENESS,
    SPEED,
    COOLING,
    DONE,
    CANCELLED
}

enum class TesterRowState {
    QUEUED,
    TESTING,
    ALIVE,
    DEAD,
    SPEED_TESTING,
    DONE
}

data class TesterOptions(
    val maxWorkers: Int = DEFAULT_MAX_WORKERS,
    val gcPercent: Int = DEFAULT_GC_PERCENT,
    val pingTimeoutMs: Long = DEFAULT_PING_TIMEOUT_MS,
    val speedTopK: Int = DEFAULT_SPEED_TOP_K,
    val speedTimeoutMs: Long = DEFAULT_SPEED_TIMEOUT_MS,
    val speedMaxBytes: Long = DEFAULT_SPEED_MAX_BYTES,
    val stage2TotalMaxBytes: Long = DEFAULT_STAGE2_TOTAL_MAX_BYTES,
    val speedSamples: Int = DEFAULT_SPEED_SAMPLES,
    val retestTopK: Int = DEFAULT_RETEST_TOP_K,
    val retestSamples: Int = DEFAULT_RETEST_SAMPLES,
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
        const val DEFAULT_MAX_WORKERS = 4
        const val DEFAULT_GC_PERCENT = 100
        val GC_PERCENT_OPTIONS = listOf(50, 100, 150, 200)
        const val DEFAULT_PING_TIMEOUT_MS = 4_000L
        const val DEFAULT_SPEED_TOP_K = 5
        const val DEFAULT_RETEST_TOP_K = 3
        const val DEFAULT_RETEST_SAMPLES = 3
        const val DEFAULT_SPEED_TIMEOUT_MS = 5_000L
        const val DEFAULT_SPEED_MAX_BYTES = 2L * 1024L * 1024L // 2 MB per candidate
        const val DEFAULT_STAGE2_TOTAL_MAX_BYTES = 10L * 1024L * 1024L // 10 MB total across top 5
        const val DEFAULT_SPEED_SAMPLES = 1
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
    val dpiLabel: String? = null,
    val rowState: TesterRowState = if (alive) TesterRowState.DONE else TesterRowState.DEAD,
    val workerSlot: Int? = null
)

object TesterResultDiff {
    fun areItemsTheSame(oldItem: TesterResult, newItem: TesterResult): Boolean =
        oldItem.profileId == newItem.profileId

    fun areContentsTheSame(oldItem: TesterResult, newItem: TesterResult): Boolean =
        oldItem == newItem

    fun stableId(profileId: String): Long {
        // Deterministic 64-bit FNV-1a hash to avoid 32-bit String.hashCode() collisions.
        var hash = -0x340d631b7bdddcdbL
        for (ch in profileId) {
            hash = hash xor ch.code.toLong()
            hash *= 0x100000001b3L
        }
        return hash
    }
}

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
    val etaMs: Long? = null,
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
    val apiCalls: Int = 0,
    val apiSpawns: Int = 0,
    val firstApiError: String? = null,
    val error: String? = null
) {
    val best: TesterResult? get() = results.firstOrNull { it.alive }
}

/**
 * Thermal guard checked before filling worker slots.
 * On API 29+, [awaitCooling] suspends via `PowerManager.OnThermalStatusChangedListener`
 * with zero polling. API < 29 stays inactive (always not severe).
 */
interface ThermalGuard {
    fun isSevere(): Boolean

    suspend fun awaitCooling() {
        // Default no-op for non-listening guards (NoOpThermalGuard, API < 29).
    }
}

class NoOpThermalGuard : ThermalGuard {
    override fun isSevere(): Boolean = false
}

class AndroidThermalGuard(private val context: android.content.Context) : ThermalGuard {
    override fun isSevere(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return false
        return runCatching {
            val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
            val status = pm?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE
            status >= android.os.PowerManager.THERMAL_STATUS_SEVERE
        }.getOrDefault(false)
    }

    @android.annotation.SuppressLint("NewApi")
    override suspend fun awaitCooling() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return
        val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager ?: return
        awaitThermalCooling(
            isSevereNow = {
                pm.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_SEVERE
            },
            register = { onCooled ->
                val listener = android.os.PowerManager.OnThermalStatusChangedListener { status ->
                    if (status < android.os.PowerManager.THERMAL_STATUS_SEVERE) {
                        onCooled()
                    }
                }
                pm.addThermalStatusListener(context.mainExecutor, listener)
                listener
            },
            unregister = { listener ->
                runCatching { pm.removeThermalStatusListener(listener) }
            }
        )
    }
}

/**
 * Event-driven thermal wait helper (zero polling).
 * Registers a listener only while severe, unregisters on cooling or cancellation,
 * and re-checks [isSevereNow] after registration to prevent missed transitions.
 */
internal suspend fun <L> awaitThermalCooling(
    isSevereNow: () -> Boolean,
    register: (onCooled: () -> Unit) -> L,
    unregister: (L) -> Unit
) {
    if (!isSevereNow()) return
    suspendCancellableCoroutine<Unit> { cont ->
        val finished = AtomicBoolean(false)
        var token: L? = null
        val finish: () -> Unit = {
            if (finished.compareAndSet(false, true)) {
                token?.let { runCatching { unregister(it) } }
                if (cont.isActive) cont.resume(Unit)
            }
        }
        val registered = register(finish)
        token = registered
        cont.invokeOnCancellation {
            if (finished.compareAndSet(false, true)) {
                runCatching { unregister(registered) }
            }
        }
        if (finished.get()) {
            runCatching { unregister(registered) }
        } else if (!isSevereNow()) {
            finish()
        }
    }
}

/**
 * Throttles intermediate progress emissions to at most `1 / minIntervalMs` (default 10/s).
 * Lifecycle transitions and final emissions pass `force = true`.
 */
internal class ProgressThrottler(
    private val minIntervalMs: Long = 100L,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val emit: (TesterProgress) -> Unit
) {
    private var lastEmitMs: Long = Long.MIN_VALUE / 2

    fun maybeEmit(progress: TesterProgress, force: Boolean = false) {
        val now = nowMs()
        if (force || now - lastEmitMs >= minIntervalMs) {
            lastEmitMs = now
            emit(progress)
        }
    }
}

data class BatchItemResult(
    val index: Int,
    val tag: String = "",
    val ok: Boolean,
    val error: String? = null
)

data class BatchApiResult(
    val allOk: Boolean,
    val items: List<BatchItemResult>,
    val error: String? = null
)

/**
 * Abstraction over Xray's gRPC HandlerService API calls so unit tests
 * can verify batching, tag lifecycle, timeouts, isolation, and leak-free cleanup.
 */
interface XrayApiClient {
    suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit>
    suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit>
    suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
        for (j in outboundJsons) {
            val r = addOutbound(apiPort, j, timeoutSec)
            if (r.isFailure) return r
        }
        return Result.success(Unit)
    }
    suspend fun addOutboundsBatchDetailed(
        apiPort: Int,
        outboundJsons: List<String>,
        timeoutSec: Int
    ): BatchApiResult {
        val res = addOutboundsBatch(apiPort, outboundJsons, timeoutSec)
        return if (res.isSuccess) {
            BatchApiResult(
                allOk = true,
                items = outboundJsons.indices.map { BatchItemResult(index = it, ok = true) }
            )
        } else {
            val err = res.exceptionOrNull()?.message ?: "AddOutboundsBatch failed"
            BatchApiResult(allOk = false, items = emptyList(), error = err)
        }
    }
    suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
        var firstErr: Throwable? = null
        for (t in outboundTags) {
            val r = removeOutbound(apiPort, t, timeoutSec)
            if (r.isFailure && firstErr == null) firstErr = r.exceptionOrNull()
        }
        return firstErr?.let { Result.failure(it) } ?: Result.success(Unit)
    }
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
    fun recentLogs(): List<String> = emptyList()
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
 * Persistent line-delimited JSON API client over a single `libxray.so api-loop 127.0.0.1:<port>`
 * subprocess per tester run (1 spawn total instead of 2 per batch).
 *
 * - Serializes requests over stdin/stdout with a Mutex so responses never interleave.
 * - Cleanly shuts down on `quit` + stdin EOF in [close].
 * - If the persistent helper fails to start (e.g. older binary without `api-loop`),
 *   logs the exact reason and falls back to [fallbackClient] transparently.
 */
class PersistentXrayApiClient(
    private val xrayBinary: File,
    private val workDir: File,
    private val fallbackClient: XrayApiClient = CliXrayApiClient(xrayBinary, workDir),
    private val processStarter: (apiPort: Int) -> Process = { apiPort ->
        workDir.mkdirs()
        val pb = ProcessBuilder(xrayBinary.absolutePath, "api-loop", "127.0.0.1:$apiPort")
            .directory(workDir)
            .redirectErrorStream(false)
        pb.environment().apply {
            remove(DialDesyncConfig.ENV_VAR)
            remove(XrayConfigBuilder.DPI_EVASION_ENV_VAR)
            put("GOMEMLIMIT", "24MiB")
            put("GOMAXPROCS", "1")
            put("GOGC", "25")
            put(SingBoxEngineManager.DPI_LOG_LEVEL_ENV_VAR, SingBoxEngineManager.normalizeDpiLogLevel(SingBoxEngineManager.dpiLogLevel))
        }
        pb.start()
    }
) : XrayApiClient, java.io.Closeable {

    private val mutex = kotlinx.coroutines.sync.Mutex()
    private val nextId = AtomicLong(1L)
    private val spawns = AtomicInteger(0)
    private val closing = java.util.concurrent.atomic.AtomicBoolean(false)
    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "xray-api-loop-io").apply { isDaemon = true }
    }
    private val stderrLines = ArrayDeque<String>()

    val spawnCount: Int get() = spawns.get()

    @Volatile
    private var process: Process? = null
    @Volatile
    private var writer: java.io.BufferedWriter? = null
    @Volatile
    private var reader: BufferedReader? = null
    @Volatile
    private var stderrThread: Thread? = null
    @Volatile
    private var activePort: Int = -1
    @Volatile
    private var useFallback: Boolean = false
    @Volatile
    private var fallbackReason: String? = null
    @Volatile
    private var firstErr: String? = null

    val usingFallback: Boolean get() = useFallback
    val firstFailureReason: String? get() = firstErr ?: fallbackReason

    fun recentStderrLines(): List<String> = synchronized(stderrLines) { stderrLines.toList() }

    private fun startStderrDrainer(proc: Process) {
        val t = Thread({
            runCatching {
                BufferedReader(InputStreamReader(proc.errorStream, Charsets.UTF_8)).use { errReader ->
                    var line = errReader.readLine()
                    while (line != null) {
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty()) {
                            synchronized(stderrLines) {
                                if (stderrLines.size >= MAX_STDERR_LINES) {
                                    stderrLines.removeFirst()
                                }
                                stderrLines.addLast(trimmed.take(240))
                            }
                        }
                        line = errReader.readLine()
                    }
                }
            }
        }, "xray-api-loop-stderr").apply {
            isDaemon = true
            start()
        }
        stderrThread = t
    }

    private fun recordFirstFailure(reason: String) {
        if (firstErr == null && reason.isNotBlank()) {
            firstErr = reason
        }
    }

    private fun ensureStartedLocked(apiPort: Int, timeoutSec: Int): Boolean {
        if (useFallback || closing.get()) return false
        val proc = process
        if (proc != null && proc.isAlive && activePort == apiPort && writer != null && reader != null) {
            return true
        }
        destroyProcessLocked(sendQuit = false)
        return try {
            val started = processStarter(apiPort)
            spawns.incrementAndGet()
            val w = java.io.BufferedWriter(java.io.OutputStreamWriter(started.outputStream, Charsets.UTF_8))
            val r = BufferedReader(InputStreamReader(started.inputStream, Charsets.UTF_8))
            process = started
            writer = w
            reader = r
            activePort = apiPort
            startStderrDrainer(started)

            val pingResp = sendLocked(
                JSONObject().put("id", nextId.getAndIncrement()).put("op", "ping").put("timeoutSec", timeoutSec),
                timeoutMs = (timeoutSec.coerceAtLeast(1) * 1000L)
            )
            if (pingResp.optBoolean("ok", false)) {
                true
            } else {
                val reason = "ping failed: ${pingResp.optString("error").ifBlank { "empty" }}"
                recordFirstFailure(reason)
                switchToFallbackLocked(reason)
                false
            }
        } catch (e: Exception) {
            val reason = e.message ?: e.javaClass.simpleName
            recordFirstFailure(reason)
            switchToFallbackLocked(reason)
            false
        }
    }

    private fun switchToFallbackLocked(reason: String) {
        destroyProcessLocked(sendQuit = false)
        useFallback = true
        if (fallbackReason == null) {
            fallbackReason = reason
        }
        recordFirstFailure(reason)
        DiagnosticsLog.record("Xray", "Persistent api-loop unavailable ($reason); falling back to batched CLI API")
    }

    private fun sendLocked(req: JSONObject, timeoutMs: Long): JSONObject {
        val w = writer ?: throw IllegalStateException("api-loop writer closed")
        val r = reader ?: throw IllegalStateException("api-loop reader closed")
        val payload = req.toString()
        val future = ioExecutor.submit<JSONObject> {
            w.write(payload)
            w.newLine()
            w.flush()
            val line = r.readLine() ?: throw IllegalStateException("api-loop closed stdout unexpectedly")
            JSONObject(line)
        }
        return try {
            future.get(timeoutMs.coerceAtLeast(100L), TimeUnit.MILLISECONDS)
        } catch (e: java.util.concurrent.TimeoutException) {
            future.cancel(true)
            destroyProcessLocked(sendQuit = false)
            throw IllegalStateException("api-loop timeout after ${timeoutMs}ms")
        } catch (e: java.util.concurrent.ExecutionException) {
            throw (e.cause as? Exception) ?: IllegalStateException(e.message ?: "api-loop io failed", e)
        }
    }

    private fun parseBatchResults(resp: JSONObject): BatchApiResult {
        val allOk = resp.optBoolean("ok", false)
        val arr = resp.optJSONArray("results")
        if (arr == null) {
            return BatchApiResult(
                allOk = allOk,
                items = emptyList(),
                error = resp.optString("error").takeIf { it.isNotBlank() }
            )
        }
        val items = ArrayList<BatchItemResult>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            items.add(
                BatchItemResult(
                    index = o.optInt("index", i),
                    tag = o.optString("tag", ""),
                    ok = o.optBoolean("ok", false),
                    error = o.optString("error").takeIf { it.isNotBlank() }
                )
            )
        }
        return BatchApiResult(
            allOk = allOk,
            items = items,
            error = resp.optString("error").takeIf { it.isNotBlank() }
        )
    }

    override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
        return addOutboundsBatch(apiPort, listOf(outboundJson), timeoutSec)
    }

    override suspend fun addOutboundsBatchDetailed(
        apiPort: Int,
        outboundJsons: List<String>,
        timeoutSec: Int
    ): BatchApiResult = withContext(Dispatchers.IO) {
        if (outboundJsons.isEmpty()) return@withContext BatchApiResult(allOk = true, items = emptyList())
        mutex.lock()
        try {
            if (!ensureStartedLocked(apiPort, timeoutSec)) {
                spawns.incrementAndGet()
                return@withContext fallbackClient.addOutboundsBatchDetailed(apiPort, outboundJsons, timeoutSec)
            }
            val arr = JSONArray()
            for (j in outboundJsons) arr.put(JSONObject(j))
            val req = JSONObject()
                .put("id", nextId.getAndIncrement())
                .put("op", "ado")
                .put("timeoutSec", timeoutSec)
                .put("outbounds", arr)
            val resp = sendLocked(req, timeoutSec.coerceAtLeast(1) * 1000L + 500L)
            val parsed = parseBatchResults(resp)
            if (parsed.allOk) {
                parsed
            } else if (parsed.items.isNotEmpty()) {
                val reason = "ado partial error: ${parsed.error ?: "item failed"}"
                recordFirstFailure(reason)
                DiagnosticsLog.record("Xray", "api-loop $reason")
                parsed
            } else {
                val reason = "ado error: ${parsed.error ?: "api-loop ado failed"}"
                recordFirstFailure(reason)
                switchToFallbackLocked(reason)
                spawns.incrementAndGet()
                fallbackClient.addOutboundsBatchDetailed(apiPort, outboundJsons, timeoutSec)
            }
        } catch (e: CancellationException) {
            destroyProcessLocked(sendQuit = false)
            throw e
        } catch (e: Exception) {
            val reason = "ado error: ${e.message ?: e.javaClass.simpleName}"
            recordFirstFailure(reason)
            switchToFallbackLocked(reason)
            spawns.incrementAndGet()
            fallbackClient.addOutboundsBatchDetailed(apiPort, outboundJsons, timeoutSec)
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun addOutboundsBatch(
        apiPort: Int,
        outboundJsons: List<String>,
        timeoutSec: Int
    ): Result<Unit> {
        val res = addOutboundsBatchDetailed(apiPort, outboundJsons, timeoutSec)
        return if (res.allOk) Result.success(Unit) else Result.failure(IllegalStateException(res.error ?: "ado failed"))
    }

    override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
        return removeOutboundsBatch(apiPort, listOf(outboundTag), timeoutSec)
    }

    override suspend fun removeOutboundsBatch(
        apiPort: Int,
        outboundTags: List<String>,
        timeoutSec: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (outboundTags.isEmpty()) return@withContext Result.success(Unit)
        mutex.lock()
        try {
            if (!ensureStartedLocked(apiPort, timeoutSec)) {
                spawns.incrementAndGet()
                return@withContext fallbackClient.removeOutboundsBatch(apiPort, outboundTags, timeoutSec)
            }
            val arr = JSONArray()
            for (t in outboundTags) arr.put(t)
            val req = JSONObject()
                .put("id", nextId.getAndIncrement())
                .put("op", "rmo")
                .put("timeoutSec", timeoutSec)
                .put("tags", arr)
            val resp = sendLocked(req, timeoutSec.coerceAtLeast(1) * 1000L + 500L)
            if (resp.optBoolean("ok", false)) {
                Result.success(Unit)
            } else {
                val parsed = parseBatchResults(resp)
                val reason = "rmo error: ${parsed.error ?: "api-loop rmo failed"}"
                recordFirstFailure(reason)
                if (parsed.items.isNotEmpty()) {
                    DiagnosticsLog.record("Xray", "api-loop $reason")
                    Result.failure(IllegalStateException(reason))
                } else {
                    switchToFallbackLocked(reason)
                    spawns.incrementAndGet()
                    fallbackClient.removeOutboundsBatch(apiPort, outboundTags, timeoutSec)
                }
            }
        } catch (e: CancellationException) {
            destroyProcessLocked(sendQuit = false)
            throw e
        } catch (e: Exception) {
            val reason = "rmo error: ${e.message ?: e.javaClass.simpleName}"
            recordFirstFailure(reason)
            switchToFallbackLocked(reason)
            spawns.incrementAndGet()
            fallbackClient.removeOutboundsBatch(apiPort, outboundTags, timeoutSec)
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit> =
        fallbackClient.addRouteRule(apiPort, ruleJson, timeoutSec)

    override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit> =
        fallbackClient.removeRouteRule(apiPort, ruleTag, timeoutSec)

    override fun close() {
        closing.set(true)
        // Force-destroy any blocked subprocess immediately so an in-flight sendLocked unblocks fast.
        runCatching { process?.destroyForcibly() }
        kotlinx.coroutines.runBlocking {
            mutex.lock()
            try {
                destroyProcessLocked(sendQuit = true)
                ioExecutor.shutdownNow()
            } finally {
                mutex.unlock()
            }
        }
    }

    private fun destroyProcessLocked(sendQuit: Boolean) {
        val p = process
        val w = writer
        val r = reader
        process = null
        writer = null
        reader = null
        activePort = -1
        if (sendQuit && w != null && p?.isAlive == true) {
            runCatching {
                w.write("""{"id":${nextId.getAndIncrement()},"op":"quit"}""")
                w.newLine()
                w.flush()
            }
        }
        runCatching { w?.close() }
        runCatching { r?.close() }
        if (p != null) {
            runCatching {
                if (!sendQuit) {
                    p.destroyForcibly()
                } else if (!p.waitFor(200, TimeUnit.MILLISECONDS)) {
                    p.destroyForcibly()
                }
            }
        }
        stderrThread = null
    }

    companion object {
        const val MAX_STDERR_LINES = 30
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
        return addOutboundsBatch(apiPort, listOf(outboundJson), timeoutSec)
    }

    override suspend fun addOutboundsBatch(
        apiPort: Int,
        outboundJsons: List<String>,
        timeoutSec: Int
    ): Result<Unit> {
        if (outboundJsons.isEmpty()) return Result.success(Unit)
        val arr = JSONArray()
        for (j in outboundJsons) arr.put(JSONObject(j))
        val wrapper = JSONObject().put("outbounds", arr)
        return runApiJsonCommand("ado", apiPort, wrapper.toString(), timeoutSec)
    }

    override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
        return removeOutboundsBatch(apiPort, listOf(outboundTag), timeoutSec)
    }

    override suspend fun removeOutboundsBatch(
        apiPort: Int,
        outboundTags: List<String>,
        timeoutSec: Int
    ): Result<Unit> {
        if (outboundTags.isEmpty()) return Result.success(Unit)
        val args = ArrayList<String>(outboundTags.size + 5).apply {
            add("rmo")
            add("-s")
            add("127.0.0.1:$apiPort")
            add("-t")
            add("$timeoutSec")
            addAll(outboundTags)
        }
        return runApiCommand(args, timeoutSec)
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
    private val recentHostLogs = ArrayDeque<String>()
    @Volatile
    private var process: Process? = null
    private var logJob: Job? = null
    private var configFile: File? = null

    override fun recentLogs(): List<String> = synchronized(recentHostLogs) { recentHostLogs.toList() }

    override suspend fun startHost(
        apiPort: Int,
        workerPorts: List<Int>,
        logLevel: String,
        gcPercent: Int
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            stopHost()
            synchronized(recentHostLogs) { recentHostLogs.clear() }
            workDir.mkdirs()
            val normalizedGc = ConfigTesterEngine.normalizeGcPercent(gcPercent)
            val hostJson = ConfigTesterEngine.buildTesterHostConfigJson(apiPort, workerPorts, logLevel)
            val cfg = File(workDir, "tester-host-$apiPort.json")
            cfg.writeText(hostJson, Charsets.UTF_8)
            configFile = cfg

            val pb = ProcessBuilder(xrayBinary.absolutePath, "run", "-c", cfg.absolutePath)
                .directory(workDir)
                .redirectErrorStream(true)
            val mainEnv = SingBoxEngineManager.resolveXrayEnvironment(logLevel = logLevel)
            pb.environment().apply {
                remove(DialDesyncConfig.ENV_VAR)
                remove(XrayConfigBuilder.DPI_EVASION_ENV_VAR)
                mainEnv[SingBoxEngineManager.NET_IFACE_ENV_VAR]?.let { put(SingBoxEngineManager.NET_IFACE_ENV_VAR, it) }
                mainEnv[SingBoxEngineManager.NET_TYPE_ENV_VAR]?.let { put(SingBoxEngineManager.NET_TYPE_ENV_VAR, it) }
                mainEnv[SingBoxEngineManager.NET_EPOCH_ENV_VAR]?.let { put(SingBoxEngineManager.NET_EPOCH_ENV_VAR, it) }
                put(SingBoxEngineManager.TTL_PROFILE_PATH_ENV_VAR, File(workDir, "dpi_ttl_profile.json").absolutePath)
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
            val quietLogLevel = SingBoxEngineManager.isQuietLogLevel(logLevel)
            val readySignal = CompletableDeferred<Unit>()
            logJob = logScope.launch {
                try {
                    runCatching {
                        BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                            var line = reader.readLine()
                            while (isActive && line != null) {
                                val cleaned = SingBoxEngineManager.cleanXrayLogLine(
                                    line,
                                    socksReady = true,
                                    quietLogLevel = quietLogLevel
                                )
                                if (cleaned.isNotEmpty()) {
                                    if (!readySignal.isCompleted && SingBoxEngineManager.isXrayReadyLogLine(cleaned)) {
                                        readySignal.complete(Unit)
                                    }
                                    synchronized(recentHostLogs) {
                                        if (recentHostLogs.size >= MAX_HOST_LOG_LINES) {
                                            recentHostLogs.removeFirst()
                                        }
                                        recentHostLogs.addLast(cleaned.take(240))
                                    }
                                    if (cleaned.contains("dpievasion", ignoreCase = true)) {
                                        DiagnosticsLog.record("Xray", "[Tester] $cleaned")
                                    }
                                }
                                line = reader.readLine()
                            }
                        }
                    }
                } finally {
                    if (!readySignal.isCompleted && !proc.isAlive) {
                        readySignal.complete(Unit)
                    }
                }
            }

            val deadline = System.currentTimeMillis() + 8_000L
            val readiness = SingBoxEngineManager.awaitSocksReadiness(
                isAlive = { proc.isAlive },
                readySignal = readySignal,
                probeReady = { workerPorts.all { SingBoxEngineManager.isSocks5Ready(it) } },
                deadlineMs = deadline,
                fallbackTimeoutMs = SingBoxEngineManager.READINESS_FALLBACK_PROBE_MS
            )
            when (readiness) {
                SingBoxEngineManager.ReadinessResult.READY -> Result.success(Unit)
                SingBoxEngineManager.ReadinessResult.EXITED -> {
                    val code = runCatching { proc.exitValue() }.getOrDefault(-1)
                    val tail = recentLogs().takeLast(3).joinToString(" | ")
                    stopHost()
                    val msg = if (tail.isNotEmpty()) {
                        "Tester Xray exited early (code $code): $tail"
                    } else {
                        "Tester Xray exited early (code $code)"
                    }
                    DiagnosticsLog.record("Xray", msg)
                    Result.failure(IllegalStateException(msg))
                }
                SingBoxEngineManager.ReadinessResult.TIMED_OUT -> {
                    val tail = recentLogs().takeLast(3).joinToString(" | ")
                    stopHost()
                    val msg = if (tail.isNotEmpty()) {
                        "Timed out waiting for tester Xray listeners: $tail"
                    } else {
                        "Timed out waiting for tester Xray listeners"
                    }
                    DiagnosticsLog.record("Xray", msg)
                    Result.failure(IllegalStateException(msg))
                }
            }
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

    companion object {
        const val MAX_HOST_LOG_LINES = 30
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
    fun workerOutboundTag(workerIndex: Int): String = "tester-out-w$workerIndex"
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
     * Deduplicates configs by endpoint identity (`protocol|host:port|sni`) plus effective
     * DPI evasion spec, so siblings sharing the same endpoint are probed once and share the result.
     * Falls back to canonicalized raw URI/JSON if endpoint extraction fails.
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
        val endpoint = extractEndpointIdentity(trimmed)
        val canonical = endpoint ?: if (trimmed.startsWith("{")) {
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

    /**
     * Extracts canonical `protocol|host:port|sni` identity for endpoint deduplication.
     * Returns null if the URI/JSON cannot be parsed cleanly.
     */
    fun extractEndpointIdentity(rawUriOrJson: String): String? {
        val trimmed = rawUriOrJson.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            if (trimmed.startsWith("{")) {
                val root = JSONObject(trimmed)
                val first = root.optJSONArray("outbounds")?.optJSONObject(0) ?: return null
                val protocol = first.optString("protocol").trim().lowercase(Locale.US)
                if (protocol.isEmpty()) return null
                val settings = first.optJSONObject("settings") ?: return null
                val host = settings.optString("address").trim()
                    .ifEmpty { settings.optJSONArray("vnext")?.optJSONObject(0)?.optString("address").orEmpty().trim() }
                    .ifEmpty { settings.optJSONArray("servers")?.optJSONObject(0)?.optString("address").orEmpty().trim() }
                    .trim('[', ']').lowercase(Locale.US)
                val port = settings.optInt("port", -1).takeIf { it in 1..65535 }
                    ?: settings.optJSONArray("vnext")?.optJSONObject(0)?.optInt("port", -1)?.takeIf { it in 1..65535 }
                    ?: settings.optJSONArray("servers")?.optJSONObject(0)?.optInt("port", -1)?.takeIf { it in 1..65535 }
                    ?: return null
                if (host.isEmpty()) return null
                val stream = first.optJSONObject("streamSettings")
                val sni = stream?.optJSONObject("tlsSettings")?.optString("serverName")?.trim().orEmpty()
                    .ifEmpty { stream?.optJSONObject("realitySettings")?.optString("serverName")?.trim().orEmpty() }
                    .ifEmpty { host }
                    .lowercase(Locale.US)
                "$protocol|$host:$port|$sni"
            } else {
                val lower = trimmed.lowercase(Locale.US)
                when {
                    lower.startsWith("vmess://") -> {
                        val encoded = trimmed.substringAfter("://").substringBefore("#").trim()
                        val pad = (4 - encoded.length % 4) % 4
                        val clean = encoded.replace('-', '+').replace('_', '/') + "=".repeat(pad)
                        val decoded = String(java.util.Base64.getMimeDecoder().decode(clean), Charsets.UTF_8)
                        val obj = JSONObject(decoded)
                        val host = obj.optString("add").trim().trim('[', ']').lowercase(Locale.US)
                        if (host.isEmpty()) return null
                        val port = obj.opt("port")?.toString()?.trim()?.toIntOrNull() ?: 443
                        if (port !in 1..65535) return null
                        val sni = obj.optString("sni").trim()
                            .ifEmpty { obj.optString("host").trim() }
                            .ifEmpty { host }
                            .lowercase(Locale.US)
                        "vmess|$host:$port|$sni"
                    }
                    lower.startsWith("ss://") -> {
                        val withoutScheme = trimmed.substringAfter("://").substringBefore("#").trim()
                        val beforeQuery = withoutScheme.substringBefore("?")
                        val query = if ("?" in withoutScheme) withoutScheme.substringAfter("?") else ""
                        val hostPort = if ("@" in beforeQuery) {
                            beforeQuery.substringAfterLast("@").substringBefore("/")
                        } else {
                            val pad = (4 - beforeQuery.length % 4) % 4
                            val clean = beforeQuery.replace('-', '+').replace('_', '/') + "=".repeat(pad)
                            val decoded = String(java.util.Base64.getDecoder().decode(clean), Charsets.UTF_8)
                            if ("@" !in decoded) return null
                            decoded.substringAfterLast("@").substringBefore("/")
                        }
                        val (host, port) = if (hostPort.startsWith("[")) {
                            val close = hostPort.indexOf(']')
                            if (close <= 1) return null
                            hostPort.substring(1, close).trim().lowercase(Locale.US) to
                                (hostPort.substring(close + 1).removePrefix(":").toIntOrNull() ?: return null)
                        } else {
                            if (":" !in hostPort) return null
                            hostPort.substringBeforeLast(":").trim().lowercase(Locale.US) to
                                (hostPort.substringAfterLast(":").toIntOrNull() ?: return null)
                        }
                        if (host.isEmpty() || port !in 1..65535) return null
                        val params = parseQueryValueMap(query)
                        val sni = params["sni"].orEmpty()
                            .ifEmpty { params["host"].orEmpty() }
                            .ifEmpty { host }
                            .lowercase(Locale.US)
                        "shadowsocks|$host:$port|$sni"
                    }
                    else -> {
                        val uri = java.net.URI(trimmed.substringBefore('#'))
                        val rawScheme = uri.scheme?.lowercase(Locale.US) ?: return null
                        val protocol = if (rawScheme == "hysteria2") "hy2" else rawScheme
                        val host = uri.host?.trim()?.trim('[', ']')?.lowercase(Locale.US).orEmpty()
                        if (host.isEmpty()) return null
                        val port = if (uri.port == -1) 443 else uri.port
                        if (port !in 1..65535) return null
                        val params = parseQueryValueMap(uri.rawQuery.orEmpty())
                        val sni = params["sni"].orEmpty()
                            .ifEmpty { params["host"].orEmpty() }
                            .ifEmpty { host }
                            .lowercase(Locale.US)
                        "$protocol|$host:$port|$sni"
                    }
                }
            }
        }.getOrNull()
    }

    private fun parseQueryValueMap(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val out = HashMap<String, String>()
        for (pair in rawQuery.split("&")) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val k = XrayConfigBuilder.percentDecode(if (idx < 0) pair else pair.substring(0, idx))
            val v = if (idx < 0) "" else XrayConfigBuilder.percentDecode(pair.substring(idx + 1))
            out[k] = v
        }
        return out
    }

    /**
     * Computes adaptive Stage-1 probe timeout from observed positive RTT samples:
     * - Floor: 1,500ms (clamped down if [userMaxTimeoutMs] is lower).
     * - Cap: min([userMaxTimeoutMs], 4,000ms) so the user setting remains the upper bound.
     * - Uses p90 * 3 + 500ms once at least [ADAPTIVE_PING_TIMEOUT_MIN_SAMPLES] samples exist.
     */
    fun computeAdaptivePingTimeoutMs(
        observedRttsMs: List<Long>,
        userMaxTimeoutMs: Long
    ): Long {
        val upper = userMaxTimeoutMs.coerceAtMost(TesterOptions.DEFAULT_PING_TIMEOUT_MS).coerceAtLeast(1L)
        val floor = ADAPTIVE_PING_TIMEOUT_FLOOR_MS.coerceAtMost(upper)
        val positive = observedRttsMs.filter { it > 0L }
        if (positive.size < ADAPTIVE_PING_TIMEOUT_MIN_SAMPLES) return upper
        val sorted = positive.sorted()
        val p90 = sorted[((sorted.size - 1) * 9) / 10]
        val raw = (p90 * 3L) + 500L
        return raw.coerceIn(floor, upper)
    }

    const val ADAPTIVE_PING_TIMEOUT_FLOOR_MS = 1_500L
    const val ADAPTIVE_PING_TIMEOUT_MIN_SAMPLES = 3
    const val ADAPTIVE_PING_TIMEOUT_WINDOW_SIZE = 32

    fun estimateDataUsage(
        totalConfigs: Int,
        uniqueConfigs: Int,
        options: TesterOptions = TesterOptions()
    ): TesterEstimate {
        val workers = computeAdaptiveWorkers(options.maxWorkers, uniqueConfigs)
        val stage2Count = uniqueConfigs.coerceAtMost(options.speedTopK)
        val livenessBytes = uniqueConfigs.toLong() * TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG
        val uncappedStage2 = options.speedMaxBytes * options.speedSamples.toLong() * stage2Count.toLong()
        val maxStage2 = if (stage2Count > 0) {
            uncappedStage2.coerceAtMost(options.stage2TotalMaxBytes.coerceAtLeast(0L))
        } else {
            0L
        }
        val estimatedMax = livenessBytes + maxStage2
        // Typical phone test finishes ~45% of cap (time cap or early fast completion).
        val estimatedTypical = livenessBytes + (maxStage2 * 45L) / 100L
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

    fun formatPlainSummary(uniqueConfigs: Int, workers: Int, estimatedMaxBytes: Long): String =
        "$uniqueConfigs configs • $workers workers • est. up to ${TesterEstimate.formatBytes(estimatedMaxBytes)}"

    /**
     * Maps Stage-1 [results] back onto all matching profiles in [profiles] (including
     * deduplicated siblings with the same canonical key) for repository persistence.
     * Dead/failed/non-positive entries map to [SingBoxProfileRepository.FAILED_PING_MS].
     */
    fun mapResultsToProfileBatch(
        results: List<TesterResult>,
        profiles: List<SingBoxProfile>,
        storeState: SingBoxProfileStoreState
    ): Pair<Map<String, Triple<Long?, String?, String?>>, Map<String, String>> {
        val resultByProfileId = results.associateBy { it.profileId }
        val resultByKey = HashMap<String, TesterResult>(results.size)
        for (p in profiles) {
            val direct = resultByProfileId[p.id] ?: continue
            val effectiveDpi = SingBoxProfileRepository.resolveEffectiveDialDesync(storeState, p)
                .takeIf { it.isActive }
            resultByKey[buildDedupeKey(p.rawUriOrJson, effectiveDpi)] = direct
        }
        val batch = HashMap<String, Triple<Long?, String?, String?>>(profiles.size)
        val errors = HashMap<String, String>()
        for (p in profiles) {
            val effectiveDpi = SingBoxProfileRepository.resolveEffectiveDialDesync(storeState, p)
                .takeIf { it.isActive }
            val r = resultByProfileId[p.id]
                ?: resultByKey[buildDedupeKey(p.rawUriOrJson, effectiveDpi)]
                ?: continue
            if (r.alive && SingBoxProfileRepository.isHealthyLatency(r.latencyMs)) {
                batch[p.id] = Triple(r.latencyMs, p.lastExitIp, p.lastCountry)
            } else {
                batch[p.id] = Triple(SingBoxProfileRepository.FAILED_PING_MS, null, null)
                errors[p.id] = r.livenessError ?: "Test failed"
            }
        }
        return batch to errors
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

    fun estimateEtaMs(completed: Int, total: Int, elapsedMs: Long): Long? {
        if (completed <= 0 || total <= completed || elapsedMs <= 0L) return null
        val msPerItem = elapsedMs.toDouble() / completed.toDouble()
        return ((total - completed) * msPerItem).toLong().coerceAtLeast(0L)
    }

    /**
     * Live ranking:
     * 0. Alive rows (`ALIVE`, `SPEED_TESTING`, `DONE`) float to top:
     *    composite score desc -> latency asc -> median speed desc.
     * 1. In-flight (`TESTING`) rows stay visible right below alive ordered by worker slot.
     * 2. `QUEUED` rows wait below in-flight (preserving input order).
     * 3. `DEAD` rows sink to the bottom.
     */
    fun rankResults(results: List<TesterResult>): List<TesterResult> {
        fun bucket(r: TesterResult): Int = when {
            r.alive -> 0
            r.rowState == TesterRowState.TESTING -> 1
            r.rowState == TesterRowState.QUEUED -> 2
            else -> 3
        }
        val sorted = results.sortedWith(
            compareBy<TesterResult> { bucket(it) }
                .thenByDescending { if (it.alive) it.compositeScore else -1.0 }
                .thenBy {
                    when {
                        it.alive -> it.latencyMs ?: Long.MAX_VALUE
                        it.rowState == TesterRowState.TESTING -> (it.workerSlot ?: Int.MAX_VALUE).toLong()
                        else -> 0L
                    }
                }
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
            // Pre-create static per-worker routing rules once so zero adrules/rmrules calls run per config.
            workerPorts.indices.forEach { idx ->
                put(
                    JSONObject().apply {
                        put("type", "field")
                        put("ruleTag", workerRuleTag(idx))
                        put("inboundTag", JSONArray().put(workerInboundTag(idx)))
                        put("outboundTag", workerOutboundTag(idx))
                    }
                )
            }
        }

        return JSONObject().apply {
            put("log", JSONObject().put("loglevel", normalizeLogLevel(logLevel)))
            put(
                "api",
                JSONObject().apply {
                    put("tag", API_OUTBOUND_TAG)
                    put("services", JSONArray().put("HandlerService"))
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
 * Orchestrates one shared Xray instance across N workers using a sliding window:
 * - Static per-worker routing rules are pre-created in the initial host config (zero adrules/rmrules).
 * - Phase 1: sliding-window parallel liveness (`pingTimeoutMs` = 4s) over fixed per-worker outbound tags;
 *   drains all immediately completed slots and refills via batched `ado` / `rmo` with zero batch barrier.
 * - Phase 2: top `speedTopK` (5) by latency via the same sliding window, capped `5s` / `3MB` each,
 *   bounded by `stage2TotalMaxBytes` (10MB), median of samples.
 * - Thermal guard pauses cleanly before slot refills via event-driven listener (`awaitCooling()`).
 * - Progress emits are throttled to max 10/s plus forced lifecycle/final emits.
 * - Full immediate cancellation and guaranteed leak-free cleanup.
 */
class ConfigTesterRunner(
    private val hostLifecycle: TesterHostLifecycle,
    private val apiClient: XrayApiClient,
    private val probeDriver: TesterProbeDriver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val portAllocator: (Int) -> Result<List<Int>> = ConfigTesterEngine::allocateLoopbackPorts,
    private val gcController: GcScopeController = TesterSubprocessGcController(),
    private val thermalGuard: ThermalGuard = NoOpThermalGuard(),
    private val progressMinIntervalMs: Long = 100L,
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    suspend fun run(
        items: List<TesterConfigItem>,
        options: TesterOptions = TesterOptions(),
        duplicatesRemoved: Int = 0,
        onProgress: (TesterProgress) -> Unit = {}
    ): TesterRunOutcome {
        val startedAtMs = nowMs()
        if (items.isEmpty()) {
            return TesterRunOutcome(
                cancelled = false,
                results = emptyList(),
                totalInput = duplicatesRemoved,
                uniqueTested = 0,
                duplicatesRemoved = duplicatesRemoved,
                bytesUsed = 0L,
                elapsedMs = 0L,
                apiCalls = 0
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
                elapsedMs = nowMs() - startedAtMs,
                error = "Failed to allocate local ports: ${err.message}"
            )
        }
        val apiPort = ports.first()
        val workerPorts = ports.drop(1)
        val bytesUsed = AtomicLong(0L)
        val apiCalls = AtomicInteger(0)
        val resultsMap = ConcurrentHashMap<String, TesterResult>(items.size)
        for (item in items) {
            resultsMap[item.profileId] = TesterResult(
                profileId = item.profileId,
                name = item.name,
                protocol = item.protocol,
                outboundTag = "",
                alive = false,
                dpiLabel = item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                rowState = TesterRowState.QUEUED,
                workerSlot = null
            )
        }
        fun orderedRankedSnapshot(): List<TesterResult> =
            ConfigTesterEngine.rankResults(items.mapNotNull { resultsMap[it.profileId] })

        val throttler = ProgressThrottler(
            minIntervalMs = progressMinIntervalMs,
            nowMs = nowMs,
            emit = onProgress
        )

        throttler.maybeEmit(
            TesterProgress(
                stage = TesterStage.STARTING_CORE,
                completed = 0,
                total = items.size,
                aliveCount = 0,
                speedCompleted = 0,
                speedTotal = 0,
                bytesUsed = 0L,
                activeWorkers = workerCount,
                elapsedMs = 0L,
                etaMs = null,
                currentResults = orderedRankedSnapshot()
            ),
            force = true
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
                    elapsedMs = nowMs() - startedAtMs,
                    error = startRes.exceptionOrNull()?.message ?: "Failed to start tester Xray instance"
                )
            }

            // Phase 1: Sliding-Window Parallel Liveness (no batch barrier; batched ado/rmo per refill)
            val completedLiveness = AtomicInteger(0)
            val aliveCount = AtomicInteger(0)

            data class PreparedLiveness(
                val slotIdx: Int,
                val outboundTag: String,
                val socksPort: Int,
                val item: TesterConfigItem,
                val outboundJson: String
            )

            data class CompletedLiveness(
                val prepared: PreparedLiveness,
                val result: TesterResult
            )

            coroutineScope {
                val pending = ArrayDeque(items)
                val freeSlots = ArrayDeque((0 until workerCount).toList())
                val inFlight = HashMap<Int, PreparedLiveness>(workerCount)
                val jobs = HashMap<Int, Job>(workerCount)
                val completedCh = Channel<CompletedLiveness>(capacity = workerCount)
                val observedRtts = ArrayList<Long>(ConfigTesterEngine.ADAPTIVE_PING_TIMEOUT_WINDOW_SIZE)

                suspend fun addBatchForFreeSlots(slotsToFill: ArrayList<PreparedLiveness>): List<PreparedLiveness> {
                    val added = ArrayList<PreparedLiveness>(slotsToFill.size)
                    apiCalls.incrementAndGet()
                    val batchAdd = apiClient.addOutboundsBatchDetailed(
                        apiPort = apiPort,
                        outboundJsons = slotsToFill.map { it.outboundJson },
                        timeoutSec = options.grpcTimeoutSec
                    )
                    if (batchAdd.allOk) {
                        added.addAll(slotsToFill)
                    } else if (batchAdd.items.isNotEmpty()) {
                        val byIdx = batchAdd.items.associateBy { it.index }
                        for ((idx, p) in slotsToFill.withIndex()) {
                            val itemRes = byIdx[idx]
                            if (itemRes?.ok == true) {
                                added.add(p)
                            } else {
                                resultsMap[p.item.profileId] = TesterResult(
                                    profileId = p.item.profileId,
                                    name = p.item.name,
                                    protocol = p.item.protocol,
                                    outboundTag = p.outboundTag,
                                    alive = false,
                                    livenessError = itemRes?.error ?: batchAdd.error ?: "AddOutbound failed",
                                    dpiLabel = p.item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                    rowState = TesterRowState.DEAD,
                                    workerSlot = null
                                )
                                completedLiveness.incrementAndGet()
                                freeSlots.addLast(p.slotIdx)
                            }
                        }
                    } else {
                        for (p in slotsToFill) {
                            apiCalls.incrementAndGet()
                            val singleRes = apiClient.addOutbound(apiPort, p.outboundJson, options.grpcTimeoutSec)
                            if (singleRes.isSuccess) {
                                added.add(p)
                            } else {
                                resultsMap[p.item.profileId] = TesterResult(
                                    profileId = p.item.profileId,
                                    name = p.item.name,
                                    protocol = p.item.protocol,
                                    outboundTag = p.outboundTag,
                                    alive = false,
                                    livenessError = singleRes.exceptionOrNull()?.message ?: "AddOutbound failed",
                                    dpiLabel = p.item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                    rowState = TesterRowState.DEAD,
                                    workerSlot = null
                                )
                                completedLiveness.incrementAndGet()
                                freeSlots.addLast(p.slotIdx)
                            }
                        }
                    }
                    return added
                }

                suspend fun fillAvailableSlots(checkThermal: Boolean) {
                    while (pending.isNotEmpty() && freeSlots.isNotEmpty() && coroutineContext.isActive) {
                        if (checkThermal) {
                            waitIfOverheated(
                                itemsTotal = items.size,
                                completed = completedLiveness.get(),
                                aliveCount = aliveCount.get(),
                                speedCompleted = 0,
                                speedTotal = 0,
                                bytesUsed = bytesUsed.get(),
                                startedAtMs = startedAtMs,
                                resultsMap = resultsMap,
                                throttler = throttler
                            )
                            if (!coroutineContext.isActive) break
                        }
                        val prepared = ArrayList<PreparedLiveness>(freeSlots.size)
                        while (pending.isNotEmpty() && freeSlots.isNotEmpty()) {
                            val slotIdx = freeSlots.removeFirst()
                            val item = pending.removeFirst()
                            val outboundTag = ConfigTesterEngine.workerOutboundTag(slotIdx)
                            val outRes = XrayConfigBuilder.buildOutboundForTester(
                                rawUriOrJson = item.rawUriOrJson,
                                outboundTag = outboundTag,
                                dpiEvasion = item.dpiEvasion,
                                dpiTuning = options.dpiTuning
                            )
                            if (outRes.isFailure) {
                                resultsMap[item.profileId] = TesterResult(
                                    profileId = item.profileId,
                                    name = item.name,
                                    protocol = item.protocol,
                                    outboundTag = outboundTag,
                                    alive = false,
                                    livenessError = outRes.exceptionOrNull()?.message ?: "Invalid config",
                                    dpiLabel = item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                    rowState = TesterRowState.DEAD,
                                    workerSlot = null
                                )
                                completedLiveness.incrementAndGet()
                                freeSlots.addLast(slotIdx)
                            } else {
                                prepared.add(
                                    PreparedLiveness(
                                        slotIdx = slotIdx,
                                        outboundTag = outboundTag,
                                        socksPort = workerPorts[slotIdx],
                                        item = item,
                                        outboundJson = outRes.getOrThrow().toString()
                                    )
                                )
                            }
                        }
                        if (prepared.isEmpty()) break
                        val added = addBatchForFreeSlots(prepared)
                        for (p in added) {
                            inFlight[p.slotIdx] = p
                            resultsMap[p.item.profileId] = TesterResult(
                                profileId = p.item.profileId,
                                name = p.item.name,
                                protocol = p.item.protocol,
                                outboundTag = p.outboundTag,
                                alive = false,
                                dpiLabel = p.item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                rowState = TesterRowState.TESTING,
                                workerSlot = p.slotIdx + 1
                            )
                            val elapsedStart = nowMs() - startedAtMs
                            throttler.maybeEmit(
                                TesterProgress(
                                    stage = TesterStage.LIVENESS,
                                    completed = completedLiveness.get(),
                                    total = items.size,
                                    aliveCount = aliveCount.get(),
                                    speedCompleted = 0,
                                    speedTotal = 0,
                                    bytesUsed = bytesUsed.get(),
                                    activeWorkers = inFlight.size,
                                    elapsedMs = elapsedStart,
                                    etaMs = ConfigTesterEngine.estimateEtaMs(
                                        completed = completedLiveness.get(),
                                        total = items.size,
                                        elapsedMs = elapsedStart
                                    ),
                                    currentResults = orderedRankedSnapshot()
                                )
                            )
                            jobs[p.slotIdx] = launch(ioDispatcher) {
                                val probeTimeoutMs = synchronized(observedRtts) {
                                    ConfigTesterEngine.computeAdaptivePingTimeoutMs(observedRtts, options.pingTimeoutMs)
                                }
                                val probeRes = withTimeoutOrNull(probeTimeoutMs) {
                                    probeDriver.probeLatency(p.socksPort, options.testUrl, probeTimeoutMs)
                                }
                                val result = when {
                                    probeRes == null -> TesterResult(
                                        profileId = p.item.profileId,
                                        name = p.item.name,
                                        protocol = p.item.protocol,
                                        outboundTag = p.outboundTag,
                                        alive = false,
                                        livenessError = "Timeout (${probeTimeoutMs}ms)",
                                        dpiLabel = p.item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                        rowState = TesterRowState.DEAD,
                                        workerSlot = null
                                    )
                                    probeRes.isSuccess && (probeRes.getOrNull() ?: 0L) > 0L -> {
                                        val lat = probeRes.getOrThrow()
                                        synchronized(observedRtts) {
                                            if (observedRtts.size >= ConfigTesterEngine.ADAPTIVE_PING_TIMEOUT_WINDOW_SIZE) {
                                                observedRtts.removeAt(0)
                                            }
                                            observedRtts.add(lat)
                                        }
                                        aliveCount.incrementAndGet()
                                        TesterResult(
                                            profileId = p.item.profileId,
                                            name = p.item.name,
                                            protocol = p.item.protocol,
                                            outboundTag = p.outboundTag,
                                            alive = true,
                                            latencyMs = lat,
                                            stabilityRatio = 1.0,
                                            compositeScore = ConfigTesterEngine.computeCompositeScore(null, lat, 1.0),
                                            dpiLabel = p.item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                            rowState = TesterRowState.ALIVE,
                                            workerSlot = null
                                        )
                                    }
                                    else -> TesterResult(
                                        profileId = p.item.profileId,
                                        name = p.item.name,
                                        protocol = p.item.protocol,
                                        outboundTag = p.outboundTag,
                                        alive = false,
                                        livenessError = probeRes.exceptionOrNull()?.message ?: "Probe failed",
                                        dpiLabel = p.item.dpiEvasion?.takeIf { it.isActive }?.summaryLabel(),
                                        rowState = TesterRowState.DEAD,
                                        workerSlot = null
                                    )
                                }
                                completedCh.send(CompletedLiveness(p, result))
                            }
                        }
                    }
                }

                try {
                    fillAvailableSlots(checkThermal = false)
                    while (inFlight.isNotEmpty() && coroutineContext.isActive) {
                        val doneBatch = ArrayList<CompletedLiveness>(workerCount)
                        doneBatch.add(completedCh.receive())
                        while (true) {
                            val extra = completedCh.tryReceive().getOrNull() ?: break
                            doneBatch.add(extra)
                        }

                        val tagsToRemove = ArrayList<String>(doneBatch.size)
                        for (done in doneBatch) {
                            inFlight.remove(done.prepared.slotIdx)
                            jobs.remove(done.prepared.slotIdx)
                            tagsToRemove.add(done.prepared.outboundTag)
                            bytesUsed.addAndGet(TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG)
                            resultsMap[done.prepared.item.profileId] = done.result
                            val count = completedLiveness.incrementAndGet()
                            val elapsedNow = nowMs() - startedAtMs
                            throttler.maybeEmit(
                                TesterProgress(
                                    stage = TesterStage.LIVENESS,
                                    completed = count,
                                    total = items.size,
                                    aliveCount = aliveCount.get(),
                                    speedCompleted = 0,
                                    speedTotal = 0,
                                    bytesUsed = bytesUsed.get(),
                                    activeWorkers = (inFlight.size + 1).coerceAtLeast(1),
                                    elapsedMs = elapsedNow,
                                    etaMs = ConfigTesterEngine.estimateEtaMs(
                                        completed = count,
                                        total = items.size,
                                        elapsedMs = elapsedNow
                                    ),
                                    currentResults = orderedRankedSnapshot()
                                )
                            )
                        }

                        withContext(NonCancellable) {
                            apiCalls.incrementAndGet()
                            runCatching {
                                apiClient.removeOutboundsBatch(
                                    apiPort = apiPort,
                                    outboundTags = tagsToRemove,
                                    timeoutSec = options.grpcTimeoutSec
                                )
                            }
                        }
                        for (done in doneBatch) {
                            freeSlots.addLast(done.prepared.slotIdx)
                        }
                        if (pending.isNotEmpty() && coroutineContext.isActive) {
                            fillAvailableSlots(checkThermal = true)
                        }
                    }
                } finally {
                    jobs.values.forEach { it.cancel() }
                    val remainingTags = inFlight.values.map { it.outboundTag }
                    inFlight.clear()
                    completedCh.close()
                    if (remainingTags.isNotEmpty()) {
                        withContext(NonCancellable) {
                            apiCalls.incrementAndGet()
                            runCatching {
                                apiClient.removeOutboundsBatch(
                                    apiPort = apiPort,
                                    outboundTags = remainingTags,
                                    timeoutSec = options.grpcTimeoutSec
                                )
                            }
                        }
                    }
                }
            }

            // Accuracy pass: quick median-of-3 latency retest on top-3 alive before Stage 2 ranking.
            val itemById = items.associateBy { it.profileId }
            val stage2BudgetUsed = AtomicLong(0L)
            val stage2BudgetCap = options.stage2TotalMaxBytes.coerceAtLeast(0L)
            val initialTopAlive = resultsMap.values
                .filter { it.alive && it.latencyMs != null && it.latencyMs > 0L }
                .sortedBy { it.latencyMs }
            if (options.speedTopK > 0 && stage2BudgetCap > 0L &&
                options.retestTopK > 0 && options.retestSamples > 1 &&
                initialTopAlive.isNotEmpty() && coroutineContext.isActive
            ) {
                val retestCandidates = initialTopAlive.take(options.retestTopK)
                val extraProbes = (options.retestSamples - 1).coerceAtLeast(1)
                val slotPoolCount = workerCount.coerceAtMost(retestCandidates.size).coerceAtLeast(1)
                coroutineScope {
                    val slotCh = Channel<Int>(capacity = slotPoolCount)
                    for (s in 0 until slotPoolCount) slotCh.trySend(s)
                    val retestJobs = ArrayList<Job>(retestCandidates.size)
                    for (candidate in retestCandidates) {
                        val item = itemById[candidate.profileId] ?: continue
                        val slotIdx = slotCh.receive()
                        val outboundTag = ConfigTesterEngine.workerOutboundTag(slotIdx)
                        val outRes = XrayConfigBuilder.buildOutboundForTester(
                            rawUriOrJson = item.rawUriOrJson,
                            outboundTag = outboundTag,
                            dpiEvasion = item.dpiEvasion,
                            dpiTuning = options.dpiTuning
                        )
                        if (outRes.isFailure) {
                            slotCh.trySend(slotIdx)
                            continue
                        }
                        retestJobs.add(launch(ioDispatcher) {
                            try {
                                apiCalls.incrementAndGet()
                                val added = apiClient.addOutbound(apiPort, outRes.getOrThrow().toString(), options.grpcTimeoutSec)
                                if (added.isFailure) return@launch
                                try {
                                    val samples = ArrayList<Long>(options.retestSamples)
                                    candidate.latencyMs?.takeIf { it > 0L }?.let { samples.add(it) }
                                    var attempts = 1
                                    for (i in 0 until extraProbes) {
                                        if (!isActive) break
                                        attempts++
                                        val res = withTimeoutOrNull(options.pingTimeoutMs) {
                                            probeDriver.probeLatency(workerPorts[slotIdx], options.testUrl, options.pingTimeoutMs)
                                        }
                                        bytesUsed.addAndGet(TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG)
                                        val ms = res?.getOrNull()
                                        if (ms != null && ms > 0L) {
                                            samples.add(ms)
                                        }
                                    }
                                    val medLat = ConfigTesterEngine.median(samples) ?: candidate.latencyMs
                                    val stab = if (attempts > 0) samples.size.toDouble() / attempts.toDouble() else candidate.stabilityRatio
                                    resultsMap[candidate.profileId] = candidate.copy(
                                        latencyMs = medLat,
                                        stabilityRatio = stab,
                                        compositeScore = ConfigTesterEngine.computeCompositeScore(null, medLat, stab),
                                        rowState = TesterRowState.ALIVE,
                                        workerSlot = null
                                    )
                                } finally {
                                    withContext(NonCancellable) {
                                        apiCalls.incrementAndGet()
                                        runCatching { apiClient.removeOutbound(apiPort, outboundTag, options.grpcTimeoutSec) }
                                    }
                                }
                            } finally {
                                slotCh.trySend(slotIdx)
                            }
                        })
                    }
                    retestJobs.forEach { it.join() }
                    slotCh.close()
                }
            }

            // Phase 2: Speed test ONLY top K (default 5) alive configs by retested median latency, sliding window, 10MB cap
            val topAlive = resultsMap.values
                .filter { it.alive && it.latencyMs != null && it.latencyMs > 0L }
                .sortedBy { it.latencyMs }
                .take(options.speedTopK.coerceAtLeast(0))

            if (topAlive.isNotEmpty() && stage2BudgetCap > 0L && coroutineContext.isActive) {
                val speedCompleted = AtomicInteger(0)

                data class PreparedSpeed(
                    val slotIdx: Int,
                    val outboundTag: String,
                    val socksPort: Int,
                    val baseResult: TesterResult,
                    val item: TesterConfigItem,
                    val outboundJson: String
                )

                data class CompletedSpeed(
                    val prepared: PreparedSpeed,
                    val result: TesterResult
                )

                coroutineScope {
                    val pending = ArrayDeque(topAlive)
                    val freeSlots = ArrayDeque((0 until workerCount).toList())
                    val inFlight = HashMap<Int, PreparedSpeed>(workerCount)
                    val jobs = HashMap<Int, Job>(workerCount)
                    val completedCh = Channel<CompletedSpeed>(capacity = workerCount)

                    suspend fun fillSpeedSlots(checkThermal: Boolean) {
                        while (pending.isNotEmpty() && freeSlots.isNotEmpty() &&
                            stage2BudgetUsed.get() < stage2BudgetCap && coroutineContext.isActive
                        ) {
                            if (checkThermal) {
                                waitIfOverheated(
                                    itemsTotal = items.size,
                                    completed = items.size,
                                    aliveCount = aliveCount.get(),
                                    speedCompleted = speedCompleted.get(),
                                    speedTotal = topAlive.size,
                                    bytesUsed = bytesUsed.get(),
                                    startedAtMs = startedAtMs,
                                    resultsMap = resultsMap,
                                    throttler = throttler
                                )
                                if (!coroutineContext.isActive) break
                            }
                            val preparedSpeed = ArrayList<PreparedSpeed>(freeSlots.size)
                            while (pending.isNotEmpty() && freeSlots.isNotEmpty()) {
                                val slotIdx = freeSlots.removeFirst()
                                val candidate = pending.removeFirst()
                                val item = itemById[candidate.profileId]
                                if (item == null) {
                                    freeSlots.addLast(slotIdx)
                                    continue
                                }
                                val outboundTag = ConfigTesterEngine.workerOutboundTag(slotIdx)
                                val outRes = XrayConfigBuilder.buildOutboundForTester(
                                    rawUriOrJson = item.rawUriOrJson,
                                    outboundTag = outboundTag,
                                    dpiEvasion = item.dpiEvasion,
                                    dpiTuning = options.dpiTuning
                                )
                                if (outRes.isSuccess) {
                                    preparedSpeed.add(
                                        PreparedSpeed(
                                            slotIdx = slotIdx,
                                            outboundTag = outboundTag,
                                            socksPort = workerPorts[slotIdx],
                                            baseResult = candidate,
                                            item = item,
                                            outboundJson = outRes.getOrThrow().toString()
                                        )
                                    )
                                } else {
                                    freeSlots.addLast(slotIdx)
                                }
                            }
                            if (preparedSpeed.isEmpty()) break

                            val addedSpeed = ArrayList<PreparedSpeed>(preparedSpeed.size)
                            apiCalls.incrementAndGet()
                            val batchAdd = apiClient.addOutboundsBatchDetailed(
                                apiPort = apiPort,
                                outboundJsons = preparedSpeed.map { it.outboundJson },
                                timeoutSec = options.grpcTimeoutSec
                            )
                            if (batchAdd.allOk) {
                                addedSpeed.addAll(preparedSpeed)
                            } else if (batchAdd.items.isNotEmpty()) {
                                val byIdx = batchAdd.items.associateBy { it.index }
                                for ((idx, ps) in preparedSpeed.withIndex()) {
                                    if (byIdx[idx]?.ok == true) {
                                        addedSpeed.add(ps)
                                    } else {
                                        freeSlots.addLast(ps.slotIdx)
                                    }
                                }
                            } else {
                                for (ps in preparedSpeed) {
                                    apiCalls.incrementAndGet()
                                    val singleRes = apiClient.addOutbound(apiPort, ps.outboundJson, options.grpcTimeoutSec)
                                    if (singleRes.isSuccess) {
                                        addedSpeed.add(ps)
                                    } else {
                                        freeSlots.addLast(ps.slotIdx)
                                    }
                                }
                            }

                            for (ps in addedSpeed) {
                                inFlight[ps.slotIdx] = ps
                                resultsMap[ps.item.profileId] = ps.baseResult.copy(
                                    outboundTag = ps.outboundTag,
                                    rowState = TesterRowState.SPEED_TESTING,
                                    workerSlot = ps.slotIdx + 1
                                )
                                throttler.maybeEmit(
                                    TesterProgress(
                                        stage = TesterStage.SPEED,
                                        completed = items.size,
                                        total = items.size,
                                        aliveCount = aliveCount.get(),
                                        speedCompleted = speedCompleted.get(),
                                        speedTotal = topAlive.size,
                                        bytesUsed = bytesUsed.get(),
                                        activeWorkers = inFlight.size,
                                        elapsedMs = nowMs() - startedAtMs,
                                        etaMs = ConfigTesterEngine.estimateEtaMs(
                                            completed = speedCompleted.get(),
                                            total = topAlive.size,
                                            elapsedMs = nowMs() - startedAtMs
                                        ),
                                        currentResults = orderedRankedSnapshot()
                                    )
                                )
                                jobs[ps.slotIdx] = launch(ioDispatcher) {
                                    val samples = ArrayList<Long>(options.speedSamples)
                                    var downloadedTotal = 0L
                                    var attempted = 0
                                    for (i in 0 until options.speedSamples.coerceAtLeast(1)) {
                                        if (!isActive) break
                                        var reserved = 0L
                                        while (true) {
                                            val used = stage2BudgetUsed.get()
                                            val remaining = stage2BudgetCap - used
                                            if (remaining <= 0L) {
                                                reserved = 0L
                                                break
                                            }
                                            val want = options.speedMaxBytes.coerceAtMost(remaining)
                                            if (stage2BudgetUsed.compareAndSet(used, used + want)) {
                                                reserved = want
                                                break
                                            }
                                        }
                                        if (reserved <= 0L) break
                                        attempted++
                                        var actualDownloaded = 0L
                                        try {
                                            val res = withTimeoutOrNull(options.speedTimeoutMs + 500L) {
                                                probeDriver.probeSpeed(
                                                    socksPort = ps.socksPort,
                                                    speedTestUrl = options.speedTestUrl,
                                                    timeoutMs = options.speedTimeoutMs,
                                                    maxBytes = reserved
                                                )
                                            }
                                            val ok = res?.getOrNull()
                                            if (ok != null && ok.bytesDownloaded > 0) {
                                                actualDownloaded = ok.bytesDownloaded.toLong()
                                                samples.add(ok.kbPerSec)
                                                downloadedTotal += actualDownloaded
                                                bytesUsed.addAndGet(actualDownloaded)
                                            }
                                        } finally {
                                            val refund = reserved - actualDownloaded
                                            if (refund != 0L) {
                                                stage2BudgetUsed.addAndGet(-refund)
                                            }
                                        }
                                    }
                                    val medianKbps = ConfigTesterEngine.median(samples)
                                    val stability = if (attempted > 0) samples.size.toDouble() / attempted.toDouble() else 0.0
                                    val composite = ConfigTesterEngine.computeCompositeScore(
                                        medianSpeedKbps = medianKbps,
                                        latencyMs = ps.baseResult.latencyMs,
                                        stabilityRatio = stability
                                    )
                                    val updated = ps.baseResult.copy(
                                        outboundTag = ps.outboundTag,
                                        speedSamplesKbps = samples,
                                        medianSpeedKbps = medianKbps,
                                        bytesDownloaded = downloadedTotal,
                                        stabilityRatio = stability,
                                        compositeScore = composite,
                                        rowState = TesterRowState.DONE,
                                        workerSlot = null
                                    )
                                    completedCh.send(CompletedSpeed(ps, updated))
                                }
                            }
                        }
                    }

                    try {
                        fillSpeedSlots(checkThermal = true)
                        while (inFlight.isNotEmpty() && coroutineContext.isActive) {
                            val doneBatch = ArrayList<CompletedSpeed>(workerCount)
                            doneBatch.add(completedCh.receive())
                            while (true) {
                                val extra = completedCh.tryReceive().getOrNull() ?: break
                                doneBatch.add(extra)
                            }

                            val tagsToRemove = ArrayList<String>(doneBatch.size)
                            for (done in doneBatch) {
                                inFlight.remove(done.prepared.slotIdx)
                                jobs.remove(done.prepared.slotIdx)
                                tagsToRemove.add(done.prepared.outboundTag)
                                resultsMap[done.prepared.item.profileId] = done.result
                                val sDone = speedCompleted.incrementAndGet()
                                throttler.maybeEmit(
                                    TesterProgress(
                                        stage = TesterStage.SPEED,
                                        completed = items.size,
                                        total = items.size,
                                        aliveCount = aliveCount.get(),
                                        speedCompleted = sDone,
                                        speedTotal = topAlive.size,
                                        bytesUsed = bytesUsed.get(),
                                        activeWorkers = (inFlight.size + 1).coerceAtLeast(1),
                                        elapsedMs = nowMs() - startedAtMs,
                                        etaMs = ConfigTesterEngine.estimateEtaMs(
                                            completed = sDone,
                                            total = topAlive.size,
                                            elapsedMs = nowMs() - startedAtMs
                                        ),
                                        currentResults = orderedRankedSnapshot()
                                    )
                                )
                            }

                            withContext(NonCancellable) {
                                apiCalls.incrementAndGet()
                                runCatching {
                                    apiClient.removeOutboundsBatch(
                                        apiPort = apiPort,
                                        outboundTags = tagsToRemove,
                                        timeoutSec = options.grpcTimeoutSec
                                    )
                                }
                            }
                            for (done in doneBatch) {
                                freeSlots.addLast(done.prepared.slotIdx)
                            }
                            if (pending.isNotEmpty() && stage2BudgetUsed.get() < stage2BudgetCap && coroutineContext.isActive) {
                                fillSpeedSlots(checkThermal = true)
                            }
                        }
                    } finally {
                        jobs.values.forEach { it.cancel() }
                        val remainingTags = inFlight.values.map { it.outboundTag }
                        inFlight.clear()
                        completedCh.close()
                        if (remainingTags.isNotEmpty()) {
                            withContext(NonCancellable) {
                                apiCalls.incrementAndGet()
                                runCatching {
                                    apiClient.removeOutboundsBatch(
                                        apiPort = apiPort,
                                        outboundTags = remainingTags,
                                        timeoutSec = options.grpcTimeoutSec
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        } finally {
            gcController.restorePrevious()
            runCatching { (apiClient as? java.io.Closeable)?.close() }
            hostLifecycle.stopHost()
            val isCancelledFinal = cancelled || !coroutineContext.isActive
            for ((id, r) in resultsMap) {
                val finalizedState = when {
                    r.rowState == TesterRowState.SPEED_TESTING -> if (r.alive) TesterRowState.DONE else TesterRowState.DEAD
                    r.rowState == TesterRowState.TESTING -> if (isCancelledFinal) TesterRowState.QUEUED else TesterRowState.DEAD
                    r.rowState == TesterRowState.ALIVE && !isCancelledFinal -> TesterRowState.DONE
                    else -> r.rowState
                }
                if (finalizedState != r.rowState || r.workerSlot != null) {
                    resultsMap[id] = r.copy(rowState = finalizedState, workerSlot = null)
                }
            }
            val ranked = orderedRankedSnapshot()
            val completedFinal = resultsMap.values.count {
                it.rowState == TesterRowState.ALIVE || it.rowState == TesterRowState.DONE || it.rowState == TesterRowState.DEAD
            }
            throttler.maybeEmit(
                TesterProgress(
                    stage = if (isCancelledFinal) TesterStage.CANCELLED else TesterStage.DONE,
                    completed = completedFinal,
                    total = items.size,
                    aliveCount = resultsMap.values.count { it.alive },
                    speedCompleted = resultsMap.values.count { it.speedSamplesKbps.isNotEmpty() },
                    speedTotal = resultsMap.values.count { it.alive }.coerceAtMost(options.speedTopK),
                    bytesUsed = bytesUsed.get(),
                    activeWorkers = 0,
                    elapsedMs = nowMs() - startedAtMs,
                    etaMs = null,
                    currentResults = ranked
                ),
                force = true
            )
        }

        val finalRanked = orderedRankedSnapshot()
        val reportedSpawns = (apiClient as? PersistentXrayApiClient)?.spawnCount ?: apiCalls.get()
        val firstApiErr = (apiClient as? PersistentXrayApiClient)?.firstFailureReason
        val elapsedMs = nowMs() - startedAtMs
        val aliveFinal = finalRanked.count { it.alive }
        DiagnosticsLog.record(
            "Xray",
            "Tester summary: alive=$aliveFinal/${items.size}, apiSpawns=$reportedSpawns, apiCalls=${apiCalls.get()}, firstApiError=${firstApiErr ?: "none"}, bytes=${bytesUsed.get()}, elapsedMs=$elapsedMs"
        )
        return TesterRunOutcome(
            cancelled = cancelled || !coroutineContext.isActive,
            results = finalRanked,
            totalInput = items.size + duplicatesRemoved,
            uniqueTested = resultsMap.size,
            duplicatesRemoved = duplicatesRemoved,
            bytesUsed = bytesUsed.get(),
            elapsedMs = elapsedMs,
            apiCalls = apiCalls.get(),
            apiSpawns = reportedSpawns,
            firstApiError = firstApiErr
        )
    }

    private suspend fun waitIfOverheated(
        itemsTotal: Int,
        completed: Int,
        aliveCount: Int,
        speedCompleted: Int,
        speedTotal: Int,
        bytesUsed: Long,
        startedAtMs: Long,
        resultsMap: ConcurrentHashMap<String, TesterResult>,
        throttler: ProgressThrottler
    ) {
        if (!thermalGuard.isSevere()) return
        throttler.maybeEmit(
            TesterProgress(
                stage = TesterStage.COOLING,
                completed = completed,
                total = itemsTotal,
                aliveCount = aliveCount,
                speedCompleted = speedCompleted,
                speedTotal = speedTotal,
                bytesUsed = bytesUsed,
                activeWorkers = 0,
                elapsedMs = nowMs() - startedAtMs,
                currentResults = ConfigTesterEngine.rankResults(resultsMap.values.toList())
            ),
            force = true
        )
        thermalGuard.awaitCooling()
    }
}

package io.aethervpn.android.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class ConfigTesterTest {

    private fun sampleVless(host: String, remark: String = "cfg"): String =
        "vless://11111111-1111-1111-1111-111111111111@$host:443?encryption=none&security=tls&type=ws&path=%2Fws#$remark"

    private fun profile(id: String, name: String, raw: String, dpi: DialDesyncConfig? = null) =
        SingBoxProfile(
            id = id,
            name = name,
            protocol = "VLESS",
            rawUriOrJson = raw,
            dialDesync = dpi
        )

    @Test
    fun workerChoiceBoundsAndDefaultAndGcNormalization() {
        assertEquals(8, ConfigTesterEngine.DEFAULT_WORKERS)
        assertEquals(1, ConfigTesterEngine.MIN_WORKERS)
        assertEquals(16, ConfigTesterEngine.MAX_WORKERS)
        assertEquals(1, ConfigTesterEngine.clampTesterWorkers(0))
        assertEquals(1, ConfigTesterEngine.clampTesterWorkers(-5))
        assertEquals(8, ConfigTesterEngine.clampTesterWorkers(8))
        assertEquals(12, ConfigTesterEngine.clampTesterWorkers(12))
        assertEquals(16, ConfigTesterEngine.clampTesterWorkers(16))
        assertEquals(16, ConfigTesterEngine.clampTesterWorkers(99))

        assertEquals(0, ConfigTesterEngine.computeAdaptiveWorkers(8, 0))
        assertEquals(3, ConfigTesterEngine.computeAdaptiveWorkers(8, 3))
        assertEquals(12, ConfigTesterEngine.computeAdaptiveWorkers(12, 100))
        assertEquals(16, ConfigTesterEngine.computeAdaptiveWorkers(32, 100))
        assertEquals(1, ConfigTesterEngine.computeAdaptiveWorkers(0, 10))

        assertEquals(100, ConfigTesterEngine.DEFAULT_GC_PERCENT)
        assertEquals(listOf(50, 100, 150, 200), ConfigTesterEngine.GC_PERCENT_OPTIONS)
        assertEquals(50, ConfigTesterEngine.normalizeGcPercent(50))
        assertEquals(100, ConfigTesterEngine.normalizeGcPercent(100))
        assertEquals(150, ConfigTesterEngine.normalizeGcPercent(150))
        assertEquals(200, ConfigTesterEngine.normalizeGcPercent(200))
        assertEquals(100, ConfigTesterEngine.normalizeGcPercent(75))
        assertEquals(100, ConfigTesterEngine.normalizeGcPercent(-1))
    }

    @Test
    fun dedupeRemovesIdenticalUrisRegardlessOfRemarkButKeepsDifferentDpi() {
        val decoyA = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "auto.chatgpt.com")
        val decoyB = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
        val profiles = listOf(
            profile("1", "Server A", sampleVless("a.example.com", "r1")),
            profile("2", "Server A Copy", sampleVless("a.example.com", "r2")),
            profile("3", "Server A Decoy", sampleVless("a.example.com", "r3"), dpi = decoyA),
            profile("4", "Server A Decoy DNS", sampleVless("a.example.com", "r4"), dpi = decoyB),
            profile("5", "Legacy Hysteria2", "hysteria2://pw@h.example.com:443#hy2")
        )
        val res = ConfigTesterEngine.dedupeConfigs(profiles, SingBoxProfileStoreState(profiles = profiles))
        assertEquals(3, res.uniqueItems.size)
        assertEquals(1, res.duplicatesRemoved)
        assertEquals(listOf("1", "3", "4"), res.uniqueItems.map { it.profileId })
    }

    @Test
    fun rankingUsesCompositeScoreNotSpeedAlone() {
        val fastButUnstableHighLat = TesterResult(
            profileId = "fast-bad",
            name = "Fast HighLat",
            protocol = "VLESS",
            outboundTag = "t1",
            alive = true,
            latencyMs = 900L,
            medianSpeedKbps = 4_000L,
            stabilityRatio = 0.33,
            compositeScore = ConfigTesterEngine.computeCompositeScore(4_000L, 900L, 0.33)
        )
        val balancedLowLat = TesterResult(
            profileId = "balanced",
            name = "Balanced",
            protocol = "VLESS",
            outboundTag = "t2",
            alive = true,
            latencyMs = 80L,
            medianSpeedKbps = 3_000L,
            stabilityRatio = 1.0,
            compositeScore = ConfigTesterEngine.computeCompositeScore(3_000L, 80L, 1.0)
        )
        val dead = TesterResult(
            profileId = "dead",
            name = "Dead",
            protocol = "VLESS",
            outboundTag = "t3",
            alive = false,
            livenessError = "Timeout"
        )
        val ranked = ConfigTesterEngine.rankResults(listOf(dead, fastButUnstableHighLat, balancedLowLat))
        assertEquals("balanced", ranked[0].profileId)
        assertEquals(1, ranked[0].rank)
        assertEquals("fast-bad", ranked[1].profileId)
        assertEquals(2, ranked[1].rank)
        assertEquals("dead", ranked[2].profileId)
        assertEquals(3, ranked[2].rank)
    }

    @Test
    fun medianAndDataEstimateAreAccurate() {
        assertNull(ConfigTesterEngine.median(emptyList()))
        assertEquals(200L, ConfigTesterEngine.median(listOf(500L, 100L, 200L)))
        assertEquals(250L, ConfigTesterEngine.median(listOf(500L, 100L, 200L, 300L)))

        val est = ConfigTesterEngine.estimateDataUsage(totalConfigs = 50, uniqueConfigs = 40)
        assertEquals(10, est.duplicatesRemoved)
        assertEquals(10, est.stage2Candidates)
        assertEquals(8, est.workers)
        val expectedMax = 40L * TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG + 10L * 3L * 1024L * 1024L * 3L
        assertEquals(expectedMax, est.estimatedMaxBytes)
        assertTrue(est.estimatedTypicalBytes in 1 until est.estimatedMaxBytes)
        assertTrue(est.formatLabel().contains("MB"))
    }

    @Test
    fun testerHostAndOutboundConfigsAreLoopSafeAndCarryDpiEvasion() {
        val hostJson = ConfigTesterEngine.buildTesterHostConfigJson(
            apiPort = 19000,
            workerPorts = listOf(19001, 19002),
            logLevel = "warn"
        )
        val host = JSONObject(hostJson)
        val apiServices = host.getJSONObject("api").getJSONArray("services")
        val serviceNames = (0 until apiServices.length()).map { apiServices.getString(it) }
        assertTrue(serviceNames.contains("HandlerService"))
        assertTrue(serviceNames.contains("RoutingService"))
        // 1 api-in + 2 worker SOCKS inbounds
        assertEquals(3, host.getJSONArray("inbounds").length())

        val decoy = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
        val forcedFragTuning = DpiEvasionTuningParams(forceStrategy = "frag")
        val outRes = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = sampleVless("edge.example.com"),
            outboundTag = ConfigTesterEngine.uniqueOutboundTag("run12345", 0, 1),
            dpiEvasion = decoy,
            dpiTuning = forcedFragTuning
        )
        assertTrue(outRes.isSuccess)
        val out = outRes.getOrThrow()
        assertEquals("t-run12345-w0-1", out.getString("tag"))
        val sockopt = out.getJSONObject("streamSettings").getJSONObject("sockopt")
        val spec = sockopt.getString("dpiEvasion")
        assertTrue("Expected decoy spec, got $spec", spec.contains("chatgpt.com"))
        assertFalse("frag must be escalation-only in tester", spec.contains("force_strategy=frag"))

        // TUN / loopback addresses must be rejected to prevent routing loops.
        val tunLoopRes = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = sampleVless("198.18.0.1"),
            outboundTag = "t-loop"
        )
        assertTrue(tunLoopRes.isFailure)
        val loopbackRes = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = sampleVless("127.0.0.1"),
            outboundTag = "t-local"
        )
        assertTrue(loopbackRes.isFailure)

        // Unique outbound tags never collide across workers or sequences.
        assertNotEquals(
            ConfigTesterEngine.uniqueOutboundTag("abcd1234", 0, 1),
            ConfigTesterEngine.uniqueOutboundTag("abcd1234", 0, 2)
        )
    }

    @Test
    fun runnerIsolatesFailuresRespectsTimeoutAndTopTenSpeedCapWithZeroLeaks() = runBlocking {
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()
        val activeRules = ConcurrentHashMap.newKeySet<String>()
        val hostStopped = AtomicBoolean(false)
        val hostStartCount = AtomicInteger(0)
        val speedProbedCount = AtomicInteger(0)
        val apiTimeouts = Collections.synchronizedList(ArrayList<Int>())
        val maxConcurrent = AtomicInteger(0)
        val currentConcurrent = AtomicInteger(0)

        val items = (1..14).map { i ->
            val raw = if (i == 13) "not-a-valid-uri" else sampleVless("s$i.example.com", "S$i")
            TesterConfigItem(
                profileId = "p$i",
                name = "Server $i",
                protocol = "VLESS",
                rawUriOrJson = raw,
                dedupeKey = "k$i"
            )
        }
        val tagToHost = ConcurrentHashMap<String, String>()
        val ruleToOutbound = ConcurrentHashMap<String, String>()
        val portToRule = ConcurrentHashMap<Int, String>()
        val allocatedPorts = (21000..21020).toList()
        allocatedPorts.drop(1).forEachIndexed { idx, p ->
            portToRule[p] = ConfigTesterEngine.workerRuleTag(idx)
        }

        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(
                    apiPort: Int,
                    workerPorts: List<Int>,
                    logLevel: String,
                    gcPercent: Int
                ): Result<Unit> {
                    hostStartCount.incrementAndGet()
                    return Result.success(Unit)
                }

                override fun stopHost() {
                    hostStopped.set(true)
                }
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
                    apiTimeouts.add(timeoutSec)
                    val obj = JSONObject(outboundJson)
                    val tag = obj.getString("tag")
                    val host = obj.getJSONObject("settings").getString("address")
                    if (host == "s12.example.com") {
                        return Result.failure(IllegalStateException("Simulated AddOutbound error"))
                    }
                    activeOutbounds.add(tag)
                    tagToHost[tag] = host
                    return Result.success(Unit)
                }

                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
                    apiTimeouts.add(timeoutSec)
                    activeOutbounds.remove(outboundTag)
                    return Result.success(Unit)
                }

                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit> {
                    apiTimeouts.add(timeoutSec)
                    val obj = JSONObject(ruleJson)
                    val rTag = obj.getString("ruleTag")
                    val oTag = obj.getString("outboundTag")
                    activeRules.add(rTag)
                    ruleToOutbound[rTag] = oTag
                    return Result.success(Unit)
                }

                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit> {
                    apiTimeouts.add(timeoutSec)
                    activeRules.remove(ruleTag)
                    return Result.success(Unit)
                }
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    val cur = currentConcurrent.incrementAndGet()
                    maxConcurrent.updateAndGet { prev -> maxOf(prev, cur) }
                    try {
                        val ruleTag = portToRule[socksPort]
                        val oTag = ruleTag?.let { ruleToOutbound[it] }
                        val host = oTag?.let { tagToHost[it] }.orEmpty()
                        if (host == "s14.example.com") {
                            delay(timeoutMs + 200L) // trigger per-config ping timeout
                            return Result.success(9999L)
                        }
                        delay(15L)
                        val idx = host.removePrefix("s").removeSuffix(".example.com").toLongOrNull() ?: 50L
                        return Result.success(idx * 20L)
                    } finally {
                        currentConcurrent.decrementAndGet()
                    }
                }

                override suspend fun probeSpeed(
                    socksPort: Int,
                    speedTestUrl: String,
                    timeoutMs: Long,
                    maxBytes: Long
                ): Result<SpeedProbeResult> {
                    speedProbedCount.incrementAndGet()
                    assertTrue(maxBytes <= TesterOptions.DEFAULT_SPEED_MAX_BYTES)
                    assertTrue(timeoutMs <= TesterOptions.DEFAULT_SPEED_TIMEOUT_MS)
                    return Result.success(
                        SpeedProbeResult(bytesDownloaded = 1024 * 1024, elapsedMs = 500L, kbPerSec = 2048L)
                    )
                }
            },
            portAllocator = { n -> Result.success(allocatedPorts.take(n)) }
        )

        val options = TesterOptions(
            maxWorkers = 8,
            pingTimeoutMs = 250L,
            speedTopK = 10,
            speedTimeoutMs = 5_000L,
            speedMaxBytes = 3L * 1024L * 1024L,
            speedSamples = 2,
            grpcTimeoutSec = 3
        )
        val outcome = runner.run(items, options)

        assertFalse(outcome.cancelled)
        assertNull(outcome.error)
        assertEquals("Single Xray instance only (no restart)", 1, hostStartCount.get())
        assertTrue("Host must be stopped after run", hostStopped.get())
        assertTrue("No leaked outbounds: $activeOutbounds", activeOutbounds.isEmpty())
        assertTrue("No leaked rules: $activeRules", activeRules.isEmpty())
        assertTrue("All gRPC calls must carry timeout", apiTimeouts.all { it == 3 })
        assertTrue("Worker concurrency capped at 8, got ${maxConcurrent.get()}", maxConcurrent.get() <= 8)
        assertEquals("Stage 2 must test only top 10 alive × 2 samples", 20, speedProbedCount.get())
        assertEquals(14, outcome.results.size)
        // s12 (AddOutbound fail), s13 (invalid URI), s14 (timeout) must be dead
        assertEquals(11, outcome.results.count { it.alive })
        assertEquals(3, outcome.results.count { !it.alive })
        assertNotNull(outcome.best)
        assertEquals("p1", outcome.best?.profileId)
    }

    @Test
    fun runnerCancelStopsAndCleansUpAndRestoresGc() = runBlocking {
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()
        val activeRules = ConcurrentHashMap.newKeySet<String>()
        val hostStopped = AtomicBoolean(false)
        val observedHostGc = AtomicInteger(-1)
        val gcController = TesterSubprocessGcController(defaultGcPercent = 100)

        val items = (1..12).map { i ->
            TesterConfigItem("p$i", "S$i", "VLESS", sampleVless("c$i.example.com"), "k$i")
        }
        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(
                    apiPort: Int,
                    workerPorts: List<Int>,
                    logLevel: String,
                    gcPercent: Int
                ): Result<Unit> {
                    observedHostGc.set(gcPercent)
                    return Result.success(Unit)
                }
                override fun stopHost() {
                    hostStopped.set(true)
                }
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
                    activeOutbounds.add(JSONObject(outboundJson).getString("tag"))
                    return Result.success(Unit)
                }
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
                    activeOutbounds.remove(outboundTag)
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit> {
                    activeRules.add(JSONObject(ruleJson).getString("ruleTag"))
                    return Result.success(Unit)
                }
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit> {
                    activeRules.remove(ruleTag)
                    return Result.success(Unit)
                }
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    // During active run, GC must reflect the tester-only selection.
                    assertEquals(150, gcController.activeGcPercent)
                    delay(5_000L)
                    return Result.success(100L)
                }
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.failure<SpeedProbeResult>(IllegalStateException("Should not reach stage 2"))
            },
            portAllocator = { n -> Result.success((22000 until 22000 + n).toList()) },
            gcController = gcController
        )

        var caughtCancel = false
        val job = launch {
            try {
                runner.run(items, TesterOptions(maxWorkers = 4, gcPercent = 150, pingTimeoutMs = 6_000L))
            } catch (_: CancellationException) {
                caughtCancel = true
            }
        }
        delay(120L)
        job.cancel()
        job.join()

        assertTrue("Cancellation must propagate", caughtCancel)
        assertTrue("Host must stop on cancel", hostStopped.get())
        assertEquals(150, observedHostGc.get())
        assertEquals("GC must restore to previous value on cancel", 100, gcController.activeGcPercent)
        assertNull("GC previous marker must clear after restore", gcController.previousGcPercent)
        assertTrue("No leaked outbounds after cancel: $activeOutbounds", activeOutbounds.isEmpty())
        assertTrue("No leaked rules after cancel: $activeRules", activeRules.isEmpty())
    }
}

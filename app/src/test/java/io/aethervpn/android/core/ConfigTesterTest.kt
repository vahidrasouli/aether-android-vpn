package io.aethervpn.android.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
    fun workerChoiceBoundsAndDefaultsAndGcNormalization() {
        assertEquals(4, ConfigTesterEngine.DEFAULT_WORKERS)
        assertEquals(4, TesterOptions.DEFAULT_MAX_WORKERS)
        assertEquals(5, TesterOptions.DEFAULT_SPEED_TOP_K)
        assertEquals(4_000L, TesterOptions.DEFAULT_PING_TIMEOUT_MS)
        assertEquals(1, ConfigTesterEngine.MIN_WORKERS)
        assertEquals(16, ConfigTesterEngine.MAX_WORKERS)
        assertEquals(1, ConfigTesterEngine.clampTesterWorkers(0))
        assertEquals(1, ConfigTesterEngine.clampTesterWorkers(-5))
        assertEquals(4, ConfigTesterEngine.clampTesterWorkers(4))
        assertEquals(12, ConfigTesterEngine.clampTesterWorkers(12))
        assertEquals(16, ConfigTesterEngine.clampTesterWorkers(16))
        assertEquals(16, ConfigTesterEngine.clampTesterWorkers(99))

        assertEquals(0, ConfigTesterEngine.computeAdaptiveWorkers(4, 0))
        assertEquals(3, ConfigTesterEngine.computeAdaptiveWorkers(4, 3))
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
            profile("5", "Hysteria2", "hysteria2://pw@h.example.com:443#hy2"),
            profile("6", "Unsupported TUIC", "tuic://uuid:pw@t.example.com:443#tuic")
        )
        val res = ConfigTesterEngine.dedupeConfigs(profiles, SingBoxProfileStoreState(profiles = profiles))
        assertEquals(4, res.uniqueItems.size)
        assertEquals(1, res.duplicatesRemoved)
        assertEquals(listOf("1", "3", "4", "5"), res.uniqueItems.map { it.profileId })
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

        val est = ConfigTesterEngine.estimateDataUsage(totalConfigs = 143, uniqueConfigs = 133)
        assertEquals(10, est.duplicatesRemoved)
        assertEquals(5, est.stage2Candidates)
        assertEquals(4, est.workers)
        val expectedMax = 133L * TesterOptions.LIVENESS_ESTIMATED_BYTES_PER_CONFIG + TesterOptions.DEFAULT_STAGE2_TOTAL_MAX_BYTES
        assertEquals(expectedMax, est.estimatedMaxBytes)
        assertTrue(est.estimatedTypicalBytes in 1 until est.estimatedMaxBytes)
        assertTrue(est.formatLabel().contains("MB"))
        val summary = ConfigTesterEngine.formatPlainSummary(133, 4, est.estimatedMaxBytes)
        assertTrue(summary.contains("133 configs"))
        assertTrue(summary.contains("4 workers"))
        assertTrue(summary.contains("MB"))
    }

    @Test
    fun hostConfigPreCreatesPerWorkerRoutingRulesAndDropsRoutingService() {
        val hostJson = ConfigTesterEngine.buildTesterHostConfigJson(
            apiPort = 19000,
            workerPorts = listOf(19001, 19002),
            logLevel = "warn"
        )
        val host = JSONObject(hostJson)
        val apiServices = host.getJSONObject("api").getJSONArray("services")
        val serviceNames = (0 until apiServices.length()).map { apiServices.getString(it) }
        assertTrue(serviceNames.contains("HandlerService"))
        assertFalse("Pre-created static rules do not require RoutingService", serviceNames.contains("RoutingService"))
        assertEquals(3, host.getJSONArray("inbounds").length())

        val rules = host.getJSONObject("routing").getJSONArray("rules")
        val ruleTags = (0 until rules.length()).mapNotNull { rules.getJSONObject(it).optString("ruleTag").takeIf(String::isNotEmpty) }
        assertEquals(listOf("tester-rule-w0", "tester-rule-w1"), ruleTags)
        val w0Rule = rules.getJSONObject(2)
        assertEquals("tester-out-w0", w0Rule.getString("outboundTag"))

        val decoy = DialDesyncConfig(mode = DialDesyncMode.DECOY_SNI, param = "dns.auto.chatgpt.com")
        val forcedFragTuning = DpiEvasionTuningParams(forceStrategy = "frag")
        val outRes = XrayConfigBuilder.buildOutboundForTester(
            rawUriOrJson = sampleVless("edge.example.com"),
            outboundTag = ConfigTesterEngine.workerOutboundTag(0),
            dpiEvasion = decoy,
            dpiTuning = forcedFragTuning
        )
        assertTrue(outRes.isSuccess)
        val out = outRes.getOrThrow()
        assertEquals("tester-out-w0", out.getString("tag"))
        val sockopt = out.getJSONObject("streamSettings").getJSONObject("sockopt")
        val spec = sockopt.getString("dpiEvasion")
        assertTrue("Expected decoy spec, got $spec", spec.contains("chatgpt.com"))
        assertFalse("frag must be escalation-only in tester", spec.contains("force_strategy=frag"))

        // TUN / loopback addresses must be rejected to prevent routing loops.
        assertTrue(XrayConfigBuilder.buildOutboundForTester(sampleVless("198.18.0.1"), "tester-out-w0").isFailure)
        assertTrue(XrayConfigBuilder.buildOutboundForTester(sampleVless("127.0.0.1"), "tester-out-w0").isFailure)
        assertNotEquals(ConfigTesterEngine.workerOutboundTag(0), ConfigTesterEngine.workerOutboundTag(1))
    }

    @Test
    fun batchedApiCallsZeroRouteCallsAndLeakFreeCleanup() = runBlocking {
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()
        val hostStopped = AtomicBoolean(false)
        val hostStartCount = AtomicInteger(0)
        val speedProbedCount = AtomicInteger(0)
        val routeApiCalls = AtomicInteger(0)
        val batchAddCalls = AtomicInteger(0)
        val batchRemoveCalls = AtomicInteger(0)
        val apiTimeouts = Collections.synchronizedList(ArrayList<Int>())
        val tagToHost = ConcurrentHashMap<String, String>()
        val portToTag = ConcurrentHashMap<Int, String>()

        val items = (1..8).map { i ->
            TesterConfigItem("p$i", "Server $i", "VLESS", sampleVless("s$i.example.com", "S$i"), "k$i")
        }
        val allocatedPorts = (21000..21010).toList()
        allocatedPorts.drop(1).forEachIndexed { idx, p ->
            portToTag[p] = ConfigTesterEngine.workerOutboundTag(idx)
        }

        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int): Result<Unit> {
                    hostStartCount.incrementAndGet()
                    return Result.success(Unit)
                }
                override fun stopHost() {
                    hostStopped.set(true)
                }
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
                    return addOutboundsBatch(apiPort, listOf(outboundJson), timeoutSec)
                }
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    batchAddCalls.incrementAndGet()
                    apiTimeouts.add(timeoutSec)
                    for (j in outboundJsons) {
                        val obj = JSONObject(j)
                        val tag = obj.getString("tag")
                        activeOutbounds.add(tag)
                        tagToHost[tag] = obj.getJSONObject("settings").getString("address")
                    }
                    return Result.success(Unit)
                }
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
                    return removeOutboundsBatch(apiPort, listOf(outboundTag), timeoutSec)
                }
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    batchRemoveCalls.incrementAndGet()
                    apiTimeouts.add(timeoutSec)
                    outboundTags.forEach { activeOutbounds.remove(it) }
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit> {
                    routeApiCalls.incrementAndGet()
                    return Result.success(Unit)
                }
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit> {
                    routeApiCalls.incrementAndGet()
                    return Result.success(Unit)
                }
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    val tag = portToTag[socksPort]
                    val host = tag?.let { tagToHost[it] }.orEmpty()
                    val idx = host.removePrefix("s").removeSuffix(".example.com").toLongOrNull() ?: 50L
                    delay(10L)
                    return Result.success(idx * 20L)
                }
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long): Result<SpeedProbeResult> {
                    speedProbedCount.incrementAndGet()
                    return Result.success(SpeedProbeResult(1024 * 1024, 500L, 2048L))
                }
            },
            portAllocator = { n -> Result.success(allocatedPorts.take(n)) }
        )

        val outcome = runner.run(
            items = items,
            options = TesterOptions(
                maxWorkers = 4,
                speedTopK = 5,
                speedSamples = 2,
                speedMaxBytes = 1L * 1024L * 1024L,
                stage2TotalMaxBytes = 5L * 1024L * 1024L,
                grpcTimeoutSec = 3
            )
        )

        assertFalse(outcome.cancelled)
        assertNull(outcome.error)
        assertEquals(1, hostStartCount.get())
        assertTrue(hostStopped.get())
        assertEquals("Zero adrules/rmrules calls allowed", 0, routeApiCalls.get())
        assertTrue("No leaked outbounds: $activeOutbounds", activeOutbounds.isEmpty())
        assertTrue(apiTimeouts.all { it == 3 })
        // Stage-2 total cap (5MB) with 1MB downloads stops at 5 probes (never exceeds cap!).
        assertEquals("Stage 2 must stop at 5MB total cap", 5, speedProbedCount.get())
        assertNotNull(outcome.best)
        assertEquals("p1", outcome.best?.profileId)
        assertTrue(outcome.bytesUsed >= 5L * 1024L * 1024L)
    }

    @Test
    fun thermalGuardPausesBetweenBatchesAndResumesAndCancelRestoresGc() = runBlocking {
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()
        val hostStopped = AtomicBoolean(false)
        val gcController = TesterSubprocessGcController(defaultGcPercent = 100)
        val severe = AtomicBoolean(false)
        val enteredCooling = CompletableDeferred<Unit>()
        val releaseCooling = CompletableDeferred<Unit>()
        val sawCooling = AtomicBoolean(false)

        val items = (1..4).map { i ->
            TesterConfigItem("p$i", "S$i", "VLESS", sampleVless("t$i.example.com"), "k$i")
        }
        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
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
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    assertEquals(150, gcController.activeGcPercent)
                    severe.set(true)
                    delay(10L)
                    return Result.success(50L)
                }
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(512 * 1024, 500L, 1024L))
            },
            portAllocator = { n -> Result.success((22000 until 22000 + n).toList()) },
            gcController = gcController,
            thermalGuard = object : ThermalGuard {
                override fun isSevere(): Boolean = severe.get()
                override suspend fun awaitCooling() {
                    enteredCooling.complete(Unit)
                    releaseCooling.await()
                }
            }
        )

        val runDeferred = launch {
            val outcome = runner.run(
                items = items,
                options = TesterOptions(maxWorkers = 2, gcPercent = 150, speedTopK = 0),
                onProgress = { p -> if (p.stage == TesterStage.COOLING) sawCooling.set(true) }
            )
            assertFalse(outcome.cancelled)
        }
        enteredCooling.await()
        assertTrue("Thermal guard must emit COOLING stage when severe", sawCooling.get())
        severe.set(false)
        releaseCooling.complete(Unit)
        runDeferred.join()

        assertTrue(hostStopped.get())
        assertEquals(100, gcController.activeGcPercent)
        assertTrue("No leaked outbounds: $activeOutbounds", activeOutbounds.isEmpty())

        // Also confirm immediate cancellation while cooling restores GC and cleans up.
        val cancelHostStopped = AtomicBoolean(false)
        val cancelGc = TesterSubprocessGcController(defaultGcPercent = 100)
        val cancelEntered = CompletableDeferred<Unit>()
        val cancelRunner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() {
                    cancelHostStopped.set(true)
                }
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long) = Result.success(50L)
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(1024, 100L, 10L))
            },
            portAllocator = { n -> Result.success((22100 until 22100 + n).toList()) },
            gcController = cancelGc,
            thermalGuard = object : ThermalGuard {
                override fun isSevere(): Boolean = true
                override suspend fun awaitCooling() {
                    cancelEntered.complete(Unit)
                    CompletableDeferred<Unit>().await()
                }
            }
        )
        var cancelled = false
        val job = launch {
            try {
                cancelRunner.run(items, TesterOptions(maxWorkers = 2, gcPercent = 150, speedTopK = 0))
            } catch (_: CancellationException) {
                cancelled = true
            }
        }
        cancelEntered.await()
        job.cancel()
        job.join()
        assertTrue(cancelled)
        assertTrue(cancelHostStopped.get())
        assertEquals(100, cancelGc.activeGcPercent)
    }

    @Test
    fun closeableApiClientIsClosedOnFinishAndCancelAndReportsFallbackOnMissingBinary() = runBlocking {
        val closed = AtomicBoolean(false)
        val items = listOf(
            TesterConfigItem("p1", "S1", "VLESS", sampleVless("z1.example.com"), "k1")
        )
        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() = Unit
            },
            apiClient = object : XrayApiClient, java.io.Closeable {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
                override fun close() {
                    closed.set(true)
                }
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long) = Result.success(42L)
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(1024, 100L, 10L))
            },
            portAllocator = { n -> Result.success((22200 until 22200 + n).toList()) }
        )
        runner.run(items, TesterOptions(maxWorkers = 1, speedTopK = 0))
        assertTrue("Persistent API client must be closed on finish", closed.get())

        // Missing binary triggers fallback cleanly without crashing.
        val fallbackAdded = AtomicInteger(0)
        val fallbackRemoved = AtomicInteger(0)
        val missingBin = java.io.File("nonexistent-xray-binary-for-test")
        val persistent = PersistentXrayApiClient(
            xrayBinary = missingBin,
            workDir = java.io.File(System.getProperty("java.io.tmpdir")),
            fallbackClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    fallbackAdded.addAndGet(outboundJsons.size)
                    return Result.success(Unit)
                }
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    fallbackRemoved.addAndGet(outboundTags.size)
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            }
        )
        persistent.use { client ->
            val addRes = client.addOutboundsBatch(19999, listOf("""{"tag":"w0"}"""), 2)
            assertTrue(addRes.isSuccess)
            assertTrue("Should fall back when api-loop fails to start", client.usingFallback)
            val rmoRes = client.removeOutboundsBatch(19999, listOf("w0"), 2)
            assertTrue(rmoRes.isSuccess)
        }
        assertEquals(1, fallbackAdded.get())
        assertEquals(1, fallbackRemoved.get())
    }

    @Test
    fun pingFailureTriggersFallbackOnceAndSurfacesFirstReason() = runBlocking {
        val fallbackAdded = AtomicInteger(0)
        val fallbackRemoved = AtomicInteger(0)
        val startedCount = AtomicInteger(0)
        val destroyed = AtomicBoolean(false)

        val fakeProc = object : Process() {
            private val out = java.io.ByteArrayOutputStream()
            private val inp = java.io.ByteArrayInputStream(
                """{"id":1,"ok":false,"error":"HandlerService unreachable: connection refused"}"""
                    .plus("\n")
                    .toByteArray(Charsets.UTF_8)
            )
            private val err = java.io.ByteArrayInputStream(ByteArray(0))
            override fun getOutputStream(): java.io.OutputStream = out
            override fun getInputStream(): java.io.InputStream = inp
            override fun getErrorStream(): java.io.InputStream = err
            override fun waitFor(): Int = 0
            override fun waitFor(timeout: Long, unit: java.util.concurrent.TimeUnit): Boolean = true
            override fun exitValue(): Int = 0
            override fun destroy() {
                destroyed.set(true)
            }
            override fun isAlive(): Boolean = !destroyed.get()
        }

        val client = PersistentXrayApiClient(
            xrayBinary = java.io.File("unused"),
            workDir = java.io.File(System.getProperty("java.io.tmpdir")),
            fallbackClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    fallbackAdded.addAndGet(outboundJsons.size)
                    return Result.success(Unit)
                }
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    fallbackRemoved.addAndGet(outboundTags.size)
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            processStarter = {
                startedCount.incrementAndGet()
                fakeProc
            }
        )

        client.use {
            val addRes = it.addOutboundsBatch(19999, listOf("""{"tag":"w0"}"""), 2)
            assertTrue("Fallback add should succeed", addRes.isSuccess)
            val rmoRes = it.removeOutboundsBatch(19999, listOf("w0"), 2)
            assertTrue("Fallback rmo should succeed", rmoRes.isSuccess)
        }

        assertEquals("Should only try starting api-loop once", 1, startedCount.get())
        assertTrue("Failed ping must switch to fallback", client.usingFallback)
        assertTrue(
            "First failure reason should mention unreachable HandlerService, got: ${client.firstFailureReason}",
            client.firstFailureReason?.contains("HandlerService unreachable") == true
        )
        assertEquals(1, fallbackAdded.get())
        assertEquals(1, fallbackRemoved.get())
    }

    @Test
    fun sendTimeoutUnblocksKillsHungProcessAndFallsBack() = runBlocking {
        val destroyed = AtomicBoolean(false)
        val fallbackAdded = AtomicInteger(0)
        val latch = java.util.concurrent.CountDownLatch(1)

        val hungProc = object : Process() {
            private val out = java.io.ByteArrayOutputStream()
            private val inp = object : java.io.InputStream() {
                override fun read(): Int {
                    // Block until destroy() counts down latch
                    latch.await(10, java.util.concurrent.TimeUnit.SECONDS)
                    return -1
                }
            }
            private val err = java.io.ByteArrayInputStream(ByteArray(0))
            override fun getOutputStream(): java.io.OutputStream = out
            override fun getInputStream(): java.io.InputStream = inp
            override fun getErrorStream(): java.io.InputStream = err
            override fun waitFor(): Int = 0
            override fun waitFor(timeout: Long, unit: java.util.concurrent.TimeUnit): Boolean = true
            override fun exitValue(): Int = 0
            override fun destroy() {
                destroyed.set(true)
                latch.countDown()
            }
            override fun destroyForcibly(): Process {
                destroyed.set(true)
                latch.countDown()
                return this
            }
            override fun isAlive(): Boolean = !destroyed.get()
        }

        val client = PersistentXrayApiClient(
            xrayBinary = java.io.File("unused"),
            workDir = java.io.File(System.getProperty("java.io.tmpdir")),
            fallbackClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    fallbackAdded.addAndGet(outboundJsons.size)
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            processStarter = { hungProc }
        )

        val startMs = System.currentTimeMillis()
        client.use {
            val res = it.addOutboundsBatch(19999, listOf("""{"tag":"w0"}"""), 1)
            assertTrue("Fallback must succeed after ping timeout", res.isSuccess)
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("Hung process must be destroyed on timeout", destroyed.get())
        assertTrue("Timeout must unblock promptly, took ${elapsedMs}ms", elapsedMs < 4_500L)
        assertTrue(client.usingFallback)
        assertTrue(client.firstFailureReason?.contains("timeout", ignoreCase = true) == true)
        assertEquals(1, fallbackAdded.get())
    }

    @Test
    fun partialBatchKeepsHealthyConfigsAliveAndNeverReadds() = runBlocking {
        val addCounts = ConcurrentHashMap<String, AtomicInteger>()
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()
        val items = (1..3).map { i ->
            TesterConfigItem("p$i", "S$i", "VLESS", sampleVless("h$i.example.com"), "k$i")
        }
        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() = Unit
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
                    val tag = JSONObject(outboundJson).getString("tag")
                    addCounts.computeIfAbsent(tag) { AtomicInteger(0) }.incrementAndGet()
                    activeOutbounds.add(tag)
                    return Result.success(Unit)
                }
                override suspend fun addOutboundsBatchDetailed(
                    apiPort: Int,
                    outboundJsons: List<String>,
                    timeoutSec: Int
                ): BatchApiResult {
                    val itemResults = outboundJsons.mapIndexed { idx, j ->
                        val tag = JSONObject(j).getString("tag")
                        addCounts.computeIfAbsent(tag) { AtomicInteger(0) }.incrementAndGet()
                        if (idx == 1) {
                            BatchItemResult(index = idx, tag = tag, ok = false, error = "invalid outbound")
                        } else {
                            activeOutbounds.add(tag)
                            BatchItemResult(index = idx, tag = tag, ok = true)
                        }
                    }
                    return BatchApiResult(allOk = false, items = itemResults, error = "invalid outbound")
                }
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
                    activeOutbounds.remove(outboundTag)
                    return Result.success(Unit)
                }
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    outboundTags.forEach { activeOutbounds.remove(it) }
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long) = Result.success(55L)
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(1024, 100L, 10L))
            },
            portAllocator = { n -> Result.success((22300 until 22300 + n).toList()) }
        )

        val outcome = runner.run(items, TesterOptions(maxWorkers = 3, speedTopK = 0))
        assertEquals("Healthy configs must stay alive", 2, outcome.results.count { it.alive })
        assertEquals("Failed index must be marked dead", 1, outcome.results.count { !it.alive })
        assertTrue("No leaked outbounds: $activeOutbounds", activeOutbounds.isEmpty())
        // Every tag must have been added EXACTLY ONCE (no duplicate re-add!).
        for ((tag, count) in addCounts) {
            assertEquals("Tag $tag must never be re-added", 1, count.get())
        }
    }

    @Test
    fun stderrFloodDoesNotDeadlockAndCapsRingBuffer() = runBlocking {
        val flood = (1..200).joinToString("\n") { "stderr noise line $it " + "x".repeat(120) } + "\n"
        val destroyed = AtomicBoolean(false)
        val responses = """
            {"id":1,"ok":true}
            {"id":2,"ok":true,"count":1,"results":[{"index":0,"tag":"w0","ok":true}]}
            {"id":3,"ok":true}
        """.trimIndent() + "\n"

        val noisyProc = object : Process() {
            private val out = java.io.ByteArrayOutputStream()
            private val inp = java.io.ByteArrayInputStream(responses.toByteArray(Charsets.UTF_8))
            private val err = java.io.ByteArrayInputStream(flood.toByteArray(Charsets.UTF_8))
            override fun getOutputStream(): java.io.OutputStream = out
            override fun getInputStream(): java.io.InputStream = inp
            override fun getErrorStream(): java.io.InputStream = err
            override fun waitFor(): Int = 0
            override fun waitFor(timeout: Long, unit: java.util.concurrent.TimeUnit): Boolean = true
            override fun exitValue(): Int = 0
            override fun destroy() { destroyed.set(true) }
            override fun destroyForcibly(): Process { destroyed.set(true); return this }
            override fun isAlive(): Boolean = !destroyed.get()
        }

        val client = PersistentXrayApiClient(
            xrayBinary = java.io.File("unused"),
            workDir = java.io.File(System.getProperty("java.io.tmpdir")),
            processStarter = { noisyProc }
        )
        client.use {
            val res = it.addOutboundsBatchDetailed(19999, listOf("""{"tag":"w0"}"""), 2)
            assertTrue("Stderr flood must not block stdout response", res.allOk)
            delay(50L)
            assertTrue(
                "Stderr ring buffer must stay capped at <= ${PersistentXrayApiClient.MAX_STDERR_LINES}",
                it.recentStderrLines().size <= PersistentXrayApiClient.MAX_STDERR_LINES
            )
        }
    }

    @Test
    fun testAllStage1UsesSingleHostMapsDuplicatesAndSortsByPing() = runBlocking {
        val hostStarts = AtomicInteger(0)
        val speedProbes = AtomicInteger(0)
        val closed = AtomicBoolean(false)
        val hostStopped = AtomicBoolean(false)
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()

        val pSlow = profile("p1", "Slow", sampleVless("slow.example.com", "r1"))
        val pFast = profile("p2", "Fast", sampleVless("fast.example.com", "r2"))
        val pFastDup = profile("p3", "Fast Copy", sampleVless("fast.example.com", "r3"))
        val pDead = profile("p4", "Dead", sampleVless("dead.example.com", "r4"))
        val cardProfiles = listOf(pSlow, pFast, pFastDup, pDead)
        val storeState = SingBoxProfileStoreState(profiles = cardProfiles)
        val dedupe = ConfigTesterEngine.dedupeConfigs(cardProfiles, storeState)
        assertEquals(3, dedupe.uniqueItems.size)

        val tagToHost = ConcurrentHashMap<String, String>()
        val portToTag = ConcurrentHashMap<Int, String>()
        val ports = (22400..22410).toList()
        ports.drop(1).forEachIndexed { idx, p -> portToTag[p] = ConfigTesterEngine.workerOutboundTag(idx) }

        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int): Result<Unit> {
                    hostStarts.incrementAndGet()
                    return Result.success(Unit)
                }
                override fun stopHost() { hostStopped.set(true) }
            },
            apiClient = object : XrayApiClient, java.io.Closeable {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    for (j in outboundJsons) {
                        val obj = JSONObject(j)
                        val tag = obj.getString("tag")
                        activeOutbounds.add(tag)
                        tagToHost[tag] = obj.getJSONObject("settings").getString("address")
                    }
                    return Result.success(Unit)
                }
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    outboundTags.forEach { activeOutbounds.remove(it) }
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
                override fun close() { closed.set(true) }
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    val host = portToTag[socksPort]?.let { tagToHost[it] }.orEmpty()
                    return when (host) {
                        "slow.example.com" -> Result.success(320L)
                        "fast.example.com" -> Result.success(75L)
                        else -> Result.failure(IllegalStateException("timeout"))
                    }
                }
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long): Result<SpeedProbeResult> {
                    speedProbes.incrementAndGet()
                    return Result.success(SpeedProbeResult(1024, 100L, 10L))
                }
            },
            portAllocator = { n -> Result.success(ports.take(n)) }
        )

        val outcome = runner.run(dedupe.uniqueItems, TesterOptions(maxWorkers = 4, speedTopK = 0))
        assertEquals("Test All must start exactly 1 tester host", 1, hostStarts.get())
        assertEquals("Test All (Stage-1) must run 0 speed probes", 0, speedProbes.get())
        assertTrue("Host must stop cleanly", hostStopped.get())
        assertTrue("Persistent API client must close cleanly", closed.get())
        assertTrue("No leaked outbounds", activeOutbounds.isEmpty())

        val (batch, errors) = ConfigTesterEngine.mapResultsToProfileBatch(outcome.results, cardProfiles, storeState)
        assertEquals(320L, batch["p1"]?.first)
        assertEquals(75L, batch["p2"]?.first)
        assertEquals("Duplicate sibling must receive same ping", 75L, batch["p3"]?.first)
        assertEquals(SingBoxProfileRepository.FAILED_PING_MS, batch["p4"]?.first)
        assertTrue(errors.containsKey("p4"))

        val updatedProfiles = cardProfiles.map { p -> p.copy(lastPingMs = batch[p.id]?.first) }
        val sorted = SingBoxProfileRepository.sortProfilesBySpeed(updatedProfiles, errors.keys)
        assertEquals(listOf("p2", "p3", "p1", "p4"), sorted.map { it.id })
    }

    @Test
    fun readinessEventProbesOnceAndFallbackFiresWhenSilent() = runBlocking {
        assertTrue(SingBoxEngineManager.isXrayReadyLogLine("[Warning] core: Xray 26.12.22 started"))
        assertTrue(SingBoxEngineManager.isXrayReadyLogLine("proxy/socks: listening on 127.0.0.1:1819"))
        assertFalse(SingBoxEngineManager.isXrayReadyLogLine("dial tcp 1.2.3.4:443: i/o timeout"))

        // 1) Log event fires immediately -> exactly 1 SOCKS probe, READY.
        val readySignal = CompletableDeferred<Unit>().apply { complete(Unit) }
        val eventProbes = AtomicInteger(0)
        val eventRes = SingBoxEngineManager.awaitSocksReadiness(
            isAlive = { true },
            readySignal = readySignal,
            probeReady = { eventProbes.incrementAndGet(); true },
            deadlineMs = System.currentTimeMillis() + 5_000L,
            fallbackTimeoutMs = 1_500L
        )
        assertEquals(SingBoxEngineManager.ReadinessResult.READY, eventRes)
        assertEquals(1, eventProbes.get())

        // 2) No log event -> bounded fallback probe fires and returns READY.
        val silentSignal = CompletableDeferred<Unit>()
        val fallbackProbes = AtomicInteger(0)
        val fallbackRes = SingBoxEngineManager.awaitSocksReadiness(
            isAlive = { true },
            readySignal = silentSignal,
            probeReady = { fallbackProbes.incrementAndGet(); true },
            deadlineMs = System.currentTimeMillis() + 2_000L,
            fallbackTimeoutMs = 40L
        )
        assertEquals(SingBoxEngineManager.ReadinessResult.READY, fallbackRes)
        assertEquals(1, fallbackProbes.get())

        // 3) Process exits early -> EXITED with 0 probes.
        val exitProbes = AtomicInteger(0)
        val exitRes = SingBoxEngineManager.awaitSocksReadiness(
            isAlive = { false },
            readySignal = CompletableDeferred(),
            probeReady = { exitProbes.incrementAndGet(); true },
            deadlineMs = System.currentTimeMillis() + 5_000L
        )
        assertEquals(SingBoxEngineManager.ReadinessResult.EXITED, exitRes)
        assertEquals(0, exitProbes.get())
    }

    @Test
    fun thermalListenerSuspendsUnregistersOnCoolAndOnCancelAndRaceSafe() = runBlocking {
        // 1) Not severe -> returns immediately without registering.
        val notSevereRegs = AtomicInteger(0)
        awaitThermalCooling(
            isSevereNow = { false },
            register = { notSevereRegs.incrementAndGet(); Unit },
            unregister = {}
        )
        assertEquals(0, notSevereRegs.get())

        // 2) Severe -> registers once, waits for listener callback, unregisters once.
        val severe = AtomicBoolean(true)
        var cb: (() -> Unit)? = null
        val regs = AtomicInteger(0)
        val unregs = AtomicInteger(0)
        val waiter = launch {
            awaitThermalCooling(
                isSevereNow = { severe.get() },
                register = { onCooled ->
                    regs.incrementAndGet()
                    cb = onCooled
                    "token"
                },
                unregister = { unregs.incrementAndGet() }
            )
        }
        delay(20L)
        assertEquals(1, regs.get())
        assertEquals(0, unregs.get())
        severe.set(false)
        cb?.invoke()
        waiter.join()
        assertEquals(1, unregs.get())

        // 3) Cancel while waiting -> unregisters cleanly.
        val cancelRegs = AtomicInteger(0)
        val cancelUnregs = AtomicInteger(0)
        val registered = CompletableDeferred<Unit>()
        val cancelJob = launch {
            awaitThermalCooling(
                isSevereNow = { true },
                register = {
                    cancelRegs.incrementAndGet()
                    registered.complete(Unit)
                    "tok-cancel"
                },
                unregister = { cancelUnregs.incrementAndGet() }
            )
        }
        registered.await()
        cancelJob.cancel()
        cancelJob.join()
        assertEquals(1, cancelRegs.get())
        assertEquals(1, cancelUnregs.get())

        // 4) Race where thermal cools between initial check and register -> unregisters immediately.
        val checks = AtomicInteger(0)
        val raceUnregs = AtomicInteger(0)
        awaitThermalCooling(
            isSevereNow = { checks.incrementAndGet() == 1 },
            register = { "tok-race" },
            unregister = { raceUnregs.incrementAndGet() }
        )
        assertEquals(1, raceUnregs.get())
    }

    @Test
    fun slidingWindowRefillsWithoutIdleSlotAndCancelsCleanly() = runBlocking {
        // 1 slow config (220ms) + 5 fast configs (30ms) on 2 workers:
        //   chunked(2) batch barrier: batch1=max(220,30)=220, batch2=30, batch3=30 => 280ms
        //   sliding window: slot0 holds 220ms, slot1 drains all 5 fast configs (5*30=150ms) => ~220ms
        val latencies = mapOf(
            "s1.example.com" to 220L,
            "s2.example.com" to 30L,
            "s3.example.com" to 30L,
            "s4.example.com" to 30L,
            "s5.example.com" to 30L,
            "s6.example.com" to 30L
        )
        val items = (1..6).map { i ->
            TesterConfigItem("p$i", "S$i", "VLESS", sampleVless("s$i.example.com"), "k$i")
        }
        val activeOutbounds = ConcurrentHashMap.newKeySet<String>()
        val tagToHost = ConcurrentHashMap<String, String>()
        val portToTag = ConcurrentHashMap<Int, String>()
        val ports = (23000..23010).toList()
        ports.drop(1).forEachIndexed { idx, p -> portToTag[p] = ConfigTesterEngine.workerOutboundTag(idx) }

        val slowStarted = CompletableDeferred<Unit>()
        val fastRefilledWhileSlowActive = AtomicBoolean(false)
        val maxConcurrent = AtomicInteger(0)
        val currentConcurrent = AtomicInteger(0)
        val slowFinished = AtomicBoolean(false)

        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() {}
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) =
                    addOutboundsBatch(apiPort, listOf(outboundJson), timeoutSec)
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    for (j in outboundJsons) {
                        val obj = JSONObject(j)
                        val tag = obj.getString("tag")
                        activeOutbounds.add(tag)
                        tagToHost[tag] = obj.getJSONObject("settings").getString("address")
                    }
                    return Result.success(Unit)
                }
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) =
                    removeOutboundsBatch(apiPort, listOf(outboundTag), timeoutSec)
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    outboundTags.forEach { activeOutbounds.remove(it) }
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    val host = portToTag[socksPort]?.let { tagToHost[it] }.orEmpty()
                    val now = currentConcurrent.incrementAndGet()
                    maxConcurrent.updateAndGet { maxOf(it, now) }
                    try {
                        if (host == "s1.example.com") {
                            slowStarted.complete(Unit)
                            delay(latencies[host] ?: 220L)
                            slowFinished.set(true)
                        } else {
                            if (host == "s3.example.com" && slowStarted.isCompleted && !slowFinished.get()) {
                                fastRefilledWhileSlowActive.set(true)
                            }
                            delay(latencies[host] ?: 30L)
                        }
                        return Result.success(latencies[host] ?: 30L)
                    } finally {
                        currentConcurrent.decrementAndGet()
                    }
                }
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(1024, 100L, 10L))
            },
            portAllocator = { n -> Result.success(ports.take(n)) }
        )

        val outcome = runner.run(items, TesterOptions(maxWorkers = 2, speedTopK = 0))
        assertFalse(outcome.cancelled)
        assertEquals(6, outcome.results.size)
        assertTrue("Slot must refill immediately while slow worker is active", fastRefilledWhileSlowActive.get())
        assertTrue("Concurrency must never exceed workerCount=2", maxConcurrent.get() <= 2)
        assertTrue("No leaked outbounds after sliding window", activeOutbounds.isEmpty())

        // Verify cancellation mid-run cleans up all active outbounds with zero leak.
        val cancelActive = ConcurrentHashMap.newKeySet<String>()
        val startedTwo = AtomicInteger(0)
        val bothRunning = CompletableDeferred<Unit>()
        val cancelRunner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() {}
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) =
                    addOutboundsBatch(apiPort, listOf(outboundJson), timeoutSec)
                override suspend fun addOutboundsBatch(apiPort: Int, outboundJsons: List<String>, timeoutSec: Int): Result<Unit> {
                    for (j in outboundJsons) {
                        cancelActive.add(JSONObject(j).getString("tag"))
                    }
                    return Result.success(Unit)
                }
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) =
                    removeOutboundsBatch(apiPort, listOf(outboundTag), timeoutSec)
                override suspend fun removeOutboundsBatch(apiPort: Int, outboundTags: List<String>, timeoutSec: Int): Result<Unit> {
                    outboundTags.forEach { cancelActive.remove(it) }
                    return Result.success(Unit)
                }
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    if (startedTwo.incrementAndGet() >= 2) bothRunning.complete(Unit)
                    delay(5_000L)
                    return Result.success(50L)
                }
                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(1024, 100L, 10L))
            },
            portAllocator = { n -> Result.success((23100 until 23100 + n).toList()) }
        )
        var cancelled = false
        val job = launch {
            try {
                cancelRunner.run(items, TesterOptions(maxWorkers = 2, speedTopK = 0))
            } catch (_: CancellationException) {
                cancelled = true
            }
        }
        bothRunning.await()
        job.cancel()
        job.join()
        assertTrue(cancelled)
        assertTrue("All active outbounds must be removed on cancel: $cancelActive", cancelActive.isEmpty())
    }

    @Test
    fun progressThrottlerCapsAtTenPerSecondAndAlwaysForcesFinal() {
        var clock = 1_000L
        val emitted = ArrayList<TesterProgress>()
        val throttler = ProgressThrottler(
            minIntervalMs = 100L,
            nowMs = { clock },
            emit = { emitted.add(it) }
        )
        fun prog(stage: TesterStage, completed: Int) = TesterProgress(
            stage = stage,
            completed = completed,
            total = 20,
            aliveCount = completed,
            speedCompleted = 0,
            speedTotal = 0,
            bytesUsed = 0L,
            activeWorkers = 4,
            elapsedMs = clock - 1_000L
        )
        // Burst 20 updates over 190ms (10ms apart) -> should emit only at t=1000 and t=1100 (2 emits).
        for (i in 1..20) {
            throttler.maybeEmit(prog(TesterStage.LIVENESS, i))
            clock += 10L
        }
        assertEquals(2, emitted.size)
        assertEquals(1, emitted[0].completed)
        assertEquals(11, emitted[1].completed)

        // Forced final DONE immediately after -> MUST emit.
        throttler.maybeEmit(prog(TesterStage.DONE, 20), force = true)
        assertEquals(3, emitted.size)
        assertEquals(TesterStage.DONE, emitted.last().stage)
        assertEquals(20, emitted.last().completed)
    }

    @Test
    fun adaptiveStage1PingTimeoutRespectsFloorCapAndUserMax() {
        // Fewer than 3 samples -> use upper cap (min(userMax, 4s)).
        assertEquals(4_000L, ConfigTesterEngine.computeAdaptivePingTimeoutMs(listOf(100L, 120L), 4_000L))
        assertEquals(4_000L, ConfigTesterEngine.computeAdaptivePingTimeoutMs(listOf(100L, 120L), 6_000L))
        assertEquals(2_500L, ConfigTesterEngine.computeAdaptivePingTimeoutMs(listOf(100L, 120L), 2_500L))

        // Fast RTTs -> clamped to 1.5s floor.
        assertEquals(1_500L, ConfigTesterEngine.computeAdaptivePingTimeoutMs(listOf(80L, 100L, 120L, 150L), 4_000L))

        // Moderate RTTs -> p90 * 3 + 500ms (with 10 samples, p90 index 8 = 600ms -> 2300ms).
        assertEquals(
            2_300L,
            ConfigTesterEngine.computeAdaptivePingTimeoutMs(
                listOf(200L, 250L, 300L, 350L, 400L, 450L, 500L, 550L, 600L, 700L),
                4_000L
            )
        )

        // Slow RTTs -> capped at 4s even if user max is 8s.
        assertEquals(4_000L, ConfigTesterEngine.computeAdaptivePingTimeoutMs(listOf(1500L, 1800L, 2000L), 8_000L))

        // Respects user max below 1.5s floor.
        assertEquals(1_000L, ConfigTesterEngine.computeAdaptivePingTimeoutMs(listOf(100L, 120L, 150L), 1_000L))
    }

    @Test
    fun dedupeConfigsGroupsSameHostPortProtocolSniAndSharesResult() {
        val state = SingBoxProfileStoreState()
        val p1 = profile(
            "p1",
            "Sib 1",
            "vless://11111111-2222-3333-4444-555555555555@cdn.example.com:443?type=ws&security=tls&sni=edge.example.com&path=/a#One"
        )
        val p2 = profile(
            "p2",
            "Sib 2",
            "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@cdn.example.com:443?type=xhttp&security=tls&sni=edge.example.com&path=/b#Two"
        )
        val pDiffSni = profile(
            "p3",
            "Diff SNI",
            "vless://11111111-2222-3333-4444-555555555555@cdn.example.com:443?type=ws&security=tls&sni=other.example.com#Three"
        )

        val deduped = ConfigTesterEngine.dedupeConfigs(listOf(p1, p2, pDiffSni), state)
        assertEquals(2, deduped.uniqueItems.size)
        assertEquals(1, deduped.duplicatesRemoved)

        // Probed result for p1 must be shared with sibling p2.
        val probeResults = listOf(
            TesterResult(
                profileId = "p1",
                name = "Sib 1",
                protocol = "vless",
                outboundTag = "w0",
                alive = true,
                latencyMs = 142L
            )
        )
        val (batch, _) = ConfigTesterEngine.mapResultsToProfileBatch(probeResults, listOf(p1, p2, pDiffSni), state)
        assertEquals(142L, batch["p1"]?.first)
        assertEquals(142L, batch["p2"]?.first)
        assertNull(batch["p3"])
    }

    @Test
    fun liveRowStateTransitionsQueuedToTestingToAliveOrDeadAndDone() = runBlocking {
        val items = (1..3).map { i ->
            TesterConfigItem(
                profileId = "cfg-$i",
                name = "Server $i",
                protocol = "vless",
                rawUriOrJson = "vless://11111111-2222-3333-4444-55555555555$i@s$i.example.com:443?security=tls&type=ws#S$i",
                dedupeKey = "k-$i"
            )
        }
        val seenStates = mutableMapOf<String, MutableList<TesterRowState>>()
        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() = Unit
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> =
                    if (socksPort == 20001) Result.failure(IllegalStateException("timeout")) else Result.success(90L)

                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(bytesDownloaded = 256 * 1024, elapsedMs = 200L, kbPerSec = 1024L))
            },
            portAllocator = { n -> Result.success((20000 until 20000 + n).toList()) },
            progressMinIntervalMs = 0L
        )

        val outcome = runner.run(
            items = items,
            options = TesterOptions(maxWorkers = 2, speedTopK = 1, retestTopK = 0),
            onProgress = { progress ->
                progress.currentResults.forEach { r ->
                    val history = seenStates.getOrPut(r.profileId) { mutableListOf() }
                    if (history.lastOrNull() != r.rowState) {
                        history.add(r.rowState)
                    }
                }
            }
        )

        assertTrue(outcome.error == null)
        // Every config starts QUEUED before testing begins.
        for (i in 1..3) {
            assertEquals(TesterRowState.QUEUED, seenStates["cfg-$i"]?.firstOrNull())
            assertTrue("cfg-$i should visit TESTING", seenStates["cfg-$i"]?.contains(TesterRowState.TESTING) == true)
        }
        // Alive configs finish DONE (via ALIVE); failed config finishes DEAD.
        assertTrue(outcome.results.any { it.alive && it.rowState == TesterRowState.DONE })
        assertTrue(outcome.results.any { !it.alive && it.rowState == TesterRowState.DEAD })
        assertEquals(3, outcome.results.size)
        // Stage-2 speed tested candidate should have visited SPEED_TESTING.
        assertTrue(seenStates.values.any { it.contains(TesterRowState.SPEED_TESTING) })
    }

    @Test
    fun liveRankingFloatsAliveThenTestingThenQueuedAndSinksDead() {
        val dead = TesterResult("dead", "Dead", "vless", "", alive = false, rowState = TesterRowState.DEAD)
        val queued = TesterResult("q1", "Queued", "vless", "", alive = false, rowState = TesterRowState.QUEUED)
        val testing2 = TesterResult("t2", "Test W2", "vless", "", alive = false, rowState = TesterRowState.TESTING, workerSlot = 2)
        val testing1 = TesterResult("t1", "Test W1", "vless", "", alive = false, rowState = TesterRowState.TESTING, workerSlot = 1)
        val aliveSlow = TesterResult(
            "a2", "Alive Slow", "vless", "", alive = true,
            latencyMs = 200L, compositeScore = 40.0, rowState = TesterRowState.ALIVE
        )
        val aliveFast = TesterResult(
            "a1", "Alive Fast", "vless", "", alive = true,
            latencyMs = 60L, compositeScore = 75.0, rowState = TesterRowState.SPEED_TESTING, workerSlot = 1
        )

        val ranked = ConfigTesterEngine.rankResults(listOf(dead, queued, testing2, aliveSlow, testing1, aliveFast))
        assertEquals(listOf("a1", "a2", "t1", "t2", "q1", "dead"), ranked.map { it.profileId })
        assertEquals(listOf(1, 2, 3, 4, 5, 6), ranked.map { it.rank })
    }

    @Test
    fun diffUtilIdentityAndStableIdsMatchProfileId() {
        val r1 = TesterResult("id-alpha", "One", "vless", "w0", alive = false, rowState = TesterRowState.QUEUED)
        val r1Updated = r1.copy(alive = true, latencyMs = 88L, rowState = TesterRowState.ALIVE)
        val r2 = TesterResult("id-beta", "Two", "vmess", "w1", alive = false, rowState = TesterRowState.QUEUED)

        assertTrue(TesterResultDiff.areItemsTheSame(r1, r1Updated))
        assertFalse(TesterResultDiff.areContentsTheSame(r1, r1Updated))
        assertTrue(TesterResultDiff.areContentsTheSame(r1, r1.copy()))
        assertFalse(TesterResultDiff.areItemsTheSame(r1, r2))
        assertEquals(TesterResultDiff.stableId("id-alpha"), TesterResultDiff.stableId("id-alpha"))
        assertTrue(TesterResultDiff.stableId("id-alpha") != TesterResultDiff.stableId("id-beta"))
    }

    @Test
    fun top3MedianOf3RetestSmoothsSingleSpikeBeforeStage2Ranking() = runBlocking {
        val items = (1..4).map { i ->
            TesterConfigItem(
                profileId = "r-$i",
                name = "R$i",
                protocol = "vless",
                rawUriOrJson = "vless://11111111-2222-3333-4444-55555555555$i@r$i.example.com:443?security=tls&type=ws#R$i",
                dedupeKey = "rk-$i"
            )
        }
        val callsByPort = mutableMapOf<Int, Int>()
        val probeResults = mapOf(
            // Port 30001: lucky fast initial (50ms), then slow retests (300ms, 310ms) -> median 300ms
            30001 to listOf(50L, 300L, 310L),
            // Port 30002: steady 80ms -> median 80ms (beats spiky 30001!)
            30002 to listOf(80L, 82L, 78L),
            // Port 30003: steady 90ms -> median 90ms
            30003 to listOf(90L, 95L, 85L),
            // Port 30004: 250ms (outside top-3, should only be probed once)
            30004 to listOf(250L)
        )
        val runner = ConfigTesterRunner(
            hostLifecycle = object : TesterHostLifecycle {
                override suspend fun startHost(apiPort: Int, workerPorts: List<Int>, logLevel: String, gcPercent: Int) =
                    Result.success(Unit)
                override fun stopHost() = Unit
            },
            apiClient = object : XrayApiClient {
                override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int) = Result.success(Unit)
                override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int) = Result.success(Unit)
            },
            probeDriver = object : TesterProbeDriver {
                override suspend fun probeLatency(socksPort: Int, testUrl: String, timeoutMs: Long): Result<Long> {
                    val idx = synchronized(callsByPort) {
                        val c = callsByPort.getOrDefault(socksPort, 0)
                        callsByPort[socksPort] = c + 1
                        c
                    }
                    val seq = probeResults[socksPort] ?: return Result.success(200L)
                    return Result.success(seq.getOrElse(idx) { seq.last() })
                }

                override suspend fun probeSpeed(socksPort: Int, speedTestUrl: String, timeoutMs: Long, maxBytes: Long) =
                    Result.success(SpeedProbeResult(bytesDownloaded = 128 * 1024, elapsedMs = 200L, kbPerSec = 512L))
            },
            portAllocator = { n -> Result.success((30000 until 30000 + n).toList()) },
            progressMinIntervalMs = 0L
        )

        val outcome = runner.run(
            items = items,
            options = TesterOptions(maxWorkers = 4, speedTopK = 2, retestTopK = 3, retestSamples = 3)
        )

        assertTrue(outcome.error == null)
        // Verify stage-2 cap unchanged at 10MB.
        assertEquals(10L * 1024L * 1024L, TesterOptions.DEFAULT_STAGE2_TOTAL_MAX_BYTES)
        // r-1 had lucky 50ms initial then 300/310 -> median 300ms.
        val r1 = outcome.results.first { it.profileId == "r-1" }
        val r2 = outcome.results.first { it.profileId == "r-2" }
        assertEquals(300L, r1.latencyMs)
        assertEquals(80L, r2.latencyMs)
        // r-2 must outrank r-1 after median-of-3 retest.
        assertTrue(r2.rank < r1.rank)
        // Only r-2 and r-3 (top-2 after retest) should have received Stage 2 speed test.
        assertTrue(r2.medianSpeedKbps != null)
        assertNull(r1.medianSpeedKbps)
    }

    @Test
    fun speedWarmup64KbDiscardAndEtaEstimate() {
        val warmup = SingBoxEngineManager.SPEED_PROBE_WARMUP_BYTES.toLong()
        assertEquals(64L * 1024L, warmup)

        // Total: 1088 KB over 2000ms (with first 64 KB taking 1000ms, remaining 1024 KB taking 1000ms).
        // Excluding warmup must yield 1024 KB/s instead of ~544 KB/s.
        val rateExclWarmup = SingBoxEngineManager.computeSpeedKbpsExcludingWarmup(
            totalBytes = 1088L * 1024L,
            totalElapsedMs = 2000L,
            warmupBytes = warmup,
            postWarmupElapsedMs = 1000L
        )
        assertEquals(1024L, rateExclWarmup)

        // Fallback when total download <= warmup bytes.
        val fallbackRate = SingBoxEngineManager.computeSpeedKbpsExcludingWarmup(
            totalBytes = 32L * 1024L,
            totalElapsedMs = 1000L,
            warmupBytes = warmup,
            postWarmupElapsedMs = 0L
        )
        assertEquals(32L, fallbackRate)

        // ETA helper checks.
        assertNull(ConfigTesterEngine.estimateEtaMs(completed = 0, total = 10, elapsedMs = 500L))
        assertNull(ConfigTesterEngine.estimateEtaMs(completed = 10, total = 10, elapsedMs = 5000L))
        assertEquals(3000L, ConfigTesterEngine.estimateEtaMs(completed = 4, total = 10, elapsedMs = 2000L))
    }
}

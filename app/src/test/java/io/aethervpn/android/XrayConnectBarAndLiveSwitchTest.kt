package io.aethervpn.android

import io.aethervpn.android.core.ConnectBarStatus
import io.aethervpn.android.core.ExitIpProof
import io.aethervpn.android.core.LiveSwitchResult
import io.aethervpn.android.core.SingBoxEngineManager
import io.aethervpn.android.core.SingBoxProfile
import io.aethervpn.android.core.SingBoxProfileRepository
import io.aethervpn.android.core.SingBoxProfileStoreState
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.TunnelSnapshot
import io.aethervpn.android.core.XrayApiClient
import io.aethervpn.android.core.XrayConfigBuilder
import io.aethervpn.android.core.XrayConnectBarStateMachine
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class XrayConnectBarAndLiveSwitchTest {

    private val sampleVless = "vless://11111111-1111-1111-1111-111111111111@198.51.100.10:443?encryption=none&security=tls&type=ws&host=example.com&path=/ws#NodeA"

    private class FakeApiClient(
        private val onAdd: (String) -> Result<Unit> = { Result.success(Unit) },
        private val onRemove: (String) -> Result<Unit> = { Result.success(Unit) }
    ) : XrayApiClient {
        val addedTags = mutableListOf<String>()
        val removedTags = mutableListOf<String>()

        override suspend fun addOutbound(apiPort: Int, outboundJson: String, timeoutSec: Int): Result<Unit> {
            val tag = JSONObject(outboundJson).optString("tag")
            val res = onAdd(tag)
            if (res.isSuccess) addedTags.add(tag)
            return res
        }

        override suspend fun removeOutbound(apiPort: Int, outboundTag: String, timeoutSec: Int): Result<Unit> {
            val res = onRemove(outboundTag)
            if (res.isSuccess) removedTags.add(outboundTag)
            return res
        }

        override suspend fun addRouteRule(apiPort: Int, ruleJson: String, timeoutSec: Int): Result<Unit> =
            Result.success(Unit)

        override suspend fun removeRouteRule(apiPort: Int, ruleTag: String, timeoutSec: Int): Result<Unit> =
            Result.success(Unit)
    }

    @Test
    fun apiInboundIsLoopbackOnlyHandlerServiceAndNeverInExportOrDefaultConfig() {
        val defaultJson = XrayConfigBuilder.buildRuntimeConfig(sampleVless, apiPort = null).getOrThrow()
        val defaultRoot = JSONObject(defaultJson)
        assertFalse(defaultRoot.has("api"))
        val defaultInbounds = defaultRoot.getJSONArray("inbounds")
        for (i in 0 until defaultInbounds.length()) {
            assertFalse(defaultInbounds.getJSONObject(i).optString("tag") == XrayConfigBuilder.API_INBOUND_TAG)
        }

        val exportedJson = XrayConfigBuilder.exportPrettyRuntimeConfig(sampleVless).getOrThrow()
        val exportedRoot = JSONObject(exportedJson)
        assertFalse(exportedRoot.has("api"))

        val withApiJson = XrayConfigBuilder.buildRuntimeConfig(sampleVless, apiPort = 19123).getOrThrow()
        val apiRoot = JSONObject(withApiJson)
        val apiObj = apiRoot.getJSONObject("api")
        assertEquals(XrayConfigBuilder.API_OUTBOUND_TAG, apiObj.getString("tag"))
        val services = apiObj.getJSONArray("services")
        assertEquals(1, services.length())
        assertEquals("HandlerService", services.getString(0))

        val inbounds = apiRoot.getJSONArray("inbounds")
        var foundApiInbound: JSONObject? = null
        for (i in 0 until inbounds.length()) {
            val ib = inbounds.getJSONObject(i)
            if (ib.optString("tag") == XrayConfigBuilder.API_INBOUND_TAG) {
                foundApiInbound = ib
            }
        }
        assertNotNull(foundApiInbound)
        assertEquals("127.0.0.1", foundApiInbound!!.getString("listen"))
        assertEquals(19123, foundApiInbound.getInt("port"))
        assertEquals("dokodemo-door", foundApiInbound.getString("protocol"))
    }

    @Test
    fun liveSwitchSuccessReplacesPrimaryOutboundAndReturnsExitProof() = runBlocking {
        val oldOb = JSONObject().put("tag", "proxy").put("protocol", "vless").toString()
        val newOb = JSONObject().put("tag", "proxy").put("protocol", "trojan").toString()
        val api = FakeApiClient()

        val result = SingBoxEngineManager.performLiveSwitch(
            apiPort = 19124,
            listenPort = 1825,
            oldOutboundJson = oldOb,
            newOutboundJson = newOb,
            stagingTag = "proxy-cand-1",
            apiClient = api,
            verifyFn = { Result.success(ExitIpProof("203.0.113.7", "DE", 142L)) }
        )

        assertTrue(result is LiveSwitchResult.Success)
        val proof = (result as LiveSwitchResult.Success).exitProof
        assertEquals("203.0.113.7", proof.ip)
        assertEquals("DE", proof.countryCode)
        assertEquals(142L, proof.latencyMs)
        assertEquals(listOf("proxy-cand-1", "proxy"), api.addedTags)
        assertEquals(listOf("proxy", "proxy-cand-1"), api.removedTags)
    }

    @Test
    fun liveSwitchCandidateAddFailureKeepsOldOutboundWithoutRemovingPrimary() = runBlocking {
        val oldOb = JSONObject().put("tag", "proxy").put("protocol", "vless").toString()
        val newOb = JSONObject().put("tag", "proxy").put("protocol", "trojan").toString()
        val api = FakeApiClient(
            onAdd = { tag ->
                if (tag == "proxy-cand-2") Result.failure(IllegalArgumentException("invalid trojan password"))
                else Result.success(Unit)
            }
        )

        val result = SingBoxEngineManager.performLiveSwitch(
            apiPort = 19124,
            listenPort = 1825,
            oldOutboundJson = oldOb,
            newOutboundJson = newOb,
            stagingTag = "proxy-cand-2",
            apiClient = api,
            verifyFn = { Result.success(ExitIpProof("203.0.113.8", "NL", 99L)) }
        )

        assertTrue(result is LiveSwitchResult.Failed)
        val fail = result as LiveSwitchResult.Failed
        assertTrue(fail.keptOld)
        assertFalse(fail.needsRestart)
        assertTrue(api.removedTags.isEmpty())
    }

    @Test
    fun liveSwitchVerifyFailureRollsBackToOldOutbound() = runBlocking {
        val oldOb = JSONObject().put("tag", "proxy").put("protocol", "vless").toString()
        val newOb = JSONObject().put("tag", "proxy").put("protocol", "trojan").toString()
        val api = FakeApiClient()

        val result = SingBoxEngineManager.performLiveSwitch(
            apiPort = 19124,
            listenPort = 1825,
            oldOutboundJson = oldOb,
            newOutboundJson = newOb,
            stagingTag = "proxy-cand-3",
            apiClient = api,
            verifyFn = { Result.failure(IllegalStateException("timeout 5s")) }
        )

        assertTrue(result is LiveSwitchResult.Failed)
        val fail = result as LiveSwitchResult.Failed
        assertTrue(fail.keptOld)
        assertFalse(fail.needsRestart)
        assertEquals("timeout 5s", fail.reason)
        // Must restore primary after failed verification.
        assertEquals(listOf("proxy-cand-3", "proxy", "proxy"), api.addedTags)
    }

    @Test
    fun liveSwitchApiTransportErrorRequestsRestartFallback() = runBlocking {
        val oldOb = JSONObject().put("tag", "proxy").put("protocol", "vless").toString()
        val newOb = JSONObject().put("tag", "proxy").put("protocol", "trojan").toString()
        val api = FakeApiClient(
            onAdd = { Result.failure(IllegalStateException("HandlerService unreachable: connection refused")) }
        )

        val result = SingBoxEngineManager.performLiveSwitch(
            apiPort = 19124,
            listenPort = 1825,
            oldOutboundJson = oldOb,
            newOutboundJson = newOb,
            stagingTag = "proxy-cand-4",
            apiClient = api,
            verifyFn = { Result.success(ExitIpProof("203.0.113.9", "US", 80L)) }
        )

        assertTrue(result is LiveSwitchResult.Failed)
        val fail = result as LiveSwitchResult.Failed
        assertTrue(fail.needsRestart)
    }

    @Test
    fun exitIpParseAndPersistOnProfileCard() {
        val traceBody = "fl=12f\nip=198.51.100.77\nloc=de\nwarp=off\n"
        val parsed = XrayConnectBarStateMachine.parseExitIpResponse(traceBody, 155L).getOrThrow()
        assertEquals("198.51.100.77", parsed.ip)
        assertEquals("DE", parsed.countryCode)
        assertEquals(155L, parsed.latencyMs)

        val plainParsed = XrayConnectBarStateMachine.parseExitIpResponse("203.0.113.42\n", 88L).getOrThrow()
        assertEquals("203.0.113.42", plainParsed.ip)
        assertEquals("", plainParsed.countryCode)

        assertTrue(XrayConnectBarStateMachine.parseExitIpResponse("", 10L).isFailure)
        assertTrue(XrayConnectBarStateMachine.parseExitIpResponse("not-an-ip", 10L).isFailure)

        val tempDir = Files.createTempDirectory("xray-exit-persist").toFile()
        try {
            SingBoxProfileRepository.clearCache()
            val profile = SingBoxProfile(
                id = "p1",
                name = "DE Node",
                protocol = "VLESS",
                rawUriOrJson = sampleVless
            )
            SingBoxProfileRepository.save(tempDir, SingBoxProfileStoreState(activeProfileId = "p1", profiles = listOf(profile)))
            SingBoxProfileRepository.updateTestResult(tempDir, "p1", parsed.latencyMs, parsed.ip, parsed.countryCode)
            SingBoxProfileRepository.flushPendingPingSave()
            SingBoxProfileRepository.clearCache()

            val reloaded = SingBoxProfileRepository.load(tempDir).profiles.first()
            assertEquals("198.51.100.77", reloaded.lastExitIp)
            assertEquals("DE", reloaded.lastCountry)
            assertEquals(155L, reloaded.lastPingMs)
        } finally {
            SingBoxProfileRepository.clearCache()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun connectBarStateMachineCoversAllStatesAndExitCheckFailure() {
        val idle = XrayConnectBarStateMachine.derive(TunnelSnapshot(phase = TunnelPhase.STOPPED), "Node A")
        assertEquals(ConnectBarStatus.IDLE, idle.status)
        assertEquals("Connect", idle.buttonLabel)
        assertEquals("Node A", idle.activeConfigName)

        val connecting = XrayConnectBarStateMachine.derive(TunnelSnapshot(phase = TunnelPhase.STARTING_CORE), "Node A")
        assertEquals(ConnectBarStatus.CONNECTING, connecting.status)
        assertEquals("Cancel", connecting.buttonLabel)

        val now = 100_000L
        val connected = XrayConnectBarStateMachine.derive(
            TunnelSnapshot(
                phase = TunnelPhase.VPN_CONNECTED,
                gatewayLabel = "Node A",
                verifiedPublicIp = "198.51.100.1",
                countryCode = "NL",
                latencyMs = 123L,
                connectedSinceMs = now - 65_000L
            ),
            activeProfileName = "Node A",
            nowMs = now
        )
        assertEquals(ConnectBarStatus.CONNECTED, connected.status)
        assertEquals("Disconnect", connected.buttonLabel)
        assertFalse(connected.exitCheckFailed)
        assertTrue(connected.statusLine.contains("01:05"))
        assertTrue(connected.statusLine.contains("198.51.100.1"))
        assertTrue(connected.statusLine.contains("123ms"))

        val exitFailed = XrayConnectBarStateMachine.derive(
            TunnelSnapshot(
                phase = TunnelPhase.VPN_CONNECTED,
                gatewayLabel = "Node A",
                connectedSinceMs = now - 5_000L,
                exitCheckFailed = true
            ),
            activeProfileName = "Node A",
            nowMs = now
        )
        assertTrue(exitFailed.exitCheckFailed)
        assertEquals(XrayConnectBarStateMachine.EXIT_CHECK_FAILED_LABEL, exitFailed.statusLine)

        val failed = XrayConnectBarStateMachine.derive(
            TunnelSnapshot(phase = TunnelPhase.ERROR, errorMessage = "handshake timeout"),
            activeProfileName = "Node A"
        )
        assertEquals(ConnectBarStatus.FAILED, failed.status)
        assertEquals("handshake timeout", failed.errorReason)
        assertNull(failed.exitIp)

        val switching = XrayConnectBarStateMachine.derive(
            TunnelSnapshot(phase = TunnelPhase.VPN_CONNECTED, gatewayLabel = "Node A"),
            activeProfileName = "Node B",
            isSwitching = true
        )
        assertEquals(ConnectBarStatus.CONNECTING, switching.status)
        assertTrue(switching.isSwitching)
        assertEquals("Switching…", switching.statusLine)
    }
}

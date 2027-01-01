package io.aethervpn.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class XrayProfileRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addSelectUpdateTestAndDeleteProfiles() {
        val dir = tempFolder.newFolder("xray_repo")
        val initial = XrayProfileRepository.load(dir)
        assertTrue(initial.profiles.isEmpty())
        assertNull(initial.activeProfile)

        val p1 = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#First"
        ).getOrThrow()
        val p2 = XrayProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.2:443#Second"
        ).getOrThrow()

        var state = XrayProfileRepository.load(dir)
        assertEquals(2, state.profiles.size)
        assertEquals(p1.id, state.activeProfile?.id)

        state = XrayProfileRepository.setActiveProfile(dir, p2.id)
        assertEquals(p2.id, state.activeProfile?.id)

        state = XrayProfileRepository.updateTestResult(dir, p2.id, pingMs = 135L, exitIp = "198.51.100.2", country = "DE")
        val updatedP2 = state.profiles.first { it.id == p2.id }
        assertEquals(135L, updatedP2.lastPingMs)
        assertEquals("198.51.100.2", updatedP2.lastExitIp)
        assertEquals("DE", updatedP2.lastCountry)

        state = XrayProfileRepository.deleteProfile(dir, p2.id)
        assertEquals(1, state.profiles.size)
        assertNotNull(state.activeProfile)
        assertEquals(p1.id, state.activeProfile?.id)
    }

    @Test
    fun vpnConfigMasterSwitchAndXrayOnlyPortIsolation() {
        val offConfig = VpnConfig(xrayEnabled = false, xrayOnly = true)
        assertFalse(offConfig.isXrayOnlyActive)
        assertEquals(VpnConfig.DEFAULT_SOCKS_PORT, offConfig.effectiveSocksPort)

        val onConfig = VpnConfig(xrayEnabled = true, xrayOnly = true)
        assertTrue(onConfig.isXrayOnlyActive)
        assertEquals(VpnConfig.XRAY_SOCKS_PORT, onConfig.effectiveSocksPort)
        assertEquals(1825, onConfig.effectiveSocksPort)
    }

    @Test
    fun vpnConfigBackupRoundTripPreservesXrayFlags() {
        val original = VpnConfig(xrayEnabled = true, xrayOnly = true)
        val restored = VpnConfig.fromBackupJson(original.toSafeBackupJson()).getOrThrow()
        assertTrue(restored.xrayEnabled)
        assertTrue(restored.xrayOnly)
        assertTrue(restored.isXrayOnlyActive)
    }

    @Test
    fun corruptPrimaryFileQuarantinedAndRecoversFromBackup() {
        val dir = tempFolder.newFolder("xray_corrupt_with_bak")
        XrayProfileRepository.clearCache()
        val p1 = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#First"
        ).getOrThrow()
        XrayProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.2:443#Second"
        ).getOrThrow()

        val bakFile = File(dir, XrayProfileRepository.STORE_BACKUP_FILENAME)
        assertTrue("Expected .bak to be created after second save", bakFile.exists())

        val primary = File(dir, "xray_profiles.json")
        primary.writeText("{corrupt json", Charsets.UTF_8)
        XrayProfileRepository.clearCache()

        val loaded = XrayProfileRepository.load(dir)
        assertNotNull("Expected loadError to be surfaced", loaded.loadError)
        assertNotNull("Expected global lastLoadError to be surfaced", XrayProfileRepository.lastLoadError)
        assertTrue("Expected backup file to stay intact", bakFile.exists())
        assertEquals(1, loaded.profiles.size)
        assertEquals(p1.id, loaded.profiles.first().id)

        val quarantined = dir.listFiles().orEmpty()
            .filter { it.name.startsWith(XrayProfileRepository.CORRUPT_STORE_PREFIX) }
        assertEquals("Expected corrupt file to be quarantined", 1, quarantined.size)
    }

    @Test
    fun corruptPrimaryFileWithoutBackupDoesNotCacheEmptyState() {
        val dir = tempFolder.newFolder("xray_corrupt_no_bak")
        XrayProfileRepository.clearCache()
        val primary = File(dir, "xray_profiles.json")
        primary.writeText("{not valid", Charsets.UTF_8)

        val loaded = XrayProfileRepository.load(dir)
        assertNotNull("Expected loadError to be surfaced", loaded.loadError)
        assertTrue(loaded.profiles.isEmpty())

        val quarantined = dir.listFiles().orEmpty()
            .filter { it.name.startsWith(XrayProfileRepository.CORRUPT_STORE_PREFIX) }
        assertEquals(1, quarantined.size)

        // Because empty state was NOT cached, writing a valid file directly is immediately seen on next load.
        val valid = """{"activeProfileId":"id1","profiles":[{"id":"id1","name":"Saved","protocol":"VLESS","rawUriOrJson":"vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443"}]}"""
        primary.writeText(valid, Charsets.UTF_8)
        val reloaded = XrayProfileRepository.load(dir)
        assertNull(reloaded.loadError)
        assertEquals(1, reloaded.profiles.size)
        assertEquals("Saved", reloaded.profiles.first().name)
    }

    @Test
    fun concurrentSavesDoNotCorruptStore() {
        val dir = tempFolder.newFolder("xray_concurrent_saves")
        XrayProfileRepository.clearCache()
        val threadCount = 8
        val iterationsPerThread = 6
        val pool = Executors.newFixedThreadPool(threadCount)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(threadCount)
        val failure = AtomicReference<Throwable?>(null)

        try {
            repeat(threadCount) { t ->
                pool.submit {
                    try {
                        startGate.await()
                        repeat(iterationsPerThread) { i ->
                            val state = XrayProfileStoreState(
                                activeProfileId = "p-$t-$i",
                                profiles = listOf(
                                    XrayProfile(
                                        id = "p-$t-$i",
                                        name = "Profile-$t-$i",
                                        protocol = "VLESS",
                                        rawUriOrJson = "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443#P$t-$i"
                                    )
                                )
                            )
                            XrayProfileRepository.save(dir, state)
                        }
                    } catch (e: Throwable) {
                        failure.compareAndSet(null, e)
                    } finally {
                        doneGate.countDown()
                    }
                }
            }
            startGate.countDown()
            assertTrue("Concurrent saves timed out", doneGate.await(15, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }

        assertNull("Unexpected failure during concurrent saves: ${failure.get()}", failure.get())
        XrayProfileRepository.clearCache()
        val finalState = XrayProfileRepository.load(dir)
        assertNull("Final store should load cleanly without error", finalState.loadError)
        assertEquals(1, finalState.profiles.size)
        val leftoverTmps = dir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue("Expected no leftover .tmp files, found: $leftoverTmps", leftoverTmps.isEmpty())
    }

    @Test
    fun filterProfilesByNameHostProtocolAndAliveOnly() {
        val p1 = XrayProfile(
            id = "p1",
            name = "Germany Fast",
            protocol = "VLESS",
            rawUriOrJson = "vless://11111111-2222-3333-4444-555555555555@de.example.com:443",
            lastPingMs = 85L,
            subscriptionId = "sub1"
        )
        val p2 = XrayProfile(
            id = "p2",
            name = "Netherlands Backup",
            protocol = "TROJAN",
            rawUriOrJson = "trojan://pass@nl.example.org:8443",
            lastPingMs = XrayProfileRepository.FAILED_PING_MS,
            subscriptionId = "sub1"
        )
        val p3 = XrayProfile(
            id = "p3",
            name = "Finland Relay",
            protocol = "VMESS",
            rawUriOrJson = "vmess://eyJhZGQiOiJmaS5leGFtcGxlLm5ldCJ9",
            lastPingMs = null,
            subscriptionId = null
        )
        val p4 = XrayProfile(
            id = "p4",
            name = "France Edge",
            protocol = "SHADOWSOCKS",
            rawUriOrJson = "ss://YWVzLTEyOC1nY206cGFzcw==@198.51.100.42:443",
            lastPingMs = 210L,
            subscriptionId = "sub2"
        )
        val hostMap = mapOf(
            "p1" to "de.example.com:443",
            "p2" to "nl.example.org:8443",
            "p3" to "fi.example.net:443",
            "p4" to "198.51.100.42:443"
        )
        val all = listOf(p1, p2, p3, p4)

        // By name (case-insensitive)
        assertEquals(
            listOf("p1"),
            XrayProfileRepository.filterProfiles(all, XrayProfileRepository.TAB_ALL_ID, query = "germany") { hostMap[it.id].orEmpty() }.map { it.id }
        )
        // By host
        assertEquals(
            listOf("p4"),
            XrayProfileRepository.filterProfiles(all, XrayProfileRepository.TAB_ALL_ID, query = "198.51.100.42") { hostMap[it.id].orEmpty() }.map { it.id }
        )
        // By protocol
        assertEquals(
            listOf("p2"),
            XrayProfileRepository.filterProfiles(all, XrayProfileRepository.TAB_ALL_ID, query = "trojan") { hostMap[it.id].orEmpty() }.map { it.id }
        )
        // Alive only (excludes null and FAILED_PING_MS)
        assertEquals(
            listOf("p1", "p4"),
            XrayProfileRepository.filterProfiles(all, XrayProfileRepository.TAB_ALL_ID, aliveOnly = true) { hostMap[it.id].orEmpty() }.map { it.id }
        )
        // Scoped to active card + aliveOnly
        assertEquals(
            listOf("p1"),
            XrayProfileRepository.filterProfiles(all, "sub1", aliveOnly = true) { hostMap[it.id].orEmpty() }.map { it.id }
        )
        // Scoped to active card + query mismatch
        assertTrue(
            XrayProfileRepository.filterProfiles(all, "sub1", query = "france") { hostMap[it.id].orEmpty() }.isEmpty()
        )
    }

    @Test
    fun restoreProfileRestoresSnapshotIndexPingAndActiveState() {
        val dir = tempFolder.newFolder("xray_undo_restore")
        XrayProfileRepository.clearCache()

        val p1 = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#One"
        ).getOrThrow()
        val p2 = XrayProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.2:443#Two"
        ).getOrThrow()
        val p3 = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.3:443?security=tls#Three"
        ).getOrThrow()

        XrayProfileRepository.setActiveProfile(dir, p2.id)
        var state = XrayProfileRepository.updateTestResult(
            dir,
            p2.id,
            pingMs = 112L,
            exitIp = "203.0.113.20",
            country = "DE"
        )
        val snapshot = state.profiles.first { it.id == p2.id }
        val originalIndex = state.profiles.indexOfFirst { it.id == p2.id }
        assertEquals(1, originalIndex)
        assertEquals(p2.id, state.activeProfileId)

        // Delete active middle profile
        state = XrayProfileRepository.deleteProfile(dir, p2.id)
        assertEquals(listOf(p1.id, p3.id), state.profiles.map { it.id })
        assertEquals(p1.id, state.activeProfileId)

        // Undo restore with active flag
        state = XrayProfileRepository.restoreProfile(
            filesDir = dir,
            profile = snapshot,
            index = originalIndex,
            restoreAsActive = true
        )
        assertEquals(listOf(p1.id, p2.id, p3.id), state.profiles.map { it.id })
        assertEquals(p2.id, state.activeProfileId)
        val restoredP2 = state.profiles[1]
        assertEquals(112L, restoredP2.lastPingMs)
        assertEquals("203.0.113.20", restoredP2.lastExitIp)
        assertEquals("DE", restoredP2.lastCountry)

        // Deleting and restoring a non-active profile keeps active profile unchanged
        val p3Snapshot = state.profiles.first { it.id == p3.id }
        state = XrayProfileRepository.deleteProfile(dir, p3.id)
        state = XrayProfileRepository.restoreProfile(
            filesDir = dir,
            profile = p3Snapshot,
            index = 2,
            restoreAsActive = false
        )
        assertEquals(p2.id, state.activeProfileId)
        assertEquals(listOf(p1.id, p2.id, p3.id), state.profiles.map { it.id })
    }

    @Test
    fun pingOnlySavesCoalesceWithoutRewritingBackupAndStructuralCancelsPending() {
        val dir = tempFolder.newFolder("xray_ping_coalesce")
        XrayProfileRepository.clearCache()
        val p1 = XrayProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#PingNode"
        ).getOrThrow()

        val bakFile = File(dir, XrayProfileRepository.STORE_BACKUP_FILENAME)
        assertFalse("No .bak should exist after initial single profile save", bakFile.exists())

        val beforePingWrites = XrayProfileRepository.pingSaveDiskWriteCount.get()
        // Rapid burst of ping-only updates should stay in RAM cache until debounce/flush.
        XrayProfileRepository.updateTestResult(dir, p1.id, 120L, null, null)
        XrayProfileRepository.updateTestResult(dir, p1.id, 95L, "198.51.100.9", "DE")
        XrayProfileRepository.updateTestResult(dir, p1.id, 88L, "198.51.100.9", "DE")

        assertEquals(beforePingWrites, XrayProfileRepository.pingSaveDiskWriteCount.get())
        assertEquals(88L, XrayProfileRepository.load(dir).profiles.first().lastPingMs)

        // Explicit flush performs exactly 1 coalesced disk write without creating .bak.
        XrayProfileRepository.flushPendingPingSave()
        assertEquals(beforePingWrites + 1, XrayProfileRepository.pingSaveDiskWriteCount.get())
        assertFalse("Ping-only save must not rewrite .bak", bakFile.exists())

        // Reloading from disk confirms coalesced final ping value persisted.
        XrayProfileRepository.clearCache()
        val reloaded = XrayProfileRepository.load(dir).profiles.first()
        assertEquals(88L, reloaded.lastPingMs)
        assertEquals("DE", reloaded.lastCountry)

        // Structural save cancels any pending ping-only save and creates .bak.
        XrayProfileRepository.updateTestResult(dir, p1.id, 77L, "198.51.100.9", "DE")
        val beforeStructuralPingWrites = XrayProfileRepository.pingSaveDiskWriteCount.get()
        XrayProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.2:443#SecondNode"
        ).getOrThrow()
        assertTrue("Structural save must create .bak", bakFile.exists())
        XrayProfileRepository.flushPendingPingSave()
        assertEquals(beforeStructuralPingWrites, XrayProfileRepository.pingSaveDiskWriteCount.get())
        assertEquals(77L, XrayProfileRepository.load(dir).profiles.first { it.id == p1.id }.lastPingMs)
    }
}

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

class SingBoxProfileRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addSelectUpdateTestAndDeleteProfiles() {
        val dir = tempFolder.newFolder("singbox_repo")
        val initial = SingBoxProfileRepository.load(dir)
        assertTrue(initial.profiles.isEmpty())
        assertNull(initial.activeProfile)

        val p1 = SingBoxProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#First"
        ).getOrThrow()
        val p2 = SingBoxProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.2:443#Second"
        ).getOrThrow()

        var state = SingBoxProfileRepository.load(dir)
        assertEquals(2, state.profiles.size)
        assertEquals(p1.id, state.activeProfile?.id)

        state = SingBoxProfileRepository.setActiveProfile(dir, p2.id)
        assertEquals(p2.id, state.activeProfile?.id)

        state = SingBoxProfileRepository.updateTestResult(dir, p2.id, pingMs = 135L, exitIp = "198.51.100.2", country = "DE")
        val updatedP2 = state.profiles.first { it.id == p2.id }
        assertEquals(135L, updatedP2.lastPingMs)
        assertEquals("198.51.100.2", updatedP2.lastExitIp)
        assertEquals("DE", updatedP2.lastCountry)

        state = SingBoxProfileRepository.deleteProfile(dir, p2.id)
        assertEquals(1, state.profiles.size)
        assertNotNull(state.activeProfile)
        assertEquals(p1.id, state.activeProfile?.id)
    }

    @Test
    fun vpnConfigMasterSwitchAndSingBoxOnlyPortIsolation() {
        val offConfig = VpnConfig(singBoxEnabled = false, singBoxOnly = true)
        assertFalse(offConfig.isSingBoxOnlyActive)
        assertEquals(VpnConfig.DEFAULT_SOCKS_PORT, offConfig.effectiveSocksPort)

        val onConfig = VpnConfig(singBoxEnabled = true, singBoxOnly = true)
        assertTrue(onConfig.isSingBoxOnlyActive)
        assertEquals(VpnConfig.SING_BOX_SOCKS_PORT, onConfig.effectiveSocksPort)
        assertEquals(1825, onConfig.effectiveSocksPort)
    }

    @Test
    fun vpnConfigBackupRoundTripPreservesSingBoxFlags() {
        val original = VpnConfig(singBoxEnabled = true, singBoxOnly = true)
        val restored = VpnConfig.fromBackupJson(original.toSafeBackupJson()).getOrThrow()
        assertTrue(restored.singBoxEnabled)
        assertTrue(restored.singBoxOnly)
        assertTrue(restored.isSingBoxOnlyActive)
    }

    @Test
    fun corruptPrimaryFileQuarantinedAndRecoversFromBackup() {
        val dir = tempFolder.newFolder("singbox_corrupt_with_bak")
        SingBoxProfileRepository.clearCache()
        val p1 = SingBoxProfileRepository.addProfile(
            dir,
            "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443?security=tls#First"
        ).getOrThrow()
        SingBoxProfileRepository.addProfile(
            dir,
            "trojan://pass@198.51.100.2:443#Second"
        ).getOrThrow()

        val bakFile = File(dir, SingBoxProfileRepository.STORE_BACKUP_FILENAME)
        assertTrue("Expected .bak to be created after second save", bakFile.exists())

        val primary = File(dir, "singbox_profiles.json")
        primary.writeText("{corrupt json", Charsets.UTF_8)
        SingBoxProfileRepository.clearCache()

        val loaded = SingBoxProfileRepository.load(dir)
        assertNotNull("Expected loadError to be surfaced", loaded.loadError)
        assertNotNull("Expected global lastLoadError to be surfaced", SingBoxProfileRepository.lastLoadError)
        assertTrue("Expected backup file to stay intact", bakFile.exists())
        assertEquals(1, loaded.profiles.size)
        assertEquals(p1.id, loaded.profiles.first().id)

        val quarantined = dir.listFiles().orEmpty()
            .filter { it.name.startsWith(SingBoxProfileRepository.CORRUPT_STORE_PREFIX) }
        assertEquals("Expected corrupt file to be quarantined", 1, quarantined.size)
    }

    @Test
    fun corruptPrimaryFileWithoutBackupDoesNotCacheEmptyState() {
        val dir = tempFolder.newFolder("singbox_corrupt_no_bak")
        SingBoxProfileRepository.clearCache()
        val primary = File(dir, "singbox_profiles.json")
        primary.writeText("{not valid", Charsets.UTF_8)

        val loaded = SingBoxProfileRepository.load(dir)
        assertNotNull("Expected loadError to be surfaced", loaded.loadError)
        assertTrue(loaded.profiles.isEmpty())

        val quarantined = dir.listFiles().orEmpty()
            .filter { it.name.startsWith(SingBoxProfileRepository.CORRUPT_STORE_PREFIX) }
        assertEquals(1, quarantined.size)

        // Because empty state was NOT cached, writing a valid file directly is immediately seen on next load.
        val valid = """{"activeProfileId":"id1","profiles":[{"id":"id1","name":"Saved","protocol":"VLESS","rawUriOrJson":"vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443"}]}"""
        primary.writeText(valid, Charsets.UTF_8)
        val reloaded = SingBoxProfileRepository.load(dir)
        assertNull(reloaded.loadError)
        assertEquals(1, reloaded.profiles.size)
        assertEquals("Saved", reloaded.profiles.first().name)
    }

    @Test
    fun concurrentSavesDoNotCorruptStore() {
        val dir = tempFolder.newFolder("singbox_concurrent_saves")
        SingBoxProfileRepository.clearCache()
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
                            val state = SingBoxProfileStoreState(
                                activeProfileId = "p-$t-$i",
                                profiles = listOf(
                                    SingBoxProfile(
                                        id = "p-$t-$i",
                                        name = "Profile-$t-$i",
                                        protocol = "VLESS",
                                        rawUriOrJson = "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443#P$t-$i"
                                    )
                                )
                            )
                            SingBoxProfileRepository.save(dir, state)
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
        SingBoxProfileRepository.clearCache()
        val finalState = SingBoxProfileRepository.load(dir)
        assertNull("Final store should load cleanly without error", finalState.loadError)
        assertEquals(1, finalState.profiles.size)
        val leftoverTmps = dir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue("Expected no leftover .tmp files, found: $leftoverTmps", leftoverTmps.isEmpty())
    }
}

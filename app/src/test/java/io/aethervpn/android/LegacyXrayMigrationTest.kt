package io.aethervpn.android

import android.content.SharedPreferences
import io.aethervpn.android.core.CacheHygiene
import io.aethervpn.android.core.ChainMode
import io.aethervpn.android.core.LegacyXrayMigration
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.XrayProfileRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LegacyXrayMigrationTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun migratePrefsCopiesLegacyKeysAndChainModeWithoutOverwritingNewKeys() {
        val prefs = InMemorySharedPreferences(
            mutableMapOf(
                "sing_box_enabled" to true,
                "sing_box_only" to false,
                "chain_mode" to "SINGBOX_TO_WARP",
                "sb_go_mem_limit" to "64MiB",
                "sb_go_max_procs" to "2",
                "sb_go_gc" to "50",
                "sb_log_level" to "info",
                "sb_speed_test_url" to "https://example.com/1mb",
                "sb_dpi_force_strategy" to "shard",
                "sb_dpi_settle_floor_ms" to 15,
                "sb_dpi_settle_rtt_pct" to 20,
                "sb_dpi_burst_rx_bytes" to 32768,
                "sb_dpi_shard_chunk_min" to 4,
                "sb_dpi_shard_max_segments" to 64,
                // Pre-existing new key must NOT be overwritten
                "xray_log_level" to "error"
            )
        )

        val migrated = LegacyXrayMigration.migratePrefsIfNeeded(prefs)
        assertTrue(migrated)
        assertTrue(prefs.getBoolean(LegacyXrayMigration.PREFS_MIGRATED_KEY, false))

        assertTrue(prefs.getBoolean("xray_enabled", false))
        assertFalse(prefs.getBoolean("xray_only", true))
        assertEquals(ChainMode.XRAY_TO_WARP.name, prefs.getString("chain_mode", null))
        assertEquals("64MiB", prefs.getString("xray_go_mem_limit", null))
        assertEquals("2", prefs.getString("xray_go_max_procs", null))
        assertEquals("50", prefs.getString("xray_go_gc", null))
        assertEquals("error", prefs.getString("xray_log_level", null))
        assertEquals("https://example.com/1mb", prefs.getString("xray_speed_test_url", null))
        assertEquals("shard", prefs.getString("xray_dpi_force_strategy", null))
        assertEquals(15, prefs.getInt("xray_dpi_settle_floor_ms", 0))
        assertEquals(20, prefs.getInt("xray_dpi_settle_rtt_pct", 0))
        assertEquals(32768, prefs.getInt("xray_dpi_burst_rx_bytes", 0))
        assertEquals(4, prefs.getInt("xray_dpi_shard_chunk_min", 0))
        assertEquals(64, prefs.getInt("xray_dpi_shard_max_segments", 0))

        // Second call is a no-op
        assertFalse(LegacyXrayMigration.migratePrefsIfNeeded(prefs))
    }

    @Test
    fun backupJsonLoadsLegacyFieldsAndChainModeIntact() {
        val rawJson = """
            {
              "singBoxEnabled": true,
              "singBoxOnly": false,
              "chainMode": "WARP_TO_SINGBOX",
              "sbGoMemLimit": "48MiB",
              "sbGoMaxProcs": "1",
              "sbGoGc": "25",
              "sbLogLevel": "debug",
              "sbSpeedTestUrl": "https://example.com/test",
              "sbDpiForceStrategy": "combo",
              "sbDpiSettleFloorMs": 12
            }
        """.trimIndent()

        val config = VpnConfig.fromBackupJson(rawJson).getOrThrow()
        assertTrue(config.xrayEnabled)
        assertFalse(config.xrayOnly)
        assertEquals(ChainMode.WARP_TO_XRAY, config.chainMode)
        assertEquals("48MiB", config.xrayGoMemLimit)
        assertEquals("1", config.xrayGoMaxProcs)
        assertEquals("25", config.xrayGoGc)
        assertEquals("debug", config.xrayLogLevel)
        assertEquals("https://example.com/test", config.xraySpeedTestUrl)
        assertEquals("combo", config.xrayDpiForceStrategy)
        assertEquals(12, config.xrayDpiSettleFloorMs)
    }

    @Test
    fun legacyProfileFileLoadsIntactPreservesActiveProfileAndWritesNewStore() {
        XrayProfileRepository.clearCache()
        val filesDir = tempDir.newFolder("files-legacy-store")
        val legacyFile = File(filesDir, LegacyXrayMigration.LEGACY_PROFILE_STORE_FILENAME)
        legacyFile.writeText(
            """
            {
              "activeProfileId": "p2",
              "selectedTabId": "sub1",
              "profiles": [
                {"id": "p1", "name": "Node 1", "protocol": "VLESS", "rawUriOrJson": "vless://11111111-1111-1111-1111-111111111111@a.example:443#Node1"},
                {"id": "p2", "name": "Node 2", "protocol": "VLESS", "rawUriOrJson": "vless://22222222-2222-2222-2222-222222222222@b.example:443#Node2", "lastPingMs": 123, "subscriptionId": "sub1"}
              ],
              "subscriptions": [
                {"id": "sub1", "name": "Main Sub", "url": "https://example.com/sub"}
              ]
            }
            """.trimIndent(),
            Charsets.UTF_8
        )

        val state = XrayProfileRepository.load(filesDir)
        assertNull(state.loadError)
        assertEquals("p2", state.activeProfileId)
        assertEquals("Node 2", state.activeProfile?.name)
        assertEquals(2, state.profiles.size)
        assertEquals(1, state.subscriptions.size)
        assertEquals("sub1", state.selectedTabId)
        assertEquals(123L, state.activeProfile?.lastPingMs)

        // New store written; legacy file kept intact for rollback safety
        val newStore = File(filesDir, "xray_profiles.json")
        assertTrue(newStore.exists())
        assertTrue(legacyFile.exists())
    }

    @Test
    fun legacyProfileBackupRecoversWhenPrimaryMissingOrCorrupt() {
        XrayProfileRepository.clearCache()
        val filesDir = tempDir.newFolder("files-legacy-bak")
        val legacyFile = File(filesDir, LegacyXrayMigration.LEGACY_PROFILE_STORE_FILENAME)
        val legacyBak = File(filesDir, LegacyXrayMigration.LEGACY_PROFILE_BACKUP_FILENAME)
        legacyFile.writeText("{not-valid-json", Charsets.UTF_8)
        legacyBak.writeText(
            """
            {
              "activeProfileId": "p-bak",
              "profiles": [
                {"id": "p-bak", "name": "Backup Node", "protocol": "VMESS", "rawUriOrJson": "vmess://abc"}
              ]
            }
            """.trimIndent(),
            Charsets.UTF_8
        )

        val state = XrayProfileRepository.load(filesDir)
        assertNotNull(state.loadError)
        assertEquals("p-bak", state.activeProfileId)
        assertEquals(1, state.profiles.size)
        assertEquals("Backup Node", state.profiles.first().name)
        assertTrue(File(filesDir, "xray_profiles.json").exists())
    }

    @Test
    fun cacheHygienePurgesBothXrayAndLegacyTestDirs() {
        val cacheDir = tempDir.newFolder("cache")
        val newDir = File(cacheDir, "xray-test").apply { mkdirs(); File(this, "a.json").writeText("{}") }
        val oldDir = File(cacheDir, LegacyXrayMigration.LEGACY_CACHE_SUBDIR).apply { mkdirs(); File(this, "b.json").writeText("{}") }

        CacheHygiene.purgeStaleCache(cacheDir)
        assertFalse(newDir.exists())
        assertFalse(oldDir.exists())
    }

    private class InMemorySharedPreferences(
        private val data: MutableMap<String, Any?> = mutableMapOf()
    ) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String, defValue: String?): String? = (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false
            override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor = apply { pending[key] = values?.toSet() }
            override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { pending[key] = value }
            override fun remove(key: String): SharedPreferences.Editor = apply { removals.add(key) }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                removals.forEach { data.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }
}

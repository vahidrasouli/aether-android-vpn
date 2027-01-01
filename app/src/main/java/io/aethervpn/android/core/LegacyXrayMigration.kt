package io.aethervpn.android.core

import android.content.SharedPreferences
import org.json.JSONObject
import java.io.File

/**
 * Isolated legacy migration module for Phase 11 (sing-box -> Xray purge).
 *
 * This file is the sole production location allowed to reference legacy `singbox` /
 * `sing_box` / `SINGBOX` / `sb_*` identifiers so existing user SharedPreferences,
 * backup JSONs, and profile stores migrate losslessly with zero behavior change.
 */
object LegacyXrayMigration {
    const val PREFS_MIGRATED_KEY = "xray_prefs_migrated_v1"

    const val LEGACY_PROFILE_STORE_FILENAME = "singbox_profiles.json"
    const val LEGACY_PROFILE_BACKUP_FILENAME = "$LEGACY_PROFILE_STORE_FILENAME.bak"
    const val LEGACY_CACHE_SUBDIR = "singbox-test"

    private val BOOLEAN_KEY_MAP = mapOf(
        "sing_box_enabled" to "xray_enabled",
        "sing_box_only" to "xray_only"
    )

    private val STRING_KEY_MAP = mapOf(
        "sb_go_mem_limit" to "xray_go_mem_limit",
        "sb_go_max_procs" to "xray_go_max_procs",
        "sb_go_gc" to "xray_go_gc",
        "sb_log_level" to "xray_log_level",
        "sb_speed_test_url" to "xray_speed_test_url",
        "sb_dpi_force_strategy" to "xray_dpi_force_strategy"
    )

    private val INT_KEY_MAP = mapOf(
        "sb_dpi_settle_floor_ms" to "xray_dpi_settle_floor_ms",
        "sb_dpi_settle_rtt_pct" to "xray_dpi_settle_rtt_pct",
        "sb_dpi_burst_rx_bytes" to "xray_dpi_burst_rx_bytes",
        "sb_dpi_burst_tx_bytes" to "xray_dpi_burst_tx_bytes",
        "sb_dpi_sustained_rx_bytes" to "xray_dpi_sustained_rx_bytes",
        "sb_dpi_sustained_tx_bytes" to "xray_dpi_sustained_tx_bytes",
        "sb_dpi_prewarm_max_per_key" to "xray_dpi_prewarm_max_per_key",
        "sb_dpi_prewarm_idle_secs" to "xray_dpi_prewarm_idle_secs",
        "sb_dpi_shard_chunk_min" to "xray_dpi_shard_chunk_min",
        "sb_dpi_shard_chunk_max" to "xray_dpi_shard_chunk_max",
        "sb_dpi_shard_delay_min_ms" to "xray_dpi_shard_delay_min_ms",
        "sb_dpi_shard_delay_max_ms" to "xray_dpi_shard_delay_max_ms",
        "sb_dpi_shard_budget_ms" to "xray_dpi_shard_budget_ms",
        "sb_dpi_shard_max_segments" to "xray_dpi_shard_max_segments"
    )

    private val CHAIN_MODE_NAME_MAP = mapOf(
        "SINGBOX_ONLY" to ChainMode.XRAY_ONLY.name,
        "SINGBOX_TO_WARP" to ChainMode.XRAY_TO_WARP.name,
        "SINGBOX_TO_PSIPHON" to ChainMode.XRAY_TO_PSIPHON.name,
        "SINGBOX_TO_WARP_TO_PSIPHON" to ChainMode.XRAY_TO_WARP_TO_PSIPHON.name,
        "SINGBOX_TO_PSIPHON_TO_WARP" to ChainMode.XRAY_TO_PSIPHON_TO_WARP.name,
        "WARP_TO_SINGBOX" to ChainMode.WARP_TO_XRAY.name,
        "PSIPHON_TO_SINGBOX" to ChainMode.PSIPHON_TO_XRAY.name
    )

    private val BACKUP_KEY_MAP = mapOf(
        "singBoxEnabled" to "xrayEnabled",
        "singBoxOnly" to "xrayOnly",
        "sbGoMemLimit" to "xrayGoMemLimit",
        "sbGoMaxProcs" to "xrayGoMaxProcs",
        "sbGoGc" to "xrayGoGc",
        "sbLogLevel" to "xrayLogLevel",
        "sbSpeedTestUrl" to "xraySpeedTestUrl",
        "sbDpiSettleFloorMs" to "xrayDpiSettleFloorMs",
        "sbDpiSettleRttPct" to "xrayDpiSettleRttPct",
        "sbDpiBurstRxBytes" to "xrayDpiBurstRxBytes",
        "sbDpiBurstTxBytes" to "xrayDpiBurstTxBytes",
        "sbDpiSustainedRxBytes" to "xrayDpiSustainedRxBytes",
        "sbDpiSustainedTxBytes" to "xrayDpiSustainedTxBytes",
        "sbDpiPrewarmMaxPerKey" to "xrayDpiPrewarmMaxPerKey",
        "sbDpiPrewarmIdleSecs" to "xrayDpiPrewarmIdleSecs",
        "sbDpiForceStrategy" to "xrayDpiForceStrategy",
        "sbDpiShardChunkMin" to "xrayDpiShardChunkMin",
        "sbDpiShardChunkMax" to "xrayDpiShardChunkMax",
        "sbDpiShardDelayMinMs" to "xrayDpiShardDelayMinMs",
        "sbDpiShardDelayMaxMs" to "xrayDpiShardDelayMaxMs",
        "sbDpiShardBudgetMs" to "xrayDpiShardBudgetMs",
        "sbDpiShardMaxSegments" to "xrayDpiShardMaxSegments"
    )

    fun mapLegacyChainModeName(raw: String?): String? {
        if (raw.isNullOrBlank()) return raw
        return CHAIN_MODE_NAME_MAP[raw] ?: raw
    }

    /**
     * One-time, idempotent migration of legacy SharedPreferences keys to `xray_*`.
     * Never overwrites a new key that already exists; preserves legacy keys untouched
     * for rollback safety.
     */
    fun migratePrefsIfNeeded(prefs: SharedPreferences): Boolean {
        if (prefs.getBoolean(PREFS_MIGRATED_KEY, false)) return false

        val editor = prefs.edit()
        var migratedAny = false

        for ((oldKey, newKey) in BOOLEAN_KEY_MAP) {
            if (!prefs.contains(newKey) && prefs.contains(oldKey)) {
                editor.putBoolean(newKey, prefs.getBoolean(oldKey, false))
                migratedAny = true
            }
        }
        for ((oldKey, newKey) in STRING_KEY_MAP) {
            if (!prefs.contains(newKey) && prefs.contains(oldKey)) {
                prefs.getString(oldKey, null)?.let {
                    editor.putString(newKey, it)
                    migratedAny = true
                }
            }
        }
        for ((oldKey, newKey) in INT_KEY_MAP) {
            if (!prefs.contains(newKey) && prefs.contains(oldKey)) {
                editor.putInt(newKey, prefs.getInt(oldKey, 0))
                migratedAny = true
            }
        }
        if (prefs.contains("chain_mode")) {
            val raw = prefs.getString("chain_mode", null)
            val mapped = mapLegacyChainModeName(raw)
            if (mapped != null && mapped != raw) {
                editor.putString("chain_mode", mapped)
                migratedAny = true
            }
        }

        editor.putBoolean(PREFS_MIGRATED_KEY, true).apply()
        return migratedAny
    }

    /**
     * Copies any legacy field present in a backup JSON into its new `xray*` key
     * when the new key is absent, and normalizes legacy `chainMode` enum names.
     */
    fun normalizeBackupJson(json: JSONObject) {
        for ((oldKey, newKey) in BACKUP_KEY_MAP) {
            if (!json.has(newKey) && json.has(oldKey)) {
                json.put(newKey, json.get(oldKey))
            }
        }
        if (json.has("chainMode")) {
            val raw = json.optString("chainMode")
            val mapped = mapLegacyChainModeName(raw)
            if (mapped != null && mapped != raw) {
                json.put("chainMode", mapped)
            }
        }
    }

    fun legacyProfileStoreFile(filesDir: File): File =
        File(filesDir, LEGACY_PROFILE_STORE_FILENAME)

    fun legacyProfileBackupFile(filesDir: File): File =
        File(filesDir, LEGACY_PROFILE_BACKUP_FILENAME)
}

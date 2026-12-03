package io.aethervpn.android.core

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages Sing-box 1.12 binary rule-set (`.srs`) cache paths, status formatting,
 * and safe cache clearing so rule-sets refresh on next connect.
 */
object SingBoxRuleSetManager {

    const val TAG_ADS = "geosite-category-ads-all"
    const val TAG_GEOSITE_IR = "geosite-ir"
    const val TAG_GEOIP_IR = "geoip-ir"

    const val URL_ADS =
        "https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-category-ads-all.srs"
    const val URL_GEOSITE_IR =
        "https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-category-ir.srs"
    const val URL_GEOIP_IR =
        "https://raw.githubusercontent.com/SagerNet/sing-geoip/rule-set/geoip-ir.srs"

    fun getRuleSetsDir(context: Context): File = File(context.filesDir, "rulesets")

    fun getCacheDbFile(context: Context): File = File(context.cacheDir, "singbox_cache.db")

    fun getCacheStatus(context: Context): String =
        getCacheStatus(getRuleSetsDir(context), getCacheDbFile(context))

    fun getCacheStatus(ruleSetsDir: File, cacheDbFile: File): String {
        val files = collectCachedFiles(ruleSetsDir, cacheDbFile)
        if (files.isEmpty()) return "Not cached"

        val totalBytes = files.sumOf { it.length() }
        val latestModified = files.maxOfOrNull { it.lastModified() } ?: 0L
        val sizeStr = formatSize(totalBytes)
        val timeStr = if (latestModified > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(latestModified))
        } else {
            "Unknown"
        }
        return "$sizeStr • Updated $timeStr"
    }

    fun clearCache(context: Context): Boolean =
        clearCache(getRuleSetsDir(context), getCacheDbFile(context))

    fun clearCache(ruleSetsDir: File, cacheDbFile: File): Boolean {
        var allDeleted = true
        if (ruleSetsDir.exists()) {
            ruleSetsDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(".srs", ignoreCase = true)) {
                    if (!file.delete()) allDeleted = false
                }
            }
        }
        if (cacheDbFile.exists() && !cacheDbFile.delete()) {
            allDeleted = false
        }
        listOf("-wal", "-shm", "-journal", ".lock").forEach { suffix ->
            val sidecar = File(cacheDbFile.parentFile, "${cacheDbFile.name}$suffix")
            if (sidecar.exists() && !sidecar.delete()) {
                allDeleted = false
            }
        }
        return allDeleted
    }

    private fun collectCachedFiles(ruleSetsDir: File, cacheDbFile: File): List<File> {
        val result = mutableListOf<File>()
        if (ruleSetsDir.exists() && ruleSetsDir.isDirectory) {
            ruleSetsDir.listFiles()?.filterTo(result) {
                it.isFile && it.name.endsWith(".srs", ignoreCase = true) && it.length() > 0L
            }
        }
        if (cacheDbFile.exists() && cacheDbFile.isFile && cacheDbFile.length() > 0L) {
            result.add(cacheDbFile)
        }
        return result
    }

    private fun formatSize(bytes: Long): String {
        return if (bytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(if (bytes > 0L) 0.1 else 0.0)
            String.format(Locale.US, "%.1f KB", kb)
        }
    }
}

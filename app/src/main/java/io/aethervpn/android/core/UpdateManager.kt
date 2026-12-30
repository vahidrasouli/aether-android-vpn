package io.aethervpn.android.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import io.aethervpn.android.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicLongArray
import java.util.zip.Deflater
import kotlin.coroutines.coroutineContext

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        // Stable release > pre-release for the same major.minor.patch
        return when {
            preRelease == null && other.preRelease == null -> 0
            preRelease == null -> 1
            other.preRelease == null -> -1
            else -> comparePreRelease(preRelease, other.preRelease)
        }
    }

    override fun toString(): String = buildString {
        append("$major.$minor.$patch")
        if (!preRelease.isNullOrBlank()) {
            append("-$preRelease")
        }
    }

    companion object {
        private val SEMVER_REGEX =
            Regex("""^[vV]?(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")

        fun parse(raw: String): SemVer? {
            val trimmed = raw.trim()
            val match = SEMVER_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null
            val pre = match.groupValues[4].ifEmpty { null }
            return SemVer(major, minor, patch, pre)
        }

        fun isNewerVersion(remote: String, current: String): Boolean {
            val remoteVer = parse(remote) ?: return false
            val currentVer = parse(current) ?: return false
            return remoteVer > currentVer
        }

        private fun comparePreRelease(a: String, b: String): Int {
            val partsA = a.split('.')
            val partsB = b.split('.')
            val count = maxOf(partsA.size, partsB.size)
            for (i in 0 until count) {
                val pa = partsA.getOrNull(i) ?: return -1
                val pb = partsB.getOrNull(i) ?: return 1
                val na = pa.toIntOrNull()
                val nb = pb.toIntOrNull()
                val cmp = when {
                    na != null && nb != null -> na.compareTo(nb)
                    na != null -> -1 // Numeric identifiers have lower precedence than non-numeric
                    nb != null -> 1
                    else -> pa.compareTo(pb)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }
}

data class DebugBuildVersion(
    val baseSemVer: SemVer,
    val buildNumber: Int?,
    val isLocal: Boolean,
    val rawVersion: String
) {
    fun isNewerThan(currentRaw: String): Boolean {
        val currentDebug = parse(currentRaw)
        val currentBase = currentDebug?.baseSemVer ?: SemVer.parse(currentRaw)?.let {
            SemVer(it.major, it.minor, it.patch)
        } ?: return false

        if (baseSemVer > currentBase) return true
        if (baseSemVer < currentBase) return false

        if (currentDebug == null) {
            return buildNumber != null
        }
        if (currentDebug.isLocal && buildNumber != null) {
            return true
        }
        val remoteNum = buildNumber ?: return false
        val currentNum = currentDebug.buildNumber ?: return false
        return remoteNum > currentNum
    }

    companion object {
        private val DEBUG_VERSION_REGEX =
            Regex("""(?:^|aether-android-arm64-)[vV]?(\d+)\.(\d+)\.(\d+)-debug[.-](?:b?(\d+)(?:-[0-9A-Za-z]+)?|(local))(?:\.apk)?$""")

        fun parse(raw: String): DebugBuildVersion? {
            val trimmed = raw.trim()
            val match = DEBUG_VERSION_REGEX.find(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val buildNum = match.groupValues[4].takeIf { it.isNotEmpty() }?.toIntOrNull()
            val isLocal = match.groupValues[5] == "local"
            val normalized = trimmed
                .removePrefix("aether-android-arm64-")
                .removeSuffix(".apk")
                .removePrefix("v")
                .removePrefix("V")
            return DebugBuildVersion(
                baseSemVer = SemVer(major, minor, patch),
                buildNumber = buildNum,
                isLocal = isLocal,
                rawVersion = normalized
            )
        }
    }
}

data class DeltaPatchEntry(
    val fromVersionCode: Int,
    val patchAssetName: String,
    val patchSize: Long,
    val patchSha256: String,
    val patchDownloadUrl: String? = null,
    val fromApkSize: Long = -1L,
    val fromApkSha256: String = "",
    val toVersionCode: Int = -1,
    val toApkSize: Long = -1L,
    val toApkSha256: String = ""
)

data class SplitDeltaPatchEntry(
    val fromVersionCode: Int,
    val apkNoXrayPatchAssetName: String,
    val apkNoXrayPatchSize: Long,
    val apkNoXrayPatchSha256: String,
    val apkNoXrayPatchDownloadUrl: String? = null,
    val xrayPatchAssetName: String,
    val xrayPatchSize: Long,
    val xrayPatchSha256: String,
    val xrayPatchDownloadUrl: String? = null,
    val xrayUnchanged: Boolean,
    val combinedSize: Long,
    val oldXrayDataOffset: Long,
    val oldXrayCompressedSize: Long,
    val newXrayDataOffset: Long,
    val newXrayCompressedSize: Long,
    val newXrayCompressedSha256: String,
    val newXrayRawSha256: String,
    val xrayDeflateLevel: Int,
    val xrayDeflateMemLevel: Int = 8,
    val fromApkSize: Long = -1L,
    val fromApkSha256: String = "",
    val oldXrayRawSha256: String = "",
    val toVersionCode: Int = -1,
    val toApkSize: Long = -1L,
    val toApkSha256: String = ""
)

data class DeltaChainStep(
    val fromVersionCode: Int,
    val toVersionCode: Int,
    val toApkSize: Long,
    val toApkSha256: String,
    val splitEntry: SplitDeltaPatchEntry? = null,
    val fullDeltaEntry: DeltaPatchEntry? = null
) {
    val isSplit: Boolean get() = splitEntry != null
    val downloadBytes: Long
        get() = splitEntry?.combinedSize ?: fullDeltaEntry?.patchSize ?: 0L
}

data class ChainResolutionResult(
    val steps: List<DeltaChainStep>,
    val totalBytes: Long,
    val reasonCode: String
)

data class BaseApkIdentity(
    val versionCode: Int,
    val size: Long,
    val sha256: String
)

enum class UpdatePath {
    SPLIT_DELTA,
    FULL_DELTA,
    CHAINED_DELTA,
    FULL_APK
}

data class SelectedUpdatePlan(
    val path: UpdatePath,
    val downloadBytes: Long,
    val fullBytes: Long,
    val savedPercent: Int,
    val partFiles: List<Pair<String, Boolean>>,
    val reasonCode: String,
    val splitEntry: SplitDeltaPatchEntry? = null,
    val fullDeltaEntry: DeltaPatchEntry? = null,
    val chainSteps: List<DeltaChainStep> = emptyList(),
    val fullAssetName: String,
    val fullDownloadUrl: String? = null
)

data class DeltaManifest(
    val toVersionCode: Int,
    val toVersionName: String,
    val fullAssetName: String,
    val fullSize: Long,
    val targetApkSha256: String,
    val matchedPatch: DeltaPatchEntry? = null,
    val matchedSplitPatch: SplitDeltaPatchEntry? = null,
    val allPatches: List<DeltaPatchEntry> = emptyList(),
    val allSplitPatches: List<SplitDeltaPatchEntry> = emptyList()
)

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val htmlUrl: String,
    val deltaManifest: DeltaManifest? = null
)

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val percent: Int,
    val speedBytesPerSec: Long = 0L
) {
    fun formatLabel(): String {
        val dlMb = downloadedBytes / (1024.0 * 1024.0)
        val speedSuffix = formatSpeedSuffix(speedBytesPerSec)
        return if (totalBytes > 0L) {
            val totMb = totalBytes / (1024.0 * 1024.0)
            String.format(java.util.Locale.US, "%d%% • %.1f / %.1f MB%s", percent, dlMb, totMb, speedSuffix)
        } else {
            String.format(java.util.Locale.US, "%.1f MB%s", dlMb, speedSuffix)
        }
    }

    companion object {
        private fun formatSpeedSuffix(bytesPerSec: Long): String {
            if (bytesPerSec <= 0L) return ""
            return if (bytesPerSec >= 1024L * 1024L) {
                String.format(java.util.Locale.US, " • %.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
            } else {
                String.format(java.util.Locale.US, " • %.0f KB/s", bytesPerSec / 1024.0)
            }
        }
    }
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Unavailable(val message: String) : UpdateCheckResult
}

enum class UpdateInstallPhase {
    IDLE,
    INSTALLING,
    FAILED,
    SUCCEEDED
}

data class UpdateInstallSnapshot(
    val phase: UpdateInstallPhase = UpdateInstallPhase.IDLE,
    val statusMessage: String? = null,
    val awaitingUserConfirmation: Boolean = false,
    val failureReasonCode: String? = null
) {
    val isInstallLocked: Boolean get() = phase == UpdateInstallPhase.INSTALLING
}

object UpdateInstallStateStore {
    private val _state = MutableStateFlow(UpdateInstallSnapshot())
    val state: StateFlow<UpdateInstallSnapshot> = _state.asStateFlow()

    fun beginInstalling(message: String = "Installing update…") {
        _state.value = UpdateInstallSnapshot(
            phase = UpdateInstallPhase.INSTALLING,
            statusMessage = message,
            awaitingUserConfirmation = false,
            failureReasonCode = null
        )
    }

    fun onInstallStatus(
        status: Int,
        statusMessage: String? = null,
        reasonCode: String? = null
    ) {
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                _state.value = _state.value.copy(
                    phase = UpdateInstallPhase.INSTALLING,
                    statusMessage = "Confirm the system prompt to finish installing…",
                    awaitingUserConfirmation = true,
                    failureReasonCode = null
                )
            }

            PackageInstaller.STATUS_SUCCESS -> {
                _state.value = UpdateInstallSnapshot(
                    phase = UpdateInstallPhase.SUCCEEDED,
                    statusMessage = "Update installed",
                    awaitingUserConfirmation = false,
                    failureReasonCode = null
                )
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _state.value = UpdateInstallSnapshot(
                    phase = UpdateInstallPhase.FAILED,
                    statusMessage = "Installation cancelled. Tap Install Update to retry.",
                    awaitingUserConfirmation = false,
                    failureReasonCode = null
                )
            }

            else -> {
                val detail = statusMessage?.takeIf { it.isNotBlank() } ?: "status=$status"
                _state.value = UpdateInstallSnapshot(
                    phase = UpdateInstallPhase.FAILED,
                    statusMessage = "Installation failed ($detail). Tap Install Update to retry.",
                    awaitingUserConfirmation = false,
                    failureReasonCode = reasonCode?.takeIf { it.isNotBlank() }
                )
            }
        }
    }

    fun reset() {
        _state.value = UpdateInstallSnapshot()
    }
}

object UpdateManager {
    const val GITHUB_REPO_URL = "https://github.com/vahidrasouli/aether-android-vpn"
    const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/vahidrasouli/aether-android-vpn/releases/latest"
    const val GITHUB_DEBUG_RELEASE_API =
        "https://api.github.com/repos/vahidrasouli/aether-android-vpn/releases/tags/debug-latest"
    const val GITHUB_DEBUG_CDN_BASE_URL =
        "https://github.com/vahidrasouli/aether-android-vpn/releases/download/debug-latest"
    const val GITHUB_DEBUG_MANIFEST_CDN_URL =
        "$GITHUB_DEBUG_CDN_BASE_URL/delta-manifest.json"
    internal const val MAX_APK_SIZE_BYTES = 256L * 1024L * 1024L
    internal const val DELTA_MAX_RATIO_PERCENT = 65L
    internal const val MAX_DELTA_CHAIN_STEPS = 20
    private const val SPLIT_CACHE_HEADROOM_BYTES = 16L * 1024L * 1024L
    private val SAFE_ASSET_NAME_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")
    private val CONTENT_RANGE_REGEX = Regex("""^bytes\s+(\d+)-(\d+)/(\d+|\*)$""", RegexOption.IGNORE_CASE)

    internal fun isSafeAssetName(name: String): Boolean {
        if (name.isBlank() || name.contains("..") || name.contains('/') || name.contains('\\')) {
            return false
        }
        return SAFE_ASSET_NAME_REGEX.matches(name)
    }

    internal fun normalizeSha256(raw: String?): String? {
        val norm = raw?.trim()?.lowercase() ?: return null
        return if (SHA256_HEX_REGEX.matches(norm)) norm else null
    }

    internal data class ContentRange(
        val start: Long,
        val end: Long,
        val total: Long
    )

    internal fun parseContentRangeHeader(header: String?): ContentRange? {
        if (header.isNullOrBlank()) return null
        val match = CONTENT_RANGE_REGEX.matchEntire(header.trim()) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        if (start < 0L || end < start) return null
        val totalStr = match.groupValues[3]
        val total = if (totalStr == "*") {
            -1L
        } else {
            val t = totalStr.toLongOrNull() ?: return null
            if (t <= 0L || end >= t) return null
            t
        }
        return ContentRange(start = start, end = end, total = total)
    }

    internal fun computeBaseApkIdentity(baseApkFile: File?, versionCode: Int): BaseApkIdentity? {
        if (versionCode <= 0 || baseApkFile == null || !baseApkFile.isFile) return null
        val size = baseApkFile.length()
        if (size <= 0L || size > MAX_APK_SIZE_BYTES) return null
        val sha = runCatching { BsPatch.sha256Hex(baseApkFile) }.getOrNull() ?: return null
        val norm = normalizeSha256(sha) ?: return null
        return BaseApkIdentity(versionCode = versionCode, size = size, sha256 = norm)
    }

    internal fun matchesBaseIdentity(
        fromVersionCode: Int,
        fromApkSize: Long,
        fromApkSha256: String,
        baseIdentity: BaseApkIdentity?
    ): Boolean {
        if (baseIdentity == null) return false
        if (fromVersionCode != baseIdentity.versionCode) return false
        if (fromApkSize <= 0L || fromApkSize != baseIdentity.size) return false
        val expectedSha = normalizeSha256(fromApkSha256) ?: return false
        return expectedSha == baseIdentity.sha256
    }

    internal fun estimateSplitPeakBytes(
        split: SplitDeltaPatchEntry,
        baseApkSize: Long,
        fullTargetSize: Long
    ): Long {
        val oldStripped = (baseApkSize - split.oldXrayCompressedSize).coerceAtLeast(0L)
        val newStripped = (fullTargetSize - split.newXrayCompressedSize).coerceAtLeast(0L)
        val xrayWorkspace = split.newXrayCompressedSize.coerceAtLeast(0L) * 2L
        return split.combinedSize + oldStripped + newStripped + xrayWorkspace + SPLIT_CACHE_HEADROOM_BYTES
    }

    internal fun hasEnoughCacheSpace(cacheDir: File, requiredBytes: Long): Boolean {
        if (requiredBytes <= 0L) return true
        val usable = cacheDir.usableSpace
        return if (usable <= 0L) true else usable >= requiredBytes
    }
    const val PREFS_UPDATER = "aether_updater"
    const val KEY_LAST_SILENT_CDN_CHECK_MS = "last_silent_cdn_check_ms"
    const val SILENT_CHECK_INTERVAL_MS = 4L * 60L * 60L * 1000L // 4 hours

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private val activeDownloadConnections = Collections.synchronizedSet(mutableSetOf<HttpURLConnection>())
    private val activeDownloadStreams = Collections.synchronizedSet(mutableSetOf<java.io.InputStream>())

    fun abortActiveDownloads() {
        val streams = synchronized(activeDownloadStreams) {
            activeDownloadStreams.toList().also { activeDownloadStreams.clear() }
        }
        val conns = synchronized(activeDownloadConnections) {
            activeDownloadConnections.toList().also { activeDownloadConnections.clear() }
        }
        streams.forEach { runCatching { it.close() } }
        conns.forEach { runCatching { it.disconnect() } }
    }

    fun apiUrlForChannel(isDebugBuild: Boolean): String =
        if (isDebugBuild) GITHUB_DEBUG_RELEASE_API else GITHUB_LATEST_RELEASE_API

    fun shouldRunSilentCdnCheck(
        lastCheckMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        intervalMs: Long = SILENT_CHECK_INTERVAL_MS
    ): Boolean {
        if (lastCheckMs <= 0L) return true
        return (nowMs - lastCheckMs) >= intervalMs
    }

    /**
     * Lightweight background update check against the direct CDN `delta-manifest.json` URL.
     * Never calls `api.github.com` and is throttled to at most once every 4 hours.
     */
    suspend fun checkSilentCdnUpdate(
        context: Context,
        currentVersion: String = BuildConfig.VERSION_NAME,
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        directManifestUrl: String = GITHUB_DEBUG_MANIFEST_CDN_URL,
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): UpdateCheckResult? = withContext(Dispatchers.IO) {
        if (!isDebugBuild) return@withContext null
        val prefs = context.getSharedPreferences(PREFS_UPDATER, Context.MODE_PRIVATE)
        checkSilentCdnUpdateWithPrefs(
            lastCheckMs = prefs.getLong(KEY_LAST_SILENT_CDN_CHECK_MS, 0L),
            saveLastCheckMs = { ts -> prefs.edit().putLong(KEY_LAST_SILENT_CDN_CHECK_MS, ts).apply() },
            currentVersion = currentVersion,
            currentVersionCode = currentVersionCode,
            directManifestUrl = directManifestUrl,
            nowMs = nowMs,
            force = force
        )
    }

    internal suspend fun checkSilentCdnUpdateWithPrefs(
        lastCheckMs: Long,
        saveLastCheckMs: (Long) -> Unit,
        currentVersion: String,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        directManifestUrl: String = GITHUB_DEBUG_MANIFEST_CDN_URL,
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): UpdateCheckResult? = withContext(Dispatchers.IO) {
        if (!force && !shouldRunSilentCdnCheck(lastCheckMs, nowMs)) {
            return@withContext null
        }
        var cdnConn: HttpURLConnection? = null
        try {
            cdnConn = openNoCacheManifestConnection(directManifestUrl, currentVersion)
            val cdnCode = cdnConn.responseCode
            saveLastCheckMs(nowMs)
            if (cdnCode in 200..299) {
                val manifestJson = cdnConn.inputStream.bufferedReader().use { it.readText() }
                val cdnBaseUrl = directManifestUrl.substringBefore('?').substringBeforeLast('/')
                return@withContext parseDebugManifestResponse(
                    manifestJson = manifestJson,
                    currentVersion = currentVersion,
                    currentVersionCode = currentVersionCode,
                    cdnBaseUrl = cdnBaseUrl
                )
            }
            UpdateCheckResult.Unavailable("Update check returned HTTP $cdnCode.")
        } catch (e: Exception) {
            UpdateCheckResult.Unavailable(
                "Unable to check for updates: ${e.message ?: "network error"}"
            )
        } finally {
            cdnConn?.disconnect()
        }
    }

    suspend fun checkForUpdates(
        currentVersion: String,
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        apiUrl: String = apiUrlForChannel(isDebugBuild),
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        directManifestUrl: String = GITHUB_DEBUG_MANIFEST_CDN_URL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (isDebugBuild) {
            var cdnConn: HttpURLConnection? = null
            try {
                cdnConn = openNoCacheManifestConnection(directManifestUrl, currentVersion)
                val cdnCode = cdnConn.responseCode
                if (cdnCode in 200..299) {
                    val manifestJson = cdnConn.inputStream.bufferedReader().use { it.readText() }
                    val cdnBaseUrl = directManifestUrl.substringBefore('?').substringBeforeLast('/')
                    return@withContext parseDebugManifestResponse(
                        manifestJson = manifestJson,
                        currentVersion = currentVersion,
                        currentVersionCode = currentVersionCode,
                        cdnBaseUrl = cdnBaseUrl
                    )
                }
                if (cdnCode != HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.Unavailable(
                        "Update check returned HTTP $cdnCode."
                    )
                }
            } catch (e: Exception) {
                return@withContext UpdateCheckResult.Unavailable(
                    "Unable to check for updates: ${e.message ?: "network error"}"
                )
            } finally {
                cdnConn?.disconnect()
            }
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AetherVpnAndroid/$currentVersion")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND || code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                return@withContext UpdateCheckResult.Unavailable(
                    "No public releases found yet (HTTP $code)."
                )
            }
            if (code == HttpURLConnection.HTTP_FORBIDDEN) {
                return@withContext UpdateCheckResult.Unavailable(
                    "GitHub API rate limit or access restricted (HTTP 403)."
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Unavailable(
                    "Update check returned HTTP $code."
                )
            }

            val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
            val deltaManifestJson = if (isDebugBuild) {
                extractAssetUrl(bodyText, DELTA_MANIFEST_ASSET_NAME)?.let { manifestUrl ->
                    fetchTextSafely(manifestUrl, currentVersion)
                }
            } else {
                null
            }
            parseReleaseResponse(
                jsonBody = bodyText,
                currentVersion = currentVersion,
                isDebugBuild = isDebugBuild,
                deltaManifestJson = deltaManifestJson,
                currentVersionCode = currentVersionCode
            )
        } catch (e: Exception) {
            UpdateCheckResult.Unavailable(
                "Unable to check for updates: ${e.message ?: "network error"}"
            )
        } finally {
            conn?.disconnect()
        }
    }

    internal fun parseDebugManifestResponse(
        manifestJson: String,
        currentVersion: String,
        currentVersionCode: Int = 0,
        cdnBaseUrl: String = GITHUB_DEBUG_CDN_BASE_URL
    ): UpdateCheckResult {
        val obj = runCatching { JSONObject(manifestJson) }.getOrNull()
            ?: return UpdateCheckResult.Unavailable("Invalid update manifest from GitHub CDN.")

        val toCode = obj.optInt("toVersionCode", -1)
        val toVersionName = obj.optString("toVersionName", "").trim()
        val fullName = obj.optString("fullAssetName", "").trim()
        val fullSize = obj.optLong("fullSize", -1L)
        val sha256 = normalizeSha256(obj.optString("targetApkSha256", ""))

        if (toCode <= 0 || !isSafeAssetName(fullName) || fullSize !in 1L..MAX_APK_SIZE_BYTES || sha256 == null) {
            return UpdateCheckResult.Unavailable("Incomplete or invalid update manifest from GitHub CDN.")
        }

        val remoteDebug = DebugBuildVersion.parse(toVersionName)
            ?: DebugBuildVersion.parse(fullName)
            ?: return UpdateCheckResult.Unavailable("Unrecognized debug manifest version.")

        if (!remoteDebug.isNewerThan(currentVersion) || (currentVersionCode > 0 && toCode <= currentVersionCode)) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }

        val normalizedBase = cdnBaseUrl.trimEnd('/')
        val assetUrls = mutableMapOf(fullName to "$normalizedBase/$fullName")
        val patchesArray = obj.optJSONArray("patches")
        if (patchesArray != null) {
            for (i in 0 until patchesArray.length()) {
                val entry = patchesArray.optJSONObject(i) ?: continue
                val patchName = entry.optString("patchAssetName", "").trim()
                if (isSafeAssetName(patchName)) {
                    assetUrls[patchName] = "$normalizedBase/$patchName"
                }
            }
        }
        val splitPatchesArray = obj.optJSONArray("splitPatches")
        if (splitPatchesArray != null) {
            for (i in 0 until splitPatchesArray.length()) {
                val entry = splitPatchesArray.optJSONObject(i) ?: continue
                val apkPatchName = entry.optString("apkNoXrayPatchAssetName", "").trim()
                if (isSafeAssetName(apkPatchName)) {
                    assetUrls[apkPatchName] = "$normalizedBase/$apkPatchName"
                }
                if (!entry.optBoolean("xrayUnchanged", false)) {
                    val xrayPatchName = entry.optString("xrayPatchAssetName", "").trim()
                    if (isSafeAssetName(xrayPatchName)) {
                        assetUrls[xrayPatchName] = "$normalizedBase/$xrayPatchName"
                    }
                }
            }
        }

        val deltaManifest = if (currentVersionCode > 0) {
            parseDeltaManifest(manifestJson, currentVersionCode, assetUrls)
        } else {
            DeltaManifest(
                toVersionCode = toCode,
                toVersionName = toVersionName,
                fullAssetName = fullName,
                fullSize = fullSize,
                targetApkSha256 = sha256,
                matchedPatch = null
            )
        }

        return UpdateCheckResult.UpdateAvailable(
            ReleaseInfo(
                tagName = "debug-latest",
                versionName = remoteDebug.rawVersion,
                releaseNotes = "Rolling automated ARM64 Debug build (b$toCode).",
                apkDownloadUrl = "$normalizedBase/$fullName",
                apkFileName = fullName,
                htmlUrl = "$GITHUB_REPO_URL/releases/tag/debug-latest",
                deltaManifest = deltaManifest
            )
        )
    }

    private const val DELTA_MANIFEST_ASSET_NAME = "delta-manifest.json"

    private fun extractAssetUrl(jsonBody: String, targetAssetName: String): String? {
        val json = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name", "") == targetAssetName) {
                val url = asset.optString("browser_download_url", "")
                if (url.isNotBlank()) return url
            }
        }
        return null
    }

    internal fun appendCacheBuster(
        url: String,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val separator = if ('?' in url) '&' else '?'
        return "$url${separator}t=$timestampMs"
    }

    private fun openNoCacheManifestConnection(
        url: String,
        currentVersion: String
    ): HttpURLConnection {
        val bustedUrl = appendCacheBuster(url)
        return (URL(bustedUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            useCaches = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "AetherVpnAndroid/$currentVersion")
            setRequestProperty("Cache-Control", "no-cache, no-store")
            setRequestProperty("Pragma", "no-cache")
        }
    }

    private fun fetchTextSafely(url: String, currentVersion: String): String? = runCatching {
        var conn: HttpURLConnection? = null
        try {
            conn = openNoCacheManifestConnection(url, currentVersion)
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn?.disconnect()
        }
    }.getOrNull()

    internal fun parseDeltaManifest(
        manifestJson: String,
        currentVersionCode: Int,
        assetUrls: Map<String, String>
    ): DeltaManifest? {
        val obj = runCatching { JSONObject(manifestJson) }.getOrNull() ?: return null
        val toCode = obj.optInt("toVersionCode", -1)
        val toVersionName = obj.optString("toVersionName", "").trim()
        val fullName = obj.optString("fullAssetName", "").trim()
        val fullSize = obj.optLong("fullSize", -1L)
        val sha256 = normalizeSha256(obj.optString("targetApkSha256", ""))

        if (toCode <= 0 || !isSafeAssetName(fullName) || fullSize !in 1L..MAX_APK_SIZE_BYTES || sha256 == null) {
            return null
        }

        var matchedPatch: DeltaPatchEntry? = null
        val allPatches = mutableListOf<DeltaPatchEntry>()
        val patchesArray = obj.optJSONArray("patches")
        if (patchesArray != null && currentVersionCode in 1 until toCode) {
            for (i in 0 until patchesArray.length()) {
                val entry = patchesArray.optJSONObject(i) ?: continue
                val fromCode = entry.optInt("fromVersionCode", -1)
                if (fromCode <= 0) continue
                val entryToCode = entry.optInt("toVersionCode", toCode).takeIf { it > fromCode && it <= toCode } ?: continue
                val patchName = entry.optString("patchAssetName", "").trim()
                val patchSize = entry.optLong("patchSize", -1L)
                val patchSha256 = normalizeSha256(entry.optString("patchSha256", ""))
                val patchUrl = if (isSafeAssetName(patchName)) assetUrls[patchName]?.takeIf { it.isNotBlank() } else null
                val rawFromSize = entry.optLong("fromApkSize", -1L)
                val fromApkSize = if (rawFromSize in 1L..MAX_APK_SIZE_BYTES) rawFromSize else -1L
                val fromApkSha256 = normalizeSha256(entry.optString("fromApkSha256", "")) ?: ""
                val rawToSize = entry.optLong("toApkSize", if (entryToCode == toCode) fullSize else -1L)
                val toApkSize = if (rawToSize in 1L..MAX_APK_SIZE_BYTES) rawToSize else -1L
                val toApkSha256 = normalizeSha256(
                    entry.optString("toApkSha256", if (entryToCode == toCode) sha256 else "")
                ) ?: ""
                if (isSafeAssetName(patchName) &&
                    patchSize in 1L until fullSize &&
                    patchSha256 != null &&
                    patchUrl != null
                ) {
                    val parsed = DeltaPatchEntry(
                        fromVersionCode = fromCode,
                        patchAssetName = patchName,
                        patchSize = patchSize,
                        patchSha256 = patchSha256,
                        patchDownloadUrl = patchUrl,
                        fromApkSize = fromApkSize,
                        fromApkSha256 = fromApkSha256,
                        toVersionCode = entryToCode,
                        toApkSize = toApkSize,
                        toApkSha256 = toApkSha256
                    )
                    allPatches.add(parsed)
                    if (fromCode == currentVersionCode && entryToCode == toCode && matchedPatch == null) {
                        matchedPatch = parsed
                    }
                }
            }
        }

        var matchedSplitPatch: SplitDeltaPatchEntry? = null
        val allSplitPatches = mutableListOf<SplitDeltaPatchEntry>()
        val splitArray = obj.optJSONArray("splitPatches")
        if (splitArray != null && currentVersionCode in 1 until toCode) {
            for (i in 0 until splitArray.length()) {
                val entry = splitArray.optJSONObject(i) ?: continue
                val fromCode = entry.optInt("fromVersionCode", -1)
                if (fromCode <= 0) continue
                val entryToCode = entry.optInt("toVersionCode", toCode).takeIf { it > fromCode && it <= toCode } ?: continue
                val apkPatchName = entry.optString("apkNoXrayPatchAssetName", "").trim()
                val apkPatchSize = entry.optLong("apkNoXrayPatchSize", -1L)
                val apkPatchSha = normalizeSha256(entry.optString("apkNoXrayPatchSha256", ""))
                val apkPatchUrl = if (isSafeAssetName(apkPatchName)) assetUrls[apkPatchName]?.takeIf { it.isNotBlank() } else null

                val xrayUnchanged = entry.optBoolean("xrayUnchanged", false)
                val xrayPatchName = entry.optString("xrayPatchAssetName", "").trim()
                val xrayPatchSize = if (xrayUnchanged) 0L else entry.optLong("xrayPatchSize", -1L)
                val xrayPatchSha = if (xrayUnchanged) "" else (normalizeSha256(entry.optString("xrayPatchSha256", "")) ?: "")
                val xrayPatchUrl = if (xrayUnchanged) null else {
                    if (isSafeAssetName(xrayPatchName)) assetUrls[xrayPatchName]?.takeIf { it.isNotBlank() } else null
                }

                val oldOffset = entry.optLong("oldXrayDataOffset", -1L)
                val oldCompSize = entry.optLong("oldXrayCompressedSize", -1L)
                val newOffset = entry.optLong("newXrayDataOffset", -1L)
                val newCompSize = entry.optLong("newXrayCompressedSize", -1L)
                val newCompSha = normalizeSha256(entry.optString("newXrayCompressedSha256", ""))
                val newRawSha = normalizeSha256(entry.optString("newXrayRawSha256", ""))
                val oldXrayRawSha = normalizeSha256(entry.optString("oldXrayRawSha256", "")) ?: ""
                val deflateLevel = entry.optInt("xrayDeflateLevel", -1)
                val deflateMemLevel = entry.optInt("xrayDeflateMemLevel", 8)
                val rawFromSize = entry.optLong("fromApkSize", -1L)
                val fromApkSize = if (rawFromSize in 1L..MAX_APK_SIZE_BYTES) rawFromSize else -1L
                val fromApkSha256 = normalizeSha256(entry.optString("fromApkSha256", "")) ?: ""
                val rawToSize = entry.optLong("toApkSize", if (entryToCode == toCode) fullSize else -1L)
                val toApkSize = if (rawToSize in 1L..MAX_APK_SIZE_BYTES) rawToSize else -1L
                val toApkSha256 = normalizeSha256(
                    entry.optString("toApkSha256", if (entryToCode == toCode) sha256 else "")
                ) ?: ""

                val recomputedCombined = if (apkPatchSize > 0L && xrayPatchSize >= 0L && apkPatchSize <= Long.MAX_VALUE - xrayPatchSize) {
                    apkPatchSize + xrayPatchSize
                } else {
                    -1L
                }
                val combinedOk = recomputedCombined in 1L until fullSize &&
                    (!entry.has("combinedSize") || entry.optLong("combinedSize", -1L) == recomputedCombined)

                val oldBoundsOk = oldOffset >= 0L &&
                    oldCompSize >= 0L &&
                    oldOffset <= MAX_APK_SIZE_BYTES - oldCompSize &&
                    (fromApkSize <= 0L || oldOffset + oldCompSize <= fromApkSize)
                val targetBound = if (toApkSize > 0L) toApkSize else fullSize
                val newBoundsOk = newOffset >= 0L &&
                    newCompSize > 0L &&
                    newOffset <= targetBound &&
                    newCompSize <= targetBound - newOffset

                val xrayOk = xrayUnchanged || (
                    isSafeAssetName(xrayPatchName) &&
                        xrayPatchSize in 1L until fullSize &&
                        xrayPatchSha.length == 64 &&
                        xrayPatchUrl != null &&
                        deflateLevel in 1..9 &&
                        deflateMemLevel == 8 &&
                        newRawSha != null
                    )
                if (isSafeAssetName(apkPatchName) &&
                    apkPatchSize in 1L until fullSize &&
                    apkPatchSha != null &&
                    apkPatchUrl != null &&
                    xrayOk &&
                    oldBoundsOk &&
                    newBoundsOk &&
                    newCompSha != null &&
                    deflateMemLevel == 8 &&
                    combinedOk
                ) {
                    val parsed = SplitDeltaPatchEntry(
                        fromVersionCode = fromCode,
                        apkNoXrayPatchAssetName = apkPatchName,
                        apkNoXrayPatchSize = apkPatchSize,
                        apkNoXrayPatchSha256 = apkPatchSha,
                        apkNoXrayPatchDownloadUrl = apkPatchUrl,
                        xrayPatchAssetName = if (xrayUnchanged) "" else xrayPatchName,
                        xrayPatchSize = xrayPatchSize,
                        xrayPatchSha256 = xrayPatchSha,
                        xrayPatchDownloadUrl = xrayPatchUrl,
                        xrayUnchanged = xrayUnchanged,
                        combinedSize = recomputedCombined,
                        oldXrayDataOffset = oldOffset,
                        oldXrayCompressedSize = oldCompSize,
                        newXrayDataOffset = newOffset,
                        newXrayCompressedSize = newCompSize,
                        newXrayCompressedSha256 = newCompSha,
                        newXrayRawSha256 = newRawSha ?: "",
                        xrayDeflateLevel = deflateLevel,
                        xrayDeflateMemLevel = deflateMemLevel,
                        fromApkSize = fromApkSize,
                        fromApkSha256 = fromApkSha256,
                        oldXrayRawSha256 = oldXrayRawSha,
                        toVersionCode = entryToCode,
                        toApkSize = toApkSize,
                        toApkSha256 = toApkSha256
                    )
                    allSplitPatches.add(parsed)
                    if (fromCode == currentVersionCode && entryToCode == toCode && matchedSplitPatch == null) {
                        matchedSplitPatch = parsed
                    }
                }
            }
        }

        return DeltaManifest(
            toVersionCode = toCode,
            toVersionName = toVersionName,
            fullAssetName = fullName,
            fullSize = fullSize,
            targetApkSha256 = sha256,
            matchedPatch = matchedPatch,
            matchedSplitPatch = matchedSplitPatch,
            allPatches = allPatches,
            allSplitPatches = allSplitPatches
        )
    }

    internal fun parseReleaseResponse(
        jsonBody: String,
        currentVersion: String,
        isDebugBuild: Boolean = false,
        deltaManifestJson: String? = null,
        currentVersionCode: Int = 0
    ): UpdateCheckResult {
        val json = runCatching { JSONObject(jsonBody) }.getOrNull()
            ?: return UpdateCheckResult.Unavailable("Invalid release response from GitHub.")

        val tagName = json.optString("tag_name", "").trim()
        if (tagName.isEmpty()) {
            return UpdateCheckResult.Unavailable("Latest release has no version tag.")
        }

        val releaseNotes = json.optString("body", "").trim()
            .ifEmpty { "Bug fixes and performance improvements." }
        val htmlUrl = json.optString("html_url", GITHUB_REPO_URL).ifBlank { GITHUB_REPO_URL }

        var apkUrl: String? = null
        var apkName: String? = null
        val assetUrls = mutableMapOf<String, String>()
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                if (name.isNotBlank() && url.isNotBlank()) {
                    assetUrls[name] = url
                }
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                    val isArm64 = name.contains("arm64", ignoreCase = true)
                    val isDebugAsset = name.contains("debug", ignoreCase = true)
                    if (apkUrl == null || (isArm64 && isDebugAsset == isDebugBuild)) {
                        apkUrl = url
                        apkName = name
                    }
                    if (isArm64 && isDebugAsset == isDebugBuild) {
                        break
                    }
                }
            }
            // Ensure all remaining assets are indexed for delta manifest lookup
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                if (name.isNotBlank() && url.isNotBlank()) {
                    assetUrls[name] = url
                }
            }
        }

        val resolvedVersionName = if (isDebugBuild) {
            val releaseName = json.optString("name", "").trim()
            val remoteDebug = DebugBuildVersion.parse(releaseName)
                ?: apkName?.let { DebugBuildVersion.parse(it) }
                ?: DebugBuildVersion.parse(tagName)
                ?: return UpdateCheckResult.Unavailable("Unrecognized debug release version.")

            if (!remoteDebug.isNewerThan(currentVersion)) {
                return UpdateCheckResult.UpToDate(currentVersion)
            }
            remoteDebug.rawVersion
        } else {
            val parsedRemote = SemVer.parse(tagName)
                ?: return UpdateCheckResult.Unavailable("Unrecognized release tag: $tagName")

            if (!SemVer.isNewerVersion(tagName, currentVersion)) {
                return UpdateCheckResult.UpToDate(currentVersion)
            }
            parsedRemote.toString()
        }

        val deltaManifest = if (isDebugBuild && deltaManifestJson != null && currentVersionCode > 0) {
            parseDeltaManifest(deltaManifestJson, currentVersionCode, assetUrls)
        } else {
            null
        }

        return UpdateCheckResult.UpdateAvailable(
            ReleaseInfo(
                tagName = tagName,
                versionName = resolvedVersionName,
                releaseNotes = releaseNotes,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                htmlUrl = htmlUrl,
                deltaManifest = deltaManifest
            )
        )
    }

    internal fun sanitizeFileName(fileName: String): String =
        fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")

    internal fun partFileNameFor(
        fileName: String,
        targetVersionCode: Int = -1,
        isPatch: Boolean = false
    ): String = if (targetVersionCode > 0) {
        when {
            !isPatch -> "b$targetVersionCode.apk.part"
            fileName.startsWith("apk-no-xray-") -> "b$targetVersionCode.apk-no-xray.patch.part"
            fileName.startsWith("xray-delta-") -> "b$targetVersionCode.xray.patch.part"
            else -> "b$targetVersionCode.patch.part"
        }
    } else {
        "${sanitizeFileName(fileName)}.part"
    }

    internal const val PARALLEL_MIN_BYTES = 1_048_576L
    internal const val PARALLEL_CHUNK_COUNT = 4
    private const val CHUNK_BUFFER_SIZE = 64 * 1024
    private const val CHUNKS_META_SUFFIX = ".chunks.json"
    private const val MAX_REDIRECTS = 5

    internal data class ChunkState(
        val index: Int,
        val start: Long,
        val end: Long,
        val downloaded: Long
    ) {
        val length: Long get() = (end - start + 1L).coerceAtLeast(0L)
        val isComplete: Boolean get() = downloaded >= length
    }

    private data class ProbeResult(
        val resolvedUrl: String,
        val totalBytes: Long,
        val acceptRanges: Boolean,
        val etag: String? = null,
        val lastModified: String? = null
    )

    internal fun chunksFileFor(partFile: File): File =
        File(partFile.parentFile, "${partFile.name}$CHUNKS_META_SUFFIX")

    internal fun buildInitialChunks(
        totalBytes: Long,
        chunkCount: Int = PARALLEL_CHUNK_COUNT
    ): List<ChunkState> {
        val baseSize = totalBytes / chunkCount
        return (0 until chunkCount).map { i ->
            val start = i * baseSize
            val end = if (i == chunkCount - 1) totalBytes - 1L else (i + 1) * baseSize - 1L
            ChunkState(index = i, start = start, end = end, downloaded = 0L)
        }
    }

    internal fun loadChunkStates(
        chunksFile: File,
        partFile: File,
        expectedTotalBytes: Long = -1L,
        expectedSha256: String? = null,
        expectedEtag: String? = null,
        expectedLastModified: String? = null
    ): List<ChunkState>? {
        if (!chunksFile.isFile || !partFile.isFile) return null
        val obj = runCatching { JSONObject(chunksFile.readText()) }.getOrNull() ?: return null
        val totalBytes = obj.optLong("totalBytes", -1L)
        if (totalBytes <= 0L || partFile.length() != totalBytes) return null
        if (expectedTotalBytes > 0L && totalBytes != expectedTotalBytes) return null

        val normExpSha = normalizeSha256(expectedSha256)
        if (normExpSha != null) {
            val savedSha = normalizeSha256(obj.optString("sha256", ""))
            if (savedSha != normExpSha) return null
        }
        val normExpEtag = expectedEtag?.trim()?.takeIf { it.isNotEmpty() }
        if (normExpEtag != null) {
            val savedEtag = obj.optString("etag", "").trim().takeIf { it.isNotEmpty() }
            if (savedEtag != normExpEtag) return null
        }
        val normExpLastMod = expectedLastModified?.trim()?.takeIf { it.isNotEmpty() }
        if (normExpLastMod != null) {
            val savedLastMod = obj.optString("lastModified", "").trim().takeIf { it.isNotEmpty() }
            if (savedLastMod != normExpLastMod) return null
        }

        val arr = obj.optJSONArray("chunks") ?: return null
        if (arr.length() != PARALLEL_CHUNK_COUNT) return null
        val expected = buildInitialChunks(totalBytes, PARALLEL_CHUNK_COUNT)
        val loaded = ArrayList<ChunkState>(PARALLEL_CHUNK_COUNT)
        for (i in 0 until PARALLEL_CHUNK_COUNT) {
            val item = arr.optJSONObject(i) ?: return null
            val idx = item.optInt("index", -1)
            val start = item.optLong("start", -1L)
            val end = item.optLong("end", -1L)
            val downloaded = item.optLong("downloaded", -1L)
            val exp = expected[i]
            if (idx != exp.index || start != exp.start || end != exp.end) return null
            if (downloaded < 0L || downloaded > exp.length) return null
            loaded.add(ChunkState(index = idx, start = start, end = end, downloaded = downloaded))
        }
        return loaded
    }

    private fun saveChunkStates(
        chunksFile: File,
        totalBytes: Long,
        resolvedUrl: String,
        chunks: List<ChunkState>,
        downloadedPerChunk: AtomicLongArray,
        expectedSha256: String? = null,
        etag: String? = null,
        lastModified: String? = null
    ) {
        val arr = JSONArray()
        for (c in chunks) {
            arr.put(
                JSONObject().apply {
                    put("index", c.index)
                    put("start", c.start)
                    put("end", c.end)
                    put("downloaded", downloadedPerChunk.get(c.index))
                }
            )
        }
        val root = JSONObject().apply {
            put("totalBytes", totalBytes)
            put("url", resolvedUrl)
            normalizeSha256(expectedSha256)?.let { put("sha256", it) }
            etag?.trim()?.takeIf { it.isNotEmpty() }?.let { put("etag", it) }
            lastModified?.trim()?.takeIf { it.isNotEmpty() }?.let { put("lastModified", it) }
            put("chunks", arr)
        }
        runCatching { chunksFile.writeText(root.toString()) }
    }

    fun getPartialDownloadSize(
        fileName: String,
        cacheDir: File,
        targetVersionCode: Int = -1,
        isPatch: Boolean = false
    ): Long {
        val updatesDir = File(cacheDir, "updates")
        val partFile = File(updatesDir, partFileNameFor(fileName, targetVersionCode, isPatch))
        if (!partFile.exists() || !partFile.isFile) return 0L
        val chunksFile = chunksFileFor(partFile)
        val chunkStates = loadChunkStates(chunksFile, partFile)
        if (chunkStates != null) {
            return chunkStates.sumOf { it.downloaded }
        }
        return partFile.length()
    }

    fun getPartialDownloadSize(release: ReleaseInfo, cacheDir: File): Long {
        val delta = release.deltaManifest
        val targetVc = delta?.toVersionCode ?: -1
        val split = delta?.matchedSplitPatch
        if (split != null && targetVc > 0) {
            val apkPart = getPartialDownloadSize(split.apkNoXrayPatchAssetName, cacheDir, targetVc, isPatch = true)
            val xrayPart = if (!split.xrayUnchanged && split.xrayPatchAssetName.isNotBlank()) {
                getPartialDownloadSize(split.xrayPatchAssetName, cacheDir, targetVc, isPatch = true)
            } else {
                0L
            }
            val splitSum = apkPart + xrayPart
            if (splitSum > 0L) return splitSum
        }
        val patch = delta?.matchedPatch
        if (patch != null && targetVc > 0) {
            val patchPart = getPartialDownloadSize(patch.patchAssetName, cacheDir, targetVc, isPatch = true)
            if (patchPart > 0L) return patchPart
        }
        val fullName = release.apkFileName ?: "aether-android-arm64-v${release.versionName}.apk"
        return getPartialDownloadSize(fullName, cacheDir, targetVc, isPatch = false)
    }

    fun cancelPartialDownload(
        fileName: String,
        cacheDir: File,
        targetVersionCode: Int = -1,
        isPatch: Boolean = false
    ) {
        val updatesDir = File(cacheDir, "updates")
        val partFile = File(updatesDir, partFileNameFor(fileName, targetVersionCode, isPatch))
        val chunksFile = chunksFileFor(partFile)
        if (chunksFile.exists()) {
            runCatching { chunksFile.delete() }
        }
        if (partFile.exists()) {
            runCatching { partFile.delete() }
        }
    }

    fun cancelPartialDownloads(release: ReleaseInfo, cacheDir: File) {
        val delta = release.deltaManifest
        val targetVc = delta?.toVersionCode ?: -1
        val fullName = release.apkFileName ?: "aether-android-arm64-v${release.versionName}.apk"
        cancelPartialDownload(fullName, cacheDir, targetVc, isPatch = false)
        delta?.matchedPatch?.let { patch ->
            cancelPartialDownload(patch.patchAssetName, cacheDir, targetVc, isPatch = true)
        }
        delta?.matchedSplitPatch?.let { split ->
            cancelPartialDownload(split.apkNoXrayPatchAssetName, cacheDir, targetVc, isPatch = true)
            if (!split.xrayUnchanged && split.xrayPatchAssetName.isNotBlank()) {
                cancelPartialDownload(split.xrayPatchAssetName, cacheDir, targetVc, isPatch = true)
            }
        }
    }

    fun discardAllPartialDownloads(release: ReleaseInfo?, cacheDir: File) {
        if (release != null) {
            cancelPartialDownloads(release, cacheDir)
        }
        val updatesDir = File(cacheDir, "updates")
        if (updatesDir.exists() && updatesDir.isDirectory) {
            cleanupUpdatesDir(updatesDir, keepPartFileName = null)
        }
    }

    fun cleanupInstalledApks(cacheDir: File) {
        val updatesDir = File(cacheDir, "updates")
        if (!updatesDir.exists() || !updatesDir.isDirectory) return
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name == XrayConfigBuilder.BINARY_NAME ||
                    file.name.endsWith(".apk", ignoreCase = true) ||
                    file.name.endsWith(".tmp", ignoreCase = true) ||
                    file.name.endsWith(".patch", ignoreCase = true))
            ) {
                runCatching { file.delete() }
            }
        }
    }

    internal fun cleanupUpdatesDir(
        updatesDir: File,
        keepPartFileName: String? = null,
        protectedFileNames: Set<String> = emptySet()
    ) {
        val keepPartFile = keepPartFileName?.let { File(updatesDir, it) }
        val keepPartExists = keepPartFile != null && keepPartFile.isFile && keepPartFile.length() > 0L
        val keepChunksName = if (keepPartExists) "${keepPartFileName}$CHUNKS_META_SUFFIX" else null
        updatesDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val isSamePart = keepPartExists && file.name == keepPartFileName
            val isSameChunks = keepChunksName != null && file.name == keepChunksName
            if (isSamePart || isSameChunks || file.name in protectedFileNames) return@forEach
            if (file.name == XrayConfigBuilder.BINARY_NAME ||
                file.name.endsWith(".apk", ignoreCase = true) ||
                file.name.endsWith(".tmp", ignoreCase = true) ||
                file.name.endsWith(".part", ignoreCase = true) ||
                file.name.endsWith(".patch", ignoreCase = true) ||
                file.name.endsWith(CHUNKS_META_SUFFIX, ignoreCase = true)
            ) {
                runCatching { file.delete() }
            }
        }
    }

    internal fun shouldPreferSplitDelta(
        delta: DeltaManifest?,
        currentVersionCode: Int
    ): Boolean {
        if (delta == null) return false
        val split = delta.matchedSplitPatch ?: return false
        if (split.fromVersionCode != currentVersionCode || delta.toVersionCode <= currentVersionCode) {
            return false
        }
        if (delta.fullSize <= 0L) return false
        val threshold = (delta.fullSize * DELTA_MAX_RATIO_PERCENT) / 100L
        if (split.combinedSize <= 0L || split.combinedSize >= threshold) {
            return false
        }
        val fullPatchSize = delta.matchedPatch?.patchSize
        return if (fullPatchSize != null && fullPatchSize > 0L) {
            split.combinedSize < fullPatchSize
        } else {
            split.combinedSize < delta.fullSize
        }
    }

    fun selectUpdatePlan(
        release: ReleaseInfo,
        currentVersionCode: Int,
        baseIdentity: BaseApkIdentity? = null,
        hasBaseXray: Boolean = true
    ): SelectedUpdatePlan {
        val delta = release.deltaManifest
        val fullName = delta?.fullAssetName?.takeIf { it.isNotBlank() }
            ?: release.apkFileName
            ?: "aether-android-arm64-v${release.versionName}.apk"
        val fullBytes = delta?.fullSize?.takeIf { it > 0L } ?: -1L
        val fullPlan: (String) -> SelectedUpdatePlan = { reason ->
            SelectedUpdatePlan(
                path = UpdatePath.FULL_APK,
                downloadBytes = fullBytes,
                fullBytes = fullBytes,
                savedPercent = 0,
                partFiles = listOf(fullName to false),
                reasonCode = reason,
                fullAssetName = fullName,
                fullDownloadUrl = release.apkDownloadUrl
            )
        }
        if (delta == null) return fullPlan("no_manifest")
        if (delta.toVersionCode <= currentVersionCode) return fullPlan("version_not_newer")

        val threshold = if (fullBytes > 0L) (fullBytes * DELTA_MAX_RATIO_PERCENT) / 100L else Long.MAX_VALUE
        val split = delta.matchedSplitPatch
        var splitFallbackReason: String? = null
        if (split != null && split.fromVersionCode == currentVersionCode) {
            val splitHasIdentity = split.fromApkSize > 0L && normalizeSha256(split.fromApkSha256) != null
            val splitHasXrayIdentity = split.xrayUnchanged || normalizeSha256(split.oldXrayRawSha256) != null
            val identityOk = splitHasIdentity &&
                matchesBaseIdentity(split.fromVersionCode, split.fromApkSize, split.fromApkSha256, baseIdentity)
            val splitReason = when {
                !splitHasIdentity -> "split_missing_base_identity"
                !splitHasXrayIdentity -> "split_missing_xray_identity"
                !identityOk -> "split_base_mismatch"
                !split.xrayUnchanged && !hasBaseXray -> "split_missing_xray_base"
                split.apkNoXrayPatchDownloadUrl.isNullOrBlank() -> "split_missing_url"
                !split.xrayUnchanged && split.xrayPatchDownloadUrl.isNullOrBlank() -> "split_missing_url"
                split.combinedSize >= threshold -> "split_exceeds_65pct"
                !shouldPreferSplitDelta(delta, currentVersionCode) -> "split_not_smallest"
                else -> null
            }
            if (splitReason == null) {
                val savedPct = if (fullBytes > 0L) {
                    (((fullBytes - split.combinedSize) * 100L) / fullBytes).toInt().coerceIn(0, 99)
                } else {
                    0
                }
                val parts = buildList {
                    add(split.apkNoXrayPatchAssetName to true)
                    if (!split.xrayUnchanged && split.xrayPatchAssetName.isNotBlank()) {
                        add(split.xrayPatchAssetName to true)
                    }
                }
                return SelectedUpdatePlan(
                    path = UpdatePath.SPLIT_DELTA,
                    downloadBytes = split.combinedSize,
                    fullBytes = fullBytes,
                    savedPercent = savedPct,
                    partFiles = parts,
                    reasonCode = "ok",
                    splitEntry = split,
                    fullDeltaEntry = delta.matchedPatch,
                    fullAssetName = fullName,
                    fullDownloadUrl = release.apkDownloadUrl
                )
            }
            splitFallbackReason = splitReason
        }

        val patch = delta.matchedPatch
        if (patch != null && patch.fromVersionCode == currentVersionCode) {
            val patchHasIdentity = patch.fromApkSize > 0L && normalizeSha256(patch.fromApkSha256) != null
            val identityOk = patchHasIdentity &&
                matchesBaseIdentity(patch.fromVersionCode, patch.fromApkSize, patch.fromApkSha256, baseIdentity)
            val patchReason = when {
                !patchHasIdentity -> "full_delta_missing_base_identity"
                !identityOk -> "full_delta_base_mismatch"
                patch.patchDownloadUrl.isNullOrBlank() -> "full_delta_missing_url"
                patch.patchSize >= threshold -> "full_delta_exceeds_65pct"
                else -> null
            }
            if (patchReason == null) {
                val savedPct = if (fullBytes > 0L) {
                    (((fullBytes - patch.patchSize) * 100L) / fullBytes).toInt().coerceIn(0, 99)
                } else {
                    0
                }
                return SelectedUpdatePlan(
                    path = UpdatePath.FULL_DELTA,
                    downloadBytes = patch.patchSize,
                    fullBytes = fullBytes,
                    savedPercent = savedPct,
                    partFiles = listOf(patch.patchAssetName to true),
                    reasonCode = "ok",
                    fullDeltaEntry = patch,
                    fullAssetName = fullName,
                    fullDownloadUrl = release.apkDownloadUrl
                )
            }
            return fullPlan(patchReason)
        }

        // 3. Multi-step chained delta (when user skipped 1..MAX_DELTA_CHAIN_STEPS builds)
        if (delta.allPatches.isNotEmpty() || delta.allSplitPatches.isNotEmpty()) {
            val chainResult = resolveDeltaChain(
                delta = delta,
                currentVersionCode = currentVersionCode,
                baseIdentity = baseIdentity,
                hasBaseXray = hasBaseXray,
                maxSteps = MAX_DELTA_CHAIN_STEPS
            )
            if (chainResult.steps.isNotEmpty()) {
                val totalBytes = chainResult.totalBytes
                val savedPct = if (fullBytes > 0L) {
                    (((fullBytes - totalBytes) * 100L) / fullBytes).toInt().coerceIn(0, 99)
                } else {
                    0
                }
                val parts = chainResult.steps.flatMap { step ->
                    val sp = step.splitEntry
                    if (sp != null) {
                        buildList {
                            add(sp.apkNoXrayPatchAssetName to true)
                            if (!sp.xrayUnchanged && sp.xrayPatchAssetName.isNotBlank()) {
                                add(sp.xrayPatchAssetName to true)
                            }
                        }
                    } else {
                        listOf(step.fullDeltaEntry!!.patchAssetName to true)
                    }
                }
                return SelectedUpdatePlan(
                    path = UpdatePath.CHAINED_DELTA,
                    downloadBytes = totalBytes,
                    fullBytes = fullBytes,
                    savedPercent = savedPct,
                    partFiles = parts,
                    reasonCode = "ok",
                    chainSteps = chainResult.steps,
                    fullAssetName = fullName,
                    fullDownloadUrl = release.apkDownloadUrl
                )
            }
            if (chainResult.reasonCode != "chain_missing_link") {
                return fullPlan(chainResult.reasonCode)
            }
        }

        val fallbackReason = splitFallbackReason ?: if (split == null) "no_split_entry" else "split_skipped"
        return fullPlan(fallbackReason)
    }

    /**
     * Resolves a contiguous, identity-verified chain of delta patches from [currentVersionCode]
     * to [delta.toVersionCode], preferring split-delta edges when smaller and capping total
     * hops at [maxSteps] (default [MAX_DELTA_CHAIN_STEPS] = 20).
     */
    internal fun resolveDeltaChain(
        delta: DeltaManifest,
        currentVersionCode: Int,
        baseIdentity: BaseApkIdentity?,
        hasBaseXray: Boolean = true,
        maxSteps: Int = MAX_DELTA_CHAIN_STEPS
    ): ChainResolutionResult {
        if (currentVersionCode <= 0 || delta.toVersionCode <= currentVersionCode) {
            return ChainResolutionResult(emptyList(), 0L, "version_not_newer")
        }
        val threshold = if (delta.fullSize > 0L) {
            (delta.fullSize * DELTA_MAX_RATIO_PERCENT) / 100L
        } else {
            Long.MAX_VALUE
        }

        val edgeByPair = HashMap<Pair<Int, Int>, DeltaChainStep>()

        fun considerStep(step: DeltaChainStep) {
            if (step.fromVersionCode < currentVersionCode || step.toVersionCode <= step.fromVersionCode) return
            if (step.toVersionCode > delta.toVersionCode) return
            if (step.toApkSize <= 0L || normalizeSha256(step.toApkSha256) == null) return
            if (step.downloadBytes <= 0L) return

            val fromSize = step.splitEntry?.fromApkSize ?: step.fullDeltaEntry?.fromApkSize ?: -1L
            val fromSha = step.splitEntry?.fromApkSha256 ?: step.fullDeltaEntry?.fromApkSha256 ?: ""
            if (fromSize <= 0L || normalizeSha256(fromSha) == null) return

            if (step.fromVersionCode == currentVersionCode) {
                if (!matchesBaseIdentity(step.fromVersionCode, fromSize, fromSha, baseIdentity)) return
                val sp = step.splitEntry
                if (sp != null && !sp.xrayUnchanged && !hasBaseXray) return
            }

            val key = step.fromVersionCode to step.toVersionCode
            val existing = edgeByPair[key]
            if (existing == null || step.downloadBytes < existing.downloadBytes) {
                edgeByPair[key] = step
            }
        }

        for (sp in delta.allSplitPatches) {
            val targetVc = if (sp.toVersionCode > 0) sp.toVersionCode else delta.toVersionCode
            val targetSize = if (sp.toApkSize > 0L) sp.toApkSize else if (targetVc == delta.toVersionCode) delta.fullSize else -1L
            val targetSha = if (sp.toApkSha256.isNotBlank()) sp.toApkSha256 else if (targetVc == delta.toVersionCode) delta.targetApkSha256 else ""
            if (sp.apkNoXrayPatchDownloadUrl.isNullOrBlank()) continue
            if (!sp.xrayUnchanged && (sp.xrayPatchDownloadUrl.isNullOrBlank() || normalizeSha256(sp.oldXrayRawSha256) == null)) continue
            considerStep(
                DeltaChainStep(
                    fromVersionCode = sp.fromVersionCode,
                    toVersionCode = targetVc,
                    toApkSize = targetSize,
                    toApkSha256 = targetSha,
                    splitEntry = sp
                )
            )
        }

        for (fp in delta.allPatches) {
            val targetVc = if (fp.toVersionCode > 0) fp.toVersionCode else delta.toVersionCode
            val targetSize = if (fp.toApkSize > 0L) fp.toApkSize else if (targetVc == delta.toVersionCode) delta.fullSize else -1L
            val targetSha = if (fp.toApkSha256.isNotBlank()) fp.toApkSha256 else if (targetVc == delta.toVersionCode) delta.targetApkSha256 else ""
            if (fp.patchDownloadUrl.isNullOrBlank()) continue
            considerStep(
                DeltaChainStep(
                    fromVersionCode = fp.fromVersionCode,
                    toVersionCode = targetVc,
                    toApkSize = targetSize,
                    toApkSha256 = targetSha,
                    fullDeltaEntry = fp
                )
            )
        }

        val outgoing = edgeByPair.values.groupBy { it.fromVersionCode }
        data class NodeState(
            val vc: Int,
            val steps: List<DeltaChainStep>,
            val bytes: Long,
            val apkSize: Long,
            val apkSha: String
        )

        val queue = ArrayDeque<NodeState>()
        val bestByVc = HashMap<Int, Long>()
        var capExceeded = false
        var bestTarget: NodeState? = null

        queue.addLast(NodeState(currentVersionCode, emptyList(), 0L, baseIdentity?.size ?: -1L, baseIdentity?.sha256.orEmpty()))

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur.vc == delta.toVersionCode) {
                if (cur.apkSize == delta.fullSize &&
                    cur.apkSha.equals(delta.targetApkSha256, ignoreCase = true)
                ) {
                    if (bestTarget == null || cur.bytes < bestTarget.bytes) {
                        bestTarget = cur
                    }
                }
                continue
            }
            if (cur.steps.size >= maxSteps) {
                if (!outgoing[cur.vc].isNullOrEmpty()) {
                    capExceeded = true
                }
                continue
            }
            val nextEdges = outgoing[cur.vc] ?: continue
            for (edge in nextEdges) {
                val edgeFromSize = edge.splitEntry?.fromApkSize ?: edge.fullDeltaEntry?.fromApkSize ?: -1L
                val edgeFromSha = edge.splitEntry?.fromApkSha256 ?: edge.fullDeltaEntry?.fromApkSha256 ?: ""
                if (cur.steps.isNotEmpty()) {
                    if (cur.apkSize != edgeFromSize || !cur.apkSha.equals(edgeFromSha, ignoreCase = true)) {
                        continue
                    }
                }
                val newBytes = if (cur.bytes <= Long.MAX_VALUE - edge.downloadBytes) {
                    cur.bytes + edge.downloadBytes
                } else {
                    continue
                }
                if (newBytes >= threshold) continue
                val prevBest = bestByVc[edge.toVersionCode]
                if (prevBest != null && prevBest <= newBytes) continue
                bestByVc[edge.toVersionCode] = newBytes
                queue.addLast(
                    NodeState(
                        vc = edge.toVersionCode,
                        steps = cur.steps + edge,
                        bytes = newBytes,
                        apkSize = edge.toApkSize,
                        apkSha = edge.toApkSha256
                    )
                )
            }
        }

        val winner = bestTarget ?: return ChainResolutionResult(
            emptyList(),
            0L,
            if (capExceeded) "chain_cap_exceeded" else "chain_missing_link"
        )
        if (winner.steps.size > maxSteps) {
            return ChainResolutionResult(emptyList(), 0L, "chain_cap_exceeded")
        }
        if (winner.bytes >= threshold) {
            return ChainResolutionResult(emptyList(), 0L, "chain_exceeds_65pct")
        }
        return ChainResolutionResult(winner.steps, winner.bytes, "ok")
    }

    internal suspend fun executeDeltaChain(
        chain: List<DeltaChainStep>,
        initialBaseApk: File,
        workDir: File,
        targetFile: File,
        expectedFinalSize: Long,
        expectedFinalSha256: String,
        applyStep: suspend (step: DeltaChainStep, stepBaseApk: File, stepOutApk: File) -> Result<File>
    ): Result<File> {
        if (chain.isEmpty()) {
            return Result.failure(IllegalArgumentException("Delta chain is empty"))
        }
        if (chain.size > MAX_DELTA_CHAIN_STEPS) {
            return Result.failure(IllegalStateException("chain_cap_exceeded (${chain.size} > $MAX_DELTA_CHAIN_STEPS)"))
        }
        workDir.mkdirs()
        var currentBase = initialBaseApk
        var ownsCurrentBase = false
        try {
            chain.forEachIndexed { idx, step ->
                val isLast = idx == chain.lastIndex
                val stepOut = if (isLast) targetFile else File(workDir, "chain-step-${step.toVersionCode}.apk")
                if (stepOut.exists()) stepOut.delete()

                val res = applyStep(step, currentBase, stepOut)
                if (res.isFailure) {
                    runCatching { stepOut.delete() }
                    return Result.failure(
                        IllegalStateException(
                            "chain_step_${idx}_failed (b${step.fromVersionCode}->b${step.toVersionCode}): ${res.exceptionOrNull()?.message}",
                            res.exceptionOrNull()
                        )
                    )
                }
                val outFile = res.getOrThrow()
                val actualSize = outFile.length()
                val actualSha = BsPatch.sha256Hex(outFile)
                val expectedSize = if (isLast) expectedFinalSize else step.toApkSize
                val expectedSha = if (isLast) expectedFinalSha256 else step.toApkSha256
                if (expectedSize > 0L && actualSize != expectedSize) {
                    runCatching { outFile.delete() }
                    return Result.failure(
                        IllegalStateException(
                            "chain_step_${idx}_size_mismatch (b${step.fromVersionCode}->b${step.toVersionCode}: expected $expectedSize, got $actualSize)"
                        )
                    )
                }
                if (expectedSha.isNotBlank() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                    runCatching { outFile.delete() }
                    return Result.failure(
                        IllegalStateException(
                            "chain_step_${idx}_sha_mismatch (b${step.fromVersionCode}->b${step.toVersionCode})"
                        )
                    )
                }

                if (ownsCurrentBase) {
                    runCatching { currentBase.delete() }
                }
                currentBase = outFile
                ownsCurrentBase = !isLast
            }
            return Result.success(targetFile)
        } finally {
            if (ownsCurrentBase) {
                runCatching { currentBase.delete() }
            }
        }
    }

    internal fun extractLibXrayFromApk(apkFile: File, workDir: File): Result<File> = runCatching {
        require(apkFile.isFile) { "Base APK missing: ${apkFile.name}" }
        if (!workDir.isDirectory && !workDir.mkdirs()) {
            throw java.io.IOException("Failed to create workDir: ${workDir.absolutePath}")
        }
        java.util.zip.ZipFile(apkFile).use { zip ->
            val entryName = "lib/arm64-v8a/${XrayConfigBuilder.BINARY_NAME}"
            val entry = zip.getEntry(entryName)
                ?: throw IllegalStateException("$entryName missing in ${apkFile.name}")
            val outFile = File(workDir, "prev-${XrayConfigBuilder.BINARY_NAME}")
            zip.getInputStream(entry).use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            outFile
        }
    }

    internal fun deflateRaw(inputFile: File, outputFile: File, level: Int): File {
        require(level in 1..9) { "Unsupported deflate level: $level" }
        val deflater = Deflater(level, true)
        try {
            val inBuf = ByteArray(64 * 1024)
            val outBuf = ByteArray(64 * 1024)
            FileInputStream(inputFile).use { fis ->
                FileOutputStream(outputFile).use { fos ->
                    while (true) {
                        val read = fis.read(inBuf)
                        if (read < 0) break
                        if (read == 0) continue
                        deflater.setInput(inBuf, 0, read)
                        while (!deflater.needsInput()) {
                            val count = deflater.deflate(outBuf)
                            if (count > 0) fos.write(outBuf, 0, count)
                        }
                    }
                    deflater.finish()
                    while (!deflater.finished()) {
                        val count = deflater.deflate(outBuf)
                        if (count > 0) fos.write(outBuf, 0, count)
                    }
                }
            }
        } finally {
            deflater.end()
        }
        return outputFile
    }

    private fun copyFileRange(src: File, startOffset: Long, length: Long, dst: FileOutputStream) {
        if (length <= 0L) return
        RandomAccessFile(src, "r").use { raf ->
            raf.seek(startOffset)
            var remaining = length
            val buf = ByteArray(64 * 1024)
            while (remaining > 0L) {
                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                val read = raf.read(buf, 0, toRead)
                if (read < 0) {
                    throw IllegalStateException("Unexpected EOF reading ${src.name} at offset $startOffset")
                }
                dst.write(buf, 0, read)
                remaining -= read.toLong()
            }
        }
    }

    /**
     * Reconstructs the exact bit-for-bit signed target APK from:
     * 1. [baseApkFile] with `lib/arm64-v8a/libxray.so` raw data slice removed + [apkNoXrayPatchFile]
     * 2. Either unchanged raw `libxray.so` bytes from [baseApkFile] OR patched+re-deflated [baseXrayFile]
     *    via [xrayPatchFile]
     *
     * Verifies SHA-256 of every patch input, the compressed `libxray.so` slice, and the final
     * reassembled APK against [targetApkSha256]. On any failure, deletes temp artifacts and leaves
     * [outputApkFile] untouched.
     */
    internal fun formatSplitFailureReason(stage: String, err: Throwable?): String {
        val msg = err?.message.orEmpty()
        val lower = msg.lowercase(java.util.Locale.US)
        val effectiveStage = when {
            lower.contains("signer") || lower.contains("signature") -> "signer"
            lower.contains("sha") || lower.contains("checksum") || lower.contains("integrity") || lower.contains("size mismatch") -> "verify"
            else -> stage
        }
        val reason = when {
            lower.contains("signer") || lower.contains("signature") -> "signer_mismatch"
            lower.contains("sha") || lower.contains("checksum") || lower.contains("integrity") -> "sha256_mismatch"
            lower.contains("size mismatch") || lower.contains("truncated") || lower.contains("content-range") -> "size_mismatch"
            lower.contains("base libxray") || lower.contains("oldxrayrawsha256") -> "missing_base_xray"
            lower.contains("http ") || lower.contains("status ") -> "http_error"
            lower.contains("timeout") || lower.contains("timed out") -> "timeout"
            lower.contains("corrupt") || lower.contains("bspatch") -> "patch_corrupt"
            err is java.io.IOException -> "io_error"
            else -> "unknown"
        }
        val detail = msg.replace('\n', ' ').trim().take(160).ifBlank { err?.javaClass?.simpleName ?: "none" }
        return "stage=$effectiveStage reason=$reason detail=$detail"
    }

    internal fun applySplitDeltaPatch(
        baseApkFile: File,
        baseXrayFile: File?,
        apkNoXrayPatchFile: File,
        xrayPatchFile: File?,
        split: SplitDeltaPatchEntry,
        targetApkSha256: String,
        outputApkFile: File,
        workDir: File
    ): Result<File> = runCatching {
        require(baseApkFile.isFile) { "Base APK missing: ${baseApkFile.name}" }
        require(apkNoXrayPatchFile.isFile) { "APK-no-xray patch missing: ${apkNoXrayPatchFile.name}" }
        require(split.oldXrayDataOffset >= 0L && split.oldXrayCompressedSize >= 0L) {
            "Invalid old libxray slice bounds"
        }
        val baseLen = baseApkFile.length()
        require(split.oldXrayDataOffset + split.oldXrayCompressedSize <= baseLen) {
            "Base APK shorter than old libxray slice bounds"
        }

        val actualApkPatchSha = BsPatch.sha256Hex(apkNoXrayPatchFile)
        require(actualApkPatchSha.equals(split.apkNoXrayPatchSha256, ignoreCase = true)) {
            "apk-no-xray patch SHA-256 mismatch (expected ${split.apkNoXrayPatchSha256}, got $actualApkPatchSha)"
        }

        workDir.mkdirs()
        val oldStripped = File(workDir, "old_stripped.bin")
        val newStripped = File(workDir, "new_stripped.bin")
        val newXrayRaw = File(workDir, "new_libxray.so")
        val newXrayComp = File(workDir, "new_libxray.deflate")
        val tmpApk = File(workDir, "${outputApkFile.name}.split.tmp")

        try {
            // 1. Strip old libxray.so raw data slice from baseApkFile -> oldStripped
            FileOutputStream(oldStripped).use { out ->
                copyFileRange(baseApkFile, 0L, split.oldXrayDataOffset, out)
                val suffixStart = split.oldXrayDataOffset + split.oldXrayCompressedSize
                copyFileRange(baseApkFile, suffixStart, baseLen - suffixStart, out)
            }

            // 2. Patch oldStripped -> newStripped and immediately drop oldStripped
            BsPatch.patch(
                oldFile = oldStripped,
                patchFile = apkNoXrayPatchFile,
                newFile = newStripped,
                maxNewSize = MAX_APK_SIZE_BYTES
            )
            runCatching { oldStripped.delete() }
            val newStrippedLen = newStripped.length()
            require(split.newXrayDataOffset in 0L..newStrippedLen) {
                "newXrayDataOffset ${split.newXrayDataOffset} out of range (0..$newStrippedLen)"
            }

            // 3. Obtain exact compressed bytes of target libxray.so
            if (split.xrayUnchanged) {
                FileOutputStream(newXrayComp).use { out ->
                    copyFileRange(baseApkFile, split.oldXrayDataOffset, split.oldXrayCompressedSize, out)
                }
            } else {
                val baseXray = baseXrayFile?.takeIf { it.isFile }
                    ?: throw IllegalStateException("Base libxray.so missing for split delta")
                val expectedOldXraySha = requireNotNull(normalizeSha256(split.oldXrayRawSha256)) {
                    "Missing base libxray.so SHA-256 identity in split manifest"
                }
                val actualOldXraySha = BsPatch.sha256Hex(baseXray)
                require(actualOldXraySha == expectedOldXraySha) {
                    "Base libxray.so SHA-256 mismatch (expected $expectedOldXraySha, got $actualOldXraySha)"
                }
                val xPatch = xrayPatchFile?.takeIf { it.isFile }
                    ?: throw IllegalStateException("xray-delta patch missing")
                val actualXrayPatchSha = BsPatch.sha256Hex(xPatch)
                require(actualXrayPatchSha.equals(split.xrayPatchSha256, ignoreCase = true)) {
                    "xray-delta patch SHA-256 mismatch (expected ${split.xrayPatchSha256}, got $actualXrayPatchSha)"
                }
                BsPatch.patch(
                    oldFile = baseXray,
                    patchFile = xPatch,
                    newFile = newXrayRaw,
                    maxNewSize = MAX_APK_SIZE_BYTES
                )
                val actualRawSha = BsPatch.sha256Hex(newXrayRaw)
                require(actualRawSha.equals(split.newXrayRawSha256, ignoreCase = true)) {
                    "Patched libxray.so SHA-256 mismatch (expected ${split.newXrayRawSha256}, got $actualRawSha)"
                }
                deflateRaw(newXrayRaw, newXrayComp, split.xrayDeflateLevel)
                runCatching { newXrayRaw.delete() }
            }

            require(newXrayComp.length() == split.newXrayCompressedSize) {
                "Compressed libxray.so size mismatch (expected ${split.newXrayCompressedSize}, got ${newXrayComp.length()})"
            }
            val actualCompSha = BsPatch.sha256Hex(newXrayComp)
            require(actualCompSha.equals(split.newXrayCompressedSha256, ignoreCase = true)) {
                "Compressed libxray.so SHA-256 mismatch (expected ${split.newXrayCompressedSha256}, got $actualCompSha)"
            }

            // 4. Splice newXrayComp into newStripped at newXrayDataOffset -> tmpApk, then drop intermediates
            FileOutputStream(tmpApk).use { out ->
                copyFileRange(newStripped, 0L, split.newXrayDataOffset, out)
                FileInputStream(newXrayComp).use { it.copyTo(out) }
                copyFileRange(newStripped, split.newXrayDataOffset, newStrippedLen - split.newXrayDataOffset, out)
            }
            runCatching { newStripped.delete() }
            runCatching { newXrayComp.delete() }

            // 5. Verify bit-exact final signed APK SHA-256
            val actualApkSha = BsPatch.sha256Hex(tmpApk)
            require(actualApkSha.equals(targetApkSha256, ignoreCase = true)) {
                "Reassembled APK SHA-256 mismatch (expected $targetApkSha256, got $actualApkSha)"
            }

            outputApkFile.parentFile?.mkdirs()
            if (outputApkFile.exists()) outputApkFile.delete()
            if (!tmpApk.renameTo(outputApkFile)) {
                tmpApk.copyTo(outputApkFile, overwrite = true)
                tmpApk.delete()
            }
            outputApkFile
        } finally {
            runCatching { oldStripped.delete() }
            runCatching { newStripped.delete() }
            runCatching { newXrayRaw.delete() }
            runCatching { newXrayComp.delete() }
            runCatching { tmpApk.delete() }
        }
    }

    internal fun resolveBaseXrayFile(baseApkFile: File?, nativeLibraryDir: String? = null): File? {
        if (!nativeLibraryDir.isNullOrBlank()) {
            val fromNativeDir = File(nativeLibraryDir, XrayConfigBuilder.BINARY_NAME)
            if (fromNativeDir.isFile) return fromNativeDir
        }
        val parent = baseApkFile?.parentFile ?: return null
        val fromArm64 = File(parent, "lib/arm64/${XrayConfigBuilder.BINARY_NAME}")
        if (fromArm64.isFile) return fromArm64
        val fromArm64V8a = File(parent, "lib/arm64-v8a/${XrayConfigBuilder.BINARY_NAME}")
        if (fromArm64V8a.isFile) return fromArm64V8a
        return null
    }

    suspend fun downloadUpdate(
        release: ReleaseInfo,
        baseApkPath: String?,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        cacheDir: File,
        nativeLibraryDir: String? = null,
        baseIdentityOverride: BaseApkIdentity? = null,
        onStatus: (String) -> Unit = {},
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> {
        val delta = release.deltaManifest
        val targetVersionCode = delta?.toVersionCode ?: -1
        val matchedPatch = delta?.matchedPatch
        val matchedSplit = delta?.matchedSplitPatch
        val baseApkFile = baseApkPath?.takeIf { it.isNotBlank() }?.let { File(it) }
        val baseXrayCandidate = resolveBaseXrayFile(baseApkFile, nativeLibraryDir)

        // Hash installed base APK once and reuse for both split and full delta selection.
        val needsBaseIdentity = delta != null && (
            matchedSplit != null ||
                matchedPatch != null ||
                delta.allPatches.isNotEmpty() ||
                delta.allSplitPatches.isNotEmpty()
            )
        val baseIdentity = if (needsBaseIdentity) {
            baseIdentityOverride ?: withContext(Dispatchers.IO) {
                computeBaseApkIdentity(baseApkFile, currentVersionCode)
            }
        } else {
            baseIdentityOverride
        }

        val plan = selectUpdatePlan(
            release = release,
            currentVersionCode = currentVersionCode,
            baseIdentity = baseIdentity,
            hasBaseXray = baseXrayCandidate != null
        )

        // 1. Prefer split delta (apk-no-xray-delta + xray-delta) when smaller, identity-matched, and space allows.
        val split = plan.splitEntry
        if (plan.path == UpdatePath.SPLIT_DELTA &&
            delta != null &&
            split != null &&
            baseApkFile != null &&
            baseApkFile.isFile &&
            !split.apkNoXrayPatchDownloadUrl.isNullOrBlank()
        ) {
            val peakBytes = estimateSplitPeakBytes(split, baseApkFile.length(), delta.fullSize)
            if (!hasEnoughCacheSpace(cacheDir, peakBytes)) {
                DiagnosticsLog.record("Update", "Split delta skipped (split_low_space)")
                onStatus("Low storage for split patch, trying fallback...")
            } else {
                onStatus("Downloading split patch...")
                val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
                val splitWorkDir = File(updatesDir, "split-work-$targetVersionCode")
                val safeTargetName = sanitizeFileName(delta.fullAssetName)
                val totalSplitBytes = split.combinedSize
                var apkPatchFile: File? = null
                var xrayPatchFile: File? = null
                var splitStage = "download_apk_patch"
                try {
                    val apkPatchRes = downloadApk(
                        downloadUrl = split.apkNoXrayPatchDownloadUrl,
                        fileName = split.apkNoXrayPatchAssetName,
                        cacheDir = cacheDir,
                        expectedTotalBytes = split.apkNoXrayPatchSize,
                        expectedSha256 = split.apkNoXrayPatchSha256,
                        preservePartialOnCancel = false,
                        protectedFileNames = setOf(safeTargetName),
                        onProgress = { p ->
                            val pct = if (totalSplitBytes > 0L) ((p.downloadedBytes * 100L) / totalSplitBytes).toInt().coerceIn(0, 99) else p.percent
                            onProgress(DownloadProgress(p.downloadedBytes, totalSplitBytes, pct, p.speedBytesPerSec))
                        }
                    )
                    if (apkPatchRes.isFailure) {
                        throw apkPatchRes.exceptionOrNull() ?: IllegalStateException("apk-no-xray download failed")
                    }
                    apkPatchFile = apkPatchRes.getOrThrow()

                    if (!split.xrayUnchanged) {
                        splitStage = "download_xray_patch"
                        val xrayUrl = split.xrayPatchDownloadUrl!!
                        val baseOffset = split.apkNoXrayPatchSize
                        val xrayPatchRes = downloadApk(
                            downloadUrl = xrayUrl,
                            fileName = split.xrayPatchAssetName,
                            cacheDir = cacheDir,
                            expectedTotalBytes = split.xrayPatchSize,
                            expectedSha256 = split.xrayPatchSha256,
                            preservePartialOnCancel = false,
                            protectedFileNames = setOf(apkPatchFile.name, safeTargetName),
                            onProgress = { p ->
                                val combinedDown = baseOffset + p.downloadedBytes
                                val pct = if (totalSplitBytes > 0L) ((combinedDown * 100L) / totalSplitBytes).toInt().coerceIn(0, 100) else p.percent
                                onProgress(DownloadProgress(combinedDown, totalSplitBytes, pct, p.speedBytesPerSec))
                            }
                        )
                        if (xrayPatchRes.isFailure) {
                            throw xrayPatchRes.exceptionOrNull() ?: IllegalStateException("xray-delta download failed")
                        }
                        xrayPatchFile = xrayPatchRes.getOrThrow()
                    }

                    splitStage = "apply"
                    onStatus("Reassembling signed APK...")
                    val targetFile = File(updatesDir, safeTargetName)
                    val splitRes = withContext(Dispatchers.IO) {
                        applySplitDeltaPatch(
                            baseApkFile = baseApkFile,
                            baseXrayFile = baseXrayCandidate,
                            apkNoXrayPatchFile = apkPatchFile!!,
                            xrayPatchFile = xrayPatchFile,
                            split = split,
                            targetApkSha256 = delta.targetApkSha256,
                            outputApkFile = targetFile,
                            workDir = splitWorkDir
                        )
                    }
                    if (splitRes.isSuccess) {
                        DiagnosticsLog.record(
                            "Update",
                            "Split delta applied: ${split.apkNoXrayPatchAssetName} (${split.apkNoXrayPatchSize} B) + ${if (split.xrayUnchanged) "xray unchanged" else "${split.xrayPatchAssetName} (${split.xrayPatchSize} B)"}"
                        )
                        onStatus("Ready to install")
                        return Result.success(splitRes.getOrThrow())
                    }
                    throw splitRes.exceptionOrNull() ?: IllegalStateException("Split delta reconstruction failed")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val reason = formatSplitFailureReason(splitStage, e)
                    DiagnosticsLog.record("Update", "Split delta failed $reason")
                    onStatus("Split delta failed, trying full delta...")
                } finally {
                    runCatching { apkPatchFile?.delete() }
                    runCatching { xrayPatchFile?.delete() }
                    runCatching { splitWorkDir.deleteRecursively() }
                }
            }
        } else if (delta != null) {
            DiagnosticsLog.record("Update", "Split delta skipped (${plan.reasonCode})")
        }

        // 2. Full-APK delta fallback (only when base identity matches and space allows).
        val fullDelta = if (plan.path == UpdatePath.FULL_DELTA) plan.fullDeltaEntry else matchedPatch
        val fullDeltaIdentityOk = fullDelta != null &&
            fullDelta.fromApkSize > 0L &&
            normalizeSha256(fullDelta.fromApkSha256) != null &&
            matchesBaseIdentity(fullDelta.fromVersionCode, fullDelta.fromApkSize, fullDelta.fromApkSha256, baseIdentity)
        val fullDeltaThreshold = if (delta != null && delta.fullSize > 0L) {
            (delta.fullSize * DELTA_MAX_RATIO_PERCENT) / 100L
        } else {
            Long.MAX_VALUE
        }
        if (delta != null &&
            fullDelta != null &&
            fullDeltaIdentityOk &&
            fullDelta.fromVersionCode == currentVersionCode &&
            delta.toVersionCode > currentVersionCode &&
            fullDelta.patchSize < fullDeltaThreshold &&
            !fullDelta.patchDownloadUrl.isNullOrBlank() &&
            baseApkFile != null &&
            baseApkFile.isFile &&
            hasEnoughCacheSpace(cacheDir, fullDelta.patchSize + delta.fullSize + SPLIT_CACHE_HEADROOM_BYTES)
        ) {
            onStatus("Downloading patch...")
            val patchPartName = partFileNameFor(
                fileName = fullDelta.patchAssetName,
                targetVersionCode = targetVersionCode,
                isPatch = true
            )
            val patchResult = downloadApk(
                downloadUrl = fullDelta.patchDownloadUrl,
                fileName = fullDelta.patchAssetName,
                cacheDir = cacheDir,
                partFileNameOverride = patchPartName,
                expectedTotalBytes = fullDelta.patchSize,
                expectedSha256 = fullDelta.patchSha256,
                preservePartialOnCancel = true,
                onProgress = onProgress
            )
            if (patchResult.isSuccess) {
                val patchFile = patchResult.getOrThrow()
                val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
                val safeTargetName = sanitizeFileName(delta.fullAssetName)
                val targetFile = File(updatesDir, safeTargetName)
                val tmpTargetFile = File(updatesDir, "$safeTargetName.tmp")
                try {
                    val patched = withContext(Dispatchers.IO) {
                        onStatus("Verifying patch SHA-256...")
                        val actualPatchSha = BsPatch.sha256Hex(patchFile)
                        if (!actualPatchSha.equals(fullDelta.patchSha256, ignoreCase = true)) {
                            throw IllegalStateException(
                                "Delta patch SHA-256 mismatch (expected ${fullDelta.patchSha256}, got $actualPatchSha)"
                            )
                        }
                        onStatus("Applying delta...")
                        BsPatch.patch(
                            oldFile = baseApkFile,
                            patchFile = patchFile,
                            newFile = tmpTargetFile,
                            expectedNewSize = delta.fullSize.takeIf { it > 0L } ?: -1L,
                            maxNewSize = MAX_APK_SIZE_BYTES
                        )
                        onStatus("Verifying SHA-256...")
                        val actualSha = BsPatch.sha256Hex(tmpTargetFile)
                        if (!actualSha.equals(delta.targetApkSha256, ignoreCase = true)) {
                            throw IllegalStateException(
                                "Patched APK SHA-256 mismatch (expected ${delta.targetApkSha256}, got $actualSha)"
                            )
                        }
                        if (targetFile.exists()) {
                            targetFile.delete()
                        }
                        if (!tmpTargetFile.renameTo(targetFile)) {
                            tmpTargetFile.copyTo(targetFile, overwrite = true)
                            tmpTargetFile.delete()
                        }
                        targetFile
                    }
                    onStatus("Ready to install")
                    return Result.success(patched)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    DiagnosticsLog.record("Update", "Full delta failed (full_delta_apply_failed)")
                    runCatching { tmpTargetFile.delete() }
                    runCatching { targetFile.delete() }
                    cancelPartialDownload(
                        fileName = fullDelta.patchAssetName,
                        cacheDir = cacheDir,
                        targetVersionCode = targetVersionCode,
                        isPatch = true
                    )
                    onStatus("Delta failed, downloading full APK...")
                } finally {
                    runCatching { patchFile.delete() }
                }
            } else {
                cancelPartialDownload(
                    fileName = fullDelta.patchAssetName,
                    cacheDir = cacheDir,
                    targetVersionCode = targetVersionCode,
                    isPatch = true
                )
                onStatus("Delta download failed, downloading full APK...")
            }
        } else if (delta != null && fullDelta != null && !fullDeltaIdentityOk) {
            DiagnosticsLog.record("Update", "Full delta skipped (full_delta_base_mismatch)")
        }

        // 2.5. Multi-step chained delta (when installed build skipped 1..MAX_DELTA_CHAIN_STEPS builds)
        if (plan.path == UpdatePath.CHAINED_DELTA &&
            delta != null &&
            plan.chainSteps.isNotEmpty() &&
            baseApkFile != null &&
            baseApkFile.isFile
        ) {
            val totalChainBytes = plan.downloadBytes
            val chainDesc = buildString {
                append("b").append(plan.chainSteps.first().fromVersionCode)
                for (st in plan.chainSteps) append("->b").append(st.toVersionCode)
            }
            DiagnosticsLog.record(
                "Update",
                "Chained delta selected: ${plan.chainSteps.size} steps ($chainDesc), total $totalChainBytes B vs ${delta.fullSize} B full"
            )
            onStatus("Downloading chained patch (${plan.chainSteps.size} steps)...")
            val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
            val chainWorkDir = File(updatesDir, "chain-work-$targetVersionCode").apply { mkdirs() }
            val safeTargetName = sanitizeFileName(delta.fullAssetName)
            val targetFile = File(updatesDir, safeTargetName)
            var bytesCompleted = 0L
            try {
                val chainRes = executeDeltaChain(
                    chain = plan.chainSteps,
                    initialBaseApk = baseApkFile,
                    workDir = chainWorkDir,
                    targetFile = targetFile,
                    expectedFinalSize = delta.fullSize,
                    expectedFinalSha256 = delta.targetApkSha256
                ) { step, stepBaseApk, stepOutApk ->
                    val sp = step.splitEntry
                    val fp = step.fullDeltaEntry
                    if (sp != null) {
                        val stepWorkDir = File(chainWorkDir, "split-${step.fromVersionCode}-${step.toVersionCode}")
                        var apkPatchFile: File? = null
                        var xrayPatchFile: File? = null
                        try {
                            val apkPatchUrl = sp.apkNoXrayPatchDownloadUrl
                                ?: return@executeDeltaChain Result.failure(IllegalStateException("missing apk-no-xray url"))
                            val apkRes = downloadApk(
                                downloadUrl = apkPatchUrl,
                                fileName = sp.apkNoXrayPatchAssetName,
                                cacheDir = cacheDir,
                                expectedTotalBytes = sp.apkNoXrayPatchSize,
                                expectedSha256 = sp.apkNoXrayPatchSha256,
                                preservePartialOnCancel = false,
                                protectedFileNames = setOf(safeTargetName),
                                onProgress = { p ->
                                    val down = bytesCompleted + p.downloadedBytes
                                    val pct = if (totalChainBytes > 0L) ((down * 100L) / totalChainBytes).toInt().coerceIn(0, 99) else p.percent
                                    onProgress(DownloadProgress(down, totalChainBytes, pct, p.speedBytesPerSec))
                                }
                            )
                            if (apkRes.isFailure) return@executeDeltaChain Result.failure(apkRes.exceptionOrNull()!!)
                            apkPatchFile = apkRes.getOrThrow()
                            bytesCompleted += sp.apkNoXrayPatchSize

                            if (!sp.xrayUnchanged) {
                                val xrayUrl = sp.xrayPatchDownloadUrl
                                    ?: return@executeDeltaChain Result.failure(IllegalStateException("missing xray url"))
                                val xrayRes = downloadApk(
                                    downloadUrl = xrayUrl,
                                    fileName = sp.xrayPatchAssetName,
                                    cacheDir = cacheDir,
                                    expectedTotalBytes = sp.xrayPatchSize,
                                    expectedSha256 = sp.xrayPatchSha256,
                                    preservePartialOnCancel = false,
                                    protectedFileNames = setOf(apkPatchFile.name, safeTargetName),
                                    onProgress = { p ->
                                        val down = bytesCompleted + p.downloadedBytes
                                        val pct = if (totalChainBytes > 0L) ((down * 100L) / totalChainBytes).toInt().coerceIn(0, 99) else p.percent
                                        onProgress(DownloadProgress(down, totalChainBytes, pct, p.speedBytesPerSec))
                                    }
                                )
                                if (xrayRes.isFailure) return@executeDeltaChain Result.failure(xrayRes.exceptionOrNull()!!)
                                xrayPatchFile = xrayRes.getOrThrow()
                                bytesCompleted += sp.xrayPatchSize
                            }

                            val stepXrayBase = if (sp.xrayUnchanged) {
                                null
                            } else if (step.fromVersionCode == currentVersionCode) {
                                baseXrayCandidate
                            } else {
                                val extracted = extractLibXrayFromApk(stepBaseApk, stepWorkDir)
                                if (extracted.isFailure) {
                                    val err = extracted.exceptionOrNull()
                                    val reason = err?.message ?: err?.javaClass?.simpleName ?: "unknown"
                                    DiagnosticsLog.record(
                                        "Update",
                                        "Chain step b${step.fromVersionCode}->b${step.toVersionCode} libxray extraction failed: $reason"
                                    )
                                    return@executeDeltaChain Result.failure(
                                        IllegalStateException(
                                            "Base libxray.so extraction failed for b${step.fromVersionCode}->b${step.toVersionCode}: $reason",
                                            err
                                        )
                                    )
                                }
                                extracted.getOrThrow()
                            }
                            withContext(Dispatchers.IO) {
                                applySplitDeltaPatch(
                                    baseApkFile = stepBaseApk,
                                    baseXrayFile = stepXrayBase,
                                    apkNoXrayPatchFile = apkPatchFile!!,
                                    xrayPatchFile = xrayPatchFile,
                                    split = sp,
                                    targetApkSha256 = step.toApkSha256,
                                    outputApkFile = stepOutApk,
                                    workDir = stepWorkDir
                                )
                            }
                        } finally {
                            runCatching { apkPatchFile?.delete() }
                            runCatching { xrayPatchFile?.delete() }
                            runCatching { stepWorkDir.deleteRecursively() }
                        }
                    } else if (fp != null) {
                        val fpUrl = fp.patchDownloadUrl
                            ?: return@executeDeltaChain Result.failure(IllegalStateException("missing full delta url"))
                        val fpRes = downloadApk(
                            downloadUrl = fpUrl,
                            fileName = fp.patchAssetName,
                            cacheDir = cacheDir,
                            expectedTotalBytes = fp.patchSize,
                            expectedSha256 = fp.patchSha256,
                            preservePartialOnCancel = false,
                            protectedFileNames = setOf(safeTargetName),
                            onProgress = { p ->
                                val down = bytesCompleted + p.downloadedBytes
                                val pct = if (totalChainBytes > 0L) ((down * 100L) / totalChainBytes).toInt().coerceIn(0, 99) else p.percent
                                onProgress(DownloadProgress(down, totalChainBytes, pct, p.speedBytesPerSec))
                            }
                        )
                        if (fpRes.isFailure) return@executeDeltaChain Result.failure(fpRes.exceptionOrNull()!!)
                        val fpFile = fpRes.getOrThrow()
                        bytesCompleted += fp.patchSize
                        try {
                            withContext(Dispatchers.IO) {
                                val actualSha = BsPatch.sha256Hex(fpFile)
                                if (!actualSha.equals(fp.patchSha256, ignoreCase = true)) {
                                    throw IllegalStateException("chain patch sha mismatch")
                                }
                                BsPatch.patch(
                                    oldFile = stepBaseApk,
                                    patchFile = fpFile,
                                    newFile = stepOutApk,
                                    expectedNewSize = step.toApkSize.takeIf { it > 0L } ?: -1L,
                                    maxNewSize = MAX_APK_SIZE_BYTES
                                )
                                Result.success(stepOutApk)
                            }
                        } catch (e: Exception) {
                            Result.failure(e)
                        } finally {
                            runCatching { fpFile.delete() }
                        }
                    } else {
                        Result.failure(IllegalStateException("invalid chain step"))
                    }
                }
                if (chainRes.isSuccess) {
                    val outApk = chainRes.getOrThrow()
                    DiagnosticsLog.record(
                        "Update",
                        "Chained delta succeeded: ${plan.chainSteps.size} steps ($chainDesc), $totalChainBytes B downloaded"
                    )
                    cleanupUpdatesDir(updatesDir, keepPartFileName = null, protectedFileNames = setOf(outApk.name))
                    return Result.success(outApk)
                }
                DiagnosticsLog.record(
                    "Update",
                    "Chained delta failed (${chainRes.exceptionOrNull()?.message}) — falling back to full APK"
                )
                onStatus("Chained patch failed, downloading full APK...")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DiagnosticsLog.record(
                    "Update",
                    "Chained delta error (${e.message}) — falling back to full APK"
                )
                onStatus("Chained patch failed, downloading full APK...")
            } finally {
                runCatching { chainWorkDir.deleteRecursively() }
            }
        }

        val fullUrl = release.apkDownloadUrl
            ?: return Result.failure(IllegalStateException("No APK download URL available."))
        val fullFileName = release.apkFileName ?: "aether-android-arm64-v${release.versionName}.apk"
        val fullExpectedSize = delta?.fullSize ?: -1L
        if (fullExpectedSize > 0L && !hasEnoughCacheSpace(cacheDir, fullExpectedSize + SPLIT_CACHE_HEADROOM_BYTES)) {
            DiagnosticsLog.record("Update", "Full APK skipped (full_apk_low_space)")
            return Result.failure(IllegalStateException("Insufficient storage space to download update."))
        }
        val fullPartName = partFileNameFor(
            fileName = fullFileName,
            targetVersionCode = targetVersionCode,
            isPatch = false
        )
        onStatus("Downloading full APK...")
        val fullResult = downloadApk(
            downloadUrl = fullUrl,
            fileName = fullFileName,
            cacheDir = cacheDir,
            partFileNameOverride = fullPartName,
            expectedTotalBytes = fullExpectedSize,
            expectedSha256 = delta?.targetApkSha256,
            preservePartialOnCancel = true,
            onProgress = onProgress
        )
        return fullResult.fold(
            onSuccess = { apkFile ->
                val expectedSha = delta?.targetApkSha256
                if (!expectedSha.isNullOrBlank()) {
                    onStatus("Verifying SHA-256...")
                    val actualSha = withContext(Dispatchers.IO) { BsPatch.sha256Hex(apkFile) }
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        runCatching { apkFile.delete() }
                        cancelPartialDownload(
                            fileName = fullFileName,
                            cacheDir = cacheDir,
                            targetVersionCode = targetVersionCode,
                            isPatch = false
                        )
                        return Result.failure(
                            IllegalStateException(
                                "Full APK SHA-256 mismatch (expected $expectedSha, got $actualSha)"
                            )
                        )
                    }
                }
                onStatus("Ready to install")
                Result.success(apkFile)
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun downloadApk(
        downloadUrl: String,
        fileName: String,
        cacheDir: File,
        partFileNameOverride: String? = null,
        expectedTotalBytes: Long = -1L,
        expectedSha256: String? = null,
        preservePartialOnCancel: Boolean = false,
        protectedFileNames: Set<String> = emptySet(),
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, partFileNameOverride ?: "$safeName.part")
        cleanupUpdatesDir(
            updatesDir,
            keepPartFileName = partFile.name,
            protectedFileNames = protectedFileNames
        )

        var completed = false
        var cancelled = false
        val maxAttempts = 2
        var lastError: Exception? = null
        try {
            for (attempt in 1..maxAttempts) {
                coroutineContext.ensureActive()
                val hadExistingPart = partFile.isFile && partFile.length() > 0L
                val hasSingleStreamPart = hadExistingPart && !chunksFileFor(partFile).exists()
                val skipProbe = hasSingleStreamPart || (expectedTotalBytes in 1L until PARALLEL_MIN_BYTES)
                val probe = if (skipProbe) {
                    null
                } else {
                    runCatching { probeDownloadTarget(downloadUrl, expectedTotalBytes) }.getOrNull()
                }
                coroutineContext.ensureActive()

                try {
                    if (probe != null && probe.acceptRanges && probe.totalBytes >= PARALLEL_MIN_BYTES) {
                        downloadParallelChunks(
                            resolvedUrl = probe.resolvedUrl,
                            totalBytes = probe.totalBytes,
                            partFile = partFile,
                            targetFile = targetFile,
                            preservePartialOnCancel = preservePartialOnCancel,
                            expectedSha256 = expectedSha256,
                            etag = probe.etag,
                            lastModified = probe.lastModified,
                            onProgress = onProgress
                        )
                    } else {
                        downloadSingleStream(
                            downloadUrl = probe?.resolvedUrl ?: downloadUrl,
                            partFile = partFile,
                            targetFile = targetFile,
                            expectedTotalBytes = probe?.totalBytes?.takeIf { it > 0L } ?: expectedTotalBytes,
                            onProgress = onProgress
                        )
                    }
                    val normExpSha = normalizeSha256(expectedSha256)
                    if (normExpSha != null) {
                        val actualSha = BsPatch.sha256Hex(targetFile)
                        if (actualSha != normExpSha) {
                            runCatching { targetFile.delete() }
                            throw StalePartialException("SHA-256 mismatch (expected $normExpSha, got $actualSha)")
                        }
                    }
                    completed = true
                    return@withContext Result.success(targetFile)
                } catch (e: CancellationException) {
                    cancelled = true
                    throw e
                } catch (e: StalePartialException) {
                    lastError = e
                    runCatching { chunksFileFor(partFile).delete() }
                    runCatching { partFile.delete() }
                    runCatching { targetFile.delete() }
                    if (attempt < maxAttempts && hadExistingPart) {
                        DiagnosticsLog.record("Update", "Stale partial rejected; retrying asset once cleanly")
                        continue
                    }
                    return@withContext Result.failure(e)
                } catch (e: Exception) {
                    lastError = e
                    return@withContext Result.failure(e)
                }
            }
            Result.failure(lastError ?: IllegalStateException("Download failed"))
        } finally {
            if (!completed) {
                val keepName = if ((!cancelled || preservePartialOnCancel) && partFile.exists() && partFile.length() > 0L) {
                    partFile.name
                } else {
                    null
                }
                cleanupUpdatesDir(
                    updatesDir,
                    keepPartFileName = keepName,
                    protectedFileNames = protectedFileNames
                )
            }
        }
    }

    private class StalePartialException(message: String) : IllegalStateException(message)

    private fun openRedirectFollowedProbe(
        initialUrl: String,
        method: String,
        rangeHeader: String? = null
    ): Pair<String, HttpURLConnection> {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "AetherVpnAndroid")
                if (rangeHeader != null) {
                    setRequestProperty("Range", rangeHeader)
                }
            }
            activeDownloadConnections.add(conn)
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                activeDownloadConnections.remove(conn)
                runCatching { conn.disconnect() }
                throw e
            }
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                activeDownloadConnections.remove(conn)
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect without Location header (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                continue
            }
            return currentUrl to conn
        }
        throw IllegalStateException("Too many redirects while probing update URL")
    }

    private fun probeDownloadTarget(initialUrl: String, expectedTotalBytes: Long): ProbeResult {
        var headPair: Pair<String, HttpURLConnection>? = null
        try {
            headPair = openRedirectFollowedProbe(initialUrl, "HEAD")
            val (resolvedUrl, conn) = headPair
            val code = conn.responseCode
            if (code in 200..299) {
                val len = conn.contentLengthLong.takeIf { it > 0L } ?: expectedTotalBytes
                val ranges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                val etag = conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotEmpty() }
                val lastModified = conn.getHeaderField("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() }
                if (len < 0L) {
                    conn.disconnect()
                    headPair = null
                    return probeWithRangeGet(resolvedUrl, expectedTotalBytes)
                }
                return ProbeResult(resolvedUrl, len, ranges, etag = etag, lastModified = lastModified)
            }
        } finally {
            headPair?.second?.let {
                activeDownloadConnections.remove(it)
                it.disconnect()
            }
        }
        return probeWithRangeGet(initialUrl, expectedTotalBytes)
    }

    private fun probeWithRangeGet(initialUrl: String, expectedTotalBytes: Long): ProbeResult {
        val (resolvedUrl, conn) = openRedirectFollowedProbe(initialUrl, "GET", rangeHeader = "bytes=0-0")
        return try {
            val code = conn.responseCode
            val etag = conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotEmpty() }
            val lastModified = conn.getHeaderField("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() }
            when (code) {
                HttpURLConnection.HTTP_PARTIAL -> {
                    val total = parseTotalBytesFromContentRange(conn.getHeaderField("Content-Range"))
                        ?: expectedTotalBytes
                    ProbeResult(resolvedUrl, total, acceptRanges = true, etag = etag, lastModified = lastModified)
                }
                in 200..299 -> {
                    val len = conn.contentLengthLong.takeIf { it > 0L } ?: expectedTotalBytes
                    val ranges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                    ProbeResult(resolvedUrl, len, ranges, etag = etag, lastModified = lastModified)
                }
                else -> ProbeResult(resolvedUrl, expectedTotalBytes, acceptRanges = false, etag = etag, lastModified = lastModified)
            }
        } finally {
            activeDownloadConnections.remove(conn)
            conn.disconnect()
        }
    }

    private suspend fun downloadParallelChunks(
        resolvedUrl: String,
        totalBytes: Long,
        partFile: File,
        targetFile: File,
        preservePartialOnCancel: Boolean,
        expectedSha256: String? = null,
        etag: String? = null,
        lastModified: String? = null,
        onProgress: (DownloadProgress) -> Unit
    ) {
        val chunksFile = chunksFileFor(partFile)
        val chunks = loadChunkStates(
            chunksFile = chunksFile,
            partFile = partFile,
            expectedTotalBytes = totalBytes,
            expectedSha256 = expectedSha256,
            expectedEtag = etag,
            expectedLastModified = lastModified
        ) ?: run {
            // If an unchunked or stale .part file existed, replace it cleanly.
            runCatching { chunksFile.delete() }
            RandomAccessFile(partFile, "rw").use { raf ->
                raf.setLength(totalBytes)
            }
            buildInitialChunks(totalBytes, PARALLEL_CHUNK_COUNT)
        }

        val downloadedPerChunk = AtomicLongArray(PARALLEL_CHUNK_COUNT)
        val totalDownloaded = AtomicLong(0L)
        for (c in chunks) {
            downloadedPerChunk.set(c.index, c.downloaded)
            totalDownloaded.addAndGet(c.downloaded)
        }

        val metaLock = Any()
        val progressLock = Any()
        var lastReportedPct = -1
        var lastReportedBytes = totalDownloaded.get()
        var lastMetaSaveBytes = totalDownloaded.get()
        var lastMetaSaveNs = System.nanoTime()
        var lastSpeedSampleNs = System.nanoTime()
        var lastSpeedSampleBytes = totalDownloaded.get()
        var currentSpeedBps = 0L

        if (totalDownloaded.get() > 0L) {
            val initPct = ((totalDownloaded.get() * 100L) / totalBytes).toInt().coerceIn(0, 100)
            lastReportedPct = initPct
            onProgress(DownloadProgress(totalDownloaded.get(), totalBytes, initPct, 0L))
        } else {
            synchronized(metaLock) {
                saveChunkStates(chunksFile, totalBytes, resolvedUrl, chunks, downloadedPerChunk, expectedSha256, etag, lastModified)
            }
        }

        val activeConnections = Collections.synchronizedSet(mutableSetOf<HttpURLConnection>())
        var completed = false
        var cancelled = false

        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                abortActiveDownloads()
            }
        }

        try {
            FileChannel.open(
                partFile.toPath(),
                StandardOpenOption.READ,
                StandardOpenOption.WRITE
            ).use { channel ->
                coroutineScope {
                    val workers = chunks.map { chunk ->
                        async(Dispatchers.IO) {
                            if (chunk.isComplete) return@async
                            val startOffset = chunk.start + downloadedPerChunk.get(chunk.index)
                            if (startOffset > chunk.end) return@async

                            var conn: HttpURLConnection? = null
                            try {
                                conn = (URL(resolvedUrl).openConnection() as HttpURLConnection).apply {
                                    requestMethod = "GET"
                                    instanceFollowRedirects = true
                                    connectTimeout = CONNECT_TIMEOUT_MS
                                    readTimeout = 30_000
                                    setRequestProperty("User-Agent", "AetherVpnAndroid")
                                    setRequestProperty("Range", "bytes=$startOffset-${chunk.end}")
                                }
                                activeConnections.add(conn)
                                activeDownloadConnections.add(conn)

                                coroutineContext.ensureActive()
                                val code = conn.responseCode
                                val validSingleChunk200 = code in 200..299 &&
                                    startOffset == 0L &&
                                    chunk.end == totalBytes - 1L
                                if (code != HttpURLConnection.HTTP_PARTIAL && !validSingleChunk200) {
                                    throw IllegalStateException("Chunk ${chunk.index} failed (HTTP $code)")
                                }

                                val buffer = ByteArray(CHUNK_BUFFER_SIZE)
                                var chunkPos = startOffset
                                val rawStream = conn.inputStream
                                activeDownloadStreams.add(rawStream)
                                try {
                                    rawStream.use { input ->
                                    while (chunkPos <= chunk.end) {
                                        coroutineContext.ensureActive()
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        coroutineContext.ensureActive()

                                        val remaining = (chunk.end - chunkPos + 1L)
                                        val toWrite = minOf(read.toLong(), remaining).toInt()
                                        val byteBuf = ByteBuffer.wrap(buffer, 0, toWrite)
                                        var writePos = chunkPos
                                        while (byteBuf.hasRemaining()) {
                                            writePos += channel.write(byteBuf, writePos)
                                        }
                                        chunkPos += toWrite

                                        downloadedPerChunk.addAndGet(chunk.index, toWrite.toLong())
                                        val newTotal = totalDownloaded.addAndGet(toWrite.toLong())

                                        val nowNs = System.nanoTime()
                                        var progressToEmit: DownloadProgress? = null
                                        var shouldSaveMeta = false
                                        synchronized(progressLock) {
                                            val speedElapsedNs = nowNs - lastSpeedSampleNs
                                            if (speedElapsedNs >= 400_000_000L) {
                                                val deltaBytes = (newTotal - lastSpeedSampleBytes).coerceAtLeast(0L)
                                                currentSpeedBps = (deltaBytes * 1_000_000_000L) / speedElapsedNs
                                                lastSpeedSampleNs = nowNs
                                                lastSpeedSampleBytes = newTotal
                                            }
                                            val pct = ((newTotal * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                            if (pct != lastReportedPct || newTotal - lastReportedBytes >= 131_072L) {
                                                lastReportedPct = pct
                                                lastReportedBytes = newTotal
                                                progressToEmit = DownloadProgress(
                                                    downloadedBytes = newTotal,
                                                    totalBytes = totalBytes,
                                                    percent = pct,
                                                    speedBytesPerSec = currentSpeedBps
                                                )
                                            }
                                            if (newTotal - lastMetaSaveBytes >= 262_144L || nowNs - lastMetaSaveNs >= 500_000_000L) {
                                                lastMetaSaveBytes = newTotal
                                                lastMetaSaveNs = nowNs
                                                shouldSaveMeta = true
                                            }
                                        }
                                        if (shouldSaveMeta) {
                                            synchronized(metaLock) {
                                                saveChunkStates(chunksFile, totalBytes, resolvedUrl, chunks, downloadedPerChunk, expectedSha256, etag, lastModified)
                                            }
                                        }
                                        progressToEmit?.let { onProgress(it) }
                                    }
                                    }
                                } finally {
                                    activeDownloadStreams.remove(rawStream)
                                }
                                if (chunkPos <= chunk.end) {
                                    throw IllegalStateException(
                                        "Chunk ${chunk.index} ended early at $chunkPos/${chunk.end}"
                                    )
                                }
                            } finally {
                                if (conn != null) {
                                    activeConnections.remove(conn)
                                    activeDownloadConnections.remove(conn)
                                    runCatching { conn.disconnect() }
                                }
                            }
                        }
                    }
                    workers.awaitAll()
                }
                channel.force(false)
            }

            coroutineContext.ensureActive()
            val finalTotal = totalDownloaded.get()
            if (finalTotal != totalBytes) {
                throw IllegalStateException("Incomplete parallel download: $finalTotal/$totalBytes bytes")
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            runCatching { chunksFile.delete() }
            completed = true
            onProgress(DownloadProgress(totalBytes, totalBytes, 100, currentSpeedBps))
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        } finally {
            cancelHandle?.dispose()
            activeConnections.toList().forEach { runCatching { it.disconnect() } }
            if (!completed && (!cancelled || preservePartialOnCancel)) {
                synchronized(metaLock) {
                    saveChunkStates(chunksFile, totalBytes, resolvedUrl, chunks, downloadedPerChunk, expectedSha256, etag, lastModified)
                }
            }
        }
    }

    private suspend fun downloadSingleStream(
        downloadUrl: String,
        partFile: File,
        targetFile: File,
        expectedTotalBytes: Long,
        onProgress: (DownloadProgress) -> Unit
    ) {
        // If a stale .chunks.json exists for a single-stream fallback, remove it
        val chunksFile = chunksFileFor(partFile)
        if (chunksFile.exists()) {
            runCatching { chunksFile.delete() }
        }

        val existingMetaBytes = if (partFile.exists() && partFile.isFile) partFile.length() else 0L
        val existingBytes = if (expectedTotalBytes > 0L && existingMetaBytes > expectedTotalBytes) {
            // Oversized partial: restart this file safely from zero.
            runCatching { partFile.delete() }
            0L
        } else {
            existingMetaBytes
        }
        var conn: HttpURLConnection? = null
        var cancelHandle: kotlinx.coroutines.DisposableHandle? = null
        try {
            conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = 30_000
                setRequestProperty("User-Agent", "AetherVpnAndroid")
                if (existingBytes > 0L) {
                    setRequestProperty("Range", "bytes=$existingBytes-")
                }
            }
            activeDownloadConnections.add(conn)

            cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
                if (cause != null) {
                    abortActiveDownloads()
                }
            }

            coroutineContext.ensureActive()
            val code = conn.responseCode
            val isPartial = code == HttpURLConnection.HTTP_PARTIAL
            if (!isPartial && code !in 200..299) {
                throw IllegalStateException("Download failed (HTTP $code)")
            }

            val contentRange = if (isPartial) {
                parseContentRangeHeader(conn.getHeaderField("Content-Range"))
            } else {
                null
            }
            if (isPartial && existingBytes > 0L) {
                val rangeValid = contentRange != null &&
                    contentRange.start == existingBytes &&
                    (expectedTotalBytes <= 0L || contentRange.total <= 0L || contentRange.total == expectedTotalBytes)
                if (!rangeValid) {
                    throw StalePartialException("Invalid Content-Range on resume: ${conn.getHeaderField("Content-Range")}")
                }
            }

            val appendMode = isPartial && existingBytes > 0L
            val contentLength = conn.contentLengthLong
            val totalBytes = expectedTotalBytes.takeIf { it > 0L } ?: if (appendMode) {
                contentRange?.total?.takeIf { it > 0L }
                    ?: if (contentLength > 0L) existingBytes + contentLength else -1L
            } else {
                contentLength
            }
            var downloadedBytes = if (appendMode) existingBytes else 0L
            var lastReportedPct = -1
            var lastReportedBytes = downloadedBytes
            var lastSpeedSampleNs = System.nanoTime()
            var lastSpeedSampleBytes = downloadedBytes
            var currentSpeedBps = 0L

            if (appendMode && totalBytes > 0L) {
                val initPct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                lastReportedPct = initPct
                onProgress(DownloadProgress(downloadedBytes, totalBytes, initPct, 0L))
            }

            val rawStream = conn.inputStream
            activeDownloadStreams.add(rawStream)
            try {
                rawStream.use { input ->
                    FileOutputStream(partFile, appendMode).use { output ->
                        val buffer = ByteArray(CHUNK_BUFFER_SIZE)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            coroutineContext.ensureActive()
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            val nowNs = System.nanoTime()
                            val speedElapsedNs = nowNs - lastSpeedSampleNs
                            if (speedElapsedNs >= 400_000_000L) {
                                val deltaBytes = (downloadedBytes - lastSpeedSampleBytes).coerceAtLeast(0L)
                                currentSpeedBps = (deltaBytes * 1_000_000_000L) / speedElapsedNs
                                lastSpeedSampleNs = nowNs
                                lastSpeedSampleBytes = downloadedBytes
                            }
                            val pct = if (totalBytes > 0L) {
                                ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (pct != lastReportedPct || downloadedBytes - lastReportedBytes >= 131_072L) {
                                lastReportedPct = pct
                                lastReportedBytes = downloadedBytes
                                onProgress(DownloadProgress(downloadedBytes, totalBytes, pct, currentSpeedBps))
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                activeDownloadStreams.remove(rawStream)
            }
            coroutineContext.ensureActive()
            if (totalBytes > 0L && downloadedBytes != totalBytes) {
                throw StalePartialException("Incomplete download: $downloadedBytes/$totalBytes bytes")
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            onProgress(DownloadProgress(downloadedBytes, totalBytes.coerceAtLeast(downloadedBytes), 100, currentSpeedBps))
        } finally {
            cancelHandle?.dispose()
            if (conn != null) {
                activeDownloadConnections.remove(conn)
                runCatching { conn.disconnect() }
            }
        }
    }

    internal fun parseTotalBytesFromContentRange(header: String?): Long? =
        parseContentRangeHeader(header)?.total?.takeIf { it > 0L }

    const val ACTION_INSTALL_STATUS = "io.aethervpn.android.ACTION_INSTALL_STATUS"
    private const val INSTALL_SESSION_REQUEST_CODE = 4201

    class PreInstallVerificationException(
        val reasonCode: String,
        message: String
    ) : IllegalStateException(message)

    internal enum class SignerCheckOutcome {
        MATCH,
        ROTATION_MATCH,
        ARCHIVE_UNAVAILABLE,
        INSTALLED_UNAVAILABLE,
        MISMATCH
    }

    internal data class SignerVerificationResult(
        val outcome: SignerCheckOutcome,
        val archiveSignerCount: Int,
        val installedSignerCount: Int,
        val reasonCode: String
    )

    internal fun sha256DigestHex(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    internal fun extractSignerDigestsWithFallback(
        apkContentsSigners: List<ByteArray>?,
        signingCertificateHistory: List<ByteArray>?,
        legacySignatures: List<ByteArray>?
    ): Set<String> {
        val primary = apkContentsSigners
            ?.filter { it.isNotEmpty() }
            ?.map { sha256DigestHex(it) }
            ?.toSet()
            .orEmpty()
        if (primary.isNotEmpty()) return primary

        val history = signingCertificateHistory
            ?.filter { it.isNotEmpty() }
            ?.map { sha256DigestHex(it) }
            ?.toSet()
            .orEmpty()
        if (history.isNotEmpty()) return history

        return legacySignatures
            ?.filter { it.isNotEmpty() }
            ?.map { sha256DigestHex(it) }
            ?.toSet()
            .orEmpty()
    }

    internal fun compareSignerDigests(
        archiveSigners: Set<String>,
        installedSigners: Set<String>,
        archiveHistory: Set<String> = emptySet(),
        installedHistory: Set<String> = emptySet()
    ): SignerVerificationResult {
        val archiveCount = archiveSigners.size
        val installedCount = installedSigners.size
        if (archiveSigners.isEmpty()) {
            return SignerVerificationResult(
                outcome = SignerCheckOutcome.ARCHIVE_UNAVAILABLE,
                archiveSignerCount = 0,
                installedSignerCount = installedCount,
                reasonCode = "archive_signers_unavailable"
            )
        }
        if (installedSigners.isEmpty()) {
            return SignerVerificationResult(
                outcome = SignerCheckOutcome.INSTALLED_UNAVAILABLE,
                archiveSignerCount = archiveCount,
                installedSignerCount = 0,
                reasonCode = "installed_signers_unavailable"
            )
        }
        if (archiveSigners == installedSigners) {
            return SignerVerificationResult(
                outcome = SignerCheckOutcome.MATCH,
                archiveSignerCount = archiveCount,
                installedSignerCount = installedCount,
                reasonCode = "apk_signer_match"
            )
        }
        val archiveAll = archiveSigners + archiveHistory
        val installedAll = installedSigners + installedHistory
        if (archiveAll.intersect(installedAll).isNotEmpty()) {
            return SignerVerificationResult(
                outcome = SignerCheckOutcome.ROTATION_MATCH,
                archiveSignerCount = archiveCount,
                installedSignerCount = installedCount,
                reasonCode = "apk_signer_rotation_match"
            )
        }
        return SignerVerificationResult(
            outcome = SignerCheckOutcome.MISMATCH,
            archiveSignerCount = archiveCount,
            installedSignerCount = installedCount,
            reasonCode = "apk_signer_mismatch"
        )
    }

    /**
     * Verifies an APK artifact before launching [PackageInstaller]:
     * - file exists, non-empty, and matches [expectedSize] / [expectedSha256] when supplied;
     * - archive package name matches installed app;
     * - archive versionCode is strictly greater than installed versionCode;
     * - signing certificate SHA-256 digest set matches installed app (or intersects rotation history).
     *   If archive signers are unavailable after all fallbacks while size, target SHA, package,
     *   and version checks pass, logs `archive_signers_unavailable` and proceeds to PackageInstaller.
     */
    @Suppress("DEPRECATION")
    fun verifyApkBeforeInstall(
        context: Context,
        apkFile: File,
        expectedSize: Long = -1L,
        expectedSha256: String? = null
    ): Result<Unit> = runCatching {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            throw PreInstallVerificationException("apk_missing", "apk_missing")
        }
        if (expectedSize > 0L && apkFile.length() != expectedSize) {
            throw PreInstallVerificationException(
                "apk_size_mismatch",
                "apk_size_mismatch (expected=$expectedSize, got=${apkFile.length()})"
            )
        }
        val normExpSha = normalizeSha256(expectedSha256)
        if (normExpSha != null) {
            val actualSha = BsPatch.sha256Hex(apkFile)
            if (actualSha != normExpSha) {
                throw PreInstallVerificationException("apk_sha256_mismatch", "apk_sha256_mismatch")
            }
        }

        val pm = context.packageManager
        val sigFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES or
                android.content.pm.PackageManager.GET_SIGNATURES
        } else {
            android.content.pm.PackageManager.GET_SIGNATURES
        }
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, sigFlags)
            ?: throw PreInstallVerificationException("apk_archive_invalid", "apk_archive_invalid")
        val installedInfo = pm.getPackageInfo(context.packageName, sigFlags)

        if (archiveInfo.packageName != context.packageName) {
            throw PreInstallVerificationException(
                "apk_package_mismatch",
                "apk_package_mismatch (${archiveInfo.packageName} != ${context.packageName})"
            )
        }
        val archiveVc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            archiveInfo.versionCode.toLong()
        }
        val installedVc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installedInfo.longVersionCode
        } else {
            installedInfo.versionCode.toLong()
        }
        if (archiveVc <= installedVc) {
            throw PreInstallVerificationException(
                "apk_version_not_newer",
                "apk_version_not_newer (archive=$archiveVc, installed=$installedVc)"
            )
        }

        val archiveContents = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.signingInfo?.apkContentsSigners?.map { it.toByteArray() }
        } else {
            null
        }
        val archiveHistoryRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.signingInfo?.signingCertificateHistory?.map { it.toByteArray() }
        } else {
            null
        }
        val archiveLegacy = archiveInfo.signatures?.map { it.toByteArray() }

        val installedContents = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installedInfo.signingInfo?.apkContentsSigners?.map { it.toByteArray() }
        } else {
            null
        }
        val installedHistoryRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installedInfo.signingInfo?.signingCertificateHistory?.map { it.toByteArray() }
        } else {
            null
        }
        val installedLegacy = installedInfo.signatures?.map { it.toByteArray() }

        val archiveSigs = extractSignerDigestsWithFallback(archiveContents, archiveHistoryRaw, archiveLegacy)
        val installedSigs = extractSignerDigestsWithFallback(installedContents, installedHistoryRaw, installedLegacy)
        val archiveHistoryDigests = archiveHistoryRaw
            ?.filter { it.isNotEmpty() }
            ?.map { sha256DigestHex(it) }
            ?.toSet()
            .orEmpty()
        val installedHistoryDigests = installedHistoryRaw
            ?.filter { it.isNotEmpty() }
            ?.map { sha256DigestHex(it) }
            ?.toSet()
            .orEmpty()

        val signerResult = compareSignerDigests(
            archiveSigners = archiveSigs,
            installedSigners = installedSigs,
            archiveHistory = archiveHistoryDigests,
            installedHistory = installedHistoryDigests
        )
        when (signerResult.outcome) {
            SignerCheckOutcome.MATCH -> Unit
            SignerCheckOutcome.ROTATION_MATCH -> {
                DiagnosticsLog.record(
                    "Updater",
                    "Pre-install signer check: ${signerResult.reasonCode} " +
                        "(archive=${signerResult.archiveSignerCount}, installed=${signerResult.installedSignerCount})"
                )
            }
            SignerCheckOutcome.ARCHIVE_UNAVAILABLE -> {
                DiagnosticsLog.record(
                    "Updater",
                    "Pre-install signer check: ${signerResult.reasonCode} " +
                        "(archive=${signerResult.archiveSignerCount}, installed=${signerResult.installedSignerCount}); " +
                        "proceeding to PackageInstaller"
                )
            }
            SignerCheckOutcome.INSTALLED_UNAVAILABLE,
            SignerCheckOutcome.MISMATCH -> {
                throw PreInstallVerificationException(
                    signerResult.reasonCode,
                    "${signerResult.reasonCode} " +
                        "(archive=${signerResult.archiveSignerCount}, installed=${signerResult.installedSignerCount})"
                )
            }
        }
    }

    /**
     * Streams a verified APK file into an Android [PackageInstaller.Session] and commits it
     * with a status [PendingIntent] targeting [UpdateInstallReceiver], so the user only sees
     * the single mandatory system confirmation prompt.
     */
    suspend fun installApkWithPackageInstaller(
        context: Context,
        apkFile: File,
        expectedSize: Long = -1L,
        expectedSha256: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val verifyRes = verifyApkBeforeInstall(context, apkFile, expectedSize, expectedSha256)
        if (verifyRes.isFailure) {
            val err = verifyRes.exceptionOrNull() ?: IllegalStateException("Pre-install verification failed")
            DiagnosticsLog.record("Updater", "Pre-install verification rejected APK: ${err.message}")
            runCatching { apkFile.delete() }
            return@withContext Result.failure(err)
        }

        val packageInstaller = context.packageManager.packageInstaller
        var session: PackageInstaller.Session? = null
        try {
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
            }
            val sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            val apkBytes = apkFile.length()
            session.openWrite("aether-update.apk", 0L, apkBytes).use { out ->
                FileInputStream(apkFile).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
                session.fsync(out)
            }

            val statusIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                action = ACTION_INSTALL_STATUS
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val statusPendingIntent = PendingIntent.getBroadcast(
                context,
                INSTALL_SESSION_REQUEST_CODE,
                statusIntent,
                pendingFlags
            )

            session.commit(statusPendingIntent.intentSender)
            session.close()
            session = null
            Result.success(Unit)
        } catch (e: CancellationException) {
            runCatching { session?.abandon() }
            runCatching { session?.close() }
            throw e
        } catch (e: Exception) {
            runCatching { session?.abandon() }
            runCatching { session?.close() }
            Result.failure(e)
        }
    }
}

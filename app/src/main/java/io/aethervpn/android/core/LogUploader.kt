package io.aethervpn.android.core

import android.content.Context
import android.util.Base64
import io.aethervpn.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class LogUploadResult(
    val summaryUrl: String,
    val fullLogUrl: String,
    val issueUrl: String? = null,
    val folderPath: String,
    val issueWarning: String? = null
)

data class LogUploadStatus(
    val success: Boolean,
    val scope: String,
    val timestampMs: Long,
    val formattedTime: String,
    val url: String? = null,
    val shortError: String? = null
) {
    fun formatBadgeText(): String = if (success) {
        "✓ Sent $scope • $formattedTime"
    } else {
        val reason = shortError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        "✗ Failed $scope • $formattedTime$reason"
    }
}

/**
 * Uploads full structured session diagnostic bundles (`summary.md` + `full.log`)
 * directly to a dedicated orphan branch (`diag-logs`) via the GitHub Contents API,
 * keeping `main` clean and ensuring log uploads never trigger Android CI.
 *
 * Security: Never hardcodes tokens in source or git history. Reads a fine-grained
 * token (`contents:write` + optional `issues:write`) from private SharedPreferences
 * or optional debug-only `BuildConfig.DIAG_LOG_GITHUB_TOKEN` (default `""`).
 */
object LogUploader {
    const val REPO_OWNER = "vahidrasouli"
    const val REPO_NAME = "aether-android-vpn"
    const val DIAG_BRANCH = "diag-logs"

    private const val PREFS_NAME = "diag_log_prefs"
    private const val KEY_GITHUB_TOKEN = "github_token"
    private const val KEY_LAST_STATUS_OK = "last_status_ok"
    private const val KEY_LAST_STATUS_SCOPE = "last_status_scope"
    private const val KEY_LAST_STATUS_TS = "last_status_ts"
    private const val KEY_LAST_STATUS_TIME = "last_status_time"
    private const val KEY_LAST_STATUS_URL = "last_status_url"
    private const val KEY_LAST_STATUS_ERR = "last_status_err"
    private const val API_BASE = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000

    fun formatLocalTime(nowMs: Long): String {
        return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMs))
    }

    fun formatShortFailureReason(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return "Unknown error"
        val httpMatch = Regex("HTTP\\s+(\\d{3})").find(text)
        if (httpMatch != null) {
            val code = httpMatch.groupValues[1]
            return when (code) {
                "401" -> "401 Unauthorized"
                "403" -> "403 Forbidden"
                "404" -> "404 Not Found"
                "422" -> "422 Unprocessable"
                "429" -> "429 Rate Limited"
                else -> "HTTP $code"
            }
        }
        val lower = text.lowercase(Locale.US)
        return when {
            lower.contains("timeout") || lower.contains("timed out") -> "Timeout"
            lower.contains("unknownhost") || lower.contains("unable to resolve") -> "DNS Error"
            lower.contains("token is missing") -> "No Token"
            else -> text.take(28)
        }
    }

    fun saveLastStatus(context: Context, status: LogUploadStatus) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_LAST_STATUS_OK, status.success)
            .putString(KEY_LAST_STATUS_SCOPE, status.scope)
            .putLong(KEY_LAST_STATUS_TS, status.timestampMs)
            .putString(KEY_LAST_STATUS_TIME, status.formattedTime)
            .putString(KEY_LAST_STATUS_URL, status.url.orEmpty())
            .putString(KEY_LAST_STATUS_ERR, status.shortError.orEmpty())
            .apply()
    }

    fun getLastStatus(context: Context): LogUploadStatus? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_LAST_STATUS_TS)) return null
        val ts = prefs.getLong(KEY_LAST_STATUS_TS, 0L)
        if (ts <= 0L) return null
        return LogUploadStatus(
            success = prefs.getBoolean(KEY_LAST_STATUS_OK, false),
            scope = prefs.getString(KEY_LAST_STATUS_SCOPE, "ALL").orEmpty().ifBlank { "ALL" },
            timestampMs = ts,
            formattedTime = prefs.getString(KEY_LAST_STATUS_TIME, "").orEmpty().ifBlank { formatLocalTime(ts) },
            url = prefs.getString(KEY_LAST_STATUS_URL, "").orEmpty().takeIf { it.isNotBlank() },
            shortError = prefs.getString(KEY_LAST_STATUS_ERR, "").orEmpty().takeIf { it.isNotBlank() }
        )
    }

    fun clearLastStatus(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_LAST_STATUS_OK)
            .remove(KEY_LAST_STATUS_SCOPE)
            .remove(KEY_LAST_STATUS_TS)
            .remove(KEY_LAST_STATUS_TIME)
            .remove(KEY_LAST_STATUS_URL)
            .remove(KEY_LAST_STATUS_ERR)
            .apply()
    }

    fun getToken(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()
        if (saved.isNotEmpty()) return saved
        return BuildConfig.DIAG_LOG_GITHUB_TOKEN.trim()
    }

    fun saveToken(context: Context, token: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).apply()
    }

    fun hasToken(context: Context): Boolean = getToken(context).isNotEmpty()

    suspend fun upload(
        token: String,
        meta: DiagnosticSessionMetadata,
        bundle: DiagnosticBundle,
        nowMs: Long = System.currentTimeMillis()
    ): Result<LogUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = token.trim()
            require(cleanToken.isNotEmpty()) { "GitHub token is missing. Configure a fine-grained token (contents:write)." }

            ensureOrphanBranchExists(cleanToken)

            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val stampFormat = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val day = dateFormat.format(Date(nowMs))
            val stamp = stampFormat.format(Date(nowMs))
            val buildSlug = meta.buildTag.replace(Regex("[^A-Za-z0-9._-]"), "-")
            val coreSlug = meta.shortCoreSlug()
            val netSlug = meta.shortNetSlug()
            val dpiSlug = meta.shortDpiSlug()
            val folderPath = "logs/$day/${buildSlug}_${coreSlug}_${netSlug}_${dpiSlug}_$stamp"
            val summaryPath = "$folderPath/summary.md"
            val fullLogPath = "$folderPath/full.log"

            val summaryUrl = putFile(
                token = cleanToken,
                path = summaryPath,
                content = bundle.summaryMarkdown,
                commitMessage = "diag-log: add summary ($buildSlug/$coreSlug/$netSlug/$dpiSlug/$stamp)"
            )
            val fullLogUrl = putFile(
                token = cleanToken,
                path = fullLogPath,
                content = bundle.fullLog,
                commitMessage = "diag-log: add full log ($buildSlug/$coreSlug/$netSlug/$dpiSlug/$stamp)"
            )

            // Best-effort INDEX.md prepend.
            runCatching {
                prependIndexRow(
                    token = cleanToken,
                    dateTime = stamp,
                    build = buildSlug,
                    core = coreSlug,
                    net = netSlug,
                    outcome = "${bundle.errorCount} err / ${bundle.shortSummary}",
                    folderPath = folderPath
                )
            }

            // Optional lightweight GitHub Issue (never fails the upload if issues:write isn't granted).
            var issueUrl: String? = null
            var issueWarning: String? = null
            runCatching {
                issueUrl = createIssue(
                    token = cleanToken,
                    title = "[$buildSlug][$coreSlug][$netSlug][$stamp] ${bundle.shortSummary}",
                    labels = listOf("diag-log", "core:$coreSlug", "build:$buildSlug", "net:$netSlug"),
                    body = buildString {
                        appendLine(bundle.summaryMarkdown)
                        appendLine()
                        appendLine("---")
                        appendLine("- **Full log (`diag-logs`)**: $fullLogUrl")
                        appendLine("- **Summary (`diag-logs`)**: $summaryUrl")
                    }
                )
            }.onFailure { err ->
                issueWarning = err.message ?: "Issue creation skipped"
            }

            LogUploadResult(
                summaryUrl = summaryUrl,
                fullLogUrl = fullLogUrl,
                issueUrl = issueUrl,
                folderPath = folderPath,
                issueWarning = issueWarning
            )
        }
    }

    private fun ensureOrphanBranchExists(token: String) {
        val (code, _) = request("GET", "$API_BASE/git/ref/heads/$DIAG_BRANCH", token, null)
        if (code == 200) return
        if (code != 404) {
            throw IllegalStateException("GitHub branch check failed (HTTP $code)")
        }

        // 1. Create initial README blob
        val readme = "# Diagnostic Logs (`$DIAG_BRANCH`)\n\n" +
            "Dedicated orphan branch for full-session diagnostic uploads from the Android app.\n" +
            "Never merged into `main`, never triggers Android CI.\n"
        val (blobCode, blobBody) = request(
            "POST",
            "$API_BASE/git/blobs",
            token,
            JSONObject()
                .put("content", readme)
                .put("encoding", "utf-8")
        )
        if (blobCode !in 200..201) {
            throw IllegalStateException("Failed to create initial blob for $DIAG_BRANCH (HTTP $blobCode)")
        }
        val blobSha = JSONObject(blobBody).getString("sha")

        // 2. Create root tree
        val (treeCode, treeBody) = request(
            "POST",
            "$API_BASE/git/trees",
            token,
            JSONObject().put(
                "tree",
                JSONArray().put(
                    JSONObject()
                        .put("path", "README.md")
                        .put("mode", "100644")
                        .put("type", "blob")
                        .put("sha", blobSha)
                )
            )
        )
        if (treeCode !in 200..201) {
            throw IllegalStateException("Failed to create tree for $DIAG_BRANCH (HTTP $treeCode)")
        }
        val treeSha = JSONObject(treeBody).getString("sha")

        // 3. Create orphan commit (no parents)
        val (commitCode, commitBody) = request(
            "POST",
            "$API_BASE/git/commits",
            token,
            JSONObject()
                .put("message", "chore: initialize orphan $DIAG_BRANCH branch")
                .put("tree", treeSha)
                .put("parents", JSONArray())
        )
        if (commitCode !in 200..201) {
            throw IllegalStateException("Failed to create orphan commit for $DIAG_BRANCH (HTTP $commitCode)")
        }
        val commitSha = JSONObject(commitBody).getString("sha")

        // 4. Create branch ref
        val (refCode, refBody) = request(
            "POST",
            "$API_BASE/git/refs",
            token,
            JSONObject()
                .put("ref", "refs/heads/$DIAG_BRANCH")
                .put("sha", commitSha)
        )
        if (refCode !in 200..201 && refCode != 422) {
            throw IllegalStateException("Failed to create ref refs/heads/$DIAG_BRANCH (HTTP $refCode): ${refBody.take(180)}")
        }
    }

    private fun putFile(
        token: String,
        path: String,
        content: String,
        commitMessage: String,
        existingSha: String? = null
    ): String {
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val payload = JSONObject()
            .put("message", commitMessage)
            .put("content", encoded)
            .put("branch", DIAG_BRANCH)
        if (!existingSha.isNullOrBlank()) {
            payload.put("sha", existingSha)
        }
        val (code, body) = request("PUT", "$API_BASE/contents/$path", token, payload)
        if (code !in 200..201) {
            throw IllegalStateException("Upload failed for $path (HTTP $code): ${extractErrorMessage(body)}")
        }
        return "https://github.com/$REPO_OWNER/$REPO_NAME/blob/$DIAG_BRANCH/$path"
    }

    private fun prependIndexRow(
        token: String,
        dateTime: String,
        build: String,
        core: String,
        net: String,
        outcome: String,
        folderPath: String
    ) {
        val header = "# Diagnostic Logs Index\n\n" +
            "| Date/Time (UTC) | Build | Core | Net | Outcome | Path |\n" +
            "|---|---|---|---|---|---|\n"
        val newRow = "| `$dateTime` | `$build` | `$core` | `$net` | $outcome | [`$folderPath`]($folderPath/summary.md) |\n"

        val (getCode, getBody) = request("GET", "$API_BASE/contents/INDEX.md?ref=$DIAG_BRANCH", token, null)
        var existingSha: String? = null
        val updatedContent = if (getCode == 200) {
            val json = JSONObject(getBody)
            existingSha = json.optString("sha").takeIf { it.isNotBlank() }
            val rawB64 = json.optString("content").replace("\n", "")
            val decoded = String(Base64.decode(rawB64, Base64.DEFAULT), Charsets.UTF_8)
            val marker = "|---|---|---|---|---|---|\n"
            val idx = decoded.indexOf(marker)
            if (idx >= 0) {
                val insertAt = idx + marker.length
                decoded.substring(0, insertAt) + newRow + decoded.substring(insertAt)
            } else {
                header + newRow + "\n" + decoded
            }
        } else {
            header + newRow
        }

        putFile(
            token = token,
            path = "INDEX.md",
            content = updatedContent,
            commitMessage = "diag-log: update INDEX.md ($build/$core/$dateTime)",
            existingSha = existingSha
        )
    }

    private fun createIssue(
        token: String,
        title: String,
        labels: List<String>,
        body: String
    ): String {
        val payload = JSONObject()
            .put("title", title.take(240))
            .put("body", body)
            .put("labels", JSONArray(labels))
        val (code, respBody) = request("POST", "$API_BASE/issues", token, payload)
        if (code !in 200..201) {
            throw IllegalStateException("HTTP $code: ${extractErrorMessage(respBody)}")
        }
        return JSONObject(respBody).getString("html_url")
    }

    private fun request(
        method: String,
        urlStr: String,
        token: String,
        body: JSONObject?
    ): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "aether-android-vpn-diag-uploader")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        return try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun extractErrorMessage(body: String): String {
        return runCatching { JSONObject(body).optString("message") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: body.take(160)
    }
}

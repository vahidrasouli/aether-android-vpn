package io.aethervpn.android.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class LogCore(val label: String) {
    XRAY("XRAY"),
    HEV("HEV"),
    HYBRID("HYBRID"),
    APP("APP")
}

enum class LogCategory(val label: String) {
    SYSTEM("SYSTEM"),
    TUNNEL("TUNNEL"),
    XRAY("XRAY"),
    DPI_EVASION("DPI_EVASION"),
    UPDATER("UPDATER"),
    ERROR("ERROR")
}

data class DiagnosticLogEntry(
    val timestampMs: Long,
    val formattedTime: String,
    val core: LogCore,
    val category: LogCategory,
    val tag: String,
    val message: String,
    val repeatCount: Int = 1,
    val pinned: Boolean = false
) {
    fun formatFullLine(): String {
        val suffix = if (repeatCount > 1) " (x$repeatCount)" else ""
        return "$formattedTime [${core.label}][${category.label}] [$tag] $message$suffix"
    }

    fun formatCompactLine(): String {
        val suffix = if (repeatCount > 1) " (x$repeatCount)" else ""
        return "${formattedTime.take(8)} [$tag] $message$suffix"
    }
}

data class DiagnosticSessionMetadata(
    val buildTag: String,
    val versionName: String,
    val coreName: String,
    val coreVersion: String,
    val tunnelChain: String,
    val outboundProtocol: String,
    val profileLabel: String,
    val androidApi: Int,
    val abi: String,
    val networkType: String,
    val iface: String,
    val mtu: Int,
    val dpiMode: String = "off",
    val dpiMethod: String = "-",
    val dpiSni: String = "-",
    val dpiTtl: String = "-",
    val dpiDrop: String = "-",
    val dpiDnsRedirect: String = "-",
    val dpiForceStrategy: String = "auto"
) {
    fun shortDpiSlug(): String {
        val strat = DpiEvasionTuningParams.normalizeForceStrategy(dpiForceStrategy)
        val modeLower = dpiMode.trim().lowercase(Locale.US)
        return when {
            strat == "shard" -> "force-shard"
            strat == "combo" -> "force-combo"
            strat == "decoy" -> "force-decoy"
            modeLower == "off" || modeLower.isBlank() || modeLower == "-" -> "off"
            else -> "auto"
        }
    }
    fun shortCoreSlug(): String {
        val lower = coreName.lowercase(Locale.US)
        return when {
            lower.contains("hybrid") -> "hybrid"
            lower.contains("xray") -> "xray"
            lower.contains("aether") || lower.contains("warp") -> "warp"
            lower.contains("psiphon") -> "psiphon"
            lower.contains("soar") -> "soar"
            else -> lower.replace(Regex("[^a-z0-9_-]"), "").ifBlank { "xray" }
        }
    }

    fun shortNetSlug(): String {
        val lower = networkType.lowercase(Locale.US)
        return when {
            lower.contains("wifi") || lower.contains("wlan") -> "wifi"
            lower.contains("cell") || lower.contains("mobile") || lower.contains("rmnet") -> "cellular"
            else -> lower.replace(Regex("[^a-z0-9_-]"), "").ifBlank { "unknown" }
        }
    }
}

data class DiagnosticBundle(
    val summaryMarkdown: String,
    val fullLog: String,
    val errorCount: Int,
    val dpiEventCount: Int,
    val shortSummary: String,
    val totalLines: Int
)

/**
 * Non-blocking, categorized session diagnostic ring buffer (up to 4,500 entries)
 * with pinned startup lines, selective noisy-duplicate folding, and full-session
 * `summary.md` + `full.log` bundle generation.
 */
class DiagnosticLogBuffer(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxPinnedStartup: Int = DEFAULT_MAX_PINNED_STARTUP,
    private val uiEmitIntervalMs: Long = DEFAULT_UI_EMIT_INTERVAL_MS,
    private val startAsyncConsumer: Boolean = true
) {
    companion object {
        const val DEFAULT_MAX_ENTRIES = 4500
        const val DEFAULT_MAX_PINNED_STARTUP = 120
        const val DEFAULT_UI_EMIT_INTERVAL_MS = 180L
        const val DEFAULT_FULL_LOG_MAX_BYTES = 1536 * 1024
        private const val MAX_TIMELINE_LINES = 160
        private const val MAX_ERROR_LINES = 80
        private const val MAX_UPDATER_LINES = 5
        private const val MAX_HOST_STATES = 20
        private const val MAX_TOP_DESTS = 5

        val shared: DiagnosticLogBuffer by lazy { DiagnosticLogBuffer() }

        private val REDIRECTS_10S_REGEX = Regex("\\bredirects_10s=(\\d+)\\b")
        private val HOST_KV_REGEX = Regex("\\b(?:dst_ip|host)=([^\\s]+)")
        private val TCP_ADDR_REGEX = Regex("\\btcp=([^\\s]+)")
        private val DROP_KV_REGEX = Regex("\\b(?:to|drop)=([^\\s]+)")
        private val PATH_KV_REGEX = Regex("\\bpath=([^\\s]+)")
        private val EFF_TTL_REGEX = Regex("\\b(?:new_ttl|cur_ttl|eff_ttl)=(\\d+)\\b")
        private val TTL_KV_REGEX = Regex("\\bttl=(\\d+)\\b")
        private val TTL_FAILS_REGEX = Regex("\\bttl_fails=(\\d+)\\b")
        private val IPOPT_FAILS_REGEX = Regex("\\bipopt_fails=(\\d+)\\b")
        private val DEST_ADDR_REGEX = Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}:\\d{2,5}\\b")

        private val COUNTER_KEYS = listOf(
            "ssl-fail" to listOf("ssl_fail", "ssl-fail"),
            "no-answer" to listOf("no-answer", "no_answer"),
            "eof-step" to listOf("eof-step", "eof_step"),
            "eof-reset" to listOf("eof-reset", "eof_reset"),
            "settle-cap" to listOf("settle-cap", "settle_cap"),
            "fallback-drop" to listOf("fallback-drop", "fallback_drop"),
            "eof_cooldown" to listOf("eof_cooldown"),
            "reached" to listOf("reached tcp=", "by=tls_session_id", "comp=reached"),
            "fallback-plain" to listOf("fallback-plain", "fallback_plain"),
            "churn" to listOf("churn")
        )

        private val NOISY_TRAFFIC_KEYWORDS = listOf(
            "udp -> block",
            "socks-in -> block",
            "-> block",
            "accepted tcp:",
            "accepted udp:",
            "sniffed domain"
        )

        private val ERROR_KEYWORDS = listOf(
            "error",
            "fatal",
            "exception",
            "failed",
            "ssl_fail",
            "sslhandshake",
            "connection reset",
            "connection refused",
            "timed out",
            "timeout",
            "exited"
        )

        private val CRASH_WORD_REGEX = Regex("\\bcrash(?:ed|ing)?\\b")

        private val ACCEPTED_TRAFFIC_ERROR_MARKERS = listOf(
            "rejected",
            "failed",
            "error",
            "exception",
            "fatal",
            "ssl_fail",
            "sslhandshake",
            "connection reset",
            "connection refused",
            "timed out",
            "timeout"
        )

        private val DPI_KEYWORDS = listOf(
            "[dpievasion]",
            "dpi_evasion",
            "dpievasion",
            "hops-measured",
            "loaded-spec",
            "fallback-drop",
            "fallback-plain",
            "eof-step",
            "eof-reset",
            "eof_cooldown",
            "settle-cap",
            "no-answer",
            "ssl_fail",
            "swap-timing",
            "sh-classify",
            "reached tcp="
        )

        private val STARTUP_PIN_KEYWORDS = listOf(
            "starting xray-core",
            "loaded-spec",
            "build=",
            "session started",
            "active core",
            "topology:",
            "chain:",
            "hev-socks5",
            "starting hev",
            "tun interface",
            "tproxy",
            "xray-core version"
        )

        private val SECRET_PATTERNS = listOf(
            Regex("(?i)(private_key|secret|password|token|client_secret|ghp_[A-Za-z0-9]+|github_pat_[A-Za-z0-9_]+)\\s*[:=]?\\s*[^\\s,;\"']*"),
            Regex("://[^:@\\s]+:[^@\\s]+@")
        )

        private val PORT_SUFFIX_REGEX = Regex(":(\\d{2,5})\\b")
        private val DURATION_REGEX = Regex("\\b\\d+(?:\\.\\d+)?(?:µs|us|ms|ns|s)\\b")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val STARTUP_NET_REGEX = Regex("\\[iface=([^\\s\\]]+)\\s+netType=([^\\s\\]]+)")

        internal fun parseStartupNetwork(message: String): Pair<String, String>? {
            val m = STARTUP_NET_REGEX.find(message) ?: return null
            val iface = m.groupValues[1].trim().takeIf { it.isNotEmpty() && it != "-" } ?: ""
            val netType = m.groupValues[2].trim().lowercase(Locale.US).takeIf { it.isNotEmpty() && it != "-" } ?: ""
            if (iface.isEmpty() && netType.isEmpty()) return null
            return netType to iface
        }

        fun redactSecrets(message: String): String {
            var clean = message
            SECRET_PATTERNS.forEach { rx ->
                clean = rx.replace(clean) { m ->
                    val v = m.value
                    when {
                        v.startsWith("://") -> "://***:***@"
                        v.startsWith("ghp_", ignoreCase = true) ||
                            v.startsWith("github_pat_", ignoreCase = true) -> "[REDACTED]"
                        else -> "[REDACTED]"
                    }
                }
            }
            return clean
        }

        fun classifyCore(tag: String, message: String, activeCoreHint: LogCore? = null): LogCore {
            val t = tag.trim().lowercase(Locale.US)
            val m = message.lowercase(Locale.US)
            return when {
                t == "hev" || t == "tun" || t == "tproxy" || m.contains("hev-socks5") -> LogCore.HEV
                t == "xray" || t == "dpievasion" || m.contains("xray-core") || m.contains("[dpievasion]") -> LogCore.XRAY
                t == "chain" || m.contains("hybrid") -> LogCore.HYBRID
                t == "aether" || t == "psiphon" || t == "soar" -> activeCoreHint ?: LogCore.HYBRID
                else -> LogCore.APP
            }
        }

        fun classifyCategory(tag: String, message: String): LogCategory {
            val t = tag.trim().lowercase(Locale.US)
            val m = message.lowercase(Locale.US)
            val isAcceptedTraffic = m.contains("accepted tcp:") || m.contains("accepted udp:")
            val isError = if (isAcceptedTraffic) {
                ACCEPTED_TRAFFIC_ERROR_MARKERS.any { m.contains(it) }
            } else {
                ERROR_KEYWORDS.any { m.contains(it) } || CRASH_WORD_REGEX.containsMatchIn(m)
            }
            return when {
                t == "update" || t == "updater" || m.contains("split delta") || m.contains("xraydelta") -> LogCategory.UPDATER
                DPI_KEYWORDS.any { m.contains(it) } || t == "dpievasion" -> LogCategory.DPI_EVASION
                isError -> LogCategory.ERROR
                t == "tunnel" || t == "hev" || t == "tun" || t == "chain" || t == "network" -> LogCategory.TUNNEL
                t == "xray" || m.contains("xray-core") -> LogCategory.XRAY
                else -> LogCategory.SYSTEM
            }
        }

        internal fun isNoisyTrafficLine(message: String): Boolean {
            val m = message.lowercase(Locale.US)
            return NOISY_TRAFFIC_KEYWORDS.any { m.contains(it) }
        }

        internal fun isNonCollapsibleCategory(category: LogCategory): Boolean {
            return category == LogCategory.DPI_EVASION ||
                category == LogCategory.ERROR ||
                category == LogCategory.UPDATER ||
                category == LogCategory.TUNNEL
        }

        private fun normalizeNoisyPattern(tag: String, message: String): String {
            var norm = message.lowercase(Locale.US)
            norm = PORT_SUFFIX_REGEX.replace(norm, ":<port>")
            norm = DURATION_REGEX.replace(norm, "<dur>")
            norm = MULTI_SPACE_REGEX.replace(norm, " ").trim()
            return "$tag|$norm"
        }

        private fun formatTimeMs(nowMs: Long): String {
            val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
            return fmt.format(Date(nowMs))
        }

        private fun formatUtcIso(nowMs: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date(nowMs))
        }

        private fun formatDuration(durationMs: Long): String {
            val totalSec = (durationMs.coerceAtLeast(0L)) / 1000L
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0) "${h}h ${m}m ${s}s" else "${m}m ${s}s"
        }
    }

    private data class RawEvent(
        val tag: String,
        val message: String,
        val nowMs: Long,
        val activeCoreHint: LogCore?
    )

    private val lock = Any()
    private val pinnedStartup = ArrayList<DiagnosticLogEntry>(maxPinnedStartup)
    private val ring = ArrayDeque<DiagnosticLogEntry>(maxEntries)
    private var firstHopsMeasuredPinned = false
    private var sessionStartMs: Long = System.currentTimeMillis()
    @Volatile
    private var sessionNetType: String = ""
    @Volatile
    private var sessionIface: String = ""
    @Volatile
    private var sessionMtu: Int = 0
    private var lastEmitMs: Long = 0L
    private var lastNoisyPattern: String? = null

    private val _entriesFlow = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val entriesFlow: StateFlow<List<DiagnosticLogEntry>> = _entriesFlow.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ingestChannel = Channel<RawEvent>(capacity = 2048, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)

    init {
        if (startAsyncConsumer) {
            scope.launch {
                for (event in ingestChannel) {
                    appendSync(event.tag, event.message, event.nowMs, event.activeCoreHint)
                }
            }
        }
    }

    /** Non-blocking fire-and-forget ingestion safe to call from any thread or hot path. */
    fun enqueue(
        tag: String,
        message: String,
        nowMs: Long = System.currentTimeMillis(),
        activeCoreHint: LogCore? = null
    ) {
        if (startAsyncConsumer) {
            ingestChannel.trySend(RawEvent(tag, message, nowMs, activeCoreHint))
        } else {
            appendSync(tag, message, nowMs, activeCoreHint)
        }
    }

    /** Synchronous ingestion (used by the background consumer and unit tests). */
    fun appendSync(
        tag: String,
        message: String,
        nowMs: Long = System.currentTimeMillis(),
        activeCoreHint: LogCore? = null
    ) {
        val clean = redactSecrets(message)
        val core = classifyCore(tag, clean, activeCoreHint)
        val category = classifyCategory(tag, clean)
        val formattedTime = formatTimeMs(nowMs)
        val lower = clean.lowercase(Locale.US)

        synchronized(lock) {
            if (ring.isEmpty() && pinnedStartup.isEmpty()) {
                sessionStartMs = nowMs
            }

            if (lower.contains("starting xray-core")) {
                parseStartupNetwork(clean)?.let { (parsedType, parsedIface) ->
                    if (parsedType.isNotEmpty()) sessionNetType = parsedType
                    if (parsedIface.isNotEmpty()) sessionIface = parsedIface
                }
            }

            // Pin key startup lines + first hops-measured so they are never evicted.
            val isFirstHops = !firstHopsMeasuredPinned && lower.contains("hops-measured")
            val isStartupPin = isFirstHops ||
                (pinnedStartup.size < maxPinnedStartup && STARTUP_PIN_KEYWORDS.any { lower.contains(it) })
            if (isFirstHops) {
                firstHopsMeasuredPinned = true
            }

            val canFoldNoisy = !isNonCollapsibleCategory(category) && isNoisyTrafficLine(clean)
            if (canFoldNoisy) {
                val pattern = normalizeNoisyPattern(tag, clean)
                if (ring.isNotEmpty()) {
                    val last = ring.last()
                    if (lastNoisyPattern == pattern && !isNonCollapsibleCategory(last.category)) {
                        ring[ring.lastIndex] = last.copy(
                            timestampMs = nowMs,
                            formattedTime = formattedTime,
                            repeatCount = last.repeatCount + 1
                        )
                        emitIfDueLocked(nowMs, force = false)
                        return
                    }
                }
                lastNoisyPattern = pattern
            } else {
                lastNoisyPattern = null
            }

            val entry = DiagnosticLogEntry(
                timestampMs = nowMs,
                formattedTime = formattedTime,
                core = core,
                category = category,
                tag = tag,
                message = clean,
                repeatCount = 1,
                pinned = isStartupPin
            )

            if (isStartupPin && pinnedStartup.size < maxPinnedStartup) {
                pinnedStartup.add(entry)
            }

            if (ring.size >= maxEntries) {
                evictOneLocked()
            }
            ring.addLast(entry)
            emitIfDueLocked(nowMs, force = category == LogCategory.ERROR || category == LogCategory.DPI_EVASION)
        }
    }

    private fun evictOneLocked() {
        // Prefer evicting oldest noisy traffic line before dropping non-noisy history.
        val noisyIdx = ring.indexOfFirst { isNoisyTrafficLine(it.message) && !isNonCollapsibleCategory(it.category) }
        if (noisyIdx >= 0) {
            ring.removeAt(noisyIdx)
        } else if (ring.isNotEmpty()) {
            ring.removeFirst()
        }
    }

    private fun emitIfDueLocked(nowMs: Long, force: Boolean) {
        if (force || nowMs - lastEmitMs >= uiEmitIntervalMs) {
            _entriesFlow.value = ring.toList()
            lastEmitMs = nowMs
        }
    }

    fun entries(): List<DiagnosticLogEntry> = synchronized(lock) { ring.toList() }

    fun pinnedStartupEntries(): List<DiagnosticLogEntry> = synchronized(lock) { pinnedStartup.toList() }

    fun filter(category: LogCategory? = null, core: LogCore? = null): List<DiagnosticLogEntry> =
        synchronized(lock) {
            ring.filter { entry ->
                (category == null || entry.category == category) &&
                    (core == null || entry.core == core)
            }
        }

    /**
     * Exports complete untruncated lines directly from the buffer for Clipboard copy.
     * - Single category tab: ONLY that exact category's lines with 1-line header
     *   `[<build>][<core>][<tab>][lines=N]`.
     * - ALL tab (`category == null`): pinned startup + all categories in chronological order.
     */
    fun exportForCopy(
        buildTag: String,
        coreLabel: String,
        category: LogCategory? = null
    ): String {
        val (pinnedCopy, ringCopy) = synchronized(lock) {
            pinnedStartup.toList() to ring.toList()
        }
        val tabLabel = category?.label ?: "ALL"
        val cleanCore = coreLabel.trim().uppercase(Locale.US).ifBlank { "XRAY" }
        val cleanBuild = buildTag.trim().ifBlank { "debug" }
        val lines = if (category == null) {
            mergePinnedAndRing(pinnedCopy, ringCopy).sortedBy { it.timestampMs }
        } else {
            ringCopy.filter { it.category == category }
        }
        val header = "[$cleanBuild][$cleanCore][$tabLabel][lines=${lines.size}]"
        if (lines.isEmpty()) return header
        return buildString {
            appendLine(header)
            lines.forEachIndexed { idx, entry ->
                append(entry.formatFullLine())
                if (idx < lines.lastIndex) append('\n')
            }
        }
    }

    fun recordSessionNetwork(netType: String, iface: String, mtu: Int = 0) {
        if (netType.isNotBlank()) sessionNetType = netType.trim().lowercase(Locale.US)
        if (iface.isNotBlank()) sessionIface = iface.trim()
        if (mtu > 0) sessionMtu = mtu
    }

    /** Returns the session-start (netType, iface, mtu), or null if none was captured. */
    fun sessionNetwork(): Triple<String, String, Int>? {
        val t = sessionNetType
        val i = sessionIface
        if (t.isEmpty() && i.isEmpty()) return null
        return Triple(t, i, sessionMtu)
    }

    fun clear() = synchronized(lock) {
        pinnedStartup.clear()
        ring.clear()
        firstHopsMeasuredPinned = false
        lastNoisyPattern = null
        sessionStartMs = System.currentTimeMillis()
        sessionNetType = ""
        sessionIface = ""
        sessionMtu = 0
        lastEmitMs = 0L
        _entriesFlow.value = emptyList()
    }

    fun buildBundle(
        meta: DiagnosticSessionMetadata,
        nowMs: Long = System.currentTimeMillis(),
        maxFullLogBytes: Int = DEFAULT_FULL_LOG_MAX_BYTES
    ): DiagnosticBundle {
        val (pinnedCopy, ringCopy, startMs) = synchronized(lock) {
            Triple(pinnedStartup.toList(), ring.toList(), sessionStartMs)
        }

        val allOrdered = mergePinnedAndRing(pinnedCopy, ringCopy)
        val counters = linkedMapOf<String, Int>()
        COUNTER_KEYS.forEach { (key, _) -> counters[key] = 0 }

        data class HostState(
            val host: String,
            var drop: String = "-",
            var effTtl: String = "-",
            var ttlFails: String = "-",
            var ipoptFails: String = "-"
        )

        val dpiTimeline = ArrayList<String>()
        val errorLines = ArrayList<String>()
        val updaterLines = ArrayList<String>()
        val hostStates = LinkedHashMap<String, HostState>()
        val destCounts = HashMap<String, Int>()
        var redirects10sPeak = 0

        for (entry in allOrdered) {
            val msg = entry.message
            val lower = msg.lowercase(Locale.US)
            for ((key, patterns) in COUNTER_KEYS) {
                if (patterns.any { lower.contains(it) }) {
                    counters[key] = (counters[key] ?: 0) + entry.repeatCount
                }
            }
            REDIRECTS_10S_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { v ->
                if (v > redirects10sPeak) redirects10sPeak = v
            }
            DEST_ADDR_REGEX.find(msg)?.value?.let { addr ->
                destCounts[addr] = (destCounts[addr] ?: 0) + entry.repeatCount
            }
            if (entry.category == LogCategory.DPI_EVASION) {
                dpiTimeline.add(entry.formatFullLine())
                val rawHost = HOST_KV_REGEX.find(msg)?.groupValues?.getOrNull(1)
                    ?: TCP_ADDR_REGEX.find(msg)?.groupValues?.getOrNull(1)?.substringBeforeLast(':')
                if (!rawHost.isNullOrBlank() && rawHost != "-") {
                    val st = hostStates.remove(rawHost) ?: HostState(rawHost)
                    if (lower.contains("fallback-plain")) {
                        st.drop = "plain"
                    } else {
                        DROP_KV_REGEX.find(msg)?.groupValues?.getOrNull(1)?.let { st.drop = it }
                            ?: PATH_KV_REGEX.find(msg)?.groupValues?.getOrNull(1)?.let {
                                if (st.drop == "-") st.drop = it
                            }
                    }
                    EFF_TTL_REGEX.find(msg)?.groupValues?.getOrNull(1)?.let { st.effTtl = it }
                        ?: TTL_KV_REGEX.find(msg)?.groupValues?.getOrNull(1)?.let { st.effTtl = it }
                    TTL_FAILS_REGEX.find(msg)?.groupValues?.getOrNull(1)?.let { st.ttlFails = it }
                    IPOPT_FAILS_REGEX.find(msg)?.groupValues?.getOrNull(1)?.let { st.ipoptFails = it }
                    hostStates[rawHost] = st
                }
            }
            if (entry.category == LogCategory.ERROR) {
                errorLines.add(entry.formatFullLine())
            }
            if (entry.category == LogCategory.UPDATER) {
                updaterLines.add(entry.formatFullLine())
            }
        }
        counters["redirects_10s (peak)"] = redirects10sPeak

        val recentUpdater = if (updaterLines.size > MAX_UPDATER_LINES) {
            updaterLines.takeLast(MAX_UPDATER_LINES)
        } else {
            updaterLines
        }
        val finalHostStates = hostStates.values.toList().takeLast(MAX_HOST_STATES)
        val topDests = destCounts.entries
            .filter { it.value >= 2 }
            .sortedByDescending { it.value }
            .take(MAX_TOP_DESTS)

        val cappedTimeline = if (dpiTimeline.size > MAX_TIMELINE_LINES) {
            val head = dpiTimeline.take(40)
            val tail = dpiTimeline.takeLast(MAX_TIMELINE_LINES - 41)
            head + listOf("... (${dpiTimeline.size - head.size - tail.size} intermediate DPI_EVASION lines omitted; see full.log) ...") + tail
        } else {
            dpiTimeline
        }

        val cappedErrors = if (errorLines.size > MAX_ERROR_LINES) {
            errorLines.takeLast(MAX_ERROR_LINES)
        } else {
            errorLines
        }

        val totalErrors = errorLines.size
        val totalDpi = dpiTimeline.size
        val durationStr = formatDuration(nowMs - startMs)
        val shortSummary = buildShortSummary(totalErrors, counters)

        val summaryMd = buildString {
            appendLine("# Diagnostic Session Summary")
            appendLine()
            appendLine("## Active Core & Session")
            appendLine("- **Core**: `${meta.coreName}` (v`${meta.coreVersion}`)")
            appendLine("- **Tunnel Chain**: `${meta.tunnelChain}`")
            appendLine("- **Outbound Protocol / Transport**: `${meta.outboundProtocol}`")
            appendLine("- **Profile**: `${meta.profileLabel}`")
            appendLine("- **Build**: `${meta.buildTag}` (`${meta.versionName}`)")
            appendLine("- **Device**: Android API `${meta.androidApi}` / ABI `${meta.abi}`")
            appendLine("- **Network**: `${meta.networkType}` | iface=`${meta.iface}` | MTU=`${meta.mtu}`")
            appendLine("- **DPI Evasion Spec**: mode=`${meta.dpiMode}` force_strategy=`${meta.dpiForceStrategy}` method=`${meta.dpiMethod}` sni=`${meta.dpiSni}` ttl=`${meta.dpiTtl}` drop=`${meta.dpiDrop}` dns_redirect=`${meta.dpiDnsRedirect}`")
            appendLine("- **Session Start (UTC)**: `${formatUtcIso(startMs)}`")
            appendLine("- **Session End (UTC)**: `${formatUtcIso(nowMs)}`")
            appendLine("- **Duration**: `$durationStr`")
            appendLine()
            appendLine("## Aggregated Counters")
            appendLine("| Metric | Count |")
            appendLine("|---|---|")
            counters.forEach { (k, v) -> appendLine("| `$k` | $v |") }
            if (finalHostStates.isNotEmpty()) {
                appendLine()
                appendLine("## Per-Host End-of-Session State")
                appendLine("| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |")
                appendLine("|---|---|---|---|---|")
                finalHostStates.forEach { st ->
                    appendLine("| `${st.host}` | `${st.drop}` | `${st.effTtl}` | `${st.ttlFails}` | `${st.ipoptFails}` |")
                }
            }
            if (topDests.isNotEmpty()) {
                appendLine()
                appendLine("## Top Repeated Destinations")
                topDests.forEach { (dest, count) -> appendLine("- `$dest` — ${count}x") }
            }
            appendLine()
            appendLine("## Updater (Last 5)")
            if (recentUpdater.isEmpty()) {
                appendLine("_No UPDATER lines recorded._")
            } else {
                appendLine("```text")
                recentUpdater.forEach { appendLine(it) }
                appendLine("```")
            }
            appendLine()
            appendLine("## DPI_EVASION Timeline ($totalDpi events)")
            if (cappedTimeline.isEmpty()) {
                appendLine("_No DPI_EVASION transitions recorded._")
            } else {
                appendLine("```text")
                cappedTimeline.forEach { appendLine(it) }
                appendLine("```")
            }
            appendLine()
            appendLine("## Errors ($totalErrors)")
            if (cappedErrors.isEmpty()) {
                appendLine("_No ERROR lines recorded._")
            } else {
                appendLine("```text")
                cappedErrors.forEach { appendLine(it) }
                appendLine("```")
            }
        }

        val fullLog = buildFullLog(pinnedCopy, ringCopy, maxFullLogBytes)

        return DiagnosticBundle(
            summaryMarkdown = summaryMd,
            fullLog = fullLog,
            errorCount = totalErrors,
            dpiEventCount = totalDpi,
            shortSummary = shortSummary,
            totalLines = allOrdered.size
        )
    }

    private fun buildShortSummary(errorCount: Int, counters: Map<String, Int>): String {
        val parts = mutableListOf<String>()
        if ((counters["fallback-plain"] ?: 0) > 0) parts += "fallback-plain=${counters["fallback-plain"]}"
        if ((counters["eof_cooldown"] ?: 0) > 0) parts += "eof_cooldown=${counters["eof_cooldown"]}"
        if ((counters["ssl-fail"] ?: 0) > 0) parts += "ssl-fail=${counters["ssl-fail"]}"
        parts += "errors=$errorCount"
        return parts.joinToString(", ")
    }

    private fun mergePinnedAndRing(
        pinned: List<DiagnosticLogEntry>,
        ringList: List<DiagnosticLogEntry>
    ): List<DiagnosticLogEntry> {
        val seen = LinkedHashSet<String>()
        val result = ArrayList<DiagnosticLogEntry>(pinned.size + ringList.size)
        for (p in pinned) {
            val key = "${p.timestampMs}|${p.tag}|${p.message}"
            if (seen.add(key)) {
                result.add(p)
            }
        }
        for (r in ringList) {
            val key = "${r.timestampMs}|${r.tag}|${r.message}"
            if (seen.add(key)) {
                result.add(r)
            }
        }
        return result.sortedBy { it.timestampMs }
    }

    private fun buildFullLog(
        pinned: List<DiagnosticLogEntry>,
        ringList: List<DiagnosticLogEntry>,
        maxBytes: Int
    ): String {
        val merged = mergePinnedAndRing(pinned, ringList).toMutableList()
        if (merged.isEmpty()) return "No diagnostic events yet."

        var totalBytes = merged.sumOf { it.formatFullLine().toByteArray(Charsets.UTF_8).size + 1 }
        var dropped = 0
        if (totalBytes > maxBytes) {
            // Pass 1: drop oldest noisy traffic lines first (clean line boundaries).
            val iter = merged.iterator()
            while (iter.hasNext() && totalBytes > maxBytes) {
                val e = iter.next()
                if (!e.pinned && !isNonCollapsibleCategory(e.category) && isNoisyTrafficLine(e.message)) {
                    totalBytes -= (e.formatFullLine().toByteArray(Charsets.UTF_8).size + 1)
                    iter.remove()
                    dropped++
                }
            }
        }
        if (totalBytes > maxBytes) {
            // Pass 2: drop oldest non-pinned, non-critical lines (preserve tail DPI_EVASION & ERROR).
            val iter = merged.iterator()
            while (iter.hasNext() && totalBytes > maxBytes) {
                val e = iter.next()
                if (!e.pinned && e.category != LogCategory.ERROR && e.category != LogCategory.DPI_EVASION) {
                    totalBytes -= (e.formatFullLine().toByteArray(Charsets.UTF_8).size + 1)
                    iter.remove()
                    dropped++
                }
            }
        }
        if (totalBytes > maxBytes) {
            // Pass 3: hard cap fallback keeping pinned startup + newest tail lines on clean line boundaries.
            val iter = merged.iterator()
            while (iter.hasNext() && totalBytes > maxBytes) {
                val e = iter.next()
                if (!e.pinned) {
                    totalBytes -= (e.formatFullLine().toByteArray(Charsets.UTF_8).size + 1)
                    iter.remove()
                    dropped++
                }
            }
        }

        val body = merged.joinToString("\n") { it.formatFullLine() }
        if (dropped > 0) {
            val note = "... ($dropped older lines omitted to keep tail within ${maxBytes}B) ...\n"
            val noteBytes = note.toByteArray(Charsets.UTF_8).size
            if (body.toByteArray(Charsets.UTF_8).size + noteBytes <= maxBytes) {
                return note + body
            }
        }
        return body
    }
}

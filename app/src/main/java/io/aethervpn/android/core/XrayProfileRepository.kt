package io.aethervpn.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class XrayProfile(
    val id: String,
    val name: String,
    val protocol: String,
    val rawUriOrJson: String,
    val lastPingMs: Long? = null,
    val lastExitIp: String? = null,
    val lastCountry: String? = null,
    val subscriptionId: String? = null,
    val subscriptionName: String? = null,
    val tlsFragmentEnabled: Boolean = false,
    val tlsFragmentFallbackDelay: String = "500ms",
    val utlsEnabled: Boolean = false,
    val utlsFingerprint: String = "chrome",
    val echEnabled: Boolean = false,
    val echConfig: String = "",
    val dialDesync: DialDesyncConfig? = null
)

data class XraySubscription(
    val id: String,
    val name: String,
    val url: String? = null,
    val dialDesync: DialDesyncConfig? = null
)

data class XrayProfileStoreState(
    val activeProfileId: String? = null,
    val profiles: List<XrayProfile> = emptyList(),
    val subscriptions: List<XraySubscription> = emptyList(),
    val selectedTabId: String = XrayProfileRepository.TAB_ALL_ID,
    val manualTabName: String? = null,
    val testAllWorkers: Int = XrayProfileRepository.DEFAULT_TEST_ALL_WORKERS,
    val testerWorkers: Int = ConfigTesterEngine.DEFAULT_WORKERS,
    val testerGcPercent: Int = ConfigTesterEngine.DEFAULT_GC_PERCENT,
    val manualDialDesync: DialDesyncConfig? = null,
    val loadError: String? = null
) {
    val activeProfile: XrayProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
}

/**
 * Clean JSON persistence for Xray profiles in `<filesDir>/xray_profiles.json`.
 */
object XrayProfileRepository {
    private const val STORE_FILENAME = "xray_profiles.json"
    const val STORE_BACKUP_FILENAME = "$STORE_FILENAME.bak"
    const val CORRUPT_STORE_PREFIX = "$STORE_FILENAME.corrupt."
    const val TAB_ALL_ID = "__ALL__"
    const val TAB_MANUAL_ID = "__MANUAL__"
    const val MIN_TEST_ALL_WORKERS = 1
    const val MAX_TEST_ALL_WORKERS = 32
    const val DEFAULT_TEST_ALL_WORKERS = 8
    /** Sentinel stored in `lastPingMs` when a test failed, timed out, or returned no valid numeric ping. */
    const val FAILED_PING_MS = -1L

    /** Strict pass rule: a config is healthy/passed ONLY with a concrete positive latency (`> 0`). */
    fun isHealthyLatency(latencyMs: Long?): Boolean =
        latencyMs != null && latencyMs > 0L

    /** True if explicitly marked failed or holding a non-positive sentinel (`<= 0`). */
    fun isFailedLatency(latencyMs: Long?, isMarkedFailed: Boolean = false): Boolean =
        isMarkedFailed || (latencyMs != null && latencyMs <= 0L)

    /**
     * Sorts profiles stably into 3 tiers:
     * 0: Healthy (`latencyMs > 0`), ascending fastest-first.
     * 1: Untested (`latencyMs == null` and not marked failed).
     * 2: Failed / timeout (marked failed or `latencyMs <= 0`).
     */
    fun sortProfilesBySpeed(
        profiles: List<XrayProfile>,
        failedIds: Set<String> = emptySet()
    ): List<XrayProfile> = profiles.sortedWith(
        compareBy<XrayProfile> { p ->
            when {
                isFailedLatency(p.lastPingMs, p.id in failedIds) -> 2
                isHealthyLatency(p.lastPingMs) -> 0
                else -> 1
            }
        }.thenBy { p ->
            if (!isFailedLatency(p.lastPingMs, p.id in failedIds) && isHealthyLatency(p.lastPingMs)) {
                p.lastPingMs ?: Long.MAX_VALUE
            } else {
                Long.MAX_VALUE
            }
        }
    )

    /**
     * Sorts only the profiles belonging to [tabId] in-place within [profiles],
     * preserving other cards' relative order.
     */
    fun sortProfilesBySpeedInTab(
        profiles: List<XrayProfile>,
        tabId: String,
        failedIds: Set<String> = emptySet()
    ): List<XrayProfile> {
        if (tabId == TAB_ALL_ID) {
            return sortProfilesBySpeed(profiles, failedIds)
        }
        val inTab = ArrayList<XrayProfile>()
        val indices = ArrayList<Int>()
        profiles.forEachIndexed { idx, p ->
            val matches = when (tabId) {
                TAB_MANUAL_ID -> p.subscriptionId.isNullOrBlank()
                else -> p.subscriptionId == tabId
            }
            if (matches) {
                inTab.add(p)
                indices.add(idx)
            }
        }
        if (inTab.size < 2) return profiles
        val sortedInTab = sortProfilesBySpeed(inTab, failedIds)
        val result = ArrayList(profiles)
        indices.forEachIndexed { sortedPos, originalIdx ->
            result[originalIdx] = sortedInTab[sortedPos]
        }
        return result
    }

    internal const val PING_SAVE_DEBOUNCE_MS = 2_000L

    private val cacheLock = Any()
    private val saveMutex = Mutex()
    private val pingSaveLock = Any()
    private val pingSaveExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "aether-repo-ping-save").apply { isDaemon = true }
    }
    private var pendingPingSaveDir: File? = null
    private var pendingPingSaveState: XrayProfileStoreState? = null
    private var pendingPingSaveFuture: ScheduledFuture<*>? = null
    internal val pingSaveDiskWriteCount = AtomicInteger(0)
    internal val structuralSaveDiskWriteCount = AtomicInteger(0)
    @Volatile
    private var cachedDirPath: String? = null
    @Volatile
    private var cachedState: XrayProfileStoreState? = null
    @Volatile
    var lastLoadError: String? = null
        private set

    fun clearCache() {
        cancelPendingPingSave()
        synchronized(cacheLock) {
            cachedDirPath = null
            cachedState = null
        }
        lastLoadError = null
    }

    private fun cancelPendingPingSave() {
        synchronized(pingSaveLock) {
            pendingPingSaveFuture?.cancel(false)
            pendingPingSaveFuture = null
            pendingPingSaveDir = null
            pendingPingSaveState = null
        }
    }

    private fun parseStoreJson(rawJson: String): XrayProfileStoreState {
        val root = JSONObject(rawJson)
        val activeId = root.optString("activeProfileId").takeIf { it.isNotBlank() }
        val arr = root.optJSONArray("profiles") ?: JSONArray()
        val list = ArrayList<XrayProfile>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
            val raw = o.optString("rawUriOrJson").takeIf { it.isNotBlank() } ?: continue
            list.add(
                XrayProfile(
                    id = id,
                    name = o.optString("name").ifBlank { "Profile" },
                    protocol = o.optString("protocol").ifBlank { "RAW" },
                    rawUriOrJson = raw,
                    lastPingMs = if (o.has("lastPingMs") && !o.isNull("lastPingMs")) o.optLong("lastPingMs") else null,
                    lastExitIp = o.optString("lastExitIp").takeIf { it.isNotBlank() },
                    lastCountry = o.optString("lastCountry").takeIf { it.isNotBlank() },
                    subscriptionId = o.optString("subscriptionId").takeIf { it.isNotBlank() },
                    subscriptionName = o.optString("subscriptionName").takeIf { it.isNotBlank() },
                    tlsFragmentEnabled = o.optBoolean("tlsFragmentEnabled", false),
                    tlsFragmentFallbackDelay = o.optString("tlsFragmentFallbackDelay").ifBlank { "500ms" },
                    utlsEnabled = o.optBoolean("utlsEnabled", false),
                    utlsFingerprint = o.optString("utlsFingerprint").ifBlank { "chrome" },
                    echEnabled = o.optBoolean("echEnabled", false),
                    echConfig = o.optString("echConfig", ""),
                    dialDesync = DialDesyncConfig.fromPersistenceJson(o.optJSONObject("dialDesync"))
                )
            )
        }
        val subArr = root.optJSONArray("subscriptions") ?: JSONArray()
        val subs = ArrayList<XraySubscription>(subArr.length())
        for (i in 0 until subArr.length()) {
            val s = subArr.optJSONObject(i) ?: continue
            val id = s.optString("id").takeIf { it.isNotBlank() } ?: continue
            val name = s.optString("name").takeIf { it.isNotBlank() } ?: "Subscription"
            val url = s.optString("url").takeIf { it.isNotBlank() }
            val dialDesync = DialDesyncConfig.fromPersistenceJson(s.optJSONObject("dialDesync"))
            subs.add(XraySubscription(id = id, name = name, url = url, dialDesync = dialDesync))
        }
        val selectedTabId = root.optString("selectedTabId").takeIf { it.isNotBlank() } ?: TAB_ALL_ID
        val manualTabName = root.optString("manualTabName").takeIf { it.isNotBlank() }
        val testAllWorkers = clampWorkerCount(
            root.optInt("testAllWorkers", DEFAULT_TEST_ALL_WORKERS)
        )
        val testerWorkers = ConfigTesterEngine.clampTesterWorkers(
            root.optInt("testerWorkers", ConfigTesterEngine.DEFAULT_WORKERS)
        )
        val testerGcPercent = ConfigTesterEngine.normalizeGcPercent(
            root.optInt("testerGcPercent", ConfigTesterEngine.DEFAULT_GC_PERCENT)
        )
        val manualDialDesync = DialDesyncConfig.fromPersistenceJson(root.optJSONObject("manualDialDesync"))
        return XrayProfileStoreState(
            activeProfileId = activeId,
            profiles = list,
            subscriptions = subs,
            selectedTabId = selectedTabId,
            manualTabName = manualTabName,
            testAllWorkers = testAllWorkers,
            testerWorkers = testerWorkers,
            testerGcPercent = testerGcPercent,
            manualDialDesync = manualDialDesync
        )
    }

    private fun quarantineCorruptFile(filesDir: File, corruptFile: File): File? {
        if (!corruptFile.exists()) return null
        val ts = System.currentTimeMillis()
        var target = File(filesDir, "$CORRUPT_STORE_PREFIX$ts.json")
        if (target.exists()) {
            target = File(filesDir, "$CORRUPT_STORE_PREFIX${ts}_${UUID.randomUUID().toString().take(8)}.json")
        }
        if (corruptFile.renameTo(target)) return target
        return runCatching {
            corruptFile.copyTo(target, overwrite = false)
            corruptFile.delete()
            target
        }.getOrNull()
    }

    private fun writeFileAtomicWithFsync(target: File, bytes: ByteArray) {
        writeFileAtomic(target, bytes, fsync = true)
    }

    private fun writeFileAtomicNoFsync(target: File, bytes: ByteArray) {
        writeFileAtomic(target, bytes, fsync = false)
    }

    private fun writeFileAtomic(target: File, bytes: ByteArray, fsync: Boolean) {
        val parent = target.parentFile ?: File(".")
        parent.mkdirs()
        val uniqueTmp = File(parent, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(uniqueTmp).use { fos ->
                fos.write(bytes)
                fos.flush()
                if (fsync) {
                    fos.fd.sync()
                }
            }
            if (!uniqueTmp.renameTo(target)) {
                if (target.exists()) {
                    val displaced = File(parent, "${target.name}.${UUID.randomUUID()}.old")
                    if (target.renameTo(displaced)) {
                        if (uniqueTmp.renameTo(target)) {
                            displaced.delete()
                            return
                        }
                        displaced.renameTo(target)
                    }
                }
                throw IOException("Failed to atomically replace ${target.name} from ${uniqueTmp.name}")
            }
        } finally {
            if (uniqueTmp.exists()) {
                uniqueTmp.delete()
            }
        }
    }

    fun clampWorkerCount(workers: Int): Int =
        workers.coerceIn(MIN_TEST_ALL_WORKERS, MAX_TEST_ALL_WORKERS)

    fun load(filesDir: File): XrayProfileStoreState {
        val dirPath = filesDir.absolutePath
        synchronized(cacheLock) {
            if (cachedDirPath == dirPath) {
                cachedState?.let { return it }
            }
        }
        val file = File(filesDir, STORE_FILENAME)
        if (!file.exists()) {
            val backupFile = File(filesDir, STORE_BACKUP_FILENAME)
            if (backupFile.exists()) {
                val recovered = runCatching { parseStoreJson(backupFile.readText(Charsets.UTF_8)) }.getOrNull()
                if (recovered != null) {
                    val msg = "Primary profile store missing; recovered ${recovered.profiles.size} profile(s) from backup"
                    lastLoadError = msg
                    DiagnosticsLog.record("Xray", "lvl=WARN comp=profiles $msg")
                    val stateWithNotice = recovered.copy(loadError = msg)
                    synchronized(cacheLock) {
                        cachedDirPath = dirPath
                        cachedState = stateWithNotice
                    }
                    return stateWithNotice
                }
            }
            // One-time fallback migration from legacy profile store (+ .bak).
            val legacyFile = LegacyXrayMigration.legacyProfileStoreFile(filesDir)
            if (legacyFile.exists()) {
                val legacyLoaded = runCatching { parseStoreJson(legacyFile.readText(Charsets.UTF_8)) }
                if (legacyLoaded.isSuccess) {
                    val migrated = legacyLoaded.getOrThrow()
                    lastLoadError = null
                    runCatching {
                        writeFileAtomicWithFsync(file, serializeStateToBytes(migrated))
                    }
                    DiagnosticsLog.record(
                        "Xray",
                        "lvl=INFO comp=profiles Migrated ${migrated.profiles.size} profile(s) from legacy store (active=${migrated.activeProfileId ?: "none"})"
                    )
                    synchronized(cacheLock) {
                        cachedDirPath = dirPath
                        cachedState = migrated
                    }
                    return migrated
                }
            }
            val legacyBackupFile = LegacyXrayMigration.legacyProfileBackupFile(filesDir)
            if (legacyBackupFile.exists()) {
                val recovered = runCatching { parseStoreJson(legacyBackupFile.readText(Charsets.UTF_8)) }.getOrNull()
                if (recovered != null) {
                    val msg = "Recovered ${recovered.profiles.size} profile(s) from legacy backup store"
                    lastLoadError = msg
                    runCatching {
                        writeFileAtomicWithFsync(file, serializeStateToBytes(recovered))
                    }
                    DiagnosticsLog.record("Xray", "lvl=WARN comp=profiles $msg")
                    val stateWithNotice = recovered.copy(loadError = msg)
                    synchronized(cacheLock) {
                        cachedDirPath = dirPath
                        cachedState = stateWithNotice
                    }
                    return stateWithNotice
                }
            }
            if (legacyFile.exists()) {
                val msg = "Legacy profile store exists but could not be parsed; no valid backup available"
                lastLoadError = msg
                DiagnosticsLog.record("Xray", "lvl=ERROR comp=profiles $msg")
                // Do NOT cache empty state on parse failure so the next save cannot silently overwrite profiles.
                synchronized(cacheLock) {
                    if (cachedDirPath == dirPath) {
                        cachedDirPath = null
                        cachedState = null
                    }
                }
                return XrayProfileStoreState(loadError = msg)
            }
            lastLoadError = null
            val empty = XrayProfileStoreState()
            synchronized(cacheLock) {
                cachedDirPath = dirPath
                cachedState = empty
            }
            return empty
        }
        val loadedResult = runCatching {
            parseStoreJson(file.readText(Charsets.UTF_8))
        }
        if (loadedResult.isSuccess) {
            lastLoadError = null
            val loaded = loadedResult.getOrThrow()
            synchronized(cacheLock) {
                cachedDirPath = dirPath
                cachedState = loaded
            }
            return loaded
        }

        val err = loadedResult.exceptionOrNull()
        val quarantined = quarantineCorruptFile(filesDir, file)
        val quarantineNote = quarantined?.name ?: "quarantine-failed"
        val backupFile = File(filesDir, STORE_BACKUP_FILENAME)
        if (backupFile.exists()) {
            val recovered = runCatching { parseStoreJson(backupFile.readText(Charsets.UTF_8)) }.getOrNull()
            if (recovered != null) {
                val msg = "Corrupt profile store quarantined ($quarantineNote: ${err?.message}); recovered ${recovered.profiles.size} profile(s) from backup"
                lastLoadError = msg
                DiagnosticsLog.record("Xray", "lvl=ERROR comp=profiles $msg")
                val stateWithNotice = recovered.copy(loadError = msg)
                synchronized(cacheLock) {
                    cachedDirPath = dirPath
                    cachedState = stateWithNotice
                }
                return stateWithNotice
            }
        }

        val msg = "Corrupt profile store quarantined ($quarantineNote: ${err?.message}); no valid backup available"
        lastLoadError = msg
        DiagnosticsLog.record("Xray", "lvl=ERROR comp=profiles $msg")
        // Do NOT cache empty state on parse failure so the next save cannot silently overwrite profiles.
        synchronized(cacheLock) {
            if (cachedDirPath == dirPath) {
                cachedDirPath = null
                cachedState = null
            }
        }
        return XrayProfileStoreState(loadError = msg)
    }

    fun save(filesDir: File, state: XrayProfileStoreState) {
        cancelPendingPingSave()
        runBlocking {
            saveMutex.withLock {
                saveUnlocked(filesDir, state)
            }
        }
    }

    /**
     * Coalesces ping-only updates with a debounce window and writes atomically without fsync
     * or rewriting `.bak`. Structural saves always go through [save] (atomic + fsync + .bak).
     */
    internal fun savePingOnly(
        filesDir: File,
        state: XrayProfileStoreState,
        debounceMs: Long = PING_SAVE_DEBOUNCE_MS
    ) {
        synchronized(cacheLock) {
            cachedDirPath = filesDir.absolutePath
            cachedState = state
        }
        synchronized(pingSaveLock) {
            pendingPingSaveFuture?.cancel(false)
            pendingPingSaveDir = filesDir
            pendingPingSaveState = state
            pendingPingSaveFuture = pingSaveExecutor.schedule(
                { flushPendingPingSave() },
                debounceMs.coerceAtLeast(0L),
                TimeUnit.MILLISECONDS
            )
        }
    }

    /** Immediately writes any pending coalesced ping-only save (no fsync). */
    fun flushPendingPingSave() {
        val dir: File
        val state: XrayProfileStoreState
        synchronized(pingSaveLock) {
            pendingPingSaveFuture?.cancel(false)
            pendingPingSaveFuture = null
            dir = pendingPingSaveDir ?: return
            state = pendingPingSaveState ?: return
            pendingPingSaveDir = null
            pendingPingSaveState = null
        }
        runBlocking {
            saveMutex.withLock {
                savePingOnlyUnlocked(dir, state)
            }
        }
    }

    private fun savePingOnlyUnlocked(filesDir: File, state: XrayProfileStoreState) {
        filesDir.mkdirs()
        val file = File(filesDir, STORE_FILENAME)
        val payloadBytes = serializeStateToBytes(state)
        writeFileAtomicNoFsync(file, payloadBytes)
        pingSaveDiskWriteCount.incrementAndGet()
    }

    private fun saveUnlocked(filesDir: File, state: XrayProfileStoreState) {
        filesDir.mkdirs()
        val dirPath = filesDir.absolutePath
        val file = File(filesDir, STORE_FILENAME)
        val backupFile = File(filesDir, STORE_BACKUP_FILENAME)
        val payloadBytes = serializeStateToBytes(state)

        // Keep last-good .bak before replacing the primary store.
        if (file.exists()) {
            val existingBytes = runCatching { file.readBytes() }.getOrNull()
            if (existingBytes != null) {
                val isExistingValid = runCatching {
                    JSONObject(String(existingBytes, Charsets.UTF_8))
                }.isSuccess
                if (isExistingValid) {
                    runCatching { writeFileAtomicWithFsync(backupFile, existingBytes) }
                }
            }
        }

        writeFileAtomicWithFsync(file, payloadBytes)
        structuralSaveDiskWriteCount.incrementAndGet()
        synchronized(cacheLock) {
            cachedDirPath = dirPath
            cachedState = state
        }
    }

    private fun serializeStateToBytes(state: XrayProfileStoreState): ByteArray {
        val arr = JSONArray()
        for (p in state.profiles) {
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("protocol", p.protocol)
                put("rawUriOrJson", p.rawUriOrJson)
                if (p.lastPingMs != null) put("lastPingMs", p.lastPingMs)
                if (!p.lastExitIp.isNullOrBlank()) put("lastExitIp", p.lastExitIp)
                if (!p.lastCountry.isNullOrBlank()) put("lastCountry", p.lastCountry)
                if (!p.subscriptionId.isNullOrBlank()) put("subscriptionId", p.subscriptionId)
                if (!p.subscriptionName.isNullOrBlank()) put("subscriptionName", p.subscriptionName)
                if (p.tlsFragmentEnabled) put("tlsFragmentEnabled", true)
                if (p.tlsFragmentFallbackDelay != "500ms") put("tlsFragmentFallbackDelay", p.tlsFragmentFallbackDelay)
                if (p.utlsEnabled) put("utlsEnabled", true)
                if (p.utlsFingerprint != "chrome") put("utlsFingerprint", p.utlsFingerprint)
                if (p.echEnabled) put("echEnabled", true)
                if (p.echConfig.isNotBlank()) put("echConfig", p.echConfig)
                p.dialDesync?.takeIf { it.mode != DialDesyncMode.INHERIT }?.let {
                    put("dialDesync", it.toPersistenceJson())
                }
            })
        }
        val subArr = JSONArray()
        for (s in state.subscriptions) {
            subArr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                if (!s.url.isNullOrBlank()) put("url", s.url)
                s.dialDesync?.takeIf { it.mode != DialDesyncMode.INHERIT }?.let {
                    put("dialDesync", it.toPersistenceJson())
                }
            })
        }
        val root = JSONObject().apply {
            put("activeProfileId", state.activeProfileId ?: "")
            put("profiles", arr)
            if (state.subscriptions.isNotEmpty()) {
                put("subscriptions", subArr)
            }
            if (state.selectedTabId != TAB_ALL_ID) {
                put("selectedTabId", state.selectedTabId)
            }
            if (!state.manualTabName.isNullOrBlank()) {
                put("manualTabName", state.manualTabName)
            }
            if (state.testAllWorkers != DEFAULT_TEST_ALL_WORKERS) {
                put("testAllWorkers", clampWorkerCount(state.testAllWorkers))
            }
            if (state.testerWorkers != ConfigTesterEngine.DEFAULT_WORKERS) {
                put("testerWorkers", ConfigTesterEngine.clampTesterWorkers(state.testerWorkers))
            }
            if (state.testerGcPercent != ConfigTesterEngine.DEFAULT_GC_PERCENT) {
                put("testerGcPercent", ConfigTesterEngine.normalizeGcPercent(state.testerGcPercent))
            }
            state.manualDialDesync?.takeIf { it.mode != DialDesyncMode.INHERIT }?.let {
                put("manualDialDesync", it.toPersistenceJson())
            }
        }
        return root.toString().toByteArray(Charsets.UTF_8)
    }

    fun addProfile(
        filesDir: File,
        rawUriOrJson: String,
        customName: String? = null
    ): Result<XrayProfile> = runCatching {
        val parsed = XrayConfigParser.parse(rawUriOrJson, customName).getOrThrow()
        val profile = XrayProfile(
            id = UUID.randomUUID().toString(),
            name = parsed.name,
            protocol = parsed.protocol,
            rawUriOrJson = rawUriOrJson.trim(),
            tlsFragmentEnabled = parsed.tlsFragmentEnabled,
            tlsFragmentFallbackDelay = parsed.tlsFragmentFallbackDelay,
            utlsEnabled = parsed.utlsEnabled,
            utlsFingerprint = parsed.utlsFingerprint,
            echEnabled = parsed.echEnabled,
            echConfig = parsed.echConfig
        )
        val current = load(filesDir)
        val updated = current.copy(
            activeProfileId = current.activeProfileId ?: profile.id,
            profiles = current.profiles + profile
        )
        save(filesDir, updated)
        profile
    }

    fun addProfilesBulk(
        filesDir: File,
        rawInput: String,
        customName: String? = null
    ): Result<Pair<List<XrayProfile>, Int>> = runCatching {
        val bulk = XrayConfigParser.parseBulk(rawInput, customName)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in input"
        }
        saveParsedBulk(filesDir, bulk)
    }

    fun addSubscriptionPayload(
        filesDir: File,
        rawPayload: String,
        subscriptionId: String? = null,
        subscriptionName: String? = null,
        subscriptionUrl: String? = null
    ): Result<Pair<List<XrayProfile>, Int>> = runCatching {
        val bulk = XrayConfigParser.parseSubscriptionPayload(rawPayload)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in subscription"
        }
        val resolvedSubId = subscriptionId?.takeIf { it.isNotBlank() }
            ?: if (!subscriptionName.isNullOrBlank() || !subscriptionUrl.isNullOrBlank()) {
                UUID.randomUUID().toString()
            } else {
                null
            }
        val resolvedSubName = subscriptionName?.trim()?.takeIf { it.isNotBlank() }
            ?: subscriptionUrl?.let { defaultSubscriptionNameFromUrl(it) }
            ?: if (resolvedSubId != null) "Subscription" else null

        saveParsedBulk(
            filesDir = filesDir,
            bulk = bulk,
            subscriptionId = resolvedSubId,
            subscriptionName = resolvedSubName,
            subscriptionUrl = subscriptionUrl?.trim()?.takeIf { it.isNotBlank() }
        )
    }

    fun replaceSubscriptionProfiles(
        filesDir: File,
        subscriptionId: String,
        rawPayload: String
    ): Result<Pair<List<XrayProfile>, Int>> = runCatching {
        val bulk = XrayConfigParser.parseSubscriptionPayload(rawPayload)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in subscription"
        }
        val current = load(filesDir)
        val subMeta = current.subscriptions.firstOrNull { it.id == subscriptionId }
        val subName = subMeta?.name
            ?: current.profiles.firstOrNull { it.subscriptionId == subscriptionId }?.subscriptionName
            ?: "Subscription"

        val replacementProfiles = bulk.parsedItems.map { (rawLine, parsed) ->
            XrayProfile(
                id = UUID.randomUUID().toString(),
                name = parsed.name,
                protocol = parsed.protocol,
                rawUriOrJson = rawLine,
                subscriptionId = subscriptionId,
                subscriptionName = subName,
                tlsFragmentEnabled = parsed.tlsFragmentEnabled,
                tlsFragmentFallbackDelay = parsed.tlsFragmentFallbackDelay,
                utlsEnabled = parsed.utlsEnabled,
                utlsFingerprint = parsed.utlsFingerprint,
                echEnabled = parsed.echEnabled,
                echConfig = parsed.echConfig
            )
        }
        val keptProfiles = current.profiles.filterNot { it.subscriptionId == subscriptionId }
        val nextProfiles = keptProfiles + replacementProfiles
        val nextActive = if (keptProfiles.any { it.id == current.activeProfileId }) {
            current.activeProfileId
        } else {
            replacementProfiles.firstOrNull()?.id ?: nextProfiles.firstOrNull()?.id
        }
        save(
            filesDir,
            current.copy(
                activeProfileId = nextActive,
                profiles = nextProfiles
            )
        )
        replacementProfiles to bulk.skippedCount
    }

    private fun saveParsedBulk(
        filesDir: File,
        bulk: BulkXrayParseResult,
        subscriptionId: String? = null,
        subscriptionName: String? = null,
        subscriptionUrl: String? = null,
        selectedTabOverride: String? = null
    ): Pair<List<XrayProfile>, Int> {
        val current = load(filesDir)
        val existingRawSet = HashSet<String>(current.profiles.size)
        for (p in current.profiles) {
            if (p.subscriptionId == subscriptionId) {
                existingRawSet.add(p.rawUriOrJson.trim())
            }
        }
        val newProfiles = ArrayList<XrayProfile>(bulk.parsedItems.size)
        var duplicateSkipped = 0
        for ((rawLine, parsed) in bulk.parsedItems) {
            val trimmedLine = rawLine.trim()
            if (!existingRawSet.add(trimmedLine)) {
                duplicateSkipped++
                continue
            }
            newProfiles.add(
                XrayProfile(
                    id = UUID.randomUUID().toString(),
                    name = parsed.name,
                    protocol = parsed.protocol,
                    rawUriOrJson = trimmedLine,
                    subscriptionId = subscriptionId,
                    subscriptionName = subscriptionName,
                    tlsFragmentEnabled = parsed.tlsFragmentEnabled,
                    tlsFragmentFallbackDelay = parsed.tlsFragmentFallbackDelay,
                    utlsEnabled = parsed.utlsEnabled,
                    utlsFingerprint = parsed.utlsFingerprint,
                    echEnabled = parsed.echEnabled,
                    echConfig = parsed.echConfig
                )
            )
        }
        val nextSubs = if (subscriptionId != null && subscriptionName != null) {
            val filtered = current.subscriptions.filterNot { it.id == subscriptionId }
            filtered + XraySubscription(id = subscriptionId, name = subscriptionName, url = subscriptionUrl)
        } else {
            current.subscriptions
        }
        val updated = current.copy(
            activeProfileId = current.activeProfileId ?: newProfiles.firstOrNull()?.id,
            profiles = if (newProfiles.isEmpty()) current.profiles else current.profiles + newProfiles,
            subscriptions = nextSubs,
            selectedTabId = selectedTabOverride ?: current.selectedTabId
        )
        save(filesDir, updated)
        return newProfiles to (bulk.skippedCount + duplicateSkipped)
    }

    suspend fun addProfilesToCardAsync(
        filesDir: File,
        rawInput: String,
        customName: String? = null,
        newCardName: String? = null,
        existingTabId: String? = null
    ): Result<Triple<List<XrayProfile>, Int, String>> = runCatching {
        val bulk = XrayConfigParser.parseBulkParallel(rawInput, customName)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in input"
        }
        withContext(Dispatchers.IO) {
            saveBulkToCard(filesDir, bulk, newCardName, existingTabId)
        }
    }

    suspend fun addSubscriptionPayloadAsync(
        filesDir: File,
        rawPayload: String,
        subscriptionId: String? = null,
        subscriptionName: String? = null,
        subscriptionUrl: String? = null
    ): Result<Pair<List<XrayProfile>, Int>> = runCatching {
        val bulk = XrayConfigParser.parseSubscriptionPayloadParallel(rawPayload)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in subscription"
        }
        val resolvedSubId = subscriptionId?.takeIf { it.isNotBlank() }
            ?: if (!subscriptionName.isNullOrBlank() || !subscriptionUrl.isNullOrBlank()) {
                UUID.randomUUID().toString()
            } else {
                null
            }
        val resolvedSubName = subscriptionName?.trim()?.takeIf { it.isNotBlank() }
            ?: subscriptionUrl?.let { defaultSubscriptionNameFromUrl(it) }
            ?: if (resolvedSubId != null) "Subscription" else null
        withContext(Dispatchers.IO) {
            saveParsedBulk(
                filesDir = filesDir,
                bulk = bulk,
                subscriptionId = resolvedSubId,
                subscriptionName = resolvedSubName,
                subscriptionUrl = subscriptionUrl?.trim()?.takeIf { it.isNotBlank() }
            )
        }
    }

    suspend fun replaceSubscriptionProfilesAsync(
        filesDir: File,
        subscriptionId: String,
        rawPayload: String
    ): Result<Pair<List<XrayProfile>, Int>> = runCatching {
        val bulk = XrayConfigParser.parseSubscriptionPayloadParallel(rawPayload)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in subscription"
        }
        withContext(Dispatchers.IO) {
            replaceParsedSubscription(filesDir, subscriptionId, bulk)
        }
    }

    private fun replaceParsedSubscription(
        filesDir: File,
        subscriptionId: String,
        bulk: BulkXrayParseResult
    ): Pair<List<XrayProfile>, Int> {
        val current = load(filesDir)
        val subMeta = current.subscriptions.firstOrNull { it.id == subscriptionId }
        val subName = subMeta?.name
            ?: current.profiles.firstOrNull { it.subscriptionId == subscriptionId }?.subscriptionName
            ?: "Subscription"

        val replacementProfiles = bulk.parsedItems.map { (rawLine, parsed) ->
            XrayProfile(
                id = UUID.randomUUID().toString(),
                name = parsed.name,
                protocol = parsed.protocol,
                rawUriOrJson = rawLine,
                subscriptionId = subscriptionId,
                subscriptionName = subName,
                tlsFragmentEnabled = parsed.tlsFragmentEnabled,
                tlsFragmentFallbackDelay = parsed.tlsFragmentFallbackDelay,
                utlsEnabled = parsed.utlsEnabled,
                utlsFingerprint = parsed.utlsFingerprint,
                echEnabled = parsed.echEnabled,
                echConfig = parsed.echConfig
            )
        }
        val keptProfiles = current.profiles.filterNot { it.subscriptionId == subscriptionId }
        val nextProfiles = keptProfiles + replacementProfiles
        val nextActive = if (keptProfiles.any { it.id == current.activeProfileId }) {
            current.activeProfileId
        } else {
            replacementProfiles.firstOrNull()?.id ?: nextProfiles.firstOrNull()?.id
        }
        save(
            filesDir,
            current.copy(
                activeProfileId = nextActive,
                profiles = nextProfiles
            )
        )
        return replacementProfiles to bulk.skippedCount
    }

    private fun saveBulkToCard(
        filesDir: File,
        bulk: BulkXrayParseResult,
        newCardName: String?,
        existingTabId: String?
    ): Triple<List<XrayProfile>, Int, String> {
        val cleanNewCard = newCardName?.trim()?.takeIf { it.isNotBlank() }
        return if (cleanNewCard != null) {
            val newCardId = UUID.randomUUID().toString()
            val (imported, skipped) = saveParsedBulk(
                filesDir = filesDir,
                bulk = bulk,
                subscriptionId = newCardId,
                subscriptionName = cleanNewCard,
                subscriptionUrl = null,
                selectedTabOverride = newCardId
            )
            Triple(imported, skipped, newCardId)
        } else if (!existingTabId.isNullOrBlank() && existingTabId != TAB_ALL_ID && existingTabId != TAB_MANUAL_ID) {
            val current = load(filesDir)
            val existingSubName = current.subscriptions.firstOrNull { it.id == existingTabId }?.name
                ?: current.profiles.firstOrNull { it.subscriptionId == existingTabId }?.subscriptionName
                ?: "Card"
            val (imported, skipped) = saveParsedBulk(
                filesDir = filesDir,
                bulk = bulk,
                subscriptionId = existingTabId,
                subscriptionName = existingSubName,
                subscriptionUrl = current.subscriptions.firstOrNull { it.id == existingTabId }?.url
            )
            Triple(imported, skipped, existingTabId)
        } else {
            val (imported, skipped) = saveParsedBulk(filesDir = filesDir, bulk = bulk)
            Triple(imported, skipped, TAB_MANUAL_ID)
        }
    }

    fun addProfilesToCard(
        filesDir: File,
        rawInput: String,
        customName: String? = null,
        newCardName: String? = null,
        existingTabId: String? = null
    ): Result<Triple<List<XrayProfile>, Int, String>> = runCatching {
        val bulk = XrayConfigParser.parseBulk(rawInput, customName)
        require(bulk.parsedItems.isNotEmpty()) {
            bulk.firstError ?: "No valid Xray profiles found in input"
        }
        saveBulkToCard(filesDir, bulk, newCardName, existingTabId)
    }

    fun renameGroup(
        filesDir: File,
        tabId: String,
        newName: String
    ): Result<XrayProfileStoreState> = runCatching {
        val trimmed = newName.trim()
        require(trimmed.isNotBlank()) { "Card name cannot be empty" }
        require(tabId != TAB_ALL_ID) { "The All tab cannot be renamed" }
        val current = load(filesDir)
        val updated = if (tabId == TAB_MANUAL_ID) {
            current.copy(manualTabName = trimmed)
        } else {
            val hasSub = current.subscriptions.any { it.id == tabId } ||
                current.profiles.any { it.subscriptionId == tabId }
            require(hasSub) { "Card not found" }
            val nextSubs = if (current.subscriptions.any { it.id == tabId }) {
                current.subscriptions.map { sub ->
                    if (sub.id == tabId) sub.copy(name = trimmed) else sub
                }
            } else {
                current.subscriptions + XraySubscription(id = tabId, name = trimmed)
            }
            val nextProfiles = current.profiles.map { profile ->
                if (profile.subscriptionId == tabId) profile.copy(subscriptionName = trimmed) else profile
            }
            current.copy(profiles = nextProfiles, subscriptions = nextSubs)
        }
        save(filesDir, updated)
        updated
    }

    fun setSelectedTab(filesDir: File, tabId: String): XrayProfileStoreState {
        val current = load(filesDir)
        val resolved = tabId.takeIf { it.isNotBlank() } ?: TAB_ALL_ID
        if (current.selectedTabId == resolved) return current
        val updated = current.copy(selectedTabId = resolved)
        save(filesDir, updated)
        return updated
    }

    fun setTestAllWorkers(filesDir: File, workers: Int): XrayProfileStoreState {
        val clamped = clampWorkerCount(workers)
        val current = load(filesDir)
        if (current.testAllWorkers == clamped) return current
        val updated = current.copy(testAllWorkers = clamped)
        save(filesDir, updated)
        return updated
    }

    fun setTesterWorkers(filesDir: File, workers: Int): XrayProfileStoreState {
        val clamped = ConfigTesterEngine.clampTesterWorkers(workers)
        val current = load(filesDir)
        if (current.testerWorkers == clamped) return current
        val updated = current.copy(testerWorkers = clamped)
        save(filesDir, updated)
        return updated
    }

    fun setTesterGcPercent(filesDir: File, gcPercent: Int): XrayProfileStoreState {
        val normalized = ConfigTesterEngine.normalizeGcPercent(gcPercent)
        val current = load(filesDir)
        if (current.testerGcPercent == normalized) return current
        val updated = current.copy(testerGcPercent = normalized)
        save(filesDir, updated)
        return updated
    }

    fun findActiveProfileIndex(profiles: List<XrayProfile>, activeProfileId: String?): Int {
        if (profiles.isEmpty()) return -1
        if (activeProfileId.isNullOrBlank()) return 0
        return profiles.indexOfFirst { it.id == activeProfileId }
    }

    fun filterProfilesByTab(profiles: List<XrayProfile>, tabId: String): List<XrayProfile> = when (tabId) {
        TAB_ALL_ID -> profiles
        TAB_MANUAL_ID -> profiles.filter { it.subscriptionId.isNullOrBlank() }
        else -> profiles.filter { it.subscriptionId == tabId }
    }

    fun matchesSearchFilter(
        profile: XrayProfile,
        query: String,
        aliveOnly: Boolean,
        host: String = ""
    ): Boolean {
        if (aliveOnly && !isHealthyLatency(profile.lastPingMs)) return false
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return profile.name.contains(trimmed, ignoreCase = true) ||
            profile.protocol.contains(trimmed, ignoreCase = true) ||
            (host.isNotEmpty() && host.contains(trimmed, ignoreCase = true))
    }

    fun filterProfiles(
        profiles: List<XrayProfile>,
        tabId: String,
        query: String = "",
        aliveOnly: Boolean = false,
        hostProvider: (XrayProfile) -> String = { "" }
    ): List<XrayProfile> {
        val inTab = filterProfilesByTab(profiles, tabId)
        val trimmed = query.trim()
        if (trimmed.isEmpty() && !aliveOnly) return inTab
        return inTab.filter { p ->
            matchesSearchFilter(
                profile = p,
                query = trimmed,
                aliveOnly = aliveOnly,
                host = if (trimmed.isNotEmpty()) hostProvider(p) else ""
            )
        }
    }

    fun filterProfilesForTestAll(profiles: List<XrayProfile>, selectedTabId: String): List<XrayProfile> =
        filterProfilesByTab(profiles, selectedTabId)

    fun extractSubscriptions(state: XrayProfileStoreState): List<XraySubscription> {
        val fromProfiles = linkedMapOf<String, XraySubscription>()
        state.subscriptions.forEach { sub ->
            if (state.profiles.any { it.subscriptionId == sub.id }) {
                fromProfiles[sub.id] = sub
            }
        }
        state.profiles.forEach { p ->
            val sid = p.subscriptionId?.takeIf { it.isNotBlank() } ?: return@forEach
            if (!fromProfiles.containsKey(sid)) {
                fromProfiles[sid] = XraySubscription(
                    id = sid,
                    name = p.subscriptionName?.takeIf { it.isNotBlank() } ?: "Subscription"
                )
            }
        }
        return fromProfiles.values.toList()
    }

    fun defaultSubscriptionNameFromUrl(url: String): String {
        val host = runCatching { java.net.URL(url.trim()).host.orEmpty() }.getOrDefault("")
        val clean = host.removePrefix("www.").trim()
        return clean.ifBlank { "Subscription" }
    }

    fun updateProfile(
        filesDir: File,
        profileId: String,
        rawUriOrJson: String,
        customName: String? = null
    ): Result<XrayProfile> = runCatching {
        val trimmedRaw = rawUriOrJson.trim()
        val parsed = XrayConfigParser.parse(trimmedRaw, customName).getOrThrow()
        val current = load(filesDir)
        var updatedProfile: XrayProfile? = null
        val updatedList = current.profiles.map { existing ->
            if (existing.id == profileId) {
                val uriChanged = existing.rawUriOrJson.trim() != trimmedRaw
                val next = existing.copy(
                    name = parsed.name,
                    protocol = parsed.protocol,
                    rawUriOrJson = trimmedRaw,
                    lastPingMs = if (uriChanged) null else existing.lastPingMs,
                    lastExitIp = if (uriChanged) null else existing.lastExitIp,
                    lastCountry = if (uriChanged) null else existing.lastCountry,
                    tlsFragmentEnabled = if (uriChanged) parsed.tlsFragmentEnabled else existing.tlsFragmentEnabled,
                    tlsFragmentFallbackDelay = if (uriChanged) parsed.tlsFragmentFallbackDelay else existing.tlsFragmentFallbackDelay,
                    utlsEnabled = if (uriChanged) parsed.utlsEnabled else existing.utlsEnabled,
                    utlsFingerprint = if (uriChanged) parsed.utlsFingerprint else existing.utlsFingerprint,
                    echEnabled = if (uriChanged) parsed.echEnabled else existing.echEnabled,
                    echConfig = if (uriChanged) parsed.echConfig else existing.echConfig
                )
                updatedProfile = next
                next
            } else {
                existing
            }
        }
        val resultProfile = updatedProfile ?: throw IllegalArgumentException("Profile not found")
        save(filesDir, current.copy(profiles = updatedList))
        resultProfile
    }

    fun updateProfileDialDesync(
        filesDir: File,
        profileId: String,
        dialDesync: DialDesyncConfig?
    ): Result<XrayProfile> = runCatching {
        val normalized = dialDesync?.takeIf { it.mode != DialDesyncMode.INHERIT }
        val current = load(filesDir)
        var updatedProfile: XrayProfile? = null
        val updatedList = current.profiles.map { existing ->
            if (existing.id == profileId) {
                val next = existing.copy(dialDesync = normalized)
                updatedProfile = next
                next
            } else {
                existing
            }
        }
        val resultProfile = updatedProfile ?: throw IllegalArgumentException("Profile not found")
        save(filesDir, current.copy(profiles = updatedList))
        resultProfile
    }

    fun updateCardDialDesync(
        filesDir: File,
        tabId: String,
        dialDesync: DialDesyncConfig?
    ): Result<XrayProfileStoreState> = runCatching {
        require(tabId != TAB_ALL_ID) { "Select a specific card tab to set a card override" }
        val normalized = dialDesync?.takeIf { it.mode != DialDesyncMode.INHERIT }
        val current = load(filesDir)
        val updated = if (tabId == TAB_MANUAL_ID) {
            current.copy(manualDialDesync = normalized)
        } else {
            val hasSub = current.subscriptions.any { it.id == tabId } ||
                current.profiles.any { it.subscriptionId == tabId }
            require(hasSub) { "Card not found" }
            val nextSubs = if (current.subscriptions.any { it.id == tabId }) {
                current.subscriptions.map { sub ->
                    if (sub.id == tabId) sub.copy(dialDesync = normalized) else sub
                }
            } else {
                val name = current.profiles.firstOrNull { it.subscriptionId == tabId }?.subscriptionName
                    ?: "Card"
                current.subscriptions + XraySubscription(id = tabId, name = name, dialDesync = normalized)
            }
            current.copy(subscriptions = nextSubs)
        }
        save(filesDir, updated)
        updated
    }

    fun getCardDialDesync(state: XrayProfileStoreState, tabId: String): DialDesyncConfig? = when (tabId) {
        TAB_ALL_ID -> null
        TAB_MANUAL_ID -> state.manualDialDesync
        else -> state.subscriptions.firstOrNull { it.id == tabId }?.dialDesync
    }

    fun resolveEffectiveDialDesync(
        state: XrayProfileStoreState,
        profile: XrayProfile?,
        globalDefault: DialDesyncConfig = DialDesyncConfig.DEFAULT_OFF
    ): DialDesyncConfig {
        val cardOverride = if (profile == null) {
            null
        } else if (profile.subscriptionId.isNullOrBlank()) {
            state.manualDialDesync
        } else {
            state.subscriptions.firstOrNull { it.id == profile.subscriptionId }?.dialDesync
        }
        return DialDesyncConfig.resolveEffective(
            configOverride = profile?.dialDesync,
            cardOverride = cardOverride,
            globalDefault = globalDefault
        )
    }

    fun sortProfilesByPing(
        filesDir: File,
        tabId: String = TAB_ALL_ID,
        failedIds: Set<String> = emptySet()
    ): XrayProfileStoreState {
        val current = load(filesDir)
        val sorted = sortProfilesBySpeedInTab(current.profiles, tabId, failedIds)
        val updated = current.copy(profiles = sorted)
        save(filesDir, updated)
        return updated
    }

    fun deleteProfile(filesDir: File, profileId: String): XrayProfileStoreState =
        deleteProfiles(filesDir, setOf(profileId))

    fun restoreProfile(
        filesDir: File,
        profile: XrayProfile,
        index: Int = -1,
        restoreAsActive: Boolean = false
    ): XrayProfileStoreState {
        val current = load(filesDir)
        if (current.profiles.any { it.id == profile.id }) {
            val nextActive = if (restoreAsActive) profile.id else current.activeProfileId
            return if (nextActive == current.activeProfileId) {
                current
            } else {
                current.copy(activeProfileId = nextActive).also { save(filesDir, it) }
            }
        }
        val restored = ArrayList<XrayProfile>(current.profiles.size + 1)
        restored.addAll(current.profiles)
        val insertAt = if (index < 0) restored.size else index.coerceIn(0, restored.size)
        restored.add(insertAt, profile)
        val nextActive = if (restoreAsActive || current.activeProfileId == null) {
            profile.id
        } else {
            current.activeProfileId
        }
        val updated = current.copy(activeProfileId = nextActive, profiles = restored)
        save(filesDir, updated)
        return updated
    }

    fun deleteProfiles(filesDir: File, profileIds: Set<String>): XrayProfileStoreState {
        val current = load(filesDir)
        if (profileIds.isEmpty()) return current
        val remaining = current.profiles.filterNot { it.id in profileIds }
        if (remaining.size == current.profiles.size) return current
        val nextActive = if (current.activeProfileId != null && current.activeProfileId in profileIds) {
            remaining.firstOrNull()?.id
        } else {
            current.activeProfileId
        }
        val updated = current.copy(activeProfileId = nextActive, profiles = remaining)
        save(filesDir, updated)
        return updated
    }

    fun setActiveProfile(filesDir: File, profileId: String): XrayProfileStoreState {
        val current = load(filesDir)
        val exists = current.profiles.any { it.id == profileId }
        val updated = if (exists) current.copy(activeProfileId = profileId) else current
        save(filesDir, updated)
        return updated
    }

    fun updateTestResult(
        filesDir: File,
        profileId: String,
        pingMs: Long?,
        exitIp: String?,
        country: String?
    ): XrayProfileStoreState {
        val current = load(filesDir)
        val updatedList = current.profiles.map { p ->
            if (p.id == profileId) {
                p.copy(
                    lastPingMs = pingMs,
                    lastExitIp = exitIp,
                    lastCountry = country
                )
            } else {
                p
            }
        }
        val updated = current.copy(profiles = updatedList)
        savePingOnly(filesDir, updated)
        return updated
    }

    /**
     * Persists a batch of test results with coalesced debounced atomic write (no fsync).
     */
    fun batchUpdateTestResults(
        filesDir: File,
        results: Map<String, Triple<Long?, String?, String?>>
    ): XrayProfileStoreState {
        val current = load(filesDir)
        if (results.isEmpty()) return current
        val updatedList = current.profiles.map { p ->
            val res = results[p.id] ?: return@map p
            p.copy(
                lastPingMs = res.first,
                lastExitIp = res.second ?: p.lastExitIp,
                lastCountry = res.third ?: p.lastCountry
            )
        }
        val updated = current.copy(profiles = updatedList)
        savePingOnly(filesDir, updated)
        return updated
    }

    /**
     * Removes dead profiles (failed/timed-out) and duplicate raw configs in the active tab
     * using O(1) HashSet lookup, persisting in one atomic save.
     */
    fun removeDeadAndDuplicateProfiles(
        filesDir: File,
        tabId: String,
        deadIds: Set<String>
    ): Pair<XrayProfileStoreState, Int> {
        val current = load(filesDir)
        val seenRaw = HashSet<String>(current.profiles.size)
        val kept = ArrayList<XrayProfile>(current.profiles.size)
        var removedCount = 0
        for (p in current.profiles) {
            val inScope = when (tabId) {
                TAB_ALL_ID -> true
                TAB_MANUAL_ID -> p.subscriptionId.isNullOrBlank()
                else -> p.subscriptionId == tabId
            }
            if (!inScope) {
                kept.add(p)
                continue
            }
            if (deadIds.contains(p.id)) {
                removedCount++
                continue
            }
            val normalized = p.rawUriOrJson.trim()
            if (!seenRaw.add(normalized)) {
                removedCount++
                continue
            }
            kept.add(p)
        }
        if (removedCount == 0) return current to 0
        val nextActive = if (kept.any { it.id == current.activeProfileId }) {
            current.activeProfileId
        } else {
            kept.firstOrNull()?.id
        }
        val updated = current.copy(activeProfileId = nextActive, profiles = kept)
        save(filesDir, updated)
        return updated to removedCount
    }

    fun deleteCard(filesDir: File, tabId: String): XrayProfileStoreState {
        val current = load(filesDir)
        if (tabId == TAB_ALL_ID) return current
        val remainingProfiles = when (tabId) {
            TAB_MANUAL_ID -> current.profiles.filterNot { it.subscriptionId.isNullOrBlank() }
            else -> current.profiles.filterNot { it.subscriptionId == tabId }
        }
        val remainingSubs = if (tabId == TAB_MANUAL_ID) {
            current.subscriptions
        } else {
            current.subscriptions.filterNot { it.id == tabId }
        }
        val nextActive = if (remainingProfiles.any { it.id == current.activeProfileId }) {
            current.activeProfileId
        } else {
            remainingProfiles.firstOrNull()?.id
        }
        val updated = current.copy(
            activeProfileId = nextActive,
            profiles = remainingProfiles,
            subscriptions = remainingSubs,
            selectedTabId = TAB_ALL_ID
        )
        save(filesDir, updated)
        return updated
    }

    /**
     * Formats all saved profiles as newline-separated URIs (or compacted single-line JSON)
     * suitable for clipboard/file export and round-trip import via [addProfilesBulk].
     */
    fun exportAllUris(profiles: List<XrayProfile>): String {
        return profiles.mapNotNull { profile ->
            val raw = profile.rawUriOrJson.trim()
            if (raw.isEmpty()) {
                null
            } else if (raw.startsWith("{")) {
                runCatching { JSONObject(raw).toString() }
                    .getOrDefault(raw.replace(Regex("\\s+"), " ").trim())
            } else {
                raw
            }
        }.joinToString("\n")
    }
}

package io.aethervpn.android.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.aethervpn.android.R
import io.aethervpn.android.core.DpiEvasionTuningParams
import io.aethervpn.android.core.SingBoxBlockQuicMode
import io.aethervpn.android.core.SingBoxProfileRepository
import io.aethervpn.android.core.SingBoxRuleSetManager
import io.aethervpn.android.core.SingBoxTuningPreset
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnStateStore
import io.aethervpn.android.databinding.ActivitySingboxTuningBinding
import io.aethervpn.android.vpn.AetherVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Material 3 Xray Engine & Tuning Lab screen for configuring
 * Xray Go runtime caps, DNS/routing, and dialer/logging controls.
 */
class SingBoxTuningActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySingboxTuningBinding

    @Volatile
    private var isBindingUi = false

    @Volatile
    private var cachedConfig: VpnConfig? = null

    private var activeSnackbar: Snackbar? = null
    private var bypassDomainsDebounceJob: Job? = null
    private var tlsFragmentDelayDebounceJob: Job? = null
    private var echConfigDebounceJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySingboxTuningBinding.inflate(layoutInflater)
        setContentView(binding.root)

        EdgeToEdgeHelper.apply(
            activity = this,
            rootView = binding.singBoxTuningRoot,
            topBarView = binding.toolbarSingBoxTuning,
            bottomContentView = binding.scrollSingBoxTuning
        )

        binding.toolbarSingBoxTuning.setNavigationOnClickListener { finish() }
        binding.btnResetSingBoxDefaults.setOnClickListener {
            lifecycleScope.launch {
                val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@SingBoxTuningActivity) }
                val reset = base.resetSingBoxTuningDefaults()
                withContext(Dispatchers.IO) {
                    SingBoxProfileRepository.updateRuleSetTuning(
                        filesDir = filesDir,
                        adBlockSrsEnabled = false,
                        bypassDomesticLanEnabled = false
                    )
                }
                persistConfigAsync(reset)
                bindConfigToUi(reset)
                bindRuleSetUi(adBlockSrsEnabled = false, bypassDomesticLanEnabled = false)
            }
        }

        setupTabs()
        setupListeners()

        lifecycleScope.launch {
            val (cfg, repoState, cacheStatus) = withContext(Dispatchers.IO) {
                Triple(
                    VpnConfig.load(this@SingBoxTuningActivity),
                    SingBoxProfileRepository.load(filesDir),
                    SingBoxRuleSetManager.getCacheStatus(this@SingBoxTuningActivity)
                )
            }
            cachedConfig = cfg
            bindConfigToUi(cfg)
            bindRuleSetUi(
                adBlockSrsEnabled = repoState.adBlockSrsEnabled,
                bypassDomesticLanEnabled = repoState.bypassDomesticLanEnabled,
                cacheStatus = cacheStatus
            )
        }
    }

    private fun setupTabs() {
        binding.tabLayoutSingBoxTuning.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                val isCoreTab = (tab?.position ?: 0) == 0
                binding.layoutSectionCoreEngine.visibility = if (isCoreTab) View.VISIBLE else View.GONE
                binding.cardSbEngineDialerLogging.visibility = if (isCoreTab) View.VISIBLE else View.GONE
                binding.layoutSectionConfigRouting.visibility = if (isCoreTab) View.GONE else View.VISIBLE
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })
    }

    private fun setupListeners() {
        binding.chipGroupSbPreset.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val preset = when (checkedIds.firstOrNull()) {
                R.id.chipSbPresetEco -> SingBoxTuningPreset.ECO
                R.id.chipSbPresetBalanced -> SingBoxTuningPreset.BALANCED
                R.id.chipSbPresetTurbo -> SingBoxTuningPreset.TURBO
                else -> SingBoxTuningPreset.CUSTOM
            }
            if (preset != SingBoxTuningPreset.CUSTOM) {
                lifecycleScope.launch {
                    val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@SingBoxTuningActivity) }
                    val updated = base.applySingBoxTuningPreset(preset)
                    if (updated != base) {
                        persistConfigAsync(updated)
                        bindConfigToUi(updated)
                    }
                }
            }
        }

        binding.chipGroupSbGoMem.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val mem = when (checkedIds.firstOrNull()) {
                R.id.chipSbGoMem24 -> "24MiB"
                R.id.chipSbGoMem32 -> "32MiB"
                R.id.chipSbGoMem48 -> "48MiB"
                R.id.chipSbGoMem64 -> "64MiB"
                R.id.chipSbGoMemAuto -> "Auto"
                else -> "96MiB"
            }
            updateConfig { it.copy(sbGoMemLimit = mem) }
        }

        binding.chipGroupSbGoProcs.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val procs = when (checkedIds.firstOrNull()) {
                R.id.chipSbGoProcs1 -> "1"
                R.id.chipSbGoProcs4 -> "4"
                R.id.chipSbGoProcsAuto -> "Auto"
                else -> "2"
            }
            updateConfig { it.copy(sbGoMaxProcs = procs) }
        }

        binding.chipGroupSbGoGc.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val gc = when (checkedIds.firstOrNull()) {
                R.id.chipSbGoGc25 -> "25"
                R.id.chipSbGoGc100 -> "100"
                else -> "50"
            }
            updateConfig { it.copy(sbGoGc = gc) }
        }

        binding.chipGroupSbRemoteDns.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val remote = when (checkedIds.firstOrNull()) {
                R.id.chipSbRemoteDnsCfDoh -> "https://1.1.1.1/dns-query"
                R.id.chipSbRemoteDnsGoogleDoh -> "https://8.8.8.8/dns-query"
                R.id.chipSbRemoteDnsGoogleUdp -> "8.8.8.8"
                R.id.chipSbRemoteDnsQuad9Udp -> "9.9.9.9"
                else -> "1.1.1.1"
            }
            updateConfig { it.copy(sbRemoteDns = remote) }
        }

        binding.chipGroupSbDirectDns.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val direct = when (checkedIds.firstOrNull()) {
                R.id.chipSbDirectDnsGoogle -> "8.8.8.8"
                R.id.chipSbDirectDnsAli -> "223.5.5.5"
                else -> "1.1.1.1"
            }
            updateConfig { it.copy(sbDirectDns = direct) }
        }

        binding.chipGroupSbDnsStrategy.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val strategy = when (checkedIds.firstOrNull()) {
                R.id.chipSbDnsV4Only -> "ipv4_only"
                R.id.chipSbDnsPreferV6 -> "prefer_ipv6"
                else -> "prefer_ipv4"
            }
            updateConfig { it.copy(sbDnsStrategy = strategy) }
        }

        binding.switchSbSniff.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbSniffEnabled = isChecked) }
        }

        binding.chipGroupSbBlockQuic.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipSbQuicAlways -> SingBoxBlockQuicMode.ALWAYS
                R.id.chipSbQuicOff -> SingBoxBlockQuicMode.OFF
                else -> SingBoxBlockQuicMode.AUTO_TCP_OUTBOUNDS
            }
            updateConfig { it.copy(sbBlockQuic = mode) }
        }

        binding.switchSbBypassPrivateIp.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbBypassPrivateIp = isChecked) }
        }

        binding.switchSbBypassIrDomains.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbBypassIrDomains = isChecked) }
        }

        binding.switchSbAdBlockSrs.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateRuleSetTuning(adBlockSrsEnabled = isChecked)
        }

        binding.switchSbBypassDomesticLan.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateRuleSetTuning(bypassDomesticLanEnabled = isChecked)
        }

        binding.btnSbClearRuleSetCache.setOnClickListener {
            lifecycleScope.launch {
                val status = withContext(Dispatchers.IO) {
                    SingBoxRuleSetManager.clearCache(this@SingBoxTuningActivity)
                    SingBoxRuleSetManager.getCacheStatus(this@SingBoxTuningActivity)
                }
                binding.tvSbRuleSetCacheStatus.text = status
                Snackbar.make(
                    binding.singBoxTuningRoot,
                    "Rule-set cache cleared; will refresh on next connect",
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }

        binding.etSbCustomBypassDomains.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isBindingUi) return
                val nextValue = s?.toString()?.trim().orEmpty()
                bypassDomainsDebounceJob?.cancel()
                bypassDomainsDebounceJob = lifecycleScope.launch {
                    delay(450L)
                    updateConfig { it.copy(sbCustomBypassDomains = nextValue) }
                }
            }
        })

        binding.chipGroupSbConnectTimeout.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val timeoutSec = when (checkedIds.firstOrNull()) {
                R.id.chipSbTimeout5s -> 5
                R.id.chipSbTimeout15s -> 15
                else -> 10
            }
            updateConfig { it.copy(sbConnectTimeoutSec = timeoutSec) }
        }

        binding.switchSbTcpFastOpen.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbTcpFastOpen = isChecked) }
        }

        binding.switchSbMultiplex.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbMultiplexEnabled = isChecked) }
        }

        binding.switchSbTlsFragment.setOnCheckedChangeListener { _, isChecked ->
            binding.tilSbTlsFragmentDelay.isEnabled = isChecked
            binding.etSbTlsFragmentDelay.isEnabled = isChecked
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbTlsFragment = isChecked) }
        }

        binding.etSbTlsFragmentDelay.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isBindingUi) return
                val nextValue = s?.toString()?.trim().orEmpty().ifBlank { "500ms" }
                tlsFragmentDelayDebounceJob?.cancel()
                tlsFragmentDelayDebounceJob = lifecycleScope.launch {
                    delay(450L)
                    updateConfig { it.copy(sbTlsFragmentFallbackDelay = nextValue) }
                }
            }
        })

        val utlsAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            VpnConfig.UTLS_FINGERPRINTS
        )
        binding.actvSbUtlsFingerprint.setAdapter(utlsAdapter)
        binding.actvSbUtlsFingerprint.setOnItemClickListener { _, _, position, _ ->
            if (isBindingUi) return@setOnItemClickListener
            val selected = VpnConfig.UTLS_FINGERPRINTS.getOrElse(position) { "chrome" }
            updateConfig { it.copy(sbUtlsFingerprint = selected) }
        }

        binding.switchSbUtls.setOnCheckedChangeListener { _, isChecked ->
            binding.tilSbUtlsFingerprint.isEnabled = isChecked
            binding.actvSbUtlsFingerprint.isEnabled = isChecked
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbUtlsEnabled = isChecked) }
        }

        binding.switchSbEch.setOnCheckedChangeListener { _, isChecked ->
            binding.tilSbEchConfig.isEnabled = isChecked
            binding.etSbEchConfig.isEnabled = isChecked
            if (isBindingUi) return@setOnCheckedChangeListener
            updateConfig { it.copy(sbEchEnabled = isChecked) }
        }

        binding.etSbEchConfig.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isBindingUi) return
                val nextValue = s?.toString()?.trim().orEmpty()
                echConfigDebounceJob?.cancel()
                echConfigDebounceJob = lifecycleScope.launch {
                    delay(450L)
                    updateConfig { it.copy(sbEchConfig = nextValue) }
                }
            }
        })

        binding.chipGroupSbLogLevel.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val level = when (checkedIds.firstOrNull()) {
                R.id.chipSbLogError -> "error"
                R.id.chipSbLogInfo -> "info"
                R.id.chipSbLogDebug -> "debug"
                else -> "warn"
            }
            updateConfig { it.copy(sbLogLevel = level) }
        }

        binding.layoutSbDpiDebugTuning.setOnClickListener {
            showDpiDebugTuningDialog()
        }

        binding.layoutSbSpeedTestUrl.setOnClickListener {
            showSpeedTestUrlDialog()
        }
    }

    private fun showDpiDebugTuningDialog() {
        val current = (cachedConfig ?: VpnConfig()).dpiEvasionTuningParams()
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()

        val scroll = android.widget.ScrollView(this)
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }
        scroll.addView(container)

        fun addIntField(label: String, value: Int, range: IntRange): TextInputEditText {
            val til = TextInputLayout(this).apply {
                hint = "$label (${range.first}..${range.last})"
                setPadding(0, (4 * density).toInt(), 0, 0)
            }
            val et = TextInputEditText(this).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                maxLines = 1
                setText(value.toString())
            }
            til.addView(et)
            container.addView(til)
            return et
        }

        val etSettleFloor = addIntField("Settle floor (ms)", current.settleFloorMs, DpiEvasionTuningParams.SETTLE_FLOOR_MS_RANGE)
        val etSettleRttPct = addIntField("Settle RTT multiplier (%)", current.settleRttPct, DpiEvasionTuningParams.SETTLE_RTT_PCT_RANGE)
        val etBurstRx = addIntField("worked() burst RX (bytes)", current.burstRxBytes, DpiEvasionTuningParams.BURST_RX_RANGE)
        val etBurstTx = addIntField("worked() burst TX (bytes)", current.burstTxBytes, DpiEvasionTuningParams.BURST_TX_RANGE)
        val etSustRx = addIntField("worked() sustained RX (bytes)", current.sustainedRxBytes, DpiEvasionTuningParams.SUSTAINED_RX_RANGE)
        val etSustTx = addIntField("worked() sustained TX (bytes)", current.sustainedTxBytes, DpiEvasionTuningParams.SUSTAINED_TX_RANGE)
        val etPrewarmMax = addIntField("Prewarm max per key", current.prewarmMaxPerKey, DpiEvasionTuningParams.PREWARM_MAX_RANGE)
        val etPrewarmIdle = addIntField("Prewarm idle TTL (s)", current.prewarmIdleSecs, DpiEvasionTuningParams.PREWARM_IDLE_SECS_RANGE)

        val strategyLabel = android.widget.TextView(this).apply {
            text = "Force strategy (debug)"
            setPadding(0, (10 * density).toInt(), 0, (4 * density).toInt())
        }
        container.addView(strategyLabel)
        val strategyGroup = com.google.android.material.chip.ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        var chosenStrategy = DpiEvasionTuningParams.normalizeForceStrategy(current.forceStrategy)
        val idToStrategy = mutableMapOf<Int, String>()
        var initialCheckedId = View.NO_ID
        val strategyChips = listOf("auto" to "Auto", "decoy" to "Decoy", "shard" to "Shard").map { (valKey, label) ->
            val chip = com.google.android.material.chip.Chip(this).apply {
                id = View.generateViewId()
                text = label
                tag = valKey
                isCheckable = true
                isClickable = true
                setOnClickListener { chosenStrategy = valKey }
            }
            idToStrategy[chip.id] = valKey
            if (chosenStrategy == valKey) {
                initialCheckedId = chip.id
            }
            strategyGroup.addView(chip)
            chip
        }
        if (initialCheckedId != View.NO_ID) {
            strategyGroup.check(initialCheckedId)
        } else {
            strategyGroup.check(strategyChips.first().id)
            chosenStrategy = DpiEvasionTuningParams.DEFAULT_FORCE_STRATEGY
        }
        strategyGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val cid = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            idToStrategy[cid]?.let { chosenStrategy = it }
        }
        container.addView(strategyGroup)

        val etShardChunkMin = addIntField("Shard chunk min (B)", current.shardChunkMin, DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE)
        val etShardChunkMax = addIntField("Shard chunk max (B)", current.shardChunkMax, DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE.first..DpiEvasionTuningParams.SHARD_CHUNK_MAX_HI)
        val etShardDelayMin = addIntField("Shard delay min (ms)", current.shardDelayMinMs, DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE)
        val etShardDelayMax = addIntField("Shard delay max (ms)", current.shardDelayMaxMs, DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE.first..DpiEvasionTuningParams.SHARD_DELAY_MAX_HI_MS)
        val etShardBudget = addIntField("Shard pacing budget (ms)", current.shardBudgetMs, DpiEvasionTuningParams.SHARD_BUDGET_MS_RANGE)
        val etShardMaxSegs = addIntField("Shard max segments", current.shardMaxSegments, DpiEvasionTuningParams.SHARD_MAX_SEGMENTS_RANGE)

        fun readOr(et: TextInputEditText, fallback: Int): Int =
            et.text?.toString()?.trim()?.toIntOrNull() ?: fallback

        MaterialAlertDialogBuilder(this)
            .setTitle("DPI Evasion Debug Tuning")
            .setMessage("No-build numeric tuning sent via sockopt.dpiEvasion. Invalid or blank fields keep their current value; out-of-range values are clamped in Go. Debug logs print effective values once per connection.")
            .setView(scroll)
            .setNegativeButton(R.string.action_cancel, null)
            .setNeutralButton("Reset Defaults") { _, _ ->
                val d = DpiEvasionTuningParams.DEFAULT
                val base = cachedConfig ?: VpnConfig.load(applicationContext)
                val next = base.copy(
                    sbDpiSettleFloorMs = d.settleFloorMs,
                    sbDpiSettleRttPct = d.settleRttPct,
                    sbDpiBurstRxBytes = d.burstRxBytes,
                    sbDpiBurstTxBytes = d.burstTxBytes,
                    sbDpiSustainedRxBytes = d.sustainedRxBytes,
                    sbDpiSustainedTxBytes = d.sustainedTxBytes,
                    sbDpiPrewarmMaxPerKey = d.prewarmMaxPerKey,
                    sbDpiPrewarmIdleSecs = d.prewarmIdleSecs,
                    sbDpiForceStrategy = d.forceStrategy,
                    sbDpiShardChunkMin = d.shardChunkMin,
                    sbDpiShardChunkMax = d.shardChunkMax,
                    sbDpiShardDelayMinMs = d.shardDelayMinMs,
                    sbDpiShardDelayMaxMs = d.shardDelayMaxMs,
                    sbDpiShardBudgetMs = d.shardBudgetMs,
                    sbDpiShardMaxSegments = d.shardMaxSegments
                )
                cachedConfig = next
                VpnConfig.save(applicationContext, next)
                binding.tvSbAutoSaveStatus.text = "Saved"
                binding.tvSbDpiDebugTuningSummary.text = d.summaryLabel()
                syncPresetHighlight(next)
                notifyReconnectIfVpnActive()
            }
            .setPositiveButton(R.string.action_save) { _, _ ->
                val checkedId = strategyGroup.checkedChipId
                val finalStrategy = idToStrategy[checkedId]
                    ?: strategyChips.firstOrNull { it.isChecked }?.tag as? String
                    ?: chosenStrategy
                val updated = DpiEvasionTuningParams(
                    settleFloorMs = readOr(etSettleFloor, current.settleFloorMs),
                    settleRttPct = readOr(etSettleRttPct, current.settleRttPct),
                    burstRxBytes = readOr(etBurstRx, current.burstRxBytes),
                    burstTxBytes = readOr(etBurstTx, current.burstTxBytes),
                    sustainedRxBytes = readOr(etSustRx, current.sustainedRxBytes),
                    sustainedTxBytes = readOr(etSustTx, current.sustainedTxBytes),
                    prewarmMaxPerKey = readOr(etPrewarmMax, current.prewarmMaxPerKey),
                    prewarmIdleSecs = readOr(etPrewarmIdle, current.prewarmIdleSecs),
                    forceStrategy = finalStrategy,
                    shardChunkMin = readOr(etShardChunkMin, current.shardChunkMin),
                    shardChunkMax = readOr(etShardChunkMax, current.shardChunkMax),
                    shardDelayMinMs = readOr(etShardDelayMin, current.shardDelayMinMs),
                    shardDelayMaxMs = readOr(etShardDelayMax, current.shardDelayMaxMs),
                    shardBudgetMs = readOr(etShardBudget, current.shardBudgetMs),
                    shardMaxSegments = readOr(etShardMaxSegs, current.shardMaxSegments)
                ).clamped()
                val base = cachedConfig ?: VpnConfig.load(applicationContext)
                val next = base.copy(
                    sbDpiSettleFloorMs = updated.settleFloorMs,
                    sbDpiSettleRttPct = updated.settleRttPct,
                    sbDpiBurstRxBytes = updated.burstRxBytes,
                    sbDpiBurstTxBytes = updated.burstTxBytes,
                    sbDpiSustainedRxBytes = updated.sustainedRxBytes,
                    sbDpiSustainedTxBytes = updated.sustainedTxBytes,
                    sbDpiPrewarmMaxPerKey = updated.prewarmMaxPerKey,
                    sbDpiPrewarmIdleSecs = updated.prewarmIdleSecs,
                    sbDpiForceStrategy = updated.forceStrategy,
                    sbDpiShardChunkMin = updated.shardChunkMin,
                    sbDpiShardChunkMax = updated.shardChunkMax,
                    sbDpiShardDelayMinMs = updated.shardDelayMinMs,
                    sbDpiShardDelayMaxMs = updated.shardDelayMaxMs,
                    sbDpiShardBudgetMs = updated.shardBudgetMs,
                    sbDpiShardMaxSegments = updated.shardMaxSegments
                )
                cachedConfig = next
                VpnConfig.save(applicationContext, next)
                binding.tvSbAutoSaveStatus.text = "Saved"
                binding.tvSbDpiDebugTuningSummary.text = updated.summaryLabel()
                syncPresetHighlight(next)
                notifyReconnectIfVpnActive()
            }
            .show()
    }

    private fun showSpeedTestUrlDialog() {
        val currentUrl = (cachedConfig ?: VpnConfig()).effectiveSbSpeedTestUrl()
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()

        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }

        val chipGroup = com.google.android.material.chip.ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = false
            chipSpacingHorizontal = (6 * density).toInt()
        }

        val til = TextInputLayout(this).apply {
            hint = VpnConfig.DEFAULT_SB_SPEED_TEST_URL
            setPadding(0, (6 * density).toInt(), 0, 0)
        }
        val et = TextInputEditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            maxLines = 3
            setText(currentUrl)
            setSelection(text?.length ?: 0)
        }
        til.addView(et)

        val presetChips = mutableListOf<Pair<com.google.android.material.chip.Chip, String>>()
        for ((label, presetUrl) in VpnConfig.SPEED_TEST_URL_PRESETS) {
            val chip = com.google.android.material.chip.Chip(this).apply {
                id = View.generateViewId()
                text = label
                isCheckable = true
                isChecked = currentUrl == presetUrl
                setOnClickListener {
                    et.setText(presetUrl)
                    et.setSelection(presetUrl.length)
                }
            }
            presetChips += chip to presetUrl
            chipGroup.addView(chip)
        }

        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val entered = s?.toString()?.trim().orEmpty()
                for ((chip, presetUrl) in presetChips) {
                    val shouldCheck = entered == presetUrl
                    if (chip.isChecked != shouldCheck) {
                        chip.isChecked = shouldCheck
                    }
                }
            }
        })

        container.addView(chipGroup)
        container.addView(til)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sb_speed_test_url_title)
            .setMessage("HTTP(S) download URL used by per-profile speed tests.")
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setNeutralButton("Reset to Default") { _, _ ->
                updateConfig { it.copy(sbSpeedTestUrl = VpnConfig.DEFAULT_SB_SPEED_TEST_URL) }
                binding.tvSbSpeedTestUrlSummary.text = VpnConfig.DEFAULT_SB_SPEED_TEST_URL
            }
            .setPositiveButton(R.string.action_save) { _, _ ->
                val entered = et.text?.toString()?.trim().orEmpty()
                if (!entered.startsWith("http://", ignoreCase = true) && !entered.startsWith("https://", ignoreCase = true)) {
                    Snackbar.make(binding.singBoxTuningRoot, "Enter a valid http:// or https:// URL", Snackbar.LENGTH_SHORT).show()
                } else {
                    updateConfig { it.copy(sbSpeedTestUrl = entered) }
                    binding.tvSbSpeedTestUrlSummary.text = entered
                }
            }
            .show()
    }

    private fun updateRuleSetTuning(
        adBlockSrsEnabled: Boolean? = null,
        bypassDomesticLanEnabled: Boolean? = null
    ) {
        lifecycleScope.launch {
            binding.tvSbAutoSaveStatus.text = "Saving…"
            withContext(Dispatchers.IO) {
                SingBoxProfileRepository.updateRuleSetTuning(
                    filesDir = filesDir,
                    adBlockSrsEnabled = adBlockSrsEnabled,
                    bypassDomesticLanEnabled = bypassDomesticLanEnabled
                )
            }
            binding.tvSbAutoSaveStatus.text = "Saved"
            notifyReconnectIfVpnActive()
        }
    }

    private fun bindRuleSetUi(
        adBlockSrsEnabled: Boolean,
        bypassDomesticLanEnabled: Boolean,
        cacheStatus: String? = null
    ) {
        val prev = isBindingUi
        isBindingUi = true
        try {
            binding.switchSbAdBlockSrs.isChecked = adBlockSrsEnabled
            binding.switchSbBypassDomesticLan.isChecked = bypassDomesticLanEnabled
            if (cacheStatus != null) {
                binding.tvSbRuleSetCacheStatus.text = cacheStatus
            }
        } finally {
            isBindingUi = prev
        }
    }

    private fun updateConfig(transform: (VpnConfig) -> VpnConfig) {
        lifecycleScope.launch {
            val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@SingBoxTuningActivity) }
            val updated = transform(base)
            if (updated == base) return@launch
            persistConfigAsync(updated)
            syncPresetHighlight(updated)
        }
    }

    private suspend fun persistConfigAsync(updated: VpnConfig) {
        cachedConfig = updated
        binding.tvSbAutoSaveStatus.text = "Saving…"
        withContext(Dispatchers.IO) {
            VpnConfig.save(this@SingBoxTuningActivity, updated)
        }
        binding.tvSbAutoSaveStatus.text = "Saved"
        notifyReconnectIfVpnActive()
    }

    private fun bindConfigToUi(cfg: VpnConfig) {
        isBindingUi = true
        try {
            syncPresetHighlight(cfg)

            binding.chipGroupSbGoMem.check(
                when {
                    cfg.sbGoMemLimit.equals("24MiB", true) -> R.id.chipSbGoMem24
                    cfg.sbGoMemLimit.equals("32MiB", true) -> R.id.chipSbGoMem32
                    cfg.sbGoMemLimit.equals("48MiB", true) -> R.id.chipSbGoMem48
                    cfg.sbGoMemLimit.equals("64MiB", true) -> R.id.chipSbGoMem64
                    cfg.sbGoMemLimit.equals("Auto", true) -> R.id.chipSbGoMemAuto
                    else -> R.id.chipSbGoMem96
                }
            )
            binding.chipGroupSbGoProcs.check(
                when {
                    cfg.sbGoMaxProcs == "1" -> R.id.chipSbGoProcs1
                    cfg.sbGoMaxProcs == "4" -> R.id.chipSbGoProcs4
                    cfg.sbGoMaxProcs.equals("Auto", true) -> R.id.chipSbGoProcsAuto
                    else -> R.id.chipSbGoProcs2
                }
            )
            binding.chipGroupSbGoGc.check(
                when (cfg.sbGoGc) {
                    "25" -> R.id.chipSbGoGc25
                    "100" -> R.id.chipSbGoGc100
                    else -> R.id.chipSbGoGc50
                }
            )

            binding.chipGroupSbRemoteDns.check(
                when (cfg.sbRemoteDns) {
                    "https://1.1.1.1/dns-query" -> R.id.chipSbRemoteDnsCfDoh
                    "https://8.8.8.8/dns-query" -> R.id.chipSbRemoteDnsGoogleDoh
                    "8.8.8.8" -> R.id.chipSbRemoteDnsGoogleUdp
                    "9.9.9.9" -> R.id.chipSbRemoteDnsQuad9Udp
                    else -> R.id.chipSbRemoteDnsCfUdp
                }
            )
            binding.chipGroupSbDirectDns.check(
                when (cfg.sbDirectDns) {
                    "8.8.8.8" -> R.id.chipSbDirectDnsGoogle
                    "223.5.5.5" -> R.id.chipSbDirectDnsAli
                    else -> R.id.chipSbDirectDnsCf
                }
            )
            binding.chipGroupSbDnsStrategy.check(
                when (cfg.sbDnsStrategy) {
                    "ipv4_only" -> R.id.chipSbDnsV4Only
                    "prefer_ipv6" -> R.id.chipSbDnsPreferV6
                    else -> R.id.chipSbDnsPreferV4
                }
            )

            binding.switchSbSniff.isChecked = cfg.sbSniffEnabled
            binding.chipGroupSbBlockQuic.check(
                when (cfg.sbBlockQuic) {
                    SingBoxBlockQuicMode.ALWAYS -> R.id.chipSbQuicAlways
                    SingBoxBlockQuicMode.OFF -> R.id.chipSbQuicOff
                    SingBoxBlockQuicMode.AUTO_TCP_OUTBOUNDS -> R.id.chipSbQuicAuto
                }
            )
            binding.switchSbBypassPrivateIp.isChecked = cfg.sbBypassPrivateIp
            binding.switchSbBypassIrDomains.isChecked = cfg.sbBypassIrDomains
            if (binding.etSbCustomBypassDomains.text?.toString().orEmpty() != cfg.sbCustomBypassDomains) {
                binding.etSbCustomBypassDomains.setText(cfg.sbCustomBypassDomains)
            }

            binding.chipGroupSbConnectTimeout.check(
                when (cfg.sbConnectTimeoutSec) {
                    5 -> R.id.chipSbTimeout5s
                    15 -> R.id.chipSbTimeout15s
                    else -> R.id.chipSbTimeout10s
                }
            )
            binding.switchSbTcpFastOpen.isChecked = cfg.sbTcpFastOpen
            binding.switchSbMultiplex.isChecked = cfg.sbMultiplexEnabled
            binding.switchSbTlsFragment.isChecked = cfg.sbTlsFragment
            binding.tilSbTlsFragmentDelay.isEnabled = cfg.sbTlsFragment
            binding.etSbTlsFragmentDelay.isEnabled = cfg.sbTlsFragment
            if (binding.etSbTlsFragmentDelay.text?.toString().orEmpty() != cfg.sbTlsFragmentFallbackDelay) {
                binding.etSbTlsFragmentDelay.setText(cfg.sbTlsFragmentFallbackDelay)
            }
            binding.switchSbUtls.isChecked = cfg.sbUtlsEnabled
            binding.tilSbUtlsFingerprint.isEnabled = cfg.sbUtlsEnabled
            binding.actvSbUtlsFingerprint.isEnabled = cfg.sbUtlsEnabled
            if (binding.actvSbUtlsFingerprint.text?.toString().orEmpty() != cfg.sbUtlsFingerprint) {
                binding.actvSbUtlsFingerprint.setText(cfg.sbUtlsFingerprint, false)
            }
            binding.switchSbEch.isChecked = cfg.sbEchEnabled
            binding.tilSbEchConfig.isEnabled = cfg.sbEchEnabled
            binding.etSbEchConfig.isEnabled = cfg.sbEchEnabled
            if (binding.etSbEchConfig.text?.toString().orEmpty() != cfg.sbEchConfig) {
                binding.etSbEchConfig.setText(cfg.sbEchConfig)
            }
            binding.chipGroupSbLogLevel.check(
                when (cfg.sbLogLevel) {
                    "error" -> R.id.chipSbLogError
                    "info" -> R.id.chipSbLogInfo
                    "debug" -> R.id.chipSbLogDebug
                    else -> R.id.chipSbLogWarn
                }
            )
            binding.tvSbDpiDebugTuningSummary.text = cfg.dpiEvasionTuningParams().summaryLabel()
            binding.tvSbSpeedTestUrlSummary.text = cfg.effectiveSbSpeedTestUrl()
        } finally {
            isBindingUi = false
        }
    }

    private fun syncPresetHighlight(cfg: VpnConfig) {
        val preset = cfg.detectSingBoxTuningPreset()
        val prev = isBindingUi
        isBindingUi = true
        try {
            binding.chipGroupSbPreset.check(
                when (preset) {
                    SingBoxTuningPreset.ECO -> R.id.chipSbPresetEco
                    SingBoxTuningPreset.BALANCED -> R.id.chipSbPresetBalanced
                    SingBoxTuningPreset.TURBO -> R.id.chipSbPresetTurbo
                    SingBoxTuningPreset.CUSTOM -> R.id.chipSbPresetCustom
                }
            )
            binding.tvSbPresetSummary.text = when (preset) {
                SingBoxTuningPreset.ECO -> "Eco: 48MiB, 2 cores, GOGC=50, Error log, QUIC=Always, IPv4 Only, 10s timeout."
                SingBoxTuningPreset.BALANCED -> "Balanced: 96MiB, Auto cores, GOGC=100, Warn log, QUIC=Auto, IPv4 Only, 10s timeout."
                SingBoxTuningPreset.TURBO -> "Turbo: Auto mem, Auto cores, GOGC=100, Warn log, QUIC=Auto, IPv4 Only, TFO=On, 10s timeout."
                SingBoxTuningPreset.CUSTOM -> "Custom: ${cfg.sbGoMemLimit} • ${cfg.sbGoMaxProcs} cores • ${cfg.sbDnsStrategy} • ${cfg.sbConnectTimeoutSec}s dial"
            }
        } finally {
            isBindingUi = prev
        }
    }

    private fun notifyReconnectIfVpnActive() {
        val snap = VpnStateStore.state.value
        val vpnActive = snap.phase == TunnelPhase.VPN_CONNECTED ||
            snap.phase.isWorking ||
            snap.tunActive ||
            snap.coreActive
        if (!vpnActive) return

        activeSnackbar?.dismiss()
        activeSnackbar = Snackbar.make(
            binding.singBoxTuningRoot,
            getString(R.string.saved_confirmation),
            Snackbar.LENGTH_LONG
        ).apply {
            setBackgroundTint(ContextCompat.getColor(this@SingBoxTuningActivity, R.color.surface_elevated))
            setTextColor(ContextCompat.getColor(this@SingBoxTuningActivity, R.color.text_primary))
            setActionTextColor(ContextCompat.getColor(this@SingBoxTuningActivity, R.color.accent_primary))
            setAction(R.string.action_reconnect) {
                AetherVpnService.startVpn(this@SingBoxTuningActivity)
            }
            show()
        }
    }
}

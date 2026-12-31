package io.aethervpn.android.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.aethervpn.android.R
import io.aethervpn.android.core.DpiEvasionTuningParams
import io.aethervpn.android.core.SingBoxTuningPreset
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnStateStore
import io.aethervpn.android.databinding.ActivitySingboxTuningBinding
import io.aethervpn.android.vpn.AetherVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Material 3 Xray Engine & Tuning Lab screen for configuring
 * wired Xray Go runtime caps, log level, DPI evasion debug tuning, and speed-test URL.
 */
class SingBoxTuningActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySingboxTuningBinding

    @Volatile
    private var isBindingUi = false

    @Volatile
    private var cachedConfig: VpnConfig? = null

    @Volatile
    private var configVersion = 0L

    private var activeSnackbar: Snackbar? = null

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
                persistConfigAsync(reset)
                bindConfigToUi(reset)
            }
        }

        setupListeners()

        lifecycleScope.launch {
            val cfg = withContext(Dispatchers.IO) {
                VpnConfig.load(this@SingBoxTuningActivity)
            }
            cachedConfig = cfg
            bindConfigToUi(cfg)
        }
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
        val current = (cachedConfig ?: VpnConfig.load(applicationContext)).dpiEvasionTuningParams()
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()

        var isInitializingDialog = true
        var isResetting = false
        var activeParams = current

        fun persistTuningNow(updated: DpiEvasionTuningParams) {
            val clamped = updated.clamped()
            val base = cachedConfig ?: VpnConfig.load(applicationContext)
            val next = base.withDpiEvasionTuning(clamped)
            activeParams = clamped
            if (next == base) return
            configVersion++
            cachedConfig = next
            VpnConfig.save(applicationContext, next)
            binding.tvSbAutoSaveStatus.text = "Saved"
            binding.tvSbDpiDebugTuningSummary.text = clamped.summaryLabel()
            syncPresetHighlight(next)
            notifyReconnectIfVpnActive()
        }

        val scroll = android.widget.ScrollView(this)
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }
        scroll.addView(container)

        val fieldWatchers = mutableListOf<() -> Unit>()

        fun addIntField(
            label: String,
            value: Int,
            range: IntRange,
            applyValue: (DpiEvasionTuningParams, Int) -> DpiEvasionTuningParams
        ): TextInputEditText {
            val til = TextInputLayout(this).apply {
                hint = "$label (${range.first}..${range.last})"
                setPadding(0, (4 * density).toInt(), 0, 0)
            }
            val et = TextInputEditText(this).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                maxLines = 1
                setText(value.toString())
            }
            fun commitField(clampOutOfRange: Boolean) {
                if (isInitializingDialog || isResetting) return
                val parsed = et.text?.toString()?.trim()?.toIntOrNull() ?: return
                if (!clampOutOfRange && parsed !in range) return
                persistTuningNow(applyValue(activeParams, parsed.coerceIn(range)))
            }
            et.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) = commitField(clampOutOfRange = false)
            })
            et.setOnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) commitField(clampOutOfRange = true)
            }
            fieldWatchers += { commitField(clampOutOfRange = true) }
            til.addView(et)
            container.addView(til)
            return et
        }

        addIntField("Settle floor (ms)", current.settleFloorMs, DpiEvasionTuningParams.SETTLE_FLOOR_MS_RANGE) { p, v -> p.copy(settleFloorMs = v) }
        addIntField("Settle RTT multiplier (%)", current.settleRttPct, DpiEvasionTuningParams.SETTLE_RTT_PCT_RANGE) { p, v -> p.copy(settleRttPct = v) }
        addIntField("worked() burst RX (bytes)", current.burstRxBytes, DpiEvasionTuningParams.BURST_RX_RANGE) { p, v -> p.copy(burstRxBytes = v) }
        addIntField("worked() burst TX (bytes)", current.burstTxBytes, DpiEvasionTuningParams.BURST_TX_RANGE) { p, v -> p.copy(burstTxBytes = v) }
        addIntField("worked() sustained RX (bytes)", current.sustainedRxBytes, DpiEvasionTuningParams.SUSTAINED_RX_RANGE) { p, v -> p.copy(sustainedRxBytes = v) }
        addIntField("worked() sustained TX (bytes)", current.sustainedTxBytes, DpiEvasionTuningParams.SUSTAINED_TX_RANGE) { p, v -> p.copy(sustainedTxBytes = v) }
        addIntField("Prewarm max per key", current.prewarmMaxPerKey, DpiEvasionTuningParams.PREWARM_MAX_RANGE) { p, v -> p.copy(prewarmMaxPerKey = v) }
        addIntField("Prewarm idle TTL (s)", current.prewarmIdleSecs, DpiEvasionTuningParams.PREWARM_IDLE_SECS_RANGE) { p, v -> p.copy(prewarmIdleSecs = v) }

        val strategyLabel = android.widget.TextView(this).apply {
            text = "Force strategy (debug)"
            setPadding(0, (10 * density).toInt(), 0, (4 * density).toInt())
        }
        container.addView(strategyLabel)
        val strategyGroup = com.google.android.material.chip.ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        val normalizedInitial = DpiEvasionTuningParams.normalizeForceStrategy(current.forceStrategy)
        val idToStrategy = mutableMapOf<Int, String>()
        var initialCheckedId = View.NO_ID
        val strategyChips = listOf("auto" to "Auto", "decoy" to "Decoy", "shard" to "Shard", "combo" to "Combo").map { (valKey, label) ->
            val chip = com.google.android.material.chip.Chip(this).apply {
                id = View.generateViewId()
                text = label
                tag = valKey
                isCheckable = true
                isClickable = true
                setOnClickListener {
                    DpiEvasionTuningParams.applyForceStrategyAutosave(activeParams, valKey, isInitializingDialog || isResetting) { updated ->
                        persistTuningNow(updated)
                    }
                }
            }
            idToStrategy[chip.id] = valKey
            if (normalizedInitial == valKey) {
                initialCheckedId = chip.id
            }
            strategyGroup.addView(chip)
            chip
        }
        strategyGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val cid = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val valKey = idToStrategy[cid] ?: return@setOnCheckedStateChangeListener
            DpiEvasionTuningParams.applyForceStrategyAutosave(activeParams, valKey, isInitializingDialog || isResetting) { updated ->
                persistTuningNow(updated)
            }
        }
        if (initialCheckedId != View.NO_ID) {
            strategyGroup.check(initialCheckedId)
        } else {
            strategyGroup.check(strategyChips.first().id)
        }
        container.addView(strategyGroup)

        addIntField("Shard chunk min (B)", current.shardChunkMin, DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE) { p, v -> p.copy(shardChunkMin = v) }
        addIntField("Shard chunk max (B)", current.shardChunkMax, DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE.first..DpiEvasionTuningParams.SHARD_CHUNK_MAX_HI) { p, v -> p.copy(shardChunkMax = v) }
        addIntField("Shard delay min (ms)", current.shardDelayMinMs, DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE) { p, v -> p.copy(shardDelayMinMs = v) }
        addIntField("Shard delay max (ms)", current.shardDelayMaxMs, DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE.first..DpiEvasionTuningParams.SHARD_DELAY_MAX_HI_MS) { p, v -> p.copy(shardDelayMaxMs = v) }
        addIntField("Shard pacing budget (ms)", current.shardBudgetMs, DpiEvasionTuningParams.SHARD_BUDGET_MS_RANGE) { p, v -> p.copy(shardBudgetMs = v) }
        addIntField("Shard max segments", current.shardMaxSegments, DpiEvasionTuningParams.SHARD_MAX_SEGMENTS_RANGE) { p, v -> p.copy(shardMaxSegments = v) }

        // Enable autosave only after initial programmatic check() and field population complete.
        isInitializingDialog = false

        MaterialAlertDialogBuilder(this)
            .setTitle("DPI Evasion Debug Tuning")
            .setMessage("Changes autosave immediately and are sent via sockopt.dpiEvasion. Out-of-range values clamp on focus loss or close. Debug logs print effective values once per connection.")
            .setView(scroll)
            .setNeutralButton("Reset Defaults") { _, _ ->
                isResetting = true
                persistTuningNow(DpiEvasionTuningParams.DEFAULT)
            }
            .setPositiveButton("Close", null)
            .setOnDismissListener {
                if (!isResetting) {
                    fieldWatchers.forEach { it() }
                }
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

    private fun updateConfig(transform: (VpnConfig) -> VpnConfig) {
        lifecycleScope.launch {
            val startVersion = configVersion
            val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@SingBoxTuningActivity) }
            val effectiveBase = if (configVersion != startVersion) cachedConfig ?: base else base
            val updated = transform(effectiveBase)
            if (updated == effectiveBase) return@launch
            configVersion++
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
                SingBoxTuningPreset.ECO -> "Eco: 48MiB, 2 cores, GOGC=50, Error log"
                SingBoxTuningPreset.BALANCED -> "Balanced: 96MiB, Auto cores, GOGC=100, Warn log"
                SingBoxTuningPreset.TURBO -> "Turbo: Auto mem, Auto cores, GOGC=100, Warn log"
                SingBoxTuningPreset.CUSTOM -> "Custom: ${cfg.sbGoMemLimit} • ${cfg.sbGoMaxProcs} cores • GOGC=${cfg.sbGoGc} • ${cfg.sbLogLevel}"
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

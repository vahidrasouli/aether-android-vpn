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
import io.aethervpn.android.core.XrayTuningPreset
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnStateStore
import io.aethervpn.android.databinding.ActivityXrayTuningBinding
import io.aethervpn.android.vpn.AetherVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Material 3 Xray Engine & Tuning Lab screen for configuring
 * wired Xray Go runtime caps, log level, DPI evasion debug tuning, and speed-test URL.
 */
class XrayTuningActivity : AppCompatActivity() {

    private lateinit var binding: ActivityXrayTuningBinding

    @Volatile
    private var isBindingUi = false

    @Volatile
    private var cachedConfig: VpnConfig? = null

    @Volatile
    private var configVersion = 0L

    private var activeSnackbar: Snackbar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityXrayTuningBinding.inflate(layoutInflater)
        setContentView(binding.root)

        EdgeToEdgeHelper.apply(
            activity = this,
            rootView = binding.xrayTuningRoot,
            topBarView = binding.toolbarXrayTuning,
            bottomContentView = binding.scrollXrayTuning
        )

        binding.toolbarXrayTuning.setNavigationOnClickListener { finish() }
        binding.btnResetXrayDefaults.setOnClickListener {
            lifecycleScope.launch {
                val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@XrayTuningActivity) }
                val reset = base.resetXrayTuningDefaults()
                persistConfigAsync(reset)
                bindConfigToUi(reset)
            }
        }

        setupListeners()

        lifecycleScope.launch {
            val cfg = withContext(Dispatchers.IO) {
                VpnConfig.load(this@XrayTuningActivity)
            }
            cachedConfig = cfg
            bindConfigToUi(cfg)
        }
    }

    private fun setupListeners() {
        binding.chipGroupXrayPreset.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val preset = when (checkedIds.firstOrNull()) {
                R.id.chipXrayPresetEco -> XrayTuningPreset.ECO
                R.id.chipXrayPresetBalanced -> XrayTuningPreset.BALANCED
                R.id.chipXrayPresetTurbo -> XrayTuningPreset.TURBO
                else -> XrayTuningPreset.CUSTOM
            }
            if (preset != XrayTuningPreset.CUSTOM) {
                lifecycleScope.launch {
                    val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@XrayTuningActivity) }
                    val updated = base.applyXrayTuningPreset(preset)
                    if (updated != base) {
                        persistConfigAsync(updated)
                        bindConfigToUi(updated)
                    }
                }
            }
        }

        binding.chipGroupXrayGoMem.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val mem = when (checkedIds.firstOrNull()) {
                R.id.chipXrayGoMem24 -> "24MiB"
                R.id.chipXrayGoMem32 -> "32MiB"
                R.id.chipXrayGoMem48 -> "48MiB"
                R.id.chipXrayGoMem64 -> "64MiB"
                R.id.chipXrayGoMemAuto -> "Auto"
                else -> "96MiB"
            }
            updateConfig { it.copy(xrayGoMemLimit = mem) }
        }

        binding.chipGroupXrayGoProcs.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val procs = when (checkedIds.firstOrNull()) {
                R.id.chipXrayGoProcs1 -> "1"
                R.id.chipXrayGoProcs4 -> "4"
                R.id.chipXrayGoProcsAuto -> "Auto"
                else -> "2"
            }
            updateConfig { it.copy(xrayGoMaxProcs = procs) }
        }

        binding.chipGroupXrayGoGc.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val gc = when (checkedIds.firstOrNull()) {
                R.id.chipXrayGoGc25 -> "25"
                R.id.chipXrayGoGc100 -> "100"
                else -> "50"
            }
            updateConfig { it.copy(xrayGoGc = gc) }
        }

        binding.chipGroupXrayLogLevel.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val level = when (checkedIds.firstOrNull()) {
                R.id.chipXrayLogError -> "error"
                R.id.chipXrayLogInfo -> "info"
                R.id.chipXrayLogDebug -> "debug"
                else -> "warn"
            }
            updateConfig { it.copy(xrayLogLevel = level) }
        }

        binding.layoutXrayDpiDebugTuning.setOnClickListener {
            showDpiDebugTuningDialog()
        }

        binding.layoutXraySpeedTestUrl.setOnClickListener {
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
            binding.tvXrayAutoSaveStatus.text = "Saved"
            binding.tvXrayDpiDebugTuningSummary.text = clamped.summaryLabel()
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
        val currentUrl = (cachedConfig ?: VpnConfig()).effectiveXraySpeedTestUrl()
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
            hint = VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL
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
            .setTitle(R.string.xray_speed_test_url_title)
            .setMessage("HTTP(S) download URL used by per-profile speed tests.")
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setNeutralButton("Reset to Default") { _, _ ->
                updateConfig { it.copy(xraySpeedTestUrl = VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL) }
                binding.tvXraySpeedTestUrlSummary.text = VpnConfig.DEFAULT_XRAY_SPEED_TEST_URL
            }
            .setPositiveButton(R.string.action_save) { _, _ ->
                val entered = et.text?.toString()?.trim().orEmpty()
                if (!entered.startsWith("http://", ignoreCase = true) && !entered.startsWith("https://", ignoreCase = true)) {
                    Snackbar.make(binding.xrayTuningRoot, "Enter a valid http:// or https:// URL", Snackbar.LENGTH_SHORT).show()
                } else {
                    updateConfig { it.copy(xraySpeedTestUrl = entered) }
                    binding.tvXraySpeedTestUrlSummary.text = entered
                }
            }
            .show()
    }

    private fun updateConfig(transform: (VpnConfig) -> VpnConfig) {
        lifecycleScope.launch {
            val startVersion = configVersion
            val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@XrayTuningActivity) }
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
        binding.tvXrayAutoSaveStatus.text = "Saving…"
        withContext(Dispatchers.IO) {
            VpnConfig.save(this@XrayTuningActivity, updated)
        }
        binding.tvXrayAutoSaveStatus.text = "Saved"
        notifyReconnectIfVpnActive()
    }

    private fun bindConfigToUi(cfg: VpnConfig) {
        isBindingUi = true
        try {
            syncPresetHighlight(cfg)

            binding.chipGroupXrayGoMem.check(
                when {
                    cfg.xrayGoMemLimit.equals("24MiB", true) -> R.id.chipXrayGoMem24
                    cfg.xrayGoMemLimit.equals("32MiB", true) -> R.id.chipXrayGoMem32
                    cfg.xrayGoMemLimit.equals("48MiB", true) -> R.id.chipXrayGoMem48
                    cfg.xrayGoMemLimit.equals("64MiB", true) -> R.id.chipXrayGoMem64
                    cfg.xrayGoMemLimit.equals("Auto", true) -> R.id.chipXrayGoMemAuto
                    else -> R.id.chipXrayGoMem96
                }
            )
            binding.chipGroupXrayGoProcs.check(
                when {
                    cfg.xrayGoMaxProcs == "1" -> R.id.chipXrayGoProcs1
                    cfg.xrayGoMaxProcs == "4" -> R.id.chipXrayGoProcs4
                    cfg.xrayGoMaxProcs.equals("Auto", true) -> R.id.chipXrayGoProcsAuto
                    else -> R.id.chipXrayGoProcs2
                }
            )
            binding.chipGroupXrayGoGc.check(
                when (cfg.xrayGoGc) {
                    "25" -> R.id.chipXrayGoGc25
                    "100" -> R.id.chipXrayGoGc100
                    else -> R.id.chipXrayGoGc50
                }
            )
            binding.chipGroupXrayLogLevel.check(
                when (cfg.xrayLogLevel) {
                    "error" -> R.id.chipXrayLogError
                    "info" -> R.id.chipXrayLogInfo
                    "debug" -> R.id.chipXrayLogDebug
                    else -> R.id.chipXrayLogWarn
                }
            )
            binding.tvXrayDpiDebugTuningSummary.text = cfg.dpiEvasionTuningParams().summaryLabel()
            binding.tvXraySpeedTestUrlSummary.text = cfg.effectiveXraySpeedTestUrl()
        } finally {
            isBindingUi = false
        }
    }

    private fun syncPresetHighlight(cfg: VpnConfig) {
        val preset = cfg.detectXrayTuningPreset()
        val prev = isBindingUi
        isBindingUi = true
        try {
            binding.chipGroupXrayPreset.check(
                when (preset) {
                    XrayTuningPreset.ECO -> R.id.chipXrayPresetEco
                    XrayTuningPreset.BALANCED -> R.id.chipXrayPresetBalanced
                    XrayTuningPreset.TURBO -> R.id.chipXrayPresetTurbo
                    XrayTuningPreset.CUSTOM -> R.id.chipXrayPresetCustom
                }
            )
            binding.tvXrayPresetSummary.text = when (preset) {
                XrayTuningPreset.ECO -> "Eco: 48MiB, 2 cores, GOGC=50, Error log"
                XrayTuningPreset.BALANCED -> "Balanced: 96MiB, Auto cores, GOGC=100, Warn log"
                XrayTuningPreset.TURBO -> "Turbo: Auto mem, Auto cores, GOGC=100, Warn log"
                XrayTuningPreset.CUSTOM -> "Custom: ${cfg.xrayGoMemLimit} • ${cfg.xrayGoMaxProcs} cores • GOGC=${cfg.xrayGoGc} • ${cfg.xrayLogLevel}"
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
            binding.xrayTuningRoot,
            getString(R.string.saved_confirmation),
            Snackbar.LENGTH_LONG
        ).apply {
            setBackgroundTint(ContextCompat.getColor(this@XrayTuningActivity, R.color.surface_elevated))
            setTextColor(ContextCompat.getColor(this@XrayTuningActivity, R.color.text_primary))
            setActionTextColor(ContextCompat.getColor(this@XrayTuningActivity, R.color.accent_primary))
            setAction(R.string.action_reconnect) {
                AetherVpnService.startVpn(this@XrayTuningActivity)
            }
            show()
        }
    }
}

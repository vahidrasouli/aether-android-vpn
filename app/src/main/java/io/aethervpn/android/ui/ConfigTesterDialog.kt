package io.aethervpn.android.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.aethervpn.android.R
import io.aethervpn.android.core.AndroidThermalGuard
import io.aethervpn.android.core.ConfigTesterEngine
import io.aethervpn.android.core.ConfigTesterRunner
import io.aethervpn.android.core.DefaultTesterProbeDriver
import io.aethervpn.android.core.PersistentXrayApiClient
import io.aethervpn.android.core.ProcessTesterHostLifecycle
import io.aethervpn.android.core.SingBoxEngineManager
import io.aethervpn.android.core.SingBoxProfile
import io.aethervpn.android.core.SingBoxProfileRepository
import io.aethervpn.android.core.SingBoxProfileStoreState
import io.aethervpn.android.core.TesterEstimate
import io.aethervpn.android.core.TesterOptions
import io.aethervpn.android.core.TesterProgress
import io.aethervpn.android.core.TesterResult
import io.aethervpn.android.core.TesterStage
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.databinding.DialogConfigTesterBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Material 3 dialog for the Phase 1 in-app 2-stage parallel config tester.
 * Shows data-used estimate before start, live progress, cancel, ranked results,
 * and lets the user tap any server (or "Select Best") to make it active.
 */
object ConfigTesterDialog {

    fun show(
        context: Context,
        scope: LifecycleCoroutineScope,
        cardLabel: String,
        profiles: List<SingBoxProfile>,
        storeState: SingBoxProfileStoreState,
        config: VpnConfig,
        onSelectProfile: (TesterResult) -> Unit,
        onCompleted: (List<TesterResult>) -> Unit = {}
    ) {
        val dedupe = ConfigTesterEngine.dedupeConfigs(profiles, storeState)
        var selectedWorkers = ConfigTesterEngine.clampTesterWorkers(storeState.testerWorkers)
        var selectedGcPercent = ConfigTesterEngine.normalizeGcPercent(storeState.testerGcPercent)

        fun buildOptions(workers: Int, gcPercent: Int): TesterOptions = TesterOptions(
            maxWorkers = ConfigTesterEngine.clampTesterWorkers(workers),
            gcPercent = ConfigTesterEngine.normalizeGcPercent(gcPercent),
            pingTimeoutMs = TesterOptions.DEFAULT_PING_TIMEOUT_MS,
            speedTopK = TesterOptions.DEFAULT_SPEED_TOP_K,
            speedTimeoutMs = TesterOptions.DEFAULT_SPEED_TIMEOUT_MS,
            speedMaxBytes = TesterOptions.DEFAULT_SPEED_MAX_BYTES,
            stage2TotalMaxBytes = TesterOptions.DEFAULT_STAGE2_TOTAL_MAX_BYTES,
            speedSamples = TesterOptions.DEFAULT_SPEED_SAMPLES,
            testUrl = config.effectiveSbSpeedTestUrl(),
            speedTestUrl = config.effectiveSbSpeedTestUrl(),
            logLevel = config.sbLogLevel,
            dpiTuning = config.dpiEvasionTuningParams()
        )

        val binding = DialogConfigTesterBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(binding.root)
            .setCancelable(true)
            .create()

        var testerJob: Job? = null
        var latestResults: List<TesterResult> = emptyList()

        val adapter = TesterResultsAdapter { item ->
            if (item.alive) {
                testerJob?.cancel()
                dialog.dismiss()
                onSelectProfile(item)
            }
        }
        binding.rvTesterResults.layoutManager = LinearLayoutManager(context)
        binding.rvTesterResults.adapter = adapter
        binding.rvTesterResults.setHasFixedSize(false)

        val dupNote = if (dedupe.duplicatesRemoved > 0) {
            " (${dedupe.duplicatesRemoved} dupes skipped)"
        } else {
            ""
        }
        fun refreshSummaryAndEstimate() {
            val opts = buildOptions(selectedWorkers, selectedGcPercent)
            val est = ConfigTesterEngine.estimateDataUsage(
                totalConfigs = profiles.size,
                uniqueConfigs = dedupe.uniqueItems.size,
                options = opts
            )
            binding.tvTesterWorkersValue.text = "$selectedWorkers worker${if (selectedWorkers == 1) "" else "s"}"
            binding.tvTesterWorkersWarn.visibility = if (selectedWorkers > ConfigTesterEngine.DEFAULT_WORKERS) {
                View.VISIBLE
            } else {
                View.GONE
            }
            binding.tvTesterSummary.text = ConfigTesterEngine.formatPlainSummary(
                uniqueConfigs = dedupe.uniqueItems.size,
                workers = est.workers,
                estimatedMaxBytes = est.estimatedMaxBytes
            ) + dupNote
        }

        binding.btnTesterGcInfo.setOnClickListener {
            binding.tvTesterGcHelp.visibility = if (binding.tvTesterGcHelp.visibility == View.VISIBLE) {
                View.GONE
            } else {
                View.VISIBLE
            }
        }

        binding.sliderTesterWorkers.value = selectedWorkers.toFloat()
        binding.sliderTesterWorkers.addOnChangeListener { _, value, fromUser ->
            val clamped = ConfigTesterEngine.clampTesterWorkers(value.toInt())
            selectedWorkers = clamped
            refreshSummaryAndEstimate()
            if (fromUser) {
                scope.launch(Dispatchers.IO) {
                    SingBoxProfileRepository.setTesterWorkers(context.filesDir, clamped)
                }
            }
        }

        val gcChipId = when (selectedGcPercent) {
            50 -> R.id.chipGc50
            150 -> R.id.chipGc150
            200 -> R.id.chipGc200
            else -> R.id.chipGc100
        }
        binding.chipGroupTesterGc.check(gcChipId)
        binding.chipGroupTesterGc.setOnCheckedStateChangeListener { _, checkedIds ->
            val nextGc = when (checkedIds.firstOrNull()) {
                R.id.chipGc50 -> 50
                R.id.chipGc150 -> 150
                R.id.chipGc200 -> 200
                else -> 100
            }
            selectedGcPercent = nextGc
            refreshSummaryAndEstimate()
            scope.launch(Dispatchers.IO) {
                SingBoxProfileRepository.setTesterGcPercent(context.filesDir, nextGc)
            }
        }
        refreshSummaryAndEstimate()

        if (dedupe.uniqueItems.isEmpty()) {
            binding.tvTesterStageBadge.text = "EMPTY"
            binding.btnTesterStart.isEnabled = false
        }

        fun bindProgress(p: TesterProgress) {
            latestResults = p.currentResults
            adapter.submit(p.currentResults)
            if (p.currentResults.isNotEmpty()) {
                binding.rvTesterResults.visibility = View.VISIBLE
            }

            val bestAlive = p.currentResults.firstOrNull { it.alive }
            binding.btnTesterSelectBest.visibility = if (bestAlive != null && (p.stage == TesterStage.DONE || p.stage == TesterStage.CANCELLED)) {
                View.VISIBLE
            } else {
                View.GONE
            }

            binding.progressTester.visibility = if (p.stage == TesterStage.IDLE) View.GONE else View.VISIBLE
            binding.tvTesterProgressDetail.visibility = if (p.stage == TesterStage.IDLE) View.GONE else View.VISIBLE

            val dataStr = TesterEstimate.formatBytes(p.bytesUsed)
            val secStr = String.format(Locale.US, "%.1fs", p.elapsedMs / 1000.0)
            when (p.stage) {
                TesterStage.STARTING_CORE -> {
                    binding.tvTesterStageBadge.text = "STARTING"
                    binding.progressTester.isIndeterminate = true
                    binding.tvTesterProgressDetail.text = "Starting single Xray instance (${p.activeWorkers} workers)…"
                }
                TesterStage.LIVENESS -> {
                    binding.tvTesterStageBadge.text = "STAGE 1/2"
                    binding.progressTester.isIndeterminate = false
                    val pct = if (p.total > 0) (p.completed * 100) / p.total else 0
                    binding.progressTester.progress = pct
                    binding.tvTesterProgressDetail.text =
                        "Liveness ${p.completed}/${p.total} • ${p.aliveCount} alive • $dataStr • $secStr"
                }
                TesterStage.SPEED -> {
                    binding.tvTesterStageBadge.text = "STAGE 2/2"
                    binding.progressTester.isIndeterminate = false
                    val pct = if (p.speedTotal > 0) (p.speedCompleted * 100) / p.speedTotal else 0
                    binding.progressTester.progress = pct
                    binding.tvTesterProgressDetail.text =
                        "Speed ${p.speedCompleted}/${p.speedTotal} • ${p.aliveCount} alive • $dataStr • $secStr"
                }
                TesterStage.COOLING -> {
                    binding.tvTesterStageBadge.text = "COOLING"
                    binding.progressTester.isIndeterminate = true
                    binding.tvTesterProgressDetail.text =
                        "Device warm — pausing between batches, auto-resuming when cool… ($dataStr • $secStr)"
                }
                TesterStage.DONE -> {
                    binding.tvTesterStageBadge.text = "DONE"
                    binding.progressTester.isIndeterminate = false
                    binding.progressTester.progress = 100
                    binding.tvTesterProgressDetail.text =
                        "Done: ${p.aliveCount}/${p.total} alive • used $dataStr • $secStr — tap a row to select"
                    binding.btnTesterCancel.text = "Close"
                    binding.layoutTesterControls.visibility = View.VISIBLE
                    binding.btnTesterStart.visibility = View.VISIBLE
                    binding.btnTesterStart.text = "Re-run"
                    binding.btnTesterStart.isEnabled = true
                }
                TesterStage.CANCELLED -> {
                    binding.tvTesterStageBadge.text = "STOPPED"
                    binding.progressTester.isIndeterminate = false
                    binding.tvTesterProgressDetail.text =
                        "Cancelled • ${p.aliveCount} alive • used $dataStr • $secStr"
                    binding.btnTesterCancel.text = "Close"
                    binding.layoutTesterControls.visibility = View.VISIBLE
                    binding.btnTesterStart.visibility = View.VISIBLE
                    binding.btnTesterStart.text = "Re-run"
                    binding.btnTesterStart.isEnabled = true
                }
                TesterStage.IDLE -> Unit
            }
        }

        binding.btnTesterStart.setOnClickListener {
            if (testerJob?.isActive == true) return@setOnClickListener
            val xrayBin = SingBoxEngineManager.findXrayBinary(context)
            if (xrayBin == null) {
                binding.tvTesterStageBadge.text = "ERROR"
                binding.tvTesterProgressDetail.visibility = View.VISIBLE
                binding.tvTesterProgressDetail.text = "libxray.so not found in nativeLibraryDir"
                return@setOnClickListener
            }

            binding.btnTesterStart.isEnabled = false
            binding.btnTesterStart.visibility = View.GONE
            binding.btnTesterSelectBest.visibility = View.GONE
            binding.layoutTesterControls.visibility = View.GONE
            binding.btnTesterCancel.text = "Cancel"
            binding.tvTesterStageBadge.text = "STARTING"
            binding.progressTester.visibility = View.VISIBLE
            binding.progressTester.isIndeterminate = true
            binding.tvTesterProgressDetail.visibility = View.VISIBLE
            binding.tvTesterProgressDetail.text = "Starting single Xray instance…"

            val workDir = File(context.cacheDir, "xray-tester").apply { mkdirs() }
            val runner = ConfigTesterRunner(
                hostLifecycle = ProcessTesterHostLifecycle(xrayBin, workDir),
                apiClient = PersistentXrayApiClient(xrayBin, workDir),
                probeDriver = DefaultTesterProbeDriver(),
                thermalGuard = AndroidThermalGuard(context)
            )

            testerJob = scope.launch {
                try {
                    val outcome = runner.run(
                        items = dedupe.uniqueItems,
                        options = buildOptions(selectedWorkers, selectedGcPercent),
                        duplicatesRemoved = dedupe.duplicatesRemoved,
                        onProgress = { progress ->
                            scope.launch(Dispatchers.Main.immediate) {
                                if (dialog.isShowing) {
                                    bindProgress(progress)
                                }
                            }
                        }
                    )
                    if (outcome.error != null) {
                        withContext(Dispatchers.Main.immediate) {
                            binding.tvTesterStageBadge.text = "ERROR"
                            binding.progressTester.visibility = View.GONE
                            binding.tvTesterProgressDetail.text = outcome.error
                            binding.btnTesterCancel.text = "Close"
                            binding.btnTesterStart.visibility = View.VISIBLE
                            binding.btnTesterStart.isEnabled = true
                        }
                    } else {
                        withContext(Dispatchers.Main.immediate) {
                            latestResults = outcome.results
                            onCompleted(outcome.results)
                        }
                    }
                } catch (_: CancellationException) {
                    // Handled cleanly in finally inside ConfigTesterRunner
                }
            }
        }

        binding.btnTesterCancel.setOnClickListener {
            val active = testerJob
            if (active?.isActive == true) {
                active.cancel()
            } else {
                dialog.dismiss()
            }
        }

        binding.btnTesterSelectBest.setOnClickListener {
            val best = latestResults.firstOrNull { it.alive } ?: return@setOnClickListener
            testerJob?.cancel()
            dialog.dismiss()
            onSelectProfile(best)
        }

        dialog.setOnDismissListener {
            testerJob?.cancel()
            testerJob = null
        }

        dialog.show()
    }

    private class TesterResultsAdapter(
        private val onClick: (TesterResult) -> Unit
    ) : RecyclerView.Adapter<TesterResultsAdapter.VH>() {

        private var items: List<TesterResult> = emptyList()

        fun submit(newItems: List<TesterResult>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_tester_result, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.bind(items[position], onClick)
        }

        override fun getItemCount(): Int = items.size

        class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvRank: TextView = itemView.findViewById(R.id.tvTesterRank)
            private val tvName: TextView = itemView.findViewById(R.id.tvTesterItemName)
            private val tvMeta: TextView = itemView.findViewById(R.id.tvTesterItemMeta)
            private val tvScore: TextView = itemView.findViewById(R.id.tvTesterItemScore)
            private val tvSpeed: TextView = itemView.findViewById(R.id.tvTesterItemSpeed)

            fun bind(item: TesterResult, onClick: (TesterResult) -> Unit) {
                val ctx = itemView.context
                tvRank.text = "#${item.rank}"
                tvName.text = item.name
                val dpiPart = item.dpiLabel?.takeIf { it.isNotBlank() && it != "Off" }?.let { " • $it" }.orEmpty()
                if (item.alive) {
                    val isBest = item.rank == 1
                    itemView.setBackgroundColor(
                        if (isBest) ContextCompat.getColor(ctx, R.color.accent_primary_container)
                        else android.graphics.Color.TRANSPARENT
                    )
                    val lat = item.latencyMs?.let { "${it} ms" } ?: "-"
                    val stab = "${(item.stabilityRatio * 100).toInt()}%"
                    tvMeta.text = "${item.protocol} • $lat • stab $stab$dpiPart"
                    tvScore.text = String.format(Locale.US, "%.0f", item.compositeScore)
                    tvScore.setTextColor(ContextCompat.getColor(ctx, R.color.accent_primary))
                    tvSpeed.text = item.medianSpeedKbps?.let { SingBoxEngineManager.formatSpeedRate(it) } ?: "liveness"
                    tvRank.setTextColor(
                        ContextCompat.getColor(
                            ctx,
                            if (isBest) R.color.accent_primary else R.color.text_primary
                        )
                    )
                    itemView.alpha = 1f
                    itemView.isEnabled = true
                    itemView.setOnClickListener { onClick(item) }
                } else {
                    itemView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    tvMeta.text = "${item.protocol} • ${item.livenessError ?: "dead"}$dpiPart"
                    tvScore.text = "FAIL"
                    tvScore.setTextColor(ContextCompat.getColor(ctx, R.color.error_text))
                    tvSpeed.text = "-"
                    tvRank.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    itemView.alpha = 0.55f
                    itemView.isEnabled = false
                    itemView.setOnClickListener(null)
                }
            }
        }
    }
}

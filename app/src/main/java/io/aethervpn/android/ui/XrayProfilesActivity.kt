package io.aethervpn.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.aethervpn.android.R
import io.aethervpn.android.core.ChainMode
import io.aethervpn.android.core.ConnectBarStatus
import io.aethervpn.android.core.DiagnosticsLog
import io.aethervpn.android.core.DialDesyncConfig
import io.aethervpn.android.core.DialDesyncMode
import io.aethervpn.android.core.QrCodeHelper
import io.aethervpn.android.core.XrayConfigParser
import io.aethervpn.android.core.XrayEditableConfig
import io.aethervpn.android.core.XrayEngineManager
import io.aethervpn.android.core.XrayProfile
import io.aethervpn.android.core.XrayProfileRepository
import io.aethervpn.android.core.XrayProfileStoreState
import io.aethervpn.android.core.XrayUriEditor
import io.aethervpn.android.core.SpeedProbeStalledException
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.TunnelSnapshot
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnStateStore
import io.aethervpn.android.core.XrayConfigBuilder
import io.aethervpn.android.core.XrayConnectBarStateMachine
import io.aethervpn.android.vpn.AetherVpnService
import io.aethervpn.android.databinding.ActivityXrayProfilesBinding
import io.aethervpn.android.databinding.DialogAddXrayProfileBinding
import io.aethervpn.android.databinding.DialogExportXrayJsonBinding
import io.aethervpn.android.databinding.DialogShareQrBinding
import io.aethervpn.android.databinding.DialogXrayAddMenuBinding
import io.aethervpn.android.databinding.ItemXrayProfileBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class XrayProfilesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityXrayProfilesBinding

    private var storeState = XrayProfileStoreState()
    private val testingIds = ConcurrentHashMap.newKeySet<String>()
    private val testProgressMap = ConcurrentHashMap<String, Int>()
    private val testErrors = ConcurrentHashMap<String, String>()
    private val testSpeeds = ConcurrentHashMap<String, String>()
    private val serverPreviewCache = ConcurrentHashMap<String, String>()
    private val protocolBadgeCache = ConcurrentHashMap<String, String>()
    private var profileById: Map<String, XrayProfile> = emptyMap()
    private var isSelectionMode = false
    private val multiSelectedIds = LinkedHashSet<String>()
    private var listBuildJob: Job? = null
    private var searchDebounceJob: Job? = null
    private var searchQuery: String = ""
    private var aliveOnlyFilter: Boolean = false
    private var isClearingSearch: Boolean = false
    private val countFormat: NumberFormat by lazy { NumberFormat.getIntegerInstance() }
    private var selectedTabId: String = XrayProfileRepository.TAB_ALL_ID
    private var tabIds: List<String> = emptyList()
    private var isBindingTabs = false
    private var testAllJob: Job? = null
    private var isBindingSwitches = false
    private var controlsExpanded = false
    private var pendingQrTargetInput: TextInputEditText? = null
    private var pendingExportJsonPayload: String? = null
    private var hasRestoredInitialScroll = false
    private var fastScroller: FastScrollDecoration? = null

    private val colorAccentPrimary by lazy { ContextCompat.getColor(this, R.color.accent_primary) }
    private val colorAccentSecondary by lazy { ContextCompat.getColor(this, R.color.accent_secondary) }
    private val colorErrorText by lazy { ContextCompat.getColor(this, R.color.error_text) }
    private val colorLogSuccess by lazy { ContextCompat.getColor(this, R.color.log_success) }
    private val colorWarningText by lazy { ContextCompat.getColor(this, R.color.warning_text) }
    private val colorTextSecondary by lazy { ContextCompat.getColor(this, R.color.text_secondary) }

    private val adapter = ProfilesAdapter().apply {
        setHasStableIds(true)
    }

    private var connectBarTickerJob: Job? = null
    private var lastRenderedExitKey: String? = null

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            AetherVpnService.startVpn(this)
        } else {
            showSnack("VPN permission denied")
        }
    }

    private val qrScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val rawValue = result.data?.getStringExtra(QrScannerActivity.EXTRA_QR_TEXT)?.trim().orEmpty()
            if (rawValue.isNotEmpty()) {
                handleDecodedQrText(rawValue)
            } else {
                showSnack("Scanned QR code is empty")
            }
        }
    }

    private val exportSingleJsonDocLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val payload = pendingExportJsonPayload
        pendingExportJsonPayload = null
        if (uri == null || payload == null) return@registerForActivityResult
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Unable to open output stream")
                }
            }
            if (result.isSuccess) {
                showSnack("Saved Xray JSON file")
            } else {
                showSnack("Save failed: ${result.exceptionOrNull()?.message ?: "unknown error"}")
            }
        }
    }

    private val pickQrImageLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        decodeQrFromGalleryUri(uri)
    }

    private val exportProfilesDocLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val profilesSnapshot = storeState.profiles.toList()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = XrayProfileRepository.exportAllUris(profilesSnapshot)
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Unable to open output stream")
                    profilesSnapshot.size
                }
            }
            if (result.isSuccess) {
                showSnack("Exported ${result.getOrThrow()} profiles to file")
            } else {
                showSnack("Export failed: ${result.exceptionOrNull()?.message ?: "unknown error"}")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityXrayProfilesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        EdgeToEdgeHelper.apply(
            activity = this,
            rootView = binding.xrayRoot,
            topBarView = binding.toolbarXray,
            bottomContentView = binding.cardXrayConnectBar
        )

        binding.btnConnectBarAction.setOnClickListener {
            onConnectBarActionClicked()
        }
        observeVpnStateForConnectBar()

        binding.toolbarXray.setNavigationOnClickListener { finish() }
        binding.toolbarXray.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_add_profile -> {
                    showAddImportMenuSheet()
                    true
                }
                R.id.action_test_all -> {
                    showTestAllWorkerDialog()
                    true
                }
                R.id.action_select_profiles -> {
                    enterSelectionMode()
                    true
                }
                R.id.action_sort_ping -> {
                    sortByPing()
                    true
                }
                R.id.action_remove_dead_duplicates -> {
                    removeDeadAndDuplicates()
                    true
                }
                R.id.action_export_profiles -> {
                    showExportOptionsDialog()
                    true
                }
                R.id.action_xray_tuning -> {
                    startActivity(Intent(this, XrayTuningActivity::class.java))
                    true
                }
                R.id.action_card_dial_desync -> {
                    if (selectedTabId == XrayProfileRepository.TAB_ALL_ID) {
                        showSnack("Select a specific card tab to configure Dial Desync")
                    } else {
                        showCardDialDesyncDialog(selectedTabId, currentCardDisplayName())
                    }
                    true
                }
                R.id.action_speed_probe -> {
                    runSpeedProbe()
                    true
                }
                R.id.action_delete_card -> {
                    confirmDeleteCurrentCard()
                    true
                }
                else -> false
            }
        }
        binding.layoutOpenXrayLab.setOnClickListener {
            startActivity(Intent(this, XrayTuningActivity::class.java))
        }
        binding.layoutXrayHeader.setOnClickListener {
            controlsExpanded = !controlsExpanded
            binding.layoutXrayControlsBody.visibility = if (controlsExpanded) View.VISIBLE else View.GONE
            binding.ivXrayChevron.rotation = if (controlsExpanded) 270f else 90f
        }
        binding.btnCancelTestAll.setOnClickListener {
            cancelTestAll()
        }

        binding.btnSelectAll.setOnClickListener { selectAllVisibleProfiles() }
        binding.btnDeleteSelected.setOnClickListener { confirmDeleteSelectedProfiles() }
        binding.btnCancelSelect.setOnClickListener { exitSelectionMode() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isSelectionMode) {
                    exitSelectionMode()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        binding.rvXrayProfiles.layoutManager = LinearLayoutManager(this)
        binding.rvXrayProfiles.setHasFixedSize(true)
        binding.rvXrayProfiles.setItemViewCacheSize(12)
        (binding.rvXrayProfiles.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rvXrayProfiles.adapter = adapter
        fastScroller = FastScrollDecoration(binding.rvXrayProfiles).also { it.attach() }

        binding.tabLayoutSubscriptions.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                if (isBindingTabs) return
                val idx = tab?.position ?: return
                val nextId = tabIds.getOrNull(idx) ?: XrayProfileRepository.TAB_ALL_ID
                if (nextId != selectedTabId) {
                    selectedTabId = nextId
                    lifecycleScope.launch(Dispatchers.IO) {
                        XrayProfileRepository.setSelectedTab(filesDir, nextId)
                    }
                    updateRefreshSubButtonVisibility()
                    renderList(scrollToActive = true)
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        binding.btnRefreshSubscription.setOnClickListener {
            refreshSelectedSubscription()
        }

        binding.etSearchProfiles.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isClearingSearch) return
                val next = s?.toString().orEmpty()
                if (next == searchQuery) return
                searchQuery = next
                searchDebounceJob?.cancel()
                if (next.isEmpty()) {
                    renderList()
                } else {
                    searchDebounceJob = lifecycleScope.launch {
                        delay(150L)
                        renderList()
                    }
                }
            }
        })

        binding.chipAliveOnly.setOnCheckedChangeListener { _, isChecked ->
            if (isClearingSearch) return@setOnCheckedChangeListener
            if (aliveOnlyFilter == isChecked) return@setOnCheckedChangeListener
            aliveOnlyFilter = isChecked
            renderList()
        }

        binding.btnClearFilters.setOnClickListener {
            clearSearchAndFilters()
        }

        bindSwitches()
        refreshAll(restoreScrollToActive = true)
    }

    override fun onDestroy() {
        searchDebounceJob?.cancel()
        searchDebounceJob = null
        listBuildJob?.cancel()
        listBuildJob = null
        fastScroller?.detach()
        fastScroller = null
        super.onDestroy()
    }

    private fun bindSwitches() {
        binding.spinnerRoutingChain.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            ChainMode.entries.map { it.label }
        )

        binding.switchXrayMaster.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            lifecycleScope.launch {
                val cfg = withContext(Dispatchers.IO) { VpnConfig.load(this@XrayProfilesActivity) }
                val updated = cfg.copy(
                    xrayEnabled = isChecked,
                    xrayOnly = if (!isChecked) false else cfg.chainMode == ChainMode.XRAY_ONLY
                )
                withContext(Dispatchers.IO) { VpnConfig.save(this@XrayProfilesActivity, updated) }
                syncSwitches(updated)
            }
        }

        binding.spinnerRoutingChain.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (isBindingSwitches) return
                val selectedChain = ChainMode.entries[pos]
                lifecycleScope.launch {
                    val cfg = withContext(Dispatchers.IO) { VpnConfig.load(this@XrayProfilesActivity) }
                    val updated = cfg.copy(
                        xrayEnabled = true,
                        chainMode = selectedChain,
                        xrayOnly = selectedChain == ChainMode.XRAY_ONLY
                    )
                    withContext(Dispatchers.IO) { VpnConfig.save(this@XrayProfilesActivity, updated) }
                    syncSwitches(updated)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun syncSwitches(cfg: VpnConfig) {
        isBindingSwitches = true
        try {
            binding.switchXrayMaster.isChecked = cfg.xrayEnabled
            binding.layoutRoutingChain.visibility = if (cfg.xrayEnabled) View.VISIBLE else View.GONE
            binding.spinnerRoutingChain.setSelection(cfg.chainMode.ordinal, false)
            binding.tvRoutingChainDetail.text = cfg.chainMode.description
            binding.tvXrayControlsSummary.text = if (cfg.xrayEnabled) {
                "ON • ${cfg.chainMode.label} • Tap for chain & tuning"
            } else {
                "OFF • Zero RAM/CPU overhead • Tap to expand"
            }
        } finally {
            isBindingSwitches = false
        }
    }

    private fun refreshAll(restoreScrollToActive: Boolean = false) {
        lifecycleScope.launch {
            val (cfg, state) = withContext(Dispatchers.IO) {
                val loadedCfg = VpnConfig.load(this@XrayProfilesActivity)
                val loadedState = XrayProfileRepository.load(filesDir)
                loadedCfg to loadedState
            }
            val (previewMap, badgeMap, idMap) = withContext(Dispatchers.Default) {
                val previews = HashMap<String, String>(state.profiles.size)
                val badges = HashMap<String, String>(state.profiles.size)
                val byId = HashMap<String, XrayProfile>(state.profiles.size)
                for (p in state.profiles) {
                    byId[p.id] = p
                    previews[p.id] = serverPreviewCache[p.id] ?: XrayConfigParser.extractServerPreview(p.rawUriOrJson)
                    badges[p.id] = protocolBadgeCache[p.id] ?: p.protocol.uppercase()
                }
                Triple(previews, badges, byId)
            }
            serverPreviewCache.clear()
            serverPreviewCache.putAll(previewMap)
            protocolBadgeCache.clear()
            protocolBadgeCache.putAll(badgeMap)
            profileById = idMap
            syncSwitches(cfg)
            storeState = state
            if (restoreScrollToActive && !hasRestoredInitialScroll) {
                selectedTabId = state.selectedTabId
            }
            renderTabs()
            val shouldScroll = restoreScrollToActive && !hasRestoredInitialScroll
            if (shouldScroll) hasRestoredInitialScroll = true
            renderList(scrollToActive = shouldScroll)
        }
    }

    private fun renderTabs() {
        val subs = XrayProfileRepository.extractSubscriptions(storeState)
        val hasAnyProfiles = storeState.profiles.isNotEmpty()
        binding.layoutSubscriptionTabs.visibility = if (hasAnyProfiles) View.VISIBLE else View.GONE

        val descriptors = mutableListOf<Triple<String, String, String>>()
        val allLabel = getString(R.string.tab_all_profiles)
        descriptors += Triple(
            XrayProfileRepository.TAB_ALL_ID,
            "$allLabel (${storeState.profiles.size})",
            allLabel
        )

        val manualCount = storeState.profiles.count { it.subscriptionId.isNullOrBlank() }
        val manualTitle = storeState.manualTabName?.takeIf { it.isNotBlank() }
            ?: getString(R.string.tab_manual_profiles)
        if (subs.isNotEmpty() || manualCount > 0) {
            val manualDsTag = if (storeState.manualDialDesync?.isActive == true) " · DS" else ""
            descriptors += Triple(
                XrayProfileRepository.TAB_MANUAL_ID,
                "$manualTitle ($manualCount)$manualDsTag",
                manualTitle
            )
        }
        for (sub in subs) {
            val count = storeState.profiles.count { it.subscriptionId == sub.id }
            val subDsTag = if (sub.dialDesync?.isActive == true) " · DS" else ""
            descriptors += Triple(sub.id, "${sub.name} ($count)$subDsTag", sub.name)
        }

        if (descriptors.none { it.first == selectedTabId }) {
            selectedTabId = XrayProfileRepository.TAB_ALL_ID
        }
        tabIds = descriptors.map { it.first }

        isBindingTabs = true
        try {
            binding.tabLayoutSubscriptions.removeAllTabs()
            descriptors.forEach { (id, label, rawName) ->
                val tab = binding.tabLayoutSubscriptions.newTab().setText(label)
                binding.tabLayoutSubscriptions.addTab(tab, id == selectedTabId)
                if (id != XrayProfileRepository.TAB_ALL_ID) {
                    tab.view.setOnLongClickListener {
                        showCardActionsDialog(id, rawName)
                        true
                    }
                }
            }
        } finally {
            isBindingTabs = false
        }
        updateRefreshSubButtonVisibility()
    }

    private fun updateRefreshSubButtonVisibility() {
        val sub = XrayProfileRepository.extractSubscriptions(storeState)
            .firstOrNull { it.id == selectedTabId }
        binding.btnRefreshSubscription.visibility = if (!sub?.url.isNullOrBlank()) View.VISIBLE else View.GONE
    }

    private fun isFilterActive(): Boolean = searchQuery.isNotBlank() || aliveOnlyFilter

    private fun clearSearchAndFilters() {
        searchDebounceJob?.cancel()
        isClearingSearch = true
        try {
            searchQuery = ""
            aliveOnlyFilter = false
            binding.etSearchProfiles.setText("")
            binding.chipAliveOnly.isChecked = false
        } finally {
            isClearingSearch = false
        }
        renderList()
    }

    private fun renderList(scrollToActive: Boolean = false) {
        val hasAnyProfiles = storeState.profiles.isNotEmpty()
        binding.layoutSearchFilter.visibility = if (hasAnyProfiles) View.VISIBLE else View.GONE
        submitProfilesList(scrollToActive = scrollToActive)
    }

    private fun submitProfilesList(
        scrollToActive: Boolean = false
    ) {
        val allProfiles = storeState.profiles
        val tabId = selectedTabId
        val query = searchQuery
        val aliveOnly = aliveOnlyFilter
        val filterActive = query.isNotBlank() || aliveOnly
        val activeId = storeState.activeProfile?.id
        listBuildJob?.cancel()
        listBuildJob = lifecycleScope.launch {
            val (items, tabProfiles) = withContext(Dispatchers.Default) {
                val inTab = XrayProfileRepository.filterProfilesByTab(allProfiles, tabId)
                val uiItems = buildUiItems(inTab, query, aliveOnly, activeId)
                uiItems to inTab
            }
            binding.tvProfileCountBadge.text = if (filterActive) {
                "${countFormat.format(items.size)}/${countFormat.format(tabProfiles.size)}"
            } else {
                countFormat.format(tabProfiles.size)
            }
            val isEmpty = items.isEmpty()
            binding.layoutProfilesEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
            binding.rvXrayProfiles.visibility = if (isEmpty) View.GONE else View.VISIBLE
            if (isEmpty) {
                if (tabProfiles.isNotEmpty() && filterActive) {
                    binding.tvProfilesEmpty.text = "No profiles match your search or filter."
                    binding.btnClearFilters.visibility = View.VISIBLE
                } else {
                    binding.tvProfilesEmpty.text =
                        "No Xray profiles yet.\nTap + in the top bar to paste VLESS, VMess, Trojan, SS, or JSON."
                    binding.btnClearFilters.visibility = View.GONE
                }
            }
            adapter.submitList(items) {
                if (scrollToActive && items.isNotEmpty()) {
                    val activeIndex = items.indexOfFirst { it.id == activeId }
                    if (activeIndex >= 0) {
                        binding.rvXrayProfiles.post {
                            val lm = binding.rvXrayProfiles.layoutManager as? LinearLayoutManager ?: return@post
                            val centerOffset = (binding.rvXrayProfiles.height / 3).coerceAtLeast(0)
                            lm.scrollToPositionWithOffset(activeIndex, centerOffset)
                        }
                    }
                }
            }
        }
    }

    private fun buildUiItems(
        profilesInTab: List<XrayProfile>,
        query: String,
        aliveOnly: Boolean,
        activeId: String?
    ): List<XrayProfileUiItem> {
        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty() && !aliveOnly) {
            profilesInTab
        } else {
            profilesInTab.filter { p ->
                val host = if (trimmedQuery.isNotEmpty()) serverPreviewCache[p.id].orEmpty() else ""
                XrayProfileRepository.matchesSearchFilter(
                    profile = p,
                    query = trimmedQuery,
                    aliveOnly = aliveOnly,
                    host = host
                )
            }
        }
        val out = ArrayList<XrayProfileUiItem>(filtered.size)
        for (p in filtered) {
            val isTesting = testingIds.contains(p.id)
            val progressPct = testProgressMap[p.id]
            val err = testErrors[p.id]
            val isUnsupported = !XrayConfigBuilder.isXrayCompatible(p.rawUriOrJson)
            val pingText: String
            val pingA11y: String
            val pingColor: Int
            when {
                isUnsupported -> {
                    pingText = "⊘ Unsupported"
                    pingA11y = "Unsupported"
                    pingColor = colorErrorText
                }
                isTesting -> {
                    pingText = if (progressPct != null) "… $progressPct%" else "… Testing"
                    pingA11y = if (progressPct != null) "Testing $progressPct percent" else "Testing"
                    pingColor = colorAccentSecondary
                }
                !err.isNullOrBlank() || XrayProfileRepository.isFailedLatency(p.lastPingMs) -> {
                    pingText = "✕ Timeout"
                    pingA11y = "Timeout"
                    pingColor = colorErrorText
                }
                XrayProfileRepository.isHealthyLatency(p.lastPingMs) -> {
                    val ms = p.lastPingMs!!
                    when {
                        ms < 150L -> {
                            pingText = "✓ $ms ms"
                            pingA11y = "$ms ms, fast"
                            pingColor = colorLogSuccess
                        }
                        ms <= 400L -> {
                            pingText = "● $ms ms"
                            pingA11y = "$ms ms, fair"
                            pingColor = colorWarningText
                        }
                        else -> {
                            pingText = "▲ $ms ms"
                            pingA11y = "$ms ms, slow"
                            pingColor = colorErrorText
                        }
                    }
                }
                else -> {
                    pingText = "--"
                    pingA11y = "untested"
                    pingColor = colorTextSecondary
                }
            }
            val exitCountry = p.lastCountry?.trim()?.takeIf { it.isNotBlank() }?.uppercase()
            val exitFlag = if (exitCountry != null && exitCountry.length == 2) {
                val iso = if (exitCountry == "UK") "GB" else exitCountry
                val emoji = XrayConfigParser.countryCodeToFlagEmoji(iso)
                if (emoji.isNotEmpty()) "$emoji $iso" else iso
            } else {
                exitCountry
            }
            val exitIp = p.lastExitIp?.trim()?.takeIf { it.isNotBlank() }
            val exitInfoText = when {
                exitFlag != null && exitIp != null -> "$exitFlag • $exitIp"
                exitFlag != null -> exitFlag
                exitIp != null -> exitIp
                else -> null
            }

            val cardOverride = if (p.subscriptionId.isNullOrBlank()) {
                storeState.manualDialDesync
            } else {
                storeState.subscriptions.firstOrNull { it.id == p.subscriptionId }?.dialDesync
            }
            val directOverride = p.dialDesync?.takeIf { it.mode != DialDesyncMode.INHERIT }
            val effectiveDesync = DialDesyncConfig.resolveEffective(p.dialDesync, cardOverride)
            val dsInherited = directOverride == null && effectiveDesync.isActive
            val dsBadge = if (effectiveDesync.isActive) effectiveDesync.badgeLabel(inherited = dsInherited) else null
            val protocolBadge = protocolBadgeCache[p.id] ?: p.protocol.uppercase()
            val hostPort = serverPreviewCache[p.id] ?: ""
            val isSelected = p.id == activeId

            val rowA11y = buildString(96) {
                append(p.name)
                append(", ").append(protocolBadge)
                append(", ").append(pingA11y)
                if (hostPort.isNotEmpty()) append(", ").append(hostPort)
                if (exitInfoText != null) append(", exit ").append(exitInfoText)
                if (isSelected) append(", active")
            }

            out.add(
                XrayProfileUiItem(
                    id = p.id,
                    name = p.name,
                    protocolBadge = protocolBadge,
                    hostPort = hostPort,
                    pingText = pingText,
                    pingColor = pingColor,
                    isSelected = isSelected,
                    speedText = testSpeeds[p.id],
                    isMultiSelected = isSelectionMode && multiSelectedIds.contains(p.id),
                    inSelectionMode = isSelectionMode,
                    dialDesyncBadge = dsBadge,
                    dialDesyncInherited = dsInherited,
                    exitInfoText = exitInfoText,
                    rowContentDescription = rowA11y
                )
            )
        }
        return out
    }

    private fun showAddImportMenuSheet() {
        val dialog = BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog)
        val menuBinding = DialogXrayAddMenuBinding.inflate(layoutInflater)
        dialog.setContentView(menuBinding.root)
        menuBinding.optionPasteClipboard.setOnClickListener {
            dialog.dismiss()
            pasteFromClipboardDirect()
        }
        menuBinding.optionImportSubscription.setOnClickListener {
            dialog.dismiss()
            showImportSubscriptionDialog(null)
        }
        menuBinding.optionScanQr.setOnClickListener {
            dialog.dismiss()
            launchQrScanner(targetInput = null)
        }
        menuBinding.optionManualConfig.setOnClickListener {
            dialog.dismiss()
            showProfileSheet()
        }
        dialog.show()
    }

    private fun pasteFromClipboardDirect() {
        val cm = getSystemService(ClipboardManager::class.java)
        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
        if (clip.isEmpty()) {
            showSnack("Clipboard is empty")
            return
        }
        if (clip.startsWith("http://", ignoreCase = true) || clip.startsWith("https://", ignoreCase = true)) {
            importSubscriptionFromUrl(clip)
            return
        }
        showImportDestinationDialog(
            rawInput = clip,
            customName = null,
            onError = { msg -> showSnack(msg) },
            onSuccess = {}
        )
    }

    private fun removeDeadAndDuplicates() {
        val persistedDeadIds = storeState.profiles
            .filter { XrayProfileRepository.isFailedLatency(it.lastPingMs) }
            .mapTo(HashSet()) { it.id }
        val deadSnapshot = testErrors.keys + persistedDeadIds
        lifecycleScope.launch {
            val (updated, removed) = withContext(Dispatchers.IO) {
                XrayProfileRepository.removeDeadAndDuplicateProfiles(
                    filesDir = filesDir,
                    tabId = selectedTabId,
                    deadIds = deadSnapshot
                )
            }
            if (removed == 0) {
                showSnack("No dead or duplicate profiles found in this card")
                return@launch
            }
            testErrors.clear()
            storeState = updated
            profileById = updated.profiles.associateBy { it.id }
            renderTabs()
            renderList()
            showSnack("Removed $removed dead/duplicate profiles")
        }
    }

    private fun confirmDeleteCurrentCard() {
        if (selectedTabId == XrayProfileRepository.TAB_ALL_ID) {
            showSnack("Select a specific card tab to delete it")
            return
        }
        val cardName = currentCardDisplayName()
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Card")
            .setMessage("Delete '$cardName' and all profiles inside it?")
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                lifecycleScope.launch {
                    val updated = withContext(Dispatchers.IO) {
                        XrayProfileRepository.deleteCard(filesDir, selectedTabId)
                    }
                    selectedTabId = updated.selectedTabId
                    storeState = updated
                    profileById = updated.profiles.associateBy { it.id }
                    renderTabs()
                    renderList()
                    showSnack("Deleted '$cardName'")
                }
            }
            .show()
    }

    private fun showProfileSheet(editingProfile: XrayProfile? = null) {
        val isEditing = editingProfile != null
        val dialog = BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog)
        val sheetBinding = DialogAddXrayProfileBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        sheetBinding.tvSheetTitle.text = if (isEditing) {
            getString(R.string.action_edit_profile)
        } else {
            getString(R.string.action_add_profile)
        }
        sheetBinding.btnCopyShareUri.visibility = if (isEditing) View.VISIBLE else View.GONE
        sheetBinding.btnImportSubscription.visibility = if (isEditing) View.GONE else View.VISIBLE
        sheetBinding.layoutQrImportActions.visibility = if (isEditing) View.GONE else View.VISIBLE

        val networkOptions = listOf("tcp", "ws", "grpc", "http", "httpupgrade")
        val securityOptions = listOf("tls", "reality", "none")
        sheetBinding.actvXrayNetwork.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, networkOptions)
        )
        sheetBinding.actvXraySecurity.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, securityOptions)
        )

        var structuredCfg: XrayEditableConfig? = null

        fun bindStructuredFields(cfg: XrayEditableConfig) {
            structuredCfg = cfg
            sheetBinding.tvDetectedProtocol.text = cfg.protocolLabel
            sheetBinding.etXrayRemark.setText(cfg.remark)
            sheetBinding.etXrayServer.setText(cfg.server)
            sheetBinding.etXrayPort.setText(cfg.port.toString())
            sheetBinding.etXrayAuth.setText(cfg.uuidOrPassword)
            sheetBinding.tilXrayAuth.hint = when {
                cfg.isShadowsocks -> "Password"
                cfg.isVless || cfg.scheme == "vmess" -> "UUID"
                else -> "Password / Token"
            }
            sheetBinding.tilXrayMethod.visibility = if (cfg.isShadowsocks) View.VISIBLE else View.GONE
            sheetBinding.etXrayMethod.setText(cfg.method)
            sheetBinding.tilXrayFlow.visibility = if (cfg.isVless) View.VISIBLE else View.GONE
            sheetBinding.etXrayFlow.setText(cfg.flow)

            sheetBinding.layoutXrayTransportGroup.visibility =
                if (cfg.isQuicProtocol || cfg.isShadowsocks) View.GONE else View.VISIBLE
            sheetBinding.actvXrayNetwork.setText(cfg.network, false)
            sheetBinding.etXrayHost.setText(cfg.host)
            sheetBinding.etXrayPath.setText(cfg.pathOrServiceName)

            sheetBinding.layoutXrayTlsGroup.visibility = if (cfg.isShadowsocks) View.GONE else View.VISIBLE
            sheetBinding.actvXraySecurity.setText(cfg.security, false)
            sheetBinding.etXraySni.setText(cfg.sni)
            sheetBinding.etXrayAlpn.setText(cfg.alpn)
            sheetBinding.etXrayFingerprint.setText(cfg.fingerprint)
            sheetBinding.switchXrayAllowInsecure.isChecked = cfg.allowInsecure
            sheetBinding.etXrayRealityPbk.setText(cfg.realityPublicKey)
            sheetBinding.etXrayRealitySid.setText(cfg.realityShortId)
            sheetBinding.layoutXrayRealityFields.visibility =
                if (cfg.security.equals("reality", ignoreCase = true)) View.VISIBLE else View.GONE

            sheetBinding.layoutXrayQuicGroup.visibility = if (cfg.isQuicProtocol) View.VISIBLE else View.GONE
            sheetBinding.etXrayUpMbps.setText(cfg.upMbps)
            sheetBinding.etXrayDownMbps.setText(cfg.downMbps)
            sheetBinding.etXrayObfs.setText(cfg.obfs)
            sheetBinding.etXrayObfsPassword.setText(cfg.obfsPassword)
            sheetBinding.etXrayCongestion.setText(cfg.congestionControl)
        }

        fun readStructuredFields(base: XrayEditableConfig): XrayEditableConfig {
            val portVal = sheetBinding.etXrayPort.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(1, 65535)
                ?: base.port
            return base.copy(
                remark = sheetBinding.etXrayRemark.text?.toString()?.trim().orEmpty(),
                server = sheetBinding.etXrayServer.text?.toString()?.trim().orEmpty(),
                port = portVal,
                uuidOrPassword = sheetBinding.etXrayAuth.text?.toString()?.trim().orEmpty(),
                method = sheetBinding.etXrayMethod.text?.toString()?.trim().orEmpty(),
                flow = sheetBinding.etXrayFlow.text?.toString()?.trim().orEmpty(),
                network = sheetBinding.actvXrayNetwork.text?.toString()?.trim().orEmpty().ifBlank { base.network },
                host = sheetBinding.etXrayHost.text?.toString()?.trim().orEmpty(),
                pathOrServiceName = sheetBinding.etXrayPath.text?.toString()?.trim().orEmpty(),
                security = sheetBinding.actvXraySecurity.text?.toString()?.trim().orEmpty().ifBlank { base.security },
                sni = sheetBinding.etXraySni.text?.toString()?.trim().orEmpty(),
                alpn = sheetBinding.etXrayAlpn.text?.toString()?.trim().orEmpty(),
                fingerprint = sheetBinding.etXrayFingerprint.text?.toString()?.trim().orEmpty(),
                allowInsecure = sheetBinding.switchXrayAllowInsecure.isChecked,
                realityPublicKey = sheetBinding.etXrayRealityPbk.text?.toString()?.trim().orEmpty(),
                realityShortId = sheetBinding.etXrayRealitySid.text?.toString()?.trim().orEmpty(),
                upMbps = sheetBinding.etXrayUpMbps.text?.toString()?.trim().orEmpty(),
                downMbps = sheetBinding.etXrayDownMbps.text?.toString()?.trim().orEmpty(),
                obfs = sheetBinding.etXrayObfs.text?.toString()?.trim().orEmpty(),
                obfsPassword = sheetBinding.etXrayObfsPassword.text?.toString()?.trim().orEmpty(),
                congestionControl = sheetBinding.etXrayCongestion.text?.toString()?.trim().orEmpty()
            )
        }

        sheetBinding.actvXraySecurity.setOnItemClickListener { _, _, position, _ ->
            val sec = securityOptions.getOrNull(position) ?: "tls"
            sheetBinding.layoutXrayRealityFields.visibility =
                if (sec == "reality") View.VISIBLE else View.GONE
        }

        if (editingProfile != null) {
            sheetBinding.etXrayUriOrJson.setText(editingProfile.rawUriOrJson)
            sheetBinding.etXrayCustomName.setText(editingProfile.name)
            sheetBinding.tvDetectedProtocol.text = XrayConfigParser.detectProtocolBadge(editingProfile.rawUriOrJson)

            val parsedEditable = XrayUriEditor.parse(editingProfile.rawUriOrJson, editingProfile.name)
            if (parsedEditable.supported) {
                sheetBinding.layoutRawModeToggle.visibility = View.VISIBLE
                sheetBinding.switchRawMode.isChecked = false
                sheetBinding.layoutStructuredEditor.visibility = View.VISIBLE
                sheetBinding.layoutRawEditor.visibility = View.GONE
                bindStructuredFields(parsedEditable)
            } else {
                sheetBinding.layoutRawModeToggle.visibility = View.GONE
                sheetBinding.layoutStructuredEditor.visibility = View.GONE
                sheetBinding.layoutRawEditor.visibility = View.VISIBLE
            }
        }

        sheetBinding.switchRawMode.setOnCheckedChangeListener { _, isRaw ->
            if (isRaw) {
                structuredCfg?.let { base ->
                    val updated = readStructuredFields(base)
                    structuredCfg = updated
                    sheetBinding.etXrayUriOrJson.setText(XrayUriEditor.serialize(updated))
                    sheetBinding.etXrayCustomName.setText(updated.remark)
                }
                sheetBinding.layoutStructuredEditor.visibility = View.GONE
                sheetBinding.layoutRawEditor.visibility = View.VISIBLE
            } else {
                val rawText = sheetBinding.etXrayUriOrJson.text?.toString().orEmpty()
                val custom = sheetBinding.etXrayCustomName.text?.toString()
                val reparsed = XrayUriEditor.parse(rawText, custom)
                if (reparsed.supported) {
                    bindStructuredFields(reparsed)
                    sheetBinding.layoutRawEditor.visibility = View.GONE
                    sheetBinding.layoutStructuredEditor.visibility = View.VISIBLE
                } else {
                    sheetBinding.switchRawMode.isChecked = true
                    showSnack("This format can only be edited in Raw URI / JSON mode")
                }
            }
        }

        sheetBinding.etXrayUriOrJson.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString().orEmpty()
                sheetBinding.tvDetectedProtocol.text = if (text.isBlank()) {
                    "AUTO"
                } else {
                    XrayConfigParser.detectProtocolBadge(text)
                }
                sheetBinding.tvAddProfileError.visibility = View.GONE
            }
        })

        sheetBinding.btnPasteClipboard.setOnClickListener {
            val cm = getSystemService(ClipboardManager::class.java)
            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
            if (clipText.isNotEmpty()) {
                sheetBinding.etXrayUriOrJson.setText(clipText)
            } else {
                showSnack("Clipboard is empty")
            }
        }

        sheetBinding.btnImportSubscription.setOnClickListener {
            showImportSubscriptionDialog(dialog)
        }

        sheetBinding.btnScanQrCamera.setOnClickListener {
            launchQrScanner(targetInput = sheetBinding.etXrayUriOrJson)
        }

        sheetBinding.btnPickQrGallery.setOnClickListener {
            pendingQrTargetInput = sheetBinding.etXrayUriOrJson
            pickQrImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        sheetBinding.btnCopyShareUri.setOnClickListener {
            val baseStructured = structuredCfg
            val textToCopy = if (sheetBinding.layoutStructuredEditor.visibility == View.VISIBLE && baseStructured != null) {
                XrayUriEditor.serialize(readStructuredFields(baseStructured))
            } else {
                sheetBinding.etXrayUriOrJson.text?.toString()?.trim().orEmpty()
                    .ifEmpty { editingProfile?.rawUriOrJson.orEmpty() }
            }
            if (textToCopy.isNotEmpty()) {
                val cm = getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("Xray Profile", textToCopy))
                showSnack("Copied share URI to clipboard")
            }
        }

        sheetBinding.btnSaveXrayProfile.setOnClickListener {
            val baseStructured = structuredCfg
            val (raw, customName) = if (
                editingProfile != null &&
                sheetBinding.layoutStructuredEditor.visibility == View.VISIBLE &&
                baseStructured != null
            ) {
                val updated = readStructuredFields(baseStructured)
                if (updated.server.isBlank()) {
                    sheetBinding.tvAddProfileError.text = "Server address cannot be empty"
                    sheetBinding.tvAddProfileError.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                val serialized = XrayUriEditor.serialize(updated)
                serialized to updated.remark.takeIf { it.isNotEmpty() }
            } else {
                sheetBinding.etXrayUriOrJson.text?.toString().orEmpty().trim() to
                    sheetBinding.etXrayCustomName.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            }
            lifecycleScope.launch {
                if (editingProfile != null) {
                    val res = withContext(Dispatchers.IO) {
                        XrayProfileRepository.updateProfile(filesDir, editingProfile.id, raw, customName)
                    }
                    if (res.isSuccess) {
                        serverPreviewCache.remove(editingProfile.id)
                        protocolBadgeCache.remove(editingProfile.id)
                        dialog.dismiss()
                        refreshAll()
                        showSnack("Updated ${res.getOrThrow().name}")
                    } else {
                        sheetBinding.tvAddProfileError.text = res.exceptionOrNull()?.message ?: "Invalid profile"
                        sheetBinding.tvAddProfileError.visibility = View.VISIBLE
                    }
                } else {
                    if (raw.isBlank()) {
                        sheetBinding.tvAddProfileError.text = "Paste a URI, JSON, or multi-line config list"
                        sheetBinding.tvAddProfileError.visibility = View.VISIBLE
                        return@launch
                    }
                    showImportDestinationDialog(
                        rawInput = raw,
                        customName = customName,
                        onError = { msg ->
                            sheetBinding.tvAddProfileError.text = msg
                            sheetBinding.tvAddProfileError.visibility = View.VISIBLE
                        },
                        onSuccess = {
                            dialog.dismiss()
                        }
                    )
                }
            }
        }

        dialog.setOnDismissListener {
            if (pendingQrTargetInput === sheetBinding.etXrayUriOrJson) {
                pendingQrTargetInput = null
            }
        }
        dialog.show()
    }

    private fun launchQrScanner(targetInput: TextInputEditText?) {
        pendingQrTargetInput = targetInput
        qrScannerLauncher.launch(Intent(this, QrScannerActivity::class.java))
    }

    private fun currentCardDisplayName(): String {
        if (selectedTabId == XrayProfileRepository.TAB_ALL_ID ||
            selectedTabId == XrayProfileRepository.TAB_MANUAL_ID
        ) {
            return storeState.manualTabName?.takeIf { it.isNotBlank() }
                ?: getString(R.string.tab_manual_profiles)
        }
        return XrayProfileRepository.extractSubscriptions(storeState)
            .firstOrNull { it.id == selectedTabId }
            ?.name
            ?: getString(R.string.tab_manual_profiles)
    }

    private fun showImportDestinationDialog(
        rawInput: String,
        customName: String?,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()
        val currentCardName = currentCardDisplayName()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }

        val radioGroup = android.widget.RadioGroup(this).apply {
            orientation = android.widget.RadioGroup.VERTICAL
        }
        val rbCurrent = android.widget.RadioButton(this).apply {
            id = View.generateViewId()
            text = "Import into current card ($currentCardName)"
            isChecked = true
        }
        val rbNewCard = android.widget.RadioButton(this).apply {
            id = View.generateViewId()
            text = "Create a new card / group"
        }
        radioGroup.addView(rbCurrent)
        radioGroup.addView(rbNewCard)

        val tilCardName = TextInputLayout(this).apply {
            hint = "New card name (e.g. Germany, Work)"
            visibility = View.GONE
            setPadding(0, (8 * density).toInt(), 0, 0)
        }
        val etCardName = TextInputEditText(this).apply {
            maxLines = 1
        }
        tilCardName.addView(etCardName)

        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            val createNew = checkedId == rbNewCard.id
            tilCardName.visibility = if (createNew) View.VISIBLE else View.GONE
            if (createNew) etCardName.requestFocus()
        }

        container.addView(radioGroup)
        container.addView(tilCardName)

        MaterialAlertDialogBuilder(this)
            .setTitle("Import Destination")
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Import") { _, _ ->
                val createNew = rbNewCard.isChecked
                val newCardName = if (createNew) etCardName.text?.toString()?.trim().orEmpty() else null
                if (createNew && newCardName.isNullOrBlank()) {
                    onError("Enter a name for the new card")
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    val res = XrayProfileRepository.addProfilesToCardAsync(
                        filesDir = filesDir,
                        rawInput = rawInput,
                        customName = customName,
                        newCardName = newCardName,
                        existingTabId = if (createNew) null else selectedTabId
                    )
                    if (res.isSuccess) {
                        val (imported, skipped, targetTabId) = res.getOrThrow()
                        selectedTabId = targetTabId
                        onSuccess()
                        refreshAll()
                        val msg = if (skipped > 0) {
                            "Imported ${imported.size} profiles ($skipped skipped)"
                        } else if (imported.size == 1) {
                            "Saved ${imported.first().name}"
                        } else {
                            "Imported ${imported.size} profiles"
                        }
                        showSnack(msg)
                    } else {
                        onError(res.exceptionOrNull()?.message ?: "No valid profiles found")
                    }
                }
            }
            .show()
    }

    private fun showCardActionsDialog(tabId: String, currentName: String) {
        val currentDesync = XrayProfileRepository.getCardDialDesync(storeState, tabId)
            ?.summaryLabel()
            ?: "Inherit"
        val items = arrayOf(
            "Rename Card",
            "DPI Dial Desync ($currentDesync)"
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(currentName)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showRenameCardDialog(tabId, currentName)
                    1 -> showCardDialDesyncDialog(tabId, currentName)
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showCardDialDesyncDialog(tabId: String, cardName: String) {
        val current = XrayProfileRepository.getCardDialDesync(storeState, tabId)
            ?: DialDesyncConfig.INHERIT
        showDialDesyncDialog(
            title = "DPI Evasion • $cardName",
            subtitle = "Card override applies to all configs in this card set to Inherit. Precedence: Config > Card > Global (Off).",
            initial = current
        ) { nextConfig ->
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    XrayProfileRepository.updateCardDialDesync(filesDir, tabId, nextConfig)
                }
                if (res.isSuccess) {
                    storeState = res.getOrThrow()
                    renderTabs()
                    submitProfilesList()
                    showSnack("Card DPI Evasion set to ${nextConfig.summaryLabel()}")
                } else {
                    showSnack(res.exceptionOrNull()?.message ?: "Failed to update card DPI Evasion")
                }
            }
        }
    }

    private fun showProfileDialDesyncDialog(profile: XrayProfile) {
        val cardOverride = if (profile.subscriptionId.isNullOrBlank()) {
            storeState.manualDialDesync
        } else {
            storeState.subscriptions.firstOrNull { it.id == profile.subscriptionId }?.dialDesync
        }
        val inheritedLabel = (cardOverride?.takeIf { it.mode != DialDesyncMode.INHERIT }
            ?: DialDesyncConfig.DEFAULT_OFF).summaryLabel()
        showDialDesyncDialog(
            title = "DPI Evasion • ${profile.name}",
            subtitle = "Config override takes priority over card override. Inherit currently resolves to: $inheritedLabel.",
            initial = profile.dialDesync ?: DialDesyncConfig.INHERIT
        ) { nextConfig ->
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    XrayProfileRepository.updateProfileDialDesync(filesDir, profile.id, nextConfig)
                }
                if (res.isSuccess) {
                    val updated = withContext(Dispatchers.IO) { XrayProfileRepository.load(filesDir) }
                    storeState = updated
                    profileById = updated.profiles.associateBy { it.id }
                    submitProfilesList()
                    showSnack("DPI Evasion set to ${nextConfig.summaryLabel()}")
                } else {
                    showSnack(res.exceptionOrNull()?.message ?: "Failed to update DPI Evasion")
                }
            }
        }
    }

    private fun showDialDesyncDialog(
        title: String,
        subtitle: String,
        initial: DialDesyncConfig,
        onSave: (DialDesyncConfig) -> Unit
    ) {
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()
        val gap = (10 * density).toInt()
        val smallGap = (4 * density).toInt()
        val colorPrimaryText = ContextCompat.getColor(this, R.color.text_primary)
        val colorSurface = ContextCompat.getColor(this, R.color.surface_elevated)

        val scroll = android.widget.ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, (4 * density).toInt())
        }
        scroll.addView(container)

        if (subtitle.isNotBlank()) {
            container.addView(android.widget.TextView(this).apply {
                text = subtitle
                setTextColor(colorTextSecondary)
                textSize = 11.5f
            })
        }

        // Parse initial state
        val parsedInitial = initial.parsedDecoySpec()
        var selectedMode = when (initial.mode) {
            DialDesyncMode.INHERIT -> DialDesyncMode.OFF
            else -> initial.mode
        }
        var selectedMethod = parsedInitial.method.takeIf { it in DialDesyncConfig.DECOY_METHODS } ?: "swap"
        var selectedDnsRedirect = parsedInitial.dnsRedirect
        var selectedStrict = parsedInitial.strict
        var selectedFixedTtl = if (parsedInitial.drop == "ttl") parsedInitial.ttl else ""
        var selectedDomain = parsedInitial.sni.ifBlank { DialDesyncConfig.DEFAULT_DECOY_SNI }

        fun makeInfoIcon(tooltip: String): android.widget.TextView {
            return android.widget.TextView(this).apply {
                text = " ⓘ"
                setTextColor(colorTextSecondary)
                textSize = 13f
                setPadding((4 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
                contentDescription = tooltip
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    tooltipText = tooltip
                }
                setOnClickListener {
                    android.widget.Toast.makeText(this@XrayProfilesActivity, tooltip, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }

        fun formatDecoySpec(
            domain: String,
            dnsRedirect: Boolean,
            method: String,
            fixedTtl: String,
            strict: Boolean
        ): String {
            val cleanDomain = domain.trim().ifBlank { DialDesyncConfig.DEFAULT_DECOY_SNI }
            val ttlNum = fixedTtl.trim().toIntOrNull()?.takeIf { it in 1..255 }
            return buildString {
                if (strict) append("strict.")
                if (dnsRedirect) append("dns.")
                if (method != "swap") append(method).append('.')
                if (ttlNum != null) append(ttlNum).append('.') else append("auto.")
                append(cleanDomain)
            }
        }

        // 1. One-tap Presets row: Cloudflare (DNS) | Direct | Off
        val presetGroup = ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = false
            chipSpacingHorizontal = (6 * density).toInt()
            setPadding(0, (8 * density).toInt(), 0, 0)
        }
        val chipCloudflare = Chip(this).apply {
            id = View.generateViewId()
            text = "Cloudflare (DNS)"
            isCheckable = true
        }
        val chipDirect = Chip(this).apply {
            id = View.generateViewId()
            text = "Direct"
            isCheckable = true
        }
        val chipOff = Chip(this).apply {
            id = View.generateViewId()
            text = "Off"
            isCheckable = true
        }
        presetGroup.addView(chipCloudflare)
        presetGroup.addView(chipDirect)
        presetGroup.addView(chipOff)
        container.addView(presetGroup)

        // 2. Thin live Spec Pill
        val tvSpecPill = android.widget.TextView(this).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 12f
            setTextColor(colorAccentPrimary)
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding((12 * density).toInt(), (7 * density).toInt(), (12 * density).toInt(), (7 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 8f * density
                setColor(colorSurface)
                setStroke((1 * density).toInt(), colorAccentPrimary and 0x55FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = gap }
        }
        container.addView(tvSpecPill)

        // 3. Main view: Domain input + DNS Redirect switch
        val mainSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = smallGap }
        }
        val tilDomain = TextInputLayout(this).apply {
            hint = "Domain (e.g. chatgpt.com)"
            setPadding(0, smallGap, 0, 0)
        }
        val etDomain = TextInputEditText(this).apply {
            maxLines = 1
            setText(selectedDomain)
        }
        tilDomain.addView(etDomain)
        mainSection.addView(tilDomain)

        val dnsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, (4 * density).toInt(), 0, 0)
        }
        val switchDnsRedirect = com.google.android.material.materialswitch.MaterialSwitch(this).apply {
            text = "DNS Redirect"
            setTextColor(colorPrimaryText)
            isChecked = selectedDnsRedirect
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        dnsRow.addView(switchDnsRedirect)
        dnsRow.addView(makeInfoIcon("Dial resolved IP of domain (for CDN/Cloudflare)"))
        mainSection.addView(dnsRow)
        container.addView(mainSection)

        // Legacy raw spec input only when editing an existing OOB / TTL profile
        val tilLegacyParam = TextInputLayout(this).apply {
            hint = if (initial.mode == DialDesyncMode.TCP_OOB) "OOB offsets (e.g. 0)" else "TTL sequence (e.g. 10)"
            visibility = if (selectedMode == DialDesyncMode.TCP_OOB || selectedMode == DialDesyncMode.TTL_DESYNC) View.VISIBLE else View.GONE
            setPadding(0, smallGap, 0, 0)
        }
        val etLegacyParam = TextInputEditText(this).apply {
            maxLines = 1
            setText(initial.param)
        }
        tilLegacyParam.addView(etLegacyParam)
        container.addView(tilLegacyParam)

        // 4. Collapsible Advanced section: Method, Fixed TTL, Strict
        var advancedExpanded = false
        val tvAdvancedToggle = android.widget.TextView(this).apply {
            text = "▸ Advanced"
            setTextColor(colorTextSecondary)
            textSize = 12f
            setPadding(0, gap, 0, (4 * density).toInt())
        }
        val advancedContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, 0, 0, (4 * density).toInt())
        }

        val methodHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        methodHeader.addView(android.widget.TextView(this).apply {
            text = "Method"
            setTextColor(colorTextSecondary)
            textSize = 11f
        })
        methodHeader.addView(makeInfoIcon("Decoy framing method: swap, hello, get, post, or hex"))
        advancedContainer.addView(methodHeader)

        val methodGroup = ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
            chipSpacingHorizontal = (6 * density).toInt()
            setPadding(0, (2 * density).toInt(), 0, 0)
        }
        val methodChips = mutableMapOf<String, Chip>()
        advancedContainer.addView(methodGroup)

        val tilTtl = TextInputLayout(this).apply {
            hint = "Fixed TTL (optional, 1–255)"
            setPadding(0, smallGap, 0, 0)
        }
        val etTtl = TextInputEditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            maxLines = 1
            setText(selectedFixedTtl)
        }
        tilTtl.addView(etTtl)
        advancedContainer.addView(tilTtl)

        val strictRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, (4 * density).toInt(), 0, 0)
        }
        val switchStrict = com.google.android.material.materialswitch.MaterialSwitch(this).apply {
            text = "Strict"
            setTextColor(colorPrimaryText)
            isChecked = selectedStrict
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        strictRow.addView(switchStrict)
        strictRow.addView(makeInfoIcon("Fail handshake if decoy send fails"))
        advancedContainer.addView(strictRow)

        tvAdvancedToggle.setOnClickListener {
            advancedExpanded = !advancedExpanded
            tvAdvancedToggle.text = if (advancedExpanded) "▾ Advanced" else "▸ Advanced"
            advancedContainer.visibility = if (advancedExpanded) View.VISIBLE else View.GONE
        }

        container.addView(tvAdvancedToggle)
        container.addView(advancedContainer)

        fun buildCurrentConfig(): DialDesyncConfig {
            return when (selectedMode) {
                DialDesyncMode.INHERIT -> DialDesyncConfig.INHERIT
                DialDesyncMode.OFF -> DialDesyncConfig.DEFAULT_OFF
                DialDesyncMode.DECOY_SNI -> {
                    val rawDomain = etDomain.text?.toString()?.trim().orEmpty()
                        .ifBlank { DialDesyncConfig.DEFAULT_DECOY_SNI }
                    val rawTtl = etTtl.text?.toString()?.trim().orEmpty()
                    val spec = formatDecoySpec(
                        domain = rawDomain,
                        dnsRedirect = switchDnsRedirect.isChecked,
                        method = selectedMethod,
                        fixedTtl = rawTtl,
                        strict = switchStrict.isChecked
                    )
                    DialDesyncConfig(
                        mode = DialDesyncMode.DECOY_SNI,
                        param = spec,
                        decoyTtl = rawTtl.ifBlank { DialDesyncConfig.DEFAULT_TTL_VALUE }
                    )
                }
                DialDesyncMode.TCP_OOB -> DialDesyncConfig(
                    mode = DialDesyncMode.TCP_OOB,
                    param = etLegacyParam.text?.toString()?.trim().orEmpty()
                        .ifBlank { DialDesyncConfig.DEFAULT_OOB_SPEC }
                )
                DialDesyncMode.TTL_DESYNC -> DialDesyncConfig(
                    mode = DialDesyncMode.TTL_DESYNC,
                    param = etLegacyParam.text?.toString()?.trim().orEmpty()
                        .ifBlank { DialDesyncConfig.DEFAULT_TTL_VALUE }
                )
            }
        }

        var updatingUi = false
        fun refreshUi() {
            val isDecoy = selectedMode == DialDesyncMode.DECOY_SNI
            val isLegacy = selectedMode == DialDesyncMode.TCP_OOB || selectedMode == DialDesyncMode.TTL_DESYNC
            mainSection.visibility = if (isDecoy) View.VISIBLE else View.GONE
            tilLegacyParam.visibility = if (isLegacy) View.VISIBLE else View.GONE
            tvAdvancedToggle.visibility = if (isDecoy) View.VISIBLE else View.GONE
            if (!isDecoy) {
                advancedContainer.visibility = View.GONE
            } else if (advancedExpanded) {
                advancedContainer.visibility = View.VISIBLE
            }
            val cfg = buildCurrentConfig()
            val specText = cfg.toDpiEvasionSpec() ?: "off"
            tvSpecPill.text = specText
            tvSpecPill.setTextColor(if (cfg.isActive) colorAccentPrimary else colorTextSecondary)
            updatingUi = true
            when {
                selectedMode == DialDesyncMode.OFF -> chipOff.isChecked = true
                isDecoy && switchDnsRedirect.isChecked -> chipCloudflare.isChecked = true
                isDecoy && !switchDnsRedirect.isChecked -> chipDirect.isChecked = true
                else -> presetGroup.clearCheck()
            }
            updatingUi = false
        }

        for (method in DialDesyncConfig.DECOY_METHODS) {
            val chip = Chip(this).apply {
                id = View.generateViewId()
                text = method
                isCheckable = true
                isChecked = method == selectedMethod
                setOnClickListener {
                    selectedMethod = method
                    refreshUi()
                }
            }
            methodChips[method] = chip
            methodGroup.addView(chip)
        }

        chipCloudflare.setOnClickListener {
            if (updatingUi) return@setOnClickListener
            selectedMode = DialDesyncMode.DECOY_SNI
            selectedDnsRedirect = true
            switchDnsRedirect.isChecked = true
            if (etDomain.text.isNullOrBlank()) etDomain.setText(DialDesyncConfig.DEFAULT_DECOY_SNI)
            refreshUi()
        }
        chipDirect.setOnClickListener {
            if (updatingUi) return@setOnClickListener
            selectedMode = DialDesyncMode.DECOY_SNI
            selectedDnsRedirect = false
            switchDnsRedirect.isChecked = false
            if (etDomain.text.isNullOrBlank()) etDomain.setText(DialDesyncConfig.DEFAULT_DECOY_SNI)
            refreshUi()
        }
        chipOff.setOnClickListener {
            if (updatingUi) return@setOnClickListener
            selectedMode = DialDesyncMode.OFF
            refreshUi()
        }

        switchDnsRedirect.setOnCheckedChangeListener { _, isChecked ->
            selectedDnsRedirect = isChecked
            if (!updatingUi) refreshUi()
        }
        switchStrict.setOnCheckedChangeListener { _, isChecked ->
            selectedStrict = isChecked
            if (!updatingUi) refreshUi()
        }

        val watcher = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!updatingUi) refreshUi()
            }
        }
        etDomain.addTextChangedListener(watcher)
        etTtl.addTextChangedListener(watcher)
        etLegacyParam.addTextChangedListener(watcher)

        refreshUi()

        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(scroll)
            .setNeutralButton("Inherit") { _, _ ->
                onSave(DialDesyncConfig.INHERIT)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                onSave(buildCurrentConfig())
            }
            .show()
    }

    private fun showRenameCardDialog(tabId: String, currentName: String) {
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()

        val til = TextInputLayout(this).apply {
            hint = "Card name"
            setPadding(padH, padV, padH, 0)
        }
        val et = TextInputEditText(this).apply {
            maxLines = 1
            setText(currentName)
            setSelection(text?.length ?: 0)
        }
        til.addView(et)

        MaterialAlertDialogBuilder(this)
            .setTitle("Rename Card")
            .setView(til)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val nextName = et.text?.toString()?.trim().orEmpty()
                if (nextName.isBlank()) {
                    showSnack("Card name cannot be empty")
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    val res = withContext(Dispatchers.IO) {
                        XrayProfileRepository.renameGroup(filesDir, tabId, nextName)
                    }
                    if (res.isSuccess) {
                        storeState = res.getOrThrow()
                        renderTabs()
                        showSnack("Renamed card to $nextName")
                    } else {
                        showSnack(res.exceptionOrNull()?.message ?: "Rename failed")
                    }
                }
            }
            .show()
    }

    private fun decodeQrFromGalleryUri(uri: Uri) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                QrCodeHelper.decodeQrFromUri(contentResolver, uri)
            }
            if (result.isSuccess) {
                handleDecodedQrText(result.getOrThrow())
            } else {
                showSnack("No QR code found in selected image")
            }
        }
    }

    private fun handleDecodedQrText(decodedText: String) {
        val target = pendingQrTargetInput
        pendingQrTargetInput = null
        if (target != null && target.isAttachedToWindow) {
            target.setText(decodedText)
            showSnack("QR code decoded")
            return
        }

        lifecycleScope.launch {
            val isSingleJson = decodedText.startsWith("{")
            val nonEmptyLines = decodedText.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }

            if (!isSingleJson && nonEmptyLines.size > 1) {
                val bulkRes = withContext(Dispatchers.IO) {
                    XrayProfileRepository.addProfilesBulk(filesDir, decodedText)
                }
                if (bulkRes.isSuccess) {
                    val (imported, _) = bulkRes.getOrThrow()
                    refreshAll()
                    showSnack("Imported ${imported.size} profiles from QR")
                } else {
                    showSnack(bulkRes.exceptionOrNull()?.message ?: "Invalid QR profile")
                }
            } else {
                val res = withContext(Dispatchers.IO) {
                    XrayProfileRepository.addProfile(filesDir, decodedText)
                }
                if (res.isSuccess) {
                    refreshAll()
                    showSnack("Imported ${res.getOrThrow().name} from QR")
                } else {
                    showSnack(res.exceptionOrNull()?.message ?: "Unsupported QR payload")
                }
            }
        }
    }

    private fun showShareQrSheet(profile: XrayProfile) {
        lifecycleScope.launch {
            val qrResult = withContext(Dispatchers.IO) {
                QrCodeHelper.renderQrBitmap(profile.rawUriOrJson, sizePx = 640)
            }
            if (qrResult.isFailure) {
                showSnack("Profile is too large for a QR code — use Copy URI or Export instead")
                return@launch
            }

            val dialog = BottomSheetDialog(
                this@XrayProfilesActivity,
                com.google.android.material.R.style.Theme_Design_BottomSheetDialog
            )
            val qrBinding = DialogShareQrBinding.inflate(layoutInflater)
            dialog.setContentView(qrBinding.root)

            qrBinding.tvQrProfileName.text = profile.name
            qrBinding.tvQrProtocolBadge.text = profile.protocol
            qrBinding.ivQrCode.setImageBitmap(qrResult.getOrThrow())
            qrBinding.btnQrCopyUri.setOnClickListener {
                copyProfileUri(profile)
            }
            qrBinding.btnQrClose.setOnClickListener {
                dialog.dismiss()
            }
            dialog.show()
        }
    }

    private fun copyProfileUri(profile: XrayProfile) {
        val cm = getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText("Xray Profile", profile.rawUriOrJson))
        showSnack("Copied ${profile.name} URI to clipboard")
    }

    private fun showExportOptionsDialog() {
        val profiles = storeState.profiles
        if (profiles.isEmpty()) {
            showSnack("No profiles to export")
            return
        }
        val options = arrayOf(
            getString(R.string.action_copy_all_uris),
            getString(R.string.action_save_to_file)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.action_export_profiles))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val payload = XrayProfileRepository.exportAllUris(profiles)
                        val cm = getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("Xray Profiles", payload))
                        showSnack("Copied ${profiles.size} profile URIs to clipboard")
                    }
                    1 -> {
                        exportProfilesDocLauncher.launch("aether-xray-profiles.txt")
                    }
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showImportSubscriptionDialog(parentSheet: BottomSheetDialog?) {
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (8 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }
        val tilName = TextInputLayout(this).apply {
            hint = "Subscription Name (optional)"
        }
        val etName = TextInputEditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            maxLines = 1
        }
        tilName.addView(etName)

        val tilUrl = TextInputLayout(this).apply {
            hint = "https://example.com/sub"
            setPadding(0, (8 * density).toInt(), 0, 0)
        }
        val etUrl = TextInputEditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            maxLines = 2
            val clip = getSystemService(ClipboardManager::class.java)
                ?.primaryClip?.getItemAt(0)?.coerceToText(this@XrayProfilesActivity)?.toString()?.trim().orEmpty()
            if (clip.startsWith("http://", ignoreCase = true) || clip.startsWith("https://", ignoreCase = true)) {
                setText(clip)
            }
        }
        tilUrl.addView(etUrl)
        container.addView(tilName)
        container.addView(tilUrl)

        MaterialAlertDialogBuilder(this)
            .setTitle("Import Subscription")
            .setMessage("Fetch base64 or plain multi-line Xray URIs into a dedicated subscription tab.")
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Import") { _, _ ->
                val urlStr = etUrl.text?.toString()?.trim().orEmpty()
                val customSubName = etName.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                if (!urlStr.startsWith("http://", ignoreCase = true) && !urlStr.startsWith("https://", ignoreCase = true)) {
                    showSnack("Enter a valid http:// or https:// subscription URL")
                } else {
                    parentSheet?.dismiss()
                    importSubscriptionFromUrl(urlStr, customSubName)
                }
            }
            .show()
    }

    private fun importSubscriptionFromUrl(urlStr: String, customSubName: String? = null) {
        showSnack("Fetching subscription…")
        val subId = java.util.UUID.randomUUID().toString()
        val subName = customSubName ?: XrayProfileRepository.defaultSubscriptionNameFromUrl(urlStr)
        lifecycleScope.launch {
            val result = runCatching {
                val body = withContext(Dispatchers.IO) { fetchSubscriptionBody(urlStr) }
                XrayProfileRepository.addSubscriptionPayloadAsync(
                    filesDir = filesDir,
                    rawPayload = body,
                    subscriptionId = subId,
                    subscriptionName = subName,
                    subscriptionUrl = urlStr
                ).getOrThrow()
            }
            if (result.isSuccess) {
                val (imported, skipped) = result.getOrThrow()
                selectedTabId = subId
                refreshAll()
                val msg = if (skipped > 0) {
                    "Imported ${imported.size} profiles to '$subName' ($skipped skipped)"
                } else {
                    "Imported ${imported.size} profiles to '$subName'"
                }
                showSnack(msg)
            } else {
                showSnack("Subscription import failed: ${result.exceptionOrNull()?.message ?: "unknown error"}")
            }
        }
    }

    private fun refreshSelectedSubscription() {
        val sub = XrayProfileRepository.extractSubscriptions(storeState)
            .firstOrNull { it.id == selectedTabId } ?: return
        val urlStr = sub.url?.takeIf { it.isNotBlank() } ?: run {
            showSnack("No URL saved for this subscription")
            return
        }
        showSnack("Refreshing ${sub.name}…")
        lifecycleScope.launch {
            val result = runCatching {
                val body = withContext(Dispatchers.IO) { fetchSubscriptionBody(urlStr) }
                XrayProfileRepository.replaceSubscriptionProfilesAsync(
                    filesDir = filesDir,
                    subscriptionId = sub.id,
                    rawPayload = body
                ).getOrThrow()
            }
            if (result.isSuccess) {
                val (imported, skipped) = result.getOrThrow()
                refreshAll()
                val msg = if (skipped > 0) {
                    "Refreshed ${sub.name}: ${imported.size} profiles ($skipped skipped)"
                } else {
                    "Refreshed ${sub.name}: ${imported.size} profiles"
                }
                showSnack(msg)
            } else {
                showSnack("Refresh failed: ${result.exceptionOrNull()?.message ?: "unknown error"}")
            }
        }
    }

    private fun fetchSubscriptionBody(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "AetherVPN/1.1.0")
        }
        return try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code from subscription server" }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buf = CharArray(8192)
                val sb = StringBuilder()
                var total = 0
                var read = reader.read(buf)
                while (read != -1 && total < 2 * 1024 * 1024) {
                    sb.append(buf, 0, read)
                    total += read
                    read = reader.read(buf)
                }
                sb.toString()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun showTestAllWorkerDialog() {
        if (testAllJob?.isActive == true) {
            showSnack("Test All is already running")
            return
        }
        val scopedSnapshot = XrayProfileRepository.filterProfilesForTestAll(storeState.profiles, selectedTabId)
        if (scopedSnapshot.isEmpty()) {
            showSnack("No profiles in this card to test")
            return
        }

        lifecycleScope.launch {
            val cfg = withContext(Dispatchers.IO) { VpnConfig.load(this@XrayProfilesActivity) }
            val activeUrl = cfg.effectiveXraySpeedTestUrl()
            val cardLabel = if (selectedTabId == XrayProfileRepository.TAB_ALL_ID) {
                getString(R.string.tab_all_profiles)
            } else {
                currentCardDisplayName()
            }

            val density = resources.displayMetrics.density
            val padH = (20 * density).toInt()
            val padV = (8 * density).toInt()
            val container = LinearLayout(this@XrayProfilesActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(padH, padV, padH, 0)
            }
            val tvMeta = android.widget.TextView(this@XrayProfilesActivity).apply {
                text = "Card: $cardLabel (${scopedSnapshot.size} configs)\nTest URL: $activeUrl\nSingle Xray core + persistent api-loop"
                setTextColor(colorTextSecondary)
                textSize = 12f
            }
            val tvWorkersLabel = android.widget.TextView(this@XrayProfilesActivity).apply {
                val initial = io.aethervpn.android.core.ConfigTesterEngine.clampTesterWorkers(storeState.testerWorkers)
                text = "Parallel workers: $initial"
                setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
                textSize = 13f
            }
            var chosenWorkers = io.aethervpn.android.core.ConfigTesterEngine.clampTesterWorkers(storeState.testerWorkers)
            val tvWorkersWarn = android.widget.TextView(this@XrayProfilesActivity).apply {
                text = "Higher workers increase heat, battery, and DPI load."
                setTextColor(android.graphics.Color.parseColor("#D29922"))
                textSize = 11f
                visibility = if (chosenWorkers > io.aethervpn.android.core.ConfigTesterEngine.DEFAULT_WORKERS) View.VISIBLE else View.GONE
            }
            val slider = com.google.android.material.slider.Slider(this@XrayProfilesActivity).apply {
                valueFrom = io.aethervpn.android.core.ConfigTesterEngine.MIN_WORKERS.toFloat()
                valueTo = io.aethervpn.android.core.ConfigTesterEngine.MAX_WORKERS.toFloat()
                stepSize = 1f
                value = chosenWorkers.toFloat()
                labelBehavior = com.google.android.material.slider.LabelFormatter.LABEL_GONE
                addOnChangeListener { _, v, _ ->
                    chosenWorkers = io.aethervpn.android.core.ConfigTesterEngine.clampTesterWorkers(v.toInt())
                    tvWorkersLabel.text = "Parallel workers: $chosenWorkers"
                    tvWorkersWarn.visibility = if (chosenWorkers > io.aethervpn.android.core.ConfigTesterEngine.DEFAULT_WORKERS) View.VISIBLE else View.GONE
                }
            }

            container.addView(tvMeta)
            container.addView(tvWorkersLabel)
            container.addView(slider)
            container.addView(tvWorkersWarn)

            MaterialAlertDialogBuilder(this@XrayProfilesActivity)
                .setTitle("Test Active Card")
                .setView(container)
                .setNeutralButton("Find Best (2-Stage)") { _, _ ->
                    ConfigTesterDialog.show(
                        context = this@XrayProfilesActivity,
                        scope = lifecycleScope,
                        cardLabel = cardLabel,
                        profiles = scopedSnapshot,
                        storeState = storeState,
                        config = cfg,
                        onSelectProfile = { best ->
                            lifecycleScope.launch(Dispatchers.IO) {
                                val updated = XrayProfileRepository.setActiveProfile(filesDir, best.profileId)
                                withContext(Dispatchers.Main) {
                                    storeState = updated
                                    profileById = updated.profiles.associateBy { it.id }
                                    submitProfilesList()
                                    val speedLabel = best.medianSpeedKbps?.let { " • ${XrayEngineManager.formatSpeedRate(it)}" }.orEmpty()
                                    val latLabel = best.latencyMs?.let { "${it} ms" }.orEmpty()
                                    showSnack("Selected #${best.rank} ${best.name} ($latLabel$speedLabel)")
                                }
                            }
                        },
                        onCompleted = { results ->
                            val (batch, _) = io.aethervpn.android.core.ConfigTesterEngine.mapResultsToProfileBatch(
                                results = results,
                                profiles = scopedSnapshot,
                                storeState = storeState
                            )
                            if (batch.isNotEmpty()) {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    val updated = XrayProfileRepository.batchUpdateTestResults(filesDir, batch)
                                    withContext(Dispatchers.Main) {
                                        storeState = updated
                                        profileById = updated.profiles.associateBy { it.id }
                                        submitProfilesList()
                                    }
                                }
                            }
                        }
                    )
                }
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton("Start Test") { _, _ ->
                    val clamped = io.aethervpn.android.core.ConfigTesterEngine.clampTesterWorkers(chosenWorkers)
                    lifecycleScope.launch(Dispatchers.IO) {
                        val updated = XrayProfileRepository.setTesterWorkers(filesDir, clamped)
                        withContext(Dispatchers.Main) {
                            storeState = updated
                        }
                    }
                    runTestAll(workers = clamped, cfg = cfg, snapshot = scopedSnapshot)
                }
                .show()
        }
    }

    private fun runTestAll(
        workers: Int = storeState.testerWorkers,
        cfg: VpnConfig? = null,
        snapshot: List<XrayProfile> = XrayProfileRepository.filterProfilesForTestAll(storeState.profiles, selectedTabId)
    ) {
        if (testAllJob?.isActive == true) {
            showSnack("Test All is already running")
            return
        }
        if (snapshot.isEmpty()) {
            showSnack("No profiles in this card to test")
            return
        }
        val concurrency = io.aethervpn.android.core.ConfigTesterEngine.clampTesterWorkers(workers)
        val tabSnapshot = selectedTabId

        testAllJob = lifecycleScope.launch {
            binding.layoutTestAllProgress.visibility = View.VISIBLE
            binding.tvTestAllStatus.text = "Starting single Xray core ($concurrency workers)…"
            val resolvedCfg = cfg ?: withContext(Dispatchers.IO) { VpnConfig.load(this@XrayProfilesActivity) }
            val xrayBin = XrayEngineManager.findXrayBinary(this@XrayProfilesActivity)
            if (xrayBin == null) {
                binding.layoutTestAllProgress.visibility = View.GONE
                showSnack("Xray-core binary (libxray.so) not found")
                return@launch
            }

            val stateSnapshot = storeState
            val dedupe = io.aethervpn.android.core.ConfigTesterEngine.dedupeConfigs(snapshot, stateSnapshot)
            val unsupportedIds = snapshot.filterNot {
                io.aethervpn.android.core.XrayConfigBuilder.isXrayCompatible(it.rawUriOrJson)
            }.map { it.id }

            val options = io.aethervpn.android.core.TesterOptions(
                maxWorkers = concurrency,
                gcPercent = io.aethervpn.android.core.ConfigTesterEngine.normalizeGcPercent(stateSnapshot.testerGcPercent),
                pingTimeoutMs = io.aethervpn.android.core.TesterOptions.DEFAULT_PING_TIMEOUT_MS,
                speedTopK = 0, // Stage-1 liveness/ping only for Test All
                testUrl = resolvedCfg.effectiveXraySpeedTestUrl(),
                speedTestUrl = resolvedCfg.effectiveXraySpeedTestUrl(),
                logLevel = resolvedCfg.xrayLogLevel,
                dpiTuning = resolvedCfg.dpiEvasionTuningParams()
            )
            val workDir = java.io.File(cacheDir, "xray-tester").apply { mkdirs() }
            val runner = io.aethervpn.android.core.ConfigTesterRunner(
                hostLifecycle = io.aethervpn.android.core.ProcessTesterHostLifecycle(xrayBin, workDir),
                apiClient = io.aethervpn.android.core.PersistentXrayApiClient(xrayBin, workDir),
                probeDriver = io.aethervpn.android.core.DefaultTesterProbeDriver(),
                thermalGuard = io.aethervpn.android.core.AndroidThermalGuard(this@XrayProfilesActivity)
            )

            var latestResults: List<io.aethervpn.android.core.TesterResult> = emptyList()
            var completedNormally = false
            var runError: String? = null
            val lastUiRefreshMs = java.util.concurrent.atomic.AtomicLong(0L)

            // Mark unsupported protocols failed immediately without launching Xray for them.
            val unsupportedBatch = HashMap<String, Triple<Long?, String?, String?>>()
            for (uid in unsupportedIds) {
                testErrors[uid] = "Unsupported protocol"
                unsupportedBatch[uid] = Triple(XrayProfileRepository.FAILED_PING_MS, null, null)
            }

            try {
                if (dedupe.uniqueItems.isNotEmpty()) {
                    val outcome = runner.run(
                        items = dedupe.uniqueItems,
                        options = options,
                        duplicatesRemoved = dedupe.duplicatesRemoved,
                        onProgress = { p ->
                            latestResults = p.currentResults
                            val now = android.os.SystemClock.uptimeMillis()
                            val prev = lastUiRefreshMs.get()
                            val isTerminal = p.stage == io.aethervpn.android.core.TesterStage.DONE ||
                                p.stage == io.aethervpn.android.core.TesterStage.CANCELLED ||
                                p.stage == io.aethervpn.android.core.TesterStage.COOLING
                            if (isTerminal || p.completed == p.total || (now - prev >= 150L && lastUiRefreshMs.compareAndSet(prev, now))) {
                                lifecycleScope.launch(Dispatchers.Main.immediate) {
                                    binding.tvTestAllStatus.text = when (p.stage) {
                                        io.aethervpn.android.core.TesterStage.STARTING_CORE ->
                                            "Starting single Xray core ($concurrency workers)…"
                                        io.aethervpn.android.core.TesterStage.COOLING ->
                                            "Cooling down (device warm) — auto-resuming…"
                                        else ->
                                            "Tested ${p.completed} / ${p.total} (${p.aliveCount} passed)"
                                    }
                                }
                            }
                        }
                    )
                    latestResults = outcome.results
                    runError = outcome.error
                    completedNormally = !outcome.cancelled && outcome.error == null && isActive
                } else {
                    completedNormally = isActive
                }
            } finally {
                val (mappedBatch, mappedErrors) = io.aethervpn.android.core.ConfigTesterEngine.mapResultsToProfileBatch(
                    results = latestResults,
                    profiles = snapshot,
                    storeState = stateSnapshot
                )
                val fullBatch = HashMap<String, Triple<Long?, String?, String?>>(unsupportedBatch)
                fullBatch.putAll(mappedBatch)
                for ((id, err) in mappedErrors) testErrors[id] = err
                for (id in mappedBatch.keys) {
                    if (!mappedErrors.containsKey(id)) testErrors.remove(id)
                }

                if (fullBatch.isNotEmpty()) {
                    val updated = withContext(Dispatchers.IO) {
                        XrayProfileRepository.batchUpdateTestResults(filesDir, fullBatch)
                    }
                    storeState = updated
                    profileById = updated.profiles.associateBy { it.id }
                }
                if (completedNormally) {
                    val failedSnapshot = testErrors.keys.toSet()
                    val sortedState = withContext(Dispatchers.IO) {
                        XrayProfileRepository.sortProfilesByPing(
                            filesDir = filesDir,
                            tabId = tabSnapshot,
                            failedIds = failedSnapshot
                        )
                    }
                    storeState = sortedState
                    profileById = sortedState.profiles.associateBy { it.id }
                    val passedCount = fullBatch.values.count { XrayProfileRepository.isHealthyLatency(it.first) }
                    showSnack("Tested ${snapshot.size} profiles ($passedCount passed) — sorted by ping")
                } else if (runError != null) {
                    showSnack("Test All failed: $runError")
                }
                testingIds.clear()
                binding.layoutTestAllProgress.visibility = View.GONE
                submitProfilesList()
            }
        }
    }

    private fun cancelTestAll() {
        testAllJob?.cancel()
        testAllJob = null
        testingIds.clear()
        binding.layoutTestAllProgress.visibility = View.GONE
        submitProfilesList()
        showSnack("Test All cancelled")
    }

    private fun runSpeedProbe() {
        val state = VpnStateStore.state.value
        if (state.phase != TunnelPhase.VPN_CONNECTED) {
            showSnack("Connect VPN in Xray mode first to probe live SOCKS5 throughput")
            return
        }
        showSnack("Running 256KB direct SOCKS5 speed probe…")
        lifecycleScope.launch {
            val cfg = withContext(Dispatchers.IO) { VpnConfig.load(this@XrayProfilesActivity) }
            val probe = withContext(Dispatchers.IO) {
                XrayEngineManager.runDirectSocks5SpeedProbe(socksPort = cfg.effectiveSocksPort)
            }
            val line = XrayEngineManager.formatSpeedProbeLog(probe)
            DiagnosticsLog.record("Xray", line)
            showSnack(line)
        }
    }

    private fun sortByPing() {
        val tabSnapshot = selectedTabId
        val visibleCount = XrayProfileRepository.filterProfilesByTab(storeState.profiles, tabSnapshot).size
        if (visibleCount < 2) return
        val failedSnapshot = testErrors.keys.toSet()
        lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                XrayProfileRepository.sortProfilesByPing(
                    filesDir = filesDir,
                    tabId = tabSnapshot,
                    failedIds = failedSnapshot
                )
            }
            storeState = updated
            profileById = updated.profiles.associateBy { it.id }
            renderList()
            showSnack("Sorted by speed (fastest first)")
        }
    }

    private fun enterSelectionMode(initialProfileId: String? = null) {
        isSelectionMode = true
        multiSelectedIds.clear()
        if (initialProfileId != null) {
            multiSelectedIds.add(initialProfileId)
        }
        updateMultiSelectBar()
        submitProfilesList()
    }

    private fun exitSelectionMode() {
        isSelectionMode = false
        multiSelectedIds.clear()
        updateMultiSelectBar()
        submitProfilesList()
    }

    private fun toggleProfileSelection(profileId: String) {
        if (!multiSelectedIds.add(profileId)) {
            multiSelectedIds.remove(profileId)
        }
        updateMultiSelectBar()
        submitProfilesList()
    }

    private fun selectAllVisibleProfiles() {
        val visible = XrayProfileRepository.filterProfiles(
            profiles = storeState.profiles,
            tabId = selectedTabId,
            query = searchQuery,
            aliveOnly = aliveOnlyFilter,
            hostProvider = { serverPreviewCache[it.id].orEmpty() }
        )
        visible.forEach { multiSelectedIds.add(it.id) }
        updateMultiSelectBar()
        submitProfilesList()
    }

    private fun updateMultiSelectBar() {
        if (!isSelectionMode) {
            binding.layoutMultiSelectBar.visibility = View.GONE
            return
        }
        binding.layoutMultiSelectBar.visibility = View.VISIBLE
        val count = multiSelectedIds.size
        binding.tvSelectedCount.text = "$count selected"
        binding.btnDeleteSelected.isEnabled = count > 0
    }

    private fun confirmDeleteSelectedProfiles() {
        val idsToDelete = multiSelectedIds.toSet()
        if (idsToDelete.isEmpty()) return
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Selected Configs")
            .setMessage("Delete ${idsToDelete.size} selected config(s)?")
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                lifecycleScope.launch {
                    val updated = withContext(Dispatchers.IO) {
                        XrayProfileRepository.deleteProfiles(filesDir, idsToDelete)
                    }
                    idsToDelete.forEach { id ->
                        testingIds.remove(id)
                        testProgressMap.remove(id)
                        testErrors.remove(id)
                        testSpeeds.remove(id)
                        serverPreviewCache.remove(id)
                        protocolBadgeCache.remove(id)
                    }
                    storeState = updated
                    profileById = updated.profiles.associateBy { it.id }
                    isSelectionMode = false
                    multiSelectedIds.clear()
                    updateMultiSelectBar()
                    renderTabs()
                    renderList()
                    showSnack("Deleted ${idsToDelete.size} config(s)")
                }
            }
            .show()
    }

    private fun runProfileTest(profile: XrayProfile) {
        if (!testingIds.add(profile.id)) return
        testProgressMap.remove(profile.id)
        testErrors.remove(profile.id)
        testSpeeds.remove(profile.id)
        submitProfilesList()

        lifecycleScope.launch {
            var lastProgressUiMs = 0L
            try {
                val cfg = withContext(Dispatchers.IO) { VpnConfig.load(this@XrayProfilesActivity) }
                val effectiveDesync = XrayProfileRepository.resolveEffectiveDialDesync(
                    state = storeState,
                    profile = profile
                )
                val result = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(42_000L) {
                        XrayEngineManager.runEphemeralTraceAndSpeedTest(
                            context = this@XrayProfilesActivity,
                            config = cfg,
                            rawUriOrJson = profile.rawUriOrJson,
                            dialDesync = effectiveDesync,
                            onSpeedProgress = { progress ->
                                val now = SystemClock.uptimeMillis()
                                if (now - lastProgressUiMs >= 350L || progress.percent >= 100) {
                                    lastProgressUiMs = now
                                    if (testingIds.contains(profile.id)) {
                                        testProgressMap[profile.id] = progress.percent
                                        testSpeeds[profile.id] = XrayEngineManager.formatSpeedRate(progress.kbPerSec)
                                        runOnUiThread {
                                            if (!isFinishing && !isDestroyed && testingIds.contains(profile.id)) {
                                                submitProfilesList()
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    } ?: Result.failure(IllegalStateException("Config test timed out"))
                }
                if (result.isSuccess) {
                    val res = result.getOrThrow()
                    val v = res.validation
                    if (!XrayProfileRepository.isHealthyLatency(v.latencyMs)) {
                        val err = "Timeout (no valid numeric ping)"
                        DiagnosticsLog.record("Xray", "Test '${profile.name}' (Direct) failed: $err")
                        testErrors[profile.id] = err
                        val failedState = withContext(Dispatchers.IO) {
                            XrayProfileRepository.updateTestResult(
                                filesDir = filesDir,
                                profileId = profile.id,
                                pingMs = XrayProfileRepository.FAILED_PING_MS,
                                exitIp = profile.lastExitIp,
                                country = profile.lastCountry
                            )
                        }
                        storeState = failedState
                        profileById = failedState.profiles.associateBy { it.id }
                    } else {
                        val speedProbeErr = res.speedProbe.exceptionOrNull()
                        val speedLabel = if (res.speedProbe.isSuccess) {
                            XrayEngineManager.formatSpeedRate(res.speedProbe.getOrThrow().kbPerSec)
                        } else if (speedProbeErr is SpeedProbeStalledException) {
                            "${speedProbeErr.percentReached}% • ${XrayEngineManager.formatSpeedRate(speedProbeErr.partialKbPerSec)}"
                        } else {
                            XrayEngineManager.formatCompactSpeedBadge(res.speedProbe)
                        }
                        testSpeeds[profile.id] = speedLabel
                        val updatedState = withContext(Dispatchers.IO) {
                            XrayProfileRepository.updateTestResult(
                                filesDir = filesDir,
                                profileId = profile.id,
                                pingMs = v.latencyMs,
                                exitIp = v.publicIp,
                                country = v.colo
                            )
                        }
                        storeState = updatedState
                        profileById = updatedState.profiles.associateBy { it.id }
                        DiagnosticsLog.record(
                            "Xray",
                            "Test '${profile.name}' (Direct): ${v.publicIp} • ${v.latencyMs}ms • $speedLabel"
                        )
                        if (!isFinishing && !isDestroyed) {
                            showSnack("${v.publicIp} • ${v.latencyMs}ms • $speedLabel")
                        }
                    }
                } else {
                    val err = result.exceptionOrNull()?.message ?: "Trace test failed"
                    DiagnosticsLog.record("Xray", "Test '${profile.name}' (Direct) failed: $err")
                    testErrors[profile.id] = err
                    val failedState = withContext(Dispatchers.IO) {
                        XrayProfileRepository.updateTestResult(
                            filesDir = filesDir,
                            profileId = profile.id,
                            pingMs = XrayProfileRepository.FAILED_PING_MS,
                            exitIp = profile.lastExitIp,
                            country = profile.lastCountry
                        )
                    }
                    storeState = failedState
                    profileById = failedState.profiles.associateBy { it.id }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val err = t.message ?: t.javaClass.simpleName
                DiagnosticsLog.record("Xray", "Test '${profile.name}' error: $err")
                testErrors[profile.id] = err
                val failedState = withContext(Dispatchers.IO) {
                    XrayProfileRepository.updateTestResult(
                        filesDir = filesDir,
                        profileId = profile.id,
                        pingMs = XrayProfileRepository.FAILED_PING_MS,
                        exitIp = profile.lastExitIp,
                        country = profile.lastCountry
                    )
                }
                storeState = failedState
                profileById = failedState.profiles.associateBy { it.id }
            } finally {
                testingIds.remove(profile.id)
                testProgressMap.remove(profile.id)
                if (!isFinishing && !isDestroyed) {
                    submitProfilesList()
                }
            }
        }
    }

    private fun showExportXrayJsonSheet(profile: XrayProfile) {
        lifecycleScope.launch {
            val jsonResult = withContext(Dispatchers.IO) {
                val cfg = VpnConfig.load(this@XrayProfilesActivity)
                val effectiveDesync = XrayProfileRepository.resolveEffectiveDialDesync(storeState, profile)
                XrayConfigBuilder.exportPrettyRuntimeConfig(
                    rawUriOrJson = profile.rawUriOrJson,
                    config = cfg,
                    dialDesync = effectiveDesync
                )
            }
            if (jsonResult.isFailure) {
                showSnack("Failed to generate JSON: ${jsonResult.exceptionOrNull()?.message ?: "unknown error"}")
                return@launch
            }
            val prettyJson = jsonResult.getOrThrow()
            val dialog = BottomSheetDialog(
                this@XrayProfilesActivity,
                com.google.android.material.R.style.Theme_Design_BottomSheetDialog
            )
            val sheetBinding = DialogExportXrayJsonBinding.inflate(layoutInflater)
            dialog.setContentView(sheetBinding.root)
            sheetBinding.tvExportJsonSubtitle.text = profile.name
            sheetBinding.tvExportJsonPreview.text = prettyJson
            sheetBinding.btnCopyExportJson.setOnClickListener {
                val cm = getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("${profile.name} Xray JSON", prettyJson))
                Toast.makeText(this@XrayProfilesActivity, "Xray JSON copied to clipboard", Toast.LENGTH_SHORT).show()
            }
            sheetBinding.btnSaveExportJson.setOnClickListener {
                val safeName = profile.name.replace(Regex("[^a-zA-Z0-9._-]+"), "_").trim('_').ifBlank { "xray-profile" }
                pendingExportJsonPayload = prettyJson
                exportSingleJsonDocLauncher.launch("$safeName.json")
                dialog.dismiss()
            }
            dialog.show()
        }
    }

    private fun observeVpnStateForConnectBar() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                VpnStateStore.state.collect { snapshot ->
                    renderConnectBar(snapshot)
                    syncActiveProfileExitFromSnapshot(snapshot)
                    updateConnectBarTicker(snapshot)
                }
            }
        }
    }

    private fun updateConnectBarTicker(snapshot: TunnelSnapshot) {
        if (snapshot.phase == TunnelPhase.VPN_CONNECTED && snapshot.connectedSinceMs > 0L) {
            if (connectBarTickerJob?.isActive != true) {
                connectBarTickerJob = lifecycleScope.launch {
                    repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (isActive) {
                            delay(1_000L)
                            val cur = VpnStateStore.state.value
                            if (cur.phase != TunnelPhase.VPN_CONNECTED) break
                            renderConnectBar(cur)
                        }
                    }
                }
            }
        } else {
            connectBarTickerJob?.cancel()
            connectBarTickerJob = null
        }
    }

    private fun renderConnectBar(snapshot: TunnelSnapshot) {
        val activeName = storeState.activeProfile?.name
        val state = XrayConnectBarStateMachine.derive(
            snapshot = snapshot,
            activeProfileName = activeName,
            nowMs = System.currentTimeMillis(),
            exitCheckFailedOverride = if (snapshot.phase == TunnelPhase.VPN_CONNECTED) snapshot.exitCheckFailed else null,
            switchErrorOverride = if (snapshot.phase == TunnelPhase.VPN_CONNECTED && !snapshot.errorMessage.isNullOrBlank()) {
                snapshot.errorMessage
            } else {
                null
            },
            isSwitching = snapshot.isSwitchingProfile
        )
        binding.tvConnectBarName.text = state.activeConfigName
        binding.tvConnectBarStatus.text = state.statusLine
        binding.tvConnectBarStatus.setTextColor(
            when {
                state.status == ConnectBarStatus.FAILED || state.exitCheckFailed -> colorErrorText
                state.status == ConnectBarStatus.CONNECTED -> colorLogSuccess
                state.status == ConnectBarStatus.CONNECTING -> colorAccentPrimary
                else -> colorTextSecondary
            }
        )
        binding.btnConnectBarAction.text = state.buttonLabel
        binding.btnConnectBarAction.isEnabled = !state.isSwitching && snapshot.phase != TunnelPhase.DISCONNECTING
    }

    private fun syncActiveProfileExitFromSnapshot(snapshot: TunnelSnapshot) {
        if (snapshot.phase != TunnelPhase.VPN_CONNECTED) {
            lastRenderedExitKey = null
            return
        }
        val activeId = storeState.activeProfileId ?: return
        val ip = snapshot.verifiedPublicIp?.takeIf { it.isNotBlank() } ?: return
        val cc = snapshot.countryCode.orEmpty()
        val key = "$activeId|$ip|$cc|${snapshot.latencyMs}"
        if (key == lastRenderedExitKey) return
        lastRenderedExitKey = key

        val updatedProfiles = storeState.profiles.map { p ->
            if (p.id == activeId) {
                p.copy(
                    lastPingMs = snapshot.latencyMs.takeIf { it > 0L } ?: p.lastPingMs,
                    lastExitIp = ip,
                    lastCountry = cc.ifBlank { p.lastCountry }
                )
            } else {
                p
            }
        }
        storeState = storeState.copy(profiles = updatedProfiles)
        profileById = updatedProfiles.associateBy { it.id }
        submitProfilesList()
    }

    private fun onConnectBarActionClicked() {
        val phase = VpnStateStore.state.value.phase
        when {
            phase == TunnelPhase.VPN_CONNECTED || phase.isWorking -> {
                AetherVpnService.stopVpn(this)
            }
            else -> {
                if (storeState.activeProfile == null) {
                    showSnack("Select or add an Xray profile first")
                    return
                }
                prepareAndStartVpn()
            }
        }
    }

    private fun prepareAndStartVpn() {
        val cfg = VpnConfig.load(this)
        if (!cfg.xrayEnabled) {
            VpnConfig.save(this, cfg.copy(xrayEnabled = true))
            isBindingSwitches = true
            binding.switchXrayMaster.isChecked = true
            isBindingSwitches = false
        }
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            AetherVpnService.startVpn(this)
        }
    }

    private fun connectAndVerifyProfile(profileId: String) {
        val isConnected = VpnStateStore.state.value.phase == TunnelPhase.VPN_CONNECTED
        lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                XrayProfileRepository.setSelectedTab(filesDir, selectedTabId)
                XrayProfileRepository.setActiveProfile(filesDir, profileId)
            }
            storeState = updated
            profileById = updated.profiles.associateBy { it.id }
            renderConnectBar(VpnStateStore.state.value)
            submitProfilesList()
            val name = profileById[profileId]?.name ?: "profile"
            if (isConnected) {
                showSnack("Connecting & verifying $name…")
                AetherVpnService.switchXrayProfile(this@XrayProfilesActivity, profileId)
            } else {
                showSnack("Connecting & verifying $name…")
                prepareAndStartVpn()
            }
        }
    }

    private fun showSnack(message: String) {
        Snackbar.make(binding.xrayRoot, message, Snackbar.LENGTH_SHORT).apply {
            setBackgroundTint(ContextCompat.getColor(this@XrayProfilesActivity, R.color.surface_elevated))
            setTextColor(ContextCompat.getColor(this@XrayProfilesActivity, R.color.text_primary))
            show()
        }
    }

    private data class XrayProfileUiItem(
        val id: String,
        val name: String,
        val protocolBadge: String,
        val hostPort: String,
        val pingText: String,
        val pingColor: Int,
        val isSelected: Boolean,
        val speedText: String? = null,
        val isMultiSelected: Boolean = false,
        val inSelectionMode: Boolean = false,
        val dialDesyncBadge: String? = null,
        val dialDesyncInherited: Boolean = false,
        val exitInfoText: String? = null,
        val rowContentDescription: String = ""
    )

    private object ProfileDiffCallback : DiffUtil.ItemCallback<XrayProfileUiItem>() {
        override fun areItemsTheSame(oldItem: XrayProfileUiItem, newItem: XrayProfileUiItem): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: XrayProfileUiItem, newItem: XrayProfileUiItem): Boolean =
            oldItem == newItem
    }

    private inner class ProfilesAdapter :
        ListAdapter<XrayProfileUiItem, ProfilesAdapter.ProfileVH>(ProfileDiffCallback) {

        init {
            setHasStableIds(true)
        }

        override fun getItemId(position: Int): Long = getItem(position).id.hashCode().toLong()

        inner class ProfileVH(val itemBinding: ItemXrayProfileBinding) :
            RecyclerView.ViewHolder(itemBinding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProfileVH {
            val b = ItemXrayProfileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ProfileVH(b)
        }

        override fun onBindViewHolder(holder: ProfileVH, position: Int) {
            val item = getItem(position)
            val b = holder.itemBinding

            b.viewSelectedAccent.visibility = if (item.isSelected) View.VISIBLE else View.INVISIBLE
            val highlighted = if (item.inSelectionMode) item.isMultiSelected else item.isSelected
            b.cardProfileItem.setBackgroundResource(
                if (highlighted) R.drawable.bg_xray_row_selected else R.drawable.bg_xray_row
            )
            b.cbMultiSelect.visibility = if (item.inSelectionMode) View.VISIBLE else View.GONE
            b.cbMultiSelect.isChecked = item.isMultiSelected
            b.btnMoreProfile.visibility = if (item.inSelectionMode) View.INVISIBLE else View.VISIBLE
            b.cardProfileItem.contentDescription = item.rowContentDescription
            b.tvProfileName.text = item.name
            b.tvProtocolBadge.text = item.protocolBadge
            b.tvServerPreview.text = item.hostPort
            b.tvProfilePingBadge.text = item.pingText
            b.tvProfilePingBadge.setTextColor(item.pingColor)

            if (item.exitInfoText != null) {
                b.tvExitInfo.visibility = View.VISIBLE
                b.tvExitInfo.text = item.exitInfoText
            } else {
                b.tvExitInfo.visibility = View.GONE
            }

            if (item.dialDesyncBadge != null) {
                b.tvDialDesyncBadge.visibility = View.VISIBLE
                b.tvDialDesyncBadge.text = item.dialDesyncBadge
                b.tvDialDesyncBadge.setTextColor(
                    if (item.dialDesyncInherited) colorTextSecondary else colorAccentSecondary
                )
            } else {
                b.tvDialDesyncBadge.visibility = View.GONE
            }

            if (item.speedText != null) {
                b.tvSpeedResult.visibility = View.VISIBLE
                b.tvSpeedResult.text = item.speedText
            } else {
                b.tvSpeedResult.visibility = View.GONE
            }

            b.cardProfileItem.setOnClickListener {
                if (isSelectionMode) {
                    toggleProfileSelection(item.id)
                    return@setOnClickListener
                }
                val isConnected = VpnStateStore.state.value.phase == TunnelPhase.VPN_CONNECTED
                val wasSameActive = storeState.activeProfileId == item.id
                lifecycleScope.launch {
                    val updated = withContext(Dispatchers.IO) {
                        XrayProfileRepository.setSelectedTab(filesDir, selectedTabId)
                        XrayProfileRepository.setActiveProfile(filesDir, item.id)
                    }
                    storeState = updated
                    profileById = updated.profiles.associateBy { it.id }
                    renderConnectBar(VpnStateStore.state.value)
                    submitProfilesList()
                    if (isConnected && !wasSameActive) {
                        AetherVpnService.switchXrayProfile(this@XrayProfilesActivity, item.id)
                    }
                }
            }

            b.cardProfileItem.setOnLongClickListener {
                if (isSelectionMode) {
                    toggleProfileSelection(item.id)
                } else {
                    connectAndVerifyProfile(item.id)
                }
                true
            }

            b.btnMoreProfile.setOnClickListener { anchor ->
                val p = profileById[item.id] ?: return@setOnClickListener
                PopupMenu(this@XrayProfilesActivity, anchor).apply {
                    menu.add(0, 1, 0, R.string.action_test)
                    menu.add(0, 2, 1, R.string.action_edit_profile)
                    menu.add(0, 7, 2, R.string.action_dial_desync)
                    menu.add(0, 3, 3, R.string.action_share_qr)
                    menu.add(0, 4, 4, R.string.action_copy_uri)
                    menu.add(0, 5, 5, R.string.action_export_xray_json)
                    menu.add(0, 6, 6, R.string.action_delete)
                    setOnMenuItemClickListener { menuItem ->
                        when (menuItem.itemId) {
                            1 -> {
                                runProfileTest(p)
                                true
                            }
                            2 -> {
                                showProfileSheet(p)
                                true
                            }
                            7 -> {
                                showProfileDialDesyncDialog(p)
                                true
                            }
                            3 -> {
                                showShareQrSheet(p)
                                true
                            }
                            4 -> {
                                copyProfileUri(p)
                                true
                            }
                            5 -> {
                                showExportXrayJsonSheet(p)
                                true
                            }
                            6 -> {
                                val deletedProfile = p
                                val deletedIndex = storeState.profiles.indexOfFirst { it.id == p.id }
                                val wasActive = storeState.activeProfileId == p.id
                                val prevSpeed = testSpeeds[p.id]
                                val prevErr = testErrors[p.id]
                                val prevPreview = serverPreviewCache[p.id]
                                val prevBadge = protocolBadgeCache[p.id]
                                lifecycleScope.launch {
                                    val updated = withContext(Dispatchers.IO) {
                                        XrayProfileRepository.deleteProfile(filesDir, deletedProfile.id)
                                    }
                                    testingIds.remove(deletedProfile.id)
                                    testProgressMap.remove(deletedProfile.id)
                                    testErrors.remove(deletedProfile.id)
                                    testSpeeds.remove(deletedProfile.id)
                                    serverPreviewCache.remove(deletedProfile.id)
                                    protocolBadgeCache.remove(deletedProfile.id)
                                    storeState = updated
                                    profileById = updated.profiles.associateBy { it.id }
                                    renderTabs()
                                    renderList()
                                    Snackbar.make(
                                        binding.xrayRoot,
                                        "Deleted ${deletedProfile.name}",
                                        Snackbar.LENGTH_LONG
                                    ).apply {
                                        setBackgroundTint(ContextCompat.getColor(this@XrayProfilesActivity, R.color.surface_elevated))
                                        setTextColor(ContextCompat.getColor(this@XrayProfilesActivity, R.color.text_primary))
                                        setActionTextColor(colorAccentPrimary)
                                        setAction("Undo") {
                                            lifecycleScope.launch {
                                                val restored = withContext(Dispatchers.IO) {
                                                    XrayProfileRepository.restoreProfile(
                                                        filesDir = filesDir,
                                                        profile = deletedProfile,
                                                        index = deletedIndex,
                                                        restoreAsActive = wasActive
                                                    )
                                                }
                                                if (prevSpeed != null) testSpeeds[deletedProfile.id] = prevSpeed
                                                if (prevErr != null) testErrors[deletedProfile.id] = prevErr
                                                if (prevPreview != null) serverPreviewCache[deletedProfile.id] = prevPreview
                                                if (prevBadge != null) protocolBadgeCache[deletedProfile.id] = prevBadge
                                                storeState = restored
                                                profileById = restored.profiles.associateBy { it.id }
                                                renderTabs()
                                                renderList()
                                            }
                                        }
                                        show()
                                    }
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    show()
                }
            }
        }
    }

    companion object {
        internal const val TEST_ALL_MAX_CONCURRENCY = 3
    }
}

package io.aethervpn.android.ui

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.aethervpn.android.AetherApplication
import io.aethervpn.android.BuildConfig
import io.aethervpn.android.R
import io.aethervpn.android.core.AetherEngineManager
import io.aethervpn.android.core.AetherProtocol
import io.aethervpn.android.core.DiagnosticLogBuffer
import io.aethervpn.android.core.DiagnosticSessionMetadata
import io.aethervpn.android.core.LogCategory
import io.aethervpn.android.core.LogUploadStatus
import io.aethervpn.android.core.LogUploader
import io.aethervpn.android.core.H3OpenerMode
import io.aethervpn.android.core.HandshakeViaMode
import io.aethervpn.android.core.Nat64Mode
import io.aethervpn.android.core.AppThemeMode
import io.aethervpn.android.core.CacheHygiene
import io.aethervpn.android.core.ChainMode
import io.aethervpn.android.core.DelayBand
import io.aethervpn.android.core.DelayProbeResult
import io.aethervpn.android.core.DiagnosticsLog
import io.aethervpn.android.core.HevMode
import io.aethervpn.android.core.HomeTelemetry
import io.aethervpn.android.core.SoarProfileStore
import io.aethervpn.android.core.SoarProfileStoreState
import io.aethervpn.android.core.VpnControlAccordionState
import io.aethervpn.android.core.VpnControlCatalog
import io.aethervpn.android.core.VpnControlSection
import io.aethervpn.android.core.VpnControlStatusBadge
import io.aethervpn.android.core.IdentityRepository
import io.aethervpn.android.core.IpFamily
import io.aethervpn.android.core.NoizeProfile
import io.aethervpn.android.core.PerfProfile
import io.aethervpn.android.core.ProfileLevel
import io.aethervpn.android.core.ProxyTestResult
import io.aethervpn.android.core.PsiphonMode
import io.aethervpn.android.core.ReleaseInfo
import io.aethervpn.android.core.RoutePipelineFormatter
import io.aethervpn.android.core.SingBoxEngineManager
import io.aethervpn.android.core.SingBoxProfile
import io.aethervpn.android.core.SingBoxProfileRepository
import io.aethervpn.android.core.PsiphonProtocol
import io.aethervpn.android.core.ScanMode
import io.aethervpn.android.core.SoarEngineManager
import io.aethervpn.android.core.SoarStateStore
import io.aethervpn.android.core.SplitTunnelMode
import io.aethervpn.android.core.StructuredUpstreamProxy
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.TunnelSnapshot
import io.aethervpn.android.core.TunnelValidator
import io.aethervpn.android.core.UpdateCheckResult
import io.aethervpn.android.core.UpdateManager
import io.aethervpn.android.core.UpstreamProxyPreset
import io.aethervpn.android.core.UpstreamProxyProtocol
import io.aethervpn.android.core.UpstreamProxyTester
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnStateStore
import io.aethervpn.android.core.VpnUiAction
import io.aethervpn.android.core.VpnUiState
import io.aethervpn.android.core.VpnUiStateMachine
import io.aethervpn.android.databinding.ActivityMainBinding
import io.aethervpn.android.databinding.LayoutTabLogsBinding
import io.aethervpn.android.databinding.LayoutTabSettingsBinding
import io.aethervpn.android.databinding.LayoutTabSoarBinding
import io.aethervpn.android.vpn.AetherVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Lightweight, dark-first Material 3 native Kotlin XML UI structured into 3 tabs:
 * 1. Home / Connect: Hero status card, live exit/latency/chain card, minimal 60fps telemetry.
 * 2. Settings: Grouped Material 3 cards with instant auto-save (switches/spinners/App Picker)
 *    and 400ms debounced auto-save for text inputs — zero manual Save button friction.
 * 3. Logs & Diagnostics: Collapsible Diagnostic Controls + dark monospace terminal RecyclerView.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var settingsBinding: LayoutTabSettingsBinding? = null
    private var logsBinding: LayoutTabLogsBinding? = null
    private var soarRootView: View? = null
    private var logAdapter: LogAdapter? = null
    private var selectedLogCategory: LogCategory? = null
    private var lastUploadedLogUrl: String? = null
    private var isUploadingLog: Boolean = false
    private var orbPulseAnimator: ObjectAnimator? = null
    private var delayProbeJob: Job? = null
    private var ipLookupJob: Job? = null
    private var debounceSaveJob: Job? = null
    private var speedCompareJob: Job? = null
    private var currentTabId: Int = R.id.nav_home
    private val currentTabFlow = MutableStateFlow(R.id.nav_home)
    private var navActiveTabId: Int = R.id.nav_home
    private var navTransitionAnimator: ValueAnimator? = null
    private val navArgbEvaluator = ArgbEvaluator()
    private val navActiveTypeface: Typeface by lazy(LazyThreadSafetyMode.NONE) {
        Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val navInactiveTypeface: Typeface by lazy(LazyThreadSafetyMode.NONE) {
        Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private var isSoarQuickSelected: Boolean = false
    private lateinit var soarTabController: SoarTabController
    private var pendingUpdateRelease: ReleaseInfo? = null
    private var lastRxBytes: Long = -1L
    private var lastTxBytes: Long = -1L
    private var lastStatsAtMs: Long = 0L
    private var lastIpLookupSessionMs: Long = 0L
    private var fallbackPublicIp: String? = null
    private var fallbackCountryCode: String? = null

    private val soarVpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            AetherVpnService.startSoarVpn(this)
        } else {
            Toast.makeText(this, R.string.error_vpn_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }
    private var diagnosticsExpanded = false

    @Volatile
    private var isBindingUi = false

    @Volatile
    private var userAutoScrollEnabled = true

    @Volatile
    private var cachedConfig: VpnConfig? = null

    @Volatile
    private var cachedActiveSingBoxProfile: SingBoxProfile? = null

    @Volatile
    private var cachedSoarStoreState: SoarProfileStoreState = SoarProfileStoreState()

    private var vpnControlState = VpnControlAccordionState()

    private var activeSnackbar: Snackbar? = null
    private val vpnUiStateMachine = VpnUiStateMachine()

    @Volatile
    private var awaitingVpnPermission = false

    @Volatile
    private var initialLoadCompleted = false

    private val statsIntervalsMs = longArrayOf(5_000L, 3_000L, 10_000L)
    private val statsIntervalLabels = listOf(
        "5 seconds (Battery Efficient)",
        "3 seconds (Balanced)",
        "10 seconds (Ultra Low)"
    )

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        awaitingVpnPermission = false
        if (result.resultCode == RESULT_OK) {
            vpnUiStateMachine.tryStartConnect()
            startVpnService()
        } else {
            VpnStateStore.reportError(getString(R.string.error_vpn_permission_denied))
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWindowInsets()
        setupBackNavigation()
        setupNavigation()
        soarTabController = SoarTabController(this) { prepIntent ->
            soarVpnPermissionLauncher.launch(prepIntent)
        }
        soarTabController.registerLaunchers()
        setupHomeHeaderAndActions()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(
                        VpnStateStore.state,
                        SoarStateStore.state,
                        currentTabFlow
                    ) { snapshot, soarState, tabId ->
                        Triple(snapshot, soarState, tabId)
                    }.collectLatest { (snapshot, _, tabId) ->
                        if (!awaitingVpnPermission) {
                            vpnUiStateMachine.onServiceSnapshot(snapshot)
                        }
                        renderHomeState(snapshot)
                        renderRoutePipeline()
                        if (tabId == R.id.nav_home &&
                            (snapshot.phase == TunnelPhase.VPN_CONNECTED || snapshot.tunActive)
                        ) {
                            while (isActive) {
                                renderLiveTrafficAndDuration(snapshot)
                                delay(1_000L)
                            }
                        }
                    }
                }
                launch {
                    DiagnosticsLog.logsFlow.collectLatest { lines ->
                        if (logsBinding != null && selectedLogCategory == null) {
                            renderLogs(lines)
                        }
                    }
                }
                launch {
                    DiagnosticLogBuffer.shared.entriesFlow.collectLatest {
                        if (logsBinding != null && selectedLogCategory != null) {
                            renderFilteredLogs()
                        }
                    }
                }
            }
        }

        // Defer all disk I/O (SharedPreferences, profile parsing, cache cleanup, silent CDN update)
        // until after the first frame renders so cold-start is instantaneous.
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            requestNotificationPermissionIfNeeded()

            lifecycleScope.launch {
                val (cfg, activeProfile, soarStore) = withContext(Dispatchers.IO) {
                    val prefs = getSharedPreferences(CacheHygiene.PREFS_NAME, MODE_PRIVATE)
                    val purged = CacheHygiene.purgeStaleCacheOnVersionChange(
                        prefs = prefs,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        cacheDir = cacheDir
                    )
                    if (purged) {
                        DiagnosticsLog.record(
                            "System",
                            "Updated to v${BuildConfig.VERSION_NAME} — cleared stale cache"
                        )
                    } else {
                        UpdateManager.cleanupInstalledApks(cacheDir)
                    }
                    Triple(
                        VpnConfig.load(this@MainActivity),
                        SingBoxProfileRepository.load(filesDir).activeProfile,
                        SoarProfileStore.load(filesDir)
                    )
                }
                cachedConfig = cfg
                cachedActiveSingBoxProfile = activeProfile
                cachedSoarStoreState = soarStore
                initialLoadCompleted = true
                loadConfigIntoUi(cfg)
                Looper.myQueue().addIdleHandler {
                    if (!isFinishing && !isDestroyed && settingsBinding == null) {
                        ensureSettingsInflated().root.visibility =
                            if (currentTabId == R.id.nav_settings) View.VISIBLE else View.GONE
                    }
                    false
                }
            }

            lifecycleScope.launch {
                delay(2_500L)
                val result = UpdateManager.checkSilentCdnUpdate(this@MainActivity)
                if (result is UpdateCheckResult.UpdateAvailable && !isFinishing && !isDestroyed) {
                    showHomeUpdateBadge(result.release)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!initialLoadCompleted) return
        lifecycleScope.launch {
            val (cfg, activeProfile, soarStore) = withContext(Dispatchers.IO) {
                Triple(
                    VpnConfig.load(this@MainActivity),
                    SingBoxProfileRepository.load(filesDir).activeProfile,
                    SoarProfileStore.load(filesDir)
                )
            }
            cachedActiveSingBoxProfile = activeProfile
            cachedSoarStoreState = soarStore
            if (cfg != cachedConfig) {
                cachedConfig = cfg
                loadConfigIntoUi(cfg)
            } else {
                refreshSingBoxSummary(cfg, activeProfile)
                updateHomeBadges(cfg, activeProfile)
                renderRoutePipeline(cfg, activeProfile)
            }
        }
    }

    override fun onStop() {
        stopOrbPulse()
        delayProbeJob?.cancel()
        delayProbeJob = null
        super.onStop()
    }

    override fun onDestroy() {
        stopOrbPulse()
        navTransitionAnimator?.cancel()
        navTransitionAnimator = null
        delayProbeJob?.cancel()
        debounceSaveJob?.cancel()
        speedCompareJob?.cancel()
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            DiagnosticsLog.trim(keepCount = 30)
        }
    }

    private fun setupWindowInsets() {
        val baseBottomBarMargin = (12 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, windowInsets ->
            val topInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val navInsets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars())
            binding.mainContentRoot.updatePadding(top = topInsets.top)
            binding.bottomNavBar.updateLayoutParams<LinearLayout.LayoutParams> {
                bottomMargin = baseBottomBarMargin + navInsets.bottom
            }
            windowInsets
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    currentTabId == R.id.nav_soar || currentTabId == R.id.nav_logs -> {
                        switchToInlineTab(R.id.nav_settings)
                    }
                    currentTabId != R.id.nav_home -> {
                        selectBottomNavTab(R.id.nav_home, animate = true)
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })
    }

    private fun setupNavigation() {
        binding.navItemsRow.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val halfWidth = v.width / 2
            if (halfWidth > 0 && binding.navActivePill.layoutParams.width != halfWidth) {
                binding.navActivePill.updateLayoutParams {
                    width = halfWidth
                }
                binding.navActivePill.translationX =
                    if (navActiveTabId == R.id.nav_home) 0f else halfWidth.toFloat()
            }
        }
        binding.navTabHome.setOnClickListener {
            if (currentTabId != R.id.nav_home) {
                selectBottomNavTab(R.id.nav_home, animate = true)
            }
        }
        binding.navTabSettings.setOnClickListener {
            when (currentTabId) {
                R.id.nav_soar, R.id.nav_logs -> switchToInlineTab(R.id.nav_settings)
                R.id.nav_settings -> Unit
                else -> selectBottomNavTab(R.id.nav_settings, animate = true)
            }
        }
        applyBottomNavSelection(R.id.nav_home, animate = false)
    }

    private fun selectBottomNavTab(tabId: Int, animate: Boolean) {
        applyBottomNavSelection(tabId, animate = animate)
        switchToInlineTab(tabId)
    }

    private fun applyBottomNavSelection(targetTabId: Int, animate: Boolean) {
        val navTab = if (targetTabId == R.id.nav_home) R.id.nav_home else R.id.nav_settings
        navActiveTabId = navTab
        val isHome = navTab == R.id.nav_home

        binding.navTabHome.isSelected = isHome
        binding.navTabSettings.isSelected = !isHome
        binding.tvNavHome.typeface = if (isHome) navActiveTypeface else navInactiveTypeface
        binding.tvNavSettings.typeface = if (isHome) navInactiveTypeface else navActiveTypeface

        val targetX = if (isHome) 0f else binding.navActivePill.width.toFloat()
        val activeColor = ContextCompat.getColor(this, R.color.nav_active_fg)
        val inactiveColor = ContextCompat.getColor(this, R.color.nav_inactive_fg)

        navTransitionAnimator?.cancel()
        navTransitionAnimator = null

        if (!animate || binding.navActivePill.width == 0) {
            binding.navActivePill.translationX = targetX
            val homeColor = if (isHome) activeColor else inactiveColor
            val settingsColor = if (isHome) inactiveColor else activeColor
            binding.tvNavHome.setTextColor(homeColor)
            binding.ivNavHome.imageTintList = ColorStateList.valueOf(homeColor)
            binding.tvNavSettings.setTextColor(settingsColor)
            binding.ivNavSettings.imageTintList = ColorStateList.valueOf(settingsColor)
            return
        }

        val startX = binding.navActivePill.translationX
        val startHomeColor = binding.tvNavHome.currentTextColor
        val startSettingsColor = binding.tvNavSettings.currentTextColor
        val endHomeColor = if (isHome) activeColor else inactiveColor
        val endSettingsColor = if (isHome) inactiveColor else activeColor

        navTransitionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                val f = animator.animatedFraction
                binding.navActivePill.translationX = startX + (targetX - startX) * f
                val homeColor = navArgbEvaluator.evaluate(f, startHomeColor, endHomeColor) as Int
                val settingsColor = navArgbEvaluator.evaluate(f, startSettingsColor, endSettingsColor) as Int
                binding.tvNavHome.setTextColor(homeColor)
                binding.ivNavHome.imageTintList = ColorStateList.valueOf(homeColor)
                binding.tvNavSettings.setTextColor(settingsColor)
                binding.ivNavSettings.imageTintList = ColorStateList.valueOf(settingsColor)
            }
            start()
        }
    }

    private fun switchToInlineTab(tabId: Int) {
        currentTabId = tabId
        currentTabFlow.value = tabId
        binding.sectionHome.visibility = if (tabId == R.id.nav_home) View.VISIBLE else View.GONE

        if (tabId == R.id.nav_soar) {
            ensureSoarInflated().visibility = View.VISIBLE
            soarTabController.reloadStore()
        } else {
            soarRootView?.visibility = View.GONE
        }

        if (tabId == R.id.nav_settings) {
            ensureSettingsInflated().root.visibility = View.VISIBLE
        } else {
            settingsBinding?.root?.visibility = View.GONE
        }

        if (tabId == R.id.nav_logs) {
            val lb = ensureLogsInflated()
            lb.root.visibility = View.VISIBLE
            refreshIdentityAndDiagnostics()
            val count = logAdapter?.itemCount ?: 0
            if (userAutoScrollEnabled && count > 0) {
                lb.rvLogs.post {
                    lb.rvLogs.scrollToPosition(count - 1)
                }
            }
        } else {
            logsBinding?.root?.visibility = View.GONE
        }
    }

    private fun toggleVpnControlPanel() {
        TransitionManager.beginDelayedTransition(
            binding.cardActiveRoute,
            AutoTransition().apply { duration = 160L }
        )
        vpnControlState = vpnControlState.togglePanel()
        renderVpnControlAccordion(cachedConfig)
    }

    private fun toggleVpnControlSection(section: VpnControlSection) {
        TransitionManager.beginDelayedTransition(
            binding.layoutVpnControlBody,
            AutoTransition().apply { duration = 150L }
        )
        vpnControlState = vpnControlState.toggleSection(section)
        renderVpnControlAccordion(cachedConfig)
    }

    private fun setupVpnControlAccordion() {
        binding.rowRouteSelector.setOnClickListener { toggleVpnControlPanel() }
        binding.headerVpnSingBox.setOnClickListener { toggleVpnControlSection(VpnControlSection.SINGBOX) }
        binding.headerVpnPsiphon.setOnClickListener { toggleVpnControlSection(VpnControlSection.PSIPHON) }
        binding.headerVpnWarp.setOnClickListener { toggleVpnControlSection(VpnControlSection.WARP) }
        binding.headerVpnSoar.setOnClickListener { toggleVpnControlSection(VpnControlSection.SOAR) }
    }

    private fun ensureSettingsInflated(): LayoutTabSettingsBinding {
        settingsBinding?.let { return it }
        val view = binding.stubSettings.inflate()
        val sb = LayoutTabSettingsBinding.bind(view)
        settingsBinding = sb
        setupSpinners(sb)
        setupAutoSaveListeners(sb)
        setupSettingsActions(sb)
        setupSettingsAboutAndUpdate(sb)
        cachedConfig?.let { loadConfigIntoUi(it) }
        pendingUpdateRelease?.let { applySettingsUpdateBadge(sb, it) }
        return sb
    }

    private fun ensureLogsInflated(): LayoutTabLogsBinding {
        logsBinding?.let { return it }
        val view = binding.stubLogs.inflate()
        val lb = LayoutTabLogsBinding.bind(view)
        logsBinding = lb
        lb.btnLogsBack.setOnClickListener {
            switchToInlineTab(R.id.nav_settings)
        }
        setupLogRecyclerView(lb)
        setupLogsActions(lb)
        renderLogs(DiagnosticsLog.logsFlow.value)
        renderLogsComponentSummary(lb, VpnStateStore.state.value)
        return lb
    }

    private fun ensureSoarInflated(): View {
        soarRootView?.let { return it }
        val view = binding.stubSoar.inflate()
        val soarBinding = LayoutTabSoarBinding.bind(view)
        soarRootView = soarBinding.root
        soarBinding.btnSoarBack.setOnClickListener {
            switchToInlineTab(R.id.nav_settings)
        }
        soarTabController.bindView(soarBinding)
        return soarBinding.root
    }

    private fun setupLogRecyclerView(lb: LayoutTabLogsBinding) {
        val layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        lb.rvLogs.layoutManager = layoutManager
        lb.rvLogs.setHasFixedSize(true)
        lb.rvLogs.setItemViewCacheSize(24)
        (lb.rvLogs.itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.supportsChangeAnimations = false
        val adapter = LogAdapter()
        logAdapter = adapter
        lb.rvLogs.adapter = adapter

        lb.rvLogs.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val canScrollDown = recyclerView.canScrollVertically(1)
                if (!canScrollDown) {
                    userAutoScrollEnabled = true
                } else if (dy < 0) {
                    userAutoScrollEnabled = false
                }
            }
        })
    }

    private fun renderLogs(lines: List<String>) {
        val lb = logsBinding ?: return
        val adapter = logAdapter ?: return
        adapter.submitList(lines) {
            if (userAutoScrollEnabled && lines.isNotEmpty()) {
                lb.rvLogs.scrollToPosition(lines.size - 1)
            }
        }
    }

    private fun renderFilteredLogs() {
        val cat = selectedLogCategory
        if (cat == null) {
            renderLogs(DiagnosticsLog.logsFlow.value)
        } else {
            val filtered = DiagnosticLogBuffer.shared.filter(category = cat)
                .map { it.formatCompactLine() }
            renderLogs(filtered)
        }
    }

    private fun showDiagTokenSetupDialog(lb: LayoutTabLogsBinding) {
        val input = EditText(this).apply {
            hint = "github_pat_... (contents:write + optional issues:write)"
            isSingleLine = true
            setPadding(48, 32, 48, 32)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("One-Time GitHub Log Upload Setup")
            .setMessage(
                "Paste a fine-grained GitHub token for vahidrasouli/aether-android-vpn.\n\n" +
                    "Required permission: contents:write\n" +
                    "Optional permission: issues:write\n\n" +
                    "Stored privately on this device. Uploads go strictly to orphan branch diag-logs and never trigger CI."
            )
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save & Send") { _, _ ->
                val token = input.text?.toString().orEmpty().trim()
                if (token.isEmpty()) {
                    toast("Token cannot be empty")
                    return@setPositiveButton
                }
                LogUploader.saveToken(this, token)
                startLogUpload(lb, token)
            }
            .show()
    }

    private fun applySendLogStatus(lb: LayoutTabLogsBinding, status: LogUploadStatus?) {
        if (status == null) {
            lb.tvSendLogStatus.visibility = View.GONE
            lb.tvSendLogStatus.text = ""
            lb.tvSendLogStatus.setOnClickListener(null)
            return
        }
        lb.tvSendLogStatus.visibility = View.VISIBLE
        lb.tvSendLogStatus.text = status.formatBadgeText()
        lb.tvSendLogStatus.setTextColor(
            if (status.success) 0xFF4ADE80.toInt() else 0xFFF87171.toInt()
        )
        if (status.success && !status.url.isNullOrBlank()) {
            lastUploadedLogUrl = status.url
            lb.tvSendLogStatus.setOnClickListener {
                val cm = getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("DiagLogUrl", status.url))
                toast("Uploaded log link copied")
            }
        } else {
            lb.tvSendLogStatus.setOnClickListener(null)
        }
    }

    private fun startLogUpload(lb: LayoutTabLogsBinding, token: String) {
        val scopeLabel = selectedLogCategory?.label ?: "ALL"
        isUploadingLog = true
        lastUploadedLogUrl = null
        lb.btnSendLog.isEnabled = false
        lb.btnSendLog.text = "Sending…"

        lifecycleScope.launch {
            val (meta, bundle) = withContext(Dispatchers.IO) {
                val m = buildSessionMetadata()
                val b = DiagnosticLogBuffer.shared.buildBundle(m)
                m to b
            }

            val result = LogUploader.upload(token = token, meta = meta, bundle = bundle)
            val nowMs = System.currentTimeMillis()
            val formattedTime = LogUploader.formatLocalTime(nowMs)
            isUploadingLog = false
            lb.btnSendLog.isEnabled = true
            lb.btnSendLog.text = "Send Log"

            result.onSuccess { res ->
                val link = res.issueUrl ?: res.fullLogUrl
                val status = LogUploadStatus(
                    success = true,
                    scope = scopeLabel,
                    timestampMs = nowMs,
                    formattedTime = formattedTime,
                    url = link
                )
                LogUploader.saveLastStatus(this@MainActivity, status)
                applySendLogStatus(lb, status)
                val cm = getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("DiagLogUrl", link))
                val msg = if (res.issueWarning != null) {
                    "Uploaded to diag-logs (link copied). Issue skipped."
                } else {
                    "Uploaded to diag-logs (link copied)"
                }
                Snackbar.make(lb.root, msg, Snackbar.LENGTH_LONG)
                    .setAction("Copy Link") {
                        cm?.setPrimaryClip(ClipData.newPlainText("DiagLogUrl", link))
                    }
                    .show()
            }.onFailure { err ->
                val shortReason = LogUploader.formatShortFailureReason(err.message)
                val status = LogUploadStatus(
                    success = false,
                    scope = scopeLabel,
                    timestampMs = nowMs,
                    formattedTime = formattedTime,
                    shortError = shortReason
                )
                LogUploader.saveLastStatus(this@MainActivity, status)
                applySendLogStatus(lb, status)
                Snackbar.make(lb.root, "Send Log failed: ${err.message ?: shortReason}", Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun buildSessionMetadata(): DiagnosticSessionMetadata {
        val cfg = VpnConfig.load(this)
        val store = io.aethervpn.android.core.SingBoxProfileRepository.load(filesDir)
        val activeProfile = store.activeProfile
        val desync = io.aethervpn.android.core.SingBoxProfileRepository.resolveEffectiveDialDesync(store, activeProfile)

        val coreName = when {
            cfg.singBoxEnabled && cfg.singBoxOnly -> "xray"
            cfg.singBoxEnabled -> "hybrid"
            else -> "aether"
        }
        val outboundProto = activeProfile?.let {
            io.aethervpn.android.core.SingBoxConfigParser.formatOutboundDescriptor(it.rawUriOrJson, it.protocol)
        } ?: cfg.protocol.label
        val chain = io.aethervpn.android.core.ChainOrchestrator.formatTopology(cfg, activeProfile)

        val sessionNet = DiagnosticLogBuffer.shared.sessionNetwork()
        val cm = getSystemService(ConnectivityManager::class.java)
        val activeNet = cm?.activeNetwork
        val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNet?.let { cm.getLinkProperties(it) }
        val fallbackNetType = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "wifi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "cellular"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ethernet"
            else -> "unknown"
        }
        val netType = sessionNet?.first?.takeIf { it.isNotBlank() } ?: fallbackNetType
        val iface = sessionNet?.second?.takeIf { it.isNotBlank() } ?: linkProps?.interfaceName ?: "-"
        val mtu = sessionNet?.third?.takeIf { it > 0 }
            ?: cfg.effectiveTunMtuForNetwork(isCellular = netType == "cellular")

        val buildTag = "v${BuildConfig.VERSION_NAME}"
        val parsedDpi = if (desync.isActive) desync.parsedDecoySpec() else null
        val dpiSpec = if (desync.isActive) desync.summaryLabel() else "off"

        return DiagnosticSessionMetadata(
            buildTag = buildTag,
            versionName = BuildConfig.VERSION_NAME,
            coreName = coreName,
            coreVersion = "v26.12.22",
            tunnelChain = chain,
            outboundProtocol = outboundProto,
            profileLabel = activeProfile?.name ?: "-",
            androidApi = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            networkType = netType,
            iface = iface,
            mtu = mtu,
            dpiMode = dpiSpec,
            dpiMethod = parsedDpi?.method ?: "-",
            dpiSni = parsedDpi?.sni?.ifBlank { "-" } ?: "-",
            dpiTtl = parsedDpi?.ttl?.ifBlank { "-" } ?: "-",
            dpiDrop = parsedDpi?.drop?.ifBlank { "-" } ?: "-",
            dpiDnsRedirect = parsedDpi?.dnsRedirect?.toString() ?: "-",
            dpiForceStrategy = config.dpiEvasionTuningParams().forceStrategy
        )
    }

    private fun setupSpinners(sb: LayoutTabSettingsBinding) {
        fun simpleAdapter(items: List<String>) =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)

        sb.spinnerProfile.adapter = simpleAdapter(ProfileLevel.entries.map { it.label })
        sb.spinnerPerfProfile.adapter = simpleAdapter(PerfProfile.entries.map { it.label })
        sb.spinnerHevMode.adapter = simpleAdapter(HevMode.entries.map { it.label })
        sb.spinnerProtocol.adapter = simpleAdapter(AetherProtocol.entries.map { it.label })
        sb.spinnerNat64Mode.adapter = simpleAdapter(Nat64Mode.entries.map { it.label })
        sb.spinnerHandshakeVia.adapter = simpleAdapter(HandshakeViaMode.entries.map { it.label })
        sb.spinnerChainMode.adapter = simpleAdapter(ChainMode.entries.map { it.label })
        sb.spinnerPsiphonMode.adapter = simpleAdapter(PsiphonMode.entries.map { it.label })
        sb.spinnerPsiphonRegion.adapter = simpleAdapter(VpnConfig.PSIPHON_REGIONS.map { it.second })
        sb.spinnerPsiphonProtocol.adapter = simpleAdapter(PsiphonProtocol.entries.map { it.label })
        sb.spinnerSplitMode.adapter = simpleAdapter(SplitTunnelMode.entries.map { it.label })
        sb.spinnerIpFamily.adapter = simpleAdapter(IpFamily.entries.map { it.label })
        sb.spinnerScanMode.adapter = simpleAdapter(ScanMode.entries.map { it.label })
        sb.spinnerNoize.adapter = simpleAdapter(NoizeProfile.entries.map { it.label })
        sb.spinnerH3Opener.adapter = simpleAdapter(H3OpenerMode.entries.map { it.label })
        sb.spinnerTheme.adapter = simpleAdapter(AppThemeMode.entries.map { it.label })
        sb.spinnerStatsInterval.adapter = simpleAdapter(statsIntervalLabels)
        sb.spinnerUpstreamProtocol.adapter = simpleAdapter(UpstreamProxyProtocol.entries.map { it.label })
    }

    private fun setupAutoSaveListeners(sb: LayoutTabSettingsBinding) {
        sb.spinnerProfile.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (isBindingUi) return
                val level = ProfileLevel.entries[pos]
                lifecycleScope.launch {
                    val current = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
                    if (current.profileLevel != level) {
                        val updated = current.applyPreset(level)
                        persistConfigAsync(updated)
                        loadConfigIntoUi(updated)
                    }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val immediateSpinners: List<Spinner> = listOf(
            sb.spinnerPerfProfile,
            sb.spinnerHevMode,
            sb.spinnerProtocol,
            sb.spinnerNat64Mode,
            sb.spinnerHandshakeVia,
            sb.spinnerChainMode,
            sb.spinnerPsiphonMode,
            sb.spinnerPsiphonRegion,
            sb.spinnerPsiphonProtocol,
            sb.spinnerSplitMode,
            sb.spinnerIpFamily,
            sb.spinnerScanMode,
            sb.spinnerNoize,
            sb.spinnerH3Opener,
            sb.spinnerTheme,
            sb.spinnerStatsInterval,
            sb.spinnerUpstreamProtocol
        )
        immediateSpinners.forEach { spinner ->
            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    if (isBindingUi) return
                    if (spinner === sb.spinnerUpstreamProtocol) {
                        syncUpstreamPreviewAndPreset(sb)
                    }
                    if (spinner === sb.spinnerProtocol ||
                        spinner === sb.spinnerIpFamily ||
                        spinner === sb.spinnerHandshakeVia ||
                        spinner === sb.spinnerH3Opener
                    ) {
                        updateAetherV25OptionStates(sb)
                    }
                    saveFromUiImmediate()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }

        val immediateSwitches = listOf(
            sb.switchAutoH2Fallback,
            sb.switchQuickReconnect,
            sb.switchBypassIran,
            sb.switchBypassLan,
            sb.switchTlsFragment,
            sb.switchSbTlsFragment,
            sb.switchEch,
            sb.switchTlsVerify,
            sb.switchUpstreamProxy
        )
        immediateSwitches.forEach { sw ->
            sw.setOnCheckedChangeListener { _, isChecked ->
                if (isBindingUi) return@setOnCheckedChangeListener
                if (sw === sb.switchUpstreamProxy) {
                    sb.layoutUpstreamProxyFields.visibility = if (isChecked) View.VISIBLE else View.GONE
                    syncUpstreamPreviewAndPreset(sb)
                }
                saveFromUiImmediate()
            }
        }

        sb.chipGroupUpstreamPreset.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isBindingUi) return@setOnCheckedStateChangeListener
            val preset = when (checkedIds.firstOrNull()) {
                R.id.chipPresetV2rayNg -> UpstreamProxyPreset.V2RAYNG
                R.id.chipPresetSingbox -> UpstreamProxyPreset.SINGBOX_CLASH
                else -> UpstreamProxyPreset.CUSTOM
            }
            if (preset != UpstreamProxyPreset.CUSTOM) {
                isBindingUi = true
                try {
                    sb.spinnerUpstreamProtocol.setSelection(preset.protocol.ordinal, false)
                    sb.etUpstreamHost.setText(preset.host)
                    sb.etUpstreamPort.setText(preset.port.toString())
                    sb.etUpstreamUsername.setText("")
                    sb.etUpstreamPassword.setText("")
                } finally {
                    isBindingUi = false
                }
                syncUpstreamPreviewAndPreset(sb)
                saveFromUiImmediate()
            }
        }

        sb.btnTestProxy.setOnClickListener {
            runUpstreamProxyTest(sb)
        }

        sb.btnClearCachedEndpoint.setOnClickListener {
            lifecycleScope.launch {
                val removed = withContext(Dispatchers.IO) {
                    AetherEngineManager(filesDir).clearCachedEndpoint()
                }
                val msg = if (removed > 0) {
                    "Cleared cached gateway endpoint ($removed file${if (removed == 1) "" else "s"})."
                } else {
                    "No cached gateway endpoint found."
                }
                DiagnosticsLog.record("Aether", msg)
                activeSnackbar?.dismiss()
                activeSnackbar = Snackbar.make(binding.mainContentRoot, msg, Snackbar.LENGTH_SHORT).apply {
                    setBackgroundTint(ContextCompat.getColor(this@MainActivity, R.color.surface_elevated))
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
                    show()
                }
            }
        }

        val debouncedFields = listOf(
            sb.etManualPeer,
            sb.etHandshakeViaCustom,
            sb.etExitLocation,
            sb.etCustomDns,
            sb.etRouteDirect,
            sb.etRouteBlock,
            sb.etUpstreamHost,
            sb.etUpstreamPort,
            sb.etUpstreamUsername,
            sb.etUpstreamPassword,
            sb.etMasqueSni,
            sb.etWgKeepalive,
            sb.etZeroTrustTeam
        )
        val debouncedWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isBindingUi) return
                syncUpstreamPreviewAndPreset(sb)
                scheduleDebouncedTextSave(sb)
            }
        }
        debouncedFields.forEach { it.addTextChangedListener(debouncedWatcher) }
    }

    private fun scheduleDebouncedTextSave(sb: LayoutTabSettingsBinding) {
        debounceSaveJob?.cancel()
        sb.tvAutoSaveStatus.text = "Saving…"
        debounceSaveJob = lifecycleScope.launch {
            delay(400L)
            saveFromUiImmediate()
        }
    }

    private fun currentStructuredProxyFromUi(sb: LayoutTabSettingsBinding): StructuredUpstreamProxy {
        val protocol = UpstreamProxyProtocol.entries[
            sb.spinnerUpstreamProtocol.selectedItemPosition.coerceIn(0, UpstreamProxyProtocol.entries.lastIndex)
        ]
        val host = sb.etUpstreamHost.text.toString().trim()
        val port = sb.etUpstreamPort.text.toString().trim().toIntOrNull() ?: 0
        val username = sb.etUpstreamUsername.text?.toString().orEmpty()
        val password = sb.etUpstreamPassword.text?.toString().orEmpty()
        return StructuredUpstreamProxy(
            enabled = sb.switchUpstreamProxy.isChecked,
            protocol = protocol,
            host = host,
            port = port,
            username = username,
            password = password
        )
    }

    private fun syncUpstreamPreviewAndPreset(sb: LayoutTabSettingsBinding) {
        val structured = currentStructuredProxyFromUi(sb)
        val url = structured.copy(enabled = true).buildUrl(maskPassword = true)
        sb.tvUpstreamUrlPreview.text = url.ifEmpty { "Enter a valid host and port (1–65535)" }

        val presetId = when (structured.detectedPreset()) {
            UpstreamProxyPreset.V2RAYNG -> R.id.chipPresetV2rayNg
            UpstreamProxyPreset.SINGBOX_CLASH -> R.id.chipPresetSingbox
            UpstreamProxyPreset.CUSTOM -> R.id.chipPresetCustom
        }
        if (sb.chipGroupUpstreamPreset.checkedChipId != presetId) {
            val prev = isBindingUi
            isBindingUi = true
            try {
                sb.chipGroupUpstreamPreset.check(presetId)
            } finally {
                isBindingUi = prev
            }
        }
    }

    private fun runUpstreamProxyTest(sb: LayoutTabSettingsBinding) {
        val structured = currentStructuredProxyFromUi(sb)
        sb.btnTestProxy.isEnabled = false
        sb.tvProxyTestResult.visibility = View.VISIBLE
        sb.tvProxyTestResult.text = "Testing…"
        sb.tvProxyTestResult.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.surface_elevated))
        sb.tvProxyTestResult.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))

        lifecycleScope.launch {
            val result = UpstreamProxyTester.test(
                protocol = structured.protocol,
                host = structured.host,
                port = structured.port,
                username = structured.username,
                password = structured.password
            )
            sb.btnTestProxy.isEnabled = true
            when (result) {
                is ProxyTestResult.Success -> {
                    sb.tvProxyTestResult.text = result.formatSummary()
                    sb.tvProxyTestResult.backgroundTintList =
                        ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.accent_primary_container))
                    sb.tvProxyTestResult.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.log_success))
                }
                is ProxyTestResult.Failure -> {
                    sb.tvProxyTestResult.text = result.error
                    sb.tvProxyTestResult.backgroundTintList =
                        ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.error_container))
                    sb.tvProxyTestResult.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.error_text))
                }
            }
        }
    }

    private fun buildConfigFromUi(sb: LayoutTabSettingsBinding, base: VpnConfig): VpnConfig {
        val keepalive = sb.etWgKeepalive.text.toString().trim().toIntOrNull()?.coerceIn(0, 300) ?: 0
        val theme = AppThemeMode.entries[sb.spinnerTheme.selectedItemPosition.coerceIn(0, AppThemeMode.entries.lastIndex)]
        val interval = statsIntervalsMs[sb.spinnerStatsInterval.selectedItemPosition.coerceIn(0, statsIntervalsMs.lastIndex)]
        val selectedRegionCode = VpnConfig.PSIPHON_REGIONS.getOrNull(
            sb.spinnerPsiphonRegion.selectedItemPosition
        )?.first.orEmpty()

        return base.copy(
            profileLevel = ProfileLevel.entries[sb.spinnerProfile.selectedItemPosition],
            perfProfile = PerfProfile.entries[sb.spinnerPerfProfile.selectedItemPosition],
            hevMode = HevMode.entries[sb.spinnerHevMode.selectedItemPosition],
            protocol = AetherProtocol.entries[sb.spinnerProtocol.selectedItemPosition],
            nat64Mode = Nat64Mode.entries[sb.spinnerNat64Mode.selectedItemPosition.coerceIn(0, Nat64Mode.entries.lastIndex)],
            handshakeViaMode = HandshakeViaMode.entries[sb.spinnerHandshakeVia.selectedItemPosition.coerceIn(0, HandshakeViaMode.entries.lastIndex)],
            handshakeViaCustom = sb.etHandshakeViaCustom.text.toString().trim(),
            autoFallbackToH2 = sb.switchAutoH2Fallback.isChecked,
            quickReconnect = sb.switchQuickReconnect.isChecked,
            manualPeer = sb.etManualPeer.text.toString().trim(),
            psiphonMode = PsiphonMode.entries[sb.spinnerPsiphonMode.selectedItemPosition],
            psiphonRegion = selectedRegionCode,
            psiphonProtocol = PsiphonProtocol.entries[
                sb.spinnerPsiphonProtocol.selectedItemPosition.coerceIn(0, PsiphonProtocol.entries.lastIndex)
            ],
            bypassIran = sb.switchBypassIran.isChecked,
            bypassLan = sb.switchBypassLan.isChecked,
            splitTunnelMode = SplitTunnelMode.entries[sb.spinnerSplitMode.selectedItemPosition],
            exitLocation = sb.etExitLocation.text.toString().trim(),
            ipFamily = IpFamily.entries[sb.spinnerIpFamily.selectedItemPosition],
            customDns = sb.etCustomDns.text.toString().trim(),
            routeDirectRules = sb.etRouteDirect.text.toString().trim(),
            routeBlockRules = sb.etRouteBlock.text.toString().trim(),
            upstreamProxy = currentStructuredProxyFromUi(sb).buildUrl(),
            scanMode = ScanMode.entries[sb.spinnerScanMode.selectedItemPosition],
            noizeProfile = NoizeProfile.entries[sb.spinnerNoize.selectedItemPosition],
            h3OpenerMode = H3OpenerMode.entries[sb.spinnerH3Opener.selectedItemPosition.coerceIn(0, H3OpenerMode.entries.lastIndex)],
            tlsFragmentation = sb.switchTlsFragment.isChecked,
            sbTlsFragment = sb.switchSbTlsFragment.isChecked,
            masqueSni = sb.etMasqueSni.text.toString().trim(),
            echEnabled = sb.switchEch.isChecked,
            tlsVerify = sb.switchTlsVerify.isChecked,
            singBoxEnabled = sb.switchSingBoxEnabled.isChecked,
            chainMode = ChainMode.entries[
                sb.spinnerChainMode.selectedItemPosition.coerceIn(0, ChainMode.entries.lastIndex)
            ],
            singBoxOnly = if (sb.switchSingBoxEnabled.isChecked) {
                ChainMode.entries[
                    sb.spinnerChainMode.selectedItemPosition.coerceIn(0, ChainMode.entries.lastIndex)
                ] == ChainMode.SINGBOX_ONLY
            } else {
                false
            },
            wgKeepaliveSecs = keepalive,
            zeroTrustTeam = sb.etZeroTrustTeam.text.toString().trim(),
            themeMode = theme,
            statsRefreshIntervalMs = interval
        )
    }

    private fun saveFromUiImmediate() {
        val sb = settingsBinding ?: return
        lifecycleScope.launch {
            val base = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
            val updated = buildConfigFromUi(sb, base)
            if (updated == base) {
                sb.tvAutoSaveStatus.text = "Auto-save on"
                return@launch
            }
            val themeChanged = updated.themeMode != base.themeMode
            persistConfigAsync(updated)
            if (themeChanged) {
                AetherApplication.applyTheme(updated.themeMode)
            }
            updateHomeBadges(updated)
        }
    }

    private suspend fun persistConfigAsync(updated: VpnConfig) {
        cachedConfig = updated
        withContext(Dispatchers.IO) {
            VpnConfig.save(this@MainActivity, updated)
        }
        settingsBinding?.tvAutoSaveStatus?.text = "Saved"
        notifyReconnectIfVpnActive()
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
            binding.mainContentRoot,
            getString(R.string.saved_confirmation),
            Snackbar.LENGTH_SHORT
        ).apply {
            setBackgroundTint(ContextCompat.getColor(this@MainActivity, R.color.surface_elevated))
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            show()
        }
    }

    private fun loadConfigIntoUi(cfg: VpnConfig) {
        updateHomeBadges(cfg)
        val sb = settingsBinding ?: return
        isBindingUi = true
        try {
            sb.switchSingBoxEnabled.isChecked = cfg.singBoxEnabled
            sb.switchSbTlsFragment.isChecked = cfg.sbTlsFragment
            sb.spinnerChainMode.setSelection(cfg.chainMode.ordinal, false)
            refreshSingBoxSummary(cfg)
            sb.tvEngineLabSummary.text =
                "${cfg.detectEngineLabPreset().label} • ${cfg.aetherMaxClients} clients • ${cfg.tunMtu} MTU"

            sb.spinnerProfile.setSelection(cfg.profileLevel.ordinal, false)
            sb.spinnerPerfProfile.setSelection(cfg.perfProfile.ordinal, false)
            sb.spinnerHevMode.setSelection(cfg.hevMode.ordinal, false)
            sb.spinnerProtocol.setSelection(cfg.protocol.ordinal, false)
            sb.spinnerNat64Mode.setSelection(cfg.nat64Mode.ordinal, false)
            sb.spinnerHandshakeVia.setSelection(cfg.handshakeViaMode.ordinal, false)
            sb.etHandshakeViaCustom.setText(cfg.handshakeViaCustom)
            sb.switchAutoH2Fallback.isChecked = cfg.autoFallbackToH2
            sb.switchQuickReconnect.isChecked = cfg.quickReconnect
            sb.etManualPeer.setText(cfg.manualPeer)

            sb.spinnerPsiphonMode.setSelection(cfg.psiphonMode.ordinal, false)
            val regionIdx = VpnConfig.PSIPHON_REGIONS.indexOfFirst {
                it.first.equals(cfg.psiphonRegion, ignoreCase = true)
            }.coerceAtLeast(0)
            sb.spinnerPsiphonRegion.setSelection(regionIdx, false)
            sb.spinnerPsiphonProtocol.setSelection(cfg.psiphonProtocol.ordinal, false)

            sb.switchBypassIran.isChecked = cfg.bypassIran
            sb.switchBypassLan.isChecked = cfg.bypassLan
            sb.spinnerSplitMode.setSelection(cfg.splitTunnelMode.ordinal, false)
            updateSplitButtonLabel(sb, cfg)
            sb.etExitLocation.setText(cfg.exitLocation)
            sb.spinnerIpFamily.setSelection(cfg.ipFamily.ordinal, false)
            sb.etCustomDns.setText(cfg.customDns)
            sb.etRouteDirect.setText(cfg.routeDirectRules)
            sb.etRouteBlock.setText(cfg.routeBlockRules)

            val parsedProxy = StructuredUpstreamProxy.parse(cfg.upstreamProxy)
            sb.switchUpstreamProxy.isChecked = parsedProxy.enabled
            sb.layoutUpstreamProxyFields.visibility = if (parsedProxy.enabled) View.VISIBLE else View.GONE
            sb.spinnerUpstreamProtocol.setSelection(parsedProxy.protocol.ordinal, false)
            sb.etUpstreamHost.setText(parsedProxy.host)
            sb.etUpstreamPort.setText(parsedProxy.port.toString())
            sb.etUpstreamUsername.setText(parsedProxy.username)
            sb.etUpstreamPassword.setText(parsedProxy.password)
            updateProxyBypassButtonLabel(sb, cfg)
            syncUpstreamPreviewAndPreset(sb)

            sb.spinnerScanMode.setSelection(cfg.scanMode.ordinal, false)
            sb.spinnerNoize.setSelection(cfg.noizeProfile.ordinal, false)
            sb.spinnerH3Opener.setSelection(cfg.h3OpenerMode.ordinal, false)
            sb.switchTlsFragment.isChecked = cfg.tlsFragmentation
            sb.etMasqueSni.setText(cfg.masqueSni)
            sb.switchEch.isChecked = cfg.echEnabled
            sb.switchTlsVerify.isChecked = cfg.tlsVerify
            sb.etWgKeepalive.setText(if (cfg.wgKeepaliveSecs > 0) cfg.wgKeepaliveSecs.toString() else "")

            sb.etZeroTrustTeam.setText(cfg.zeroTrustTeam)
            sb.spinnerTheme.setSelection(cfg.themeMode.ordinal, false)
            val intervalIdx = statsIntervalsMs.indexOf(cfg.statsRefreshIntervalMs).takeIf { it >= 0 } ?: 0
            sb.spinnerStatsInterval.setSelection(intervalIdx, false)
            updateAetherV25OptionStates(sb)
        } finally {
            isBindingUi = false
        }
    }

    private fun updateAetherV25OptionStates(sb: LayoutTabSettingsBinding) {
        val proto = AetherProtocol.entries[sb.spinnerProtocol.selectedItemPosition.coerceIn(0, AetherProtocol.entries.lastIndex)]
        val ipFamily = IpFamily.entries[sb.spinnerIpFamily.selectedItemPosition.coerceIn(0, IpFamily.entries.lastIndex)]
        val handshakeMode = HandshakeViaMode.entries[sb.spinnerHandshakeVia.selectedItemPosition.coerceIn(0, HandshakeViaMode.entries.lastIndex)]
        val openerMode = H3OpenerMode.entries[sb.spinnerH3Opener.selectedItemPosition.coerceIn(0, H3OpenerMode.entries.lastIndex)]

        val isGool = proto == AetherProtocol.GOOL
        sb.spinnerNat64Mode.isEnabled = isGool
        sb.spinnerNat64Mode.alpha = if (isGool) 1f else 0.5f
        sb.tvNat64Hint.text = if (isGool) {
            "Active for GOOL: selects public NAT64 country inside WARP."
        } else {
            "Disabled: applies to GOOL (WireGuard over MASQUE) only."
        }

        val h3Supported = VpnConfig.isHandshakeViaSupported(proto, ipFamily)
        sb.spinnerHandshakeVia.isEnabled = h3Supported
        sb.spinnerHandshakeVia.alpha = if (h3Supported) 1f else 0.5f
        sb.etHandshakeViaCustom.visibility = if (h3Supported && handshakeMode == HandshakeViaMode.CUSTOM) View.VISIBLE else View.GONE
        sb.tvHandshakeViaHint.text = when {
            ipFamily == IpFamily.IPV6 -> "Disabled on IPv6-only (--handshake-via requires IPv4/dual-stack H3)."
            proto == AetherProtocol.MASQUE_H2 -> "Disabled on H2: QUIC Connection Migration requires HTTP/3."
            !h3Supported -> "Disabled: applies to HTTP/3 transports (MASQUE H3, GOOL, MIM)."
            handshakeMode == HandshakeViaMode.DE -> "H3 only: starts Psiphon DE helper, then migrates to direct."
            handshakeMode == HandshakeViaMode.CUSTOM -> "H3 only: performs handshake via custom proxy, then migrates."
            else -> "H3 only: QUIC Connection Migration requires HTTP/3."
        }

        val openerApplies = proto == AetherProtocol.MASQUE_H3 || proto == AetherProtocol.GOOL || proto == AetherProtocol.MIM
        sb.spinnerH3Opener.isEnabled = openerApplies
        sb.spinnerH3Opener.alpha = if (openerApplies) 1f else 0.5f
        sb.tvH3OpenerStatus.text = if (!openerApplies) {
            "Inactive on ${proto.label}: applies to HTTP/3 handshakes."
        } else {
            when (openerMode) {
                H3OpenerMode.AUTO -> "Active: stun+quic-v2 (default ON; fd protected before send)."
                H3OpenerMode.STUN -> "Active: stun only (fd protected before send)."
                H3OpenerMode.QUIC_V2 -> "Active: quic-v2 only (fd protected before send)."
                H3OpenerMode.OFF -> "Off: no opener packets sent before H3 handshake."
            }
        }
    }

    private fun updateSplitButtonLabel(sb: LayoutTabSettingsBinding, cfg: VpnConfig) {
        val count = cfg.selectedPackages.size
        sb.btnSplitTunnel.text = if (count > 0) {
            "Select Apps ($count selected)"
        } else {
            getString(R.string.action_pick_apps)
        }
    }

    private fun updateProxyBypassButtonLabel(sb: LayoutTabSettingsBinding, cfg: VpnConfig) {
        val count = cfg.proxyBypassApps.size
        sb.btnProxyBypassApps.text = if (count > 0) {
            "Bypass Proxy App (Direct) • $count selected"
        } else {
            getString(R.string.action_bypass_proxy_app)
        }
    }

    private fun refreshSingBoxSummary(
        cfg: VpnConfig,
        activeProfile: SingBoxProfile? = cachedActiveSingBoxProfile
    ) {
        val sb = settingsBinding ?: return
        sb.layoutSingBoxChain.visibility = if (cfg.singBoxEnabled) View.VISIBLE else View.GONE
        sb.tvChainModeDetail.text = cfg.chainMode.description
        updateSpeedCompareButtonVisibility(cfg)
        val summary = when {
            !cfg.singBoxEnabled -> "OFF • Zero overhead (tap to manage profiles)"
            activeProfile != null ->
                "ON • ${cfg.chainMode.label} • ${activeProfile.protocol}: ${activeProfile.name}"
            else ->
                "ON • ${cfg.chainMode.label} • No profile selected"
        }
        sb.tvSingBoxSummary.text = summary
    }

    private fun updateHomeBadges(
        cfg: VpnConfig,
        activeProfile: SingBoxProfile? = cachedActiveSingBoxProfile
    ) {
        renderRoutePipeline(cfg, activeProfile)
    }

    private fun renderRoutePipeline(
        cfg: VpnConfig? = cachedConfig,
        activeProfile: SingBoxProfile? = cachedActiveSingBoxProfile
    ) {
        val soarState = SoarStateStore.state.value
        val badge = VpnControlCatalog.resolveStatusBadge(VpnStateStore.state.value, soarState)
        binding.tvVpnControlStatusPill.text = badge.label
        when (badge) {
            VpnControlStatusBadge.ON -> {
                binding.tvVpnControlStatusPill.setBackgroundResource(R.drawable.bg_vpn_status_on)
                binding.tvVpnControlStatusPill.setTextColor(Color.parseColor("#3DD598"))
            }
            VpnControlStatusBadge.CONNECTING -> {
                binding.tvVpnControlStatusPill.setBackgroundResource(R.drawable.bg_vpn_status_connecting)
                binding.tvVpnControlStatusPill.setTextColor(Color.parseColor("#8DD8FF"))
            }
            VpnControlStatusBadge.OFF -> {
                binding.tvVpnControlStatusPill.setBackgroundResource(R.drawable.bg_vpn_status_off)
                binding.tvVpnControlStatusPill.setTextColor(Color.parseColor("#91A8C4"))
            }
        }

        val resolvedCfg = cfg ?: return
        val collapsed = VpnControlCatalog.formatCollapsedRoute(
            config = resolvedCfg,
            soarState = soarState,
            soarStoreState = cachedSoarStoreState,
            isSoarSelected = isSoarQuickSelected
        )
        binding.tvVpnControlRoute.text = collapsed.text
        val (iconRes, iconTint) = when (collapsed.section) {
            VpnControlSection.SINGBOX -> R.drawable.ic_singbox_boxes_24 to "#8DD8FF"
            VpnControlSection.PSIPHON -> R.drawable.ic_vpn_shield_24 to "#C2A6FF"
            VpnControlSection.WARP -> R.drawable.ic_cloud_24 to "#8DD8FF"
            VpnControlSection.SOAR -> R.drawable.ic_soar_orbit_24 to "#C2A6FF"
        }
        binding.ivVpnControlActiveSection.setImageResource(iconRes)
        binding.ivVpnControlActiveSection.setColorFilter(Color.parseColor(iconTint))
        renderVpnControlAccordion(resolvedCfg)
    }

    private fun renderVpnControlAccordion(cfg: VpnConfig? = cachedConfig) {
        binding.layoutVpnControlBody.visibility = if (vpnControlState.isExpanded) View.VISIBLE else View.GONE
        binding.ivVpnControlChevron.rotation = if (vpnControlState.isExpanded) 270f else 90f
        if (!vpnControlState.isExpanded) return

        val open = vpnControlState.openSection
        updateAccordionSectionUi(
            section = VpnControlSection.SINGBOX,
            isOpen = open == VpnControlSection.SINGBOX,
            chevron = binding.ivChevronSingBox,
            container = binding.listVpnSingBox,
            cfg = cfg
        )
        updateAccordionSectionUi(
            section = VpnControlSection.PSIPHON,
            isOpen = open == VpnControlSection.PSIPHON,
            chevron = binding.ivChevronPsiphon,
            container = binding.listVpnPsiphon,
            cfg = cfg
        )
        updateAccordionSectionUi(
            section = VpnControlSection.WARP,
            isOpen = open == VpnControlSection.WARP,
            chevron = binding.ivChevronWarp,
            container = binding.listVpnWarp,
            cfg = cfg
        )
        updateAccordionSectionUi(
            section = VpnControlSection.SOAR,
            isOpen = open == VpnControlSection.SOAR,
            chevron = binding.ivChevronSoar,
            container = binding.listVpnSoar,
            cfg = cfg
        )
    }

    private fun updateAccordionSectionUi(
        section: VpnControlSection,
        isOpen: Boolean,
        chevron: ImageView,
        container: LinearLayout,
        cfg: VpnConfig?
    ) {
        chevron.rotation = if (isOpen) 270f else 90f
        container.visibility = if (isOpen) View.VISIBLE else View.GONE
        if (!isOpen) return

        val resolvedCfg = cfg ?: return
        container.removeAllViews()
        when (section) {
            VpnControlSection.SINGBOX -> {
                VpnControlCatalog.singBoxOptions.forEach { opt ->
                    val selected = !isSoarQuickSelected &&
                        resolvedCfg.singBoxEnabled &&
                        resolvedCfg.chainMode == opt.value
                    container.addView(
                        buildVpnControlRow(opt.label, selected) {
                            val updated = VpnControlCatalog.applySingBoxChain(resolvedCfg, opt.value)
                            applyVpnControlConfigUpdate(updated)
                        }
                    )
                }
            }
            VpnControlSection.PSIPHON -> {
                VpnControlCatalog.psiphonOptions.forEach { opt ->
                    val selected = !isSoarQuickSelected &&
                        !resolvedCfg.singBoxEnabled &&
                        resolvedCfg.psiphonMode == opt.value
                    container.addView(
                        buildVpnControlRow(opt.label, selected) {
                            val updated = VpnControlCatalog.applyPsiphonMode(resolvedCfg, opt.value)
                            applyVpnControlConfigUpdate(updated)
                        }
                    )
                }
            }
            VpnControlSection.WARP -> {
                VpnControlCatalog.warpOptions.forEach { opt ->
                    val selected = !isSoarQuickSelected &&
                        !resolvedCfg.singBoxEnabled &&
                        resolvedCfg.psiphonMode == PsiphonMode.OFF &&
                        resolvedCfg.protocol == opt.value
                    container.addView(
                        buildVpnControlRow(opt.label, selected) {
                            val updated = VpnControlCatalog.applyWarpProtocol(resolvedCfg, opt.value)
                            applyVpnControlConfigUpdate(updated)
                        }
                    )
                }
            }
            VpnControlSection.SOAR -> {
                container.addView(buildSoarBlackoutHeaderRow())
                val profiles = cachedSoarStoreState.profiles
                if (profiles.isEmpty()) {
                    val emptyHint = TextView(this).apply {
                        layoutDirection = View.LAYOUT_DIRECTION_LTR
                        textDirection = View.TEXT_DIRECTION_LTR
                        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                        gravity = Gravity.START or Gravity.CENTER_VERTICAL
                        text = "No SOAR configs"
                        textSize = 11.5f
                        setTextColor(Color.parseColor("#91A8C4"))
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                    }
                    container.addView(emptyHint)
                } else {
                    val activeId = cachedSoarStoreState.activeProfileId
                    val soarActive = isSoarQuickSelected || SoarStateStore.state.value.isActive
                    profiles.forEach { profile ->
                        val selected = soarActive && profile.id == activeId
                        container.addView(
                            buildVpnControlRow(profile.name, selected) {
                                isSoarQuickSelected = true
                                cachedSoarStoreState = cachedSoarStoreState.copy(activeProfileId = profile.id)
                                lifecycleScope.launch {
                                    val updatedStore = withContext(Dispatchers.IO) {
                                        SoarProfileStore.setActiveProfile(filesDir, profile.id)
                                    }
                                    cachedSoarStoreState = updatedStore
                                    renderRoutePipeline(resolvedCfg)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun applyVpnControlConfigUpdate(updated: VpnConfig) {
        isSoarQuickSelected = false
        cachedConfig = updated
        lifecycleScope.launch {
            persistConfigAsync(updated)
            renderRoutePipeline(updated)
            notifyReconnectIfVpnActive()
        }
    }

    private fun buildSoarBlackoutHeaderRow(): LinearLayout {
        return LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(4), dp(8), dp(6))

            val icon = ImageView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply {
                    marginEnd = dp(6)
                }
                setImageResource(R.drawable.ic_vpn_shield_24)
                setColorFilter(Color.parseColor("#C2A6FF"))
            }
            val title = TextView(this@MainActivity).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                textDirection = View.TEXT_DIRECTION_LTR
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                text = "SOAR Blackout Protection"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#C2A6FF"))
            }
            addView(icon)
            addView(title)
        }
    }

    private fun buildVpnControlRow(
        label: String,
        selected: Boolean,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
            }
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            minHeight = dp(34)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            text = label
            textSize = 12f
            setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(Color.parseColor(if (selected) "#8DD8FF" else "#FFFFFF"))
            if (selected) {
                setBackgroundResource(R.drawable.bg_vpn_control_item_selected)
            } else {
                val outValue = android.util.TypedValue()
                this@MainActivity.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                setBackgroundResource(outValue.resourceId)
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun updateSpeedCompareButtonVisibility(cfg: VpnConfig? = cachedConfig) {
        val sb = settingsBinding ?: return
        val show = vpnUiStateMachine.current == VpnUiState.CONNECTED && cfg?.isSingBoxOnlyActive == true
        sb.btnSingBoxSpeedCompare.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun setupHomeHeaderAndActions() {
        binding.sparklineDownload.setLineColor(
            ContextCompat.getColor(this, R.color.network_activity_download)
        )
        binding.sparklineUpload.setLineColor(
            ContextCompat.getColor(this, R.color.network_activity_upload)
        )

        binding.btnToggleVpn.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        binding.btnToggleVpn.clipToOutline = true
        binding.btnToggleVpn.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90L).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                }
            }
            false
        }

        setupVpnControlAccordion()

        binding.btnToggleVpn.setOnClickListener {
            if (isSoarQuickSelected && vpnUiStateMachine.current == VpnUiState.DISCONNECTED) {
                val soarState = SoarStateStore.state.value
                if (soarState.isActive) {
                    AetherVpnService.stopSoarVpn(this)
                } else {
                    val prepIntent = VpnService.prepare(this)
                    if (prepIntent != null) {
                        soarVpnPermissionLauncher.launch(prepIntent)
                    } else {
                        AetherVpnService.startSoarVpn(this)
                    }
                }
                return@setOnClickListener
            }

            when (vpnUiStateMachine.onPrimaryButtonTap()) {
                VpnUiAction.START_CONNECT -> {
                    renderHomeState(VpnStateStore.state.value)
                    requestVpnAndConnect()
                }
                VpnUiAction.CANCEL_CONNECT,
                VpnUiAction.DISCONNECT -> {
                    speedCompareJob?.cancel()
                    speedCompareJob = null
                    delayProbeJob?.cancel()
                    delayProbeJob = null
                    VpnStateStore.resetDisconnected()
                    vpnUiStateMachine.onServiceSnapshot(VpnStateStore.state.value)
                    renderHomeState(VpnStateStore.state.value)
                    stopVpnService()
                }
                VpnUiAction.IGNORED -> Unit
            }
        }

        binding.tvDelayPill.setOnClickListener {
            runOnDemandDelayProbe()
        }
    }

    private fun runOnDemandDelayProbe() {
        val isConnected = vpnUiStateMachine.current == VpnUiState.CONNECTED ||
            SoarStateStore.state.value.isConnected
        if (!isConnected) return

        delayProbeJob?.cancel()
        binding.tvDelayPill.text = getString(R.string.delay_testing)
        binding.tvDelayPill.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))

        val socksPort = if (SoarStateStore.state.value.isConnected) {
            SoarEngineManager.DEFAULT_LISTEN_PORT
        } else {
            cachedConfig?.effectiveSocksPort ?: VpnConfig.DEFAULT_SOCKS_PORT
        }

        delayProbeJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                HomeTelemetry.probeGenerate204(socksPort = socksPort)
            }
            if (!isActive) return@launch
            renderDelayPillResult(result)
        }
    }

    private fun renderDelayPillResult(result: DelayProbeResult) {
        binding.tvDelayPill.text = HomeTelemetry.formatDelayLabel(result)
        val colorRes = when (result.band) {
            DelayBand.GREEN -> R.color.log_success
            DelayBand.AMBER -> R.color.warning_text
            DelayBand.RED -> R.color.error_text
        }
        binding.tvDelayPill.setTextColor(ContextCompat.getColor(this, colorRes))
    }

    private fun setupSettingsActions(sb: LayoutTabSettingsBinding) {
        sb.btnSingBoxSpeedCompare.setOnClickListener {
            val cfg = cachedConfig
            if (vpnUiStateMachine.current != VpnUiState.CONNECTED || cfg?.isSingBoxOnlyActive != true) {
                toast("Connect in Xray Only mode first")
                return@setOnClickListener
            }
            sb.btnSingBoxSpeedCompare.isEnabled = false
            sb.btnSingBoxSpeedCompare.text = "Running Speed Check..."
            speedCompareJob?.cancel()
            speedCompareJob = lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) {
                    SingBoxEngineManager.runSocksVsTunSpeedCompare(socksPort = cfg.effectiveSocksPort)
                }
                val line = SingBoxEngineManager.formatSpeedCompareLog(result)
                DiagnosticsLog.record("Xray", line)
                sb.btnSingBoxSpeedCompare.isEnabled = true
                sb.btnSingBoxSpeedCompare.text = "Speed Check (SOCKS5 vs TUN)"
                toast(line)
            }
        }

        sb.cardEngineLab.setOnClickListener {
            startActivity(Intent(this, EngineLabActivity::class.java))
        }

        sb.cardSingBox.setOnClickListener {
            startActivity(Intent(this, SingBoxProfilesActivity::class.java))
        }

        sb.cardSoar.setOnClickListener {
            switchToInlineTab(R.id.nav_soar)
        }

        sb.cardLogs.setOnClickListener {
            switchToInlineTab(R.id.nav_logs)
        }

        sb.switchSingBoxEnabled.setOnCheckedChangeListener { _, isChecked ->
            if (!isBindingUi) {
                sb.layoutSingBoxChain.visibility = if (isChecked) View.VISIBLE else View.GONE
                saveFromUiImmediate()
                cachedConfig?.let {
                    refreshSingBoxSummary(it.copy(singBoxEnabled = isChecked))
                    updateHomeBadges(it.copy(singBoxEnabled = isChecked))
                }
            }
        }

        sb.btnSplitTunnel.setOnClickListener {
            lifecycleScope.launch {
                val current = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
                AppPickerDialog.show(
                    context = this@MainActivity,
                    scope = lifecycleScope,
                    initialSelection = current.selectedPackages
                ) { newSelection ->
                    lifecycleScope.launch {
                        val latest = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
                        val updated = latest.copy(selectedPackages = newSelection)
                        persistConfigAsync(updated)
                        updateSplitButtonLabel(sb, updated)
                    }
                }
            }
        }

        sb.btnProxyBypassApps.setOnClickListener {
            lifecycleScope.launch {
                val current = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
                AppPickerDialog.show(
                    context = this@MainActivity,
                    scope = lifecycleScope,
                    initialSelection = current.proxyBypassApps,
                    title = getString(R.string.action_bypass_proxy_app)
                ) { newSelection ->
                    lifecycleScope.launch {
                        val latest = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
                        val updated = latest.copy(proxyBypassApps = newSelection)
                        persistConfigAsync(updated)
                        updateProxyBypassButtonLabel(sb, updated)
                    }
                }
            }
        }

        sb.btnExportConfig.setOnClickListener {
            lifecycleScope.launch {
                val cfg = withContext(Dispatchers.IO) { cachedConfig ?: VpnConfig.load(this@MainActivity) }
                val json = cfg.toSafeBackupJson()
                val cm = getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("AetherConfigBackup", json))
                toast("Backup JSON copied to clipboard (secrets excluded)")
            }
        }

        sb.btnImportConfig.setOnClickListener {
            val input = EditText(this).apply { hint = "Paste backup JSON here" }
            MaterialAlertDialogBuilder(this)
                .setTitle("Restore Configuration")
                .setView(input)
                .setPositiveButton("Restore") { _, _ ->
                    VpnConfig.fromBackupJson(input.text.toString()).onSuccess { restored ->
                        lifecycleScope.launch {
                            persistConfigAsync(restored)
                            AetherApplication.applyTheme(restored.themeMode)
                            loadConfigIntoUi(restored)
                            toast("Configuration restored")
                        }
                    }.onFailure { e ->
                        toast("Invalid JSON: ${e.message}")
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun setupLogsActions(lb: LayoutTabLogsBinding) {
        lb.headerDiagnostics.setOnClickListener {
            diagnosticsExpanded = !diagnosticsExpanded
            lb.layoutDiagnosticsBody.visibility = if (diagnosticsExpanded) View.VISIBLE else View.GONE
            lb.tvDiagExpandToggle.text = if (diagnosticsExpanded) "Controls ▴" else "Controls ▾"
        }

        lb.btnToggleCore.setOnClickListener {
            val snap = VpnStateStore.state.value
            if (snap.coreActive) {
                AetherVpnService.stopCoreOnly(this)
            } else {
                AetherVpnService.startCoreOnly(this)
            }
        }

        lb.btnToggleTun.setOnClickListener {
            val snap = VpnStateStore.state.value
            if (snap.tunActive) {
                AetherVpnService.stopTunOnly(this)
            } else {
                val prepareIntent = VpnService.prepare(this)
                if (prepareIntent != null) {
                    vpnPermissionLauncher.launch(prepareIntent)
                } else {
                    AetherVpnService.startTunOnly(this)
                }
            }
        }

        lb.btnRunProbe.setOnClickListener {
            val cfg = cachedConfig
            val egressPort = cfg?.effectiveSocksPort ?: VpnConfig.DEFAULT_SOCKS_PORT
            val psiphonMode = cfg?.psiphonMode ?: PsiphonMode.OFF
            val activeChain = if (cfg?.singBoxEnabled == true) cfg.chainMode else null
            lb.tvDiagnosticsSummary.text = "Running on-demand tunnel probe..."
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    TunnelValidator.verifyThroughSocks(
                        egressPort,
                        psiphonMode = psiphonMode,
                        chainMode = activeChain
                    )
                }
                res.onSuccess { v ->
                    DiagnosticsLog.record("System", "Probe OK: IP=${v.publicIp}, WARP=${v.warpStatus}, RTT=${v.latencyMs}ms")
                }.onFailure { e ->
                    DiagnosticsLog.record("System", "Probe failed: ${e.message}")
                }
                refreshIdentityAndDiagnostics()
            }
        }

        applySendLogStatus(lb, LogUploader.getLastStatus(this))

        lb.btnCopyLogs.setOnClickListener {
            val meta = buildSessionMetadata()
            val cat = selectedLogCategory
            val logs = DiagnosticLogBuffer.shared.exportForCopy(
                buildTag = meta.buildTag,
                coreLabel = meta.shortCoreSlug().uppercase(Locale.US),
                category = cat
            )
            val cm = getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText("AetherLogs", logs))
            val tabName = cat?.label ?: "ALL"
            toast("Copied full $tabName log to clipboard")
        }

        lb.btnSendLog.setOnClickListener {
            if (isUploadingLog) return@setOnClickListener
            if (!LogUploader.hasToken(this)) {
                showDiagTokenSetupDialog(lb)
            } else {
                startLogUpload(lb, LogUploader.getToken(this))
            }
        }

        lb.chipGroupLogFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedLogCategory = when (checkedIds.firstOrNull()) {
                R.id.chipLogError -> LogCategory.ERROR
                R.id.chipLogDpi -> LogCategory.DPI_EVASION
                R.id.chipLogXray -> LogCategory.XRAY
                R.id.chipLogTunnel -> LogCategory.TUNNEL
                R.id.chipLogUpdater -> LogCategory.UPDATER
                else -> null
            }
            userAutoScrollEnabled = true
            renderFilteredLogs()
        }

        lb.btnClearLogs.setOnClickListener {
            DiagnosticsLog.clear()
            lastUploadedLogUrl = null
            lb.btnSendLog.text = "Send Log"
            userAutoScrollEnabled = true
            refreshIdentityAndDiagnostics()
        }

        lb.btnResetIdentity.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Reset WARP Identity?")
                .setMessage("Deletes local device identity and cached gateways. A fresh identity will be provisioned on next connect.")
                .setPositiveButton("Reset") { _, _ ->
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) {
                            IdentityRepository.resetIdentity(filesDir)
                        }
                        DiagnosticsLog.record("System", "Local WARP identity reset by user")
                        refreshIdentityAndDiagnostics()
                        toast("Identity cleared")
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun renderHomeState(snapshot: TunnelSnapshot) {
        val uiState = vpnUiStateMachine.current
        val soarState = SoarStateStore.state.value
        val effectiveConnected = uiState == VpnUiState.CONNECTED || soarState.isConnected
        val effectiveConnecting = uiState == VpnUiState.CONNECTING ||
            (soarState.phase == io.aethervpn.android.core.SoarPhase.STARTING)
        val effectiveDisconnecting = uiState == VpnUiState.DISCONNECTING ||
            (soarState.phase == io.aethervpn.android.core.SoarPhase.DISCONNECTING)

        val statusText = when {
            effectiveConnecting -> when (snapshot.phase) {
                TunnelPhase.WAITING_FOR_INTERNET -> "Waiting for Internet"
                TunnelPhase.CORE_CONNECTED -> "Connecting…"
                TunnelPhase.SOCKS5_READY -> "Connecting…"
                TunnelPhase.STARTING_HEV -> "Connecting…"
                TunnelPhase.TUN_ACTIVE -> "Verifying…"
                TunnelPhase.RECONNECTING -> getString(R.string.status_reconnecting)
                else -> getString(R.string.status_connecting_badge)
            }
            effectiveConnected -> getString(R.string.status_connected_pill)
            effectiveDisconnecting -> getString(R.string.status_disconnecting)
            snapshot.phase == TunnelPhase.ERROR -> getString(R.string.status_error)
            else -> getString(R.string.status_disconnected)
        }
        binding.tvStatus.text = statusText

        val statusDotColor = when {
            effectiveConnected -> R.color.emerald_glow
            effectiveConnecting -> R.color.warning_text
            snapshot.phase == TunnelPhase.ERROR -> R.color.error_text
            else -> R.color.text_secondary
        }
        binding.viewStatusDot.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(this, statusDotColor))

        binding.tvStatusSubtitle.text = when {
            effectiveConnected -> getString(R.string.status_connected_subtitle)
            effectiveConnecting -> getString(R.string.status_connecting_subtitle)
            else -> getString(R.string.status_disconnected_subtitle)
        }

        val effectiveOrbState = when {
            effectiveConnected -> VpnUiState.CONNECTED
            effectiveConnecting -> VpnUiState.CONNECTING
            effectiveDisconnecting -> VpnUiState.DISCONNECTING
            else -> VpnUiState.DISCONNECTED
        }
        renderHeroOrb(
            uiState = effectiveOrbState,
            isError = snapshot.phase == TunnelPhase.ERROR,
            connectedSinceMs = snapshot.connectedSinceMs
        )

        if (!effectiveConnected) {
            ipLookupJob?.cancel()
            ipLookupJob = null
            lastIpLookupSessionMs = 0L
            fallbackPublicIp = null
            fallbackCountryCode = null
        } else if (snapshot.verifiedPublicIp == null &&
            lastIpLookupSessionMs != snapshot.connectedSinceMs &&
            ipLookupJob?.isActive != true
        ) {
            lastIpLookupSessionMs = snapshot.connectedSinceMs
            triggerSingleConnectedIpLookup()
        }

        val displayIp = snapshot.verifiedPublicIp ?: if (effectiveConnected) fallbackPublicIp else null
        val displayCountryCode = snapshot.countryCode ?: if (effectiveConnected) fallbackCountryCode else null
        val flagEmoji = if (effectiveConnected && displayIp != null) {
            HomeTelemetry.countryCodeToFlagEmoji(displayCountryCode.orEmpty())
        } else {
            ""
        }
        if (flagEmoji.isNotEmpty()) {
            binding.tvPublicIpFlag.text = flagEmoji
            binding.tvPublicIpFlag.visibility = View.VISIBLE
        } else {
            binding.tvPublicIpFlag.text = ""
            binding.tvPublicIpFlag.visibility = View.GONE
        }
        binding.tvPublicIp.text = if (displayIp != null) {
            val colo = snapshot.colo?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            "$displayIp$colo"
        } else {
            "—"
        }

        val hasError = !snapshot.errorMessage.isNullOrBlank()
        binding.tvError.text = snapshot.errorMessage.orEmpty()
        binding.cardError.visibility = if (hasError) View.VISIBLE else View.GONE

        val showTelemetry = snapshot.phase == TunnelPhase.VPN_CONNECTED || snapshot.tunActive
        if (!showTelemetry) {
            lastRxBytes = -1L
            lastTxBytes = -1L
            lastStatsAtMs = 0L
            val zeroSpeed = HomeTelemetry.formatSpeedParts(0L)
            binding.tvTrafficDownload.text = zeroSpeed.value
            binding.tvTrafficDownloadUnit.text = zeroSpeed.unit
            binding.tvTrafficUpload.text = zeroSpeed.value
            binding.tvTrafficUploadUnit.text = zeroSpeed.unit
            binding.sparklineDownload.reset()
            binding.sparklineUpload.reset()
            binding.tvDelayPill.text = getString(R.string.delay_tap_short)
            binding.tvDelayPill.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
        }

        logsBinding?.let { lb -> renderLogsComponentSummary(lb, snapshot) }
        updateSpeedCompareButtonVisibility()
    }

    private fun triggerSingleConnectedIpLookup() {
        val socksPort = if (SoarStateStore.state.value.isConnected) {
            SoarEngineManager.DEFAULT_LISTEN_PORT
        } else {
            cachedConfig?.effectiveSocksPort ?: VpnConfig.DEFAULT_SOCKS_PORT
        }
        ipLookupJob?.cancel()
        ipLookupJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                TunnelValidator.verifyThroughSocks(
                    socksPort = socksPort,
                    requireWarpOverride = false,
                    maxAttempts = 1
                )
            }
            if (!isActive) return@launch
            result.onSuccess { verified ->
                fallbackPublicIp = verified.publicIp
                fallbackCountryCode = verified.countryCode.ifBlank { null }
                renderHomeState(VpnStateStore.state.value)
            }
        }
    }

    private fun renderHeroOrb(
        uiState: VpnUiState,
        isError: Boolean,
        connectedSinceMs: Long = 0L
    ) {
        when (uiState) {
            VpnUiState.DISCONNECTED -> {
                stopOrbPulse()
                binding.viewOrbGlowBackdrop.alpha = 0.25f
                binding.heroOrbOuterRing.setBackgroundResource(R.drawable.bg_hero_orb_outer_disconnected)
                binding.heroOrbInnerCircle.setBackgroundResource(R.drawable.bg_hero_orb_inner_disconnected)
                val tint = if (isError) R.color.error_text else R.color.text_secondary
                binding.ivHeroOrbPower.imageTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(this, tint))
                binding.tvOrbActionLabel.text = getString(R.string.action_connect)
                binding.tvOrbActionSublabel.typeface = Typeface.DEFAULT
                binding.tvOrbActionSublabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                binding.tvOrbActionSublabel.text = HomeTelemetry.formatHeroOrbSublabel(
                    uiState = VpnUiState.DISCONNECTED,
                    disconnectedLabel = getString(R.string.label_tap_to_connect)
                )
                binding.btnToggleVpn.isEnabled = true
                binding.btnToggleVpn.contentDescription = getString(R.string.action_connect)
            }
            VpnUiState.CONNECTING -> {
                binding.viewOrbGlowBackdrop.alpha = 0.55f
                binding.heroOrbOuterRing.setBackgroundResource(R.drawable.bg_hero_orb_outer_connecting)
                binding.heroOrbInnerCircle.setBackgroundResource(R.drawable.bg_hero_orb_inner_connecting)
                binding.ivHeroOrbPower.imageTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.warning_text))
                binding.tvOrbActionLabel.text = getString(R.string.status_connecting_badge)
                binding.tvOrbActionSublabel.typeface = Typeface.DEFAULT
                binding.tvOrbActionSublabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                binding.tvOrbActionSublabel.text = HomeTelemetry.formatHeroOrbSublabel(
                    uiState = VpnUiState.CONNECTING,
                    connectingLabel = getString(R.string.label_tap_to_cancel)
                )
                binding.btnToggleVpn.isEnabled = true
                binding.btnToggleVpn.contentDescription = getString(R.string.action_cancel)
                startOrbPulse()
            }
            VpnUiState.CONNECTED -> {
                stopOrbPulse()
                binding.viewOrbGlowBackdrop.alpha = 0.95f
                binding.heroOrbOuterRing.setBackgroundResource(R.drawable.bg_hero_orb_outer_connected)
                binding.heroOrbInnerCircle.setBackgroundResource(R.drawable.bg_hero_orb_inner_connected)
                binding.ivHeroOrbPower.imageTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.emerald_glow))
                binding.tvOrbActionLabel.text = getString(R.string.action_disconnect)
                binding.tvOrbActionSublabel.typeface = Typeface.MONOSPACE
                binding.tvOrbActionSublabel.setTextColor(ContextCompat.getColor(this, R.color.emerald_glow))
                val elapsedSec = if (connectedSinceMs > 0L) {
                    ((System.currentTimeMillis() - connectedSinceMs) / 1000L).coerceAtLeast(0L)
                } else 0L
                binding.tvOrbActionSublabel.text = HomeTelemetry.formatHeroOrbSublabel(
                    uiState = VpnUiState.CONNECTED,
                    elapsedSeconds = elapsedSec
                )
                binding.btnToggleVpn.isEnabled = true
                binding.btnToggleVpn.contentDescription = getString(R.string.action_disconnect)
            }
            VpnUiState.DISCONNECTING -> {
                stopOrbPulse()
                binding.viewOrbGlowBackdrop.alpha = 0.25f
                binding.heroOrbOuterRing.setBackgroundResource(R.drawable.bg_hero_orb_outer_disconnected)
                binding.heroOrbInnerCircle.setBackgroundResource(R.drawable.bg_hero_orb_inner_disconnected)
                binding.ivHeroOrbPower.imageTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_secondary))
                binding.tvOrbActionLabel.text = getString(R.string.status_disconnecting)
                binding.tvOrbActionSublabel.typeface = Typeface.DEFAULT
                binding.tvOrbActionSublabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                binding.tvOrbActionSublabel.text = HomeTelemetry.formatHeroOrbSublabel(VpnUiState.DISCONNECTING)
                binding.btnToggleVpn.isEnabled = false
                binding.btnToggleVpn.contentDescription = getString(R.string.status_disconnecting)
            }
        }
    }

    private fun startOrbPulse() {
        if (orbPulseAnimator?.isRunning == true) return
        orbPulseAnimator?.cancel()
        orbPulseAnimator = ObjectAnimator.ofFloat(binding.heroOrbOuterRing, View.ALPHA, 1f, 0.25f).apply {
            duration = 900L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopOrbPulse() {
        orbPulseAnimator?.cancel()
        orbPulseAnimator = null
        binding.heroOrbOuterRing.alpha = 1f
    }

    private fun renderLogsComponentSummary(lb: LayoutTabLogsBinding, snapshot: TunnelSnapshot) {
        val egressPort = cachedConfig?.effectiveSocksPort ?: VpnConfig.DEFAULT_SOCKS_PORT
        lb.tvComponentStatusSummary.text =
            "Core: ${if (snapshot.coreActive) "Ready (127.0.0.1:$egressPort)" else "Stopped"} • TUN: ${if (snapshot.tunActive) "Active (/dev/tun)" else "Stopped"}"
        lb.btnToggleCore.text = if (snapshot.coreActive) getString(R.string.action_stop_core) else getString(R.string.action_start_core)
        lb.btnToggleTun.text = if (snapshot.tunActive) getString(R.string.action_stop_tun) else getString(R.string.action_start_tun)
    }

    private fun renderLiveTrafficAndDuration(snapshot: TunnelSnapshot) {
        val stats = AetherVpnService.readLiveStats()
        val now = System.currentTimeMillis()
        if (lastRxBytes >= 0L && now > lastStatsAtMs) {
            val elapsedMs = now - lastStatsAtMs
            val rxRate = HomeTelemetry.computeSafeRateBytesPerSec(stats.rxBytes, lastRxBytes, elapsedMs)
            val txRate = HomeTelemetry.computeSafeRateBytesPerSec(stats.txBytes, lastTxBytes, elapsedMs)
            val rxFormatted = HomeTelemetry.formatSpeedParts(rxRate)
            val txFormatted = HomeTelemetry.formatSpeedParts(txRate)
            binding.tvTrafficDownload.text = rxFormatted.value
            binding.tvTrafficDownloadUnit.text = rxFormatted.unit
            binding.tvTrafficUpload.text = txFormatted.value
            binding.tvTrafficUploadUnit.text = txFormatted.unit
            binding.sparklineDownload.pushSample(rxRate.toFloat())
            binding.sparklineUpload.pushSample(txRate.toFloat())
        }
        lastRxBytes = stats.rxBytes
        lastTxBytes = stats.txBytes
        lastStatsAtMs = now

        val elapsedSec = if (snapshot.connectedSinceMs > 0L) {
            ((now - snapshot.connectedSinceMs) / 1000L).coerceAtLeast(0L)
        } else 0L
        binding.tvOrbActionSublabel.text = HomeTelemetry.formatHeroOrbSublabel(
            uiState = VpnUiState.CONNECTED,
            elapsedSeconds = elapsedSec
        )
    }

    private fun refreshIdentityAndDiagnostics() {
        val lb = logsBinding ?: return
        lifecycleScope.launch {
            val (id, cfg) = withContext(Dispatchers.IO) {
                Pair(IdentityRepository.load(filesDir), cachedConfig ?: VpnConfig.load(this@MainActivity))
            }
            if (!isActive) return@launch
            cachedConfig = cfg
            lb.tvIdentitySummary.text = buildString {
                append("Identity: ").append(if (id.provisioned) "Provisioned" else "Not provisioned").append(" | ")
                if (id.deviceId.isNotBlank()) append("Device: ").append(id.deviceId.take(12)).append("... | ")
                if (id.ipv4.isNotBlank()) append("IPv4: ").append(id.ipv4).append(" | ")
                append("Gateway: ").append(id.cachedGateway.ifBlank { "Auto" })
            }

            val snap = VpnStateStore.state.value
            val nativeHeapMb = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
            val jvmUsedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024.0 * 1024.0)
            val dnsLabel = when {
                cfg.useMapDns -> "HEV mapdns (${VpnConfig.DNS_IPV4_MAPDNS}:53)"
                cfg.customDns.isNotBlank() -> cfg.customDns
                else -> "1.1.1.1 (TUN)"
            }
            lb.tvDiagnosticsSummary.text = buildString {
                append("Phase: ").append(snap.phase.label).append(" • ")
                append("DNS: ").append(dnsLabel).append(" • ")
                append("Heap: ").append(String.format(Locale.US, "%.1fM JVM / %.1fM Native", jvmUsedMb, nativeHeapMb))
            }

            renderLogsComponentSummary(lb, snap)
        }
    }

    private fun requestVpnAndConnect() {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            awaitingVpnPermission = true
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            startVpnService()
        }
    }

    private fun startVpnService() {
        AetherVpnService.startVpn(this)
    }

    private fun stopVpnService() {
        AetherVpnService.stopVpn(this)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun formatBytes(bytes: Long): String = HomeTelemetry.formatBytes(bytes)

    private fun formatDuration(seconds: Long): String = HomeTelemetry.formatDuration(seconds)

    private fun showHomeUpdateBadge(release: ReleaseInfo) {
        pendingUpdateRelease = release
        settingsBinding?.let { applySettingsUpdateBadge(it, release) }
    }

    private fun applySettingsUpdateBadge(sb: LayoutTabSettingsBinding, release: ReleaseInfo) {
        sb.tvUpdateAvailableBadge.visibility = View.VISIBLE
        sb.tvSoftwareUpdateSummary.text = "v${release.versionName} available — tap to update"
    }

    private fun setupSettingsAboutAndUpdate(sb: LayoutTabSettingsBinding) {
        val versionLabel = "v${BuildConfig.VERSION_NAME}"
        sb.tvAboutAppVersion.text = "${getString(R.string.app_name)} • $versionLabel"
        sb.tvAboutChannelBadge.text = getString(
            if (BuildConfig.DEBUG) R.string.channel_debug_prerelease else R.string.channel_stable
        )
        sb.tvAboutDeviceInfo.text =
            "Device Model: ${Build.MANUFACTURER} ${Build.MODEL} • " +
                "Android Version: Android ${Build.VERSION.RELEASE} • " +
                "SDK Level: API ${Build.VERSION.SDK_INT}"

        sb.cardSoftwareUpdate.setOnClickListener {
            startActivity(Intent(this, UpdateActivity::class.java))
        }

        sb.tvAboutGithub.setOnClickListener {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateManager.GITHUB_REPO_URL)))
            }.onFailure {
                toast("Unable to open browser")
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}

package io.aethervpn.android.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.aethervpn.android.R
import io.aethervpn.android.core.PsiphonMode
import io.aethervpn.android.core.SoarPhase
import io.aethervpn.android.core.SoarRuntimeState
import io.aethervpn.android.core.SoarStateStore
import io.aethervpn.android.core.TunnelPhase
import io.aethervpn.android.core.TunnelSnapshot
import io.aethervpn.android.core.VpnConfig
import io.aethervpn.android.core.VpnStateStore
import io.aethervpn.android.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

internal data class TileUiModel(
    val state: Int,
    val subtitle: String
)

internal object TileStateMapper {
    fun resolveModeLabel(config: VpnConfig, soarState: SoarRuntimeState): String {
        if (soarState.isActive) return "Soar"
        if (config.singBoxEnabled) return config.chainMode.label
        return when (config.psiphonMode) {
            PsiphonMode.OFF -> "WARP"
            PsiphonMode.WARP_TO_PSIPHON -> "WARP → Psiphon"
            PsiphonMode.PSIPHON_TO_WARP -> "Psiphon → WARP"
            PsiphonMode.PSIPHON_ONLY -> "Psiphon"
        }
    }

    fun map(
        snapshot: TunnelSnapshot,
        soarState: SoarRuntimeState,
        config: VpnConfig
    ): TileUiModel {
        val state = when {
            snapshot.phase == TunnelPhase.VPN_CONNECTED ||
                snapshot.tunActive ||
                snapshot.phase.isWorking ||
                soarState.isActive -> Tile.STATE_ACTIVE
            snapshot.phase == TunnelPhase.DISCONNECTING ||
                soarState.phase == SoarPhase.DISCONNECTING ||
                snapshot.phase == TunnelPhase.ERROR -> Tile.STATE_UNAVAILABLE
            else -> Tile.STATE_INACTIVE
        }
        return TileUiModel(
            state = state,
            subtitle = resolveModeLabel(config, soarState)
        )
    }
}

/**
 * Lightweight Quick Settings Tile for one-tap VPN toggle from the notification shade.
 * Zero idle RAM: coroutine listener runs only between onStartListening() and onStopListening().
 */
class AetherTileService : TileService() {

    private var listenScope: CoroutineScope? = null
    private var listenJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listenJob?.cancel()
        listenScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        listenScope = scope
        listenJob = scope.launch {
            val config = VpnConfig.load(this@AetherTileService)
            combine(VpnStateStore.state, SoarStateStore.state) { snap, soar ->
                snap to soar
            }.collectLatest { (snap, soar) ->
                updateTile(TileStateMapper.map(snap, soar, config))
            }
        }
    }

    override fun onStopListening() {
        listenJob?.cancel()
        listenJob = null
        listenScope?.cancel()
        listenScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val snap = VpnStateStore.state.value
        val soar = SoarStateStore.state.value

        if (soar.isActive) {
            AetherVpnService.stopSoarVpn(this)
            return
        }
        if (snap.phase == TunnelPhase.VPN_CONNECTED || snap.tunActive || snap.phase.isWorking) {
            AetherVpnService.stopVpn(this)
            return
        }

        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    this,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launchIntent)
            }
            return
        }

        AetherVpnService.startVpn(this)
    }

    private fun updateTile(model: TileUiModel) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_aether_label)
        tile.state = model.state
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = model.subtitle
        }
        tile.updateTile()
    }
}

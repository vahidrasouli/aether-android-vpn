package io.aethervpn.android.core

enum class VpnControlSection {
    SINGBOX,
    PSIPHON,
    WARP,
    SOAR
}

enum class VpnControlStatusBadge(val label: String) {
    ON("ON"),
    CONNECTING("CONNECTING"),
    OFF("OFF")
}

data class VpnControlOption<T>(
    val value: T,
    val label: String
)

data class VpnControlCollapsedRoute(
    val section: VpnControlSection,
    val text: String
)

data class VpnControlAccordionState(
    val isExpanded: Boolean = false,
    val openSection: VpnControlSection? = null
) {
    fun togglePanel(): VpnControlAccordionState = copy(isExpanded = !isExpanded)

    fun toggleSection(section: VpnControlSection): VpnControlAccordionState =
        copy(openSection = if (openSection == section) null else section)
}

object VpnControlCatalog {

    val singBoxOptions: List<VpnControlOption<ChainMode>> = listOf(
        VpnControlOption(ChainMode.SINGBOX_ONLY, "Sing-Box Only"),
        VpnControlOption(ChainMode.SINGBOX_TO_WARP, "Sing-Box \u2192 WARP"),
        VpnControlOption(ChainMode.SINGBOX_TO_PSIPHON, "Sing-Box \u2192 Psiphon"),
        VpnControlOption(ChainMode.SINGBOX_TO_WARP_TO_PSIPHON, "Sing-Box \u2192 WARP \u2192 Psiphon"),
        VpnControlOption(ChainMode.SINGBOX_TO_PSIPHON_TO_WARP, "Sing-Box \u2192 Psiphon \u2192 WARP"),
        VpnControlOption(ChainMode.WARP_TO_SINGBOX, "WARP \u2192 Sing-Box"),
        VpnControlOption(ChainMode.PSIPHON_TO_SINGBOX, "Psiphon \u2192 Sing-Box")
    )

    val psiphonOptions: List<VpnControlOption<PsiphonMode>> = listOf(
        VpnControlOption(PsiphonMode.OFF, "Off (WARP Only)"),
        VpnControlOption(PsiphonMode.PSIPHON_ONLY, "Psiphon Only"),
        VpnControlOption(PsiphonMode.WARP_TO_PSIPHON, "WARP \u2192 Psiphon"),
        VpnControlOption(PsiphonMode.PSIPHON_TO_WARP, "Psiphon \u2192 WARP")
    )

    val warpOptions: List<VpnControlOption<AetherProtocol>> = listOf(
        VpnControlOption(AetherProtocol.MASQUE_H3, "MASQUE (HTTP/3 QUIC)"),
        VpnControlOption(AetherProtocol.MASQUE_H2, "MASQUE (HTTP/2 TCP)"),
        VpnControlOption(AetherProtocol.WIREGUARD, "WireGuard (WARP)"),
        VpnControlOption(AetherProtocol.GOOL, "GOOL (WireGuard over MASQUE)"),
        VpnControlOption(AetherProtocol.GOOL_CLASSIC, "GOOL Classic (Nested MASQUE)"),
        VpnControlOption(AetherProtocol.MIM, "MIM (Nested MASQUE)")
    )

    fun resolveStatusBadge(
        snapshot: VpnStateSnapshot,
        soarState: SoarRuntimeState
    ): VpnControlStatusBadge {
        return when {
            snapshot.phase == TunnelPhase.VPN_CONNECTED ||
                snapshot.tunActive ||
                soarState.isActive -> VpnControlStatusBadge.ON
            snapshot.phase.isConnecting -> VpnControlStatusBadge.CONNECTING
            else -> VpnControlStatusBadge.OFF
        }
    }

    fun formatCollapsedRoute(
        config: VpnConfig,
        soarState: SoarRuntimeState,
        soarStoreState: SoarProfileStoreState,
        isSoarSelected: Boolean
    ): VpnControlCollapsedRoute {
        return when {
            isSoarSelected || soarState.isActive -> {
                val soarName = soarState.profileName.ifBlank {
                    soarStoreState.activeProfile?.name ?: "No SOAR configs"
                }
                VpnControlCollapsedRoute(
                    section = VpnControlSection.SOAR,
                    text = "SOAR > $soarName"
                )
            }
            config.singBoxEnabled -> {
                val label = singBoxOptions.firstOrNull { it.value == config.chainMode }?.label
                    ?: config.chainMode.label
                VpnControlCollapsedRoute(
                    section = VpnControlSection.SINGBOX,
                    text = "Sing-Box > $label"
                )
            }
            config.psiphonMode != PsiphonMode.OFF -> {
                val label = psiphonOptions.firstOrNull { it.value == config.psiphonMode }?.label
                    ?: config.psiphonMode.label
                VpnControlCollapsedRoute(
                    section = VpnControlSection.PSIPHON,
                    text = "Psiphon > $label"
                )
            }
            else -> {
                val label = warpOptions.firstOrNull { it.value == config.protocol }?.label
                    ?: config.protocol.label
                VpnControlCollapsedRoute(
                    section = VpnControlSection.WARP,
                    text = "WARP > $label"
                )
            }
        }
    }

    fun applySingBoxChain(base: VpnConfig, chainMode: ChainMode): VpnConfig =
        base.copy(
            singBoxEnabled = true,
            singBoxOnly = (chainMode == ChainMode.SINGBOX_ONLY),
            chainMode = chainMode
        )

    fun applyPsiphonMode(base: VpnConfig, psiphonMode: PsiphonMode): VpnConfig =
        base.copy(
            singBoxEnabled = false,
            singBoxOnly = false,
            psiphonMode = psiphonMode
        )

    fun applyWarpProtocol(base: VpnConfig, protocol: AetherProtocol): VpnConfig =
        base.copy(
            singBoxEnabled = false,
            singBoxOnly = false,
            psiphonMode = PsiphonMode.OFF,
            protocol = protocol
        )
}

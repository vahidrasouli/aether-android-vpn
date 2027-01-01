package io.aethervpn.android.core

/**
 * Execution plan for multi-hop Xray <-> Aether WARP <-> Psiphon chaining.
 *
 * Guarantees strict dependency startup order (upstream ready before downstream)
 * and clean reverse-order teardown on disconnect.
 */
data class ChainExecutionPlan(
    val chainMode: ChainMode,
    val tunTargetPort: Int,
    val startXrayFirst: Boolean,
    val startAetherEngine: Boolean,
    val aetherEffectiveConfig: VpnConfig?,
    val xrayUpstreamSocksPort: Int?,
    val requireWarpValidation: Boolean,
    val protocolLabel: String,
    val autoBumpedPerfProfile: Boolean = false
)

object ChainOrchestrator {

    private val XRAY_UPSTREAM_URL = "socks5://${VpnConfig.LOOPBACK_HOST}:${VpnConfig.XRAY_SOCKS_PORT}"
    private val QUIC_PROTOCOLS = setOf("hysteria2", "hy2", "tuic")

    fun isQuicOutbound(profileProtocol: String, rawUriOrJson: String? = null): Boolean {
        if (profileProtocol.trim().lowercase() in QUIC_PROTOCOLS) return true
        if (!rawUriOrJson.isNullOrBlank()) {
            return XrayConfigParser.isQuicOutbound(rawUriOrJson, profileProtocol)
        }
        return false
    }

    fun plan(
        config: VpnConfig,
        profileProtocol: String = "Xray",
        rawUriOrJson: String? = null
    ): ChainExecutionPlan {
        val mode = config.chainMode
        val shouldBumpPerfForQuic = mode == ChainMode.WARP_TO_XRAY &&
            config.perfProfile == PerfProfile.LOW &&
            isQuicOutbound(profileProtocol, rawUriOrJson)
        val aetherCfg: VpnConfig? = when (mode) {
            ChainMode.XRAY_ONLY -> null
            ChainMode.XRAY_TO_WARP -> config.copy(
                xrayEnabled = false,
                xrayOnly = false,
                psiphonMode = PsiphonMode.OFF,
                upstreamProxy = XRAY_UPSTREAM_URL
            )
            ChainMode.XRAY_TO_PSIPHON -> config.copy(
                xrayEnabled = false,
                xrayOnly = false,
                psiphonMode = PsiphonMode.PSIPHON_ONLY,
                upstreamProxy = XRAY_UPSTREAM_URL
            )
            ChainMode.XRAY_TO_WARP_TO_PSIPHON -> config.copy(
                xrayEnabled = false,
                xrayOnly = false,
                psiphonMode = PsiphonMode.WARP_TO_PSIPHON,
                upstreamProxy = XRAY_UPSTREAM_URL
            )
            ChainMode.XRAY_TO_PSIPHON_TO_WARP -> config.copy(
                xrayEnabled = false,
                xrayOnly = false,
                psiphonMode = PsiphonMode.PSIPHON_TO_WARP,
                upstreamProxy = XRAY_UPSTREAM_URL
            )
            ChainMode.WARP_TO_XRAY -> config.copy(
                xrayEnabled = false,
                xrayOnly = false,
                psiphonMode = PsiphonMode.OFF,
                perfProfile = if (shouldBumpPerfForQuic) PerfProfile.MEDIUM else config.perfProfile
            )
            ChainMode.PSIPHON_TO_XRAY -> config.copy(
                xrayEnabled = false,
                xrayOnly = false,
                psiphonMode = PsiphonMode.PSIPHON_ONLY
            )
        }

        val xrayUpstreamPort: Int? = when (mode) {
            ChainMode.WARP_TO_XRAY -> VpnConfig.DEFAULT_SOCKS_PORT
            ChainMode.PSIPHON_TO_XRAY -> VpnConfig.PSIPHON_SOCKS_PORT
            else -> null
        }

        val protoLabel = when (mode) {
            ChainMode.XRAY_ONLY -> "Xray ($profileProtocol)"
            else -> "${mode.label} ($profileProtocol)"
        }

        return ChainExecutionPlan(
            chainMode = mode,
            tunTargetPort = mode.tunTargetPort,
            startXrayFirst = mode.startXrayFirst,
            startAetherEngine = mode != ChainMode.XRAY_ONLY,
            aetherEffectiveConfig = aetherCfg,
            xrayUpstreamSocksPort = xrayUpstreamPort,
            requireWarpValidation = mode.isWarpFinalEgress,
            protocolLabel = protoLabel,
            autoBumpedPerfProfile = shouldBumpPerfForQuic
        )
    }

    fun formatTopology(config: VpnConfig, activeProfile: XrayProfile? = null): String {
        val prefix = "TUN (${VpnConfig.TUN_IPV4_ADDRESS}) -> HEV"
        val warpHop = "Aether WARP (${VpnConfig.LOOPBACK_HOST}:${VpnConfig.DEFAULT_SOCKS_PORT})"
        val psiphonHop = "Psiphon (${VpnConfig.LOOPBACK_HOST}:${VpnConfig.PSIPHON_SOCKS_PORT})"
        val xrayHop = "Xray (${VpnConfig.LOOPBACK_HOST}:${VpnConfig.XRAY_SOCKS_PORT})"
        val outboundDesc = activeProfile?.let {
            XrayConfigParser.formatOutboundDescriptor(it.rawUriOrJson, it.protocol)
        } ?: "none"

        if (config.xrayEnabled) {
            return when (config.chainMode) {
                ChainMode.XRAY_ONLY -> "$prefix -> $xrayHop -> $outboundDesc"
                ChainMode.XRAY_TO_WARP -> "$prefix -> $warpHop -> $xrayHop -> $outboundDesc"
                ChainMode.XRAY_TO_PSIPHON -> "$prefix -> $psiphonHop -> $xrayHop -> $outboundDesc"
                ChainMode.XRAY_TO_WARP_TO_PSIPHON -> "$prefix -> $psiphonHop -> $warpHop -> $xrayHop -> $outboundDesc"
                ChainMode.XRAY_TO_PSIPHON_TO_WARP -> "$prefix -> $warpHop -> $psiphonHop -> $xrayHop -> $outboundDesc"
                ChainMode.WARP_TO_XRAY -> "$prefix -> $xrayHop -> $warpHop -> $outboundDesc"
                ChainMode.PSIPHON_TO_XRAY -> "$prefix -> $xrayHop -> $psiphonHop -> $outboundDesc"
            }
        }

        val upstreamHop = sanitizeUpstreamEndpoint(config.upstreamProxy)
        val egressSuffix = if (upstreamHop != null) " -> Upstream ($upstreamHop)" else " -> Direct"
        return when (config.psiphonMode) {
            PsiphonMode.OFF -> "$prefix -> $warpHop$egressSuffix"
            PsiphonMode.WARP_TO_PSIPHON -> "$prefix -> $psiphonHop -> $warpHop$egressSuffix"
            PsiphonMode.PSIPHON_TO_WARP -> "$prefix -> $warpHop -> $psiphonHop$egressSuffix"
            PsiphonMode.PSIPHON_ONLY -> "$prefix -> $psiphonHop$egressSuffix"
        }
    }

    private fun sanitizeUpstreamEndpoint(rawUpstream: String): String? {
        val trimmed = rawUpstream.trim()
        if (trimmed.isBlank()) return null
        val withoutScheme = trimmed.substringAfter("://", trimmed)
        return withoutScheme.substringAfterLast("@").substringBefore("/").ifBlank { null }
    }
}

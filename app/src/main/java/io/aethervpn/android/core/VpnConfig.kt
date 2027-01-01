package io.aethervpn.android.core

import android.content.Context
import android.content.SharedPreferences
import java.net.InetAddress
import java.net.InetSocketAddress
import org.json.JSONArray
import org.json.JSONObject

enum class ProfileLevel(val label: String) {
    BATTERY_EFFICIENT("Battery Efficient"),
    BALANCED("Balanced"),
    ADVANCED("Advanced")
}

enum class AetherProtocol(val cliProtocol: String, val label: String, val usesMasque: Boolean) {
    MASQUE_H3("masque", "MASQUE (HTTP/3 QUIC)", true),
    MASQUE_H2("masque", "MASQUE (HTTP/2 TCP)", true),
    WIREGUARD("wg", "WireGuard (WARP)", false),
    GOOL("gool", "GOOL (WireGuard over MASQUE)", true),
    GOOL_CLASSIC("gool", "GOOL Classic (Nested WireGuard)", false),
    MIM("mim", "MIM (Nested MASQUE)", true)
}

enum class ScanMode(val cliValue: String, val label: String) {
    TURBO("turbo", "Turbo (Lowest battery)"),
    BALANCED("balanced", "Balanced"),
    THOROUGH("thorough", "Thorough"),
    VERIFIED("verified", "Verified / Stealth"),
    IRONCLAD("ironclad", "Ironclad (Deep verify)")
}

enum class IpFamily(val cliValue: String, val label: String) {
    IPV4("v4", "IPv4 Only (Stable Mobile)"),
    BOTH("both", "IPv4 + IPv6 (Dual-Stack)"),
    IPV6("v6", "IPv6 Only")
}

enum class PerfProfile(val cliValue: String, val label: String) {
    LOW("low", "Low (Mobile / Battery)"),
    MEDIUM("medium", "Medium (Balanced)"),
    HIGH("high", "High (Maximum Throughput)")
}

enum class HevMode(val label: String) {
    TCP_UDP("hev-socks5-tunnel (TCP + UDP)"),
    TCP_ONLY("hev-socks5-tunnel (TCP only)")
}

enum class PsiphonMode(val label: String, val cliValue: String) {
    OFF("Off (WARP Only)", "off"),
    WARP_TO_PSIPHON("WARP → Psiphon (Chain)", "chain"),
    PSIPHON_TO_WARP("Psiphon → WARP (Reverse)", "reverse"),
    PSIPHON_ONLY("Psiphon Only", "only")
}

enum class ChainMode(
    val label: String,
    val description: String,
    val tunTargetPort: Int,
    val startXrayFirst: Boolean,
    val requiresWarp: Boolean,
    val requiresPsiphon: Boolean,
    val isWarpFinalEgress: Boolean,
    val isPsiphonFinalEgress: Boolean,
    val isXrayFinalEgress: Boolean
) {
    XRAY_ONLY(
        label = "Xray Only",
        description = "TUN → Xray:1825",
        tunTargetPort = 1825,
        startXrayFirst = true,
        requiresWarp = false,
        requiresPsiphon = false,
        isWarpFinalEgress = false,
        isPsiphonFinalEgress = false,
        isXrayFinalEgress = true
    ),
    XRAY_TO_WARP(
        label = "Xray → WARP",
        description = "TUN → WARP:1819 --upstream socks5://127.0.0.1:1825",
        tunTargetPort = 1819,
        startXrayFirst = true,
        requiresWarp = true,
        requiresPsiphon = false,
        isWarpFinalEgress = true,
        isPsiphonFinalEgress = false,
        isXrayFinalEgress = false
    ),
    XRAY_TO_PSIPHON(
        label = "Xray → Psiphon",
        description = "TUN → Psiphon:1821 --upstream socks5://127.0.0.1:1825",
        tunTargetPort = 1821,
        startXrayFirst = true,
        requiresWarp = false,
        requiresPsiphon = true,
        isWarpFinalEgress = false,
        isPsiphonFinalEgress = true,
        isXrayFinalEgress = false
    ),
    XRAY_TO_WARP_TO_PSIPHON(
        label = "Xray → WARP → Psiphon",
        description = "TUN → Psiphon:1821 → WARP:1819 --upstream socks5://127.0.0.1:1825",
        tunTargetPort = 1821,
        startXrayFirst = true,
        requiresWarp = true,
        requiresPsiphon = true,
        isWarpFinalEgress = false,
        isPsiphonFinalEgress = true,
        isXrayFinalEgress = false
    ),
    XRAY_TO_PSIPHON_TO_WARP(
        label = "Xray → Psiphon → WARP",
        description = "TUN → WARP:1819 → Psiphon:1821 --upstream socks5://127.0.0.1:1825",
        tunTargetPort = 1819,
        startXrayFirst = true,
        requiresWarp = true,
        requiresPsiphon = true,
        isWarpFinalEgress = true,
        isPsiphonFinalEgress = false,
        isXrayFinalEgress = false
    ),
    WARP_TO_XRAY(
        label = "WARP → Xray",
        description = "TUN → Xray:1825 (detour → WARP socks 127.0.0.1:1819)",
        tunTargetPort = 1825,
        startXrayFirst = false,
        requiresWarp = true,
        requiresPsiphon = false,
        isWarpFinalEgress = false,
        isPsiphonFinalEgress = false,
        isXrayFinalEgress = true
    ),
    PSIPHON_TO_XRAY(
        label = "Psiphon → Xray",
        description = "TUN → Xray:1825 (detour → Psiphon socks 127.0.0.1:1821)",
        tunTargetPort = 1825,
        startXrayFirst = false,
        requiresWarp = false,
        requiresPsiphon = true,
        isWarpFinalEgress = false,
        isPsiphonFinalEgress = false,
        isXrayFinalEgress = true
    )
}

enum class PsiphonProtocol(val cliValue: String, val label: String) {
    AUTO("auto", "Auto (Best Available)"),
    FRONTED_MEEK_CDN_OSSH("FRONTED-MEEK-CDN-OSSH", "Fronted Meek CDN (OSSH)"),
    FRONTED_MEEK_OSSH("FRONTED-MEEK-OSSH", "Fronted Meek (OSSH)"),
    FRONTED_MEEK_CDN_HTTP_OSSH("FRONTED-MEEK-CDN-HTTP-OSSH", "Fronted Meek CDN HTTP (OSSH)"),
    FRONTED_MEEK_HTTP_OSSH("FRONTED-MEEK-HTTP-OSSH", "Fronted Meek HTTP (OSSH)"),
    UNFRONTED_MEEK_HTTPS_OSSH("UNFRONTED-MEEK-HTTPS-OSSH", "Unfronted Meek HTTPS (OSSH)"),
    UNFRONTED_MEEK_OSSH("UNFRONTED-MEEK-OSSH", "Unfronted Meek (OSSH)"),
    UNFRONTED_MEEK_SESSION_TICKET_OSSH("UNFRONTED-MEEK-SESSION-TICKET-OSSH", "Unfronted Meek Session Ticket"),
    OSSH("OSSH", "Direct OSSH"),
    TLS_OSSH("TLS-OSSH", "TLS OSSH"),
    SSH("SSH", "Direct SSH"),
    SHADOWSOCKS_OSSH("SHADOWSOCKS-OSSH", "Shadowsocks OSSH"),
    QUIC_OSSH("QUIC-OSSH", "QUIC OSSH"),
    FRONTED_MEEK_QUIC_OSSH("FRONTED-MEEK-QUIC-OSSH", "Fronted Meek QUIC (OSSH)"),
    FRONTED_MEEK_CDN_QUIC_OSSH("FRONTED-MEEK-CDN-QUIC-OSSH", "Fronted Meek CDN QUIC (OSSH)"),
    CONJURE_OSSH("CONJURE-OSSH", "Conjure OSSH"),
    INPROXY_WEBRTC_OSSH("INPROXY-WEBRTC-OSSH", "Inproxy WebRTC (OSSH)"),
    INPROXY_WEBRTC_TLS_OSSH("INPROXY-WEBRTC-TLS-OSSH", "Inproxy WebRTC (TLS-OSSH)"),
    INPROXY_WEBRTC_QUIC_OSSH("INPROXY-WEBRTC-QUIC-OSSH", "Inproxy WebRTC (QUIC-OSSH)"),
    INPROXY_WEBRTC_FRONTED_MEEK_OSSH("INPROXY-WEBRTC-FRONTED-MEEK-OSSH", "Inproxy WebRTC (Fronted Meek)"),
    INPROXY_WEBRTC_SHADOWSOCKS_OSSH("INPROXY-WEBRTC-SHADOWSOCKS-OSSH", "Inproxy WebRTC (Shadowsocks)")
}

enum class NoizeProfile(val cliValue: String, val label: String) {
    OFF("off", "Off (Best battery)"),
    LIGHT("light", "Light"),
    FIREWALL("firewall", "Firewall (MASQUE default)"),
    BALANCED("balanced", "Balanced (WG/GOOL default)"),
    GFW("gfw", "GFW"),
    AGGRESSIVE("aggressive", "Aggressive (Heavy DPI)")
}

enum class Nat64Mode(val cliValue: String, val label: String) {
    AUTO("auto", "Auto (NL / GB / FI / US)"),
    NL("NL", "Netherlands (NL)"),
    GB("GB", "United Kingdom (GB)"),
    FI("FI", "Finland (FI)"),
    US("US", "United States (US)"),
    OFF("off", "Off (Direct)")
}

enum class HandshakeViaMode(val cliValue: String, val label: String) {
    OFF("", "Direct (Off)"),
    DE("DE", "DE (Psiphon helper)"),
    CUSTOM("custom", "Custom proxy URL")
}

enum class H3OpenerMode(val cliValue: String, val label: String) {
    AUTO("auto", "Auto (STUN + QUIC v2)"),
    STUN("stun", "STUN only"),
    QUIC_V2("quic-v2", "QUIC v2 only"),
    OFF("off", "Off")
}

enum class SplitTunnelMode(val label: String) {
    ALL_APPS("All Apps (Full VPN)"),
    ONLY_SELECTED("Only Selected Apps"),
    BYPASS_SELECTED("Bypass Selected Apps")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class EngineLabPreset(val label: String) {
    ECO("Eco (Battery)"),
    BALANCED("Balanced (Default)"),
    TURBO("Turbo (Media)"),
    CUSTOM("Custom")
}

enum class XrayTuningPreset(val label: String) {
    ECO("Eco (Battery)"),
    BALANCED("Balanced (Default)"),
    TURBO("Turbo (Speed)"),
    CUSTOM("Custom")
}

/**
 * Complete configuration model mapped 1:1 to verified CluvexStudio/Aether v2.5.0 capabilities.
 * Local SOCKS5 endpoint is permanently locked to loopback (127.0.0.1).
 */
data class VpnConfig(
    val profileLevel: ProfileLevel = ProfileLevel.BATTERY_EFFICIENT,
    val protocol: AetherProtocol = AetherProtocol.MASQUE_H3,
    val autoFallbackToH2: Boolean = true,
    val quickReconnect: Boolean = true,
    val scanMode: ScanMode = ScanMode.TURBO,
    val manualPeer: String = "",
    val exitLocation: String = "",
    val exitLocationSecs: Int = 60,
    val ipFamily: IpFamily = IpFamily.IPV4,
    val perfProfile: PerfProfile = PerfProfile.LOW,
    val hevMode: HevMode = HevMode.TCP_UDP,
    val customDns: String = "",
    val routeDirectRules: String = "",
    val routeBlockRules: String = "",
    val noizeProfile: NoizeProfile = NoizeProfile.OFF,
    val tlsFragmentation: Boolean = false,
    val tlsFragmentSize: Int = 64,
    val tlsFragmentDelayMs: Int = 10,
    val masqueSni: String = "",
    val echEnabled: Boolean = false,
    val tlsVerify: Boolean = false,
    val disableQuicV2: Boolean = false,
    val h3OpenerMode: H3OpenerMode = H3OpenerMode.AUTO,
    val nat64Mode: Nat64Mode = Nat64Mode.AUTO,
    val handshakeViaMode: HandshakeViaMode = HandshakeViaMode.OFF,
    val handshakeViaCustom: String = "",
    val wgKeepaliveSecs: Int = 0,
    val upstreamProxy: String = "",
    val zeroTrustTeam: String = "",
    val psiphonMode: PsiphonMode = PsiphonMode.OFF,
    val psiphonRegion: String = "",
    val psiphonProtocol: PsiphonProtocol = PsiphonProtocol.AUTO,
    val socksPort: Int = DEFAULT_SOCKS_PORT,
    val tunMtu: Int = DEFAULT_TUN_MTU,
    val splitTunnelMode: SplitTunnelMode = SplitTunnelMode.ALL_APPS,
    val selectedPackages: Set<String> = emptySet(),
    val proxyBypassApps: Set<String> = emptySet(),
    val bypassIran: Boolean = false,
    val bypassLan: Boolean = true,
    val statsRefreshIntervalMs: Long = 5_000L,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val languageTag: String = "system",
    // Engine & Performance Lab tunables (defaults match Balanced)
    val aetherMaxClients: Int = 512,
    val aetherMasqueH2KeepaliveSecs: Int = 45,
    val aetherTcpKeepaliveSecs: Int = 60,
    val aetherHalfCloseSecs: Int = 30,
    val goMemLimit: String = "48MiB",
    val goMaxProcs: String = "2",
    val goGc: String = "50",
    val taskStackSize: Int = 81920,
    val udpTimeoutMs: Int = 5000,
    val mapDnsEnabled: Boolean = true,
    val xrayPolicyBufferSizeKb: Int = DEFAULT_XRAY_POLICY_BUFFER_SIZE_KB,
    val xrayPolicyConnIdleSec: Int = DEFAULT_XRAY_POLICY_CONN_IDLE_SEC,
    val xrayTcpKeepAliveIntervalSec: Int = DEFAULT_XRAY_TCP_KEEP_ALIVE_INTERVAL_SEC,
    val xrayWsMuxConcurrency: Int = DEFAULT_XRAY_WS_MUX_CONCURRENCY,
    val xrayXmuxMaxConcurrency: Int = DEFAULT_XRAY_XMUX_MAX_CONCURRENCY,
    val hevMaxSessionCount: Int = DEFAULT_HEV_MAX_SESSION_COUNT,
    val hevTcpBufferSizeBytes: Int = DEFAULT_HEV_TCP_BUFFER_SIZE_BYTES,
    // Xray integration (Phase 1 & Phase 2 multi-hop chaining)
    val xrayEnabled: Boolean = false,
    val xrayOnly: Boolean = false,
    val chainMode: ChainMode = ChainMode.XRAY_ONLY,
    // Dedicated Xray Engine & Tuning Lab config (independent of Psiphon Go limits)
    val xrayGoMemLimit: String = "96MiB",
    val xrayGoMaxProcs: String = "Auto",
    val xrayGoGc: String = "100",
    val xrayLogLevel: String = "warn",
    val xraySpeedTestUrl: String = DEFAULT_XRAY_SPEED_TEST_URL,
    // Debug-tunable DpiEvasion numeric parameters (defaults match Go overlay constants)
    val xrayDpiSettleFloorMs: Int = DpiEvasionTuningParams.DEFAULT_SETTLE_FLOOR_MS,
    val xrayDpiSettleRttPct: Int = DpiEvasionTuningParams.DEFAULT_SETTLE_RTT_PCT,
    val xrayDpiBurstRxBytes: Int = DpiEvasionTuningParams.DEFAULT_BURST_RX_BYTES,
    val xrayDpiBurstTxBytes: Int = DpiEvasionTuningParams.DEFAULT_BURST_TX_BYTES,
    val xrayDpiSustainedRxBytes: Int = DpiEvasionTuningParams.DEFAULT_SUSTAINED_RX_BYTES,
    val xrayDpiSustainedTxBytes: Int = DpiEvasionTuningParams.DEFAULT_SUSTAINED_TX_BYTES,
    val xrayDpiPrewarmMaxPerKey: Int = DpiEvasionTuningParams.DEFAULT_PREWARM_MAX_PER_KEY,
    val xrayDpiPrewarmIdleSecs: Int = DpiEvasionTuningParams.DEFAULT_PREWARM_IDLE_SECS,
    val xrayDpiForceStrategy: String = DpiEvasionTuningParams.DEFAULT_FORCE_STRATEGY,
    val xrayDpiShardChunkMin: Int = DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MIN,
    val xrayDpiShardChunkMax: Int = DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MAX,
    val xrayDpiShardDelayMinMs: Int = DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MIN_MS,
    val xrayDpiShardDelayMaxMs: Int = DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MAX_MS,
    val xrayDpiShardBudgetMs: Int = DpiEvasionTuningParams.DEFAULT_SHARD_BUDGET_MS,
    val xrayDpiShardMaxSegments: Int = DpiEvasionTuningParams.DEFAULT_SHARD_MAX_SEGMENTS
) {
    val isXrayOnlyActive: Boolean
        get() = xrayEnabled && chainMode == ChainMode.XRAY_ONLY

    val effectiveTunMtu: Int
        get() = if (isXrayOnlyActive) XRAY_ONLY_TUN_MTU else tunMtu

    /** Caps TUN/HEV MTU on cellular interfaces (e.g. rmnet0) to avoid silent fragmentation/PMTU drops. */
    fun effectiveTunMtuForNetwork(isCellular: Boolean): Int {
        val base = effectiveTunMtu
        return if (isCellular) minOf(base, CELLULAR_TUN_MTU) else base
    }

    val socksBindAddress: String
        get() = "$LOOPBACK_HOST:$socksPort"

    val effectiveSocksPort: Int
        get() = when {
            xrayEnabled -> chainMode.tunTargetPort
            psiphonMode == PsiphonMode.WARP_TO_PSIPHON ||
                psiphonMode == PsiphonMode.PSIPHON_ONLY -> PSIPHON_SOCKS_PORT
            else -> DEFAULT_SOCKS_PORT
        }

    val effectiveSocksBindAddress: String
        get() = "$LOOPBACK_HOST:$effectiveSocksPort"

    val ipv6Enabled: Boolean
        get() = ipFamily == IpFamily.BOTH || ipFamily == IpFamily.IPV6

    val enableUdp: Boolean
        get() = hevMode == HevMode.TCP_UDP

    val useMapDns: Boolean
        get() = mapDnsEnabled && !bypassIran && customDns.isBlank()

    val effectiveMapDnsAddress: String
        get() = if (isXrayOnlyActive) XRAY_MAPDNS_ADDRESS else DNS_IPV4_MAPDNS

    val effectiveMapDnsNetwork: String
        get() = if (isXrayOnlyActive) XRAY_MAPDNS_NETWORK else MAPDNS_NETWORK

    val effectiveMapDnsNetmask: String
        get() = if (isXrayOnlyActive) XRAY_MAPDNS_NETMASK else MAPDNS_NETMASK

    fun detectEngineLabPreset(): EngineLabPreset = when {
        perfProfile == PerfProfile.LOW &&
            goMemLimit == "32MiB" &&
            goMaxProcs == "1" &&
            goGc == "25" &&
            aetherMaxClients == 256 &&
            aetherMasqueH2KeepaliveSecs == 60 &&
            aetherTcpKeepaliveSecs == 90 &&
            aetherHalfCloseSecs == 15 &&
            taskStackSize == 32768 &&
            udpTimeoutMs == 5000 -> EngineLabPreset.ECO

        perfProfile == PerfProfile.LOW &&
            goMemLimit == "48MiB" &&
            goMaxProcs == "2" &&
            goGc == "50" &&
            aetherMaxClients == 512 &&
            aetherMasqueH2KeepaliveSecs == 45 &&
            aetherTcpKeepaliveSecs == 60 &&
            aetherHalfCloseSecs == 30 &&
            taskStackSize == 81920 &&
            udpTimeoutMs == 5000 -> EngineLabPreset.BALANCED

        perfProfile == PerfProfile.MEDIUM &&
            goMemLimit == "64MiB" &&
            goMaxProcs == "4" &&
            goGc == "100" &&
            aetherMaxClients == 1024 &&
            aetherMasqueH2KeepaliveSecs == 30 &&
            aetherTcpKeepaliveSecs == 45 &&
            aetherHalfCloseSecs == 30 &&
            taskStackSize == 81920 &&
            udpTimeoutMs == 5000 -> EngineLabPreset.TURBO

        else -> EngineLabPreset.CUSTOM
    }

    fun applyEngineLabPreset(preset: EngineLabPreset): VpnConfig = when (preset) {
        EngineLabPreset.ECO -> copy(
            perfProfile = PerfProfile.LOW,
            goMemLimit = "32MiB",
            goMaxProcs = "1",
            goGc = "25",
            aetherMaxClients = 256,
            aetherMasqueH2KeepaliveSecs = 60,
            aetherTcpKeepaliveSecs = 90,
            aetherHalfCloseSecs = 15,
            taskStackSize = 32768,
            udpTimeoutMs = 5000,
            xrayPolicyBufferSizeKb = 32,
            xrayPolicyConnIdleSec = 180,
            xrayTcpKeepAliveIntervalSec = 60,
            xrayWsMuxConcurrency = 4,
            xrayXmuxMaxConcurrency = 4,
            hevMaxSessionCount = 256,
            hevTcpBufferSizeBytes = 131072
        )

        EngineLabPreset.BALANCED -> copy(
            perfProfile = PerfProfile.LOW,
            goMemLimit = "48MiB",
            goMaxProcs = "2",
            goGc = "50",
            aetherMaxClients = 512,
            aetherMasqueH2KeepaliveSecs = 45,
            aetherTcpKeepaliveSecs = 60,
            aetherHalfCloseSecs = 30,
            taskStackSize = 81920,
            udpTimeoutMs = 5000,
            xrayPolicyBufferSizeKb = 64,
            xrayPolicyConnIdleSec = 300,
            xrayTcpKeepAliveIntervalSec = 45,
            xrayWsMuxConcurrency = 8,
            xrayXmuxMaxConcurrency = 8,
            hevMaxSessionCount = 384,
            hevTcpBufferSizeBytes = 196608
        )

        EngineLabPreset.TURBO -> copy(
            perfProfile = PerfProfile.MEDIUM,
            goMemLimit = "64MiB",
            goMaxProcs = "4",
            goGc = "100",
            aetherMaxClients = 1024,
            aetherMasqueH2KeepaliveSecs = 30,
            aetherTcpKeepaliveSecs = 45,
            aetherHalfCloseSecs = 30,
            taskStackSize = 81920,
            udpTimeoutMs = 5000,
            xrayPolicyBufferSizeKb = 128,
            xrayPolicyConnIdleSec = 300,
            xrayTcpKeepAliveIntervalSec = 30,
            xrayWsMuxConcurrency = 8,
            xrayXmuxMaxConcurrency = 16,
            hevMaxSessionCount = 512,
            hevTcpBufferSizeBytes = 262144
        )

        EngineLabPreset.CUSTOM -> this
    }

    fun formatEngineLabPresetSummary(preset: EngineLabPreset = detectEngineLabPreset()): String = when (preset) {
        EngineLabPreset.ECO ->
            "Eco: Go 32MiB/1 core/GC 25% • Xray buf 32KB, connIdle 180s, KA 60s • HEV 32KB stack/128KB buf/256 sess • mux WS 4/xmux 4 • Aether 256 clients"
        EngineLabPreset.BALANCED ->
            "Balanced: Go 48MiB/2 cores/GC 50% • Xray buf 64KB, connIdle 300s, KA 45s • HEV 80KB stack/192KB buf/384 sess • mux WS 8/xmux 8 • Aether 512 clients"
        EngineLabPreset.TURBO ->
            "Turbo: Go 64MiB/4 cores/GC 100% • Xray buf 128KB, connIdle 300s, KA 30s • HEV 80KB stack/256KB buf/512 sess • mux WS 8/xmux 16 • Aether 1024 clients"
        EngineLabPreset.CUSTOM ->
            "Custom: Go $goMemLimit/$goMaxProcs/GC $goGc% • Xray buf ${xrayPolicyBufferSizeKb}KB, connIdle ${xrayPolicyConnIdleSec}s, KA ${xrayTcpKeepAliveIntervalSec}s • HEV ${taskStackSize / 1024}KB/${hevTcpBufferSizeBytes / 1024}KB/$hevMaxSessionCount • mux WS $xrayWsMuxConcurrency/xmux $xrayXmuxMaxConcurrency"
    }

    fun resetEngineLabDefaults(): VpnConfig = applyEngineLabPreset(EngineLabPreset.BALANCED).copy(
        tunMtu = DEFAULT_TUN_MTU,
        mapDnsEnabled = true
    )

    fun detectXrayTuningPreset(): XrayTuningPreset {
        return when {
            xrayGoMemLimit == "48MiB" &&
                xrayGoMaxProcs == "2" &&
                xrayGoGc == "50" &&
                xrayLogLevel == "error" -> XrayTuningPreset.ECO

            xrayGoMemLimit == "96MiB" &&
                xrayGoMaxProcs == "Auto" &&
                xrayGoGc == "100" &&
                xrayLogLevel == "warn" -> XrayTuningPreset.BALANCED

            xrayGoMemLimit == "Auto" &&
                xrayGoMaxProcs == "Auto" &&
                xrayGoGc == "100" &&
                xrayLogLevel == "warn" -> XrayTuningPreset.TURBO

            else -> XrayTuningPreset.CUSTOM
        }
    }

    fun applyXrayTuningPreset(preset: XrayTuningPreset): VpnConfig = when (preset) {
        XrayTuningPreset.ECO -> copy(
            xrayGoMemLimit = "48MiB",
            xrayGoMaxProcs = "2",
            xrayGoGc = "50",
            xrayLogLevel = "error"
        )

        XrayTuningPreset.BALANCED -> copy(
            xrayGoMemLimit = "96MiB",
            xrayGoMaxProcs = "Auto",
            xrayGoGc = "100",
            xrayLogLevel = "warn"
        )

        XrayTuningPreset.TURBO -> copy(
            xrayGoMemLimit = "Auto",
            xrayGoMaxProcs = "Auto",
            xrayGoGc = "100",
            xrayLogLevel = "warn"
        )

        XrayTuningPreset.CUSTOM -> this
    }

    fun resetXrayTuningDefaults(): VpnConfig =
        applyXrayTuningPreset(XrayTuningPreset.BALANCED).copy(
            xraySpeedTestUrl = DEFAULT_XRAY_SPEED_TEST_URL,
            xrayDpiSettleFloorMs = DpiEvasionTuningParams.DEFAULT_SETTLE_FLOOR_MS,
            xrayDpiSettleRttPct = DpiEvasionTuningParams.DEFAULT_SETTLE_RTT_PCT,
            xrayDpiBurstRxBytes = DpiEvasionTuningParams.DEFAULT_BURST_RX_BYTES,
            xrayDpiBurstTxBytes = DpiEvasionTuningParams.DEFAULT_BURST_TX_BYTES,
            xrayDpiSustainedRxBytes = DpiEvasionTuningParams.DEFAULT_SUSTAINED_RX_BYTES,
            xrayDpiSustainedTxBytes = DpiEvasionTuningParams.DEFAULT_SUSTAINED_TX_BYTES,
            xrayDpiPrewarmMaxPerKey = DpiEvasionTuningParams.DEFAULT_PREWARM_MAX_PER_KEY,
            xrayDpiPrewarmIdleSecs = DpiEvasionTuningParams.DEFAULT_PREWARM_IDLE_SECS,
            xrayDpiForceStrategy = DpiEvasionTuningParams.DEFAULT_FORCE_STRATEGY,
            xrayDpiShardChunkMin = DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MIN,
            xrayDpiShardChunkMax = DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MAX,
            xrayDpiShardDelayMinMs = DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MIN_MS,
            xrayDpiShardDelayMaxMs = DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MAX_MS,
            xrayDpiShardBudgetMs = DpiEvasionTuningParams.DEFAULT_SHARD_BUDGET_MS,
            xrayDpiShardMaxSegments = DpiEvasionTuningParams.DEFAULT_SHARD_MAX_SEGMENTS
        )

    fun dpiEvasionTuningParams(): DpiEvasionTuningParams = DpiEvasionTuningParams(
        settleFloorMs = xrayDpiSettleFloorMs,
        settleRttPct = xrayDpiSettleRttPct,
        burstRxBytes = xrayDpiBurstRxBytes,
        burstTxBytes = xrayDpiBurstTxBytes,
        sustainedRxBytes = xrayDpiSustainedRxBytes,
        sustainedTxBytes = xrayDpiSustainedTxBytes,
        prewarmMaxPerKey = xrayDpiPrewarmMaxPerKey,
        prewarmIdleSecs = xrayDpiPrewarmIdleSecs,
        forceStrategy = xrayDpiForceStrategy,
        shardChunkMin = xrayDpiShardChunkMin,
        shardChunkMax = xrayDpiShardChunkMax,
        shardDelayMinMs = xrayDpiShardDelayMinMs,
        shardDelayMaxMs = xrayDpiShardDelayMaxMs,
        shardBudgetMs = xrayDpiShardBudgetMs,
        shardMaxSegments = xrayDpiShardMaxSegments
    ).clamped()

    fun withDpiEvasionTuning(params: DpiEvasionTuningParams): VpnConfig {
        val c = params.clamped()
        return copy(
            xrayDpiSettleFloorMs = c.settleFloorMs,
            xrayDpiSettleRttPct = c.settleRttPct,
            xrayDpiBurstRxBytes = c.burstRxBytes,
            xrayDpiBurstTxBytes = c.burstTxBytes,
            xrayDpiSustainedRxBytes = c.sustainedRxBytes,
            xrayDpiSustainedTxBytes = c.sustainedTxBytes,
            xrayDpiPrewarmMaxPerKey = c.prewarmMaxPerKey,
            xrayDpiPrewarmIdleSecs = c.prewarmIdleSecs,
            xrayDpiForceStrategy = c.forceStrategy,
            xrayDpiShardChunkMin = c.shardChunkMin,
            xrayDpiShardChunkMax = c.shardChunkMax,
            xrayDpiShardDelayMinMs = c.shardDelayMinMs,
            xrayDpiShardDelayMaxMs = c.shardDelayMaxMs,
            xrayDpiShardBudgetMs = c.shardBudgetMs,
            xrayDpiShardMaxSegments = c.shardMaxSegments
        )
    }

    fun effectiveXraySpeedTestUrl(): String =
        xraySpeedTestUrl.trim().ifBlank { DEFAULT_XRAY_SPEED_TEST_URL }

    val hasExitLocationPolicy: Boolean
        get() = exitLocation.isNotBlank() &&
            !exitLocation.equals("any", ignoreCase = true) &&
            !exitLocation.equals("off", ignoreCase = true)

    fun effectiveHandshakeVia(): String = when (handshakeViaMode) {
        HandshakeViaMode.OFF -> ""
        HandshakeViaMode.DE -> "DE"
        HandshakeViaMode.CUSTOM -> handshakeViaCustom.trim()
    }

    fun requiresPsiphonBinary(overrideProtocol: AetherProtocol? = null): Boolean {
        if (psiphonMode != PsiphonMode.OFF) return true
        val effectiveProto = overrideProtocol ?: protocol
        return handshakeViaMode == HandshakeViaMode.DE &&
            isHandshakeViaSupported(effectiveProto, ipFamily)
    }

    fun applyPreset(level: ProfileLevel): VpnConfig = when (level) {
        ProfileLevel.BATTERY_EFFICIENT -> copy(
            profileLevel = level,
            protocol = AetherProtocol.MASQUE_H3,
            autoFallbackToH2 = true,
            quickReconnect = true,
            scanMode = ScanMode.TURBO,
            ipFamily = IpFamily.IPV4,
            perfProfile = PerfProfile.LOW,
            hevMode = HevMode.TCP_ONLY,
            noizeProfile = NoizeProfile.OFF,
            tlsFragmentation = false,
            echEnabled = false,
            statsRefreshIntervalMs = 5_000L
        )

        ProfileLevel.BALANCED -> copy(
            profileLevel = level,
            protocol = AetherProtocol.MASQUE_H3,
            autoFallbackToH2 = true,
            quickReconnect = true,
            scanMode = ScanMode.BALANCED,
            ipFamily = IpFamily.IPV4,
            perfProfile = PerfProfile.LOW,
            hevMode = HevMode.TCP_UDP,
            noizeProfile = NoizeProfile.OFF,
            tlsFragmentation = false,
            echEnabled = false,
            statsRefreshIntervalMs = 3_000L
        )

        ProfileLevel.ADVANCED -> copy(
            profileLevel = level,
            perfProfile = PerfProfile.MEDIUM,
            hevMode = HevMode.TCP_UDP,
            statsRefreshIntervalMs = 3_000L
        )
    }

    /**
     * Exports non-confidential configuration to JSON for backup/restore.
     * Deliberately excludes upstream proxy credentials and never touches private WARP keys.
     */
    fun toSafeBackupJson(): String {
        val safeUpstream = if (upstreamProxy.contains("@")) "" else upstreamProxy.trim()
        return JSONObject().apply {
            put("schemaVersion", 1)
            put("profileLevel", profileLevel.name)
            put("protocol", protocol.name)
            put("autoFallbackToH2", autoFallbackToH2)
            put("quickReconnect", quickReconnect)
            put("scanMode", scanMode.name)
            put("manualPeer", manualPeer)
            put("exitLocation", exitLocation.trim())
            put("exitLocationSecs", exitLocationSecs)
            put("ipFamily", ipFamily.name)
            put("perfProfile", perfProfile.name)
            put("hevMode", hevMode.name)
            put("customDns", customDns)
            put("routeDirectRules", routeDirectRules)
            put("routeBlockRules", routeBlockRules)
            put("noizeProfile", noizeProfile.name)
            put("tlsFragmentation", tlsFragmentation)
            put("tlsFragmentSize", tlsFragmentSize)
            put("tlsFragmentDelayMs", tlsFragmentDelayMs)
            put("masqueSni", masqueSni)
            put("echEnabled", echEnabled)
            put("tlsVerify", tlsVerify)
            put("disableQuicV2", disableQuicV2)
            put("h3OpenerMode", h3OpenerMode.name)
            put("nat64Mode", nat64Mode.name)
            put("handshakeViaMode", handshakeViaMode.name)
            put("handshakeViaCustom", handshakeViaCustom.trim())
            put("wgKeepaliveSecs", wgKeepaliveSecs)
            put("upstreamProxy", safeUpstream)
            put("zeroTrustTeam", zeroTrustTeam)
            put("psiphonMode", psiphonMode.name)
            put("psiphonRegion", psiphonRegion.trim())
            put("psiphonProtocol", psiphonProtocol.name)
            put("splitTunnelMode", splitTunnelMode.name)
            put("selectedPackages", JSONArray(selectedPackages.sorted()))
            put("proxyBypassApps", JSONArray(proxyBypassApps.sorted()))
            put("bypassIran", bypassIran)
            put("bypassLan", bypassLan)
            put("statsRefreshIntervalMs", statsRefreshIntervalMs)
            put("themeMode", themeMode.name)
            put("languageTag", languageTag)
            put("tunMtu", tunMtu)
            put("aetherMaxClients", aetherMaxClients)
            put("aetherMasqueH2KeepaliveSecs", aetherMasqueH2KeepaliveSecs)
            put("aetherTcpKeepaliveSecs", aetherTcpKeepaliveSecs)
            put("aetherHalfCloseSecs", aetherHalfCloseSecs)
            put("goMemLimit", goMemLimit)
            put("goMaxProcs", goMaxProcs)
            put("goGc", goGc)
            put("taskStackSize", taskStackSize)
            put("udpTimeoutMs", udpTimeoutMs)
            put("mapDnsEnabled", mapDnsEnabled)
            put("xrayEnabled", xrayEnabled)
            put("xrayOnly", chainMode == ChainMode.XRAY_ONLY)
            put("chainMode", chainMode.name)
            put("xrayGoMemLimit", xrayGoMemLimit)
            put("xrayGoMaxProcs", xrayGoMaxProcs)
            put("xrayGoGc", xrayGoGc)
            put("xrayLogLevel", xrayLogLevel)
            put("xraySpeedTestUrl", effectiveXraySpeedTestUrl())
            put("xrayDpiSettleFloorMs", xrayDpiSettleFloorMs)
            put("xrayDpiSettleRttPct", xrayDpiSettleRttPct)
            put("xrayDpiBurstRxBytes", xrayDpiBurstRxBytes)
            put("xrayDpiBurstTxBytes", xrayDpiBurstTxBytes)
            put("xrayDpiSustainedRxBytes", xrayDpiSustainedRxBytes)
            put("xrayDpiSustainedTxBytes", xrayDpiSustainedTxBytes)
            put("xrayDpiPrewarmMaxPerKey", xrayDpiPrewarmMaxPerKey)
            put("xrayDpiPrewarmIdleSecs", xrayDpiPrewarmIdleSecs)
            put("xrayDpiForceStrategy", DpiEvasionTuningParams.normalizeForceStrategy(xrayDpiForceStrategy))
            put("xrayDpiShardChunkMin", xrayDpiShardChunkMin)
            put("xrayDpiShardChunkMax", xrayDpiShardChunkMax)
            put("xrayDpiShardDelayMinMs", xrayDpiShardDelayMinMs)
            put("xrayDpiShardDelayMaxMs", xrayDpiShardDelayMaxMs)
            put("xrayDpiShardBudgetMs", xrayDpiShardBudgetMs)
            put("xrayDpiShardMaxSegments", xrayDpiShardMaxSegments)
        }.toString(2)
    }

    companion object {
        const val LOOPBACK_HOST = "127.0.0.1"

        fun isHandshakeViaSupported(protocol: AetherProtocol, ipFamily: IpFamily): Boolean {
            if (ipFamily == IpFamily.IPV6) return false
            return protocol == AetherProtocol.MASQUE_H3 ||
                protocol == AetherProtocol.GOOL ||
                protocol == AetherProtocol.MIM
        }

        val LOOPBACK_INET4: InetAddress by lazy {
            try {
                InetAddress.getByAddress(LOOPBACK_HOST, byteArrayOf(127, 0, 0, 1))
            } catch (_: Exception) {
                InetAddress.getLoopbackAddress()
            }
        }

        fun loopbackSocketAddress(port: Int): InetSocketAddress {
            return InetSocketAddress(LOOPBACK_INET4, port)
        }

        const val DEFAULT_SOCKS_PORT = 1819
        const val PSIPHON_SOCKS_PORT = 1821
        const val XRAY_SOCKS_PORT = 1825
        const val DEFAULT_TUN_MTU = 1280
        const val CELLULAR_TUN_MTU = 1400
        const val DEFAULT_XRAY_POLICY_BUFFER_SIZE_KB = 64
        const val DEFAULT_XRAY_POLICY_CONN_IDLE_SEC = 300
        const val DEFAULT_XRAY_TCP_KEEP_ALIVE_INTERVAL_SEC = 45
        const val DEFAULT_XRAY_WS_MUX_CONCURRENCY = 8
        const val DEFAULT_XRAY_XMUX_MAX_CONCURRENCY = 8
        const val DEFAULT_HEV_MAX_SESSION_COUNT = 384
        const val DEFAULT_HEV_TCP_BUFFER_SIZE_BYTES = 196608
        const val XRAY_ONLY_TUN_MTU = 1500
        const val TUN_IPV4_ADDRESS = "172.19.0.1"
        const val TUN_IPV4_PREFIX = 30
        const val TUN_IPV6_ADDRESS = "fd00:ae7::1"
        const val TUN_IPV6_PREFIX = 126
        const val DNS_IPV4_MAPDNS = "172.19.0.2"
        const val MAPDNS_NETWORK = "240.0.0.0"
        const val MAPDNS_NETMASK = "240.0.0.0"
        const val XRAY_MAPDNS_ADDRESS = "198.18.0.2"
        const val XRAY_MAPDNS_NETWORK = "198.18.0.0"
        const val XRAY_MAPDNS_NETMASK = "255.254.0.0"
        const val SPEED_TEST_URL_500KB = "https://speed.cloudflare.com/__down?bytes=512000"
        const val DEFAULT_XRAY_SPEED_TEST_URL = "https://speed.cloudflare.com/__down?bytes=1048576"
        const val SPEED_TEST_URL_5MB = "https://speed.cloudflare.com/__down?bytes=5242880"

        val SPEED_TEST_URL_PRESETS: List<Pair<String, String>> = listOf(
            "500 KB" to SPEED_TEST_URL_500KB,
            "1 MB (Default)" to DEFAULT_XRAY_SPEED_TEST_URL,
            "5 MB" to SPEED_TEST_URL_5MB
        )
        const val DNS_IPV4_PRIMARY = "1.1.1.1"
        const val DNS_IPV4_SECONDARY = "1.0.0.1"
        const val DNS_IPV6_PRIMARY = "2606:4700:4700::1111"

        /**
         * Valid Psiphon country codes supported by Aether core (ISO 3166-1 alpha-2).
         * Empty code represents Auto (Best Available).
         */
        val PSIPHON_REGIONS = listOf(
            "" to "Auto (Best Available)",
            "AT" to "Austria (AT)",
            "AU" to "Australia (AU)",
            "BE" to "Belgium (BE)",
            "BG" to "Bulgaria (BG)",
            "CA" to "Canada (CA)",
            "CH" to "Switzerland (CH)",
            "CZ" to "Czech Republic (CZ)",
            "DE" to "Germany (DE)",
            "DK" to "Denmark (DK)",
            "ES" to "Spain (ES)",
            "FI" to "Finland (FI)",
            "FR" to "France (FR)",
            "GB" to "United Kingdom (GB)",
            "HU" to "Hungary (HU)",
            "IE" to "Ireland (IE)",
            "IN" to "India (IN)",
            "IT" to "Italy (IT)",
            "JP" to "Japan (JP)",
            "NL" to "Netherlands (NL)",
            "NO" to "Norway (NO)",
            "PL" to "Poland (PL)",
            "RO" to "Romania (RO)",
            "SE" to "Sweden (SE)",
            "SG" to "Singapore (SG)",
            "SK" to "Slovakia (SK)",
            "US" to "United States (US)"
        )

        private const val PREFS_NAME = "aether_vpn_config"

        fun fromBackupJson(rawJson: String): Result<VpnConfig> = runCatching {
            val o = JSONObject(rawJson)
            LegacyXrayMigration.normalizeBackupJson(o)
            val pkgs = mutableSetOf<String>()
            val arr = o.optJSONArray("selectedPackages")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let(pkgs::add)
                }
            }
            val proxyBypass = mutableSetOf<String>()
            val proxyBypassArr = o.optJSONArray("proxyBypassApps")
            if (proxyBypassArr != null) {
                for (i in 0 until proxyBypassArr.length()) {
                    proxyBypassArr.optString(i).takeIf { it.isNotBlank() }?.let(proxyBypass::add)
                }
            }
            VpnConfig(
                profileLevel = enumOrDefault(o.optString("profileLevel"), ProfileLevel.BATTERY_EFFICIENT),
                protocol = enumOrDefault(o.optString("protocol"), AetherProtocol.MASQUE_H3),
                autoFallbackToH2 = o.optBoolean("autoFallbackToH2", true),
                quickReconnect = o.optBoolean("quickReconnect", true),
                scanMode = enumOrDefault(o.optString("scanMode"), ScanMode.TURBO),
                manualPeer = o.optString("manualPeer", "").trim(),
                exitLocation = o.optString("exitLocation", "").trim(),
                exitLocationSecs = o.optInt("exitLocationSecs", 60).coerceIn(10, 600),
                ipFamily = enumOrDefault(o.optString("ipFamily"), IpFamily.IPV4),
                perfProfile = enumOrDefault(o.optString("perfProfile"), PerfProfile.LOW),
                hevMode = enumOrDefault(o.optString("hevMode"), HevMode.TCP_UDP),
                customDns = o.optString("customDns", "").trim(),
                routeDirectRules = o.optString("routeDirectRules", "").trim(),
                routeBlockRules = o.optString("routeBlockRules", "").trim(),
                noizeProfile = enumOrDefault(o.optString("noizeProfile"), NoizeProfile.OFF),
                tlsFragmentation = o.optBoolean("tlsFragmentation", false),
                tlsFragmentSize = o.optInt("tlsFragmentSize", 64).coerceIn(16, 1024),
                tlsFragmentDelayMs = o.optInt("tlsFragmentDelayMs", 10).coerceIn(0, 200),
                masqueSni = o.optString("masqueSni", "").trim(),
                echEnabled = o.optBoolean("echEnabled", false),
                tlsVerify = o.optBoolean("tlsVerify", false),
                disableQuicV2 = o.optBoolean("disableQuicV2", false),
                h3OpenerMode = enumOrDefault(o.optString("h3OpenerMode"), H3OpenerMode.AUTO),
                nat64Mode = enumOrDefault(o.optString("nat64Mode"), Nat64Mode.AUTO),
                handshakeViaMode = enumOrDefault(o.optString("handshakeViaMode"), HandshakeViaMode.OFF),
                handshakeViaCustom = o.optString("handshakeViaCustom", "").trim(),
                wgKeepaliveSecs = o.optInt("wgKeepaliveSecs", 0).coerceIn(0, 300),
                upstreamProxy = o.optString("upstreamProxy", "").trim(),
                zeroTrustTeam = o.optString("zeroTrustTeam", "").trim(),
                psiphonMode = enumOrDefault(o.optString("psiphonMode"), PsiphonMode.OFF),
                psiphonRegion = o.optString("psiphonRegion", "").trim(),
                psiphonProtocol = enumOrDefault(o.optString("psiphonProtocol"), PsiphonProtocol.AUTO),
                splitTunnelMode = parseSplitTunnelMode(o.optString("splitTunnelMode")),
                selectedPackages = pkgs,
                proxyBypassApps = proxyBypass,
                bypassIran = o.optBoolean("bypassIran", false),
                bypassLan = o.optBoolean("bypassLan", true),
                statsRefreshIntervalMs = o.optLong("statsRefreshIntervalMs", 5_000L).coerceIn(2_000L, 15_000L),
                themeMode = enumOrDefault(o.optString("themeMode"), AppThemeMode.DARK),
                languageTag = o.optString("languageTag", "system"),
                tunMtu = o.optInt("tunMtu", DEFAULT_TUN_MTU).coerceIn(1280, 1500),
                aetherMaxClients = o.optInt("aetherMaxClients", 512).coerceIn(64, 4096),
                aetherMasqueH2KeepaliveSecs = o.optInt("aetherMasqueH2KeepaliveSecs", 45).coerceIn(10, 300),
                aetherTcpKeepaliveSecs = o.optInt("aetherTcpKeepaliveSecs", 60).coerceIn(10, 300),
                aetherHalfCloseSecs = o.optInt("aetherHalfCloseSecs", 30).coerceIn(5, 300),
                goMemLimit = o.optString("goMemLimit", "48MiB").ifBlank { "48MiB" },
                goMaxProcs = o.optString("goMaxProcs", "2").ifBlank { "2" },
                goGc = o.optString("goGc", "50").ifBlank { "50" },
                taskStackSize = o.optInt("taskStackSize", 81920).coerceIn(8192, 131072),
                udpTimeoutMs = o.optInt("udpTimeoutMs", 5000).coerceIn(1000, 120_000),
                mapDnsEnabled = o.optBoolean("mapDnsEnabled", true),
                xrayEnabled = o.optBoolean("xrayEnabled", false),
                xrayOnly = o.optBoolean("xrayOnly", false),
                chainMode = enumOrDefault(o.optString("chainMode"), ChainMode.XRAY_ONLY),
                xrayGoMemLimit = o.optString("xrayGoMemLimit", "96MiB").ifBlank { "96MiB" },
                xrayGoMaxProcs = o.optString("xrayGoMaxProcs", "Auto").ifBlank { "Auto" },
                xrayGoGc = o.optString("xrayGoGc", "100").ifBlank { "100" },
                xrayLogLevel = o.optString("xrayLogLevel", "warn").ifBlank { "warn" },
                xraySpeedTestUrl = o.optString("xraySpeedTestUrl", DEFAULT_XRAY_SPEED_TEST_URL)
                    .trim()
                    .ifBlank { DEFAULT_XRAY_SPEED_TEST_URL },
                xrayDpiSettleFloorMs = o.optInt("xrayDpiSettleFloorMs", DpiEvasionTuningParams.DEFAULT_SETTLE_FLOOR_MS)
                    .coerceIn(DpiEvasionTuningParams.SETTLE_FLOOR_MS_RANGE),
                xrayDpiSettleRttPct = o.optInt("xrayDpiSettleRttPct", DpiEvasionTuningParams.DEFAULT_SETTLE_RTT_PCT)
                    .coerceIn(DpiEvasionTuningParams.SETTLE_RTT_PCT_RANGE),
                xrayDpiBurstRxBytes = o.optInt("xrayDpiBurstRxBytes", DpiEvasionTuningParams.DEFAULT_BURST_RX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.BURST_RX_RANGE),
                xrayDpiBurstTxBytes = o.optInt("xrayDpiBurstTxBytes", DpiEvasionTuningParams.DEFAULT_BURST_TX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.BURST_TX_RANGE),
                xrayDpiSustainedRxBytes = o.optInt("xrayDpiSustainedRxBytes", DpiEvasionTuningParams.DEFAULT_SUSTAINED_RX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.SUSTAINED_RX_RANGE),
                xrayDpiSustainedTxBytes = o.optInt("xrayDpiSustainedTxBytes", DpiEvasionTuningParams.DEFAULT_SUSTAINED_TX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.SUSTAINED_TX_RANGE),
                xrayDpiPrewarmMaxPerKey = o.optInt("xrayDpiPrewarmMaxPerKey", DpiEvasionTuningParams.DEFAULT_PREWARM_MAX_PER_KEY)
                    .coerceIn(DpiEvasionTuningParams.PREWARM_MAX_RANGE),
                xrayDpiPrewarmIdleSecs = o.optInt("xrayDpiPrewarmIdleSecs", DpiEvasionTuningParams.DEFAULT_PREWARM_IDLE_SECS)
                    .coerceIn(DpiEvasionTuningParams.PREWARM_IDLE_SECS_RANGE),
                xrayDpiForceStrategy = DpiEvasionTuningParams.normalizeForceStrategy(
                    o.optString("xrayDpiForceStrategy", DpiEvasionTuningParams.DEFAULT_FORCE_STRATEGY)
                ),
                xrayDpiShardChunkMin = o.optInt("xrayDpiShardChunkMin", DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MIN)
                    .coerceIn(DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE),
                xrayDpiShardChunkMax = o.optInt("xrayDpiShardChunkMax", DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MAX)
                    .coerceIn(DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE.first..DpiEvasionTuningParams.SHARD_CHUNK_MAX_HI),
                xrayDpiShardDelayMinMs = o.optInt("xrayDpiShardDelayMinMs", DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MIN_MS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE),
                xrayDpiShardDelayMaxMs = o.optInt("xrayDpiShardDelayMaxMs", DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MAX_MS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE.first..DpiEvasionTuningParams.SHARD_DELAY_MAX_HI_MS),
                xrayDpiShardBudgetMs = o.optInt("xrayDpiShardBudgetMs", DpiEvasionTuningParams.DEFAULT_SHARD_BUDGET_MS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_BUDGET_MS_RANGE),
                xrayDpiShardMaxSegments = o.optInt("xrayDpiShardMaxSegments", DpiEvasionTuningParams.DEFAULT_SHARD_MAX_SEGMENTS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_MAX_SEGMENTS_RANGE)
            )
        }

        fun load(context: Context): VpnConfig {
            val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            LegacyXrayMigration.migratePrefsIfNeeded(p)
            return VpnConfig(
                profileLevel = enumOrDefault(p.getString("profile_level", null), ProfileLevel.BATTERY_EFFICIENT),
                protocol = enumOrDefault(p.getString("protocol", null), AetherProtocol.MASQUE_H3),
                autoFallbackToH2 = p.getBoolean("auto_fallback_h2", true),
                quickReconnect = p.getBoolean("quick_reconnect", true),
                scanMode = enumOrDefault(p.getString("scan_mode", null), ScanMode.TURBO),
                manualPeer = p.getString("manual_peer", "").orEmpty(),
                exitLocation = p.getString("exit_location", "").orEmpty(),
                exitLocationSecs = p.getInt("exit_location_secs", 60),
                ipFamily = enumOrDefault(p.getString("ip_family", null), IpFamily.IPV4),
                perfProfile = enumOrDefault(p.getString("perf_profile", null), PerfProfile.LOW),
                hevMode = enumOrDefault(p.getString("hev_mode", null), HevMode.TCP_UDP),
                customDns = p.getString("custom_dns", "").orEmpty(),
                routeDirectRules = p.getString("route_direct", "").orEmpty(),
                routeBlockRules = p.getString("route_block", "").orEmpty(),
                noizeProfile = enumOrDefault(p.getString("noize_profile", null), NoizeProfile.OFF),
                tlsFragmentation = p.getBoolean("tls_fragmentation", false),
                tlsFragmentSize = p.getInt("tls_fragment_size", 64),
                tlsFragmentDelayMs = p.getInt("tls_fragment_delay", 10),
                masqueSni = p.getString("masque_sni", "").orEmpty(),
                echEnabled = p.getBoolean("ech_enabled", false),
                tlsVerify = p.getBoolean("tls_verify", false),
                disableQuicV2 = p.getBoolean("disable_quic_v2", false),
                h3OpenerMode = enumOrDefault(p.getString("h3_opener_mode", null), H3OpenerMode.AUTO),
                nat64Mode = enumOrDefault(p.getString("nat64_mode", null), Nat64Mode.AUTO),
                handshakeViaMode = enumOrDefault(p.getString("handshake_via_mode", null), HandshakeViaMode.OFF),
                handshakeViaCustom = p.getString("handshake_via_custom", "").orEmpty().trim(),
                wgKeepaliveSecs = p.getInt("wg_keepalive", 0),
                upstreamProxy = p.getString("upstream_proxy", "").orEmpty(),
                zeroTrustTeam = p.getString("zerotrust_team", "").orEmpty(),
                psiphonMode = enumOrDefault(p.getString("psiphon_mode", null), PsiphonMode.OFF),
                psiphonRegion = p.getString("psiphon_region", "").orEmpty(),
                psiphonProtocol = enumOrDefault(p.getString("psiphon_protocol", null), PsiphonProtocol.AUTO),
                splitTunnelMode = parseSplitTunnelMode(p.getString("split_mode", null)),
                selectedPackages = p.getStringSet("selected_packages", emptySet())?.toSet() ?: emptySet(),
                proxyBypassApps = p.getStringSet("proxy_bypass_apps", emptySet())?.toSet() ?: emptySet(),
                bypassIran = p.getBoolean("bypass_iran", false),
                bypassLan = p.getBoolean("bypass_lan", true),
                statsRefreshIntervalMs = p.getLong("stats_refresh_ms", 5_000L),
                themeMode = enumOrDefault(p.getString("theme_mode", null), AppThemeMode.DARK),
                languageTag = p.getString("language_tag", "system").orEmpty(),
                tunMtu = p.getInt("tun_mtu", DEFAULT_TUN_MTU).coerceIn(1280, 1500),
                aetherMaxClients = p.getInt("aether_max_clients", 512),
                aetherMasqueH2KeepaliveSecs = p.getInt("aether_masque_h2_keepalive_secs", 45),
                aetherTcpKeepaliveSecs = p.getInt("aether_tcp_keepalive_secs", 60),
                aetherHalfCloseSecs = p.getInt("aether_half_close_secs", 30),
                goMemLimit = p.getString("go_mem_limit", "48MiB").orEmpty().ifBlank { "48MiB" },
                goMaxProcs = p.getString("go_max_procs", "2").orEmpty().ifBlank { "2" },
                goGc = p.getString("go_gc", "50").orEmpty().ifBlank { "50" },
                taskStackSize = p.getInt("task_stack_size", 81920),
                udpTimeoutMs = p.getInt("udp_timeout_ms", 5000),
                mapDnsEnabled = p.getBoolean("map_dns_enabled", true),
                xrayPolicyBufferSizeKb = p.getInt("xray_policy_buffer_size_kb", DEFAULT_XRAY_POLICY_BUFFER_SIZE_KB)
                    .coerceIn(16, 512),
                xrayPolicyConnIdleSec = p.getInt("xray_policy_conn_idle_sec", DEFAULT_XRAY_POLICY_CONN_IDLE_SEC)
                    .coerceIn(30, 1800),
                xrayTcpKeepAliveIntervalSec = p.getInt("xray_tcp_keep_alive_interval_sec", DEFAULT_XRAY_TCP_KEEP_ALIVE_INTERVAL_SEC)
                    .coerceIn(0, 300),
                xrayWsMuxConcurrency = p.getInt("xray_ws_mux_concurrency", DEFAULT_XRAY_WS_MUX_CONCURRENCY)
                    .coerceIn(1, 64),
                xrayXmuxMaxConcurrency = p.getInt("xray_xmux_max_concurrency", DEFAULT_XRAY_XMUX_MAX_CONCURRENCY)
                    .coerceIn(1, 64),
                hevMaxSessionCount = p.getInt("hev_max_session_count", DEFAULT_HEV_MAX_SESSION_COUNT)
                    .coerceIn(64, 2048),
                hevTcpBufferSizeBytes = p.getInt("hev_tcp_buffer_size_bytes", DEFAULT_HEV_TCP_BUFFER_SIZE_BYTES)
                    .coerceIn(65536, 1048576),
                xrayEnabled = p.getBoolean("xray_enabled", false),
                xrayOnly = p.getBoolean("xray_only", false),
                chainMode = enumOrDefault(p.getString("chain_mode", null), ChainMode.XRAY_ONLY),
                xrayGoMemLimit = p.getString("xray_go_mem_limit", "96MiB").orEmpty().ifBlank { "96MiB" },
                xrayGoMaxProcs = p.getString("xray_go_max_procs", "Auto").orEmpty().ifBlank { "Auto" },
                xrayGoGc = p.getString("xray_go_gc", "100").orEmpty().ifBlank { "100" },
                xrayLogLevel = p.getString("xray_log_level", "warn").orEmpty().ifBlank { "warn" },
                xraySpeedTestUrl = p.getString("xray_speed_test_url", DEFAULT_XRAY_SPEED_TEST_URL)
                    .orEmpty()
                    .trim()
                    .ifBlank { DEFAULT_XRAY_SPEED_TEST_URL },
                xrayDpiSettleFloorMs = p.getInt("xray_dpi_settle_floor_ms", DpiEvasionTuningParams.DEFAULT_SETTLE_FLOOR_MS)
                    .coerceIn(DpiEvasionTuningParams.SETTLE_FLOOR_MS_RANGE),
                xrayDpiSettleRttPct = p.getInt("xray_dpi_settle_rtt_pct", DpiEvasionTuningParams.DEFAULT_SETTLE_RTT_PCT)
                    .coerceIn(DpiEvasionTuningParams.SETTLE_RTT_PCT_RANGE),
                xrayDpiBurstRxBytes = p.getInt("xray_dpi_burst_rx_bytes", DpiEvasionTuningParams.DEFAULT_BURST_RX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.BURST_RX_RANGE),
                xrayDpiBurstTxBytes = p.getInt("xray_dpi_burst_tx_bytes", DpiEvasionTuningParams.DEFAULT_BURST_TX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.BURST_TX_RANGE),
                xrayDpiSustainedRxBytes = p.getInt("xray_dpi_sustained_rx_bytes", DpiEvasionTuningParams.DEFAULT_SUSTAINED_RX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.SUSTAINED_RX_RANGE),
                xrayDpiSustainedTxBytes = p.getInt("xray_dpi_sustained_tx_bytes", DpiEvasionTuningParams.DEFAULT_SUSTAINED_TX_BYTES)
                    .coerceIn(DpiEvasionTuningParams.SUSTAINED_TX_RANGE),
                xrayDpiPrewarmMaxPerKey = p.getInt("xray_dpi_prewarm_max_per_key", DpiEvasionTuningParams.DEFAULT_PREWARM_MAX_PER_KEY)
                    .coerceIn(DpiEvasionTuningParams.PREWARM_MAX_RANGE),
                xrayDpiPrewarmIdleSecs = p.getInt("xray_dpi_prewarm_idle_secs", DpiEvasionTuningParams.DEFAULT_PREWARM_IDLE_SECS)
                    .coerceIn(DpiEvasionTuningParams.PREWARM_IDLE_SECS_RANGE),
                xrayDpiForceStrategy = DpiEvasionTuningParams.normalizeForceStrategy(
                    p.getString("xray_dpi_force_strategy", DpiEvasionTuningParams.DEFAULT_FORCE_STRATEGY)
                ),
                xrayDpiShardChunkMin = p.getInt("xray_dpi_shard_chunk_min", DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MIN)
                    .coerceIn(DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE),
                xrayDpiShardChunkMax = p.getInt("xray_dpi_shard_chunk_max", DpiEvasionTuningParams.DEFAULT_SHARD_CHUNK_MAX)
                    .coerceIn(DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE.first..DpiEvasionTuningParams.SHARD_CHUNK_MAX_HI),
                xrayDpiShardDelayMinMs = p.getInt("xray_dpi_shard_delay_min_ms", DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MIN_MS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE),
                xrayDpiShardDelayMaxMs = p.getInt("xray_dpi_shard_delay_max_ms", DpiEvasionTuningParams.DEFAULT_SHARD_DELAY_MAX_MS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE.first..DpiEvasionTuningParams.SHARD_DELAY_MAX_HI_MS),
                xrayDpiShardBudgetMs = p.getInt("xray_dpi_shard_budget_ms", DpiEvasionTuningParams.DEFAULT_SHARD_BUDGET_MS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_BUDGET_MS_RANGE),
                xrayDpiShardMaxSegments = p.getInt("xray_dpi_shard_max_segments", DpiEvasionTuningParams.DEFAULT_SHARD_MAX_SEGMENTS)
                    .coerceIn(DpiEvasionTuningParams.SHARD_MAX_SEGMENTS_RANGE)
            )
        }

        fun save(context: Context, config: VpnConfig) {
            val p: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            p.edit()
                .putString("profile_level", config.profileLevel.name)
                .putString("protocol", config.protocol.name)
                .putBoolean("auto_fallback_h2", config.autoFallbackToH2)
                .putBoolean("quick_reconnect", config.quickReconnect)
                .putString("scan_mode", config.scanMode.name)
                .putString("manual_peer", config.manualPeer.trim())
                .putString("exit_location", config.exitLocation.trim())
                .putInt("exit_location_secs", config.exitLocationSecs)
                .putString("ip_family", config.ipFamily.name)
                .putString("perf_profile", config.perfProfile.name)
                .putString("hev_mode", config.hevMode.name)
                .putString("custom_dns", config.customDns.trim())
                .putString("route_direct", config.routeDirectRules.trim())
                .putString("route_block", config.routeBlockRules.trim())
                .putString("noize_profile", config.noizeProfile.name)
                .putBoolean("tls_fragmentation", config.tlsFragmentation)
                .putInt("tls_fragment_size", config.tlsFragmentSize)
                .putInt("tls_fragment_delay", config.tlsFragmentDelayMs)
                .putString("masque_sni", config.masqueSni.trim())
                .putBoolean("ech_enabled", config.echEnabled)
                .putBoolean("tls_verify", config.tlsVerify)
                .putBoolean("disable_quic_v2", config.disableQuicV2)
                .putString("h3_opener_mode", config.h3OpenerMode.name)
                .putString("nat64_mode", config.nat64Mode.name)
                .putString("handshake_via_mode", config.handshakeViaMode.name)
                .putString("handshake_via_custom", config.handshakeViaCustom.trim())
                .putInt("wg_keepalive", config.wgKeepaliveSecs)
                .putString("upstream_proxy", config.upstreamProxy.trim())
                .putString("zerotrust_team", config.zeroTrustTeam.trim())
                .putString("psiphon_mode", config.psiphonMode.name)
                .putString("psiphon_region", config.psiphonRegion.trim())
                .putString("psiphon_protocol", config.psiphonProtocol.name)
                .putString("split_mode", config.splitTunnelMode.name)
                .putStringSet("selected_packages", config.selectedPackages)
                .putStringSet("proxy_bypass_apps", config.proxyBypassApps)
                .putBoolean("bypass_iran", config.bypassIran)
                .putBoolean("bypass_lan", config.bypassLan)
                .putLong("stats_refresh_ms", config.statsRefreshIntervalMs)
                .putString("theme_mode", config.themeMode.name)
                .putString("language_tag", config.languageTag)
                .putInt("tun_mtu", config.tunMtu)
                .putInt("aether_max_clients", config.aetherMaxClients)
                .putInt("aether_masque_h2_keepalive_secs", config.aetherMasqueH2KeepaliveSecs)
                .putInt("aether_tcp_keepalive_secs", config.aetherTcpKeepaliveSecs)
                .putInt("aether_half_close_secs", config.aetherHalfCloseSecs)
                .putString("go_mem_limit", config.goMemLimit)
                .putString("go_max_procs", config.goMaxProcs)
                .putString("go_gc", config.goGc)
                .putInt("task_stack_size", config.taskStackSize)
                .putInt("udp_timeout_ms", config.udpTimeoutMs)
                .putBoolean("map_dns_enabled", config.mapDnsEnabled)
                .putInt("xray_policy_buffer_size_kb", config.xrayPolicyBufferSizeKb.coerceIn(16, 512))
                .putInt("xray_policy_conn_idle_sec", config.xrayPolicyConnIdleSec.coerceIn(30, 1800))
                .putInt("xray_tcp_keep_alive_interval_sec", config.xrayTcpKeepAliveIntervalSec.coerceIn(0, 300))
                .putInt("xray_ws_mux_concurrency", config.xrayWsMuxConcurrency.coerceIn(1, 64))
                .putInt("xray_xmux_max_concurrency", config.xrayXmuxMaxConcurrency.coerceIn(1, 64))
                .putInt("hev_max_session_count", config.hevMaxSessionCount.coerceIn(64, 2048))
                .putInt("hev_tcp_buffer_size_bytes", config.hevTcpBufferSizeBytes.coerceIn(65536, 1048576))
                .putBoolean("xray_enabled", config.xrayEnabled)
                .putBoolean("xray_only", config.chainMode == ChainMode.XRAY_ONLY)
                .putString("chain_mode", config.chainMode.name)
                .putString("xray_go_mem_limit", config.xrayGoMemLimit)
                .putString("xray_go_max_procs", config.xrayGoMaxProcs)
                .putString("xray_go_gc", config.xrayGoGc)
                .putString("xray_log_level", config.xrayLogLevel)
                .putString("xray_speed_test_url", config.effectiveXraySpeedTestUrl())
                .putInt("xray_dpi_settle_floor_ms", config.xrayDpiSettleFloorMs.coerceIn(DpiEvasionTuningParams.SETTLE_FLOOR_MS_RANGE))
                .putInt("xray_dpi_settle_rtt_pct", config.xrayDpiSettleRttPct.coerceIn(DpiEvasionTuningParams.SETTLE_RTT_PCT_RANGE))
                .putInt("xray_dpi_burst_rx_bytes", config.xrayDpiBurstRxBytes.coerceIn(DpiEvasionTuningParams.BURST_RX_RANGE))
                .putInt("xray_dpi_burst_tx_bytes", config.xrayDpiBurstTxBytes.coerceIn(DpiEvasionTuningParams.BURST_TX_RANGE))
                .putInt("xray_dpi_sustained_rx_bytes", config.xrayDpiSustainedRxBytes.coerceIn(DpiEvasionTuningParams.SUSTAINED_RX_RANGE))
                .putInt("xray_dpi_sustained_tx_bytes", config.xrayDpiSustainedTxBytes.coerceIn(DpiEvasionTuningParams.SUSTAINED_TX_RANGE))
                .putInt("xray_dpi_prewarm_max_per_key", config.xrayDpiPrewarmMaxPerKey.coerceIn(DpiEvasionTuningParams.PREWARM_MAX_RANGE))
                .putInt("xray_dpi_prewarm_idle_secs", config.xrayDpiPrewarmIdleSecs.coerceIn(DpiEvasionTuningParams.PREWARM_IDLE_SECS_RANGE))
                .putString("xray_dpi_force_strategy", DpiEvasionTuningParams.normalizeForceStrategy(config.xrayDpiForceStrategy))
                .putInt("xray_dpi_shard_chunk_min", config.xrayDpiShardChunkMin.coerceIn(DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE))
                .putInt("xray_dpi_shard_chunk_max", config.xrayDpiShardChunkMax.coerceIn(DpiEvasionTuningParams.SHARD_CHUNK_MIN_RANGE.first..DpiEvasionTuningParams.SHARD_CHUNK_MAX_HI))
                .putInt("xray_dpi_shard_delay_min_ms", config.xrayDpiShardDelayMinMs.coerceIn(DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE))
                .putInt("xray_dpi_shard_delay_max_ms", config.xrayDpiShardDelayMaxMs.coerceIn(DpiEvasionTuningParams.SHARD_DELAY_MIN_MS_RANGE.first..DpiEvasionTuningParams.SHARD_DELAY_MAX_HI_MS))
                .putInt("xray_dpi_shard_budget_ms", config.xrayDpiShardBudgetMs.coerceIn(DpiEvasionTuningParams.SHARD_BUDGET_MS_RANGE))
                .putInt("xray_dpi_shard_max_segments", config.xrayDpiShardMaxSegments.coerceIn(DpiEvasionTuningParams.SHARD_MAX_SEGMENTS_RANGE))
                .apply()
        }

        fun parseSplitTunnelMode(raw: String?): SplitTunnelMode = when (raw?.trim()) {
            "ONLY_SELECTED", "INCLUDE_ONLY_SELECTED" -> SplitTunnelMode.ONLY_SELECTED
            "BYPASS_SELECTED", "EXCLUDE_SELECTED" -> SplitTunnelMode.BYPASS_SELECTED
            else -> SplitTunnelMode.ALL_APPS
        }

        private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank()) return fallback
            return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
        }
    }
}

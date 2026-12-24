package io.aethervpn.android.core

/**
 * Pure-Kotlin planner for Bypass LAN & Samsung Smart View casting exclusion.
 *
 * IMPORTANT: Never excludes `172.16.0.0/12` because the VPN TUN interface uses
 * `172.19.0.1` (and HEV `mapdns` uses `198.18.0.2`).
 */
object LanBypassPlanner {

    val IPV4_LAN_CIDR_STRINGS: List<String> = listOf(
        "192.168.0.0/16",
        "10.0.0.0/8",
        "169.254.0.0/16",
        "224.0.0.0/4",
        "255.255.255.255/32"
    )

    val IPV4_LAN_CIDRS: List<CidrBlock> = IPV4_LAN_CIDR_STRINGS.mapNotNull { CidrBlock.parse(it) }

    val IPV6_LAN_CIDRS: List<Pair<String, Int>> = listOf(
        "fe80::" to 10,
        "fc00::" to 7,
        "ff00::" to 8
    )

    val SMART_VIEW_PACKAGES: List<String> = listOf(
        "com.samsung.android.smartmirroring",
        "com.samsung.android.allshare.service.mediashare"
    )

    fun excludedIpv4Cidrs(
        bypassLan: Boolean,
        iranCidrs: List<CidrBlock> = emptyList()
    ): List<CidrBlock> {
        if (!bypassLan) return iranCidrs
        if (iranCidrs.isEmpty()) return IPV4_LAN_CIDRS
        return iranCidrs + IPV4_LAN_CIDRS
    }

    fun excludedIpv6Cidrs(bypassLan: Boolean): List<Pair<String, Int>> {
        return if (bypassLan) IPV6_LAN_CIDRS else emptyList()
    }

    /**
     * Returns Samsung casting system packages present in [installedPackages] when
     * [bypassLan] is enabled and split-tunnel mode allows disallowed applications.
     * In [SplitTunnelMode.ONLY_SELECTED], Android forbids mixing `addAllowedApplication`
     * with `addDisallowedApplication`, so no automatic exclusions are emitted.
     */
    fun smartViewPackagesToExclude(
        bypassLan: Boolean,
        splitTunnelMode: SplitTunnelMode,
        installedPackages: Set<String>
    ): List<String> {
        if (!bypassLan || splitTunnelMode == SplitTunnelMode.ONLY_SELECTED) return emptyList()
        return SMART_VIEW_PACKAGES.filter { it in installedPackages }
    }
}

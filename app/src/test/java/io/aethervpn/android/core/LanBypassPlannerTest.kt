package io.aethervpn.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanBypassPlannerTest {

    private fun ipToLong(ip: String): Long {
        val parts = ip.split('.').map { it.toLong() }
        return (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
    }

    private fun isCovered(ip: String, blocks: List<CidrBlock>): Boolean {
        val v = ipToLong(ip)
        return blocks.any { v in it.start..it.end }
    }

    @Test
    fun bypassLanIncludesExpectedRangesAndNeverExcludesTunOrMapDns() {
        val excluded = LanBypassPlanner.excludedIpv4Cidrs(bypassLan = true)
        assertEquals(
            listOf(
                "192.168.0.0/16",
                "10.0.0.0/8",
                "169.254.0.0/16",
                "224.0.0.0/4",
                "255.255.255.255/32"
            ),
            excluded.map { it.toString() }
        )

        // Must NOT exclude TUN (172.19.0.1) or mapdns (198.18.0.2).
        assertFalse(isCovered("172.19.0.1", excluded))
        assertFalse(isCovered("198.18.0.2", excluded))

        // Inverted IPv4 routes (API 26-32) must keep TUN and mapdns routed, while dropping LAN/multicast.
        val allowed = CidrRoutePlanner.invertCidrs(excluded)
        assertTrue(isCovered("172.19.0.1", allowed))
        assertTrue(isCovered("198.18.0.2", allowed))
        assertTrue(isCovered("1.1.1.1", allowed))
        assertFalse(isCovered("192.168.1.50", allowed))
        assertFalse(isCovered("10.0.0.5", allowed))
        assertFalse(isCovered("169.254.10.20", allowed))
        assertFalse(isCovered("239.255.255.250", allowed))
        assertFalse(isCovered("255.255.255.255", allowed))
    }

    @Test
    fun bypassLanOffAndIranDirectMergeCleanly() {
        val iranSample = listOf(CidrBlock.parse("5.160.0.0/16")!!)
        assertEquals(iranSample, LanBypassPlanner.excludedIpv4Cidrs(bypassLan = false, iranCidrs = iranSample))
        assertTrue(LanBypassPlanner.excludedIpv4Cidrs(bypassLan = false).isEmpty())

        val merged = LanBypassPlanner.excludedIpv4Cidrs(bypassLan = true, iranCidrs = iranSample)
        assertTrue(isCovered("5.160.1.1", merged))
        assertTrue(isCovered("192.168.0.1", merged))
        assertFalse(isCovered("172.19.0.1", merged))
        assertFalse(isCovered("198.18.0.2", merged))
    }

    @Test
    fun bypassLanIpv6RangesMatchSpec() {
        assertTrue(LanBypassPlanner.excludedIpv6Cidrs(false).isEmpty())
        assertEquals(
            listOf("fe80::" to 10, "fc00::" to 7, "ff00::" to 8),
            LanBypassPlanner.excludedIpv6Cidrs(true)
        )
    }

    @Test
    fun smartViewPackagesExcludedOnlyWhenEnabledInstalledAndAllowedByMode() {
        val installed = setOf(
            "com.samsung.android.smartmirroring",
            "com.example.other"
        )
        assertEquals(
            listOf("com.samsung.android.smartmirroring"),
            LanBypassPlanner.smartViewPackagesToExclude(true, SplitTunnelMode.ALL_APPS, installed)
        )
        assertEquals(
            listOf("com.samsung.android.smartmirroring"),
            LanBypassPlanner.smartViewPackagesToExclude(true, SplitTunnelMode.BYPASS_SELECTED, installed)
        )
        assertTrue(
            LanBypassPlanner.smartViewPackagesToExclude(true, SplitTunnelMode.ONLY_SELECTED, installed).isEmpty()
        )
        assertTrue(
            LanBypassPlanner.smartViewPackagesToExclude(false, SplitTunnelMode.ALL_APPS, installed).isEmpty()
        )
    }
}

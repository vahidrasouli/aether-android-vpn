package io.aethervpn.android

import io.aethervpn.android.core.DiagnosticLogBuffer
import io.aethervpn.android.core.DiagnosticSessionMetadata
import io.aethervpn.android.core.LogCategory
import io.aethervpn.android.core.LogCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLogBufferTest {

    private fun sampleMeta() = DiagnosticSessionMetadata(
        buildTag = "v1.1.0-debug-b192",
        versionName = "1.1.0-debug-b192",
        coreName = "xray",
        coreVersion = "v26.12.22",
        tunnelChain = "Xray (vless + xhttp)",
        outboundProtocol = "vless + xhttp",
        profileLabel = "CF-Main",
        androidApi = 35,
        abi = "arm64-v8a",
        networkType = "wifi",
        iface = "wlan0",
        mtu = 1500,
        dpiMode = "auto.chatgpt.com",
        dpiMethod = "swap",
        dpiSni = "chatgpt.com",
        dpiTtl = "auto",
        dpiDrop = "auto",
        dpiDnsRedirect = "true"
    )

    @Test
    fun coreAndCategoryTaggingUsesXrayOnly() {
        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        buf.appendSync("Xray", "Starting xray-core on 127.0.0.1:1825", 1000L)
        buf.appendSync("Xray", "[DpiEvasion] loaded-spec=dns.auto.chatgpt.com", 1001L)
        buf.appendSync("HEV", "hev-socks5-tunnel started mtu=1500", 1002L)
        buf.appendSync("Chain", "hybrid topology active", 1003L)
        buf.appendSync("Update", "Split delta skipped (unchanged)", 1004L)
        buf.appendSync("System", "Fatal exception while connecting", 1005L)

        val entries = buf.entries()
        assertEquals(LogCore.XRAY, entries[0].core)
        assertEquals(LogCategory.XRAY, entries[0].category)

        assertEquals(LogCore.XRAY, entries[1].core)
        assertEquals(LogCategory.DPI_EVASION, entries[1].category)

        assertEquals(LogCore.HEV, entries[2].core)
        assertEquals(LogCategory.TUNNEL, entries[2].category)

        assertEquals(LogCore.HYBRID, entries[3].core)
        assertEquals(LogCategory.TUNNEL, entries[3].category)

        assertEquals(LogCore.APP, entries[4].core)
        assertEquals(LogCategory.UPDATER, entries[4].category)

        assertEquals(LogCategory.ERROR, entries[5].category)
        assertTrue(entries.none { it.core.label.equals("SINGBOX", ignoreCase = true) })
    }

    @Test
    fun pinnedStartupLinesSurviveRingEviction() {
        val buf = DiagnosticLogBuffer(maxEntries = 10, maxPinnedStartup = 20, startAsyncConsumer = false)
        buf.appendSync("Xray", "Starting xray-core on 127.0.0.1:1825", 1000L)
        buf.appendSync("Xray", "[DpiEvasion] loaded-spec=dns.auto.chatgpt.com", 1001L)
        buf.appendSync("HEV", "hev-socks5-tunnel init", 1002L)
        buf.appendSync("Xray", "[DpiEvasion] hops-measured host=104.18.32.47 hops=17 eff_ttl=15", 1003L)

        for (i in 1..40) {
            buf.appendSync("Xray", "accepted tcp:1.2.3.$i:443 -> proxy", 2000L + i)
        }

        val bundle = buf.buildBundle(sampleMeta(), nowMs = 5000L)
        assertTrue(bundle.fullLog.contains("Starting xray-core"))
        assertTrue(bundle.fullLog.contains("loaded-spec=dns.auto.chatgpt.com"))
        assertTrue(bundle.fullLog.contains("hev-socks5-tunnel init"))
        assertTrue(bundle.fullLog.contains("hops-measured host=104.18.32.47"))
    }

    @Test
    fun noisyDuplicatesFoldWithoutDroppingCriticalLines() {
        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        buf.appendSync("Xray", "socks-in -> block udp:8.8.8.8:443", 1000L)
        buf.appendSync("Xray", "socks-in -> block udp:8.8.8.8:443", 1001L)
        buf.appendSync("Xray", "socks-in -> block udp:8.8.8.8:443", 1002L)

        buf.appendSync("Xray", "[DpiEvasion] eof-step host=104.18.32.47 old_ttl=15 new_ttl=16", 1010L)
        buf.appendSync("Xray", "[DpiEvasion] eof-step host=104.18.32.47 old_ttl=15 new_ttl=16", 1011L)

        val entries = buf.entries()
        assertEquals(3, entries.size)
        assertEquals(3, entries[0].repeatCount)
        assertTrue(entries[0].formatFullLine().endsWith("(x3)"))
        assertEquals(LogCategory.DPI_EVASION, entries[1].category)
        assertEquals(LogCategory.DPI_EVASION, entries[2].category)
    }

    @Test
    fun summaryParsesCoreHeaderAndAllCounters() {
        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        buf.appendSync("Xray", "[DpiEvasion] ssl_fail conn_id=1 rx_bytes=0 rst=false", 1000L)
        buf.appendSync("Xray", "[DpiEvasion] no-answer host=104.18.32.47", 1010L)
        buf.appendSync("Xray", "[DpiEvasion] eof-step host=104.18.32.47 old_ttl=15 new_ttl=16", 1020L)
        buf.appendSync("Xray", "[DpiEvasion] eof-reset host=104.18.32.47", 1030L)
        buf.appendSync("Xray", "[DpiEvasion] settle-cap 1/2", 1040L)
        buf.appendSync("Xray", "[DpiEvasion] fallback-drop from=ttl to=ipopt", 1050L)
        buf.appendSync("Xray", "[DpiEvasion] fallback-drop from=ipopt to=ttl reason=eof_cooldown", 1060L)
        buf.appendSync("Xray", "[DpiEvasion] reached tcp=104.18.32.47:443 by=tls_session_id", 1070L)
        buf.appendSync("Xray", "[DpiEvasion] comp=fallback-plain reason=eof_ipopt_cooldown_exhausted", 1080L)
        buf.appendSync("Xray", "[DpiEvasion] churn detected on wlan0", 1090L)
        buf.appendSync("App", "Fatal connection failed", 1100L)

        val bundle = buf.buildBundle(sampleMeta(), nowMs = 61_000L)
        val md = bundle.summaryMarkdown
        assertTrue(md.contains("**Core**: `xray` (v`v26.12.22`)"))
        assertTrue(md.contains("**Network**: `wifi` | iface=`wlan0` | MTU=`1500`"))
        assertTrue(md.contains("| `ssl-fail` | 1 |"))
        assertTrue(md.contains("| `no-answer` | 1 |"))
        assertTrue(md.contains("| `eof-step` | 1 |"))
        assertTrue(md.contains("| `eof-reset` | 1 |"))
        assertTrue(md.contains("| `settle-cap` | 1 |"))
        assertTrue(md.contains("| `fallback-drop` | 2 |"))
        assertTrue(md.contains("| `eof_cooldown` | 1 |"))
        assertTrue(md.contains("| `reached` | 1 |"))
        assertTrue(md.contains("| `fallback-plain` | 1 |"))
        assertTrue(md.contains("| `churn` | 1 |"))
        assertTrue(md.contains("Fatal connection failed"))
    }

    @Test
    fun fullLogTrimsNoisyLinesFirstWhenExceedingCap() {
        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        buf.appendSync("Xray", "Starting xray-core on 127.0.0.1:1825", 1000L)
        for (i in 1..60) {
            buf.appendSync("Xray", "socks-in -> block udp:1.1.1.1:$i payload_${"x".repeat(40)}", 1010L + i)
        }
        buf.appendSync("Xray", "[DpiEvasion] comp=fallback-plain reason=eof_ipopt_cooldown_exhausted", 2000L)
        buf.appendSync("App", "Error: dial failed", 2001L)

        val bundle = buf.buildBundle(sampleMeta(), nowMs = 3000L, maxFullLogBytes = 1024)
        assertTrue("Pinned startup must survive cap", bundle.fullLog.contains("Starting xray-core"))
        assertTrue("Critical DPI_EVASION line must survive cap", bundle.fullLog.contains("eof_ipopt_cooldown_exhausted"))
        assertTrue("Critical ERROR line must survive cap", bundle.fullLog.contains("Error: dial failed"))
        assertTrue("Full log must respect soft/hard cap closely", bundle.fullLog.toByteArray().size <= 1024)
    }

    @Test
    fun redactsGitHubTokensAndSecrets() {
        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        buf.appendSync("App", "upload failed with token=github_pat_1234567890ABCDEF and ghp_abcdef12345", 1000L)
        val line = buf.entries().first().message
        assertFalse(line.contains("github_pat_1234567890ABCDEF"))
        assertFalse(line.contains("ghp_abcdef12345"))
        assertTrue(line.contains("[REDACTED]"))
    }

    @Test
    fun filterByCategoryReturnsMatchingEntriesOnly() {
        val buf = DiagnosticLogBuffer(startAsyncConsumer = false)
        buf.appendSync("Xray", "[DpiEvasion] fallback-plain reason=eof_ipopt_cooldown_exhausted", 1000L)
        buf.appendSync("Update", "Delta patch verified", 1001L)
        buf.appendSync("HEV", "TUN ready", 1002L)

        assertEquals(1, buf.filter(category = LogCategory.DPI_EVASION).size)
        assertEquals(1, buf.filter(category = LogCategory.UPDATER).size)
        assertEquals(1, buf.filter(category = LogCategory.TUNNEL).size)
        assertEquals(1, buf.filter(core = LogCore.HEV).size)
    }
}

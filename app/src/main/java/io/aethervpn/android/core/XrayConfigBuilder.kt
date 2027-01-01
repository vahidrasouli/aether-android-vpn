package io.aethervpn.android.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Base64
import java.util.Locale

/**
 * Translates standard proxy share URIs (VLESS, VMess, Trojan, Shadowsocks, Hysteria2) or raw Xray JSON
 * into valid `XTLS/Xray-core` v26.12.22 runtime JSON configuration.
 *
 * Supports:
 * - Standard URI import with zero special params.
 * - Full `type=xhttp` (`mode`, `host`, `path`, `extra`) + `tls`/`reality` + `fp` + `alpn` + `sni`.
 * - `ws`, `grpc`, `httpupgrade`, and `tcp`/`raw` transports.
 * - Hysteria2 (`hy2://`, `hysteria2://`) using Xray v26.12.22 `method: "hysteria"` + `hysteriaSettings`.
 * - `streamSettings.sockopt.dpiEvasion` emitted **only** when DPI Evasion is enabled on TCP transports
 *   (omitted completely when Off, Inherit, or UDP/Hysteria2).
 */
object XrayConfigBuilder {

    const val BINARY_NAME = "libxray.so"
    const val DPI_EVASION_ENV_VAR = "DISCOVERED_DPI_EVASION"
    const val SOCKOPT_DPI_EVASION_KEY = "dpiEvasion"
    const val API_INBOUND_TAG = "api-in"
    const val API_OUTBOUND_TAG = "api"
    const val PRIMARY_OUTBOUND_TAG = "proxy"

    private val XRAY_URI_PREFIXES = listOf("vless://", "vmess://", "trojan://", "ss://", "hy2://", "hysteria2://")
    private val XRAY_JSON_PROTOCOLS = setOf("vless", "vmess", "trojan", "shadowsocks", "hysteria")

    /**
     * Returns true when [rawUriOrJson] is a proxy config supported by `Xray-core` v26.12.22
     * (`vless`, `vmess`, `trojan`, `ss`, `hy2`/`hysteria2`, or raw Xray JSON using `outbounds[0].protocol`).
     * Unsupported protocols (e.g. `tuic`, `wireguard`, `ssh`, `socks`, `http`, `hysteria` v1) and raw
     * sing-box JSON (`outbounds[0].type`) return false.
     */
    fun isXrayCompatible(rawUriOrJson: String): Boolean {
        val trimmed = rawUriOrJson.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase(Locale.US)
        if (XRAY_URI_PREFIXES.any { lower.startsWith(it) }) {
            return true
        }
        if (trimmed.startsWith("{")) {
            return runCatching {
                val root = JSONObject(trimmed)
                val outbounds = root.optJSONArray("outbounds") ?: return false
                val first = outbounds.optJSONObject(0) ?: return false
                val protocol = first.optString("protocol").trim().lowercase(Locale.US)
                protocol in XRAY_JSON_PROTOCOLS
            }.getOrDefault(false)
        }
        return false
    }

    fun buildRuntimeConfig(
        rawUriOrJson: String,
        listenPort: Int = VpnConfig.SING_BOX_SOCKS_PORT,
        logLevel: String = "warning",
        dpiEvasion: DialDesyncConfig? = null,
        upstreamSocksPort: Int? = null,
        dpiTuning: DpiEvasionTuningParams = DpiEvasionTuningParams.DEFAULT,
        policyBufferSizeKb: Int = DEFAULT_POLICY_BUFFER_SIZE_KB,
        policyConnIdleSec: Int = DEFAULT_POLICY_CONN_IDLE_SEC,
        tcpKeepAliveIntervalSec: Int = DEFAULT_TCP_KEEP_ALIVE_INTERVAL_SEC,
        wsMuxConcurrency: Int = DEFAULT_WS_MUX_CONCURRENCY,
        xmuxMaxConcurrency: Int = DEFAULT_XMUX_MAX_CONCURRENCY,
        apiPort: Int? = null
    ): Result<String> {
        val trimmed = rawUriOrJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Config is empty"))
        }

        val isChainMode = upstreamSocksPort != null && upstreamSocksPort in 1..65535
        val clampedTuning = dpiTuning.clamped()
        val effectiveEvasion = when {
            isChainMode -> null
            dpiEvasion != null && dpiEvasion.isActive -> dpiEvasion
            clampedTuning.forceStrategy == "shard" || clampedTuning.forceStrategy == "combo" -> DialDesyncConfig(
                mode = DialDesyncMode.DECOY_SNI,
                param = DialDesyncConfig.DEFAULT_DECOY_SNI
            )
            else -> null
        }
        val dpiSpec = effectiveEvasion?.let { formatDpiEvasionSpec(it, clampedTuning) }
        val normalizedLog = normalizeLogLevel(logLevel)

        if (trimmed.startsWith("{")) {
            return injectDpiEvasionIntoRawJson(
                rawJson = trimmed,
                listenPort = listenPort,
                normalizedLogLevel = normalizedLog,
                dpiSpec = dpiSpec,
                upstreamSocksPort = upstreamSocksPort,
                policyBufferSizeKb = policyBufferSizeKb,
                policyConnIdleSec = policyConnIdleSec,
                tcpKeepAliveIntervalSec = tcpKeepAliveIntervalSec,
                wsMuxConcurrency = wsMuxConcurrency,
                xmuxMaxConcurrency = xmuxMaxConcurrency,
                apiPort = apiPort
            )
        }

        val proxyOutboundResult = parseUriToOutbound(trimmed, dpiSpec)
        if (proxyOutboundResult.isFailure) {
            return Result.failure(proxyOutboundResult.exceptionOrNull()!!)
        }
        val proxyOutbound = proxyOutboundResult.getOrThrow()
        val isHysteriaOutbound = isHysteriaOutbound(proxyOutbound)
        if (isChainMode && isHysteriaOutbound) {
            return Result.failure(
                IllegalArgumentException("Chain mode is not supported for Hysteria2 (UDP/QUIC) in Xray-core v26.12.22")
            )
        }
        applyConservativeTransportDefaults(
            proxyOutbound,
            tcpKeepAliveIntervalSec = tcpKeepAliveIntervalSec,
            wsMuxConcurrency = wsMuxConcurrency,
            xmuxMaxConcurrency = xmuxMaxConcurrency
        )

        val outbounds = JSONArray().apply {
            put(proxyOutbound)
            if (upstreamSocksPort != null && upstreamSocksPort in 1..65535) {
                injectUpstreamChain(proxyOutbound, upstreamSocksPort)
                put(buildUpstreamChainOutbound(upstreamSocksPort))
            }
            put(
                JSONObject().apply {
                    put("tag", "direct")
                    put("protocol", "freedom")
                }
            )
            put(
                JSONObject().apply {
                    put("tag", "block")
                    put("protocol", "freedom")
                    put(
                        "settings",
                        JSONObject().apply {
                            put(
                                "firewall",
                                JSONArray().put(
                                    JSONObject().apply {
                                        put("action", "block")
                                    }
                                )
                            )
                        }
                    )
                }
            )
        }

        val root = JSONObject().apply {
            put(
                "log",
                JSONObject().apply {
                    put("loglevel", normalizedLog)
                }
            )
            put("inbounds", JSONArray().put(defaultSocksInbound(listenPort)))
            put("outbounds", outbounds)
            put("dns", defaultDns())
            put("policy", defaultPolicy(policyBufferSizeKb, policyConnIdleSec))
            put(
                "routing",
                JSONObject().apply {
                    put("domainStrategy", DEFAULT_ROUTING_DOMAIN_STRATEGY)
                    put(
                        "rules",
                        JSONArray()
                            // Block known filtering / sinkhole IPs before private subnet rules.
                            .put(
                                JSONObject().apply {
                                    put("type", "field")
                                    put("ip", JSONArray().put("10.10.34.36/32"))
                                    put("outboundTag", "block")
                                }
                            )
                            // Route private, loopback, router, and link-local ranges out of the proxy tunnel.
                            .put(
                                JSONObject().apply {
                                    put("type", "field")
                                    put(
                                        "ip",
                                        JSONArray()
                                            .put("192.168.0.0/16")
                                            .put("10.0.0.0/8")
                                            .put("172.16.0.0/12")
                                            .put("127.0.0.0/8")
                                            .put("169.254.0.0/16")
                                            .put("224.0.0.0/4")
                                            .put("255.255.255.255/32")
                                            .put("::1/128")
                                            .put("fc00::/7")
                                            .put("fe80::/10")
                                            .put("ff00::/8")
                                    )
                                    put("outboundTag", "direct")
                                }
                            )
                            // Allow QUIC (UDP 443) for Google services (Lens, Search, YouTube) via proxy
                            // so live camera translation and media endpoints do not stall on block.
                            .put(
                                JSONObject().apply {
                                    put("type", "field")
                                    put("network", "udp")
                                    put("port", "443")
                                    put(
                                        "domain",
                                        JSONArray()
                                            .put("domain:googleapis.com")
                                            .put("domain:google.com")
                                            .put("domain:gstatic.com")
                                            .put("domain:googlevideo.com")
                                            .put("domain:googleusercontent.com")
                                    )
                                    put("outboundTag", "proxy")
                                }
                            )
                            // Block remaining QUIC (UDP 443) so other clients cleanly fall back to HTTP/2 over TCP.
                            .put(
                                JSONObject().apply {
                                    put("type", "field")
                                    put("network", "udp")
                                    put("port", "443")
                                    put("outboundTag", "block")
                                }
                            )
                    )
                }
            )
        }
        injectLoopbackApiIfRequested(root, apiPort)
        return Result.success(root.toString(2))
    }

    /**
     * Converts [DialDesyncConfig] into the dot-syntax or key=value spec consumed by
     * `patches/xray/dpi_evasion.go`. Returns null when Off or Inherit.
     */
    fun formatDpiEvasionSpec(
        config: DialDesyncConfig,
        tuning: DpiEvasionTuningParams = DpiEvasionTuningParams.DEFAULT
    ): String? {
        if (!config.isActive) return null
        return config.toDpiEvasionSpec(tuning)
    }

    /**
     * Builds a single loop-safe outbound JSON object for the in-app parallel config tester.
     *
     * Phone adaptations:
     * - Assigns the caller-supplied unique [outboundTag].
     * - Carries its own `streamSettings.sockopt.dpiEvasion` when [dpiEvasion] is active.
     * - Strips forced `frag`/`shard`/`combo` from [dpiTuning] so those modes stay escalation-only.
     * - Removes any `dialerProxy` pointing to loopback/TUN/upstream-chain and rejects destinations
     *   inside the app TUN subnets (`198.18.0.0/15`, `172.19.0.0/24`, `fd00:ae7::/64`).
     */
    fun buildOutboundForTester(
        rawUriOrJson: String,
        outboundTag: String,
        dpiEvasion: DialDesyncConfig? = null,
        dpiTuning: DpiEvasionTuningParams = DpiEvasionTuningParams.DEFAULT
    ): Result<JSONObject> {
        val trimmed = rawUriOrJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Config is empty"))
        }
        val cleanTag = outboundTag.trim()
        if (cleanTag.isEmpty()) {
            return Result.failure(IllegalArgumentException("Outbound tag is empty"))
        }

        // Escalation-only: never force frag/shard/combo on cold tester probes.
        val clamped = dpiTuning.clamped()
        val testerTuning = when (clamped.forceStrategy) {
            "frag", "shard", "combo" -> clamped.copy(forceStrategy = DpiEvasionTuningParams.DEFAULT_FORCE_STRATEGY)
            else -> clamped
        }
        val effectiveEvasion = dpiEvasion?.takeIf { it.isActive }
        val dpiSpec = effectiveEvasion?.let { formatDpiEvasionSpec(it, testerTuning) }

        val outboundResult = if (trimmed.startsWith("{")) {
            runCatching {
                val root = JSONObject(trimmed)
                val outbounds = root.optJSONArray("outbounds")
                    ?: throw IllegalArgumentException("Raw Xray JSON missing outbounds array")
                val first = outbounds.optJSONObject(0)
                    ?: throw IllegalArgumentException("Raw Xray JSON outbounds[0] is missing")
                val protocol = first.optString("protocol").trim().lowercase(Locale.US)
                require(protocol in XRAY_JSON_PROTOCOLS) {
                    "Unsupported Xray outbound protocol: $protocol"
                }
                JSONObject(first.toString())
            }
        } else {
            parseUriToOutbound(trimmed, dpiSpec)
        }
        if (outboundResult.isFailure) {
            return outboundResult
        }

        val outbound = outboundResult.getOrThrow()
        runCatching { sanitizeRawTlsSettings(outbound) }.onFailure {
            return Result.failure(it)
        }
        outbound.put("tag", cleanTag)

        // Loop-safety: validate destination is not an app TUN / loopback address.
        val destHost = extractOutboundDestinationHost(outbound)
        if (destHost != null && isLoopbackOrTunAddress(destHost)) {
            return Result.failure(
                IllegalArgumentException("TUN loop rejected: destination '$destHost' is loopback or inside TUN subnet")
            )
        }

        // Ensure per-outbound sockopt.dpiEvasion and clear unsafe dialerProxy.
        val isHysteria = isHysteriaOutbound(outbound)
        val existingStream = outbound.optJSONObject("streamSettings")
        if (isHysteria) {
            // Hysteria2 is UDP/QUIC: never attach dpiEvasion sockopt, mux/xmux, or tcpKeepAliveInterval.
            existingStream?.optJSONObject("sockopt")?.let { sockopt ->
                val dialerProxy = sockopt.optString("dialerProxy").trim()
                if (dialerProxy.equals("upstream-chain", ignoreCase = true) ||
                    dialerProxy.equals("tun", ignoreCase = true) ||
                    dialerProxy.equals("loopback", ignoreCase = true)
                ) {
                    sockopt.remove("dialerProxy")
                }
                sockopt.remove(SOCKOPT_DPI_EVASION_KEY)
                if (sockopt.length() == 0) existingStream.remove("sockopt")
            }
        } else {
            val streamSettings = existingStream ?: JSONObject().also {
                outbound.put("streamSettings", it)
            }
            val sockopt = streamSettings.optJSONObject("sockopt") ?: JSONObject().also {
                streamSettings.put("sockopt", it)
            }
            val dialerProxy = sockopt.optString("dialerProxy").trim()
            if (dialerProxy.equals("upstream-chain", ignoreCase = true) ||
                dialerProxy.equals("tun", ignoreCase = true) ||
                dialerProxy.equals("loopback", ignoreCase = true)
            ) {
                sockopt.remove("dialerProxy")
            }
            if (!dpiSpec.isNullOrBlank()) {
                sockopt.put(SOCKOPT_DPI_EVASION_KEY, dpiSpec)
            } else {
                sockopt.remove(SOCKOPT_DPI_EVASION_KEY)
            }
            applyDefaultPacketEncoding(outbound)
            applyDefaultTlsFingerprint(outbound)
            applyConservativeTransportDefaults(outbound, isRawJson = trimmed.startsWith("{"))
        }
        return Result.success(outbound)
    }

    internal fun extractOutboundDestinationHost(outbound: JSONObject): String? {
        val settings = outbound.optJSONObject("settings") ?: return null
        settings.optString("address").trim().takeIf { it.isNotEmpty() }?.let { return it }
        settings.optJSONArray("vnext")?.optJSONObject(0)
            ?.optString("address")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        settings.optJSONArray("servers")?.optJSONObject(0)
            ?.optString("address")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return null
    }

    internal fun isLoopbackOrTunAddress(host: String): Boolean {
        val h = host.trim().trim('[', ']').lowercase(Locale.US)
        if (h.isEmpty()) return false
        if (h == "localhost" || h == "::1" || h.startsWith("127.")) return true
        // App TUN IPv4/IPv6 ranges: 198.18.0.0/15, 172.19.0.0/24, fd00:ae7::/64
        if (h.startsWith("198.18.") || h.startsWith("198.19.") || h.startsWith("172.19.0.")) return true
        if (h.startsWith("fd00:ae7:") || h.startsWith("fd00:0ae7:")) return true
        return false
    }

    private fun isHysteriaOutbound(outbound: JSONObject): Boolean {
        if (outbound.optString("protocol").trim().equals("hysteria", ignoreCase = true)) return true
        val stream = outbound.optJSONObject("streamSettings") ?: return false
        return stream.optString("method").trim().equals("hysteria", ignoreCase = true)
    }

    /**
     * Generates pretty-printed Xray v26.12.22 runtime JSON suitable for export and re-import.
     */
    fun exportPrettyRuntimeConfig(
        rawUriOrJson: String,
        config: VpnConfig = VpnConfig(),
        dialDesync: DialDesyncConfig? = null
    ): Result<String> = buildRuntimeConfig(
        rawUriOrJson = rawUriOrJson,
        logLevel = config.sbLogLevel,
        dpiEvasion = dialDesync,
        dpiTuning = config.dpiEvasionTuningParams(),
        policyBufferSizeKb = config.xrayPolicyBufferSizeKb,
        policyConnIdleSec = config.xrayPolicyConnIdleSec,
        tcpKeepAliveIntervalSec = config.xrayTcpKeepAliveIntervalSec,
        wsMuxConcurrency = config.xrayWsMuxConcurrency,
        xmuxMaxConcurrency = config.xrayXmuxMaxConcurrency
    )

    private fun parseUriToOutbound(uriStr: String, dpiSpec: String?): Result<JSONObject> =
        when {
            uriStr.startsWith("vless://", ignoreCase = true) -> buildVlessOutbound(uriStr, dpiSpec)
            uriStr.startsWith("trojan://", ignoreCase = true) -> buildTrojanOutbound(uriStr, dpiSpec)
            uriStr.startsWith("vmess://", ignoreCase = true) -> buildVmessOutbound(uriStr, dpiSpec)
            uriStr.startsWith("ss://", ignoreCase = true) -> buildShadowsocksOutbound(uriStr, dpiSpec)
            uriStr.startsWith("hy2://", ignoreCase = true) ||
                uriStr.startsWith("hysteria2://", ignoreCase = true) -> buildHysteria2Outbound(uriStr)
            else -> Result.failure(IllegalArgumentException("Unsupported Xray URI scheme"))
        }

    private fun buildHysteria2Outbound(rawUri: String): Result<JSONObject> = runCatching {
        val uri = URI(rawUri.trim())
        val auth = uri.rawUserInfo?.let { percentDecode(it) }.orEmpty()
        require(auth.isNotEmpty()) { "Hysteria2 URI missing auth/password" }
        val host = uri.host?.trim().orEmpty()
        require(host.isNotEmpty()) { "Hysteria2 URI missing host" }
        val port = resolveAndValidatePort(uri, defaultPort = 443, protocol = "Hysteria2")
        val params = parseQueryParams(uri.rawQuery)

        // Reject by name any URI param that pinned Xray v26.12.22 cannot map directly.
        val unsupported = mutableListOf<String>()
        val obfs = params.entries.firstOrNull { it.key.equals("obfs", ignoreCase = true) }?.value?.trim().orEmpty()
        if (obfs.isNotEmpty() && !obfs.equals("none", ignoreCase = true)) {
            unsupported.add("obfs")
        }
        val obfsPassword = params.entries
            .firstOrNull { it.key.equals("obfs-password", ignoreCase = true) }?.value?.trim().orEmpty()
        if (obfsPassword.isNotEmpty()) {
            unsupported.add("obfs-password")
        }
        val mport = params.entries.firstOrNull { it.key.equals("mport", ignoreCase = true) }?.value?.trim().orEmpty()
        if (mport.isNotEmpty()) {
            unsupported.add("mport")
        }
        val ech = params.entries.firstOrNull { it.key.equals("ech", ignoreCase = true) }?.value?.trim().orEmpty()
        if (ech.isNotEmpty()) {
            unsupported.add("ech")
        }
        if (unsupported.isNotEmpty()) {
            throw IllegalArgumentException(
                "Hysteria2 parameter(s) not supported in Xray-core v26.12.22: ${unsupported.joinToString(", ")}"
            )
        }

        val sni = params["sni"]?.trim().orEmpty().ifBlank { host }
        val alpnRaw = params["alpn"]?.trim().orEmpty()

        val settings = JSONObject().apply {
            put("version", 2)
            put("address", host)
            put("port", port)
        }

        val tlsSettings = JSONObject().apply {
            if (sni.isNotEmpty()) put("serverName", sni)
            if (alpnRaw.isNotEmpty()) {
                val alpnArray = JSONArray()
                alpnRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { alpnArray.put(it) }
                if (alpnArray.length() > 0) put("alpn", alpnArray)
            }
            applyTlsVerificationFromParams(this, params)
        }

        val hysteriaSettings = JSONObject().apply {
            put("version", 2)
            put("auth", auth)
        }

        // Xray v26.12.22 schema: method "hysteria", no dpiEvasion sockopt (UDP), no mux/xmux/keepalive.
        val streamSettings = JSONObject().apply {
            put("method", "hysteria")
            put("security", "tls")
            put("tlsSettings", tlsSettings)
            put("hysteriaSettings", hysteriaSettings)
        }

        JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "hysteria")
            put("settings", settings)
            put("streamSettings", streamSettings)
        }
    }

    private fun buildVlessOutbound(rawUri: String, dpiSpec: String?): Result<JSONObject> = runCatching {
        val uri = URI(rawUri.trim())
        val uuid = uri.rawUserInfo?.let { percentDecode(it) }?.trim().orEmpty()
        requireValidUuid(uuid, "VLESS")
        val host = uri.host?.trim().orEmpty()
        require(host.isNotEmpty()) { "VLESS URI missing host" }
        val port = resolveAndValidatePort(uri, defaultPort = 443, protocol = "VLESS")
        val params = parseQueryParams(uri.rawQuery)

        val settings = JSONObject().apply {
            put("address", host)
            put("port", port)
            put("id", uuid)
            put("encryption", params["encryption"]?.ifBlank { "none" } ?: "none")
            put("packetEncoding", params["packetEncoding"]?.trim()?.ifBlank { null } ?: DEFAULT_PACKET_ENCODING)
            val flow = params["flow"]?.trim().orEmpty()
            if (flow.isNotEmpty()) put("flow", flow)
        }

        val streamSettings = buildStreamSettings(params, host, dpiSpec)

        JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "vless")
            put("settings", settings)
            put("streamSettings", streamSettings)
        }
    }

    private fun buildTrojanOutbound(rawUri: String, dpiSpec: String?): Result<JSONObject> = runCatching {
        val uri = URI(rawUri.trim())
        val password = uri.rawUserInfo?.let { percentDecode(it) }.orEmpty()
        require(password.isNotEmpty()) { "Trojan URI missing password" }
        val host = uri.host?.trim().orEmpty()
        require(host.isNotEmpty()) { "Trojan URI missing host" }
        val port = resolveAndValidatePort(uri, defaultPort = 443, protocol = "Trojan")
        val params = parseQueryParams(uri.rawQuery).toMutableMap()
        if (!params.containsKey("security")) params["security"] = "tls"

        val settings = JSONObject().apply {
            put("address", host)
            put("port", port)
            put("password", password)
        }

        JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "trojan")
            put("settings", settings)
            put("streamSettings", buildStreamSettings(params, host, dpiSpec))
        }
    }

    private fun buildVmessOutbound(rawUri: String, dpiSpec: String?): Result<JSONObject> = runCatching {
        val encoded = rawUri.substringAfter("://").substringBefore("#").trim()
        val decoded = String(Base64.getMimeDecoder().decode(padBase64(encoded)), Charsets.UTF_8)
        val obj = JSONObject(decoded)
        val host = obj.optString("add").trim()
        require(host.isNotEmpty()) { "VMess URI missing address" }
        val port = if (obj.has("port")) {
            val rawPort = obj.opt("port")?.toString()?.trim().orEmpty()
            rawPort.toIntOrNull() ?: throw IllegalArgumentException("VMess URI invalid port: $rawPort (must be 1..65535)")
        } else {
            443
        }
        validatePort(port, "VMess")
        val id = obj.optString("id").trim()
        requireValidUuid(id, "VMess")
        val alterId = obj.optString("aid").toIntOrNull() ?: obj.optInt("aid", 0)
        val scy = obj.optString("scy").ifBlank { "auto" }

        val params = mutableMapOf<String, String>()
        val net = obj.optString("net").trim().lowercase(Locale.US)
        if (net.isNotEmpty()) params["type"] = net
        val tlsVal = obj.optString("tls").trim().lowercase(Locale.US)
        if (tlsVal == "tls") params["security"] = "tls"
        obj.optString("sni").trim().takeIf { it.isNotEmpty() }?.let { params["sni"] = it }
        obj.optString("host").trim().takeIf { it.isNotEmpty() }?.let { params["host"] = it }
        obj.optString("path").trim().takeIf { it.isNotEmpty() }?.let { params["path"] = it }
        obj.optString("fp").trim().takeIf { it.isNotEmpty() }?.let { params["fp"] = it }
        obj.optString("alpn").trim().takeIf { it.isNotEmpty() }?.let { params["alpn"] = it }
        obj.optString("type").trim().takeIf { it.isNotEmpty() }?.let { params["mode"] = it }
        obj.optString("pcs").trim().takeIf { it.isNotEmpty() }?.let { params["pcs"] = it }
        obj.optString("pinSHA256").trim().takeIf { it.isNotEmpty() }?.let { params["pinSHA256"] = it }
        obj.optString("vcn").trim().takeIf { it.isNotEmpty() }?.let { params["vcn"] = it }
        if (obj.has("allowInsecure")) params["allowInsecure"] = obj.optString("allowInsecure")
        if (obj.has("insecure")) params["insecure"] = obj.optString("insecure")

        val settings = JSONObject().apply {
            put("address", host)
            put("port", port)
            put("id", id)
            put("security", scy)
            put("packetEncoding", obj.optString("packetEncoding").trim().ifBlank { null } ?: DEFAULT_PACKET_ENCODING)
            if (alterId > 0) put("alterId", alterId)
        }

        JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "vmess")
            put("settings", settings)
            put("streamSettings", buildStreamSettings(params, host, dpiSpec))
        }
    }

    private fun buildShadowsocksOutbound(rawUri: String, dpiSpec: String?): Result<JSONObject> = runCatching {
        val withoutScheme = rawUri.substringAfter("://").substringBefore("#").trim()
        val beforeQuery = withoutScheme.substringBefore("?")
        val query = if ("?" in withoutScheme) withoutScheme.substringAfter("?") else null
        val params = parseQueryParams(query)

        val pluginValue = params.entries
            .firstOrNull { it.key.equals("plugin", ignoreCase = true) }?.value?.trim().orEmpty()
        if (pluginValue.isNotEmpty()) {
            val pluginName = pluginValue.substringBefore(';').trim()
            throw IllegalArgumentException(
                "Shadowsocks parameter 'plugin' ($pluginName) is not supported in Xray-core v26.12.22"
            )
        }

        val decodedUser: String
        val hostPortPart: String
        if ("@" in beforeQuery) {
            // SIP002 form: ss://<userinfo>@<host>:<port>/?query
            val userInfoPart = beforeQuery.substringBeforeLast("@")
            hostPortPart = beforeQuery.substringAfterLast("@").substringBefore("/")
            decodedUser = if (":" in userInfoPart) {
                percentDecode(userInfoPart)
            } else {
                decodeBase64Flexible(userInfoPart)
            }
        } else {
            // Legacy whole-base64 form: ss://<base64(method:password@host:port)>/?query
            val decoded = decodeBase64Flexible(beforeQuery.substringBefore("/"))
            require("@" in decoded) { "Legacy Shadowsocks URI missing '@' after base64 decode" }
            decodedUser = decoded.substringBeforeLast("@")
            hostPortPart = decoded.substringAfterLast("@").substringBefore("/")
        }

        require(":" in decodedUser) { "Shadowsocks userinfo must be method:password" }
        val rawMethod = decodedUser.substringBefore(":")
        val password = decodedUser.substringAfter(":")
        val method = SingBoxConfigParser.normalizeShadowsocksMethod(rawMethod)
        require(method.isNotEmpty()) { "Shadowsocks URI missing method" }
        require(password.isNotEmpty()) { "Shadowsocks URI missing password" }

        val host: String
        val port: Int
        if (hostPortPart.startsWith("[")) {
            val closeIdx = hostPortPart.indexOf(']')
            require(closeIdx > 1) { "Shadowsocks URI invalid IPv6 host" }
            host = hostPortPart.substring(1, closeIdx).trim()
            val portStr = hostPortPart.substring(closeIdx + 1).removePrefix(":")
            port = portStr.toIntOrNull()
                ?: throw IllegalArgumentException("Shadowsocks URI invalid port: $portStr (must be 1..65535)")
        } else {
            host = hostPortPart.substringBeforeLast(":").trim()
            val portStr = hostPortPart.substringAfterLast(":")
            require(":" in hostPortPart) { "Shadowsocks URI missing port" }
            port = portStr.toIntOrNull()
                ?: throw IllegalArgumentException("Shadowsocks URI invalid port: $portStr (must be 1..65535)")
        }
        require(host.isNotEmpty()) { "Shadowsocks URI missing host" }
        validatePort(port, "Shadowsocks")

        val settings = JSONObject().apply {
            put("address", host)
            put("port", port)
            put("method", method)
            put("password", password)
        }

        JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "shadowsocks")
            put("settings", settings)
            put("streamSettings", buildStreamSettings(params, host, dpiSpec))
        }
    }

    private fun buildStreamSettings(
        params: Map<String, String>,
        fallbackHost: String,
        dpiSpec: String?
    ): JSONObject {
        val rawType = params["type"]?.trim()?.lowercase(Locale.US).orEmpty().ifBlank { "tcp" }
        val network = when (rawType) {
            "tcp", "raw" -> "tcp"
            "xhttp", "splithttp" -> "xhttp"
            "ws", "websocket" -> "ws"
            "grpc" -> "grpc"
            "httpupgrade" -> "httpupgrade"
            "http", "h2", "kcp", "mkcp", "quic" ->
                throw IllegalArgumentException("Transport type '$rawType' is not supported in Xray-core v26.12.22")
            else ->
                throw IllegalArgumentException("Unknown transport type '$rawType' in Xray-core v26.12.22")
        }
        val security = params["security"]?.trim()?.lowercase(Locale.US).orEmpty().ifBlank { "none" }
        if (security !in SUPPORTED_SECURITIES) {
            throw IllegalArgumentException("Unsupported security '$security' in Xray-core v26.12.22")
        }
        val headerType = params["headerType"]?.trim()?.lowercase(Locale.US).orEmpty()
        if (network == "tcp" && headerType.isNotEmpty() && headerType != "none" && headerType != "http") {
            throw IllegalArgumentException("Unsupported TCP headerType '$headerType' in Xray-core v26.12.22")
        }
        val sni = params["sni"]?.trim().orEmpty().ifBlank {
            params["host"]?.trim().orEmpty().ifBlank { fallbackHost }
        }
        val fp = params["fp"]?.trim().orEmpty().ifBlank { DEFAULT_TLS_FINGERPRINT }
        val alpnRaw = params["alpn"]?.trim().orEmpty()

        return JSONObject().apply {
            put("network", network)
            put("security", security)

            when (security) {
                "tls" -> {
                    val tlsSettings = JSONObject().apply {
                        if (sni.isNotEmpty()) put("serverName", sni)
                        put("fingerprint", fp)
                        if (alpnRaw.isNotEmpty()) {
                            val alpnArray = JSONArray()
                            alpnRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                                alpnArray.put(it)
                            }
                            if (alpnArray.length() > 0) put("alpn", alpnArray)
                        }
                        applyTlsVerificationFromParams(this, params)
                    }
                    put("tlsSettings", tlsSettings)
                }
                "reality" -> {
                    val realitySettings = JSONObject().apply {
                        if (sni.isNotEmpty()) put("serverName", sni)
                        put("fingerprint", fp)
                        params["pbk"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("publicKey", it) }
                        params["sid"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("shortId", it) }
                        params["spx"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("spiderX", it) }
                    }
                    put("realitySettings", realitySettings)
                }
            }

            when (network) {
                "tcp" -> {
                    if (headerType == "http") {
                        val paths = params["path"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                            .orEmpty().ifEmpty { listOf("/") }
                        val hosts = params["host"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                        val request = JSONObject().apply {
                            put("path", JSONArray(paths))
                            if (hosts.isNotEmpty()) {
                                put("headers", JSONObject().put("Host", JSONArray(hosts)))
                            }
                        }
                        put(
                            "tcpSettings",
                            JSONObject().put(
                                "header",
                                JSONObject().apply {
                                    put("type", "http")
                                    put("request", request)
                                }
                            )
                        )
                    }
                }
                "xhttp" -> {
                    val xhttpSettings = JSONObject().apply {
                        params["host"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("host", it) }
                        params["path"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("path", it) }
                        params["mode"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("mode", it) }
                        params["extra"]?.trim()?.takeIf { it.isNotEmpty() }?.let { rawExtra ->
                            runCatching { JSONObject(rawExtra) }.getOrNull()?.let { put("extra", it) }
                        }
                    }
                    put("xhttpSettings", xhttpSettings)
                }
                "ws" -> {
                    val wsSettings = JSONObject().apply {
                        params["path"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("path", it) }
                        params["host"]?.trim()?.takeIf { it.isNotEmpty() }?.let {
                            put("headers", JSONObject().put("Host", it))
                        }
                    }
                    put("wsSettings", wsSettings)
                }
                "httpupgrade" -> {
                    val huSettings = JSONObject().apply {
                        params["path"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("path", it) }
                        params["host"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("host", it) }
                    }
                    put("httpupgradeSettings", huSettings)
                }
                "grpc" -> {
                    val grpcSettings = JSONObject().apply {
                        params["serviceName"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("serviceName", it) }
                        if (params["mode"]?.trim().equals("multi", ignoreCase = true)) {
                            put("multiMode", true)
                        }
                    }
                    put("grpcSettings", grpcSettings)
                }
            }

            // Emit streamSettings.sockopt.dpiEvasion ONLY when DPI Evasion is enabled.
            if (!dpiSpec.isNullOrBlank()) {
                put(
                    "sockopt",
                    JSONObject().put(SOCKOPT_DPI_EVASION_KEY, dpiSpec)
                )
            }
        }
    }

    private fun injectDpiEvasionIntoRawJson(
        rawJson: String,
        listenPort: Int,
        normalizedLogLevel: String,
        dpiSpec: String?,
        upstreamSocksPort: Int? = null,
        policyBufferSizeKb: Int = DEFAULT_POLICY_BUFFER_SIZE_KB,
        policyConnIdleSec: Int = DEFAULT_POLICY_CONN_IDLE_SEC,
        tcpKeepAliveIntervalSec: Int = DEFAULT_TCP_KEEP_ALIVE_INTERVAL_SEC,
        wsMuxConcurrency: Int = DEFAULT_WS_MUX_CONCURRENCY,
        xmuxMaxConcurrency: Int = DEFAULT_XMUX_MAX_CONCURRENCY,
        apiPort: Int? = null
    ): Result<String> = runCatching {
        val isChainMode = upstreamSocksPort != null && upstreamSocksPort in 1..65535
        val root = JSONObject(rawJson)

        // Validate outbounds and primary protocol inside the builder.
        val outbounds = root.optJSONArray("outbounds")
            ?: throw IllegalArgumentException("Raw Xray JSON missing outbounds array")
        if (outbounds.length() == 0) {
            throw IllegalArgumentException("Raw Xray JSON outbounds array is empty")
        }
        val primary = outbounds.optJSONObject(0)
            ?: throw IllegalArgumentException("Raw Xray JSON outbounds[0] is missing")
        val protocol = primary.optString("protocol").trim().lowercase(Locale.US)
        require(protocol in XRAY_JSON_PROTOCOLS) {
            "Unsupported Xray outbound protocol: $protocol"
        }

        // Strip api/stats endpoints from raw JSON so external configs cannot expose control ports or bloat memory.
        root.remove("api")
        root.remove("stats")

        val logObj = root.optJSONObject("log") ?: JSONObject().also { root.put("log", it) }
        logObj.put("loglevel", normalizedLogLevel)

        // Sanitize inbounds: keep exactly one loopback SOCKS inbound on listenPort; drop all others; force-add if missing.
        val sanitizedInbound = sanitizeRawInbounds(root.optJSONArray("inbounds"), listenPort)
        root.put("inbounds", JSONArray().put(sanitizedInbound))

        for (i in 0 until outbounds.length()) {
            outbounds.optJSONObject(i)?.let { sanitizeRawTlsSettings(it) }
        }
        val isHysteria = isHysteriaOutbound(primary)
        if (isChainMode && isHysteria) {
            throw IllegalArgumentException(
                "Chain mode is not supported for Hysteria2 (UDP/QUIC) in Xray-core v26.12.22"
            )
        }
        val streamSettings = primary.optJSONObject("streamSettings")
        val effectiveSpec = if (isChainMode || isHysteria) null else dpiSpec
        if (!effectiveSpec.isNullOrBlank()) {
            val ss = streamSettings ?: JSONObject().also { primary.put("streamSettings", it) }
            val sockopt = ss.optJSONObject("sockopt") ?: JSONObject().also { ss.put("sockopt", it) }
            sockopt.put(SOCKOPT_DPI_EVASION_KEY, effectiveSpec)
        } else if (streamSettings != null) {
            val sockopt = streamSettings.optJSONObject("sockopt")
            if (sockopt != null) {
                sockopt.remove(SOCKOPT_DPI_EVASION_KEY)
                if (sockopt.length() == 0) {
                    streamSettings.remove("sockopt")
                }
            }
        }
        applyDefaultPacketEncoding(primary)
        applyDefaultTlsFingerprint(primary)
        applyConservativeTransportDefaults(
            primary,
            isRawJson = true,
            tcpKeepAliveIntervalSec = tcpKeepAliveIntervalSec,
            wsMuxConcurrency = wsMuxConcurrency,
            xmuxMaxConcurrency = xmuxMaxConcurrency
        )

        if (isChainMode) {
            // Remove any pre-existing upstream-chain outbound before appending ours.
            val rebuiltOutbounds = JSONArray()
            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                if (i == 0 || !ob.optString("tag").equals("upstream-chain", ignoreCase = true)) {
                    rebuiltOutbounds.put(ob)
                }
            }
            injectUpstreamChain(primary, upstreamSocksPort!!)
            rebuiltOutbounds.put(buildUpstreamChainOutbound(upstreamSocksPort))
            root.put("outbounds", rebuiltOutbounds)
        }

        if (!root.has("dns")) {
            root.put("dns", defaultDns())
        }
        if (!root.has("policy")) {
            root.put("policy", defaultPolicy(policyBufferSizeKb, policyConnIdleSec))
        }
        injectLoopbackApiIfRequested(root, apiPort)
        root.toString(2)
    }

    /**
     * Injects a loopback-only `HandlerService` API inbound onto [root] strictly for the live
     * runtime process. Never emitted when [apiPort] is null (raw/exported configs stay clean).
     */
    private fun injectLoopbackApiIfRequested(root: JSONObject, apiPort: Int?) {
        if (apiPort == null || apiPort !in 1..65535) return
        val inbounds = root.optJSONArray("inbounds") ?: JSONArray().also { root.put("inbounds", it) }
        inbounds.put(
            JSONObject().apply {
                put("tag", API_INBOUND_TAG)
                put("listen", "127.0.0.1")
                put("port", apiPort)
                put("protocol", "dokodemo-door")
                put("settings", JSONObject().put("address", "127.0.0.1"))
            }
        )
        root.put(
            "api",
            JSONObject().apply {
                put("tag", API_OUTBOUND_TAG)
                put("services", JSONArray().put("HandlerService"))
            }
        )
        val routing = root.optJSONObject("routing") ?: JSONObject().also { root.put("routing", it) }
        val existingRules = routing.optJSONArray("rules") ?: JSONArray()
        val rebuiltRules = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("type", "field")
                    put("inboundTag", JSONArray().put(API_INBOUND_TAG))
                    put("outboundTag", API_OUTBOUND_TAG)
                }
            )
            for (i in 0 until existingRules.length()) {
                put(existingRules.get(i))
            }
        }
        routing.put("rules", rebuiltRules)
    }

    private fun defaultSocksInbound(listenPort: Int): JSONObject = JSONObject().apply {
        put("tag", "socks-in")
        put("listen", "127.0.0.1")
        put("port", listenPort)
        put("protocol", "socks")
        put(
            "settings",
            JSONObject().apply {
                put("auth", "noauth")
                put("udp", true)
            }
        )
        put(
            "sniffing",
            JSONObject().apply {
                put("enabled", true)
                put("destOverride", JSONArray().put("quic"))
                put("routeOnly", true)
            }
        )
    }

    private fun sanitizeRawInbounds(inbounds: JSONArray?, listenPort: Int): JSONObject {
        if (inbounds != null) {
            for (i in 0 until inbounds.length()) {
                val candidate = inbounds.optJSONObject(i) ?: continue
                if (candidate.optString("protocol").trim().equals("socks", ignoreCase = true)) {
                    return JSONObject(candidate.toString()).apply {
                        if (optString("tag").trim().isEmpty()) put("tag", "socks-in")
                        put("listen", "127.0.0.1")
                        put("port", listenPort)
                        put("protocol", "socks")
                        val settings = optJSONObject("settings") ?: JSONObject().also { put("settings", it) }
                        settings.put("auth", "noauth")
                        settings.put("udp", true)
                    }
                }
            }
        }
        return defaultSocksInbound(listenPort)
    }

    private fun injectUpstreamChain(outbound: JSONObject, upstreamSocksPort: Int) {
        val streamSettings = outbound.optJSONObject("streamSettings") ?: JSONObject().also {
            outbound.put("streamSettings", it)
        }
        val sockopt = streamSettings.optJSONObject("sockopt") ?: JSONObject().also {
            streamSettings.put("sockopt", it)
        }
        sockopt.put("dialerProxy", "upstream-chain")
    }

    private fun buildUpstreamChainOutbound(upstreamSocksPort: Int): JSONObject = JSONObject().apply {
        put("tag", "upstream-chain")
        put("protocol", "socks")
        put(
            "settings",
            JSONObject().apply {
                put("address", "127.0.0.1")
                put("port", upstreamSocksPort)
            }
        )
    }

    private fun hasVisionFlow(outbound: JSONObject): Boolean {
        val settings = outbound.optJSONObject("settings") ?: return false
        val directFlow = settings.optString("flow").trim()
        if (directFlow.equals("xtls-rprx-vision", ignoreCase = true)) return true
        val vnextFlow = settings.optJSONArray("vnext")
            ?.optJSONObject(0)
            ?.optJSONArray("users")
            ?.optJSONObject(0)
            ?.optString("flow")
            ?.trim()
            .orEmpty()
        return vnextFlow.equals("xtls-rprx-vision", ignoreCase = true)
    }

    private fun defaultPolicy(
        bufferSizeKb: Int = DEFAULT_POLICY_BUFFER_SIZE_KB,
        connIdleSec: Int = DEFAULT_POLICY_CONN_IDLE_SEC
    ): JSONObject = JSONObject().apply {
        put(
            "levels",
            JSONObject().put(
                "0",
                JSONObject().apply {
                    put("bufferSize", bufferSizeKb)
                    put("handshake", DEFAULT_POLICY_HANDSHAKE_SEC)
                    put("connIdle", connIdleSec)
                    put("uplinkOnly", DEFAULT_POLICY_UPLINK_ONLY_SEC)
                    put("downlinkOnly", DEFAULT_POLICY_DOWNLINK_ONLY_SEC)
                }
            )
        )
    }

    private fun defaultDns(): JSONObject = JSONObject().apply {
        put("queryStrategy", DEFAULT_DNS_QUERY_STRATEGY)
        put("disableCache", false)
        put("serveStale", true)
    }

    private fun applyDefaultPacketEncoding(outbound: JSONObject) {
        val protocol = outbound.optString("protocol").trim().lowercase(Locale.US)
        if (protocol != "vless" && protocol != "vmess") return
        val settings = outbound.optJSONObject("settings") ?: return
        if (!settings.has("packetEncoding")) {
            settings.put("packetEncoding", DEFAULT_PACKET_ENCODING)
        }
    }

    private fun applyDefaultTlsFingerprint(outbound: JSONObject) {
        if (isHysteriaOutbound(outbound)) return
        val stream = outbound.optJSONObject("streamSettings") ?: return
        stream.optJSONObject("tlsSettings")?.let { tls ->
            if (tls.optString("fingerprint").trim().isEmpty()) {
                tls.put("fingerprint", DEFAULT_TLS_FINGERPRINT)
            }
        }
        stream.optJSONObject("realitySettings")?.let { reality ->
            if (reality.optString("fingerprint").trim().isEmpty()) {
                reality.put("fingerprint", DEFAULT_TLS_FINGERPRINT)
            }
        }
    }

    private fun applyConservativeTransportDefaults(
        outbound: JSONObject,
        isRawJson: Boolean = false,
        tcpKeepAliveIntervalSec: Int = DEFAULT_TCP_KEEP_ALIVE_INTERVAL_SEC,
        wsMuxConcurrency: Int = DEFAULT_WS_MUX_CONCURRENCY,
        xmuxMaxConcurrency: Int = DEFAULT_XMUX_MAX_CONCURRENCY
    ) {
        if (isHysteriaOutbound(outbound)) return
        val streamSettings = outbound.optJSONObject("streamSettings") ?: return
        val network = streamSettings.optString("network").trim().lowercase(Locale.US)
        val hasVision = hasVisionFlow(outbound)
        when (network) {
            "xhttp", "splithttp" -> {
                val xhttpSettings = streamSettings.optJSONObject("xhttpSettings") ?: JSONObject().also {
                    streamSettings.put("xhttpSettings", it)
                }
                val hasExtraXmux = xhttpSettings.optJSONObject("extra")?.has("xmux") == true
                if (!xhttpSettings.has("xmux") && !hasExtraXmux && !hasVision) {
                    xhttpSettings.put("xmux", defaultXhttpXmux(xmuxMaxConcurrency))
                }
            }
            "ws" -> {
                if (!isRawJson && !outbound.has("mux") && !hasVision) {
                    outbound.put("mux", defaultWsMux(wsMuxConcurrency))
                }
            }
        }
        val sockopt = streamSettings.optJSONObject("sockopt") ?: JSONObject().also {
            streamSettings.put("sockopt", it)
        }
        if (!sockopt.has("tcpKeepAliveInterval") && tcpKeepAliveIntervalSec > 0) {
            sockopt.put("tcpKeepAliveInterval", tcpKeepAliveIntervalSec)
        }
    }

    private fun defaultXhttpXmux(maxConcurrency: Int = DEFAULT_XMUX_MAX_CONCURRENCY): JSONObject = JSONObject().apply {
        put("maxConcurrency", maxConcurrency.coerceIn(1, 64))
        put("cMaxReuseTimes", DEFAULT_XMUX_C_MAX_REUSE_TIMES)
        put("hMaxRequestTimes", DEFAULT_XMUX_H_MAX_REQUEST_TIMES)
        put("hMaxReusableSecs", DEFAULT_XMUX_H_MAX_REUSABLE_SECS)
        put("hKeepAlivePeriod", DEFAULT_XMUX_H_KEEP_ALIVE_PERIOD)
    }

    private fun defaultWsMux(concurrency: Int = DEFAULT_WS_MUX_CONCURRENCY): JSONObject = JSONObject().apply {
        put("enabled", true)
        put("concurrency", concurrency.coerceIn(1, 64))
    }

    const val DEFAULT_DNS_QUERY_STRATEGY = "UseIP"
    const val DEFAULT_ROUTING_DOMAIN_STRATEGY = "IPIfNonMatch"
    const val DEFAULT_PACKET_ENCODING = "xudp"
    const val DEFAULT_TLS_FINGERPRINT = "chrome"
    const val DEFAULT_POLICY_BUFFER_SIZE_KB = 64
    const val DEFAULT_POLICY_HANDSHAKE_SEC = 6
    const val DEFAULT_POLICY_CONN_IDLE_SEC = 300
    const val DEFAULT_POLICY_UPLINK_ONLY_SEC = 2
    const val DEFAULT_POLICY_DOWNLINK_ONLY_SEC = 5
    const val DEFAULT_TCP_KEEP_ALIVE_INTERVAL_SEC = 45
    const val DEFAULT_XMUX_MAX_CONCURRENCY = 8
    const val DEFAULT_XMUX_C_MAX_REUSE_TIMES = 32
    const val DEFAULT_XMUX_H_MAX_REQUEST_TIMES = "600-900"
    const val DEFAULT_XMUX_H_MAX_REUSABLE_SECS = "1800-3000"
    const val DEFAULT_XMUX_H_KEEP_ALIVE_PERIOD = 30
    const val DEFAULT_WS_MUX_CONCURRENCY = 8

    private fun normalizeLogLevel(raw: String): String = when (raw.trim().lowercase(Locale.US)) {
        "trace", "debug" -> "debug"
        "info" -> "info"
        "error", "fatal" -> "error"
        "none", "off" -> "none"
        else -> "warning"
    }

    private fun applyTlsVerificationFromParams(tlsSettings: JSONObject, params: Map<String, String>) {
        val pinEntry = params.entries.firstOrNull {
            it.key.equals("pcs", ignoreCase = true) || it.key.equals("pinSHA256", ignoreCase = true)
        }
        val rawPin = pinEntry?.value?.trim().orEmpty()
        if (rawPin.isNotEmpty()) {
            val normalizedPin = normalizePinnedPeerCertSha256(rawPin, pinEntry!!.key)
            tlsSettings.put("pinnedPeerCertSha256", normalizedPin)
        }

        val rawVcn = params.entries
            .firstOrNull { it.key.equals("vcn", ignoreCase = true) }?.value?.trim().orEmpty()
        if (rawVcn.isNotEmpty()) {
            val normalizedVcn = rawVcn.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
            if (normalizedVcn.isNotEmpty()) {
                tlsSettings.put("verifyPeerCertByName", normalizedVcn)
            }
        }

        val insecureRequested = params.entries.any { (k, v) ->
            (k.equals("insecure", ignoreCase = true) || k.equals("allowInsecure", ignoreCase = true)) &&
                v.trim().lowercase(Locale.US) in setOf("1", "true", "yes")
        }
        val hasPinOrVcn = tlsSettings.optString("pinnedPeerCertSha256").trim().isNotEmpty() ||
            tlsSettings.optString("verifyPeerCertByName").trim().isNotEmpty()
        if (insecureRequested && !hasPinOrVcn) {
            throw IllegalArgumentException(
                "allowInsecure/insecure is removed in Xray-core v26.12.22; provide pcs/pinSHA256 (pinnedPeerCertSha256) or vcn (verifyPeerCertByName)"
            )
        }
        tlsSettings.remove("allowInsecure")
    }

    private fun normalizePinnedPeerCertSha256(rawPin: String, paramName: String): String {
        val pins = rawPin.split(",").map { part ->
            val stripped = part.trim()
                .removePrefix("sha256:")
                .removePrefix("SHA256:")
                .replace(":", "")
            require(stripped.length == 64 && stripped.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                "Parameter '$paramName' must be 32-byte (64-hex) SHA-256 (got invalid value)"
            }
            stripped.lowercase(Locale.US)
        }.filter { it.isNotEmpty() }
        require(pins.isNotEmpty()) { "Parameter '$paramName' is empty" }
        return pins.joinToString(",")
    }

    private fun sanitizeRawTlsSettings(outbound: JSONObject) {
        val tlsSettings = outbound.optJSONObject("streamSettings")?.optJSONObject("tlsSettings") ?: return
        if (!tlsSettings.has("allowInsecure")) return
        val rawValue = tlsSettings.opt("allowInsecure")
        val wasInsecure = when (rawValue) {
            is Boolean -> rawValue
            is Number -> rawValue.toInt() != 0
            is String -> rawValue.trim().lowercase(Locale.US) in setOf("1", "true", "yes")
            else -> false
        }
        tlsSettings.remove("allowInsecure")
        if (wasInsecure) {
            val hasPin = tlsSettings.optString("pinnedPeerCertSha256").trim().isNotEmpty()
            val hasVcn = tlsSettings.optString("verifyPeerCertByName").trim().isNotEmpty()
            if (!hasPin && !hasVcn) {
                throw IllegalArgumentException(
                    "Raw JSON tlsSettings.allowInsecure=true is removed in Xray-core v26.12.22; provide pinnedPeerCertSha256 or verifyPeerCertByName"
                )
            }
        }
    }

    private val SUPPORTED_SECURITIES = setOf("none", "tls", "reality")
    private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    private fun resolveAndValidatePort(uri: URI, defaultPort: Int, protocol: String): Int {
        val rawPort = uri.port
        val port = if (rawPort == -1) defaultPort else rawPort
        validatePort(port, protocol)
        return port
    }

    internal fun validatePort(port: Int, protocol: String) {
        if (port !in 1..65535) {
            throw IllegalArgumentException("$protocol URI invalid port: $port (must be 1..65535)")
        }
    }

    internal fun requireValidUuid(uuid: String, protocol: String) {
        if (uuid.isEmpty()) {
            throw IllegalArgumentException("$protocol URI missing UUID")
        }
        if (!UUID_REGEX.matches(uuid)) {
            throw IllegalArgumentException("$protocol URI invalid UUID: $uuid")
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        for (pair in rawQuery.split("&")) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            if (idx < 0) {
                map[percentDecode(pair)] = ""
            } else {
                val key = percentDecode(pair.substring(0, idx))
                val value = percentDecode(pair.substring(idx + 1))
                map[key] = value
            }
        }
        return map
    }

    /**
     * RFC 3986 percent-decoding ONLY:
     * - Converts `%XX` UTF-8 byte sequences once (never double-decodes `%252B` -> `+`).
     * - Preserves literal `+` as `+` (never converts `+` to space like `URLDecoder.decode`).
     */
    internal fun percentDecode(input: String): String {
        if ('%' !in input) return input
        val bytes = input.toByteArray(Charsets.UTF_8)
        val out = ByteArray(bytes.size)
        var i = 0
        var o = 0
        while (i < bytes.size) {
            val b = bytes[i]
            if (b == '%'.code.toByte() && i + 2 < bytes.size) {
                val hi = hexDigit(bytes[i + 1])
                val lo = hexDigit(bytes[i + 2])
                if (hi >= 0 && lo >= 0) {
                    out[o++] = ((hi shl 4) or lo).toByte()
                    i += 3
                    continue
                }
            }
            out[o++] = b
            i++
        }
        return String(out, 0, o, Charsets.UTF_8)
    }

    private fun hexDigit(b: Byte): Int {
        val c = b.toInt() and 0xFF
        return when (c) {
            in '0'.code..'9'.code -> c - '0'.code
            in 'a'.code..'f'.code -> c - 'a'.code + 10
            in 'A'.code..'F'.code -> c - 'A'.code + 10
            else -> -1
        }
    }

    private fun decodeBase64Flexible(raw: String): String {
        val clean = raw.trim().replace('-', '+').replace('_', '/')
        val bytes = Base64.getDecoder().decode(padBase64(clean))
        return String(bytes, Charsets.UTF_8)
    }

    private fun padBase64(s: String): String {
        val rem = s.length % 4
        return if (rem == 0) s else s + "=".repeat(4 - rem)
    }
}

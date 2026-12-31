package io.aethervpn.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.Base64

data class ParsedSingBoxProfile(
    val name: String,
    val protocol: String,
    val isFullConfig: Boolean,
    val outboundOrFullJson: JSONObject,
    val tlsFragmentEnabled: Boolean = false,
    val tlsFragmentFallbackDelay: String = "500ms",
    val utlsEnabled: Boolean = false,
    val utlsFingerprint: String = "chrome",
    val echEnabled: Boolean = false,
    val echConfig: String = ""
)

data class BulkSingBoxParseResult(
    val parsedItems: List<Pair<String, ParsedSingBoxProfile>>,
    val skippedCount: Int,
    val firstError: String? = null
)

/**
 * Universal URI & JSON parser for SagerNet/sing-box.
 *
 * Supports:
 * - `vless://` (Reality, Vision, WS, gRPC, HTTPUpgrade, TLS)
 * - `vmess://` (base64 JSON)
 * - `trojan://`
 * - `ss://` (SIP002 & legacy base64)
 * - `hy2://`, `hysteria2://`, `hysteria://`
 * - `wireguard://`, `wg://`
 * - `socks://`, `socks5://`, `http://`, `https://`
 * - Raw `sing-box` JSON (either full config or single outbound object)
 */
object SingBoxConfigParser {

    fun parse(rawInput: String, customName: String? = null): Result<ParsedSingBoxProfile> = runCatching {
        val trimmed = rawInput.trim()
        require(trimmed.isNotEmpty()) { "Profile input cannot be empty" }

        if (trimmed.startsWith("{")) {
            return@runCatching parseRawJson(trimmed, customName)
        }

        val scheme = trimmed.substringBefore("://", "").lowercase()
        require(scheme.isNotEmpty()) { "Unsupported format: expected URI scheme or JSON object" }

        when (scheme) {
            "vless" -> parseVless(trimmed, customName)
            "vmess" -> parseVmess(trimmed, customName)
            "trojan" -> parseTrojan(trimmed, customName)
            "ss" -> parseShadowsocks(trimmed, customName)
            "hy2", "hysteria2" -> parseHysteria2(trimmed, customName)
            "tuic" -> throw IllegalArgumentException("Unsupported protocol: TUIC (tuic://) is not supported by Xray-core v26.12.22")
            "hysteria" -> throw IllegalArgumentException("Unsupported protocol: Hysteria v1 (hysteria://) is not supported by Xray-core v26.12.22")
            "wireguard", "wg" -> throw IllegalArgumentException("Unsupported protocol: WireGuard ($scheme://) is not supported by Xray-core v26.12.22")
            "ssh" -> throw IllegalArgumentException("Unsupported protocol: SSH (ssh://) is not supported by Xray-core v26.12.22")
            "socks", "socks5" -> throw IllegalArgumentException("Unsupported protocol: SOCKS ($scheme://) is not supported by Xray-core v26.12.22")
            "http", "https" -> throw IllegalArgumentException("Unsupported protocol: HTTP ($scheme://) is not supported by Xray-core v26.12.22")
            else -> throw IllegalArgumentException("Unsupported protocol scheme: $scheme://")
        }
    }

    fun detectProtocolBadge(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.startsWith("{")) return "JSON"
        val nonEmptyLines = trimmed.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }
        if (nonEmptyLines.size > 1) return "${nonEmptyLines.size} LINES"
        return when (trimmed.substringBefore("://", "").lowercase()) {
            "vless" -> "VLESS"
            "vmess" -> "VMess"
            "trojan" -> "Trojan"
            "ss" -> "SS"
            "hy2", "hysteria2" -> "HY2"
            "tuic", "hysteria", "wireguard", "wg", "ssh", "socks", "socks5", "http", "https" -> "UNSUPPORTED"
            else -> "RAW"
        }
    }

    fun parseBulk(rawInput: String, customName: String? = null): BulkSingBoxParseResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return BulkSingBoxParseResult(emptyList(), 0)
        if (trimmed.startsWith("{")) {
            val single = parse(trimmed, customName)
            return if (single.isSuccess) {
                BulkSingBoxParseResult(listOf(trimmed to single.getOrThrow()), 0)
            } else {
                BulkSingBoxParseResult(emptyList(), 1, firstError = single.exceptionOrNull()?.message)
            }
        }
        val lines = extractUniqueLines(trimmed)
        if (lines.isEmpty()) return BulkSingBoxParseResult(emptyList(), 0)

        val valid = ArrayList<Pair<String, ParsedSingBoxProfile>>(lines.size)
        var skipped = 0
        var firstError: String? = null
        val useCustomName = if (lines.size == 1) customName else null
        for (i in lines.indices) {
            val line = lines[i]
            val parsed = parse(line, useCustomName)
            if (parsed.isSuccess) {
                valid.add(line to parsed.getOrThrow())
            } else {
                if (firstError == null) firstError = parsed.exceptionOrNull()?.message
                skipped++
            }
        }
        return BulkSingBoxParseResult(valid, skipped, firstError = firstError)
    }

    /**
     * Parallelized bulk parser on [Dispatchers.Default] for large subscriptions/pastes (1,500+ configs).
     * Deduplicates raw lines in O(1) via [HashSet] before parsing chunks concurrently.
     */
    suspend fun parseBulkParallel(
        rawInput: String,
        customName: String? = null
    ): BulkSingBoxParseResult = withContext(Dispatchers.Default) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return@withContext BulkSingBoxParseResult(emptyList(), 0)
        if (trimmed.startsWith("{")) {
            val single = parse(trimmed, customName)
            return@withContext if (single.isSuccess) {
                BulkSingBoxParseResult(listOf(trimmed to single.getOrThrow()), 0)
            } else {
                BulkSingBoxParseResult(emptyList(), 1, firstError = single.exceptionOrNull()?.message)
            }
        }

        val lines = extractUniqueLines(trimmed)
        if (lines.isEmpty()) return@withContext BulkSingBoxParseResult(emptyList(), 0)
        if (lines.size < 64) {
            val valid = ArrayList<Pair<String, ParsedSingBoxProfile>>(lines.size)
            var skipped = 0
            var firstError: String? = null
            val useCustomName = if (lines.size == 1) customName else null
            for (line in lines) {
                val parsed = parse(line, useCustomName)
                if (parsed.isSuccess) {
                    valid.add(line to parsed.getOrThrow())
                } else {
                    if (firstError == null) firstError = parsed.exceptionOrNull()?.message
                    skipped++
                }
            }
            return@withContext BulkSingBoxParseResult(valid, skipped, firstError = firstError)
        }

        val parallelism = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
        val chunkSize = ((lines.size + parallelism - 1) / parallelism).coerceAtLeast(32)
        val chunkResults = coroutineScope {
            lines.chunked(chunkSize).map { chunk ->
                async(Dispatchers.Default) {
                    val localValid = ArrayList<Pair<String, ParsedSingBoxProfile>>(chunk.size)
                    var localSkipped = 0
                    var localFirstError: String? = null
                    for (line in chunk) {
                        val parsed = parse(line, null)
                        if (parsed.isSuccess) {
                            localValid.add(line to parsed.getOrThrow())
                        } else {
                            if (localFirstError == null) localFirstError = parsed.exceptionOrNull()?.message
                            localSkipped++
                        }
                    }
                    Triple(localValid, localSkipped, localFirstError)
                }
            }.awaitAll()
        }

        val merged = ArrayList<Pair<String, ParsedSingBoxProfile>>(lines.size)
        var totalSkipped = 0
        var firstError: String? = null
        for ((chunkValid, chunkSkipped, chunkErr) in chunkResults) {
            merged.addAll(chunkValid)
            totalSkipped += chunkSkipped
            if (firstError == null && chunkErr != null) firstError = chunkErr
        }
        BulkSingBoxParseResult(merged, totalSkipped, firstError = firstError)
    }

    private fun extractUniqueLines(trimmedInput: String): ArrayList<String> {
        val seen = HashSet<String>(256)
        val result = ArrayList<String>(256)
        val len = trimmedInput.length
        var start = 0
        while (start < len) {
            var end = trimmedInput.indexOf('\n', start)
            if (end < 0) end = len
            val rawLine = trimmedInput.substring(start, end).trim()
            if (rawLine.isNotEmpty() && !rawLine.startsWith("#") && !rawLine.startsWith("//")) {
                if (seen.add(rawLine)) {
                    result.add(rawLine)
                }
            }
            start = end + 1
        }
        return result
    }

    /**
     * Parses a remote subscription payload that may be either plain multi-line URIs/JSON
     * or a Base64-encoded (standard or URL-safe) multi-line URI list.
     */
    fun parseSubscriptionPayload(rawPayload: String): BulkSingBoxParseResult {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return BulkSingBoxParseResult(emptyList(), 0)

        val direct = parseBulk(trimmed)
        if (direct.parsedItems.isNotEmpty() || trimmed.startsWith("{") || trimmed.contains("://")) {
            return direct
        }

        val compact = trimmed.replace(Regex("\\s+"), "")
        val decoded = runCatching { decodeBase64String(compact) }.getOrNull()?.trim().orEmpty()
        if (decoded.isEmpty()) return direct

        return parseBulk(decoded)
    }

    suspend fun parseSubscriptionPayloadParallel(rawPayload: String): BulkSingBoxParseResult {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return BulkSingBoxParseResult(emptyList(), 0)

        val direct = parseBulkParallel(trimmed)
        if (direct.parsedItems.isNotEmpty() || trimmed.startsWith("{") || trimmed.contains("://")) {
            return direct
        }

        val compact = withContext(Dispatchers.Default) { trimmed.replace(Regex("\\s+"), "") }
        val decoded = withContext(Dispatchers.Default) {
            runCatching { decodeBase64String(compact) }.getOrNull()?.trim().orEmpty()
        }
        if (decoded.isEmpty()) return direct

        return parseBulkParallel(decoded)
    }

    fun extractServerPreview(rawUriOrJson: String): String {
        val parsed = parse(rawUriOrJson).getOrNull() ?: return "Invalid config"
        if (!parsed.isFullConfig) {
            val host = parsed.outboundOrFullJson.optString("server").trim()
            val port = parsed.outboundOrFullJson.optInt("server_port", 0)
            return when {
                host.isNotBlank() && port > 0 -> "$host:$port"
                host.isNotBlank() -> host
                else -> parsed.protocol
            }
        }
        val outbounds = parsed.outboundOrFullJson.optJSONArray("outbounds")
        if (outbounds != null) {
            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                if (ob.optString("type").lowercase() !in SYSTEM_OUTBOUND_TYPES) {
                    val host = ob.optString("server").trim()
                    val port = ob.optInt("server_port", 0)
                    if (host.isNotBlank() && port > 0) return "$host:$port"
                    if (host.isNotBlank()) return host
                }
            }
        }
        return "Full JSON config"
    }

    internal fun normalizeShadowsocksMethod(rawMethod: String): String {
        val normalized = rawMethod.trim().lowercase()
        return when (normalized) {
            "chacha20-poly1305", "xchacha20-poly1305" -> "chacha20-ietf-poly1305"
            else -> normalized
        }
    }

    fun formatOutboundDescriptor(rawUriOrJson: String, fallbackProtocol: String = "xray"): String {
        val parsed = parse(rawUriOrJson).getOrNull()
            ?: return fallbackProtocol.trim().ifBlank { "xray" }.lowercase()
        val target = if (parsed.isFullConfig) {
            val outbounds = parsed.outboundOrFullJson.optJSONArray("outbounds")
            var chosen: JSONObject? = null
            if (outbounds != null) {
                for (i in 0 until outbounds.length()) {
                    val ob = outbounds.optJSONObject(i) ?: continue
                    val t = ob.optString("type").lowercase()
                    if (ob.optString("tag") == "proxy" || (t.isNotBlank() && t !in SYSTEM_OUTBOUND_TYPES && ob.optString("tag") != UPSTREAM_SOCKS_TAG)) {
                        chosen = ob
                        break
                    }
                }
            }
            chosen ?: return parsed.protocol.lowercase()
        } else {
            parsed.outboundOrFullJson
        }

        val proto = target.optString("type", parsed.protocol).lowercase().ifBlank { parsed.protocol.lowercase() }
        val transportType = target.optJSONObject("transport")?.optString("type")?.trim()?.lowercase().orEmpty()
        val transport = when {
            transportType.isNotBlank() -> transportType
            proto in setOf("hysteria", "hysteria2", "tuic", "wireguard") -> "udp"
            else -> "tcp"
        }
        val tlsObj = target.optJSONObject("tls")
        val tls = if (tlsObj?.optBoolean("enabled", false) == true) {
            val isReality = tlsObj.optJSONObject("reality")?.optBoolean("enabled", false) == true
            if (isReality) "reality" else "tls"
        } else {
            null
        }
        val details = if (tls != null) "$transport+$tls" else transport
        return "$proto ($details)"
    }

    /**
     * Formats a sleek, human-readable protocol + transport + security badge for profile cards,
     * e.g. `VLESS • WS + TLS`, `VLESS • TCP + Reality`, `VMess • WS + TLS`,
     * `Trojan • gRPC + TLS`, `SS • TCP`.
     */
    fun formatRichProtocolBadge(rawUriOrJson: String, fallbackProtocol: String = "RAW"): String {
        val parsed = parse(rawUriOrJson).getOrNull()
            ?: return fallbackProtocol.trim().ifBlank { "RAW" }
        val target = if (parsed.isFullConfig) {
            val outbounds = parsed.outboundOrFullJson.optJSONArray("outbounds")
            var chosen: JSONObject? = null
            if (outbounds != null) {
                for (i in 0 until outbounds.length()) {
                    val ob = outbounds.optJSONObject(i) ?: continue
                    val t = ob.optString("type").lowercase()
                    if (ob.optString("tag") == "proxy" || (t.isNotBlank() && t !in SYSTEM_OUTBOUND_TYPES && ob.optString("tag") != UPSTREAM_SOCKS_TAG)) {
                        chosen = ob
                        break
                    }
                }
            }
            chosen ?: return parsed.protocol
        } else {
            parsed.outboundOrFullJson
        }

        val rawProto = target.optString("type", parsed.protocol).lowercase().ifBlank { parsed.protocol.lowercase() }
        val protoLabel = when (rawProto) {
            "vless" -> "VLESS"
            "vmess" -> "VMess"
            "trojan" -> "Trojan"
            "shadowsocks", "ss" -> "SS"
            "hysteria2", "hy2" -> "HY2"
            "hysteria" -> "HY"
            "wireguard", "wg" -> "WG"
            "tuic" -> "TUIC"
            "socks", "socks5" -> "SOCKS5"
            "http" -> "HTTP"
            "ssh" -> "SSH"
            else -> parsed.protocol.ifBlank { rawProto.uppercase() }
        }

        val transportType = target.optJSONObject("transport")?.optString("type")?.trim()?.lowercase().orEmpty()
        val transportLabel = when {
            transportType == "ws" -> "WS"
            transportType == "grpc" -> "gRPC"
            transportType == "httpupgrade" -> "HTTPUpgrade"
            transportType == "http" || transportType == "h2" -> "H2"
            transportType == "quic" -> "QUIC"
            transportType.isNotBlank() -> transportType.uppercase()
            rawProto in setOf("hysteria", "hysteria2", "tuic", "wireguard") -> "UDP"
            else -> "TCP"
        }

        val tlsObj = target.optJSONObject("tls")
        val tlsLabel = if (tlsObj?.optBoolean("enabled", false) == true) {
            val isReality = tlsObj.optJSONObject("reality")?.optBoolean("enabled", false) == true
            if (isReality) "Reality" else "TLS"
        } else {
            null
        }

        return if (tlsLabel != null) {
            "$protoLabel • $transportLabel + $tlsLabel"
        } else {
            "$protoLabel • $transportLabel"
        }
    }

    /**
     * Generates the exact pretty-printed (2-space indented) Sing-box runtime JSON
     * reflecting the current [VpnConfig] (DNS, TLS Fragment, multiplex, etc.).
     */
    fun exportPrettyRuntimeConfig(
        rawUriOrJson: String,
        config: VpnConfig = VpnConfig(),
        dialDesync: DialDesyncConfig? = null
    ): Result<String> = XrayConfigBuilder.exportPrettyRuntimeConfig(
        rawUriOrJson = rawUriOrJson,
        config = config,
        dialDesync = dialDesync
    )

    private val KNOWN_COUNTRY_CODES = setOf(
        "AE", "AR", "AT", "AU", "BE", "BG", "BR", "CA", "CH", "CL", "CN", "CZ",
        "DE", "DK", "EE", "ES", "FI", "FR", "GB", "GR", "HK", "HU", "ID", "IE",
        "IL", "IN", "IR", "IS", "IT", "JP", "KR", "KZ", "LT", "LU", "LV", "MD",
        "MX", "MY", "NL", "NO", "NZ", "PH", "PL", "PT", "RO", "RS", "RU", "SA",
        "SE", "SG", "SK", "TH", "TR", "TW", "UA", "UK", "US", "VN", "ZA"
    )

    private val COUNTRY_NAME_TO_CODE = listOf(
        "germany" to "DE",
        "frankfurt" to "DE",
        "netherlands" to "NL",
        "amsterdam" to "NL",
        "holland" to "NL",
        "united states" to "US",
        "america" to "US",
        "usa" to "US",
        "united kingdom" to "GB",
        "london" to "GB",
        "britain" to "GB",
        "singapore" to "SG",
        "japan" to "JP",
        "tokyo" to "JP",
        "france" to "FR",
        "paris" to "FR",
        "finland" to "FI",
        "helsinki" to "FI",
        "canada" to "CA",
        "toronto" to "CA",
        "turkey" to "TR",
        "istanbul" to "TR",
        "sweden" to "SE",
        "stockholm" to "SE",
        "switzerland" to "CH",
        "zurich" to "CH",
        "poland" to "PL",
        "hong kong" to "HK",
        "korea" to "KR",
        "seoul" to "KR",
        "australia" to "AU",
        "sydney" to "AU",
        "india" to "IN",
        "dubai" to "AE",
        "emirates" to "AE",
        "uae" to "AE",
        "austria" to "AT",
        "vienna" to "AT",
        "italy" to "IT",
        "spain" to "ES",
        "norway" to "NO",
        "romania" to "RO",
        "russia" to "RU",
        "iran" to "IR"
    )

    fun countryCodeToFlagEmoji(rawCode: String): String =
        HomeTelemetry.countryCodeToFlagEmoji(rawCode)

    /**
     * Extracts a compact country badge (e.g. `🇩🇪 DE`) from [lastCountry],
     * [name] flag emojis / country tags / city names, or server host ccTLD.
     */
    fun extractCountryBadge(
        name: String,
        lastCountry: String? = null,
        serverPreview: String = ""
    ): String? {
        // 1. Live trace colo/country if 2-letter ISO
        val traced = lastCountry?.trim()?.uppercase()
        if (traced != null && traced.length == 2 && traced in KNOWN_COUNTRY_CODES) {
            val iso = if (traced == "UK") "GB" else traced
            val flag = countryCodeToFlagEmoji(iso)
            return if (flag.isNotEmpty()) "$flag $iso" else iso
        }

        // 2. Regional indicator flag emoji in profile name
        var i = 0
        while (i < name.length) {
            val cp1 = Character.codePointAt(name, i)
            val c1Len = Character.charCount(cp1)
            if (cp1 in 0x1F1E6..0x1F1FF && i + c1Len < name.length) {
                val cp2 = Character.codePointAt(name, i + c1Len)
                if (cp2 in 0x1F1E6..0x1F1FF) {
                    val ch1 = ('A'.code + (cp1 - 0x1F1E6)).toChar()
                    val ch2 = ('A'.code + (cp2 - 0x1F1E6)).toChar()
                    val iso = "$ch1$ch2"
                    val flag = countryCodeToFlagEmoji(iso)
                    return if (flag.isNotEmpty()) "$flag $iso" else iso
                }
            }
            i += c1Len
        }

        // 3. Country/city keyword in name
        val lowerName = name.lowercase()
        for ((keyword, code) in COUNTRY_NAME_TO_CODE) {
            if (lowerName.contains(keyword)) {
                val flag = countryCodeToFlagEmoji(code)
                return if (flag.isNotEmpty()) "$flag $code" else code
            }
        }

        // 4. Delimited 2-letter ISO code in name (e.g. [DE], (US), DE-01, FR 1)
        val tokenRegex = Regex("(?:^|[\\s\\[\\(\\-_|•])([A-Z]{2})(?=$|[\\s\\]\\)\\-_:|•0-9])")
        for (match in tokenRegex.findAll(name.uppercase())) {
            val code = match.groupValues[1]
            if (code in KNOWN_COUNTRY_CODES) {
                val iso = if (code == "UK") "GB" else code
                val flag = countryCodeToFlagEmoji(iso)
                return if (flag.isNotEmpty()) "$flag $iso" else iso
            }
        }

        // 5. Server host ccTLD (skip generic TLDs)
        val host = serverPreview.substringBeforeLast(":").trim().lowercase()
        val tld = host.substringAfterLast(".", "").uppercase()
        if (tld.length == 2 && tld in KNOWN_COUNTRY_CODES) {
            val iso = if (tld == "UK") "GB" else tld
            val flag = countryCodeToFlagEmoji(iso)
            return if (flag.isNotEmpty()) "$flag $iso" else iso
        }

        return null
    }

    private const val UPSTREAM_SOCKS_TAG = "upstream-socks"
    private val SYSTEM_OUTBOUND_TYPES = setOf("direct", "block", "dns", "selector", "urltest")
    private val QUIC_OUTBOUND_TYPES = setOf("hysteria2", "hy2", "tuic")

    fun isQuicOutbound(rawUriOrJson: String, fallbackProtocol: String = ""): Boolean {
        val parsed = parse(rawUriOrJson).getOrNull()
        if (parsed != null) {
            if (!parsed.isFullConfig) {
                val type = parsed.outboundOrFullJson.optString("type").trim().lowercase()
                if (type in QUIC_OUTBOUND_TYPES) return true
            } else {
                val outbounds = parsed.outboundOrFullJson.optJSONArray("outbounds")
                val finalTag = parsed.outboundOrFullJson.optJSONObject("route")
                    ?.optString("final")
                    ?.takeIf { it.isNotBlank() }
                if (outbounds != null) {
                    for (i in 0 until outbounds.length()) {
                        val ob = outbounds.optJSONObject(i) ?: continue
                        val tag = ob.optString("tag")
                        val type = ob.optString("type").trim().lowercase()
                        if (type in SYSTEM_OUTBOUND_TYPES) continue
                        if (finalTag == null || tag == finalTag) {
                            return type in QUIC_OUTBOUND_TYPES
                        }
                    }
                }
            }
        }
        return fallbackProtocol.trim().lowercase() in QUIC_OUTBOUND_TYPES
    }

    private fun parseRawJson(trimmed: String, customName: String?): ParsedSingBoxProfile {
        val obj = JSONObject(trimmed)
        val hasOutbounds = obj.has("outbounds") && obj.optJSONArray("outbounds") != null
        val hasType = obj.optString("type").isNotBlank()
        require(hasOutbounds || hasType) {
            "JSON must be a valid sing-box config (with 'outbounds') or an outbound object (with 'type')"
        }
        val detectedName = customName?.takeIf { it.isNotBlank() }
            ?: obj.optString("tag").takeIf { it.isNotBlank() }
            ?: "Xray JSON"
        return ParsedSingBoxProfile(
            name = detectedName,
            protocol = "JSON",
            isFullConfig = hasOutbounds,
            outboundOrFullJson = obj
        )
    }

    private fun parseVless(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val uuid = urlDecode(uri.rawUserInfo.orEmpty()).trim()
        XrayConfigBuilder.requireValidUuid(uuid, "VLESS")
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("VLESS URI missing host")
        val port = if (uri.port == -1) 443 else uri.port
        XrayConfigBuilder.validatePort(port, "VLESS")
        val params = parseQueryParams(uri.rawQuery)
        val name = resolveName(customName, uri.rawFragment, "VLESS $host:$port")

        val outbound = JSONObject().apply {
            put("type", "vless")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            params["flow"]?.takeIf { it.isNotBlank() }?.let { put("flow", it) }
            put("packet_encoding", params["packetEncoding"]?.takeIf { it.isNotBlank() } ?: "xudp")

            buildTlsObject(params, defaultSni = host, forceTls = false)?.let { put("tls", it) }
            buildTransportObject(params)?.let { put("transport", it) }
        }

        val tlsParams = extractTlsAntiCensorshipParams(params)
        return ParsedSingBoxProfile(
            name = name,
            protocol = "VLESS",
            isFullConfig = false,
            outboundOrFullJson = outbound,
            tlsFragmentEnabled = tlsParams.tlsFragmentEnabled,
            tlsFragmentFallbackDelay = tlsParams.tlsFragmentFallbackDelay,
            utlsEnabled = tlsParams.utlsEnabled,
            utlsFingerprint = tlsParams.utlsFingerprint,
            echEnabled = tlsParams.echEnabled,
            echConfig = tlsParams.echConfig
        )
    }

    private fun parseVmess(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val encoded = uriStr.removePrefix("vmess://").substringBefore("#").trim()
        require(encoded.isNotBlank()) { "VMess URI missing payload" }
        val jsonStr = decodeBase64String(encoded)
        val v = JSONObject(jsonStr)

        val host = v.optString("add").trim()
        require(host.isNotBlank()) { "VMess JSON missing 'add' server" }
        val port = v.opt("port")?.toString()?.trim()?.toIntOrNull()
            ?: throw IllegalArgumentException("VMess JSON missing valid 'port'")
        XrayConfigBuilder.validatePort(port, "VMess")
        val uuid = v.optString("id").trim()
        XrayConfigBuilder.requireValidUuid(uuid, "VMess")

        val ps = v.optString("ps").trim()
        val name = customName?.takeIf { it.isNotBlank() } ?: ps.ifBlank { "VMess $host:$port" }

        val params = mutableMapOf<String, String>()
        v.optString("net").takeIf { it.isNotBlank() }?.let { params["type"] = it }
        v.optString("host").takeIf { it.isNotBlank() }?.let { params["host"] = it }
        v.optString("path").takeIf { it.isNotBlank() }?.let { params["path"] = it }
        v.optString("tls").takeIf { it.isNotBlank() }?.let { params["security"] = it }
        v.optString("sni").takeIf { it.isNotBlank() }?.let { params["sni"] = it }
        v.optString("alpn").takeIf { it.isNotBlank() }?.let { params["alpn"] = it }
        v.optString("fp").takeIf { it.isNotBlank() }?.let { params["fp"] = it }
        v.optString("ech").takeIf { it.isNotBlank() }?.let { params["ech"] = it }
        v.optString("fragment").takeIf { it.isNotBlank() }?.let { params["fragment"] = it }

        val outbound = JSONObject().apply {
            put("type", "vmess")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            put("security", v.optString("scy").ifBlank { "auto" })
            put("alter_id", v.opt("aid")?.toString()?.toIntOrNull() ?: 0)

            buildTlsObject(params, defaultSni = v.optString("sni").ifBlank { host }, forceTls = false)
                ?.let { put("tls", it) }
            buildTransportObject(params)?.let { put("transport", it) }
        }

        val tlsParams = extractTlsAntiCensorshipParams(params)
        return ParsedSingBoxProfile(
            name = name,
            protocol = "VMess",
            isFullConfig = false,
            outboundOrFullJson = outbound,
            tlsFragmentEnabled = tlsParams.tlsFragmentEnabled,
            tlsFragmentFallbackDelay = tlsParams.tlsFragmentFallbackDelay,
            utlsEnabled = tlsParams.utlsEnabled,
            utlsFingerprint = tlsParams.utlsFingerprint,
            echEnabled = tlsParams.echEnabled,
            echConfig = tlsParams.echConfig
        )
    }

    private fun parseTrojan(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val password = urlDecode(uri.rawUserInfo.orEmpty())
        require(password.isNotEmpty()) { "Trojan URI missing password" }
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Trojan URI missing host")
        val port = if (uri.port == -1) 443 else uri.port
        XrayConfigBuilder.validatePort(port, "Trojan")
        val params = parseQueryParams(uri.rawQuery)
        val name = resolveName(customName, uri.rawFragment, "Trojan $host:$port")

        val outbound = JSONObject().apply {
            put("type", "trojan")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("password", password)

            val security = params["security"]?.lowercase()
            if (security != "none") {
                buildTlsObject(params, defaultSni = host, forceTls = true)?.let { put("tls", it) }
            }
            buildTransportObject(params)?.let { put("transport", it) }
        }

        val tlsParams = extractTlsAntiCensorshipParams(params)
        return ParsedSingBoxProfile(
            name = name,
            protocol = "Trojan",
            isFullConfig = false,
            outboundOrFullJson = outbound,
            tlsFragmentEnabled = tlsParams.tlsFragmentEnabled,
            tlsFragmentFallbackDelay = tlsParams.tlsFragmentFallbackDelay,
            utlsEnabled = tlsParams.utlsEnabled,
            utlsFingerprint = tlsParams.utlsFingerprint,
            echEnabled = tlsParams.echEnabled,
            echConfig = tlsParams.echConfig
        )
    }

    private fun parseShadowsocks(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val withoutScheme = uriStr.removePrefix("ss://")
        val fragment = withoutScheme.substringAfter("#", "").takeIf { withoutScheme.contains("#") }
        val mainPart = withoutScheme.substringBefore("#")
        val queryPart = mainPart.substringAfter("?", "").takeIf { mainPart.contains("?") }
        val authorityAndUser = mainPart.substringBefore("?")

        val method: String
        val password: String
        val host: String
        val port: Int

        if (authorityAndUser.contains("@")) {
            val userInfoRaw = authorityAndUser.substringBeforeLast("@")
            val hostPortRaw = authorityAndUser.substringAfterLast("@").substringBefore("/")
            val decodedUser = if (userInfoRaw.contains(":")) {
                urlDecode(userInfoRaw)
            } else {
                decodeBase64String(userInfoRaw)
            }
            require(decodedUser.contains(":")) { "Shadowsocks userinfo must be method:password" }
            method = decodedUser.substringBefore(":")
            password = decodedUser.substringAfter(":")

            val hp = parseHostPort(hostPortRaw, defaultPort = 8388)
            host = hp.first
            port = hp.second
            XrayConfigBuilder.validatePort(port, "Shadowsocks")
        } else {
            val decoded = decodeBase64String(authorityAndUser.substringBefore("/"))
            require(decoded.contains("@") && decoded.contains(":")) { "Invalid legacy Shadowsocks URI" }
            val userPart = decoded.substringBeforeLast("@")
            val hostPortRaw = decoded.substringAfterLast("@").substringBefore("/")
            method = userPart.substringBefore(":")
            password = userPart.substringAfter(":")
            val hp = parseHostPort(hostPortRaw, defaultPort = 8388)
            host = hp.first
            port = hp.second
            XrayConfigBuilder.validatePort(port, "Shadowsocks")
        }

        val normalizedMethod = normalizeShadowsocksMethod(method)
        val name = resolveName(customName, fragment, "SS $host:$port")
        val outbound = JSONObject().apply {
            put("type", "shadowsocks")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("method", normalizedMethod)
            put("password", password)
        }
        if (!queryPart.isNullOrBlank()) {
            val params = parseQueryParams(queryPart)
            params.entries.firstOrNull { it.key.equals("plugin", ignoreCase = true) }
                ?.value?.trim()?.takeIf { it.isNotEmpty() }?.let { pluginStr ->
                    val pluginName = pluginStr.substringBefore(';').trim()
                    throw IllegalArgumentException(
                        "Shadowsocks parameter 'plugin' ($pluginName) is not supported in Xray-core v26.12.22"
                    )
                }
        }

        return ParsedSingBoxProfile(name = name, protocol = "SS", isFullConfig = false, outboundOrFullJson = outbound)
    }

    private fun parseHysteria2(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val password = urlDecode(uri.rawUserInfo.orEmpty())
        require(password.isNotEmpty()) { "Hysteria2 URI missing password/auth" }
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Hysteria2 URI missing host")
        val port = if (uri.port == -1) 443 else uri.port
        XrayConfigBuilder.validatePort(port, "Hysteria2")
        val params = parseQueryParams(uri.rawQuery)
        val name = resolveName(customName, uri.rawFragment, "HY2 $host:$port")

        val outbound = JSONObject().apply {
            put("type", "hysteria2")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("password", password)
            params["upmbps"]?.toIntOrNull()?.let { put("up_mbps", it) }
            params["downmbps"]?.toIntOrNull()?.let { put("down_mbps", it) }

            val obfsType = params["obfs"]?.takeIf { it.isNotBlank() && it != "none" }
            val obfsPassword = params["obfs-password"]
            if (obfsType != null) {
                put("obfs", JSONObject().apply {
                    put("type", obfsType)
                    if (!obfsPassword.isNullOrBlank()) put("password", obfsPassword)
                })
            }

            put("tls", JSONObject().apply {
                put("enabled", true)
                put("server_name", params["sni"]?.takeIf { it.isNotBlank() } ?: host)
                put("insecure", isTruthy(params["insecure"]) || isTruthy(params["allowInsecure"]))
                params["alpn"]?.takeIf { it.isNotBlank() }?.let { alpn ->
                    put("alpn", JSONArray(alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }))
                }
            })
        }

        val tlsParams = extractTlsAntiCensorshipParams(params)
        return ParsedSingBoxProfile(
            name = name,
            protocol = "HY2",
            isFullConfig = false,
            outboundOrFullJson = outbound,
            tlsFragmentEnabled = tlsParams.tlsFragmentEnabled,
            tlsFragmentFallbackDelay = tlsParams.tlsFragmentFallbackDelay,
            utlsEnabled = tlsParams.utlsEnabled,
            utlsFingerprint = tlsParams.utlsFingerprint,
            echEnabled = tlsParams.echEnabled,
            echConfig = tlsParams.echConfig
        )
    }

    private fun parseHysteria1(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Hysteria URI missing host")
        val port = if (uri.port > 0) uri.port else 443
        val params = parseQueryParams(uri.rawQuery)
        val name = resolveName(customName, uri.rawFragment, "HY $host:$port")

        val outbound = JSONObject().apply {
            put("type", "hysteria")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            params["auth"]?.takeIf { it.isNotBlank() }?.let { put("auth_str", it) }
            params["upmbps"]?.toIntOrNull()?.let { put("up_mbps", it) }
            params["downmbps"]?.toIntOrNull()?.let { put("down_mbps", it) }
            params["obfsParam"]?.takeIf { it.isNotBlank() }?.let { put("obfs", it) }
            put("tls", JSONObject().apply {
                put("enabled", true)
                put("server_name", params["peer"]?.takeIf { it.isNotBlank() } ?: params["sni"]?.takeIf { it.isNotBlank() } ?: host)
                put("insecure", isTruthy(params["insecure"]))
                params["alpn"]?.takeIf { it.isNotBlank() }?.let { alpn ->
                    put("alpn", JSONArray(alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }))
                }
            })
        }

        return ParsedSingBoxProfile(name = name, protocol = "HY", isFullConfig = false, outboundOrFullJson = outbound)
    }

    private fun parseWireGuard(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val privateKey = urlDecode(uri.userInfo.orEmpty())
        require(privateKey.isNotBlank()) { "WireGuard URI missing private key" }
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("WireGuard URI missing host")
        val port = if (uri.port > 0) uri.port else 51820
        val params = parseQueryParams(uri.rawQuery)
        val peerPublicKey = params["publickey"]?.takeIf { it.isNotBlank() }
            ?: params["public_key"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("WireGuard URI missing publickey parameter")

        val localAddresses = (params["address"] ?: "10.0.0.2/32")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val name = resolveName(customName, uri.rawFragment, "WG $host:$port")
        val outbound = JSONObject().apply {
            put("type", "wireguard")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("local_address", JSONArray(localAddresses))
            put("private_key", privateKey)
            put("peer_public_key", peerPublicKey)
            params["presharedkey"]?.takeIf { it.isNotBlank() }?.let { put("pre_shared_key", it) }
            params["mtu"]?.toIntOrNull()?.let { put("mtu", it) }
            params["reserved"]?.takeIf { it.isNotBlank() }?.let { resStr ->
                val bytes = resStr.split(",").mapNotNull { it.trim().toIntOrNull() }
                if (bytes.size == 3) {
                    put("reserved", JSONArray(bytes))
                }
            }
        }

        return ParsedSingBoxProfile(name = name, protocol = "WG", isFullConfig = false, outboundOrFullJson = outbound)
    }

    private fun parseSocks(uriStr: String, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("SOCKS URI missing host")
        val port = if (uri.port > 0) uri.port else 1080
        val name = resolveName(customName, uri.rawFragment, "SOCKS5 $host:$port")

        val outbound = JSONObject().apply {
            put("type", "socks")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("version", "5")
            val userInfo = uri.userInfo
            if (!userInfo.isNullOrBlank()) {
                val decoded = if (userInfo.contains(":")) urlDecode(userInfo) else decodeBase64String(userInfo)
                if (decoded.contains(":")) {
                    put("username", decoded.substringBefore(":"))
                    put("password", decoded.substringAfter(":"))
                } else {
                    put("username", decoded)
                }
            }
        }

        return ParsedSingBoxProfile(name = name, protocol = "SOCKS5", isFullConfig = false, outboundOrFullJson = outbound)
    }

    private fun parseHttp(uriStr: String, useTls: Boolean, customName: String?): ParsedSingBoxProfile {
        val uri = parseUri(uriStr)
        val host = uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("HTTP URI missing host")
        val port = if (uri.port > 0) uri.port else if (useTls) 443 else 8080
        val name = resolveName(customName, uri.rawFragment, "${if (useTls) "HTTPS" else "HTTP"} $host:$port")

        val outbound = JSONObject().apply {
            put("type", "http")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            val userInfo = uri.userInfo
            if (!userInfo.isNullOrBlank()) {
                val decoded = urlDecode(userInfo)
                if (decoded.contains(":")) {
                    put("username", decoded.substringBefore(":"))
                    put("password", decoded.substringAfter(":"))
                } else {
                    put("username", decoded)
                }
            }
            if (useTls) {
                put("tls", JSONObject().apply {
                    put("enabled", true)
                    put("server_name", host)
                })
            }
        }

        return ParsedSingBoxProfile(name = name, protocol = "HTTP", isFullConfig = false, outboundOrFullJson = outbound)
    }

    private fun buildTlsObject(
        params: Map<String, String>,
        defaultSni: String,
        forceTls: Boolean
    ): JSONObject? {
        val security = params["security"]?.trim()?.lowercase().orEmpty()
        if (security.isNotEmpty() && security !in setOf("none", "tls", "reality")) {
            throw IllegalArgumentException("Unsupported security '$security' in Xray-core v26.12.22")
        }
        val isReality = security == "reality" || !params["pbk"].isNullOrBlank()
        val isTls = forceTls || (security != "none" && (security == "tls" || isReality))
        if (!isTls) return null

        return JSONObject().apply {
            put("enabled", true)
            val sni = params["sni"]?.takeIf { it.isNotBlank() }
                ?: params["peer"]?.takeIf { it.isNotBlank() }
                ?: params["host"]?.substringBefore(",")?.trim()?.takeIf { it.isNotBlank() }
                ?: defaultSni
            if (sni.isNotBlank()) put("server_name", sni)
            if (isTruthy(params["allowInsecure"]) || isTruthy(params["insecure"])) {
                put("insecure", true)
            }
            params["alpn"]?.takeIf { it.isNotBlank() }?.let { alpn ->
                put("alpn", JSONArray(alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }))
            }
            params["fp"]?.takeIf { it.isNotBlank() }?.let { fp ->
                put("utls", JSONObject().apply {
                    put("enabled", true)
                    put("fingerprint", fp)
                })
            }
            if (isReality) {
                val pbk = params["pbk"]?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Reality profile missing public key (pbk)")
                put("reality", JSONObject().apply {
                    put("enabled", true)
                    put("public_key", pbk)
                    put("short_id", params["sid"].orEmpty())
                })
            }
        }
    }

    private fun buildTransportObject(params: Map<String, String>): JSONObject? {
        val rawType = params["type"]?.trim()?.lowercase().orEmpty()
        if (rawType.isEmpty() || rawType == "tcp" || rawType == "raw") {
            val headerType = params["headerType"]?.trim()?.lowercase().orEmpty()
            if (headerType.isNotEmpty() && headerType != "none" && headerType != "http") {
                throw IllegalArgumentException("Unsupported TCP headerType '$headerType' in Xray-core v26.12.22")
            }
            return null
        }
        return when (rawType) {
            "ws" -> JSONObject().apply {
                put("type", "ws")
                val rawPath = params["path"]?.takeIf { it.isNotBlank() } ?: "/"
                var cleanPath = rawPath
                var maxEarlyData: Int? = null
                val qIdx = rawPath.indexOf('?')
                if (qIdx >= 0) {
                    val basePath = rawPath.substring(0, qIdx).ifEmpty { "/" }
                    val query = rawPath.substring(qIdx + 1)
                    val remainingParams = mutableListOf<String>()
                    query.split("&").forEach { part ->
                        if (part.startsWith("ed=", ignoreCase = true)) {
                            val edVal = part.substringAfter("=").toIntOrNull()
                            if (edVal != null && edVal > 0) {
                                maxEarlyData = edVal
                            }
                        } else if (part.isNotEmpty()) {
                            remainingParams.add(part)
                        }
                    }
                    cleanPath = if (remainingParams.isEmpty()) {
                        basePath
                    } else {
                        "$basePath?${remainingParams.joinToString("&")}"
                    }
                }
                put("path", cleanPath)
                if (maxEarlyData != null) {
                    put("max_early_data", maxEarlyData)
                    put("early_data_header_name", "Sec-WebSocket-Protocol")
                }
                params["host"]?.takeIf { it.isNotBlank() }?.let { h ->
                    put("headers", JSONObject().apply { put("Host", h) })
                }
            }
            "grpc" -> JSONObject().apply {
                put("type", "grpc")
                val serviceName = params["serviceName"]?.takeIf { it.isNotBlank() }
                    ?: params["path"]?.takeIf { it.isNotBlank() }
                    ?: ""
                put("service_name", serviceName)
            }
            "httpupgrade" -> JSONObject().apply {
                put("type", "httpupgrade")
                put("path", params["path"]?.takeIf { it.isNotBlank() } ?: "/")
                params["host"]?.takeIf { it.isNotBlank() }?.let { put("host", it) }
            }
            "xhttp", "splithttp" -> JSONObject().apply {
                put("type", "xhttp")
                params["path"]?.takeIf { it.isNotBlank() }?.let { put("path", it) }
                params["host"]?.takeIf { it.isNotBlank() }?.let { put("host", it) }
                params["mode"]?.takeIf { it.isNotBlank() }?.let { put("mode", it) }
            }
            "http", "h2", "kcp", "mkcp", "quic" ->
                throw IllegalArgumentException("Transport type '$rawType' is not supported in Xray-core v26.12.22")
            else ->
                throw IllegalArgumentException("Unknown transport type '$rawType' in Xray-core v26.12.22")
        }
    }

    private fun parseUri(raw: String): URI {
        return try {
            URI(raw)
        } catch (_: Exception) {
            // Handle unencoded characters in fragment if needed
            val base = raw.substringBefore("#")
            URI(base)
        }
    }

    private fun parseHostPort(raw: String, defaultPort: Int): Pair<String, Int> {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) {
            val endBracket = trimmed.indexOf(']')
            require(endBracket > 1) { "Invalid IPv6 host: $trimmed" }
            val host = trimmed.substring(1, endBracket)
            val portPart = trimmed.substring(endBracket + 1).removePrefix(":")
            host to (portPart.toIntOrNull() ?: defaultPort)
        } else {
            val idx = trimmed.lastIndexOf(':')
            if (idx > 0) {
                trimmed.substring(0, idx) to (trimmed.substring(idx + 1).toIntOrNull() ?: defaultPort)
            } else {
                trimmed to defaultPort
            }
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        rawQuery.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = urlDecode(pair.substring(0, idx))
                val value = urlDecode(pair.substring(idx + 1))
                map[key] = value
            }
        }
        return map
    }

    private fun resolveName(customName: String?, rawFragment: String?, fallback: String): String {
        if (!customName.isNullOrBlank()) return customName.trim()
        if (!rawFragment.isNullOrBlank()) {
            val decoded = urlDecode(rawFragment).trim()
            if (decoded.isNotEmpty()) return decoded
        }
        return fallback
    }

    private fun urlDecode(value: String): String = XrayConfigBuilder.percentDecode(value)

    private fun decodeBase64String(raw: String): String {
        val clean = raw.trim().replace('-', '+').replace('_', '/')
        val padded = when (clean.length % 4) {
            2 -> "$clean=="
            3 -> "$clean="
            else -> clean
        }
        return String(Base64.getDecoder().decode(padded), Charsets.UTF_8)
    }

    private data class TlsAntiCensorshipParams(
        val tlsFragmentEnabled: Boolean = false,
        val tlsFragmentFallbackDelay: String = "500ms",
        val utlsEnabled: Boolean = false,
        val utlsFingerprint: String = "chrome",
        val echEnabled: Boolean = false,
        val echConfig: String = ""
    )

    private fun extractTlsAntiCensorshipParams(params: Map<String, String>): TlsAntiCensorshipParams {
        val rawFp = params["fp"]?.trim().orEmpty()
        val utlsEnabled = rawFp.isNotEmpty()
        val utlsFingerprint = if (utlsEnabled) rawFp else "chrome"

        val rawEch = params["ech"]?.trim().orEmpty()
        val (echEnabled, echConfig) = when {
            rawEch.isEmpty() || rawEch == "0" || rawEch.equals("false", ignoreCase = true) -> false to ""
            isTruthy(rawEch) || rawEch.equals("auto", ignoreCase = true) -> true to ""
            else -> true to rawEch
        }

        val rawFrag = params["fragment"]?.trim().orEmpty()
        val (fragEnabled, fragDelay) = when {
            rawFrag.isEmpty() || rawFrag == "0" || rawFrag.equals("false", ignoreCase = true) -> false to "500ms"
            isTruthy(rawFrag) -> true to "500ms"
            else -> true to rawFrag
        }

        return TlsAntiCensorshipParams(
            tlsFragmentEnabled = fragEnabled,
            tlsFragmentFallbackDelay = fragDelay,
            utlsEnabled = utlsEnabled,
            utlsFingerprint = utlsFingerprint,
            echEnabled = echEnabled,
            echConfig = echConfig
        )
    }

    private fun applyDialDesyncMetadata(
        outbound: JSONObject,
        dialDesync: DialDesyncConfig?
    ) {
        val json = dialDesync?.toJsonObject() ?: return
        outbound.put(DialDesyncConfig.JSON_KEY, json)
    }

    private fun isTruthy(value: String?): Boolean {
        return value == "1" || value.equals("true", ignoreCase = true)
    }
}

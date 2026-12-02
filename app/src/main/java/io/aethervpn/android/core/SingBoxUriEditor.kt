package io.aethervpn.android.core

import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64
import java.util.Locale

data class SingBoxEditableConfig(
    val supported: Boolean,
    val scheme: String,
    val protocolLabel: String,
    val remark: String = "",
    val server: String = "",
    val port: Int = 443,
    val uuidOrPassword: String = "",
    val method: String = "",
    val flow: String = "",
    val network: String = "tcp",
    val host: String = "",
    val pathOrServiceName: String = "",
    val security: String = "tls",
    val sni: String = "",
    val alpn: String = "",
    val fingerprint: String = "",
    val allowInsecure: Boolean = false,
    val realityPublicKey: String = "",
    val realityShortId: String = "",
    val upMbps: String = "",
    val downMbps: String = "",
    val obfs: String = "",
    val obfsPassword: String = "",
    val congestionControl: String = "",
    val rawSource: String = "",
    val extraQueryParams: Map<String, String> = emptyMap(),
    val extraVmessFields: Map<String, Any?> = emptyMap()
) {
    val isQuicProtocol: Boolean
        get() = scheme == "hy2" || scheme == "hysteria2" || scheme == "tuic"

    val isShadowsocks: Boolean
        get() = scheme == "ss"

    val isVless: Boolean
        get() = scheme == "vless"
}

/**
 * Lossless parser & serializer for V2RayNG-style structured editing of
 * VLESS, VMess, Trojan, Hysteria2, TUIC, and Shadowsocks URIs.
 */
object SingBoxUriEditor {

    private val KNOWN_QUERY_KEYS = setOf(
        "type", "host", "path", "serviceName", "security", "sni", "peer",
        "alpn", "fp", "allowInsecure", "insecure", "pbk", "sid", "flow",
        "upmbps", "downmbps", "obfs", "obfs-password", "congestion_control"
    )

    fun parse(rawUriOrJson: String, customName: String? = null): SingBoxEditableConfig {
        val trimmed = rawUriOrJson.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("{")) {
            return SingBoxEditableConfig(
                supported = false,
                scheme = "json",
                protocolLabel = "JSON",
                remark = customName.orEmpty(),
                rawSource = trimmed
            )
        }

        val scheme = trimmed.substringBefore("://", "").lowercase(Locale.US)
        return when (scheme) {
            "vless" -> parseUriBased(trimmed, "vless", "VLESS", customName)
            "trojan" -> parseUriBased(trimmed, "trojan", "Trojan", customName)
            "hy2", "hysteria2" -> parseUriBased(trimmed, scheme, "Hysteria2", customName)
            "tuic" -> parseUriBased(trimmed, "tuic", "TUIC", customName)
            "vmess" -> parseVmess(trimmed, customName)
            "ss" -> parseShadowsocks(trimmed, customName)
            else -> SingBoxEditableConfig(
                supported = false,
                scheme = scheme.ifEmpty { "raw" },
                protocolLabel = SingBoxConfigParser.detectProtocolBadge(trimmed),
                remark = customName.orEmpty(),
                rawSource = trimmed
            )
        }
    }

    fun serialize(cfg: SingBoxEditableConfig): String {
        if (!cfg.supported) return cfg.rawSource
        return when (cfg.scheme) {
            "vmess" -> serializeVmess(cfg)
            "ss" -> serializeShadowsocks(cfg)
            else -> serializeUriBased(cfg)
        }
    }

    private fun parseUriBased(
        raw: String,
        scheme: String,
        protocolLabel: String,
        customName: String?
    ): SingBoxEditableConfig {
        val uri = runCatching { URI(raw) }.getOrNull()
            ?: return SingBoxEditableConfig(false, scheme, protocolLabel, rawSource = raw)
        val server = uri.host?.trim('[', ']') ?: ""
        if (server.isBlank()) {
            return SingBoxEditableConfig(false, scheme, protocolLabel, rawSource = raw)
        }
        val port = if (uri.port > 0) uri.port else 443
        val auth = uri.rawUserInfo?.let { urlDecode(it) }.orEmpty()
        val params = parseQuery(uri.rawQuery)
        val extra = params.filterKeys { it !in KNOWN_QUERY_KEYS }
        val fragment = uri.rawFragment?.let { urlDecode(it) }.orEmpty()
        val remark = customName?.takeIf { it.isNotBlank() } ?: fragment

        val isQuic = scheme == "hy2" || scheme == "hysteria2" || scheme == "tuic"
        val defaultNet = if (isQuic) "udp" else "tcp"
        val network = params["type"]?.lowercase(Locale.US).orEmpty().ifBlank { defaultNet }
        val pathOrService = if (network == "grpc") {
            params["serviceName"].orEmpty().ifBlank { params["path"].orEmpty() }
        } else {
            params["path"].orEmpty().ifBlank { params["serviceName"].orEmpty() }
        }
        val security = params["security"]?.lowercase(Locale.US).orEmpty().ifBlank {
            if (isQuic || scheme == "trojan") "tls" else "none"
        }
        val sni = params["sni"].orEmpty().ifBlank { params["peer"].orEmpty() }
        val allowInsecure = params["allowInsecure"] == "1" ||
            params["allowInsecure"].equals("true", ignoreCase = true) ||
            params["insecure"] == "1" ||
            params["insecure"].equals("true", ignoreCase = true)

        return SingBoxEditableConfig(
            supported = true,
            scheme = scheme,
            protocolLabel = protocolLabel,
            remark = remark,
            server = server,
            port = port,
            uuidOrPassword = auth,
            flow = params["flow"].orEmpty(),
            network = network,
            host = params["host"].orEmpty(),
            pathOrServiceName = pathOrService,
            security = security,
            sni = sni,
            alpn = params["alpn"].orEmpty(),
            fingerprint = params["fp"].orEmpty(),
            allowInsecure = allowInsecure,
            realityPublicKey = params["pbk"].orEmpty(),
            realityShortId = params["sid"].orEmpty(),
            upMbps = params["upmbps"].orEmpty(),
            downMbps = params["downmbps"].orEmpty(),
            obfs = params["obfs"].orEmpty(),
            obfsPassword = params["obfs-password"].orEmpty(),
            congestionControl = params["congestion_control"].orEmpty(),
            rawSource = raw,
            extraQueryParams = extra
        )
    }

    private fun serializeUriBased(cfg: SingBoxEditableConfig): String {
        val params = LinkedHashMap<String, String>()
        params.putAll(cfg.extraQueryParams)

        if (!cfg.isQuicProtocol) {
            if (cfg.network.isNotBlank()) params["type"] = cfg.network.trim()
            if (cfg.host.isNotBlank()) params["host"] = cfg.host.trim()
            if (cfg.pathOrServiceName.isNotBlank()) {
                if (cfg.network.equals("grpc", ignoreCase = true)) {
                    params["serviceName"] = cfg.pathOrServiceName.trim()
                } else {
                    params["path"] = cfg.pathOrServiceName.trim()
                }
            }
            if (cfg.security.isNotBlank()) params["security"] = cfg.security.trim()
        } else {
            if (cfg.upMbps.isNotBlank()) params["upmbps"] = cfg.upMbps.trim()
            if (cfg.downMbps.isNotBlank()) params["downmbps"] = cfg.downMbps.trim()
            if (cfg.obfs.isNotBlank()) params["obfs"] = cfg.obfs.trim()
            if (cfg.obfsPassword.isNotBlank()) params["obfs-password"] = cfg.obfsPassword.trim()
            if (cfg.congestionControl.isNotBlank()) params["congestion_control"] = cfg.congestionControl.trim()
        }

        if (cfg.isVless && cfg.flow.isNotBlank()) params["flow"] = cfg.flow.trim()
        if (cfg.sni.isNotBlank()) params["sni"] = cfg.sni.trim()
        if (cfg.alpn.isNotBlank()) params["alpn"] = cfg.alpn.trim()
        if (cfg.fingerprint.isNotBlank()) params["fp"] = cfg.fingerprint.trim()
        if (cfg.allowInsecure) {
            params[if (cfg.isQuicProtocol) "insecure" else "allowInsecure"] = "1"
        }
        if (cfg.security.equals("reality", ignoreCase = true)) {
            if (cfg.realityPublicKey.isNotBlank()) params["pbk"] = cfg.realityPublicKey.trim()
            if (cfg.realityShortId.isNotBlank()) params["sid"] = cfg.realityShortId.trim()
        }

        val hostLiteral = if (cfg.server.contains(":") && !cfg.server.startsWith("[")) {
            "[${cfg.server.trim()}]"
        } else {
            cfg.server.trim()
        }
        val authPart = if (cfg.uuidOrPassword.isNotBlank()) {
            "${urlEncode(cfg.uuidOrPassword.trim())}@"
        } else ""
        val queryPart = if (params.isNotEmpty()) {
            "?" + params.entries.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }
        } else ""
        val fragPart = if (cfg.remark.isNotBlank()) "#${urlEncode(cfg.remark.trim())}" else ""
        return "${cfg.scheme}://$authPart$hostLiteral:${cfg.port}$queryPart$fragPart"
    }

    private fun parseVmess(raw: String, customName: String?): SingBoxEditableConfig {
        val body = raw.substringAfter("vmess://").substringBefore("#").trim()
        val jsonStr = runCatching {
            val padded = body.replace('-', '+').replace('_', '/')
            val padLen = (4 - padded.length % 4) % 4
            String(Base64.getDecoder().decode(padded + "=".repeat(padLen)), Charsets.UTF_8)
        }.getOrNull() ?: return SingBoxEditableConfig(false, "vmess", "VMess", rawSource = raw)

        val obj = runCatching { JSONObject(jsonStr) }.getOrNull()
            ?: return SingBoxEditableConfig(false, "vmess", "VMess", rawSource = raw)

        val knownKeys = setOf("add", "port", "id", "ps", "net", "host", "path", "tls", "sni", "alpn", "fp", "scy")
        val extra = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k !in knownKeys) extra[k] = obj.opt(k)
        }

        val remark = customName?.takeIf { it.isNotBlank() } ?: obj.optString("ps", "")
        val tlsVal = obj.optString("tls", "").lowercase(Locale.US)
        return SingBoxEditableConfig(
            supported = true,
            scheme = "vmess",
            protocolLabel = "VMess",
            remark = remark,
            server = obj.optString("add", ""),
            port = obj.optString("port", "443").toIntOrNull() ?: obj.optInt("port", 443),
            uuidOrPassword = obj.optString("id", ""),
            method = obj.optString("scy", "auto"),
            network = obj.optString("net", "tcp").ifBlank { "tcp" },
            host = obj.optString("host", ""),
            pathOrServiceName = obj.optString("path", ""),
            security = if (tlsVal == "tls") "tls" else "none",
            sni = obj.optString("sni", ""),
            alpn = obj.optString("alpn", ""),
            fingerprint = obj.optString("fp", ""),
            rawSource = raw,
            extraVmessFields = extra
        )
    }

    private fun serializeVmess(cfg: SingBoxEditableConfig): String {
        val obj = JSONObject()
        for ((k, v) in cfg.extraVmessFields) {
            obj.put(k, v)
        }
        if (!obj.has("v")) obj.put("v", "2")
        if (!obj.has("aid")) obj.put("aid", "0")
        obj.put("ps", cfg.remark.trim())
        obj.put("add", cfg.server.trim())
        obj.put("port", cfg.port.toString())
        obj.put("id", cfg.uuidOrPassword.trim())
        if (cfg.method.isNotBlank()) obj.put("scy", cfg.method.trim())
        obj.put("net", cfg.network.trim().ifBlank { "tcp" })
        obj.put("host", cfg.host.trim())
        obj.put("path", cfg.pathOrServiceName.trim())
        obj.put("tls", if (cfg.security.equals("tls", ignoreCase = true)) "tls" else "")
        if (cfg.sni.isNotBlank()) obj.put("sni", cfg.sni.trim()) else obj.remove("sni")
        if (cfg.alpn.isNotBlank()) obj.put("alpn", cfg.alpn.trim()) else obj.remove("alpn")
        if (cfg.fingerprint.isNotBlank()) obj.put("fp", cfg.fingerprint.trim()) else obj.remove("fp")
        val encoded = Base64.getEncoder().encodeToString(obj.toString().toByteArray(Charsets.UTF_8))
        return "vmess://$encoded"
    }

    private fun parseShadowsocks(raw: String, customName: String?): SingBoxEditableConfig {
        val withoutScheme = raw.substringAfter("ss://")
        val fragment = withoutScheme.substringAfter("#", "").let { if (it.isNotEmpty()) urlDecode(it) else "" }
        val mainPart = withoutScheme.substringBefore("#")
        val queryRaw = mainPart.substringAfter("?", "")
        val authority = mainPart.substringBefore("?")
        val params = parseQuery(queryRaw)

        var method = ""
        var password = ""
        var server = ""
        var port = 443

        if (authority.contains("@")) {
            val userInfo = authority.substringBefore("@")
            val hostPort = authority.substringAfter("@")
            val decodedUser = if (userInfo.contains(":")) userInfo else decodeBase64Flexible(userInfo)
            method = decodedUser.substringBefore(":")
            password = decodedUser.substringAfter(":", "")
            val hpUri = runCatching { URI("ss://$hostPort") }.getOrNull()
            server = hpUri?.host?.trim('[', ']') ?: hostPort.substringBeforeLast(":")
            port = hpUri?.port?.takeIf { it > 0 } ?: hostPort.substringAfterLast(":").toIntOrNull() ?: 443
        } else {
            val decoded = decodeBase64Flexible(authority)
            if (decoded.contains("@")) {
                val userInfo = decoded.substringBefore("@")
                val hostPort = decoded.substringAfter("@")
                method = userInfo.substringBefore(":")
                password = userInfo.substringAfter(":", "")
                server = hostPort.substringBeforeLast(":").trim('[', ']')
                port = hostPort.substringAfterLast(":").toIntOrNull() ?: 443
            }
        }

        if (server.isBlank()) {
            return SingBoxEditableConfig(false, "ss", "Shadowsocks", rawSource = raw)
        }
        return SingBoxEditableConfig(
            supported = true,
            scheme = "ss",
            protocolLabel = "Shadowsocks",
            remark = customName?.takeIf { it.isNotBlank() } ?: fragment,
            server = server,
            port = port,
            uuidOrPassword = password,
            method = method,
            security = "none",
            rawSource = raw,
            extraQueryParams = params
        )
    }

    private fun serializeShadowsocks(cfg: SingBoxEditableConfig): String {
        val userInfo = "${cfg.method.trim().ifBlank { "aes-256-gcm" }}:${cfg.uuidOrPassword}"
        val encodedUser = Base64.getUrlEncoder().withoutPadding().encodeToString(userInfo.toByteArray(Charsets.UTF_8))
        val hostLiteral = if (cfg.server.contains(":") && !cfg.server.startsWith("[")) {
            "[${cfg.server.trim()}]"
        } else {
            cfg.server.trim()
        }
        val queryPart = if (cfg.extraQueryParams.isNotEmpty()) {
            "/?" + cfg.extraQueryParams.entries.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }
        } else ""
        val fragPart = if (cfg.remark.isNotBlank()) "#${urlEncode(cfg.remark.trim())}" else ""
        return "ss://$encodedUser@$hostLiteral:${cfg.port}$queryPart$fragPart"
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawQuery.split("&")) {
            if (pair.isBlank()) continue
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) urlDecode(pair.substring(0, idx)) else urlDecode(pair)
            val value = if (idx >= 0) urlDecode(pair.substring(idx + 1)) else ""
            if (key.isNotEmpty()) map[key] = value
        }
        return map
    }

    private fun decodeBase64Flexible(input: String): String {
        return runCatching {
            val norm = input.trim().replace('-', '+').replace('_', '/')
            val pad = (4 - norm.length % 4) % 4
            String(Base64.getDecoder().decode(norm + "=".repeat(pad)), Charsets.UTF_8)
        }.getOrDefault(input)
    }

    private fun urlDecode(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    private fun urlEncode(s: String): String =
        URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

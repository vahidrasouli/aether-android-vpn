package io.aethervpn.android.core

import org.json.JSONObject

enum class DialDesyncMode(val wireValue: String, val label: String) {
    INHERIT("inherit", "Inherit"),
    OFF("off", "Off"),
    DECOY_SNI("decoy_sni", "Decoy SNI"),
    TCP_OOB("oob", "TCP OOB"),
    TTL_DESYNC("ttl", "TTL Desync");

    companion object {
        fun fromWireValue(raw: String?): DialDesyncMode {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireValue == normalized } ?: INHERIT
        }
    }
}

/**
 * Parsed representation of an upstream dot-separated decoy specification:
 * `[strict.][dns.][hello|swap|hex|get|post|embed.][auto|ipopt|md5|1..255.]<domain>`
 *
 * When `dns.` is explicitly present (e.g. `dns.auto.chatgpt.com`), the patched `sing-box`
 * dialer resolves `<domain>` and redirects the TCP destination IP to the resolved IP
 * (preserving the original port and TLS SNI/WS Host) for CDN/Cloudflare-backed configs.
 * Without `dns.` (e.g. `auto.chatgpt.com`), the server's original IP is kept unchanged.
 */
data class ParsedDecoySpec(
    val rawSpec: String,
    val sni: String,
    val ttl: String,
    val method: String = "swap",
    val drop: String = "auto",
    val strict: Boolean = false,
    val dnsRedirect: Boolean = false
)

/**
 * Modular configuration for DPI Dial Desync applied by the patched `sing-box` dialer hook.
 *
 * Precedence: Config Override > Card Override > Global Default (Off).
 */
data class DialDesyncConfig(
    val mode: DialDesyncMode = DialDesyncMode.INHERIT,
    val param: String = "",
    val decoyTtl: String = DEFAULT_TTL_VALUE
) {
    val isActive: Boolean
        get() = mode != DialDesyncMode.INHERIT && mode != DialDesyncMode.OFF

    fun normalizedParam(): String = when (mode) {
        DialDesyncMode.DECOY_SNI -> param.trim().ifBlank { DEFAULT_DECOY_SNI }
        DialDesyncMode.TCP_OOB -> param.trim().ifBlank { DEFAULT_OOB_SPEC }
        DialDesyncMode.TTL_DESYNC -> param.trim().ifBlank { DEFAULT_TTL_VALUE }
        DialDesyncMode.OFF, DialDesyncMode.INHERIT -> ""
    }

    fun normalizedDecoyTtl(): String =
        decoyTtl.trim().ifBlank { DEFAULT_TTL_VALUE }

    fun parsedDecoySpec(): ParsedDecoySpec =
        parseDecoySpec(normalizedParam(), normalizedDecoyTtl())

    /**
     * Formats the spec consumed by `patches/xray/dpi_evasion.go` (`streamSettings.sockopt.dpiEvasion`).
     * Preserves dot-syntax modifiers (`[strict.][dns.][method.][drop|ttl.]<domain>`) and
     * returns null when mode is Off or Inherit.
     */
    fun toDpiEvasionSpec(): String? = when (mode) {
        DialDesyncMode.DECOY_SNI -> {
            val parsed = parsedDecoySpec()
            if (parsed.method == "hex" && parsed.rawSpec.trim().lowercase().startsWith("hex.")) {
                parsed.rawSpec.trim()
            } else {
                buildString {
                    if (parsed.strict) append("strict.")
                    if (parsed.dnsRedirect) append("dns.")
                    if (parsed.method != "swap") append(parsed.method).append('.')
                    when (parsed.drop) {
                        "ttl" -> append(parsed.ttl).append('.')
                        "ipopt" -> append("ipopt.")
                        "md5" -> append("md5.")
                        else -> {
                            val explicitLegacyTtl = decoyTtl.trim().toIntOrNull()
                                ?.takeIf { it in 1..255 }
                                ?.toString()
                            if (parsed.rawSpec.contains("auto.", ignoreCase = true)) {
                                append("auto.")
                            } else if (explicitLegacyTtl != null && explicitLegacyTtl != DEFAULT_TTL_VALUE) {
                                append(explicitLegacyTtl).append('.')
                            } else {
                                append("auto.")
                            }
                        }
                    }
                    append(parsed.sni)
                }
            }
        }
        DialDesyncMode.TCP_OOB -> "oob.${normalizedParam().removePrefix("oob.")}"
        DialDesyncMode.TTL_DESYNC -> "ttl.${normalizedParam().removePrefix("ttl.")}"
        DialDesyncMode.OFF, DialDesyncMode.INHERIT -> null
    }

    /**
     * Formats the runtime environment variable spec consumed by `patches/sing-box/dial-desync/dial_desync.go`.
     * Returns null when mode is Off or Inherit.
     */
    fun toEnvSpec(): String? = when (mode) {
        DialDesyncMode.DECOY_SNI -> {
            val parsed = parsedDecoySpec()
            buildString {
                append("mode=decoy_sni;sni=")
                if (parsed.dnsRedirect) {
                    append("dns.")
                }
                append(parsed.sni)
                append(";ttl=")
                append(parsed.ttl)
                if (parsed.method != "swap") {
                    append(";method=")
                    append(parsed.method)
                }
                if (parsed.drop != "auto") {
                    append(";drop=")
                    append(parsed.drop)
                }
                if (parsed.strict) {
                    append(";strict=1")
                }
            }
        }
        DialDesyncMode.TCP_OOB ->
            "mode=oob;spec=${normalizedParam().removePrefix("oob.")}"
        DialDesyncMode.TTL_DESYNC ->
            "mode=ttl;spec=${normalizedParam().removePrefix("ttl.")}"
        DialDesyncMode.OFF, DialDesyncMode.INHERIT -> null
    }

    /**
     * Emits the structured `dial_desync` JSON metadata object attached to outbound configs
     * for export, inspection, and test verification. Returns null when Off or Inherit.
     */
    fun toJsonObject(): JSONObject? = when (mode) {
        DialDesyncMode.DECOY_SNI -> {
            val parsed = parsedDecoySpec()
            JSONObject().apply {
                put("mode", mode.wireValue)
                put("sni", parsed.sni)
                put("ttl", parsed.ttl)
                if (parsed.rawSpec != parsed.sni) {
                    put("spec", parsed.rawSpec)
                }
                if (parsed.method != "swap") {
                    put("method", parsed.method)
                }
                if (parsed.drop != "auto") {
                    put("drop", parsed.drop)
                }
                if (parsed.strict) {
                    put("strict", true)
                }
                if (parsed.dnsRedirect) {
                    put("dns_redirect", true)
                }
            }
        }
        DialDesyncMode.TCP_OOB -> JSONObject().apply {
            put("mode", mode.wireValue)
            put("spec", normalizedParam().removePrefix("oob."))
        }
        DialDesyncMode.TTL_DESYNC -> JSONObject().apply {
            put("mode", mode.wireValue)
            put("spec", normalizedParam().removePrefix("ttl."))
        }
        DialDesyncMode.OFF, DialDesyncMode.INHERIT -> null
    }

    /**
     * Serializes the override entry for profile/card persistence in `singbox_profiles.json`.
     */
    fun toPersistenceJson(): JSONObject = JSONObject().apply {
        put("mode", mode.wireValue)
        if (param.isNotBlank()) put("param", param.trim())
        if (decoyTtl.isNotBlank() && decoyTtl.trim() != DEFAULT_TTL_VALUE) {
            put("decoyTtl", decoyTtl.trim())
        }
    }

    fun badgeLabel(inherited: Boolean = false): String {
        val base = when (mode) {
            DialDesyncMode.DECOY_SNI -> "DS·SNI"
            DialDesyncMode.TCP_OOB -> "DS·OOB"
            DialDesyncMode.TTL_DESYNC -> "DS·TTL"
            DialDesyncMode.OFF, DialDesyncMode.INHERIT -> ""
        }
        return if (base.isNotEmpty() && inherited) "$base · Card" else base
    }

    fun effectiveHelperText(): String = when (mode) {
        DialDesyncMode.INHERIT ->
            "Uses the card override, or Off if the card is not set."
        DialDesyncMode.OFF ->
            "Disabled. Outbound TCP connections are sent without desync."
        DialDesyncMode.DECOY_SNI -> {
            val parsed = parsedDecoySpec()
            val notes = mutableListOf<String>()
            if (parsed.drop == "md5") notes += "md5 needs root"
            if (parsed.drop == "ipopt") notes += "ipopt IPv4 only"
            if (parsed.strict) notes += "strict"
            val suffix = if (notes.isEmpty()) "" else " (${notes.joinToString(", ")})"
            if (parsed.dnsRedirect) {
                "Dials resolved IP of \"${parsed.sni}\" and sends decoy SNI (${parsed.method}) with TTL ${parsed.ttl}$suffix."
            } else {
                "Keeps server IP and sends decoy SNI \"${parsed.sni}\" (${parsed.method}) with TTL ${parsed.ttl}$suffix."
            }
        }
        DialDesyncMode.TCP_OOB ->
            "Appends urgent byte(s) [${normalizedParam().removePrefix("oob.")}] using TCP MSG_OOB."
        DialDesyncMode.TTL_DESYNC ->
            "Sends initial write(s) with IP TTL [${normalizedParam().removePrefix("ttl.")}]."
    }

    fun summaryLabel(): String = when (mode) {
        DialDesyncMode.INHERIT -> "Inherit"
        DialDesyncMode.OFF -> "Off"
        DialDesyncMode.DECOY_SNI -> {
            val parsed = parsedDecoySpec()
            val dnsNote = if (parsed.dnsRedirect) ", DNS redirect" else ""
            "Decoy SNI (${parsed.sni}, ${parsed.method}, TTL ${parsed.ttl}$dnsNote)"
        }
        DialDesyncMode.TCP_OOB -> "TCP OOB (${normalizedParam().removePrefix("oob.")})"
        DialDesyncMode.TTL_DESYNC -> "TTL Desync (${normalizedParam().removePrefix("ttl.")})"
    }

    companion object {
        const val ENV_VAR = "DISCOVERED_DIAL_DESYNC"
        const val DPI_EVASION_ENV_VAR = "DISCOVERED_DPI_EVASION"
        const val JSON_KEY = "dial_desync"
        const val DEFAULT_DECOY_SNI = "chatgpt.com"
        const val DEFAULT_DECOY_SPEC = "dns.auto.chatgpt.com"
        const val DEFAULT_OOB_SPEC = "0"
        const val DEFAULT_TTL_VALUE = "10"
        const val DECOY_METHOD_HELPER =
            "swap is default when omitted in dns.auto.<sni> (full ClientHello); hello sends a separate spoofed ClientHello."

        val DECOY_METHODS = listOf("swap", "hello", "get", "post", "hex")

        val DEFAULT_OFF = DialDesyncConfig(mode = DialDesyncMode.OFF)
        val INHERIT = DialDesyncConfig(mode = DialDesyncMode.INHERIT)

        private val METHOD_WORDS = setOf(
            "hello", "clienthello", "swap", "fullhello", "hex", "get", "post", "embed"
        )

        /**
         * Updates or inserts the decoy method token while preserving `[strict.]`, `[dns.]`,
         * drop/TTL modifiers, and the target domain.
         */
        fun replaceDecoyMethod(
            raw: String,
            newMethod: String,
            fallbackSni: String = DEFAULT_DECOY_SNI
        ): String {
            val normalizedMethod = when (val m = newMethod.trim().lowercase()) {
                "clienthello" -> "hello"
                "fullhello" -> "swap"
                else -> m
            }.ifBlank { "swap" }

            val parsed = parseDecoySpec(raw.ifBlank { fallbackSni })
            if (normalizedMethod == "hex") {
                val payload = parsed.sni.takeIf { raw.trim().lowercase().startsWith("hex.") }
                    ?: "1603010004aabbccdd"
                return "hex.$payload"
            }

            return buildString {
                if (parsed.strict) append("strict.")
                if (parsed.dnsRedirect) append("dns.")
                if (normalizedMethod != "swap") {
                    append(normalizedMethod)
                    append('.')
                }
                when (parsed.drop) {
                    "ttl" -> append(parsed.ttl).append('.')
                    "ipopt" -> append("ipopt.")
                    "md5" -> append("md5.")
                    else -> if (raw.contains("auto.", ignoreCase = true)) append("auto.")
                }
                val domain = if (parsed.sni == "hex") fallbackSni else parsed.sni
                append(domain)
            }
        }

        /**
         * Parses upstream dot-syntax tokens into normalized runtime values.
         * Example: `dns.auto.chatgpt.com` -> `sni="chatgpt.com"`, `ttl="10"`, `drop="auto"`, `dnsRedirect=true`.
         */
        fun parseDecoySpec(raw: String, fallbackTtl: String = DEFAULT_TTL_VALUE): ParsedDecoySpec {
            val trimmed = raw.trim()
            val safeFallbackTtl = fallbackTtl.trim().toIntOrNull()
                ?.takeIf { it in 1..255 }
                ?.toString()
                ?: DEFAULT_TTL_VALUE

            if (trimmed.isBlank() || trimmed.equals("auto", ignoreCase = true)) {
                return ParsedDecoySpec(
                    rawSpec = trimmed.ifBlank { DEFAULT_DECOY_SNI },
                    sni = DEFAULT_DECOY_SNI,
                    ttl = safeFallbackTtl
                )
            }

            var strict = false
            var dnsRedirect = false
            var method = "swap"
            var drop = "auto"
            var ttl = safeFallbackTtl

            var remaining = trimmed
            fun nextToken(): Pair<String, String> {
                val dot = remaining.indexOf('.')
                return if (dot < 0) remaining to "" else remaining.substring(0, dot) to remaining.substring(dot + 1)
            }

            var (word, rest) = nextToken()
            if (word.equals("strict", ignoreCase = true) && rest.isNotEmpty()) {
                strict = true
                remaining = rest
                nextToken().let { word = it.first; rest = it.second }
            }
            if (word.equals("dns", ignoreCase = true) && rest.isNotEmpty()) {
                dnsRedirect = true
                remaining = rest
                nextToken().let { word = it.first; rest = it.second }
            }
            if (word.lowercase() in METHOD_WORDS && rest.isNotEmpty()) {
                method = when (val w = word.lowercase()) {
                    "clienthello" -> "hello"
                    "fullhello" -> "swap"
                    else -> w
                }
                remaining = rest
                nextToken().let { word = it.first; rest = it.second }
            }

            var domain = if (rest.isEmpty()) word else "$word.$rest"
            if (rest.isNotEmpty()) {
                when (word.lowercase()) {
                    "auto" -> {
                        drop = "auto"
                        domain = rest
                    }
                    "ipopt" -> {
                        drop = "ipopt"
                        domain = rest
                    }
                    "md5" -> {
                        drop = "md5"
                        domain = rest
                    }
                    else -> {
                        val parsedTtl = word.toIntOrNull()
                        if (parsedTtl != null && parsedTtl in 1..255 && parsedTtl.toString() == word) {
                            drop = "ttl"
                            ttl = word
                            domain = rest
                        }
                    }
                }
            }

            return ParsedDecoySpec(
                rawSpec = trimmed,
                sni = domain.lowercase().ifBlank { DEFAULT_DECOY_SNI },
                ttl = ttl,
                method = method,
                drop = drop,
                strict = strict,
                dnsRedirect = dnsRedirect
            )
        }

        /**
         * Resolves effective Dial Desync config with strict 3-level precedence:
         * `Config Override` > `Card Override` > `Global Default (Off)`.
         */
        fun resolveEffective(
            configOverride: DialDesyncConfig?,
            cardOverride: DialDesyncConfig?,
            globalDefault: DialDesyncConfig = DEFAULT_OFF
        ): DialDesyncConfig {
            if (configOverride != null && configOverride.mode != DialDesyncMode.INHERIT) {
                return configOverride
            }
            if (cardOverride != null && cardOverride.mode != DialDesyncMode.INHERIT) {
                return cardOverride
            }
            return if (globalDefault.mode == DialDesyncMode.INHERIT) DEFAULT_OFF else globalDefault
        }

        fun fromPersistenceJson(obj: JSONObject?): DialDesyncConfig? {
            if (obj == null) return null
            val mode = DialDesyncMode.fromWireValue(obj.optString("mode"))
            if (mode == DialDesyncMode.INHERIT) return null
            val param = obj.optString("param").ifBlank {
                obj.optString("sni").ifBlank { obj.optString("spec") }
            }
            val ttl = obj.optString("decoyTtl").ifBlank {
                obj.optString("ttl").ifBlank { DEFAULT_TTL_VALUE }
            }
            return DialDesyncConfig(mode = mode, param = param.trim(), decoyTtl = ttl.trim())
        }

        /**
         * Strips the app-level `dial_desync` JSON field before handing config files to
         * `libsing-box.so` (which decodes options strictly without unknown fields).
         * Runtime activation is passed via [ENV_VAR].
         */
        fun stripFromRuntimeJson(runtimeJson: String): String {
            if (!runtimeJson.contains("\"$JSON_KEY\"")) return runtimeJson
            return runCatching {
                val root = JSONObject(runtimeJson)
                val outbounds = root.optJSONArray("outbounds")
                if (outbounds != null) {
                    for (i in 0 until outbounds.length()) {
                        val ob = outbounds.optJSONObject(i) ?: continue
                        ob.remove(JSON_KEY)
                    }
                }
                root.toString(2)
            }.getOrDefault(runtimeJson)
        }
    }
}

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
 * Debug-tunable DpiEvasion numeric parameters appended as `;key=value` suffixes on
 * the existing `streamSettings.sockopt.dpiEvasion` spec when non-default.
 * Defaults match `patches/xray/dpi_evasion.go` constants; Go re-clamps every value.
 */
data class DpiEvasionTuningParams(
    val settleFloorMs: Int = DEFAULT_SETTLE_FLOOR_MS,
    val settleRttPct: Int = DEFAULT_SETTLE_RTT_PCT,
    val burstRxBytes: Int = DEFAULT_BURST_RX_BYTES,
    val burstTxBytes: Int = DEFAULT_BURST_TX_BYTES,
    val sustainedRxBytes: Int = DEFAULT_SUSTAINED_RX_BYTES,
    val sustainedTxBytes: Int = DEFAULT_SUSTAINED_TX_BYTES,
    val prewarmMaxPerKey: Int = DEFAULT_PREWARM_MAX_PER_KEY,
    val prewarmIdleSecs: Int = DEFAULT_PREWARM_IDLE_SECS,
    val forceStrategy: String = DEFAULT_FORCE_STRATEGY,
    val shardChunkMin: Int = DEFAULT_SHARD_CHUNK_MIN,
    val shardChunkMax: Int = DEFAULT_SHARD_CHUNK_MAX,
    val shardDelayMinMs: Int = DEFAULT_SHARD_DELAY_MIN_MS,
    val shardDelayMaxMs: Int = DEFAULT_SHARD_DELAY_MAX_MS,
    val shardBudgetMs: Int = DEFAULT_SHARD_BUDGET_MS,
    val shardMaxSegments: Int = DEFAULT_SHARD_MAX_SEGMENTS
) {
    fun clamped(): DpiEvasionTuningParams {
        val cMin = shardChunkMin.coerceIn(SHARD_CHUNK_MIN_RANGE)
        val cMax = shardChunkMax.coerceIn(cMin..SHARD_CHUNK_MAX_HI)
        val dMin = shardDelayMinMs.coerceIn(SHARD_DELAY_MIN_MS_RANGE)
        val dMax = shardDelayMaxMs.coerceIn(dMin..SHARD_DELAY_MAX_HI_MS)
        val strat = normalizeForceStrategy(forceStrategy)
        return copy(
            settleFloorMs = settleFloorMs.coerceIn(SETTLE_FLOOR_MS_RANGE),
            settleRttPct = settleRttPct.coerceIn(SETTLE_RTT_PCT_RANGE),
            burstRxBytes = burstRxBytes.coerceIn(BURST_RX_RANGE),
            burstTxBytes = burstTxBytes.coerceIn(BURST_TX_RANGE),
            sustainedRxBytes = sustainedRxBytes.coerceIn(SUSTAINED_RX_RANGE),
            sustainedTxBytes = sustainedTxBytes.coerceIn(SUSTAINED_TX_RANGE),
            prewarmMaxPerKey = prewarmMaxPerKey.coerceIn(PREWARM_MAX_RANGE),
            prewarmIdleSecs = prewarmIdleSecs.coerceIn(PREWARM_IDLE_SECS_RANGE),
            forceStrategy = strat,
            shardChunkMin = cMin,
            shardChunkMax = cMax,
            shardDelayMinMs = dMin,
            shardDelayMaxMs = dMax,
            shardBudgetMs = shardBudgetMs.coerceIn(SHARD_BUDGET_MS_RANGE),
            shardMaxSegments = shardMaxSegments.coerceIn(SHARD_MAX_SEGMENTS_RANGE)
        )
    }

    val isDefault: Boolean
        get() = clamped() == DEFAULT

    fun toSpecSuffix(): String {
        val c = clamped()
        if (c == DEFAULT) return ""
        val parts = mutableListOf<String>()
        if (c.settleFloorMs != DEFAULT_SETTLE_FLOOR_MS) parts += "settle_floor_ms=${c.settleFloorMs}"
        if (c.settleRttPct != DEFAULT_SETTLE_RTT_PCT) parts += "settle_rtt_pct=${c.settleRttPct}"
        if (c.burstRxBytes != DEFAULT_BURST_RX_BYTES) parts += "burst_rx=${c.burstRxBytes}"
        if (c.burstTxBytes != DEFAULT_BURST_TX_BYTES) parts += "burst_tx=${c.burstTxBytes}"
        if (c.sustainedRxBytes != DEFAULT_SUSTAINED_RX_BYTES) parts += "sustained_rx=${c.sustainedRxBytes}"
        if (c.sustainedTxBytes != DEFAULT_SUSTAINED_TX_BYTES) parts += "sustained_tx=${c.sustainedTxBytes}"
        if (c.prewarmMaxPerKey != DEFAULT_PREWARM_MAX_PER_KEY) parts += "prewarm_max=${c.prewarmMaxPerKey}"
        if (c.prewarmIdleSecs != DEFAULT_PREWARM_IDLE_SECS) parts += "prewarm_idle_s=${c.prewarmIdleSecs}"
        if (c.forceStrategy != DEFAULT_FORCE_STRATEGY) parts += "force_strategy=${c.forceStrategy}"
        if (c.shardChunkMin != DEFAULT_SHARD_CHUNK_MIN) parts += "shard_chunk_min=${c.shardChunkMin}"
        if (c.shardChunkMax != DEFAULT_SHARD_CHUNK_MAX) parts += "shard_chunk_max=${c.shardChunkMax}"
        if (c.shardDelayMinMs != DEFAULT_SHARD_DELAY_MIN_MS) parts += "shard_delay_min_ms=${c.shardDelayMinMs}"
        if (c.shardDelayMaxMs != DEFAULT_SHARD_DELAY_MAX_MS) parts += "shard_delay_max_ms=${c.shardDelayMaxMs}"
        if (c.shardBudgetMs != DEFAULT_SHARD_BUDGET_MS) parts += "shard_budget_ms=${c.shardBudgetMs}"
        if (c.shardMaxSegments != DEFAULT_SHARD_MAX_SEGMENTS) parts += "shard_max_segments=${c.shardMaxSegments}"
        return if (parts.isEmpty()) "" else ";" + parts.joinToString(";")
    }

    fun summaryLabel(): String {
        val c = clamped()
        val prefix = if (c == DEFAULT) "Default" else "Custom"
        return "$prefix (strategy ${c.forceStrategy}, shard ${c.shardChunkMin}-${c.shardChunkMax}B/${c.shardDelayMinMs}-${c.shardDelayMaxMs}ms/${c.shardBudgetMs}ms, settle ${c.settleFloorMs}ms/${c.settleRttPct}%)"
    }

    companion object {
        const val DEFAULT_SETTLE_FLOOR_MS = 10
        const val DEFAULT_SETTLE_RTT_PCT = 10
        const val DEFAULT_BURST_RX_BYTES = 16384
        const val DEFAULT_BURST_TX_BYTES = 4096
        const val DEFAULT_SUSTAINED_RX_BYTES = 4096
        const val DEFAULT_SUSTAINED_TX_BYTES = 2048
        const val DEFAULT_PREWARM_MAX_PER_KEY = 0
        const val DEFAULT_PREWARM_IDLE_SECS = 5

        const val DEFAULT_FORCE_STRATEGY = "auto"
        const val DEFAULT_SHARD_CHUNK_MIN = 3
        const val DEFAULT_SHARD_CHUNK_MAX = 8
        const val DEFAULT_SHARD_DELAY_MIN_MS = 2
        const val DEFAULT_SHARD_DELAY_MAX_MS = 8
        const val DEFAULT_SHARD_BUDGET_MS = 100
        const val DEFAULT_SHARD_MAX_SEGMENTS = 128

        val SETTLE_FLOOR_MS_RANGE = 5..50
        val SETTLE_RTT_PCT_RANGE = 10..50
        val BURST_RX_RANGE = 4096..131072
        val BURST_TX_RANGE = 1024..65536
        val SUSTAINED_RX_RANGE = 1024..65536
        val SUSTAINED_TX_RANGE = 512..32768
        val PREWARM_MAX_RANGE = 0..4
        val PREWARM_IDLE_SECS_RANGE = 1..60

        val SHARD_CHUNK_MIN_RANGE = 1..16
        const val SHARD_CHUNK_MAX_HI = 32
        val SHARD_DELAY_MIN_MS_RANGE = 0..20
        const val SHARD_DELAY_MAX_HI_MS = 50
        val SHARD_BUDGET_MS_RANGE = 0..300
        val SHARD_MAX_SEGMENTS_RANGE = 16..512

        fun normalizeForceStrategy(raw: String?): String = when (raw?.trim()?.lowercase()) {
            "decoy" -> "decoy"
            "shard" -> "shard"
            "combo" -> "combo"
            else -> DEFAULT_FORCE_STRATEGY
        }

        /**
         * Pure autosave decision helper for the Debug Tuning force_strategy ChipGroup:
         * ignores the initial programmatic check() when opening the dialog and skips
         * redundant writes when the selected value matches the current value.
         */
        fun applyForceStrategyAutosave(
            current: DpiEvasionTuningParams,
            selectedRaw: String?,
            isInitializing: Boolean,
            onPersist: (DpiEvasionTuningParams) -> Unit
        ): DpiEvasionTuningParams {
            if (isInitializing) return current
            val normalized = normalizeForceStrategy(selectedRaw)
            if (normalized == normalizeForceStrategy(current.forceStrategy)) return current
            val updated = current.copy(forceStrategy = normalized).clamped()
            onPersist(updated)
            return updated
        }

        val DEFAULT = DpiEvasionTuningParams()
    }
}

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
     * returns null when mode is Off or Inherit. Appends `;key=value` tuning overrides only
     * when [tuning] differs from [DpiEvasionTuningParams.DEFAULT].
     */
    fun toDpiEvasionSpec(tuning: DpiEvasionTuningParams = DpiEvasionTuningParams.DEFAULT): String? {
        val base = when (mode) {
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
            DialDesyncMode.OFF, DialDesyncMode.INHERIT -> return null
        }
        return base + tuning.toSpecSuffix()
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
    }
}

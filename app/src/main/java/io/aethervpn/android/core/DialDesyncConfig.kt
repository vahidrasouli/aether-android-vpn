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

    /**
     * Formats the runtime environment variable spec consumed by `patches/sing-box/dial-desync/dial_desync.go`.
     * Returns null when mode is Off or Inherit.
     */
    fun toEnvSpec(): String? = when (mode) {
        DialDesyncMode.DECOY_SNI ->
            "mode=decoy_sni;sni=${normalizedParam()};ttl=${normalizedDecoyTtl()}"
        DialDesyncMode.TCP_OOB ->
            "mode=oob;spec=${normalizedParam()}"
        DialDesyncMode.TTL_DESYNC ->
            "mode=ttl;spec=${normalizedParam()}"
        DialDesyncMode.OFF, DialDesyncMode.INHERIT -> null
    }

    /**
     * Emits the structured `dial_desync` JSON metadata object attached to outbound configs
     * for export, inspection, and test verification. Returns null when Off or Inherit.
     */
    fun toJsonObject(): JSONObject? = when (mode) {
        DialDesyncMode.DECOY_SNI -> JSONObject().apply {
            put("mode", mode.wireValue)
            put("sni", normalizedParam())
            put("ttl", normalizedDecoyTtl())
        }
        DialDesyncMode.TCP_OOB -> JSONObject().apply {
            put("mode", mode.wireValue)
            put("spec", normalizedParam())
        }
        DialDesyncMode.TTL_DESYNC -> JSONObject().apply {
            put("mode", mode.wireValue)
            put("spec", normalizedParam())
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

    fun summaryLabel(): String = when (mode) {
        DialDesyncMode.INHERIT -> "Inherit"
        DialDesyncMode.OFF -> "Off"
        DialDesyncMode.DECOY_SNI -> "Decoy SNI (${normalizedParam()})"
        DialDesyncMode.TCP_OOB -> "TCP OOB (${normalizedParam()})"
        DialDesyncMode.TTL_DESYNC -> "TTL Desync (${normalizedParam()})"
    }

    companion object {
        const val ENV_VAR = "DISCOVERED_DIAL_DESYNC"
        const val JSON_KEY = "dial_desync"
        const val DEFAULT_DECOY_SNI = "auto"
        const val PRESET_DECOY_SNI = "chatgpt.com"
        const val DEFAULT_OOB_SPEC = "0"
        const val DEFAULT_TTL_VALUE = "10"

        val DEFAULT_OFF = DialDesyncConfig(mode = DialDesyncMode.OFF)
        val INHERIT = DialDesyncConfig(mode = DialDesyncMode.INHERIT)

        val DECOY_SNI_PRESETS = listOf("auto", "chatgpt.com")
        val OOB_PRESETS = listOf("0", "0,0")
        val TTL_PRESETS = listOf("10", "5", "3")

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

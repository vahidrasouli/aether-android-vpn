package io.aethervpn.android.core

import org.json.JSONObject
import java.io.File

/**
 * Supports binary delta patching (`bsdiff`/`bspatch` via [BsPatch]) for standalone `libxray.so`
 * updates against the previously installed binary, with strict SHA-256 verification and automatic
 * fallback to full binary download whenever the base binary is missing or any hash mismatches.
 *
 * Tunable `dpiEvasion` parameters (SNI, TTL, mode, drop strategy, DNS redirect) remain
 * config-driven via JSON (`streamSettings.sockopt.dpiEvasion`) and env var so tuning changes
 * never require replacing `libxray.so`.
 */
object XrayDeltaUpdater {

    const val MANIFEST_ASSET_NAME = "xray-delta-manifest.json"
    private const val MAX_DELTA_RATIO_PERCENT = 65L

    data class PatchEntry(
        val fromVersionCode: Int,
        val fromSha256: String,
        val patchAssetName: String,
        val patchSize: Long,
        val patchSha256: String
    )

    data class XrayDeltaManifest(
        val toVersionCode: Int,
        val fullAssetName: String,
        val fullSize: Long,
        val targetSha256: String,
        val patches: List<PatchEntry>
    )

    sealed class UpdatePlan {
        data class AlreadyCurrent(val sha256: String) : UpdatePlan()
        data class DeltaPatch(val entry: PatchEntry, val targetSha256: String) : UpdatePlan()
        data class FullDownload(val assetName: String, val size: Long, val targetSha256: String, val reason: String) : UpdatePlan()
    }

    fun parseManifest(json: String): Result<XrayDeltaManifest> = runCatching {
        val root = JSONObject(json)
        val patchesArr = root.optJSONArray("patches")
        val patches = buildList {
            if (patchesArr != null) {
                for (i in 0 until patchesArr.length()) {
                    val obj = patchesArr.optJSONObject(i) ?: continue
                    val fromSha = obj.optString("fromSha256").trim().lowercase()
                    val patchName = obj.optString("patchAssetName").trim()
                    val patchSha = obj.optString("patchSha256").trim().lowercase()
                    val patchSize = obj.optLong("patchSize", -1L)
                    if (fromSha.isEmpty() || patchName.isEmpty() || patchSha.isEmpty() || patchSize <= 0L) {
                        continue
                    }
                    add(
                        PatchEntry(
                            fromVersionCode = obj.optInt("fromVersionCode", 0),
                            fromSha256 = fromSha,
                            patchAssetName = patchName,
                            patchSize = patchSize,
                            patchSha256 = patchSha
                        )
                    )
                }
            }
        }
        val fullName = root.optString("fullAssetName").trim()
        val targetSha = root.optString("targetSha256").trim().lowercase()
        val fullSize = root.optLong("fullSize", 0L)
        require(fullName.isNotEmpty()) { "Missing fullAssetName" }
        require(targetSha.isNotEmpty()) { "Missing targetSha256" }
        require(fullSize > 0L) { "Invalid fullSize" }
        XrayDeltaManifest(
            toVersionCode = root.optInt("toVersionCode", 0),
            fullAssetName = fullName,
            fullSize = fullSize,
            targetSha256 = targetSha,
            patches = patches
        )
    }

    fun selectUpdatePlan(
        manifest: XrayDeltaManifest,
        installedSha256: String?
    ): UpdatePlan {
        val normalizedBase = installedSha256?.trim()?.lowercase().orEmpty()
        if (normalizedBase.isEmpty()) {
            return UpdatePlan.FullDownload(
                assetName = manifest.fullAssetName,
                size = manifest.fullSize,
                targetSha256 = manifest.targetSha256,
                reason = "no_base_binary"
            )
        }
        if (normalizedBase == manifest.targetSha256) {
            return UpdatePlan.AlreadyCurrent(manifest.targetSha256)
        }
        val match = manifest.patches.firstOrNull { it.fromSha256 == normalizedBase }
            ?: return UpdatePlan.FullDownload(
                assetName = manifest.fullAssetName,
                size = manifest.fullSize,
                targetSha256 = manifest.targetSha256,
                reason = "no_matching_patch"
            )
        val threshold = (manifest.fullSize * MAX_DELTA_RATIO_PERCENT) / 100L
        if (match.patchSize >= threshold) {
            return UpdatePlan.FullDownload(
                assetName = manifest.fullAssetName,
                size = manifest.fullSize,
                targetSha256 = manifest.targetSha256,
                reason = "patch_too_large"
            )
        }
        return UpdatePlan.DeltaPatch(entry = match, targetSha256 = manifest.targetSha256)
    }

    /**
     * Verifies base & patch SHA-256 hashes, applies `bsdiff` patch to a temp file,
     * verifies the resulting target SHA-256, and atomically replaces [outputFile].
     * On any error or hash mismatch, leaves [outputFile] untouched and returns failure
     * so the caller can fall back to downloading the full binary.
     */
    fun applyDeltaPatch(
        baseBinaryFile: File,
        patchFile: File,
        expectedBaseSha256: String,
        expectedPatchSha256: String,
        expectedTargetSha256: String,
        outputFile: File
    ): Result<File> = runCatching {
        require(baseBinaryFile.isFile) { "Base binary missing: ${baseBinaryFile.name}" }
        require(patchFile.isFile) { "Patch file missing: ${patchFile.name}" }

        val actualBaseSha = BsPatch.sha256Hex(baseBinaryFile)
        require(actualBaseSha.equals(expectedBaseSha256.trim(), ignoreCase = true)) {
            "Base binary SHA-256 mismatch (expected $expectedBaseSha256, got $actualBaseSha)"
        }

        val actualPatchSha = BsPatch.sha256Hex(patchFile)
        require(actualPatchSha.equals(expectedPatchSha256.trim(), ignoreCase = true)) {
            "Patch SHA-256 mismatch (expected $expectedPatchSha256, got $actualPatchSha)"
        }

        val parent = outputFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmpFile = File(parent ?: baseBinaryFile.parentFile, "${outputFile.name}.tmp")
        try {
            BsPatch.patch(baseBinaryFile, patchFile, tmpFile)
            val actualTargetSha = BsPatch.sha256Hex(tmpFile)
            require(actualTargetSha.equals(expectedTargetSha256.trim(), ignoreCase = true)) {
                "Patched binary SHA-256 mismatch (expected $expectedTargetSha256, got $actualTargetSha)"
            }
            if (!tmpFile.renameTo(outputFile)) {
                tmpFile.copyTo(outputFile, overwrite = true)
                tmpFile.delete()
            }
            outputFile.setExecutable(true, true)
            outputFile
        } finally {
            if (tmpFile.exists()) {
                tmpFile.delete()
            }
        }
    }
}

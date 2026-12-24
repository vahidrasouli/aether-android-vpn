package io.aethervpn.android.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class XrayDeltaUpdaterTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    private fun sampleManifestJson(patchSize: Long = 200_000L): String = """
        {
          "toVersionCode": 176,
          "fullAssetName": "libxray-arm64-b176.so",
          "fullSize": 13000000,
          "targetSha256": "target_sha_176",
          "patches": [
            {
              "fromVersionCode": 175,
              "fromSha256": "base_sha_175",
              "patchAssetName": "xray-delta-b175-to-b176.patch",
              "patchSize": $patchSize,
              "patchSha256": "patch_sha_175_176"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun selectUpdatePlanChoosesDeltaOrFallsBackAppropriately() {
        val manifest = XrayDeltaUpdater.parseManifest(sampleManifestJson()).getOrThrow()

        val deltaPlan = XrayDeltaUpdater.selectUpdatePlan(manifest, "BASE_SHA_175")
        assertTrue(deltaPlan is XrayDeltaUpdater.UpdatePlan.DeltaPatch)
        assertEquals(
            "xray-delta-b175-to-b176.patch",
            (deltaPlan as XrayDeltaUpdater.UpdatePlan.DeltaPatch).entry.patchAssetName
        )

        val currentPlan = XrayDeltaUpdater.selectUpdatePlan(manifest, "target_sha_176")
        assertTrue(currentPlan is XrayDeltaUpdater.UpdatePlan.AlreadyCurrent)

        val missingBase = XrayDeltaUpdater.selectUpdatePlan(manifest, null)
        assertTrue(missingBase is XrayDeltaUpdater.UpdatePlan.FullDownload)
        assertEquals("no_base_binary", (missingBase as XrayDeltaUpdater.UpdatePlan.FullDownload).reason)

        val unknownBase = XrayDeltaUpdater.selectUpdatePlan(manifest, "unknown_sha")
        assertTrue(unknownBase is XrayDeltaUpdater.UpdatePlan.FullDownload)
        assertEquals("no_matching_patch", (unknownBase as XrayDeltaUpdater.UpdatePlan.FullDownload).reason)

        val oversized = XrayDeltaUpdater.parseManifest(sampleManifestJson(patchSize = 10_000_000L)).getOrThrow()
        val oversizedPlan = XrayDeltaUpdater.selectUpdatePlan(oversized, "base_sha_175")
        assertTrue(oversizedPlan is XrayDeltaUpdater.UpdatePlan.FullDownload)
        assertEquals("patch_too_large", (oversizedPlan as XrayDeltaUpdater.UpdatePlan.FullDownload).reason)
    }

    @Test
    fun applyDeltaPatchRejectsHashMismatchWithoutTouchingOutput() {
        val base = tmpDir.newFile("libxray-old.so").apply { writeText("old-xray-binary") }
        val patch = tmpDir.newFile("xray.patch").apply { writeText("not-a-valid-bsdiff") }
        val output = File(tmpDir.root, "libxray-new.so").apply { writeText("existing-good") }

        val res = XrayDeltaUpdater.applyDeltaPatch(
            baseBinaryFile = base,
            patchFile = patch,
            expectedBaseSha256 = "0000000000000000000000000000000000000000000000000000000000000000",
            expectedPatchSha256 = BsPatch.sha256Hex(patch),
            expectedTargetSha256 = "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff",
            outputFile = output
        )
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("Base binary SHA-256 mismatch") == true)
        assertEquals("existing-good", output.readText())
    }

    @Test
    fun updateManagerXrayDeltaIntegrationHandlesCurrentMissingAndMismatch() = runBlocking {
        val base = tmpDir.newFile("libxray-base.so").apply { writeText("base-bytes-b175") }
        val baseSha = BsPatch.sha256Hex(base)
        val out = File(tmpDir.root, "updates/libxray.so")
        val cacheDir = tmpDir.newFolder("cache")

        val manifestForMissing = sampleManifestJson()
        val missingRes = UpdateManager.checkAndApplyXrayDelta(
            baseXrayFile = null,
            outputFile = out,
            cacheDir = cacheDir,
            manifestFetcher = { manifestForMissing }
        )
        assertTrue(missingRes is UpdateManager.XrayDeltaResult.FallbackToFull)
        assertEquals("no_base_binary", (missingRes as UpdateManager.XrayDeltaResult.FallbackToFull).reason)

        val currentManifest = """
            {
              "toVersionCode": 176,
              "fullAssetName": "libxray-arm64-b176.so",
              "fullSize": 13000000,
              "targetSha256": "$baseSha",
              "patches": []
            }
        """.trimIndent()
        val currentRes = UpdateManager.checkAndApplyXrayDelta(
            baseXrayFile = base,
            outputFile = out,
            cacheDir = cacheDir,
            manifestFetcher = { currentManifest }
        )
        assertTrue(currentRes is UpdateManager.XrayDeltaResult.AlreadyCurrent)
        assertEquals(baseSha, (currentRes as UpdateManager.XrayDeltaResult.AlreadyCurrent).sha256)

        val badPatchFile = tmpDir.newFile("bad.patch").apply { writeText("corrupt-patch-bytes") }
        val mismatchManifest = """
            {
              "toVersionCode": 176,
              "fullAssetName": "libxray-arm64-b176.so",
              "fullSize": 13000000,
              "targetSha256": "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff",
              "patches": [
                {
                  "fromVersionCode": 175,
                  "fromSha256": "$baseSha",
                  "patchAssetName": "xray-delta-b175-to-b176.patch",
                  "patchSize": 100,
                  "patchSha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
                }
              ]
            }
        """.trimIndent()
        val mismatchRes = UpdateManager.checkAndApplyXrayDelta(
            baseXrayFile = base,
            outputFile = out,
            cacheDir = cacheDir,
            manifestFetcher = { mismatchManifest },
            patchDownloader = { _, _, _ -> Result.success(badPatchFile) }
        )
        assertTrue(mismatchRes is UpdateManager.XrayDeltaResult.FallbackToFull)
        assertTrue((mismatchRes as UpdateManager.XrayDeltaResult.FallbackToFull).reason.startsWith("patch_apply_failed:"))
    }
}

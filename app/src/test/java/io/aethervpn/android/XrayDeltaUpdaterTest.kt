package io.aethervpn.android.core

import kotlinx.coroutines.runBlocking
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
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

    private fun writeOfft(out: ByteArrayOutputStream, value: Long) {
        var y = if (value < 0) -value else value
        val buf = ByteArray(8)
        for (i in 0..7) {
            buf[i] = (y and 0xFFL).toByte()
            y = y ushr 8
        }
        if (value < 0) buf[7] = (buf[7].toInt() or 0x80).toByte()
        out.write(buf)
    }

    private fun makeBsdiffReplacePatch(targetBytes: ByteArray): ByteArray {
        val ctrlRaw = ByteArrayOutputStream()
        writeOfft(ctrlRaw, 0L) // diff len
        writeOfft(ctrlRaw, targetBytes.size.toLong()) // extra len
        writeOfft(ctrlRaw, 0L) // seek

        val ctrlBz = ByteArrayOutputStream().also { baos ->
            BZip2CompressorOutputStream(baos).use { it.write(ctrlRaw.toByteArray()) }
        }.toByteArray()
        val diffBz = ByteArrayOutputStream().also { baos ->
            BZip2CompressorOutputStream(baos).use { it.write(ByteArray(0)) }
        }.toByteArray()
        val extraBz = ByteArrayOutputStream().also { baos ->
            BZip2CompressorOutputStream(baos).use { it.write(targetBytes) }
        }.toByteArray()

        val out = ByteArrayOutputStream()
        out.write("BSDIFF40".toByteArray(Charsets.US_ASCII))
        writeOfft(out, ctrlBz.size.toLong())
        writeOfft(out, diffBz.size.toLong())
        writeOfft(out, targetBytes.size.toLong())
        out.write(ctrlBz)
        out.write(diffBz)
        out.write(extraBz)
        return out.toByteArray()
    }

    @Test
    fun splitDeltaManifestSelectionPrefersSmallerSplitOverFullDelta() {
        val shaA = "a".repeat(64)
        val shaB = "b".repeat(64)
        val shaC = "c".repeat(64)
        val shaD = "d".repeat(64)
        val shaE = "e".repeat(64)
        val shaF = "f".repeat(64)

        val json = """
            {
              "toVersionCode": 182,
              "toVersionName": "1.1.0-debug-b182",
              "fullAssetName": "aether-android-arm64-v1.1.0-debug-b182.apk",
              "fullSize": 35000000,
              "targetApkSha256": "$shaA",
              "patches": [
                {
                  "fromVersionCode": 181,
                  "patchAssetName": "delta-b181-to-b182.patch",
                  "patchSize": 13900000,
                  "patchSha256": "$shaB"
                }
              ],
              "splitPatches": [
                {
                  "fromVersionCode": 181,
                  "apkNoXrayPatchAssetName": "apk-no-xray-b181-to-b182.patch",
                  "apkNoXrayPatchSize": 750000,
                  "apkNoXrayPatchSha256": "$shaC",
                  "xrayPatchAssetName": "xray-delta-b181-to-b182.patch",
                  "xrayPatchSize": 546000,
                  "xrayPatchSha256": "$shaD",
                  "xrayUnchanged": false,
                  "combinedSize": 1296000,
                  "oldXrayDataOffset": 100,
                  "oldXrayCompressedSize": 200,
                  "newXrayDataOffset": 110,
                  "newXrayCompressedSize": 210,
                  "newXrayCompressedSha256": "$shaE",
                  "newXrayRawSha256": "$shaF",
                  "xrayDeflateLevel": 6,
                  "xrayDeflateMemLevel": 8
                }
              ]
            }
        """.trimIndent()

        val fullAssets = mapOf(
            "delta-b181-to-b182.patch" to "https://example.com/full.patch",
            "apk-no-xray-b181-to-b182.patch" to "https://example.com/no-xray.patch",
            "xray-delta-b181-to-b182.patch" to "https://example.com/xray.patch"
        )
        val manifest = UpdateManager.parseDeltaManifest(json, 181, fullAssets)
        assertNotNull(manifest)
        assertNotNull(manifest!!.matchedSplitPatch)
        assertTrue(UpdateManager.shouldPreferSplitDelta(manifest, 181))

        // Missing xray-delta asset URL must cleanly disable split delta so full delta is used.
        val missingXrayAssets = mapOf(
            "delta-b181-to-b182.patch" to "https://example.com/full.patch",
            "apk-no-xray-b181-to-b182.patch" to "https://example.com/no-xray.patch"
        )
        val fallbackManifest = UpdateManager.parseDeltaManifest(json, 181, missingXrayAssets)
        assertNotNull(fallbackManifest)
        assertNull(fallbackManifest!!.matchedSplitPatch)
        assertFalse(UpdateManager.shouldPreferSplitDelta(fallbackManifest, 181))
    }

    @Test
    fun splitDeltaReassemblyBitExactAndRejectsHashMismatch() {
        val oldPrefix = "OLD-PREFIX-DEX-RES-".toByteArray(Charsets.US_ASCII)
        val oldXrayRaw = "OLD-LIBXRAY-UNCOMPRESSED-PAYLOAD-1234567890".repeat(16).toByteArray(Charsets.US_ASCII)
        val oldSuffix = "-OLD-SUFFIX-SIGBLOCK-EOCD".toByteArray(Charsets.US_ASCII)

        val newPrefix = "NEW-PREFIX-DEX-RES-V2-".toByteArray(Charsets.US_ASCII)
        val newXrayRaw = "NEW-LIBXRAY-UNCOMPRESSED-PAYLOAD-ABCDEFGHIJ".repeat(16).toByteArray(Charsets.US_ASCII)
        val newSuffix = "-NEW-SUFFIX-SIGBLOCK-EOCD-V2".toByteArray(Charsets.US_ASCII)

        val oldXrayFile = tmpDir.newFile("old-xray.so").apply { writeBytes(oldXrayRaw) }
        val oldXrayDefl = tmpDir.newFile("old-xray.deflate")
        UpdateManager.deflateRaw(oldXrayFile, oldXrayDefl, 6)
        val oldApkBytes = oldPrefix + oldXrayDefl.readBytes() + oldSuffix
        val baseApkFile = tmpDir.newFile("base.apk").apply { writeBytes(oldApkBytes) }

        val newXrayFile = tmpDir.newFile("new-xray.so").apply { writeBytes(newXrayRaw) }
        val newXrayDefl = tmpDir.newFile("new-xray.deflate")
        UpdateManager.deflateRaw(newXrayFile, newXrayDefl, 6)
        val newXrayDeflBytes = newXrayDefl.readBytes()
        val targetApkBytes = newPrefix + newXrayDeflBytes + newSuffix
        val targetApkSha = BsPatch.sha256Hex(tmpDir.newFile("ref-target.apk").apply { writeBytes(targetApkBytes) })

        val apkNoXrayPatchFile = tmpDir.newFile("apk-no-xray.patch").apply {
            writeBytes(makeBsdiffReplacePatch(newPrefix + newSuffix))
        }
        val xrayPatchFile = tmpDir.newFile("xray.patch").apply {
            writeBytes(makeBsdiffReplacePatch(newXrayRaw))
        }

        val split = SplitDeltaPatchEntry(
            fromVersionCode = 181,
            apkNoXrayPatchAssetName = "apk-no-xray.patch",
            apkNoXrayPatchSize = apkNoXrayPatchFile.length(),
            apkNoXrayPatchSha256 = BsPatch.sha256Hex(apkNoXrayPatchFile),
            xrayPatchAssetName = "xray.patch",
            xrayPatchSize = xrayPatchFile.length(),
            xrayPatchSha256 = BsPatch.sha256Hex(xrayPatchFile),
            xrayUnchanged = false,
            combinedSize = apkNoXrayPatchFile.length() + xrayPatchFile.length(),
            oldXrayDataOffset = oldPrefix.size.toLong(),
            oldXrayCompressedSize = oldXrayDefl.length(),
            newXrayDataOffset = newPrefix.size.toLong(),
            newXrayCompressedSize = newXrayDeflBytes.size.toLong(),
            newXrayCompressedSha256 = BsPatch.sha256Hex(newXrayDefl),
            newXrayRawSha256 = BsPatch.sha256Hex(newXrayFile),
            xrayDeflateLevel = 6,
            xrayDeflateMemLevel = 8
        )

        val outputApk = File(tmpDir.root, "out/target.apk")
        val workDir = tmpDir.newFolder("split-work")
        val okRes = UpdateManager.applySplitDeltaPatch(
            baseApkFile = baseApkFile,
            baseXrayFile = oldXrayFile,
            apkNoXrayPatchFile = apkNoXrayPatchFile,
            xrayPatchFile = xrayPatchFile,
            split = split,
            targetApkSha256 = targetApkSha,
            outputApkFile = outputApk,
            workDir = workDir
        )
        assertTrue("Expected split reassembly to succeed: ${okRes.exceptionOrNull()}", okRes.isSuccess)
        assertArrayEquals(targetApkBytes, outputApk.readBytes())

        // Wrong target APK SHA must fail and leave existing output untouched.
        outputApk.writeText("keep-me")
        val badRes = UpdateManager.applySplitDeltaPatch(
            baseApkFile = baseApkFile,
            baseXrayFile = oldXrayFile,
            apkNoXrayPatchFile = apkNoXrayPatchFile,
            xrayPatchFile = xrayPatchFile,
            split = split,
            targetApkSha256 = "0".repeat(64),
            outputApkFile = outputApk,
            workDir = workDir
        )
        assertTrue(badRes.isFailure)
        assertEquals("keep-me", outputApk.readText())
    }

    @Test
    fun parseDebugManifestResponsePopulatesSplitPatchUrls() {
        val shaA = "a".repeat(64)
        val shaB = "b".repeat(64)
        val shaC = "c".repeat(64)
        val shaD = "d".repeat(64)
        val shaE = "e".repeat(64)
        val baseUrl = "https://cdn.example.com/debug-latest"
        val apkPatchName = "apk-no-xray-b185-to-b186.patch"
        val xrayPatchName = "xray-delta-b185-to-b186.patch"
        val manifestJson = """
            {
              "toVersionCode": 186,
              "toVersionName": "v1.1.0-debug.b186-1234567",
              "fullAssetName": "aether-android-arm64-v1.1.0-debug-b186.apk",
              "fullSize": 35017307,
              "targetApkSha256": "$shaA",
              "patches": [
                {
                  "fromVersionCode": 185,
                  "patchAssetName": "delta-b185-to-b186.patch",
                  "patchSize": 13093228,
                  "patchSha256": "$shaB"
                }
              ],
              "splitPatches": [
                {
                  "fromVersionCode": 185,
                  "apkNoXrayPatchAssetName": "$apkPatchName",
                  "apkNoXrayPatchSize": 12000,
                  "apkNoXrayPatchSha256": "$shaC",
                  "xrayUnchanged": false,
                  "xrayPatchAssetName": "$xrayPatchName",
                  "xrayPatchSize": 640000,
                  "xrayPatchSha256": "$shaD",
                  "combinedSize": 652000,
                  "oldXrayDataOffset": 1000,
                  "oldXrayCompressedSize": 12000000,
                  "newXrayDataOffset": 1024,
                  "newXrayCompressedSize": 12000100,
                  "newXrayCompressedSha256": "$shaE",
                  "newXrayRawSha256": "$shaB",
                  "xrayDeflateLevel": 1,
                  "xrayDeflateMemLevel": 8
                }
              ]
            }
        """.trimIndent()

        val result = UpdateManager.parseDebugManifestResponse(
            manifestJson = manifestJson,
            currentVersion = "1.1.0-debug.b185-0000000",
            currentVersionCode = 185,
            cdnBaseUrl = baseUrl
        )
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val split = (result as UpdateCheckResult.UpdateAvailable).release.deltaManifest?.matchedSplitPatch
        assertNotNull(split)
        assertEquals("$baseUrl/$apkPatchName", split!!.apkNoXrayPatchDownloadUrl)
        assertEquals("$baseUrl/$xrayPatchName", split.xrayPatchDownloadUrl)
        assertFalse(split.xrayUnchanged)
    }

    @Test
    fun resolveBaseXrayFileFindsNativeLibDirAndArm64Fallback() {
        val root = tmpDir.newFolder("xray-resolve-test")
        val baseApk = File(root, "base.apk").apply { writeText("apk") }
        val nativeDir = File(root, "nativeLib").apply { mkdirs() }
        val nativeXray = File(nativeDir, XrayConfigBuilder.BINARY_NAME).apply { writeText("native") }

        val arm64Dir = File(root, "lib/arm64").apply { mkdirs() }
        val arm64Xray = File(arm64Dir, XrayConfigBuilder.BINARY_NAME).apply { writeText("arm64") }

        val arm64V8aDir = File(root, "lib/arm64-v8a").apply { mkdirs() }
        val arm64V8aXray = File(arm64V8aDir, XrayConfigBuilder.BINARY_NAME).apply { writeText("v8a") }

        // 1. Prefers explicit nativeLibraryDir when present
        assertEquals(nativeXray.absolutePath, UpdateManager.resolveBaseXrayFile(baseApk, nativeDir.absolutePath)?.absolutePath)

        // 2. Falls back to standard Android lib/arm64 next to base.apk
        assertEquals(arm64Xray.absolutePath, UpdateManager.resolveBaseXrayFile(baseApk, null)?.absolutePath)

        // 3. Falls back to legacy lib/arm64-v8a when lib/arm64 is absent
        arm64Xray.delete()
        assertEquals(arm64V8aXray.absolutePath, UpdateManager.resolveBaseXrayFile(baseApk, null)?.absolutePath)
    }
}

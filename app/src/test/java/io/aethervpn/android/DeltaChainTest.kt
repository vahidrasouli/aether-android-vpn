package io.aethervpn.android

import io.aethervpn.android.core.BaseApkIdentity
import io.aethervpn.android.core.BsPatch
import io.aethervpn.android.core.DeltaChainStep
import io.aethervpn.android.core.DeltaManifest
import io.aethervpn.android.core.DeltaPatchEntry
import io.aethervpn.android.core.ReleaseInfo
import io.aethervpn.android.core.SplitDeltaPatchEntry
import io.aethervpn.android.core.UpdateManager
import io.aethervpn.android.core.UpdatePath
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DeltaChainTest {

    private fun sha(hexDigit: Char): String = hexDigit.toString().repeat(64)

    private fun fullPatch(
        from: Int,
        to: Int,
        fromSize: Long,
        fromSha: String,
        toSize: Long,
        toSha: String,
        patchSize: Long = 500_000L
    ) = DeltaPatchEntry(
        fromVersionCode = from,
        toVersionCode = to,
        patchAssetName = "delta-b$from-to-b$to.patch",
        patchSize = patchSize,
        patchSha256 = sha('f'),
        patchDownloadUrl = "https://example.com/delta-b$from-to-b$to.patch",
        fromApkSize = fromSize,
        fromApkSha256 = fromSha,
        toApkSize = toSize,
        toApkSha256 = toSha
    )

    private fun splitPatch(
        from: Int,
        to: Int,
        fromSize: Long,
        fromSha: String,
        toSize: Long,
        toSha: String,
        apkSize: Long = 300_000L,
        xrayUnchanged: Boolean = true,
        xraySize: Long = 0L
    ) = SplitDeltaPatchEntry(
        fromVersionCode = from,
        toVersionCode = to,
        apkNoXrayPatchAssetName = "apk-no-xray-b$from-to-b$to.patch",
        apkNoXrayPatchSize = apkSize,
        apkNoXrayPatchSha256 = sha('a'),
        apkNoXrayPatchDownloadUrl = "https://example.com/apk-no-xray-b$from-to-b$to.patch",
        xrayPatchAssetName = if (xrayUnchanged) "" else "xray-delta-b$from-to-b$to.patch",
        xrayPatchSize = if (xrayUnchanged) 0L else xraySize,
        xrayPatchSha256 = if (xrayUnchanged) "" else sha('b'),
        xrayPatchDownloadUrl = if (xrayUnchanged) null else "https://example.com/xray-delta-b$from-to-b$to.patch",
        xrayUnchanged = xrayUnchanged,
        combinedSize = apkSize + if (xrayUnchanged) 0L else xraySize,
        oldXrayDataOffset = 0L,
        oldXrayCompressedSize = 100L,
        newXrayDataOffset = 0L,
        newXrayCompressedSize = 100L,
        newXrayCompressedSha256 = sha('c'),
        newXrayRawSha256 = if (xrayUnchanged) "" else sha('d'),
        xrayDeflateLevel = 1,
        xrayDeflateMemLevel = 8,
        fromApkSize = fromSize,
        fromApkSha256 = fromSha,
        oldXrayRawSha256 = if (xrayUnchanged) "" else sha('e'),
        toApkSize = toSize,
        toApkSha256 = toSha
    )

    private fun releaseOf(manifest: DeltaManifest) = ReleaseInfo(
        tagName = "debug-latest",
        versionName = manifest.toVersionName,
        releaseNotes = "",
        apkDownloadUrl = "https://example.com/${manifest.fullAssetName}",
        apkFileName = manifest.fullAssetName,
        htmlUrl = "https://example.com/release",
        deltaManifest = manifest
    )

    @Test
    fun oneStepDirectDeltaRemainsSingleStepPlan() {
        val baseId = BaseApkIdentity(282, 35_000_000L, sha('1'))
        val patch = fullPatch(282, 283, 35_000_000L, sha('1'), 35_100_000L, sha('2'), 800_000L)
        val manifest = DeltaManifest(
            toVersionCode = 283,
            toVersionName = "1.1.0-debug-b283",
            fullAssetName = "app-b283.apk",
            fullSize = 35_100_000L,
            targetApkSha256 = sha('2'),
            matchedPatch = patch,
            allPatches = listOf(patch)
        )
        val plan = UpdateManager.selectUpdatePlan(releaseOf(manifest), 282, baseId)
        assertEquals(UpdatePath.FULL_DELTA, plan.path)
        assertEquals(800_000L, plan.downloadBytes)
    }

    @Test
    fun multiStepMixedChainResolvesAndPrefersSplitWhenSmaller() {
        val baseId = BaseApkIdentity(281, 35_000_000L, sha('1'))
        val s1 = splitPatch(281, 282, 35_000_000L, sha('1'), 35_050_000L, sha('2'), apkSize = 350_000L, xrayUnchanged = true)
        val f1 = fullPatch(281, 282, 35_000_000L, sha('1'), 35_050_000L, sha('2'), patchSize = 900_000L)
        val f2 = fullPatch(282, 283, 35_050_000L, sha('2'), 35_100_000L, sha('3'), patchSize = 700_000L)

        val manifest = DeltaManifest(
            toVersionCode = 283,
            toVersionName = "1.1.0-debug-b283",
            fullAssetName = "app-b283.apk",
            fullSize = 35_100_000L,
            targetApkSha256 = sha('3'),
            allPatches = listOf(f1, f2),
            allSplitPatches = listOf(s1)
        )
        val plan = UpdateManager.selectUpdatePlan(releaseOf(manifest), 281, baseId)
        assertEquals(UpdatePath.CHAINED_DELTA, plan.path)
        assertEquals(2, plan.chainSteps.size)
        assertTrue("First step should use smaller split patch", plan.chainSteps[0].isSplit)
        assertFalse("Second step should use full patch", plan.chainSteps[1].isSplit)
        assertEquals(1_050_000L, plan.downloadBytes)
        // xrayUnchanged step 1 skips xray patch, so total partFiles = apk-no-xray + full delta
        assertEquals(2, plan.partFiles.size)
    }

    @Test
    fun missingMiddleLinkFallsBackToFullApk() {
        val baseId = BaseApkIdentity(280, 35_000_000L, sha('0'))
        // Missing 281 -> 282 link
        val p1 = fullPatch(280, 281, 35_000_000L, sha('0'), 35_020_000L, sha('1'), 400_000L)
        val p3 = fullPatch(282, 283, 35_050_000L, sha('2'), 35_100_000L, sha('3'), 400_000L)
        val manifest = DeltaManifest(
            toVersionCode = 283,
            toVersionName = "1.1.0-debug-b283",
            fullAssetName = "app-b283.apk",
            fullSize = 35_100_000L,
            targetApkSha256 = sha('3'),
            allPatches = listOf(p1, p3)
        )
        val plan = UpdateManager.selectUpdatePlan(releaseOf(manifest), 280, baseId)
        assertEquals(UpdatePath.FULL_APK, plan.path)
    }

    @Test
    fun capExceededOverTwentyStepsFallsBackToFullApk() {
        val steps = 21
        val baseId = BaseApkIdentity(100, 35_000_000L, sha('a'))
        val patches = (0 until steps).map { i ->
            val from = 100 + i
            val to = from + 1
            val fromSha = "%064x".format(i + 10)
            val toSha = "%064x".format(i + 11)
            fullPatch(from, to, 35_000_000L + i, fromSha, 35_000_000L + i + 1, toSha, 100_000L)
        }
        val manifest = DeltaManifest(
            toVersionCode = 100 + steps,
            toVersionName = "1.1.0-debug-b${100 + steps}",
            fullAssetName = "app-b${100 + steps}.apk",
            fullSize = 35_000_000L + steps,
            targetApkSha256 = "%064x".format(steps + 10),
            allPatches = patches
        )
        val plan = UpdateManager.selectUpdatePlan(
            releaseOf(manifest),
            100,
            BaseApkIdentity(100, 35_000_000L, "%064x".format(10))
        )
        assertEquals(UpdatePath.FULL_APK, plan.path)
        assertEquals("chain_cap_exceeded", plan.reasonCode)
    }

    @Test
    fun corruptMiddlePatchAbortsChainAndCleansIntermediates() = runBlocking {
        val tmpDir = Files.createTempDirectory("delta-chain-test").toFile()
        try {
            val baseFile = File(tmpDir, "base.apk").apply { writeText("v1-bytes") }
            val step1Expected = File(tmpDir, "expected1.apk").apply { writeText("v2-bytes") }
            val step2Expected = File(tmpDir, "expected2.apk").apply { writeText("v3-bytes") }
            val targetFile = File(tmpDir, "final.apk")
            val workDir = File(tmpDir, "work").apply { mkdirs() }

            val step1Sha = BsPatch.sha256Hex(step1Expected)
            val step2Sha = BsPatch.sha256Hex(step2Expected)

            val chain = listOf(
                DeltaChainStep(1, 2, step1Expected.length(), step1Sha),
                DeltaChainStep(2, 3, step2Expected.length(), step2Sha)
            )
            val res = UpdateManager.executeDeltaChain(
                chain = chain,
                initialBaseApk = baseFile,
                workDir = workDir,
                targetFile = targetFile,
                expectedFinalSize = step2Expected.length(),
                expectedFinalSha256 = step2Sha
            ) { step, _, stepOut ->
                if (step.toVersionCode == 2) {
                    stepOut.writeText("v2-bytes")
                } else {
                    // Corrupt middle/final step bytes
                    stepOut.writeText("CORRUPT!!")
                }
                Result.success(stepOut)
            }
            assertTrue("Corrupt step must fail chain so caller falls back to full APK", res.isFailure)
            assertFalse("Target file must be removed on failure", targetFile.exists())
            assertFalse("Intermediate APK must be cleaned up on failure", File(workDir, "chain-step-2.apk").exists())
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}

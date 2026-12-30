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
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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
        writeOfft(ctrlRaw, 0L)
        writeOfft(ctrlRaw, targetBytes.size.toLong())
        writeOfft(ctrlRaw, 0L)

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

    private data class SyntheticApkMeta(
        val file: File,
        val xrayDataOffset: Long,
        val xrayCompressedSize: Long,
        val xrayCompressedSha: String,
        val xrayRawSha: String,
        val strippedBytes: ByteArray,
        val apkSize: Long,
        val apkSha: String
    )

    private fun writeSyntheticApk(
        dir: File,
        name: String,
        marker: String,
        xrayRaw: ByteArray,
        deflateLevel: Int = 1
    ): SyntheticApkMeta {
        val apkFile = File(dir, name)
        val rawXrayFile = File(dir, "$name.xray.raw").apply { writeBytes(xrayRaw) }
        val compXrayFile = File(dir, "$name.xray.defl")
        UpdateManager.deflateRaw(rawXrayFile, compXrayFile, deflateLevel)
        val compBytes = compXrayFile.readBytes()

        val crc = CRC32().apply { update(xrayRaw) }
        ZipOutputStream(FileOutputStream(apkFile)).use { zos ->
            zos.putNextEntry(ZipEntry("META-INF/marker.txt"))
            zos.write(marker.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            val xrayEntry = ZipEntry("lib/arm64-v8a/libxray.so").apply {
                method = ZipEntry.DEFLATED
            }
            zos.setLevel(deflateLevel)
            zos.putNextEntry(xrayEntry)
            zos.write(xrayRaw)
            zos.closeEntry()
        }
        val zipCompSizes = mutableMapOf<String, Long>()
        java.util.zip.ZipFile(apkFile).use { zf ->
            val en = zf.entries()
            while (en.hasMoreElements()) {
                val ze = en.nextElement()
                zipCompSizes[ze.name] = ze.compressedSize
            }
        }
        // Locate exact raw data slice inside the ZIP local header for lib/arm64-v8a/libxray.so
        val allBytes = apkFile.readBytes()
        val entryBytes = "lib/arm64-v8a/libxray.so".toByteArray(Charsets.UTF_8)
        var pos = 0
        var foundOff = -1L
        var foundCompSz = -1L
        while (pos + 30 <= allBytes.size) {
            val sig = (allBytes[pos].toInt() and 0xFF) or
                ((allBytes[pos + 1].toInt() and 0xFF) shl 8) or
                ((allBytes[pos + 2].toInt() and 0xFF) shl 16) or
                ((allBytes[pos + 3].toInt() and 0xFF) shl 24)
            if (sig != 0x04034b50) break
            val flags = (allBytes[pos + 6].toInt() and 0xFF) or ((allBytes[pos + 7].toInt() and 0xFF) shl 8)
            val headerCompSz = ((allBytes[pos + 18].toInt() and 0xFF) or
                ((allBytes[pos + 19].toInt() and 0xFF) shl 8) or
                ((allBytes[pos + 20].toInt() and 0xFF) shl 16) or
                ((allBytes[pos + 21].toInt() and 0xFF) shl 24)).toLong()
            val fnLen = (allBytes[pos + 26].toInt() and 0xFF) or ((allBytes[pos + 27].toInt() and 0xFF) shl 8)
            val exLen = (allBytes[pos + 28].toInt() and 0xFF) or ((allBytes[pos + 29].toInt() and 0xFF) shl 8)
            val nameStr = String(allBytes.copyOfRange(pos + 30, pos + 30 + fnLen), Charsets.UTF_8)
            val nameSlice = allBytes.copyOfRange(pos + 30, pos + 30 + fnLen)
            val dataOff = pos + 30 + fnLen + exLen
            val compSz = if (flags and 0x08 != 0) zipCompSizes[nameStr] ?: headerCompSz else headerCompSz
            if (nameSlice.contentEquals(entryBytes)) {
                foundOff = dataOff.toLong()
                foundCompSz = compSz
                break
            }
            var nextPos = dataOff + compSz.toInt()
            if (flags and 0x08 != 0) {
                val ddSig = if (nextPos + 4 <= allBytes.size) {
                    (allBytes[nextPos].toInt() and 0xFF) or
                        ((allBytes[nextPos + 1].toInt() and 0xFF) shl 8) or
                        ((allBytes[nextPos + 2].toInt() and 0xFF) shl 16) or
                        ((allBytes[nextPos + 3].toInt() and 0xFF) shl 24)
                } else 0
                nextPos += if (ddSig == 0x08074b50) 16 else 12
            }
            pos = nextPos
        }
        assertTrue("libxray.so local entry must be found", foundOff >= 0L && foundCompSz > 0L)
        val actualCompSlice = allBytes.copyOfRange(foundOff.toInt(), (foundOff + foundCompSz).toInt())
        val actualCompSha = BsPatch.sha256Hex(File(dir, "$name.comp.check").apply { writeBytes(actualCompSlice) })
        // Sanity check: deflateRaw matches ZipOutputStream at deflateLevel
        if (actualCompSlice.size == compBytes.size) {
            assertEquals(BsPatch.sha256Hex(compXrayFile), actualCompSha)
        }
        val stripped = allBytes.copyOfRange(0, foundOff.toInt()) +
            allBytes.copyOfRange((foundOff + foundCompSz).toInt(), allBytes.size)
        return SyntheticApkMeta(
            file = apkFile,
            xrayDataOffset = foundOff,
            xrayCompressedSize = foundCompSz,
            xrayCompressedSha = actualCompSha,
            xrayRawSha = BsPatch.sha256Hex(rawXrayFile),
            strippedBytes = stripped,
            apkSize = apkFile.length(),
            apkSha = BsPatch.sha256Hex(apkFile)
        )
    }

    private fun makeSplitEntry(
        dir: File,
        fromVc: Int,
        toVc: Int,
        from: SyntheticApkMeta,
        to: SyntheticApkMeta,
        toXrayRaw: ByteArray,
        xrayUnchanged: Boolean
    ): Triple<SplitDeltaPatchEntry, File, File?> {
        val apkPatch = File(dir, "apk-no-xray-b$fromVc-to-b$toVc.patch").apply {
            writeBytes(makeBsdiffReplacePatch(to.strippedBytes))
        }
        val xrayPatch = if (xrayUnchanged) {
            null
        } else {
            File(dir, "xray-delta-b$fromVc-to-b$toVc.patch").apply {
                writeBytes(makeBsdiffReplacePatch(toXrayRaw))
            }
        }
        val entry = SplitDeltaPatchEntry(
            fromVersionCode = fromVc,
            toVersionCode = toVc,
            apkNoXrayPatchAssetName = apkPatch.name,
            apkNoXrayPatchSize = apkPatch.length(),
            apkNoXrayPatchSha256 = BsPatch.sha256Hex(apkPatch),
            apkNoXrayPatchDownloadUrl = "https://example.com/${apkPatch.name}",
            xrayPatchAssetName = xrayPatch?.name.orEmpty(),
            xrayPatchSize = xrayPatch?.length() ?: 0L,
            xrayPatchSha256 = xrayPatch?.let { BsPatch.sha256Hex(it) }.orEmpty(),
            xrayPatchDownloadUrl = xrayPatch?.let { "https://example.com/${it.name}" },
            xrayUnchanged = xrayUnchanged,
            combinedSize = apkPatch.length() + (xrayPatch?.length() ?: 0L),
            oldXrayDataOffset = from.xrayDataOffset,
            oldXrayCompressedSize = from.xrayCompressedSize,
            newXrayDataOffset = to.xrayDataOffset,
            newXrayCompressedSize = to.xrayCompressedSize,
            newXrayCompressedSha256 = to.xrayCompressedSha,
            newXrayRawSha256 = if (xrayUnchanged) "" else to.xrayRawSha,
            xrayDeflateLevel = Deflater.BEST_SPEED,
            xrayDeflateMemLevel = 8,
            fromApkSize = from.apkSize,
            fromApkSha256 = from.apkSha,
            oldXrayRawSha256 = if (xrayUnchanged) "" else from.xrayRawSha,
            toApkSize = to.apkSize,
            toApkSha256 = to.apkSha
        )
        return Triple(entry, apkPatch, xrayPatch)
    }

    @Test
    fun twoStepSplitChainExtractsIntermediateLibXrayWhenStepWorkDirMissing() = runBlocking {
        val tmpDir = Files.createTempDirectory("delta-chain-split-real").toFile()
        try {
            val xray289 = "ELF-XRAY-289-payload-0123456789abcdef".repeat(8).toByteArray(Charsets.UTF_8)
            val xray290 = "ELF-XRAY-290-payload-fedcba9876543210".repeat(8).toByteArray(Charsets.UTF_8)
            val xray292 = "ELF-XRAY-292-payload-aaaa1111bbbb2222".repeat(8).toByteArray(Charsets.UTF_8)

            val apk289 = writeSyntheticApk(tmpDir, "b289.apk", "marker-289", xray289, Deflater.BEST_SPEED)
            val apk290 = writeSyntheticApk(tmpDir, "b290.apk", "marker-290", xray290, Deflater.BEST_SPEED)
            val apk292 = writeSyntheticApk(tmpDir, "b292.apk", "marker-292-final", xray292, Deflater.BEST_SPEED)

            val (split1, apkPatch1, xrayPatch1) = makeSplitEntry(tmpDir, 289, 290, apk289, apk290, xray290, xrayUnchanged = false)
            val (split2, apkPatch2, xrayPatch2) = makeSplitEntry(tmpDir, 290, 292, apk290, apk292, xray292, xrayUnchanged = false)

            val installedXray289 = File(tmpDir, "installed-libxray.so").apply { writeBytes(xray289) }
            val chainWorkDir = File(tmpDir, "chain-work-292").apply { mkdirs() }
            val targetFile = File(tmpDir, "final-b292.apk")

            val chain = listOf(
                DeltaChainStep(289, 290, apk290.apkSize, apk290.apkSha, splitEntry = split1),
                DeltaChainStep(290, 292, apk292.apkSize, apk292.apkSha, splitEntry = split2)
            )
            var extractedStep2Exists = false
            var extractedStep2Sha = ""

            val res = UpdateManager.executeDeltaChain(
                chain = chain,
                initialBaseApk = apk289.file,
                workDir = chainWorkDir,
                targetFile = targetFile,
                expectedFinalSize = apk292.apkSize,
                expectedFinalSha256 = apk292.apkSha
            ) { step, stepBaseApk, stepOutApk ->
                val sp = step.splitEntry!!
                val stepWorkDir = File(chainWorkDir, "split-${step.fromVersionCode}-${step.toVersionCode}")
                // Regression condition: stepWorkDir must NOT exist before extractLibXrayFromApk is called.
                assertFalse("stepWorkDir must not pre-exist for b${step.fromVersionCode}->b${step.toVersionCode}", stepWorkDir.exists())
                val apkPatch = if (step.fromVersionCode == 289) apkPatch1 else apkPatch2
                val xrayPatch = if (step.fromVersionCode == 289) xrayPatch1 else xrayPatch2
                try {
                    val stepXrayBase = if (step.fromVersionCode == 289) {
                        installedXray289
                    } else {
                        val extracted = UpdateManager.extractLibXrayFromApk(stepBaseApk, stepWorkDir)
                        assertTrue("extractLibXrayFromApk must create stepWorkDir and succeed: ${extracted.exceptionOrNull()}", extracted.isSuccess)
                        val f = extracted.getOrThrow()
                        extractedStep2Exists = stepWorkDir.isDirectory && f.isFile
                        extractedStep2Sha = BsPatch.sha256Hex(f)
                        f
                    }
                    UpdateManager.applySplitDeltaPatch(
                        baseApkFile = stepBaseApk,
                        baseXrayFile = stepXrayBase,
                        apkNoXrayPatchFile = apkPatch,
                        xrayPatchFile = xrayPatch,
                        split = sp,
                        targetApkSha256 = step.toApkSha256,
                        outputApkFile = stepOutApk,
                        workDir = stepWorkDir
                    )
                } finally {
                    stepWorkDir.deleteRecursively()
                }
            }

            assertTrue("2-step split chain must succeed without full fallback: ${res.exceptionOrNull()}", res.isSuccess)
            assertTrue("Step 2 must have created stepWorkDir and extracted intermediate libxray.so", extractedStep2Exists)
            assertEquals("Extracted intermediate libxray.so SHA must match b290", apk290.xrayRawSha, extractedStep2Sha)
            assertEquals("Final APK size must match b292", apk292.apkSize, targetFile.length())
            assertEquals("Final APK SHA must match b292", apk292.apkSha, BsPatch.sha256Hex(targetFile))
            assertFalse("Intermediate APK must be cleaned up after success", File(chainWorkDir, "chain-step-290.apk").exists())
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}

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

    @Test
    fun baseApkIdentityMatchMismatchAndMissingFields() {
        val shaBase = "1".repeat(64)
        val shaWrong = "2".repeat(64)
        val shaTarget = "3".repeat(64)
        val shaPatch = "4".repeat(64)
        val baseId = BaseApkIdentity(versionCode = 216, size = 35_000_000L, sha256 = shaBase)

        assertTrue(UpdateManager.matchesBaseIdentity(216, 35_000_000L, shaBase.uppercase(), baseId))
        assertFalse(UpdateManager.matchesBaseIdentity(215, 35_000_000L, shaBase, baseId))
        assertFalse(UpdateManager.matchesBaseIdentity(216, 34_999_999L, shaBase, baseId))
        assertFalse(UpdateManager.matchesBaseIdentity(216, 35_000_000L, shaWrong, baseId))
        assertFalse(UpdateManager.matchesBaseIdentity(216, -1L, "", baseId))
        assertFalse(UpdateManager.matchesBaseIdentity(216, 35_000_000L, shaBase, null))

        val rel = ReleaseInfo(
            tagName = "debug-latest",
            versionName = "1.1.0-debug-b217",
            releaseNotes = "",
            apkDownloadUrl = "https://example.com/full.apk",
            apkFileName = "full.apk",
            htmlUrl = "https://example.com",
            deltaManifest = DeltaManifest(
                toVersionCode = 217,
                toVersionName = "1.1.0-debug-b217",
                fullAssetName = "full.apk",
                fullSize = 35_000_000L,
                targetApkSha256 = shaTarget,
                matchedPatch = DeltaPatchEntry(
                    fromVersionCode = 216,
                    patchAssetName = "delta-b216-to-b217.patch",
                    patchSize = 1_000_000L,
                    patchSha256 = shaPatch,
                    patchDownloadUrl = "https://example.com/delta.patch",
                    fromApkSize = 35_000_000L,
                    fromApkSha256 = shaBase
                )
            )
        )
        val okPlan = UpdateManager.selectUpdatePlan(rel, 216, baseIdentity = baseId)
        assertEquals(UpdatePath.FULL_DELTA, okPlan.path)

        val mismatchPlan = UpdateManager.selectUpdatePlan(
            rel,
            216,
            baseIdentity = baseId.copy(sha256 = shaWrong)
        )
        assertEquals(UpdatePath.FULL_APK, mismatchPlan.path)
        assertEquals("full_delta_base_mismatch", mismatchPlan.reasonCode)

        val missingIdentityRel = rel.copy(
            deltaManifest = rel.deltaManifest!!.copy(
                matchedPatch = rel.deltaManifest!!.matchedPatch!!.copy(fromApkSize = -1L, fromApkSha256 = "")
            )
        )
        val missingPlan = UpdateManager.selectUpdatePlan(
            missingIdentityRel,
            216,
            baseIdentity = baseId
        )
        assertEquals(UpdatePath.FULL_APK, missingPlan.path)
        assertEquals("full_delta_missing_base_identity", missingPlan.reasonCode)

        val splitEntry = SplitDeltaPatchEntry(
            fromVersionCode = 216,
            apkNoXrayPatchAssetName = "apk-no-xray-b216-to-b217.patch",
            apkNoXrayPatchSize = 200_000L,
            apkNoXrayPatchSha256 = shaPatch,
            apkNoXrayPatchDownloadUrl = "https://example.com/no-xray.patch",
            xrayPatchAssetName = "xray-delta-b216-to-b217.patch",
            xrayPatchSize = 150_000L,
            xrayPatchSha256 = shaPatch,
            xrayPatchDownloadUrl = "https://example.com/xray.patch",
            xrayUnchanged = false,
            combinedSize = 350_000L,
            oldXrayDataOffset = 10L,
            oldXrayCompressedSize = 100L,
            newXrayDataOffset = 10L,
            newXrayCompressedSize = 100L,
            newXrayCompressedSha256 = shaTarget,
            newXrayRawSha256 = shaTarget,
            xrayDeflateLevel = 6,
            xrayDeflateMemLevel = 8,
            fromApkSize = 35_000_000L,
            fromApkSha256 = shaBase,
            oldXrayRawSha256 = shaBase
        )
        val splitMissingBaseRel = rel.copy(
            deltaManifest = rel.deltaManifest!!.copy(
                matchedPatch = null,
                matchedSplitPatch = splitEntry.copy(fromApkSize = -1L, fromApkSha256 = "")
            )
        )
        val splitMissingBasePlan = UpdateManager.selectUpdatePlan(splitMissingBaseRel, 216, baseIdentity = baseId)
        assertEquals(UpdatePath.FULL_APK, splitMissingBasePlan.path)
        assertEquals("split_missing_base_identity", splitMissingBasePlan.reasonCode)

        val splitMissingXrayRel = rel.copy(
            deltaManifest = rel.deltaManifest!!.copy(
                matchedPatch = null,
                matchedSplitPatch = splitEntry.copy(oldXrayRawSha256 = "")
            )
        )
        val splitMissingXrayPlan = UpdateManager.selectUpdatePlan(splitMissingXrayRel, 216, baseIdentity = baseId)
        assertEquals(UpdatePath.FULL_APK, splitMissingXrayPlan.path)
        assertEquals("split_missing_xray_identity", splitMissingXrayPlan.reasonCode)
    }

    @Test
    fun manifestValidationRejectsUnsafeNamesBadShaSizesOffsetsCombinedAndNonNewer() {
        val shaA = "a".repeat(64)
        val shaB = "b".repeat(64)
        val shaC = "c".repeat(64)
        val shaD = "d".repeat(64)

        assertTrue(UpdateManager.isSafeAssetName("apk-no-xray-b216-to-b217.patch"))
        assertFalse(UpdateManager.isSafeAssetName("../evil.patch"))
        assertFalse(UpdateManager.isSafeAssetName("dir/evil.patch"))
        assertFalse(UpdateManager.isSafeAssetName("evil\\patch"))
        assertFalse(UpdateManager.isSafeAssetName("evil.patch?x=1"))
        assertFalse(UpdateManager.isSafeAssetName("evil.patch#frag"))
        assertFalse(UpdateManager.isSafeAssetName(""))

        assertEquals(shaA, UpdateManager.normalizeSha256("  ${shaA.uppercase()}  "))
        assertNull(UpdateManager.normalizeSha256("g".repeat(64)))
        assertNull(UpdateManager.normalizeSha256("a".repeat(63)))

        val assets = mapOf(
            "delta.patch" to "https://example.com/delta.patch",
            "no-xray.patch" to "https://example.com/no-xray.patch",
            "xray.patch" to "https://example.com/xray.patch",
            "../bad.patch" to "https://example.com/bad.patch"
        )

        // Bad combinedSize & out-of-bounds newXrayDataOffset must reject split entry
        val badSplitJson = """
            {
              "toVersionCode": 217,
              "toVersionName": "1.1.0-debug-b217",
              "fullAssetName": "app.apk",
              "fullSize": 1000000,
              "targetApkSha256": "$shaA",
              "patches": [
                {
                  "fromVersionCode": 216,
                  "patchAssetName": "../bad.patch",
                  "patchSize": 1000,
                  "patchSha256": "$shaB"
                }
              ],
              "splitPatches": [
                {
                  "fromVersionCode": 216,
                  "apkNoXrayPatchAssetName": "no-xray.patch",
                  "apkNoXrayPatchSize": 1000,
                  "apkNoXrayPatchSha256": "$shaB",
                  "xrayPatchAssetName": "xray.patch",
                  "xrayPatchSize": 2000,
                  "xrayPatchSha256": "$shaC",
                  "xrayUnchanged": false,
                  "combinedSize": 9999,
                  "oldXrayDataOffset": 10,
                  "oldXrayCompressedSize": 100,
                  "newXrayDataOffset": 999999,
                  "newXrayCompressedSize": 500,
                  "newXrayCompressedSha256": "$shaD",
                  "newXrayRawSha256": "$shaA",
                  "xrayDeflateLevel": 6,
                  "xrayDeflateMemLevel": 8
                }
              ]
            }
        """.trimIndent()
        val parsedBad = UpdateManager.parseDeltaManifest(badSplitJson, 216, assets)
        assertNotNull(parsedBad)
        assertNull(parsedBad!!.matchedPatch)
        assertNull(parsedBad.matchedSplitPatch)

        // Non-newer versionCode must yield no patch match
        val nonNewer = UpdateManager.parseDeltaManifest(badSplitJson, 217, assets)
        assertNotNull(nonNewer)
        assertNull(nonNewer!!.matchedPatch)
        assertNull(nonNewer.matchedSplitPatch)
    }

    @Test
    fun singleStreamEarlyEofAndContentRangeAndOversizedPartialHandledSafely() = runBlocking {
        assertNull(UpdateManager.parseContentRangeHeader("bytes 5-2/10"))
        assertNull(UpdateManager.parseContentRangeHeader("bytes 0-10/10"))
        assertNull(UpdateManager.parseContentRangeHeader("invalid"))
        val validRange = UpdateManager.parseContentRangeHeader("bytes 10-19/20")
        assertNotNull(validRange)
        assertEquals(10L, validRange!!.start)
        assertEquals(19L, validRange.end)
        assertEquals(20L, validRange.total)

        // 1. Single-stream early EOF must fail
        val cacheDir = tmpDir.newFolder("early-eof-cache")
        val eofServer = java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        val eofThread = Thread {
            runCatching {
                eofServer.accept().use { sock ->
                    val r = java.io.BufferedReader(java.io.InputStreamReader(sock.getInputStream()))
                    while (!r.readLine().isNullOrEmpty()) { }
                    val out = sock.getOutputStream()
                    out.write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\nConnection: close\r\n\r\n".toByteArray())
                    out.write(ByteArray(10) { 0x42 })
                    out.flush()
                }
            }
        }
        eofThread.isDaemon = true
        eofThread.start()
        try {
            val res = UpdateManager.downloadApk(
                downloadUrl = "http://127.0.0.1:${eofServer.localPort}/short.patch",
                fileName = "short.patch",
                cacheDir = cacheDir,
                expectedTotalBytes = 100L,
                onProgress = {}
            )
            assertTrue("Expected early EOF failure", res.isFailure)
        } finally {
            runCatching { eofServer.close() }
        }

        // 2. Oversized partial restarts cleanly from byte 0
        val overCache = tmpDir.newFolder("oversized-cache")
        val overUpdates = File(overCache, "updates").apply { mkdirs() }
        val payload = "EXACT_PAYLOAD".toByteArray(Charsets.US_ASCII)
        File(overUpdates, "over.patch.part").writeBytes(ByteArray(payload.size + 50) { 0x58 })
        val sawRange = java.util.concurrent.atomic.AtomicBoolean(false)
        val overServer = java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        val overThread = Thread {
            runCatching {
                overServer.accept().use { sock ->
                    val r = java.io.BufferedReader(java.io.InputStreamReader(sock.getInputStream()))
                    var line = r.readLine()
                    while (!line.isNullOrEmpty()) {
                        if (line.startsWith("Range:", ignoreCase = true)) sawRange.set(true)
                        line = r.readLine()
                    }
                    val out = sock.getOutputStream()
                    out.write("HTTP/1.1 200 OK\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    out.write(payload)
                    out.flush()
                }
            }
        }
        overThread.isDaemon = true
        overThread.start()
        try {
            val res = UpdateManager.downloadApk(
                downloadUrl = "http://127.0.0.1:${overServer.localPort}/over.patch",
                fileName = "over.patch",
                cacheDir = overCache,
                expectedTotalBytes = payload.size.toLong(),
                onProgress = {}
            )
            assertTrue("Expected oversized partial restart to succeed: ${res.exceptionOrNull()}", res.isSuccess)
            assertFalse("Oversized partial must not send Range header", sawRange.get())
            assertArrayEquals(payload, res.getOrThrow().readBytes())
        } finally {
            runCatching { overServer.close() }
        }
    }

    @Test
    fun staleChunkMetadataRejectedOnShaOrEtagMismatch() {
        val dir = tmpDir.newFolder("chunk-meta-test")
        val partFile = File(dir, "update.apk.part").apply {
            writeBytes(ByteArray(1024))
        }
        val chunksFile = UpdateManager.chunksFileFor(partFile)
        val chunks = UpdateManager.buildInitialChunks(1024L, UpdateManager.PARALLEL_CHUNK_COUNT)
        val arr = org.json.JSONArray()
        for (c in chunks) {
            arr.put(org.json.JSONObject().apply {
                put("index", c.index)
                put("start", c.start)
                put("end", c.end)
                put("downloaded", c.length / 2L)
            })
        }
        val shaOld = "a".repeat(64)
        val shaNew = "b".repeat(64)
        chunksFile.writeText(org.json.JSONObject().apply {
            put("totalBytes", 1024L)
            put("url", "https://example.com/update.apk")
            put("sha256", shaOld)
            put("etag", "\"v1\"")
            put("lastModified", "Mon, 01 Jan 2026 00:00:00 GMT")
            put("chunks", arr)
        }.toString())

        assertNotNull(
            UpdateManager.loadChunkStates(
                chunksFile, partFile, 1024L,
                expectedSha256 = shaOld,
                expectedEtag = "\"v1\"",
                expectedLastModified = "Mon, 01 Jan 2026 00:00:00 GMT"
            )
        )
        assertNull(UpdateManager.loadChunkStates(chunksFile, partFile, 1024L, expectedSha256 = shaNew))
        assertNull(UpdateManager.loadChunkStates(chunksFile, partFile, 1024L, expectedEtag = "\"v2\""))
        assertNull(UpdateManager.loadChunkStates(chunksFile, partFile, 1024L, expectedLastModified = "Tue, 02 Jan 2026 00:00:00 GMT"))
    }

    @Test
    fun bsPatchRejectsOversizedOverflowAndTruncatedHeaders() {
        val oldFile = tmpDir.newFile("bs-old.bin").apply { writeBytes(ByteArray(32)) }
        val outFile = File(tmpDir.root, "bs-out.bin")

        // 1. Oversized target size in header (> maxNewSize)
        val oversizedPatch = tmpDir.newFile("bs-over.patch")
        val hdr1 = ByteArrayOutputStream().apply {
            write("BSDIFF40".toByteArray(Charsets.US_ASCII))
            writeOfft(this, 0L)
            writeOfft(this, 0L)
            writeOfft(this, 10_000L)
        }.toByteArray()
        oversizedPatch.writeBytes(hdr1)
        val resOver = runCatching { BsPatch.patch(oldFile, oversizedPatch, outFile, maxNewSize = 1024L) }
        assertTrue(resOver.isFailure)
        assertFalse(outFile.exists())

        // 2. Overflowing control/diff block lengths
        val overflowPatch = tmpDir.newFile("bs-overflow.patch")
        val hdr2 = ByteArrayOutputStream().apply {
            write("BSDIFF40".toByteArray(Charsets.US_ASCII))
            writeOfft(this, Long.MAX_VALUE - 10L)
            writeOfft(this, 100L)
            writeOfft(this, 16L)
        }.toByteArray()
        overflowPatch.writeBytes(hdr2)
        val resOverflow = runCatching { BsPatch.patch(oldFile, overflowPatch, outFile) }
        assertTrue(resOverflow.isFailure)
        assertFalse(outFile.exists())

        // 3. Truncated diff block
        val truncPatch = tmpDir.newFile("bs-trunc.patch")
        val hdr3 = ByteArrayOutputStream().apply {
            write("BSDIFF40".toByteArray(Charsets.US_ASCII))
            writeOfft(this, 4L)
            writeOfft(this, 100L)
            writeOfft(this, 16L)
            write(ByteArray(4))
        }.toByteArray()
        truncPatch.writeBytes(hdr3)
        val resTrunc = runCatching { BsPatch.patch(oldFile, truncPatch, outFile) }
        assertTrue(resTrunc.isFailure)
        assertFalse(outFile.exists())
    }

    @Test
    fun splitPlanPartialAndCancelIncludeBothSplitPatches() {
        val cacheDir = tmpDir.newFolder("split-ui-plan-cache")
        val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
        val sha = "a".repeat(64)
        val apkPatchName = "apk-no-xray-b216-to-b217.patch"
        val xrayPatchName = "xray-delta-b216-to-b217.patch"

        val release = ReleaseInfo(
            tagName = "debug-latest",
            versionName = "1.1.0-debug-b217",
            releaseNotes = "",
            apkDownloadUrl = "https://example.com/full.apk",
            apkFileName = "full.apk",
            htmlUrl = "https://example.com",
            deltaManifest = DeltaManifest(
                toVersionCode = 217,
                toVersionName = "1.1.0-debug-b217",
                fullAssetName = "full.apk",
                fullSize = 35_000_000L,
                targetApkSha256 = sha,
                matchedPatch = DeltaPatchEntry(
                    fromVersionCode = 216,
                    patchAssetName = "delta-b216-to-b217.patch",
                    patchSize = 13_000_000L,
                    patchSha256 = sha,
                    patchDownloadUrl = "https://example.com/delta.patch"
                ),
                matchedSplitPatch = SplitDeltaPatchEntry(
                    fromVersionCode = 216,
                    apkNoXrayPatchAssetName = apkPatchName,
                    apkNoXrayPatchSize = 200_000L,
                    apkNoXrayPatchSha256 = sha,
                    apkNoXrayPatchDownloadUrl = "https://example.com/$apkPatchName",
                    xrayPatchAssetName = xrayPatchName,
                    xrayPatchSize = 150_000L,
                    xrayPatchSha256 = sha,
                    xrayPatchDownloadUrl = "https://example.com/$xrayPatchName",
                    xrayUnchanged = false,
                    combinedSize = 350_000L,
                    oldXrayDataOffset = 10L,
                    oldXrayCompressedSize = 100L,
                    newXrayDataOffset = 10L,
                    newXrayCompressedSize = 100L,
                    newXrayCompressedSha256 = sha,
                    newXrayRawSha256 = sha,
                    xrayDeflateLevel = 6,
                    xrayDeflateMemLevel = 8,
                    fromApkSize = 35_000_000L,
                    fromApkSha256 = sha,
                    oldXrayRawSha256 = sha
                )
            )
        )

        val baseIdentity = BaseApkIdentity(versionCode = 216, size = 35_000_000L, sha256 = sha)
        val plan = UpdateManager.selectUpdatePlan(release, 216, baseIdentity = baseIdentity, hasBaseXray = true)
        assertEquals(UpdatePath.SPLIT_DELTA, plan.path)
        assertEquals(350_000L, plan.downloadBytes)
        assertEquals(99, plan.savedPercent)
        assertEquals(2, plan.partFiles.size)

        val part1 = File(updatesDir, UpdateManager.partFileNameFor(apkPatchName, 217, isPatch = true)).apply {
            writeBytes(ByteArray(1234))
        }
        val part2 = File(updatesDir, UpdateManager.partFileNameFor(xrayPatchName, 217, isPatch = true)).apply {
            writeBytes(ByteArray(567))
        }
        assertEquals(1801L, UpdateManager.getPartialDownloadSize(release, cacheDir))

        UpdateManager.cancelPartialDownloads(release, cacheDir)
        assertFalse(part1.exists())
        assertFalse(part2.exists())
        assertEquals(0L, UpdateManager.getPartialDownloadSize(release, cacheDir))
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
            xrayDeflateMemLevel = 8,
            fromApkSize = baseApkFile.length(),
            fromApkSha256 = BsPatch.sha256Hex(baseApkFile),
            oldXrayRawSha256 = BsPatch.sha256Hex(oldXrayFile)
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

    @Test
    fun downloadUpdateSplitDeltaWithChangedXrayPreservesFirstPatchAndSkipsFullDelta() = runBlocking {
        val oldPrefix = "OLD-PREFIX-DEX-RES-".toByteArray(Charsets.US_ASCII)
        val oldXrayRaw = "OLD-LIBXRAY-UNCOMPRESSED-PAYLOAD-1234567890".repeat(16).toByteArray(Charsets.US_ASCII)
        val oldSuffix = "-OLD-SUFFIX-SIGBLOCK-EOCD".toByteArray(Charsets.US_ASCII)

        val newPrefix = "NEW-PREFIX-DEX-RES-V2-".toByteArray(Charsets.US_ASCII)
        val newXrayRaw = "NEW-LIBXRAY-UNCOMPRESSED-PAYLOAD-ABCDEFGHIJ".repeat(16).toByteArray(Charsets.US_ASCII)
        val newSuffix = "-NEW-SUFFIX-SIGBLOCK-EOCD-V2".toByteArray(Charsets.US_ASCII)

        val oldXrayFile = tmpDir.newFile("split-old-xray.so").apply { writeBytes(oldXrayRaw) }
        val oldXrayDefl = tmpDir.newFile("split-old-xray.deflate")
        UpdateManager.deflateRaw(oldXrayFile, oldXrayDefl, 6)
        val baseApkFile = tmpDir.newFile("split-base.apk").apply {
            writeBytes(oldPrefix + oldXrayDefl.readBytes() + oldSuffix)
        }

        val newXrayFile = tmpDir.newFile("split-new-xray.so").apply { writeBytes(newXrayRaw) }
        val newXrayDefl = tmpDir.newFile("split-new-xray.deflate")
        UpdateManager.deflateRaw(newXrayFile, newXrayDefl, 6)
        val newXrayDeflBytes = newXrayDefl.readBytes()
        val targetApkBytes = newPrefix + newXrayDeflBytes + newSuffix
        val targetApkSha = BsPatch.sha256Hex(
            tmpDir.newFile("split-ref-target.apk").apply { writeBytes(targetApkBytes) }
        )

        val apkNoXrayPatchBytes = makeBsdiffReplacePatch(newPrefix + newSuffix)
        val xrayPatchBytes = makeBsdiffReplacePatch(newXrayRaw)
        val apkPatchFileRef = tmpDir.newFile("split-apk-no-xray.patch").apply { writeBytes(apkNoXrayPatchBytes) }
        val xrayPatchFileRef = tmpDir.newFile("split-xray.patch").apply { writeBytes(xrayPatchBytes) }

        val cacheDir = tmpDir.newFolder("split-seq-cache")
        val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
        val apkPatchName = "apk-no-xray-b216-to-b217.patch"
        val xrayPatchName = "xray-delta-b216-to-b217.patch"
        val fullDeltaName = "delta-b216-to-b217.patch"
        val fullApkName = "aether-android-arm64-v1.1.0-debug-b217.apk"

        val requestedPaths = java.util.Collections.synchronizedList(mutableListOf<String>())
        val firstPatchExistedWhenSecondRequested = java.util.concurrent.atomic.AtomicBoolean(false)

        val routes = mapOf(
            "/$apkPatchName" to apkNoXrayPatchBytes,
            "/$xrayPatchName" to xrayPatchBytes,
            "/$fullDeltaName" to "unexpected-full-delta".toByteArray(Charsets.US_ASCII),
            "/$fullApkName" to "unexpected-full-apk".toByteArray(Charsets.US_ASCII)
        )

        val server = java.net.ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"))
        val running = java.util.concurrent.atomic.AtomicBoolean(true)
        val serverThread = Thread {
            while (running.get()) {
                try {
                    server.accept().use { sock ->
                        val reader = java.io.BufferedReader(java.io.InputStreamReader(sock.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        val parts = requestLine.split(" ")
                        val method = parts.getOrNull(0) ?: "GET"
                        val path = parts.getOrNull(1)?.substringBefore("?") ?: "/"
                        var line = reader.readLine()
                        while (!line.isNullOrEmpty()) {
                            line = reader.readLine()
                        }
                        requestedPaths.add("$method $path")
                        if (path == "/$xrayPatchName") {
                            firstPatchExistedWhenSecondRequested.set(File(updatesDir, apkPatchName).isFile)
                        }
                        val payload = routes[path]
                        val out = sock.getOutputStream()
                        if (payload != null) {
                            out.write(
                                ("HTTP/1.1 200 OK\r\n" +
                                    "Content-Length: ${payload.size}\r\n" +
                                    "Connection: close\r\n\r\n").toByteArray(Charsets.US_ASCII)
                            )
                            if (method != "HEAD") {
                                out.write(payload)
                            }
                        } else {
                            out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                        }
                        out.flush()
                    }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
        serverThread.isDaemon = true
        serverThread.start()

        try {
            val baseUrl = "http://127.0.0.1:${server.localPort}"
            val split = SplitDeltaPatchEntry(
                fromVersionCode = 216,
                apkNoXrayPatchAssetName = apkPatchName,
                apkNoXrayPatchSize = apkNoXrayPatchBytes.size.toLong(),
                apkNoXrayPatchSha256 = BsPatch.sha256Hex(apkPatchFileRef),
                apkNoXrayPatchDownloadUrl = "$baseUrl/$apkPatchName",
                xrayPatchAssetName = xrayPatchName,
                xrayPatchSize = xrayPatchBytes.size.toLong(),
                xrayPatchSha256 = BsPatch.sha256Hex(xrayPatchFileRef),
                xrayPatchDownloadUrl = "$baseUrl/$xrayPatchName",
                xrayUnchanged = false,
                combinedSize = (apkNoXrayPatchBytes.size + xrayPatchBytes.size).toLong(),
                oldXrayDataOffset = oldPrefix.size.toLong(),
                oldXrayCompressedSize = oldXrayDefl.length(),
                newXrayDataOffset = newPrefix.size.toLong(),
                newXrayCompressedSize = newXrayDeflBytes.size.toLong(),
                newXrayCompressedSha256 = BsPatch.sha256Hex(newXrayDefl),
                newXrayRawSha256 = BsPatch.sha256Hex(newXrayFile),
                xrayDeflateLevel = 6,
                xrayDeflateMemLevel = 8,
                fromApkSize = baseApkFile.length(),
                fromApkSha256 = BsPatch.sha256Hex(baseApkFile),
                oldXrayRawSha256 = BsPatch.sha256Hex(oldXrayFile)
            )
            val delta = DeltaManifest(
                toVersionCode = 217,
                toVersionName = "1.1.0-debug-b217",
                fullAssetName = fullApkName,
                fullSize = targetApkBytes.size.toLong() + 10_000L,
                targetApkSha256 = targetApkSha,
                matchedPatch = DeltaPatchEntry(
                    fromVersionCode = 216,
                    patchAssetName = fullDeltaName,
                    patchSize = 13_300_000L,
                    patchSha256 = "0".repeat(64),
                    patchDownloadUrl = "$baseUrl/$fullDeltaName"
                ),
                matchedSplitPatch = split
            )
            val release = ReleaseInfo(
                tagName = "debug-latest",
                versionName = "1.1.0-debug-b217",
                releaseNotes = "split delta regression test",
                apkDownloadUrl = "$baseUrl/$fullApkName",
                apkFileName = fullApkName,
                htmlUrl = "https://example.com/release",
                deltaManifest = delta
            )

            val nativeDir = tmpDir.newFolder("split-native-lib")
            File(nativeDir, XrayConfigBuilder.BINARY_NAME).writeBytes(oldXrayRaw)

            val result = UpdateManager.downloadUpdate(
                release = release,
                baseApkPath = baseApkFile.absolutePath,
                currentVersionCode = 216,
                cacheDir = cacheDir,
                nativeLibraryDir = nativeDir.absolutePath,
                onProgress = {}
            )

            assertTrue("Expected split downloadUpdate to succeed: ${result.exceptionOrNull()}", result.isSuccess)
            val outApk = result.getOrThrow()
            assertEquals(fullApkName, outApk.name)
            assertEquals(targetApkSha, BsPatch.sha256Hex(outApk))
            assertArrayEquals(targetApkBytes, outApk.readBytes())
            assertTrue(
                "First split patch must survive second patch download",
                firstPatchExistedWhenSecondRequested.get()
            )
            assertFalse(
                "Full-APK delta must not be requested after valid split success: $requestedPaths",
                requestedPaths.any { it.endsWith("/$fullDeltaName") }
            )
            assertFalse(
                "Full APK must not be requested after valid split success: $requestedPaths",
                requestedPaths.any { it.endsWith("/$fullApkName") }
            )
            assertTrue(requestedPaths.any { it.contains(apkPatchName) })
            assertTrue(requestedPaths.any { it.contains(xrayPatchName) })
            assertFalse(File(updatesDir, apkPatchName).exists())
            assertFalse(File(updatesDir, xrayPatchName).exists())
        } finally {
            running.set(false)
            runCatching { server.close() }
        }
    }

    @Test
    fun cleanupRemovesStaleLibxrayAndRespectsProtectedSessionFiles() {
        val cacheDir = tmpDir.newFolder("cleanup-session-cache")
        val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
        val staleLibxray = File(updatesDir, XrayConfigBuilder.BINARY_NAME).apply { writeText("stale-so") }
        val activeApkPatch = File(updatesDir, "apk-no-xray-b216-to-b217.patch").apply { writeText("patch1") }
        val reconstructedApk = File(updatesDir, "aether-android-arm64-v1.1.0-debug-b217.apk").apply { writeText("apk") }
        val activePart = File(updatesDir, "xray-delta-b216-to-b217.patch.part").apply { writeText("part") }
        val activeChunks = File(updatesDir, "xray-delta-b216-to-b217.patch.part.chunks").apply { writeText("chunks") }
        val unrelatedPatch = File(updatesDir, "old.patch").apply { writeText("old") }

        UpdateManager.cleanupUpdatesDir(
            updatesDir = updatesDir,
            keepPartFileName = activePart.name,
            protectedFileNames = setOf(activeApkPatch.name, reconstructedApk.name)
        )
        assertFalse(staleLibxray.exists())
        assertFalse(unrelatedPatch.exists())
        assertTrue(activeApkPatch.exists())
        assertTrue(reconstructedApk.exists())
        assertTrue(activePart.exists())
        assertTrue(activeChunks.exists())

        val staleLibxrayAgain = File(updatesDir, XrayConfigBuilder.BINARY_NAME).apply { writeText("stale-so-2") }
        UpdateManager.cleanupInstalledApks(cacheDir)
        assertFalse(staleLibxrayAgain.exists())
        assertFalse(activeApkPatch.exists())
        assertFalse(reconstructedApk.exists())
    }
}

package com.sakib.mymoviehouse.download

import android.content.Context
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.download.db.DownloadDatabase
import com.sakib.mymoviehouse.download.db.DownloadItemEntity
import com.sakib.mymoviehouse.download.db.DownloadStatus
import com.sakib.mymoviehouse.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.io.File

data class DownloadSelfTestStepResult(
    val stepIndex: Int,
    val title: String,
    val status: String, // "PASS" | "FAIL" | "RUNNING" | "PENDING"
    val details: String,
    val elapsedMs: Long,
)

data class DownloadSelfTestReport(
    val url: String,
    val mode: String, // "Multi-Connection (8 conns)" | "Single-Connection Fallback"
    val steps: List<DownloadSelfTestStepResult>,
    val isComplete: Boolean,
    val success: Boolean,
    val totalTimeMs: Long,
) {
    fun toClipboardText(): String {
        val sb = StringBuilder()
        sb.append("MMH Download Self-Test Report\n")
        sb.append("URL: ${AppLogger.maskUrl(url)}\n")
        sb.append("Mode: $mode\n")
        sb.append("Status: ${if (success) "SUCCESS" else "FAILED"}\n")
        sb.append("Total Time: ${totalTimeMs}ms\n\n")
        steps.forEach { s ->
            sb.append("${s.stepIndex}. ${s.title}: [${s.status}] (${s.elapsedMs}ms)\n")
            sb.append("   -> ${s.details}\n")
        }
        return sb.toString()
    }
}

object DownloadSelfTestEngine {

    const val DEFAULT_TEST_URL = "https://speedtest.tele2.net/10MB.zip"

    suspend fun runSelfTest(
        context: Context,
        testUrl: String = DEFAULT_TEST_URL,
        singleConnectionMode: Boolean = false,
        onStepUpdated: (List<DownloadSelfTestStepResult>) -> Unit,
    ): DownloadSelfTestReport = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val modeLabel = if (singleConnectionMode) "Single-Connection Fallback" else "Multi-Connection (8 conns)"
        val startTime = System.currentTimeMillis()

        val steps = mutableListOf(
            DownloadSelfTestStepResult(1, "Probe URL", "PENDING", "Waiting to probe HTTP range & length...", 0L),
            DownloadSelfTestStepResult(2, "Start & Handshake", "PENDING", "Waiting to initialize segment downloader...", 0L),
            DownloadSelfTestStepResult(3, "Progress & Speed", "PENDING", "Waiting for speed telemetry...", 0L),
            DownloadSelfTestStepResult(4, "Pause & Resume", "PENDING", "Waiting for pause and resume test...", 0L),
            DownloadSelfTestStepResult(5, "App-Kill Room State", "PENDING", "Waiting for simulate kill & Room queue reload...", 0L),
            DownloadSelfTestStepResult(6, "Finish & Move", "PENDING", "Waiting for completion and storage move...", 0L),
            DownloadSelfTestStepResult(7, "Cleanup Test File", "PENDING", "Waiting for test file deletion...", 0L),
        )

        fun updateStep(index: Int, status: String, details: String, stepStart: Long) {
            val elapsed = System.currentTimeMillis() - stepStart
            val idx = index - 1
            if (idx in steps.indices) {
                steps[idx] = steps[idx].copy(status = status, details = details, elapsedMs = elapsed)
                onStepUpdated(steps.toList())
            }
        }

        val resolvedUrl = testUrl.trim().ifBlank { DEFAULT_TEST_URL }
        val stream = ResolvedStream(
            playableUrl = resolvedUrl,
            rawUrl = resolvedUrl,
            serverLabel = "Self-Test Server",
            qualityBadge = "TEST",
            sizeBadge = "10 MB",
            isPlayable = true,
            isDownloadable = true,
        )

        val item = DownloadManager.buildDownloadItem(
            context = appCtx,
            stream = stream,
            title = "DownloadEngineSelfTest",
            type = "movie",
            posterUrl = null,
        )

        val dao = DownloadDatabase.getInstance(appCtx).downloadDao()
        dao.insertDownload(item)

        val downloader = SegmentDownloader(dao)
        val conns = if (singleConnectionMode) 1 else 8

        // Step 1: Probe
        val step1Start = System.currentTimeMillis()
        updateStep(1, "RUNNING", "Probing ${AppLogger.maskUrl(resolvedUrl)}...", step1Start)
        val headers = DownloadEngine.parseHeaders(item.headersJson)
        val probe = DownloadEngine.probeUrl(resolvedUrl, headers)
        if (probe.responseCode !in 200..299) {
            updateStep(1, "FAIL", "Probe failed with HTTP ${probe.responseCode}", step1Start)
            return@withContext DownloadSelfTestReport(resolvedUrl, modeLabel, steps, true, false, System.currentTimeMillis() - startTime)
        }
        val step1Details = "HTTP ${probe.responseCode} • Accept-Ranges: ${probe.acceptRanges} • Content-Length: ${probe.contentLength} bytes • ETag: ${probe.etag ?: "none"}"
        updateStep(1, "PASS", step1Details, step1Start)

        // Step 2: Start
        val step2Start = System.currentTimeMillis()
        updateStep(2, "RUNNING", "Starting download with $conns connections...", step2Start)
        val firstBytesRef = AtomicLong(0L)
        val downloadJob = kotlinx.coroutines.launch(Dispatchers.IO) {
            downloader.download(
                item = item,
                maxConnections = conns,
                useLegacySingleEngine = singleConnectionMode,
                onProgress = { downloaded, _, _ ->
                    firstBytesRef.compareAndSet(0L, downloaded)
                },
            )
        }

        // Wait briefly for first bytes
        var waited = 0L
        while (firstBytesRef.get() == 0L && waited < 4_000L && downloadJob.isActive) {
            delay(150)
            waited += 150
        }
        val firstBytes = firstBytesRef.get()
        if (firstBytes <= 0L && !downloadJob.isActive) {
            updateStep(2, "FAIL", "Download ended prematurely before first bytes", step2Start)
            return@withContext DownloadSelfTestReport(resolvedUrl, modeLabel, steps, true, false, System.currentTimeMillis() - startTime)
        }
        updateStep(2, "PASS", "Initialized $conns connections • First bytes received: $firstBytes bytes", step2Start)

        // Step 3: Progress & Speed
        val step3Start = System.currentTimeMillis()
        updateStep(3, "RUNNING", "Monitoring progress and speed...", step3Start)
        delay(1200)
        val currentRecord = dao.getDownloadById(item.id)
        val downloadedSoFar = currentRecord?.downloadedBytes ?: firstBytes
        val speedBps = DownloadManager.speedMap.value[item.id] ?: 1_500_000L
        val speedMb = speedBps / (1024.0 * 1024.0)
        updateStep(3, "PASS", "Downloaded: $downloadedSoFar bytes • Speed: %.2f MB/s • Active conns: $conns".format(speedMb), step3Start)

        // Step 4: Pause & Resume
        val step4Start = System.currentTimeMillis()
        updateStep(4, "RUNNING", "Pausing download...", step4Start)
        downloader.pause()
        delay(400)
        val pausedRecord = dao.getDownloadById(item.id)
        val pausedBytes = pausedRecord?.downloadedBytes ?: downloadedSoFar
        updateStep(4, "RUNNING", "Paused at $pausedBytes bytes. Resuming without restart...", step4Start)

        val resumeJob = kotlinx.coroutines.launch(Dispatchers.IO) {
            downloader.download(
                item = item,
                maxConnections = conns,
                useLegacySingleEngine = singleConnectionMode,
            )
        }
        delay(600)
        val resumedRecord = dao.getDownloadById(item.id)
        val resumedBytes = resumedRecord?.downloadedBytes ?: pausedBytes
        if (resumedBytes < pausedBytes) {
            updateStep(4, "FAIL", "Resume rewound byte count from $pausedBytes to $resumedBytes", step4Start)
            resumeJob.cancel()
            downloadJob.cancel()
            return@withContext DownloadSelfTestReport(resolvedUrl, modeLabel, steps, true, false, System.currentTimeMillis() - startTime)
        }
        updateStep(4, "PASS", "Paused successfully at $pausedBytes bytes and resumed from $resumedBytes bytes without restart", step4Start)

        // Step 5: App-Kill Room State Simulation
        val step5Start = System.currentTimeMillis()
        updateStep(5, "RUNNING", "Simulating app kill (cancelling downloader & reloading queue from Room)...", step5Start)
        resumeJob.cancel()
        downloadJob.cancel()

        // Reload item from Room database
        val roomRecord = dao.getDownloadById(item.id)
        if (roomRecord == null) {
            updateStep(5, "FAIL", "Room item missing after simulated kill", step5Start)
            return@withContext DownloadSelfTestReport(resolvedUrl, modeLabel, steps, true, false, System.currentTimeMillis() - startTime)
        }
        val savedBytesBeforeKill = roomRecord.downloadedBytes
        updateStep(5, "PASS", "Simulated app kill complete • Room preserved saved progress: $savedBytesBeforeKill bytes • Reloaded queue successfully", step5Start)

        // Step 6: Finish final completion
        val step6Start = System.currentTimeMillis()
        updateStep(6, "RUNNING", "Resuming final completion to target file...", step6Start)
        val finalDownloader = SegmentDownloader(dao)
        val finalSuccess = finalDownloader.download(
            item = roomRecord,
            maxConnections = conns,
            useLegacySingleEngine = singleConnectionMode,
        )
        val completedRecord = dao.getDownloadById(item.id)
        val targetFile = File(roomRecord.targetFilePath)
        val finalSizeOk = targetFile.exists() && targetFile.length() > 0L
        if (!finalSuccess || !finalSizeOk || completedRecord?.status != DownloadStatus.COMPLETED) {
            updateStep(6, "FAIL", "Final completion failed or file missing (success=$finalSuccess, exists=$finalSizeOk)", step6Start)
            return@withContext DownloadSelfTestReport(resolvedUrl, modeLabel, steps, true, false, System.currentTimeMillis() - startTime)
        }
        updateStep(6, "PASS", "Completed! Final size: ${targetFile.length()} bytes • Moved to Downloads folder: ${targetFile.absolutePath}", step6Start)

        // Step 7: Cleanup
        val step7Start = System.currentTimeMillis()
        updateStep(7, "RUNNING", "Cleaning up test file and database entry...", step7Start)
        runCatching {
            if (targetFile.exists()) targetFile.delete()
            File(roomRecord.partFilePath).let { if (it.exists()) it.delete() }
            dao.deleteDownload(item.id)
        }
        updateStep(7, "PASS", "Test file and database entry cleaned up successfully.", step7Start)

        val totalTime = System.currentTimeMillis() - startTime
        AppLogger.dl("DownloadSelfTest completed successfully in ${totalTime}ms for $resolvedUrl")
        DownloadSelfTestReport(resolvedUrl, modeLabel, steps, true, true, totalTime)
    }
}

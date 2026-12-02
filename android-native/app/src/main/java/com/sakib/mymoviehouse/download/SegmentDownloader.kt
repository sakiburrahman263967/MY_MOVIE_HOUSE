package com.sakib.mymoviehouse.download

import com.sakib.mymoviehouse.download.db.DownloadDao
import com.sakib.mymoviehouse.download.db.DownloadItemEntity
import com.sakib.mymoviehouse.download.db.DownloadSegmentEntity
import com.sakib.mymoviehouse.download.db.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlin.random.Random

class SegmentDownloader(
    private val downloadDao: DownloadDao,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1)) // Force real parallel TCP sockets, avoiding HTTP/2 multiplexing bottleneck
        .connectionPool(ConnectionPool(32, 2, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {

    private val isPaused = AtomicBoolean(false)
    private val isCancelled = AtomicBoolean(false)

    suspend fun download(
        item: DownloadItemEntity,
        maxConnections: Int = 8,
        onProgress: ((downloaded: Long, total: Long, speedBps: Long) -> Unit)? = null,
        onReResolveUrl: (suspend (itemId: String) -> String?)? = null,
        onMirrorFallback: (suspend (itemId: String) -> String?)? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        isPaused.set(false)
        isCancelled.set(false)

        var currentUrl = item.streamUrl
        var probe = DownloadEngine.probeUrl(currentUrl)

        if (probe.contentLength <= 0 && !probe.acceptRanges) {
            // Try re-resolving or mirror fallback if available
            val reResolved = onReResolveUrl?.invoke(item.id)
            if (!reResolved.isNullOrBlank()) {
                currentUrl = reResolved
                probe = DownloadEngine.probeUrl(currentUrl)
            }
        }

        val totalSize = probe.contentLength
        val acceptRanges = probe.acceptRanges
        val targetFile = File(item.targetFilePath)
        val partFile = File(item.partFilePath)

        targetFile.parentFile?.mkdirs()

        // 1. Pre-allocate .part file if size is known
        if (totalSize > 0) {
            RandomAccessFile(partFile, "rw").use { raf ->
                if (raf.length() != totalSize) {
                    raf.setLength(totalSize)
                }
            }
        }

        // 2. Load or initialize segments
        var dbSegments = downloadDao.getSegmentsForDownload(item.id)
        if (dbSegments.isEmpty() && acceptRanges && totalSize > 0) {
            val computed = DownloadEngine.computeSegments(totalSize, maxConnections)
            val entities = computed.map {
                DownloadSegmentEntity(
                    downloadId = item.id,
                    segmentIndex = it.segmentIndex,
                    startByte = it.startByte,
                    endByte = it.endByte,
                    currentDownloadedBytes = it.downloadedBytes,
                    isCompleted = it.isCompleted,
                )
            }
            downloadDao.insertSegments(entities)
            dbSegments = downloadDao.getSegmentsForDownload(item.id)
        }

        downloadDao.updateStatus(item.id, DownloadStatus.DOWNLOADING)

        // 3. Single-connection fallback if Range is not supported
        if (!acceptRanges || totalSize <= 0) {
            return@withContext downloadSingleConnection(
                item = item.copy(streamUrl = currentUrl),
                partFile = partFile,
                targetFile = targetFile,
                totalSize = totalSize,
                onProgress = onProgress,
            )
        }

        // 4. Segmented multi-connection downloading with work-stealing
        val segmentsLock = Mutex()
        val mutableSegments = dbSegments.map {
            DownloadSegment(
                segmentIndex = it.segmentIndex,
                startByte = it.startByte + it.currentDownloadedBytes,
                endByte = it.endByte,
                downloadedBytes = it.currentDownloadedBytes,
                isCompleted = it.isCompleted,
            )
        }.toMutableList()

        val totalDownloaded = AtomicLong(mutableSegments.sumOf { it.downloadedBytes })
        val lastProgressTimestamp = AtomicLong(System.currentTimeMillis())
        val bytesSinceLastTick = AtomicLong(0L)

        // Periodic Room progress flusher (about every 1s)
        val progressFlusherJob = CoroutineScope(Dispatchers.IO).async {
            while (isActive && !isPaused.get() && !isCancelled.get()) {
                delay(1000)
                val currentDownloaded = totalDownloaded.get()
                downloadDao.updateProgress(item.id, currentDownloaded)

                // Flush segment states
                segmentsLock.withLock {
                    mutableSegments.forEach { seg ->
                        val entity = dbSegments.firstOrNull { it.segmentIndex == seg.segmentIndex }
                        if (entity != null) {
                            downloadDao.updateSegmentProgress(entity.segmentId, seg.downloadedBytes, seg.isCompleted)
                        }
                    }
                }

                val now = System.currentTimeMillis()
                val deltaMs = (now - lastProgressTimestamp.getAndSet(now)).coerceAtLeast(1L)
                val deltaBytes = bytesSinceLastTick.getAndSet(0L)
                val speedBps = (deltaBytes * 1000L) / deltaMs
                onProgress?.invoke(currentDownloaded, totalSize, speedBps)
            }
        }

        val workers = (0 until maxConnections).map { workerIndex ->
            async(Dispatchers.IO) {
                while (isActive && !isPaused.get() && !isCancelled.get()) {
                    var targetSegment: DownloadSegment? = null
                    segmentsLock.withLock {
                        targetSegment = mutableSegments.firstOrNull { !it.isCompleted && it.startByte <= it.endByte }
                        if (targetSegment == null) {
                            // Dynamic Work-Stealing: split the largest active segment
                            val stolen = DownloadEngine.workStealingSplit(mutableSegments)
                            if (stolen != null) {
                                targetSegment = stolen
                            }
                        }
                    }

                    if (targetSegment == null) {
                        break // All segments completed
                    }

                    val seg = targetSegment!!
                    val success = downloadSegmentWithRetry(
                        url = currentUrl,
                        segment = seg,
                        partFile = partFile,
                        etag = probe.etag,
                        lastModified = probe.lastModified,
                        totalDownloaded = totalDownloaded,
                        bytesSinceLastTick = bytesSinceLastTick,
                        on401or403 = {
                            val fresh = onReResolveUrl?.invoke(item.id) ?: onMirrorFallback?.invoke(item.id)
                            if (!fresh.isNullOrBlank()) currentUrl = fresh
                        }
                    )

                    if (!success && (isPaused.get() || isCancelled.get())) {
                        break
                    }
                }
            }
        }

        workers.awaitAll()
        progressFlusherJob.cancel()

        if (isPaused.get()) {
            downloadDao.updateStatus(item.id, DownloadStatus.PAUSED)
            return@withContext false
        }
        if (isCancelled.get()) {
            downloadDao.updateStatus(item.id, DownloadStatus.FAILED)
            return@withContext false
        }

        // 5. Final integrity check & atomic rename
        val finalSize = partFile.length()
        val allDone = mutableSegments.all { it.isCompleted || it.startByte > it.endByte }
        if (allDone && (totalSize <= 0 || finalSize == totalSize)) {
            if (targetFile.exists()) targetFile.delete()
            val renamed = partFile.renameTo(targetFile)
            if (renamed) {
                downloadDao.updateProgress(item.id, finalSize)
                downloadDao.updateStatus(item.id, DownloadStatus.COMPLETED)
                return@withContext true
            }
        }

        downloadDao.updateStatus(item.id, DownloadStatus.FAILED)
        false
    }

    private suspend fun downloadSegmentWithRetry(
        url: String,
        segment: DownloadSegment,
        partFile: File,
        etag: String?,
        lastModified: String?,
        totalDownloaded: AtomicLong,
        bytesSinceLastTick: AtomicLong,
        on401or403: suspend () -> Unit,
    ): Boolean {
        var retry = 0
        var stallDelayMs = 0L

        while (retry < 5 && segment.startByte <= segment.endByte && !isPaused.get() && !isCancelled.get()) {
            if (stallDelayMs > 0) {
                delay(stallDelayMs)
                stallDelayMs = 0
            }

            try {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .addHeader("Range", "bytes=${segment.startByte}-${segment.endByte}")

                if (!etag.isNullOrBlank()) reqBuilder.addHeader("If-Range", etag)
                else if (!lastModified.isNullOrBlank()) reqBuilder.addHeader("If-Range", lastModified)

                val response = okHttpClient.newCall(reqBuilder.build()).execute()
                val code = response.code

                if (code == 429 || code == 503) {
                    val retryAfter = response.header("Retry-After")?.toLongOrNull() ?: (2L shl retry)
                    stallDelayMs = (retryAfter * 1000L) + Random.nextLong(100, 500)
                    retry++
                    response.close()
                    continue
                }

                if (code == 401 || code == 403 || code == 410) {
                    on401or403()
                    retry++
                    response.close()
                    continue
                }

                if (code != 206 && code != 200) {
                    retry++
                    response.close()
                    delay((500L shl retry) + Random.nextLong(50, 200))
                    continue
                }

                val body = response.body ?: run {
                    response.close()
                    retry++
                    return@downloadSegmentWithRetry false
                }

                val stream = body.byteStream()
                val raf = RandomAccessFile(partFile, "rw")
                raf.seek(segment.startByte)

                val buffer = ByteArray(32 * 1024)
                var bytesRead: Int
                var lastByteTime = System.currentTimeMillis()

                while (stream.read(buffer).also { bytesRead = it } != -1) {
                    if (isPaused.get() || isCancelled.get()) break

                    raf.write(buffer, 0, bytesRead)
                    segment.startByte += bytesRead
                    segment.downloadedBytes += bytesRead
                    totalDownloaded.addAndGet(bytesRead.toLong())
                    bytesSinceLastTick.addAndGet(bytesRead.toLong())

                    val now = System.currentTimeMillis()
                    // Stall detection: check if no bytes read for > 20s
                    if (now - lastByteTime > 20_000L) {
                        break // stall timeout, break to reconnect
                    }
                    lastByteTime = now

                    if (segment.startByte > segment.endByte) {
                        segment.isCompleted = true
                        break
                    }
                }

                raf.close()
                stream.close()
                response.close()

                if (segment.startByte > segment.endByte) {
                    segment.isCompleted = true
                    return true
                }
            } catch (_: Exception) {
                retry++
                delay((500L shl retry) + Random.nextLong(50, 200))
            }
        }
        return segment.isCompleted
    }

    private suspend fun downloadSingleConnection(
        item: DownloadItemEntity,
        partFile: File,
        targetFile: File,
        totalSize: Long,
        onProgress: ((downloaded: Long, total: Long, speedBps: Long) -> Unit)?,
    ): Boolean {
        try {
            val request = Request.Builder().url(item.streamUrl).build()
            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                response.close()
                downloadDao.updateStatus(item.id, DownloadStatus.FAILED)
                return false
            }

            val body = response.body ?: return false
            val inputStream = body.byteStream()
            val outputStream = partFile.outputStream()

            val buffer = ByteArray(64 * 1024)
            var bytesRead: Int
            var downloaded = 0L
            var lastTickTime = System.currentTimeMillis()
            var bytesSinceTick = 0L

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                if (isPaused.get() || isCancelled.get()) break
                outputStream.write(buffer, 0, bytesRead)
                downloaded += bytesRead
                bytesSinceTick += bytesRead

                val now = System.currentTimeMillis()
                if (now - lastTickTime >= 1000L) {
                    val delta = now - lastTickTime
                    val speed = (bytesSinceTick * 1000L) / delta
                    lastTickTime = now
                    bytesSinceTick = 0L
                    downloadDao.updateProgress(item.id, downloaded)
                    onProgress?.invoke(downloaded, totalSize, speed)
                }
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()
            response.close()

            if (isPaused.get()) {
                downloadDao.updateStatus(item.id, DownloadStatus.PAUSED)
                return false
            }

            if (targetFile.exists()) targetFile.delete()
            val renamed = partFile.renameTo(targetFile)
            if (renamed) {
                downloadDao.updateProgress(item.id, downloaded)
                downloadDao.updateStatus(item.id, DownloadStatus.COMPLETED)
                return true
            }
        } catch (_: Exception) {
            downloadDao.updateStatus(item.id, DownloadStatus.FAILED)
        }
        return false
    }

    fun pause() {
        isPaused.set(true)
    }

    fun cancel() {
        isCancelled.set(true)
    }
}

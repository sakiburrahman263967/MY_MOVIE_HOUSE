package com.sakib.mymoviehouse.download

import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class DownloadSegment(
    val segmentIndex: Int,
    var startByte: Long,
    var endByte: Long,
    var downloadedBytes: Long,
    var isCompleted: Boolean = false,
)

data class DownloadProbeResult(
    val contentLength: Long,
    val acceptRanges: Boolean,
    val etag: String?,
    val lastModified: String?,
    val suggestedFileName: String?,
)

object DownloadEngine {

    fun probeUrl(targetUrl: String, headers: Map<String, String> = emptyMap()): DownloadProbeResult {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(targetUrl)
            conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "HEAD"
            conn.connectTimeout = 12_000
            conn.readTimeout = 12_000
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.connect()

            val responseCode = conn.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_PARTIAL) {
                val len = conn.contentLengthLong
                val acceptRanges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", true) == true ||
                    conn.getHeaderField("Content-Range") != null
                val etag = conn.getHeaderField("ETag")
                val lastMod = conn.getHeaderField("Last-Modified")
                val disposition = conn.getHeaderField("Content-Disposition")
                val fileName = parseFileNameFromDisposition(disposition) ?: targetUrl.substringAfterLast('/').substringBefore('?')

                return DownloadProbeResult(
                    contentLength = if (len > 0) len else -1L,
                    acceptRanges = acceptRanges,
                    etag = etag,
                    lastModified = lastMod,
                    suggestedFileName = fileName,
                )
            }
        } catch (_: Exception) {
            // Fallback to GET Range 0-0 if HEAD fails
            try {
                val url = URL(targetUrl)
                conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("Range", "bytes=0-0")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                conn.connect()

                val len = parseContentLengthFromRange(conn.getHeaderField("Content-Range"))
                val etag = conn.getHeaderField("ETag")
                val lastMod = conn.getHeaderField("Last-Modified")
                return DownloadProbeResult(
                    contentLength = len,
                    acceptRanges = conn.responseCode == HttpURLConnection.HTTP_PARTIAL,
                    etag = etag,
                    lastModified = lastMod,
                    suggestedFileName = targetUrl.substringAfterLast('/').substringBefore('?'),
                )
            } catch (_: Exception) {
            }
        } finally {
            runCatching { conn?.disconnect() }
        }
        return DownloadProbeResult(-1L, false, null, null, null)
    }

    private fun parseFileNameFromDisposition(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val regex = Regex("filename\\s*=\\s*\"?([^\"]+)\"?", RegexOption.IGNORE_CASE)
        return regex.find(disposition)?.groupValues?.getOrNull(1)
    }

    private fun parseContentLengthFromRange(contentRange: String?): Long {
        if (contentRange.isNullOrBlank()) return -1L
        // format: bytes 0-0/1234567
        return contentRange.substringAfter('/').toLongOrNull() ?: -1L
    }

    fun computeSegments(totalSize: Long, connectionCount: Int): List<DownloadSegment> {
        if (totalSize <= 0 || connectionCount <= 1) {
            return listOf(DownloadSegment(0, 0, if (totalSize > 0) totalSize - 1 else -1L, 0L))
        }
        val chunkSize = totalSize / connectionCount
        val segments = mutableListOf<DownloadSegment>()
        for (i in 0 until connectionCount) {
            val start = i * chunkSize
            val end = if (i == connectionCount - 1) totalSize - 1 else (start + chunkSize - 1)
            segments.add(DownloadSegment(i, start, end, 0L))
        }
        return segments
    }

    fun workStealingSplit(segments: MutableList<DownloadSegment>): DownloadSegment? {
        // Find the segment with the largest remaining bytes
        val active = segments.filter { !it.isCompleted && it.endByte > it.startByte + 1_048_576L }
        if (active.isEmpty()) return null
        val target = active.maxByOrNull { it.endByte - it.startByte - it.downloadedBytes } ?: return null

        val mid = target.startByte + (target.endByte - target.startByte) / 2
        val oldEnd = target.endByte
        target.endByte = mid

        val newSeg = DownloadSegment(
            segmentIndex = segments.size,
            startByte = mid + 1,
            endByte = oldEnd,
            downloadedBytes = 0L,
        )
        segments.add(newSeg)
        return newSeg
    }

    fun cleanFilename(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9 .\\-_()]"), "").trim().ifBlank { "downloaded_video.mp4" }
    }
}

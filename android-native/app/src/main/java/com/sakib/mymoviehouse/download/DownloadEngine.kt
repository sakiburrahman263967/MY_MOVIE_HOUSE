package com.sakib.mymoviehouse.download

import com.sakib.mymoviehouse.util.AppLogger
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
    val responseCode: Int = -1,
    val contentType: String? = null,
    val resolvedUrl: String? = null,
    val errorReason: String? = null,
)

object DownloadEngine {

    private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) MyMovieHouse/2.0"

    fun checkStorageSpace(requiredBytes: Long = 100 * 1024 * 1024L): Boolean {
        return runCatching {
            val path = android.os.Environment.getExternalStorageDirectory()
            val stat = android.os.StatFs(path.absolutePath)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            availableBytes > requiredBytes.coerceAtLeast(50 * 1024 * 1024L)
        }.getOrDefault(true)
    }

    private fun openWithRedirects(
        startUrl: String,
        method: String,
        headers: Map<String, String>,
        rangeHeader: String? = null,
        maxRedirects: Int = 5,
    ): Pair<HttpURLConnection, String> {
        var current = startUrl
        var redirects = 0
        while (true) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = method
                connectTimeout = 12_000
                readTimeout = 12_000
                if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                    setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
                }
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (rangeHeader != null) {
                    setRequestProperty("Range", rangeHeader)
                }
            }
            conn.connect()
            val code = conn.responseCode
            val location = conn.getHeaderField("Location")
            if (code in 300..399 && !location.isNullOrBlank() && redirects < maxRedirects) {
                val nextUrl = URL(URL(current), location).toString()
                runCatching { conn.disconnect() }
                current = nextUrl
                redirects++
                continue
            }
            return conn to current
        }
    }

    fun probeUrl(targetUrl: String, headers: Map<String, String> = emptyMap()): DownloadProbeResult {
        var headConn: HttpURLConnection? = null
        var headLength = -1L
        var headAcceptRanges = false
        var headEtag: String? = null
        var headLastMod: String? = null
        var headFileName: String? = null
        var headContentType: String? = null
        var headResolvedUrl = targetUrl
        var headCode = -1
        var headError: String? = null

        try {
            val (conn, finalUrl) = openWithRedirects(targetUrl, "HEAD", headers)
            headConn = conn
            headResolvedUrl = finalUrl
            headCode = conn.responseCode
            headContentType = conn.getHeaderField("Content-Type")
            headEtag = conn.getHeaderField("ETag")
            headLastMod = conn.getHeaderField("Last-Modified")
            headFileName = parseFileNameFromDisposition(conn.getHeaderField("Content-Disposition"))
                ?: finalUrl.substringAfterLast('/').substringBefore('?').takeIf { it.isNotBlank() }

            if (headCode == HttpURLConnection.HTTP_OK || headCode == HttpURLConnection.HTTP_PARTIAL) {
                headLength = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
                headAcceptRanges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true ||
                    conn.getHeaderField("Content-Range") != null
                AppLogger.dl(
                    "probe HEAD host=${AppLogger.maskUrl(finalUrl)} code=$headCode len=$headLength acceptRanges=$headAcceptRanges type=$headContentType"
                )
                if (headLength > 0 && headAcceptRanges) {
                    return DownloadProbeResult(
                        contentLength = headLength,
                        acceptRanges = true,
                        etag = headEtag,
                        lastModified = headLastMod,
                        suggestedFileName = headFileName,
                        responseCode = headCode,
                        contentType = headContentType,
                        resolvedUrl = finalUrl,
                    )
                }
            } else {
                headError = "HEAD HTTP $headCode"
                AppLogger.dlWarn("probe HEAD rejected host=${AppLogger.maskUrl(finalUrl)} code=$headCode -> falling back to GET Range 0-0")
            }
        } catch (e: Exception) {
            headError = e.localizedMessage ?: e.javaClass.simpleName
            AppLogger.dlWarn("probe HEAD exception host=${AppLogger.maskUrl(targetUrl)} err=$headError -> falling back to GET Range 0-0")
        } finally {
            runCatching { headConn?.disconnect() }
        }

        // Always fall back to GET Range: bytes=0-0 when HEAD fails, returns 405/403/400, omits Content-Length, or omits Accept-Ranges
        var getConn: HttpURLConnection? = null
        try {
            val (conn, finalUrl) = openWithRedirects(headResolvedUrl, "GET", headers, rangeHeader = "bytes=0-0")
            getConn = conn
            val code = conn.responseCode
            val contentType = conn.getHeaderField("Content-Type") ?: headContentType
            val etag = conn.getHeaderField("ETag") ?: headEtag
            val lastMod = conn.getHeaderField("Last-Modified") ?: headLastMod
            val fileName = parseFileNameFromDisposition(conn.getHeaderField("Content-Disposition"))
                ?: headFileName
                ?: finalUrl.substringAfterLast('/').substringBefore('?').takeIf { it.isNotBlank() }

            if (code == HttpURLConnection.HTTP_PARTIAL || code == HttpURLConnection.HTTP_OK) {
                val rangeLen = parseContentLengthFromRange(conn.getHeaderField("Content-Range"))
                val totalLen = when {
                    rangeLen > 0 -> rangeLen
                    code == HttpURLConnection.HTTP_OK && conn.contentLengthLong > 0 -> conn.contentLengthLong
                    headLength > 0 -> headLength
                    else -> -1L
                }
                val acceptRanges = code == HttpURLConnection.HTTP_PARTIAL ||
                    conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true ||
                    headAcceptRanges
                AppLogger.dl(
                    "probe GET 0-0 host=${AppLogger.maskUrl(finalUrl)} code=$code len=$totalLen acceptRanges=$acceptRanges type=$contentType"
                )
                return DownloadProbeResult(
                    contentLength = totalLen,
                    acceptRanges = acceptRanges,
                    etag = etag,
                    lastModified = lastMod,
                    suggestedFileName = fileName,
                    responseCode = code,
                    contentType = contentType,
                    resolvedUrl = finalUrl,
                )
            }

            val err = "HTTP $code (${contentType ?: "error"})"
            AppLogger.dlError("probe GET 0-0 failed host=${AppLogger.maskUrl(finalUrl)} code=$code err=$err")
            return DownloadProbeResult(
                contentLength = -1L,
                acceptRanges = false,
                etag = etag,
                lastModified = lastMod,
                suggestedFileName = fileName,
                responseCode = code,
                contentType = contentType,
                resolvedUrl = finalUrl,
                errorReason = err,
            )
        } catch (e: Exception) {
            val reason = e.localizedMessage ?: headError ?: "Network error"
            AppLogger.dlError("probe GET 0-0 exception host=${AppLogger.maskUrl(targetUrl)}: $reason", e)
            return DownloadProbeResult(
                contentLength = headLength,
                acceptRanges = headAcceptRanges,
                etag = headEtag,
                lastModified = headLastMod,
                suggestedFileName = headFileName,
                responseCode = headCode,
                contentType = headContentType,
                resolvedUrl = headResolvedUrl,
                errorReason = reason,
            )
        } finally {
            runCatching { getConn?.disconnect() }
        }
    }

    private fun parseFileNameFromDisposition(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val regex = Regex("filename\\s*=\\s*\"?([^\"]+)\"?", RegexOption.IGNORE_CASE)
        return regex.find(disposition)?.groupValues?.getOrNull(1)
    }

    private fun parseContentLengthFromRange(contentRange: String?): Long {
        if (contentRange.isNullOrBlank()) return -1L
        // format: bytes 0-0/1234567
        val total = contentRange.substringAfter('/').trim()
        if (total == "*") return -1L
        return total.toLongOrNull() ?: -1L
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

    fun maskHostName(url: String): String {
        return try {
            val uri = java.net.URI(url)
            val host = uri.host ?: return "Direct Server"
            val parts = host.split(".")
            if (parts.size >= 2) {
                val sld = parts[parts.size - 2]
                val masked = if (sld.length > 3) sld.take(2) + "***" + sld.takeLast(1) else "***"
                (parts.dropLast(2) + listOf(masked, parts.last())).joinToString(".")
            } else {
                host
            }
        } catch (_: Exception) {
            "Direct Server"
        }
    }

    /**
     * Auto-pick rules (Section 4):
     * 1. Excludes non-downloadable embeds
     * 2. Matches preferred quality (4K, 1080p, 720p, 480p)
     * 3. Matches preferred language (Hindi, English, Both)
     * 4. Prefers direct, Custom FTP, or Emby high-speed streams
     * 5. Filters out microscopic samples or empty files
     */
    fun pickBestSource(
        streams: List<com.sakib.mymoviehouse.data.remote.ResolvedStream>,
        targetQuality: String = "1080p",
        targetLanguage: String = "Both",
    ): com.sakib.mymoviehouse.data.remote.ResolvedStream? {
        val downloadable = streams.filter {
            it.isPlayable && it.isDownloadable && !it.isEmbed && !it.isHls && it.playableUrl.startsWith("http", ignoreCase = true)
        }
        if (downloadable.isEmpty()) return null

        fun scoreStream(st: com.sakib.mymoviehouse.data.remote.ResolvedStream): Int {
            var score = 0

            // 1. Quality scoring
            val qTag = st.qualityBadge.uppercase()
            when (targetQuality.uppercase()) {
                "4K" -> if (qTag.contains("4K") || qTag.contains("2160")) score += 120 else if (qTag.contains("1080")) score += 60
                "1080P" -> if (qTag.contains("1080") || qTag.contains("FHD")) score += 120 else if (qTag.contains("720")) score += 60
                "720P" -> if (qTag.contains("720") || qTag.contains("HD")) score += 120 else if (qTag.contains("1080")) score += 60
                "480P" -> if (qTag.contains("480") || qTag.contains("SD")) score += 120
                else -> score += 50
            }

            // 2. Language scoring
            val hasHindi = st.audioLangs.any { it.contains("Hindi", true) || it.contains("hin", true) } ||
                st.languageLabel.contains("Hindi", true) || st.isDubbed || st.isDualAudio
            val hasEnglish = st.audioLangs.any { it.contains("English", true) || it.contains("eng", true) } ||
                st.languageLabel.contains("English", true)
            val isDual = st.isDualAudio || st.isMultiAudio || (hasHindi && hasEnglish)

            when (targetLanguage.uppercase()) {
                "HINDI" -> if (hasHindi) score += 150
                "ENGLISH" -> if (hasEnglish) score += 150
                "BOTH" -> if (isDual) score += 180 else if (hasHindi || hasEnglish) score += 90
                else -> score += 50
            }

            // 3. Reliability & Server Type
            if (st.isCustomFtp || st.isEmby) score += 80
            if (st.isDirect) score += 40
            if (st.addonId.contains("moviebox", true) || st.addonId.contains("dramachi", true)) score += 30

            // 4. Healthy size badge
            val size = com.sakib.mymoviehouse.data.remote.StreamUrlResolver.parseSizeBytes(st.sizeBadge)
            if (size in 400_000_000L..15_000_000_000L) score += 50

            return score
        }

        return downloadable.maxByOrNull { scoreStream(it) } ?: downloadable.firstOrNull()
    }
}


package com.sakib.mymoviehouse.data.remote

import com.google.gson.Gson
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.Stream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ResolvedStream(
    val playableUrl: String,
    val rawUrl: String,
    val isTranscoded: Boolean,
    val isHls: Boolean,
    val isEmbed: Boolean,
    val isCustomFtp: Boolean,
    val isDirect: Boolean,
    val serverLabel: String,
    val addonLabel: String,
    val qualityBadge: String,
    val sizeBadge: String?,
    val audioBadge: String?,
    val modeBadge: String,
    val detailsLine: String,
)

/**
 * Resolves backend stream URLs (relative /api/proxy/stream, direct MP4/HLS, Emby, Custom FTP, Embeds),
 * filters out non-playable torrent/magnet/donate items, routes MKV/AC3/HEVC/notWebReady streams
 * through /api/transcode/stream, and sorts Custom FTP > Direct Links > Embeds (matching Detail.jsx).
 */
object StreamUrlResolver {

    private val gson = Gson()
    private val qualityRegex = Regex("(4K|2160p|1440p|1080p|720p|480p|360p|UHD|FHD|HD|SD)", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("(\\d+(?:\\.\\d+)?\\s*(?:GB|MB|GiB|MiB))", RegexOption.IGNORE_CASE)
    private val transcodeCodecRegex = Regex(
        "(\\.mkv(\\b|\\?)|\\bac3\\b|\\be-?ac3\\b|\\bddp\\b|\\bdd\\+|\\bdts(-hd)?\\b|\\btruehd\\b|\\bhevc\\b|\\bh\\.?265\\b|\\bx265\\b)",
        RegexOption.IGNORE_CASE
    )
    private val audioTagRegex = Regex("(Atmos|DDP5\\.1|EAC3|AC3|DTS-HD|DTS|TrueHD|AAC|5\\.1|7\\.1|Dual Audio|Multi Audio)", RegexOption.IGNORE_CASE)

    private val embedHostHints = listOf(
        "/embed/", "embed.", "player.", "vidsrc", "autoembed", "2embed", "superembed",
        "moviesapi", "multiembed", "smashystream", "vidplay", "filemoon", "streamwish",
        "doodstream", "dood.", "voe.sx", "mixdrop", "streamtape", "upstream"
    )

    fun isValidPlayableStream(stream: Stream): Boolean {
        val raw = stream.url?.takeIf { it.isNotBlank() }
            ?: stream.rawUrl?.takeIf { it.isNotBlank() }
            ?: stream.externalUrl?.takeIf { it.isNotBlank() }
            ?: return false

        if (stream.isTorrent == true || !stream.infoHash.isNullOrBlank()) return false
        if (raw.startsWith("magnet:", ignoreCase = true)) return false
        if (stream.externalUrl?.contains("donate", ignoreCase = true) == true) return false
        if (stream.name?.contains("support the project", ignoreCase = true) == true) return false
        return true
    }

    fun isCustomFtpSource(stream: Stream): Boolean {
        val addonId = stream.addonId.orEmpty()
        val addonName = stream.addonName.orEmpty()
        val serverName = stream.serverName.orEmpty()
        val name = stream.name.orEmpty()
        return addonId.startsWith("custom-ftp", ignoreCase = true) ||
            addonName.contains("custom ftp", ignoreCase = true) ||
            addonName.contains("custom-ftp", ignoreCase = true) ||
            serverName.contains("custom ftp", ignoreCase = true) ||
            name.contains("[CustomFTP]", ignoreCase = true)
    }

    fun isEmbedUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.contains("/api/proxy/stream") ||
            lower.contains("/api/transcode/stream") ||
            lower.contains(".mp4") ||
            lower.contains(".m3u8") ||
            lower.contains(".mkv") ||
            lower.contains(".webm")
        ) {
            return false
        }
        return embedHostHints.any { lower.contains(it) }
    }

    fun resolve(stream: Stream, baseUrl: String = PrefsStore.getBaseUrl()): ResolvedStream? {
        if (!isValidPlayableStream(stream)) return null

        val base = StremioApi.normalizedBaseUrl(baseUrl)
        val rawCandidate = stream.url?.takeIf { it.isNotBlank() }
            ?: stream.rawUrl?.takeIf { it.isNotBlank() }
            ?: stream.externalUrl?.takeIf { it.isNotBlank() }
            ?: return null

        val absoluteSourceUrl = toAbsoluteUrl(rawCandidate, base)
        val isCustomFtp = isCustomFtpSource(stream)
        val isEmbed = !isCustomFtp && (isEmbedUrl(absoluteSourceUrl) ||
            (stream.url.isNullOrBlank() && !stream.externalUrl.isNullOrBlank()))

        val combinedText = listOfNotNull(
            stream.name,
            stream.title,
            stream.description,
            stream.codec,
            stream.sound,
            stream.behaviorHints?.filename,
            stream.behaviorHints?.audioCodec,
            stream.behaviorHints?.audio,
            stream.behaviorHints?.audioCodecName,
            stream.rawUrl,
            rawCandidate,
        ).joinToString(" ")

        val alreadyTranscode = absoluteSourceUrl.contains("/api/transcode/", ignoreCase = true)
        val needsTranscode = !isEmbed && (
            alreadyTranscode ||
                stream.behaviorHints?.notWebReady == true ||
                transcodeCodecRegex.containsMatchIn(combinedText)
            )

        val playableUrl = if (needsTranscode && !alreadyTranscode) {
            buildTranscodeUrl(absoluteSourceUrl, stream, base)
        } else {
            absoluteSourceUrl
        }

        val isHls = !isEmbed && (
            playableUrl.contains(".m3u8", ignoreCase = true) ||
                playableUrl.contains("/transcode/hls/", ignoreCase = true)
            )

        val isDirect = !isEmbed && (
            isCustomFtp ||
                playableUrl.contains(".mp4", ignoreCase = true) ||
                isHls ||
                playableUrl.contains("/api/proxy/stream", ignoreCase = true) ||
                playableUrl.contains("/api/transcode/stream", ignoreCase = true)
            )

        val serverLabel = (stream.serverName
            ?: stream.addonName
            ?: stream.name?.lineSequence()?.firstOrNull()
            ?: "Stream Source")
            .replace("[CloudStream]", "", ignoreCase = true)
            .replace("[CustomFTP]", "", ignoreCase = true)
            .trim()
            .ifBlank { if (isCustomFtp) "Custom FTP" else "Direct Server" }

        val addonLabel = stream.addonName?.takeIf { it.isNotBlank() }
            ?: stream.addonId?.takeIf { it.isNotBlank() }
            ?: serverLabel

        val qualityBadge = (stream.quality?.takeIf { it.isNotBlank() }
            ?: qualityRegex.find(combinedText)?.value
            ?: "HD").uppercase()

        val sizeBadge = stream.size?.takeIf { it.isNotBlank() }
            ?: sizeRegex.find(combinedText)?.value?.uppercase()

        val audioBadge = stream.sound?.takeIf { it.isNotBlank() }
            ?: audioTagRegex.find(combinedText)?.value

        val modeBadge = when {
            isCustomFtp -> "Custom FTP"
            isEmbed -> "Embed"
            needsTranscode -> "Transcode"
            isHls -> "HLS"
            else -> "Direct"
        }

        val detailParts = buildList {
            stream.title?.lineSequence()?.map { it.trim() }?.filter { it.isNotBlank() }?.forEach { add(it) }
            stream.description?.takeIf { it.isNotBlank() }?.let { add(it.trim()) }
        }
        val detailsLine = detailParts.joinToString(" • ").ifBlank {
            stream.behaviorHints?.filename ?: rawCandidate
        }

        return ResolvedStream(
            playableUrl = playableUrl,
            rawUrl = absoluteSourceUrl,
            isTranscoded = needsTranscode,
            isHls = isHls,
            isEmbed = isEmbed,
            isCustomFtp = isCustomFtp,
            isDirect = isDirect,
            serverLabel = serverLabel,
            addonLabel = addonLabel,
            qualityBadge = qualityBadge,
            sizeBadge = sizeBadge,
            audioBadge = audioBadge,
            modeBadge = modeBadge,
            detailsLine = detailsLine,
        )
    }

    /** Sort order matching Detail.jsx: Custom FTP > Direct Links > Embeds. */
    fun sortStreams(list: List<ResolvedStream>): List<ResolvedStream> {
        return list.sortedWith(
            compareByDescending<ResolvedStream> { it.isCustomFtp }
                .thenBy { it.isEmbed }
                .thenByDescending { it.isDirect }
        )
    }

    fun buildTranscodeUrl(
        sourceUrl: String,
        stream: Stream? = null,
        baseUrl: String = PrefsStore.getBaseUrl(),
    ): String {
        val base = StremioApi.normalizedBaseUrl(baseUrl)
        val abs = toAbsoluteUrl(sourceUrl, base)
        if (abs.contains("/api/transcode/stream", ignoreCase = true)) return abs
        val encodedUrl = URLEncoder.encode(abs, StandardCharsets.UTF_8.name())
        val reqHeaders = stream?.behaviorHints?.proxyHeaders?.request
        return if (!reqHeaders.isNullOrEmpty() && !abs.contains("headers=", ignoreCase = true)) {
            val encodedHeaders = URLEncoder.encode(gson.toJson(reqHeaders), StandardCharsets.UTF_8.name())
            "${base}api/transcode/stream?url=$encodedUrl&headers=$encodedHeaders"
        } else {
            "${base}api/transcode/stream?url=$encodedUrl"
        }
    }

    fun toAbsoluteUrl(url: String, baseUrl: String = PrefsStore.getBaseUrl()): String {
        val trimmed = url.trim()
        val base = StremioApi.normalizedBaseUrl(baseUrl)
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("/") -> "$base${trimmed.trimStart('/')}"
            else -> "$base$trimmed"
        }
    }
}

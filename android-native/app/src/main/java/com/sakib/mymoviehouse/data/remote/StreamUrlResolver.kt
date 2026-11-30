package com.sakib.mymoviehouse.data.remote

import com.google.gson.Gson
import com.sakib.mymoviehouse.data.model.Stream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ResolvedStream(
    val playableUrl: String,
    val rawUrl: String,
    val isTranscoded: Boolean,
    val isHls: Boolean,
    val serverLabel: String,
    val qualityBadge: String,
    val sizeBadge: String?,
    val audioBadge: String?,
    val detailsLine: String,
)

/**
 * Resolves backend stream URLs (relative /api/proxy/stream, direct MP4/HLS, Emby, Custom FTP)
 * and routes MKV / AC3 / EAC3 / DTS / HEVC / notWebReady sources through /api/transcode/stream.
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

    fun resolve(stream: Stream, baseUrl: String = StremioApi.BASE_URL): ResolvedStream? {
        val base = StremioApi.normalizedBaseUrl(baseUrl)
        val rawCandidate = stream.url?.takeIf { it.isNotBlank() }
            ?: stream.rawUrl?.takeIf { it.isNotBlank() }
            ?: stream.externalUrl?.takeIf { it.isNotBlank() }
            ?: return null

        val absoluteSourceUrl = toAbsoluteUrl(rawCandidate, base)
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
        val needsTranscode = alreadyTranscode ||
            stream.behaviorHints?.notWebReady == true ||
            transcodeCodecRegex.containsMatchIn(combinedText)

        val playableUrl = if (needsTranscode && !alreadyTranscode) {
            buildTranscodeUrl(absoluteSourceUrl, stream, base)
        } else {
            absoluteSourceUrl
        }

        val isHls = playableUrl.contains(".m3u8", ignoreCase = true) ||
            playableUrl.contains("/transcode/hls/", ignoreCase = true)

        val serverLabel = (stream.serverName
            ?: stream.addonName
            ?: stream.name?.lineSequence()?.firstOrNull()
            ?: "Stream Source")
            .replace("[CloudStream]", "", ignoreCase = true)
            .trim()
            .ifBlank { "Direct Server" }

        val qualityBadge = (stream.quality?.takeIf { it.isNotBlank() }
            ?: qualityRegex.find(combinedText)?.value
            ?: "HD").uppercase()

        val sizeBadge = stream.size?.takeIf { it.isNotBlank() }
            ?: sizeRegex.find(combinedText)?.value?.uppercase()

        val audioBadge = stream.sound?.takeIf { it.isNotBlank() }
            ?: audioTagRegex.find(combinedText)?.value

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
            serverLabel = serverLabel,
            qualityBadge = qualityBadge,
            sizeBadge = sizeBadge,
            audioBadge = audioBadge,
            detailsLine = detailsLine,
        )
    }

    fun buildTranscodeUrl(
        sourceUrl: String,
        stream: Stream? = null,
        baseUrl: String = StremioApi.BASE_URL,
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

    fun toAbsoluteUrl(url: String, baseUrl: String = StremioApi.BASE_URL): String {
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

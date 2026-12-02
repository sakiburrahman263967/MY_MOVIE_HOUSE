package com.sakib.mymoviehouse.data.remote

import com.google.gson.Gson
import com.sakib.mymoviehouse.data.model.PlayableStream
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.data.model.StreamSourceType

data class ResolvedStream(
    val playableUrl: String,
    val rawUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val preferLibVlc: Boolean = false,
    val isHls: Boolean = false,
    val isEmbed: Boolean = false,
    val isCustomFtp: Boolean = false,
    val isEmby: Boolean = false,
    val isDirect: Boolean = false,
    val serverLabel: String = "",
    val addonLabel: String = "",
    val addonId: String = "",
    val qualityBadge: String = "HD",
    val sizeBadge: String? = null,
    val audioBadge: String? = null,
    val languageLabel: String = "Unknown",
    val audioLangs: List<String> = emptyList(),
    val isDualAudio: Boolean = false,
    val isMultiAudio: Boolean = false,
    val isDubbed: Boolean = false,
    val modeBadge: String = "Direct",
    val detailsLine: String = "",
) {
    val headersJson: String
        get() = if (headers.isEmpty()) "" else Gson().toJson(headers)
}

/**
 * Pure on-device stream resolver matching streamParser.js + addon-manager.js 1:1:
 * - Filters out non-playable torrent/magnet/donate items
 * - Parses quality, file size, sound codec, all 14 audio languages, Dual/Multi/Dubbed tags
 * - Preserves HTTP headers (X-Emby-Token, MovieBox CDN UA, Stremio proxyHeaders)
 * - Flags MKV / AVI / TS / AC3 / EAC3 / DTS / HEVC / Custom FTP / Emby for LibVLC hardware decoding
 * - Sorts: Emby & Custom FTP > Direct Links (incl. MovieBox / Dramachi / WebStreamr) > Embeds
 */
object StreamUrlResolver {

    private val qualityRegex = Regex("(4K|2160p|1440p|1080p|720p|480p|360p|UHD|FHD|HD|SD)", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("(\\d+(?:\\.\\d+)?\\s*(?:GB|MB|GiB|MiB))", RegexOption.IGNORE_CASE)
    private val vlcCodecRegex = Regex(
        "(\\.mkv(\\b|\\?)|\\.avi(\\b|\\?)|\\.ts(\\b|\\?)|\\.flv(\\b|\\?)|\\bac3\\b|\\be-?ac3\\b|\\bddp\\b|\\bdd\\+|\\bdts(-hd)?\\b|\\btruehd\\b|\\bhevc\\b|\\bh\\.?265\\b|\\bx265\\b|10bit)",
        RegexOption.IGNORE_CASE
    )
    private val audioTagRegex = Regex("(Atmos|DDP5\\.1|EAC3|AC3|DTS-HD|DTS|TrueHD|AAC|5\\.1|7\\.1)", RegexOption.IGNORE_CASE)

    private val langPatterns: List<Pair<String, Regex>> = listOf(
        "Bangla" to Regex("\\b(bangla|bengali|ben)\\b", RegexOption.IGNORE_CASE),
        "Hindi" to Regex("\\b(hindi|hin)\\b", RegexOption.IGNORE_CASE),
        "English" to Regex("\\b(english|eng)\\b", RegexOption.IGNORE_CASE),
        "Tamil" to Regex("\\b(tamil|tam)\\b", RegexOption.IGNORE_CASE),
        "Telugu" to Regex("\\b(telugu|tel)\\b", RegexOption.IGNORE_CASE),
        "Malayalam" to Regex("\\b(malayalam|mal)\\b", RegexOption.IGNORE_CASE),
        "Kannada" to Regex("\\b(kannada|kan)\\b", RegexOption.IGNORE_CASE),
        "Urdu" to Regex("\\b(urdu|urd)\\b", RegexOption.IGNORE_CASE),
        "Korean" to Regex("\\b(korean|kor)\\b", RegexOption.IGNORE_CASE),
        "Japanese" to Regex("\\b(japanese|jap|jpn)\\b", RegexOption.IGNORE_CASE),
        "Spanish" to Regex("\\b(spanish|spa|es)\\b", RegexOption.IGNORE_CASE),
        "French" to Regex("\\b(french|fre|fra)\\b", RegexOption.IGNORE_CASE),
        "German" to Regex("\\b(german|ger|deu)\\b", RegexOption.IGNORE_CASE),
        "Arabic" to Regex("\\b(arabic|ara)\\b", RegexOption.IGNORE_CASE),
    )

    private val embedHostHints = listOf(
        "/embed/", "embed.", "player.", "vidsrc", "autoembed", "2embed", "superembed",
        "moviesapi", "multiembed", "smashystream", "vidplay", "filemoon", "streamwish",
        "doodstream", "dood.", "voe.sx", "mixdrop", "streamtape", "upstream", "film1k.xyz"
    )

    fun isValidPlayableStream(stream: Stream): Boolean {
        val raw = stream.url?.takeIf { it.isNotBlank() }
            ?: stream.rawUrl?.takeIf { it.isNotBlank() }
            ?: stream.externalUrl?.takeIf { it.isNotBlank() }
            ?: return false

        if (!raw.startsWith("http://", ignoreCase = true) && !raw.startsWith("https://", ignoreCase = true)) {
            return false
        }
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
            addonName.contains("bdix", ignoreCase = true) ||
            serverName.contains("ftp", ignoreCase = true) ||
            name.contains("[CustomFTP]", ignoreCase = true) ||
            name.contains("[BDIX FTP]", ignoreCase = true)
    }

    fun isEmbySource(stream: Stream): Boolean {
        val addonId = stream.addonId.orEmpty()
        val name = stream.name.orEmpty()
        val url = (stream.url ?: stream.rawUrl).orEmpty()
        return addonId.startsWith("emby-", ignoreCase = true) ||
            name.contains("[Emby]", ignoreCase = true) ||
            url.contains("/emby/Videos/", ignoreCase = true)
    }

    fun isEmbedUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.contains(".mp4") ||
            lower.contains(".m3u8") ||
            lower.contains(".mkv") ||
            lower.contains(".avi") ||
            lower.contains(".webm") ||
            lower.contains("/emby/Videos/", ignoreCase = true) ||
            lower.contains("hakunaymatata.com", ignoreCase = true)
        ) {
            return false
        }
        return embedHostHints.any { lower.contains(it) }
    }

    fun resolve(stream: Stream): ResolvedStream? {
        if (!isValidPlayableStream(stream)) return null

        val directUrl = stream.url?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: stream.rawUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: stream.externalUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: return null

        if (streamLooksLikeTrailerOrTeaserOrYoutubeStream(stream, directUrl)) return null

        val isEmby = isEmbySource(stream)
        val isCustomFtp = isCustomFtpSource(stream) || isEmby
        val isEmbed = !isCustomFtp && !isEmby && (
            isEmbedUrl(directUrl) ||
                (stream.url.isNullOrBlank() && !stream.externalUrl.isNullOrBlank())
            )

        val combinedText = listOfNotNull(
            stream.name,
            stream.title,
            stream.description,
            stream.language,
            stream.codec,
            stream.sound,
            stream.behaviorHints?.filename,
            stream.behaviorHints?.audioCodec,
            stream.behaviorHints?.audio,
            stream.behaviorHints?.audioCodecName,
            stream.rawUrl,
            directUrl,
        ).joinToString(" ")

        val isHls = !isEmbed && directUrl.contains(".m3u8", ignoreCase = true)
        val preferLibVlc = !isEmbed && !isHls && (
            isEmby ||
                stream.behaviorHints?.notWebReady == true ||
                vlcCodecRegex.containsMatchIn(combinedText)
            )

        val isDirect = !isEmbed

        val parsedFirstLine = stream.name?.lineSequence()?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
        val serverLabel = (stream.serverName?.takeIf { it.isNotBlank() }
            ?: parsedFirstLine
            ?: stream.addonName?.takeIf { it.isNotBlank() }
            ?: "Stream Source")
            .replace("[CloudStream]", "", ignoreCase = true)
            .replace("[CustomFTP]", "", ignoreCase = true)
            .replace("[BDIX FTP]", "", ignoreCase = true)
            .replace("[Emby]", "", ignoreCase = true)
            .trim()
            .ifBlank {
                when {
                    isEmby -> "Emby Server"
                    isCustomFtp -> "Custom FTP"
                    else -> "Direct Server"
                }
            }

        val addonLabel = stream.addonName?.takeIf { it.isNotBlank() }
            ?: stream.addonId?.takeIf { it.isNotBlank() }
            ?: serverLabel

        val qualityBadge = (stream.quality?.takeIf { it.isNotBlank() }
            ?: qualityRegex.find(combinedText)?.value
            ?: "HD").uppercase()

        val cleanedForSize = combinedText.replace(Regex("~?[\\d.]+\\s*Mbps", RegexOption.IGNORE_CASE), "")
        val sizeBadge = stream.size?.takeIf { it.isNotBlank() }
            ?: sizeRegex.find(cleanedForSize)?.value?.uppercase()

        val audioBadge = stream.sound?.takeIf { it.isNotBlank() }
            ?: audioTagRegex.find(combinedText)?.value

        val detectedLangs = (stream.audioLangs + langPatterns.filter { it.second.containsMatchIn(combinedText) }.map { it.first }).distinct()
        val isDual = stream.isDual || Regex("\\b(dual\\s*audio|dual)\\b", RegexOption.IGNORE_CASE).containsMatchIn(combinedText) || detectedLangs.size >= 2
        val isMulti = stream.isMulti || Regex("\\b(multi\\s*audio|multi\\s*sub|multiaudio|multi)\\b", RegexOption.IGNORE_CASE).containsMatchIn(combinedText) || detectedLangs.size > 2
        val isDubbed = stream.isDubbed || Regex("\\b(dubbed|dub)\\b", RegexOption.IGNORE_CASE).containsMatchIn(combinedText)

        val languageLabel = stream.language?.takeIf { it.isNotBlank() } ?: when {
            isMulti -> "Multi Audio"
            isDual -> "Dual Audio"
            detectedLangs.isNotEmpty() -> detectedLangs.joinToString(", ")
            else -> "Audio: Unknown"
        }

        val modeBadge = when {
            isEmby -> "Emby • VLC"
            isCustomFtp && preferLibVlc -> "FTP • VLC"
            isCustomFtp -> "Custom FTP"
            isEmbed -> "Embed"
            preferLibVlc -> "LibVLC HW"
            isHls -> "HLS"
            else -> "Direct"
        }

        val detailParts = buildList {
            stream.title?.lineSequence()?.map { it.trim() }?.filter { it.isNotBlank() }?.forEach { add(it) }
            stream.description?.takeIf { it.isNotBlank() }?.let { add(it.trim()) }
        }
        val detailsLine = detailParts.joinToString(" • ").ifBlank {
            stream.behaviorHints?.filename ?: directUrl
        }

        return ResolvedStream(
            playableUrl = directUrl,
            rawUrl = directUrl,
            headers = stream.behaviorHints?.proxyHeaders?.request.orEmpty(),
            preferLibVlc = preferLibVlc,
            isHls = isHls,
            isEmbed = isEmbed,
            isCustomFtp = isCustomFtp,
            isEmby = isEmby,
            isDirect = isDirect,
            serverLabel = serverLabel,
            addonLabel = addonLabel,
            addonId = stream.addonId.orEmpty().ifBlank { serverLabel.lowercase() },
            qualityBadge = qualityBadge,
            sizeBadge = sizeBadge,
            audioBadge = audioBadge,
            languageLabel = languageLabel,
            audioLangs = detectedLangs,
            isDualAudio = isDual,
            isMultiAudio = isMulti,
            isDubbed = isDubbed,
            modeBadge = modeBadge,
            detailsLine = detailsLine,
        )
    }

    fun fromPlayable(p: PlayableStream): ResolvedStream {
        val isEmby = p.sourceType == StreamSourceType.EMBY_SERVER
        val isFtp = p.sourceType == StreamSourceType.CUSTOM_FTP || p.sourceType == StreamSourceType.BDIX_FTP || isEmby
        return ResolvedStream(
            playableUrl = p.url,
            rawUrl = p.url,
            headers = p.headers,
            preferLibVlc = p.preferLibVlc,
            isHls = p.isHls,
            isEmbed = false,
            isCustomFtp = isFtp,
            isEmby = isEmby,
            isDirect = true,
            serverLabel = p.serverLabel,
            addonLabel = p.serverLabel,
            addonId = p.serverLabel.lowercase(),
            qualityBadge = p.qualityBadge,
            sizeBadge = p.sizeBadge,
            audioBadge = p.audioBadge,
            modeBadge = if (p.preferLibVlc) "LibVLC HW" else if (p.isHls) "HLS" else "Direct",
            detailsLine = p.detailsLine,
        )
    }

    /** Sort order: Emby & Custom FTP > MovieBox/Direct Links > Embeds. */
    fun sortStreams(list: List<ResolvedStream>): List<ResolvedStream> {
        return list.distinctBy { it.playableUrl }.sortedWith(
            compareByDescending<ResolvedStream> { it.isCustomFtp || it.isEmby }
                .thenBy { it.isEmbed }
                .thenByDescending { it.addonId == "moviebox-tui" || it.addonId == "dramachi" }
                .thenByDescending { it.isDirect }
                .thenByDescending { resolutionRank(it.qualityBadge) }
        )
    }

    /**
     * Strict sort for Resource/Streams Box:
     * 1. Selected first
     * 2. Quality (High to Low: 4K > 1080p > 720p > SD)
     * 3. Size (Largest to Smallest)
     * 4. Reliable direct sources
     */
    fun sortStreamsForResourceBox(
        list: List<ResolvedStream>,
        selectedUrl: String? = null,
    ): List<ResolvedStream> {
        return list.distinctBy { it.playableUrl }.sortedWith(
            compareByDescending<ResolvedStream> { selectedUrl != null && it.playableUrl == selectedUrl }
                .thenByDescending { resolutionRank(it.qualityBadge) }
                .thenByDescending { parseSizeBytes(it.sizeBadge) }
                .thenByDescending { it.isCustomFtp || it.isEmby }
                .thenBy { it.isEmbed }
        )
    }

    fun parseSizeBytes(sizeBadge: String?): Long {
        if (sizeBadge.isNullOrBlank()) return 0L
        val clean = sizeBadge.trim().uppercase()
        val num = clean.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: return 0L
        return when {
            clean.contains("GB") -> (num * 1024.0 * 1024.0 * 1024.0).toLong()
            clean.contains("MB") -> (num * 1024.0 * 1024.0).toLong()
            clean.contains("KB") -> (num * 1024.0).toLong()
            else -> num.toLong()
        }
    }

    private fun resolutionRank(quality: String): Int = when {
        quality.contains("4K") || quality.contains("2160") -> 2160
        quality.contains("1440") || quality.contains("2K") -> 1440
        quality.contains("1080") || quality.contains("FHD") -> 1080
        quality.contains("720") -> 720
        quality.contains("480") -> 480
        else -> 360
    }
}

private fun streamLooksLikeTrailerOrTeaserOrYoutubeStream(stream: Stream, directUrl: String): Boolean {
    val hay = listOfNotNull(
        stream.name, stream.title, stream.description,
        stream.rawUrl, stream.externalUrl, stream.url, directUrl,
        stream.behaviorHints?.filename,
    ).joinToString(" ").lowercase()
    return hay.contains("trailer") || hay.contains("teaser") ||
        hay.contains("youtube") || hay.contains("youtu.be") || hay.contains("yt_id:")
}

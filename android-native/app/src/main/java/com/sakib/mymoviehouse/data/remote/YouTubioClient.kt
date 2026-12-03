package com.sakib.mymoviehouse.data.remote

import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class YouTubioCatalogResponse(
    val metas: List<YouTubioMetaItem>? = null,
)

data class YouTubioMetaItem(
    val id: String? = null,
    val type: String? = null,
    val name: String? = null,
    val poster: String? = null,
    val description: String? = null,
    val releaseInfo: Any? = null,
)

data class YouTubioStreamsResponse(
    val streams: List<YouTubioStreamItem>? = null,
)

data class YouTubioStreamItem(
    val name: String? = null,
    val title: String? = null,
    val ytId: String? = null,
    val url: String? = null,
    val externalUrl: String? = null,
    val description: String? = null,
)

data class ResolvedTrailer(
    val ytId: String,
    val title: String,
    val streamUrl: String? = null,
)

/**
 * On-Device Client for YouTubio Addon:
 * - Manifest: https://youtubio.elfhosted.com/{}/manifest.json
 * - Catalog: yt_id::ytsearch
 * - Stream: /{config}/stream/YouTube/<id>.json
 * - Caches resolved trailer URLs (or not-found) for 24 hours in PrefsStore
 * - Strict 8-second timeout, fails silently without dialogs
 */
object YouTubioClient {

    private const val BASE_URL = "https://youtubio.elfhosted.com/%7B%7D"

    suspend fun resolveTrailer(
        title: String,
        year: String? = null,
        seasonNumber: Int? = null,
    ): ResolvedTrailer? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext null

        val cacheKey = buildCacheKey(cleanTitle, year, seasonNumber)
        val cached = PrefsStore.getTrailerCache(cacheKey)
        if (cached != null) {
            if (cached == "NONE") {
                AppLogger.trailer("cacheHit key=$cacheKey result=NONE")
                return@withContext null
            }
            val parts = cached.split("|||")
            val ytId = parts.firstOrNull()?.trim()
            val trailerTitle = parts.getOrNull(1)?.trim() ?: "$cleanTitle Trailer"
            val cachedUrl = parts.getOrNull(2)?.trim()?.takeIf { it.startsWith("http") }
            if (!ytId.isNullOrBlank()) {
                AppLogger.trailer("cacheHit key=$cacheKey ytId=$ytId")
                return@withContext ResolvedTrailer(
                    ytId = ytId,
                    title = trailerTitle,
                    streamUrl = cachedUrl,
                )
            }
        }

        try {
            withTimeout(8_000L) {
                val query = buildQuery(cleanTitle, year, seasonNumber)
                val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name()).replace("+", "%20")
                val catalogUrl = "$BASE_URL/catalog/YouTube/yt_id::ytsearch/search=$encodedQuery.json"

                val (catOk, catMs, catBody) = HttpClients.timedGetString(catalogUrl)
                if (!catOk || catBody.isNullOrBlank()) {
                    AppLogger.trailer("YouTubio catalog failed host=${AppLogger.maskUrl(catalogUrl)} status=$catBody (${catMs}ms)")
                    return@withTimeout null
                }

                val catalogResp = runCatching {
                    HttpClients.gson.fromJson(catBody, YouTubioCatalogResponse::class.java)
                }.getOrNull()
                val metas = catalogResp?.metas.orEmpty()
                if (metas.isEmpty()) {
                    AppLogger.trailer("YouTubio catalog empty for '$cleanTitle' (${catMs}ms)")
                    PrefsStore.setTrailerCache(cacheKey, "NONE")
                    return@withTimeout null
                }

                val bestMeta = pickBestTrailerMatch(metas, cleanTitle, year)
                if (bestMeta == null || bestMeta.id.isNullOrBlank()) {
                    AppLogger.trailer("YouTubio no matching trailer candidate among ${metas.size} items")
                    PrefsStore.setTrailerCache(cacheKey, "NONE")
                    return@withTimeout null
                }

                val matchedId = bestMeta.id
                val encodedId = URLEncoder.encode(matchedId, StandardCharsets.UTF_8.name()).replace("+", "%20")
                val streamUrl = "$BASE_URL/stream/YouTube/$encodedId.json"

                val (stOk, stMs, stBody) = HttpClients.timedGetString(streamUrl)
                if (!stOk || stBody.isNullOrBlank()) {
                    AppLogger.trailer("YouTubio stream lookup failed status=$stBody (${stMs}ms)")
                    return@withTimeout null
                }
                val streamResp = runCatching {
                    HttpClients.gson.fromJson(stBody, YouTubioStreamsResponse::class.java)
                }.getOrNull()
                val streams = streamResp?.streams.orEmpty()

                var ytId = streams.firstNotNullOfOrNull { it.ytId?.takeIf { id -> id.isNotBlank() } }
                if (ytId.isNullOrBlank()) {
                    val external = streams.firstNotNullOfOrNull { it.externalUrl?.takeIf { u -> u.isNotBlank() } }
                    if (!external.isNullOrBlank() && external.contains("v=")) {
                        ytId = external.substringAfter("v=").substringBefore("&")
                    }
                }
                if (ytId.isNullOrBlank() && matchedId.startsWith("yt_id:")) {
                    ytId = matchedId.removePrefix("yt_id:").trim()
                }

                if (ytId.isNullOrBlank()) {
                    AppLogger.trailer("YouTubio resolved item had blank ytId")
                    PrefsStore.setTrailerCache(cacheKey, "NONE")
                    return@withTimeout null
                }

                val resolvedTitle = bestMeta.name ?: "$cleanTitle Official Trailer"
                val directStreamUrl = streams.firstNotNullOfOrNull { it.url?.takeIf { u -> u.startsWith("http") } }

                PrefsStore.setTrailerCache(
                    cacheKey,
                    listOfNotNull(ytId, resolvedTitle, directStreamUrl).joinToString("|||"),
                )
                AppLogger.trailer("YouTubio resolved ytId=$ytId directHost=${AppLogger.maskUrl(directStreamUrl)} (${catMs + stMs}ms)")
                ResolvedTrailer(
                    ytId = ytId,
                    title = resolvedTitle,
                    streamUrl = directStreamUrl,
                )
            }
        } catch (e: TimeoutCancellationException) {
            AppLogger.trailer("YouTubio timed out for '$cleanTitle'")
            null
        } catch (e: Exception) {
            // Fail silently as required: no error dialogs, keep static backdrop
            AppLogger.trailerError("YouTubio error for '$cleanTitle'", e)
            null
        }
    }

    private fun buildQuery(title: String, year: String?, seasonNumber: Int?): String {
        return if (seasonNumber != null && seasonNumber > 0) {
            "$title season $seasonNumber official trailer"
        } else if (!year.isNullOrBlank() && year.length >= 4) {
            val cleanYear = year.take(4)
            "$title $cleanYear official trailer"
        } else {
            "$title official trailer"
        }
    }

    internal fun pickBestTrailerMatch(
        metas: List<YouTubioMetaItem>,
        title: String,
        year: String?,
    ): YouTubioMetaItem? {
        val titleWords = title.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 2 }

        val negativeKeywords = listOf(
            "reaction",
            "review",
            "fan made",
            "fan-made",
            "fan trailer",
            "concept trailer",
            "parody",
            "spoof",
            "breakdown",
            "ending explained",
            "easter egg",
            "recap",
        )

        val candidates = metas.filter { item ->
            val name = item.name?.lowercase() ?: return@filter false

            // Skip anything matching negative keywords
            if (negativeKeywords.any { neg -> name.contains(neg) }) return@filter false

            // Skip if duration > 6 minutes (360 seconds) indicated in description or title
            if (hasDurationOverSixMinutes(name, item.description.orEmpty())) return@filter false

            // Must contain trailer or teaser
            val hasTrailerWord = name.contains("trailer") || name.contains("teaser") || name.contains("preview")
            if (!hasTrailerWord) return@filter false

            // Must contain at least one major title word
            if (titleWords.isNotEmpty() && !titleWords.any { word -> name.contains(word) }) return@filter false

            true
        }

        if (candidates.isEmpty()) {
            // Safe fallback: respect negative keywords & <= 6m duration guard
            val safePool = metas.filter { item ->
                val name = item.name?.lowercase() ?: return@filter false
                !negativeKeywords.any { neg -> name.contains(neg) } &&
                    !hasDurationOverSixMinutes(name, item.description.orEmpty())
            }
            return safePool.firstOrNull { it.name?.contains("trailer", ignoreCase = true) == true }
                ?: safePool.firstOrNull()
        }

        // Score candidates: prefer "official", trailer over teaser, matching year
        return candidates.maxByOrNull { item ->
            val name = item.name?.lowercase() ?: ""
            var score = 0
            if (name.contains("official trailer")) score += 20
            else if (name.contains("official")) score += 10

            if (name.contains("trailer")) score += 5
            if (!year.isNullOrBlank() && name.contains(year.take(4))) score += 8
            if (name.contains("teaser")) score += 2
            score
        }
    }

    private fun hasDurationOverSixMinutes(name: String, desc: String): Boolean {
        val text = "$name $desc".lowercase()
        // Check for (06:xx, 07:xx, 10:xx, etc.) or "7 minutes" or "10 mins"
        val minRegex = Regex("([6-9]|\\d{2,})\\s*(?:min|minute|m\\b)")
        val timeRegex = Regex("\\b0?([6-9]|\\d{2}):\\d{2}\\b")
        return minRegex.containsMatchIn(text) || timeRegex.containsMatchIn(text)
    }

    private fun buildCacheKey(title: String, year: String?, seasonNumber: Int?): String {
        val s = if (seasonNumber != null && seasonNumber > 0) "s$seasonNumber" else "mov"
        val y = year?.take(4) ?: "0000"
        val clean = title.lowercase().replace(Regex("[^a-z0-9]"), "")
        return "${clean}_${y}_$s"
    }
}

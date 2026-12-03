package com.sakib.mymoviehouse.data.remote

import com.sakib.mymoviehouse.data.local.LocalSourcesStore
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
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
 * - Manifest: https://youtubio.elfhosted.com/%7B%7D/manifest.json
 * - Catalog: yt_id::ytsearch
 * - Stream: /{config}/stream/YouTube/<id>.json
 * - Caches resolved trailer URLs (or verified not-found) in PrefsStore
 * - Strict 12-second outer timeout, fails silently without dialogs
 */
object YouTubioClient {

    private const val DEFAULT_BASE_URL = "https://youtubio.elfhosted.com/%7B%7D"

    private fun resolveBaseUrl(): String? {
        val addons = LocalSourcesStore.getAddons()
        val youtubio = addons.firstOrNull {
            it.id.equals("youtubio", ignoreCase = true) ||
                it.manifestUrl.contains("youtubio", ignoreCase = true)
        }
        if (youtubio != null && !youtubio.enabled) {
            AppLogger.trailer("YouTubio skipped: addon disabled in Settings")
            return null
        }
        val rawManifest = youtubio?.manifestUrl?.trim().orEmpty()
        if (rawManifest.isBlank()) return DEFAULT_BASE_URL
        val base = rawManifest.trimEnd('/').replace(Regex("/manifest\\.json$", RegexOption.IGNORE_CASE), "")
        return if (base.contains("youtubio.elfhosted.com", ignoreCase = true) &&
            !base.contains("%7B%7D", ignoreCase = true) &&
            !base.contains("{}")
        ) {
            DEFAULT_BASE_URL
        } else {
            base
        }
    }

    suspend fun resolveTrailer(
        title: String,
        year: String? = null,
        seasonNumber: Int? = null,
    ): ResolvedTrailer? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext null

        val baseUrl = resolveBaseUrl() ?: return@withContext null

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
            withTimeout(12_000L) {
                var catSucceeded = false
                var totalCatMs = 0L
                val primaryQuery = buildQuery(cleanTitle, year, seasonNumber)
                var bestMeta: YouTubioMetaItem? = null

                val (ok1, ms1, metas1) = fetchCatalogCandidates(baseUrl, primaryQuery)
                totalCatMs += ms1
                if (ok1) {
                    catSucceeded = true
                    bestMeta = pickBestTrailerMatch(metas1, cleanTitle, year)
                }

                // Fallback to general official trailer if season-specific search yielded no match
                if (bestMeta == null && seasonNumber != null && seasonNumber > 0) {
                    val fallbackQuery = buildQuery(cleanTitle, year, null)
                    val (ok2, ms2, metas2) = fetchCatalogCandidates(baseUrl, fallbackQuery)
                    totalCatMs += ms2
                    if (ok2) {
                        catSucceeded = true
                        bestMeta = pickBestTrailerMatch(metas2, cleanTitle, year)
                    }
                }

                val currentBestMeta = bestMeta
                val rawBestId = currentBestMeta?.id
                if (currentBestMeta == null || rawBestId.isNullOrBlank()) {
                    AppLogger.trailer("YouTubio no matching trailer candidate for '$cleanTitle' catOk=$catSucceeded (${totalCatMs}ms)")
                    if (catSucceeded) {
                        PrefsStore.setTrailerCache(cacheKey, "NONE")
                    }
                    return@withTimeout null
                }

                val matchedId = rawBestId.trim()
                val catalogYtId = when {
                    matchedId.startsWith("yt_id:", ignoreCase = true) ->
                        matchedId.substringAfter(":").trim().takeIf { it.isNotBlank() && !it.contains("::") }
                    matchedId.matches(Regex("^[a-zA-Z0-9_-]{8,16}$")) -> matchedId
                    else -> null
                }

                val encodedId = URLEncoder.encode(matchedId, StandardCharsets.UTF_8.name()).replace("+", "%20")
                val streamUrl = "$baseUrl/stream/YouTube/$encodedId.json"

                var stMs = 0L
                var streams: List<YouTubioStreamItem> = emptyList()
                val streamResult = withTimeoutOrNull(3_000L) {
                    val (stOk, elapsed, stBody) = HttpClients.timedGetString(streamUrl)
                    stMs = elapsed
                    if (!stOk || stBody.isNullOrBlank()) {
                        AppLogger.trailer("YouTubio stream lookup skipped/failed host=${AppLogger.maskUrl(streamUrl)} (${elapsed}ms)")
                        emptyList()
                    } else {
                        runCatching {
                            HttpClients.gson.fromJson(stBody, YouTubioStreamsResponse::class.java)
                        }.getOrNull()?.streams.orEmpty()
                    }
                }
                if (streamResult != null) {
                    streams = streamResult
                } else {
                    AppLogger.trailer("YouTubio stream lookup timed out (3s); using catalog ytId fallback")
                }

                var ytId = streams.firstNotNullOfOrNull { it.ytId?.takeIf { id -> id.isNotBlank() } }
                if (ytId.isNullOrBlank()) {
                    val external = streams.firstNotNullOfOrNull { it.externalUrl?.takeIf { u -> u.isNotBlank() } }
                    if (!external.isNullOrBlank() && external.contains("v=")) {
                        ytId = external.substringAfter("v=").substringBefore("&")
                    }
                }
                if (ytId.isNullOrBlank()) {
                    ytId = catalogYtId
                }

                if (ytId.isNullOrBlank()) {
                    AppLogger.trailer("YouTubio resolved item had blank ytId")
                    if (catSucceeded) {
                        PrefsStore.setTrailerCache(cacheKey, "NONE")
                    }
                    return@withTimeout null
                }

                val resolvedTitle = currentBestMeta.name ?: "$cleanTitle Official Trailer"
                val directStreamUrl = streams.firstNotNullOfOrNull { it.url?.takeIf { u -> u.startsWith("http") } }

                PrefsStore.setTrailerCache(
                    cacheKey,
                    listOfNotNull(ytId, resolvedTitle, directStreamUrl).joinToString("|||"),
                )
                AppLogger.trailer("YouTubio resolved ytId=$ytId directHost=${AppLogger.maskUrl(directStreamUrl)} (${totalCatMs + stMs}ms)")
                ResolvedTrailer(
                    ytId = ytId,
                    title = resolvedTitle,
                    streamUrl = directStreamUrl,
                )
            }
        } catch (_: TimeoutCancellationException) {
            AppLogger.trailer("YouTubio timed out (12s) for '$cleanTitle'")
            null
        } catch (e: Exception) {
            // Fail silently as required: no error dialogs, keep static backdrop
            AppLogger.trailerError("YouTubio error for '$cleanTitle'", e)
            null
        }
    }

    private suspend fun fetchCatalogCandidates(
        baseUrl: String,
        query: String,
    ): Triple<Boolean, Long, List<YouTubioMetaItem>> {
        val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val catalogUrl = "$baseUrl/catalog/YouTube/yt_id::ytsearch/search=$encodedQuery.json"
        val (catOk, catMs, catBody) = HttpClients.timedGetString(catalogUrl)
        if (!catOk || catBody.isNullOrBlank()) {
            AppLogger.trailer("YouTubio catalog failed host=${AppLogger.maskUrl(catalogUrl)} err=${AppLogger.maskText(catBody)} (${catMs}ms)")
            return Triple(false, catMs, emptyList())
        }
        val catalogResp = runCatching {
            HttpClients.gson.fromJson(catBody, YouTubioCatalogResponse::class.java)
        }.getOrNull()
        val metas = catalogResp?.metas.orEmpty()
        return Triple(true, catMs, metas)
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

package com.sakib.mymoviehouse.data.remote

import android.util.Base64
import com.google.gson.JsonParser
import com.sakib.mymoviehouse.data.model.BehaviorHints
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.CloudStreamPlugin
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.ProxyHeaders
import com.sakib.mymoviehouse.data.model.Stream
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Native on-device port of CloudStream catalog scrapers & adult/special site extractors
 * from backend/addon-manager.js:
 * - Film1K (country, year, classic era, category, search, pagination + iframe/film1k.xyz resolver)
 * - AzNude (recent, movies, trending, celebs A-Z letter filter, search, pagination + HLS/MP4 resolver)
 * - XNXX (txnhh.com + setVideoHLS/High/Low)
 * - Xvideos (xvideos.com + setVideoHLS/High/Low)
 * - JavGuru (jav.guru + iframe base64 decode)
 * - Eporner (eporner.com/api/v2 + direct dload links)
 * - Regional/niched CloudStream catalog queries via TMDB
 */
object DirectSiteScrapers {

    private val customMetaCache = ConcurrentHashMap<String, Meta>()

    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    fun isCustomScrapedId(id: String): Boolean = id.startsWith("cs:")

    suspend fun fetchCloudStreamPluginCatalog(
        plugin: CloudStreamPlugin,
        repoName: String,
        type: String,
        page: Int = 1,
        extra: Map<String, String> = emptyMap(),
        tmdbClient: TmdbClient,
    ): List<Meta> {
        val pName = plugin.name.lowercase()
        val pRepo = repoName.lowercase()
        val pLang = plugin.language.orEmpty().lowercase()
        val pTypes = plugin.tvTypes
        val searchQuery = extra["search"].orEmpty().trim()
        val reqPage = extra["page"]?.toIntOrNull()?.coerceAtLeast(1) ?: page.coerceAtLeast(1)

        val isAdult = pName.contains("porn") || pName.contains("hentai") || pName.contains("cam4") ||
            pName.contains("xxx") || pName.contains("cxxx") || pName.contains("adult") ||
            pName.contains("jav") || pName.contains("perverzija") || pName.contains("actionview") ||
            pName.contains("desisins") || pName.contains("film1k") || pName.contains("aznude") ||
            pTypes.any { it.equals("NSFW", true) } || Regex("cxxx|nsfw", RegexOption.IGNORE_CASE).containsMatchIn(pRepo)

        if (isAdult) {
            if (pName.contains("film1k")) {
                return scrapeFilm1kCatalog(
                    page = reqPage,
                    searchQuery = searchQuery,
                    country = extra["country"].orEmpty(),
                    year = extra["year"].orEmpty(),
                    classic = extra["classic"].orEmpty(),
                    category = extra["category"].orEmpty(),
                )
            }
            if (pName.contains("aznude")) {
                return scrapeAzNudeCatalog(
                    page = reqPage,
                    searchQuery = searchQuery,
                    section = extra["type"] ?: extra["section"] ?: "recent",
                    letter = extra["letter"].orEmpty(),
                )
            }
            if (pName.contains("xvideos")) {
                val res = scrapeXvideosCatalog(reqPage, searchQuery)
                if (res.isNotEmpty()) return res
            }
            if (pName.contains("xnxx")) {
                val res = scrapeXnxxCatalog(reqPage, searchQuery)
                if (res.isNotEmpty()) return res
            }
            if (pName.contains("javguru") || pName.contains("javmost") || pName.contains("superjav") || pName.contains("jav")) {
                val res = scrapeJavCatalog(
                    page = if (pName.contains("javmost")) reqPage + 1 else reqPage,
                    searchQuery = searchQuery.ifBlank { if (pName.contains("javmost")) "uncensored" else "" },
                )
                if (res.isNotEmpty()) return res
            }

            val nicheQuery = searchQuery.ifBlank {
                when {
                    pName.contains("desi") || pName.contains("indian") -> "indian"
                    pName.contains("hentai") || pName.contains("anime") -> "hentai"
                    pName.contains("allporn") -> "hd"
                    pName.contains("porn4fans") -> "verified"
                    pName.contains("cam4") -> "cam"
                    pName.contains("asian") -> "asian"
                    else -> {
                        val keys = listOf("popular", "hd", "trending", "top", "new", "viral", "cinema")
                        keys[abs((pName + plugin.pluginKey).hashCode()) % keys.size]
                    }
                }
            }
            return scrapeEpornerCatalog(nicheQuery, reqPage)
        }

        if (searchQuery.isNotBlank()) {
            return tmdbClient.search(searchQuery).filter { it.type == type || type.isBlank() }
        }

        val isTv = type == "series" || type == "tv"
        val pluginHash = abs((pName + plugin.pluginKey).hashCode())
        val providerPage = (pluginHash % 4) + 1
        val querySuffix = when {
            pName.contains("uhd") || pName.contains("4k") ->
                "sort_by=popularity.desc&vote_count.gte=800&with_genres=28,878&page=$reqPage"
            pName.contains("coflix") || pName.contains("french") ->
                "sort_by=popularity.desc&with_origin_country=FR|GB|CA&page=$reqPage"
            pName.contains("banglaplex") || pName.contains("dhaka") || pName.contains("bdix") || pName.contains("icc") || pName.contains("roar") ->
                "with_original_language=bn&sort_by=popularity.desc&page=${(pluginHash % 3) + reqPage}"
            pName.contains("cinefreak") ->
                "with_genres=53,9648&sort_by=vote_average.desc&vote_count.gte=300&page=$reqPage"
            pName.contains("themoviesflix") || pName.contains("emw") ->
                "with_original_language=hi&sort_by=popularity.desc&page=${(pluginHash % 2) + reqPage}"
            pName.contains("hdhub") || pName.contains("desi") || pName.contains("bolly") ->
                "with_original_language=hi&sort_by=release_date.desc&vote_count.gte=20&page=$reqPage"
            pName.contains("anime") || pTypes.any { it.contains("Anime", true) } ->
                "with_genres=16&with_original_language=ja&sort_by=popularity.desc&page=${(pluginHash % 3) + reqPage}"
            pName.contains("cartoon") || pName.contains("toon") ->
                "with_genres=16&sort_by=popularity.desc&page=$reqPage"
            pName.contains("kdrama") || pName.contains("asian") || pLang == "ko" || pTypes.any { it.contains("Asian", true) } ->
                "with_original_language=ko&sort_by=popularity.desc&page=$reqPage"
            pName.contains("showbox") || pName.contains("superstream") ->
                "sort_by=revenue.desc&vote_count.gte=500&page=$providerPage"
            else -> {
                val sorts = listOf("popularity.desc", "revenue.desc", "vote_average.desc", "primary_release_date.desc")
                "sort_by=${sorts[pluginHash % sorts.size]}&vote_count.gte=100&page=$providerPage"
            }
        }
        return tmdbClient.discoverForCloudStream(isTv = isTv, queryParams = querySuffix)
    }

    suspend fun scrapeFilm1kCatalog(
        page: Int = 1,
        searchQuery: String = "",
        country: String = "",
        year: String = "",
        classic: String = "",
        category: String = "",
    ): List<Meta> {
        val p = page.coerceAtLeast(1)
        val q = searchQuery.trim()
        val cCountry = country.trim().lowercase()
        val cYear = year.trim().lowercase()
        val cClassic = classic.trim().lowercase()
        val cCategory = category.trim().lowercase()

        val targetUrl = when {
            q.isNotBlank() ->
                if (p > 1) "https://www.film1k.com/page/$p/?s=${enc(q)}" else "https://www.film1k.com/?s=${enc(q)}"
            cCountry.isNotBlank() && cCountry != "all" ->
                if (p > 1) "https://www.film1k.com/tag/${enc(cCountry)}/page/$p/" else "https://www.film1k.com/tag/${enc(cCountry)}/"
            cYear.isNotBlank() && cYear != "all" ->
                if (p > 1) "https://www.film1k.com/tag/${enc(cYear)}/page/$p/" else "https://www.film1k.com/tag/${enc(cYear)}/"
            cClassic.isNotBlank() && cClassic != "all" ->
                if (p > 1) "https://www.film1k.com/tag/${enc(cClassic)}/page/$p/" else "https://www.film1k.com/tag/${enc(cClassic)}/"
            cCategory.isNotBlank() && cCategory != "all" ->
                if (p > 1) "https://www.film1k.com/category/${enc(cCategory)}/page/$p/" else "https://www.film1k.com/category/${enc(cCategory)}/"
            p > 1 -> "https://www.film1k.com/page/$p/"
            else -> "https://www.film1k.com/"
        }

        val html = HttpClients.getString(
            url = targetUrl,
            headers = mapOf("User-Agent" to CHROME_UA),
        ) ?: return emptyList()

        val doc = Jsoup.parse(html, targetUrl)
        val articles = doc.select("article")
        val items = mutableListOf<Meta>()
        for (art in articles) {
            val a = art.selectFirst("a[href]") ?: continue
            val link = a.absUrl("href").takeIf { it.startsWith("http") } ?: a.attr("href")
            val title = art.selectFirst("a[rel=bookmark]")?.text()?.trim()
                ?: a.attr("title").trim().takeIf { it.isNotBlank() }
                ?: art.selectFirst("h2,h3")?.text()?.trim()
                ?: continue
            val img = art.selectFirst("img")
            val poster = img?.attr("data-src")?.takeIf { it.isNotBlank() }
                ?: img?.attr("src")?.takeIf { it.isNotBlank() }
                ?: ""
            val cleanTitle = title.replace(Regex("\\s+"), " ").trim()
            val id = "cs:film1k:${enc(link)}"
            val meta = Meta(
                id = id,
                name = cleanTitle,
                title = cleanTitle,
                type = "movie",
                poster = poster,
                background = poster,
                description = cleanTitle,
                href = link,
                addonId = "cloudstream-Film1K",
                addonName = "Film1K",
                genres = listOf("Adult", "Film1K", "Erotica"),
            )
            customMetaCache[id] = meta
            items.add(meta)
        }
        return items
    }

    suspend fun scrapeAzNudeCatalog(
        page: Int = 1,
        searchQuery: String = "",
        section: String = "recent",
        letter: String = "",
    ): List<Meta> {
        val p = page.coerceAtLeast(1)
        val q = searchQuery.trim()
        val sec = section.trim().lowercase()
        val cLetter = letter.trim().lowercase()

        val targetUrl = when {
            q.isNotBlank() -> "https://www.aznude.com/search.html?q=${enc(q)}"
            sec == "movies" -> "https://www.aznude.com/browse/movies/updated/$p.html"
            sec == "trending" -> "https://www.aznude.com/browse/movies/trending/$p.html"
            sec == "celebs" || sec == "actresses" || cLetter.isNotBlank() ->
                "https://www.aznude.com/browse/celebs/${cLetter.ifBlank { "updated" }}/$p.html"
            p > 1 -> "https://www.aznude.com/browse/videos/recent/$p.html"
            else -> "https://www.aznude.com/"
        }

        val html = HttpClients.getString(
            url = targetUrl,
            headers = mapOf("User-Agent" to CHROME_UA),
        ) ?: return emptyList()

        val doc = Jsoup.parse(html, targetUrl)
        val items = mutableListOf<Meta>()

        val verticalItems = doc.select(".vertical-list__item")
        if (verticalItems.isNotEmpty()) {
            for (el in verticalItems) {
                val a = el.selectFirst("a[href]") ?: continue
                val link = a.absUrl("href").takeIf { it.startsWith("http") } ?: continue
                val img = el.selectFirst("img")
                val poster = img?.absUrl("src")?.takeIf { it.startsWith("http") }
                    ?: img?.attr("src").orEmpty()
                val title = el.selectFirst(".vertical-list__title")?.text()?.trim()
                    ?: img?.attr("alt")?.trim()
                    ?: "AZNude Movie"
                val id = "cs:aznude:${enc(link)}"
                val meta = Meta(
                    id = id,
                    name = title,
                    title = title,
                    type = "movie",
                    poster = poster,
                    background = poster,
                    description = title,
                    href = link,
                    addonId = "cloudstream-AzNude",
                    addonName = "AzNude",
                    genres = listOf("Adult", "AzNude", "Celebrity"),
                )
                customMetaCache[id] = meta
                items.add(meta)
            }
        }

        if (items.isEmpty()) {
            for (el in doc.select(".media-list-item")) {
                val a = el.selectFirst("a[href]") ?: continue
                val link = a.absUrl("href").takeIf { it.startsWith("http") } ?: continue
                val img = el.selectFirst("img")
                val poster = img?.absUrl("src")?.takeIf { it.startsWith("http") }
                    ?: el.selectFirst("[data-thumb]")?.attr("data-thumb").orEmpty()
                val title = img?.attr("alt")?.trim()?.takeIf { it.isNotBlank() }
                    ?: a.attr("title").trim().takeIf { it.isNotBlank() }
                    ?: continue
                val id = "cs:aznude:${enc(link)}"
                val meta = Meta(
                    id = id,
                    name = title,
                    title = title,
                    type = "movie",
                    poster = poster,
                    background = poster,
                    description = title,
                    href = link,
                    addonId = "cloudstream-AzNude",
                    addonName = "AzNude",
                    genres = listOf("Adult", "AzNude", "Celebrity"),
                )
                customMetaCache[id] = meta
                items.add(meta)
            }
        }
        return items
    }

    suspend fun scrapeXnxxCatalog(page: Int = 1, searchQuery: String = ""): List<Meta> {
        val targetUrl = when {
            searchQuery.isNotBlank() ->
                "https://www.txnhh.com/search/${enc(searchQuery.trim())}/${if (page > 1) page - 1 else ""}"
            page > 1 -> "https://www.txnhh.com/todays-selection/${page - 1}"
            else -> "https://www.txnhh.com/todays-selection"
        }
        val html = HttpClients.getString(targetUrl, headers = mapOf("User-Agent" to CHROME_UA)) ?: return emptyList()
        val blocks = html.split("<div id=\"video_")
        val items = mutableListOf<Meta>()
        for (i in 1 until blocks.size) {
            val b = blocks[i]
            val href = Regex("<a href=\"(/video-[^\"]+)\"").find(b)?.groupValues?.get(1) ?: continue
            val poster = Regex("data-src=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: Regex("src=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: continue
            val title = Regex("<div class=\"thumb-under\">[\\s\\S]*?<a [^>]*title=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: Regex("<div class=\"thumb-under\">[\\s\\S]*?<a [^>]*>([^<]+)</a>").find(b)?.groupValues?.get(1)
                ?: continue
            val fullHref = "https://www.txnhh.com$href"
            val b64 = Base64.encodeToString(fullHref.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val meta = Meta(
                id = "cs:xnxx:$b64",
                name = title.trim(),
                title = title.trim(),
                type = "movie",
                poster = poster,
                background = poster,
                description = title.trim(),
                year = "2026",
                releaseInfo = "HD",
                href = fullHref,
                genres = listOf("Adult", "XNXX"),
            )
            customMetaCache[meta.id] = meta
            items.add(meta)
        }
        return items
    }

    suspend fun scrapeXvideosCatalog(page: Int = 1, searchQuery: String = ""): List<Meta> {
        val targetUrl = when {
            searchQuery.isNotBlank() ->
                "https://www.xvideos.com/?k=${enc(searchQuery.trim())}&p=${if (page > 1) page - 1 else 0}"
            page > 1 -> "https://www.xvideos.com/new/${page - 1}"
            else -> "https://www.xvideos.com/"
        }
        val html = HttpClients.getString(targetUrl, headers = mapOf("User-Agent" to CHROME_UA)) ?: return emptyList()
        val blocks = html.split("<div id=\"video_")
        val items = mutableListOf<Meta>()
        for (i in 1 until blocks.size) {
            val b = blocks[i]
            val href = Regex("href=\"(/video[._0-9a-zA-Z]+/[^\"'\\s<>]+)\"").find(b)?.groupValues?.get(1)
                ?: Regex("href=\"(/prof-video-click/[^\"'\\s<>]+)\"").find(b)?.groupValues?.get(1)
                ?: continue
            val poster = Regex("data-src=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: Regex("src=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: continue
            val title = Regex("<div class=\"thumb-under\">[\\s\\S]*?<a [^>]*title=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: Regex("title=\"([^\"]+)\"").find(b)?.groupValues?.get(1)
                ?: continue
            val fullHref = if (href.startsWith("http")) href else "https://www.xvideos.com$href"
            val b64 = Base64.encodeToString(fullHref.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val meta = Meta(
                id = "cs:xvideos:$b64",
                name = title.trim(),
                title = title.trim(),
                type = "movie",
                poster = poster,
                background = poster,
                description = title.trim(),
                year = "2026",
                releaseInfo = "HD",
                href = fullHref,
                genres = listOf("Adult", "Xvideos"),
            )
            customMetaCache[meta.id] = meta
            items.add(meta)
        }
        return items
    }

    suspend fun scrapeJavCatalog(page: Int = 1, searchQuery: String = ""): List<Meta> {
        val targetUrl = if (searchQuery.isNotBlank()) {
            "https://jav.guru/?s=${enc(searchQuery.trim())}"
        } else {
            "https://jav.guru/page/${page.coerceAtLeast(1)}/"
        }
        val html = HttpClients.getString(
            targetUrl,
            headers = mapOf("User-Agent" to CHROME_UA, "Referer" to "https://jav.guru/"),
        ) ?: return emptyList()
        val blocks = html.split("<div class=\"inside-article\">")
        val items = mutableListOf<Meta>()
        for (i in 1 until blocks.size) {
            val b = blocks[i]
            val href = Regex("href=\"(https://jav\\.guru/\\d+/[^\"]+)\"").find(b)?.groupValues?.get(1) ?: continue
            val img = Regex("<img[^>]+src=\"([^\"]+)\"[^>]*alt=\"([^\"]+)\"").find(b) ?: continue
            val poster = img.groupValues[1]
            val title = img.groupValues[2].trim()
            val b64 = Base64.encodeToString(href.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val meta = Meta(
                id = "cs:jav:$b64",
                name = title,
                title = title,
                type = "movie",
                poster = poster,
                background = poster,
                description = title,
                year = "2026",
                releaseInfo = "JAV HD",
                href = href,
                genres = listOf("JAV", "Adult"),
            )
            customMetaCache[meta.id] = meta
            items.add(meta)
        }
        return items
    }

    suspend fun scrapeEpornerCatalog(query: String = "popular", page: Int = 1): List<Meta> {
        val cleanQuery = query.replace(Regex("provider|addon|cs_|cloudstream-", RegexOption.IGNORE_CASE), "")
            .trim().ifBlank { "popular" }
        val url = "https://www.eporner.com/api/v2/video/search/?query=${enc(cleanQuery)}&page=${page.coerceAtLeast(1)}&per_page=24&thumbsize=big&format=json"
        val body = HttpClients.getString(url, headers = mapOf("Accept" to "application/json")) ?: return emptyList()
        val root = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull() ?: return emptyList()
        val videos = root.getAsJsonArray("videos") ?: return emptyList()
        val items = mutableListOf<Meta>()
        for (el in videos) {
            if (!el.isJsonObject) continue
            val v = el.asJsonObject
            val title = v.get("title")?.takeIf { !it.isJsonNull }?.asString ?: continue
            val thumb = v.getAsJsonObject("default_thumb")?.get("src")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val embed = v.get("embed")?.takeIf { !it.isJsonNull }?.asString
                ?: v.get("url")?.takeIf { !it.isJsonNull }?.asString
                ?: ""
            if (embed.isBlank()) continue
            val b64 = Base64.encodeToString(embed.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val views = v.get("views")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
            val meta = Meta(
                id = "cs:eporner:$b64",
                name = title,
                title = title,
                type = "movie",
                poster = thumb,
                background = thumb,
                description = title,
                year = "2026",
                releaseInfo = if (views > 0) "${views / 1000}k views" else "HD",
                embed = embed,
                href = v.get("url")?.takeIf { !it.isJsonNull }?.asString,
                genres = listOf("Adult", "CloudStream"),
            )
            customMetaCache[meta.id] = meta
            items.add(meta)
        }
        return items
    }

    suspend fun getCustomMeta(id: String): Meta {
        customMetaCache[id]?.let { return it }
        val url = resolveUrlFromCustomId(id)
        val slugTitle = url?.trimEnd('/')?.substringAfterLast('/')
            ?.replace(Regex("[-_]"), " ")
            ?.replace(Regex("\\.html?$", RegexOption.IGNORE_CASE), "")
            ?.replaceFirstChar { it.uppercase() }
            ?.takeIf { it.isNotBlank() }
            ?: "Video"

        val fallback = Meta(
            id = id,
            name = slugTitle,
            title = slugTitle,
            type = "movie",
            description = slugTitle,
            year = "2026",
            releaseInfo = "HD",
            href = url,
            genres = listOf("Adult", "CloudStream"),
        )
        customMetaCache[id] = fallback
        return fallback
    }

    suspend fun getCustomStreams(id: String): List<Stream> {
        val cached = customMetaCache[id]
        val streams = mutableListOf<Stream>()

        when {
            id.startsWith("cs:xnxx:") || id.startsWith("cs:xvideos:") -> {
                val isXnxx = id.startsWith("cs:xnxx:")
                val tag = if (isXnxx) "XNXX" else "Xvideos"
                val pageUrl = resolveUrlFromCustomId(id) ?: return emptyList()
                val html = HttpClients.getString(
                    pageUrl,
                    headers = mapOf(
                        "User-Agent" to CHROME_UA,
                        "Referer" to if (isXnxx) "https://www.xnxx.com/" else "https://www.xvideos.com/",
                    ),
                ) ?: return emptyList()

                Regex("setVideoHLS\\s*\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)?.let { hls ->
                    streams.add(
                        Stream(
                            url = hls,
                            rawUrl = hls,
                            name = "[$tag] Direct HLS ⚡",
                            title = "${cached?.displayTitle ?: tag} • Fast Direct HLS",
                            quality = "HD",
                            addonId = "cloudstream-${tag.lowercase()}",
                            addonName = "[CloudStream] $tag",
                            serverName = tag,
                        )
                    )
                }
                Regex("setVideoUrlHigh\\s*\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)?.let { high ->
                    streams.add(
                        Stream(
                            url = high,
                            rawUrl = high,
                            name = "[$tag] 720p HD MP4",
                            title = "${cached?.displayTitle ?: tag} • 720p MP4",
                            quality = "720P",
                            addonId = "cloudstream-${tag.lowercase()}",
                            addonName = "[CloudStream] $tag",
                            serverName = tag,
                        )
                    )
                }
                Regex("setVideoUrlLow\\s*\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)?.let { low ->
                    streams.add(
                        Stream(
                            url = low,
                            rawUrl = low,
                            name = "[$tag] 360p SD MP4",
                            title = "${cached?.displayTitle ?: tag} • 360p SD MP4",
                            quality = "360P",
                            addonId = "cloudstream-${tag.lowercase()}",
                            addonName = "[CloudStream] $tag",
                            serverName = tag,
                        )
                    )
                }
            }

            id.startsWith("cs:film1k:") -> {
                val pageUrl = resolveUrlFromCustomId(id) ?: return emptyList()
                val html = HttpClients.getString(
                    pageUrl,
                    headers = mapOf("User-Agent" to CHROME_UA, "Referer" to "https://www.film1k.com/"),
                ) ?: return emptyList()
                val iframeUrl = Regex("<iframe[^>]*data-litespeed-src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
                    ?: Regex("<iframe[^>]*src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
                if (!iframeUrl.isNullOrBlank()) {
                    streams.add(
                        Stream(
                            url = iframeUrl,
                            rawUrl = iframeUrl,
                            name = "[Film1K] Full HD ⚡ Embed",
                            title = "${cached?.displayTitle ?: "Film1K"} • Embed Stream",
                            quality = "1080P",
                            addonId = "cloudstream-Film1K",
                            addonName = "[CloudStream] Film1K",
                            serverName = "Film1K",
                        )
                    )
                    val code = Regex("/e/([a-zA-Z0-9]+)").find(iframeUrl)?.groupValues?.get(1)
                    if (!code.isNullOrBlank()) {
                        val detBody = HttpClients.getString(
                            "https://film1k.xyz/api/videos/$code/embed/details",
                            headers = mapOf("User-Agent" to CHROME_UA, "Referer" to iframeUrl),
                        )
                        val frame = detBody?.let {
                            runCatching { JsonParser.parseString(it).asJsonObject.get("embed_frame_url")?.asString }.getOrNull()
                        }
                        if (!frame.isNullOrBlank()) {
                            streams.add(
                                Stream(
                                    url = frame,
                                    rawUrl = frame,
                                    name = "[Film1K] Mirror ⚡ Embed",
                                    title = "${cached?.displayTitle ?: "Film1K"} • Mirror",
                                    quality = "1080P",
                                    addonId = "cloudstream-Film1K",
                                    addonName = "[CloudStream] Film1K Mirror",
                                    serverName = "Film1K Mirror",
                                )
                            )
                        }
                    }
                }
            }

            id.startsWith("cs:aznude:") -> {
                val pageUrl = resolveUrlFromCustomId(id) ?: return emptyList()
                val html = HttpClients.getString(
                    pageUrl,
                    headers = mapOf("User-Agent" to CHROME_UA, "Referer" to "https://www.aznude.com/"),
                ) ?: return emptyList()
                Regex("https?://[^\"'\\s<>]+\\.m3u8", RegexOption.IGNORE_CASE).find(html)?.value?.let { m3u8 ->
                    streams.add(
                        Stream(
                            url = m3u8,
                            rawUrl = m3u8,
                            name = "[AzNude] Direct HLS ⚡",
                            title = "${cached?.displayTitle ?: "AzNude"} • Direct HLS",
                            quality = "HD",
                            addonId = "cloudstream-AzNude",
                            addonName = "[CloudStream] AzNude",
                            serverName = "AzNude",
                            behaviorHints = BehaviorHints(proxyHeaders = ProxyHeaders(mapOf("Referer" to "https://www.aznude.com/"))),
                        )
                    )
                }
                val mp4s = Regex("https?://[^\"'\\s<>]+\\.mp4", RegexOption.IGNORE_CASE).findAll(html).map { it.value }.toList()
                val hdMp4 = mp4s.firstOrNull { it.contains("_hd.mp4", true) } ?: mp4s.firstOrNull()
                if (!hdMp4.isNullOrBlank()) {
                    streams.add(
                        Stream(
                            url = hdMp4,
                            rawUrl = hdMp4,
                            name = "[AzNude] 1080p HD MP4",
                            title = "${cached?.displayTitle ?: "AzNude"} • MP4 HD",
                            quality = "1080P",
                            addonId = "cloudstream-AzNude",
                            addonName = "[CloudStream] AzNude",
                            serverName = "AzNude",
                            behaviorHints = BehaviorHints(proxyHeaders = ProxyHeaders(mapOf("Referer" to "https://www.aznude.com/"))),
                        )
                    )
                }
            }

            id.startsWith("cs:jav:") -> {
                val pageUrl = resolveUrlFromCustomId(id) ?: return emptyList()
                val html = HttpClients.getString(
                    pageUrl,
                    headers = mapOf("User-Agent" to CHROME_UA, "Referer" to "https://jav.guru/"),
                ) ?: return emptyList()
                val jsonMatch = Regex("var\\s+[a-zA-Z0-9_]+\\s*=\\s*(\\{\"btn_class\":[\\s\\S]*?\\});").find(html)?.groupValues?.get(1)
                val b64 = jsonMatch?.let {
                    runCatching { JsonParser.parseString(it).asJsonObject.get("iframe_url")?.asString }.getOrNull()
                }
                if (!b64.isNullOrBlank()) {
                    val embedUrl = String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)
                    streams.add(
                        Stream(
                            url = embedUrl,
                            rawUrl = embedUrl,
                            name = "[JAV] Full HD ⚡ Embed",
                            title = "${cached?.displayTitle ?: "JAV"} • Direct Embed",
                            quality = "1080P",
                            addonId = "cloudstream-JAVPoint",
                            addonName = "[CloudStream] JAV",
                            serverName = "JAV",
                        )
                    )
                }
            }

            id.startsWith("cs:eporner:") -> {
                val embedUrl = cached?.embed ?: cached?.href ?: resolveUrlFromCustomId(id)
                val vidId = embedUrl?.let {
                    Regex("(?:embed/|video-|hd-porn/)([a-zA-Z0-9]+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)
                }
                if (!vidId.isNullOrBlank()) {
                    val html = HttpClients.getString(
                        "https://www.eporner.com/video-$vidId/",
                        headers = mapOf("User-Agent" to CHROME_UA),
                    )
                    if (!html.isNullOrBlank()) {
                        val doc = Jsoup.parse(html)
                        doc.select("a[href*=/dload/]").forEach { el ->
                            val href = el.attr("href")
                            val text = el.text().trim()
                            val quality = Regex("(\\d{3,4}p)", RegexOption.IGNORE_CASE).find(text)?.value?.uppercase() ?: "720P"
                            val size = Regex("([\\d.]+\\s*MB)", RegexOption.IGNORE_CASE).find(text)?.value
                            val directUrl = if (href.startsWith("http")) href else "https://www.eporner.com$href"
                            streams.add(
                                Stream(
                                    url = directUrl,
                                    rawUrl = directUrl,
                                    name = "[Eporner] $quality MP4 Direct",
                                    title = "${cached?.displayTitle ?: "Eporner"} • $quality ${size.orEmpty()}".trim(),
                                    quality = quality,
                                    size = size,
                                    addonId = "cloudstream-cxxx-eporner",
                                    addonName = "[CloudStream] Eporner",
                                    serverName = "Eporner",
                                    behaviorHints = BehaviorHints(proxyHeaders = ProxyHeaders(mapOf("User-Agent" to CHROME_UA))),
                                )
                            )
                        }
                    }
                }
                if (!embedUrl.isNullOrBlank()) {
                    streams.add(
                        Stream(
                            url = embedUrl,
                            rawUrl = embedUrl,
                            name = "[CXXX] Web Embed ⚡",
                            title = "${cached?.displayTitle ?: "Adult Video"} • Web Embed",
                            quality = "HD",
                            addonId = "cloudstream-CXXX",
                            addonName = "[CloudStream] CXXX",
                            serverName = "CXXX",
                        )
                    )
                }
            }
        }
        return streams
    }

    private fun resolveUrlFromCustomId(id: String): String? {
        customMetaCache[id]?.href?.let { return it }
        val raw = id.replace(Regex("^cs:[^:]+:"), "")
        runCatching {
            val urlDec = URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
            if (urlDec.startsWith("http", true)) return urlDec
        }
        runCatching {
            val dec = String(Base64.decode(raw, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), StandardCharsets.UTF_8)
            if (dec.startsWith("http", true)) return dec
        }
        return null
    }

    private fun enc(v: String): String = URLEncoder.encode(v, StandardCharsets.UTF_8.name())
}

package com.sakib.mymoviehouse.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.sakib.mymoviehouse.data.model.CastMember
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.Season
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Direct on-device TMDB v3 client using OkHttp + Gson (no Node.js proxy needed).
 */
class TmdbClient(
    private val apiKey: String = DEFAULT_TMDB_API_KEY,
) {

    private data class TmdbCatalogDef(
        val id: String,
        val type: String,
        val name: String,
        val path: String,
    )

    private val metaCache = ConcurrentHashMap<String, Meta>()

    private val catalogDefs = listOf(
        TmdbCatalogDef("tmdb_trending_movies", "movie", "Trending Movies", "/trending/movie/week"),
        TmdbCatalogDef("tmdb_popular_movies", "movie", "Popular Movies", "/movie/popular"),
        TmdbCatalogDef("tmdb_toprated_movies", "movie", "Top Rated Movies", "/movie/top_rated"),
        TmdbCatalogDef("tmdb_trending_series", "series", "Trending Series", "/trending/tv/week"),
        TmdbCatalogDef("tmdb_popular_series", "series", "Popular Series", "/tv/popular"),
        TmdbCatalogDef("tmdb_action_movies", "movie", "Action & Adventure", "/discover/movie?with_genres=28,12&sort_by=popularity.desc"),
        TmdbCatalogDef("tmdb_scifi_movies", "movie", "Sci-Fi & Fantasy", "/discover/movie?with_genres=878,14&sort_by=popularity.desc"),
        TmdbCatalogDef("tmdb_hindi_cinema", "movie", "Bollywood & Hindi Cinema", "/discover/movie?with_original_language=hi&sort_by=popularity.desc"),
        TmdbCatalogDef("tmdb_kdrama_series", "series", "K-Drama & Korean Series", "/discover/tv?with_original_language=ko&sort_by=popularity.desc"),
        TmdbCatalogDef("tmdb_anime_series", "series", "Anime Series", "/discover/tv?with_genres=16&with_original_language=ja&sort_by=popularity.desc"),
    )

    suspend fun fetchHomeCatalogs(): List<Catalog> = coroutineScope {
        catalogDefs.map { def ->
            async {
                try {
                    val sep = if (def.path.contains("?")) "&" else "?"
                    val url = "$TMDB_BASE${def.path}${sep}api_key=$apiKey&page=1"
                    val json = HttpClients.getJson<JsonObject>(url) ?: return@async null
                    val results = json.getAsJsonArray("results") ?: JsonArray()
                    val isTv = def.type == "series" || def.path.contains("/tv")
                    val items = results.mapNotNull { el ->
                        val obj = el.asJsonObject
                        val posterPath = obj.str("poster_path")
                        val backdropPath = obj.str("backdrop_path")
                        if (posterPath == null && backdropPath == null) return@mapNotNull null
                        val tmdbId = obj.int("id") ?: return@mapNotNull null
                        val release = obj.str("release_date") ?: obj.str("first_air_date") ?: ""
                        val vote = obj.double("vote_average")
                        Meta(
                            id = "tmdb:$tmdbId",
                            tmdbId = tmdbId,
                            type = if (isTv) "series" else "movie",
                            name = obj.str("title") ?: obj.str("name") ?: "Untitled",
                            poster = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
                                ?: backdropPath?.let { "https://image.tmdb.org/t/p/w500$it" },
                            background = backdropPath?.let { "https://image.tmdb.org/t/p/original$it" }
                                ?: posterPath?.let { "https://image.tmdb.org/t/p/original$it" },
                            description = obj.str("overview"),
                            year = release.take(4),
                            releaseInfo = release.take(4),
                            imdbRating = vote?.takeIf { it > 0.0 }?.let { String.format("%.1f", it) },
                        )
                    }
                    if (items.isEmpty()) null
                    else Catalog(
                        addonId = "tmdb-native",
                        addonName = "TMDB",
                        id = def.id,
                        type = def.type,
                        name = def.name,
                        items = items,
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    suspend fun fetchMeta(type: String, rawId: String): Meta? {
        val cacheKey = "$type:$rawId"
        metaCache[cacheKey]?.let { return it }

        val numericId = resolveNumericTmdbId(type, rawId) ?: return null
        val isTv = type == "series" || type == "tv"
        val endpoint = if (isTv) "tv" else "movie"
        val url = "$TMDB_BASE/$endpoint/$numericId?api_key=$apiKey&append_to_response=credits,external_ids"

        val data = HttpClients.getJson<JsonObject>(url) ?: return null
        val imdbId = data.getAsJsonObject("external_ids")?.str("imdb_id")

        val cast = data.getAsJsonObject("credits")?.getAsJsonArray("cast")
            ?.take(15)
            ?.mapNotNull { el ->
                val c = el.asJsonObject
                val name = c.str("name") ?: return@mapNotNull null
                CastMember(
                    name = name,
                    character = c.str("character"),
                    photo = c.str("profile_path")?.let { "https://image.tmdb.org/t/p/w185$it" },
                )
            }.orEmpty()

        val directors = data.getAsJsonObject("credits")?.getAsJsonArray("crew")
            ?.mapNotNull { el ->
                val c = el.asJsonObject
                if (c.str("job") == "Director") c.str("name") else null
            }.orEmpty()

        val genres = data.getAsJsonArray("genres")
            ?.mapNotNull { it.asJsonObject.str("name") }
            .orEmpty()

        val seasons = data.getAsJsonArray("seasons")
            ?.mapNotNull { el ->
                val s = el.asJsonObject
                val sNum = s.int("season_number") ?: return@mapNotNull null
                val epCount = s.int("episode_count") ?: 0
                if (sNum == 0 && epCount == 0) return@mapNotNull null
                Season(
                    seasonNumber = sNum,
                    name = s.str("name") ?: "Season $sNum",
                    episodeCount = epCount,
                    poster = s.str("poster_path")?.let { "https://image.tmdb.org/t/p/w300$it" },
                    airDate = s.str("air_date")?.take(4),
                )
            }.orEmpty()

        val release = data.str("release_date") ?: data.str("first_air_date") ?: ""
        val runtimeMins = data.int("runtime")
            ?: data.getAsJsonArray("episode_run_time")?.firstOrNull()?.asInt
        val vote = data.double("vote_average")

        val meta = Meta(
            id = imdbId ?: "tmdb:$numericId",
            tmdbId = numericId,
            imdbId = imdbId,
            type = if (isTv) "series" else "movie",
            name = data.str("title") ?: data.str("name"),
            poster = data.str("poster_path")?.let { "https://image.tmdb.org/t/p/w500$it" },
            background = data.str("backdrop_path")?.let { "https://image.tmdb.org/t/p/original$it" },
            description = data.str("overview"),
            year = release.take(4),
            releaseInfo = release.take(4),
            runtime = runtimeMins?.let { "$it min" },
            imdbRating = vote?.takeIf { it > 0.0 }?.let { String.format("%.1f", it) },
            genres = genres,
            cast = cast,
            director = directors,
            seasons = seasons,
        )
        metaCache[cacheKey] = meta
        return meta
    }

    suspend fun fetchSeasonEpisodes(type: String, rawId: String, seasonNumber: Int): List<Episode> {
        val numericId = resolveNumericTmdbId(type, rawId) ?: return emptyList()
        val url = "$TMDB_BASE/tv/$numericId/season/$seasonNumber?api_key=$apiKey"
        val data = HttpClients.getJson<JsonObject>(url) ?: return emptyList()
        val eps = data.getAsJsonArray("episodes") ?: return emptyList()
        val baseImdb = rawId.takeIf { it.startsWith("tt") } ?: metaCache["series:$rawId"]?.imdbId ?: rawId

        return eps.mapNotNull { el ->
            val e = el.asJsonObject
            val epNum = e.int("episode_number") ?: return@mapNotNull null
            val sNum = e.int("season_number") ?: seasonNumber
            Episode(
                id = "$baseImdb:$sNum:$epNum",
                episodeNumber = epNum,
                seasonNumber = sNum,
                name = e.str("name") ?: "Episode $epNum",
                overview = e.str("overview") ?: "",
                stillPath = e.str("still_path")?.let { "https://image.tmdb.org/t/p/w500$it" },
                airDate = e.str("air_date") ?: "",
            )
        }
    }

    suspend fun search(query: String): List<Meta> {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        val url = "$TMDB_BASE/search/multi?api_key=$apiKey&query=$encoded"
        val data = HttpClients.getJson<JsonObject>(url) ?: return emptyList()
        val results = data.getAsJsonArray("results") ?: return emptyList()

        return results.mapNotNull { el ->
            val obj = el.asJsonObject
            val mediaType = obj.str("media_type")
            if (mediaType != "movie" && mediaType != "tv") return@mapNotNull null
            val posterPath = obj.str("poster_path")
            val backdropPath = obj.str("backdrop_path")
            if (posterPath == null && backdropPath == null) return@mapNotNull null
            val id = obj.int("id") ?: return@mapNotNull null
            val release = obj.str("release_date") ?: obj.str("first_air_date") ?: ""
            val vote = obj.double("vote_average")
            Meta(
                id = "tmdb:$id",
                tmdbId = id,
                type = if (mediaType == "tv") "series" else "movie",
                name = obj.str("title") ?: obj.str("name"),
                poster = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
                    ?: backdropPath?.let { "https://image.tmdb.org/t/p/w500$it" },
                background = backdropPath?.let { "https://image.tmdb.org/t/p/original$it" },
                description = obj.str("overview"),
                year = release.take(4),
                releaseInfo = release.take(4),
                imdbRating = vote?.takeIf { it > 0.0 }?.let { String.format("%.1f", it) },
            )
        }
    }

    private suspend fun resolveNumericTmdbId(type: String, rawId: String): Int? {
        val clean = rawId.removePrefix("tmdb:").substringBefore(":")
        clean.toIntOrNull()?.let { return it }

        if (clean.startsWith("tt")) {
            val url = "$TMDB_BASE/find/$clean?api_key=$apiKey&external_source=imdb_id"
            val data = HttpClients.getJson<JsonObject>(url) ?: return null
            val key = if (type == "series" || type == "tv") "tv_results" else "movie_results"
            val primary = data.getAsJsonArray(key)?.firstOrNull()?.asJsonObject?.int("id")
            if (primary != null) return primary
            val fallbackKey = if (key == "tv_results") "movie_results" else "tv_results"
            return data.getAsJsonArray(fallbackKey)?.firstOrNull()?.asJsonObject?.int("id")
        }
        return null
    }

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

    private fun JsonObject.int(key: String): Int? =
        get(key)?.takeIf { !it.isJsonNull }?.asInt

    private fun JsonObject.double(key: String): Double? =
        get(key)?.takeIf { !it.isJsonNull }?.asDouble

    companion object {
        private const val TMDB_BASE = "https://api.themoviedb.org/3"
        const val DEFAULT_TMDB_API_KEY = "cc193f87c2fc2ca5dd68011aa92830aa"
    }
}

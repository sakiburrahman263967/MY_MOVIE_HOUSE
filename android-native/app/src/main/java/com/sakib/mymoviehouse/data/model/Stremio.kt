package com.sakib.mymoviehouse.data.model

import com.google.gson.annotations.SerializedName

/** GET /api/home single response. */
data class HomeResponse(
    val catalogs: List<Catalog> = emptyList(),
    val rows: List<Catalog> = emptyList(),
)

data class Catalog(
    @SerializedName("addonId") val addonId: String? = null,
    @SerializedName("addonName") val addonName: String? = null,
    val baseUrl: String? = null,
    val id: String = "",
    val type: String = "movie",
    val name: String = "",
    val items: List<Meta> = emptyList(),
    val extraRequired: List<String> = emptyList(),
)

/** Stremio / TMDB meta item (movie or series). */
data class Meta(
    val id: String = "",
    val tmdbId: Int? = null,
    val type: String = "movie",
    val name: String? = null,
    val title: String? = null,
    val poster: String? = null,
    val background: String? = null,
    val description: String? = null,
    val year: String? = null,
    val releaseInfo: String? = null,
    val runtime: String? = null,
    @SerializedName("imdbRating") val imdbRating: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val director: List<String> = emptyList(),
    val videos: List<Video> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val totalSeasons: Int? = null,
    val totalEpisodes: Int? = null,
) {
    val displayTitle: String get() = name?.takeIf { it.isNotBlank() } ?: title?.takeIf { it.isNotBlank() } ?: "Untitled"
    val displayYear: String get() = year?.takeIf { it.isNotBlank() } ?: releaseInfo?.takeIf { it.isNotBlank() } ?: ""
}

data class CastMember(
    val name: String = "",
    val character: String? = null,
    val photo: String? = null,
)

data class Video(
    val id: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val number: Int? = null,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    val thumbnail: String? = null,
    val released: String? = null,
)

data class Season(
    val seasonNumber: Int = 1,
    val name: String? = null,
    val episodeCount: Int = 0,
    val poster: String? = null,
    val airDate: String? = null,
)

data class Episode(
    val id: String = "",
    val episodeNumber: Int = 1,
    val seasonNumber: Int = 1,
    val name: String = "",
    val overview: String = "",
    val stillPath: String? = null,
    val airDate: String = "",
    val runtime: Int? = null,
)

data class SeasonEpisodesResponse(
    val episodes: List<Episode> = emptyList(),
)

/** Stremio / Custom FTP / Emby merged stream returned by backend /api/streams. */
data class Stream(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    val rawUrl: String? = null,
    @SerializedName("externalUrl") val externalUrl: String? = null,
    val infoHash: String? = null,
    val quality: String? = null,
    val size: String? = null,
    val sound: String? = null,
    val language: String? = null,
    val serverName: String? = null,
    val codec: String? = null,
    @SerializedName("addonName") val addonName: String? = null,
    @SerializedName("addonId") val addonId: String? = null,
    val behaviorHints: BehaviorHints? = null,
)

data class BehaviorHints(
    val notWebReady: Boolean? = null,
    val filename: String? = null,
    val audioCodec: String? = null,
    val audio: String? = null,
    val audioCodecName: String? = null,
    val proxyHeaders: ProxyHeaders? = null,
)

data class ProxyHeaders(val request: Map<String, String>? = null)

data class StreamsResponse(val streams: List<Stream> = emptyList())

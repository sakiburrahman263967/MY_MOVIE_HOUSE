package com.sakib.mymoviehouse.data.repository

import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.HomeResponse
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.data.remote.StremioApi

class HomeRepository(private val api: StremioApi = StremioApi.create()) {

    /** Fetch home catalogs + items from GET /api/home. */
    suspend fun fetchHome(): HomeResponse = api.getHome()

    /** Extract non-empty catalog rows for Netflix/VisionOS horizontal rows. */
    suspend fun fetchCatalogRows(): List<Catalog> {
        val home = api.getHome()
        val rows = home.rows.filter { it.items.isNotEmpty() }
        return if (rows.isNotEmpty()) rows else home.catalogs.filter { it.items.isNotEmpty() }
    }

    /** Flatten catalog rows into a deduplicated list. */
    suspend fun fetchMovies(): List<Meta> {
        return fetchCatalogRows()
            .flatMap { it.items }
            .distinctBy { it.id.ifBlank { it.displayTitle } }
    }

    /** Fetch full metadata for a movie or series from GET /api/meta/{type}/{id}. */
    suspend fun fetchMeta(type: String, id: String): Meta = api.getMeta(type, id)

    /** Fetch TV episodes for a season from GET /api/meta/series/{id}/season/{seasonNumber}. */
    suspend fun fetchSeasonEpisodes(id: String, seasonNumber: Int): List<Episode> =
        api.getSeasonEpisodes(id, seasonNumber).episodes

    /** Fetch all merged streams (Stremio + Custom FTP + Emby) from GET /api/streams/{type}/{id}. */
    suspend fun fetchStreams(type: String, id: String): List<Stream> =
        api.getStreams(type, id).streams.filter {
            !it.url.isNullOrBlank() || !it.rawUrl.isNullOrBlank() || !it.externalUrl.isNullOrBlank()
        }

    /** Backend search across addons & providers. */
    suspend fun search(query: String): List<Meta> = api.search(query)
}

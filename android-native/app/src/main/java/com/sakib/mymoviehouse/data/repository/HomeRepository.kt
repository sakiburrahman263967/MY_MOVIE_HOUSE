package com.sakib.mymoviehouse.data.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sakib.mymoviehouse.data.model.AddAddonRequest
import com.sakib.mymoviehouse.data.model.AddCloudStreamRepoRequest
import com.sakib.mymoviehouse.data.model.AddIptvPlaylistRequest
import com.sakib.mymoviehouse.data.model.AddonHealthItem
import com.sakib.mymoviehouse.data.model.AddonInfo
import com.sakib.mymoviehouse.data.model.AppConfig
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.CloudStreamActionResponse
import com.sakib.mymoviehouse.data.model.CloudStreamReposResponse
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.HealthResponse
import com.sakib.mymoviehouse.data.model.HomeResponse
import com.sakib.mymoviehouse.data.model.IptvChannelsResponse
import com.sakib.mymoviehouse.data.model.IptvPlaylist
import com.sakib.mymoviehouse.data.model.IptvRefreshResponse
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PersonCreditsResponse
import com.sakib.mymoviehouse.data.model.SaveConfigRequest
import com.sakib.mymoviehouse.data.model.SaveConfigResponse
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.data.remote.StremioApi
import com.sakib.mymoviehouse.data.remote.StremioApiProvider

class HomeRepository {

    private val gson = Gson()
    private val api: StremioApi
        get() = StremioApiProvider.get()

    // ─── Health & Config ───
    suspend fun checkHealth(): HealthResponse = api.getHealth()

    suspend fun fetchConfig(): AppConfig = api.getConfig()

    suspend fun saveConfig(
        tmdbApiKey: String? = null,
        homeCatalogSections: List<String>? = null,
    ): SaveConfigResponse = api.saveConfig(SaveConfigRequest(tmdbApiKey, homeCatalogSections))

    suspend fun validateTmdbKey(key: String): Boolean = api.validateTmdbKey(key).valid

    // ─── Home, Catalogs & Platforms ───
    suspend fun fetchHome(): HomeResponse = api.getHome()

    suspend fun fetchCatalogRows(): List<Catalog> {
        val home = api.getHome()
        val rows = home.rows.filter { it.items.isNotEmpty() }
        return if (rows.isNotEmpty()) rows else home.catalogs.filter { it.items.isNotEmpty() }
    }

    suspend fun fetchAllCatalogDefinitions(): List<Catalog> = api.getCatalogs()

    suspend fun fetchCatalogItems(
        addonId: String,
        type: String,
        catalogId: String,
        extra: Map<String, String> = emptyMap(),
    ): List<Meta> = api.getCatalog(addonId, type, catalogId, extra)

    suspend fun fetchPlatformContent(
        platformName: String,
        category: String? = null,
        platformId: String? = null,
    ): List<Meta> = api.getPlatformContent(platform = platformName, category = category, id = platformId)

    // ─── Search, Meta, Episodes, Credits, Similar ───
    suspend fun search(query: String): List<Meta> = api.search(query)

    suspend fun fetchMeta(type: String, id: String): Meta = api.getMeta(type, id)

    suspend fun fetchSimilar(type: String, id: String): List<Meta> =
        api.getSimilar(type, id).results

    suspend fun fetchPersonCredits(nameOrId: String): PersonCreditsResponse =
        api.getPersonCredits(nameOrId)

    suspend fun fetchSeasonEpisodes(id: String, seasonNumber: Int): List<Episode> =
        api.getSeasonEpisodes(id, seasonNumber).episodes

    /**
     * Fetches merged streams from GET /api/streams/{type}/{id}.
     * Handles both JSON array `[...]` (returned by server.js) and `{ "streams": [...] }`.
     */
    suspend fun fetchStreams(type: String, id: String): List<Stream> {
        val rawElement = api.getStreamsRaw(type, id)
        val listType = object : TypeToken<List<Stream>>() {}.type
        val parsed: List<Stream> = when {
            rawElement.isJsonArray -> gson.fromJson(rawElement, listType) ?: emptyList()
            rawElement.isJsonObject && rawElement.asJsonObject.has("streams") ->
                gson.fromJson(rawElement.asJsonObject.get("streams"), listType) ?: emptyList()
            else -> emptyList()
        }
        return parsed.filter {
            (!it.url.isNullOrBlank() || !it.rawUrl.isNullOrBlank() || !it.externalUrl.isNullOrBlank()) &&
                it.isTorrent != true &&
                it.infoHash.isNullOrBlank()
        }
    }

    // ─── Addons ───
    suspend fun fetchAddons(): List<AddonInfo> = api.getAddons()

    suspend fun fetchAddonsHealth(): List<AddonHealthItem> = api.getAddonsHealth().health

    suspend fun refreshAddons(): List<AddonInfo> = api.refreshAddons()

    suspend fun addAddon(url: String, name: String? = null): AddonInfo =
        api.addAddon(AddAddonRequest(url = url, name = name?.takeIf { it.isNotBlank() }))

    suspend fun removeAddon(id: String): Boolean = api.removeAddon(id).success

    suspend fun toggleAddon(id: String): AddonInfo = api.toggleAddon(id)

    // ─── CloudStream & BDIX ───
    suspend fun fetchCloudStreamRepos(): CloudStreamReposResponse = api.getCloudStreamRepos()

    suspend fun toggleCloudStreamMaster(): CloudStreamActionResponse = api.toggleCloudStreamMaster()

    suspend fun addCloudStreamRepo(url: String): CloudStreamActionResponse =
        api.addCloudStreamRepo(AddCloudStreamRepoRequest(url))

    suspend fun removeCloudStreamRepo(id: String): CloudStreamActionResponse =
        api.removeCloudStreamRepo(id)

    suspend fun toggleCloudStreamRepo(id: String): CloudStreamActionResponse =
        api.toggleCloudStreamRepo(id)

    suspend fun toggleCloudStreamPlugin(repoId: String, pluginId: String): CloudStreamActionResponse =
        api.toggleCloudStreamPlugin(repoId, pluginId)

    suspend fun enableAllCloudStreamPlugins(repoId: String): CloudStreamActionResponse =
        api.enableAllCloudStreamPlugins(repoId)

    suspend fun disableAllCloudStreamPlugins(repoId: String): CloudStreamActionResponse =
        api.disableAllCloudStreamPlugins(repoId)

    // ─── IPTV & Live TV ───
    suspend fun fetchIptvPlaylists(): List<IptvPlaylist> = api.getIptvPlaylists().playlists

    suspend fun addIptvPlaylist(request: AddIptvPlaylistRequest): List<IptvPlaylist> =
        api.addIptvPlaylist(request).playlists

    suspend fun removeIptvPlaylist(id: String): List<IptvPlaylist> =
        api.removeIptvPlaylist(id).playlists

    suspend fun toggleIptvPlaylist(id: String): List<IptvPlaylist> =
        api.toggleIptvPlaylist(id).playlists

    suspend fun refreshIptvChannels(): IptvRefreshResponse = api.refreshIptvChannels()

    suspend fun fetchIptvChannels(
        category: String = "",
        search: String = "",
    ): IptvChannelsResponse = api.getIptvChannels(category = category, search = search)

    suspend fun fetchIptvCategories(): List<String> = api.getIptvCategories().categories

    suspend fun fetchIptvStream(channelId: String): Stream = api.getIptvStream(channelId)
}

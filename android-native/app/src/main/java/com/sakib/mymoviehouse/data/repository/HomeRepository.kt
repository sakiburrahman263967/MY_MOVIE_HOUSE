package com.sakib.mymoviehouse.data.repository

import com.sakib.mymoviehouse.data.local.LocalSourcesStore
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.AddIptvPlaylistRequest
import com.sakib.mymoviehouse.data.model.AddonConfig
import com.sakib.mymoviehouse.data.model.AddonHealthItem
import com.sakib.mymoviehouse.data.model.AddonInfo
import com.sakib.mymoviehouse.data.model.AppConfig
import com.sakib.mymoviehouse.data.model.BehaviorHints
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.CloudStreamActionResponse
import com.sakib.mymoviehouse.data.model.CloudStreamReposResponse
import com.sakib.mymoviehouse.data.model.EmbyServerConfig
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.HomeResponse
import com.sakib.mymoviehouse.data.model.IptvChannelsResponse
import com.sakib.mymoviehouse.data.model.IptvPlaylist
import com.sakib.mymoviehouse.data.model.IptvRefreshResponse
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PersonCreditsResponse
import com.sakib.mymoviehouse.data.model.ProxyHeaders
import com.sakib.mymoviehouse.data.model.SaveConfigResponse
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.data.model.CloudStreamPlugin
import com.sakib.mymoviehouse.data.remote.CloudStreamClient
import com.sakib.mymoviehouse.data.remote.CloudstreamPluginLoader
import com.sakib.mymoviehouse.data.remote.EmbyAndBdixClient
import com.sakib.mymoviehouse.data.remote.FtpDirectoryScanner
import com.sakib.mymoviehouse.data.remote.IptvClient
import com.sakib.mymoviehouse.data.remote.LoadedCs3PluginInfo
import com.sakib.mymoviehouse.data.remote.StremioAddonManager
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.data.remote.TmdbClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * 100% standalone on-device repository orchestrating TMDB, Stremio/Nuvio Addons,
 * Custom FTP (Jsoup HTML listings), Emby (X-Emby-Token), BDIX scrapers,
 * CloudStream (.cs3 DexClassLoader + 127.0.0.1:8080 local proxy), and IPTV (M3U + Xtream).
 */
class HomeRepository {

    private val tmdbClient = TmdbClient()
    private val ftpScanner = FtpDirectoryScanner()
    private val embyAndBdixClient = EmbyAndBdixClient()
    private val iptvClient = IptvClient()
    private val cloudStreamClient = CloudStreamClient()

    // ─── Local Config & TMDB Verification ───
    fun fetchConfig(): AppConfig {
        return AppConfig(
            tmdbApiKey = PrefsStore.getTmdbApiKey(),
            addons = fetchAddons(),
            homeCatalogSections = PrefsStore.getEnabledHomeSections(),
        )
    }

    suspend fun saveConfig(
        tmdbApiKey: String? = null,
        homeCatalogSections: List<String>? = null,
    ): SaveConfigResponse {
        if (!tmdbApiKey.isNullOrBlank()) {
            val valid = tmdbClient.validateKey(tmdbApiKey)
            if (!valid) {
                return SaveConfigResponse(
                    success = false,
                    config = fetchConfig(),
                    error = "Invalid TMDB v3 API Key.",
                )
            }
            PrefsStore.setTmdbApiKey(tmdbApiKey)
        }
        if (homeCatalogSections != null) {
            PrefsStore.setEnabledHomeSections(homeCatalogSections)
        }
        return SaveConfigResponse(success = true, config = fetchConfig())
    }

    suspend fun validateTmdbKey(key: String): Boolean = tmdbClient.validateKey(key)

    // ─── Home, Catalogs & Streaming Platforms ───
    suspend fun fetchHome(): HomeResponse {
        val rows = fetchCatalogRows()
        return HomeResponse(catalogs = rows, rows = rows)
    }

    suspend fun fetchCatalogRows(): List<Catalog> = coroutineScope {
        val tmdbDef = async { runCatching { tmdbClient.fetchHomeCatalogs() }.getOrDefault(emptyList()) }
        val cinemetaDef = async { runCatching { StremioAddonManager.fetchCinemetaCatalogs() }.getOrDefault(emptyList()) }
        val merged = tmdbDef.await() + cinemetaDef.await()
        merged.filter { it.items.isNotEmpty() }
    }

    suspend fun fetchAllCatalogDefinitions(): List<Catalog> = coroutineScope {
        val tmdbDefs = tmdbClient.getCatalogDefinitions()
        val addonDefs = runCatching { StremioAddonManager.fetchCatalogDefinitions() }.getOrDefault(emptyList())
        (tmdbDefs + addonDefs).distinctBy { it.catalogKey }
    }

    suspend fun fetchCatalogItems(
        addonId: String,
        type: String,
        catalogId: String,
        extra: Map<String, String> = emptyMap(),
    ): List<Meta> {
        if (addonId == "tmdb-native" || catalogId.startsWith("tmdb_")) {
            return tmdbClient.fetchCatalogById(catalogId)
        }
        return StremioAddonManager.fetchCatalog(addonId, type, catalogId, extra)
    }

    suspend fun fetchPlatformContent(
        platformName: String,
        category: String? = null,
        platformId: String? = null,
    ): List<Meta> = tmdbClient.fetchPlatformContent(
        platformName = platformName,
        category = category,
        platformId = platformId,
    )

    // ─── Search, Meta, Episodes, Credits, Similar ───
    suspend fun search(query: String): List<Meta> = coroutineScope {
        val q = query.trim()
        if (q.isBlank()) return@coroutineScope emptyList()
        val tmdbDef = async { runCatching { tmdbClient.search(q) }.getOrDefault(emptyList()) }
        val cinemetaDef = async { runCatching { StremioAddonManager.searchCinemeta(q) }.getOrDefault(emptyList()) }
        (tmdbDef.await() + cinemetaDef.await())
            .distinctBy { it.imdbId ?: it.id.ifBlank { "${it.type}:${it.displayTitle}" } }
    }

    suspend fun fetchMeta(type: String, id: String): Meta {
        val resolved = coroutineScope {
            val tmdbDef = async { runCatching { tmdbClient.fetchMeta(type, id) }.getOrNull() }
            val cinemetaDef = async {
                if (id.startsWith("tt")) runCatching { StremioAddonManager.fetchCinemetaMeta(type, id) }.getOrNull()
                else null
            }
            val tmdbMeta = tmdbDef.await()
            val cmMeta = cinemetaDef.await()
            tmdbMeta?.let { tm ->
                if (cmMeta != null && tm.videos.isEmpty() && cmMeta.videos.isNotEmpty()) {
                    tm.copy(videos = cmMeta.videos)
                } else tm
            } ?: cmMeta
        }
        return resolved ?: throw IllegalStateException("Metadata not found for \"$id\".")
    }

    suspend fun fetchSimilar(type: String, id: String): List<Meta> =
        tmdbClient.fetchSimilar(type, id)

    suspend fun fetchPersonCredits(nameOrId: String): PersonCreditsResponse =
        tmdbClient.fetchPersonCredits(nameOrId)

    suspend fun fetchSeasonEpisodes(id: String, seasonNumber: Int): List<Episode> {
        val eps = tmdbClient.fetchSeasonEpisodes("series", id, seasonNumber)
        if (eps.isNotEmpty()) return eps
        val cm = StremioAddonManager.fetchCinemetaMeta("series", id) ?: return emptyList()
        val baseId = id.substringBefore(":")
        return cm.videos.filter { (it.season ?: 1) == seasonNumber }.map { v ->
            val epNum = v.number ?: v.episode ?: 1
            Episode(
                id = v.id ?: "$baseId:$seasonNumber:$epNum",
                episodeNumber = epNum,
                seasonNumber = v.season ?: seasonNumber,
                name = v.title ?: v.name ?: "Episode $epNum",
                overview = v.overview ?: "",
                stillPath = v.thumbnail,
                airDate = v.released?.take(10) ?: "",
            )
        }
    }

    /**
     * Fetches and merges streams directly on-device from:
     * 1. Stremio Addons (OkHttp)
     * 2. Custom FTP Servers (Jsoup HTML directory listings)
     * 3. Emby Servers (OkHttp with X-Emby-Token)
     * 4. Direct BDIX scrapers (when on matching network)
     */
    suspend fun fetchStreams(type: String, id: String, meta: Meta? = null): List<Stream> = coroutineScope {
        val isSeries = type == "series" || type == "tv"
        val parts = id.split(":")
        val baseId = if (id.startsWith("tmdb:") && parts.size >= 2) "tmdb:${parts[1]}" else parts.firstOrNull().orEmpty()
        val season = if (isSeries) {
            val sIdx = if (id.startsWith("tmdb:")) 2 else 1
            parts.getOrNull(sIdx)?.toIntOrNull() ?: 1
        } else 1
        val episode = if (isSeries) {
            val eIdx = if (id.startsWith("tmdb:")) 3 else 2
            parts.getOrNull(eIdx)?.toIntOrNull() ?: 1
        } else 1

        val resolvedMeta = meta ?: runCatching { fetchMeta(type, baseId) }.getOrNull()
        val imdbBase = resolvedMeta?.imdbId?.takeIf { it.startsWith("tt") }
            ?: baseId.takeIf { it.startsWith("tt") }
        val stremioTargetId = when {
            imdbBase != null && isSeries -> "$imdbBase:$season:$episode"
            imdbBase != null -> imdbBase
            else -> id
        }

        val addons = LocalSourcesStore.getAddons()
        val ftpServers = LocalSourcesStore.getFtpServers()
        val embyServers = LocalSourcesStore.getEmbyServers()
        val title = resolvedMeta?.displayTitle?.takeIf { it != "Untitled" }
        val year = resolvedMeta?.displayYear?.takeIf { it.length >= 4 }

        val stremioDeferred = async {
            runCatching {
                StremioAddonManager.fetchRawStreams(type, stremioTargetId)
            }.getOrDefault(emptyList())
        }

        val ftpDeferred = async {
            if (title.isNullOrBlank() || ftpServers.isEmpty()) emptyList()
            else runCatching {
                ftpScanner.searchServersForTitle(
                    servers = ftpServers,
                    title = title,
                    year = year,
                    isSeries = isSeries,
                    season = season,
                    episode = episode,
                ).map { p ->
                    Stream(
                        url = p.url,
                        rawUrl = p.url,
                        name = "[CustomFTP] ${p.serverLabel}",
                        title = p.detailsLine,
                        quality = p.qualityBadge,
                        size = p.sizeBadge,
                        sound = p.audioBadge,
                        addonId = "custom-ftp",
                        addonName = "Custom FTP Servers",
                        serverName = p.serverLabel,
                        behaviorHints = BehaviorHints(
                            notWebReady = p.preferLibVlc,
                            proxyHeaders = if (p.headers.isNotEmpty()) ProxyHeaders(p.headers) else null,
                        ),
                    )
                }
            }.getOrDefault(emptyList())
        }

        val embyBdixDeferred = async {
            if (title.isNullOrBlank()) emptyList()
            else runCatching {
                embyAndBdixClient.searchEmbyAndBdix(
                    embyServers = embyServers,
                    title = title,
                    imdbId = imdbBase,
                    year = year,
                    isSeries = isSeries,
                    season = season,
                    episode = episode,
                )
            }.getOrDefault(emptyList())
        }

        val cs3Deferred = async {
            if (title.isNullOrBlank() || !LocalSourcesStore.isCloudStreamMasterEnabled()) emptyList()
            else runCatching {
                CloudstreamPluginLoader.queryLoadedPlugins(
                    title = title,
                    isSeries = isSeries,
                    season = season,
                    episode = episode,
                )
            }.getOrDefault(emptyList())
        }

        val merged = (ftpDeferred.await() + embyBdixDeferred.await() + cs3Deferred.await() + stremioDeferred.await())
            .filter { StreamUrlResolver.isValidPlayableStream(it) }
            .distinctBy { it.url ?: it.rawUrl ?: it.externalUrl }

        merged
    }

    // ─── Stremio / Nuvio Addons (Local StremioAddonManager) ───
    fun fetchAddons(): List<AddonInfo> = StremioAddonManager.getInstalledAddons()

    suspend fun fetchAddonsHealth(): List<AddonHealthItem> = StremioAddonManager.checkHealth()

    suspend fun refreshAddons(): List<AddonInfo> = StremioAddonManager.refreshAllManifests()

    suspend fun addAddon(url: String, name: String? = null): AddonInfo =
        StremioAddonManager.installAddon(url, name)

    fun removeAddon(id: String): Boolean = StremioAddonManager.removeAddon(id)

    fun toggleAddon(id: String): AddonInfo = StremioAddonManager.toggleAddon(id)

    suspend fun loadCs3Plugin(plugin: CloudStreamPlugin): LoadedCs3PluginInfo =
        CloudstreamPluginLoader.downloadAndLoadPlugin(plugin)

    fun unloadCs3Plugin(pluginKey: String) =
        CloudstreamPluginLoader.unloadPlugin(pluginKey)

    fun getLoadedCs3Keys(): Set<String> =
        CloudstreamPluginLoader.getLoadedPluginKeys()

    // ─── Custom FTP & Emby Servers ───
    fun fetchFtpServers(): List<String> = LocalSourcesStore.getFtpServers()
    fun addFtpServer(url: String): List<String> = LocalSourcesStore.addFtpServer(url)
    fun removeFtpServer(url: String): List<String> = LocalSourcesStore.removeFtpServer(url)

    fun fetchEmbyServers(): List<EmbyServerConfig> = LocalSourcesStore.getEmbyServers()
    fun addEmbyServer(
        name: String,
        serverUrl: String,
        apiKey: String,
        username: String,
        password: String,
    ): List<EmbyServerConfig> = LocalSourcesStore.addEmbyServer(name, serverUrl, apiKey, username, password)

    fun toggleEmbyServer(id: String): List<EmbyServerConfig> = LocalSourcesStore.toggleEmbyServer(id)
    fun removeEmbyServer(id: String): List<EmbyServerConfig> = LocalSourcesStore.removeEmbyServer(id)

    // ─── CloudStream Repositories (Local SharedPreferences + OkHttp) ───
    suspend fun fetchCloudStreamRepos(): CloudStreamReposResponse {
        val hydrated = cloudStreamClient.hydrateReposIfNeeded(LocalSourcesStore.getCloudStreamRepos())
        return CloudStreamReposResponse(
            repos = hydrated,
            masterEnabled = LocalSourcesStore.isCloudStreamMasterEnabled(),
        )
    }

    fun toggleCloudStreamMaster(): CloudStreamActionResponse {
        val next = !LocalSourcesStore.isCloudStreamMasterEnabled()
        LocalSourcesStore.setCloudStreamMasterEnabled(next)
        return CloudStreamActionResponse(
            success = true,
            masterEnabled = next,
            repos = LocalSourcesStore.getCloudStreamRepos(),
        )
    }

    suspend fun addCloudStreamRepo(url: String): CloudStreamActionResponse {
        val repo = cloudStreamClient.fetchRepo(url)
        val current = LocalSourcesStore.getCloudStreamRepos().toMutableList()
        if (current.none { it.url.equals(repo.url, ignoreCase = true) }) {
            current.add(repo)
            LocalSourcesStore.saveCloudStreamRepos(current)
        }
        return CloudStreamActionResponse(
            success = true,
            repo = repo,
            repos = current,
            masterEnabled = LocalSourcesStore.isCloudStreamMasterEnabled(),
        )
    }

    fun removeCloudStreamRepo(id: String): CloudStreamActionResponse {
        val updated = LocalSourcesStore.getCloudStreamRepos().filterNot { it.id == id }
        LocalSourcesStore.saveCloudStreamRepos(updated)
        return CloudStreamActionResponse(success = true, repos = updated)
    }

    fun toggleCloudStreamRepo(id: String): CloudStreamActionResponse {
        val updated = LocalSourcesStore.getCloudStreamRepos().map { r ->
            if (r.id == id) r.copy(enabled = !r.enabled) else r
        }
        LocalSourcesStore.saveCloudStreamRepos(updated)
        return CloudStreamActionResponse(success = true, repos = updated)
    }

    fun toggleCloudStreamPlugin(repoId: String, pluginKey: String): CloudStreamActionResponse {
        val updated = LocalSourcesStore.getCloudStreamRepos().map { repo ->
            if (repo.id == repoId) {
                repo.copy(
                    plugins = repo.plugins.map { p ->
                        if (p.pluginKey == pluginKey) p.copy(enabled = !p.enabled) else p
                    }
                )
            } else repo
        }
        LocalSourcesStore.saveCloudStreamRepos(updated)
        return CloudStreamActionResponse(success = true, repos = updated)
    }

    fun enableAllCloudStreamPlugins(repoId: String): CloudStreamActionResponse =
        setAllCloudStreamPlugins(repoId, enabled = true)

    fun disableAllCloudStreamPlugins(repoId: String): CloudStreamActionResponse =
        setAllCloudStreamPlugins(repoId, enabled = false)

    private fun setAllCloudStreamPlugins(repoId: String, enabled: Boolean): CloudStreamActionResponse {
        val updated = LocalSourcesStore.getCloudStreamRepos().map { repo ->
            if (repo.id == repoId) {
                repo.copy(plugins = repo.plugins.map { it.copy(enabled = enabled) })
            } else repo
        }
        LocalSourcesStore.saveCloudStreamRepos(updated)
        return CloudStreamActionResponse(success = true, repos = updated)
    }

    // ─── IPTV & Live TV (Local SharedPreferences + OkHttp) ───
    fun fetchIptvPlaylists(): List<IptvPlaylist> = LocalSourcesStore.getIptvPlaylists()

    suspend fun addIptvPlaylist(request: AddIptvPlaylistRequest): List<IptvPlaylist> =
        iptvClient.addAndLoadPlaylist(request)

    suspend fun removeIptvPlaylist(id: String): List<IptvPlaylist> {
        val updated = LocalSourcesStore.getIptvPlaylists().filterNot { it.id == id }
        LocalSourcesStore.saveIptvPlaylists(updated)
        iptvClient.refreshAllChannels()
        return updated
    }

    suspend fun toggleIptvPlaylist(id: String): List<IptvPlaylist> {
        val updated = LocalSourcesStore.getIptvPlaylists().map { pl ->
            if (pl.id == id) pl.copy(enabled = !pl.enabled) else pl
        }
        LocalSourcesStore.saveIptvPlaylists(updated)
        iptvClient.refreshAllChannels()
        return updated
    }

    suspend fun refreshIptvChannels(): IptvRefreshResponse {
        val channels = iptvClient.refreshAllChannels()
        return IptvRefreshResponse(
            success = true,
            count = channels.size,
            playlists = LocalSourcesStore.getIptvPlaylists(),
        )
    }

    suspend fun fetchIptvChannels(
        category: String = "",
        search: String = "",
    ): IptvChannelsResponse {
        var channels = LocalSourcesStore.getCachedIptvChannels()
        val playlists = LocalSourcesStore.getIptvPlaylists()
        if (channels.isEmpty() && playlists.any { it.enabled }) {
            channels = iptvClient.refreshAllChannels()
        }
        val filtered = channels.filter { ch ->
            val catOk = category.isBlank() || category.equals("All", true) ||
                ch.category.equals(category, true) || ch.group.equals(category, true)
            val qOk = search.isBlank() || ch.name.contains(search, true)
            catOk && qOk
        }
        val cats = channels.mapNotNull { it.category ?: it.group }.distinct()
        return IptvChannelsResponse(total = filtered.size, channels = filtered, categories = cats)
    }

    suspend fun fetchIptvCategories(): List<String> =
        fetchIptvChannels().categories
}

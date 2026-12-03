package com.sakib.mymoviehouse.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sakib.mymoviehouse.data.model.AddonConfig
import com.sakib.mymoviehouse.data.model.CloudStreamRepo
import com.sakib.mymoviehouse.data.model.EmbyServerConfig
import com.sakib.mymoviehouse.data.model.IptvChannel
import com.sakib.mymoviehouse.data.model.IptvPlaylist
import com.sakib.mymoviehouse.util.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 100% on-device SharedPreferences store for Stremio addons, Custom FTP servers,
 * Emby servers (with X-Emby-Token), CloudStream repositories, and IPTV playlists/channels.
 * Automatically included in Android Auto Backup (android:allowBackup="true").
 */
object LocalSourcesStore {

    private const val PREFS_NAME = "mmh_standalone_prefs"
    private const val KEY_ADDONS = "stremio_addons_v1"
    private const val KEY_FTP_SERVERS = "custom_ftp_servers_v1"
    private const val KEY_EMBY_SERVERS = "emby_servers_v1"
    private const val KEY_CS_REPOS = "cloudstream_repos_v1"
    private const val KEY_CS_MASTER = "cloudstream_master_v1"
    private const val KEY_IPTV_PLAYLISTS = "iptv_playlists_v1"
    private const val KEY_IPTV_CHANNELS = "iptv_channels_cache_v1"
    private const val KEY_DIRECT_SOURCES = "direct_providers_enabled_v1"

    private const val KEY_YOUTUBIO_MIGRATED = "youtubio_builtin_migrated_v2"
    const val YOUTUBIO_MANIFEST_URL = "https://youtubio.elfhosted.com/%7B%7D/manifest.json"

    val DEFAULT_ADDONS = listOf(
        AddonConfig(
            id = "cinemeta",
            name = "Cinemeta",
            manifestUrl = "https://v3-cinemeta.strem.io/manifest.json",
            enabled = true,
            builtin = true,
        ),
        AddonConfig(
            id = "youtubio",
            name = "YouTubio",
            manifestUrl = YOUTUBIO_MANIFEST_URL,
            enabled = true,
            builtin = true,
        ),
    )

    private val gson = Gson()
    private var prefs: SharedPreferences? = null

    private val _addonsFlow = MutableStateFlow<List<AddonConfig>>(DEFAULT_ADDONS)
    val addonsFlow: StateFlow<List<AddonConfig>> = _addonsFlow.asStateFlow()

    private val _sourcesVersionFlow = MutableStateFlow(0L)
    val sourcesVersionFlow: StateFlow<Long> = _sourcesVersionFlow.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        if (sp.contains(KEY_ADDONS) && !sp.getBoolean(KEY_YOUTUBIO_MIGRATED, false)) {
            val current = getAddons().toMutableList()
            var changed = false
            for (i in current.indices) {
                val item = current[i]
                if (item.manifestUrl.contains("youtubio.elfhosted.com", ignoreCase = true) &&
                    !item.manifestUrl.contains("%7B%7D", ignoreCase = true) &&
                    !item.manifestUrl.contains("{}")
                ) {
                    current[i] = item.copy(manifestUrl = YOUTUBIO_MANIFEST_URL, builtin = true, enabled = true)
                    changed = true
                }
            }
            if (current.none { it.id.equals("youtubio", ignoreCase = true) || it.manifestUrl.contains("youtubio", ignoreCase = true) }) {
                current.add(
                    AddonConfig(
                        id = "youtubio",
                        name = "YouTubio",
                        manifestUrl = YOUTUBIO_MANIFEST_URL,
                        enabled = true,
                        builtin = true,
                    )
                )
                changed = true
            }
            if (changed) {
                sp.edit().putString(KEY_ADDONS, gson.toJson(current)).putBoolean(KEY_YOUTUBIO_MIGRATED, true).apply()
            } else {
                sp.edit().putBoolean(KEY_YOUTUBIO_MIGRATED, true).apply()
            }
        }
        _addonsFlow.value = getAddons()
        AppLogger.addon("LocalSourcesStore.init -> ${_addonsFlow.value.size} addons loaded")
    }

    // ─── Stremio Addons ───
    fun getAddons(): List<AddonConfig> {
        val sp = prefs ?: return DEFAULT_ADDONS
        if (!sp.contains(KEY_ADDONS)) return DEFAULT_ADDONS
        val raw = sp.getString(KEY_ADDONS, null) ?: return DEFAULT_ADDONS
        return try {
            val type = object : TypeToken<List<AddonConfig>>() {}.type
            gson.fromJson<List<AddonConfig>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            DEFAULT_ADDONS
        }
    }

    fun saveAddons(list: List<AddonConfig>) {
        val snapshot = list.toList()
        prefs?.edit()?.putString(KEY_ADDONS, gson.toJson(snapshot))?.apply()
        _addonsFlow.value = snapshot
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
        AppLogger.addon("addon list saved & emitted -> count=${snapshot.size}, enabled=${snapshot.count { it.enabled }}")
    }

    fun addAddon(name: String, manifestUrl: String): AddonConfig {
        val cleanUrl = normalizeManifestUrl(manifestUrl)
        val current = getAddons().toMutableList()
        val existingIdx = current.indexOfFirst { it.manifestUrl.equals(cleanUrl, ignoreCase = true) }
        if (existingIdx >= 0) {
            val existing = current[existingIdx]
            val updated = existing.copy(
                name = name.ifBlank { existing.name },
                enabled = true,
            )
            current[existingIdx] = updated
            saveAddons(current)
            AppLogger.addon("addon updated -> ${updated.name} host=${AppLogger.maskUrl(cleanUrl)}")
            return updated
        }

        val idPrefix = if (cleanUrl.contains("cinemeta", ignoreCase = true)) "cinemeta" else "custom-${System.currentTimeMillis()}"
        val created = AddonConfig(
            id = if (current.none { it.id == idPrefix }) idPrefix else "custom-${System.currentTimeMillis()}",
            name = name.ifBlank { cleanUrl.substringAfter("://").substringBefore("/") },
            manifestUrl = cleanUrl,
            enabled = true,
            builtin = false,
        )
        current.add(created)
        saveAddons(current)
        AppLogger.addon("addon added -> ${created.name} (id=${created.id}) host=${AppLogger.maskUrl(cleanUrl)}")
        return created
    }

    fun toggleAddon(id: String): AddonConfig? {
        val updated = getAddons().map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        saveAddons(updated)
        return updated.firstOrNull { it.id == id }
    }

    fun setAddonEnabled(id: String, enabled: Boolean): List<AddonConfig> {
        val updated = getAddons().map { if (it.id == id) it.copy(enabled = enabled) else it }
        saveAddons(updated)
        return updated
    }

    fun setAddonsEnabledBatch(ids: Set<String>, enabled: Boolean): List<AddonConfig> {
        val updated = getAddons().map { if (it.id in ids) it.copy(enabled = enabled) else it }
        saveAddons(updated)
        return updated
    }

    fun reorderAddons(orderedIds: List<String>): List<AddonConfig> {
        val current = getAddons()
        val byId = current.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] } + current.filter { it.id !in orderedIds }
        saveAddons(reordered)
        return reordered
    }

    fun removeAddon(id: String): Boolean {
        val before = getAddons()
        val updated = before.filterNot { it.id == id }
        saveAddons(updated)
        return updated.size != before.size
    }

    // ─── Built-in Direct Providers (MovieBox, Dramachi, BDIX FTP, Adult Scrapers) ───
    fun getDirectProviderStates(): Map<String, Boolean> {
        val defaults = DEFAULT_DIRECT_PROVIDERS.associate { it to true }.toMutableMap()
        val raw = prefs?.getString(KEY_DIRECT_SOURCES, null) ?: return defaults
        return try {
            val type = object : TypeToken<Map<String, Boolean>>() {}.type
            val saved: Map<String, Boolean> = gson.fromJson(raw, type) ?: emptyMap()
            defaults.putAll(saved)
            defaults
        } catch (_: Exception) {
            defaults
        }
    }

    fun isDirectProviderEnabled(id: String): Boolean =
        getDirectProviderStates()[id] ?: true

    fun setDirectProviderEnabled(id: String, enabled: Boolean): Map<String, Boolean> {
        val updated = getDirectProviderStates().toMutableMap()
        updated[id] = enabled
        prefs?.edit()?.putString(KEY_DIRECT_SOURCES, gson.toJson(updated))?.apply()
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
        return updated
    }

    fun setDirectProvidersEnabledBatch(ids: Set<String>, enabled: Boolean): Map<String, Boolean> {
        val updated = getDirectProviderStates().toMutableMap()
        ids.forEach { updated[it] = enabled }
        prefs?.edit()?.putString(KEY_DIRECT_SOURCES, gson.toJson(updated))?.apply()
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
        return updated
    }

    // ─── Custom FTP Servers ───
    fun getFtpServers(): List<String> {
        val raw = prefs?.getString(KEY_FTP_SERVERS, null) ?: return DEFAULT_FTP_SERVERS
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(raw, type) ?: DEFAULT_FTP_SERVERS
        } catch (_: Exception) {
            DEFAULT_FTP_SERVERS
        }
    }

    fun saveFtpServers(urls: List<String>) {
        prefs?.edit()?.putString(KEY_FTP_SERVERS, gson.toJson(urls))?.apply()
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
    }

    fun addFtpServer(url: String): List<String> {
        var normalized = url.trim()
        if (normalized.isBlank()) return getFtpServers()
        if (!normalized.startsWith("http://", ignoreCase = true) &&
            !normalized.startsWith("https://", ignoreCase = true)
        ) {
            normalized = "http://$normalized"
        }
        if (!normalized.endsWith("/")) normalized = "$normalized/"

        val current = getFtpServers().toMutableList()
        if (current.none { it.equals(normalized, ignoreCase = true) }) {
            current.add(normalized)
            saveFtpServers(current)
        }
        return current
    }

    fun removeFtpServer(url: String): List<String> {
        val updated = getFtpServers().filterNot { it.equals(url, ignoreCase = true) }
        saveFtpServers(updated)
        return updated
    }

    // ─── Emby Servers (Direct X-Emby-Token) ───
    fun getEmbyServers(): List<EmbyServerConfig> {
        val raw = prefs?.getString(KEY_EMBY_SERVERS, null) ?: return DEFAULT_EMBY_SERVERS
        return try {
            val type = object : TypeToken<List<EmbyServerConfig>>() {}.type
            gson.fromJson<List<EmbyServerConfig>>(raw, type)?.takeIf { it.isNotEmpty() } ?: DEFAULT_EMBY_SERVERS
        } catch (_: Exception) {
            DEFAULT_EMBY_SERVERS
        }
    }

    fun saveEmbyServers(servers: List<EmbyServerConfig>) {
        prefs?.edit()?.putString(KEY_EMBY_SERVERS, gson.toJson(servers))?.apply()
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
    }

    fun addEmbyServer(
        name: String,
        serverUrl: String,
        apiKey: String = "",
        username: String = "",
        password: String = "",
    ): List<EmbyServerConfig> {
        var cleanUrl = serverUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            cleanUrl = "http://$cleanUrl"
        }
        val current = getEmbyServers().toMutableList()
        if (current.none { it.serverUrl.equals(cleanUrl, ignoreCase = true) }) {
            current.add(
                EmbyServerConfig(
                    id = "emby-${System.currentTimeMillis()}",
                    name = name.ifBlank { cleanUrl.substringAfter("://").substringBefore("/") },
                    serverUrl = cleanUrl,
                    apiKey = apiKey.trim(),
                    username = username.trim(),
                    password = password,
                    enabled = true,
                    builtin = false,
                )
            )
            saveEmbyServers(current)
        }
        return current
    }

    fun toggleEmbyServer(id: String): List<EmbyServerConfig> {
        val updated = getEmbyServers().map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        saveEmbyServers(updated)
        return updated
    }

    fun removeEmbyServer(id: String): List<EmbyServerConfig> {
        val updated = getEmbyServers().filterNot { it.id == id && !it.builtin }
        saveEmbyServers(updated)
        return updated
    }

    // ─── CloudStream Repositories ───
    fun isCloudStreamMasterEnabled(): Boolean = prefs?.getBoolean(KEY_CS_MASTER, true) ?: true

    fun setCloudStreamMasterEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_CS_MASTER, enabled)?.apply()
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
    }

    fun getCloudStreamRepos(): List<CloudStreamRepo> {
        val raw = prefs?.getString(KEY_CS_REPOS, null) ?: return DEFAULT_CLOUDSTREAM_REPOS
        return try {
            val type = object : TypeToken<List<CloudStreamRepo>>() {}.type
            gson.fromJson<List<CloudStreamRepo>>(raw, type) ?: DEFAULT_CLOUDSTREAM_REPOS
        } catch (_: Exception) {
            DEFAULT_CLOUDSTREAM_REPOS
        }
    }

    fun saveCloudStreamRepos(repos: List<CloudStreamRepo>) {
        prefs?.edit()?.putString(KEY_CS_REPOS, gson.toJson(repos))?.apply()
        _sourcesVersionFlow.value = _sourcesVersionFlow.value + 1L
    }

    fun setCloudStreamPluginsEnabledBatch(pluginKeys: Set<String>, enabled: Boolean): List<CloudStreamRepo> {
        val updated = getCloudStreamRepos().map { repo ->
            repo.copy(
                plugins = repo.plugins.map { plugin ->
                    val fullId = "cs:${repo.id}:${plugin.pluginKey}"
                    if (plugin.pluginKey in pluginKeys || fullId in pluginKeys) {
                        plugin.copy(enabled = enabled)
                    } else plugin
                }
            )
        }
        saveCloudStreamRepos(updated)
        return updated
    }

    // ─── IPTV Playlists & Cached Channels ───
    fun getIptvPlaylists(): List<IptvPlaylist> {
        val raw = prefs?.getString(KEY_IPTV_PLAYLISTS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<IptvPlaylist>>() {}.type
            gson.fromJson<List<IptvPlaylist>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveIptvPlaylists(playlists: List<IptvPlaylist>) {
        prefs?.edit()?.putString(KEY_IPTV_PLAYLISTS, gson.toJson(playlists))?.apply()
    }

    fun getCachedIptvChannels(): List<IptvChannel> {
        val raw = prefs?.getString(KEY_IPTV_CHANNELS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<IptvChannel>>() {}.type
            gson.fromJson<List<IptvChannel>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCachedIptvChannels(channels: List<IptvChannel>) {
        prefs?.edit()?.putString(KEY_IPTV_CHANNELS, gson.toJson(channels))?.apply()
    }

    fun normalizeManifestUrl(url: String): String {
        val trimmed = url.trim().replace("stremio://", "https://")
        return if (trimmed.endsWith("/manifest.json", ignoreCase = true)) {
            trimmed
        } else {
            "${trimmed.trimEnd('/')}/manifest.json"
        }
    }

    const val PROVIDER_MOVIEBOX = "direct-moviebox"
    const val PROVIDER_DRAMACHI = "direct-dramachi"
    const val PROVIDER_BDIX_FTP = "direct-bdix-ftp"
    const val PROVIDER_EMBY_SERVERS = "direct-emby"
    const val PROVIDER_CUSTOM_FTP = "direct-custom-ftp"

    val DEFAULT_DIRECT_PROVIDERS = listOf(
        PROVIDER_MOVIEBOX,
        PROVIDER_DRAMACHI,
        PROVIDER_BDIX_FTP,
        PROVIDER_EMBY_SERVERS,
        PROVIDER_CUSTOM_FTP,
    )

    val DEFAULT_FTP_SERVERS = listOf(
        "http://10.100.100.12/",
        "http://10.16.100.202/ftps10/",
        "http://146.196.48.10/",
        "http://172.16.50.7/",
        "http://146.196.48.9/",
        "https://media.ctgfun.com/",
    )

    val DEFAULT_EMBY_SERVERS = listOf(
        EmbyServerConfig(
            id = "roarzone-emby",
            name = "RoarZone Media Server (BDIX)",
            serverUrl = "https://play.roarzone.net",
            apiKey = "",
            username = "RoarZone_Guest",
            password = "",
            enabled = true,
            builtin = true,
        )
    )

    val DEFAULT_CLOUDSTREAM_REPOS = listOf(
        CloudStreamRepo(
            id = "cs-repo-redowan",
            name = "Redowan's BDIX Repository",
            url = "https://raw.githubusercontent.com/redowan99/Redowan-CloudStream/master/repo.json",
            rawUrl = "https://raw.githubusercontent.com/redowan99/Redowan-CloudStream/master/repo.json",
            description = "DhakaFlix, ICC FTP, BDIX Live TV, EmwBD, TheMoviesFlix & South Asian Providers",
            enabled = true,
            builtin = true,
        ),
        CloudStreamRepo(
            id = "cs-repo-phisher",
            name = "Phisher CloudStream Repository",
            url = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json",
            rawUrl = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json",
            description = "Movies, TV series, Anime, Live TV (HDHub4u, UHDmovies, Desicinemas, ShowBox, BanglaPlex)",
            enabled = true,
            builtin = true,
        ),
    )
}

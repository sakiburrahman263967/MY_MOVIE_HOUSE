package com.sakib.mymoviehouse.data.remote

import com.sakib.mymoviehouse.data.local.LocalSourcesStore
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.AddonConfig
import com.sakib.mymoviehouse.data.model.AddonHealthItem
import com.sakib.mymoviehouse.data.model.AddonInfo
import com.sakib.mymoviehouse.data.model.AddonManifest
import com.sakib.mymoviehouse.data.model.AddonScanStatus
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PlayableStream
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.util.AppLogger

/**
 * Local Stremio & Nuvio Addon Manager (100% on-device via OkHttp + SharedPreferences).
 * Nuvio addons follow the Stremio addon HTTP/JSON specification (`manifest.json`,
 * `/catalog/{type}/{id}.json`, `/meta/{type}/{id}.json`, `/stream/{type}/{id}.json`),
 * so both Stremio and Nuvio addons are supported natively without any external server.
 */
object StremioAddonManager {

    private val client = StremioAddonClient()

    fun normalizeManifestUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
            .replace(Regex("^(?:stremio|nuvio)://", RegexOption.IGNORE_CASE), "https://")
        return LocalSourcesStore.normalizeManifestUrl(clean)
    }

    fun invalidateManifestCache(manifestUrl: String? = null) {
        client.invalidateManifestCache(manifestUrl?.let(::normalizeManifestUrl))
    }

    fun getInstalledAddons(): List<AddonInfo> {
        return LocalSourcesStore.getAddons().map { cfg ->
            AddonInfo(
                id = cfg.id,
                name = cfg.name,
                url = cfg.manifestUrl,
                enabled = cfg.enabled,
                builtin = cfg.builtin,
            )
        }
    }

    suspend fun fetchManifest(manifestUrl: String, forceRefresh: Boolean = false): AddonManifest? {
        val normalized = normalizeManifestUrl(manifestUrl)
        val tmp = AddonConfig(id = "lookup", name = "", manifestUrl = normalized)
        return client.fetchManifest(tmp, forceRefresh = forceRefresh)
    }

    suspend fun installAddon(rawUrl: String, customName: String? = null): AddonInfo {
        val normalized = normalizeManifestUrl(rawUrl)
        client.invalidateManifestCache(normalized)
        val manifest = fetchManifest(normalized, forceRefresh = true)
            ?: throw IllegalStateException("Unable to download valid manifest.json from ${AppLogger.maskUrl(normalized)}")

        val displayName = customName?.trim()?.takeIf { it.isNotBlank() }
            ?: manifest.name?.trim()?.takeIf { it.isNotBlank() }
            ?: normalized.substringAfter("://").substringBefore("/")

        val saved = LocalSourcesStore.addAddon(displayName, normalized)
        val newCatalogKeys = manifest.safeCatalogs
            .filterNot { it.isSearchRequired || isLikelyAdultCatalog(it, saved.id, displayName) }
            .map { "${saved.id}:${it.type}:${it.id}" }
        PrefsStore.appendHomeSectionsIfCustomized(newCatalogKeys)
        AppLogger.addon("installAddon saved id=${saved.id}, catalogs=${manifest.safeCatalogs.size}, autoEnabledKeys=${newCatalogKeys.size}")

        return AddonInfo(
            id = saved.id,
            name = saved.name,
            url = saved.manifestUrl,
            enabled = saved.enabled,
            builtin = saved.builtin,
            description = manifest.description,
            logo = manifest.logo,
        )
    }

    fun toggleAddon(id: String): AddonInfo {
        val toggled = LocalSourcesStore.toggleAddon(id)
            ?: throw IllegalStateException("Addon not found")
        client.invalidateManifestCache(toggled.manifestUrl)
        AppLogger.addon("toggleAddon id=${toggled.id} enabled=${toggled.enabled} host=${AppLogger.maskUrl(toggled.manifestUrl)}")
        return AddonInfo(
            id = toggled.id,
            name = toggled.name,
            url = toggled.manifestUrl,
            enabled = toggled.enabled,
            builtin = toggled.builtin,
        )
    }

    fun removeAddon(id: String): Boolean {
        val existing = LocalSourcesStore.getAddons().firstOrNull { it.id == id }
        val removed = LocalSourcesStore.removeAddon(id)
        if (removed) {
            client.invalidateManifestCache(existing?.manifestUrl)
            AppLogger.addon("removeAddon id=$id cache invalidated")
        }
        return removed
    }

    suspend fun checkHealth(): List<AddonHealthItem> =
        client.checkAddonsHealth(LocalSourcesStore.getAddons())

    suspend fun refreshAllManifests(): List<AddonInfo> {
        client.invalidateManifestCache(null)
        val updated = LocalSourcesStore.getAddons().map { cfg ->
            val manifest = runCatching { client.fetchManifest(cfg, forceRefresh = true) }.getOrNull()
            if (manifest != null && !manifest.name.isNullOrBlank() && cfg.name.isBlank()) {
                cfg.copy(name = manifest.name)
            } else {
                cfg
            }
        }
        LocalSourcesStore.saveAddons(updated)
        AppLogger.addon("refreshAllManifests -> refreshed ${updated.size} addons")
        return getInstalledAddons()
    }

    private fun isLikelyAdultCatalog(cat: Catalog, addonId: String, addonName: String): Boolean {
        val text = "$addonId $addonName ${cat.name} ${cat.id}".lowercase()
        val adultKeywords = listOf(
            "cxxx", "adult", "porn", "xvideo", "xnxx", "jav", "superjav",
            "hentai", "cam4", "ptube", "eporner", "xhamster", "perverzija",
            "actionview", "desisins", "film1k", "aznude", "erotic", "nude", "nsfw"
        )
        return adultKeywords.any { text.contains(it) } ||
            cat.safeGenres.any { it.contains("adult", true) || it.contains("erotica", true) || it.contains("nsfw", true) }
    }

    suspend fun fetchCatalogDefinitions(): List<Catalog> =
        client.fetchAllCatalogDefinitions(LocalSourcesStore.getAddons())

    suspend fun fetchAddonHomeCatalogs(): List<Catalog> =
        client.fetchAddonHomeCatalogs(LocalSourcesStore.getAddons())

    suspend fun fetchCatalog(
        addonId: String,
        type: String,
        catalogId: String,
        extra: Map<String, String> = emptyMap(),
    ): List<Meta> {
        val enabledAddons = LocalSourcesStore.getAddons().filter { it.enabled }
        var addon = enabledAddons.firstOrNull {
            it.id.equals(addonId, ignoreCase = true) || it.manifestUrl.contains(addonId, ignoreCase = true)
        }
        if (addon == null) {
            for (a in enabledAddons) {
                val m = client.fetchManifest(a)
                if (m?.id.equals(addonId, ignoreCase = true)) {
                    addon = a
                    break
                }
            }
        }
        if (addon == null) return emptyList()
        return client.fetchCatalogItems(addon, type, catalogId, extra)
    }

    suspend fun fetchMetaFromAddons(type: String, id: String): Meta? {
        val enabledAddons = LocalSourcesStore.getAddons().filter { it.enabled }
        for (addon in enabledAddons) {
            val res = client.fetchMetaFromAddon(addon, type, id)
            if (res != null) return res
        }
        return null
    }

    suspend fun searchEnabledAddons(query: String): List<Meta> =
        client.searchEnabledAddons(LocalSourcesStore.getAddons(), query)

    suspend fun fetchCinemetaCatalogs(): List<Catalog> =
        fetchAddonHomeCatalogs().filter {
            it.addonId.equals("cinemeta", ignoreCase = true) ||
                it.baseUrl?.contains("cinemeta", ignoreCase = true) == true
        }

    suspend fun searchCinemeta(query: String): List<Meta> =
        searchEnabledAddons(query)

    suspend fun fetchCinemetaMeta(type: String, id: String): Meta? {
        val cinemetaAddon = LocalSourcesStore.getAddons().firstOrNull {
            it.enabled && (it.id.equals("cinemeta", ignoreCase = true) || it.manifestUrl.contains("cinemeta", ignoreCase = true))
        } ?: return null
        return client.fetchMetaFromAddon(cinemetaAddon, type, id)
    }

    suspend fun fetchRawStreams(type: String, streamId: String): List<Stream> =
        client.fetchRawStreamsFromAddons(LocalSourcesStore.getAddons(), type, streamId)

    suspend fun fetchRawStreamsWithStatus(
        type: String,
        streamId: String,
        onStatus: suspend (AddonScanStatus) -> Unit,
        onStreamsBatch: (suspend (List<Stream>) -> Unit)? = null,
    ): List<Stream> = client.fetchRawStreamsWithStatus(LocalSourcesStore.getAddons(), type, streamId, onStatus, onStreamsBatch)

    suspend fun fetchStreamsFromSingleAddon(
        addonId: String,
        type: String,
        streamId: String,
        onStatus: suspend (AddonScanStatus) -> Unit,
        onStreamsBatch: (suspend (List<Stream>) -> Unit)? = null,
    ): List<Stream> {
        val target = LocalSourcesStore.getAddons().filter { it.id == addonId && it.enabled }
        if (target.isEmpty()) return emptyList()
        return client.fetchRawStreamsWithStatus(target, type, streamId, onStatus, onStreamsBatch)
    }

    suspend fun fetchPlayableStreams(type: String, streamId: String): List<PlayableStream> =
        client.fetchStreamsFromAddons(LocalSourcesStore.getAddons(), type, streamId)
}

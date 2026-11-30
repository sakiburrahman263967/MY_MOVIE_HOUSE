package com.sakib.mymoviehouse.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sakib.mymoviehouse.data.model.AddonConfig

/**
 * Local on-device configuration store (SharedPreferences) for Stremio addons & Custom FTP servers.
 * Seeded with built-in defaults so the APK works 100% standalone with zero external backend.
 */
class LocalSourcesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("mmh_standalone_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getAddons(): List<AddonConfig> {
        val raw = prefs.getString(KEY_ADDONS, null) ?: return DEFAULT_ADDONS
        return try {
            val type = object : TypeToken<List<AddonConfig>>() {}.type
            gson.fromJson<List<AddonConfig>>(raw, type)?.takeIf { it.isNotEmpty() } ?: DEFAULT_ADDONS
        } catch (_: Exception) {
            DEFAULT_ADDONS
        }
    }

    fun saveAddons(list: List<AddonConfig>) {
        prefs.edit().putString(KEY_ADDONS, gson.toJson(list)).apply()
    }

    fun addAddon(name: String, manifestUrl: String): List<AddonConfig> {
        val cleanUrl = normalizeManifestUrl(manifestUrl)
        val current = getAddons().toMutableList()
        if (current.none { it.manifestUrl.equals(cleanUrl, ignoreCase = true) }) {
            current.add(
                AddonConfig(
                    id = "custom-${System.currentTimeMillis()}",
                    name = name.ifBlank { cleanUrl.substringAfter("://").substringBefore("/") },
                    manifestUrl = cleanUrl,
                    enabled = true,
                    builtin = false,
                )
            )
            saveAddons(current)
        }
        return current
    }

    fun toggleAddon(id: String): List<AddonConfig> {
        val updated = getAddons().map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        saveAddons(updated)
        return updated
    }

    fun removeAddon(id: String): List<AddonConfig> {
        val updated = getAddons().filterNot { it.id == id && !it.builtin }
        saveAddons(updated)
        return updated
    }

    fun getFtpServers(): List<String> {
        val raw = prefs.getString(KEY_FTP_SERVERS, null) ?: return DEFAULT_FTP_SERVERS
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(raw, type)?.takeIf { it.isNotEmpty() } ?: DEFAULT_FTP_SERVERS
        } catch (_: Exception) {
            DEFAULT_FTP_SERVERS
        }
    }

    fun saveFtpServers(urls: List<String>) {
        prefs.edit().putString(KEY_FTP_SERVERS, gson.toJson(urls)).apply()
    }

    fun addFtpServer(url: String): List<String> {
        val normalized = url.trim().let { if (it.endsWith("/")) it else "$it/" }
        val current = getFtpServers().toMutableList()
        if (normalized.startsWith("http", ignoreCase = true) && current.none { it.equals(normalized, ignoreCase = true) }) {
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

    private fun normalizeManifestUrl(url: String): String {
        val trimmed = url.trim().replace("stremio://", "https://")
        return if (trimmed.endsWith("/manifest.json", ignoreCase = true)) {
            trimmed
        } else {
            "${trimmed.trimEnd('/')}/manifest.json"
        }
    }

    companion object {
        private const val KEY_ADDONS = "stremio_addons_v1"
        private const val KEY_FTP_SERVERS = "custom_ftp_servers_v1"

        val DEFAULT_ADDONS = listOf(
            AddonConfig(
                id = "cinemeta",
                name = "Cinemeta",
                manifestUrl = "https://v3-cinemeta.strem.io/manifest.json",
                enabled = true,
                builtin = true,
            ),
            AddonConfig(
                id = "sootio",
                name = "[HS+] Sootio Direct Streams",
                manifestUrl = "https://sooti.info/%7B%22DebridServices%22%3A%5B%7B%22provider%22%3A%22httpstreaming%22%2C%22http4khdhub%22%3Atrue%2C%22httpHDHub4u%22%3Atrue%2C%22httpUHDMovies%22%3Atrue%2C%22httpMoviesDrive%22%3Atrue%2C%22httpMKVCinemas%22%3Atrue%2C%22httpMalluMv%22%3Atrue%2C%22httpCineDoze%22%3Atrue%2C%22httpVixSrc%22%3Atrue%2C%22httpMoviesMod%22%3Atrue%2C%22httpMoviesLeech%22%3Atrue%2C%22httpAnimeFlix%22%3Atrue%2C%22http111477%22%3Afalse%2C%22httpXDMovies%22%3Afalse%2C%22httpPixeldrain%22%3Atrue%2C%22httpMkvBase%22%3Atrue%2C%22httpVadapav%22%3Afalse%2C%22enableProxy%22%3Afalse%2C%22proxyUrl%22%3A%22%22%2C%22proxyPassword%22%3A%22%22%7D%5D%2C%22Languages%22%3A%5B%5D%2C%22Resolutions%22%3A%5B%221080p%22%2C%22720p%22%2C%22480p%22%5D%2C%22Scrapers%22%3A%5B%221337x%22%2C%22knaben%22%2C%22torrents-csv%22%2C%22rarbg%22%2C%22extto%22%2C%22limetorrents%22%5D%2C%22IndexerScrapers%22%3A%5B%22stremthru%22%5D%2C%22ScrapersConfigured%22%3Atrue%2C%22minSize%22%3A0%2C%22maxSize%22%3A10%2C%22ShowCatalog%22%3Atrue%2C%22ProxyApplyAll%22%3Afalse%2C%22DebridProvider%22%3A%22httpstreaming%22%7D/manifest.json",
                enabled = true,
                builtin = false,
            ),
            AddonConfig(
                id = "hdhub4u",
                name = "HDHub4u Direct Streams",
                manifestUrl = "https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json",
                enabled = true,
                builtin = false,
            ),
            AddonConfig(
                id = "penguplay",
                name = "PenguPlay Direct Streams",
                manifestUrl = "https://pengu.uk/%7B%22auth_token%22%3A%22aob9jrv4e3YEABGwmp1ouV0Fdmb9xwhsaU4tlW8KRLs%22%7D/manifest.json",
                enabled = true,
                builtin = false,
            ),
            AddonConfig(
                id = "cinefreak",
                name = "CineFreak & Bangla Tanvir",
                manifestUrl = "https://cstremio.mehedihtanvir.me/manifest.json",
                enabled = true,
                builtin = false,
            ),
            AddonConfig(
                id = "webstreamrmbg",
                name = "WebStreamr MBG",
                manifestUrl = "https://87d6a6ef6b58-webstreamrmbg.baby-beamup.club/%7B%22multi%22%3A%22on%22%2C%22hi%22%3A%22on%22%2C%22excludeResolution_2160p%22%3A%22on%22%2C%22excludeResolution_1440p%22%3A%22on%22%7D/manifest.json",
                enabled = true,
                builtin = false,
            ),
            AddonConfig(
                id = "mediafusion",
                name = "MediaFusion | ElfHosted",
                manifestUrl = "https://mediafusion.elfhosted.com/manifest.json",
                enabled = true,
                builtin = false,
            ),
        )

        val DEFAULT_FTP_SERVERS = listOf(
            "http://10.100.100.12/",
            "http://10.16.100.202/ftps10/",
            "http://146.196.48.10/",
            "http://172.16.50.7/",
            "http://146.196.48.9/",
            "https://media.ctgfun.com/",
        )
    }
}

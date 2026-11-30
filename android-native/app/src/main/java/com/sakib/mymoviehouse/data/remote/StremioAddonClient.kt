package com.sakib.mymoviehouse.data.remote

import com.sakib.mymoviehouse.data.model.AddonConfig
import com.sakib.mymoviehouse.data.model.AddonManifest
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.CatalogResponse
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.MetaResponse
import com.sakib.mymoviehouse.data.model.PlayableStream
import com.sakib.mymoviehouse.data.model.Stream
import com.sakib.mymoviehouse.data.model.StreamSourceType
import com.sakib.mymoviehouse.data.model.StreamsResponse
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Direct on-device Stremio Addon client using OkHttp + Gson.
 * Fetches manifest.json, catalogs, meta (Cinemeta), and streams directly from addon URLs.
 */
class StremioAddonClient {

    private data class CachedManifest(val manifest: AddonManifest, val timestamp: Long)

    private val manifestCache = ConcurrentHashMap<String, CachedManifest>()
    private val qualityRegex = Regex("(4K|2160p|1440p|1080p|720p|480p|360p|UHD|FHD|HD|SD)", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("(\\d+(?:\\.\\d+)?\\s*(?:GB|MB|GiB|MiB))", RegexOption.IGNORE_CASE)
    private val audioRegex = Regex("(Atmos|DDP5\\.1|EAC3|AC3|DTS-HD|DTS|TrueHD|AAC|5\\.1|7\\.1|Dual Audio|Multi Audio)", RegexOption.IGNORE_CASE)
    private val vlcPreferredRegex = Regex(
        "(\\.mkv(\\b|\\?)|\\.avi(\\b|\\?)|\\.ts(\\b|\\?)|\\bac3\\b|\\be-?ac3\\b|\\bddp\\b|\\bdd\\+|\\bdts(-hd)?\\b|\\btruehd\\b|\\bhevc\\b|\\bh\\.?265\\b|\\bx265\\b)",
        RegexOption.IGNORE_CASE
    )

    private fun baseUrlOf(manifestUrl: String): String =
        manifestUrl.trim().trimEnd('/').replace(Regex("/manifest\\.json$", RegexOption.IGNORE_CASE), "")

    suspend fun fetchManifest(addon: AddonConfig): AddonManifest? {
        val now = System.currentTimeMillis()
        manifestCache[addon.manifestUrl]?.let {
            if (now - it.timestamp < MANIFEST_TTL_MS) return it.manifest
        }
        return try {
            val manifest = HttpClients.getJson<AddonManifest>(addon.manifestUrl) ?: return null
            manifestCache[addon.manifestUrl] = CachedManifest(manifest, now)
            manifest
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchCinemetaCatalogs(): List<Catalog> = coroutineScope {
        val base = "https://v3-cinemeta.strem.io"
        val targets = listOf(
            Triple("movie", "top", "Cinemeta Top Movies"),
            Triple("series", "top", "Cinemeta Top Series"),
        )
        targets.map { (type, catId, title) ->
            async {
                try {
                    val res = HttpClients.getJson<CatalogResponse>("$base/catalog/$type/$catId.json")
                    val metas = res?.metas?.take(20).orEmpty()
                    if (metas.isEmpty()) null
                    else Catalog(
                        addonId = "cinemeta",
                        addonName = "Cinemeta",
                        id = catId,
                        type = type,
                        name = title,
                        items = metas,
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    suspend fun fetchCinemetaMeta(type: String, id: String): Meta? {
        val baseId = id.substringBefore(":")
        if (!baseId.startsWith("tt")) return null
        return try {
            val encodedId = URLEncoder.encode(baseId, StandardCharsets.UTF_8.name())
            HttpClients.getJson<MetaResponse>("https://v3-cinemeta.strem.io/meta/$type/$encodedId.json")?.meta
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchStreamsFromAddons(
        addons: List<AddonConfig>,
        type: String,
        streamId: String,
        onAddonFinished: (addonName: String, found: List<PlayableStream>) -> Unit = { _, _ -> },
    ): List<PlayableStream> = coroutineScope {
        val enabledAddons = addons.filter { it.enabled && it.id != "cinemeta" }
        val encodedId = URLEncoder.encode(streamId, StandardCharsets.UTF_8.name()).replace("%3A", ":")

        enabledAddons.map { addon ->
            async {
                val collected = try {
                    val manifest = fetchManifest(addon)
                    val base = baseUrlOf(addon.manifestUrl)
                    val supportsType = manifest?.types.isNullOrEmpty() || manifest?.types?.contains(type) == true
                    val prefixes = manifest?.idPrefixes.orEmpty()
                    val supportsPrefix = prefixes.isEmpty() || prefixes.any { streamId.startsWith(it) }

                    if (!supportsType || !supportsPrefix) {
                        emptyList()
                    } else {
                        val url = "$base/stream/$type/$encodedId.json"
                        val resp = HttpClients.getJson<StreamsResponse>(url)
                        resp?.streams.orEmpty().mapNotNull { toPlayableStream(it, addon.name) }
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                onAddonFinished(addon.name, collected)
                collected
            }
        }.awaitAll().flatten()
    }

    fun toPlayableStream(stream: Stream, fallbackAddonName: String): PlayableStream? {
        val url = stream.url?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: stream.externalUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: return null

        val combined = listOfNotNull(
            stream.name,
            stream.title,
            stream.description,
            stream.codec,
            stream.sound,
            stream.behaviorHints?.filename,
            stream.behaviorHints?.audioCodec,
            stream.behaviorHints?.audio,
            url,
        ).joinToString(" ")

        val isHls = url.contains(".m3u8", ignoreCase = true)
        val preferLibVlc = !isHls && (
            stream.behaviorHints?.notWebReady == true ||
                vlcPreferredRegex.containsMatchIn(combined)
            )

        val qualityBadge = (stream.quality?.takeIf { it.isNotBlank() }
            ?: qualityRegex.find(combined)?.value
            ?: "HD").uppercase()

        val sizeBadge = stream.size?.takeIf { it.isNotBlank() }
            ?: sizeRegex.find(combined)?.value?.uppercase()

        val audioBadge = stream.sound?.takeIf { it.isNotBlank() }
            ?: audioRegex.find(combined)?.value

        val serverLabel = (stream.serverName
            ?: stream.addonName
            ?: stream.name?.lineSequence()?.firstOrNull()
            ?: fallbackAddonName)
            .replace("[CloudStream]", "", ignoreCase = true)
            .trim()
            .ifBlank { fallbackAddonName }

        val detailsLine = listOfNotNull(
            stream.title?.lineSequence()?.map { it.trim() }?.filter { it.isNotBlank() }?.joinToString(" • "),
            stream.description?.trim()?.takeIf { it.isNotBlank() },
        ).joinToString(" • ").ifBlank {
            stream.behaviorHints?.filename ?: url
        }

        return PlayableStream(
            url = url,
            headers = stream.behaviorHints?.proxyHeaders?.request.orEmpty(),
            preferLibVlc = preferLibVlc,
            isHls = isHls,
            serverLabel = serverLabel,
            qualityBadge = qualityBadge,
            sizeBadge = sizeBadge,
            audioBadge = audioBadge,
            detailsLine = detailsLine,
            sourceType = StreamSourceType.STREMIO_ADDON,
        )
    }

    companion object {
        private const val MANIFEST_TTL_MS = 6L * 60L * 60L * 1000L
    }
}

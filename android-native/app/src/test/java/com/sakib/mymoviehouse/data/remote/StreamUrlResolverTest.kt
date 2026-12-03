package com.sakib.mymoviehouse.data.remote

import com.sakib.mymoviehouse.data.model.AddonManifest
import com.sakib.mymoviehouse.data.model.BehaviorHints
import com.sakib.mymoviehouse.data.model.Stream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlResolverTest {

    @Test
    fun `resolve keeps direct HTTP, embed, torrent infoHash, and ytId sources with copyable links`() {
        val direct = Stream(
            url = "https://cdn.example.com/movie-1080p.mp4",
            name = "Direct CDN",
            title = "1080p Dual Audio",
            addonId = "moviebox-tui",
            addonName = "MovieBox",
            behaviorHints = BehaviorHints(videoSize = 2_147_483_648L),
        )
        val embed = Stream(
            externalUrl = "https://vidsrc.example.com/embed/123",
            name = "VidSrc Embed",
            addonId = "webstreamr",
            addonName = "WebStreamr",
        )
        val torrent = Stream(
            infoHash = "0123456789abcdef0123456789abcdef01234567",
            title = "Inception 2010 1080p BluRay",
            addonId = "torrentio",
            addonName = "Torrentio",
        )
        val youtube = Stream(
            ytId = "YoHD9XEInc0",
            title = "YouTube Featurette",
            addonId = "yt-addon",
            addonName = "YT Addon",
        )

        val resolved = listOfNotNull(
            StreamUrlResolver.resolve(direct),
            StreamUrlResolver.resolve(embed),
            StreamUrlResolver.resolve(torrent),
            StreamUrlResolver.resolve(youtube),
        )

        assertEquals(4, resolved.size)

        val rDirect = resolved[0]
        assertTrue(rDirect.isPlayable)
        assertTrue(rDirect.isDownloadable)
        assertEquals("2.00 GB", rDirect.sizeBadge)
        assertEquals("https://cdn.example.com/movie-1080p.mp4", rDirect.copyableLink)

        val rEmbed = resolved[1]
        assertTrue(rEmbed.isPlayable)
        assertTrue(rEmbed.isEmbed)
        assertFalse(rEmbed.isDownloadable)
        assertEquals("https://vidsrc.example.com/embed/123", rEmbed.copyableLink)

        val rTorrent = resolved[2]
        assertFalse(rTorrent.isPlayable)
        assertFalse(rTorrent.isDownloadable)
        assertNotNull(rTorrent.disabledReason)
        assertTrue(rTorrent.copyableLink.orEmpty().startsWith("magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567"))

        val rYoutube = resolved[3]
        assertFalse(rYoutube.isPlayable)
        assertFalse(rYoutube.isDownloadable)
        assertEquals("https://www.youtube.com/watch?v=YoHD9XEInc0", rYoutube.copyableLink)

        val sorted = StreamUrlResolver.sortStreamsForResourceBox(resolved)
        assertEquals(4, sorted.size)
        assertTrue(sorted.first().isPlayable)
        assertFalse(sorted.last().isPlayable)
    }

    @Test
    fun `sortStreamsForResourceBox preserves identical URLs from distinct addons`() {
        val s1 = StreamUrlResolver.resolve(
            Stream(url = "https://mirror.example.com/video.mp4", addonId = "addon-a", addonName = "Addon A")
        )!!
        val s2 = StreamUrlResolver.resolve(
            Stream(url = "https://mirror.example.com/video.mp4", addonId = "addon-b", addonName = "Addon B")
        )!!

        val sorted = StreamUrlResolver.sortStreamsForResourceBox(listOf(s1, s2))
        assertEquals(2, sorted.size)
    }

    @Test
    fun `manifest extracts per-resource types and idPrefixes`() {
        val manifest = AddonManifest(
            id = "test.addon",
            types = listOf("movie"),
            resources = listOf(
                mapOf(
                    "name" to "stream",
                    "types" to listOf("movie", "series"),
                    "idPrefixes" to listOf("tt", "tmdb:"),
                )
            ),
        )
        assertTrue(manifest.supportsResource("stream"))
        assertEquals(listOf("movie", "series"), manifest.typesForResource("stream"))
        assertEquals(listOf("tt", "tmdb:"), manifest.idPrefixesForResource("stream"))
    }
}

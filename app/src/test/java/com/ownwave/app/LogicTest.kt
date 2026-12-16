package com.ownwave.app

import com.ownwave.app.data.LyricLine
import com.ownwave.app.data.LyricsRepository
import com.ownwave.app.ui.screens.currentLineIndex
import com.ownwave.app.update.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import com.ownwave.app.data.Library
import com.ownwave.app.data.PlaylistImporter
import com.ownwave.app.data.RemotePlaylist
import com.ownwave.app.data.RemoteTrack
import com.ownwave.app.data.Song
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun song(id: Long, title: String, artist: String, dur: Long = 200_000) =
        Song(id, title, artist, "Album", 1, dur, 1, 2020, 0)

    @Test fun parsesSpotifyLinks() {
        assertEquals("playlist" to "37i9dQZF1DXcBWIGoYBM5M",
            PlaylistImporter.parseSpotifyLink("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc123"))
        assertEquals("album" to "4aawyAB9vmqN3uQ7FjRGTy",
            PlaylistImporter.parseSpotifyLink("Check this https://open.spotify.com/intl-de/album/4aawyAB9vmqN3uQ7FjRGTy"))
        assertEquals("playlist" to "37i9dQZF1DXcBWIGoYBM5M", PlaylistImporter.parseSpotifyLink("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"))
        assertNull(PlaylistImporter.parseSpotifyLink("https://example.com/playlist/xyz"))
    }

    private val entity = """{"name":"Road Trip","trackList":[
        {"title":"Blinding Lights","subtitle":"The Weeknd","duration":200040},
        {"title":"Levitating (feat. DaBaby)","subtitle":"Dua Lipa,\u00a0DaBaby","duration":203064}]}"""

    @Test fun parsesAllEmbedFormats() {
        val b64 = java.util.Base64.getEncoder().encodeToString(entity.toByteArray())
        val state = java.util.Base64.getEncoder().encodeToString(("{\"data\":{\"entity\":" + entity + "}}").toByteArray())
        val next = "{\"props\":{\"pageProps\":{\"state\":{\"data\":{\"entity\":" + entity + "}}}}}"
        listOf(
            "<html><body><script id=\"resource\" type=\"application/json\">$b64</script></body></html>",
            "<html><body><script id=\"initial-state\" type=\"text/plain\">$state</script></body></html>",
            "<html><body><script src=\"x.js\"></script><script id=\"__NEXT_DATA__\" type=\"application/json\">$next</script></body></html>",
        ).forEach { html ->
            val p = PlaylistImporter.parseEmbed(html)!!
            assertEquals("Road Trip", p.name)
            assertEquals(2, p.tracks.size)
            assertEquals("Dua Lipa, DaBaby", p.tracks[1].artist)
        }
    }

    @Test fun matchesLocalSongs() {
        val lib = Library(listOf(
            song(1, "Blinding Lights", "The Weeknd"),
            song(2, "Levitating", "Dua Lipa"),
            song(3, "Halo", "Beyoncé"),
            song(4, "Halo", "Starset"),
        ), loaded = true)
        val importer = PlaylistImporter(okhttp3.OkHttpClient())
        val remote = RemotePlaylist("Mix", listOf(
            RemoteTrack("Blinding Lights - 2020 Remaster", "The Weeknd", 200_000),
            RemoteTrack("Levitating (feat. DaBaby)", "Dua Lipa, DaBaby", 203_000),
            RemoteTrack("Halo", "Beyonce", 0),
            RemoteTrack("Not Here", "Nobody", 0),
        ))
        val r = importer.match(remote, lib)
        assertEquals(listOf(1L, 2L, 3L), r.matched.map { it.id })
        assertEquals(listOf("Not Here"), r.missing.map { it.title })

        val text = importer.parseText("1. The Weeknd - Blinding Lights\nHalo by Starset\n\n")
        assertEquals(listOf(1L, 4L), importer.match(text, lib).matched.map { it.id })
    }

    @Test fun versionComparison() {
        assertTrue(UpdateManager.isNewer("1.1.0", "1.0.0"))
        assertTrue(UpdateManager.isNewer("1.10.0", "1.9.3"))
        assertTrue(UpdateManager.isNewer("2.0", "1.9.9"))
        assertFalse(UpdateManager.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateManager.isNewer("1.0.0", "1.0.1"))
        assertFalse(UpdateManager.isNewer("1.0", "1.0.0"))
    }

    @Test fun parsesLrc() {
        val lines = LyricsRepository.parseLrc(
            """
            [ar:Someone]
            [00:12.34]First line
            [00:05.5]Earlier line
            [01:02.123][01:30.00]Chorus
            [00:20.00]
            """.trimIndent()
        )
        assertEquals(
            listOf(
                LyricLine(5_500, "Earlier line"), LyricLine(12_340, "First line"), LyricLine(20_000, ""),
                LyricLine(62_123, "Chorus"), LyricLine(90_000, "Chorus"),
            ),
            lines
        )
    }

    @Test fun parsesWordTimings() {
        val l = LyricsRepository.parseLrc("[00:10.00]<00:10.00>Hold <00:10.50>on, <00:11.20>hold <00:11.60>on\n[00:13.00]Next line")
        assertEquals("Hold on, hold on", l[0].text)
        assertEquals(listOf(10_000L, 10_500L, 11_200L, 11_600L), l[0].words.map { it.startMs })
        val words = LyricsRepository.timedWords(l, 0)
        assertEquals(listOf("Hold", "on,", "hold", "on"), words.map { it.text })
        assertEquals(13_000L, words.last().endMs) // last word runs to the next line
    }

    @Test fun estimatesWordTimings() {
        val l = listOf(LyricLine(1_000, "a bb cccc"), LyricLine(60_000, "after a long pause"))
        val w = LyricsRepository.timedWords(l, 0)
        assertEquals(3, w.size)
        assertEquals(1_000L, w[0].startMs)
        assertTrue("words follow each other", w.zipWithNext().all { (a, b) -> a.endMs <= b.startMs + 1 })
        assertTrue("longer words take longer", (w[2].endMs - w[2].startMs) > (w[0].endMs - w[0].startMs))
        assertTrue("a long pause isn't stretched over", w.last().endMs < 5_000)
    }

    @Test fun radioStartsWithSeedAndPrefersSameArtist() {
        val songs = (1..40L).map { song(it, "Song $it", if (it % 4 == 0L) "Kairo" else "Other $it") }
        val lib = Library(songs, loaded = true)
        val seed = songs[3] // Kairo
        val radio = com.ownwave.app.data.Smart.radio(seed, lib)
        assertEquals(seed.id, radio.first().id)
        assertEquals(radio.size, radio.distinctBy { it.id }.size)
        assertTrue(radio.take(15).count { it.artist == "Kairo" } >= 3)
    }

    @Test fun findsDuplicates() {
        val lib = Library(listOf(
            song(1, "Halo", "Beyoncé", 261_000), song(2, "Halo (Remastered)", "Beyonce", 262_000),
            song(3, "Halo", "Beyoncé", 330_000), song(4, "Other", "X"),
        ), loaded = true)
        val d = com.ownwave.app.data.Smart.duplicates(lib)
        assertEquals(1, d.size)
        assertEquals(setOf(1L, 2L), d[0].map { it.id }.toSet())
    }

    @Test fun findsCurrentLine() {
        val lines = listOf(LyricLine(1000, "a"), LyricLine(5000, "b"), LyricLine(9000, "c"))
        assertEquals(-1, currentLineIndex(lines, 0))
        assertEquals(0, currentLineIndex(lines, 1000))
        assertEquals(1, currentLineIndex(lines, 6000))
        assertEquals(2, currentLineIndex(lines, 100_000))
    }
}

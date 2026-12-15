package com.ownwave.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.Normalizer

data class RemoteTrack(val title: String, val artist: String, val durationMs: Long)
data class RemotePlaylist(val name: String, val tracks: List<RemoteTrack>)

data class ImportResult(
    val name: String,
    val matched: List<Song>,
    val missing: List<RemoteTrack>,
)

/**
 * Reads a public Spotify playlist/album (just the song names, from Spotify's public embed page)
 * and rebuilds it from the music already on this phone. Nothing is downloaded from Spotify.
 */
class PlaylistImporter(private val client: OkHttpClient) {

    class ImportException(message: String) : Exception(message)

    suspend fun fetchSpotify(link: String): RemotePlaylist = withContext(Dispatchers.IO) {
        val (type, id) = parseSpotifyLink(link)
            ?: throw ImportException("That doesn't look like a Spotify playlist or album link.")
        val html = try {
            client.newCall(
                Request.Builder().url("https://open.spotify.com/embed/$type/$id")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
                    .build()
            ).execute().use { r ->
                if (r.code == 404) throw ImportException("Spotify couldn't find that $type. Is it public?")
                if (!r.isSuccessful) throw ImportException("Spotify returned an error (${r.code}). Try again later.")
                r.body?.string().orEmpty()
            }
        } catch (e: ImportException) { throw e } catch (e: Exception) {
            throw ImportException("Couldn't reach Spotify. Check your internet connection.")
        }
        parseEmbed(html) ?: throw ImportException("Couldn't read this playlist. Make sure it's public.")
    }

    /** Accepts lines like "Artist - Title", "Title by Artist" or just "Title". */
    fun parseText(text: String): RemotePlaylist = RemotePlaylist(
        "Imported playlist",
        text.lineSequence().map { it.trim().trimStart('-', '•', '*', ' ').replace(Regex("^\\d+[.)]\\s*"), "") }
            .filter { it.isNotBlank() }
            .map { line ->
                when {
                    " - " in line -> RemoteTrack(line.substringAfter(" - ").trim(), line.substringBefore(" - ").trim(), 0)
                    " by " in line.lowercase() -> {
                        val i = line.lowercase().lastIndexOf(" by ")
                        RemoteTrack(line.substring(0, i).trim(), line.substring(i + 4).trim(), 0)
                    }
                    else -> RemoteTrack(line, "", 0)
                }
            }.toList()
    )

    fun match(remote: RemotePlaylist, library: Library): ImportResult {
        val byTitle = library.songs.groupBy { normTitle(it.title) }
        val matched = ArrayList<Song>()
        val missing = ArrayList<RemoteTrack>()
        for (t in remote.tracks) {
            val key = normTitle(t.title)
            val artists = splitArtists(t.artist)
            fun artistOk(s: Song) = artists.isEmpty() || artists.any { a -> a in norm(s.artist) || norm(s.artist) in a }
            fun durationOk(s: Song) = t.durationMs <= 0 || kotlin.math.abs(s.durationMs - t.durationMs) < 6000

            val exact = byTitle[key].orEmpty()
            val pick = exact.firstOrNull { artistOk(it) }
                ?: exact.singleOrNull()?.takeIf { durationOk(it) && t.durationMs > 0 }
                ?: if (key.length >= 4) library.songs.firstOrNull { s ->
                    val st = normTitle(s.title)
                    (st.startsWith(key) || key.startsWith(st)) && st.length >= 4 && artistOk(s) && artists.isNotEmpty()
                } else null
            if (pick != null && pick !in matched) matched += pick else if (pick == null) missing += t
        }
        return ImportResult(remote.name, matched, missing)
    }

    companion object {
        private val linkRegex = Regex("""(?:spotify:|open\.spotify\.com/(?:intl-[a-z-]+/)?(?:embed/)?)(playlist|album)[:/]([A-Za-z0-9]{10,})""")

        fun parseSpotifyLink(link: String): Pair<String, String>? =
            linkRegex.find(link.trim())?.destructured?.let { (type, id) -> type to id }

        private val scriptRegex = Regex("""<script([^>]*)>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)

        /** Spotify has shipped the data in three different script tags over time; try all. */
        fun parseEmbed(html: String): RemotePlaylist? {
            for (m in scriptRegex.findAll(html)) {
                val attrs = m.groupValues[1]
                val body = m.groupValues[2].trim()
                val entity = runCatching {
                    when {
                        "\"resource\"" in attrs -> JSONObject(decodeB64(body))
                        "\"initial-state\"" in attrs -> JSONObject(decodeB64(body)).getJSONObject("data").getJSONObject("entity")
                        "\"__NEXT_DATA__\"" in attrs -> JSONObject(body).getJSONObject("props").getJSONObject("pageProps")
                            .getJSONObject("state").getJSONObject("data").getJSONObject("entity")
                        else -> null
                    }
                }.getOrNull() ?: continue
                val list = entity.optJSONArray("trackList") ?: continue
                val tracks = (0 until list.length()).map { list.getJSONObject(it) }.map { t ->
                    val artist = t.optJSONArray("artists")?.let { arr ->
                        (0 until arr.length()).joinToString(", ") { arr.getJSONObject(it).optString("name") }
                    }?.takeIf { it.isNotBlank() } ?: t.optString("subtitle")
                    RemoteTrack(t.optString("title"), artist.replace(' ', ' '), t.optLong("duration"))
                }.filter { it.title.isNotBlank() }
                return RemotePlaylist(entity.optString("name").ifBlank { entity.optString("title", "Spotify playlist") }, tracks)
            }
            return null
        }

        private fun decodeB64(s: String) = String(java.util.Base64.getMimeDecoder().decode(s))

        fun norm(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .replace("&", " and ")
                .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                .trim().replace(Regex("\\s+"), " ")

        /** Drops "(feat. X)", "[Remastered]", " - Radio Edit" etc. so versions still match. */
        fun normTitle(s: String): String = norm(
            s.replace(Regex("\\s*[(\\[][^)\\]]*[)\\]]"), "")
                .replace(Regex("\\s+-\\s+.*(remaster|version|edit|mix|live|mono|stereo|from|feat).*$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+(feat\\.?|ft\\.?|featuring)\\s+.*$", RegexOption.IGNORE_CASE), "")
        )

        private fun splitArtists(s: String): List<String> =
            s.split(',', '&', ';', '/').flatMap { it.split(Regex("\\s+(feat\\.?|ft\\.?|x|and)\\s+", RegexOption.IGNORE_CASE)) }
                .map { norm(it) }.filter { it.isNotBlank() }
    }
}

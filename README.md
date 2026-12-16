# Own Wave

A fast, good-looking offline music player for Android, built with Kotlin, Jetpack Compose and Media3.

| Home | Now playing | Lyrics | Playlist |
|---|---|---|---|
| ![](docs/screenshots/02_home.png) | ![](docs/screenshots/03_now_playing.png) | ![](docs/screenshots/15_lyrics.png) | ![](docs/screenshots/14_playlist.png) |

## Features

- **Scans the music on your phone** automatically (MediaStore), and picks up new songs as they appear.
- **Cover art**: uses the art embedded in your files; if a song has none, it finds it online with the free
  iTunes Search API (and Deezer as a fallback). Lookups are cached, and can be turned off in Settings.
- Home with quick picks, *On repeat*, *Recently added* and *Your artists*; Search; Library (songs, albums, artists);
  album and artist pages; **Liked Songs**.
- **Daily mixes** ("Made for you") built from what you play most, plus a "Rediscover" row.
- **Dark design in the style of big streaming apps**: #121212 background with cover-art colours, a full-width bottom
  bar, a cover-tinted mini player and gradient album/playlist headers (Plus Jakarta Sans).
- **Lyrics widget** for the home screen (resizable), **delete songs** from the phone, and **custom covers** for albums
  and playlists picked from your gallery.
- **Rearrange and remove songs**: hold a song in a playlist, Liked Songs or the queue to drag it; swipe left to remove
  it, with Undo.
- **Import from Spotify**: paste a public playlist/album link (or a plain "Artist - Title" list) and Own Wave builds
  the playlist from songs already on your phone. The songs you're missing stay listed on the playlist (with a search
  button each) and are added automatically once they're on your phone. It doesn't download music from
  Spotify: that music is copy-protected.
- **All Songs** view, **multi-select** (long-press songs), **Folders** tab, and an **equalizer** with bass boost.
- **Playlists**: create, rename, delete; add single songs or whole albums/artists; cover mosaics.
- **Synced lyrics** from the free [LRCLIB](https://lrclib.net) API: live line under the controls and a
  full-screen view that follows the song (tap a line to jump there). Cached for offline use.
- **2.0**: Your Stats, song radio, speed & pitch, lyric cards, smart playlists, theme colours (or match the cover),
  hidden folders, duplicate finder, backup & restore, Quick Settings tile, app shortcuts and instant start-up.
- **Karaoke lyrics** (word-by-word highlighting) and a **moving, blurred cover background** behind the player.
- **Sleep timer** (5–90 minutes or end of song) with a gentle fade-out.
- Library sorting (title, artist, recently added, most played, year).
- Full-screen player whose colors follow the album art; swipe the art to skip, swipe down to close; queue with
  remove/jump; shuffle and repeat.
- Background playback with notification and lock-screen controls, headphone-unplug pause, audio focus.
- Remembers your queue and position between launches.
- **Updates from GitHub**: on launch (and from Settings → Check for updates) the app checks this repository's
  latest release, downloads the APK and opens the installer.

## Install

Download the latest `OwnWave-vX.Y.Z.apk` from [Releases](https://github.com/DG-925/OwnWave/releases/latest)
and open it on your phone (allow "install unknown apps" for your browser/files app when asked). Android 8.0+.

## Releasing a new version

1. Bump `appVersionCode` and `appVersionName` in `app/build.gradle.kts` (and update the notes in
   `.github/workflows/release.yml`).
2. Commit and push. The **Release** GitHub Action sees the new version, builds the signed APK and publishes
   release `v<version>`. Installed apps will offer the update.

Updates only install over the old app if every release is signed with the same key, which is kept out of
this public repository. One-time setup for the Action, under *Settings → Secrets and variables → Actions*:

- `OWNWAVE_KEYSTORE_B64`: the key file, base64-encoded (`base64 -w0 ownwave-release.jks`)
- `OWNWAVE_KEY_PASSWORD`: its password

To build signed releases locally, put `ownwave-release.jks` and `keystore.properties` in `keystore/`
(both are git-ignored). Without them, release builds fall back to the debug key.

## Building locally

```bash
./gradlew assembleRelease          # APK at app/build/outputs/apk/release/
./gradlew recordRoborazziDebug     # regenerates docs/screenshots (rendered on the JVM)
```

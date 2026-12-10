# Subsonic port — spike

This repository is a fork of [Myspoti](https://github.com/kota-zo/myspoti) (GPL-3.0) whose Spotify
backend has been replaced by a **Subsonic/OpenSubsonic** backend for Jellyfin/Navidrome.

> **Licence**: this fork stays under **GPL-3.0**. It keeps `LICENSE`, the copyright headers and the
> original notice. Any distribution must provide the complete corresponding source under GPL-3.0,
> keep those notices and credit Myspoti. See `AGENTS.md`.

## What the spike does

| Surface | State |
|---|---|
| Start-up without a Spotify login | Yes: `SonoraRuntime.startSubsonic(...)`, the WebView is never started |
| Server configuration | Yes: native screen on first launch + a dialog from Settings / the profile menu |
| Authentication | Subsonic token `u`/`t = md5(password + salt)`/`s`, or an OpenSubsonic API key (`apiKey`) when the server advertises it; credentials encrypted (Keystore) |
| Profile menu | Yes: Settings / Server / About (no Spotify entries, no "Log out") |
| Settings | Yes: server, playback, downloads, appearance, about |
| Home filters | Hidden while the account only has music (All/Music returned the same feed); the row returns with podcasts/audiobooks |
| Onboarding | Yes, **one single sequence**: Subsonic server (step 1) → look (Immersive/Classic) → storage → companion → permissions |
| Profile menu | Yes, Classic and Immersive: Settings / Server / About |
| Audio output | Yes: the local "This phone"; no Connect list and no Spotify quality probe |
| Look | Yes: **Immersive by default** (the README's look); Classic in Settings → Display and language → Look |
| Home | Yes: quick tiles (playlists/albums + Liked Songs) then new releases, often played, playlists |
| Search | Yes: `search3` (tracks/albums/artists) + filtered playlists + genres for "Browse all" |
| Library | Yes: artists, albums, playlists, server paging |
| Album | Yes: `getAlbum`, gradient, track list, "More like this" (`getSimilarSongs2`) |
| Artist | Yes: `getArtist`, albums, `getTopSongs`, biography/similar (`getArtistInfo2`) |
| Genres | Yes: albums (`getAlbumList2?type=byGenre`) and tracks (`getSongsByGenre`) |
| Radio / discovery | Yes: `getSimilarSongs2` for autoplay, "For you" (`getRandomSongs`), recently played |
| Ratings | Yes: `setRating` (0..5), `userRating` in `Track` |
| ReplayGain / EQ | Yes: OpenSubsonic `replayGain`, equalizer, skip-silence and album gain |
| Server extras | Yes: bookmarks, shares, scan (`getScanStatus`/`startScan`), now playing, avatar |
| Platform | Yes: Android Auto/Automotive, widget (shuffle), Quick Settings tile |
| Playback & MediaSession | Yes: ExoPlayer (audio focus, noisy, network wake lock) + `PlaybackService` (`MediaSession`, notification, lock screen, headset buttons) |
| Queue persistence & scrobble | Yes: `savePlayQueue` / `getPlayQueue` + `scrobble` (`nowPlaying` and `submission=true` at 50% / 4 min) |
| Playlists (CRUD) | Yes: play, create (`createPlaylist`), rename/description (`updatePlaylist`), add/remove tracks (`songIdToAdd`/`songIndexToRemove`), delete (`deletePlaylist`) |
| Artist | Yes: `getArtist`, `getTopSongs`, `getArtistInfo2` (biography, images, similar artists) |
| Lyrics | Yes: OpenSubsonic `getLyricsBySongId` (synced or plain) + `getLyrics` fallback + LRCLIB fallback |
| Downloads / offline | Yes: the server serves the file itself (`stream`, original or transcoded), `OfflineDownloader` queue + WorkManager (progress notification), encrypted files, HTTP `Range` resume, quota (8 GB / 500 MB free), Wi-Fi only; offline, only downloaded tracks play (banner + message for the others) |
| Storage | Yes: downloads (count/size), cache + clear, free space, remove all |
| Sharing | Yes: the native Android share sheet (`title — artist`), no Spotify Code and no `open.spotify.com` link |
| Podcasts, Connect, Jam, Blends, Canvas, Genius, extensions, ads/DRM | **Disabled / stubbed / removed** |

The player is a plain `ExoPlayer` in the `:api-subsonic` module; there is no WebView, no Widevine
DRM and no ad blocking anymore.

Verified on a real device: **OnePlus CPH2207, Android 13**, over wireless ADB and `adb reverse` to
Navidrome. Home, profile, Settings, album, playback, the player and the local output sheet work
without a crash. Downloads (queue + WorkManager), restart recovery, offline playback (server out of
reach), the "Offline" banner and the Storage screen were verified too. Podcasts/audiobooks are
disabled (`Features.PODCASTS = false`) and a URL without a scheme is normalised to `http://`.

## Porting architecture

- `api-subsonic/`: the backend's Android module.
  - `SubsonicApi` implements `SonoraApi` (the contract all of Myspoti's UI already uses).
  - `SubsonicClient`: OkHttp + JSON, Subsonic auth `u/t/s` (token, no password in the URL).
  - `SubsonicBackend`: `Home`, `Search`, `Catalog`, `Library`, `Playlists`, `Users` + stubs.
  - `SubsonicPlayer`: `com.adlen.sonora.api.Player` on top of Media3 `ExoPlayer`.
- `SonoraRuntime`: adds `startSubsonic(...)` and `isSubsonic`; `api` returns the Subsonic backend
  when it is active, Spotify otherwise.
- `Graph.init`: starts Subsonic in place of the Web Player.
- `MainActivity`: skips the WebView login in Subsonic mode.
- `SongPlayer`: in Subsonic mode, only wires the `player.state` / `player.queue` flows (no Connect,
  ads, DRM, Spotify watchers).
- `AndroidManifest.xml`: `usesCleartextTraffic="true"` for an HTTP LAN server.

Internal URIs keep the `spotify:track:<id>` / `spotify:album:<id>` shape: they are opaque
identifiers for Myspoti's UI. A later cleanup can move them to `subsonic:...`.

## Running

```bash
printf 'sdk.dir=/home/adlen/android-sdk\n' > local.properties
JAVA_HOME=/home/adlen/tools/jdk-17.0.20.1+1 ./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.adlen.sonora.dev/com.adlen.sonora.MainActivity
```

The server is configured in the app:

1. On first launch the **"Connect to your server"** screen asks for the URL, the user and the
   password.
2. **Connect** sends a `ping`, saves into the `subsonic` SharedPreferences and reloads the app.
3. To change server later: **Settings → cloud icon** (top right) or **profile menu → Server**.

Authentication uses the Subsonic token (`u`, `t = md5(password + salt)`, `s`), so the password never
appears in URLs. The client lives in `api-subsonic/src/main/kotlin/app/myspoti/subsonic/`;
`SubsonicSettings` keeps the configuration.

Example URLs:

- Jellyfin + Subfin: `http://<host>:8096` (API at the root; `/subfin/` = device manager)
- Navidrome: `http://<host>:4533/`
- Android emulator to the host: `http://10.0.2.2:4533/`

## Next steps (for a real port)

1. ~~Server setup screen + token auth~~ ✅ (M1).
2. Replace/remove the Spotify-only screens and code (Connect, Jam, Blends, podcasts, Canvas, Genius,
   extensions, ads, DRM) — the extensions were removed from the fork.
3. MediaSession + notification + background playback (the spike only had an in-process ExoPlayer).
4. Playlist CRUD, favourites, downloads/offline. ✅ (M4/M5)
5. Rename the package and remove every Spotify brand/asset before distribution.
6. Tests: Subsonic contracts, mapping, player, main screens.

## Screenshots

> The screenshots show the **Immersive** look (the README's) with the test library. The look is
> changed in **Settings → Display and language → Look**.

| Home | Search | Library |
|:---:|:---:|:---:|
| ![](docs/screenshots/subsonic-spike/home.png) | ![](docs/screenshots/subsonic-spike/search.png) | ![](docs/screenshots/subsonic-spike/library.png) |

| Album | Player |
|:---:|:---:|
| ![](docs/screenshots/subsonic-spike/album.png) | ![](docs/screenshots/subsonic-spike/player.png) |

| Album | Player | Output |
|:---:|:---:|:---:|
| ![](docs/screenshots/subsonic-spike/album.png) | ![](docs/screenshots/subsonic-spike/player.png) | ![](docs/screenshots/subsonic-spike/devices.png) |

| Onboarding server | Onboarding look | Onboarding permissions |
|:---:|:---:|:---:|
| ![](docs/screenshots/subsonic-spike/onboarding-server.png) | ![](docs/screenshots/subsonic-spike/onboarding-look.png) | ![](docs/screenshots/subsonic-spike/onboarding-permissions.png) |

| Setup | Server dialog | Settings |
|:---:|:---:|:---:|
| ![](docs/screenshots/subsonic-spike/setup.png) | ![](docs/screenshots/subsonic-spike/server-dialog.png) | ![](docs/screenshots/subsonic-spike/settings.png) |

| Profile menu |
|:---:|
| ![](docs/screenshots/subsonic-spike/profile.png) |

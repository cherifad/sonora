# Navidrome compatibility (Subsonic API)

Review of the client against Navidrome's developer documentation
([`subsonic-api.md`](https://github.com/navidrome/website/blob/master/content/en/docs/developers/subsonic-api.md),
[`adding-apps.md`](https://github.com/navidrome/website/blob/master/content/en/docs/developers/adding-apps.md)),
tested against Navidrome **0.64.2** (without ffmpeg) on `10.0.2.2:4533`.

## API endpoints used

| Endpoint | Use | State |
|---|---|---|
| `ping` | connection test (onboarding) | ✅ |
| `getAlbumList2` | home (`newest`, `frequent`, `recent`), library (`alphabeticalByName`) | ✅ supported types |
| `getArtists` | artist index (index → artists) | ✅ |
| `getArtist`, `getAlbum`, `getSong` | pages | ✅ |
| `getTopSongs`, `getArtistInfo2` | biography and popular tracks | ✅ (degraded: without Last.fm the answer is empty) |
| `search3` | search | ✅ plain queries, no Lucene |
| `getPlaylist`, `createPlaylist`, `updatePlaylist`, `deletePlaylist` | playlists | ✅ |
| `getStarred2`, `star`, `unstar` | favourites | ✅ |
| `getGenres` | genres | ✅ |
| `getAlbumList2?type=byGenre`, `getSongsByGenre` | genre pages (albums + tracks) | ✅ |
| `getRandomSongs`, `getSimilarSongs2` | "For you", radio and "More like this" | ✅ |
| `setRating` | ratings 0..5 (`userRating` when reading) | ✅ |
| `getOpenSubsonicExtensions` | capability probe (once per session) | ✅ |
| `getBookmarks`, `createBookmark`, `deleteBookmark` | bookmarks | ✅ |
| `getShares`, `createShare`, `deleteShare` | share links (copied from the track page) | ✅ |
| `getScanStatus`, `startScan` | scan status and "Scan now" in Settings | ✅ |
| `getNowPlaying`, `getAvatar` | the server's now playing, the account avatar | ✅ |
| `replayGain` field | normalisation (track or album, capped by the peak) | ✅ |
| `getLyricsBySongId`, `getLyrics` | lyrics | ✅ OpenSubsonic first, then fallback |
| `stream` (+ `format`, `maxBitRate`) | playback and downloads | ✅ |
| `getCoverArt` | artwork | ✅ |
| `scrobble` | "now playing" and the listen | ✅ `submission=false` then `true` |
| `savePlayQueue`, `getPlayQueue` | queue kept on the server | ✅ |

## Navidrome specifics taken into account

- **IDs are strings** (MD5/UUID): they are never converted to an integer; the app derives a row
  `Int` from the string's hash (`stableId`), not from the server ID.
- **`scrobble`**: Navidrome counts a listen only on `submission=true`. The app sends
  `submission=false` at the start, then `true` at `min(duration/2, 4 min)`.
- **`getPlayQueue.current`** is a string, not an integer: read with `optString`.
- **`search3`**: the app only sends plain queries (no Lucene syntax).
- **`getIndexes` / `getMusicDirectory`**: unused (Navidrome only simulates a tree).
- **`getTopSongs` / `getArtistInfo2`**: need Last.fm; the calls go through `callOptional` (a refused
  endpoint is remembered) and fall back to the artist's albums / an empty biography, so no visible
  error.
- **Downloads**: `stream` with `format`/`maxBitRate` according to the quality; when the server
  cannot transcode (no ffmpeg), the app **falls back to the original file** — verified on the test
  Navidrome.
- **Multiple libraries**: everything the user can see is listed; there is no "music folder"
  selector.

## Known gaps (not blockers)

- **API-key authentication**: implemented when the server advertises `apiKeyAuthentication` (an
  optional field on the server screen); the `u`/`t`/`s` token remains the default.
- **`getOpenSubsonicExtensions`**: capability probe at start-up, cached and reset when the server
  changes.
- **`getMusicFolders`**: unused (everything is merged); a library selector remains to be done for
  servers with several folders.
- **Multiple libraries**: no "music folder" selector.

## Navidrome's client catalogue

The app can be submitted to the [catalogue](https://www.navidrome.org/apps/) once the repository is
public: it needs either an open-source repository with **≥ 15 stars**, or a store listing; the
screenshots must be WebP (≤ 1200 px). Do it at publication time (M6/M7).

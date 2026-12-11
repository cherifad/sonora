# PLAN — Sonora: finish the Subsonic client, retire the fork's names

This file is the single source of truth for the work. Every task is a checkbox; every
completed task gets a line in the **Progress log** at the bottom with its commit. Work
happens on `develop` (see `AGENTS.md`); `main` only receives release-ready merges.

Legend: `[ ]` todo · `[~]` in progress · `[x]` done · `[!]` blocked (note why)

---

## Goal

1. Finish the Subsonic/OpenSubsonic client so no visible path dead-ends and large libraries
   behave.
2. Add the features that make it a real daily client (discovery, ReplayGain, offline sync,
   server extras, platform surfaces).
3. Replace the fork's internal names (`app.myspoti`, `com.music.spotui`, `MyspotiApi`,
   `MyspotiApplication`, …) with Sonora names. Keep the Myspoti/Spotui **attribution** in
   `README.md`, `THIRD_PARTY_NOTICES.md`, `LICENSE` and `docs/upstream/`.
4. Put a bug-control system in place so the next features cannot silently regress.

## Non-goals

- Reintroducing Spotify as a backend, Spotify branding/assets, ads or DRM.
- Podcasts/audiobooks unless a server exposes them (the `Features.PODCASTS = false` rule).
- Rewriting the UI framework or the extension sandbox.

## Conventions

- One phase per commit series; a commit must build and pass the JVM tests.
- A stub must either be **hidden** or raise a typed `Unsupported`, never return an empty
  list that looks like real data.
- Every new endpoint gets a fixture in `api-subsonic/src/test/.../FakeSubsonic.kt` and a
  contract test.
- Update this file in the same commit as the code it describes.

---

## Phase 0 — Baseline and guardrails

- [x] Confirm a green baseline before touching anything.
  - `./gradlew :api-subsonic:testDebugUnitTest :app:testMobileDebugUnitTest`
  - `./gradlew :app:assembleMobileDebug :app:assembleAutomotiveDebug`
- [x] Record the baseline APK sizes and test counts in the Progress log.
- [x] Add a `PLAN.md` reference to `AGENTS.md` so contributors know it is the tracker.

**Done when:** the current tree builds and tests pass, and the numbers are written down.

---

## Phase 1 — Rename: remove the fork's internal names

The attribution stays in docs. Everything the compiler, the manifest, the resources and the
tools see becomes Sonora.

### 1.1 Package and directory mapping

| Old | New |
|---|---|
| `app.myspoti` (engine, api, subsonic, host, spotify, extensions) | `com.adlen.sonora` |
| `com.music.spotui` (app UI, data, di, cast, connect, video, widget, cli) | `com.adlen.sonora.app` |
| `com.myspoti` (androidTest) | `com.adlen.sonora.test` |
| `app/myspoti/extensions` resources | `com/adlen/sonora/extensions` |

- [x] `git mv` every source root (main/test/debug/androidTest, all modules).
- [x] Replace package declarations, imports and fully-qualified names.
- [x] Update `namespace` in `app`, `api-subsonic`, `host-android` build files.
- [x] Update `AndroidManifest.xml` files (`application`, activities, services, receivers,
      providers, custom actions).
- [x] Update `app/proguard-rules.pro` keep rules.
- [x] Update `settings.gradle.kts` `rootProject.name` to `Sonora`.

### 1.2 Class and file names

- [x] `MyspotiApplication` → `SonoraApplication`
- [x] `MyspotiRuntime` → `SonoraRuntime`
- [x] `MyspotiApi` → `SonoraApi` (and every receiver/import in `extensions`)
- [x] `myspoti_shuffle_*` string keys → `sonora_shuffle_*` in every `values-*`
- [x] `res/values/myspoti_strings.xml` → `res/values/sonora_strings.xml`
- [x] `tools/myspoti-cli` → `tools/sonora-cli` (and its own help text)
- [x] `extensions-cli` `applicationName` `myspoti-ext` → `sonora-ext`
- [x] `host-cdp` property `myspoti.cdp` → `sonora.cdp`
- [x] Build-time env vars: prefer `SONORA_*`, keep reading `MYSPOTI_*` as a fallback so CI
      secrets keep working (`UPDATE_REPO`, `KEYSTORE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
      `KEY_PASSWORD`).
- [x] One-time prefs migration: copy `myspoti_prefs` to `sonora_prefs` on first start.

### 1.3 Deliberate exceptions (do not rename)

- `README.md`, `THIRD_PARTY_NOTICES.md`, `LICENSE`, `docs/upstream/**`: attribution.
- Source license headers: they keep the upstream `Myspoti` notice and the fork's URL, as
  GPL-3.0 requires. This is the only `Myspoti` left in the code besides the next two items.
- The `myspoti_prefs` constant in `PrefsMigration`: it reads the old file once, then never
  again. Removing it would drop every setting of an existing install.
- The extension catalogue URLs (`kota-zo/myspoti-extensions`): that repository still exists
  upstream; pointing at a non-existent `sonora-extensions` would break the catalogue.
- `api-spotify` module name: it is the upstream backend, not the fork's name.
- `docs/brand/myspoti-logo*` moved to `docs/upstream/brand/`: attribution assets, not app
  assets.

### 1.4 Verify

- [x] `grep -ri myspoti` returns only the deliberate exceptions above.
- [x] `grep -ri "app.myspoti\|com.music.spotui\|com.myspoti"` returns nothing.
- [x] Unit tests and both debug APKs build.
- [x] Install the phone APK on the emulator; Home, an album, playback, Settings open.
- [x] Check the signed release path (R8) still builds.

**Done when:** the code, manifest, resources and tools contain no `myspoti`/`spotui`
identifiers, the app builds, and the attribution files are untouched.

---

## Phase 2 — Capability probe, typed errors, auth

- [x] Add `ServerCapabilities` (server type, version, OpenSubsonic extensions, features:
      `apiKeyAuthentication`, `formPost`, `songLyrics`, `transcodeOffset`, plus the core
      features ratings/shares/bookmarks/scan/artist-info/top-songs/podcasts).
- [x] Probe once at startup and cache it (`ping` + `getOpenSubsonicExtensions`; `getLicense`
      is not needed for feature gating).
- [x] Add a typed error model: `Auth`, `NotFound`, `Network`, `Server`, `Protocol`,
      `Unsupported`; `RateLimited` is `Server(429)`. HTTP/Subsonic codes are mapped once in
      `SubsonicClient`.
- [x] Show precise setup errors ("wrong password", "server unreachable", "not a Subsonic
      server") instead of one generic message.
- [~] Gate optional calls on capabilities — lyrics, artist info and top songs use
      `callOptional` + `supports()` today; ratings/shares/bookmarks/scan are gated when their
      phases land.
- [x] Implement API-key auth when `apiKeyAuthentication` is advertised (optional field in
      setup; `apiKey` replaces `u`/`t`/`s`).
- [x] Trust-on-first-use for self-signed TLS, with an explicit HTTP warning in setup.
      The first certificate per host is pinned; a different one is refused and can be reset
      in Settings.
- [x] Contract tests: each error class, capability JSON, missing extension, API-key URL.

**Done when:** a wrong password, a dead server, and a non-Subsonic server each produce a
distinct message, and no optional endpoint is called on a server that does not advertise it.
TOFU TLS is the one remaining item.

---

## Phase 3 — Real server-side paging

- [x] Pass `offset`/`size` to `getAlbumList2` and `search3` (`songOffset`, `artistOffset`,
      `albumOffset`). `getArtists`, `getPlaylist` and `getStarred2` have no offset/size in the
      API: they are fetched once, cached for 30 s and sliced locally.
- [x] Fix `SubsonicLibrary.items` (albums/artists/playlists) and `SubsonicSearch.*`.
- [x] Stop re-sorting truncated sets; `getAlbumList2?type=alphabeticalByName` sorts on the
      server, artists and playlists keep the server order.
- [x] Cache the starred set briefly and invalidate on `star`/`unstar` instead of fetching it
      in every `contains()` call.
- [x] Add a `getMusicFolders` selector when the server exposes more than one folder: the
      choice is stored, `musicFolderId` is added to later calls, and the row is hidden with
      zero or one folder.
- [x] Tests: page 2 of a 250-album library, page 2 of a 250-result search, >100-song
      playlist, one `getStarred2` for contains + liked songs, cache dropped on a mutation.

**Done when:** scrolling past the first page returns the next items on a 250-item fixture.

---

## Phase 4 — Close the dead ends

- [x] Genre page: `getAlbumList2?type=byGenre` and `getSongsByGenre` behind
      `SubsonicHome.category`; the existing category screens now get Albums and Songs shelves.
- [x] Playlist search: `SubsonicSearch.playlists` filters the server's list; the Playlists
      tab and `all()` are no longer empty.
- [x] Ratings: `setRating` is wired behind `ServerCapabilities.RATINGS`, `Track.rating` reads
      `userRating`, the client clamps 0..5, and both song sheets show a 1–5 star row (tap the
      current value to clear it).
- [x] Make every remaining stub return `Unsupported` and hide its entry point (podcasts,
      Jam, Blends; Connect, friends and history are already hidden in Subsonic mode).
- [x] Tests: genre albums/songs, playlist search, rating round-trip, Jellyfin rating skip.
      Hidden-entry-point tests come with the stub cleanup.

**Done when:** tapping every visible row on Home/Search/Library produces content or a
clear "not supported by this server", never an empty screen.

---

## Phase 5 — Discovery

- [x] Instant mix from a track, album and artist: `TrackExtras.similarTracks` uses
      `getSimilarSongs2`; an album seed uses its first song, an artist seed its top song.
      The server has no radio playlist id, so Subsonic does not show "Go to song radio" at all
      (the row is hidden, not offered and failed).
- [x] "For you" shelf on Home from `getRandomSongs`; "Recently played" from
      `getAlbumList2?type=recent`; "Frequently played" already covered most played.
- [x] "More like this" on the album page: `similarAlbums` maps `getSimilarSongs2` rows to
      their distinct albums.
- [x] Tests: similar tracks (track/album/artist seeds), seed dropped from its own radio,
      Jellyfin skips the call, random songs, distinct similar albums, empty answer.

**Done when:** a user can start radio from any song and get a sensible queue.

---

## Phase 6 — Playback quality

- [x] ReplayGain: `Track.replayGain` maps the OpenSubsonic fields, `ReplayGainProcessor`
      applies track/album gain capped by the peak in `SubsonicPlayer`, and the Equalizer
      screen has "Normalize volume" and "Use album gain".
- [x] `EqualizerProcessor` moved to `api-subsonic` so the Subsonic player uses the same
      chain as the local player: equalizer, ReplayGain, skip-silence.
- [x] Crossfade in `SubsonicPlayer`: `CrossfadeRamp` moved to `api-subsonic`, and a second
      player carries the outgoing tail while the main one fades the next song in. The setting
      is the local player's, pushed through `AudioSettings`.
- [x] Buffer tuning + pre-cache the next track on Wi-Fi: a tuned `DefaultLoadControl`, a
      bounded read-through cache under `cacheDir/streams`, and a Wi-Fi-only warm-up of the
      next song (the warm-up is the only cache writer, so no two writers race a span).
- [x] Audio offload where the device supports it: the sink is switched to offload only when
      nothing is processing (no equalizer, gain, silence skipping or speed change), since
      offload bypasses the whole chain; a "Hardware audio" switch turns it off.
- [x] Tests: ReplayGain math (track/album/peak cap), `replayGain` mapping, the moved
      equalizer tests. A crossfade-ramp test waits for crossfade.

**Done when:** the Equalizer screen changes the sound of a streamed Subsonic track, and a
mixed-loudness album plays at a steady level.

---

## Phase 7 — Offline 2.0

- [x] "Keep this playlist/album offline" with automatic sync when the server changes
      (`OfflineCollections.sync`/`refreshAll`, already present and kept).
- [x] Wi-Fi-only downloads, storage quota (default 8 GB, 500 MB reserve), metered warning.
- [x] Resumable Subsonic downloads (`.part` + HTTP `Range`) and two retries with backoff.
- [x] Re-validation after a server re-scan follows the list sync: changed ids leave as
      `gone`, new ones are downloaded; singles are re-downloaded on demand.
- [x] Auto-cleanup of files removed from the server (the sync's `gone` set).
- [x] Tests: download budget (limit, reserve, unlimited). A resumable-transfer test needs a
      local HTTP fixture; it is the one gap in this phase.

**Done when:** a playlist kept offline stays in sync across a server re-scan without user
action.

---

## Phase 8 — Server-native extras

- [x] Bookmarks (`getBookmarks`, `createBookmark`, `deleteBookmark`) for long tracks:
      pausing a track of at least ten minutes (away from its edges) writes one, and a new play
      resumes it unless the caller asked for an explicit position.
- [x] Shares (`getShares`, `createShare`, `deleteShare`): the song sheets copy the server's
      share URL, with a toast on success/failure.
- [x] Scan status (`getScanStatus`, `startScan`) in Settings, both looks (the Immersive row
      starts a scan; the Classic row shows the status and starts one).
- [x] Now playing (`getNowPlaying`) and avatar (`getAvatar`): the account avatar is wired,
      and Settings opens a sheet with what other clients are playing.
- [x] Tests for bookmarks, shares, scan, now playing, and a Jellyfin bridge that is not
      asked for bookmarks.

**Done when:** every extra is invisible on a server that does not support it.

---

## Phase 9 — Platform

- [ ] Cast a Subsonic `stream` URL: needs the Google Cast SDK and a receiver; the existing
      `cast/` module speaks Spotify's protocol, not Cast. Deferred to its own change.
- [x] Wear OS companion: a `wear` module that shows the phone's track, artwork and queue and
      drives it over the Data Layer: play/pause, previous/next, and an "Up next" list the phone
      fills — a tap jumps to that song. The phone keeps the audio; the watch has no account and
      no player.
- [ ] Wear OS offline: a downloaded subset playable on the watch itself.
- [x] `NowPlayingWidget` drives `SongPlayer`, so it covers Subsonic streams; it now has a
      shuffle button that reflects the queue's mode.
- [x] Quick Settings tile: play/pause, state follows the player.
- [~] Automotive/two-pane polish: above 840 dp the album and playlist page shows two panes and
      the tabs become a rail on the left edge, checked on the tablet AVD and in the README. Left:
      the TalkBack and font-scale pass.

**Done when:** the phone, tablet, car, watch and Cast all play the same queue.

---

## Phase 10 — Security and privacy

- [x] Move the server password and API key to `EncryptedSharedPreferences` / Keystore, with a
      one-time migration from the old plain file (which is emptied).
- [~] Replace global `usesCleartextTraffic` with a scoped `networkSecurityConfig`.
      Android's config cannot whitelist arbitrary private IP ranges, which a self-hosted LAN
      client needs; the manifest keeps cleartext and the setup screen warns on `http://`.
- [x] Clear the cached server credentials on logout. Downloads stay parked, encrypted, under
      the account (deleting them on sign-out would silently lose offline content).
- [~] Optional biometric lock: off by default; when on, a system prompt (fingerprint, face or
      PIN) stands in front of the app on a cold start and on returning, never over
      picture-in-picture or a rotation. The rule is tested; the device pass is pending.
- [~] Tests: the HTTP warning is visible, the TLS fingerprint has a unit test, and the
      encrypted prefs file still needs a Context-level test.

**Done when:** `adb shell run-as … cat shared_prefs/*` shows no plaintext password.

---

## Phase 11 — Bug control (the system)

- [x] Contract tests in `FakeSubsonic`: paging, auth failure, malformed/empty JSON,
      timeouts, star/unstar ids, playlist create/update/delete, scrobble, play queue.
      A few read endpoints (`getGenres`, the player's internal calls) are still only
      exercised through their screens.
- [~] Capability-matrix CI: `tools/server_contract.py` checks the required endpoints and
      reports OpenSubsonic extensions against any live server. The `contract` and
      `contract-jellyfin` jobs run it against a real Navidrome and a real Jellyfin + Subfin on
      every push; only the emulator run is still manual.
- [x] Typed-error tests: auth, not-found, HTTP 500, protocol, empty answer, network refusal,
      timeout, and `Unsupported`.
- [~] Performance budget from `docs/audit-2026-10-18.md`: `tools/tap_latency.py` and
      `tools/playback_test.py` measure it; no nightly threshold gate yet.
- [~] Fault injection: HTTP 500, malformed/empty bodies and a timeout are unit-tested;
      airplane mode, clock skew and self-signed TLS stay manual.
- [~] Migration tests: the downloaded-lists file format is covered by a JVM test
      (`readCollections`), so a format change cannot silently drop downloads. A full
      install-over-the-previous-APK upgrade test is still manual.
- [x] Opt-in diagnostics: `Logbook.export` builds the redacted report the Settings row shares;
      it now includes the server type/version and OpenSubsonic extensions. No remote reporter
      is sent automatically; the report is only exported when the user asks.
- [x] Release gates: the R8 release build (with lint-vital) now runs in CI; the signed APK
      stays in the release workflow.
- [x] Issue template asking for server type/version + `ping` + debug log.
- [x] Rule enforced in review: no stub returns empty data (see `AGENTS.md`).

**Done when:** CI fails on a contract, error, paging or performance regression, and a bug
report arrives with the server facts needed to reproduce it.

---

## Phase 12 — Docs and release

- [x] Update `ROADMAP.md` (M7) to point here; mark M6 leftovers.
- [x] Update `PORTING.md`, `docs/NAVIDROME-COMPAT.md`, `docs/TESTING.md`,
      `docs/RELEASING.md` and the README feature list.
- [ ] Publish the source (GPL-3.0) and the Navidrome app-catalogue entry. Needs the public
      repository and store screenshots; not done here.
- [x] Tag `vX.Y.Z` on `main`; publish signed phone + automotive APKs.
      `v1.4.0` was released on 2026-11-06 from `main` (`4710ab3`).
- [~] Verify the release checklist end to end: the list is in `docs/RELEASING.md`; the device
      pass (clean install, upgrade, offline, tile/widget) is still to do.

---

## Progress log

| Date | Phase | What landed | Commit |
|---|---|---|---|
| 2026-11-06 | 0 | `PLAN.md` created; JVM tests green; debug APKs build (115 MB each, unminified) | `docs(plan)` |
| 2026-11-06 | 1 | Packages, classes, resources, manifests, tools and tests renamed to Sonora; prefs migration added; attribution kept in docs and license headers | `refactor(rename)!` |
| 2026-11-06 | 2 | Typed Subsonic failures, cached capability probe, precise setup errors, optional-call cache, API-key auth; 8 new contract tests | `feat(subsonic)` |
| 2026-11-06 | 3 | Server-side album/search paging, 30 s caches for artists/playlists/starred/playlist tracks, 5 paging tests | `fix(subsonic)` |
| 2026-11-06 | 4 | Genre albums/songs, playlist search, rating backend + `Track.rating`, 5 browse tests | `feat(subsonic)` |
| 2026-11-06 | 4 | 1–5 star row in the Classic and Immersive song sheets, capability-gated | `feat(ui)` |
| 2026-11-06 | 4 | Podcast/Jam/Blends stubs raise typed `Unsupported`; entry points stay hidden | `refactor(subsonic)` |
| 2026-11-06 | 5 | `getSimilarSongs2` radio/autoplay, "For you" and "Recently played" Home shelves, 3 tests | `feat(subsonic)` |
| 2026-11-06 | 5 | Album/artist seeds for the mix, `similarAlbums` for "More like this", 5 more tests | `feat(subsonic)` |
| 2026-11-06 | 6 | ReplayGain + equalizer + skip-silence on Subsonic streams, settings rows, gain tests | `feat(subsonic)` |
| 2026-11-06 | 7 | Resumable downloads, retry/backoff, download quota, Wi-Fi-only setting, budget test | `feat(offline)` |
| 2026-11-06 | 8 | Bookmarks/shares/scan/now-playing extras, share-link and scan UI, avatar, 6 tests | `feat(subsonic)` |
| 2026-11-06 | 10 | Encrypted server credentials + migration, logout clears them, HTTP warning | `feat(security)` |
| 2026-11-06 | 11 | Contract/fault tests, R8 release gate in CI, bug template, review quality gate | `chore(ci)` |
| 2026-11-06 | 9 | Quick Settings play/pause tile and a widget shuffle action | `feat(platform)` |
| 2026-11-06 | 12 | ROADMAP M7, PORTING/compat/testing/releasing docs, README features, release checklist | `docs(release)` |
| 2026-11-06 | 11 | `tools/server_contract.py`: live-server endpoint/capability probe | `test(tools)` |
| 2026-11-06 | 8 | Bookmark long tracks on pause, with a threshold test | `feat(subsonic)` |
| 2026-11-06 | 8 | Resume a long track from its bookmark on a new play | `feat(subsonic)` |
| 2026-11-06 | 8 | Now-playing sheet in Settings, both looks | `feat(ui)` |
| 2026-11-06 | 3 | Multi-library selector (`getMusicFolders` + `musicFolderId`), both looks | `feat(subsonic)` |
| 2026-11-06 | 11 | Debug report carries server type/version and OpenSubsonic extensions | `feat(diagnostics)` |
| 2026-11-06 | 11 | Downloaded-lists file format locked by a JVM test | `test(offline)` |
| 2026-11-06 | — | About shows the live update row / manual check; fork credit corrected to Myspoti | `fix(about)` |
| 2026-11-06 | — | Removed Myspoti's Discord, Ko-fi and GitHub Sponsors links and their support UI/strings | `fix(about)` |
| 2026-11-06 | 10 | Trust-on-first-use for self-signed HTTPS, reset row, fingerprint test | `feat(security)` |
| 2026-11-06 | 12 | `v1.4.0` released from `main` (`4710ab3`) | release |
| 2026-11-07 | 13 | Ingest e2e tests: upload, duplicate, review, collision, ZIP/short rejection | `test(ingest)` |
| 2026-11-07 | 13 | App upload target, client, index, worker, Local Files button/badges | `feat(upload)` |
| 2026-11-07 | 13 | Token exchange: ingest `/auth/exchange`, app URL + Connect, auto re-exchange | `feat(auth)` |
| 2026-11-07 | 13 | Delete local copies after a server check, through MediaStore | `feat(upload)` |
| 2026-11-07 | 13 | Onboarding upload step, prefilled `<server>-upload.<domain>`, compose fixes | `feat(setup)` |
| 2026-11-08 | 13 | User-facing ingest guide (`docs/INGEST.md`), early-version status, limits | `docs(ingest)` |
| 2026-11-08 | 13 | Publish the ingest image on GHCR (amd64/arm64), compose pulls it | `ci(ingest)` |
| 2026-11-08 | 13 | Immersive upload/delete, resume without re-upload, server-side duplicate check | `fix(upload)` |
| 2026-11-09 | 13 | Admission policy: embedded tags/cover + MusicBrainz, app skips untagged | `feat(ingest)` |
| 2026-11-08 | 9 | Immersive server and upload editors: styled dialogs, then full pages | `feat(ui)` |
| 2026-11-08 | 10 | Server rows that need admin rights are hidden for non-admin users | `feat(auth)` |
| 2026-11-09 | 9 | Profile shows listening stats directly; Spotify profile relics dropped | `feat(profile)` |
| 2026-11-13 | 1 | Device pass on the phone emulator (Home, album, playback, Settings) and the R8 release build | `test(device)` |
| 2026-11-13 | 1 | Media notification and download notification use Sonora's bars; the Myspoti wave leaves the APK | `fix(ui)` |
| 2026-11-13 | 6 | Crossfade on streamed albums: shared `CrossfadeRamp`, second player for the outgoing tail, pause/seek/skip safety | `feat(subsonic)` |
| 2026-11-13 | 6 | Stream buffering: tuned load control, 256 MB disk cache, Wi-Fi-only warm-up of the next song | `feat(subsonic)` |
| 2026-11-13 | 13 | Upload step in the real onboarding (`SetupScreen`), offered once per install | `feat(setup)` |
| 2026-11-13 | 13 | Ingest prefill from the server domain (`navidrome-ingest.<domain>`), HTTPS by default | `feat(upload)` |
| 2026-11-13 | 13 | Connect feedback readable at a glance: green tick for success, red warning for failure | `fix(ui)` |
| 2026-11-13 | 13 | Levelled logs in the ingest (text/JSON, request id, startup summary, graceful stop), `SKIP_AUDIO_VALIDATION` wired | `feat(ingest)` |
| 2026-11-18 | 6 | Audio offload on streams behind a settings switch, disabled while any processor is active | `feat(subsonic)` |
| 2026-11-18 | 11 | CI `contract` job: a real Navidrome, the required endpoints checked on every push | `ci(contract)` |
| 2026-11-18 | 11 | CI `contract-jellyfin` job: Subfin installed, wizard and Subsonic device automated | `ci(contract)` |
| 2026-11-18 | 13 | Chromaprint fingerprint via fpcalc + AcoustID, rejecting a confidently wrong file | `feat(ingest)` |
| 2026-12-03 | 13 | Local Files says when the Wi-Fi rule holds the queue, with a one-tap way out | `feat(upload)` |
| 2026-12-03 | 2 | Streams follow an http→https redirect (the API worked, the audio never started) | `fix(subsonic)` |
| 2026-11-18 | 10 | Optional app lock behind the phone's own biometric prompt, both looks | `feat(security)` |
| 2026-11-18 | 9 | Navigation rail on tablets, two-pane checked, four screenshots in the README | `docs(ui)` |
| 2026-12-03 | 11 | Classic Settings: Downloads and Extensions tabs were gated on indices 98/99 and unreachable | `fix(settings)` |
| 2026-12-03 | 11 | Immersive Playback page opens streaming quality, crossfade and the equalizer | `fix(settings)` |
| 2026-12-03 | 11 | A failed library load reaches the screens as an error with Retry, not an empty library | `fix(library)` |
| 2026-12-03 | 11 | Library hides the Podcasts chip while the backend has no podcasts | `fix(library)` |
| 2026-12-03 | 11 | Refused likes reach the rollback/outbox path; library changes fire after each edit | `fix(subsonic)` |
| 2026-12-03 | 11 | Skips follow the player's shuffle order; queue rows act on their own position | `fix(player)` |
| 2026-12-03 | 11 | Playlist rows carry a row id, so removing one copy of a song no longer takes both | `fix(subsonic)` |
| 2026-12-03 | 11 | "Clear queue" drops the upcoming songs and keeps playing; no phantom now-playing | `fix(player)` |
| 2026-12-03 | 11 | Server form and its errors use string resources (fr included), not raw exception text | `fix(setup)` |
| 2026-12-03 | 11 | Immersive accent picker marks the colour the look actually draws, and can reset it | `fix(settings)` |
| 2026-12-03 | 11 | Stream cache is keyed by server + song, so a server change cannot serve another song | `fix(player)` |
| 2026-12-03 | 11 | Search results scroll above the keyboard in both looks | `fix(search)` |
| 2026-12-03 | 11 | Hidden songs page reachable from Settings, where it can be undone | `fix(settings)` |
| 2026-12-03 | 11 | Settings no longer calls composables conditionally (slot-table crash risk) | `fix(settings)` |
| 2026-12-03 | 11 | Copy no longer credits Spotify for the server's streams, playback or likes | `fix(strings)` |
| 2026-12-03 | 11 | Setup's companion step turns its Connect button into Continue once connected | `fix(setup)` |
| 2026-12-03 | — | Extensions store, discovery, ratings and repositories removed; install from file/address stays | `refactor(extensions)` |
| 2026-12-03 | — | Third-party extensions removed end to end: engine, sandbox, hooks, UI, audio/lyrics/download sources | `refactor(extensions)!` |
| 2026-12-03 | 11 | Download bytes verified against the announced length; budget counts the new file | `fix(offline)` |
| 2026-12-03 | 11 | Interrupted uploads recover; the upload index is written atomically | `fix(upload)` |
| 2026-12-03 | 11 | A server change clears the previous caches; stream cache emptied through its API | `fix(subsonic)` |
| 2026-12-03 | 11 | Clear cache asks first and never deletes the open stream cache | `fix(storage)` |
| 2026-12-03 | 11 | Saved-in playlist row, About sheet, Profiles/recents/category/releases states | `fix(ui)` |
| 2026-12-03 | 11 | Genres merged by spelling; grid tiles get the row menu; tab strip opaque | `fix(ui)` |
| 2026-12-03 | 11 | Sliders named, tabs selectable, larger targets, cutout and RTL | `fix(a11y)` |
| 2026-12-03 | 11 | Language picker lists translated locales; plural-hostile strings reworded | `fix(i18n)` |
| 2026-12-03 | 11 | Dead bottom-bar state and player route removed; cold-start links handled | `refactor(nav)` |
| 2026-12-03 | 11 | Podcast downloads obey Wi-Fi only and the download budget | `fix(podcast)` |
| 2026-12-03 | — | Prerelease tags skip the stable release and ingest-image workflows | `ci(release)` |
| 2026-12-03 | 12 | `v1.7.0-beta.1` prerelease published with the signed phone APK | release |
| 2026-12-03 | 11 | The companion form in Settings says Reconnect after a successful connection | `fix(upload)` |
| 2026-12-03 | 11 | Resetting the certificate trust asks first; a mis-tap no longer breaks every request | `fix(settings)` |
| 2026-12-03 | 11 | Immersive player uses the heart for Liked Songs, as the album pages do | `fix(player)` |
| 2026-12-03 | 11 | Play/pause stays tappable while buffering; a ring shows the wait | `fix(player)` |
| 2026-12-07 | 14 | `:api-droppedneedle` client (login, companion token, search, requests, history, covers) with 25 contract/parsing tests; detection from `ping` | `feat(requests)` |
| 2026-12-07 | 14 | Link dialog, Requests screen (Find music + live/history asks), Settings rows and Home card in both looks | `feat(requests)` |
| 2026-12-07 | 14 | Live pass on v3.4.0: song asks carry `kind` on cancel/retry/clear; a row is listed once; minimal track intake still confirms | `fix(requests)` |
| 2026-12-07 | 14 | Phone pass: link, search, request, cancel, retry and remove work; token survives a restart; unlink revokes it; link state refreshes on both Home cards | `fix(requests)` |
| 2026-12-07 | 14 | A library search with no results offers the same query to the catalog, opening Requests on it | `feat(requests)` |
| 2026-12-07 | 14 | Artist pages list the albums and EPs the library lacks (by MusicBrainz id) with one-tap requests | `feat(requests)` |
| 2026-12-07 | 14 | Requests follow the server's SSE stream while open, with reconnect and a slow poll fallback | `feat(requests)` |
| 2026-12-07 | 14 | Upgrades tab (Trusted/Admin) over the cutoff worklist with one-tap album upgrades; role remembered from the link | `feat(requests)` |
| 2026-12-07 | 14 | Artist pages follow the artist on DroppedNeedle for new releases, beside the missing-albums list | `feat(requests)` |
| 2026-12-07 | 14 | Immersive polish: loading/failure/empty states, search prompt and retry, look-styled link dialog, requested rows leave the missing list | `fix(requests)` |
| 2026-12-07 | 14 | Catalog search re-asks while MusicBrainz answers `partial`, so songs that arrive late are not lost | `fix(requests)` |
| 2026-12-07 | 14 | The way in reads "Request music": Home card whenever a link exists, Settings row, screen title and "Search & request" / "My requests" tabs | `feat(requests)` |
| 2026-12-07 | 14 | UI conventions file + AGENTS rule; the Home request tile copies the shortcut grid's columns | `docs(ui)` |
| 2026-12-10 | 14 | Live ask count on the Home tile and My requests tab; the open tab polls the count every 10 s and reloads when it moves | `feat(requests)` |
| 2026-12-10 | 14 | "Show all N missing" opens a dedicated artist page with the full album/EP list, paged and requestable | `feat(requests)` |
| 2026-12-10 | 13 | The optional upload companion reads as optional: "Optional · not configured", and Local Files says "Connect upload service" before a target exists | `fix(upload)` |
| 2026-12-10 | 15 | Phase 15 records the parked features with their unblockers (album missing tracks, native upload, notifications, auto-download, upgrades check, standalone polish) | `docs(plan)` |
| 2026-12-10 | — | One chip per look: artist releases and Recap use the shared capsules; every filter chip is a capsule, 8 dp apart, ≥48 dp wide, on the look's height | `refactor(ui)` |
| 2026-12-10 | — | `v1.7.0` stable released from `main` at `887180b`; signed APK 18,049,736 bytes, curated notes in `docs/releases/1.7.0.md` | release |
| 2026-12-11 | — | English/French product site in `site/` with the Pages workflow; device-framed screenshots, self-hosted Geist, direct APK link | `feat(site)` |

## Decisions and risks

- **Rename first.** It touches every file; doing it before feature work avoids a second
  sweep and keeps later diffs readable.
- **Extension wire names stay.** `myspoti.spotify.*` / `myspoti.attest` are protocol
  identifiers; renaming them is a compatibility break, not a cosmetic change.
- **CI secrets stay compatible.** The build reads `SONORA_*` first and falls back to
  `MYSPOTI_*` so existing repository secrets keep working.
- **Capability probe is the keystone.** It turns silent `runCatching` fallbacks into
  explicit, testable behaviour.

---

## Phase 13 — Local library upload (companion ingest)

Navidrome and Jellyfin have no Subsonic upload endpoint. A companion service
(`ingest/`) writes into the scanned music folder and triggers the scan.

- [x] Service MVP: `/health`, `/library/match`, `/uploads` (create, chunked
      `Content-Range`, complete, status, delete), `/scan`.
- [x] Dedup: SHA-256, ISRC, MBID; close metadata is `needs_review`, never uploaded
      automatically.
- [x] Path sanitization, no overwrite, 30 s minimum, audio stream check when `ffprobe` is
      present, atomic write, scan trigger, track verification.
- [x] Dockerfile, Compose example (Navidrome), README, Go tests, live curl pass.
- [x] App: upload target settings (URL only, encrypted token), local state index.
- [x] Token exchange: `POST /auth/exchange` verifies the app's own Subsonic `u/t/s` (or API
      key) through `ping`, then issues an HMAC token (TTL, rate limit, `ALLOWED_USERS`); the
      password never leaves the phone. The app stores only URL + issued token and re-exchanges
      automatically on 401.
- [x] App: `UploadWorker` (WorkManager, Wi-Fi only, progress), SHA-256, duplicate answers
      marked `UPLOADED / DUPLICATE` like a fresh upload, `NEEDS_REVIEW` kept local.
- [x] App: Local Files badge, "Upload to server", live progress, and "delete local copies"
      after a server check, through the system MediaStore delete dialog (Android 11+).
- [x] Onboarding: the optional upload step lives in the real setup flow (`SetupScreen`, after
      the storage step, offered once), prefilled with `navidrome-ingest.<domain>` and HTTPS for
      a registered name (or `<host>:8088` for an IP).
- [x] Admission policy: the app skips files without title/artist/album, the ingest checks the
      embedded tags and cover with ffprobe and asks MusicBrainz; anything unverified is
      `needs_review`, never uploaded.
- [x] End-to-end checks with `ingest/music/test_songs`, locally and in the Docker image
      (ffprobe true; short/non-audio rejected).
- [x] Acoustic fingerprint (Chromaprint): `fpcalc` reads the file, AcoustID says which
      recording it is, and a confident mismatch rejects the upload. Off without
      `ACOUSTID_API_KEY` or `fpcalc`; the Docker image ships both the binary and the key slot.
- [ ] Optional tag rewriting and cover embedding.

---

## Phase 14 — DroppedNeedle: request music from the app

DroppedNeedle is a self-hosted request server (slskd/SABnzbd behind it) that also serves
OpenSubsonic, so playback already works. This phase adds what the Subsonic API cannot do:
find an album the library lacks, ask for it, and follow the ask. The v3 REST API is the
contract; it is a separate link with its own credential so unlinking requests never stops
playback.

- [x] `:api-droppedneedle`: bearer client for login, companion token, search, album and track
      requests, live asks, history, cancel/retry/clear, cover URLs. Typed failures from the
      server's error envelope; JSON read field by field and unknown statuses kept as `UNKNOWN`.
- [x] Contract tests per call (method, path, auth header, query, body) plus parsing and error
      mapping tests; the site root is derived from the `/subsonic` address.
- [x] Detection: the OpenSubsonic `ping` already says `type: DroppedNeedle`.
- [x] Link: one password sign-in, exchanged for a named companion token (no password stored),
      in EncryptedSharedPreferences; Settings row to connect, relink and unlink.
- [x] Requests screen: live asks with status, progress, ETA and size; history paged on the
      server; cancel, retry and clear. Hidden entirely when the server is not DroppedNeedle.
- [x] Catalog search in the app: albums, artists and tracks from MusicBrainz with "In library"
      and "Requested" states; request an album or one exact song.
- [x] Entry points: Settings and Home, in both looks (classic and Immersive), with strings in
      `values/` and `values-fr/`.
- [x] Live pass against a real server (v3.4.0) and on a phone: login, companion token, search,
      album and track asks, live asks, history, cancel, retry, remove, cover art and the token
      surviving a restart all confirmed. Gaps found and fixed: cancel/retry/clear key track asks
      by `kind`, history also lists live asks, the Immersive history row lacked Remove, and
      unlinking left the token valid on the server.
- [ ] `docs/DROPPEDNEEDLE.md`: the link, the credential, what is sent, and what stays on the
      server.
- [x] From the library's own search: when nothing matches, the same words go to the catalog
      ("Request “…” on DroppedNeedle"), opening Requests on that query in both looks.
- [x] Artist pages toggle DroppedNeedle's own follow ("Follow new releases"): the artist's
      new releases are asked for as they come out, approval-gated for Users. Read from
      `follow-status`, written with `PUT /artists/{mbid}/follow`, in both looks.
- [x] Trusted and Admin accounts get an Upgrades tab on the Requests page: the server's
      `downloads/cutoff-unmet` worklist with one-tap `downloads/upgrade/album`. The link
      remembers the login's role; User accounts never see it. Checked against a User account
      (the server answers "Curator role required"), not yet against a Trusted one.
- [x] Live asks follow `GET /api/v3/events/stream` (SSE) while the Requests tab is open: no
      read timeout, reconnect with a back-off, one refresh per event batch. The 60 s poll stays
      as the safety net for a proxy that buffers the stream.
- [x] Artist pages: the artist's MusicBrainz id (now carried from `getArtist`) drives a
      "Missing from your library" section of albums and EPs with one-tap requests, in both
      looks; singles stay out of the count.

**Done when:** a user on a DroppedNeedle server can request a missing album from the app,
watch it reach the library, and no screen appears on a Navidrome or Jellyfin server.

## Decisions and risks (DroppedNeedle)

- **Companion token, not the account password.** `POST /api/v3/auth/device-sessions` mints a
  token named after the app, revocable from DroppedNeedle's session list, and re-minting the
  same label revokes the previous one. The password is used once and never persisted.
- **The v3 API is versioned and the app targets what the server serves.** The public docs ship
  v3.1.0 while servers may run newer (the test server is 3.4.0); read fields defensively and
  keep unknown enum values as `UNKNOWN` so a newer server cannot empty a screen.
- **Requests are optional.** They never gate playback: no link, a dead link or an expired
  token leaves the Subsonic side untouched.

---

## Phase 15 — Parked: the next optional features

Everything here is additive and none of it gates a release. Each item names what unblocks it.

### 15.1 Request missing tracks from an album page

- [ ] Carry `musicBrainzId` on `Album`/`Track` (Subsonic mappers) into `AlbumsModel`/`SongsModel`.
- [ ] Client `albumTracks(releaseGroupMbid)`: the catalog tracklist (disc, position,
      `recording_id`).
- [ ] Diff against the library album's recording ids; list the missing tracks with **Request**
      (`requests/tracks`, `release_group_mbid` = the album's group) in both looks.
- Verified path: `getAlbum` carries the ids on the album and its songs; the catalog tracklist
  has no `in_library` flag, hence the diff.

### 15.2 Native upload on DroppedNeedle

- [ ] Gate on the link's role (`trusted`/`admin`) and post to `POST /api/v3/import/uploads`
      (multipart `files`, ≤25 files and 8 GB per drop).
- [ ] Reuse `UploadWorker`/progress; follow the job through `import/jobs` or the
      `drop_import_updated` SSE event.
- [ ] Keep the companion ingest for Navidrome/Jellyfin; hide this path for plain Users.
- Unblocks with a Trusted/Admin account to verify a real drop.

### 15.3 Live request notifications

- [ ] A local notification on `request_imported` / `wanted_fulfilled` from the SSE stream,
      behind the existing notification permission.

### 15.4 Auto-download on follow

- [ ] A second switch (Trusted/Admin only) writing `auto_download` with the follow, and
      showing `auto_download_state` (`pending`, `granted`, `rejected`).

### 15.5 Upgrades, verified

- [ ] Run the cutoff worklist with a **Trusted/Admin** link: queue one album, see `queued`,
      then `satisfied` once the cut-off is met.

### 15.6 Standalone polish (no DroppedNeedle needed)

- [ ] The search dead end offers **Upload** when the companion is configured.
- [ ] "For you" mixes plays/likes/similar artists instead of `getRandomSongs`.
- [ ] Remove the Spotify-era code (`api-spotify`, `host-cdp`, WebView runtime) as planned
      in `ROADMAP.md` M2.

**Done when:** each item is either shipped behind the same runtime gates (server type, link
role, companion target) or explicitly dropped here with the reason.

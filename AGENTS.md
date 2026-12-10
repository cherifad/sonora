# jellyfin-audio

A single Android **Subsonic / OpenSubsonic** client, forked from
[Myspoti](https://github.com/kota-zo/myspoti) (GPL-3.0).

## Licence and attribution

The whole repository is **GPL-3.0**. Keep `LICENSE`, `THIRD_PARTY_NOTICES.md` and the
upstream notices in `docs/upstream/` (including `docs/upstream/AGENTS.md`). If you
distribute the app, publish the complete corresponding source under GPL-3.0 and credit
Myspoti, Spotui, BitChord and the other upstream projects.

## Scope

- One client only: the Myspoti-fork UI in `app/` with the Subsonic backend in
  `api-subsonic/`.
- Do not reintroduce a Spotify backend, Spotify assets/trademarks, ads/DRM code, or the
  Spotify login gate.
- The Subsonic/OpenSubsonic API is the source of truth; Jellyfin (Subfin) and Navidrome
  are the targets.

## Build

```bash
./gradlew :app:assembleDebug            # both variants
./gradlew :app:assembleMobileDebug      # phone + Android Auto projection
./gradlew :app:assembleAutomotiveDebug -Pabis=x86_64   # Android Automotive OS
```

JDK 17 and Android SDK 37. Two flavors share the code: **mobile** (debug package
`com.adlen.sonora.dev`, APK in `app/build/outputs/apk/mobile/debug/`) and
**automotive** (no launcher activity, `.car` id — `…/apk/automotive/debug/`, used on the car
emulator; see `docs/TESTING.md`).

## Commits

[Conventional Commits](https://www.conventionalcommits.org/), in English, one logical change
per commit.

- **Subject**: `type(scope): imperative summary`, **72 characters maximum**, no trailing
  period. Types in use: `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `chore`, `ci`.
- **Body**: optional, **4 lines maximum**. Say why the change is needed and anything
  surprising; never walk through the diff, the file list, the tests or the plan. If it does
  not fit in four lines, it is probably more than one commit.
- **Breaking change**: `!` after the type or scope and a `BREAKING CHANGE:` footer.
- **No attribution**: no `Co-Authored-By`, no "Generated with", no tool or model name.
- Update `PLAN.md` in the same commit; do not repeat it in the message.
- Stage by path, never `git add .`.

```
feat(subsonic): pre-cache the next song on Wi-Fi

A streamed album stalled on the first seconds of every track. With an
unmetered network, the next queue item is now written to a bounded cache.
```

## Branches and releases

- **`develop`** (default): all work; CI runs the JVM tests and builds the debug APKs.
- **`main`**: release-ready only, protected; updated by a pull request from `develop`.
- A tag **`vX.Y.Z` on `main`** runs the `Release` workflow: it refuses a tag that is not on main,
  builds the signed phone and automotive APKs with the keystore secrets and publishes them.
  See [`docs/RELEASING.md`](docs/RELEASING.md).

```bash
git checkout develop && git pull
git checkout main && git pull && git merge --no-ff develop && git push origin main
git tag v1.2.0 && git push origin v1.2.0
```

## Test device: the emulator

Device checks run on the **official emulator**, not on a physical phone:

```bash
tools/fetch-emulator-libs.sh   # once: host libraries WSL lacks
tools/create-avds.sh           # once: jellyfin (phone) and jellyfin_tablet
tools/emulator.sh              # phone AVD, window on the Windows desktop (WSLg)
tools/emulator.sh jellyfin_tablet
```

The emulator reaches the test Navidrome on the host at `http://10.0.2.2:4533`
(no `adb reverse`). `adb devices` then shows `emulator-5554`; screenshots with
`adb -s emulator-5554 exec-out screencap -p`.

See [`docs/TESTING.md`](docs/TESTING.md) for the full matrix (tablet, Wear, Android Auto
via the Desktop Head Unit).

## UI rules (both looks)

The app has two looks, Classic and Immersive, and each owns its colours, type, shapes and
spacing. Read [`docs/UI-CONVENTIONS.md`](docs/UI-CONVENTIONS.md) before changing a screen, and
follow it. The rules that matter most, from the mistakes already made:

- **Build only from the look's own parts.** In Immersive that means `ImmersivePage`,
  `ImmersiveChip`, `ImmersiveSearchField`, `immersiveGroup`/`ImmersiveGroupRow`,
  `ImmersiveButton`, `Immersive.Accent` and the look's switch colours. A raw Material field,
  button or green switch on the black page is a bug. Classic uses `AppMuted`,
  `tone(0xFF2A2A2A)`; `AppAccent` now resolves per look (Immersive pink or the chosen colour,
  Classic green or the chosen colour), so shared components may read it and stay correct.
- **Touch targets, type and bars.** Interactive controls are at least 48 dp on both axes.
  The look's filter chips are the one exception: they keep the look's capsule height, because
  48 dp made them read as rounded boxes. Chips stay wider than 48 dp, 8 dp apart, and the
  selected one scrolls into view. Text scales to 200% without clipping (no fixed-height label
  rows or mini player). A floating bar carries a scrim: page content and its text never sit
  behind a label.
- **Only what the server can do.** A row, filter or chip that the backend cannot serve (a
  no-op, a null answer, a missing right) is hidden, not shown and failed. Gate it on a
  capability or on the data being present; never on "it is probably fine".
- **Align to the grid.** Immersive content starts at `Immersive.Gutter` (20 dp); group rows
  inset 16 dp inside their card; a Home row beside the shortcut grid copies its columns (20/56/10
  Immersive, 16/48/8 Classic). One leading width per screen, trailing actions mirrored to the leading text.
  Chips that can reach three scroll instead of running past the gutter.
- **Every async surface has loading, empty, error + Retry, and partial/stale states.** Never
  show "Nothing yet" while loading, and never hide a failure behind the empty state.
- **Compose discipline.** No `remember` after a conditional early return, no `stringResource`
  inside a `LazyListScope` builder, stable list keys, and shared state observed (a `changes`
  flow) rather than read once.
- **Entries read as actions** ("Request music", "Search & request"), not as the backend's
  product name; server sentences are shown as sent.
- **Verify on device in both looks.** A UI change is not done from a compile: install it,
  screenshot every state in Classic and Immersive, and check the gutter bounds.

## Quality gate

- A stub must be hidden or raise a typed `Unsupported`; never return an empty list that looks
  like real data.
- Every endpoint the app calls needs a contract test in `api-subsonic/src/test` (the fake
  server is `FakeSubsonic`).
- CI runs the JVM tests, the debug APKs and the R8 release build (lint-vital included).
- A bug report needs the server type/version and the debug report; the issue template asks
  for both.

## Docs

- [`PLAN.md`](PLAN.md) — the delivery tracker: features, rename, bug control, progress log.
- [`ROADMAP.md`](ROADMAP.md) — milestones.
- [`PORTING.md`](PORTING.md) — what the Subsonic port does and what is still stubbed.
- [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) — attribution.
- [`docs/TESTING.md`](docs/TESTING.md) — emulators, the test matrix, Android Auto.
- [`docs/RELEASING.md`](docs/RELEASING.md) — branches, tags, secrets and the release workflow.
- [`docs/NAVIDROME-COMPAT.md`](docs/NAVIDROME-COMPAT.md) — the client against Navidrome's Subsonic API docs.

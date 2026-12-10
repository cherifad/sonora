# Testing on phone, tablet, Wear OS and Android Auto

This repository targets Android 10+ (minSdk 29). This page lists the **lightweight** tools that
cover each form factor, from **Windows** first, without a full Android Studio.

## What works, per target

| Target | Tool | Size / notes |
|---|---|---|
| **Phone** | Emulator (`pixel_7`) | ~1.5 GB image, x86_64 |
| **Tablet** | Android emulator (`medium_tablet` or `pixel_tablet`) | ~1.5 GB image, x86_64 |
| **Tablet / foldable, no emulator** | `adb shell wm size` + `wm density` on the phone | 0 MB, reversible (see below) |
| **Wear OS** | Android emulator (`wearos_small_round`, Wear OS 5.1) | ~1.5 GB; pair it with a phone emulator |
| **Android Auto (projection)** | **Desktop Head Unit (DHU 2.0)** + your phone | ~10 MB, no emulator |
| **Android Automotive (on-board OS)** | `android-automotive-playstore` emulator | ~3 GB, for a *head-unit* app, not for Auto |

Wear OS and Automotive are only covered by the official emulator: it is the only complete tool
family. "Lightweight" therefore means **cmdline-tools + emulator, no Android Studio**, one x86_64
image, one AVD at a time, snapshots.

This repository's tests run on the emulator; the physical phone is no longer used. On this machine
(WSL2) everything is scripted:

```bash
tools/fetch-emulator-libs.sh   # once: missing host libraries
tools/create-avds.sh           # once: jellyfin (phone) + jellyfin_tablet
tools/emulator.sh              # a window on the Windows desktop (WSLg)
tools/emulator.sh jellyfin_tablet
```

Test Navidrome: `http://10.0.2.2:4533` from the emulator (no `adb reverse`).

## Minimal install on Windows (PowerShell)

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_HOME = $sdk

# Tools (no Android Studio)
sdkmanager --install "platform-tools" "emulator" "extras;google;auto"
sdkmanager --licenses

# One image per target (x86_64 = hardware accelerated)
sdkmanager --install "system-images;android-36-ext19;google_apis;x86_64"
sdkmanager --install "system-images;android-35-ext15;android-wear;x86_64"
sdkmanager --install "system-images;android-35-ext15;android-automotive-playstore;x86_64"

# Virtual devices
avdmanager create avd -n phone   -k "system-images;android-36-ext19;google_apis;x86_64" -d pixel_7
avdmanager create avd -n tablet  -k "system-images;android-36-ext19;google_apis;x86_64" -d medium_tablet
avdmanager create avd -n wear    -k "system-images;android-35-ext15;android-wear;x86_64" -d wearos_small_round
avdmanager create avd -n car     -k "system-images;android-35-ext15;android-automotive-playstore;x86_64" -d automotive_1024p_landscape
```

Launching (the emulator alone, without Studio):

```powershell
emulator -avd tablet -no-snapshot-save -no-boot-anim
emulator -avd wear   -no-snapshot-save
& "$env:ANDROID_HOME\extras\google\auto\desktop-head-unit.exe"
```

Acceleration: **WHPX** (Hyper-V + "Windows Hypervisor Platform") or **AEHD** (Android Emulator
Hypervisor Driver, lighter when Hyper-V is off). HAXM is retired. Check with
`emulator-check accel`.

## Interacting in a real window (without Android Studio)

The emulator **opens a window by default**: `-no-window` (or `-qt-hide-window`, reserved for
Android Studio) is what removes it. From PowerShell:

```powershell
& "$env:ANDROID_HOME\emulator\emulator.exe" -avd tablet -gpu host
# the terminal keeps the logs, the window is interactive
```

In that window:

- the mouse is the finger (click, drag, long press, Ctrl + drag = pinch); the host keyboard types
  straight into the fields;
- the **right panel**: power, volume, rotation, screenshot, zoom, back / home / recents,
  fold/unfold (foldables), Wear buttons, and "…";
- "…" = **Extended controls**: GPS position, battery, network, orientation, sensors, camera,
  microphone, fingerprint, snapshots;
- **F1** opens the full shortcut list;
- dragging an APK onto the window installs it.

If no window appears: check that no `-no-window` is passed, then try
`-gpu swiftshader_indirect`, `-no-snapshot-load`, `-verbose`, and `emulator-check accel`
(WHPX/AEHD).

### Even lighter: scrcpy

One small window, the same for an emulator or a phone:

```powershell
scrcpy -s emulator-5554        # or -s <ip>:<port> for the phone
```

Mouse/keyboard mapped, shared clipboard, drag-and-drop an APK, audio, capture — often nicer than
the emulator window for testing a UI.

### Driving it from the terminal

Everything the window does is scriptable:

```bash
adb shell input tap 540 1200
adb shell input swipe 540 1800 540 600 300
adb shell input text "mira"
adb exec-out screencap -p > shot.png
adb emu rotate                 # emulator console commands
adb emu geo fix 2.35 48.85
adb emu avd snapshot save etat1
```

The new `android` CLI (eventually replacing `emulator`) also manages AVDs:
`android emulator list`, `android emulator start tablet`, `android emulator stop <serial>`.

## Android Auto: the DHU (the lightest)

No emulator: the phone projects to a software "car radio".

1. On the phone: install **Android Auto** (Play Store), enable developer mode (10 taps on the
   version), then **Start head unit server** in its menu.
2. On the PC, phone over USB (or wireless ADB):
   ```bash
   tools/dhu.sh            # WSL/Linux; or desktop-head-unit.exe on Windows
   ```
   (the script does the `adb forward tcp:5277` and sets `LD_LIBRARY_PATH`).
3. The app already exposes its browse tree (`AutoBrowser` → `MediaBrowserService`): it appears
   under "Media" in the DHU.

The DHU can simulate the touch screen, the rotary knob, day/night mode, the "while driving"
restrictions (`restrict all`), the microphone and the sensors.

The Android Auto tree can also be tested **without** the Android Auto app: an instrumented test
binds to the service and walks the folders (with Navidrome on `10.0.2.2:4533`):

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.adlen.sonora.test.auto.AutoBrowserTest
```

It checks that `PlaybackService` answers `android.media.browse.MediaBrowserService`, that the root
gives Home / Library / Downloads, that Library lists the collections, that an album yields a
"Start radio" and playable tracks, and that search answers.

The phone screens have their Compose tests:

- `MainFlowTest`: Home, Library, **Search** (a query against the test library) and one album from
  the library opened and started;
- `SetupFlowTest`: the onboarding server form connects, then the permissions step and Home. The
  look step is not automated: its preview animates in a loop, which a Compose test cannot idle on;
  the test marks it seen and covers the rest.

```bash
./gradlew :app:connectedMobileDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.package=com.adlen.sonora.test.ui
```

```bash
./gradlew :app:connectedMobileDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.adlen.sonora.test.ui.MainFlowTest
```

Worth knowing: AGP **uninstalls the app** at the end of a `connected…AndroidTest` (the onboarding
data goes with it). To keep it after the run:
`-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true`.

The "album + playback" path needs the app to be **already onboarded when the process starts** (the
pages read the server from their first composition; a test cannot reconfigure an already started
session). Onboard once (emulator), then run:

```bash
./gradlew :app:connectedMobileDebugAndroidTest \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.adlen.sonora.test.ui.MainFlowTest
```

Without prior onboarding, Home and Library are tested and the album path is skipped.

The DHU itself is installed (`extras;google;auto`) and starts with `tools/dhu.sh`; it asks for the
Android Auto app **on the device**, which is absent from the emulator's `google_apis` image — hence
the test above, which covers the tree without it. An *Android Automotive* app (on-board screen) is
tested separately in the `car` AVD — it is not the same model.

## Android Automotive OS (car): the `automotive` build

Next to the phone, the repository produces an **Android Automotive OS** APK: the same media browse
service, without a launcher activity (the car draws the UI). It is a Gradle *flavor*, not a
separate module:

```bash
# image + AVD (once)
sdkmanager --install "system-images;android-35-ext15;android-automotive-playstore;x86_64"
avdmanager create avd -n jellyfin_car \
  -k "system-images;android-35-ext15;android-automotive-playstore;x86_64" \
  -d automotive_1024p_landscape

# APK for the emulator (x86_64), then the car
./gradlew :app:assembleAutomotiveDebug -Pabis=x86_64
tools/emulator.sh jellyfin_car
adb -s emulator-5554 install -r app/build/outputs/apk/automotive/debug/app-automotive-debug.apk
tools/car-open.sh
```

`tools/car-open.sh` starts the car's media app (`com.android.car.media`) on our `PlaybackService`:
Home / Library / Downloads, then playback — all drawn by the system.

Two known traps:

- an app without a launcher activity stays "stopped" and the car ignores it: `tools/car-open.sh`
  starts its service once to clear that state;
- `run-as` writes into user 0's data while the car runs as user 10: to configure the server, the
  instrumented test (`AutoBrowserTest`) does it in the right context — `adb shell am instrument -w
  --user 10 -e class com.adlen.sonora.test.auto.AutoBrowserTest
  com.adlen.sonora.car.dev.test/androidx.test.runner.AndroidJUnitRunner`.

## Tablet without an emulator (on the phone)

```bash
adb shell wm size 1600x2560      # tablet ratio
adb shell wm density 240
# ... test, then:
adb shell wm size reset
adb shell wm density reset
```

It is instant and enough to check the width breakpoints and the two panes. The `medium_tablet`
emulator remains useful for real densities and multi-window.

## Wear OS: what to know for this app

The APK is a **phone** app: it installs on a Wear emulator, but the UI is not adapted (no
`wearApp` module, no screen rotation, no tiles). Real support needs a Compose for Wear OS module;
in the meantime a Wear test only proves "installs / starts".

Pairing: in the Device Manager, "Wear OS emulator pairing" (or the AVD's three dots) links a
virtual watch to a virtual or real phone.

## Cloud alternatives (if the PC is weak)

- **Firebase Test Lab**: Robo/Instrumentation on real phones and tablets, no powerful machine.
- **Samsung Remote Test Lab**: real Galaxies, free, Samsung accounts.
- **BrowserStack App Live**: real phones and tablets.
- **Genymotion** (desktop or SaaS): very fast phone/tablet, and an **Android Automotive** image; no
  Wear OS and no Auto projection.

## What to avoid

- **WSA (Windows Subsystem for Android)**: discontinued by Microsoft in March 2025.
- **BlueStacks / LDPlayer / MuMu / Nox**: game-oriented, no reliable development ADB stream, no
  Wear OS and no Android Auto, ads.
- **Waydroid**: Linux only.

## This repository's test matrix

| | Phone | Tablet | Wear | Auto |
|---|---|---|---|---|
| Install + start | ✅ | ✅ | ⚠️ (UI not adapted) | — |
| Home / Search / Library | ✅ | ✅ (two panes) | — | — |
| Album / Artist / Playlists | ✅ | ✅ | — | — |
| Genres / ratings / radio / "More like this" | ✅ | ✅ | — | — |
| Playback + notification | ✅ | ✅ | ⚠️ | ✅ (media) |
| ReplayGain / equalizer / skip-silence | ✅ | ✅ | — | — |
| Downloads / offline / resume | ✅ | ✅ | — | — |
| Quick Settings tile / widget | ✅ | ✅ | — | — |
| Encrypted credentials (Keystore) | ✅ | ✅ | — | — |
| HTTP / HTTPS server, Jellyfin / Navidrome | ✅ | ✅ | — | — |

## CI gates

`.github/workflows/ci.yml` runs on every push/PR:

1. `:api-subsonic:testDebugUnitTest` and `:app:testMobileDebugUnitTest` (75 backend tests at the
   time of writing, plus the app's unit tests);
2. `:app:assembleMobileDebug` and `:app:assembleAutomotiveDebug`;
3. `:app:assembleMobileRelease` — R8, resource shrinking and vital lint.

The `Release` workflow signs the stable APKs from a `vX.Y.Z` tag on `main`.

## Contract against a real server

`tools/server_contract.py` queries the endpoints Sonora uses and exits with an error when a
required endpoint does not answer `status: ok`:

```bash
tools/server_contract.py --url http://10.0.2.2:4533 --user admin --password '…'
tools/server_contract.py --url https://music.example --user me --api-key '…' --json
```

It prints the server type/version, the OpenSubsonic extensions and OK/FAIL/WARN per endpoint.
`--insecure` accepts a test server's self-signed certificate. Run it against Navidrome,
Jellyfin+Subfin, Gonic and Airsonic before a release.

The **contract** (Navidrome) and **contract-jellyfin** (Jellyfin + Subfin) jobs of
`.github/workflows/ci.yml` do that on every push and fail when a required endpoint stops answering.
The emulator pass remains manual.

The second job installs the Subfin plugin in `/config/plugins`, then `tools/jellyfin_ci.py`
completes the setup wizard, creates the library and links a Subsonic device — the only way to get a
password, since Jellyfin does not accept one. Subfin's Subsonic server is at the **root**
(`http://host:8096`), `/subfin/` being only the device manager.

## Manual checks of the platform surfaces

- **Watch (Wear OS)**: the `wear` AVD is created once

```bash
yes | sdkmanager --install "system-images;android-35-ext15;android-wear;x86_64"
echo no | avdmanager create avd -n wear -k "system-images;android-35-ext15;android-wear;x86_64" -d wearos_small_round
tools/emulator.sh wear
adb -s emulator-5556 install -r wear/build/outputs/apk/debug/wear-debug.apk
```

For a capture without a paired phone (debug build):
`adb shell am start -n com.adlen.sonora.wear/.MainActivity --ez demo true`.
The real link (Data Layer) needs a paired phone and watch: the companion reads the state published
by the phone and sends the commands back.

**Phone plugged into the PC (Windows adb)**: WSL cannot see USB, so
`ADB=/mnt/c/platform-tools/adb.exe` and `tools/sonora-cli` remain usable. To tap an element without
guessing coordinates: `ADB=… tools/adb-tap.sh "Albums"` (the visible text).

**Screenshot library**: the test album is not enough to fill the screens.
`tools/make-mock-library.sh` generates 12 albums (62 tracks, gradient covers, real tags) with
ffmpeg, in the folder scanned by Navidrome:

```bash
docker run --rm -v "$PWD/ingest/music/navidrome/mock:/out" -v "$PWD/tools:/tools:ro" \
  alpine:3.20 sh -c "apk add --no-cache ffmpeg && sh /tools/make-mock-library.sh /out"
```

Then a `startScan` on the server before relaunching the app.

**Tablet captures** (blog/README): on `jellyfin_tablet`, open an album — the page must switch to two
panes (cover and buttons on the left, tracks on the right) — then capture Home, the album and the
player; the images go to `docs/screenshots/sonora/tablet-*.png`.

**App lock**: add a fingerprint on the emulator (Settings → Security), enable "Lock Sonora"
(Settings → App), leave and come back: the lock asks for the fingerprint, and appears neither on
rotation nor in picture-in-picture.

- **Quick Settings tile**: add the Sonora tile, play/pause, the state follows the player.
- **Widget**: add the 4x1 widget, check cover/title/artist, previous/play/next and the shuffle
  button.
- **Encrypted credentials**: after configuration,
  `adb shell run-as com.adlen.sonora.dev ls shared_prefs` must show `subsonic_secure.xml` and no
  cleartext `subsonic.xml`.
- **Update**: install the previous release, configure the server and download an album, then install
  the new APK over it; settings, queue and downloads must survive.

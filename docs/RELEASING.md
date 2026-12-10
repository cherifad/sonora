# Branches and releases

## Model

| Branch | Role | CI |
|---|---|---|
| `develop` (default) | all work; pull requests land here | JVM tests + debug APK (mobile) |
| `main` | release-ready only; protected, updated by pull request from `develop` | JVM tests + debug APK |
| tag `vX.Y.Z` on `main` | triggers `Release` | signed release APKs (mobile + automotive) and a GitHub Release |

`main` takes no direct push: a pull request from `develop` (at least one review or a green CI run,
depending on the repository's protection), then merge. A release is cut **from a `main` commit**:
the workflow refuses a tag whose commit is not an ancestor of `origin/main`.

## Repository secrets (Settings → Secrets and variables → Actions)

| Secret | Content |
|---|---|
| `MYSPOTI_KEYSTORE_BASE64` | `keystore/release.jks` encoded in base64 (`base64 -w0 keystore/release.jks`) |
| `MYSPOTI_KEYSTORE_PASSWORD` | the keystore password |
| `MYSPOTI_KEY_ALIAS` | the key alias |
| `MYSPOTI_KEY_PASSWORD` | the key password |

The current workflows still read the `MYSPOTI_*` secrets; the build now prefers
`SONORA_KEYSTORE`, `SONORA_KEYSTORE_PASSWORD`, `SONORA_KEY_ALIAS` and `SONORA_KEY_PASSWORD` and
falls back to the `MYSPOTI_*` ones when they are missing. The secrets can be renamed later without
breaking releases.

Without `MYSPOTI_KEYSTORE_BASE64`, the `Release` workflow only warns and builds nothing (it cannot
sign a stable build without a key).

## Before tagging

CI already builds the debug APKs and the R8 build (`assembleMobileRelease`, vital lint included).
The manual list that remains:

- [ ] green JVM tests (`:api-subsonic:testDebugUnitTest`, `:app:testMobileDebugUnitTest`);
- [ ] clean install: onboarding, home, album, playback, search;
- [ ] update over the previous release: settings, queue and downloads survive;
- [ ] encrypted credentials: `shared_prefs/subsonic_secure.xml`, no cleartext `subsonic.xml`;
- [ ] offline: a downloaded album, airplane mode, the banner and playback from the file;
- [ ] Quick Settings tile and widget (play/pause, shuffle);
- [ ] HTTP and HTTPS server, Jellyfin/Subfin and Navidrome.

## Cutting a release

```bash
git checkout develop && git pull
# ... work, tests, commits ...
git checkout main && git pull
git merge --no-ff develop
git push origin main

git tag v1.2.0          # on main
git push origin v1.2.0  # triggers Release
```

The workflow:

1. checks that the tag is on `main`;
2. computes `versionName = 1.2.0` and `versionCode = 10200` (major × 10000 + minor × 100 + patch);
3. signs with the keystore from the secrets;
4. publishes **`app-mobile-release.apk`** in the GitHub Release, with notes generated from the
   commits;
5. the **`Ingest image`** workflow publishes the companion service to GHCR
   (`ghcr.io/cherifad/sonora-ingest:1.2.0`, `:1.2`, `:latest`, amd64 + arm64).

### Android Auto and Android Automotive OS are two different things

- **Android Auto**: the app runs **on the phone** and the car screen shows it by projection.
  Nothing is installed in the car: the phone APK (`app-mobile-release.apk`) is enough.
- **Android Automotive OS**: the car runs Android itself; apps are installed in the car through the
  Play Store's "automotive" track (or a sideload for development). It is another product, rarely
  seen, and a separate APK (the `automotive` flavor). The **`Automotive APK`** workflow builds it
  on demand (`workflow_dispatch`); it is not published with the normal releases.

`Release` can also be started by hand (`workflow_dispatch`) with a version number: the release is
then published under the matching tag.

## Local build

```bash
# with keystore/keystore.properties (or the MYSPOTI_* variables)
./gradlew :app:assembleRelease -PappVersionName=1.2.0 -PappVersionCode=120
# APK: app/build/outputs/apk/mobile/release/app-mobile-release.apk

# for the car emulator (x86_64), not distributed
./gradlew :app:assembleAutomotiveRelease -Pabis=x86_64
```

A "stable" release (a version without `-beta`) refuses to build without a release key: that is
deliberate (`app/build.gradle.kts`).

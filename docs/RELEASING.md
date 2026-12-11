# Branches and releases

## Model

| Branch | Role | CI |
|---|---|---|
| `develop` (default) | all work; pull requests land here | JVM tests + debug APK (mobile) |
| `main` | release-ready only; protected, updated by pull request from `develop` | the same checks |
| tag `vX.Y.Z` on `main` | triggers `Release` | signed mobile APK and a GitHub Release |

`main` takes no direct push. Open a pull request from `develop`, let the required checks pass
(`build`, plus `contract` and `contract-jellyfin`), then merge. A release is cut **from a `main`
commit**: the workflow refuses a tag whose commit is not an ancestor of `origin/main`.

## Repository secrets (Settings → Secrets and variables → Actions)

| Secret | Content |
|---|---|
| `MYSPOTI_KEYSTORE_BASE64` | `keystore/release.jks` encoded in base64 (`base64 -w0 keystore/release.jks`) |
| `MYSPOTI_KEYSTORE_PASSWORD` | the keystore password |
| `MYSPOTI_KEY_ALIAS` | the key alias |
| `MYSPOTI_KEY_PASSWORD` | the key password |

The workflows read the `MYSPOTI_*` names. The build prefers `SONORA_KEYSTORE`,
`SONORA_KEYSTORE_PASSWORD`, `SONORA_KEY_ALIAS` and `SONORA_KEY_PASSWORD`, and falls back to the
`MYSPOTI_*` ones, so the secrets can be renamed later without a code change.

`keystore/` is gitignored and must stay out of the repository **and its history**: never
`git add -f` it. Keep the keystore and its passwords outside the checkout (a password manager and
an offline backup): losing them makes every future update over an installed copy impossible.

Without `MYSPOTI_KEYSTORE_BASE64`, the `Release` workflow only warns and publishes nothing: it
cannot sign a stable build without a key.

## Before tagging

CI builds the debug APKs and the R8 release build (`assembleMobileRelease`, vital lint included).
The manual list that remains:

- [ ] green JVM tests (`:api-subsonic:testDebugUnitTest`, `:api-droppedneedle:testDebugUnitTest`,
      `:app:testMobileDebugUnitTest`);
- [ ] clean install: onboarding, home, album, playback, search;
- [ ] update over the previous release: settings, queue and downloads survive;
- [ ] encrypted credentials: `shared_prefs/subsonic_secure.xml`, no cleartext `subsonic.xml`;
- [ ] offline: a downloaded album, airplane mode, the banner and playback from the file;
- [ ] Quick Settings tile and widget (play/pause, shuffle);
- [ ] HTTP and HTTPS server, Jellyfin/Subfin and Navidrome.

## Cutting a release

```bash
git checkout develop && git pull
# tests, fixes and commits ...

# The notes the release page will show (the workflow's generated list is not enough).
git add docs/releases/<version>.md
git commit -m "docs(release): notes for <version>"
git push origin develop

gh pr create --base main --head develop --title "Release <version>"
gh pr checks --watch             # build, contract, contract-jellyfin
gh pr merge --merge              # add --admin if the base moved since the checks

git checkout main && git pull --ff-only
git tag v<version>
git push origin v<version>       # triggers Release
```

The workflow:

1. checks that the tag is on `main`;
2. computes `versionName = X.Y.Z` and `versionCode = X×10000 + Y×100 + Z`;
3. signs with the keystore from the secrets;
4. publishes **`app-mobile-release.apk`** in the GitHub Release;
5. the **`Ingest image`** workflow publishes the companion service to GHCR
   (`ghcr.io/cherifad/sonora-ingest:X.Y.Z`, `:X.Y`, `:latest`, amd64 + arm64).

The release page starts with the notes GitHub generates from the commits. Replace them with the
curated file once the workflow has published:

```bash
gh release edit v<version> --notes-file docs/releases/<version>.md
```

If `main` moved between the pull request and the merge (another PR landed), GitHub reports "the
head branch is not up to date" even with green checks. Either merge with `--admin`, or merge
`origin/main` into `develop`, push, and wait for the checks again.

The tag can also be created through the GitHub API (`POST /repos/{owner}/{repo}/git/refs`): it
triggers the same `push` event, which is useful when `git push` is unavailable.

`Release` can be started by hand (`workflow_dispatch`) with a version number. It builds the ref it
was started on, so pass the tag as the ref (`gh workflow run Release --ref v<version> -f
version=<version>`) to build the released commit.

### Android Auto and Android Automotive OS are two different things

- **Android Auto**: the app runs **on the phone** and the car screen shows it by projection.
  Nothing is installed in the car: the phone APK (`app-mobile-release.apk`) is enough.
- **Android Automotive OS**: the car runs Android itself; apps are installed in the car through the
  Play Store's "automotive" track (or a sideload for development). It is another product, rarely
  seen, and a separate APK (the `automotive` flavor). The **`Automotive APK`** workflow builds it
  on demand (`workflow_dispatch`); it is not published with the normal releases.

## Local build

```bash
# with keystore/keystore.properties (or the SONORA_*/MYSPOTI_* secrets)
./gradlew :app:assembleMobileRelease -PappVersionName=1.7.0 -PappVersionCode=10700
# APK: app/build/outputs/apk/mobile/release/app-mobile-release.apk

./gradlew :app:assembleAutomotiveRelease -Pabis=x86_64   # car emulator, not distributed
```

A stable version (one without `-beta`) refuses to build without a release key, deliberately
(`app/build.gradle.kts`). A local build without `-PappVersionName` is a debug-equivalent beta
build, signed with `keystore/` when it is present.

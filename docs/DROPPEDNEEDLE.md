# DroppedNeedle

DroppedNeedle is a self-hosted **request** server: it drives a download client you run
(slskd, SABnzbd or NZBGet) and files what it fetches into the library. Unlike Navidrome or
Jellyfin, it also answers a v3 REST API for the things the Subsonic API has no words for —
searching MusicBrainz, asking for an album, following that ask.

- Site: <https://droppedneedle.com>
- Docs: <https://droppedneedle.com/docs> (the server serves its own, newer `/openapi.json`)
- Licence: AGPL-3.0

## Two APIs, two links

| Purpose | API | Where |
| --- | --- | --- |
| Playback (browse, stream, playlists, scrobbles) | OpenSubsonic | `<server>/subsonic/rest/…` |
| Requests (search the catalog, ask, track) | v3 REST | `<server>/api/v3/…` |

The app already speaks the first one; this phase adds the second. They are independent on
purpose: a missing, expired or revoked request link never stops playback.

## How the app finds it

The OpenSubsonic `ping` says what the server is:

```json
{"subsonic-response":{"status":"ok","type":"DroppedNeedle","serverVersion":"3.4.0","openSubsonic":true}}
```

`ServerCapabilities.isDroppedNeedle` reads that. The v3 site root is the Subsonic address with
the `/subsonic` segment removed (`https://host/music/subsonic/` → `https://host/music/`), so
reverse-proxy sub-paths survive.

## Credential

The v3 API needs a session **bearer** token; an OpenSubsonic app-password does not work on it.
The app signs in once with the account's username and password
(`POST /api/v3/auth/login` with `"transport": "bearer"`), then immediately mints a **named
companion token** (`POST /api/v3/auth/device-sessions`, label `Sonora on Android`):

- the password is used once and never stored;
- the token is revocable from DroppedNeedle's Profile › Sessions list;
- re-minting the same label replaces the previous token, so reconnecting cleans up after
  itself;
- the token is kept in `EncryptedSharedPreferences`, sent only as `Authorization: Bearer`,
  never in a URL or a log line.

An expired or revoked token surfaces as `DroppedNeedleException.Auth`: the requests UI asks
for the account again and playback carries on.

## Calls the app makes

| Call | Why |
| --- | --- |
| `GET /health` | Public liveness probe. |
| `POST /api/v3/auth/login` | Password → session token (bearer mode). |
| `POST /api/v3/auth/device-sessions` | Session → named companion token. |
| `DELETE /api/v3/auth/sessions/{id}` | Unlink from the app. |
| `GET /api/v3/search?q=…` | Ranked artists, albums and tracks with `in_library`/`requested`. |
| `POST /api/v3/requests/albums` | Ask for a whole release group. |
| `POST /api/v3/requests/tracks` | Ask for one exact recording. |
| `GET /api/v3/requests/active` | Live asks, with progress, ETA, size and errors. |
| `GET /api/v3/requests/active/count` | Badge count. |
| `GET /api/v3/requests/history` | Paged history (`page`, `page_size`, `kind`, `status`, `sort`). |
| `DELETE /api/v3/requests/active/{mbid}` | Cancel one live ask. |
| `POST /api/v3/requests/retry/{mbid}` | Retry one terminal ask. |
| `DELETE /api/v3/requests/history/{mbid}` | Clear one history row. |
| `GET /api/v3/covers/release-group/{mbid}` | Cover art; session-gated, so the image loader sends the header. |

Newer servers add fields and statuses. The client reads what it knows and keeps an unknown
status as `UNKNOWN`, so a server upgrade cannot make a request vanish from the screen.

## What the screens show

- **Requests**: live asks first (status, percent, ETA, downloaded/total, last error), then
  history a page at a time. Cancel, retry and clear follow the server's own rules; the
  server's message is shown, never a guessed outcome.
- **Search**: the catalog as DroppedNeedle sees it. A row says *In library* or *Requested* and
  offers **Request** only when neither is true.
- **Settings**: link state (server, account, expiry), **Connect**, **Reconnect**, **Unlink**.

Anything other than a DroppedNeedle server hides all of it.

## Testing

JVM tests: `./gradlew :api-droppedneedle:testDebugUnitTest`. They cover every call's method,
path, auth header, query and body, the parsing of real shapes, unknown enum values, and the
error envelope.

Live check (a computer with access to the server):

```bash
curl -s https://<server>/health
curl -s -X POST https://<server>/api/v3/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"…","password":"…","transport":"bearer"}'
```

The token from the login answer works as `Authorization: Bearer <token>` on the calls above.

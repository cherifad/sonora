// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * The slice of the v3 API this app uses: sign in, find music the library lacks, ask for it and
 * follow the ask. It is deliberately not a generated client for all 600 routes — each call
 * here is one screen's worth of behaviour and gets its own contract test.
 *
 * Every call is a bearer call ([DroppedNeedleConfig.token]) except [health] and [login], and
 * the token is only ever put in the `Authorization` header, never in a URL.
 */
class DroppedNeedleClient(
    initialConfig: DroppedNeedleConfig,
    private val http: OkHttpClient = OkHttpClient.Builder().build(),
) {

    @Volatile
    var config: DroppedNeedleConfig = initialConfig.normalized()
        private set

    @Volatile
    private var base: HttpUrl = config.baseUrl.toHttpUrl()

    /**
     * The same client without a read timeout: an event stream is idle between events, and
     * OkHttp's default 10 s read timeout would cut a quiet stream every time.
     */
    private val streamHttp: OkHttpClient by lazy {
        http.newBuilder().readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS).build()
    }

    fun updateConfig(newConfig: DroppedNeedleConfig) {
        config = newConfig.normalized()
        base = config.baseUrl.toHttpUrl()
    }

    /** A fresh token after sign-in; the rest of the config (the site root) stays. */
    fun updateToken(token: String?) {
        config = config.copy(token = token?.trim()?.takeIf { it.isNotBlank() })
    }

    /** Public liveness probe: "ok" on a DroppedNeedle server. */
    suspend fun health(): String = call("GET", listOf("health"), authenticated = false)
        .text("status").orEmpty()

    /**
     * Password sign-in, bearer mode: the answer holds the session token once and no cookie.
     * The app trades it for a named companion token right away ([mintDeviceSession]) and keeps
     * no password.
     */
    suspend fun login(username: String, password: String): DroppedNeedleLogin {
        val body = JSONObject()
            .put("username", username)
            .put("password", password)
            .put("transport", "bearer")
        val answer = call("POST", listOf("api", "v3", "auth", "login"), body = body, authenticated = false)
        return parseLogin(answer) ?: throw DroppedNeedleException.Protocol("The server did not return a session token.")
    }

    /**
     * A token named after this app, revocable from DroppedNeedle's browser session list.
     * Re-minting the same label revokes the previous token, so reconnecting is self-healing.
     */
    suspend fun mintDeviceSession(label: String): DroppedNeedleDeviceToken {
        val answer = call(
            "POST",
            listOf("api", "v3", "auth", "device-sessions"),
            body = JSONObject().put("label", label),
        )
        return parseDeviceToken(answer)
            ?: throw DroppedNeedleException.Protocol("The server did not return a companion token.")
    }

    suspend fun revokeSession(sessionId: String) {
        call("DELETE", listOf("api", "v3", "auth", "sessions", sessionId))
    }

    /**
     * Ends the session the client presents. The app calls this right after minting its
     * companion token, so the password login leaves no second session behind.
     */
    suspend fun logout() {
        call("POST", listOf("api", "v3", "auth", "logout"))
    }

    /** Ranked hits from the library and MusicBrainz, one page per bucket. */
    suspend fun search(
        query: String,
        artists: Int = 5,
        albums: Int = 20,
        tracks: Int = 20,
    ): DroppedNeedleSearch {
        require(query.isNotBlank()) { "A search needs a query." }
        val answer = call(
            "GET",
            listOf("api", "v3", "search"),
            query = listOf(
                "q" to query.trim(),
                "buckets" to "artists,albums,tracks",
                "limit_artists" to artists.coerceIn(0, 100).toString(),
                "limit_albums" to albums.coerceIn(0, 100).toString(),
                "limit_tracks" to tracks.coerceIn(0, 100).toString(),
            ),
        )
        return parseSearch(answer)
    }

    /** Whether this account follows the artist, for new-release requests. */
    suspend fun followStatus(artistMbid: String): DroppedNeedleFollowStatus =
        parseFollow(call("GET", listOf("api", "v3", "artists", artistMbid, "follow-status")))

    /**
     * Follow or unfollow one artist. A new follow needs the artist's name (the server keeps it
     * for the Following list); an existing follow keeps the name it has.
     */
    suspend fun setFollow(
        artistMbid: String,
        followed: Boolean,
        artistName: String? = null,
    ): DroppedNeedleFollowStatus {
        val body = JSONObject().put("followed", followed)
        artistName?.takeIf { it.isNotBlank() }?.let { body.put("artist_name", it) }
        return parseFollow(
            call(
                "PUT",
                listOf("api", "v3", "artists", artistMbid, "follow"),
                body = body,
            ),
        )
    }

    /** Albums below the quality cutoff, worst first (Admins and Trusted users only). */
    suspend fun cutoffUnmet(): DroppedNeedleCutoff =
        parseCutoff(call("GET", listOf("api", "v3", "downloads", "cutoff-unmet")))

    /**
     * Ask for a better copy of an album below the cutoff. The server answers `queued`, or
     * `satisfied` when the copy already meets it or upgrades are off.
     */
    suspend fun upgradeAlbum(
        releaseGroupMbid: String,
        artistName: String,
        albumTitle: String,
        artistMbid: String? = null,
        year: Int? = null,
    ): DroppedNeedleUpgrade {
        val body = JSONObject()
            .put("release_group_mbid", releaseGroupMbid)
            .put("artist_name", artistName)
            .put("album_title", albumTitle)
        artistMbid?.takeIf { it.isNotBlank() }?.let { body.put("artist_mbid", it) }
        year?.let { body.put("year", it) }
        return parseUpgrade(call("POST", listOf("api", "v3", "downloads", "upgrade", "album"), body = body))
    }

    /**
     * The server's live events for this account, read frame by frame until the caller cancels
     * or the stream ends. The Requests screen uses it to refresh the moment an ask moves; a
     * proxy that buffers SSE ends here and the screen's slow poll carries on.
     */
    suspend fun streamEvents(onEvent: (DroppedNeedleEvent) -> Unit) = withContext(Dispatchers.IO) {
        val token = config.token
            ?: throw DroppedNeedleException.Auth("Sign in to DroppedNeedle first.")
        val request = Request.Builder()
            .url(url(listOf("api", "v3", "events", "stream"), emptyList()))
            .header("Accept", "text/event-stream")
            .header("Authorization", "Bearer $token")
            .header("User-Agent", USER_AGENT)
            .build()
        val call = streamHttp.newCall(request)
        // Cancelling the coroutine must close the socket, or the read below never returns.
        val onCancel = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
            ?.invokeOnCompletion { call.cancel() }
        try {
            val response = try {
                call.execute()
            } catch (e: java.io.IOException) {
                if (kotlinx.coroutines.currentCoroutineContext().isActive) {
                    throw DroppedNeedleNetworkException("Could not reach ${config.baseUrl}", e)
                }
                return@withContext
            }
            response.use { answer ->
                if (!answer.isSuccessful) {
                    throw droppedNeedleFailure(answer.code, answer.body.string(), answer.header("Retry-After"))
                }
                val source = answer.body.source()
                var name = "message"
                val data = StringBuilder()
                while (true) {
                    val line = try {
                        source.readUtf8Line() ?: break
                    } catch (e: java.io.IOException) {
                        if (kotlinx.coroutines.currentCoroutineContext().isActive) {
                            throw DroppedNeedleNetworkException("The event stream closed", e)
                        }
                        break
                    }
                    when {
                        line.isEmpty() -> {
                            if (data.isNotEmpty()) onEvent(DroppedNeedleEvent(name, data.toString()))
                            name = "message"
                            data.setLength(0)
                        }
                        line.startsWith("event:") -> name = line.removePrefix("event:").trim()
                        // A leading space after the colon belongs to the format, not the JSON.
                        line.startsWith("data:") -> {
                            if (data.isNotEmpty()) data.append('\n')
                            data.append(line.removePrefix("data:").trimStart())
                        }
                        line.startsWith(":") -> Unit // heartbeat comment
                    }
                }
            }
        } finally {
            onCancel?.dispose()
        }
    }

    /**
     * One artist's discography from MusicBrainz, with `in_library`/`requested` on each release:
     * the artist page's "missing from your library" list. A big discography answers `warming`
     * at first; the caller may ask again shortly.
     */
    suspend fun artistReleases(
        artistMbid: String,
        offset: Int = 0,
        limit: Int = 100,
    ): DroppedNeedleArtistReleases {
        require(artistMbid.isNotBlank()) { "An artist needs a MusicBrainz id." }
        val answer = call(
            "GET",
            listOf("api", "v3", "artists", artistMbid, "releases"),
            query = listOf(
                "offset" to offset.coerceAtLeast(0).toString(),
                "limit" to limit.coerceIn(1, 200).toString(),
            ),
        )
        return parseArtistReleases(answer)
    }

    /**
     * Ask for a whole album by release group. Names are part of the body on purpose: intake has
     * no catalog lookup, so the row renders before MusicBrainz is asked anything.
     */
    suspend fun requestAlbum(
        releaseGroupMbid: String,
        artist: String,
        album: String,
        artistMbid: String? = null,
        releaseMbid: String? = null,
        year: Int? = null,
        monitorArtist: Boolean = false,
        autoDownloadArtist: Boolean = false,
    ): DroppedNeedleIntake {
        val body = JSONObject()
            .put("musicbrainz_id", releaseGroupMbid)
            .put("artist", artist)
            .put("album", album)
        artistMbid?.takeIf { it.isNotBlank() }?.let { body.put("artist_mbid", it) }
        releaseMbid?.takeIf { it.isNotBlank() }?.let { body.put("release_mbid", it) }
        year?.let { body.put("year", it) }
        if (monitorArtist) body.put("monitor_artist", true)
        if (autoDownloadArtist) body.put("auto_download_artist", true)
        return parseIntake(call("POST", listOf("api", "v3", "requests", "albums"), body = body))
    }

    /** Ask for one exact recording, from the release the search showed it under. */
    suspend fun requestTrack(
        recordingMbid: String,
        trackTitle: String,
        artistName: String,
        albumTitle: String? = null,
        artistMbid: String? = null,
        releaseMbid: String? = null,
        releaseGroupMbid: String? = null,
        durationSeconds: Long? = null,
    ): DroppedNeedleIntake {
        val body = JSONObject()
            .put("recording_mbid", recordingMbid)
            .put("track_title", trackTitle)
            .put("artist_name", artistName)
        albumTitle?.takeIf { it.isNotBlank() }?.let { body.put("album_title", it) }
        artistMbid?.takeIf { it.isNotBlank() }?.let { body.put("artist_mbid", it) }
        releaseMbid?.takeIf { it.isNotBlank() }?.let { body.put("release_mbid", it) }
        releaseGroupMbid?.takeIf { it.isNotBlank() }?.let { body.put("release_group_mbid", it) }
        durationSeconds?.let { body.put("duration_seconds", it) }
        return parseIntake(call("POST", listOf("api", "v3", "requests", "tracks"), body = body))
    }

    /** Live asks, the caller's own (admins see every row). */
    suspend fun activeRequests(): List<DroppedNeedleRequest> =
        parseRequests(call("GET", listOf("api", "v3", "requests", "active")))

    suspend fun activeCount(): Int =
        call("GET", listOf("api", "v3", "requests", "active", "count")).optInt("count")

    /** Paged history, newest first by default. */
    suspend fun history(
        page: Int = 1,
        pageSize: Int = 30,
        status: String? = null,
        sort: String? = null,
        kind: DroppedNeedleRequestKind? = null,
    ): DroppedNeedleHistory {
        val query = buildList {
            add("page" to page.coerceAtLeast(1).toString())
            add("page_size" to pageSize.coerceIn(1, 100).toString())
            status?.takeIf { it.isNotBlank() }?.let { add("status" to it) }
            sort?.takeIf { it.isNotBlank() }?.let { add("sort" to it) }
            when (kind) {
                DroppedNeedleRequestKind.ALBUM -> add("kind" to "album")
                DroppedNeedleRequestKind.TRACK -> add("kind" to "track")
                else -> Unit
            }
        }
        return parseHistory(call("GET", listOf("api", "v3", "requests", "history"), query = query))
    }

    /**
     * Cancel one ask. The server keys album and track asks apart by `kind` (default `album`),
     * so a song row is only found when the row's own kind travels with its id.
     */
    suspend fun cancelRequest(
        musicBrainzId: String,
        kind: DroppedNeedleRequestKind = DroppedNeedleRequestKind.UNKNOWN,
    ): DroppedNeedleAction = parseAction(
        call("DELETE", listOf("api", "v3", "requests", "active", musicBrainzId), query = kindQuery(kind)),
    )

    suspend fun retryRequest(
        musicBrainzId: String,
        kind: DroppedNeedleRequestKind = DroppedNeedleRequestKind.UNKNOWN,
    ): DroppedNeedleAction = parseAction(
        call("POST", listOf("api", "v3", "requests", "retry", musicBrainzId), query = kindQuery(kind)),
    )

    /** Drop one row from the caller's history (a live row is cancelled, not cleared). */
    suspend fun clearHistory(
        musicBrainzId: String,
        kind: DroppedNeedleRequestKind = DroppedNeedleRequestKind.UNKNOWN,
    ): DroppedNeedleAction = parseAction(
        call("DELETE", listOf("api", "v3", "requests", "history", musicBrainzId), query = kindQuery(kind)),
    )

    private fun kindQuery(kind: DroppedNeedleRequestKind): List<Pair<String, String>> = when (kind) {
        DroppedNeedleRequestKind.ALBUM -> listOf("kind" to "album")
        DroppedNeedleRequestKind.TRACK -> listOf("kind" to "track")
        // No kind known: the server's own default (album) is the only guess worth sending.
        DroppedNeedleRequestKind.UNKNOWN -> emptyList()
    }

    /**
     * Cover art needs the session too, so the app's image loader sends the token as a header;
     * the token never becomes part of this URL.
     */
    fun coverUrl(releaseGroupId: String, size: Int? = 250): String {
        val builder = base.newBuilder()
            .addPathSegments("api/v3/covers/release-group")
            .addPathSegment(releaseGroupId)
        size?.let { builder.addQueryParameter("size", it.toString()) }
        return builder.build().toString()
    }

    /** The edition's cover, for a track request, which carries a release id and no group. */
    fun releaseCoverUrl(releaseId: String, size: Int? = 250): String {
        val builder = base.newBuilder()
            .addPathSegments("api/v3/covers/release")
            .addPathSegment(releaseId)
        size?.let { builder.addQueryParameter("size", it.toString()) }
        return builder.build().toString()
    }

    private fun url(segments: List<String>, query: List<Pair<String, String>>): HttpUrl {
        val builder = base.newBuilder()
        segments.forEach { builder.addPathSegment(it) }
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build()
    }

    private suspend fun call(
        method: String,
        segments: List<String>,
        query: List<Pair<String, String>> = emptyList(),
        body: JSONObject? = null,
        authenticated: Boolean = true,
    ): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url(segments, query))
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
        if (authenticated) {
            val token = config.token
                ?: throw DroppedNeedleException.Auth("Sign in to DroppedNeedle first.")
            builder.header("Authorization", "Bearer $token")
        }
        val payload = body?.toString()
        val request = when (method) {
            "GET" -> builder.get().build()
            "DELETE" -> builder.delete().build()
            else -> builder.method(method, (payload ?: "").toRequestBody(JSON)).build()
        }
        val response = try {
            http.newCall(request).execute()
        } catch (e: java.io.IOException) {
            throw DroppedNeedleNetworkException("Could not reach ${config.baseUrl}", e)
        }
        response.use { answer ->
            val text = answer.body.string()
            if (!answer.isSuccessful) {
                throw droppedNeedleFailure(answer.code, text, answer.header("Retry-After"))
            }
            if (text.isBlank()) return@use JSONObject()
            try {
                JSONObject(text)
            } catch (e: org.json.JSONException) {
                throw DroppedNeedleException.Protocol("Not a DroppedNeedle response: ${e.message}")
            }
        }
    }

    private companion object {
        const val USER_AGENT = "Sonora-Android"
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

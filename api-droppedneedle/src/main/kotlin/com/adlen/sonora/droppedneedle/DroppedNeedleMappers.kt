// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import org.json.JSONObject

/*
 * The server's JSON, read field by field. Unknown enum values degrade to UNKNOWN rather than
 * dropping the row: a newer server must never make a request disappear from the screen.
 */

internal fun parseSearch(root: JSONObject): DroppedNeedleSearch = DroppedNeedleSearch(
    artists = root.hits("artists", DroppedNeedleHitKind.ARTIST),
    albums = root.hits("albums", DroppedNeedleHitKind.ALBUM),
    tracks = root.hits("tracks", DroppedNeedleHitKind.TRACK),
    artistHealth = searchHealth(root.text("artist_status")),
    albumHealth = searchHealth(root.text("album_status")),
    trackHealth = searchHealth(root.text("track_status")),
)

private fun JSONObject.hits(key: String, kind: DroppedNeedleHitKind): List<DroppedNeedleHit> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        array.optJSONObject(i)?.let { hit(it, kind) }
    }
}

private fun hit(root: JSONObject, fallbackKind: DroppedNeedleHitKind): DroppedNeedleHit? {
    val title = root.text("title") ?: return null
    val kind = when (root.text("kind")) {
        "artist" -> DroppedNeedleHitKind.ARTIST
        "album" -> DroppedNeedleHitKind.ALBUM
        "track" -> DroppedNeedleHitKind.TRACK
        // No `kind` at all: the bucket it came in is the answer.
        null -> fallbackKind
        else -> return null
    }
    val remote = root.optJSONObject("remote_track")?.let(::remoteTrack)
    val libraryTrack = root.optJSONObject("track")
    return DroppedNeedleHit(
        kind = kind,
        title = title,
        artist = root.text("artist"),
        year = root.intOrNull("year"),
        musicBrainzId = root.text("musicbrainz_id"),
        libraryId = root.text("id"),
        inLibrary = root.optBoolean("in_library"),
        requested = root.optBoolean("requested"),
        score = root.optInt("score"),
        disambiguation = root.text("disambiguation"),
        typeInfo = root.text("type_info"),
        // Covers are served by MusicBrainz id: an album is its own release group, and a track
        // borrows the release group of the album it sits on.
        coverReleaseGroupId = root.text("musicbrainz_id")?.takeIf { kind != DroppedNeedleHitKind.TRACK }
            ?: remote?.releaseGroupMbid
            ?: libraryTrack?.text("release_group_mbid"),
        remoteTrack = remote,
        artMissing = root.optBoolean("art_missing"),
    )
}

private fun remoteTrack(root: JSONObject): DroppedNeedleRemoteTrack? {
    val releaseGroup = root.text("release_group_mbid") ?: return null
    // `release_mbid` is required upstream; a missing one cannot be requested as this track.
    val release = root.text("release_mbid") ?: return null
    return DroppedNeedleRemoteTrack(
        releaseGroupMbid = releaseGroup,
        releaseMbid = release,
        albumTitle = root.text("album_title"),
        artistMbid = root.text("artist_mbid"),
        durationSeconds = root.longOrNull("duration_seconds"),
    )
}

private fun searchHealth(raw: String?): DroppedNeedleSearchHealth = when (raw) {
    "ok" -> DroppedNeedleSearchHealth.OK
    "partial" -> DroppedNeedleSearchHealth.PARTIAL
    "timeout" -> DroppedNeedleSearchHealth.TIMEOUT
    "error" -> DroppedNeedleSearchHealth.ERROR
    "stale" -> DroppedNeedleSearchHealth.STALE
    else -> DroppedNeedleSearchHealth.UNKNOWN
}

internal fun parseFollow(root: JSONObject): DroppedNeedleFollowStatus =
    DroppedNeedleFollowStatus(
        followed = root.optBoolean("followed"),
        autoDownload = root.optBoolean("auto_download"),
        autoDownloadState = root.text("auto_download_state"),
    )

internal fun parseCutoff(root: JSONObject): DroppedNeedleCutoff {
    val array = root.optJSONArray("items") ?: org.json.JSONArray()
    val items = (0 until array.length()).mapNotNull { i ->
        val row = array.optJSONObject(i) ?: return@mapNotNull null
        val mbid = row.text("release_group_mbid") ?: return@mapNotNull null
        DroppedNeedleCutoffItem(
            releaseGroupMbid = mbid,
            albumTitle = row.text("album_title"),
            artistName = row.text("artist_name"),
            artistMbid = row.text("artist_mbid"),
            year = row.intOrNull("year"),
            currentTier = row.text("current_tier").orEmpty(),
            trackCount = row.longOrNull("track_count") ?: 0,
        )
    }
    return DroppedNeedleCutoff(
        items = items,
        cutoff = root.text("cutoff").orEmpty(),
        upgradeAllowed = root.optBoolean("upgrade_allowed"),
    )
}

internal fun parseUpgrade(root: JSONObject): DroppedNeedleUpgrade =
    DroppedNeedleUpgrade(status = root.text("status").orEmpty(), taskId = root.text("task_id"))

internal fun parseArtistReleases(root: JSONObject): DroppedNeedleArtistReleases =
    DroppedNeedleArtistReleases(
        albums = root.releases("albums"),
        eps = root.releases("eps"),
        singles = root.releases("singles"),
        warming = root.optBoolean("warming"),
        hasMore = root.optBoolean("has_more"),
    )

private fun JSONObject.releases(key: String): List<DroppedNeedleRelease> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val row = array.optJSONObject(i) ?: return@mapNotNull null
        val id = row.text("id") ?: return@mapNotNull null
        DroppedNeedleRelease(
            id = id,
            title = row.text("title").orEmpty(),
            year = row.intOrNull("year"),
            type = row.text("type"),
            inLibrary = row.optBoolean("in_library"),
            requested = row.optBoolean("requested"),
        )
    }
}

internal fun parseLogin(root: JSONObject): DroppedNeedleLogin? {
    val token = root.text("token") ?: return null
    val user = root.optJSONObject("user") ?: return null
    return DroppedNeedleLogin(token = token, account = account(user))
}

private fun account(root: JSONObject): DroppedNeedleAccount = DroppedNeedleAccount(
    id = root.text("id").orEmpty(),
    displayName = root.text("display_name") ?: root.text("username") ?: "",
    username = root.text("username"),
    role = root.text("role"),
)

internal fun parseDeviceToken(root: JSONObject): DroppedNeedleDeviceToken? {
    val token = root.text("token") ?: return null
    val id = root.text("id") ?: return null
    return DroppedNeedleDeviceToken(
        id = id,
        label = root.text("label").orEmpty(),
        token = token,
        expiresAt = root.longOrNull("expires_at") ?: 0L,
    )
}

internal fun parseIntake(root: JSONObject): DroppedNeedleIntake = DroppedNeedleIntake(
    success = root.optBoolean("success"),
    message = root.text("message").orEmpty(),
    musicBrainzId = root.text("musicbrainz_id").orEmpty(),
    status = requestStatus(root.text("status")),
    taskId = root.text("task_id"),
)

internal fun parseAction(root: JSONObject): DroppedNeedleAction = DroppedNeedleAction(
    success = root.optBoolean("success"),
    message = root.text("message").orEmpty(),
)

internal fun parseRequests(root: JSONObject): List<DroppedNeedleRequest> {
    val array = root.optJSONArray("items") ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        array.optJSONObject(i)?.let(::request)
    }
}

internal fun parseHistory(root: JSONObject): DroppedNeedleHistory = DroppedNeedleHistory(
    items = parseRequests(root),
    page = root.optInt("page", 1),
    pageSize = root.optInt("page_size", 0),
    total = root.optInt("total", 0),
    totalPages = root.optInt("total_pages", 1),
)

private fun request(root: JSONObject): DroppedNeedleRequest? {
    val mbid = root.text("musicbrainz_id") ?: return null
    return DroppedNeedleRequest(
        musicBrainzId = mbid,
        artistName = root.text("artist_name").orEmpty(),
        albumTitle = root.text("album_title").orEmpty(),
        trackTitle = root.text("track_title"),
        artistMbid = root.text("artist_mbid"),
        releaseMbid = root.text("release_mbid"),
        kind = when (root.text("request_kind")) {
            "album" -> DroppedNeedleRequestKind.ALBUM
            "track" -> DroppedNeedleRequestKind.TRACK
            else -> DroppedNeedleRequestKind.UNKNOWN
        },
        status = requestStatus(root.text("status")),
        origin = when (root.text("origin")) {
            "user" -> DroppedNeedleOrigin.USER
            "follow" -> DroppedNeedleOrigin.FOLLOW
            else -> DroppedNeedleOrigin.UNKNOWN
        },
        requestedAt = root.longOrNull("requested_at") ?: 0L,
        completedAt = root.longOrNull("completed_at"),
        progress = root.doubleOrNull("progress"),
        eta = root.longOrNull("eta"),
        size = root.longOrNull("size"),
        sizeRemaining = root.longOrNull("size_remaining"),
        errorMessage = root.text("error_message"),
        requestedByName = root.text("requested_by_name"),
        requesterCount = root.optInt("requester_count"),
        protocol = root.text("protocol"),
        quality = root.text("quality"),
        inLibrary = root.booleanOrNull("in_library"),
        durationSeconds = root.longOrNull("duration_seconds"),
        albumVersionOnly = root.booleanOrNull("album_version_only"),
    )
}

internal fun requestStatus(raw: String?): DroppedNeedleRequestStatus = when (raw) {
    "pending" -> DroppedNeedleRequestStatus.PENDING
    "queued" -> DroppedNeedleRequestStatus.QUEUED
    "downloading" -> DroppedNeedleRequestStatus.DOWNLOADING
    "awaiting_approval" -> DroppedNeedleRequestStatus.AWAITING_APPROVAL
    "cancelling" -> DroppedNeedleRequestStatus.CANCELLING
    "cancelled" -> DroppedNeedleRequestStatus.CANCELLED
    "failed" -> DroppedNeedleRequestStatus.FAILED
    "imported" -> DroppedNeedleRequestStatus.IMPORTED
    "incomplete" -> DroppedNeedleRequestStatus.INCOMPLETE
    "rejected" -> DroppedNeedleRequestStatus.REJECTED
    else -> DroppedNeedleRequestStatus.UNKNOWN
}

internal fun JSONObject.text(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.intOrNull(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

private fun JSONObject.longOrNull(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

private fun JSONObject.doubleOrNull(key: String): Double? =
    if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

private fun JSONObject.booleanOrNull(key: String): Boolean? =
    if (!has(key) || isNull(key)) null else optBoolean(key)

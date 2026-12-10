// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

/**
 * A DroppedNeedle server: its site root (never the `/subsonic` address) and the companion
 * session token minted for this app. The token is a bearer credential, so it stays out of
 * URLs, logs and bug reports.
 */
data class DroppedNeedleConfig(
    val baseUrl: String,
    val token: String? = null,
) {
    fun normalized(): DroppedNeedleConfig {
        var url = baseUrl.trim().trimEnd('/')
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
        return copy(baseUrl = "$url/", token = token?.trim()?.takeIf { it.isNotBlank() })
    }

    companion object {
        /** The `subsonic` path segment DroppedNeedle serves its OpenSubsonic API under. */
        private const val SUBSONIC = "/subsonic"

        /**
         * Where the v3 API lives when the Subsonic address is all we have. The app stores
         * `…/subsonic/` for DroppedNeedle, so the site root is that address with the segment
         * removed — including behind a reverse proxy sub-path. Null for any other server.
         */
        fun siteRoot(subsonicBaseUrl: String): String? {
            val url = subsonicBaseUrl.trim().trimEnd('/')
            if (!url.endsWith(SUBSONIC, ignoreCase = true)) return null
            return url.dropLast(SUBSONIC.length).trimEnd('/') + "/"
        }
    }
}

/** One Server-Sent Event: its `event:` name and its `data:` JSON, unparsed. */
data class DroppedNeedleEvent(val name: String, val data: String)

/** Whether this account follows an artist, and whether new releases auto-download. */
data class DroppedNeedleFollowStatus(
    val followed: Boolean = false,
    val autoDownload: Boolean = false,
    /** `none`, `pending`, `granted`, `rejected`... as the server reports it. */
    val autoDownloadState: String? = null,
)

/** One album below the server's quality cutoff, with the worst tier it holds. */
data class DroppedNeedleCutoffItem(
    val releaseGroupMbid: String,
    val albumTitle: String? = null,
    val artistName: String? = null,
    val artistMbid: String? = null,
    val year: Int? = null,
    val currentTier: String = "",
    val trackCount: Long = 0,
)

/** The upgrade worklist: albums below [cutoff], if [upgradeAllowed]. */
data class DroppedNeedleCutoff(
    val items: List<DroppedNeedleCutoffItem> = emptyList(),
    val cutoff: String = "",
    val upgradeAllowed: Boolean = false,
)

/** What an upgrade ask did: `queued`, or `satisfied` when nothing needed fetching. */
data class DroppedNeedleUpgrade(val status: String, val taskId: String? = null) {
    val queued: Boolean get() = status == "queued"
}

/** One MusicBrainz or library hit from the v3 search. */
data class DroppedNeedleHit(
    val kind: DroppedNeedleHitKind,
    val title: String,
    val artist: String? = null,
    val year: Int? = null,
    val musicBrainzId: String? = null,
    val libraryId: String? = null,
    val inLibrary: Boolean = false,
    val requested: Boolean = false,
    val score: Int = 0,
    val disambiguation: String? = null,
    val typeInfo: String? = null,
    /** Release group whose cover to ask for, when the hit has one. */
    val coverReleaseGroupId: String? = null,
    /** What an exact-track request needs; present only for a song the library lacks. */
    val remoteTrack: DroppedNeedleRemoteTrack? = null,
    val artMissing: Boolean = false,
) {
    /** A row the app can offer to fetch: absent from the library and not already asked for. */
    val canRequest: Boolean get() = !inLibrary && !requested
}

enum class DroppedNeedleHitKind { ARTIST, ALBUM, TRACK }

/** MusicBrainz health for one search bucket: the page still renders library hits. */
enum class DroppedNeedleSearchHealth { OK, PARTIAL, TIMEOUT, ERROR, STALE, UNKNOWN }

data class DroppedNeedleSearch(
    val artists: List<DroppedNeedleHit> = emptyList(),
    val albums: List<DroppedNeedleHit> = emptyList(),
    val tracks: List<DroppedNeedleHit> = emptyList(),
    val artistHealth: DroppedNeedleSearchHealth = DroppedNeedleSearchHealth.UNKNOWN,
    val albumHealth: DroppedNeedleSearchHealth = DroppedNeedleSearchHealth.UNKNOWN,
    val trackHealth: DroppedNeedleSearchHealth = DroppedNeedleSearchHealth.UNKNOWN,
) {
    val isEmpty: Boolean get() = artists.isEmpty() && albums.isEmpty() && tracks.isEmpty()
}

/** The release a remote track is shown under; requesting the song needs these ids. */
data class DroppedNeedleRemoteTrack(
    val releaseGroupMbid: String,
    val releaseMbid: String,
    val albumTitle: String? = null,
    val artistMbid: String? = null,
    val durationSeconds: Long? = null,
)

/** One release group of an artist's discography, as the catalog page lists it. */
data class DroppedNeedleRelease(
    val id: String,
    val title: String,
    val year: Int? = null,
    val type: String? = null,
    val inLibrary: Boolean = false,
    val requested: Boolean = false,
)

/** A page of one artist's releases; [warming] means MusicBrainz is still being fetched. */
data class DroppedNeedleArtistReleases(
    val albums: List<DroppedNeedleRelease> = emptyList(),
    val eps: List<DroppedNeedleRelease> = emptyList(),
    val singles: List<DroppedNeedleRelease> = emptyList(),
    val warming: Boolean = false,
    val hasMore: Boolean = false,
) {
    val items: List<DroppedNeedleRelease> get() = albums + eps + singles

    /** Releases the library lacks and nobody has asked for yet. */
    val missing: List<DroppedNeedleRelease> get() = items.filter { !it.inLibrary && !it.requested }
}

data class DroppedNeedleAccount(
    val id: String,
    val displayName: String,
    val username: String? = null,
    val role: String? = null,
)

/** The one-time answer to a password sign-in: the session token, then the account. */
data class DroppedNeedleLogin(
    val token: String,
    val account: DroppedNeedleAccount,
)

/** A companion token, named after this app so the user can revoke it from the browser. */
data class DroppedNeedleDeviceToken(
    val id: String,
    val label: String,
    val token: String,
    val expiresAt: Long,
)

data class DroppedNeedleIntake(
    val success: Boolean,
    val message: String,
    val musicBrainzId: String,
    val status: DroppedNeedleRequestStatus,
    val taskId: String? = null,
)

data class DroppedNeedleAction(
    val success: Boolean,
    val message: String,
)

/** One album or song request, live or historical. */
data class DroppedNeedleRequest(
    val musicBrainzId: String,
    val artistName: String,
    val albumTitle: String,
    /** The song's own title, for a track ask; absent on album rows. */
    val trackTitle: String? = null,
    val artistMbid: String? = null,
    val releaseMbid: String? = null,
    val kind: DroppedNeedleRequestKind = DroppedNeedleRequestKind.UNKNOWN,
    val status: DroppedNeedleRequestStatus = DroppedNeedleRequestStatus.UNKNOWN,
    val origin: DroppedNeedleOrigin = DroppedNeedleOrigin.UNKNOWN,
    val requestedAt: Long = 0,
    val completedAt: Long? = null,
    val progress: Double? = null,
    val eta: Long? = null,
    val size: Long? = null,
    val sizeRemaining: Long? = null,
    val errorMessage: String? = null,
    val requestedByName: String? = null,
    val requesterCount: Int = 0,
    val protocol: String? = null,
    val quality: String? = null,
    val inLibrary: Boolean? = null,
    val durationSeconds: Long? = null,
    val albumVersionOnly: Boolean? = null,
) {
    /** Rows the caller can still act on (cancel). */
    val isActive: Boolean
        get() = status in ACTIVE

    /** Rows the caller can retry, or clear from history. */
    val isTerminal: Boolean
        get() = status in TERMINAL

    private companion object {
        val ACTIVE = setOf(
            DroppedNeedleRequestStatus.PENDING,
            DroppedNeedleRequestStatus.QUEUED,
            DroppedNeedleRequestStatus.DOWNLOADING,
            DroppedNeedleRequestStatus.AWAITING_APPROVAL,
            DroppedNeedleRequestStatus.CANCELLING,
            DroppedNeedleRequestStatus.UNKNOWN,
        )
        val TERMINAL = setOf(
            DroppedNeedleRequestStatus.IMPORTED,
            DroppedNeedleRequestStatus.FAILED,
            DroppedNeedleRequestStatus.CANCELLED,
            DroppedNeedleRequestStatus.INCOMPLETE,
            DroppedNeedleRequestStatus.REJECTED,
        )
    }
}

enum class DroppedNeedleRequestStatus {
    PENDING,
    QUEUED,
    DOWNLOADING,
    AWAITING_APPROVAL,
    CANCELLING,
    CANCELLED,
    FAILED,
    IMPORTED,
    INCOMPLETE,
    REJECTED,

    /** A status this app's version does not know yet: shown as-is, never as success. */
    UNKNOWN,
}

enum class DroppedNeedleRequestKind { ALBUM, TRACK, UNKNOWN }

enum class DroppedNeedleOrigin { USER, FOLLOW, UNKNOWN }

/** One page of request history; the server slices it and reports the total. */
data class DroppedNeedleHistory(
    val items: List<DroppedNeedleRequest>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
) {
    val hasNext: Boolean get() = page < totalPages
}

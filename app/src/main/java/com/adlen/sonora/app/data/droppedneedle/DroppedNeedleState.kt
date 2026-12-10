// Sonora, a fork of Myspoti, GPL-3.0.
package com.adlen.sonora.app.data.droppedneedle

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.adlen.sonora.droppedneedle.DroppedNeedleClient
import com.adlen.sonora.droppedneedle.DroppedNeedleCutoff
import com.adlen.sonora.droppedneedle.DroppedNeedleCutoffItem
import com.adlen.sonora.droppedneedle.DroppedNeedleException
import com.adlen.sonora.droppedneedle.DroppedNeedleHit
import com.adlen.sonora.droppedneedle.DroppedNeedleHitKind
import com.adlen.sonora.droppedneedle.DroppedNeedleHistory
import com.adlen.sonora.droppedneedle.DroppedNeedleNetworkException
import com.adlen.sonora.droppedneedle.DroppedNeedleRequest
import com.adlen.sonora.droppedneedle.DroppedNeedleSearch
import com.adlen.sonora.droppedneedle.DroppedNeedleSearchHealth
import com.adlen.sonora.droppedneedle.DroppedNeedleSettings
import com.adlen.sonora.host.android.SonoraRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The requests screen's state, outside Compose: the link, the catalog search and the asks.
 * Every call goes through [DroppedNeedleClient], so a refused token is one place to handle
 * (the screen asks for the account again) and playback is never involved.
 */
class DroppedNeedleState(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    var link by mutableStateOf(DroppedNeedleSettings.load(context))
        private set

    /** The link exists but the server refused the token: sign in again. */
    var needsSignIn by mutableStateOf(false)
        private set

    var searchQuery by mutableStateOf("")
        private set
    var searching by mutableStateOf(false)
        private set
    var results by mutableStateOf<DroppedNeedleSearch?>(null)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set

    var active by mutableStateOf<List<DroppedNeedleRequest>>(emptyList())
        private set
    var history by mutableStateOf<DroppedNeedleHistory?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** A message from the server (a request accepted, a cancel refused), shown once. */
    var message by mutableStateOf<String?>(null)

    /** The upgrade worklist, for a Trusted or Admin account. */
    var upgrades by mutableStateOf<DroppedNeedleCutoff?>(null)
        private set
    var loadingUpgrades by mutableStateOf(false)
        private set
    var upgradeError by mutableStateOf<String?>(null)
        private set
    var upgradeBusy by mutableStateOf<String?>(null)
        private set

    /** Upgrades are the server's own policy: only a Trusted or Admin account may ask. */
    val canUpgrade: Boolean get() = link?.canUpgrade == true

    /** The MusicBrainz id currently being asked for, so its button shows the wait. */
    var busy by mutableStateOf<String?>(null)
        private set

    private var searchJob: Job? = null
    private var eventsJob: Job? = null

    /** An event arrived while a reload was in flight: run one more when it ends. */
    private var refreshQueued = false

    /**
     * History rows that are not also live rows: the server lists a live ask in both, and the
     * screen would otherwise show the same request twice.
     */
    val historyOnly: List<DroppedNeedleRequest>
        get() = history?.items.orEmpty().filterNot { row ->
            active.any { it.musicBrainzId == row.musicBrainzId }
        }

    private val client: DroppedNeedleClient?
        get() = SonoraRuntime.droppedNeedle(context)

    /** The link changed (signed in, unlinked): start over from the saved token. */
    fun onLinkChanged(link: DroppedNeedleSettings.Link?) {
        this.link = link
        needsSignIn = false
        error = null
        if (link == null) {
            stopEvents()
            active = emptyList()
            history = null
            results = null
            searchError = null
            upgrades = null
            upgradeError = null
            loading = false
        } else {
            reload()
            // A query typed before the link existed never reached the server: run it now.
            if (searchQuery.trim().length >= 2) onQueryChange(searchQuery)
        }
    }

    /**
     * Follow the server's event stream while the asks are on screen: the list refreshes the
     * moment an ask or its download moves, instead of waiting for the next poll.
     */
    fun watchEvents() {
        if (eventsJob?.isActive == true) return
        val client = client ?: return
        eventsJob = scope.launch {
            // A proxy or a restart ends the stream; reconnect while the screen is open.
            while (true) {
                try {
                    client.streamEvents { event ->
                        if (event.name !in REFRESH_EVENTS) return@streamEvents
                        // Never lose an event to a reload already in flight: queue one more.
                        if (loading) refreshQueued = true else reload()
                    }
                    kotlinx.coroutines.delay(2_000)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    android.util.Log.w("DroppedNeedle", "event stream closed", e)
                    kotlinx.coroutines.delay(5_000)
                }
            }
        }
    }

    fun stopEvents() {
        eventsJob?.cancel()
        eventsJob = null
        refreshQueued = false
    }

    /** Live asks and the first history page. */
    fun reload() {
        val client = client
        if (client == null) {
            loading = false
            return
        }
        scope.launch {
            loading = true
            try {
                val live = client.activeRequests()
                val page = client.history(page = 1, pageSize = PAGE_SIZE)
                active = live
                history = page
                error = null
                needsSignIn = false
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
                error = e.userMessage
            } catch (e: Throwable) {
                error = messageFor(e)
            } finally {
                loading = false
                if (refreshQueued) {
                    refreshQueued = false
                    reload()
                }
            }
        }
    }

    /**
     * Ask only for the live-ask count; when it moved, a full reload follows. The server emits
     * no event for a *new* awaiting-approval ask, so this is what notices another client's ask.
     */
    fun refreshCount() {
        val client = client ?: return
        scope.launch {
            val count = runCatching { client.activeCount() }.getOrNull() ?: return@launch
            if (count != active.size && !loading) reload()
        }
    }

    /** Albums below the server's cutoff, worst first. */
    fun loadUpgrades() {
        val client = client
        if (client == null || !canUpgrade) return
        scope.launch {
            loadingUpgrades = true
            try {
                upgrades = client.cutoffUnmet()
                upgradeError = null
                needsSignIn = false
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
                upgradeError = e.userMessage
            } catch (e: DroppedNeedleException.Forbidden) {
                upgradeError = e.userMessage
            } catch (e: Throwable) {
                upgradeError = messageFor(e)
            } finally {
                loadingUpgrades = false
            }
        }
    }

    /** Ask for a better copy of one album; the server says whether it queued anything. */
    fun upgrade(item: DroppedNeedleCutoffItem) {
        val client = client ?: return
        if (upgradeBusy != null) return
        upgradeBusy = item.releaseGroupMbid
        scope.launch {
            try {
                val answer = client.upgradeAlbum(
                    releaseGroupMbid = item.releaseGroupMbid,
                    artistName = item.artistName.orEmpty(),
                    albumTitle = item.albumTitle.orEmpty(),
                    artistMbid = item.artistMbid,
                    year = item.year,
                )
                message = context.getString(
                    if (answer.queued) com.adlen.sonora.engine.R.string.droppedneedle_upgrade_queued
                    else com.adlen.sonora.engine.R.string.droppedneedle_upgrade_satisfied,
                )
                loadUpgrades()
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
                message = e.userMessage
            } catch (e: Throwable) {
                message = messageFor(e)
            } finally {
                upgradeBusy = null
            }
        }
    }

    fun loadMoreHistory() {
        val client = client ?: return
        val current = history ?: return
        if (!current.hasNext || loadingMore) return
        scope.launch {
            loadingMore = true
            try {
                val next = client.history(page = current.page + 1, pageSize = current.pageSize)
                history = next.copy(items = current.items + next.items)
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
            } catch (e: Throwable) {
                error = messageFor(e)
            } finally {
                loadingMore = false
            }
        }
    }

    /** Typing waits for a pause, so a search is not one call per letter. */
    fun onQueryChange(value: String) {
        searchQuery = value
        searchJob?.cancel()
        val query = value.trim()
        if (query.length < 2) {
            results = null
            searchError = null
            searching = false
            return
        }
        searchJob = scope.launch {
            delay(350)
            searching = true
            searchError = null
            try {
                var attempt = 0
                while (true) {
                    val answer = client?.search(query) ?: break
                    results = answer
                    // MusicBrainz streams its songs in: the first answer can be "partial" with no
                    // tracks yet. Show what arrived and ask again shortly, as the web UI does.
                    val partial = answer.artistHealth == DroppedNeedleSearchHealth.PARTIAL ||
                        answer.albumHealth == DroppedNeedleSearchHealth.PARTIAL ||
                        answer.trackHealth == DroppedNeedleSearchHealth.PARTIAL
                    if (!partial || attempt >= MAX_PARTIAL_RETRIES) break
                    attempt++
                    delay(1_200L * attempt)
                }
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
                searchError = e.userMessage
            } catch (e: Throwable) {
                searchError = messageFor(e)
            } finally {
                searching = false
            }
        }
    }

    /** Ask for one album or one exact song; the row shows the server's own answer. */
    fun request(hit: DroppedNeedleHit) {
        val client = client ?: return
        val mbid = hit.musicBrainzId ?: return
        if (busy != null) return
        scope.launch {
            busy = mbid
            try {
                val intake = when (hit.kind) {
                    DroppedNeedleHitKind.ALBUM -> client.requestAlbum(
                        releaseGroupMbid = mbid,
                        artist = hit.artist.orEmpty(),
                        album = hit.title,
                        year = hit.year,
                    )
                    DroppedNeedleHitKind.TRACK -> {
                        val remote = hit.remoteTrack ?: return@launch
                        client.requestTrack(
                            recordingMbid = mbid,
                            trackTitle = hit.title,
                            artistName = hit.artist.orEmpty(),
                            albumTitle = remote.albumTitle,
                            releaseMbid = remote.releaseMbid,
                            releaseGroupMbid = remote.releaseGroupMbid,
                            durationSeconds = remote.durationSeconds,
                        )
                    }
                    DroppedNeedleHitKind.ARTIST -> return@launch
                }
                // A track ask may answer with the status only: say it landed either way.
                message = intake.message.takeIf { it.isNotBlank() }
                    ?: context.getString(com.adlen.sonora.engine.R.string.droppedneedle_request_sent)
                markRequested(mbid)
                reload()
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
                message = e.userMessage
            } catch (e: Throwable) {
                message = messageFor(e)
            } finally {
                busy = null
            }
        }
    }

    fun cancel(request: DroppedNeedleRequest) =
        change(request) { it.cancelRequest(request.musicBrainzId, request.kind) }

    fun retry(request: DroppedNeedleRequest) =
        change(request) { it.retryRequest(request.musicBrainzId, request.kind) }

    fun removeFromHistory(request: DroppedNeedleRequest) =
        change(request) { it.clearHistory(request.musicBrainzId, request.kind) }

    private fun change(
        request: DroppedNeedleRequest,
        action: suspend (DroppedNeedleClient) -> com.adlen.sonora.droppedneedle.DroppedNeedleAction,
    ) {
        val client = client ?: return
        if (busy != null) return
        scope.launch {
            busy = request.musicBrainzId
            try {
                val answer = action(client)
                message = answer.message.takeIf { it.isNotBlank() }
                reload()
            } catch (e: DroppedNeedleException.Auth) {
                needsSignIn = true
                message = e.userMessage
            } catch (e: Throwable) {
                message = messageFor(e)
            } finally {
                busy = null
            }
        }
    }

    private fun markRequested(mbid: String) {
        val current = results ?: return
        fun List<DroppedNeedleHit>.flip(): List<DroppedNeedleHit> =
            map { if (it.musicBrainzId == mbid) it.copy(requested = true) else it }
        results = current.copy(albums = current.albums.flip(), tracks = current.tracks.flip())
    }

    private fun messageFor(e: Throwable): String = when (e) {
        is DroppedNeedleException -> e.userMessage
        is DroppedNeedleNetworkException -> e.userMessage
        else -> e.message ?: "Could not reach DroppedNeedle."
    }

    /** The bearer token the image loader must send with a cover request. */
    val token: String? get() = link?.token

    /** A search hit's cover, by release group: albums are their own group. */
    fun coverUrl(hit: DroppedNeedleHit): String? =
        hit.coverReleaseGroupId?.let { client?.coverUrl(it) }

    /** A request row's cover: the release group for an album, the edition for a song. */
    fun coverUrl(row: DroppedNeedleRequest): String? = when {
        row.kind == com.adlen.sonora.droppedneedle.DroppedNeedleRequestKind.ALBUM ->
            client?.coverUrl(row.musicBrainzId)
        row.releaseMbid != null -> row.releaseMbid?.let { client?.releaseCoverUrl(it) }
        else -> null
    }

    private companion object {
        const val PAGE_SIZE = 30

        /** How many times a `partial` search is asked again before its answer is taken as is. */
        const val MAX_PARTIAL_RETRIES = 3

        /** Events after which the asks or their downloads may have moved. */
        val REFRESH_EVENTS = setOf(
            "activity.changed",
            "downloads.changed",
            "download_progress",
            "request_imported",
            "requests_decided",
            "wanted_fulfilled",
            "wanted_auto_dispatched",
            "wanted_new_candidates",
            "auto_download_enqueued",
        )
    }
}

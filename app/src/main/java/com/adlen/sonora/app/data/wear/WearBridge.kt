// Sonora (https://github.com/cherifad/sonora), a fork of Myspoti (https://github.com/kota-zo/myspoti), GPL-3.0.
package com.adlen.sonora.app.data.wear

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.adlen.sonora.app.data.entity.SongsModel
import com.adlen.sonora.app.di.Graph
import com.adlen.sonora.api.PlayerState
import com.adlen.sonora.api.Queue
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * The phone end of the Wear companion: what is playing goes to the watch as a Data Layer item,
 * the watch's buttons come back as messages, and the artwork rides along as a small JPEG.
 *
 * The watch has no account and no network of its own (a companion, not a player), so everything
 * it shows is pushed from here. Nothing is sent while no watch is connected.
 */
object WearBridge {
    const val PATH_STATE = "/sonora/state"
    const val PATH_COMMAND = "/sonora/command"
    const val PATH_HELLO = "/sonora/hello"

    /** The watch redraws its progress bar from this, so a slow update is not a jump. */
    private const val STATE_INTERVAL_MS = 2_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var context: Context
    @Volatile private var started = false
    @Volatile private var lastSentAt = 0L
    /** The picture last pushed, by track uri: the same song does not send it twice. */
    private var artUri: String? = null
    private var artBytes: ByteArray? = null

    fun start(context: Context) {
        if (started) return
        started = true
        this.context = context.applicationContext

        Wearable.getMessageClient(this.context).addListener { message ->
            if (message.path == PATH_HELLO) publish(force = true)
            if (message.path == PATH_COMMAND) {
                runCatching { JSONObject(String(message.data)) }.getOrNull()?.let(::applyCommand)
            }
        }

        scope.launch {
            // The runtime starts after the Application (a session, a server probe): nothing to
            // read before it does.
            while (!com.adlen.sonora.host.android.SonoraRuntime.isStarted) delay(500)
            com.adlen.sonora.host.android.SonoraRuntime.api.player.state
                .collect { state -> publishIfDue(state, force = false) }
        }
    }

    private fun publishIfDue(state: PlayerState?, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSentAt < STATE_INTERVAL_MS) return
        lastSentAt = now
        publish(force)
    }

    /** Builds the item the watch reads: the track, the queue around it, and the picture. */
    private fun publish(force: Boolean = false) {
        scope.launch {
            if (!com.adlen.sonora.host.android.SonoraRuntime.isStarted) return@launch
            val state = com.adlen.sonora.host.android.SonoraRuntime.api.player.state.value
            val queue = com.adlen.sonora.host.android.SonoraRuntime.api.player.queue.value
            if (state == null) {
                send(state = null, queue = null, force = force)
                return@launch
            }
            val item = state.item ?: run { send(state, queue, force); return@launch }
            val uri = item.uri
            if (uri != artUri) {
                artUri = uri
                artBytes = null
                val url = item.imageUrl
                if (!url.isNullOrBlank()) artBytes = loadArt(url)
            }
            send(state, queue, force)
        }
    }

    private fun send(state: PlayerState?, queue: Queue?, force: Boolean) {
        val now = System.currentTimeMillis()
        val json = JSONObject().apply {
            put("playing", state != null && !state.isPaused)
            put("title", state?.item?.name.orEmpty())
            put("artist", state?.item?.artists?.joinToString(", ") { it.name }.orEmpty())
            put("album", state?.item?.album?.name.orEmpty())
            put("durationMs", state?.item?.durationMs ?: 0L)
            put("positionMs", state?.positionAt(now) ?: 0L)
            put("updatedAtMs", now)
            put("queue", JSONArray().apply {
                queue?.queued?.take(20)?.forEach { item ->
                    put(JSONObject().apply {
                        put("title", item.name)
                        put("artist", item.artists.joinToString(", ") { it.name })
                    })
                }
            })
        }
        val request = PutDataMapRequest.create(PATH_STATE).apply {
            dataMap.putString("json", json.toString())
            artBytes?.let { dataMap.putAsset("art", Asset.createFromBytes(it)) }
            setUrgent()
        }
        Wearable.getDataClient(context)
            .putDataItem(request.asPutDataRequest())
            .addOnFailureListener { com.adlen.sonora.host.android.Logbook.log("wear: state not sent: ${it.message}") }
    }

    /** Where the track is now, from the last position it reported. */
    private fun PlayerState.positionAt(now: Long): Long {
        if (isPaused) return positionMs
        val elapsed = (now - timestampMs).coerceAtLeast(0L)
        val end = item?.durationMs?.takeIf { it > 0 } ?: Long.MAX_VALUE
        return (positionMs + elapsed * speed).toLong().coerceAtMost(end)
    }

    private fun applyCommand(command: JSONObject) {
        if (!com.adlen.sonora.host.android.SonoraRuntime.isStarted) return
        when (command.optString("action")) {
            "play" -> scope.launch { runCatching { com.adlen.sonora.host.android.SonoraRuntime.api.player.resume() } }
            "pause" -> scope.launch { runCatching { com.adlen.sonora.host.android.SonoraRuntime.api.player.pause() } }
            "next" -> scope.launch { runCatching { com.adlen.sonora.host.android.SonoraRuntime.api.player.next() } }
            "previous" -> scope.launch { runCatching { com.adlen.sonora.host.android.SonoraRuntime.api.player.previous() } }
            "seek" -> {
                val ms = command.optLong("positionMs", 0L)
                scope.launch { runCatching { com.adlen.sonora.host.android.SonoraRuntime.api.player.seek(ms) } }
            }
            "open" -> {
                // A tap on a queued song: the watch sends its index in the list it was given.
                val index = command.optInt("index", -1)
                val queued = com.adlen.sonora.host.android.SonoraRuntime.api.player.queue.value?.queued.orEmpty()
                val item = queued.getOrNull(index) ?: return
                scope.launch { runCatching { com.adlen.sonora.host.android.SonoraRuntime.api.player.skipTo(item) } }
            }
        }
    }

    /** The cover, at watch size: 192 px is the whole screen on a small round one. */
    private suspend fun loadArt(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = java.net.URL(url).openStream().use { it.readBytes() }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            val side = 192
            val scaled = Bitmap.createScaledBitmap(bitmap, side, side, true)
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
                out.toByteArray()
            }
        }.getOrNull()
    }
}

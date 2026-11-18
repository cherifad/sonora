// Sonora (https://github.com/cherifad/sonora), a fork of Myspoti (https://github.com/kota-zo/myspoti), GPL-3.0.
package com.adlen.sonora.wear

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One queued song, as much as the watch shows of it. */
data class WearTrack(val title: String, val artist: String)

/**
 * What the phone last said. The position is extrapolated from [positionMs] and
 * [updatedAtMs] so the bar moves between two updates.
 */
data class WearState(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val queue: List<WearTrack> = emptyList(),
    val art: Bitmap? = null,
) {
    fun positionAt(nowMs: Long): Long {
        if (!playing) return positionMs
        val elapsed = (nowMs - updatedAtMs).coerceAtLeast(0L)
        val at = positionMs + elapsed
        return if (durationMs > 0) at.coerceAtMost(durationMs) else at
    }

    val hasSomething: Boolean get() = title.isNotBlank()
}

/**
 * The watch end of the companion: it reads the phone's state from the Data Layer item and sends
 * commands back as messages. There is no player here, only a remote.
 */
class WearLink(context: Context) {
    private val context = context.applicationContext
    private val _state = MutableStateFlow(WearState())
    val state: StateFlow<WearState> = _state.asStateFlow()

    private val listener = DataClient.OnDataChangedListener { events ->
        events.firstOrNull { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == PATH_STATE }
            ?.let { read(it.dataItem.uri) }
    }

    /**
     * Debug builds only: a sample state, so the screen can be captured (and the layout checked)
     * without a paired phone. The release app has no such path.
     */
    fun showDemo() {
        _state.value = WearState(
            title = "Night Drive",
            artist = "Deep Static",
            album = "Night Drive",
            playing = true,
            positionMs = 40_000,
            durationMs = 167_000,
            updatedAtMs = System.currentTimeMillis(),
            queue = listOf(WearTrack("Neon Line", "Deep Static"), WearTrack("Cruise Control", "Deep Static")),
            art = demoArt(),
        )
    }

    private fun demoArt(): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint().apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(0xFF3A3F8C.toInt(), 0xFF101014.toInt()), null,
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        return bitmap
    }

    fun start() {
        Wearable.getDataClient(context).addListener(listener)
        // The phone republishes on this hello, so a watch that just opened shows the song at once
        // instead of waiting for the next change.
        greet()
    }

    fun stop() {
        Wearable.getDataClient(context).removeListener(listener)
    }

    /** Asks the phone for the current state (a watch that just opened has none yet). */
    private fun greet() {
        Wearable.getNodeClient(context).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { node ->
                Wearable.getMessageClient(context).sendMessage(node.id, PATH_HELLO, ByteArray(0))
            }
        }
    }

    fun command(action: String, index: Int = -1, positionMs: Long = -1L) {
        val body = JSONObject().apply {
            put("action", action)
            if (index >= 0) put("index", index)
            if (positionMs >= 0) put("positionMs", positionMs)
        }.toString().toByteArray()
        Wearable.getNodeClient(context).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { node ->
                Wearable.getMessageClient(context).sendMessage(node.id, PATH_COMMAND, body)
            }
        }
    }

    private fun read(uri: Uri) {
        Wearable.getDataClient(context).getDataItem(uri).addOnSuccessListener { item ->
            val map = DataMapItem.fromDataItem(item).dataMap
            val json = runCatching { JSONObject(map.getString("json").orEmpty()) }.getOrNull() ?: return@addOnSuccessListener
            val queue = json.optJSONArray("queue")?.let { array: JSONArray ->
                (0 until array.length()).mapNotNull { i ->
                    array.optJSONObject(i)?.let { WearTrack(it.optString("title"), it.optString("artist")) }
                }
            }.orEmpty()
            val title = json.optString("title")
            val previous = _state.value
            _state.value = WearState(
                title = title,
                artist = json.optString("artist"),
                album = json.optString("album"),
                playing = json.optBoolean("playing"),
                positionMs = json.optLong("positionMs"),
                durationMs = json.optLong("durationMs"),
                updatedAtMs = json.optLong("updatedAtMs"),
                queue = queue,
                // A state without a picture keeps the last one while the track is the same; a new
                // track waits for its own asset instead of showing the previous cover.
                art = previous.art.takeIf { previous.title == title },
            )
            map.getAsset("art")?.let(::loadArt)
        }
    }

    /** The asset arrives as a file descriptor: decoded once, kept in the state. */
    private fun loadArt(asset: com.google.android.gms.wearable.Asset) {
        Wearable.getDataClient(context).getFdForAsset(asset).addOnSuccessListener { result ->
            val bitmap = runCatching { result.inputStream?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
            if (bitmap != null) _state.value = _state.value.copy(art = bitmap)
        }
    }

    companion object {
        private const val PATH_STATE = "/sonora/state"
        private const val PATH_COMMAND = "/sonora/command"
        private const val PATH_HELLO = "/sonora/hello"
    }
}

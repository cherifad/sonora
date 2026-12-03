package com.adlen.sonora.app.cli

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.adlen.sonora.host.android.SonoraRuntime
import com.adlen.sonora.app.di.SongPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * The command line's door (`adb shell am broadcast -a <package>.CLI -p <package> --es cmd … --es args64 …
 * --es req <id>`), see docs/cli.md and tools/sonora-cli. Only the adb shell may send it (DUMP), the
 * manifest turns it on in debug and beta builds only, and it answers nothing elsewhere. The reply goes
 * to `<external files>/cli/<req>.json` and, cut, to logcat under [TAG].
 */
class CliReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!enabled) return
        val cmd = intent.getStringExtra("cmd").orEmpty()
        val req = CliReply.safeRequestId(intent.getStringExtra("req")) ?: "last"
        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            val reply = try {
                val command = CliParser.parse(cmd, CliParser.args(intent.getStringExtra("args"), intent.getStringExtra("args64")))
                CliReply.ok(cmd, run(app, command))
            } catch (e: CliError) {
                CliReply.error(cmd, e.message.orEmpty())
            } catch (t: Throwable) {
                CliReply.error(cmd, CliMask.text(t.message ?: t.toString()))
            }
            runCatching {
                val dir = File(app.getExternalFilesDir(null), "cli").apply { mkdirs() }
                val tmp = File(dir, "$req.json.tmp")
                tmp.writeText(reply)
                tmp.renameTo(File(dir, "$req.json"))
            }.onFailure { Log.w(TAG, "$req: reply not written: $it") }
            Log.i(TAG, "$req $cmd ${reply.take(3500)}")
            // 1: the receiver answered (an absent or disabled one leaves 0), how tools/sonora-cli tells them apart.
            pending.resultCode = 1
            pending.resultData = if (reply.length < 1000) reply else null
            pending.finish()
        }
    }

    private suspend fun run(ctx: Context, c: CliCommand): JsonElement = when (c) {
        CliCommand.Status -> {
          // What the page streams now (bitrate, codec): one bridge call, for the mirror's quality check.
          val audio = withContext(Dispatchers.Main) { if (SonoraRuntime.isStarted) SonoraRuntime.spotify.player.audioInfo() else 0 to "" }
          onMain {
            val np = SongPlayer.nowPlaying.value
            buildJsonObject {
                put("package", ctx.packageName)
                put("version", com.adlen.sonora.engine.BuildConfig.VERSION_NAME)
                put("versionCode", com.adlen.sonora.engine.BuildConfig.VERSION_CODE)
                put("debug", com.adlen.sonora.engine.BuildConfig.DEBUG)
                put("beta", com.adlen.sonora.app.data.api.UpdateChecker.isBeta)
                put("signedIn", ctx.getSharedPreferences("sonora_prefs", Context.MODE_PRIVATE).getBoolean("LoggedIn", false))
                put("playing", SongPlayer.isPlaying())
                put("uri", np.uri)
                put("context", np.contextUri)
                put("positionMs", SongPlayer.getCurrentPosition())
                put("durationMs", SongPlayer.getDuration())
                // Who plays: the app's own player (a download or a file) or Spotify's engine.
                val local = com.adlen.sonora.app.di.LocalPlayer.active.value
                put("player", if (local) "local" else "engine")
                // The local player's own view: asked to play, and idle (stopped by an error), buffering, ready or ended.
                if (com.adlen.sonora.app.di.LocalPlayer.active.value) {
                    put("playWhenReady", com.adlen.sonora.app.di.LocalPlayer.playWhenReady())
                    put("playbackState", com.adlen.sonora.app.di.LocalPlayer.playbackState())
                }
                if (local) com.adlen.sonora.app.di.LocalPlayer.current()?.let { t ->
                    put("source", if (com.adlen.sonora.app.data.offline.OfflineStore.byLocalId(t.id) != null) "download" else "file")
                }
                put("ui", nav.subscriptionCount.value > 0)
                // The Connect mirror ("Count extension plays on Spotify") and the page under it.
                put("mirror", buildJsonObject {
                    val m = com.adlen.sonora.app.di.ConnectMirror.status()
                    put("on", m.on); put("running", m.running); put("handedAway", m.handedAway); put("landed", m.landed)
                    m.uri?.let { put("uri", it) }; m.paused?.let { put("paused", it) }
                    m.webPositionMs?.let { put("webPositionMs", it) }; m.failedUri?.let { put("failedUri", it) }
                    if (SonoraRuntime.isStarted) {
                        val page = SonoraRuntime.spotify.player
                        val s = page.state.value
                        put("pageUri", s?.item?.uri ?: "")
                        put("pagePaused", s?.isPaused ?: true)
                        put("pagePositionMs", s?.positionAt(System.currentTimeMillis()) ?: 0L)
                        put("hushed", page.localMute)
                        put("quality", page.streamingLevel)
                        put("bitrate", audio.first); put("codec", audio.second)
                        put("playsElsewhere", page.playsElsewhere.value)
                    }
                    SongPlayer.activeDevice.value?.let { put("activeDevice", it.name) }
                })
            }
          }
        }
        is CliCommand.Play -> onMain { SongPlayer.playSong(c.uri, contextUri = c.context); JsonNull }
        CliCommand.Pause -> onMain { SongPlayer.pause(by = "cli"); JsonNull }
        CliCommand.Resume -> onMain { SongPlayer.play(by = "cli"); JsonNull }
        CliCommand.Next -> onMain { SongPlayer.next(); JsonNull }
        CliCommand.Previous -> onMain { SongPlayer.previous(); JsonNull }
        is CliCommand.Nav -> {
            if (nav.subscriptionCount.value == 0) throw CliError("nav: the app's screen is not open (adb shell monkey -p ${ctx.packageName} 1)")
            nav.emit(c.route)
            JsonPrimitive(c.route)
        }
    }

    private suspend fun <T> onMain(block: () -> T): T = withContext(Dispatchers.Main) { block() }

    companion object {
        const val TAG = "SonoraCli"

        /** The error of a command this build does not have (tools/sonora-cli exits with 5 on it). */
        const val DISABLED = "disabled in this build"

        /** Debug and beta builds; the manifest leaves the receiver off in the others too. */
        val enabled: Boolean get() = com.adlen.sonora.engine.BuildConfig.DEBUG || com.adlen.sonora.app.data.api.UpdateChecker.isBeta

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** `nav <route>`: the app's screen navigates there (App collects it). */
        val nav = MutableSharedFlow<String>(extraBufferCapacity = 1)
    }
}

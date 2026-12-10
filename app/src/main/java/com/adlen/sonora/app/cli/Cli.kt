package com.adlen.sonora.app.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray

/**
 * Debug and beta builds: the commands `tools/sonora-cli` sends over adb ([CliReceiver]), so a test
 * drives the app's own paths without a screenshot or a tap. Nothing here knows a provider: the
 * commands name the app's own parts (player, routes).
 */
sealed interface CliCommand {
    data object Status : CliCommand
    data class Play(val uri: String, val context: String?) : CliCommand
    data object Pause : CliCommand
    data object Resume : CliCommand
    data object Next : CliCommand
    data object Previous : CliCommand
    data class Nav(val route: String) : CliCommand
}

class CliError(message: String) : Exception(message)

object CliParser {
    val COMMANDS = listOf(
        "status", "play <spotify uri> [context uri]", "pause", "resume", "next", "previous", "nav <route>",
    )

    private val URI = Regex("spotify:[a-z]+(:[A-Za-z0-9_.-]+)+")

    /** The arguments the script sends: a JSON array of strings, base64 in [args64] (no shell quoting). */
    fun args(args: String?, args64: String?): List<String> {
        val text = args64?.takeIf { it.isNotBlank() }?.let {
            runCatching { String(java.util.Base64.getDecoder().decode(it.trim()), Charsets.UTF_8) }.getOrElse { throw CliError("args64 is not base64") }
        } ?: args?.takeIf { it.isNotBlank() } ?: return emptyList()
        val array = runCatching { Json.parseToJsonElement(text).jsonArray }.getOrElse { throw CliError("args must be a JSON array of strings") }
        return array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: throw CliError("args must be a JSON array of strings") }
    }

    fun parse(cmd: String, args: List<String>): CliCommand {
        fun arg(i: Int, what: String): String = args.getOrNull(i)?.takeIf { it.isNotBlank() } ?: throw CliError("$cmd: missing <$what>")
        fun most(n: Int) { if (args.size > n) throw CliError("$cmd: too many arguments (${args.size}, at most $n)") }
        return when (cmd.trim()) {
            "status" -> CliCommand.Status.also { most(0) }
            "play" -> {
                most(2)
                val uri = arg(0, "spotify uri").also { if (!URI.matches(it)) throw CliError("play: not a spotify: uri") }
                CliCommand.Play(uri, args.getOrNull(1)?.takeIf { it.isNotBlank() }?.also { if (!URI.matches(it)) throw CliError("play: the context is not a spotify: uri") })
            }
            "pause" -> CliCommand.Pause.also { most(0) }
            "resume" -> CliCommand.Resume.also { most(0) }
            "next" -> CliCommand.Next.also { most(0) }
            "previous" -> CliCommand.Previous.also { most(0) }
            "nav" -> CliCommand.Nav(arg(0, "route").also { if ("://" in it || it.startsWith("/")) throw CliError("nav: a route of the app, like settings or extension/<id>") ; most(1) })
            else -> throw CliError("unknown command '$cmd' (${COMMANDS.joinToString(", ")})")
        }
    }

}

/** What leaves the phone: no value of a secret setting, of the storage, nor anything that reads as a token. */
object CliMask {
    const val MASK = "***"

    private val SENSITIVE = Regex("(?i)(token|secret|passw|cookie|auth(?!or)|session|bearer|credential|signature|^sig$|^key$|apikey|api_key|private|jwt|sid$|policy|key-pair-id)")
    private val BEARER = Regex("(?i)\\b(bearer|basic)\\s+[A-Za-z0-9._~+/=-]{6,}")
    private val HEADER = Regex("(?i)\\b(cookie|set-cookie|authorization)\\s*[:=]\\s*[^\\n,}]+")
    private val QUERY = Regex("([?&;])([^=&#\\s\"]+)=([^&#\\s\"]*)")
    private val JWT = Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{4,}\\.[A-Za-z0-9_-]*")

    fun sensitiveName(name: String): Boolean = SENSITIVE.containsMatchIn(name)

    /** [text] with every [known] value (secrets, stored values, 6 characters or more) and token-looking part replaced. */
    fun text(text: String, known: Collection<String> = emptyList()): String {
        var out = text
        known.filter { it.length >= 6 }.sortedByDescending { it.length }.forEach { out = out.replace(it, MASK) }
        out = BEARER.replace(out) { "${it.groupValues[1]} $MASK" }
        out = HEADER.replace(out) { "${it.groupValues[1]}: $MASK" }
        out = JWT.replace(out, MASK)
        out = QUERY.replace(out) { m -> if (sensitiveName(m.groupValues[2]) && m.groupValues[3].isNotEmpty()) "${m.groupValues[1]}${m.groupValues[2]}=$MASK" else m.value }
        return out
    }

    /** [e] with the values under sensitive names masked and every string run through [text]. */
    fun json(e: JsonElement, known: Collection<String> = emptyList()): JsonElement = when (e) {
        is JsonObject -> JsonObject(e.mapValues { (k, v) -> if (sensitiveName(k) && v !is JsonNull && v !is JsonObject && v !is JsonArray) JsonPrimitive(MASK) else json(v, known) })
        is JsonArray -> JsonArray(e.map { json(it, known) })
        is JsonPrimitive -> if (e.isString) JsonPrimitive(text(e.content, known)) else e
    }

}

/** One answer, written to the reply file and the log. */
object CliReply {
    fun ok(cmd: String, result: JsonElement = JsonNull): String =
        JsonObject(mapOf("ok" to JsonPrimitive(true), "cmd" to JsonPrimitive(cmd), "result" to result)).toString()

    fun error(cmd: String, message: String): String =
        JsonObject(mapOf("ok" to JsonPrimitive(false), "cmd" to JsonPrimitive(cmd), "error" to JsonPrimitive(message))).toString()

    /** A request id the script chose: the reply file's name, so nothing else. */
    fun safeRequestId(id: String?): String? = id?.takeIf { Regex("[A-Za-z0-9_-]{1,64}").matches(it) }
}

package com.adlen.sonora.app.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CliTest {
    private fun fails(cmd: String, vararg args: String): String =
        runCatching { CliParser.parse(cmd, args.toList()) }.exceptionOrNull().let { (it as? CliError)?.message ?: error("$cmd did not fail: $it") }

    @Test fun argsComeAsJsonOrBase64() {
        assertEquals(listOf("a", "b c"), CliParser.args("""["a","b c"]""", null))
        val b64 = java.util.Base64.getEncoder().encodeToString("""["x","{\"q\":1}"]""".toByteArray())
        assertEquals(listOf("x", """{"q":1}"""), CliParser.args("ignored", b64))
        assertEquals(emptyList<String>(), CliParser.args(null, null))
        assertTrue(runCatching { CliParser.args("""[1]""", null) }.exceptionOrNull() is CliError)
        assertTrue(runCatching { CliParser.args(null, "%%%") }.exceptionOrNull() is CliError)
    }

    @Test fun parsesEachCommand() {
        assertEquals(CliCommand.Status, CliParser.parse("status", emptyList()))
        assertEquals(CliCommand.Play("spotify:track:4uLU6hMCjMI75M1A2tKUQC", null), CliParser.parse("play", listOf("spotify:track:4uLU6hMCjMI75M1A2tKUQC")))
        assertEquals(CliCommand.Play("spotify:track:4uLU6hMCjMI75M1A2tKUQC", "spotify:album:1"), CliParser.parse("play", listOf("spotify:track:4uLU6hMCjMI75M1A2tKUQC", "spotify:album:1")))
        assertEquals(CliCommand.Pause, CliParser.parse("pause", emptyList()))
        assertEquals(CliCommand.Resume, CliParser.parse("resume", emptyList()))
        assertEquals(CliCommand.Next, CliParser.parse("next", emptyList()))
        assertEquals(CliCommand.Previous, CliParser.parse("previous", emptyList()))
        assertEquals(CliCommand.Nav("settings"), CliParser.parse("nav", listOf("settings")))
    }

    @Test fun refusesBadInput() {
        assertTrue(fails("nope").startsWith("unknown command"))
        assertTrue(fails("play", "https://example.com/x").contains("spotify:"))
        assertTrue(fails("nav", "https://example.com").contains("route"))
        assertTrue(fails("pause", "extra").contains("too many"))
    }

    @Test fun masksTokensInText() {
        val t = CliMask.text("GET https://cdn.example/a.flac?token=abcdef123&id=7 Authorization: Bearer abcdefghijk cookie=sess=1; x")
        assertFalse(t, t.contains("abcdef123"))
        assertFalse(t, t.contains("abcdefghijk"))
        assertFalse(t, t.contains("sess=1"))
        assertTrue(t, t.contains("id=7"))
        assertEquals("seen *** here", CliMask.text("seen supersecretvalue here", listOf("supersecretvalue", "abc")))
        assertEquals("short abc", CliMask.text("short abc", listOf("abc")))
        assertFalse(CliMask.text("jwt eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig").contains("eyJ"))
    }

    @Test fun masksSensitiveJsonFields() {
        val e = CliMask.json(Json.parseToJsonElement("""{"url":"https://x/y?sig=zzzzzz","accessToken":"t0k3n","author":"Someone","nested":{"cookie":"c"},"n":3}"""))
        val o = e.jsonObject
        assertEquals(CliMask.MASK, o["accessToken"]!!.jsonPrimitive.content)
        assertEquals(CliMask.MASK, o["nested"]!!.jsonObject["cookie"]!!.jsonPrimitive.content)
        assertEquals("Someone", o["author"]!!.jsonPrimitive.content)
        assertEquals("https://x/y?sig=${CliMask.MASK}", o["url"]!!.jsonPrimitive.content)
        assertEquals(JsonPrimitive(3), o["n"])
    }

    @Test fun replies() {
        val ok = Json.parseToJsonElement(CliReply.ok("status", JsonPrimitive(1))).jsonObject
        assertEquals(JsonPrimitive(true), ok["ok"])
        val err = Json.parseToJsonElement(CliReply.error("x", "no")).jsonObject
        assertEquals(JsonPrimitive("no"), err["error"])
        assertEquals("a-1_B", CliReply.safeRequestId("a-1_B"))
        assertEquals(null, CliReply.safeRequestId("../x"))
    }
}

// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The site root and the typed failures the screens show. */
class DroppedNeedleConfigTest {

    @Test
    fun `the site root is the Subsonic address without its segment`() {
        assertEquals("https://h.example/", DroppedNeedleConfig.siteRoot("https://h.example/subsonic/"))
        assertEquals("https://h.example/", DroppedNeedleConfig.siteRoot("https://h.example/subsonic"))
        assertEquals("https://h.example/music/", DroppedNeedleConfig.siteRoot("https://h.example/music/subsonic/"))
        assertEquals("https://h.example/", DroppedNeedleConfig.siteRoot("https://h.example/Subsonic/"))
    }

    @Test
    fun `another server is not a DroppedNeedle server`() {
        assertNull(DroppedNeedleConfig.siteRoot("https://h.example/"))
        assertNull(DroppedNeedleConfig.siteRoot("https://h.example/rest/"))
        assertNull(DroppedNeedleConfig.siteRoot("https://h.example/navidrome/"))
    }

    @Test
    fun `a bare address gets https and a trailing slash`() {
        assertEquals("https://music.example/", DroppedNeedleConfig("music.example/").normalized().baseUrl)
        assertEquals("http://10.0.2.2:8688/", DroppedNeedleConfig("http://10.0.2.2:8688").normalized().baseUrl)
        assertNull(DroppedNeedleConfig("https://h/", "   ").normalized().token)
    }

    @Test
    fun `the error envelope becomes a typed failure with the server's sentence`() {
        fun failure(reply: Pair<Int, String>, retryAfter: String? = null): Throwable {
            val fake = FakeDroppedNeedle { reply }.apply { this.retryAfter = retryAfter }
            return requireNotNull(runCatching { runBlocking { fake.client().activeCount() } }.exceptionOrNull())
        }

        val auth = failure(error(401))
        assertTrue(auth is DroppedNeedleException.Auth)
        assertEquals("Invalid username or password.", (auth as DroppedNeedleException.Auth).userMessage)

        val conflict = failure(error(409))
        assertTrue(conflict is DroppedNeedleException.Conflict)

        val limited = failure(error(429), retryAfter = "42")
        assertTrue(limited is DroppedNeedleException.RateLimited)
        assertEquals(42L, (limited as DroppedNeedleException.RateLimited).retryAfterSeconds)

        val provider = failure(error(503, provider = "MusicBrainz"))
        assertTrue(provider is DroppedNeedleException.ProviderUnavailable)
        assertEquals("MusicBrainz", (provider as DroppedNeedleException.ProviderUnavailable).provider)
        assertTrue(provider.userMessage.contains("MusicBrainz"))

        val invalid = failure(error(400, message = "A search needs a query."))
        assertTrue(invalid is DroppedNeedleException.InvalidInput)
        assertEquals("A search needs a query.", (invalid as DroppedNeedleException.InvalidInput).userMessage)
    }

    @Test
    fun `a failure without an envelope still maps by status`() {
        val failure = requireNotNull(
            runCatching {
                runBlocking {
                    FakeDroppedNeedle { 502 to "bad gateway" }.client().activeCount()
                }
            }.exceptionOrNull(),
        )

        assertTrue(failure is DroppedNeedleException.Server)
        assertEquals(502, (failure as DroppedNeedleException.Server).code)
    }

    @Test
    fun `an unreachable server is an IOException the offline path already knows`() {
        val failure = requireNotNull(runCatching { runBlocking { offlineDroppedNeedle().activeCount() } }.exceptionOrNull())

        assertTrue(failure is DroppedNeedleNetworkException)
        assertTrue((failure as DroppedNeedleNetworkException).userMessage.contains("DroppedNeedle"))
    }
}

// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every call this app makes: method, path, auth header, query and body. */
class DroppedNeedleContractTest {

    @Test
    fun `sign-in is a POST of the account and asks for a bearer token`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok("""{"token":"sess_abc","user":{"id":"u1","display_name":"Adlen","username":"adlen","role":"admin"}}""")
        }

        val login = fake.client(token = null).login("adlen", "hunter2")

        val seen = fake.requests.single()
        assertEquals("POST", seen.method)
        assertEquals("/api/v3/auth/login", seen.url.encodedPath)
        assertNull("sign-in cannot present a token it does not have yet", seen.authorization)
        assertEquals("adlen", seen.json().getString("username"))
        assertEquals("hunter2", seen.json().getString("password"))
        assertEquals("bearer", seen.json().getString("transport"))
        assertEquals("sess_abc", login.token)
        assertEquals("Adlen", login.account.displayName)
    }

    @Test
    fun `a companion token is minted with the session and a stable label`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok("""{"id":"ds1","label":"Sonora on Android","token":"dnk_minted","expires_at":1800000000}""")
        }

        val minted = fake.client(token = "sess_abc").mintDeviceSession("Sonora on Android")

        val seen = fake.requests.single()
        assertEquals("POST", seen.method)
        assertEquals("/api/v3/auth/device-sessions", seen.url.encodedPath)
        assertEquals("Bearer sess_abc", seen.authorization)
        assertEquals("Sonora on Android", seen.json().getString("label"))
        assertEquals("dnk_minted", minted.token)
        assertEquals(1800000000L, minted.expiresAt)
    }

    @Test
    fun `search asks all three buckets in one call`() = runBlocking {
        val fake = FakeDroppedNeedle { ok(searchBody()) }

        val results = fake.client().search("bjork", artists = 3, albums = 10, tracks = 15)

        val seen = fake.requests.single()
        assertEquals("GET", seen.method)
        assertEquals("/api/v3/search", seen.url.encodedPath)
        assertEquals("Bearer dnk_test", seen.authorization)
        assertEquals("bjork", seen.url.queryParameter("q"))
        assertEquals("artists,albums,tracks", seen.url.queryParameter("buckets"))
        assertEquals("3", seen.url.queryParameter("limit_artists"))
        assertEquals("10", seen.url.queryParameter("limit_albums"))
        assertEquals("15", seen.url.queryParameter("limit_tracks"))
        assertNull("the token is a header, never a query parameter", seen.url.queryParameter("token"))
        assertEquals(2, results.albums.size)
        assertEquals(1, results.tracks.size)
    }

    @Test
    fun `an album request sends the names with the release group`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok("""{"success":true,"message":"Requested","musicbrainz_id":"rg-1","status":"awaiting_approval","task_id":null}""")
        }

        val intake = fake.client().requestAlbum(
            releaseGroupMbid = "rg-1",
            artist = "Björk",
            album = "Homogenic",
            artistMbid = "artist-1",
            releaseMbid = "release-1",
            year = 1997,
            monitorArtist = true,
        )

        val seen = fake.requests.single()
        assertEquals("POST", seen.method)
        assertEquals("/api/v3/requests/albums", seen.url.encodedPath)
        val body = seen.json()
        assertEquals("rg-1", body.getString("musicbrainz_id"))
        assertEquals("Björk", body.getString("artist"))
        assertEquals("Homogenic", body.getString("album"))
        assertEquals("artist-1", body.getString("artist_mbid"))
        assertEquals("release-1", body.getString("release_mbid"))
        assertEquals(1997, body.getInt("year"))
        assertTrue(body.getBoolean("monitor_artist"))
        assertFalse("unasked flags stay out of the body", body.has("auto_download_artist"))
        assertEquals(DroppedNeedleRequestStatus.AWAITING_APPROVAL, intake.status)
    }

    @Test
    fun `a track request carries the ids the search showed`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok("""{"success":true,"message":"Requested","musicbrainz_id":"rec-1","status":"queued"}""")
        }

        fake.client().requestTrack(
            recordingMbid = "rec-1",
            trackTitle = "Jóga",
            artistName = "Björk",
            albumTitle = "Homogenic",
            artistMbid = "artist-1",
            releaseMbid = "release-1",
            releaseGroupMbid = "rg-1",
            durationSeconds = 305,
        )

        val seen = fake.requests.single()
        assertEquals("POST", seen.method)
        assertEquals("/api/v3/requests/tracks", seen.url.encodedPath)
        val body = seen.json()
        assertEquals("rec-1", body.getString("recording_mbid"))
        assertEquals("Jóga", body.getString("track_title"))
        assertEquals("Björk", body.getString("artist_name"))
        assertEquals("rg-1", body.getString("release_group_mbid"))
        assertEquals(305L, body.getLong("duration_seconds"))
    }

    @Test
    fun `live asks and their count are two small calls`() = runBlocking {
        val fake = FakeDroppedNeedle { request ->
            when (request.url.encodedPath) {
                "/api/v3/requests/active/count" -> ok("""{"count":2}""")
                else -> ok("""{"items":[${requestJson()}],"count":1}""")
            }
        }
        val client = fake.client()

        val active = client.activeRequests()
        val count = client.activeCount()

        assertEquals(listOf("/api/v3/requests/active", "/api/v3/requests/active/count"), fake.requests.map { it.url.encodedPath })
        assertEquals(1, active.size)
        assertEquals(2, count)
        assertEquals(DroppedNeedleRequestStatus.DOWNLOADING, active.single().status)
        assertEquals(41.5, active.single().progress!!, 0.001)
        assertEquals("FLAC 16/44", active.single().quality)
    }

    @Test
    fun `history is paged on the server`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok("""{"items":[${requestJson()}],"total":42,"page":2,"page_size":10,"total_pages":5}""")
        }

        val history = fake.client().history(page = 2, pageSize = 10, kind = DroppedNeedleRequestKind.ALBUM)

        val seen = fake.requests.single()
        assertEquals("GET", seen.method)
        assertEquals("/api/v3/requests/history", seen.url.encodedPath)
        assertEquals("2", seen.url.queryParameter("page"))
        assertEquals("10", seen.url.queryParameter("page_size"))
        assertEquals("album", seen.url.queryParameter("kind"))
        assertEquals(42, history.total)
        assertTrue(history.hasNext)
    }

    @Test
    fun `cancel, retry and clear each hit their own path`() = runBlocking {
        val fake = FakeDroppedNeedle { ok("""{"success":true,"message":"Done."}""") }
        val client = fake.client()

        client.cancelRequest("mb-1")
        client.retryRequest("mb-1")
        client.clearHistory("mb-1")

        assertEquals(
            listOf(
                "DELETE /api/v3/requests/active/mb-1",
                "POST /api/v3/requests/retry/mb-1",
                "DELETE /api/v3/requests/history/mb-1",
            ),
            fake.requests.map { "${it.method} ${it.url.encodedPath}" },
        )
        assertTrue(fake.requests.all { it.authorization == "Bearer dnk_test" })
    }

    @Test
    fun `following an artist sends the name only when following`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok("""{"artist_mbid":"artist-1","followed":true,"auto_download":false,"auto_download_state":"none"}""")
        }

        val followed = fake.client().setFollow("artist-1", true, "AC/DC")
        val status = fake.client().followStatus("artist-1")

        assertEquals("PUT", fake.requests[0].method)
        assertEquals("/api/v3/artists/artist-1/follow", fake.requests[0].url.encodedPath)
        assertTrue(fake.requests[0].json().getBoolean("followed"))
        assertEquals("AC/DC", fake.requests[0].json().getString("artist_name"))
        assertEquals("GET", fake.requests[1].method)
        assertEquals("/api/v3/artists/artist-1/follow-status", fake.requests[1].url.encodedPath)
        assertTrue(followed.followed)
        assertFalse(status.autoDownload)
        assertEquals("none", status.autoDownloadState)
    }

    @Test
    fun `the upgrade worklist carries the cutoff and each album's worst tier`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok(
                """{"items":[{"release_group_mbid":"rg-1","album_title":"Power Up","artist_name":"AC/DC",
                     "artist_mbid":"artist-1","year":2020,"current_tier":"MP3 128","track_count":12}],
                   "cutoff":"FLAC","upgrade_allowed":true}""",
            )
        }

        val cutoff = fake.client().cutoffUnmet()

        val seen = fake.requests.single()
        assertEquals("GET", seen.method)
        assertEquals("/api/v3/downloads/cutoff-unmet", seen.url.encodedPath)
        assertEquals("Bearer dnk_test", seen.authorization)
        assertTrue(cutoff.upgradeAllowed)
        assertEquals("FLAC", cutoff.cutoff)
        assertEquals("MP3 128", cutoff.items.single().currentTier)
        assertEquals(12L, cutoff.items.single().trackCount)
    }

    @Test
    fun `an album upgrade names the album it fetches again`() = runBlocking {
        val fake = FakeDroppedNeedle { ok("""{"status":"queued","task_id":"task-1"}""") }

        val answer = fake.client().upgradeAlbum("rg-1", "AC/DC", "Power Up", "artist-1", 2020)

        val seen = fake.requests.single()
        assertEquals("POST", seen.method)
        assertEquals("/api/v3/downloads/upgrade/album", seen.url.encodedPath)
        val body = seen.json()
        assertEquals("rg-1", body.getString("release_group_mbid"))
        assertEquals("AC/DC", body.getString("artist_name"))
        assertEquals("Power Up", body.getString("album_title"))
        assertEquals(2020, body.getInt("year"))
        assertTrue(answer.queued)
        assertEquals("task-1", answer.taskId)
    }

    @Test
    fun `the event stream is read frame by frame`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok(
                ": heartbeat\n" +
                    "event: stream.hello\ndata: {\"epoch\":\"boot\",\"seq\":3}\n\n" +
                    "event: requests_decided\ndata: {\"musicbrainz_id\":\"rg-1\"}\n\n",
            )
        }
        val events = mutableListOf<DroppedNeedleEvent>()

        fake.client().streamEvents { events += it }

        val seen = fake.requests.single()
        assertEquals("GET", seen.method)
        assertEquals("/api/v3/events/stream", seen.url.encodedPath)
        assertEquals("Bearer dnk_test", seen.authorization)
        assertEquals(listOf("stream.hello", "requests_decided"), events.map { it.name })
        assertTrue(events.first().data.contains("\"seq\":3"))
    }

    @Test
    fun `an artist's discography goes through the artist route`() = runBlocking {
        val fake = FakeDroppedNeedle {
            ok(
                """{"albums":[
                     {"id":"rg-1","title":"Power Up","year":2020,"type":"Album","in_library":false,"requested":false},
                     {"id":"rg-2","title":"Stiff Upper Lip","year":2000,"type":"Album","in_library":true,"requested":false}
                   ],
                   "eps":[],
                   "singles":[{"id":"rg-3","title":"Shot in the Dark","year":2020,"type":"Single","in_library":false,"requested":true}],
                   "warming":false,"has_more":true}""",
            )
        }

        val releases = fake.client().artistReleases("artist-1")

        val seen = fake.requests.single()
        assertEquals("GET", seen.method)
        assertEquals("/api/v3/artists/artist-1/releases", seen.url.encodedPath)
        assertEquals("0", seen.url.queryParameter("offset"))
        assertEquals("100", seen.url.queryParameter("limit"))
        assertEquals(2, releases.albums.size)
        assertEquals(listOf("rg-1"), releases.missing.map { it.id })
        assertTrue(releases.hasMore)
    }

    @Test
    fun `a song ask carries its kind so the server finds the row`() = runBlocking {
        val fake = FakeDroppedNeedle { ok("""{"success":true,"message":"Done."}""") }
        val client = fake.client()

        client.cancelRequest("rec-1", DroppedNeedleRequestKind.TRACK)
        client.retryRequest("rec-1", DroppedNeedleRequestKind.TRACK)
        client.clearHistory("rec-1", DroppedNeedleRequestKind.TRACK)

        assertEquals(listOf("track", "track", "track"), fake.requests.map { it.url.queryParameter("kind") })
    }

    @Test
    fun `cover art is a URL by release group and never carries the token`() {
        val client = FakeDroppedNeedle().client()

        val url = client.coverUrl("rg-1", size = 500)

        assertEquals("https://music.example/api/v3/covers/release-group/rg-1?size=500", url)
        assertFalse(url.contains("dnk_test"))
    }

    @Test
    fun `an edition cover is keyed by its release id`() {
        val client = FakeDroppedNeedle().client()

        val url = client.releaseCoverUrl("release-1", size = 250)

        assertEquals("https://music.example/api/v3/covers/release/release-1?size=250", url)
    }

    @Test
    fun `logout ends the session the app no longer needs`() = runBlocking {
        val fake = FakeDroppedNeedle { ok("{}") }

        fake.client(token = "sess_abc").logout()

        val seen = fake.requests.single()
        assertEquals("POST", seen.method)
        assertEquals("/api/v3/auth/logout", seen.url.encodedPath)
        assertEquals("Bearer sess_abc", seen.authorization)
    }

    @Test
    fun `health is the one public call`() = runBlocking {
        val fake = FakeDroppedNeedle { ok("""{"status":"ok","message":"DroppedNeedle backend running"}""") }

        assertEquals("ok", fake.client(token = null).health())

        val seen = fake.requests.single()
        assertEquals("GET", seen.method)
        assertEquals("/health", seen.url.encodedPath)
        assertNull(seen.authorization)
    }

    @Test
    fun `a gated call without a token fails before reaching the network`() {
        val fake = FakeDroppedNeedle()

        val failure = runCatching { runBlocking { fake.client(token = null).activeCount() } }.exceptionOrNull()

        assertTrue(failure is DroppedNeedleException.Auth)
        assertTrue("nothing may go out without a credential", fake.requests.isEmpty())
    }

    private fun searchBody(): String = """
        {
          "artists": [],
          "albums": [
            {"kind":"album","title":"Homogenic","artist":"Björk","year":1997,
             "musicbrainz_id":"rg-1","in_library":true,"requested":false,"score":100,"art_missing":false},
            {"kind":"album","title":"Post","artist":"Björk","year":1995,
             "musicbrainz_id":"rg-2","in_library":false,"requested":false,"score":92,"art_missing":true}
          ],
          "tracks": [
            {"kind":"track","title":"Jóga","artist":"Björk","musicbrainz_id":"rec-1",
             "in_library":false,"requested":false,"score":95,"art_missing":false,
             "remote_track":{"release_group_mbid":"rg-1","release_mbid":"rel-1",
                              "album_title":"Homogenic","artist_mbid":"artist-1","duration_seconds":305}}
          ],
          "artist_status":"ok","album_status":"partial","track_status":"ok"
        }
    """.trimIndent()

    private fun requestJson(): String = """
        {"musicbrainz_id":"mb-1","artist_name":"Björk","album_title":"Homogenic",
         "artist_mbid":"artist-1","release_mbid":null,"requested_at":1700000000,
         "status":"downloading","request_kind":"album","origin":"user","requester_count":2,
         "progress":41.5,"eta":1700000500,"size":1048576,"size_remaining":524288,
         "error_message":null,"in_library":null,"duration_seconds":null,
         "quality":"FLAC 16/44","protocol":"soulseek","requested_by_name":"Adlen",
         "album_version_only":null,"completed_at":null}
    """.trimIndent()
}

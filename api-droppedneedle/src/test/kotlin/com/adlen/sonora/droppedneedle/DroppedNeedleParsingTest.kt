// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fields the screens read, including the server answers a newer server might send. */
class DroppedNeedleParsingTest {

    @Test
    fun `a library hit and a remote hit read differently`() {
        val search = parseSearch(
            org.json.JSONObject(
                """
                {"albums":[
                   {"kind":"album","title":"Homogenic","musicbrainz_id":"rg-1","in_library":true,
                    "requested":false,"score":100,"art_missing":true,"artist":"Björk","year":1997},
                   {"kind":"album","title":"Post","id":"lib-9","musicbrainz_id":"rg-2","in_library":false,
                    "requested":true,"score":80,"art_missing":false}
                 ],
                 "tracks":[
                   {"kind":"track","title":"Jóga","musicbrainz_id":"rec-1","in_library":false,"requested":false,
                    "score":95,"art_missing":false,"artist":"Björk",
                    "remote_track":{"release_group_mbid":"rg-1","release_mbid":"rel-1","album_title":"Homogenic",
                                    "duration_seconds":305}}
                 ],
                 "artist_status":"ok","album_status":"partial","track_status":"timeout"}
                """.trimIndent(),
            ),
        )

        val album = search.albums[0]
        assertTrue(album.inLibrary)
        assertFalse("a held album is not offered again", album.canRequest)
        assertEquals("rg-1", album.coverReleaseGroupId)
        assertNull(album.remoteTrack)

        val requested = search.albums[1]
        assertTrue("an open ask is shown as such", requested.requested)
        assertFalse(requested.canRequest)
        assertEquals("lib-9", requested.libraryId)

        val track = search.tracks.single()
        assertTrue(track.canRequest)
        assertEquals("rg-1", track.coverReleaseGroupId)
        assertEquals(305L, track.remoteTrack?.durationSeconds)
        assertEquals(DroppedNeedleSearchHealth.PARTIAL, search.albumHealth)
        assertEquals(DroppedNeedleSearchHealth.TIMEOUT, search.trackHealth)
    }

    @Test
    fun `an unknown status keeps the row and is never treated as success`() {
        val request = parseRequests(
            org.json.JSONObject(
                """{"items":[{"musicbrainz_id":"mb-1","artist_name":"A","album_title":"B",
                    "requested_at":1,"status":"parked","request_kind":"album","origin":"user",
                    "requester_count":0}],"count":1}""",
            ),
        ).single()

        assertEquals(DroppedNeedleRequestStatus.UNKNOWN, request.status)
        assertFalse(request.isTerminal)
    }

    @Test
    fun `a discography page keeps held and asked releases out of the missing list`() {
        val page = parseArtistReleases(
            org.json.JSONObject(
                """{"albums":[{"id":"rg-1","title":"Power Up","year":2020,"type":"Album",
                     "in_library":false,"requested":false}],
                   "eps":[],
                   "singles":[{"id":"rg-2","title":"Shot in the Dark","in_library":false,"requested":true}],
                   "warming":true,"has_more":false}""",
            ),
        )

        assertEquals(2, page.items.size)
        assertEquals(listOf("rg-1"), page.missing.map { it.id })
        assertTrue(page.warming)
        assertEquals("2020", page.albums.single().year.toString())
    }

    @Test
    fun `a song ask is named by its song`() {
        val request = parseRequests(
            org.json.JSONObject(
                """{"items":[{"musicbrainz_id":"rec-1","artist_name":"Thief","album_title":"Bleed, Memory",
                    "track_title":"Selected Ambient Works v666","requested_at":1,"status":"queued",
                    "request_kind":"track","origin":"user","requester_count":0}]}""",
            ),
        ).single()

        assertEquals(DroppedNeedleRequestKind.TRACK, request.kind)
        assertEquals("Selected Ambient Works v666", request.trackTitle)
        assertEquals("Bleed, Memory", request.albumTitle)
    }

    @Test
    fun `a missing status or kind does not crash the list`() {
        val request = parseRequests(
            org.json.JSONObject(
                """{"items":[{"musicbrainz_id":"mb-1","artist_name":"A","album_title":"B",
                    "requested_at":1,"requester_count":0}]}""",
            ),
        ).single()

        assertEquals(DroppedNeedleRequestStatus.UNKNOWN, request.status)
        assertEquals(DroppedNeedleRequestKind.UNKNOWN, request.kind)
        assertEquals(DroppedNeedleOrigin.UNKNOWN, request.origin)
    }

    @Test
    fun `history without a page number still has one`() {
        val history = parseHistory(org.json.JSONObject("""{"items":[],"total":0,"page":1,"page_size":30,"total_pages":1}"""))

        assertTrue(history.items.isEmpty())
        assertFalse(history.hasNext)
    }

    @Test
    fun `intake and action carry the server's sentence`() {
        val intake = parseIntake(
            org.json.JSONObject(
                """{"success":false,"message":"That album is already in the library.","musicbrainz_id":"rg-1",
                    "status":"imported"}""",
            ),
        )
        assertFalse(intake.success)
        assertEquals(DroppedNeedleRequestStatus.IMPORTED, intake.status)
        assertEquals("That album is already in the library.", intake.message)

        val action = parseAction(org.json.JSONObject("""{"success":true,"message":"Cancelled."}"""))
        assertTrue(action.success)
    }

    @Test
    fun `a sign-in without a token is a protocol failure, not a blank login`() {
        assertNull(parseLogin(org.json.JSONObject("""{"token":null,"user":{"id":"u1"}}""")))
        assertNull(parseDeviceToken(org.json.JSONObject("""{"id":"ds1"}""")))
    }
}

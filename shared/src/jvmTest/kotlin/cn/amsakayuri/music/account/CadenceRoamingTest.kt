package cn.amsakayuri.music.account

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CadenceRoamingTest {
    @Test
    fun readsFmSongsInResponseOrderAndKeepsUniqueTracks() {
        val tracks = parseRoamingTracks("""
            {"code":200,"data":[
              {"id":8,"name":"First","artists":[{"name":"Artist"}],
               "album":{"name":"Album","picUrl":"https://p1.music.126.net/cover.jpg"},"duration":180000},
              null,{"id":8,"name":"Duplicate"},{"id":0,"name":"Invalid"},
              {"id":4,"name":"Second","ar":[{"name":"Other"}],"dt":250000}
            ]}
        """.trimIndent())

        assertEquals(listOf(8L, 4L), tracks.map { it.id })
        assertEquals(NeteasePlaylistTrack(8, "First", "Artist", "Album", "https://p1.music.126.net/cover.jpg", 180_000), tracks.first())
        assertEquals(250_000L, tracks.last().durationMs)
    }

    @Test
    fun distinguishesAnEmptyBatchFromAServiceFailure() {
        assertTrue(parseRoamingTracks("""{"code":200,"data":[]}""").isEmpty())
        assertFailsWith<IOException> { parseRoamingTracks("""{"code":301}""") }
        assertFailsWith<IOException> { parseRoamingTracks("""{"code":200}""") }
    }
}

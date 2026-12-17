package com.vinayak.chorder

import com.vinayak.chorder.model.Bar
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.barsPerRow
import com.vinayak.chorder.model.repeatRoom
import com.vinayak.chorder.model.songAsText
import com.vinayak.chorder.model.songFromMap
import com.vinayak.chorder.model.toMap
import com.vinayak.chorder.model.transposed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongTest {
    private fun label(s: String) = mapOf("label" to s)

    /** What the website's Song.toJson() writes. */
    private val web = mapOf(
        "name" to "Amazing Grace",
        "lines" to listOf(
            mapOf(
                "bars" to listOf(
                    mapOf("chords" to listOf(label("G"), label(""), label("C D"), label(""))),
                    mapOf("chords" to listOf(label("%"))),
                ),
                "repeatCount" to 2L, "lyrics" to "Amazing grace", "showLyrics" to true,
            ),
        ),
        "scale" to label("G"),
        "tempo" to 80L,
        "serverTimestamp" to 1609180000000L,
    )

    @Test fun `reads a song saved by the website`() {
        val s = songFromMap("id1", web)
        assertEquals("Amazing Grace", s.name)
        assertEquals("G", s.key)
        assertEquals(80, s.tempo)
        assertEquals(1609180000000L, s.updatedAt)
        assertEquals(listOf("G", "C", "D"), s.lines[0].bars[0].chords)
        assertEquals(2, s.lines[0].repeat)
        assertEquals("", s.lines[0].section)
    }

    @Test fun `saving an untouched website song keeps the empty beats`() {
        val lines = songFromMap("id1", web).toMap()["lines"] as List<*>
        val bars = (lines[0] as Map<*, *>)["bars"] as List<*>
        assertEquals((web["lines"] as List<Map<*, *>>)[0]["bars"], bars)
    }

    @Test fun `round trips section names`() {
        val s = Song("a", "S", listOf(Line(bars = listOf(Bar(listOf("C"))), section = "Chorus")))
        assertEquals("Chorus", songFromMap("a", s.toMap()).lines[0].section)
    }

    @Test fun `writes every field the website needs`() {
        val line = (Song("a", "S", listOf(Line(bars = listOf(Bar(emptyList()))))).toMap()["lines"] as List<*>)[0] as Map<*, *>
        assertEquals(1, line["repeatCount"])
        assertEquals("", line["lyrics"])
        assertEquals(false, line["showLyrics"])
        assertEquals(listOf(mapOf("chords" to listOf(label("")))), line["bars"])
    }

    @Test fun `copes with missing and invalid fields from old songs`() {
        val s = songFromMap("x", mapOf("name" to "Old", "lines" to listOf(mapOf("bars" to null, "repeatCount" to Double.NaN)), "tempo" to Double.NaN))
        assertEquals("", s.key)
        assertNull(s.tempo)
        assertEquals(1, s.lines[0].repeat)
        assertEquals(0L, s.updatedAt)
        assertEquals(emptyList<Line>(), songFromMap("y", emptyMap()).lines)
    }

    @Test fun `transposing a song moves its chords and key`() {
        val s = songFromMap("id1", web).transposed(2)
        assertEquals("A", s.key)
        assertEquals(listOf("A", "D", "E"), s.lines[0].bars[0].chords)
        assertEquals(listOf("%"), s.lines[0].bars[1].chords)
    }

    @Test fun `shares a song as plain text`() {
        val s = songFromMap("id1", web).let { it.copy(lines = listOf(it.lines[0].copy(section = "Verse")) + it.lines[0].copy(lyrics = "", repeat = 1)) }
        assertEquals("Amazing Grace\nKey G, tempo 80\n\nVerse\n| G C D | % | x2\nAmazing grace\n\n| G C D | % |\n", songAsText(s))
    }

    @Test fun `fits four bars per row and fewer when chords need the room`() {
        assertEquals(4, barsPerRow(listOf(20f, 80f), available = 350f))
        assertEquals(2, barsPerRow(listOf(20f, 120f), available = 350f))
        assertEquals(1, barsPerRow(listOf(200f), available = 350f))
        assertEquals(1, barsPerRow(listOf(900f), available = 350f))
        assertEquals(4, barsPerRow(emptyList(), available = 350f))
    }

    @Test fun `leaves the same room for repeats beside every line only when some line repeats`() {
        fun lines(vararg times: Int) = times.map { Line(bars = listOf(Bar()), repeat = it) }
        assertEquals(0f, repeatRoom(lines(1, 1)))
        assertTrue(repeatRoom(lines(1, 3)) > 1f)
        assertTrue(repeatRoom(lines(2, 10)) > repeatRoom(lines(2, 9)))
        assertEquals("a line with no bars has its repeat beside its words", 0f, repeatRoom(listOf(Line(bars = emptyList(), repeat = 2))))
    }
}

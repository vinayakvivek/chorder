package com.vinayak.chorder

import com.vinayak.chorder.model.Bar
import com.vinayak.chorder.model.EditorState
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTest {
    private fun line(vararg bars: String, lyrics: String = "", repeat: Int = 1) =
        Line(bars = bars.map { b -> Bar(b.split(" ").filter { it.isNotEmpty() }) }, lyrics = lyrics, repeat = repeat)

    private fun editor(vararg lines: Line) = EditorState.open(Song("s", "Song", lines.toList(), key = "G"))

    private val EditorState.chart get() = song.lines.joinToString(" / ") { l -> l.bars.joinToString("|") { it.chords.joinToString(" ").ifEmpty { "_" } } }

    @Test fun `a new song opens with one empty bar ready to fill`() {
        assertEquals("_", editor().chart)
        assertEquals("G|Am", editor().chord("G").chord("Am").chart)
    }

    @Test fun `opening a song does not count as a change`() {
        assertFalse(editor().canUndo)
        assertTrue(editor().chord("G").canUndo)
    }

    @Test fun `tapping a bar then a chord replaces that bar and the next chord goes in the next bar`() {
        assertEquals("G|C|D|G", editor(line("G", "Em", "F", "G")).select(0, 1).chord("C").chord("D").chart)
    }

    @Test fun `modifiers change the chord just added and toggle off`() {
        val e = editor().chord("G")
        assertEquals("Gm", e.modify("m").chart)
        assertEquals("Gm7", e.modify("m").modify("7").chart)
        assertEquals("Gm", e.modify("m").modify("7").modify("7").chart)
        assertEquals("G7", e.modify("m").modify("7").modify("m").chart)
        assertEquals("Gsus4", e.modify("7").modify("sus4").chart)
        assertEquals("G", e.modify("sus4").modify("sus4").chart)
    }

    @Test fun `modifiers do nothing on an empty bar or a repeat mark`() {
        assertEquals("_", editor().modify("m").chart)
        assertEquals("%", editor(line("%")).modify("7").chart)
    }

    @Test fun `slash sets the bass note and keeps the quality`() {
        val e = editor().chord("D").modify("7").toggleBass().chord("F#dim")
        assertEquals("D7/F#", e.chart)
        assertFalse(e.bassNext)
        assertEquals("Dm7/F#", e.modify("m").chart)
    }

    @Test fun `add to same bar puts two chords in one bar`() {
        assertEquals("G C|D", editor().chord("G").toggleSameBar().chord("C").chord("D").chart)
    }

    @Test fun `erase removes the last chord then the bar then the line`() {
        val e = editor(line("G"), line("C", "D E")).select(1, 1)
        assertEquals("G / C|D", e.erase().chart)
        assertEquals("G / C|_", e.erase().erase().chart)
        assertEquals("G / C", e.erase().erase().erase().chart)
        assertEquals("G", e.erase().erase().erase().erase().erase().chart)
        assertEquals("_", editor().erase().chart)
    }

    @Test fun `a chord after erasing refills the same bar`() {
        assertEquals("G|D", editor().chord("G").chord("C").erase().chord("D").chart)
    }

    @Test fun `new line starts below the selected one`() {
        assertEquals("G / C / D", editor(line("G"), line("D")).select(0, 0).newLine().chord("C").chart)
    }

    @Test fun `inserting a line above keeps lyrics and repeats with their own chords`() {
        val e = editor(line("C", lyrics = "first", repeat = 2), line("G", lyrics = "second", repeat = 3)).insertLineAbove(0)
        assertEquals(listOf("" to 1, "first" to 2, "second" to 3), e.song.lines.map { it.lyrics to it.repeat })
        assertEquals("_ / C / G", e.chart)
        assertEquals(0 to 0, e.line to e.bar)
    }

    @Test fun `removing a middle line keeps the others intact`() {
        val e = editor(line("C", lyrics = "a"), line("D", lyrics = "b"), line("E", lyrics = "c")).select(2, 0).deleteLine(1)
        assertEquals(listOf("a", "c"), e.song.lines.map { it.lyrics })
        assertEquals(1, e.line)
    }

    @Test fun `deleting the only line leaves an empty one`() {
        assertEquals("_", editor(line("C")).deleteLine(0).chart)
    }

    @Test fun `duplicating a line copies it below with its own identity`() {
        val e = editor(line("C", lyrics = "a", repeat = 2)).duplicateLine(0)
        assertEquals("C / C", e.chart)
        assertEquals(2, e.song.lines[1].repeat)
        assertEquals(2, e.song.lines.map { it.id }.toSet().size)
    }

    @Test fun `undo steps back through edits`() {
        val e = editor().chord("G").chord("C").modify("7")
        assertEquals("G|C", e.undo().chart)
        assertEquals("_", e.undo().undo().undo().chart)
        assertFalse(e.undo().undo().undo().canUndo)
        assertEquals("_", e.undo().undo().undo().undo().chart)
    }

    @Test fun `typing lyrics undoes as one step`() {
        val e = editor(line("G")).setLyrics(0, "A").setLyrics(0, "Am").setLyrics(0, "Ama")
        assertEquals("Ama", e.song.lines[0].lyrics)
        assertEquals("", e.undo().song.lines[0].lyrics)
        assertFalse(e.undo().canUndo)
    }

    @Test fun `adding lyrics makes the website show them`() {
        assertTrue(editor(line("G")).setLyrics(0, "hello").song.lines[0].showLyrics)
    }

    @Test fun `repeat stays between one and ten`() {
        assertEquals(1, editor(line("G")).setRepeat(0, 0).song.lines[0].repeat)
        assertEquals(10, editor(line("G")).setRepeat(0, 11).song.lines[0].repeat)
    }

    @Test fun `a spacer line without bars can be filled`() {
        assertEquals("G", editor(Line(bars = emptyList())).select(0, 0).chord("G").chart)
    }
}

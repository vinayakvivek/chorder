package com.vinayak.chorder

import com.vinayak.chorder.model.chordsInKey
import com.vinayak.chorder.model.parseChord
import com.vinayak.chorder.model.transposeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChordTest {
    @Test fun `transposes root and keeps quality`() {
        assertEquals("B♭m7", transposeLabel("Am7", 1))
        assertEquals("G#m7", transposeLabel("Am7", -1))
    }

    @Test fun `transposes the bass note of a slash chord`() {
        assertEquals("C#/F", transposeLabel("C/E", 1))
        assertEquals("E/G#", transposeLabel("D/F#", 2))
    }

    @Test fun `understands flats typed as a plain b`() {
        assertEquals("B", transposeLabel("Bb", 1))
        assertEquals("A", transposeLabel("Ab", 1))
        assertEquals("Em7", transposeLabel("Ebm7", 1))
    }

    @Test fun `transposes uncommon spellings`() {
        assertEquals("F#", transposeLabel("E#", 1))
        assertEquals("C#", transposeLabel("B#", 1))
        assertEquals("C", transposeLabel("C♭", 1))
        assertEquals("F", transposeLabel("F♭", 1))
    }

    @Test fun `leaves repeat marks rests and words alone`() {
        for (s in listOf("%", "-", "N.C.", "D.C.", "")) assertEquals(s, transposeLabel(s, 3))
    }

    @Test fun `transposes every chord in a label holding several`() {
        assertEquals("D E", transposeLabel("C D", 2))
    }

    @Test fun `zero or a full octave keeps the label exactly`() {
        assertEquals("Bb", transposeLabel("Bb", 0))
        assertEquals("Bb", transposeLabel("Bb", 12))
    }

    @Test fun `six nine chord is a quality and not a bass note`() {
        assertEquals("D6/9", transposeLabel("C6/9", 2))
    }

    @Test fun `parse separates root quality and bass`() {
        val c = parseChord("F#m7/C#")!!
        assertEquals(listOf("F#", "m7", "C#"), listOf(c.root, c.quality, c.bass))
        assertNull(parseChord("%"))
    }

    @Test fun `lists the chords of major and minor keys`() {
        assertEquals(listOf("G", "Am", "Bm", "C", "D", "Em", "F#dim"), chordsInKey("G"))
        assertEquals(listOf("Am", "Bdim", "C", "Dm", "Em", "F", "G"), chordsInKey("Am"))
        assertEquals("B♭", chordsInKey("Bb").first())
        assertEquals(emptyList<String>(), chordsInKey(""))
    }
}

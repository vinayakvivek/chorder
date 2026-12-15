package com.vinayak.chorder

import com.vinayak.chorder.model.SetList
import com.vinayak.chorder.model.SetSong
import com.vinayak.chorder.model.keySteps
import com.vinayak.chorder.model.move
import com.vinayak.chorder.model.paginate
import com.vinayak.chorder.model.setFromMap
import com.vinayak.chorder.model.songsFrom
import com.vinayak.chorder.model.toMap
import com.vinayak.chorder.model.toggle
import com.vinayak.chorder.model.withKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** The same cases as the website's setlist.test.ts. */
class SetListTest {
    private fun set(vararg ids: String) = SetList("s", "Gig", ids.map { SetSong(it) }, 1)
    private val SetList.ids get() = songs.joinToString(" ") { it.id }

    @Test fun `counts the steps between two keys`() {
        assertEquals(2, keySteps("G", "A"))
        assertEquals(10, keySteps("Am", "G"))
        assertEquals(0, keySteps("", "G"))
        assertEquals(0, keySteps("G", ""))
    }

    @Test fun `shows the songs of a set in order and in their set keys`() {
        val shown = set("sun", "grace").withKey(AMAZING_GRACE, "A").withKey(RISING_SUN, "C").songsFrom(listOf(AMAZING_GRACE, RISING_SUN))
        assertEquals(listOf("Cm", "A"), shown.map { it.key })
        assertEquals(listOf("Cm", "A"), shown.map { it.lines[0].bars[0].chords[0] })
    }

    @Test fun `the set key holds when the saved song changes key`() {
        val s = set("grace").withKey(AMAZING_GRACE, "A")
        assertEquals("A", s.songsFrom(listOf(AMAZING_GRACE.copy(key = "C")))[0].key)
    }

    @Test fun `choosing the song's own key follows the saved song again`() {
        assertEquals(listOf(SetSong("grace")), set("grace").withKey(AMAZING_GRACE, "A").withKey(AMAZING_GRACE, "G").songs)
    }

    @Test fun `leaves out songs that were deleted and copes with songs that have no key`() {
        assertEquals(listOf("grace"), set("gone", "grace").songsFrom(listOf(AMAZING_GRACE.copy(key = ""))).map { it.id })
    }

    @Test fun `adds a song to the end or takes it out`() {
        assertEquals("a b c", set("a", "b").toggle("c").ids)
        assertEquals("b", set("a", "b").toggle("a").ids)
    }

    @Test fun `moves a song to another song's place`() {
        assertEquals("b c a d", set("a", "b", "c", "d").move("a", "c").ids)
        assertEquals("a d b c", set("a", "b", "c", "d").move("d", "b").ids)
        assertEquals("a b", set("a", "b").move("a", "a").ids)
    }

    @Test fun `saves and reads back and copes with broken data`() {
        val s = set("grace", "sun").withKey(AMAZING_GRACE, "A")
        assertEquals(
            mapOf("name" to "Gig", "songs" to listOf(mapOf("id" to "grace", "key" to "A"), mapOf("id" to "sun", "key" to "")), "serverTimestamp" to 1L),
            s.toMap(),
        )
        assertEquals(s, setFromMap("s", s.toMap()))
        assertEquals(SetList("x", "", listOf(SetSong("a")), 0), setFromMap("x", mapOf("songs" to listOf(emptyMap<String, Any>(), mapOf("id" to "a")))))
    }

    @Test fun `fills a page before starting the next and never splits a line`() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), paginate(listOf(40, 50, 50, 50), 150))
        assertEquals(listOf(listOf(0), listOf(1)), paginate(listOf(100, 100), 150))
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), paginate(listOf(50, 400, 50), 150))
        assertEquals(listOf(emptyList<Int>()), paginate(emptyList(), 150))
    }
}

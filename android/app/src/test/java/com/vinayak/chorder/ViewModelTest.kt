package com.vinayak.chorder

import com.vinayak.chorder.data.Release
import com.vinayak.chorder.data.SongList
import com.vinayak.chorder.model.toggle
import com.vinayak.chorder.model.withKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val songs = FakeSongs(GREENSLEEVES, AMAZING_GRACE, RISING_SUN)
    private val accounts = FakeAccounts()
    private val updates = FakeUpdates()
    private lateinit var vm: ChorderViewModel

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun test(body: TestScope.() -> Unit) = runTest(dispatcher) {
        vm = ChorderViewModel(accounts, { songs }, updates, now = { 999 })
        runCurrent()
        body()
    }

    private fun firstBar(id: String) = songs.stored(id).lines[0].bars[0].chords

    @Test fun `lists songs with the latest edit first`() = test {
        assertEquals(listOf("Amazing Grace", "House of the Rising Sun", "Greensleeves"), vm.visibleSongs!!.map { it.name })
    }

    @Test fun `search ignores case and surrounding spaces`() = test {
        vm.query = " rising "
        assertEquals(listOf("House of the Rising Sun"), vm.visibleSongs!!.map { it.name })
    }

    @Test fun `changing key while reading leaves the saved song alone`() = test {
        vm.openSong("grace"); vm.shiftKey(2); advanceTimeBy(5_000)
        assertEquals("A", vm.shownSong!!.key)
        assertEquals(emptyList<Any>(), songs.saves)
        vm.resetKey()
        assertEquals("G", vm.shownSong!!.key)
    }

    @Test fun `each song opens in its saved key`() = test {
        vm.openSong("grace"); vm.shiftKey(2); vm.back(); vm.openSong("sun")
        assertEquals("Am", vm.shownSong!!.key)
    }

    @Test fun `saving in the key on screen keeps it`() = test {
        vm.openSong("grace"); vm.shiftKey(2); vm.saveInShownKey(); runCurrent()
        assertEquals("A", songs.stored("grace").key)
        assertEquals(listOf("A"), firstBar("grace"))
        assertEquals(0, vm.keyShift)
    }

    @Test fun `opening the editor saves nothing`() = test {
        vm.openSong("grace"); vm.startEditing(); advanceTimeBy(5_000); vm.back(); runCurrent()
        assertEquals(emptyList<Any>(), songs.saves)
    }

    @Test fun `edits save by themselves after a pause and only once`() = test {
        vm.openSong("grace"); vm.startEditing()
        vm.edit { chord("C") }; vm.edit { modify("7") }
        assertFalse(vm.editsSaved)
        advanceTimeBy(2_000)
        assertTrue(vm.editsSaved)
        assertEquals(listOf("C7"), firstBar("grace"))
        assertEquals(1, songs.saves.size)
        assertEquals(999L, songs.stored("grace").updatedAt)
    }

    @Test fun `leaving the editor saves straight away and shows the change`() = test {
        vm.openSong("grace"); vm.startEditing(); vm.edit { chord("C") }; vm.back()
        assertEquals(listOf("C"), firstBar("grace"))
        assertEquals(Screen.Reading, vm.screen)
        assertEquals(listOf("C"), vm.shownSong!!.lines[0].bars[0].chords)
    }

    @Test fun `putting the app away saves straight away`() = test {
        vm.openSong("grace"); vm.startEditing(); vm.edit { chord("C") }; vm.saveNow()
        assertEquals(listOf("C"), firstBar("grace"))
    }

    @Test fun `undoing an already saved edit saves the undo`() = test {
        vm.openSong("grace"); vm.startEditing(); vm.edit { chord("C") }; advanceTimeBy(2_000)
        vm.edit { undo() }; advanceTimeBy(2_000)
        assertEquals(listOf("G"), firstBar("grace"))
    }

    @Test fun `editing starts from the saved key even when reading in another`() = test {
        vm.openSong("grace"); vm.shiftKey(2); vm.startEditing()
        assertEquals("G", vm.editor!!.song.key)
    }

    @Test fun `a cleared name falls back to the last saved one`() = test {
        vm.openSong("grace"); vm.startEditing(); vm.edit { setName("  ") }; vm.back()
        assertEquals("Amazing Grace", songs.stored("grace").name)
    }

    @Test fun `creating a song stores it and opens the editor`() = test {
        vm.createSong(" New one ", "D", 90)
        assertEquals(Screen.Editing, vm.screen)
        val new = songs.state.value.songs.last()
        assertEquals(listOf("New one", "D", 90), listOf(new.name, new.key, new.tempo))
        vm.back()
        assertEquals(Screen.Reading, vm.screen)
        assertEquals("New one", vm.shownSong!!.name)
    }

    @Test fun `duplicating picks a name that is free`() = test {
        vm.openSong("grace"); vm.duplicateSong(); runCurrent()
        assertEquals("Amazing Grace (2)", vm.shownSong!!.name)
        vm.back(); vm.openSong("grace"); vm.duplicateSong(); runCurrent()
        assertEquals("Amazing Grace (3)", vm.shownSong!!.name)
        assertEquals(5, songs.state.value.songs.size)
    }

    @Test fun `deleting returns to the list`() = test {
        vm.openSong("grace"); vm.deleteSong(); runCurrent()
        assertEquals(Screen.Songs, vm.screen)
        assertEquals(2, vm.visibleSongs!!.size)
    }

    @Test fun `a change from elsewhere shows up while reading`() = test {
        vm.openSong("grace")
        songs.state.value = SongList(listOf(AMAZING_GRACE.copy(name = "Renamed"))); runCurrent()
        assertEquals("Renamed", vm.shownSong!!.name)
    }

    @Test fun `signing out saves edits and clears everything for the next person`() = test {
        vm.openSong("grace"); vm.startEditing(); vm.edit { chord("C") }
        vm.signOut(); runCurrent()
        assertEquals(listOf("C"), firstBar("grace"))
        assertNull(vm.user); assertNull(vm.shownSong); assertNull(vm.editor); assertNull(vm.visibleSongs)
        assertEquals(Screen.Songs, vm.screen)
    }

    @Test fun `says so when the server refuses a save`() = test {
        songs.refuse = true
        vm.openSong("grace"); vm.startEditing(); vm.edit { chord("C") }; vm.back()
        assertNotNull(vm.message)
    }

    @Test fun `an empty phone copy is not mistaken for having no songs`() = test {
        songs.state.value = SongList(emptyList(), fromPhone = true); runCurrent()
        assertNull(vm.visibleSongs)
        songs.state.value = SongList(emptyList()); runCurrent()
        assertEquals(0, vm.visibleSongs!!.size)
    }

    @Test fun `a failed load can be retried`() = runTest(dispatcher) {
        var fail = true
        val repo = object : com.vinayak.chorder.data.SongRepository by songs {
            override fun songs() = flow { if (fail) error("denied") else emit(SongList(listOf(AMAZING_GRACE))) }
        }
        vm = ChorderViewModel(accounts, { repo }, now = { 1 }); runCurrent()
        assertTrue(vm.loadFailed)
        fail = false; vm.reload(); runCurrent()
        assertFalse(vm.loadFailed)
        assertEquals(1, vm.visibleSongs!!.size)
    }

    private fun gig() { vm.createSet("Friday gig"); vm.editSet { toggle("grace").toggle("sun").toggle("green") } }

    @Test fun `a set list is saved as it is put together`() = test {
        gig(); runCurrent()
        assertEquals(Screen.SetList, vm.screen)
        assertEquals(listOf("grace", "sun", "green"), songs.sets.value.single().songs.map { it.id })
        assertEquals(999L, songs.sets.value.single().updatedAt)
    }

    @Test fun `performing walks through every page of every song and stops at the ends`() = test {
        gig(); vm.perform(0)
        assertEquals("Amazing Grace", vm.stage!!.song!!.name)
        vm.pagesCounted(2); vm.turn(1)
        assertEquals(1, vm.stage!!.page)
        vm.turn(1)
        assertEquals("House of the Rising Sun" to 0, vm.stage!!.song!!.name to vm.stage!!.page)
        vm.pagesCounted(1); vm.turn(1); vm.pagesCounted(1); vm.turn(1)
        assertEquals("Greensleeves", vm.stage!!.song!!.name)
        assertNull(vm.stage!!.next)
        vm.turn(-1); vm.pagesCounted(1); vm.turn(-1); vm.pagesCounted(2)
        assertEquals("going back lands on the last page", "Amazing Grace" to 1, vm.stage!!.song!!.name to vm.stage!!.page)
        vm.turn(-1); vm.turn(-1)
        assertEquals("Amazing Grace" to 0, vm.stage!!.song!!.name to vm.stage!!.page)
    }

    @Test fun `performing uses the keys of the set and closing returns to it`() = test {
        gig(); vm.editSet { withKey(AMAZING_GRACE, "A") }; vm.perform(0)
        assertEquals("A", vm.stage!!.song!!.key)
        assertEquals("G", songs.stored("grace").key)
        vm.back()
        assertEquals(Screen.SetList, vm.screen)
        vm.back()
        assertEquals(Screen.Songs to true, vm.screen to vm.showingSets)
        vm.back()
        assertFalse(vm.showingSets)
    }

    @Test fun `one song opens as pages in the key on screen and closing keeps the key`() = test {
        vm.openSong("grace"); vm.shiftKey(2); vm.viewPages()
        assertEquals("A", vm.stage!!.song!!.key)
        vm.back()
        assertEquals(Screen.Reading to "A", vm.screen to vm.shownSong!!.key)
    }

    @Test fun `deleting a set keeps its songs`() = test {
        gig(); vm.deleteSet(); runCurrent()
        assertEquals(emptyList<Any>(), songs.sets.value)
        assertEquals(3, vm.visibleSongs!!.size)
        assertEquals(Screen.Songs, vm.screen)
    }

    @Test fun `scrolling through a set moves by whole songs and stopping shows the page it reached`() = test {
        gig(); vm.perform(0); vm.pagesCounted(3)
        assertTrue(vm.skipSong(1))
        assertEquals("House of the Rising Sun" to 0, vm.stage!!.song!!.name to vm.stage!!.page)
        assertTrue(vm.skipSong(-1))
        assertFalse(vm.skipSong(-1))
        vm.pagesCounted(3); vm.showPage(2)
        assertEquals(2, vm.stage!!.page)
    }

    @Test fun `offers a newer version once and installs it on request`() {
        updates.waiting = Release("1.3", "apk")
        test {
            assertEquals("1.3", vm.update!!.version)
            vm.installUpdate(); runCurrent()
            assertEquals(listOf(Release("1.3", "apk")), updates.installed)
            assertNull("done downloading", vm.downloading)
            vm.laterUpdate()
            assertNull(vm.update)
        }
    }

    @Test fun `stays quiet when there is no update or no connection, and says so when a download fails`() {
        updates.fail = true
        test {
            assertNull(vm.update)
            assertNull(vm.message)
        }
        updates.fail = false; updates.waiting = Release("1.3", "apk")
        test {
            updates.fail = true
            vm.installUpdate(); runCurrent()
            assertEquals("Couldn’t download the update. Check your connection, then try again.", vm.message)
            assertNull(vm.downloading)
            assertNotNull(vm.update)
        }
    }
}

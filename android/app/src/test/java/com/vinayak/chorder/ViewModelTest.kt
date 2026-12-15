package com.vinayak.chorder

import com.vinayak.chorder.data.SongList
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
    private lateinit var vm: ChorderViewModel

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun test(body: TestScope.() -> Unit) = runTest(dispatcher) {
        vm = ChorderViewModel(accounts, { songs }, now = { 999 })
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
}

package com.vinayak.chorder

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.vinayak.chorder.data.SongList
import com.vinayak.chorder.model.toggle
import com.vinayak.chorder.model.transposed
import com.vinayak.chorder.share.ChartPrinter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Drives the real screens with a fake song store. Pictures land in build/screens. */
@OptIn(ExperimentalRoborazziApi::class, androidx.compose.ui.test.ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val songs = FakeSongs(GREENSLEEVES, AMAZING_GRACE, RISING_SUN)

    private val updates = FakeUpdates()

    private fun start(signedIn: Boolean = true): ChorderViewModel {
        val vm = ChorderViewModel(FakeAccounts(signedIn), { songs }, updates)
        ui.setContentOn(vm)
        return vm
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.setContentOn(vm: ChorderViewModel) = setContent { Chorder(vm) }
    private fun tap(text: String) = ui.onNodeWithText(text).performClick()
    private fun tapIcon(label: String) = ui.onNodeWithContentDescription(label).performClick()
    private fun picture(name: String) { ui.waitForIdle(); captureScreenRoboImage("build/screens/$name.png") }

    @Test fun `sign in leads to the songs`() {
        start(signedIn = false); picture("signin")
        tap("Sign in with Google")
        ui.onNodeWithText("Amazing Grace").assertIsDisplayed(); picture("songs")
    }

    @Test fun `read a song in another key then go back to the saved one`() {
        start(); tap("Amazing Grace"); picture("reading")
        tapIcon("Key up"); tapIcon("Key up")
        ui.onNodeWithText("Key A").assertIsDisplayed(); picture("reading-in-a")
        tap("reset to G")
        ui.onNodeWithText("Key G").assertIsDisplayed()
    }

    @Test fun `song options and delete confirmation`() {
        start(); tap("Amazing Grace"); tapIcon("Key up"); tapIcon("Song options"); picture("song-options")
        ui.onNodeWithText("Save in key of G#").assertIsDisplayed()
        tap("Delete song"); picture("delete")
        assertEquals(3, songs.state.value.songs.size)
        tap("Delete song")
        ui.waitForIdle()
        assertEquals(2, songs.state.value.songs.size)
    }

    @Test fun `auto scroll moves the chart and stops`() {
        start(); tap("Amazing Grace"); ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        tap("Scroll"); runFor(4_000)
        captureScreenRoboImage("build/screens/scrolling.png")
        ui.onNodeWithText("Verse 1").assertDoesNotExistOrHidden()
        tap("Stop"); runFor(500)
        ui.onNodeWithText("Scroll").assertIsDisplayed()
    }

    /** Auto-scroll never goes idle, so the clock is stepped by hand, letting the main thread catch up in between. */
    private fun runFor(ms: Long) = repeat((ms / 50).toInt()) { ui.mainClock.advanceTimeBy(50); org.robolectric.shadows.ShadowLooper.idleMainLooper() }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistOrHidden() =
        assertTrue(runCatching { assertIsDisplayed() }.isFailure)

    @Test fun `write chords with the pad`() {
        val vm = start(); tap("Amazing Grace"); tapIcon("Edit song"); picture("editing")
        ui.onAllNodesWithContentDescription("Bar 2, Em")[0].performClick()
        tapPad("Am"); tapPad("7"); tapIcon("Bass note"); picture("editing-bass"); tapPad("E")
        assertEquals(listOf("Am7/E"), vm.editor!!.song.lines[1].bars[1].chords)
        tapPad("Add to same bar"); tapPad("F#dim"); picture("editing-crowded")
        assertEquals(listOf("Am7/E", "F#dim"), vm.editor!!.song.lines[1].bars[1].chords)
        tap("Done")
        assertEquals(listOf("Am7/E", "F#dim"), songs.stored("grace").lines[1].bars[1].chords)
    }

    /** Pad keys are the clickable nodes with this text; chart bars describe themselves as "Bar 1, G". */
    private fun tapPad(text: String) = ui.onNode(
        SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Button) and androidx.compose.ui.test.hasText(text),
    ).performClick()

    @Test fun `line options change the line`() {
        val vm = start(); tap("Amazing Grace"); tapIcon("Edit song"); tapIcon("Line 2 options")
        tapIcon("More times"); ui.onNodeWithText("2 times").assertIsDisplayed(); picture("line-options")
        tap("Duplicate line"); ui.waitForIdle()
        assertEquals(listOf(1, 2, 2), vm.editor!!.song.lines.take(3).map { it.repeat })
    }

    @Test fun `create a song`() {
        val vm = start(); tap("New song"); picture("new-song")
        ui.onNode(hasSetTextAction() and androidx.compose.ui.test.hasContentDescription("Name")).performTextInput("Shady Grove")
        tap("D"); tap("Minor"); picture("new-song-filled"); tap("Create song"); picture("new-song-editor")
        assertEquals("Dm", vm.editor!!.song.key)
        tapPad("Dm"); tapPad("C")
        assertEquals(listOf("Dm", "C"), vm.editor!!.song.lines[0].bars.flatMap { it.chords })
    }

    @Test fun `put a set together and perform it`() {
        val vm = start(); tap("Set lists"); picture("sets-empty")
        tap("New set list")
        ui.onNode(hasSetTextAction() and androidx.compose.ui.test.hasContentDescription("Name")).performTextInput("Friday gig")
        tap("Create set list"); tap("Add songs")
        tap("Amazing Grace"); tap("House of the Rising Sun"); tap("Greensleeves"); picture("set-add")
        tap("Done, 3 songs"); ui.waitForIdle()
        tapIcon("Amazing Grace, key G"); tap("A"); picture("set-key")
        assertEquals("A", vm.setSongs[0].key)
        androidx.test.espresso.Espresso.pressBack(); ui.waitForIdle(); picture("set")
        tap("Perform"); ui.waitForIdle(); picture("perform")
        ui.onNodeWithText("Page 1 of 2").assertIsDisplayed()
        ui.onNodeWithText("Next: House of the Rising Sun in Am").assertIsDisplayed()
        tapIcon("Next page"); ui.waitForIdle(); picture("perform-2")
        ui.onNodeWithText("Page 2 of 2").assertIsDisplayed()
        ui.onNodeWithContentDescription("Song pages").performTouchInput { swipeLeft() }; ui.waitForIdle()
        assertEquals("House of the Rising Sun", vm.stage!!.song!!.name)
        ui.onNodeWithContentDescription("Song pages").performTouchInput { swipeRight() }; ui.waitForIdle()
        ui.onNodeWithText("Page 2 of 2").assertIsDisplayed()
        ui.onNodeWithContentDescription("Song pages").performKeyInput { pressKey(Key.PageDown) }; ui.waitForIdle()
        assertEquals("House of the Rising Sun", vm.stage!!.song!!.name)
        tapIcon("Close"); ui.onNodeWithText("Perform").assertIsDisplayed()
    }

    @Test fun `drag a song to a new place in the set`() {
        val vm = start(); vm.createSet("Gig"); vm.editSet { toggle("grace").toggle("sun").toggle("green") }; ui.waitForIdle()
        ui.onNodeWithContentDescription("Move Greensleeves").performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, -13.2.dp.toPx())) }; up() }
        ui.waitForIdle()
        assertEquals(listOf("green", "grace", "sun"), vm.setSongs.map { it.id })
    }

    @Test @Config(qualifiers = "w1180dp-h820dp-land-xhdpi") fun `a sideways tablet shows two columns`() {
        start(); tap("Amazing Grace"); tapIcon("View as pages"); picture("pages-tablet")
        ui.onNodeWithText("Page 1 of 1").assertIsDisplayed()
        ui.onNodeWithText("Ending").assertIsDisplayed()
    }

    @Test fun `new account sees how to start`() {
        songs.state.value = SongList(emptyList())
        start(); ui.onNodeWithText("Write your first song").assertIsDisplayed(); picture("empty")
    }

    @Test fun `prints onto as many pages as the song needs`() {
        val pages = mutableListOf<Bitmap>()
        val long = AMAZING_GRACE.copy(lines = AMAZING_GRACE.lines + AMAZING_GRACE.lines + AMAZING_GRACE.lines).transposed(1)
        ChartPrinter(ui.activity).print(long) {
            Bitmap.createBitmap(ChartPrinter.WIDTH * 2, ChartPrinter.HEIGHT * 2, Bitmap.Config.ARGB_8888).also { pages += it }.let { Canvas(it).apply { drawColor(Color.WHITE); scale(2f, 2f) } }
        }
        assertEquals(3, pages.size)
        File("build/screens").mkdirs()
        File("build/screens/pdf.png").outputStream().use { pages[0].compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val gutter = AMAZING_GRACE.copy(lines = AMAZING_GRACE.lines.mapIndexed { i, l -> l.copy(repeat = listOf(2, 1, 3, 1, 10, 1, 4, 2)[i], bars = if (i == 4) l.bars.take(2) else l.bars) })

    private fun middle(node: androidx.compose.ui.test.SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot.center.y

    @Test fun `repeats sit level with the chords they follow`() {
        songs.state.value = SongList(listOf(gutter))
        start(); tap("Amazing Grace"); picture("repeats")
        assertEquals(middle(ui.onAllNodesWithText("G7")[0]), middle(ui.onNodeWithText("×2", substring = false)), 4f)
        tapIcon("Edit song"); picture("repeats-editing"); tap("Done"); tapIcon("View as pages"); picture("repeats-pages")
    }

    @Test fun `pages scroll by themselves from the page on show and stop on the page reached`() {
        val long = AMAZING_GRACE.copy(lines = List(3) { r -> AMAZING_GRACE.lines.map { it.copy(id = "$r-${it.id}", section = if (it.section.isBlank()) "" else "${it.section} round $r") } }.flatten())
        songs.state.value = SongList(listOf(long))
        val vm = start(); tap("Amazing Grace"); tapIcon("View as pages"); ui.waitForIdle()
        tapIcon("Next page"); ui.waitForIdle()
        assertEquals(1, vm.stage!!.page)
        ui.mainClock.autoAdvance = false
        tap("Scroll"); runFor(4_000)
        captureScreenRoboImage("build/screens/pages-scrolling.png")
        ui.onNodeWithText("Verse 1 round 0").assertDoesNotExistOrHidden()
        ui.onNodeWithContentDescription("Song pages").performClick(); runFor(500)
        ui.onNodeWithText("Resume").assertIsDisplayed()
        ui.onNodeWithContentDescription("Song pages").performKeyInput { pressKey(Key.PageDown) }; runFor(500)
        tap("Stop"); runFor(500)
        ui.mainClock.autoAdvance = true; ui.waitForIdle()
        assertEquals(2, vm.stage!!.page)
        ui.onNodeWithText("Page 3 of", substring = true).assertIsDisplayed()
    }

    @Test fun `a pedal scrolls through a set song by song`() {
        val vm = start(); vm.createSet("Gig"); vm.editSet { toggle("sun").toggle("grace") }; vm.perform(0); ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        tapIcon("Scroll"); runFor(500)
        ui.onNodeWithText("Next: Amazing Grace in G").assertIsDisplayed()
        ui.onNodeWithContentDescription("Song pages").performKeyInput { pressKey(Key.PageDown) }; runFor(500)
        assertEquals("Amazing Grace", vm.stage!!.song!!.name)
        ui.onNodeWithText("Verse 1").assertIsDisplayed()
        ui.onNodeWithContentDescription("Song pages").performKeyInput { pressKey(Key.PageUp) }; runFor(500)
        assertEquals("House of the Rising Sun", vm.stage!!.song!!.name)
        androidx.test.espresso.Espresso.pressBack(); runFor(500)
        assertEquals("Back stops the scroll first", Screen.Stage, vm.screen)
        ui.onNodeWithText("Page 1 of 1").assertIsDisplayed()
    }

    @Test fun `a new version is offered on the song list`() {
        updates.waiting = com.vinayak.chorder.data.Release("1.3", "apk")
        start(); ui.onNodeWithText("Version 1.3 is ready").assertIsDisplayed(); picture("update")
        tap("Update"); ui.waitForIdle()
        assertEquals(1, updates.installed.size)
        tapIcon("Not now")
        ui.onNodeWithText("Version 1.3 is ready").assertDoesNotExistOrHidden()
    }
}

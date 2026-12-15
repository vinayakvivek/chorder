package com.vinayak.chorder.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.vinayak.chorder.ChorderViewModel
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.details
import com.vinayak.chorder.model.paginate
import kotlin.math.abs

private val Rule = Color(0xFF777777)
private val Faint = Color(0xFF444444)

/** What page-turner pedals send; they act as keyboards. */
private val FORWARD = setOf(Key.DirectionRight, Key.DirectionDown, Key.PageDown, Key.Spacebar, Key.Enter)
private val BACK = setOf(Key.DirectionLeft, Key.DirectionUp, Key.PageUp)

/** White pages laid out like the PDF, shaped to the screen: turned, never scrolled. */
@Composable
fun StageScreen(vm: ChorderViewModel) {
    val stage = vm.stage ?: return
    val song = stage.song ?: return
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    FullScreen()

    fun onKey(event: KeyEvent): Boolean {
        val by = when (event.key) { in FORWARD -> 1; in BACK -> -1; else -> return false }
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) vm.turn(by)
        return true
    }

    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        Pages(
            song, stage.page, vm::pagesCounted,
            Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = "Song pages" }
                .onKeyEvent(::onKey).focusRequester(focus).focusable()
                .pointerInput(Unit) { detectTapGestures { vm.turn(if (it.x < size.width / 3) -1 else 1) } }
                .pointerInput(Unit) {
                    var moved = 0f
                    detectHorizontalDragGestures({ moved = 0f }, { if (abs(moved) > 45.dp.toPx()) vm.turn(if (moved < 0) 1 else -1) }) { _, by -> moved += by }
                },
        )
        HorizontalDivider(color = Color(0xFFCCCCCC))
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.Rounded.Close, "Close", { vm.back() }, tint = Color.Black)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text("Page ${stage.page.coerceAtMost(stage.pages - 1) + 1} of ${stage.pages}", style = style(15.sp, color = Faint), maxLines = 1)
                stage.next?.let { Text("Next: ${it.name}" + if (it.key.isBlank()) "" else " in ${it.key}", style = style(17.sp, 700, Color.Black), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous page", { vm.turn(-1) }, tint = if (stage.canGoBack) Color.Black else Color.LightGray, enabled = stage.canGoBack)
            RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next page", { vm.turn(1) }, tint = if (stage.canGoOn) Color.Black else Color.LightGray, enabled = stage.canGoOn)
        }
    }
}

/** Measures the whole song, shares it out over pages, and shows one. Wide screens get two columns, like an open book. */
@Composable
private fun Pages(song: Song, page: Int, onCount: (Int) -> Unit, modifier: Modifier) = SubcomposeLayout(modifier) { room ->
    val margin = (if (room.maxWidth.toDp() < 600.dp) 20.dp else 40.dp).roundToPx()
    val top = margin.coerceAtMost(28.dp.roundToPx())
    val gap = 48.dp.roundToPx()
    val across = if (room.maxWidth > room.maxHeight && room.maxWidth.toDp() >= 700.dp) 2 else 1
    val column = (room.maxWidth - 2 * margin - (across - 1) * gap) / across
    val size = (column.toDp().value * 0.036f).coerceIn(23f, 30f).sp

    val blocks = subcompose(song to size) {
        PageTitle(song)
        song.lines.forEach { PageLine(it, size) }
    }.map { it.measure(Constraints.fixedWidth(column)) }
    val columns = paginate(blocks.map { it.height }, room.maxHeight - 2 * top)
    val pages = (columns.size + across - 1) / across
    onCount(pages)

    layout(room.maxWidth, room.maxHeight) {
        columns.drop(page.coerceIn(0, pages - 1) * across).take(across).forEachIndexed { c, items ->
            var y = top
            items.forEach { blocks[it].place(margin + c * (column + gap), y); y += blocks[it].height }
        }
    }
}

@Composable
private fun PageTitle(song: Song) = Column(Modifier.padding(bottom = 16.dp)) {
    Text(song.name, Modifier.semantics { heading() }, style = style(26.sp, 700, Color.Black))
    song.details().takeIf { it.isNotEmpty() }?.let { Text(it, style = style(16.sp, color = Faint)) }
}

@Composable
private fun PageLine(line: Line, size: TextUnit) = Column(Modifier.padding(bottom = 18.dp)) {
    val words = size * 0.72f
    if (line.section.isNotBlank()) Text(line.section, Modifier.padding(top = 2.dp, bottom = 8.dp).semantics { heading() }, style = style(words, 700, Color.Black))
    if (line.bars.isNotEmpty()) BarRows(line.bars, size, with(LocalDensity.current) { size.toDp() } * 1.6f, Modifier.fillMaxWidth(), ink = Color.Black, rule = Rule)
    if (line.lyrics.isNotBlank() || line.repeat > 1) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(line.lyrics, Modifier.weight(1f), style = style(words, color = Color(0xFF111111)).copy(lineHeight = words * 1.3f))
        if (line.repeat > 1) Text("×${line.repeat}", style = style(words, 700, Color.Black))
    }
}

/** Hides the system bars and keeps the screen on. */
@Composable
private fun FullScreen() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()); view.keepScreenOn = false }
    }
}

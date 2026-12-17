package com.vinayak.chorder.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceAtMost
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
import com.vinayak.chorder.model.repeatRoom
import kotlin.math.abs
import kotlinx.coroutines.launch

private val Rule = Color(0xFF777777)
private val Faint = Color(0xFF444444)

/** What page-turner pedals send; they act as keyboards. */
private val FORWARD = setOf(Key.DirectionRight, Key.DirectionDown, Key.PageDown, Key.Spacebar, Key.Enter)
private val BACK = setOf(Key.DirectionLeft, Key.DirectionUp, Key.PageUp)

/** Widest a scrolling page gets, so bars don't spread thin on big screens. */
private val SHEET = 820.dp

private fun sizeFor(column: Dp) = (column.value * 0.036f).coerceIn(23f, 30f).sp

/** White pages laid out like the PDF and shaped to the screen. They are turned, or join into one long sheet that scrolls by itself. */
@Composable
fun StageScreen(vm: ChorderViewModel) {
    val stage = vm.stage ?: return
    val song = stage.song ?: return
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val speed = rememberScrollSpeed()
    val list = rememberLazyListState()
    var scrolling by rememberSaveable { mutableStateOf(false) }
    var paused by rememberSaveable { mutableStateOf(false) }
    /** The first block of each page, and the block to find again once the pages are back. */
    val firsts = remember { mutableListOf(0) }
    var returnTo by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    FullScreen()

    fun startScroll() {
        val from = firsts.getOrElse(stage.page) { 0 }
        paused = false; scrolling = true
        scope.launch { list.scrollToItem(from) }
    }
    fun stopScroll() { returnTo = list.firstVisibleItemIndex.coerceAtMost(song.lines.size); scrolling = false }

    fun turn(by: Int) {
        if (!scrolling) return vm.turn(by)
        val seen = list.layoutInfo
        val height = seen.viewportSize.height
        val last = seen.visibleItemsInfo.lastOrNull()
        // Barely into a song, going back means the one before.
        val atEdge = if (by > 0) last == null || last.index == seen.totalItemsCount - 1 && last.offset + last.size <= height
            else list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < height * 0.1f
        if (atEdge && vm.skipSong(by)) { paused = false; scope.launch { list.scrollToItem(0) } }
        else if (!atEdge || by < 0) scope.launch { list.scrollBy(by * height * 0.85f) }
    }

    fun onKey(event: KeyEvent): Boolean {
        val pressed = event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0
        if (scrolling && event.key == Key.Spacebar) { if (pressed) paused = !paused; return true }
        val by = when (event.key) { in FORWARD -> 1; in BACK -> -1; else -> return false }
        if (pressed) turn(by)
        return true
    }

    BackHandler(scrolling) { stopScroll() }
    AutoScroll(list, scrolling && !paused, speed.value) { paused = true }

    val onTap by rememberUpdatedState<(Boolean) -> Unit> { left -> if (scrolling) paused = !paused else turn(if (left) -1 else 1) }
    val onSwipe by rememberUpdatedState(::turn)
    val upNext = stage.next?.let { "Next: ${it.name}" + if (it.key.isBlank()) "" else " in ${it.key}" }

    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        val paper = Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = "Song pages" }
            .onKeyEvent(::onKey).focusRequester(focus).focusable()
            .pointerInput(Unit) { detectTapGestures { onTap(it.x < size.width / 3) } }
            .pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures({ moved = 0f }, { if (abs(moved) > 45.dp.toPx()) onSwipe(if (moved < 0) 1 else -1) }) { _, by -> moved += by }
            }
        Box(paper) {
            if (scrolling) LongPage(song, upNext, list) else Pages(song, stage.page) { starts ->
                firsts.clear(); firsts += starts
                vm.pagesCounted(starts.size)
                returnTo?.let { block -> returnTo = null; vm.showPage(starts.indexOfLast { it <= block }) }
            }
        }
        HorizontalDivider(color = Color(0xFFCCCCCC))
        if (scrolling) ScrollBar(speed, paused, Modifier.widthIn(max = 460.dp).align(Alignment.CenterHorizontally), onPaper = true, onPause = { paused = !paused }, onStop = ::stopScroll)
        else BoxWithConstraints {
            val brief = stage.songs.size > 1 && maxWidth < 600.dp
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Rounded.Close, "Close", { vm.back() }, tint = Color.Black)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text("Page ${stage.page.coerceAtMost(stage.pages - 1) + 1} of ${stage.pages}", style = style(15.sp, color = Faint), maxLines = 1)
                    upNext?.let { Text(it, style = style(17.sp, 700, Color.Black), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous page", { vm.turn(-1) }, tint = if (stage.canGoBack) Color.Black else Color.LightGray, enabled = stage.canGoBack)
                RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next page", { vm.turn(1) }, tint = if (stage.canGoOn) Color.Black else Color.LightGray, enabled = stage.canGoOn)
                Spacer(Modifier.width(8.dp))
                if (brief) Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black).clickable(role = Role.Button, onClick = ::startScroll), Alignment.Center) {
                    Icon(Icons.Rounded.ArrowDownward, "Scroll", Modifier.size(22.dp), tint = Color.White)
                } else PrimaryButton("Scroll", ::startScroll, icon = Icons.Rounded.ArrowDownward, height = 48.dp, fill = Color.Black, ink = Color.White)
            }
        }
    }
}

/** The whole song on one long page, with the next song's name after the last line. Space below lets the last lines rise to reading height. */
@Composable
private fun LongPage(song: Song, upNext: String?, list: LazyListState) = BoxWithConstraints(Modifier.fillMaxSize(), Alignment.TopCenter) {
    val margin = if (maxWidth < 600.dp) 20.dp else 40.dp
    val column = (maxWidth - margin * 2).coerceAtMost(SHEET)
    val size = sizeFor(column)
    val room = repeatRoom(song.lines)
    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues((maxWidth - column) / 2, margin.coerceAtMost(28.dp), (maxWidth - column) / 2, maxHeight * 0.6f), horizontalAlignment = Alignment.CenterHorizontally) {
        item { PageTitle(song) }
        items(song.lines) { PageLine(it, size, room) }
        upNext?.let {
            item {
                Column(Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = Color(0xFFCCCCCC))
                    Text(it, Modifier.padding(top = 12.dp), style = style(20.sp, 700, Color.Black))
                }
            }
        }
    }
}

/** Measures the whole song, shares it out over pages, and shows one. Wide screens get two columns, like an open book. Reports each page's first block. */
@Composable
private fun Pages(song: Song, page: Int, onLaidOut: (List<Int>) -> Unit) = SubcomposeLayout(Modifier.fillMaxSize()) { space ->
    val margin = (if (space.maxWidth.toDp() < 600.dp) 20.dp else 40.dp).roundToPx()
    val top = margin.coerceAtMost(28.dp.roundToPx())
    val gap = 48.dp.roundToPx()
    val across = if (space.maxWidth > space.maxHeight && space.maxWidth.toDp() >= 700.dp) 2 else 1
    val column = (space.maxWidth - 2 * margin - (across - 1) * gap) / across
    val size = sizeFor(column.toDp())
    val room = repeatRoom(song.lines)

    val blocks = subcompose(song to size) {
        PageTitle(song)
        song.lines.forEach { PageLine(it, size, room) }
    }.map { it.measure(Constraints.fixedWidth(column)) }
    val spreads = paginate(blocks.map { it.height }, space.maxHeight - 2 * top).chunked(across)
    onLaidOut(spreads.map { it.first().first() })

    layout(space.maxWidth, space.maxHeight) {
        spreads[page.coerceIn(spreads.indices)].forEachIndexed { c, items ->
            var y = top
            items.forEach { blocks[it].place(margin + c * (column + gap), y); y += blocks[it].height }
        }
    }
}

@Composable
private fun PageTitle(song: Song) = Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
    Text(song.name, Modifier.semantics { heading() }, style = style(26.sp, 700, Color.Black))
    song.details().takeIf { it.isNotEmpty() }?.let { Text(it, style = style(16.sp, color = Faint)) }
}

@Composable
private fun PageLine(line: Line, size: TextUnit, room: Float) = Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
    val words = size * 0.72f
    if (line.section.isNotBlank()) Text(line.section, Modifier.padding(top = 2.dp, bottom = 8.dp).semantics { heading() }, style = style(words, 700, Color.Black))
    if (line.bars.isNotEmpty()) BarRows(line.bars, size, with(LocalDensity.current) { size.toDp() } * 1.6f, Modifier.fillMaxWidth(), repeat = line.repeat, room = room, ink = Color.Black, rule = Rule)
    Words(line, words, words * 1.3f, 4.dp, ink = Color.Black, lyric = Color(0xFF111111))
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

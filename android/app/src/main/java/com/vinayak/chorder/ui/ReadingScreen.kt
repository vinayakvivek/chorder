package com.vinayak.chorder.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vinayak.chorder.ChorderViewModel
import com.vinayak.chorder.share.sharePdf
import com.vinayak.chorder.share.shareText

@Composable
fun ReadingScreen(vm: ChorderViewModel) {
    val song = vm.shownSong ?: return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reading", Context.MODE_PRIVATE) }
    var textScale by remember { mutableFloatStateOf(prefs.getFloat("textScale", 1f)) }
    var speed by remember { mutableIntStateOf(prefs.getInt("speed", 3)) }
    var scrolling by rememberSaveable(song.id) { mutableStateOf(false) }
    var paused by rememberSaveable(song.id) { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val density = LocalDensity.current

    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    androidx.activity.compose.BackHandler(scrolling) { scrolling = false }

    LaunchedEffect(scrolling, paused, speed) {
        if (!scrolling || paused) return@LaunchedEffect
        val perSecond = with(density) { (speed * 4).dp.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val time = withFrameNanos { it }
            // Raw deltas, so dragging the page by hand never cancels the scroll; it just waits.
            if (!list.isScrollInProgress) list.dispatchRawDelta(perSecond * (time - last) / 1e9f)
            last = time
            if (!list.canScrollForward) { paused = true; break }
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            if (!scrolling) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to songs", { vm.back() })
                Title(song.name, 22.sp, Modifier.weight(1f).padding(horizontal = 4.dp), lines = 2)
                RoundIcon(Icons.Outlined.Description, "View as pages", vm::viewPages)
                RoundIcon(Icons.Rounded.Edit, "Edit song", vm::startEditing)
                RoundIcon(Icons.Rounded.MoreVert, "Song options", { menu = true })
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().pinch(onZoom = { textScale = (textScale * it).coerceIn(0.7f, 2.2f) }, onEnd = { prefs.edit().putFloat("textScale", textScale).apply() }),
                state = list,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = if (scrolling) 16.dp else 4.dp, bottom = if (scrolling) 120.dp else 20.dp),
            ) {
                itemsIndexed(song.lines, key = { _, l -> l.id }) { i, line ->
                    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                        if (line.section.isNotBlank()) Text(
                            line.section, Modifier.padding(top = if (i == 0) 0.dp else 10.dp, bottom = 10.dp).semantics { heading() },
                            style = style(17.sp * textScale, 600, Ink.brass),
                        )
                        if (line.bars.isNotEmpty()) BarRows(line.bars, 25.sp * textScale, 40.dp * textScale, Modifier.fillMaxWidth())
                        if (line.lyrics.isNotBlank() || line.repeat > 1) Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Text(line.lyrics, Modifier.weight(1f), style = style(18.sp * textScale, color = Ink.lyric).copy(lineHeight = 24.sp * textScale))
                            if (line.repeat > 1) Text("×${line.repeat}", style = style(18.sp * textScale, 700))
                        }
                    }
                }
            }
            if (!scrolling) {
                HorizontalDivider(color = Ink.raised)
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    KeyStepper(vm, song.key)
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    PrimaryButton("Scroll", { scrolling = true; paused = false }, icon = Icons.Rounded.ArrowDownward)
                }
            }
        }
        if (scrolling) ScrollBar(
            speed, paused, Modifier.align(Alignment.BottomCenter),
            onSpeed = { speed = it.coerceIn(1, 9); prefs.edit().putInt("speed", speed).apply() },
            onPause = { paused = !paused }, onStop = { scrolling = false },
        )
    }

    if (menu) SongSheet(
        song.name, song.key.takeIf { vm.keyShift != 0 }, { menu = false },
        onPdf = { menu = false; runCatching { sharePdf(context, song) }.onFailure { vm.message = "Couldn’t make the PDF." } },
        onText = { menu = false; shareText(context, song) },
        onSaveKey = { menu = false; vm.saveInShownKey() },
        onDuplicate = { menu = false; vm.duplicateSong() },
        onDelete = { menu = false; deleting = true },
    )
    if (deleting) DeleteDialog(song.name, { deleting = false }) { deleting = false; vm.deleteSong() }
}

@Composable
private fun KeyStepper(vm: ChorderViewModel, key: String) {
    val shifted = vm.keyShift != 0
    val saved = vm.savedSong?.key.orEmpty()
    RoundIcon(Icons.Rounded.Remove, "Key down", { vm.shiftKey(-1) }, fill = Ink.surface)
    Column(
        Modifier.width(96.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = shifted, role = Role.Button, onClick = vm::resetKey),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Text(if (key.isNotBlank()) "Key $key" else if (shifted) "%+d".format(vm.keyShift) else "No key", style = style(20.sp, 700), maxLines = 1)
        Text(
            if (!shifted) "as saved" else if (saved.isBlank()) "reset" else "reset to $saved",
            style = style(14.sp, color = if (shifted) Ink.brass else Ink.quiet), maxLines = 1,
        )
    }
    RoundIcon(Icons.Rounded.Add, "Key up", { vm.shiftKey(1) }, fill = Ink.surface)
}

@Composable
private fun ScrollBar(speed: Int, paused: Boolean, modifier: Modifier, onSpeed: (Int) -> Unit, onPause: () -> Unit, onStop: () -> Unit) = Row(
    modifier.padding(20.dp).fillMaxWidth().height(64.dp).clip(RoundedCornerShape(20.dp)).background(Ink.raised).padding(horizontal = 8.dp),
    Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    RoundIcon(Icons.Rounded.Remove, "Scroll slower", { onSpeed(speed - 1) })
    Text("Speed $speed", style = style(17.sp, 600).copy(textAlign = TextAlign.Center), maxLines = 1)
    RoundIcon(Icons.Rounded.Add, "Scroll faster", { onSpeed(speed + 1) })
    PadKey(if (paused) "Resume" else "Pause", onPause, Modifier.width(84.dp), size = 17.sp)
    PrimaryButton("Stop", onStop, height = 48.dp)
}

/** Two-finger zoom that leaves one-finger scrolling to the list. */
private fun Modifier.pinch(onZoom: (Float) -> Unit, onEnd: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        var zoomed = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } > 1) {
                zoomed = true
                onZoom(event.calculateZoom())
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
        if (zoomed) onEnd()
    }
}

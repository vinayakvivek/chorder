@file:OptIn(ExperimentalLayoutApi::class)

package com.vinayak.chorder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vinayak.chorder.ChorderViewModel
import com.vinayak.chorder.model.Bar
import com.vinayak.chorder.model.chordsInKey
import com.vinayak.chorder.model.repeatRoom

@Composable
fun EditorScreen(vm: ChorderViewModel) {
    val state = vm.editor ?: return
    val song = state.song
    val room = repeatRoom(song.lines.map { if (it.bars.isEmpty()) it.copy(bars = listOf(Bar())) else it })
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    var keySheet by rememberSaveable { mutableStateOf(false) }
    var lineSheet by rememberSaveable { mutableStateOf<Int?>(null) }
    var inField by remember { mutableStateOf(false) }
    val typing = inField && WindowInsets.isImeVisible

    LaunchedEffect(state.line, song.lines.size) {
        val seen = list.layoutInfo.visibleItemsInfo.find { it.index == state.line }
        val bottom = list.layoutInfo.viewportEndOffset
        if (seen == null || seen.offset < 0 || seen.offset + seen.size > bottom) list.animateScrollToItem(state.line)
    }

    Column(Modifier.fillMaxSize().onFocusChanged { inField = it.hasFocus }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BareTextField(
                song.name, { vm.edit { setName(it) } }, "Song name", Modifier.weight(1f).height(48.dp), "Song name", style(22.sp, 700),
                KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done), KeyboardActions(onDone = { focus.clearFocus() }),
            )
            RoundIcon(Icons.AutoMirrored.Rounded.Undo, "Undo", { vm.edit { undo() } }, tint = if (state.canUndo) Ink.text else Ink.barLine, enabled = state.canUndo)
            PrimaryButton("Done", { vm.back() }, height = 44.dp)
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Chip(if (song.key.isBlank()) "Set key" else "Key ${song.key}") { keySheet = true }
            Chip(song.tempo?.let { "Tempo $it" } ?: "Set tempo") { keySheet = true }
            Spacer(Modifier.weight(1f))
            Text(if (!vm.editsSaved) "Saving…" else if (vm.waitingToSync) "Saved on phone" else "Saved", style = style(15.sp, color = Ink.quiet), maxLines = 1)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 16.dp)) {
            itemsIndexed(song.lines, key = { _, l -> l.id }) { l, line ->
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    if (line.section.isNotBlank()) Text(line.section, Modifier.padding(vertical = 6.dp).semantics { heading() }, style = style(17.sp, 600, Ink.brass))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BarRows(
                            line.bars.ifEmpty { listOf(Bar()) }, 23.sp, 46.dp, Modifier.weight(1f), if (l == state.line) state.bar else -1, line.repeat, room,
                        ) { b -> focus.clearFocus(); vm.edit { select(l, b) } }
                        RoundIcon(Icons.Rounded.MoreVert, "Line ${l + 1} options", { focus.clearFocus(); lineSheet = l }, tint = Ink.quiet)
                    }
                    BareTextField(
                        line.lyrics, { vm.edit { setLyrics(l, it) } }, "Lyrics for line ${l + 1}", Modifier.fillMaxWidth().padding(end = 12.dp).height(44.dp), "Add lyrics",
                        style(18.sp, color = Ink.lyric), KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        KeyboardActions(onDone = { focus.clearFocus() }),
                    )
                }
            }
        }
        if (!typing) ChordPad(vm)
    }

    if (keySheet) KeyTempoSheet(song.key, song.tempo, { keySheet = false }) { key, tempo -> keySheet = false; vm.edit { setKeyAndTempo(key, tempo) } }
    lineSheet?.let { l ->
        val line = song.lines.getOrNull(l) ?: return@let
        val close = { lineSheet = null }
        LineSheet(
            l + 1, line, close, { vm.edit { setSection(l, it) } }, { vm.edit { setRepeat(l, it) } },
            onDuplicate = { close(); vm.edit { duplicateLine(l) } }, onInsert = { close(); vm.edit { insertLineAbove(l) } }, onDelete = { close(); vm.edit { deleteLine(l) } },
        )
    }
}

@Composable
private fun Chip(text: String, onClick: () -> Unit) = Box(
    Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(Ink.surface).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
    Alignment.Center,
) { Text(text, style = style(16.sp, 600), maxLines = 1) }

private sealed interface Key {
    data class Chord(val label: String) : Key
    data class Swap(val label: String) : Key
}

private val MODIFIERS = listOf("m", "7", "maj7", "sus4", "dim", "/")

@Composable
private fun ChordPad(vm: ChorderViewModel) {
    val state = vm.editor ?: return
    val inKey = chordsInKey(state.song.key)
    var other by rememberSaveable { mutableStateOf(false) }
    // A bass note can be any note; afterwards the pad goes back to what it was showing.
    val showAll = other || state.bassNext || inKey.isEmpty()
    val keys = (if (showAll) ROOTS + "%" else inKey).map { Key.Chord(it) } + if (inKey.isEmpty()) emptyList() else listOf(Key.Swap(if (showAll) "In key" else "Other"))

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(Ink.surface).navigationBarsPadding().padding(12.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        KeyGrid(keys, if (showAll) 5 else 4) { key, cell ->
            when (key) {
                is Key.Chord -> PadKey(key.label, { vm.edit { chord(key.label) } }, cell, Ink.key, size = if (key.label.length > 4) 18.sp else 21.sp, height = 50.dp, label = if (key.label == "%") "Repeat the bar before" else null)
                is Key.Swap -> PadKey(key.label, { if (state.bassNext) vm.edit { toggleBass() } else other = !other }, cell, Color.Transparent, size = 17.sp, height = 50.dp)
            }
        }
        KeyGrid(MODIFIERS, 6) { mod, cell ->
            if (mod == "/") PadKey("/", { vm.edit { toggleBass() } }, cell, selected = state.bassNext, size = 17.sp, height = 46.dp, label = "Bass note")
            else PadKey(mod, { vm.edit { modify(mod) } }, cell, size = 17.sp, height = 46.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PadKey("Add to same bar", { vm.edit { toggleSameBar() } }, Modifier.weight(1.4f), Color.Transparent, state.sameBar, 16.sp, 46.dp)
            PadKey("New line", { vm.edit { newLine() } }, Modifier.weight(1f), Color.Transparent, size = 16.sp, height = 46.dp)
            Box(Modifier.weight(0.8f), Alignment.Center) { RoundIcon(Icons.AutoMirrored.Rounded.Backspace, "Erase", { vm.edit { erase() } }) }
        }
    }
}

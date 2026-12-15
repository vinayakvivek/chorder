package com.vinayak.chorder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.vinayak.chorder.ChorderViewModel
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.move
import com.vinayak.chorder.model.parseChord
import com.vinayak.chorder.model.toggle
import com.vinayak.chorder.model.withKey
import kotlin.math.roundToInt

private enum class Panel { Add, Menu, Rename, Delete }

@Composable
fun SetScreen(vm: ChorderViewModel) {
    val set = vm.set ?: return
    val songs = vm.setSongs
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val close = { panel = null }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to set lists", { vm.back() })
            Title(set.name, 22.sp, Modifier.weight(1f).padding(horizontal = 4.dp), lines = 2)
            RoundIcon(Icons.Rounded.MoreVert, "Set list options", { panel = Panel.Menu })
        }
        if (songs.isEmpty()) {
            Notice("No songs yet", "Add the songs you’ll play, then drag them into order.") { PrimaryButton("Add songs", { panel = Panel.Add }, icon = Icons.Rounded.Add) }
        } else {
            SetSongs(songs, Modifier.weight(1f), { picked = it }) { id, target -> vm.editSet { move(id, target) } }
            HorizontalDivider(color = Ink.raised)
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                PadKey("Add songs", { panel = Panel.Add }, Modifier.width(128.dp), Ink.surface, height = 56.dp)
                PrimaryButton("Perform", { vm.perform(0) })
            }
        }
    }

    val at = songs.indexOfFirst { it.id == picked }
    if (at >= 0) Sheet({ picked = null }, 6.dp) {
        val song = songs[at]
        Title(song.name, 22.sp, Modifier.padding(bottom = 6.dp), lines = 2)
        if (song.key.isBlank()) Text("To play this in another key, edit the song and set its key first.", style = style(16.sp, color = Ink.quiet)) else {
            Text("Key for this set", style = style(16.sp, color = Ink.lyric))
            KeyGrid(ROOTS, 6) { root, cell ->
                PadKey(root, { vm.allSongs.find { it.id == song.id }?.let { saved -> vm.editSet { withKey(saved, root) } } }, cell, selected = parseChord(song.key)?.root == root)
            }
        }
        MenuItem("Perform from here", { picked = null; vm.perform(at) })
        MenuItem("Remove from set list", { picked = null; vm.editSet { toggle(song.id) } }, color = Ink.danger)
    }
    when (panel) {
        Panel.Add -> AddSongs(vm, close)
        Panel.Menu -> Sheet(close) {
            Title(set.name, 22.sp, Modifier.padding(bottom = 8.dp), lines = 2)
            MenuItem("Rename", { panel = Panel.Rename })
            MenuItem("Duplicate set list", { close(); vm.duplicateSet() })
            MenuItem("Delete set list", { panel = Panel.Delete }, color = Ink.danger)
        }
        Panel.Rename -> NameSheet("Rename set list", "Save name", set.name, close) { name -> close(); vm.editSet { copy(name = name) } }
        Panel.Delete -> DeleteDialog(set.name, close, "set list", "The songs in it are kept.") { close(); vm.deleteSet() }
        null -> Unit
    }
}

/** The running order. Rows are moved by their handles, which also offer "Move up" and "Move down" to screen readers. */
@Composable
private fun SetSongs(songs: List<Song>, modifier: Modifier, onPick: (String) -> Unit, onMove: (String, String) -> Unit) {
    val height = with(LocalDensity.current) { 64.dp.toPx() }
    var from by remember { mutableIntStateOf(-1) }
    var by by remember { mutableFloatStateOf(0f) }
    fun to() = (from + (by / height).roundToInt()).coerceIn(songs.indices)

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        songs.forEachIndexed { i, song ->
            key(song.id) {
                val held = i == from
                Column(
                    Modifier.zIndex(if (held) 1f else 0f).graphicsLayer {
                        translationY = when {
                            from < 0 -> 0f
                            held -> by
                            i > from && i <= to() -> -height
                            i < from && i >= to() -> height
                            else -> 0f
                        }
                    }.background(if (held) Ink.surface else Ink.ground),
                ) {
                    Row(Modifier.height(63.dp).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).height(63.dp).clickable(role = Role.Button) { onPick(song.id) }
                                .clearAndSetSemantics {
                                    contentDescription = if (song.key.isBlank()) song.name else "${song.name}, key ${song.key}"
                                    onClick { onPick(song.id); true }
                                }.padding(start = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${i + 1}", Modifier.width(36.dp), style = style(20.sp, color = Ink.quiet))
                            Text(song.name, Modifier.weight(1f), style = style(20.sp, 500), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.key, Modifier.padding(start = 12.dp), style = style(20.sp, 600, Ink.quiet))
                        }
                        Box(
                            Modifier.size(48.dp).pointerInput(songs, i) {
                                detectDragGestures(
                                    onDragStart = { from = i; by = 0f },
                                    onDragEnd = { val target = to(); from = -1; if (target != i) onMove(song.id, songs[target].id) },
                                    onDragCancel = { from = -1 },
                                ) { change, moved -> change.consume(); by += moved.y }
                            }.semantics {
                                contentDescription = "Move ${song.name}"
                                customActions = listOf(-1 to "Move up", 1 to "Move down").mapNotNull { (step, label) ->
                                    songs.getOrNull(i + step)?.let { other -> CustomAccessibilityAction(label) { onMove(song.id, other.id); true } }
                                }
                            },
                            Alignment.Center,
                        ) { Icon(Icons.Rounded.DragHandle, null, tint = Ink.quiet) }
                    }
                    HorizontalDivider(Modifier.padding(start = 20.dp, end = 8.dp), color = Ink.raised)
                }
            }
        }
    }
}

@Composable
private fun AddSongs(vm: ChorderViewModel, onClose: () -> Unit) = Sheet(onClose) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = vm.allSongs
    val chosen = vm.set?.songs.orEmpty().map { it.id }.toSet()
    Title("Add songs", 24.sp, Modifier.padding(bottom = 8.dp))
    if (all.isEmpty()) Text("You haven’t written any songs yet.", style = style(18.sp, color = Ink.lyric))
    if (all.size > 8) LabeledField("Search", query, { query = it }, "Song name", Modifier.padding(bottom = 8.dp))
    all.filter { it.name.contains(query.trim(), ignoreCase = true) }.sortedBy { it.name.lowercase() }.forEach { song ->
        val on = song.id in chosen
        Row(
            Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { vm.editSet { toggle(song.id) } }.heightIn(min = 56.dp).padding(vertical = 6.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            val box = RoundedCornerShape(8.dp)
            Box(Modifier.size(28.dp).clip(box).background(if (on) Ink.brass else Color.Transparent).border(2.dp, if (on) Ink.brass else Ink.barLine, box), Alignment.Center) {
                if (on) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = Ink.ground)
            }
            Text(song.name, Modifier.weight(1f), style = style(19.sp))
            Text(song.key, style = style(18.sp, 600, Ink.quiet))
        }
    }
    Spacer(Modifier.height(12.dp))
    PrimaryButton("Done, ${countSongs(vm.setSongs.size).lowercase()}", onClose, Modifier.fillMaxWidth())
}

@Composable
fun NameSheet(title: String, action: String, start: String, onClose: () -> Unit, onDone: (String) -> Unit) = Sheet(onClose, 18.dp) {
    var name by rememberSaveable { mutableStateOf(start) }
    Title(title, 24.sp)
    LabeledField("Name", name, { name = it }, "Friday gig", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    PrimaryButton(action, { onDone(name.trim()) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
}

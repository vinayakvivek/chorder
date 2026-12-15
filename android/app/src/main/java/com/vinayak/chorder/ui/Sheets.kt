package com.vinayak.chorder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.NOTES
import com.vinayak.chorder.model.parseChord

/** Starts at C, the order people say the notes in. */
val ROOTS = NOTES.drop(3) + NOTES.take(3)

@Composable
private fun KeyPicker(key: String, onChange: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val current = parseChord(key)
    val minor = current?.quality == "m"
    Text("Key", style = style(16.sp, color = Ink.lyric))
    KeyGrid(ROOTS, 6) { root, cell ->
        val on = current?.root == root
        PadKey(root, { onChange(if (on) "" else root + if (minor) "m" else "") }, cell, selected = on)
    }
    if (current != null) KeyGrid(listOf("Major" to false, "Minor" to true), 2) { (name, isMinor), cell ->
        PadKey(name, { onChange(current.root + if (isMinor) "m" else "") }, cell, selected = minor == isMinor, size = 17.sp)
    }
}

@Composable
private fun TempoField(value: String, onChange: (String) -> Unit) = LabeledField(
    "Tempo (optional)", value, { text -> onChange(text.filter { it.isDigit() }.take(3)) }, "Beats per minute",
    keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
)

private fun String.tempo() = toIntOrNull()?.takeIf { it > 0 }

@Composable
fun NewSongSheet(onClose: () -> Unit, onCreate: (String, String, Int?) -> Unit) = Sheet(onClose, 18.dp) {
    var name by rememberSaveable { mutableStateOf("") }
    var key by rememberSaveable { mutableStateOf("") }
    var tempo by rememberSaveable { mutableStateOf("") }
    Title("New song", 24.sp)
    LabeledField("Name", name, { name = it }, "Song name", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
    KeyPicker(key) { key = it }
    TempoField(tempo) { tempo = it }
    PrimaryButton("Create song", { onCreate(name, key, tempo.tempo()) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
}

@Composable
fun KeyTempoSheet(startKey: String, startTempo: Int?, onClose: () -> Unit, onDone: (String, Int?) -> Unit) = Sheet(onClose, 18.dp) {
    var key by rememberSaveable { mutableStateOf(startKey) }
    var tempo by rememberSaveable { mutableStateOf(startTempo?.toString().orEmpty()) }
    Title("Key and tempo", 24.sp)
    KeyPicker(key) { key = it }
    Text("This sets which chords the pad offers. The chords you’ve written stay the same.", style = style(16.sp, color = Ink.quiet))
    TempoField(tempo) { tempo = it }
    PrimaryButton("Done", { onDone(key, tempo.tempo()) }, Modifier.fillMaxWidth())
}

@Composable
fun LineSheet(
    number: Int, line: Line, onClose: () -> Unit, onSection: (String) -> Unit, onRepeat: (Int) -> Unit,
    onDuplicate: () -> Unit, onInsert: () -> Unit, onDelete: () -> Unit,
) = Sheet(onClose, 4.dp) {
    Title("Line $number", 22.sp, Modifier.padding(bottom = 8.dp))
    LabeledField("Section name", line.section, onSection, "Verse, Chorus, Bridge", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Play this line", Modifier.weight(1f), style = style(19.sp, 600))
        RoundIcon(Icons.Rounded.Remove, "Fewer times", { onRepeat(line.repeat - 1) }, fill = Ink.raised)
        Text(if (line.repeat == 1) "once" else "${line.repeat} times", Modifier.width(80.dp), style = style(18.sp, 600).copy(textAlign = TextAlign.Center))
        RoundIcon(Icons.Rounded.Add, "More times", { onRepeat(line.repeat + 1) }, fill = Ink.raised)
    }
    MenuItem("Duplicate line", onDuplicate)
    MenuItem("Insert line above", onInsert)
    MenuItem("Delete line", onDelete, color = Ink.danger)
}

@Composable
fun SongSheet(
    name: String, shownKey: String?, onClose: () -> Unit, onPdf: () -> Unit, onText: () -> Unit,
    onSaveKey: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit,
) = Sheet(onClose) {
    Title(name, 22.sp, Modifier.padding(bottom = 8.dp), lines = 2)
    MenuItem("Share as PDF", onPdf, "In the key on screen, ready to print")
    MenuItem("Share as text", onText, "For WhatsApp or notes")
    if (shownKey != null) MenuItem(if (shownKey.isBlank()) "Save with these chords" else "Save in key of $shownKey", onSaveKey, "Replaces the chords in the saved song")
    MenuItem("Duplicate song", onDuplicate)
    MenuItem("Delete song", onDelete, color = Ink.danger)
}

@Composable
fun DeleteDialog(name: String, onClose: () -> Unit, kind: String = "song", note: String = "This can’t be undone.", onDelete: () -> Unit) = AlertDialog(
    onDismissRequest = onClose, containerColor = Ink.surface,
    title = { Title("Delete “$name”?", 22.sp) },
    text = { Text(note, style = style(17.sp, color = Ink.lyric)) },
    confirmButton = { TextButton(onDelete) { Text("Delete $kind", style = style(17.sp, 700, Ink.danger)) } },
    dismissButton = { TextButton(onClose) { Text("Keep it", style = style(17.sp, 600)) } },
)

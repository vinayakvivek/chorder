package com.vinayak.chorder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vinayak.chorder.ChorderViewModel
import com.vinayak.chorder.model.songsFrom

@Composable
fun SongsScreen(vm: ChorderViewModel) {
    var creating by rememberSaveable { mutableStateOf(false) }
    val sets = vm.showingSets
    val create = if (sets) "New set list" else "New song"
    val shown: List<Any>? = if (sets) vm.visibleSets else vm.visibleSongs
    val failed = if (sets) vm.setsFailed || vm.loadFailed else vm.loadFailed
    val none = shown != null && shown.isEmpty() && (sets || vm.query.isBlank())

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) {
                Tab("Songs", !sets) { vm.showingSets = false }
                Tab("Set lists", sets) { vm.showingSets = true }
                Spacer(Modifier.weight(1f))
                AccountButton(vm)
            }
            vm.update?.let { UpdateBar(it.version, vm.downloading, vm::installUpdate, vm::laterUpdate) }
            if (!none && !sets) SearchField(vm.query) { vm.query = it }
            when {
                failed -> Notice("Couldn’t load your songs", "Check your connection, then try again.") { PrimaryButton("Try again", vm::reload) }
                shown == null -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Ink.brass)
                    Text("Loading songs. The first time needs internet.", style = style(17.sp, color = Ink.quiet))
                }
                none && sets -> Notice("Plan your first set", "Pick songs, put them in order, then play through them on stage.") { PrimaryButton(create, { creating = true }, icon = Icons.Rounded.Add) }
                none -> Notice("Write your first song", "Give it a name and a key, then tap in the chords.") { PrimaryButton(create, { creating = true }, icon = Icons.Rounded.Add) }
                shown.isEmpty() -> Text("No songs match “${vm.query.trim()}”.", Modifier.padding(20.dp), style = style(18.sp, color = Ink.lyric))
                sets -> Rows(vm.visibleSets.orEmpty(), { it.id }, { it.name }, { countSongs(it.songsFrom(vm.allSongs).size) }) { vm.openSet(it.id) }
                else -> Rows(vm.visibleSongs.orEmpty(), { it.id }, { it.name }, { it.key }) { vm.openSong(it.id) }
            }
        }
        if (shown != null && !none && !failed) {
            PrimaryButton(create, { creating = true }, Modifier.align(Alignment.BottomEnd).padding(20.dp), Icons.Rounded.Add)
        }
    }
    if (creating && sets) NameSheet("New set list", "Create set list", "", { creating = false }) { creating = false; vm.createSet(it) }
    else if (creating) NewSongSheet({ creating = false }) { name, key, tempo -> creating = false; vm.createSong(name, key, tempo) }
}

@Composable
private fun UpdateBar(version: String, downloading: Float?, onUpdate: () -> Unit, onLater: () -> Unit) = Row(
    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ink.surface)
        .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    Text(
        if (downloading == null) "Version $version is ready" else "Downloading… ${(downloading * 100).toInt()}%",
        Modifier.weight(1f), style = style(18.sp, 600), maxLines = 2,
    )
    if (downloading == null) {
        PrimaryButton("Update", onUpdate, height = 44.dp)
        RoundIcon(Icons.Rounded.Close, "Not now", onLater, tint = Ink.quiet)
    }
}

fun countSongs(count: Int) = when (count) { 0 -> "No songs"; 1 -> "1 song"; else -> "$count songs" }

@Composable
private fun Tab(text: String, on: Boolean, onClick: () -> Unit) = Text(
    text,
    Modifier.selectable(on, role = Role.Tab, onClick = onClick)
        .drawBehind { if (on) drawRect(Ink.brass, androidx.compose.ui.geometry.Offset(0f, size.height - 3.dp.toPx()), size.copy(height = 3.dp.toPx())) }
        .padding(vertical = 5.dp),
    style = style(28.sp, 700, if (on) Ink.text else Ink.quiet), maxLines = 1,
)

@Composable
private fun <T> Rows(items: List<T>, id: (T) -> String, name: (T) -> String, detail: (T) -> String, onOpen: (T) -> Unit) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 104.dp)) {
        items(items, key = { id(it) }) { item ->
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(item) }.heightIn(min = 64.dp).padding(vertical = 10.dp),
                Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
            ) {
                Text(name(item), Modifier.weight(1f), style = style(20.sp, 500), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(detail(item), style = style(18.sp, 600, Ink.quiet))
            }
            HorizontalDivider(color = Ink.raised)
        }
    }

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) = Row(
    Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Ink.surface).padding(start = 14.dp),
    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
) {
    Icon(Icons.Rounded.Search, null, Modifier.size(22.dp), tint = Ink.quiet)
    BareTextField(query, onChange, "Search songs", Modifier.weight(1f), "Search songs")
    if (query.isNotEmpty()) RoundIcon(Icons.Rounded.Close, "Clear search", { onChange("") }, tint = Ink.quiet) else Spacer(Modifier.size(4.dp))
}

@Composable
private fun AccountButton(vm: ChorderViewModel) = Box {
    var open by remember { mutableStateOf(false) }
    val user = vm.user
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { open = true }.semantics { contentDescription = "Account" }, Alignment.Center) {
        Box(Modifier.size(34.dp).background(Ink.raised, CircleShape), Alignment.Center) {
            Text((user?.name?.ifBlank { user.email } ?: "").take(1).uppercase(), style = style(16.sp, 600))
        }
    }
    DropdownMenu(open, { open = false }, containerColor = Ink.surface) {
        Text(user?.email.orEmpty(), Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = style(16.sp, color = Ink.quiet))
        DropdownMenuItem({ Text("Sign out", style = style(18.sp, 600)) }, { open = false; vm.signOut() })
    }
}

@Composable
fun Notice(title: String, text: String, action: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, bottom = 80.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Title(title, 26.sp)
        Text(text, Modifier.padding(bottom = 12.dp), style = style(19.sp, color = Ink.lyric).copy(lineHeight = 27.sp))
        action()
    }

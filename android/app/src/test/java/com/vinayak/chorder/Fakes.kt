package com.vinayak.chorder

import android.content.Context
import com.vinayak.chorder.data.Accounts
import com.vinayak.chorder.data.Release
import com.vinayak.chorder.data.Updates
import com.vinayak.chorder.data.SongList
import com.vinayak.chorder.data.SongRepository
import com.vinayak.chorder.data.User
import com.vinayak.chorder.model.Bar
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.SetList
import com.vinayak.chorder.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSongs(vararg initial: Song) : SongRepository {
    val state = MutableStateFlow(SongList(initial.toList()))
    val saves = mutableListOf<Song>()
    var refuse = false
    val sets = MutableStateFlow(emptyList<SetList>())
    fun stored(id: String) = state.value.songs.single { it.id == id }

    override fun songs(): Flow<SongList> = state
    override fun save(song: Song, onError: () -> Unit) {
        if (refuse) return onError()
        saves += song
        state.value = SongList(state.value.songs.filter { it.id != song.id } + song)
    }
    override fun delete(id: String, onError: () -> Unit) {
        state.value = SongList(state.value.songs.filter { it.id != id })
    }

    override fun sets(): Flow<List<SetList>> = sets
    override fun save(set: SetList, onError: () -> Unit) { sets.value = sets.value.filter { it.id != set.id } + set }
    override fun deleteSet(id: String, onError: () -> Unit) { sets.value = sets.value.filter { it.id != id } }
}

class FakeAccounts(signedIn: Boolean = true) : Accounts {
    override val user = MutableStateFlow(if (signedIn) User("u1", "Asha", "asha@example.com") else null)
    override suspend fun signIn(context: Context): String? { user.value = User("u1", "Asha", "asha@example.com"); return null }
    override suspend fun signOut() { user.value = null }
}

private fun line(bars: String, lyrics: String, section: String = "", repeat: Int = 1) =
    Line(bars = bars.split("|").map { Bar(it.trim().split(" ")) }, lyrics = lyrics, section = section, repeat = repeat, showLyrics = true)

val AMAZING_GRACE = Song(
    "grace", "Amazing Grace",
    listOf(
        line("G|G7|C|G", "Amazing grace, how sweet the sound", "Verse 1"),
        line("G|Em|D|D7", "That saved a wretch like me"),
        line("G|G7|C|G", "I once was lost, but now am found"),
        line("Em|D/F#|G C|G", "Was blind, but now I see"),
        line("G|G7|C|G", "’Twas grace that taught my heart to fear", "Verse 2"),
        line("G|Em|D|D7", "And grace my fears relieved"),
        line("G|G7 F#dim|C Am D D7|G", "How precious did that grace appear"),
        line("C|D7|G|G", "", "Ending", 2),
    ),
    key = "G", tempo = 80, updatedAt = 300,
)
val RISING_SUN = Song("sun", "House of the Rising Sun", listOf(line("Am|C|D|F", "There is a house in New Orleans")), "Am", null, 200)
val GREENSLEEVES = Song("green", "Greensleeves", listOf(line("Em|G|D|Bm", "Alas, my love, you do me wrong")), "Em", null, 100)

class FakeUpdates(var waiting: Release? = null, var fail: Boolean = false) : Updates {
    val installed = mutableListOf<Release>()
    override suspend fun check(): Release? { if (fail) throw java.io.IOException("offline"); return waiting }
    override suspend fun install(release: Release, progress: (Float) -> Unit) { if (fail) throw java.io.IOException("offline"); progress(0.5f); installed += release }
}

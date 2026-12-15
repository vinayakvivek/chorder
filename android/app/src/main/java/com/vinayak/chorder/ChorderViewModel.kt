package com.vinayak.chorder

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vinayak.chorder.data.Accounts
import com.vinayak.chorder.data.SongList
import com.vinayak.chorder.data.SongRepository
import com.vinayak.chorder.data.User
import com.vinayak.chorder.model.EditorState
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.newSong
import com.vinayak.chorder.model.transposed
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

enum class Screen { Songs, Reading, Editing }

class ChorderViewModel(
    private val accounts: Accounts,
    private val songsOf: (User) -> SongRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    var user by mutableStateOf<User?>(null); private set
    var screen by mutableStateOf(Screen.Songs); private set
    var query by mutableStateOf("")
    var message by mutableStateOf<String?>(null)
    var signingIn by mutableStateOf(false); private set
    var loadFailed by mutableStateOf(false); private set

    private var list by mutableStateOf<SongList?>(null)
    private var opened by mutableStateOf<Song?>(null)
    var keyShift by mutableIntStateOf(0); private set
    var editor by mutableStateOf<EditorState?>(null); private set

    /** What the editor looked like when it was last written to storage. */
    private var savedDraft by mutableStateOf<Song?>(null)

    private var repository: SongRepository? = null
    private var listening: Job? = null
    private var autosave: Job? = null

    /** Null while loading, and while an empty phone copy hasn't been confirmed by the server. */
    val visibleSongs: List<Song>?
        get() {
            val current = list ?: return null
            if (current.songs.isEmpty() && current.fromPhone) return null
            return current.songs.filter { it.name.contains(query.trim(), ignoreCase = true) }.sortedByDescending { it.updatedAt }
        }

    val savedSong: Song? get() = opened
    val shownSong: Song? get() = opened?.transposed(keyShift)
    val editsSaved: Boolean get() = editor?.song == savedDraft
    val waitingToSync: Boolean get() = list?.waitingToSync == true

    init {
        viewModelScope.launch {
            accounts.user.collect { next ->
                if (next?.id == user?.id && next != null) return@collect
                clear()
                user = next
                repository = next?.let(songsOf)
                reload()
            }
        }
    }

    private fun clear() {
        listening?.cancel(); autosave?.cancel()
        list = null; opened = null; editor = null; savedDraft = null
        keyShift = 0; query = ""; loadFailed = false; screen = Screen.Songs
    }

    fun reload() {
        listening?.cancel()
        loadFailed = false
        val source = repository ?: return
        listening = viewModelScope.launch {
            source.songs().catch { loadFailed = true }.collect { latest ->
                list = latest
                if (screen == Screen.Reading) latest.songs.find { it.id == opened?.id }?.let { opened = it }
            }
        }
    }

    // ---- account ---------------------------------------------------------------------------------

    fun signIn(context: Context) {
        if (signingIn) return
        signingIn = true
        viewModelScope.launch {
            try { accounts.signIn(context)?.let { message = it } } finally { signingIn = false }
        }
    }

    fun signOut() {
        saveNow()
        viewModelScope.launch { accounts.signOut() }
    }

    // ---- reading ---------------------------------------------------------------------------------

    fun openSong(id: String) {
        opened = list?.songs?.find { it.id == id } ?: return
        keyShift = 0
        screen = Screen.Reading
    }

    fun shiftKey(steps: Int) { keyShift = (keyShift + steps) % 12 }
    fun resetKey() { keyShift = 0 }

    fun saveInShownKey() {
        val song = shownSong ?: return
        opened = store(song)
        keyShift = 0
    }

    fun duplicateSong() {
        val song = opened ?: return
        val names = list?.songs.orEmpty().map { it.name }
        val base = song.name.replace(Regex(" \\(\\d+\\)$"), "")
        val name = generateSequence(2) { it + 1 }.map { "$base ($it)" }.first { it !in names }
        opened = store(song.copy(id = UUID.randomUUID().toString(), name = name))
        keyShift = 0
    }

    fun deleteSong() {
        val song = opened ?: return
        repository?.delete(song.id) { message = "Couldn’t delete “${song.name}”." }
        screen = Screen.Songs
        opened = null
    }

    // ---- editing ---------------------------------------------------------------------------------

    fun createSong(name: String, key: String, tempo: Int?) {
        opened = store(newSong(name, key, tempo))
        keyShift = 0
        startEditing()
    }

    fun startEditing() {
        val state = EditorState.open(opened ?: return)
        editor = state
        savedDraft = state.song
        screen = Screen.Editing
    }

    fun edit(change: EditorState.() -> EditorState) {
        editor = editor?.change() ?: return
        autosave?.cancel()
        autosave = viewModelScope.launch { delay(AUTOSAVE_MS); saveNow() }
    }

    fun saveNow() {
        autosave?.cancel()
        val draft = editor?.song ?: return
        if (draft == savedDraft) return
        opened = store(draft.copy(name = draft.name.trim().ifEmpty { opened?.name.orEmpty() }))
        savedDraft = draft
    }

    /** False when there is nowhere to go back to, so the system can close the app. */
    fun back(): Boolean {
        when (screen) {
            Screen.Editing -> { saveNow(); editor = null; keyShift = 0; screen = Screen.Reading }
            Screen.Reading -> { screen = Screen.Songs; opened = null }
            Screen.Songs -> return false
        }
        return true
    }

    private fun store(song: Song): Song {
        val stamped = song.copy(updatedAt = now())
        repository?.save(stamped) { message = "Couldn’t save “${song.name}”. Your account may not allow changes." }
        return stamped
    }

    private companion object { const val AUTOSAVE_MS = 800L }
}

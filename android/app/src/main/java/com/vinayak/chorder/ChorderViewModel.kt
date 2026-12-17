package com.vinayak.chorder

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vinayak.chorder.data.Accounts
import com.vinayak.chorder.data.NoUpdates
import com.vinayak.chorder.data.Release
import com.vinayak.chorder.data.SongList
import com.vinayak.chorder.data.SongRepository
import com.vinayak.chorder.data.Updates
import com.vinayak.chorder.data.User
import com.vinayak.chorder.model.EditorState
import com.vinayak.chorder.model.SetList
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.newSet
import com.vinayak.chorder.model.newSong
import com.vinayak.chorder.model.songsFrom
import com.vinayak.chorder.model.transposed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

enum class Screen { Songs, Reading, Editing, SetList, Stage }

/** Songs shown as pages: a single one, or a set being performed. Keeps its own copy, so nothing shifts mid-song. */
data class Stage(val songs: List<Song>, val index: Int = 0, val page: Int = 0, val pages: Int = 1, val fromSet: Boolean = false) {
    val song: Song? get() = songs.getOrNull(index)
    val next: Song? get() = songs.getOrNull(index + 1)
    val canGoBack: Boolean get() = page > 0 || index > 0
    val canGoOn: Boolean get() = page < pages - 1 || next != null

    fun turned(by: Int): Stage = when {
        page + by in 0 until pages -> copy(page = page + by)
        else -> skipped(by, if (by > 0) 0 else Int.MAX_VALUE) ?: this
    }

    fun skipped(by: Int, page: Int = 0): Stage? = if (index + by in songs.indices) copy(index = index + by, page = page, pages = 1) else null
}

class ChorderViewModel(
    private val accounts: Accounts,
    private val songsOf: (User) -> SongRepository,
    private val updates: Updates = NoUpdates,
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

    private var sets by mutableStateOf<List<SetList>?>(null)
    var setsFailed by mutableStateOf(false); private set
    /** Which half of the first screen is showing. */
    var showingSets by mutableStateOf(false)
    var set by mutableStateOf<SetList?>(null); private set
    var stage by mutableStateOf<Stage?>(null); private set

    /** A newer version of the app, offered on the song list until installed or put off. */
    var update by mutableStateOf<Release?>(null); private set
    /** How much of it has downloaded, from 0 to 1, while it downloads. */
    var downloading by mutableStateOf<Float?>(null); private set

    val visibleSets: List<SetList>? get() = sets?.sortedByDescending { it.updatedAt }
    val allSongs: List<Song> get() = list?.songs.orEmpty()
    val setSongs: List<Song> get() = set?.songsFrom(allSongs).orEmpty()

    private var repository: SongRepository? = null
    private var listeningToSets: Job? = null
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
        // Offline or GitHub unreachable: say nothing, and look again next time the app starts.
        viewModelScope.launch { update = runCatching { updates.check() }.getOrNull() }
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
        listening?.cancel(); listeningToSets?.cancel(); autosave?.cancel()
        sets = null; set = null; stage = null; showingSets = false; setsFailed = false
        list = null; opened = null; editor = null; savedDraft = null
        keyShift = 0; query = ""; loadFailed = false; screen = Screen.Songs
    }

    fun reload() {
        listening?.cancel(); listeningToSets?.cancel()
        loadFailed = false; setsFailed = false
        val source = repository ?: return
        listening = viewModelScope.launch {
            source.songs().catch { loadFailed = true }.collect { latest ->
                list = latest
                if (screen == Screen.Reading) latest.songs.find { it.id == opened?.id }?.let { opened = it }
            }
        }
        listeningToSets = viewModelScope.launch {
            source.sets().catch { setsFailed = true }.collect { latest ->
                sets = latest
                latest.find { it.id == set?.id }?.let { set = it }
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

    fun viewPages() {
        stage = Stage(listOf(shownSong ?: return))
        screen = Screen.Stage
    }

    // ---- updates ---------------------------------------------------------------------------------

    fun installUpdate() {
        val release = update ?: return
        if (downloading != null) return
        downloading = 0f
        viewModelScope.launch {
            try { updates.install(release) { downloading = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = "Couldn’t download the update. Check your connection, then try again." }
            finally { downloading = null }
        }
    }

    fun laterUpdate() { update = null }

    // ---- set lists -------------------------------------------------------------------------------

    fun createSet(name: String) { store(newSet(name)); screen = Screen.SetList }

    fun openSet(id: String) { set = sets?.find { it.id == id } ?: return; screen = Screen.SetList }

    fun editSet(change: SetList.() -> SetList) { store(set?.change() ?: return) }

    fun duplicateSet() { set?.let { store(it.copy(id = UUID.randomUUID().toString(), name = "${it.name} copy")) } }

    fun deleteSet() {
        val gone = set ?: return
        repository?.deleteSet(gone.id) { message = "Couldn’t delete “${gone.name}”." }
        set = null; showingSets = true; screen = Screen.Songs
    }

    private fun store(changed: SetList) {
        val stamped = changed.copy(updatedAt = now())
        set = stamped
        repository?.save(stamped) { message = "Couldn’t save “${changed.name}”. Your account may not allow changes." }
    }

    fun perform(from: Int) {
        stage = Stage(setSongs.ifEmpty { return }, from, fromSet = true)
        screen = Screen.Stage
    }

    fun turn(by: Int) { stage = stage?.turned(by) }

    /** Goes to the start of another song; false when there is none. */
    fun skipSong(by: Int): Boolean { stage = stage?.skipped(by) ?: return false; return true }

    fun showPage(page: Int) { stage = stage?.let { it.copy(page = page.coerceIn(0, it.pages - 1)) } }

    /** How many pages the song on stage takes depends on the screen, so the screen reports it. */
    fun pagesCounted(pages: Int) {
        val now = stage ?: return
        val counted = now.copy(pages = pages, page = now.page.coerceAtMost(pages - 1))
        if (counted != now) stage = counted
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
            Screen.Stage -> { screen = if (stage?.fromSet == true) Screen.SetList else Screen.Reading; stage = null }
            Screen.SetList -> { screen = Screen.Songs; set = null; showingSets = true }
            Screen.Songs -> if (showingSets) showingSets = false else return false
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

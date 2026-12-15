package com.vinayak.chorder.data

import android.content.Context
import com.vinayak.chorder.model.SetList
import com.vinayak.chorder.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class SongList(
    val songs: List<Song>,
    /** Some changes are only on this phone so far. */
    val waitingToSync: Boolean = false,
    /** Read from the phone's copy; the server hasn't answered yet. */
    val fromPhone: Boolean = false,
)

interface SongRepository {
    /** Emits again on every change, local or remote. Throws if the songs can't be read. */
    fun songs(): Flow<SongList>

    /** Returns at once and works offline. [onError] is called only if the server refuses the change. */
    fun save(song: Song, onError: () -> Unit)
    fun delete(id: String, onError: () -> Unit)

    fun sets(): Flow<List<SetList>>
    fun save(set: SetList, onError: () -> Unit)
    fun deleteSet(id: String, onError: () -> Unit)
}

data class User(val id: String, val name: String, val email: String)

interface Accounts {
    val user: StateFlow<User?>

    /** Null when signed in or when the person backed out, otherwise what went wrong. */
    suspend fun signIn(context: Context): String?
    suspend fun signOut()
}

package com.vinayak.chorder.model

import java.util.UUID

/** A song's place in a set. [key] is the note to play it in, or blank for however the song is saved. */
data class SetSong(val id: String, val key: String = "")

data class SetList(val id: String, val name: String, val songs: List<SetSong> = emptyList(), val updatedAt: Long = 0)

fun newSet(name: String) = SetList(UUID.randomUUID().toString(), name.trim())

/** Stored in Firestore under users/{uid}/setlists. The website uses the same layout. */
fun SetList.toMap(): Map<String, Any?> = mapOf("name" to name, "songs" to songs.map { mapOf("id" to it.id, "key" to it.key) }, "serverTimestamp" to updatedAt)

fun setFromMap(id: String, data: Map<String, Any?>) = SetList(
    id = id,
    name = data["name"] as? String ?: "",
    songs = (data["songs"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().mapNotNull { s -> (s["id"] as? String)?.let { SetSong(it, s["key"] as? String ?: "") } },
    updatedAt = (data["serverTimestamp"] as? Number)?.toLong() ?: 0,
)

/** The songs in playing order, in the keys chosen for this set. Songs deleted since are left out. */
fun SetList.songsFrom(all: List<Song>): List<Song> = songs.mapNotNull { (id, key) -> all.find { it.id == id }?.let { it.transposed(keySteps(it.key, key)) } }

fun SetList.toggle(id: String) = copy(songs = if (songs.any { it.id == id }) songs.filter { it.id != id } else songs + SetSong(id))

fun SetList.withKey(song: Song, root: String) = copy(songs = songs.map { if (it.id == song.id) SetSong(it.id, if (parseChord(song.key)?.root == root) "" else root) else it })

/** Puts one song where another one is now. */
fun SetList.move(id: String, target: String): SetList {
    val moving = songs.find { it.id == id } ?: return this
    val to = songs.indexOfFirst { it.id == target }.takeIf { it >= 0 } ?: return this
    return copy(songs = (songs - moving).toMutableList().apply { add(to, moving) })
}

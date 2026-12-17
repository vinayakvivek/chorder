package com.vinayak.chorder.model

import java.util.UUID

/** One measure. [slots] keeps the website's beats exactly, blanks included, so untouched bars save unchanged. */
data class Bar(val slots: List<String> = emptyList()) {
    val chords: List<String> get() = slots.flatMap(::splitLabel)
}

/** [id] only tells lines apart on screen; it is never saved. */
data class Line(
    val id: String = UUID.randomUUID().toString(),
    val bars: List<Bar> = emptyList(),
    val lyrics: String = "",
    /** Kept for songs written by the 2020 website; lyrics always show. */
    val showLyrics: Boolean = false,
    val repeat: Int = 1,
    /** "Verse", "Chorus"... */
    val section: String = "",
)

data class Song(
    val id: String,
    val name: String,
    val lines: List<Line> = emptyList(),
    val key: String = "",
    val tempo: Int? = null,
    val updatedAt: Long = 0,
)

fun newSong(name: String, key: String = "", tempo: Int? = null) =
    Song(UUID.randomUUID().toString(), name.trim(), listOf(Line(bars = listOf(Bar()))), key, tempo)

fun Song.toMap(): Map<String, Any?> = mapOf(
    "name" to name,
    "lines" to lines.map { line ->
        mapOf(
            "bars" to line.bars.map { bar -> mapOf("chords" to bar.slots.ifEmpty { listOf("") }.map { mapOf("label" to it) }) },
            "repeatCount" to line.repeat,
            "lyrics" to line.lyrics,
            "showLyrics" to line.showLyrics,
            "section" to line.section,
        )
    },
    "scale" to mapOf("label" to key),
    "tempo" to tempo,
    "serverTimestamp" to updatedAt,
)

private fun Any?.items(): List<Map<*, *>> = (this as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
private fun Any?.positiveInt(): Int? = (this as? Number)?.toInt()?.takeIf { it > 0 }

fun songFromMap(id: String, data: Map<String, Any?>) = Song(
    id = id,
    name = data["name"] as? String ?: "",
    lines = data["lines"].items().mapIndexed { i, line ->
        Line(
            id = "saved-$i",
            bars = line["bars"].items().map { bar -> Bar(bar["chords"].items().map { it["label"] as? String ?: "" }) },
            lyrics = line["lyrics"] as? String ?: "",
            showLyrics = line["showLyrics"] as? Boolean ?: false,
            repeat = line["repeatCount"].positiveInt() ?: 1,
            section = line["section"] as? String ?: "",
        )
    },
    key = (data["scale"] as? Map<*, *>)?.get("label") as? String ?: "",
    tempo = data["tempo"].positiveInt(),
    updatedAt = (data["serverTimestamp"] as? Number)?.toLong() ?: 0,
)

fun Song.transposed(steps: Int): Song = if (steps.mod(NOTES.size) == 0) this else copy(
    key = transposeLabel(key, steps),
    lines = lines.map { l -> l.copy(bars = l.bars.map { b -> Bar(b.slots.map { transposeLabel(it, steps) }) }) },
)

fun Song.details(): String = listOfNotNull(
    key.takeIf { it.isNotBlank() }?.let { "Key $it" },
    tempo?.let { if (key.isBlank()) "Tempo $it" else "tempo $it" },
).joinToString(", ")

fun songAsText(song: Song): String = buildString {
    appendLine(song.name)
    song.details().takeIf { it.isNotEmpty() }?.let { appendLine(it) }
    song.lines.forEach { line ->
        appendLine()
        if (line.section.isNotBlank()) appendLine(line.section)
        if (line.bars.isNotEmpty()) {
            append(line.bars.joinToString(" | ", "| ", " |") { it.chords.joinToString(" ").ifEmpty { " " } })
            appendLine(if (line.repeat > 1) " x${line.repeat}" else "")
        }
        if (line.lyrics.isNotBlank()) appendLine(line.lyrics)
    }
}

/** Bars shown side by side: four, or fewer when the widest bar needs more room. */
fun barsPerRow(needed: List<Float>, available: Float): Int {
    val widest = needed.maxOrNull() ?: 0f
    return listOf(4, 2).firstOrNull { widest <= available / it } ?: 1
}

/** Shares out blocks, by height, over columns with this much room. A block is never split; one too tall gets a column to itself. */
fun paginate(heights: List<Int>, room: Int): List<List<Int>> {
    val columns = mutableListOf(mutableListOf<Int>())
    var used = 0
    heights.forEachIndexed { i, height ->
        if (used > 0 && used + height > room) { columns += mutableListOf<Int>(); used = 0 }
        columns.last() += i
        used += height
    }
    return columns
}

/** Space to leave beside every line for "×2" after the last bar, in chord heights. The same for a whole song, so its bars line up. */
fun repeatRoom(lines: List<Line>): Float {
    val most = lines.filter { it.bars.isNotEmpty() }.maxOfOrNull { it.repeat } ?: 1
    return if (most <= 1) 0f else if (most < 10) 1.25f else 1.65f
}

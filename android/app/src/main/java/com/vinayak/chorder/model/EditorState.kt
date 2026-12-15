package com.vinayak.chorder.model

/** The whole editor as a value: every key on the chord pad returns a new state. */
data class EditorState(
    val song: Song,
    val line: Int = 0,
    val bar: Int = 0,
    /** The selected bar was just written, so the next chord belongs in the following bar. */
    val fresh: Boolean = false,
    /** The next chord becomes the bass note of the one just added. */
    val bassNext: Boolean = false,
    /** The next chord joins the selected bar. */
    val sameBar: Boolean = false,
    private val past: List<Step> = emptyList(),
    private val typing: String? = null,
) {
    data class Step(val song: Song, val line: Int, val bar: Int)

    val canUndo: Boolean get() = past.isNotEmpty()

    private val bars get() = song.lines[line].bars
    private val chords get() = bars.getOrNull(bar)?.chords.orEmpty()

    /** [typingIn] groups consecutive keystrokes in one field into a single undo step. */
    private fun edit(song: Song, line: Int = this.line, bar: Int = this.bar, fresh: Boolean = this.fresh, typingIn: String? = null) = EditorState(
        song = song, line = line, bar = bar, fresh = fresh, typing = typingIn,
        past = if (typingIn != null && typingIn == typing) past else (past + Step(this.song, this.line, this.bar)).takeLast(MAX_UNDO),
    )

    private fun Song.withLine(index: Int, change: (Line) -> Line) = copy(lines = lines.mapIndexed { i, l -> if (i == index) change(l) else l })

    private fun Song.withBar(index: Int, chords: List<String>) = withLine(line) { l ->
        val bars = l.bars.toMutableList()
        while (bars.size <= index) bars += Bar()
        bars[index] = Bar(chords)
        l.copy(bars = bars)
    }

    fun select(line: Int, bar: Int) = copy(line = line, bar = bar, fresh = false, bassNext = false, sameBar = false, typing = null)

    fun chord(label: String): EditorState {
        if (bassNext) {
            val last = chords.lastOrNull()?.let(::parseChord)
            val bass = parseChord(label)?.root
            if (last != null && bass != null) return edit(song.withBar(bar, chords.dropLast(1) + last.copy(bass = bass).text), fresh = true)
        }
        if (sameBar && chords.isNotEmpty()) return edit(song.withBar(bar, chords + label), fresh = true)
        val target = if (fresh && chords.isNotEmpty()) bar + 1 else bar
        return edit(song.withBar(target, listOf(label)), bar = target, fresh = true)
    }

    fun modify(mod: String): EditorState {
        val last = chords.lastOrNull()?.let(::parseChord) ?: return this
        val quality = when (mod) {
            "m" -> when (last.quality) { "" -> "m"; "m" -> ""; "7" -> "m7"; "m7" -> "7"; else -> "m" }
            "7" -> when (last.quality) { "" -> "7"; "7" -> ""; "m" -> "m7"; "m7" -> "m"; else -> "7" }
            else -> if (last.quality == mod) "" else mod
        }
        return edit(song.withBar(bar, chords.dropLast(1) + last.copy(quality = quality).text), fresh = true)
    }

    fun toggleBass() = if (chords.lastOrNull()?.let(::parseChord) == null) this else copy(bassNext = !bassNext, sameBar = false)

    fun toggleSameBar() = if (chords.isEmpty()) this else copy(sameBar = !sameBar, bassNext = false)

    fun erase(): EditorState = when {
        chords.isNotEmpty() -> edit(song.withBar(bar, chords.dropLast(1)), fresh = true)
        bars.size > 1 -> edit(
            song.withLine(line) { l -> l.copy(bars = l.bars.filterIndexed { i, _ -> i != bar }) },
            bar = (bar - 1).coerceAtLeast(0), fresh = true,
        )
        song.lines.size > 1 -> {
            val above = (line - 1).coerceAtLeast(0)
            val rest = song.copy(lines = song.lines.filterIndexed { i, _ -> i != line })
            edit(rest, line = above, bar = rest.lines[above].bars.lastIndex.coerceAtLeast(0), fresh = true)
        }
        else -> this
    }

    private fun insert(index: Int, new: Line) =
        edit(song.copy(lines = song.lines.toMutableList().apply { add(index, new) }), line = index, bar = 0, fresh = false)

    fun newLine() = insert(line + 1, emptyLine())
    fun insertLineAbove(index: Int) = insert(index, emptyLine())
    fun duplicateLine(index: Int) = insert(index + 1, song.lines[index].copy(id = emptyLine().id))

    fun deleteLine(index: Int): EditorState {
        val rest = song.lines.filterIndexed { i, _ -> i != index }.ifEmpty { listOf(emptyLine()) }
        val target = (if (index < line) line - 1 else line).coerceIn(rest.indices)
        return edit(song.copy(lines = rest), line = target, bar = if (index == line) 0 else bar, fresh = false)
    }

    fun undo(): EditorState {
        val step = past.lastOrNull() ?: return this
        return EditorState(step.song, step.line, step.bar, past = past.dropLast(1))
    }

    fun setLyrics(index: Int, text: String) =
        edit(song.withLine(index) { it.copy(lyrics = text, showLyrics = text.isNotBlank()) }, typingIn = "lyrics-${song.lines[index].id}")

    fun setSection(index: Int, text: String) = edit(song.withLine(index) { it.copy(section = text) }, typingIn = "section-${song.lines[index].id}")
    fun setRepeat(index: Int, times: Int) = edit(song.withLine(index) { it.copy(repeat = times.coerceIn(1, 10)) })
    fun setName(name: String) = edit(song.copy(name = name), typingIn = "name")
    fun setKeyAndTempo(key: String, tempo: Int?) = if (key == song.key && tempo == song.tempo) this else edit(song.copy(key = key, tempo = tempo))

    companion object {
        private const val MAX_UNDO = 100
        private fun emptyLine() = Line(bars = listOf(Bar()))

        fun open(song: Song) = EditorState(if (song.lines.isEmpty()) song.copy(lines = listOf(emptyLine())) else song)
    }
}

package com.vinayak.chorder.model

/** The twelve notes, spelled the same way the website spells them. */
val NOTES = listOf("A", "B♭", "B", "C", "C#", "D", "E♭", "E", "F", "F#", "G", "G#")

private val LETTERS = mapOf('A' to 0, 'B' to 2, 'C' to 3, 'D' to 5, 'E' to 7, 'F' to 8, 'G' to 10)
private val NOTE = Regex("([A-Ga-g])([#♯♭b]?)")
private val CHORD = Regex("([A-Ga-g][#♯♭b]?)((?:maj|min|dim|aug|sus|add|alt|m|M|°|ø|[0-9+#♯♭b()\\-]|/[0-9])*)(?:/([A-Ga-g][#♯♭b]?))?")
private val SEPARATOR = Regex("[ ,]+")

data class Chord(val root: String, val quality: String, val bass: String? = null) {
    val text: String get() = root + quality + (bass?.let { "/$it" } ?: "")

    fun transposed(steps: Int) = copy(root = shiftNote(root, steps), bass = bass?.let { shiftNote(it, steps) })
}

private fun noteIndex(note: String): Int {
    val offset = when (note.getOrNull(1)) { null -> 0; '#', '♯' -> 1; else -> -1 }
    return LETTERS.getValue(note[0].uppercaseChar()) + offset
}

private fun shiftNote(note: String, steps: Int) = NOTES[(noteIndex(note) + steps).mod(NOTES.size)]

/** How far up to go from one key to reach another; 0 when either isn't a key. */
fun keySteps(from: String, to: String): Int {
    val a = parseChord(from) ?: return 0
    val b = parseChord(to) ?: return 0
    return (noteIndex(b.root) - noteIndex(a.root)).mod(NOTES.size)
}

private fun tidyNote(note: String) = NOTE.matchEntire(note)!!.let { m ->
    m.groupValues[1].uppercase() + when (m.groupValues[2]) { "" -> ""; "#", "♯" -> "#"; else -> "♭" }
}

/** Null for anything that isn't a chord: repeat marks, rests, words. */
fun parseChord(text: String): Chord? {
    val m = CHORD.matchEntire(text.trim()) ?: return null
    return Chord(tidyNote(m.groupValues[1]), m.groupValues[2], m.groupValues[3].ifEmpty { null }?.let(::tidyNote))
}

/** The website allows several chords in one label, separated by spaces or commas. */
fun splitLabel(label: String): List<String> = label.split(SEPARATOR).filter { it.isNotEmpty() }

fun transposeLabel(label: String, steps: Int): String {
    if (steps.mod(NOTES.size) == 0) return label
    return splitLabel(label).joinToString(" ") { parseChord(it)?.transposed(steps)?.text ?: it }
}

private fun isMinor(quality: String) = quality.startsWith("m") && !quality.startsWith("maj")

/** The seven chords that belong to a key such as "G" or "Am". */
fun chordsInKey(key: String): List<String> {
    val tonic = parseChord(key) ?: return emptyList()
    val shape = if (isMinor(tonic.quality)) {
        listOf(0 to "m", 2 to "dim", 3 to "", 5 to "m", 7 to "m", 8 to "", 10 to "")
    } else {
        listOf(0 to "", 2 to "m", 4 to "m", 5 to "", 7 to "", 9 to "m", 11 to "dim")
    }
    return shape.map { (steps, quality) -> shiftNote(tonic.root, steps) + quality }
}

package com.vinayak.chorder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.vinayak.chorder.model.Bar
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.barsPerRow

/** Bars holding several chords use smaller type. */
fun chordScale(count: Int) = when { count > 2 -> 0.7f; count == 2 -> 0.78f; else -> 1f }

/**
 * One line of the chart: bar lines with the chords centred between them. Editable when [onTap] is given.
 * A [repeat] follows the last bar, in the space [room] leaves (see repeatRoom).
 */
@Composable
fun BarRows(bars: List<Bar>, chordSize: TextUnit, height: Dp, modifier: Modifier = Modifier, selected: Int = -1, repeat: Int = 1, room: Float = 0f, ink: Color = Ink.text, rule: Color = Ink.barLine, onTap: ((Int) -> Unit)? = null) = BoxWithConstraints(modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val gutter = with(density) { chordSize.toDp() * room }
    val width = constraints.maxWidth - with(density) { gutter.toPx() }
    val perRow = remember(bars, chordSize, width, density) {
        val gap = with(density) { 10.dp.toPx() }
        barsPerRow(
            bars.map { bar ->
                val type = style(chordSize * chordScale(bar.chords.size), 700)
                bar.chords.sumOf { measurer.measure(it, type).size.width }.toFloat() + gap * (bar.chords.size + 1)
            },
            width,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        bars.chunked(perRow).forEachIndexed { r, row ->
            val isLastRow = (r + 1) * perRow >= bars.size
            Row(Modifier.height(height).padding(end = gutter), verticalAlignment = Alignment.CenterVertically) {
                row.forEachIndexed { c, bar ->
                    val index = r * perRow + c
                    val isSelected = index == selected
                    Row(
                        Modifier.weight(1f).fillMaxHeight()
                            .drawBehind {
                                val w = 2.dp.toPx()
                                drawLine(rule, Offset(w / 2, 0f), Offset(w / 2, size.height), w)
                                if (c == row.lastIndex) drawLine(rule, Offset(size.width - w / 2, 0f), Offset(size.width - w / 2, size.height), w)
                            }
                            .then(
                                if (onTap == null) Modifier else Modifier
                                    .clickable(role = Role.Button) { onTap(index) }
                                    .clearAndSetSemantics {
                                        contentDescription = "Bar ${index + 1}, ${bar.chords.joinToString(" ").ifEmpty { "empty" }}"
                                        this.selected = isSelected
                                        onClick { onTap(index); true }
                                    },
                            )
                            .padding(horizontal = 6.dp, vertical = if (onTap == null) 0.dp else 3.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) Ink.brass else Color.Transparent),
                        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        bar.chords.forEach {
                            Text(it, style = style(chordSize * chordScale(bar.chords.size), 700, if (isSelected) Ink.ground else ink), maxLines = 1, softWrap = false)
                        }
                    }
                }
                if (repeat > 1 && isLastRow) Text(
                    "×$repeat", Modifier.hanging().padding(start = with(density) { chordSize.toDp() } * 0.25f),
                    style = style(chordSize * 0.72f, 700, ink), maxLines = 1, softWrap = false,
                )
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Drawn after what comes before it without taking any width, so bars keep their places. */
private fun Modifier.hanging() = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    layout(0, text.height) { text.place(0, 0) }
}

/** The lyrics under a line. A line with no bars has its repeat here instead. */
@Composable
fun Words(line: Line, size: TextUnit, lineHeight: TextUnit, top: Dp, ink: Color = Ink.text, lyric: Color = Ink.lyric) {
    val times = line.bars.isEmpty() && line.repeat > 1
    if (line.lyrics.isNotBlank() || times) Row(Modifier.fillMaxWidth().padding(top = top)) {
        Text(line.lyrics, Modifier.weight(1f), style = style(size, color = lyric).copy(lineHeight = lineHeight))
        if (times) Text("×${line.repeat}", style = style(size, 700, ink))
    }
}

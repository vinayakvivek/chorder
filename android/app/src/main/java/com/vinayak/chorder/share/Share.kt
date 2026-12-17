package com.vinayak.chorder.share

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.vinayak.chorder.R
import com.vinayak.chorder.model.Line
import com.vinayak.chorder.model.Song
import com.vinayak.chorder.model.barsPerRow
import com.vinayak.chorder.model.details
import com.vinayak.chorder.model.repeatRoom
import com.vinayak.chorder.model.songAsText
import com.vinayak.chorder.ui.chordScale
import java.io.File

fun shareText(context: Context, song: Song) = send(context, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, song.name).putExtra(Intent.EXTRA_TEXT, songAsText(song)))

fun sharePdf(context: Context, song: Song) {
    val folder = File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }
    val file = File(folder, song.name.replace(Regex("[^\\p{L}\\p{N} ()-]"), "").trim().ifEmpty { "Song" } + ".pdf")
    val pdf = PdfDocument()
    try {
        var page: PdfDocument.Page? = null
        var number = 0
        ChartPrinter(context).print(song) {
            page?.let(pdf::finishPage)
            pdf.startPage(PdfDocument.PageInfo.Builder(ChartPrinter.WIDTH, ChartPrinter.HEIGHT, ++number).create()).also { page = it }.canvas
        }
        page?.let(pdf::finishPage)
        file.outputStream().use(pdf::writeTo)
    } finally {
        pdf.close()
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    send(context, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = android.content.ClipData.newRawUri(song.name, uri) })
}

private fun send(context: Context, intent: Intent) = context.startActivity(Intent.createChooser(intent, null))

/** Lays a song out on A4, black on white. Sizes are in points. */
class ChartPrinter(context: Context) {
    private val font = ResourcesCompat.getFont(context, R.font.atkinson)
    private fun paint(size: Float, weight: Int, color: Int = Color.BLACK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font; textSize = size; this.color = color; fontVariationSettings = "'wght' $weight"
    }

    private val title = paint(24f, 700)
    private val detail = paint(12f, 400, Color.DKGRAY)
    private val section = paint(12f, 700)
    private val lyric = paint(12f, 400)
    private val chords = (1..3).associateWith { paint(17f * chordScale(it), 700) }
    private val rule = Paint().apply { color = Color.GRAY; strokeWidth = 1.2f }

    private fun chordPaint(count: Int) = chords.getValue(count.coerceIn(1, 3))

    private fun wrap(text: String, paint: Paint, width: Float): List<String> {
        val rows = mutableListOf<String>()
        var rest = text.trim()
        while (rest.isNotEmpty()) {
            var end = paint.breakText(rest, true, width, null).coerceAtLeast(1)
            if (end < rest.length) rest.lastIndexOf(' ', end).takeIf { it > 0 }?.let { end = it }
            rows += rest.take(end).trim()
            rest = rest.drop(end).trim()
        }
        return rows
    }

    fun print(song: Song, nextPage: () -> Canvas) {
        var canvas = nextPage()
        var y = MARGIN + 20f
        wrap(song.name, title, BODY).forEach { canvas.drawText(it, MARGIN, y, title); y += 28f }
        song.details().takeIf { it.isNotEmpty() }?.let { canvas.drawText(it, MARGIN, y - 8f, detail); y += 12f }
        y += 6f
        val bars = BODY - 17f * repeatRoom(song.lines)
        song.lines.forEach { line ->
            val block = Block(line, bars)
            if (y + block.height > HEIGHT - MARGIN) { canvas = nextPage(); y = MARGIN }
            block.draw(canvas, y)
            y += block.height
        }
    }

    private inner class Block(private val line: Line, private val width: Float) {
        private val perRow = barsPerRow(line.bars.map { b -> b.chords.sumOf { chordPaint(b.chords.size).measureText(it).toDouble() }.toFloat() + 10f * (b.chords.size + 1) }, width)
        private val rows = line.bars.chunked(perRow)
        private val words = wrap(line.lyrics, lyric, BODY - 40f)
        private val headed = line.section.isNotBlank()
        private val timesByWords = line.repeat > 1 && line.bars.isEmpty()
        private val textRows = maxOf(words.size, if (timesByWords) 1 else 0)
        val height = (if (headed) 22f else 0f) + rows.size * ROW + textRows * 16f + 14f

        fun draw(canvas: Canvas, top: Float) {
            var y = top
            if (headed) { canvas.drawText(line.section, MARGIN, y + 13f, section); y += 22f }
            val cell = width / perRow
            rows.forEachIndexed { r, row ->
                row.forEachIndexed { i, bar ->
                    val left = MARGIN + i * cell
                    canvas.drawLine(left, y, left, y + ROW - 4f, rule)
                    if (i == row.lastIndex) canvas.drawLine(left + cell, y, left + cell, y + ROW - 4f, rule)
                    val paint = chordPaint(bar.chords.size)
                    val gap = (cell - bar.chords.sumOf { paint.measureText(it).toDouble() }.toFloat()) / (bar.chords.size + 1)
                    var x = left + gap
                    bar.chords.forEach { canvas.drawText(it, x, y + 18f, paint); x += paint.measureText(it) + gap }
                }
                if (line.repeat > 1 && r == rows.lastIndex) canvas.drawText("×${line.repeat}", MARGIN + row.size * cell + 4f, y + 17f, section)
                y += ROW
            }
            if (timesByWords) "×${line.repeat}".let { canvas.drawText(it, MARGIN + BODY - section.measureText(it), y + 10f, section) }
            words.forEach { canvas.drawText(it, MARGIN, y + 10f, lyric); y += 16f }
        }
    }

    companion object {
        const val WIDTH = 595
        const val HEIGHT = 842
        private const val MARGIN = 48f
        private const val BODY = WIDTH - 2 * MARGIN
        private const val ROW = 30f
    }
}

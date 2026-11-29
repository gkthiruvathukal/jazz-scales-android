package org.gkt.jazzscales

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

// SMuFL code points (Bravura font).
private const val G_CLEF = ""
private const val NOTEHEAD_BLACK = ""
private const val ACC_FLAT = ""
private const val ACC_SHARP = ""
private const val TIME_4 = ""

private const val LETTERS = "CDEFGAB"

/** Diatonic step number: C4 = 28, so the bottom treble line (E4) is 30. */
private fun dia(n: Note) = n.octave * 7 + LETTERS.indexOf(n.letter)

/**
 * Draws a treble-clef staff with 16 eighth notes in two 4/4 measures, beamed in groups of four,
 * with a label under each note. All geometry is in units of one staff space (`s`), so it scales
 * to any width. [playingIndex] highlights the note currently sounding (-1 for none).
 */
@Composable
fun Staff(seq: Sequence, playingIndex: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bravura = remember { Typeface.createFromAsset(context.assets, "Bravura.otf") }
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier.fillMaxWidth().aspectRatio(44f / 18f)) {
        val s = size.width / 44f
        val staffTop = 7 * s
        val yBottom = 11 * s
        fun yOf(d: Int) = yBottom - (d - 30) * s / 2f

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bravura; textSize = 4 * s }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 1.5f * s; textAlign = Paint.Align.CENTER }

        fun glyph(text: String, x: Float, y: Float, color: Color) {
            glyphPaint.color = color.toArgb()
            drawIntoCanvas { it.nativeCanvas.drawText(text, x, y, glyphPaint) }
        }

        // Staff lines, clef, time signature.
        val lineW = 0.12f * s
        for (i in 0..4) {
            val y = staffTop + i * s
            drawLine(ink, Offset(0f, y), Offset(size.width, y), lineW)
        }
        glyph(G_CLEF, 0.5f * s, yOf(32), ink)
        glyph(TIME_4, 4.2f * s, yOf(34), ink)
        glyph(TIME_4, 4.2f * s, yOf(30), ink)

        // Measures.
        val left = 7f * s
        val measureW = (size.width - left - 0.3f * s) / 2f
        val headW = 1.18f * s
        val stemW = 0.12f * s
        val stemLen = 3.3f * s
        val slotW = (measureW - 2.2f * s) / 8f

        drawBar(ink, left, staffTop, 4 * s, lineW)
        drawBar(ink, left + measureW, staffTop, 4 * s, lineW)
        drawBar(ink, size.width - 0.3f * s, staffTop, 4 * s, lineW * 2)

        val n = seq.notes.size
        val headX = FloatArray(n) { i ->
            val measure = i / 8
            val slot = i % 8
            left + measure * measureW + 1.7f * s + slot * slotW
        }

        // Beam groups of four eighths.
        for (g in 0 until (n + 3) / 4) {
            val range = (g * 4) until minOf(n, g * 4 + 4)
            val avg = range.map { dia(seq.notes[it]) }.average()
            val up = avg < 34
            val stemX = { i: Int -> if (up) headX[i] + headW - stemW / 2 else headX[i] + stemW / 2 }
            val beamY = if (up) range.minOf { yOf(dia(seq.notes[it])) } - stemLen
            else range.maxOf { yOf(dia(seq.notes[it])) } + stemLen
            for (i in range) {
                val color = if (i == playingIndex) accent else ink
                drawLine(color, Offset(stemX(i), yOf(dia(seq.notes[i]))), Offset(stemX(i), beamY), stemW)
            }
            val beamH = 0.5f * s
            val x0 = stemX(range.first) - stemW / 2
            val x1 = stemX(range.last) + stemW / 2
            val top = if (up) beamY else beamY - beamH
            drawRect(ink, Offset(x0, top), Size(x1 - x0, beamH))
        }

        for (i in 0 until n) {
            val note = seq.notes[i]
            val d = dia(note)
            val y = yOf(d)
            val color = if (i == playingIndex) accent else ink

            // Ledger lines.
            if (d <= 28) for (ld in 28 downTo d step 2) drawLedger(ink, headX[i], yOf(ld), headW, s, lineW)
            if (d >= 40) for (ld in 40..d step 2) drawLedger(ink, headX[i], yOf(ld), headW, s, lineW)

            when (note.accidental) {
                "#" -> glyph(ACC_SHARP, headX[i] - 1.15f * s, y, color)
                "b" -> glyph(ACC_FLAT, headX[i] - 0.95f * s, y, color)
            }
            glyph(NOTEHEAD_BLACK, headX[i], y, color)

            labelPaint.color = (if (i == playingIndex) accent else labelColor).toArgb()
            drawIntoCanvas {
                it.nativeCanvas.drawText(seq.labels.getOrElse(i) { "" }, headX[i] + headW / 2, 16.5f * s, labelPaint)
            }
        }
    }
}

private fun DrawScope.drawBar(color: Color, x: Float, top: Float, h: Float, w: Float) =
    drawLine(color, Offset(x, top), Offset(x, top + h), w)

private fun DrawScope.drawLedger(color: Color, headX: Float, y: Float, headW: Float, s: Float, w: Float) =
    drawLine(color, Offset(headX - 0.4f * s, y), Offset(headX + headW + 0.4f * s, y), w)

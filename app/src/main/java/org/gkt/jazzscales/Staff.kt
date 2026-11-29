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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

// SMuFL code points (Bravura font).
private const val G_CLEF = ""
private const val NOTEHEAD_BLACK = ""
private const val ACC_FLAT = ""
private const val ACC_SHARP = ""
private const val FLAG_8TH_UP = "\uE240"
private const val FLAG_8TH_DOWN = "\uE241"
private const val TIME_4 = ""

private const val LETTERS = "CDEFGAB"

/** Diatonic step number: C4 = 28, so the bottom treble line (E4) is 30. */
private fun dia(n: Note) = n.octave * 7 + LETTERS.indexOf(n.letter)

/** Stems point up for notes below the middle line (B4 = step 34), down for notes on or above it. */
private fun stemUp(d: Int) = d < 34

/**
 * Stem end in staff spaces from the canvas top. Standard length is 3.5 spaces; stems of notes
 * far from the staff are extended so they reach the middle line.
 */
private fun stemEndY(d: Int): Float {
    val y = 11f - (d - 30) / 2f
    val mid = 9f
    return if (stemUp(d)) minOf(y - 3.5f, mid) else maxOf(y + 3.5f, mid)
}

/**
 * Draws a treble-clef staff with 16 unbeamed eighth notes (each with its own stem and flag) in two
 * 4/4 measures, with a label under each note. All geometry is in units of one staff space (`s`), so it scales
 * to any width. [playingIndex] highlights the note currently sounding (-1 for none).
 */
@Composable
fun Staff(seq: Sequence, playingIndex: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bravura = remember { Typeface.createFromAsset(context.assets, "Bravura.otf") }
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Crop the canvas to what is actually drawn (in staff spaces), so there is no dead space.
    val ext = remember(seq) { staffExtent(seq) }
    val heightSpaces = ext.labelY + 0.6f - ext.top

    Canvas(modifier.fillMaxWidth().aspectRatio(44f / heightSpaces)) {
      val s = size.width / 44f
      withTransform({ translate(top = -ext.top * s) }) {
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
        glyph(G_CLEF, 0.4f * s, yOf(32), ink)
        glyph(TIME_4, 3.5f * s, yOf(36), ink)
        glyph(TIME_4, 3.5f * s, yOf(32), ink)

        // Measures. The first one starts right after the time signature, with no barline.
        val left = 5.4f * s
        val measureW = (size.width - left - 0.3f * s) / 2f
        val headW = 1.18f * s
        val stemW = 0.12f * s
        val padStart = 1.4f * s   // room for an accidental before the first note
        val padEnd = 1.7f * s   // an up-flag on the last note extends right of the notehead
        val slotW = (measureW - padStart - padEnd - headW) / 7f

        drawBar(ink, left + measureW, staffTop, 4 * s, lineW)
        drawBar(ink, size.width - 0.3f * s, staffTop, 4 * s, lineW * 2)

        val n = seq.notes.size
        val headX = FloatArray(n) { i ->
            val measure = i / 8
            val slot = i % 8
            left + measure * measureW + padStart + slot * slotW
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

            // Each eighth gets its own stem and flag: up below the middle line, down on or above it.
            val up = stemUp(d)
            val stemX = if (up) headX[i] + headW - stemW / 2 else headX[i] + stemW / 2
            val stemEnd = stemEndY(d) * s
            drawLine(color, Offset(stemX, y), Offset(stemX, stemEnd), stemW)
            glyph(if (up) FLAG_8TH_UP else FLAG_8TH_DOWN, stemX - stemW / 2, stemEnd, color)

            labelPaint.color = (if (i == playingIndex) accent else labelColor).toArgb()
            drawIntoCanvas {
                it.nativeCanvas.drawText(seq.labels.getOrElse(i) { "" }, headX[i] + headW / 2, ext.labelY * s, labelPaint)
            }
        }
      }
    }
}

private class StaffExtent(val top: Float, val labelY: Float)

/**
 * Vertical extent of the drawing in staff spaces from the canvas top (staff top line = 7,
 * bottom line = 11): clef, noteheads, ledger lines, stems and flags, plus the label row.
 */
private fun staffExtent(seq: Sequence): StaffExtent {
    fun yOf(d: Int) = 11f - (d - 30) / 2f
    var top = 5f      // clef
    var bottom = 12f  // clef
    for (note in seq.notes) {
        val d = dia(note)
        val y = yOf(d)
        val end = stemEndY(d)
        top = minOf(top, minOf(y - 0.8f, end))
        bottom = maxOf(bottom, maxOf(y + 0.8f, end + 0.3f))
    }
    return StaffExtent(top - 0.4f, bottom + 1.8f)
}

private fun DrawScope.drawBar(color: Color, x: Float, top: Float, h: Float, w: Float) =
    drawLine(color, Offset(x, top), Offset(x, top + h), w)

private fun DrawScope.drawLedger(color: Color, headX: Float, y: Float, headW: Float, s: Float, w: Float) =
    drawLine(color, Offset(headX - 0.4f * s, y), Offset(headX + headW + 0.4f * s, y), w)

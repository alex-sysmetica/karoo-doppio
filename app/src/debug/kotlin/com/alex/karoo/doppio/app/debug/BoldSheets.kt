package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.Ink
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldView
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import java.io.File

/**
 * One field of a bold sheet: its [caption], its [plan] in [palette], and the [marks] drawn over
 * it, in cell px.
 */
internal class BoldTile(
    val caption: String,
    val plan: FieldPlan,
    val palette: FieldPalette,
    val marks: List<BoldMark> = emptyList(),
)

/** A box drawn over a field, 1 px wide, in [argb]; an upright line where its sides meet. */
internal class BoldMark(val ink: Ink, val argb: Int)

/** A bold sheet: its [title] above, then [rows] of fields side by side, in [theme]. */
internal class BoldSheet(val name: String, val title: String, val theme: Theme) {
    val rows = mutableListOf<List<BoldTile>>()

    fun row(vararg tiles: BoldTile) {
        rows += tiles.toList()
    }
}

/**
 * Paints the sheets of the bold lab: [WIDTH] px wide, the Karoo's screen, and at most
 * [MAX_HEIGHT] tall, so a sheet shows at 1:1 on it. Each field is drawn by [FieldView] on its
 * card over the Karoo page grey of the sheet's theme, as the field app draws a board, with its
 * caption above it. Runs on one thread.
 */
internal class BoldSheets(context: Context, fonts: FontBook) {
    private val view = FieldView(context, fonts, IconPathsGen)
    /** The captions, in the names' face. */
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.typeface(Face.LABEL)
    }
    private val lines = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    /** [sheet] as a PNG in [dir]; its file name. */
    fun save(sheet: BoldSheet, dir: File): String {
        val bitmap = paint(sheet)
        val name = "${sheet.name}.png"
        File(dir, name).outputStream().buffered().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)) { "no PNG" }
        }
        return name
    }

    private fun paint(sheet: BoldSheet): Bitmap {
        val height = TITLE + sheet.rows.sumOf { row -> CAPTION + row.maxOf { it.plan.h } + GAP }
        check(height <= MAX_HEIGHT) { "${sheet.name}: $height px tall" }
        val dark = sheet.theme == Theme.DARK
        val ink = if (dark) Color.WHITE else Color.BLACK
        val bitmap = createBitmap(WIDTH, height)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (dark) PAGE_DARK else PAGE_LIGHT)
        text(canvas, sheet.title, MARGIN.toFloat(), TITLE - TEXT_DROP, WIDTH - 2 * MARGIN, ink)
        var y = TITLE
        for (row in sheet.rows) {
            val wide = row.sumOf { it.plan.w } + (row.size - 1) * MARGIN
            check(wide <= WIDTH - 2 * MARGIN) { "${sheet.name}: a row $wide px wide" }
            var x = MARGIN
            for (tile in row) {
                val top = (y + CAPTION).toFloat()
                text(canvas, tile.caption, x.toFloat(), top - TEXT_DROP, tile.plan.w, ink)
                canvas.drawBitmap(field(tile), x.toFloat(), top, null)
                x += tile.plan.w + MARGIN
            }
            y += CAPTION + row.maxOf { it.plan.h } + GAP
        }
        return bitmap
    }

    /** One field at 1:1 on its card, clear outside it, with its marks over it. */
    private fun field(tile: BoldTile): Bitmap {
        val w = tile.plan.w
        val h = tile.plan.h
        view.show(PreviewFrame(tile.plan, tile.palette), CardLook.CARD, 1f)
        view.measure(exactly(w), exactly(h))
        view.layout(0, 0, w, h)
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        for (mark in tile.marks) {
            lines.color = mark.argb
            // On whole pixels: through the middle of the pixel each edge falls in.
            val i = mark.ink
            if (i.l == i.r) {
                canvas.drawLine(px(i.l), px(i.t), px(i.l), px(i.b), lines)
            } else {
                canvas.drawRect(px(i.l), px(i.t), px(i.r), px(i.b), lines)
            }
        }
        return bitmap
    }

    /** [text] on one line from ([x], [baseline]), smaller until it is at most [room] px wide. */
    private fun text(canvas: Canvas, text: String, x: Float, baseline: Float, room: Int, ink: Int) {
        words.color = ink
        var size = TEXT_PX
        words.textSize = size
        while (words.measureText(text) > room && size > MIN_TEXT_PX) {
            size -= 0.5f
            words.textSize = size
        }
        canvas.drawText(text, x, baseline, words)
    }

    private fun px(edge: Double): Float = kotlin.math.floor(edge).toFloat() + HALF

    private fun exactly(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)

    companion object {
        /** The Karoo's screen: a sheet's width, and the tallest it may be. */
        const val WIDTH = 480
        const val MAX_HEIGHT = 800

        /** The Karoo page grey under cards, light and dark, as the field app's board. */
        const val PAGE_LIGHT = 0xFFDDDDDD.toInt()
        const val PAGE_DARK = 0xFF484848.toInt()

        private const val TITLE = 18
        private const val CAPTION = 14
        private const val GAP = 4
        private const val MARGIN = 1
        private const val TEXT_PX = 12f
        private const val MIN_TEXT_PX = 8f
        private const val TEXT_DROP = 3f
        private const val HALF = 0.5f
        private const val PNG_QUALITY = 100
    }
}

package com.alex.karoo.doppio.kit

import android.app.PendingIntent
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews

/**
 * The views of one ride cell, made from its finished picture.
 *
 * The top rows of the picture, the strip, always show at their own height. All rows below them,
 * the body, scale together into whatever the cell has left, bottom right corner on bottom right
 * corner. In a cell of the picture's size that is the picture, pixel for pixel; in a lower one,
 * and a cell may get lower between two frames, only the body is smaller. A strip as high as the
 * picture gets as low as the cell instead, from side to side: a picture that stays in one piece.
 *
 * A [Column] is a picture of its own over the left edge of the body. In a lower cell it gets smaller
 * as the body does, but toward its own middle, not toward the right.
 *
 * The strip's height is its picture's own (`wrap_content`), so no call newer than the first
 * Android these apps run on is needed. Both pictures carry no density: the host's never scales
 * them.
 */
object CellViews {
    /** The body never has fewer rows than this: a strip that asks for more is cut shorter. */
    private const val LEAST_BODY_ROWS = 2

    /**
     * What stands at the left edge of a cell and stays there: [picture], as high as the cell's and
     * narrower, whose rows above [topPx] are empty and never shown.
     */
    class Column(val picture: Bitmap, val topPx: Int)

    /**
     * The views of [picture], a cell at its true size, with its top [stripPx] rows as the strip.
     * With none (0 or less), or in a cell too low for both, the picture stays whole.
     *
     * [spoken] is what a screen reader says for the cell. [onTap] is started by a tap anywhere on
     * it. A cell with a tap is a layout of its own: when the host gets the other layout it builds
     * the cell anew, so a cell that lost its tap cannot go on with the one it had.
     *
     * [picture] is copied, and so is the one of [column]: the caller may paint over them as soon as
     * this returns. The layouts belong to the app of [packageName], which this kit is built into.
     */
    fun of(
        packageName: String,
        picture: Bitmap,
        stripPx: Int,
        spoken: String,
        onTap: PendingIntent? = null,
        column: Column? = null,
    ): RemoteViews {
        val layout = if (onTap == null) R.layout.ride_cell else R.layout.ride_cell_tap
        val views = RemoteViews(packageName, layout)
        val cut = cutAt(stripPx, picture.height)
        // Both ways each time: the host may put these views into a cell it already shows.
        views.setViewVisibility(R.id.ride_cell_strip, if (cut > 0) View.VISIBLE else View.GONE)
        if (cut > 0) {
            views.setImageViewBitmap(R.id.ride_cell_strip, picture.copyOfRows(0, cut))
        }
        views.setViewPadding(R.id.ride_cell_body, 0, cut, 0, 0)
        views.setImageViewBitmap(R.id.ride_cell_body, picture.copyOfRows(cut, picture.height))
        views.setViewVisibility(
            R.id.ride_cell_column, if (column != null) View.VISIBLE else View.GONE,
        )
        if (column != null) {
            val own = column.picture
            val top = cutAt(column.topPx, own.height)
            views.setViewPadding(R.id.ride_cell_column, 0, top, picture.width - own.width, 0)
            views.setImageViewBitmap(R.id.ride_cell_column, own.copyOfRows(top, own.height))
        }
        views.setContentDescription(R.id.ride_cell_body, spoken)
        if (onTap != null) views.setOnClickPendingIntent(R.id.ride_cell_tap, onTap)
        return views
    }

    /** The row where a picture of [height] rows is cut when [asked] are to stay. 0: not cut. */
    internal fun cutAt(asked: Int, height: Int): Int =
        minOf(asked, height - LEAST_BODY_ROWS).coerceAtLeast(0)

    /** The rows from [first] up to, not with, [end], as a picture that shares nothing with this. */
    private fun Bitmap.copyOfRows(first: Int, end: Int): Bitmap {
        val whole = first == 0 && end == height
        val rows = if (whole) {
            copy(config ?: Bitmap.Config.ARGB_8888, false)
        } else {
            Bitmap.createBitmap(this, 0, first, width, end - first)
        }
        rows.density = Bitmap.DENSITY_NONE
        return rows
    }
}

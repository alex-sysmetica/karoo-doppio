package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.model.IconId

/**
 * One value icon as data. [d] is SVG path data in the units of the 38-unit box: the generator
 * normalises every path, so a painter only scales it by `box ÷ 38`. A mark may reach past the
 * box, Baseline's up to 4.75 units above it, 3.12 right of it and 2 below it, Header's legend
 * column further right, and is never clipped. [paint] says how it is painted, [origin] whose
 * shape it is.
 */
data class IconPath(val d: String, val paint: IconPaint, val origin: IconOrigin)

/**
 * How an icon is painted. [Fill] is not the colour type `Fill` of `:app-core`, and [Stroke] is
 * not the draw op `DrawOp.Stroke`. The generated tables paint every row as one [Fill], non-zero
 * for a plain icon and for Header's two zone icons, even-odd in both legends: the generator bakes
 * each drawing's strokes, transforms and clips into its path. [Stroke] and [Union] are not used
 * by them.
 */
sealed interface IconPaint {
    /** The whole path filled with one rule: even-odd, or non-zero. */
    data class Fill(val evenOdd: Boolean) : IconPaint

    /** Stroked at [width] units. Joins are always round; [roundCap] false gives flat ends. */
    data class Stroke(val width: Double, val roundCap: Boolean) : IconPaint

    /**
     * Each subpath, from one `M` to the next, filled on its own with the non-zero rule, then all
     * of them united. Its `d` is written in absolute commands, with an `M` at the start of every
     * subpath.
     */
    data object Union : IconPaint
}

/** Whether an icon's drawing is built on a shape of the Karoo's ride app, or on Doppio's own. */
enum class IconOrigin { KAROO, OWN }

/**
 * The value-icon table: the path of an icon id, or `null` for an id without a drawing, which
 * draws `dp_glyph` in its place. Immutable and shared by every painter and view.
 */
interface IconPaths {
    fun of(id: IconId): IconPath?
}

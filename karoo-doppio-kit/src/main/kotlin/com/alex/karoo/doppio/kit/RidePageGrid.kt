package com.alex.karoo.doppio.kit

import kotlin.math.abs

/**
 * The grid of the ride page on screen: 60 columns and 60 rows, [elements] in it as pairs of
 * columns and rows, each at the size the rider set.
 *
 * It answers whether a view is on that page. The Karoo names neither the page of a view nor the
 * place of an element, so the size decides. One thing blurs it: rows the page leaves free go to
 * an element at its end, whose view is then taller than the size the page tells.
 */
class RidePageGrid(elements: List<Pair<Int, Int>>) {
    /**
     * How many rows an element can gain: those the free cells of the grid fill, a part of a row
     * counting as one. A page that asks for more than there is has less than none to give: there
     * an element can only lose.
     */
    private val gain: IntRange = run {
        val free = SIDE * SIDE - elements.sumOf { (columns, rows) -> columns * rows }
        val rows = (abs(free) + SIDE - 1) / SIDE
        if (free < 0) -rows..0 else 0..rows
    }

    /**
     * Whether a view of the size [view] can be one of [own], the elements of the page that show
     * the view's field: it has the size of one, or its columns and as many more rows as the free
     * part of the page can hold.
     *
     * When in doubt, yes: a yes too many costs frames nobody sees, a no too many leaves a field
     * on the page empty.
     */
    fun shows(view: Pair<Int, Int>, own: List<Pair<Int, Int>>): Boolean {
        val (columns, rows) = view
        return own.any { (setColumns, setRows) ->
            columns == setColumns && rows - setRows in gain
        }
    }

    private companion object {
        /** The columns, and the rows, of every ride page. */
        const val SIDE = 60
    }
}

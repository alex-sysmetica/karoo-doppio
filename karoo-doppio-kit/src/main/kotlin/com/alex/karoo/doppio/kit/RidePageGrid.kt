package com.alex.karoo.doppio.kit

import kotlin.math.max

/**
 * The grid of a ride page: 60 columns and 60 rows, [elements] in it as pairs of
 * columns and rows, each at the size the rider set. A map is one of them.
 *
 * It answers whether a view is on that page. The Karoo names neither the page of a view nor the
 * place of an element, so the size decides. One thing blurs it: rows the page leaves free go to
 * an element at its end, whose view is then taller than the size the page tells.
 */
class RidePageGrid(elements: List<Pair<Int, Int>>) {
    /**
     * How many rows more than its set size a view of this page can have: none, or all the rows
     * the page leaves free. These are counted in two ways, and both are taken: by the free cells
     * of the grid, a part of a row rounded down and up, and by the rows left under each of the
     * two columns. They differ where a half row stands alone and the cells beside it are free
     * too, or where the columns end at different rows.
     *
     * A part of the free rows is no gain: a view that much taller is one of another page. On a
     * page that asks for more rows than there are the numbers are negative: an element loses.
     */
    private val gains: Set<Int> = run {
        val free = SIDE * SIDE - elements.sumOf { (columns, rows) -> columns * rows }
        val (left, right) = filled(elements)
        setOf(0, free.floorDiv(SIDE), -(-free).floorDiv(SIDE), SIDE - left, SIDE - right)
    }

    /**
     * Whether a view of the size [view] can be one of [own], the elements of the page that show
     * the view's field: it has the size of one, or its columns and its rows with the free ones
     * added ([gains]).
     *
     * When in doubt, yes: a yes too many costs frames nobody sees, a no too many leaves a field
     * on the page empty, or takes it for one that is on no page. So a view of another page still
     * counts when its size is one of these.
     */
    fun shows(view: Pair<Int, Int>, own: List<Pair<Int, Int>>): Boolean {
        val (columns, rows) = view
        return own.any { (setColumns, setRows) ->
            columns == setColumns && rows - setRows in gains
        }
    }

    private companion object {
        /** The columns, and the rows, of every ride page. */
        const val SIDE = 60

        /** The rows [elements] reach down to in the left and in the right half of the page. */
        fun filled(elements: List<Pair<Int, Int>>): Pair<Int, Int> {
            var left = 0
            var right = 0
            for ((columns, rows) in elements) {
                when {
                    columns > SIDE / 2 -> {
                        left = max(left, right) + rows
                        right = left
                    }
                    left <= right -> left += rows
                    else -> right += rows
                }
            }
            return left to right
        }
    }
}

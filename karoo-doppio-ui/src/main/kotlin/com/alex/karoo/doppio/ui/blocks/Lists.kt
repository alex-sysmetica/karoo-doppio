package com.alex.karoo.doppio.ui.blocks

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

// The list blocks: each adds its items to a Column at the column's y, and each item's stop.

/**
 * One item of a block: its element and its stop. [stop] `null`: the item is no stop. [under]: what
 * a [chipPicker] adds to the page right after the item, such as the settings of the option that is
 * picked; the other blocks do not read it.
 */
data class PickerItem<C>(
    val element: Element,
    val stop: Stop<C>?,
    val under: ((Column<C>) -> Unit)? = null,
)

/**
 * Adds one row per item, [gap] apart, and each item's stop.
 *
 * - A switch row (a [Row] of [RowKind.SWITCH] with its state) gets the toggle's word for its
 *   state, unless [toggleWords] is `false` (no word, the toggle alone), and its stop the pill
 *   that says what ● will do: Turn off while on, Turn on while off.
 * - A row with `enabled = false` is greyed and no stop, whatever its item holds.
 * - An item without a stop is laid out like the others: a plain band between rows.
 */
fun <C> rowList(col: Column<C>, rows: List<PickerItem<C>>, gap: Int, toggleWords: Boolean = true) {
    rows.forEach { item ->
        val row = item.element as? Row
        val on = row?.on?.takeIf { row.kind == RowKind.SWITCH }
        val element = if (on != null) {
            val word = when {
                !toggleWords -> ""
                on -> col.ui.texts.on
                else -> col.ui.texts.off
            }
            row.copy(toggleWord = word)
        } else {
            item.element
        }
        col.add(element, gap)
        val stop = item.stop?.takeIf { row?.enabled != false } ?: return@forEach
        val pill = if (on == true) PillWord.TURN_OFF else PillWord.TURN_ON
        col.stop(if (on != null) stop.copy(pill = pill) else stop)
    }
}

/**
 * Adds one option per item from the column's y, each under the one before, [gap] px apart, and
 * each item's stop. An option is as high as its rect: one that grows with its lines moves the
 * next down. The column moves down by the options and a [gap] after each.
 */
fun <C> optionList(col: Column<C>, options: List<PickerItem<C>>, gap: Int) {
    options.forEach { item ->
        col.add(item.element, gap)
        item.stop?.let(col::stop)
    }
}

/**
 * Adds the colour tiles of the items, [perRow] to a row, [pitchX] × [pitchY] apart from [x] and
 * the column's y, and each item's stop. The column moves down by the rows' pitches.
 */
fun <C> swatchTiles(
    col: Column<C>,
    tiles: List<PickerItem<C>>,
    perRow: Int,
    pitchX: Int,
    pitchY: Int,
    x: Int = Dims.COL_X,
) {
    val top = col.y
    tiles.forEachIndexed { i, item ->
        val rect = item.element.rect.copy(
            x = (x + i % perRow * pitchX).toDouble(),
            y = top + i / perRow * pitchY,
        )
        col.put(item.element.at(rect))
        item.stop?.let(col::stop)
    }
    col.y = top + (tiles.size + perRow - 1) / perRow * pitchY
}

/**
 * Adds the numbered steps from the column's y, each under the one before, [gap] px apart. They
 * are no stops. A step is as high as its rect; one whose lines take more room grows when the
 * frame is made ([Column.growBody]), and moves the next down.
 */
fun <C> numberedSteps(col: Column<C>, steps: List<Step>, gap: Int) {
    steps.forEach { col.add(it, gap) }
}

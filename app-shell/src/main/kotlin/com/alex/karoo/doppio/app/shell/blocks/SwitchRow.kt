package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * A switch row across the screen, without an icon, for the kit's [rowList]: [title], the line
 * [help] under it, the toggle in the state [on]. ● runs [press] and the focus stays. The row is a
 * row's height, or as high as its title and its line need ([Heights.row]). With [unavailable] it
 * is greyed and no stop, and that word is its spoken state.
 *
 * [rowList] gives the stop its pill, and the toggle its On / Off word unless it is told not to.
 * With [word] the texts wrap before that word; without, they run to 16 px before the toggle.
 */
fun switchItem(
    ctx: BuildCtx,
    id: String,
    title: String,
    help: String,
    on: Boolean,
    word: Boolean = true,
    unavailable: String? = null,
    press: (BuildCtx) -> Unit,
): PickerItem<BuildCtx> {
    val w = if (word) WORD_W else BARE_W
    val titleLines = Lines.split(title, TextStyle.TITLE, w, ctx.measure)
    val sub = Lines.split(help, TextStyle.SUB, w, ctx.measure)
    val label = ctx.texts.joinPeriod(title, help)
    val element = ElementId(id)
    return PickerItem(
        Row(
            id = element,
            rect = Column.rect(
                Heights.row(titleLines.size, sub.size),
                x = 0.0,
                w = Dims.SCREEN_W.toDouble(),
            ),
            kind = RowKind.SWITCH,
            icon = null,
            swatch = null,
            title = titleLines,
            sub = sub,
            on = on,
            toggleWord = null,
            count = null,
            open = null,
            enabled = unavailable == null,
            spoken = unavailable?.let { Speak.switch(ctx, label, on, it) },
        ),
        Stop(
            id = StopId(id),
            element = element,
            pill = null,
            spoken = Speak.switch(ctx, label, on),
            press = { c ->
                press(c)
                null
            },
        ),
    )
}

/**
 * A setup page's switch row ([switchItem]) at the column's y: the toggle has no On / Off word
 * (KE-105). The column moves down by the row.
 */
fun switchRow(
    col: Column<BuildCtx>,
    id: String,
    title: String,
    help: String,
    on: Boolean,
    unavailable: String? = null,
    press: (BuildCtx) -> Unit,
) {
    val item = switchItem(col.ctx, id, title, help, on, word = false, unavailable, press)
    rowList(col, listOf(item), gap = 0, toggleWords = false)
}

/**
 * The title and line of a switch row with the word: `480 − 2 × 24` less the toggle (66), its word
 * (36) and two gaps.
 */
private const val WORD_W = 298.0

/** Without the word: the toggle alone (66), 16 px right of the texts. */
private const val BARE_W = 350.0

package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.LinkButton
import com.alex.karoo.doppio.ui.LinkLook
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * A centred, outlined pill at the end of a page: [text] as a row's second line, with [mark] before
 * it or alone, 60 px high and as wide as they are. ● there says [pill] and answers with [press].
 */
internal fun buttonLink(
    col: Column<BuildCtx>,
    id: String,
    text: String,
    pill: PillWord,
    mark: MarkId? = null,
    press: (BuildCtx) -> Outcome?,
) = buttonLinks(col, listOf(PageButton(id, text, pill, mark, press = press)))

/**
 * One pill of [buttonLinks], as [buttonLink] has it. [short]: its text where the row has no room for
 * [text]; what a screen reader says stays [text]. [accent]: filled in the rider's colour, where it is
 * the one way on.
 */
internal class PageButton(
    val id: String,
    val text: String,
    val pill: PillWord,
    val mark: MarkId?,
    val short: String = text,
    val accent: Boolean = false,
    val press: (BuildCtx) -> Outcome?,
)

/**
 * The pills [buttons] side by side in the middle of the page, each a stop, the left one first. All
 * of them have their short texts where the row would be wider than a list, as in Ukrainian.
 */
internal fun buttonLinks(col: Column<BuildCtx>, buttons: List<PageButton>) {
    fun widths(text: (PageButton) -> String) = buttons.map {
        val textW = col.ctx.measure.width(text(it), TextStyle.SUB)
        if (it.mark == null) LinkButton.plainWidth(textW) else LinkButton.width(textW)
    }
    val gaps = BUTTON_GAP * (buttons.size - 1)
    val long = widths { it.text }
    val fits = long.sum() + gaps <= Dims.LIST_W
    val widths = if (fits) long else widths { it.short }
    val y = col.y
    var x = (Dims.SCREEN_W - widths.sum() - gaps) / 2
    for ((button, w) in buttons.zip(widths)) {
        val element = ElementId(button.id)
        // Each starts at the row's top: adding one moves the column under it.
        col.y = y
        col.add(
            Link(
                element, RectPx(x, 0.0, w, BUTTON_H),
                text = if (fits) button.text else button.short,
                look = LinkLook.BUTTON, mark = button.mark, accent = button.accent,
            ),
        )
        x += w + BUTTON_GAP
        col.stop(
            Stop(
                id = StopId(button.id),
                element = element,
                pill = button.pill,
                spoken = Speak.button(button.text),
                press = button.press,
            ),
        )
    }
}

private const val BUTTON_H = 60.0

/** Between two pills on one row. */
private const val BUTTON_GAP = 10.0

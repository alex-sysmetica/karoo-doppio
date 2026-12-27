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
) {
    val element = ElementId(id)
    val textW = col.ctx.measure.width(text, TextStyle.SUB)
    val w = if (mark == null) LinkButton.plainWidth(textW) else LinkButton.width(textW)
    col.add(
        Link(
            element, RectPx((Dims.SCREEN_W - w) / 2, 0.0, w, BUTTON_H), text = text,
            look = LinkLook.BUTTON, mark = mark,
        ),
    )
    col.stop(
        Stop(
            id = StopId(id),
            element = element,
            pill = pill,
            spoken = Speak.button(text),
            press = press,
        ),
    )
}

private const val BUTTON_H = 60.0

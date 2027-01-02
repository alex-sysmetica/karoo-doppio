package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines

/**
 * A small text on the drafting paper of a panel, centred at its bottom, under the example: the
 * Blend page's line that tells of the tap, the Colour page's own line. Each of [texts] starts a
 * line of its own. The example stands in the middle of the paper over it, the panel's height less
 * [room].
 */
internal class PanelLine(ui: UiCtx, vararg texts: String) {
    private val lines =
        texts.flatMap { Lines.split(it, TextStyle.SMALL, Dims.COL_W.toDouble(), ui.measure) }
    private val h = Heights.text(TextStyle.SMALL, lines.size)

    /** What the text takes of the panel's height: 36 px for one line. */
    val room: Double = h + UNDER

    /** The text as the element [id], in its place on [panel]. */
    fun on(panel: RectPx, id: String) = Text(
        id = ElementId(id),
        rect = Column.rect(h).copy(y = panel.y + panel.h - room),
        style = TextStyle.SMALL,
        lines = lines,
        align = TextAlign.CENTER,
    )

    private companion object {
        /** From the text's box to the panel's bottom. */
        const val UNDER = 4
    }
}

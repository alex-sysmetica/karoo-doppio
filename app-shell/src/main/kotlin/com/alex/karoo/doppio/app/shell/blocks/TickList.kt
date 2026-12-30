package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * What a release brings, one text after the other, each with a tick in the rider's colour before
 * its first line (KE-214). Their ids are [id] with their place from 0. The gap under the last one
 * is [after].
 */
internal fun Column<BuildCtx>.tickList(
    ctx: BuildCtx,
    id: String,
    items: List<String>,
    after: Int = TICK_GAP,
) = items.forEachIndexed { i, item ->
    val lines = Lines.split(item, TextStyle.BODY, Dims.COL_W - MarkText.TEXT_X, ctx.measure)
    add(
        MarkText(
            id = ElementId("$id$i"),
            rect = Column.rect(Heights.bodyText(lines.size)),
            mark = MarkIds.TICK,
            look = MarkLook.LIST,
            lines = lines,
            spoken = Speak.text(item),
        ),
        gapAfter = if (i == items.lastIndex) after else TICK_GAP,
    )
}

private const val TICK_GAP = 6

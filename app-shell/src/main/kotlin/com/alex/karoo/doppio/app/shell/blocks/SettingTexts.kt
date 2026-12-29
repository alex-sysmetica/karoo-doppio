package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import kotlin.math.ceil

/** The name [text] of a setting over its strip, with [gapAfter] px under it. */
internal fun settingLabel(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    id: String,
    text: String,
    gapAfter: Int,
) {
    val lines = Lines.split(text, TextStyle.LABEL, Dims.COL_W.toDouble(), ctx.measure)
    col.add(
        Text(
            id = ElementId(id),
            rect = Column.rect(Heights.text(TextStyle.LABEL, lines.size)),
            style = TextStyle.LABEL,
            lines = lines,
        ),
        gapAfter,
    )
}

/** A line of help in [TextStyle.BODY], with [gapAfter] px under it. */
internal fun settingHelp(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    id: String,
    text: StringId,
    gapAfter: Int = 0,
) {
    val lines = Lines.split(ctx.t[text], TextStyle.BODY, Dims.COL_W.toDouble(), ctx.measure)
    col.add(
        Text(
            id = ElementId(id),
            rect = Column.rect(Heights.text(TextStyle.BODY, lines.size)),
            style = TextStyle.BODY,
            lines = lines,
        ),
        gapAfter,
    )
}

/**
 * On a Style page, a strip's name `l-<key>`, as high as its lines, its help line `d-<key>` 2 px
 * under it, and 10 px under that.
 */
internal fun nameAndHelp(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    key: String,
    name: String,
    help: String,
) {
    settingLabel(col, ctx, "l-$key", name, SETTING_HELP_GAP)
    val lines = Lines.split(help, TextStyle.SUB, Dims.COL_W.toDouble(), ctx.measure)
    col.add(
        Text(
            id = ElementId("d-$key"),
            rect = Column.rect(ceil(TextStyle.SUB.pitchPx * lines.size) + 1),
            style = TextStyle.SUB,
            lines = lines,
        ),
        HELP_GAP,
    )
}

/** Between a setting's name and its help line, and between either and its strip. */
internal const val SETTING_HELP_GAP = 2
internal const val SETTING_LABEL_GAP = 6

/** Between a help line of a Style page and what is under it. */
private const val HELP_GAP = 10

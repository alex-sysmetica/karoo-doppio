package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.textPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines

/**
 * The screen `licences`: the notices file, as the app ships it, in body text. The text is as high
 * as its lines, so the page scrolls as far as the file is long. A page of text without stops.
 */
object LicencesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        textPage(ctx, ctx.t[StringIds.BAR_LICENCES]) {
            val style = TextStyle.BODY
            val lines = Lines.split(ctx.env.notices, style, Dims.COL_W.toDouble(), ctx.measure)
            add(
                Text(
                    id = ElementId("p"),
                    rect = Column.rect(Heights.bodyText(lines.size)),
                    style = style,
                    lines = lines,
                ),
            )
        }
}

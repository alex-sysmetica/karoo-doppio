package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.AppInfoGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.gen.QrMatrixGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.textPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `contrib`, Help build Doppio: Doppio is open source, a bug goes in as an issue, a fix
 * or an idea as a pull request. The Karoo has no browser, so the repository comes as a QR code to
 * scan with a phone and its short address. A page of text without stops.
 */
object ContribScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        textPage(ctx, ctx.t[StringIds.BAR_HELP_BUILD_DOPPIO]) {
            add(
                Text(
                    id = ElementId("p"),
                    rect = Column.rect(BODY_H),
                    style = TextStyle.BODY,
                    lines = Lines.split(
                        ctx.t[StringIds.CONTRIB_BODY],
                        TextStyle.BODY,
                        Dims.COL_W.toDouble(),
                        ctx.measure,
                    ),
                ),
                BODY_GAP,
            )
            add(step(ctx, 1, StringIds.CONTRIB_STEP_1), STEP_GAP)
            add(step(ctx, 2, StringIds.CONTRIB_STEP_2), STEPS_GAP)
            add(
                Qr(
                    id = ElementId("qr"),
                    rect = Column.rect(QR, x = (Dims.SCREEN_W - QR) / 2, w = QR),
                    rows = QrMatrixGen.rows,
                    spoken = Speak.image(ctx.t[StringIds.CONTRIB_QR_LABEL]),
                ),
                QR_GAP,
            )
            add(centred(ctx, "url", AppInfoGen.shortUrl), URL_GAP)
            add(centred(ctx, "foot", ctx.t[StringIds.CONTRIB_FOOTER]))
        }

    /** Step [n] of two, without a picture: its text wraps beside the number. */
    private fun step(ctx: BuildCtx, n: Int, text: StringId) = Step(
        id = ElementId("s$n"),
        rect = Column.rect(Dims.STEP_H.toDouble()),
        n = n,
        picture = null,
        lines = Lines.split(ctx.t[text], TextStyle.BODY, STEP_TEXT_W, ctx.measure),
    )

    /**
     * Small text centred across the column. A text wider than the column takes more lines: at
     * 23 px the address breaks after its last `/`.
     */
    private fun centred(ctx: BuildCtx, id: String, text: String) = Text(
        id = ElementId(id),
        rect = Column.rect(SMALL_H),
        style = TextStyle.SMALL,
        lines = Lines.split(text, TextStyle.SMALL, Dims.COL_W.toDouble(), ctx.measure),
        align = TextAlign.CENTER,
    )

    /**
     * The page from the top, each box and the gap under it. Under the steps 12 and under the
     * address 9, where the design has 20 and 14: so the page fits one screen with the address on
     * two lines of small text.
     */
    private const val BODY_H = 92.0
    private const val BODY_GAP = 16
    private const val STEP_GAP = 12
    private const val STEPS_GAP = 12
    private const val QR = 180.0
    private const val QR_GAP = 10
    private const val URL_GAP = 9
    private const val SMALL_H = 30.0

    /** A step's text without a picture: the column less the number and its gap. */
    private const val STEP_TEXT_W = 376.0
}

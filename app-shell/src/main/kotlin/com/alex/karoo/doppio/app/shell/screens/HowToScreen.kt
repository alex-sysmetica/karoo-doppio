package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.howToSteps
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The two pages that show how to add Doppio to a ride page, with the same three steps:
 *
 * - `done`, All set: the last first-run page, with its picture, the eyebrow and the heading on
 *   top. Home marks the first run done and makes Home the only entry of the stack, so ◀ there
 *   closes Doppio and never walks back through the setup.
 * - `howto`, from Home's hint card: a title bar, the heading, and a static Got it that pops.
 *   No dots and no version.
 */
object HowToScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        if (ctx.route.screen == ScreenId.DONE) done(ctx) else howTo(ctx)

    private fun done(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = null,
        next = NextPill(ctx.t[StringIds.HOME], MarkIds.HOME) { c ->
            c.editor.state { it.copy(introDone = true) }
            Outcome(reset = Route(ScreenId.HOME))
        },
        start = INTRO_NEXT,
    ) {
        put(
            Picture(
                id = ElementId("ill"),
                rect = DONE_PICTURE,
                picture = PictureIds.ALL_SET.ref(ctx.ui.style.colour),
                radius = PICTURE_RADIUS,
                animated = false,
            ),
        )
        val eyebrow = ctx.t[StringIds.DONE_EYEBROW]
        introText("step", DONE_EYEBROW, TextStyle.EYEBROW, eyebrow, Speak.text(eyebrow))
        introHeading("h", DONE_HEADING, TextStyle.H2, ctx.t[StringIds.DONE_HEADING])
        y = DONE_STEPS_Y
        howToSteps(this)
        introText("p", DONE_FOOT, TextStyle.SMALL, ctx.t[StringIds.DONE_FOOTER])
    }

    private fun howTo(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage<BuildCtx>(ctx, ctx.t[StringIds.BAR_ADD_TO_RIDE], top = HOWTO_HEADING.y.toInt()) {
            introHeading("h", HOWTO_HEADING, TextStyle.H2, ctx.t[StringIds.ADD_DOPPIO_TO_RIDE])
            y = HOWTO_STEPS_Y
            howToSteps(this)
            introText("p", HOWTO_FOOT, TextStyle.SMALL, ctx.t[StringIds.HOWTO_FOOTER])
            val word = ctx.t[StringIds.GOT_IT]
            put(
                Pill(
                    id = NEXT_PILL,
                    rect = NEXT_RECT,
                    fixed = true,
                    side = PillSide.ACTION,
                    word = word,
                    showWord = ctx.buttonText,
                    icon = MarkIds.TICK,
                    isStatic = true,
                    tone = PillTone.ACTION,
                ),
            )
            stop(
                Stop(
                    id = INTRO_NEXT,
                    element = NEXT_PILL,
                    isNext = true,
                    pill = null,
                    spoken = Speak.button(word),
                    press = { Outcome(pop = 1) },
                ),
            )
        }

    /** `done`: the picture, the eyebrow and the heading over the steps, the footer under them. */
    private val DONE_PICTURE = RectPx(24.0, 70.0, 432.0, 164.0)
    private val DONE_EYEBROW = RectPx(24.0, 244.0, 280.0, 24.0)
    private val DONE_HEADING = RectPx(24.0, 270.0, 432.0, 44.0)
    private const val DONE_STEPS_Y = 326.0
    private val DONE_FOOT = RectPx(24.0, 590.0, 340.0, 60.0)

    /** `howto`: the heading under the title bar, the steps, the footer. */
    private val HOWTO_HEADING = RectPx(24.0, 80.0, 432.0, 44.0)
    private const val HOWTO_STEPS_Y = 148.0
    private val HOWTO_FOOT = RectPx(24.0, 420.0, 432.0, 60.0)

    /** The corner radius of the picture on `done`. */
    private const val PICTURE_RADIUS = 16

    /** The static Got it pill of `howto`, where every static Next pill sits. */
    private val NEXT_PILL = ElementId("next")
    private val NEXT_RECT = RectPx(
        Dims.NEXT_X.toDouble(),
        Dims.PILL_Y.toDouble(),
        Dims.PILL.toDouble(),
        Dims.PILL.toDouble(),
    )
}

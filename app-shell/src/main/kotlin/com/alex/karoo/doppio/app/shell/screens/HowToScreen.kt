package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedHeading
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.howToSteps
import com.alex.karoo.doppio.app.shell.endSetup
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
import com.alex.karoo.doppio.ui.kit.Heights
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
            c.endSetup()
            Outcome(reset = Route(ScreenId.HOME))
        },
        start = INTRO_NEXT,
    ) {
        put(
            Picture(
                id = ElementId("ill"),
                rect = DONE_PICTURE,
                picture = PictureIds.ALL_SET.ref(ctx.ui.style.colour),
                radius = Dims.PICTURE_RADIUS,
                animated = false,
            ),
        )
        val eyebrow = ctx.t[StringIds.DONE_EYEBROW]
        fixedText("step", DONE_EYEBROW, TextStyle.EYEBROW, eyebrow, Speak.text(eyebrow))
        fixedHeading("h", DONE_HEADING, TextStyle.H2, ctx.t[StringIds.DONE_HEADING])
        y = DONE_STEPS_Y
        howToSteps(this)
        fixedText("p", DONE_FOOT.copy(y = y), TextStyle.SMALL, ctx.t[StringIds.DONE_FOOTER])
    }

    private fun howTo(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage<BuildCtx>(ctx, ctx.t[StringIds.BAR_ADD_TO_RIDE], top = HOWTO_HEADING.y.toInt()) {
            fixedHeading("h", HOWTO_HEADING, TextStyle.H2, ctx.t[StringIds.ADD_DOPPIO_TO_RIDE])
            y = HOWTO_STEPS_Y
            howToSteps(this)
            fixedText("p", HOWTO_FOOT, TextStyle.SMALL, ctx.t[StringIds.HOWTO_FOOTER])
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

    /**
     * `done`: the picture; the eyebrow, its line high, and the heading 2 px under it; the steps
     * 12 px under the heading; the footer 12 px under the steps, where the column is after them.
     */
    private val DONE_PICTURE = introRect(70.0, 164.0)
    private val DONE_EYEBROW = introRect(244.0, Heights.text(TextStyle.EYEBROW, 1), w = 280.0)
    private val DONE_HEADING = INTRO_HEADING.copy(y = DONE_EYEBROW.y + DONE_EYEBROW.h + 2)
    private val DONE_STEPS_Y = DONE_HEADING.y + DONE_HEADING.h + 12

    /** Wide enough for two lines in every language, so the page fits the screen in all. */
    private val DONE_FOOT = introRect(0.0, 60.0, w = 380.0)

    /** `howto`: the heading under the title bar, the steps, the footer. */
    private val HOWTO_HEADING = INTRO_HEADING.copy(y = 80.0)
    private const val HOWTO_STEPS_Y = 148.0
    private val HOWTO_FOOT = introRect(420.0, 60.0)

    /** The static Got it pill of `howto`, where every static Next pill sits. */
    private val NEXT_PILL = ElementId("next")
    private val NEXT_RECT = RectPx(
        Dims.NEXT_X.toDouble(),
        Dims.PILL_Y.toDouble(),
        Dims.PILL.toDouble(),
        Dims.PILL.toDouble(),
    )
}

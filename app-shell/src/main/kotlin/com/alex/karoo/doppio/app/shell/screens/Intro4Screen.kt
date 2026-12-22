package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.leaveIntroduction
import com.alex.karoo.doppio.app.shell.blocks.tourAlone
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * Introduction, page 4 of 4, More on the menu: what is still roasting, on the drafting-paper
 * panel. Two pictures, and two real fields set down on the paper like cards, each with its soft
 * shadow: WIND with its dial and GEAR RATIO with its ladder. The engine draws the dial and the
 * ladder from the demo rows' extras, and keeps both fields in Baseline; this page passes the
 * rows as they are. The construction tape runs across the panel's bottom edge.
 *
 * Next, like Skip, leaves the introduction ([leaveIntroduction]): on to the language in the first
 * run. Shown alone ([tourAlone]) the introduction ends here, and the pill is Home.
 */
object Intro4Screen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = SkipKind.INTRO,
        next = if (ctx.tourAlone) {
            NextPill(ctx.t[StringIds.HOME], MarkIds.HOME) { c -> leaveIntroduction(c) }
        } else {
            NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c -> leaveIntroduction(c) }
        },
        start = INTRO_NEXT,
    ) {
        introHeading(ctx.t[StringIds.INTRO4_HEADING])
        fixedText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO4_BODY])
        put(Panel(id = ElementId("panel"), rect = PANEL, inner = null))
        picture(ctx, "illA", ILL_A, PictureIds.MENU_A)
        card(ctx, "wind", WIND, WIND_SCALE, WIND_TURN, StringIds.INTRO4_EXAMPLE_WIND_LABEL)
        picture(ctx, "illB", ILL_B, PictureIds.MENU_B)
        card(ctx, "axs", AXS, AXS_SCALE, AXS_TURN, StringIds.INTRO4_EXAMPLE_GEARS_LABEL)
        put(
            Tape(
                id = ElementId("tape"),
                rect = TAPE,
                text = ctx.texts.upper(ctx.t[StringIds.COMING_IN_A_LATER_UPDATE]),
                angleDeg = TAPE_TURN,
            ),
        )
        fixedText("foot", FOOT, TextStyle.BODY, ctx.t[StringIds.INTRO4_FOOTER])
    }

    /** A picture of the panel, in the page's colour, with round corners. */
    private fun Column<BuildCtx>.picture(ctx: BuildCtx, id: String, rect: RectPx, pic: PictureId) {
        put(
            Picture(
                id = ElementId(id),
                rect = rect,
                picture = pic.ref(ctx.ui.style.colour),
                radius = Dims.PICTURE_RADIUS,
                animated = false,
            ),
        )
    }

    /**
     * One field set down on the paper: the demo row `intro4_<id>` with its extra and no patch, at
     * [scale], turned by [turn] degrees, with the soft shadow of a card.
     */
    private fun Column<BuildCtx>.card(
        ctx: BuildCtx,
        id: String,
        rect: RectPx,
        scale: Double,
        turn: Double,
        spoken: StringId,
    ) {
        put(
            Field(
                id = ElementId(id),
                rect = rect,
                shot = Samples.demo(ctx, DemoFieldsGen.of("intro4_$id")),
                scale = scale,
                rotationDeg = turn,
                shadow = true,
                spoken = Speak.image(ctx.t[spoken]),
            ),
        )
    }

    private val BODY = introRect(120.0, 92.0)
    private val FOOT = introRect(556.0, 64.0)

    /** The drafting-paper panel, and on it picture A at the left, picture B at the right. */
    private val PANEL = introRect(216.0, 300.0)
    private val ILL_A = RectPx(40.0, 232.0, 220.0, 140.0)
    private val ILL_B = RectPx(276.0, 326.0, 164.0, 150.0)

    /** WIND at the right, above picture B, at 62 %, turned 3° to the right. */
    private val WIND = RectPx(292.0, 232.0, 148.0, 78.0)
    private const val WIND_SCALE = 0.62
    private const val WIND_TURN = 3.0

    /** GEAR RATIO at the left, under picture A, at 80 %, turned 3° to the left. */
    private val AXS = RectPx(44.0, 388.0, 190.0, 101.0)
    private const val AXS_SCALE = 0.8
    private const val AXS_TURN = -3.0

    /** The tape across the panel's bottom edge, turned 4° to the left. */
    private val TAPE = RectPx(196.0, 498.0, 250.0, 34.0)
    private const val TAPE_TURN = -4.0
}

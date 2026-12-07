package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * Introduction, page 3 of 4, Single shots welcome: a small ride page of two doubles and two
 * single shots, all four in the rider's style.
 */
object Intro3Screen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = SkipKind.INTRO,
        next = NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.INTRO4))
        },
        start = INTRO_NEXT,
    ) {
        introHeading("h", HEADING, TextStyle.H2, ctx.t[StringIds.INTRO3_HEADING])
        introText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO3_BODY])
        row(ctx, "r1", R1, StringIds.INTRO3_EXAMPLE_TOP_LABEL)
        row(ctx, "r2", R2, StringIds.INTRO3_EXAMPLE_BOTTOM_LABEL)
        introText("foot", FOOT, TextStyle.BODY, ctx.t[StringIds.INTRO3_FOOTER])
    }

    /** One row of the ride page: the demo rows `intro3_<id>_a` and `_b` side by side. */
    private fun Column<BuildCtx>.row(ctx: BuildCtx, id: String, rect: RectPx, spoken: StringId) {
        put(
            FieldPair(
                id = ElementId(id),
                rect = rect,
                a = Samples.demo(ctx, DemoFieldsGen.of("intro3_${id}_a")),
                b = Samples.demo(ctx, DemoFieldsGen.of("intro3_${id}_b")),
                scale = SCALE,
                pad = PAD,
                spoken = Speak.image(ctx.t[spoken]),
            ),
        )
    }

    private val HEADING = RectPx(24.0, 72.0, 432.0, 44.0)
    private val BODY = RectPx(24.0, 120.0, 432.0, 92.0)
    private val FOOT = RectPx(24.0, 494.0, 432.0, 64.0)

    /** The two rows of the ride page, across the screen. */
    private val R1 = RectPx(0.0, 224.0, 480.0, 120.0)
    private val R2 = RectPx(0.0, 356.0, 480.0, 120.0)

    /** The fields are laid out at the preview cell and drawn at 95 %, 12 px from each edge. */
    private const val SCALE = 0.95
    private const val PAD = 12
}

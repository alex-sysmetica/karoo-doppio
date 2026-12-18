package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_PAIR_H
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.examplePair
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column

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
        introHeading(ctx.t[StringIds.INTRO3_HEADING])
        fixedText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO3_BODY])
        row(ctx, "r1", R1_Y, StringIds.INTRO3_EXAMPLE_TOP_LABEL)
        row(ctx, "r2", R2_Y, StringIds.INTRO3_EXAMPLE_BOTTOM_LABEL)
        fixedText("foot", FOOT, TextStyle.BODY, ctx.t[StringIds.INTRO3_FOOTER])
    }

    /**
     * One row of the ride page at [y]: the demo rows `intro3_<id>_a` and `_b` side by side, an
     * [examplePair].
     */
    private fun Column<BuildCtx>.row(ctx: BuildCtx, id: String, y: Double, spoken: StringId) {
        examplePair(
            a = Samples.demo(ctx, DemoFieldsGen.of("intro3_${id}_a")),
            b = Samples.demo(ctx, DemoFieldsGen.of("intro3_${id}_b")),
            spoken = ctx.t[spoken],
            id = id,
            y = y,
        )
    }

    private val BODY = introRect(120.0, 92.0)
    private val FOOT = introRect(494.0, 64.0)

    /** The tops of the two rows of the ride page: the second 12 px under the first. */
    private const val R1_Y = 224.0
    private const val R2_Y = R1_Y + EXAMPLE_PAIR_H + 12
}

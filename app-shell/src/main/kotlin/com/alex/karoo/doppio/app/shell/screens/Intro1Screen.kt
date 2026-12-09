package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * Introduction, page 1 of 4, A double shot of data: the two layouts side by side on a diagonal,
 * Baseline above with its callout to the right, Header below with its callout to the left.
 *
 * The two examples pin the keys the design draws them with: the layout, the icon order (Header
 * reads none), the side and the line, the Secondary size, Shorten, and Same for all for Baseline
 * (Header is always Per field, KE-105). So a rider's Main size, Secondary size or Long names
 * never reaches this page. Highlight and the colour follow
 * the rider, and so does every key the patches leave out: Secondary font, the zone keys, Mark
 * place and Lap avg bar.
 */
object Intro1Screen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = SkipKind.INTRO,
        next = NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.INTRO2))
        },
        start = INTRO_NEXT,
    ) {
        introHeading("h", INTRO_HEADING, TextStyle.H2, ctx.t[StringIds.INTRO1_HEADING])
        introText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO1_BODY])
        example(ctx, "fa", FA, BASELINE, StringIds.INTRO1_EXAMPLE_BASELINE_LABEL)
        callout(
            ctx, "ca", CA, ArrowDir.LEFT,
            StringIds.BASELINE, StringIds.INTRO1_BASELINE_SUB, StringIds.INTRO1_BASELINE_LABEL,
        )
        example(ctx, "fb", FB, HEADER, StringIds.INTRO1_EXAMPLE_HEADER_LABEL)
        callout(
            ctx, "cb", CB, ArrowDir.RIGHT,
            StringIds.HEADER, StringIds.INTRO1_HEADER_SUB, StringIds.INTRO1_HEADER_LABEL,
        )
        introText("foot", FOOT, TextStyle.BODY, ctx.t[StringIds.INTRO1_FOOTER])
    }

    /** One example field of the demo row `intro1_<id>`, its [patch] on the rider's style. */
    private fun Column<BuildCtx>.example(
        ctx: BuildCtx,
        id: String,
        rect: RectPx,
        patch: StylePatch,
        spoken: StringId,
    ) {
        put(
            Field(
                id = ElementId(id),
                rect = rect,
                shot = Samples.demo(ctx, DemoFieldsGen.of("intro1_$id"), patch),
                scale = INTRO_EXAMPLE_SCALE,
                rotationDeg = 0.0,
                spoken = Speak.image(ctx.t[spoken]),
            ),
        )
    }

    /**
     * A callout: the [arrow] towards its example, the layout's name [title] and the [sub] split
     * in the room beside the arrow. It is as high as its lines need ([Heights.callout]), on the
     * middle of the design's [rect], which is the middle of its example.
     */
    private fun Column<BuildCtx>.callout(
        ctx: BuildCtx,
        id: String,
        rect: RectPx,
        arrow: ArrowDir,
        title: StringId,
        sub: StringId,
        spoken: StringId,
    ) {
        val lines = Lines.split(ctx.t[sub], TextStyle.SMALL, rect.w - ARROW_ROOM, ctx.measure)
        val h = Heights.callout(lines.size)
        put(
            Callout(
                id = ElementId(id),
                rect = rect.copy(y = rect.y + (rect.h - h) / 2, h = h),
                arrow = arrow,
                title = ctx.t[title],
                sub = lines,
                spoken = Speak.text(ctx.t[spoken]),
            ),
        )
    }

    private val BODY = introRect(120.0, 64.0)
    private val FOOT = introRect(476.0, 64.0)

    /**
     * The two examples on a diagonal, each with its callout beside it: a callout of 80 has its
     * example's middle.
     */
    private val FA = RectPx(12.0, 200.0, 226.0, 120.0)
    private val CA = RectPx(254.0, 220.0, 202.0, 80.0)
    private val FB = RectPx(242.0, 336.0, 226.0, 120.0)
    private val CB = introRect(356.0, 80.0, w = 206.0)

    /**
     * What a callout's arrow takes of its width: the design's arrow sign, 36.09375 px wide, and
     * the 10 px between it and the texts. The sub breaks in the rest.
     */
    private const val ARROW_ROOM = 36.09375 + 10

    /**
     * The design names a layout for both examples, and the side and the line for Header. Every
     * other key draws at the design's default, pinned here so the rider's choice stays out: main
     * icon first, right (the only side, KE-99), below, Secondary size 4 of the earlier sizes
     * 1 … 6 (at its nearest step), Shorten, and for Baseline Same for all. Header reads no icon
     * order and no Main size: it is always Per field (KE-105).
     */
    private val BASELINE = StylePatch(
        layout = Layout.BASELINE,
        iconOrder = IconOrder.MAIN_FIRST,
        secondarySize = SecondarySize.PLUS_2,
        secondarySide = Side.RIGHT,
        secondaryLine = Line.BELOW,
        longNames = LongNames.SHORTEN,
        mainSize = MainSize.SAME,
    )
    private val HEADER = StylePatch(
        layout = Layout.HEADER,
        secondarySize = SecondarySize.PLUS_2,
        secondarySide = Side.RIGHT,
        secondaryLine = Line.BELOW,
        longNames = LongNames.SHORTEN,
    )
}

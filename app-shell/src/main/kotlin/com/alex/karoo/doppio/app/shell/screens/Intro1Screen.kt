package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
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
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * Introduction, page 1 of 4, A double shot of data: the two layouts side by side on a diagonal,
 * Baseline above with its callout to the right, Header below with its callout to the left.
 *
 * The two examples draw a new rider's fields: every key of the style at its default, whatever the
 * rider has set, so the first picture of Doppio is the field a new rider gets. Only Highlight and
 * the colour follow the rider.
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
        introHeading(ctx.t[StringIds.INTRO1_HEADING])
        fixedText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO1_BODY])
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
        fixedText("foot", FOOT, TextStyle.BODY, ctx.t[StringIds.INTRO1_FOOTER])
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
                scale = Dims.EXAMPLE_SCALE,
                rotationDeg = 0.0,
                spoken = Speak.image(ctx.t[spoken]),
            ),
        )
    }

    /**
     * A callout: the [arrow] towards its example, the layout's name [title] and the [sub] split
     * in the room beside the arrow, [Callout.textRoom], the room `CalloutView` draws them in. It
     * is as high as its lines need ([Heights.callout]), on the middle of the design's [rect],
     * which is the middle of its example.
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
        val room = Callout.textRoom(rect.w)
        val lines = Lines.split(ctx.t[sub], TextStyle.SMALL, room, ctx.measure)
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
     * An example of [layout] in a new rider's style: every key of the defaults of [StyleSettings]
     * but Highlight and the colour, so a changed default changes this page too. A key that the
     * layout does not read is left to `FieldAssembler.style`.
     */
    private fun fresh(layout: Layout): StylePatch = with(StyleSettings()) {
        StylePatch(
            layout = layout,
            iconOrder = iconOrder,
            secondarySize = secondarySize,
            secondaryFont = secondaryFont,
            secondaryLine = secondaryLine,
            longNames = longNames,
            mainSize = mainSize,
            zoneColours = zoneColours,
            zoneTint = zoneTint,
            lapAvgBar = lapAvgBar,
            mainTone = mainTone,
            mainBold = mainBold,
            secondBold = secondBold,
            headerLapAvgBar = headerLapAvgBar,
            zoneLook = zoneLook,
            zoneNumber = zoneNumber,
            averageBar = averageBar,
            over1000 = over1000,
            lastZones = lastZones,
            barOneColour = barOneColour,
            zoneMain = zoneMain,
        )
    }

    private val BASELINE = fresh(Layout.BASELINE)
    private val HEADER = fresh(Layout.HEADER)
}

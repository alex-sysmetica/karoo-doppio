package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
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
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * Introduction, page 2 of 4, House blends, or your own: two example cards, a house blend in the
 * rider's style and the empty cup of a field of one's own. The cards are no stops.
 */
object Intro2Screen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = SkipKind.INTRO,
        next = NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.INTRO3))
        },
        start = INTRO_NEXT,
    ) {
        introHeading("h", HEADING, TextStyle.H2, ctx.t[StringIds.INTRO2_HEADING])
        introText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO2_BODY])
        card(
            ctx, "c1", C1, Samples.demo(ctx, DemoFieldsGen.of("intro2_c1")),
            StringIds.TILE_HOUSE_BLEND, StringIds.INTRO2_HOUSE_BLEND_SUB,
            StringIds.INTRO2_EXAMPLE_HOUSE_BLEND_LABEL,
        )
        card(
            ctx, "c2", C2, Samples.emptyCup(ctx),
            StringIds.TILE_YOUR_OWN, StringIds.INTRO2_YOUR_OWN_SUB,
            StringIds.INTRO2_EXAMPLE_YOUR_OWN_LABEL,
        )
        introText("foot", FOOT, TextStyle.BODY, ctx.t[StringIds.INTRO2_FOOTER])
    }

    /**
     * One example card: the field with the [title] and the [sub] beside it. The titles are the
     * tile's own words, shorter where a language needs them, not the row's.
     */
    private fun Column<BuildCtx>.card(
        ctx: BuildCtx,
        id: String,
        rect: RectPx,
        field: FieldShot,
        title: StringId,
        sub: StringId,
        spoken: StringId,
    ) {
        put(
            FieldCard(
                id = ElementId(id),
                rect = rect,
                field = field,
                title = Lines.split(ctx.t[title], TextStyle.TITLE, TEXT_W, ctx.measure),
                sub = Lines.split(ctx.t[sub], TextStyle.SUB, TEXT_W, ctx.measure),
                chevron = false,
                previewW = PREVIEW_W,
                selected = false,
                spoken = Speak.image(ctx.t[spoken]),
            ),
        )
    }

    private val HEADING = RectPx(24.0, 72.0, 432.0, 44.0)
    private val BODY = RectPx(24.0, 120.0, 432.0, 92.0)
    private val FOOT = RectPx(24.0, 514.0, 432.0, 64.0)

    /** The two example cards. */
    private val C1 = RectPx(24.0, 224.0, 432.0, 128.0)
    private val C2 = RectPx(24.0, 368.0, 432.0, 128.0)

    /** The width of a card's field preview. */
    private const val PREVIEW_W = 190

    /**
     * Where a card's texts break: its width less the 2 px border and the 14 px padding at each
     * side, the preview and the 16 px gap after it.
     */
    private const val TEXT_W = 432.0 - 2 * (2 + 14) - PREVIEW_W - 16
}

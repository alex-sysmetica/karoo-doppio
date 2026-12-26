package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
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
 * Introduction, page 2 of 4, House blends, or your own: two example cards, a house blend in the
 * rider's style and the empty cup of a field of one's own. The cards are no stops. Both are as
 * high as the taller one's lines need ([Heights.tile]), and what is under them moves down.
 *
 * The house blend is what is left to climb with To top, the climb blend chosen for the page
 * (KE-104): more house blends are about climbs than any other ride. Its field is the one Blends
 * draws. The tag Auto-switch comes later, on Blends: here it is neither drawn nor said.
 */
object Intro2Screen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val texts = listOf(
            StringIds.TILE_HOUSE_BLEND to StringIds.INTRO2_HOUSE_BLEND_SUB,
            StringIds.TILE_YOUR_OWN to StringIds.INTRO2_YOUR_OWN_SUB,
        ).map { (title, sub) ->
            Lines.split(ctx.t[title], TextStyle.TITLE, TEXT_W, ctx.measure) to
                Lines.split(ctx.t[sub], TextStyle.SUB, TEXT_W, ctx.measure)
        }
        val tileH = texts.maxOf { (title, sub) -> Heights.tile(title.size, sub.size) }
        val c1 = introRect(C1_Y, tileH)
        val c2 = introRect(c1.y + tileH + CARD_GAP, tileH)
        return firstRunPage(
            ctx,
            skip = SkipKind.INTRO,
            next = NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
                Outcome(go = Route(ScreenId.INTRO3))
            },
            start = INTRO_NEXT,
        ) {
            introHeading(ctx.t[StringIds.INTRO2_HEADING])
            fixedText("p", BODY, TextStyle.BODY, ctx.t[StringIds.INTRO2_BODY])
            val blend = houseBlend(ctx)
            card("c1", c1, Samples.ofBlend(ctx, blend), texts[0], said(ctx, blend))
            card(
                "c2", c2, Samples.emptyCup(ctx), texts[1],
                ctx.t[StringIds.INTRO2_EXAMPLE_YOUR_OWN_LABEL],
            )
            fixedText(
                "foot",
                introRect(c2.y + tileH + FOOT_GAP, FOOT_H),
                TextStyle.BODY,
                ctx.t[StringIds.INTRO2_FOOTER],
            )
        }
    }

    /**
     * One example card: the field with its title and second lines beside it, [texts], split. The
     * titles are the tile's own words, shorter where a language needs them, not the row's.
     */
    private fun Column<BuildCtx>.card(
        id: String,
        rect: RectPx,
        field: FieldShot,
        texts: Pair<List<String>, List<String>>,
        spoken: String,
    ) {
        put(
            FieldCard(
                id = ElementId(id),
                rect = rect,
                field = field,
                title = texts.first,
                sub = texts.second,
                chevron = false,
                previewW = PREVIEW_W,
                selected = false,
                spoken = Speak.image(spoken),
            ),
        )
    }

    /**
     * The example house blend: what is left to climb with To top; the first blend offered should a
     * catalogue no longer offer it, so the first run never stops here.
     */
    private fun houseBlend(ctx: BuildCtx): HouseBlend =
        ctx.catalogue.blendOf(ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.DISTANCE_TO_TOP)
            ?: ctx.catalogue.blends.first()

    /**
     * What the house blend's card says: its tile's title, then the blend's two names and its line,
     * without the word of the tag it does not have.
     */
    private fun said(ctx: BuildCtx, blend: HouseBlend): String {
        val main = nameOf(ctx, blend.main)
        val second = nameOf(ctx, blend.second)
        val blendSaid = ctx.t.format(StringIds.BLENDS_CARD_LABEL, main, second, ctx.t[blend.line])
        return ctx.texts.joinComma(ctx.t[StringIds.TILE_HOUSE_BLEND], blendSaid)
    }

    private fun nameOf(ctx: BuildCtx, id: ValueId): String =
        ctx.valueNames[checkNotNull(ctx.catalogue.byId(id)) { "no value ${id.value}" }.name]

    private val BODY = introRect(120.0, 92.0)

    /**
     * The two example cards from y 224, 16 px apart, and the footer 18 px under them: at 368 and
     * 514 while the cards are 128 high.
     */
    private const val C1_Y = 224.0
    private const val CARD_GAP = 16.0
    private const val FOOT_GAP = 18.0
    private const val FOOT_H = 64.0

    /** The width of a card's field preview. */
    private const val PREVIEW_W = 190

    /**
     * Where a card's texts break: its width less the 2 px border and the 14 px padding at each
     * side, the preview and the 16 px gap after it.
     */
    private const val TEXT_W = Dims.COL_W - 2.0 * (2 + 14) - PREVIEW_W - 16
}

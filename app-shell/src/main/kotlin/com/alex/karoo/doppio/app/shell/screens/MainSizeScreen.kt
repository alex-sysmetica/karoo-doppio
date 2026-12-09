package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.asksLongNames
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.segWidths
import kotlin.math.floor

/**
 * The screen `setupSize`, Main size, after Which cup is yours? (owner, 2026-12-09, KE-105): two
 * cards, Per field (the default) and Same for all, each with the same two example fields as its
 * pick draws them, a narrow main beside a wide one ([distance]), and under them a trial strip,
 * Bold main value: Off to +3.
 *
 * A pick applies Main size at once and moves the focus to Next, which goes on to `setup2` for a
 * Baseline style, else to `setupZones`. The strip is a trial of the look: it is kept in the page's
 * view state only; the cards' previews show it, and no field on the ride reads it.
 * English only until the page is settled.
 */
object MainSizeScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
            val longNames = asksLongNames(c.ui.style)
            Outcome(go = Route(if (longNames) ScreenId.SETUP2 else ScreenId.SETUP_ZONES))
        }
        return firstRunPage(ctx, SkipKind.SETUP, next, start = null) {
            heading(Trial.HEADING)
            y = grownText("desc", Trial.DESC, DESC) + GRID_GAP
            cards(this, ctx)
            boldWeight(this, ctx)
        }
    }

    /** The two cards, one under the other, 12 px from the screen's edges. */
    private fun cards(col: Column<BuildCtx>, ctx: BuildCtx) {
        val current = ctx.ui.style.mainSize
        // The trial strip shows its look in the cards' previews ([FieldShot.mainWeight]).
        val weight = weightOf(ctx)
        // Per field first, the default (owner, 2026-12-09, KE-105).
        val options = listOf(
            MainSize.PER_FIELD to StringIds.PER_FIELD,
            MainSize.SAME to StringIds.SAME_FOR_ALL,
        )
        val scale = floor((CARD_W - 2 * INSIDE - FIELD_GAP) / 2 / PREVIEW_W * 100).div(100)
            .coerceAtMost(MAX_SCALE)
        val h = FieldOptionCard.byNameHeight(scale, 1, FIELDS_TOP)
        options.forEachIndexed { k, (value, caption) ->
            val words = Lines.split(ctx.t[caption], TextStyle.CAPTION, CAPTION_W, ctx.measure)
            val id = ElementId("ms-$k")
            val selected = value == current
            val patch = StylePatch(mainSize = value)
            col.add(
                FieldOptionCard(
                    id = id,
                    rect = RectPx(EDGE, 0.0, CARD_W, h),
                    fields = listOf(
                        Samples.demo(ctx, DemoFieldsGen.of(DEMOS.getValue(value)), patch),
                        Samples.demo(ctx, distance(ctx), patch),
                    ).map { it.copy(mainWeight = weight) },
                    caption = words,
                    tickAt = TickAt.BY_NAME,
                    selected = selected,
                    scale = scale,
                    fieldsTop = FIELDS_TOP,
                ),
                CARD_GAP,
            )
            col.stop(
                Stop(
                    id = StopId(id.id),
                    element = id,
                    pill = if (selected) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        ctx.t[caption],
                        selected,
                        ctx.texts.positionOption(k + 1, options.size),
                    ),
                    press = { c ->
                        c.editor.style { it.copy(mainSize = value) }
                        Outcome(focus = NEXT)
                    },
                ),
            )
        }
        col.start = StopId("ms-${maxOf(0, options.indexOfFirst { it.first == current })}")
    }

    /**
     * The second example: a main wider than the first's, which still leaves room for its second
     * value, so that Per field draws the two mains at two sizes and Same for all at one (owner,
     * 2026-12-09, KE-105): DISTANCE 128.4 over 45.6 to the destination, in the catalogue's own
     * names and icons.
     */
    private fun distance(ctx: BuildCtx): DemoField {
        val main = requireNotNull(ctx.catalogue.byId(ValueIds.DISTANCE))
        val second = requireNotNull(ctx.catalogue.byId(ValueIds.DISTANCE_TO_DESTINATION))
        return DemoField(
            label = main.fieldName, main = main.id, second = second.id, icons = main.icons,
            secondIcon = second.secondIcon ?: second.icons.firstOrNull(),
            mainText = WIDE_MAIN, secondText = WIDE_SECOND, zone = null, extra = null,
        )
    }

    /**
     * Bold main value, a trial: how much heavier the cards' previews paint their main values,
     * Off or +1 to +3 ([FieldShot.mainWeight]), kept in the page's view state; no field on the
     * ride reads it. Its name over a segmented strip as wide as the cards.
     */
    private fun boldWeight(col: Column<BuildCtx>, ctx: BuildCtx) {
        val current = weightOf(ctx)
        col.y += WEIGHT_ABOVE - CARD_GAP
        val name = Lines.split(Trial.BOLD, TextStyle.TITLE, CARD_W - 2 * NAME_IN, ctx.measure)
        col.add(
            Text(
                ElementId("boldName"),
                RectPx(EDGE + NAME_IN, 0.0, CARD_W - 2 * NAME_IN, TextStyle.TITLE.pitchPx),
                style = TextStyle.TITLE,
                lines = name,
            ),
            NAME_GAP,
        )
        val id = ElementId("bold")
        val room = CARD_W - 2.0 * Dims.SEG_INSET - Dims.SEG_GAP * (WEIGHTS.size - 1)
        col.add(
            Segmented(
                id = id,
                rect = Column.rect(Dims.SEG_H.toDouble(), x = EDGE, w = CARD_W),
                options = WEIGHTS,
                selected = current,
                widths = segWidths(WEIGHTS, room, ctx.measure),
            ),
        )
        WEIGHTS.forEachIndexed { k, word ->
            val selected = k == current
            col.stop(
                Stop(
                    id = StopId("bold-$k"),
                    element = id,
                    pill = if (selected) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        word,
                        selected,
                        ctx.texts.positionOptionIn(k + 1, WEIGHTS.size, Trial.BOLD),
                    ),
                    press = { c ->
                        val folded = c.view.folded.filterNot { it.startsWith(BOLD) }.toSet()
                        val picked = if (k == 0) folded else folded + "$BOLD$k"
                        Outcome(view = c.view.copy(folded = picked))
                    },
                ),
            )
        }
    }

    /** The weight picked on the trial strip, 0 for Off. */
    private fun weightOf(ctx: BuildCtx): Int = ctx.view.folded
        .firstOrNull { it.startsWith(BOLD) }
        ?.removePrefix(BOLD)?.toIntOrNull() ?: 0

    /** The page's words, English only while the page is a trial. */
    private object Trial {
        const val HEADING = "One size for all?"
        const val DESC = "Keep every main value one size, or fill each field to the brim."
        const val BOLD = "Bold main value"
    }

    /** The first example of each pick: Style's own Main size cards'. */
    private val DEMOS = mapOf(MainSize.SAME to "style_ms-0_a", MainSize.PER_FIELD to "style_ms-1_a")

    /** The wide example's distances. */
    private const val WIDE_MAIN = "128.4"
    private const val WIDE_SECOND = "45.6"

    /** The trial switch's key in the page's view state. */
    private const val BOLD = "trial-bold-main-"

    /** The trial strip's weights: Off, then each a little heavier. */
    private val WEIGHTS = listOf("Off", "+1", "+2", "+3")

    /** Cards 12 px from the edges, 8 px apart, their fields 8 px under the top, 80 % at most. */
    private const val EDGE = 12.0
    private const val CARD_W = Dims.SCREEN_W - 2 * EDGE
    private const val CARD_GAP = 8
    private const val INSIDE = 12.0
    private const val FIELD_GAP = 6.0
    private const val FIELDS_TOP = 8.0
    private const val MAX_SCALE = 0.8
    private const val PREVIEW_W = PreviewCell.W.toDouble()
    private const val CAPTION_W = CARD_W - 54

    /** The cards 6 px under the line under the heading; the switch 12 px under the cards. */
    private const val GRID_GAP = 6.0
    private const val WEIGHT_ABOVE = 14
    private const val NAME_IN = 12.0
    private const val NAME_GAP = 6
}

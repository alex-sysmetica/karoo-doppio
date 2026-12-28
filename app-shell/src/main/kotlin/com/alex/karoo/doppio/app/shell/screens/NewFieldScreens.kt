package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.newFieldPage
import com.alex.karoo.doppio.app.shell.blocks.note
import com.alex.karoo.doppio.app.shell.blocks.onPaper
import com.alex.karoo.doppio.app.shell.blocks.paper
import com.alex.karoo.doppio.app.shell.blocks.segmented
import com.alex.karoo.doppio.app.shell.blocks.showing
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

// The five of the UpdatePages that show the fields of 1.1.0 (KE-214). Every example is a real field
// in the rider's own style, and none of them stores anything. Every field has an id of its own: the
// view of an id lives on from page to page, with the ride it is on.

/**
 * The screen `switchNew`: values that switch by themselves (KE-184). Two pairs of fields with the
 * arrows of the tag between them, what the field shows before and after, and the tag to look for.
 */
object NewSwitchScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.SWITCH_NEW_HEADING, StringIds.SWITCH_NEW_BODY) {
            val paper = paper(PAPER_H)
            PAIRS.forEachIndexed { row, (before, after) ->
                val top = PAD + row * ROW
                field(ctx, paper, "f$row-a", before, PAD, top)
                put(
                    MarkText(
                        id = ElementId("swap$row"),
                        rect = RectPx(paper.x + ARROWS_X, paper.y + top, ARROWS_W, FIELD_H),
                        mark = MarkIds.AUTO_SWITCH,
                        look = MarkLook.ALONE,
                    ),
                )
                field(ctx, paper, "f$row-b", after, ARROWS_X + ARROWS_W, top)
            }
            y = paper.y + paper.h + UNDER_PAPER
            note("note", ctx.t[StringIds.SWITCH_NEW_NOTE], gapAfter = 6)
            val word = ctx.t[StringIds.AUTO_SWITCH]
            val w = Tag.width(ctx.measure.width(word, Tag.STYLE))
            add(
                MarkText(
                    id = ElementId("tag"),
                    rect = Column.rect(Tag.H, w = w),
                    mark = MarkIds.AUTO_SWITCH,
                    look = MarkLook.TAG,
                    lines = listOf(word),
                ),
            )
        }

    private fun Column<BuildCtx>.field(
        ctx: BuildCtx, paper: RectPx, id: String, value: ValueId, x: Double, y: Double,
    ) {
        val config = FieldConfig(main = value)
        val shot = Samples.ofPair(ctx, config)
        onPaper(paper, id, shot, x, y, FIELD_W, exampleLabel(ctx, shot, config))
    }

    private val PAIRS = listOf(
        ValueIds.ELEVATION_REMAINING to ValueIds.DESCENT_REMAINING,
        ValueIds.SUNSET to ValueIds.SUNRISE,
    )

    /** Two fields and the arrows between them: `18 + 172 + 52 + 172 + 18`. */
    private const val PAD = 18.0
    private const val FIELD_W = 172.0
    private const val FIELD_H = 91.0
    private const val ARROWS_X = PAD + FIELD_W
    private const val ARROWS_W = 52.0
    private const val ROW = FIELD_H + 18
    private const val PAPER_H = 2 * PAD + ROW + FIELD_H
}

/**
 * The screen `specialsNew`: the specialty fields and their three kinds, each as its card in the app
 * shows it, as wide as a card of a list. They are no stops.
 */
object NewSpecialsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.SPECIALS_NEW_HEADING, StringIds.SPECIALS_NEW_BODY) {
            y -= CARDS_UP
            card(ctx, SpecialIds.HEART_RATE, StringIds.SPECIAL_ZONE_SUB)
            card(ctx, SpecialIds.POWER, StringIds.SPECIAL_ZONE_SUB)
            card(ctx, SpecialIds.TRIO, StringIds.TRIO_SUB)
            y += UNDER_CARDS - CARD_GAP
            note("note", ctx.t[StringIds.SPECIALS_NEW_NOTE])
        }

    private fun Column<BuildCtx>.card(ctx: BuildCtx, kind: SpecialId, line: StringId) {
        val name = Specialty.title(ctx, kind)
        val title = Lines.split(name, TextStyle.TITLE, TEXT_W, ctx.measure)
        val sub = Lines.split(ctx.t[line], TextStyle.SUB, TEXT_W, ctx.measure)
        val config = if (kind == SpecialIds.TRIO) TRIO else Specialty.fresh(kind)
        val h = maxOf(CARD_H, Heights.block(title.size, sub.size) + 2 * CARD_PAD)
        add(
            FieldCard(
                id = ElementId("c-${kind.value}"),
                rect = Column.listRect(h),
                field = Samples.ofList(ctx, EXAMPLE, config),
                title = title,
                sub = sub,
                chevron = false,
                previewW = FieldCard.LIST_PREVIEW_W,
                selected = false,
                spoken = Speak.image(ctx.texts.joinPeriod(name, ctx.t[line])),
            ),
            CARD_GAP,
        )
    }

    /** A card as high as its field and 8 px round it, or as its lines need. */
    private const val CARD_H = 108.0
    private const val CARD_PAD = 8.0
    private const val CARD_GAP = 8
    private const val CARDS_UP = 4
    private const val UNDER_CARDS = 10

    /** The width less the padding at each side, the preview and the 16 px after it. */
    private const val TEXT_W =
        Dims.LIST_W - 2.0 * Dims.LIST_PAD - FieldCard.LIST_PREVIEW_W - 16
}

/**
 * The screen `heartRateNew`: the specialty field Heart rate across the page and at half its width,
 * on a ride through all its zones while examples may move.
 */
object NewHeartRateScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.HEART_RATE, StringIds.HEART_RATE_NEW_BODY) {
            val config = Specialty.fresh(SpecialIds.HEART_RATE)
            val example = ctx.showing(config)
            val shot = Samples.ofSpecial(example, EXAMPLE)
            val said = exampleLabel(ctx, shot, config.cards.first())
            val loop = Samples.ride(example, EXAMPLE)
            val paper = paper(ZONE_PAPER_H)
            val wide = shot.copy(cellKey = SpecialCell.KEY)
            onPaper(paper, "hr-wide", wide, WIDE_X, WIDE_Y, WIDE_W, said, loop)
            onPaper(paper, "hr-half", shot, HALF_X, HALF_Y, HALF_W, said, loop)
            y = paper.y + paper.h + UNDER_PAPER
            note("note", ctx.t[StringIds.HEART_RATE_NEW_NOTE])
        }

    private const val HALF_W = 200.0
    private const val HALF_X = (Dims.COL_W - HALF_W) / 2
    private const val HALF_Y = 172.0
}

/**
 * The screen `powerNew`: the specialty field Power, and the switch it has on its page, for the
 * power of now or its average over 3 or 10 seconds. The switch works on the example alone.
 */
object NewPowerScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.POWER, StringIds.POWER_NEW_BODY) {
            val picked = ctx.view.example?.toIntOrNull()
                ?.takeIf { it in ZoneFields.POWERS.indices } ?: SPAN_3S
            val config = Specialty.fresh(SpecialIds.POWER)
                .withCard(0) { it.copy(main = ZoneFields.POWERS[picked]) }
            val example = ctx.showing(config)
            val shot = Samples.ofSpecial(example, EXAMPLE).copy(cellKey = SpecialCell.KEY)
            val said = exampleLabel(ctx, shot, config.cards.first())
            val paper = paper(ZONE_PAPER_H)
            onPaper(
                paper, "pw-wide", shot, WIDE_X, WIDE_Y, WIDE_W, said,
                loop = Samples.ride(example, EXAMPLE),
            )
            span(ctx, paper, picked)
            y = paper.y + paper.h + UNDER_PAPER
            note("note", ctx.t[StringIds.SPECIAL_POWER_HELP])
        }

    /** The strip `seg-pw` with a stop for each of its words. */
    private fun Column<BuildCtx>.span(ctx: BuildCtx, paper: RectPx, picked: Int) {
        val box = ElementId("seg-$KEY")
        val words = Specialty.powerWords(ctx)
        val rect = RectPx(
            paper.x + STRIP_PAD, paper.y + STRIP_Y, paper.w - 2 * STRIP_PAD, Dims.SEG_H.toDouble(),
        )
        put(segmented(ctx, box, rect, words, picked))
        words.forEachIndexed { k, word ->
            val on = k == picked
            val at = ctx.texts.positionOptionIn(k + 1, words.size, ctx.t[StringIds.POWER])
            stop(
                Stop(
                    id = StopId("$KEY-$k"),
                    element = box,
                    pill = if (on) null else PillWord.SELECT,
                    spoken = Speak.option(ctx, word, on, at),
                    press = { c -> Outcome(view = c.view.copy(example = "$k")) },
                ),
            )
        }
    }

    private const val KEY = "pw"
    private const val SPAN_3S = 1
    private const val STRIP_PAD = 12.0
    private const val STRIP_Y = 192.0
}

/**
 * The screen `trioNew`, the last of the pages: a Trio with heart rate, speed and power, two values
 * on each card. Its pill goes Home.
 */
object NewTrioScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = newFieldPage(
        ctx, StringIds.TRIO, StringIds.TRIO_NEW_BODY, skip = UpdatePages.after(ctx) != null,
    ) {
        val paper = paper(PAPER_H)
        val said = exampleLabel(ctx.showing(TRIO), EXAMPLE)
        onPaper(
            paper, "trio-wide", Samples.special(ctx, EXAMPLE, TRIO), WIDE_X, FIELD_Y, WIDE_W, said,
        )
        y = paper.y + paper.h + UNDER_PAPER
        note("note", ctx.t[StringIds.TRIO_NEW_NOTE])
    }

    private const val PAPER_H = 210.0
    private const val FIELD_Y = 43.0
}

/** The Trio of the examples: speed in the middle, a zone at each side of it. */
private val TRIO = SpecialConfig(
    kind = SpecialIds.TRIO,
    cards = listOf(
        FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE),
        FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED),
        FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.POWER_ZONE),
    ),
)

/** The paper of Heart rate and of Power, and the full-width field on every paper. */
private const val ZONE_PAPER_H = 300.0
private const val WIDE_X = 16.0
private const val WIDE_Y = 30.0
private const val WIDE_W = 400.0
private const val UNDER_PAPER = 16

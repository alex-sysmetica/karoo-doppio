package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.largeZoneBar
import com.alex.karoo.doppio.app.shell.blocks.newFieldPage
import com.alex.karoo.doppio.app.shell.blocks.note
import com.alex.karoo.doppio.app.shell.blocks.onPaper
import com.alex.karoo.doppio.app.shell.blocks.paper
import com.alex.karoo.doppio.app.shell.blocks.showing
import com.alex.karoo.doppio.app.shell.blocks.zoneBarSettings
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

// The five of the UpdatePages that show the fields of 1.1.0 (KE-214). Their examples are real
// fields in the rider's own style, but for the one that stands out on `customNew`. None of them
// stores anything but a pick on the page about the zone bar. Every field has an id of its own: the
// view of an id lives on from page to page.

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
            tag(MarkIds.AUTO_SWITCH, ctx.t[StringIds.AUTO_SWITCH]) { w ->
                Column.rect(Tag.H, w = w).copy(y = y)
            }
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
 * The screen `customNew`: a style of its own for one field (KE-199). Four fields, three in the
 * rider's style and one in the other layout and another colour, with the tag that says so.
 */
object NewCustomStyleScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.CUSTOM_NEW_HEADING, StringIds.CUSTOM_NEW_BODY) {
            val own = ownStyle(ctx.ui.style)
            val paper = paper(PAPER_H)
            FIELDS.forEachIndexed { i, config ->
                val shot = Samples.ofPair(ctx, config, own.takeIf { i == CUSTOM })
                onPaper(
                    paper, "cs-$i", shot, PAD_X + i % 2 * STEP_X, PAD_Y + i / 2 * STEP_Y, FIELD_W,
                    exampleLabel(ctx, shot, config),
                )
            }
            tag(MarkIds.PAINT, ctx.t[StringIds.CUSTOM_STYLE], own.colour?.ref()) { w ->
                val x = PAD_X + CUSTOM * STEP_X + (FIELD_W - w) / 2
                RectPx(paper.x + x, paper.y + TAG_Y, w, Tag.H)
            }
            y = paper.y + paper.h + UNDER_PAPER
            note("note", ctx.t[StringIds.CUSTOM_NEW_NOTE])
        }

    /** The other layout, in Doppio's colour, or in the Karoo's beside fields in Doppio's. */
    private fun ownStyle(style: StyleSettings) = StylePatch(
        layout = if (style.layout == Layout.BASELINE) Layout.HEADER else Layout.BASELINE,
        colour = if (style.colour == ColourIds.DOPPIO) ColourIds.KAROO else ColourIds.DOPPIO,
    )

    private val FIELDS = listOf(
        FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED),
        FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR),
        FieldConfig(ValueIds.CADENCE, ValueIds.AVERAGE_CADENCE),
        FieldConfig(ValueIds.DISTANCE, ValueIds.DISTANCE_TO_DESTINATION),
    )

    /** Which of the [FIELDS] stands out: at the right of the first row. */
    private const val CUSTOM = 1

    /** Two fields side by side, `14 + 196 + 12 + 196 + 14`, and the tag between the rows. */
    private const val PAD_X = 14.0
    private const val PAD_Y = 16.0
    private const val FIELD_W = 196.0
    private const val STEP_X = FIELD_W + 12
    private const val STEP_Y = 150.0
    private const val TAG_Y = 128.0
    private const val PAPER_H = 288.0
}

/**
 * The screen `specialsNew`: the specialty fields and their three kinds, each as its card in the app
 * shows it, as wide as a card of a list. They are no stops: the line under them says where in the
 * app they are.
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
    private const val UNDER_CARDS = 6

    /** The width less the padding at each side, the preview and the 16 px after it. */
    private const val TEXT_W =
        Dims.LIST_W - 2.0 * Dims.LIST_PAD - FieldCard.LIST_PREVIEW_W - 16
}

/**
 * The screen `zoneBarNew`: the zone bar (KE-206), large and on a ride, and what there is to set
 * about it for all fields, as on Style ([zoneBarSettings]). A pick is the rider's own. It is the
 * one page after an update that scrolls, under the blur of the first-run pages.
 */
object NewZoneBarScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(
            ctx, StringIds.ZONE_BAR_NEW_HEADING, StringIds.ZONE_BAR_NEW_BODY, start = FIRST,
        ) {
            largeZoneBar(this, ctx, gapAfter = UNDER_BAR)
            zoneBarSettings(this, ctx)
            note("note", ctx.t[StringIds.ZONE_BAR_NEW_NOTE])
        }

    /** Average bar: from here ▼ goes down the page with every setting's name in sight. */
    private val FIRST = StopId("ab")
    private const val UNDER_BAR = 26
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

/** The tag [word] with its [mark], at what [rect] makes of its width, in its own [colour]. */
private fun Column<BuildCtx>.tag(
    mark: MarkId, word: String, colour: ColourRef? = null, rect: (Double) -> RectPx,
) = put(
    MarkText(
        id = ElementId("tag"),
        rect = rect(Tag.width(ui.measure.width(word, Tag.STYLE))),
        mark = mark,
        look = MarkLook.TAG,
        lines = listOf(word),
        colour = colour,
    ),
)

/** The full-width field of Trio. */
private const val WIDE_X = 16.0
private const val WIDE_W = 400.0
private const val UNDER_PAPER = 16

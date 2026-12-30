package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.HouseTrios
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.CaptureSigns
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.TapIcons
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.largeZoneBar
import com.alex.karoo.doppio.app.shell.blocks.newFieldPage
import com.alex.karoo.doppio.app.shell.blocks.note
import com.alex.karoo.doppio.app.shell.blocks.onPaper
import com.alex.karoo.doppio.app.shell.blocks.paper
import com.alex.karoo.doppio.app.shell.blocks.zoneSettings
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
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

// The seven of the UpdatePages that show the fields of 1.1.0 (KE-214). Their examples are real
// fields in the rider's own style, but for the one that stands out on `customNew`. None of them
// stores anything but a pick on the page about zones. Every field has an id of its own: the view of
// an id lives on from page to page.

/**
 * The screen `zonesNew`: zones look new since 1.1.0 (KE-206). The zone bar, large and on a ride,
 * and under it the whole section Zones of Style ([zoneSettings]). A pick is the rider's own, for
 * all fields. It is the one page after an update that scrolls, under the blur of the first-run
 * pages, and no Skip is on it, as on the other pages that ask.
 */
object NewZonesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = newFieldPage(
        ctx, StringIds.ZONES_NEW_HEADING, StringIds.ZONES_NEW_BODY, skip = false,
        start = FIRST_ZONE_SETTING,
    ) { zonePage(ctx) }
}

/**
 * What the page about zones holds under its own top, after an update and in the setup
 * ([ZonesScreen]): the zone bar, every setting of the zones, and where they are later.
 */
internal fun Column<BuildCtx>.zonePage(ctx: BuildCtx) {
    largeZoneBar(this, ctx, gapAfter = UNDER_ZONE_BAR)
    zoneSettings(this, ctx, reach = null, onGrey = false)
    note("note", ctx.t[StringIds.ZONES_NEW_NOTE])
}

/** Zone look: from here ▼ goes down the page with every setting's name in sight. */
internal val FIRST_ZONE_SETTING = StopId("zl")
private const val UNDER_ZONE_BAR = 26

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
                    paper, "cs-$i", shot, PAIR_X + i % 2 * PAIR_STEP, PAD_Y + i / 2 * STEP_Y,
                    PAIR_W, exampleLabel(ctx, shot, config),
                )
            }
            tag(MarkIds.PAINT, ctx.t[StringIds.CUSTOM_STYLE], own.colour?.ref()) { w ->
                // Under the middle of its field, but no further right than the field.
                val x = minOf(PAIR_X + CUSTOM * PAIR_STEP + (PAIR_W - w) / 2, paper.w - PAIR_X - w)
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

    /** The tag stands between the two rows. */
    private const val PAD_Y = 16.0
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
 * The screen `drawerNew`: fields in the Karoo's climb and lap drawers (KE-230). A Trio and a field
 * as they are in the climb drawer, a field as it is in the lap drawer, and a grey card with the
 * warning sign: the Karoo's page editor shows them on white in the light theme, as nobody can say
 * there what is behind a field ([Ground]). The card is no stop.
 */
object NewDrawerScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.DRAWER_NEW_HEADING, StringIds.DRAWER_NEW_BODY) {
            val paper = paper(PAPER_H, asCards = true)
            val trio = HouseTrios.all.first { it.name == StringIds.TRIO_CLIMB }
                .pouredInto(Trio.EMPTY)
            onPaper(
                paper, "dr-trio", Samples.special(ctx, EXAMPLE, trio).on(Ground.CLIMB_DRAWER),
                PAD, PAD, TRIO_W, Specialty.title(ctx, SpecialIds.TRIO),
            )
            FIELDS.forEachIndexed { i, (config, ground) ->
                val shot = Samples.ofPair(ctx, config).on(ground)
                onPaper(
                    paper, "dr-$i", shot, PAD + i * (FIELD_W + PAD), ROW_Y, FIELD_W,
                    exampleLabel(ctx, shot, config),
                )
            }
            y = paper.y + paper.h + UNDER_PAPER
            warning(ctx)
        }

    private fun FieldShot.on(ground: Ground) = copy(palette = palette.copy(ground = ground))

    private fun Column<BuildCtx>.warning(ctx: BuildCtx) {
        val name = ctx.t[StringIds.DRAWER_NEW_WHITE]
        val help = ctx.t[StringIds.DRAWER_NEW_WHITE_HELP]
        val title = Lines.split(name, TextStyle.TITLE, NOTE_TEXT_W, ctx.measure)
        val sub = Lines.split(help, TextStyle.SUB, NOTE_TEXT_W, ctx.measure)
        add(
            Option(
                id = ElementId("white"),
                rect = Column.listRect(Heights.option(title.size, sub.size, NOTE_H)),
                variant = OptionVariant.NOTE,
                title = title,
                sub = sub,
                lead = null,
                flag = null,
                sample = emptyList(),
                selected = false,
                enabled = true,
                spoken = Speak.text(ctx.texts.joinPeriod(name, help)),
                icon = TapIcons.WARNING.ref(),
            ),
        )
    }

    private val FIELDS = listOf(
        FieldConfig(ValueIds.CLIMB_NUMBER, ValueIds.ELEVATION_REMAINING) to Ground.CLIMB_DRAWER,
        FieldConfig(ValueIds.ELAPSED_TIME_LAP, ValueIds.ELAPSED_TIME_LAST_LAP) to Ground.LAP_DRAWER,
    )

    /** 12 px round and between the Trio, `432 × 134`, and the two fields, `210 × 112`. */
    private const val PAD = 12.0
    private const val TRIO_W = Dims.LIST_W - 2 * PAD
    private const val FIELD_W = (TRIO_W - PAD) / 2
    private const val ROW_Y = PAD + 134 + PAD
    private const val PAPER_H = ROW_Y + 112 + PAD
    private const val NOTE_H = 84

    /** The card less its icon and the padding: on the page On tap a tick has 42 px of it. */
    private const val NOTE_TEXT_W = 370.0
}

/**
 * The screen `bellNew`: the bell of a tap, which has three notes and eight steps of volume since
 * 1.1.0 (KE-196). A large field has its icon, and under it the tap is a row as on [NewTapScreen].
 */
object NewBellScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.BELL_NEW_HEADING, StringIds.BELL_NEW_BODY) {
            val paper = paper(PAPER_H)
            val shot = tapShot(ctx, FIELD)
            onPaper(paper, "bell", shot, FIELD_X, PAD_Y, FIELD_W, exampleLabel(ctx, shot, FIELD))
            y = paper.y + paper.h + UNDER_FIELDS
            tapRow(ctx, TapIds.RING_BELL, StringIds.BELL_NEW_LINE)
            y += UNDER_ROWS
            note("note", ctx.t[StringIds.BELL_NEW_NOTE])
        }

    private val FIELD =
        FieldConfig(ValueIds.CADENCE, ValueIds.AVERAGE_CADENCE, tap = TapIds.RING_BELL)
    private const val FIELD_W = 288.0
    private const val FIELD_X = (Dims.COL_W - FIELD_W) / 2
    private const val PAD_Y = 16.0
    private const val PAPER_H = 2 * PAD_Y + 152
}

/**
 * The screen `tapNew`, the last of the pages: the two taps that capture the screen (KE-216). Two
 * fields have their icons, the camcorder with the dot of a recording, and under them each tap is
 * a row with its name and its icon as on the page On tap. The rows are no stops. The pill goes
 * Home.
 */
object NewTapScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        newFieldPage(ctx, StringIds.TAP_NEW_HEADING, StringIds.TAP_NEW_BODY, skip = false) {
            val paper = paper(2 * PAD_Y + FIELD_H)
            FIELDS.forEachIndexed { i, config ->
                val shot = tapShot(ctx, config)
                onPaper(
                    paper, "tp-$i", shot, PAIR_X + i * PAIR_STEP, PAD_Y, PAIR_W,
                    exampleLabel(ctx, shot, config),
                )
            }
            y = paper.y + paper.h + UNDER_FIELDS
            tapRow(ctx, TapIds.SCREENSHOT, StringIds.TAP_NEW_SHOT)
            tapRow(ctx, TapIds.RECORD_VIDEO, StringIds.TAP_NEW_VIDEO)
            y += UNDER_ROWS
            note("note", ctx.t[StringIds.TAP_NEW_NOTE])
        }

    private val FIELDS = listOf(
        FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED, tap = TapIds.SCREENSHOT),
        FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR, tap = TapIds.RECORD_VIDEO),
    )
    private const val PAD_Y = 16.0
    private const val FIELD_H = 104.0
}

/** The Blend [pair] with the icon of its tap in the rider's colour, a video as it is recorded. */
private fun tapShot(ctx: BuildCtx, pair: FieldConfig): FieldShot {
    val config = pair.copy(tapIcon = true, tapIconColour = TapIconColour.COLOUR)
    val icon = TapMark.of(config, CaptureSigns(video = TapSign.DOT))
    return Samples.ofPair(ctx, config).copy(tapIcon = icon)
}

/** The tap [tap] as a row of the app: its icon, its name and [line]. */
private fun Column<BuildCtx>.tapRow(ctx: BuildCtx, tap: TapId, line: StringId) {
    val name = ctx.t[OnTapScreen.nameOf(tap)]
    val title = Lines.split(name, TextStyle.TITLE, ROW_TEXT_W, ctx.measure)
    val sub = Lines.split(ctx.t[line], TextStyle.SUB, ROW_TEXT_W, ctx.measure)
    add(
        Row(
            id = ElementId("r-${tap.value}"),
            rect = Column.rect(
                Heights.row(title.size, sub.size), x = 0.0, w = Dims.SCREEN_W.toDouble(),
            ),
            kind = RowKind.ACTION,
            icon = OnTapScreen.iconOf(tap).ref(),
            swatch = null,
            title = title,
            sub = sub,
            on = null,
            toggleWord = null,
            count = null,
            open = null,
            spoken = Speak.text(ctx.texts.joinPeriod(name, ctx.t[line])),
        ),
    )
}

/** A row's text up to the margin, as these rows have no chevron: `480 − 2 × 24 − 44 − 18`. */
private const val ROW_TEXT_W = 370.0
private const val UNDER_FIELDS = 8
private const val UNDER_ROWS = 14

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

/** Two fields side by side on a paper: `14 + 196 + 12 + 196 + 14`. */
private const val PAIR_X = 14.0
private const val PAIR_W = 196.0
private const val PAIR_STEP = PAIR_W + 12

private const val UNDER_PAPER = 16

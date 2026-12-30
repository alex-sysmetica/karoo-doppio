package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.values.StyleReach
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.restyle
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * The section Zones: its title, Zone look, Zone number, Average bar (KE-206), Main value in zone
 * colour (KE-228), Zone colours, the zone examples with Colour of numbers under them, Bar colour
 * and Zone tint, for the kinds in [reach] or for both.
 *
 * The page of all Blends has them all, whatever the look: Heart rate and Power are a bar under
 * each, so Zone number and Average bar always change something there. The page of one field has
 * what changes that field: Zone number while its zone is a bar, Average bar for a bar with an
 * average, and no Zone look for a field that is a bar in any case ([StyleReach.bar]). Such a field
 * has the section on its own page, under Layout, without a title. Any other has it on its Style
 * page. A pick is written to the style the page is about.
 *
 * Over 1000 W is on the page of a Power field in Baseline alone: nothing else changes with it.
 * Colour of numbers is there while a zone has its number, on a bar or on a chip, and Bar colour for
 * a bar whose zones have colours of their own. What comes and goes with a pick is under it, so that
 * the cards a finger is on stay where they are.
 */
internal fun zoneSettings(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    reach: StyleReach?,
) {
    val style = ctx.style
    val bar = style.zoneLook == ZoneLook.BAR
    if (reach == null || !reach.bar) {
        sectionHeading(col, ctx, "zones", StringIds.ZONES)
        zoneLook(col, ctx, style)
    }
    if (reach == null || bar) zoneNumber(col, ctx, style)
    if (reach == null || reach.bar) averageBar(col, ctx, style)
    val power = reach != null && reach.bar && ZoneKind.POWER in reach.zones
    if (power && style.layout == Layout.BASELINE) over1000(col, ctx, style)
    zoneMain(col, ctx, style)
    styleChoice(
        col, ctx, "zc", StringIds.ZONE_COLOURS, StringIds.STYLE_ZONE_COLOURS_HELP,
        listOf(
            ZoneColours.SHADES to StringIds.SHADES,
            ZoneColours.ONE to StringIds.ONE_COLOUR,
            // The Karoo's own zone colours. A stand-in until the option has a key of its
            // own: the colour's name, which reads Karoo in every language.
            ZoneColours.KAROO to StringIds.COLOUR_KAROO,
        ),
        style.zoneColours,
        { StylePatch(zoneColours = it) },
        on = { it.zones.isNotEmpty() },
    ) { s, v -> s.copy(zoneColours = v) }
    if (!bar || style.zoneNumber) {
        numberColour(col, ctx, reach?.zones, style)
    } else {
        zones(col, ctx, reach?.zones, bar, AFTER_ZONES)
    }
    if ((reach == null || bar) && style.zoneColours != ZoneColours.ONE) barColour(col, ctx, style)
    if (style.zoneColours != ZoneColours.KAROO && style.highlight == Highlight.MAIN) {
        styleChoice(
            col, ctx, "zt", StringIds.ZONE_TINT, StringIds.STYLE_ZONE_TINT_HELP,
            listOf(
                ZoneTint.FOLLOW_HIGHLIGHT to StringIds.FOLLOW_HIGHLIGHT,
                ZoneTint.ALWAYS_COLOUR to StringIds.ALWAYS_COLOUR,
            ),
            style.zoneTint,
            { StylePatch(zoneTint = it) },
            // Beside the average, whose grey the zones take under Follow highlight.
            example = if (bar) zoneField(ctx) else null,
            on = { it.zones.isNotEmpty() },
        ) { s, v -> s.copy(zoneTint = v) }
    }
}

/**
 * What there is to set about the zone bar itself, for the page about it after an update (KE-214):
 * Average bar, Main value in zone colour, Zone number, Bar colour and Over 1000 W, as on Style and
 * under the same conditions. Every option shows the field Power, which has all of them.
 */
internal fun zoneBarSettings(col: Column<BuildCtx>, ctx: BuildCtx) {
    val style = ctx.style
    val power = zoneField(ctx, SpecialIds.POWER)
    averageBar(col, ctx, style, power)
    zoneMain(col, ctx, style, power)
    zoneNumber(col, ctx, style, power)
    if (style.zoneColours != ZoneColours.ONE) barColour(col, ctx, style, power)
    if (style.layout == Layout.BASELINE) over1000(col, ctx, style, power)
}

/** Zone look: a zone as a bar with a part per zone, as its number, or with its tenth. */
private fun zoneLook(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = styleChoice(
    col, ctx, "zl", StringIds.ZONE_LOOK, StringIds.STYLE_ZONE_LOOK_HELP,
    ZONE_LOOKS,
    style.zoneLook,
    { StylePatch(zoneLook = it) },
    on = { it.zones.isNotEmpty() },
) { s, v -> s.copy(zoneLook = v) }

/** Zone number, in every bar: On first, the default. */
private fun zoneNumber(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    style: StyleSettings,
    // A Blend with a zone, or while that is a text a field that is a bar all the same.
    example: ((StylePatch) -> FieldShot)? =
        if (style.zoneLook == ZoneLook.BAR) null else zoneField(ctx),
) = styleChoice(
    col, ctx, "zn", StringIds.ZONE_NUMBER, StringIds.STYLE_ZONE_NUMBER_HELP,
    listOf(true to StringIds.ON, false to StringIds.OFF),
    style.zoneNumber,
    { StylePatch(zoneNumber = it) },
    example = example,
    on = { it.zones.isNotEmpty() },
) { s, v -> s.copy(zoneNumber = v) }

/**
 * Colour of numbers, black, but white in the last zones, the default, or black in all: a strip
 * under the zone examples of [only], which show it. They are over it, so that whoever comes to the
 * strip with ▼ has them on the screen.
 */
private fun numberColour(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    only: Set<ZoneKind>?,
    style: StyleSettings,
) {
    val name = ctx.t[StringIds.ZONE_NUMBER_COLOUR]
    val words = listOf(StringIds.NUMBERS_BLACK_WHITE, StringIds.NUMBERS_BLACK).map { ctx.t[it] }
    val current = if (style.lastZones) 0 else 1
    nameAndHelp(col, ctx, "lz", name, ctx.t[StringIds.STYLE_ZONE_NUMBER_COLOUR_HELP])
    zones(col, ctx, only, style.zoneLook == ZoneLook.BAR, BEFORE_STRIP)
    greyStrip(col, ctx, "lz", name, words, current, AFTER_STRIP) { c, k ->
        c.restyle { it.copy(lastZones = k == 0) }
    }
}

/**
 * Bar colour: each filled zone of a bar in its own colour, or all in that of the rider's. Until the
 * rider picks one it follows Zone colours ([StyleSettings.barInOneColour]); a press on the one that
 * is drawn is no pick.
 */
private fun barColour(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    style: StyleSettings,
    example: (StylePatch) -> FieldShot = zoneField(ctx),
) = styleChoice(
    col, ctx, "bc", StringIds.ZONE_BAR_COLOUR, StringIds.STYLE_ZONE_BAR_COLOUR_HELP,
    listOf(false to StringIds.ZONE_BAR_EACH, true to StringIds.ZONE_BAR_YOURS),
    style.barInOneColour,
    { StylePatch(barOneColour = it) },
    example = example,
    on = { it.zones.isNotEmpty() },
    state = Samples::inALastZone,
) { s, v -> if (v == s.barInOneColour) s else s.copy(barOneColour = v) }

/**
 * Average bar, under the zones of Heart rate and Power: no Blend has a bar and an average. Off
 * first, the default.
 */
private fun averageBar(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    style: StyleSettings,
    example: (StylePatch) -> FieldShot = zoneField(ctx),
) = styleChoice(
    col, ctx, "ab", StringIds.AVERAGE_BAR, StringIds.STYLE_AVERAGE_BAR_HELP,
    listOf(false to StringIds.OFF, true to StringIds.ON),
    style.averageBar,
    { StylePatch(averageBar = it) },
    example = example,
    on = { it.bar },
) { s, v -> s.copy(averageBar = v) }

/**
 * Over 1000 W: how often the rider is there. Rarely, the default, gives the bar of Power more
 * length in a field of half width, Often keeps the room of a fourth digit. The options show the
 * rider's own field, which is of that width.
 */
private fun over1000(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    style: StyleSettings,
    example: ((StylePatch) -> FieldShot)? = null,
) = styleChoice(
    col, ctx, "ow", StringIds.OVER_1000, StringIds.STYLE_OVER_1000_HELP,
    listOf(false to StringIds.RARELY, true to StringIds.OFTEN),
    style.over1000,
    { StylePatch(over1000 = it) },
    example = example,
    on = { it.bar },
) { s, v -> s.copy(over1000 = v) }

/**
 * Main value in zone colour (KE-228), of every field with a zone. Off first, the default. Shown in
 * one of the last zones, where the colours are at their strongest.
 */
private fun zoneMain(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    style: StyleSettings,
    example: (StylePatch) -> FieldShot = zoneField(ctx),
) = styleChoice(
    col, ctx, "zm", StringIds.ZONE_MAIN, StringIds.STYLE_ZONE_MAIN_HELP,
    listOf(false to StringIds.OFF, true to StringIds.ON),
    style.zoneMain,
    { StylePatch(zoneMain = it) },
    example = example,
    on = { it.zones.isNotEmpty() },
    state = Samples::inALastZone,
) { s, v -> s.copy(zoneMain = v) }

/** The example of an option on a field with a bar and an average ([Samples.zoneField]). */
private fun zoneField(
    ctx: BuildCtx,
    kind: SpecialId = SpecialIds.HEART_RATE,
): (StylePatch) -> FieldShot = { Samples.zoneField(ctx, it, kind) }

/**
 * The bar of the seven power zones as large as the page is wide, on a ride through them all while
 * examples may move, under its label: what the page about the bar is about (KE-214).
 */
internal fun largeZoneBar(col: Column<BuildCtx>, ctx: BuildCtx, gapAfter: Int) {
    val (kind, of) = ZONE_ROWS.last()
    val bar = Samples.bar(ctx, kind, SHARED_BARS.last(), of, Dims.COL_W, LARGE_BAR_H)
    val row = barRow(ctx, zoneLabel(ctx, kind, of), kind, emptyList(), of)
        .copy(bars = listOf(bar), loop = Samples.rideOf(ctx, bar))
    col.add(
        ZoneRows(
            id = ElementId("zx"),
            rect = Column.rect(ZoneRows.BAR_DOWN + LARGE_BAR_H),
            rows = listOf(row),
            sizePx = ZONE_PX,
            spoken = Speak.image(ctx.t.format(StringIds.STYLE_ZONE_EXAMPLES_LABEL, row.label)),
        ),
        gapAfter,
    )
}

/** The label of a row: the kind in the field-names language, the count in the app language. */
private fun zoneLabel(ctx: BuildCtx, kind: ZoneKind, of: Int): String {
    val name = if (kind == ZoneKind.HR) StringIds.HEART_RATE else StringIds.POWER
    return ctx.t.format(
        StringIds.JOIN_DOT, ctx.valueNames[name], ctx.t.plural(PluralIds.N_ZONES, of),
    )
}

/**
 * The zone examples `zx`: heart-rate zones 1 to 5 and power zones 1 to 7, or those of [only], in
 * the colours just picked. Each zone has a chip, with the number alone, or as a [bar] one over the
 * page's width with the rider in that zone, under each other (KE-206). Where both kinds have bars,
 * three of heart rate stand for all ([SHARED_BARS]). A row's label is the kind in the field-names
 * language and the count in the app language. The chips per line and the height follow from the
 * chip's width, which the field answers.
 */
private fun zones(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    only: Set<ZoneKind>?,
    bar: Boolean,
    gapAfter: Int,
) {
    val kinds = ZONE_ROWS.filter { only == null || it.first in only }
    val rows = (if (bar) kinds.take(1) else kinds).map { (kind, of) ->
        val shown = if (kinds.size > 1) SHARED_BARS else (1..of).toList()
        val label = zoneLabel(ctx, kind, of)
        if (bar) barRow(ctx, label, kind, shown, of) else chipRow(ctx, label, kind, of)
    }
    val chipH = ZONE_PX * FieldTokensGen.type.number.digitHeight
    val h = if (bar) {
        val row = rows.single()
        ZoneRows.BAR_DOWN + (row.bars.size - 1) * ZoneRows.BAR_STEP + ZoneRows.BAR_H
    } else {
        rows.sumOf {
            ZoneRows.CHIPS_DOWN + ceil(it.of / it.perLine.toDouble()) * (chipH + CHIP_GAP)
        } + CHIP_GAP * (rows.size - 1)
    }
    col.add(
        ZoneRows(
            id = ElementId("zx"),
            rect = Column.rect(ceil(h)),
            rows = rows,
            sizePx = ZONE_PX,
            spoken = Speak.image(
                ctx.t.format(
                    StringIds.STYLE_ZONE_EXAMPLES_LABEL,
                    rows.joinToString(ROW_JOIN) { it.label },
                ),
            ),
        ),
        gapAfter,
    )
}

private fun chipRow(ctx: BuildCtx, label: String, kind: ZoneKind, of: Int): ZoneRowSpec {
    val w = ctx.fieldProbe.chipWidth(ctx.names.zoneWord, of, ZONE_PX)
    return ZoneRowSpec(
        label = label,
        kind = kind,
        of = of,
        perLine = max(1, floor((Dims.COL_W + CHIP_GAP) / (w + CHIP_GAP)).toInt()),
        chips = (1..of).map { Samples.chip(ctx, kind, it, of, ZONE_PX) },
    )
}

/** A bar for each of the zones [shown], first to last. */
private fun barRow(
    ctx: BuildCtx,
    label: String,
    kind: ZoneKind,
    shown: List<Int>,
    of: Int,
) = ZoneRowSpec(
    label = label,
    kind = kind,
    of = of,
    perLine = 1,
    chips = emptyList(),
    bars = shown.map { Samples.bar(ctx, kind, it, of, Dims.COL_W, ZoneRows.BAR_H) },
)

/** The choices of Zone look with their words, here and in the setup: the default first. */
internal val ZONE_LOOKS = listOf(
    ZoneLook.BAR to StringIds.ZONE_LOOK_BAR,
    ZoneLook.TEXT to StringIds.ZONE_LOOK_TEXT,
    ZoneLook.TENTHS to StringIds.ZONE_LOOK_TENTHS,
)

/** The two rows of zone examples: heart rate in 5 zones, power in 7. */
private val ZONE_ROWS = listOf(ZoneKind.HR to 5, ZoneKind.POWER to 7)

/** The zones of heart rate with a bar where both kinds are: the first, the middle, the last. */
private val SHARED_BARS = listOf(1, 3, 5)

/**
 * The zone examples: chips at the size where all five heart-rate zones share one line, 8 px
 * apart, each row's under its label ([ZoneRows.CHIPS_DOWN]); 24 px after the element.
 */
private const val ZONE_PX = 25
private const val LARGE_BAR_H = 60
private const val CHIP_GAP = 8.0
private const val AFTER_ZONES = 24

/** Colour of numbers: its strip under the examples, and the next setting under the strip. */
private const val BEFORE_STRIP = 16
private const val AFTER_STRIP = 28

/** The row labels in the spoken text of the zone examples, joined as the design joins them. */
private const val ROW_JOIN = ", "

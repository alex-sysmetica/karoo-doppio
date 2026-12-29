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
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.values.StyleReach
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * The section Zones: its title, Zone look, Zone number, Last zones highlight, Average bar, Bar
 * colour (KE-206), Zone colours, Zone tint, and the zone examples, of the kinds in [reach] or of
 * both.
 *
 * The page of all Blends has them all, whatever the look: Heart rate and Power are a bar under
 * each, so Zone number and Average bar always change something there. The page of one field has
 * what changes that field: Zone number while its zone is a bar, Average bar for a bar with an
 * average, and no Zone look for a field that is a bar in any case ([StyleReach.bar]). Such a field
 * has the section on its own page, under Layout, without a title. Any other has it on its Style
 * page. A pick is written to the style the page is about.
 *
 * Over 1000 W is on the page of a Power field in Baseline alone: nothing else changes with it.
 * Last zones highlight is there while a zone has its number, on a bar or on a chip, and Bar colour
 * for a bar whose zones have colours of their own.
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
    if (!bar || style.zoneNumber) lastZones(col, ctx, style)
    if (reach == null || reach.bar) averageBar(col, ctx, style)
    val power = reach != null && reach.bar && ZoneKind.POWER in reach.zones
    if (power && style.layout == Layout.BASELINE) over1000(col, ctx, style)
    if ((reach == null || bar) && style.zoneColours != ZoneColours.ONE) barColour(col, ctx, style)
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
    zones(col, ctx, reach?.zones, bar)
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
private fun zoneNumber(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = styleChoice(
    col, ctx, "zn", StringIds.ZONE_NUMBER, StringIds.STYLE_ZONE_NUMBER_HELP,
    listOf(true to StringIds.ON, false to StringIds.OFF),
    style.zoneNumber,
    { StylePatch(zoneNumber = it) },
    // A Blend with a zone, or while that is a text a field that is a bar all the same.
    example = if (style.zoneLook == ZoneLook.BAR) null else zoneField(ctx),
    on = { it.zones.isNotEmpty() },
) { s, v -> s.copy(zoneNumber = v) }

/**
 * Last zones highlight: a white number in the last zones, where every example is. On first, the
 * default. While a zone is no bar the example is a value beside its chip: that has a number also
 * with Zone number off.
 */
private fun lastZones(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = styleChoice(
    col, ctx, "lz", StringIds.LAST_ZONES, StringIds.STYLE_LAST_ZONES_HELP,
    listOf(true to StringIds.ON, false to StringIds.OFF),
    style.lastZones,
    { StylePatch(lastZones = it) },
    demoRow = { ZONE_DEMO },
    example = if (style.zoneLook == ZoneLook.BAR) zoneField(ctx) else null,
    on = { it.zones.isNotEmpty() },
    state = Samples::inALastZone,
) { s, v -> s.copy(lastZones = v) }

/**
 * Bar colour: the filled zones of a bar in the colour of the rider's, the default, or each in its
 * own.
 */
private fun barColour(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = styleChoice(
    col, ctx, "bc", StringIds.ZONE_BAR_COLOUR, StringIds.STYLE_ZONE_BAR_COLOUR_HELP,
    listOf(true to StringIds.ZONE_BAR_YOURS, false to StringIds.ZONE_BAR_EACH),
    style.barOneColour,
    { StylePatch(barOneColour = it) },
    example = zoneField(ctx),
    on = { it.zones.isNotEmpty() },
    state = Samples::inALastZone,
) { s, v -> s.copy(barOneColour = v) }

/**
 * Average bar, under the zones of Heart rate and Power: no Blend has a bar and an average. Off
 * first, though On is the default.
 */
private fun averageBar(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = styleChoice(
    col, ctx, "ab", StringIds.AVERAGE_BAR, StringIds.STYLE_AVERAGE_BAR_HELP,
    listOf(false to StringIds.OFF, true to StringIds.ON),
    style.averageBar,
    { StylePatch(averageBar = it) },
    example = zoneField(ctx),
    on = { it.bar },
) { s, v -> s.copy(averageBar = v) }

/**
 * Over 1000 W: how often the rider is there. Rarely, the default, gives the bar of Power more
 * length in a field of half width, Often keeps the room of a fourth digit. The options show the
 * rider's own field, which is of that width.
 */
private fun over1000(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = styleChoice(
    col, ctx, "ow", StringIds.OVER_1000, StringIds.STYLE_OVER_1000_HELP,
    listOf(false to StringIds.RARELY, true to StringIds.OFTEN),
    style.over1000,
    { StylePatch(over1000 = it) },
    on = { it.bar },
) { s, v -> s.copy(over1000 = v) }

/** The example of an option on a field with a bar and an average ([Samples.zoneField]). */
private fun zoneField(ctx: BuildCtx): (StylePatch) -> FieldShot =
    { Samples.zoneField(ctx, it) }

/**
 * The zone examples `zx`: heart-rate zones 1 to 5 and power zones 1 to 7, or those of [only],
 * in the colours just picked. As a [bar] a kind is one bar over the page's width with every
 * zone filled (KE-206), else a chip per zone, with the number alone. A row's label is the kind
 * in the field-names language and the count in the app language. The chips per line and the
 * height follow from the chip's width, which the field answers.
 */
private fun zones(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    only: Set<ZoneKind>?,
    bar: Boolean,
) {
    val rows = ZONE_ROWS.filter { only == null || it.first in only }.map { (kind, of) ->
        val name = if (kind == ZoneKind.HR) StringIds.HEART_RATE else StringIds.POWER
        val label = ctx.t.format(
            StringIds.JOIN_DOT, ctx.valueNames[name], ctx.t.plural(PluralIds.N_ZONES, of),
        )
        if (bar) barRow(ctx, label, kind, of) else chipRow(ctx, label, kind, of)
    }
    val chipH = ZONE_PX * FieldTokensGen.type.number.digitHeight
    val h = if (bar) {
        rows.size * (ZoneRows.BAR_DOWN + ZoneRows.BAR_H) + (rows.size - 1) * ZoneRows.AFTER_BAR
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
        AFTER_ZONES,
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

private fun barRow(ctx: BuildCtx, label: String, kind: ZoneKind, of: Int) = ZoneRowSpec(
    label = label,
    kind = kind,
    of = of,
    perLine = 1,
    chips = emptyList(),
    bar = Samples.bar(ctx, kind, of, Dims.COL_W, ZoneRows.BAR_H),
)

/** The choices of Zone look with their words, here and in the setup: the default first. */
internal val ZONE_LOOKS = listOf(
    ZoneLook.BAR to StringIds.ZONE_LOOK_BAR,
    ZoneLook.TEXT to StringIds.ZONE_LOOK_TEXT,
    ZoneLook.TENTHS to StringIds.ZONE_LOOK_TENTHS,
)

/** The demo row of a value beside its zone, that of Zone look. */
private const val ZONE_DEMO = "style_zl-0"

/** The two rows of zone examples: heart rate in 5 zones, power in 7. */
private val ZONE_ROWS = listOf(ZoneKind.HR to 5, ZoneKind.POWER to 7)

/**
 * The zone examples: chips at the size where all five heart-rate zones share one line, 8 px
 * apart, each row's under its label ([ZoneRows.CHIPS_DOWN]); 24 px after the element.
 */
private const val ZONE_PX = 25
private const val CHIP_GAP = 8.0
private const val AFTER_ZONES = 24

/** The row labels in the spoken text of the zone examples, joined as the design joins them. */
private const val ROW_JOIN = ", "

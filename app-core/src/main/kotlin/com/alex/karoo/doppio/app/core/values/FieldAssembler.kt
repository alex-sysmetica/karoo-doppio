package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.format.Shown
import com.alex.karoo.doppio.app.core.format.WidestText
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.asSpecial
import com.alex.karoo.doppio.app.core.model.averageAsName
import com.alex.karoo.doppio.app.core.model.barOf
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.core.values.PairUnit.Length
import java.time.ZoneId

/**
 * The one place where states become field content. Pure, but for the unit a pair of durations
 * remembers ([PairUnit]).
 *
 * - A Blend without a main value, or with a value this build does not know, is unset.
 * - A text or a zone is always live here. A missing number is [MainText.Dashes],
 *   [MainText.Words], [Second.Missing] or [Second.Held], and the icons stay.
 * - Two durations in one Blend are written in the same unit ([PairUnit]), live and as samples.
 * - Names, `BLEND n` and the zone word come from [AssembleCtx.names], the field's own words from
 *   [AssembleCtx.fieldStrings], each as its table holds it: no case changes. Only the name on a
 *   [RowSign] is put in capitals here, as the names of the values are: the app writes it "Trio".
 */
object FieldAssembler {
    /**
     * The live field. [config] says which values it has; a configured value whose reading is
     * `null` has not arrived yet. An unset one says to tap it, as a tap on it opens its Blend
     * (KE-119); in a [preview], which takes no tap, it says to open Doppio, as [sample] does.
     * [unit]: the field's own, kept from one content to the next. [look]: Zone look of the field's
     * style, which [style] takes too: how far through its zone the rider is stands in the content
     * only where the field shows it.
     */
    fun content(
        slot: Slot,
        config: FieldConfig,
        main: Reading?,
        second: Reading?,
        ctx: AssembleCtx,
        preview: Boolean = false,
        unit: PairUnit = PairUnit(),
        look: ZoneLook = ZoneLook.TEXT,
    ): FieldContent {
        val pair = pairOf(config, ctx.catalogue)
            ?: return unset(ctx.names.blend(slot.n), ctx, taps = !preview)
        return live(pair, main, second, ctx, unit, look)
    }

    /**
     * The live specialty field (KE-201): each card as a Blend of its own, under the name it has on
     * a card ([SpecialConfig.names]). A card that does not pour is empty, and its place stays blank
     * (KE-221). An empty place, or a field without a card that pours ([pours]), is the same
     * placeholder as an unset Blend.
     *
     * [shown]: the cards with the side each auto-switch value is on. [readings]: a main and a
     * second per card, in order. [units]: one per card, kept from one content to the next. Where
     * the row has no room, the first card that pours has the field's name on a stripe ([RowSign]).
     * [look] is that of all its cards.
     *
     * A field of one value ([zoneKind], KE-206) has no cards: it is its value and the average,
     * under the name it has in a Blend.
     */
    fun special(
        slot: SpecialSlot,
        config: SpecialConfig,
        shown: List<FieldConfig>,
        readings: List<Reading?>,
        ctx: AssembleCtx,
        units: List<PairUnit>,
        preview: Boolean = false,
        look: ZoneLook = ZoneLook.TEXT,
    ): FieldContent {
        val cards = cardsOf(config, shown, ctx)
            ?: return unset(ctx.names.special(slot.n), ctx, taps = !preview)
        val zones = config.zoneKind
        if (zones != null) {
            val pair = checkNotNull(cards.first())
            val values = live(pair, readings[0], readings[1], ctx, units[0], look)
            return values.withZones(zones, ctx.limits, pair, ctx)
        }
        val on = ctx.copy(names = CardFieldNames(ctx.names, config.names))
        return FieldContent.Cards(
            cards.mapIndexed { i, pair ->
                pair?.let { live(it, readings[2 * i], readings[2 * i + 1], on, units[i], look) }
                    ?.withBarOf(config, i, ctx.limits, pair, on)
            },
            sign = signOf(ctx, RowSign.Look.STRIPE),
        )
    }

    /**
     * [special] with samples. [focus]: the card a page is about, the others are faint. [sign]: how
     * the field says its name where the row has no room. In small it has the short names, whatever
     * the rider's choice: a long one would be too small to read. [look]: as in [special]. A Trio
     * whose cards are all empty is the placeholder too, and [emptyTrio] in the app.
     */
    fun specialSample(
        slot: SpecialSlot,
        config: SpecialConfig,
        ctx: AssembleCtx,
        focus: Int? = null,
        sign: RowSign.Look = RowSign.Look.STRIPE,
        look: ZoneLook = ZoneLook.TEXT,
    ): FieldContent {
        val cards = cardsOf(config, config.shown, ctx)
            ?: return unset(ctx.names.special(slot.n), ctx, taps = false)
        val zones = config.zoneKind
        if (zones != null) {
            val pair = checkNotNull(cards.first())
            return sampled(config.shown.first(), pair, ctx, look)
                .withZones(zones, SAMPLE_LIMITS, pair, ctx)
        }
        val names = if (sign == RowSign.Look.STRIPE) config.names else CardNames.SHORT
        val on = ctx.copy(names = CardFieldNames(ctx.names, names))
        return FieldContent.Cards(
            cards.mapIndexed { i, pair ->
                pair?.let { sampled(config.shown[i], it, on, look) }
                    ?.withBarOf(config, i, SAMPLE_LIMITS, pair, on)
            },
            focus = focus,
            sign = signOf(ctx, sign),
        )
    }

    /** A Trio without any value, as the app shows it: its three cards, all empty (KE-221). */
    fun emptyTrio(ctx: AssembleCtx, focus: Int? = null, sign: RowSign.Look): FieldContent =
        FieldContent.Cards(List(Specials.CARDS) { null }, focus, signOf(ctx, sign))

    private fun signOf(ctx: AssembleCtx, look: RowSign.Look) =
        RowSign(ctx.fieldStrings[StringIds.TRIO].uppercase(), look)

    /** A house blend's own samples, else the catalogue's. [look]: as in [content]. */
    fun sample(
        slot: Slot,
        config: FieldConfig,
        ctx: AssembleCtx,
        look: ZoneLook = ZoneLook.TEXT,
    ): FieldContent {
        val pair = pairOf(config, ctx.catalogue)
            ?: return unset(ctx.names.blend(slot.n), ctx, taps = false)
        return sampled(config, pair, ctx, look)
    }

    /**
     * [sample] of [card] as the Trio [config] has it on a card: with the average as the title it
     * reads that and has its bar.
     */
    fun cardSample(
        config: SpecialConfig,
        card: FieldConfig,
        slot: Slot,
        ctx: AssembleCtx,
        look: ZoneLook,
    ): FieldContent {
        val made = config.withCard(0) { card }
        val shown = made.shown.first()
        val drawn = sample(slot, shown, ctx, look)
        if (drawn !is FieldContent.Values) return drawn
        return drawn.withBarOf(made, 0, SAMPLE_LIMITS, pairOf(shown, ctx.catalogue), ctx)
    }

    /**
     * One example field of the app: its label, icons and texts as they are, also where a value is
     * none of the catalogue's. A zone draws as a zone sample, and its second value says which
     * zones. [look]: as in [content]. [DemoField.extra] is no content: it goes into the shot.
     */
    fun demo(
        d: DemoField,
        ctx: AssembleCtx,
        look: ZoneLook = ZoneLook.TEXT,
    ): FieldContent {
        val zone = d.zone?.let { n ->
            val def = d.second?.let(ctx.catalogue::byId)
            val kind = requireNotNull(def?.zoneKind) {
                "FieldAssembler: the example ${d.label.value} has a zone and no zone value"
            }
            zoneSample(Sample.Zone(n, d.zoneTenth), kind, d.secondIcon, ctx, look)
        }
        return FieldContent.Values(
            name = ctx.names.name(d.label),
            icons = d.icons,
            main = MainText.Text(d.mainText, live = true),
            second = zone ?: d.secondText?.let { Second.Text(it, d.secondIcon, live = true) },
            nameProbe = NameProbe(d.mainText, d.zone?.let { zoneText(it, ctx) } ?: d.secondText),
            widest = d.main?.let(ctx.catalogue::byId)
                ?.takeIf { zone != null && look == ZoneLook.BAR }
                ?.let { WidestText.of(it, ctx.units) },
            mainRoom = d.main?.let(ctx.catalogue::byId)
                ?.takeIf { d.second != null }?.let { WidestText.typical(it, ctx.units) },
        )
    }

    /**
     * [style] as the engine takes it: the style of all Blends, or for a Blend with settings of its
     * own that style with them over it (`withOwn`, KE-199). The icons are always on: Data icons is
     * not offered, so [AppSettings.dataIcons] is not read. Secondary font is Header's alone:
     * Baseline always draws the second value in the Value font, whatever is stored.
     *
     * Main size is Baseline's only: a Header field is always Per field, whatever the rider's Main
     * size (KE-105). Header's main is as large as the cell's height lets it be for nearly every
     * value, so Same for all took a few px off at most. The stored setting stays, for a switch
     * back to Baseline. The engine plans a Header field at Per field too (`FieldEngine.placed`),
     * so this stays as a second guard. It also gives Per field to the pair beside a wind dial or
     * a gear ladder, which the engine plans at the style's Main size.
     *
     * Long names is Baseline's only too: a Header field always shortens a long name (KE-163). The
     * line of a Header name is where the second value may stand, so a wrapped name left Above name
     * without effect. The stored setting stays, for a switch back to Baseline.
     *
     * Bold main value and Bold second value pass as their steps under both layouts: one stored
     * pick serves Baseline and Header, so it follows a change of layout.
     *
     * Icons: each style has its own lap average bar (KE-141), Header's
     * [StyleSettings.headerLapAvgBar] and Baseline's [StyleSettings.lapAvgBar]. Every mark of a
     * value icon stands at its one place (KE-145), so no setting says where.
     *
     * [all]: the style of all Blends, for a Blend with settings of its own. Main size Same for all
     * then gives it the size of the others ([FieldStyle.ofAll]), read as Baseline reads it: the
     * others may be Header fields. How a zone looks changes no size, so there the others have it
     * the Blend's way (KE-206).
     *
     * Zone look is part of the style the engine takes, and how far through the zone the rider is
     * part of the content: give the same [StyleSettings.zoneLook] to both.
     */
    fun style(
        style: StyleSettings,
        app: AppSettings,
        all: StyleSettings = style,
    ): FieldStyle {
        val own = plain(style)
        if (own.mainSize != MainSize.SAME) return own
        val others = all.copy(
            layout = style.layout,
            zoneLook = style.zoneLook,
            zoneNumber = style.zoneNumber,
            averageBar = style.averageBar,
            over1000 = style.over1000,
            barOneColour = style.barInOneColour,
            zoneMain = style.zoneMain,
        )
        return own.copy(ofAll = plain(others).takeIf { it != own })
    }

    private fun plain(style: StyleSettings): FieldStyle {
        val header = style.layout == Layout.HEADER
        return FieldStyle(
            layout = style.layout,
            iconOrder = style.iconOrder,
            secondarySize = style.secondarySize.step,
            line = style.secondaryLine,
            longNames = if (header) LongNames.SHORTEN else style.longNames,
            mainSize = if (header) MainSize.PER_FIELD else style.mainSize,
            zoneBar = style.zoneLook == ZoneLook.BAR,
            dataIcons = true,
            lapAvgBar = if (header) style.headerLapAvgBar else style.lapAvgBar,
            secondaryFont = if (header) style.secondaryFont else SecondaryFont.VALUE,
            mainBold = style.mainBold.step,
            secondBold = style.secondBold.step,
            zoneNumber = style.zoneNumber,
            averageBar = style.averageBar,
            over1000 = style.over1000,
            barOneColour = style.barInOneColour,
            zoneMain = style.zoneMain,
        )
    }

    /**
     * The style of a specialty field of [kind] ([asSpecial]), where [style] is that of all Blends,
     * or for a field with settings of its own that style with them over it (KE-209), and [all] that
     * of all Blends.
     *
     * A Trio is laid out as Header (KE-201). In a field so high that each card is a row of its
     * own, a row is as a Blend there: it has [style] as it is ([FieldStyle.inRows]). A field of one
     * value is as a Blend in every cell, and its zones are always a bar (KE-206).
     *
     * In the bars of these fields the rider's zone is as wide for power as for heart rate
     * ([FieldStyle.zonesAlike]): [style] above has it not.
     */
    fun specialStyle(
        style: StyleSettings,
        app: AppSettings,
        all: StyleSettings = style,
        kind: SpecialId? = SpecialIds.TRIO,
    ): FieldStyle = when (kind) {
        SpecialIds.HEART_RATE, SpecialIds.POWER ->
            style(style.asSpecial(kind), app, all).copy(zonesAlike = true)
        else -> {
            val cards = style(style.asSpecial(kind), app).copy(zonesAlike = true)
            val rows = style(style, app, all).copy(zonesAlike = true)
            cards.copy(inRows = rows.takeIf { it != cards })
        }
    }

    /** [specialStyle] of the field [config], with the settings a Trio has beside its style. */
    fun specialStyle(
        config: SpecialConfig,
        style: StyleSettings,
        app: AppSettings,
        all: StyleSettings = style,
    ): FieldStyle {
        val drawn = specialStyle(style, app, all, config.kind)
        if (config.zoneKind != null) return drawn
        fun FieldStyle.own() = copy(
            secondIcon = config.secondIcon,
            averageTitle = config.averageTitle,
            averageAsName = config.averageAsName(style),
        )
        return drawn.own().copy(inRows = drawn.inRows?.own())
    }

    /**
     * The colours of [style], as [FieldAssembler.style] gives the rest of it. A bar without its
     * number has nothing in white, so its colours stay as bright as they are.
     */
    fun palette(style: StyleSettings, theme: Theme): PaletteSpec = PaletteSpec(
        theme = theme,
        colour = style.colour,
        highlight = style.highlight,
        zoneColours = style.zoneColours,
        zoneTint = style.zoneTint,
        mainTone = style.mainTone,
        lastZones = style.lastZones && (style.zoneLook != ZoneLook.BAR || style.zoneNumber),
    )

    /** [palette] of the specialty field [config], whose zones look as [asSpecial] has it. */
    fun specialPalette(
        config: SpecialConfig,
        style: StyleSettings,
        theme: Theme,
        catalogue: Catalogue,
    ): PaletteSpec = palette(style.asSpecial(config, catalogue), theme)
}

/**
 * Everything [FieldAssembler] needs beside the field's record and its readings. [names] and
 * [fieldStrings] are in the field-names language: never pass the app-language strings as
 * [fieldStrings]. [clock24h] `true`: clock values in 24 h. [zone]: the rider's time zone, in
 * which a clock value shows its time of day. [limits]: those of the rider's zones; `null` while the
 * Karoo has not sent the profile, when nobody knows whether there are any (KE-206).
 */
data class AssembleCtx(
    val units: UnitPrefs,
    val zones: ZoneCounts,
    val names: FieldNames,
    val fieldStrings: Strings,
    val catalogue: Catalogue,
    val app: AppSettings,
    val clock24h: Boolean,
    val zone: ZoneId,
    val limits: ZoneLimits? = null,
)

private val NOT_YET = Reading.NoData(Why.NOT_YET)

/** The zones a sample counts in, whatever the rider's profile has. */
private val SAMPLE_ZONES = ZoneCounts(hr = 5, power = 7)

/** The limits of the [SAMPLE_ZONES], made up. */
internal val SAMPLE_LIMITS = ZoneLimits(
    hr = listOf(0..124, 125..151, 152..165, 166..178, 179..205),
    power = listOf(0..150, 151..206, 207..247, 248..288, 289..329, 330..412, 413..600),
)

/** The catalogue rows of a Blend. [second] `null`: a Single shot. */
private class ValuePair(val main: ValueDef, val second: ValueDef?) {
    /** Two durations in hours and minutes, both. Any other pair, and a Single shot: `false`. */
    fun inHours(unit: PairUnit, main: Length, second: Length): Boolean =
        this.second != null && this.main.format == FormatId.DURATION &&
            this.second.format == FormatId.DURATION &&
            unit.inHours(this.main.id to this.second.id, main, second)
}

/**
 * The length of [reading] in the base unit of [def]: a held one's last number. A stopped one had a
 * number this ride; any other without one never had one this ride ([Reading]).
 */
private fun lengthOf(def: ValueDef?, reading: Reading?): Length {
    val live = when (reading) {
        is Reading.Live -> reading
        is Reading.Held -> reading.last
        is Reading.Stopped -> return Length.Gap
        Reading.Searching, Reading.NoSensor, is Reading.NoData, null -> return Length.None
    }
    return if (def == null || !live.value.isFinite()) {
        Length.Gap
    } else {
        Length.Of(RawUnits.of(def).toBase(live.value))
    }
}

private fun lengthOf(sample: Sample?): Length =
    (sample as? Sample.Duration)?.let { Length.Of(it.seconds) } ?: Length.None

private fun live(
    pair: ValuePair,
    main: Reading?,
    second: Reading?,
    ctx: AssembleCtx,
    unit: PairUnit,
    look: ZoneLook,
): FieldContent.Values {
    val hours = pair.inHours(unit, lengthOf(pair.main, main), lengthOf(pair.second, second))
    return values(
        pair,
        mainOf(pair.main, main ?: NOT_YET, ctx, hours),
        pair.second?.let { secondOf(it, second ?: NOT_YET, ctx, hours, look) },
        ctx,
        look,
    )
}

/** The samples of [config], the house blend's own where it is one. */
private fun sampled(
    config: FieldConfig,
    pair: ValuePair,
    ctx: AssembleCtx,
    look: ZoneLook,
): FieldContent.Values {
    val blend = ctx.catalogue.blendOf(config.main, config.second)
    val main = blend?.mainSample ?: pair.main.sample
    val second = blend?.secondSample ?: pair.second?.sample
    val hours = pair.inHours(PairUnit(), lengthOf(main), lengthOf(second))
    return values(
        pair,
        mainSample(pair.main, main, ctx, hours),
        pair.second?.let { secondSample(it, second ?: it.sample, ctx, hours, look) },
        ctx,
        look,
    )
}

/**
 * The catalogue rows of each card [shown], `null` for an empty one; `null` where the place shows no
 * field.
 */
private fun cardsOf(
    config: SpecialConfig,
    shown: List<FieldConfig>,
    ctx: AssembleCtx,
): List<ValuePair?>? {
    if (!config.pours(ctx.catalogue)) return null
    return shown.map { pairOf(it, ctx.catalogue) }
}

/** Whether the second value is a zone, drawn as a bar. */
private fun ValuePair.hasABar(look: ZoneLook): Boolean =
    look == ZoneLook.BAR && second?.zoneKind != null

/** The names on the cards of a specialty field. */
private class CardFieldNames(private val names: FieldNames, private val how: CardNames) :
    FieldNames by names {
    override fun name(id: FieldNameId): FieldName = when (how) {
        CardNames.SHORT -> names.card(id)
        // No short step: Header draws a name that has none in the size that fits.
        CardNames.SMALLER -> FieldName(names.name(id).full, emptyList())
    }
}

/** `null`: the Blend is unset. */
private fun pairOf(config: FieldConfig, catalogue: Catalogue): ValuePair? {
    if (!config.pours(catalogue)) return null
    val main = config.main?.let(catalogue::byId) ?: return null
    return ValuePair(main, config.second?.let(catalogue::byId))
}

/** The placeholder. [taps]: a tap on the field opens its page, and the hint says so. */
private fun unset(name: String, ctx: AssembleCtx, taps: Boolean): FieldContent = FieldContent.Unset(
    name = FieldName(name, shorts = emptyList()),
    glyph = IconIds.DP_GLYPH,
    hint = ctx.fieldStrings[if (taps) StringIds.FIELD_HINT_TAP else StringIds.FIELD_HINT],
    hintShort = ctx.fieldStrings[
        if (taps) StringIds.FIELD_HINT_TAP_SHORT else StringIds.FIELD_HINT_SHORT,
    ],
)

/**
 * The name probe holds the catalogue's samples, also in a house blend, so a name does not change
 * when a live value gains a digit.
 */
private fun values(
    pair: ValuePair,
    main: MainText,
    second: Second?,
    ctx: AssembleCtx,
    look: ZoneLook,
): FieldContent.Values = FieldContent.Values(
    name = ctx.names.name(pair.main.fieldName),
    icons = pair.main.icons,
    main = main,
    second = second,
    nameProbe = NameProbe(
        main = probeText(pair.main.sample, ctx),
        second = pair.second?.let { probeText(it.sample, ctx) },
    ),
    mainRoom = pair.second?.let { WidestText.typical(pair.main, ctx.units) },
).let { if (pair.hasABar(look)) it.besideABar(pair, ctx) else it }

/** These values with the room their main may need, which a zone bar keeps clear of (KE-206). */
private fun FieldContent.Values.besideABar(
    pair: ValuePair,
    ctx: AssembleCtx,
): FieldContent.Values = copy(widest = WidestText.of(pair.main, ctx.units))

/** These values of card [i] of a Trio, with a bar of its own where [config] has it there. */
private fun FieldContent.Values.withBarOf(
    config: SpecialConfig,
    i: Int,
    limits: ZoneLimits?,
    pair: ValuePair?,
    ctx: AssembleCtx,
): FieldContent.Values {
    val kind = config.barOf(i) ?: return this
    return withZones(kind, limits, checkNotNull(pair), ctx)
}

/**
 * These values with the bar of the rider's zones [kind] (KE-206): where the number stands, and
 * where the average does, both read as they are shown. While a value has no number its place is
 * empty. Before the profile is there the bar has the zones of a sample, empty, so that it does not
 * come later than the numbers. Without zones in the profile they stay as they are.
 */
private fun FieldContent.Values.withZones(
    kind: ZoneKind,
    limits: ZoneLimits?,
    pair: ValuePair,
    ctx: AssembleCtx,
): FieldContent.Values {
    val zones = limits?.of(kind)
    if (zones != null && !ZoneRule.usable(zones)) return this
    fun spot(text: String?): ZoneSpot? {
        val shown = text?.toIntOrNull() ?: return null
        return zones?.let { ZoneRule.spot(shown, it) }
    }
    val bar = ZoneBar(
        kind = kind,
        of = zones?.size ?: SAMPLE_ZONES.of(kind),
        now = spot((main as? MainText.Text)?.text),
        average = spot((second as? Second.Text)?.text),
    )
    return besideABar(pair, ctx).copy(bar = bar)
}

private fun probeText(sample: Sample, ctx: AssembleCtx): String = when (sample) {
    is Sample.Text -> sample.text
    is Sample.Duration -> Formatter.durationText(sample.seconds)
    is Sample.Zone -> zoneText(sample.n, ctx)
}

private fun zoneText(n: Int, ctx: AssembleCtx): String = "${ctx.names.zoneWord} $n"

/**
 * A kept value ([ValueDef.keepsLast]) shows its last number as live. Without a number the main
 * shows the Karoo's word for the cause, or `--` where the Karoo has none.
 */
private fun mainOf(
    def: ValueDef,
    reading: Reading,
    ctx: AssembleCtx,
    hours: Boolean,
): MainText = when (reading) {
    is Reading.Live -> mainNumber(def, reading, ctx, hours)
    is Reading.Held ->
        if (def.keepsLast) {
            mainNumber(def, reading.last, ctx, hours)
        } else {
            words(StringIds.FIELD_SEARCHING, ctx)
        }
    is Reading.Stopped -> words(StringIds.FIELD_SEARCHING, ctx)
    Reading.Searching, Reading.NoSensor -> neverHadOne(def, ctx)
    is Reading.NoData -> when (reading.why) {
        Why.NO_ROUTE -> words(StringIds.FIELD_NO_ROUTE, ctx)
        // It says what comes, not what is wrong: a second value's number takes its room.
        Why.NO_LAP_YET ->
            MainText.Words(ctx.fieldStrings[StringIds.FIELD_NO_LAPS_YET], yields = true)
        Why.IDLE -> neverHadOne(def, ctx)
        Why.NO_KEY -> if (def.warmsUp) MainText.Dashes else neverHadOne(def, ctx)
        Why.NOT_YET, Why.NO_POI_AHEAD, Why.OFF_CLIMB, Why.NO_WORKOUT, Why.NO_PROFILE ->
            MainText.Dashes
    }
}

/** The stream has no reason of its own, so what the value needs picks the word. */
private fun neverHadOne(def: ValueDef, ctx: AssembleCtx): MainText = when (def.needs) {
    Need.ROUTE -> words(StringIds.FIELD_NO_ROUTE, ctx)
    Need.GPS -> words(StringIds.FIELD_NO_GPS_SIGNAL, ctx)
    Need.SENSOR -> words(StringIds.FIELD_NO_SENSOR, ctx)
    Need.WORKOUT, Need.NONE -> MainText.Dashes
}

private fun words(id: StringId, ctx: AssembleCtx): MainText = MainText.Words(ctx.fieldStrings[id])

private fun mainNumber(
    def: ValueDef,
    live: Reading.Live,
    ctx: AssembleCtx,
    hours: Boolean,
): MainText = when (val shown = shownOf(def, live, ctx, hours)) {
    is Shown.Text -> MainText.Text(shown.text, live = true)
    is Shown.Zone -> ZONE_AS_MAIN
}

private fun shownOf(def: ValueDef, live: Reading.Live, ctx: AssembleCtx, hours: Boolean): Shown =
    Formatter.format(def, live, ctx.units, ctx.clock24h, ctx.zone, hours)

private fun mainSample(
    def: ValueDef,
    sample: Sample,
    ctx: AssembleCtx,
    hours: Boolean,
): MainText = when (sample) {
    is Sample.Text -> MainText.Text(sampleText(def, sample, ctx), live = true)
    is Sample.Duration ->
        MainText.Text(Formatter.durationText(sample.seconds, hours), live = true)
    is Sample.Zone -> ZONE_AS_MAIN
}

/** A zone is a second value only. A record that has one as its main still draws a field. */
private val ZONE_AS_MAIN: MainText = MainText.Dashes

/** A kept value shows its last number; a live reading's blip keeps only the fit of its last. */
private fun secondOf(
    def: ValueDef,
    reading: Reading,
    ctx: AssembleCtx,
    hours: Boolean,
    look: ZoneLook,
): Second = when (reading) {
    is Reading.Live -> secondNumber(def, reading, ctx, hours, look)
    is Reading.Held -> {
        val last = secondNumber(def, reading.last, ctx, hours, look)
        if (def.keepsLast || last is Second.Missing) last else Second.Held(last)
    }
    is Reading.Stopped, Reading.Searching, Reading.NoSensor, is Reading.NoData ->
        def.zoneKind?.let { missingZone(it, def.secondIcon, ctx, look) }
            ?: Second.Missing(def.secondIcon)
}

private fun secondNumber(
    def: ValueDef,
    live: Reading.Live,
    ctx: AssembleCtx,
    hours: Boolean,
    look: ZoneLook,
): Second = when (val shown = shownOf(def, live, ctx, hours)) {
    is Shown.Text -> Second.Text(shown.text, def.secondIcon, live = true)
    is Shown.Zone -> zone(shown, ctx.zones, def.secondIcon, ctx, look)
}

private fun secondSample(
    def: ValueDef,
    sample: Sample,
    ctx: AssembleCtx,
    hours: Boolean,
    look: ZoneLook,
): Second = when (sample) {
    is Sample.Text -> Second.Text(sampleText(def, sample, ctx), def.secondIcon, live = true)
    is Sample.Duration -> Second.Text(
        Formatter.durationText(sample.seconds, hours),
        def.secondIcon,
        live = true,
    )
    is Sample.Zone -> {
        val kind = requireNotNull(def.zoneKind) {
            "FieldAssembler: ${def.id.value} has a zone sample and no zone stream"
        }
        zoneSample(sample, kind, def.secondIcon, ctx, look)
    }
}

private fun zoneSample(
    sample: Sample.Zone,
    kind: ZoneKind,
    icon: IconId?,
    ctx: AssembleCtx,
    look: ZoneLook,
): Second = zone(Shown.Zone(sample.n, sample.tenth, kind), SAMPLE_ZONES, icon, ctx, look)

/** Samples are written in 24 h. The format decides, not the text: only a clock value turns. */
private fun sampleText(def: ValueDef, sample: Sample.Text, ctx: AssembleCtx): String =
    if (def.format == FormatId.CLOCK) {
        Formatter.clockText(sample.text, ctx.clock24h)
    } else {
        sample.text
    }

/**
 * The zone [shown] of the rider's zones, clamped to them: under the first it is at the first one's
 * start, over the last at the last one's end. Without zones of its kind it is missing.
 */
private fun zone(
    shown: Shown.Zone,
    zones: ZoneCounts,
    icon: IconId?,
    ctx: AssembleCtx,
    look: ZoneLook,
): Second {
    val count = zones.of(shown.kind)
    if (count < 1) return missingZone(shown.kind, icon, ctx, look)
    val tenth = when {
        shown.n < 1 -> 0
        shown.n > count -> 9
        else -> shown.tenth
    }
    return Second.Zone(
        n = shown.n.coerceIn(1, count),
        of = count,
        kind = shown.kind,
        word = ctx.names.zoneWord,
        icon = icon,
        live = true,
        tenth = tenth.takeIf { look.hasTenth },
    )
}

/** Whether a field with this look shows how far through the zone the rider is. */
private val ZoneLook.hasTenth: Boolean
    get() = when (this) {
        ZoneLook.TEXT -> false
        ZoneLook.TENTHS, ZoneLook.BAR -> true
    }

/**
 * A missing zone and the chip it will have: of the rider's zones, or of a sample's without any. A
 * rider without such zones, or with zones that are all 0 ([ZoneRule.usable]), will have none, so no
 * bar waits for one ([Second.Missing.zones]).
 */
private fun missingZone(
    kind: ZoneKind,
    icon: IconId?,
    ctx: AssembleCtx,
    look: ZoneLook,
): Second.Missing {
    val own = ctx.zones.of(kind)
    val count = if (own >= 1) own else SAMPLE_ZONES.of(kind)
    val tenth = if (look.hasTenth) 0 else null
    val chip = Second.Zone(1, count, kind, ctx.names.zoneWord, icon, live = true, tenth = tenth)
    val limits = ctx.limits?.of(kind)
    val zones = limits == null || own >= 1 && ZoneRule.usable(limits)
    return Second.Missing(icon, zone = true, chip = chip, zones = zones)
}

private fun ZoneCounts.of(kind: ZoneKind): Int = when (kind) {
    ZoneKind.HR -> hr
    ZoneKind.POWER -> power
}

private val ValueDef.zoneKind: ZoneKind? get() = (source as? SourceDef.ZoneStream)?.kind

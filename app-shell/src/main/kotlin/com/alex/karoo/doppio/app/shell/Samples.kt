package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import java.time.ZoneOffset

/**
 * What a screen shows of a field: the one place a screen gets a shot. Every shot goes through
 * [FieldAssembler], in the style the page is about ([BuildCtx.style]) and in the palette of the
 * page it stands on (light, or dark at night), at the preview cell. Pure.
 *
 * Samples are fixed texts, so they count in metric units and in the zones of the examples:
 * 5 heart-rate zones and 7 power zones. Names and the field's own words are in the field-names
 * language ([BuildCtx.valueNames]); a clock follows [Env.clock24h].
 */
object Samples {
    /**
     * The rider's field of Blend [slot] with its samples and its tap icon. An empty Blend, or one
     * that holds a value this build does not know, is the empty cup; the record is not rewritten.
     * It is in the Blend's own style (KE-199), or in [style]: on a card what a pick would give it
     * ([BuildCtx.restyled], [BuildCtx.poured]).
     */
    fun ofSlot(
        ctx: BuildCtx,
        slot: Slot,
        style: StyleSettings = ctx.styleOf(slot),
    ): FieldShot {
        val config = ctx.ui.fields[slot.n - 1]
        if (config.isEmpty || !config.known(ctx.catalogue)) return emptyCup(ctx, style)
        val content = FieldAssembler.sample(slot, config, assemble(ctx), style.zoneLook)
        return shot(ctx, content, style).copy(tapIcon = TapMark.of(config))
    }

    /**
     * The specialty field of [slot], or the empty cup of a place without one ([special]). It is in
     * the field's own style (KE-209), or in [style]: on a card what a pick would give it.
     */
    fun ofSpecial(
        ctx: BuildCtx,
        slot: SpecialSlot,
        focus: Int? = null,
        style: StyleSettings = ctx.styleOf(slot),
    ): FieldShot {
        val config = ctx.ui.specials[slot.n - 1]
        if (!config.pours(ctx.catalogue)) return emptyCup(ctx)
        return special(ctx, slot, config, focus, style)
    }

    /**
     * The specialty field [config] with its samples, in the cell the app shows one in and in
     * [style]: a Trio in [SpecialCell], a field of one value in the cell of every preview, with its
     * tap icon (KE-206). [focus]: the card a page is about, the others are faint. [main]: another
     * number in place of the sample of a field of one value.
     */
    fun special(
        ctx: BuildCtx,
        slot: SpecialSlot,
        config: SpecialConfig,
        focus: Int? = null,
        style: StyleSettings = ctx.ui.style.withOwn(config.style),
        main: String? = null,
    ): FieldShot = FieldShot(
        content = FieldAssembler.specialSample(
            slot, config, assemble(ctx), focus, look = style.zoneLook, main = main,
        ),
        style = FieldAssembler.specialStyle(style, ctx.ui.app, all = ctx.ui.style, config.kind),
        palette = palette(ctx, style),
        cellKey = if (config.zoneKind == null) SpecialCell.KEY else PreviewCell.KEY,
        tapIcon = TapMark.of(config),
    )

    /**
     * Heart rate or Power of [slot] on a ride through all its zones, up and back (KE-206), from its
     * sample. `null` for any other field, and with Reduce animation on.
     */
    fun ride(ctx: BuildCtx, slot: SpecialSlot): FieldLoop? {
        val config = ctx.ui.specials[slot.n - 1]
        val kind = config.zoneKind
        if (kind == null || !config.pours(ctx.catalogue) || ctx.ui.app.reduceAnimation) return null
        val style = ctx.styleOf(slot)
        val numbers = listOf(null) + Specialty.RIDES.getValue(kind).map(Int::toString)
        val frames = numbers.map { special(ctx, slot, config, style = style, main = it) }
        return FieldLoop(frames, RIDE_FRAME_MS)
    }

    /**
     * The specialty field Heart rate as an example of the settings of a zone bar, whatever the
     * rider's fields are (KE-206): in the style the page is about ([BuildCtx.style]) with [patch]
     * over it. It alone shows all of them, the average's bar too.
     */
    fun zoneField(ctx: BuildCtx, patch: StylePatch? = null): FieldShot = special(
        ctx, SpecialSlot(1), Specialty.fresh(ctx, SpecialIds.HEART_RATE),
        style = ctx.style.withOwn(patch),
    )

    /**
     * A house blend with the blend's own samples, for its card: as a pick of it draws, for a card
     * of a specialty field in the style of its cards.
     */
    fun ofBlend(ctx: BuildCtx, blend: HouseBlend): FieldShot = shot(
        ctx,
        FieldAssembler.sample(
            ctx.route.slot ?: Slot(1),
            FieldConfig(main = blend.main, second = blend.second),
            assemble(ctx),
            ctx.style.zoneLook,
        ),
        ctx.style,
    )

    /**
     * One example field of the design. [patch] forces style values; everything it does not name
     * follows the style the page is about ([BuildCtx.style]), the look of a zone too.
     */
    fun demo(ctx: BuildCtx, d: DemoField, patch: StylePatch? = null): FieldShot {
        val style = ctx.style.withOwn(patch)
        return FieldShot(
            content = FieldAssembler.demo(d, assemble(ctx), style.zoneLook),
            style = FieldAssembler.style(style, ctx.ui.app),
            palette = palette(ctx, style),
            extra = d.extra,
        )
    }

    /**
     * Zone chip [n] of [of] of [kind] alone, at [sizePx], with its number alone: an example of the
     * zone colours of the style the page is about ([BuildCtx.style]), in the page's palette, with
     * the zone word of the field-names language.
     */
    fun chip(ctx: BuildCtx, kind: ZoneKind, n: Int, of: Int, sizePx: Int): ChipShot = ChipShot(
        zone = Second.Zone(n, of, kind, ctx.names.zoneWord, icon = null, live = true),
        sizePx = sizePx,
        palette = palette(ctx),
    )

    /**
     * One zone bar of [of] zones of [kind] alone, [w] × [h] px, every zone filled (KE-206): an
     * example of the zone colours, as [chip].
     */
    fun bar(ctx: BuildCtx, kind: ZoneKind, of: Int, w: Int, h: Int): BarShot =
        BarShot(kind, of, w, h, palette(ctx))

    /** The empty cup in [style]: the page's palette, the words Empty cup. */
    fun emptyCup(ctx: BuildCtx, style: StyleSettings = ctx.style): FieldShot = FieldShot(
        content = null,
        style = FieldAssembler.style(style, ctx.ui.app),
        palette = palette(ctx, style),
        emptyWords = ctx.t[StringIds.EMPTY_CUP],
    )

    /** A Blend's field: under Main size Same for all it is as large as those of all Blends. */
    private fun shot(
        ctx: BuildCtx,
        content: FieldContent,
        style: StyleSettings,
    ) = FieldShot(
        content = content,
        style = FieldAssembler.style(style, ctx.ui.app, all = ctx.ui.style),
        palette = palette(ctx, style),
    )

    /** The colours of a field in [style] on a page of [ctx]: dark at night, as on the ride. */
    fun palette(ctx: BuildCtx, style: StyleSettings = ctx.style): PaletteSpec =
        FieldAssembler.palette(style, if (ctx.night) Theme.DARK else Theme.LIGHT)

    private fun assemble(ctx: BuildCtx) = AssembleCtx(
        units = METRIC,
        zones = SAMPLE_ZONES,
        names = ctx.names,
        fieldStrings = ctx.valueNames,
        catalogue = ctx.catalogue,
        app = ctx.ui.app,
        clock24h = ctx.env.clock24h,
        zone = SAMPLE_TIME_ZONE,
    )

    /** How long a number of a [ride] stands: a little less than the Karoo's second. */
    private const val RIDE_FRAME_MS = 800

    private val METRIC = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)

    /** The zones of the design's examples: 5 heart-rate zones, 7 power zones. */
    private val SAMPLE_ZONES = ZoneCounts(hr = 5, power = 7)

    /** A sample is a time of day already, so no zone moves it. */
    private val SAMPLE_TIME_ZONE = ZoneOffset.UTC
}

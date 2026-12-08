package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import java.time.ZoneOffset

/**
 * What a screen shows of a field: the one place a screen gets a shot. Every shot goes through
 * [FieldAssembler], in the rider's style and in the light palette (the app has one theme), at
 * the preview cell. Pure.
 *
 * Samples are fixed texts, so they count in metric units and in the zones of the examples:
 * 5 heart-rate zones and 7 power zones. Names and the field's own words are in the field-names
 * language ([BuildCtx.valueNames]); a clock follows [Env.clock24h].
 */
object Samples {
    /**
     * The rider's field of Blend [slot] with its samples. An empty Blend, or one that holds a value
     * this build does not know, is the empty cup; the record is not rewritten.
     */
    fun ofSlot(ctx: BuildCtx, slot: Slot): FieldShot {
        val config = ctx.ui.fields[slot.n - 1]
        if (config.isEmpty || !config.known(ctx.catalogue)) return emptyCup(ctx)
        return shot(ctx, FieldAssembler.sample(slot, config, assemble(ctx)))
    }

    /** A house blend with the blend's own samples, for its card. */
    fun ofBlend(ctx: BuildCtx, blend: HouseBlend): FieldShot = shot(
        ctx,
        FieldAssembler.sample(
            ctx.route.slot ?: Slot(1),
            FieldConfig(main = blend.main, second = blend.second),
            assemble(ctx),
        ),
    )

    /**
     * A pair of catalogue values with their own samples, [patch] on the rider's style as for
     * [demo]: an example that no design row holds.
     */
    fun ofPair(
        ctx: BuildCtx,
        main: ValueId,
        second: ValueId,
        patch: StylePatch? = null,
    ): FieldShot =
        FieldShot(
            content = FieldAssembler.sample(
                ctx.route.slot ?: Slot(1),
                FieldConfig(main = main, second = second),
                assemble(ctx),
            ),
            style = FieldAssembler.style(ctx.ui.style, ctx.ui.app, patch),
            palette = light(ctx.ui.style.patched(patch)),
        )

    /**
     * One example field of the design. [patch] forces style values; everything it does not name
     * follows the rider's style. Its colour keys go into the palette, its other keys into the
     * field's style.
     */
    fun demo(ctx: BuildCtx, d: DemoField, patch: StylePatch? = null): FieldShot = FieldShot(
        content = FieldAssembler.demo(d, assemble(ctx)),
        style = FieldAssembler.style(ctx.ui.style, ctx.ui.app, patch),
        palette = light(ctx.ui.style.patched(patch)),
        extra = d.extra,
    )

    /**
     * Zone chip [n] of [of] of [kind] alone, at [sizePx]: the meter from the rider's style, the
     * zone word of the field-names language, the light palette.
     */
    fun chip(ctx: BuildCtx, kind: ZoneKind, n: Int, of: Int, sizePx: Int): ChipShot = ChipShot(
        zone = Second.Zone(n, of, kind, ctx.names.zoneWord, icon = null, live = true),
        sizePx = sizePx,
        meter = ctx.ui.style.zoneMeter,
        palette = light(ctx.ui.style),
    )

    /** The empty cup of no Blend: the rider's style, the light palette, the words Empty cup. */
    fun emptyCup(ctx: BuildCtx): FieldShot = FieldShot(
        content = null,
        style = FieldAssembler.style(ctx.ui.style, ctx.ui.app),
        palette = light(ctx.ui.style),
        emptyWords = ctx.t[StringIds.EMPTY_CUP],
    )

    private fun shot(ctx: BuildCtx, content: FieldContent) =
        FieldShot(
            content = content,
            style = FieldAssembler.style(ctx.ui.style, ctx.ui.app),
            palette = light(ctx.ui.style),
        )

    private fun light(style: StyleSettings): PaletteSpec =
        FieldAssembler.palette(style, Theme.LIGHT)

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

    /** The style with the patch's colour keys, the keys the palette reads. */
    private fun StyleSettings.patched(patch: StylePatch?): StyleSettings = if (patch == null) {
        this
    } else {
        copy(
            colour = patch.colour ?: colour,
            highlight = patch.highlight ?: highlight,
            zoneColours = patch.zoneColours ?: zoneColours,
            zoneTint = patch.zoneTint ?: zoneTint,
            mainTone = patch.mainTone ?: mainTone,
        )
    }

    private val METRIC = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)

    /** The zones of the design's examples: 5 heart-rate zones, 7 power zones. */
    private val SAMPLE_ZONES = ZoneCounts(hr = 5, power = 7)

    /** A sample is a time of day already, so no zone moves it. */
    private val SAMPLE_TIME_ZONE = ZoneOffset.UTC
}

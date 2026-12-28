package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_PAIR_H
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.StripIds
import com.alex.karoo.doppio.app.shell.blocks.ZONE_LOOKS
import com.alex.karoo.doppio.app.shell.blocks.ctx
import com.alex.karoo.doppio.app.shell.blocks.examplePair
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.newInEyebrow
import com.alex.karoo.doppio.app.shell.blocks.optionStrip
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.blocks.switchRow
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `setupZones`, Zones, the last step before All set, and `zonesNew`, the same page among
 * the [UpdatePages], as zones look new since 1.1.0 (KE-214): a heart-rate and a power example,
 * then Zone colours and Zone look (KE-206) as segmented controls, and the switch Zone tint. The
 * page fits one screen: a strip's name is on one line in every language.
 *
 * While examples may move, both examples climb from zone 1 to their top zone in one cycle;
 * else they hold the still frame. They follow every change at once: a new choice applies and
 * keeps the focus, the choice already picked moves it to Next, a switch always keeps it.
 *
 * Zone tint changes Shades and One colour only, and only while Highlight is on the main value:
 * otherwise it is greyed and no stop, and a tap on it says why.
 */
object ZonesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val style = ctx.ui.style
        val update = ctx.route.screen == ScreenId.ZONES_NEW
        val next = if (update) {
            UpdatePages.next(ctx)
        } else {
            NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
                Outcome(go = Route(ScreenId.DONE))
            }
        }
        return firstRunPage(
            ctx,
            skip = SkipKind.SETUP.takeUnless { update },
            next = next,
            start = StopId("$KEY-${ZONE_COLOURS.indexOf(style.zoneColours)}"),
            back = !update || !ctx.root,
            version = ctx.env.versionName.takeUnless { update },
        ) {
            if (update) newInEyebrow()
            val desc = if (update) StringIds.ZONES_NEW_DESC else StringIds.SETUP_ZONES_DESC
            setupHeading(ctx.t[StringIds.SETUP_ZONES_HEADING])
            fixedText("desc", SETUP_DESC, TextStyle.SMALL, ctx.t[desc])
            examplePair(
                a = Samples.demo(ctx, DemoFieldsGen.of("${EXAMPLE}_a")),
                b = Samples.demo(ctx, DemoFieldsGen.of("${EXAMPLE}_b")),
                spoken = ctx.t[StringIds.SETUP_ZONES_EXAMPLE_LABEL],
                // Part of how the step explains zones: never stilled (KE-94).
                loop = loop(ctx),
            )
            y = CONTROLS_Y
            colours(this, ctx, style)
            looks(this, ctx, style)
            zoneTint(this, ctx, style)
        }
    }

    private fun colours(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = strip(
        col, ctx, KEY, StringIds.ZONE_COLOURS, ZONE_COLOURS.map { ctx.t[wordOf(it)] },
        current = ZONE_COLOURS.indexOf(style.zoneColours),
    ) { k -> copy(zoneColours = ZONE_COLOURS[k]) }

    /** Zone look, as on Style: both examples show their zone the way it says. */
    private fun looks(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) = strip(
        col, ctx, LOOK_KEY, StringIds.ZONE_LOOK, ZONE_LOOKS.map { ctx.t[it.second] },
        current = ZONE_LOOKS.indexOfFirst { it.first == style.zoneLook },
    ) { k -> copy(zoneLook = ZONE_LOOKS[k].first) }

    /**
     * The strip [key] of the setting [name]. A new choice keeps the focus and writes [pick] of its
     * place; the choice already picked moves the focus to Next.
     */
    private fun strip(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: StringId,
        words: List<String>,
        current: Int,
        pick: StyleSettings.(Int) -> StyleSettings,
    ) = optionStrip(
        col, StripIds(name = "l-$key", box = "seg-$key", stops = key), ctx.t[name], words, current,
        gapAfter = AFTER_STRIP,
    ) { c, k ->
        if (k == current) {
            Outcome(focus = NEXT)
        } else {
            c.editor.style { it.pick(k) }
            null
        }
    }

    /**
     * Zone tint: On is Always colour, Off is Follow highlight, and the row's line says which.
     * Greyed with the Karoo's zone colours or with Highlight on the second value.
     */
    private fun zoneTint(col: Column<BuildCtx>, ctx: BuildCtx, style: StyleSettings) {
        val always = style.zoneTint == ZoneTint.ALWAYS_COLOUR
        val can = style.zoneColours != ZoneColours.KAROO && style.highlight == Highlight.MAIN
        switchRow(
            col,
            id = "sZt",
            title = ctx.t[StringIds.ZONE_TINT],
            help = ctx.t[if (always) StringIds.ALWAYS_COLOUR else StringIds.FOLLOW_HIGHLIGHT],
            on = always,
            unavailable = if (can) null else ctx.t[StringIds.STATE_UNAVAILABLE],
        ) { c -> c.editor.style { it.copy(zoneTint = flipped(it.zoneTint)) } }
        if (!can) {
            val why = Said(StringIds.SAID_ZONE_TINT_UNAVAILABLE)
            col.touch(TouchTarget(ElementId("sZt")) { Outcome(say = why) })
        }
    }

    /** Zone tint as the switch turns it: Always colour is On. */
    private fun flipped(tint: ZoneTint) = when (tint) {
        ZoneTint.ALWAYS_COLOUR -> ZoneTint.FOLLOW_HIGHLIGHT
        ZoneTint.FOLLOW_HIGHLIGHT -> ZoneTint.ALWAYS_COLOUR
    }

    /** The frames of the zone loop: every zone of each example, from its demo rows. */
    private fun loop(ctx: BuildCtx) = ZoneLoop(
        a = frames(ctx, "${EXAMPLE}_a"),
        b = frames(ctx, "${EXAMPLE}_b"),
        cycleMs = CYCLE_MS,
    )

    private fun frames(ctx: BuildCtx, key: String): List<FieldShot> =
        generateSequence(1) { it + 1 }
            .map { "${key}_z$it" }
            .takeWhile { it in DemoFieldsGen.all }
            .map { Samples.demo(ctx, DemoFieldsGen.of(it)) }
            .toList()

    /** The word of a zone colours option. */
    private fun wordOf(z: ZoneColours) = when (z) {
        ZoneColours.SHADES -> StringIds.SHADES
        ZoneColours.ONE -> StringIds.ONE_COLOUR
        // The Karoo's own colours. A stand-in: no key names this word yet, so it says the
        // colour's name, which reads Karoo in every language, until one does.
        ZoneColours.KAROO -> StringIds.COLOUR_KAROO
    }

    /** The options of the strip Zone colours, in their order on it. */
    private val ZONE_COLOURS = listOf(ZoneColours.SHADES, ZoneColours.ONE, ZoneColours.KAROO)

    /** A strip's key: its label `l-zc`, its box `seg-zc`, its options `zc-0` … */
    private const val KEY = "zc"
    private const val LOOK_KEY = "zl"

    /** The example's rows in the demo fields: `_a` and `_b`, and `_z<n>` for zone n. */
    private const val EXAMPLE = "setupZones_pv"

    /** One cycle of the zone loop. */
    private const val CYCLE_MS = 3500

    /**
     * The controls 8 px under the example, where the design has 16: so the page fits one screen
     * with the setting's name at 34 px and the line under the heading at 23.
     */
    private const val CONTROLS_Y = (Dims.SETUP_CONTENT_Y + EXAMPLE_PAIR_H + 8).toDouble()

    /** Under a strip, over the next one or the switch. */
    private const val AFTER_STRIP = 12
}

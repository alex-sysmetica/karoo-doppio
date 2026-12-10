package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.ctx
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.segWidths

/**
 * The screen `setupZones`, Zones: a heart-rate and a power example, then Zone colours as a
 * segmented control and the switches Zone tint and Zone meter. The page fits one screen.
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
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.SETUP_ICONS))
        }
        val start = StopId("$KEY-${ZONE_COLOURS.indexOf(style.zoneColours)}")
        return firstRunPage(ctx, SkipKind.SETUP, next, start) {
            heading(ctx.t[StringIds.SETUP_ZONES_HEADING])
            fixedText("desc", TextStyle.SMALL, ctx.t[StringIds.SETUP_ZONES_DESC], DESC)
            examplePair(
                a = Samples.demo(ctx, DemoFieldsGen.of("${EXAMPLE}_a")),
                b = Samples.demo(ctx, DemoFieldsGen.of("${EXAMPLE}_b")),
                spoken = ctx.t[StringIds.SETUP_ZONES_EXAMPLE_LABEL],
                // Part of how the step explains zones: never stilled (owner, 2026-12-07, KE-94).
                loop = loop(ctx),
            )
            y = CONTROLS_Y
            segmentedChoice(
                this,
                key = KEY,
                name = ctx.t[StringIds.ZONE_COLOURS],
                words = ZONE_COLOURS.map { ctx.t[wordOf(it)] },
                current = ZONE_COLOURS.indexOf(style.zoneColours),
            ) { c, k -> c.editor.style { it.copy(zoneColours = ZONE_COLOURS[k]) } }
            zoneTint(this, ctx, style)
            switchRow(
                this,
                id = "sZm",
                title = ctx.t[StringIds.ZONE_METER],
                help = ctx.t[StringIds.ZONE_METER_HELP],
                on = style.zoneMeter,
            ) { c -> c.editor.style { it.copy(zoneMeter = !it.zoneMeter) } }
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
            unavailable = if (can) null else UNAVAILABLE,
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
        // The Karoo's own colours. A stand-in: the design has no key for this word yet, so it
        // says the colour's name, which reads Karoo in every language, until the key arrives.
        ZoneColours.KAROO -> StringIds.COLOUR_KAROO
    }

    /** The options of Zone colours, in their order on the control. */
    private val ZONE_COLOURS = listOf(ZoneColours.SHADES, ZoneColours.ONE, ZoneColours.KAROO)

    /** The control's key: its label `l-zc`, its box `seg-zc`, its options `zc-0` … */
    private const val KEY = "zc"

    /** The example's rows in the demo fields: `_a` and `_b`, and `_z<n>` for zone n. */
    private const val EXAMPLE = "setupZones_pv"

    /** One cycle of the zone loop. */
    private const val CYCLE_MS = 3500

    /**
     * The controls 8 px under the example, where the design has 16: so the page fits one screen
     * with the setting's name at 34 px and the line under the heading at 23.
     */
    private const val CONTROLS_Y = 282.0

    /**
     * The spoken state of the greyed Zone tint. The design has no key for it yet: it says the
     * word in English in every language, and so does this page until the key arrives.
     */
    private const val UNAVAILABLE = "unavailable"
}

// The controls the setup's Zones and Icons pages share.

/**
 * A choice as a segmented control: its name `l-<key>` and the box `seg-<key>` with one stop per
 * option, `<key>-<k>`, on part k of the box. A new option is written through [pick] and the
 * focus stays; ● on the option already picked does [again]: on a setup page, the focus moves to
 * Next. Built as the setup's bold
 * strips (owner, 2026-12-09, KE-105): the box 12 px from the screen's edges, its name 12 px in
 * from the box, 6 px over it.
 */
internal fun segmentedChoice(
    col: Column<BuildCtx>,
    key: String,
    name: String,
    words: List<String>,
    current: Int,
    again: Outcome? = Outcome(focus = NEXT),
    pick: (BuildCtx, Int) -> Unit,
) {
    val ctx = col.ctx
    val label = Lines.split(name, TextStyle.TITLE, STRIP_W - 2 * NAME_IN, ctx.measure)
    col.add(
        Text(
            ElementId("l-$key"),
            Column.rect(
                Heights.text(TextStyle.TITLE, label.size),
                x = STRIP_X + NAME_IN,
                w = STRIP_W - 2 * NAME_IN,
            ),
            style = TextStyle.TITLE,
            lines = label,
        ),
        LABEL_GAP,
    )
    val box = ElementId("seg-$key")
    val room = STRIP_W - 2.0 * Dims.SEG_INSET - Dims.SEG_GAP * (words.size - 1)
    col.add(
        Segmented(
            id = box,
            rect = Column.rect(Dims.SEG_H.toDouble(), x = STRIP_X, w = STRIP_W),
            options = words,
            selected = current,
            widths = segWidths(words, room, ctx.measure),
        ),
        SEG_GAP_AFTER,
    )
    words.forEachIndexed { k, word ->
        val selected = k == current
        col.stop(
            Stop(
                id = StopId("$key-$k"),
                element = box,
                pill = if (selected) null else PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    word,
                    selected,
                    ctx.texts.positionOptionIn(k + 1, words.size, name),
                ),
                press = { c ->
                    if (selected) {
                        again
                    } else {
                        pick(c, k)
                        null
                    }
                },
            ),
        )
    }
}

/**
 * A switch row across the screen: [title], the line [help] under it, the toggle. ● flips it
 * through [press], and the focus stays. With [unavailable] it is greyed and no stop, and that
 * word is its spoken state. The row is a row's height, or as high as its lines need
 * ([Heights.row]). The kit's [rowList] gives the stop its pill; the toggle has no On / Off word
 * (owner, 2026-12-09, KE-105), so the texts run to 16 px before it.
 */
internal fun switchRow(
    col: Column<BuildCtx>,
    id: String,
    title: String,
    help: String,
    on: Boolean,
    unavailable: String? = null,
    press: (BuildCtx) -> Unit,
) {
    val ctx = col.ctx
    val titleLines = Lines.split(title, TextStyle.TITLE, SUB_W, ctx.measure)
    val sub = Lines.split(help, TextStyle.SUB, SUB_W, ctx.measure)
    val label = ctx.texts.joinPeriod(title, help)
    val h = Heights.row(titleLines.size, sub.size)
    val element = ElementId(id)
    val row = Row(
        id = element,
        rect = Column.rect(h, x = 0.0, w = Dims.SCREEN_W.toDouble()),
        kind = RowKind.SWITCH,
        icon = null,
        swatch = null,
        title = titleLines,
        sub = sub,
        on = on,
        toggleWord = null,
        count = null,
        open = null,
        enabled = unavailable == null,
        spoken = unavailable?.let { Speak.switch(ctx, label, on, it) },
    )
    val stop = Stop<BuildCtx>(
        id = StopId(id),
        element = element,
        pill = null,
        spoken = Speak.switch(ctx, label, on),
        press = { c ->
            press(c)
            null
        },
    )
    rowList(col, listOf(PickerItem(row, stop)), gap = 0, toggleWords = false)
}

/** A control's name: as high as its lines, 6 px over its box, as the bold strips' names. */
private const val LABEL_GAP = 6

/** The box 12 px from the screen's edges, its name 12 px in from the box. */
private const val STRIP_X = 12.0
private const val STRIP_W = Dims.SCREEN_W - 2 * STRIP_X
private const val NAME_IN = 12.0

/** Under the segmented box. */
private const val SEG_GAP_AFTER = 12

/**
 * A switch row's title and line: split at 350 px, the row's text column with the toggle alone
 * (66 px) 16 px right of it and no word.
 */
private const val SUB_W = 350.0

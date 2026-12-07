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
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.segWidths
import kotlin.math.ceil
import kotlin.math.max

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
                loop = if (ctx.env.animate) loop(ctx) else null,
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
            fixedH = Dims.ROW_H.toDouble(),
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

    /** The controls under the example. */
    private const val CONTROLS_Y = 290.0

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
 * focus stays; the option already picked moves the focus to Next.
 */
internal fun segmentedChoice(
    col: Column<BuildCtx>,
    key: String,
    name: String,
    words: List<String>,
    current: Int,
    pick: (BuildCtx, Int) -> Unit,
) {
    val ctx = col.ctx
    col.add(
        Text(
            ElementId("l-$key"),
            Column.rect(LABEL_H),
            style = TextStyle.LABEL,
            lines = Lines.split(name, TextStyle.LABEL, Dims.COL_W.toDouble(), ctx.measure),
        ),
        LABEL_GAP,
    )
    val box = ElementId("seg-$key")
    val room = Dims.COL_W - 2.0 * Dims.SEG_INSET - Dims.SEG_GAP * (words.size - 1)
    col.add(
        Segmented(
            id = box,
            rect = Column.rect(Dims.SEG_H.toDouble()),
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
                        Outcome(focus = NEXT)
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
 * word is its spoken state. The row is [fixedH] high, else at least a row's height and as high
 * as its lines need. The kit's [rowList] gives the toggle its word and the stop its pill.
 */
internal fun switchRow(
    col: Column<BuildCtx>,
    id: String,
    title: String,
    help: String,
    on: Boolean,
    unavailable: String? = null,
    fixedH: Double? = null,
    press: (BuildCtx) -> Unit,
) {
    val ctx = col.ctx
    val sub = Lines.split(help, TextStyle.SUB, SUB_W, ctx.measure)
    val label = ctx.texts.joinPeriod(title, help)
    val h = fixedH ?: max(Dims.ROW_H.toDouble(), ceil(ROW_TEXT + SUB_PITCH * sub.size))
    val element = ElementId(id)
    val row = Row(
        id = element,
        rect = Column.rect(h, x = 0.0, w = Dims.SCREEN_W.toDouble()),
        kind = RowKind.SWITCH,
        icon = null,
        swatch = null,
        title = Lines.split(title, TextStyle.TITLE, SUB_W, ctx.measure),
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
    rowList(col, listOf(PickerItem(row, stop)), gap = 0)
}

/** A control's name: 32 high, 10 px over its box. */
private const val LABEL_H = 32.0
private const val LABEL_GAP = 10

/** Under the segmented box. */
private const val SEG_GAP_AFTER = 12

/** A switch row's title and line: split at 298 px, the line in the line style's pitch. */
private const val SUB_W = 298.0
private val SUB_PITCH = TextStyle.SUB.sizePx * TextStyle.SUB.pitch

/** A switch row's room beside its line: 20 above, the title line, 2 between, 20 below. */
private val ROW_TEXT = 20.0 + TextStyle.TITLE.sizePx * TextStyle.TITLE.pitch + 2.0 + 20.0

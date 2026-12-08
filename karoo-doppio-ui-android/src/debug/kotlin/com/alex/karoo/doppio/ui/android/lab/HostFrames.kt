package com.alex.karoo.doppio.ui.android.lab

import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.android.elements.FocusLook
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.engine.PillSpec
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights

/**
 * The host's own lab frames, by name: what the host itself does, on plain boxes ([LabBox]) and a
 * few kit elements. Each frame is made by hand, so its rects are known: the lab's dump must show
 * them.
 */
object HostFrames {
    /** Every shape of the focus, one box each. */
    private val shapes = listOf(
        shape("card", "card 18", 24, 70, 210, 116, FocusLook.Ring(25)),
        shape("corner", "corner tick", 246, 70, 210, 116, FocusLook.Ring(25), tick = true),
        shape("byName", "by name", 24, 202, 210, 84, FocusLook.Ring(23)),
        shape("swatch", "swatch 16", 246, 202, 100, 116, FocusLook.Ring(23)),
        shape("chip", "chip", 374, 210, 66, 66, FocusLook.Ring(40)),
        shape("skip", "pill", 24, 304, 150, 52, FocusLook.Ring(33)),
        shape("seg", "", 24, 372, 432, 76, FocusLook.Ring(40), parts = 3),
        shape("switch", "switch box", 16, 464, 448, 64, FocusLook.Ring(23)),
        shape("row", "row", 0, 540, 480, 103, FocusLook.Fill),
        shape("next", "next", 380, Dims.PILL_Y, 100, 100, FocusLook.Ring(57, true), fixed = true),
    )

    val all: Map<String, () -> ShellFrame<*>> = buildMap {
        put("shapes") { frame("shapes", shapes, shapes.flatMap(::stops), focus = "card") }
        for (box in shapes) {
            for (stop in stops(box)) {
                put("ring-${stop.id.id}") {
                    frame("shapes", shapes, shapes.flatMap(::stops), focus = stop.id.id)
                }
            }
        }
        put("ring-faded") {
            val rect = RectPx(24.0, 70.0, 432.0, 84.0)
            val look = FocusLook.Ring(25)
            val box = LabBox(ElementId("faded"), rect, label = "faded", look = look, faded = true)
            frame("faded", listOf(box), stops(box), focus = "faded")
        }
        put("page") { page() }
        put("page-next") { page(next = true) }
        put("pill-word") { page(next = true, pill = pill(PillWord.OPEN, showWord = true)) }
        put("pill-mark") { page(next = true, pill = pill(PillWord.OPEN, showWord = false)) }
        put("pill-none") { page(next = true, focus = "next") }
        put("tabs-arrows") { page(tabs = Tabs(TabMark.UP, TabMark.DOWN)) }
        put("tabs-sideways") { strip(tabs = Tabs(TabMark.LEFT, TabMark.RIGHT)) }
        put("tabs-idle") { page(tabs = Tabs(TabMark.IDLE, TabMark.IDLE)) }
        put("tabs-none") { page(tabs = null) }
        put("strip") { strip() }
        put("touch") { touch() }
    }

    /** What ● would do: the frames' [PillSpec], with a word typed here. */
    fun pill(word: PillWord, showWord: Boolean): PillSpec =
        PillSpec(word, word.mark, word.name.lowercase().replace('_', ' '), showWord)

    /** A long page: a heading, twelve boxes whose edges fall between whole px, the chrome. */
    private fun page(
        next: Boolean = false,
        focus: String = "b0",
        tabs: Tabs? = null,
        pill: PillSpec? = null,
    ): ShellFrame<*> {
        val boxes = List(12) { i ->
            // A pitch of 150.3 px: the edges fall between whole px, as computed sizes do.
            val rect = RectPx(24.0, 120 + 150.3 * i, 432.0, 116.4)
            LabBox(ElementId("b$i"), rect, label = "box $i", look = FocusLook.Ring(25))
        }
        val text = Text(
            ElementId("intro"),
            RectPx(24.0, 72.0, 432.0, Heights.text(TextStyle.LABEL, 1)),
            style = TextStyle.LABEL,
            lines = listOf("A long page"),
            spoken = Spoken("A long page", null, SpokenRole.HEADING),
        )
        val nextPill = Pill(
            ElementId("next"),
            RectPx(380.0, Dims.PILL_Y.toDouble(), 100.0, 100.0),
            fixed = true,
            side = PillSide.ACTION,
            word = "Next",
            showWord = true,
            icon = MarkIds.NEXT,
            isStatic = true,
        )
        val stops = boxes.flatMap(::stops) +
            if (next) listOf(stop("next", nextPill, isNext = true)) else emptyList()
        val elements = listOf(bar("PAGE"), text) + boxes + back() + listOfNotNull(
            nextPill.takeIf { next },
        )
        return frame("page", elements, stops, focus, tabs, pill, hasBar = true)
    }

    /** A chip strip over a list: the ✕ chip and ten chips, wider than the screen. */
    private fun strip(tabs: Tabs? = null): ShellFrame<*> {
        val band = ChipBand(ElementId("chips"), RectPx(0.0, 56.0, 480.0, 94.0), fixed = true)
        val clear = Chip(
            ElementId("cx"),
            RectPx(34.0, 85.0, 36.0, 36.0),
            fixed = true,
            slot = null,
            isClear = true,
            picked = false,
            stripX = 34,
        )
        val chips = List(10) { i ->
            val x = 86 + 85 * i
            Chip(
                ElementId("c$i"),
                RectPx(x.toDouble(), 70.0, 66.0, 66.0),
                fixed = true,
                slot = IconRef("cat_$i"),
                isClear = false,
                picked = i == 1,
                stripX = x,
            )
        }
        val rows = List(8) { i ->
            val rect = RectPx(0.0, 150.0 + 103 * i, 480.0, 103.0)
            LabBox(ElementId("r$i"), rect, label = "row $i", look = FocusLook.Fill)
        }
        val inStrip = (listOf(clear) + chips).map { stop(it.id.id, it, inStrip = true) }
        return frame(
            id = "strip",
            elements = listOf(bar("STRIP"), band, clear) + chips + rows + back(),
            stops = inStrip + rows.flatMap(::stops),
            focus = "c1",
            tabs = tabs,
            hasBar = true,
        )
    }

    /**
     * Touch-only targets: a greyed switch box that is no stop, and one that a stop lies over.
     * The Skip pill scrolls here, the back pill does not.
     */
    private fun touch(): ShellFrame<*> {
        val greyed = SwitchBox(
            ElementId("greyed"),
            RectPx(16.0, 120.0, 448.0, 64.0),
            title = listOf("Greyed switch"),
            on = true,
            enabled = false,
            toggleWord = "On",
            spoken = Spoken("Greyed switch", "unavailable", SpokenRole.SWITCH),
        )
        val under = LabBox(
            ElementId("under"),
            RectPx(16.0, 220.0, 448.0, 120.0),
            label = "",
            look = FocusLook.Ring(23),
            spoken = Spoken("Under a stop", "unavailable", SpokenRole.TEXT),
        )
        val over = LabBox(
            ElementId("over"),
            RectPx(40.0, 240.0, 200.0, 80.0),
            label = "stop",
            look = FocusLook.Ring(25),
        )
        val skip = SkipPill(ElementId("skip"), RectPx(318.0, 10.0, 150.0, 52.0), word = "Skip")
        val stops = listOf(stop("over", over), stop("skip", skip))
        return frame(
            id = "touch",
            elements = listOf(skip, greyed, over, under, back()),
            stops = stops,
            focus = "over",
            touch = listOf(TouchTarget(greyed.id) { null }, TouchTarget(under.id) { null }),
        )
    }

    private fun frame(
        id: String,
        elements: List<Element>,
        stops: List<Stop<Unit>>,
        focus: String,
        tabs: Tabs? = null,
        pill: PillSpec? = null,
        hasBar: Boolean = false,
        touch: List<TouchTarget<Unit>> = emptyList(),
    ): ShellFrame<Unit> {
        val lowest = elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
        val height = maxOf(Dims.SCREEN_H, lowest.toInt() + EngineDims.TAIL)
        val start = StopId(focus)
        val screen =
            ScreenFrame(id, elements, stops, start, height, null, hasBar, onBack = null, touch)
        return ShellFrame(screen, start, ring = true, scroll = 0, stripScroll = 0, tabs, pill)
    }

    private fun bar(text: String) =
        TitleBar(ElementId("bar"), RectPx(0.0, 0.0, 480.0, 56.0), fixed = true, text = text)

    private fun back() = Pill(
        ElementId("back"),
        RectPx(0.0, Dims.PILL_Y.toDouble(), 100.0, 100.0),
        fixed = true,
        side = PillSide.BACK,
        word = "Back",
        showWord = true,
        icon = MarkIds.BACK,
        isStatic = false,
        spoken = Spoken("Back", null, SpokenRole.BUTTON),
    )

    private fun shape(
        id: String,
        label: String,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        look: FocusLook,
        parts: Int = 1,
        tick: Boolean = false,
        fixed: Boolean = false,
    ): LabBox {
        val rect = RectPx(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble())
        return LabBox(ElementId(id), rect, fixed, label, look, parts, tick)
    }

    /** One stop per part of a box: `seg-0`, `seg-1` … on a box with several. */
    private fun stops(box: LabBox): List<Stop<Unit>> =
        if (box.parts == 1) listOf(stop(box.id.id, box, isNext = box.id.id == "next"))
        else List(box.parts) { stop("${box.id.id}-$it", box) }

    private fun stop(
        id: String,
        on: Element,
        inStrip: Boolean = false,
        isNext: Boolean = false,
    ): Stop<Unit> = Stop(
        id = StopId(id),
        element = on.id,
        inStrip = inStrip,
        isNext = isNext,
        pill = PillWord.OPEN,
        spoken = Spoken("Stop $id", null, SpokenRole.BUTTON),
        press = { Outcome() },
    )
}

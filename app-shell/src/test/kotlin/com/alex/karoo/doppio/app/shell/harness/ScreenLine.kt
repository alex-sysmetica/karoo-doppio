package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldExtra
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.ViewState
import kotlinx.serialization.json.JsonElement

/**
 * One line of `screens-<lang>.jsonl.gz`: one screen in one state, just opened, as the design draws
 * it. [id] is `<screen>[-<slot>[-<role>]]__<state>`, unique in its language. [lang] is the language
 * of the run; the state `english` of a German run shows English.
 *
 * [ui]: the stored records. [shownColour]: the colour the page wears, which is not always the
 * stored one. [tabs]: the marks by the top buttons while the ring is on the start stop. [onBack]:
 * what the screen's own ◀ does, `null` where it has none.
 */
class ScreenLine(
    val id: String,
    val screen: ScreenId,
    val state: String,
    val lang: Lang,
    val route: Route,
    val view: ViewState,
    val ui: UiState,
    val versionName: String,
    val animate: Boolean,
    val shownColour: ColourId,
    val contentHeight: Int,
    val start: StopId?,
    val topInset: Int?,
    val hasBar: Boolean,
    val centreStart: Boolean,
    val tabs: Tabs?,
    val onBack: OutcomeLine?,
    val elements: List<ElementLine>,
    val stops: List<StopLine>,
    val touch: List<TouchLine>,
    val probe: ProbeLine,
) {
    /** How a message names this line: `pickValue-1-main · filled · de`. */
    val where: String = "${id.substringBefore("__")} · $state · ${lang.value}"

    fun element(id: String): ElementLine =
        elements.firstOrNull { it.id.id == id } ?: throw FixtureMiss("$where has no element $id")

    fun stop(id: String): StopLine =
        stops.firstOrNull { it.id.id == id } ?: throw FixtureMiss("$where has no stop $id")

    /**
     * The options of the segmented control [box], in order. The design draws the box and each
     * option as elements of their own; the kit has one `Segmented`.
     */
    fun options(box: ElementLine): List<ElementLine> {
        val key = box.id.id.removePrefix("seg-")
        return elements.filter { it.type == "segopt" && it.id.id.substringBeforeLast('-') == key }
            .sortedBy { it.id.id.substringAfterLast('-').toInt() }
    }
}

/**
 * One element as the design draws it. [type]: the design's own type and its classes, `p.small`.
 * [text]: the strings it draws, in draw order. [wrapAt]: the width its wrapping text was split at.
 * [spoken]: only on an element that is no stop's element.
 *
 * The rest is there for the types that have it, else `null` or the default: [scale] and [f] on a
 * field, [drawnIcons] (the value icons as drawn, so already placed) on a picker's option and the
 * icon grid, [rows] on the zone examples. In [f], `null` is the empty cup.
 */
class ElementLine(
    val id: ElementId,
    val type: String,
    val rect: RectPx,
    val fixed: Boolean,
    val text: List<String>,
    val wrapAt: Double?,
    val spoken: Spoken?,
    val selected: Boolean?,
    val enabled: Boolean,
    val on: Boolean?,
    val open: Boolean?,
    val picture: PictureLine?,
    val scale: Double?,
    val rotationDeg: Double?,
    val count: Int?,
    val current: Int?,
    val stripX: Int?,
    val align: TextAlign,
    val swatch: ColourId?,
    val rows: List<ZoneRowLine>,
    val drawnIcons: List<IconId>?,
    val f: List<ExampleField?>,
)

/** A picture place: its id, its tint and whether it may move. */
data class PictureLine(val id: PictureId, val tint: ColourId?, val animated: Boolean)

/** One row of the zone examples. */
data class ZoneRowLine(val kind: ZoneKind, val of: Int, val perLine: Int, val sizePx: Int)

/**
 * An example field: what `Samples` must give for its element. [demo]: the key of its `DemoFields`
 * row, `null` for a Blend and a house blend. [icons] and [secondIcon] are catalogue ids: a choice
 * id is not placed yet. [secondText] is `null` with a [zone].
 */
class ExampleField(
    val demo: String?,
    val label: FieldNameId,
    val name: String,
    val main: ValueId?,
    val second: ValueId?,
    val icons: List<IconId>,
    val secondIcon: IconId?,
    val mainText: String,
    val secondText: String?,
    val zone: ZoneLine?,
    val extra: FieldExtra?,
    val style: FieldStyle,
    val palette: PaletteSpec,
)

/** Zone [n] of [of]. */
data class ZoneLine(val n: Int, val of: Int)

/** One key stop. [part]: which part of [element] it sits on. [outcome]: what ● does. */
class StopLine(
    val id: StopId,
    val element: ElementId,
    val part: Int,
    val up: StopId?,
    val down: StopId?,
    val inStrip: Boolean,
    val isNext: Boolean,
    val pill: PillWord?,
    val spoken: Spoken,
    val outcome: OutcomeLine,
)

/** One touch-only target and what a tap on it does. */
class TouchLine(val element: ElementId, val outcome: OutcomeLine)

/**
 * What a press does, as data. [view]: the picker's view state after, when the press changed it.
 * [drop]: the screens it drops from the stack, `null` without a drop. [ui]: the records after,
 * `null` when the press changed none. [openScroll]: the page scroll a page that opens centred
 * starts at after [go]; the engine's answer, not a part of the press.
 */
data class OutcomeLine(
    val go: Route?,
    val openScroll: Int?,
    val pop: Int,
    val reset: Route?,
    val leave: Boolean,
    val focus: StopId?,
    val scroll: Int?,
    val view: ViewState?,
    val drop: Set<ScreenId>?,
    val say: Said?,
    val ui: UiState?,
)

/** Every answer of the field a page asked for. */
class ProbeLine(
    val chipWidth: List<ChipWidth>,
    val shownName: List<ShownName>,
    val shortOf: List<ShortOf>,
) {
    class ChipWidth(
        val word: String,
        val of: Int,
        val sizePx: Int,
        val meter: Boolean,
        val width: Double,
    )

    class ShownName(
        val name: FieldNameId,
        val icons: Int,
        val longNames: LongNames,
        val cellKey: String,
        val lines: List<String>,
    )

    class ShortOf(val name: FieldNameId, val sizePx: Double, val maxW: Double, val text: String)

    companion object {
        val NONE = ProbeLine(emptyList(), emptyList(), emptyList())
    }
}

internal fun readScreenLine(json: JsonElement, where: String): ScreenLine = json.fields(where) {
    text("i18nHash")                                       // I18nHashTest compares it
    val id = text("id")
    val at = "$where, $id"
    val (versionName, animate) = value("env").fields("$at.env") {
        text("versionName") to flag("animate")
    }
    ScreenLine(
        id = id,
        screen = readScreenId(text("screen"), "$at.screen"),
        state = text("state"),
        lang = Lang(text("lang")),
        route = readRoute(value("route"), "$at.route"),
        view = readView(value("view"), "$at.view"),
        ui = StateJson.read(value("ui"), "$at.ui"),
        versionName = versionName,
        animate = animate,
        shownColour = ColourId(text("shownColour")),
        contentHeight = int("contentHeight"),
        start = textOrNull("start")?.let(::StopId),
        topInset = intOrNull("topInset"),
        hasBar = flag("hasBar"),
        centreStart = flag("centreStart"),
        tabs = orNull("tabs")?.let { readTabs(it, "$at.tabs") },
        onBack = orNull("onBack")?.let { readOutcome(it, "$at.onBack") },
        elements = list("elements").map { readElement(it, at) },
        stops = list("stops").map { readStop(it, at) },
        touch = list("touch").map { target ->
            target.fields("$at.touch") {
                TouchLine(
                    ElementId(text("element")),
                    readOutcome(value("outcome"), "$at.touch.outcome"),
                )
            }
        },
        probe = orNull("probe")?.let { readProbe(it, "$at.probe") } ?: ProbeLine.NONE,
    )
}

private fun readElement(json: JsonElement, line: String): ElementLine = json.fields(line) {
    val id = text("id")
    val at = "$line.$id"
    ElementLine(
        id = ElementId(id),
        type = text("type"),
        rect = RectPx(double("x"), double("y"), double("w"), double("h")),
        fixed = flag("fixed"),
        text = texts("text"),
        wrapAt = optional("wrapAt")?.asDouble("$at.wrapAt"),
        spoken = optional("spoken")?.let { readSpoken(it, "$at.spoken") },
        selected = optional("selected")?.asFlag("$at.selected"),
        enabled = optional("enabled")?.asFlag("$at.enabled") ?: true,
        on = optional("on")?.asFlag("$at.on"),
        open = optional("open")?.asFlag("$at.open"),
        picture = optional("picture")?.fields("$at.picture") {
            PictureLine(
                PictureId(text("id")),
                textOrNull("tint")?.let(::ColourId),
                flag("animated"),
            )
        },
        scale = optional("scale")?.asDouble("$at.scale"),
        rotationDeg = optional("rotationDeg")?.asDouble("$at.rotationDeg"),
        count = optional("count")?.asInt("$at.count"),
        current = optional("current")?.asInt("$at.current"),
        stripX = optional("stripX")?.asInt("$at.stripX"),
        align = optional("align")?.asEnum<TextAlign>("$at.align") ?: TextAlign.START,
        swatch = optional("swatch")?.let { ColourId(it.asText("$at.swatch")) },
        rows = optional("rows")?.asList("$at.rows").orEmpty().map { row ->
            row.fields("$at.rows") {
                ZoneRowLine(enum("kind"), int("of"), int("perLine"), int("sizePx"))
            }
        },
        drawnIcons = optional("drawnIcons")?.asList("$at.drawnIcons")
            ?.map { IconId(it.asText("$at.drawnIcons")) },
        f = optional("f")?.asList("$at.f").orEmpty().map { readExample(it, "$at.f") },
    )
}

private fun readExample(json: JsonElement, at: String): ExampleField? = json.fields(at) {
    if (has("empty")) {
        check(flag("empty")) { "$at has empty: false" }
        return@fields null
    }
    ExampleField(
        demo = textOrNull("demo"),
        label = FieldNameId(text("label")),
        name = text("name"),
        main = textOrNull("main")?.let(::ValueId),
        second = textOrNull("second")?.let(::ValueId),
        icons = texts("icons").map(::IconId),
        secondIcon = textOrNull("secondIcon")?.let(::IconId),
        mainText = text("mainText"),
        secondText = textOrNull("secondText"),
        zone = orNull("zone")?.fields("$at.zone") { ZoneLine(int("n"), int("of")) },
        extra = orNull("extra")?.let { readExtra(it, "$at.extra") },
        style = value("style").fields("$at.style") {
            // The export still writes a Secondary side: Header has none since KE-114.
            optional("side")
            FieldStyle(
                layout = enum("layout"),
                iconOrder = enum("iconOrder"),
                // A recorded size 1 … 6, at the step of its nearest look.
                secondarySize = requireNotNull(SecondarySize.nearest(int("secondarySize"))).step,
                line = enum("line"),
                longNames = enum("longNames"),
                // The design's state may hold Same for all for Header: Header is always Per field
                // (`FieldAssembler.style`, KE-105).
                mainSize = enum<MainSize>("mainSize").takeIf {
                    enum<Layout>("layout") == Layout.BASELINE
                } ?: MainSize.PER_FIELD,
                zoneMeter = flag("zoneMeter"),
                dataIcons = true,
                markPlace = enum("markPlace"),
                lapAvgBar = flag("lapAvgBar"),
            )
        },
        palette = value("palette").fields("$at.palette") {
            PaletteSpec(
                theme = Theme.LIGHT,
                colour = ColourId(text("colour")),
                highlight = enum("highlight"),
                zoneColours = enum("zoneColours"),
                zoneTint = enum("zoneTint"),
                // The App Flow has no Main name and icon yet: its default.
                mainTone = MainTone.DEFAULT,
            )
        },
    )
}

private fun readExtra(json: JsonElement, at: String): FieldExtra = json.fields(at) {
    when (val type = text("type")) {
        "WindDial" -> FieldExtra.WindDial(double("deg"))
        "GearLadder" -> FieldExtra.GearLadder(int("cogs"), int("current"), int("mainPx"))
        else -> error("$at is an unknown extra: $type")
    }
}

private fun readStop(json: JsonElement, line: String): StopLine = json.fields(line) {
    val id = text("id")
    val at = "$line.$id"
    StopLine(
        id = StopId(id),
        element = ElementId(text("element")),
        part = int("part"),
        up = textOrNull("up")?.let(::StopId),
        down = textOrNull("down")?.let(::StopId),
        inStrip = flag("inStrip"),
        isNext = flag("isNext"),
        pill = enumOrNull<PillWord>("pill"),
        spoken = readSpoken(value("spoken"), "$at.spoken"),
        outcome = readOutcome(value("outcome"), "$at.outcome"),
    )
}

private fun readSpoken(json: JsonElement, at: String): Spoken = json.fields(at) {
    Spoken(text("label"), textOrNull("state"), enum("role"), textOrNull("position"))
}

private fun readOutcome(json: JsonElement, at: String): OutcomeLine = json.fields(at) {
    OutcomeLine(
        go = orNull("go")?.let { readRoute(it, "$at.go") },
        openScroll = intOrNull("openScroll"),
        pop = int("pop"),
        reset = orNull("reset")?.let { readRoute(it, "$at.reset") },
        leave = flag("leave"),
        focus = textOrNull("focus")?.let(::StopId),
        scroll = intOrNull("scroll"),
        view = orNull("view")?.let { readView(it, "$at.view") },
        drop = orNull("drop")?.asList("$at.drop")
            ?.map { readScreenId(it.asText("$at.drop"), "$at.drop") }?.toSet(),
        say = orNull("say")?.let { readSaid(it, "$at.say") },
        ui = orNull("ui")?.let { StateJson.read(it, "$at.ui") },
    )
}

private fun readProbe(json: JsonElement, at: String): ProbeLine = json.fields(at) {
    fun <T> answers(key: String, read: JsonFields.() -> T): List<T> =
        optional(key)?.asList("$at.$key").orEmpty().map { it.fields("$at.$key", read) }
    ProbeLine(
        chipWidth = answers("chipWidth") {
            ProbeLine.ChipWidth(
                text("word"),
                int("of"),
                int("sizePx"),
                flag("meter"),
                double("width"),
            )
        },
        shownName = answers("shownName") {
            ProbeLine.ShownName(
                FieldNameId(text("name")),
                int("icons"),
                enum("longNames"),
                text("cellKey"),
                texts("lines"),
            )
        },
        shortOf = answers("shortOf") {
            ProbeLine.ShortOf(
                FieldNameId(text("name")),
                double("sizePx"),
                double("maxW"),
                text("text"),
            )
        },
    )
}

internal fun readScreenId(id: String, at: String): ScreenId =
    ScreenId.entries.firstOrNull { it.id == id } ?: error("$at is no screen: $id")

internal fun readRoute(json: JsonElement, at: String): Route = json.fields(at) {
    Route(
        screen = readScreenId(text("screen"), "$at.screen"),
        slot = intOrNull("slot")?.let(::Slot),
        role = enumOrNull("role"),
    )
}

private fun readView(json: JsonElement, at: String): ViewState = json.fields(at) {
    ViewState(textOrNull("filter"), texts("folded").toSet(), int("stripScroll"))
}

internal fun readTabs(json: JsonElement, at: String): Tabs = json.fields(at) {
    Tabs(enum<TabMark>("up"), enum<TabMark>("down"))
}

internal fun readSaid(json: JsonElement, at: String): Said = json.fields(at) {
    Said(
        StringId(text("id")),
        list("args").map { arg ->
            arg.fields("$at.args") {
                when (val type = text("type")) {
                    "Text" -> Arg.Text(text("text"))
                    "Str" -> Arg.Str(StringId(text("id")))
                    "Value" -> Arg.Value(ValueId(text("id")))
                    "Num" -> Arg.Num(int("n"))
                    else -> error("$at has an unknown argument: $type")
                }
            }
        },
    )
}

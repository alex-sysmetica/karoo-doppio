package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.NoticeLines
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.record.ShotJson
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.ViewState
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive

/**
 * One line of `screens-<lang>.jsonl.gz`: one screen in one state, just opened, as the code drew it
 * when the fixtures were recorded. [id] is `<screen>[-<slot>[-<card>][-<role>]]__<state>`, unique
 * in its language. [lang] is the language of the run; the state `english` of a German run shows
 * English.
 *
 * [ui]: the stored records. [env]: the values from the Android side the recording pinned.
 * [shownColour]: the colour the page wears, which is not always the stored one. [tabs]: the marks
 * by the top buttons while the ring is on the start stop. [onBack]: what the screen's own ◀ does,
 * `null` where it has none.
 */
class ScreenLine(
    val id: String,
    val screen: ScreenId,
    val state: String,
    val lang: Lang,
    val route: Route,
    val view: ViewState,
    val ui: UiState,
    val env: LineEnv,
    val shownColour: ColourId,
    val contentHeight: Int,
    val start: StopId?,
    val topInset: Int?,
    val hasBar: Boolean,
    val centreStart: Boolean,
    val showsRing: Boolean,
    val tabs: Tabs?,
    val onBack: OutcomeLine?,
    val elements: List<ElementLine>,
    val stops: List<StopLine>,
    val touch: List<TouchLine>,
) {
    val versionName: String get() = env.versionName

    /** Welcome's props may float: Reduce animation was off. */
    val animate: Boolean get() = env.animate

    /** How a message names this line: `pickValue-1-main · filled · de`. */
    val where: String = "${id.substringBefore("__")} · $state · ${lang.value}"

    fun element(id: String): ElementLine =
        elements.firstOrNull { it.id.id == id } ?: throw FixtureMiss("$where has no element $id")

    fun stop(id: String): StopLine =
        stops.firstOrNull { it.id.id == id } ?: throw FixtureMiss("$where has no stop $id")

    /**
     * The options of the segmented control [box], in order. A line holds the box and each option
     * as elements of their own; the kit has one `Segmented`.
     */
    fun options(box: ElementLine): List<ElementLine> {
        val key = box.id.id.removePrefix("seg-")
        return elements.filter { it.type == "segopt" && it.id.id.substringBeforeLast('-') == key }
            .sortedBy { it.id.id.substringAfterLast('-').toInt() }
    }
}

/**
 * The values from the Android side a recording pinned: the version name, the Karoo's language,
 * whether it is in English, whether Welcome's props and Home's rider may move, the 24 h clock.
 */
data class LineEnv(
    val versionName: String,
    val systemLang: Lang?,
    val karooEnglish: Boolean,
    val animate: Boolean,
    val animateHome: Boolean,
    val clock24h: Boolean,
)

/**
 * One element in the fixture's words. [type]: the word of its kind and look, `p.small`. [text]:
 * the strings it draws, in draw order. [spoken]: what it says, where it says anything.
 *
 * The rest is there for the types that have it, else `null` or the default: [scale] and [f] on a
 * field, [drawnIcons] (the value icons as drawn, so already placed) on a picker's option, [rows]
 * on the zone examples, [tabs] on the key tabs, [notice] on a card preview, [shot] on a capture's
 * card and on its page. [f]
 * holds the shots as the code made them; a shot without content is the empty cup.
 */
class ElementLine(
    val id: ElementId,
    val type: String,
    val rect: RectPx,
    val fixed: Boolean,
    val text: List<String>,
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
    val f: List<FieldShot>,
    val tabs: Tabs?,
    val notice: NoticePreview?,
    val parts: Parts?,
    val tagAt: TagAt?,
    val shot: ShotLine?,
)

/**
 * A capture (KE-238): its id, whether it is marked on a card, `null` where none is being marked, or
 * plays on its page, and the two beside it there.
 */
data class ShotLine(
    val capture: String,
    val picked: Boolean?,
    val before: String?,
    val after: String?,
)

/**
 * The parts of an element whose [ElementLine.text] holds several: a row's title, second line,
 * switch word and count; an option's sample; a card's title, lines, version, badge and more; the
 * word of a tag.
 */
class Parts(
    val title: List<String>,
    val sub: List<String>,
    val toggleWord: String?,
    val count: String?,
    val sample: List<String>,
    val lines: List<List<String>>,
    val version: String?,
    val badge: String?,
    val more: String?,
    val tag: String?,
    val tags: List<String>,
)

/** A picture place: its id, its tint and whether it may move. */
data class PictureLine(
    val id: PictureId,
    val tint: ColourId?,
    val animated: Boolean,
    /** Which one of a picture that comes in several; `null`, and not written, for any other. */
    val version: String?,
)

/**
 * One row of the zone examples. [bar]: the width and the height of its bars, `null` for chips.
 * [bars]: the zones they stand for, with a space between them.
 */
data class ZoneRowLine(
    val kind: ZoneKind,
    val of: Int,
    val perLine: Int,
    val sizePx: Int,
    val bar: Pair<Int, Int>?,
    val bars: String,
)

/**
 * One key stop. [part]: which part of [element] it sits on. [within]: the one-stop switch it is an
 * option of (rule 28). [outcome]: what ● does.
 */
class StopLine(
    val id: StopId,
    val element: ElementId,
    val part: Int,
    val up: StopId?,
    val down: StopId?,
    val inStrip: Boolean,
    val isNext: Boolean,
    val within: StopId?,
    val pill: PillWord?,
    val spoken: Spoken,
    val outcome: OutcomeLine,
)

/** One touch-only target and what a tap on it does. */
class TouchLine(val element: ElementId, val outcome: OutcomeLine)

/**
 * What a press does, as data. [view]: the picker's view state after, when the press changed it.
 * [drop]: the screens it drops from the stack, `null` without a drop. [ui]: the records after,
 * `null` when the press changed none.
 */
data class OutcomeLine(
    val go: Route?,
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

/** Every answer of the field the pages of one language run asked for. */
class ProbeLine(
    val chipWidth: List<ChipWidth>,
    val shownName: List<ShownName>,
    val longNamesShow: List<LongNamesShow>,
) {
    class ChipWidth(
        val word: String,
        val of: Int,
        val sizePx: Int,
        val width: Double,
    )

    class ShownName(
        val name: FieldName,
        val icons: Int,
        val longNames: LongNames,
        val cellKey: String,
        val lines: List<String>,
    )

    class LongNamesShow(val name: FieldName, val icons: Int, val show: Boolean)

    companion object {
        val NONE = ProbeLine(emptyList(), emptyList(), emptyList())
    }
}

internal fun readScreenLine(json: JsonElement, where: String): ScreenLine = json.fields(where) {
    text("i18nHash")                                       // I18nHashTest compares it
    val id = text("id")
    val at = "$where, $id"
    val env = value("env").fields("$at.env") {
        LineEnv(
            versionName = text("versionName"),
            systemLang = textOrNull("systemLang")?.let(::Lang),
            karooEnglish = flag("karooEnglish"),
            animate = flag("animate"),
            animateHome = flag("animateHome"),
            clock24h = flag("clock24h"),
        )
    }
    ScreenLine(
        id = id,
        screen = readScreenId(text("screen"), "$at.screen"),
        state = text("state"),
        lang = Lang(text("lang")),
        route = readRoute(value("route"), "$at.route"),
        view = readView(value("view"), "$at.view"),
        ui = StateJson.read(value("ui"), "$at.ui"),
        env = env,
        shownColour = ColourId(text("shownColour")),
        contentHeight = int("contentHeight"),
        start = textOrNull("start")?.let(::StopId),
        topInset = intOrNull("topInset"),
        hasBar = flag("hasBar"),
        centreStart = flag("centreStart"),
        showsRing = flag("showsRing"),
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
                optional("version")?.asText("$at.picture.version"),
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
                ZoneRowLine(
                    enum("kind"), int("of"), int("perLine"), int("sizePx"),
                    bar = optional("barW")?.let { it.asInt("$at.rows") to int("barH") },
                    bars = optional("bars")?.asText("$at.rows").orEmpty(),
                )
            }
        },
        drawnIcons = optional("drawnIcons")?.asList("$at.drawnIcons")
            ?.map { IconId(it.asText("$at.drawnIcons")) },
        f = optional("f")?.asList("$at.f").orEmpty().map(ShotJson::read),
        tabs = optional("tabs")?.let { readTabs(it, "$at.tabs") },
        notice = optional("notice")?.let { readNotice(id, it, "$at.notice") },
        parts = optional("parts")?.fields("$at.parts") {
            Parts(
                title = optional("title")?.asList("$at.parts").orEmpty()
                    .map { it.asText("$at.parts.title") },
                sub = optional("sub")?.asList("$at.parts").orEmpty()
                    .map { it.asText("$at.parts.sub") },
                toggleWord = optional("toggleWord")?.takeUnless { it is JsonNull }
                    ?.asText("$at.parts.toggleWord"),
                count = optional("count")?.takeUnless { it is JsonNull }?.asText("$at.parts.count"),
                sample = optional("sample")?.asList("$at.parts").orEmpty()
                    .map { it.asText("$at.parts.sample") },
                lines = optional("lines")?.asList("$at.parts").orEmpty().map { line ->
                    line.asList("$at.parts.lines").map { it.asText("$at.parts.lines") }
                },
                version = optional("version")?.takeUnless { it is JsonNull }
                    ?.asText("$at.parts.version"),
                badge = optional("badge")?.takeUnless { it is JsonNull }?.asText("$at.parts.badge"),
                more = optional("more")?.takeUnless { it is JsonNull }?.asText("$at.parts.more"),
                tag = optional("tag")?.asText("$at.parts.tag"),
                tags = optional("tags")?.asList("$at.parts").orEmpty()
                    .map { it.asText("$at.parts.tags") },
            )
        },
        tagAt = optional("tagAt")?.asEnum<TagAt>("$at.tagAt"),
        shot = optional("shot")?.fields("$at.shot") {
            fun word(key: String) = optional(key)?.takeUnless { it is JsonNull }
                ?.asText("$at.shot.$key")
            val picked = optional("picked")?.takeUnless { it is JsonNull }
                ?.jsonPrimitive?.boolean
            ShotLine(text("capture"), picked, word("before"), word("after"))
        },
    )
}

/** The card preview of `cardColour`: its colour, whether it is picked, its cards. */
private fun readNotice(id: String, json: JsonElement, at: String): NoticePreview =
    json.fields(at) {
        NoticePreview(
            id = ElementId(id),
            rect = RectPx(0.0, 0.0, 0.0, 0.0),
            colour = enum<CardColour>("colour"),
            selected = flag("selected"),
            // The element's own text, which its reader fills in.
            caption = emptyList(),
            cards = list("cards").map { card ->
                card.fields("$at.cards") {
                    NoticeLines(texts("header"), text("action"), texts("body"))
                }
            },
        )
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
        within = textOrNull("within")?.let(::StopId),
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

internal fun readProbe(json: JsonElement, at: String): ProbeLine = json.fields(at) {
    fun <T> answers(key: String, read: JsonFields.() -> T): List<T> =
        optional(key)?.asList("$at.$key").orEmpty().map { it.fields("$at.$key", read) }
    ProbeLine(
        chipWidth = answers("chipWidth") {
            ProbeLine.ChipWidth(
                text("word"),
                int("of"),
                int("sizePx"),
                double("width"),
            )
        },
        shownName = answers("shownName") {
            ProbeLine.ShownName(
                readName(value("name"), "$at.shownName.name"),
                int("icons"),
                enum("longNames"),
                text("cellKey"),
                texts("lines"),
            )
        },
        longNamesShow = answers("longNamesShow") {
            ProbeLine.LongNamesShow(
                readName(value("name"), "$at.longNamesShow.name"),
                int("icons"),
                flag("show"),
            )
        },
    )
}

private fun readName(json: JsonElement, at: String): FieldName = json.fields(at) {
    FieldName(text("full"), texts("shorts"))
}

internal fun readScreenId(id: String, at: String): ScreenId =
    ScreenId.entries.firstOrNull { it.id == id } ?: error("$at is no screen: $id")

internal fun readRoute(json: JsonElement, at: String): Route = json.fields(at) {
    Route(
        screen = readScreenId(text("screen"), "$at.screen"),
        slot = intOrNull("slot")?.let(::Slot),
        role = enumOrNull("role"),
        // Written only on a page about a specialty field.
        special = if (has("special")) SpecialSlot(int("special")) else null,
        card = if (has("card")) int("card") else null,
        link = if (has("link")) text("link") else null,
    )
}

private fun readView(json: JsonElement, at: String): ViewState = json.fields(at) {
    ViewState(
        filter = textOrNull("filter"),
        folded = texts("folded").toSet(),
        stripScroll = int("stripScroll"),
        // Written only where the rider changed the example, or picked something.
        example = if (has("example")) text("example") else null,
        before = if (has("before")) text("before") else null,
        picked = if (has("picked")) texts("picked").toSet() else null,
    )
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

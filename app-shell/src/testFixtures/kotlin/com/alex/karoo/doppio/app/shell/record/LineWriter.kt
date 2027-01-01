package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureStage
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Divider
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.partOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * How a screen line, a walk step and their parts are written: the fixture's words for the app's
 * own elements. Every element is written with `id`, `type`, `x`, `y`, `w`, `h`, `fixed`, `text`,
 * then the keys its type has. A segmented control is its box and one `segopt` element per option.
 * An element no word stands for stops the recording: a new kind of element needs its word here,
 * and a reader in the test harness.
 */
object LineWriter {
    /** The fixture's type word of a [Text] in each style. */
    val TEXT_TYPES: Map<TextStyle, String> = mapOf(
        TextStyle.H1 to "h1",
        TextStyle.H2 to "h2",
        TextStyle.LABEL to "label",
        TextStyle.EYEBROW to "eyebrow",
        TextStyle.BODY to "p",
        TextStyle.LEAD to "p.lead",
        TextStyle.SMALL to "p.small",
        TextStyle.SUB to "p.sub",
        TextStyle.MONO to "p.mono",
        TextStyle.TITLE to "p.title",
        TextStyle.CAPTION to "p.caption",
        TextStyle.SEGMENT to "p.segment",
    )

    /** The corner radius of a picture place with round corners. */
    const val PICTURE_RADIUS = 16

    /** The width of the field preview on a card of a list, and on an example card. */
    const val CARD_PREVIEW_W = FieldCard.LIST_PREVIEW_W
    const val DEMO_PREVIEW_W = 190

    /** The height of the picture on a card of a voice, and on one of a rider on Home. */
    const val VOICE_PICTURE_H = 228.0
    const val RIDER_PICTURE_H = 190.0

    /** The elements of a frame, a segmented control's options after its box. */
    fun elements(frame: ScreenFrame<BuildCtx>): JsonArray = buildJsonArray {
        frame.elements.forEach { e ->
            add(element(e))
            if (e is Segmented) {
                val key = e.id.id.removePrefix("seg-")
                e.options.forEachIndexed { k, word ->
                    add(
                        buildJsonObject {
                            put("id", "$key-$k")
                            put("type", "segopt")
                            rect(e.optionRect(k), e.fixed)
                            put("text", texts(listOf(word)))
                            put("selected", k == e.selected)
                        },
                    )
                }
            }
        }
    }

    /**
     * One element, its options left out. `parts` splits `text` where one text list holds several
     * parts of an element (a row's title and second line, a card's lines), so that a page can be
     * built again from its line.
     */
    fun element(e: Element): JsonObject = buildJsonObject {
        put("id", e.id.id)
        put("type", type(e))
        rect(e.rect, e.fixed)
        put("text", texts(text(e)))
        e.spoken?.let { put("spoken", spoken(it)) }
        parts(e)?.let { put("parts", it) }
        more(e)
    }

    private fun parts(e: Element): JsonObject? = when (e) {
        is Row -> buildJsonObject {
            put("title", texts(e.title))
            put("sub", texts(e.sub))
            put("toggleWord", e.toggleWord)
            put("count", e.count)
            e.tag?.let { put("tag", it.text) }
        }
        is SwitchBox -> buildJsonObject { put("title", texts(e.title)) }
        is Option -> buildJsonObject {
            put("title", texts(e.title))
            put("sub", texts(e.sub))
            put("sample", texts(e.sample))
            e.tag?.let { put("tag", it.text) }
        }
        is Card -> buildJsonObject {
            put("title", texts(e.title))
            put("lines", JsonArray(e.lines.map(::texts)))
            put("version", e.version)
            put("badge", e.badge)
            put("more", e.more)
        }
        is FieldCard -> buildJsonObject {
            put("title", texts(e.title))
            put("sub", texts(e.sub))
            if (e.tags.isNotEmpty()) put("tags", texts(e.tags.map { it.text }))
        }
        is PictureCard -> buildJsonObject {
            put("title", texts(e.name))
            if (e.examples.isNotEmpty()) put("lines", JsonArray(e.examples.map(::texts)))
        }
        is NightCard -> buildJsonObject {
            put("title", texts(e.name))
            put("sub", texts(e.line))
            put("lines", JsonArray(listOf(texts(e.label))))
        }
        else -> null
    }

    private fun type(e: Element): String = when (e) {
        is TitleBar -> "bar"
        is Text -> TEXT_TYPES.getValue(e.style)
        is VersionLabel -> "ver"
        is Dots -> "dots"
        is Pill -> when {
            e.side == PillSide.BACK -> "pillb"
            e.tone == PillTone.PICTURE -> "pillok.pill-ground"
            else -> "pillok"
        }
        is SkipPill -> "link.pill"
        is Link -> "link"
        is Tape -> "tape"
        is Picture -> when (e.radius) {
            0 -> "illus"
            PICTURE_RADIUS -> "illus.r"
            else -> error("${e.id.id}: no word for a picture with a radius of ${e.radius} px")
        }
        is Qr -> "illus.r.qr"
        is Callout -> "callout"
        is Step -> "step"
        is MarkText -> "mark.${e.look.name.lowercase()}"
        is Card -> if (e.kind == CardKind.HINT) "hint" else "news"
        is Row -> when (e.kind) {
            RowKind.NAV, RowKind.STATIC -> "row"
            RowKind.ACTION -> "row.action"
            RowKind.SWITCH -> "switch.srow"
            RowKind.SECTION -> "sect"
        }
        is SwitchBox -> "switch"
        is Segmented -> "seg"
        is Option -> "opt"
        is OptionGroup -> "group"
        is ChipBand -> "chips"
        is Divider -> "divider"
        is Chip -> if (e.isClear) "chip.x" else "chip"
        is Swatch -> "sw"
        is Panel -> "bp"
        is Field -> if (e.shadow) "cell.onbp" else "cell"
        is FieldPair -> "cells"
        is FieldOptionCard -> if (e.tickAt == TickAt.CORNER) "preset" else "preset.oc"
        is FieldCard -> when (e.previewW) {
            CARD_PREVIEW_W -> "card"
            DEMO_PREVIEW_W -> "democ"
            else -> error("${e.id.id}: no word for a card with a preview of ${e.previewW} px")
        }
        is ZoneRows -> "zones"
        is KeyTabs -> "keytabs"
        is NoticePreview -> "notice"
        is NightCard -> "night"
        is CaptureCard -> "shot"
        is CaptureStage -> "stage"
        is CodeSteps -> "steps"
        is LinkMotion -> "motion"
        is PictureCard -> when (e.pictureH) {
            VOICE_PICTURE_H -> "voice"
            RIDER_PICTURE_H -> "rider"
            else -> error("${e.id.id}: no word for a card with a picture ${e.pictureH} px high")
        }
        else -> error("${e.id.id}: no fixture word for ${e::class.java.simpleName}")
    }

    private fun text(e: Element): List<String> = when (e) {
        is TitleBar -> listOf(e.text)
        is Text -> e.lines
        is VersionLabel -> listOf(e.text)
        is Pill -> if (e.showWord) listOf(e.word) else emptyList()
        is SkipPill -> listOf(e.word)
        is Link -> listOf(e.text)
        is Tape -> listOf(e.text)
        is Callout -> listOf(e.title) + e.sub
        is Step -> listOf(e.n.toString()) + e.lines
        is MarkText -> e.lines
        is Card -> listOfNotNull(e.version) + e.title + listOfNotNull(e.badge) +
            e.lines.flatten() + listOfNotNull(e.more)
        is Row -> when (e.kind) {
            RowKind.NAV, RowKind.STATIC, RowKind.ACTION -> e.title + e.sub + words(e.tag)
            RowKind.SWITCH -> e.title + e.sub + listOfNotNull(e.toggleWord)
            RowKind.SECTION -> e.title + e.sub + listOfNotNull(e.count)
        }
        is SwitchBox -> e.title + e.toggleWord
        is Option -> e.title + e.sub + e.sample + words(e.tag)
        is Swatch -> listOf(e.name)
        is FieldOptionCard -> e.caption
        is NoticePreview -> e.caption
        is PictureCard -> e.name + e.examples.flatten()
        is NightCard -> e.name + e.line + e.label
        is FieldCard -> e.title + e.sub + e.tags.map { it.text }
        is CaptureCard -> listOfNotNull(e.length, e.label)
        is CaptureStage -> listOfNotNull(e.length)
        is ZoneRows -> e.rows.map { it.label }
        else -> emptyList()
    }

    private fun words(tag: Tag?): List<String> = listOfNotNull(tag?.text)

    private fun JsonObjectBuilder.more(e: Element) {
        val tag = (e as? Row)?.tag ?: (e as? Option)?.tag
            ?: (e as? FieldCard)?.tags?.firstOrNull()
        tag?.let { put("tagAt", it.at.written) }
        when (e) {
            is Text -> if (e.align != TextAlign.START) put("align", e.align.written)
            is Dots -> {
                put("count", e.count)
                put("current", e.current)
            }
            is Picture -> put("picture", picture(e.picture, e.animated))
            is Step -> e.picture?.let { put("picture", picture(it, animated = false)) }
            is Row -> when (e.kind) {
                RowKind.NAV, RowKind.STATIC, RowKind.ACTION -> {
                    put("enabled", e.kind != RowKind.STATIC)
                    e.swatch?.let { put("swatch", it.name) }
                }
                RowKind.SWITCH -> {
                    put("enabled", e.enabled)
                    e.on?.let { put("on", it) }
                }
                RowKind.SECTION -> put("open", e.open)
            }
            is SwitchBox -> {
                put("enabled", e.enabled)
                put("on", e.on)
            }
            is Option -> {
                put("selected", e.selected)
                put("enabled", e.enabled)
                val lead = e.lead
                when {
                    lead is IconLeads && lead.id.id == "${e.id.id}.lead" ->
                        put("drawnIcons", icons(lead.icons.map { it.id.value }))
                    lead != null -> error("${e.id.id}: no word for its lead ${lead.id.id}")
                }
            }
            is Chip -> {
                put("selected", e.picked)
                put("stripX", e.stripX)
            }
            is Swatch -> {
                put("selected", e.selected)
                put("swatch", e.colour.name)
            }
            is Panel -> {
                when (val inner = e.inner) {
                    null -> Unit
                    is Field -> put("scale", inner.scale)
                    is FieldStage -> put("scale", inner.scale)
                    else -> error("${e.id.id}: no word for its inner ${inner::class.simpleName}")
                }
                e.inner?.let { inner ->
                    check(inner.id.id == "${e.id.id}.inner") { "${e.id.id}: inner ${inner.id.id}" }
                }
                val shot = (e.inner as? Field)?.shot ?: (e.inner as? FieldStage)?.shot
                put("f", shots(listOfNotNull(shot)))
            }
            is Field -> {
                put("scale", e.scale)
                put("rotationDeg", e.rotationDeg)
                put("f", shots(listOf(e.shot)))
            }
            is FieldPair -> {
                put("scale", e.scale)
                put("f", shots(listOf(e.a, e.b)))
            }
            is FieldOptionCard -> {
                put("selected", e.selected)
                put("scale", e.scale)
                put("f", shots(e.fields))
            }
            is FieldCard -> {
                put("selected", e.selected)
                put("f", shots(listOf(e.field)))
            }
            is PictureCard -> {
                put("selected", e.selected)
                put("picture", picture(e.picture, animated = false))
            }
            is NightCard -> {
                put("selected", e.selected)
                put("picture", picture(e.picture, animated = false))
            }
            is CaptureCard -> put(
                "shot",
                buildJsonObject {
                    put("capture", e.capture)
                    put("picked", e.picked)
                },
            )
            is CaptureStage -> {
                put("on", e.animated)
                put(
                    "shot",
                    buildJsonObject {
                        put("capture", e.capture)
                        put("picked", e.playing)
                        put("before", e.before)
                        put("after", e.after)
                    },
                )
            }
            is CodeSteps -> {
                put("count", e.count)
                put("current", e.current)
            }
            is LinkMotion -> put("on", e.animated)
            is ZoneRows -> put(
                "rows",
                buildJsonArray {
                    e.rows.forEach { row ->
                        add(
                            buildJsonObject {
                                put("kind", row.kind.written)
                                put("of", row.of)
                                put("perLine", row.perLine)
                                put("sizePx", e.sizePx)
                                // Bars in place of the chips, by their zones (KE-206).
                                row.bars.firstOrNull()?.let {
                                    put("bars", row.bars.joinToString(" ") { b -> "${b.now.n}" })
                                    put("barW", it.w)
                                    put("barH", it.h)
                                }
                            },
                        )
                    }
                },
            )
            is KeyTabs -> put("tabs", tabs(Tabs(e.up, e.down)))
            is NoticePreview -> put(
                "notice",
                buildJsonObject {
                    put("colour", e.colour.written)
                    put("selected", e.selected)
                    put(
                        "cards",
                        buildJsonArray {
                            e.cards.forEach { card ->
                                add(
                                    buildJsonObject {
                                        put("header", texts(card.header))
                                        put("action", card.action)
                                        put("body", texts(card.body))
                                    },
                                )
                            }
                        },
                    )
                },
            )
            else -> Unit
        }
    }

    /** The stops of a frame in order, each with what ● does on it. */
    fun stops(frame: ScreenFrame<BuildCtx>, ui: UiState, ctx: (FakeEditor) -> BuildCtx): JsonArray =
        buildJsonArray {
            frame.stops.forEach { stop ->
                add(
                    buildJsonObject {
                        put("id", stop.id.id)
                        put("element", stop.element.id)
                        put("part", frame.partOf(stop.id))
                        put("up", stop.up?.id)
                        put("down", stop.down?.id)
                        put("inStrip", stop.inStrip)
                        put("isNext", stop.isNext)
                        put("within", stop.within?.id)
                        put("pill", stop.pill?.written)
                        put("spoken", spoken(stop.spoken))
                        put("outcome", outcome(ui, ctx) { stop.press(it) })
                    },
                )
            }
        }

    /** The touch-only targets of a frame and what a tap on each does. */
    fun touch(frame: ScreenFrame<BuildCtx>, ui: UiState, ctx: (FakeEditor) -> BuildCtx): JsonArray =
        buildJsonArray {
            frame.touch.forEach { target ->
                add(
                    buildJsonObject {
                        put("element", target.element.id)
                        put("outcome", outcome(ui, ctx) { target.press(it) })
                    },
                )
            }
        }

    /**
     * What [press] does, run on a context of its own made by [ctx] over a new editor that holds
     * [ui]: the outcome and the records after. `view` only where the press changed it; `drop` as
     * the screens it drops; `ui` only where the press changed a record.
     */
    fun outcome(
        ui: UiState,
        ctx: (FakeEditor) -> BuildCtx,
        press: (BuildCtx) -> Outcome?,
    ): JsonObject {
        val editor = FakeEditor(ui)
        val c = ctx(editor)
        val before = editor.ui
        val o = press(c) ?: Outcome()
        return buildJsonObject {
            put("go", o.go?.let(::destination) ?: JsonNull)
            put("pop", o.pop)
            put("reset", o.reset?.let(::destination) ?: JsonNull)
            put("leave", o.leave)
            put("focus", o.focus?.id)
            put("scroll", o.scroll)
            put("view", o.view?.takeIf { it != c.view }?.let(::view) ?: JsonNull)
            put(
                "drop",
                o.drop?.let { drops ->
                    JsonArray(
                        ScreenId.entries.filter { drops(Route(it)) }.map { JsonPrimitive(it.id) },
                    )
                } ?: JsonNull,
            )
            put("say", (o.say as Said?)?.let(::said) ?: JsonNull)
            put("ui", editor.ui.takeIf { it != before }?.let(StateJson::write) ?: JsonNull)
        }
    }

    fun route(r: Route): JsonObject = buildJsonObject {
        put("screen", r.screen.id)
        put("slot", r.slot?.n)
        put("role", r.role?.written)
        // Only on a page about a specialty field.
        r.special?.let { put("special", it.n) }
        r.card?.let { put("card", it) }
        // Only on a page about the captures.
        r.link?.let { put("link", it) }
    }

    private fun destination(d: Destination): JsonObject = route(d as Route)

    fun view(v: ViewState): JsonObject = buildJsonObject {
        put("filter", v.filter)
        put("folded", texts(v.folded.sorted()))
        put("stripScroll", v.stripScroll)
        v.example?.let { put("example", it) }
        v.before?.let { put("before", it) }
        v.picked?.let { put("picked", texts(it.sorted())) }
    }

    fun said(s: Said): JsonObject = buildJsonObject {
        put("id", s.id.value)
        put(
            "args",
            buildJsonArray {
                s.args.forEach { arg ->
                    add(
                        buildJsonObject {
                            when (arg) {
                                is Arg.Text -> {
                                    put("type", "Text")
                                    put("text", arg.text)
                                }
                                is Arg.Str -> {
                                    put("type", "Str")
                                    put("id", arg.id.value)
                                }
                                is Arg.Value -> {
                                    put("type", "Value")
                                    put("id", arg.id.value)
                                }
                                is Arg.Num -> {
                                    put("type", "Num")
                                    put("n", arg.n)
                                }
                            }
                        },
                    )
                }
            },
        )
    }

    fun tabs(t: Tabs): JsonObject = buildJsonObject {
        put("up", t.up.written)
        put("down", t.down.written)
    }

    fun event(e: ShellEvent): JsonObject = buildJsonObject {
        when (e) {
            is ShellEvent.Press -> {
                put("type", "Press")
                put("key", e.key.written)
            }
            is ShellEvent.Tap -> {
                put("type", "Tap")
                put("stop", e.stop.id)
            }
            is ShellEvent.TapTarget -> {
                put("type", "TapTarget")
                put("element", e.element.id)
            }
            is ShellEvent.Hold -> {
                put("type", "Hold")
                put("element", e.element.id)
            }
            ShellEvent.TapPill -> put("type", "TapPill")
            ShellEvent.TapBack -> put("type", "TapBack")
            is ShellEvent.StripDrag -> {
                put("type", "StripDrag")
                put("start", e.start)
                put("dx", e.dx)
            }
            else -> error("a walk holds no $e")
        }
    }

    fun spoken(s: Spoken): JsonObject = buildJsonObject {
        put("label", s.label)
        put("state", s.state)
        put("role", s.role.written)
        put("position", s.position)
    }

    /** The records of a state, as a fixture writes them. */
    fun ui(ui: UiState): JsonObject = StateJson.write(ui)

    private fun JsonObjectBuilder.rect(r: com.alex.karoo.doppio.ui.RectPx, fixed: Boolean) {
        put("x", r.x)
        put("y", r.y)
        put("w", r.w)
        put("h", r.h)
        put("fixed", fixed)
    }

    private fun picture(p: PictureRef, animated: Boolean) = buildJsonObject {
        put("id", p.name)
        put("tint", p.tint?.name)
        put("animated", animated)
        p.version?.let { put("version", it) }
    }

    private fun shots(shots: List<FieldShot>): JsonArray = JsonArray(shots.map(ShotJson::write))

    private fun texts(list: List<String>): JsonArray = JsonArray(list.map(::JsonPrimitive))

    private fun icons(list: List<String>): JsonArray = JsonArray(list.map(::JsonPrimitive))

    /** A frame's own number as JSON: `null` stays `null`. */
    fun number(n: Int?): JsonElement = n?.let(::JsonPrimitive) ?: JsonNull
}

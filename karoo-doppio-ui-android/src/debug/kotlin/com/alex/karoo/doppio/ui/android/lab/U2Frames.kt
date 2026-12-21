package com.alex.karoo.doppio.ui.android.lab

import android.content.Context
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights

/**
 * The lab frames of the kit's element views, by name: each element in each of its states, some
 * side by side. Made by hand from kit elements, with sample words: a lab frame is the one place
 * that types them. Every element that can be a stop is one, so the `focus` extra puts the focus
 * on any of them; a stop's id is its element's, an option of a segmented control is `<id>-<k>`.
 *
 * `reuse-before` and `reuse-after` are one screen whose elements keep their ids and change every
 * part. Shown one after the other, the second must look as it does when it is shown alone.
 */
object U2Frames {
    private val frames: Map<String, () -> ShellFrame<Unit>> = buildMap {
        put("title-bar") { frame("title-bar", listOf(bar("TITLE BAR"))) }
        put("chrome") { chrome(showWord = false) }
        put("chrome-words") { chrome(showWord = true) }
        put("pills") { frame("pills", pills()) }
        put("rows-nav") { frame("rows-nav", navRows()) }
        put("rows-switch") { frame("rows-switch", switchRows()) }
        put("rows-section") { frame("rows-section", sectionRows()) }
        put("switch-box") { frame("switch-box", switchBoxes()) }
        put("options-language") { frame("options-language", languageOptions()) }
        put("options-sample") { frame("options-sample", sampleOptions()) }
        put("options-value") { frame("options-value", valueOptions()) }
        put("segmented") { frame("segmented", segmented()) }
        put("chips") { frame("chips", chips(clear = false)) }
        put("chips-filtered") { frame("chips-filtered", chips(clear = true)) }
        put("swatches") { frame("swatches", swatches()) }
        put("cards") { frame("cards", cards()) }
        put("link") { frame("link", listOf(Link(ElementId("link"), LINK, text = "A text link"))) }
        put("panels") { frame("panels", panels(inner = false)) }
        put("panels-inner") { frame("panels-inner", panels(inner = true)) }
        put("tape") { frame("tape", tapes()) }
        put("callouts") { frame("callouts", callouts()) }
        put("steps") { frame("steps", steps()) }
        put("qr") { frame("qr", listOf(qr())) }
        put("reuse-before") { frame("reuse", reused(after = false)) }
        put("reuse-after") { frame("reuse", reused(after = true)) }
    }

    val all: Map<String, (Context) -> ShellFrame<*>> =
        frames.mapValues { (_, make) -> { _: Context -> make() } }

    /** The chrome at its own places; the tabs and the contextual pill come with the extras. */
    private fun chrome(showWord: Boolean): ShellFrame<Unit> = frame(
        "chrome",
        listOf(
            bar("CHROME"),
            option("one", 150.0, LANGUAGE_H, OptionVariant.LANGUAGE, "One option", selected = true),
            option("two", 246.0, LANGUAGE_H, OptionVariant.LANGUAGE, "Another option"),
            pill("back", 0, Dims.PILL_Y, PillSide.BACK, "Back", showWord),
            pill("next", 380, Dims.PILL_Y, PillSide.ACTION, "Next", showWord, isStatic = true),
        ),
        focus = "two",
    )

    /** Every side and tone: the mark alone, with its word, with a word that is too long. */
    private fun pills(): List<Element> = listOf(false, true, true).flatMapIndexed { i, showWord ->
        val y = 60 + 130 * i
        val word = if (i == 2) "A word too long" else "Word"
        listOf(
            pill("back$i", 0, y, PillSide.BACK, word, showWord),
            pill("action$i", 130, y, PillSide.ACTION, word, showWord, PillTone.ACTION),
            pill("accent$i", 255, y, PillSide.ACTION, word, showWord, PillTone.ACCENT),
            pill("picture$i", 380, y, PillSide.ACTION, word, showWord, PillTone.PICTURE),
        )
    }

    private fun navRows(): List<Element> {
        val icon = IconRef("row_sample")
        val cobalt = ColourRef("cobalt")
        // A title too long for its row, split as the kit's line breaker splits it: 139 high.
        val long = listOf("A title that is too", "long for its row")
        return listOf(
            row("icon", 60, RowKind.NAV, "With an icon", "Its second line", icon = icon),
            row("swatch", 163, RowKind.NAV, "With a swatch", "Cobalt", swatch = cobalt),
            row("single", 266, RowKind.NAV, "Without a sub line", icon = icon),
            rowOf("long", 369, RowKind.NAV, long, listOf("Wraps to two lines"), icon = icon),
            row("static", 508, RowKind.STATIC, "A greyed row", "No stop", icon = icon)
                .copy(spoken = Spoken("A greyed row. No stop", null, SpokenRole.TEXT)),
            // A row apart from the others shows the line over it, also faded.
            row("apart", 630, RowKind.STATIC, "A greyed row apart", "Two lines", icon = icon),
        )
    }

    private fun switchRows(): List<Element> {
        val unavailable = Spoken("A greyed switch", "unavailable", SpokenRole.SWITCH)
        return listOf(
            row("on", 60, RowKind.SWITCH, "Switched on", "One line of help", on = true),
            row("off", 163, RowKind.SWITCH, "Switched off", "One line of help", on = false),
            rowOf(
                "help", 266, RowKind.SWITCH, listOf("Two lines"),
                listOf("The first line of its help text", "and the second one"), on = true,
            ),
            row("greyedOn", 423, RowKind.SWITCH, "Greyed, on", "No stop", on = true)
                .copy(enabled = false, spoken = unavailable),
            row("greyedOff", 526, RowKind.SWITCH, "Greyed, off", "No stop", on = false)
                .copy(enabled = false, spoken = unavailable),
        )
    }

    private fun sectionRows(): List<Element> {
        val icon = IconRef("cat_sample")
        fun section(id: String, y: Int, title: String, count: String?, open: Boolean?) =
            row(id, y, RowKind.SECTION, title, icon = icon.takeIf { count != null })
                .copy(rect = RectPx(0.0, y.toDouble(), 480.0, 64.0), count = count, open = open)

        val heading = Spoken("A plain band", null, SpokenRole.HEADING)
        return listOf(
            section("open", 60, "OPEN", "5 values", open = true),
            section("folded", 140, "FOLDED", "12 values", open = false),
            section("band", 220, "A PLAIN BAND", "1 value", open = null).copy(spoken = heading),
            section("bare", 300, "ITS NAME ALONE", null, open = null).copy(spoken = heading),
        )
    }

    private fun switchBoxes(): List<Element> = listOf(
        switchBox("on", 80, listOf("Switched on"), on = true),
        switchBox("off", 160, listOf("Switched off"), on = false),
        switchBox("greyed", 240, listOf("Greyed, always on"), on = true)
            .copy(
                enabled = false,
                spoken = Spoken("Greyed, always on", "unavailable", SpokenRole.SWITCH),
            ),
        switchBox("long", 320, listOf("A switch whose name", "takes two lines"), on = false),
    )

    private fun languageOptions(): List<Element> {
        val flag = IconRef("flag_sample")
        val language = OptionVariant.LANGUAGE
        val long = listOf("A name too long for", "its place in the list")
        return listOf(
            option("picked", 80.0, LANGUAGE_H, language, "Picked", selected = true)
                .copy(flag = flag),
            option("other", 176.0, LANGUAGE_H, language, "Another one", "Its other name")
                .copy(flag = flag),
            optionOf("long", 272.0, LANGUAGE_H, language, long, listOf("Wraps to two lines"))
                .copy(flag = flag),
        )
    }

    private fun sampleOptions(): List<Element> {
        val sample = OptionVariant.SAMPLE
        return listOf(
            option("one", 80.0, SAMPLE_H, sample, "One line", "How a name shows")
                .copy(sample = listOf("ONE LINE")),
            option("two", 200.0, SAMPLE_H, sample, "Two lines", "How a name shows", selected = true)
                .copy(sample = listOf("TWO LINES", "IN A SAMPLE")),
        )
    }

    private fun valueOptions(): List<Element> {
        val value = OptionVariant.VALUE
        fun lead(of: Option) = of.copy(lead = sign(of))
        return listOf(
            option("single", 80.0, VALUE_H, value, "Nothing in front", "One sub line"),
            lead(option("value", 176.0, VALUE_H, value, "An inner element", "27.8")),
            lead(option("picked", 272.0, VALUE_H, value, "Picked", "21.5", selected = true)),
            lead(option("greyed", 368.0, VALUE_H, value, "Unavailable", "The reason why"))
                .copy(enabled = false),
        )
    }

    /** Three options with each picked, the widest word given more room, then two and four. */
    private fun segmented(): List<Element> {
        val equal = List(3) { (432.0 - 2 * 5 - 2 * 8) / 3 }
        val words = listOf("First", "Second", "Third")
        val long = listOf("Per category", "Top", "Bottom")
        val wide = listOf(166.0, 120.0, 120.0)
        return listOf(
            segmented("first", 80, words, selected = 0, equal),
            segmented("second", 180, words, selected = 1, equal),
            segmented("third", 280, words, selected = 2, equal),
            segmented("wide", 380, long, selected = 0, wide),
            segmented("pair", 480, listOf("Left", "Right"), selected = 1, List(2) { 207.0 }),
            segmented("four", 580, listOf("1", "2", "3", "4"), selected = 3, List(4) { 99.5 }),
        )
    }

    /** The strip of categories; [clear]: one is picked, so the ✕ chip is in front of them. */
    private fun chips(clear: Boolean): List<Element> {
        val start = if (clear) 86 else 30
        val close = Chip(
            ElementId("clear"),
            RectPx(34.0, 85.0, 36.0, 36.0),
            fixed = true,
            slot = null,
            isClear = true,
            picked = false,
            stripX = 34,
        )
        val chips = List(6) { i ->
            val x = start + 85 * i
            Chip(
                ElementId("chip$i"),
                RectPx(x.toDouble(), 70.0, 66.0, 66.0),
                fixed = true,
                slot = IconRef("cat_sample"),
                isClear = false,
                picked = clear && i == 1,
                stripX = x,
            )
        }
        val band = ChipBand(ElementId("band"), RectPx(0.0, 56.0, 480.0, 94.0), fixed = true)
        return listOf(bar("CHIPS"), band) + listOfNotNull(close.takeIf { clear }) + chips
    }

    private fun swatches(): List<Element> {
        val names = listOf("cobalt", "mint", "honey", "noir", "cherry", "no_such_colour")
        return names.mapIndexed { i, name ->
            val rect = RectPx(24.0 + 108 * (i % 4), 80.0 + 124 * (i / 4), 100.0, 116.0)
            val word = name.replace('_', ' ').replaceFirstChar(Char::uppercase)
            Swatch(
                ElementId(name),
                rect,
                colour = ColourRef(name),
                name = word,
                selected = i == 1 || i == 3,
            )
        }
    }

    private fun cards(): List<Element> {
        val hint = Card(
            ElementId("hint"),
            RectPx(24.0, 70.0, 432.0, 104.0),
            kind = CardKind.HINT,
            title = listOf("A hint card"),
            lines = listOf(listOf("Its sub line")),
            version = null,
            badge = null,
            more = null,
        )
        val news = Card(
            ElementId("news"),
            RectPx(24.0, 194.0, 432.0, 190.0),
            kind = CardKind.NEWS,
            title = listOf("the tag line"),
            lines = listOf(listOf("The first item"), listOf("The second item")),
            version = "1.0.0",
            badge = "NEW",
            more = "All updates ›",
        )
        val read = news.copy(
            id = ElementId("read"),
            rect = RectPx(24.0, 404.0, 432.0, 218.0),
            lines = listOf(listOf("An item that goes on", "in a second line"), listOf("Another")),
            badge = null,
        )
        return listOf(hint, news, read)
    }

    /**
     * Three heights, without an inner element and with one. The last inner element fills its
     * panel, as a grid does.
     */
    private fun panels(inner: Boolean): List<Element> {
        val places = listOf(20.0 to 150.0, 186.0 to 200.0, 402.0 to 300.0)
        return places.mapIndexed { i, (y, h) ->
            val id = "panel$i"
            val rect = RectPx(24.0, y, 432.0, h)
            val element: Element = if (i == 2) {
                Text(
                    ElementId("$id.inner"),
                    rect,
                    style = TextStyle.LEAD,
                    lines = listOf("An inner element", "as large as its panel"),
                    align = TextAlign.CENTER,
                )
            } else {
                val size = 238.0 to 126.0
                val x = rect.x + (rect.w - size.first) / 2
                val place = RectPx(x, y + (h - size.second) / 2, size.first, size.second)
                box("$id.inner", place)
            }
            Panel(
                ElementId(id),
                rect,
                inner = element.takeIf { inner },
                spoken = Spoken("A panel", null, SpokenRole.IMAGE).takeIf { inner },
            )
        }
    }

    private fun tapes(): List<Element> {
        val greyed = row("greyed", 60, RowKind.STATIC, "On tap", "Nothing")
            .copy(icon = IconRef("row_sample"))
        fun tape(id: String, y: Double, text: String) = Tape(
            ElementId(id),
            RectPx(184.0, y, 262.0, 34.0),
            text = text,
            angleDeg = -4.0,
        )
        return listOf(
            greyed,
            tape("tape", 91.0, "COMING IN A LATER UPDATE"),
            tape("short", 210.0, "LATER"),
            tape("long", 300.0, "LONGER THAN THE PLACE IT IS GIVEN HERE"),
            tape("straight", 390.0, "STRAIGHT").copy(angleDeg = 0.0),
        )
    }

    private fun callouts(): List<Element> {
        fun callout(id: String, x: Int, y: Int, w: Int, arrow: ArrowDir, sub: List<String>) =
            Callout(
                ElementId(id),
                RectPx(x.toDouble(), y.toDouble(), w.toDouble(), Heights.callout(sub.size)),
                arrow = arrow,
                title = "Arrow ${arrow.name.lowercase()}",
                sub = sub,
                spoken = Spoken("Arrow ${arrow.name}: $sub", null, SpokenRole.TEXT),
            )
        val two = listOf("beside the main", "value")
        return listOf(
            callout("left", 254, 100, 202, ArrowDir.LEFT, two),
            callout("right", 24, 220, 206, ArrowDir.RIGHT, two),
            callout("leftOne", 254, 340, 202, ArrowDir.LEFT, listOf("one line")),
            callout("rightOne", 24, 460, 206, ArrowDir.RIGHT, listOf("one line")),
        )
    }

    private fun steps(): List<Element> {
        val picture = PictureRef("step_sample")
        val text = listOf("The first line of a step", "and its second line.")
        return listOf(
            step(1, 80, picture, text),
            step(2, 168, picture, listOf("One line.")),
            step(3, 256, null, text),
            step(4, 344, null, listOf("One line.")),
        )
    }

    /** A code that a phone reads: `HELLO KAROO`. */
    private fun qr(): Qr = Qr(
        ElementId("qr"),
        RectPx(150.0, 100.0, 180.0, 180.0),
        rows = HELLO,
        spoken = Spoken("A QR code", null, SpokenRole.IMAGE),
    )

    /** The same ids and types, every part of them changed. */
    private fun reused(after: Boolean): List<Element> {
        val option = option("option", 20.0, VALUE_H, OptionVariant.VALUE, "Before", "Sub", true)
        val panel = RectPx(24.0, 130.0, 432.0, 120.0)
        val inner = RectPx(200.0, 160.0, 80.0, 60.0)
        val switch = row("row", 400, RowKind.SWITCH, "Before", "Help", on = true)
        val pill = pill("pill", 24, 600, PillSide.ACTION, "Word", true, PillTone.ACCENT)
        val card = cards()[1].at(RectPx(24.0, 720.0, 432.0, 190.0)) as Card
        if (!after) return listOf(
            option.copy(lead = sign(option), enabled = false),
            Panel(ElementId("panel"), panel, inner = box("panel.inner", inner)),
            segmented("seg", 270, listOf("First", "Second", "Third"), 0, List(3) { 406.0 / 3 }),
            switch.copy(enabled = false),
            pill,
            step(1, 515, PictureRef("step_sample"), listOf("Before")),
            card,
        )
        val id = ElementId("panel.inner")
        val word = Text(id, inner, style = TextStyle.BODY, lines = listOf("Words"))
        return listOf(
            option.copy(title = listOf("After"), selected = false, flag = IconRef("flag_sample")),
            Panel(ElementId("panel"), panel, inner = word),
            segmented("seg", 270, listOf("Left", "Right"), 1, List(2) { 207.0 }),
            row("row", 400, RowKind.NAV, "After", swatch = ColourRef("mint")),
            pill.copy(side = PillSide.BACK, icon = MarkIds.BACK, showWord = false),
            step(1, 515, null, listOf("After")).copy(n = 2),
            card.copy(kind = CardKind.HINT, title = listOf("After"), badge = null, more = null),
        )
    }

    // The elements.

    private fun bar(text: String) = TitleBar(
        ElementId("bar"),
        RectPx(0.0, 0.0, 480.0, 56.0),
        fixed = true,
        text = text,
        spoken = Spoken(text, null, SpokenRole.HEADING),
    )

    private fun pill(
        id: String,
        x: Int,
        y: Int,
        side: PillSide,
        word: String,
        showWord: Boolean,
        tone: PillTone = PillTone.ACTION,
        isStatic: Boolean = false,
    ) = Pill(
        ElementId(id),
        RectPx(x.toDouble(), y.toDouble(), 100.0, 100.0),
        fixed = true,
        side = side,
        word = word,
        showWord = showWord,
        icon = markOf(side),
        isStatic = isStatic,
        tone = tone,
        spoken = Spoken(word, null, SpokenRole.BUTTON).takeUnless { isStatic },
    )

    private fun markOf(side: PillSide): MarkId =
        if (side == PillSide.BACK) MarkIds.BACK else MarkIds.NEXT

    private fun row(
        id: String,
        y: Int,
        kind: RowKind,
        title: String,
        sub: String? = null,
        icon: IconRef? = null,
        swatch: ColourRef? = null,
        on: Boolean? = null,
    ) = rowOf(id, y, kind, listOf(title), listOfNotNull(sub), icon, swatch, on)

    /** A row of [title] lines and [sub] lines, as high as they need ([Heights.row]). */
    private fun rowOf(
        id: String,
        y: Int,
        kind: RowKind,
        title: List<String>,
        sub: List<String>,
        icon: IconRef? = null,
        swatch: ColourRef? = null,
        on: Boolean? = null,
    ) = Row(
        ElementId(id),
        RectPx(0.0, y.toDouble(), 480.0, Heights.row(title.size, sub.size)),
        kind = kind,
        icon = icon,
        swatch = swatch,
        title = title,
        sub = sub,
        on = on,
        toggleWord = on?.let { if (it) "On" else "Off" },
        count = null,
        open = null,
    )

    /** A switch in a box, as high as its [title] lines need ([Heights.switchBox]). */
    private fun switchBox(id: String, y: Int, title: List<String>, on: Boolean) = SwitchBox(
        ElementId(id),
        RectPx(16.0, y.toDouble(), 448.0, Heights.switchBox(title.size)),
        title = title,
        on = on,
        enabled = true,
        toggleWord = if (on) "On" else "Off",
    )

    private fun option(
        id: String,
        y: Double,
        min: Int,
        variant: OptionVariant,
        title: String,
        sub: String? = null,
        selected: Boolean = false,
    ) = optionOf(id, y, min, variant, listOf(title), listOfNotNull(sub), selected)

    /**
     * An option of [title] lines and [sub] lines: [min], its list's least height, or as high as
     * its lines need ([Heights.option]).
     */
    private fun optionOf(
        id: String,
        y: Double,
        min: Int,
        variant: OptionVariant,
        title: List<String>,
        sub: List<String>,
        selected: Boolean = false,
    ) = Option(
        ElementId(id),
        RectPx(24.0, y, 432.0, Heights.option(title.size, sub.size, min)),
        variant = variant,
        title = title,
        sub = sub,
        lead = null,
        flag = null,
        sample = emptyList(),
        selected = selected,
        enabled = true,
    )

    /** An inner element in front of an option's title, 29 px a side, as a value's icon is. */
    private fun sign(of: Option) = Text(
        ElementId("${of.id.id}.lead"),
        RectPx(of.rect.x + 20, of.rect.y + (of.rect.h - 29) / 2, 29.0, 29.0),
        style = TextStyle.CAPTION,
        lines = listOf("ab"),
    )

    /** A plain box with the corner a panel's shadow goes round by default. */
    private fun box(id: String, rect: RectPx) = Picture(
        ElementId(id),
        rect,
        picture = PictureRef("no_such_picture"),
        radius = 14,
        animated = false,
    )

    private fun segmented(
        id: String,
        y: Int,
        options: List<String>,
        selected: Int,
        widths: List<Double>,
    ) = Segmented(
        ElementId(id),
        RectPx(24.0, y.toDouble(), 432.0, 76.0),
        options = options,
        selected = selected,
        widths = widths,
    )

    private fun step(n: Int, y: Int, picture: PictureRef?, lines: List<String>) = Step(
        ElementId("step$n"),
        RectPx(24.0, y.toDouble(), 432.0, 76.0),
        n = n,
        picture = picture,
        lines = lines,
    )

    // The frame.

    private fun frame(
        id: String,
        elements: List<Element>,
        focus: String? = null,
    ): ShellFrame<Unit> {
        val stops = elements.flatMap(::stops)
        val start = focus?.let(::StopId) ?: stops.firstOrNull()?.id
        val lowest = elements.filter { !it.fixed }.maxOfOrNull { it.rect.y + it.rect.h } ?: 0.0
        val screen = ScreenFrame(
            id = id,
            elements = elements,
            stops = stops,
            start = start,
            contentHeight = maxOf(Dims.SCREEN_H, lowest.toInt() + EngineDims.TAIL),
            topInset = null,
            hasBar = elements.any { it is TitleBar },
            onBack = null,
        )
        return ShellFrame(
            screen,
            focus = start,
            ring = false,
            scroll = 0,
            stripScroll = 0,
            tabs = null,
            pill = null,
        )
    }

    /** The stops on [e]: none, one, or one per option of a segmented control. */
    private fun stops(e: Element): List<Stop<Unit>> = when (e) {
        is Segmented -> e.options.indices.map { k -> stop("${e.id.id}-$k", e, SpokenRole.OPTION) }
        is Row -> {
            val band = e.kind == RowKind.SECTION && e.open == null
            val role = if (e.kind == RowKind.SWITCH) SpokenRole.SWITCH else SpokenRole.BUTTON
            if (band || !e.enabled || e.kind == RowKind.STATIC) emptyList()
            else listOf(stop(e.id.id, e, role))
        }
        is SwitchBox -> listOfNotNull(stop(e.id.id, e, SpokenRole.SWITCH).takeIf { e.enabled })
        is Pill -> listOfNotNull(stop(e.id.id, e, SpokenRole.BUTTON).takeIf { e.isStatic })
        is Option, is Swatch -> listOf(stop(e.id.id, e, SpokenRole.OPTION))
        is Chip, is Card, is Link -> listOf(stop(e.id.id, e, SpokenRole.BUTTON))
        else -> emptyList()
    }

    private fun stop(id: String, on: Element, role: SpokenRole): Stop<Unit> = Stop(
        id = StopId(id),
        element = on.id,
        inStrip = on is Chip,
        isNext = on is Pill,
        pill = PillWord.OPEN,
        spoken = Spoken("Stop $id", null, role),
        press = { Outcome() },
    )

    private val LINK = RectPx(24.0, 80.0, 260.0, 60.0)

    /**
     * The least heights of the lists' options, as the app's lists have them: a language 88, a
     * value 84 (88 with its second line), a long-name sample 108.
     */
    private const val LANGUAGE_H = 88
    private const val VALUE_H = 84
    private const val SAMPLE_H = 108

    private val HELLO = listOf(
        "111111101000001111111",
        "100000100011101000001",
        "101110100000101011101",
        "101110100001101011101",
        "101110101111101011101",
        "100000101000101000001",
        "111111101010101111111",
        "000000000101100000000",
        "011111110110000110001",
        "011001001101100101100",
        "101011100011010001110",
        "011001011010010011100",
        "100111110001010110101",
        "000000001110100101000",
        "111111101000001000110",
        "100000101000010101111",
        "101110101000100100101",
        "101110101100111111000",
        "101110101010111100100",
        "100000101001010011100",
        "111111100101000010110",
    )
}

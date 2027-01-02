package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reads the field's fixture files, for the JVM tests and for the debug tools. Every function
 * takes the packed file as a stream and leaves closing it to the caller.
 *
 * The line files are large unpacked, so they are read as sequences: take one once, while its
 * stream is open, and do not collect a whole file into a list.
 */
object FixtureLoader {
    /**
     * `metrics.json.gz`, ready to replay, with the `id` and `standIn` of the metrics that
     * recorded it. A file of another format stops at once, as the line files do; a file without
     * `id` or `standIn` fails: every recording of format 2 has both.
     */
    fun metrics(gz: InputStream): FixtureMetrics {
        val o = document(gz)
        checkFormat(o["format"]?.jsonPrimitive?.intOrNull ?: 1)
        return FixtureMetrics(
            id = o.text("id"),
            standIn = o.bool("standIn"),
            tokenHash = o.text("tokenHash"),
            iconInk = o.getValue("iconInk").jsonObject.mapValues { (_, ink) ->
                InkBox(ink.jsonObject.num("top"), ink.jsonObject.num("bottom"))
            },
            texts = queries(o).associate {
                FixtureMetrics.TextKey(it.face, it.sizePx, it.text) to it.box
            },
            rows = o.objects("rows").associate { rowKey(it) to recordedRows(it) },
            glyphs = o.objects("glyphRows").associate { g ->
                val ch = g.text("ch").single()
                FixtureMetrics.GlyphKey(g.enum<Face>("face"), g.int("size"), ch) to
                    g.objects("rows").map { RowInk(it.int("y"), it.num("sum"), it.num("cx")) }
            },
        )
    }

    /** Every `text` entry of `metrics.json.gz`. */
    fun textQueries(gz: InputStream): List<TextQuery> = queries(document(gz))

    /**
     * The cases of `fits.jsonl.gz` or of `plans.jsonl.gz`, as specs, one per line. Lines without
     * a field are left out: the main sizes of Same for all and the lone zone chips. A fit has no
     * colours, so its case takes the light theme and the palette of a line without one: Karoo's
     * colour, Highlight Main, Zone colours Shades, Zone tint Follow highlight, Main tone Muted.
     */
    fun cases(gz: InputStream): Sequence<FixtureCase> =
        lines(gz).filter { isCase(it) }.map { case(it, Theme.LIGHT) }

    /** `plans.jsonl.gz`: each line twice, in the light and then in the dark theme. */
    fun plans(gz: InputStream): Sequence<PlanCase> = lines(gz).flatMap { o ->
        val ops = PlanJson.decodeOps(o.getValue("ops").jsonArray)
        Theme.entries.map { theme -> planCase(o, theme, ops) }
    }

    /** `fits.jsonl.gz`: every line with its expected numbers and its tags. */
    fun fits(gz: InputStream): Sequence<FitLine> = lines(gz).map { o ->
        if ("same" in o) sameCase(o) else fitCase(o)
    }

    /** `names.jsonl.gz`. */
    fun names(gz: InputStream): Sequence<NameCase> = lines(gz).map(::nameCase)

    private fun document(gz: InputStream): JsonObject {
        val text = GZIPInputStream(gz).bufferedReader().readText()
        return Json.parseToJsonElement(text).jsonObject
    }

    private fun checkFormat(format: Int) = check(format == FieldFormat.FORMAT) {
        "field fixtures of format $format; this code reads ${FieldFormat.FORMAT}: " +
            "record them again, or use the recording made with this code"
    }

    /**
     * The lines of a file. The first one is the recording's head, `{format, device}`, without an
     * id: a file of another format stops there, so stale fixtures say so instead of missing a key.
     */
    private fun lines(gz: InputStream): Sequence<JsonObject> =
        GZIPInputStream(gz, BUFFER).bufferedReader().lineSequence()
            .filter { it.isNotEmpty() }
            .map { Json.parseToJsonElement(it).jsonObject }
            .filter { o ->
                if ("id" in o) return@filter true
                checkFormat(o["format"]?.jsonPrimitive?.intOrNull ?: 1)
                false
            }

    private const val BUFFER = 1 shl 16

    private fun JsonObject.objects(key: String): List<JsonObject> =
        (getValue(key) as JsonArray).map { it.jsonObject }

    // metrics.json.gz

    private fun queries(o: JsonObject): List<TextQuery> = o.objects("text").map {
        TextQuery(
            face = it.enum<Face>("face"),
            sizePx = it.num("size"),
            text = it.text("text"),
            box = TextBox(
                advance = it.num("advance"),
                inkLeft = it.num("inkLeft"),
                inkRight = it.num("inkRight"),
                ascent = it.num("ascent"),
                descent = it.num("descent"),
            ),
        )
    }

    private fun rowKey(o: JsonObject): RowKey = when (val kind = o.text("kind")) {
        "value" -> RowKey.Value(
            text = o.text("text"),
            sizePx = o.int("size"),
            baseFrac = o.num("baseFrac"),
            anchor = o.enum<Anchor>("anchor"),
            xFrac = o.num("xFrac"),
            grey = o.bool("grey"),
            flat = o.bool("flat"),
            face = if ("face" in o) o.enum<Face>("face") else Face.VALUE,
            stroke = if ("stroke" in o) o.num("stroke") else 0.0,
        )
        "label" -> FixtureMetrics.replayKey(
            RowKey.Label(
                text = o.text("text"),
                face = Face.LABEL,
                sizePx = o.num("size"),
                baseFrac = o.num("baseFrac"),
                xFrac = o.num("xFrac"),
            ),
        )
        else -> throw IllegalArgumentException("metrics.json.gz: no row kind $kind")
    }

    /** A probe without ink is written as `null` rows: its span is the bitmap's first row. */
    private fun recordedRows(o: JsonObject): FixtureMetrics.RecordedRows {
        val base = o.int("baselineRow")
        val span = RowSpan(o.intOrNull("first") ?: -base, o.intOrNull("last") ?: -base)
        return FixtureMetrics.RecordedRows(span, base, o.int("h"))
    }

    // fits.jsonl.gz

    private fun fitCase(o: JsonObject): FitCase {
        val out = o.getValue("out").jsonObject
        return FitCase(
            case = case(o, Theme.LIGHT),
            out = FitOut(
                m = out.int("m"),
                s = out.int("s"),
                secText = out.textOrNull("secText"),
                step = out.int("step"),
                stepDown = out.int("stepDown"),
                baseline = out.num("baseline"),
                secondBaseline = out.numOrNull("secondBaseline"),
                labelTop = out.numOrNull("labelTop"),
                iconY = out.numOrNull("iconY"),
                name = out.text("name"),
                nameSize = out.num("nameSize"),
                same = out.intOrNull("same"),
            ),
            stab = if ("stab" in o) o.text("stab") else null,
            held = if ("held" in o) o.text("held") else null,
            safe = "safe" in o && o.bool("safe"),
        )
    }

    private fun sameCase(o: JsonObject) = SameCase(
        id = o.text("id"),
        cellKey = o.text("cell"),
        style = style(o.getValue("style").jsonObject),
        env = env(o.getValue("env").jsonObject),
        probes = o.getValue("probes").toString(),
        main = o.getValue("out").jsonObject.int("main"),
    )

    // plans.jsonl.gz

    private fun planCase(o: JsonObject, theme: Theme, ops: List<DrawOp>): PlanCase {
        val field = o.getValue("field").jsonObject
        val chip = if (field.text("type") == CHIP) {
            ChipCase(
                zone = second(field.getValue("zone").jsonObject) as Second.Zone,
                sizePx = field.int("sizePx"),
            )
        } else {
            null
        }
        val case = case(o, theme, chip)
        return PlanCase(
            case = case,
            w = o.int("w"),
            h = o.int("h"),
            headerBandPx = o.int("headerBandPx"),
            ops = ops,
            hex = o.objects("ops").map {
                it.getValue("hex").jsonObject.text(theme.name.lowercase())
            },
            chip = chip,
        )
    }

    /** The `type` of a lone zone chip's field, which is no [FieldContent]. */
    private const val CHIP = "ZoneChip"

    // names.jsonl.gz

    private fun nameCase(o: JsonObject) = NameCase(
        id = o.text("id"),
        lang = o.text("lang"),
        name = FieldName(o.text("full"), o.texts("shorts")),
        cellKey = o.text("cell"),
        icons = o.int("icons"),
        mode = o.text("longNames"),
        topLine = o.bool("topLine"),
        noOverflow = o.bool("noOverflow"),
        room = o.num("room"),
        left = o.num("left"),
        how = o.text("how"),
        overflow = o.bool("overflow"),
        lines = o.objects("lines").map {
            NameCase.Line(
                text = it.text("text"),
                size = it.num("size"),
                x = it.num("x"),
                baseline = it.num("baseline"),
                capsTop = it.num("capsTop"),
            )
        },
        cjkWrap = "cjkWrap" in o && o.bool("cjkWrap"),
        halves = if ("halves" in o) o.texts("halves") else emptyList(),
    )

    // A case: the parts that the files share.

    private fun isCase(o: JsonObject): Boolean =
        "field" in o && o.getValue("field").jsonObject.text("type") != CHIP

    private fun case(o: JsonObject, theme: Theme, chip: ChipCase? = null) = FixtureCase(
        id = o.text("id"),
        cellKey = o.textOrNull("cell").orEmpty(),
        content = chip?.let(::emptyField) ?: content(o.getValue("field").jsonObject),
        style = style(o.getValue("style").jsonObject),
        env = env(o.getValue("env").jsonObject),
        palette = palette(o["palette"]?.jsonObject, theme),
    )

    private fun emptyField(chip: ChipCase) = FieldContent.Values(
        name = FieldName("", emptyList()),
        icons = emptyList(),
        main = MainText.Dashes,
        second = chip.zone,
    )

    private fun content(o: JsonObject): FieldContent = when (val type = o.text("type")) {
        "Values" -> FieldContent.Values(
            name = name(o),
            icons = o.texts("icons").map(::IconId),
            main = main(o.getValue("main").jsonObject),
            second = o.orNull("second")?.let { second(it.jsonObject) },
            nameProbe = o.orNull("nameProbe")?.jsonObject
                ?.let { NameProbe(it.text("main"), it.textOrNull("second")) },
            widest = if ("widest" in o) o.text("widest") else null,
            bar = o["bar"]?.jsonObject?.let(::bar),
            mainRoom = if ("mainRoom" in o) o.text("mainRoom") else null,
        )
        "Unset" -> FieldContent.Unset(
            name = name(o),
            glyph = IconId(o.text("glyph")),
            hint = o.text("hint"),
            hintShort = o.text("hintShort"),
        )
        else -> throw IllegalArgumentException("no field $type")
    }

    private fun bar(o: JsonObject): ZoneBar {
        fun spot(key: String) =
            o[key]?.jsonObject?.let { ZoneSpot(n = it.int("n"), tenth = it.int("tenth")) }
        return ZoneBar(o.enum<ZoneKind>("kind"), o.int("of"), spot("now"), spot("average"))
    }

    private fun name(o: JsonObject): FieldName =
        o.getValue("name").jsonObject.let { FieldName(it.text("full"), it.texts("shorts")) }

    private fun main(o: JsonObject): MainText = when (val type = o.text("type")) {
        "Text" -> MainText.Text(o.text("text"), o.bool("live"))
        "Dashes" -> MainText.Dashes
        "Words" -> MainText.Words(o.text("text"), yields = "yields" in o)
        else -> throw IllegalArgumentException("no main $type")
    }

    private fun second(o: JsonObject): Second = when (val type = o.text("type")) {
        "Text" -> Second.Text(o.text("text"), icon(o), o.bool("live"))
        "Zone" -> Second.Zone(
            n = o.int("n"),
            of = o.int("of"),
            kind = o.enum<ZoneKind>("kind"),
            word = o.text("word"),
            icon = icon(o),
            live = o.bool("live"),
            tenth = if ("tenth" in o) o.int("tenth") else null,
        )
        "Missing" -> Second.Missing(
            icon(o),
            zone = "zone" in o,
            chip = o["chip"]?.let { second(it.jsonObject) as Second.Zone },
            zones = "zones" !in o,
        )
        "Held" -> Second.Held(second(o.getValue("last").jsonObject))
        else -> throw IllegalArgumentException("no second $type")
    }

    private fun icon(o: JsonObject): IconId? = o.textOrNull("icon")?.let(::IconId)

    /**
     * A recorded style: its Secondary size is a step of the rider's rules, −3 … 3. The keys of the
     * zone bar are there only where they are not Text's, On and On, Rarely of Over 1000 W
     * and one colour.
     */
    private fun style(o: JsonObject) = FieldStyle(
        layout = o.enum<Layout>("layout"),
        iconOrder = o.enum<IconOrder>("iconOrder"),
        secondarySize = o.int("secondarySize").also { step ->
            require(SecondarySize.entries.any { it.step == step }) { "no Secondary size $step" }
        },
        line = o.enum<Line>("line"),
        longNames = o.enum<LongNames>("longNames"),
        mainSize = o.enum<MainSize>("mainSize"),
        zoneBar = "zoneBar" in o,
        dataIcons = o.bool("dataIcons"),
        lapAvgBar = o.bool("lapAvgBar"),
        secondaryFit = o.enum<SecondaryFit>("secondaryFit"),
        secondaryFont = o.enum<SecondaryFont>("secondaryFont"),
        secondaryRules = SecondaryRules.CURRENT,
        mainBold = o.int("mainBold"),
        secondBold = o.int("secondBold"),
        zoneNumber = "zoneNumber" !in o,
        averageBar = "averageBar" !in o,
        over1000 = "over1000" in o,
        barOneColour = "barOneColour" !in o,
        zoneMain = "zoneMain" in o,
        secondIcon = "secondIcon" !in o,
        zonesAlike = "zonesAlike" in o,
        averageTitle = if ("averageTitle" in o) o.enum("averageTitle") else AverageTitle.OFF,
        averageAsName = "averageAsName" in o,
    )

    private fun env(o: JsonObject) = FieldEnv(
        cardsOff = o.bool("cardsOff"),
        align = o.enum<Align>("align"),
        extra = o.orNull("extra")?.let { extra(it.jsonObject) },
    )

    private fun extra(o: JsonObject): FieldExtra = when (val type = o.text("type")) {
        "WindDial" -> FieldExtra.WindDial(o.num("deg"))
        "GearLadder" ->
            FieldExtra.GearLadder(o.int("cogs"), o.int("current"), o.int("mainPx"))
        else -> throw IllegalArgumentException("no extra $type")
    }

    private fun palette(o: JsonObject?, theme: Theme) = PaletteSpec(
        theme = theme,
        colour = ColourId(o?.text("colour") ?: "karoo"),
        highlight = o?.enum<Highlight>("highlight") ?: Highlight.MAIN,
        zoneColours = o?.enum<ZoneColours>("zoneColours") ?: ZoneColours.SHADES,
        zoneTint = o?.enum<ZoneTint>("zoneTint") ?: ZoneTint.FOLLOW_HIGHLIGHT,
        mainTone = o?.enum<MainTone>("mainTone") ?: MainTone.MUTED,
        lastZones = o == null || "lastZones" !in o,
    )
}

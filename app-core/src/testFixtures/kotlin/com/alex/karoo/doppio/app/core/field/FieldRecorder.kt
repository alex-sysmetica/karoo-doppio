package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.NameLayout
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.Modifier
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Records the field fixtures from the code (KE-123, format 2): [FieldCases] through the
 * [FieldEngine] on the rider's rules (`SecondaryRules.CURRENT`), with [metrics] answering the
 * measurements. The device runs it with the Android metrics, kept as they are asked, so the JVM
 * tests replay the device's own answers.
 *
 * - `fits.jsonl.gz`: every case's fit (`engine.plan(spec).fit`), the fallback plan's fit once per
 *   cell, layout, name, icons and main (`safe`), the digit variants (`stab`), the held seconds of
 *   Header (`held`), and Baseline's main size under Same for all per cell (`same`).
 * - `plans.jsonl.gz`: the plans of [FieldCases.PLAN_FIELDS], the fields without data and the
 *   extras, each with the hex of every op in both themes; and the lone zone chips.
 * - `names.jsonl.gz`: every name in every language, in a cell of each label size, beside 0, 1 or
 *   2 icons, each way of Long names, as Baseline and as Header lay it out.
 *
 * Plain Kotlin: the debug app runs it; a JVM test runs it on stand-in metrics.
 */
class FieldRecorder(private val metrics: FieldMetrics) {
    private val engine = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        headerIcons = HeaderIconsGen,
        baselineIcons = BaselineIconsGen,
        metrics = metrics,
    )
    private val le = LayoutEnv(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen),
        metrics = metrics,
        cache = EngineCache(),
        headerReach = HeaderIconsGen.reach(),
    )

    /** Where the lines go, one by one, so a recording never holds a whole file. */
    interface Sink {
        fun fit(line: JsonObject)
        fun plan(line: JsonObject)
        fun name(line: JsonObject)
    }

    /** The lines in memory: for a quick run on the JVM. */
    class Lines : Sink {
        val fits = mutableListOf<JsonObject>()
        val plans = mutableListOf<JsonObject>()
        val names = mutableListOf<JsonObject>()

        override fun fit(line: JsonObject) {
            fits += line
        }

        override fun plan(line: JsonObject) {
            plans += line
        }

        override fun name(line: JsonObject) {
            names += line
        }
    }

    /** Everything into [sink], or only the cells of [cells] (a quick run). */
    fun record(sink: Sink, cells: List<String> = FieldCases.cells) {
        val safes = HashSet<String>()
        val sames = LinkedHashMap<String, JsonObject>()
        var palette = 0
        cells.forEach { key ->
            val cell = engine.cell(key)
            FieldCases.looks.forEach { look ->
                FieldCases.fields.forEach { field ->
                    val env = look.env.copy(extra = field.extra)
                    val id = "$key.${look.tag}.${field.id}"
                    val spec = FieldSpec(cell, field.content, look.style, env)
                    val plan = engine.plan(spec)
                    sink.fit(fitLine(id, key, spec, plan.fit))
                    safe(id, key, spec, safes)?.let(sink::fit)
                    val style = look.style
                    if (style.mainSize == MainSize.SAME && style.layout == Layout.BASELINE) {
                        same(key, look, cell, sames)
                    }
                    if (!FieldCases.planned(field)) return@forEach
                    sink.plan(planLine(id, key, spec, plan, palette++))
                    if (field.id !in FieldCases.PLAN_FIELDS) return@forEach
                    if (look.tag in FieldCases.STAB_LOOKS) {
                        FieldCases.DIGITS.forEach { d ->
                            val variant = spec.copy(content = digits(field.content, d))
                            val vid = "$id.stab$d"
                            safe(vid, key, variant, safes)?.let(sink::fit)
                            sink.fit(
                                tagged(
                                    fitLine(vid, key, variant, engine.plan(variant).fit), "stab",
                                    id,
                                ),
                            )
                        }
                    }
                    val values = field.content as FieldContent.Values
                    val second = values.second
                    if (look.style.layout == Layout.HEADER && second != null) {
                        val held = spec.copy(content = values.copy(second = Second.Held(second)))
                        safe("$id.held", key, held, safes)?.let(sink::fit)
                        sink.fit(
                            tagged(
                                fitLine("$id.held", key, held, engine.plan(held).fit),
                                "held",
                                id,
                            ),
                        )
                    }
                }
            }
        }
        sames.values.forEach(sink::fit)
        chips().forEach(sink::plan)
        names(cells, sink)
        words(cells)
    }

    /**
     * Plans the field's own words in every language, for their measurements only: a test plans
     * them again and looks where they end.
     */
    private fun words(cells: List<String>) {
        val look = FieldCases.looks.first()
        cells.forEach { key ->
            FieldCases.words.forEach {
                engine.plan(FieldSpec(engine.cell(key), it.content, look.style, look.env))
            }
        }
    }

    private fun fitLine(id: String, key: String, spec: FieldSpec, fit: FitInfo): JsonObject =
        buildJsonObject {
            put("id", id)
            put("cell", key)
            put("style", FieldJson.style(spec.style))
            put("field", FieldJson.content(spec.content))
            put("env", FieldJson.env(spec.env))
            put(
                "out",
                buildJsonObject {
                    put("m", fit.main)
                    put("s", fit.second)
                    put("secText", fit.secondText)
                    put("step", fit.step)
                    put("stepDown", fit.stepDown)
                    put("baseline", spec.cell.baseline)
                    put("secondBaseline", fit.secondBaseline)
                    put("labelTop", fit.labelTop)
                    put("iconY", fit.iconY)
                    put("name", fit.name)
                    put("nameSize", fit.nameSize)
                    put("same", fit.sameSize)
                },
            )
        }

    private fun tagged(line: JsonObject, tag: String, of: String) =
        JsonObject(line + (tag to JsonPrimitive(of)))

    /** The fallback plan's fit, once per cell, layout, name, icons and main. */
    private fun safe(id: String, key: String, spec: FieldSpec, seen: MutableSet<String>):
        JsonObject? {
        val values = spec.content as? FieldContent.Values ?: return null
        val once = listOf(key, spec.style.layout, values.name, values.icons, values.main)
            .toString()
        if (!seen.add(once)) return null
        val plan = engine.safePlan(spec)
        val line = fitLine("$id.safe", key, spec, plan.fit)
        return JsonObject(line + ("safe" to JsonPrimitive(true)))
    }

    private fun same(
        key: String,
        look: FieldCases.Look,
        cell: Cell,
        sames: MutableMap<String, JsonObject>,
    ) {
        val id = "$key.${look.tag}.same-size"
        if (id in sames) return
        sames[id] = buildJsonObject {
            put("id", id)
            put("cell", key)
            put("style", FieldJson.style(look.style))
            put("env", FieldJson.env(look.env))
            put("probes", "the engine's")
            put("same", true)
            val main = engine.sameMainSize(cell, look.style, look.env)
            put("out", buildJsonObject { put("main", main) })
        }
    }

    private fun planLine(id: String, key: String, spec: FieldSpec, plan: FieldPlan, i: Int) =
        buildJsonObject {
            put("id", id)
            put("cell", key)
            put("style", FieldJson.style(spec.style))
            put("field", FieldJson.content(spec.content))
            put("env", FieldJson.env(spec.env))
            put("palette", FieldJson.palette(FieldCases.palette(i, Theme.LIGHT)))
            put("w", plan.w)
            put("h", plan.h)
            put("headerBandPx", plan.headerBandPx)
            put("ops", ops(plan, i))
        }

    /** The ops of a plan with the hex of each in both themes. */
    private fun ops(plan: FieldPlan, i: Int): JsonArray {
        val encoded = Json.parseToJsonElement(PlanJson.encode(plan)).jsonObject
            .getValue("ops").jsonArray
        val palettes = Theme.entries.associateWith {
            FieldPalette.of(FieldCases.palette(i, it), ColourTableGen, FieldTokensGen)
        }
        return JsonArray(
            encoded.zip(plan.ops).map { (json, op) ->
                JsonObject(
                    json.jsonObject + (
                        "hex" to buildJsonObject {
                            palettes.forEach { (theme, p) ->
                                put(theme.name.lowercase(), hexOf(p.fill(roleOf(op))))
                            }
                        }
                        ),
                )
            },
        )
    }

    /** The lone zone chips: both kinds, every zone, three sizes. */
    private fun chips(): List<JsonObject> = buildList {
        var i = 0
        listOf(ZoneKind.HR to 5, ZoneKind.POWER to 7).forEach { (kind, of) ->
            (1..of).forEach { n ->
                CHIP_SIZES.forEach { size ->
                    val zone = Second.Zone(n, of, kind, "ZONE", null, live = true)
                    val plan = engine.zoneChip(zone, size)
                    val style = FieldCases.looks.first().style.copy(zoneBar = false)
                    add(
                        buildJsonObject {
                            put("id", "chip.${kind.name.lowercase()}.$n-of-$of.$size")
                            put("cell", JsonNull)
                            put("style", FieldJson.style(style))
                            put(
                                "field",
                                buildJsonObject {
                                    put("type", "ZoneChip")
                                    put("zone", FieldJson.second(zone))
                                    put("sizePx", size)
                                },
                            )
                            put("env", FieldJson.env(FieldEnv(cardsOff = false)))
                            val palette = FieldCases.palette(i, Theme.LIGHT)
                            put("palette", FieldJson.palette(palette))
                            put("w", plan.w)
                            put("h", plan.h)
                            put("headerBandPx", plan.headerBandPx)
                            put("ops", ops(plan, i))
                        },
                    )
                    i++
                }
            }
        }
    }

    /**
     * Every name, in a cell of each label size: as Baseline (0 … 2 icons) and Header lay it out.
     */
    private fun names(cells: List<String>, sink: Sink) {
        val keys = FieldCases.nameCells.filter { it in cells }
        FieldCases.langs.forEach { lang ->
            FieldCases.names(lang).forEach { (slug, name) ->
                keys.forEach { key ->
                    val cell = engine.cell(key)
                    NameMode.entries.forEach { mode ->
                        val written = MODES.getValue(mode)
                        (0..2).forEach { icons ->
                            val line = name(
                                lang.value, slug, name, key, cell, icons, written, mode,
                                header = false,
                            )
                            sink.name(line)
                        }
                        sink.name(name(lang.value, slug, name, key, cell, 1, written, mode, true))
                    }
                }
            }
        }
    }

    private fun name(
        lang: String,
        slug: String,
        name: FieldName,
        key: String,
        cell: Cell,
        icons: Int,
        mode: String,
        nameMode: NameMode,
        header: Boolean,
    ): JsonObject {
        val options = HeaderOptions(
            mode = nameMode,
            pairGap = SecondaryRules.CURRENT.iconPairGap,
            topLine = header,
            noOverflow = !header || nameMode != NameMode.WRAP,
        )
        val laid: NameLayout = NameLines.layout(cell, name, icons, options, le)
        val layout = if (header) "header" else "baseline"
        // A Japanese name without a space that the rule breaks in the middle (CjkWrapTest's).
        val cjk = lang == "ja" && ' ' !in name.full && laid.how == NameLayout.How.WRAPPED &&
            laid.lines.size == 2
        return buildJsonObject {
            put("id", "$key.$lang.$slug.i$icons.$mode.$layout")
            put("lang", lang)
            put("name", slug)
            put("full", name.full)
            put("shorts", JsonArray(name.shorts.map(::JsonPrimitive)))
            put("cell", key)
            put("labelSize", cell.m.labelSize)
            put("icons", icons)
            put("longNames", mode)
            put("layout", layout)
            put("topLine", header)
            put("noOverflow", options.noOverflow)
            put("room", laid.room)
            put("left", laid.left)
            put("how", HOW.getValue(laid.how))
            put("overflow", laid.overflow)
            put(
                "lines",
                buildJsonArray {
                    laid.lines.forEach { line ->
                        add(
                            buildJsonObject {
                                put("text", line.text)
                                put("size", line.size)
                                put("x", line.x)
                                put("baseline", line.baseline)
                                put("capsTop", line.capsTop)
                            },
                        )
                    }
                },
            )
            if (cjk) {
                put("cjkWrap", true)
                put("halves", JsonArray(laid.lines.map { JsonPrimitive(it.text) }))
            }
        }
    }

    private companion object {
        val CHIP_SIZES = listOf(25, 30, 36)

        val MODES = mapOf(
            NameMode.WRAP to "wrap",
            NameMode.SHORTEN to "shorten",
            NameMode.BEST_FIT to "best_fit",
        )

        val HOW = mapOf(
            NameLayout.How.NATIVE to "native",
            NameLayout.How.WRAPPED to "wrapped",
            NameLayout.How.SHORT to "short",
            NameLayout.How.SMALLER to "smaller",
            NameLayout.How.SHORT_SMALLER to "short, smaller",
        )

        /**
         * [content] with every digit of its texts, its zone and how far through it, set to [d]; so
         * are the two places in a bar of its own.
         */
        fun digits(content: FieldContent, d: Int): FieldContent {
            val v = content as FieldContent.Values
            val to = { text: String -> text.replace(Regex("\\d"), d.toString()) }
            val main = (v.main as? MainText.Text)?.let { it.copy(text = to(it.text)) } ?: v.main
            val second = when (val s = v.second) {
                is Second.Text -> s.copy(text = to(s.text))
                is Second.Zone ->
                    s.copy(n = d.coerceIn(1, s.of), tenth = s.tenth?.let { d.coerceIn(0, 9) })
                else -> s
            }
            fun spot(spot: ZoneSpot?, of: Int) = spot?.let { ZoneSpot(d.coerceIn(1, of), d) }
            val bar = v.bar?.let {
                it.copy(now = spot(it.now, it.of), average = spot(it.average, it.of))
            }
            return v.copy(main = main, second = second, bar = bar)
        }

        fun roleOf(op: DrawOp): ColourRole = when (op) {
            is DrawOp.Glyph -> op.role
            is DrawOp.Line -> op.role
            is DrawOp.Box -> op.role
            is DrawOp.Poly -> op.role
            is DrawOp.Icon -> op.role
            is DrawOp.Arc -> op.role
            is DrawOp.Stroke -> op.role
        }

        fun hexOf(fill: Fill): String = when (fill) {
            is Fill.Solid -> {
                val hex = "%08X".format(fill.argb)
                "#" + if (hex.startsWith("FF")) hex.drop(2) else hex
            }
        }
    }
}

/**
 * The field files of a recording (format 2): each line file starts with a head without an id,
 * `{format: 2, device}`; `metrics.json.gz` holds the format, the device, the metrics' `id` and
 * `standIn`, the token hash, the fonts' SHA-256, the icon ink and every measurement asked. Gzip
 * without a time or a name.
 */
object FieldFormat {
    const val FORMAT = 2

    fun head(device: String): JsonObject = buildJsonObject {
        put("format", FORMAT)
        put("device", device)
    }

    /** Writes lines held in memory and the metrics into [dir]. */
    fun write(dir: File, head: JsonObject, lines: FieldRecorder.Lines, metrics: JsonObject) {
        Writer(dir, head).use { w ->
            lines.fits.forEach(w::fit)
            lines.plans.forEach(w::plan)
            lines.names.forEach(w::name)
            w.metrics(metrics)
        }
    }

    /**
     * Writes the three line files as the lines come, each after its head, then the metrics.
     * Empties [dir] of the four files first.
     */
    class Writer(dir: File, head: JsonObject) : FieldRecorder.Sink, java.io.Closeable {
        private val metricsFile = File(dir, METRICS)
        private val fits: java.io.Writer
        private val plans: java.io.Writer
        private val names: java.io.Writer

        init {
            dir.mkdirs()
            listOf(FITS, PLANS, NAMES, METRICS).forEach { File(dir, it).delete() }
            val opened = mutableListOf<java.io.Writer>()
            try {
                listOf(FITS, PLANS, NAMES).forEach { opened += open(File(dir, it), head) }
            } catch (e: Throwable) {
                opened.forEach { w -> runCatching { w.close() } }
                throw e
            }
            fits = opened[0]
            plans = opened[1]
            names = opened[2]
        }

        override fun fit(line: JsonObject) = fits.write("$line\n")

        override fun plan(line: JsonObject) = plans.write("$line\n")

        override fun name(line: JsonObject) = names.write("$line\n")

        fun metrics(metrics: JsonObject) = gz(metricsFile, metrics.toString() + "\n")

        /** Closes all three, each whatever the others do; throws the first failure. */
        override fun close() {
            val failures = listOf(fits, plans, names)
                .mapNotNull { w -> runCatching { w.close() }.exceptionOrNull() }
            val first = failures.firstOrNull() ?: return
            failures.drop(1).forEach(first::addSuppressed)
            throw first
        }

        private fun open(file: File, head: JsonObject): java.io.Writer =
            GZIPOutputStream(file.outputStream().buffered()).bufferedWriter(Charsets.UTF_8)
                .also { it.write("$head\n") }
    }

    /**
     * `metrics.json.gz`: every measurement [recorded] asked, with the device, the token hash,
     * the fonts' SHA-256 by file name and the code's icon ink ([iconInk]).
     */
    fun metrics(
        recorded: RecordingMetrics,
        device: String,
        fonts: Map<String, String>,
    ): JsonObject = JsonObject(
        recorded.toJson() + mapOf(
            "format" to JsonPrimitive(FORMAT),
            "device" to JsonPrimitive(device),
            "tokenHash" to JsonPrimitive(FieldTokensGen.tokenHash),
            "fonts" to JsonArray(
                fonts.toSortedMap().map { (name, sha) ->
                    buildJsonObject {
                        put("name", name)
                        put("sha256", sha)
                    }
                },
            ),
            "iconInk" to iconInk(),
        ),
    )

    /**
     * The code's icon ink, which a recording stamps as it stamps the token hash (KE-131): the top
     * and bottom of every drawing of [IconInkGen], by id in sorted order. A marked icon, which its
     * twins draw, and a choice id have no drawing there, so no entry. A whole number is written
     * without a fraction (`4`, `34`), as the recordings have always written it, so a recording
     * changes only the ink that moved.
     */
    fun iconInk(): JsonObject = JsonObject(
        iconIds().sortedBy { it.value }.mapNotNull { id ->
            IconInkGen.of(id)?.let { ink ->
                id.value to buildJsonObject {
                    put("top", number(ink.top))
                    put("bottom", number(ink.bottom))
                }
            }
        }.toMap(),
    )

    /** Every constant of IconIds. A value class constant is a static String field. */
    private fun iconIds(): List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    private fun number(value: Double): JsonPrimitive =
        if (value % 1.0 == 0.0) JsonPrimitive(value.toLong()) else JsonPrimitive(value)

    /** Reads [previous] once, so a broken previous recording stops a run before it starts. */
    fun checkPrevious(previous: ByteArray) {
        parse(previous)
    }

    /**
     * Asks [metrics] every text and glyph query of the previous recording [previous] again, so a
     * test that measures outside the table keeps its answers, now the device's.
     */
    fun askAgain(previous: ByteArray, metrics: FieldMetrics) {
        FixtureLoader.textQueries(previous.inputStream()).forEach {
            metrics.text(it.face, it.sizePx, it.text)
        }
        parse(previous)["glyphRows"]?.jsonArray?.forEach { g ->
            val glyph = g.jsonObject
            metrics.glyphRows(
                Face.valueOf(glyph.getValue("face").jsonPrimitive.content.uppercase()),
                glyph.getValue("size").jsonPrimitive.int,
                glyph.getValue("ch").jsonPrimitive.content.single(),
            )
        }
    }

    private fun parse(gz: ByteArray): JsonObject = Json.parseToJsonElement(
        java.util.zip.GZIPInputStream(gz.inputStream()).bufferedReader().readText(),
    ).jsonObject

    const val METRICS = "metrics.json.gz"
    const val FITS = "fits.jsonl.gz"
    const val PLANS = "plans.jsonl.gz"
    const val NAMES = "names.jsonl.gz"

    private fun gz(file: File, text: String) {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        file.writeBytes(bytes.toByteArray())
    }
}

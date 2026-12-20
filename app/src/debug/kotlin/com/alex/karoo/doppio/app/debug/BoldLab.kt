package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.PresetId
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.debug.fieldapp.FieldAppContext
import com.alex.karoo.doppio.app.debug.fieldapp.FieldAppState
import com.alex.karoo.doppio.app.debug.fieldapp.GuideArt
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.Ink
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * DEBUG BUILDS ONLY: the bold lab. It plans fields with Bold main value and Bold second value
 * through its own engine, the device's fonts and the real painter, under the rider's rules, and
 * writes into its folder:
 *
 * - `look-baseline-<theme>.png`, `look-header-<theme>.png` and `look-wide-<theme>.png`, light
 *   and dark: each field without bold beside it at +3/+3, in Baseline and Header, in 238x126,
 *   478x168 and 478x228, 480 px wide and at most 800 px tall, so each shows at 1:1 on the
 *   Karoo. A sheet per layout holds the half-width cell and the largest; the wide one holds
 *   478x168 in both layouts. Each field has a caption: the layout, the cell, the values, the
 *   steps.
 * - `same.tsv`: Baseline's Same for all main size, Value font, for every cell, Secondary size
 *   and cards on and off, a column for each pair of steps.
 * - `digits.tsv`: the smallest clear px between the painted inks of a main's neighbouring
 *   digits, and between a digit and a rectangle of '.' or ':', for every cell at its largest
 *   main, without bold and at +3, with the main's size and fit step. It is measured along the
 *   rows both parts ink, so a part above another, as the bar of '4' over a dot, counts once the
 *   outlines bring their rows together.
 * - `fits.tsv`: what bold changes, for every cell in Baseline (Same for all and Per field) and
 *   the three Header presets, at the steps (0, 0), (3, 0), (0, 3) and (3, 3): the fit, the
 *   header band, the main's and the second value's ink, and which of them changed against
 *   (0, 0).
 * - `DONE` with what it wrote and a summary, or `FAILED` with the error.
 *
 * The folder is emptied first. It runs on the caller's thread, which must not be the main one.
 */
object BoldLab {
    /** The lab's folder, below the field lab's. */
    const val DIR = "bold"

    fun run(context: Context, outDir: File) {
        outDir.deleteRecursively()
        outDir.mkdirs()
        val started = SystemClock.elapsedRealtime()
        val text = try {
            Lab(context, outDir).run()
        } catch (e: Exception) {
            File(outDir, "FAILED").writeText(e.stackTraceToString())
            return
        }
        val seconds = (SystemClock.elapsedRealtime() - started) / MS
        File(outDir, "DONE").writeText("$text\nin $seconds s\n")
    }

    /** A field's values: its main and second value ids, and the texts drawn for them. */
    private class Values(
        val main: ValueId,
        val second: ValueId?,
        val mainText: String,
        val secondText: String?,
    ) {
        val label: String get() = listOfNotNull(mainText, secondText).joinToString("/")
    }

    private class Lab(context: Context, private val dir: File) {
        private val fonts = FontBook(context)
        private val engine = FieldEngine(
            tokens = FieldTokensGen,
            cells = CellTableGen,
            iconInk = IconInkGen,
            iconChoices = IconChoicesGen,
            headerIcons = HeaderIconsGen,
            baselineIcons = BaselineIconsGen,
            metrics = AndroidFieldMetrics(fonts, FieldIconPaths),
            callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
        )
        private val painter = FieldPainter(fonts, FieldIconPaths)
        private val guides = GuideArt(fonts)
        private val sheets = BoldSheets(context, fonts)
        private val assemble = FieldAppContext(LANG).assemble(FieldAppState())
        private val written = mutableListOf<String>()

        fun run(): String {
            Theme.entries.flatMap(::look).forEach { written += sheets.save(it, dir) }
            val same = same()
            val digits = digits()
            val fits = fits()
            return (listOf("Wrote: ${written.joinToString(", ")}") + same + digits + fits)
                .joinToString("\n")
        }

        // The fields.

        private fun content(v: Values): FieldContent.Values {
            val config = FieldConfig(main = v.main, second = v.second)
            val sample = FieldAssembler.sample(Slot(1), config, assemble)
            check(sample is FieldContent.Values) { "no sample of ${v.main.value}" }
            val icon = (sample.second as? Second.Text)?.icon
            return sample.copy(
                main = MainText.Text(v.mainText, live = true),
                second = v.secondText?.let { Second.Text(it, icon, live = true) },
            )
        }

        private fun style(
            preset: PresetId,
            bold: Steps,
            size: SecondarySize = SecondarySize.DEFAULT,
            mainSize: MainSize = MainSize.PER_FIELD,
        ): FieldStyle {
            val settings = Presets.apply(
                StyleSettings(secondarySize = size, mainSize = mainSize),
                preset,
            )
            return FieldAssembler.style(settings, APP).copy(
                mainBold = bold.main,
                secondBold = bold.second,
            )
        }

        private fun spec(key: String, v: Values, style: FieldStyle, cardsOff: Boolean = false) =
            FieldSpec(engine.cell(key), content(v), style, FieldEnv(cardsOff = cardsOff))

        private fun plan(key: String, v: Values, style: FieldStyle): FieldPlan =
            engine.plan(spec(key, v, style))

        private fun palette(theme: Theme): FieldPalette = FieldPalette.of(
            FieldAssembler.palette(StyleSettings(), theme),
            ColourTableGen,
            FieldTokensGen,
        )

        private fun tile(
            layout: String,
            key: String,
            v: Values,
            style: FieldStyle,
            theme: Theme,
        ): BoldTile {
            val bold = Steps(style.mainBold, style.secondBold)
            val caption = "$layout · $key · ${v.label} · $bold"
            return BoldTile(caption, plan(key, v, style), palette(theme))
        }

        // The sheets.

        /**
         * The look sheets in [theme]: Baseline's and Header's 238x126 with Off beside +3/+3 and
         * their 478x228 with Off above +3/+3, a sheet each, then both layouts' 478x168 on one.
         * The half-width cell shows [SPEED]'s '.', the wide one [BATTERY]'s compact slash, the
         * largest [TIME]'s ':'.
         */
        private fun look(theme: Theme): List<BoldSheet> {
            val name = theme.name.lowercase()
            fun sheet(part: String, what: String) =
                BoldSheet("look-$part-$name", "Bold · $what · Off and +3/+3 · $name", theme)
            fun pair(layout: LookPreset, key: String, v: Values): List<BoldTile> =
                listOf(OFF, MAX).map { tile(layout.label, key, v, style(layout.preset, it), theme) }
            val own = LookPreset.entries.map { layout ->
                sheet(layout.label.lowercase(), "${layout.label}, Default size").apply {
                    val (off, bold) = pair(layout, SMALL, SPEED)
                    row(off, bold)
                    pair(layout, LARGE, TIME).forEach { row(it) }
                }
            }
            val wide = sheet("wide", "$WIDE, Default size").apply {
                for (layout in LookPreset.entries) pair(layout, WIDE, BATTERY).forEach { row(it) }
            }
            return own + wide
        }

        /** Whether [plan] draws the compact slash. */
        private fun hasSlash(plan: FieldPlan): Boolean = plan.ops.any { it is DrawOp.Poly }

        // The tables.

        /** Baseline's Same for all main size, a column per pair of steps; a summary. */
        private fun same(): List<String> {
            val rows = mutableListOf(
                listOf("cell", "secondarySize", "cards") + PAIRS.map { "${it.main}/${it.second}" },
            )
            var drops = 0
            var worst = 0
            for (cell in CellTableGen.all) {
                for (size in SecondarySize.entries) {
                    for (cardsOff in listOf(false, true)) {
                        val env = FieldEnv(cardsOff = cardsOff)
                        val sizes = PAIRS.map { bold ->
                            engine.sameMainSize(
                                engine.cell(cell.key),
                                style(PresetIds.BASELINE, bold, size, MainSize.SAME),
                                env,
                            )
                        }
                        val off = sizes[PAIRS.indexOf(OFF)]
                        drops += sizes.count { it < off }
                        worst = max(worst, off - sizes.min())
                        val cards = if (cardsOff) "off" else "on"
                        rows += listOf(cell.key, size.step.toString(), cards) +
                            sizes.map { it.toString() }
                    }
                }
            }
            written += tsv("same.tsv", rows)
            return listOf(
                "same.tsv: ${rows.size - 1} rows; the Same size drops below Off's in $drops of " +
                    "${(rows.size - 1) * (PAIRS.size - 1)} bold pairs, by at most $worst px",
            )
        }

        /** The clear px between a main's painted digits and marks, alone in each cell. */
        private fun digits(): List<String> {
            val variants = listOf("off" to OFF, "+3" to MAX)
            val rows = mutableListOf(
                listOf(
                    "cell", "value", "variant", "mainPx", "step", "strokePx", "digitsAny",
                    "digitsHalf", "digitsAt", "marksAny", "marksHalf", "marksAt",
                ),
            )
            val worst = HashMap<String, Int>()
            for (cell in CellTableGen.all) {
                for (v in SINGLES) {
                    for ((name, bold) in variants) {
                        val plan = plan(cell.key, v, style(PresetIds.BASELINE, bold))
                        val c = clears(plan)
                        rows += listOf(
                            cell.key, v.mainText, name, plan.fit.main.toString(),
                            plan.fit.step.toString(),
                            "%.2f".format(Locale.ROOT, c.stroke),
                            px(c.digits.any), px(c.digits.half), c.digits.at,
                            px(c.marks.any), px(c.marks.half), c.marks.at,
                        )
                        val least = min(c.digits.any, c.marks.any)
                        worst[name] = min(worst[name] ?: NONE, least)
                    }
                }
            }
            written += tsv("digits.tsv", rows)
            return listOf(
                "digits.tsv: ${rows.size - 1} rows; the smallest clear px, any ink: " +
                    variants.joinToString(", ") { "${it.first} ${px(worst[it.first] ?: NONE)}" },
            )
        }

        /** The fits and inks of every cell and style at four pairs of steps. */
        private fun fits(): List<String> {
            val styles = listOf(
                Triple("baseline-per", PresetIds.BASELINE, MainSize.PER_FIELD),
                Triple("baseline-same", PresetIds.BASELINE, MainSize.SAME),
                Triple("header-right", PresetIds.HEADER_RIGHT, MainSize.PER_FIELD),
                Triple("header-second-colour", PresetIds.HEADER_SECOND_COLOUR, MainSize.PER_FIELD),
                Triple("header-above", PresetIds.HEADER_ABOVE, MainSize.PER_FIELD),
            )
            val head = listOf("cell", "style", "values", "mainBold", "secondBold")
            val rows = mutableListOf(head + FIT_COLUMNS + "changed")
            val changed = HashMap<String, Int>()
            for (cell in CellTableGen.all) {
                for ((name, preset, mainSize) in styles) {
                    for (v in listOf(SPEED, TIME, BATTERY)) {
                        var base: List<String>? = null
                        for (bold in FIT_PAIRS) {
                            val style = style(preset, bold, mainSize = mainSize)
                            val got = fitRow(spec(cell.key, v, style))
                            val diff = base?.let { b ->
                                FIT_COLUMNS.indices.filter { b[it] != got[it] }
                                    .joinToString(",") { FIT_COLUMNS[it] }.ifEmpty { "-" }
                            } ?: "base"
                            if (base == null) base = got
                            if (diff != "base" && diff != "-") {
                                changed[name] = (changed[name] ?: 0) + 1
                            }
                            rows += listOf(
                                cell.key, name, v.label, bold.main.toString(),
                                bold.second.toString(),
                            ) + got + diff
                        }
                    }
                }
            }
            written += tsv("fits.tsv", rows)
            return listOf(
                "fits.tsv: ${rows.size - 1} rows; changed against (0, 0): " +
                    styles.joinToString(", ") { "${it.first} ${changed[it.first] ?: 0}" },
            )
        }

        /** The columns [FIT_COLUMNS] of a spec's plan; a plan that throws falls back. */
        private fun fitRow(spec: FieldSpec): List<String> {
            val (plan, how) = try {
                engine.plan(spec) to "plan"
            } catch (e: Exception) {
                engine.safePlan(spec) to "safe: ${e.javaClass.simpleName}"
            }
            val f = plan.fit
            val second = inkOf(plan, ColourRole.Secondary)
            val main = inkOf(plan, ColourRole.Text)
            return listOf(
                how, f.main.toString(), f.second.toString(), f.secondText ?: "-",
                f.step.toString(), f.stepDown.toString(), f.name, n(f.nameSize),
                f.sameSize?.toString() ?: "-", f.cellExact.toString(), n(f.secondBaseline),
                n(f.labelTop), n(f.iconY), plan.headerBandPx.toString(), hasSlash(plan).toString(),
            ) + edges(second) + edges(main)
        }

        private fun edges(ink: Ink?): List<String> =
            if (ink == null) List(EDGES) { "-" } else listOf(n(ink.l), n(ink.t), n(ink.r), n(ink.b))

        /**
         * The ink of [plan]'s ops of [role]: a glyph's as the device's font draws it, outline
         * included; a rectangle's and the slash's as drawn. `null` for none.
         */
        private fun inkOf(plan: FieldPlan, role: ColourRole): Ink? {
            val glyphs = plan.ops.filterIsInstance<DrawOp.Glyph>().filter { it.role == role }
                .mapNotNull { guides.glyph(it) }
            val boxes = plan.ops.filterIsInstance<DrawOp.Box>().filter { it.role == role }
                .map { Ink(it.l, it.t, it.r, it.b) }
            val slashes = plan.ops.filterIsInstance<DrawOp.Poly>().filter { it.role == role }
                .map { op ->
                    val xs = op.pts.filterIndexed { i, _ -> i % 2 == 0 }
                    val ys = op.pts.filterIndexed { i, _ -> i % 2 == 1 }
                    Ink(xs.min(), ys.min(), xs.max(), ys.max())
                }
            return (glyphs + boxes + slashes).reduceOrNull(Ink::union)
        }

        // Clear ink between a main's parts, by painted pixels.

        /** The smallest clear px across, at any ink and at half ink, and between which parts. */
        private class Clear(val any: Int, val half: Int, val at: String)

        private class Clears(val stroke: Double, val digits: Clear, val marks: Clear)

        /** One part of a main painted alone: its ink's first and last column on every row. */
        private class Part(val label: String, val digit: Boolean, h: Int) {
            val anyL = IntArray(h) { -1 }
            val anyR = IntArray(h) { -1 }
            val halfL = IntArray(h) { -1 }
            val halfR = IntArray(h) { -1 }
            var centre = 0.0
        }

        /**
         * Paints each glyph and rectangle of [plan]'s main alone and measures, row by row, the
         * clear px between each part and every part to its right. Below 0, the inks overlap.
         */
        private fun clears(plan: FieldPlan): Clears {
            val ops = plan.ops.filter {
                (it is DrawOp.Glyph && it.role == ColourRole.Text) ||
                    (it is DrawOp.Box && it.role == ColourRole.Text)
            }
            val stroke = ops.filterIsInstance<DrawOp.Glyph>().maxOfOrNull { it.stroke } ?: 0.0
            val bitmap = createBitmap(plan.w, plan.h)
            val px = IntArray(plan.w * plan.h)
            val parts = ops.map { op ->
                bitmap.eraseColor(Color.TRANSPARENT)
                painter.drawOps(Canvas(bitmap), listOf(op)) { Color.BLACK }
                bitmap.getPixels(px, 0, plan.w, 0, 0, plan.w, plan.h)
                val label = if (op is DrawOp.Glyph) op.ch.toString() else "▮"
                val part = Part(label, op is DrawOp.Glyph && op.ch.isDigit(), plan.h)
                var sum = 0.0
                var count = 0
                for (y in 0 until plan.h) {
                    for (x in 0 until plan.w) {
                        val a = Color.alpha(px[y * plan.w + x])
                        if (a == 0) continue
                        if (part.anyL[y] < 0) part.anyL[y] = x
                        part.anyR[y] = x
                        sum += x
                        count++
                        if (a < HALF_ALPHA) continue
                        if (part.halfL[y] < 0) part.halfL[y] = x
                        part.halfR[y] = x
                    }
                }
                part.centre = if (count > 0) sum / count else Double.NaN
                part
            }.filter { !it.centre.isNaN() }.sortedBy { it.centre }
            var digits = Clear(NONE, NONE, "-")
            var marks = Clear(NONE, NONE, "-")
            for (i in parts.indices) {
                for (j in i + 1 until parts.size) {
                    val a = parts[i]
                    val b = parts[j]
                    if (!a.digit && !b.digit) continue
                    val any = across(a.anyR, b.anyL)
                    val half = across(a.halfR, b.halfL)
                    if (any == NONE && half == NONE) continue
                    val at = "${a.label}|${b.label}"
                    if (a.digit && b.digit) {
                        digits = least(digits, any, half, at)
                    } else {
                        marks = least(marks, any, half, at)
                    }
                }
            }
            return Clears(stroke, digits, marks)
        }

        /** The least of [rightEdge]'s part to [leftEdge]'s across the rows both ink. */
        private fun across(rightEdge: IntArray, leftEdge: IntArray): Int {
            var least = NONE
            for (y in rightEdge.indices) {
                if (rightEdge[y] < 0 || leftEdge[y] < 0) continue
                least = min(least, leftEdge[y] - rightEdge[y] - 1)
            }
            return least
        }

        private fun least(c: Clear, any: Int, half: Int, at: String): Clear =
            Clear(min(any, c.any), min(half, c.half), if (any < c.any) at else c.at)

        /** A clear in px, or "-" where no two parts share a row. */
        private fun px(clear: Int): String = if (clear == NONE) "-" else clear.toString()

        // Files.

        private fun tsv(name: String, rows: List<List<String>>): String {
            File(dir, name).bufferedWriter().use { out ->
                rows.forEach { out.write(it.joinToString("\t")); out.newLine() }
            }
            return name
        }

        private fun n(d: Double?): String =
            if (d == null) "-" else "%.2f".format(Locale.ROOT, d)
    }

    /** A pair of steps: Bold main value, Bold second value. */
    private data class Steps(val main: Int, val second: Int) {
        override fun toString() =
            if (main == 0 && second == 0) "Off" else "+$main/+$second".replace("+0", "0")
    }

    /** The layouts of the look sheets, by the preset that gives each. */
    private enum class LookPreset(val label: String, val preset: PresetId) {
        BASELINE("Baseline", PresetIds.BASELINE),
        HEADER("Header", PresetIds.HEADER_RIGHT),
    }

    private val OFF = Steps(0, 0)
    private val MAX = Steps(3, 3)
    private val PAIRS = (0..3).flatMap { m -> (0..3).map { s -> Steps(m, s) } }
    private val FIT_PAIRS = listOf(OFF, Steps(3, 0), Steps(0, 3), MAX)

    private val SPEED = Values(ValueIds.SPEED, ValueIds.AVERAGE_SPEED, "27.8", "26.4")
    private val TIME = Values(ValueIds.ELAPSED_TIME, ValueIds.ELAPSED_TIME_LAP, "48:00", "6:20")
    private val BATTERY = Values(ValueIds.BATTERY_PERCENT, ValueIds.DOPPIO_DRAIN, "64%", "-9%/h")

    /** The mains of `digits.tsv`, alone in their cell. */
    private val SINGLES = listOf(
        Values(ValueIds.ELAPSED_TIME, null, "88:88", null),
        Values(ValueIds.ELAPSED_TIME, null, "1:23", null),
        Values(ValueIds.SPEED, null, "27.8", null),
        Values(ValueIds.DISTANCE, null, "128.4", null),
    )

    private val FIT_COLUMNS = listOf(
        "plan", "main", "second", "secondText", "step", "stepDown", "name", "nameSize",
        "sameSize", "cellExact", "secondBaseline", "labelTop", "iconY", "headerBand", "slash",
        "secondL", "secondT", "secondR", "secondB", "mainL", "mainT", "mainR", "mainB",
    )

    /** The half-width cell of the previews, the largest cell, and a wide one between. */
    private const val SMALL = "238x126"
    private const val LARGE = "478x228"
    private const val WIDE = "478x168"

    private val APP = AppSettings(language = null)
    private const val LANG = "en"
    private const val EDGES = 4
    private const val HALF_ALPHA = 128
    private const val NONE = Int.MAX_VALUE

    private const val MS = 1000.0
}

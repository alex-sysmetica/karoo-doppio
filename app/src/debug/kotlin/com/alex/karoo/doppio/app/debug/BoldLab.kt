package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.BoldLook
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.HeaderPlace
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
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
import com.alex.karoo.doppio.app.debug.fieldapp.ProbeRules
import com.alex.karoo.doppio.app.debug.fieldapp.SecondIconProbe
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.Ink
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * DEBUG BUILDS ONLY: the bold lab. It plans fields with Bold main value and Bold second value
 * through its own engine, the device's fonts and the real painter, and writes into its folder:
 *
 * - `d2-light.png` to `d9.png`: the sheets that set each way bold may be laid out
 *   ([BoldLook]) beside the others, 480 px wide and at most 800 px tall, so each shows at 1:1
 *   on the Karoo. Each field has a caption: the way's letter, the cell, the values, the steps.
 * - `same.tsv`: Baseline's Same for all main size, Value font, for every cell, Secondary size,
 *   cards on and off and pair of steps, with Baseline's gap kept by advance boxes and by ink.
 * - `digits.tsv`: the smallest clear px between the painted inks of a main's neighbouring
 *   digits, and between a digit and a rectangle of '.' or ':', for every cell at its largest
 *   main, without bold, at +3 and at +3 under a cap, with the main's size and fit step. It is
 *   measured along the rows both parts ink, so a part above another, as the bar of '4' over a
 *   dot, counts once the outlines bring their rows together.
 * - `fits.tsv`: what bold changes, for every cell in Baseline (Same for all and Per field) and
 *   the three Header presets, at the steps (0, 0), (3, 0), (0, 3) and (3, 3) under the rider's
 *   look: the fit, the header band, the main's and the second value's ink, and which of them
 *   changed against (0, 0).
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
            metrics = AndroidFieldMetrics(fonts, IconPathsGen),
            callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
        )
        private val painter = FieldPainter(fonts, IconPathsGen)
        private val guides = GuideArt(fonts)
        private val sheets = BoldSheets(context, fonts)
        private val assemble = FieldAppContext(LANG).assemble(FieldAppState())
        private val written = mutableListOf<String>()

        fun run(): String {
            val pictures = listOf(d2(Theme.LIGHT), d2(Theme.DARK), d3()) + d4() + d8() + d9()
            pictures.forEach { written += sheets.save(it, dir) }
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
            look: BoldLook,
            bold: Steps,
            size: SecondarySize = SecondarySize.DEFAULT,
            mainSize: MainSize = MainSize.PER_FIELD,
        ): FieldStyle {
            val settings = Presets.apply(
                StyleSettings(secondarySize = size, mainSize = mainSize),
                preset,
            )
            return FieldAssembler.style(settings, APP).copy(
                secondaryRules = ProbeRules.of(SecondIconProbe.FIXED, look),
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
            letter: String,
            key: String,
            v: Values,
            style: FieldStyle,
            theme: Theme,
            extra: String = "",
        ): BoldTile {
            val bold = Steps(style.mainBold, style.secondBold)
            val caption = "$letter · $key · ${v.label} · $bold$extra"
            return BoldTile(caption, plan(key, v, style), palette(theme))
        }

        // The sheets.

        /**
         * Sheet d2: the rectangles of '.' and ':' and the compact slash thin (a) or heavier (b).
         */
        private fun d2(theme: Theme): BoldSheet {
            val name = theme.name.lowercase()
            val sheet = BoldSheet(
                "d2-$name",
                "D2 marks · Baseline Per field, cards on, Default size · $SMALL · +3/+3 · " +
                    name,
                theme,
            )
            val thin = BoldLook.DEFAULT.copy(heavyMarks = false)
            val heavy = BoldLook.DEFAULT.copy(heavyMarks = true)
            val keys = listOf(SMALL, SMALL, SMALL) + listOfNotNull(slashed(heavy))
            for ((key, v) in keys.zip(listOf(SPEED, TIME, BATTERY, BATTERY))) {
                sheet.row(
                    tile("(a) thin", key, v, style(PresetIds.BASELINE, thin, MAX), theme),
                    tile("(b) heavier", key, v, style(PresetIds.BASELINE, heavy, MAX), theme),
                )
            }
            return sheet
        }

        /**
         * The first half-width cell where Baseline draws [BATTERY]'s second value with the
         * compact slash at +3/+3 under [look], if [SMALL] does not: on some fonts it does not.
         */
        private fun slashed(look: BoldLook): String? {
            val style = style(PresetIds.BASELINE, look, MAX)
            if (hasSlash(plan(SMALL, BATTERY, style))) return null
            val half = CellTableGen.all.filter { it.w < HALF_WIDTH }.map { it.key }
            return half.firstOrNull { hasSlash(plan(it, BATTERY, style)) }
        }

        /** Whether [plan] draws the compact slash. */
        private fun hasSlash(plan: FieldPlan): Boolean = plan.ops.any { it is DrawOp.Poly }

        /** Sheet d3: Baseline's gap kept by advance boxes (a) or by the outlined ink (b). */
        private fun d3(): BoldSheet {
            val sheet = BoldSheet(
                "d3",
                "D3 gap · Baseline Per field · light · +3/+3 · " +
                    "(a) keep places, (b) keep clear ink",
                Theme.LIGHT,
            )
            val places = style(PresetIds.BASELINE, BoldLook.DEFAULT.copy(gapKeepsInk = false), MAX)
            val clear = style(PresetIds.BASELINE, BoldLook.DEFAULT.copy(gapKeepsInk = true), MAX)
            for (v in listOf(TIME, SPEED)) {
                sheet.row(
                    tile("(a)", SMALL, v, places, Theme.LIGHT),
                    tile("(b)", SMALL, v, clear, Theme.LIGHT),
                )
            }
            sheet.row(tile("(a) keep places", LARGE, TIME, places, Theme.LIGHT))
            sheet.row(tile("(b) keep clear ink", LARGE, TIME, clear, Theme.LIGHT))
            return sheet
        }

        /**
         * Sheets d4: the outline a share of the size (a) or at most [CAP_PX] (b), in the
         * largest cell, each with the smallest clear px between its main's digits and marks.
         */
        private fun d4(): List<BoldSheet> = Theme.entries.map { theme ->
            val name = theme.name.lowercase()
            val sheet = BoldSheet(
                "d4-$name",
                "D4 cap · Baseline Per field · ${EIGHTS.label} · +3/+3 · $name",
                theme,
            )
            val share = style(PresetIds.BASELINE, BoldLook.DEFAULT.copy(capPx = null), MAX)
            val capped = style(PresetIds.BASELINE, BoldLook.DEFAULT.copy(capPx = CAP_PX), MAX)
            for ((letter, style) in listOf("(a) share" to share, "(b) cap $CAP_PX px" to capped)) {
                val plan = plan(LARGE, EIGHTS, style)
                val clear = clears(plan)
                val note = " · ${"%.1f".format(Locale.ROOT, clear.stroke)} px" +
                    " · clear digits ${px(clear.digits.any)}, marks ${px(clear.marks.any)} px"
                sheet.row(tile(letter, LARGE, EIGHTS, style, theme, note))
            }
            sheet
        }

        /**
         * Sheets d8: Header's places under bold, (a) as the previews, (b) balanced on the
         * outlined ink, (c) the main's outlined ink on its edge; Off beside (c).
         */
        private fun d8(): List<BoldSheet> {
            val title = "D8 Header place · Below, Shorten, Right, Default size, Value font · " +
                "light"
            val looks = listOf(
                "(a) preview" to HeaderPlace.PREVIEW,
                "(b) balance" to HeaderPlace.BALANCE,
                "(c) ink edge" to HeaderPlace.INK_EDGE,
            ).map { (letter, place) ->
                letter to style(
                    PresetIds.HEADER_RIGHT,
                    BoldLook.DEFAULT.copy(headerPlace = place),
                    MAX,
                )
            }
            val off = style(PresetIds.HEADER_RIGHT, BoldLook.DEFAULT, OFF)
            val small = BoldSheet("d8", title, Theme.LIGHT)
            val tiles = looks.map { (letter, style) ->
                tile(letter, SMALL, SPEED, style, Theme.LIGHT)
            }
            small.row(tiles[0], tiles[1])
            small.row(tiles[2], tile("Off", SMALL, SPEED, off, Theme.LIGHT))
            val wide = BoldSheet("d8-wide", title, Theme.LIGHT)
            for ((letter, style) in looks) {
                wide.row(tile(letter, HEADER_WIDE, SPEED, style, Theme.LIGHT))
            }
            return listOf(small, wide)
        }

        /**
         * Sheet d9: Baseline's main at its advance box (a), or moved left by half its
         * outline so the outlined ink ends where the plain ink ends (b). A box shows the main's
         * outlined ink; a line, where its ink ends without bold.
         */
        private fun d9(): BoldSheet {
            val sheet = BoldSheet(
                "d9",
                "Main edge · Baseline Per field · light · +3/+3 · " +
                    "box: main ink, line: its Off edge",
                Theme.LIGHT,
            )
            val advance = BoldLook.DEFAULT.copy(baselineMainAtInk = false)
            val atInk = BoldLook.DEFAULT.copy(baselineMainAtInk = true)
            fun guided(letter: String, key: String, look: BoldLook): BoldTile {
                val style = style(PresetIds.BASELINE, look, MAX)
                val plain = tile(letter, key, SPEED, style, Theme.LIGHT)
                val bold = inkOf(plain.plan, ColourRole.Text)
                val unbold = plan(key, SPEED, style(PresetIds.BASELINE, look, OFF))
                val off = inkOf(unbold, ColourRole.Text)
                val marks = listOfNotNull(
                    bold?.let { BoldMark(it, BOX) },
                    if (bold != null && off != null) {
                        BoldMark(Ink(off.r, bold.t - REACH, off.r, bold.b + REACH), EDGE)
                    } else {
                        null
                    },
                )
                return BoldTile(plain.caption, plain.plan, plain.palette, marks)
            }
            sheet.row(guided("(a) advance", SMALL, advance), guided("(b) ink", SMALL, atInk))
            sheet.row(guided("(a) advance", LARGE, advance))
            sheet.row(guided("(b) ink", LARGE, atInk))
            return sheet
        }

        // The tables.

        /** Baseline's Same for all main size, by advance boxes and by ink; a summary. */
        private fun same(): List<String> {
            val looks = listOf(false, true).map { BoldLook.DEFAULT.copy(gapKeepsInk = it) }
            val rows = mutableListOf(
                listOf(
                    "cell", "secondarySize", "cards", "mainBold", "secondBold", "off",
                    "keepPlaces", "keepClearInk", "dropPlaces", "dropClearInk",
                ),
            )
            val drops = IntArray(looks.size)
            val worst = IntArray(looks.size)
            for (cell in CellTableGen.all) {
                for (size in SecondarySize.entries) {
                    for (cardsOff in listOf(false, true)) {
                        val env = FieldEnv(cardsOff = cardsOff)
                        fun same(look: BoldLook, bold: Steps): Int = engine.sameMainSize(
                            engine.cell(cell.key),
                            style(PresetIds.BASELINE, look, bold, size, MainSize.SAME),
                            env,
                        )
                        val off = same(looks[0], OFF)
                        check(same(looks[1], OFF) == off) { "${cell.key}: Off differs by look" }
                        for (bold in PAIRS) {
                            val sizes = looks.map { same(it, bold) }
                            sizes.forEachIndexed { i, s ->
                                if (s < off) drops[i]++
                                worst[i] = max(worst[i], off - s)
                            }
                            rows += listOf(
                                cell.key, size.step.toString(), if (cardsOff) "off" else "on",
                                bold.main.toString(), bold.second.toString(), off.toString(),
                            ) + sizes.map { it.toString() } + sizes.map { (off - it).toString() }
                        }
                    }
                }
            }
            written += tsv("same.tsv", rows)
            return listOf(
                "same.tsv: ${rows.size - 1} rows; the Same size drops in ${drops[0]} " +
                    "(at most ${worst[0]} px) keeping places, in ${drops[1]} " +
                    "(at most ${worst[1]} px) keeping clear ink",
            )
        }

        /** The clear px between a main's painted digits and marks, alone in each cell. */
        private fun digits(): List<String> {
            val variants = listOf(
                Triple("off", BoldLook.DEFAULT, OFF),
                Triple("share", BoldLook.DEFAULT.copy(capPx = null), MAX),
                Triple("cap$CAP_PX", BoldLook.DEFAULT.copy(capPx = CAP_PX), MAX),
            )
            val rows = mutableListOf(
                listOf(
                    "cell", "value", "variant", "mainPx", "step", "strokePx", "digitsAny",
                    "digitsHalf", "digitsAt", "marksAny", "marksHalf", "marksAt",
                ),
            )
            val worst = HashMap<String, Int>()
            for (cell in CellTableGen.all) {
                for (v in SINGLES) {
                    for ((name, look, bold) in variants) {
                        val plan = plan(cell.key, v, style(PresetIds.BASELINE, look, bold))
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
                            val style = style(preset, BoldLook.DEFAULT, bold, mainSize = mainSize)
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
        override fun toString() = "+$main/+$second".replace("+0", "0")
    }

    private val OFF = Steps(0, 0)
    private val MAX = Steps(3, 3)
    private val PAIRS = (0..3).flatMap { m -> (0..3).map { s -> Steps(m, s) } }
    private val FIT_PAIRS = listOf(OFF, Steps(3, 0), Steps(0, 3), MAX)

    private val SPEED = Values(ValueIds.SPEED, ValueIds.AVERAGE_SPEED, "27.8", "26.4")
    private val TIME = Values(ValueIds.ELAPSED_TIME, ValueIds.ELAPSED_TIME_LAP, "48:00", "6:20")
    private val BATTERY = Values(ValueIds.BATTERY_PERCENT, ValueIds.DOPPIO_DRAIN, "64%", "-9%/h")
    private val EIGHTS = Values(ValueIds.ELAPSED_TIME, ValueIds.ELAPSED_TIME_LAP, "88:88", "1:23")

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

    /** The half-width cell of the previews, the largest cell, and a wide Header cell. */
    private const val SMALL = "238x126"
    private const val LARGE = "478x228"
    private const val HEADER_WIDE = "478x168"

    /** A cell narrower than this is a half-width one. */
    private const val HALF_WIDTH = 300

    /** The cap tried in D4: +3 at the 129 px main of 478x168. */
    private const val CAP_PX = 3.9

    private val APP = AppSettings(language = null)
    private const val LANG = "en"
    private const val EDGES = 4
    private const val HALF_ALPHA = 128
    private const val NONE = Int.MAX_VALUE

    /** The outlined ink's box, and where the ink ends without bold. */
    private const val BOX = 0xFFE0007A.toInt()
    private const val EDGE = 0xFF0070FF.toInt()

    /** How far the line of the plain ink's edge reaches past the box, up and down. */
    private const val REACH = 8.0

    private const val MS = 1000.0
}

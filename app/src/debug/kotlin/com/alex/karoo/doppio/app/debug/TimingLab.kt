package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Bold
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
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.paint.FieldBitmaps
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil

/**
 * DEBUG BUILDS ONLY: the timing lab (KE-116). It measures what Bold main value and Bold second
 * value cost the ride host: the plan on the plan lane (`FieldEngine.plan`, the ride engine's
 * build: the device's fonts through [AndroidFieldMetrics], the rider's rules) and the paint on
 * the host's lane (`FieldBitmaps.render` with the real [FieldPainter] into the bitmap of the
 * frame before, as `RideFieldHost` does). Not timed: the assembly, the palette, the spoken
 * text, `CellViews.of` and the binder call, none of which bold changes.
 *
 * For every cell, layout and blend, Off (0, 0) and +3/+3 (3, 3) run side by side:
 *
 * - cold plan: the first plan of the case in a fresh engine, each variant in its own (fresh
 *   `EngineCache`, icon ink and metrics caches). The cell is made first and not counted.
 * - per tick: [warmup] ticks, then [ticks] timed ones of plan, render and both, the two variants
 *   interleaved and their order swapped each tick.
 *
 * The whole set runs twice. It writes into its folder `timing.tsv` and `DONE` with a summary, or
 * `FAILED` with the error. The folder is emptied first. It runs on the caller's thread, which
 * must not be the main one. While one run is going, a second start writes nothing and returns.
 *
 * `DONE` opens with the verdict on the pass limit: for each cell, layout and blend, the mean of
 * the two runs' p95 of plan and paint at +3/+3 stays within [LIMIT_RATIO] × the same at Off, and
 * every p95 at +3/+3 stays under [LIMIT_MS] ms. One run's p95 alone spreads too far to judge on
 * (0.91 to 1.12 × on 2026-12-10), hence the mean.
 */
object TimingLab {
    /** The lab's folder, below the field lab's. */
    const val DIR = "timing"

    const val TICKS = 200
    const val WARMUP = 20

    /** The pass limit: the mean +3/+3 p95 over the mean Off p95 of one case, at most. */
    const val LIMIT_RATIO = 1.1

    /** The pass limit: every +3/+3 p95, under this many ms. */
    const val LIMIT_MS = 5.0

    /** A run is going: a second start, from the Debug page or `am start`, must not empty it. */
    private val running = AtomicBoolean(false)

    /** A run is going, in this process. */
    val isRunning: Boolean get() = running.get()

    /** Runs the lab; `false` if one was already running, which this start leaves alone. */
    fun run(context: Context, outDir: File, ticks: Int = TICKS, warmup: Int = WARMUP): Boolean {
        if (!running.compareAndSet(false, true)) return false
        try {
            outDir.deleteRecursively()
            outDir.mkdirs()
            val started = SystemClock.elapsedRealtime()
            val text = try {
                Lab(context, outDir, ticks.coerceAtLeast(1), warmup.coerceAtLeast(0)).run()
            } catch (e: Throwable) {
                File(outDir, "FAILED").writeText(e.stackTraceToString())
                return true
            }
            val seconds = "%.1f".format(
                Locale.ROOT,
                (SystemClock.elapsedRealtime() - started) / MS,
            )
            File(outDir, "DONE").writeText("$text\nWhole lab in $seconds s\n")
            return true
        } finally {
            running.set(false)
        }
    }

    /** One cell of the lab, by its key, and where the Karoo gives it. */
    private class CellCase(val key: String, val why: String)

    /** A layout, by the preset that gives it. */
    private enum class Look(val label: String, val preset: PresetId) {
        BASELINE("baseline", PresetIds.BASELINE),
        HEADER("header", PresetIds.HEADER_RIGHT),
    }

    /** A house blend; [ticks] set: its main takes the next of them each frame. */
    private class Blend(
        val label: String,
        val main: ValueId,
        val second: ValueId,
        val ticks: List<String>? = null,
    )

    /** One row of `timing.tsv`. Times in ms. */
    private class Row(
        val cell: String,
        val look: String,
        val blend: String,
        val bold: String,
        val coldCell: Double,
        val coldPlan: Double,
        val planMed: Double,
        val planP95: Double,
        val renderMed: Double,
        val renderP95: Double,
        val totalMed: Double,
        val totalP95: Double,
        val run: Int,
    ) {
        fun columns(): List<String> = listOf(
            cell, look, blend, bold, ms(coldPlan), ms(planMed), ms(planP95), ms(renderMed),
            ms(renderP95), ms(totalMed), ms(totalP95), run.toString(),
        )
    }

    private class Lab(
        context: Context,
        private val dir: File,
        private val ticks: Int,
        private val warmup: Int,
    ) {
        /** Shared by every engine and painter, as the app graph shares its one. */
        private val fonts = FontBook(context)
        private val assemble = FieldAppContext(LANG).assemble(FieldAppState())
        private val palette = FieldPalette.of(
            FieldAssembler.palette(StyleSettings(), Theme.LIGHT),
            ColourTableGen,
            FieldTokensGen,
        )
        private val cells = cells()
        private var safePlans = 0

        /** A fresh ride engine: its own cache, icon ink and metrics, the debug ride's check. */
        private fun engine() = FieldEngine(
            tokens = FieldTokensGen,
            cells = CellTableGen,
            iconInk = IconInkGen,
            iconChoices = IconChoicesGen,
            headerIcons = HeaderIconsGen,
            baselineIcons = BaselineIconsGen,
            metrics = AndroidFieldMetrics(fonts, FieldIconPaths),
            callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
        )

        /** As `FieldSession.plan`: the plan, else the safe plan of the same spec. */
        private fun ridePlan(engine: FieldEngine, spec: FieldSpec): FieldPlan = try {
            engine.plan(spec)
        } catch (e: Exception) {
            safePlans++
            engine.safePlan(spec)
        }

        private fun style(look: Look, bold: Bold): FieldStyle = FieldAssembler.style(
            Presets.apply(StyleSettings(mainBold = bold, secondBold = bold), look.preset),
            APP,
        )

        /** The blend's sample, or one per tick text with the sample's second value. */
        private fun contents(blend: Blend): List<FieldContent.Values> {
            val config = FieldConfig(main = blend.main, second = blend.second)
            val sample = FieldAssembler.sample(Slot(1), config, assemble)
            check(sample is FieldContent.Values) { "no sample of ${blend.label}" }
            val texts = blend.ticks ?: return listOf(sample)
            return texts.map { sample.copy(main = MainText.Text(it, live = true)) }
        }

        fun run(): String {
            val first = warmUp()
            val rows = mutableListOf<Row>()
            val runTimes = mutableListOf<Double>()
            for (run in 1..RUNS) {
                val started = SystemClock.elapsedRealtime()
                var index = 0
                for (cell in cells) {
                    for (look in Look.entries) {
                        for (blend in BLENDS) {
                            rows += measure(cell, look, blend, run, flip = index % 2 == 1)
                            index++
                        }
                    }
                    Log.i(TAG, "run $run: ${cell.key} done")
                }
                runTimes += (SystemClock.elapsedRealtime() - started) / MS
            }
            writeTsv(rows)
            return summary(rows, first, runTimes)
        }

        // Measuring.

        /**
         * What the warm-up saw first: the lab's first plans, in fresh engines. They are the
         * process's first only when the lab started in a new process (`am start -S`); from
         * Settings › Developer › Debug the app has already planned its previews.
         */
        private class First(val offMs: Double, val maxMs: Double, val warmUpS: Double)

        /**
         * Plans and paints every case's first content once in two throwaway engines, so the code
         * is loaded and Skia has seen the glyphs, before anything is timed. The first plan of
         * each variant, the lab's first, is timed on its own.
         */
        private fun warmUp(): First {
            val started = SystemClock.elapsedRealtime()
            val firstCell = cells.first().key
            val firstContent = contents(BLENDS.first()).first()
            val firstMs = BOLDS.map { bold ->
                val engine = engine()
                val cell = engine.cell(firstCell)
                val spec = FieldSpec(cell, firstContent, style(Look.BASELINE, bold), ENV)
                val t0 = System.nanoTime()
                ridePlan(engine, spec)
                (System.nanoTime() - t0) / NS_PER_MS
            }
            val painter = FieldPainter(fonts, FieldIconPaths)
            var bitmap: Bitmap? = null
            for (bold in BOLDS) {
                val engine = engine()
                for (cell in cells) {
                    val c = engine.cell(cell.key)
                    for (look in Look.entries) {
                        val style = style(look, bold)
                        for (blend in BLENDS) {
                            val content = contents(blend).first()
                            val plan = ridePlan(engine, FieldSpec(c, content, style, ENV))
                            bitmap = FieldBitmaps.render(
                                plan, palette, painter, into = bitmap, ground = true,
                            )
                        }
                    }
                }
            }
            val seconds = (SystemClock.elapsedRealtime() - started) / MS
            Log.i(TAG, "warm-up done in $seconds s")
            return First(firstMs[0], firstMs[1], seconds)
        }

        /** One variant of a case: its engine, specs, painter and bitmap, and its times. */
        private inner class Variant(val bold: Bold, val style: FieldStyle) {
            lateinit var engine: FieldEngine
            lateinit var specs: List<FieldSpec>
            val painter = FieldPainter(fonts, FieldIconPaths)
            var bitmap: Bitmap? = null
            var coldCellNs = 0L
            var coldPlanNs = 0L
            val plan = LongArray(ticks)
            val render = LongArray(ticks)
            val total = LongArray(ticks)
        }

        private fun measure(cell: CellCase, look: Look, blend: Blend, run: Int, flip: Boolean):
            List<Row> {
            val contents = contents(blend)
            val variants = BOLDS.map { Variant(it, style(look, it)) }
            // Cold: each variant's first plan in an engine of its own.
            for (v in if (flip) variants.reversed() else variants) {
                val engine = engine()
                val t0 = System.nanoTime()
                val c: Cell = engine.cell(cell.key)
                val t1 = System.nanoTime()
                val plan = ridePlan(engine, FieldSpec(c, contents.first(), v.style, ENV))
                val t2 = System.nanoTime()
                check(plan.ops.isNotEmpty()) { "an empty plan: ${cell.key} ${look.label}" }
                v.engine = engine
                v.coldCellNs = t1 - t0
                v.coldPlanNs = t2 - t1
                v.specs = contents.map { FieldSpec(c, it, v.style, ENV) }
            }
            // Ticks: the variants interleaved, their order swapped each tick.
            for (i in 0 until warmup + ticks) {
                val pair = if ((i % 2 == 1) != flip) variants.reversed() else variants
                for (v in pair) {
                    val spec = v.specs[i % v.specs.size]
                    val t0 = System.nanoTime()
                    val plan = ridePlan(v.engine, spec)
                    val t1 = System.nanoTime()
                    v.bitmap = FieldBitmaps.render(
                        plan, palette, v.painter, into = v.bitmap, ground = true,
                    )
                    val t2 = System.nanoTime()
                    val k = i - warmup
                    if (k >= 0) {
                        v.plan[k] = t1 - t0
                        v.render[k] = t2 - t1
                        v.total[k] = t2 - t0
                    }
                }
            }
            return variants.map { v ->
                Row(
                    cell = cell.key,
                    look = look.label,
                    blend = blend.label,
                    bold = boldLabel(v.bold),
                    coldCell = v.coldCellNs / NS_PER_MS,
                    coldPlan = v.coldPlanNs / NS_PER_MS,
                    planMed = median(v.plan),
                    planP95 = p95(v.plan),
                    renderMed = median(v.render),
                    renderP95 = p95(v.render),
                    totalMed = median(v.total),
                    totalP95 = p95(v.total),
                    run = run,
                )
            }
        }

        // The cells.

        /**
         * The cells a 2x4 page gives its fields, with Key Button Icons off and on; the largest
         * cell of the table; 238x126 and 478x168 for reference. Each key once.
         */
        private fun cells(): List<CellCase> {
            val page = FieldTokensGen.page
            fun twoByFour(on: Boolean): String {
                val layout = requireNotNull((if (on) page.layouts.on else page.layouts.off)[PAGE])
                return "${(layout.columns ?: page.columns)[0][1]}x${layout.h}"
            }
            val largest = CellTableGen.all.maxBy { it.w * it.h }.key
            val wanted = listOf(
                twoByFour(on = false) to "$TWO_BY_FOUR, Key Button Icons off",
                twoByFour(on = true) to "$TWO_BY_FOUR, Key Button Icons on",
                largest to "the largest cell",
                REF_SMALL to "reference",
                REF_WIDE to "reference",
            )
            return wanted.distinctBy { it.first }.map { (key, why) ->
                requireNotNull(CellTableGen.byKey(key)) { "no cell $key" }
                CellCase(key, "$why; ${pagesOf(key)}")
            }
        }

        /**
         * The page layouts that give [key], half width or full, with Key Button Icons. Pages of
         * one column ("1" to "4") have full-width cells only, "2x…" pages half-width ones only;
         * "mixed" and the map pages have both.
         */
        private fun pagesOf(key: String): String {
            val page = FieldTokensGen.page
            val found = listOf("off" to page.layouts.off, "on" to page.layouts.on)
                .flatMap { (icons, layouts) ->
                    layouts.flatMap { (name, l) ->
                        val half = "${(l.columns ?: page.columns)[0][1]}x${l.h}"
                        val full = "${(l.full ?: page.fullWidth)[1]}x${l.h}"
                        val halves = !name.all { it.isDigit() }
                        val fulls = !name.startsWith("2x")
                        listOfNotNull(
                            if (halves && half == key) "$name half" else null,
                            if (fulls && full == key) "$name full" else null,
                        ).map { "$it (icons $icons)" }
                    }
                }
            return if (found.isEmpty()) "no page layout" else "pages: " + found.joinToString(", ")
        }

        // Output.

        private fun writeTsv(rows: List<Row>) {
            File(dir, "timing.tsv").bufferedWriter().use { out ->
                out.write(TSV_HEAD.joinToString("\t"))
                out.newLine()
                rows.forEach { out.write(it.columns().joinToString("\t")); out.newLine() }
            }
        }

        private fun summary(rows: List<Row>, first: First, runTimes: List<Double>): String {
            val off = boldLabel(Bold.OFF)
            val max = boldLabel(Bold.PLUS_3)
            val verdict = Verdict.of(rows, safePlans)
            val out = mutableListOf<String>()
            out += "Timing lab: Bold Off (0,0) against +3/+3 (3,3), what the ride host pays."
            out += "Pass limit: ${if (verdict.pass) "PASS" else "FAIL"} (details at the end)."
            out += "Wrote: timing.tsv (${rows.size} rows)."
            out += ""
            out += "Cells:"
            cells.forEach { out += "  ${it.key}: ${it.why}" }
            out += "Layouts: default Baseline preset (baseline), default Header preset " +
                "(header_right); the rest of the style at its defaults, light palette."
            out += "Blends (house blend samples, FieldAssembler.sample):"
            for (b in BLENDS) {
                val c = contents(b)
                val second = (c.first().second as? Second.Text)?.text ?: "-"
                val main = if (b.ticks == null) {
                    (c.first().main as? MainText.Text)?.text ?: "-"
                } else {
                    "${b.ticks.first()}..${b.ticks.last()} (${b.ticks.size} texts, next each tick)"
                }
                out += "  ${b.label}: ${b.main.value} / ${b.second.value}: $main / $second"
            }
            out += "Ticks: $warmup warm-up, then $ticks timed per variant; Off and +3/+3 " +
                "interleaved, order swapped each tick and each case; whole set run $RUNS times."
            out += "The fixed blends plan the same texts each tick (a fit-cache hit plus the " +
                "glyph placing; the ride would only repaint them); speed-tick changes its main " +
                "each tick, one text shape, as a ride's ticks do."
            out += "Timed: FieldEngine.plan (plan lane) and FieldBitmaps.render into the reused " +
                "bitmap (host lane). Not timed: assembly, palette, spoken text, " +
                "CellViews.of, updateView."
            out += "Cold plan: first plan of the case in a fresh FieldEngine with a fresh " +
                "AndroidFieldMetrics (EngineCache, icon ink, text/row/glyph caches all new); the " +
                "cell is made first, not counted (median ${ms(rows.map { it.coldCell }.median())}" +
                " ms). Stays warm: the shared FontBook typefaces, Skia's process-wide glyph and " +
                "path caches, ART's loaded and JIT-compiled code (a warm-up pass ran first)."
            out += "The lab's first plans (${cells.first().key} baseline " +
                "${BLENDS.first().label}, before the warm-up, fresh engines; the process's first " +
                "only after `am start -S`, not from Settings › Developer › Debug): Off " +
                "${ms(first.offMs)} ms, then +3/+3 ${ms(first.maxMs)} ms. Warm-up pass " +
                "${"%.1f".format(Locale.ROOT, first.warmUpS)} s."
            out += "Runs: " + runTimes.mapIndexed { i, s ->
                "run ${i + 1} ${"%.1f".format(Locale.ROOT, s)} s"
            }.joinToString(", ") + ". Safe plans taken: $safePlans."
            out += "Debug build: debuggable ART, so Kotlin (the plan) runs slower than a release " +
                "build would; the paint is Skia's native code either way."
            out += ""
            out += "+3/+3 over Off, per cell and layout (mean over the ${BLENDS.size} blends and " +
                "$RUNS runs; ms are means of the per-case medians or p95s):"
            val head = listOf(
                "cell", "layout", "cold x", "plan x", "render x", "total x", "p95 x",
                "Off tot", "+3 tot", "Off p95", "+3 p95",
            )
            val table = mutableListOf(head)
            for (cell in cells) {
                for (look in Look.entries) {
                    val r = rows.filter { it.cell == cell.key && it.look == look.label }
                    val a = r.filter { it.bold == off }
                    val b = r.filter { it.bold == max }
                    fun ratio(f: (Row) -> Double) = x(b.map(f).average() / a.map(f).average())
                    table += listOf(
                        cell.key, look.label, ratio { it.coldPlan }, ratio { it.planMed },
                        ratio { it.renderMed }, ratio { it.totalMed }, ratio { it.totalP95 },
                        ms(a.map { it.totalMed }.average()), ms(b.map { it.totalMed }.average()),
                        ms(a.map { it.totalP95 }.average()), ms(b.map { it.totalP95 }.average()),
                    )
                }
            }
            out += aligned(table)
            out += ""
            out += "+3/+3 over Off, total median per blend (all cells and layouts): " +
                BLENDS.joinToString(", ") { b ->
                    val r = rows.filter { it.blend == b.label }
                    "${b.label} " + x(
                        r.filter { it.bold == max }.map { it.totalMed }.average() /
                            r.filter { it.bold == off }.map { it.totalMed }.average(),
                    )
                }
            out += "+3/+3 over Off, total median per run: " + (1..RUNS).joinToString(", ") { n ->
                val r = rows.filter { it.run == n }
                "run $n " + x(
                    r.filter { it.bold == max }.map { it.totalMed }.average() /
                        r.filter { it.bold == off }.map { it.totalMed }.average(),
                )
            }
            val slowest = rows.filter { it.bold == max }.maxBy { it.totalP95 }
            val twin = rows.first {
                it.bold == off && it.cell == slowest.cell && it.look == slowest.look &&
                    it.blend == slowest.blend && it.run == slowest.run
            }
            out += "Slowest +3/+3 total p95: ${ms(slowest.totalP95)} ms at ${slowest.cell} " +
                "${slowest.look} ${slowest.blend} run ${slowest.run} (plan p95 " +
                "${ms(slowest.planP95)}, render p95 ${ms(slowest.renderP95)}); Off there " +
                "${ms(twin.totalP95)} ms."
            val slowestCold = rows.filter { it.bold == max }.maxBy { it.coldPlan }
            out += "Slowest +3/+3 cold plan: ${ms(slowestCold.coldPlan)} ms at " +
                "${slowestCold.cell} ${slowestCold.look} ${slowestCold.blend} run " +
                "${slowestCold.run}; slowest Off cold plan " +
                "${ms(rows.filter { it.bold == off }.maxOf { it.coldPlan })} ms."
            for (cell in cells.filter { it.why.startsWith(TWO_BY_FOUR) }) {
                for (look in Look.entries) {
                    val r = rows.filter { it.cell == cell.key && it.look == look.label }
                    val a = r.filter { it.bold == off }.map { it.totalMed }.average()
                    val b = r.filter { it.bold == max }.map { it.totalMed }.average()
                    out += "A 2x4 page of $FIELDS ${cell.key} ${look.label} fields, one frame " +
                        "each (mean total median x $FIELDS): Off ${ms(a * FIELDS)} ms, +3/+3 " +
                        "${ms(b * FIELDS)} ms, against the SDK's 900 ms gate per field."
                }
            }
            out += ""
            out += verdict.lines()
            return out.joinToString("\n")
        }
    }

    /**
     * The pass limit on [rows]: per cell, layout and blend, [ratios] holds the mean of the runs'
     * +3/+3 total p95 over the mean of their Off total p95; [slow] the +3/+3 rows whose total
     * p95 is [LIMIT_MS] ms or more. A ratio that is not a number (a case without one of its two
     * variants) counts as over. [safePlans]: plans that fell back to the safe plan; any fails the
     * run, as it timed a cheaper plan than the one asked for.
     */
    private class Verdict(
        val ratios: List<Pair<String, Double>>,
        val slow: List<Row>,
        val slowest: Row,
        val safePlans: Int,
    ) {
        val over = ratios.filter { !it.second.isFinite() || it.second > LIMIT_RATIO }
        val pass = over.isEmpty() && slow.isEmpty() && safePlans == 0

        fun lines(): List<String> {
            val worst = ratios.maxBy { it.second }
            val out = mutableListOf<String>()
            out += "Pass limit: ${if (pass) "PASS" else "FAIL"}. Per cell, layout and blend, the " +
                "mean of the $RUNS runs' total p95 at +3/+3 over the same at Off, at most " +
                "${x3(LIMIT_RATIO)} x: worst ${x3(worst.second)} x (${worst.first}); every +3/+3 " +
                "total p95 under ${ms(LIMIT_MS)} ms: slowest ${ms(slowest.totalP95)} ms " +
                "(${slowest.cell} ${slowest.look} ${slowest.blend} run ${slowest.run})."
            over.forEach { (case, ratio) -> out += "  Over the ratio: $case ${x3(ratio)} x" }
            slow.forEach {
                out += "  Over ${ms(LIMIT_MS)} ms: ${it.cell} ${it.look} ${it.blend} run " +
                    "${it.run} ${ms(it.totalP95)} ms"
            }
            if (safePlans > 0) {
                out += "  Safe plans taken: $safePlans, so some ticks timed the safe plan."
            }
            return out
        }

        companion object {
            fun of(rows: List<Row>, safePlans: Int): Verdict {
                val off = boldLabel(Bold.OFF)
                val max = boldLabel(Bold.PLUS_3)
                val ratios = rows.groupBy { "${it.cell} ${it.look} ${it.blend}" }
                    .map { (case, r) ->
                        val a = r.filter { it.bold == off }.map { it.totalP95 }.average()
                        val b = r.filter { it.bold == max }.map { it.totalP95 }.average()
                        case to b / a
                    }
                val bold = rows.filter { it.bold == max }
                return Verdict(
                    ratios = ratios,
                    slow = bold.filter { it.totalP95 >= LIMIT_MS },
                    slowest = bold.maxBy { it.totalP95 },
                    safePlans = safePlans,
                )
            }
        }
    }

    // Numbers.

    /** The median of [ns], in ms. */
    private fun median(ns: LongArray): Double {
        val s = ns.sorted()
        val n = s.size
        val mid = if (n % 2 == 1) s[n / 2].toDouble() else (s[n / 2 - 1] + s[n / 2]) / 2.0
        return mid / NS_PER_MS
    }

    /** The 95th percentile of [ns] by nearest rank, in ms. */
    private fun p95(ns: LongArray): Double {
        val s = ns.sorted()
        val rank = ceil(P95 * s.size).toInt().coerceIn(1, s.size)
        return s[rank - 1] / NS_PER_MS
    }

    private fun List<Double>.median(): Double {
        val s = sorted()
        val n = s.size
        if (n == 0) return Double.NaN
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2.0
    }

    private fun ms(v: Double): String = "%.3f".format(Locale.ROOT, v)

    private fun x(v: Double): String = "%.2f".format(Locale.ROOT, v)

    /** A ratio to three places: the verdict's, so a case just over the limit reads over it. */
    private fun x3(v: Double): String = "%.3f".format(Locale.ROOT, v)

    /** [rows] as text columns, each as wide as its widest cell. */
    private fun aligned(rows: List<List<String>>): List<String> {
        val widths = rows.first().indices.map { i -> rows.maxOf { it[i].length } }
        return rows.map { r ->
            r.mapIndexed { i, s -> if (i < 2) s.padEnd(widths[i]) else s.padStart(widths[i]) }
                .joinToString("  ")
        }
    }

    private fun boldLabel(bold: Bold): String =
        if (bold == Bold.OFF) "Off" else "+${bold.step}/+${bold.step}"

    private val BOLDS = listOf(Bold.OFF, Bold.PLUS_3)

    /** Speed from 27.1 to 29.0 km/h by 0.1: one shape, so a tick costs the placing only. */
    private val SPEED_TICKS = (271..290).map { "%.1f".format(Locale.ROOT, it / 10.0) }

    private val BLENDS = listOf(
        Blend("lap", ValueIds.ELAPSED_TIME_LAP, ValueIds.ELAPSED_TIME),
        Blend("speed", ValueIds.SPEED, ValueIds.AVERAGE_SPEED),
        Blend("battery", ValueIds.BATTERY_PERCENT, ValueIds.DOPPIO_DRAIN),
        Blend("speed-tick", ValueIds.SPEED, ValueIds.AVERAGE_SPEED, SPEED_TICKS),
    )

    private val TSV_HEAD = listOf(
        "cell", "layout", "blend", "bold", "coldPlanMs", "planMedMs", "planP95Ms",
        "renderMedMs", "renderP95Ms", "totalMedMs", "totalP95Ms", "run",
    )

    private val ENV = FieldEnv(cardsOff = false)
    private val APP = AppSettings(language = null)
    private const val LANG = "en"
    private const val PAGE = "2x4"
    private const val TWO_BY_FOUR = "a 2x4 page's cell"
    private const val FIELDS = 8
    private const val REF_SMALL = "238x126"
    private const val REF_WIDE = "478x168"
    private const val RUNS = 2
    private const val P95 = 0.95
    private const val TAG = "TimingLab"
    private const val NS_PER_MS = 1_000_000.0
    private const val MS = 1000.0
}

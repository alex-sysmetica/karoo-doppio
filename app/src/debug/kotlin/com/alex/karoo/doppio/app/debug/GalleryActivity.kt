package com.alex.karoo.doppio.app.debug

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Looper
import android.view.View
import com.alex.karoo.doppio.app.core.field.ChipCase
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.FixtureCase
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.PlanJson
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.debug.fieldapp.FieldApp
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.LabFixtures
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldView
import com.alex.karoo.doppio.kit.GalleryHarness
import com.alex.karoo.doppio.kit.GalleryShot
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * The field gallery, debug only, started with `am start`, never a broadcast.
 *
 * - No extra, or `--es mode matrix`: the fixture matrix through the real engine, the Android
 *   metrics and the painter, as a PNG per case in both themes and the plan as JSON, in
 *   `files/gallery/`. It finishes when done.
 * - `--es mode app`: the field app, where fields are picked and seen as the code draws them.
 *
 * Each mode builds its own fonts, engine, painter and lane; nothing comes from the app graph.
 */
class GalleryActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var app: FieldApp? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (val mode = intent.getStringExtra(EXTRA_MODE)) {
            // A recreated activity does not start a second run: the first one cannot be stopped.
            null, MODE_MATRIX -> if (savedInstanceState == null) matrix() else finish()
            MODE_APP -> app = FieldApp(this, scope, intent.extras, savedInstanceState == null)
            else -> {
                Timber.w("GalleryActivity: no mode $mode; modes: $MODE_MATRIX, $MODE_APP")
                finish()
            }
        }
    }

    override fun onDestroy() {
        app?.close()
        scope.cancel()
        super.onDestroy()
    }

    // Part 1: the matrix.

    private fun matrix() {
        setContentView(View(this))
        val fonts = FontBook(this)
        // The cup is a view: drawn here on the main thread, before the lane starts.
        val cup = emptyCup(fonts)
        val lane = Dispatchers.Default.limitedParallelism(1)
        scope.launch(lane) {
            try {
                Matrix(fonts, cup).run(this@GalleryActivity, File(filesDir, GALLERY))
            } finally {
                launch(Dispatchers.Main) { finish() }
            }
        }
    }

    private fun emptyCup(fonts: FontBook): Bitmap {
        val words = StringTables.strings(LangIds.EN)[StringIds.EMPTY_CUP]
        val view = FieldView(this, fonts, IconPathsGen)
        view.showEmptyCup(words, CardLook.CARD, 1f)
        val w = PreviewCell.W
        val h = PreviewCell.H
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    /**
     * The matrix: every line of `plans.jsonl.gz` once, by its id (the cases the design drew, so
     * each PNG has the design's picture beside it), and one empty-cup case. Left out: the lines
     * with an extra beside the pair, those of Header under Main size Same for all, which the
     * engine plans at Per field, and those of Header the design drew with the second value on the
     * left, which the engine sets on the right (KE-114), so they would not match their picture.
     * Every plan runs on the caller's lane, which is the only one.
     */
    private class Matrix(private val fonts: FontBook, private val cup: Bitmap) {
        private val engine = FieldEngine(
            tokens = FieldTokensGen,
            cells = CellTableGen,
            iconInk = IconInkGen,
            iconChoices = IconChoicesGen,
            metrics = AndroidFieldMetrics(fonts, IconPathsGen),
            callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
        )
        private val painter = FieldPainter(fonts, IconPathsGen)

        /** A case: a field of a cell, or a lone zone chip. */
        private class Case(val case: FixtureCase, val chip: ChipCase?)

        fun run(activity: Activity, out: File) {
            val cases = LinkedHashMap<String, Case>()
            LabFixtures.open(PLANS).use { gz ->
                FixtureLoader.plans(gz)
                    .filter { it.case.palette.theme == Theme.LIGHT && it.case.env.extra == null }
                    .filterNot { sameInHeader(it.case.style) || leftInHeader(it.case) }
                    .forEach { cases.putIfAbsent(it.case.id, Case(it.case, it.chip)) }
            }
            val names = cases.keys.toList() + EMPTY_CUP
            GalleryHarness.run(activity, out, names) { name, night ->
                if (name == EMPTY_CUP) {
                    GalleryShot(cup, json = null)
                } else {
                    shot(cases.getValue(name), night)
                }
            }
        }

        /**
         * Header drawn with a second value on the left, Secondary side Left or Long names Wrap:
         * the engine sets it on the right since KE-114.
         */
        private fun leftInHeader(case: FixtureCase): Boolean =
            case.style.layout == Layout.HEADER &&
                (case.content as? FieldContent.Values)?.second != null &&
                (case.recordedSide == "left" || case.style.longNames == LongNames.WRAP)

        /** Header has no Same for all: the engine plans such a line at Per field. */
        private fun sameInHeader(style: FieldStyle): Boolean =
            style.layout == Layout.HEADER && style.mainSize == MainSize.SAME

        private fun shot(case: Case, night: Boolean): GalleryShot {
            val spec = case.case
            val palette = FieldPalette.of(
                spec.palette.copy(theme = if (night) Theme.DARK else Theme.LIGHT),
                ColourTableGen,
                FieldTokensGen,
            )
            val chip = case.chip
            val plan = if (chip != null) {
                engine.zoneChip(chip.zone, chip.sizePx, chip.meter)
            } else {
                val cell = engine.cell(spec.cellKey)
                engine.plan(FieldSpec(cell, spec.content, spec.style, spec.env))
            }
            val bitmap = Bitmap.createBitmap(plan.w, plan.h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            when (val cell = palette.fill(ColourRole.Cell)) {
                is Fill.Solid -> canvas.drawColor(cell.argb)
            }
            painter.draw(canvas, plan, palette)
            return GalleryShot(bitmap, PlanJson.encode(plan))
        }
    }

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_MATRIX = "matrix"
        const val MODE_APP = "app"

        /** The output folder of the matrix. */
        const val GALLERY = "gallery"

        /** The one case that is no plan: the app's empty cup at the preview cell. */
        const val EMPTY_CUP = "empty-cup"

        private const val PLANS = "plans.jsonl.gz"
    }
}

package com.alex.karoo.doppio.app.debug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.PlacedCard
import com.alex.karoo.doppio.app.core.field.PlanCase
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringsDe
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJa
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPl
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUk
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.BaselineIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.field.LabFixtures
import com.alex.karoo.doppio.app.field.paint.FieldBitmaps
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import com.alex.karoo.doppio.app.field.paint.IconMark
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldView
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * DEBUG BUILDS ONLY: the painter lab. It paints the recorded display lists of `plans.jsonl.gz`
 * with the real painter, without an engine, and writes into its output folder:
 *
 * - `<case id>__<light|dark>.png`: each line in both themes, at the plan's size, on the theme's
 *   `Cell` colour, then the plan. Named as the reference PNGs they are compared with.
 * - `marks/`: the icon checks, the glyph strokes and the placed cards no recorded plan holds (see
 *   [marks], [strokes] and [cards]), as PNGs for the eye. They are no plan case, so they sit below
 *   the folder the comparison reads.
 * - `DONE` with what it painted and checked, or `FAILED` with the error.
 *
 * Every plan is also rendered through [FieldBitmaps] into a bitmap reused per size, and that
 * transparent picture laid on the `Cell` colour must match the PNG's paint (see [Bitmaps]).
 *
 * The files of an earlier run go first; other files of the folder stay.
 */
object PlanPaintLab {
    /** The recorded display lists. */
    const val PLANS = "plans.jsonl.gz"

    /** The folder of the icon checks, below the output folder. */
    const val MARKS = "marks"

    fun run(context: Context, outDir: File) {
        outDir.mkdirs()
        clear(outDir)
        val started = SystemClock.elapsedRealtime()
        val text = try {
            paint(context, outDir)
        } catch (e: Exception) {
            File(outDir, "FAILED").writeText(e.stackTraceToString())
            return
        }
        val seconds = (SystemClock.elapsedRealtime() - started) / MS
        File(outDir, "DONE").writeText("$text\nin $seconds s")
    }

    /** The folder of the view checks, below the output folder. */
    const val VIEWS = "views"

    private fun clear(outDir: File) {
        outDir.listFiles { f -> f.name.endsWith(".png") || f.name in setOf("DONE", "FAILED") }
            ?.forEach { it.delete() }
        File(outDir, MARKS).deleteRecursively()
        File(outDir, VIEWS).deleteRecursively()
    }

    private fun paint(context: Context, outDir: File): String {
        val fonts = FontBook(context)
        val painter = FieldPainter(fonts, FieldIconPaths)
        val bitmaps = Bitmaps(painter)
        val pngs = HashMap<Size, Bitmap>()
        val previews = HashMap<Theme, PreviewFrame>()
        var count = 0
        var unset = 0
        LabFixtures.open(PLANS).use { gz ->
            FixtureLoader.plans(gz).forEach { case ->
                val palette = FieldPalette.of(case.case.palette, ColourTableGen, FieldTokensGen)
                val plan = FieldPlan(case.w, case.h, case.ops, NO_FIT, case.headerBandPx)
                val cell = cellOf(palette)
                val png = pngs.getOrPut(Size(plan.w, plan.h)) { createBitmap(plan.w, plan.h) }
                png.eraseColor(cell)
                painter.draw(Canvas(png), plan, palette)
                bitmaps.check(case, plan, palette, cell, png)
                File(outDir, nameOf(case)).outputStream().buffered().use {
                    check(png.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)) { "no PNG" }
                }
                count++
                if (case.case.content is FieldContent.Unset) unset++
                if (plan.w == PreviewCell.W && plan.h == PreviewCell.H && case.chip == null) {
                    previews.getOrPut(case.case.palette.theme) { PreviewFrame(plan, palette) }
                }
            }
        }
        check(count > 0) { "$PLANS holds no plan" }
        val marks = marks(File(outDir, MARKS))
        val strokes = strokes(File(outDir, MARKS), painter)
        val cards = cards(File(outDir, MARKS), painter)
        val views = ViewChecks(context, fonts, File(outDir, VIEWS)).run(previews)
        return listOf(
            "$count PNGs, each line of $PLANS in both themes ($unset of them unset tiles)",
            bitmaps.summary(),
            marks,
            strokes,
            cards,
            views,
        ).joinToString("\n")
    }

    private fun nameOf(case: PlanCase): String =
        "${case.case.id}__${case.case.palette.theme.name.lowercase()}.png"

    private fun cellOf(palette: FieldPalette): Int =
        when (val fill = palette.fill(ColourRole.Cell)) {
            is Fill.Solid -> fill.argb
        }

    /**
     * [FieldView] drawn into software bitmaps at its own size, as a host that composes cells
     * draws it, each saved as a PNG for the eye and checked by its pixels:
     *
     * - a preview cell on [CardLook.CARD] in both themes: corners outside the card stay
     *   transparent, the 1 px border is the token's grey on whole pixels, the fill is the
     *   palette's `Cell` colour; on [CardLook.BARE] the border's pixels stay clear;
     * - scaled by one half: nothing drawn past the top-left half; turned: saved for the eye;
     * - the empty cup in every app language, card and bare: a dashed edge, a white fill on the
     *   card only, the words centred across the cup.
     */
    private class ViewChecks(
        private val context: Context,
        private val fonts: FontBook,
        private val dir: File,
    ) {
        private val found = mutableListOf<String>()

        fun run(previews: Map<Theme, PreviewFrame>): String {
            dir.mkdirs()
            for (theme in Theme.entries) {
                val frame = checkNotNull(previews[theme]) { "no preview cell in $theme" }
                card(frame, theme)
            }
            scaled(previews.getValue(Theme.LIGHT))
            turned(previews.getValue(Theme.LIGHT))
            for (strings in listOf(StringsEn, StringsDe, StringsPl, StringsUk, StringsJa)) {
                cup(strings[StringIds.EMPTY_CUP], strings.lang.value)
            }
            return "Views: " + found.joinToString("; ")
        }

        private fun card(frame: PreviewFrame, theme: Theme) {
            val w = frame.plan.w
            val h = frame.plan.h
            val name = theme.name.lowercase()
            val card = snap(w, h) { show(frame, CardLook.CARD, 1f) }
            check(Color.alpha(card.getPixel(0, 0)) == 0) { "$name card: a corner is drawn" }
            for ((x, y) in listOf(w / 2 to 0, 0 to h / 2, w - 1 to h / 2, w / 2 to h - 1)) {
                check(near(card.getPixel(x, y), BORDER)) { "$name card: no border at $x, $y" }
            }
            check(near(card.getPixel(w / 2, 1), cellOf(frame.palette))) { "$name card: no fill" }
            save(card, "card__$name.png")
            val bare = snap(w, h) { show(frame, CardLook.BARE, 1f) }
            check(Color.alpha(bare.getPixel(w / 2, 0)) == 0) { "$name bare: a border is drawn" }
            save(bare, "bare__$name.png")
            found += "$name card: border, corners and Cell fill; bare: no border"
        }

        private fun scaled(frame: PreviewFrame) {
            val w = frame.plan.w
            val h = frame.plan.h
            val half = snap(w, h) { show(frame, CardLook.CARD, HALF) }
            val past = (0 until h).sumOf { y ->
                (0 until w).count { x ->
                    (x > w / 2 + 1 || y > h / 2 + 1) && Color.alpha(half.getPixel(x, y)) > 0
                }
            }
            check(past == 0) { "scaled by one half: $past px past the top-left half" }
            save(half, "card-half.png")
            found += "scaled by one half from the top-left corner"
        }

        private fun turned(frame: PreviewFrame) {
            val turned = snap(frame.plan.w, frame.plan.h) {
                show(frame, CardLook.CARD, 1f, TURN_DEG)
            }
            save(turned, "card-turned.png")
            found += "turned by $TURN_DEG° (for the eye)"
        }

        private fun cup(words: String, lang: String) {
            val w = PreviewCell.W
            val h = PreviewCell.H
            val card = snap(w, h) { showEmptyCup(words, CardLook.CARD, Theme.LIGHT, 1f) }
            val edge = (0 until w).map { card.getPixel(it, 0) }
            // A dash is an opaque grey; between two dashes the row is the fill's light half pixel.
            val dash = edge.any { Color.alpha(it) == OPAQUE && Color.red(it) < GAP_ABOVE }
            check(dash && edge.any { Color.red(it) > GAP_ABOVE }) {
                "$lang cup: the top edge is not dashed"
            }
            check(near(card.getPixel(INSIDE, h / 2), Color.WHITE)) { "$lang cup: no white fill" }
            val ink = (INSIDE until h - INSIDE).flatMap { y ->
                (INSIDE until w - INSIDE).filter { x ->
                    Color.red(card.getPixel(x, y)) < WORDS_BELOW
                }
            }
            check(ink.isNotEmpty()) { "$lang cup: no words" }
            val off = (ink.min() + ink.max()) / 2.0 - w / 2.0
            check(abs(off) <= CENTRE_PX) { "$lang cup: the words are $off px off the centre" }
            save(card, "cup__$lang.png")
            val bare = snap(w, h) { showEmptyCup(words, CardLook.BARE, Theme.LIGHT, 1f) }
            check(Color.alpha(bare.getPixel(INSIDE, h / 2)) == 0) { "$lang bare cup: filled" }
            save(bare, "cup-bare__$lang.png")
            found += "$lang cup: dashed, filled on the card only, words ${"%.1f".format(off)} px " +
                "off the centre"
        }

        /** A new [FieldView] of [w] × [h] px, given what to show, drawn into a bitmap. */
        private fun snap(w: Int, h: Int, give: FieldView.() -> Unit): Bitmap {
            val view = FieldView(context, fonts, FieldIconPaths)
            view.give()
            view.measure(exactly(w), exactly(h))
            view.layout(0, 0, w, h)
            return createBitmap(w, h).also { view.draw(Canvas(it)) }
        }

        private fun save(bitmap: Bitmap, name: String) {
            val shown = createBitmap(bitmap.width, bitmap.height)
            shown.eraseColor(GROUND)
            Canvas(shown).drawBitmap(bitmap, 0f, 0f, null)
            File(dir, name).outputStream().buffered().use {
                shown.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
        }

        private companion object {
            val BORDER = FieldTokensGen.colors.light.border.toColorInt()
            const val HALF = 0.5f
            const val TURN_DEG = 6f

            /** A column and row inside the cup's edge. */
            const val INSIDE = 3

            /** A gap between two dashes is lighter than this in red; a dash is darker. */
            const val GAP_ABOVE = 0xD0

            /** The words are darker than this in red; the dashes and the fill are not. */
            const val WORDS_BELOW = 0x9A

            /** How far the words' ink may sit from the cup's centre across: glyph sides. */
            const val CENTRE_PX = 3.0

            /** A ground that shows what the view left transparent. */
            val GROUND = "#D8E8F8".toColorInt()

            fun exactly(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)

            /** [a] within a few levels of [b] in every channel. */
            fun near(a: Int, b: Int): Boolean = CHANNELS.all { shift ->
                abs((a ushr shift and BYTE) - (b ushr shift and BYTE)) <= NEAR
            }

            const val NEAR = 8
        }
    }

    /**
     * The check of [FieldBitmaps.render]. A new bitmap comes back transparent, `ARGB_8888`,
     * without a density; a bitmap of the plan's size passed back in comes back the same, cleared
     * and painted. Laid on the `Cell` colour, every render must match the PNG's paint within
     * [TOLERANCE] per channel: ink left over from the plan before would not.
     */
    private class Bitmaps(private val painter: FieldPainter) {
        private val last = HashMap<Size, Bitmap>()
        private val laid = HashMap<Size, Bitmap>()
        private var renders = 0
        private var reused = 0
        private var worst = 0

        fun check(case: PlanCase, plan: FieldPlan, palette: FieldPalette, cell: Int, png: Bitmap) {
            val size = Size(plan.w, plan.h)
            val before = last[size]
            val ink = FieldBitmaps.render(plan, palette, painter, before, ground = true)
            renders++
            if (before == null) {
                check(ink.config == Bitmap.Config.ARGB_8888) { "${case.case.id}: ${ink.config}" }
                check(ink.density == Bitmap.DENSITY_NONE) { "${case.case.id}: ${ink.density}" }
                check(ink.hasAlpha()) { "${case.case.id}: a render without alpha" }
                last[size] = ink
            } else {
                check(ink === before) { "${case.case.id}: a new bitmap for a reusable one" }
                reused++
            }
            val on = laid.getOrPut(size) { createBitmap(plan.w, plan.h) }
            on.eraseColor(cell)
            Canvas(on).drawBitmap(ink, 0f, 0f, null)
            val delta = delta(on, png)
            worst = max(worst, delta)
            check(delta <= TOLERANCE) {
                "${nameOf(case)}: the render laid on Cell is $delta off the PNG's paint"
            }
        }

        fun summary(): String =
            "FieldBitmaps: $renders renders, $reused into a reused bitmap, " +
                "the worst channel $worst off the PNG's paint (at most $TOLERANCE)"
    }

    /**
     * The icon checks no recorded plan holds, each a PNG in [dir]: `dp_glyph` for an id without
     * a path, a drawing not clipped to its box, and the stroke and union paints, which no row of
     * the generated table uses.
     */
    private fun marks(dir: File): String {
        dir.mkdirs()
        val found = mutableListOf<String>()

        // An id without a path draws dp_glyph.
        val glyph = MarkSheet(IconMark(FieldIconPaths))
        glyph.draw(IconIds.DP_GLYPH)
        val none = MarkSheet(IconMark(FieldIconPaths))
        none.draw(IconId(NO_PATH))
        check(none.ink() > 0 && none.same(glyph)) { "an id without a path is not dp_glyph" }
        none.save(File(dir, "no-path.png"))
        found += "an id without a path draws dp_glyph"

        // Baseline's average bar reaches 4.75 units above the box: not clipped.
        val bar = MarkSheet(IconMark(FieldIconPaths))
        bar.draw(BaselineIconIds.AC_AVG_TIPS_SPEED)
        val above = bar.inkAbove()
        check(above > 0) { "${BaselineIconIds.AC_AVG_TIPS_SPEED.value}: no ink above the box" }
        bar.save(File(dir, "${BaselineIconIds.AC_AVG_TIPS_SPEED.value}.png"))
        found += "${BaselineIconIds.AC_AVG_TIPS_SPEED.value} inks $above px above its box"

        // A union of two squares that wind against each other: their overlap is filled.
        val union = MarkSheet(IconMark(HandMade(UNION_D, IconPaint.Union)))
        union.draw(HAND_MADE)
        check(union.alphaAt(OVERLAP, OVERLAP) == OPAQUE) { "a union cancels its overlap" }
        union.save(File(dir, "union.png"))
        found += "a Union icon fills where its subpaths overlap"

        // A stroke with round ends reaches past its end points; one with flat ends does not.
        val round = MarkSheet(IconMark(HandMade(STROKE_D, IconPaint.Stroke(STROKE_W, true))))
        round.draw(HAND_MADE)
        val flat = MarkSheet(IconMark(HandMade(STROKE_D, IconPaint.Stroke(STROKE_W, false))))
        flat.draw(HAND_MADE)
        check(round.alphaAt(PAST_END, MID) > 0 && flat.alphaAt(PAST_END, MID) == 0) {
            "a Stroke icon's cap is not as asked"
        }
        round.save(File(dir, "stroke-round.png"))
        flat.save(File(dir, "stroke-flat.png"))
        found += "a Stroke icon ends round or flat as asked"
        return "Marks: " + found.joinToString("; ")
    }

    /**
     * The glyph strokes no recorded plan holds, each a PNG in [dir]: a glyph with Bold's
     * widest stroke beside the same glyph plain, at `scaleY` 1 and 0.8. The stroke must grow
     * the ink by half its width on each side, and by half of it times `scaleY` above and below,
     * to a pixel. A plain glyph painted after an outlined line of its face, which leaves the
     * face's paint stroked, must paint as it does alone.
     */
    private fun strokes(dir: File, painter: FieldPainter): String {
        dir.mkdirs()
        val found = mutableListOf<String>()
        val w = BoldStroke.stroke(BoldStroke.MAX, GLYPH_SIZE.toInt())
        for (scaleY in listOf(1.0, SQUEEZE)) {
            val plain = GlyphSheet(painter)
            plain.draw(listOf(glyph(scaleY, 0.0)))
            val bold = GlyphSheet(painter)
            bold.draw(listOf(glyph(scaleY, w)))
            val p = plain.inkBox()
            val b = bold.inkBox()
            val grown = listOf(p[0] - b[0], b[2] - p[2], p[1] - b[1], b[3] - p[3])
            val want = listOf(w / 2, w / 2, w * scaleY / 2, w * scaleY / 2)
            check(grown.zip(want).all { (g, e) -> abs(g - e) <= 1.0 }) {
                "a glyph stroked $w px at scaleY $scaleY grows its ink by $grown, not $want"
            }
            val name = "glyph-${(scaleY * PERCENT).toInt()}"
            plain.save(File(dir, "$name-plain.png"))
            bold.save(File(dir, "$name-bold.png"))
            found += "a glyph stroked ${"%.1f".format(w)} px at scaleY $scaleY grows by $grown px"
        }
        val alone = GlyphSheet(painter)
        alone.draw(listOf(glyph(1.0, 0.0)))
        val after = GlyphSheet(painter)
        val outline = DrawOp.Line(" ", 0.0, GLYPH_BASELINE, GLYPH_SIZE, Face.VALUE,
            ColourRole.Text, outline = w)
        after.draw(listOf(outline, glyph(1.0, 0.0)))
        check(after.same(alone)) { "a plain glyph after an outlined line is painted stroked" }
        found += "a plain glyph after an outlined line of its face paints as it does alone"
        return "Strokes: " + found.joinToString("; ")
    }

    /**
     * A card of a row at its place and at half its size, one whose ink reaches past its edges, and
     * a line that reads upwards at 45° from its origin: the ink of each must be where the plan
     * says, to a pixel.
     */
    private fun cards(dir: File, painter: FieldPainter): String {
        dir.mkdirs()
        val palette = FieldPalette.of(LAB_PALETTE, ColourTableGen, FieldTokensGen)
        fun plan(ops: List<DrawOp>, cards: List<PlacedCard> = emptyList()) =
            FieldPlan(GLYPH_SHEET, GLYPH_SHEET, ops, NO_FIT, 0, cards)

        val box = plan(listOf(DrawOp.Box(10.0, 20.0, 90.0, 60.0, 0.0, ColourRole.Text)))
        val placed = GlyphSheet(painter)
        placed.draw(plan(emptyList(), listOf(PlacedCard(30, box, y = 50, scale = 0.5))), palette)
        val at = placed.inkBox()
        check(at == listOf(35.0, 60.0, 75.0, 80.0)) { "a card at half its size inks $at" }
        placed.save(File(dir, "card-half-size.png"))

        val past = plan(listOf(DrawOp.Box(-10.0, 20.0, 90.0, 60.0, 0.0, ColourRole.Text)))
        val small = PlacedCard(30, past.copy(w = 80, h = 50), y = 50)
        val cut = GlyphSheet(painter)
        cut.draw(plan(emptyList(), listOf(small)), palette)
        val left = cut.inkBox()
        check(left == listOf(30.0, 70.0, 110.0, 100.0)) { "a card cut at its edges inks $left" }
        cut.save(File(dir, "card-cut.png"))

        val turned = GlyphSheet(painter)
        val line = DrawOp.Line(
            "TRIO", 60.0, 180.0, 60.0, Face.CHIP, ColourRole.Text, turnDeg = -45.0,
        )
        turned.draw(plan(listOf(line)), palette)
        val (l, t, r, b) = turned.inkBox()
        check(t < 180 - 60 && r > 60 + 60 && l < 60 && b <= 181) {
            "a line turned by -45° inks $l, $t, $r, $b"
        }
        turned.save(File(dir, "line-turned.png"))
        return "Cards: one at half its size inks $at, one cut at its edges $left; a line turned " +
            "by -45° inks $l, $t, $r, $b"
    }

    private fun glyph(scaleY: Double, stroke: Double) = DrawOp.Glyph(
        GLYPH, GLYPH_X, GLYPH_BASELINE, GLYPH_SIZE, ColourRole.Text, scaleY, stroke = stroke,
    )

    /** Ops drawn by the real painter on a sheet of [GLYPH_SHEET] px: black on white for the eye. */
    private class GlyphSheet(private val painter: FieldPainter) {
        private val bitmap = createBitmap(GLYPH_SHEET, GLYPH_SHEET)

        fun draw(ops: List<DrawOp>) {
            bitmap.eraseColor(Color.TRANSPARENT)
            painter.drawOps(Canvas(bitmap), ops) { INK }
        }

        fun draw(plan: FieldPlan, palette: FieldPalette) {
            bitmap.eraseColor(Color.TRANSPARENT)
            painter.draw(Canvas(bitmap), plan, palette)
        }

        /** The inked pixels' box: left, top, right, bottom, the last two one past the ink. */
        fun inkBox(): List<Double> {
            val px = pixelsOf(bitmap)
            val inked = px.indices.filter { Color.alpha(px[it]) > 0 }
            check(inked.isNotEmpty()) { "a glyph with no ink" }
            val xs = inked.map { it % GLYPH_SHEET }
            val ys = inked.map { it / GLYPH_SHEET }
            return listOf(xs.min(), ys.min(), xs.max() + 1, ys.max() + 1).map { it.toDouble() }
        }

        fun same(other: GlyphSheet): Boolean =
            pixelsOf(bitmap).contentEquals(pixelsOf(other.bitmap))

        fun save(file: File) {
            val shown = createBitmap(GLYPH_SHEET, GLYPH_SHEET)
            shown.eraseColor(Color.WHITE)
            Canvas(shown).drawBitmap(bitmap, 0f, 0f, null)
            file.outputStream().buffered().use {
                shown.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
        }
    }

    /** One icon in a box of [BOX] px, with room around it: black on white for the eye. */
    private class MarkSheet(private val mark: IconMark) {
        private val bitmap = createBitmap(SHEET, SHEET)

        fun draw(id: IconId) {
            bitmap.eraseColor(Color.TRANSPARENT)
            mark.draw(Canvas(bitmap), id, RectF(MARGIN, MARGIN, MARGIN + BOX, MARGIN + BOX), INK)
        }

        fun alphaAt(unitX: Float, unitY: Float): Int =
            Color.alpha(bitmap.getPixel(px(unitX), px(unitY)))

        /** The pixels with ink. */
        fun ink(): Int = pixels().count { Color.alpha(it) > 0 }

        /** The rows with ink above the box. */
        fun inkAbove(): Int = (0 until MARGIN.toInt()).count { y ->
            (0 until SHEET).any { x -> Color.alpha(bitmap.getPixel(x, y)) > 0 }
        }

        fun same(other: MarkSheet): Boolean = pixels().contentEquals(other.pixels())

        fun save(file: File) {
            val shown = createBitmap(SHEET, SHEET)
            shown.eraseColor(Color.WHITE)
            Canvas(shown).drawBitmap(bitmap, 0f, 0f, null)
            file.outputStream().buffered().use {
                shown.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
        }

        private fun pixels(): IntArray = pixelsOf(bitmap)

        /** The sheet pixel of a point in the 38-unit box. */
        private fun px(unit: Float): Int = (MARGIN + unit * BOX / UNITS).toInt()
    }

    /** A table with one hand-made row, [HAND_MADE]. */
    private class HandMade(d: String, paint: IconPaint) : IconPaths {
        private val row = IconPath(d, paint, IconOrigin.OWN)

        override fun of(id: IconId): IconPath? = row.takeIf { id == HAND_MADE }
    }

    private data class Size(val w: Int, val h: Int)

    /** The largest channel difference between two bitmaps of one size. */
    private fun delta(a: Bitmap, b: Bitmap): Int {
        val pa = pixelsOf(a)
        val pb = pixelsOf(b)
        var worst = 0
        for (i in pa.indices) {
            if (pa[i] == pb[i]) continue
            for (shift in CHANNELS) {
                val d = abs((pa[i] ushr shift and BYTE) - (pb[i] ushr shift and BYTE))
                worst = max(worst, d)
            }
        }
        return worst
    }

    private fun pixelsOf(bitmap: Bitmap): IntArray = IntArray(bitmap.width * bitmap.height).also {
        bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    }

    /** A recorded plan holds no fit, and the painter reads none. */
    private val NO_FIT = FitInfo(
        main = 0,
        second = 0,
        secondText = null,
        step = 0,
        stepDown = 0,
        name = "",
        nameSize = 0.0,
        sameSize = null,
        cellExact = true,
        secondBaseline = null,
        labelTop = null,
        iconY = null,
    )

    private val LAB_PALETTE = PaletteSpec(
        Theme.LIGHT, ColourIds.KAROO, Highlight.MAIN, ZoneColours.SHADES, ZoneTint.ALWAYS_COLOUR,
        MainTone.DEFAULT, lastZones = true,
    )

    private const val MS = 1000.0
    private const val PNG_QUALITY = 100

    /** How far a render laid on `Cell` may be from the PNG's paint, per channel: rounding. */
    private const val TOLERANCE = 2
    private val CHANNELS = intArrayOf(24, 16, 8, 0)
    private const val BYTE = 0xFF
    private const val OPAQUE = 255

    /** An id no table has. */
    private const val NO_PATH = "lab_no_such_icon"
    private val HAND_MADE = IconId("lab_hand_made")

    /** The sheet: a box of 76 px (2 px a unit) with 8 px around it. */
    private const val SHEET = 92
    private const val MARGIN = 8f
    private const val BOX = 76f
    private const val UNITS = 38f
    private const val INK = Color.BLACK

    /**
     * Two squares that overlap from unit 14 to 24, the first clockwise and the second against
     * it: one non-zero fill would leave the overlap empty.
     */
    private const val UNION_D = "M4,4L24,4L24,24L4,24Z M14,14L14,34L34,34L34,14Z"
    private const val OVERLAP = 19f

    /** A round glyph, '8', at 180 px on a sheet of 240 px: Bold's widest stroke is 5.4 px. */
    private const val GLYPH = '8'
    private const val GLYPH_SIZE = 180.0
    private const val GLYPH_X = 40.0
    private const val GLYPH_BASELINE = 200.0
    private const val GLYPH_SHEET = 240
    private const val SQUEEZE = 0.8
    private const val PERCENT = 100

    /** A line across the box at unit 19, from unit 10 to 28, 6 units wide. */
    private const val STROKE_D = "M10,19L28,19"
    private const val STROKE_W = 6.0
    private const val PAST_END = 30f
    private const val MID = 19f
}

package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.gen.SameProbeSetsGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderFit
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Header's Same-for-all search, which sizes the main of every Header field under Main size Same
 * for all, the app's option cards among them. It fits the widest kinds of pair beside more than
 * 3,000 probe sets. The quick search keeps the rest of each try once its icons are placed, so a
 * set that reaches a state another set reached fits at once, and it fits a kind of pair that no
 * icon moves beside one set per count of icons only.
 *
 * These tests hold the quick search to the full one: each fit it makes is the full search's fit
 * of that set, it finds every fit the full search finds but for the icon place, and the same
 * least main; and to the work it saves. They need no fixture: the measurements are made up, but
 * the same for both searches.
 */
class HeaderSameSearchTest {
    @Test
    fun theQuickSearchGivesEveryCellTheFitsOfTheFullSearch() {
        for (row in CellTableGen.all) {
            for (line in Line.entries) {
                for (side in Side.entries) {
                    for (longNames in LongNames.entries) {
                        same(row, header.copy(line = line, side = side, longNames = longNames))
                    }
                }
            }
        }
    }

    @Test
    fun theQuickSearchGivesThePreviewCellsFitsUnderEverySetting() {
        val row = checkNotNull(CellTableGen.byKey(PreviewCell.KEY))
        for (step in -3..3) {
            for (font in SecondaryFont.entries) {
                for (line in Line.entries) {
                    same(row, header.copy(secondarySize = step, secondaryFont = font, line = line))
                }
            }
        }
        for (markPlace in MarkPlace.entries) {
            for (lapAvgBar in listOf(false, true)) {
                for (zoneMeter in listOf(false, true)) {
                    val style = header.copy(
                        markPlace = markPlace,
                        lapAvgBar = lapAvgBar,
                        zoneMeter = zoneMeter,
                    )
                    same(row, style)
                    same(row, style.copy(line = Line.ABOVE))
                }
            }
        }
    }

    /**
     * Before the quick search the search measured as many texts as the full one: 47,106 for the
     * preview cell.
     */
    @Test
    fun aColdSearchMeasuresAHundredTimesFewerTexts() {
        val row = checkNotNull(CellTableGen.byKey(PreviewCell.KEY))
        val full = workOf(row, quick = false)
        val quick = workOf(row, quick = true)
        println(
            "HeaderSameSearchTest: a cold search measures ${quick.texts} texts in " +
                "${quick.fits} fits, the full one ${full.texts} in ${full.fits}",
        )
        assertTrue("quick ${quick.texts}, full ${full.texts}", quick.texts * 100 < full.texts)
        assertTrue("quick ${quick.texts}", quick.texts < 1_000)
        assertTrue("quick ${quick.fits} fits, full ${full.fits}", quick.fits * 2 < full.fits)
    }

    /** The engine's sizes are the search's least main, both ways. */
    @Test
    fun theEnginesSameSizeIsTheFullSearchsLeastMain() {
        val row = checkNotNull(CellTableGen.byKey(PreviewCell.KEY))
        for (line in Line.entries) {
            val style = header.copy(line = line)
            val engine = engine(Ruler())
            val cell = engine.cell(row.key)
            val le = engine.envFor(style)
            var least = Int.MAX_VALUE
            val step = style.secondarySize
            // The rider's rules share one size between both lines ([SecondaryRules.linesAlike]).
            for (each in Line.entries) {
                HeaderLayout.searchFits(cell, style.copy(line = each), step, le, quick = false) {
                    _, _, fit -> least = minOf(least, fit.main)
                }
            }
            assertEquals(least, engine.sameMainSize(cell, style, env))
        }
    }

    // Helpers.

    /** Both searches of [row] in [style], on one engine. */
    private fun same(row: CellMetrics, style: FieldStyle) {
        val engine = engine(Ruler())
        val cell = engine.cell(row.key)
        val le = engine.envFor(style)
        val full = fits(cell, style, le, quick = false)
        val quick = fits(cell, style, le, quick = true)
        val at = "${row.key} $style"
        quick.forEach { (setPair, fit) ->
            assertEquals("$at: fit $setPair", full[setPair], fit)
        }
        assertEquals("$at: fits", placeLeftOut(full.values), placeLeftOut(quick.values))
        assertEquals("$at: least", full.values.minOf { it.main }, quick.values.minOf { it.main })
    }

    /** The fits of one search by set and kind of pair. */
    private fun fits(
        cell: Cell,
        style: FieldStyle,
        le: LayoutEnv,
        quick: Boolean,
    ): Map<Pair<Int, Int>, HeaderFit> {
        val fits = LinkedHashMap<Pair<Int, Int>, HeaderFit>()
        HeaderLayout.searchFits(cell, style, style.secondarySize, le, quick) { set, pair, fit ->
            fits[set to pair] = fit
        }
        return fits
    }

    /** The distinct fits, the icon place left out: what the search tells apart. */
    private fun placeLeftOut(fits: Collection<HeaderFit>): Set<HeaderFit> =
        fits.map { it.copy(shiftUp = 0.0, second = it.second?.copy(iconY = 0.0)) }.toSet()

    private class Work(val texts: Int, val fits: Int)

    /** The texts one cold search of [row] in [header] measures, and the fits it makes. */
    private fun workOf(row: CellMetrics, quick: Boolean): Work {
        val ruler = Ruler()
        val engine = engine(ruler)
        val cell = engine.cell(row.key)
        val before = ruler.texts
        var fits = 0
        HeaderLayout.searchFits(cell, header, 0, engine.envFor(header), quick) { _, _, _ -> fits++ }
        return Work(ruler.texts - before, fits)
    }

    private fun engine(metrics: FieldMetrics) = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        probes = SameProbeSetsGen,
        metrics = metrics,
    )

    /**
     * Made-up measurements that differ by text and size, so the fit takes its many ways: a text
     * is as [FakeMetrics] measures it, and a row probe's ink spans the digits' height, with a
     * tail below the line where the probe keeps its descenders. It counts the texts it measures.
     */
    private class Ruler : FieldMetrics {
        var texts = 0
        override val id = "ruler/test"
        override val standIn = true

        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            texts++
            return FakeMetrics.text(face, sizePx, text)
        }

        override fun rows(probe: RowProbe): RowSpan = when (val key = probe.key) {
            is RowKey.Value -> {
                val top = -Math.round(DIGIT * key.sizePx).toInt()
                RowSpan(top, if (key.flat) 0 else Math.round(TAIL * key.sizePx).toInt())
            }
            is RowKey.Label -> RowSpan(-Math.round(DIGIT * key.sizePx).toInt(), 0)
        }

        override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
            FakeMetrics.glyphRows(face, sizePx, ch)

        private companion object {
            const val DIGIT = 0.72
            const val TAIL = 0.2
        }
    }

    private companion object {
        val header = FieldStyle(
            layout = Layout.HEADER,
            iconOrder = IconOrder.MAIN_FIRST,
            secondarySize = 0,
            side = Side.LEFT,
            line = Line.BELOW,
            longNames = LongNames.SHORTEN,
            mainSize = MainSize.SAME,
            zoneMeter = true,
            dataIcons = true,
            markPlace = MarkPlace.PER_CATEGORY,
            lapAvgBar = false,
        )
        val env = FieldEnv(cardsOff = false, align = Align.RIGHT, extra = null)
    }
}

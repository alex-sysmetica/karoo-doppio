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
 * 3,000 probe sets. The quick search reads each group of sets whose icons ink alike once, works
 * out only where the icon rows leave each try (the head), and fits the rest of a try once per
 * state the head leaves; a kind of pair whose state reads no icon it fits beside one group per
 * count of icons only.
 *
 * These tests hold the quick search to the full one, which fits every set in full: each fit it
 * makes is the full search's fit of that set, icon place included, and the same least main; and
 * to the work it saves. They need no fixture: the measurements are made up, but the same for
 * both searches. HeaderSameGoldenTest pins what both give.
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
        for (line in Line.entries) {
            val style = header.copy(line = line)
            val full = textsOf(row, style, quick = false)
            val quick = textsOf(row, style, quick = true)
            println("HeaderSameSearchTest: $line, a cold search measures $quick texts, full $full")
            assertTrue("$line: quick $quick, full $full", quick * 100 < full)
            assertTrue("$line: quick $quick", quick < 1_000)
        }
    }

    /**
     * The engine's search fits the rest of a try once per state its head leaves, a handful per
     * cell, where the search before KE-101 fitted about 3,100 sets below the name and 9,400 above.
     */
    @Test
    fun aColdSearchFitsEachStateOnce() {
        val row = checkNotNull(CellTableGen.byKey(PreviewCell.KEY))
        for (line in Line.entries) {
            val style = header.copy(line = line)
            val engine = engine(Ruler())
            val cell = engine.cell(row.key)
            val work = HeaderLayout.searchWork(cell, style, 0, engine.envFor(style))
            println(
                "HeaderSameSearchTest: $line, ${work.members} groups, ${work.heads} heads, " +
                    "${work.fits} fits, ${work.tails} tails",
            )
            assertTrue("$line: ${work.tails} tails", work.tails <= MAX_TAILS)
            assertTrue("$line: ${work.fits} fits", work.fits <= MAX_FITS)
        }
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
            HeaderLayout.searchFits(cell, style, step, le, quick = false) { _, _, fit ->
                least = minOf(least, fit.main)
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

    /** The texts one cold search of [row] in [style] measures. */
    private fun textsOf(row: CellMetrics, style: FieldStyle, quick: Boolean): Int {
        val ruler = Ruler()
        val engine = engine(ruler)
        val cell = engine.cell(row.key)
        val before = ruler.texts
        HeaderLayout.searchFits(cell, style, 0, engine.envFor(style), quick) { _, _, _ -> }
        return ruler.texts - before
    }

    private fun engine(metrics: FieldMetrics) = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        probes = SameProbeSetsGen,
        metrics = metrics,
    )

    private companion object {
        /** The most fits of a try's rest, and of whole fits, one cold search may make. */
        const val MAX_TAILS = 40
        const val MAX_FITS = 60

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

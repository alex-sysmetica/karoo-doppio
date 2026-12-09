package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Main size Same for all under Bold main value and Bold second value, over [FakeMetrics]: every
 * cell, Secondary size −3 … 3, both Secondary fonts, cards on and off, all 16 pairs of steps.
 *
 * - A heavier value never makes the one main size larger.
 * - At Off it is the size of a style that has no bold at all.
 * - One engine that goes from +3 down to Off gives what a new engine gives for each pair: no
 *   two pairs share a cache entry.
 */
class BoldSameSizeTest {
    private val pairs = (0..BoldStroke.MAX).flatMap { m -> (0..BoldStroke.MAX).map { m to it } }

    @Test
    fun aHeavierValueNeverMakesTheSizeLarger() {
        var smaller = 0
        for ((cell, sizes) in down()) for ((combo, size) in sizes) {
            val (m, s) = combo.bold
            val at = "$cell, $combo"
            if (m > 0) assertTrue(at, size <= sizes.getValue(combo.copy(bold = m - 1 to s)))
            if (s > 0) {
                val lighter = sizes.getValue(combo.copy(bold = m to s - 1))
                assertTrue(at, size <= lighter)
                if (size < lighter) smaller++
            }
        }
        // The test would prove little if no step ever made a difference.
        assertTrue("$smaller", smaller > 0)
    }

    @Test
    fun offIsTheSizeOfAStyleWithoutBold() {
        for ((key, sizes) in down()) {
            val engine = FieldFixtures.engine(FakeMetrics)
            val cell = engine.cell(key)
            for ((combo, size) in sizes.filterKeys { it.bold == 0 to 0 }) {
                val plain = baselineStyle.copy(
                    mainSize = MainSize.SAME,
                    secondarySize = combo.secondarySize,
                    secondaryFont = combo.font,
                )
                assertEquals("$key, $combo", engine.sameMainSize(cell, plain, combo.env), size)
            }
        }
    }

    @Test
    fun oneEngineGivesWhatANewOneGivesForEachPair() {
        for ((key, sizes) in down()) for ((mainBold, secondBold) in pairs) {
            val engine = FieldFixtures.engine(FakeMetrics)
            val cell = engine.cell(key)
            for ((combo, size) in sizes.filterKeys { it.bold == mainBold to secondBold }) {
                val fresh = engine.sameMainSize(cell, combo.style, combo.env)
                assertEquals("$key, $combo", size, fresh)
            }
        }
    }

    /** One way of planning a cell. */
    private data class Combo(
        val secondarySize: Int,
        val font: SecondaryFont,
        val cardsOff: Boolean,
        val bold: Pair<Int, Int>,
    ) {
        val env: FieldEnv get() = FieldEnv(cardsOff)
        val style: FieldStyle
            get() = baselineStyle.copy(
                mainSize = MainSize.SAME,
                secondarySize = secondarySize,
                secondaryFont = font,
                mainBold = bold.first,
                secondBold = bold.second,
            )
    }

    private companion object {
        private var sizes: Map<String, Map<Combo, Int>>? = null

        /**
         * The one main size of every cell and combination, from one engine per cell that plans
         * the pairs from +3 down to Off, so that Off comes last.
         */
        fun down(): Map<String, Map<Combo, Int>> = sizes ?: CellTableGen.all.associate { m ->
            val engine = FieldFixtures.engine(FakeMetrics)
            val cell = engine.cell(m.key)
            val steps = (BoldStroke.MAX downTo 0)
            val combos = steps.flatMap { mb -> steps.map { mb to it } }.flatMap { bold ->
                (-3..3).flatMap { size ->
                    SecondaryFont.entries.flatMap { font ->
                        listOf(false, true).map { Combo(size, font, it, bold) }
                    }
                }
            }
            m.key to combos.associateWith { engine.sameMainSize(cell, it.style, it.env) }
        }.also { sizes = it }
    }
}

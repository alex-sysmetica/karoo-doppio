package com.alex.karoo.doppio.app.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which bundled files each typeface falls through, in order. */
class PlexChainsTest {

    @Test
    fun aCondensedChainGoesOnWithNarrowSansAndJapanese() {
        assertEquals(
            listOf(
                ChainLink(PlexFile.CONDENSED_MEDIUM, 500),
                ChainLink(PlexFile.SANS, 500, width = 75),
                ChainLink(PlexFile.JP_MEDIUM, 500),
            ),
            PlexChains.of(PlexFamily.CONDENSED, 500).links,
        )
    }

    @Test
    fun eachCondensedWeightHasItsOwnFile() {
        assertEquals(
            listOf(
                PlexFile.CONDENSED_REGULAR,
                PlexFile.CONDENSED_MEDIUM,
                PlexFile.CONDENSED_SEMIBOLD,
                PlexFile.CONDENSED_BOLD,
            ),
            PlexChains.WEIGHTS.map { first(PlexFamily.CONDENSED, it).file },
        )
        PlexChains.WEIGHTS.forEach {
            assertEquals(it, first(PlexFamily.CONDENSED, it).weight)
        }
    }

    @Test
    fun aSansChainIsTheVariableFileAtFullWidthAndJapanese() {
        assertEquals(
            listOf(
                ChainLink(PlexFile.SANS, 600, width = 100),
                ChainLink(PlexFile.JP_SEMIBOLD, 600),
            ),
            PlexChains.of(PlexFamily.SANS, 600).links,
        )
    }

    @Test
    fun japaneseStopsAt600() {
        listOf(PlexFamily.CONDENSED, PlexFamily.SANS).forEach { family ->
            assertEquals(
                listOf(
                    PlexFile.JP_REGULAR,
                    PlexFile.JP_MEDIUM,
                    PlexFile.JP_SEMIBOLD,
                    PlexFile.JP_SEMIBOLD,
                ),
                PlexChains.WEIGHTS.map { PlexChains.of(family, it).links.last().file },
            )
        }
    }

    @Test
    fun theVariableFileTakesTheWeightOfItsChain() {
        PlexChains.WEIGHTS.forEach { weight ->
            val link = PlexChains.of(PlexFamily.CONDENSED, weight).links[1]
            assertEquals("'wdth' 75, 'wght' $weight", link.axes)
            assertEquals(weight, link.weight)
        }
    }

    @Test
    fun monoIsOneFileAndFakesItsBoldFrom600() {
        PlexChains.WEIGHTS.forEach { weight ->
            val chain = PlexChains.of(PlexFamily.MONO, weight)
            assertEquals(listOf(ChainLink(PlexFile.MONO, 500)), chain.links)
            assertEquals(weight >= 600, chain.fakeBold)
        }
    }

    @Test
    fun onlyMonoFakesABold() {
        listOf(PlexFamily.CONDENSED, PlexFamily.SANS).forEach { family ->
            PlexChains.WEIGHTS.forEach { assertFalse(PlexChains.of(family, it).fakeBold) }
        }
    }

    /** From 600 up, Android fakes a bold for a file 200 or more below the asked weight. */
    @Test
    fun noFileIsSoLightThatTheSystemFakesItsBold() {
        listOf(PlexFamily.CONDENSED, PlexFamily.SANS).forEach { family ->
            PlexChains.WEIGHTS.forEach { weight ->
                val links = PlexChains.of(family, weight).links
                links.forEach { assertTrue("$family $weight $it", weight - it.weight < 200) }
            }
        }
    }

    @Test
    fun anotherWeightTakesTheNearestAndTheHeavierOfTwo() {
        assertEquals(400, PlexChains.weight(100))
        assertEquals(400, PlexChains.weight(449))
        assertEquals(500, PlexChains.weight(450))
        assertEquals(700, PlexChains.weight(650))
        assertEquals(700, PlexChains.weight(900))
    }

    private fun first(family: PlexFamily, weight: Int): ChainLink =
        PlexChains.of(family, weight).links.first()
}

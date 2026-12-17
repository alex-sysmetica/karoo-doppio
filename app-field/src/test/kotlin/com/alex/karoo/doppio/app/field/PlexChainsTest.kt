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
        PlexFamily.entries.forEach { family ->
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

    /** Plex Mono has no Japanese (KE-32): its chain goes on with Plex Sans JP, as every chain. */
    @Test
    fun monoIsTheMonoFileThenJapanese() {
        assertEquals(
            listOf(
                ChainLink(PlexFile.MONO, 500),
                ChainLink(PlexFile.JP_SEMIBOLD, 600),
            ),
            PlexChains.of(PlexFamily.MONO, 600).links,
        )
        PlexChains.WEIGHTS.forEach { weight ->
            assertEquals(2, PlexChains.of(PlexFamily.MONO, weight).links.size)
            assertEquals(ChainLink(PlexFile.MONO, 500), first(PlexFamily.MONO, weight))
        }
    }

    /** Japanese in the mono face is drawn as its file is, at every weight. */
    @Test
    fun monoFakesTheBoldOfTheMonoFileFrom600AndNeverOfJapanese() {
        PlexChains.WEIGHTS.forEach { weight ->
            val chain = PlexChains.of(PlexFamily.MONO, weight)
            val (mono, japanese) = chain.links
            assertEquals("$weight", weight >= 600, chain.fakesBold(mono))
            assertFalse("$weight", chain.fakesBold(japanese))
        }
    }

    @Test
    fun onlyTheMonoFileIsEverFakedBold() {
        PlexFamily.entries.forEach { family ->
            PlexChains.WEIGHTS.forEach { weight ->
                val chain = PlexChains.of(family, weight)
                val bold = family == PlexFamily.MONO && weight >= 600
                assertEquals(
                    "$family $weight",
                    if (bold) listOf(ChainLink(PlexFile.MONO, 500)) else emptyList(),
                    chain.links.filter(chain::fakesBold),
                )
            }
        }
    }

    /** As before Mono had a second file: the weight of the chain, the weight of its first file. */
    @Test
    fun condensedAndSansAskTheirOwnWeight() {
        listOf(PlexFamily.CONDENSED, PlexFamily.SANS).forEach { family ->
            PlexChains.WEIGHTS.forEach { weight ->
                assertEquals("$family $weight", weight, PlexChains.of(family, weight).asks)
                assertEquals("$family $weight", weight, first(family, weight).weight)
            }
        }
    }

    /** 200 above the Mono file from 600 up, so Android fakes its bold; else its own weight. */
    @Test
    fun monoAsks700From600() {
        assertEquals(
            listOf(400, 500, 700, 700),
            PlexChains.WEIGHTS.map { PlexChains.of(PlexFamily.MONO, it).asks },
        )
    }

    /**
     * From 600 up, Android fakes a bold for a file 200 or more below the asked weight: told here
     * without [PlexChain.fakesBold], so the rule and the chains hold each other.
     */
    @Test
    fun noFileButMonoIsSoLightThatTheSystemFakesItsBold() {
        PlexFamily.entries.forEach { family ->
            PlexChains.WEIGHTS.forEach { weight ->
                val chain = PlexChains.of(family, weight)
                chain.links.filterNot { it.file == PlexFile.MONO }.forEach {
                    assertTrue("$family $weight $it", chain.asks - it.weight < 200)
                }
            }
        }
    }

    /**
     * Android takes a fixed file to have the weight it was loaded with, its own: a link's weight
     * says the same, or [PlexChain.fakesBold] reads a gap Android does not.
     */
    @Test
    fun aFixedFilesLinkHasTheFilesWeight() {
        PlexFamily.entries.forEach { family ->
            PlexChains.WEIGHTS.forEach { weight ->
                PlexChains.of(family, weight).links.filter { it.width == null }.forEach {
                    assertEquals("$family $weight $it", it.file.weight, it.weight)
                }
            }
        }
    }

    @Test
    fun androidFakesABoldFrom600ForAFile200OrMoreBelow() {
        val mono = ChainLink(PlexFile.MONO, 500)
        val regular = ChainLink(PlexFile.JP_REGULAR, 400)
        val light = ChainLink(PlexFile.JP_REGULAR, 300)
        assertTrue(PlexChain(listOf(mono), asks = 700).fakesBold(mono))
        assertFalse(PlexChain(listOf(mono), asks = 600).fakesBold(mono))
        assertTrue(PlexChain(listOf(regular), asks = 600).fakesBold(regular))
        // 200 below, but asked below 600.
        assertFalse(PlexChain(listOf(light), asks = 500).fakesBold(light))
    }

    /**
     * Why the Mono chain asks 700 and puts no bold over the whole chain: the bold the chain had
     * before KE-32, over a chain styled 500, asked 800 and would fake the bold of Japanese 600 too.
     */
    @Test
    fun aBoldOverTheWholeMonoChainWouldFakeJapaneseToo() {
        val chain = PlexChains.of(PlexFamily.MONO, 600)
        val over = chain.copy(asks = PlexFile.MONO.weight + 300)
        assertEquals(chain.links, chain.links.filter(over::fakesBold))
        assertEquals(listOf(chain.links.first()), chain.links.filter(chain::fakesBold))
    }

    @Test
    fun aReportMarksTheFileWhoseBoldIsFaked() {
        val chain = PlexChains.of(PlexFamily.MONO, 700)
        assertEquals(
            "plex_mono_medium fake bold > plex_sans_jp_semibold",
            chain.links.joinToString(" > ", transform = chain::nameOf),
        )
        val medium = PlexChains.of(PlexFamily.MONO, 500)
        assertEquals(
            "plex_mono_medium > plex_sans_jp_medium",
            medium.links.joinToString(" > ", transform = medium::nameOf),
        )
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

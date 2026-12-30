package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.withCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The house Trios (KE-221): ten, each a set a rider could have picked by hand. */
class HouseTriosTest {
    private val catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)
    private val empty = SpecialConfig(SpecialIds.TRIO)

    @Test
    fun thereAreTenEachWithItsOwnNameAndCards() {
        assertEquals(10, HouseTrios.all.size)
        assertEquals(10, HouseTrios.all.map { it.cards }.distinct().size)
        for (lang in StringTables.langs) {
            val names = HouseTrios.all.map { StringTables.strings(lang)[it.name] }
            assertEquals("${lang.value} $names", 10, names.distinct().size)
        }
    }

    /** Each value can be picked in its place, and no Trio shows one number twice as a main one. */
    @Test
    fun everyCardIsAPairAPickerOffers() {
        fun offered(role: PickRole) =
            catalogue.groups.flatMap { catalogue.inGroup(it.id, role) }.map { it.id }.toSet()
        val (mains, seconds) = offered(PickRole.MAIN) to offered(PickRole.SECOND)
        for (trio in HouseTrios.all) {
            val at = trio.name.value
            assertEquals(at, Specials.CARDS, trio.cards.size)
            for ((main, second) in trio.cards) {
                assertTrue("$at ${main.value}", main in mains)
                assertTrue("$at ${second.value}", second in seconds)
                assertFalse("$at ${main.value}", catalogue.overlap(main, second))
            }
            val all = trio.cards.map { it.first }
            for (i in all.indices) for (j in 0 until i) {
                assertFalse("$at ${all[i].value}", catalogue.overlap(all[i], all[j]))
            }
            assertTrue(at, trio.pouredInto(empty).cards.all { it.pours(catalogue) })
        }
    }

    /**
     * The pairs are house blends, so a card names the one it has. One is not: before dark, what is
     * left to ride matters more than what is done, and the house blend has them the other way round.
     */
    @Test
    fun allPairsButOneAreHouseBlends() {
        val own = HouseTrios.all.flatMap { it.cards }
            .filter { (main, second) -> catalogue.blendOf(main, second) == null }
        assertEquals(listOf(ValueIds.DISTANCE_TO_DESTINATION to ValueIds.DISTANCE), own)
    }

    @Test
    fun someHaveSpeedInTheMiddle() {
        val middle = HouseTrios.all.count { it.cards[1].first == ValueIds.SPEED }
        assertTrue("$middle", middle >= 2)
    }

    /** It changes the values alone, and is known again by them and their order. */
    @Test
    fun aPouredOneKeepsTheRestOfTheField() {
        val field = SpecialConfig(
            SpecialIds.TRIO, names = CardNames.SMALLER,
            style = StylePatch(colour = ColourId("cherry")),
        ).withCard(0) { FieldConfig(tap = TapIds.RING_BELL, bellVolume = 2) }
        for (trio in HouseTrios.all) {
            val poured = trio.pouredInto(field)
            assertEquals(trio, HouseTrios.of(poured.cards))
            val back = poured.copy(cards = poured.cards.map { it.copy(main = null, second = null) })
            assertEquals(field, back)
            assertNull(HouseTrios.of(poured.cards.reversed()))
        }
        assertNull(HouseTrios.of(field.cards))
    }
}

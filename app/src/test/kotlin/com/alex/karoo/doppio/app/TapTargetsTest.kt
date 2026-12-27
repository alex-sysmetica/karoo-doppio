package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What a tap on a ride field does (KE-38): each On tap choice opens its page, Ring the bell
 * rings (KE-167), None and the profile editor's preview do nothing, so the Karoo's own long-press
 * stays on such a field. The placeholder of an empty Blend opens that Blend (KE-119).
 */
class TapTargetsTest {
    private val slot = Slot(4)

    @Test
    fun eachChoiceOpensItsPage() {
        val links = mapOf(
            TapIds.OPEN_BLEND to PageLink.BLEND,
            TapIds.OPEN_FIELDS to PageLink.FIELDS,
            TapIds.OPEN_STYLE to PageLink.STYLE,
        )
        for ((tap, link) in links) {
            val cell = CELL.takeIf { link == PageLink.BLEND }
            val target = TapTargets.of(blend(tap), slot, false, false, CELL)
            assertEquals(tap.value, TapTarget(link, slot, cell), target)
        }
    }

    @Test
    fun ringTheBellOpensNoPage() {
        val config = blend(TapIds.RING_BELL)
        for (volume in BellVolume.STEPS) {
            val tap = TapTargets.of(config.copy(bellVolume = volume), slot, false, false, CELL)
            assertEquals(RingBell(volume), tap)
        }
    }

    /** No choice of the picker is left without something to do, None aside. */
    @Test
    fun everyChoiceButNoneDoesSomething() {
        for (tap in TapIds.OFFERED - TapIds.NONE) {
            assertNotNull(tap.value, TapTargets.of(blend(tap), slot, false, false, CELL))
        }
    }

    @Test
    fun noneAndAnUnknownTapOpenNothing() {
        assertNull(TapTargets.of(blend(TapIds.NONE), slot, false, false, CELL))
        assertNull(TapTargets.of(blend(TapId("swap")), slot, false, false, CELL))
    }

    @Test
    fun aPlaceholderOpensItsBlendWhateverItsTap() {
        for (tap in TapIds.OFFERED + TapId("swap")) {
            val target = TapTarget(PageLink.BLEND, slot)
            val opened = TapTargets.of(blend(tap), slot, false, unset = true, CELL)
            assertEquals(tap.value, target, opened)
        }
    }

    @Test
    fun thePreviewTakesNoTap() {
        for (tap in TapIds.OFFERED) {
            assertNull(tap.value, TapTargets.of(blend(tap), slot, true, unset = false, CELL))
            assertNull(tap.value, TapTargets.of(blend(tap), slot, true, unset = true, CELL))
        }
    }

    /** Every page, Blend and size has a request code of its own: none opens another's page. */
    @Test
    fun noTwoTargetsShareARequestCode() {
        val cells = listOf(null) + CellTableGen.all.map { it.key }
        val targets = PageLink.entries.flatMap { link ->
            (1..Blends.COUNT).flatMap { n -> cells.map { TapTarget(link, Slot(n), it) } }
        }
        assertEquals(targets.size, targets.map { it.requestCode }.toSet().size)
    }

    @Test
    fun onlyTheBlendLinkHasNoCard() {
        assertEquals(listOf(PageLink.BLEND), PageLink.entries.filter { it.page == null })
    }

    private fun blend(tap: TapId) = FieldConfig(tap = tap)

    private companion object {
        /** A full-width field on a page of four rows. */
        const val CELL = "478x200"
    }
}

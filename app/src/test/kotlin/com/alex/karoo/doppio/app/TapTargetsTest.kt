package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.capture.CaptureRequest
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.VideoLength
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

    /** KE-216: what is captured is the field's, whether it may start at once is not. */
    @Test
    fun aCaptureOpensNoPageOfDoppios() {
        for (direct in listOf(true, false)) for (beep in listOf(true, false)) {
            fun tap(config: FieldConfig) =
                TapTargets.of(config.copy(captureBeep = beep), slot, false, false, CELL, direct)
            assertEquals(
                CaptureTap(CaptureRequest.screenshot(beep), direct),
                tap(blend(TapIds.SCREENSHOT)),
            )
            for (seconds in VideoLength.SECONDS) {
                assertEquals(
                    CaptureTap(CaptureRequest.video(seconds, beep), direct),
                    tap(blend(TapIds.RECORD_VIDEO).copy(videoLength = seconds)),
                )
            }
        }
    }

    /** No choice of the picker is left without something to do, but None and the default. */
    @Test
    fun everyChoiceButNoneDoesSomething() {
        for (tap in TapIds.OFFERED - setOf(TapIds.NONE, TapIds.DEFAULT)) {
            assertNotNull(tap.value, TapTargets.of(blend(tap), slot, false, false, CELL))
        }
    }

    /** What Settings say is for the fields without a choice of their own (KE-238). */
    @Test
    fun theTapForAllFieldsIsThatOfAFieldWithoutItsOwn() {
        fun of(tap: TapId, forAll: TapId, preview: Boolean = false) = TapTargets.of(
            blend(tap), slot, preview, unset = false, CELL, app = AppSettings(tap = forAll),
        )
        val own = TapTarget(PageLink.BLEND, slot, CELL)
        assertEquals(own, of(TapIds.DEFAULT, TapIds.OPEN_BLEND))
        assertEquals(TapTarget(PageLink.STYLE, slot), of(TapIds.DEFAULT, TapIds.OPEN_STYLE))
        assertNull("as it ships", of(TapIds.DEFAULT, AppSettings().tap))
        assertNull("its own None", of(TapIds.NONE, TapIds.OPEN_BLEND))
        assertEquals(TapTarget(PageLink.FIELDS, slot), of(TapIds.OPEN_FIELDS, TapIds.OPEN_BLEND))
        assertNull("the profile editor", of(TapIds.DEFAULT, TapIds.OPEN_BLEND, preview = true))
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

    /** A specialty field opens its own page, by its own link, with its number (KE-201). */
    @Test
    fun aSpecialtyFieldOpensItsOwnPage() {
        val special = SpecialSlot(3)
        val open = blend(TapIds.OPEN_BLEND)
        assertEquals(
            TapTarget(PageLink.SPECIAL, special, CELL),
            TapTargets.of(open, special, false, unset = false, CELL),
        )
        assertEquals(
            TapTarget(PageLink.SPECIAL, special),
            TapTargets.of(FieldConfig(), special, false, unset = true, CELL),
        )
        assertEquals(
            RingBell(open.bellVolume),
            TapTargets.of(blend(TapIds.RING_BELL), special, false, unset = false, CELL),
        )
    }

    /**
     * Every page, field and size has a request code of its own: none opens another's page. From a
     * specialty field Style may be its own, and the list of Blends opens alike from every one.
     */
    @Test
    fun noTwoTargetsShareARequestCode() {
        val cells = listOf(null) + CellTableGen.all.map { it.key }
        val targets = PageLink.entries.flatMap { link ->
            (1..Blends.COUNT).flatMap { n -> cells.map { TapTarget(link, Slot(n), it) } }
        }
        val specials = (1..Specials.COUNT).flatMap { n ->
            cells.map { TapTarget(PageLink.SPECIAL, SpecialSlot(n), it) }
        } + (1..Specials.COUNT).map { TapTarget(PageLink.STYLE, SpecialSlot(it)) } +
            TapTarget(PageLink.FIELDS, SpecialSlot(2))
        val all = targets.filter { it.link != PageLink.SPECIAL } + specials
        assertEquals(all.size, all.map { it.requestCode }.toSet().size)
    }

    @Test
    fun onlyTheFieldLinksHaveNoCard() {
        assertEquals(
            listOf(PageLink.BLEND, PageLink.SPECIAL),
            PageLink.entries.filter { it.page == null },
        )
    }

    private fun blend(tap: TapId) = FieldConfig(tap = tap)

    private companion object {
        /** A full-width field on a page of four rows. */
        const val CELL = "478x200"
    }
}

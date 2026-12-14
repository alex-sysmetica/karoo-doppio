package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What a tap on a ride field opens (KE-38): each On tap choice its page, None and the profile
 * editor's preview nothing, so the Karoo's own long-press stays on such a field. The placeholder
 * of an empty Blend opens that Blend (KE-119).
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
            assertEquals(tap.value, TapTarget(link, slot), TapTargets.of(tap, slot, false, false))
        }
    }

    @Test
    fun noneAndAnUnknownTapOpenNothing() {
        assertNull(TapTargets.of(TapIds.NONE, slot, false, false))
        assertNull(TapTargets.of(TapId("swap"), slot, false, false))
    }

    @Test
    fun aPlaceholderOpensItsBlendWhateverItsTap() {
        for (tap in TapIds.OFFERED + TapId("swap")) {
            val blend = TapTarget(PageLink.BLEND, slot)
            assertEquals(tap.value, blend, TapTargets.of(tap, slot, false, unset = true))
        }
    }

    @Test
    fun thePreviewTakesNoTap() {
        for (tap in TapIds.OFFERED) {
            assertNull(tap.value, TapTargets.of(tap, slot, true, unset = false))
            assertNull(tap.value, TapTargets.of(tap, slot, true, unset = true))
        }
    }

    @Test
    fun onlyTheBlendLinkHasNoCard() {
        assertEquals(listOf(PageLink.BLEND), PageLink.entries.filter { it.page == null })
    }
}

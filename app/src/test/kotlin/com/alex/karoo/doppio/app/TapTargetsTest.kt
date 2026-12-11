package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What a tap on a ride field opens (KE-38): each On tap choice its page, None and the profile
 * editor's preview nothing, so the Karoo's own long-press stays on such a field.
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
            assertEquals(tap.value, TapTarget(link, slot), TapTargets.of(tap, slot, false))
        }
    }

    @Test
    fun noneAndAnUnknownTapOpenNothing() {
        assertNull(TapTargets.of(TapIds.NONE, slot, false))
        assertNull(TapTargets.of(TapId("swap"), slot, false))
    }

    @Test
    fun thePreviewTakesNoTap() {
        for (tap in TapIds.OFFERED) assertNull(tap.value, TapTargets.of(tap, slot, true))
    }

    @Test
    fun onlyTheBlendLinkHasNoCard() {
        assertEquals(listOf(PageLink.BLEND), PageLink.entries.filter { it.page == null })
    }
}

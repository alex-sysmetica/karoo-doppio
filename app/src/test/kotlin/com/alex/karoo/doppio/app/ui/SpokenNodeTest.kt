package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.android.elements.nodeClass
import com.alex.karoo.doppio.ui.android.elements.stateText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the kit's accessibility helper puts on a view: the state's text and the role's class. */
class SpokenNodeTest {

    @Test
    fun thePositionIsReadAfterTheState() {
        assertEquals("selected, option 2 of 6", spoken("selected", "option 2 of 6").stateText())
        assertEquals("selected", spoken("selected", null).stateText())
        assertEquals("option 2 of 6", spoken(null, "option 2 of 6").stateText())
        assertEquals("option 2 of 6", spoken("", "option 2 of 6").stateText())
        assertNull(spoken(null, null).stateText())
        assertNull(spoken("", null).stateText())
    }

    @Test
    fun eachRoleHasItsNodeClass() {
        val classes = SpokenRole.entries.associateWith { it.nodeClass }
        assertEquals(
            mapOf(
                SpokenRole.BUTTON to "android.widget.Button",
                SpokenRole.SWITCH to "android.widget.Switch",
                SpokenRole.OPTION to "android.widget.RadioButton",
                SpokenRole.HEADING to null,
                SpokenRole.IMAGE to "android.widget.ImageView",
                SpokenRole.TEXT to "android.widget.TextView",
            ),
            classes,
        )
    }

    private fun spoken(state: String?, position: String?) =
        Spoken(label = "Mint", state = state, role = SpokenRole.OPTION, position = position)
}

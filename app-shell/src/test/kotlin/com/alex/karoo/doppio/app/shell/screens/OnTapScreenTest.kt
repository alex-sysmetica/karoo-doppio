package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Blend's On tap (KE-38): the four choices, None first and ticked on a fresh Blend; ● stores
 * one and goes back to the Blend; a line under them says what a tap does.
 */
class OnTapScreenTest {
    private val line = ScreenFixtures.line(Lang("en"), "field-1__fresh")

    private fun ctx(editor: FakeEditor = FakeEditor(line.ui), root: Boolean = false): BuildCtx =
        HomeFieldChecks.measuredByLength(
            line.ctx(editor, route = Route(ScreenId.ON_TAP, slot = Slot(1)), root = root),
        )

    private fun options(frame: ScreenFrame<BuildCtx>) = frame.elements.filterIsInstance<Option>()

    @Test
    fun theFourChoicesInTheirOrderWithNoneTicked() {
        val frame = OnTapScreen.build(ctx())
        assertEquals("ON TAP", frame.elements.filterIsInstance<TitleBar>().single().text)
        val options = options(frame)
        assertEquals(
            listOf("None", "Open this Blend", "Open all fields", "Open Style"),
            options.map { it.title.joinToString(" ") },
        )
        assertEquals(listOf(true, false, false, false), options.map { it.selected })
        assertEquals("tap-none", frame.start?.id)
    }

    @Test
    fun aPickIsStoredAndGoesBackToTheBlend() {
        for (tap in TapIds.OFFERED.drop(1)) {
            val editor = FakeEditor(line.ui)
            val frame = OnTapScreen.build(ctx(editor))
            val stop = frame.stops.single { it.id.id == OnTapScreen.idOf(tap) }
            assertEquals(tap.value, Outcome(pop = 1), stop.press(ctx(editor)))
            assertEquals(tap, editor.ui.fields[0].tap)
            val again = options(OnTapScreen.build(ctx(editor)))
            assertEquals(tap.value, 1, again.count { it.selected })
            assertTrue(again.single { it.id.id == OnTapScreen.idOf(tap) }.selected)
        }
    }

    /** Back to None: a field that opened a page takes no tap again. */
    @Test
    fun noneCanBePickedAgain() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) }
        val none = OnTapScreen.build(ctx(editor)).stops.single { it.id.id == "tap-none" }
        assertEquals(Outcome(pop = 1), none.press(ctx(editor)))
        assertEquals(TapIds.NONE, editor.ui.fields[0].tap)
    }

    @Test
    fun anUnknownTapIsShownAsNone() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { it.copy(tap = TapId("swap")) }
        val options = options(OnTapScreen.build(ctx(editor)))
        assertTrue(options.first().selected)
    }

    @Test
    fun aLineUnderTheChoicesSaysWhatATapDoes() {
        val frame = OnTapScreen.build(ctx())
        val help = frame.elements.filterIsInstance<Text>().single { it.id.id == "help" }
        assertTrue(help.lines.joinToString(" ").startsWith("A tap on this field on a ride page"))
        val last = options(frame).last()
        assertEquals(16.0, help.rect.y - (last.rect.y + last.rect.h), 0.0)
    }

    @Test
    fun aloneItsBackPillDrawsTheExitMark() {
        val frame = OnTapScreen.build(ctx(root = true))
        assertEquals(MarkIds.EXIT, (frame.elements.single { it.id.id == "back" } as Pill).icon)
    }
}

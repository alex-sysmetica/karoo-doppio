package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** On tap, for all fields: its row in Settings and its page (KE-238). */
class TapAllScreenTest {
    private val line = ScreenFixtures.line(Lang("en"), "settings__fresh")

    private fun ctx(editor: FakeEditor = FakeEditor(line.ui)): BuildCtx =
        HomeFieldChecks.measuredByLength(line.ctx(editor, route = Route(ScreenId.TAP_ALL)))

    private fun options(editor: FakeEditor) =
        TapAllScreen.build(ctx(editor)).elements.filterIsInstance<Option>()

    @Test
    fun thePageEqualsItsFixtureLines() {
        println("tapAll: ${ScreenParity.check(ScreenId.TAP_ALL)} fixture lines equal")
    }

    /** It ships with None. What has settings or an icon of its own is not offered for all. */
    @Test
    fun noneComesFirstAndIsTicked() {
        val options = options(FakeEditor(line.ui))
        assertEquals(
            listOf("None", "Open the tapped field", "Open all fields", "Open style settings"),
            options.map { it.title.joinToString(" ") },
        )
        assertEquals(listOf(true, false, false, false), options.map { it.selected })
        assertTrue(TapIds.FOR_ALL.none { it in TapIds.WITH_ICON || it == TapIds.DEFAULT })
    }

    @Test
    fun aPickIsStoredAndGoesBackToSettings() {
        val editor = FakeEditor(line.ui)
        for (tap in TapIds.FOR_ALL.reversed()) {
            val stops = TapAllScreen.build(ctx(editor)).stops
            val stop = stops.single { it.id.id == OnTapScreen.idOf(tap) }
            assertEquals(Outcome(pop = 1), stop.press(ctx(editor)))
            assertEquals(tap, editor.ui.app.tap)
            assertEquals(OnTapScreen.idOf(tap), TapAllScreen.build(ctx(editor)).start?.id)
            assertEquals("no field changes", line.ui.fields, editor.ui.fields)
        }
    }

    /** The long press it costs is said where the pick is made, without a scroll. */
    @Test
    fun bothLinesAreInSight() {
        val frame = TapAllScreen.build(ctx())
        val texts = frame.elements.filterIsInstance<Text>()
        val hold = texts.single { it.id.id == "helpHold" }
        assertTrue(hold.lines.joinToString(" ").startsWith("A tap action replaces the long press"))
        assertTrue(hold.rect.y + hold.rect.h <= 800)
        assertTrue(texts.single { it.id.id == "help" }.rect.y < hold.rect.y)
    }

    @Test
    fun itsRowInSettingsNamesThePick() {
        val editor = FakeEditor(line.ui)
        fun row() = SettingsScreen.build(ctx(editor)).elements.single { it.id.id == "rTap" } as Row
        assertEquals(listOf("On tap, for all fields"), row().title)
        assertEquals(listOf("None"), row().sub)
        editor.app { it.copy(tap = TapIds.OPEN_BLEND) }
        assertEquals(listOf("Open the tapped field"), row().sub)
        val stop = SettingsScreen.build(ctx(editor)).stops.single { it.id.id == "rTap" }
        assertEquals(Route(ScreenId.TAP_ALL), stop.press(ctx(editor))?.go)
    }
}

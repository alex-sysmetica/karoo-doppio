package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.engine.ShellEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first run by the keys, over the app's own screens and engine, with stand-ins for the
 * measurements. While the ring is hidden ● does what the pill beside it says, so on a page with a
 * static Next it goes on, page after page, and changes nothing on the way (rule 9, KE-158). ▲ and
 * ▼ show the ring on the page's current choice, and from then on ● presses the ringed stop.
 */
class FirstRunKeysTest {
    /** Doppio on [route], alone on its stack, with the records [ui]. */
    private class Run(ui: UiState, route: Route, ring: Boolean = false, focus: StopId? = null) {
        val editor = FakeEditor(ui)
        private val engine = ShellEngine(Screens)
        private var state = ShellState(listOf(Entry(route, focus = focus)), ring)
        lateinit var frame: ShellFrame<BuildCtx>
            private set

        init {
            send(ShellEvent.Refresh)
        }

        val page: ScreenFrame<BuildCtx> get() = frame.screen
        val screen: ScreenId get() = (state.stack.last().route as Route).screen
        val stack: List<ScreenId> get() = state.stack.map { (it.route as Route).screen }

        fun send(event: ShellEvent): Run = also {
            val reduced = engine.reduce(state, event, { entry, root ->
                val at = entry.route as Route
                RecordCtx.build(EN, editor, at, entry.view, root, Measure, { Probe }, "Notices")
            })
            state = reduced.state
            frame = reduced.frame
        }

        fun press(vararg keys: Key): Run = also { keys.forEach { send(ShellEvent.Press(it)) } }

        /** ● until [last] is on screen; every page passed, [last] too. */
        fun selectTo(last: ScreenId): List<ScreenId> = buildList {
            add(screen)
            while (screen != last) {
                check(size < MOST) { "● alone never came to ${last.id}: $this" }
                press(Key.SELECT)
                assertFalse("the ring shows on ${screen.id}, after $this", frame.ring)
                add(screen)
            }
        }
    }

    private fun run(style: StyleSettings, screen: ScreenId): Run =
        Run(StateJson.FRESH.copy(style = style), Route(screen))

    @Test
    fun selectAloneGoesFromWelcomeToHomeAndChangesNoChoice() {
        for ((style, setup) in SETUPS) {
            val run = run(style, ScreenId.WELCOME)
            assertEquals(INTRODUCTION + setup + ScreenId.HOME, run.selectTo(ScreenId.HOME))
            assertEquals("Home is the whole stack", listOf(ScreenId.HOME), run.stack)
            assertEquals("every choice stays the rider's", style, run.editor.ui.style)
            assertTrue(run.editor.ui.state.introDone)
            assertTrue(run.editor.ui.state.kitSeen)
            assertTrue("the voice is asked once", run.editor.ui.state.voiceAsked)
            assertEquals(UpdatePages.VERSION, run.editor.ui.state.updateSeen)
            assertEquals("Automatic stays", NightMode.AUTO, run.editor.ui.app.nightMode)
            assertFalse("Barista stays", run.editor.ui.app.mechanicTexts)
        }
    }

    /** The pages after an update, by ● alone: all, then Home as the whole stack (KE-214). */
    @Test
    fun selectAloneGoesThroughThePagesAfterAnUpdateAndChangesNoChoice() {
        val run = run(BASELINE, ScreenId.UPDATE_NEW)
        val app = run.editor.ui.app
        assertEquals(UpdatePages.ALL + ScreenId.HOME, run.selectTo(ScreenId.HOME))
        assertEquals("Home is the whole stack", listOf(ScreenId.HOME), run.stack)
        assertEquals("every choice stays the rider's", BASELINE, run.editor.ui.style)
        assertEquals(app, run.editor.ui.app)
        assertEquals(StateJson.FRESH.specials, run.editor.ui.specials)
        assertEquals(UpdatePages.VERSION, run.editor.ui.state.updateSeen)
        assertTrue("the voice is not asked again", run.editor.ui.state.voiceAsked)
    }

    /** The language in effect is stored as the picked one, as Next does by a tap. */
    @Test
    fun selectAloneKeepsTheLanguageAsATapOnNextDoes() {
        val byKey = run(StyleSettings(), ScreenId.LANG).press(Key.SELECT)
        val byTap = run(StyleSettings(), ScreenId.LANG).send(ShellEvent.Tap(NEXT))
        assertEquals(ScreenId.TINT, byKey.screen)
        assertEquals(byTap.editor.ui, byKey.editor.ui)
        assertTrue("it is stored", byKey.editor.ui.app != StateJson.FRESH.app)
    }

    /**
     * Settings › Developer › Show now, with the ring on the row. The tour starts on Let's roll,
     * which takes the ring away (rule 26), and ends on Home, as the rider is set up.
     */
    @Test
    fun selectAloneGoesThroughTheWelcomeTourToo() {
        val run = fromDeveloper("rTour")
        assertEquals(INTRODUCTION + ScreenId.HOME, run.selectTo(ScreenId.HOME))
    }

    /**
     * The setup starts on a choice, and the ring came along: ● picks the language that is picked
     * already, which moves the ring to Next. From there on it goes as in the first run.
     */
    @Test
    fun selectAloneGoesThroughTheWelcomeSetupToo() {
        val run = fromDeveloper("rSetup")
        val style = run.editor.ui.style
        assertEquals(ScreenId.LANG, run.screen)
        run.press(Key.SELECT)
        assertEquals("the pick stays on the page", ScreenId.LANG, run.screen)
        assertEquals(NEXT, run.frame.focus)
        run.press(Key.SELECT)
        val rest = BASELINE_SETUP - ScreenId.LANG
        assertEquals(rest + ScreenId.HOME, run.selectTo(ScreenId.HOME))
        assertEquals("every choice stays the rider's", style, run.editor.ui.style)
    }

    /** A rider who is set up, on `developer`, after ● on the ringed row [row]. */
    private fun fromDeveloper(row: String): Run {
        val setUp = StateJson.FRESH.copy(
            state = StateJson.FRESH.state.copy(introDone = true, kitSeen = true),
        )
        return Run(setUp, Route(ScreenId.DEVELOPER), ring = true, focus = StopId(row))
            .press(Key.SELECT)
    }

    @Test
    fun anArrowShowsTheRingOnTheCurrentChoiceAndSelectThenPressesIt() {
        for ((style, setup) in SETUPS) {
            for (screen in setup - ScreenId.DONE) {
                val run = run(style, screen)
                val start = run.page.start
                assertTrue("${screen.id} starts on a choice", start != null && start != NEXT)
                for (key in listOf(Key.UP, Key.DOWN)) {
                    val rung = run(style, screen).press(key)
                    assertTrue(rung.frame.ring)
                    assertEquals("$key on ${screen.id}", start, rung.frame.focus)
                    rung.press(Key.SELECT)
                    assertEquals("● presses the choice, not Next", screen, rung.screen)
                    assertTrue(rung.frame.ring)
                }
            }
        }
    }

    /**
     * A tap on any stop or touch target that leaves the page on screen hides the ring: ● goes on
     * after it, also on the strips and on Zones, where the focus stays on the pick.
     */
    @Test
    fun selectGoesOnAfterATapOnAnyChoice() {
        var taps = 0
        for ((style, setup) in SETUPS) {
            for (screen in setup) {
                val page = run(style, screen).page
                val events = page.stops.map { ShellEvent.Tap(it.id) } +
                    page.touch.map { ShellEvent.TapTarget(it.element) }
                for (event in events) {
                    val run = run(style, screen).press(Key.DOWN).send(event)
                    if (run.screen != screen) continue
                    val picked = run.editor.ui.style
                    run.press(Key.SELECT)
                    assertTrue("$event on ${screen.id}, then ●: ${run.stack}", run.stack.size == 2)
                    assertFalse(run.frame.ring)
                    assertEquals("● picks nothing", picked, run.editor.ui.style)
                    taps++
                }
            }
        }
        assertTrue("$taps taps", taps > 50)
    }

    /** By the keys: a pick moves the ring to Next, except on the strips and on Zones. */
    @Test
    fun aPickByTheKeysGoesOnAsBefore() {
        val run = run(BASELINE, ScreenId.SETUP2).press(Key.DOWN, Key.DOWN, Key.SELECT)
        assertEquals("the second option is picked", LongNames.WRAP, run.editor.ui.style.longNames)
        assertEquals(NEXT, run.frame.focus)
        assertTrue(run.frame.ring)
        assertEquals(ScreenId.SETUP_ZONES, run.press(Key.SELECT).screen)

        val zones = run(BASELINE, ScreenId.SETUP_ZONES)
            .press(Key.DOWN, Key.SELECT, Key.DOWN, Key.SELECT)
        assertEquals("a pick leaves its setting", StopId("zl"), zones.frame.focus)
        assertEquals(ZoneLook.TEXT, zones.editor.ui.style.zoneLook)
        assertFalse("◀ lets go of the ring", zones.press(Key.BACK).frame.ring)
        assertEquals("and ● is Next", ScreenId.DONE, zones.press(Key.SELECT).screen)
    }

    @Test
    fun afterBackSelectGoesOnAgainAndAnArrowStartsOnTheChoice() {
        for ((style, setup) in SETUPS) {
            setup.zipWithNext { screen, next ->
                val run = run(style, screen).press(Key.SELECT)
                assertEquals(next, run.screen)
                val start = run(style, screen).page.start
                run.press(Key.BACK)
                assertEquals(screen, run.screen)
                assertFalse("no ring on ${screen.id} after ◀", run.frame.ring)
                assertEquals(next, run.press(Key.SELECT).screen)
                run.press(Key.BACK, Key.DOWN)
                assertTrue(run.frame.ring)
                assertEquals("▼ on ${screen.id} after ◀", start, run.frame.focus)
            }
        }
    }

    /** A page without a static Next has nothing ● could mean yet: it only shows the ring. */
    @Test
    fun onEveryPageWithoutNextTheFirstSelectOnlyShowsTheRing() {
        val filled = RecordPlan.state("filled").ui
        var pages = 0
        for (screen in ScreenId.entries) {
            for (route in RecordPlan.routes("filled", screen)) {
                val run = Run(filled, route)
                val stops = run.page.stops
                if (stops.isEmpty() || stops.any { it.isNext }) continue
                val focus = run.frame.focus
                run.press(Key.SELECT)
                assertEquals(listOf(screen), run.stack)
                assertTrue("${screen.id} shows the ring", run.frame.ring)
                assertEquals(focus, run.frame.focus)
                assertEquals("and presses nothing", filled, run.editor.ui)
                pages++
            }
        }
        assertTrue("$pages pages, Style and Settings among them", pages > 10)
    }

    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double =
            text.codePointCount(0, text.length) * style.sizePx * 0.55
    }

    private object Probe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int): Double =
            word.length * sizePx * 0.55 + of * 2

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = true
    }

    private companion object {
        val EN = Lang("en")

        /** More presses than any first run has pages. */
        const val MOST = 30

        val BASELINE = StyleSettings()

        val INTRODUCTION = listOf(
            ScreenId.WELCOME, ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4,
        )
        val BASELINE_SETUP = listOf(
            ScreenId.LANG, ScreenId.TINT, ScreenId.NIGHT, ScreenId.VOICE, ScreenId.SETUP1,
            ScreenId.SETUP_SIZE, ScreenId.SETUP_FONT, ScreenId.SETUP2, ScreenId.SETUP_ZONES,
            ScreenId.DONE,
        )
        val HEADER_SETUP = listOf(
            ScreenId.LANG, ScreenId.TINT, ScreenId.NIGHT, ScreenId.VOICE, ScreenId.SETUP1,
            ScreenId.SETUP_FONT, ScreenId.SETUP_ZONES, ScreenId.DONE,
        )

        /** A style of each kind the setup branches on, with the pages it asks. */
        val SETUPS: List<Pair<StyleSettings, List<ScreenId>>> = listOf(
            BASELINE to BASELINE_SETUP,
            Presets.apply(BASELINE, PresetIds.HEADER_RIGHT) to HEADER_SETUP,
            Presets.apply(BASELINE, PresetIds.HEADER_SECOND_COLOUR) to HEADER_SETUP,
        )
    }
}

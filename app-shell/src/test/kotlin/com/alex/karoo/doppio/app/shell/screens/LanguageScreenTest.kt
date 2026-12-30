package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureScreen
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.engine.ShellEngine
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `lang` and `langSet` against every fixture line of theirs, and what no line holds: the flags,
 * the variant of the options, the Next pill's mark and tone, and the start and the selected row
 * when no language of this build is picked.
 */
class LanguageScreenTest {
    @Test
    fun bothPagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(ScreenId.LANG, ScreenId.LANG_SET)
        println("lang, langSet: $lines fixture lines equal")
    }

    /**
     * Each language is one line (KE-105): the native name as the title, and for every language
     * but the picked one its name in the app language as one sub, which stands on the title's
     * line. A row is 72 px.
     */
    @Test
    fun eachLanguageIsOneLine() {
        val lines = ScreenFixtures.lines(Lang("en"))
            .filter { it.screen == ScreenId.LANG || it.screen == ScreenId.LANG_SET }
        assertTrue(lines.isNotEmpty())
        lines.forEach { line ->
            val ctx = HomeFieldChecks.measuredByLength(line.ctx())
            val frame = Screens.screen(line.route).build(ctx)
            ROWS.map { frame.element("L$it") as Option }.forEach { option ->
                val where = "${line.where}: ${option.id.id}"
                assertEquals(where, 1, option.title.size)
                assertEquals(where, if (option.selected) 0 else 1, option.sub.size)
                assertEquals(where, 72.0, option.rect.h, 0.0)
            }
        }
    }

    /**
     * `lang` scrolls since it lists seven languages (KE-205): its help is the last of the content
     * and scrolls with it, at full width, and the switch has no On / Off word (KE-105).
     */
    @Test
    fun langScrollsWithItsHelpAtTheEnd() {
        val lines = ScreenFixtures.lines(Lang("en")).filter { it.screen == ScreenId.LANG }
        assertTrue(lines.isNotEmpty())
        lines.forEach { line ->
            val ctx = HomeFieldChecks.measuredByLength(line.ctx())
            val frame = Screens.screen(line.route).build(ctx)
            assertTrue(line.where, frame.contentHeight > Dims.SCREEN_H && frame.blursEdges)
            assertEquals(line.where, "", (frame.element("sEn") as SwitchBox).toggleWord)
            val help = frame.element("sEnH")
            assertFalse(line.where, help.fixed)
            val last = frame.elements.filter { !it.fixed }.maxOf { it.rect.y + it.rect.h }
            assertEquals(line.where, last, help.rect.y + help.rect.h, 0.0)
            assertEquals(line.where, StopId("L${ROWS.last}"), frame.endStop)
        }
    }

    @Test
    fun theOptionsAreLanguagesWithTheirFlags() =
        eachLine(ScreenId.LANG, ScreenId.LANG_SET) { _, frame ->
            val options = ROWS.map { frame.element("L$it") as Option }
            assertTrue(options.all { it.variant == OptionVariant.LANGUAGE })
            assertEquals(LanguageTableGen.rows.map { it.flagSlot.ref() }, options.map { it.flag })
            assertEquals("flag_en", options.first().flag?.name)
        }

    @Test
    fun langHasNoBackPillAndItsNextGoesOnWithAnArrow() = eachLine(ScreenId.LANG) { _, frame ->
        assertNull(frame.elements.firstOrNull { it.id.id == "back" })
        assertNull(frame.onBack)
        frame.assertNext(MarkIds.NEXT)
    }

    /**
     * The start is the selected row, the app language in effect: the picked one when this build
     * has it, else the Karoo's, else English. No fixture line holds any of these three cases.
     */
    @Test
    fun theStartIsTheLanguageInEffect() = listOf("lang__fresh", "langSet__fresh").forEach { id ->
        // A fresh install on a German Karoo: no language picked yet.
        val german = ScreenFixtures.line(Lang("de"), id)
        assertStartsOnTheSelectedRow("L1", german.ctx(FakeEditor(german.withLanguage(null))))
        // A language a later build stored, which this one does not have: not in effect.
        assertStartsOnTheSelectedRow("L1", german.ctx(FakeEditor(german.withLanguage(Lang("es")))))
        // A fresh install on a Karoo in none of the app's languages: English, as the app builds it.
        val english = ScreenFixtures.line(Lang("en"), id)
        val ctx = english.ctx(FakeEditor(english.withLanguage(null)))
        assertStartsOnTheSelectedRow("L0", ctx.with(env = ctx.env.copy(systemLang = null)))
    }

    /**
     * Next and Skip setup on `lang` keep what is in effect as the rider's own while nothing is
     * stored (KE-112): the language, a Polish Karoo's or the one its time zone gave, and Field
     * names in English, on for a Karoo in English. Then a trip abroad or a new Karoo language
     * changes neither. What is stored is never changed, even a language this build lacks.
     */
    @Test
    fun nextAndSkipKeepTheLanguageInEffect() = listOf("next", "skip").forEach { way ->
        val polish = ScreenFixtures.line(Lang("pl"), "lang__fresh")
        val pl = Lang("pl")
        val es = Lang("es")
        // Stored language and switch, the Karoo in English, then what is stored after the press.
        val cases = listOf(
            Case(null, null, karooEnglish = true, keptLang = pl, keptEnglish = true),
            Case(null, null, karooEnglish = false, keptLang = pl, keptEnglish = false),
            Case(es, false, karooEnglish = true, keptLang = es, keptEnglish = false),
            Case(pl, true, karooEnglish = false, keptLang = pl, keptEnglish = true),
        )
        for (case in cases) {
            val editor = FakeEditor(polish.stored(case.language, case.english))
            val ctx = polish.measured(editor, case.karooEnglish)
            LanguageScreen.build(ctx).stops.single { it.id == StopId(way) }.press(ctx)
            assertEquals("$way, $case", case.keptLang, editor.ui.app.language)
            assertEquals("$way, $case", case.keptEnglish, editor.ui.app.fieldNamesEnglish)
        }
    }

    /**
     * Field names in English follows a Karoo in English while the rider has not switched it
     * (KE-112): a Polish app on such a Karoo shows it On, on a Polish Karoo Off. One flip stores
     * the other state, and from then on the stored choice holds.
     */
    @Test
    fun theSwitchFollowsAKarooInEnglishUntilFlipped() =
        listOf("lang__fresh", "langSet__fresh").forEach { id ->
            val polish = ScreenFixtures.line(Lang("pl"), id)
            val editor = FakeEditor(polish.stored(null, null))
            fun on(karooEnglish: Boolean) =
                (LanguageScreen.build(polish.measured(editor, karooEnglish)).element("sEn")
                    as SwitchBox).on
            assertFalse(id, on(karooEnglish = false))
            assertTrue(id, on(karooEnglish = true))

            val ctx = polish.measured(editor, karooEnglish = true)
            LanguageScreen.build(ctx).stops.single { it.id == StopId("sEn") }.press(ctx)
            assertEquals(id, false, editor.ui.app.fieldNamesEnglish)
            assertFalse(id, on(karooEnglish = true))
            assertFalse(id, on(karooEnglish = false))
        }

    private companion object {
        /** The languages' rows. */
        val ROWS = LanguageTableGen.rows.indices
    }

    private data class Case(
        val language: Lang?,
        val english: Boolean?,
        val karooEnglish: Boolean,
        val keptLang: Lang,
        val keptEnglish: Boolean,
    )

    private fun ScreenLine.stored(language: Lang?, english: Boolean?) =
        ui.copy(app = ui.app.copy(language = language, fieldNamesEnglish = english))

    /** This line's context on [editor], widths by length: the fixtures measure only their texts. */
    private fun ScreenLine.measured(editor: FakeEditor, karooEnglish: Boolean): BuildCtx {
        val ctx = HomeFieldChecks.measuredByLength(ctx(editor))
        return ctx.with(env = ctx.env.copy(karooEnglish = karooEnglish))
    }

    /**
     * `lang` has no back action of its own: in the first run, its stack's only entry, ◀ leaves
     * Doppio; opened again from Settings › Developer, ◀ goes back there.
     */
    @Test
    fun backOnLangLeavesTheFirstRunAndReturnsToDeveloper() {
        val editor = FakeEditor(ScreenFixtures.line(Lang("en"), "lang__fresh").ui)
        val ctx = { entry: Entry, root: Boolean ->
            val route = entry.route as Route
            ScreenFixtures.line(Lang("en"), route, "fresh").ctx(editor, route, entry.view, root)
        }
        // `developer` is another package's page: its fixture line stands in for it.
        val developerRoute = Route(ScreenId.DEVELOPER)
        val developer = FixtureScreen(ScreenFixtures.line(Lang("en"), developerRoute, "fresh"))
        val engine = ShellEngine(
            ScreenRegistry<BuildCtx> { route ->
                if (route == developerRoute) developer else SetupScreens.screen(route)
            },
        )
        val back = ShellEvent.Press(Key.BACK)

        val alone = engine.reduce(ShellState(listOf(Entry(Route(ScreenId.LANG)))), back, ctx)
        assertTrue(Effect.Leave in alone.effects)

        val again = ShellState(listOf(Entry(developerRoute), Entry(Route(ScreenId.LANG))))
        val popped = engine.reduce(again, back, ctx)
        assertTrue(popped.effects.none { it is Effect.Leave })
        assertEquals(listOf(developerRoute), popped.state.stack.map { it.route })
        assertEquals(ScreenId.DEVELOPER.id, popped.frame.screen.id)
    }

    /** Field names in English, greyed while the language is English: a tap says why. */
    @Test
    fun theGreyedSwitchWalkPassesOverTheRealScreen() {
        assertEquals(RecordPlan.LANGS.size, replayWalks("greyed_language_switch"))
    }

    private fun ScreenLine.withLanguage(language: Lang?) =
        ui.copy(app = ui.app.copy(language = language))

    private fun assertStartsOnTheSelectedRow(row: String, ctx: BuildCtx) {
        val frame = LanguageScreen.build(ctx)
        assertEquals(StopId(row), frame.start)
        val selected = frame.elements.filterIsInstance<Option>().filter { it.selected }
        assertEquals(listOf(row), selected.map { it.id.id })
        assertNull(frame.stops.single { it.id.id == row }.pill)
    }
}

// What the screen tests of this package share.

/**
 * Builds the screen of every fixture line of [screens] and runs [check] on it. A failure in the
 * build (a width the fixture never measured, say) or in [check] names its line.
 */
internal fun eachLine(
    vararg screens: ScreenId,
    check: (ScreenLine, ScreenFrame<BuildCtx>) -> Unit,
) {
    val lines = ScreenFixtures.lines().filter { it.screen in screens }
    assertTrue("no fixture line of ${screens.map { it.id }}", lines.isNotEmpty())
    lines.forEach { line ->
        try {
            check(line, Screens.screen(line.route).build(line.ctx()))
        } catch (failed: Throwable) {
            throw AssertionError("${line.where}: ${failed.message ?: failed}", failed)
        }
    }
}

internal fun ScreenFrame<BuildCtx>.element(id: String): Element =
    elements.firstOrNull { it.id.id == id } ?: throw AssertionError("$id is not on ${this.id}")

/** The static Next pill of a first-run page: [mark], in the routine action's tone. */
internal fun ScreenFrame<BuildCtx>.assertNext(mark: MarkId) {
    val next = element("next") as Pill
    assertEquals(PillSide.ACTION, next.side)
    assertTrue(next.isStatic)
    assertEquals(mark, next.icon)
    assertEquals(PillTone.ACTION, next.tone)
}

/** [this] context with another [env], [fieldProbe] or [voices]: what no fixture line holds. */
internal fun BuildCtx.with(
    env: Env = this.env,
    fieldProbe: FieldProbe = this.fieldProbe,
    voices: Voices? = this.voices,
) = BuildCtx(
    ui = ui, route = route, view = view, t = t, valueNames = valueNames, names = names,
    measure = measure, fieldProbe = fieldProbe, catalogue = catalogue, env = env,
    root = root, editor = editor, texts = texts, voices = voices,
)

/**
 * The setup's screens of this package and nothing else: a page outside them is no page of theirs,
 * and a walk or a back step that reaches one fails here.
 */
internal val SetupScreens = ScreenRegistry<BuildCtx> { route ->
    when (val screen = (route as Route).screen) {
        ScreenId.LANG, ScreenId.LANG_SET -> LanguageScreen
        ScreenId.NIGHT -> NightScreen
        ScreenId.VOICE -> VoiceScreen
        ScreenId.TINT, ScreenId.COLOUR -> ColourScreen
        ScreenId.SETUP2 -> LongNamesScreen
        ScreenId.SETUP1, ScreenId.PRESETS -> PresetsScreen
        ScreenId.SETUP_ZONES -> ZonesScreen
        else -> throw AssertionError("${screen.id} is not a screen of this package")
    }
}

/**
 * Replays the walk [name] in every language through the engine over the real screens of this
 * package ([SetupScreens]): after every event the screen, focus, ring, scroll, pill, tabs and what
 * was said are the recorded ones. Returns how many walks ran.
 */
internal fun replayWalks(name: String): Int {
    val walks = ScreenFixtures.walks.filter { it.name == name }
    assertTrue("no walk $name", walks.isNotEmpty())
    walks.forEach { walk ->
        val fixture = FixtureWalk(walk)
        val engine = ShellEngine(SetupScreens)
        var state = fixture.start
        walk.steps.forEachIndexed { i, step ->
            fixture.step = i
            val reduced = engine.reduce(state, step.event, fixture::ctx)
            assertEquals("${walk.where}, step ${i + 1}", step.frame, fixture.frameOf(reduced))
            state = reduced.state
        }
    }
    return walks.size
}

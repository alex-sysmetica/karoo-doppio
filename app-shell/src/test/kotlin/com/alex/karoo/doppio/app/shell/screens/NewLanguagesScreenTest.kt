package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two new languages (KE-205), the page after an update that nothing opens yet: against its
 * fixture lines; what its rows say, before a pick and after one; what a pick stores; and where
 * its static pill goes.
 */
class NewLanguagesScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.LANG_NEW)
        println("langNew: $lines fixture lines equal")
    }

    /** The rider's own language, which is ticked and has the focus, then the two new ones. */
    @Test
    fun theRowsAreTheLanguageTheRiderHasAndTheNewOnes() {
        for (def in LanguageTableGen.rows.filter { it.id !in NewLanguagesScreen.NEW }) {
            val (frame, _) = page(def.id)
            assertEquals(listOf("had") + ROWS + "next", frame.stops.map { it.id.id })
            assertEquals(StopId("had"), frame.start)
            val had = frame.row("had")
            assertEquals(listOf(def.nativeName), had.title)
            assertTrue(had.selected)
            assertNull(frame.stop("had").pill)
            assertEquals(listOf("Français", "Italiano"), ROWS.map { frame.row(it).title.single() })
            assertTrue(ROWS.none { frame.row(it).selected })
            assertTrue(ROWS.all { frame.stop(it).pill == PillWord.SELECT })
        }
    }

    /** Next alone changes nothing, and goes on to the first page that is still to be asked. */
    @Test
    fun nextKeepsTheLanguageAndGoesOnToWhatIsStillToBeAsked() {
        val pages = mapOf(
            (false to false) to ScreenId.NIGHT_NEW,
            (false to true) to ScreenId.NIGHT_NEW,
            (true to false) to ScreenId.VOICE_NEW,
        )
        for ((asked, screen) in pages) {
            val (frame, ctx) = page(LangIds.EN, nightAsked = asked.first, voiceAsked = asked.second)
            val before = ctx.stored
            assertEquals(Outcome(go = Route(screen)), frame.stop("next").press(ctx))
            assertEquals(before, ctx.stored)
            val next = frame.element("next") as Pill
            assertEquals(MarkIds.NEXT, next.icon)
            assertEquals(PillTone.ACTION, next.tone)
        }
    }

    /** A rider who was asked both already goes Home from here. */
    @Test
    fun withNothingLeftToAskThePillGoesHome() {
        val (frame, ctx) = page(LangIds.EN, nightAsked = true, voiceAsked = true)
        assertEquals(Outcome(reset = Route(ScreenId.HOME)), frame.stop("next").press(ctx))
        val next = frame.element("next") as Pill
        assertEquals(MarkIds.HOME, next.icon)
        assertEquals(PillTone.ACCENT, next.tone)
    }

    /**
     * A pick applies at once and moves on to the pill. The way back stays first on the page,
     * whichever new language is picked after it.
     */
    @Test
    fun aPickAppliesAtOnceAndTheWayBackStays() {
        for (from in listOf(LangIds.EN, LangIds.UK)) {
            val view = ViewState(before = from.value)
            val (first, start) = page(from)
            assertEquals(Outcome(focus = NEXT, view = view), first.stop("new-fr").press(start))
            assertEquals(LangIds.FR, start.stored.app.language)

            val (french, ctx) = page(LangIds.FR, view = view)
            assertEquals(listOf("had") + ROWS + "next", french.stops.map { it.id.id })
            assertTrue(french.row("new-fr").selected)
            val name = LanguageTableGen.rows.single { it.id == from }.nativeName
            assertEquals(listOf(name), french.row("had").title)
            assertEquals(PillWord.SELECT, french.stop("had").pill)

            assertEquals(Outcome(focus = NEXT, view = view), french.stop("new-it").press(ctx))
            assertEquals(LangIds.IT, ctx.stored.app.language)
            assertEquals(Outcome(focus = NEXT, view = view), french.stop("had").press(ctx))
            assertEquals(from, ctx.stored.app.language)
        }
    }

    /** A rider who has one of them already sees the two alone. */
    @Test
    fun aNewLanguageIsNotOfferedTwice() {
        val (frame, _) = page(LangIds.IT)
        assertEquals(ROWS + "next", frame.stops.map { it.id.id })
        assertEquals(StopId("new-it"), frame.start)
        assertTrue(frame.row("new-it").selected)
    }

    @Test
    fun thePageStandsAlone() {
        val (frame, ctx) = page(LangIds.EN)
        assertEquals(listOf("New in ${ctx.env.versionName}"), (frame.element("step") as Text).lines)
        assertTrue(frame.elements.none { it is Dots || it is VersionLabel })
        assertTrue(frame.elements.none { it.id.id in setOf("skip", "back") })
        assertNull(frame.onBack)
    }

    /**
     * On the recorded widths, in every language and both voices: the heading and the line under
     * it take one line, the note two at most, and nothing scrolls.
     */
    @Test
    fun thePageFitsTheScreenInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            for (state in listOf("fresh", "mechanic")) {
                val line = ScreenFixtures.line(lang, "${ScreenId.LANG_NEW.id}__$state")
                val frame = NewLanguagesScreen.build(line.ctx())
                assertEquals(line.where, 1, (frame.element("h") as Text).lines.size)
                assertEquals(line.where, 1, (frame.element("desc") as Text).lines.size)
                assertTrue(line.where, (frame.element("note") as Text).lines.size <= 2)
                assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
            }
        }
    }

    /** The page for a rider in [lang], widths by length. */
    private fun page(
        lang: Lang,
        view: ViewState = ViewState(),
        nightAsked: Boolean = false,
        voiceAsked: Boolean = false,
    ): Pair<ScreenFrame<BuildCtx>, BuildCtx> {
        val line = ScreenFixtures.line(lang, "${ScreenId.LANG_NEW.id}__fresh")
        val state = line.ui.state.copy(nightAsked = nightAsked, voiceAsked = voiceAsked)
        val own = line.ctx(FakeEditor(line.ui.copy(state = state)), view = view)
        val ctx = HomeFieldChecks.measuredByLength(own, PX)
        return NewLanguagesScreen.build(ctx) to ctx
    }

    /** The records as the presses left them. */
    private val BuildCtx.stored get() = (editor as FakeEditor).ui

    private fun ScreenFrame<BuildCtx>.row(id: String) = element(id) as Option

    private fun ScreenFrame<BuildCtx>.stop(id: String) = stops.single { it.id == StopId(id) }

    private companion object {
        val ROWS = listOf("new-fr", "new-it")

        /** The width of a character: about the small text's on the Karoo. */
        const val PX = 9.0
    }
}

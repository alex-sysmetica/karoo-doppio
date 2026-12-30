package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How should Doppio talk? (KE-189): the setup's page, the one after an update and the one in
 * Settings against every fixture line of theirs; what each card says and stores; where each page
 * goes on to; and the row of Settings › Accessibility, which a language with one voice does not
 * have.
 */
class VoiceScreenTest {
    @Test
    fun thePagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(ScreenId.VOICE, ScreenId.VOICE_NEW, ScreenId.VOICE_SET)
        println("voice, voiceNew, voiceSet: $lines fixture lines equal")
    }

    /** Whichever voice the page itself is in, each card quotes its own. */
    @Test
    fun eachCardQuotesTheTextsOfItsVoice() {
        val voices = checkNotNull(StringTables.voices(EN))
        for (mechanic in listOf(false, true)) {
            for (screen in PAGES) {
                val (frame, _) = page(screen, mechanic = mechanic)
                for ((id, table) in listOf("cafe" to voices.cafe, "mechanic" to voices.mechanic)) {
                    val quoted = VoiceScreen.EXAMPLES.map { "“${table[it]}”" }
                    assertEquals(quoted, frame.card(id).examples.map { it.joinToString(" ") })
                }
                val differ = VoiceScreen.EXAMPLES.filter { voices.cafe[it] == voices.mechanic[it] }
                assertTrue("the same in both voices: $differ", differ.isEmpty())
            }
        }
    }

    /** One card is ticked, the focus starts on it, and it has no Select: it is picked already. */
    @Test
    fun theVoiceInUseIsTickedAndTheFocusStartsOnIt() {
        for (mechanic in listOf(false, true)) {
            for (screen in PAGES) {
                val (frame, _) = page(screen, mechanic = mechanic)
                val on = if (mechanic) "mechanic" else "cafe"
                val off = if (mechanic) "cafe" else "mechanic"
                assertTrue(frame.card(on).selected)
                assertFalse(frame.card(off).selected)
                assertEquals(StopId(on), frame.start)
                assertNull(frame.stop(on).pill)
                assertEquals(PillWord.SELECT, frame.stop(off).pill)
            }
        }
    }

    @Test
    fun aPickIsStoredAtOnceAndMovesOnToNext() {
        for (screen in listOf(ScreenId.VOICE, ScreenId.VOICE_NEW)) {
            val (frame, ctx) = page(screen)
            assertEquals(Outcome(focus = NEXT), frame.stop("mechanic").press(ctx))
            assertTrue(ctx.stored.app.mechanicTexts)
            assertEquals(Outcome(focus = NEXT), frame.stop("cafe").press(ctx))
            assertFalse(ctx.stored.app.mechanicTexts)
            assertFalse("a pick alone is no answer yet", ctx.stored.state.voiceAsked)
        }
    }

    /** In Settings the page stays on a pick, and the pick is the rider's answer too. */
    @Test
    fun aPickInSettingsStaysAndCountsAsAsked() {
        val (frame, ctx) = page(ScreenId.VOICE_SET)
        assertNull(frame.stop("mechanic").press(ctx))
        assertTrue(ctx.stored.app.mechanicTexts)
        assertTrue(ctx.stored.state.voiceAsked)
        assertTrue(frame.elements.none { it.id.id in setOf("next", "skip", "note") })
        assertEquals("HOW DOPPIO TALKS", frame.elements.filterIsInstance<TitleBar>().single().text)
    }

    @Test
    fun theSetupsPageGoesOnToTheCup() {
        val (frame, ctx) = page(ScreenId.VOICE)
        frame.assertNext(MarkIds.NEXT)
        assertEquals(Outcome(go = Route(ScreenId.SETUP1)), frame.stop("next").press(ctx))
        assertTrue(ctx.stored.state.voiceAsked)
    }

    /**
     * Alone, for a rider whose language got both voices later: an eyebrow with the version, no
     * Skip, no back pill, and Home.
     */
    @Test
    fun aRiderWhoWentThroughTheUpdateGoesHomeFromIt() {
        val (frame, ctx) = page(ScreenId.VOICE_NEW, "updated")
        assertEquals(listOf("New in ${ctx.env.versionName}"), (frame.element("step") as Text).lines)
        assertTrue(frame.elements.none { it is Dots || it is VersionLabel })
        assertTrue(frame.elements.none { it.id.id in setOf("skip", "back") })
        assertNull("◀ leaves Doppio, which asks again", frame.onBack)
        val next = frame.element("next") as Pill
        assertEquals(MarkIds.HOME, next.icon)
        assertEquals(PillTone.ACCENT, next.tone)
        assertEquals(Outcome(reset = Route(ScreenId.HOME)), frame.stop("next").press(ctx))
        assertTrue(ctx.stored.state.voiceAsked)
    }

    /**
     * The examples take as many lines in one card as in the other, on the recorded widths of every
     * language and in both voices (KE-214).
     */
    @Test
    fun theCardsAreInBalanceInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            for (screen in PAGES) for (state in listOf("fresh", "mechanic")) {
                val line = ScreenFixtures.line(lang, "${screen.id}__$state")
                val frame = VoiceScreen.build(line.ctx())
                val cards = listOf("cafe", "mechanic").map { id ->
                    frame.card(id).examples.map { it.size }
                }
                assertEquals(line.where, cards[0], cards[1])
            }
        }
    }

    /** A rider who knows 1.0.0 reads that both got better; a new one, and Settings, do not. */
    @Test
    fun onlyThePageAfterTheUpdateComparesWithTheFirstVersion() {
        fun desc(screen: ScreenId, state: String = "fresh") =
            (page(screen, state).first.element("desc") as Text).lines.joinToString(" ")
        assertEquals("Both read better than in version 1.0.0.", desc(ScreenId.VOICE_NEW))
        val same = "Same app, two ways of saying it."
        assertEquals(same, desc(ScreenId.VOICE))
        assertEquals(same, desc(ScreenId.VOICE_SET))
        assertEquals("alone, with a later version", same, desc(ScreenId.VOICE_NEW, "updated"))
    }

    /** Among the pages after the update it goes on to the languages, and back a page. */
    @Test
    fun amongThePagesAfterTheUpdateItGoesOn() {
        val line = ScreenFixtures.line(EN, "voiceNew__fresh")
        val editor = FakeEditor(line.ui)
        val ctx = HomeFieldChecks.measuredByLength(line.ctx(editor, root = false), PX)
        val frame = VoiceScreen.build(ctx)
        assertEquals(MarkIds.BACK, (frame.element("back") as Pill).icon)
        assertEquals(PillTone.ACTION, (frame.element("next") as Pill).tone)
        assertEquals(Outcome(go = Route(ScreenId.LANG_NEW)), frame.stop("next").press(ctx))
        assertTrue(ctx.stored.state.voiceAsked)
    }

    /**
     * Skip setup counts as asked where the setup has the page. In a language with one voice the
     * rider is asked once it has two.
     */
    @Test
    fun skippingTheSetupCountsAsAskedOnlyWhereThePageIs() {
        for (both in listOf(true, false)) {
            val ctx = ctx(ScreenId.LANG).let { if (both) it else it.with(voices = null) }
            Screens.screen(ctx.route).build(ctx).stop("skip").press(ctx)
            assertTrue(ctx.stored.state.introDone)
            assertEquals("both voices: $both", both, ctx.stored.state.voiceAsked)
        }
    }

    /** The cards stand as the presets' do, as high as each other, and nothing scrolls. */
    @Test
    fun theCardsStandSideBySideAndThePageFitsTheScreen() {
        for (screen in PAGES) {
            for (px in listOf(8.0, 11.0)) {
                val line = ScreenFixtures.line(EN, "${screen.id}__fresh")
                val frame = VoiceScreen.build(HomeFieldChecks.measuredByLength(line.ctx(), px))
                val cards = listOf(frame.card("cafe"), frame.card("mechanic"))
                assertEquals(listOf(12.0, 244.0), cards.map { it.rect.x })
                assertTrue(cards.all { it.rect.w == 224.0 })
                assertEquals(cards[0].rect.h, cards[1].rect.h, 0.0)
                val last = frame.elements.firstOrNull { it.id.id == "note" } ?: cards[0]
                assertTrue("$px px", last.rect.y + last.rect.h <= Dims.BOTTOM)
                assertEquals(Dims.SCREEN_H, frame.contentHeight)
            }
        }
    }

    /**
     * The same with each language's own texts and their recorded widths, in either voice: an
     * example and the note under the cards take two lines at most (KE-193).
     */
    @Test
    fun thePageFitsTheScreenInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            for (screen in PAGES) {
                for (state in listOf("fresh", "mechanic")) {
                    val line = ScreenFixtures.line(lang, "${screen.id}__$state")
                    val frame = VoiceScreen.build(line.ctx())
                    val texts = listOf("cafe", "mechanic").flatMap { frame.card(it).examples } +
                        frame.elements.filter { it.id.id == "note" }.map { (it as Text).lines }
                    texts.forEach { assertTrue("${line.where}: $it", it.size <= 2) }
                    assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
                }
            }
        }
    }

    /** The first row of Accessibility names the voice in use and opens the page. */
    @Test
    fun theRowIsFirstOnAccessibilityInALanguageWithBothVoicesOnly() {
        for ((mechanic, name) in listOf(false to "Barista", true to "Mechanic")) {
            val ctx = ctx(ScreenId.ACCESSIBILITY, mechanic = mechanic)
            val frame = AccessibilityScreen.build(ctx)
            assertEquals("rVoice", frame.stops.first().id.id)
            val row = frame.element("rVoice") as Row
            assertEquals(RowKind.NAV, row.kind)
            assertEquals(listOf(name), row.sub)
            assertEquals(Outcome(go = Route(ScreenId.VOICE_SET)), frame.stops.first().press(ctx))
        }
        val one = AccessibilityScreen.build(ctx(ScreenId.ACCESSIBILITY).with(voices = null))
        assertTrue(one.stops.none { it.id.id == "rVoice" })
    }

    /** Every page builds in a language with one voice too, as the debug starts can open it. */
    @Test
    fun aLanguageWithOneVoiceStillBuildsThePage() {
        for (screen in PAGES) {
            val ctx = ctx(screen).with(voices = null)
            val frame = VoiceScreen.build(ctx)
            assertEquals(frame.card("cafe").examples, frame.card("mechanic").examples)
        }
    }

    private fun page(
        screen: ScreenId,
        state: String = "fresh",
        mechanic: Boolean = false,
    ): Pair<ScreenFrame<BuildCtx>, BuildCtx> {
        val ctx = ctx(screen, state, mechanic)
        return VoiceScreen.build(ctx) to ctx
    }

    /** The context of [state] on [screen] in English, widths by length. */
    private fun ctx(
        screen: ScreenId, state: String = "fresh", mechanic: Boolean = false,
    ): BuildCtx {
        val line = ScreenFixtures.line(EN, "${screen.id}__$state")
        val editor = FakeEditor(line.ui.copy(app = line.ui.app.copy(mechanicTexts = mechanic)))
        return HomeFieldChecks.measuredByLength(line.ctx(editor), PX)
    }

    /** The records as the presses left them. */
    private val BuildCtx.stored get() = (editor as FakeEditor).ui

    private fun ScreenFrame<BuildCtx>.card(id: String) = element(id) as PictureCard

    private fun ScreenFrame<BuildCtx>.stop(id: String) = stops.single { it.id == StopId(id) }

    private companion object {
        val EN = Lang("en")

        /** The width of a character: about the small text's on the Karoo. */
        const val PX = 9.0

        val PAGES = listOf(ScreenId.VOICE, ScreenId.VOICE_NEW, ScreenId.VOICE_SET)
    }
}

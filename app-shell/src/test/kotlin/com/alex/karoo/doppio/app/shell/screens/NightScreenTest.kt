package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightIdle
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.NightGeometry
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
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
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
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
 * Light or dark app? (KE-176): the setup's page, the one after an update and the one in Settings
 * against every fixture line of theirs; the three cards and the strip that Automatic opens while
 * it is picked; what a pick stores; and where each page goes on to.
 */
class NightScreenTest {
    @Test
    fun thePagesEqualTheirFixtureLines() {
        val lines = ScreenParity.check(ScreenId.NIGHT, ScreenId.NIGHT_NEW, ScreenId.NIGHT_SET)
        println("night, nightNew, nightSet: $lines fixture lines equal")
    }

    /** The one in use is ticked, the focus starts on it, and it has no Select. */
    @Test
    fun theWayInUseIsTickedAndTheFocusStartsOnIt() {
        for (screen in PAGES) {
            for (mode in NightMode.entries) {
                val (frame, _) = page(screen, mode)
                assertEquals(CARDS.values.toList(), frame.cards().map { it.id.id })
                val on = CARDS.getValue(mode)
                assertEquals(listOf(on), frame.cards().filter { it.selected }.map { it.id.id })
                assertEquals(StopId(on), frame.start)
                for (id in CARDS.values) {
                    val pill = if (id == on) null else PillWord.SELECT
                    assertEquals(id, pill, frame.stop(id).pill)
                }
            }
        }
    }

    /** Only Automatic asks what to do without a ride, and only while it is picked. */
    @Test
    fun automaticOpensItsStripWhileItIsPicked() {
        for (screen in PAGES) {
            val (open, _) = page(screen, NightMode.AUTO)
            val card = open.cards().first()
            assertEquals(listOf("When no ride is active"), card.label)
            val strip = open.elements.filterIsInstance<Segmented>().single()
            assertEquals(listOf("Dark at night", "Always light", "Always dark"), strip.options)
            assertEquals("after sunset for a new rider", 0, strip.selected)
            assertEquals(NightGeometry.strip(card.rect, 1), strip.rect)
            assertTrue(strip.rect.y + strip.rect.h < card.rect.y + card.rect.h)
            val after = open.elements.indexOf(strip) > open.elements.indexOf(card)
            assertTrue("a tap on the strip is the strip's, not the card's", after)
            for (mode in listOf(NightMode.LIGHT, NightMode.DARK)) {
                val (shut, _) = page(screen, mode)
                assertTrue(shut.elements.none { it is Segmented })
                assertTrue(shut.cards().all { it.rect.h == NightGeometry.CLOSED_H })
                assertTrue(shut.cards().all { it.label.isEmpty() })
            }
        }
    }

    /** ● goes into the strip, to the option in use, and ● on another stores it. */
    @Test
    fun theStripStoresWhatTheAppDoesWithoutARide() {
        for (screen in PAGES) {
            val (frame, ctx) = page(screen)
            assertEquals(Outcome(focus = StopId("idle-0")), frame.stop("idle").press(ctx))
            for ((k, idle) in NightIdle.entries.withIndex()) {
                assertNull(frame.stop("idle-$k").press(ctx))
                assertEquals(idle, ctx.stored.app.nightIdle)
                assertEquals("Automatic stays", NightMode.AUTO, ctx.stored.app.nightMode)
            }
        }
    }

    /** What the strip had is kept while another way is picked, for the way back. */
    @Test
    fun aPickIsStoredAtOnceAndTheStripsIsKept() {
        for (screen in listOf(ScreenId.NIGHT, ScreenId.NIGHT_NEW)) {
            val (frame, ctx) = page(screen)
            frame.stop("idle-2").press(ctx)
            assertEquals(Outcome(focus = NEXT), frame.stop("dark").press(ctx))
            assertEquals(NightMode.DARK, ctx.stored.app.nightMode)
            assertEquals(Outcome(focus = NEXT), frame.stop("light").press(ctx))
            assertEquals(NightMode.LIGHT, ctx.stored.app.nightMode)
            assertEquals(NightIdle.DARK, ctx.stored.app.nightIdle)
            assertFalse("a pick alone is no answer yet", ctx.stored.state.nightAsked)
        }
    }

    /** A pick of Automatic opens the strip under it, so the focus waits; ● once more goes on. */
    @Test
    fun aPickOfAutomaticStaysAndItsSecondOneGoesOn() {
        for (screen in listOf(ScreenId.NIGHT, ScreenId.NIGHT_NEW)) {
            val (dark, ctx) = page(screen, NightMode.DARK)
            assertNull(dark.stop("auto").press(ctx))
            assertEquals(NightMode.AUTO, ctx.stored.app.nightMode)
            val (auto, again) = page(screen)
            assertEquals(Outcome(focus = NEXT), auto.stop("auto").press(again))
        }
    }

    /** In Settings the page stays on a pick, and the pick is the rider's answer too. */
    @Test
    fun aPickInSettingsStaysAndCountsAsAsked() {
        for (id in CARDS.values + "idle-1") {
            val (frame, ctx) = page(ScreenId.NIGHT_SET)
            assertNull(frame.stop(id).press(ctx))
            assertTrue(ctx.stored.state.nightAsked)
            assertTrue(frame.elements.none { it.id.id in setOf("next", "skip", "desc") })
            val bar = frame.elements.filterIsInstance<TitleBar>().single()
            assertEquals("LIGHT OR DARK APP", bar.text)
        }
    }

    @Test
    fun theSetupsPageGoesOnToTheVoiceOrTheCup() {
        for (both in listOf(true, false)) {
            val ctx = ctx(ScreenId.NIGHT).let { if (both) it else it.with(voices = null) }
            val frame = NightScreen.build(ctx)
            frame.assertNext(MarkIds.NEXT)
            val on = if (both) ScreenId.VOICE else ScreenId.SETUP1
            assertEquals(Outcome(go = Route(on)), frame.stop("next").press(ctx))
            assertTrue(ctx.stored.state.nightAsked)
        }
    }

    /**
     * No dots, no Skip, no back pill: an eyebrow with the version. Next goes on to How should
     * Doppio talk? while that is to be asked, else the pill is Home's.
     */
    @Test
    fun thePageAfterAnUpdateStandsAloneAndGoesOn() {
        for (asked in listOf(false, true)) {
            val ctx = ctx(ScreenId.NIGHT_NEW) {
                it.copy(state = it.state.copy(introDone = true, voiceAsked = asked))
            }
            val frame = NightScreen.build(ctx)
            val eyebrow = frame.element("step") as Text
            assertEquals(listOf("New in ${ctx.env.versionName}"), eyebrow.lines)
            assertTrue(frame.elements.none { it is Dots || it is VersionLabel })
            assertTrue(frame.elements.none { it.id.id in setOf("skip", "back") })
            assertNull("◀ leaves Doppio, which asks again", frame.onBack)
            val next = frame.element("next") as Pill
            assertEquals(if (asked) MarkIds.HOME else MarkIds.NEXT, next.icon)
            assertEquals(if (asked) PillTone.ACCENT else PillTone.ACTION, next.tone)
            val on = if (asked) {
                Outcome(reset = Route(ScreenId.HOME))
            } else {
                Outcome(go = Route(ScreenId.VOICE_NEW))
            }
            assertEquals(on, frame.stop("next").press(ctx))
            assertTrue(ctx.stored.state.nightAsked)
        }
    }

    /** After Two new languages the page has that one under it, so it has a back pill (KE-205). */
    @Test
    fun afterTheNewLanguagesItGoesBackToThem() {
        val line = ScreenFixtures.line(Lang("en"), "${ScreenId.NIGHT_NEW.id}__fresh")
        val own = line.ctx(FakeEditor(line.ui), root = false)
        val frame = NightScreen.build(HomeFieldChecks.measuredByLength(own, PX))
        assertEquals(MarkIds.BACK, (frame.element("back") as Pill).icon)
        assertTrue(frame.elements.none { it.id.id == "skip" })
    }

    /** Skip setup counts as asked: the setup has the page in every language. */
    @Test
    fun skippingTheSetupCountsAsAsked() {
        val ctx = ctx(ScreenId.LANG)
        Screens.screen(ctx.route).build(ctx).stop("skip").press(ctx)
        assertTrue(ctx.stored.state.nightAsked)
        assertEquals(NightMode.AUTO, ctx.stored.app.nightMode)
    }

    /** The cards stand one under the other, over the pills, and nothing scrolls. */
    @Test
    fun theCardsStandInAColumnAndThePageFitsTheScreen() {
        for (screen in PAGES) {
            for (mode in NightMode.entries) {
                val (frame, _) = page(screen, mode)
                val cards = frame.cards()
                assertTrue(cards.all { it.rect.x == 12.0 && it.rect.w == 456.0 })
                cards.zipWithNext { a, b -> assertEquals(a.rect.y + a.rect.h + 8, b.rect.y, 0.0) }
                assertTrue(cards.last().rect.let { it.y + it.h } <= Dims.BOTTOM)
                assertEquals(Dims.SCREEN_H, frame.contentHeight)
            }
        }
    }

    /** The same with each language's own texts and their recorded widths, each on one line. */
    @Test
    fun everyTextTakesOneLineInEveryLanguage() {
        for (lang in ScreenFixtures.langs) {
            for (screen in PAGES) {
                for (state in listOf("fresh", "mechanic", "night")) {
                    val line = ScreenFixtures.line(lang, "${screen.id}__$state")
                    val frame = NightScreen.build(line.ctx())
                    val texts = frame.cards().flatMap { listOf(it.name, it.line, it.label) } +
                        frame.elements.filterIsInstance<Text>().map { it.lines }
                    texts.forEach { assertTrue("${line.where}: $it", it.size <= 1) }
                    assertEquals(line.where, Dims.SCREEN_H, frame.contentHeight)
                }
            }
        }
    }

    private fun page(
        screen: ScreenId,
        mode: NightMode = NightMode.AUTO,
    ): Pair<ScreenFrame<BuildCtx>, BuildCtx> {
        val ctx = ctx(screen) { it.copy(app = it.app.copy(nightMode = mode)) }
        return NightScreen.build(ctx) to ctx
    }

    /** A fresh install's context on [screen] in English after [change], widths by length. */
    private fun ctx(screen: ScreenId, change: (UiState) -> UiState = { it }): BuildCtx {
        val line = ScreenFixtures.line(EN, "${screen.id}__fresh")
        return HomeFieldChecks.measuredByLength(line.ctx(FakeEditor(change(line.ui))), PX)
    }

    /** The records as the presses left them. */
    private val BuildCtx.stored get() = (editor as FakeEditor).ui

    private fun ScreenFrame<BuildCtx>.cards() = elements.filterIsInstance<NightCard>()

    private fun ScreenFrame<BuildCtx>.stop(id: String) = stops.single { it.id == StopId(id) }

    private companion object {
        val EN = Lang("en")

        /** The width of a character: about the small text's on the Karoo. */
        const val PX = 9.0

        val PAGES = listOf(ScreenId.NIGHT, ScreenId.NIGHT_NEW, ScreenId.NIGHT_SET)

        val CARDS = mapOf(
            NightMode.AUTO to "auto",
            NightMode.LIGHT to "light",
            NightMode.DARK to "dark",
        )
    }
}

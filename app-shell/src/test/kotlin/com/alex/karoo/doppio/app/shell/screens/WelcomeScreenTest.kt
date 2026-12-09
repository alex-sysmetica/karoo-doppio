package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.FixtureWalk
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.Walk
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.engine.ShellEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `welcome` against its fixture lines, at and below the root of the stack, and the key walks
 * that pass the introduction, replayed over the real screens of this package.
 */
class WelcomeScreenTest {
    @Test
    fun everyLineOfWelcomeIsTheDesignsPage() {
        val lines = ScreenParity.check(ScreenId.WELCOME)
        assertExportedStates(ScreenId.WELCOME, "fresh", "arrows_on", "text_on", "intro_again")
        println("welcome: $lines fixture lines equal")
    }

    /** No line holds a `welcome` below the root: the design opens it there only from Settings. */
    @Test
    fun welcomeHasThePillBackAtTheRootAndBelowIt() {
        // Owner, 2026-12-07 (KE-95): the pill also at the root, where it and ◀ close Doppio.
        welcomeLines().forEach { line ->
            val atRoot = WelcomeScreen.build(line.ctx(root = true))
            assertEquals(line.where, 1, atRoot.elements.count { it.id.id == "back" })
            assertNull(line.where, atRoot.onBack)
            // Owner, 2026-12-08: at the root the pill closes Doppio: the exit mark, else Back.
            val rootPill = atRoot.elements.single { it.id.id == "back" } as Pill
            assertEquals(line.where, MarkIds.EXIT, rootPill.icon)

            val ctx = line.ctx(root = false)
            val below = WelcomeScreen.build(ctx)
            val back = below.elements.single { it.id.id == "back" } as Pill
            val word = ctx.t[StringIds.BACK]
            assertEquals(line.where, PillSide.BACK, back.side)
            assertEquals(line.where, MarkIds.BACK, back.icon)
            assertEquals(line.where, word, back.word)
            assertEquals(line.where, Spoken(word, null, SpokenRole.BUTTON), back.spoken)
            assertEquals(line.where, ctx.buttonText, back.showWord)
            assertNull(line.where, below.onBack)
            assertEquals(line.where, atRoot.stops.map { it.id }, below.stops.map { it.id })
        }
    }

    /**
     * The props float while page motion may move, and stand still once the rider turns Reduce
     * animation on; Static Home image is Home's alone (owner, 2026-12-07, KE-94).
     */
    @Test
    fun thePropsStandStillWithReduceAnimationOn() {
        welcomeLines().forEach { line ->
            val ctx = line.ctx()
            assertEquals(line.where, ctx.env.animate, picture(WelcomeScreen.build(ctx)).animated)
            val still = line.ui.copy(app = line.ui.app.copy(reduceAnimation = true))
            val off = WelcomeScreen.build(line.ctx(FakeEditor(still)))
            assertFalse(line.where, picture(off).animated)
            val homeStill = line.ui.copy(app = line.ui.app.copy(animateExamples = false))
            val on = WelcomeScreen.build(line.ctx(FakeEditor(homeStill)))
            assertEquals(line.where, ctx.env.animate, picture(on).animated)
        }
    }

    /**
     * No focus ring on Welcome, as on the Karoo's own pages whose only stops are pills: ● still
     * rolls, ◀ still closes (owner, 2026-12-08, KE-107).
     */
    @Test
    fun welcomeNeverShowsTheRing() {
        // Measured by length: the ring needs no text width.
        welcomeLines().forEach { line ->
            val ctx = HomeFieldChecks.measuredByLength(line.ctx())
            assertFalse(line.where, WelcomeScreen.build(ctx).showsRing)
        }
        val intro1 = ScreenFixtures.line(Lang("en"), "intro1__fresh").ctx()
        assertTrue(
            "the other first-run pages keep it",
            Intro1Screen.build(HomeFieldChecks.measuredByLength(intro1)).showsRing,
        )
    }

    /** What no line holds: the mark of Let's roll. Its tone, the picture's ground, is compared. */
    @Test
    fun letsRollIsAnArrowOnThePicturesGround() {
        welcomeLines().forEach { line ->
            val next = WelcomeScreen.build(line.ctx()).elements.single { it.id.id == "next" }
            next as Pill
            assertEquals(line.where, MarkIds.NEXT, next.icon)
            assertEquals(line.where, PillTone.PICTURE, next.tone)
        }
    }

    /**
     * The walks that pass the introduction, `done` or `howto`, each step as recorded, with this
     * package's seven screens real and the other pages as the fixture draws them. No walk stays
     * on these seven screens alone: the first-run walks go on to the language.
     */
    @Test
    fun theWalksThatPassTheseScreensKeepTheirRecordedSteps() {
        val walks = ScreenFixtures.walks.filter(::passesThisPackage)
        assertTrue("no walk passes the introduction", walks.isNotEmpty())
        val differences = walks.mapNotNull(::replay)
        assertTrue(
            "${differences.size} walk(s) differ:\n" + differences.joinToString("\n"),
            differences.isEmpty(),
        )
        println(
            "welcome: ${walks.size} walks over the real screens " +
                "(${walks.map { it.name }.distinct().joinToString()}), " +
                "${walks.sumOf { it.steps.size }} steps",
        )
    }

    private fun picture(frame: ScreenFrame<BuildCtx>) =
        frame.elements.single { it.id.id == "ill" } as Picture

    private fun welcomeLines() = ScreenFixtures.lines().filter { it.screen == ScreenId.WELCOME }
        .also { assertTrue("no line of welcome", it.isNotEmpty()) }

    private fun passesThisPackage(walk: Walk): Boolean =
        walk.route.screen in PACKAGE ||
            walk.steps.any { step -> step.frame?.screen?.let { it in PACKAGE } == true }

    /** The first step of [walk] that differs, `null` when every step is the recorded one. */
    private fun replay(walk: Walk): String? {
        val fixture = FixtureWalk(walk)
        val registry = ScreenRegistry<BuildCtx> { route ->
            if ((route as Route).screen in PACKAGE) Screens.screen(route) else fixture.screen(route)
        }
        val engine = ShellEngine(registry)
        var state = fixture.start
        walk.steps.forEachIndexed { i, step ->
            fixture.step = i
            val reduced = engine.reduce(state, step.event, fixture::ctx)
            val got = fixture.frameOf(reduced)
            if (got != step.frame) {
                return "${walk.where}, step ${i + 1} (${step.event}): expected ${step.frame}, " +
                    "got $got"
            }
            state = reduced.state
        }
        return null
    }

    private companion object {
        /** The screens of this package. */
        val PACKAGE = setOf(
            ScreenId.WELCOME, ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4,
            ScreenId.DONE, ScreenId.HOWTO,
        )
    }
}

/**
 * Fails unless each language holds a line of [screen] in every one of [states]: a state a test
 * relies on as proof stays among the lines it compares, whatever a new export holds.
 */
internal fun assertExportedStates(screen: ScreenId, vararg states: String) {
    ScreenFixtures.langs.forEach { lang ->
        val held = ScreenFixtures.lines(lang).filter { it.screen == screen }.map { it.state }
        val missing = states.filterNot { it in held }
        assertTrue("${screen.id} · ${lang.value} has no line in $missing", missing.isEmpty())
    }
}

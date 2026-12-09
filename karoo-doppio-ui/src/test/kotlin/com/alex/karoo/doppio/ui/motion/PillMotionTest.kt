package com.alex.karoo.doppio.ui.motion

import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.blocks.IntroSkip
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.introPage
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.engine.PillSpec
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.TestUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pills' motion, slot by slot (owner, 2026-12-08, KE-102): a pill that was not on screen
 * comes in from its edge, one that stays never comes in again and moves or cross-fades at its
 * own size, one that goes goes out the way it came, and a frame in the middle of a motion goes on
 * from what is drawn. Forward, back and inside a page, on the kit's own page scaffolds.
 */
class PillMotionTest {
    private val ui = TestUi()

    // --- Which pill is which ---

    @Test
    fun theContextualPillStandsInTheStaticNextPillsSlot() {
        val plain = PillBar.looks(intro(skip = true))
        assertEquals(setOf(PillSlot.BACK, PillSlot.ACTION, PillSlot.SKIP), plain.keys)
        assertEquals("next", plain.getValue(PillSlot.ACTION).element.id.id)

        val stoodIn = intro(skip = true, pill = spec(PillWord.SETUP))
        val looks = PillBar.looks(stoodIn)
        assertEquals(PillBar.CONTEXTUAL, looks.getValue(PillSlot.ACTION).element.id)
        assertEquals("next", PillBar.hidden(stoodIn)?.id)
        // The two are one pill: Next to Setup is a change of look, not a pill going and coming.
        val motion = settled(plain)
        val fresh = motion.go(looks, NOW, PageTurn.NONE)
        assertEquals(listOf(PillSlot.ACTION), fresh.map { it.slot })
        assertEquals(PillAct.STAY, fresh.single().act)
        assertTrue(fresh.single().restyles)
    }

    @Test
    fun aPageWithoutPillsHasNoLooks() {
        assertTrue(PillBar.looks(menu(back = false)).isEmpty())
    }

    // --- Forward and back ---

    @Test
    fun aPillBothPagesShowStandsStillForwardAndBack() {
        for (turn in listOf(PageTurn.ZOOM, PageTurn.PAGER, PageTurn.NONE)) {
            val motion = settled(PillBar.looks(menu()))
            assertTrue(motion.go(PillBar.looks(menu(title = "OTHER")), NOW, turn).isEmpty())
            assertFalse(motion.running(NOW))
        }
        val firstRun = settled(PillBar.looks(intro(skip = true)))
        assertTrue(firstRun.go(PillBar.looks(intro(skip = true)), NOW, PageTurn.PAGER).isEmpty())
    }

    @Test
    fun backToAPageWithItsOwnPillMovesOnlyThePillThatChanges() {
        // ◀ from a picker with Select on to the page with Open on: the back pill stays still, the
        // action pill cross-fades in place. Neither comes in or goes out (owner, 2026-12-08).
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.SELECT))))
        val fresh = motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), NOW, PageTurn.ZOOM)
        val track = fresh.single()
        assertEquals(PillSlot.ACTION, track.slot)
        assertEquals(PillAct.STAY, track.act)
        assertTrue(track.restyles)
        val place = PillBar.CONTEXTUAL_PLACE
        for (ms in 0L..STEP_END step 10) {
            val pose = track.at(NOW + ms)
            assertEquals(place.x, pose.x, 0.0)
            assertEquals(place.y, pose.y, 0.0)
            assertEquals(1.0, pose.opacity, 0.0)
        }
    }

    @Test
    fun aNewPageWithoutTheActionPillTakesItOutToTheRight() {
        // ● Open on a row: the new page opens without the pill until ▲ or ▼ (rule 3).
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.OPEN))))
        val track = motion.go(PillBar.looks(menu()), NOW, PageTurn.ZOOM).single()
        assertEquals(PillAct.LEAVE, track.act)
        assertTrue(track.needsPicture)
        assertEquals(PillBar.CONTEXTUAL_PLACE.x, track.at(NOW).x, 0.0)
        assertEquals(Dims.SCREEN_W.toDouble(), track.at(track.endAt).x, 0.0)
        assertMonotone(track) { it.x }
    }

    @Test
    fun onAZoomANewPillStartsIntoItAndLandsWithIt() {
        val motion = settled(PillBar.looks(menu(back = false)))
        val track = motion.go(PillBar.looks(menu()), NOW, PageTurn.ZOOM).single()
        assertEquals(PillAct.ENTER, track.act)
        assertEquals(PillMotion.ENTER_ZOOM_DELAY_MS, track.delayMs)
        assertEquals(NOW + PillMotion.ENTER_MS, track.endAt)
        // Off screen past the left edge until it starts, whatever the view's layout says.
        assertEquals(-Dims.PILL.toDouble(), track.at(NOW).x, 0.0)
        assertEquals(-Dims.PILL.toDouble(), track.at(NOW + track.delayMs).x, 0.0)
        assertEquals(0.0, track.at(track.endAt).x, 0.0)
    }

    @Test
    fun skipFadesInAndOutInItsPlace() {
        val motion = settled(PillBar.looks(intro(skip = false)))
        val enter = motion.go(PillBar.looks(intro(skip = true)), NOW, PageTurn.PAGER).single()
        assertEquals(PillSlot.SKIP, enter.slot)
        assertEquals(PillAct.ENTER, enter.act)
        assertEquals(0.0, enter.at(NOW).opacity, 0.0)
        assertEquals(1.0, enter.at(enter.endAt).opacity, 0.0)
        assertMonotone(enter) { it.opacity }
        assertConstant(enter) { it.x }

        val leave = settled(PillBar.looks(intro(skip = true)))
            .go(PillBar.looks(intro(skip = false)), NOW, PageTurn.PAGER).single()
        assertEquals(PillAct.LEAVE, leave.act)
        assertEquals(0.0, leave.at(leave.endAt).opacity, 0.0)
        assertConstant(leave) { it.x }
    }

    // --- Inside a page ---

    @Test
    fun theFirstKeyBringsTheActionPillInFromTheRight() {
        val motion = settled(PillBar.looks(menu()))
        val track = motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), NOW, PageTurn.NONE)
            .single()
        assertEquals(PillAct.ENTER, track.act)
        assertEquals(0L, track.delayMs)
        assertEquals(Dims.SCREEN_W.toDouble(), track.at(NOW).x, 0.0)
        assertEquals(PillBar.CONTEXTUAL_PLACE.x, track.at(track.endAt).x, 0.0)
        assertMonotone(track) { it.x }
        assertFalse(track.needsPicture)
    }

    @Test
    fun aNewWordOrMarkCrossFadesWithoutMovingTheActionPill() {
        // ▼ from Open to Turn on, then ● on it: Turn on to Turn off.
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.OPEN))))
        for (word in listOf(PillWord.TURN_ON, PillWord.TURN_OFF, PillWord.CLEAR, PillWord.EXPAND)) {
            val track = motion.go(PillBar.looks(menu(pill = spec(word))), NOW, PageTurn.NONE)
                .single()
            assertEquals(PillAct.STAY, track.act)
            assertTrue(track.restyles)
            assertEquals(0.0, track.at(NOW).mix, 0.0)
            assertEquals(1.0, track.at(track.endAt).mix, 0.0)
            assertMonotone(track) { it.mix }
            assertConstant(track) { it.x }
            assertConstant(track) { it.y }
            assertConstant(track) { it.opacity }
            motion.go(motion.looks, track.endAt + 1, PageTurn.NONE)
        }
    }

    @Test
    fun aSelectThatLeavesNoActionPillTakesItOut() {
        // ● Select on a choice of a list that stays open: it is the current one, so the pill
        // goes ("it hides when ● does nothing useful").
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.SELECT))))
        val track = motion.go(PillBar.looks(menu()), NOW, PageTurn.NONE).single()
        assertEquals(PillAct.LEAVE, track.act)
        assertEquals(PillSlot.ACTION, track.slot)
    }

    @Test
    fun aSelectOnASetupPageTurnsSelectBackIntoNext() {
        // ● Select on a setup choice moves the focus to Next: the same pill, Next's look again.
        val motion = settled(PillBar.looks(intro(skip = false, pill = spec(PillWord.SELECT))))
        val track = motion.go(PillBar.looks(intro(skip = false)), NOW, PageTurn.NONE).single()
        assertEquals(PillAct.STAY, track.act)
        assertTrue(track.restyles)
        assertConstant(track) { it.x }
    }

    @Test
    fun textOnButtonsCrossFadesEveryPillOnScreen() {
        val motion = settled(PillBar.looks(intro(skip = true)))
        val words = TestUi(buttonText = true)
        val fresh = motion.go(PillBar.looks(intro(skip = true, ui = words)), NOW, PageTurn.NONE)
        // Skip always shows its word, so only the two bottom pills change.
        assertEquals(setOf(PillSlot.BACK, PillSlot.ACTION), fresh.map { it.slot }.toSet())
        assertTrue(fresh.all { it.act == PillAct.STAY && it.restyles })
    }

    /**
     * A new app language changes Skip's word alone: one pill morphs, its width and word going
     * over in its own view, with no picture of the old pill under it (owner, 2026-12-08, KE-105).
     */
    @Test
    fun skipMorphsToANewWordWithoutAPicture() {
        val motion = settled(PillBar.looks(intro(skip = true)))
        val track = motion.go(
            PillBar.looks(intro(skip = true, skipWord = "Überspringen")),
            NOW,
            PageTurn.NONE,
        ).single()
        assertEquals(PillSlot.SKIP, track.slot)
        assertEquals(PillAct.STAY, track.act)
        assertTrue(track.morphs)
        assertFalse(track.restyles)
        assertFalse(track.needsPicture)
        assertEquals("Skip", track.at(track.startAt).morphFrom)
        assertEquals(0.0, track.at(track.startAt).morph, 0.0)
        assertEquals(1.0, track.at(track.endAt).morph, 0.0)
        assertEquals(1.0, track.at(track.startAt).mix, 0.0)
        assertMonotone(track) { it.morph }
    }

    @Test
    fun aNewColourStillCrossFadesSkip() {
        val looks = PillBar.looks(intro(skip = true))
        val next = PillBar.looks(intro(skip = true, skipWord = "Überspringen"))
        val skip = settled(looks).go(next, NOW, PageTurn.NONE, newDress = true)
            .single { it.slot == PillSlot.SKIP }
        assertTrue(skip.restyles)
        assertFalse(skip.morphs)
    }

    @Test
    fun aNewColourCrossFadesEveryPillOnScreen() {
        val looks = PillBar.looks(intro(skip = true))
        val fresh = settled(looks).go(looks, NOW, PageTurn.NONE, newDress = true)
        assertEquals(PillSlot.entries.toSet(), fresh.map { it.slot }.toSet())
        assertTrue(fresh.all { it.act == PillAct.STAY && it.restyles })
    }

    @Test
    fun aToneOfItsOwnIsAChangeOfLook() {
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.OPEN))))
        val accent = spec(PillWord.OPEN).copy(tone = PillTone.ACCENT)
        val track = motion.go(PillBar.looks(menu(pill = accent)), NOW, PageTurn.NONE).single()
        assertTrue(track.restyles)
    }

    @Test
    fun aPillThatMovesGoesThereWithoutOvershoot() {
        val from = PillBar.looks(menu(pill = spec(PillWord.OPEN)))
        val action = from.getValue(PillSlot.ACTION)
        val moved = action.copy(element = action.element.at(action.rect.copy(x = 300.0)))
        val track = settled(from)
            .go(from + (PillSlot.ACTION to moved), NOW, PageTurn.NONE).single()
        assertEquals(PillAct.STAY, track.act)
        assertFalse(track.restyles)
        assertEquals(action.rect.x, track.at(NOW).x, 0.0)
        assertEquals(300.0, track.at(track.endAt).x, 0.0)
        assertMonotone(track) { it.x }
        assertConstant(track) { it.mix }
    }

    // --- A frame in the middle of a motion ---

    @Test
    fun aFrameWithTheSamePillsLetsTheMotionRunOn() {
        val motion = settled(PillBar.looks(menu()))
        val enter = motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), NOW, PageTurn.NONE)
            .single()
        // ▼ again within the motion, to a row with the same word: nothing starts again.
        val again = PillBar.looks(menu(title = "SAME", pill = spec(PillWord.OPEN)))
        assertTrue(motion.go(again, NOW + 100, PageTurn.NONE).isEmpty())
        assertSame(enter, motion.tracks.single())
        assertTrue(motion.running(NOW + 100))
    }

    @Test
    fun aChangeInTheMiddleGoesOnFromWhereThePillIsDrawn() {
        val motion = settled(PillBar.looks(menu()))
        motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), NOW, PageTurn.NONE)
        val mid = NOW + 60
        val drawn = motion.shown(mid).getValue(PillSlot.ACTION)
        assertTrue(drawn.x > PillBar.CONTEXTUAL_PLACE.x)
        val track = motion.go(PillBar.looks(menu(pill = spec(PillWord.SELECT))), mid, PageTurn.NONE)
            .single()
        assertEquals(PillAct.STAY, track.act)
        assertTrue(track.restyles)
        assertEquals(drawn.x, track.at(mid).x, 1e-9)
        assertEquals(PillBar.CONTEXTUAL_PLACE.x, track.at(track.endAt).x, 0.0)
        assertMonotone(track) { it.x }
    }

    @Test
    fun aPillWantedBackOnItsWayOutComesBackFromWhereItIs() {
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.OPEN))))
        motion.go(PillBar.looks(menu()), NOW, PageTurn.NONE)
        val mid = NOW + 120
        val drawn = motion.shown(mid).getValue(PillSlot.ACTION)
        val back = motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), mid, PageTurn.NONE)
            .single()
        // Not in again from the edge: back from where it is drawn.
        assertEquals(PillAct.STAY, back.act)
        assertEquals(drawn.x, back.at(mid).x, 1e-9)
        assertFalse(back.restyles)
    }

    @Test
    fun aCrossFadeCutShortFadesOnFromItsBlend() {
        val motion = settled(PillBar.looks(menu(pill = spec(PillWord.OPEN))))
        motion.go(PillBar.looks(menu(pill = spec(PillWord.SELECT))), NOW, PageTurn.NONE)
        val mid = NOW + 50
        assertTrue(motion.shown(mid).getValue(PillSlot.ACTION).blended)
        // Back to Open: the face is Open's again, but what is drawn is a blend, so it fades.
        val track = motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), mid, PageTurn.NONE)
            .single()
        assertTrue(track.restyles)
        assertTrue(track.needsPicture)
    }

    @Test
    fun aSlotThatDidNotChangeKeepsItsMotionWhenAnotherOneChanges() {
        val motion = settled(PillBar.looks(menu(back = false)))
        motion.go(PillBar.looks(menu()), NOW, PageTurn.ZOOM)
        val backTrack = motion.tracks.single()
        val open = PillBar.looks(menu(pill = spec(PillWord.OPEN)))
        val fresh = motion.go(open, NOW + 90, PageTurn.NONE)
        assertEquals(listOf(PillSlot.ACTION), fresh.map { it.slot })
        assertSame(backTrack, motion.tracks.first { it.slot == PillSlot.BACK })
    }

    @Test
    fun stillPutsEveryPillAtItsPlaceAtOnce() {
        val motion = settled(PillBar.looks(menu()))
        motion.go(PillBar.looks(menu(pill = spec(PillWord.OPEN))), NOW, PageTurn.NONE)
        val fresh = motion.go(PillBar.looks(menu(pill = spec(PillWord.SELECT))), NOW + 10,
            PageTurn.NONE, still = true)
        assertTrue(fresh.isEmpty())
        assertTrue(motion.tracks.isEmpty())
        assertTrue(motion.poses(NOW + 10).isEmpty())
        assertTrue(motion.shown(NOW + 10).values.all { it.settled })
    }

    @Test
    fun aFinishedMotionLeavesEveryPillSettled() {
        val motion = settled(PillBar.looks(menu(back = false)))
        val fresh = motion.go(PillBar.looks(intro(skip = true, pill = spec(PillWord.SETUP))), NOW,
            PageTurn.ZOOM)
        val end = fresh.maxOf { it.endAt }
        assertFalse(motion.running(end))
        assertTrue(motion.poses(end).isEmpty())
        assertEquals(PillSlot.entries.toSet(), motion.shown(end).keys)
        assertTrue(motion.shown(end).values.all { it.settled })
    }

    // --- No bounce, no resize ---

    @Test
    fun noPoseLeavesItsWayOrItsRange() {
        // Every move between the pages and states above, sampled each ms.
        val states = listOf(
            PillBar.looks(menu(back = false)),
            PillBar.looks(menu()),
            PillBar.looks(menu(pill = spec(PillWord.OPEN))),
            PillBar.looks(menu(pill = spec(PillWord.SELECT))),
            PillBar.looks(intro(skip = false)),
            PillBar.looks(intro(skip = true)),
            PillBar.looks(intro(skip = true, pill = spec(PillWord.SETUP))),
        )
        for (a in states) for (b in states) for (turn in PageTurn.entries) {
            val motion = settled(a)
            for (track in motion.go(b, NOW, turn)) {
                for (ms in 0L..(track.endAt - NOW)) {
                    val pose = track.at(NOW + ms)
                    assertTrue(pose.opacity in 0.0..1.0 && pose.mix in 0.0..1.0)
                    assertTrue(pose.x >= -Dims.PILL && pose.x <= Dims.SCREEN_W)
                }
                assertMonotone(track) { it.x }
                assertMonotone(track) { it.mix }
            }
        }
    }

    @Test
    fun theCurvesStartAndEndInPlaceAndNeverTurnBack() {
        for (ease in listOf(PillMotion.ENTER_EASE, PillMotion.LEAVE_EASE, PillMotion.STAY_EASE)) {
            assertEquals(0.0, ease.at(0.0), 0.0)
            assertEquals(1.0, ease.at(1.0), 0.0)
            var last = 0.0
            for (i in 0..1000) {
                val v = ease.at(i / 1000.0)
                assertTrue("$ease at $i", v >= last - 1e-9 && v in 0.0..1.0)
                last = v
            }
        }
        // A check of the solver: the ends of a straight line, and a symmetric curve's middle.
        assertEquals(0.3, Ease(0.0, 0.0, 1.0, 1.0).at(0.3), 1e-6)
        assertEquals(0.5, Ease(0.42, 0.0, 0.58, 1.0).at(0.5), 1e-6)
    }

    // --- Helpers ---

    private fun settled(looks: Map<PillSlot, PillLook>): PillMotion =
        PillMotion().also { it.go(looks, 0L, PageTurn.NONE, still = true) }

    private fun spec(word: PillWord) =
        PillSpec(word, word.mark, "pill:${word.name}", showWord = false)

    private fun menu(
        title: String = "SETTINGS",
        back: Boolean = true,
        pill: PillSpec? = null,
    ): ShellFrame<Unit> = frame(menuPage<Unit>(ui, title, top = 76, back = back) {}, pill)

    private fun intro(
        skip: Boolean,
        pill: PillSpec? = null,
        ui: TestUi = this.ui,
        skipWord: String = "Skip",
    ) = frame(
        introPage<Unit>(
            ui,
            dots = null,
            skip = if (skip) IntroSkip(skipWord, PillWord.SETUP) { null } else null,
            next = NextPill("Next", MarkIds.NEXT) { null },
            version = "1.0",
            start = null,
        ) {},
        pill,
    )

    private fun frame(screen: com.alex.karoo.doppio.ui.ScreenFrame<Unit>, pill: PillSpec?) =
        ShellFrame(screen, focus = null, ring = pill != null, 0, 0, tabs = null, pill = pill)

    /** [of] the pose never turns back over [track]: always toward its end, or not at all. */
    private fun assertMonotone(track: PillTrack, of: (PillPose) -> Double) {
        val start = of(track.at(track.startAt))
        val end = of(track.at(track.endAt))
        var last = start
        for (ms in 0L..(track.endAt - track.startAt)) {
            val v = of(track.at(track.startAt + ms))
            if (end >= start) assertTrue(v >= last - 1e-9 && v <= end + 1e-9)
            if (end < start) assertTrue(v <= last + 1e-9 && v >= end - 1e-9)
            last = v
        }
    }

    private fun assertConstant(track: PillTrack, of: (PillPose) -> Double) {
        val first = of(track.at(track.startAt))
        for (ms in 0L..(track.endAt - track.startAt)) {
            assertEquals(first, of(track.at(track.startAt + ms)), 0.0)
        }
    }

    private companion object {
        const val NOW = 10_000L
        const val STEP_END = PillMotion.STAY_MS
    }
}

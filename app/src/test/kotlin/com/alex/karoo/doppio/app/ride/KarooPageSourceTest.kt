package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.karoo.ToldPages
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * When a view counts as on screen: its page is the active one, or it is in a drawer, and the
 * display is on. And what is behind it (KE-230).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KarooPageSourceTest {
    private val link = FakeKarooLink()
    private val display = FakeDisplay()
    private val policies = RidePolicies()

    @Test
    fun aDarkDisplayHidesTheViewsOfThePageUntilItIsOnAgain() = runTest {
        link.page.value = pageWith(OWN)
        val told = listen(source().enter(OWN, VIEW))
        display.on.value = false
        runCurrent()
        display.on.value = true
        runCurrent()
        assertEquals(listOf(true, false, true), told.map { it.visible })
    }

    /** Before the first page event every view draws, but not into the dark. */
    @Test
    fun aDarkDisplayHidesAViewWhileThePageIsNotKnown() = runTest {
        display.on.value = false
        val told = listen(source().enter(OWN, VIEW))
        display.on.value = true
        runCurrent()
        assertEquals(listOf(false, true), told.map { it.visible })
    }

    @Test
    fun theDisplayDoesNotShowAViewOfAnotherPage() = runTest {
        link.page.value = pageWith(OTHER)
        link.pages.value = ToldPages(listOf(pageWith(OTHER), pageWith(OWN)))
        val told = listen(source().enter(OWN, VIEW))
        display.on.value = false
        runCurrent()
        display.on.value = true
        runCurrent()
        assertEquals(listOf(Spot(visible = false, Ground.PAGE)), told)
    }

    /** A Karoo that does not tell the profile's pages: as before, nothing is known of a drawer. */
    @Test
    fun withoutTheProfileAFieldOfNoPageIsOnAnotherPage() = runTest {
        link.page.value = pageWith(OTHER)
        val told = listen(source().enter(OWN, VIEW))
        advanceTimeBy(60_000)
        assertEquals(listOf(Spot(visible = false, Ground.PAGE)), told)
    }

    // A drawer.

    @Test
    fun aFieldInADrawerIsDrawnWhateverPageIsOpen() = runTest {
        ride(pageWith(OTHER))
        advanceTimeBy(60_000)
        val told = listen(source().enter(OWN, VIEW))
        link.page.value = pageWith(OTHER, OTHER)
        runCurrent()
        display.on.value = false
        runCurrent()
        assertEquals(
            listOf(
                Spot(visible = true, Ground.CLIMB_DRAWER),
                Spot(visible = false, Ground.CLIMB_DRAWER),
            ),
            told,
        )
    }

    /** The same field on a page and in the drawer: the drawer's view starts when it opens. */
    @Test
    fun theLaterOfTwoViewsIsTheDrawers() = runTest {
        ride(pageWith(OWN))
        val source = source()
        val onPage = listen(source.enter(OWN, VIEW))
        advanceTimeBy(60_000)
        val inDrawer = listen(source.enter(OWN, VIEW))
        // Another page: the view of the first one stops drawing, the drawer's goes on.
        link.page.value = pageWith(OTHER)
        runCurrent()
        assertEquals(listOf(Spot(visible = true, Ground.LIKELY_CLIMB_DRAWER)), inDrawer)
        assertEquals(
            listOf(Spot(visible = true, Ground.PAGE), Spot(visible = false, Ground.PAGE)),
            onPage,
        )
    }

    /** The drawer of a lap opens by itself at the first one, and its views start with it. */
    @Test
    fun aViewThatStartsWithALapIsInTheDrawerOfTheLap() = runTest {
        ride(pageWith(OWN))
        val source = source()
        source.enter(OWN, VIEW)
        advanceTimeBy(60_000)
        link.lapAt.value = testScheduler.currentTime
        advanceTimeBy(500)
        val likely = listen(source.enter(OWN, VIEW))
        val sure = listen(source.enter(OTHER, VIEW))
        advanceTimeBy(60_000)
        // The next lap: its drawer has its views, so the one that starts now is the climb's.
        link.lapAt.value = testScheduler.currentTime
        val climb = listen(source.enter(THIRD, VIEW))
        advanceTimeBy(60_000)
        assertEquals(listOf(Spot(visible = true, Ground.LIKELY_LAP_DRAWER)), likely)
        assertEquals(listOf(Spot(visible = true, Ground.LAP_DRAWER)), sure)
        assertEquals(listOf(Spot(visible = true, Ground.CLIMB_DRAWER)), climb)
    }

    /** The Karoo's word on the lap may come a moment after the view. */
    @Test
    fun aLapThatIsToldAfterTheViewCountsToo() = runTest {
        ride(pageWith(OWN))
        advanceTimeBy(60_000)
        val told = listen(source().enter(OTHER, VIEW))
        advanceTimeBy(200)
        link.lapAt.value = testScheduler.currentTime
        runCurrent()
        assertEquals(Spot(visible = true, Ground.LAP_DRAWER), told.last())
    }

    /** A drawer pulled up right after a swipe: the Karoo told a page, as when a ride opens. */
    @Test
    fun aDrawerOpenedRightAfterASwipeIsKnownWhenItHasLasted() = runTest {
        ride(pageWith(OWN))
        val source = source()
        source.enter(OWN, VIEW)
        advanceTimeBy(60_000)
        tellPage(pageWith(OTHER))
        advanceTimeBy(policies.pagesStartMs - 1)
        val inDrawer = listen(source.enter(OWN, VIEW))
        assertEquals(listOf(Spot(visible = false, Ground.EITHER)), inDrawer)
        advanceTimeBy(policies.drawerAfterMs + 1)
        assertEquals(Spot(visible = true, Ground.LIKELY_CLIMB_DRAWER), inDrawer.last())
    }

    /**
     * Out of the ride's pages and in again: the views from before run on for a moment. The new ones
     * never pass for a drawer's.
     */
    @Test
    fun aRideOpenedAgainHasItsViewsOnThePage() = runTest {
        ride(pageWith(OWN))
        val source = source()
        val before = source.enter(OWN, VIEW)
        advanceTimeBy(60_000)
        tellPage(pageWith(OWN))
        advanceTimeBy(300)
        val told = listen(source.enter(OWN, VIEW))
        advanceTimeBy(2_500)
        before.leave()
        before.leave()
        advanceTimeBy(60_000)
        assertEquals(
            listOf(Spot(visible = true, Ground.EITHER), Spot(visible = true, Ground.PAGE)), told,
        )
    }

    /** The rider puts the field of the drawer on a page too, in the ride: its view is newer. */
    @Test
    fun aFieldPutOnAPageInTheRideDoesNotTakeTheDrawersColours() = runTest {
        ride(pageWith(OTHER))
        advanceTimeBy(60_000)
        val source = source()
        val inDrawer = listen(source.enter(OWN, VIEW))
        advanceTimeBy(60_000)
        ride(pageWith(OWN))
        runCurrent()
        val onPage = listen(source.enter(OWN, VIEW))
        advanceTimeBy(60_000)
        assertEquals(listOf(Spot(visible = true, Ground.PAGE)), onPage)
        assertEquals(
            listOf(
                Spot(visible = true, Ground.CLIMB_DRAWER),
                Spot(visible = true, Ground.LIKELY_CLIMB_DRAWER),
            ),
            inDrawer.distinct(),
        )
    }

    /**
     * The rider changes another field in the ride. The Karoo tells new pages and the views of the
     * others run on. One of them stays on its page when the drawer opens right after a swipe,
     * though the drawer's view started over the newer pages.
     */
    @Test
    fun aViewOnItsPageStaysThereWhenAnotherFieldIsChanged() = runTest {
        ride(pageWith(OWN))
        val source = source()
        val onPage = listen(source.enter(OWN, VIEW))
        advanceTimeBy(60_000)
        link.pages.value = ToldPages(listOf(pageWith(OWN, OTHER)))
        advanceTimeBy(60_000)
        tellPage(pageWith(OWN, OTHER))
        advanceTimeBy(500)
        val inDrawer = listen(source.enter(OWN, VIEW))
        advanceTimeBy(60_000)
        assertEquals(setOf(Ground.PAGE), onPage.map { it.ground }.toSet())
        assertEquals(Spot(visible = true, Ground.LIKELY_CLIMB_DRAWER), inDrawer.last())
    }

    /**
     * The Karoo's service comes back in a ride and starts the views again, one right after the
     * other. The first one has the page for itself until the second one is there, which says
     * nothing: neither is known to be the drawer's.
     */
    @Test
    fun viewsThatComeBackTogetherCannotBeToldApart() = runTest {
        link.pages.value = ToldPages(listOf(pageWith(OWN)))
        link.page.value = pageWith(OWN)
        val source = source()
        val first = listen(source.enter(OWN, VIEW))
        advanceTimeBy(20)
        val second = listen(source.enter(OWN, VIEW))
        advanceTimeBy(60_000)
        assertEquals(Spot(visible = true, Ground.EITHER), first.last())
        assertEquals(Spot(visible = true, Ground.EITHER), second.last())
        // Nor when the rider changes another field.
        link.pages.value = ToldPages(listOf(pageWith(OWN, OTHER)))
        advanceTimeBy(60_000)
        assertEquals(Spot(visible = true, Ground.EITHER), first.last())
        assertEquals(Spot(visible = true, Ground.EITHER), second.last())
    }

    /** So the fields of the other pages stay off screen then, as ever. */
    @Test
    fun aRideOpenedAgainDrawsTheFieldsOfTheOpenPageAlone() = runTest {
        link.pages.value = ToldPages(listOf(pageWith(OTHER), pageWith(OWN)))
        tellPage(pageWith(OTHER))
        val source = source()
        val before = source.enter(OWN, VIEW)
        advanceTimeBy(60_000)
        tellPage(pageWith(OTHER))
        advanceTimeBy(300)
        val told = listen(source.enter(OWN, VIEW))
        advanceTimeBy(2_500)
        before.leave()
        advanceTimeBy(60_000)
        assertEquals(setOf(false), told.map { it.visible }.toSet())
        assertEquals(Ground.PAGE, told.last().ground)
    }

    /** The profile changes under a view that is about to go: it never has a drawer's colours. */
    @Test
    fun aViewOfThePageBeforeKeepsItsColoursForAMoment() = runTest {
        ride(pageWith(OWN))
        val view = source().enter(OWN, VIEW)
        val told = listen(view)
        ride(pageWith(OTHER))
        advanceTimeBy(policies.drawerAfterMs - 1)
        assertEquals(Spot(visible = false, Ground.EITHER), told.last())
        assertEquals(setOf(Ground.PAGE, Ground.EITHER), told.map { it.ground }.toSet())
    }

    // The page editor and the list of fields.

    /** An editor's view does not say whether it is in a drawer. Only 12 rows can be. */
    @Test
    fun aPreviewOfTheRowsOfADrawerMayBeInOne() = runTest {
        ride(pageWith(OTHER))
        val source = source()
        val preview = VIEW.copy(preview = true)
        assertEquals(
            listOf(Spot(visible = true, Ground.EITHER)), listen(source.enter(OWN, preview)),
        )
        assertEquals(
            listOf(Spot(visible = true, Ground.PAGE)),
            listen(source.enter(OWN, preview.copy(h = 148, gridH = 15))),
        )
    }

    /** The editor is open while a ride's views run: its own do not count among them. */
    @Test
    fun aPreviewIsNoViewOfTheRide() = runTest {
        ride(pageWith(OWN))
        val source = source()
        source.enter(OWN, VIEW.copy(preview = true))
        advanceTimeBy(60_000)
        assertEquals(
            listOf(Spot(visible = true, Ground.PAGE)), listen(source.enter(OWN, VIEW)),
        )
    }

    private fun TestScope.source() =
        KarooPageSource(link, policies, display) { testScheduler.currentTime }

    /** What [view] is told from now on. */
    private fun TestScope.listen(view: PlacedView): List<Spot> {
        val told = mutableListOf<Spot>()
        backgroundScope.launch { view.spot.collect { told += it } }
        runCurrent()
        return told
    }

    /** A profile of one page, [page], which is open. */
    private fun TestScope.ride(page: PageSnapshot) {
        link.pages.value = ToldPages(listOf(page))
        tellPage(page)
    }

    /** The Karoo tells the page on screen, also when it is the same one again. */
    private fun TestScope.tellPage(page: PageSnapshot) {
        link.pageToldAt = testScheduler.currentTime
        link.page.value = page
    }

    private fun pageWith(vararg types: String) =
        PageSnapshot(all = types.map { GRID }, ofType = types.groupBy({ it }, { GRID }))

    private companion object {
        const val OWN = "TYPE_EXT::doppio::doppio-1"
        const val OTHER = "TYPE_EXT::doppio::doppio-2"
        const val THIRD = "TYPE_EXT::doppio::doppio-3"
        val GRID = 30 to 12
        val VIEW = ViewInfo(
            w = 238,
            h = 126,
            textSizeSp = 46,
            gridW = 30,
            gridH = 12,
            boundaries = true,
            align = Align.RIGHT,
            preview = false,
        )
    }
}

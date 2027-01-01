package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Drawer
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.karoo.ToldPages
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which views of a ride are on a page and which are in a drawer (KE-230). */
class ProfilePagesTest {
    @Test
    fun aFieldThatIsOnNoPageIsInADrawer() {
        val told = told(page(OTHER to HALF, OTHER to HALF))
        val view = inDrawer(told)
        assertEquals(Ground.CLIMB_DRAWER, told.ground(view, view))
        assertEquals(Ground.CLIMB_DRAWER, told().ground(view, view))
        view.drawer = Drawer.LAP
        assertEquals(Ground.LAP_DRAWER, told.ground(view, view))
    }

    /** It came with a page: that page may be one the Karoo has yet to tell. */
    @Test
    fun aViewOfNoPageThatCameWithOneBringsItsGround() {
        val told = told(page(OTHER to HALF))
        val view = onPage(told)
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, told.ground(view, view))
    }

    @Test
    fun aFieldOnAnyPageOfTheProfileIsOnAPage() {
        val told = told(page(OTHER to WIDE), page(OTHER to WIDE, FIELD to HALF))
        val view = onPage(told)
        assertEquals(Ground.PAGE, told.ground(view, view))
    }

    /** The page has the field, but as wide as itself: the drawer's is half as wide. */
    @Test
    fun aSizeNoPageHasTheFieldInIsADrawers() {
        val told = told(page(FIELD to WIDE, OTHER to WIDE, OTHER to TALL))
        val page = onPage(told, WIDE)
        val drawer = inDrawer(told)
        assertEquals(Ground.PAGE, told.ground(page, page, drawer))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, told.ground(drawer, page, drawer))
    }

    /** No drawer has a field of other rows: on a page, whatever the order says. */
    @Test
    fun aFieldOfOtherRowsIsOnAPage() {
        val told = told(page(FIELD to TALL, OTHER to TALL, OTHER to TALL))
        val views = arrayOf(onPage(told, TALL), inDrawer(told, TALL), inDrawer(told, 60 to 21))
        views.forEach { assertEquals(Ground.PAGE, told.ground(it, *views)) }
    }

    @Test
    fun ofTwoThatLookAlikeTheOneThatCameWithThePageIsOnIt() {
        val told = told(page(FIELD to HALF, OTHER to HALF))
        val page = onPage(told)
        val drawer = inDrawer(told)
        val other = RunningView(OTHER, HALF, 0, withPages = true, over = told)
        assertEquals(Ground.PAGE, told.ground(page, page, other, drawer))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, told.ground(drawer, page, other, drawer))
    }

    /** Two pages have it: two views are theirs, whichever page they are on. */
    @Test
    fun thePagesHaveAsManyViewsAsPlaces() {
        val told = told(page(FIELD to HALF, FIELD to WIDE), page(FIELD to HALF))
        val pages = arrayOf(
            onPage(told), onPage(told, WIDE, since = 200), onPage(told, since = 400),
        )
        val all = pages + inDrawer(told)
        assertEquals(
            listOf(Ground.PAGE, Ground.PAGE, Ground.PAGE, Ground.LIKELY_CLIMB_DRAWER),
            all.map { told.ground(it, *all) },
        )
        assertEquals(Ground.PAGE, told.ground(pages[0], *pages))
    }

    /** A drawer pulled up right after a swipe came with a page too: the order of the starts. */
    @Test
    fun ofTwoThatCameWithAPageTheFirstIsOnIt() {
        val told = told(page(FIELD to HALF))
        val page = onPage(told)
        val drawer = onPage(told, since = 60_000)
        assertEquals(Ground.PAGE, told.ground(page, page, drawer))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, told.ground(drawer, page, drawer))
    }

    /** The Karoo's service came back in a ride: it starts all views again, the drawer's too. */
    @Test
    fun viewsThatStartedTogetherCannotBeToldApart() {
        val told = told(page(FIELD to HALF))
        val all = arrayOf(onPage(told), onPage(told, since = APART - 1))
        all.forEach { assertEquals(Ground.EITHER, told.ground(it, *all)) }
        // Until the rider puts the field on a page anew: only its view there starts again.
        val after = told(page(FIELD to HALF))
        val new = onPage(after, since = 60_000)
        assertEquals(Ground.PAGE, after.ground(new, all[0], new))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, after.ground(all[0], all[0], new))
    }

    /** The last field of a page gets its free rows: the view is taller than its place. */
    @Test
    fun aViewThatFillsTheFreeRowsIsOnThePageAndTheSmallerOneInTheDrawer() {
        val told = told(page(OTHER to TALL, FIELD to WIDE))
        val page = onPage(told, 60 to 40)
        val drawer = inDrawer(told, WIDE)
        assertEquals(Ground.PAGE, told.ground(page, page, drawer))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, told.ground(drawer, page, drawer))
    }

    /** The field is put on a page in the ride: until its view starts, the drawer's is alone. */
    @Test
    fun aViewInADrawerStaysInItWhenThePagesChange() {
        val before = told(page(OTHER to HALF))
        val drawer = inDrawer(before)
        ProfilePages(before).keep(drawer, before.ground(drawer, drawer))
        val after = told(page(OTHER to HALF, FIELD to HALF))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, after.ground(drawer, drawer))
        ProfilePages(after).keep(drawer, Ground.LIKELY_CLIMB_DRAWER)
        val page = onPage(after, since = 60_000)
        assertEquals(Ground.PAGE, after.ground(page, drawer, page))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, after.ground(drawer, drawer, page))
    }

    /** A drawer was changed and the ride opened again: the same pages, told and started again. */
    @Test
    fun theSamePagesToldAgainHaveViewsOfTheirOwn() {
        val before = told(page(FIELD to HALF))
        val drawer = inDrawer(before)
        val after = told(page(FIELD to HALF))
        val page = onPage(after, since = 60_000)
        assertEquals(Ground.PAGE, after.ground(page, drawer, page))
        assertEquals(Ground.LIKELY_CLIMB_DRAWER, after.ground(drawer, drawer, page))
    }

    private fun ToldPages.ground(view: RunningView, vararg running: RunningView) =
        ProfilePages(this).ground(view, running.toList(), APART)

    /** A view that starts with the ride's pages. */
    private fun onPage(told: ToldPages, grid: Pair<Int, Int> = HALF, since: Long = 0) =
        RunningView(FIELD, grid, since, withPages = true, over = told)

    /** A view that starts later, when the Karoo has told no page. */
    private fun inDrawer(told: ToldPages, grid: Pair<Int, Int> = HALF) =
        RunningView(FIELD, grid, since = 30_000, withPages = false, over = told)

    private fun told(vararg pages: PageSnapshot) = ToldPages(pages.toList())

    private fun page(vararg elements: Pair<String, Pair<Int, Int>>) = PageSnapshot(
        all = elements.map { it.second },
        ofType = elements.groupBy({ it.first }, { it.second }),
    )

    private companion object {
        const val FIELD = "TYPE_EXT::doppio::doppio-1"
        const val OTHER = "TYPE_SPEED_ID"
        const val APART = 1_500L
        val HALF = 30 to 12
        val WIDE = 60 to 12
        val TALL = 60 to 20
    }
}

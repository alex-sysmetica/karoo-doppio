package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Drawer
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.karoo.ToldPages
import com.alex.karoo.doppio.kit.RidePageGrid

/**
 * A ride view that runs: the data type id of its field, its grid size, and when it started.
 * [withPages]: the Karoo had just told a page then, as it does when the ride's pages open and not
 * when a drawer does. [over]: the pages of the profile then.
 */
class RunningView(
    val typeId: String,
    val grid: Pair<Int, Int>,
    val since: Long,
    val withPages: Boolean,
    val over: ToldPages?,
) {
    /** The drawer it is in, if it is in any. */
    @Volatile var drawer: Drawer = Drawer.CLIMB

    /** Whether it was on a page for so long that no view that started with it can be there. */
    @Volatile internal var wasOnPage: Boolean = false

    /** The pages it was found to be in a drawer over, by [ProfilePages.keep]. */
    @Volatile internal var drawerOver: ToldPages? = null
}

/**
 * The pages of the ride profile, to tell a view on one of them from a view in a drawer: that of a
 * climb, of a lap or of a workout (KE-230).
 *
 * The Karoo does not say that a view is in a drawer, neither to the view nor in the profile, whose
 * pages are all it tells. So a view whose field is on no page is in a drawer.
 *
 * A field can be on a page and in a drawer, and the two views look alike. Of more views than the
 * pages have places for, these are the page's before the others:
 *
 * 1. Those that started with a page: the Karoo starts the views of all pages at once, as the ride
 *    opens, and those of a drawer when it first opens.
 * 2. Those that started over these very pages, or were on a page before: when the rider changes a
 *    field in the ride, the Karoo tells the pages again and starts the views of that field alone.
 *    Those of the others run on, on their pages and in the drawers.
 * 3. Those that started first.
 */
class ProfilePages(private val told: ToldPages) {
    private val grids = told.all.map { RidePageGrid(it.all) }

    /**
     * What is behind [view], one of [running], the ride's views in the order of their starts.
     * [Ground.EITHER]: the pages and a drawer have the field, and all its views started within
     * [apartMs], as they do when the Karoo's service comes back in a ride.
     */
    fun ground(view: RunningView, running: List<RunningView>, apartMs: Long): Ground {
        val places = told.all.sumOf { it.ofType[view.typeId].orEmpty().size }
        // A view that came with a page may be on one the Karoo has yet to tell: not quite sure.
        if (places == 0) return Ground.of(view.drawer, sure = !view.withPages)
        // A field of other rows than a drawer has is on a page, whatever else is said.
        if (view.grid.second != DRAWER_ROWS) return Ground.PAGE
        if (!fits(view) || view.staysInDrawer()) return Ground.of(view.drawer, sure = false)
        val alike = running.filter {
            it.typeId == view.typeId && fits(it) && !it.staysInDrawer()
        }
        if (alike.size <= places) return Ground.PAGE
        val ranked = alike.sortedWith(
            compareByDescending(RunningView::withPages)
                .thenByDescending { it.isOfThePages() }
                .thenBy(RunningView::since),
        )
        val last = ranked[places - 1]
        val next = ranked[places]
        val together = last.withPages == next.withPages &&
            last.isOfThePages() == next.isOfThePages() && next.since - last.since < apartMs
        return when {
            together -> Ground.EITHER
            ranked.indexOf(view) < places -> Ground.PAGE
            else -> Ground.of(view.drawer, sure = false)
        }
    }

    /**
     * Remembers for the profiles to come whether [view] is in a drawer: its [ground] here. Not of a
     * view that came with a page: that one may turn out to be on it.
     */
    fun keep(view: RunningView, ground: Ground) {
        if (view.withPages || view.staysInDrawer()) return
        view.drawerOver = told.takeIf { ground.drawer != null }
    }

    private fun RunningView.isOfThePages() = over === told || wasOnPage

    /** Whether it was in a drawer before the pages were these. */
    private fun RunningView.staysInDrawer() = drawerOver.let { it != null && it !== told }

    /** Whether [view] has the size of a place of its field on one of the pages. */
    private fun fits(view: RunningView): Boolean = told.all.indices.any { i ->
        grids[i].shows(view.grid, own = told.all[i].ofType[view.typeId].orEmpty())
    }

    companion object {
        /** The rows of a field in a drawer, whether it has one field or four. */
        const val DRAWER_ROWS = 12
    }
}

package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Drawer
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.ride.ProfilePages.Companion.DRAWER_ROWS
import com.alex.karoo.doppio.kit.RidePageGrid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update

/**
 * Where a view stands: on the ride page on screen, on another one, or in a drawer over them.
 *
 * - On a page: from the active page the Karoo tells through [link] and the sizes on it
 *   ([RidePageGrid]). While the page is not known the answer is [RidePolicies.drawWhenPageUnknown]:
 *   before the first page event, and after the link dropped.
 * - In a drawer: from the pages of the ride profile ([ProfilePages]). It counts as on screen from
 *   its start on, as the Karoo does not tell when a drawer opens or closes. The one of a lap opens
 *   by itself at the first lap, and its views start then; all others count as the climb's.
 *
 * While the [display] is off no view is on screen: the Karoo stops none and tells no page then,
 * and the fields would paint and send into the dark (KE-174).
 *
 * [now] is a clock that never steps back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KarooPageSource(
    private val link: KarooLink,
    private val policies: RidePolicies,
    private val display: DisplaySource,
    private val now: () -> Long,
) : PageSource {
    /** The views of the ride, in the order of their starts. */
    private val running = MutableStateFlow(emptyList<RunningView>())

    override fun enter(typeId: String, view: ViewInfo): PlacedView =
        if (view.preview) Preview(view) else Running(typeId, view)

    private inner class Running(private val typeId: String, private val view: ViewInfo) :
        PlacedView {
        private val own = now().let { since ->
            RunningView(
                typeId, view.gridW to view.gridH, since,
                withPages = link.pageToldAt?.let { since - it < policies.pagesStartMs } ?: true,
                over = link.pages.value,
            )
        }

        init {
            running.update { it + own }
        }

        override fun leave() = running.update { it - own }

        override val spot: Flow<Spot> = combine(told(), link.page, display.on) { told, page, on ->
            val ground = told.ground
            Spot(
                visible = on && (ground != Ground.PAGE && !told.doubt || onPage(page)),
                ground = ground,
            )
        }.distinctUntilChanged()

        /**
         * What is behind the view: the page's while the profile is not known.
         *
         * When the rider leaves the ride's pages and comes back, the views from before still run
         * for a moment, and the new ones come after them as a drawer's would. The Karoo has just
         * told a page then. Such a view is in [Told.doubt] for [RidePolicies.drawerAfterMs]: on its
         * page as far as the drawing goes, with a ground that reads in a drawer too. So is one that
         * was on a page until the profile changed.
         */
        private fun told(): Flow<Told> = flow {
            var onPage = false
            val pages = link.pages.map { it?.let(::ProfilePages) }
            val grounds = combine(pages, running, link.lapAt) { profile, all, lap ->
                if (startedWith(lap, all)) own.drawer = Drawer.LAP
                profile to profile?.ground(own, all, policies.viewsApartMs)
            }
            emitAll(
                grounds.distinctUntilChanged().transformLatest { (profile, ground) ->
                    if (ground == null || ground == Ground.PAGE) {
                        onPage = onPage || ground != null
                        emit(Told(Ground.PAGE))
                    } else {
                        if (ground.drawer != null && (own.withPages && isOnAPage() || onPage)) {
                            emit(Told(Ground.EITHER, doubt = true))
                            delay(policies.drawerAfterMs)
                        }
                        emit(Told(ground))
                    }
                    if (ground != null) profile?.keep(own, ground)
                    if (ground == Ground.PAGE) {
                        // Until then another view can start that is on the page as likely.
                        delay(policies.viewsApartMs)
                        own.wasOnPage = true
                    }
                },
            )
        }

        /** Whether a page of the profile has the field, in any size. */
        private fun isOnAPage(): Boolean =
            link.pages.value?.all.orEmpty().any { typeId in it.ofType }

        /**
         * Whether the drawer of the lap opened with the view: it does so by itself at the first
         * one, and its views run on. So with one of them running since before, this view is not
         * there.
         */
        private fun startedWith(lap: Long?, all: List<RunningView>): Boolean =
            lap != null && own.since - lap in -policies.viewsApartMs..policies.lapStartMs &&
                all.none {
                    it.drawer == Drawer.LAP && !it.withPages &&
                        own.since - it.since > policies.viewsApartMs
                }

        private fun onPage(page: PageSnapshot?): Boolean =
            if (page == null) {
                policies.drawWhenPageUnknown
            } else {
                RidePageGrid(page.all).shows(
                    view = view.gridW to view.gridH,
                    own = page.ofType[typeId].orEmpty(),
                )
            }
    }

    /** What is behind a view. [doubt]: it may well be on a page after all. */
    private data class Told(val ground: Ground, val doubt: Boolean = false)

    /**
     * A view of the page editor or of the list of fields. A drawer has an editor too, and its views
     * are told apart from those of a page by nothing at all: only the rows a drawer's fields always
     * have say that it may be one.
     */
    private class Preview(view: ViewInfo) : PlacedView {
        override val spot: Flow<Spot> = flowOf(
            Spot(
                visible = true,
                ground = if (view.gridH == DRAWER_ROWS) Ground.EITHER else Ground.PAGE,
            ),
        )

        override fun leave() = Unit
    }
}

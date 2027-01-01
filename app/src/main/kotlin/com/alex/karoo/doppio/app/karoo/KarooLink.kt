package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The one connection to the Karoo, ref-counted. Every [acquire] has one [release]; a [release]
 * without a matching [acquire] does nothing, and a later [acquire] adds everything again.
 *
 * [profile], [page] and [pages] are `null` while nothing is known. Before the first event [ride] is
 * `IDLE` and [nav] is idle, with no route and no point of interest.
 */
interface KarooLink {
    fun acquire()

    fun release()

    /** The samples of the stream [typeId]: shared per type, subscribed again after an end. */
    fun stream(typeId: String): Flow<StreamSample>

    val profile: StateFlow<ProfileSnapshot?>
    val ride: StateFlow<RidePhase>
    val nav: StateFlow<NavSnapshot>

    /** The ride page on screen. */
    val page: StateFlow<PageSnapshot?>

    /**
     * When the Karoo told [page] last, by a clock that never steps back; `null` before the first
     * time. It does so when the ride's pages open and at each swipe, also when the page is the same
     * one again. When a drawer opens it says nothing.
     */
    val pageToldAt: Long?

    /** When the last lap began, by the same clock; `null` before the first one. */
    val lapAt: StateFlow<Long?>

    /**
     * All pages of the ride profile. What the rider has put in the drawers over them, those of a
     * climb, of a lap and of a workout, the Karoo does not tell (KE-230).
     */
    val pages: StateFlow<ToldPages?>
}

/**
 * All pages of the ride profile, as the Karoo told them once. Two tellings are never equal: it
 * tells the pages again when the rider has changed something else in the profile, such as a drawer.
 * After a change in the ride only the views of the changed field start again.
 */
class ToldPages(val all: List<PageSnapshot>)

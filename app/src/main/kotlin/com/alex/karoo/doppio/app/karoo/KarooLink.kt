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
 * [profile] and [page] are `null` while nothing is known. Before the first event [ride] is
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
    val page: StateFlow<PageSnapshot?>
}

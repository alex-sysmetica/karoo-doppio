package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.sun.Sun
import com.alex.karoo.doppio.app.core.values.RidePhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * What the look of the app's own pages hangs on besides the rider's pick (KE-176), for
 * `NightRule`: whether a ride is active ([ride]), whether the Karoo's ride pages are dark
 * ([theme]), and whether the sun is down at the last ride's [place], or else at the city of the
 * Karoo's time zone.
 */
class NightSource(
    private val theme: ThemeSource,
    private val ride: StateFlow<RidePhase>,
    private val locale: LocaleSource,
    private val place: () -> LastPlace?,
    private val clock: () -> Long,
) {
    /** As things are at this moment. */
    fun now(): NightNow = NightNow(
        riding = ride.value != RidePhase.IDLE,
        karoo = theme.reread() == Theme.DARK,
        sunDown = Sun.isDown(clock(), locale.zone(), place()),
    )

    /**
     * Says when to ask [now] again: the Karoo's ride pages turned, a ride began or ended, or a
     * minute went by, in which the sun may have. Collected only while a page is on screen.
     */
    val turns: Flow<Unit> = merge(
        theme.theme.map {},
        ride.map {},
        flow {
            while (true) {
                delay(LOOK_MS)
                emit(Unit)
            }
        },
    )

    private companion object {
        const val LOOK_MS = 60_000L
    }
}

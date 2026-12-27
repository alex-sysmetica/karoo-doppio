package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.NightRule
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.sun.Place
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.store.RuntimeStore
import io.hammerhead.karooext.models.DataType
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull

/**
 * Keeps where the last ride was, for Doppio's own sunset (KE-176): the Karoo gives its place in a
 * ride only. It asks once a ride, only while the rider's pick hangs on the sun, takes the first
 * place there is and stops listening. It asks again when the time zone changes in the ride, as the
 * place counts in its own zone alone. What it keeps is a whole degree and the zone, on the Karoo
 * alone.
 */
class PlaceKeeper(
    private val link: KarooLink,
    private val app: Flow<AppSettings>,
    private val locale: LocaleSource,
    private val runtime: RuntimeStore,
) {
    /** Runs until it is cancelled. */
    suspend fun run() {
        combine(link.ride, app) { ride, app -> ride != RidePhase.IDLE && NightRule.bySun(app) }
            .distinctUntilChanged()
            .collectLatest { asks ->
                if (!asks) return@collectLatest
                locale.timeChanges.map { locale.zone().id }.distinctUntilChanged()
                    .collectLatest { zone ->
                        val places = link.stream(DataType.Type.LOCATION).mapNotNull(::placeOf)
                        runtime.setPlace(LastPlace(places.first(), zone))
                    }
            }
    }

    /** The place of [sample]; `null` for one without a place, which can read 0 north, 0 east. */
    private fun placeOf(sample: StreamSample): Place? {
        val values = (sample as? StreamSample.Streaming)?.values ?: return null
        val lat = values[DataType.Field.LOC_LATITUDE]?.takeIf { it in -90.0..90.0 } ?: return null
        val lng =
            values[DataType.Field.LOC_LONGITUDE]?.takeIf { it in -180.0..180.0 } ?: return null
        if (lat == 0.0 && lng == 0.0) return null
        return Place(lat.roundToInt(), lng.roundToInt())
    }
}

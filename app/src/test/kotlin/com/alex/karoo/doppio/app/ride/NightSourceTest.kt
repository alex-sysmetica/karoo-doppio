package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.sun.LastPlace
import com.alex.karoo.doppio.app.core.sun.Place
import com.alex.karoo.doppio.app.core.values.RidePhase
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the look of the pages hangs on, as things are, and when it is asked again (KE-176). */
@OptIn(ExperimentalCoroutinesApi::class)
class NightSourceTest {
    private val theme = FakeTheme()
    private val ride = MutableStateFlow(RidePhase.IDLE)
    private val locale = FakeLocale().apply { timeZone = ZoneId.of("Europe/Berlin") }
    private var place: LastPlace? = null
    private var clock = at(12)
    private val source = NightSource(theme, ride, locale, { place }, { clock })

    /** [hour] in UTC on 21 December, when Berlin's sun sets at 14:54. */
    private fun at(hour: Int): Long =
        LocalDateTime.of(2026, 12, 21, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun aRideIsActiveWhileItIsRecordedOrPaused() {
        assertEquals(NightNow(), source.now())
        for (phase in listOf(RidePhase.RECORDING, RidePhase.PAUSED)) {
            ride.value = phase
            assertEquals(NightNow(riding = true), source.now())
        }
    }

    @Test
    fun theKaroosRidePagesAreReadEachTime() {
        theme.theme.value = Theme.DARK
        assertEquals(NightNow(karoo = true), source.now())
    }

    /** By the city of the zone; by the last ride's place where that is known. */
    @Test
    fun theSunIsDownWhereTheKarooIs() {
        clock = at(17)
        assertEquals(NightNow(sunDown = true), source.now())
        place = LastPlace(Place(lat = 28, lng = -16), "Europe/Berlin")
        assertEquals("Tenerife's sun is up still", NightNow(), source.now())
    }

    @Test
    fun itIsAskedAgainWhenTheKarooTurnsWhenARideBeginsAndEachMinute() = runTest {
        var asked = 0
        backgroundScope.launch { source.turns.collect { asked++ } }
        runCurrent()
        val first = asked
        theme.theme.value = Theme.DARK
        runCurrent()
        assertEquals(first + 1, asked)
        ride.value = RidePhase.RECORDING
        runCurrent()
        assertEquals(first + 2, asked)
        advanceTimeBy(60_001)
        assertEquals(first + 3, asked)
        advanceTimeBy(60_000)
        assertEquals(first + 4, asked)
    }
}

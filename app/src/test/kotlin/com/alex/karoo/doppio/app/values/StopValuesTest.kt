package com.alex.karoo.doppio.app.values

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.core.values.derived.BootTime
import com.alex.karoo.doppio.app.core.values.derived.DerivedSdkIds
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.karoo.StreamHub
import com.alex.karoo.doppio.app.ride.RecordingLog
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import com.alex.karoo.doppio.app.store.RuntimeStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The auto-switch values that lead to the next POI and then to the destination (KE-210), and what
 * the values of a POI say at the start of a loop. A rider at 7 m/s on a route of 80 km with POIs
 * at 15 and 32.6 km, in virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StopValuesTest {
    private val link = FakeKarooLink()

    /** The ride's distance, in m. */
    private var riddenM = 0.0

    /** The distance and the climb of one field, as they were sent. */
    private class Seen(val way: List<ShownReading>, val climb: List<ShownReading>) {
        val last: Pair<ShownReading, ShownReading> get() = way.last() to climb.last()
    }

    @Test
    fun bothTurnAtTheLastPoiAndSayNoDashes() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        left(60_000.0)
        assertShows(seen, TO_POI to 12_600.0, CLIMB_TO_POI to 176.0)
        ride(fromM = 47_460.0, seconds = 20)
        assertEquals(TO_DEST to CLIMB_LEFT, seen.last.first.id to seen.last.second.id)
        assertEquals(Reading.Live(47_320.0), seen.last.first.reading)
        for (list in listOf(seen.way, seen.climb)) {
            val turns = list.map { it.id }.zipWithNext().count { (a, b) -> a != b }
            assertEquals("$list", 1, turns)
            val gone = list.dropWhile { it.reading !is Reading.Live }
                .filter { it.reading !is Reading.Live }
            assertEquals("no dashes in between", emptyList<ShownReading>(), gone)
        }
    }

    /**
     * After a gap the rider can be far past the last POI in one step: the way to it has no number
     * then, a moment before the destination is on.
     */
    @Test
    fun aStepOverTheLastPoiSaysNoDashes() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        left(60_000.0)
        left(47_000.0)
        assertShows(seen, TO_DEST to 47_000.0, CLIMB_LEFT to 450.0)
        for (list in listOf(seen.way, seen.climb)) {
            val shown = list.dropWhile { it.reading !is Reading.Live }
            assertTrue("$shown", shown.all { it.reading is Reading.Live })
        }
    }

    /** One field can hold both: they never lead to two different places, not for a moment. */
    @Test
    fun bothAreAlwaysOnTheSameSide() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        for (m in listOf(60_000.0, 47_000.0, 20_000.0, 0.0, 79_900.0)) {
            sendLeft(m)
            repeat(250) {
                advanceTimeBy(1)
                runCurrent()
                val (way, climb) = seen.last
                assertEquals("$m left, $it ms", way.id == TO_DEST, climb.id in CLIMBS_LEFT)
            }
        }
    }

    /** The climb left comes by a stream of its own: its next number does not hold the turn up. */
    @Test
    fun aNumberThatComesMeanwhileDoesNotHoldTheTurnUp() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        left(60_000.0)
        sendLeft(47_000.0)
        advanceTimeBy(60)
        send(ValueIds.ELEVATION_REMAINING, 445.0)
        advanceTimeBy(45)
        runCurrent()
        assertShows(seen, TO_DEST to 47_000.0, CLIMB_LEFT to 445.0)
    }

    /** The climb is an auto-switch value itself: what goes out is the side it is on. */
    @Test
    fun theClimbShowsTheDescentWithItsOwnId() = runTest {
        start(ROUTE.copy(routeElevation = listOf(0.0 to 900.0, 80_000.0 to 100.0)))
        val seen = watch(hub())
        send(ValueIds.ELEVATION_REMAINING, 0.0)
        send(ValueIds.DESCENT_REMAINING, 600.0)
        left(60_000.0)
        assertShows(seen, TO_POI to 12_600.0, ValueIds.DOPPIO_DESCENT_TO_POI to 126.0)
        left(47_000.0)
        assertShows(seen, TO_DEST to 47_000.0, ValueIds.DESCENT_REMAINING to 600.0)
    }

    /** For up to a minute the Karoo says no distance: no POI is passed by that. */
    @Test
    fun aGapDoesNotTurnThem() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        ride(fromM = 60_000.0, seconds = 3)
        val before = seen.way.size
        repeat(66) {
            advanceTimeBy(1_000)
            send(ValueIds.DISTANCE, riddenM + 7 * it)
            left(null)
        }
        val inGap = seen.way.drop(before)
        assertTrue("$inGap", inGap.isNotEmpty() && inGap.all { it.id == TO_POI })
        assertTrue("it counts on", inGap.last().reading is Reading.Held)
    }

    /** The old distance to the destination stands for some seconds after another route starts. */
    @Test
    fun anotherRouteStartsOnItsPoi() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        left(47_000.0)
        left(28_000.0)
        assertEquals(TO_DEST, seen.last.first.id)
        val before = seen.way.size
        // On the new route the old distance is past its last POI.
        link.nav.value = ROUTE.copy(
            routeDistanceM = 50_000.0, poiDistancesM = listOf(15_000.0, 20_000.0), target = 2,
        )
        advanceTimeBy(1_000)
        left(28_000.0)
        left(null)
        left(49_000.0)
        val after = seen.way.drop(before)
        assertTrue("$after", after.all { it.id == TO_POI })
        assertShows(seen, TO_POI to 14_000.0, CLIMB_TO_POI to 280.0)
    }

    @Test
    fun aRouteWithoutPoisLeadsToTheDestination() = runTest {
        start(ROUTE.copy(poiDistancesM = emptyList()))
        val seen = watch(hub())
        left(60_000.0)
        assertShows(seen, TO_DEST to 60_000.0, CLIMB_LEFT to 450.0)
    }

    /** Without heights there is no climb to the POI, and the destination's is another number. */
    @Test
    fun aRouteWithoutAProfileKeepsTheClimbOnThePoi() = runTest {
        start(ROUTE.copy(routeElevation = emptyList()))
        val seen = watch(hub())
        left(60_000.0)
        assertEquals(TO_POI to CLIMB_TO_POI, seen.last.first.id to seen.last.second.id)
        assertEquals(Reading.NoData(Why.NO_POI_AHEAD), seen.last.second.reading)
        left(47_000.0)
        assertShows(seen, TO_DEST to 47_000.0, CLIMB_LEFT to 450.0)
    }

    /** The ride ends at the finish, and the navigation a moment after it. */
    @Test
    fun theEndOfTheRideDoesNotTurnThemBack() = runTest {
        start(ROUTE)
        val seen = watch(hub())
        left(40_000.0)
        left(900.0)
        ride(fromM = 21.0, seconds = 4)
        link.ride.value = RidePhase.IDLE
        advanceTimeBy(500)
        runCurrent()
        assertEquals(TO_DEST to CLIMB_LEFT, seen.last.first.id to seen.last.second.id)
    }

    /**
     * A stored Blend keeps the rule running while no page shows it: the rider passes the last POI
     * on another page, and the field comes back on the destination with its first word.
     */
    @Test
    fun aPinnedValueKnowsWhatWasPassedOnAnotherPage() = runTest {
        start(ROUTE)
        val hub = hub()
        hub.pin(setOf(WAY, CLIMB, ValueIds.SPEED))
        val jobs = ArrayList<Job>()
        val before = watch(hub, jobs)
        left(70_000.0)
        assertEquals(TO_POI, before.last.first.id)
        for (job in jobs) job.cancel()
        advanceTimeBy(ALL_CLOSED_MS)
        for (m in listOf(60_000.0, 40_000.0, 20_000.0, 100.0)) left(m)
        assertEquals("one for the rule alone", 1, collectors(TO_DEST))

        val after = watch(hub)
        assertEquals(setOf(TO_DEST), after.way.map { it.id }.toSet())
        assertEquals(setOf(CLIMB_LEFT), after.climb.map { it.id }.toSet())

        for (job in backgroundJobs) job.cancel()
        hub.pin(emptySet())
        advanceTimeBy(ALL_CLOSED_MS)
        assertEquals(0, collectors(TO_DEST))
    }

    // The start of a loop, where the Karoo says that nothing is left.

    /** As recorded: the whole way first, then 0 for minutes while the rider stands there. */
    @Test
    fun atTheStartOfALoopTheWayToThePoiStays() = runTest {
        start(LOOP)
        val hub = hub()
        val seen = watch(hub)
        val fixed = watchReading(hub, TO_POI)
        send(ValueIds.DISTANCE, riddenM)
        left(80_000.0)
        val whole = Reading.Live(15_000.0)
        assertEquals(whole, fixed.last())
        repeat(240) {
            advanceTimeBy(1_000)
            left(0.0)
            assertEquals("second $it", whole, fixed.last())
        }
        assertShows(seen, TO_POI to 15_000.0, CLIMB_TO_POI to 300.0)
        ride(fromM = 0.0, seconds = 10, leftOf = { 0.0 })
        assertEquals("less what is ridden", Reading.Live(14_930.0), fixed.last())
        left(79_900.0)
        assertEquals("the Karoo knows better", Reading.Live(14_900.0), fixed.last())
    }

    /** The first word on a route that starts under the rider's eyes. */
    @Test
    fun aRouteThatStartsWithItsEndIsWhole() = runTest {
        link.ride.value = RidePhase.RECORDING
        val fixed = watchReading(hub(), TO_POI)
        link.nav.value = LOOP
        left(null)
        left(0.0)
        assertEquals(Reading.Live(15_000.0), fixed.last())
    }

    /** Nobody saw the way before: the end can be true, and there is no POI ahead then. */
    @Test
    fun anEndThatIsTheFirstWordOnAnOldRouteIsBelieved() = runTest {
        start(LOOP)
        val fixed = watchReading(hub(), TO_POI)
        left(0.0)
        assertEquals(Reading.NoData(Why.NO_POI_AHEAD), fixed.last())
    }

    /** The rider had the time to ride there while no page showed a value of the way. */
    @Test
    fun anEndThatCanBeRiddenToIsBelieved() = runTest {
        start(LOOP)
        val hub = hub()
        val jobs = ArrayList<Job>()
        val first = watchReading(hub, TO_POI, jobs)
        left(70_000.0)
        assertEquals(Reading.Live(5_000.0), first.last())
        for (job in jobs) job.cancel()
        advanceTimeBy(3 * 3_600_000L)
        val later = watchReading(hub, TO_POI)
        left(0.0)
        assertEquals(Reading.NoData(Why.NO_POI_AHEAD), later.last())
    }

    /** A second ride on a finished loop that is still loaded starts at its start. */
    @Test
    fun aRideThatStartsOnAFinishedLoopHasTheWholeWay() = runTest {
        start(LOOP)
        val seen = watch(hub())
        for (m in listOf(60_000.0, 30_000.0, 900.0)) left(m)
        ride(fromM = 21.0, seconds = 4)
        assertEquals(TO_DEST, seen.last.first.id)
        link.ride.value = RidePhase.IDLE
        advanceTimeBy(60_000)
        link.ride.value = RidePhase.RECORDING
        left(0.0)
        assertShows(seen, TO_POI to 15_000.0, CLIMB_TO_POI to 300.0)
    }

    /** The same loop loaded again after its end, and after a day when it was broken off. */
    @Test
    fun aLoopThatIsLoadedAgainIsWhole() = runTest {
        for ((leftOver, hours) in listOf(0.0 to 0, 12_000.0 to 12)) {
            start(LOOP)
            val fixed = watchReading(hub(), TO_POI)
            for (m in listOf(60_000.0, 30_000.0, 12_000.0)) left(m)
            if (leftOver == 0.0) {
                left(900.0)
                ride(fromM = 21.0, seconds = 4)
            }
            link.nav.value = NO_WAY
            advanceTimeBy(hours * 3_600_000L + 1_000)
            link.nav.value = LOOP
            left(null)
            left(0.0)
            assertEquals("$leftOver left", Reading.Live(15_000.0), fixed.last())
        }
    }

    /**
     * A place on the way from the start of a loop, and back: what was ridden meanwhile was not on
     * the loop. The same when the loop is ended and loaded again a few minutes later.
     */
    @Test
    fun aLoopThatComesBackAfterAFewMinutesIsWhole() = runTest {
        val near = LOOP.copy(poiDistancesM = listOf(5_000.0))
        // So short that the rider could have ridden all of it meanwhile.
        val short = near.copy(routeDistanceM = 30_000.0)
        val between = listOf(PLACE.copy(onTheWay = true), NO_WAY)
        for (other in between) for (loop in listOf(LOOP, near, short)) {
            start(loop)
            val hub = hub()
            val seen = watch(hub)
            send(ValueIds.DISTANCE, riddenM)
            left(requireNotNull(loop.routeDistanceM))
            left(0.0)
            link.nav.value = other
            left(null)
            ride(fromM = 6_000.0, seconds = 800)
            link.nav.value = loop
            left(null)
            left(0.0)
            val poiM = loop.poiDistancesM.single()
            assertEquals("${other.kind}", TO_POI, seen.last.first.id)
            assertEquals("${other.kind}", Reading.Live(poiM), seen.last.first.reading)
            assertEquals(Reading.Live(poiM), watchReading(hub, TO_POI).last())
        }
    }

    /** The place on the way is at the finish: the route comes back at its true end. */
    @Test
    fun aRouteThatComesBackAtItsEndIsAtItsEnd() = runTest {
        start(LOOP)
        val seen = watch(hub())
        for (m in listOf(60_000.0, 30_000.0, 5_000.0)) left(m)
        link.nav.value = PLACE.copy(onTheWay = true)
        left(null)
        ride(fromM = 5_000.0, seconds = 660)
        link.nav.value = LOOP
        left(null)
        left(30.0)
        // What is left to climb counts from its next number on: the last one is of the way there.
        send(ValueIds.ELEVATION_REMAINING, 450.0)
        advanceTimeBy(150)
        runCurrent()
        assertShows(seen, TO_DEST to 30.0, CLIMB_LEFT to 450.0)
    }

    /**
     * What an auto-switch value reads of the way knows as well which POI the rider has left. It
     * hands that on to the fields that are opened later, as every value of the way does.
     */
    @Test
    fun aFieldThatIsOpenedBesideOneKnowsWhichPoiWasLeft() = runTest {
        start(ROUTE)
        val hub = hub()
        val fixed = watchReading(hub, TO_POI)
        for (m in listOf(15_040.0, 15_052.0)) left(80_000.0 - m)
        backgroundScope.launch { hub.shown(WAY).collect() }
        runCurrent()
        left(80_000.0 - 15_046.0)
        assertEquals("left", Reading.Live(17_554.0), fixed.last())
        for (m in listOf(15_020.0, 15_040.0)) left(80_000.0 - m)
        assertEquals("there again", Reading.Live(0.0), fixed.last())
        val later = watchReading(hub, ValueIds.DOPPIO_TIME_TO_POI)
        send(ValueIds.AVERAGE_SPEED, 8.0)
        left(80_000.0 - 15_040.0)
        assertEquals("opened there", Reading.Live(0.0), later.last())
    }

    /**
     * The place on the way is chosen in the last kilometre of the route: on the way back to it the
     * destination is still what comes next, not a POI that is long behind.
     */
    @Test
    fun theWayBackToTheLastKilometreLeadsToTheDestination() = runTest {
        start(LOOP)
        val seen = watch(hub())
        for (m in listOf(60_000.0, 30_000.0, 5_000.0, 700.0)) left(m)
        link.nav.value = PLACE.copy(onTheWay = true)
        left(null)
        ride(fromM = 5_000.0, seconds = 660)
        // The route comes back 600 m before its end, 300 m away.
        val back = NavSnapshot.WayBack(300.0, listOf(79_400.0))
        link.nav.value = LOOP.copy(wayBack = back)
        left(null)
        sendLeft(900.0, onRoute = 0.0)
        advanceTimeBy(250)
        send(ValueIds.ELEVATION_REMAINING, 12.0)
        advanceTimeBy(150)
        runCurrent()
        assertShows(seen, TO_DEST to 900.0, CLIMB_LEFT to 12.0)
    }

    /** The last distance of a route before it says nothing of the loop. */
    @Test
    fun aLoopAfterAnotherRouteIsWhole() = runTest {
        start(ROUTE)
        val fixed = watchReading(hub(), TO_POI)
        left(47_000.0)
        link.nav.value = LOOP
        left(null)
        left(0.0)
        assertEquals(Reading.Live(15_000.0), fixed.last())
    }

    /**
     * Another route instead of the loop, at the loop's start: the way that stood in for the 0 is
     * the loop's, and never the new route's.
     */
    @Test
    fun theWayOfALoopIsNotReadOnTheNextRoute() = runTest {
        val near = ROUTE.copy(routeDistanceM = 50_000.0, poiDistancesM = listOf(15_000.0))
        val far = ROUTE.copy(routeDistanceM = 120_000.0, poiDistancesM = listOf(20_000.0))
        for (next in listOf(near, far)) {
            start(LOOP)
            val hub = hub()
            val seen = watch(hub)
            val fixed = watchReading(hub, TO_POI)
            left(80_000.0)
            left(0.0)
            assertEquals(Reading.Live(15_000.0), fixed.last())
            link.nav.value = next.copy(target = 4)
            repeat(70) {
                advanceTimeBy(750)
                left(0.0)
                assertEquals("second $it", Reading.NoData(Why.NO_POI_AHEAD), fixed.last())
                assertEquals("second $it", TO_POI, seen.last.first.id)
            }
            left(null)
            left(requireNotNull(next.routeDistanceM))
            assertEquals(Reading.Live(next.poiDistancesM.single()), fixed.last())
        }
    }

    /** A distance that nobody saw before can still be the last route's. Nothing goes on from it. */
    @Test
    fun anOldDistanceIsNoneToGoOnFromAtALoopsStart() = runTest {
        link.ride.value = RidePhase.RECORDING
        val fixed = watchReading(hub(), TO_POI)
        link.nav.value = LOOP
        left(12_000.0)
        left(null)
        left(0.0)
        assertEquals(Reading.Live(15_000.0), fixed.last())
    }

    /** The start of a loop is on its last street too: the Karoo can count some metres there. */
    @Test
    fun theLastMetresAtTheStartOfALoopAreNoneEither() = runTest {
        start(LOOP)
        val fixed = watchReading(hub(), TO_POI)
        left(80_000.0)
        for (m in listOf(30.0, 0.0, 45.0, 65.0, 300.0, 30.0, 0.0)) {
            left(m)
            assertEquals("$m left", Reading.Live(15_000.0), fixed.last())
        }
        left(79_000.0)
        assertEquals(Reading.Live(14_000.0), fixed.last())
    }

    /** The rider changes the page while they stand at the start. */
    @Test
    fun aFieldThatIsOpenedAtTheStartOfALoopHasTheWholeWay() = runTest {
        start(LOOP)
        val hub = hub()
        val jobs = ArrayList<Job>()
        watchReading(hub, TO_POI, jobs)
        left(80_000.0)
        for (job in jobs) job.cancel()
        advanceTimeBy(ALL_CLOSED_MS)
        val later = watchReading(hub, TO_POI)
        left(0.0)
        assertEquals(Reading.Live(15_000.0), later.last())
    }

    /** A second ride counts its distance from 0 again: nothing was ridden since. */
    @Test
    fun aRideDistanceThatStartsAgainAddsNothingToTheWay() = runTest {
        start(LOOP)
        val fixed = watchReading(hub(), TO_POI)
        send(ValueIds.DISTANCE, 50_000.0)
        left(80_000.0)
        send(ValueIds.DISTANCE, 0.0)
        left(0.0)
        assertEquals(Reading.Live(15_000.0), fixed.last())
    }

    /** The last metres can come in one step. The POI at the end of the route is reached then. */
    @Test
    fun aTrueEndInOneStepIsBelieved() = runTest {
        start(LOOP.copy(poiDistancesM = listOf(79_990.0)))
        val fixed = watchReading(hub(), TO_POI)
        left(500.0)
        left(0.0)
        assertEquals(Reading.Live(0.0), fixed.last())
    }

    /** The last metres of a route are no jump: every POI is passed there. */
    @Test
    fun theTrueEndOfARouteIsBelieved() = runTest {
        start(LOOP)
        val hub = hub()
        val seen = watch(hub)
        val fixed = watchReading(hub, TO_POI)
        left(500.0)
        ride(fromM = 70.0, seconds = 10)
        assertEquals(Reading.NoData(Why.NO_POI_AHEAD), fixed.last())
        assertShows(seen, TO_DEST to 0.0, CLIMB_LEFT to 450.0)
    }

    private fun TestScope.start(way: NavSnapshot) {
        link.ride.value = RidePhase.RECORDING
        link.nav.value = way
        runCurrent()
    }

    private fun assertShows(seen: Seen, way: Pair<ValueId, Double>, climb: Pair<ValueId, Double>) {
        for ((expected, shown) in listOf(way to seen.last.first, climb to seen.last.second)) {
            assertEquals("$seen", expected.first, shown.id)
            assertEquals("${shown.id}", expected.second, (shown.reading as Reading.Live).value, 1.0)
        }
    }

    /** [seconds] at 7 m/s from [fromM] to the end; the Karoo says [leftOf] of what is left. */
    private fun TestScope.ride(
        fromM: Double,
        seconds: Int,
        leftOf: (Double) -> Double = { it },
    ) {
        for (second in 1..seconds) {
            advanceTimeBy(1_000)
            riddenM += 7
            send(ValueIds.DISTANCE, riddenM)
            left(leftOf((fromM - 7 * second).coerceAtLeast(0.0)))
        }
    }

    /** What the Karoo says is left, `null` for a point without the number, and a moment more. */
    private fun TestScope.left(m: Double?) {
        sendLeft(m)
        advanceTimeBy(250)
        runCurrent()
    }

    private fun TestScope.sendLeft(m: Double?, onRoute: Double = 1.0) {
        val keys = listOfNotNull(
            m?.let { LEFT.fieldId to it },
            DerivedSdkIds.FIELD_ON_ROUTE to onRoute,
        )
        link.send(LEFT.typeId, StreamSample.Streaming(keys.toMap()))
        runCurrent()
    }

    private fun TestScope.send(id: ValueId, value: Double) {
        val stream = streamOf(id)
        link.send(stream.typeId, StreamSample.Streaming(mapOf(stream.fieldId to value)))
        runCurrent()
    }

    private fun collectors(id: ValueId): Int =
        (link.stream(streamOf(id).typeId) as MutableSharedFlow<*>).subscriptionCount.value

    private val backgroundJobs = ArrayList<Job>()

    /** Both values, collected from now on, with 450 m up and 600 m down left of the route. */
    private fun TestScope.watch(hub: ValueHub, jobs: MutableList<Job> = backgroundJobs): Seen {
        val way = mutableListOf<ShownReading>()
        val climb = mutableListOf<ShownReading>()
        jobs += backgroundScope.launch { hub.shown(WAY).toList(way) }
        jobs += backgroundScope.launch { hub.shown(CLIMB).toList(climb) }
        runCurrent()
        send(ValueIds.ELEVATION_REMAINING, 450.0)
        send(ValueIds.DESCENT_REMAINING, 600.0)
        return Seen(way, climb)
    }

    private fun TestScope.watchReading(
        hub: ValueHub,
        id: ValueId,
        jobs: MutableList<Job> = backgroundJobs,
    ): List<Reading> {
        val seen = mutableListOf<Reading>()
        jobs += backgroundScope.launch { hub.reading(id).toList(seen) }
        runCurrent()
        return seen
    }

    private fun TestScope.hub() = ValueHub(
        link,
        TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen),
        RuntimeStore(MemoryKeyValue()),
        now = { testScheduler.currentTime },
        sinceBoot = { BootTime(1, testScheduler.currentTime) },
        backgroundScope,
        RecordingLog(),
    )

    private companion object {
        val WAY = ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST
        val CLIMB = ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST
        val TO_POI = ValueIds.DOPPIO_TO_POI
        val TO_DEST = ValueIds.DISTANCE_TO_DESTINATION
        val CLIMB_TO_POI = ValueIds.DOPPIO_ASCENT_TO_POI
        val CLIMB_LEFT = ValueIds.ELEVATION_REMAINING

        /** The two sides of the climb left of the route. */
        val CLIMBS_LEFT = setOf(CLIMB_LEFT, ValueIds.DESCENT_REMAINING)

        /**
         * Each flow outlives its last reader for a while, and there are four from a field to the
         * stream.
         */
        const val ALL_CLOSED_MS = StreamHub.STOP_AFTER_MS * 4 + 1

        fun streamOf(id: ValueId): SourceDef.Stream =
            ValueTableGen.rows.single { it.id == id }.source as SourceDef.Stream

        val LEFT = streamOf(TO_DEST)

        /** Up 20 m in each km to 15 km, 14 m in each km from there to 32.6 km, then down to 0. */
        val HEIGHTS = listOf(0.0 to 100.0, 15_000.0 to 400.0, 32_600.0 to 646.4, 80_000.0 to 0.0)
        val ROUTE = NavSnapshot(
            NavKind.ROUTE, 80_000.0, false, listOf(15_000.0, 32_600.0), HEIGHTS, target = 1,
        )

        /** A loop with one POI. */
        val LOOP = ROUTE.copy(poiDistancesM = listOf(15_000.0), target = 3)
        val NO_WAY = NavSnapshot(NavKind.IDLE, null, false, emptyList())
        val PLACE = NavSnapshot(NavKind.DESTINATION, null, false, emptyList(), target = 9)
    }
}

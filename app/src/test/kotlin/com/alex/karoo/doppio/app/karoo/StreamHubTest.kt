package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.ride.Counter
import com.alex.karoo.doppio.app.ride.RideLog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The link and its streams over [FakeKarooPort], in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class StreamHubTest {
    private val port = FakeKarooPort()
    private val log = CountingLog()

    @Test
    fun twoCollectorsShareOneConsumerPerType() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        val b = collect(link, SPEED)
        collect(link, HR)

        assertEquals(1, port.consumers(SPEED))
        assertEquals(1, port.count("stream $SPEED"))
        assertEquals(1, port.consumers(HR))

        port.sample(SPEED, point(7.0))
        runCurrent()
        assertEquals(listOf(point(7.0)), a.seen)
        assertEquals(listOf(point(7.0)), b.seen)
    }

    @Test
    fun aStreamClosesFiveSecondsAfterItsLastCollectorLeft() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        val b = collect(link, SPEED)
        a.job.cancel()
        advanceTimeBy(10_000)
        assertEquals(1, port.consumers(SPEED))

        b.job.cancel()
        advanceTimeBy(4_999)
        assertEquals(1, port.consumers(SPEED))
        advanceTimeBy(2)
        assertEquals(0, port.consumers(SPEED))
        assertEquals(1, port.count("remove $SPEED"))

        // A collector within the five seconds keeps the one consumer.
        collect(link, SPEED).job.cancel()
        advanceTimeBy(4_000)
        collect(link, SPEED)
        advanceTimeBy(10_000)
        assertEquals(1, port.consumers(SPEED))
        assertEquals(2, port.count("stream $SPEED"))
    }

    @Test
    fun aNewCollectorGetsTheLastSampleAtOnce() = runTest {
        val link = link()
        link.acquire()
        collect(link, SPEED)
        port.sample(SPEED, point(7.0))
        port.sample(SPEED, point(8.0))
        runCurrent()

        assertEquals(listOf(point(8.0)), collect(link, SPEED).seen)
    }

    @Test
    fun aClosedStreamKeepsNoSample() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        port.sample(SPEED, point(7.0))
        runCurrent()
        a.job.cancel()
        advanceTimeBy(6_000)

        val b = collect(link, SPEED)
        assertEquals(emptyList<StreamSample>(), b.seen)
        port.sample(SPEED, point(9.0))
        runCurrent()
        assertEquals(listOf(point(9.0)), b.seen)
    }

    @Test
    fun anEndSaysTheStreamIsLost() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        port.sample(SPEED, point(7.0))
        runCurrent()
        port.end(SPEED, "lost")
        runCurrent()

        assertEquals(listOf(point(7.0), StreamSample.Lost), a.seen)
    }

    /**
     * The Karoo's service went away: no open stream says a number any more, also to a collector
     * that comes now. The consumers stay, as the SDK registers them again itself: one more would
     * give each sample twice.
     */
    @Test
    fun aLostServiceLosesEveryStreamAndKeepsEveryConsumer() = runTest {
        val link = link()
        link.acquire()
        port.event(EventKind.PROFILE, PortEvent.Profile(PROFILE))
        port.event(EventKind.RIDE, PortEvent.Ride(RidePhase.RECORDING))
        port.event(EventKind.NAV, PortEvent.Nav(ROUTE))
        port.event(EventKind.PAGE, PortEvent.Page(PAGE))
        port.event(EventKind.PAGES, PortEvent.Pages(PAGES))
        val speed = collect(link, SPEED)
        val hr = collect(link, HR)
        port.service(up = true)
        port.sample(SPEED, point(7.0))
        port.sample(HR, point(120.0))
        runCurrent()
        port.service(up = false)
        runCurrent()
        assertEquals(listOf(point(7.0), StreamSample.Lost), speed.seen)
        assertEquals(listOf(point(120.0), StreamSample.Lost), hr.seen)
        assertEquals(listOf(StreamSample.Lost), collect(link, SPEED).seen)

        advanceTimeBy(120_000)
        port.service(up = true)
        port.sample(SPEED, point(8.0))
        runCurrent()
        assertEquals(listOf(point(7.0), StreamSample.Lost, point(8.0)), speed.seen)

        // The Karoo's own word for a silent stream comes through as it is.
        port.sample(SPEED, StreamSample.Idle)
        runCurrent()
        assertEquals(StreamSample.Idle, speed.seen.last())
        assertEquals(1, port.count("stream $SPEED"))
        assertEquals(1, port.consumers(SPEED))
        EventKind.entries.forEach { assertEquals(1, port.count("events $it")) }
        assertEquals(emptyList<Pair<Slot?, Counter>>(), log.counts)

        // What the Karoo said of the ride and the rider holds until it says it again.
        assertEquals(PROFILE, link.profile.value)
        assertEquals(RidePhase.RECORDING, link.ride.value)
        assertEquals(ROUTE, link.nav.value)
        assertEquals(PAGE, link.page.value)
        assertEquals(PAGES, link.pages.value)
    }

    @Test
    fun anEndedStreamSubscribesAgainAfterOneTwoFiveThenEveryThirtySeconds() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        for ((k, waitMs) in listOf(1_000L, 2_000L, 5_000L, 30_000L, 30_000L).withIndex()) {
            port.end(SPEED, if (k % 2 == 0) "error" else null)
            advanceTimeBy(waitMs - 1)
            runCurrent()
            assertEquals(k + 1, port.count("stream $SPEED"))
            assertEquals(k, log.counts.size)
            advanceTimeBy(2)
            assertEquals(k + 2, port.count("stream $SPEED"))
            assertEquals(List(k + 1) { null to Counter.RESUBSCRIBE }, log.counts)
        }

        port.sample(SPEED, point(7.0))
        runCurrent()
        assertEquals(point(7.0), a.seen.last())
        assertEquals(1, port.consumers(SPEED))
    }

    @Test
    fun aConsumerThatLivedThirtySecondsStartsTheScheduleAgain() = runTest {
        val link = link()
        link.acquire()
        collect(link, SPEED)
        repeat(3) {
            port.end(SPEED)
            advanceTimeBy(Resubscribe.waitMs(it) + 1)
        }
        assertEquals(4, port.count("stream $SPEED"))

        advanceTimeBy(30_000)
        port.end(SPEED)
        advanceTimeBy(1_001)
        assertEquals(5, port.count("stream $SPEED"))
    }

    @Test
    fun theFirstAcquireConnectsAndTheLastReleaseDisconnects() = runTest {
        val link = link()
        link.acquire()
        link.acquire()
        runCurrent()
        assertEquals(1, port.count("connect"))
        assertEquals(EventKind.entries.map { "events $it" }, port.calls.drop(1))

        link.release()
        assertEquals(0, port.count("disconnect"))
        link.release()
        assertEquals(1, port.count("disconnect"))
        assertFalse(port.connected)
    }

    /** A page that is told again is no new page, but the telling counts (KE-230). */
    @Test
    fun eachTellingOfThePageHasItsTime() = runTest {
        val link = link()
        link.acquire()
        assertNull(link.pageToldAt)
        advanceTimeBy(1_000)
        port.event(EventKind.PAGE, PortEvent.Page(PAGE))
        assertEquals(1_000L, link.pageToldAt)
        advanceTimeBy(500)
        port.event(EventKind.PAGE, PortEvent.Page(PAGE.copy()))
        assertEquals(1_500L, link.pageToldAt)
        assertNull(link.lapAt.value)
        port.event(EventKind.LAP, PortEvent.Lap)
        assertEquals(1_500L, link.lapAt.value)
        link.release()
        assertNull(link.pageToldAt)
        assertNull(link.lapAt.value)
    }

    /** Pages that are the same again are told all the same: a drawer may have changed (KE-230). */
    @Test
    fun eachTellingOfThePagesIsANewOne() = runTest {
        val link = link()
        link.acquire()
        val seen = mutableListOf<ToldPages?>()
        backgroundScope.launch { link.pages.collect { seen += it } }
        runCurrent()
        val told = List(2) { ToldPages(listOf(PAGE)) }
        told.forEach {
            port.event(EventKind.PAGES, PortEvent.Pages(it))
            runCurrent()
        }
        assertEquals(listOf(null) + told, seen)
    }

    @Test
    fun theLastReleaseEndsTheConnectionAndForgetsProfileAndPageBeforeItDisconnects() = runTest {
        val link = link()
        link.acquire()
        port.event(EventKind.PROFILE, PortEvent.Profile(PROFILE))
        port.event(EventKind.PAGE, PortEvent.Page(PAGE))
        port.event(EventKind.PAGES, PortEvent.Pages(PAGES))
        port.event(EventKind.RIDE, PortEvent.Ride(RidePhase.RECORDING))
        port.event(EventKind.NAV, PortEvent.Nav(ROUTE))
        assertEquals(PROFILE, link.profile.value)
        assertEquals(PAGE, link.page.value)
        assertEquals(PAGES, link.pages.value)

        var atDisconnect: List<Any?> = emptyList()
        port.onDisconnect = {
            // The consumers are still there, but nothing reaches the link any more.
            port.event(EventKind.PROFILE, PortEvent.Profile(PROFILE))
            port.event(EventKind.RIDE, PortEvent.Ride(RidePhase.PAUSED))
            atDisconnect = listOf(link.profile.value, link.page.value, link.ride.value)
        }
        link.release()

        assertEquals(listOf(null, null, RidePhase.RECORDING), atDisconnect)
        assertNull(link.profile.value)
        assertNull(link.page.value)
        assertNull(link.pages.value)
        // Ride and navigation keep what the Karoo last said.
        assertEquals(RidePhase.RECORDING, link.ride.value)
        assertEquals(ROUTE, link.nav.value)
    }

    @Test
    fun aStreamOfADroppedConnectionIsLostAndTakesNoMoreSamples() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        port.sample(SPEED, point(7.0))
        runCurrent()
        port.onDisconnect = { port.sample(SPEED, point(8.0)) }
        link.release()
        runCurrent()

        assertEquals(listOf(point(7.0), StreamSample.Lost), a.seen)
        advanceTimeBy(60_000)
        assertEquals(0, log.counts.size)
    }

    @Test
    fun aReleaseWithoutAnAcquireDoesNothing() = runTest {
        val link = link()
        link.release()
        assertEquals(emptyList<String>(), port.calls)

        link.acquire()
        link.release()
        link.release()
        link.acquire()
        assertEquals(listOf("connect", "disconnect", "connect"), port.calls.filter { "nect" in it })
        assertTrue(port.connected)
    }

    @Test
    fun anAcquireAfterAReleaseAddsEveryConsumerAgain() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        collect(link, HR)
        link.release()
        runCurrent()
        assertEquals(0, port.consumers(SPEED))

        link.acquire()
        runCurrent()
        assertEquals(1, port.consumers(SPEED))
        assertEquals(1, port.consumers(HR))
        EventKind.entries.forEach { assertEquals(1, port.consumers(it)) }
        assertEquals(2, port.count("events ${EventKind.RIDE}"))

        port.sample(SPEED, point(9.0))
        runCurrent()
        assertEquals(listOf(StreamSample.Lost, point(9.0)), a.seen)
    }

    @Test
    fun beforeTheFirstAcquireAStreamSaysNothing() = runTest {
        val a = collect(link(), SPEED)
        advanceTimeBy(60_000)
        assertEquals(emptyList<StreamSample>(), a.seen)
        assertEquals(emptyList<String>(), port.calls)
    }

    /** A place shared from the phone in the middle of a route, and the route again after it. */
    @Test
    fun aPlaceChosenOnARouteIsAPointOnTheWay() = runTest {
        val link = link()
        link.acquire()
        val place = NavSnapshot(NavKind.DESTINATION, null, false, emptyList())
        port.event(EventKind.NAV, PortEvent.Nav(place))
        assertEquals(place, link.nav.value)
        port.event(EventKind.NAV, PortEvent.Nav(ROUTE))
        repeat(2) {
            port.event(EventKind.NAV, PortEvent.Nav(place))
            assertEquals(place.copy(onTheWay = true), link.nav.value)
        }
        port.event(EventKind.NAV, PortEvent.Nav(ROUTE))
        assertEquals(ROUTE, link.nav.value)
    }

    @Test
    fun theEventsBecomeTheLinksState() = runTest {
        val link = link()
        assertEquals(RidePhase.IDLE, link.ride.value)
        assertEquals(NavSnapshot(NavKind.IDLE, null, false, emptyList()), link.nav.value)
        assertNull(link.profile.value)
        assertNull(link.page.value)
        assertNull(link.pages.value)

        link.acquire()
        port.event(EventKind.RIDE, PortEvent.Ride(RidePhase.PAUSED))
        port.event(EventKind.NAV, PortEvent.Nav(ROUTE))
        port.event(EventKind.PROFILE, PortEvent.Profile(PROFILE))
        port.event(EventKind.PAGE, PortEvent.Page(PAGE))
        port.event(EventKind.PAGES, PortEvent.Pages(PAGES))

        assertEquals(RidePhase.PAUSED, link.ride.value)
        assertEquals(ROUTE, link.nav.value)
        assertEquals(PROFILE, link.profile.value)
        assertEquals(PAGE, link.page.value)
        assertEquals(PAGES, link.pages.value)
    }

    @Test
    fun anEndedEventConsumerIsAddedAgainOnTheSameSchedule() = runTest {
        val link = link()
        link.acquire()
        for ((k, waitMs) in listOf(1_000L, 2_000L, 5_000L, 30_000L, 30_000L).withIndex()) {
            port.endEvents(EventKind.RIDE, if (k % 2 == 0) "error" else null)
            advanceTimeBy(waitMs - 1)
            runCurrent()
            assertEquals(0, port.consumers(EventKind.RIDE))
            assertEquals(k, log.counts.size)
            advanceTimeBy(2)
            assertEquals(1, port.consumers(EventKind.RIDE))
            assertEquals(List(k + 1) { null to Counter.RESUBSCRIBE }, log.counts)
        }
        assertEquals(6, port.count("events ${EventKind.RIDE}"))

        // A consumer that lived through the longest wait starts the schedule again.
        advanceTimeBy(30_000)
        port.endEvents(EventKind.RIDE)
        advanceTimeBy(1_001)
        assertEquals(1, port.consumers(EventKind.RIDE))

        port.event(EventKind.RIDE, PortEvent.Ride(RidePhase.RECORDING))
        assertEquals(RidePhase.RECORDING, link.ride.value)
    }

    /** An error and then a completion are one end: two listeners would never become one again. */
    @Test
    fun anEventConsumerThatEndsTwiceIsAddedAgainOnce() = runTest {
        val link = link()
        link.acquire()
        port.endEvents(EventKind.NAV, "error", thenCompletes = true)
        advanceTimeBy(1_001)
        assertEquals(1, port.consumers(EventKind.NAV))
        assertEquals(2, port.count("events ${EventKind.NAV}"))
        assertEquals(listOf(null to Counter.RESUBSCRIBE), log.counts)

        // The next end is the second in a row: 2 s.
        port.endEvents(EventKind.NAV, "error", thenCompletes = true)
        advanceTimeBy(1_999)
        assertEquals(0, port.consumers(EventKind.NAV))
        advanceTimeBy(2)
        assertEquals(1, port.consumers(EventKind.NAV))
    }

    /** No consumer is added after the Karoo dropped them all: it would live on unseen. */
    @Test
    fun aStreamThatEndedJustBeforeTheLastReleaseIsNotAddedAgain() = runTest {
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        port.end(SPEED)
        port.endEvents(EventKind.NAV)
        runCurrent()
        link.release()
        advanceTimeBy(120_000)

        assertEquals(1, port.count("stream $SPEED"))
        assertEquals(1, port.count("events ${EventKind.NAV}"))
        assertEquals(emptyList<Pair<Slot?, Counter>>(), log.counts)
        assertEquals(listOf(StreamSample.Lost), a.seen.distinct())
    }

    /** A consumer the Karoo's service cannot add is an end: Lost, then the schedule. */
    @Test
    fun aConsumerThatCannotBeAddedCountsAsAnEnd() = runTest {
        val link = link()
        link.acquire()
        port.failNextAdd = IllegalStateException("service died")
        val a = collect(link, SPEED)
        assertEquals(listOf(StreamSample.Lost), a.seen)
        assertEquals(0, port.consumers(SPEED))
        assertEquals(listOf("stream.add type=$SPEED"), log.errors)

        advanceTimeBy(1_001)
        assertEquals(1, port.consumers(SPEED))
        assertEquals(listOf(null to Counter.RESUBSCRIBE), log.counts)
        port.sample(SPEED, point(7.0))
        runCurrent()
        assertEquals(listOf(StreamSample.Lost, point(7.0)), a.seen)
    }

    @Test
    fun anEventConsumerThatCannotBeAddedIsAddedAgain() = runTest {
        val link = link()
        port.failNextAdd = IllegalStateException("service died")
        link.acquire()
        assertEquals(0, port.consumers(EventKind.RIDE))
        assertEquals(1, port.consumers(EventKind.NAV))
        assertEquals(listOf("events.add kind=${EventKind.RIDE}"), log.errors)

        advanceTimeBy(1_001)
        assertEquals(1, port.consumers(EventKind.RIDE))
        assertEquals(listOf(null to Counter.RESUBSCRIBE), log.counts)
    }

    @Test
    fun aDisconnectThatThrowsStillEndsTheConnection() = runTest {
        val link = link()
        link.acquire()
        port.event(EventKind.PROFILE, PortEvent.Profile(PROFILE))
        port.failDisconnect = IllegalStateException("not bound")
        link.release()

        assertNull(link.profile.value)
        assertEquals(listOf("link.disconnect"), log.errors)
        link.acquire()
        assertEquals(2, port.count("connect"))
    }

    // The debug log.

    /** The keys of a stream, never its numbers: a stream could carry where the ride is. */
    @Test
    fun theDebugLogHasEachChangeOfAStreamWithoutItsNumbers() = runTest {
        log.recording = 1
        val link = link()
        link.acquire()
        val a = collect(link, SPEED)
        val samples = listOf(
            StreamSample.Searching,
            StreamSample.Streaming(mapOf("B" to 81_234.5, "A" to 7.25)),
            StreamSample.Streaming(mapOf("B" to 81_235.5, "A" to 7.5)),
            StreamSample.Streaming(mapOf("A" to 7.75)),
        )
        samples.forEach { port.sample(SPEED, it) }
        runCurrent()
        port.end(SPEED, "no\nmore")
        runCurrent()
        assertEquals(
            listOf(
                "stream.add $SPEED",
                "stream $SPEED Searching",
                "stream $SPEED Streaming keys=[A, B]",
                "stream $SPEED Streaming keys=[A]",
                "stream.end $SPEED msg=no more again=1000",
            ),
            log.details.filter { it.startsWith("stream") },
        )
        a.job.cancel()
    }

    /** Its number is out of the log in any case, and here the moment it changes would tell. */
    @Test
    fun theDebugLogHasNothingOfWhatAnUntoldStreamSends() = runTest {
        log.recording = 1
        val untold = mapOf(SPEED to setOf("A", "B"))
        val link = LiveKarooLink(port, backgroundScope, log, untold) { testScheduler.currentTime }
        link.acquire()
        val a = collect(link, SPEED)
        port.sample(SPEED, StreamSample.Streaming(mapOf("A" to 7.25, "B" to 1.0)))
        port.sample(SPEED, StreamSample.Streaming(mapOf("B" to 1.0)))
        port.sample(SPEED, StreamSample.Idle)
        runCurrent()
        assertEquals(StreamSample.Idle, a.seen.last())
        fun lines() = log.details.filter { it.startsWith("stream") }
        assertEquals(listOf("stream.add $SPEED"), lines())

        // A Karoo that names a key in another way: the value would stay without a number. Once.
        for (values in listOf(mapOf("C" to 7.25, "B" to 1.0), mapOf("B" to 1.0))) {
            repeat(2) { port.sample(SPEED, StreamSample.Streaming(values)) }
        }
        port.sample(SPEED, StreamSample.Streaming(mapOf("C" to 7.5, "B" to 1.0)))
        assertEquals("stream $SPEED Streaming keys=[B, C]", lines().last())
        assertEquals(2, lines().size)
        a.job.cancel()
    }

    @Test
    fun theDebugLogHasTheConnectionAndItsConsumers() = runTest {
        log.recording = 1
        val link = link()
        link.acquire()
        link.acquire()
        link.release()
        link.release()
        assertEquals(
            listOf("link.acquire users=1") +
                EventKind.entries.map { "events.add $it try=1" } +
                listOf("link.acquire users=2", "link.release users=1", "link.release users=0"),
            log.details,
        )
    }

    private fun TestScope.link() =
        LiveKarooLink(port, backgroundScope, log, untold = emptyMap()) { testScheduler.currentTime }

    /** What one collector of [typeId] has seen so far. */
    private class Seen(val seen: MutableList<StreamSample>, val job: Job)

    private fun TestScope.collect(link: KarooLink, typeId: String): Seen {
        val seen = mutableListOf<StreamSample>()
        val job = backgroundScope.launch { link.stream(typeId).toList(seen) }
        runCurrent()
        return Seen(seen, job)
    }

    /** The counts and the error lines, in order. */
    private class CountingLog : RideLog {
        val counts = mutableListOf<Pair<FieldPlace?, Counter>>()
        val errors = mutableListOf<String>()
        val details = mutableListOf<String>()
        override var recording = 0

        @Synchronized
        override fun d(msg: () -> String) {
            if (recording != 0) details += msg()
        }

        override fun i(msg: String) = Unit

        override fun w(msg: String) = Unit

        @Synchronized
        override fun e(msg: String, t: Throwable?) {
            errors += msg
        }

        @Synchronized
        override fun count(slot: FieldPlace?, c: Counter) {
            counts += slot to c
        }
    }

    private companion object {
        const val SPEED = "TYPE_SPEED_ID"
        const val HR = "TYPE_HEART_RATE_ID"

        val PROFILE = ProfileSnapshot(
            UnitPrefs(UnitSystem.METRIC, UnitSystem.IMPERIAL),
            ZoneCounts(hr = 5, power = 7),
        )
        val PAGES = ToldPages(emptyList())

        val PAGE = PageSnapshot(
            all = listOf(60 to 30, 30 to 15),
            ofType = mapOf("TYPE_EXT::ext::field" to listOf(60 to 30)),
        )
        val ROUTE = NavSnapshot(NavKind.ROUTE, 80_000.0, false, listOf(15_000.0))

        fun point(value: Double) = StreamSample.Streaming(mapOf("FIELD_SPEED_ID" to value))
    }
}

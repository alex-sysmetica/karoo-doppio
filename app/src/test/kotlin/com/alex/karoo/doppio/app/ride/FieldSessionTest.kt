package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.CaptureTap
import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.RingBell
import com.alex.karoo.doppio.app.TapTarget
import com.alex.karoo.doppio.app.capture.CaptureRequest
import com.alex.karoo.doppio.app.capture.CaptureState
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.CaptureSigns
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FakeMetrics
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.FixtureMetrics
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.field.WaitingPlan
import com.alex.karoo.doppio.app.core.field.ZoneBars
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.core.values.ZoneLimits
import com.alex.karoo.doppio.app.core.values.ZoneRule
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.karoo.ToldPages
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import com.alex.karoo.doppio.app.store.RuntimeStore
import com.alex.karoo.doppio.app.values.ValueHub
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * One ride session in virtual time, with real plans of an engine and a fake sink: never blank,
 * never too soon, the first frame within one pacer window.
 *
 * Every case runs twice, over [Measured.FAKE] and over [Measured.RECORDED]. What they prove is
 * time and failure, not sizes, so [FakeMetrics] is enough, and it is there in every clone. The
 * recorded measurements are not: without them that half is skipped.
 *
 * Happy paths draw Baseline in the default style, in the cell 238x126, with readings that
 * format to texts the fixtures measured, and assert that the safe plan drew nothing: a text the
 * fixtures never measured would hide as a safe plan. Every case builds its own engine, so the
 * engine's cache hides no throw.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class FieldSessionTest(private val measured: Measured) {

    /** Where the engine's measurements come from. */
    enum class Measured {
        FAKE { override fun metrics() = FakeMetrics },
        RECORDED { override fun metrics() = recorded() };

        abstract fun metrics(): FieldMetrics
    }

    // The stand-in of a late first frame (KE-198).

    @Test
    fun aFieldThatIsOnTimeShowsNoStandIn() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        advance(5_000)
        assertEquals(emptyList<Long>(), rig.sink.standIns.map { it.at })
        rig.assertHappy()
    }

    @Test
    fun aLateFieldShowsItsNameAndGreyShapesAndItsFirstFrameDoesNotWaitForThem() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.lane.busy = true
        rig.start()
        advance(STAND_IN_MS - 1)
        assertTrue(rig.sink.standIns.isEmpty())
        advance(1)
        val standIn = rig.sink.standIns.single()
        assertEquals(STAND_IN_MS, standIn.at)
        val (names, shapes) = standIn.frame.plan.ops.partition { it is DrawOp.Line }
        assertEquals(hostName(Slot(1)), (names.single() as DrawOp.Line).text)
        assertTrue(shapes.all { it is DrawOp.Box && it.role == ColourRole.Text })
        assertTrue(standIn.frame.plan.headerBandPx > 0)
        assertEquals("", standIn.frame.description)
        assertNull(standIn.frame.tap)
        assertEquals(1, rig.log.details.count { "view.standin" in it })

        advance(10)
        rig.lane.busy = false
        runCurrent()
        assertEquals(listOf(STAND_IN_MS + 10), rig.sink.times)
        advance(5_000)
        assertEquals(1, rig.sink.standIns.size)
        assertEquals(0, rig.log.count(Counter.TOO_SOON))
        assertEquals(rig.sink.frames.size, rig.log.count(Counter.FRAME))
        rig.assertHappy()
    }

    @Test
    fun aFrameThatIsReadyDropsAStandInThatIsStillPainted() = runTest {
        val rig = rig(HR_PAIR)
        rig.sink.standInMs = 20
        rig.lane.busy = true
        rig.start()
        advance(STAND_IN_MS + 10)
        rig.lane.busy = false
        runCurrent()
        advance(5_000)
        assertEquals(STAND_IN_MS + 10, rig.sink.times.first())
        assertTrue(rig.sink.standIns.isEmpty())
        rig.assertHappy()
    }

    /** The Karoo starts the fields of all pages at once: only those on screen may draw. */
    @Test
    fun aFieldOfAnotherPageHasNoStandInUntilItsPageIsOnScreen() = runTest {
        val rig = rig(HR_PAIR)
        rig.place.shown.value = false
        rig.lane.busy = true
        rig.start()
        advance(5_000)
        assertTrue(rig.sink.standIns.isEmpty())

        // A page that is only passed by shows none either.
        rig.place.shown.value = true
        advance(STAND_IN_MS - 1)
        rig.place.shown.value = false
        advance(5_000)
        assertTrue(rig.sink.standIns.isEmpty())

        // What it shows is the Blend of now, not of the start.
        rig.store.edit { field(Slot(1)) { it.copy(second = null) } }
        rig.place.shown.value = true
        advance(STAND_IN_MS)
        // The name, an icon and two digits.
        assertEquals(4, rig.sink.standIns.single().frame.plan.ops.size)
        rig.lane.busy = false
        runCurrent()
        assertEquals(1, rig.sink.frames.size)
        rig.assertHappy()
    }

    @Test
    fun theStandInHasTheShapesOfTheBlendsStyleInTheThemeOfNow() = runTest {
        for (second in listOf(ValueIds.AVERAGE_HR, null)) for (layout in Layout.entries) {
            val cfg = FieldConfig(main = ValueIds.HEART_RATE, second = second)
            val rig = rig(cfg)
            rig.store.edit { style { it.copy(layout = layout) } }
            rig.lane.busy = true
            rig.start()
            rig.theme.theme.value = Theme.DARK
            advance(STAND_IN_MS)
            val shown = rig.sink.standIns.single().frame
            val style = FieldAssembler.style(rig.store.style.value, rig.store.app.value)
            val cell = CellTableGen.byKey("238x126")!!
            val shapes = WaitingPlan.of(
                cell, style, second != null, hostName(Slot(1)), FakeMetrics, FieldTokensGen,
            )
            assertEquals(shapes, shown.plan)
            assertEquals(Fill.Solid(0xFFFFFFFF.toInt()), shown.palette.fill(ColourRole.Text))
        }
    }

    /** A Blend with a style of its own (KE-199) waits in its own layout, not in that of the rest. */
    @Test
    fun theStandInHasTheShapesOfTheStyleOfItsOwn() = runTest {
        fun waiting(rig: Rig): FieldFrame {
            rig.lane.busy = true
            rig.start()
            advance(STAND_IN_MS)
            return rig.sink.standIns.single().frame
        }
        val own = StylePatch(layout = Layout.HEADER, colour = ColourId("raspberry"))
        val mine = waiting(rig(HR_PAIR.copy(style = own)))
        val header = rig(HR_PAIR)
        header.store.edit {
            style { it.copy(layout = Layout.HEADER, colour = ColourId("raspberry")) }
        }
        val all = waiting(header)
        assertEquals(all.plan, mine.plan)
        for (role in listOf(ColourRole.Text, ColourRole.MainIcon)) {
            assertEquals(all.palette.fill(role), mine.palette.fill(role))
        }
        assertNotEquals(waiting(rig(HR_PAIR)).plan, mine.plan)
    }

    /** The stand-in's name is the one the Karoo shows until then: its own string, in capitals. */
    @Test
    fun theStandInsNameIsTheOneTheKarooReads() {
        val files = mapOf(
            false to "src/main/res/values/strings_host.xml",
            true to "src/debug/res/values/strings_dev_host.xml",
        )
        for ((dev, file) in files) {
            val host = File(file).readText()
            for (n in 1..Blends.COUNT) {
                val name = Regex("<string name=\"host_blend_$n\">(.*)</string>").find(host)
                assertEquals(name?.groupValues?.get(1)?.uppercase(), hostName(Slot(n), dev))
            }
        }
    }

    @Test
    fun aBlendWithNothingToWaitForAPreviewAndAClosedFieldHaveNoStandIn() = runTest {
        val empty = rig(FieldConfig())
        val newer = rig(HR_PAIR.copy(second = ValueId("from-a-newer-build")))
        val preview = rig(HR_PAIR, view = VIEW.copy(preview = true))
        val closed = rig(HR_PAIR)
        val rigs = listOf(empty, newer, preview, closed)
        for (rig in rigs) {
            rig.lane.busy = true
            rig.start()
        }
        closed.session.close()
        advance(5_000)
        for (rig in rigs) assertTrue(rig.sink.standIns.isEmpty())
    }

    @Test
    fun aStandInThatFailsCostsNoFrame() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.sink.throwStandIn = true
        rig.lane.busy = true
        rig.start()
        advance(STAND_IN_MS)
        assertTrue(rig.log.details.any { "frame.failed" in it && "at=standIn" in it })
        assertTrue(rig.log.details.none { "view.standin" in it })
        rig.lane.busy = false
        runCurrent()
        assertEquals(listOf(STAND_IN_MS), rig.sink.times)
        assertFalse(rig.closed)
        rig.assertHappy()
    }

    // The first frame and the gate.

    @Test
    fun theFirstFrameGoesOutInOneWindowWhenNoStreamEmits() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.HEART_RATE))
        rig.start()
        assertEquals(listOf(0L), rig.sink.times)
        assertEquals("HR, --", rig.sink.last.description)
        advance(900)
        assertEquals(1, rig.sink.frames.size)
        rig.assertHappy()
    }

    /** The numbers come a moment after the view: the first frame has them. */
    @Test
    fun theFirstFrameWaitsAMomentForTheNumbers() = runTest {
        val rig = rig(HR_PAIR, policies = RidePolicies())
        rig.start()
        advance(60)
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(40)
        assertEquals("only one of the two is there", emptyList<Long>(), rig.sink.times)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        assertEquals(listOf(100L), rig.sink.times)
        assertEquals("HR, 142, 136", rig.sink.last.description)
        rig.assertHappy()
    }

    /** A sensor that stays silent holds its field up once, and for a quarter of a second. */
    @Test
    fun aValueThatStaysSilentHoldsTheFirstFrameUpOnce() = runTest {
        val rig = rig(HR_PAIR, policies = RidePolicies())
        rig.start()
        advance(100)
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(149)
        assertEquals(emptyList<Long>(), rig.sink.times)
        advance(1)
        assertEquals(listOf(250L), rig.sink.times)
        assertEquals("HR, 142, --", rig.sink.last.description)
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(920)
        assertEquals(listOf(250L, 1_170L), rig.sink.times)
    }

    /** Numbers that take longer than usual: grey shapes until they come, never `--` first. */
    @Test
    fun aFieldThatWaitsForItsNumbersShowsItsStandInMeanwhile() = runTest {
        val rig = rig(HR_PAIR, policies = RidePolicies())
        rig.start()
        advance(STAND_IN_MS)
        assertEquals(STAND_IN_MS, rig.sink.standIns.single().at)
        advance(100)
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        assertEquals(listOf(STAND_IN_MS + 100), rig.sink.times)
        assertEquals("HR, 142, 136", rig.sink.last.description)
        assertEquals(1, rig.sink.standIns.size)
        rig.assertHappy()
    }

    /** A route is loaded, and the way still to go comes a moment after the view. */
    @Test
    fun theFirstFrameWaitsForTheStreamOfAValueDoppioWorksOut() = runTest {
        val rig = rig(FieldConfig(ValueIds.DOPPIO_TO_POI), policies = RidePolicies())
        rig.link.ride.value = RidePhase.RECORDING
        rig.link.nav.value = NavSnapshot(NavKind.ROUTE, 80_000.0, false, listOf(32_600.0))
        rig.start()
        advance(60)
        assertEquals(emptyList<Long>(), rig.sink.times)
        val way = CATALOGUE.byId(ValueIds.DISTANCE_TO_DESTINATION)!!.source as SourceDef.Stream
        val point = mapOf(way.fieldId to 60_000.0, "FIELD_ON_ROUTE_ID" to 1.0)
        rig.link.send(way.typeId, StreamSample.Streaming(point))
        runCurrent()
        assertEquals(listOf(60L), rig.sink.times)
        assertTrue(rig.sink.last.description, "12.6" in rig.sink.last.description)
    }

    /** The lap's number says "2" a moment after the view: "No laps yet" was never true. */
    @Test
    fun theFirstFrameOfALastLapValueWaitsForTheLapsNumber() = runTest {
        val rig = rig(FieldConfig(ValueIds.AVERAGE_HR_LAST_LAP), policies = RidePolicies())
        rig.link.ride.value = RidePhase.RECORDING
        rig.start()
        rig.send(ValueIds.AVERAGE_HR_LAST_LAP, 136.0)
        advance(60)
        assertEquals(emptyList<Long>(), rig.sink.times)
        rig.send(ValueIds.LAP_NUMBER, 2.0)
        assertEquals(listOf(60L), rig.sink.times)
        assertTrue(rig.sink.last.description, "136" in rig.sink.last.description)
    }

    /** At night the next sunrise comes before the next sunset, whichever answers first. */
    @Test
    fun theFirstFrameOfAnAutoSwitchValueHasTheRightSide() = runTest {
        val rise = 1_796_626_860_000.0
        val answers = listOf(ValueIds.SUNSET to rise + 28_380_000, ValueIds.SUNRISE to rise)
        for (order in listOf(answers, answers.reversed())) {
            val rig = rig(FieldConfig(ValueIds.DOPPIO_AUTO_SUN), policies = RidePolicies())
            rig.start()
            for ((id, at) in order) {
                advance(15)
                rig.send(id, at)
            }
            assertEquals(emptyList<Long>(), rig.sink.times)
            advance(200)
            assertEquals(1, rig.sink.frames.size)
            assertTrue(rig.sink.last.description, "SUNRISE" in rig.sink.last.description)
        }
    }

    /** The field keeps its old Blend until the new one has its numbers. */
    @Test
    fun aBlendChangedInARunningFieldWaitsForItsNumbersToo() = runTest {
        val rig = rig(HR_PAIR, policies = RidePolicies())
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(3_000)
        val frames = rig.sink.frames.size
        rig.store.edit { field(Slot(1)) { it.copy(second = ValueIds.CADENCE) } }
        advance(100)
        assertEquals(frames, rig.sink.frames.size)
        rig.send(ValueIds.CADENCE, 88.0)
        assertEquals(frames + 1, rig.sink.frames.size)
        assertEquals("HR, 142, 88", rig.sink.last.description)

        // Another look of the same values waits for nothing.
        advance(2_000)
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) } }
        runCurrent()
        assertEquals(testScheduler.currentTime, rig.sink.times.last())
    }

    /** A field that is on a page the rider leaves and comes back to waits from then on. */
    @Test
    fun theWaitForTheNumbersStartsWhenTheFieldIsOnScreen() = runTest {
        val rig = rig(HR_PAIR, policies = RidePolicies())
        rig.place.shown.value = false
        rig.start()
        advance(60_000)
        rig.place.shown.value = true
        runCurrent()
        assertEquals(emptyList<Long>(), rig.sink.times)
        advance(249)
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        assertEquals(listOf(60_249L), rig.sink.times)
        assertEquals("HR, 142, 136", rig.sink.last.description)
    }

    @Test
    fun noTwoStampsAreCloserThanTheGap() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        repeat(40) { i ->
            rig.send(ValueIds.HEART_RATE, if (i % 2 == 0) 142.0 else 143.0)
            rig.send(ValueIds.AVERAGE_HR, if (i % 3 == 0) 136.0 else 133.0)
            advance(250)
        }
        val gaps = rig.sink.stamps.zipWithNext { a, b -> b - a }
        assertTrue("gaps $gaps", gaps.all { it >= 920 })
        assertTrue(rig.sink.frames.size >= 10)
        assertEquals(0, rig.log.count(Counter.TOO_SOON))
        assertEquals(rig.sink.frames.size, rig.log.count(Counter.FRAME))
        rig.assertHappy()
    }

    @Test
    fun theFrameSentIsTheLatest() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(100)
        // Inside the gate: three main values, only the last one goes out.
        listOf(141.0, 143.0, 142.0).forEach {
            rig.send(ValueIds.HEART_RATE, it)
            advance(100)
        }
        advance(920)
        assertEquals(listOf(0L, 920L), rig.sink.times)
        assertEquals("HR, 142, 136", rig.sink.last.description)
        rig.assertHappy()
    }

    // Main-led.

    @Test
    fun aSecondValueAloneWaitsForTheNextMainFrame() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(2_000)
        assertEquals(listOf(0L, 920L), rig.sink.times)

        // The gate is open, but the second value alone waits its lag.
        rig.send(ValueIds.AVERAGE_HR, 133.0)
        advance(799)
        assertEquals(2, rig.sink.frames.size)
        advance(1)
        assertEquals(listOf(0L, 920L, 2_800L), rig.sink.times)
        assertEquals("HR, 142, 133", rig.sink.last.description)

        // A main change takes a waiting second value along at once.
        advance(2_000)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(300)
        rig.send(ValueIds.HEART_RATE, 143.0)
        assertEquals(5_100L, rig.sink.times.last())
        assertEquals("HR, 143, 136", rig.sink.last.description)
        rig.assertHappy()
    }

    /** The main value stands, and the Karoo's seconds come up to a tenth early or late. */
    @Test
    fun aRunningTimeAsTheSecondValueSkipsNoSecond() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.HEART_RATE, second = ValueIds.RIDE_TIME))
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        val early = listOf(0L, 100L, 40L, 90L, 10L, 60L)
        for (second in 1..60) {
            val at = second * 1_000L - early[second % early.size]
            advance(at - testScheduler.currentTime)
            rig.send(ValueIds.RIDE_TIME, 600_000.0 + second * 1_000)
        }
        advance(3_000)
        val seen = rig.sink.frames.map { it.frame.description.substringAfterLast(", ") }.distinct()
        val seconds = (1..60).map { "%d:%02d".format(10 + it / 60, it % 60) }
        assertEquals(seconds, seen - "--")
        rig.assertHappy()
    }

    /** The heart rate moves as well, and its moment drifts through that of the clock. */
    @Test
    fun aRunningTimeBesideAMovingNumberSkipsNoSecond() = runTest {
        assumeTrue("no recorded numbers", measured == Measured.FAKE)
        val rig = rig(FieldConfig(main = ValueIds.HEART_RATE, second = ValueIds.RIDE_TIME))
        rig.start()
        val told = (1..120).map { it * 1_000L to it } + (1..115).map { it * 1_040L to null }
        for ((at, second) in told.sortedBy { it.first }) {
            advance(at - testScheduler.currentTime)
            if (second != null) {
                rig.send(ValueIds.RIDE_TIME, 600_000.0 + second * 1_000)
            } else {
                rig.send(ValueIds.HEART_RATE, 100.0 + at / 1_040)
            }
        }
        advance(3_000)
        val seen = rig.sink.frames.map { it.frame.description.substringAfterLast(", ") }.distinct()
        assertEquals((1..120).map { "%d:%02d".format(10 + it / 60, it % 60) }, seen - "--")
        rig.assertHappy()
    }

    // A number and its second value in one frame.

    /** The first number of each of [ids], and time for the frames of the start to go by. */
    private fun TestScope.settle(rig: Rig, vararg ids: Pair<ValueId, Double>) {
        rig.start()
        for ((id, number) in ids) rig.send(id, number)
        advance(3_000)
    }

    /** When the field first said [text]. */
    private fun Rig.saidAt(text: String): Long =
        sink.frames.first { text in it.frame.description }.at

    /**
     * The Karoo sends the average a moment after its number. A frame between the two would need
     * another one a gap later, which holds the next numbers back.
     */
    @Test
    fun aNumberAndItsAverageGoOutInOneFrame() = runTest {
        assumeTrue("no recorded numbers", measured == Measured.FAKE)
        val rig = rig(HR_PAIR)
        settle(rig, ValueIds.HEART_RATE to 119.0, ValueIds.AVERAGE_HR to 99.0)
        val due = LinkedHashMap<String, Long>()
        for (i in 0 until 60) {
            val after = AVERAGE_AFTER[i % AVERAGE_AFTER.size]
            due["HR, ${120 + i}, ${100 + i}"] = testScheduler.currentTime + after
            rig.send(ValueIds.HEART_RATE, 120.0 + i)
            advance(after)
            rig.send(ValueIds.AVERAGE_HR, 100.0 + i)
            advance(1_040 - after)
        }
        // The first beat shows that the two come together.
        for ((text, at) in due.entries.drop(1)) assertEquals(text, at, rig.saidAt(text))
        assertEquals(0, rig.log.count(Counter.TOO_SOON))
        rig.assertHappy()
    }

    /** The heart rate stands and its average moves: that frame is out of the next one's way. */
    @Test
    fun anAverageThatMovesAloneDoesNotHoldTheNextNumberBack() = runTest {
        assumeTrue("no recorded numbers", measured == Measured.FAKE)
        val rig = rig(HR_PAIR)
        settle(rig, ValueIds.HEART_RATE to 139.0, ValueIds.AVERAGE_HR to 129.0)
        fun beat(number: Double, mean: Double) {
            rig.send(ValueIds.HEART_RATE, number)
            advance(30)
            rig.send(ValueIds.AVERAGE_HR, mean)
            advance(1_010)
        }
        for (i in 0..3) beat(140.0 + i, 130.0 + i / 10.0)
        beat(143.0, 130.4)
        beat(143.0, 131.0)
        assertEquals("HR, 143, 131", rig.sink.last.description)
        val now = testScheduler.currentTime
        // It waited for a heart rate, in vain, and then for nothing else.
        assertEquals(now - 1_010 + PACING.pairMs, rig.sink.times.last())
        rig.send(ValueIds.HEART_RATE, 144.0)
        advance(30)
        rig.send(ValueIds.AVERAGE_HR, 131.2)
        assertEquals("HR, 144, 131", rig.sink.last.description)
        assertEquals(now + 30, rig.sink.times.last())
        rig.assertHappy()
    }

    /** Beside a maximum, which hardly ever moves, each number goes out at once. */
    @Test
    fun aNumberDoesNotWaitForASecondValueThatStands() = runTest {
        assumeTrue("no recorded numbers", measured == Measured.FAKE)
        val rig = rig(FieldConfig(main = ValueIds.POWER, second = ValueIds.MAX_POWER))
        settle(rig, ValueIds.POWER to 100.0, ValueIds.MAX_POWER to 100.0)
        // A start at full power: for three beats each number is a new maximum.
        for (watts in listOf(300.0, 400.0, 500.0)) {
            rig.send(ValueIds.POWER, watts)
            advance(40)
            rig.send(ValueIds.MAX_POWER, watts)
            advance(1_020)
        }
        for (i in 1..20) {
            val now = testScheduler.currentTime
            rig.send(ValueIds.POWER, 200.0 + i)
            val waits = if (i <= PACING.pairMisses) PACING.pairMs else 0
            advance(waits)
            assertEquals("POWER, ${200 + i}, 500", rig.sink.last.description)
            assertEquals("number $i", now + waits, rig.sink.times.last())
            advance(1_060 - waits)
        }
        rig.assertHappy()
    }

    /** An average that stopped is no number of a pair: the next heart rate does not wait for it. */
    @Test
    fun aNumberDoesNotWaitForAValueWithoutData() = runTest {
        val rig = rig(HR_PAIR)
        settle(rig, ValueIds.HEART_RATE to 142.0, ValueIds.AVERAGE_HR to 133.0)
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(20)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(2_000)
        rig.sendIdle(ValueIds.AVERAGE_HR)
        advance(2_000)
        rig.send(ValueIds.HEART_RATE, 142.0)
        assertEquals("HR, 142, 136", rig.sink.last.description)
        assertEquals(testScheduler.currentTime, rig.sink.times.last())
        rig.assertHappy()
    }

    /**
     * The three main values of a Trio come at three moments of each second and take every frame
     * there is: none of them waits for its second one.
     */
    @Test
    fun inARowOfCardsNoNumberWaits() = runTest {
        val rig = special()
        rig.start()
        for (speed in listOf(8.0, 9.0, 10.0)) {
            rig.send(ValueIds.SPEED, speed)
            advance(20)
            rig.send(ValueIds.AVERAGE_SPEED, speed / 2)
            advance(2_020)
        }
        rig.send(ValueIds.SPEED, 11.0)
        assertEquals("SPEED, 39.6, 18.0", rig.cards()[0])
        assertEquals(testScheduler.currentTime, rig.sink.times.last())
        rig.assertHappy()
    }

    /** Five numbers of the Karoo take more than five seconds: the resend comes after them. */
    @Test
    fun theResendIsNotInTheWayOfTheFifthNumber() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.HEART_RATE))
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(3_000)
        rig.send(ValueIds.HEART_RATE, 143.0)
        for (beatMs in listOf(1_020L, 1_040L, 1_055L)) {
            advance(5 * beatMs)
            val number = if (rig.sink.last.description == "HR, 143") 142.0 else 143.0
            rig.send(ValueIds.HEART_RATE, number)
            assertEquals("$beatMs", testScheduler.currentTime, rig.sink.times.last())
        }
        // Nothing for longer than that: the frame goes out again.
        val frames = rig.sink.frames.size
        advance(PACING.idleMs)
        assertEquals(frames + 1, rig.sink.frames.size)
        rig.assertHappy()
    }

    /**
     * The rider's heart rate stands and its average moves behind the point. The resend goes right
     * after one of those averages, so it never stands in the way of the next heart rate, however
     * far apart the sensor's numbers are.
     */
    @Test
    fun theResendIsInStepWithTheNumbers() = runTest {
        assumeTrue("no recorded numbers", measured == Measured.FAKE)
        for (beatMs in listOf(1_015L, 1_040L, 1_066L, 1_090L)) for (stands in 3..12) {
            val rig = rig(HR_PAIR)
            val from = testScheduler.currentTime
            settle(rig, ValueIds.HEART_RATE to 139.0, ValueIds.AVERAGE_HR to 130.0)
            var mean = 130.0
            fun beat(number: Double) {
                rig.send(ValueIds.HEART_RATE, number)
                advance(20)
                mean += 0.001
                rig.send(ValueIds.AVERAGE_HR, mean)
                advance(beatMs - 20)
            }
            for (i in 0..3) beat(140.0 + i)
            repeat(stands) { beat(143.0) }
            val now = testScheduler.currentTime
            beat(144.0)
            val at = rig.sink.frames.first { "144" in it.frame.description }.at
            assertEquals("$beatMs ms, $stands beats", now + 20, at)
            val gaps = (rig.sink.times.filter { it >= from } + now).zipWithNext { a, b -> b - a }
            assertTrue("a resend meanwhile: $gaps", gaps.all { it <= PACING.idleMs })
            assertEquals(0, rig.log.count(Counter.TOO_SOON))
            rig.session.close()
        }
    }

    /**
     * Without a route the way to the destination says No Route all ride long. The distance beside
     * it still has its beat: the resend goes right after one of its numbers, not in the way of the
     * next text.
     */
    @Test
    fun theResendIsInStepBesideAValueWithoutData() = runTest {
        assumeTrue("no recorded numbers", measured == Measured.FAKE)
        val pair = FieldConfig(ValueIds.DISTANCE, ValueIds.DISTANCE_TO_DESTINATION)
        for (beatMs in listOf(1_000L, 1_015L, 1_040L, 1_066L)) for (stands in 3..12) {
            val rig = rig(pair)
            rig.start()
            val way = CATALOGUE.byId(ValueIds.DISTANCE_TO_DESTINATION)!!.source as SourceDef.Stream
            rig.link.send(way.typeId, StreamSample.NotAvailable)
            rig.send(ValueIds.DISTANCE, 10_000.0)
            advance(3_000)
            // Each beat has a number of its own, and the text turns with the last one alone.
            for (i in 1..stands) {
                rig.send(ValueIds.DISTANCE, 10_000.0 + i)
                advance(beatMs)
            }
            val now = testScheduler.currentTime
            rig.send(ValueIds.DISTANCE, 10_100.0)
            advance(beatMs)
            val at = rig.sink.frames.first { "10.1" in it.frame.description }.at
            assertEquals("$beatMs ms, $stands beats", now, at)
            assertEquals(0, rig.log.count(Counter.TOO_SOON))
            rig.session.close()
        }
    }

    // The idle resend and the page.

    /** A changed On tap sends the field again with its new tap, at once (KE-38). */
    @Test
    fun aChangedOnTapSendsTheFieldAgainWithItsTap() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertNull(rig.sink.last.tap)
        val sent = rig.sink.frames.size
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) } }
        advance(1_000)
        assertEquals(sent + 1, rig.sink.frames.size)
        assertEquals(TapTarget(PageLink.STYLE, Slot(1)), rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.RING_BELL) } }
        advance(1_000)
        assertEquals(RingBell(BellVolume.DEFAULT), rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(bellVolume = 3) } }
        advance(1_000)
        assertEquals("a new volume goes out by itself", RingBell(3), rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.NONE) } }
        advance(1_000)
        assertNull(rig.sink.last.tap)
        rig.assertHappy()
    }

    /**
     * Trim the peaks (KE-240), switched during a ride: the field shows the other number of the same
     * ride, with nothing to wait for.
     */
    @Test
    fun aFieldThatTrimsItsPeaksShowsTheTrimmedNumber() = runTest {
        val rig = rig(FieldConfig(ValueIds.DOPPIO_MAX_TEMPERATURE))
        rig.link.ride.value = RidePhase.RECORDING
        rig.start()
        var metres = 0.0
        var steps = 0
        fun step(air: Double, riddenM: Int) {
            steps += 1
            advance(10_000)
            metres += riddenM
            rig.send(ValueIds.TEMPERATURE, air)
            rig.send(ValueIds.DISTANCE, metres)
            rig.send(ValueIds.RIDE_TIME, steps * 10_000.0)
        }
        fun shown(trims: Boolean): String {
            rig.store.edit { field(Slot(1)) { it.copy(trimPeaks = trims) } }
            advance(2_000)
            // The Karoo's streams repeat their last sample for a new reader, this link's do not.
            step(21.0, riddenM = 0)
            advance(2_000)
            return rig.sink.last.description
        }
        repeat(60) { step(5.0, riddenM = 70) }
        repeat(60) { step(21.0, riddenM = 0) }
        assertEquals("MAX TEMP, 21°", shown(trims = false))
        assertEquals("MAX TEMP, 5°", shown(trims = true))
        assertEquals("MAX TEMP, 21°", shown(trims = false))
        rig.assertHappy()
    }

    /** The tap for all fields, changed during a ride, reaches a field that follows it (KE-238). */
    @Test
    fun theTapForAllFieldsReachesARunningField() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertNull(rig.sink.last.tap)
        rig.store.edit { app { it.copy(tap = TapIds.OPEN_STYLE) } }
        advance(1_000)
        assertEquals(TapTarget(PageLink.STYLE, Slot(1)), rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.NONE) } }
        advance(1_000)
        assertNull("its own None", rig.sink.last.tap)
        rig.assertHappy()
    }

    /**
     * Show the bell (KE-167): the switch sends the field again with the icon in its plan, in the
     * page editor's preview too; it has none under another On tap.
     */
    @Test
    fun theBellsSwitchPutsItsIconOnTheField() = runTest {
        val bell = HR_PAIR.copy(tap = TapIds.RING_BELL)
        for (view in listOf(VIEW, VIEW.copy(preview = true))) {
            val rig = rig(bell, view = view)
            fun shown() = rig.sink.last.plan.ops
                .any { it is DrawOp.Icon && it.id == TapMark.BELL }
            rig.start()
            advance(2_000)
            assertFalse(shown())
            rig.store.edit { field(Slot(1)) { it.copy(tapIcon = true) } }
            advance(2_000)
            assertTrue(shown())
            rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) } }
            advance(2_000)
            assertFalse(shown())
        }
    }

    /**
     * A capture shows on every field whose tap captures the same (KE-216): the red dot blinks by
     * frames of its own though no value moves, and the tick takes the icon's place.
     */
    @Test
    fun aRecordingBlinksOnTheFieldThoughNoValueMoves() = runTest {
        val rig = rig(HR_PAIR.copy(tap = TapIds.RECORD_VIDEO, tapIcon = true))
        fun icons() = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Icon>().map { it.id }
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(2_000)
        assertTrue(TapMark.VIDEO in icons())
        assertFalse(TapMark.DOT in icons())
        val sent = rig.sink.frames.size
        for (second in 0 until 6) {
            val sign = if (second % 2 == 0) TapSign.DOT else TapSign.NONE
            rig.capture.value = CaptureState(true, CaptureSigns(video = sign))
            advance(1_000)
            assertEquals("second $second", sign == TapSign.DOT, TapMark.DOT in icons())
        }
        assertEquals("one frame a second", sent + 6, rig.sink.frames.size)
        rig.capture.value = CaptureState(true, CaptureSigns(video = TapSign.DONE))
        advance(1_000)
        assertTrue(TapMark.DONE in icons())
        assertFalse(TapMark.VIDEO in icons())
        rig.assertHappy()
    }

    /** The tap asks the rider until a capture may start at once, and goes out by itself (KE-216). */
    @Test
    fun aCapturesTapFollowsTheRidersConsent() = runTest {
        val rig = rig(HR_PAIR.copy(tap = TapIds.SCREENSHOT))
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(2_000)
        val request = CaptureRequest.screenshot(beep = true)
        assertEquals(CaptureTap(request, direct = false), rig.sink.last.tap)
        rig.capture.value = CaptureState(direct = true)
        advance(1_000)
        assertEquals(CaptureTap(request, direct = true), rig.sink.last.tap)
        rig.assertHappy()
    }

    /** A capture is nothing to a field whose tap does something else: no frame of its own. */
    @Test
    fun aCaptureSendsNoFrameToAnotherField() = runTest {
        for (tap in TapIds.OFFERED - TapIds.CAPTURES) {
            val rig = rig(HR_PAIR.copy(tap = tap, tapIcon = true))
            rig.start()
            rig.send(ValueIds.HEART_RATE, 142.0)
            advance(1_000)
            val sent = rig.sink.frames.size
            rig.capture.value = CaptureState(true, CaptureSigns(TapSign.DONE, TapSign.DOT))
            advance(1_000)
            assertEquals(tap.value, sent, rig.sink.frames.size)
        }
    }

    /**
     * A placeholder opens its Blend until a value is picked, whatever its On tap (KE-119): an
     * empty cup, and a value this build does not know. Then the stored On tap counts, None by
     * default; a cleared Blend opens itself again.
     */
    @Test
    fun aPlaceholderOpensItsBlendUntilAValueIsPicked() = runTest {
        val blend = TapTarget(PageLink.BLEND, Slot(1))
        val rig = rig(FieldConfig())
        rig.start()
        advance(1_000)
        assertEquals(blend, rig.sink.last.tap)
        val said = rig.sink.last.description
        assertTrue(said, said.endsWith("Tap to set it up") || said.endsWith("Tap to set up"))
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) } }
        advance(1_000)
        assertEquals(blend, rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(main = ValueIds.HEART_RATE) } }
        advance(1_000)
        assertEquals(TapTarget(PageLink.STYLE, Slot(1)), rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.NONE) } }
        advance(1_000)
        assertNull(rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { it.copy(main = ValueId("NOT_IN_THIS_BUILD")) } }
        advance(1_000)
        assertEquals(blend, rig.sink.last.tap)
        rig.store.edit { field(Slot(1)) { FieldConfig() } }
        advance(1_000)
        assertEquals(blend, rig.sink.last.tap)
    }

    /** Open this field carries the size the field has on its page, for its example (KE-146). */
    @Test
    fun openThisFieldCarriesTheFieldsSize() = runTest {
        val wide = VIEW.copy(w = 478, h = 200, gridW = 60)
        for ((view, cell) in listOf(VIEW to "238x126", wide to "478x200")) {
            val rig = rig(HR_PAIR.copy(tap = TapIds.OPEN_BLEND), view = view)
            rig.start()
            rig.send(ValueIds.HEART_RATE, 142.0)
            advance(1_000)
            assertEquals(TapTarget(PageLink.BLEND, Slot(1), cell), rig.sink.last.tap)
        }
    }

    /** The profile editor's preview never takes a tap, whatever the Blend's On tap. */
    @Test
    fun thePreviewTakesNoTap() = runTest {
        val rig = rig(HR_PAIR.copy(tap = TapIds.OPEN_BLEND), view = VIEW.copy(preview = true))
        rig.start()
        advance(2_000)
        assertTrue(rig.sink.frames.isNotEmpty())
        rig.sink.frames.forEach { assertNull(it.frame.tap) }
    }

    @Test
    fun theLastFrameGoesOutAgainEveryIdleMarkWithNoNewPlan() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(920)
        val good = rig.sink.last
        advance(15_000)
        assertEquals(listOf(0L, 920L, 6_220L, 11_520L), rig.sink.times)
        rig.sink.frames.drop(1).forEach { assertSame(good, it.frame) }
        rig.assertHappy()
    }

    @Test
    fun offScreenSendsNothingAndBackOnScreenIsHard() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertEquals(listOf(0L, 920L), rig.sink.times)

        rig.place.shown.value = false
        runCurrent()
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(20_000)
        assertEquals(2, rig.sink.frames.size)

        // Back with the same content as before it left: it goes out all the same.
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.place.shown.value = true
        runCurrent()
        assertEquals(21_000L, rig.sink.times.last())
        rig.assertHappy()
    }

    // The display (KE-174).

    @Test
    fun aDarkDisplayStopsTheFramesAndALitOneDrawsAtOnce() = runTest {
        val display = FakeDisplay()
        val rig = rig(HR_PAIR, display = display)
        rig.link.page.value = pageOf(shown = true)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 141.0)
        advance(2_000)
        display.on.value = false
        runCurrent()
        val before = rig.sink.frames.size
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(60_000)
        assertEquals(before, rig.sink.frames.size)

        // Changed in the dark: the first frame has it all.
        val light = rig.sink.last.palette.fill(ColourRole.Cell)
        rig.theme.theme.value = Theme.DARK
        runCurrent()
        val woken = testScheduler.currentTime
        display.on.value = true
        runCurrent()
        assertEquals(before + 1, rig.sink.frames.size)
        assertEquals(woken, rig.sink.times.last())
        assertEquals("HR, 142, 136", rig.sink.last.description)
        assertNotEquals(light, rig.sink.last.palette.fill(ColourRole.Cell))
        rig.assertHappy()
    }

    @Test
    fun aFieldThatStartsInTheDarkDrawsWhenTheDisplayComesOn() = runTest {
        val display = FakeDisplay().apply { on.value = false }
        val rig = rig(HR_PAIR, display = display)
        rig.start()
        advance(60_000)
        assertEquals(0, rig.sink.frames.size)
        display.on.value = true
        runCurrent()
        assertEquals(listOf(60_000L), rig.sink.times)
        rig.assertHappy()
    }

    @Test
    fun aPageChangedInTheDarkDecidesWhatIsDrawnInTheLight() = runTest {
        val display = FakeDisplay()
        val rig = rig(HR_PAIR, display = display)
        rig.link.page.value = pageOf(shown = true)
        rig.start()
        display.on.value = false
        runCurrent()
        rig.link.page.value = pageOf(shown = false)
        display.on.value = true
        advance(60_000)
        assertEquals(1, rig.sink.frames.size)
        rig.link.page.value = pageOf(shown = true)
        runCurrent()
        assertEquals(2, rig.sink.frames.size)
    }

    /** No word of Android that the display is on: the field still draws within a second. */
    @Test
    fun aMissedWordOfTheDisplayLeavesNoFieldFrozen() = runTest {
        var lit = true
        val display = DisplayState(backgroundScope) { lit }.also { it.read() }
        val rig = rig(HR_PAIR, display = display)
        rig.start()
        lit = false
        display.read()
        advance(60_000)
        assertEquals(1, rig.sink.frames.size)
        lit = true
        advance(1_000)
        assertEquals(2, rig.sink.frames.size)
    }

    // A drawer of the ride page (KE-230).

    /**
     * By day, white on the drawer's blue, and no ground of its own: the Karoo's is right. The grey
     * takes the drawer's tint.
     */
    @Test
    fun inADrawerAFieldHasTheColoursOfTheNight() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        val onPage = rig.sink.last.palette
        rig.place.ground.value = Ground.CLIMB_DRAWER
        runCurrent()
        advance(1_000)
        val inDrawer = rig.sink.last.palette
        rig.place.ground.value = Ground.PAGE
        rig.theme.theme.value = Theme.DARK
        advance(1_000)
        val atNight = rig.sink.last.palette
        val roles = listOf(ColourRole.Text, ColourRole.MainIcon)
        assertEquals(roles.map(atNight::fill), roles.map(inDrawer::fill))
        val grey = ColourRole.Secondary
        assertNotEquals(atNight.fill(grey), inDrawer.fill(grey))
        (roles + grey).forEach { assertNotEquals(onPage.fill(it), inDrawer.fill(it)) }
        assertNull(inDrawer.ground)
        rig.assertHappy()
    }

    /** The ground is told apart a while after the start: the colours follow at once. */
    @Test
    fun anotherGroundIsAHardChange() = runTest {
        val rig = rig(HR_PAIR)
        rig.place.ground.value = Ground.EITHER
        rig.start()
        advance(2_000)
        val before = rig.sink.frames.size
        rig.place.ground.value = Ground.LIKELY_CLIMB_DRAWER
        runCurrent()
        assertEquals(before + 1, rig.sink.frames.size)
        assertEquals(2_000L, rig.sink.times.last())
        rig.assertHappy()
    }

    /** The field is in no page of the profile, so only a drawer can have it. */
    @Test
    fun aFieldOfNoPageDrawsAndGoesOnDrawing() = runTest {
        val rig = rig(HR_PAIR, display = FakeDisplay())
        rig.link.page.value = pageOf(shown = false)
        rig.link.pages.value = ToldPages(listOf(pageOf(shown = false)))
        rig.start()
        rig.send(ValueIds.HEART_RATE, 141.0)
        advance(1_000)
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertEquals("HR, 142, --", rig.sink.last.description)
        val white = FieldPalette.of(
            FieldAssembler.palette(StyleSettings(), Theme.DARK), ColourTableGen, FieldTokensGen,
        ).fill(ColourRole.Text)
        assertEquals(white, rig.sink.last.palette.fill(ColourRole.Text))
        rig.assertHappy()
    }

    /** The shapes before the first frame are light there too. */
    @Test
    fun theStandInInADrawerIsLight() = runTest {
        val rig = rig(HR_PAIR, policies = RidePolicies(firstWaitMs = 10_000))
        rig.place.ground.value = Ground.CLIMB_DRAWER
        rig.start()
        advance(STAND_IN_MS)
        val shapes = rig.sink.standIns.last().frame.palette.fill(ColourRole.Text)
        rig.place.ground.value = Ground.PAGE
        advance(20_000)
        assertNotEquals(rig.sink.last.palette.fill(ColourRole.Text), shapes)
    }

    /** The page editor shows a field of a drawer with the page's white behind it, by day. */
    @Test
    fun aPreviewThatMayBeInADrawerBringsItsGround() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.place.ground.value = Ground.EITHER
        rig.start()
        advance(1_000)
        val palette = rig.sink.last.palette
        assertEquals(palette.fill(ColourRole.Cell), palette.ground)
        rig.theme.theme.value = Theme.DARK
        advance(1_000)
        assertNull(rig.sink.last.palette.ground)
    }

    // Failures.

    @Test
    fun aThrowBeforeTheStampKeepsTheLastFrameAndStampsNothing() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertEquals(2, rig.sink.stamps.size)

        rig.sink.throwBefore = 1
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(1_000)
        assertEquals(2, rig.sink.stamps.size)
        assertEquals(2, rig.sink.frames.size)
        assertEquals(0, rig.log.count(Counter.SEND_FAILED))

        // The next change paints again, at once: the failed paint used no window.
        rig.send(ValueIds.HEART_RATE, 141.0)
        assertEquals(listOf(0L, 920L, 2_000L), rig.sink.times)
        assertEquals("HR, 141, --", rig.sink.last.description)
        rig.assertHappy()
    }

    @Test
    fun aThrowAfterTheStampCountsAndFiveInARowCloseTheSession() = runTest {
        val rig = rig(HR_PAIR)
        rig.sink.throwAfter = 2
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(3_000)
        // The first two tries failed after their stamps; the third, a window later, went out.
        assertEquals(listOf(0L, 920L, 1_840L), rig.sink.stamps)
        assertEquals(listOf(1_840L), rig.sink.times)
        assertEquals(2, rig.log.count(Counter.SEND_FAILED))
        assertFalse(rig.closed)

        rig.sink.throwAfter = 100
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(60_000)
        assertEquals(7, rig.log.count(Counter.SEND_FAILED))
        assertTrue(rig.closed)
        assertEquals(8, rig.sink.stamps.size)
        rig.assertNoBlank()
    }

    @Test
    fun aFailedAssemblyDrawsTheSafePlanOfTheLastGoodContent() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertEquals("HR, 142, --", rig.sink.last.description)

        rig.catalogue.fail = true
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(1_000)
        assertEquals(3, rig.sink.frames.size)
        // The safe plan draws the main alone.
        assertEquals("HR, 142", rig.sink.last.description)
        assertEquals(1, rig.log.count(Counter.SAFE_PLAN))
        assertEquals(
            listOf("W field.safe slot=1 java.lang.IllegalStateException: catalogue down"),
            rig.log.lines,
        )
        rig.assertNoBlank()
    }

    @Test
    fun aFailedAssemblyWithNoGoodContentDrawsTheBlendWithDashes() = runTest {
        val rig = rig(HR_PAIR)
        rig.catalogue.fail = true
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(3_000)
        assertEquals("BLEND 1, --", rig.sink.frames.first().frame.description)
        // One line per distinct message, a count per frame the safe plan drew.
        assertEquals(1, rig.log.lines.count { it.startsWith("W field.safe slot=1 ") })
        assertEquals(rig.sink.frames.size, rig.log.count(Counter.SAFE_PLAN))
        rig.assertNoBlank()
    }

    @Test
    fun aSafePlanThatFailsBeforeAnyFrameSendsOneTransparentFrame() = runTest {
        val rig = rig(HR_PAIR)
        rig.metrics.fail = true
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(10_000)
        assertEquals(1, rig.sink.frames.size)
        val blank = rig.sink.last
        val shape = listOf(blank.plan.w, blank.plan.h, blank.plan.ops.size)
        assertEquals(listOf(VIEW.w, VIEW.h, 0), shape)
        assertEquals(0, blank.plan.headerBandPx)
        assertEquals(listOf("E field.blank slot=1"), rig.log.lines)
        assertEquals(1, rig.log.count(Counter.BLANK))

        // The engine comes back: the next change draws the field.
        rig.metrics.fail = false
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(1_000)
        assertEquals("HR, 143, --", rig.sink.last.description)
    }

    // Before the first profile.

    @Test
    fun noProfileYetGivesDashesForValuesWithAUnitAndNoZones() = runTest {
        val speed = rig(FieldConfig(main = ValueIds.SPEED, second = ValueIds.AVERAGE_SPEED))
        speed.link.profile.value = null
        speed.start()
        speed.send(ValueIds.SPEED, 28.4 / 3.6)
        speed.send(ValueIds.AVERAGE_SPEED, 21.5 / 3.6)
        advance(1_000)
        assertEquals("SPEED, --, --", speed.sink.last.description)
        speed.assertHappy()

        // HR has no unit: it shows. Without zones the zone is missing: "--" in its place.
        val zone = rig(FieldConfig(main = ValueIds.HEART_RATE, second = ValueIds.HR_ZONE))
        zone.store.edit { style { it.copy(zoneLook = ZoneLook.TEXT) } }
        zone.link.profile.value = null
        zone.start()
        zone.send(ValueIds.HEART_RATE, 142.0)
        zone.send(ValueIds.HR_ZONE, zoneRaw(3))
        advance(1_000)
        assertEquals("HR, 142, --", zone.sink.last.description)

        // The profile arrives: a hard change.
        zone.link.profile.value = PROFILE
        runCurrent()
        advance(920)
        assertEquals("HR, 142, ZONE 3", zone.sink.last.description)
        zone.assertHappy()
    }

    // The cell.

    @Test
    fun aCellThatIsNotExactAndTheWidth474WriteTheApproxLine() = runTest {
        val off = rig(HR_PAIR, view = VIEW.copy(h = 134))
        off.start()
        assertEquals(
            listOf("W cell.approx view=238x134 grid=30x15 text=46 key=238x126"),
            off.log.lines.filter { it.startsWith("W cell.approx") },
        )
        assertEquals(1, off.log.count(Counter.CELL_APPROX))

        val wide = rig(HR_PAIR, view = VIEW.copy(w = 474, h = 141, textSizeSp = 56))
        wide.start()
        assertEquals(
            listOf("W cell.approx view=474x141 grid=30x15 text=56 key=474x141"),
            wide.log.lines.filter { it.startsWith("W cell.approx") },
        )
        assertEquals(1, wide.log.count(Counter.CELL_APPROX))

        // 236x125 was unchecked as well, until a ride had it.
        for (view in listOf(VIEW, VIEW.copy(w = 236, h = 125))) {
            val exact = rig(HR_PAIR, view = view)
            exact.start()
            assertEquals(0, exact.log.count(Counter.CELL_APPROX))
            assertTrue(exact.log.lines.none { it.startsWith("W cell.approx") })
        }
    }

    @Test
    fun anAlignmentThatIsNotDesignedWritesOneLine() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(align = Align.CENTER))
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(5_000)
        assertEquals(listOf("W view.align slot=1 align=CENTER drawn=RIGHT"), rig.log.lines)
    }

    // The counters.

    @Test
    fun framesAndTooSoonAreCountedAtTheStamp() = runTest {
        val tight =
            AT_ONCE.copy(pacing = PACING.copy(minGapMs = 500, secondLagMs = 0))
        val rig = rig(HR_PAIR, policies = tight)
        rig.start()
        repeat(4) { i ->
            rig.send(ValueIds.HEART_RATE, if (i % 2 == 0) 143.0 else 142.0)
            advance(500)
        }
        // Stamps at 0, 500, 1000, 1500, 2000: the SDK took 0, 1000 and 2000.
        assertEquals(listOf(0L, 500L, 1_000L, 1_500L, 2_000L), rig.sink.stamps)
        assertEquals(2, rig.log.count(Counter.TOO_SOON))
        assertEquals(5, rig.log.count(Counter.FRAME))
    }

    /** The stored Bold main value and Bold second value reach the ride field's plan. */
    @Test
    fun aRideFieldDrawsTheStoredBold() = runTest {
        val rig = rig(HR_PAIR)
        rig.store.edit { style { it.copy(mainBold = Bold.PLUS_2, secondBold = Bold.PLUS_1) } }
        rig.start()
        rig.send(ValueIds.HEART_RATE, 150.0)
        advance(30_000)
        val strokes = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Glyph>().map { it.stroke }
        assertTrue(strokes.toString(), strokes.any { it > 0.0 })
        rig.assertHappy()
    }

    /** At Off no glyph has an outline: the field is the one of before bold. */
    @Test
    fun aRideFieldAtOffHasNoOutline() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 150.0)
        advance(30_000)
        val strokes = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Glyph>().map { it.stroke }
        assertTrue(strokes.toString(), strokes.isNotEmpty() && strokes.all { it == 0.0 })
        rig.assertHappy()
    }

    /**
     * A Blend with a style of its own (KE-199) draws it on the ride, layout and colour, and follows
     * the style of all Blends in the rest.
     */
    @Test
    fun aRideFieldDrawsTheStyleOfItsOwn() = runTest {
        fun shown(rig: Rig): Pair<List<DrawOp>, Any> {
            rig.start()
            rig.send(ValueIds.HEART_RATE, 150.0)
            advance(30_000)
            rig.assertHappy()
            return rig.sink.last.plan.ops to rig.sink.last.palette.fill(ColourRole.MainIcon)
        }
        val second: (StyleSettings) -> StyleSettings = { it.copy(highlight = Highlight.SECONDARY) }
        val own = StylePatch(layout = Layout.HEADER, colour = ColourId("raspberry"))
        val mine = rig(HR_PAIR.copy(style = own))
        mine.store.edit { style(second) }
        val all = rig(HR_PAIR)
        all.store.edit {
            style { second(it).copy(layout = Layout.HEADER, colour = ColourId("raspberry")) }
        }
        val plain = rig(HR_PAIR)
        plain.store.edit { style(second) }
        val drawn = shown(mine)
        assertEquals(shown(all), drawn)
        assertNotEquals(shown(plain), drawn)
    }

    // The preview.

    /** A new style of all Blends draws again only what is not the Blend's own (KE-199). */
    @Test
    fun aPreviewFollowsAllBlendsInWhatIsNotItsOwn() = runTest {
        val own = HR_PAIR.copy(style = StylePatch(colour = ColourId("raspberry")))
        val rig = rig(own, view = VIEW.copy(preview = true))
        rig.start()
        val fill = rig.sink.last.palette.fill(ColourRole.MainIcon)
        rig.store.edit { style { it.copy(colour = ColourId("mint")) } }
        advance(30_000)
        assertEquals(1, rig.sink.frames.size)
        rig.store.edit { style { it.copy(layout = Layout.HEADER) } }
        advance(30_000)
        assertEquals(2, rig.sink.frames.size)
        assertEquals(fill, rig.sink.last.palette.fill(ColourRole.MainIcon))
        rig.store.edit { field(Slot(1)) { it.copy(style = null) } }
        advance(30_000)
        assertEquals(3, rig.sink.frames.size)
        assertNotEquals(fill, rig.sink.last.palette.fill(ColourRole.MainIcon))
        rig.assertHappy()
    }

    @Test
    fun aPreviewSendsOneStillFrameAndStaysOpen() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        rig.send(ValueIds.HEART_RATE, 150.0)
        advance(30_000)
        assertEquals(1, rig.sink.frames.size)
        assertEquals("HR, 142, 136", rig.sink.last.description)
        assertFalse(rig.closed)
        rig.assertHappy()
    }

    @Test
    fun aPreviewOfAnUnsetBlendIsTheUnsetTile() = runTest {
        val rig = rig(FieldConfig(), view = VIEW.copy(preview = true))
        rig.start()
        advance(30_000)
        assertEquals(1, rig.sink.frames.size)
        assertTrue(rig.sink.last.description, rig.sink.last.description.startsWith("BLEND 1, "))
        assertFalse(rig.closed)
        rig.assertHappy()
    }

    /** KE-106: the page editor keeps its views while the rider picks a colour in Doppio. */
    @Test
    fun aPreviewDrawsAgainInTheColourPickedMeanwhile() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        val karoo = rig.sink.last.palette.fill(ColourRole.MainIcon)
        rig.store.edit { style { it.copy(colour = ColourId("raspberry")) } }
        advance(30_000)
        assertEquals(2, rig.sink.frames.size)
        assertNotEquals(karoo, rig.sink.last.palette.fill(ColourRole.MainIcon))
        assertEquals("HR, 142, 136", rig.sink.last.description)
        assertTrue(rig.sink.times.toString(), rig.sink.times[1] - rig.sink.times[0] >= GAP_MS)
        rig.assertHappy()
    }

    @Test
    fun aRunOfPicksSendsOnlyTheLastAfterTheGap() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        rig.store.edit { style { it.copy(colour = ColourId("raspberry")) } }
        advance(100)
        rig.store.edit { style { it.copy(colour = ColourId("cherry")) } }
        advance(100)
        rig.store.edit { style { it.copy(colour = ColourId("mint")) } }
        advance(30_000)
        assertEquals(2, rig.sink.frames.size)
        val mint = rig(HR_PAIR, view = VIEW.copy(preview = true)).run {
            store.edit { style { it.copy(colour = ColourId("mint")) } }
            start()
            sink.last.palette.fill(ColourRole.MainIcon)
        }
        assertEquals(mint, rig.sink.last.palette.fill(ColourRole.MainIcon))
        rig.assertHappy()
    }

    @Test
    fun aPreviewDrawsAgainWhenItsBlendIsPoured() = runTest {
        val rig = rig(FieldConfig(), view = VIEW.copy(preview = true))
        rig.start()
        rig.store.edit { field(Slot(1)) { HR_PAIR } }
        advance(30_000)
        assertEquals(2, rig.sink.frames.size)
        assertEquals("HR, 142, 136", rig.sink.last.description)
        rig.assertHappy()
    }

    @Test
    fun aPreviewSendsNothingWhenItsLookStaysTheSame() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        // Other zone counts change the facts but not a pair without zones.
        rig.link.profile.value = PROFILE.copy(zones = ZoneCounts(hr = 6, power = 7))
        advance(30_000)
        assertEquals(1, rig.sink.frames.size)
    }

    @Test
    fun aPreviewDrawsAgainWhenTheKarooTurnsDark() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        val light = rig.sink.last.palette.fill(ColourRole.Cell)
        rig.theme.theme.value = Theme.DARK
        advance(30_000)
        assertEquals(2, rig.sink.frames.size)
        assertNotEquals(light, rig.sink.last.palette.fill(ColourRole.Cell))
        rig.assertHappy()
    }

    @Test
    fun aPreviewDrawsAgainInTheRidersNewLanguage() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        rig.locale.system.value = "de-DE"
        advance(30_000)
        assertEquals(2, rig.sink.frames.size)
    }

    @Test
    fun theOldestPreviewBeyondTheCapCloses() = runTest {
        val registry = SessionRegistry(maxPreviews = 2)
        val ride = rig(HR_PAIR)
        val previews = List(3) { rig(HR_PAIR, view = VIEW.copy(preview = true)) }
        registry.add(ride.session)
        previews.forEach { registry.add(it.session, preview = true) }
        assertEquals(listOf(true, false, false), previews.map { it.closed })
        assertFalse(ride.closed)
        // A preview the Karoo stopped leaves room: the next one closes nothing.
        registry.remove(previews[1].session)
        registry.add(rig(HR_PAIR, view = VIEW.copy(preview = true)).session, preview = true)
        assertEquals(listOf(true, false, false), previews.map { it.closed })
    }

    @Test
    fun aPreviewTheKarooStoppedSendsNoMore() = runTest {
        val rig = rig(HR_PAIR, view = VIEW.copy(preview = true))
        rig.start()
        rig.session.close()
        rig.store.edit { style { it.copy(colour = ColourId("raspberry")) } }
        advance(30_000)
        assertEquals(1, rig.sink.frames.size)
        assertEquals(1, rig.closes)
        assertEquals(1, rig.place.left)
    }

    // The clock.

    @Test
    fun theClockFollowsThe12HourSettingUnlessAlways24() = runTest {
        val ms = (16 * 3_600 + 50 * 60) * 1_000.0
        val twelve = rig(FieldConfig(main = ValueIds.CLOCK_TIME))
        twelve.locale.is24 = false
        twelve.start()
        twelve.send(ValueIds.CLOCK_TIME, ms)
        advance(1_000)
        assertEquals("TIME OF DAY, 4:50", twelve.sink.last.description)

        val always = rig(
            FieldConfig(main = ValueIds.CLOCK_TIME),
            policies = RidePolicies(clock24h = Clock24h.ALWAYS),
        )
        always.locale.is24 = false
        always.start()
        always.send(ValueIds.CLOCK_TIME, ms)
        advance(1_000)
        assertEquals("TIME OF DAY, 16:50", always.sink.last.description)
    }

    /** The Karoo sends the clock as an instant; the zone is read again for each frame. */
    @Test
    fun theClockShowsTheKarooZoneAndFollowsItsChange() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.CLOCK_TIME))
        rig.locale.timeZone = ZoneId.of("Europe/Berlin")
        rig.start()
        // 2026-12-07 04:29:30 UTC.
        rig.send(ValueIds.CLOCK_TIME, 1_796_617_770_000.0)
        advance(1_000)
        assertEquals("TIME OF DAY, 05:29", rig.sink.last.description)

        rig.locale.timeZone = ZoneId.of("America/New_York")
        rig.send(ValueIds.CLOCK_TIME, 1_796_617_831_000.0)
        advance(1_000)
        assertEquals("TIME OF DAY, 23:30", rig.sink.last.description)
    }

    /**
     * The sun's times stay the same instants all day, so no new sample tells of another zone or
     * of the other clock (KE-170).
     */
    @Test
    fun aValueThatStaysTheSameFollowsTheZoneAndTheClockSetting() = runTest {
        val rig = rig(FieldConfig(ValueIds.SUNRISE, ValueIds.SUNSET))
        rig.locale.timeZone = ZoneId.of("Europe/Berlin")
        rig.start()
        // 2026-12-07 07:01 and 14:54 UTC.
        rig.send(ValueIds.SUNRISE, 1_796_626_860_000.0)
        rig.send(ValueIds.SUNSET, 1_796_655_240_000.0)
        advance(3_000)
        val times = { rig.sink.last.description.substringAfter(", ") }
        assertEquals("08:01, 15:54", times())

        rig.locale.timeZone = ZoneId.of("Europe/Kyiv")
        rig.locale.tell()
        advance(1_000)
        assertEquals("09:01, 16:54", times())

        rig.locale.is24 = false
        rig.locale.tell()
        advance(1_000)
        assertEquals("9:01, 4:54", times())
    }

    /**
     * The session keeps the unit of its pair: a time to the destination that swings around the
     * hour changes both values once, and neither goes back (KE-153).
     */
    @Test
    fun twoDurationsShareTheirUnitAndDoNotFlickerAroundTheHour() = runTest {
        fun ms(min: Int, s: Int = 0) = (min * 60 + s) * 1_000.0
        val rig = rig(FieldConfig(ValueIds.TIME_TO_DESTINATION, ValueIds.PAUSED_TIME))
        rig.start()
        rig.send(ValueIds.PAUSED_TIME, ms(12))
        val shown = listOf(ms(59, 50), ms(60, 10), ms(59, 50), ms(60, 5), ms(57, 59)).map {
            rig.send(ValueIds.TIME_TO_DESTINATION, it)
            advance(1_000)
            rig.sink.last.description.substringAfter(", ")
        }
        assertEquals(
            listOf("59:50, 12:00", "1:00, 0:12", "0:59, 0:12", "1:00, 0:12", "57:59, 12:00"),
            shown,
        )
    }

    /**
     * The field takes the name and the icon of the side its auto-switch value is on, not only its
     * number (KE-184).
     */
    @Test
    fun anAutoSwitchValueIsDrawnAsTheSideItIsOn() = runTest {
        val config = FieldConfig(ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.SPEED)
        val rig = rig(config)
        rig.start()
        rig.send(ValueIds.ELEVATION_REMAINING, 640.0)
        rig.send(ValueIds.DESCENT_REMAINING, 600.0)
        advance(1_000)
        assertEquals("TO CLIMB, 640, --", rig.sink.last.description)
        val climb = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Icon>().map { it.id }

        rig.send(ValueIds.ELEVATION_REMAINING, 58.0)
        advance(1_000)
        assertEquals("DESC LEFT, 600, --", rig.sink.last.description)
        val descent = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Icon>().map { it.id }
        assertNotEquals(climb, descent)
        assertEquals("the record stays the rider's", config, rig.store.fields.value.first())
        assertEquals(0, rig.log.count(Counter.TOO_SOON))
    }

    /**
     * A new side of the second value goes out as soon as both its numbers are there: it is another
     * value, and does not wait as a new number of a second value does.
     */
    @Test
    fun aSecondValueThatTurnsDoesNotWait() = runTest {
        val rig = rig(FieldConfig(ValueIds.SPEED, ValueIds.DOPPIO_AUTO_CLIMB_LEFT))
        rig.start()
        rig.send(ValueIds.ELEVATION_REMAINING, 640.0)
        rig.send(ValueIds.DESCENT_REMAINING, 600.0)
        advance(3_000)
        assertTrue(rig.sink.last.description, rig.sink.last.description.endsWith(", 640"))
        val climb = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Icon>().map { it.id }
        rig.send(ValueIds.ELEVATION_REMAINING, 58.0)
        advance(150)
        assertTrue(rig.sink.last.description, rig.sink.last.description.endsWith(", 600"))
        val descent = rig.sink.last.plan.ops.filterIsInstance<DrawOp.Icon>().map { it.id }
        assertNotEquals(climb, descent)
    }

    /**
     * Two values can turn at one moment, a few ms apart. No frame goes out in between: it would
     * stand for a second, with one value of before and one of after (KE-210).
     */
    @Test
    fun twoValuesThatTurnTogetherTurnInOneFrame() = runTest {
        val rig = rig(
            FieldConfig(ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.DOPPIO_AUTO_TIME_TO_SUN),
        )
        rig.start()
        rig.send(ValueIds.ELEVATION_REMAINING, 640.0)
        rig.send(ValueIds.DESCENT_REMAINING, 600.0)
        rig.send(ValueIds.TIME_TO_SUNSET, 7_200_000.0)
        rig.send(ValueIds.TIME_TO_SUNRISE, 36_000_000.0)
        advance(3_000)
        assertEquals("TO CLIMB, 640, 2:00", rig.sink.last.description)
        val frames = rig.sink.frames.size

        rig.send(ValueIds.ELEVATION_REMAINING, 58.0)
        advance(20)
        rig.send(ValueIds.TIME_TO_SUNSET, 80_000_000.0)
        advance(160)
        assertEquals(frames + 1, rig.sink.frames.size)
        assertEquals("DESC LEFT, 600, 10:00", rig.sink.last.description)
    }

    /**
     * A Karoo in English in Poland makes the app Polish while no language is picked, and keeps
     * the field names in the Karoo's English until the rider switches them off; a picked language
     * stays wherever the Karoo is (KE-112).
     */
    @Test
    fun aKarooInEnglishInPolandNamesTheFieldInEnglishUntilSwitchedOff() = runTest {
        val cases = listOf(
            AppSettings() to "TIME OF DAY",
            AppSettings(fieldNamesEnglish = false) to "GODZINA",
            AppSettings(language = Lang("en"), fieldNamesEnglish = false) to "TIME OF DAY",
        )
        for ((picked, name) in cases) {
            val rig = rig(FieldConfig(main = ValueIds.CLOCK_TIME))
            rig.store.edit { app { picked } }
            rig.locale.timeZone = ZoneId.of("Europe/Warsaw")
            rig.start()
            // 2026-12-07 04:29:30 UTC.
            rig.send(ValueIds.CLOCK_TIME, 1_796_617_770_000.0)
            advance(1_000)
            assertEquals("picked $picked", "$name, 05:29", rig.sink.last.description)
            rig.session.close()
        }
    }

    // Close.

    @Test
    fun closeIsSafeTwiceAndEndsTheSends() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.session.close()
        rig.session.close()
        assertEquals(1, rig.closes)
        assertEquals(1, rig.place.left)
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(10_000)
        assertEquals(1, rig.sink.frames.size)
    }

    @Test
    fun aSessionStartedInAnEndedScopeClosesAtOnce() = runTest {
        val rig = rig(HR_PAIR)
        // On the test's own thread: on another one the job may still be ending at the first assert.
        val ended = CoroutineScope(backgroundScope.coroutineContext + Job().apply { cancel() })
        rig.session.start(ended)
        assertTrue(rig.closed)
        assertEquals(0, rig.sink.frames.size)
    }

    // The debug log.

    /** The lines of the debug log without the session's number, which every process counts on. */
    private fun Rig.said(): List<String> = log.details.map { it.replace(Regex("s=\\d+ "), "") }

    @Test
    fun theDebugLogHasTheViewTheReadingsAndEachNewFrame() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.sink.paintMs = 3
        rig.sink.sendMs = 14
        rig.start()
        advance(1_000)
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(20_000)
        rig.session.close(End.SERVICE)
        val said = rig.said()
        assertEquals(
            "view.start slot=1 view=238x126 grid=30x15 text=46 align=RIGHT cards=true " +
                "preview=false cell=238x126 exact=true",
            said.first(),
        )
        assertTrue("$said", "view.visible slot=1 true" in said)
        assertTrue("$said", "reading slot=1 main=HEART_RATE NoData(NOT_YET)" in said)
        assertTrue("$said", "reading slot=1 main=HEART_RATE Live raw=142.0" in said)
        assertTrue("$said", "reading slot=1 second=AVERAGE_HR Live raw=136.0" in said)
        // One line a new look, none for the four resends.
        val frames = said.filter { it.startsWith("frame ") }
        assertTrue("$frames", frames.first().startsWith("frame slot=1 why=first main=-- second=--"))
        assertTrue("$frames", frames.first().contains(" name=\"HR\""))
        val last = "why=content main=\"142\" second=\"136\" drawn=\"136\" fit="
        assertTrue("$frames", frames.last().contains(last))
        assertTrue("$frames", frames.last().endsWith(" tap=- lane=0 plan=0 paint=3 send=14"))
        assertTrue("$frames", frames.size in 2..3)
        val sent = rig.log.count(Counter.FRAME)
        assertTrue(sent > frames.size)
        assertEquals("view.stop slot=1 by=SERVICE frames=$sent", said.last())
        rig.assertHappy()
    }

    /** The 0 of a rider who stands is Doppio's: the log keeps it apart from the Karoo's numbers. */
    @Test
    fun theDebugLogHasTheKaroosNumberAfterARestingZero() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.SPEED, second = ValueIds.AVERAGE_SPEED))
        rig.log.recording = 1
        rig.start()
        rig.sendIdle(ValueIds.SPEED)
        advance(2_000)
        rig.send(ValueIds.SPEED, 7.5)
        advance(2_000)
        rig.sendIdle(ValueIds.SPEED)
        advance(2_000)
        val said = rig.said()
        assertEquals(
            listOf(
                "reading slot=1 main=SPEED NoData(NOT_YET)",
                "reading slot=1 main=SPEED Zero",
                "reading slot=1 main=SPEED Live raw=7.5",
                "reading slot=1 main=SPEED Zero",
            ),
            said.filter { " main=SPEED " in it && it.startsWith("reading ") },
        )
        val frames = said.filter { it.startsWith("frame ") }
        assertTrue("$frames", " main=\"0\" " in frames.last())
        rig.assertHappy()
    }

    /** A new key shows in the log with what changed, the colour too (KE-106) and the tap. */
    @Test
    fun theDebugLogSaysWhatMadeAFrameNew() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.start()
        rig.store.edit { style { it.copy(highlight = Highlight.SECONDARY) } }
        advance(1_000)
        rig.store.edit { field(Slot(1)) { it.copy(tap = TapIds.OPEN_STYLE) } }
        advance(1_000)
        val why = rig.said().filter { it.startsWith("frame ") }.map { it.split(' ')[2] }
        assertEquals(listOf("why=first", "why=palette", "why=tap"), why)
        assertTrue(rig.said().last().contains(" tap=STYLE "))
    }

    /** The colours are worked out for a look, not for a number: a tick keeps them (KE-224). */
    @Test
    fun aTickKeepsThePalette() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        val palette = rig.sink.last.palette
        val frames = rig.sink.frames.size
        for (hr in 143..147) {
            rig.send(ValueIds.HEART_RATE, hr.toDouble())
            advance(1_000)
        }
        assertTrue(rig.sink.frames.size >= frames + 5)
        assertSame(palette, rig.sink.last.palette)
        rig.theme.theme.value = Theme.DARK
        advance(1_000)
        assertNotSame(palette, rig.sink.last.palette)
    }

    /** A Karoo that turns dark by itself does so at sunset: the moment says where the ride is. */
    @Test
    fun aKarooThatTurnsDarkLeavesNoLine() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        rig.log.recording = 1
        advance(6_000)
        val lines = rig.log.details.size
        val light = rig.sink.last.palette
        rig.theme.theme.value = Theme.DARK
        advance(6_000)
        assertNotEquals(light, rig.sink.last.palette)
        assertEquals("${rig.said()}", lines, rig.log.details.size)
    }

    /** The bell's switch and its colour are in the log: a bell without room is not switched off. */
    @Test
    fun theDebugLogSaysWhetherTheBellIsOn() = runTest {
        val rig = rig(HR_PAIR.copy(tap = TapIds.RING_BELL))
        rig.log.recording = 1
        rig.start()
        rig.store.edit { field(Slot(1)) { it.copy(tapIcon = true) } }
        advance(1_000)
        rig.store.edit { field(Slot(1)) { it.copy(tapIconColour = TapIconColour.GREY) } }
        advance(1_000)
        val frames = rig.said().filter { it.startsWith("frame ") }
        assertEquals(
            listOf("why=first", "why=bell", "why=bell"),
            frames.map { it.split(' ')[2] },
        )
        assertTrue(frames[0], " tap=BELL volume=6 lane=" in frames[0])
        assertTrue(frames[1], " tap=BELL volume=6 bell=TEXT " in frames[1])
        assertTrue(frames[2], " tap=BELL volume=6 bell=GREY " in frames[2])
    }

    /** The switch goes on because a field is stuck: nothing changes, and the state is there. */
    @Test
    fun aRecordingThatBeginsLaterGetsTheStateWithTheNextResend() = runTest {
        val rig = rig(HR_PAIR)
        rig.start()
        advance(3_000)
        assertEquals(emptyList<String>(), rig.log.details)
        rig.log.recording = 1
        advance(5_000)
        val first = rig.said().map { it.substringBefore(" slot") }
        assertEquals(listOf("view.start", "view.visible", "reading", "reading", "frame"), first)
        rig.log.recording = 0
        advance(10_000)
        assertEquals(5, rig.log.details.size)
        rig.log.recording = 2
        advance(5_000)
        assertEquals(10, rig.log.details.size)
    }

    @Test
    fun aDebugLogThatThrowsStopsNoFrame() = runTest {
        val plain = rig(HR_PAIR)
        val broken = rig(HR_PAIR)
        broken.log.recording = 1
        broken.log.badDetail = true
        // One after the other: how many frames each sent in the same time.
        val sent = listOf(plain, broken).map { rig ->
            rig.start()
            rig.sink.throwBefore = 1
            rig.send(ValueIds.HEART_RATE, 142.0)
            advance(1_000)
            rig.send(ValueIds.HEART_RATE, 143.0)
            advance(10_000)
            rig.sink.frames.size
        }
        assertEquals(sent[0], sent[1])
        assertEquals("HR, 143, --", broken.sink.last.description)
        assertFalse(broken.closed)
        broken.session.close()
        assertTrue(broken.closed)
    }

    @Test
    fun aFailedPaintIsWrittenOnceWithItsStackTrace() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.sink.throwBefore = 3
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(10_000)
        val failed = rig.said().filter { it.startsWith("frame.failed") }
        assertEquals(1, failed.size)
        assertTrue(failed.single(), failed.single().startsWith("frame.failed slot=1 at=paint "))
        assertTrue(failed.single(), "paint failed\n\tat " in failed.single())
    }

    /** The page editor's view has no resend: a recording that begins gets its frame anyway. */
    @Test
    fun aPreviewTellsARecordingThatBeginsLaterWhatItShows() = runTest {
        val rig = rig(HR_PAIR, VIEW.copy(preview = true))
        rig.start()
        advance(5_000)
        val sent = rig.sink.frames.size
        rig.store.edit { app { it.copy(debugLogs = true) } }
        advance(10)
        rig.log.recording = 1
        advance(2_000)
        assertEquals(sent, rig.sink.frames.size)
        val said = rig.said()
        assertEquals(listOf("view.start", "frame"), said.map { it.substringBefore(" ") })
        assertTrue("$said", " preview=true " in said.first())
        assertTrue("$said", "why=first main=\"" in said.last())
    }

    /** The last good content stands in for a Blend that fails: the old Blend's, and private. */
    @Test
    fun aFailedAssemblyAfterAChangeOfTheBlendKeepsTheOldValuePrivate() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.DISTANCE_TO_DESTINATION))
        rig.log.recording = 1
        rig.start()
        rig.send(ValueIds.DISTANCE_TO_DESTINATION, 81_234.5)
        advance(1_000)
        rig.catalogue.fail = true
        rig.store.edit { field(Slot(1)) { it.copy(main = ValueIds.HEART_RATE) } }
        advance(2_000)
        val said = rig.said()
        val last = said.last { it.startsWith("frame ") }
        assertTrue("$said", last.contains("main=private fit=private") && " safe=true " in last)
        // The first line of each: a stack trace has line numbers of its own.
        assertTrue("$said", said.none { "81" in it.lineSequence().first() })
    }

    /** The safe plan draws while the engine fails: each of its frames says so. */
    @Test
    fun aFrameOfTheSafePlanSaysSo() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.catalogue.fail = true
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(2_000)
        val said = rig.said()
        assertTrue("$said", said.any { it.startsWith("frame.failed slot=1 at=assembly ") })
        assertTrue("$said", said.last { it.startsWith("frame ") }.contains(" safe=true "))
    }

    /** The Karoo does not answer a send: the log says so while it lasts, not after. */
    @Test
    fun aSendThatHangsIsWrittenWhileItLasts() = runTest {
        val rig = rig(HR_PAIR)
        rig.log.recording = 1
        rig.sink.sendMs = 60_000
        rig.start()
        advance(3_000)
        repeat(3) { rig.send(ValueIds.HEART_RATE, 140.0 + it) }
        val stuck = rig.said().filter { it.startsWith("frame.stuck") }
        assertEquals(listOf("frame.stuck slot=1 step=send since=3000"), stuck)
    }

    /**
     * A private value leaves the same line whatever it is: a zone that changes beside a heart
     * rate that does not would mark the zone's limit.
     */
    @Test
    fun aPrivateValueIsNeitherWrittenNorSeenToChange() = runTest {
        // The recorded measurements hold the tenths of the examples alone.
        val looks = if (measured == Measured.FAKE) ZoneLook.entries else listOf(ZoneLook.TEXT)
        for (look in looks) {
            val rig = rig(FieldConfig(main = ValueIds.HEART_RATE, second = ValueIds.HR_ZONE))
            rig.store.edit { style { it.copy(zoneLook = look) } }
            rig.log.recording = 1
            rig.start()
            rig.send(ValueIds.HEART_RATE, 142.0)
            rig.send(ValueIds.HR_ZONE, zoneRaw(3))
            advance(3_000)
            val lines = rig.log.details.size
            val sent = rig.sink.last.description
            rig.send(ValueIds.HR_ZONE, zoneRaw(3) + 0.5)
            advance(3_000)
            rig.send(ValueIds.HR_ZONE, zoneRaw(4))
            advance(3_000)
            assertNotEquals(sent, rig.sink.last.description)
            assertEquals("$look", lines, rig.log.details.size)
            val said = rig.said()
            assertTrue("$said", "reading slot=1 second=HR_ZONE Live raw=private" in said)
            val last = "why=content main=private second=private fit=private tap=-"
            assertTrue("$said", said.last().contains(last))
        }
    }

    /**
     * Two riders with the same heart rate and other zones leave the same lines at the same times:
     * a new zone makes a frame, and that holds the next number back (KE-206).
     */
    @Test
    fun theTimesOfTheLinesSayNothingOfAZone() = runTest {
        assumeTrue("no recorded tenths", measured == Measured.FAKE)
        for (look in ZoneLook.entries) {
            val logs = listOf(PROFILE, OTHER_ZONES).map { profile ->
                val rig = rig(FieldConfig(main = ValueIds.HEART_RATE, second = ValueIds.HR_ZONE))
                rig.link.profile.value = profile
                rig.store.edit { style { it.copy(zoneLook = look) } }
                rig.log.recording = 1
                val from = testScheduler.currentTime
                rig.log.clock = { testScheduler.currentTime - from }
                rig.start()
                for (beats in 120..170) {
                    rig.send(ValueIds.HEART_RATE, beats.toDouble())
                    advance(20)
                    val spot = ZoneRule.spot(beats, profile.limits.hr)
                    rig.send(ValueIds.HR_ZONE, zoneRaw(spot.n) + spot.tenth / 10.0)
                    advance(980)
                }
                assertTrue("$look", rig.sink.frames.size > 30)
                rig.said().zip(rig.log.detailTimes)
            }
            assertEquals("$look", logs[0], logs[1])
            assertTrue("$look: ${logs[0]}", logs[0].isNotEmpty())
        }
    }

    /**
     * Beside words the zone has no room for its bar, nor its chip for a tenth: a tenth that shows
     * nowhere sends no frame, which would only hold the next number back (KE-206).
     */
    @Test
    fun aTenthThatShowsNowhereSendsNoFrame() = runTest {
        assumeTrue("no recorded tenths", measured == Measured.FAKE)
        val rig = rig(FieldConfig(main = ValueIds.POWER, second = ValueIds.HR_ZONE))
        rig.start()
        rig.link.send(typeOf(ValueIds.POWER), StreamSample.NotAvailable)
        rig.send(ValueIds.HR_ZONE, zoneRaw(3) + 0.1)
        advance(1_500)
        val before = rig.sink.frames.size
        for (tenth in 2..5) {
            rig.send(ValueIds.HR_ZONE, zoneRaw(3) + tenth / 10.0)
            advance(1_000)
        }
        assertTrue("the resend alone", rig.sink.frames.size - before <= 1)
        val frames = rig.sink.frames.size
        rig.send(ValueIds.POWER, 245.0)
        assertEquals("the number goes out at once", frames + 1, rig.sink.frames.size)
        rig.assertHappy()
    }

    /**
     * The moment an auto-switch value turns is the sunset, or a place on the route: the log says
     * neither that it turned nor which side it is on.
     */
    @Test
    fun aValueThatTurnsLeavesNoLine() = runTest {
        val configs = listOf(
            FieldConfig(ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.SPEED),
            FieldConfig(ValueIds.SPEED, ValueIds.DOPPIO_AUTO_CLIMB_LEFT),
        )
        for (config in configs) {
            val rig = rig(config)
            rig.log.recording = 1
            rig.start()
            rig.send(ValueIds.ELEVATION_REMAINING, 640.0)
            rig.send(ValueIds.DESCENT_REMAINING, 600.0)
            advance(3_000)
            val lines = rig.log.details.size
            val sent = rig.sink.last.description
            rig.send(ValueIds.ELEVATION_REMAINING, 58.0)
            advance(3_000)
            assertNotEquals("$config", sent, rig.sink.last.description)
            val said = rig.said()
            assertEquals("$said", lines, rig.log.details.size)
            for (word in listOf("ELEVATION_REMAINING", "DESCENT_REMAINING", "TO CLIMB")) {
                assertTrue("$word in $said", said.none { word in it })
            }
        }
    }

    /** One of the two streams has gone quiet: its side counts with its last number. */
    @Test
    fun aValueThatTurnsBetweenALiveAndAKeptSideLeavesNoLine() = runTest {
        val climb = ValueIds.DOPPIO_AUTO_CLIMB_LEFT
        val configs =
            listOf(FieldConfig(climb, ValueIds.SPEED), FieldConfig(ValueIds.SPEED, climb))
        for (config in configs) {
            val rig = rig(config)
            rig.log.recording = 1
            rig.start()
            rig.send(ValueIds.ELEVATION_REMAINING, 40.0)
            rig.send(ValueIds.DESCENT_REMAINING, 400.0)
            rig.sendIdle(ValueIds.ELEVATION_REMAINING)
            turnsWithoutALine(rig, "$config") {
                rig.send(ValueIds.DESCENT_REMAINING, 279.0)
                advance(3_000)
            }
        }
    }

    /** The clock turns the field at the sunset, with nothing new from the Karoo. */
    @Test
    fun aSunsetLeavesNoLineBesideAKeptSide() = runTest {
        val sun = ValueIds.DOPPIO_AUTO_SUN
        for (config in listOf(FieldConfig(sun, ValueIds.SPEED), FieldConfig(ValueIds.SPEED, sun))) {
            val rig = rig(config)
            rig.log.recording = 1
            rig.start()
            val sunset = testScheduler.currentTime + 60_000.0
            rig.send(ValueIds.SUNSET, sunset)
            rig.send(ValueIds.SUNRISE, sunset + 36_000_000.0)
            rig.sendIdle(ValueIds.SUNSET)
            turnsWithoutALine(rig, "$config") { advance(63_000) }
        }
    }

    @Test
    fun theSunsStreamsStayOutOfTheLog() {
        val sun = setOf("FIELD_SUN_TIME_ID", "FIELD_SUN_TYPE_ID")
        val timeToSun = setOf("FIELD_TIME_TO_SUN_TIME_ID", "FIELD_SUN_TYPE_ID")
        val expected = mapOf(
            "TYPE_SUNRISE_ID" to sun,
            "TYPE_SUNSET_ID" to sun,
            "TYPE_TIME_TO_SUNRISE_ID" to timeToSun,
            "TYPE_TIME_TO_SUNSET_ID" to timeToSun,
        )
        assertEquals(expected, SessionTrace.SUN_STREAMS)
    }

    /** A sun value says less and less at a sunset: its stream has no time, then it is idle. */
    @Test
    fun aSunValueThatGoesSilentLeavesNoLine() = runTest {
        val configs = listOf(ValueIds.SUNSET, ValueIds.TIME_TO_SUNSET).flatMap {
            listOf(FieldConfig(it, ValueIds.SPEED), FieldConfig(ValueIds.SPEED, it))
        }
        for (config in configs) {
            val id = listOf(config.main, config.second).first { it != ValueIds.SPEED }!!
            val rig = rig(config)
            rig.log.recording = 1
            rig.start()
            rig.send(id, 7_200_000.0)
            advance(3_000)
            val lines = rig.log.details.size
            rig.sendWithoutItsKey(id)
            advance(3_000)
            rig.sendIdle(id)
            advance(3_000)
            assertEquals("$config ${rig.said()}", lines, rig.log.details.size)
        }
    }

    private fun TestScope.turnsWithoutALine(rig: Rig, what: String, turn: () -> Unit) {
        advance(3_000)
        val lines = rig.log.details.size
        val sent = rig.sink.last.description
        turn()
        assertNotEquals(what, sent, rig.sink.last.description)
        assertEquals("${rig.said()}", lines, rig.log.details.size)
    }

    /** Two durations share a unit: the open one would tell when the private one passes the hour. */
    @Test
    fun aDurationBesideAPrivateOneStaysOutToo() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.RIDE_TIME, second = ValueIds.TIME_TO_SUNSET))
        rig.log.recording = 1
        rig.start()
        rig.send(ValueIds.RIDE_TIME, 1_860_000.0)
        rig.send(ValueIds.TIME_TO_SUNSET, 7_200_000.0)
        advance(3_000)
        val inHours = rig.sink.last.description
        assertTrue(inHours, "0:31" in inHours)
        val lines = rig.log.details.size
        rig.send(ValueIds.TIME_TO_SUNSET, 3_000_000.0)
        advance(3_000)
        val inMinutes = rig.sink.last.description
        assertTrue(inMinutes, "31:00" in inMinutes)
        assertEquals(lines, rig.log.details.size)
        assertTrue(rig.said().last(), " main=private second=private " in rig.said().last())
        // Nor does the number of frames say it: once a minute above the hour, then each second.
        assertTrue(rig.sink.frames.size > 1)
        assertEquals(0, rig.log.count(Counter.FRAME))
        rig.session.close()
        assertTrue(rig.said().last(), rig.said().last().endsWith(" frames=private"))
    }

    /** The length of a route and the way to its end, by the value and by what is drawn. */
    @Test
    fun aRoutesNumbersStayOut() = runTest {
        val rig = rig(FieldConfig(main = ValueIds.DISTANCE_TO_DESTINATION))
        rig.log.recording = 1
        rig.start()
        rig.send(ValueIds.DISTANCE_TO_DESTINATION, 81_234.5)
        advance(1_000)
        rig.send(ValueIds.DISTANCE_TO_DESTINATION, 9_876.5)
        advance(1_000)
        val said = rig.said()
        assertTrue("$said", said.none { line -> listOf("81", "9.8", "9.9").any { it in line } })
        assertEquals(2, said.count { it.startsWith("frame ") })
    }

    /** A new value of one of these kinds is private, or is named here as one that is not. */
    @Test
    fun everyValueThatSaysWhereOrWhoIsPrivate() {
        val kinds = Regex(
            "SUN|DESTINATION|ARRIVAL|POI|TOP|CLIMB|REMAINING|WEIGHT|ZONE|FTP|ELEVATION|PERCENT",
        )
        val open = setOf(
            // What the ride has done, not where; a grade; a workout's and a battery's.
            ValueIds.ELEVATION_GAIN,
            ValueIds.ELEVATION_GRADE,
            ValueIds.ELEVATION_GAIN_LAP,
            ValueIds.ELEVATION_LOSS_LAP,
            ValueIds.ELEVATION_GAIN_LAST_LAP,
            ValueIds.ELEVATION_LOSS_LAST_LAP,
            ValueIds.WORKOUT_REMAINING_INTERVAL_DURATION,
            ValueIds.BATTERY_PERCENT,
        )
        val found = ValueTableGen.rows.map { it.id }.filter { kinds.containsMatchIn(it.value) }
        assertEquals(found.toSet() - open, SessionTrace.PRIVATE)
    }

    // A specialty field (KE-201).

    /**
     * A rig of specialty field 2 with [config], in the full-width cell [view]. The recorded
     * measurements hold no card of a row, so these cases run over [Measured.FAKE] alone.
     */
    private fun TestScope.special(
        config: SpecialConfig = TRIO,
        view: ViewInfo = WIDE,
        policies: RidePolicies = AT_ONCE,
    ): Rig {
        assumeTrue("no recorded card", measured == Measured.FAKE)
        return Rig(this, FieldConfig(), view, policies, null, measured, PLACE).apply {
            store.edit { special(PLACE) { config } }
        }
    }

    /** One line of the main and the second value of each card, as the field is spoken. */
    private fun Rig.cards(): List<String> = sink.last.description.split(". ")

    @Test
    fun aTrioDrawsAndSaysItsThreeCards() = runTest {
        val rig = special()
        rig.start()
        assertEquals(listOf("SPEED, --, --", "HR, --", "CAD, --"), rig.cards())
        rig.send(ValueIds.SPEED, 10.0)
        rig.send(ValueIds.AVERAGE_SPEED, 5.0)
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.CADENCE, 88.0)
        advance(1_000)
        assertEquals(listOf("SPEED, 36.0, 18.0", "HR, 142", "CAD, 88"), rig.cards())
        assertEquals(3, rig.sink.last.plan.cards.size)
        assertEquals(rig.sink.frames.size, rig.log.count(Counter.FRAME, PLACE))
        assertEquals(0, rig.log.count(Counter.FRAME, Slot(2)))
        rig.assertHappy()
    }

    /** Its first frame waits for the numbers of all its cards, and a silent one holds it once. */
    @Test
    fun theFirstFrameOfATrioWaitsForAllItsNumbers() = runTest {
        val rig = special(policies = RidePolicies())
        rig.start()
        advance(60)
        rig.send(ValueIds.SPEED, 10.0)
        rig.send(ValueIds.AVERAGE_SPEED, 5.0)
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(40)
        assertEquals("a card has no number yet", emptyList<Long>(), rig.sink.times)
        rig.send(ValueIds.CADENCE, 88.0)
        assertEquals(listOf(100L), rig.sink.times)
        assertEquals(listOf("SPEED, 36.0, 18.0", "HR, 142", "CAD, 88"), rig.cards())

        // Another value in one card waits for its number, another tap for nothing.
        advance(3_000)
        val frames = rig.sink.frames.size
        rig.store.edit { special(PLACE) { it.withCard(2) { FieldConfig(ValueIds.AVERAGE_HR) } } }
        advance(100)
        assertEquals(frames, rig.sink.frames.size)
        advance(150)
        assertEquals(frames + 1, rig.sink.frames.size)
        advance(2_000)
        rig.store.edit { special(PLACE) { it.withCard(0) { c -> c.copy(tap = TapIds.RING_BELL) } } }
        runCurrent()
        assertEquals(testScheduler.currentTime, rig.sink.times.last())
        rig.assertHappy()
    }

    /** Zone look is that of the Trio (KE-206), on each card with a zone, and a new one is sent. */
    @Test
    fun everyCardHasTheZoneLookOfTheTrio() = runTest {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val cadence = FieldConfig(ValueIds.CADENCE)
        val rig = special(SpecialConfig(SpecialIds.TRIO, listOf(zone, cadence, zone)))
        fun look(all: ZoneLook, own: ZoneLook?) {
            rig.store.edit {
                // The smallest size: a tenth fits in the wide letters of the fake font.
                style { it.copy(secondarySize = SecondarySize.MINUS_3, zoneLook = all) }
                special(PLACE) { it.copy(style = own?.let { look -> StylePatch(zoneLook = look) }) }
            }
            advance(1_000)
        }
        look(ZoneLook.TEXT, own = null)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.CADENCE, 88.0)
        rig.send(ValueIds.HR_ZONE, zoneRaw(3) + 0.45)
        advance(1_000)
        assertEquals(listOf("HR, 142, ZONE 3", "CAD, 88", "HR, 142, ZONE 3"), rig.cards())
        val text = rig.sink.last.plan.cards.map { it.plan }
        look(ZoneLook.TEXT, own = ZoneLook.TENTHS)
        assertEquals(listOf("HR, 142, ZONE 3.4", "CAD, 88", "HR, 142, ZONE 3.4"), rig.cards())
        look(ZoneLook.BAR, own = null)
        val bar = rig.sink.last.plan.cards.map { it.plan }
        assertEquals(listOf(true, false, true), text.zip(bar) { was, now -> was.ops != now.ops })
        rig.assertHappy()
    }

    /**
     * How far through the zone the rider is moves the tenth and the fill of the bar, and nothing
     * under Text: there a beat inside the zone sends no frame (KE-206).
     */
    @Test
    fun underTextAZoneSendsNoFrameUntilItsNumberChanges() = runTest {
        // The recorded measurements hold the tenths of the examples alone.
        val looks = if (measured == Measured.FAKE) ZoneLook.entries else listOf(ZoneLook.TEXT)
        for (look in looks) {
            val rig = rig(FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE))
            rig.store.edit { style { it.copy(zoneLook = look) } }
            rig.start()
            rig.send(ValueIds.HEART_RATE, 142.0)
            rig.send(ValueIds.HR_ZONE, zoneRaw(3) + 0.1)
            advance(1_000)
            val before = rig.sink.frames.size
            rig.send(ValueIds.HR_ZONE, zoneRaw(3) + 0.6)
            advance(1_000)
            val sent = if (look == ZoneLook.TEXT) 0 else 1
            assertEquals("$look", before + sent, rig.sink.frames.size)
            rig.assertHappy()
        }
    }

    /** The Karoo's own header stays over a late one: no shapes are drawn for a row of cards. */
    @Test
    fun aLateTrioHasNoStandIn() = runTest {
        val rig = special()
        rig.lane.busy = true
        rig.start()
        advance(5_000)
        assertTrue(rig.sink.standIns.isEmpty())
        assertTrue(rig.sink.frames.isEmpty())
        rig.lane.busy = false
        runCurrent()
        assertEquals(3, rig.sink.last.plan.cards.size)
        rig.assertHappy()
    }

    /** The main value of any card leads: a second value alone waits, as in a Blend. */
    @Test
    fun aMainValueOfAnyCardGoesOutAtOnceAndASecondWaits() = runTest {
        val rig = special()
        rig.start()
        rig.send(ValueIds.CADENCE, 88.0)
        rig.send(ValueIds.AVERAGE_SPEED, 6.0)
        advance(3_000)
        rig.send(ValueIds.CADENCE, 90.0)
        val sent = rig.sink.frames.size
        assertEquals("CAD, 90", rig.cards()[2])
        advance(2_000)
        rig.send(ValueIds.AVERAGE_SPEED, 5.0)
        advance(500)
        assertEquals("not yet", sent, rig.sink.frames.size)
        advance(500)
        assertEquals(sent + 1, rig.sink.frames.size)
        assertEquals("SPEED, --, 18.0", rig.cards()[0])
        rig.assertHappy()
    }

    /** A cell without room for a row: the first card is the whole field, under the field's name. */
    @Test
    fun aNarrowCellShowsTheFirstCardAlone() = runTest {
        val rig = special(view = VIEW)
        rig.start()
        rig.send(ValueIds.SPEED, 10.0)
        advance(1_000)
        assertEquals(listOf("TRIO", "SPEED, 36.0, --"), rig.cards())
        assertEquals(emptyList<Any>(), rig.sink.last.plan.cards)
        rig.assertHappy()
    }

    /**
     * A Trio in a style of its own (KE-209) draws as one does while all Blends have that style.
     * What is not its own follows the style of all Blends, and all of it does after the way back.
     */
    @Test
    fun aTrioDrawsInTheStyleThatIsItsOwn() = runTest {
        val own = StylePatch(colour = ColourId("raspberry"), secondaryLine = Line.ABOVE)
        val mine = special(TRIO.copy(style = own))
        val all = special()
        all.store.edit {
            style { it.copy(colour = ColourId("raspberry"), secondaryLine = Line.ABOVE) }
        }
        val plain = special()
        val rigs = listOf(mine, all, plain)
        fun Rig.shown() = sink.last.plan.cards to sink.last.palette.fill(ColourRole.MainIcon)
        for (rig in rigs) {
            rig.start()
            rig.send(ValueIds.SPEED, 10.0)
            rig.send(ValueIds.AVERAGE_SPEED, 5.0)
            advance(3_000)
        }
        assertEquals(all.shown(), mine.shown())
        assertNotEquals(plain.shown(), mine.shown())

        val before = mine.shown()
        mine.store.edit { style { it.copy(colour = ColourId("mint")) } }
        advance(3_000)
        assertEquals("the colour is its own", before, mine.shown())
        for (rig in listOf(mine, all)) {
            rig.store.edit { style { it.copy(secondarySize = SecondarySize.MINUS_3) } }
        }
        advance(3_000)
        assertNotEquals(before, mine.shown())
        assertEquals("the size is not", all.shown(), mine.shown())

        mine.store.edit { special(PLACE) { it.copy(style = null) } }
        plain.store.edit {
            style { it.copy(colour = ColourId("mint"), secondarySize = SecondarySize.MINUS_3) }
        }
        advance(3_000)
        assertEquals(plain.shown(), mine.shown())
        rigs.forEach { it.assertHappy() }
    }

    /** The cards nobody sees hold nothing up there, and no change of theirs sends the field. */
    @Test
    fun aNarrowCellReadsItsFirstCardAlone() = runTest {
        val rig = special(view = VIEW, policies = RidePolicies())
        rig.start()
        advance(60)
        rig.send(ValueIds.SPEED, 10.0)
        rig.send(ValueIds.AVERAGE_SPEED, 5.0)
        assertEquals("not for the other cards' numbers", listOf(60L), rig.sink.times)
        advance(2_000)
        val sent = rig.sink.frames.size
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.CADENCE, 88.0)
        advance(100)
        assertEquals("the same picture again", sent, rig.sink.frames.size)
        rig.send(ValueIds.SPEED, 11.0)
        assertEquals("at once", testScheduler.currentTime, rig.sink.times.last())
        assertEquals(listOf("TRIO", "SPEED, 39.6, 18.0"), rig.cards())
        rig.assertHappy()
    }

    @Test
    fun anEmptyPlaceSaysItsNameAndATapOpensItsPage() = runTest {
        val none = listOf(
            SpecialConfig(), TRIO.copy(kind = SpecialId("dial")),
            // A Trio nobody has put a value in yet (KE-221).
            SpecialConfig(SpecialIds.TRIO),
        )
        for (config in none) {
            val rig = special(config)
            rig.start()
            assertTrue(rig.cards()[0], rig.cards()[0].startsWith("SPECIALTY 2, "))
            assertEquals(PageLink.SPECIAL, (rig.sink.last.tap as TapTarget).link)
            assertEquals(PLACE, (rig.sink.last.tap as TapTarget).slot)
            rig.assertHappy()
        }
    }

    /**
     * An empty card stays blank beside the others and says nothing (KE-221). A second value without
     * a main one is not read: it would hold back the first frame, and nobody would see it.
     */
    @Test
    fun anEmptyCardStaysBlankBesideTheOthers() = runTest {
        val lone = FieldConfig(second = ValueIds.AVERAGE_POWER)
        val rig = special(TRIO.withCard(1) { lone }, policies = RidePolicies())
        rig.start()
        advance(60)
        rig.send(ValueIds.SPEED, 10.0)
        rig.send(ValueIds.AVERAGE_SPEED, 5.0)
        rig.send(ValueIds.CADENCE, 88.0)
        assertEquals("not for a value nobody sees", listOf(60L), rig.sink.times)
        assertEquals(listOf("SPEED, 36.0, 18.0", "CAD, 88"), rig.cards())
        val cards = rig.sink.last.plan.cards
        assertEquals(listOf(false, true, false), cards.map { it.plan.ops.isEmpty() })
        assertEquals(2, rig.sink.last.plan.ops.size)
        rig.assertHappy()
    }

    /** With the left card empty, the next one with a value stands alone, and is the one read. */
    @Test
    fun aNarrowCellShowsTheFirstCardWithAValue() = runTest {
        val config = TRIO.withCard(0) { FieldConfig(tap = TapIds.RING_BELL, bellVolume = 3) }
        val rig = special(config, view = VIEW, policies = RidePolicies())
        rig.start()
        advance(60)
        rig.send(ValueIds.HEART_RATE, 142.0)
        assertEquals("not for the cadence", listOf(60L), rig.sink.times)
        assertEquals(listOf("TRIO", "HR, 142"), rig.cards())
        assertEquals("the empty card keeps the tap", RingBell(3), rig.sink.last.tap)
        rig.assertHappy()
    }

    /** On tap is the field's: kept in the first card, and no card shows an icon of it. */
    @Test
    fun aTapOnATrioDoesWhatItsFirstCardHolds() = runTest {
        val bell = TRIO.withCard(0) {
            it.copy(tap = TapIds.RING_BELL, bellVolume = 3, tapIcon = true)
        }
        val rig = special(bell)
        rig.start()
        assertEquals(RingBell(3), rig.sink.last.tap)
        val icons = rig.sink.last.plan.cards.map { card ->
            card.plan.ops.count { it is DrawOp.Icon }
        }
        assertEquals("the icons of the values alone", listOf(2, 1, 1), icons)
        rig.store.edit { special(PLACE) { it.withCard(0) { c -> c.copy(tap = TapIds.NONE) } } }
        advance(1_000)
        assertNull(rig.sink.last.tap)
        rig.store.edit { special(PLACE) { it.withCard(1) { c -> c.copy(tap = TapIds.RING_BELL) } } }
        advance(1_000)
        assertNull("a tap in another card is none", rig.sink.last.tap)
        rig.assertHappy()
    }

    /** A field of one value tells of a recording as a Blend does, a Trio has no room (KE-216). */
    @Test
    fun aRecordingShowsOnAFieldOfOneValueAndNotOnATrio() = runTest {
        for ((config, shows) in listOf(HEART_RATE to true, TRIO to false)) {
            val rig = special(
                config.withCard(0) { it.copy(tap = TapIds.RECORD_VIDEO, tapIcon = true) },
            )
            rig.start()
            advance(2_000)
            val dot = CaptureState(true, CaptureSigns(video = TapSign.DOT))
            for (state in listOf(CaptureState(true), dot)) {
                rig.capture.value = state
                advance(2_000)
                val plan = rig.sink.last.plan
                val icons = (plan.ops + plan.cards.flatMap { it.plan.ops })
                    .filterIsInstance<DrawOp.Icon>().map { it.id }
                assertEquals("${config.kind}", shows, TapMark.VIDEO in icons)
                assertEquals("${config.kind}", shows && state == dot, TapMark.DOT in icons)
                assertTrue("${config.kind}", (rig.sink.last.tap as CaptureTap).direct)
            }
            rig.assertHappy()
        }
    }

    /**
     * Side by side the cards are Header in every style: the rider's Baseline does not reach them,
     * their colour and the rest of the style do. In a field high enough for rows it does.
     */
    @Test
    fun aTrioIsInTheRidersLayoutOnlyInRows() = runTest {
        for ((view, rows) in listOf(WIDE to false, WIDE.copy(h = 642) to true)) {
            val rig = special(view = view)
            rig.store.edit { style { it.copy(layout = Layout.BASELINE) } }
            rig.start()
            val baseline = rig.sink.last.plan
            assertEquals(3, rig.cards().size)
            assertEquals(3, baseline.cards.size)
            assertEquals(rows, baseline.cards.all { it.x == 0 })
            rig.store.edit { style { it.copy(layout = Layout.HEADER) } }
            advance(1_000)
            assertEquals(rows, baseline != rig.sink.last.plan)
            rig.assertHappy()
        }
    }

    /**
     * Main size Same for all holds for the rows of a Trio with a second value of its own size too
     * (KE-209): their numbers are as large as those of a Trio in the style of all Blends.
     */
    @Test
    fun theRowsOfATrioAreAsLargeAsTheOtherFields() = runTest {
        val own = StylePatch(secondarySize = SecondarySize.MINUS_3)
        val (mine, all) = listOf(TRIO.copy(style = own), TRIO).map { config ->
            val rig = special(config, WIDE.copy(h = 642))
            rig.store.edit { style { it.copy(mainSize = MainSize.SAME) } }
            rig.start()
            rig.send(ValueIds.SPEED, 10.0)
            rig.send(ValueIds.AVERAGE_SPEED, 5.0)
            rig.send(ValueIds.HEART_RATE, 142.0)
            rig.send(ValueIds.CADENCE, 88.0)
            advance(1_000)
            rig.assertHappy()
            rig.sink.last.plan.cards.map { it.plan.fit }
        }
        assertEquals(all.map { it.main }, mine.map { it.main })
        assertNotEquals("the second value's size is its own", all[0].second, mine[0].second)
    }

    /** A failed assembly keeps the last content; before any there is the field's own name. */
    @Test
    fun aFailedTrioIsNeverBlank() = runTest {
        val rig = special()
        rig.catalogue.fail = true
        rig.start()
        assertEquals("SPECIALTY 2, --", rig.sink.last.description)
        rig.catalogue.fail = false
        rig.send(ValueIds.HEART_RATE, 142.0)
        advance(1_000)
        assertEquals("HR, 142", rig.cards()[1])
        rig.catalogue.fail = true
        rig.send(ValueIds.HEART_RATE, 143.0)
        advance(1_000)
        assertEquals("HR, 142", rig.cards()[1])
        rig.assertNoBlank()
    }

    @Test
    fun aPreviewOfATrioShowsItsSamples() = runTest {
        val rig = special(view = WIDE.copy(preview = true))
        rig.start()
        assertEquals(3, rig.cards().size)
        assertTrue(rig.sink.last.description, "--" !in rig.sink.last.description)
        assertNull(rig.sink.last.tap)
    }

    private fun FieldPlan.signs(): List<String> = ops.filterIsInstance<DrawOp.Line>()
        .filter { it.role == ColourRole.SignInk }.map { it.text }

    /**
     * The Karoo's page editor and its list of fields say which field a Trio is where the row has
     * no room: a stripe over its first card there, the whole row in small here, as a piece of a
     * page (KE-221).
     */
    @Test
    fun aPreviewWithoutRoomForTheRowSaysWhichFieldItIs() = runTest {
        val editor = special(view = VIEW.copy(w = 236, h = 125, preview = true))
        editor.start()
        assertEquals(listOf("TRIO"), editor.sink.last.plan.signs())
        assertEquals(emptyList<Any>(), editor.sink.last.plan.cards)
        assertEquals("TRIO", editor.cards()[0])
        assertTrue(editor.cards()[1], editor.cards()[1].startsWith("SPEED, "))
        assertEquals(2, editor.cards().size)
        editor.assertHappy()

        val list = special(view = VIEW.copy(w = 240, h = 128, gridH = 12, preview = true))
        list.start()
        assertEquals(emptyList<String>(), list.sink.last.plan.signs())
        val roles = list.sink.last.plan.ops.filterIsInstance<DrawOp.Poly>().map { it.role }
        assertEquals(setOf(ColourRole.PiecePage, ColourRole.PieceField), roles.toSet())
        assertEquals(3, list.sink.last.plan.cards.size)
        assertEquals(240 to 128, list.sink.last.plan.let { it.w to it.h })
        assertEquals(3, list.cards().size)
        assertNull(list.sink.last.tap)
        list.assertHappy()
    }

    /** On a ride the stripe stays, with and without data, and only where the row has no room. */
    @Test
    fun aRidePageHasTheStripeWhereTheRowHasNoRoom() = runTest {
        val narrow = listOf(
            VIEW, VIEW.copy(w = 236, h = 125), VIEW.copy(w = 240, h = 128, gridH = 12),
        )
        for (view in narrow + WIDE + WIDE.copy(preview = true)) {
            val rig = special(view = view)
            val signs = if (view in narrow) listOf("TRIO") else emptyList()
            rig.start()
            assertEquals("$view", signs, rig.sink.last.plan.signs())
            rig.send(ValueIds.SPEED, 10.0)
            advance(1_000)
            assertEquals("$view", signs, rig.sink.last.plan.signs())
            if (view in narrow) assertEquals(emptyList<Any>(), rig.sink.last.plan.cards)
            rig.assertHappy()
        }
    }

    /** The log names the field and each card's readings, by the keys the record has. */
    @Test
    fun theDebugLogTellsEveryCard() = runTest {
        val rig = special()
        rig.log.recording = 1
        rig.start()
        rig.send(ValueIds.CADENCE, 88.0)
        advance(1_000)
        val said = rig.said()
        assertTrue("$said", said.all { " special=2" in it && "slot=" !in it })
        for (role in listOf(" main=", " second=", " main2=", " main3=")) {
            assertTrue("$role in $said", said.any { it.startsWith("reading ") && role in it })
        }
        assertTrue("no second value", said.any { it.endsWith(" second2=- -") })
    }

    /** One private card and the whole field's texts and its number of frames stay out. */
    @Test
    fun aPrivateCardKeepsTheFieldsTextsOut() = runTest {
        val rig = special(TRIO.withCard(1) { FieldConfig(ValueIds.DISTANCE_TO_DESTINATION) })
        rig.log.recording = 1
        rig.start()
        rig.send(ValueIds.DISTANCE_TO_DESTINATION, 81_234.5)
        advance(2_000)
        assertTrue(rig.cards()[1], "81" in rig.cards()[1])
        val said = rig.said()
        assertTrue("$said", said.none { "81" in it })
        assertEquals(0, rig.log.count(Counter.FRAME, PLACE))
        rig.session.close()
        assertTrue(rig.said().last(), rig.said().last().endsWith(" frames=private"))
    }

    /** Another place's record, or a Blend's, is not this field's: it sends nothing. */
    @Test
    fun aChangeOfAnotherFieldSendsNothing() = runTest {
        val rig = special()
        rig.start()
        advance(2_000)
        val sent = rig.sink.frames.size
        rig.store.edit {
            special(SpecialSlot(1)) { TRIO }
            field(Slot(2)) { HR_PAIR }
        }
        advance(2_000)
        assertEquals(sent, rig.sink.frames.size)
        rig.store.edit { special(PLACE) { it.withCard(2) { HR_PAIR } } }
        advance(1_000)
        assertEquals("HR, --, --", rig.cards()[2])
    }

    // A field of one value and its zone bar (KE-206).

    /** Heart rate and Power, with each value of its switch. */
    private val ofOneValue = listOf(HEART_RATE) + ZoneFields.POWERS.map { POWER.withMain(it) }

    private fun SpecialConfig.withMain(id: ValueId) = withCard(0) { it.copy(main = id) }

    private val SpecialConfig.main: ValueId get() = checkNotNull(cards.first().main)
    private val SpecialConfig.average: ValueId get() = checkNotNull(cards.first().second)

    private fun Rig.bar(): List<Double>? = ZoneBars.box(sink.last.plan)

    private fun typeOf(id: ValueId): String =
        (CATALOGUE.byId(id)!!.source as SourceDef.Stream).typeId

    /** Two streams, its value's and the average's: the Karoo's own zone stream is not needed. */
    @Test
    fun aFieldOfOneValueReadsItsTwoStreamsAlone() = runTest {
        for (config in ofOneValue) for (view in listOf(VIEW, WIDE)) {
            val rig = special(config, view)
            rig.start()
            assertEquals(setOf(typeOf(config.main), typeOf(config.average)), rig.link.open)
            rig.session.close()
            rig.assertHappy()
        }
    }

    /** It is a whole field in every cell: no cards, and no stripe with a name in the half cell. */
    @Test
    fun aFieldOfOneValueIsOneFieldInAHalfCellToo() = runTest {
        for (view in listOf(VIEW, WIDE)) for (layout in Layout.entries) {
            val rig = special(HEART_RATE, view)
            rig.store.edit { style { it.copy(layout = layout, averageBar = true) } }
            rig.start()
            rig.send(ValueIds.HEART_RATE, 142.4)
            rig.send(ValueIds.AVERAGE_HR, 136.2)
            advance(1_000)
            assertEquals("HR, 142, 136", rig.sink.last.description)
            val plan = rig.sink.last.plan
            assertEquals(emptyList<Any>(), plan.cards)
            assertEquals(emptyList<String>(), plan.signs())
            assertEquals(5, ZoneBars.parts(plan).size)
            assertEquals("142 is in the second zone", "2", ZoneBars.number(plan)?.text)
            assertNotNull("up to the average", ZoneBars.average(plan))
            rig.assertHappy()
        }
    }

    /** The first number of the new value takes the place of the old one: no "--" between them. */
    @Test
    fun aTurnOfThePowerSwitchWaitsForTheNewNumber() = runTest {
        val rig = special(POWER, policies = RidePolicies())
        rig.start()
        rig.send(POWER.main, 245.0)
        rig.send(POWER.average, 198.0)
        advance(3_000)
        for ((i, id) in ZoneFields.POWERS.filter { it != POWER.main }.withIndex()) {
            val before = rig.sink.last.description
            val frames = rig.sink.frames.size
            rig.store.edit { special(PLACE) { it.withMain(id) } }
            advance(100)
            assertEquals(frames, rig.sink.frames.size)
            assertEquals(before, rig.sink.last.description)
            rig.send(id, 230.0 + i)
            assertEquals(frames + 1, rig.sink.frames.size)
            assertTrue(rig.sink.last.description, ", ${230 + i}, 198" in rig.sink.last.description)
            assertTrue(typeOf(id) in rig.link.open)
            advance(3_000)
        }
        rig.assertHappy()
    }

    /**
     * Numbers of every shape with an average, gaps, and a sensor that is gone and comes back: the
     * bar is in one place, or in one of [places].
     */
    private fun TestScope.ride(
        at: String,
        rig: Rig,
        config: SpecialConfig,
        numbers: List<Double>,
        places: Int = 1,
    ) {
        val (value, average) = config.main to config.average
        val seen = LinkedHashSet<String>()
        val boxes = LinkedHashMap<List<Double>?, String>()
        fun look(what: String) {
            advance(1_000)
            seen += rig.sink.last.description
            boxes.putIfAbsent(rig.bar(), what)
        }
        fun tell(id: ValueId, sample: StreamSample) {
            rig.link.send(typeOf(id), sample)
            runCurrent()
        }
        rig.start()
        look("before the first number")
        for (state in listOf(StreamSample.NotAvailable, StreamSample.Searching)) {
            tell(value, state)
            tell(average, state)
            look("$state, never a number")
        }
        rig.send(value, numbers.last())
        look("no average yet")
        for (mean in listOf(0.0, 9.6, 71.2, 136.2, 208.0)) for (number in numbers) {
            rig.send(value, number)
            rig.send(average, mean)
            look("$number beside $mean")
        }
        val gaps = listOf(
            StreamSample.Idle, StreamSample.Searching, StreamSample.NotAvailable, StreamSample.Lost,
        )
        for (gap in gaps) for (number in listOf(numbers.first(), numbers.last())) {
            rig.send(value, number)
            look("back at $number")
            tell(value, gap)
            look("$gap after $number")
            tell(average, gap)
            look("$gap of both after $number")
            advance(61_000)
            look("$gap for a minute after $number")
        }
        rig.sendWithoutItsKey(value)
        look("a point without its key")
        assertEquals("$at: $boxes", places, boxes.size)
        assertTrue("$at: no bar", null !in boxes)
        assertTrue("$at: $seen", seen.size > numbers.size * 5)
        rig.assertHappy()
    }

    /**
     * The rule the bar was drawn by: its place and its size are the same for the whole ride,
     * whatever the numbers do, in half cells and in full width, in each style. Not in the lowest
     * full-width cells: Header has no room there for the high digits of the fake font. The small
     * bar of Power has a second place, over 1000 watts ([theSmallBarOfPowerGivesWayOver1000Watts]).
     * `ZoneBarPlaceTest` of `:app-core` holds the place in every cell.
     */
    @Test
    fun aWholeRideNeverMovesTheBar() = runTest {
        val rides = listOf(
            HEART_RATE to listOf(0.0, 58.0, 142.0, 200.0),
            POWER to listOf(0.0, 88.0, 245.0, 999.0, 1084.0),
            POWER.withMain(ValueIds.POWER) to listOf(0.0, 88.0, 245.0, 999.0, 1084.0),
        )
        val views = listOf(
            VIEW, VIEW.copy(h = 148, textSizeSp = 50, gridH = 17),
            WIDE.copy(h = 190, textSizeSp = 90, gridH = 21),
        )
        val header = Line.entries.map { Layout.HEADER to it }
        val styles = header + (Layout.BASELINE to Line.BELOW)
        for ((config, numbers) in rides) for (view in views) for ((layout, line) in styles) {
            val rig = special(config, view)
            rig.store.edit { style { it.copy(layout = layout, secondaryLine = line) } }
            val cell = "${view.w}x${view.h}"
            val small = config != HEART_RATE && view.w < 240 && layout == Layout.BASELINE
            val at = "${config.main.value} $cell $layout $line"
            ride(at, rig, config, numbers, places = if (small) 2 else 1)
            rig.session.close()
        }
    }

    /**
     * Over 1000 W: with Rarely the small bar of Power is longer, and as short as with Often from
     * 1000 watts on, for as long as the number is there. With Often it has one place.
     */
    @Test
    fun theSmallBarOfPowerGivesWayOver1000Watts() = runTest {
        val watts = listOf(245.0, 999.0, 1000.0, 1084.0, 999.0, 88.0)
        fun TestScope.bars(often: Boolean): List<List<Double>?> {
            val rig = special(POWER, VIEW)
            rig.store.edit { style { it.copy(layout = Layout.BASELINE, over1000 = often) } }
            rig.start()
            rig.send(POWER.average, 198.0)
            val bars = watts.map {
                rig.send(POWER.main, it)
                advance(1_000)
                rig.bar()
            }
            rig.assertHappy()
            rig.session.close()
            return bars
        }
        val short = bars(often = true).distinct().single()
        val rarely = bars(often = false)
        val long = rarely.first()
        assertNotEquals(short, long)
        assertEquals(listOf(long, long, short, short, long, long), rarely)
    }

    /** Nor does one move that comes before the rider's zones are known, whenever they come. */
    @Test
    fun aBarThatCannotWaitForTheProfileStaysWhereItIs() = runTest {
        for (config in listOf(HEART_RATE, POWER)) for (view in listOf(VIEW, WIDE)) {
            val rig = special(config, view, RidePolicies())
            val start = testScheduler.currentTime
            rig.link.profile.value = null
            rig.start()
            rig.send(config.main, 142.0)
            rig.send(config.average, 136.0)
            advance(249)
            assertEquals("it waits a moment", emptyList<Long>(), rig.sink.times)
            advance(1)
            assertEquals(listOf(start + 250), rig.sink.times)
            val empty = rig.sink.last.plan
            assertNotNull(ZoneBars.box(empty))
            assertNull("nobody knows the zone", ZoneBars.number(empty))
            rig.link.profile.value = PROFILE
            advance(1_000)
            assertEquals(2, rig.sink.frames.size)
            assertEquals(ZoneBars.box(empty), rig.bar())
            assertNotEquals(empty.ops, rig.sink.last.plan.ops)
            rig.assertHappy()
        }
    }

    /**
     * A zone of a Blend has its bar from the first frame on too, empty until the zone is known, and
     * in one place while the numbers and the zone change, come and go.
     */
    @Test
    fun theBarOfABlendStaysWhereItIsToo() = runTest {
        assumeTrue("the bar has no recorded widths", measured == Measured.FAKE)
        for (view in listOf(VIEW, WIDE)) {
            val rig = rig(FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE), view)
            rig.link.profile.value = null
            rig.start()
            val boxes = LinkedHashSet(listOf(rig.bar()))
            fun look() {
                advance(1_000)
                boxes += rig.bar()
            }
            rig.send(ValueIds.HEART_RATE, 142.0)
            rig.send(ValueIds.HR_ZONE, zoneRaw(2) + 0.7)
            look()
            assertNull("nobody knows the zones", ZoneBars.number(rig.sink.last.plan))
            rig.link.profile.value = PROFILE
            look()
            assertEquals("2", ZoneBars.number(rig.sink.last.plan)?.text)
            for ((i, rate) in listOf(0.0, 58.0, 142.0, 200.0).withIndex()) {
                rig.send(ValueIds.HEART_RATE, rate)
                rig.send(ValueIds.HR_ZONE, zoneRaw(i + 1) + 0.3 * i)
                look()
            }
            for (gap in listOf(StreamSample.Searching, StreamSample.NotAvailable)) {
                rig.link.send("TYPE_HR_ZONE_ID", gap)
                look()
                assertNull("$gap", ZoneBars.number(rig.sink.last.plan))
                rig.send(ValueIds.HR_ZONE, zoneRaw(5))
                look()
            }
            assertEquals("$boxes", 1, boxes.size)
            assertNotNull(boxes.single())
            rig.assertHappy()
        }
    }

    /**
     * The first frame of every field with a zone bar waits for the zones, as for its numbers. No
     * other field does, nor a zone nobody sees in a narrow Trio.
     */
    @Test
    fun theFirstFrameOfAZoneBarWaitsForTheProfile() = runTest {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val trio = TRIO.withCard(0) { FieldConfig(ValueIds.CADENCE) }.withCard(2) { zone }
        // Its bar is there in every look.
        val titled = trio.copy(style = TEXT, averageTitle = AverageTitle.BAR_ABOVE)
        val waits = listOf(
            special(HEART_RATE, policies = RidePolicies()) to true,
            special(POWER, view = VIEW, policies = RidePolicies()) to true,
            special(trio, policies = RidePolicies()) to true,
            special(trio, view = VIEW, policies = RidePolicies()) to false,
            special(trio.copy(style = TEXT), policies = RidePolicies()) to false,
            special(titled, policies = RidePolicies()) to true,
            special(titled, view = VIEW, policies = RidePolicies()) to false,
            rig(zone, policies = RidePolicies()) to true,
            rig(zone.copy(style = TEXT), policies = RidePolicies()) to false,
            rig(HR_PAIR, policies = RidePolicies()) to false,
        )
        for ((i, case) in waits.withIndex()) {
            val (rig, wait) = case
            val at = testScheduler.currentTime
            rig.link.profile.value = null
            rig.start()
            val numbers = listOf(
                ValueIds.HEART_RATE to 142.0, ValueIds.AVERAGE_HR to 136.0,
                ValueIds.HR_ZONE to zoneRaw(2), POWER.main to 245.0, POWER.average to 198.0,
                ValueIds.CADENCE to 88.0,
            )
            for ((id, number) in numbers) rig.send(id, number)
            advance(100)
            assertEquals("$i", if (wait) emptyList() else listOf(at), rig.sink.times)
            rig.link.profile.value = PROFILE
            runCurrent()
            if (wait) assertEquals("$i", listOf(at + 100), rig.sink.times)
            rig.session.close()
            rig.assertHappy()
        }
    }

    /** The end of the average's line is the average's: it waits with it for the next number. */
    @Test
    fun anAverageAloneWaitsWithItsEndOfTheBar() = runTest {
        val rig = special(HEART_RATE)
        rig.store.edit { style { it.copy(averageBar = true) } }
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(3_000)
        val sent = rig.sink.frames.size
        val end = ZoneBars.average(rig.sink.last.plan)
        rig.send(ValueIds.AVERAGE_HR, 126.0)
        advance(799)
        assertEquals("not yet", sent, rig.sink.frames.size)
        advance(1)
        assertEquals(sent + 1, rig.sink.frames.size)
        assertEquals("HR, 142, 126", rig.sink.last.description)
        assertNotEquals(end, ZoneBars.average(rig.sink.last.plan))

        // The Karoo sends the average with a fraction, new each second: nobody sees that one.
        for (mean in listOf(126.1, 126.2, 126.3, 126.4)) {
            advance(1_000)
            rig.send(ValueIds.AVERAGE_HR, mean)
        }
        advance(900)
        assertEquals(sent + 1, rig.sink.frames.size)

        // A new number goes out at once and takes a new average along.
        rig.send(ValueIds.AVERAGE_HR, 125.0)
        advance(200)
        rig.send(ValueIds.HEART_RATE, 143.0)
        assertEquals(testScheduler.currentTime, rig.sink.times.last())
        assertEquals("HR, 143, 125", rig.sink.last.description)
        rig.assertHappy()
    }

    /**
     * With the average as the title too: an average alone waits for the next number, and never
     * holds one back. The field still says the name of each card.
     */
    @Test
    fun anAverageAsTheTitleWaitsForTheNextNumber() = runTest {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val cards = listOf(zone, FieldConfig(ValueIds.CADENCE), FieldConfig())
        val rig = special(
            SpecialConfig(SpecialIds.TRIO, cards, averageTitle = AverageTitle.BAR_BELOW),
        )
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        rig.send(ValueIds.CADENCE, 88.0)
        advance(3_000)
        assertEquals(listOf("HR, 142, 136", "CAD, 88"), rig.cards())
        val sent = rig.sink.frames.size
        rig.send(ValueIds.AVERAGE_HR, 126.0)
        advance(799)
        assertEquals("not yet", sent, rig.sink.frames.size)
        rig.send(ValueIds.HEART_RATE, 143.0)
        assertEquals(testScheduler.currentTime, rig.sink.times.last())
        assertEquals(listOf("HR, 143, 126", "CAD, 88"), rig.cards())
        rig.assertHappy()
    }

    /** What the page of a Trio sets is on the ride, in the rider's own zones. */
    @Test
    fun aTriosAverageAsTheTitleIsDrawnInTheRidersZones() = runTest {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val watts = FieldConfig(ValueIds.POWER, ValueIds.POWER_ZONE)
        val rig = special(
            SpecialConfig(
                SpecialIds.TRIO, listOf(zone, FieldConfig(ValueIds.CADENCE), watts),
                averageTitle = AverageTitle.BAR_BELOW, averageColour = AverageColour.NAME,
            ),
        )
        rig.start()
        rig.send(ValueIds.HEART_RATE, 122.0)
        rig.send(ValueIds.AVERAGE_HR, 160.0)
        rig.send(ValueIds.POWER, 205.0)
        rig.send(ValueIds.AVERAGE_POWER, 198.0)
        advance(1_000)
        val card = rig.sink.last.plan.cards.first().plan
        val title = card.ops.filterIsInstance<DrawOp.Glyph>()
            .filter { it.role == ColourRole.Name }
        assertEquals("160", title.joinToString("") { it.ch.toString() })
        // 122 is in zone 2 of PROFILE and in zone 1 of a sample.
        assertEquals("2", ZoneBars.number(card)?.text)
        // And 205 W in zone 3, which a sample has in zone 2.
        assertEquals("3", ZoneBars.number(rig.sink.last.plan.cards[2].plan)?.text)
        rig.assertHappy()
    }

    /** Secondary icon Off leaves the icon out on the ride too. */
    @Test
    fun aTriosBarHasNoIconOnTheRideEither() = runTest {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val icons = listOf(true, false).map { on ->
            val rig = special(
                SpecialConfig(SpecialIds.TRIO, listOf(zone, zone, zone), secondIcon = on),
            )
            rig.start()
            advance(1_000)
            rig.assertHappy()
            rig.sink.last.plan.cards.first().plan.ops.count { it is DrawOp.Icon }
        }
        assertEquals(listOf(2, 1), icons)
    }

    /** Zones the rider changes on the ride are drawn at once, in the same bar. */
    @Test
    fun newZonesInTheProfileAreDrawn() = runTest {
        val rig = special(HEART_RATE)
        rig.start()
        rig.send(ValueIds.HEART_RATE, 142.0)
        rig.send(ValueIds.AVERAGE_HR, 136.0)
        advance(3_000)
        val before = rig.bar()
        assertEquals("2", ZoneBars.number(rig.sink.last.plan)?.text)
        rig.link.profile.value = OTHER_ZONES
        runCurrent()
        assertEquals("4", ZoneBars.number(rig.sink.last.plan)?.text)
        assertEquals(before, rig.bar())
        // A profile without zones leaves the pair alone.
        rig.link.profile.value = PROFILE.copy(zones = ZoneCounts(0, 0), limits = ZoneLimits.NONE)
        advance(1_000)
        assertNull(rig.bar())
        assertEquals("HR, 142, 136", rig.sink.last.description)
        rig.assertHappy()
    }

    /** A rider who rolls has 0 W, which is a number, and in the first zone. */
    @Test
    fun aRestingPowerIsInTheFirstZone() = runTest {
        val rig = special(POWER, view = WIDE)
        rig.start()
        rig.sendIdle(POWER.main)
        advance(1_000)
        assertTrue(rig.sink.last.description, ", 0, --" in rig.sink.last.description)
        assertEquals("1", ZoneBars.number(rig.sink.last.plan)?.text)
        rig.assertHappy()
    }

    /** It has room for the bell of its tap, as a Blend has, in the page editor's preview too. */
    @Test
    fun aFieldOfOneValueShowsItsBell() = runTest {
        for (view in listOf(VIEW, WIDE, WIDE.copy(preview = true))) {
            val rig = special(
                HEART_RATE.withCard(0) { it.copy(tap = TapIds.RING_BELL, bellVolume = 3) }, view,
            )
            fun bell() = rig.sink.last.plan.ops.any { it is DrawOp.Icon && it.id == TapMark.BELL }
            rig.log.recording = 1
            rig.start()
            assertFalse(bell())
            if (!view.preview) assertEquals(RingBell(3), rig.sink.last.tap)
            rig.store.edit { special(PLACE) { it.withCard(0) { c -> c.copy(tapIcon = true) } } }
            advance(1_000)
            assertTrue(bell())
            assertTrue(rig.said().last(), " bell=TEXT " in rig.said().last())
            rig.assertHappy()
        }
    }

    /** The page editor and the Karoo's list of fields show it with the zones of a sample. */
    @Test
    fun aPreviewOfAFieldOfOneValueHasItsBarToo() = runTest {
        val list = VIEW.copy(w = 240, h = 128, gridH = 12)
        for (view in listOf(WIDE, VIEW, list)) for (config in ofOneValue) {
            val rig = special(config, view.copy(preview = true))
            rig.store.edit { style { it.copy(averageBar = true) } }
            rig.link.profile.value = null
            rig.start()
            val plan = rig.sink.last.plan
            assertTrue(rig.sink.last.description, "--" !in rig.sink.last.description)
            assertNotNull(rig.bar())
            assertNotNull(ZoneBars.average(plan))
            assertEquals(emptyList<String>(), plan.signs())
            assertEquals(emptySet<String>(), rig.link.open)
            assertNull(rig.sink.last.tap)
            rig.assertHappy()
        }
    }

    /**
     * A zone beside its number marks the zone's limit. So the log says nothing of the bar: two
     * riders with other zones leave the same lines, and new zones leave none.
     */
    @Test
    fun theZoneOfANumberIsInNoLine() = runTest {
        for ((config, number) in listOf(HEART_RATE to 142.0, POWER to 245.0)) {
            val rigs = listOf(PROFILE, OTHER_ZONES).map { profile ->
                val rig = special(config).apply { link.profile.value = profile }
                rig.log.recording = 1
                rig.start()
                for (step in 0..40 step 10) {
                    rig.send(config.main, number + step)
                    rig.send(config.average, number - step)
                    advance(2_000)
                }
                rig.send(config.main, number)
                advance(2_000)
                rig
            }
            val (mine, others) = rigs
            assertNotEquals(mine.sink.last.plan.ops, others.sink.last.plan.ops)
            val said = mine.said()
            assertEquals(said, others.said())
            assertTrue("$said", said.count { it.startsWith("frame ") } > 5)
            assertTrue("$said", said.none { "zone" in it.lowercase() })

            val lines = mine.log.details.size
            val frames = mine.sink.frames.size
            mine.link.profile.value = OTHER_ZONES
            advance(2_000)
            assertEquals(frames + 1, mine.sink.frames.size)
            assertEquals("${mine.said()}", lines, mine.log.details.size)
        }
    }

    // The rig.

    private class Rig(
        val scope: TestScope,
        config: FieldConfig,
        view: ViewInfo,
        policies: RidePolicies,
        display: DisplaySource?,
        measured: Measured,
        slot: FieldPlace = Slot(1),
    ) {
        val link = FakeKarooLink().apply { profile.value = PROFILE }
        val log = RecordingLog()
        val sink = FakeSink { scope.testScheduler.currentTime }
        val place = FakePlace()
        val lane = BusyLane(StandardTestDispatcher(scope.testScheduler))
        val locale = FakeLocale()
        val theme = FakeTheme()
        val capture = MutableStateFlow(CaptureState())
        val metrics = FailingMetrics(measured.metrics())
        val catalogue = FailingCatalogue(CATALOGUE)
        val store = ConfigStore(MemoryKeyValue(), newestRelease = "1.0.0").apply {
            edit { field(Slot(1)) { config } }
        }
        var closes = 0
        val closed: Boolean get() = closes > 0

        val session = FieldSession(
            slot = slot,
            view = view,
            sink = sink,
            deps = SessionDeps(
                config = store,
                values = ValueHub(
                    link,
                    CATALOGUE,
                    memory = RuntimeStore(MemoryKeyValue()),
                    now = { scope.testScheduler.currentTime },
                    sinceBoot = { null },
                    scope = scope.backgroundScope,
                    log = log,
                ),
                link = link,
                engine = engine(metrics),
                catalogue = catalogue,
                theme = theme,
                place = display?.let {
                    KarooPageSource(link, policies, it) { scope.testScheduler.currentTime }
                        .enter(TYPE, view)
                } ?: place,
                locale = locale,
                policies = policies,
                log = log,
                lane = lane,
                strings = StringTables::strings,
                fieldNames = StringTables::fieldNames,
                standInMetrics = { FakeMetrics },
                capture = capture,
            ),
            now = { scope.testScheduler.currentTime },
            onClose = { closes++ },
        )

        fun start() {
            session.start(scope.backgroundScope)
            scope.runCurrent()
        }

        /** The Karoo says that [id]'s stream is silent. */
        fun sendIdle(id: ValueId) {
            val source = CATALOGUE.byId(id)!!.source as SourceDef.Stream
            link.send(source.typeId, StreamSample.Idle)
            scope.runCurrent()
        }

        /** A point of [id]'s stream that has all but its number. */
        fun sendWithoutItsKey(id: ValueId) {
            val source = CATALOGUE.byId(id)!!.source as SourceDef.Stream
            link.send(source.typeId, StreamSample.Streaming(mapOf("ANOTHER_FIELD_ID" to 1.0)))
            scope.runCurrent()
        }

        /** A point of [id]'s stream with its raw number, as the Karoo sends it. */
        fun send(id: ValueId, value: Double) {
            val (typeId, fieldId) = when (val source = CATALOGUE.byId(id)!!.source) {
                is SourceDef.Stream -> source.typeId to source.fieldId
                is SourceDef.ZoneStream -> source.typeId to source.fieldId
                else -> error("not a stream: $id")
            }
            link.send(typeId, StreamSample.Streaming(mapOf(fieldId to value)))
            scope.runCurrent()
        }

        /** No frame was drawn by the safe plan, none was blank. */
        fun assertHappy() {
            assertEquals(log.lines.toString(), 0, log.count(Counter.SAFE_PLAN))
            assertNoBlank()
        }

        fun assertNoBlank() {
            assertEquals(0, log.count(Counter.BLANK))
            assertTrue(log.lines.none { it.startsWith("E field.blank") })
        }
    }

    /** Moves the clock and runs what is due at the end too. */
    private fun TestScope.advance(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    /** With a [display] the page is the Karoo's own, as its link tells it, not the fake one. */
    private fun TestScope.rig(
        config: FieldConfig,
        view: ViewInfo = VIEW,
        policies: RidePolicies = AT_ONCE,
        display: DisplaySource? = null,
    ) = Rig(this, config, view, policies, display, measured)

    /** The page the Karoo tells, with the field on it or not. */
    private fun pageOf(shown: Boolean) = (VIEW.gridW to VIEW.gridH).let { grid ->
        PageSnapshot(listOf(grid, grid), if (shown) mapOf(TYPE to listOf(grid)) else emptyMap())
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun measured(): List<Measured> = Measured.entries

        /** The full data type id of the field, as a page names it. */
        const val TYPE = "TYPE_EXT::doppio::doppio-1"

        /** The cell 238x126, exact: a half-width cell of the data page. */
        val VIEW = ViewInfo(
            w = 238,
            h = 126,
            textSizeSp = 46,
            gridW = 30,
            gridH = 15,
            boundaries = true,
            align = Align.RIGHT,
            preview = false,
        )

        /** The full-width cell of 148 px, where a specialty field shows all its cards. */
        val WIDE = VIEW.copy(w = 478, h = 148, gridW = 60, gridH = 17)

        val PLACE = SpecialSlot(2)

        val TRIO = SpecialConfig(
            SpecialIds.TRIO,
            listOf(
                FieldConfig(main = ValueIds.SPEED, second = ValueIds.AVERAGE_SPEED),
                FieldConfig(main = ValueIds.HEART_RATE),
                FieldConfig(main = ValueIds.CADENCE),
            ),
        )

        val HR_PAIR = FieldConfig(main = ValueIds.HEART_RATE, second = ValueIds.AVERAGE_HR)

        val HEART_RATE = SpecialConfig(SpecialIds.HEART_RATE).withCard(0) { HR_PAIR }

        val POWER = SpecialConfig(SpecialIds.POWER).withCard(0) {
            FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)
        }

        /** A style of its own that shows a zone as its number alone. */
        val TEXT = StylePatch(zoneLook = ZoneLook.TEXT)

        /** After how long a field with no frame shows its stand-in. */
        val STAND_IN_MS = RidePolicies().standInAfterMs

        /**
         * The default policies, but no wait for the first numbers. Most cases send them later
         * than any wait, and count their frames from the first one.
         */
        val AT_ONCE = RidePolicies(firstWaitMs = 0)

        val PACING = RidePolicies().pacing

        /** How long after its number an average comes, in ms: as on a ride. */
        val AVERAGE_AFTER = listOf(26L, 10L, 54L, 33L)

        /** The pacer's gap of the default policies. */
        val GAP_MS = PACING.minGapMs

        val PROFILE = ProfileSnapshot(
            UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC),
            ZoneCounts(hr = 5, power = 7),
            ZoneLimits(
                hr = listOf(0..119, 120..149, 150..164, 165..179, 180..199),
                power = List(7) { it * 50 + 100..it * 50 + 149 },
            ),
        )

        /** The same rider with other zones, as many: made up too. */
        val OTHER_ZONES = PROFILE.copy(
            limits = ZoneLimits(
                hr = listOf(0..99, 100..114, 115..129, 130..144, 145..171),
                power = List(7) { it * 90..it * 90 + 89 },
            ),
        )

        val CATALOGUE = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

        /** The raw number of HR zone [n] as the zone stream sends it. */
        fun zoneRaw(n: Int): Double = (n - 1 + RawUnits.ZONE_BASE).toDouble()

        private var cached: FixtureMetrics? = null

        /** The recorded measurements. Without the fixtures the case is skipped. */
        fun recorded(): FixtureMetrics = cached ?: run {
            val stream = FieldSessionTest::class.java.getResourceAsStream(METRICS)
            Assume.assumeTrue("fixtures absent (Q30)", stream != null)
            stream!!.use(FixtureLoader::metrics).also { cached = it }
        }

        const val METRICS = "/fixtures/field/metrics.json.gz"

        fun engine(metrics: FieldMetrics) = FieldEngine(
            tokens = FieldTokensGen,
            cells = CellTableGen,
            iconInk = IconInkGen,
            iconChoices = IconChoicesGen,
            headerIcons = HeaderIconsGen,
            baselineIcons = BaselineIconsGen,
            metrics = metrics,
        )
    }
}

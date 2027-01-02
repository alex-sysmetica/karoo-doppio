package com.alex.karoo.doppio.app.log

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.core.values.ZoneLimits
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import com.alex.karoo.doppio.app.karoo.ToldPages
import com.alex.karoo.doppio.app.ride.FakeDisplay
import com.alex.karoo.doppio.app.ride.FakeLocale
import com.alex.karoo.doppio.app.ride.FakeTheme
import com.alex.karoo.doppio.app.ride.RecordingLog
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state the debug log begins with, and its changes. */
@OptIn(ExperimentalCoroutinesApi::class)
class DebugWatchTest {
    private val store = ConfigStore(MemoryKeyValue(), newestRelease = "1.0.0")
    private val link = FakeKarooLink()
    private val theme = FakeTheme()
    private val locale = FakeLocale()
    private val display = FakeDisplay()
    private val log = RecordingLog().apply { recording = 1 }
    private val watch =
        DebugWatch(store, link, theme, locale, display, "TYPE_EXT::doppio::", log)

    @Test
    fun theStateHasEverySourceOnce() {
        val lines = watch.lines()
        assertEquals(Blends.COUNT, lines.count { it.startsWith("set field=") })
        assertEquals(Specials.COUNT, lines.count { it.startsWith("set special=") })
        listOf(
            "set StyleSettings(", "set AppSettings(", "set AppState(", "ride IDLE", "profile none",
            "nav IDLE", "page unknown", "pages unknown", "display on", "theme LIGHT",
            "locale tag=en-US zone=Z offset=Z",
        ).forEach { start -> assertEquals(start, 1, lines.count { it.startsWith(start) }) }
        assertEquals(Blends.COUNT + Specials.COUNT + 11, lines.size)
    }

    @Test
    fun onlyTheLineThatChangedIsWritten() = runTest {
        val job = backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        assertEquals(emptyList<String>(), log.details)
        store.edit { field(Slot(3)) { FieldConfig(main = ValueIds.SPEED) } }
        runCurrent()
        link.ride.value = RidePhase.RECORDING
        runCurrent()
        locale.timeZone = ZoneId.of("Europe/Warsaw")
        locale.tell()
        runCurrent()
        assertEquals(3, log.details.size)
        val tap = FieldConfig().tap.value
        assertEquals("set field=3 main=SPEED second=- tap=$tap", log.details[0])
        assertEquals("ride RECORDING", log.details[1])
        assertTrue(log.details[2], log.details[2].startsWith("locale tag=en-US zone=Europe/Warsaw"))
        job.cancel()
    }

    /** A Trio's line names its average title and its second icon once they are changed. */
    @Test
    fun aTriosLineSaysWhatItsAveragesShow() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val heart = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val trio = SpecialConfig(SpecialIds.TRIO, listOf(heart, FieldConfig(), FieldConfig()))
        store.edit { special(SpecialSlot(2)) { trio } }
        runCurrent()
        val plain = log.details.last()
        assertFalse(plain, "title=" in plain || "icon=" in plain)
        store.edit {
            special(SpecialSlot(2)) {
                trio.copy(secondIcon = false, averageTitle = AverageTitle.BAR_ABOVE)
            }
        }
        runCurrent()
        val line = log.details.last()
        assertTrue(line, "HEART_RATE+AVERAGE_HR" in line)
        assertTrue(line, line.contains(" title=BAR_ABOVE colour=AUTO icon=off"))
    }

    /** A specialty field is one line, with a pair per card (KE-201). */
    @Test
    fun aSpecialtyFieldIsOneLineWithItsCards() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        store.edit {
            special(SpecialSlot(2)) {
                SpecialConfig(
                    SpecialIds.TRIO,
                    listOf(
                        FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED, TapIds.RING_BELL),
                        FieldConfig(ValueIds.CADENCE),
                        FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE),
                    ),
                )
            }
        }
        runCurrent()
        assertEquals(1, log.details.size)
        assertTrue(
            log.details[0],
            log.details[0].startsWith(
                "set special=2 kind=trio SPEED+AVERAGE_SPEED CADENCE+- HEART_RATE+HR_ZONE " +
                    "names=SHORT tap=ring_bell",
            ),
        )
        // One of a single value has no other cards (KE-206).
        store.edit {
            special(SpecialSlot(2)) {
                val pair = FieldConfig(ValueIds.POWER, ValueIds.AVERAGE_POWER)
                SpecialConfig(SpecialIds.POWER, listOf(pair, FieldConfig(), FieldConfig()))
            }
        }
        runCurrent()
        val tap = FieldConfig().tap.value
        assertEquals(
            "set special=2 kind=power POWER+AVERAGE_POWER names=SHORT tap=$tap", log.details[1],
        )
    }

    @Test
    fun theDisplayGoingOffAndOnIsWritten() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        for (on in listOf(false, true)) {
            display.on.value = on
            runCurrent()
        }
        assertEquals(listOf("display off", "display on"), log.details)
    }

    /** A Karoo that turns dark by itself does so at sunset: the moment says where the ride is. */
    @Test
    fun theThemeIsInTheHeadOnly() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        theme.theme.value = Theme.DARK
        runCurrent()
        assertEquals(emptyList<String>(), log.details)
        assertTrue(watch.lines().contains("theme DARK"))
    }

    /**
     * A bell that is switched off and one without room look the same on the field, not here. The
     * line says how loud it rings too (KE-196).
     */
    @Test
    fun aBlendsLineSaysWhetherItsBellIsOn() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val ring = FieldConfig(main = ValueIds.SPEED, tap = TapIds.RING_BELL)
        for (field in listOf(ring, ring.copy(tapIcon = true), ring.copy(bellVolume = 3))) {
            store.edit { field(Slot(3)) { field } }
            runCurrent()
        }
        val off = "set field=3 main=SPEED second=- tap=ring_bell"
        val lines = listOf("$off volume=6", "$off volume=6 bell=TEXT", "$off volume=3")
        assertEquals(lines, log.details)
    }

    /** KE-240: said only where there is something to trim. */
    @Test
    fun aBlendsLineSaysThatItTrimsItsPeaks() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val speed = FieldConfig(main = ValueIds.SPEED, tap = TapIds.NONE, trimPeaks = true)
        for (field in listOf(speed, speed.copy(second = ValueIds.DOPPIO_AVG_TEMPERATURE))) {
            store.edit { field(Slot(3)) { field } }
            runCurrent()
        }
        val lines = listOf(
            "set field=3 main=SPEED second=- tap=off",
            "set field=3 main=SPEED second=doppio:AVG_TEMPERATURE tap=off trim",
        )
        assertEquals(lines, log.details)
    }

    /** Each card of a Trio trims by itself, and its own pair says so. */
    @Test
    fun aTriosLineSaysWhichCardTrims() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val average = FieldConfig(ValueIds.DOPPIO_AVG_TEMPERATURE, trimPeaks = true)
        val cards = listOf(
            FieldConfig(ValueIds.SPEED, trimPeaks = true), average, FieldConfig(ValueIds.CADENCE),
        )
        store.edit { special(SpecialSlot(2)) { SpecialConfig(SpecialIds.TRIO, cards) } }
        runCurrent()
        val set = "set special=2 kind=trio SPEED+- doppio:AVG_TEMPERATURE+-"
        assertTrue("${log.details}", log.details.single().startsWith("$set,trim CADENCE+- "))
        assertTrue(watch.lines().any { it.startsWith("$set,trim CADENCE+- ") })
        store.edit {
            special(SpecialSlot(2)) { it.withCard(1) { average.copy(trimPeaks = false) } }
        }
        runCurrent()
        assertTrue("${log.details}", log.details.last().startsWith("$set CADENCE+- "))
    }

    /** KE-216: how a tap captures the screen, and the camera that shows it. */
    @Test
    fun aBlendsLineSaysHowItCapturesTheScreen() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val video = FieldConfig(main = ValueIds.SPEED, tap = TapIds.RECORD_VIDEO, videoLength = 30)
        val shot = video.copy(tap = TapIds.SCREENSHOT, captureBeep = false, tapIcon = true)
        for (field in listOf(video, shot)) {
            store.edit { field(Slot(3)) { field } }
            runCurrent()
        }
        val set = "set field=3 main=SPEED second=- tap="
        val lines = listOf(
            "${set}record_video seconds=30 beep=true", "${set}screenshot beep=false camera=TEXT",
        )
        assertEquals(lines, log.details)
    }

    /** Of the kinds of specialty field only one of a single value shows a bell (KE-206). */
    @Test
    fun aSpecialtyFieldsLineSaysWhetherItsBellIsOn() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val pair = FieldConfig(
            ValueIds.HEART_RATE, ValueIds.AVERAGE_HR, TapIds.RING_BELL, tapIcon = true,
        )
        for (kind in listOf(SpecialIds.HEART_RATE, SpecialIds.TRIO)) {
            store.edit {
                special(SpecialSlot(2)) { SpecialConfig(kind, listOf(pair, pair, pair)) }
            }
            runCurrent()
        }
        val (rate, trio) = log.details
        assertEquals(
            "set special=2 kind=heart_rate HEART_RATE+AVERAGE_HR names=SHORT tap=ring_bell " +
                "volume=6 bell=TEXT",
            rate,
        )
        assertTrue(trio, trio.endsWith(" tap=ring_bell volume=6"))
    }

    /** The limits of the zones are the rider's own (KE-206): the log has how many there are. */
    @Test
    fun theLimitsOfTheZonesStayOut() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val limits = ZoneLimits(hr = listOf(0..77, 78..88, 89..99), power = listOf(0..555))
        val profile = ProfileSnapshot(metric, ZoneCounts(hr = 3, power = 1), limits)
        link.profile.value = profile
        runCurrent()
        val line = "profile distance=METRIC elevation=METRIC temperature=METRIC " +
            "hrZones=3 powerZones=1"
        assertEquals(listOf(line), log.details)
        assertTrue(line in watch.lines())
        // Other limits, as many zones: nothing to say.
        link.profile.value = profile.copy(limits = limits.copy(power = listOf(0..444)))
        runCurrent()
        assertEquals(1, log.details.size)
        assertTrue("$profile", listOf("77", "88", "99", "555").none { it in "$profile" })
    }

    /** How a zone looks is a setting of the style (KE-206), and so of one field's own style. */
    @Test
    fun theLookOfAZoneIsInTheLinesOfTheStyles() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        store.edit { style { it.copy(zoneLook = ZoneLook.TENTHS) } }
        runCurrent()
        assertTrue(log.details[0], "zoneLook=TENTHS, zoneNumber=true" in log.details[0])
        val own = StylePatch(zoneLook = ZoneLook.BAR, zoneNumber = false)
        store.edit { field(Slot(3)) { FieldConfig(ValueIds.SPEED, ValueIds.HR_ZONE, style = own) } }
        runCurrent()
        val tap = FieldConfig().tap.value
        assertEquals(
            "set field=3 main=SPEED second=HR_ZONE tap=$tap own=[zoneLook=BAR,zoneNumber=false]",
            log.details[1],
        )
    }

    /** Only what is the Blend's own of its style (KE-199) stands on its line. */
    @Test
    fun aBlendsLineHasTheStyleThatIsItsOwn() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        val own = StylePatch(layout = Layout.HEADER, colour = ColourId("cherry"))
        for (style in listOf(own, StylePatch(), StylePatch(headerLapAvgBar = false))) {
            store.edit { field(Slot(3)) { FieldConfig(main = ValueIds.SPEED, style = style) } }
            runCurrent()
        }
        val set = "set field=3 main=SPEED second=- tap=${FieldConfig().tap.value}"
        assertEquals(3, log.details.size)
        assertTrue(log.details[0], log.details[0].startsWith("$set own=[layout=HEADER,colour="))
        assertTrue(log.details[0], "cherry" in log.details[0])
        assertEquals(set, log.details[1])
        assertEquals("$set own=[headerLapAvgBar=false]", log.details[2])
    }

    /** The same for a specialty field (KE-209), at the end of its line. */
    @Test
    fun aTriosLineHasTheStyleThatIsItsOwn() = runTest {
        backgroundScope.launch { watch.run(watch.snapshot()) }
        runCurrent()
        for (style in listOf(StylePatch(colour = ColourId("cherry")), null)) {
            store.edit { special(SpecialSlot(2)) { SpecialConfig(SpecialIds.TRIO, style = style) } }
            runCurrent()
        }
        val (own, shared) = log.details
        assertTrue(own, own.startsWith("$shared own=[colour=") && "cherry" in own)
        assertTrue(shared, shared.startsWith("set special=2 kind=trio "))
    }

    /** The head of the file may be read before the change or after it: the line comes anyway. */
    @Test
    fun aChangeSinceTheSnapshotIsWritten() = runTest {
        val before = watch.snapshot()
        link.ride.value = RidePhase.RECORDING
        backgroundScope.launch { watch.run(before) }
        runCurrent()
        assertEquals(listOf("ride RECORDING"), log.details)
    }

    /** What says where a ride was, and what else is installed, stays out. */
    @Test
    fun theRouteAndTheOtherFieldsOfAPageStayOut() {
        link.nav.value = NavSnapshot(
            NavKind.ROUTE,
            routeDistanceM = 81_234.5,
            reversed = false,
            poiDistancesM = listOf(15_432.1, 22_222.2),
            routeElevation = listOf(0.0 to 777.25, 500.0 to 812.5),
            wayBack = WayBack(3_210.9, listOf(18_765.4)),
            target = 987_654_321,
        )
        link.page.value = PageSnapshot(
            all = listOf(60 to 30, 30 to 15),
            ofType = mapOf(
                "TYPE_EXT::doppio::doppio-3" to listOf(60 to 30),
                "TYPE_EXT::someoneelse::secret" to listOf(30 to 15),
            ),
        )
        val lines = watch.lines()
        val nav = "nav ROUTE distance=known reversed=false pois=2 profile=known rejoin=known " +
            "onTheWay=false"
        assertTrue(lines.contains(nav))
        assertTrue(lines.contains("page grids=60x30,30x15 own doppio-3=60x30"))
        link.page.value = PageSnapshot(listOf(60 to 36, 30 to 24), emptyMap(), map = true)
        assertTrue(watch.lines().contains("page map grids=60x36,30x24 own none"))
        link.pages.value = ToldPages(
            listOf(
                PageSnapshot(
                    all = listOf(60 to 60),
                    ofType = mapOf("TYPE_EXT::someoneelse::secret" to listOf(60 to 60)),
                ),
                PageSnapshot(
                    all = listOf(30 to 12, 30 to 12, 60 to 48),
                    ofType = mapOf("TYPE_EXT::doppio::doppio-3" to listOf(30 to 12, 30 to 12)),
                ),
            ),
        )
        assertTrue(watch.lines().contains("pages 2 own 1=[] 2=[doppio-3=30x12,30x12]"))
        listOf(
            "81234", "15432", "22222", "18765", "777", "812", "someoneelse", "secret",
        ).forEach { mark -> assertTrue(mark, (lines + watch.lines()).none { mark in it }) }
    }
}

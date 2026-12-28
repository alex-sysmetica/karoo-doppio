package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.StopId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The guard of the screen on display (KE-115): a drag, ▲ and ▼ read it only while nothing it
 * was built from has changed; what it was built from follows a screen built again, never one
 * shown as it was.
 */
class ShownGuardTest {
    private val screen = Any()
    private val reading = listOf(
        ShellEvent.PageDrag(dy = 12),
        ShellEvent.StripDrag(start = 0, dx = 40),
        ShellEvent.Press(Key.UP),
        ShellEvent.Press(Key.DOWN),
    )

    /** A guard whose frame on screen was built from [read]. */
    private fun builtFrom(read: String) = ShownGuard<String>().apply {
        lastRead = read
        showing(screen, shown = null)
    }

    @Test
    fun aDragOrAnArrowReadsTheScreenWhileNothingChanged() {
        val guard = builtFrom("a")
        reading.forEach { assertSame("$it", screen, guard.shownFor(it, screen) { "a" }) }
    }

    @Test
    fun aChangeSinceTheBuildMakesThemBuild() {
        val guard = builtFrom("a")
        reading.forEach { assertNull("$it", guard.shownFor(it, screen) { "b" }) }
    }

    /** ●, ◀, taps and Refresh build; the stores are not even read for them. */
    @Test
    fun anyOtherEventBuildsWithoutReadingTheStores() {
        val guard = builtFrom("a")
        val others = listOf(
            ShellEvent.Press(Key.SELECT),
            ShellEvent.Press(Key.BACK),
            ShellEvent.Tap(StopId("s")),
            ShellEvent.TapPill,
            ShellEvent.TapBack,
            ShellEvent.TapTarget(ElementId("t")),
            ShellEvent.Refresh,
        )
        others.forEach { event ->
            assertNull("$event", guard.shownFor(event, screen) { fail("read for $event"); "a" })
        }
    }

    @Test
    fun beforeTheFirstFrameEverythingBuilds() {
        val guard = ShownGuard<String>()
        assertNull(guard.shownFor(ShellEvent.Press(Key.UP), screen) { "a" })
        assertNull(builtFrom("a").shownFor<Any>(ShellEvent.Press(Key.UP), null) { "a" })
    }

    /**
     * A context read something newer while the screen was shown as it was (another thread
     * edited a store): the screen still counts as built from the old read, so the next arrow
     * builds and the change shows.
     */
    @Test
    fun aScreenShownAsItWasKeepsWhatItWasBuiltFrom() {
        val guard = builtFrom("a")
        guard.lastRead = "b"
        guard.showing(screen, shown = screen)
        assertEquals("a", guard.built)
        assertNull(guard.shownFor(ShellEvent.Press(Key.DOWN), screen) { "b" })
    }

    /** A change that no event made is stale once, until the screen is built from it (KE-163). */
    @Test
    fun aChangeSinceTheBuildIsStaleUntilTheScreenIsBuiltAgain() {
        val guard = builtFrom("a")
        assertFalse(guard.stale { "a" })
        assertTrue(guard.stale { "b" })
        guard.lastRead = "b"
        guard.showing(Any(), shown = null)
        assertFalse(guard.stale { "b" })
    }

    @Test
    fun beforeTheFirstFrameNothingIsStale() {
        val guard = ShownGuard<String>()
        assertFalse(guard.stale { fail("read before the first frame"); "a" })
    }

    /**
     * The clock setting changed while the app was away: no store, no language and no zone did,
     * and the page is stale all the same, as its examples show a clock (KE-163).
     */
    @Test
    fun aChangeOfTheClockSettingAloneIsStale() {
        val read = ShellController.Read(
            UiState(emptyList(), StyleSettings(), AppSettings(), AppState()),
            tag = "en-US",
            zone = "Europe/Berlin",
            night = NightNow(),
        )
        fun built(clock24h: Boolean) = ShellController.Built(
            read,
            Env(
                "1.0.0", systemLang = null, notices = "", animate = true, clock24h = clock24h,
                night = NightNow(),
            ),
        )
        val guard = ShownGuard<ShellController.Built>().apply {
            lastRead = built(clock24h = true)
            showing(screen, shown = null)
        }
        assertFalse(guard.stale { built(clock24h = true) })
        assertTrue(guard.stale { built(clock24h = false) })
    }

    @Test
    fun aScreenBuiltAgainIsBuiltFromTheLastRead() {
        val guard = builtFrom("a")
        guard.lastRead = "b"
        val rebuilt = Any()
        guard.showing(rebuilt, shown = screen)
        assertEquals("b", guard.built)
        assertSame(rebuilt, guard.shownFor(ShellEvent.Press(Key.UP), rebuilt) { "b" })
    }

    /** The moment the sun or the Karoo's theme turns a page says where the Karoo is (KE-176). */
    @Test
    fun aFrameThatIsStaleLeavesNoLineInTheLog() {
        assertFalse(isLogged(ShellEvent.Refresh, stale = true))
        assertTrue(isLogged(ShellEvent.Refresh, stale = false))
    }

    @Test
    fun theRidersEventsAreLoggedButForTheDrags() {
        assertTrue(isLogged(ShellEvent.Press(Key.DOWN), stale = false))
        assertFalse(isLogged(ShellEvent.PageDrag(dy = 12), stale = false))
        assertFalse(isLogged(ShellEvent.StripDrag(start = 0, dx = 40), stale = false))
    }
}

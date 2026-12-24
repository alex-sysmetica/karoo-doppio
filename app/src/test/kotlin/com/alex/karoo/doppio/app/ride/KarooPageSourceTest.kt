package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.karoo.FakeKarooLink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** When a view counts as on screen: its page is the active one, and the display is on. */
@OptIn(ExperimentalCoroutinesApi::class)
class KarooPageSourceTest {
    private val link = FakeKarooLink()
    private val display = FakeDisplay()
    private val source = KarooPageSource(link, RidePolicies(), display)
    private val told = mutableListOf<Boolean>()

    @Test
    fun aDarkDisplayHidesTheViewsOfThePageUntilItIsOnAgain() = runTest {
        link.page.value = pageWith(OWN)
        listen()
        display.on.value = false
        runCurrent()
        display.on.value = true
        runCurrent()
        assertEquals(listOf(true, false, true), told)
    }

    /** Before the first page event every view draws, but not into the dark. */
    @Test
    fun aDarkDisplayHidesAViewWhileThePageIsNotKnown() = runTest {
        display.on.value = false
        listen()
        display.on.value = true
        runCurrent()
        assertEquals(listOf(false, true), told)
    }

    @Test
    fun theDisplayDoesNotShowAViewOfAnotherPage() = runTest {
        link.page.value = pageWith("TYPE_EXT::doppio::doppio-2")
        listen()
        display.on.value = false
        runCurrent()
        display.on.value = true
        runCurrent()
        assertEquals(listOf(false), told)
    }

    private fun TestScope.listen() {
        backgroundScope.launch { source.visible(OWN, VIEW).collect { told += it } }
        runCurrent()
    }

    private fun pageWith(type: String) =
        PageSnapshot(all = listOf(GRID, GRID), ofType = mapOf(type to listOf(GRID)))

    private companion object {
        const val OWN = "TYPE_EXT::doppio::doppio-1"
        val GRID = 60 to 15
        val VIEW = ViewInfo(
            w = 478,
            h = 148,
            textSizeSp = 69,
            gridW = 60,
            gridH = 15,
            boundaries = true,
            align = Align.RIGHT,
            preview = false,
        )
    }
}

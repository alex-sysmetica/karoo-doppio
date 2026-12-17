package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import org.junit.Test

/**
 * `accessibility`: the page against every fixture line of it, what ● does on each of its four
 * switches included. Its rows at other widths, and what each switch writes: [SettingsScreenTest].
 */
class AccessibilityScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.ACCESSIBILITY)
        println("accessibility: $lines fixture lines equal")
    }
}

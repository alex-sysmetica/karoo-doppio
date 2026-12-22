package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import org.junit.Test

/**
 * `developer`: the page against every fixture line of it, with no debug hooks, as a release build
 * has it. The row Debug, the switches and what each row opens: [SettingsScreenTest].
 */
class DeveloperScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.DEVELOPER)
        println("developer: $lines fixture lines equal")
    }
}

package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import org.junit.Test

/**
 * `debug`: the page against every fixture line of it, with a debug build's hooks as the
 * recording had them (`RecordCtx.Debug`: Always start at Welcome off). The page without the
 * hooks, as a release build would build it, and what Timing lab starts: [SettingsScreenTest].
 */
class DebugScreenTest {
    @Test
    fun thePageEqualsItsFixtureLines() {
        val lines = ScreenParity.check(ScreenId.DEBUG)
        println("debug: $lines fixture lines equal")
    }
}

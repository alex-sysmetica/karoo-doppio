package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.DevBuild
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Doppio DEV says which build it is where the Doppio of a rider names its version: on Home and in
 * the footer of Settings (KE-213).
 */
class DevBuildTest {
    private val dev = DevBuild(home = "DEV KE-213", settings = "DEV KE-213-doppio-dev 1a2b3c4")

    @Test
    fun homeNamesTheBuildInPlaceOfTheVersion() {
        val version = "Version ${SettingsAndTextPages.VERSION_NAME}"
        assertEquals(listOf(version), HomeScreen.build(ctx(ScreenId.HOME, dev = null)).text("ver"))
        assertEquals(listOf(dev.home), HomeScreen.build(ctx(ScreenId.HOME, dev)).text("ver"))
    }

    @Test
    fun theFooterOfSettingsNamesTheBuildInPlaceOfTheVersion() {
        val rider = SettingsScreen.build(ctx(ScreenId.SETTINGS, dev = null)).text("foot")
        assertTrue(rider.first(), rider.first().startsWith("Doppio 1."))
        val foot = SettingsScreen.build(ctx(ScreenId.SETTINGS, dev)).text("foot").joinToString(" ")
        assertTrue(foot, foot.startsWith("Doppio ${dev.settings}"))
        assertFalse(foot, SettingsAndTextPages.VERSION_NAME in foot)
    }

    private fun ctx(screen: ScreenId, dev: DevBuild?): BuildCtx =
        SettingsAndTextPages.ctx(screen, dev = dev)

    private fun ScreenFrame<BuildCtx>.text(id: String): List<String> =
        elements.filterIsInstance<Text>().single { it.id.id == id }.lines
}

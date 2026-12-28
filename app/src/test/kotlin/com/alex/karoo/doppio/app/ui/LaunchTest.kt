package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * What Doppio opens with: `welcome` until the introduction is done, then Home; and between the
 * two, once each, for a rider who is set up already: Light or dark app? (KE-176), then How should
 * Doppio talk? in a language with both voices (KE-189).
 */
class LaunchTest {
    private val both = StringTables.voices(Lang("en"))
    private val setUp = AppState(introDone = true)

    private fun opens(state: AppState, voices: Voices?): List<ScreenId> =
        ShellController.launch(state, voices).stack.map { (it.route as Route).screen }

    @Test
    fun aFreshInstallStartsOnWelcomeWhoseSetupAsksBoth() {
        assertEquals(listOf(ScreenId.WELCOME), opens(AppState(), both))
        assertEquals(listOf(ScreenId.WELCOME), opens(AppState(), null))
    }

    @Test
    fun theFirstStartAfterTheUpdateAsksForTheNightAlone() {
        for (voices in listOf(both, null)) {
            assertEquals(listOf(ScreenId.NIGHT_NEW), opens(setUp, voices))
            assertEquals(listOf(ScreenId.NIGHT_NEW), opens(setUp.copy(voiceAsked = true), voices))
        }
    }

    /** Doppio was closed between the two pages: the next start asks the second one. */
    @Test
    fun theVoiceIsAskedAfterTheNight() {
        assertNotNull(both)
        assertEquals(listOf(ScreenId.VOICE_NEW), opens(setUp.copy(nightAsked = true), both))
    }

    @Test
    fun onceAskedDoppioOpensOnHome() {
        val asked = setUp.copy(nightAsked = true, voiceAsked = true)
        assertEquals(listOf(ScreenId.HOME), opens(asked, both))
    }

    /** They are asked how Doppio talks later, once their language has both. */
    @Test
    fun aLanguageWithOneVoiceAsksForNoVoice() {
        assertEquals(listOf(ScreenId.HOME), opens(setUp.copy(nightAsked = true), null))
    }
}

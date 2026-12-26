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
 * two, once, How should Doppio talk? for a rider who is set up already, in a language with both
 * voices (KE-189).
 */
class LaunchTest {
    private val both = StringTables.voices(Lang("en"))

    private fun opens(state: AppState, voices: Voices?): List<ScreenId> =
        ShellController.launch(state, voices).stack.map { (it.route as Route).screen }

    @Test
    fun aFreshInstallStartsOnWelcomeWhoseSetupAsksForTheVoice() {
        assertEquals(listOf(ScreenId.WELCOME), opens(AppState(), both))
        assertEquals(listOf(ScreenId.WELCOME), opens(AppState(), null))
    }

    @Test
    fun theFirstStartAfterTheUpdateAsksForTheVoiceAlone() {
        assertNotNull(both)
        assertEquals(listOf(ScreenId.VOICE_NEW), opens(AppState(introDone = true), both))
    }

    @Test
    fun onceAskedDoppioOpensOnHome() {
        val asked = AppState(introDone = true, voiceAsked = true)
        assertEquals(listOf(ScreenId.HOME), opens(asked, both))
    }

    /** They are asked later, once their language has both. */
    @Test
    fun aLanguageWithOneVoiceAsksNothing() {
        assertEquals(listOf(ScreenId.HOME), opens(AppState(introDone = true), null))
    }
}

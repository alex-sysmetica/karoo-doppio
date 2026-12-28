package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * What Doppio opens with: `welcome` until the introduction is done, then Home; and between the
 * two, once, for a rider who is set up already, the pages after the update (KE-214), or How should
 * Doppio talk? alone in a language that got both voices later (KE-189).
 */
class LaunchTest {
    private val both = StringTables.voices(Lang("en"))
    private val setUp = AppState(introDone = true)
    private val seen = setUp.copy(updateSeen = UpdatePages.VERSION)

    private fun opens(state: AppState, voices: Voices?): List<ScreenId> =
        ShellController.launch(state, voices).stack.map { (it.route as Route).screen }

    @Test
    fun aFreshInstallStartsOnWelcome() {
        assertEquals(listOf(ScreenId.WELCOME), opens(AppState(), both))
        assertEquals(listOf(ScreenId.WELCOME), opens(AppState(), null))
    }

    /** Those pages ask for the voice too, so it is not asked before them, nor after. */
    @Test
    fun theFirstStartAfterTheUpdateOpensItsPages() {
        val before = listOf(
            setUp, setUp.copy(voiceAsked = true), setUp.copy(nightAsked = true),
            setUp.copy(updateSeen = "1.0.9"),
        )
        for (voices in listOf(both, null)) {
            before.forEach { assertEquals(listOf(ScreenId.UPDATE_NEW), opens(it, voices)) }
        }
    }

    @Test
    fun onceThroughDoppioOpensOnHome() {
        assertEquals(listOf(ScreenId.HOME), opens(seen.copy(voiceAsked = true), both))
    }

    /** They are asked how Doppio talks later, once their language has both. */
    @Test
    fun theVoiceIsAskedAloneOnceTheLanguageHasBoth() {
        assertNotNull(both)
        assertEquals(listOf(ScreenId.HOME), opens(seen, null))
        assertEquals(listOf(ScreenId.VOICE_NEW), opens(seen, both))
    }
}

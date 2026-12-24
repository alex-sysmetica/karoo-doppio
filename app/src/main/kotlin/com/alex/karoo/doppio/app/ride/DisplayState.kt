package com.alex.karoo.doppio.app.ride

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Whether the display is on, as [isOn] says at each [read]: before the first one it counts as on.
 *
 * Fields draw nothing while it is off, so a word that it is on again must not get lost: while it
 * is off and somebody listens, it is read again every [AGAIN_MS], in [scope]. The other way round
 * a lost word only costs frames nobody sees, so nothing is read while it is on.
 */
class DisplayState(
    private val scope: CoroutineScope,
    private val isOn: () -> Boolean,
) : DisplaySource {
    private val state = MutableStateFlow(true)

    /** Reads again while the display is off. `null`: it is on. */
    private var watch: Job? = null

    override val on: StateFlow<Boolean> = state.asStateFlow()

    /** Any thread. One at a time, so an old answer never replaces a newer one. */
    @Synchronized
    fun read() {
        val now = isOn()
        state.value = now
        if (now) {
            watch?.cancel()
            watch = null
        } else if (watch == null) {
            watch = scope.launch { readAgain() }
        }
    }

    /** Until [read] finds the display on and cancels it. */
    private suspend fun readAgain() {
        while (true) {
            state.subscriptionCount.first { it > 0 }
            read()
            delay(AGAIN_MS)
        }
    }

    private companion object {
        const val AGAIN_MS = 1_000L
    }
}

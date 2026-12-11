package com.alex.karoo.doppio.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The asks to post the Control Center cards again (KE-113). The Karoo removes a card when the
 * rider taps its Open, so the app, opened by a card, asks for them all again: the cards stay
 * there, as the owner asked. [asks] counts the asks; the extension's `ride.DrawerCards` posts at
 * each change. The activity and the extension share one process, so this needs no IPC.
 */
class CardsAgain {
    private val count = MutableStateFlow(0)

    /** The number of asks so far: a change is one more post. */
    val asks: StateFlow<Int> = count.asStateFlow()

    fun ask() = count.update { it + 1 }
}

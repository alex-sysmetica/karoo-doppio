package com.alex.karoo.doppio.kit

/**
 * The names the update check leaves on a Karoo: where it keeps what it knows, and how its card is
 * told from others. They are frozen with the app's other ids: under a new name the rider's Karoo
 * would show a card again that was read long ago, or a tap on a card would open nothing.
 */
internal object UpdateNames {
    /** The preferences file, and its keys. */
    const val FILE = "update_check"
    const val KEY_ADDRESS = "manifest_url"
    const val KEY_NEXT_AT = "next_check"
    const val KEY_SHOWN_CODE = "notified_code"

    /** After the application id: the card's own id. */
    const val CARD_ID = ".update"

    /** After the application id: the action of a tap on the card. */
    const val TAP_ACTION = ".UPDATE"
}

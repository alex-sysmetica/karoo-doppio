package com.alex.karoo.doppio.ui.android

import android.view.KeyEvent
import com.alex.karoo.doppio.ui.Key

/**
 * The only place that turns a hardware key into a [Key]. The Karoo has four: ▲ top-left, ▼
 * top-right, ● bottom-right, ◀ bottom-left.
 *
 * The app's activity calls it for every key event, consumes the key-down and the key-up of a
 * mapped key, and acts once per key-down.
 */
object KeyMap {
    /**
     * The scan code of the bottom-left button: `KEY_CANCEL` of the Linux `input-event-codes.h`.
     * Which key code the Karoo gives that button is not confirmed, so the scan code is read too.
     * It wins over the key code: it names the button itself.
     */
    const val KEY_CANCEL = 223

    /** The key of an Android key event's [keyCode] and [scanCode]. `null`: not one of the four. */
    fun key(keyCode: Int, scanCode: Int): Key? {
        if (scanCode == KEY_CANCEL) return Key.BACK
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> Key.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Key.DOWN
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> Key.SELECT
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> Key.BACK
            else -> null
        }
    }
}

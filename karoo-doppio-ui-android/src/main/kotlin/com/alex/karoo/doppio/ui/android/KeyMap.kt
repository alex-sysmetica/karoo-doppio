package com.alex.karoo.doppio.ui.android

import android.view.KeyEvent
import com.alex.karoo.doppio.ui.Key

/**
 * The only place that turns a hardware key into a [Key]. The Karoo has four: ▲ top-left, ▼
 * top-right, ● bottom-right, ◀ bottom-left.
 *
 * What a Karoo 3 (KOS 1.671) gives an activity, read on the device:
 *
 * | Button | Key code | Scan code |
 * |---|---|---|
 * | ▲ top-left | 260 `KEYCODE_NAVIGATE_PREVIOUS` | 223 |
 * | ▼ top-right | 261 `KEYCODE_NAVIGATE_NEXT` | 103 |
 * | ◀ bottom-left | 4 `KEYCODE_BACK` | 353 |
 * | ● bottom-right | 262 `KEYCODE_NAVIGATE_IN` | 108 |
 *
 * All four come with source `0x101` (keyboard) and flags `0x8`. They are not D-pad keys, and
 * their scan codes do not mean what the Linux `input-event-codes.h` names them (223 is
 * `KEY_CANCEL` there, but ▲ here), so only the key code is read. The D-pad and Enter codes stay
 * for the emulator and a keyboard; Escape goes back as on a keyboard.
 *
 * The app's activity calls it for every key event, consumes the key-down and the key-up of a
 * mapped key, and acts once per key-down.
 */
object KeyMap {
    /**
     * The key of an Android key event's [keyCode]. `null`: not one of the four. [scanCode] is
     * not read: on the Karoo it does not name the button (see [KeyMap]).
     */
    @Suppress("UNUSED_PARAMETER")
    fun key(keyCode: Int, scanCode: Int): Key? = when (keyCode) {
        KeyEvent.KEYCODE_NAVIGATE_PREVIOUS, KeyEvent.KEYCODE_DPAD_UP -> Key.UP
        KeyEvent.KEYCODE_NAVIGATE_NEXT, KeyEvent.KEYCODE_DPAD_DOWN -> Key.DOWN
        KeyEvent.KEYCODE_NAVIGATE_IN,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        -> Key.SELECT
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> Key.BACK
        else -> null
    }
}

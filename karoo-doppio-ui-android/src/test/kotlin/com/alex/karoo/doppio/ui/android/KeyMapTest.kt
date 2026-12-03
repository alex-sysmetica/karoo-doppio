package com.alex.karoo.doppio.ui.android

import android.view.KeyEvent
import com.alex.karoo.doppio.ui.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Rule 1: which hardware key is which [Key]. Key codes only, never a `KeyEvent` object. */
class KeyMapTest {

    @Test
    fun rule1TheFourKeysByTheirKeyCodes() {
        val table = mapOf(
            KeyEvent.KEYCODE_DPAD_UP to Key.UP,
            KeyEvent.KEYCODE_DPAD_DOWN to Key.DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER to Key.SELECT,
            KeyEvent.KEYCODE_ENTER to Key.SELECT,
            KeyEvent.KEYCODE_BACK to Key.BACK,
            KeyEvent.KEYCODE_ESCAPE to Key.BACK,
        )
        assertEquals(table, table.mapValues { (code, _) -> KeyMap.key(code, NO_SCAN_CODE) })
    }

    @Test
    fun rule1TheScanCodeOfTheBottomLeftButtonGoesBack() {
        assertEquals("KEY_CANCEL of input-event-codes.h", 223, KeyMap.KEY_CANCEL)
        assertEquals(Key.BACK, KeyMap.key(KeyEvent.KEYCODE_UNKNOWN, KeyMap.KEY_CANCEL))
        // The scan code names the button, whatever key code the device gives it.
        assertEquals(Key.BACK, KeyMap.key(KeyEvent.KEYCODE_ENTER, KeyMap.KEY_CANCEL))
    }

    @Test
    fun rule1AnyOtherKeyIsNotMapped() {
        val others = listOf(
            KeyEvent.KEYCODE_UNKNOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_TAB,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_POWER,
        )
        others.forEach { assertNull("key code $it", KeyMap.key(it, NO_SCAN_CODE)) }
        // The neighbours of KEY_CANCEL, and the scan codes of the other three buttons' keys.
        listOf(222, 224, KEY_UP, KEY_DOWN, KEY_SELECT).forEach {
            assertNull("scan code $it", KeyMap.key(KeyEvent.KEYCODE_UNKNOWN, it))
        }
    }

    private companion object {
        /** What an injected key event carries. */
        const val NO_SCAN_CODE = 0

        const val KEY_UP = 103
        const val KEY_DOWN = 108
        const val KEY_SELECT = 353
    }
}

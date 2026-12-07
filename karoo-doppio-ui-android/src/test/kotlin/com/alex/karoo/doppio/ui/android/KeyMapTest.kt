package com.alex.karoo.doppio.ui.android

import android.view.KeyEvent
import com.alex.karoo.doppio.ui.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Rule 1: which hardware key is which [Key]. Key codes only, never a `KeyEvent` object. */
class KeyMapTest {

    @Test
    fun rule1TheKarooTopLeftButtonIsUp() {
        assertEquals(Key.UP, KeyMap.key(KeyEvent.KEYCODE_NAVIGATE_PREVIOUS, SCAN_TOP_LEFT))
    }

    @Test
    fun rule1TheKarooTopRightButtonIsDown() {
        assertEquals(Key.DOWN, KeyMap.key(KeyEvent.KEYCODE_NAVIGATE_NEXT, SCAN_TOP_RIGHT))
    }

    @Test
    fun rule1TheKarooBottomLeftButtonIsBack() {
        assertEquals(Key.BACK, KeyMap.key(KeyEvent.KEYCODE_BACK, SCAN_BOTTOM_LEFT))
    }

    @Test
    fun rule1TheKarooBottomRightButtonIsSelect() {
        assertEquals(Key.SELECT, KeyMap.key(KeyEvent.KEYCODE_NAVIGATE_IN, SCAN_BOTTOM_RIGHT))
    }

    @Test
    fun rule1ScanCode223WithTheTopLeftKeyCodeIsUpNotBack() {
        // 223 is KEY_CANCEL in input-event-codes.h, but on the Karoo it is the ▲ button.
        assertEquals(Key.UP, KeyMap.key(KeyEvent.KEYCODE_NAVIGATE_PREVIOUS, 223))
    }

    @Test
    fun rule1TheKarooKeyCodesWithoutAScanCode() {
        // What `adb shell input keyevent` sends.
        val table = mapOf(
            KeyEvent.KEYCODE_NAVIGATE_PREVIOUS to Key.UP,
            KeyEvent.KEYCODE_NAVIGATE_NEXT to Key.DOWN,
            KeyEvent.KEYCODE_NAVIGATE_IN to Key.SELECT,
            KeyEvent.KEYCODE_BACK to Key.BACK,
        )
        assertEquals(table, table.mapValues { (code, _) -> KeyMap.key(code, NO_SCAN_CODE) })
    }

    @Test
    fun rule1TheEmulatorAndKeyboardKeyCodes() {
        val table = mapOf(
            KeyEvent.KEYCODE_DPAD_UP to Key.UP,
            KeyEvent.KEYCODE_DPAD_DOWN to Key.DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER to Key.SELECT,
            KeyEvent.KEYCODE_ENTER to Key.SELECT,
            KeyEvent.KEYCODE_ESCAPE to Key.BACK,
        )
        assertEquals(table, table.mapValues { (code, _) -> KeyMap.key(code, NO_SCAN_CODE) })
    }

    @Test
    fun rule1TheScanCodeNeverNamesTheButton() {
        // A Karoo scan code with another key code, or with none, is that key code's key.
        val scans = listOf(SCAN_TOP_LEFT, SCAN_TOP_RIGHT, SCAN_BOTTOM_LEFT, SCAN_BOTTOM_RIGHT)
        scans.forEach {
            assertNull("scan code $it", KeyMap.key(KeyEvent.KEYCODE_UNKNOWN, it))
            assertEquals("scan code $it", Key.SELECT, KeyMap.key(KeyEvent.KEYCODE_ENTER, it))
        }
    }

    @Test
    fun rule1AnyOtherKeyIsNotMapped() {
        val others = listOf(
            KeyEvent.KEYCODE_UNKNOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_NAVIGATE_OUT,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_TAB,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_POWER,
        )
        others.forEach { assertNull("key code $it", KeyMap.key(it, NO_SCAN_CODE)) }
    }

    private companion object {
        /** What an injected key event carries. */
        const val NO_SCAN_CODE = 0

        /** The scan codes a Karoo 3 gives its four buttons. */
        const val SCAN_TOP_LEFT = 223
        const val SCAN_TOP_RIGHT = 103
        const val SCAN_BOTTOM_LEFT = 353
        const val SCAN_BOTTOM_RIGHT = 108
    }
}

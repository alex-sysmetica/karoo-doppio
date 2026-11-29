package com.alex.karoo.doppio.ui.android

import android.graphics.Typeface
import com.alex.karoo.doppio.ui.TextFamily

/**
 * The typeface seam of the UI kit; the app implements it. [typeface] serves every `TextStyle`
 * and the view-only sizes: the inner texts that the line breaker does not split.
 */
interface UiFonts {
    fun typeface(family: TextFamily, weight: Int): Typeface
}

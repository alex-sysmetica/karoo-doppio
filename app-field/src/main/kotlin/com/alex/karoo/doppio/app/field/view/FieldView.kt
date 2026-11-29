// STUB: owned by F2
package com.alex.karoo.doppio.app.field.view

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths

/**
 * The in-app view of a field. It draws the card when asked, then the plan scaled as a whole,
 * with a painter of its own. A smaller preview is the same plan, scaled: never laid out again.
 *
 * The stub draws nothing: an empty view. Code makes it; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
@Suppress("UNUSED_PARAMETER")
class FieldView(context: Context, fonts: FontBook, icons: IconPaths) : View(context) {
    /** Shows [frame] behind [card], scaled by [scale] and turned by [rotationDeg]. */
    fun show(frame: PreviewFrame, card: CardLook, scale: Float, rotationDeg: Float = 0f) = Unit

    /** Shows the app's empty cup: no plan, centred [words], scaled by [scale]. */
    fun showEmptyCup(words: String, card: CardLook, scale: Float) = Unit
}

// STUB: owned by U2
package com.alex.karoo.doppio.ui.android.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.ui.Option

/**
 * The view of [Option]. It builds its inner element's view through [factory]. The stub draws
 * nothing: an empty frame. The factory makes it; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class OptionView(context: Context, private val factory: ElementViewFactory) :
    ElementView<Option>(context) {
    override fun bind(e: Option, deps: UiDeps) = Unit
}

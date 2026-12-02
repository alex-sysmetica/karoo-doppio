// STUB: owned by U3
package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps

/**
 * The view of [IconGrid]: bare value icons with their short names, as a panel's inner element.
 *
 * The stub draws nothing: an empty frame at the element's rect. The registry makes it with the
 * field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class IconGridView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<IconGrid>(context) {
    override fun bind(e: IconGrid, deps: UiDeps) = Unit
}

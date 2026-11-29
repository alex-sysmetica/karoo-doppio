// STUB: owned by U3
package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps

/**
 * The view of [IconLeads]: the value icons in front of a value option.
 *
 * The stub draws nothing: an empty frame at the element's rect. The registry makes it with the
 * field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class IconLeadsView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<IconLeads>(context) {
    override fun bind(e: IconLeads, deps: UiDeps) = Unit
}

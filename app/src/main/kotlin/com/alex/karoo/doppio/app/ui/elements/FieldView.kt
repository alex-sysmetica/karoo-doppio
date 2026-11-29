// STUB: owned by U3
package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps

/**
 * The view of [Field]: one field, or the app's empty cup, drawn by the field module's own view.
 *
 * The stub draws nothing: an empty frame at the element's rect. The registry makes it with the
 * field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<Field>(context) {
    override fun bind(e: Field, deps: UiDeps) = Unit
}

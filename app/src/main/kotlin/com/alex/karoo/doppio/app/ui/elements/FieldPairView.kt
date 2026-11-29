// STUB: owned by U3
package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps

/**
 * The view of [FieldPair]: two fields side by side, or the frames of their zone loop.
 *
 * The stub draws nothing: an empty frame at the element's rect. The registry makes it with the
 * field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldPairView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<FieldPair>(context) {
    override fun bind(e: FieldPair, deps: UiDeps) = Unit
}

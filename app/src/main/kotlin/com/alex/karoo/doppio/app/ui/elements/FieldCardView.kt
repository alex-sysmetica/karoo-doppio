// STUB: owned by U3
package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps

/**
 * The view of [FieldCard]: a field preview at the left and two texts on a card.
 *
 * The stub draws nothing: an empty frame at the element's rect. The registry makes it with the
 * field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldCardView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<FieldCard>(context) {
    override fun bind(e: FieldCard, deps: UiDeps) = Unit
}

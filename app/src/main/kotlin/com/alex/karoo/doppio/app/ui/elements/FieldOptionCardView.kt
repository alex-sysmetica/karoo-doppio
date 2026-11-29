// STUB: owned by U3
package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps

/**
 * The view of [FieldOptionCard]: one or two fields and a caption on a card.
 *
 * The stub draws nothing: an empty frame at the element's rect. The registry makes it with the
 * field deps; no layout file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldOptionCardView(context: Context, private val fieldDeps: FieldDeps) :
    ElementView<FieldOptionCard>(context) {
    override fun bind(e: FieldOptionCard, deps: UiDeps) = Unit
}

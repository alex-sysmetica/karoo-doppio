package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import com.alex.karoo.doppio.ui.Divider

/** The view of [Divider]: all of it in the colour of the lines between rows. */
class DividerView(context: Context) : ElementView<Divider>(context) {
    override fun bind(e: Divider, deps: UiDeps) {
        speakOrHide(e.spoken)
        setBackgroundColor(deps.palette.divider)
    }
}

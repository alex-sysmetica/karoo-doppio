package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The view of [OptionGroup]: it draws nothing. The focus rings the whole box, with the corner of
 * the list cards that lie over it.
 */
class OptionGroupView(context: Context) : ElementView<OptionGroup>(context) {
    override val focus: FocusLook =
        FocusLook.Ring(CardChrome.LIST_RADIUS.toInt() + Dims.RING_GAP + Dims.RING)

    /** Its options stay over it, and the ring lies outside them. */
    override val lifted: Boolean = false

    override fun bind(e: OptionGroup, deps: UiDeps) = speakOrHide(e.spoken)
}

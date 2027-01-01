package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken

/**
 * A Karoo and a phone, and small sheets that go from the one to the other without end while
 * [animated], else in one still (KE-238). Not a stop.
 */
data class LinkMotion(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val animated: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

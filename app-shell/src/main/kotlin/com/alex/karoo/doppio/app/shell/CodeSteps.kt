package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken

/**
 * How many codes a phone scans one after the other, and which one this is (KE-238): [count]
 * numbered circles in the middle of [rect] with a line between them, the [current] one, from 1,
 * filled in the rider's colour. Not a stop.
 */
data class CodeSteps(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val current: Int,
    val count: Int,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

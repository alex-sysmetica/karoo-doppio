package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.field.ZoneKind

/** The result of `Formatter.format`. A zone value has its number and no count. */
sealed interface Shown {
    data class Text(val text: String) : Shown

    /**
     * [n] counts from 1 and is not clamped: the count of the rider's zones is not known here.
     * [tenth], 0 to 9, is how far through the zone the rider is, cut as [n] is.
     */
    data class Zone(val n: Int, val tenth: Int, val kind: ZoneKind) : Shown
}

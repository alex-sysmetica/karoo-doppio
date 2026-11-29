// STUB: owned by C2
package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.field.ZoneKind

/** The result of `Formatter.format`. A zone value has its number and no count. */
sealed interface Shown {
    data class Text(val text: String) : Shown

    data class Zone(val n: Int, val kind: ZoneKind) : Shown
}

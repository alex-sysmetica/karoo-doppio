// STUB: owned by C2
package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs

/** Turns one live raw number into what the field shows. */
object Formatter {
    fun format(def: ValueDef, live: Reading.Live, units: UnitPrefs, clock24h: Boolean): Shown =
        TODO()

    /** An "H:mm" or "HH:mm" sample text in the clock rule; unchanged when [clock24h]. */
    fun clockText(text: String, clock24h: Boolean): String = TODO()
}

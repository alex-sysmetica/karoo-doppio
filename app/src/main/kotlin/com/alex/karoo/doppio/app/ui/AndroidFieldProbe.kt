// STUB: owned by U3
package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.shell.FieldProbe

/**
 * The shell's [FieldProbe] over one field engine that has no other user. Main thread only: the
 * engine and its caches are never used by two calls at once.
 */
class AndroidFieldProbe(engine: FieldEngine) : FieldProbe {
    override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double = TODO()

    override fun shownName(
        name: FieldName,
        icons: Int,
        longNames: LongNames,
        cellKey: String,
    ): List<String> = TODO()

    override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String = TODO()
}

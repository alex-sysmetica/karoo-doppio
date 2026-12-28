package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.shell.FieldProbe

/**
 * The shell's [FieldProbe] over one field engine that has no other user, so a screen lays out by
 * what the field itself draws. Main thread only: the engine and its caches are never used by two
 * calls at once.
 */
class AndroidFieldProbe(private val engine: FieldEngine) : FieldProbe {
    /**
     * The width of zone 1's chip. Every chip of [of] zones is as wide: the chip makes room for the
     * widest digit, whatever the zone's number and kind.
     */
    override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double {
        val zone = Second.Zone(1, of, ZoneKind.HR, word, icon = null, live = true)
        return engine.zoneChip(zone, sizePx, meter).w.toDouble()
    }

    /**
     * The lines the field shows [name] in beside [icons] icons, but a name without a space as one
     * line: the sample of a name is never broken in its middle.
     */
    override fun shownName(
        name: FieldName,
        icons: Int,
        longNames: LongNames,
        cellKey: String,
    ): List<String> {
        val lines = engine.nameLines(engine.cell(cellKey), name, icons, longNames)
        return NameSample.lines(name, lines)
    }

    /** By the lines as the field breaks them: a name without a space can break in its middle. */
    override fun longNamesShow(name: FieldName, icons: Int): Boolean {
        val cell = engine.cell(TIGHTEST_CELL)
        fun lines(longNames: LongNames) = engine.nameLines(cell, name, icons, longNames)
        return lines(LongNames.WRAP) != lines(LongNames.SHORTEN)
    }

    private companion object {
        /** A half-width cell with the tall name: no name changes in another cell but not here. */
        const val TIGHTEST_CELL = "238x148"
    }
}

/** The rules of a name's sample on a page, apart from the engine. Plain Kotlin. */
internal object NameSample {
    /**
     * [lines] as the field breaks [name], joined into one line when the name has no space: the
     * field breaks such a name in its middle, its sample on a page does not.
     */
    fun lines(name: FieldName, lines: List<String>): List<String> =
        if (lines.size > 1 && name.full.none(Char::isWhitespace)) listOf(lines.joinToString(""))
        else lines
}

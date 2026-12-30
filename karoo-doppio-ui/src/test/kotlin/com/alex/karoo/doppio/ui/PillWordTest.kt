package com.alex.karoo.doppio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Each pill word draws its own mark: ✓ only where ● confirms a choice, ✕ on no pill. */
class PillWordTest {
    @Test
    fun eachWordDrawsItsMark() = assertEquals(
        mapOf(
            PillWord.OPEN to MarkIds.CHEVRON,
            PillWord.SELECT to MarkIds.TICK,
            PillWord.FILTER to MarkIds.FILTER,
            PillWord.TURN_ON to MarkIds.SWITCH_ON,
            PillWord.TURN_OFF to MarkIds.SWITCH_OFF,
            PillWord.SHOW_ALL to MarkIds.FILTER_OFF,
            PillWord.COLLAPSE to MarkIds.COLLAPSE,
            PillWord.EXPAND to MarkIds.EXPAND,
            PillWord.CLEAR to MarkIds.CLEAR,
            PillWord.DELETE to MarkIds.BIN,
            PillWord.SETUP to MarkIds.SETUP,
            PillWord.HOME to MarkIds.HOME,
            PillWord.CHANGE to MarkIds.CHANGE,
        ),
        PillWord.entries.associateWith { it.mark },
    )

    @Test
    fun noPillWordDrawsTheCloseMark() =
        assertEquals(emptyList<PillWord>(), PillWord.entries.filter { it.mark == MarkIds.CLOSE })
}

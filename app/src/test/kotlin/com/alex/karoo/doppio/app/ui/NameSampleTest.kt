package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.field.FieldName
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The sample of a name on a page: the field's lines, but a name without a space on one line. And
 * the short name of a caption: the longest form that fits, else the shortest.
 */
class NameSampleTest {
    @Test
    fun aNameWithoutASpaceIsOneLine() {
        val name = FieldName("残り獲得標高", emptyList())
        assertEquals(listOf("残り獲得標高"), NameSample.lines(name, listOf("残り獲", "得標高")))
    }

    @Test
    fun aNameWithASpaceKeepsTheFieldsLines() {
        val name = FieldName("ASCENT REMAINING", listOf("ASCENT LEFT", "TO CLIMB"))
        val lines = listOf("ASCENT", "REMAINING")
        assertEquals(lines, NameSample.lines(name, lines))
    }

    @Test
    fun oneLineStaysAsItIs() {
        val name = FieldName("ASCENT REMAINING", listOf("ASCENT LEFT", "TO CLIMB"))
        assertEquals(listOf("TO CLIMB"), NameSample.lines(name, listOf("TO CLIMB")))
        val japanese = FieldName("残り獲得標高", emptyList())
        assertEquals(listOf("残り獲得標高"), NameSample.lines(japanese, listOf("残り獲得標高")))
    }

    @Test
    fun aCaptionIsTheLongestFormThatFits() {
        val name = FieldName("TIME TO SUNSET", listOf("SUNSET IN", "DUSK IN"))
        assertEquals("TIME TO SUNSET", NameSample.shortest(name) { true })
        assertEquals("SUNSET IN", NameSample.shortest(name) { it.length <= 9 })
        assertEquals("DUSK IN", NameSample.shortest(name) { it.length <= 7 })
    }

    @Test
    fun aCaptionThatNeverFitsIsTheShortestForm() {
        val name = FieldName("TIME TO SUNSET", listOf("SUNSET IN", "DUSK IN"))
        assertEquals("DUSK IN", NameSample.shortest(name) { false })
        assertEquals("MAX HR", NameSample.shortest(FieldName("MAX HR", emptyList())) { false })
    }
}

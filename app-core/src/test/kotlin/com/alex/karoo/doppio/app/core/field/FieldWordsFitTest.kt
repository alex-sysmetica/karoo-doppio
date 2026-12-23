package com.alex.karoo.doppio.app.core.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The words a field draws where its number would be ("No Route") have one size in every cell and
 * no shorter form, so a translation that is too long is cut at the field's left edge. Each must
 * fit the narrowest cell in every language, and so must the hint of the unset tile, which shrinks
 * and then falls back to its short form (KE-163).
 */
class FieldWordsFitTest {
    @Test
    fun theFieldsOwnWordsFitEveryCellInEveryLanguage() {
        val engine = FieldFixtures.engine()
        val look = FieldCases.looks.first()
        val cut = mutableSetOf<String>()
        var lines = 0
        for (key in FieldCases.cells) {
            val cell = engine.cell(key)
            for (field in FieldCases.words) {
                val plan = engine.plan(FieldSpec(cell, field.content, look.style, look.env))
                for (line in plan.ops.filterIsInstance<DrawOp.Line>()) {
                    lines++
                    val out = cell.m.iconLeft - line.x
                    if (out > 0) cut += "$key ${field.id} \"${line.text}\": ${out.toInt()} px"
                }
            }
        }
        assertTrue("$lines lines", lines > FieldCases.cells.size * FieldCases.words.size)
        assertEquals("left of the cell's edge", emptySet<String>(), cut)
    }
}

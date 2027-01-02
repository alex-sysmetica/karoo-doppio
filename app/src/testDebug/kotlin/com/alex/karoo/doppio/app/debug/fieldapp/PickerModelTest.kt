package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerModelTest {
    private val catalogue = FieldAppContext("en").catalogue
    private val model = PickerModel(catalogue)

    @Test
    fun mainListsEveryValueButTheSecondOnlyOnes() {
        val main = model.main.flatMap { it.values }
        assertEquals(101, main.size)
        assertTrue(main.none { it.role == Role.SECOND_ONLY })
        assertFalse(ValueIds.HR_ZONE in main.map { it.id })
        assertFalse(ValueIds.POWER_ZONE in main.map { it.id })
    }

    @Test
    fun secondListsEveryValueButTheMain() {
        val second = model.second(ValueIds.HEART_RATE).flatMap { it.values }.map { it.id }
        assertEquals(102, second.size)
        assertFalse(ValueIds.HEART_RATE in second)
        assertTrue(ValueIds.HR_ZONE in second && ValueIds.POWER_ZONE in second)
    }

    @Test
    fun everyValueIsInOneGroup() {
        val main = model.main.flatMap { it.values }.map { it.id }
        assertEquals(main.size, main.toSet().size)
        assertEquals(12, model.main.size)
        val all = catalogue.values.map { it.id }.toSet()
        assertEquals(103, all.size)
        val second = model.second(ValueIds.SPEED).flatMap { it.values }.map { it.id }
        assertEquals(all, (second + ValueIds.SPEED).toSet())
    }

    @Test
    fun theHouseBlendsAreFiftySevenInTenCategories() {
        assertEquals(10, model.blends.size)
        assertEquals(57, model.blends.sumOf { it.blends.size })
    }
}

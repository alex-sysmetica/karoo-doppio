package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.values.derived.DerivedSdkIds
import io.hammerhead.karooext.models.DataType
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every SDK id of the catalogue is one of the vendored SDK's: a type id of [DataType.Type], a
 * field id of [DataType.Field]. The ids are irregular, so an id typed by hand may name nothing.
 */
class CatalogueSdkTest {
    /** The SDK's constants: name → id. */
    private val types = constants(DataType.Type::class.java)
    private val fields = constants(DataType.Field::class.java)

    @Test
    fun everyTypeIdIsATypeOfTheSdk() {
        val strange = sources().map { (id, type, _) -> id to type }
            .filter { (_, type) -> type !in types.values }
        assertTrue("type ids the SDK lacks: $strange", strange.isEmpty())
    }

    @Test
    fun everyFieldIdIsAFieldOfTheSdk() {
        val strange = sources().flatMap { (id, _, keys) -> keys.map { id to it } }
            .filter { (_, key) -> key !in fields.values }
        assertTrue("field ids the SDK lacks: $strange", strange.isEmpty())
    }

    /** A value that reads a stream is called after its type's constant, so the id says which. */
    @Test
    fun aValueReadsTheTypeItIsCalledAfter() {
        for ((id, type, _) in sources()) assertEquals(id, types[id], type)
    }

    @Test
    fun theIdsWithoutARowAreTheSdks() {
        assertEquals(fields["ON_ROUTE"], DerivedSdkIds.FIELD_ON_ROUTE)
        assertEquals(types["CLIMB"], DerivedSdkIds.TYPE_CLIMB)
        assertEquals(fields["CLIMB_ELEVATION"], DerivedSdkIds.FIELD_CLIMB_ELEVATION)
    }

    /** The value id, the type id and the field ids of every row that reads a stream. */
    private fun sources(): List<Triple<String, String, List<String>>> {
        val list = ValueTableGen.rows.mapNotNull { row ->
            when (val s = row.source) {
                is SourceDef.Stream -> Triple(row.id.value, s.typeId, listOf(s.fieldId))
                is SourceDef.StreamPair -> Triple(row.id.value, s.typeId, listOf(s.aId, s.bId))
                is SourceDef.ZoneStream -> Triple(row.id.value, s.typeId, listOf(s.fieldId))
                is SourceDef.Derived -> null
            }
        }
        assertTrue("no value reads a stream", list.isNotEmpty())
        return list
    }

    private fun constants(holder: Class<*>): Map<String, String> {
        val map = holder.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .associate { field ->
                field.isAccessible = true
                field.name to field.get(null) as String
            }
        assertTrue("${holder.simpleName} holds no id", map.isNotEmpty())
        return map
    }
}

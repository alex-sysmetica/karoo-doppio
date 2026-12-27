package com.alex.karoo.doppio.app.core.store

import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.field.SecondarySize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/**
 * The order of the migration steps, with steps of the test's own, and each step of this build:
 * schema 1 to 2 turns Secondary size 1 … 6 into its step −3 … 3; schema 2 to 3 turns a stored
 * Secondary side `left` into `right`; schema 3 to 4 deletes the stored choice of Icon marks;
 * schema 4 to 5 gives a Blend that holds one of six pairs its auto-switch value; schema 5 to 6
 * turns Zone meter into the Zone detail of each Blend with a zone.
 */
class MigrationsTest {
    @Test
    fun thisBuildReadsAndWritesSchemaSix() = assertEquals(6, Migrations.SCHEMA)

    @Test
    fun noStepTouchesAFileOfThisSchema() = Migrations.run(Migrations.SCHEMA, Untouchable)

    @Test
    fun theStepsRunInOrderFromTheStoredSchema() {
        assertEquals(listOf("1 to 2", "2 to 3"), stepsFrom(1))
        assertEquals(listOf("2 to 3"), stepsFrom(2))
        assertEquals(emptyList<String>(), stepsFrom(3))
    }

    @Test
    fun aNewerSchemaRunsNoStep() = assertEquals(emptyList<String>(), stepsFrom(9))

    @Test
    fun aNumberBelowTheFirstSchemaRunsEveryStep() {
        assertEquals(listOf("1 to 2", "2 to 3"), stepsFrom(0))
        assertEquals(listOf("1 to 2", "2 to 3"), stepsFrom(-4))
    }

    // Schema 1 to 2: Secondary size.

    /** In Header each size of schema 1 at the step whose look is nearest: 1 is 0, 6 is +3. */
    @Test
    fun aHeaderSizeOfSchemaOneBecomesTheNearestStep() {
        val steps = (1..6).map { size ->
            val kv = MapKeyValue("style" to """{"layout":"header","secondarySize":$size}""")
            Migrations.run(1, kv)
            kv.map["style"]
        }
        val names = listOf("default", "plus_1", "plus_1", "plus_2", "plus_2", "plus_3")
        assertEquals(
            names.map { """{"layout":"header","secondarySize":"$it"}""" },
            steps,
        )
        assertEquals(
            listOf(
                SecondarySize.DEFAULT, SecondarySize.PLUS_1, SecondarySize.PLUS_1,
                SecondarySize.PLUS_2, SecondarySize.PLUS_2, SecondarySize.PLUS_3,
            ),
            (1..6).map { SecondarySize.nearest(it) },
        )
    }

    /**
     * Baseline never read the size: whatever was stored, its look was today's Default. A record
     * without a layout, or with one this build does not read, is Baseline.
     */
    @Test
    fun aBaselineSizeOfSchemaOneBecomesDefault() {
        val records = listOf(
            """{"layout":"baseline","secondarySize":6}""",
            """{"secondarySize":4}""",
            """{"layout":"crema","secondarySize":2}""",
            """{"layout":1,"secondarySize":1}""",
        )
        for (text in records) {
            val kv = MapKeyValue("style" to text)
            Migrations.run(1, kv)
            val size = Regex("\"secondarySize\":(\\d)").find(text)!!.groupValues[1]
            val moved = text.replace("\"secondarySize\":$size", "\"secondarySize\":\"default\"")
            assertEquals(text, moved, kv.map["style"])
        }
    }

    /** A file the step has already changed, when the process died before the new number. */
    @Test
    fun theStepLeavesASizeItHasMovedAsItIs() {
        for (name in listOf("plus_1", "default", "minus_3")) {
            val text = """{"secondarySize":"$name","lapAvgBar":true}"""
            val kv = MapKeyValue("style" to text)
            Migrations.run(1, kv)
            Migrations.run(1, kv)
            assertEquals(name, text, kv.map["style"])
        }
    }

    /** No size, a number out of 1 … 6, another type, a record no JSON object: none is touched. */
    @Test
    fun theStepLeavesEveryOtherStyleAsItIs() {
        val texts = listOf(
            """{"layout":"header"}""",
            """{"secondarySize":0}""",
            """{"secondarySize":7}""",
            """{"secondarySize":4.5}""",
            """{"secondarySize":null}""",
            """{"secondarySize":[4]}""",
            """[4]""",
            "not json",
        )
        for (text in texts) {
            val field = """{"secondarySize":4}"""
            val kv = MapKeyValue("style" to text, "field.1" to field)
            Migrations.run(1, kv)
            assertEquals(text, mapOf("style" to text, "field.1" to field), kv.map)
        }
        val none = MapKeyValue()
        Migrations.run(1, none)
        assertNull(none.map["style"])
    }

    /** It writes the style record alone, every other key of it as it was, in its order. */
    @Test
    fun theStepKeepsTheRestOfTheRecord() {
        val kv = MapKeyValue(
            "style" to """{"layout":"header","secondarySize":4,"x":{"a":1},"lapAvgBar":true}""",
        )
        Migrations.run(1, kv)
        assertEquals(
            """{"layout":"header","secondarySize":"plus_2","x":{"a":1},"lapAvgBar":true}""",
            kv.map["style"],
        )
    }

    // Schema 2 to 3: Secondary side.

    /** Left becomes Right in either layout, every other key of the record as it was. */
    @Test
    fun aLeftSideOfSchemaTwoBecomesRight() {
        for (layout in listOf("header", "baseline")) {
            val kv = MapKeyValue(
                "style" to """{"layout":"$layout","secondarySide":"left","lapAvgBar":true}""",
                "field.1" to """{"secondarySide":"left"}""",
            )
            Migrations.run(2, kv)
            assertEquals(
                layout,
                mapOf(
                    "style" to """{"layout":"$layout","secondarySide":"right","lapAvgBar":true}""",
                    "field.1" to """{"secondarySide":"left"}""",
                ),
                kv.map,
            )
        }
    }

    /** A file of schema 1 runs the side step too: the size moves, and so does the side. */
    @Test
    fun aFileOfSchemaOneRunsTheSideStepToo() {
        val kv = MapKeyValue(
            "style" to """{"layout":"header","secondarySize":4,"secondarySide":"left"}""",
        )
        Migrations.run(1, kv)
        assertEquals(
            """{"layout":"header","secondarySize":"plus_2","secondarySide":"right"}""",
            kv.map["style"],
        )
    }

    /**
     * Right, no side, another value or type, a record no JSON object: none is touched. Right is
     * also what the step leaves after a first run, when the process died before the new number.
     */
    @Test
    fun theSideStepLeavesEveryOtherStyleAsItIs() {
        val texts = listOf(
            """{"secondarySide":"right"}""",
            """{"layout":"header"}""",
            """{"secondarySide":"LEFT"}""",
            """{"secondarySide":"centre"}""",
            """{"secondarySide":0}""",
            """{"secondarySide":null}""",
            """{"secondarySide":["left"]}""",
            """["left"]""",
            "not json",
        )
        for (text in texts) {
            val kv = MapKeyValue("style" to text)
            Migrations.run(2, kv)
            Migrations.run(2, kv)
            assertEquals(text, text, kv.map["style"])
        }
        val none = MapKeyValue()
        Migrations.run(2, none)
        assertNull(none.map["style"])
    }

    // Schema 3 to 4: Icon marks.

    /** The key goes whatever it holds, every other key of the record as it was, in its order. */
    @Test
    fun theStoredIconMarksOfSchemaThreeAreDeleted() {
        val stored = listOf("per_category", "top", "bottom").map { "\"$it\"" }
        for (value in stored + listOf("3", "null", "{}")) {
            val kv = MapKeyValue(
                "style" to
                    """{"layout":"baseline","markPlace":$value,"x":{"a":1},"lapAvgBar":true}""",
                "field.1" to """{"markPlace":$value}""",
            )
            val after = mapOf(
                "style" to """{"layout":"baseline","x":{"a":1},"lapAvgBar":true}""",
                "field.1" to """{"markPlace":$value}""",
            )
            Migrations.run(3, kv)
            assertEquals(value, after, kv.map)
            // The process died before the new number: the step meets its own result.
            Migrations.run(3, kv)
            assertEquals(value, after, kv.map)
        }
    }

    /** No style, a style without the key, a record no JSON object: none is touched. */
    @Test
    fun theMarksStepLeavesEveryOtherStyleAsItIs() {
        for (text in listOf("""{"layout":"header"}""", "{}", """["markPlace"]""", "not json")) {
            val kv = MapKeyValue("style" to text)
            Migrations.run(3, kv)
            assertEquals(text, text, kv.map["style"])
        }
        val none = MapKeyValue()
        Migrations.run(3, none)
        assertNull(none.map["style"])
    }

    /** A file of schema 1 runs every step. */
    @Test
    fun aFileOfSchemaOneRunsTheMarksStepToo() {
        val kv = MapKeyValue(
            "style" to """{"secondarySize":4,"secondarySide":"left","markPlace":"top"}""",
        )
        Migrations.run(1, kv)
        assertEquals(
            """{"secondarySize":"default","secondarySide":"right"}""",
            kv.map["style"],
        )
    }

    // Schema 4 to 5: the pairs of six house blends.

    /** Each pair in any Blend, with the other keys of the Blend as they were. */
    @Test
    fun aPairOfTheSixHouseBlendsGetsItsAutoSwitchValue() {
        AUTO_PAIRS.entries.forEachIndexed { i, (old, new) ->
            val key = "field.${if (i == 0) 10 else i}"
            val rest = ""","tap":"none","style":{"layout":"header"}"""
            val kv = MapKeyValue(
                key to """{"main":"${old.first}","second":"${old.second}"$rest}""",
                "style" to "{}",
            )
            Migrations.run(4, kv)
            val after = mapOf(
                key to """{"main":"${new.first}","second":"${new.second}"$rest}""", "style" to "{}",
            )
            assertEquals("$old", after, kv.map)
            Migrations.run(4, kv)
            assertEquals("$old, once more", after, kv.map)
        }
    }

    /** What the step makes is a house blend of this build, and what it takes is one no more. */
    @Test
    fun theNewPairsAreHouseBlends() {
        val blends = HouseBlendTableGen.rows.map { it.main.value to it.second.value }
        assertEquals(6, AUTO_PAIRS.size)
        assertEquals(emptyList<Any>(), AUTO_PAIRS.values.filter { it !in blends })
        assertEquals(emptyList<Any>(), AUTO_PAIRS.keys.filter { it in blends })
    }

    /** Another pair with one of those values, the pair turned round, a single value, no record. */
    @Test
    fun theAutoSwitchStepLeavesEveryOtherBlendAsItIs() {
        val texts = listOf(
            """{"main":"SUNSET","second":"TIME_OF_ARRIVAL"}""",
            """{"main":"ELEVATION_REMAINING","second":"DESCENT_REMAINING"}""",
            """{"main":"ELEVATION_REMAINING"}""",
            """{"second":"SUNSET"}""",
            """{"main":1,"second":"SUNSET"}""",
            "{}",
            """["TIME_OF_ARRIVAL","SUNSET"]""",
            "not json",
        )
        for (text in texts) {
            val kv = MapKeyValue("field.1" to text, "field.10" to text)
            Migrations.run(4, kv)
            assertEquals(mapOf("field.1" to text, "field.10" to text), kv.map)
        }
        val none = MapKeyValue()
        Migrations.run(4, none)
        assertEquals(emptyMap<String, Any>(), none.map)
    }

    // Schema 5 to 6: Zone meter becomes the Zone detail of each Blend with a zone.

    /** A Blend with a zone goes on showing what it did: the bars, or none with the switch off. */
    @Test
    fun aBlendWithAZoneKeepsItsBarsOrItsBareNumber() {
        val styles = mapOf(
            """{"zoneMeter":true,"colour":"mint"}""" to ("meter" to """{"colour":"mint"}"""),
            """{"colour":"mint","zoneMeter":false}""" to ("none" to """{"colour":"mint"}"""),
            // On was the default, also of a key this build cannot read.
            """{"colour":"mint"}""" to ("meter" to """{"colour":"mint"}"""),
            """{"zoneMeter":"false"}""" to ("meter" to "{}"),
        )
        for ((style, after) in styles) for (zone in listOf("HR_ZONE", "POWER_ZONE")) {
            val blend = """"main":"SPEED","second":"$zone","tap":"none""""
            val kv = MapKeyValue(
                "field.1" to "{$blend}",
                "field.2" to """{"main":"SPEED","second":"CADENCE"}""",
                "field.10" to """{"second":"$zone"}""",
                "style" to style,
            )
            Migrations.run(5, kv)
            val expected = mapOf(
                "field.1" to """{$blend,"zoneDetail":"${after.first}"}""",
                "field.2" to """{"main":"SPEED","second":"CADENCE"}""",
                "field.10" to """{"second":"$zone","zoneDetail":"${after.first}"}""",
                "style" to after.second,
            )
            assertEquals(style, expected, kv.map)
            Migrations.run(5, kv)
            assertEquals("$style, once more", expected, kv.map)
        }
        val fresh = MapKeyValue("field.1" to """{"main":"SPEED","second":"HR_ZONE"}""")
        Migrations.run(5, fresh)
        assertEquals(
            mapOf("field.1" to """{"main":"SPEED","second":"HR_ZONE","zoneDetail":"meter"}"""),
            fresh.map,
        )
    }

    /** The switch of the Blend's own style (KE-199) goes first, and leaves that style. */
    @Test
    fun aBlendsOwnSwitchGoesBeforeTheOneOfAllBlends() {
        val zone = """"main":"SPEED","second":"HR_ZONE""""
        val kv = MapKeyValue(
            "field.1" to """{$zone,"style":{"zoneMeter":true}}""",
            "field.2" to """{$zone,"style":{"layout":"header","zoneMeter":true}}""",
            "field.3" to """{$zone,"style":{"layout":"header"}}""",
            "field.4" to """{"main":"SPEED","style":{"zoneMeter":true,"glow":1}}""",
            "field.5" to """{$zone,"zoneDetail":"both"}""",
            "style" to """{"zoneMeter":false}""",
        )
        Migrations.run(5, kv)
        assertEquals(
            mapOf(
                "field.1" to """{$zone,"zoneDetail":"meter"}""",
                "field.2" to """{$zone,"style":{"layout":"header"},"zoneDetail":"meter"}""",
                "field.3" to """{$zone,"style":{"layout":"header"},"zoneDetail":"none"}""",
                "field.4" to """{"main":"SPEED","style":{"glow":1}}""",
                "field.5" to """{$zone,"zoneDetail":"both"}""",
                "style" to "{}",
            ),
            kv.map,
        )
    }

    /** The switch and what takes its place are never in the file one without the other. */
    @Test
    fun theZoneDetailStepWritesOnce() {
        var writes = 0
        val kv = MapKeyValue(
            "field.1" to """{"second":"HR_ZONE"}""",
            "field.2" to """{"second":"POWER_ZONE"}""",
            "style" to """{"zoneMeter":false}""",
        )
        Migrations.run(5, object : KeyValue by kv {
            override fun write(changes: Map<String, Any?>) {
                writes++
                kv.write(changes)
            }
        })
        assertEquals(1, writes)
        assertEquals("{}", kv.map["style"])
    }

    @Test
    fun theZoneDetailStepLeavesEveryOtherRecordAsItIs() {
        val texts = listOf(
            """{"main":"SPEED"}""", """{"main":"HR_ZONE"}""", """{"second":1}""", "{}",
            """["HR_ZONE"]""", "not json", """{"second":"CADENCE","style":[1]}""",
        )
        for (text in texts) {
            val kv = MapKeyValue("field.1" to text, "style" to """{"layout":"header"}""")
            Migrations.run(5, kv)
            val same = mapOf("field.1" to text, "style" to """{"layout":"header"}""")
            assertEquals(same, kv.map)
        }
        val none = MapKeyValue()
        Migrations.run(5, none)
        assertEquals(emptyMap<String, Any>(), none.map)
    }

    private fun stepsFrom(schema: Int): List<String> {
        val ran = mutableListOf<String>()
        val steps = listOf<(KeyValue) -> Unit>({ ran += "1 to 2" }, { ran += "2 to 3" })
        Migrations.run(schema, Untouchable, steps)
        return ran
    }

    private class MapKeyValue(vararg entries: Pair<String, Any>) : KeyValue {
        val map = entries.toMap(LinkedHashMap<String, Any>())
        override fun string(key: String): String? = map[key] as? String
        override fun int(key: String): Int? = map[key] as? Int
        override fun keys(): Set<String> = map.keys
        override fun write(changes: Map<String, Any?>) = changes.forEach { (key, value) ->
            if (value == null) map.remove(key) else map[key] = value
        }
    }

    private object Untouchable : KeyValue {
        override fun string(key: String): String? = touched()
        override fun int(key: String): Int? = touched()
        override fun keys(): Set<String> = touched()
        override fun write(changes: Map<String, Any?>) = touched()

        private fun touched(): Nothing {
            fail("no step may read or write this file")
            throw AssertionError()
        }
    }

    private companion object {
        /** The six house blends of 1.0.0, and what each is now. */
        val AUTO_PAIRS = mapOf(
            ("ELEVATION_REMAINING" to "ELEVATION_GAIN") to
                ("doppio:AUTO_CLIMB_LEFT" to "ELEVATION_GAIN"),
            ("ELEVATION_REMAINING" to "DISTANCE_TO_TOP") to
                ("doppio:AUTO_CLIMB_LEFT" to "DISTANCE_TO_TOP"),
            ("doppio:TO_POI" to "doppio:ASCENT_TO_POI") to
                ("doppio:TO_POI" to "doppio:AUTO_CLIMB_TO_POI"),
            ("doppio:ASCENT_TO_POI" to "ELEVATION_REMAINING") to
                ("doppio:AUTO_CLIMB_TO_POI" to "doppio:AUTO_CLIMB_LEFT"),
            ("TIME_OF_ARRIVAL" to "SUNSET") to ("TIME_OF_ARRIVAL" to "doppio:AUTO_SUN"),
            ("TIME_TO_SUNSET" to "TIME_TO_DESTINATION") to
                ("doppio:AUTO_TIME_TO_SUN" to "TIME_TO_DESTINATION"),
        )
    }
}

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
 * turns Zone meter into the Zone detail of each Blend with a zone; schema 6 to 7 turns that of
 * every field into the Zone look of the style. That one writes into every file that is not empty,
 * so the tests of the others call their step alone.
 */
class MigrationsTest {
    @Test
    fun thisBuildReadsAndWritesSchemaSeven() = assertEquals(7, Migrations.SCHEMA)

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
            Migrations.secondarySizeSteps(kv)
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
            Migrations.secondarySizeSteps(kv)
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
            Migrations.secondarySizeSteps(kv)
            Migrations.secondarySizeSteps(kv)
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
            Migrations.secondarySizeSteps(kv)
            assertEquals(text, mapOf("style" to text, "field.1" to field), kv.map)
        }
        val none = MapKeyValue()
        Migrations.secondarySizeSteps(none)
        assertNull(none.map["style"])
    }

    /** It writes the style record alone, every other key of it as it was, in its order. */
    @Test
    fun theStepKeepsTheRestOfTheRecord() {
        val kv = MapKeyValue(
            "style" to """{"layout":"header","secondarySize":4,"x":{"a":1},"lapAvgBar":true}""",
        )
        Migrations.secondarySizeSteps(kv)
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
            Migrations.rightSideStep(kv)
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
            """{"layout":"header","secondarySize":"plus_2","secondarySide":"right",""" +
                """"zoneLook":"text"}""",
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
            Migrations.rightSideStep(kv)
            Migrations.rightSideStep(kv)
            assertEquals(text, text, kv.map["style"])
        }
        val none = MapKeyValue()
        Migrations.rightSideStep(none)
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
            Migrations.markPlaceStep(kv)
            assertEquals(value, after, kv.map)
            // The process died before the new number: the step meets its own result.
            Migrations.markPlaceStep(kv)
            assertEquals(value, after, kv.map)
        }
    }

    /** No style, a style without the key, a record no JSON object: none is touched. */
    @Test
    fun theMarksStepLeavesEveryOtherStyleAsItIs() {
        for (text in listOf("""{"layout":"header"}""", "{}", """["markPlace"]""", "not json")) {
            val kv = MapKeyValue("style" to text)
            Migrations.markPlaceStep(kv)
            assertEquals(text, text, kv.map["style"])
        }
        val none = MapKeyValue()
        Migrations.markPlaceStep(none)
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
            """{"secondarySize":"default","secondarySide":"right","zoneLook":"text"}""",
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
            Migrations.autoSwitchStep(kv)
            val after = mapOf(
                key to """{"main":"${new.first}","second":"${new.second}"$rest}""", "style" to "{}",
            )
            assertEquals("$old", after, kv.map)
            Migrations.autoSwitchStep(kv)
            assertEquals("$old, once more", after, kv.map)
        }
    }

    /**
     * What the step makes is a house blend of this build. Of what it takes, one is a house blend
     * again (KE-220): the climbing alone, beside its auto-switch twin.
     */
    @Test
    fun theNewPairsAreHouseBlends() {
        val blends = HouseBlendTableGen.rows.map { it.main.value to it.second.value }
        assertEquals(6, AUTO_PAIRS.size)
        assertEquals(emptyList<Any>(), AUTO_PAIRS.values.filter { it !in blends })
        assertEquals(listOf(CLIMBING_ALONE), AUTO_PAIRS.keys.filter { it in blends })
    }

    /** The step runs once: the pair poured since, from the house blends, stays as it is. */
    @Test
    fun theClimbingAlonePouredSinceStays() {
        val (main, second) = CLIMBING_ALONE
        val text = """{"main":"$main","second":"$second"}"""
        for (from in 5..Migrations.SCHEMA) {
            val kv = MapKeyValue("field.1" to text)
            Migrations.run(from, kv)
            assertEquals("from $from", text, kv.map["field.1"])
        }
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
            Migrations.autoSwitchStep(kv)
            assertEquals(mapOf("field.1" to text, "field.10" to text), kv.map)
        }
        val none = MapKeyValue()
        Migrations.autoSwitchStep(none)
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
            Migrations.zoneDetailStep(kv)
            val expected = mapOf(
                "field.1" to """{$blend,"zoneDetail":"${after.first}"}""",
                "field.2" to """{"main":"SPEED","second":"CADENCE"}""",
                "field.10" to """{"second":"$zone","zoneDetail":"${after.first}"}""",
                "style" to after.second,
            )
            assertEquals(style, expected, kv.map)
            Migrations.zoneDetailStep(kv)
            assertEquals("$style, once more", expected, kv.map)
        }
        val fresh = MapKeyValue("field.1" to """{"main":"SPEED","second":"HR_ZONE"}""")
        Migrations.zoneDetailStep(fresh)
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
        Migrations.zoneDetailStep(kv)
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
        Migrations.zoneDetailStep(object : KeyValue by kv {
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
            Migrations.zoneDetailStep(kv)
            val same = mapOf("field.1" to text, "style" to """{"layout":"header"}""")
            assertEquals(same, kv.map)
        }
        val none = MapKeyValue()
        Migrations.zoneDetailStep(none)
        assertEquals(emptyMap<String, Any>(), none.map)
    }

    // Schema 6 to 7: the Zone detail of each field becomes the Zone look of the style.

    /** The four choices are three looks; with one everywhere it is the style's, and no field's. */
    @Test
    fun aDetailEveryZoneHasIsTheZoneLookOfTheStyle() {
        val looks = mapOf(
            "none" to "text", "tenths" to "tenths", "meter" to "bar", "both" to "bar",
            // Absent was None, and so was a text no build knew.
            null to "text", "dial" to "text",
        )
        for ((detail, look) in looks) {
            val kv = MapKeyValue(
                "schema" to 6,
                "field.1" to zone("HR_ZONE", detail, ""","tap":"none""""),
                "field.15" to zone("POWER_ZONE", detail),
                "special.5" to trio("SPEED" to null, "POWER_ZONE" to detail),
                "style" to """{"colour":"mint"}""",
            )
            Migrations.zoneLookStep(kv)
            assertEquals(
                "$detail",
                mapOf(
                    "schema" to 6,
                    "field.1" to """{"main":"SPEED","second":"HR_ZONE","tap":"none"}""",
                    "field.15" to """{"main":"SPEED","second":"POWER_ZONE"}""",
                    "special.5" to trio("SPEED" to null, "POWER_ZONE" to null),
                    "style" to """{"colour":"mint","zoneLook":"$look"}""",
                ),
                kv.map,
            )
        }
    }

    /**
     * No field changes: the look most of them have is the style's, and every other keeps its own,
     * beside what is its own already. A style of a field that is no object makes way for one.
     */
    @Test
    fun aFieldWithAnotherLookKeepsItAsItsOwn() {
        val kv = MapKeyValue(
            "field.1" to zone("HR_ZONE", "meter"),
            "field.2" to zone("HR_ZONE", "both", ""","style":{"layout":"header"}"""),
            "field.3" to zone("POWER_ZONE", "tenths", ""","style":{"layout":"header","glow":1}"""),
            "field.4" to zone("POWER_ZONE", null),
            "field.5" to zone("HR_ZONE", "none", ""","style":"header""""),
            "field.6" to """{"main":"SPEED","second":"CADENCE","zoneDetail":"tenths"}""",
            "special.1" to trio("HR_ZONE" to "meter"),
        )
        Migrations.zoneLookStep(kv)
        fun own(style: String) = ""","style":{$style}"""
        assertEquals(
            mapOf(
                "field.1" to zone("HR_ZONE", null),
                "field.2" to zone("HR_ZONE", null, own(""""layout":"header"""")),
                "field.3" to zone(
                    "POWER_ZONE", null,
                    own(""""layout":"header","glow":1,"zoneLook":"tenths""""),
                ),
                "field.4" to zone("POWER_ZONE", null, own(""""zoneLook":"text"""")),
                "field.5" to zone("HR_ZONE", null, own(""""zoneLook":"text"""")),
                "field.6" to """{"main":"SPEED","second":"CADENCE"}""",
                "special.1" to trio("HR_ZONE" to null),
                "style" to """{"zoneLook":"bar"}""",
            ),
            kv.map,
        )
    }

    /** With as many fields of each look it is the bar, then Tenths. Three Texts win over both. */
    @Test
    fun aTieGoesToTheBarAndThenToTenths() {
        fun style(vararg details: String): Any? {
            val fields = details.mapIndexed { i, d -> "field.${i + 1}" to zone("HR_ZONE", d) }
            val kv = MapKeyValue(*fields.toTypedArray())
            Migrations.zoneLookStep(kv)
            return kv.map["style"]
        }
        val bar = """{"zoneLook":"bar"}"""
        val tenths = """{"zoneLook":"tenths"}"""
        assertEquals(bar, style("none", "tenths", "meter"))
        assertEquals(bar, style("tenths", "both"))
        assertEquals(tenths, style("none", "tenths"))
        assertEquals(tenths, style("none", "tenths", "meter", "tenths", "none"))
        assertEquals("""{"zoneLook":"text"}""", style("none", "tenths", "meter", "none", "none"))
    }

    /** A Trio is one field: the look of its first card with a zone is its own, and counts once. */
    @Test
    fun aTrioTakesTheLookOfItsFirstCardWithAZone() {
        val mixed = trio("CADENCE" to "tenths", "HR_ZONE" to "meter", "POWER_ZONE" to "none")
        val kv = MapKeyValue(
            "field.1" to zone("HR_ZONE", "none"),
            "field.2" to zone("HR_ZONE", "none"),
            "special.2" to mixed,
        )
        Migrations.zoneLookStep(kv)
        val bare = trio("CADENCE" to null, "HR_ZONE" to null, "POWER_ZONE" to null)
        assertEquals("""{"zoneLook":"text"}""", kv.map["style"])
        assertEquals(bare.dropLast(1) + ""","style":{"zoneLook":"bar"}}""", kv.map["special.2"])
    }

    /** Text for all, also where no style was stored: as a zone picked before the step started. */
    @Test
    fun aRiderWithoutAZoneGetsText() {
        val files = listOf(
            mapOf("schema" to 6), mapOf("state" to """{"introDone":true}"""),
            mapOf("field.1" to """{"main":"SPEED","second":"CADENCE","zoneDetail":"meter"}"""),
            // A zone as the main is no field, and is drawn without its look.
            mapOf("field.1" to """{"main":"HR_ZONE","zoneDetail":"meter"}"""),
            mapOf("style" to """{"layout":"header"}"""),
        )
        for (file in files) {
            val kv = MapKeyValue(*file.toList().toTypedArray())
            Migrations.zoneLookStep(kv)
            val before = (file["style"] as String?).orEmpty().removeSuffix("}")
            val style = if (before.isEmpty()) "{" else "$before,"
            assertEquals("$file", """$style"zoneLook":"text"}""", kv.map["style"])
            assertEquals(file.keys + "style", kv.map.keys)
            assertEquals(emptyList<String>(), kv.keysWith("zoneDetail"))
        }
    }

    /** A new install: no step makes a record, so Zone look starts as the bar. */
    @Test
    fun anEmptyFileStaysEmptyThroughEveryStep() {
        for (from in 1..6) {
            val kv = MapKeyValue()
            Migrations.run(from, kv)
            assertEquals(emptyMap<String, Any>(), kv.map)
        }
    }

    /**
     * A style that is no JSON object is the store's to copy aside before anything is written over
     * it: only the old keys go. A field that is none stays, and does not count.
     */
    @Test
    fun aRecordThatIsNoObjectIsLeftToTheCodec() {
        for (bad in listOf("not json", "[]", "7", "")) {
            val kv = MapKeyValue(
                "field.1" to zone("HR_ZONE", "none"), "field.2" to bad, "style" to bad,
            )
            Migrations.zoneLookStep(kv)
            assertEquals(
                mapOf("field.1" to zone("HR_ZONE", null), "field.2" to bad, "style" to bad),
                kv.map,
            )
        }
        val field = MapKeyValue("field.1" to "{", "field.2" to zone("HR_ZONE", "tenths"))
        Migrations.zoneLookStep(field)
        assertEquals("{", field.map["field.1"])
        assertEquals("""{"zoneLook":"tenths"}""", field.map["style"])
    }

    /** The old keys and what takes their place are never in the file one without the other. */
    @Test
    fun theZoneLookStepWritesOnceAndThenNoMore() {
        val kv = MapKeyValue(
            "field.1" to zone("HR_ZONE", "meter"), "field.2" to zone("HR_ZONE", "tenths"),
            "special.3" to trio("POWER_ZONE" to "tenths"), "style" to "{}",
        )
        var writes = 0
        val counted = object : KeyValue by kv {
            override fun write(changes: Map<String, Any?>) {
                writes++
                kv.write(changes)
            }
        }
        Migrations.zoneLookStep(counted)
        assertEquals(1, writes)
        val after = kv.map.toMap()
        Migrations.zoneLookStep(counted)
        assertEquals(1, writes)
        assertEquals(after, kv.map)
    }

    /**
     * The process died after the steps and before the number: all run again from the old schema.
     * The step to schema 6 then gives each zone a detail once more, the one of the default, and
     * the look in the style says not to count it.
     */
    @Test
    fun theStepsMayRunTwiceFromEverySchema() {
        val switches = listOf("", ""","zoneMeter":true""", ""","zoneMeter":false""")
        for (from in 1..6) for (switch in switches) for (own in switches) {
            val style = ""","style":{"layout":"header"$own}"""
            val kv = MapKeyValue(
                "field.1" to zone("HR_ZONE", null),
                "field.2" to zone("POWER_ZONE", null, style),
                "field.3" to zone("CADENCE", null, style),
                "style" to """{"colour":"mint"$switch}""",
            )
            if (from == 6) kv.map["field.1"] = zone("HR_ZONE", "tenths")
            Migrations.run(from, kv)
            val once = kv.map.toMap()
            Migrations.run(from, kv)
            assertEquals("$from $switch $own", once, kv.map)
            assertEquals(emptyList<String>(), kv.keysWith("zoneDetail"))
        }
    }

    /**
     * The store of 1.0.0 (schema 4), which had one switch for the bars of all zones: on, or never
     * touched, is the bar now, and off is Text. A rider without a zone gets Text either way.
     */
    @Test
    fun aStoreOfTheFirstReleaseKeepsHowItsZonesLook() {
        val cases = mapOf(
            ""","zoneMeter":true""" to "bar", "" to "bar", ""","zoneMeter":false""" to "text",
        )
        for ((switch, look) in cases) {
            fun file(second: String) = MapKeyValue(
                "schema" to 4,
                "field.1" to """{"main":"HEART_RATE","second":"$second","tap":"open_blend"}""",
                "field.10" to """{"main":"POWER"}""",
                "style" to """{"layout":"header"$switch,"lapAvgBar":false}""",
                "state" to """{"introDone":true}""",
            )
            for ((second, now) in listOf("HR_ZONE" to look, "CADENCE" to "text")) {
                val kv = file(second)
                Migrations.run(4, kv)
                val style = """{"layout":"header","lapAvgBar":false,"zoneLook":"$now"}"""
                assertEquals("$switch $second", file(second).map + ("style" to style), kv.map)
            }
        }
    }

    /** A Blend with the zone [second], or another value, and with [detail] where it has one. */
    private fun zone(second: String, detail: String?, rest: String = ""): String {
        val beside = detail?.let { ""","zoneDetail":"$it"""" }.orEmpty()
        return """{"main":"SPEED","second":"$second"$rest$beside}"""
    }

    /** A Trio with these second values, each with its detail. */
    private fun trio(vararg cards: Pair<String, String?>): String = List(3) { i ->
        val n = if (i == 0) "" else "${i + 1}"
        val (second, detail) = cards.getOrElse(i) { null to null }
        listOfNotNull(
            """"main$n":"SPEED"""", second?.let { """"second$n":"$it"""" },
            detail?.let { """"zoneDetail$n":"$it"""" },
        ).joinToString(",")
    }.joinToString(",", """{"kind":"trio",""", "}")

    private fun MapKeyValue.keysWith(word: String): List<String> =
        map.filterValues { word in it.toString() }.keys.toList()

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
        /** What is left to climb, and what is climbed: a house blend of 1.0.0 and again now. */
        val CLIMBING_ALONE = "ELEVATION_REMAINING" to "ELEVATION_GAIN"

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

package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The second value keeps its place while the main has fewer digits than its least room
 * ([FieldContent.Values.mainRoom]): beside 0 watts it stands where it does beside 245, and beside
 * a cadence of 0 where it does beside 88. In every cell, at every Secondary size, under both Main
 * sizes, with the values bold and not, with the Karoo's cards on and off.
 */
class MainRoomTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private fun values(main: MainText, second: Second?, room: String?) = FieldContent.Values(
        name = FieldName("POWER", listOf("PWR")),
        icons = listOf(IconIds.BOLT),
        main = main,
        second = second,
        nameProbe = NameProbe("245", "198"),
        mainRoom = room,
    )

    private fun number(s: String) = MainText.Text(s, live = true)

    private val styles = SecondarySize.entries.flatMap { size ->
        listOf(MainSize.PER_FIELD, MainSize.SAME).flatMap { main ->
            listOf(0, 3).map { bold ->
                baselineStyle.copy(
                    secondarySize = size.step, mainSize = main, mainBold = bold, secondBold = bold,
                )
            }
        }
    }

    private val seconds = listOf(
        Second.Text("7", IconIds.AC_AVG_TIPS_BOLT, live = true),
        Second.Text("128", IconIds.AC_AVG_TIPS_BOLT, live = true),
        Second.Text("1:23:45", IconIds.AC_AVG_TIPS_BOLT, live = true),
        Second.Zone(3, 7, ZoneKind.POWER, "ZONE", IconIds.BOLT, live = true, tenth = 4),
        Second.Missing(IconIds.AC_AVG_TIPS_BOLT),
        Second.Held(Second.Text("128", IconIds.AC_AVG_TIPS_BOLT, live = true)),
    )

    private fun inEveryCell(check: (String, (FieldContent.Values) -> FieldPlan) -> Unit) {
        for (row in CellTableGen.all) {
            for (style in styles) {
                for (off in listOf(false, true)) {
                    check("${row.key} $style cardsOff=$off") {
                        engine.plan(FieldSpec(engine.cell(row.key), it, style, FieldEnv(off)))
                    }
                }
            }
        }
    }

    /** What is drawn of a second value: all but the header and the main's digits and dots. */
    private fun second(plan: FieldPlan): List<DrawOp> = plan.ops.filterNot {
        it is DrawOp.Icon || it is DrawOp.Line && it.role == ColourRole.Name ||
            it is DrawOp.Glyph && it.role == ColourRole.Text ||
            it is DrawOp.Box && it.role == ColourRole.Text
    }

    /** So it does in a field of one value, whose average stands beside the bar of its zones. */
    @Test
    fun anAverageBesideItsBarKeepsItsPlaceToo() {
        val bar = ZoneBar(ZoneKind.POWER, 7, ZoneSpot(3, 4), ZoneSpot(2, 6))
        val average = Second.Text("128", IconIds.AC_AVG_TIPS_BOLT, live = true)
        var drawn = 0
        inEveryCell { where, plan ->
            fun of(main: MainText) =
                plan(values(main, average, "000").copy(bar = bar, widest = "0000"))
            val most = of(number("245"))
            for (main in listOf(number("0"), number("88"), MainText.Dashes)) {
                val less = of(main)
                if (most.fit.second == 0 || less.fit.second == 0) continue
                assertEquals("$where $main", second(most), second(less))
                drawn++
            }
        }
        assertTrue("$drawn", drawn > 0)
    }

    private fun checkRoom(room: String, few: List<String>, full: String) {
        var drawn = 0
        inEveryCell { where, plan ->
            for (value in seconds) {
                val most = plan(values(number(full), value, room))
                if (most.fit.second == 0) continue
                for (main in few.map(::number)) {
                    val less = plan(values(main, value, room))
                    val at = "$where $main $value"
                    assertEquals(at, second(most), second(less))
                    assertEquals(at, most.fit.main, less.fit.main)
                    assertEquals(at, most.fit.second, less.fit.second)
                    drawn++
                }
            }
        }
        assertTrue("$drawn", drawn > 1000)
    }

    @Test
    fun besideNoWattsItStandsWhereItDoesBesideThreeDigits() =
        checkRoom("000", few = listOf("0", "88"), full = "245")

    @Test
    fun besideACadenceOfZeroItStandsWhereItDoesBesideTwoDigits() =
        checkRoom("00", few = listOf("0"), full = "88")

    @Test
    fun besideASpeedOfZeroItStandsWhereItDoesBesideTwoDigitsAndATenth() =
        checkRoom("00.0", few = listOf("0", "3.0"), full = "28.4")

    /** One more digit takes its room when it comes: nothing else changes. */
    @Test
    fun aNumberWiderThanTheRoomIsDrawnAsWithoutIt() = inEveryCell { where, plan ->
        val wider = listOf("104" to "00", "1084" to "000", "104.2" to "00.0")
        for (value in seconds) for ((main, room) in wider) {
            assertEquals(
                "$where $main $value",
                plan(values(number(main), value, room = null)),
                plan(values(number(main), value, room)),
            )
        }
    }

    /** The room costs no field its second value, and a single is drawn as it was. */
    @Test
    fun noSecondValueGoesForTheRoom() = inEveryCell { where, plan ->
        for (main in listOf("0", "88").map(::number)) for (room in listOf("000", "00.0")) {
            for (value in seconds) {
                val without = plan(values(main, value, room = null))
                val with = plan(values(main, value, room))
                assertEquals("$where $main $value", without.fit.second > 0, with.fit.second > 0)
            }
            assertEquals(where, plan(values(main, null, null)), plan(values(main, null, room)))
        }
    }

    /** "--" for the main has the room of its number too. */
    @Test
    fun aMainWithoutANumberHasTheRoom() = inEveryCell { where, plan ->
        for (value in seconds) {
            val number = plan(values(number("245"), value, "000"))
            val probe = NameProbe("88", "198")
            val dashes = values(MainText.Dashes, value, "000").copy(nameProbe = probe)
            if (number.fit.second > 0) {
                assertEquals("$where $value", second(number), second(plan(dashes)))
            }
        }
    }

    /** Header's second value has a line of its own and ends at the same edge beside any main. */
    @Test
    fun headersSecondValueNeverMovesSideways() {
        val styles = Line.entries.flatMap { line ->
            SecondarySize.entries.map {
                baselineStyle.copy(
                    layout = Layout.HEADER, line = line, secondarySize = it.step,
                )
            }
        }
        for (row in CellTableGen.all) for (style in styles) {
            val at = listOf("0", "88", "245", "1084").mapNotNull { main ->
                val content = values(number(main), seconds[1], "000")
                val plan = engine.plan(
                    FieldSpec(engine.cell(row.key), content, style, FieldEnv(cardsOff = false)),
                )
                val places = second(plan).filterIsInstance<DrawOp.Glyph>().map { it.x }
                places.takeIf { it.isNotEmpty() }
            }
            assertTrue("${row.key} $style $at", at.distinct().size <= 1)
        }
    }
}

package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.core.model.withCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bell a field shows for Ring the bell (KE-167): where it stands, that it moves nothing and
 * keeps still, and where there is none.
 */
class TapIconPlaceTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private fun values(main: String, second: Second? = second("21.5")) = FieldContent.Values(
        name = FieldName("SPEED", emptyList()),
        icons = listOf(IconIds.SPEED),
        main = MainText.Text(main, live = true),
        second = second,
    )

    private fun second(text: String) =
        Second.Text(text, IconIds.AC_AVG_TIPS_SPEED, live = true)

    private fun plan(
        content: FieldContent,
        layout: Layout,
        cell: String = "238x126",
        icon: TapIcon? = TapIcon(TapMark.BELL),
        extra: FieldExtra? = null,
    ): FieldPlan = engine.plan(spec(content, layout, cell, icon, extra))

    private fun spec(
        content: FieldContent,
        layout: Layout,
        cell: String = "238x126",
        icon: TapIcon? = TapIcon(TapMark.BELL),
        extra: FieldExtra? = null,
    ) = FieldSpec(
        engine.cell(cell), content, baselineStyle.copy(layout = layout),
        FieldEnv(cardsOff = false, extra = extra), icon,
    )

    private fun bell(plan: FieldPlan): DrawOp.Icon? =
        plan.ops.filterIsInstance<DrawOp.Icon>().singleOrNull { it.id == TapMark.BELL }

    @Test
    fun itStandsInTheFirstIconsColumnInEveryCell() {
        for (layout in Layout.entries) for (cell in CellTableGen.all) {
            val plan = plan(values("28.4"), layout, cell.key)
            val first = plan.ops.first { it is DrawOp.Icon } as DrawOp.Icon
            val bell = checkNotNull(bell(plan)) { "$layout ${cell.key}: no bell" }
            assertEquals("$layout ${cell.key}", first.x, bell.x, 0.0)
            assertEquals("$layout ${cell.key}", first.box, bell.box, 0.0)
            assertEquals(ColourRole.TapIcon(TapIconColour.TEXT), bell.role)
        }
    }

    /** The column is one middle only where the ink is as wide on each side of the box's. */
    @Test
    fun itsInkIsCentredInItsBox() = with(TapMark.ink) {
        assertEquals(ICON_UNITS / 2, (left + right) / 2, 1e-9)
        assertEquals(ICON_UNITS / 2, (top + bottom) / 2, 1e-9)
    }

    @Test
    fun inHeaderItEndsOnTheMainDigitsLineAndInBaselineItStandsOverTheSecondValue() {
        for (cell in CellTableGen.all) {
            val baseline = engine.cell(cell.key).baseline
            val header = checkNotNull(bell(plan(values("28.4"), Layout.HEADER, cell.key)))
            val end = header.y + TapMark.ink.bottom * header.box / ICON_UNITS
            assertEquals(cell.key, baseline.toDouble(), end, 0.51)
            val plan = plan(values("28.4"), Layout.BASELINE, cell.key)
            val under = checkNotNull(bell(plan))
            val second = plan.ops.filterIsInstance<DrawOp.Glyph>()
                .filter { it.role == ColourRole.Secondary }
                .minOf { it.baseline - 0.7 * it.size }
            assertTrue(cell.key, under.y + TapMark.ink.bottom * under.box / ICON_UNITS < second)
        }
    }

    @Test
    fun itMovesNothingAndTheHeaderBandStays() {
        for (layout in Layout.entries) for (cell in CellTableGen.all) {
            val without = plan(values("28.4"), layout, cell.key, icon = null)
            val with = plan(values("28.4"), layout, cell.key)
            assertEquals(without, with.copy(ops = with.ops.dropLast(1)))
        }
    }

    @Test
    fun itKeepsStillWhileTheValuesTick() {
        for (layout in Layout.entries) for (cell in CellTableGen.all) {
            val places = listOf("8.4", "28.4", "11.1", "99.9").flatMap { main ->
                listOf("9.1", "21.5", "11.1").map {
                    bell(plan(values(main, second(it)), layout, cell.key))
                }
            }
            assertEquals("$layout ${cell.key}", 1, places.distinct().size)
        }
    }

    /**
     * Baseline, at every size, weight and font of the second value, over digits as tall as the
     * Karoo's: where the first icon's ink and the second value leave the bell and its clear px
     * room, it is there, whatever the second value is, and beside words in the main's place too.
     * All of a cell have it at one height, so it keeps still when a value goes and comes back.
     */
    @Test
    fun aLargerSecondValueOrALongerMarkMovesItAndTakesItOnlyWithoutRoom() {
        val engine = FieldFixtures.engine(KarooDigits)
        var least = Double.MAX_VALUE
        for (cell in CellTableGen.all) for (style in styles()) for (id in FIRST) {
            val places = MAINS.flatMap { main ->
                SECONDS.map { second ->
                    val content = values("28.4", second).copy(icons = listOf(id), main = main)
                    val spec = spec(content, Layout.BASELINE).copy(
                        cell = engine.cell(cell.key), style = style,
                    )
                    val plan = engine.plan(spec)
                    val room = room(plan)
                    val bell = bell(plan)
                    // A whole px is lost to the grid.
                    if (room >= 1.0) {
                        least = minOf(least, room)
                        assertNotNull("${cell.key} $style ${id.value} $main $second", bell)
                    }
                    bell?.y
                }
            }
            val heights = places.filterNotNull().distinct()
            assertTrue("${cell.key} $style ${id.value} $heights", heights.size <= 1)
        }
        assertTrue("no tight case: $least", least < 2.0)
    }

    private fun styles(): List<FieldStyle> = (-3..3).flatMap { size ->
        listOf(0, 3).flatMap { bold ->
            SecondaryFont.entries.map {
                baselineStyle.copy(secondarySize = size, secondBold = bold, secondaryFont = it)
            }
        }
    }

    /** The px that the first icon and the second value leave over the bell with its clear px. */
    private fun room(plan: FieldPlan): Double {
        val first = plan.ops.first { it is DrawOp.Icon } as DrawOp.Icon
        val scale = first.box / ICON_UNITS
        val icons = first.y + checkNotNull(INK.of(first.id)).bottom * scale
        val second = plan.ops.minOf { op ->
            when {
                op is DrawOp.Box -> op.t
                op is DrawOp.Poly -> op.pts.filterIndexed { i, _ -> i % 2 == 1 }.min()
                op is DrawOp.Glyph && op.role == ColourRole.Secondary -> {
                    val ink = KarooDigits.text(op.face, op.size, op.ch.toString()).ascent
                    val digit = KarooDigits.text(op.face, op.size, "0").ascent
                    op.baseline - (maxOf(ink, digit) + op.stroke / 2) * op.scaleY
                }
                else -> Double.MAX_VALUE
            }
        }
        return second - icons - (TapMark.ink.bottom - TapMark.ink.top) * scale - 2 * CLEAR
    }

    /** Heart rate or Power (KE-206): the value, its average and a bar of the rider's zones. */
    private fun withZones(name: String, now: ZoneSpot? = ZoneSpot(3, 5)) = FieldContent.Values(
        name = FieldName(name, emptyList()),
        icons = listOf(IconIds.BOLT),
        main = if (now == null) MainText.Words("No Sensor") else MainText.Text("245", live = true),
        second = Second.Text("198", IconIds.AC_AVG_TIPS_BOLT, live = true),
        nameProbe = NameProbe("245", "198"),
        widest = "0000",
        bar = ZoneBar(ZoneKind.POWER, 7, now, average = ZoneSpot(2, 5)),
    )

    /**
     * Baseline: the bar stands where the bell stood, so the bell is the third icon of the row, as
     * far from the second as that is from the first, on their line. The name makes room for it: a
     * long one gets smaller, and nothing else is another than without the bell.
     */
    @Test
    fun besideABarOfZonesItIsTheThirdIconOfTheRow() {
        var smaller = 0
        for (cell in CellTableGen.all) for (name in listOf("HR", "3S POWER", "10S POWER")) {
            val at = "${cell.key} $name"
            val plan = plan(withZones(name), Layout.BASELINE, cell.key)
            val (first, second) = plan.ops.filterIsInstance<DrawOp.Icon>()
            val x = second.x + (second.x - first.x)
            val scale = first.box / ICON_UNITS
            fun label(plan: FieldPlan) = plan.ops.first { it is DrawOp.Line } as DrawOp.Line
            val bell = checkNotNull(bell(plan)) { "$at: no bell" }
            assertEquals(at, x, bell.x, 1e-9)
            assertTrue(at, label(plan).x - (x + TapMark.ink.right * scale) >= CLEAR)
            fun middle(icon: DrawOp.Icon, ink: InkBox) =
                icon.y + (ink.top + ink.bottom) / 2 * icon.box / ICON_UNITS
            val own = InkBox(TapMark.ink.top, TapMark.ink.bottom)
            assertEquals(at, middle(first, INK.shapeOf(first.id)!!), middle(bell, own), 1e-9)
            // It keeps still without a number, and it moves nothing but a name in its way.
            val words = plan(withZones(name, now = null), Layout.BASELINE, cell.key)
            assertEquals(at, bell, bell(words))
            val plain = plan(withZones(name), Layout.BASELINE, cell.key, icon = null)
            assertEquals(at, plain.ops - label(plain), plan.ops - bell - label(plan))
            assertTrue(at, label(plan).size <= label(plain).size)
            if (label(plan).size < label(plain).size) smaller++
        }
        assertTrue("no name was in its way", smaller > 0)
    }

    /** Without zones in the profile there is no bar, and in Header the corner is free as ever. */
    @Test
    fun withoutABarUnderTheIconsItStandsWhereItEverStood() {
        val bar = withZones("HR")
        for (cell in CellTableGen.all) {
            val pair = bar.copy(bar = null)
            val under = checkNotNull(bell(plan(pair, Layout.BASELINE, cell.key)))
            val icons = plan(pair, Layout.BASELINE, cell.key).ops.filterIsInstance<DrawOp.Icon>()
            assertEquals(cell.key, icons.first().x, under.x, 0.0)
            assertTrue(cell.key, under.y > icons.first().y + under.box / 2)
            assertEquals(
                cell.key, bell(plan(pair, Layout.HEADER, cell.key)),
                bell(plan(bar, Layout.HEADER, cell.key)),
            )
        }
    }

    /** The colour is the icon's role and moves nothing. */
    @Test
    fun itsColourIsItsRole() {
        for (colour in TapIconColour.entries) {
            val icon = TapIcon(TapMark.BELL, colour)
            val bell = bell(plan(values("28.4"), Layout.HEADER, icon = icon))
            val black = checkNotNull(bell(plan(values("28.4"), Layout.HEADER)))
            assertEquals(black.copy(role = ColourRole.TapIcon(colour)), bell)
        }
    }

    /** A main that fills the cell keeps its size: the bell is what goes. */
    @Test
    fun aWideMainLeavesItOut() {
        val wide = values("88:88:88", second = null)
        assertNull(bell(plan(wide, Layout.HEADER)))
        assertEquals(plan(wide, Layout.HEADER, icon = null), plan(wide, Layout.HEADER))
    }

    @Test
    fun anEmptyBlendAnExampleWithAnExtraAndTheSafePlanHaveNone() {
        val unset = FieldContent.Unset(
            FieldName("BLEND 1", emptyList()), IconIds.DP_GLYPH, "Tap to set up", "Tap",
        )
        val dial = FieldExtra.WindDial(20.0)
        for (layout in Layout.entries) {
            assertNull(bell(plan(unset, layout)))
            assertNull(bell(plan(values("28.4"), layout, extra = dial)))
            assertNull(bell(engine.safePlan(spec(values("28.4"), layout))))
        }
    }

    @Test
    fun onlyATapThatActsOnTheSpotHasAnIconAndOnlyWithItsSwitchOn() {
        val icons = mapOf(
            TapIds.RING_BELL to TapMark.BELL,
            TapIds.SCREENSHOT to TapMark.CAMERA,
            TapIds.RECORD_VIDEO to TapMark.VIDEO,
        )
        assertEquals(TapIds.WITH_ICON, icons.keys)
        for (tap in TapIds.OFFERED) for (colour in TapIconColour.entries) {
            val config = FieldConfig(tap = tap, tapIcon = true, tapIconColour = colour)
            val icon = icons[tap]?.let { TapIcon(it, colour) }
            assertEquals(tap.value, icon, TapMark.of(config))
            assertNull(tap.value, TapMark.of(config.copy(tapIcon = false)))
        }
        val black = FieldConfig(tap = TapIds.RING_BELL, tapIcon = true)
        assertEquals(TapIconColour.TEXT, TapMark.of(black)?.colour)
    }

    /** Every icon of a tap finds its place in every cell, by its own ink (KE-216). */
    @Test
    fun theCameraAndTheCamcorderStandWhereTheBellDoes() {
        for (id in listOf(TapMark.CAMERA, TapMark.VIDEO)) {
            val ink = TapMark.inkOf(id)
            assertEquals(ICON_UNITS / 2, (ink.left + ink.right) / 2, 1e-9)
            assertEquals(ICON_UNITS / 2, (ink.top + ink.bottom) / 2, 1e-9)
            for (layout in Layout.entries) for (cell in CellTableGen.all) {
                val plan = plan(values("28.4"), layout, cell.key, TapIcon(id))
                val first = plan.ops.first { it is DrawOp.Icon } as DrawOp.Icon
                val icon = icons(plan).single { it.id == id }
                val said = "$layout ${cell.key} ${id.value}"
                assertEquals(said, first.x, icon.x, 0.0)
                assertEquals(said, first.box, icon.box, 0.0)
                if (layout == Layout.HEADER) {
                    val end = icon.y + ink.bottom * icon.box / ICON_UNITS
                    assertEquals(said, engine.cell(cell.key).baseline.toDouble(), end, 0.51)
                }
            }
        }
    }

    /** The dot is drawn over the icon in its box, the tick in its place: nothing moves (KE-216). */
    @Test
    fun aSignNeverMovesTheIcon() {
        for (layout in Layout.entries) for (cell in CellTableGen.all) {
            val rest = plan(values("28.4"), layout, cell.key, TapIcon(TapMark.VIDEO))
            val video = icons(rest).last()
            val dot = plan(
                values("28.4"), layout, cell.key, TapIcon(TapMark.VIDEO, sign = TapSign.DOT),
            )
            val red = video.copy(id = TapMark.DOT, role = ColourRole.RecordDot)
            assertEquals(cell.key, rest.copy(ops = rest.ops + red), dot)
            val done = plan(
                values("28.4"), layout, cell.key, TapIcon(TapMark.VIDEO, sign = TapSign.DONE),
            )
            val tick = video.copy(id = TapMark.DONE)
            assertEquals(cell.key, rest.copy(ops = rest.ops.dropLast(1) + tick), done)
            val warned = plan(
                values("28.4"), layout, cell.key, TapIcon(TapMark.VIDEO, sign = TapSign.WARNING),
            )
            val triangle = listOf(
                video.copy(id = TapMark.WARNING, role = ColourRole.Warning),
                video.copy(id = TapMark.WARNING_INK, role = ColourRole.WarningInk),
            )
            assertEquals(cell.key, rest.copy(ops = rest.ops.dropLast(1) + triangle), warned)
        }
    }

    /** Beside a bar of the rider's zones too (KE-206), where the icon is the third of the row. */
    @Test
    fun besideABarOfZonesASignMovesNothingEither() {
        for (cell in CellTableGen.all) for (id in listOf(TapMark.CAMERA, TapMark.VIDEO)) {
            fun plan(sign: TapSign) = plan(
                withZones("3S POWER"), Layout.BASELINE, cell.key, TapIcon(id, sign = sign),
            )
            val rest = plan(TapSign.NONE)
            val icon = icons(rest).last()
            val bell = checkNotNull(bell(plan(withZones("3S POWER"), Layout.BASELINE, cell.key)))
            assertEquals(cell.key, icon.copy(id = TapMark.BELL), bell)
            val red = icon.copy(id = TapMark.DOT, role = ColourRole.RecordDot)
            assertEquals(cell.key, rest.ops + red, plan(TapSign.DOT).ops)
            val tick = icon.copy(id = TapMark.DONE)
            assertEquals(cell.key, rest.ops.dropLast(1) + tick, plan(TapSign.DONE).ops)
        }
    }

    @Test
    fun eachIconHasItsOwnSign() {
        val signs = CaptureSigns(camera = TapSign.DONE, video = TapSign.DOT)
        fun sign(tap: TapId) = TapMark.of(FieldConfig(tap = tap, tapIcon = true), signs)?.sign
        assertEquals(TapSign.DONE, sign(TapIds.SCREENSHOT))
        assertEquals(TapSign.DOT, sign(TapIds.RECORD_VIDEO))
        assertEquals(TapSign.NONE, sign(TapIds.RING_BELL))
        val video = FieldConfig(tap = TapIds.RECORD_VIDEO, tapIcon = true)
        val rate = SpecialConfig(SpecialIds.HEART_RATE).withCard(0) { video }
        assertEquals("a field of one value too", TapSign.DOT, TapMark.of(rate, signs)?.sign)
    }

    private fun icons(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Icon>()

    /** A field of one value has the bell of its first card (KE-206), a Trio has none. */
    @Test
    fun ofTheSpecialtyFieldsOnlyOneOfASingleValueHasTheBell() {
        val bell = FieldConfig(tap = TapIds.RING_BELL, tapIcon = true)
        for (kind in SpecialIds.OFFERED + null) {
            val config = SpecialConfig(kind).withCard(0) { bell }
            val expected = TapMark.of(bell).takeIf { kind != null && kind != SpecialIds.TRIO }
            assertEquals("$kind", expected, TapMark.of(config))
            assertNull("$kind", TapMark.of(SpecialConfig(kind).withCard(1) { bell }))
        }
    }

    /** Characters as tall, as deep and as wide as the Karoo's own. */
    private object KarooDigits : FieldMetrics by FakeMetrics {
        override fun text(face: Face, sizePx: Double, text: String): TextBox =
            FakeMetrics.text(face, sizePx, text).copy(
                advance = text.length * 0.54 * sizePx,
                inkRight = text.length * 0.54 * sizePx,
                ascent = (if (text.any { it in "h/" }) 0.74 else 0.71) * sizePx,
                descent = (if ('/' in text) 0.151 else 0.012) * sizePx,
            )
    }

    private companion object {
        /** The clear px round the bell's ink. */
        const val CLEAR = 3.0

        val INK = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)

        /** A usual first icon, and the two whose marks reach furthest down for their shape. */
        val FIRST = listOf(IconIds.SPEED, IconIds.LS_BADGE_DESCENT, IconIds.LS_LAST_DESCENT)

        val MAINS = listOf(
            MainText.Text("28.4", live = true), MainText.Dashes, MainText.Words("No Sensor"),
        )

        val ZONE = Second.Zone(3, 5, ZoneKind.HR, "Z", IconIds.AC_AVG_TIPS_SPEED, live = true)

        val SECONDS = listOf(
            Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true),
            Second.Text("-9%/h", IconIds.AC_AVG_TIPS_SPEED, live = true),
            ZONE,
            Second.Missing(IconIds.AC_AVG_TIPS_SPEED),
            Second.Missing(IconIds.AC_AVG_TIPS_SPEED, zone = true, chip = ZONE),
        )
    }
}

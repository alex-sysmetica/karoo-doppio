package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.gen.SameProbeSetsGen
import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.GearLadder
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.SafePlan
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.field.layout.WindDial
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the engine does for every layout: the routing, the call check, the icons, the caches. */
class FieldEngineTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val cell = engine.cell("238x126")

    private val style = FieldStyle(
        layout = Layout.BASELINE,
        iconOrder = IconOrder.MAIN_FIRST,
        secondarySize = 0,
        side = Side.LEFT,
        line = Line.BELOW,
        longNames = LongNames.SHORTEN,
        mainSize = MainSize.PER_FIELD,
        zoneMeter = true,
        dataIcons = true,
        markPlace = MarkPlace.PER_CATEGORY,
        lapAvgBar = false,
    )

    private val text = Second.Text("21.5", IconIds.AC_AVG_TIPS_SPEED, live = true)
    private val zone = Second.Zone(3, 5, ZoneKind.HR, "ZONE", IconIds.HR_HEART, live = true)

    private fun values(
        main: MainText = MainText.Text("28.4", live = true),
        second: Second? = text,
        icons: List<IconId> = listOf(IconIds.SPEED),
    ) = FieldContent.Values(FieldName("SPEED", emptyList()), icons, main, second)

    private val unset = FieldContent.Unset(
        FieldName("BLEND 1", emptyList()), IconIds.DP_GLYPH, "Open Doppio to configure it",
        "Open Doppio",
    )

    private fun spec(
        content: FieldContent,
        layout: Layout = Layout.BASELINE,
        mainSize: MainSize = MainSize.PER_FIELD,
        extra: FieldExtra? = null,
    ) = FieldSpec(
        cell,
        content,
        style.copy(layout = layout, mainSize = mainSize),
        FieldEnv(cardsOff = false, extra = extra),
    )

    // The name's colour.

    /** The roles of a plan's label lines: the name's, and words in the main's place. */
    private fun labelRoles(plan: FieldPlan): List<ColourRole> =
        plan.ops.filterIsInstance<DrawOp.Line>().filter { it.face == Face.LABEL }.map { it.role }

    /**
     * A pair's name is [ColourRole.Name] in every layout, so Main name and icon reaches it; a
     * single's name, and words in the main's place, stay [ColourRole.Text].
     */
    @Test
    fun aPairsNameIsNameAndASinglesNameIsText() {
        val words = MainText.Words("No GPS Signal")
        for (layout in Layout.entries) {
            for (mainSize in MainSize.entries) {
                val pair = labelRoles(engine.plan(spec(values(), layout, mainSize)))
                assertEquals("$layout $mainSize pair", setOf(ColourRole.Name), pair.toSet())
                val single = engine.plan(spec(values(second = null), layout, mainSize))
                val roles = labelRoles(single).toSet()
                assertEquals("$layout $mainSize single", setOf(ColourRole.Text), roles)
            }
            val withWords = labelRoles(engine.plan(spec(values(main = words), layout)))
            assertEquals("$layout words", ColourRole.Text, withWords.last())
            assertEquals("$layout words", setOf(ColourRole.Name), withWords.dropLast(1).toSet())
            val dial = engine.plan(spec(values(), layout, extra = FieldExtra.WindDial(90.0)))
            assertEquals("$layout dial", setOf(ColourRole.Name), labelRoles(dial).toSet())
            val safe = labelRoles(engine.safePlan(spec(values(), layout)))
            assertEquals("$layout safe plan", setOf(ColourRole.Name), safe.toSet())
        }
    }

    // The routing.

    private fun route(
        content: FieldContent,
        layout: Layout,
        mainSize: MainSize = MainSize.PER_FIELD,
        extra: FieldExtra? = null,
    ): FieldLayout = engine.layoutFor(spec(content, layout, mainSize, extra))

    @Test
    fun aPairGoesToItsStyle() {
        for (second in listOf(text, zone, Second.Missing(null), Second.Held(text))) {
            for (main in listOf(MainText.Text("28.4", true), MainText.Dashes)) {
                assertSame(BaselineLayout, route(values(main, second), Layout.BASELINE))
                assertSame(HeaderLayout, route(values(main, second), Layout.HEADER))
            }
        }
    }

    @Test
    fun aSingleIsTheSameInBothStyles() {
        val single = values(second = null)
        for (layout in Layout.entries) {
            for (size in MainSize.entries) {
                assertSame("$layout $size", SingleLayout, route(single, layout, size))
            }
        }
    }

    @Test
    fun wordsKeepALiveSecondInHeaderOnly() {
        val words = MainText.Words("Searching...")
        for (second in listOf(text, zone)) {
            assertSame(HeaderLayout, route(values(words, second), Layout.HEADER))
            assertSame(EmptyLayout, route(values(words, second), Layout.BASELINE))
        }
        for (second in listOf(null, Second.Missing(null), Second.Held(text))) {
            for (layout in Layout.entries) {
                assertSame(EmptyLayout, route(values(words, second), layout, MainSize.SAME))
            }
        }
        for (layout in Layout.entries) assertSame(EmptyLayout, route(unset, layout))
    }

    @Test
    fun anExtraGoesWithAPairOnly() {
        val dial = FieldExtra.WindDial(200.0)
        val ladder = FieldExtra.GearLadder(cogs = 12, current = 3, mainPx = 60)
        for (layout in Layout.entries) {
            for (second in listOf(text, Second.Missing(null), Second.Held(text))) {
                assertSame(WindDial, route(values(second = second), layout, extra = dial))
                assertSame(GearLadder, route(values(second = second), layout, extra = ladder))
            }
            assertSame(SingleLayout, route(values(second = null), layout, extra = dial))
            assertSame(EmptyLayout, route(unset, layout, extra = dial))
            val words = values(MainText.Words("No Route"), Second.Missing(null))
            assertSame(EmptyLayout, route(words, layout, extra = ladder))
        }
        // The layout object of such a field does not even see the extra.
        val single = spec(values(second = null), extra = dial)
        assertEquals(null, engine.placed(single, SingleLayout).env.extra)
        assertEquals(dial, engine.placed(spec(values(), extra = dial), WindDial).env.extra)
        val words = values(MainText.Words("No Route"), second = null)
        assertEquals(engine.plan(spec(words)), engine.plan(spec(words, extra = dial)))
    }

    // Header has no Same for all.

    /**
     * Every layout object of a Header field gets it at Per field, and the rest of the style as it
     * is. The wind dial and the gear ladder keep the style's Main size: their pair is a Baseline
     * pair in every style. A Baseline field keeps it everywhere.
     */
    @Test
    fun aHeaderFieldIsPlacedAtPerField() {
        val dial = FieldExtra.WindDial(200.0)
        val ladder = FieldExtra.GearLadder(cogs = 12, current = 3, mainPx = 60)
        val headers = listOf(HeaderLayout, SingleLayout, EmptyLayout, SafePlan)
        for (size in MainSize.entries) {
            val header = spec(values(), Layout.HEADER, size)
            val perField = header.style.copy(mainSize = MainSize.PER_FIELD)
            for (layout in headers) {
                assertEquals("$layout $size", perField, engine.placed(header, layout).style)
            }
            val withDial = spec(values(), Layout.HEADER, size, dial)
            assertEquals("dial $size", withDial.style, engine.placed(withDial, WindDial).style)
            val withLadder = spec(values(), Layout.HEADER, size, ladder)
            val ladderStyle = engine.placed(withLadder, GearLadder).style
            assertEquals("ladder $size", withLadder.style, ladderStyle)
            val baseline = spec(values(), Layout.BASELINE, size)
            for (layout in headers + BaselineLayout + WindDial + GearLadder) {
                assertEquals("$layout $size", baseline.style, engine.placed(baseline, layout).style)
            }
        }
    }

    /** Only Baseline has one main size per cell. */
    @Test
    fun theOneMainSizeOfACellIsBaselinesOnly() {
        val env = FieldEnv(cardsOff = false)
        for (size in MainSize.entries) {
            val header = style.copy(layout = Layout.HEADER, mainSize = size)
            assertThrows(IllegalArgumentException::class.java) {
                engine.sameMainSize(cell, header, env)
            }
            assertThrows(IllegalArgumentException::class.java) {
                engine.warm(listOf(cell), header, env)
            }
        }
        val same = style.copy(mainSize = MainSize.SAME)
        assertTrue(engine.sameMainSize(cell, same, env) > 0)
        engine.warm(listOf(cell), same, env)
    }

    // The call check.

    private fun checked(check: () -> Unit, metrics: FieldMetrics = FakeMetrics) = FieldEngine(
        FieldTokensGen, CellTableGen, IconInkGen, IconChoicesGen, SameProbeSetsGen, metrics, check,
    )

    @Test
    fun everyPublicCallRunsTheCheckFirst() {
        var checks = 0
        val engine = checked({ checks++ })
        val calls = listOf<() -> Any?>(
            { engine.cell("238x126") },
            { engine.cell(ResolvedCell(cell.m, exact = false, note = "view=238x126")) },
            { engine.plan(spec(unset)) },
            { engine.safePlan(spec(unset)) },
            { engine.sameMainSize(cell, style, FieldEnv(false)) },
            { engine.warm(listOf(cell), style, FieldEnv(false)) },
            { engine.zoneChip(zone, 25, true) },
            { engine.nameLines(cell, FieldName("SPEED", emptyList()), 1, LongNames.WRAP) },
            { engine.labelWidth("SPEED", 20.0) },
        )
        calls.forEachIndexed { i, call ->
            // A stub's call still checks, and leaves the engine free for the next one.
            try {
                call()
            } catch (_: NotImplementedError) {
            }
            assertEquals("call $i", i + 1, checks)
        }
    }

    @Test
    fun aFailedCheckStopsTheCall() {
        val engine = checked({ throw IllegalStateException("wrong thread") })
        val e = assertThrows(IllegalStateException::class.java) { engine.labelWidth("A", 20.0) }
        assertEquals("wrong thread", e.message)
    }

    @Test
    fun aCallDuringAnotherCallThrows() {
        lateinit var engine: FieldEngine
        var inner: Throwable? = null
        // Metrics that call the engine while it measures, as another thread would.
        val nested = object : FieldMetrics by FakeMetrics {
            override fun text(face: Face, sizePx: Double, text: String): TextBox {
                if (inner == null) {
                    inner = runCatching { engine.labelWidth("B", 10.0) }.exceptionOrNull()
                }
                return FakeMetrics.text(face, sizePx, text)
            }
        }
        engine = checked({}, nested)
        engine.labelWidth("A", 20.0)
        assertTrue("$inner", inner is IllegalStateException)
        assertEquals("FieldEngine: overlapping calls", inner?.message)
        // The call that was stopped did not free the engine, and the outer one did.
        assertEquals(10.0, engine.labelWidth("A", 20.0), 0.0)
    }

    @Test
    fun aCallThatThrowsFreesTheEngine() {
        val engine = checked({})
        assertThrows(IllegalArgumentException::class.java) { engine.cell("1x1") }
        assertEquals("238x126", engine.cell("238x126").m.key)
    }

    // The cells.

    @Test
    fun anUnknownCellKeyThrows() {
        assertThrows(IllegalArgumentException::class.java) { engine.cell("238x127") }
    }

    @Test
    fun aResolvedCellKeepsItsRowAndItsExactness() {
        val row = cell.m.copy(h = 120, derived = true)
        val resolved = engine.cell(ResolvedCell(row, exact = false, note = "view=238x120"))
        assertEquals(row, resolved.m)
        assertFalse(resolved.exact)
        assertTrue(cell.exact)
        val plan = engine.plan(spec(unset).copy(cell = resolved))
        assertFalse(plan.fit.cellExact)
        assertEquals(120, plan.h)
    }

    // The icons.

    @Test
    fun everyIconIsPlacedByTheStyle() {
        val words = values(MainText.Words("No Sensor"), null, listOf(IconIds.MAX_SPEED))
        fun icon(place: MarkPlace, bar: Boolean, content: FieldContent): IconId {
            val spec = spec(content)
            val styled = spec.copy(style = style.copy(markPlace = place, lapAvgBar = bar))
            return engine.plan(styled).ops.filterIsInstance<DrawOp.Icon>().single().id
        }
        for (place in MarkPlace.entries) {
            val drawing = IconChoicesGen.place(IconIds.MAX_SPEED, place, false)
            assertNotEquals(IconIds.MAX_SPEED, drawing)
            assertEquals(drawing, icon(place, false, words))
        }
        val lap = words.copy(icons = listOf(IconIds.LAP_AVG_SPEED))
        assertEquals(IconIds.LS_BADGE_SPEED, icon(MarkPlace.TOP, false, lap))
        assertEquals(IconIds.LS_BADGE_AVG_SPEED, icon(MarkPlace.TOP, true, lap))
        assertEquals(IconIds.DP_GLYPH, icon(MarkPlace.TOP, true, unset))
    }

    /** The second value's icon too, whatever state the value is in. */
    @Test
    fun theSecondsIconIsPlacedByTheStyle() {
        fun placed(second: Second): Second? {
            val barOn = spec(values(second = second))
                .let { it.copy(style = it.style.copy(lapAvgBar = true)) }
            return (engine.placed(barOn, HeaderLayout).content as FieldContent.Values).second
        }
        val lap = IconIds.LAP_AVG_SPEED
        val drawing = IconIds.LS_BADGE_AVG_SPEED
        assertEquals(text.copy(icon = drawing), placed(text.copy(icon = lap)))
        assertEquals(zone.copy(icon = drawing), placed(zone.copy(icon = lap)))
        assertEquals(Second.Missing(drawing), placed(Second.Missing(lap)))
        assertEquals(
            Second.Held(text.copy(icon = drawing)), placed(Second.Held(text.copy(icon = lap))),
        )
        assertEquals(Second.Missing(null), placed(Second.Missing(null)))
    }

    /** The probe sets of Same for all hold drawings too: each has ink under every setting. */
    @Test
    fun everyProbeSetIsPlacedByTheStyle() {
        for (place in MarkPlace.entries) for (bar in listOf(false, true)) {
            val sets = engine.envFor(style.copy(markPlace = place, lapAvgBar = bar)).probes.sets
            assertEquals(SameProbeSetsGen.sets.size, sets.size)
            val ids = sets.flatMap { it.mainIcons + listOfNotNull(it.secondIcon) }.toSet()
            assertEquals(emptyList<IconId>(), ids.filter { IconInkGen.of(it) == null })
            assertTrue(IconChoicesGen.place(IconIds.MAX_SPEED, place, bar) in ids)
            assertTrue(IconChoicesGen.place(IconIds.LAP_AVG_SPEED, place, bar) in ids)
        }
    }

    // The header band.

    /**
     * The band takes the ink of the name below its baseline too: a Japanese or Cyrillic name
     * reaches lower than Latin capitals. The words in the main's place are no header.
     */
    @Test
    fun aNameWithoutIconsSetsTheBandByItsInk() {
        val plan = engine.plan(spec(values(MainText.Words("No Route"), null, emptyList())))
        val (name, words) = plan.ops.map { it as DrawOp.Line }
        // The fake font: capitals 0.7 of the size up, ink 0.1 of it down. 21 + 20.3 + 2.9.
        assertEquals(41.3, name.baseline, Diff.PX)
        assertEquals(45, plan.headerBandPx)
        assertTrue(words.baseline > plan.headerBandPx)
    }

    /** The unset tile is never split, whatever its ops are. */
    @Test
    fun theUnsetTileHasNoBand() = assertEquals(0, engine.plan(spec(unset)).headerBandPx)

    // The label's width.

    @Test
    fun labelWidthIsTheLabelsAdvance() {
        assertEquals(50.0, engine.labelWidth("SPEED", 20.0), 0.0)
        val recorded = FieldFixtures.engine()
        val box = FieldFixtures.metrics().text(Face.LABEL, 29.0, "SPEED")
        assertEquals(box.advance, recorded.labelWidth("SPEED", 29.0), 0.0)
    }

    // The fit key and the cache.

    private val le = FieldFixtures.layoutEnv(FakeMetrics)

    private fun key(
        main: String,
        second: String?,
        spec: FieldSpec = spec(values()),
        icon: IconId? = null,
        zone: Second.Zone? = null,
    ): FitKey<String> {
        val values = spec.content as FieldContent.Values
        return FitKey.of(le, BaselineLayout, spec, values, main, second, icon, zone)
    }

    @Test
    fun aTickThatKeepsBothShapesKeepsTheFit() {
        assertEquals(key("28.4", "21.5"), key("19.0", "12.8"))
        assertNotEquals(key("28.4", "21.5"), key("128.4", "21.5"))
        assertNotEquals(key("28.4", "21.5"), key("28.4", null))
        assertNotEquals(key("28.4", "21.5"), key("28.4", "21:5"))
    }

    /** One shape, but 9.4 shortens to 9 and 9.6 to 10. */
    @Test
    fun theShapeOfTheShortTextCountsToo() {
        assertNotEquals(key("142", "9.4"), key("142", "9.6"))
        assertEquals(key("142", "9.6"), key("142", "9.7"))
    }

    @Test
    fun theWholeSurroundingsAreInTheKey() {
        val base = spec(values())
        val keys = listOf(
            base,
            base.copy(env = FieldEnv(cardsOff = true)),
            base.copy(env = FieldEnv(false, extra = FieldExtra.WindDial(20.0))),
            base.copy(env = FieldEnv(false, align = Align.LEFT)),
            base.copy(style = style.copy(zoneMeter = false)),
            base.copy(cell = engine.cell("238x126L")),
            base.copy(cell = engine.cell(ResolvedCell(cell.m, false, null))),
            base.copy(content = values(icons = listOf(IconIds.BOLT))),
            base.copy(content = values().copy(name = FieldName("HR", emptyList()))),
        ).map { key("142", "21.5", it) } + key("142", "21.5", icon = IconIds.BOLT) +
            key("142", "21.5", zone = zone) + key("142", "21.5", zone = zone.copy(of = 7))
        assertEquals(keys.size, keys.toSet().size)
    }

    /** That layout reads how far the live text reaches below its line. */
    @Test
    fun onlyHeaderAboveTheNameKeysTheLiveSecondText() {
        fun above(layout: Layout, line: Line) = spec(values()).let {
            it.copy(style = style.copy(layout = layout, line = line))
        }
        val live = above(Layout.HEADER, Line.ABOVE)
        assertNotEquals(key("142", "21.5", live), key("142", "21.4", live))
        // Under names on two lines Header never puts the second line above the name.
        val wrapped = live.copy(style = live.style.copy(longNames = LongNames.WRAP))
        val others = listOf(
            above(Layout.HEADER, Line.BELOW), above(Layout.BASELINE, Line.ABOVE), wrapped,
        )
        for (other in others) {
            assertEquals(key("142", "21.4", other), key("142", "21.3", other))
        }
    }

    /** Two fonts never share a fit. */
    @Test
    fun theFontIsInTheKey() {
        val other = FieldFixtures.layoutEnv(
            object : FieldMetrics by FakeMetrics {
                override val id: String = "fake/other"
            },
        )
        val spec = spec(values())
        fun key(le: LayoutEnv): FitKey<String> =
            FitKey.of(le, BaselineLayout, spec, values(), "142", "21.5")
        assertEquals(key(le), key(FieldFixtures.layoutEnv(FakeMetrics)))
        assertNotEquals(key(le), key(other))
    }

    private data class Size(override val metricsId: String, val n: Int) : CacheKey<Int>

    @Test
    fun theCacheMakesAValueOnceAndKeepsTheOnesOfTwoFontsApart() {
        val cache = EngineCache()
        var made = 0
        repeat(3) { assertEquals(7, cache.of(Size("a", 1)) { made++; 7 }) }
        assertEquals(8, cache.of(Size("b", 1)) { made++; 8 })
        assertEquals(2, made)
    }

    @Test
    fun theCacheForgetsTheFitUsedLongestAgoAndNothingElse() {
        val cache = EngineCache(maxFits = 2)
        cache.of(Size("a", 1)) { 1 }
        val fits = listOf("1", "11", "111").map { key(it, null) }
        cache.of(fits[0]) { "first" }
        cache.of(fits[1]) { "second" }
        cache.of(fits[0]) { error("kept") }
        cache.of(fits[2]) { "third" }
        assertEquals("first", cache.of(fits[0]) { error("kept") })
        assertEquals("again", cache.of(fits[1]) { "again" })
        assertEquals(1, cache.of(Size("a", 1)) { error("kept") })
    }

    @Test
    fun whatThrowsIsNotKept() {
        val cache = EngineCache()
        assertThrows(NotImplementedError::class.java) { cache.of(Size("a", 1)) { TODO() } }
        assertEquals(5, cache.of(Size("a", 1)) { 5 })
    }
}

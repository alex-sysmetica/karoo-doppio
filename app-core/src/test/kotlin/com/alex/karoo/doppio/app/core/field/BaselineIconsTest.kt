package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.GearLadder
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.field.layout.WindDial
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.BaselineIconIds
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Baseline's own icon set (KE-145): Baseline draws a marked icon with its Baseline twin, whose
 * marks stand above and below the shape, each in one place; the lap average bar as the style says.
 * So does the pair beside a wind dial or a gear ladder in either style. A mark
 * moves neither its icon nor the name, and stays in every cell.
 */
class BaselineIconsTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private val style = FieldStyle(
        layout = Layout.BASELINE,
        iconOrder = IconOrder.MAIN_FIRST,
        secondarySize = 0,
        line = Line.BELOW,
        longNames = LongNames.SHORTEN,
        mainSize = MainSize.PER_FIELD,
        zoneBar = false,
        dataIcons = true,
        lapAvgBar = true,
    )

    private fun values(icon: IconId, second: IconId? = null) = FieldContent.Values(
        FieldName("SPEED", emptyList()), listOf(icon), MainText.Text("48.2", live = true),
        second?.let { Second.Text("31.5", it, live = true) },
    )

    private fun spec(content: FieldContent, s: FieldStyle = style, key: String = "236x125") =
        FieldSpec(engine.cell(key), content, s, FieldEnv(cardsOff = false))

    private fun placed(
        icon: IconId,
        s: FieldStyle = style,
        layout: FieldLayout = SingleLayout,
    ): IconId = (engine.placed(spec(values(icon), s), layout).content as FieldContent.Values)
        .icons.single()

    @Test
    fun baselineDrawsAMarkedIconWithItsTwin() {
        assertEquals(BaselineIconIds.SP_TR_MAX_SPEED, placed(IconIds.MAX_SPEED))
        assertEquals(BaselineIconIds.NV_TSUN_ARR_TR, placed(IconIds.TIME_TO_SUNSET))
    }

    @Test
    fun theLapAverageBarFollowsTheStyle() {
        val off = style.copy(lapAvgBar = false)
        assertEquals(BaselineIconIds.LS_BADGE_AVG_SPEED, placed(IconIds.LAP_AVG_SPEED))
        assertEquals(BaselineIconIds.LS_BADGE_SPEED, placed(IconIds.LAP_AVG_SPEED, off))
    }

    @Test
    fun aDrawingWithoutMarksIsDrawnAsItIs() {
        assertEquals(IconIds.SPEED, placed(IconIds.SPEED))
        assertEquals(IconIds.CD_CRANK, placed(IconIds.CD_CRANK))
        assertNull(BaselineIconsGen.of(IconIds.SPEED))
    }

    /** The second value's icon too, in a pair of each style's dial and ladder as well. */
    @Test
    fun thePairBesideADialOrALadderIsABaselinePairInBothStyles() {
        val content = values(IconIds.MAX_SPEED, IconIds.LAP_AVG_SPEED)
        for (layout in listOf(WindDial, GearLadder, BaselineLayout)) {
            for (look in Layout.entries) for (bar in listOf(false, true)) {
                if (layout === BaselineLayout && look == Layout.HEADER) continue
                val s = style.copy(layout = look, lapAvgBar = bar)
                val got = engine.placed(spec(content, s), layout).content as FieldContent.Values
                val lap =
                    if (bar) BaselineIconIds.LS_BADGE_AVG_SPEED else BaselineIconIds.LS_BADGE_SPEED
                assertEquals(BaselineIconIds.SP_TR_MAX_SPEED, got.icons.single())
                assertEquals(lap, (got.second as Second.Text).icon)
            }
        }
    }

    /** The twins of both legends are of the same drawings; every value's mark has one. */
    @Test
    fun everyMarkedDrawingAFieldCanShowHasATwinInBothLegends() {
        assertEquals(62, MARKED.size)
        assertEquals(MARKED + ZONES.values, BaselineIconsGen.all.map { it.id })
        val today = IconIds::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { field ->
                field.isAccessible = true
                IconId(field.get(null) as String)
            }
        assertTrue("${today.size}", today.size >= 87)
        for (id in today) {
            val baseline = BaselineIconsGen.of(id)
            assertEquals(id.value, HeaderIconsGen.of(id) != null, baseline != null)
            if (baseline != null) assertEquals("baseline_${id.value}", baseline.id.value)
        }
        for (row in ValueTableGen.rows) for (id in row.icons + listOfNotNull(row.secondIcon)) {
            for (bar in listOf(false, true)) {
                val drawing = IconChoicesGen.place(id, bar)
                val plain = IconInkGen.of(drawing) != null
                assertEquals(id.value, !plain, BaselineIconsGen.of(drawing) != null)
            }
        }
        val ids = BaselineIconsGen.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.none { id -> HeaderIconsGen.all.any { it.id == id } || id in today })
    }

    /** The bars, the arrows and the checks each start on one line, and the badges stand on one. */
    @Test
    fun everyKindOfMarkHasOnePlace() {
        val tops = BaselineIconsGen.all.groupingBy { it.ink.top }.eachCount()
        assertEquals("the bars", 15, tops[-4.75])
        assertEquals("the arrows", 22, tops[-1.629])
        assertEquals("the checks", 9, tops[-2.616])
        assertTrue(BaselineIconsGen.all.all { it.ink.top >= -4.75 && it.ink.bottom <= 40.003 })
        val badges = BaselineIconsGen.all.filter {
            it.id.value.startsWith("baseline_ls_") || it.id.value.startsWith("baseline_tp_badge_")
        }
        val distances = badges.filter { "distance" in it.id.value }
        assertEquals(listOf(35.89, 35.89), distances.map { it.ink.bottom })
        assertTrue((badges - distances.toSet()).all { it.ink.bottom == 40.0 })
        val climb = checkNotNull(BaselineIconsGen.of(IconIds.CL_BADGE_AVG_SPEED))
        assertEquals("the climb's mountain, as far from the ring", 39.0, climb.ink.bottom, 0.0)
        val zones = ZONES.keys.map { checkNotNull(BaselineIconsGen.zone(it)) }
        assertTrue("the bars of the zones", zones.all { it.ink.bottom == 40.0 })
    }

    /**
     * The ink table answers the twins, with the shape Header's twin of the same icon has, by which
     * an icon is placed, and gives them no width: the box stays square.
     */
    @Test
    fun aTwinHasTheShapeOfHeadersTwinAndIsAsWideAsItsSquare() {
        val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        for (icon in BaselineIconsGen.all) {
            assertEquals(icon.ink, ink.of(icon.id))
            assertEquals(icon.shape, ink.shapeOf(icon.id))
            val drawing = IconId(icon.id.value.removePrefix("baseline_"))
            val zone = ZONES.entries.firstOrNull { it.value == icon.id }?.key
            val header = zone?.let(HeaderIconsGen::zone) ?: HeaderIconsGen.of(drawing)
            assertEquals(drawing.value, header?.shape, icon.shape)
            assertNull(icon.id.value, ink.widthOf(icon.id))
        }
        assertEquals(
            HeaderIconsGen.all.single { it.id == HeaderIconIds.ZONE_HEART }.ink,
            ink.of(HeaderIconIds.ZONE_HEART),
        )
    }

    /**
     * In every cell a marked icon stands exactly where its plain icon does, and the name beside
     * it starts and ends where it did: a mark is only drawn round them.
     */
    @Test
    fun aMarkMovesNeitherTheIconNorTheName() {
        var checked = 0
        for (row in CellTableGen.all) for ((plain, marked) in SHAPES) {
            val home = engine.plan(spec(values(plain, plain), key = row.key))
            for (id in marked) {
                val plan = engine.plan(spec(values(id, id), key = row.key))
                val twin = checkNotNull(BaselineIconsGen.of(id)) { id.value }.id
                val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
                assertEquals(listOf(twin, twin), icons.map { it.id })
                assertEquals("${row.key} ${id.value}", unnamed(home), unnamed(plan))
                checked++
            }
        }
        assertEquals(CellTableGen.all.size * MARKED.size, checked)
    }

    /**
     * A zone's icon stands where the plain icon of its value would, in every cell, and moves
     * neither the name, the main value nor the chip; its bars leave no cell.
     */
    @Test
    fun aZonesIconMovesNothingAndLeavesNoCell() {
        val plain = object : BaselineIcons by BaselineIconsGen {
            override fun zone(icon: IconId): BaselineIcon? = null
        }
        val without = FieldFixtures.engine(FakeMetrics, baselineIcons = plain)
        val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        var drawn = 0
        for (row in CellTableGen.all) for ((icon, twin) in ZONES) {
            val live = Second.Zone(3, 5, ZoneKind.HR, "ZONE", icon, live = true)
            for (z in listOf(live, Second.Missing(icon, zone = true))) {
                val content = values(IconIds.SPEED).copy(second = z)
                val plan = engine.plan(spec(content, key = row.key))
                val home = without.plan(spec(content, key = row.key))
                assertEquals(row.key, unnamed(home), unnamed(plan))
                val icons = plan.ops.filterIsInstance<DrawOp.Icon>()
                // A chip without room goes with its icon, as it does with the plain one.
                if (icons.size == 1) continue
                val op = icons.single { it.id == twin }
                val k = op.box / 38.0
                val where = "${row.key} ${twin.value}"
                assertTrue(where, op.y + checkNotNull(ink.of(twin)).bottom * k <= row.h)
                assertTrue(where, op.x + RIGHT * k <= row.w)
                drawn++
            }
        }
        assertTrue("$drawn", drawn > CellTableGen.all.size * ZONES.size)
    }

    private fun unnamed(plan: FieldPlan): List<DrawOp> =
        plan.ops.map { if (it is DrawOp.Icon) it.copy(id = IconIds.SPEED) else it }

    /**
     * Every drawing as the main and as the second icon keeps its ink 2 px or more from the top of
     * every cell, and inside it. The least room is above the lap average elevation's bar in the
     * full-width cells with a 36 px box: the mountain stands lowest in its box, so it is lifted
     * the most to stand on the name. There the 2 px of [SecondaryRules.baselineIconDrop] make it.
     */
    @Test
    fun noMarkLeavesAnyCell() {
        val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)
        val room = mutableMapOf<String, Double>()
        for (row in CellTableGen.all) for (id in MARKED) {
            val drawing = IconId(id.value.removePrefix("baseline_"))
            val plan = engine.plan(spec(values(drawing, drawing), key = row.key))
            for (op in plan.ops.filterIsInstance<DrawOp.Icon>()) {
                val box = checkNotNull(ink.of(op.id))
                val k = op.box / 38.0
                val where = "${row.key} ${id.value}"
                room.merge(where, op.y + box.top * k, ::minOf)
                assertTrue(where, op.y + box.top * k >= 2.0)
                assertTrue(where, op.y + box.bottom * k <= row.h)
                assertTrue(where, op.x + RIGHT * k <= row.w)
            }
        }
        val least = room.minBy { it.value }
        assertTrue(least.key, least.key.endsWith("ls_badge_avg_elev"))
        assertEquals(2.14, least.value, 0.01)
        assertEquals(2.42, room.getValue("478x168 baseline_ac_avg_tips_heart"), 0.01)
    }

    /**
     * Every Baseline icon stands 2 px under the name's centre where the header has one line,
     * plain or marked, and on it where it has two; so does a single, words and the unset tile's
     * glyph. A Header style's icons stay on the centre, but the pair beside a dial or a ladder,
     * which is a Baseline pair.
     */
    @Test
    fun baselinesIconsStandLowerWhereTheHeaderHasOneLine() {
        val onName = object : SecondaryRules by SecondaryRules.CURRENT {
            override val baselineIconDrop: Double = 0.0
        }
        val words = values(IconIds.MAX_SPEED).copy(main = MainText.Words("No Sensor"))
        val tile = FieldName("DOPPIO", emptyList())
        val unset = FieldContent.Unset(tile, IconIds.DP_GLYPH, "Pick", "Pick")
        val pair = values(IconIds.HR_HEART, IconIds.AC_AVG_TIPS_HEART)
        val cases = listOf(values(IconIds.SPEED), pair, words, unset)
        val dial = FieldExtra.WindDial(40.0)
        fun ys(plan: FieldPlan) = plan.ops.filterIsInstance<DrawOp.Icon>().map { it.y }
        for (row in CellTableGen.all) for (look in Layout.entries) {
            val s = style.copy(layout = look)
            val low = if (look == Layout.BASELINE && row.labelLines < 2) 2.0 else 0.0
            for (content in cases) {
                val here = spec(content, s, row.key)
                val on = spec(content, s.copy(secondaryRules = onName), row.key)
                val by = "${row.key} $look $content"
                assertMoved(by, low, ys(engine.plan(on)), ys(engine.plan(here)))
                assertMoved(by, low, ys(engine.safePlan(on)), ys(engine.safePlan(here)))
            }
            val env = FieldEnv(cardsOff = false, extra = dial)
            val beside = if (row.labelLines < 2) 2.0 else 0.0
            val here = spec(pair, s, row.key).copy(env = env)
            val on = spec(pair, s.copy(secondaryRules = onName), row.key).copy(env = env)
            assertMoved("${row.key} $look dial", beside, ys(engine.plan(on)), ys(engine.plan(here)))
        }
    }

    private fun assertMoved(where: String, by: Double, from: List<Double>, to: List<Double>) {
        assertTrue(where, from.isNotEmpty())
        assertEquals(where, from.size, to.size)
        from.zip(to).forEach { (a, b) -> assertEquals(where, a + by, b, 1e-9) }
    }

    private companion object {
        /** The right edge of the marks, in units (`BaselineIconPathsGenTest`). */
        const val RIGHT = 41.121

        /** The icon each zone's value names, and its twin in Baseline. */
        val ZONES = mapOf(
            IconIds.HR_HEART to BaselineIconIds.ZONE_HEART,
            IconIds.BOLT to BaselineIconIds.ZONE_BOLT,
        )

        /** The twins of the drawings with marks: every one but the zones'. */
        val MARKED: List<IconId> = BaselineIconsGen.all.map { it.id } - ZONES.values.toSet()

        /** Each plain shape with the drawings that mark it; one without a plain icon is its own. */
        val SHAPES: Map<IconId, List<IconId>> = MARKED
            .map { IconId(it.value.removePrefix("baseline_")) }
            .groupBy { id ->
                PLAIN.entries.firstOrNull { (end, _) -> id.value.endsWith(end) }?.value ?: id
            }

        private val PLAIN: Map<String, IconId>
            get() = mapOf(
                "_speed" to IconIds.SPEED,
                "_bolt" to IconIds.BOLT,
                "_heart" to IconIds.HR_HEART,
                "_cadence" to IconIds.CD_CRANK,
                "_elev" to IconIds.SG_ELEV_SEA,
                "_distance" to IconIds.NV_DISTANCE,
                "_wkg_weight" to IconIds.SG_WKG,
                "_vam" to IconIds.CL_VAM_NEEDLE,
                "_timer" to IconIds.TIMER,
                "_ascent" to IconIds.LS_ASCENT,
            )
    }
}

package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.FieldFixtures.spec
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * A mark never moves the main icons up in Header: with the rider's rules, a main icon sits where
 * it sits beside the plain icon, or lower, whether the mark is on a main icon or on the second
 * value's. What the second row does is printed, not yet ruled. Every recorded Header pair of
 * `plans.jsonl.gz` is planned with the plain icon and with each of its marked icons, in the main
 * row and in the second row, over [FakeMetrics].
 *
 * The other Header icon rules below the name, each against the rider's rules with that one rule
 * turned off: the main icons stay on the name whatever the second icon
 * ([SecondaryRules.mainIconsStay]), the second icon below the name sits up to
 * [SecondaryRules.secondIconDrop] lower and never moves the main icons, and a zone chip's icon is
 * placed on its row ([SecondaryRules.chipIconOnRow]) without moving the main icons.
 */
class MarkPlacementTest {
    @Test
    fun aMarkOnTheMainIconNeverMovesItUp() = check(Row.MAIN)

    @Test
    fun aMarkOnTheSecondIconNeverMovesTheMainIconsUp() = check(Row.SECOND)

    @Test
    fun theMainIconsStayOnTheNameWhateverTheSecondIcon() {
        var checked = 0
        val moved = mutableListOf<String>()
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine(FakeMetrics)
            // Above the name, the name and its icons sit under the second row by design.
            pairs(gz).map { it.copy(style = it.style.rider()) }
                .filter { it.style.line == Line.BELOW }
                .forEach { case ->
                    val home = mainY(engine.plan(case.with(Row.SECOND, IconIds.SPEED).spec(engine)))
                    for (second in SECONDS) {
                        val plan = engine.plan(case.with(Row.SECOND, second).spec(engine))
                        checked++
                        val dy = mainY(plan) - home
                        if (abs(dy) > EPS) moved += "${case.id} ${second.value} $dy"
                    }
                }
        }
        assertTrue("no recorded Header pair", checked > 0)
        assertEquals("main icons the second icon moved", emptyList<String>(), moved.take(PRINTED))
    }

    @Test
    fun theSecondIconSitsUpToTheDropLowerAndLeavesTheMainIcons() {
        val noDrop = object : SecondaryRules by BY_RULES {
            override val secondIconDrop: Double = 0.0
        }
        val drop = SecondaryRules.CURRENT.secondIconDrop
        var lower = 0
        val wrong = mutableListOf<String>()
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine(FakeMetrics)
            pairs(gz).map { it.copy(style = it.style.rider()) }
                .filter { it.style.line == Line.BELOW }
                .forEach { case ->
                    val rider = engine.plan(case.withRules(BY_RULES).spec(engine))
                    val off = engine.plan(case.withRules(noDrop).spec(engine))
                    val dy = secondY(rider) - secondY(off)
                    if (dy > EPS) lower++
                    if (dy < -EPS || dy > drop + EPS || abs(mainY(rider) - mainY(off)) > EPS) {
                        wrong += "${case.id} second $dy, main ${mainY(rider) - mainY(off)}"
                    }
                }
        }
        assertTrue("the drop lowered no second icon", lower > 0)
        assertEquals("second icons off the drop", emptyList<String>(), wrong.take(PRINTED))
    }

    @Test
    fun aZoneChipsIconOnItsRowLeavesTheMainIcons() {
        val centred = object : SecondaryRules by BY_RULES {
            override val chipIconOnRow: Boolean = false
        }
        var checked = 0
        var placed = 0
        val moved = mutableListOf<String>()
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            val engine = FieldFixtures.engine(FakeMetrics)
            pairs(gz, zone = true).map { it.copy(style = it.style.rider()) }
                .filter { it.style.line == Line.BELOW }
                .forEach { case ->
                    val rider = engine.plan(case.withRules(BY_RULES).spec(engine))
                    val off = engine.plan(case.withRules(centred).spec(engine))
                    checked++
                    if (abs(secondY(rider) - secondY(off)) > EPS) placed++
                    if (abs(mainY(rider) - mainY(off)) > EPS) moved += case.id
                }
        }
        assertTrue("no recorded Header pair with a zone chip", checked > 0)
        assertTrue("chipIconOnRow placed no chip icon otherwise", placed > 0)
        assertEquals("main icons a chip's icon moved", emptyList<String>(), moved.take(PRINTED))
    }

    /**
     * Marks that keep the clears as their shapes do ([SecondaryRules.marksKeepClears]) and icon
     * rows that move apart as far as their marks need ([SecondaryRules.marksMoveRows], where the
     * rules place the second icon): both off for the rider, each turned on still moves some
     * marked icon of a recorded Header pair, so neither branch goes untried. No mark of Header's
     * legend reaches far enough to move a row, so that rule is tried on [FAR] ones.
     */
    @Test
    fun eachMarkRuleOffForTheRiderStillMovesAnIcon() {
        val keepClears = object : SecondaryRules by SecondaryRules.CURRENT {
            override val marksKeepClears: Boolean = true
        }
        val moveRows = object : SecondaryRules by BY_RULES {
            override val marksMoveRows: Boolean = true
        }
        class Rule(
            val name: String,
            val off: SecondaryRules,
            val on: SecondaryRules,
            val engine: FieldEngine,
        )

        val rules = listOf(
            Rule(
                "marksKeepClears", SecondaryRules.CURRENT, keepClears,
                FieldFixtures.engine(FakeMetrics),
            ),
            Rule("marksMoveRows", BY_RULES, moveRows, FieldFixtures.engine(FakeMetrics, FAR)),
        )
        val moved = rules.associate { it.name to 0 }.toMutableMap()
        val numbers = FieldFixtures.read(FieldFixtures.PLANS) { pairs(it) }
            .map { it to Row.entries }
        val chips = FieldFixtures.read(FieldFixtures.PLANS) { pairs(it, zone = true) }
            .map { it to listOf(Row.MAIN) }
        (numbers + chips).forEach { (recorded, rows) ->
            val case = recorded.copy(style = recorded.style.rider())
            for (row in rows) {
                for (markedId in MARKED.values.flatten()) {
                    val marked = case.with(row, markedId)
                    for (rule in rules) {
                        val engine = rule.engine
                        val a = icons(engine.plan(marked.withRules(rule.off).spec(engine)))
                        val b = icons(engine.plan(marked.withRules(rule.on).spec(engine)))
                        if (a != b) moved.merge(rule.name, 1, Int::plus)
                    }
                }
            }
        }
        println("MarkPlacementTest: icons moved by each mark rule turned on: $moved")
        moved.forEach { (name, n) -> assertTrue("$name turned on moved no icon", n > 0) }
    }

    private enum class Row { MAIN, SECOND }

    private fun check(row: Row) {
        var checked = 0
        var lower = 0
        var secondMoved = 0
        val up = mutableListOf<String>()
        FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            // A swapped icon changes the fit, so the sizes leave the recording: even numbers.
            val engine = FieldFixtures.engine(FakeMetrics)
            pairs(gz).map { it.copy(style = it.style.rider()) }.forEach { case ->
                for ((plainId, markedIds) in MARKED) {
                    val plain = engine.plan(case.with(row, plainId).spec(engine))
                    for (markedId in markedIds) {
                        val marked = engine.plan(case.with(row, markedId).spec(engine))
                        checked++
                        val dy = mainY(marked) - mainY(plain)
                        if (dy < -EPS) {
                            up += "${case.id} ${row.name.lowercase()} ${markedId.value} $dy"
                        }
                        if (dy > EPS) lower++
                        if (abs(secondY(marked) - secondY(plain)) > EPS) secondMoved++
                    }
                }
            }
        }
        println(
            "MarkPlacementTest ${row.name.lowercase()}: $checked plans; main icons up " +
                "${up.size}, lower $lower; second icon moved $secondMoved",
        )
        up.take(PRINTED).forEach { println("  up: $it") }
        assertTrue("no recorded Header pair", checked > 0)
        assertEquals("main icons a mark moved up", emptyList<String>(), up)
    }

    private companion object {
        /**
         * The rider's rules with the second icon placed by the rules' drop and row
         * ([SecondIconPlace.RULES]): the drop and the chip's row act only there, as the rider's
         * fixed place ignores them (`SecondIconPlaceTest`).
         */
        val BY_RULES = object : SecondaryRules by SecondaryRules.CURRENT {
            override val secondIconPlace: SecondIconPlace = SecondIconPlace.RULES
        }

        /** Header's legend with every mark reaching 2 units above the box and 1 below it. */
        val FAR = object : HeaderIcons by HeaderIconsGen {
            private val far = HeaderIconsGen.all.associate {
                it.id to it.copy(ink = InkBox(top = -2.0, bottom = 39.0))
            }
            override val all: List<HeaderIcon> = far.values.toList()
            override fun of(icon: IconId): HeaderIcon? = HeaderIconsGen.of(icon)?.let { far[it.id] }
        }

        const val PRINTED = 20
        const val EPS = 1e-6

        /** Each plain shape with the drawings that mark it. */
        val MARKED: Map<IconId, List<IconId>> = mapOf(
            IconIds.SPEED to ids(
                "ac_avg_tips_speed", "ls_badge_speed", "ls_badge_avg_speed",
                "ls_badge_max_speed", "ls_past_check_speed", "sp_tr_max_speed",
                "sp_tr_min_speed",
            ),
            IconIds.BOLT to ids(
                "ac_avg_tips_bolt", "ls_badge_bolt", "ls_badge_avg_bolt", "ls_badge_max_bolt",
                "ls_past_check_bolt", "sp_trc_max_bolt", "sp_trc_min_bolt",
                "wk_tgt_mod_14_tr_bolt",
            ),
            IconId("hr_heart") to ids(
                "ac_avg_tips_heart", "ls_badge_heart", "ls_top_max_heart", "sp_tr_min_heart",
                "sp_tr_max_heart", "wk_tgt_mod_14_br_heart",
            ),
            IconId("cd_crank") to ids(
                "ac_avg_tips_cadence", "ls_badge_cadence", "ls_last_cadence",
                "sp_trk_max_cadence", "sp_trk_min_cadence",
            ),
            IconId("nv_distance") to ids("ls_badge_distance", "ls_last_distance"),
        )

        fun ids(vararg id: String): List<IconId> = id.map(::IconId)

        /** Second icons of every height and mark, for the main icons to stay put beside. */
        val SECONDS: List<IconId> = listOf(IconIds.BOLT) + ids(
            "hr_heart", "cd_crank", "nv_distance", "ac_avg_tips_speed", "ls_badge_avg_bolt",
            "ls_badge_distance", "ls_past_check_heart", "sp_tr_max_heart", "sp_tr_min_speed",
            "wk_tgt_mod_14_tr_bolt", "ls_no_hash",
        )

        /**
         * The recorded Header pairs of one icon and a second value with its icon: a number, or a
         * zone chip with [zone].
         */
        fun pairs(gz: java.io.InputStream, zone: Boolean = false): List<FixtureCase> =
            FixtureLoader.plans(gz)
                .filter { it.chip == null && it.case.palette.theme == Theme.LIGHT }
                .map { it.case }
                .filter { it.style.layout == Layout.HEADER && it.env.extra == null }
                .filter {
                    val c = it.content as? FieldContent.Values
                    val icon = when (val second = c?.second) {
                        is Second.Text -> second.icon.takeIf { !zone }
                        is Second.Zone -> second.icon.takeIf { zone }
                        else -> null
                    }
                    c != null && c.icons.size == 1 && icon != null
                }
                .toList()

        /** The rider's rules at Default, so a mark keeps only the card and the other row. */
        fun FieldStyle.rider(): FieldStyle =
            copy(secondarySize = 0, secondaryRules = SecondaryRules.CURRENT)

        fun FixtureCase.withRules(rules: SecondaryRules): FixtureCase =
            copy(style = style.copy(secondaryRules = rules))

        fun FixtureCase.with(row: Row, id: IconId): FixtureCase {
            val c = content as FieldContent.Values
            return copy(
                content = when (row) {
                    Row.MAIN -> c.copy(icons = listOf(id))
                    Row.SECOND -> c.copy(second = (c.second as Second.Text).copy(icon = id))
                },
            )
        }

        /** Where each icon of [plan] stands. */
        fun icons(plan: FieldPlan): List<Pair<Double, Double>> =
            plan.ops.filterIsInstance<DrawOp.Icon>().map { it.x to it.y }

        /** The main icon's top: the first icon of a pair whose second value has an icon. */
        fun mainY(plan: FieldPlan): Double = plan.ops.filterIsInstance<DrawOp.Icon>().first().y

        /** The second value's icon's top: the last icon of the pair. */
        fun secondY(plan: FieldPlan): Double = plan.ops.filterIsInstance<DrawOp.Icon>().last().y
    }
}

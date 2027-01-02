package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.field.placeZone
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.IconAnatomy
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.UnitBox
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The icons of one style, a sub-page of the field app's Icons page. Which drawing a value gets is
 * asked of the rule the field engine uses ([place]), never worked out here.
 */
enum class IconSet(val label: String, val layout: Layout) {
    HEADER("Header icons", Layout.HEADER),
    BASELINE("Baseline icons", Layout.BASELINE),
    ;

    /**
     * The drawing a field of this style shows for a value's [icon], the lap average bar as
     * [lapAvgBar] says; [zone]: the value is a zone.
     */
    fun place(icon: IconId, lapAvgBar: Boolean, zone: Boolean = false): IconId = when (this) {
        HEADER -> if (zone) {
            HeaderIconsGen.placeZone(IconChoicesGen, icon, lapAvgBar)
        } else {
            HeaderIconsGen.place(IconChoicesGen, icon, lapAvgBar)
        }
        BASELINE -> if (zone) {
            BaselineIconsGen.placeZone(IconChoicesGen, icon, lapAvgBar)
        } else {
            BaselineIconsGen.place(IconChoicesGen, icon, lapAvgBar)
        }
    }

    /** This style's drawing of [icon], an icon of the page ([IconFamily.icons]). */
    fun drawing(icon: IconId): IconId {
        val zone = IconFamily.ZONES[icon]
        return place(zone ?: icon, lapAvgBar = false, zone = zone != null)
    }
}

/** One edge of a [UnitBox]. */
enum class UnitEdge {
    LEFT,
    TOP,
    RIGHT,
    BOTTOM,
    ;

    /** Where this edge of [box] is, in units. */
    fun of(box: UnitBox): Double = when (this) {
        LEFT -> box.l
        TOP -> box.t
        RIGHT -> box.r
        BOTTOM -> box.b
    }
}

/** How a mark stands to the line its kind shares. */
enum class LineFit {
    /** On the line. */
    ON,

    /** On a line of its own, kept on purpose. */
    OWN,

    /** Off the line, with no reason known. */
    OFF,
}

/** A line of a legend as one icon shows it: the [edge] of its mark, where it is, and its fit. */
data class SharedLine(val edge: UnitEdge, val at: Double, val fit: LineFit)

/**
 * One mark of a style, once for every icon that carries it in the same place and size: [mark] as
 * the first of them draws it, the [names] of what it says, how many [icons] carry it, and the
 * [lines] it stands on.
 */
class MarkGroup(
    val mark: MarkBox,
    val names: List<String>,
    val icons: Int,
    val lines: List<SharedLine>,
) {
    /** "Max, to sunrise": the first name as it is, the others in small letters. */
    val label: String
        get() = names.mapIndexed { i, name ->
            if (i == 0) name else name.replaceFirstChar { it.lowercaseChar() }
        }.joinToString(", ")
}

/**
 * The marks of both legends: which marks an icon of the page carries ([kinds]), how its drawing is
 * built ([anatomy]), and the lines a style's marks share ([lines], [groups]).
 *
 * - Baseline: the bar, the arrows and the checks each hang from one line; the lap badges, the
 *   targets and the number sign stand on one; every mark but the bar ends on one line right of
 *   the box. The badge of the lap distances stands higher, level with the route: a line of its
 *   own. A zone's bars stand and end as the badges do. The climb's mountain stands 1 higher.
 * - Header: the arrows, the lap average's bar and the checks hang from one line, the average's bar
 *   from another; the badges, the targets and the number sign stand on one; all marks of an icon
 *   start on one line, its legend's column. The arrows of the two sun times hang a little higher.
 *   A zone's bars stand on the foot of the heart. The climb's mountain stands 1 higher than a badge.
 */
object LegendMarks {
    /** How far apart, in units, two edges may be and still be on one line. */
    const val TOLERANCE = 0.02

    private val DISTANCES = setOf(IconIds.LS_BADGE_DISTANCE, IconIds.LS_LAST_DISTANCE)

    /** The marks [icon] carries in either style, from the top down; none for a plain icon. */
    fun kinds(icon: IconId): List<MarkKind> {
        val name = icon.value
        return when {
            name.startsWith("ac_avg_tips_") -> listOf(MarkKind.BAR)
            name.startsWith("sp_") && "_max_" in name -> listOf(MarkKind.UP)
            name.startsWith("sp_") && "_min_" in name -> listOf(MarkKind.DOWN)
            name.startsWith(TO_SUNRISE) -> listOf(MarkKind.UP)
            name.startsWith(TO_SUNSET) -> listOf(MarkKind.DOWN)
            name.startsWith("wk_tgt_") -> listOf(MarkKind.TARGET)
            name.startsWith("ls_past_check_") || name.startsWith("ls_last_") ->
                listOf(MarkKind.CHECK, MarkKind.BADGE)
            name.startsWith("ls_badge_avg_") -> listOf(MarkKind.BAR, MarkKind.BADGE)
            icon == IconIds.CL_BADGE_AVG_SPEED -> listOf(MarkKind.BAR, MarkKind.CLIMB)
            name.startsWith("tp_") -> temperature(name)
            name.startsWith("ls_badge_max_") || name.startsWith("ls_top_max_") ->
                listOf(MarkKind.UP, MarkKind.BADGE)
            name.startsWith("ls_badge_min_") -> listOf(MarkKind.DOWN, MarkKind.BADGE)
            name.startsWith("ls_badge_") || icon in BADGE_ALONE -> listOf(MarkKind.BADGE)
            icon == IconIds.LS_NO_HASH -> listOf(MarkKind.NUMBER)
            icon in IconFamily.ZONES -> listOf(MarkKind.ZONE)
            else -> emptyList()
        }
    }

    /** The marks of a thermometer, by its [name]: `tp_badge_max_core` has an arrow and a badge. */
    private fun temperature(name: String): List<MarkKind> = listOfNotNull(
        when {
            "_avg_" in name -> MarkKind.BAR
            "_max_" in name -> MarkKind.UP
            "_min_" in name -> MarkKind.DOWN
            else -> null
        },
        MarkKind.BADGE.takeIf { "_badge_" in name },
    )

    /** How [set]'s drawing of [icon] is built, read out of the path a field is painted with. */
    fun anatomy(set: IconSet, icon: IconId): IconAnatomy {
        val drawing = set.drawing(icon)
        val path = requireNotNull(FieldIconPaths.of(drawing)) { "${drawing.value} has no path" }
        return IconAnatomy.of(path, kinds(icon))
    }

    /** The lines [set]'s drawing of [icon] shows, from its [marks]: each line once. */
    fun lines(set: IconSet, icon: IconId, marks: List<MarkBox>): List<SharedLine> {
        val lines = marks.flatMap { mark ->
            places(set, mark.kind, alone = marks.size == 1).map { (edge, place) ->
                val at = edge.of(mark.box)
                val fit = when {
                    own(set, icon, edge) -> LineFit.OWN
                    near(at, place) -> LineFit.ON
                    else -> LineFit.OFF
                }
                SharedLine(edge, at, fit)
            }
        }
        return (lines + listOfNotNull(column(set, marks)))
            .distinctBy { Triple(it.edge, it.fit, (it.at * 10).roundToInt()) }
    }

    /** Each mark of [set] once, kind by kind, then in the order the page comes to it. */
    fun groups(set: IconSet): List<MarkGroup> {
        class Found(val icon: IconId, val alone: Boolean, val mark: MarkBox)

        val found = IconFamilies.icons.flatMap { icon ->
            val marks = anatomy(set, icon).marks
            marks.map { Found(icon, marks.size == 1, it) }
        }
        return found.groupBy { f ->
            val box = f.mark.box
            listOf(f.mark.kind.ordinal) + listOf(box.t, box.width, box.height)
                .map { (it * 10).roundToInt() }
        }.map { (_, all) ->
            val first = all.first()
            MarkGroup(
                mark = first.mark,
                names = all.map { name(set, it.icon, it.mark.kind, it.alone) }.distinct(),
                icons = all.size,
                lines = lines(set, first.icon, listOf(first.mark)).takeIf { first.alone }
                    ?: placed(set, first.icon, first.mark),
            )
        }.sortedBy { it.mark.kind }
    }

    /** The lines of one [mark] of an icon that carries two. */
    private fun placed(set: IconSet, icon: IconId, mark: MarkBox): List<SharedLine> =
        places(set, mark.kind, alone = false).map { (edge, place) ->
            val at = edge.of(mark.box)
            val on = if (near(at, place)) LineFit.ON else LineFit.OFF
            SharedLine(edge, at, if (own(set, icon, edge)) LineFit.OWN else on)
        }

    /** The line an icon's legend starts on in Header: the left edge of all its marks. */
    private fun column(set: IconSet, marks: List<MarkBox>): SharedLine? {
        if (set != IconSet.HEADER || marks.isEmpty()) return null
        val at = marks.first().box.l
        val one = marks.all { near(it.box.l, at) }
        return SharedLine(UnitEdge.LEFT, at, if (one) LineFit.ON else LineFit.OFF)
    }

    /** The lines the marks of [kind] share in [set]; [alone]: the icon's only mark. */
    private fun places(set: IconSet, kind: MarkKind, alone: Boolean): Map<UnitEdge, Double> {
        val header = set == IconSet.HEADER
        return when (kind) {
            MarkKind.BAR -> when {
                !header -> mapOf(UnitEdge.TOP to BASELINE_BAR)
                alone -> mapOf(UnitEdge.TOP to HEADER_AVERAGE)
                else -> mapOf(UnitEdge.TOP to HEADER_TOP)
            }
            MarkKind.UP, MarkKind.DOWN, MarkKind.CHECK -> if (header) {
                mapOf(UnitEdge.TOP to HEADER_TOP)
            } else {
                val top = if (kind == MarkKind.CHECK) BASELINE_CHECK else BASELINE_ARROW
                mapOf(UnitEdge.TOP to top, UnitEdge.RIGHT to BASELINE_RIGHT)
            }
            MarkKind.BADGE, MarkKind.TARGET, MarkKind.NUMBER, MarkKind.ZONE -> if (header) {
                val foot = if (kind == MarkKind.ZONE) HEADER_ZONE else HEADER_BOTTOM
                mapOf(UnitEdge.BOTTOM to foot)
            } else {
                mapOf(UnitEdge.BOTTOM to BASELINE_BOTTOM, UnitEdge.RIGHT to BASELINE_RIGHT)
            }
            MarkKind.CLIMB -> if (header) {
                mapOf(UnitEdge.BOTTOM to HEADER_CLIMB)
            } else {
                mapOf(UnitEdge.BOTTOM to BASELINE_CLIMB, UnitEdge.RIGHT to BASELINE_RIGHT)
            }
        }
    }

    /** True for an edge that keeps a line of its own on purpose. */
    private fun own(set: IconSet, icon: IconId, edge: UnitEdge): Boolean = when (set) {
        IconSet.BASELINE -> icon in DISTANCES && edge == UnitEdge.BOTTOM
        IconSet.HEADER -> edge == UnitEdge.TOP &&
            (icon.value.startsWith(TO_SUNRISE) || icon.value.startsWith(TO_SUNSET))
    }

    private fun name(set: IconSet, icon: IconId, kind: MarkKind, alone: Boolean): String =
        when (kind) {
            MarkKind.BAR -> when {
                alone -> "Average"
                icon == IconIds.CL_BADGE_AVG_SPEED -> "Climb average"
                else -> "Lap average"
            }
            MarkKind.UP -> if (icon.value.startsWith(TO_SUNRISE)) "To sunrise" else "Max"
            MarkKind.DOWN -> if (icon.value.startsWith(TO_SUNSET)) "To sunset" else "Min"
            MarkKind.CHECK -> "Last lap"
            MarkKind.BADGE ->
                if (set == IconSet.BASELINE && icon in DISTANCES) "Lap distance" else "Lap"
            MarkKind.CLIMB -> "Climb"
            MarkKind.TARGET -> "Target"
            MarkKind.NUMBER -> "Lap number"
            MarkKind.ZONE -> "Zone"
        }

    private fun near(a: Double, b: Double): Boolean = abs(a - b) <= TOLERANCE

    private const val TO_SUNRISE = "nv_tsr_"
    private const val TO_SUNSET = "nv_tsun_"
    private val BADGE_ALONE = setOf(IconIds.LS_WKG_WEIGHT, IconIds.LS_NOTCH_TIMER)

    // The shared lines, in units of the 38-unit box, as the two legends were drawn.
    private const val BASELINE_BAR = -4.75
    private const val BASELINE_ARROW = -1.629
    private const val BASELINE_CHECK = -2.616
    private const val BASELINE_RIGHT = 41.121
    private const val BASELINE_BOTTOM = 40.0
    private const val BASELINE_CLIMB = 39.0
    private const val HEADER_TOP = 5.112
    private const val HEADER_AVERAGE = 10.738
    private const val HEADER_BOTTOM = 34.892
    private const val HEADER_CLIMB = 33.892
    private const val HEADER_ZONE = 32.67
}

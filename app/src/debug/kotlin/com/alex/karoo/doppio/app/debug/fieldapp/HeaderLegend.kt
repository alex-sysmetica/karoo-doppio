package com.alex.karoo.doppio.app.debug.fieldapp

import android.util.Log
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.IconChoice
import com.alex.karoo.doppio.app.core.field.IconChoices
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import com.alex.karoo.doppio.app.field.IconPath
import com.alex.karoo.doppio.app.field.LegendCut
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import java.util.Locale
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

/** Where Header draws a value icon's modifiers: in the icon, as today, or in a legend column. */
enum class AvgBarProbe { ABOVE, LEGEND_A, LEGEND_B }

/**
 * DEBUG ONLY, a proof of concept: a value icon's modifiers as a legend column at the right of
 * its shape, instead of in the shape's corners. The icon takes a wider box, not a bigger square,
 * and nothing reaches above the box to push Header's icon rows apart.
 *
 * - Every icon with a mark ([IDS]) gets a legend icon. Its shape is the icon with its marks taken
 *   out; where the family's plain drawing ([PlainTwin]) covers what is left, the plain drawing
 *   whole, without the cuts the old marks made.
 * - Every mark stands on one line, the column's centre [COLUMN_X], in the order it stood from
 *   top to bottom: the average bar standing ([ARROW_LONG] tall, a tip at both ends), the max
 *   and min and the sunrise and sunset arrows as one arrow with one tip (up, down;
 *   [ONE_TIP_LONG] tall), the last lap's check, the target, the lap badge and the number. Where
 *   a mark comes within [GAP] units of the shape, one straight upright cut takes that side of
 *   the shape away ([LegendCut]).
 * - [Variant.TOP] stacks the marks from the box's top line, [Variant.CENTRE] centres the stack
 *   on the shape. Speed icons without the average bar have [Variant.TOP] only; the average bar
 *   alone in Speed, Power and Heart rate has [Variant.CENTRE] only; Heart rate's max and min
 *   have one place, on the shape's top or bottom ([variants]).
 * - The Speed icons with the average bar keep their shape whole ([keepsWhole]): their column
 *   moves right, past [COLUMN_X], until every mark keeps [GAP] from the shape, so nothing is
 *   cut and the legend box grows ([wide]).
 * - Some icons follow their own shape ([hugs]): their column stands where every mark keeps
 *   [GAP] from the shape at its own height, left of [COLUMN_X] where the shape allows, so the
 *   mark stays as near its icon on every one of them. The Sun icons and Speed's and Power's
 *   max and min:
 *   in [Variant.TOP] the column starts on the shape's top; in [Variant.CENTRE] it ends on the
 *   shape's bottom instead ([label] says so). The average bar alone in Speed, Power and Heart
 *   rate, settled ([decided], as the Sun icons): centred
 *   on the shape, never cutting it. Heart rate's max and min: the arrow on the shape's top
 *   where the mark stands at the top today, on its bottom where it stands at the bottom.
 * - A legend icon has its own id (`probe_legend_…`) in the field app's tables, so the engine is
 *   not touched. The engine still gives it a 38-unit square; the column is drawn past the
 *   square's right edge, never clipped. [choices] hands the engine the legend icons.
 *
 * Built once per id and kept, safe on any thread; slow to build, so the Icons page builds them
 * on a thread of its own ([warm]) and draws an icon once it is built ([isBuilt]).
 */
object HeaderLegend {
    /** How a column's marks stand up and down. */
    enum class Variant(val label: String, val probe: AvgBarProbe) {
        TOP("A · top line", AvgBarProbe.LEGEND_A),
        CENTRE("B · centred", AvgBarProbe.LEGEND_B),
    }

    /** The column's centre line, in units: 2 past the box. */
    const val COLUMN_X = 40.0

    /** The legend icon's box: up to the column's widest mark, 13 units, and 1 unit of room. */
    const val WIDE = 48.0

    /**
     * The average bar standing, 15 tall, and the max, min, sunrise and sunset arrows, 13 tall: a
     * tip at both ends or one, the shaft 3 wide. The tip is the lap badge's loop tip ([BADGE_D]),
     * a right angle with legs of [BADGE_TIP_LEG] × [TIP_SCALE]: its base the legs' diagonal, its
     * depth half that.
     */
    const val ARROW_LONG = 15.0
    const val ONE_TIP_LONG = 13.0

    /** The legs of the loop tip of [ProbeMark.BADGE], in units. */
    private const val BADGE_TIP_LEG = 7.104

    /** How big every tip is against the badge's own loop tip: the badge's and the arrows'. */
    private const val TIP_SCALE = 0.92
    private val TIP_WIDE = BADGE_TIP_LEG * TIP_SCALE * sqrt(2.0)
    private val TIP_DEEP = TIP_WIDE / 2

    /**
     * The average bar alone: as long between its tips as a max or min arrow is from its tip to
     * its end ([ONE_TIP_LONG] less a tip), and a tip at each end.
     */
    private val BAR_ALONE_LONG = ONE_TIP_LONG + TIP_DEEP
    private const val SHAFT = 3.0

    /** The clear units a mark keeps from the shape: closer, it cuts the shape. */
    const val GAP = 2.5f

    /** The box's top line, where [Variant.TOP] starts a column. */
    private const val TOP_LINE = 0.0

    /** Between two marks of one column. */
    private const val STACK_GAP = 2.5

    /** How tall the drawn lap badge stands ([BADGE_D]), in units. */
    private const val BADGE_TALL = 13.788

    /** The lap badge in a box of 13 × 13.788 at (0, 0) ([ProbeMark.BADGE] moved there). */
    private val BADGE_TODAY_D = SvgShift.shift(ProbeMark.BADGE.d, -12.5, -12.106)

    /**
     * The lap badge drawn in the column: [ProbeMark.BADGE] with its loop tip [TIP_SCALE] the
     * size, shrunk to the middle of the edge the loop meets, so the loop stays where it is.
     */
    private val BADGE_D: String by lazy {
        val mx = (25.5 + 18.394) / 2
        val my = (12.106 + 19.208) / 2
        fun at(x: Double, y: Double) = String.format(
            Locale.ROOT, "%.3f,%.3f", mx + TIP_SCALE * (x - mx), my + TIP_SCALE * (y - my),
        )
        val start = "M25.5,12.106"
        val end = "L18.394,19.208L25.5,19.208L25.5,18.651L25.5,13.451Z"
        val d = ProbeMark.BADGE.d
        check(d.startsWith(start) && d.endsWith(end)) { "the lap badge's path changed" }
        val small = "M${at(25.5, 12.106)}" + d.removePrefix(start).removeSuffix(end) +
            "L${at(18.394, 19.208)}L${at(25.5, 19.208)}Z"
        SvgShift.shift(small, -12.5, -12.106)
    }

    /**
     * The average bar alone in Speed, Power, Heart rate and Cadence ([barAlone]): a copy of each
     * bar, known by being that copy ([isLong]), standing [BAR_ALONE_LONG]. Worked out from the
     * anatomy, not [barAlone], as [marks] runs before the sets are made; declared before [IDS],
     * which reads it.
     */
    private val longBars: Map<IconId, List<MarkBox>> by lazy {
        val families = listOf(
            IconFamily.SPEED, IconFamily.POWER, IconFamily.HEART_RATE, IconFamily.CADENCE,
        )
        IconAnatomyGen.ids.filter { id ->
            val marks = anatomy(id)
            IconFamilies.of(id) in families && marks.size == 1 && marks[0].kind == MarkKind.BAR
        }.associateWith { id -> anatomy(id).map { it.copy() } }
    }

    private val longBarSet: MutableSet<MarkBox> by lazy {
        Collections.newSetFromMap(IdentityHashMap<MarkBox, Boolean>()).apply {
            longBars.values.forEach { addAll(it) }
        }
    }

    /** Every icon with a mark, in the order of the table. */
    val IDS: List<IconId> = IconAnatomyGen.ids.filter { marks(it).isNotEmpty() }

    private val withMarks: Set<IconId> = IDS.toSet()

    /** The Sun icons: their column from the shape's top, or to its bottom. */
    private val sun: Set<IconId> = IDS.filter { it in IconFamily.SUN.ids }.toSet()

    /** Speed's max and min: as the Sun icons, from the shape's top or to its bottom. */
    private val speedMaxMin: Set<IconId> =
        IDS.filter { id -> id in IconFamily.SPEED.ids && only(id, MarkKind.TRIANGLE) }.toSet()

    /**
     * Speed's lap badge with the average bar, the max or the last lap's check: [Variant.CENTRE]
     * only, the stack centred on the gauge, the gauge kept whole ([keepsWhole]).
     */
    private val speedLapCentred: Set<IconId> = setOf(
        IconIds.LS_BADGE_AVG_SPEED, IconIds.LS_BADGE_MAX_SPEED, IconIds.LS_PAST_CHECK_SPEED,
    )

    /**
     * Heart rate's lap icons, on trial as Speed's: [Variant.CENTRE] only, the heart whole, the
     * lap badge where lap max heart rate has it ([badgeFrom]), the arrow and the bar aligned with
     * the marks alone ([markFrom]).
     */
    private val heartLap: Set<IconId> = setOf(
        IconIds.LS_TOP_MAX_HEART, IconIds.LS_BADGE_AVG_HEART, IconIds.LS_PAST_CHECK_HEART,
        IconIds.LS_BADGE_HEART,
    )

    /**
     * Lap max and min, and lap average with the bar, by family: in each, the arrow or the bar
     * and the lap badge stand as one group ([grouped]), every icon of the family on one column
     * line ([familyColumn]).
     */
    private val lapFamilies: List<List<IconId>> = listOf(
        listOf(IconIds.LS_BADGE_MAX_SPEED, IconIds.LS_BADGE_AVG_SPEED),
        listOf(IconIds.LS_TOP_MAX_HEART, IconIds.LS_BADGE_AVG_HEART),
        listOf(IconIds.LS_BADGE_MAX_BOLT, IconIds.LS_BADGE_AVG_BOLT),
        listOf(IconIds.LS_TOP_MAX_CADENCE, IconIds.LS_BADGE_AVG_CADENCE),
        listOf(IconIds.LS_BADGE_MAX_ELEV, IconIds.LS_BADGE_MIN_ELEV, IconIds.LS_BADGE_AVG_ELEV),
    )

    /** The icons [lapFamilies] group: [Variant.CENTRE] only. */
    private val lapGroup: Set<IconId> = lapFamilies.flatten().toSet()

    /**
     * Lap max cadence and lap average cadence with the bar: the plain crank whole, never cut;
     * the group keeps its gap from the whole arm. Its top is [stemTop].
     */
    private val crankWhole: Set<IconId> =
        setOf(IconIds.LS_TOP_MAX_CADENCE, IconIds.LS_BADGE_AVG_CADENCE)

    /**
     * Max and min alone, top line: the arrow where its family's lap max has it ([alignedPlaces]),
     * on the plain drawing, never cut.
     */
    private val topAligned: Set<IconId> = setOf(
        IconIds.SP_TR_MAX_SPEED, IconIds.SP_TR_MIN_SPEED, IconIds.SP_TR_MAX_HEART,
        IconIds.SP_TR_MIN_HEART, IconIds.SP_TRC_MAX_BOLT, IconIds.SP_TRC_MIN_BOLT,
        IconIds.SP_TRK_MAX_CADENCE, IconIds.SP_TRK_MIN_CADENCE,
    )

    /**
     * The lap badge alone, bottom line: the badge where its family's lap max has it
     * ([alignedPlaces]), on the plain drawing, never cut.
     */
    private val lapAlone: Set<IconId> = setOf(
        IconIds.LS_BADGE_SPEED, IconIds.LS_BADGE_HEART, IconIds.LS_BADGE_BOLT,
        IconIds.LS_BADGE_CADENCE, IconIds.LS_BADGE_ELEV, IconIds.LS_BADGE_VAM,
        IconIds.LS_NOTCH_TIMER, IconIds.LS_BADGE_DISTANCE, IconIds.LS_BADGE_ASCENT,
        IconIds.LS_BADGE_DESCENT, IconIds.LS_WKG_WEIGHT, IconIds.LS_NO_HASH,
    )

    /**
     * The other lap icons (time, distance, ascent, descent, W/kg, lap number): [Variant.CENTRE]
     * only, the badge or the number on the lap badges' line.
     */
    private val otherLap: Set<IconId> = setOf(
        IconIds.LS_NOTCH_TIMER, IconIds.LS_BADGE_DISTANCE, IconIds.LS_BADGE_ASCENT,
        IconIds.LS_BADGE_DESCENT, IconIds.LS_WKG_WEIGHT, IconIds.LS_NO_HASH,
    )

    /**
     * Last lap: [Variant.CENTRE] only; the lap badge where lap max, min and average have it, the
     * check its left edge on the badge's and its top [CHECK_DROP] below [stemTop]
     * ([alignedPlaces]); a drawing
     * not the family's (W/kg's) or a family with no lap group: on its own nearest line
     * ([lastLapOwn]). The plain drawing where there is one, never cut.
     */
    private val lastLap: Set<IconId> = setOf(
        IconIds.LS_PAST_CHECK_SPEED, IconIds.LS_PAST_CHECK_HEART, IconIds.LS_PAST_CHECK_BOLT,
        IconIds.LS_LAST_CADENCE, IconIds.LS_PAST_CHECK_TIMER, IconIds.LS_LAST_ASCENT,
        IconIds.LS_LAST_DESCENT, IconIds.LS_LAST_DISTANCE, IconIds.LS_LAST_WKG_WEIGHT,
    )

    /** Whether [today] in [variant] stands where its family's lap group does. */
    private fun aligned(today: IconId, variant: Variant): Boolean =
        (today in topAligned && variant == Variant.TOP) ||
            ((today in lapAlone || today in lastLap || today in targets) &&
                variant == Variant.CENTRE)

    /** How much farther W/kg's lap marks stand than [BADGE_GAP], in units. */
    private const val WKG_NUDGE = 0.5

    /** How far below the stems' top line ([stemTop]) last lap's check stands, in units. */
    private const val CHECK_DROP = 1.0

    /**
     * Last lap descent whole: its own arrow, and the ground running to the right edge as time to
     * descent has it, not cut where the lap badge stood.
     */
    private val DESCENT_WHOLE = LegendCut.Shape(
        "M5.107,3.053L3.893,5.547L27.761,17.166L23.64,18.638L24.563,21.221L33.038,18.192" +
            "L30.195,9.653L27.592,10.52L28.975,14.672Z" +
            "M4,18.974L4,31.919L34,31.919L34,28.931L19.984,21.961L12.991,25.944Z",
        false,
    )

    /**
     * The targets in Header, Power's and Heart rate's: [Variant.CENTRE] only, the target's bottom
     * on the lap badges' bottom line, centred on the family's badge column ([alignedPlaces]),
     * the plain drawing whole.
     */
    private val targets: Set<IconId> by lazy { targetPower + heartTarget }

    /** Lap average power with the bar: the plain bolt whole, its top not cut. */
    private val boltWhole: Set<IconId> = setOf(IconIds.LS_BADGE_AVG_BOLT)

    /** Lap max, min and average elevation: the plain drawing whole, the sea level not cut. */
    private val elevationWhole: Set<IconId> =
        setOf(IconIds.LS_BADGE_MAX_ELEV, IconIds.LS_BADGE_MIN_ELEV, IconIds.LS_BADGE_AVG_ELEV)

    /**
     * Heart rate's target, settled: [Variant.TOP] on the heart's top, [Variant.CENTRE] where lap
     * max heart rate has its lap badge, their bottoms on one line.
     */
    private val heartTarget: Set<IconId> = setOf(IconIds.WK_TGT_MOD_14_BR_HEART)

    /**
     * Heart rate's icons: each mark keeps the gap Speed's marks keep, measured on the real
     * outlines, not the boxes ([nearest], [MARK_GAP], [BADGE_GAP]); nothing of the heart is cut.
     */
    private val exactFit: Set<IconId> =
        IDS.filter { it in IconFamily.HEART_RATE.ids }.toSet() + IconIds.LS_PAST_CHECK_SPEED

    /**
     * Lap average speed (the badge alone), on trial: [Variant.TOP] with the badge on the gauge's
     * top, [Variant.CENTRE] where lap max speed has it ([badgeFrom]); both in that column.
     */
    private val speedLapTop: Set<IconId> = setOf(IconIds.LS_BADGE_SPEED)

    /**
     * Icons whose lap badge stands where another icon's does, in [Variant.CENTRE]: lap average
     * speed (the badge alone) and last lap speed take lap max speed's place, so the badge never
     * cuts the gauge; last lap speed's check keeps its own place.
     */
    /**
     * Icons whose max arrow or average bar stands in the column the same mark has in another
     * icon (that icon and its variant), aligned with the mark alone, not centred over the lap
     * badge: lap max speed's arrow takes max speed's (top line), lap average speed's bar takes
     * average speed's. Settled for Speed.
     */
    private val markFrom: Map<IconId, Pair<IconId, Variant>> = mapOf(
        IconIds.LS_BADGE_MAX_SPEED to (IconIds.SP_TR_MAX_SPEED to Variant.TOP),
        IconIds.LS_BADGE_AVG_SPEED to (IconIds.AC_AVG_TIPS_SPEED to Variant.CENTRE),
        IconIds.LS_TOP_MAX_HEART to (IconIds.SP_TR_MAX_HEART to Variant.TOP),
        IconIds.LS_BADGE_AVG_HEART to (IconIds.AC_AVG_TIPS_HEART to Variant.CENTRE),
    )

    /** The marks [markFrom] moves. */
    private val movedKinds = setOf(MarkKind.TRIANGLE, MarkKind.BAR)

    private val badgeFrom: Map<IconId, IconId> = mapOf(
        IconIds.LS_BADGE_SPEED to IconIds.LS_BADGE_MAX_SPEED,
        IconIds.LS_PAST_CHECK_SPEED to IconIds.LS_BADGE_MAX_SPEED,
        IconIds.LS_BADGE_HEART to IconIds.LS_TOP_MAX_HEART,
        IconIds.LS_PAST_CHECK_HEART to IconIds.LS_TOP_MAX_HEART,
        IconIds.LS_BADGE_AVG_HEART to IconIds.LS_TOP_MAX_HEART,
    )

    /** Speed icons not settled otherwise: [Variant.TOP] only. */
    private val topOnly: Set<IconId> = IDS.filter { id ->
        id in IconFamily.SPEED.ids && !hasBar(id) && id !in speedMaxMin &&
            id !in speedLapCentred && id !in speedLapTop
    }.toSet()

    /** Power's max and min: as Speed's, from the bolt's top or to its bottom. */
    private val powerMaxMin: Set<IconId> =
        IDS.filter { id -> id in IconFamily.POWER.ids && only(id, MarkKind.TRIANGLE) }.toSet()

    /**
     * Cadence's max and min: from the crank's top or to its bottom, following the shape. In
     * [Variant.TOP] the crank's top arm ends in the straight cut the top-right drawing has
     * ([topCrank]); in [Variant.CENTRE] the plain crank, whole. Where a mark still comes near
     * it, a straight cut takes only the part beside it ([localCut]).
     */
    private val cadenceMaxMin: Set<IconId> =
        IDS.filter { id -> id in IconFamily.CADENCE.ids && only(id, MarkKind.TRIANGLE) }.toSet()

    /** Power's target: from the bolt's top or to its bottom. */
    private val targetPower: Set<IconId> =
        IDS.filter { id -> id in IconFamily.POWER.ids && only(id, MarkKind.TARGET) }.toSet()

    /**
     * Power's lap badge alone (lap average power without the bar): from the bolt's top or to its
     * bottom, both on one column line ([sameLine]).
     */
    private val lapPower: Set<IconId> = IDS.filter { id ->
        id in IconFamily.POWER.ids && only(id, MarkKind.BADGE) && "bolt" in id.value
    }.toSet()

    /**
     * Power's target in [Variant.CENTRE], the bottom line: the plain bolt whole, without the
     * corner today's drawing knocks out for the target.
     */
    private val plainAtBottom: Set<IconId> = targetPower

    /** The icons whose two variants keep one column line: the nearer the shape allows for both. */
    private val sameLine: Set<IconId> = lapPower

    /** The icons cut only beside their marks, not top to bottom. */
    private val localCut: Set<IconId> = cadenceMaxMin

    /** [Variant.TOP] on the shape's top, [Variant.CENTRE] on its bottom ([BOTTOM_LABEL]). */
    private val ends: Set<IconId> =
        sun + speedMaxMin + powerMaxMin + cadenceMaxMin + targetPower + lapPower


    /** The average bar alone in Speed, Power, Heart rate and Cadence: [Variant.CENTRE] only. */
    private val barAlone: Set<IconId> = IDS.filter { id ->
        val family = id in IconFamily.SPEED.ids || id in IconFamily.POWER.ids ||
            id in IconFamily.HEART_RATE.ids || id in IconFamily.CADENCE.ids
        family && only(id, MarkKind.BAR)
    }.toSet()

    /** Heart rate's max and min: one place, on the shape's top or bottom ([markOnTop]). */
    private val heartMaxMin: Set<IconId> =
        IDS.filter { id -> id in IconFamily.HEART_RATE.ids && only(id, MarkKind.TRIANGLE) }.toSet()

    /**
     * Power's average bar alone: its shape is the plain bolt whole, without the top today's
     * drawing cuts off to make room for the bar above it.
     */
    private val plainWhole: Set<IconId> = barAlone.filter { it in IconFamily.POWER.ids }.toSet()

    /** The icons whose column follows their own shape, [GAP] from it. */
    private val hugs: Set<IconId> = ends + barAlone + heartMaxMin

    /** The Speed icons with the average bar: their shape is kept whole, never cut. */
    private val keepsWhole: Set<IconId> =
        IDS.filter { it in IconFamily.SPEED.ids && hasBar(it) }.toSet() + speedLapCentred +
            speedLapTop + heartLap

    /** A little past the clear room, so a mark's grown box only just misses the shape. */
    private const val CLEAR = 0.05

    private const val PREFIX = "probe_legend_"

    /** How near a triangle's first point is to its box's middle to be its apex, in units. */
    private const val CENTRE_TOLERANCE = 0.01
    private const val TAG = "HeaderLegend"

    private val byLegend: Map<IconId, Pair<IconId, Variant>> =
        IDS.flatMap { id -> variants(id).map { legend(id, it) to (id to it) } }.toMap()

    private val built = HashMap<IconId, LegendCut.Built?>()

    /** Each built legend icon's column centre line, in units; guarded by [built]'s lock. */
    private val columns = HashMap<IconId, Double>()

    /** [reach] per variant, worked out once. */
    private val reaches = HashMap<Variant, Double>()

    /** Each icon's shape without its marks, the same for every variant: made once. */
    private val shapes = HashMap<IconId, LegendCut.Shape>()

    /**
     * The variants [today] has: [Variant.TOP] alone for Speed without the bar, for max and min
     * and for the time to sunrise and sunset (Header has no bottom position for them),
     * [Variant.CENTRE] alone for the average bar alone, else both.
     */
    fun variants(today: IconId): List<Variant> = when (today) {
        in barAlone, in speedLapCentred, in heartLap, in lapGroup, in lastLap, in otherLap,
        in lapAlone, in targetPower, in heartTarget -> listOf(Variant.CENTRE)
        in topOnly, in heartMaxMin, in speedMaxMin, in powerMaxMin, in cadenceMaxMin, in sun ->
            listOf(Variant.TOP)
        else -> Variant.entries
    }

    /**
     * [variant]'s label for [today]: the Sun icons' [Variant.CENTRE] is the bottom line; Heart
     * rate's max and min say which end of the shape the arrow stands on.
     */
    fun label(today: IconId, variant: Variant): String = when {
        (today in ends || today in heartTarget) && variant == Variant.CENTRE -> BOTTOM_LABEL
        today in heartMaxMin -> if (markOnTop(today)) "A · shape's top" else "A · shape's bottom"
        else -> variant.label
    }

    /** The second variant of Sun and of max and min: the column ends on the shape's bottom. */
    const val BOTTOM_LABEL = "B · bottom line"

    /**
     * Whether [today]'s look is settled, before any is marked by hand: every Speed icon; the
     * average bar alone, centred; the Sun icons; max and min of Speed, Power, Cadence and Heart
     * rate, top line; lap max and min and lap average with the bar of every family ([lapGroup]);
     * the lap badge alone, last lap and the other lap icons; Power's target.
     */
    fun decided(today: IconId): Boolean = today in settled

    /** Every icon settled before any is marked by hand, the POC's zone heart too. */
    fun startDecided(): Set<IconId> = IDS.filter(::decided).toSet() + ZoneProbe.HEART

    /** Logs the legend icons not settled yet, to say what is still open. */
    fun logOpen() {
        Log.d(TAG, "open " + IDS.filterNot(::decided).joinToString(" ") { it.value })
    }

    private val settled: Set<IconId> = barAlone + sun + speedMaxMin + heartMaxMin + powerMaxMin +
        cadenceMaxMin + lapGroup + targetPower + lapPower + lapAlone + lastLap + otherLap +
        IDS.filter { it in IconFamily.SPEED.ids } + heartTarget

    /** The preview's sections ([LegendPreview.GROUPS]), in order: as the icons are settled. */
    val GROUP_TITLES: List<String> = listOf(
        "Max and min, time", "Lap max and min", "Lap average, with the bar", "Average",
        "Lap average, no bar", "Last lap", "Other lap icons", "Other icons",
    )

    /** The section of [GROUP_TITLES] the legend icon [id] stands in. */
    fun groupTitle(id: IconId): String = when {
        id in sun || id in speedMaxMin || id in heartMaxMin || id in powerMaxMin ||
            id in cadenceMaxMin -> GROUP_TITLES[0]
        id in lapGroup && id.value.startsWith("ls_badge_avg_") -> GROUP_TITLES[2]
        id in lapGroup -> GROUP_TITLES[1]
        id in barAlone -> GROUP_TITLES[3]
        id in otherLap -> GROUP_TITLES[6]
        id in lapAlone -> GROUP_TITLES[4]
        id in lastLap -> GROUP_TITLES[5]
        else -> GROUP_TITLES[7]
    }

    /** Whether [id] has a mark, so a legend icon. */
    fun hasMarks(id: IconId): Boolean = id in withMarks

    /** The icon a legend icon stands for, and its variant; `null` for any other id. */
    fun of(legend: IconId): Pair<IconId, Variant>? = byLegend[legend]

    /**
     * The legend icon of [today] in [variant]; [Variant.TOP]'s where [today] does not have
     * [variant] ([variants]).
     */
    fun legend(today: IconId, variant: Variant): IconId {
        val shown = if (variant in variants(today)) variant else variants(today).first()
        return IconId(PREFIX + shown.name.lowercase(Locale.ROOT) + "_" + today.value)
    }

    /** A legend icon's column centre line, in units: [COLUMN_X] until it is built. */
    fun column(id: IconId): Double = synchronized(built) { columns[id] } ?: COLUMN_X

    /** A legend icon's box, in units: [WIDE], wider where its column moved right. */
    fun wide(id: IconId): Double = column(id) + (WIDE - COLUMN_X)

    /**
     * How far the legend icons of [variant] reach, in units: the most any ink reaches below its
     * shape's centre plus the most any reaches above it. Header's second icon keeps its one
     * place per cell clear of every pair by it, as the engine does with today's marks. The
     * last-lap drawings (the check) are left out, as the engine leaves them out. Builds every
     * legend icon of [variant] on the first call: slow, never on the main thread.
     */
    fun reach(variant: Variant): Double {
        synchronized(reaches) { reaches[variant]?.let { return it } }
        var above = 0.0
        var below = 0.0
        IDS.filter { id -> marks(id).none { it.kind == MarkKind.CHECK } }.forEach { id ->
            val icon = built(legend(id, variant)) ?: return@forEach
            val centre = (icon.shapeTop + icon.shapeBottom) / 2
            above = maxOf(above, centre - icon.inkTop)
            below = maxOf(below, icon.inkBottom - centre)
        }
        val reach = above + below
        synchronized(reaches) { reaches[variant] = reach }
        return reach
    }

    /** The path of a legend icon; `null` for any other id. */
    fun path(id: IconId): IconPath? = built(id)?.let {
        IconPath(it.d, IconPaint.Fill(evenOdd = it.evenOdd), IconOrigin.OWN)
    }

    /** The ink of a legend icon, marks included; `null` for others. */
    fun ink(id: IconId): InkBox? = built(id)?.let { InkBox(it.inkTop, it.inkBottom) }

    /** The ink of a legend icon's shape alone; `null` for others. */
    fun shapeInk(id: IconId): InkBox? = built(id)?.let { InkBox(it.shapeTop, it.shapeBottom) }

    /** Whether [id]'s legend icon is built, so drawing it costs nothing. */
    fun isBuilt(id: IconId): Boolean = synchronized(built) { id in built }

    /**
     * Builds every legend icon on a thread of its own, in the order of [order] (the page's), and
     * calls [done] on that thread with each icon once all its variants are built. Cutting paths
     * takes too long for the main thread.
     */
    fun warm(order: List<IconId> = IDS, done: (IconId) -> Unit) {
        Thread({
            // The zone heart's bars search their place: not on the main thread either.
            ZoneProbe.path(ZoneProbe.HEART)
            logOpen()
            order.forEach { id ->
                variants(id).forEach { built(legend(id, it)) }
                done(id)
            }
            exportTo?.let { runCatching { export(it) }.onFailure { e -> Log.w(TAG, "export", e) } }
        }, "header-legend").apply { priority = Thread.MIN_PRIORITY }.start()
    }

    /** Where [warm] writes every legend icon once all are built ([export]); `null`: nowhere. */
    @Volatile
    var exportTo: File? = null

    /**
     * Writes every legend icon to [file] as JSON, for the engine's icon tables: per icon id and
     * variant its one flat path in units of the 38-unit box, the box's width, the column's
     * centre line, its ink and its shape's top and bottom, and its shape's left and right.
     */
    private fun export(file: File) {
        val icons = JSONObject()
        IDS.forEach { id ->
            val byVariant = JSONObject()
            variants(id).forEach { variant ->
                val legend = legend(id, variant)
                val icon = built(legend) ?: return@forEach
                byVariant.put(variant.name, JSONObject().apply {
                    put("d", icon.d)
                    put("evenOdd", icon.evenOdd)
                    put("wide", round(wide(legend)))
                    put("column", round(column(legend)))
                    put("ink", JSONArray(listOf(round(icon.inkTop), round(icon.inkBottom))))
                    val shape = listOf(round(icon.shapeTop), round(icon.shapeBottom))
                    put("shapeInk", JSONArray(shape))
                    put("shapeX", JSONArray(listOf(round(icon.shapeLeft), round(icon.shapeRight))))
                    put("group", groupTitle(id))
                    put("usedInHeader", id in usedInHeader)
                })
            }
            if (byVariant.length() > 0) icons.put(id.value, byVariant)
        }
        val two = IDS.filter { variants(it).size > 1 }.joinToString(" ") { it.value }
        Log.d(TAG, "two variants $two")
        val json = JSONObject().apply {
            put("vb", UNITS_BOX)
            put("tipScale", TIP_SCALE)
            put("icons", icons)
            put("header", headerDrawings())
            // Heart rate zone's own icon in Header: the heart and three rising bars.
            ZoneProbe.path(ZoneProbe.HEART)?.let { zone ->
                put("zone", JSONObject().put(ZoneProbe.HEART.value, zone.d))
            }
        }
        file.writeText(json.toString(1))
        Log.d(TAG, "exported ${icons.length()} icons to ${file.name}")
    }

    private fun round(v: Double): Double = Math.round(v * 1000) / 1000.0

    /**
     * The drawings Header shows for some value of the value table: a drawing a value names, a
     * mark's choice's Top drawing, the lap average bar's choice's both ([headerDrawings]).
     */
    private val usedInHeader: Set<IconId> by lazy {
        ValueTableGen.rows.flatMap { it.icons + listOfNotNull(it.secondIcon) }.flatMap { icon ->
            when (val choice = IconChoicesGen.of(icon)) {
                is IconChoice.Marks -> listOf(choice.top)
                is IconChoice.Bar -> listOf(choice.off, choice.on)
                null -> listOf(icon)
            }
        }.toSet()
    }

    /**
     * The drawing Header shows for each choice id of the value table: a mark's choice its Top
     * drawing (Header has no Per category, Top and Bottom), the lap average bar's choice both,
     * bar off and bar on (one switch, on by default).
     */
    private fun headerDrawings(): JSONObject {
        val out = JSONObject()
        ValueTableGen.rows.flatMap { it.icons + listOfNotNull(it.secondIcon) }.distinct()
            .forEach { icon ->
                when (val choice = IconChoicesGen.of(icon)) {
                    is IconChoice.Marks -> out.put(icon.value, choice.top.value)
                    is IconChoice.Bar -> out.put(icon.value, JSONObject().apply {
                        put("off", choice.off.value)
                        put("on", choice.on.value)
                    })
                    null -> Unit
                }
            }
        return out
    }

    /** The icon box's side, in units. */
    private const val UNITS_BOX = 38

    private fun built(id: IconId): LegendCut.Built? {
        val (today, variant) = byLegend[id] ?: return null
        synchronized(built) { if (id in built) return built[id] }
        // Built outside the lock: two threads may build one icon twice, never wait on it.
        val made = runCatching { build(today, variant) }
            .onFailure { Log.w(TAG, "no legend icon for ${today.value}", it) }
            .getOrNull()
        synchronized(built) {
            built[id] = made?.first
            made?.let { columns[id] = it.second }
        }
        return made?.first
    }

    /** Where a mark stands in the column: its top [y] and the column's centre line. */
    private class Place(val mark: MarkBox, val y: Double, val column: Double)

    /** [today] in [variant], and its column centre line. */
    private fun build(today: IconId, variant: Variant): Pair<LegendCut.Built, Double>? {
        val shape = alignedShape(today, variant) ?: shapeIn(today, variant) ?: return null
        val places = finalPlaces(today, variant, shape)
        val column = places.maxOf { it.column }
        val placed = places.flatMap { standing(it.mark, it.y, it.column) }
        if (today in MEASURED) {
            places.forEach {
                val d = LegendCut.distance(shape, standing(it.mark, it.y, it.column))
                Log.d(TAG, "gap ${today.value} ${variant.name} ${it.mark.kind} " +
                    String.format(Locale.ROOT, "%.2f y %.2f x %.2f", d, it.y, it.column))
            }
        }
        val trim = today !in exactFit && today !in lapGroup && !aligned(today, variant)
        return LegendCut.build(shape, placed, GAP, local = today in localCut, trim = trim) to column
    }

    /** Where [today]'s marks finally stand in [variant] beside [shape], pins and all. */
    private fun finalPlaces(
        today: IconId,
        variant: Variant,
        shape: LegendCut.Shape,
        forPin: Boolean = false,
    ): List<Place> {
        var places = places(today, variant, shape)
        // A badge pinned to another icon's place stands in its column, and in [Variant.CENTRE]
        // at its height too; the other marks keep their places.
        val from = badgeFrom[today]?.let { other ->
            shapeIn(other, Variant.CENTRE)
                ?.let { finalPlaces(other, Variant.CENTRE, it, forPin = true) }
                ?.firstOrNull { it.mark.kind == MarkKind.BADGE }
        }
        if (from != null) {
            val height = variant == Variant.CENTRE
            places = places.map {
                if (it.mark.kind != MarkKind.BADGE) return@map it
                Place(it.mark, if (height) from.y else it.y, from.column)
            }
        }
        // An arrow or bar in the column the same mark has in another icon, nearer the shape
        // than the badge's, but never nearer than its gap at its own height, so the shape
        // stays whole.
        val others = markFrom[today]?.let { (other, otherVariant) ->
            shapeIn(other, otherVariant)?.let { places(other, otherVariant, it) }
        }.orEmpty()
        places = places.map {
            if (it.mark.kind !in movedKinds) return@map it
            val at = others.firstOrNull { o -> o.mark.kind == it.mark.kind }?.column
                ?: return@map it
            val gap = gapOf(it.mark)
            if (today in exactFit && gap != null) {
                return@map Place(it.mark, it.y, nearest(shape, it.mark, it.y, at, gap, keep = true))
            }
            val right = LegendCut.right(shape, it.y - GAP, it.y + height(it.mark) + GAP)
            val clear = right?.let { r -> r + GAP + halfWide(it.mark) + CLEAR } ?: at
            Place(it.mark, it.y, maxOf(at, clear))
        }
        // Last lap speed's check: at its own height, centred on the lap badge's column under it,
        // stepping out only where it would come nearer the gauge than [MARK_GAP] on the real
        // outlines; the gauge is never cut ([exactFit]).
        if (today == IconIds.LS_PAST_CHECK_SPEED) {
            val badge = places.firstOrNull { it.mark.kind == MarkKind.BADGE }?.column
            if (badge != null) {
                places = places.map {
                    if (it.mark.kind != MarkKind.CHECK) return@map it
                    val column = nearest(shape, it.mark, it.y, badge, MARK_GAP, keep = true)
                    Place(it.mark, it.y, column)
                }
            }
        }
        // Speed's lap badge never reaches left of the arrow's or the bar's tip above it.
        if (today in speedLapCentred) {
            val tip = places.filter { it.mark.kind in movedKinds }
                .minOfOrNull { it.column - halfWide(it.mark) }
            if (tip != null) {
                places = places.map {
                    if (it.mark.kind != MarkKind.BADGE) return@map it
                    Place(it.mark, it.y, maxOf(it.column, tip + halfWide(it.mark)))
                }
            }
        }
        // Heart rate's target: in [Variant.CENTRE] where lap max heart rate has its lap badge,
        // bottoms level; in [Variant.TOP] its top on the heart's top. Each from the badge's
        // column, stepping out only where it would come nearer than [BADGE_GAP].
        if (today in heartTarget) {
            val badge = shapeIn(LAP_MAX_HEART, Variant.CENTRE)
                ?.let { finalPlaces(LAP_MAX_HEART, Variant.CENTRE, it, forPin = true) }
                ?.firstOrNull { it.mark.kind == MarkKind.BADGE }
            if (badge != null) {
                places = places.map {
                    if (it.mark.kind != MarkKind.TARGET) return@map it
                    val y = if (variant == Variant.TOP) {
                        LegendCut.bounds(shape).t
                    } else {
                        badge.y + height(badge.mark) - height(it.mark)
                    }
                    val column = nearest(shape, it.mark, y, badge.column, BADGE_GAP, keep = true)
                    Place(it.mark, y, column)
                }
            }
        }
        // The lap max and min group, in the icon's own drawing only: what others pin to stays.
        if (!forPin && today in lapGroup) places = grouped(today, shape, places)
        if (!forPin && aligned(today, variant)) places = alignedPlaces(today, shape, places)
        // The average bar alone: on its family's line, at its own height.
        if (!forPin && today in barAlone) {
            places = alignedPlaces(today, shape, places, keepHeights = true)
        }
        return places
    }

    /**
     * [today]'s drawing where it stands as its family's lap group ([aligned]): the plain one,
     * the sea level for Elevation; `null` otherwise. Only its own drawing: what others pin to
     * keeps [shapeIn].
     */
    private fun alignedShape(today: IconId, variant: Variant): LegendCut.Shape? = when {
        !aligned(today, variant) -> null
        IconFamilies.of(today) == IconFamily.ELEVATION -> plainOf(IconIds.SG_ELEV_SEA)
        today == IconIds.LS_BADGE_VAM -> plainOf(IconIds.CL_VAM_NEEDLE)
        today == IconIds.LS_LAST_DESCENT || today == IconIds.LS_BADGE_DESCENT -> DESCENT_WHOLE
        today in lastLap -> plain(today) ?: shape(today)
        else -> plain(today)
    }

    /**
     * Max and min alone or the lap badge alone where its family's lap group has the mark: the
     * arrow's top on [stemTop], the badge's on the lap badges' line ([lapBadgeY]), both on the
     * family's column line ([familyColumn]); where [keepHeights], only on that line. A lap
     * badge with no lap group in its family (VAM's) stands on the badges' line, as near [shape]
     * as [BADGE_GAP] lets it.
     */
    private fun alignedPlaces(
        today: IconId,
        shape: LegendCut.Shape,
        places: List<Place>,
        keepHeights: Boolean = false,
    ): List<Place> {
        // W/kg is not drawn on its family's bolt: its own line, as with no group.
        val own = "wkg" in today.value
        val nudge = if (own) WKG_NUDGE else 0.0
        val group = (if (own) null else groupOf(today)) ?: return when (today) {
            in lastLap -> lastLapOwn(shape, places, nudge)
            else -> badgeOnLine(shape, places, nudge)
        }
        val column = familyColumn(group.first()) ?: return places
        val badge = group.firstNotNullOfOrNull { id ->
            marks(id).firstOrNull { it.kind == MarkKind.BADGE }
        } ?: return places
        val top = stemTop ?: return places
        val badgeY = lapBadgeY(badge) ?: return places
        return places.map {
            when {
                it.mark.kind in movedKinds -> {
                    val y = if (keepHeights) it.y else top
                    Place(it.mark, y, column - (halfWide(badge) - halfWide(it.mark)))
                }
                it.mark.kind == MarkKind.BADGE -> {
                    Place(it.mark, if (keepHeights) it.y else badgeY, column)
                }
                // A target: its bottom on the lap badges' bottom, centred on their column.
                it.mark.kind == MarkKind.TARGET && !keepHeights -> {
                    val bottom = lapBadgeBottom() ?: return@map it
                    Place(it.mark, bottom - height(it.mark), column)
                }
                // Last lap's check: left edge on the badge's, top [CHECK_DROP] below the stems'.
                today in lastLap -> {
                    val x = column - (halfWide(badge) - halfWide(it.mark))
                    Place(it.mark, top + CHECK_DROP, x)
                }
                else -> it
            }
        }
    }

    /**
     * The family line of [legend]'s icon: where its family's arrows and bars stand centred
     * ([familyColumn]); `null` for a family with no lap group, or before its line is worked out.
     */
    fun familyLine(legend: IconId): Double? {
        val today = byLegend[legend]?.first ?: return null
        val group = groupOf(today) ?: return null
        val column = synchronized(familyColumns) { familyColumns[group.first()] } ?: return null
        val badge = badgeOf(group) ?: return null
        return column - (halfWide(badge) - TIP_WIDE / 2)
    }

    /**
     * The nearest and the farthest a lap group's left edge stands from the box, across the
     * families; `null` until every family's line is worked out.
     */
    fun groupEdges(): kotlin.Pair<Double, Double>? {
        val lefts = lapFamilies.map { group ->
            val column = synchronized(familyColumns) { familyColumns[group.first()] }
                ?: return null
            val badge = badgeOf(group) ?: return null
            column - halfWide(badge)
        }
        return lefts.min() to lefts.max()
    }

    /** The lap group of [today]'s family ([lapFamilies]); `null` if it has none. */
    private fun groupOf(today: IconId): List<IconId>? {
        val family = IconFamilies.of(today) ?: return null
        return lapFamilies.firstOrNull { IconFamilies.of(it.first()) == family }
    }

    /** The lap badge of [group]'s icons. */
    private fun badgeOf(group: List<IconId>): MarkBox? =
        group.firstNotNullOfOrNull { id -> marks(id).firstOrNull { it.kind == MarkKind.BADGE } }

    /**
     * Last lap with no family line: the badge on the badges' line, the check left edge on the
     * badge's and top [CHECK_DROP] below [stemTop], the two as near [shape] as [BADGE_GAP] lets
     * them.
     */
    private fun lastLapOwn(
        shape: LegendCut.Shape,
        places: List<Place>,
        nudge: Double = 0.0,
    ): List<Place> {
        val badge = places.firstOrNull { it.mark.kind == MarkKind.BADGE }?.mark ?: return places
        val badgeY = lapBadgeY(badge) ?: return places
        val top = stemTop ?: return places
        fun at(column: Double) = places.map {
            if (it.mark.kind == MarkKind.BADGE) {
                Place(it.mark, badgeY, column)
            } else {
                Place(it.mark, top + CHECK_DROP, column - (halfWide(badge) - halfWide(it.mark)))
            }
        }
        fun clears(column: Double) = LegendCut.clears(
            shape, at(column).flatMap { standing(it.mark, it.y, it.column) }, BADGE_GAP,
        )
        val bounds = LegendCut.bounds(shape)
        var column = bounds.r + BADGE_GAP + halfWide(badge) + REACH
        while (column - STEP > bounds.l && clears(column - STEP)) column -= STEP
        return at(finer(column - STEP, column, ::clears) + nudge)
    }

    /**
     * [places] with the lap badge on the badges' line, or the lap number its bottom on the
     * badges' bottom, as near [shape] as [BADGE_GAP] lets it.
     */
    private fun badgeOnLine(
        shape: LegendCut.Shape,
        places: List<Place>,
        nudge: Double = 0.0,
    ): List<Place> =
        places.map {
            val y = when (it.mark.kind) {
                MarkKind.BADGE -> lapBadgeY(it.mark)
                MarkKind.NUMBER -> lapBadgeBottom()?.minus(height(it.mark))
                else -> null
            } ?: return@map it
            fun clears(column: Double) =
                LegendCut.clears(shape, standing(it.mark, y, column), BADGE_GAP)
            val bounds = LegendCut.bounds(shape)
            var column = bounds.r + BADGE_GAP + halfWide(it.mark) + REACH
            while (column - STEP > bounds.l && clears(column - STEP)) column -= STEP
            Place(it.mark, y, finer(column - STEP, column, ::clears) + nudge)
        }

    /**
     * The lap badges' top line: [groupRise] below where lap max's arrow top stood with lap max's
     * group centred on [groupMiddle].
     */
    private fun lapBadgeY(badge: MarkBox): Double? {
        val rise = groupRise ?: return null
        val middle = groupMiddle ?: return null
        return middle - (rise + height(badge)) / 2 + rise
    }

    /** The lap badges' bottom line: the drawn badge's bottom ([BADGE_D], 13.788 tall). */
    private fun lapBadgeBottom(): Double? {
        val badge = badgeOf(lapFamilies.first()) ?: return null
        return lapBadgeY(badge)?.plus(BADGE_TALL)
    }

    /**
     * The group's stem (the max or min arrow, or the average bar) and lap badge where they stand
     * at [column]: the stem's left tip on the badge's left edge (as lap max speed has them); the
     * badge's top [groupRise] below where lap max's arrow top stood with lap max's group centred
     * on [groupMiddle], so every lap badge stands on one line; every stem's top on [stemTop].
     * `null` without a stem or a badge.
     */
    private fun groupAt(places: List<Place>, column: Double): kotlin.Pair<Place, Place>? {
        val stem = places.firstOrNull { it.mark.kind in movedKinds } ?: return null
        val badge = places.firstOrNull { it.mark.kind == MarkKind.BADGE } ?: return null
        val badgeY = lapBadgeY(badge.mark) ?: return null
        val stemY = stemTop ?: return null
        val shift = halfWide(badge.mark) - halfWide(stem.mark)
        return Place(stem.mark, stemY, column - shift) to Place(badge.mark, badgeY, column)
    }

    /**
     * The nearest column where [today]'s group ([groupAt]) keeps [BADGE_GAP] from its own shape
     * on the real outlines; `null` if it has no group.
     */
    private fun ownColumn(today: IconId): Double? {
        val shape = shapeIn(today, Variant.CENTRE) ?: return null
        val places = finalPlaces(today, Variant.CENTRE, shape, forPin = true)
        fun clears(column: Double): Boolean {
            val (stem, badge) = groupAt(places, column) ?: return true
            val marks = standing(stem.mark, stem.y, stem.column) +
                standing(badge.mark, badge.y, badge.column)
            return LegendCut.clears(shape, marks, BADGE_GAP)
        }
        groupAt(places, 0.0) ?: return null
        val bounds = LegendCut.bounds(shape)
        var column = bounds.r + BADGE_GAP + REACH
        while (column - STEP > bounds.l && clears(column - STEP)) column -= STEP
        return finer(column - STEP, column, ::clears)
    }

    /**
     * [today]'s family's column line ([lapFamilies]): the farthest any of them needs, so each
     * keeps at least [BADGE_GAP] and the arrows and bars stand on one line. Worked out once.
     */
    private fun familyColumn(today: IconId): Double? {
        synchronized(familyColumns) { familyColumns[today]?.let { return it } }
        val family = lapFamilies.firstOrNull { today in it } ?: return null
        val nudge = family.firstNotNullOfOrNull { GROUP_NUDGES[it] } ?: 0.0
        val column = family.mapNotNull(::ownColumn).maxOrNull()?.plus(nudge) ?: return null
        synchronized(familyColumns) { family.forEach { familyColumns[it] = column } }
        return column
    }

    private val familyColumns = HashMap<IconId, Double>()

    /** How much farther Speed's and Cadence's groups stand than [BADGE_GAP], in units. */
    private val GROUP_NUDGES: Map<IconId, Double> = mapOf(
        IconIds.LS_BADGE_MAX_SPEED to 0.5,
        IconIds.LS_TOP_MAX_CADENCE to 0.8,
    )

    /** Lap max, min or average with the bar as one group ([groupAt]) on its family's line. */
    private fun grouped(today: IconId, shape: LegendCut.Shape, places: List<Place>): List<Place> {
        val column = familyColumn(today) ?: return places
        val (stem, badge) = groupAt(places, column) ?: return places
        if (today in MEASURED) {
            Log.d(TAG, "group ${today.value} stem " + String.format(Locale.ROOT,
                "%.2f..%.2f badge %.2f", stem.y, stem.y + height(stem.mark), badge.y))
        }
        return places.map {
            when {
                it.mark.kind in movedKinds -> stem
                it.mark.kind == MarkKind.BADGE -> badge
                else -> it
            }
        }
    }

    /** The line every group's stem tops ([groupAt]): the whole crank's top ([crankWhole]). */
    private val stemTop: Double? by lazy {
        shapeIn(IconIds.LS_TOP_MAX_CADENCE, Variant.CENTRE)?.let(LegendCut::bounds)?.t
    }

    /**
     * The line lap max's group was centred on, which sets where every lap badge stands
     * ([groupAt]): halfway between the middles of lap max speed's and lap max heart rate's
     * shapes.
     */
    private val groupMiddle: Double? by lazy {
        fun middle(id: IconId) = shapeIn(id, Variant.CENTRE)
            ?.let(LegendCut::bounds)?.let { (it.t + it.b) / 2 }
        val speed = middle(IconIds.LS_BADGE_MAX_SPEED) ?: return@lazy null
        val heart = middle(IconIds.LS_TOP_MAX_HEART) ?: return@lazy null
        (speed + heart) / 2
    }

    /**
     * How far below the arrow's top the badge's top stands in [grouped]: the badge's top in lap
     * max heart rate less the arrow's top in lap max speed.
     */
    private val groupRise: Double? by lazy {
        fun top(id: IconId, kind: MarkKind) = shapeIn(id, Variant.CENTRE)
            ?.let { finalPlaces(id, Variant.CENTRE, it, forPin = true) }
            ?.firstOrNull { it.mark.kind == kind }?.y
        val arrow = top(IconIds.LS_BADGE_MAX_SPEED, MarkKind.TRIANGLE) ?: return@lazy null
        val badge = top(IconIds.LS_TOP_MAX_HEART, MarkKind.BADGE) ?: return@lazy null
        badge - arrow
    }

    /**
     * The column nearest [shape] where [mark] at [y] keeps [gap] from it on their real outlines,
     * from [start]: out from [start] until it does, then, unless [keep], in while it still does.
     */
    private fun nearest(
        shape: LegendCut.Shape,
        mark: MarkBox,
        y: Double,
        start: Double,
        gap: Float,
        keep: Boolean = false,
    ): Double {
        fun clears(column: Double) = LegendCut.clears(shape, standing(mark, y, column), gap)
        var column = start
        if (!clears(column)) {
            while (!clears(column) && column < start + REACH) column += STEP
            return finer(column - STEP, column, ::clears)
        }
        if (keep) return column
        while (column - STEP >= start - REACH && clears(column - STEP)) column -= STEP
        return finer(column - STEP, column, ::clears)
    }

    /**
     * The nearest column between [near], where the mark does not clear, and [far], where it
     * does, to [FINE] units: halving the step.
     */
    private fun finer(near: Double, far: Double, clears: (Double) -> Boolean): Double {
        var lo = near
        var hi = far
        while (hi - lo > FINE) {
            val mid = (lo + hi) / 2
            if (clears(mid)) hi = mid else lo = mid
        }
        return hi
    }

    /** The real outline gap Heart rate's [mark] keeps: Speed's for its kind; `null` to keep. */
    private fun gapOf(mark: MarkBox): Float? = when (mark.kind) {
        MarkKind.BAR, MarkKind.TRIANGLE -> MARK_GAP
        MarkKind.BADGE, MarkKind.TARGET -> BADGE_GAP
        else -> null
    }

    /** [today]'s shape in [variant]: the plain bolt, the top-line crank, or its own. */
    private fun shapeIn(today: IconId, variant: Variant): LegendCut.Shape? {
        val whole = when {
            today in elevationWhole -> plainOf(IconIds.SG_ELEV_SEA)
            today in crankWhole || today in boltWhole -> plain(today)
            today in plainAtBottom && variant == Variant.CENTRE -> plain(today)
            today in cadenceMaxMin && variant == Variant.TOP -> topCrank(today)
            else -> null
        }
        return whole ?: shape(today)
    }

    /** Where each of [today]'s marks stands in [variant] beside [shape], top to bottom. */
    private fun places(
        today: IconId,
        variant: Variant,
        shape: LegendCut.Shape,
        raw: Boolean = false,
    ): List<Place> {
        val marks = marks(today)
        val tall = marks.sumOf(::height) + STACK_GAP * (marks.size - 1)
        val bounds = LegendCut.bounds(shape)
        val centred = (bounds.t + bounds.b) / 2 - tall / 2
        // Heart rate's max and min stand on their shape's top or bottom, as their mark today;
        // the Sun icons' column starts on their shape's top, or ends on its bottom; the average
        // bar alone centres on the lap groups' line, the same for every icon ([groupMiddle]);
        // the rest start on the box's top line, or centre on the shape.
        val first = when {
            today in barAlone -> (groupMiddle ?: (bounds.t + bounds.b) / 2) - tall / 2
            today in speedLapTop && variant == Variant.TOP -> bounds.t
            today in heartMaxMin -> if (markOnTop(today)) bounds.t else bounds.b - tall
            today in ends -> if (variant == Variant.TOP) bounds.t else bounds.b - tall
            variant == Variant.TOP -> TOP_LINE
            else -> centred
        }
        val column = when (today) {
            // Both ends on one line: the nearer column that clears the shape in both.
            in sameLine -> maxOf(
                clearColumn(shape, marks, bounds.t, least = null),
                clearColumn(shape, marks, bounds.b - tall, least = null),
            )
            in hugs -> clearColumn(shape, marks, first, least = null)
            in keepsWhole -> clearColumn(shape, marks, first, least = COLUMN_X)
            else -> COLUMN_X
        }
        var y = first
        val places = marks.map { mark ->
            Place(mark, y, column).also { y += height(mark) + STACK_GAP }
        }
        if (raw || today !in exactFit) return places
        // Heart rate's marks keep Speed's gaps on the real outlines; its lap badge stands centred
        // on the last-lap check's column, never nearer than its gap.
        return places.map {
            // The last-lap check stands centred on the lap badge's column ([checkColumn] and the
            // badge's nudge), its top level with lap max heart rate's arrow ([lapTop]).
            if (it.mark.kind == MarkKind.CHECK && today in heartLap) {
                val column = checkColumn?.let { c -> c + HEART_BADGE_NUDGE } ?: it.column
                return@map Place(it.mark, lapTop ?: it.y, column)
            }
            val gap = gapOf(it.mark) ?: return@map it
            val lap = it.mark.kind == MarkKind.BADGE && today in heartLap
            val check = if (lap) checkColumn else null
            val column = when {
                check != null -> {
                    nearest(shape, it.mark, it.y, check + HEART_BADGE_NUDGE, gap, keep = true)
                }
                // Max and min: on one line at the heart's top and at its bottom, the top's.
                today in heartMaxMin -> {
                    val bounds = LegendCut.bounds(shape)
                    val tall = height(it.mark)
                    maxOf(
                        nearest(shape, it.mark, bounds.t, it.column, gap),
                        nearest(shape, it.mark, bounds.b - tall, it.column, gap),
                    )
                }
                else -> nearest(shape, it.mark, it.y, it.column, gap)
            }
            Place(it.mark, it.y, column)
        }
    }

    /**
     * The column of last lap heart rate's check: the max and min arrows' line ([minMaxColumn]),
     * or out from it until the check keeps [MARK_GAP] from the heart. Heart rate's lap badges
     * stand centred on it.
     */
    private val checkColumn: Double? by lazy {
        val id = IconIds.LS_PAST_CHECK_HEART
        val shape = shapeIn(id, Variant.CENTRE) ?: return@lazy null
        val check = places(id, Variant.CENTRE, shape, raw = true)
            .firstOrNull { it.mark.kind == MarkKind.CHECK } ?: return@lazy null
        val line = minMaxColumn ?: return@lazy check.column
        nearest(shape, check.mark, lapTop ?: check.y, line, MARK_GAP, keep = true)
    }

    /** The top of lap max heart rate's arrow: last lap heart rate's check shares it. */
    private val lapTop: Double? by lazy {
        val id = IconIds.LS_TOP_MAX_HEART
        shapeIn(id, Variant.CENTRE)?.let { places(id, Variant.CENTRE, it, raw = true) }
            ?.firstOrNull { it.mark.kind == MarkKind.TRIANGLE }?.y
    }

    /** Heart rate's max and min arrows' column line, the same at the top and the bottom. */
    private val minMaxColumn: Double? by lazy {
        val id = IconIds.SP_TR_MAX_HEART
        shapeIn(id, Variant.TOP)?.let { places(id, Variant.TOP, it) }
            ?.firstOrNull { it.mark.kind == MarkKind.TRIANGLE }?.column
    }

    /**
     * The column centre line where every one of [marks], stacked from [first], keeps [GAP] from
     * [shape] across its whole height and [GAP] above and below, so the cut takes nothing: at
     * [least] or right of it, or anywhere where [least] is `null` ([COLUMN_X] if no mark has the
     * shape at its height).
     */
    private fun clearColumn(
        shape: LegendCut.Shape,
        marks: List<MarkBox>,
        first: Double,
        least: Double?,
    ): Double {
        var y = first
        var need: Double? = null
        marks.forEach { mark ->
            val right = LegendCut.right(shape, y - GAP, y + height(mark) + GAP)
            if (right != null) {
                need = maxOf(need ?: right, right + GAP + halfWide(mark) + CLEAR)
            }
            y += height(mark) + STACK_GAP
        }
        val found = need ?: return least ?: COLUMN_X
        return if (least == null) found else maxOf(least, found)
    }

    /** Half of how wide [mark] stands in the column. */
    private fun halfWide(mark: MarkBox): Double = when (mark.kind) {
        MarkKind.BAR, MarkKind.TRIANGLE, MarkKind.ARROW -> TIP_WIDE / 2
        else -> mark.box.width / 2
    }

    /** Whether [id] has the average bar. */
    private fun hasBar(id: IconId): Boolean = marks(id).any { it.kind == MarkKind.BAR }

    /** Whether [id]'s one mark is of [kind]. */
    private fun only(id: IconId, kind: MarkKind): Boolean =
        marks(id).let { it.size == 1 && it[0].kind == kind }

    /** Whether [id]'s first mark stands above the box's middle today. */
    private fun markOnTop(id: IconId): Boolean =
        marks(id).firstOrNull()?.box?.let { (it.t + it.b) / 2 < MIDDLE } ?: true

    /** The 38-unit box's middle, in units. */
    private const val MIDDLE = 19.0

    /**
     * The real outline gaps Speed's marks keep, measured in the app: the average bar's and the
     * arrows', and the lap badge's. Heart rate's marks keep the same ([gapOf]).
     */
    const val MARK_GAP = 2.55f
    const val BADGE_GAP = 3.07f

    /** How far right of the last-lap check's centre Heart rate's lap badge stands, in units. */
    private const val HEART_BADGE_NUDGE = 0.5

    /** [nearest]'s step, how far it looks, and how finely it ends, in units. */
    private const val STEP = 0.25
    private const val REACH = 8.0
    private const val FINE = 0.01

    /** The icons whose real outline gaps are logged, to compare Speed and Heart rate. */
    private val MEASURED: Set<IconId> = setOf(
        IconIds.AC_AVG_TIPS_SPEED, IconIds.SP_TR_MAX_SPEED, IconIds.SP_TR_MIN_SPEED,
        IconIds.SP_BRC75_MAX_SPEED, IconIds.LS_BADGE_MAX_SPEED, IconIds.LS_BADGE_SPEED,
        IconIds.LS_BADGE_AVG_SPEED, IconIds.LS_PAST_CHECK_SPEED,
        IconIds.AC_AVG_TIPS_HEART, IconIds.SP_TR_MAX_HEART, IconIds.SP_BR_MIN_HEART,
        IconIds.SP_TR_MIN_HEART, IconIds.SP_BR_MAX_HEART,
        IconIds.LS_TOP_MAX_HEART, IconIds.LS_BADGE_HEART, IconIds.WK_TGT_MOD_14_BR_HEART,
        IconIds.LS_BADGE_AVG_HEART, IconIds.LS_PAST_CHECK_HEART,
        IconIds.LS_BADGE_MAX_BOLT, IconIds.LS_TOP_MAX_CADENCE, IconIds.LS_BADGE_MAX_ELEV,
        IconIds.LS_BADGE_MIN_ELEV, IconIds.LS_BADGE_AVG_BOLT, IconIds.LS_BADGE_AVG_CADENCE,
        IconIds.LS_BADGE_AVG_ELEV, IconIds.SP_TRC_MAX_BOLT, IconIds.SP_TRK_MAX_CADENCE,
        IconIds.AC_AVG_TIPS_BOLT, IconIds.AC_AVG_TIPS_CADENCE, IconIds.LS_BADGE_VAM,
        IconIds.LS_PAST_CHECK_BOLT, IconIds.LS_LAST_CADENCE, IconIds.LS_PAST_CHECK_TIMER,
        IconIds.LS_LAST_ASCENT, IconIds.LS_LAST_DESCENT, IconIds.LS_LAST_DISTANCE,
        IconIds.LS_LAST_WKG_WEIGHT,
        IconIds.LS_BADGE_BOLT, IconIds.LS_BADGE_CADENCE, IconIds.LS_BADGE_ELEV,
        IconIds.LS_NOTCH_TIMER, IconIds.LS_BADGE_DISTANCE, IconIds.LS_BADGE_ASCENT,
        IconIds.LS_BADGE_DESCENT, IconIds.LS_WKG_WEIGHT, IconIds.LS_NO_HASH,
    )

    /** Where Heart rate's lap badge and target stand ([heartTarget]). */
    private val LAP_MAX_HEART = IconIds.LS_TOP_MAX_HEART

    /**
     * Cadence's max or min [today] as its top-right drawing has the crank: the top arm cut
     * straight under the old mark, the mark taken out, and not swapped for the plain crank.
     */
    private fun topCrank(today: IconId): LegendCut.Shape? {
        val max = "max" in today.value
        val top = if (max) IconIds.SP_TRK_MAX_CADENCE else IconIds.SP_TRK_MIN_CADENCE
        val drawing = IconPathsGen.of(top) ?: return null
        val paint = drawing.paint as? IconPaint.Fill ?: return null
        return LegendCut.shape(
            LegendCut.Shape(drawing.d, paint.evenOdd),
            marks(top).flatMap(::shapesWhereTheyStand),
            plain = null,
        )
    }

    /** The plain drawing [today] stands on ([PlainTwin]), whole; `null` if it has none. */
    private fun plain(today: IconId): LegendCut.Shape? = PlainTwin.of(today)?.let(::plainOf)

    /** [id]'s drawing whole. */
    private fun plainOf(id: IconId): LegendCut.Shape? = IconPathsGen.of(id)?.let {
        LegendCut.Shape(it.d, (it.paint as? IconPaint.Fill)?.evenOdd == true)
    }

    /** [today]'s shape without its marks, made once. */
    private fun shape(today: IconId): LegendCut.Shape? {
        synchronized(shapes) { shapes[today]?.let { return it } }
        val drawing = IconPathsGen.of(today) ?: return null
        val paint = drawing.paint as? IconPaint.Fill ?: return null
        val plain = PlainTwin.of(today)?.let(IconPathsGen::of)?.let {
            LegendCut.Shape(it.d, (it.paint as? IconPaint.Fill)?.evenOdd == true)
        }
        if (today in plainWhole && plain != null) {
            synchronized(shapes) { shapes[today] = plain }
            return plain
        }
        val shape = LegendCut.shape(
            LegendCut.Shape(drawing.d, paint.evenOdd),
            marks(today).flatMap(::shapesWhereTheyStand),
            plain,
        )
        synchronized(shapes) { shapes[today] = shape }
        return shape
    }

    /** [id]'s marks, top to bottom; the average bar alone's its own copy ([longBars]). */
    private fun marks(id: IconId): List<MarkBox> = longBars[id] ?: anatomy(id)

    /** [id]'s marks as the anatomy has them, top to bottom. */
    private fun anatomy(id: IconId): List<MarkBox> =
        IconAnatomyGen.of(id)?.marks.orEmpty().sortedBy { it.box.t }

    /** Whether [mark] is the average bar alone's ([longBars]). */
    private fun isLong(mark: MarkBox): Boolean = mark in longBarSet

    /** How tall [mark] stands in the column. */
    private fun height(mark: MarkBox): Double = when (mark.kind) {
        MarkKind.BAR -> if (isLong(mark)) BAR_ALONE_LONG else ARROW_LONG
        MarkKind.TRIANGLE, MarkKind.ARROW -> ONE_TIP_LONG
        else -> mark.box.height
    }

    /** [mark]'s shapes where the icon has them today; the badge from its stand-in path. */
    private fun shapesWhereTheyStand(mark: MarkBox): List<LegendCut.Shape> =
        if (mark.kind == MarkKind.BADGE) {
            listOf(LegendCut.Shape(SvgShift.shift(BADGE_TODAY_D, mark.box.l, mark.box.t), false))
        } else {
            mark.shapes.map { LegendCut.Shape(it.d, it.evenOdd) }
        }

    /**
     * [mark]'s shapes in the column, its top at [top]: the bar an arrow with two tips, the max
     * and min triangles and the sunrise and sunset arrows one arrow with one tip, the rest moved
     * as they are.
     */
    private fun standing(mark: MarkBox, top: Double, column: Double): List<LegendCut.Shape> {
        val left = column - mark.box.width / 2
        val arrowLeft = column - TIP_WIDE / 2
        return when (mark.kind) {
            MarkKind.BAR -> {
                val arrow = arrow(arrowLeft, top, height(mark), up = true, down = true)
                listOf(LegendCut.Shape(arrow, false))
            }
            MarkKind.TRIANGLE, MarkKind.ARROW -> {
                val up = pointsUp(mark)
                val arrow = arrow(arrowLeft, top, ONE_TIP_LONG, up = up, down = !up)
                listOf(LegendCut.Shape(arrow, false))
            }
            MarkKind.BADGE -> listOf(LegendCut.Shape(SvgShift.shift(BADGE_D, left, top), false))
            else -> mark.shapes.map {
                val moved = SvgShift.shift(it.d, left - mark.box.l, top - mark.box.t)
                LegendCut.Shape(moved, it.evenOdd)
            }
        }
    }

    /**
     * Whether a max or min triangle or a sunrise or sunset arrow points up: its path starts at
     * its apex, in the middle of its box, where one pointing down starts at a corner.
     */
    private fun pointsUp(mark: MarkBox): Boolean {
        val first = mark.shapes.firstOrNull()?.d ?: return true
        val x = Regex("-?\\d*\\.?\\d+").find(first)?.value?.toDouble() ?: return true
        return kotlin.math.abs(x - (mark.box.l + mark.box.r) / 2) < CENTRE_TOLERANCE
    }

    /**
     * A standing arrow [h] tall, its box's top left corner at ([x], [y]): a tip at the top where
     * [up], at the bottom where [down], a flat end where it has none.
     */
    private fun arrow(x: Double, y: Double, h: Double, up: Boolean, down: Boolean): String {
        val w = TIP_WIDE
        val l = (w - SHAFT) / 2
        val r = w - l
        val top = if (up) {
            "M0,$TIP_DEEP L${w / 2},0 L$w,$TIP_DEEP L$r,$TIP_DEEP "
        } else {
            "M$l,0 L$r,0 "
        }
        val bottom = if (down) {
            "L$r,${h - TIP_DEEP} L$w,${h - TIP_DEEP} L${w / 2},$h L0,${h - TIP_DEEP} " +
                "L$l,${h - TIP_DEEP} "
        } else {
            "L$r,$h L$l,$h "
        }
        val back = if (up) "L$l,${TIP_DEEP}Z" else "Z"
        return SvgShift.shift((top + bottom + back).replace(" ", ""), x, y)
    }

    /**
     * The generated choices with the legend icons of [variant]: an icon with a mark is a choice
     * of one drawing, its legend icon; a choice's drawings are their legend icons.
     */
    fun choices(variant: Variant): IconChoices = object : IconChoices {
        override fun of(id: IconId): IconChoice? {
            fun swap(drawing: IconId) =
                if (drawing in withMarks) legend(drawing, variant) else drawing
            if (id in withMarks) return IconChoice.Bar(off = swap(id), on = swap(id))
            return when (val choice = IconChoicesGen.of(id)) {
                is IconChoice.Bar -> IconChoice.Bar(off = swap(choice.off), on = swap(choice.on))
                is IconChoice.Marks -> IconChoice.Marks(
                    perCategory = swap(choice.perCategory),
                    top = swap(choice.top),
                    bottom = swap(choice.bottom),
                )
                null -> null
            }
        }
    }
}

/**
 * Moves SVG path data written in absolute `M`, `L`, `H`, `V`, `C`, `A` and `Z` commands: plain
 * text, no path parser (module rule 7 keeps that out of `:app`).
 */
object SvgShift {
    /** An arc's seven numbers, and where its end point's two are among them. */
    private const val ARC = 7
    private const val ARC_X = 5
    private const val ARC_Y = 6

    private val token = Regex("[MLHVCAZ]|-?\\d*\\.?\\d+(?:[eE]-?\\d+)?")

    fun shift(d: String, dx: Double, dy: Double): String {
        val out = StringBuilder()
        var command = 'M'
        var index = 0
        for (match in token.findAll(d)) {
            val t = match.value
            if (t.length == 1 && t[0].isLetter()) {
                command = t[0]
                index = 0
                out.append(t)
                continue
            }
            val v = t.toDouble()
            val moved = when (command) {
                'H' -> v + dx
                'V' -> v + dy
                'M', 'L', 'C' -> if (index % 2 == 0) v + dx else v + dy
                // An arc: radii, turn and two flags stay; only its end point moves.
                'A' -> when (index % ARC) {
                    ARC_X -> v + dx
                    ARC_Y -> v + dy
                    else -> v
                }
                else -> throw IllegalArgumentException("command $command in $d")
            }
            if (index > 0) out.append(',')
            out.append(num(moved))
            index++
        }
        return out.toString()
    }

    /** [v] to 3 places, without a trailing `.0`. */
    fun num(v: Double): String {
        val r = Math.round(v * 1000) / 1000.0
        return if (r == Math.floor(r)) r.toLong().toString() else r.toString()
    }
}

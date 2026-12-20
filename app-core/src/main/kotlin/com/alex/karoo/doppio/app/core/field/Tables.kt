package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId

// The table types of the field. Their rows are generated into field/gen/.

/**
 * The field's design tokens: the groups `proposal`, `type`, `colors` and `page` of the token
 * file, plus [tokenHash].
 *
 * The mirror rule, which the generator keeps:
 *
 * - One property per kept key of a group, named exactly as the key, holding the unwrapped
 *   `value`. Notes, `status` and `source` leaves and the dropped keys are left out.
 * - A number is a Double, or an Int when every value of that key is whole. A string is a
 *   String (colours stay "#RRGGBB"). An array is a List.
 * - An object is a data class nested in its parent's class, named after its key with the first
 *   letter upper-cased. [Colors.light] and [Colors.dark] share one class, [Colors.ThemeColors].
 * - An object whose keys are not all Kotlin identifiers (digits, zone counts, page grids) is a
 *   `Map<String, T>`. Its entries share one class; a key that only some entries hold is
 *   nullable, `null` where it is absent ([Page.PageLayout]).
 */
data class FieldTokens(
    val proposal: Proposal,
    val type: Type,
    val colors: Colors,
    val page: Page,
    val tokenHash: String,
) {
    data class Proposal(
        val secRatio: Double,
        val secRatioSmaller: Double,
        val iconInkLeft: Int,
        val gapRatio: Double,
        val gapMin: Int,
        val step1Min: Double,
        val step3Min: Double,
        val labelMinScale: Double,
        val zoneChip: ZoneChip,
        val labelBothFullMin: Double,
    ) {
        data class ZoneChip(
            val caps: Double,
            val padX: Double,
            val gap: Double,
            val barW: Double,
            val barGap: Double,
            val edge: Double,
            val edgeDarken: Double,
            val radius: Double,
            val weight: Int,
            val heavy: Double,
        )
    }

    data class Type(
        val number: Number,
        val label: Label,
        val empty: Empty,
    ) {
        data class Number(
            val nativeFamily: String,
            val standIn: String,
            val standInWeight: Int,
            val standInSize: Int,
            val letterSpacing: Double,
            val digitHeight: Double,
            val digitAdvance: Double,
            val periodAdvance: Double,
            val colonAdvance: Double,
            val otherAdvance: Double,
            val rightBearing: Map<String, Double>,
            val dot: Dot,
        ) {
            data class Dot(
                val w: Double,
                val h: Double,
                val bottom: Double,
                val colonBottom: Double,
                val r: Double,
            )
        }

        data class Label(
            val family: String,
            val weight: Int,
            val capsRatio: Double,
            val letterSpacing: Int,
            val transform: String,
            val iconGap: Int,
        )

        data class Empty(
            val caps: Int,
            val weight: Int,
            val insetOff: Int,
        )
    }

    data class Colors(
        val light: ThemeColors,
        val dark: ThemeColors,
        val zones: Zones,
    ) {
        data class ThemeColors(
            val pageNoBoundaries: String,
            val cell: String,
            val border: String,
            val text: String,
            val iconIdle: String,
            val secondary: String,
            val dialTrack: String,
        )

        data class Zones(
            val colours: List<String>,
            val used: Map<String, List<Int>>,
        )
    }

    data class Page(
        val top: Int,
        val columns: List<List<Int>>,
        val fullWidth: List<Int>,
        val cornerRadius: Int,
        val borderWidth: Int,
        val layouts: Layouts,
    ) {
        data class Layouts(
            val on: Map<String, PageLayout>,
            val off: Map<String, PageLayout>,
        )

        data class PageLayout(
            val h: Int,
            val tops: List<Int>,
            val columns: List<List<Int>>? = null,
            val full: List<Int>? = null,
        )
    }
}

/** The Karoo cells, one row each. [byKey] returns `null` for an unknown key. */
interface CellTable {
    val all: List<CellMetrics>
    fun byKey(key: String): CellMetrics?
}

/**
 * The top and bottom of a drawing's whole ink, marks included, in the units of its 38-unit box.
 * A mark may reach past the box: the ink runs from -2 to 39 in today's set, from -4.75 to 40 in
 * Baseline's own ([BaselineIcons]). [of] is `null` for an id without a drawing, a choice id among
 * them: the engine places a choice id first ([place]).
 */
interface IconInk {
    fun of(id: IconId): InkBox?

    /**
     * The ink of the shape alone, where the drawing is placed: its marks left out, and the
     * shape as its plain icon draws it (a cut round a mark undone, the bolt whole under the
     * average bar, the route to DISTANCE's end dot). A marked icon sits where its plain icon
     * does. Without marks it is [of].
     */
    fun shapeOf(id: IconId): InkBox? = of(id)

    /**
     * How wide the drawing is, in the units of its 38-unit height, where it is wider than its
     * square: a Header drawing with its legend column ([HeaderIcon.width]). `null` for the square,
     * every drawing of today's set and of Baseline's among them: a mark that reaches past the box
     * is not counted.
     */
    fun widthOf(id: IconId): Double? = null
}

/**
 * [table] with every answer kept, both kinds. A generated table answers by going through its
 * drawings one by one, and a fit asks the same few drawings many times: the engine wraps its
 * table in one for every layout. Not thread-safe: it belongs to one `FieldEngine`, whose calls
 * never overlap.
 */
internal class KeptIconInk(private val table: IconInk) : IconInk {
    private val inks = HashMap<IconId, Any>()
    private val shapes = HashMap<IconId, Any>()

    override fun of(id: IconId): InkBox? = kept(inks, id) { table.of(id) }

    override fun shapeOf(id: IconId): InkBox? = kept(shapes, id) { table.shapeOf(id) }

    override fun widthOf(id: IconId): Double? = table.widthOf(id)

    private inline fun kept(
        map: HashMap<IconId, Any>,
        id: IconId,
        answer: () -> InkBox?,
    ): InkBox? {
        val known = map[id]
        if (known != null) return known as? InkBox
        return answer().also { map[id] = it ?: NoDrawing }
    }

    /** What is kept for an id without a drawing: a map holds no `null`. */
    private object NoDrawing
}

/** One row of [IconInk]: the ink top and the ink bottom, in 38 units. */
data class InkBox(val top: Double, val bottom: Double)

/** A value icon with one drawing per setting of Style › Icons. */
sealed interface IconChoice {
    /** Icon marks: the drawing under Per category, Top and Bottom. */
    data class Marks(val perCategory: IconId, val top: IconId, val bottom: IconId) : IconChoice

    /** Lap average bar: the drawing without and with the bar. */
    data class Bar(val off: IconId, val on: IconId) : IconChoice
}

/** The choice ids of the value icons. [of] is `null` for an id with one drawing. */
interface IconChoices {
    fun of(id: IconId): IconChoice?
}

/**
 * One drawing of Header's own icon set (KE-141): a value icon whose marks stand in a legend column
 * right of its shape, on lines every icon shares, the shape drawn whole. [id] is its own id, never
 * a drawing of today's set; [ink] and [shape] are its rows as [IconInk] gives them; [width] is the
 * box's width in the units of its 38-unit height, the legend included ([IconInk.widthOf]);
 * [check]: a last-lap drawing, whose check stands apart, so the second icon's one place per cell
 * leaves it out ([reach]).
 */
data class HeaderIcon(
    val id: IconId,
    val ink: InkBox,
    val shape: InkBox,
    val width: Double,
    val check: Boolean,
)

/**
 * Header's icon set, generated from the design's Header legend: [of] is the Header twin of a
 * drawing of today's set, `null` for a drawing without marks, which Header draws as it is; [zone]
 * is the twin a heart-rate zone's second value draws (the heart with three rising bars), `null`
 * for any other drawing. Baseline never reads it: it has its own set ([BaselineIcons]).
 */
interface HeaderIcons {
    val all: List<HeaderIcon>
    fun of(drawing: IconId): HeaderIcon?
    fun zone(drawing: IconId): HeaderIcon?
}

/**
 * The drawing Header shows for [id]: a mark's Top drawing (Header has no Per category and no
 * Bottom), the lap average bar as [lapAvgBar] says, then its Header twin where it has one.
 */
fun HeaderIcons.place(choices: IconChoices, id: IconId, lapAvgBar: Boolean): IconId {
    val drawing = choices.place(id, MarkPlace.TOP, lapAvgBar)
    return of(drawing)?.id ?: drawing
}

/**
 * [place] for the icon of a zone: the zone twin of its drawing where it has one (the heart with
 * its bars), else the drawing Header shows for any other value.
 */
fun HeaderIcons.placeZone(choices: IconChoices, id: IconId, lapAvgBar: Boolean): IconId =
    zone(choices.place(id, MarkPlace.TOP, lapAvgBar))?.id ?: place(choices, id, lapAvgBar)

/**
 * How far Header's drawings reach, in units: the most any ink reaches above its shape's centre
 * plus the most any reaches below it, the last-lap drawings left out ([HeaderIcon.check]). A
 * drawing without marks reaches no further than its shape, never past the tallest.
 */
fun HeaderIcons.reach(): Double {
    var above = 0.0
    var below = 0.0
    all.filterNot { it.check }.forEach {
        val centre = (it.shape.top + it.shape.bottom) / 2
        above = maxOf(above, centre - it.ink.top)
        below = maxOf(below, it.ink.bottom - centre)
    }
    return above + below
}

/**
 * One drawing of Baseline's own icon set (KE-145): a value icon whose marks stand above and below
 * its shape, each kind in one place, the shape giving way where they meet. [id] is its own id,
 * never a drawing of today's set; [ink] and [shape] are its rows as [IconInk] gives them. The
 * marks reach past the box, up to 4.75 units above it, 3.12 right of it and 2 below it; the box
 * stays square, so no text and no other icon moves for them.
 */
data class BaselineIcon(val id: IconId, val ink: InkBox, val shape: InkBox)

/**
 * Baseline's icon set, generated from the design's Baseline legend: [of] is the Baseline twin of a
 * drawing of today's set, `null` for a drawing without marks, which Baseline draws as it is.
 * Header reads it only beside a wind dial or a gear ladder, whose pair is a Baseline pair.
 */
interface BaselineIcons {
    val all: List<BaselineIcon>
    fun of(drawing: IconId): BaselineIcon?
}

/**
 * The drawing Baseline shows for [id]: a mark's Top drawing, as every mark has one place, the lap
 * average bar as [lapAvgBar] says, then its Baseline twin where it has one.
 */
fun BaselineIcons.place(choices: IconChoices, id: IconId, lapAvgBar: Boolean): IconId {
    val drawing = choices.place(id, MarkPlace.TOP, lapAvgBar)
    return of(drawing)?.id ?: drawing
}

/**
 * [table] with the drawings of both legends answered first: Header's ([header]) ink, shape and
 * width, Baseline's ([baseline]) ink and shape. Today's drawings keep [table]'s rows.
 */
class LegendInk(
    header: HeaderIcons,
    baseline: BaselineIcons,
    private val table: IconInk,
) : IconInk {
    private val inks: Map<IconId, InkBox> =
        header.all.associate { it.id to it.ink } + baseline.all.associate { it.id to it.ink }
    private val shapes: Map<IconId, InkBox> =
        header.all.associate { it.id to it.shape } + baseline.all.associate { it.id to it.shape }
    private val widths: Map<IconId, Double> = header.all.associate { it.id to it.width }

    override fun of(id: IconId): InkBox? = inks[id] ?: table.of(id)

    override fun shapeOf(id: IconId): InkBox? = shapes[id] ?: table.shapeOf(id)

    override fun widthOf(id: IconId): Double? = widths[id] ?: table.widthOf(id)
}

/**
 * The drawing [id] stands for under [markPlace] and [lapAvgBar]. An id without a choice is
 * itself. Every reader of an icon's ink or path places the id first.
 */
fun IconChoices.place(id: IconId, markPlace: MarkPlace, lapAvgBar: Boolean): IconId =
    when (val c = of(id)) {
        null -> id
        is IconChoice.Marks -> when (markPlace) {
            MarkPlace.PER_CATEGORY -> c.perCategory
            MarkPlace.TOP -> c.top
            MarkPlace.BOTTOM -> c.bottom
        }
        is IconChoice.Bar -> if (lapAvgBar) c.on else c.off
    }

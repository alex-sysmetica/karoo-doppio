package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId

/**
 * A display list: [ops] are drawn in list order by one loop. The painter decides nothing and
 * measures nothing. A plan holds no colour value and no Android type, so tests compare it as
 * data.
 *
 * [w], [h]: the cell's size; for a zone-chip plan, the size of the chip box.
 *
 * [headerBandPx] is `ceil(B)`, with `B` the largest ink bottom among the header ops. It is 0 for
 * an unset tile, and when the main value's ink top is above `B`. A glyph's ink includes its
 * [DrawOp.Glyph.stroke]. A layout object writes 0, and `FieldEngine` replaces it in every plan it
 * returns. 0 means "do not split". A row of cards, or a card with the row's stripe over it, has
 * its whole height: its picture never splits, and gets lower as one.
 *
 * [cards]: the cards of a specialty field (KE-201), each a plan of its own that is drawn before
 * [ops], from its [PlacedCard.x] on; empty for every other field. The field is one card to its
 * host, as any other: [ops] has the lines between them.
 */
data class FieldPlan(
    val w: Int,
    val h: Int,
    val ops: List<DrawOp>,
    val fit: FitInfo,
    val headerBandPx: Int,
    val cards: List<PlacedCard> = emptyList(),
)

/**
 * One card of a field: its left edge [x] and its top [y] in px of the field, and what is drawn in
 * it, at [alpha] from 0 to 1 and [scale] times its size. [plan] alone is a field as any other: its
 * ink ends at the card's edges, as a field's does where its picture ends.
 */
data class PlacedCard(
    val x: Int,
    val plan: FieldPlan,
    val alpha: Double = 1.0,
    val y: Int = 0,
    val scale: Double = 1.0,
)

/**
 * One draw op, with final coordinates and one [ColourRole].
 *
 * Conventions the painter keeps:
 *
 * - Coordinates are Karoo px, counted from the cell's outer top-left corner, border included.
 *   Every coordinate is final: the painter never aligns, centres or measures.
 * - [Poly.pts] and [Stroke.pts] are one flat list `[x0, y0, x1, y1, …]` in cell px. A [Poly] is
 *   closed and filled with the non-zero rule.
 * - [Arc]: centre ([Arc.cx], [Arc.cy]), radius [Arc.r] to the stroke's middle, [Arc.startDeg]
 *   and [Arc.sweepDeg] in degrees, 0° at 3 o'clock, positive clockwise on screen (y down), as
 *   `Canvas.drawArc`. Stroked at [Arc.width] with round ends. A full circle has `startDeg = 0`
 *   and `sweepDeg = 360`. The angles are radians × 180 ÷ π, neither rounded nor normalised into
 *   a range, so a start angle may be negative.
 * - [Stroke.round] `true`: round ends and round joins. `false`: flat ends, miter joins.
 * - [Glyph.scaleY]: the glyph is drawn after `translate(x, baseline)` and `scale(1, scaleY)`,
 *   at (0, 0). The pivot is the op's own origin.
 * - [Glyph.baseline] is the glyph's own origin, not always the run's baseline. A glyph that
 *   reaches below the baseline in a compact run is lifted onto it:
 *   `baseline = runBaseline − scaleY × descent(ch)`, and [Glyph.x] is the glyph centred in its
 *   advance. The lift applies also when `scaleY` is 1. [Glyph.face] is the value face, or the
 *   label face for a second value in the narrow face.
 * - [Glyph.stroke] above 0 makes a glyph heavier ([BoldStroke]): it is filled and stroked in one
 *   paint, the stroke [Glyph.stroke] px wide with round joins, inside the same
 *   `scale(1, scaleY)`. Its ink grows by `stroke / 2` left and right and by
 *   `stroke × scaleY / 2` above and below; its advance stays. 0 is a plain fill.
 * - [DrawOp.Line] is a run of text in a label face. It is not the style enum
 *   `com.alex.karoo.doppio.app.core.field.Line`. [DrawOp.Line.outline] is the stroke that
 *   makes a chip's bold heavier. [DrawOp.Line.turnDeg] turns it about its own origin, clockwise
 *   on screen.
 * - [Box.alpha] below 1 dims a box.
 * - [Box.upTo] paints a box left of that x alone, a whole px, its round corners as they are: how
 *   far the rider is through a zone. `null`: the whole box.
 * - [Icon] is the icon [Icon.id] in a square of [Icon.box] px with its top-left corner at
 *   ([Icon.x], [Icon.y]).
 * - A `when` over `DrawOp` exists only in `:app-field`. Other modules compare plans as data.
 */
sealed interface DrawOp {
    data class Glyph(
        val ch: Char,
        val x: Double,
        val baseline: Double,
        val size: Double,
        val role: ColourRole,
        val scaleY: Double = 1.0,
        val face: Face = Face.VALUE,
        val stroke: Double = 0.0,
    ) : DrawOp

    data class Line(
        val text: String,
        val x: Double,
        val baseline: Double,
        val size: Double,
        val face: Face,
        val role: ColourRole,
        val outline: Double = 0.0,
        val turnDeg: Double = 0.0,
    ) : DrawOp

    data class Box(
        val l: Double,
        val t: Double,
        val r: Double,
        val b: Double,
        val radius: Double,
        val role: ColourRole,
        val alpha: Double = 1.0,
        val upTo: Double? = null,
    ) : DrawOp

    /** The compact slash, and the slanted shapes of a [RowSign]. */
    data class Poly(val pts: List<Double>, val role: ColourRole) : DrawOp

    data class Icon(
        val id: IconId,
        val x: Double,
        val y: Double,
        val box: Double,
        val role: ColourRole,
    ) : DrawOp

    data class Arc(
        val cx: Double,
        val cy: Double,
        val r: Double,
        val startDeg: Double,
        val sweepDeg: Double,
        val width: Double,
        val role: ColourRole,
    ) : DrawOp

    data class Stroke(
        val pts: List<Double>,
        val width: Double,
        val role: ColourRole,
        val round: Boolean = true,
    ) : DrawOp
}

/** The role a draw op is coloured by. `FieldPalette` resolves it to a [Fill]. */
sealed interface ColourRole {
    data object Text : ColourRole

    /**
     * A pair's name: the text colour, or grey under Highlight Secondary with Main name and icon
     * Muted ([MainTone]). A single's name, and every other text, is [Text].
     */
    data object Name : ColourRole

    data object MainIcon : ColourRole

    data object SingleIcon : ColourRole

    data object IdleIcon : ColourRole

    /** The icon that says what a tap on the field does ([TapMark]), in its own [colour]. */
    data class TapIcon(val colour: TapIconColour) : ColourRole

    /** The dot beside a tap icon while a video is recorded ([TapSign.DOT]): red in every style. */
    data object RecordDot : ColourRole

    /** The warning triangle in a tap icon's place ([TapSign.WARNING]): yellow in every style. */
    data object Warning : ColourRole

    /** The line round the triangle and the sign in it: black in every style. */
    data object WarningInk : ColourRole

    data object Secondary : ColourRole

    data object Cell : ColourRole

    /** The line between two cards of a row ([FieldPlan.cards]): the colour of a card's border. */
    data object CardEdge : ColourRole

    /** The stripe of a [RowSign]: the rider's colour. */
    data object Sign : ColourRole

    /** The edge of a [RowSign]'s stripe, a little darker, as a zone chip's. */
    data object SignRim : ColourRole

    /** The name on a [RowSign]. */
    data object SignInk : ColourRole

    /** The page round a row of cards in small ([RowSign.Look.PAGE_PIECE]). */
    data object PiecePage : ColourRole

    /** The ordinary fields on that page: a little off the row's own ground. */
    data object PieceField : ColourRole

    data object DialTrack : ColourRole

    /** The unset tile's glyph and hint. */
    data object UnsetInk : ColourRole

    data class ZoneFill(val n: Int, val of: Int, val kind: ZoneKind) : ColourRole

    data class ZoneRim(val n: Int, val of: Int, val kind: ZoneKind) : ColourRole

    data class ZoneInk(val n: Int, val of: Int, val kind: ZoneKind) : ColourRole

    /** The main value in the colour of its zone ([FieldStyle.zoneMain], KE-228). */
    data class ZoneMain(val n: Int, val of: Int, val kind: ZoneKind) : ColourRole

    /** A zone bar (KE-206): what is still to come of the rider's zone. */
    data class ZoneRest(val n: Int, val of: Int, val kind: ZoneKind) : ColourRole

    /** A zone above the rider's in a bar, and every zone while there is no number. */
    data object ZoneOff : ColourRole

    /**
     * The icon of an average in the place and the colour of the name: in that colour too, but in a
     * second value's where the main icon beside it has it already. So the two look alike only where
     * the rider's own colour is the text colour or the grey.
     */
    data object NameIcon : ColourRole

    /** The line under a zone bar, up to the average: grey under both Highlights. */
    data object ZoneAverage : ColourRole

    /** [role] on its way in or out, [percent] of it there ([ZoneBar.through]). */
    data class Faded(val role: ColourRole, val percent: Int) : ColourRole {
        init {
            require(percent in 1..99) { "Faded: $percent %" }
        }
    }
}

/** Whether the role is of the main value, in the text colour or in that of its zone. */
internal val ColourRole.isMain: Boolean
    get() = this == ColourRole.Text || this is ColourRole.ZoneMain

/** Whether the role is of a zone, on a chip or in a bar. */
internal val ColourRole.isZone: Boolean
    get() = this is ColourRole.ZoneFill || this is ColourRole.ZoneRim ||
        this is ColourRole.ZoneInk || this is ColourRole.ZoneRest ||
        this == ColourRole.ZoneOff || this == ColourRole.ZoneAverage ||
        this is ColourRole.Faded && role.isZone

/**
 * What a role resolves to. Only [Solid] exists in 1.0.0; a gradient case is reserved. Readers
 * use an exhaustive `when (f) { is Fill.Solid -> f.argb }`, never a cast.
 */
sealed interface Fill {
    data class Solid(val argb: Int) : Fill
}

/**
 * What the fit decided. A host does not need it to draw.
 *
 * - [main], [second]: the sizes of the two values in px.
 * - [secondText]: the second value as drawn (shortened or not), `null` when it is dropped.
 * - [step]: the fit step taken. [stepDown]: by how many Secondary sizes Header's second value
 *   came down.
 * - [name], [nameSize]: the name line as drawn.
 * - [sameSize]: Baseline's one main size of the cell under [MainSize.SAME], which capped this
 *   fit; also for the pair beside a wind dial or a gear ladder under a Header style, as it is a
 *   Baseline pair in every style. `null` under [MainSize.PER_FIELD], for a plan that took no
 *   such cap, and for every other plan of a Header style: Header is always Per field.
 * - [cellExact]: copied from [Cell.exact].
 * - [secondBaseline]: `null` when no second value is drawn. [labelTop], [iconY]: `null` where
 *   the style draws no such element.
 */
data class FitInfo(
    val main: Int,
    val second: Int,
    val secondText: String?,
    val step: Int,
    val stepDown: Int,
    val name: String,
    val nameSize: Double,
    val sameSize: Int?,
    val cellExact: Boolean,
    val secondBaseline: Double?,
    val labelTop: Double?,
    val iconY: Double?,
) {
    companion object {
        /** Of a plan that fitted no text. */
        val NONE = FitInfo(
            main = 0,
            second = 0,
            secondText = null,
            step = 0,
            stepDown = 0,
            name = "",
            nameSize = 0.0,
            sameSize = null,
            cellExact = false,
            secondBaseline = null,
            labelTop = null,
            iconY = null,
        )
    }
}

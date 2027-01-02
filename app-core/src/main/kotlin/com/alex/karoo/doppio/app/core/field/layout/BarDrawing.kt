package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.ICON_UNITS
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** The middle of an icon's box, in its units. */
private const val ICON_MIDDLE = ICON_UNITS / 2

/**
 * Where the zones of a zone bar stand, in px of the cell (KE-206). The line up to the average is
 * under it. [BarPlace] makes it from the cell and the style, not from the numbers but for the small
 * bar of Power over 1000 watts. [asHeartRate]: the rider's zone is as wide as one of heart rate in
 * a bar of this length ([BarGeometry]).
 */
internal data class BarBox(
    val l: Double,
    val t: Double,
    val r: Double,
    val b: Double,
    val asHeartRate: Boolean = false,
) {
    val w: Double get() = r - l
    val h: Double get() = b - t

    /**
     * This bar with the clear px of two rows of icons between it and the main icon [icon], which
     * is over it or under it: lower by what is missing. It is as far from the tallest icon, so
     * that the bars of a row are alike. [byShape]: the icons of a row are level by their shapes,
     * and not by their boxes: that of a heart stands off the middle of its own.
     */
    fun clearOf(icon: DrawOp.Icon, le: LayoutEnv, byShape: Boolean = true): BarBox {
        val shape = le.iconInk.shapeOf(icon.id)?.takeIf { byShape }
        val units = shape?.let { (it.top + it.bottom) / 2 } ?: ICON_MIDDLE
        val middle = icon.y + units * icon.box / ICON_UNITS
        val reach = HeaderLayout.TALLEST_SHAPE / 2 * icon.box / ICON_UNITS + HeaderLayout.ROW_CLEAR
        return if (middle < (t + b) / 2) {
            copy(t = max(t, min(ceil(middle + reach), b - BarPlace.LOW)))
        } else {
            copy(b = min(b, max(floor(middle - reach), t + BarPlace.LOW)))
        }
    }
}

/**
 * How the zones share a bar: equal parts, [part] px wide and [gap] px apart, where each has room
 * for its number. [caps]: how high the number of the rider's zone is, `null` where there is none.
 *
 * Where equal parts have no room for a number that reads well, the rider's zone is wider, [own]
 * px, and the others share what is left: the seven zones of power in a field of half width. Its
 * parts move then when the rider comes into another zone. The bar itself does not, and nothing in
 * it follows from the setting Zone number.
 *
 * In the bar of a specialty field, and in any small one, where length is short
 * ([BarBox.asHeartRate]), the rider's zone of the seven of power is as wide as one of heart rate in
 * a bar of that length, and its number as high: two bars beside each other are alike where the
 * rider is.
 */
internal class BarGeometry private constructor(
    val part: Double,
    val gap: Double,
    val caps: Double?,
    val own: Double = part,
) {
    /**
     * The width of a zone with this [share] of the rider: 1 for the one the rider is in, 0 for any
     * other. The shares of all zones make 1, so the bar is always as wide.
     */
    fun width(share: Double): Double = part + (own - part) * share

    companion object {
        /** The corners of a part, a third of its width at most. */
        private const val RADIUS = 3.0

        fun radius(width: Double): Double = min(RADIUS, width / 3)

        /** The number's height as a share of the bar's, and the px above and under it at least. */
        private const val CAPS = 0.74
        private const val CAPS_AIR = 3.0

        /** No number is lower than this. */
        private const val LEAST_CAPS = 11.0
        private const val STEP = 0.5

        /** Between two parts, and where there is not enough room for that. */
        private const val GAP = 3.0
        private const val CLOSE_GAP = 2.0

        /** The px beside a number in an equal part, and in one that is wider for it. */
        private const val AIR = 3.0
        private const val OWN_AIR = 2.0

        /** In equal parts the number gets lower, down to this height, before they are given up. */
        private const val LEAST_EQUAL = 13.0

        /** The zones of heart rate, whose parts such a bar with more of them takes after. */
        private const val HEART_RATE = 5

        /** From here on a zone's number has two digits. */
        private const val TWO_DIGITS = 10

        /**
         * The least width of the other zones beside a wider one: at [GAP], then at [CLOSE_GAP],
         * where the number gets lower. The last is for a bar beside a small second value or a bold
         * main one, which would have no number else.
         */
        private const val GOOD_OTHERS = 7.7
        private val LEAST_OTHERS = listOf(5.0, 4.0)

        fun of(
            w: Double,
            h: Double,
            zones: Int,
            le: LayoutEnv,
            asHeartRate: Boolean = false,
        ): BarGeometry {
            fun part(gap: Double) = (w - (zones - 1) * gap) / zones
            val em = BarNumber.widest(zones, le)
            fun number(caps: Double) = BarNumber.size(caps, le) * em
            val most = min(max(LEAST_CAPS, JsMath.round(CAPS * h).toDouble()), h - CAPS_AIR)

            fun equal(): BarGeometry? {
                fun fits(caps: Double) = number(caps) + AIR <= part(GAP)
                var caps = most
                while (caps > LEAST_EQUAL && !fits(caps)) caps -= STEP
                val reads = caps >= LEAST_CAPS && fits(caps)
                return BarGeometry(part(GAP), GAP, caps).takeIf { reads }
            }

            fun wider(gap: Double, least: Double, lowest: Double): BarGeometry? {
                fun own(caps: Double) = number(caps) + OWN_AIR
                fun other(caps: Double) = (w - (zones - 1) * gap - own(caps)) / (zones - 1)
                var caps = most
                while (caps > lowest && other(caps) < least) caps -= STEP
                if (caps < LEAST_CAPS || other(caps) < least) return null
                // A low number needs no more than an equal part has.
                if (own(caps) <= part(gap)) return BarGeometry(part(gap), gap, caps)
                return BarGeometry(other(caps), gap, caps, own(caps))
            }

            /** The rider's zone as one of heart rate is in a bar of this length. */
            fun alike(): BarGeometry? {
                val heart = of(w, h, HEART_RATE, le)
                val other = (w - (zones - 1) * GAP - heart.part) / (zones - 1)
                val equal = heart.caps != null && heart.gap == GAP && heart.own == heart.part
                return BarGeometry(other, GAP, heart.caps, heart.part)
                    .takeIf { equal && other >= GOOD_OTHERS }
            }

            if (asHeartRate && zones in HEART_RATE + 1 until TWO_DIGITS) {
                alike()?.let { return it }
            }
            equal()?.let { return it }
            if (zones > 1) {
                wider(GAP, GOOD_OTHERS, lowest = most)?.let { return it }
                for (least in LEAST_OTHERS) {
                    wider(CLOSE_GAP, least, LEAST_CAPS)?.let { return it }
                }
            }
            return BarGeometry(part(CLOSE_GAP), CLOSE_GAP, caps = null)
        }
    }
}

/** The number of a zone in a bar, in the chip's face without its outline. */
private object BarNumber {
    /** The size [widest] is measured at. */
    private const val EM = 100.0

    /** The text size whose capitals, as tall as its digits, are [caps] px high. */
    fun size(caps: Double, le: LayoutEnv): Double = caps / le.tokens.type.label.capsRatio

    /**
     * The widest number of [zones] zones in em: any of the ten digits, as often as the last zone's
     * number has digits. So the parts are the same whichever zone it is.
     */
    fun widest(zones: Int, le: LayoutEnv): Double {
        val digits = zones.toString().length
        val texts = ('0'..'9').map { it.toString().repeat(digits) }
        return inks(texts, EM, le).maxOf { it.inkWidth } / EM
    }

    /** The number [n] of [of], its ink in the middle of [x], [caps] px high on [baseline]. */
    fun op(
        n: Int,
        of: Int,
        x: Double,
        baseline: Double,
        caps: Double,
        role: ColourRole,
        le: LayoutEnv,
    ): DrawOp {
        val size = size(caps, le)
        val ink = inks((1..of).map(Int::toString), size, le)[n - 1]
        val middle = (ink.inkRight - ink.inkLeft) / 2
        return DrawOp.Line(n.toString(), x - middle, baseline, size, Face.CHIP, role)
    }

    /** The ink of all [texts], measured at once: another zone then asks for nothing. */
    private fun inks(texts: List<String>, size: Double, le: LayoutEnv): List<TextBox> =
        le.cache.of(Key(le.metrics.id, texts, size)) {
            texts.map { le.metrics.text(Face.CHIP, size, it) }
        }

    private data class Key(
        override val metricsId: String,
        val texts: List<String>,
        val size: Double,
    ) : CacheKey<List<TextBox>>
}

/**
 * A zone bar as ops (KE-206): a part per zone. The zones behind the rider are filled in the colour
 * of the rider's own, so the whole bar says which zone it is, or each in its own
 * ([FieldStyle.barOneColour]); those above are empty. The rider's own is filled as far as the rider
 * is through it, the rest of it dimmed, and has its number.
 *
 * The parts come first, then what the rider's own has more, then the line up to the average: so a
 * bar has the same ops in the same order whichever zone it is.
 *
 * An example on its way through the zones ([ZoneBar.through]) has no such steps: the fill is as
 * wide as the number is through the zone, from nothing to all of it, and at the end of a zone its
 * number goes while that of the next one comes, and in a bar of one colour that with it.
 */
internal object BarDrawing {
    /** The least fill of the rider's zone: px, or this share of a narrower part. */
    private const val LEAST_FILL = 4.0
    private const val LEAST_SHARE = 0.3

    private const val TENTHS = 10

    /**
     * [ZoneBar.through]: the share of a zone in which it comes. One or two steps of the example: a
     * zone is there at once, only without a hard cut.
     */
    private const val COMES = 0.08

    /**
     * The share of a zone at each end in which two zones share the number, and the colour of a bar
     * that has one, between them. No step of the example is longer than an eighth of a zone
     * (`ZoneRides`), less than both ends together: none passes from one zone to the next at once.
     */
    private const val SHARED = COMES

    /** The line up to the average: this far under the zones, this high. */
    private const val AVERAGE_GAP = 3.0
    private const val AVERAGE_H = 4.0

    /** The room that line takes under the zones, whether there is an average or not. */
    const val FOOT: Double = AVERAGE_GAP + AVERAGE_H

    /** [bar] in [box]. Without a number now every part is empty, and all are equally wide. */
    fun ops(box: BarBox, bar: ZoneBar, style: FieldStyle, le: LayoutEnv): List<DrawOp> {
        if (bar.of < 1) return emptyList()
        val own = bar.now?.n?.coerceIn(1, bar.of) ?: 0
        val through = bar.through?.coerceIn(0.0, 1.0)
        val shares = when {
            own == 0 -> Shares.equal(bar.of)
            through != null -> Shares.onTheWay(own, bar.of, through)
            else -> Shares.of(own, bar.of)
        }
        val geometry = BarGeometry.of(box.w, box.h, bar.of, le, box.asHeartRate)
        val parts = Parts(box, bar.of, bar.kind, geometry, shares)
        val zones = (1..bar.of).map { i ->
            when {
                i < own -> parts.filled(i, if (style.barOneColour) own else i)
                i > own || through != null -> parts.box(i, ColourRole.ZoneOff)
                else -> parts.box(i, ColourRole.ZoneRest(i, bar.of, bar.kind))
            }
        }
        val more = when {
            bar.now == null -> emptyList()
            through != null -> parts.onTheWay(own, through, style, le)
            else -> parts.own(own, bar.now.tenth, style.zoneNumber, le)
        }
        return zones + more +
            listOfNotNull(bar.average?.takeIf { style.averageBar }?.let(parts::upTo))
    }

    /**
     * How much of the rider each zone has, first to last, 1 in all: all of it the zone the rider is
     * in. Such a zone has the number and gives a bar of one colour that colour; in a narrow bar it
     * is wider.
     */
    private object Shares {
        fun of(own: Int, zones: Int): List<Double> = List(zones) { if (it + 1 == own) 1.0 else 0.0 }

        /** Nobody is in any. */
        fun equal(zones: Int): List<Double> = List(zones) { 1.0 / zones }

        /** [through] the zone [own], shared with the zone next to it on both sides of a border. */
        fun onTheWay(own: Int, zones: Int, through: Double): List<Double> {
            val before = if (own == 1) 0.0 else max(0.0, 0.5 - through / (2 * SHARED))
            val after = if (own == zones) 0.0 else max(0.0, 0.5 - (1 - through) / (2 * SHARED))
            return List(zones) {
                when (it + 1) {
                    own - 1 -> before
                    own -> 1 - before - after
                    own + 1 -> after
                    else -> 0.0
                }
            }
        }
    }

    private class Parts(
        private val box: BarBox,
        private val of: Int,
        private val kind: ZoneKind,
        private val parts: BarGeometry,
        private val shares: List<Double>,
    ) {
        private fun width(i: Int): Double = parts.width(shares[i - 1])

        private fun left(i: Int): Double =
            box.l + (i - 1) * parts.gap + (1 until i).sumOf { width(it) }

        fun box(i: Int, role: ColourRole): DrawOp.Box {
            val l = left(i)
            val w = width(i)
            // The last one ends with the bar, to the last bit, whichever zone is the wider one.
            val r = if (i == of) box.r else l + w
            return DrawOp.Box(l, box.t, r, box.b, BarGeometry.radius(w), role)
        }

        /** Part [i], filled in the colour of [zone]. */
        fun filled(i: Int, zone: Int): DrawOp.Box = box(i, ColourRole.ZoneFill(zone, of, kind))

        /**
         * What the rider's zone has over its rest: the fill, [tenth] of ten through the zone, and
         * the number. The fill ends on a whole px, where a clip is sharp, and is never quite gone:
         * 3.0 must not look like the end of 2.
         */
        fun own(i: Int, tenth: Int, number: Boolean, le: LayoutEnv): List<DrawOp> {
            val fill = filled(i, i)
            val through = width(i) * tenth.coerceIn(0, TENTHS) / TENTHS
            val least = min(LEAST_FILL, LEAST_SHARE * width(i))
            val end = JsMath.round(fill.l + max(least, through)).toDouble()
            return listOfNotNull(
                if (tenth >= TENTHS || end >= fill.r) fill else fill.copy(upTo = end),
                if (number) number(i, ColourRole.ZoneInk(i, of, kind), le) else null,
            )
        }

        /**
         * The same [through] of the zone, without a step: the rest of the zone comes at its start.
         * On both sides of where two zones meet they share the number, and in a bar of one colour
         * that of all that is filled, the parts behind as well.
         */
        fun onTheWay(
            i: Int,
            through: Double,
            style: FieldStyle,
            le: LayoutEnv,
        ): List<DrawOp> {
            val end = JsMath.round(left(i) + width(i) * through).toDouble()
            fun own(zone: Int): DrawOp.Box? = filled(i, zone).let { fill ->
                fill.copy(upTo = end.takeIf { it < fill.r }).takeIf { end > fill.l }
            }
            val comes = if (i == 1) 1.0 else through / COMES
            val rest = faded(ColourRole.ZoneRest(i, of, kind), comes)?.let { box(i, it) }
            val others = (1..of).filter { it != i && style.barOneColour }
            val colours = others.flatMap { zone ->
                val role = faded(ColourRole.ZoneFill(zone, of, kind), shares[zone - 1])
                val parts = (1 until i).map { filled(it, zone) } + listOfNotNull(own(zone))
                if (role == null) emptyList() else parts.map { it.copy(role = role) }
            }
            val numbers = (1..of).filter { style.zoneNumber }.mapNotNull { n ->
                faded(ColourRole.ZoneInk(n, of, kind), shares[n - 1])?.let { number(n, it, le) }
            }
            return listOfNotNull(rest, own(i)) + colours + numbers
        }

        /** [role] as far as it is there: all of it from 1 on, nothing at 0. */
        private fun faded(role: ColourRole, share: Double): ColourRole? {
            val percent = JsMath.round(share * 100).toInt()
            return when {
                percent <= 0 -> null
                percent >= 100 -> role
                else -> ColourRole.Faded(role, percent)
            }
        }

        /** The number of zone [i] in its part; `null` where no part has room for one. */
        private fun number(i: Int, role: ColourRole, le: LayoutEnv): DrawOp? {
            val caps = parts.caps ?: return null
            return BarNumber.op(
                n = i,
                of = of,
                x = left(i) + width(i) / 2,
                baseline = box.t + (box.h + caps) / 2,
                caps = caps,
                role = role,
                le = le,
            )
        }

        /** The line from the start of the bar to [average], at least a dot. */
        fun upTo(average: ZoneSpot): DrawOp {
            val n = average.n.coerceIn(1, of)
            val through = width(n) * average.tenth.coerceIn(0, TENTHS) / TENTHS
            val end = JsMath.round(left(n) + through).toDouble()
            return DrawOp.Box(
                l = box.l,
                t = box.b + AVERAGE_GAP,
                r = max(box.l + AVERAGE_H, end),
                b = box.b + FOOT,
                radius = AVERAGE_H / 2,
                role = ColourRole.ZoneAverage,
            )
        }
    }
}

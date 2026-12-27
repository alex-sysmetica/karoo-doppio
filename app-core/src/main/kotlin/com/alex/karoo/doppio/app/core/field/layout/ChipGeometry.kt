package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.TextBox
import kotlin.math.max

/**
 * The sizes of a zone chip that stands for a second value of one size, in px.
 *
 * - [w] and [h]: the chip's box, as tall as the second value's digits.
 * - [text], [textSize], [caps]: the word with the zone's number, its text size, its capitals'
 *   height. [textX]: the text's origin from the chip's left edge. [outline]: the stroke that
 *   makes its bold heavier.
 * - [radius] of the chip's corners. [rim]: the width of its darker edge.
 * - [barX]: the meter's first bar from the chip's left edge; [barW] and [barGap]: a bar and the
 *   room after it. Read by [at] only.
 *
 * The chip is as wide as its widest number, so it keeps its size as the zone changes, and the
 * text is centred in that width.
 */
internal class ChipGeometry private constructor(
    val text: String,
    val w: Double,
    val h: Double,
    val textSize: Double,
    val caps: Double,
    val textX: Double,
    val outline: Double,
    val radius: Double,
    val rim: Double,
    private val barX: Double,
    private val barW: Double,
    private val barGap: Double,
    private val bars: Int,
) {
    /**
     * Where the chip and its parts sit: [anchor] says which of its edges is at [x], as for a
     * value (a chip's ink is its box). Its bottom edge is the [baseline].
     */
    fun at(anchor: Anchor, x: Double, baseline: Double): ChipPlace {
        val left = if (anchor == Anchor.INK_LEFT) x else x - w
        val top = baseline - h
        val textBaseline = top + (h + caps) / 2
        var barLeft = left + barX
        return ChipPlace(
            left = left,
            top = top,
            right = left + w,
            bottom = baseline,
            textX = left + textX,
            textBaseline = textBaseline,
            bars = (1..bars).map { n ->
                val tall = caps * (0.35 + 0.65 * (n - 1) / max(1, bars - 1))
                val l = barLeft
                barLeft += barW + barGap
                ChipPlace.Bar(l, textBaseline - tall, l + barW, textBaseline)
            },
        )
    }

    companion object {
        /** The chip of [zone] for a second value of [size] px. [meter]: with a bar per zone. */
        fun of(zone: Second.Zone, size: Int, meter: Boolean, le: LayoutEnv): ChipGeometry {
            val chip = le.tokens.proposal.zoneChip
            val text = text(zone)
            val h = size * le.tokens.type.number.digitHeight
            val caps = chip.caps * h
            val textSize = caps / le.tokens.type.label.capsRatio
            val outline = chip.heavy * textSize
            val box = le.metrics.text(Face.CHIP, textSize, text)
            val textW = widest(zone, textSize, le) + outline
            val own = box.inkLeft + box.inkRight + outline
            val barW = max(2.0, chip.barW * h)
            val barGap = max(1.0, chip.barGap * h)
            val meterW = if (meter) zone.of * barW + (zone.of - 1) * barGap else 0.0
            val padX = chip.padX * h
            val gap = if (meter) chip.gap * h else 0.0
            return ChipGeometry(
                text = text,
                w = 2 * padX + textW + gap + meterW,
                h = h,
                textSize = textSize,
                caps = caps,
                textX = padX + (box.inkLeft + outline / 2 + (textW - own) / 2),
                outline = outline,
                radius = chip.radius * h,
                rim = max(1.0, chip.edge * h),
                barX = padX + textW + gap,
                barW = barW,
                barGap = barGap,
                bars = if (meter) zone.of else 0,
            )
        }

        /** The chip's width in em of the second value's size, as the fit rules use it. */
        fun em(zone: Second.Zone, meter: Boolean, le: LayoutEnv): Double =
            le.cache.of(EmKey(le.metrics.id, zone.word, zone.of, zone.tenth != null, meter)) {
                of(zone, EM, meter, le).w / EM
            }

        /**
         * The text on the chip: the zone word in the field-names language, and the number, with
         * its tenth where the chip has one.
         */
        fun text(zone: Second.Zone): String =
            if (zone.tenth == null) "${zone.word} ${zone.n}"
            else "${zone.word} ${zone.n}.${zone.tenth}"

        /**
         * The widest ink of the word with a number: any of the ten digits, as often as the last
         * zone's number has digits, and once more for a tenth.
         */
        private fun widest(zone: Second.Zone, textSize: Double, le: LayoutEnv): Double {
            val digits = zone.of.toString().length
            return ('0'..'9').maxOf { digit ->
                val whole = digit.toString().repeat(digits)
                val number = if (zone.tenth == null) whole else "$whole.$digit"
                le.metrics.text(Face.CHIP, textSize, "${zone.word} $number").inkWidth
            }
        }

        /** The size [em] is measured at. */
        private const val EM = 100
    }

    private data class EmKey(
        override val metricsId: String,
        val word: String,
        val of: Int,
        val tenth: Boolean,
        val meter: Boolean,
    ) : CacheKey<Double>
}

/** A zone chip at its place in the cell. [bars] are the meter's, zone 1 first; empty without it. */
internal class ChipPlace(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
    val textX: Double,
    val textBaseline: Double,
    val bars: List<Bar>,
) {
    class Bar(val l: Double, val t: Double, val r: Double, val b: Double)
}

/** How wide the ink of a text is. */
internal val TextBox.inkWidth: Double get() = inkLeft + inkRight

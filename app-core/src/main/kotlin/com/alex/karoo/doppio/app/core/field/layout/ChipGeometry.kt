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
) {
    /**
     * Where the chip and its parts sit: [anchor] says which of its edges is at [x], as for a
     * value (a chip's ink is its box). Its bottom edge is the [baseline].
     */
    fun at(anchor: Anchor, x: Double, baseline: Double): ChipPlace {
        val left = if (anchor == Anchor.INK_LEFT) x else x - w
        val top = baseline - h
        return ChipPlace(
            left = left,
            top = top,
            right = left + w,
            bottom = baseline,
            textX = left + textX,
            textBaseline = top + (h + caps) / 2,
        )
    }

    companion object {
        /** The chip of [zone] for a second value of [size] px. */
        fun of(zone: Second.Zone, size: Int, le: LayoutEnv): ChipGeometry {
            val chip = le.tokens.proposal.zoneChip
            val text = text(zone)
            val h = size * le.tokens.type.number.digitHeight
            val caps = chip.caps * h
            val textSize = caps / le.tokens.type.label.capsRatio
            val outline = chip.heavy * textSize
            val box = le.metrics.text(Face.CHIP, textSize, text)
            val textW = widest(zone, textSize, le) + outline
            val own = box.inkLeft + box.inkRight + outline
            val padX = chip.padX * h
            return ChipGeometry(
                text = text,
                w = 2 * padX + textW,
                h = h,
                textSize = textSize,
                caps = caps,
                textX = padX + (box.inkLeft + outline / 2 + (textW - own) / 2),
                outline = outline,
                radius = chip.radius * h,
                rim = max(1.0, chip.edge * h),
            )
        }

        /** The chip's width in em of the second value's size, as the fit rules use it. */
        fun em(zone: Second.Zone, le: LayoutEnv): Double =
            le.cache.of(EmKey(le.metrics.id, zone.word, zone.of, zone.tenth != null)) {
                of(zone, EM, le).w / EM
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
    ) : CacheKey<Double>
}

/** A zone chip at its place in the cell. */
internal class ChipPlace(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
    val textX: Double,
    val textBaseline: Double,
)

/** How wide the ink of a text is. */
internal val TextBox.inkWidth: Double get() = inkLeft + inkRight

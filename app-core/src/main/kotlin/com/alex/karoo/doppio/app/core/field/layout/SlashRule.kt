package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.RowInk
import kotlin.math.sqrt

/**
 * The compact slash, in em of the value size.
 *
 * - [adv]: its advance. [lsb]: its left bearing, the font's own slash's.
 * - [h]: its height, from the baseline to the digits' flat top.
 * - [th]: its thickness along a row. [slope]: how far it leans right per px up.
 * - [stem]: the digits' stem, which [th] comes from.
 */
internal data class SlashGeometry(
    val adv: Double,
    val lsb: Double,
    val h: Double,
    val th: Double,
    val slope: Double,
    val stem: Double,
)

/**
 * The shape of the compact slash: a '/' from the digits' top to the baseline with flat ends and
 * nothing below. Its stroke is the digits' stem, its slant and its side bearings are the font's
 * own slash's. Read from the pixel rows of '/' and '1', as no font says these numbers.
 */
internal object SlashRule {
    /** The size the glyphs are painted at: [FieldMetrics.glyphRows] sets x and baseline from it. */
    private const val S = 200
    private const val BASE = 1.5 * S

    fun of(metrics: FieldMetrics, tokens: FieldTokens): SlashGeometry {
        val digits = tokens.type.number.digitHeight * S
        // The slash's middle rows, away from its cut ends, give its slant.
        val slash = metrics.glyphRows(Face.VALUE, S, '/')
            .filter { it.y > BASE - 0.8 * digits && it.y < BASE - 0.2 * digits && it.sum > 0 }
        val midY = slash.mean { it.y.toDouble() }
        val midX = slash.mean { it.cx }
        val slope = -slash.total { (it.y - midY) * (it.cx - midX) } /
            slash.total { (it.y - midY) * (it.y - midY) }
        // The stem of the '1', between its foot and its flag.
        val stem = metrics.glyphRows(Face.VALUE, S, '1')
            .filter { it.y > BASE - 0.6 * digits && it.y < BASE - 0.4 * digits }
            .mean { it.sum }
        val box = metrics.text(Face.VALUE, S.toDouble(), "/")
        val ownAdvance = box.advance / S
        val lsb = -box.inkLeft / S
        val rsb = ownAdvance - box.inkRight / S
        val th = (stem * sqrt(1 + slope * slope)) / S
        val h = metrics.text(Face.VALUE, S.toDouble(), "7").ascent / S
        val ink = th + slope * h
        return SlashGeometry(
            adv = lsb + ink + rsb,
            lsb = lsb,
            h = h,
            th = th,
            slope = slope,
            stem = stem / S,
        )
    }

    private inline fun List<RowInk>.total(of: (RowInk) -> Double): Double =
        fold(0.0) { sum, row -> sum + of(row) }

    private inline fun List<RowInk>.mean(of: (RowInk) -> Double): Double = total(of) / size
}

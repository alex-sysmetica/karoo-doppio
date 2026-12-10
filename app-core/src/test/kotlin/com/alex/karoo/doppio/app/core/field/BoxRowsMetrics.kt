package com.alex.karoo.doppio.app.core.field

import kotlin.math.ceil
import kotlin.math.floor

/**
 * [inner]'s measurements, with pixel rows worked out from the probe's ops instead of painted:
 * each op inks its box from top to bottom, and a row counts where an op covers half of it or
 * more. A glyph's box is its ink box from [inner], squeezed by its `scaleY`, grown by half its
 * outline (`stroke × scaleY / 2`) above and below. A line's box is its text's ink box, grown by
 * half its outline.
 *
 * [FakeMetrics] has no rows at all, so Header's gaps over it are all alike. Over this one they
 * follow the ink, the outline included. [probes] keeps every probe asked, in order.
 */
internal class BoxRowsMetrics(private val inner: FieldMetrics = FakeMetrics) :
    FieldMetrics by inner {
    override val id: String = "${inner.id}+boxrows"

    val probes = mutableListOf<RowProbe>()

    override fun rows(probe: RowProbe): RowSpan {
        probes += probe
        var first = Int.MAX_VALUE
        var last = Int.MIN_VALUE
        for (op in probe.ops) {
            val (top, bottom) = span(op)
            // Row y is half covered where the ink reaches y + 0.5 from above, or y + 0.5 from
            // below.
            val f = ceil(top - 0.5).toInt()
            val l = floor(bottom - 0.5).toInt()
            if (f > l) continue
            first = minOf(first, f)
            last = maxOf(last, l)
        }
        val none = -probe.baselineRow
        if (first > last) return RowSpan(none, none)
        return RowSpan(first - probe.baselineRow, last - probe.baselineRow)
    }

    /** The top and the bottom of [op]'s ink. */
    private fun span(op: DrawOp): Pair<Double, Double> = when (op) {
        is DrawOp.Glyph -> {
            val box = inner.text(op.face, op.size, op.ch.toString())
            val grow = op.stroke * op.scaleY / 2
            op.baseline - box.ascent * op.scaleY - grow to
                op.baseline + box.descent * op.scaleY + grow
        }
        is DrawOp.Line -> {
            val box = inner.text(op.face, op.size, op.text)
            op.baseline - box.ascent - op.outline / 2 to op.baseline + box.descent + op.outline / 2
        }
        is DrawOp.Box -> op.t to op.b
        is DrawOp.Poly -> {
            val ys = op.pts.filterIndexed { i, _ -> i % 2 == 1 }
            ys.min() to ys.max()
        }
        is DrawOp.Icon -> op.y to op.y + op.box
        else -> error("BoxRowsMetrics: no rows for $op")
    }
}

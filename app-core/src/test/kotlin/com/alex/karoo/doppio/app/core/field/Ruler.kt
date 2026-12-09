package com.alex.karoo.doppio.app.core.field

/**
 * Made-up measurements that differ by text and size, so the fit takes its many ways: a text
 * is as [FakeMetrics] measures it, and a row probe's ink spans the digits' height, with a
 * tail below the line where the probe keeps its descenders. It counts the texts it measures.
 */
internal class Ruler : FieldMetrics {
    var texts = 0
    override val id = "ruler/test"
    override val standIn = true

    override fun text(face: Face, sizePx: Double, text: String): TextBox {
        texts++
        return FakeMetrics.text(face, sizePx, text)
    }

    override fun rows(probe: RowProbe): RowSpan = when (val key = probe.key) {
        is RowKey.Value -> {
            val top = -Math.round(DIGIT * key.sizePx).toInt()
            RowSpan(top, if (key.flat) 0 else Math.round(TAIL * key.sizePx).toInt())
        }
        is RowKey.Label -> RowSpan(-Math.round(DIGIT * key.sizePx).toInt(), 0)
    }

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        FakeMetrics.glyphRows(face, sizePx, ch)

    private companion object {
        const val DIGIT = 0.72
        const val TAIL = 0.2
    }
}

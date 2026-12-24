package com.alex.karoo.doppio.app.core.field

/**
 * A font of even numbers, for the rules that need no recorded measurement: every character is
 * half its size wide, with its ink from edge to edge, 0.7 up and 0.1 down. A '/' reaches 0.3
 * down. Every pixel row is empty.
 *
 * It is no part of the app: the tests of `:app-core` and of `:app` share it.
 */
object FakeMetrics : FieldMetrics {
    override val id: String = "fake/none"
    override val standIn: Boolean = true

    override fun text(face: Face, sizePx: Double, text: String): TextBox = TextBox(
        advance = text.length * sizePx / 2,
        inkLeft = 0.0,
        inkRight = text.length * sizePx / 2,
        ascent = 0.7 * sizePx,
        descent = (if ('/' in text) 0.3 else 0.1) * sizePx,
    )

    override fun rows(probe: RowProbe): RowSpan = RowSpan(-probe.baselineRow, -probe.baselineRow)

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        List(2 * sizePx) { RowInk(it, 0.0, 0.0) }
}

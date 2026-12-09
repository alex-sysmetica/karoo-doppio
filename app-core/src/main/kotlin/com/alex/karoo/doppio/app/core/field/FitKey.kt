package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.ValueRun
import com.alex.karoo.doppio.app.core.model.IconId

/**
 * The key of a memoised fit. It holds everything a fit reads, and of the texts only their shape
 * (every digit as 0): all digits are equally wide, so a tick that keeps the shapes costs the
 * placing of the glyphs, not a fit. [V] is what the layout keeps: sizes and places, never the ops
 * of a value, which hold the live text.
 *
 * - [layout] is the layout object that asks, so two of them never share an entry.
 * - [cell] with [exact] is the whole cell: the baseline and the right edge follow from the row.
 * - [env] is whole: cards off changes the fit, and an extra the room beside it.
 * - [icons] are placed ids, so a setting that changes a drawing's ink is another key.
 * - [liveSecond] is the second text as it is, only for Header with the second line above the
 *   name: that layout reads how far the live text reaches below the line. Not under names on two
 *   lines, where the second line always sits below the name.
 * - [part] tells a layout's fits of one field apart: Header's of one line from the one both
 *   lines share (`SecondaryRules.linesAlike`).
 */
internal data class FitKey<V : Any>(
    override val metricsId: String,
    val layout: FieldLayout,
    val cell: CellMetrics,
    val exact: Boolean,
    val style: FieldStyle,
    val env: FieldEnv,
    val name: FieldName,
    val icons: List<IconId>,
    val mainShape: String,
    val second: SecondShape?,
    val liveSecond: String?,
    val part: Int = 0,
) : CacheKey<V> {
    /**
     * A second value as a fit reads it: the shape of its text and of the text without decimals
     * (9.4 and 9.6 have one shape, but shorten to 9 and 10), its icon, and for a zone chip the
     * chip's word and how many zones there are.
     */
    data class SecondShape(
        val text: String,
        val short: String,
        val icon: IconId?,
        val chip: ChipShape?,
    ) {
        companion object {
            fun of(text: String, icon: IconId?, zone: Second.Zone? = null) = SecondShape(
                text = shapeOf(text),
                short = shapeOf(ValueRun.shorten(text)),
                icon = icon,
                chip = zone?.let { ChipShape(it.word, it.of, it.kind) },
            )
        }
    }

    /** What sets the width of a zone chip beside the style's meter: never the zone's number. */
    data class ChipShape(val word: String, val of: Int, val kind: ZoneKind)

    companion object {
        /**
         * The key of [layout]'s fit of [values] in [spec]. [main] and [second] are the texts the
         * fit is made with, which are not always the ones drawn: "--" can keep the fit of a
         * number. [second] `null`: the fit has no second value. [zone] is set when the second
         * value is drawn as a chip; [second] is then the chip's text.
         */
        fun <V : Any> of(
            le: LayoutEnv,
            layout: FieldLayout,
            spec: FieldSpec,
            values: FieldContent.Values,
            main: String,
            second: String?,
            icon: IconId? = null,
            zone: Second.Zone? = null,
            part: Int = 0,
        ): FitKey<V> {
            val style = spec.style
            val above = style.layout == Layout.HEADER && style.line == Line.ABOVE &&
                style.longNames != LongNames.WRAP
            return FitKey(
                metricsId = le.metrics.id,
                layout = layout,
                cell = spec.cell.m,
                exact = spec.cell.exact,
                style = style,
                env = spec.env,
                name = values.name,
                icons = values.icons,
                mainShape = shapeOf(main),
                second = second?.let { SecondShape.of(it, icon, zone) },
                liveSecond = if (above) second else null,
                part = part,
            )
        }

        /** [text] with every digit as 0. */
        fun shapeOf(text: String): String =
            buildString(text.length) { text.forEach { append(if (it in '0'..'9') '0' else it) } }
    }
}

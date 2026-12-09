package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.Cells
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.GearLadder
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.SafePlan
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.field.layout.WindDial
import com.alex.karoo.doppio.app.core.field.layout.ZoneChip
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.IconId
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The only layout code of a field. A `FieldEngine` and its caches are never used by two calls
 * at once. With [callCheck] set, every public call runs it first, and a call that starts before
 * the previous one returned throws [IllegalStateException]; release builds and JVM tests pass
 * `null`.
 *
 * The engine routes each spec to one layout object and does what belongs to all of them: it
 * places the icon ids by the style, so a layout object sees drawings only, and it sets the
 * plan's header band.
 *
 * Header has no Same for all: the engine plans a Header field at Main size Per field. Only the
 * pair beside a wind dial or a gear ladder keeps the style's Main size, as it is a Baseline pair
 * in every style.
 */
class FieldEngine(
    private val tokens: FieldTokens,
    private val cells: CellTable,
    iconInk: IconInk,
    private val iconChoices: IconChoices,
    private val probes: SameProbeSets,
    private val metrics: FieldMetrics,
    private val callCheck: (() -> Unit)? = null,
) {
    private val cache = EngineCache()

    /** The ink table with its answers kept: a fit asks the same few drawings many times. */
    private val iconInk: IconInk = KeptIconInk(iconInk)
    private val envs = HashMap<Placing, LayoutEnv>()
    private val running = AtomicBoolean(false)

    /** "238x126", "238x126L", …; an unknown key throws [IllegalArgumentException]. */
    fun cell(key: String): Cell = call {
        val row = requireNotNull(cells.byKey(key)) { "FieldEngine: no cell $key" }
        Cells.of(row, exact = true, le = anyEnv())
    }

    /** A cell from `CellResolver`. */
    fun cell(resolved: ResolvedCell): Cell = call {
        Cells.of(resolved.metrics, resolved.exact, anyEnv())
    }

    /** May throw. Memoised by text shape. */
    fun plan(spec: FieldSpec): FieldPlan = call { plan(spec, layoutFor(spec)) }

    /** Never throws: the name on one line by Best fit, the main alone at its alone size. */
    fun safePlan(spec: FieldSpec): FieldPlan = call { plan(spec, SafePlan) }

    /**
     * The one main size of [cell] under Main size Same for all. Baseline only: a Header style
     * throws [IllegalArgumentException].
     */
    fun sameMainSize(cell: Cell, style: FieldStyle, env: FieldEnv): Int = call {
        sameMain(cell, style, env)
    }

    /**
     * Fills the Same-for-all cache. Baseline only: a Header style throws
     * [IllegalArgumentException].
     */
    fun warm(cells: List<Cell>, style: FieldStyle, env: FieldEnv): Unit = call {
        cells.forEach { sameMain(it, style, env) }
    }

    /** A plan the size of the chip box. */
    fun zoneChip(zone: Second.Zone, sizePx: Int, meter: Boolean): FieldPlan = call {
        ZoneChip.plan(zone, sizePx, meter, anyEnv()).copy(headerBandPx = 0)
    }

    /** The name as Baseline shows it beside [icons] icons, the boxes apart by [rules]. */
    fun nameLines(
        cell: Cell,
        name: FieldName,
        icons: Int,
        longNames: LongNames,
        rules: SecondaryRules = SecondaryRules.CURRENT,
    ): List<String> =
        call {
            val options = HeaderOptions(
                NameMode.of(longNames),
                rules.iconPairGap,
                noOverflow = true,
                iconDx = NameLines.inkDx(cell, rules, anyEnv()),
            )
            NameLines.layout(cell, name, icons, options, anyEnv()).lines.map { it.text }
        }

    /** The field label's advance of [text] at [sizePx], in px, as the field measures a name. */
    fun labelWidth(text: String, sizePx: Double): Double = call {
        metrics.text(Face.LABEL, sizePx, text).advance
    }

    /**
     * The layout object of [spec]:
     *
     * - The unset tile, and words without a live second value on Header's second line:
     *   [EmptyLayout]. Baseline hides the second value beside words.
     * - A single: [SingleLayout] in both styles.
     * - A pair with an extra: the extra's object, which plans the pair too.
     * - Any other pair: the style's layout.
     */
    internal fun layoutFor(spec: FieldSpec): FieldLayout {
        val values = when (val content = spec.content) {
            is FieldContent.Unset -> return EmptyLayout
            is FieldContent.Values -> content
        }
        val header = spec.style.layout == Layout.HEADER
        val second = values.second
        if (values.main is MainText.Words) {
            val live = second is Second.Text || second is Second.Zone
            return if (header && live) HeaderLayout else EmptyLayout
        }
        if (second == null) return SingleLayout
        return when (spec.env.extra) {
            is FieldExtra.WindDial -> WindDial
            is FieldExtra.GearLadder -> GearLadder
            null -> if (header) HeaderLayout else BaselineLayout
        }
    }

    private fun plan(spec: FieldSpec, layout: FieldLayout): FieldPlan {
        val placed = placed(spec, layout)
        val plan = layout.plan(placed, envFor(spec.style))
        return plan.copy(headerBandPx = headerBandPx(plan, placed))
    }

    /**
     * [spec] as [layout] gets it: every icon id is a drawing. An extra goes with a pair only, so
     * no other layout object sees one.
     *
     * A Header style comes at Main size Per field: Header has no Same for all. The wind dial and
     * the gear ladder get the style as it is: their pair is a Baseline pair in every style.
     */
    internal fun placed(spec: FieldSpec, layout: FieldLayout): FieldSpec {
        val extra = spec.env.extra
        val used = layout === WindDial || layout === GearLadder
        val perField = spec.style.layout == Layout.HEADER && !used
        return spec.copy(
            content = placed(spec.content, spec.style),
            style = if (perField) spec.style.copy(mainSize = MainSize.PER_FIELD) else spec.style,
            env = if (extra == null || used) spec.env else spec.env.copy(extra = null),
        )
    }

    private fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv): Int {
        require(style.layout == Layout.BASELINE) {
            "FieldEngine: only Baseline has one main size per cell, not ${style.layout}"
        }
        return BaselineLayout.sameMain(cell, style, env, envFor(style))
    }

    // Icons: a choice id stands for one drawing under the two settings of the style.

    private data class Placing(val markPlace: MarkPlace, val lapAvgBar: Boolean)

    /** The env of [style]: all of them share one cache, only the probe sets' drawings differ. */
    internal fun envFor(style: FieldStyle): LayoutEnv =
        envFor(Placing(style.markPlace, style.lapAvgBar))

    /** For what reads no icon. */
    private fun anyEnv(): LayoutEnv = envFor(Placing(MarkPlace.PER_CATEGORY, false))

    private fun envFor(placing: Placing): LayoutEnv = envs.getOrPut(placing) {
        LayoutEnv(
            tokens = tokens,
            cells = cells,
            iconInk = iconInk,
            iconChoices = iconChoices,
            probes = PlacedProbes(placing),
            metrics = metrics,
            cache = cache,
        )
    }

    private inner class PlacedProbes(private val placing: Placing) : SameProbeSets {
        /** Each id's drawing, placed once: the table names the same few ids thousands of times. */
        private val drawings = HashMap<IconId, IconId>()

        override val sets: List<ProbeSet> by lazy(LazyThreadSafetyMode.NONE) {
            probes.sets.map { set ->
                ProbeSet(set.mainIcons.map(::place), set.secondIcon?.let(::place))
            }
        }

        private fun place(id: IconId): IconId = drawings.getOrPut(id) {
            iconChoices.place(id, placing.markPlace, placing.lapAvgBar)
        }
    }

    private fun placed(content: FieldContent, style: FieldStyle): FieldContent = when (content) {
        is FieldContent.Unset -> content.copy(glyph = place(content.glyph, style))
        is FieldContent.Values -> content.copy(
            icons = content.icons.map { place(it, style) },
            second = content.second?.let { placed(it, style) },
        )
    }

    private fun placed(second: Second, style: FieldStyle): Second = when (second) {
        is Second.Text -> second.copy(icon = second.icon?.let { place(it, style) })
        is Second.Zone -> second.copy(icon = second.icon?.let { place(it, style) })
        is Second.Missing -> second.copy(icon = second.icon?.let { place(it, style) })
        is Second.Held -> second.copy(last = placed(second.last, style))
    }

    private fun place(id: IconId, style: FieldStyle): IconId =
        iconChoices.place(id, style.markPlace, style.lapAvgBar)

    // The header band.

    /**
     * The height of the band that holds the whole header, in px: the largest ink bottom among
     * the header's ops, rounded up. 0, "do not split", for the unset tile, and when the main
     * value's ink starts above that. It is worked out from measurements, never from pixel rows.
     *
     * The header is the icons, the name's lines and, in Header, the second value with its chip.
     */
    internal fun headerBandPx(plan: FieldPlan, spec: FieldSpec): Int {
        if (spec.content is FieldContent.Unset) return 0
        var bottom = Double.NEGATIVE_INFINITY
        var mainTop = Double.POSITIVE_INFINITY
        val secondInHeader = spec.style.layout == Layout.HEADER
        // The name's lines come first; words in the main's place are a line of the same face.
        var nameLines = plan.fit.name.count { it == '\n' } + 1
        for (op in plan.ops) {
            if (op is DrawOp.Icon) {
                bottom = maxOf(bottom, op.y + op.box * inkBottom(op.id) / ICON_UNITS)
            } else if (op is DrawOp.Line && op.face == Face.LABEL && nameLines > 0) {
                nameLines--
                val descent = metrics.text(op.face, op.size, op.text).descent
                bottom = maxOf(bottom, op.baseline + descent)
            } else if (op is DrawOp.Glyph && op.role == ColourRole.Text) {
                mainTop = minOf(mainTop, op.baseline - glyph(op).ascent)
            } else if (op is DrawOp.Box && op.role == ColourRole.Text) {
                mainTop = minOf(mainTop, op.t)
            } else if (secondInHeader && op is DrawOp.Glyph) {
                bottom = maxOf(bottom, op.baseline + glyph(op).descent * op.scaleY)
            } else if (secondInHeader && op is DrawOp.Box && op.role is ColourRole.ZoneRim) {
                bottom = maxOf(bottom, op.b)
            }
        }
        val noHeader = bottom == Double.NEGATIVE_INFINITY
        return if (noHeader || mainTop < bottom) 0 else JsMath.ceil(bottom)
    }

    private fun glyph(op: DrawOp.Glyph): TextBox =
        metrics.text(op.face, op.size, op.ch.toString())

    /** An id without a drawing counts as a full box. */
    private fun inkBottom(id: IconId): Double = iconInk.of(id)?.bottom ?: ICON_UNITS

    // The call check.

    private inline fun <T> call(body: () -> T): T {
        val check = callCheck ?: return body()
        check()
        check(running.compareAndSet(false, true)) { "FieldEngine: overlapping calls" }
        try {
            return body()
        } finally {
            running.set(false)
        }
    }

    private companion object {
        /** The side of the box an icon's ink is measured in. */
        const val ICON_UNITS = 38.0
    }
}

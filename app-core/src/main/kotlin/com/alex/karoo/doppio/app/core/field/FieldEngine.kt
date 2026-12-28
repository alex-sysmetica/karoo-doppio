package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.CardRow
import com.alex.karoo.doppio.app.core.field.layout.Cells
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.GearLadder
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.LayoutEnv
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.RowSigns
import com.alex.karoo.doppio.app.core.field.layout.SafePlan
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.field.layout.TapIconPlace
import com.alex.karoo.doppio.app.core.field.layout.WindDial
import com.alex.karoo.doppio.app.core.field.layout.ZoneChip
import com.alex.karoo.doppio.app.core.field.layout.fitSecond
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
 * places the icon ids by the style, so a layout object sees drawings only, it sets the plan's
 * header band, and it adds the tap icon to the finished plan ([TapIconPlace]); the safe plan has
 * none.
 *
 * Header has no Same for all: the engine plans a Header field at Main size Per field. Only the
 * pair beside a wind dial or a gear ladder keeps the style's Main size, as it is a Baseline pair
 * in every style.
 *
 * Each style draws a marked icon with its own twin, every mark in one place, and the two share the
 * plain icons. Header's ([headerIcons], KE-141) has its marks in a legend column right of the
 * shape. Baseline's ([baselineIcons], KE-145) has them above and below the shape; the pair beside
 * a wind dial or a gear ladder draws it in either style. A zone's heart or bolt has a twin of its
 * own in each, with three rising bars (KE-150).
 */
class FieldEngine(
    private val tokens: FieldTokens,
    private val cells: CellTable,
    iconInk: IconInk,
    private val iconChoices: IconChoices,
    private val headerIcons: HeaderIcons,
    private val baselineIcons: BaselineIcons,
    private val metrics: FieldMetrics,
    private val callCheck: (() -> Unit)? = null,
) {
    private val cache = EngineCache()

    /**
     * The ink table, both legends' drawings first, with its answers kept: a fit asks the same few
     * drawings many times.
     */
    private val iconInk: IconInk = KeptIconInk(LegendInk(headerIcons, baselineIcons, iconInk))

    /**
     * What every layout object reads. One serves every style: the engine places the icon ids
     * before a layout object sees them.
     */
    private val le = LayoutEnv(
        tokens = tokens,
        cells = cells,
        iconInk = this.iconInk,
        metrics = metrics,
        cache = cache,
        headerReach = headerIcons.reach(),
    )
    private val running = AtomicBoolean(false)

    /** "238x126", "238x126L", …; an unknown key throws [IllegalArgumentException]. */
    fun cell(key: String): Cell = call {
        val row = requireNotNull(cells.byKey(key)) { "FieldEngine: no cell $key" }
        Cells.of(row, exact = true, le = le)
    }

    /** A cell from `CellResolver`. */
    fun cell(resolved: ResolvedCell): Cell = call {
        Cells.of(resolved.metrics, resolved.exact, le)
    }

    /**
     * Whether a row of cards ([FieldContent.Cards]) has room in the cell of [resolved]. Where it
     * has none, a field on a ride page draws its first card alone. Never throws.
     */
    fun hasRoomForRow(resolved: ResolvedCell): Boolean = CardRow.hasRoom(resolved.metrics)

    /** May throw. Memoised by text shape. */
    fun plan(spec: FieldSpec): FieldPlan = call { each(spec, ::planned) }

    /** Never throws: the name on one line by Best fit, the main alone at its alone size. */
    fun safePlan(spec: FieldSpec): FieldPlan = call {
        // Without its sign: a failure there must not cost the field its values.
        val row = spec.content as? FieldContent.Cards
        each(if (row == null) spec else spec.copy(content = row.copy(sign = null))) {
            plan(it, SafePlan)
        }
    }

    /**
     * [one] of [spec], or a row of cards with [one] of each ([CardRow]). A card's cell has the
     * numbers of a half-width one, and no card has a tap icon: its number fills it. Cards one
     * under the other are fields as any other, each in the style and the cell of a row of the
     * page. Where the row has no room the first card is the field, tap icon and all, or what the
     * row's sign makes of it ([RowSigns]).
     */
    private fun each(spec: FieldSpec, one: (FieldSpec) -> FieldPlan): FieldPlan {
        val row = spec.content as? FieldContent.Cards ?: return one(spec)
        val stacked = CardRow.stacked(spec.cell.m, row.cards.size, le)
        val own = if (stacked) spec.style.inRows ?: spec.style else spec.style
        fun style(card: Int) = own.copy(zoneMeter = card in row.meters, inRows = null)
        val places = CardRow.places(spec.cell.m, row.cards.size, le) ?: run {
            val first = spec.copy(content = row.cards.first(), style = style(0))
            return when (row.sign?.look) {
                null -> one(first)
                RowSign.Look.STRIPE -> RowSigns.striped(row.sign.name, first, le, one)
                RowSign.Look.SMALL_ROW -> small(spec, row, row.sign.name, one)
            }
        }
        val slash = row.cards.any { hasSlash(it.second) }
        val rules =
            own.secondaryRules.let { if (stacked) it else SecondaryRules.inCard(it, slash) }
        val cards = places.mapIndexed { i, place ->
            val card = spec.copy(
                cell = Cells.of(place.cell, spec.cell.exact, le), content = row.cards[i],
                style = style(i).copy(secondaryRules = rules), tapIcon = null,
            )
            PlacedCard(place.x, inCard(card, one), y = place.y)
        }
        return CardRow.plan(
            spec.cell.m.w, spec.cell.m.h, cards, lines = !spec.env.cardsOff, focus = row.focus,
            le = le,
        )
    }

    /** Whether [second] is fitted as a text with a "/": a held one still is as its last. */
    private fun hasSlash(second: Second?): Boolean = when (second) {
        is Second.Text -> '/' in second.text
        is Second.Held -> hasSlash(second.last)
        is Second.Zone, is Second.Missing, null -> false
    }

    /** The [row] as the app shows it, in small under its [name]. */
    private fun small(
        spec: FieldSpec,
        row: FieldContent.Cards,
        name: String,
        one: (FieldSpec) -> FieldPlan,
    ): FieldPlan {
        val cell = Cells.of(checkNotNull(cells.byKey(SpecialCell.KEY)), spec.cell.exact, le)
        val whole = spec.copy(cell = cell, content = row.copy(sign = null), tapIcon = null)
        return RowSigns.small(spec.cell.m, name, each(whole, one), le)
    }

    /**
     * [one] of a [card] of a row. A zone gets smaller to keep the bars the rider chose for it.
     * Where they have no room at the smallest size either they go, and the number stays.
     */
    private fun inCard(card: FieldSpec, one: (FieldSpec) -> FieldPlan): FieldPlan {
        val plan = one(card)
        if (!card.style.zoneMeter || plan.fit.secondText != null) return plan
        return one(card.copy(style = card.style.copy(zoneMeter = false)))
    }

    private fun planned(spec: FieldSpec): FieldPlan {
        val shown = yielded(spec)
        return plan(shown, layoutFor(shown))
    }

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
        ZoneChip.plan(zone, sizePx, meter, le).copy(headerBandPx = 0)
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
                iconDx = NameLines.inkDx(cell, rules, le),
            )
            NameLines.layout(cell, name, icons, options, le).lines.map { it.text }
        }

    /**
     * The layout object of [spec]:
     *
     * - The unset tile, and words but for a Header pair's: [EmptyLayout]. A pair with words keeps
     *   its second value, also one without a number, in both styles (KE-122).
     * - A single: [SingleLayout] in both styles.
     * - A pair with an extra: the extra's object, which plans the pair too.
     * - Any other pair: the style's layout.
     */
    internal fun layoutFor(spec: FieldSpec): FieldLayout {
        val values = when (val content = spec.content) {
            is FieldContent.Unset -> return EmptyLayout
            is FieldContent.Values -> content
            is FieldContent.Cards -> throw IllegalArgumentException("each card has its own layout")
        }
        val header = spec.style.layout == Layout.HEADER
        val second = values.second
        if (values.main is MainText.Words) {
            return if (header && second != null) HeaderLayout else EmptyLayout
        }
        if (second == null) return SingleLayout
        return when (spec.env.extra) {
            is FieldExtra.WindDial -> WindDial
            is FieldExtra.GearLadder -> GearLadder
            null -> if (header) HeaderLayout else BaselineLayout
        }
    }

    /**
     * [spec] with "--" for a word that yields ([MainText.Words]), in a Baseline pair whose second
     * value has a number. A blip keeps the "--", so the word does not come back with every gap.
     */
    private fun yielded(spec: FieldSpec): FieldSpec {
        val values = spec.content as? FieldContent.Values ?: return spec
        val words = values.main as? MainText.Words ?: return spec
        if (!words.yields || spec.style.layout != Layout.BASELINE) return spec
        return when (values.second) {
            is Second.Text, is Second.Zone, is Second.Held ->
                spec.copy(content = values.copy(main = MainText.Dashes))
            is Second.Missing, null -> spec
        }
    }

    private fun plan(spec: FieldSpec, layout: FieldLayout): FieldPlan {
        val placed = placed(spec, layout)
        val plan = layout.plan(placed, le)
        val banded = plan.copy(headerBandPx = headerBandPx(plan, placed))
        return if (layout === SafePlan) banded else TapIconPlace.add(banded, placed, le)
    }

    /**
     * [spec] as [layout] gets it: every icon id is a drawing. An extra goes with a pair only, so
     * no other layout object sees one.
     *
     * A Header style comes at Main size Per field: Header has no Same for all. The wind dial and
     * the gear ladder get the style as it is: their pair is a Baseline pair in every style.
     *
     * A Baseline pair has no room for a zone's tenth and its bars: the tenth stays (KE-202).
     */
    internal fun placed(spec: FieldSpec, layout: FieldLayout): FieldSpec {
        val extra = spec.env.extra
        val used = layout === WindDial || layout === GearLadder
        val header = spec.style.layout == Layout.HEADER && !used
        val style = when {
            header -> spec.style.copy(mainSize = MainSize.PER_FIELD)
            spec.style.zoneMeter && spec.content.hasTenth -> spec.style.copy(zoneMeter = false)
            else -> spec.style
        }
        return spec.copy(
            content = placed(spec.content, spec.style, header),
            style = style,
            env = if (extra == null || used) spec.env else spec.env.copy(extra = null),
        )
    }

    /** Whether the zone the pair is fitted with, drawn or not, has a tenth. */
    private val FieldContent.hasTenth: Boolean
        get() = this is FieldContent.Values && (fitSecond(this) as? Second.Zone)?.tenth != null

    private fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv): Int {
        require(style.layout == Layout.BASELINE) {
            "FieldEngine: only Baseline has one main size per cell, not ${style.layout}"
        }
        return BaselineLayout.sameMain(cell, style, env, le)
    }

    // Icons: a choice id stands for one drawing under the style's lap average bar, then for its
    // twin in Header's set ([header]) or Baseline's.

    private fun placed(content: FieldContent, style: FieldStyle, header: Boolean): FieldContent =
        when (content) {
            is FieldContent.Unset -> content.copy(glyph = place(content.glyph, style, header))
            is FieldContent.Values -> content.copy(
                icons = content.icons.map { place(it, style, header) },
                second = content.second?.let { placed(it, style, header) },
            )
            is FieldContent.Cards -> throw IllegalArgumentException("each card is placed alone")
        }

    private fun placed(second: Second, style: FieldStyle, header: Boolean): Second = when (second) {
        is Second.Text -> second.copy(icon = second.icon?.let { place(it, style, header) })
        is Second.Zone -> second.copy(icon = second.icon?.let { zone(it, style, header) })
        is Second.Missing -> second.copy(
            icon = second.icon?.let {
                if (second.zone) zone(it, style, header) else place(it, style, header)
            },
        )
        is Second.Held -> second.copy(last = placed(second.last, style, header))
    }

    private fun place(id: IconId, style: FieldStyle, header: Boolean): IconId = if (header) {
        headerIcons.place(iconChoices, id, style.lapAvgBar)
    } else {
        baselineIcons.place(iconChoices, id, style.lapAvgBar)
    }

    /** A zone's icon: the style's zone twin of its drawing where it has one. */
    private fun zone(id: IconId, style: FieldStyle, header: Boolean): IconId = if (header) {
        headerIcons.placeZone(iconChoices, id, style.lapAvgBar)
    } else {
        baselineIcons.placeZone(iconChoices, id, style.lapAvgBar)
    }

    // The header band.

    /**
     * The height of the band that holds the whole header, in px: the largest ink bottom among
     * the header's ops, rounded up. 0, "do not split", for the unset tile, and when the main
     * value's ink starts above that. It is worked out from measurements, never from pixel rows.
     * A glyph's outline counts as ink: it reaches half its width above the main's top, and half
     * of it, squeezed as the glyph is, below a header glyph's bottom.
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
                mainTop = minOf(mainTop, op.baseline - glyph(op).ascent - op.stroke / 2)
            } else if (op is DrawOp.Box && op.role == ColourRole.Text) {
                mainTop = minOf(mainTop, op.t)
            } else if (secondInHeader && op is DrawOp.Glyph) {
                val outline = op.stroke * op.scaleY / 2
                bottom = maxOf(bottom, op.baseline + glyph(op).descent * op.scaleY + outline)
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
}

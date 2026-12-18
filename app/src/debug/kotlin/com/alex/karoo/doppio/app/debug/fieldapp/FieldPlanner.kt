package com.alex.karoo.doppio.app.debug.fieldapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.GuideKind
import com.alex.karoo.doppio.app.field.Guides
import com.alex.karoo.doppio.app.field.IconClearance
import com.alex.karoo.doppio.app.field.paint.FieldPainter

/**
 * A field ready to show: its plan, its palette, a caption, the error a plan fell back on, and the
 * key of the cell it was planned in. [home]: SPEED / AVG SPEED planned in the same cell and
 * style, where the icon guides put each icon row; `null` while they are off.
 */
class Shot(
    val plan: FieldPlan,
    val palette: FieldPalette,
    val title: String,
    val caption: String,
    val error: String?,
    val cell: String,
    val home: FieldPlan? = null,
    val check: BlendCheck? = null,
)

/**
 * The icon guides' verdict on a field, as Guides › Icons judge each icon: the main icon on the
 * name's centre, the second on its value's centre. [OK]: every icon aligned. [CLOSE]: aligned,
 * but the rows' ink comes closer than 3 px, to fix in the icon (a mark to redraw). [OFF]: an
 * icon is not aligned.
 */
enum class BlendCheck { OK, CLOSE, OFF }

/** A map page: its layout name and each cell with its field. */
class MapShot(val name: String, val cells: List<Pair<PageCell, Shot>>)

/** What one page shows; [preview]: the Icons page's legend preview ([LegendPreview]). */
class PageShots(
    val board: List<Shot> = emptyList(),
    val fill: List<Shot> = emptyList(),
    val fillCaption: String = "",
    val sizes: List<Shot> = emptyList(),
    val maps: List<MapShot> = emptyList(),
    val preview: List<PreviewBlend> = emptyList(),
)

/**
 * Plans every field of the field app. It owns its engine, its metrics and its painter, and runs
 * only on the field app's lane: its engine fails a call on the main thread.
 */
class FieldPlanner(fonts: FontBook, val context: FieldAppContext) {
    private val engine = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = ProbeIcons.ink,
        iconChoices = IconChoicesGen,
        metrics = AndroidFieldMetrics(fonts, ProbeIcons.paths),
        callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
    )
    private val painter = FieldPainter(fonts, ProbeIcons.paths)

    /**
     * The same engine with the legend icons of a variant ([HeaderLegend]), for Header with the
     * Modifiers probe on a legend: an instance per variant, so each keeps its caches.
     */
    private val legendEngines = HeaderLegend.Variant.entries.associateWith { variant ->
        FieldEngine(
            tokens = FieldTokensGen,
            cells = CellTableGen,
            iconInk = ProbeIcons.ink,
            iconChoices = HeaderLegend.choices(variant),
            metrics = AndroidFieldMetrics(fonts, ProbeIcons.paths),
            callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
        )
    }

    /** The engine for [state]: a legend one in Header with the Modifiers probe on a legend. */
    private fun engine(state: FieldAppState): FieldEngine {
        if (state.style.layout != Layout.HEADER) return engine
        val variant = HeaderLegend.Variant.entries.firstOrNull { it.probe == state.avgBar }
        return variant?.let(legendEngines::getValue) ?: engine
    }

    /** Measures the second value's ink for the verdicts: on this planner's lane only. */
    private val ink = GuideArt(fonts)

    fun palette(spec: PaletteSpec): FieldPalette =
        FieldPalette.of(spec, ColourTableGen, FieldTokensGen)

    /** The shots of [state]'s page; for the Icons page, its legend preview alone. */
    fun page(state: FieldAppState): PageShots = when (state.page) {
        Page.FIELDS -> fields(state)
        Page.SIZES -> sizes(state)
        Page.ICONS -> PageShots(preview = legendPreview(state))
        Page.SAVE -> PageShots(board = board(state))
    }

    /**
     * The Icons page's legend preview ([LegendPreview]): every example of the families being
     * decided ([LegendPreview.GROUPS]), the second value under the name and above it, then every
     * other house blend with an icon still open (not marked Decided on the Icons page,
     * [IconsView.decided]), in Header in the smallest half-width cell, in each legend variant that
     * draws something of its own, after the same pair in today's Baseline. A pair that does not
     * plan is left out.
     */
    fun legendPreview(state: FieldAppState): List<PreviewBlend> {
        val header = state.copy(
            style = state.style.copy(layout = Layout.HEADER, secondaryLine = Line.BELOW),
            secondIcon = SecondIconProbe.FIXED,
        )
        val key = LegendPreview.cell(state.view.keyIcons)
        val ctx = context.assemble(header)
        val strings = context.appStrings(state)
        val decided = state.icons.decided ?: HeaderLegend.startDecided()
        fun name(id: ValueId) = context.catalogue.byId(id)?.let { strings[it.name] } ?: id.value
        fun ids(s: Shot) = s.plan.ops.filterIsInstance<DrawOp.Icon>().map { it.id }

        /** [pick] in [look]: `null` if it does not plan, or, [openOnly], has no open icon. */
        fun row(
            pick: SlotPick,
            look: FieldAppState,
            title: String,
            openOnly: Boolean,
            group: String,
        ) = runCatching {
                val content = content(look, Slot(1), pick, ctx)
                // Today's Header leaves with the POC: the pair is set against today's Baseline.
                val baseline = look.copy(
                    style = look.style.copy(layout = Layout.BASELINE),
                    avgBar = LegendPreview.PROBES.first().second,
                )
                val today = shot(baseline, key, content, LegendPreview.BASELINE, "")
                val legends = LegendPreview.PROBES.drop(1).map { (l, p) ->
                    shot(look.copy(avgBar = p), key, content, l, "")
                }
                // The icons with a mark, and the POC's zone heart where a legend shot draws it.
                val zone = legends.any { s -> ZoneProbe.HEART in ids(s) }
                val icons = (ids(today).filter(HeaderLegend::hasMarks) +
                    listOfNotNull(ZoneProbe.HEART.takeIf { zone })).distinct()
                val open = icons.isNotEmpty() && !icons.all { it in decided }
                if (openOnly && !open) return@runCatching null
                // A legend column that draws what a later one draws is left out.
                val kept = legends.filterIndexed { i, s ->
                    legends.drop(i + 1).none { ids(it) == ids(s) }
                }.map { s ->
                    val name = LegendPreview.label(ids(s), s.title)
                    Shot(s.plan, s.palette, name, s.caption, s.error, s.cell)
                }
                PreviewBlend(title, listOf(today) + kept, icons, group)
            }.getOrNull()

        val groups = LegendPreview.GROUPS.flatMap { group ->
            group.examples.flatMap { example ->
                example.lines.mapNotNull { line ->
                    val style = header.style.copy(
                        secondaryLine = line,
                        lapAvgBar = example.lapAvgBar,
                    )
                    val tags = listOfNotNull(
                        example.house?.let { if (it) "house blend" else "pair, not a house blend" },
                        "lap average bar on".takeIf { example.lapAvgBar },
                        "second value above the name".takeIf { line == Line.ABOVE },
                    )
                    val pick = example.pick
                    val title = "${name(pick.main)} + ${name(pick.second ?: pick.main)}" +
                        tags.joinToString("") { " · $it" }
                    row(pick, header.copy(style = style), title, openOnly = false, group.title)
                }
            }
        }
        if (LegendPreview.FOCUS_ONLY) return groups
        val shown = LegendPreview.GROUPS.flatMap { it.examples }
            .map { it.pick.main to it.pick.second }.toSet()
        val others = context.catalogue.blends
            .filter { (it.main to it.second) !in shown }
            .mapNotNull { blend ->
                val pick = SlotPick(blend.main, blend.second)
                val title = "${name(blend.main)} + ${name(blend.second)}"
                row(pick, header, title, openOnly = true, LegendPreview.OTHERS)
            }
        return groups + others
    }

    private fun fields(state: FieldAppState): PageShots {
        val ctx = context.assemble(state)
        val value = state.fill ?: state.focused.main
        val slot = Slot(state.focus + 1)
        val fill = StatePlan.fill(value, state.focused, ctx.catalogue).map { tile ->
            shot(state, state.boardCell, content(state, slot, tile.pick, ctx), tile.title, "")
        }
        return PageShots(board(state), fill, StatePlan.caption(value, ctx))
    }

    fun board(state: FieldAppState): List<Shot> {
        val ctx = context.assemble(state)
        return state.slots.mapIndexed { i, pick ->
            val title = "Blend ${i + 1} · ${pick.main.value} / ${pick.second?.value ?: "None"}"
            shot(state, state.boardCell, content(state, Slot(i + 1), pick, ctx), title, "")
        }
    }

    private fun sizes(state: FieldAppState): PageShots {
        val ctx = context.assemble(state)
        val slot = Slot(state.focus + 1)
        val focused = content(state, slot, state.focused, ctx)
        val pair = (focused as? FieldContent.Values)?.second != null
        val sizes = PageTable.sizes(state.view.keyIcons).map { key ->
            val cell = requireNotNull(CellTableGen.byKey(key)) { "no cell $key" }
            shot(state, key, focused, FitCaption.cell(cell), "").let {
                val caption = FitCaption.fit(it.plan.fit, pair)
                Shot(it.plan, it.palette, it.title, caption, it.error, it.cell, it.home, it.check)
            }
        }
        // The focused field first, then the board's next fields, a "--" field where it has fewer.
        val others = (1 until state.slots.size).map { (state.focus + it) % state.slots.size }
        val maps = PageTable.MAP_PAGES.map { name ->
            val cells = PageTable.cells(name, state.view.keyIcons, FieldTokensGen)
            MapShot(
                name,
                cells.mapIndexed { i, cell ->
                    val content = when {
                        i == 0 -> focused
                        i - 1 < others.size -> {
                            val at = others[i - 1]
                            content(state, Slot(at + 1), state.slots[at], ctx)
                        }
                        else -> DASHES
                    }
                    cell to shot(state, cell.key, content, cell.key, "")
                },
            )
        }
        return PageShots(sizes = sizes, maps = maps)
    }

    /** One field in [key], planned with the state's style; a plan that throws falls back. */
    fun shot(
        state: FieldAppState,
        key: String,
        content: FieldContent,
        title: String,
        caption: String,
        palette: PaletteSpec = state.palette(),
    ): Shot {
        val engine = engine(state)
        // The legend probe's heart-rate zone takes its own icon ([ZoneProbe]).
        val legend = state.style.layout == Layout.HEADER && state.avgBar != AvgBarProbe.ABOVE
        val shown = if (legend) ZoneProbe.swap(content) else content
        val spec = FieldSpec(engine.cell(key), shown, state.fieldStyle(), state.env())
        val colours = palette(palette)
        val icons = state.view.guides && state.view.iconGuides
        return try {
            // The legend probe's second icon closer, after the engine ([LegendSpacing]).
            val plan = LegendSpacing.tighter(engine.plan(spec), state)
            val check = if (icons) check(plan, key, state) else null
            Shot(plan, colours, title, caption, null, key, null, check)
        } catch (e: Exception) {
            Shot(engine.safePlan(spec), colours, title, caption, "safe plan: $e", key)
        }
    }

    /**
     * Whether each of [picks] keeps its icons aligned in the board's cell and style, as the icon
     * guides judge it: the main icon on the name's centre, the second on its value's centre. A
     * pick that does not plan counts as off.
     */
    fun blendChecks(state: FieldAppState, picks: List<SlotPick>): Map<SlotPick, BlendCheck> {
        val key = state.boardCell
        val ctx = context.assemble(state)
        return picks.mapNotNull { pick ->
            val check = runCatching {
                val content = content(state, Slot(1), pick, ctx)
                val engine = engine(state)
                val spec = FieldSpec(engine.cell(key), content, state.fieldStyle(), state.env())
                check(engine.plan(spec), key, state)
            }.getOrDefault(BlendCheck.OFF)
            pick to check
        }.toMap()
    }

    /**
     * The icon guides' verdict on [plan] in [key], in [state]'s style: in Baseline every icon on
     * the name; in Header with the Fixed place probe, the second icon is not judged.
     */
    private fun check(plan: FieldPlan, key: String, state: FieldAppState): BlendCheck {
        val baseline = state.style.layout == Layout.BASELINE
        val fixed = !baseline && state.secondIcon == SecondIconProbe.FIXED
        val set = Guides.alignment(
            plan,
            CellTableGen.byKey(key),
            ProbeIcons.ink::shapeOf,
            ink,
            baseline,
            if (fixed) GuideKind.ALIGNED else null,
        )
        return when {
            set.lines.any { it.kind == GuideKind.NOT_ALIGNED } -> BlendCheck.OFF
            (clearance.of(plan) ?: IconClearance.LIMIT) < IconClearance.LIMIT -> BlendCheck.CLOSE
            else -> BlendCheck.OK
        }
    }

    /** How close the icon rows come: drawn on this planner's lane only. */
    private val clearance = IconClearance()

    /** A slot's field; in Header with the marks probe, its second icon as its mark alone. */
    private fun content(state: FieldAppState, slot: Slot, pick: SlotPick, ctx: AssembleCtx) =
        StatePlan.content(slot, pick, ctx).let {
            if (state.style.layout != Layout.HEADER) {
                it
            } else {
                val marks = state.secondIcon == SecondIconProbe.MODIFIER
                if (marks) ProbeIcons.marksOnly(it) else it
            }
        }

    /** [plan] painted on its theme's `Cell` colour, as the gallery paints a case. */
    fun plain(plan: FieldPlan, palette: FieldPalette): Bitmap {
        val bitmap = Bitmap.createBitmap(plan.w, plan.h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        when (val cell = palette.fill(ColourRole.Cell)) {
            is Fill.Solid -> canvas.drawColor(cell.argb)
        }
        painter.draw(canvas, plan, palette)
        return bitmap
    }

    private companion object {
        /** The field of a map page where the board has no field left. */
        val DASHES = FieldContent.Values(
            name = FieldName("--", emptyList()),
            icons = emptyList(),
            main = MainText.Dashes,
            second = null,
        )
    }
}

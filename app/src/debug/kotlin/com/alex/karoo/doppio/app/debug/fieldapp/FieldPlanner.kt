package com.alex.karoo.doppio.app.debug.fieldapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.gen.SameProbeSetsGen
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.GuideKind
import com.alex.karoo.doppio.app.field.Guides
import com.alex.karoo.doppio.app.field.IconClearance
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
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
 * The icon guides' verdict on a field. [OK]: both icon rows in place. [CLOSE]: in place, but
 * the rows' ink comes closer than 3 px, to fix in the icon (a mark to redraw). [OFF]: an icon
 * is not where it belongs. No verdict (`null`) where the second icon cannot be judged: the
 * reference has none in that cell.
 */
enum class BlendCheck { OK, CLOSE, OFF }

/** A map page: its layout name and each cell with its field. */
class MapShot(val name: String, val cells: List<Pair<PageCell, Shot>>)

/** What one page shows. */
class PageShots(
    val board: List<Shot> = emptyList(),
    val fill: List<Shot> = emptyList(),
    val fillCaption: String = "",
    val sizes: List<Shot> = emptyList(),
    val maps: List<MapShot> = emptyList(),
)

/**
 * Plans every field of the field app. It owns its engine, its metrics and its painter, and runs
 * only on the field app's lane: its engine fails a call on the main thread.
 */
class FieldPlanner(fonts: FontBook, val context: FieldAppContext) {
    private val engine = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        probes = SameProbeSetsGen,
        metrics = AndroidFieldMetrics(fonts, IconPathsGen),
        callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
    )
    private val painter = FieldPainter(fonts, IconPathsGen)

    fun palette(spec: PaletteSpec): FieldPalette =
        FieldPalette.of(spec, ColourTableGen, FieldTokensGen)

    /** The shots of [state]'s page. */
    fun page(state: FieldAppState): PageShots = when (state.page) {
        Page.FIELDS -> fields(state)
        Page.SIZES -> sizes(state)
        Page.SAVE -> PageShots(board = board(state))
    }

    private fun fields(state: FieldAppState): PageShots {
        val ctx = context.assemble(state)
        val value = state.fill ?: state.focused.main
        val slot = Slot(state.focus + 1)
        val fill = StatePlan.fill(value, state.focused, ctx.catalogue).map { tile ->
            shot(state, state.boardCell, StatePlan.content(slot, tile.pick, ctx), tile.title, "")
        }
        return PageShots(board(state), fill, StatePlan.caption(value, ctx))
    }

    fun board(state: FieldAppState): List<Shot> {
        val ctx = context.assemble(state)
        return state.slots.mapIndexed { i, pick ->
            val title = "Blend ${i + 1} · ${pick.main.value} / ${pick.second?.value ?: "None"}"
            shot(state, state.boardCell, StatePlan.content(Slot(i + 1), pick, ctx), title, "")
        }
    }

    private fun sizes(state: FieldAppState): PageShots {
        val ctx = context.assemble(state)
        val slot = Slot(state.focus + 1)
        val focused = StatePlan.content(slot, state.focused, ctx)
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
                            StatePlan.content(Slot(at + 1), state.slots[at], ctx)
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
        val spec = FieldSpec(engine.cell(key), content, state.fieldStyle(), state.env())
        val colours = palette(palette)
        val icons = state.view.guides && state.view.iconGuides
        val home = if (icons) reference(state, key) else null
        return try {
            val plan = engine.plan(spec)
            val check = if (icons) check(plan, home, key) else null
            Shot(plan, colours, title, caption, null, key, home, check)
        } catch (e: Exception) {
            Shot(engine.safePlan(spec), colours, title, caption, "safe plan: $e", key, home)
        }
    }

    /**
     * Whether each of [picks] keeps its icons in place in the board's cell and style, as the icon
     * guides judge it: the main icon on the name's centre, the second where SPEED / AVG SPEED has
     * it. A pick that does not plan counts as off; one that cannot be judged has no entry.
     */
    fun blendChecks(state: FieldAppState, picks: List<SlotPick>): Map<SlotPick, BlendCheck> {
        val key = state.boardCell
        val reference = reference(state, key)
        val ctx = context.assemble(state)
        return picks.mapNotNull { pick ->
            val check = runCatching {
                val content = StatePlan.content(Slot(1), pick, ctx)
                val spec = FieldSpec(engine.cell(key), content, state.fieldStyle(), state.env())
                check(engine.plan(spec), reference, key)
            }.getOrDefault(BlendCheck.OFF)
            check?.let { pick to it }
        }.toMap()
    }

    /** The icon guides' verdict on [plan] in [key], against [reference]; `null` for none. */
    private fun check(plan: FieldPlan, reference: FieldPlan?, key: String): BlendCheck? {
        val set = Guides.icons(plan, reference, CellTableGen.byKey(key), IconInkGen::shapeOf)
        val kinds = set.lines.map { it.kind }.toSet()
        return when {
            GuideKind.MAIN_OFF in kinds || GuideKind.ICON_MOVED in kinds -> BlendCheck.OFF
            GuideKind.ICON_UNJUDGED in kinds -> null
            (clearance.of(plan) ?: IconClearance.LIMIT) < IconClearance.LIMIT -> BlendCheck.CLOSE
            else -> BlendCheck.OK
        }
    }

    /** How close the icon rows come: drawn on this planner's lane only. */
    private val clearance = IconClearance()

    /** The references of one state, by cell key: a page and its blend checks plan each once. */
    private var references: Pair<FieldAppState, MutableMap<String, FieldPlan?>>? = null

    /** SPEED / AVG SPEED in [key] with the state's style: the icon guides' reference. */
    private fun reference(state: FieldAppState, key: String): FieldPlan? {
        val known = references?.takeIf { it.first === state }?.second
            ?: mutableMapOf<String, FieldPlan?>().also { references = state to it }
        return known.getOrPut(key) {
            runCatching {
                val content = StatePlan.content(Slot(1), REFERENCE, context.assemble(state))
                engine.plan(FieldSpec(engine.cell(key), content, state.fieldStyle(), state.env()))
            }.getOrNull()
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
        /** The icon guides' reference: its icons count as in their place. */
        val REFERENCE = SlotPick(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)

        /** The field of a map page where the board has no field left. */
        val DASHES = FieldContent.Values(
            name = FieldName("--", emptyList()),
            icons = emptyList(),
            main = MainText.Dashes,
            second = null,
        )
    }
}

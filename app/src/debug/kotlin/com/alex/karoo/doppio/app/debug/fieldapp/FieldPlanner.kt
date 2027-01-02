package com.alex.karoo.doppio.app.debug.fieldapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Fill
import com.alex.karoo.doppio.app.core.field.IconInk
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LegendInk
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.GuideKind
import com.alex.karoo.doppio.app.field.Guides
import com.alex.karoo.doppio.app.field.IconClearance
import com.alex.karoo.doppio.app.field.paint.FieldPainter
import java.util.EnumMap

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
 * name's centre or [GuideArt.drop] under it, the second on its value's centre. [OK]: every icon
 * aligned. [CLOSE]: aligned, but the rows' ink comes closer than 3 px, to fix in the icon (a mark
 * to redraw). [OFF]: an icon is not aligned.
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

/** The ink of every drawing a field is painted with: both legends', then the plain icons'. */
val DRAWN_INK: IconInk = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)

/**
 * Plans every field of the field app. It owns its engine, its metrics and its painter, and runs
 * only on the field app's lane: its engine fails a call on the main thread.
 */
class FieldPlanner(fonts: FontBook, val context: FieldAppContext) {
    private val engine = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = DRAWN_INK,
        iconChoices = IconChoicesGen,
        headerIcons = HeaderIconsGen,
        baselineIcons = BaselineIconsGen,
        metrics = AndroidFieldMetrics(fonts, FieldIconPaths),
        callCheck = { check(Looper.myLooper() != Looper.getMainLooper()) },
    )
    private val painter = FieldPainter(fonts, FieldIconPaths)

    /** Measures the second value's ink for the verdicts: on this planner's lane only. */
    private val ink = GuideArt(fonts)

    fun palette(spec: PaletteSpec): FieldPalette =
        FieldPalette.of(spec, ColourTableGen, FieldTokensGen)

    /** The shots of [state]'s page; none for the Icons page, which asks for its own ([icon]). */
    fun page(state: FieldAppState): PageShots = when (state.page) {
        Page.FIELDS -> fields(state)
        Page.SIZES -> sizes(state)
        Page.ICONS -> PageShots()
        Page.SAVE -> PageShots(board = board(state))
    }

    private fun fields(state: FieldAppState): PageShots {
        val ctx = context.assemble(state)
        val value = state.fill ?: state.focused.main
        val slot = Slot(state.focus + 1)
        val fill = StatePlan.fill(value, state.focused, ctx.catalogue).map { tile ->
            val content = content(state, slot, tile.pick, ctx)
            shot(state, state.boardCell, content, tile.title, "")
        }
        return PageShots(board(state), fill, StatePlan.caption(value, ctx))
    }

    fun board(state: FieldAppState): List<Shot> {
        val ctx = context.assemble(state)
        return state.slots.mapIndexed { i, pick ->
            val title = "Blend ${i + 1} · ${pick.main.value} / ${pick.second?.value ?: "None"}"
            val content = content(state, Slot(i + 1), pick, ctx)
            shot(state, state.boardCell, content, title, "")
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

    /**
     * The field of the Icons page that shows [icon] in [set] ([IconUses.example]), or `null` where
     * none does: in the smallest half-width cell ([ICON_CELL]), in the app's default style of that
     * layout, the names in English as the captions, painted in [theme].
     */
    fun icon(set: IconSet, icon: IconId, theme: Theme): Bitmap? {
        val uses = iconUses.getOrPut(set) { IconUses(set) }
        val example = uses.example(icon) ?: return null
        val state = FieldAppState(
            view = ViewSettings(theme = theme),
            style = example.style(set),
            app = AppSettings(language = null, fieldNamesEnglish = true),
        )
        val content = content(state, Slot(1), example.pick, context.assemble(state))
        val shot = shot(state, ICON_CELL, content, icon.value, "")
        check(shot.error == null) { "${shot.error}" }
        return plain(shot.plan, shot.palette)
    }

    private val iconUses = EnumMap<IconSet, IconUses>(IconSet::class.java)

    private fun content(state: FieldAppState, slot: Slot, pick: SlotPick, ctx: AssembleCtx) =
        StatePlan.content(slot, pick, ctx, state.style.zoneLook, state.view.special)

    /**
     * The state's style; a field with zones of its own has them as a bar under any Zone look, and
     * what the specialty fields alone have.
     */
    private fun style(state: FieldAppState, content: FieldContent): FieldStyle {
        val ofOneValue = (content as? FieldContent.Values)?.bar != null
        val style = state.fieldStyle()
        return if (ofOneValue) style.copy(zoneBar = true, zonesAlike = true) else style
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
        val spec = FieldSpec(engine.cell(key), content, style(state, content), state.env())
        // The number of a bar decides its colours, and such a field is one under any Zone look.
        val ofBar = (content as? FieldContent.Values)?.bar != null
        val highlight = state.style.lastZones && state.style.zoneNumber
        val colours = palette(if (ofBar) palette.copy(lastZones = highlight) else palette)
        val icons = state.view.guides && state.view.iconGuides
        return try {
            val plan = engine.plan(spec)
            val check = if (icons) check(plan, key, state) else null
            Shot(plan, colours, title, caption, null, key, null, check)
        } catch (e: Exception) {
            Shot(engine.safePlan(spec), colours, title, caption, "safe plan: $e", key)
        }
    }

    /**
     * Whether each of [picks] keeps its icons aligned in the board's cell and style, as the icon
     * guides judge it: the main icon on the name's centre or [GuideArt.drop] under it, the second
     * on its value's centre. A pick that does not plan counts as off.
     */
    fun blendChecks(state: FieldAppState, picks: List<SlotPick>): Map<SlotPick, BlendCheck> {
        val key = state.boardCell
        val ctx = context.assemble(state)
        return picks.mapNotNull { pick ->
            val check = runCatching {
                val content = content(state, Slot(1), pick, ctx)
                val spec = FieldSpec(engine.cell(key), content, style(state, content), state.env())
                check(engine.plan(spec), key, state)
            }.getOrDefault(BlendCheck.OFF)
            pick to check
        }.toMap()
    }

    /**
     * The icon guides' verdict on [plan] in [key], in [state]'s style: in Baseline every icon on
     * the name or [GuideArt.drop] under it; in Header the second icon, in its one place per cell,
     * is not judged.
     */
    private fun check(plan: FieldPlan, key: String, state: FieldAppState): BlendCheck {
        val baseline = state.style.layout == Layout.BASELINE
        val set = Guides.alignment(
            plan,
            CellTableGen.byKey(key),
            DRAWN_INK::shapeOf,
            ink,
            baseline,
            if (baseline) null else GuideKind.ALIGNED,
            GuideArt.drop(key, baseline),
        )
        return when {
            set.lines.any { it.kind == GuideKind.NOT_ALIGNED } -> BlendCheck.OFF
            (clearance.of(plan) ?: IconClearance.LIMIT) < IconClearance.LIMIT -> BlendCheck.CLOSE
            else -> BlendCheck.OK
        }
    }

    /** How close the icon rows come: drawn on this planner's lane only. */
    private val clearance = IconClearance()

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

    companion object {
        /** The cell of the Icons page's fields, the smallest half-width one, and its px. */
        const val ICON_CELL = "236x125"
        const val ICON_W = 236
        const val ICON_H = 125

        /** The field of a map page where the board has no field left. */
        private val DASHES = FieldContent.Values(
            name = FieldName("--", emptyList()),
            icons = emptyList(),
            main = MainText.Dashes,
            second = null,
        )
    }
}

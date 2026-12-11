package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.LinkButton
import com.alex.karoo.doppio.ui.LinkLook
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `field`: one Blend, the slot of its route. Its field at the Karoo's own size on the
 * drafting panel; the rows House blend, Main value, Second value and On tap, each opening its
 * picker; the greyed More actions row under the construction tape (owner, 2026-12-10, KE-38:
 * POI and more come later); and Clear while a main value is stored. Opened alone (a tap on the
 * field set to Open this Blend), its back pill closes Doppio and draws the exit mark.
 *
 * A Blend without a main value, or with a value this build does not know, is an empty cup: the
 * panel shows the empty cup and both value rows say Empty. A second value without a main shows
 * on its row all the same. The record is never rewritten here, but by Clear or a picker.
 */
object FieldScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.slot) { "The screen field needs a slot" }
        val config = ctx.ui.fields[slot.n - 1]
        val known = config.known(ctx.catalogue)
        val main = config.main?.takeIf { known }?.let(ctx.catalogue::byId)
        val second = config.second?.takeIf { known }?.let(ctx.catalogue::byId)
        val title = ctx.t.format(StringIds.BAR_BLEND_N, slot.n)
        return menuPage(ctx, title, top = TOP, exit = ctx.root) {
            example(this, ctx, slot, main, second)
            rowList(
                this,
                listOf(
                    blendRow(ctx, slot, main, second),
                    mainRow(ctx, slot, main),
                    secondRow(ctx, slot, main, second),
                    tapRow(ctx, slot, config.tap),
                ),
                gap = 0,
            )
            moreActions(this, ctx)
            if (!config.isEmpty) clear(this, ctx, slot)
            start = StopId(if (main == null) "rBlend" else "rMain")
        }
    }

    /** The Blend's field at scale 1, centred on the drafting panel, or the empty cup. */
    private fun example(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: Slot,
        main: ValueDef?,
        second: ValueDef?,
    ) {
        val shot = Samples.ofSlot(ctx, slot)
        val top = col.y
        val inner = Field(
            id = ElementId("ex.inner"),
            rect = RectPx(
                Dims.COL_X + (Dims.COL_W - PreviewCell.W * SCALE) / 2,
                top + (PANEL_H - PreviewCell.H * SCALE) / 2,
                PreviewCell.W * SCALE,
                PreviewCell.H * SCALE,
            ),
            shot = shot,
            scale = SCALE,
            rotationDeg = 0.0,
        )
        col.add(
            Panel(
                id = ElementId("ex"),
                rect = Column.rect(PANEL_H),
                inner = inner,
                spoken = Speak.image(exampleLabel(ctx, shot, main, second)),
            ),
            AFTER_PANEL,
        )
    }

    /** House blend: the pair's category and line when it is one, else Pour a ready pair. */
    private fun blendRow(
        ctx: BuildCtx,
        slot: Slot,
        main: ValueDef?,
        second: ValueDef?,
    ): PickerItem<BuildCtx> {
        val blend = main?.let { ctx.catalogue.blendOf(it.id, second?.id) }
        val sub: String
        val spoken: String
        if (blend == null) {
            sub = ctx.t[StringIds.FIELD_HOUSE_BLEND_SUB]
            spoken = ctx.t[StringIds.FIELD_HOUSE_BLEND_LABEL_EMPTY]
        } else {
            val category =
                ctx.t[ctx.catalogue.blendCategories.first { it.id == blend.category }.name]
            val line = ctx.t[blend.line]
            sub = ctx.t.format(StringIds.JOIN_DOT, category, line)
            spoken = ctx.t.format(StringIds.FIELD_HOUSE_BLEND_LABEL, category, line)
        }
        return row(
            ctx, "rBlend", RowSlots.HOUSE_BLEND, StringIds.ROW_HOUSE_BLEND, sub, spoken,
            Route(ScreenId.BLENDS, slot = slot),
        )
    }

    /** Main value: the value's name, else Empty. */
    private fun mainRow(ctx: BuildCtx, slot: Slot, main: ValueDef?): PickerItem<BuildCtx> {
        val sub = main?.let { ctx.valueNames[it.name] } ?: ctx.t[StringIds.EMPTY]
        return row(
            ctx, "rMain", RowSlots.MAIN_VALUE, StringIds.MAIN_VALUE, sub,
            ctx.t.format(StringIds.FIELD_MAIN_LABEL, sub),
            Route(ScreenId.PICK_VALUE, slot = slot, role = PickRole.MAIN),
        )
    }

    /** Second value: the value's name, else Single shot after a main value, else Empty. */
    private fun secondRow(
        ctx: BuildCtx,
        slot: Slot,
        main: ValueDef?,
        second: ValueDef?,
    ): PickerItem<BuildCtx> {
        val (sub, said) = when {
            second != null -> ctx.valueNames[second.name].let { it to it }
            main != null ->
                ctx.t[StringIds.SINGLE_SHOT] to ctx.t[StringIds.FIELD_SECOND_SINGLE_LABEL]
            else -> ctx.t[StringIds.EMPTY].let { it to it }
        }
        return row(
            ctx, "rSec", RowSlots.SECOND_VALUE, StringIds.SECOND_VALUE, sub,
            ctx.t.format(StringIds.FIELD_SECOND_LABEL, said),
            Route(ScreenId.PICK_VALUE, slot = slot, role = PickRole.SECOND),
        )
    }

    /** A row that opens [to]. */
    private fun row(
        ctx: BuildCtx,
        id: String,
        icon: IconSlot,
        title: StringId,
        sub: String,
        spoken: String,
        to: Route,
    ): PickerItem<BuildCtx> = PickerItem(
        rowOf(ctx, id, RowKind.NAV, icon, title, sub, spoken = null),
        Stop(
            id = StopId(id),
            element = ElementId(id),
            pill = PillWord.OPEN,
            spoken = Speak.button(spoken),
            press = { Outcome(go = to) },
        ),
    )

    /** On tap: the choice stored, which opens the On tap picker (KE-38). */
    private fun tapRow(ctx: BuildCtx, slot: Slot, tap: TapId): PickerItem<BuildCtx> {
        val sub = ctx.t[OnTapScreen.nameOf(tap)]
        return row(
            ctx, "rTap", RowSlots.ON_TAP, StringIds.ON_TAP, sub,
            ctx.texts.joinPeriod(ctx.t[StringIds.ON_TAP], sub),
            Route(ScreenId.ON_TAP, slot = slot),
        )
    }

    /**
     * More actions: greyed, no stop, and the construction tape across it, "Coming in a later
     * update" (owner, 2026-12-10, KE-38: POI and more later). It has no second line.
     */
    private fun moreActions(col: Column<BuildCtx>, ctx: BuildCtx) {
        val name = ctx.t[StringIds.MORE_ACTIONS]
        val later = ctx.t[StringIds.COMING_IN_A_LATER_UPDATE]
        val row = col.add(
            rowOf(
                ctx, "rMore", RowKind.STATIC, null, StringIds.MORE_ACTIONS, "",
                Speak.text(ctx.texts.joinPeriod(name, later)),
            ),
            AFTER_MORE,
        )
        col.put(
            Tape(
                id = ElementId("tape"),
                rect = RectPx(TAPE_X, row.rect.y + tapeDown(row.rect.h), TAPE_W, TAPE_H),
                text = ctx.texts.upper(later),
                angleDeg = TAPE_ANGLE,
            ),
        )
    }

    /**
     * Clear: empties the Blend, stays, and says so. Gone after it, so the focus falls back. A
     * centred, outlined pill with the bin and its word, both as a row's icon and second line
     * (owner, 2026-12-11, picked on the Karoo).
     */
    private fun clear(col: Column<BuildCtx>, ctx: BuildCtx, slot: Slot) {
        val id = ElementId("clear")
        val text = ctx.t[StringIds.CLEAR_THIS_FIELD]
        val w = LinkButton.width(ctx.measure.width(text, TextStyle.SUB))
        val link = Link(
            id, RectPx((Dims.SCREEN_W - w) / 2, 0.0, w, CLEAR_H), text = text,
            look = LinkLook.BUTTON, mark = MarkIds.BIN,
        )
        col.add(link)
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.CLEAR,
                spoken = Speak.button(text),
                press = { c ->
                    c.editor.field(slot) { FieldConfig() }
                    Outcome(say = Said(StringIds.SAID_CLEARED))
                },
            ),
        )
    }

    /** A row across the screen, as high as its lines need ([Heights.row]). */
    private fun rowOf(
        ctx: BuildCtx,
        id: String,
        kind: RowKind,
        icon: IconSlot?,
        title: StringId,
        sub: String,
        spoken: Spoken?,
    ): Row {
        val titleLines = Lines.split(ctx.t[title], TextStyle.TITLE, ROW_SUB_W, ctx.measure)
        val subLines = if (sub.isEmpty()) {
            emptyList()
        } else {
            Lines.split(sub, TextStyle.SUB, ROW_SUB_W, ctx.measure)
        }
        return Row(
            id = ElementId(id),
            rect = RectPx(
                0.0,
                0.0,
                Dims.SCREEN_W.toDouble(),
                Heights.row(titleLines.size, subLines.size),
            ),
            kind = kind,
            icon = icon?.ref(),
            swatch = null,
            title = titleLines,
            sub = subLines,
            on = null,
            toggleWord = null,
            count = null,
            open = null,
            spoken = spoken,
        )
    }

    /**
     * The panel's spoken text: the empty cup, or each value's name with the sample its field
     * shows.
     */
    private fun exampleLabel(
        ctx: BuildCtx,
        shot: FieldShot,
        main: ValueDef?,
        second: ValueDef?,
    ): String {
        val values = shot.content as? FieldContent.Values
        if (values == null || main == null) return ctx.t[StringIds.FIELD_EXAMPLE_EMPTY_LABEL]
        val mainName = ctx.valueNames[main.name]
        val mainText = (values.main as? MainText.Text)?.text.orEmpty()
        if (second == null) {
            return ctx.t.format(StringIds.FIELD_EXAMPLE_SINGLE_LABEL, mainName, mainText)
        }
        return ctx.t.format(
            StringIds.FIELD_EXAMPLE_PAIR_LABEL,
            mainName,
            mainText,
            ctx.valueNames[second.name],
            sampleOf(values.second),
        )
    }

    /** What a second value shows, as the design says it: a zone as `Z` and its number. */
    private fun sampleOf(second: Second?): String = when (second) {
        is Second.Text -> second.text
        is Second.Zone -> "$ZONE_MARK${second.n}"
        else -> ""
    }
}

/** The column's top, under the title bar. */
private const val TOP = 76

/** The drafting panel: 200 high, 16 px over the rows; the field on it at the Karoo's own size. */
private const val PANEL_H = 200.0
private const val AFTER_PANEL = 16
private const val SCALE = 1.0

/** A row's title and second line wrap at 339.828125 px: the design's chevron is 12.17 px wide. */
private const val ROW_SUB_W = 339.828125

/** 16 px under More actions. */
private const val AFTER_MORE = 16

/**
 * The tape: x 184, 31 px under the top of More actions while the row is a row's height,
 * 262 × 34, turned −4°.
 */
private const val TAPE_X = 184.0
private const val TAPE_DOWN = 31.0
private const val TAPE_W = 262.0
private const val TAPE_H = 34.0
private const val TAPE_ANGLE = -4.0

/** The tape's place under the top of More actions, [h] high: centred as on a [Dims.ROW_H] row. */
private fun tapeDown(h: Double): Double = TAPE_DOWN + Math.round((h - Dims.ROW_H) / 2)

/** Clear: 60 high, centred, as wide as its bin and word ([LinkButton]). */
private const val CLEAR_H = 60.0

/** How the design writes a zone sample: `Z3` for zone 3. */
private const val ZONE_MARK = "Z"

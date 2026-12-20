package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.MainText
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
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.FieldStage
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
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `field`: one Blend, the slot of its route. Its field on the drafting panel, at the
 * Karoo's own size first and at its other sizes after a tap; the rows House blend, Main value,
 * Second value and On tap, each opening its picker; and Clear while a main value is stored.
 * Opened alone (a tap on the field set to Open this Blend), its back pill closes Doppio and draws
 * the exit mark.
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
            y += AFTER_TAP
            if (!config.isEmpty) clear(this, ctx, slot)
            start = StopId(if (main == null) "rBlend" else "rMain")
        }.copy(onGrey = true)
    }

    /**
     * The Blend's field in the middle of the drafting panel, or the empty cup. A tap on the panel
     * shows the field at its next size ([FieldSizes]), which the page forgets when the rider goes
     * back; a line at the panel's bottom says so. The empty cup has one size, no tap and no line.
     */
    private fun example(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        slot: Slot,
        main: ValueDef?,
        second: ValueDef?,
    ) {
        val shot = Samples.ofSlot(ctx, slot)
        val steps = shot.content != null
        val key = if (steps) FieldSizes.known(ctx.view.example) else shot.cellKey
        val panel = Column.rect(PANEL_H, x = 0.0, w = Dims.SCREEN_W.toDouble())
        val id = ElementId("ex")
        col.add(
            Panel(
                id = id,
                rect = panel,
                // The column moves the panel to its place, and it with it.
                inner = FieldStage(
                    id = ElementId("${id.id}.inner"),
                    rect = if (steps) panel.copy(h = PANEL_H - HINT_ROOM) else panel,
                    shot = shot.copy(cellKey = key),
                    next = shot.copy(cellKey = FieldSizes.after(key)).takeIf { steps },
                    scale = FieldSizes.scaleOf(key),
                    animated = !ctx.ui.app.reduceAnimation,
                ),
                spoken = Speak.image(exampleLabel(ctx, shot, main, second)),
                shadow = false,
            ),
            AFTER_PANEL,
        )
        if (!steps) return
        val hintH = Heights.text(TextStyle.SMALL, 1)
        col.put(
            Text(
                id = ElementId("exHint"),
                rect = Column.rect(hintH).copy(y = TOP + PANEL_H - HINT_UNDER - hintH),
                style = TextStyle.SMALL,
                lines = Lines.split(
                    ctx.t[StringIds.FIELD_RESIZE_HINT],
                    TextStyle.SMALL,
                    Dims.COL_W.toDouble(),
                    ctx.measure,
                ),
                align = TextAlign.CENTER,
            ),
        )
        col.touch(
            TouchTarget(id) { c ->
                Outcome(view = c.view.copy(example = FieldSizes.after(key)))
            },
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
     * Clear: empties the Blend, stays, and says so. Gone after it, so the focus falls back. A
     * centred, outlined pill with the bin and its word, both as a row's icon and second line, a
     * look chosen on the Karoo itself.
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
        val titleLines = Lines.split(ctx.t[title], TextStyle.TITLE, Dims.ROW_SUB_W, ctx.measure)
        val subLines = if (sub.isEmpty()) {
            emptyList()
        } else {
            Lines.split(sub, TextStyle.SUB, Dims.ROW_SUB_W, ctx.measure)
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

/**
 * The drafting panel fills the page from the title bar to the line over the first row, which is
 * 2 px high, and from side to side (KE-146).
 */
private const val TOP = Dims.BAR_H
private const val PANEL_H = 232.0
private const val AFTER_PANEL = 2

/**
 * The line at the panel's bottom stands 4 px over its edge, and the field in the middle of what is
 * over the last 36 px: the largest one ends 10 px over the line's box.
 */
private const val HINT_UNDER = 4
private const val HINT_ROOM = 36

/** Under On tap, over Clear: 24 px (was 16). */
private const val AFTER_TAP = 24

/** Clear: 60 high, centred, as wide as its bin and word ([LinkButton]). */
private const val CLEAR_H = 60.0

/** How the design writes a zone sample: `Z3` for zone 3. */
private const val ZONE_MARK = "Z"

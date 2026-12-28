package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.blocks.PairShown
import com.alex.karoo.doppio.app.shell.blocks.STAGE_H
import com.alex.karoo.doppio.app.shell.blocks.clearPill
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.openRow
import com.alex.karoo.doppio.app.shell.blocks.pairRows
import com.alex.karoo.doppio.app.shell.blocks.sizeStage
import com.alex.karoo.doppio.app.shell.blocks.tapRow
import com.alex.karoo.doppio.app.shell.inShort
import com.alex.karoo.doppio.app.shell.styleOf
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `field`: one Blend, the slot of its route. Its field on the drafting panel, at the
 * Karoo's own size first and at its other sizes after a tap; the rows House blend, Main value,
 * Second value, Style and On tap, each opening its page; and Clear while a main value is stored.
 * Opened alone (a tap on the field set to Open this Blend), its back pill closes Doppio and draws
 * the exit mark.
 *
 * A Blend without a main value, or with a value this build does not know, is an empty cup: the
 * panel shows the empty cup, both value rows say Empty and there is no Style row. A second value
 * without a main shows on its row all the same. The record is never rewritten here, but by Clear
 * or a picker.
 */
object FieldScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.slot) { "The screen field needs a slot" }
        val pair = PairShown(ctx, Cup.Blend(slot))
        val title = ctx.t.format(StringIds.BAR_BLEND_N, slot.n)
        return menuPage(ctx, title, top = TOP, exit = ctx.root) {
            val config = pair.cup.of(ctx.ui)
            val shot = Samples.ofSlot(ctx, slot)
            val spoken = exampleLabel(ctx, shot, pair.main, pair.second)
            sizeStage(this, ctx, shot, FieldSizes, STAGE_H, spoken)
            val style = if (pair.main == null) null else styleRow(ctx, slot, config)
            val rows = pairRows(ctx, pair) + listOfNotNull(style, tapRow(ctx, pair.cup))
            rowList(this, rows, gap = 0)
            y += AFTER_TAP
            if (!config.isEmpty) {
                // The style of its own goes with it.
                clearPill(this, ctx) { c -> c.editor.field(slot) { FieldConfig() } }
            }
            start = StopId(if (pair.main == null) "rBlend" else "rMain")
        }.copy(onGrey = true)
    }

    /**
     * Style (KE-199): Same as all fields, or for a Blend with a style of its own its layout and its
     * colour (a single shot's colour alone), with the tag. It opens the Blend's own Style page.
     */
    private fun styleRow(
        ctx: BuildCtx,
        slot: Slot,
        config: FieldConfig,
    ): PickerItem<BuildCtx> {
        val tag = FieldTag.CUSTOM_STYLE.takeIf { config.hasOwnStyle }
        val sub = if (tag == null) ctx.t[StringIds.STYLE_SAME] else
            ctx.inShort(ctx.styleOf(slot), single = config.second == null)
        val title = ctx.t[StringIds.STYLE]
        return openRow(
            ctx, "rStyle", RowSlots.STYLE, StringIds.STYLE, sub,
            ctx.texts.joinPeriod(tag?.spoken(ctx, title) ?: title, sub),
            Route(ScreenId.STYLE, slot = slot),
            tag = tag,
        )
    }
}

/** The drafting panel starts right under the title bar. */
private const val TOP = Dims.BAR_H

/** Under On tap, over Clear: 24 px (was 16). */
private const val AFTER_TAP = 24

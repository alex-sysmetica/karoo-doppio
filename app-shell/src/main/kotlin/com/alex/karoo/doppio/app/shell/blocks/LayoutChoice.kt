package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.ui.kit.Column

/**
 * Layout, Baseline or Header, of the style the page is about: on the Style pages, and for Heart
 * rate and Power on the page of the field (KE-206).
 *
 * A new layout also starts the Secondary font, as a preset does: Header at the name's narrow face,
 * Baseline at the main's. The layout already set keeps the rider's font, and each card draws the
 * font its pick gives.
 */
internal fun layoutChoice(col: Column<BuildCtx>, ctx: BuildCtx) {
    val style = ctx.style
    styleChoice(
        col, ctx, "sty", StringIds.LAYOUT, StringIds.STYLE_LAYOUT_HELP,
        listOf(Layout.BASELINE to StringIds.BASELINE, Layout.HEADER to StringIds.HEADER),
        style.layout,
        { StylePatch(layout = it, secondaryFont = fontOf(style, it)) },
    ) { s, v -> s.copy(layout = v, secondaryFont = fontOf(s, v) ?: s.secondaryFont) }
}

/**
 * The Secondary font a pick of [layout] starts, as its presets do: Header the name's narrow
 * face, Baseline the main's. `null` for the layout [style] has: it keeps the rider's font.
 */
private fun fontOf(style: StyleSettings, layout: Layout): SecondaryFont? = when {
    layout == style.layout -> null
    layout == Layout.HEADER -> SecondaryFont.NARROW
    else -> SecondaryFont.VALUE
}

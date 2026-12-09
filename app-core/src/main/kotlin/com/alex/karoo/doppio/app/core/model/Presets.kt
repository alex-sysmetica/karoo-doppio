package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen

/**
 * Applies one style preset to the global style, and finds the preset a style matches. Pure.
 *
 * A preset's own keys: a Baseline preset's layout, Highlight and Icon order; a Header preset's
 * layout, Highlight, Secondary side and Secondary line. Every other key of the style stays as the
 * rider set it. No preset is stored: the one in effect is the one whose own keys all match.
 *
 * A preset changes no font setting and no Main size: the Secondary font and Main size stay the
 * rider's (owner, 2026-12-09, KE-105; a preset used to start the font by its layout).
 */
object Presets {
    /** Writes only the own keys of the preset [id]. Throws on an id the table does not have. */
    fun apply(
        style: StyleSettings,
        id: PresetId,
        table: PresetTable = PresetTableGen,
    ): StyleSettings {
        val p = requireNotNull(table.byId(id)) { "No preset ${id.value}" }
        val laid = style.copy(layout = p.layout, highlight = p.highlight)
        return when (p.layout) {
            Layout.HEADER -> laid.copy(secondarySide = p.side, secondaryLine = p.line)
            else -> laid.copy(iconOrder = p.iconOrder)
        }
    }

    /** The one preset whose own keys all equal [style]'s, else `null`. */
    fun match(style: StyleSettings, table: PresetTable = PresetTableGen): PresetId? =
        table.rows.firstOrNull { apply(style, it.id, table) == style }?.id
}

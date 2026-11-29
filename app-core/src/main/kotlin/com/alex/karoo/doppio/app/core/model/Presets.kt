// STUB: owned by P2
package com.alex.karoo.doppio.app.core.model

/** Applies one style preset to the global style, and finds the preset a style matches. Pure. */
object Presets {
    /** Writes only the preset's own keys. The stub returns [style] unchanged. */
    fun apply(style: StyleSettings, id: PresetId): StyleSettings = style

    /** The one preset whose own keys all equal the style's, else `null`. The stub: `null`. */
    fun match(style: StyleSettings): PresetId? = null
}

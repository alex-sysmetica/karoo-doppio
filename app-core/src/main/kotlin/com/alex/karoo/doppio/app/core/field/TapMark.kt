package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.zoneKind

/**
 * The small icon a ride field shows for its tap (KE-167): the bell of Ring the bell, while the
 * Blend's switch is on. A tap that opens a page has none. It is no value icon, so no table of
 * those holds it: its drawing is `TapIconPaths` of `:app-field`, its [ink] stands here.
 *
 * The engine adds it to a finished plan (`TapIconPlace`): no value and no icon makes room for it,
 * so a field with it looks as without it but for the bell. Only the name does, where a bar of the
 * rider's zones puts the bell beside it (KE-206).
 */
object TapMark {
    /** The bell with a line of sound on each side. */
    val BELL = IconId("tap_ring_bell")

    /** The bell's ink in the units of its 38-unit box: as wide on each side of the middle. */
    val ink = Ink(left = 3.58, top = 5.51, right = 34.42, bottom = 32.49)

    data class Ink(val left: Double, val top: Double, val right: Double, val bottom: Double)

    /** The icon of the field of [config] in its stored colour, `null` for none. */
    fun of(config: FieldConfig): TapIcon? =
        if (config.tapIcon && config.tap == TapIds.RING_BELL) {
            TapIcon(BELL, config.tapIconColour)
        } else {
            null
        }

    /**
     * The icon of a specialty field: a field of one value has that of its tap, as a Blend has
     * (KE-206). A card of a Trio has no room for one.
     */
    fun of(config: SpecialConfig): TapIcon? =
        if (config.zoneKind == null) null else of(config.shown.single())
}

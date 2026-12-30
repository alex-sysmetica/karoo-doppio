package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.zoneKind

/**
 * The small icon a ride field shows for its tap, while the Blend's switch is on: the bell of Ring
 * the bell (KE-167), the camera of Take a screenshot and the camcorder of Record a video (KE-216).
 * A tap that opens a page has none. It is no value icon, so no table of those holds it: its
 * drawing is `TapIconPaths` of `:app-field`, its ink stands here ([inkOf]).
 *
 * The engine adds it to a finished plan (`TapIconPlace`): no value and no icon makes room for it,
 * so a field with it looks as without it but for the tap's icon. Only the name does, where a bar of
 * the rider's zones puts the tap's icon beside the value's (KE-206).
 */
object TapMark {
    /** The bell with a line of sound on each side. */
    val BELL = IconId("tap_ring_bell")

    val CAMERA = IconId("tap_screenshot")

    /** The camcorder. The space over its lens is the [DOT]'s. */
    val VIDEO = IconId("tap_record_video")

    /** The dot of a recording, drawn in the box of [VIDEO] ([TapSign.DOT]). */
    val DOT = IconId("tap_record_dot")

    /** The tick of a capture that is saved, drawn in the icon's place ([TapSign.DONE]). */
    val DONE = IconId("tap_capture_done")

    /** The warning triangle in the icon's place, filled, and its outline with the sign on top. */
    val WARNING = IconId("tap_warning")
    val WARNING_INK = IconId("tap_warning_ink")

    /** The bell's ink in the units of its 38-unit box: as wide on each side of the middle. */
    val ink = Ink(left = 3.58, top = 5.51, right = 34.42, bottom = 32.49)

    private val cameraInk = Ink(left = 3.58, top = 6.36, right = 34.42, bottom = 31.64)

    /** With its dot, so the dot has its room before a recording starts. */
    private val videoInk = Ink(left = 4.33, top = 5.55, right = 33.67, bottom = 32.45)

    /** The highest and the lowest ink of any of them, the dot and the tick with it. */
    internal val HIGHEST = minOf(ink.top, cameraInk.top, videoInk.top)
    internal val LOWEST = maxOf(ink.bottom, cameraInk.bottom, videoInk.bottom)

    /** The ink of a tap's icon in the units of its 38-unit box. It gives the icon its place. */
    fun inkOf(id: IconId): Ink = when (id) {
        CAMERA -> cameraInk
        VIDEO -> videoInk
        else -> ink
    }

    data class Ink(val left: Double, val top: Double, val right: Double, val bottom: Double)

    /** The icon of the field of [config] in its stored colour with its sign, `null` for none. */
    fun of(config: FieldConfig, signs: CaptureSigns = CaptureSigns()): TapIcon? {
        if (!config.tapIcon) return null
        return when (config.tap) {
            TapIds.RING_BELL -> TapIcon(BELL, config.tapIconColour)
            TapIds.SCREENSHOT -> TapIcon(CAMERA, config.tapIconColour, signs.camera)
            TapIds.RECORD_VIDEO -> TapIcon(VIDEO, config.tapIconColour, signs.video)
            else -> null
        }
    }

    /**
     * The icon of a specialty field: a field of one value has that of its tap, as a Blend has
     * (KE-206). A card of a Trio has no room for one.
     */
    fun of(config: SpecialConfig, signs: CaptureSigns = CaptureSigns()): TapIcon? =
        if (config.zoneKind == null) null else of(config.shown.single(), signs)
}

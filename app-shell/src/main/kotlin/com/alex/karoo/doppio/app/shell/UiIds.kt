package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.PictureRef

/**
 * The row icon slots a screen passes to a `Row`, as `RowSlots.FIELDS.ref()`. The `cat_*` and
 * `flag_*` slots are data, not constants: `GroupDef.iconSlot` and `LanguageDef.flagSlot`.
 */
object RowSlots {
    val FIELDS = IconSlot("row_fields")

    /** Specialty fields: a page with a row of three cells and a mountain graph under it. */
    val SPECIALS = IconSlot("row_special")
    val STYLE = IconSlot("row_style")
    val SETTINGS = IconSlot("row_settings")
    val HOUSE_BLEND = IconSlot("row_house_blend")
    val MAIN_VALUE = IconSlot("row_main_value")
    val SECOND_VALUE = IconSlot("row_second_value")
    val ON_TAP = IconSlot("row_on_tap")

    /** Trim the peaks: a peak with its top cut off under a dashed line. */
    val TRIM = IconSlot("row_trim")

    /** The cards of a Trio: a field of three cells with that one filled. */
    val CARD_LEFT = IconSlot("row_card_left")
    val CARD_MIDDLE = IconSlot("row_card_middle")
    val CARD_RIGHT = IconSlot("row_card_right")
    val PRESETS = IconSlot("row_presets")

    /** Save as default style: a disk. */
    val SAVE = IconSlot("row_save")
    val NIGHT = IconSlot("row_night")
    val LANGUAGE = IconSlot("row_language")
    val RIDER = IconSlot("row_rider")
    val ACCESSIBILITY = IconSlot("row_accessibility")

    /** The flask of Developer, and of a debug build's Debug inside it. */
    val DEBUG = IconSlot("row_debug")
    val INTRO = IconSlot("row_intro")
    val HELP = IconSlot("row_help")
    val LICENCES = IconSlot("row_licences")

    /** Screenshots, Show QR code on its page, and Share on a card there (KE-238). */
    val SHOTS = IconSlot("row_shots")
    val QR = IconSlot("row_qr")
    val SHARE = IconSlot("row_share")

    /** Select and Select all there: a circle with a tick; Select none: the circle alone. */
    val PICK = IconSlot("row_pick")
    val PICK_NONE = IconSlot("row_pick_none")
}

/**
 * The icons of the On tap picker that are not a row's (KE-38): None, the sign "not"; Open this
 * field, the Fields grid with one cell filled; Ring the bell, a bell (KE-167); Take a screenshot, a
 * camera, and Record a video, a camcorder (KE-216); More actions, an update arrow.
 */
object TapIcons {
    val NONE = IconSlot("tap_none")
    val OPEN_FIELD = IconSlot("tap_open_field")
    val RING_BELL = IconSlot("tap_ring_bell")
    val SCREENSHOT = IconSlot("tap_screenshot")
    val RECORD_VIDEO = IconSlot("tap_record_video")

    /** The triangle of a capture that is not allowed. */
    val WARNING = IconSlot("tap_warning")
    val MORE = IconSlot("tap_more")
}

// The kit never sees an app-core id: these turn one into the kit's name, the id's string as is.

/** The slot as the kit's icon name. */
fun IconSlot.ref(): IconRef = IconRef(value)

/** The picture as the kit's picture name; a tinted picture passes the colour shown as [tint]. */
fun PictureId.ref(tint: ColourId? = null): PictureRef = PictureRef(value, tint?.ref())

/** The picture with [rider] on it, in the jersey of [colour] (KE-204). */
fun PictureId.ref(colour: ColourId, rider: HomeRider): PictureRef =
    PictureRef(value, colour.ref(), rider.id)

/** The colour as the kit's colour name. */
fun ColourId.ref(): ColourRef = ColourRef(value)

package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.ui.Announcement
import com.alex.karoo.doppio.ui.Destination

/**
 * Where a stack entry points: a screen and its arguments. [slot]: the Blend that `field`,
 * `blends`, `pickValue` and `onTap` read or write; `style`, `presets` and `colour` with one are
 * that Blend's own, without one those of all Blends (KE-199). `style` and `colour` with a
 * [special] are that specialty field's (KE-209), and so is `presets` for one of one value
 * (KE-206). [role]: which value `pickValue` fills.
 * [special]: the specialty field a page is about in place of a Blend, and [card] the one of its
 * cards, from 0, that `specialCard`, `specialPlace`, `blends` and `pickValue` are for (KE-201).
 * `specialCard` goes along with its card: this is where that stood when the page was opened
 * (KE-242). [link]: one of [PhoneLinks], what `phone` shows a QR code for, `shot` begins with and
 * `shotDelete` asks about (KE-238). The app pushes only routes, so `Screens` and the controller
 * cast an entry's route back to [Route].
 */
data class Route(
    val screen: ScreenId,
    val slot: Slot? = null,
    val role: PickRole? = null,
    val special: SpecialSlot? = null,
    val card: Int? = null,
    val link: String? = null,
) : Destination

/** An announcement as data: a string id and its arguments. No text is built in the engine. */
data class Said(val id: StringId, val args: List<Arg> = emptyList()) : Announcement

/** One argument of a [Said]: a ready text, a string id, a value (said by its name), a number. */
sealed interface Arg {
    data class Text(val text: String) : Arg

    data class Str(val id: StringId) : Arg

    data class Value(val id: ValueId) : Arg

    data class Num(val n: Int) : Arg
}

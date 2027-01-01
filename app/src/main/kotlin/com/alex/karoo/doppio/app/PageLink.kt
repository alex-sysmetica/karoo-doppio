package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.capture.CaptureRequest
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.CardPage
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.hasOwnZones
import com.alex.karoo.doppio.app.core.model.tapOf
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId

/**
 * A page of the app that opens straight from outside it, by the intent action
 * `<package name>.<suffix>`: the Control Center cards ask for them (`ride.DrawerCards`), and so
 * does a tap on a ride field ([TapTargets], KE-38), which carries its number in [EXTRA_SLOT].
 * `MainActivity` opens the page alone, the bottom of its stack, so ◀ closes Doppio and the rider
 * is back where they were (KE-113). [page] gives a card's texts; a field has no card. [screen]:
 * the page's screen, which no other start puts at the bottom of a stack.
 *
 * The actions are declared on `MainActivity` in the manifest and frozen in `ids.lock` (family
 * `action`): a suffix never changes.
 */
enum class PageLink(val suffix: String, val page: CardPage?, val screen: ScreenId) {
    FIELDS("OPEN_FIELDS", CardPage.FIELDS, ScreenId.FIELDS),
    STYLE("OPEN_STYLE", CardPage.STYLE, ScreenId.STYLE),
    BLEND("OPEN_BLEND", null, ScreenId.FIELD),
    SPECIAL("OPEN_SPECIAL", null, ScreenId.SPECIAL),
    ;

    /** The intent action of this page for the app [packageName]. */
    fun action(packageName: String): String = "$packageName.$suffix"

    /**
     * The page a start opens, for the Blend [slot] a tap on a ride field came from; 0 from a card.
     * The Style page of a Blend with a style of its own is that Blend's (KE-199): the shared one
     * would not change the field the rider tapped. [special] is the place of a specialty field the
     * tap came from, whose Style page is its own in the same way (KE-209); with nothing but zones
     * of its own the field's page opens, which has their settings and the way to Style (KE-206).
     * [BLEND] opens nothing without a Blend, and [SPECIAL], where [slot] is the place, nothing
     * without a place.
     */
    fun route(
        slot: Int,
        fields: List<FieldConfig>,
        special: Int = 0,
        specials: List<SpecialConfig> = emptyList(),
    ): Route? {
        val blend = slot.takeIf { it in 1..Blends.COUNT }?.let(::Slot)
        return when (this) {
            FIELDS -> Route(screen)
            STYLE -> {
                val place = placeOf(special)
                val field = place?.let { specials[it.n - 1] }
                when {
                    field == null -> Route(screen, blend?.takeIf { fields[it.n - 1].hasOwnStyle })
                    field.hasOwnStyle -> Route(screen, special = place)
                    field.hasOwnZones -> Route(ScreenId.SPECIAL, special = place)
                    else -> Route(screen)
                }
            }
            BLEND -> blend?.let { Route(screen, it) }
            SPECIAL -> placeOf(slot)?.let { Route(screen, special = it) }
        }
    }

    private fun placeOf(n: Int): SpecialSlot? =
        n.takeIf { it in 1..Specials.COUNT }?.let(::SpecialSlot)

    companion object {
        /**
         * The tapped Blend, or for [SPECIAL] the specialty field, by its number from 1, as an int
         * extra. 0 where a specialty field opens another page: its number would be a Blend's.
         */
        const val EXTRA_SLOT = "doppio.slot"

        /**
         * The tapped specialty field by its place from 1, as an int extra, where the tap opens
         * [STYLE]: the page may be the field's own. 0 for every other start.
         */
        const val EXTRA_SPECIAL = "doppio.special"

        /** The key of the cell the tapped ride field has: the field's page shows that size. */
        const val EXTRA_CELL = "doppio.cell"

        /** `true` on a start from a tap on a ride field: no card was used. */
        const val EXTRA_TAPPED = "doppio.tapped"

        /**
         * Whether a start opens its page now. A tap on a ride field always does: no first run in
         * the middle of a ride (KE-119). A card waits until it is done.
         */
        fun opensNow(tapped: Boolean, introDone: Boolean): Boolean = tapped || introDone

        /** The link to the page of [place]. */
        fun of(place: FieldPlace): PageLink = when (place) {
            is Slot -> BLEND
            is SpecialSlot -> SPECIAL
        }

        /** The link of [page]. */
        fun of(page: CardPage): PageLink = entries.single { it.page == page }

        /** The page [action] asks for, or `null` when it is none of them. */
        fun of(action: String?, packageName: String): PageLink? =
            entries.firstOrNull { it.action(packageName) == action }
    }
}

/**
 * What a tap on a ride field does: opens a page ([TapTarget]), rings the bell ([RingBell]) or
 * captures the screen ([CaptureTap]).
 */
sealed interface FieldTap

/** Rings the Karoo's beeper (`ride.BellReceiver`, KE-167) at the field's [volume] (KE-196). */
data class RingBell(val volume: Int) : FieldTap

/**
 * Captures the screen as [request] says (KE-216): at once while [direct], else through a page that
 * asks the rider first (`capture.CaptureActivity`).
 */
data class CaptureTap(val request: CaptureRequest, val direct: Boolean) : FieldTap

/**
 * What a tap on a ride field opens: [link] for the field in [slot] ([PageLink.route]), and for the
 * field's own page the key of its [cell]; `null` for another page, and for a placeholder, which
 * has no sizes.
 */
data class TapTarget(
    val link: PageLink,
    val slot: FieldPlace,
    val cell: String? = null,
) : FieldTap {
    /** The number the start carries ([PageLink.EXTRA_SLOT]). */
    val number: Int get() = if (slot is SpecialSlot && link != PageLink.SPECIAL) 0 else slot.n

    /** The place it carries beside that ([PageLink.EXTRA_SPECIAL]). */
    val special: Int get() = if (slot is SpecialSlot && link == PageLink.STYLE) slot.n else 0

    /**
     * Tells the pending intent of this target from every other's: their extras do not. A field may
     * stand on two pages in two sizes, so the size counts too (KE-146).
     */
    val requestCode: Int
        get() {
            // 0 for no cell, and for one the table does not have.
            val size = CellTableGen.all.indexOfFirst { it.key == cell } + 1
            // A target has one of the two numbers, or none.
            val from = if (special > 0) Blends.COUNT + special else number
            val numbers = Blends.COUNT + Specials.COUNT + 1
            return (size * numbers + from) * PageLink.entries.size + link.ordinal
        }
}

/**
 * The tap of a ride field (KE-38). None, and the profile editor's preview, have no target: such a
 * field takes no tap, so the Karoo's own long-press stays. An [unset] field, the placeholder of
 * an empty one, always opens its page, whatever its tap, until a value is picked (KE-119).
 * [cell]: the key of the cell the field has. [direct]: whether a capture may start at once. [app]
 * has the tap of every field without a choice of its own (KE-238).
 */
object TapTargets {
    fun of(
        config: FieldConfig,
        slot: FieldPlace,
        preview: Boolean,
        unset: Boolean,
        cell: String,
        direct: Boolean = false,
        app: AppSettings = AppSettings(),
    ): FieldTap? {
        if (preview) return null
        val own = PageLink.of(slot)
        if (unset) return TapTarget(own, slot)
        val link = when (config.tapOf(app)) {
            TapIds.OPEN_BLEND -> own
            TapIds.OPEN_FIELDS -> PageLink.FIELDS
            TapIds.OPEN_STYLE -> PageLink.STYLE
            TapIds.RING_BELL -> return RingBell(config.bellVolume)
            TapIds.SCREENSHOT ->
                return CaptureTap(CaptureRequest.screenshot(config.captureBeep), direct)
            TapIds.RECORD_VIDEO -> return CaptureTap(
                CaptureRequest.video(config.videoLength, config.captureBeep), direct,
            )
            else -> return null
        }
        return TapTarget(link, slot, cell.takeIf { link == own })
    }
}

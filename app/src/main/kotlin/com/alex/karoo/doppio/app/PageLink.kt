package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.CardPage
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId

/**
 * A page of the app that opens straight from outside it, by the intent action
 * `<package name>.<suffix>`: the Control Center cards ask for them (`ride.DrawerCards`), and so
 * does a tap on a ride field ([TapTargets], KE-38), which carries its Blend in [EXTRA_SLOT].
 * `MainActivity` opens the page alone, the bottom of its stack, so ◀ closes Doppio and the rider
 * is back where they were (KE-113). [page] gives a card's texts; [BLEND] has no card. [screen]:
 * the page's screen, which no other start puts at the bottom of a stack.
 *
 * The actions are declared on `MainActivity` in the manifest and frozen in `ids.lock` (family
 * `action`): a suffix never changes.
 */
enum class PageLink(val suffix: String, val page: CardPage?, val screen: ScreenId) {
    FIELDS("OPEN_FIELDS", CardPage.FIELDS, ScreenId.FIELDS),
    STYLE("OPEN_STYLE", CardPage.STYLE, ScreenId.STYLE),
    BLEND("OPEN_BLEND", null, ScreenId.FIELD),
    ;

    /** The intent action of this page for the app [packageName]. */
    fun action(packageName: String): String = "$packageName.$suffix"

    /**
     * The page a start opens, for the Blend [slot] a tap on a ride field came from; 0 from a card.
     * The Style page of a Blend with a style of its own is that Blend's (KE-199): the shared one
     * would not change the field the rider tapped. [BLEND] opens nothing without a Blend.
     */
    fun route(slot: Int, fields: List<FieldConfig>): Route? {
        val blend = slot.takeIf { it in 1..Blends.COUNT }?.let(::Slot)
        return when (this) {
            FIELDS -> Route(screen)
            STYLE -> Route(screen, blend?.takeIf { fields[it.n - 1].hasOwnStyle })
            BLEND -> blend?.let { Route(screen, it) }
        }
    }

    companion object {
        /** The Blend a tapped ride field shows, by its number from 1, as an int extra. */
        const val EXTRA_SLOT = "doppio.slot"

        /** The key of the cell the tapped ride field has, for [BLEND]: its page shows that size. */
        const val EXTRA_CELL = "doppio.cell"

        /** `true` on a start from a tap on a ride field: no card was used. */
        const val EXTRA_TAPPED = "doppio.tapped"

        /**
         * Whether a start opens its page now. A tap on a ride field always does: no first run in
         * the middle of a ride (KE-119). A card waits until it is done.
         */
        fun opensNow(tapped: Boolean, introDone: Boolean): Boolean = tapped || introDone

        /** The link of [page]. */
        fun of(page: CardPage): PageLink = entries.single { it.page == page }

        /** The page [action] asks for, or `null` when it is none of them. */
        fun of(action: String?, packageName: String): PageLink? =
            entries.firstOrNull { it.action(packageName) == action }
    }
}

/** What a tap on a ride field does: opens a page ([TapTarget]) or rings the bell ([RingBell]). */
sealed interface FieldTap

/** Rings the Karoo's beeper (`ride.BellReceiver`, KE-167) at the Blend's [volume] (KE-196). */
data class RingBell(val volume: Int) : FieldTap

/**
 * What a tap on a ride field opens: [link] for the Blend [slot] ([PageLink.route]), and for
 * [PageLink.BLEND] the key of the field's [cell]; `null` for another page, and for a placeholder,
 * which has no sizes.
 */
data class TapTarget(
    val link: PageLink,
    val slot: Slot,
    val cell: String? = null,
) : FieldTap {
    /**
     * Tells the pending intent of this target from every other's: their extras do not. A Blend may
     * stand on two pages in two sizes, so the size counts too (KE-146).
     */
    val requestCode: Int
        get() {
            // 0 for no cell, and for one the table does not have.
            val size = CellTableGen.all.indexOfFirst { it.key == cell } + 1
            return (size * (Blends.COUNT + 1) + slot.n) * PageLink.entries.size + link.ordinal
        }
}

/**
 * The tap of a ride field (KE-38). None, and the profile editor's preview, have no target: such a
 * field takes no tap, so the Karoo's own long-press stays. An [unset] field, the placeholder of
 * an empty Blend, always opens its Blend, whatever its tap, until a value is picked (KE-119).
 * [cell]: the key of the cell the field has.
 */
object TapTargets {
    fun of(
        config: FieldConfig,
        slot: Slot,
        preview: Boolean,
        unset: Boolean,
        cell: String,
    ): FieldTap? {
        if (preview) return null
        if (unset) return TapTarget(PageLink.BLEND, slot)
        val link = when (config.tap) {
            TapIds.OPEN_BLEND -> PageLink.BLEND
            TapIds.OPEN_FIELDS -> PageLink.FIELDS
            TapIds.OPEN_STYLE -> PageLink.STYLE
            TapIds.RING_BELL -> return RingBell(config.bellVolume)
            else -> return null
        }
        return TapTarget(link, slot, cell.takeIf { link == PageLink.BLEND })
    }
}

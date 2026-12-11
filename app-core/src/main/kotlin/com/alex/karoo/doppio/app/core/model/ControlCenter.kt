package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds

/**
 * A page that Doppio's Control Center cards open (KE-113): its name and the line under a card's
 * header, which says what Open does.
 */
enum class CardPage(val title: StringId, val help: StringId) {
    FIELDS(StringIds.FIELDS, StringIds.CARD_FIELDS_HELP),
    STYLE(StringIds.STYLE, StringIds.CARD_STYLE_HELP),
}

/** A card's texts as Doppio hands them to the Karoo: the Karoo draws the header in capitals. */
data class CardText(val page: CardPage, val header: String, val help: String)

/**
 * The texts of Doppio's Control Center cards, for the cards and for the preview of Settings ›
 * Card colour alike (owner, 2026-12-10, KE-113):
 *
 * - The header begins with what the card opens, then the app: "Fields · Doppio". A closed card
 *   shows its header alone, so it names the page.
 * - The line under it, which the Karoo shows on the open card, says what a tap does, until a
 *   card has opened its page once ([AppState.cardHelpSeen]); from the next ride it is empty,
 *   and the Karoo draws the open card's strip with nothing in it (owner: fine).
 * - The language is the field names': English while Field names in English is on, as the
 *   Control Center is the Karoo's own, like a ride page; else the app language.
 */
object ControlCenterCards {
    /**
     * Fields and Style, as the Karoo lists them: the one posted last comes first. No Settings
     * card: the owner kept the two a rider wants mid-ride (2026-12-10).
     */
    val NEWEST_FIRST: List<CardPage> = listOf(CardPage.FIELDS, CardPage.STYLE)

    /** The language of the cards: the field names', from the Karoo's language and [zone]. */
    fun lang(app: AppSettings, system: String, zone: String): Lang =
        LangRule.field(app, system, zone)

    /** The texts of [page]'s card from the table [t]; [helpSeen]: no line under the header. */
    fun text(t: Strings, page: CardPage, helpSeen: Boolean): CardText = CardText(
        page = page,
        header = t.format(StringIds.JOIN_DOT, t[page.title], t[StringIds.DOPPIO]),
        help = if (helpSeen) "" else t[page.help],
    )
}

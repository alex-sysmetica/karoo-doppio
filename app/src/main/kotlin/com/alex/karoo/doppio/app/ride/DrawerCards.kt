package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.ControlCenterCards
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.store.ConfigStore
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.SystemNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Doppio's cards in the Karoo's Control Center, its top drawer: Fields, Style and Settings, each
 * with Open, which opens that page alone (owner, 2026-12-10, KE-113). The SDK cannot add a page
 * or a panel to the Control Center, only these notifications (`SystemNotification`).
 *
 * The cards are always there: posted each time the extension service starts, so a card the rider
 * dismissed comes back at the next start; posted again when the app language or the card colour
 * changes; and posted again when a card opened the app ([again]), as the Karoo removes the card
 * whose Open the rider tapped. Each card keeps its id, so posting it again replaces it. Until the
 * Karoo is connected a card waits and tries again. The Karoo shows the newest card first and four
 * at most before "+n more".
 */
class DrawerCards(
    private val service: KarooSystemService,
    private val texts: DrawerCardTexts,
    private val again: StateFlow<Int>,
) {
    /** Posts the cards in [scope], again at each change of language or ask, until [scope] ends. */
    fun start(scope: CoroutineScope): Job = scope.launch {
        combine(texts.looks(), again) { look, _ -> look }.collectLatest { look ->
            for (card in texts.cards(look)) {
                while (!service.dispatch(card.notification())) delay(RETRY_MS)
            }
        }
    }

    private companion object {
        /** The wait before a card that found no connection tries again. */
        const val RETRY_MS = 2_000L
    }
}

/**
 * One card: [id] stays the same at every post, [actionIntent] is its page's action. The Karoo
 * gives each kind of card its own colour and icon, and no other: blue is its "education" card
 * with a light bulb, purple its "update" card with the device (owner, 2026-12-10).
 */
data class DrawerCard(
    val id: String,
    val header: String,
    val message: String,
    val action: String,
    val actionIntent: String,
    val colour: CardColour,
) {
    fun notification(): SystemNotification = SystemNotification(
        id = id,
        message = message,
        header = header,
        style = when (colour) {
            CardColour.BLUE -> SystemNotification.Style.EDUCATION
            CardColour.PURPLE -> SystemNotification.Style.UPDATE
        },
        action = action,
        actionIntent = actionIntent,
    )
}

/** What the cards are made from: the app language and the rider's card colour. */
data class CardLook(val lang: Lang, val colour: CardColour)

/**
 * The cards' texts and actions, with no Android type: the texts of [ControlCenterCards] (the
 * page, then Doppio; the line saying what Open does; the field names' language) and the button
 * Open.
 */
class DrawerCardTexts(
    private val config: ConfigStore,
    private val locale: LocaleSource,
    private val strings: (Lang) -> Strings,
    private val packageName: String,
) {
    /** The cards' language and colour, now and at each change. */
    fun looks(): Flow<CardLook> =
        combine(config.app, locale.system) { app, system ->
            CardLook(ControlCenterCards.lang(app, system), app.cardColour)
        }.distinctUntilChanged()

    /** The cards of [look], in the order they are posted: Fields last, so it shows first. */
    fun cards(look: CardLook): List<DrawerCard> {
        val table = strings(look.lang)
        return ControlCenterCards.NEWEST_FIRST.reversed().map { page ->
            val link = PageLink.of(page)
            val text = ControlCenterCards.text(table, page)
            DrawerCard(
                id = "$packageName.card.${link.name.lowercase()}",
                header = text.header,
                message = text.help,
                action = table[StringIds.OPEN],
                actionIntent = link.action(packageName),
                colour = look.colour,
            )
        }
    }
}

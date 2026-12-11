package com.alex.karoo.doppio.app.ride

import android.os.RemoteException
import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.ControlCenterCards
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.values.RidePhase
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * Doppio's cards in the Karoo's Control Center, its top drawer: Fields and Style, each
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
    private val log: RideLog,
) {
    /**
     * Posts the cards in [scope], again at each change of language or ask, until [scope] ends.
     * Like every job of the service's own, a failure is logged ([uncaught]), never thrown at the
     * process that hosts every field; a post that throws (the Karoo's system process died before
     * the link noticed) counts as one that found no connection, and is tried again.
     */
    fun start(scope: CoroutineScope): Job = scope.launch(uncaught(log)) {
        combine(texts.looks(), again) { look, _ -> look }.collectLatest { look ->
            // Off: no new card, and none posted again. The Karoo keeps a card it shows until it
            // is tapped: the SDK has no way to take one away.
            if (!look.shown) return@collectLatest
            for (card in texts.cards(look)) {
                while (!post(card)) delay(RETRY_MS)
            }
        }
    }

    /** `true` when the Karoo took [card]. */
    private fun post(card: DrawerCard): Boolean = try {
        service.dispatch(card.notification())
    } catch (e: RemoteException) {
        log.w("cards.post ${card.id}: ${e.javaClass.simpleName}")
        false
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

/**
 * What the cards are made from: their language, the rider's card colour, whether a card has
 * opened the app once (as of the service's start or the last new ride), after which the cards
 * drop the line under their header, and whether the rider shows them at all.
 */
data class CardLook(
    val lang: Lang,
    val colour: CardColour,
    val helpSeen: Boolean = false,
    val shown: Boolean = true,
)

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
    private val rides: Flow<RidePhase>,
) {
    /** The cards' language and colour, now and at each change, and their line ([helpSeen]). */
    fun looks(): Flow<CardLook> =
        combine(config.app, locale.system, helpSeen()) { app, system, seen ->
            CardLook(
                ControlCenterCards.lang(app, system, locale.zone().id),
                app.cardColour,
                seen,
                shown = app.controlCenterCards,
            )
        }.distinctUntilChanged()

    /**
     * Whether the cards drop their line: `state.cardHelpSeen` as stored when the service starts,
     * and read again at each new ride (idle to recording). A card used during a ride keeps its
     * line until the next one (owner, 2026-12-10: "it can be empty on next ride").
     */
    private fun helpSeen(): Flow<Boolean> = flow {
        emit(config.state.value.cardHelpSeen)
        var before: RidePhase? = null
        rides.collect { phase ->
            if (before == RidePhase.IDLE && phase == RidePhase.RECORDING) {
                emit(config.state.value.cardHelpSeen)
            }
            before = phase
        }
    }

    /** The cards of [look], in the order they are posted: Fields last, so it shows first. */
    fun cards(look: CardLook): List<DrawerCard> {
        val table = strings(look.lang)
        return ControlCenterCards.NEWEST_FIRST.reversed().map { page ->
            val link = PageLink.of(page)
            val text = ControlCenterCards.text(table, page, look.helpSeen)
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

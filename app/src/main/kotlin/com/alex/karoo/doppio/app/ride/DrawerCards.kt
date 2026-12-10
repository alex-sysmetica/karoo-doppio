package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.store.ConfigStore
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.SystemNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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
 * dismissed comes back at the next start, and posted again in the new language when the app
 * language changes. Each card keeps its id, so posting it again replaces it. Until the Karoo is
 * connected a card waits and tries again. The Karoo orders the cards, not Doppio.
 */
class DrawerCards(
    private val service: KarooSystemService,
    private val texts: DrawerCardTexts,
) {
    /** Posts the cards in [scope], and again at each change of language, until [scope] ends. */
    fun start(scope: CoroutineScope): Job = scope.launch {
        texts.lang().collectLatest { lang ->
            for (card in texts.cards(lang)) {
                while (!service.dispatch(card.notification())) delay(RETRY_MS)
            }
        }
    }

    private companion object {
        /** The wait before a card that found no connection tries again. */
        const val RETRY_MS = 2_000L
    }
}

/** One card: [id] stays the same at every post, [actionIntent] is its page's action. */
data class DrawerCard(
    val id: String,
    val header: String,
    val message: String,
    val action: String,
    val actionIntent: String,
) {
    fun notification(): SystemNotification = SystemNotification(
        id = id,
        message = message,
        header = header,
        style = SystemNotification.Style.EVENT,
        action = action,
        actionIntent = actionIntent,
    )
}

/**
 * The cards' texts and actions, with no Android type. A card is headed by the app's name alone
 * ("just Doppio", the owner), names its page and says Open, in the app language: the picked one,
 * else the Karoo's.
 */
class DrawerCardTexts(
    private val config: ConfigStore,
    private val locale: LocaleSource,
    private val strings: (Lang) -> Strings,
    private val packageName: String,
) {
    /** The app language now and at each change. */
    fun lang(): Flow<Lang> =
        combine(config.app, locale.system) { app, system -> LangRule.app(app, system) }
            .distinctUntilChanged()

    /** The cards in [lang], in the order they are posted ([ORDER]). */
    fun cards(lang: Lang): List<DrawerCard> {
        val table = strings(lang)
        return ORDER.map { link ->
            DrawerCard(
                id = "$packageName.card.${link.name.lowercase()}",
                header = table[StringIds.DOPPIO],
                message = table[link.title],
                action = table[StringIds.OPEN],
                actionIntent = link.action(packageName),
            )
        }
    }

    companion object {
        /** Posted last, Fields stands on top where the Karoo shows the newest first. */
        val ORDER = listOf(PageLink.SETTINGS, PageLink.STYLE, PageLink.FIELDS)
    }
}

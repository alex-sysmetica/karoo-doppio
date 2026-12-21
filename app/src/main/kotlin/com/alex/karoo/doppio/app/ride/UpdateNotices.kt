package com.alex.karoo.doppio.app.ride

import android.content.Context
import com.alex.karoo.doppio.app.AppGraph
import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.kit.UpdateCardText
import com.alex.karoo.doppio.kit.UpdateCheck
import io.hammerhead.karooext.KarooSystemService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Doppio's side of the ride kit's [UpdateCheck]. It tells the check when a ride is on, whether the
 * rider wants the cards (the Settings switch), and what a card says in the app language; when to
 * look and what to make of the answer is the kit's. It runs from the start of the extension
 * service to its stop.
 *
 * [start] and [stop] work in any order. A [start] while a check runs leaves that one running; a
 * [stop] with none running does nothing.
 */
class UpdateNotices(
    private val context: Context,
    private val service: KarooSystemService,
    private val graph: AppGraph,
) {
    private var job: Job? = null

    /** Starts one update check in [scope]. It runs until [stop] or until [scope] ends. */
    @Synchronized
    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        val texts = UpdateNoticeTexts(
            config = graph.config,
            locale = graph.locale,
            strings = graph::strings,
            appName = context.getString(R.string.host_app_name),
        )
        val check = UpdateCheck(
            context,
            service,
            riding = riding(graph.link),
            wanted = texts::enabled,
            text = texts::texts,
        )
        job = scope.launch(uncaught(graph.log)) { check.run() }
    }

    /** Stops the check that runs, if any. */
    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
    }
}

/**
 * Whether a ride is recorded, paused or not. The link says "no ride" until the Karoo has told it
 * more, so before the Karoo has sent anything the answer is yes: a service that starts again in
 * the middle of a ride must not look for updates. The rider's profile tells that it has: the
 * link asks every Karoo for it, right after the ride state.
 */
internal fun riding(link: KarooLink): Flow<Boolean> =
    combine(link.ride, link.profile) { ride, profile -> profile == null || ride != RidePhase.IDLE }

/**
 * The Settings switch and the update card's texts, with no Android type.
 *
 * Both are read at each call: turning the switch off stops the next request, and a card takes
 * the app language of the moment it is made, not of the moment the check started. The header,
 * the detail and the button come from the string tables. The message is [appName], one space
 * and the latest version, the same in every language: it has no string id.
 */
internal class UpdateNoticeTexts(
    private val config: ConfigStore,
    private val locale: LocaleSource,
    private val strings: (Lang) -> Strings,
    private val appName: String,
) {

    /** The switch `app.updateNotices`. */
    fun enabled(): Boolean = config.app.value.updateNotices

    /** The card for the version named [latest], over the [installed] one. */
    fun texts(latest: String, installed: String): UpdateCardText {
        val lang = LangRule.app(config.app.value, locale.system.value, locale.zone().id)
        val table = strings(lang)
        return UpdateCardText(
            header = table[StringIds.UPDATE_HEADER],
            message = "$appName $latest",
            detail = table.format(StringIds.UPDATE_TEXT, installed),
            button = table[StringIds.UPDATE_ACTION],
        )
    }
}

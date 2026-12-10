package com.alex.karoo.doppio.app.ride

import android.content.Context
import com.alex.karoo.doppio.app.AppGraph
import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.kit.SdkUpdatePort
import com.alex.karoo.doppio.kit.UpdateCheck
import com.alex.karoo.doppio.kit.UpdateTexts
import io.hammerhead.karooext.KarooSystemService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/**
 * The update notices on the Karoo, over the ride kit's [UpdateCheck]: a card in the Karoo's
 * notifications when a newer release is out. The schedule, the request and the card are the
 * kit's; this class gives it the Settings switch, the card's texts in the app language and the
 * wall clock. Started when the extension service starts, stopped when it stops.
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
        job = UpdateCheck(
            context,
            SdkUpdatePort(service),
            enabled = texts::enabled,
            texts = texts,
            now = System::currentTimeMillis,
        ).start(scope)
    }

    /** Stops the check that runs, if any. */
    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
    }
}

/**
 * The Settings switch and the update card's texts, with no Android type.
 *
 * Both are read at each call: turning the switch off stops the next request, and a card takes
 * the app language of the moment it is made, not of the moment the check started. The header,
 * the sub-text and the action come from the string tables. The message is [appName], one space
 * and the latest version, the same in every language: it has no string id.
 */
internal class UpdateNoticeTexts(
    private val config: ConfigStore,
    private val locale: LocaleSource,
    private val strings: (Lang) -> Strings,
    private val appName: String,
) : UpdateTexts.Provider {

    /** The switch `app.updateNotices`. */
    fun enabled(): Boolean = config.app.value.updateNotices

    override fun texts(latest: String, installed: String): UpdateTexts {
        val lang = LangRule.app(config.app.value, locale.system.value, locale.zone().id)
        val table = strings(lang)
        return UpdateTexts(
            header = table[StringIds.UPDATE_HEADER],
            message = "$appName $latest",
            subText = table.format(StringIds.UPDATE_TEXT, installed),
            action = table[StringIds.UPDATE_ACTION],
        )
    }
}

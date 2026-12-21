package com.alex.karoo.doppio.kit

import android.content.Context
import io.hammerhead.karooext.KarooSystemService
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import timber.log.Timber

/**
 * Tells the rider about a newer release of the app with a card in the Karoo's notifications, one
 * card per release.
 *
 * It looks at the update manifest whose address the app names in its meta-data, the one the
 * Karoo's own page of the app reads. It looks once after each start and then once a day, or an
 * hour after a look that came to nothing: no way out, no sense in the answer, or a card the Karoo
 * did not take.
 *
 * A ride comes first. It looks only while no ride is recorded and none was for [QUIET_MS], and a
 * ride that starts during a look ends it there: nothing is kept of it, and it is made up for
 * after the ride.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheck internal constructor(
    private val app: InstalledApp,
    private val memory: UpdateMemory,
    private val link: UpdateLink,
    private val riding: Flow<Boolean>,
    private val wanted: () -> Boolean,
    private val text: (latest: String, installed: String) -> UpdateCardText,
    private val clock: () -> Long,
) {
    /**
     * For the app of [context], over the connection of [service].
     *
     * [riding]: whether a ride is recorded, a paused one included. [wanted]: the rider's switch,
     * asked before each look. [text]: the card's words for the name of the latest version and of
     * the installed one, asked for when the card goes up.
     */
    constructor(
        context: Context,
        service: KarooSystemService,
        riding: Flow<Boolean>,
        wanted: () -> Boolean,
        text: (latest: String, installed: String) -> UpdateCardText,
    ) : this(
        InstalledApp.of(context),
        StoredUpdateMemory(context),
        KarooUpdateLink(service, context.packageName),
        riding,
        wanted,
        text,
        System::currentTimeMillis,
    )

    /** Looks for updates until it is cancelled. An app that names no manifest: it returns. */
    suspend fun run() {
        if (app.manifestUrl == null) {
            Timber.i("update: the app names no manifest")
            return
        }
        // Every start owes a look, so the stored time is void. So is a card shown for releases at
        // another address.
        val before = memory.read()
        val shown = if (before.address == app.manifestUrl) before.shownCode else 0
        memory.write(UpdatePast(app.manifestUrl, nextAt = 0, shownCode = shown))
        coroutineScope {
            val quiet = quietIn(this)
            while (true) {
                quiet.first { it }
                val wait = if (wanted()) msToLook(memory.read().nextAt, clock()) else HOUR_MS
                if (wait > 0) {
                    delay(wait)
                } else {
                    unlessRidden(quiet) { memory.write(look(memory.read())) }
                }
            }
        }
    }

    /** Whether no ride is recorded and none was for [QUIET_MS], for as long as [scope] lives. */
    private fun quietIn(scope: CoroutineScope): StateFlow<Boolean> = riding
        .mapLatest { rides ->
            if (!rides) delay(QUIET_MS)
            !rides
        }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Runs [look] to its end, or drops it where it is when [quiet] ends first. */
    private suspend fun unlessRidden(quiet: StateFlow<Boolean>, look: suspend () -> Unit) =
        coroutineScope {
            val looking = launch { look() }
            val guard = launch {
                quiet.first { !it }
                looking.cancel()
            }
            looking.join()
            guard.cancel()
        }

    /** One look, with [past] kept from those before. The result is what to keep now. */
    private suspend fun look(past: UpdatePast): UpdatePast {
        val release = try {
            val answer = withTimeoutOrNull(ANSWER_MS) { link.fetch(past.address) }
                ?: return past.again("no answer in time")
            when (answer.status) {
                in 200..299 -> releaseIn(answer.body)
                NOT_FOUND -> return past.tomorrow("there is no release yet")
                else -> {
                    val told = listOfNotNull(answer.status, answer.trouble).joinToString(", ")
                    return past.again("the answer was $told")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The Karoo's system died, the answer is no manifest: whatever it is, it may pass.
            Timber.w(e, "update: the look failed")
            return past.again("see above")
        }
        if (release.appId != app.id) return past.again("the manifest is for ${release.appId}")
        if (release.versionCode <= app.versionCode) {
            return past.tomorrow("${app.versionCode} is the latest")
        }
        if (release.versionCode == past.shownCode) {
            return past.tomorrow("the card for ${release.versionCode} was shown")
        }
        if (!shows(release)) return past.again("the Karoo did not take the card")
        return past.copy(shownCode = release.versionCode)
            .tomorrow("the card for ${release.versionCode} is up")
    }

    private fun shows(release: Release): Boolean = try {
        link.show(text(release.versionName, app.versionName))
    } catch (e: Exception) {
        Timber.w(e, "update: no card")
        false
    }

    private fun UpdatePast.tomorrow(why: String) = next(DAY_MS, why)

    private fun UpdatePast.again(why: String) = next(HOUR_MS, why)

    private fun UpdatePast.next(inMs: Long, why: String): UpdatePast {
        Timber.i("update: $why; next look in ${inMs / HOUR_MS} h")
        return copy(nextAt = clock() + inMs)
    }

    /** What the check needs of a manifest. */
    private class Release(val appId: String, val versionName: String, val versionCode: Long)

    /** The release in a manifest's [json]. It throws when a part is missing or no such thing. */
    private fun releaseIn(json: String): Release {
        val manifest = Json.parseToJsonElement(json).jsonObject
        fun part(name: String) = manifest[name]?.jsonPrimitive
            ?: throw SerializationException("the manifest has no $name")
        return Release(
            appId = part("packageName").content,
            versionName = part("latestVersion").content,
            versionCode = part("latestVersionCode").long,
        )
    }

    internal companion object {
        /** How long no ride must have been recorded before a look. */
        const val QUIET_MS = 60_000L

        /** How long the Karoo may take to answer. */
        const val ANSWER_MS = 45_000L

        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 24 * HOUR_MS

        private const val NOT_FOUND = 404

        /**
         * How long to wait at [now] before asking again whether it is time for the look kept for
         * [nextAt], both by the wall clock. 0: it is time.
         *
         * Never over an hour: a Karoo that sleeps stops the wait but not the clock. And a time
         * more than a day ahead was kept by a clock that ran ahead: it counts as come.
         */
        fun msToLook(nextAt: Long, now: Long): Long {
            val left = nextAt - now
            return if (left in 1..DAY_MS) minOf(left, HOUR_MS) else 0
        }
    }
}

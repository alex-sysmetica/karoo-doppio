/*
 * Adapted from karoo-common 1.9.1 (UpdateCheck.kt), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import io.hammerhead.karooext.MANIFEST_URL_META
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import timber.log.Timber

/**
 * "Update available" for a side-loaded Karoo app.
 *
 * The app names its release manifest (karoo-ext's `KarooAppManifest`) in its Android manifest,
 * in the meta-data `io.hammerhead.karooext.MANIFEST_URL`. The Karoo reads that manifest itself
 * only when the rider opens the app's page in its settings, where it shows the release notes and
 * an update button. This check tells the rider sooner: at every [start] and then once a day, only
 * while no ride is recording, it fetches the manifest. When it names a newer version of this app,
 * it puts one card per version into the Karoo's notifications. A tap on the card opens
 * [UpdateActivity], which hands over to that page.
 *
 * - [port]: every Karoo call.
 * - [enabled]: the app's switch. Off: no request, and the next check is still a day later.
 * - [texts]: the card's texts, from the app.
 * - [now]: wall-clock milliseconds. The time of the next check is stored across restarts, so this
 *   is not a clock that starts again at boot.
 *
 * It owns the SharedPreferences file `update_check` (`next_check`, `notified_code`,
 * `manifest_url`).
 */
class UpdateCheck internal constructor(
    private val port: UpdatePort,
    private val enabled: () -> Boolean,
    private val texts: UpdateTexts.Provider,
    private val now: () -> Long,
    private val store: Store,
    private val installedCode: Long,
    private val installedName: String,
    private val packageName: String,
    private val manifestUrl: String?,
) {

    constructor(
        context: Context,
        port: UpdatePort,
        enabled: () -> Boolean,
        texts: UpdateTexts.Provider,
        now: () -> Long,
    ) : this(context, installed(context), port, enabled, texts, now)

    private constructor(
        context: Context,
        installed: PackageInfo,
        port: UpdatePort,
        enabled: () -> Boolean,
        texts: UpdateTexts.Provider,
        now: () -> Long,
    ) : this(
        port = port,
        enabled = enabled,
        texts = texts,
        now = now,
        store = PrefsStore(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)),
        installedCode = PackageInfoCompat.getLongVersionCode(installed),
        installedName = installed.versionName.orEmpty(),
        packageName = context.packageName,
        manifestUrl = manifestUrl(context),
    )

    /** Runs until [scope] is cancelled, and returns its job. */
    fun start(scope: CoroutineScope): Job = scope.launch {
        val url = manifestUrl
        if (url == null) {
            Timber.i("Update check: no manifest URL")
            return@launch
        }
        // A build with another manifest URL (a test build, say) starts afresh.
        if (store.manifestUrl != url) store.forget(url)
        // Each start checks once, whenever the last check was; after that once a day.
        var checkNow = true
        port.idle.distinctUntilChanged().collectLatest { idle ->
            // A ride that starts cancels whatever waits or runs here.
            if (!idle) return@collectLatest
            delay(SETTLE_MS) // after a start or a ride, the Karoo gets its connection first
            while (true) {
                val wait = if (checkNow) 0 else store.nextCheck - now()
                if (wait > 0) delay(wait)
                checkNow = false
                val ok = !enabled() || attempt(url)
                store.nextCheck = now() + if (ok) DAY_MS else RETRY_MS
            }
        }
    }

    /** One check: `true` when it ran to the end, `false` when it failed or timed out. */
    private suspend fun attempt(url: String): Boolean = try {
        checkOnce(url)
        true
    } catch (e: CancellationException) {
        // A ride start or the end of the scope stops here, with nothing stored. What is left is
        // the request's own time limit, which counts as a failure.
        currentCoroutineContext().ensureActive()
        Timber.w(e, "Update check timed out")
        false
    } catch (e: Exception) {
        Timber.w(e, "Update check failed")
        false
    }

    private suspend fun checkOnce(url: String) {
        // No manifest (no release yet): nothing to say, try again tomorrow.
        val body = port.get(url)
        if (body == null) {
            Timber.i("Update check: no manifest at %s", url)
            return
        }
        val manifest = Json.parseToJsonElement(body).jsonObject
        val latestCode = manifest.field("latestVersionCode").long
        val latestName = manifest.field("latestVersion").content
        require(manifest.field("packageName").content == packageName) {
            "manifest is for another app"
        }
        Timber.i("Update check: installed %d, latest %d", installedCode, latestCode)
        if (latestCode <= installedCode) return
        if (store.notifiedCode == latestCode) return // one card per version
        port.notify(
            id = "$packageName$NOTIFICATION_SUFFIX",
            texts = texts.texts(latest = latestName, installed = installedName),
            actionIntent = "$packageName$ACTION_SUFFIX",
        )
        store.notifiedCode = latestCode
    }

    private fun JsonObject.field(name: String) =
        (get(name) ?: throw IllegalArgumentException("manifest has no $name")).jsonPrimitive

    /** The three values of the file `update_check`. */
    internal interface Store {
        /** When the next check is due, in [now]'s milliseconds. `0` when none is stored. */
        var nextCheck: Long

        /** The version code the rider already got a card for. `0` when none. */
        var notifiedCode: Long

        /** The manifest URL the two values above belong to. */
        val manifestUrl: String?

        /** Starts afresh for [manifestUrl]: forgets the next check and the card already shown. */
        fun forget(manifestUrl: String)
    }

    private class PrefsStore(private val prefs: SharedPreferences) : Store {
        override var nextCheck: Long
            get() = prefs.getLong(KEY_NEXT_CHECK, 0)
            set(value) = prefs.edit { putLong(KEY_NEXT_CHECK, value) }

        override var notifiedCode: Long
            get() = prefs.getLong(KEY_NOTIFIED_CODE, 0)
            set(value) = prefs.edit { putLong(KEY_NOTIFIED_CODE, value) }

        override val manifestUrl: String?
            get() = prefs.getString(KEY_URL, null)

        override fun forget(manifestUrl: String) = prefs.edit {
            putString(KEY_URL, manifestUrl)
            remove(KEY_NEXT_CHECK)
            remove(KEY_NOTIFIED_CODE)
        }
    }

    private companion object {
        const val PREFS = "update_check"
        const val KEY_NEXT_CHECK = "next_check"
        const val KEY_NOTIFIED_CODE = "notified_code"
        const val KEY_URL = "manifest_url"
        const val NOTIFICATION_SUFFIX = ".update"
        const val ACTION_SUFFIX = ".UPDATE"
        const val SETTLE_MS = 60_000L
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val RETRY_MS = 60 * 60 * 1000L

        fun installed(context: Context): PackageInfo {
            val pm = context.packageManager
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
        }

        /** The manifest URL from the app's meta-data, or `null` when it has none. */
        fun manifestUrl(context: Context): String? = runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    context.packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            }
            info.metaData?.getString(MANIFEST_URL_META)
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}

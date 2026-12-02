/*
 * Adapted from karoo-common 1.9.1 (UpdateCheck.kt), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.HttpResponseState
import io.hammerhead.karooext.models.OnHttpResponse
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.SystemNotification
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import timber.log.Timber

/**
 * [UpdatePort] over the Karoo's [KarooSystemService]. The request goes through the Karoo (its
 * Wi-Fi, or the phone over Bluetooth), so the app needs no permission.
 */
class SdkUpdatePort(private val karoo: KarooSystemService) : UpdatePort {

    /**
     * `true` while the ride is idle. When the Karoo ends the ride state's consumer, the last
     * answer is "not idle": a ride that starts later would go unseen, so no check runs after it.
     */
    override val idle: Flow<Boolean> = callbackFlow {
        val id = karoo.addConsumer<RideState>(
            onError = { msg ->
                Timber.w("Update check: ride state ended with an error: %s", msg)
                trySend(false)
                close()
            },
            onComplete = {
                trySend(false)
                close()
            },
        ) { state -> trySend(state is RideState.Idle) }
        awaitClose { karoo.removeConsumer(id) }
    }

    /** One GET, sent at once (not queued until a connection comes), at most 45 s. */
    override suspend fun get(url: String): String? {
        val done = withTimeout(HTTP_TIMEOUT_MS) {
            callbackFlow {
                val request = OnHttpResponse.MakeHttpRequest(
                    method = "GET",
                    url = url,
                    headers = mapOf("User-Agent" to karoo.packageName),
                    waitForConnection = false,
                )
                // An end without a Complete state makes first() throw: a failed check.
                val id = karoo.addConsumer<OnHttpResponse>(
                    request,
                    onError = { msg -> close(IllegalStateException(msg)) },
                    onComplete = { close() },
                ) { event -> trySend(event.state) }
                awaitClose { karoo.removeConsumer(id) }
            }.filterIsInstance<HttpResponseState.Complete>().first()
        }
        if (done.statusCode == 404) return null
        check(done.statusCode in 200..299) { "HTTP ${done.statusCode} ${done.error.orEmpty()}" }
        return done.body?.decodeToString().orEmpty()
    }

    /** Throws when the Karoo is not connected, so the check fails and the card is not lost. */
    override fun notify(id: String, texts: UpdateTexts, actionIntent: String) {
        val sent = karoo.dispatch(
            SystemNotification(
                id = id,
                header = texts.header,
                message = texts.message,
                subText = texts.subText,
                style = SystemNotification.Style.UPDATE,
                action = texts.action,
                actionIntent = actionIntent,
            ),
        )
        check(sent) { "Karoo not connected: no update card" }
    }

    private companion object {
        const val HTTP_TIMEOUT_MS = 45_000L
    }
}

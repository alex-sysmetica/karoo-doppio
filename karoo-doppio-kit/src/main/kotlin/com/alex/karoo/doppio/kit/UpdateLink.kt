package com.alex.karoo.doppio.kit

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.HttpResponseState
import io.hammerhead.karooext.models.OnHttpResponse
import io.hammerhead.karooext.models.SystemNotification
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** The words on the update card. */
data class UpdateCardText(
    /** Small, at the top. */
    val header: String,
    /** The line the rider reads first. */
    val message: String,
    /** The line under it. */
    val detail: String,
    /** On the button. */
    val button: String,
)

/** What came back for a request: the HTTP [status], the [body] as text, the Karoo's [trouble]. */
internal class UpdateAnswer(val status: Int, val body: String, val trouble: String? = null)

/** The two things the update check asks of the Karoo. Both may throw. */
internal interface UpdateLink {
    /** What is at [address]. It waits for as long as it takes: the caller sets the limit. */
    suspend fun fetch(address: String): UpdateAnswer

    /** Puts up the card. `false`: the Karoo is not there to take it. */
    fun show(card: UpdateCardText): Boolean
}

/**
 * [UpdateLink] over [service], in the name of the app with the id [appId]. The Karoo does the
 * networking; the app's manifest asks for none.
 */
internal class KarooUpdateLink(
    private val service: KarooSystemService,
    private val appId: String,
) : UpdateLink {
    override suspend fun fetch(address: String): UpdateAnswer {
        val answer = CompletableDeferred<UpdateAnswer>()
        val request = OnHttpResponse.MakeHttpRequest(
            method = "GET",
            url = address,
            headers = mapOf("User-Agent" to appId),
            // No way out now: hear so at once and look again later.
            waitForConnection = false,
        )
        val listener = service.addConsumer<OnHttpResponse>(
            request,
            onError = { answer.completeExceptionally(IOException(it)) },
            onComplete = { answer.completeExceptionally(IOException("ended with no answer")) },
        ) { event ->
            val state = event.state
            if (state is HttpResponseState.Complete) {
                val body = state.body?.decodeToString().orEmpty()
                answer.complete(UpdateAnswer(state.statusCode, body, state.error))
            }
        }
        return try {
            answer.await()
        } finally {
            service.removeConsumer(listener)
        }
    }

    override fun show(card: UpdateCardText): Boolean = service.dispatch(
        SystemNotification(
            id = appId + UpdateNames.CARD_ID,
            style = SystemNotification.Style.UPDATE,
            header = card.header,
            message = card.message,
            subText = card.detail,
            action = card.button,
            actionIntent = appId + UpdateNames.TAP_ACTION,
        ),
    )
}

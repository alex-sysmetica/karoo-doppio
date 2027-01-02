package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.AppGraph
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.DevMark
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.karoo.SdkKarooPort
import io.hammerhead.karooext.extension.KarooExtension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The extension service the Karoo binds: the Blends and the specialty fields with frozen ids. It is
 * thin: the stores, the link, the readings and the engines belong to the process's graph. It holds
 * its data types, the running sessions, the update notices and the Control Center cards.
 *
 * The SDK cleans nothing up when the service stops, so [onDestroy] closes every session.
 */
class DoppioExtension : KarooExtension(BuildConfig.EXTENSION_ID, BuildConfig.VERSION_NAME) {
    private val graph: AppGraph get() = (application as DoppioApp).graph

    /** A property initializer: it exists before [types] is first read. */
    private val registry = SessionRegistry()

    /** Read again by the SDK on every start call: built once. */
    override val types by lazy {
        val places = (1..BuildConfig.FIELD_COUNT).map(::Slot) +
            (1..BuildConfig.SPECIAL_COUNT).map(::SpecialSlot)
        places.map { DoppioDataType(extension, it, graph, registry) }
    }

    private var notices: UpdateNotices? = null
    private var cards: Job? = null

    /** Warms nothing: a cell arrives with its view, and its first plan fills the caches. */
    override fun onCreate() {
        super.onCreate()
        val graph = graph
        graph.log.i("build stamp=${BuildConfig.BUILD_STAMP}")
        graph.link.acquire()
        // Not with this service: the Karoo keeps it for long after a ride (KE-232).
        registry.scope.launch(Dispatchers.Main + uncaught(graph.log)) {
            graph.link.ride.map { it != RidePhase.IDLE }.distinctUntilChanged()
                .collect(graph.grabber::ride)
        }
        (graph.port as? SdkKarooPort)?.let { port ->
            notices = UpdateNotices(this, port.service, graph).apply { start(registry.scope) }
            val texts = DrawerCardTexts(
                graph.config, graph.locale, graph::strings, packageName,
                mark = if (BuildConfig.DEV) " ${DevMark.DEV}" else "",
            )
            cards = DrawerCards(port.service, texts, graph.cardsAgain.asks, graph.log)
                .start(registry.scope)
        }
        registry.scope.launch(uncaught(graph.log)) {
            combine(graph.config.fields, graph.config.specials) { fields, specials ->
                fields + specials.flatMap { it.shown }
            }.collect { fields ->
                graph.values.pin(fields.flatMap { listOfNotNull(it.main, it.second) }.toSet())
            }
        }
    }

    override fun onDestroy() {
        val graph = graph
        graph.log.d { "service.stop" }
        registry.closeAll()
        notices?.stop()
        notices = null
        cards?.cancel()
        cards = null
        graph.values.pin(emptySet())
        graph.grabber.ride(on = false)
        graph.link.release()
        super.onDestroy()
    }
}

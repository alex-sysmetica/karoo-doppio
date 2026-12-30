package com.alex.karoo.doppio.app.ride

import android.content.Context
import android.os.SystemClock
import com.alex.karoo.doppio.app.AppGraph
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.Emitter
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.DataPoint
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.ViewConfig
import kotlinx.coroutines.launch

/**
 * One field of the app, a Blend or a specialty field: the data type of [slot]. One object serves
 * every placed copy of its field, so the state of a copy lives in its [FieldSession], never here.
 * The only code that reads the SDK's [ViewConfig].
 *
 * Its calls come on a binder thread and return at once: the work starts in [registry]'s scope.
 */
class DoppioDataType(
    extension: String,
    val slot: FieldPlace,
    private val graph: AppGraph,
    private val registry: SessionRegistry,
) : DataTypeImpl(extension, typeIdOf(slot)) {

    /** The field's values never travel here: the view draws them. What it emits is a policy. */
    override fun startStream(emitter: Emitter<StreamState>) {
        val state = when (graph.policies.ownStream) {
            OwnStream.STREAMING_EMPTY -> StreamState.Streaming(DataPoint(dataTypeId, emptyMap()))
            OwnStream.NOT_AVAILABLE -> StreamState.NotAvailable
            OwnStream.NONE -> return
        }
        // A synchronous binder call that can throw: the Karoo's handler may be gone.
        try {
            emitter.onNext(state)
        } catch (e: Exception) {
            graph.log.w("stream.state ${slot.logged} ${e.message}")
        }
    }

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        val view = viewInfo(config)
        val host = RideFieldHost(context, emitter, graph.fonts, graph.icons, graph.log, slot)
        val session = FieldSession(
            slot = slot,
            view = view,
            sink = host,
            deps = deps(),
            now = SystemClock::elapsedRealtime,
            onClose = registry::remove,
        )
        registry.add(session, preview = view.preview)
        session.start(registry.scope)
        emitter.setCancellable { session.close() }
        if (!view.preview) {
            registry.scope.launch(uncaught(graph.log)) {
                if (!graph.config.state.value.seenOnRide) {
                    graph.config.edit { state { it.copy(seenOnRide = true) } }
                }
            }
        }
    }

    /** The graph's members for one session, its page source bound to this data type's id. */
    private fun deps() = SessionDeps(
        config = graph.config,
        values = graph.values,
        link = graph.link,
        engine = graph.engine,
        catalogue = graph.catalogue,
        theme = graph.theme,
        page = BoundPage(graph.page, dataTypeId),
        locale = graph.locale,
        policies = graph.policies,
        log = graph.log,
        lane = graph.fieldLane,
        strings = graph::strings,
        fieldNames = graph::fieldNames,
        standInMetrics = { AndroidFieldMetrics(graph.fonts, graph.icons) },
        capture = graph.capture.state,
    )

    /** [source]'s answer for [dataTypeId], whatever id the session passes. */
    private class BoundPage(private val source: PageSource, private val dataTypeId: String) :
        PageSource {
        override fun visible(typeId: String, view: ViewInfo) = source.visible(dataTypeId, view)
    }
}

/** The permanent type id of a field, as `extension_info.template.xml` names it. */
internal fun typeIdOf(slot: FieldPlace): String = BuildConfig.TYPE_PREFIX + when (slot) {
    is Slot -> "${slot.n}"
    is SpecialSlot -> "special-${slot.n}"
}

/** What the Karoo says about one view, without an SDK type. */
internal fun viewInfo(config: ViewConfig): ViewInfo = ViewInfo(
    w = config.viewSize.first,
    h = config.viewSize.second,
    textSizeSp = config.textSize,
    gridW = config.gridSize.first,
    gridH = config.gridSize.second,
    boundaries = config.boundariesEnabled,
    align = when (config.alignment) {
        ViewConfig.Alignment.LEFT -> Align.LEFT
        ViewConfig.Alignment.CENTER -> Align.CENTER
        ViewConfig.Alignment.RIGHT -> Align.RIGHT
    },
    preview = config.preview,
)

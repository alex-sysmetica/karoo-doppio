package com.alex.karoo.doppio.app.probe

import android.content.Context
import com.alex.karoo.doppio.app.BuildConfig
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.Emitter
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.DataPoint
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * One probe type. The three types differ only in their own stream ([Kind], S3); each logs every
 * `startView` with the six `ViewConfig` fields, `uiMode`, locale and clock (S2, S4, S6, S10,
 * S15), and every cancel with its time (S6). Its views draw [ProbeFrames] (S5, S7).
 */
class ProbeTile(
    extension: String,
    private val slot: Int,
    private val scope: CoroutineScope,
) : DataTypeImpl(extension, "${BuildConfig.TYPE_PREFIX}$slot") {

    /** What the tile's own stream sends. */
    enum class Kind {
        /** Nothing at all. */
        NONE,

        /** One `Streaming` state with an empty data point. */
        STREAMING_EMPTY,

        /** One `NotAvailable` state. */
        NOT_AVAILABLE,
    }

    private val kind = Kind.entries[(slot - 1) % Kind.entries.size]
    private val streams = AtomicInteger()
    private val views = AtomicInteger()

    override fun startStream(emitter: Emitter<StreamState>) {
        val n = streams.incrementAndGet()
        ProbeLog.i("tile", "stream.start type=$typeId n=$n kind=$kind")
        try {
            when (kind) {
                Kind.NONE -> Unit
                Kind.STREAMING_EMPTY -> emitter.onNext(StreamState.Streaming(DataPoint(dataTypeId)))
                Kind.NOT_AVAILABLE -> emitter.onNext(StreamState.NotAvailable)
            }
        } catch (e: Exception) {
            ProbeLog.e(
                "tile",
                "stream.send type=$typeId n=$n ${e.javaClass.simpleName}: ${e.message}",
            )
        }
        emitter.setCancellable { ProbeLog.i("tile", "stream.cancel type=$typeId n=$n") }
    }

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        val session = views.incrementAndGet()
        val (gw, gh) = config.gridSize
        val (w, h) = config.viewSize
        ProbeLog.i(
            "view",
            "start type=$typeId s=$session kind=$kind grid=${gw}x$gh size=${w}x$h " +
                "textSize=${config.textSize} align=${config.alignment} " +
                "bounds=${config.boundariesEnabled} preview=${config.preview} " +
                DeviceFacts.all(context),
        )
        try {
            emitter.onNext(UpdateGraphicConfig(showHeader = false))
        } catch (e: Exception) {
            ProbeLog.w(
                "view",
                "config type=$typeId s=$session ${e.javaClass.simpleName}: ${e.message}",
            )
        }
        val frames = ProbeFrames(context, typeId, slot, kind, session, config, emitter)
        val job = scope.launch { frames.run() }
        emitter.setCancellable {
            ProbeLog.i(
                "view",
                "cancel type=$typeId s=$session preview=${config.preview} " +
                    "sent=${frames.sent} failed=${frames.failed}",
            )
            job.cancel()
        }
    }
}

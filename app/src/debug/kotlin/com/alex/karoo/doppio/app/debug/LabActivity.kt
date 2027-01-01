package com.alex.karoo.doppio.app.debug

import android.os.Looper
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.debug.lab.LabEnv
import com.alex.karoo.doppio.app.debug.lab.U3Frames
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.ui.AndroidFieldProbe
import com.alex.karoo.doppio.app.ui.AppFonts
import com.alex.karoo.doppio.app.ui.AppPalette
import com.alex.karoo.doppio.app.ui.CaptureThumbs
import com.alex.karoo.doppio.app.ui.FieldPreviews
import com.alex.karoo.doppio.app.ui.elements.FieldDeps
import com.alex.karoo.doppio.app.ui.elements.FieldViews
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.android.IconSlots
import com.alex.karoo.doppio.ui.android.PictureSlots
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.lab.HostFrames
import com.alex.karoo.doppio.ui.android.lab.LabScaffold
import com.alex.karoo.doppio.ui.android.lab.U2Frames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * The lab with the app's look and field views: the host's, the kit views' and the field views'
 * frames. It has a field stack of its own and never the app's graph, so it opens no store and no
 * link to the Karoo.
 */
class LabActivity : LabScaffold() {
    private val book by lazy { FontBook(this) }

    // Once: the lab asks for the frames at each start and each dump, and the probe's engine keeps
    // its caches. A probe answers on the main thread only, the previews' engine never there.
    private val env by lazy { LabEnv(this, AndroidFieldProbe(engine { check(onMainThread()) })) }

    override fun frames(): Map<String, () -> ShellFrame<*>> = HostFrames.all +
        U2Frames.all.mapValues { (_, make) -> { make(this) } } +
        U3Frames.all.mapValues { (_, make) -> { make(env) } }

    override fun factory(): ElementViewFactory {
        val lane = Dispatchers.Default.limitedParallelism(1)
        val previews = FieldPreviews(engine { check(!onMainThread()) }, lane)
        return ElementViewFactory.withKitViews().also {
            val shelf = (application as DoppioApp).graph.shelf
            val thumbs = CaptureThumbs(shelf, CoroutineScope(Dispatchers.Main))
            FieldViews.register(it, FieldDeps(previews, book, FieldIconPaths, thumbs))
        }
    }

    override fun deps() = UiDeps(
        palette = AppPalette.of(ColourIds.KAROO),
        fonts = AppFonts(book),
        icons = IconSlots(this),
        pictures = PictureSlots(this),
    )

    private fun engine(callCheck: () -> Unit) = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        headerIcons = HeaderIconsGen,
        baselineIcons = BaselineIconsGen,
        metrics = AndroidFieldMetrics(book, FieldIconPaths),
        callCheck = callCheck,
    )

    private fun onMainThread() = Looper.myLooper() == Looper.getMainLooper()
}

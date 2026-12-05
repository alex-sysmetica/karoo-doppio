package com.alex.karoo.doppio.app.debug

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import com.alex.karoo.doppio.app.AppGraph
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.RealAppGraph

/**
 * Swaps the graph's port in a debug build: on the emulator, where the Karoo's app store is not
 * installed, the graph runs on [DemoFeed]; on a Karoo it keeps the real port.
 *
 * A provider, so its [onCreate] runs before the application's and sets the factory before the
 * graph is first read. It writes nothing: no log tree is planted yet. The factory writes the one
 * line `graph port=…` once the graph is built. It answers no query.
 */
class DebugGraph : ContentProvider() {
    override fun onCreate(): Boolean {
        DoppioApp.graphFactory = ::debugGraph
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = unsupported()

    override fun getType(uri: Uri): String? = unsupported()

    override fun insert(uri: Uri, values: ContentValues?): Uri? = unsupported()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        unsupported()

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = unsupported()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("DebugGraph only sets the graph factory")
}

/** The Karoo's app store: installed on a Karoo, absent on the emulator. */
private const val APP_STORE = "io.hammerhead.appstore"

/** The real graph on a Karoo, the demo feed's elsewhere. One `graph port=` line. */
private fun debugGraph(app: Application): AppGraph {
    val onKaroo = try {
        app.packageManager.getPackageInfo(APP_STORE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
    val graph = if (onKaroo) RealAppGraph(app, null) else RealAppGraph(app, DemoFeed(app))
    graph.log.i("graph port=${if (onKaroo) "SdkKarooPort" else "DemoFeed"}")
    return graph
}

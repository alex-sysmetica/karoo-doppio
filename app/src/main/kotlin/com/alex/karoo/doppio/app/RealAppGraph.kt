// STUB: owned by R1
package com.alex.karoo.doppio.app

import android.app.Application
import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.KarooPort
import com.alex.karoo.doppio.app.ride.LocaleSource
import com.alex.karoo.doppio.app.ride.PageSource
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.ride.RidePolicies
import com.alex.karoo.doppio.app.ride.ThemeSource
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.RuntimeStore
import com.alex.karoo.doppio.app.values.ValueHub
import com.alex.karoo.doppio.ui.ScreenRegistry
import kotlinx.coroutines.CoroutineDispatcher

/**
 * The process's graph. [port] `null` means the port over the Karoo's system service of [app];
 * the debug tools pass another one. `::RealAppGraph` resolves to the one-argument constructor.
 *
 * The stub wires nothing: every member throws until the graph is built.
 */
@Suppress("UNUSED_PARAMETER")
class RealAppGraph(app: Application, port: KarooPort?) : AppGraph {
    constructor(app: Application) : this(app, null)

    override val config: ConfigStore get() = TODO()
    override val runtime: RuntimeStore get() = TODO()
    override val port: KarooPort get() = TODO()
    override val link: KarooLink get() = TODO()
    override val values: ValueHub get() = TODO()
    override val catalogue: Catalogue get() = TODO()
    override val engine: FieldEngine get() = TODO()
    override val uiEngine: FieldEngine get() = TODO()
    override val fonts: FontBook get() = TODO()
    override val icons: IconPaths get() = TODO()
    override val theme: ThemeSource get() = TODO()
    override val page: PageSource get() = TODO()
    override val locale: LocaleSource get() = TODO()
    override val policies: RidePolicies get() = TODO()
    override val log: RideLog get() = TODO()
    override val screens: ScreenRegistry<BuildCtx> get() = TODO()
    override val fieldLane: CoroutineDispatcher get() = TODO()

    override fun strings(lang: Lang): Strings = TODO()

    override fun fieldNames(lang: Lang): FieldNames = TODO()
}

package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.capture.CaptureState
import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.values.ValueHub
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything a ride session needs, member for member from the graph. No Android type and no
 * SDK type, so a test builds it from fakes.
 *
 * [engine] is the graph's ride engine, never the main thread's, and [lane] the lane its plans
 * run on. [place] is the session's own view, entered already. [strings] and [fieldNames]
 * are the graph's two lookups. [capture]: what the captures of the screen show on the fields and
 * whether a tap may start one at once (KE-216). [standInMetrics] makes the measurements of one
 * stand-in, on the thread that asks: those of [engine] belong to [lane], which is busy when a field
 * is late.
 */
class SessionDeps(
    val config: ConfigStore,
    val values: ValueHub,
    val link: KarooLink,
    val engine: FieldEngine,
    val catalogue: Catalogue,
    val theme: ThemeSource,
    val place: PlacedView,
    val locale: LocaleSource,
    val policies: RidePolicies,
    val log: RideLog,
    val lane: CoroutineDispatcher,
    val strings: (Lang) -> Strings,
    val fieldNames: (Lang) -> FieldNames,
    val standInMetrics: () -> FieldMetrics,
    val capture: StateFlow<CaptureState>,
)

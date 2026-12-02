package com.alex.karoo.doppio.app.core.values

// The Karoo's state as plain types, so `:app-core` never sees an SDK class.

/** A stream's state. [Streaming.values] is the data point's map, keyed by field id string. */
sealed interface StreamSample {
    data class Streaming(val values: Map<String, Double>) : StreamSample

    data object Searching : StreamSample

    data object Idle : StreamSample

    data object NotAvailable : StreamSample
}

/** The rider's units. Speed follows [distance]. */
data class UnitPrefs(val distance: UnitSystem, val elevation: UnitSystem)

enum class UnitSystem { METRIC, IMPERIAL }

/** How many heart-rate and power zones the profile has. 0 = no zones in the profile. */
data class ZoneCounts(val hr: Int, val power: Int)

/** What Doppio keeps of the Karoo's user profile. */
data class ProfileSnapshot(val units: UnitPrefs, val zones: ZoneCounts)

/** The ride state. */
enum class RidePhase { IDLE, RECORDING, PAUSED }

/**
 * What Doppio keeps of the navigation state. [poiDistancesM] holds the distances of the points
 * of interest along the route, sorted. [routeElevation] is the route's profile: pairs of the
 * distance along the route and the elevation there, both in m, sorted by distance. It is empty
 * without a route profile.
 */
data class NavSnapshot(
    val kind: NavKind,
    val routeDistanceM: Double?,
    val reversed: Boolean,
    val poiDistancesM: List<Double>,
    val routeElevation: List<Pair<Double, Double>> = emptyList(),
)

/** Only [ROUTE] has points of interest. */
enum class NavKind { IDLE, ROUTE, DESTINATION }

/** The grid sizes on the visible ride page. [fieldGrids] is keyed by data type id. */
data class PageSnapshot(
    val pageGrids: List<Pair<Int, Int>>,
    val fieldGrids: Map<String, List<Pair<Int, Int>>>,
)

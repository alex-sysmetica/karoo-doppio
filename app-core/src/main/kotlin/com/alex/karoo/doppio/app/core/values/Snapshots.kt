package com.alex.karoo.doppio.app.core.values

// The Karoo's state as plain types, so `:app-core` never sees an SDK class.

/**
 * A stream's state. [Streaming.values] is the data point's map, keyed by field id string.
 *
 * [Idle] is the Karoo's own word: the stream is there and has no point to give. [Lost] is the
 * link's: the stream ended, or the Karoo's service went away, so nobody knows what the value is.
 */
sealed interface StreamSample {
    data class Streaming(val values: Map<String, Double>) : StreamSample

    data object Searching : StreamSample

    data object Idle : StreamSample

    data object NotAvailable : StreamSample

    data object Lost : StreamSample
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
 * without a route profile. [rejoinM] is where the way back meets the route, in m along it, while
 * the Karoo leads the rider back; `null` on the route, and when nobody knows the place.
 *
 * On the way to a destination [routeElevation] is the profile of that way, and [onTheWay] says that
 * the rider chose the destination while a route was loaded ([after]).
 */
data class NavSnapshot(
    val kind: NavKind,
    val routeDistanceM: Double?,
    val reversed: Boolean,
    val poiDistancesM: List<Double>,
    val routeElevation: List<Pair<Double, Double>> = emptyList(),
    val rejoinM: Double? = null,
    val onTheWay: Boolean = false,
) {
    /**
     * This state, coming after [before]. A place that is chosen, or shared from the phone, while a
     * route is loaded takes the route's place without a pause, and the Karoo does not say that
     * there was one. It is a point on the way, and so is the next one after it.
     */
    fun after(before: NavSnapshot): NavSnapshot = copy(
        onTheWay = kind == NavKind.DESTINATION && (before.kind == NavKind.ROUTE || before.onTheWay),
    )
}

/** Only [ROUTE] has points of interest. */
enum class NavKind { IDLE, ROUTE, DESTINATION }

/**
 * The ride page on screen, as the sizes of its elements in columns and rows of the page's grid:
 * of [all], and of those of each data type id ([ofType]). [map]: the page has a map, which is one
 * of its elements.
 */
data class PageSnapshot(
    val all: List<Pair<Int, Int>>,
    val ofType: Map<String, List<Pair<Int, Int>>>,
    val map: Boolean = false,
)

package com.alex.karoo.doppio.buildlogic

/**
 * The apps `:app` builds. Each has an application id and an extension of its own, so all three can
 * be on one Karoo.
 *
 * - [RIDER]: Doppio as riders have it, the build type `release` and no other. Its ids are frozen
 *   (`ids.lock`), and it alone is signed with the release key.
 * - [DEV]: Doppio DEV, the build type `debug`. The same app with other ids and the debug tools, for
 *   work on Doppio: the Doppio beside it keeps its fields and its settings.
 * - [PROBE]: Doppio Probe, the build type `probe`: it measures the Karoo.
 */
enum class AppKind(
    /** What its ids start with in `gradle.properties`. */
    val properties: String,
    /** What follows the application id of [RIDER]. */
    val idSuffix: String,
) {
    RIDER("doppio.", ""),
    DEV("doppio.dev.", ".dev"),
    PROBE("doppio.probe.", ".probe"),
    ;

    companion object {
        /**
         * The app of [buildType]. A build type nobody listed here is refused: it would register the
         * frozen ids a second time.
         */
        fun of(buildType: String?): AppKind = when (buildType) {
            "release" -> RIDER
            "debug" -> DEV
            "probe" -> PROBE
            else -> throw IllegalArgumentException(
                "the build type $buildType is in no AppKind: say there which app it is",
            )
        }
    }
}

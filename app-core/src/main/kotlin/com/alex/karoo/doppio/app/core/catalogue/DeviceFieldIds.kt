package com.alex.karoo.doppio.app.core.catalogue

/**
 * Field keys that a Karoo sends but that karoo-ext's `DataType.Field` does not name, as measured
 * on a Karoo 3.
 *
 * The SDK's KDoc says that the sunrise stream sends `FIELD_SUNRISE_ID`, the sunset stream
 * `FIELD_SUNSET_ID`, and the two time-to streams `FIELD_TIME_TO_SUNRISE_ID` and
 * `FIELD_TIME_TO_SUNSET_ID`. A Karoo sends none of these: its points carry the keys below. A row
 * that read the SDK's key would never show a number.
 *
 * A value of `ValueTable` whose key `DataType.Field` lacks reads one of these, and
 * `CatalogueSdkTest` checks every key the catalogue reads against the SDK and this file. The
 * `Types:` line of each constant lists the `DataType.Type` constants whose points carry the key.
 * For a type listed here, these keys replace the ones the SDK's KDoc gives. Once the SDK names a
 * key, the catalogue reads the SDK's constant and this one goes: `CatalogueSdkTest` fails while
 * both are there.
 */
object DeviceFieldIds {
    /**
     * When the sun next rises or sets, as epoch ms: once the sun has set, the sunset stream
     * gives the next day's sunset.
     * Types: SUNRISE, SUNSET
     */
    const val SUN_TIME = "FIELD_SUN_TIME_ID"

    /**
     * Which event the point is about: 0 for the sunrise, 1 for the sunset.
     * Types: SUNRISE, SUNSET, TIME_TO_SUNRISE, TIME_TO_SUNSET
     */
    const val SUN_TYPE = "FIELD_SUN_TYPE_ID"

    /**
     * How long until the sun next rises or sets, in ms: once the sun has set, the time to the
     * next day's sunset, close to 24 h.
     * Types: TIME_TO_SUNRISE, TIME_TO_SUNSET
     */
    const val TIME_TO_SUN_TIME = "FIELD_TIME_TO_SUN_TIME_ID"
}

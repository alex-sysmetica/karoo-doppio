package com.alex.karoo.doppio.app.probe

import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import java.text.DateFormatSymbols
import java.util.Locale

/** The device facts the probe writes beside its events: theme, locale and clock (S4, S10, S15). */
object DeviceFacts {

    /** `uiMode` and its night bits (S4). */
    fun uiMode(config: Configuration): String {
        val night = when (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) {
            Configuration.UI_MODE_NIGHT_YES -> "yes"
            Configuration.UI_MODE_NIGHT_NO -> "no"
            else -> "undefined"
        }
        return "uiMode=0x${Integer.toHexString(config.uiMode)} night=$night"
    }

    /** The configuration's locales and the process's default locale (S10). */
    fun locale(config: Configuration): String =
        "locales=${config.locales.toLanguageTags()} default=${Locale.getDefault().toLanguageTag()}"

    /** The 12 or 24 hour setting as this process sees it (S15). */
    fun clock(context: Context): String = "clock24h=${DateFormat.is24HourFormat(context)}"

    /** All three for [context]'s current configuration. */
    fun all(context: Context): String {
        val config = context.resources.configuration
        return "${uiMode(config)} ${locale(config)} ${clock(context)}"
    }

    /**
     * Android's own AM and PM texts and its 12-hour pattern for each of the app's languages
     * (S15): `DateFormatSymbols.amPmStrings` and `getBestDateTimePattern(locale, "hmm")`.
     */
    fun logClockForms(where: String) {
        for (language in LanguageTableGen.rows) {
            val locale = Locale.forLanguageTag(language.id.value)
            val marks = DateFormatSymbols.getInstance(locale).amPmStrings.joinToString("|")
            val pattern = DateFormat.getBestDateTimePattern(locale, "hmm")
            ProbeLog.i(
                "clock",
                "forms where=$where lang=${language.id.value} amPm=$marks hmm=$pattern",
            )
        }
    }
}

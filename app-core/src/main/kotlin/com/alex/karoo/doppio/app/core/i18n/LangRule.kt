package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Lang

/**
 * The one rule for the two languages that are live at once: the app language and the
 * field-names language. `system` is the Karoo's language tag as the process sees it, `zone` the
 * id of the Karoo's time zone. No other class compares language tags or reads a zone for a
 * language, and no answer is a [Lang] outside the five of [StringTables].
 */
object LangRule {
    /** The picked language, else the Karoo's ([karoo]), else English. */
    fun app(app: AppSettings, system: String, zone: String): Lang =
        app.language?.takeIf { it in StringTables.langs }
            ?: karoo(system, zone)
            ?: StringTables.english

    /** English while Field names in English is on ([fieldNamesEnglish]), else [app]. */
    fun field(app: AppSettings, system: String, zone: String): Lang = when {
        fieldNamesEnglish(app, karooEnglish(system)) -> StringTables.english
        else -> app(app, system, zone)
    }

    /**
     * Whether Field names in English is on: the rider's switch, else on while the Karoo is in
     * English ([karooEnglish]), so a Polish or Ukrainian app on a Karoo in English keeps the
     * Karoo's own English names on the ride (owner, 2026-12-10, KE-112).
     */
    fun fieldNamesEnglish(app: AppSettings, karooEnglish: Boolean): Boolean =
        app.fieldNamesEnglish ?: karooEnglish

    /** Whether the Karoo's language, [system], is English. */
    fun karooEnglish(system: String): Boolean = of(system) == StringTables.english

    /**
     * The Karoo's language as one of the five, else `null`. The Karoo offers no Polish and no
     * Ukrainian, so a rider of either runs it in English: while it is in English, a time zone of
     * Poland or Ukraine gives that country's language (owner, 2026-12-10, KE-112). The zone is
     * the Karoo's own, set automatically: no permission and no network. A Karoo in German or
     * Japanese keeps its language, wherever it is.
     */
    fun karoo(system: String, zone: String): Lang? {
        val lang = of(system)
        if (!karooEnglish(system)) return lang
        return ofZone(zone) ?: lang
    }

    /**
     * The tag as one of the five languages, else `null`: the text before the first `-` or `_`,
     * lower-cased. `uk-UA` gives `uk`, `en-US` gives `en`.
     */
    fun of(tag: String): Lang? {
        val part = tag.substringBefore('-').substringBefore('_').lowercase()
        return StringTables.langs.firstOrNull { it.value == part }
    }

    /** The language of the country of time zone [zone], for Poland and Ukraine, else `null`. */
    fun ofZone(zone: String): Lang? =
        ZONE_LANGS[zone]?.let { tag -> StringTables.langs.firstOrNull { it.value == tag } }

    /**
     * The zones of Poland and Ukraine, with the older names an Android of the Karoo's age may
     * still report: `Europe/Kiev` became `Europe/Kyiv` in 2022, and `Europe/Uzhgorod` and
     * `Europe/Zaporozhye` were folded into it in 2023.
     */
    private val ZONE_LANGS = mapOf(
        "Europe/Warsaw" to "pl",
        "Poland" to "pl",
        "Europe/Kyiv" to "uk",
        "Europe/Kiev" to "uk",
        "Europe/Uzhgorod" to "uk",
        "Europe/Zaporozhye" to "uk",
    )
}

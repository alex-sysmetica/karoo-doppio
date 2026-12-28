package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesDe
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesJa
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesPl
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesUk
import com.alex.karoo.doppio.app.core.i18n.gen.StringsDe
import com.alex.karoo.doppio.app.core.i18n.gen.StringsDeMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEnMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJa
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJaMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPl
import com.alex.karoo.doppio.app.core.i18n.gen.StringsPlMechanic
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUk
import com.alex.karoo.doppio.app.core.i18n.gen.StringsUkMechanic
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LangIds

/**
 * The two voices of one language: the barista's in [cafe], Doppio's own, and the
 * [mechanic]'s, the same ids in plain words (KE-189).
 */
data class Voices(val cafe: Strings, val mechanic: Strings)

/**
 * The one way to the string tables. A [Lang] that is none of [langs] gets English;
 * [LangRule] never returns one.
 */
object StringTables {
    /**
     * The languages the app offers and has no texts for yet (KE-205): each answers with the
     * English ones under its own name. A release is refused while one is left here
     * (`StringTablesTest` with `doppio.strictStrings`).
     */
    internal val standIns: List<Lang> = listOf(LangIds.FR, LangIds.IT)

    private val stringsByLang: Map<Lang, Strings> = (
        listOf(StringsEn, StringsDe, StringsPl, StringsUk, StringsJa) +
            standIns.map { EnglishStrings(it, StringsEn) }
        ).associateBy { it.lang }

    /**
     * The mechanic's texts, by language: all have them (KE-193). A language without them here
     * has one voice, the café: the app then neither asks for a voice nor shows its row.
     */
    private val mechanicByLang: Map<Lang, Strings> = (
        listOf(
            StringsEnMechanic, StringsDeMechanic, StringsPlMechanic, StringsUkMechanic,
            StringsJaMechanic,
        ) + standIns.map { EnglishStrings(it, StringsEnMechanic) }
        ).associateBy { it.lang }

    private val fieldNamesByLang: Map<Lang, FieldNames> = (
        listOf(FieldNamesEn, FieldNamesDe, FieldNamesPl, FieldNamesUk, FieldNamesJa) +
            standIns.map(::EnglishFieldNames)
        ).associateBy { it.lang }

    /** The languages of the tables, English first: the languages [LangRule] knows. */
    internal val langs: List<Lang> = stringsByLang.keys.toList()

    /** English, the table a [Lang] outside [langs] gets. */
    internal val english: Lang = StringsEn.lang

    /** The texts of [lang], the café's; with [mechanic] the mechanic's, where it has them. */
    fun strings(lang: Lang, mechanic: Boolean = false): Strings {
        val cafe = stringsByLang[lang] ?: StringsEn
        return if (mechanic) mechanicByLang[cafe.lang] ?: cafe else cafe
    }

    /** Both voices of [lang]; `null` for a language that has the café's texts alone. */
    fun voices(lang: Lang): Voices? {
        val cafe = strings(lang)
        return mechanicByLang[cafe.lang]?.let { Voices(cafe, it) }
    }

    fun fieldNames(lang: Lang): FieldNames = fieldNamesByLang[lang] ?: FieldNamesEn
}

/** The English texts of [from] under the name of [lang]: a stand-in ([StringTables.standIns]). */
private class EnglishStrings(override val lang: Lang, from: Strings) : Strings by from

/** The English field names under the name of [lang]: a stand-in ([StringTables.standIns]). */
private class EnglishFieldNames(override val lang: Lang) : FieldNames by FieldNamesEn

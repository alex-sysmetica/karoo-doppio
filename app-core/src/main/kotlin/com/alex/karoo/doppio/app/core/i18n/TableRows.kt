package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.StringId

/**
 * The rows of one `Strings` table, by id, and the logic the five tables share: the
 * text of an id, the placeholder fill and the plural choice.
 *
 * Every table holds a row for each shipped, spoken and English-only id; an English-only id holds
 * the English text in every language. An id with no row throws: the build has no fallback to
 * English, and `StringTablesTest` proves that every id of `StringIds` has a row in every table.
 */
internal class StringRows(
    val lang: Lang,
    val texts: Map<String, String>,
    val plurals: Map<String, Map<String, String>>,
) {
    operator fun get(id: StringId): String =
        texts[id.value] ?: throw NoSuchElementException("No text ${id.value} in ${lang.value}")

    /** Fills `{0}` … `{9}` with the arguments' text, wherever the template has them. */
    fun format(id: StringId, vararg args: Any): String =
        PLACEHOLDER.replace(get(id)) { m ->
            val i = m.groupValues[1].toInt()
            require(i < args.size) { "${id.value} needs an argument {$i}; ${args.size} given" }
            args[i].toString()
        }

    /**
     * The form of [n]'s category in this language, else the form `other`; `{n}` becomes [n].
     */
    fun plural(id: PluralId, n: Int): String {
        val forms = plurals[id.value]
            ?: throw NoSuchElementException("No plural ${id.value} in ${lang.value}")
        val form = forms[Plural.category(lang, n)] ?: forms.getValue(Plural.OTHER)
        return form.replaceFirst(COUNT, n.toString())
    }

    private companion object {
        val PLACEHOLDER = Regex("""\{(\d)\}""")
        const val COUNT = "{n}"
    }
}

/**
 * The rows of one `FieldNames` table: the names by id, as the table holds them, the short names
 * of the [cards] of a specialty field, for the names that need one, and the templates of a
 * Blend's and a specialty field's own name. A name with no row throws, as in [StringRows].
 */
internal class FieldNameRows(
    val lang: Lang,
    val names: Map<String, FieldName>,
    val blendTemplate: String,
    val specialTemplate: String,
    val cards: Map<String, String>,
) {
    fun name(id: FieldNameId): FieldName =
        names[id.value]
            ?: throw NoSuchElementException("No field name ${id.value} in ${lang.value}")

    /** [name] with the card's short name as its last step, after the ones longer than it. */
    fun card(id: FieldNameId): FieldName {
        val name = name(id)
        val card = cards[id.value] ?: return name
        return FieldName(name.full, name.shorts.takeWhile { it.length > card.length } + card)
    }

    fun special(n: Int): String = specialTemplate.replace(SLOT, n.toString())

    fun blend(n: Int): String = blendTemplate.replace(SLOT, n.toString())

    private companion object {
        const val SLOT = "{0}"
    }
}

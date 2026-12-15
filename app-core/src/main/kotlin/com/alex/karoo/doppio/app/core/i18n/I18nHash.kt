package com.alex.karoo.doppio.app.core.i18n

import java.security.MessageDigest

/**
 * The hash of one string table's copy: `StringsEn.I18N_HASH` is this over the English table. A
 * recording of the screens carries the hash of the copy it was made from, so a changed text
 * shows which recordings to make again.
 *
 * The hash is the lowercase hexadecimal SHA-256 of the UTF-8 bytes of one string, written in a
 * fixed order whatever the order of the table's rows:
 * - every text, by id: `t`, then the id and the text;
 * - then every plural, by id: `p` and the id, then each of its forms, by category: `f`, the
 *   category and the form.
 *
 * Each id, category and text is written as its length in UTF-16 units, `:`, and the text
 * itself, so no text can pass for two.
 */
internal object I18nHash {
    fun of(rows: StringRows): String {
        val out = StringBuilder()
        fun put(text: String) {
            out.append(text.length).append(':').append(text)
        }
        rows.texts.toSortedMap().forEach { (id, text) ->
            out.append('t')
            put(id)
            put(text)
        }
        rows.plurals.toSortedMap().forEach { (id, forms) ->
            out.append('p')
            put(id)
            forms.toSortedMap().forEach { (category, form) ->
                out.append('f')
                put(category)
                put(form)
            }
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(out.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.Lang
import org.junit.Assert.assertEquals
import org.junit.Test

/** [Plural.category] gives what `Intl.PluralRules` gives for n = 0, 1, 2, 5, 11, 21, 22, 25. */
class PluralTest {
    private val n = listOf(0, 1, 2, 5, 11, 21, 22, 25)

    private fun check(lang: String, want: String) =
        assertEquals(lang, want.split(' '), n.map { Plural.category(Lang(lang), it) })

    @Test
    fun englishAndGerman() {
        check("en", "other one other other other other other other")
        check("de", "other one other other other other other other")
    }

    /** Zero is one of them in French. */
    @Test
    fun french() = check("fr", "one one other other other other other other")

    @Test
    fun italian() = check("it", "other one other other other other other other")

    @Test
    fun polish() = check("pl", "many one few many many many few many")

    @Test
    fun ukrainian() = check("uk", "many one few many many one few many")

    @Test
    fun japanese() = check("ja", "other other other other other other other other")
}

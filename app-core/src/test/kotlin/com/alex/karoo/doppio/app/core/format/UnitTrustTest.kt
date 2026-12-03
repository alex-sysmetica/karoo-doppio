package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.Trust
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import org.junit.Assert.fail
import org.junit.Test

/**
 * A release cannot ship a value whose raw unit nobody measured on a Karoo. The values whose unit
 * is only reported are listed on every run and fail with `doppio.strictTrust=true`.
 */
class UnitTrustTest {
    @Test
    fun reportedRawUnitsAreListedAndFailWhenStrict() {
        val rows = ValueTableGen.rows.filter { it.trust == Trust.REPORTED }
        val list = rows.joinToString("\n") { "  ${it.id.value}: ${RawUnits.of(it).name}" }
        println("UnitTrustTest: ${rows.size} value(s) whose raw unit is only reported:\n$list")
        if (System.getProperty("doppio.strictTrust") == "true" && rows.isNotEmpty()) {
            fail("doppio.strictTrust=true: no Karoo has confirmed the raw unit of\n$list")
        }
    }
}

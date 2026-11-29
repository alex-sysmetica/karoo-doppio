// STUB: owned by C4
package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.Why

/** The battery calculations. Each stub answers `NoData(NOT_YET)`. */
object BatteryCalcs {
    val DRAIN: DerivedCalc = notYet()
    val BATTERY_LEFT: DerivedCalc = notYet()
}

private fun notYet(): DerivedCalc = object : DerivedCalc {
    override val inputs: List<SourceDef.Stream> = emptyList()
    override fun compute(i: DerivedInputs): Reading = Reading.NoData(Why.NOT_YET)
}

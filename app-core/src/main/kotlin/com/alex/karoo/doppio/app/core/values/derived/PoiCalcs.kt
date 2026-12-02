// STUB: owned by C5
package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.Why

/** The point-of-interest calculations. Each stub answers `NoData(NOT_YET)`. */
object PoiCalcs {
    val TO_POI: DerivedCalc = notYet()
    val TIME_TO_POI: DerivedCalc = notYet()
    val ETA_AT_POI: DerivedCalc = notYet()
    val ASCENT_TO_POI: DerivedCalc = notYet()
    val DESCENT_TO_POI: DerivedCalc = notYet()
}

private fun notYet(): DerivedCalc = object : DerivedCalc {
    override val inputs: List<SourceDef.Stream> = emptyList()
    override fun compute(i: DerivedInputs): Reading = Reading.NoData(Why.NOT_YET)
}

// STUB: owned by C6
package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.Why

/** The climb calculations. Each stub answers `NoData(NOT_YET)`. */
object ClimbCalcs {
    val GRADE_TO_TOP: DerivedCalc = notYet()
    val CLIMB_HEIGHT: DerivedCalc = notYet()
    val TIME_TO_TOP: DerivedCalc = notYet()
    val ETA_AT_TOP: DerivedCalc = notYet()
}

private fun notYet(): DerivedCalc = object : DerivedCalc {
    override val inputs: List<SourceDef.Stream> = emptyList()
    override fun compute(i: DerivedInputs): Reading = Reading.NoData(Why.NOT_YET)
}

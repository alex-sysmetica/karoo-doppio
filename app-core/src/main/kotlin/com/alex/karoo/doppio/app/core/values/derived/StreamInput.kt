package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.format.RawUnit
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.StreamSample

/** One number of one stream, and what it means: the one way a calculation reads an input. */
internal class StreamInput(val stream: SourceDef.Stream, private val unit: RawUnit) {
    /**
     * The number now, in its base unit. `null` when the stream's sample is not a point, the point
     * is without the key, or the number is not finite. An earlier number does not count.
     */
    fun read(i: DerivedInputs): Double? =
        raw(i, stream.fieldId)?.let(unit::toBase)?.takeIf { it.isFinite() }

    /** The raw number of any key in the stream's data point, by the same rules. */
    fun raw(i: DerivedInputs, fieldId: String): Double? =
        (i.samples[stream.typeId] as? StreamSample.Streaming)
            ?.values?.get(fieldId)?.takeIf { it.isFinite() }

    companion object {
        /** The stream of the catalogue value [id]. */
        fun of(id: ValueId): StreamInput = rowOf(id).let { row ->
            StreamInput(row.source as SourceDef.Stream, RawUnits.of(row))
        }
    }
}

/** The catalogue's row of [id]: it says the unit a calculation must answer in, too. */
internal fun rowOf(id: ValueId): ValueDef = ValueTableGen.rows.first { it.id == id }

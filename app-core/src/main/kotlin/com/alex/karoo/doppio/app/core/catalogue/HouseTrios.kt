package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * A ready Trio (KE-221): its [name] and the pair of each card, the left one first. Most pairs are
 * house blends, whose samples they then have.
 */
class HouseTrio(val name: StringId, val cards: List<Pair<ValueId, ValueId>>) {
    /** [field] with these pairs in its cards. What a tap does and its style stay as they are. */
    fun pouredInto(field: SpecialConfig): SpecialConfig = field.copy(
        cards = field.cards.zip(cards) { card, (main, second) ->
            card.copy(main = main, second = second)
        },
    )
}

/** The house Trios, in the order of their page. */
object HouseTrios {
    val all: List<HouseTrio> = listOf(
        trio(
            StringIds.TRIO_EVERYDAY,
            ValueIds.SMOOTHED_3S_AVERAGE_POWER to ValueIds.AVERAGE_POWER,
            ValueIds.SPEED to ValueIds.AVERAGE_SPEED,
            ValueIds.HEART_RATE to ValueIds.AVERAGE_HR,
        ),
        trio(
            StringIds.TRIO_NO_POWER,
            ValueIds.HEART_RATE to ValueIds.AVERAGE_HR,
            ValueIds.SPEED to ValueIds.AVERAGE_SPEED,
            ValueIds.CADENCE to ValueIds.AVERAGE_CADENCE,
        ),
        trio(
            StringIds.TRIO_ZONES,
            ValueIds.HEART_RATE to ValueIds.HR_ZONE,
            ValueIds.SPEED to ValueIds.AVERAGE_SPEED,
            ValueIds.SMOOTHED_3S_AVERAGE_POWER to ValueIds.POWER_ZONE,
        ),
        trio(
            StringIds.TRIO_WORKOUT,
            ValueIds.SMOOTHED_3S_AVERAGE_POWER to ValueIds.WORKOUT_POWER_TARGET,
            ValueIds.WORKOUT_REMAINING_INTERVAL_DURATION to ValueIds.WORKOUT_INTERVAL_COUNT,
            ValueIds.HEART_RATE to ValueIds.AVERAGE_HR,
        ),
        trio(
            StringIds.TRIO_LAPS,
            ValueIds.POWER_LAP to ValueIds.AVERAGE_POWER_LAST_LAP,
            ValueIds.ELAPSED_TIME_LAP to ValueIds.ELAPSED_TIME_LAST_LAP,
            ValueIds.AVERAGE_LAP_HR to ValueIds.AVERAGE_HR_LAST_LAP,
        ),
        trio(
            StringIds.TRIO_CLIMB,
            ValueIds.ELEVATION_GRADE to ValueIds.DOPPIO_GRADE_TO_TOP,
            ValueIds.DISTANCE_TO_TOP to ValueIds.ELEVATION_TO_TOP,
            ValueIds.SMOOTHED_3S_AVERAGE_POWER to ValueIds.POWER_TO_WEIGHT,
        ),
        trio(
            StringIds.TRIO_CLIMBING_DAY,
            ValueIds.DOPPIO_AUTO_CLIMB_LEFT to ValueIds.ELEVATION_GAIN,
            ValueIds.ELEVATION_GRADE to ValueIds.DISTANCE_TO_TOP,
            ValueIds.HEART_RATE to ValueIds.HR_ZONE,
        ),
        trio(
            StringIds.TRIO_ROUTE,
            ValueIds.DISTANCE to ValueIds.DISTANCE_TO_DESTINATION,
            ValueIds.SPEED to ValueIds.AVERAGE_SPEED,
            ValueIds.RIDE_TIME to ValueIds.TIME_TO_DESTINATION,
        ),
        trio(
            StringIds.TRIO_NEXT_STOP,
            ValueIds.DOPPIO_TO_POI to ValueIds.DISTANCE_TO_DESTINATION,
            ValueIds.DOPPIO_TIME_TO_POI to ValueIds.TIME_TO_DESTINATION,
            ValueIds.DOPPIO_AUTO_CLIMB_TO_POI to ValueIds.DOPPIO_AUTO_CLIMB_LEFT,
        ),
        trio(
            StringIds.TRIO_BEFORE_DARK,
            ValueIds.TIME_OF_ARRIVAL to ValueIds.DOPPIO_AUTO_SUN,
            ValueIds.DISTANCE_TO_DESTINATION to ValueIds.DISTANCE,
            ValueIds.BATTERY_PERCENT to ValueIds.DOPPIO_BATTERY_LEFT,
        ),
    )

    /** The house Trio of exactly these pairs in this order; `null`: the rider's own. */
    fun of(cards: List<FieldConfig>): HouseTrio? {
        val pairs = cards.map { it.main to it.second }
        return all.firstOrNull { it.cards == pairs }
    }

    private fun trio(name: StringId, vararg cards: Pair<ValueId, ValueId>) =
        HouseTrio(name, cards.toList())
}

package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId
import org.junit.Assert.assertEquals
import org.junit.Test

/** How a choice id stands for one drawing under the two settings of Style › Icons. */
class IconChoicesTest {
    private val maxSpeed = IconId("max_speed")
    private val lapAvgPower = IconId("lap_avg_power")
    private val marks = IconChoice.Marks(
        perCategory = IconId("per_category"),
        top = IconId("top"),
        bottom = IconId("bottom"),
    )
    private val bar = IconChoice.Bar(off = IconId("off"), on = IconId("on"))

    /** Two choice ids, as the generated table holds them. */
    private val choices = object : IconChoices {
        override fun of(id: IconId): IconChoice? = when (id) {
            maxSpeed -> marks
            lapAvgPower -> bar
            else -> null
        }
    }

    @Test
    fun anIdWithoutAChoiceIsItselfUnderEverySetting() {
        val speed = IconId("speed")
        for (place in MarkPlace.entries) for (on in listOf(false, true)) {
            assertEquals(speed, choices.place(speed, place, on))
        }
    }

    @Test
    fun marksPickTheDrawingOfTheMarkPlace() {
        for (on in listOf(false, true)) {
            assertEquals(marks.perCategory, choices.place(maxSpeed, MarkPlace.PER_CATEGORY, on))
            assertEquals(marks.top, choices.place(maxSpeed, MarkPlace.TOP, on))
            assertEquals(marks.bottom, choices.place(maxSpeed, MarkPlace.BOTTOM, on))
        }
    }

    @Test
    fun aBarPicksItsDrawingByTheFlagWhateverTheMarkPlace() {
        for (place in MarkPlace.entries) {
            assertEquals(bar.off, choices.place(lapAvgPower, place, lapAvgBar = false))
            assertEquals(bar.on, choices.place(lapAvgPower, place, lapAvgBar = true))
        }
    }
}

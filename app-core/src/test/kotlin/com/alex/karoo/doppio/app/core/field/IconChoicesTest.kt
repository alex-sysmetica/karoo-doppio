package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId
import org.junit.Assert.assertEquals
import org.junit.Test

/** How a choice id stands for one drawing of today's set. */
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
    fun anIdWithoutAChoiceIsItselfWithAndWithoutTheBar() {
        val speed = IconId("speed")
        for (on in listOf(false, true)) assertEquals(speed, choices.place(speed, on))
    }

    /** Every mark has one place (KE-145). */
    @Test
    fun aMarkIsItsTopDrawing() {
        for (on in listOf(false, true)) assertEquals(marks.top, choices.place(maxSpeed, on))
    }

    @Test
    fun aBarPicksItsDrawingByTheFlag() {
        assertEquals(bar.off, choices.place(lapAvgPower, lapAvgBar = false))
        assertEquals(bar.on, choices.place(lapAvgPower, lapAvgBar = true))
    }
}

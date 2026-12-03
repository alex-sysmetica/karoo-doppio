package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.ElementId

/**
 * What is not compared on the emulator. There the build shows the notices file where the design
 * draws a few lines of its own, so the text and the height of `licences` have no counterpart.
 *
 * On the JVM the page gets the design's lines as its notices, and [ScreenParity] compares all of
 * it. There is no second entry: a screen that cannot match is a finding, not an exemption.
 */
object ParityExempt {
    enum class Part { TEXT, HEIGHT }

    class Entry(val screen: ScreenId, val element: ElementId, val parts: Set<Part>)

    val entries: List<Entry> = listOf(
        Entry(ScreenId.LICENCES, ScreenFixtures.NOTICES, setOf(Part.TEXT, Part.HEIGHT)),
    )

    fun covers(screen: ScreenId, element: ElementId, part: Part): Boolean =
        entries.any { it.screen == screen && it.element == element && part in it.parts }
}

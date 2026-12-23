package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.model.IconId

/**
 * The drawing of a field's tap icon ([TapMark], KE-167): the bell of the On tap page
 * (`ic_tap_ring_bell`) on the value icons' 38-unit box, its lines 3 units as theirs are.
 */
object TapIconPaths : IconPaths {
    private val BELL = IconPath(
        d = "M10.4,25.39V16.87A8.6,8.6,0,0,1,27.6,16.87V25.39H24.6V16.87A5.6,5.6,0,0,0,13.4,16.87" +
            "V25.39ZM8.35,23.89H29.65V26.89H8.35ZM17.5,5.51H20.5V9.77H17.5ZM15.31,28.8H22.69" +
            "A3.69,3.69,0,0,1,15.31,28.8ZM3.58,17.58A15.7,15.7,0,0,1,8.61,6.11L10.65,8.31" +
            "A12.7,12.7,0,0,0,6.58,17.58ZM29.39,6.11A15.7,15.7,0,0,1,34.42,17.58L31.42,17.58" +
            "A12.7,12.7,0,0,0,27.35,8.31Z",
        paint = IconPaint.Fill(evenOdd = false),
        origin = IconOrigin.OWN,
    )

    override fun of(id: IconId): IconPath? = BELL.takeIf { id == TapMark.BELL }
}

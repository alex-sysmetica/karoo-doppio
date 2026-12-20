package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.model.IconId

/**
 * The drawings of a field's tap icon ([TapMark]): the bell (KE-167), the camera and the camcorder
 * (KE-216) of the On tap page (`ic_tap_*`) on the value icons' 38-unit box, their lines 3 units as
 * theirs are, with the camcorder's dot, the tick of a capture that is saved and the triangle of one
 * that was not allowed.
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

    private val CAMERA = own(
        "M6.58,13.54L12.843,13.54L15.627,9.364L22.373,9.364L25.157,13.54L31.42,13.54" +
            "L31.42,28.636L6.58,28.636ZM3.58,10.54L11.237,10.54L14.021,6.364L23.979,6.364" +
            "L26.763,10.54L34.42,10.54L34.42,31.636L3.58,31.636Z" +
            "M12.489,20.67A6.511,6.511,0,1,1,25.511,20.67A6.511,6.511,0,1,1,12.489,20.67Z" +
            "M15.489,20.67A3.511,3.511,0,1,1,22.511,20.67A3.511,3.511,0,1,1,15.489,20.67Z",
    )

    private val VIDEO = own(
        "M7.33,16.83L22.664,16.83L22.664,29.448L7.33,29.448ZM4.33,13.83L25.664,13.83" +
            "L25.664,32.448L4.33,32.448ZM26.201,21.441L33.534,16.824L33.534,29.454" +
            "L26.201,24.837Z",
    )

    private val DOT = own(
        "M25.793,9.491A3.938,3.938,0,1,1,33.67,9.491A3.938,3.938,0,1,1,25.793,9.491Z",
    )

    private val DONE = own(
        "M5.939,20.385L15.497,29.942L32.121,11.24L29.879,9.247L15.368,25.571L8.061,18.264Z",
    )

    private val WARNING = own("M19,5.51L34.42,32.45L3.58,32.45Z")

    private val WARNING_INK = own(
        "M19,5.51L34.42,32.45L3.58,32.45ZM19,10.744L29.936,29.85L8.064,29.85Z" +
            "M17.6,15.6L20.4,15.6L20.4,23.2L17.6,23.2ZM17.6,24.9L20.4,24.9L20.4,27.7L17.6,27.7Z",
    )

    private val PATHS = mapOf(
        TapMark.BELL to BELL,
        TapMark.CAMERA to CAMERA,
        TapMark.VIDEO to VIDEO,
        TapMark.DOT to DOT,
        TapMark.DONE to DONE,
        TapMark.WARNING to WARNING,
        TapMark.WARNING_INK to WARNING_INK,
    )

    override fun of(id: IconId): IconPath? = PATHS[id]

    /** An outline whose inner shapes are holes. */
    private fun own(d: String) =
        IconPath(d, paint = IconPaint.Fill(evenOdd = true), origin = IconOrigin.OWN)
}

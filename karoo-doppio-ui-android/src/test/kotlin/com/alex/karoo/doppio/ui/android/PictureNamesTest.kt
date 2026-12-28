package com.alex.karoo.doppio.ui.android

import org.junit.Assert.assertEquals
import org.junit.Test

/** The order in which a picture's files are looked for. */
class PictureNamesTest {
    private val names = listOf("home_karoo", "home")

    @Test
    fun withoutALookTheNamesAreAsTheyAre() =
        assertEquals(listOf("pic_home_karoo", "pic_home"), PictureNames.of(names, null))

    /** The look goes first, the most special name before the rest. */
    @Test
    fun aLooksOwnFilesGoBeforeThePlainOnes() = assertEquals(
        listOf(
            "pic_home_karoo_night",
            "pic_home_night",
            "pic_home_karoo",
            "pic_home",
        ),
        PictureNames.of(names, "night"),
    )
}

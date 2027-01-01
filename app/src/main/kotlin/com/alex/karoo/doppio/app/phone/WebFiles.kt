package com.alex.karoo.doppio.app.phone

import android.content.Context
import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.shell.web.WebPage
import com.alex.karoo.doppio.kit.phone.PhoneAnswer
import java.io.InputStream
import com.alex.karoo.doppio.app.field.R as FieldR

/**
 * The files that every page of Doppio's on a phone needs (KE-238): its icon and its fonts, which
 * the app has anyway, and those of the folder `assets/web`.
 */
class WebFiles(context: Context) {
    private val resources = context.resources

    /** `null`: [name] is none of them. */
    fun answer(name: String): PhoneAnswer? = when (name) {
        WebPage.ICON -> raw("image/png", R.drawable.ic_doppio)
        SANS -> raw("font/ttf", FieldR.font.plex_sans_variable)
        BOLD -> raw("font/ttf", FieldR.font.plex_sans_condensed_bold)
        WebPage.STYLE -> asset("text/css; charset=utf-8", "page.css")
        WebPage.SCRIPT -> asset("text/javascript; charset=utf-8", "page.js")
        in GALLERY -> asset("image/webp", "gallery/$name.webp")
        else -> null
    }

    private fun raw(type: String, id: Int): PhoneAnswer =
        read(type, resources.openRawResource(id))

    private fun asset(type: String, file: String): PhoneAnswer =
        read(type, resources.assets.open("web/$file"))

    private fun read(type: String, from: InputStream): PhoneAnswer =
        PhoneAnswer.bytes(type, from.use { it.readBytes() }, keeps = true)

    private companion object {
        /** The fonts, by their names in page.css. */
        const val SANS = "sans"
        const val BOLD = "bold"

        /** The gallery's pictures by their names in page.css: with the photographers, and after. */
        val GALLERY = setOf("phone", "desktop", "phone-done", "desktop-done").flatMap { crop ->
            listOf("day", "night").flatMap { listOf("$crop-$it-base", "$crop-$it-shade") } +
                "$crop-tint"
        }.toSet()
    }
}

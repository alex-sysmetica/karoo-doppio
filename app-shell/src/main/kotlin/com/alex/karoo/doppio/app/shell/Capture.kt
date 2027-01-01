package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A screenshot or a [video] that a tap on a field made (KE-216), as the pages about them need it
 * (KE-238). [id]: its name in a link and on a page, such as `s12`. [at]: when it was made.
 * [seconds]: how long a video is. [bytes]: what its file takes of the storage.
 */
data class CaptureItem(
    val id: String,
    val video: Boolean,
    val at: LocalDateTime,
    val seconds: Int = 0,
    val bytes: Long = 0,
) {
    /** `31 Dec, 14:05`. */
    fun label(lang: Lang, clock24h: Boolean): String {
        val day = if (lang.value == "ja") "M月d日" else "d MMM"
        val time = if (clock24h) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern("$day, $time", Locale(lang.value)).format(at)
    }

    /** `0:15`. */
    val length: String get() = "${seconds / 60}:${"%02d".format(Locale.ROOT, seconds % 60)}"
}

/**
 * One screenshot or video on the page Screenshots, as a card that is one stop: its picture and
 * [label] under it, `null` for none. [picked]: while several are being marked, whether this one is;
 * else `null`. [capture]: the [CaptureItem.id] whose picture the view loads. [length]: a video's,
 * on its picture. Its sizes are [CaptureCardGeometry]'s.
 */
data class CaptureCard(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val capture: String,
    val length: String?,
    val label: String?,
    val picked: Boolean? = null,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** Where a [CaptureCard] has its parts, in px from its edges. */
object CaptureCardGeometry {
    /** The room round the picture. */
    const val IN = 8.0

    /** The Karoo's screen, 480 × 800. */
    const val SHAPE = 800.0 / 480.0

    const val LABEL_H = 42.0

    /** The height of the picture in a card [w] wide. */
    fun pictureHeight(w: Double): Double = (w - 2 * IN) * SHAPE

    /** The height of a card [w] wide, with its [label] or without. */
    fun height(w: Double, label: Boolean = true): Double =
        IN + pictureHeight(w) + if (label) LABEL_H else IN
}

/**
 * One screenshot or video, large, with the one [before] it and the one [after] it at its sides, out
 * of sight until a finger brings them. A sign at each side says that there is one. Its stops are
 * its parts, in this order, each where there is one: the sign before, the picture of a video, which
 * plays while [playing], and the sign after. The view brings a new one in from its side, unless
 * [animated] is `false`.
 */
data class CaptureStage(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val capture: String,
    val length: String?,
    val before: String?,
    val after: String?,
    val playing: Boolean,
    val animated: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    /** Whether the stop of a part sits before, on, or after the picture: -1, 0 or 1. */
    val parts: List<Int>
        get() = listOfNotNull(
            (-1).takeIf { before != null },
            0.takeIf { length != null },
            1.takeIf { after != null },
        )

    /** How wide the picture is: as high as the stage, less the room for its shadow line. */
    val pictureW: Double get() = rect.h / CaptureCardGeometry.SHAPE
}

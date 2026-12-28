package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.android.PictureMaker
import com.alex.karoo.doppio.ui.android.PictureParts
import java.lang.ref.WeakReference
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Who can ride on Home (KE-204): the raw resource `pic_home_riders`, written by their exporter
 * with the pictures. A colour has no pictures of its own. Each rider is drawn in a black jersey,
 * and beside that lies how much of the jersey's tones every pixel takes ([RiderPen]):
 *
 * - `pic_home_rider_<id>`, the frames of the crank turn in the cells of [HomeArt.Rider], and
 *   `pic_home_jersey_<id>`, the jersey's box alone of the same frames;
 * - `pic_home_riders` and `pic_home_jerseys`, a row of the same for riders who stand still.
 *
 * The night has them all again, with `_night` at the end. By day a jersey has one tone, the
 * colour itself. At night the cloth, the cloth in the shade and its grain have each their own: in
 * the dark a colour's shades do not grow darker by one share. The riders who stand still have the
 * bike's red light on them there; over the ones who ride [HomeRide] lays it.
 *
 * [cell]: a cell's place in Home's still, as [HomeArt.Rider] has it. [jersey]: the jersey's box in
 * every cell. [cardX] and [cardY]: a cell's place on the ground of a card, `pic_home_card`.
 */
internal class HomeRiders(
    val riders: List<Rider>,
    private val tones: Map<String, IntArray>,
    val cell: Box,
    val jersey: Box,
    val cardX: Int,
    val cardY: Int,
) {
    /**
     * One rider on one bike. [still] and [card]: their columns in `pic_home_riders`, for Home's
     * still, the first frame, and for their card.
     */
    class Rider(val id: String, val still: Int, val card: Int) {
        /** The names of the frames of the crank turn, and of their jerseys. */
        val bodies = "${PictureIds.HOME.value}_rider_$id"
        val jerseys = "${PictureIds.HOME.value}_jersey_$id"
    }

    /** The tones of a jersey in [colour]; `null` for a colour the pictures do not know. */
    fun tones(colour: String): IntArray? = tones[colour]

    /** A box, in px. */
    class Box(val x: Int, val y: Int, val w: Int, val h: Int)

    /** The rider of a picture's [version]; the one a new rider has when it names none. */
    fun of(version: String?): Rider? =
        riders.firstOrNull { it.id == (version ?: HomeRider.ROAD.id) }

    /** Where a rider stands on a still: the [column] in `pic_home_riders`, the cell's corner. */
    class Stand(val column: Int, val x: Int, val y: Int)

    /** Where [rider] stands in Home's still, or [onCard]. */
    fun stand(rider: Rider, onCard: Boolean): Stand =
        if (onCard) Stand(rider.card, cardX, cardY) else Stand(rider.still, cell.x, cell.y)

    companion object {
        /** The table's name, and that of the riders who stand still. */
        val NAME = "${PictureIds.HOME.value}_riders"

        /** The name of their jerseys. */
        val JERSEYS = "${PictureIds.HOME.value}_jerseys"

        /** What they stand on: Home's still without a rider, and a card's ground. */
        val GROUND = "${PictureIds.HOME.value}_still"
        val CARD_GROUND = PictureIds.HOME_CARD.value

        fun parse(text: String): HomeRiders {
            val root = Json.parseToJsonElement(text).jsonObject
            val version = root.getValue("version").jsonPrimitive.int
            require(version == 2) { "a table of riders of version $version" }
            val (cardX, cardY) = root.getValue("card").jsonArray.map { it.jsonPrimitive.int }
            val riders = root.getValue("riders").jsonArray.map { e ->
                val r = e.jsonObject
                Rider(
                    id = r.getValue("id").jsonPrimitive.content,
                    still = r.getValue("still").jsonPrimitive.int,
                    card = r.getValue("card").jsonPrimitive.int,
                )
            }
            return HomeRiders(
                riders, tones(root.getValue("tones")),
                box(root.getValue("cell")), box(root.getValue("jersey")), cardX, cardY,
            )
        }

        /** The tones of each colour in a table: up to three `#RRGGBB`. */
        fun tones(e: JsonElement): Map<String, IntArray> = e.jsonObject.mapValues { (_, tones) ->
            tones.jsonArray.map { it.jsonPrimitive.content.removePrefix("#").toInt(16) }
                .toIntArray()
        }

        /** A box in the table: [x, y, width, height]. */
        fun box(e: JsonElement): Box {
            val (x, y, w, h) = e.jsonArray.map { it.jsonPrimitive.int }
            return Box(x, y, w, h)
        }
    }
}

/**
 * Draws a rider from [bodies], cells as large as [cell] in a black jersey, and [jerseys], the box
 * [jersey] of each cell: how much of each of the [tones] a pixel takes, of the first in its red,
 * of the second in its green, of the third in its blue. That much of them is added to what is
 * drawn already, to each channel up to its full. So what is drawn on is solid itself, as Home's
 * ground is. Allocates nothing.
 */
internal class RiderPen(
    private val bodies: Bitmap,
    private val jerseys: Bitmap,
    private val cell: HomeRiders.Box,
    private val jersey: HomeRiders.Box,
    tones: IntArray,
) {
    private val body = Paint(Paint.FILTER_BITMAP_FLAG)
    private val colour = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(mixed(tones))
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
    private val from = Rect()
    private val to = RectF()

    /** The cell in column [col] of row [row], in both pictures, with its corner at [x], [y]. */
    fun draw(canvas: Canvas, col: Int, row: Int, x: Float, y: Float) {
        part(canvas, bodies, cell, col, row, x, y, body)
        part(canvas, jerseys, jersey, col, row, x + jersey.x, y + jersey.y, colour)
    }

    @Suppress("LongParameterList")
    private fun part(
        canvas: Canvas,
        picture: Bitmap,
        size: HomeRiders.Box,
        col: Int,
        row: Int,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        from.set(col * size.w, row * size.h, (col + 1) * size.w, (row + 1) * size.h)
        to.set(x, y, x + size.w, y + size.h)
        canvas.drawBitmap(picture, from, to, paint)
    }

    companion object {
        /** The colour matrix that turns a pixel's shares into the colour of [tones] so mixed. */
        fun mixed(tones: IntArray): FloatArray {
            require(tones.size in 1..3) { "${tones.size} tones" }
            val matrix = FloatArray(20)
            for (channel in 0..2) for ((share, tone) in tones.withIndex()) {
                matrix[channel * 5 + share] = (tone shr (16 - 8 * channel) and 255) / 255f
            }
            // Solid, as the pixel is.
            matrix[18] = 1f
            return matrix
        }
    }
}

/**
 * Puts together the pictures with a rider who stands still: Home's own ([PictureIds.HOME], frame 0
 * of [HomeRide]) on `pic_home_still`, and those on the cards of Who rides on Home
 * ([PictureIds.HOME_CARD]) on `pic_home_card`. A picture's version is a [HomeRider.id].
 */
internal class HomeStills : PictureMaker {
    private val tables = HashMap<String?, HomeRiders>()
    private val sheets = SharedSheets()

    override fun make(parts: PictureParts, picture: PictureRef): Bitmap? {
        val colour = picture.tint?.name ?: return null
        val riders = tables[parts.look]
            ?: HomeRiders.parse(parts.text(HomeRiders.NAME) ?: return null)
                .also { tables[parts.look] = it }
        val rider = riders.of(picture.version) ?: return null
        val tones = riders.tones(colour) ?: return null
        val onCard = picture.name == PictureIds.HOME_CARD.value
        val bodies = sheets.of(parts, HomeRiders.NAME) ?: return null
        val jerseys = sheets.of(parts, HomeRiders.JERSEYS) ?: return null
        val ground = sheets.of(parts, if (onCard) HomeRiders.CARD_GROUND else HomeRiders.GROUND)
            ?: return null
        val still = Bitmap.createBitmap(ground.width, ground.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(still)
        canvas.drawBitmap(ground, 0f, 0f, null)
        val stand = riders.stand(rider, onCard)
        RiderPen(bodies, jerseys, riders.cell, riders.jersey, tones)
            .draw(canvas, stand.column, 0, stand.x.toFloat(), stand.y.toFloat())
        return still
    }
}

/**
 * Puts together the pictures of Light or dark app? ([PictureIds.LOOK_AUTO] and its two
 * neighbours): Home with the rider picked, by day, at night, or half and half. They come from
 * `pic_look_riders`, a row for each picture and a column for each rider, and `pic_look_jerseys`,
 * the jersey's box of the same cells ([RiderPen]). Each shows the light it stands for, so the
 * night has none of its own. A picture's version is a [HomeRider.id].
 */
internal class LookStills : PictureMaker {
    private var table: LookRiders? = null
    private val sheets = SharedSheets()

    override fun make(parts: PictureParts, picture: PictureRef): Bitmap? {
        val colour = picture.tint?.name ?: return null
        val looks = table
            ?: LookRiders.parse(parts.text(LookRiders.NAME) ?: return null).also { table = it }
        val column = looks.riders.indexOf(picture.version ?: HomeRider.ROAD.id)
        val row = looks.rows.indexOfFirst { it.id == picture.name }
        if (column < 0 || row < 0) return null
        val tones = looks.rows[row].tones[colour] ?: return null
        val bodies = sheets.of(parts, LookRiders.NAME) ?: return null
        val jerseys = sheets.of(parts, LookRiders.JERSEYS) ?: return null
        val still = Bitmap.createBitmap(looks.cell.w, looks.cell.h, Bitmap.Config.ARGB_8888)
        RiderPen(bodies, jerseys, looks.cell, looks.jersey, tones)
            .draw(Canvas(still), column, row, 0f, 0f)
        return still
    }
}

/**
 * The raw resource `pic_look_riders`: the [riders] by id, a column each, and the [rows], one for
 * each picture of Light or dark app?. [jersey]: the jersey's box in every [cell].
 */
internal class LookRiders(
    val riders: List<String>,
    val rows: List<Row>,
    val cell: HomeRiders.Box,
    val jersey: HomeRiders.Box,
) {
    /** The picture [id] and the tones of its jerseys by colour. */
    class Row(val id: String, val tones: Map<String, IntArray>)

    companion object {
        /** The table's name and that of the pictures, and the name of their jerseys. */
        const val NAME = "look_riders"
        const val JERSEYS = "look_jerseys"

        fun parse(text: String): LookRiders {
            val root = Json.parseToJsonElement(text).jsonObject
            val version = root.getValue("version").jsonPrimitive.int
            require(version == 1) { "a table of looks of version $version" }
            val (w, h) = root.getValue("cell").jsonArray.map { it.jsonPrimitive.int }
            val rows = root.getValue("rows").jsonArray.map { e ->
                val row = e.jsonObject
                Row(
                    row.getValue("id").jsonPrimitive.content,
                    HomeRiders.tones(row.getValue("tones")),
                )
            }
            return LookRiders(
                root.getValue("riders").jsonArray.map { it.jsonPrimitive.content }, rows,
                HomeRiders.Box(0, 0, w, h), HomeRiders.box(root.getValue("jersey")),
            )
        }
    }
}

/** Opened parts by name and look. Weak: the cards of a page share them, then they go. */
private class SharedSheets {
    private val held = HashMap<Pair<String, String?>, WeakReference<Bitmap>>()

    fun of(parts: PictureParts, name: String): Bitmap? {
        val key = name to parts.look
        return held[key]?.get() ?: parts.bitmap(name)?.also { held[key] = WeakReference(it) }
    }
}

package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.android.MotionStage
import com.alex.karoo.doppio.ui.android.PictureMotion
import com.alex.karoo.doppio.ui.android.PictureParts
import kotlin.math.floor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The motion of the picture `home`: the rider pedals on the spot while the world loops past in
 * layers, each at its own share of the road's speed. Frame 0 is the still: the road at its start
 * and the first frame of the crank turn.
 *
 * Register it under `PictureIds.HOME`. Its parts are `pic_home_ground`, as large as the picture,
 * `pic_home_<layer>` per layer, an atlas of that layer's sprites, `pic_home_rider_<colour>` per
 * rider colour, an atlas of the crank turn's frames, and the raw resource `pic_home_manifest`,
 * which says where each sprite sits. Only the shown colour's rider is opened.
 */
class HomeRide : PictureMotion {
    /** How far the road has gone by, in picture px. */
    internal var road = 0.0
        private set

    /** Where the cranks are in their turn, from 0 to 1. */
    internal var turn = 0.0
        private set

    override fun advance(seconds: Double) {
        road += seconds * ROAD_PX_PER_SECOND
        turn = (turn + seconds * CRANK_RPM / 60) % 1
    }

    override fun open(parts: PictureParts, tint: ColourRef?): MotionStage? {
        val colour = tint?.name ?: return null
        val rider = parts.bitmap("${NAME}_rider_$colour") ?: return null
        val scene = RideScene.parse(parts.text("${NAME}_manifest") ?: return null)
        val ground = parts.bitmap("${NAME}_ground") ?: return null
        val bitmaps = scene.layers.map { layer ->
            val atlas = parts.bitmap("${NAME}_${layer.name}") ?: return null
            val cut = layer.cut ?: return@map atlas
            // A copy of those pixels alone: the atlas itself is let go.
            Bitmap.createBitmap(atlas, cut.atlasX, cut.atlasY, cut.w, cut.h)
        }
        return Stage(scene, ground, bitmaps, rider)
    }

    /** [bitmaps]: one per layer, its atlas or, for a layer with a [RideLayer.cut], that sprite. */
    private inner class Stage(
        val scene: RideScene,
        val ground: Bitmap,
        val bitmaps: List<Bitmap>,
        val rider: Bitmap,
    ) : MotionStage {
        /**
         * No soft edges: where a layer's two ends meet between pixels, both would be half clear and
         * the sky would show. The filter alone still mixes in what lies beside a sprite in its
         * atlas, so such a layer also has a bitmap of its own ([RideLayer.cut]).
         */
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val from = Rect()
        private val to = RectF()

        override val width get() = scene.width
        override val height get() = scene.height

        override fun draw(canvas: Canvas) {
            canvas.drawBitmap(ground, 0f, 0f, paint)
            for (i in bitmaps.indices) {
                val layer = scene.layers[i]
                layer.eachInView(road, scene.width) { sprite, x ->
                    val whole = layer.cut != null
                    sprite.draw(canvas, bitmaps[i], x.toFloat(), sprite.y.toFloat(), whole)
                }
            }
            val frame = scene.rider.frame(turn)
            frame.draw(canvas, rider, frame.x.toFloat(), frame.y.toFloat())
        }

        /** Draws the sprite out of the atlas [bitmap], or [bitmap] as a [whole]. */
        private fun RideSprite.draw(
            canvas: Canvas,
            bitmap: Bitmap,
            x: Float,
            y: Float,
            whole: Boolean = false,
        ) {
            from.set(atlasX, atlasY, atlasX + w, atlasY + h)
            to.set(x, y, x + w, y + h)
            canvas.drawBitmap(bitmap, if (whole) null else from, to, paint)
        }
    }

    private companion object {
        val NAME = PictureIds.HOME.value
        const val ROAD_PX_PER_SECOND = 200.0
        const val CRANK_RPM = 80.0
    }
}

/** One picture cut out of an atlas: where it sits in its loop or in the scene, and in the atlas. */
internal class RideSprite(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val atlasX: Int,
    val atlasY: Int,
)

/** One layer of the world: sprites on a loop of [length] px that moves at [speed] × the road. */
internal class RideLayer(
    val name: String,
    val length: Int,
    val speed: Double,
    val sprites: List<RideSprite>,
) {
    /**
     * The sprite to cut out of the atlas: the layer's only one, when it is as long as the loop. It
     * leaves no gap at the loop's seam, so its two ends meet in view, mostly between two pixels.
     * Drawn out of the atlas, the filter would mix the atlas beside it into its last column. At the
     * edge of a bitmap of its own there is nothing to mix in.
     */
    val cut: RideSprite? = sprites.singleOrNull()?.takeIf { it.w >= length }

    /**
     * Every sprite in a view of [width] px once [road] px have gone by, with its x: twice for one
     * that crosses the loop's seam.
     */
    inline fun eachInView(road: Double, width: Int, draw: (RideSprite, Double) -> Unit) {
        for (i in sprites.indices) {
            val sprite = sprites[i]
            val gone = sprite.x - road * speed
            val x = gone - floor(gone / length) * length
            if (x < width) draw(sprite, x)
            if (x + sprite.w > length) draw(sprite, x - length)
        }
    }
}

/** The rider: the frames of one crank turn, in the order of the turn. */
internal class RideRider(private val frames: List<RideSprite>) {
    /** The frame at [turn], from 0 to 1. */
    fun frame(turn: Double): RideSprite = frames[(turn * frames.size).toInt() % frames.size]
}

/** The scene as the manifest says it: its size, its layers from back to front, the rider. */
internal class RideScene(
    val width: Int,
    val height: Int,
    val layers: List<RideLayer>,
    val rider: RideRider,
) {
    companion object {
        fun parse(manifest: String): RideScene {
            val root = Json.parseToJsonElement(manifest).jsonObject
            return RideScene(
                width = root.int("W"),
                height = root.int("H"),
                layers = root.getValue("layers").jsonArray.map { layer(it.jsonObject) },
                rider = rider(root.getValue("rider").jsonObject, root.int("frames")),
            )
        }

        private fun layer(o: JsonObject) = RideLayer(
            name = o.getValue("name").jsonPrimitive.content,
            length = o.int("T"),
            speed = o.getValue("speed").jsonPrimitive.double,
            sprites = o.getValue("sprites").jsonArray.map { sprite(it.jsonArray) },
        )

        /** `[x, y, w, h, atlas x, atlas y]`. */
        private fun sprite(a: JsonArray): RideSprite {
            val n = a.map { it.jsonPrimitive.int }
            return RideSprite(n[0], n[1], n[2], n[3], n[4], n[5])
        }

        /** Every frame has the same place in the scene and a cell of its own in the atlas. */
        private fun rider(o: JsonObject, frames: Int): RideRider {
            val w = o.int("w")
            val h = o.int("h")
            val cols = o.int("cols")
            return RideRider(
                List(frames) { f ->
                    RideSprite(o.int("x"), o.int("y"), w, h, f % cols * w, f / cols * h)
                },
            )
        }

        private fun JsonObject.int(key: String): Int = getValue(key).jsonPrimitive.int
    }
}

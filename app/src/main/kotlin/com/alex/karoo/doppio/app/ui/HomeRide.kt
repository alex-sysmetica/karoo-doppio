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
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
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
 * `pic_home_<atlas>` per atlas the layers name (several layers may share one; a manifest of
 * version 1 names none, and each layer's atlas is `pic_home_<layer>`), `pic_home_rider_<colour>`
 * per rider colour, an atlas of the crank turn's frames, and the raw resource `pic_home_manifest`,
 * which says where each sprite sits. Each atlas is decoded once; only the shown colour's rider is
 * opened.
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
        val atlases = HashMap<String, Bitmap>()
        for (layer in scene.layers) {
            if (layer.atlas !in atlases) {
                atlases[layer.atlas] = parts.bitmap("${NAME}_${layer.atlas}") ?: return null
            }
        }
        val bitmaps = scene.layers.map { layer ->
            val atlas = atlases.getValue(layer.atlas)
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
            val seconds = road / ROAD_PX_PER_SECOND
            for (i in bitmaps.indices) {
                val layer = scene.layers[i]
                layer.eachInView(road, scene.width) { sprite, x ->
                    val whole = layer.cut != null
                    val spin = sprite.spin
                    if (spin == null) {
                        val cell = sprite.anim?.cell(seconds) ?: sprite
                        cell.draw(canvas, bitmaps[i], x.toFloat(), sprite.y.toFloat(), whole)
                    } else {
                        // A rotor turns round its pivot, the hub.
                        val save = canvas.save()
                        val px = spin.pivotX.toFloat()
                        val py = spin.pivotY.toFloat()
                        canvas.translate(x.toFloat() + px, sprite.y + py)
                        canvas.rotate(spin.angle(seconds))
                        sprite.draw(canvas, bitmaps[i], -px, -py)
                        canvas.restoreToCount(save)
                    }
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

/**
 * One picture cut out of an atlas: where it sits in its loop or in the scene, and in the atlas. An
 * animated one has an [anim] whose cells, all of its size, take turns in that place; a rotor has a
 * [spin] and turns round its pivot.
 */
internal class RideSprite(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val atlasX: Int,
    val atlasY: Int,
    val anim: RideAnim? = null,
    val spin: RideSpin? = null,
) {
    /**
     * How far a turning rotor can reach past its box sideways: it stays inside the circle round its
     * pivot through its farthest corner.
     */
    val reach: Int = spin?.let {
        val dx = maxOf(it.pivotX, w - it.pivotX).toDouble()
        val dy = maxOf(it.pivotY, h - it.pivotY).toDouble()
        maxOf(0, ceil(hypot(dx, dy) - minOf(it.pivotX, w - it.pivotX)).toInt())
    } ?: 0
}

/**
 * How a rotor turns: round ([pivotX], [pivotY]) in its cell, [rate] degrees a second, starting at
 * [phase] degrees.
 */
internal class RideSpin(val pivotX: Int, val pivotY: Int, val rate: Int, val phase: Int) {
    /** Its angle [seconds] into the ride, in degrees. */
    fun angle(seconds: Double): Float = ((rate * seconds + phase) % 360).toFloat()
}

/**
 * Cells of one size that take turns: at [fps] the next entry of [seq], an index into [cells],
 * from the ride's start. A cell's x and y are unused: its sprite has them.
 */
internal class RideAnim(
    val cells: List<RideSprite>,
    private val seq: IntArray,
    private val fps: Int,
) {
    init {
        require(cells.isNotEmpty() && seq.isNotEmpty() && fps > 0) { "an empty animation" }
        require(seq.all { it in cells.indices }) { "a frame past the cells" }
        require(cells.all { it.w == cells[0].w && it.h == cells[0].h }) { "cells of two sizes" }
    }

    /** The cell shown [seconds] into the ride. */
    fun cell(seconds: Double): RideSprite =
        cells[seq[(floor(seconds * fps).toLong() % seq.size).toInt()]]
}

/**
 * One layer of the world: sprites on a loop of [length] px that moves at [speed] × the road, cut
 * out of the atlas `pic_home_<atlas>`. A negative speed moves it the rider's way.
 */
internal class RideLayer(
    val name: String,
    val length: Int,
    val speed: Double,
    val sprites: List<RideSprite>,
    val atlas: String = name,
) {
    /**
     * The sprite to cut out of the atlas: the layer's only one, when it is as long as the loop. It
     * leaves no gap at the loop's seam, so its two ends meet in view, mostly between two pixels.
     * Drawn out of the atlas, the filter would mix the atlas beside it into its last column. At the
     * edge of a bitmap of its own there is nothing to mix in. Never one that turns or animates:
     * those draw from atlas coordinates.
     */
    val cut: RideSprite? = sprites.singleOrNull()
        ?.takeIf { it.w >= length && it.anim == null && it.spin == null }

    /**
     * Every sprite in a view of [width] px once [road] px have gone by, with its x: twice for one
     * that crosses the loop's seam.
     */
    inline fun eachInView(road: Double, width: Int, draw: (RideSprite, Double) -> Unit) {
        for (i in sprites.indices) {
            val sprite = sprites[i]
            val gone = sprite.x - road * speed
            val x = gone - floor(gone / length) * length
            if (x - sprite.reach < width) draw(sprite, x)
            if (x + sprite.w + sprite.reach > length) draw(sprite, x - length)
        }
    }
}

/** The rider: the frames of one crank turn, in the order of the turn. */
internal class RideRider(private val frames: List<RideSprite>) {
    /** The frame at [turn], from 0 to 1. */
    fun frame(turn: Double): RideSprite = frames[(turn * frames.size).toInt() % frames.size]
}

/**
 * The scene as the manifest says it: its size, its layers from back to front, the rider. Version 2
 * adds a bare atlas name per layer and `anims`, whose sprites are `[x, y, anim]`; version 3 adds
 * rotors that turn round a pivot; a manifest with no version is version 1. Another version is
 * refused, so the picture stays still.
 */
internal class RideScene(
    val width: Int,
    val height: Int,
    val layers: List<RideLayer>,
    val rider: RideRider,
) {
    companion object {
        /** Atlas names: what a resource name may hold. */
        private val BARE = Regex("[a-z0-9_]+")

        fun parse(manifest: String): RideScene {
            val root = Json.parseToJsonElement(manifest).jsonObject
            val version = root["version"]?.jsonPrimitive?.int ?: 1
            require(version in 1..3) { "a manifest of version $version" }
            val anims = root["anims"]?.jsonArray.orEmpty().map { anim(it.jsonObject) }
            return RideScene(
                width = root.int("W"),
                height = root.int("H"),
                layers = root.getValue("layers").jsonArray.map {
                    layer(it.jsonObject, version, anims)
                },
                rider = rider(root.getValue("rider").jsonObject, root.int("frames")),
            )
        }

        private fun layer(o: JsonObject, version: Int, anims: List<RideAnim>): RideLayer {
            val name = o.getValue("name").jsonPrimitive.content
            // Version 1 names its atlas as a file and the app takes the layer's name instead.
            val atlas = if (version >= 2) o.getValue("atlas").jsonPrimitive.content else name
            require(atlas.matches(BARE)) { "the atlas $atlas" }
            return RideLayer(
                name = name,
                length = o.int("T"),
                speed = o.getValue("speed").jsonPrimitive.double,
                sprites = o.getValue("sprites").jsonArray.map { sprite(it.jsonArray, anims) },
                atlas = atlas,
            )
        }

        /**
         * `[x, y, w, h, atlas x, atlas y]`, `[x, y, anim]` for an animated one, or (version 3) a
         * rotor: `[x, y, w, h, atlas x, atlas y, pivot x, pivot y, degrees a second, phase]`.
         */
        private fun sprite(a: JsonArray, anims: List<RideAnim>): RideSprite {
            val n = a.map { it.jsonPrimitive.int }
            if (n.size == 3) {
                val anim = anims[n[2]]
                val first = anim.cells[0]
                return RideSprite(n[0], n[1], first.w, first.h, first.atlasX, first.atlasY, anim)
            }
            if (n.size == 10) {
                val spin = RideSpin(n[6], n[7], n[8], n[9])
                return RideSprite(n[0], n[1], n[2], n[3], n[4], n[5], spin = spin)
            }
            require(n.size == 6) { "a sprite of ${n.size} numbers" }
            return RideSprite(n[0], n[1], n[2], n[3], n[4], n[5])
        }

        /** `{ cells: [[atlas x, atlas y, w, h], …], seq: [cell, …], fps }`. */
        private fun anim(o: JsonObject): RideAnim {
            val cells = o.getValue("cells").jsonArray.map { cell ->
                val n = cell.jsonArray.map { it.jsonPrimitive.int }
                RideSprite(0, 0, n[2], n[3], n[0], n[1])
            }
            val seq = o.getValue("seq").jsonArray.map { it.jsonPrimitive.int }.toIntArray()
            return RideAnim(cells, seq, o.int("fps"))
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

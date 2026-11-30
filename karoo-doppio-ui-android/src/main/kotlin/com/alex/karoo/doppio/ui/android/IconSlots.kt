package com.alex.karoo.doppio.ui.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.VectorDrawable
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.MarkId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * The icon seam of the UI kit: an [IconRef] drawn as the app's drawable `ic_<name>`, a [MarkId]
 * as `mark_<id>`. A missing icon draws a plain box in its reserved place, so a layout never
 * changes when the drawable arrives. A missing mark is `Marks`' to draw.
 *
 * A vector drawable is drawn in the colour the caller gives. A bitmap is drawn as it is, never
 * tinted. Main thread only.
 */
class IconSlots(context: Context) {
    private val resources = NamedResources(context)
    private val drawables = HashMap<Key, Drawable?>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()

    /** Whether the app has a drawable for [icon]. */
    fun has(icon: IconRef): Boolean = resources.drawableId(iconName(icon)) != 0

    /** Whether the app has a drawable for [mark]. */
    fun has(mark: MarkId): Boolean = resources.drawableId(markName(mark)) != 0

    /**
     * Draws [icon] to fill [box]: a vector in [colour], a bitmap in its own colours with corners
     * of [radius]. A missing one is a box in [standIn] with the same corners.
     */
    fun draw(
        canvas: Canvas,
        icon: IconRef,
        box: RectF,
        radius: Float,
        colour: Int,
        standIn: Int,
    ) {
        val drawable = drawable(iconName(icon), box, colour)
        if (drawable == null) {
            paint.color = standIn
            canvas.drawRoundRect(box, radius, radius, paint)
            return
        }
        canvas.withSave {
            if (drawable is BitmapDrawable && radius > 0f) {
                clip.rewind()
                clip.addRoundRect(box, radius, radius, Path.Direction.CW)
                clipPath(clip)
            }
            translate(box.left, box.top)
            drawable.draw(this)
        }
    }

    /** Draws [mark] to fill [box] in [colour]. `false`, and nothing drawn, when it is missing. */
    fun draw(canvas: Canvas, mark: MarkId, box: RectF, colour: Int): Boolean {
        val drawable = drawable(markName(mark), box, colour) ?: return false
        canvas.withTranslation(box.left, box.top) { drawable.draw(this) }
        return true
    }

    /** One instance per name, size and colour: a vector then keeps its rendered pixels. */
    private fun drawable(name: String, box: RectF, colour: Int): Drawable? {
        val w = box.width().roundToInt()
        val h = box.height().roundToInt()
        return drawables.getOrPut(Key(name, w, h, colour)) {
            resources.drawable(name)?.mutate()?.apply {
                if (this is VectorDrawable) setTint(colour)
                setBounds(0, 0, w, h)
            }
        }
    }

    private fun iconName(icon: IconRef) = "ic_${icon.name}"

    private fun markName(mark: MarkId) = "mark_${mark.id}"

    private data class Key(val name: String, val w: Int, val h: Int, val colour: Int)
}

/**
 * The app's resources by name. Each name is looked up once; 0 is a missing one. The ids are safe
 * from any thread, so a picture's parts can be opened off the main thread.
 */
internal class NamedResources(context: Context) {
    private val app: Context = context.applicationContext ?: context
    private val ids = ConcurrentHashMap<String, Int>()

    val resources get() = app.resources

    fun drawableId(name: String): Int = id(name, "drawable")

    fun rawId(name: String): Int = id(name, "raw")

    /** A drawable of its own; `null` when it is missing. */
    fun drawable(name: String): Drawable? =
        drawableId(name).takeIf { it != 0 }?.let { app.getDrawable(it) }

    // The kit cannot name the app's R class: a slot is a resource name by design.
    @SuppressLint("DiscouragedApi")
    private fun id(name: String, type: String): Int =
        ids.getOrPut("$type/$name") { resources.getIdentifier(name, type, app.packageName) }
}

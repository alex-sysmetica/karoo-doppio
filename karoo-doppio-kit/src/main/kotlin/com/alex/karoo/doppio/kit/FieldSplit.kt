/*
 * Adapted from karoo-common 1.9.1 (KarooField.kt and kit_field_split_end.xml),
 * from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

/**
 * Shows a field drawn as one bitmap, header at the top, so its header keeps the size of the
 * Karoo's own headers. The Karoo can make a row shorter than the size it reported (a map page
 * with a route) without a new view. One picture scaled to the cell would then squash the header
 * too. So the bitmap is split: the header band at its true height, the body below it scaled to
 * the room that is left and anchored to the bottom (`fitEnd`).
 */
object FieldSplit {

    /**
     * [RemoteViews] for [field]. Its top [headerPx] rows are the header band, at most
     * `height - 2`, so the body keeps two rows. [headerPx] `<= 0` does not split: the whole
     * bitmap is the body, with `fitEnd`. [description] becomes the content description.
     *
     * [click]: what a tap on the whole cell sends. With one, the views come from
     * `kit_field_split_end_tap`; without, from the plain layout, which holds no click target. A
     * change between the two is a change of layout, so the host inflates the view again rather
     * than reapply it over an old click.
     *
     * Every image is a copy, so the caller may draw into [field] again once this returns.
     */
    fun views(
        context: Context,
        field: Bitmap,
        headerPx: Int,
        description: String?,
        click: PendingIntent? = null,
    ): RemoteViews {
        val layout =
            if (click == null) R.layout.kit_field_split_end else R.layout.kit_field_split_end_tap
        return RemoteViews(context.packageName, layout).apply {
            if (headerPx <= 0) {
                setViewVisibility(R.id.kit_field_header, View.GONE)
                // A bitmap in a format without a public config is copied as ARGB_8888.
                val config = field.config ?: Bitmap.Config.ARGB_8888
                setImageViewBitmap(R.id.kit_field_body, field.copy(config, false))
            } else {
                val h = field.height
                val band = headerPx.coerceAtMost(h - 2)
                setViewVisibility(R.id.kit_field_header, View.VISIBLE)
                setImageViewBitmap(
                    R.id.kit_field_header,
                    Bitmap.createBitmap(field, 0, 0, field.width, band),
                )
                setImageViewBitmap(
                    R.id.kit_field_body,
                    Bitmap.createBitmap(field, 0, band, field.width, h - band),
                )
                // The call exists from API 31 (minSdk is lower). Below it the header keeps
                // wrap_content.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setViewLayoutHeight(
                        R.id.kit_field_header,
                        band.toFloat(),
                        TypedValue.COMPLEX_UNIT_PX,
                    )
                }
            }
            if (description != null) setContentDescription(R.id.kit_field_body, description)
            if (click != null) setOnClickPendingIntent(R.id.kit_field_tap, click)
        }
    }
}

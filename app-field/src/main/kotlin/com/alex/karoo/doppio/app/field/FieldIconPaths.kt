package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.gen.HeaderIconPathsGen
import com.alex.karoo.doppio.app.field.gen.IconPathsGen

/**
 * The icon table a field is painted with: Header's own drawings first (KE-141), whose ids are
 * never today's, then today's set. A painter scales every path by `box ÷ 38`, so a Header
 * drawing's legend column is drawn past its square's right edge, never clipped.
 */
object FieldIconPaths : IconPaths {
    override fun of(id: IconId): IconPath? = HeaderIconPathsGen.of(id) ?: IconPathsGen.of(id)
}

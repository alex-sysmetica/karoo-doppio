package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.gen.BaselineIconPathsGen
import com.alex.karoo.doppio.app.field.gen.HeaderIconPathsGen
import com.alex.karoo.doppio.app.field.gen.IconPathsGen

/**
 * The icon table a field is painted with: Header's own drawings (KE-141), then Baseline's
 * (KE-145), then the plain icons both styles share, then a tap's (KE-167). No id is in two of
 * them. A painter scales every path by `box ÷ 38`, so a legend is drawn past its square's edges,
 * never clipped.
 */
object FieldIconPaths : IconPaths {
    override fun of(id: IconId): IconPath? =
        HeaderIconPathsGen.of(id) ?: BaselineIconPathsGen.of(id) ?: IconPathsGen.of(id)
            ?: TapIconPaths.of(id)
}

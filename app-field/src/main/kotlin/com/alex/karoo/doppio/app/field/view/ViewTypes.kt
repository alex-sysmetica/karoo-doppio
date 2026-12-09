package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette

/**
 * What a field view draws behind the plan. [CARD]: the card, filled with the palette's `Cell`
 * colour and edged with the field's border; every field element uses it. [BARE]: nothing behind
 * the plan; zone chips use it.
 */
enum class CardLook { CARD, BARE }

/**
 * What a field view shows: a plan and the palette to draw it with. It sits in `:app-field`,
 * beside the view that takes it, because `:app-field` cannot see the app that makes it.
 * [mainWeight], [secondWeight]: how much heavier the main and the second value are painted, a
 * trial (`FieldShot.mainWeight`).
 */
data class PreviewFrame(
    val plan: FieldPlan,
    val palette: FieldPalette,
    val mainWeight: Int = 0,
    val secondWeight: Int = 0,
)

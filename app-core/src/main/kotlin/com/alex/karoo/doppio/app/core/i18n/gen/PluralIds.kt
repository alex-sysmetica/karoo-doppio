package com.alex.karoo.doppio.app.core.i18n.gen

import com.alex.karoo.doppio.app.core.model.PluralId

object PluralIds {
    val N_BLENDS = PluralId("n_blends")
    val N_SECONDS = PluralId("n_seconds")
    val N_VALUES = PluralId("n_values")
    val N_ZONES = PluralId("n_zones")

    val SHIPS: List<PluralId> = listOf(
        N_BLENDS,
        N_SECONDS,
        N_VALUES,
        N_ZONES,
    )

    val SPOKEN: List<PluralId> = emptyList()

    val EXTRA_EN: List<PluralId> = emptyList()
}

package com.alex.karoo.doppio.app.core.field

/**
 * The rider's rules with another [BoldLook], one rules object per look: the engine's caches
 * tell rules apart by identity, so the same look keeps its cache entries.
 */
internal object BoldLooks {
    private val made = HashMap<BoldLook, SecondaryRules>()

    /** The rider's rules, but for [look]. */
    fun rules(look: BoldLook): SecondaryRules = synchronized(made) {
        made.getOrPut(look) {
            object : SecondaryRules by SecondaryRules.CURRENT {
                override val boldLook: BoldLook = look
            }
        }
    }

    /** A cap in px that holds the outline of the larger values at +2 and +3. */
    const val CAP = 2.0

    /**
     * Each switch turned from [BoldLook.DEFAULT] alone, then all of them together, with each
     * Header place.
     */
    val variants: List<BoldLook> = listOf(
        BoldLook.DEFAULT.copy(heavyMarks = false),
        BoldLook.DEFAULT.copy(gapKeepsInk = true),
        BoldLook.DEFAULT.copy(capPx = CAP),
        BoldLook.DEFAULT.copy(headerPlace = HeaderPlace.PREVIEW),
        BoldLook.DEFAULT.copy(headerPlace = HeaderPlace.INK_EDGE),
        BoldLook.DEFAULT.copy(baselineMainAtInk = true),
        BoldLook(
            heavyMarks = false, gapKeepsInk = true, capPx = CAP,
            headerPlace = HeaderPlace.PREVIEW, baselineMainAtInk = true,
        ),
        BoldLook(
            heavyMarks = false, gapKeepsInk = true, capPx = CAP,
            headerPlace = HeaderPlace.INK_EDGE, baselineMainAtInk = true,
        ),
    )
}

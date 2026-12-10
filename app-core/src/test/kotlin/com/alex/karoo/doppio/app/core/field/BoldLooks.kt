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

    /** Each switch turned from [BoldLook.DEFAULT] alone, then all of them together. */
    val variants: List<BoldLook> = listOf(
        BoldLook.DEFAULT.copy(heavyMarks = false),
    )
}

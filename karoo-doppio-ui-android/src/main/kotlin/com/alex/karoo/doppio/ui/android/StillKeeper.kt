package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.PictureRef

/** A picture as a view asks for it: what it shows, and in which look. */
internal data class Asked(val picture: PictureRef, val look: String? = null)

/**
 * Keeps the stills shown, by name and version: of each the one in the last colour and look asked
 * for. So the versions of a picture that stand on one page are all kept, and a new colour, or the
 * night, takes the place of the old. Of a picture that is alone on its page only the last one
 * shown is kept. Main thread only.
 */
internal class StillKeeper<T : Any> {
    private val kept = HashMap<String, HashMap<String?, Still<T>>>()

    /**
     * The still of [asked], which is [alone] on its page or not: the kept one, else what [make]
     * puts together, `null` for a picture that has files alone, else the one [find] finds. That
     * there is no such file is kept too. But when [make] made nothing, that is not remembered, so
     * the next one who asks has it tried again: memory that was short once is no reason to go
     * without for good.
     */
    fun get(
        asked: Asked,
        alone: Boolean,
        make: (() -> T?)?,
        find: () -> T?,
    ): T? {
        val version = asked.picture.version
        val versions = kept.getOrPut(asked.picture.name) { HashMap() }
        versions[version]?.takeIf { it.asked == asked }?.let { return it.still }
        if (alone) versions.clear()
        val made = make?.invoke()
        val still = made ?: find()
        if (make == null || made != null) {
            versions[version] = Still(asked, still)
        } else {
            versions.remove(version)
        }
        return still
    }

    private class Still<T>(val asked: Asked, val still: T?)
}

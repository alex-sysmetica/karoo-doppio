package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.Second

/**
 * The second value a pair is fitted with, in both layouts, so that the main keeps its size when
 * the number comes or goes (KE-155): a missing one counts as the chip it will have or as its
 * sample, a held one as its last value. A missing one without either is fitted as the "--" it is
 * drawn as: so is one whose sample starts with a letter, a zone's word without its chip.
 */
internal fun fitSecond(values: FieldContent.Values): Second? =
    when (val second = values.second) {
        is Second.Missing -> second.chip?.copy(icon = second.icon) ?: Second.Text(
            values.nameProbe?.second?.takeUnless { it.first().isLetter() } ?: NO_NUMBER,
            second.icon,
            live = true,
        )
        is Second.Held -> second.last
        is Second.Text, is Second.Zone, null -> second
    }

private const val NO_NUMBER = "--"

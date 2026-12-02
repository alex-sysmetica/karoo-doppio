/*
 * Adapted from karoo-common 1.9.1 (UpdateCheck.kt), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

/**
 * The four texts of the update card, named after the fields of the SDK's `SystemNotification`.
 * The ride kit holds no text of its own: the app supplies them through [Provider].
 */
data class UpdateTexts(
    val header: String,
    val message: String,
    val subText: String,
    val action: String,
) {
    /** The texts for a card about version [latest], with version [installed] on the Karoo. */
    fun interface Provider {
        fun texts(latest: String, installed: String): UpdateTexts
    }
}

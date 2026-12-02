/*
 * Adapted from karoo-common 1.9.1 (UpdateCheck.kt), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import kotlinx.coroutines.flow.Flow

/**
 * Every Karoo call of [UpdateCheck]: is the ride idle, fetch a text, show a card. [SdkUpdatePort]
 * is the real one; a test passes a fake.
 */
interface UpdatePort {
    /** `true` while no ride is recording or paused. */
    val idle: Flow<Boolean>

    /** The text at [url], or `null` when there is none (HTTP 404). Throws on any other failure. */
    suspend fun get(url: String): String?

    /**
     * Shows one card in the Karoo's notifications. [id] names the card, [actionIntent] is the
     * intent action a tap on it starts. The card has no icon: the SDK's card type has none.
     * Throws when the card cannot be shown, so the check counts as failed and tries again.
     */
    fun notify(id: String, texts: UpdateTexts, actionIntent: String)
}

package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.core.model.StringId

// The table types of the shell. Their rows are generated into the gen package.

/**
 * One release note: the version name, the ids of its texts, its picture. [tagline]: the heading
 * of the release block. [tag]: the tag line of the news card. [bullets]: the release block's
 * text. [cardItems]: the items the news card lists. [cardSpoken], [cardSpokenNew]: the card's
 * spoken templates, read and unread.
 */
data class Release(
    val version: String,
    val tagline: StringId,
    val tag: StringId,
    val bullets: List<StringId>,
    val cardItems: List<StringId>,
    val cardSpoken: StringId,
    val cardSpokenNew: StringId,
    val picture: PictureId,
)

/** The release notes, newest first. */
interface Releases {
    val all: List<Release>
}

/** The QR code of the repository address: [size] rows of [size] characters, '1' = dark. */
interface QrMatrix {
    val size: Int
    val rows: List<String>
}

/**
 * The demo fields: one per example field a screen draws. Key: `<screen>_<element>`, with `_a` or
 * `_b` for the two fields of a pair, and `_z<n>` for the frame of zone `n` of a loop.
 */
interface DemoFields {
    val all: Map<String, DemoField>
    fun of(key: String): DemoField
}

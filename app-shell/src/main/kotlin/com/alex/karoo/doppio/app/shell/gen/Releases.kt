package com.alex.karoo.doppio.app.shell.gen

import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.Release
import com.alex.karoo.doppio.app.shell.Releases

object ReleasesGen : Releases {
    override val all: List<Release> = listOf(
        Release(
            version = "1.1.1",
            tagline = StringId("release_1_1_1_tagline"),
            tag = StringId("release_1_1_1_tag"),
            bullets = listOf(
                StringId("release_1_1_1_item_1"),
                StringId("release_1_1_1_item_2"),
            ),
            cardItems = listOf(
                StringId("release_1_1_1_item_1"),
                StringId("release_1_1_1_item_2"),
            ),
            cardSpoken = StringId("release_1_1_1_card_label"),
            cardSpokenNew = StringId("release_1_1_1_card_label_new"),
            picture = PictureIds.WHATS_NEW_1_1_1,
            pictureH = 180,
        ),
        Release(
            version = "1.1.0",
            tagline = StringId("release_1_1_0_tagline"),
            tag = StringId("release_1_1_0_tag"),
            bullets = listOf(
                StringId("update_item_switch"),
                StringId("update_item_specials"),
                StringId("update_item_tap"),
                StringId("update_item_fixes"),
                StringId("update_item_settings"),
            ),
            cardItems = listOf(
                StringId("update_item_switch"),
                StringId("release_1_1_0_card_item_2"),
            ),
            cardSpoken = StringId("release_1_1_0_card_label"),
            cardSpokenNew = StringId("release_1_1_0_card_label_new"),
            picture = PictureIds.WHATS_NEW_1_1_0,
            pictureH = 180,
        ),
        Release(
            version = "1.0.0",
            tagline = StringId("release_1_0_0_tagline"),
            tag = StringId("release_1_0_0_tag"),
            bullets = listOf(StringId("release_1_0_0_bullets")),
            cardItems = listOf(
                StringId("release_1_0_0_card_item_1"),
                StringId("release_1_0_0_card_item_2"),
            ),
            cardSpoken = StringId("release_1_0_0_card_label"),
            cardSpokenNew = StringId("release_1_0_0_card_label_new"),
            picture = PictureIds.WHATS_NEW_1_0_0,
            pictureH = 210,
        ),
    )
}

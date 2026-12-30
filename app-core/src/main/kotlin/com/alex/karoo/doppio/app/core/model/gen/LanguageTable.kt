package com.alex.karoo.doppio.app.core.model.gen

import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.LanguageDef
import com.alex.karoo.doppio.app.core.model.LanguageTable
import com.alex.karoo.doppio.app.core.model.Script
import com.alex.karoo.doppio.app.core.model.StringId

object LanguageTableGen : LanguageTable {
    override val rows: List<LanguageDef> = listOf(
        LanguageDef(
            id = LangIds.EN,
            nativeName = "English",
            name = StringId("english"),
            flagSlot = IconSlot("flag_en"),
            script = Script.LATIN,
        ),
        LanguageDef(
            id = LangIds.DE,
            nativeName = "Deutsch",
            name = StringId("german"),
            flagSlot = IconSlot("flag_de"),
            script = Script.LATIN,
        ),
        LanguageDef(
            id = LangIds.FR,
            nativeName = "Français",
            name = StringId("french"),
            flagSlot = IconSlot("flag_fr"),
            script = Script.LATIN,
        ),
        LanguageDef(
            id = LangIds.IT,
            nativeName = "Italiano",
            name = StringId("italian"),
            flagSlot = IconSlot("flag_it"),
            script = Script.LATIN,
        ),
        LanguageDef(
            id = LangIds.PL,
            nativeName = "Polski",
            name = StringId("polish"),
            flagSlot = IconSlot("flag_pl"),
            script = Script.LATIN,
        ),
        LanguageDef(
            id = LangIds.UK,
            nativeName = "Українська",
            name = StringId("ukrainian"),
            flagSlot = IconSlot("flag_uk"),
            script = Script.CYRILLIC,
        ),
        LanguageDef(
            id = LangIds.JA,
            nativeName = "日本語",
            name = StringId("japanese"),
            flagSlot = IconSlot("flag_ja"),
            script = Script.JAPANESE,
        ),
    )
}

package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import java.time.ZoneOffset

/**
 * What the field app assembles its fields with. Units, zones and the time zone never change a
 * sample's look, so they are fixed: metric, five heart-rate zones and seven power zones, the
 * Karoo's defaults, and UTC.
 * [system] is the device's language tag, for an app language that is not set; the time zone
 * guesses no language, as UTC is no country's.
 */
class FieldAppContext(private val system: String) {
    val catalogue: Catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    /** The field-names language's names and words. */
    fun assemble(state: FieldAppState): AssembleCtx {
        val lang = LangRule.field(state.app, system, UTC)
        return AssembleCtx(
            units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC),
            zones = ZoneCounts(hr = HR_ZONES, power = POWER_ZONES),
            names = StringTables.fieldNames(lang),
            fieldStrings = StringTables.strings(lang),
            catalogue = catalogue,
            app = state.app,
            clock24h = state.clock24h,
            zone = ZoneOffset.UTC,
        )
    }

    /** The app language's strings: group names, blend lines. */
    fun appStrings(state: FieldAppState): Strings =
        StringTables.strings(LangRule.app(state.app, system, UTC))

    private companion object {
        const val HR_ZONES = 5
        const val POWER_ZONES = 7
        const val UTC = "UTC"
    }
}

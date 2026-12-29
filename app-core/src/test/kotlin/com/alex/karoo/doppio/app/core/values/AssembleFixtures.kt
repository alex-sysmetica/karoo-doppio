package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.PluralId
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import java.time.ZoneId
import java.time.ZoneOffset.UTC

// What the tests of FieldAssembler share. Each text says which table and which id it came from,
// in mixed case, so a text from the wrong table or in another case is not equal.

internal object TestStrings : Strings {
    override val lang = Lang("en")
    override fun get(id: StringId): String = "Word Of ${id.value}"
    override fun format(id: StringId, vararg args: Any): String = error("no field word has a {0}")
    override fun plural(id: PluralId, n: Int): String = error("no field word is counted")
}

internal object TestNames : FieldNames {
    override val lang = Lang("en")
    override fun name(id: FieldNameId): FieldName =
        FieldName("Name Of ${id.value}", listOf("Short ${id.value}"))
    override fun card(id: FieldNameId): FieldName =
        FieldName("Name Of ${id.value}", listOf("Short ${id.value}", "Card ${id.value}"))
    override val zoneWord = "zOnE"
    override fun blend(n: Int): String = "Blend No. $n"
    override fun special(n: Int): String = "Specialty No. $n"
}

internal val shipped: Catalogue =
    TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

internal val slot = Slot(3)

internal fun assembleCtx(
    zones: ZoneCounts = ZoneCounts(hr = 5, power = 7),
    units: UnitPrefs = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC),
    clock24h: Boolean = true,
    zone: ZoneId = UTC,
    names: FieldNames = TestNames,
    strings: Strings = TestStrings,
    catalogue: Catalogue = shipped,
    limits: ZoneLimits? = LIMITS,
) = AssembleCtx(units, zones, names, strings, catalogue, AppSettings(), clock24h, zone, limits)

/** Made-up limits of five and seven zones. */
internal val LIMITS = ZoneLimits(
    hr = listOf(0..119, 120..149, 150..164, 165..179, 180..199),
    power = listOf(0..149, 150..199, 200..249, 250..299, 300..349, 350..449, 450..649),
)

internal fun row(id: ValueId): ValueDef = checkNotNull(shipped.byId(id)) { "no row ${id.value}" }

internal fun contentOf(
    config: FieldConfig,
    main: Reading?,
    second: Reading? = null,
    ctx: AssembleCtx = assembleCtx(),
    unit: PairUnit = PairUnit(),
    look: ZoneLook = ZoneLook.TEXT,
): FieldContent.Values =
    FieldAssembler.content(slot, config, main, second, ctx, unit = unit, look = look)
        as FieldContent.Values

internal fun sampleOf(
    config: FieldConfig,
    ctx: AssembleCtx = assembleCtx(),
    look: ZoneLook = ZoneLook.TEXT,
): FieldContent.Values = FieldAssembler.sample(slot, config, ctx, look) as FieldContent.Values

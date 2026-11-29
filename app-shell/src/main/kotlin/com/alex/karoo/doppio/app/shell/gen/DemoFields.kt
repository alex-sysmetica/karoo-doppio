// STUB for doppio-gen screen-fixtures
package com.alex.karoo.doppio.app.shell.gen

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.shell.DemoFields

object DemoFieldsGen : DemoFields {
    override val all: Map<String, DemoField> = emptyMap()

    override fun of(key: String): DemoField = DemoField(
        label = FieldNameId(""),
        main = null,
        second = null,
        icons = emptyList(),
        secondIcon = null,
        mainText = "",
        secondText = null,
        zone = null,
        extra = null,
    )
}

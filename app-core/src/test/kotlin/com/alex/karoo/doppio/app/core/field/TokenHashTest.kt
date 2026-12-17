package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import org.junit.Assert.assertEquals
import org.junit.Test

/** The recorded measurements and the generated tokens come from the same design tokens. */
class TokenHashTest {
    @Test
    fun theRecordingWasMadeWithTheseTokens() = assertEquals(
        "The recorded field fixtures and FieldTokens.kt are not of one state. Record the " +
            "field fixtures again: scripts/record-fixtures.sh <folder> field",
        FieldTokensGen.tokenHash,
        FieldFixtures.metrics().tokenHash,
    )
}

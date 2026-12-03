package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.FixtureLoader
import java.io.InputStream

/**
 * DEBUG BUILDS ONLY (src/debug): the packed field fixtures of a debug build, as [FixtureLoader]
 * reads them. They are not part of this repository, so a build can be without them.
 *
 * They are read as Java resources, not as assets: the build unpacks an asset that ends in `.gz`
 * and drops that ending.
 */
object LabFixtures {
    const val METRICS = "metrics.json.gz"

    /** The packed file [name]. The caller closes it. */
    fun open(name: String): InputStream =
        checkNotNull(FixtureLoader::class.java.getResourceAsStream("/fixtures/field/$name")) {
            "this build has no field fixtures: $name"
        }
}

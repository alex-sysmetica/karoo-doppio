package com.alex.karoo.doppio.app.core.field

/**
 * A measurement that is not in `metrics.json.gz`. The recording holds every question the code
 * asked when the fixtures were recorded, so this one is another question: the layout code now
 * takes another way. It is never answered with a guess.
 */
class MetricsMiss(val query: String) : RuntimeException("not in metrics.json.gz: $query")

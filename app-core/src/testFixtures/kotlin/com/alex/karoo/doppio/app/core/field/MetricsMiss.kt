package com.alex.karoo.doppio.app.core.field

/**
 * A measurement that is not in `metrics.json.gz`. The recording holds every question the design's
 * own code asked, so this one is another question: the layout code takes another way than the
 * design. It is never answered with a guess.
 */
class MetricsMiss(val query: String) : RuntimeException("not in metrics.json.gz: $query")

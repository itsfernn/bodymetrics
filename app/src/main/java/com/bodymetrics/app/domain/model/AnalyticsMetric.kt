package com.bodymetrics.app.domain.model

/** Metrics that can be shown as cards in Analytics, and their saved order. */
enum class AnalyticsMetric {
    WEIGHT,
    LEAN_MASS,
    MUSCLE_MASS,
    BODY_FAT,
    BMI,
    FFMI;

    companion object {
        val defaultOrder: List<AnalyticsMetric> = entries.toList()

        fun normalizeOrder(order: Iterable<AnalyticsMetric>): List<AnalyticsMetric> =
            (order + entries).distinct()

        fun parseOrder(raw: String?): List<AnalyticsMetric> =
            normalizeOrder(parse(raw))

        fun parseHidden(raw: String?): Set<AnalyticsMetric> = parse(raw).toSet()

        fun toCsv(metrics: Iterable<AnalyticsMetric>): String =
            metrics.joinToString(",") { it.name }

        private fun parse(raw: String?): List<AnalyticsMetric> =
            raw?.split(',')
                ?.mapNotNull { value -> entries.firstOrNull { it.name == value.trim() } }
                .orEmpty()
    }
}

package com.bodymetrics.app.data.backup

import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import java.time.Instant

/**
 * CSV exchange format for measurements.
 *
 * Header: timestamp,weight_kg,body_fat_percent,muscle_mass_kg,notes,source
 * Timestamps are ISO-8601 UTC. Empty cells mean "not provided".
 */
object CsvCodec {

    const val HEADER = "timestamp,weight_kg,body_fat_percent,muscle_mass_kg,notes,source"

    data class ParsedRow(
        val line: Int,
        val measurement: Measurement,
    )

    data class ParseIssue(val line: Int, val reason: String)

    data class ParseResult(
        val measurements: List<Measurement>,
        val issues: List<ParseIssue>,
    )

    fun encode(measurements: List<Measurement>): String {
        val sorted = measurements.sortedBy { it.timestamp }
        val sb = StringBuilder()
        sb.append(HEADER).append('\n')
        for (m in sorted) {
            sb.append(escape(m.timestamp.toString()))
            sb.append(',').append(format(m.weightKg))
            sb.append(',').append(formatOrNull(m.bodyFatPercent))
            sb.append(',').append(formatOrNull(m.muscleMassKg))
            sb.append(',').append(escape(m.notes.orEmpty()))
            sb.append(',').append(m.source.name)
            sb.append('\n')
        }
        return sb.toString()
    }

    fun parse(text: String): ParseResult {
        val measurements = mutableListOf<Measurement>()
        val issues = mutableListOf<ParseIssue>()
        val lines = text.lines()
        if (lines.isEmpty()) return ParseResult(emptyList(), listOf(ParseIssue(1, "File is empty")))

        var headerIndex = 0
        while (headerIndex < lines.size &&
            lines[headerIndex].trim().lowercase().startsWith("timestamp")
        ) headerIndex++
        if (headerIndex == 0) {
            issues += ParseIssue(1, "Missing header row, expected: $HEADER")
        }

        for (i in headerIndex until lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue
            val fields = splitCsvLine(line)
            val lineNumber = i + 1
            if (fields.size < 2) {
                issues += ParseIssue(lineNumber, "Expected at least timestamp and weight columns")
                continue
            }
            val timestamp = runCatching { Instant.parse(fields[0]) }.getOrNull()
            if (timestamp == null) {
                issues += ParseIssue(lineNumber, "Invalid timestamp '${fields[0]}'")
                continue
            }
            val weight = fields[1].toDoubleOrNull()
            if (weight == null || !weight.isFinite() || weight <= 0) {
                issues += ParseIssue(lineNumber, "Invalid weight '${fields[1]}'")
                continue
            }
            val bodyFat = parseOptional(fields.getOrNull(2), lineNumber, issues)
            val muscle = parseOptional(fields.getOrNull(3), lineNumber, issues)
            val notes = fields.getOrNull(4)?.takeIf { it.isNotBlank() }
            val source = MeasurementSource.fromRaw(fields.getOrNull(5))
            measurements += Measurement(
                timestamp = timestamp,
                weightKg = weight,
                bodyFatPercent = bodyFat,
                muscleMassKg = muscle,
                notes = notes,
                source = source,
            )
        }
        return ParseResult(measurements, issues)
    }

    private fun parseOptional(raw: String?, line: Int, issues: MutableList<ParseIssue>): Double? {
        if (raw.isNullOrBlank()) return null
        val value = raw.toDoubleOrNull()
        if (value == null || !value.isFinite() || value <= 0) {
            issues += ParseIssue(line, "Ignored invalid optional value '$raw'")
            return null
        }
        return value
    }

    private fun format(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

    private fun formatOrNull(value: Double?): String = value?.let(::format) ?: ""

    private fun escape(value: String): String {
        if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }

    private fun splitCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"'); i++
                }
                inQuotes && c == '"' -> inQuotes = false
                !inQuotes && c == '"' -> inQuotes = true
                !inQuotes && c == ',' -> {
                    fields += sb.toString().trim(); sb.setLength(0)
                }
                else -> sb.append(c)
            }
            i++
        }
        fields += sb.toString().trim()
        return fields
    }
}

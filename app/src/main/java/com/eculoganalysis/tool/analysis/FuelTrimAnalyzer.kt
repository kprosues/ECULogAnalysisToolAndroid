package com.eculoganalysis.tool.analysis

import com.eculoganalysis.tool.model.ProcessedLog
import com.eculoganalysis.tool.model.analysis.FuelTrimAnalysisResult
import com.eculoganalysis.tool.model.analysis.FuelTrimEvent
import com.eculoganalysis.tool.model.analysis.FuelTrimEventType
import com.eculoganalysis.tool.model.analysis.FuelTrimSummary
import com.eculoganalysis.tool.util.ColumnMatcher
import com.eculoganalysis.tool.util.lambdaToAfr
import com.eculoganalysis.tool.util.value
import kotlin.math.abs

class FuelTrimAnalyzer(
    private val columnCandidates: List<String>,
    private val abnormalThreshold: Double,
    private val minimumDuration: Double = 0.0
) {
    fun analyze(log: ProcessedLog): FuelTrimAnalysisResult? {
        val trimColumn = ColumnMatcher.match(log.columns, columnCandidates, keywords = listOf("trim"))
            ?: return null
        val rpmColumn = ColumnMatcher.match(log.columns, listOf("RPM", "Engine Speed", "Engine RPM", "Engine Speed (rpm)"), keywords = listOf("rpm", "engine", "speed"))
        val throttleColumn = ColumnMatcher.match(log.columns, listOf("Throttle", "Throttle Position"))
        val loadColumn = ColumnMatcher.match(log.columns, listOf("Load", "Calculated Load"))
        val afrCandidates = listOf(
            "Air/Fuel Sensor #1 (λ)",
            "Air/Fuel Sensor #1",
            "Air/Fuel Sensor",
            "AFR Sensor #1",
            "AFR Sensor",
            "Lambda Sensor #1",
            "Lambda Sensor",
            "Air Fuel Ratio",
            "A/F Ratio",
            "Lambda",
            "AFR"
        )
        val afrColumn = ColumnMatcher.match(log.columns, afrCandidates, keywords = listOf("afr", "lambda", "fuel"))

        val trimSeries = mutableListOf<Pair<Double, Double>>()
        val upperLimitSeries = mutableListOf<Pair<Double, Double>>()
        val lowerLimitSeries = mutableListOf<Pair<Double, Double>>()
        val rpmSeries = mutableListOf<Pair<Double, Double>>()
        val throttleSeries = mutableListOf<Pair<Double, Double>>()
        val afrSeries = mutableListOf<Pair<Double, Double>>()
        val events = mutableListOf<FuelTrimEvent>()
        val groupingWindow = 0.5
        var currentGroup: MutableList<FuelTrimEvent> = mutableListOf()

        log.rows.forEach { row ->
            val time = row.time
            val trim = row.value(trimColumn)
            trimSeries += time to trim
            upperLimitSeries += time to abnormalThreshold
            lowerLimitSeries += time to -abnormalThreshold
            rpmSeries += time to row.value(rpmColumn)
            throttleSeries += time to row.value(throttleColumn)
            val afrValue = afrColumn?.let { lambdaToAfr(row.value(it)) } ?: 0.0
            if (afrColumn != null) {
                afrSeries += time to afrValue
            }

            // Capture events only for deviations >= +/-10% (or configured threshold)
            val type = when {
                trim > abnormalThreshold -> FuelTrimEventType.Positive
                trim < -abnormalThreshold -> FuelTrimEventType.Negative
                else -> null
            }
            if (type != null) {
                val event = FuelTrimEvent(
                    time = time,
                    duration = 0.0,
                    trim = trim,
                    rpm = row.value(rpmColumn),
                    throttle = row.value(throttleColumn),
                    load = row.value(loadColumn),
                    afr = afrColumn?.let { lambdaToAfr(row.value(it)) },
                    type = type
                )
                if (currentGroup.isEmpty()) {
                    currentGroup.add(event)
                } else {
                    val last = currentGroup.last()
                    if (event.time - last.time <= groupingWindow && event.type == last.type) {
                        currentGroup.add(event)
                    } else {
                        events += collapseGroup(currentGroup)
                        currentGroup = mutableListOf(event)
                    }
                }
            } else if (currentGroup.isNotEmpty()) {
                events += collapseGroup(currentGroup)
                currentGroup = mutableListOf()
            }
        }
        if (currentGroup.isNotEmpty()) {
            events += collapseGroup(currentGroup)
        }

        val filteredEvents = events.filter { it.duration >= minimumDuration }

        val totalSamples = trimSeries.size
        val percentInRange = if (totalSamples == 0) 0.0 else
            trimSeries.count { abs(it.second) <= abnormalThreshold }.toDouble() / totalSamples * 100

        val summary = FuelTrimSummary(
            averageTrim = if (totalSamples == 0) 0.0 else trimSeries.sumOf { it.second } / totalSamples,
            maxPositive = trimSeries.maxOfOrNull { it.second } ?: 0.0,
            maxNegative = trimSeries.minOfOrNull { it.second } ?: 0.0,
            percentInRange = percentInRange,
            positiveCount = filteredEvents.count { it.type == FuelTrimEventType.Positive },
            negativeCount = filteredEvents.count { it.type == FuelTrimEventType.Negative }
        )

        return FuelTrimAnalysisResult(
            summary = summary,
            events = filteredEvents,
            series = trimSeries,
            upperLimitSeries = upperLimitSeries,
            lowerLimitSeries = lowerLimitSeries,
            rpmSeries = rpmSeries,
            throttleSeries = throttleSeries,
            afrSeries = afrSeries
        )
    }

    private fun collapseGroup(events: List<FuelTrimEvent>): FuelTrimEvent {
        val sorted = events.sortedBy { it.time }
        val duration = sorted.last().time - sorted.first().time
        val mostSevere = sorted.maxBy { abs(it.trim) }
        return mostSevere.copy(duration = duration)
    }
}


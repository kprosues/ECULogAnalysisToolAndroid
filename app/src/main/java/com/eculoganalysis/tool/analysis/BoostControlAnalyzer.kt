package com.eculoganalysis.tool.analysis

import com.eculoganalysis.tool.model.ProcessedLog
import com.eculoganalysis.tool.model.analysis.BoostAnalysisResult
import com.eculoganalysis.tool.model.analysis.BoostEvent
import com.eculoganalysis.tool.model.analysis.BoostEventType
import com.eculoganalysis.tool.model.analysis.BoostSummary
import com.eculoganalysis.tool.util.ColumnMatcher
import com.eculoganalysis.tool.util.value
import kotlin.math.abs

class BoostControlAnalyzer {
    private val targetCandidates = listOf(
        "Boost Target (kPa)",
        "Boost Target",
        "Target Boost",
        "Boost Setpoint"
    )
    private val actualCandidates = listOf(
        "Manifold Absolute Pressure (kPa)",
        "MAP",
        "Boost Pressure",
        "Actual Boost"
    )
    private val wastegateCandidates = listOf(
        "Wastegate Duty Cycle (%)",
        "Wastegate DC",
        "WG Duty",
        "Boost Solenoid Duty"
    )

    fun analyze(log: ProcessedLog): BoostAnalysisResult? {
        val targetColumn = ColumnMatcher.match(log.columns, targetCandidates, keywords = listOf("boost", "target"))
            ?: return null
        val actualColumn = ColumnMatcher.match(log.columns, actualCandidates, keywords = listOf("boost", "map"))
            ?: return null
        val wastegateColumn = ColumnMatcher.match(log.columns, wastegateCandidates, keywords = listOf("wastegate"))
        val throttleColumn = ColumnMatcher.match(log.columns, listOf("Throttle", "Throttle Position", "TPS"))

        val targetSeries = mutableListOf<Pair<Double, Double>>()
        val actualSeries = mutableListOf<Pair<Double, Double>>()
        val errorSeries = mutableListOf<Pair<Double, Double>>()
        val wastegateSeries = mutableListOf<Pair<Double, Double>>()
        val throttleSeries = mutableListOf<Pair<Double, Double>>()
        val filteredRows = log.rows.filter { it.value(actualColumn) >= 100.0 }

        val overshootThreshold = 5.0
        val undershootThreshold = -5.0
        val minimumMapForUndershoot = 130.0
        val tolerance = 10.0
        val groupingWindow = 0.5
        val groupedEvents = mutableListOf<BoostEvent>()
        var currentGroup: MutableList<BoostEvent> = mutableListOf()

        filteredRows.forEach { row ->
            val time = row.time
            val target = row.value(targetColumn)
            val actual = row.value(actualColumn)
            val error = actual - target
            val throttle = row.value(throttleColumn)

            targetSeries += time to target
            actualSeries += time to actual
            errorSeries += time to error
            wastegateSeries += time to row.value(wastegateColumn)
            throttleSeries += time to throttle

            val eventType = when {
                error > overshootThreshold -> BoostEventType.Overshoot
                error < undershootThreshold && actual >= minimumMapForUndershoot -> BoostEventType.Undershoot
                else -> BoostEventType.Normal
            }
            if (eventType != BoostEventType.Normal) {
                val event = BoostEvent(
                    time = time,
                    duration = 0.0,
                    target = target,
                    actual = actual,
                    error = error,
                    errorPercent = if (target != 0.0) (error / target) * 100 else 0.0,
                    wastegate = row.value(wastegateColumn),
                    throttle = throttle,
                    type = eventType
                )
                if (currentGroup.isEmpty()) {
                    currentGroup.add(event)
                } else {
                    val last = currentGroup.last()
                    if (event.time - last.time <= groupingWindow && event.type == last.type) {
                        currentGroup.add(event)
                    } else {
                        groupedEvents += collapseGroup(currentGroup)
                        currentGroup = mutableListOf(event)
                    }
                }
            } else if (currentGroup.isNotEmpty()) {
                groupedEvents += collapseGroup(currentGroup)
                currentGroup = mutableListOf()
            }
        }
        if (currentGroup.isNotEmpty()) {
            groupedEvents += collapseGroup(currentGroup)
        }

        val inTargetPercent = if (filteredRows.isEmpty()) 0.0 else
            filteredRows.count { abs(it.value(actualColumn) - it.value(targetColumn)) <= tolerance }
                .toDouble() / filteredRows.size * 100

        val summary = BoostSummary(
            maxOvershoot = groupedEvents.filter { it.type == BoostEventType.Overshoot }
                .maxOfOrNull { it.error } ?: 0.0,
            percentInTarget = inTargetPercent,
            overshootCount = groupedEvents.count { it.type == BoostEventType.Overshoot },
            undershootCount = groupedEvents.count { it.type == BoostEventType.Undershoot }
        )

        return BoostAnalysisResult(
            summary = summary,
            events = groupedEvents,
            targetSeries = targetSeries,
            actualSeries = actualSeries,
            errorSeries = errorSeries,
            wastegateSeries = wastegateSeries,
            throttleSeries = throttleSeries
        )
    }

    private fun collapseGroup(events: List<BoostEvent>): BoostEvent {
        val sorted = events.sortedBy { it.time }
        val duration = sorted.last().time - sorted.first().time
        val maxDeviation = sorted.maxBy { abs(it.error) }
        return maxDeviation.copy(duration = duration)
    }
}


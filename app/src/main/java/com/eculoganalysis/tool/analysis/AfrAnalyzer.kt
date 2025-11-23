package com.eculoganalysis.tool.analysis

import com.eculoganalysis.tool.model.ProcessedLog
import com.eculoganalysis.tool.model.analysis.AfrAnalysisResult
import com.eculoganalysis.tool.model.analysis.AfrEvent
import com.eculoganalysis.tool.model.analysis.AfrEventType
import com.eculoganalysis.tool.model.analysis.AfrSummary
import com.eculoganalysis.tool.util.ColumnMatcher
import com.eculoganalysis.tool.util.lambdaToAfr
import com.eculoganalysis.tool.util.value
import kotlin.math.abs

class AfrAnalyzer {
    private val targetCandidates = listOf(
        "Fuel Ratio Target",
        "AFR Target",
        "Power Mode - Fuel Ratio Target (λ)",
        "Commanded AFR"
    )
    private val measuredCandidates = listOf(
        "Air/Fuel Sensor #1 (λ)",
        "AFR Sensor #1",
        "Lambda Sensor",
        "Measured AFR"
    )

    fun analyze(log: ProcessedLog): AfrAnalysisResult? {
        val targetColumn = ColumnMatcher.match(log.columns, targetCandidates, keywords = listOf("fuel", "target"))
            ?: return null
        val measuredColumn = ColumnMatcher.match(log.columns, measuredCandidates, keywords = listOf("afr"))
            ?: return null
        val throttleColumn = ColumnMatcher.match(log.columns, listOf("Throttle", "Throttle Position", "TPS"))

        val targetSeries = mutableListOf<Pair<Double, Double>>()
        val measuredSeries = mutableListOf<Pair<Double, Double>>()
        val errorSeries = mutableListOf<Pair<Double, Double>>()
        val events = mutableListOf<AfrEvent>()

        val leanThreshold = 0.05
        val richThreshold = -0.05
        val tolerance = 0.02
        val groupingWindow = 1.0
        var currentGroup: MutableList<AfrEvent> = mutableListOf()

        log.rows.forEach { row ->
            val time = row.time
            val targetLambda = row.value(targetColumn)
            val measuredLambda = row.value(measuredColumn)
            val throttle = row.value(throttleColumn)
            if (targetLambda == 0.0) return@forEach

            val errorLambda = measuredLambda - targetLambda
            val targetAfr = lambdaToAfr(targetLambda)
            val measuredAfr = lambdaToAfr(measuredLambda)
            val errorAfr = lambdaToAfr(errorLambda)
            targetSeries += time to targetAfr
            measuredSeries += time to measuredAfr
            errorSeries += time to errorAfr

            val type = when {
                errorLambda > leanThreshold -> AfrEventType.Lean
                errorLambda < richThreshold -> AfrEventType.Rich
                else -> AfrEventType.Target
            }
            if (type != AfrEventType.Target && throttle >= 15.0) {
                val event = AfrEvent(
                    time = time,
                    duration = 0.0,
                    target = targetAfr,
                    measured = measuredAfr,
                    error = errorAfr,
                    throttle = throttle,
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

        val filteredRows = log.rows.filter { row ->
            row.value(throttleColumn) >= 15.0 && row.value(targetColumn) != 1.0
        }
        val percentInTarget = if (filteredRows.isEmpty()) 0.0 else
            filteredRows.count {
                abs(it.value(measuredColumn) - it.value(targetColumn)) <= tolerance
            }.toDouble() / filteredRows.size * 100

        val averageErrorLambda = if (filteredRows.isEmpty()) {
            0.0
        } else {
            filteredRows.sumOf { it.value(measuredColumn) - it.value(targetColumn) } / filteredRows.size
        }

        val summary = AfrSummary(
            averageError = lambdaToAfr(averageErrorLambda),
            maxLean = events.filter { it.type == AfrEventType.Lean }.maxOfOrNull { it.error } ?: 0.0,
            maxRich = events.filter { it.type == AfrEventType.Rich }.minOfOrNull { it.error } ?: 0.0,
            percentInTarget = percentInTarget,
            leanCount = events.count { it.type == AfrEventType.Lean },
            richCount = events.count { it.type == AfrEventType.Rich }
        )

        return AfrAnalysisResult(
            summary = summary,
            events = events,
            targetSeries = targetSeries,
            measuredSeries = measuredSeries,
            errorSeries = errorSeries
        )
    }

    private fun collapseGroup(events: List<AfrEvent>): AfrEvent {
        val sorted = events.sortedBy { it.time }
        val duration = sorted.last().time - sorted.first().time
        val mostSevere = sorted.maxBy { abs(it.error) }
        return mostSevere.copy(duration = duration)
    }
}


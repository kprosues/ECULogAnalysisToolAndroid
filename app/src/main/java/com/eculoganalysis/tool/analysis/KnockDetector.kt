package com.eculoganalysis.tool.analysis

import com.eculoganalysis.tool.model.ProcessedLog
import com.eculoganalysis.tool.model.analysis.KnockAnalysisResult
import com.eculoganalysis.tool.model.analysis.KnockEvent
import com.eculoganalysis.tool.model.analysis.KnockSeverity
import com.eculoganalysis.tool.model.analysis.KnockSummary
import com.eculoganalysis.tool.util.ColumnMatcher
import com.eculoganalysis.tool.util.lambdaToAfr
import com.eculoganalysis.tool.util.value
import kotlin.math.abs

class KnockDetector {
    private val knockCandidates = listOf(
        "Knock Retard (°)",
        "Knock Retard",
        "Knock Retard (deg)",
        "Knock Retard (degrees)"
    )

    private val afrCandidates = listOf(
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

    fun analyze(log: ProcessedLog): KnockAnalysisResult? {
        val timeColumn = ColumnMatcher.match(log.columns, listOf("Time", "Time (s)", "Seconds"))
        val knockColumn = ColumnMatcher.match(log.columns, knockCandidates, keywords = listOf("knock", "retard"))
            ?: return null
        val rpmColumn = ColumnMatcher.match(log.columns, listOf("RPM", "Engine Speed", "Engine RPM", "Engine Speed (rpm)"), keywords = listOf("rpm", "engine", "speed"))
        val throttleColumn = ColumnMatcher.match(log.columns, listOf("Throttle", "Throttle Position", "TPS"))
        val loadColumn = ColumnMatcher.match(log.columns, listOf("Load", "Calculated Load", "Engine Load"))
        val afrColumn = ColumnMatcher.match(
            log.columns,
            afrCandidates,
            keywords = listOf("afr", "lambda", "fuel")
        )

        val rawEvents = mutableListOf<KnockEvent>()
        val knockSeries = mutableListOf<Pair<Double, Double>>()
        val rpmSeries = mutableListOf<Pair<Double, Double>>()
        val throttleSeries = mutableListOf<Pair<Double, Double>>()
        val afrSeries = mutableListOf<Pair<Double, Double>>()

        val knockThreshold = -0.0001
        val severeThreshold = -4.0
        val groupingWindow = 0.1
        var currentGroup: MutableList<KnockEvent> = mutableListOf()

        log.rows.forEach { row ->
            val time = row.time
            val knockValue = row.value(knockColumn)
            knockSeries += time to abs(knockValue)
            rpmSeries += time to row.value(rpmColumn)
            throttleSeries += time to row.value(throttleColumn)
            val afrValue = afrColumn?.let { lambdaToAfr(row.value(it)) } ?: 0.0
            if (afrColumn != null) {
                afrSeries += time to afrValue
            }

            if (knockValue < knockThreshold) {
                val event = KnockEvent(
                    time = time,
                    duration = 0.0,
                    knockRetard = knockValue,
                    rpm = row.value(rpmColumn),
                    throttle = row.value(throttleColumn),
                    load = row.value(loadColumn),
                    afr = afrValue,
                    severity = if (knockValue < severeThreshold) KnockSeverity.Severe else KnockSeverity.Mild
                )
                if (currentGroup.isEmpty()) {
                    currentGroup.add(event)
                } else {
                    val last = currentGroup.last()
                    if (event.time - last.time <= groupingWindow) {
                        currentGroup.add(event)
                    } else {
                        rawEvents += collapseGroup(currentGroup)
                        currentGroup = mutableListOf(event)
                    }
                }
            } else if (currentGroup.isNotEmpty()) {
                rawEvents += collapseGroup(currentGroup)
                currentGroup = mutableListOf()
            }
        }
        if (currentGroup.isNotEmpty()) {
            rawEvents += collapseGroup(currentGroup)
        }

        val knockTimePercent = if (log.rows.isEmpty()) 0.0 else (rawEvents.sumOf { it.duration } /
            (log.timeRange.endInclusive - log.timeRange.start) * 100).coerceAtLeast(0.0)

        val summary = KnockSummary(
            totalEvents = rawEvents.size,
            severeEvents = rawEvents.count { it.severity == KnockSeverity.Severe },
            maxKnock = rawEvents.minOfOrNull { it.knockRetard }?.let { abs(it) } ?: 0.0,
            knockTimePercent = knockTimePercent
        )

        return KnockAnalysisResult(
            summary = summary,
            events = rawEvents,
            knockSeries = knockSeries,
            rpmSeries = rpmSeries,
            throttleSeries = throttleSeries,
            afrSeries = afrSeries
        )
    }

    private fun collapseGroup(events: List<KnockEvent>): KnockEvent {
        val sorted = events.sortedBy { it.time }
        val duration = sorted.last().time - sorted.first().time
        val worst = sorted.minBy { it.knockRetard }
        return worst.copy(duration = duration)
    }
}


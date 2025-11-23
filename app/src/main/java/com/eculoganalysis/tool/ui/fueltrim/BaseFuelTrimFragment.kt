package com.eculoganalysis.tool.ui.fueltrim

import androidx.core.content.ContextCompat
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.SmoothingConfig
import com.eculoganalysis.tool.model.analysis.FuelTrimAnalysisResult
import com.eculoganalysis.tool.model.analysis.FuelTrimEventType
import com.eculoganalysis.tool.ui.adapters.DisplayEvent
import com.eculoganalysis.tool.ui.base.BaseAnalysisFragment
import com.eculoganalysis.tool.ui.charts.ChartSeriesConfig
import com.eculoganalysis.tool.util.FormatUtils

abstract class BaseFuelTrimFragment : BaseAnalysisFragment() {

    protected abstract val titleRes: Int
    protected abstract val thresholdLabel: String
    protected abstract fun provideResult(bundle: AnalysisBundle): FuelTrimAnalysisResult?

    override fun renderAnalysis(bundle: AnalysisBundle, smoothingConfig: SmoothingConfig) {
        val result = provideResult(bundle)
        if (result == null) {
            showUnavailable()
            return
        }

        val summary = result.summary
        updateSummary(
            title = getString(titleRes),
            subtitle = thresholdLabel,
            primary = "Average" to FormatUtils.percent(summary.averageTrim),
            secondary = "% In Range" to FormatUtils.percent(summary.percentInRange),
            tertiary = "Positive" to summary.positiveCount.toString(),
            quaternary = "Negative" to summary.negativeCount.toString()
        )

        val context = requireContext()
        val trimColor = ContextCompat.getColor(context, android.R.color.holo_blue_dark)
        val limitColor = ContextCompat.getColor(context, android.R.color.darker_gray)
        val positiveColor = ContextCompat.getColor(context, R.color.severity_mild)
        val negativeColor = ContextCompat.getColor(context, R.color.severity_severe)
        val rpmColor = ContextCompat.getColor(context, R.color.boost_green)
        val throttleColor = ContextCompat.getColor(context, android.R.color.holo_blue_light)
        val afrColor = ContextCompat.getColor(context, R.color.afr_yellow)

        renderPrimaryChart(
            listOf(
                ChartSeriesConfig("Trim", smoothSeries(result.series, smoothingConfig), trimColor),
                ChartSeriesConfig("Upper", result.upperLimitSeries, limitColor),
                ChartSeriesConfig("Lower", result.lowerLimitSeries, limitColor)
            )
        )

        renderSecondaryChart(
            listOf(
                ChartSeriesConfig("RPM", smoothSeries(result.rpmSeries, smoothingConfig), rpmColor),
                ChartSeriesConfig("Throttle", smoothSeries(result.throttleSeries, smoothingConfig), throttleColor, useRightAxis = true)
            )
        )

        val positiveEvents = result.events.filter { it.type == FuelTrimEventType.Positive }
        val negativeEvents = result.events.filter { it.type == FuelTrimEventType.Negative }
        
        renderTertiaryChart(
            buildList {
                if (result.afrSeries.isNotEmpty()) {
                    add(ChartSeriesConfig("AFR", smoothSeries(result.afrSeries, smoothingConfig), afrColor))
                    val positiveAfrPoints = positiveEvents.mapNotNull { event ->
                        event.afr?.let { event.time to it }
                    }
                    val negativeAfrPoints = negativeEvents.mapNotNull { event ->
                        event.afr?.let { event.time to it }
                    }
                    if (positiveAfrPoints.isNotEmpty()) {
                        add(ChartSeriesConfig("Positive Events", positiveAfrPoints, positiveColor, asPoints = true))
                    }
                    if (negativeAfrPoints.isNotEmpty()) {
                        add(ChartSeriesConfig("Negative Events", negativeAfrPoints, negativeColor, asPoints = true))
                    }
                } else {
                    // If AFR not available, show fuel trim line with events
                    add(ChartSeriesConfig("Trim", smoothSeries(result.series, smoothingConfig), trimColor))
                    val positiveTrimPoints = positiveEvents.map { event ->
                        event.time to event.trim
                    }
                    val negativeTrimPoints = negativeEvents.map { event ->
                        event.time to event.trim
                    }
                    if (positiveTrimPoints.isNotEmpty()) {
                        add(ChartSeriesConfig("Positive Events", positiveTrimPoints, positiveColor, asPoints = true))
                    }
                    if (negativeTrimPoints.isNotEmpty()) {
                        add(ChartSeriesConfig("Negative Events", negativeTrimPoints, negativeColor, asPoints = true))
                    }
                }
            }
        )

        val events = result.events.map { event ->
            DisplayEvent(
                time = event.time,
                duration = event.duration,
                title = "${event.type.name} @ ${FormatUtils.seconds(event.time)}",
                subtitle = "Trim ${FormatUtils.percent(event.trim)}",
                details = "RPM ${event.rpm.toInt()} | Throttle ${FormatUtils.percent(event.throttle)}"
            )
        }
        submitEvents(events)
    }

    private fun showUnavailable() {
        updateSummary(
            title = getString(titleRes),
            subtitle = getString(R.string.message_no_data),
            primary = "Average" to "0%",
            secondary = "% In Range" to "0%",
            tertiary = "Positive" to "0",
            quaternary = "Negative" to "0"
        )
        renderPrimaryChart(emptyList())
        renderSecondaryChart(emptyList())
        renderTertiaryChart(emptyList())
        submitEvents(emptyList())
    }
}


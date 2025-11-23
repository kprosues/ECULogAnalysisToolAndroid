package com.eculoganalysis.tool.ui.boost

import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.SmoothingConfig
import com.eculoganalysis.tool.model.analysis.BoostAnalysisResult
import com.eculoganalysis.tool.model.analysis.BoostEventType
import com.eculoganalysis.tool.ui.adapters.DisplayEvent
import com.eculoganalysis.tool.ui.base.BaseAnalysisFragment
import com.eculoganalysis.tool.ui.charts.ChartSeriesConfig
import com.eculoganalysis.tool.util.FormatUtils

class BoostControlFragment : BaseAnalysisFragment() {
    private var showThrottle = true
    private var latestResult: BoostAnalysisResult? = null
    private var latestSmoothing: SmoothingConfig = SmoothingConfig()

    override fun renderAnalysis(bundle: AnalysisBundle, smoothingConfig: SmoothingConfig) {
        val result = bundle.boost
        if (result == null) {
            showUnavailable()
            return
        }
        latestResult = result
        latestSmoothing = smoothingConfig
        extraToggle().apply {
            isVisible = true
            text = getString(R.string.label_show_throttle)
            setOnCheckedChangeListener(null)
            isChecked = showThrottle
            setOnCheckedChangeListener { _, isChecked ->
                onExtraToggleChanged(isChecked)
            }
        }

        val summary = result.summary
        updateSummary(
            title = getString(R.string.label_boost),
            subtitle = getString(R.string.label_progress_boost),
            primary = "Overshoot" to FormatUtils.pressure(summary.maxOvershoot),
            secondary = "% In Target" to FormatUtils.percent(summary.percentInTarget),
            tertiary = "Overshoot Events" to summary.overshootCount.toString(),
            quaternary = "Undershoot Events" to summary.undershootCount.toString()
        )

        renderCharts(result, smoothingConfig)

        val events = result.events.map { event ->
            DisplayEvent(
                time = event.time,
                duration = event.duration,
                title = "${event.type.name} @ ${FormatUtils.seconds(event.time)}",
                subtitle = "Target ${FormatUtils.pressure(event.target)} | Actual ${FormatUtils.pressure(event.actual)}",
                details = "Error ${FormatUtils.pressure(event.error)} (${FormatUtils.percent(event.errorPercent)})"
            )
        }
        submitEvents(events)
    }

    override fun onExtraToggleChanged(enabled: Boolean) {
        showThrottle = enabled
        latestResult?.let { renderCharts(it, latestSmoothing) }
    }

    private fun renderCharts(result: BoostAnalysisResult, smoothingConfig: SmoothingConfig) {
        val context = requireContext()
        val targetColor = ContextCompat.getColor(context, android.R.color.holo_blue_dark)
        val actualColor = ContextCompat.getColor(context, R.color.boost_green)
        val overshootColor = ContextCompat.getColor(context, R.color.severity_severe)
        val undershootColor = ContextCompat.getColor(context, R.color.severity_mild)
        val errorColor = overshootColor
        val throttleColor = ContextCompat.getColor(context, android.R.color.darker_gray)
        val wastegateColor = ContextCompat.getColor(context, R.color.afr_yellow)

        val target = smoothSeries(result.targetSeries, smoothingConfig)
        val actual = smoothSeries(result.actualSeries, smoothingConfig)
        val error = smoothSeries(result.errorSeries, smoothingConfig)
        val wastegate = smoothSeries(result.wastegateSeries, smoothingConfig)
        val throttle = smoothSeries(result.throttleSeries, smoothingConfig)
        val zeroLine = if (result.errorSeries.isEmpty()) {
            emptyList()
        } else {
            result.errorSeries.map { (time, _) -> time to 0.0 }
        }

        val overshootEvents = result.events.filter { it.type == BoostEventType.Overshoot }
        val undershootEvents = result.events.filter { it.type == BoostEventType.Undershoot }

        val overshootActualPoints = overshootEvents.map { it.time to it.actual }
        val undershootActualPoints = undershootEvents.map { it.time to it.actual }
        val overshootErrorPoints = overshootEvents.map { it.time to it.error }
        val undershootErrorPoints = undershootEvents.map { it.time to it.error }
        val overshootWastegatePoints = overshootEvents.mapNotNull { event ->
            event.wastegate?.let { event.time to it }
        }
        val undershootWastegatePoints = undershootEvents.mapNotNull { event ->
            event.wastegate?.let { event.time to it }
        }

        renderPrimaryChart(
            buildList {
                add(ChartSeriesConfig("Target", target, targetColor))
                add(ChartSeriesConfig("Actual", actual, actualColor))
                if (showThrottle) add(ChartSeriesConfig("Throttle", throttle, throttleColor, useRightAxis = true))
                if (overshootActualPoints.isNotEmpty()) {
                    add(
                        ChartSeriesConfig(
                            "Overshoot Events",
                            overshootActualPoints,
                            overshootColor,
                            asPoints = true
                        )
                    )
                }
                if (undershootActualPoints.isNotEmpty()) {
                    add(
                        ChartSeriesConfig(
                            "Undershoot Events",
                            undershootActualPoints,
                            undershootColor,
                            asPoints = true
                        )
                    )
                }
            }
        )

        renderSecondaryChart(
            buildList {
                add(ChartSeriesConfig("Error", error, errorColor))
                if (zeroLine.isNotEmpty()) {
                    add(ChartSeriesConfig("Target Error", zeroLine, throttleColor))
                }
                if (showThrottle) add(ChartSeriesConfig("Throttle", throttle, throttleColor, useRightAxis = true))
                if (overshootErrorPoints.isNotEmpty()) {
                    add(
                        ChartSeriesConfig(
                            "Overshoot Events",
                            overshootErrorPoints,
                            overshootColor,
                            asPoints = true
                        )
                    )
                }
                if (undershootErrorPoints.isNotEmpty()) {
                    add(
                        ChartSeriesConfig(
                            "Undershoot Events",
                            undershootErrorPoints,
                            undershootColor,
                            asPoints = true
                        )
                    )
                }
            }
        )

        renderTertiaryChart(
            buildList {
                add(ChartSeriesConfig("Wastegate", wastegate, wastegateColor))
                if (showThrottle) add(ChartSeriesConfig("Throttle", throttle, throttleColor, useRightAxis = true))
                if (overshootWastegatePoints.isNotEmpty()) {
                    add(
                        ChartSeriesConfig(
                            "Overshoot Events",
                            overshootWastegatePoints,
                            overshootColor,
                            asPoints = true
                        )
                    )
                }
                if (undershootWastegatePoints.isNotEmpty()) {
                    add(
                        ChartSeriesConfig(
                            "Undershoot Events",
                            undershootWastegatePoints,
                            undershootColor,
                            asPoints = true
                        )
                    )
                }
            }
        )
    }

    private fun showUnavailable() {
        updateSummary(
            title = getString(R.string.label_boost),
            subtitle = getString(R.string.message_no_data),
            primary = "Overshoot" to "0",
            secondary = "% In Target" to "0%",
            tertiary = "Overshoot" to "0",
            quaternary = "Undershoot" to "0"
        )
        renderPrimaryChart(emptyList())
        renderSecondaryChart(emptyList())
        renderTertiaryChart(emptyList())
        submitEvents(emptyList())
    }
}


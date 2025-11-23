package com.eculoganalysis.tool.ui.afr

import androidx.core.content.ContextCompat
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.SmoothingConfig
import com.eculoganalysis.tool.model.analysis.AfrEventType
import com.eculoganalysis.tool.ui.adapters.DisplayEvent
import com.eculoganalysis.tool.ui.base.BaseAnalysisFragment
import com.eculoganalysis.tool.ui.charts.ChartSeriesConfig
import com.eculoganalysis.tool.util.FormatUtils

class AfrAnalysisFragment : BaseAnalysisFragment() {
    override fun renderAnalysis(bundle: AnalysisBundle, smoothingConfig: SmoothingConfig) {
        val result = bundle.afr
        if (result == null) {
            showUnavailable()
            return
        }
        val summary = result.summary
        updateSummary(
            title = getString(R.string.label_afr),
            subtitle = getString(R.string.label_progress_afr),
            primary = "Avg Error" to FormatUtils.afr(summary.averageError),
            secondary = "% In Target" to FormatUtils.percent(summary.percentInTarget),
            tertiary = "Lean Events" to summary.leanCount.toString(),
            quaternary = "Rich Events" to summary.richCount.toString()
        )

        val context = requireContext()
        val targetColor = ContextCompat.getColor(context, android.R.color.holo_blue_dark)
        val measuredColor = ContextCompat.getColor(context, R.color.afr_yellow)
        val leanColor = ContextCompat.getColor(context, R.color.severity_mild)
        val richColor = ContextCompat.getColor(context, R.color.severity_severe)

        renderPrimaryChart(
            listOf(
                ChartSeriesConfig("Target", smoothSeries(result.targetSeries, smoothingConfig), targetColor),
                ChartSeriesConfig("Measured", smoothSeries(result.measuredSeries, smoothingConfig), measuredColor)
            )
        )
        renderSecondaryChart(
            listOf(
                ChartSeriesConfig("Error", smoothSeries(result.errorSeries, smoothingConfig), richColor)
            )
        )

        val leanEvents = result.events.filter { it.type == AfrEventType.Lean }
        val richEvents = result.events.filter { it.type == AfrEventType.Rich }
        val leanPoints = leanEvents.map { it.time to it.measured }
        val richPoints = richEvents.map { it.time to it.measured }

        renderTertiaryChart(
            buildList {
                add(ChartSeriesConfig("Measured AFR", smoothSeries(result.measuredSeries, smoothingConfig), measuredColor))
                if (leanPoints.isNotEmpty()) {
                    add(ChartSeriesConfig("Lean Events", leanPoints, leanColor, asPoints = true))
                }
                if (richPoints.isNotEmpty()) {
                    add(ChartSeriesConfig("Rich Events", richPoints, richColor, asPoints = true))
                }
            }
        )

        val events = result.events.map { event ->
            DisplayEvent(
                time = event.time,
                duration = event.duration,
                title = "${event.type.name} @ ${FormatUtils.seconds(event.time)}",
                subtitle = "Target ${FormatUtils.afr(event.target)} | Actual ${FormatUtils.afr(event.measured)}",
                details = "Error ${FormatUtils.afr(event.error)} • Throttle ${FormatUtils.percent(event.throttle)}"
            )
        }
        submitEvents(events)
    }

    private fun showUnavailable() {
        updateSummary(
            title = getString(R.string.label_afr),
            subtitle = getString(R.string.message_no_data),
            primary = "Avg Error" to "0",
            secondary = "% In Target" to "0%",
            tertiary = "Lean Events" to "0",
            quaternary = "Rich Events" to "0"
        )
        renderPrimaryChart(emptyList())
        renderSecondaryChart(emptyList())
        renderTertiaryChart(emptyList())
        submitEvents(emptyList())
    }
}


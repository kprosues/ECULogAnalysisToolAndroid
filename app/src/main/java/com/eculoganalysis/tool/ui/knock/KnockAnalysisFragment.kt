package com.eculoganalysis.tool.ui.knock

import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.SmoothingConfig
import com.eculoganalysis.tool.model.analysis.KnockSeverity
import com.eculoganalysis.tool.ui.adapters.DisplayEvent
import com.eculoganalysis.tool.ui.base.BaseAnalysisFragment
import com.eculoganalysis.tool.ui.charts.ChartSeriesConfig
import com.eculoganalysis.tool.util.FormatUtils
import kotlin.math.abs

class KnockAnalysisFragment : BaseAnalysisFragment() {
    override fun renderAnalysis(bundle: AnalysisBundle, smoothingConfig: SmoothingConfig) {
        val result = bundle.knock
        if (result == null) {
            showUnavailable()
            return
        }
        extraToggle().isVisible = false
        val summary = result.summary
        updateSummary(
            title = getString(R.string.label_knock),
            subtitle = getString(R.string.label_progress_knock),
            primary = "Total Events" to summary.totalEvents.toString(),
            secondary = "Severe Events" to summary.severeEvents.toString(),
            tertiary = "Max Knock" to FormatUtils.degrees(summary.maxKnock),
            quaternary = "% Time Knock" to FormatUtils.percent(summary.knockTimePercent)
        )

        val red = ContextCompat.getColor(requireContext(), R.color.severity_severe)
        val yellow = ContextCompat.getColor(requireContext(), R.color.severity_mild)
        val green = ContextCompat.getColor(requireContext(), R.color.boost_green)
        val blue = ContextCompat.getColor(requireContext(), android.R.color.holo_blue_light)
        val afrColor = ContextCompat.getColor(requireContext(), R.color.afr_yellow)

        val knockSeries = smoothSeries(result.knockSeries, smoothingConfig)
        val rpmSeries = smoothSeries(result.rpmSeries, smoothingConfig)
        val throttleSeries = smoothSeries(result.throttleSeries, smoothingConfig)
        val afrSeries = smoothSeries(result.afrSeries, smoothingConfig)

        val severePoints = result.events.filter { it.severity == KnockSeverity.Severe }
            .map { it.time to abs(it.knockRetard) }
        val mildPoints = result.events.filter { it.severity == KnockSeverity.Mild }
            .map { it.time to abs(it.knockRetard) }

        renderPrimaryChart(
            listOf(
                ChartSeriesConfig("Knock Retard", knockSeries, red),
                ChartSeriesConfig("Severe Events", severePoints, red, asPoints = true),
                ChartSeriesConfig("Mild Events", mildPoints, yellow, asPoints = true)
            )
        )
        renderSecondaryChart(
            listOf(
                ChartSeriesConfig("RPM", rpmSeries, green),
                ChartSeriesConfig("Throttle", throttleSeries, blue, useRightAxis = true)
            )
        )
        renderTertiaryChart(
            listOf(
                ChartSeriesConfig("AFR", afrSeries, afrColor),
                ChartSeriesConfig("Knock Events", severePoints, red, asPoints = true)
            )
        )

        val displayEvents = result.events.map { event ->
            DisplayEvent(
                time = event.time,
                duration = event.duration,
                title = "Time ${FormatUtils.seconds(event.time)} • ${event.severity.name}",
                subtitle = "Knock ${FormatUtils.degrees(abs(event.knockRetard))}",
                details = "RPM ${event.rpm.toInt()} | Throttle ${FormatUtils.percent(event.throttle)} | AFR ${FormatUtils.afr(event.afr)}"
            )
        }
        submitEvents(displayEvents)
    }

    private fun showUnavailable() {
        updateSummary(
            title = getString(R.string.label_knock),
            subtitle = getString(R.string.message_no_data),
            primary = "Total" to "0",
            secondary = "Severe" to "0",
            tertiary = "Max Knock" to "0°",
            quaternary = "% Time" to "0%"
        )
        renderPrimaryChart(emptyList())
        renderSecondaryChart(emptyList())
        renderTertiaryChart(emptyList())
        submitEvents(emptyList())
    }
}


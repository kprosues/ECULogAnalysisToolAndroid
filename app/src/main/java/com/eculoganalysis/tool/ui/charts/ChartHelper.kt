package com.eculoganalysis.tool.ui.charts

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.components.YAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.google.android.material.color.MaterialColors

data class ChartSeriesConfig(
    val label: String,
    val data: List<Pair<Double, Double>>,
    val color: Int,
    val asPoints: Boolean = false,
    val useRightAxis: Boolean = false
)

object ChartHelper {
    fun prepare(chart: LineChart, description: String? = null) {
        val surfaceColor = MaterialColors.getColor(
            chart,
            com.google.android.material.R.attr.colorSurface,
            Color.BLACK
        )
        val onSurfaceColor = MaterialColors.getColor(
            chart,
            com.google.android.material.R.attr.colorOnSurface,
            Color.WHITE
        )
        val gridColor = ColorUtils.setAlphaComponent(onSurfaceColor, (255 * 0.2f).toInt())
        chart.apply {
            setBackgroundColor(surfaceColor)
            setNoDataText("No data")
            setNoDataTextColor(onSurfaceColor)
            setPinchZoom(false)
            setScaleXEnabled(true)
            setScaleYEnabled(false)
            setTouchEnabled(true)
            isHighlightPerTapEnabled = true
            isHighlightPerDragEnabled = true
            setExtraTopOffset(12f)
            setExtraBottomOffset(16f)
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.textColor = onSurfaceColor
            xAxis.gridColor = gridColor
            xAxis.axisLineColor = onSurfaceColor
            xAxis.setAvoidFirstLastClipping(true)
            axisLeft.textColor = onSurfaceColor
            axisLeft.gridColor = gridColor
            axisLeft.axisLineColor = onSurfaceColor
            axisRight.isEnabled = true
            axisRight.textColor = onSurfaceColor
            axisRight.gridColor = Color.TRANSPARENT
            axisRight.axisLineColor = onSurfaceColor
            legend.form = Legend.LegendForm.LINE
            legend.textColor = onSurfaceColor
            this.description.text = description ?: ""
            this.description.textColor = onSurfaceColor
            val markerView = ChartMarkerView(context)
            markerView.chartView = this
            marker = markerView
        }
    }

    fun plot(chart: LineChart, series: List<ChartSeriesConfig>) {
        if (series.isEmpty()) {
            chart.data = null
            chart.invalidate()
            return
        }
        val hasRightAxisData = series.any { it.useRightAxis }
        val dataSets = series.map { config ->
            val entries = config.data.map { Entry(it.first.toFloat(), it.second.toFloat()) }
            LineDataSet(entries, config.label).apply {
                color = config.color
                setCircleColor(config.color)
                setDrawCircles(config.asPoints)
                setDrawValues(false)
                lineWidth = if (config.asPoints) 0f else 2f
                mode = LineDataSet.Mode.LINEAR
                setDrawHorizontalHighlightIndicator(false)
                setDrawVerticalHighlightIndicator(true)
                highLightColor = ColorUtils.setAlphaComponent(config.color, 200)
                highlightLineWidth = 1.25f
                if (config.asPoints) {
                    setDrawCircleHole(false)
                    circleRadius = 4f
                }
                axisDependency = if (config.useRightAxis) YAxis.AxisDependency.RIGHT else YAxis.AxisDependency.LEFT
            }
        }
        chart.data = LineData(dataSets)
        if (hasRightAxisData) {
            chart.axisRight.axisMinimum = 0f
            chart.axisRight.axisMaximum = 100f
            chart.axisRight.setLabelCount(6, true)
        }
        chart.invalidate()
    }

    fun zoomToRange(chart: LineChart, start: Double, end: Double) {
        val range = (end - start).coerceAtLeast(0.1)
        val center = (start + end) / 2
        chart.setVisibleXRange(range.toFloat(), range.toFloat())
        chart.moveViewToX((center - range / 2).toFloat())
    }

    fun resetZoom(chart: LineChart) {
        chart.fitScreen()
    }
}


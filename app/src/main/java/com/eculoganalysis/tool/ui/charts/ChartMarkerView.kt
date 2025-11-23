package com.eculoganalysis.tool.ui.charts

import android.content.Context
import android.widget.TextView
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.util.FormatUtils
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.utils.MPPointF

class ChartMarkerView(context: Context) : MarkerView(context, R.layout.chart_marker_view) {

    private val timeView: TextView = findViewById(R.id.markerTime)
    private val valueView: TextView = findViewById(R.id.markerValue)

    override fun refreshContent(e: Entry?, highlight: Highlight?) {
        if (e == null) return
        timeView.text = context.getString(R.string.marker_time, FormatUtils.seconds(e.x.toDouble()))
        val label = highlight?.let { chartView?.data?.getDataSetByIndex(it.dataSetIndex)?.label }.orEmpty()
        val formattedValue = FormatUtils.generic(e.y.toDouble())
        valueView.text = if (label.isNotBlank()) {
            context.getString(R.string.marker_value_labelled, label, formattedValue)
        } else {
            context.getString(R.string.marker_value_simple, formattedValue)
        }
        super.refreshContent(e, highlight)
    }

    override fun getOffset(): MPPointF = MPPointF(-(width / 2f), -height.toFloat() - 12f)
}


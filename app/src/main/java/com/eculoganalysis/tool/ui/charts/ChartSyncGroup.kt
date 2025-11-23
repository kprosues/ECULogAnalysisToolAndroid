package com.eculoganalysis.tool.ui.charts

import android.graphics.Matrix
import android.view.MotionEvent
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.listener.ChartTouchListener.ChartGesture
import com.github.mikephil.charting.listener.OnChartGestureListener

class ChartSyncGroup(private val charts: List<LineChart>) {

    private var isSyncing = false
    private val listeners = charts.associateWith { ChartGestureSyncListener(it) }

    init {
        charts.forEach { chart ->
            chart.onChartGestureListener = listeners.getValue(chart)
        }
    }

    fun zoomToRange(start: Double, end: Double) {
        executeWithoutFeedback {
            charts.forEach { ChartHelper.zoomToRange(it, start, end) }
        }
    }

    fun resetAll() {
        executeWithoutFeedback {
            charts.forEach { ChartHelper.resetZoom(it) }
        }
    }

    fun dispose() {
        charts.forEach { it.onChartGestureListener = null }
    }

    private fun propagateFrom(source: LineChart) {
        if (isSyncing) return
        val matrix = Matrix(source.viewPortHandler.matrixTouch)
        executeWithoutFeedback {
            charts.forEach { target ->
                if (target == source) return@forEach
                target.viewPortHandler.matrixTouch.set(matrix)
                target.viewPortHandler.refresh(target.viewPortHandler.matrixTouch, target, true)
            }
        }
    }

    private inline fun executeWithoutFeedback(block: () -> Unit) {
        if (isSyncing) return
        isSyncing = true
        try {
            block()
        } finally {
            isSyncing = false
        }
    }

    private inner class ChartGestureSyncListener(
        private val chart: LineChart
    ) : OnChartGestureListener {
        override fun onChartScale(me: MotionEvent?, scaleX: Float, scaleY: Float) {
            propagateFrom(chart)
        }

        override fun onChartTranslate(me: MotionEvent?, dX: Float, dY: Float) {
            propagateFrom(chart)
        }

        override fun onChartDoubleTapped(me: MotionEvent?) {
            propagateFrom(chart)
        }

        override fun onChartGestureEnd(me: MotionEvent?, lastPerformedGesture: ChartGesture?) {
            propagateFrom(chart)
        }

        override fun onChartGestureStart(me: MotionEvent?, lastPerformedGesture: ChartGesture?) = Unit
        override fun onChartLongPressed(me: MotionEvent?) = Unit
        override fun onChartSingleTapped(me: MotionEvent?) = Unit
        override fun onChartFling(me1: MotionEvent?, me2: MotionEvent?, velocityX: Float, velocityY: Float) = Unit
    }
}



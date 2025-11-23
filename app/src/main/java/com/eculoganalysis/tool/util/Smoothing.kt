package com.eculoganalysis.tool.util

object Smoothing {
    fun apply(
        series: List<Pair<Double, Double>>,
        windowSize: Int,
        enabled: Boolean
    ): List<Pair<Double, Double>> {
        if (!enabled || windowSize <= 1) return series
        val result = mutableListOf<Pair<Double, Double>>()
        val halfWindow = windowSize / 2
        series.forEachIndexed { index, point ->
            val slice = series.subList(
                (index - halfWindow).coerceAtLeast(0),
                (index + halfWindow + 1).coerceAtMost(series.size)
            )
            val avg = slice.map { it.second }.average()
            result += point.copy(second = avg)
        }
        return result
    }
}


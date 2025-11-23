package com.eculoganalysis.tool.model.analysis

data class FuelTrimAnalysisResult(
    val summary: FuelTrimSummary,
    val events: List<FuelTrimEvent>,
    val series: List<Pair<Double, Double>>,
    val upperLimitSeries: List<Pair<Double, Double>>,
    val lowerLimitSeries: List<Pair<Double, Double>>,
    val rpmSeries: List<Pair<Double, Double>>,
    val throttleSeries: List<Pair<Double, Double>>,
    val afrSeries: List<Pair<Double, Double>>
)

data class FuelTrimSummary(
    val averageTrim: Double,
    val maxPositive: Double,
    val maxNegative: Double,
    val percentInRange: Double,
    val positiveCount: Int,
    val negativeCount: Int
)

enum class FuelTrimEventType { Positive, Negative }

data class FuelTrimEvent(
    val time: Double,
    val duration: Double,
    val trim: Double,
    val rpm: Double,
    val throttle: Double,
    val load: Double,
    val afr: Double?,
    val type: FuelTrimEventType
)


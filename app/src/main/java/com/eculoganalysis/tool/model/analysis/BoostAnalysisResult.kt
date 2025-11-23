package com.eculoganalysis.tool.model.analysis

data class BoostAnalysisResult(
    val summary: BoostSummary,
    val events: List<BoostEvent>,
    val targetSeries: List<Pair<Double, Double>>,
    val actualSeries: List<Pair<Double, Double>>,
    val errorSeries: List<Pair<Double, Double>>,
    val wastegateSeries: List<Pair<Double, Double>>,
    val throttleSeries: List<Pair<Double, Double>>
)

data class BoostSummary(
    val maxOvershoot: Double,
    val percentInTarget: Double,
    val overshootCount: Int,
    val undershootCount: Int
)

enum class BoostEventType { Overshoot, Undershoot, Normal }

data class BoostEvent(
    val time: Double,
    val duration: Double,
    val target: Double,
    val actual: Double,
    val error: Double,
    val errorPercent: Double,
    val wastegate: Double?,
    val throttle: Double,
    val type: BoostEventType
)


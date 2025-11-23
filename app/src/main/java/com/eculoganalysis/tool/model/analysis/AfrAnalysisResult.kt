package com.eculoganalysis.tool.model.analysis

data class AfrAnalysisResult(
    val summary: AfrSummary,
    val events: List<AfrEvent>,
    val targetSeries: List<Pair<Double, Double>>,
    val measuredSeries: List<Pair<Double, Double>>,
    val errorSeries: List<Pair<Double, Double>>
)

data class AfrSummary(
    val averageError: Double,
    val maxLean: Double,
    val maxRich: Double,
    val percentInTarget: Double,
    val leanCount: Int,
    val richCount: Int
)

enum class AfrEventType { Lean, Rich, Target }

data class AfrEvent(
    val time: Double,
    val duration: Double,
    val target: Double,
    val measured: Double,
    val error: Double,
    val throttle: Double,
    val type: AfrEventType
)


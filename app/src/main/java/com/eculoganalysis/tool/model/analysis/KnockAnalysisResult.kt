package com.eculoganalysis.tool.model.analysis

data class KnockAnalysisResult(
    val summary: KnockSummary,
    val events: List<KnockEvent>,
    val knockSeries: List<Pair<Double, Double>>,
    val rpmSeries: List<Pair<Double, Double>>,
    val throttleSeries: List<Pair<Double, Double>>,
    val afrSeries: List<Pair<Double, Double>>
)

data class KnockSummary(
    val totalEvents: Int,
    val severeEvents: Int,
    val maxKnock: Double,
    val knockTimePercent: Double
)

data class KnockEvent(
    val time: Double,
    val duration: Double,
    val knockRetard: Double,
    val rpm: Double,
    val throttle: Double,
    val load: Double,
    val afr: Double,
    val severity: KnockSeverity
)

enum class KnockSeverity { Mild, Severe }


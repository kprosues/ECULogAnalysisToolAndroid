package com.eculoganalysis.tool.model

import com.eculoganalysis.tool.model.analysis.AfrAnalysisResult
import com.eculoganalysis.tool.model.analysis.BoostAnalysisResult
import com.eculoganalysis.tool.model.analysis.FuelTrimAnalysisResult
import com.eculoganalysis.tool.model.analysis.KnockAnalysisResult

data class AnalysisBundle(
    val processedLog: ProcessedLog,
    val knock: KnockAnalysisResult?,
    val boost: BoostAnalysisResult?,
    val afr: AfrAnalysisResult?,
    val shortTermFuelTrim: FuelTrimAnalysisResult?,
    val longTermFuelTrim: FuelTrimAnalysisResult?
)


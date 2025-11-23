package com.eculoganalysis.tool.ui.fueltrim

import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.analysis.FuelTrimAnalysisResult

class LongTermFuelTrimFragment : BaseFuelTrimFragment() {
    override val titleRes: Int = R.string.label_long_term_fuel_trim
    override val thresholdLabel: String = "±5% range"

    override fun provideResult(bundle: AnalysisBundle): FuelTrimAnalysisResult? =
        bundle.longTermFuelTrim
}


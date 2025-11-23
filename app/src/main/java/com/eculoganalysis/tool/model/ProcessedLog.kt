package com.eculoganalysis.tool.model

data class ProcessedLog(
    val columns: List<String>,
    val rows: List<LogRow>
) {
    val timeRange: ClosedFloatingPointRange<Double> =
        if (rows.isEmpty()) 0.0..0.0 else rows.first().time..rows.last().time
}


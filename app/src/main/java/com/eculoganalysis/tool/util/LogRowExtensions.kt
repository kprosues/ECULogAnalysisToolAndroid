package com.eculoganalysis.tool.util

import com.eculoganalysis.tool.model.LogRow

fun LogRow.value(column: String?): Double =
    if (column == null) 0.0 else values[column] ?: 0.0


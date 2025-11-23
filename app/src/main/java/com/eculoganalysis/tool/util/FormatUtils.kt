package com.eculoganalysis.tool.util

import java.util.Locale

const val AFR_PER_LAMBDA = 14.7

fun lambdaToAfr(value: Double): Double = value * AFR_PER_LAMBDA

object FormatUtils {
    private val locale = Locale.US

    fun seconds(value: Double): String = String.format(locale, "%.2fs", value)

    fun percent(value: Double): String = String.format(locale, "%.2f%%", value)

    fun degrees(value: Double): String = String.format(locale, "%.2f°", value)

    fun pressure(value: Double): String = String.format(locale, "%.1f kPa", value)

    fun afr(value: Double): String = String.format(locale, "%.2f AFR", value)

    fun generic(value: Double): String = String.format(locale, "%.2f", value)

    fun fileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024 && unitIndex < units.lastIndex) {
            value /= 1024
            unitIndex++
        }
        val pattern = if (unitIndex == 0) "%.0f %s" else "%.1f %s"
        return String.format(locale, pattern, value, units[unitIndex])
    }
}


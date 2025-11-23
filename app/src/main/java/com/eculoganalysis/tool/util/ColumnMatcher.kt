package com.eculoganalysis.tool.util

object ColumnMatcher {
    private val cleanupRegex = "[^a-z0-9]".toRegex()

    fun match(columns: List<String>, candidates: List<String>, keywords: List<String> = emptyList()): String? {
        val normalizedColumns = columns.associateBy { normalize(it) }
        candidates.forEach { candidate ->
            normalizedColumns[normalize(candidate)]?.let { return it }
        }
        if (keywords.isNotEmpty()) {
            val normalizedKeywords = keywords.map { normalize(it) }
            columns.forEach { column ->
                val normalized = normalize(column)
                if (normalizedKeywords.all { normalized.contains(it) }) {
                    return column
                }
            }
        }
        return null
    }

    fun normalize(value: String): String =
        value.lowercase().replace(cleanupRegex, "")
}


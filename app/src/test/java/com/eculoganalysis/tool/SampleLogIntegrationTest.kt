package com.eculoganalysis.tool

import com.eculoganalysis.tool.analysis.AfrAnalyzer
import com.eculoganalysis.tool.analysis.BoostControlAnalyzer
import com.eculoganalysis.tool.analysis.FuelTrimAnalyzer
import com.eculoganalysis.tool.analysis.KnockDetector
import com.eculoganalysis.tool.model.LogRow
import com.eculoganalysis.tool.model.ProcessedLog
import com.eculoganalysis.tool.util.ColumnMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.BufferedReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class SampleLogIntegrationTest {

    private val processedLog: ProcessedLog by lazy { loadSampleLog() }
    private val knockDetector = KnockDetector()
    private val boostAnalyzer = BoostControlAnalyzer()
    private val afrAnalyzer = AfrAnalyzer()
    private val stftAnalyzer = FuelTrimAnalyzer(
        columnCandidates = listOf("Fuel Trim - Short Term (%)", "Fuel Trim - Short Term", "STFT"),
        abnormalThreshold = 10.0
    )
    private val ltftAnalyzer = FuelTrimAnalyzer(
        columnCandidates = listOf("Fuel Trim - Long Term (%)", "Fuel Trim - Long Term", "LTFT"),
        abnormalThreshold = 5.0
    )

    @Test
    fun knockSummaryMatchesSampleSnapshot() {
        val result = knockDetector.analyze(processedLog)
        assertNotNull("Knock analysis should produce a result for the sample log", result)
        val summary = result!!.summary
        assertEquals(1, summary.totalEvents)
        assertEquals(0, summary.severeEvents)
        assertDoubleEquals(4.0, summary.maxKnock)
        assertDoubleEquals(0.18686594780833424, summary.knockTimePercent)
    }

    @Test
    fun boostSummaryMatchesSampleSnapshot() {
        val result = boostAnalyzer.analyze(processedLog)
        assertNotNull("Boost analysis should produce a result for the sample log", result)
        val summary = result!!.summary
        assertDoubleEquals(40.1, summary.maxOvershoot)
        assertDoubleEquals(27.28297632468997, summary.percentInTarget)
        assertEquals(9, summary.overshootCount)
        assertEquals(50, summary.undershootCount)
    }

    @Test
    fun afrSummaryMatchesSampleSnapshot() {
        val result = afrAnalyzer.analyze(processedLog)
        assertNotNull("AFR analysis should produce a result for the sample log", result)
        val summary = result!!.summary
        assertDoubleEquals(0.5691396226415097, summary.averageError)
        assertDoubleEquals(8.7465, summary.maxLean, delta = 1e-12)
        assertDoubleEquals(-3.1016999999999992, summary.maxRich)
        assertDoubleEquals(28.401191658391262, summary.percentInTarget)
        assertEquals(193, summary.leanCount)
        assertEquals(27, summary.richCount)
    }

    @Test
    fun stftSummaryMatchesSampleSnapshot() {
        val result = stftAnalyzer.analyze(processedLog)
        assertNotNull("Short term fuel trim analysis should produce a result for the sample log", result)
        val summary = result!!.summary
        assertDoubleEquals(-2.1597213410462195, summary.averageTrim)
        assertDoubleEquals(19.53, summary.maxPositive)
        assertDoubleEquals(-21.09, summary.maxNegative)
        assertDoubleEquals(86.10437270635069, summary.percentInRange)
        assertEquals(63, summary.positiveCount)
        assertEquals(278, summary.negativeCount)
    }

    @Test
    fun ltftSummaryMatchesSampleSnapshot() {
        val result = ltftAnalyzer.analyze(processedLog)
        assertNotNull("Long term fuel trim analysis should produce a result for the sample log", result)
        val summary = result!!.summary
        assertDoubleEquals(-0.45113516203270754, summary.averageTrim)
        assertDoubleEquals(0.78, summary.maxPositive)
        assertDoubleEquals(-3.91, summary.maxNegative)
        assertDoubleEquals(100.0, summary.percentInRange)
        assertEquals(0, summary.positiveCount)
        assertEquals(0, summary.negativeCount)
    }

    companion object {
        private const val SAMPLE_FILE_NAME = "tuner_log_25-11-16_1653_pulls and cruise v7.csv"

        private fun loadSampleLog(): ProcessedLog {
            val path = resolveSamplePath()
            Files.newBufferedReader(path, StandardCharsets.UTF_8).use { reader ->
                val header = reader.readNextDataLine()
                    ?: error("Sample log is empty: $SAMPLE_FILE_NAME")
                val columns = header.parseCsvLine()
                require(columns.isNotEmpty()) { "Sample log header has no columns" }
                val timeColumn = ColumnMatcher.match(
                    columns,
                    listOf("Time (s)", "Time", "Seconds")
                ) ?: columns.first()
                val rows = mutableListOf<LogRow>()
                var index = 0
                while (true) {
                    val raw = reader.readLine() ?: break
                    val line = raw.trimEnd('\r')
                    if (line.isBlank()) continue
                    val values = line.parseCsvLine()
                    if (values.size != columns.size) continue
                    val valueMap = buildMap {
                        columns.forEachIndexed { columnIndex, column ->
                            put(column, values[columnIndex].toDoubleOrNull() ?: 0.0)
                        }
                    }
                    val time = valueMap[timeColumn] ?: index.toDouble()
                    rows += LogRow(time, valueMap)
                    index++
                }
                return ProcessedLog(columns, rows.sortedBy { it.time })
            }
        }

        private fun resolveSamplePath(): Path {
            val cwd = Paths.get("").toAbsolutePath()
            val candidates = listOf(
                cwd.resolve("sample_data").resolve(SAMPLE_FILE_NAME),
                cwd.resolve("..").resolve("sample_data").resolve(SAMPLE_FILE_NAME)
            )
            return candidates.firstOrNull { Files.exists(it) }
                ?: error("Unable to locate sample data file $SAMPLE_FILE_NAME in $cwd")
        }

        private fun BufferedReader.readNextDataLine(): String? {
            while (true) {
                val raw = readLine() ?: return null
                val trimmed = raw.trimEnd('\r')
                if (trimmed.isNotBlank()) {
                    return trimmed.removePrefix("\uFEFF")
                }
            }
        }

        private fun String.parseCsvLine(): List<String> {
            if (isEmpty()) return emptyList()
            val result = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var index = 0
            while (index < length) {
                val char = this[index]
                when {
                    char == '"' -> {
                        if (inQuotes && index + 1 < length && this[index + 1] == '"') {
                            current.append('"')
                            index++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }

                    char == ',' && !inQuotes -> {
                        result += current.toString().trim()
                        current.clear()
                    }

                    else -> current.append(char)
                }
                index++
            }
            result += current.toString().trim()
            return result
        }
    }

    private fun assertDoubleEquals(expected: Double, actual: Double, delta: Double = 1e-9) {
        assertEquals(expected, actual, delta)
    }
}


package com.eculoganalysis.tool.data

import android.content.ContentResolver
import android.net.Uri
import com.eculoganalysis.tool.model.LogRow
import com.eculoganalysis.tool.model.ProcessedLog
import com.eculoganalysis.tool.util.ColumnMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader

class DataProcessor(
    private val contentResolver: ContentResolver
) {

    suspend fun parseCsv(
        uri: Uri,
        onProgress: (percent: Int, message: String) -> Unit
    ): ProcessedLog = withContext(Dispatchers.IO) {
        val descriptor = contentResolver.openFileDescriptor(uri, "r") ?: error("Unable to open log file")
        descriptor.use { fd ->
            val fileSize = fd.statSize
            FileInputStream(fd.fileDescriptor).use { fis ->
                val progressTracker = ParseProgressTracker(fileSize, onProgress)
                val input: InputStream = if (fileSize > 0) {
                    ProgressCountingInputStream(fis) { bytesRead ->
                        progressTracker.onBytesRead(bytesRead)
                    }
                } else {
                    fis
                }
                InputStreamReader(input, Charsets.UTF_8).buffered().use { reader ->
                    parse(reader, progressTracker, onProgress)
                }
            }
        }
    }

    private fun parse(
        reader: BufferedReader,
        progressTracker: ParseProgressTracker,
        onProgress: (percent: Int, message: String) -> Unit
    ): ProcessedLog {
        val headerLine = reader.readNextDataLine() ?: return ProcessedLog(emptyList(), emptyList())
        val columns = headerLine.parseCsvLine()
        if (columns.isEmpty()) return ProcessedLog(emptyList(), emptyList())
        val normalizedTimeCandidates = listOf(
            "Time",
            "Time (s)",
            "Time (sec)",
            "Seconds",
            "Timestamp"
        )
        val timeColumn = ColumnMatcher.match(columns, normalizedTimeCandidates) ?: columns.first()
        val rows = mutableListOf<LogRow>()
        var dataRowIndex = 0
        while (true) {
            val rawLine = reader.readLine() ?: break
            val sanitizedLine = rawLine.trimEnd('\r')
            if (sanitizedLine.isBlank()) continue
            val values = sanitizedLine.parseCsvLine()
            if (values.size != columns.size) continue
            val rowMap = buildMap {
                columns.forEachIndexed { colIndex, column ->
                    val value = values[colIndex].trim()
                    put(column, value.toDoubleOrNull() ?: 0.0)
                }
            }
            val time = rowMap[timeColumn] ?: dataRowIndex.toDouble()
            rows += LogRow(time = time, values = rowMap)
            dataRowIndex++
            if (dataRowIndex % 200 == 0) {
                progressTracker.onRowProcessed(dataRowIndex)
            }
        }
        onProgress(40, "CSV parsed")
        return ProcessedLog(columns, rows.sortedBy { it.time })
    }

    private fun BufferedReader.readNextDataLine(): String? {
        while (true) {
            val raw = readLine() ?: return null
            val line = raw.trimEnd('\r')
            if (line.isNotBlank()) {
                return line.removePrefix("\uFEFF")
            }
        }
    }

    private fun String.parseCsvLine(): List<String> {
        if (isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < length) {
            val char = this[i]
            when {
                char == '"' -> {
                    if (inQuotes && i + 1 < length && this[i + 1] == '"') {
                        current.append('"')
                        i++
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
            i++
        }
        result += current.toString().trim()
        return result
    }

    private class ParseProgressTracker(
        private val totalBytes: Long,
        private val onProgress: (percent: Int, message: String) -> Unit
    ) {
        private var lastReported = 10

        fun onBytesRead(bytesRead: Long) {
            if (totalBytes <= 0) return
            val percent = (((bytesRead.toDouble() / totalBytes).coerceAtMost(1.0)) * 30 + 10).toInt()
            report(percent)
        }

        fun onRowProcessed(rows: Int) {
            if (totalBytes > 0) return
            val percent = 10 + (rows / 200)
            report(percent)
        }

        private fun report(percent: Int) {
            val clamped = percent.coerceAtMost(40)
            if (clamped > lastReported) {
                lastReported = clamped
                onProgress(clamped, "Parsing CSV file…")
            }
        }
    }

    private class ProgressCountingInputStream(
        private val delegate: InputStream,
        private val onBytesRead: (Long) -> Unit
    ) : InputStream() {
        private var totalRead = 0L

        override fun read(): Int {
            val value = delegate.read()
            if (value != -1) {
                totalRead++
                onBytesRead(totalRead)
            }
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = delegate.read(b, off, len)
            if (count > 0) {
                totalRead += count
                onBytesRead(totalRead)
            }
            return count
        }

        override fun skip(n: Long): Long {
            val skipped = delegate.skip(n)
            if (skipped > 0) {
                totalRead += skipped
                onBytesRead(totalRead)
            }
            return skipped
        }

        override fun available(): Int = delegate.available()
        override fun close() = delegate.close()
        override fun mark(readlimit: Int) = delegate.mark(readlimit)
        override fun reset() = delegate.reset()
        override fun markSupported(): Boolean = delegate.markSupported()
    }
}


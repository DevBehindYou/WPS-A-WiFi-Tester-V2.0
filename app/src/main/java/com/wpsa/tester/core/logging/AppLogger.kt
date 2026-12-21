package com.wpsa.tester.core.logging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class LogLevel {
    DEBUG, INFO, WARN, ERROR
}

data class LogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: Long,
    val component: String,
    val operation: String,
    val result: String,
    val durationMs: Long? = null,
    val level: LogLevel = LogLevel.INFO,
    val error: String? = null
) {
    val formattedTime: String
        get() = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestamp))
}

@Singleton
class AppLogger @Inject constructor() {
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    companion object {
        private const val MAX_LOG_ENTRIES = 500
    }

    @Volatile
    var verbose = false

    fun log(
        component: String,
        operation: String,
        result: String,
        durationMs: Long? = null,
        level: LogLevel = LogLevel.INFO,
        error: String? = null
    ) {
        if (level == LogLevel.DEBUG && !verbose) return
        val sanitizedResult = redactSensitiveInfo(result)
        val entry = LogEntry(
            timestamp = System.currentTimeMillis(),
            component = component,
            operation = operation,
            result = sanitizedResult,
            durationMs = durationMs,
            level = level,
            error = error?.let { "Operation failed" }
        )
        _logs.update { list ->
            val updated = list + entry
            if (updated.size > MAX_LOG_ENTRIES) {
                updated.takeLast(MAX_LOG_ENTRIES)
            } else {
                updated
            }
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun exportLogsText(entries: List<LogEntry> = logs.value): String {
        return entries.joinToString("\n") { entry ->
            val dur = entry.durationMs?.let { " (${it}ms)" } ?: ""
            "[${entry.formattedTime}] [${entry.level.name}] [${entry.component}:${entry.operation}] ${entry.result}$dur"
        }
    }

    private fun redactSensitiveInfo(input: String): String {
        // Redact potential 8-digit PINs
        return input
            .replace(Regex("""(?i)\b(?:psk|password|pin|ssid)\s*[:=].*"""), "[REDACTED]")
            .replace(Regex("""(?i)(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}"""), "[ADDRESS]")
            .replace(Regex("""(?<!\d)(?:\d{8}|\d{4})(?!\d)"""), "[REDACTED_PIN]")
    }
}

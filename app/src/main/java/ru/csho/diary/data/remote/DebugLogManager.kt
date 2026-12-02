package ru.csho.diary.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Одна запись локальной диагностики (не сетевой запрос, а результат
 * вычислений: даты периода, количество оценок, что отсеялось и почему).
 */
data class DebugLogEntry(
    val id: Long,
    val timestamp: Long,
    val tag: String,
    val message: String,
) {
    fun asText(): String = buildString {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
        appendLine("[$time] $tag")
        appendLine(message)
    }
}

/**
 * In-memory журнал локальных вычислений для скрытого Debug Screen.
 *
 * Пишем сюда то, что раньше уходило только в Logcat: границы периода,
 * количество оценок от сервера, результат локальной фильтрации по датам,
 * нераспознанные даты. Журнал живёт до перезапуска процесса и не пишется
 * на диск. Чувствительные данные (apikey/guid/sid) сюда не передаём.
 */
object DebugLogManager {
    private const val LIMIT = 300

    private val counter = AtomicLong(1)
    private val _events = MutableStateFlow<List<DebugLogEntry>>(emptyList())
    val events = _events.asStateFlow()

    fun log(tag: String, message: String) {
        if (message.isBlank()) return
        val entry = DebugLogEntry(
            id = counter.getAndIncrement(),
            timestamp = System.currentTimeMillis(),
            tag = tag,
            message = message,
        )
        _events.value = (listOf(entry) + _events.value).take(LIMIT)
    }

    fun clear() {
        _events.value = emptyList()
    }

    /**
     * Итог локальной фильтрации оценок по границам периода.
     *
     * `dropped` и `unparsed` — уже готовые строки вида
     * `09.11.2026 = 4 (Алгебра)`.
     */
    fun logGradesFilter(
        periodLabel: String,
        from: String,
        to: String,
        received: Int,
        kept: Int,
        dropped: List<String>,
        unparsed: List<String>,
    ) {
        val title = if (periodLabel.isBlank()) "весь год" else periodLabel
        val text = buildString {
            appendLine("Период: $title ($from..$to)")
            appendLine("До фильтра: $received, после: $kept, отсеяно: ${dropped.size}")
            if (dropped.isNotEmpty()) {
                appendLine("Отсеяно:")
                dropped.take(40).forEach { appendLine("  $it") }
                if (dropped.size > 40) appendLine("  ... и ещё ${dropped.size - 40}")
            }
            if (unparsed.isNotEmpty()) {
                appendLine("Нераспознанные даты (оставлены в периоде):")
                unparsed.take(40).forEach { appendLine("  $it") }
            }
        }
        log("Оценки/фильтр", text.trimEnd())
    }

    fun asText(): String = _events.value.joinToString(separator = "\n\n") { it.asText() }
}

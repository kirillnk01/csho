package ru.csho.diary.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/**
 * Одна запись сетевого журнала. Хранится только в памяти и только в
 * замаскированном виде: реальные apikey/guid/sid/пароли сюда не попадают.
 */
data class NetworkLog(
    val id: Long,
    val timestamp: Long,
    val method: String,
    val url: String,
    val requestBody: String,
    val responseCode: Int,
    val responseBody: String,
    val durationMs: Long,
) {
    val ok: Boolean get() = responseCode in 200..299

    /** Удобное представление для копирования в буфер обмена. */
    fun asText(): String = buildString {
        appendLine("$method $url")
        appendLine("Время: $timestamp, статус: ${if (responseCode == 0) "ERR" else responseCode}, ${durationMs} мс")
        appendLine("Запрос:")
        appendLine(requestBody.ifBlank { "<пусто>" })
        appendLine("Ответ:")
        appendLine(responseBody.ifBlank { "<пусто>" })
    }
}

/**
 * Потокобезопасный in-memory журнал последних запросов. Живёт до перезапуска
 * процесса; на диск ничего не пишется.
 */
object NetworkLogStore {
    private const val LIMIT = 80
    private val counter = AtomicLong(1)
    private val _logs = MutableStateFlow<List<NetworkLog>>(emptyList())
    val logs = _logs.asStateFlow()

    fun record(
        method: String,
        url: String,
        requestBody: String,
        responseCode: Int,
        responseBody: String,
        durationMs: Long,
    ) {
        val entry = NetworkLog(
            id = counter.getAndIncrement(),
            timestamp = System.currentTimeMillis(),
            method = method,
            url = maskSensitiveData(url),
            requestBody = maskSensitiveData(requestBody),
            responseCode = responseCode,
            responseBody = maskSensitiveData(responseBody),
            durationMs = durationMs,
        )
        _logs.value = (listOf(entry) + _logs.value).take(LIMIT)
    }

    fun clear() {
        _logs.value = emptyList()
    }

    /** Готовый текст всего журнала для кнопки «Скопировать всё». */
    fun asText(): String = _logs.value.joinToString(separator = "\n\n") { it.asText() }
}

/**
 * Перехватчик, который складывает запрос/ответ в [NetworkLogStore].
 *
 * Тело читается через `peekBody`, поэтому основной запрос не ломается.
 * Перед сохранением все чувствительные поля прогоняются через
 * [maskSensitiveData].
 */
class NetworkLoggingInterceptor : Interceptor {

    companion object {
        /** Ограничение на чтение тела ответа для журнала: защищает память. */
        private const val MAX_LOGGED_BODY_BYTES = 64L * 1024L
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val started = System.currentTimeMillis()
        val request = chain.request()
        val requestBody = readRequestBody(request)
        return try {
            val response = chain.proceed(request)
            val duration = System.currentTimeMillis() - started
            val responseBody = runCatching {
                // peekBody не расходует поток: тело остаётся доступным
                // Retrofit/конвертеру. Читаем не больше 64 КБ, чтобы не
                // держать в памяти и журнале большие ответы целиком.
                response.peekBody(MAX_LOGGED_BODY_BYTES).string()
            }.getOrDefault("")
            NetworkLogStore.record(
                method = request.method,
                url = request.url.toString(),
                requestBody = requestBody,
                responseCode = response.code,
                responseBody = responseBody,
                durationMs = duration,
            )
            response
        } catch (error: IOException) {
            NetworkLogStore.record(
                method = request.method,
                url = request.url.toString(),
                requestBody = requestBody,
                responseCode = 0,
                responseBody = "Ошибка сети: ${error.message.orEmpty()}",
                durationMs = System.currentTimeMillis() - started,
            )
            throw error
        }
    }

    private fun readRequestBody(request: okhttp3.Request): String = runCatching {
        val body = request.body ?: return@runCatching ""
        if (body.isDuplex() || body.isOneShot()) return@runCatching "<тело недоступно>"
        Buffer().use { buffer ->
            body.writeTo(buffer)
            buffer.readUtf8()
        }
    }.getOrDefault("")
}

/** Поля, значения которых нельзя показывать в журнале. */
private val sensitiveKeys = listOf(
    "apikey",
    "api_key",
    "api-key",
    "guid",
    "sid",
    "sessionid",
    "session_id",
    "password",
    "passwd",
    "pwd",
    "token",
    "access_token",
    "refresh_token",
    "authorization",
)

private val keysPattern = sensitiveKeys.joinToString("|") { Regex.escape(it) }

private val jsonStringRegex = Regex(
    "\"($keysPattern)\"\\s*:\\s*\"([^\"]*)\"",
    RegexOption.IGNORE_CASE,
)

private val jsonScalarRegex = Regex(
    "\"($keysPattern)\"\\s*:\\s*([^,}\\]\\s\"]+)",
    RegexOption.IGNORE_CASE,
)

private val queryRegex = Regex(
    "(?i)($keysPattern)=([^&\\s\"<>]+)",
)

private val bearerRegex = Regex(
    "(?i)(authorization\\s*:\\s*bearer\\s+)([^\\s,}]+)",
)

/**
 * Маскирует значения полей `apikey`, `guid`, `sid`, `password` (а также
 * токенов) в JSON, query-строке и заголовке Authorization.
 *
 * Значения заменяются полностью на `***` — без сохранения префиксов.
 */
fun maskSensitiveData(source: String): String {
    if (source.isBlank()) return source
    var result = source

    result = jsonStringRegex.replace(result) { match ->
        "\"${match.groupValues[1]}\": \"${maskValue(match.groupValues[2])}\""
    }
    result = jsonScalarRegex.replace(result) { match ->
        "\"${match.groupValues[1]}\": \"***\""
    }
    result = queryRegex.replace(result) { match ->
        "${match.groupValues[1]}=${maskValue(match.groupValues[2])}"
    }
    result = bearerRegex.replace(result) { match ->
        match.groupValues[1] + maskValue(match.groupValues[2])
    }
    return result
}

private fun maskValue(value: String): String = when {
    value.isBlank() -> value
    else -> "***"
}

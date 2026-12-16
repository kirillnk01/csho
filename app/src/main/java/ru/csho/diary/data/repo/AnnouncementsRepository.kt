package ru.csho.diary.data.repo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.csho.diary.BuildConfig
import ru.csho.diary.core.AppConfig
import java.util.concurrent.TimeUnit

/** Одно объявление из Google Документа: текст и ссылка. */
data class Announcement(
    val text: String,
    val url: String,
)

/**
 * Динамические объявления из публичного Google Документа.
 *
 * Формат строки: «Текст объявления (ссылка)».
 * Пример: «Доступны итоги 2 четверти! (chso://tabel)».
 * Если документ пустой или недоступен — возвращается пустой список,
 * и баннер в интерфейсе полностью скрывается.
 */
class AnnouncementsRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val pattern = Regex("""([^()\r\n]+?)\s*\(([^()\s]+)\)""")

    /** Превращает обычную ссылку Google Документа в текстовый экспорт. */
    private fun exportUrl(raw: String): String {
        val base = raw.trim()
        if (!base.contains("docs.google.com/document/")) return base
        val id = base.substringAfter("/document/d/").substringBefore('/').substringBefore('?')
        return if (id.isBlank()) base
        else "https://docs.google.com/document/d/$id/export?format=txt"
    }

    fun parse(text: String): List<Announcement> {
        val clean = text.replace("\uFEFF", "")
        return clean.lines()
            .flatMap { line -> pattern.findAll(line).map { it } }
            .mapNotNull { match ->
                val body = match.groupValues[1].trim().trim('-', '•', '*', ' ')
                val url = match.groupValues[2].trim()
                if (body.isBlank()) return@mapNotNull null
                // Разрешаем только защищённые ссылки и внутренние маршруты.
                // chso://update существует только в GitHub-сборке; в RuStore
                // он вырезан, чтобы не выглядеть скрытой установкой APK.
                val lower = url.lowercase()
                val allowed = when {
                    lower.startsWith("https://") -> true
                    lower.startsWith("chso://") ->
                        !lower.startsWith("chso://update") || BuildConfig.ALLOW_UPDATE_DEEPLINK
                    else -> false
                }
                if (!allowed) return@mapNotNull null
                Announcement(body, url)
            }
            .distinct()
    }

    suspend fun load(): List<Announcement> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(exportUrl(AppConfig.ANNOUNCEMENT_DOC_URL))
                .header("User-Agent", AppConfig.USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                if (body.contains("<html", ignoreCase = true)) {
                    // Документ не опубликован и вернул страницу входа.
                    return@use emptyList()
                }
                parse(body)
            }
        }.getOrDefault(emptyList())
    }
}

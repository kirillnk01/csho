package ru.csho.diary.data.repo

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.csho.diary.BuildConfig
import java.io.File
import java.util.concurrent.TimeUnit

/** Описание доступного релиза GitHub. */
data class UpdateInfo(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val sizeBytes: Long,
    val publishedAt: String,
    val pageUrl: String,
) {
    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> ""
            sizeBytes >= 1024L * 1024L -> "%.1f МБ".format(sizeBytes / (1024.0 * 1024.0))
            else -> "%d КБ".format(sizeBytes / 1024L)
        }
}

/**
 * Проверка и скачивание обновлений из GitHub Releases.
 *
 * Только UI-функция: ничего в существующей авторизации, кэше или
 * синхронизации не меняется. Сеть — OkHttp (уже в зависимостях),
 * разбор тела — kotlinx.serialization (тоже уже есть).
 */
class UpdateRepository(private val context: Context) {

    companion object {
        const val OWNER = "kirillnk01"
        const val REPO = "csho"
        const val API_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
        const val RELEASES_URL = "https://github.com/$OWNER/$REPO/releases"
        const val APK_MIME = "application/vnd.android.package-archive"

        /** Группа цифр в любом месте строки: `v14.02.05`, `release-2.1`, `14.02.05`. */
        private val versionRegex = Regex("""\d+(?:[._]\d+)*""")

        /**
         * Сравнение версий по числовым частям: `14.02.05` против `v14.2.6`.
         * Нечисловые суффиксы (`-debug`, `-beta`) отбрасываются.
         */
        fun isNewer(remote: String, current: String): Boolean {
            val a = numbers(remote)
            if (a.isEmpty()) return false
            val b = numbers(current)
            val size = maxOf(a.size, b.size)
            for (i in 0 until size) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        /** Версия из тега, а если тег вида «БЕТА» — из названия релиза. */
        fun normalize(value: String): String =
            versionRegex.find(value.trim())?.value?.replace('_', '.').orEmpty()

        private fun numbers(value: String): List<Int> =
            normalize(value).split('.').map { part -> part.toIntOrNull() ?: 0 }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    fun currentVersion(): String = normalize(BuildConfig.VERSION_NAME)

    /** Последний релиз, если он новее установленного. `null` — обновлений нет. */
    suspend fun latestRelease(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("GitHub ответил ${response.code}")
                }
                val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                val tag = root["tag_name"]?.jsonPrimitive?.contentOrNullSafe().orEmpty()
                val name = root["name"]?.jsonPrimitive?.contentOrNullSafe().orEmpty()
                // Теги бывают нечисловыми («БЕТА»): тогда версия — из названия.
                val tagVersion = normalize(tag)
                val version = tagVersion.ifBlank { normalize(name) }
                if (version.isBlank()) return@use null
                val assets = (root["assets"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
                val apk = assets.firstOrNull { asset ->
                    (asset["name"]?.jsonPrimitive?.contentOrNullSafe().orEmpty())
                        .endsWith(".apk", ignoreCase = true)
                }
                UpdateInfo(
                    tag = tag.ifBlank { version },
                    version = version,
                    notes = root["body"]?.jsonPrimitive?.contentOrNullSafe().orEmpty(),
                    apkUrl = apk?.get("browser_download_url")?.jsonPrimitive?.contentOrNullSafe().orEmpty(),
                    apkName = apk?.get("name")?.jsonPrimitive?.contentOrNullSafe().orEmpty()
                        .orEmpty().ifBlank { "csho-$version.apk" },
                    sizeBytes = apk?.get("size")?.jsonPrimitive?.contentOrNullSafe()?.toLongOrNull() ?: 0L,
                    publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNullSafe().orEmpty(),
                    pageUrl = root["html_url"]?.jsonPrimitive?.contentOrNullSafe()
                        .orEmpty().ifBlank { RELEASES_URL },
                )
            }
        }.mapCatching { info ->
            if (info != null && isNewer(info.version, currentVersion())) info else null
        }
    }

    /** Скачивает APK в кэш и отдаёт файл. Прогресс — 0f..1f. */
    suspend fun download(
        info: UpdateInfo,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (info.apkUrl.isBlank()) {
                error("В релизе нет APK-файла. Скачайте сборку вручную на GitHub")
            }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Чистим старые сборки, чтобы кэш не разрастался.
            dir.listFiles()?.forEach { if (it.name != info.apkName) it.delete() }
            val target = File(dir, info.apkName)
            val request = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Не удалось скачать APK: ${response.code}")
                val body = response.body ?: error("Пустой ответ сервера")
                val total = body.contentLength().takeIf { it > 0 } ?: info.sizeBytes
                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(8 * 1024)
                        var read = 0L
                        var lastPercent = -1
                        while (true) {
                            val count = input.read(buffer)
                            if (count <= 0) break
                            output.write(buffer, 0, count)
                            read += count
                            if (total > 0) {
                                val percent = ((read * 100) / total).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }
            onProgress(1f)
            target
        }
    }

    /**
     * Запуск системного установщика через FileProvider.
     * `ACTION_VIEW` с MIME APK работает на всех поддерживаемых API;
     * `ACTION_INSTALL_PACKAGE` оставлен как резерв.
     */
    fun install(file: File): Boolean {
        if (!file.exists()) return false
        val authority = "${context.packageName}.files"
        val uri = runCatching { FileProvider.getUriForFile(context, authority, file) }.getOrNull()
            ?: return false
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(view); true }.getOrElse {
            val legacy = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = uri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(legacy); true }.getOrDefault(false)
        }
    }

    fun openReleasesPage(): Boolean = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(RELEASES_URL))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)
}

/** `JsonPrimitive.content` бросает на null-значениях, поэтому читаем мягко. */
private fun kotlinx.serialization.json.JsonPrimitive.contentOrNullSafe(): String? =
    runCatching { content }.getOrNull()?.takeIf { it != "null" }

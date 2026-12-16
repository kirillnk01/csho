package ru.csho.diary.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

object DemoConfig {
    const val GUID = "demo-student-001"
    const val APIKEY = "demo-apikey"
    const val SID = "demo-sid"
    const val SESSION_ID = "demo-session"
    const val NAME = "Демин Алексей Сергеевич"
    const val GRADE = "8 А"
    const val SCHOOL = "Демо-школа"
    const val SCHOOL_GUID = "demo-school"
    const val PREFIX = "demo-"
    const val ASSET = "demo/seed.json"
}

object AppConfig {
    const val BASE_URL = "https://mp.edu.orb.ru/api/v2/"
    const val NEWS_BASE_URL = "https://edu.orb.ru/api/"
    /**
     * Основная точка входа — та же, что использует проверенный open-source
     * клиент (DmitryKolyadin/Edu-orb-tool-app). Именно она корректно генерирует
     * и проверяет `state`; `redirect-mobile` в обычном WebView часто отвечает
     * «Получен некорректный state».
     */
    const val ESIA_START_URL = "https://edu.orb.ru/auth/rsaag/redirect/?returnTo=https://edu.orb.ru"
    /** Резервный вход: мобильный редирект, если веб-редирект недоступен. */
    const val ESIA_FALLBACK_URL = "https://edu.orb.ru/auth/rsaag/redirect-mobile"
    const val ESIA_HOST = "edu.orb.ru"
    const val DASHBOARD_HOST = "mp.edu.orb.ru"
    /** Публичный ключ клиента из оригинального APK (не является секретом пользователя). */
    const val PUBLIC_API_KEY = "f1xp2e0i9qb4p0dfx1p2z8tvaonc"
    const val ALT_API_KEY = "gqhy671nmn3478fhsdjf4f09f45sf4fg4lf842d1"
    const val APP_LABEL = "Орбита"
    const val APP_FULL_NAME = "Электронный дневник"
    const val PRIVACY_URL = "https://chso.kirillnk.cc.cd/privacy.html"
    const val SUPPORT_URL = "https://github.com/kirillnk01/csho/issues"
    const val USER_AGENT = "CshoDiary/1.0 (Android; offline-first)"
    const val CONNECT_TIMEOUT_SECONDS = 9L
    const val READ_TIMEOUT_SECONDS = 9L
    const val MAX_RETRIES = 2
    const val DB_NAME = "csho.db"
    const val SETTINGS_NAME = "csho_settings"
    const val ACCOUNT_STORE = "csho_accounts"
    const val BACKUP_FOLDER = "backups"
    const val NOTIFICATION_CHANNEL_GRADES = "grades"
    /** Канал оценок с высоким приоритетом: каждая отметка — отдельный показ. */
    const val NOTIFICATION_CHANNEL_GRADES_V2 = "grades_v2"
    /** Группа уведомлений об оценках для `setGroup`/`setGroupSummary`. */
    const val NOTIFICATION_GROUP_GRADES = "csho.grades"
    const val NOTIFICATION_CHANNEL_HOMEWORK = "homework"
    const val NOTIFICATION_CHANNEL_SCHEDULE = "schedule"
    const val NOTIFICATION_CHANNEL_REMINDERS = "reminders"
    const val WORK_GRADES = "csho-grades"
    const val WORK_HOMEWORK = "csho-homework"
    const val WORK_SCHEDULE = "csho-schedule"
    const val WORK_RESULTS = "csho-results"
    const val WORK_BACKUP = "csho-backup"

    /** Публичный Google Документ с объявлениями. Замените ссылку на свою. */
    const val ANNOUNCEMENT_DOC_URL =
        "https://docs.google.com/document/d/1bZDNh_XFElbTR2KX4RGNJ1czhL1E2E-N8hveiXENXa0/edit?tab=t.0"
}

object DateTools {
    val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT)
    val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    /**
     * Портал не всегда отдаёт даты двумя цифрами: встречается `9.11.2026`,
     * `09.11.26`, `09.11.2026г.` и даты с временем. Из-за этого часть
     * оценок не проходила локальный фильтр по четверти и «исчезала»
     * (в режиме «Год» фильтра нет — поэтому там они оставались).
     *
     * `ResolverStyle.STRICT` обязателен: «умный» режим по умолчанию
     * превращает `31.02.2026` в `28.02.2026`, а для ID оценки дата — часть
     * ключа, и такая подмена склеивает разные отметки.
     */
    private fun strict(pattern: String): DateTimeFormatter =
        DateTimeFormatter.ofPattern(pattern, Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)

    private val parseFormats: List<DateTimeFormatter> = listOf(
        strict("dd.MM.uuuu"),
        strict("d.M.uuuu"),
        strict("dd.MM.uu"),
        strict("d.M.uu"),
        strict("uuuu-MM-dd"),
        strict("dd/MM/uuuu"),
        strict("d/M/uuuu"),
        strict("dd/MM/uu"),
        strict("d/M/uu"),
        strict("dd-MM-uuuu"),
        strict("d-M-uuuu"),
        strict("uuuu.MM.dd"),
        strict("uuuu/MM/dd"),
    )

    /** Последний шанс: вытащить дату из строки с мусором/временем. */
    private val isoDateRegex = Regex("""(\d{4})[.\-/](\d{1,2})[.\-/](\d{1,2})""")
    private val dottedDateRegex = Regex("""(\d{1,2})[.\-/](\d{1,2})[.\-/](\d{2,4})""")

    fun today(): LocalDate = LocalDate.now()

    fun todayString(): String = today().format(dateFormat)

    fun format(date: LocalDate): String = date.format(dateFormat)

    /** Короткая дата без года: `28.10`. */
    fun formatShort(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("dd.MM", Locale.ROOT))

    /**
     * Начало текущего учебного года (1 сентября).
     * `marksbyperiod` нельзя запрашивать диапазоном через границу учебных
     * годов: портал в этом случае отдаёт пустой `data`.
     */
    fun academicYearStart(today: LocalDate = LocalDate.now()): LocalDate =
        if (today.monthValue >= 9) {
            LocalDate.of(today.year, 9, 1)
        } else {
            LocalDate.of(today.year - 1, 9, 1)
        }

    /** Конец текущего учебного года (31 мая). */
    fun academicYearEnd(today: LocalDate = LocalDate.now()): LocalDate =
        academicYearStart(today).plusYears(1).withMonth(5).withDayOfMonth(31)

    fun parseDate(value: String?): LocalDate? {
        // Портал отдаёт даты и как `05.10.2025`, и как `2025-10-05T00:00:00`.
        // Отрезаем время, иначе отметки выпадают из выбранного периода.
        val cleaned = value
            ?.replace('\u00A0', ' ')
            ?.trim()
            ?.substringBefore('T')
            ?.substringBefore(' ')
            ?.trim()
            ?.removeSuffix("г.")
            ?.trimEnd('.', ',', ';')
            ?.removeSuffix("г")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null
        parseFormats.forEach { format ->
            val parsed = runCatching { LocalDate.parse(cleaned, format) }.getOrNull()
            if (parsed != null) return parsed
        }
        // Строгие форматы не справились: значит, в строке остался мусор
        // (время, часовой пояс, «г.», лишние пробелы). Достаём дату регуляркой.
        isoDateRegex.find(cleaned)?.let { match ->
            safeDate(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )?.let { return it }
        }
        dottedDateRegex.find(cleaned)?.let { match ->
            val rawYear = match.groupValues[3].toInt()
            val year = if (rawYear < 100) 2000 + rawYear else rawYear
            safeDate(
                year,
                match.groupValues[2].toInt(),
                match.groupValues[1].toInt(),
            )?.let { return it }
        }
        return null
    }

    /** `LocalDate.of` с проверкой календарной корректности (31.02 и т.п.). */
    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate.of(year, month, day) }.getOrNull()

    /**
     * Проверка «дата оценки попадает в период».
     *
     * Если дату не удалось разобрать, оценку НЕ выбрасываем: сервер уже
     * вернул её за запрошенный диапазон, а локальный фильтр — лишь
     * страховка. Раньше такие оценки молча исчезали из четверти
     * (при этом в «Годе», где фильтра нет, они отображались).
     *
     * Возвращает `true`, если дата внутри границ ИЛИ границы/дата
     * нераспознаны (лучше показать лишнюю, чем потерять реальную).
     */
    fun inRange(value: String?, from: LocalDate?, to: LocalDate?): Boolean {
        if (from == null || to == null) return true
        val date = parseDate(value) ?: return true
        return !date.isBefore(from) && !date.isAfter(to)
    }

    fun parseIso(value: String?): LocalDate? = try {
        if (value.isNullOrBlank()) null else LocalDate.parse(value)
    } catch (_: Exception) {
        null
    }

    fun parseTime(value: String?): LocalTime? = try {
        if (value.isNullOrBlank()) null else LocalTime.parse(value.trim().take(5), timeFormat)
    } catch (_: Exception) {
        null
    }

    fun dayOfWeekIndex(date: LocalDate): Int = date.dayOfWeek.value - 1

    fun tomorrow(): LocalDate = today().plusDays(1)

    fun daysBetween(from: LocalDate, to: LocalDate): Long =
        java.time.temporal.ChronoUnit.DAYS.between(from, to)

    fun nowMillis(): Long = System.currentTimeMillis()

    fun humanDateTime(millis: Long): String {
        if (millis <= 0L) return "никогда"
        val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
        return dateTime.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT))
    }

    fun humanTime(millis: Long): String {
        if (millis <= 0L) return "—"
        val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
        return dateTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT))
    }

    fun weekdayName(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "Понедельник"
        2 -> "Вторник"
        3 -> "Среда"
        4 -> "Четверг"
        5 -> "Пятница"
        6 -> "Суббота"
        else -> "Воскресенье"
    }

    fun shortWeekday(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "Пн"
        2 -> "Вт"
        3 -> "Ср"
        4 -> "Чт"
        5 -> "Пт"
        6 -> "Сб"
        else -> "Вс"
    }

    fun monthName(month: Int): String = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь",
    )[(month - 1).coerceIn(0, 11)]

    fun monthNameGenitive(month: Int): String = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )[(month - 1).coerceIn(0, 11)]

    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Доброе утро"
        in 12..16 -> "Добрый день"
        in 17..22 -> "Добрый вечер"
        else -> "Доброй ночи"
    }
}

object FormatTools {
    fun number(value: Double, digits: Int = 2): String =
        String.format(Locale.ROOT, "%.${digits}f", value).replace(',', '.')

    fun markValue(raw: String): Int = raw.trim().toIntOrNull() ?: 0

    fun plural(number: Int, one: String, few: String, many: String): String {
        val mod100 = number % 100
        val mod10 = number % 10
        return when {
            mod100 in 11..14 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
    }
}

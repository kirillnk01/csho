package ru.csho.diary.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import ru.csho.diary.data.remote.dto.MarkDto
import ru.csho.diary.data.remote.dto.SubjectMarksDto

/**
 * Разбор ответа `journals/marksbyperiod` без Android-зависимостей.
 *
 * Раньше код лежал приватными методами в `DiaryRepository`, и ПК-версия не
 * могла его переиспользовать. Логика перенесена один в один: те же имена
 * полей, те же запасные пути (массив, словарь, плоский список) и то же
 * склеивание предметов по журналам.
 */
object MarksParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    fun parseMarksResponse(root: JsonElement): List<SubjectMarksDto>? {
        val envelope = root as? JsonObject
        if (envelope != null && envelope.boolean("success") == false) return null

        // Портал иногда отдаёт массив/объект предметов без обёртки.
        // Если `data` нет — разбираем сам ответ, а не теряем его.
        val raw = when {
            envelope == null -> root
            else -> envelope.field("data", "result", "response")
                ?: envelope.field("subjects", "journals", "marks", "items", "rows")
                ?: envelope
        }
        // Бывает, что `data` — JSON-строка с вложенным JSON.
        val data = (raw as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.let { text -> runCatching { json.parseToJsonElement(text) }.getOrNull() }
            ?: raw

        val subjectObjects = extractSubjectObjects(data)
        val parsed = if (subjectObjects.isNotEmpty()) {
            subjectObjects.mapNotNull { parseSubject(it) }
        } else {
            // `data` иногда приходит словарём «GUID предмета -> отметки».
            parseSubjectDictionary(data).ifEmpty { parseFlatMarks(data) }
        }

        // Один и тот же предмет может прийти несколькими журналами/периодами.
        // Склеиваем их, чтобы не потерять отметки и не плодить дубли.
        return mergeSubjects(parsed)
    }

    /**
     * Склеивает несколько DTO одного предмета (разные журналы/периоды) в один.
     * Отметки НЕ дедуплицируются: две одинаковые оценки — это две оценки.
     */
    fun mergeSubjects(parsed: List<SubjectMarksDto>): List<SubjectMarksDto> =
        parsed
            .groupBy { it.subjectGuid.ifBlank { it.subject } }
            .map { (_, list) ->
                val first = list.first()
                first.copy(
                    journalGuid = first.journalGuid.ifBlank {
                        list.firstNotNullOfOrNull { it.journalGuid }.orEmpty()
                    },
                    subject = first.subject.ifBlank {
                        list.firstNotNullOfOrNull { it.subject }.orEmpty()
                    },
                    teacher = first.teacher.ifBlank {
                        list.firstNotNullOfOrNull { it.teacher }.orEmpty()
                    },
                    marks = mergeMarks(list.flatMap { it.marks }),
                )
            }

    /**
     * Достаём из `data` все объекты-предметы. Сначала ищем объекты с
     * собственным `MARKS` (это точно предметы), затем — объекты с
     * идентификатором предмета. Массивы и словари обходим целиком.
     */
    private fun extractSubjectObjects(element: JsonElement): List<JsonObject> {
        val all = collectObjects(element)
        val explicit = all.filter { obj ->
            obj.field("marks", "marks_list") != null || obj.hasNestedMarks()
        }
        if (explicit.isNotEmpty()) return explicit.distinct()
        return all
            .filter { !it.looksLikeMark() && it.looksLikeSubject() }
            .distinct()
    }

    private fun JsonObject.hasNestedMarks(): Boolean = values.any { value ->
        when (value) {
            is JsonArray -> value.any { it is JsonObject && it.looksLikeMark() }
            is JsonObject -> value.looksLikeMark() ||
                value.values.any { it is JsonObject && it.looksLikeMark() }
            else -> false
        }
    }

    private fun JsonObject.looksLikeSubject(): Boolean =
        field(
            "subject_sys_guid", "subject_guid", "subject_name",
            "journal_sys_guid", "journal_guid", "journal_name",
        ) != null

    private fun JsonObject.looksLikeMark(): Boolean = field("value") != null

    /**
     * `data` в виде словаря: ключ — GUID/название предмета, значение —
     * массив (или объект) отметок. Встречается в части школ.
     */
    private fun parseSubjectDictionary(element: JsonElement): List<SubjectMarksDto> {
        val obj = element as? JsonObject ?: return emptyList()
        if (obj.looksLikeSubject() || obj.looksLikeMark()) return emptyList()
        // Числовые ключи — это словарь самих отметок, а не предметов.
        if (obj.keys.isNotEmpty() && obj.keys.all { it.toIntOrNull() != null }) return emptyList()
        return obj.mapNotNull { (key, value) ->
            val marks = parseMarks(value)
            if (marks.isEmpty()) return@mapNotNull null
            val holder = value as? JsonObject
            SubjectMarksDto(
                journalGuid = holder?.string("journal_sys_guid", "journal_guid").orEmpty(),
                subjectGuid = holder?.string("subject_sys_guid", "subject_guid") ?: key,
                journalName = holder?.string("journal_name").orEmpty(),
                subject = holder?.string("subject_name", "subject", "name").orEmpty(),
                teacher = holder?.string("teacher_name", "teacher").orEmpty(),
                marks = marks,
            )
        }
    }

    /** Ответ — плоский список отметок: группируем их по предмету. */
    private fun parseFlatMarks(element: JsonElement): List<SubjectMarksDto> = collectObjects(element)
        .filter { it.looksLikeMark() }
        .groupBy { row ->
            row.string("subject_sys_guid", "subject_guid")
                ?: row.string("subject_name", "subject")
                ?: "subject"
        }
        .map { (key, rows) ->
            val first = rows.first()
            SubjectMarksDto(
                journalGuid = first.string("journal_sys_guid", "journal_guid").orEmpty(),
                subjectGuid = key,
                journalName = first.string("journal_name").orEmpty(),
                subject = first.string("subject_name", "subject").orEmpty(),
                teacher = first.string("teacher_name", "teacher").orEmpty(),
                marks = rows.mapNotNull { parseMark(it) },
            )
        }

    private fun collectObjects(element: JsonElement): List<JsonObject> = when (element) {
        is JsonArray -> element.flatMap { collectObjects(it) }
        is JsonObject -> listOf(element) + element.values.flatMap { collectObjects(it) }
        else -> emptyList()
    }

    /**
     * MARKS разных журналов одного предмета НЕ схлопываем.
     *
     * Раньше ключом был только SYS_GUID, и это теряло оценки: если сервер
     * повторял GUID у всех отметок предмета, из 2, 4, 3, 5 оставалась ОДНА.
     * Теперь список возвращается как есть — 3, 4, 4 это три разные оценки.
     */
    private fun mergeMarks(marks: List<MarkDto>): List<MarkDto> = marks

    private fun parseSubject(element: JsonElement): SubjectMarksDto? {
        val obj = element as? JsonObject ?: return null
        val nested = obj.field("subject") as? JsonObject
        val journalGuid = obj.string("journal_sys_guid", "journal_guid").orEmpty()
        val explicitGuid = obj.string("subject_sys_guid", "subject_guid")
            ?: nested?.string("sys_guid", "guid")
        val name = obj.string("subject_name", "name", "subject")
            ?: nested?.string("name")
            ?: obj.string("journal_name").orEmpty()
        // Если GUID предмета нет, нельзя брать общий journalGuid: у разных
        // предметов он может совпасть, и все карточки схлопнутся в одну.
        // Строим стабильный ключ по названию предмета.
        val subjectGuid = explicitGuid
            ?: name.trim().takeIf { it.isNotBlank() }
                ?.let { "subject-${it.lowercase().hashCode()}" }
            ?: journalGuid
        val marksElement = obj.field("marks", "marks_list")
            ?: obj.values.firstOrNull { value ->
                when (value) {
                    is JsonArray -> value.any { it is JsonObject && it.looksLikeMark() }
                    is JsonObject -> value.looksLikeMark() ||
                        value.values.any { it is JsonObject && it.looksLikeMark() }
                    else -> false
                }
            }
        val marks = parseMarks(marksElement)
        if (subjectGuid.isBlank() && name.isBlank()) return null
        return SubjectMarksDto(
            journalGuid = journalGuid,
            subjectGuid = subjectGuid.ifBlank { "journal-$name" },
            journalName = obj.string("journal_name").orEmpty(),
            subject = name,
            teacher = obj.string("teacher_name", "teacher").orEmpty(),
            marks = marks,
        )
    }

    /**
     * `MARKS` встречается и массивом, и объектом-словарём по датам, и
     * вложенным объектом одной отметки. Рекурсивно достаём все отметки.
     */
    private fun parseMarks(element: JsonElement?): List<MarkDto> = when (element) {
        is JsonArray -> element.mapNotNull { parseMark(it) }
        is JsonObject -> when {
            element.field("value", "short_name") != null -> listOfNotNull(parseMark(element))
            else -> element.values.flatMap { parseMarks(it) }
        }
        else -> emptyList()
    }

    private fun parseMark(element: JsonElement): MarkDto? {
        val obj = element as? JsonObject ?: return null
        val shortName = obj.string("short_name", "shortname", "name").orEmpty()
        val value = obj.int("value") ?: shortName.trim().toIntOrNull() ?: return null
        if (value <= 0) return null
        return MarkDto(
            sysGuid = obj.string("sys_guid", "guid").orEmpty(),
            shortName = shortName,
            longName = obj.string("long_name", "longname").orEmpty(),
            gradeTypeName = obj.string("grade_type_name").orEmpty(),
            date = obj.string("date").orEmpty(),
            value = value,
            weight = obj.double("weight")?.takeIf { it > 0.0 } ?: 1.0,
            isNew = obj.boolean("is_new") ?: obj.boolean("new") ?: false,
        )
    }

    private fun JsonObject.field(vararg names: String): JsonElement? {
        val wanted = names.map { it.uppercase() }.toSet()
        return entries.firstOrNull { it.key.uppercase() in wanted }?.value
    }

    private fun JsonObject.string(vararg names: String): String? =
        (field(*names) as? JsonPrimitive)?.content?.trim()
            ?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.boolean(vararg names: String): Boolean? {
        val raw = (field(*names) as? JsonPrimitive)?.content?.trim()?.lowercase() ?: return null
        // Портал в разных ответах отдаёт `IS_NEW` как boolean, как `1/0`
        // или как строку `"true"`.
        return when (raw) {
            "true", "1", "yes", "y", "да" -> true
            "false", "0", "no", "n", "нет", "" -> false
            else -> null
        }
    }

    private fun JsonObject.int(vararg names: String): Int? =
        (field(*names) as? JsonPrimitive)?.content?.trim()?.toDoubleOrNull()?.toInt()

    private fun JsonObject.double(vararg names: String): Double? =
        (field(*names) as? JsonPrimitive)?.content?.trim()?.replace(',', '.')?.toDoubleOrNull()
}

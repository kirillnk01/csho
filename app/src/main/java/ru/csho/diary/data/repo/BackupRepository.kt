package ru.csho.diary.data.repo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.csho.diary.core.AppConfig
import ru.csho.diary.data.local.BellEntity
import ru.csho.diary.data.local.CshoDatabase
import ru.csho.diary.data.local.LessonEntity
import ru.csho.diary.data.local.NoteEntity
import ru.csho.diary.data.local.PeriodTotalEntity
import ru.csho.diary.data.local.SubjectConfigEntity
import ru.csho.diary.data.local.TeacherNoteEntity
import ru.csho.diary.data.settings.SettingsRepository
import ru.csho.diary.domain.model.BackupPayload
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupRepository(
    private val context: Context,
    private val db: CshoDatabase,
    private val auth: AuthRepository,
    private val settings: SettingsRepository,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val folder: File
        get() = File(context.filesDir, AppConfig.BACKUP_FOLDER).apply { mkdirs() }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val account = auth.currentBlocking()
        val guid = account?.guid.orEmpty()
        val settingsMap = if (account != null) settings.exportSettings() else emptyMap()
        val homework = if (account != null) {
            db.homeworkStateDao().observeAll(guid).first().map { state ->
                mapOf(
                    "lessonId" to state.lessonId,
                    "status" to state.status.toString(),
                    "note" to state.note,
                    "photoUri" to state.photoUri,
                )
            }
        } else emptyList()
        val notes = if (account != null) {
            db.noteDao().observeAll(guid).first().map { note ->
                mapOf(
                    "id" to note.id,
                    "title" to note.title,
                    "body" to note.body,
                    "subjectGuid" to note.subjectGuid,
                    "subjectName" to note.subjectName,
                    "kind" to note.kind.toString(),
                    "pinned" to note.pinned.toString(),
                    "createdAt" to note.createdAt.toString(),
                    "updatedAt" to note.updatedAt.toString(),
                )
            }
        } else emptyList()
        val teachers = if (account != null) {
            db.teacherNoteDao().all(guid).map { note ->
                mapOf(
                    "name" to note.name,
                    "subject" to note.subject,
                    "cabinet" to note.cabinet,
                    "note" to note.note,
                )
            }
        } else emptyList()
        val custom = if (account != null) {
            db.lessonDao().range(guid, "01.01.2000", "31.12.2100")
                .filter { it.isCustom }
                .map { it.toBackupMap() }
        } else emptyList()
        val configs = if (account != null) {
            db.subjectConfigDao().all(guid).map { config ->
                mapOf(
                    "subjectGuid" to config.subjectGuid,
                    "name" to config.name,
                    "emoji" to config.emoji,
                    "shortName" to config.shortName,
                    "hidden" to config.hidden.toString(),
                    "target" to config.target.toString(),
                    "tag" to config.tag,
                    "roomHint" to config.roomHint,
                )
            }
        } else emptyList()
        val bells = if (account != null) {
            db.bellDao().all(guid).map { bell ->
                mapOf(
                    "number" to bell.number.toString(),
                    "name" to bell.name,
                    "start" to bell.start,
                    "end" to bell.end,
                )
            }
        } else emptyList()
        val totals = if (account != null) {
            db.periodTotalDao().all(guid).map { total ->
                mapOf(
                    "subjectGuid" to total.subjectGuid,
                    "subjectName" to total.subjectName,
                    "periodName" to total.periodName,
                    "mark" to (total.mark?.toString() ?: ""),
                    "average" to total.average.toString(),
                )
            }
        } else emptyList()

        val payload = BackupPayload(
            accountName = account?.name.orEmpty(),
            settings = settingsMap,
            homeworkStates = homework,
            notes = notes,
            teacherNotes = teachers,
            customLessons = custom,
            subjectConfigs = configs,
            bells = bells,
            periodTotals = totals,
        )
        json.encodeToString(payload)
    }

    suspend fun exportFile(): File? = withContext(Dispatchers.IO) {
        runCatching {
            val content = exportJson()
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(Date())
            val file = File(folder, "csho-backup-$stamp.json")
            file.writeText(content)
            file
        }.getOrNull()
    }

    suspend fun importJson(raw: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<BackupPayload>(raw)
            val account = auth.currentBlocking() ?: error("Сначала войдите в аккаунт")
            var restored = 0

            settings.importSettings(payload.settings)
            restored += payload.settings.size

            payload.homeworkStates.forEach { map ->
                val lessonId = map["lessonId"].orEmpty()
                if (lessonId.isBlank()) return@forEach
                db.homeworkStateDao().upsert(
                    ru.csho.diary.data.local.HomeworkStateEntity(
                        lessonId = lessonId,
                        accountId = account.guid,
                        status = map["status"]?.toIntOrNull() ?: 0,
                        note = map["note"].orEmpty(),
                        photoUri = map["photoUri"].orEmpty(),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                restored++
            }

            payload.notes.forEach { map ->
                val now = System.currentTimeMillis()
                db.noteDao().upsert(
                    NoteEntity(
                        id = map["id"]?.takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString(),
                        accountId = account.guid,
                        title = map["title"].orEmpty(),
                        body = map["body"].orEmpty(),
                        subjectGuid = map["subjectGuid"].orEmpty(),
                        subjectName = map["subjectName"].orEmpty(),
                        kind = map["kind"]?.toIntOrNull() ?: 0,
                        pinned = map["pinned"]?.toBooleanStrictOrNull() ?: false,
                        createdAt = map["createdAt"]?.toLongOrNull() ?: now,
                        updatedAt = map["updatedAt"]?.toLongOrNull() ?: now,
                    ),
                )
                restored++
            }

            payload.teacherNotes.forEach { map ->
                db.teacherNoteDao().upsert(
                    TeacherNoteEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        accountId = account.guid,
                        name = map["name"].orEmpty(),
                        subject = map["subject"].orEmpty(),
                        cabinet = map["cabinet"].orEmpty(),
                        note = map["note"].orEmpty(),
                    ),
                )
                restored++
            }

            payload.customLessons.forEach { map ->
                db.lessonDao().upsert(map.toCustomLesson(account.guid))
                restored++
            }

            payload.subjectConfigs.forEach { map ->
                val subjectGuid = map["subjectGuid"].orEmpty()
                if (subjectGuid.isBlank()) return@forEach
                db.subjectConfigDao().upsert(
                    SubjectConfigEntity(
                        id = "${account.guid}-$subjectGuid",
                        accountId = account.guid,
                        subjectGuid = subjectGuid,
                        name = map["name"].orEmpty(),
                        emoji = map["emoji"].orEmpty(),
                        shortName = map["shortName"].orEmpty(),
                        hidden = map["hidden"]?.toBooleanStrictOrNull() ?: false,
                        target = map["target"]?.toIntOrNull() ?: 0,
                        tag = map["tag"].orEmpty(),
                        roomHint = map["roomHint"].orEmpty(),
                    ),
                )
                restored++
            }

            payload.bells.forEach { map ->
                db.bellDao().upsertAll(
                    listOf(
                        BellEntity(
                            accountId = account.guid,
                            number = map["number"]?.toIntOrNull() ?: 0,
                            name = map["name"].orEmpty(),
                            start = map["start"].orEmpty(),
                            end = map["end"].orEmpty(),
                        ),
                    ),
                )
                restored++
            }

            payload.periodTotals.forEach { map ->
                val subjectGuid = map["subjectGuid"].orEmpty()
                if (subjectGuid.isBlank()) return@forEach
                db.periodTotalDao().upsertAll(
                    listOf(
                        PeriodTotalEntity(
                            id = "${account.guid}-$subjectGuid-${map["periodName"]}",
                            accountId = account.guid,
                            subjectGuid = subjectGuid,
                            subjectName = map["subjectName"].orEmpty(),
                            periodGuid = map["periodName"].orEmpty(),
                            periodName = map["periodName"].orEmpty(),
                            mark = map["mark"]?.toIntOrNull(),
                            average = map["average"]?.toDoubleOrNull() ?: 0.0,
                            count = 0,
                        ),
                    ),
                )
                restored++
            }
            restored
        }
    }

    fun listBackups(): List<File> = folder.listFiles()
        ?.filter { it.extension == "json" }
        ?.sortedByDescending { it.lastModified() }
        .orEmpty()

    suspend fun readBackup(file: File): String? = withContext(Dispatchers.IO) {
        runCatching { file.readText() }.getOrNull()
    }

    suspend fun restoreFile(file: File): Result<Int> {
        val content = readBackup(file) ?: return Result.failure(IllegalStateException("Не удалось прочитать файл"))
        return importJson(content)
    }

    suspend fun autoBackup() {
        exportFile()
        val backups = listBackups()
        backups.drop(10).forEach { runCatching { it.delete() } }
    }

    private fun LessonEntity.toBackupMap(): Map<String, String> = mapOf(
        "date" to date,
        "number" to number.toString(),
        "timeBegin" to timeBegin,
        "timeEnd" to timeEnd,
        "subject" to subject,
        "cabinet" to cabinet,
        "homework" to homework,
        "subjectGuid" to subjectGuid,
    )

    private fun Map<String, String>.toCustomLesson(accountId: String): LessonEntity = LessonEntity(
        id = "custom-${java.util.UUID.randomUUID()}",
        accountId = accountId,
        date = this["date"].orEmpty(),
        number = this["number"]?.toIntOrNull() ?: 0,
        timeBegin = this["timeBegin"].orEmpty(),
        timeEnd = this["timeEnd"].orEmpty(),
        subject = this["subject"].orEmpty(),
        teacher = "",
        cabinet = this["cabinet"].orEmpty(),
        topic = "",
        homework = this["homework"].orEmpty(),
        previousHomework = "",
        journalGuid = "",
        subjectGuid = this["subjectGuid"].orEmpty(),
        teacherGuid = "",
        gradeType = "",
        marks = "",
        absences = "",
        notes = "",
        controlWork = false,
        isCustom = true,
        changed = true,
        updatedAt = System.currentTimeMillis(),
    )
}

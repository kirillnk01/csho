package ru.csho.diary.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts", indices = [Index("guidHash")])
data class AccountEntity(
    /** Зашифрованное значение guid (AES-GCM), первичный ключ. */
    @PrimaryKey val guid: String,
    /** Ключевая HMAC-SHA256 от исходного guid для поиска без расшифровки. */
    val guidHash: String = "",
    /** Зашифрованное значение apikey (AES-GCM). */
    val apikey: String,
    val name: String,
    val grade: String,
    val school: String,
    val schoolGuid: String,
    val schoolId: String,
    val role: String,
    val sex: String,
    /** Зашифрованное значение sid (AES-GCM). */
    val sid: String,
    /** Зашифрованное значение sessionId (AES-GCM). */
    val sessionId: String,
    val active: Boolean,
    val addedAt: Long,
)

@Entity(
    tableName = "lessons",
    primaryKeys = ["id"],
    indices = [Index("accountId", "date"), Index("accountId", "subjectGuid")],
)
data class LessonEntity(
    val id: String,
    val accountId: String,
    val date: String,
    val number: Int,
    val timeBegin: String,
    val timeEnd: String,
    val subject: String,
    val teacher: String,
    val cabinet: String,
    val topic: String,
    val homework: String,
    val previousHomework: String,
    val journalGuid: String,
    val subjectGuid: String,
    val teacherGuid: String,
    val gradeType: String,
    val marks: String,
    val absences: String,
    val notes: String,
    val controlWork: Boolean,
    val isCustom: Boolean,
    val changed: Boolean,
    val updatedAt: Long,
)

@Entity(
    tableName = "grades",
    primaryKeys = ["id"],
    indices = [Index("accountId", "subjectGuid"), Index("accountId", "date")],
)
data class GradeEntity(
    val id: String,
    val accountId: String,
    val subject: String,
    val subjectGuid: String,
    val journalGuid: String,
    val teacher: String,
    val date: String,
    val value: Int,
    val weight: Double,
    val typeName: String,
    val comment: String,
    val isNew: Boolean,
    val seen: Boolean,
    val createdAt: Long,
    val previousValue: Int? = null,
    val isDeleted: Boolean = false,
)

@Entity(tableName = "subjects", primaryKeys = ["id"])
data class SubjectEntity(
    val id: String,
    val accountId: String,
    val subjectGuid: String,
    val name: String,
    val journalGuid: String,
    val teacher: String,
    val average: Double,
    val serverMark: Int?,
    val periodName: String,
    val updatedAt: Long,
)

@Entity(tableName = "periods", primaryKeys = ["id"])
data class PeriodEntity(
    val id: String,
    val accountId: String,
    val sysGuid: String,
    val periodGuid: String,
    val name: String,
    val dateBegin: String,
    val dateEnd: String,
    val gradeTypeGuid: String,
)

@Entity(tableName = "period_totals", primaryKeys = ["id"])
data class PeriodTotalEntity(
    val id: String,
    val accountId: String,
    val subjectGuid: String,
    val subjectName: String,
    val periodGuid: String,
    val periodName: String,
    val mark: Int?,
    val average: Double,
    val count: Int,
)

@Entity(tableName = "homework_states", primaryKeys = ["lessonId"])
data class HomeworkStateEntity(
    val lessonId: String,
    val accountId: String,
    val status: Int,
    val note: String,
    val photoUri: String,
    val updatedAt: Long,
)

@Entity(tableName = "notes", primaryKeys = ["id"], indices = [Index("accountId")])
data class NoteEntity(
    val id: String,
    val accountId: String,
    val title: String,
    val body: String,
    val subjectGuid: String,
    val subjectName: String,
    val kind: Int,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "teacher_notes", primaryKeys = ["id"])
data class TeacherNoteEntity(
    val id: String,
    val accountId: String,
    val name: String,
    val subject: String,
    val cabinet: String,
    val note: String,
)

@Entity(tableName = "subject_configs", primaryKeys = ["id"])
data class SubjectConfigEntity(
    val id: String,
    val accountId: String,
    val subjectGuid: String,
    val name: String,
    val emoji: String,
    val shortName: String,
    val hidden: Boolean,
    val target: Int,
    val tag: String,
    val roomHint: String,
)

@Entity(tableName = "grade_history", primaryKeys = ["id"], indices = [Index("accountId", "at")])
data class GradeHistoryEntity(
    val id: String,
    val accountId: String,
    val subject: String,
    val oldValue: Int,
    val newValue: Int,
    val action: String,
    val at: Long,
)

@Entity(tableName = "bells", primaryKeys = ["accountId", "number"])
data class BellEntity(
    val accountId: String,
    val number: Int,
    val name: String,
    val start: String,
    val end: String,
)

@Entity(tableName = "sync_meta", primaryKeys = ["id"])
data class SyncMetaEntity(
    val id: String,
    val accountId: String,
    val key: String,
    val value: String,
    val updatedAt: Long,
)

@Entity(tableName = "archive", primaryKeys = ["id"])
data class ArchiveEntity(
    val id: String,
    val accountId: String,
    val title: String,
    val payload: String,
    val createdAt: Long,
)

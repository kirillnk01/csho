package ru.csho.diary.domain.model

import androidx.compose.runtime.Immutable

enum class HomeworkStatus(val code: Int) {
    NONE(0), DONE(1), IN_PROGRESS(2), COPY_AT_BREAK(3), ASK_TEACHER(4);

    companion object {
        fun fromCode(code: Int): HomeworkStatus = entries.firstOrNull { it.code == code } ?: NONE
    }
}

enum class Role { STUDENT, PARENT, TEACHER, UNKNOWN }

@Immutable
data class Account(
    val guid: String,
    val apikey: String,
    val name: String,
    val grade: String = "",
    val school: String = "",
    val schoolGuid: String = "",
    val schoolId: String = "",
    val role: Role = Role.STUDENT,
    val sex: String = "",
    val sid: String = "",
    val sessionId: String = "",
    val active: Boolean = false,
    val addedAt: Long = 0L,
) {
    val initials: String
        get() = name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }

    val shortName: String
        get() = name.split(" ").filter { it.isNotBlank() }.let {
            when {
                it.size >= 2 -> "${it[0]} ${it[1].first()}."
                it.isNotEmpty() -> it[0]
                else -> "Ученик"
            }
        }
}

@Immutable
data class Lesson(
    val id: String,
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
    val marks: List<String>,
    val absences: List<String>,
    val notes: List<String>,
    val controlWork: Boolean,
    val isCustom: Boolean,
    val changed: Boolean,
    val status: HomeworkStatus,
    val homeworkNote: String,
    val homeworkPhoto: String,
    val updatedAt: Long,
) {
    val timeRange: String
        get() = if (timeBegin.isBlank() && timeEnd.isBlank()) "" else "$timeBegin–$timeEnd"

    val hasHomework: Boolean get() = homework.isNotBlank()

    val markNumber: Int? get() = marks.firstOrNull { it.trim().toIntOrNull() != null }?.trim()?.toIntOrNull()
}

@Immutable
data class Grade(
    val id: String,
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
    /** Старое значение, если оценку исправили (например, 2 → 3). */
    val previousValue: Int? = null,
    /** true, если оценка исчезла из дневника (учитель убрал). */
    val isDeleted: Boolean = false,
) {
    val isBad: Boolean get() = !isDeleted && value in 1..3
    val isGood: Boolean get() = !isDeleted && value >= 4
    val isCorrected: Boolean get() = previousValue != null && !isDeleted
}

@Immutable
data class Subject(
    val subjectGuid: String,
    val name: String,
    val journalGuid: String,
    val teacher: String,
    val average: Double,
    val serverMark: Int?,
    val periodName: String,
    val goal: Int,
    val hidden: Boolean,
    val emoji: String,
    val shortName: String,
    val tag: String,
    val roomHint: String,
)

@Immutable
data class Period(
    val sysGuid: String,
    val periodGuid: String,
    val name: String,
    val dateBegin: String,
    val dateEnd: String,
    val gradeTypeGuid: String,
)

@Immutable
data class PeriodTotal(
    val subjectGuid: String,
    val subjectName: String,
    val periodGuid: String,
    val periodName: String,
    val mark: Int?,
    val average: Double,
    val count: Int,
)

@Immutable
data class BellTime(
    val number: Int,
    val name: String,
    val start: String,
    val end: String,
)

@Immutable
data class TeacherNote(
    val id: String,
    val name: String,
    val subject: String,
    val cabinet: String,
    val note: String,
)

@Immutable
data class NoteItem(
    val id: String,
    val title: String,
    val body: String,
    val subjectGuid: String,
    val subjectName: String,
    val kind: Int,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Immutable
data class SubjectGoal(
    val subjectGuid: String,
    val target: Int,
    val hidden: Boolean,
    val emoji: String,
    val shortName: String,
    val tag: String,
)

@Immutable
data class GradeHistoryItem(
    val id: String,
    val subject: String,
    val oldValue: Int,
    val newValue: Int,
    val action: String,
    val at: Long,
)

@Immutable
data class AppSettings(
    val onboardingDone: Boolean = false,
    val dynamicColor: Boolean = false,
    val amoled: Boolean = false,
    val themeMode: Int = 0,
    val accentSeed: Int = 0xFFB57BFF.toInt(),
    val fontStyle: Int = 0,
    val cornerStyle: Int = 2,
    val navStyle: Int = 0,
    /** Форма плашек оценок: 0 — круг, 1 — скруглённый квадрат, 2 — «печенька». */
    val gradeShape: Int = 2,
    /** Выбранный тип периода на экране «Оценки»: четверти/полугодия/год. */
    val periodKind: Int = PeriodKind.QUARTER,
    /** sysGuid выбранного периода; пусто — подставить текущий по дате. */
    val periodSysGuid: String = "",
    val wallpaperUri: String = "",
    val wallpaperBlur: Int = 12,
    val wallpaperDim: Int = 20,
    /** Путь к сохранённой аватарке во внутреннем хранилище. */
    val avatarPath: String = "",
    val pinHash: String = "",
    val pinSalt: String = "",
    val decoyPinHash: String = "",
    val decoyPinSalt: String = "",
    val biometric: Boolean = false,
    val panicEnabled: Boolean = false,
    val shakePanic: Boolean = true,
    val hideBadGrades: Boolean = false,
    val compactSchedule: Boolean = false,
    val searchEngine: Int = 1,
    val holidayName: String = "Осенние каникулы",
    val holidayDate: String = "",
    val remindHomework: Boolean = true,
    val remindHour: Int = 19,
    val remindMinute: Int = 0,
    val autoBackup: Boolean = false,
    val dndDuringLessons: Boolean = false,
    val smartTraffic: Boolean = true,
    val haptics: Boolean = true,
    val coachMarksDone: Boolean = false,
    val firstLessonReminder: Boolean = false,
    val firstLessonMinutes: Int = 40,
    val backpackEnabled: Boolean = true,
    val showOnlyImportant: Boolean = false,
    val gradeThreshold: Double = 3.55,
    val bellScheduleCustom: Boolean = false,
    val debugUnlocked: Boolean = false,
    val hideSubjectsInStats: Boolean = false,
    val demoMode: Boolean = false,
    val demoSeededAt: Long = 0L,
    /** Порядок карточек главного экрана: CSV из id. Пусто — порядок по умолчанию. */
    val dashboardOrder: String = "",
    /** Скрытые карточки главного экрана: CSV из id. */
    val dashboardHidden: String = "",
    /** true, если пользователь хотя бы раз менял состав виджетов. */
    val dashboardConfigured: Boolean = false,
    /** CSV ключей закреплённых уроков/предметов. Порядок = порядок закрепления. */
    val pinnedLessons: String = "",
    /** CSV subjectGuid предметов, за которыми следит виджет «Мои предметы». */
    val trackedSubjects: String = "",
    /** Время жизни уведомления об оценке в секундах; 0 — висеть, пока не смахнут. */
    val gradeNotificationTimeoutSec: Int = 30,
    /** Проверять новые релизы на GitHub при запуске приложения. */
    val autoUpdateCheck: Boolean = true,
    /** Показывать средние баллы по четвертям и полугодиям на экране «Оценки». */
    val showPeriodAverages: Boolean = true,
    /** Уведомления о новых и изменённых оценках. */
    val notificationsEnabled: Boolean = true,
    /** Время, после которого можно показывать уведомления об оценках. */
    val gradeNotifyHour: Int = 8,
    val gradeNotifyMinute: Int = 0,
) {
    val hasPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
    val hasDecoyPin: Boolean get() = decoyPinHash.isNotBlank() && decoyPinSalt.isNotBlank()
}

@Immutable
data class SyncState(
    val lastSyncAt: Long = 0L,
    val lastGradesSyncAt: Long = 0L,
    val lastScheduleSyncAt: Long = 0L,
    val online: Boolean = false,
    val message: String = "",
    val syncing: Boolean = false,
)

@Immutable
data class DashboardData(
    val account: Account? = null,
    val lessons: List<Lesson> = emptyList(),
    val tomorrow: List<Lesson> = emptyList(),
    val newGrades: List<Grade> = emptyList(),
    val homeworkLeft: List<Lesson> = emptyList(),
    val average: Double = 0.0,
    val subjects: List<Subject> = emptyList(),
    val periodTotals: List<PeriodTotal> = emptyList(),
    val holidayDays: Long? = null,
    val holidayName: String = "",
    val holidayRange: String = "",
    val holidayActive: Boolean = false,
    val holidayProgress: Float = 0f,
    val nextLesson: Lesson? = null,
) {
    val lessonsToday: Int get() = lessons.size
    val doneHomework: Int get() = lessons.count { it.status == HomeworkStatus.DONE }
}

data class SyncResult(
    val success: Boolean,
    val offline: Boolean,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class LoginOutcome(
    val account: Account?,
    val error: String? = null,
)

data class DiagnosticStep(
    val title: String,
    val ok: Boolean,
    val detail: String,
)

data class DiagnosticReport(
    val steps: List<DiagnosticStep>,
    val verdict: String,
    val offlineRecommended: Boolean,
)

@kotlinx.serialization.Serializable
@Immutable
data class BackupPayload(
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val accountName: String = "",
    val settings: Map<String, String> = emptyMap(),
    val homeworkStates: List<Map<String, String>> = emptyList(),
    val notes: List<Map<String, String>> = emptyList(),
    val teacherNotes: List<Map<String, String>> = emptyList(),
    val customLessons: List<Map<String, String>> = emptyList(),
    val subjectConfigs: List<Map<String, String>> = emptyList(),
    val bells: List<Map<String, String>> = emptyList(),
    val periodTotals: List<Map<String, String>> = emptyList(),
)

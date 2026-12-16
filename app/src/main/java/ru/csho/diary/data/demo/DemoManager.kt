package ru.csho.diary.data.demo

import android.content.Context
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.DemoConfig
import ru.csho.diary.data.local.AccountStore
import ru.csho.diary.data.local.BellEntity
import ru.csho.diary.data.local.CshoDatabase
import ru.csho.diary.data.local.GradeEntity
import ru.csho.diary.data.local.LessonEntity
import ru.csho.diary.data.local.NoteEntity
import ru.csho.diary.data.local.PeriodEntity
import ru.csho.diary.data.local.PeriodTotalEntity
import ru.csho.diary.data.local.SubjectEntity
import ru.csho.diary.data.local.SyncMetaEntity
import ru.csho.diary.data.remote.AccountHolder
import ru.csho.diary.data.remote.AppJson
import ru.csho.diary.data.remote.dto.ApiEnvelope
import ru.csho.diary.data.remote.dto.BellDto
import ru.csho.diary.data.remote.dto.LessonDto
import ru.csho.diary.data.remote.dto.LoginDto
import ru.csho.diary.data.remote.dto.MarkDto
import ru.csho.diary.data.remote.dto.PeriodDto
import ru.csho.diary.data.remote.dto.SubjectMarksDto
import ru.csho.diary.data.remote.dto.SubjectTotalsDto
import ru.csho.diary.data.repo.AuthRepository
import ru.csho.diary.data.settings.SettingsRepository
import ru.csho.diary.domain.model.Account
import ru.csho.diary.domain.model.Role
import java.time.LocalDate
import kotlin.math.roundToInt

@Serializable
data class DemoSeed(
    @SerialName("login") val login: ApiEnvelope<LoginDto> = ApiEnvelope(),
    @SerialName("diaryday") val diaryDay: Map<String, List<LessonDto>> = emptyMap(),
    @SerialName("marksbyperiod") val marksByPeriod: List<SubjectMarksDto> = emptyList(),
    @SerialName("allperiods") val allPeriods: List<PeriodDto> = emptyList(),
    @SerialName("periodmarks") val periodMarks: List<SubjectTotalsDto> = emptyList(),
    @SerialName("get-lesson-times") val lessonTimes: List<BellDto> = emptyList(),
)

/**
 * Локальный демо-режим.
 *
 * Демо-данные живут в Room под отдельным guid ([DemoConfig.GUID]), поэтому реальный профиль
 * и его кэш не затрагиваются. Сеть для демо-аккаунта отключается в DiaryRepository.
 */
class DemoManager(
    private val context: Context,
    private val db: CshoDatabase,
    private val accountStore: AccountStore,
    private val auth: AuthRepository,
    private val settings: SettingsRepository,
) {
    val enabled: Flow<Boolean> = settings.settings.map { it.demoMode }

    suspend fun isEnabled(): Boolean = settings.current().demoMode

    /** Восстанавливает демо-сессию после перезапуска или убирает её, если режим выключен. */
    suspend fun restoreOnStart() {
        val current = settings.current()
        if (current.demoMode) {
            val account = ensureDemoAccount()
            accountStore.makeActive(account.guid)
            AccountHolder.account = account
            if (db.lessonDao().range(account.guid, "01.01.2000", "31.12.2100").isEmpty()) {
                seed(account, reset = false)
            }
        } else {
            // Демо-аккаунт не должен попадать в список реальных профилей.
            if (accountStore.byGuid(DemoConfig.GUID) != null) {
                accountStore.delete(DemoConfig.GUID)
            }
            if (accountStore.active() == null) {
                accountStore.all().firstOrNull()?.let { accountStore.makeActive(it.guid) }
            }
        }
    }

    suspend fun enterDemo(): Account = withContext(NonCancellable) {
        val seedData = loadSeed()
        val account = buildAccount(seedData)
        val previous = auth.currentBlocking()?.guid.orEmpty()
        val prevGuid = if (previous == DemoConfig.GUID) settings.demoPrevActiveGuid() else previous
        // В DataStore храним только возврат к предыдущему профилю: сами
        // демо-токены не persist-ятся и при необходимости строятся заново.
        settings.setDemoSession(prevGuid)
        accountStore.upsert(account)
        accountStore.makeActive(account.guid)
        try {
            seed(account, reset = false)
        } catch (t: Throwable) {
            android.util.Log.w("DemoMode", "Не удалось заполнить демо-данные", t)
            throw t
        }
        settings.setDemoMode(true)
        AccountHolder.account = account
        account
    }

    suspend fun exitDemo(): Account? = withContext(NonCancellable) {
        val previous = settings.demoPrevActiveGuid()
        settings.clearDemoSession()
        accountStore.delete(DemoConfig.GUID)
        val target = if (previous.isNotBlank()) {
            accountStore.byGuid(previous)
        } else {
            accountStore.all().firstOrNull()
        }
        if (target != null) {
            accountStore.makeActive(target.guid)
            AccountHolder.account = target
            target
        } else {
            accountStore.clearActive()
            AccountHolder.account = null
            null
        }
    }

    suspend fun resetDemo() = withContext(NonCancellable) {
        if (!isEnabled()) return@withContext
        clearAllDemoData()
        val account = ensureDemoAccount()
        accountStore.makeActive(account.guid)
        AccountHolder.account = account
        seed(account, reset = true)
    }

    private suspend fun ensureDemoAccount(): Account {
        val existing = accountStore.byGuid(DemoConfig.GUID)
        if (existing != null) {
            // Обновляем название/класс на случай изменения фикстуры.
            val seed = loadSeed()
            val account = buildAccount(seed)
            accountStore.upsert(account)
            return account
        }
        val seed = loadSeed()
        val account = buildAccount(seed)
        accountStore.upsert(account)
        return account
    }

    private fun buildAccount(seed: DemoSeed): Account {
        val data = seed.login.data
        val school = data?.schools?.firstOrNull()?.school
        val participant = data?.schools?.firstOrNull()?.participant
        val name = participant?.fullName?.takeIf { it.isNotBlank() }
            ?: data?.fullName?.takeIf { it.isNotBlank() }
            ?: DemoConfig.NAME
        return Account(
            guid = DemoConfig.GUID,
            apikey = DemoConfig.APIKEY,
            name = name,
            grade = participant?.grade?.name?.takeIf { it.isNotBlank() } ?: DemoConfig.GRADE,
            school = school?.shortName?.takeIf { it.isNotBlank() } ?: DemoConfig.SCHOOL,
            schoolGuid = school?.sysGuid?.takeIf { it.isNotBlank() } ?: DemoConfig.SCHOOL_GUID,
            schoolId = school?.id?.toString().orEmpty(),
            role = Role.STUDENT,
            sex = participant?.sex.orEmpty(),
            sid = DemoConfig.SID,
            sessionId = DemoConfig.SESSION_ID,
            active = true,
            addedAt = System.currentTimeMillis(),
        )
    }

    private suspend fun seed(account: Account, reset: Boolean) {
        val seed = loadSeed()
        val now = System.currentTimeMillis()

        db.lessonDao().deleteAccount(account.guid)
        db.gradeDao().deleteAccount(account.guid)
        db.subjectDao().deleteAccount(account.guid)
        db.periodDao().deleteAccount(account.guid)
        db.periodTotalDao().deleteAccount(account.guid)
        db.bellDao().deleteAccount(account.guid)
        if (reset) {
            db.homeworkStateDao().deleteAccount(account.guid)
            db.noteDao().deleteAccount(account.guid)
            db.teacherNoteDao().deleteAccount(account.guid)
            db.subjectConfigDao().deleteAccount(account.guid)
            db.gradeHistoryDao().deleteAccount(account.guid)
            db.archiveDao().deleteAccount(account.guid)
            db.syncMetaDao().deleteAccount(account.guid)
        }

        val lessons = seed.diaryDay.values.flatten()
            .map { it.toEntity(account.guid) }
            .distinctBy { it.id }
        if (lessons.isNotEmpty()) db.lessonDao().upsertAll(lessons)

        val grades = mutableListOf<GradeEntity>()
        val subjects = mutableListOf<SubjectEntity>()
        seed.marksByPeriod.forEach { subject ->
            if (subject.subjectGuid.isBlank()) return@forEach
            val subjectGrades = subject.toGrades(account.guid, now)
            grades += subjectGrades
            subjects += SubjectEntity(
                id = "${account.guid}-${subject.subjectGuid}",
                accountId = account.guid,
                subjectGuid = subject.subjectGuid,
                name = subject.subject.ifBlank { subject.journalName },
                journalGuid = subject.journalGuid,
                teacher = subject.teacher,
                average = weightedAverage(subject.marks),
                serverMark = null,
                periodName = "",
                updatedAt = now,
            )
        }
        if (grades.isNotEmpty()) db.gradeDao().upsertAll(grades)
        if (subjects.isNotEmpty()) db.subjectDao().upsertAll(subjects)

        val periods = seed.allPeriods.map { period ->
            PeriodEntity(
                id = "${account.guid}-${period.sysGuid}",
                accountId = account.guid,
                sysGuid = period.sysGuid,
                periodGuid = period.periodGuid,
                name = period.name,
                dateBegin = resolveDate(period.dateBegin),
                dateEnd = resolveDate(period.dateEnd),
                gradeTypeGuid = period.gradeTypeGuid,
            )
        }
        if (periods.isNotEmpty()) db.periodDao().upsertAll(periods)

        val totals = seed.periodMarks.flatMap { subject ->
            subject.periods.mapIndexed { index, period ->
                PeriodTotalEntity(
                    id = "${account.guid}-${subject.sysGuid}-${period.periodGuid}-$index",
                    accountId = account.guid,
                    subjectGuid = subject.sysGuid,
                    subjectName = subject.name,
                    periodGuid = period.periodGuid,
                    periodName = period.name,
                    mark = period.mark?.value?.takeIf { it > 0 },
                    average = period.average,
                    count = period.count,
                )
            }
        }
        if (totals.isNotEmpty()) db.periodTotalDao().upsertAll(totals)

        val bells = seed.lessonTimes.mapIndexed { index, bell ->
            BellEntity(
                accountId = account.guid,
                number = bell.numberName.filter { it.isDigit() }.toIntOrNull() ?: (index + 1),
                name = bell.numberName,
                start = bell.timeBegin,
                end = bell.timeEnd,
            )
        }
        if (bells.isNotEmpty()) db.bellDao().upsertAll(bells)

        // Демо-заметки: показывают, как выглядят записи, дела и ссылки.
        if (db.noteDao().observeAll(account.guid).first().isEmpty()) {
            val demoNotes = listOf(
                Triple(
                    "Подготовка к контрольной",
                    "Повторить формулы по физике и решить задачи 245–248.",
                    0,
                ),
                Triple(
                    "Формулы по физике",
                    "Кинематика: s = v₀t + at²/2, v = v₀ + at. Повторить перед самостоятельной работой.",
                    0,
                ),
                Triple(
                    "Конспект по биологии",
                    "§ 14: строение клетки, органоиды и их функции. Заполнить таблицу в тетради.",
                    0,
                ),
                Triple(
                    "Что принести на ИЗО",
                    "Акварель, кисти и альбом формата А4. Не забыть сдать работу до пятницы.",
                    1,
                ),
                Triple(
                    "Идея для проекта",
                    "Сделать приложение-дневник с офлайн-режимом и виджетами на главный экран.",
                    2,
                ),
            )
            demoNotes.forEachIndexed { index, (title, body, noteKind) ->
                db.noteDao().upsert(
                    NoteEntity(
                        id = "demo-note-$index",
                        accountId = account.guid,
                        title = title,
                        body = body,
                        subjectGuid = "",
                        subjectName = "",
                        kind = noteKind,
                        pinned = index == 0,
                        createdAt = now - index * 86_400_000L,
                        updatedAt = now - index * 3_600_000L,
                    ),
                )
            }
        }

        db.syncMetaDao().upsert(
            SyncMetaEntity(
                id = "${account.guid}-last_sync",
                accountId = account.guid,
                key = "last_sync",
                value = now.toString(),
                updatedAt = now,
            ),
        )
    }

    private suspend fun clearAllDemoData() {
        db.lessonDao().deleteAccount(DemoConfig.GUID)
        db.gradeDao().deleteAccount(DemoConfig.GUID)
        db.subjectDao().deleteAccount(DemoConfig.GUID)
        db.periodDao().deleteAccount(DemoConfig.GUID)
        db.periodTotalDao().deleteAccount(DemoConfig.GUID)
        db.homeworkStateDao().deleteAccount(DemoConfig.GUID)
        db.noteDao().deleteAccount(DemoConfig.GUID)
        db.teacherNoteDao().deleteAccount(DemoConfig.GUID)
        db.subjectConfigDao().deleteAccount(DemoConfig.GUID)
        db.gradeHistoryDao().deleteAccount(DemoConfig.GUID)
        db.bellDao().deleteAccount(DemoConfig.GUID)
        db.archiveDao().deleteAccount(DemoConfig.GUID)
        db.syncMetaDao().deleteAccount(DemoConfig.GUID)
    }

    private fun loadSeed(): DemoSeed {
        val text = context.assets.open(DemoConfig.ASSET).bufferedReader().use { it.readText() }
        return AppJson.instance.decodeFromString(DemoSeed.serializer(), text)
    }

    private fun LessonDto.toEntity(accountId: String): LessonEntity {
        val resolved = resolveDate(date)
        val numberValue = number.filter { it.isDigit() }.toIntOrNull() ?: 0
        val marksJoined = marks.mapNotNull { mark ->
            mark.shortName.ifBlank { mark.value.takeIf { it > 0 }?.toString().orEmpty() }
                .takeIf { it.isNotBlank() }
        }.joinToString("|")
        val absencesJoined = absences.mapNotNull { it.shortName.takeIf { value -> value.isNotBlank() } }
            .joinToString("|")
        val control = listOf(gradeType, topic).any { value ->
            value.contains("контроль", ignoreCase = true) ||
                value.contains("самостоятельн", ignoreCase = true)
        }
        return LessonEntity(
            id = journalGuid.ifBlank { "demo-$resolved-$numberValue-$subjectGuid" } + "-" + resolved,
            accountId = accountId,
            date = resolved,
            number = numberValue,
            timeBegin = timeBegin,
            timeEnd = timeEnd,
            subject = subject,
            teacher = teacher,
            cabinet = cabinet,
            topic = topic,
            homework = homework,
            previousHomework = previousHomework?.homework.orEmpty(),
            journalGuid = journalGuid,
            subjectGuid = subjectGuid,
            teacherGuid = teacherGuid,
            gradeType = gradeType,
            marks = marksJoined,
            absences = absencesJoined,
            notes = notes.joinToString("|"),
            controlWork = control,
            isCustom = false,
            changed = gradeType.isNotBlank(),
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun SubjectMarksDto.toGrades(accountId: String, now: Long): List<GradeEntity> =
        marks.mapIndexedNotNull { index, mark ->
            val value = mark.value.takeIf { it > 0 } ?: mark.shortName.trim().toIntOrNull()
                ?: return@mapIndexedNotNull null
            val resolved = resolveDate(mark.date)
            GradeEntity(
                id = mark.sysGuid.takeIf { it.isNotBlank() }
                    ?: "${subjectGuid}-$resolved-$value-$index",
                accountId = accountId,
                subject = subject.ifBlank { journalName },
                subjectGuid = subjectGuid,
                journalGuid = journalGuid,
                teacher = teacher,
                date = resolved,
                value = value,
                weight = mark.weight.takeIf { it > 0.0 } ?: 1.0,
                typeName = mark.longName.ifBlank { mark.gradeTypeName },
                comment = "",
                isNew = runCatching {
                    DateTools.parseDate(resolved)?.let { it >= LocalDate.now().minusDays(7) } ?: false
                }.getOrDefault(false),
                seen = false,
                createdAt = now - index * 1000L,
            )
        }

    private fun weightedAverage(marks: List<MarkDto>): Double {
        var sum = 0.0
        var weight = 0.0
        marks.forEach { mark ->
            val value = mark.value.takeIf { it > 0 } ?: mark.shortName.trim().toIntOrNull() ?: return@forEach
            val w = mark.weight.takeIf { it > 0.0 } ?: 1.0
            sum += value * w
            weight += w
        }
        return if (weight == 0.0) 0.0 else ((sum / weight) * 100).roundToInt() / 100.0
    }

    /** `@-14` → дата 14 дней назад; обычная дата возвращается как есть. */
    private fun resolveDate(raw: String): String {
        val value = raw.trim()
        if (value.startsWith("@")) {
            val offset = value.drop(1).toLongOrNull() ?: 0L
            return DateTools.format(LocalDate.now().plusDays(offset))
        }
        return value.ifBlank { DateTools.format(LocalDate.now()) }
    }
}

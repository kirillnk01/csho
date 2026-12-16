package ru.csho.diary.data.repo

import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import ru.csho.diary.BuildConfig
import ru.csho.diary.core.AppConfig
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.DemoConfig
import ru.csho.diary.data.local.BellEntity
import ru.csho.diary.data.local.CshoDatabase
import ru.csho.diary.data.local.GradeEntity
import ru.csho.diary.data.local.GradeHistoryEntity
import ru.csho.diary.data.local.HomeworkStateEntity
import ru.csho.diary.data.local.LessonEntity
import ru.csho.diary.data.local.PeriodEntity
import ru.csho.diary.data.local.PeriodTotalEntity
import ru.csho.diary.data.local.SubjectEntity
import ru.csho.diary.data.local.SyncMetaEntity
import ru.csho.diary.data.local.toDomain
import ru.csho.diary.data.remote.DiaryApi
import ru.csho.diary.data.remote.MarksParser
import ru.csho.diary.data.remote.AppJson
import ru.csho.diary.data.remote.DebugLogManager
import ru.csho.diary.data.remote.maskSensitiveData
import ru.csho.diary.data.remote.dto.LessonDto
import ru.csho.diary.data.remote.dto.MarkDto
import ru.csho.diary.data.remote.dto.SubjectMarksDto
import ru.csho.diary.domain.model.Account
import ru.csho.diary.domain.model.BellTime
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.HomeworkStatus
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.PeriodTotal
import ru.csho.diary.domain.model.Role
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.domain.model.SyncResult
import ru.csho.diary.domain.model.SyncState
import ru.csho.diary.domain.model.kind
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Результат загрузки `journals/marksbyperiod` за конкретный период.
 * Нужен ViewModel'и экрана «Оценки», чтобы показать, что именно запросили.
 */
data class PeriodMarksLoad(
    val success: Boolean,
    val subjects: Int = 0,
    val marks: Int = 0,
    val from: String = "",
    val to: String = "",
    val message: String = "",
    /**
     * SYS_GUID периода, за который сделан запрос. По нему UI понимает,
     * к какому периоду относится [markIds].
     */
    val periodSysGuid: String = "",
    /**
     * ID ровно тех отметок, которые сервер вернул за этот период.
     * Это «белый список»: сервер уже сам решил, какие оценки входят в
     * четверть, поэтому UI не должен повторно отсекать их по дате.
     */
    val markIds: Set<String> = emptySet(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryRepository(
    private val db: CshoDatabase,
    private val api: DiaryApi,
    private val auth: AuthRepository,
    private val network: NetworkMonitor,
) {
    private val _syncState = MutableStateFlow(SyncState())
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    /** Кэш «ДЗ на следующий урок», чтобы не дёргать сеть на каждую рекомпозицию. */
    private val nextHomeworkCache = mutableMapOf<String, String?>()
    private val nextHomeworkCacheMutex = Mutex()

    private companion object {
        const val NEXT_HOMEWORK_LOOKAHEAD_DAYS = 14
    }

    init {
        _syncState.value = SyncState(online = network.online.value)
    }

    private fun account(): Account? = auth.currentBlocking()

    val lessonsToday: Flow<List<Lesson>> = lessonFlow(DateTools.todayString())
    val lessonsTomorrow: Flow<List<Lesson>> = lessonFlow(DateTools.format(DateTools.tomorrow()))

    fun lessons(dates: List<String>): Flow<List<Lesson>> =
        auth.activeAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyList())
            } else {
                combine(
                    db.lessonDao().observeDays(account.guid, dates),
                    db.homeworkStateDao().observeAll(account.guid),
                ) { lessons, states ->
                    val byId = states.associateBy { it.lessonId }
                    lessons.map { it.toDomain(byId[it.id]) }
                }
            }
        }

    fun lessonFlow(date: String): Flow<List<Lesson>> =
        auth.activeAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyList())
            } else {
                combine(
                    db.lessonDao().observeDay(account.guid, date),
                    db.homeworkStateDao().observeAll(account.guid),
                ) { lessons, states ->
                    val byId = states.associateBy { it.lessonId }
                    lessons.map { it.toDomain(byId[it.id]) }
                }
            }
        }

    fun weekFlow(anchor: LocalDate): Flow<List<Lesson>> {
        val monday = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
        val dates = (0..6).map { DateTools.format(monday.plusDays(it.toLong())) }
        return lessons(dates)
    }

    fun allGrades(): Flow<List<Grade>> = accountFlow { guid ->
        db.gradeDao().observeAll(guid).map { list -> list.map { it.toDomain() } }
    }

    fun newGrades(): Flow<List<Grade>> = accountFlow { guid ->
        db.gradeDao().observeNew(guid).map { list -> list.map { it.toDomain() } }
    }

    fun subjects(): Flow<List<Subject>> = accountFlow { guid ->
        combine(
            db.subjectDao().observeAll(guid),
            db.subjectConfigDao().observeAll(guid),
            db.gradeDao().observeAll(guid),
        ) { subjects, configs, grades ->
            val byGuid = configs.associateBy { it.subjectGuid }
            val gradesBySubject = grades
                .filter { it.subjectGuid.isNotBlank() }
                .groupBy { it.subjectGuid }
            val gradesByName = grades
                .filter { it.subject.isNotBlank() }
                .groupBy { normalizeSubjectName(it.subject) }
            val known = subjects.associateBy { it.subjectGuid }
            // Если таблица subjects почему-то пуста/неполная, но оценки уже
            // пришли — предмет всё равно обязан появиться в списке.
            val fromGrades = gradesBySubject
                .filterKeys { it !in known }
                .map { (subjectGuid, list) ->
                    val first = list.first()
                    SubjectEntity(
                        id = "$guid-$subjectGuid",
                        accountId = guid,
                        subjectGuid = subjectGuid,
                        name = first.subject.ifBlank { "Предмет" },
                        journalGuid = first.journalGuid,
                        teacher = first.teacher,
                        average = 0.0,
                        serverMark = null,
                        periodName = "",
                        updatedAt = System.currentTimeMillis(),
                    )
                }
            // Один предмет мог прийти под несколькими GUID (старый кэш,
            // разные журналы). Склеиваем по нормализованному названию.
            (subjects + fromGrades)
                .distinctBy { it.subjectGuid }
                .groupBy { normalizeSubjectName(it.name) }
                .map { (nameKey, group) ->
                    val canonical = group.firstOrNull {
                        gradesBySubject[it.subjectGuid]?.isNotEmpty() == true
                    } ?: group.firstOrNull { it.subjectGuid in byGuid } ?: group.first()
                    val config = byGuid[canonical.subjectGuid]
                        ?: group.firstNotNullOfOrNull { byGuid[it.subjectGuid] }
                    val bestName = group
                        .firstNotNullOfOrNull { it.name.trim().takeIf(String::isNotBlank) }
                        ?: canonical.name.ifBlank { "Предмет" }
                    val subjectGrades = group
                        .flatMap { gradesBySubject[it.subjectGuid].orEmpty() }
                        .ifEmpty { gradesByName[nameKey].orEmpty() }
                    canonical.copy(name = bestName).toDomain(config).copy(
                        // AVERAGE из API не используем: средний по MARKS.
                        average = weightedAverageOf(subjectGrades),
                        hidden = group.any { entity ->
                            (byGuid[entity.subjectGuid]?.hidden ?: false)
                        },
                    )
                }
                .sortedBy { it.name.lowercase() }
        }
    }

    /** Ключ для склейки предметов: регистр, «ё» и лишние пробелы не важны. */
    private fun normalizeSubjectName(name: String): String =
        name.trim().lowercase().replace('ё', 'е').replace(Regex("\\s+"), " ")

    /** Средневзвешенное по сохранённым MARKS: WEIGHT null/0 считаем за 1. */
    private fun weightedAverageOf(grades: List<GradeEntity>): Double {
        val active = grades.filterNot { it.isDeleted }
        if (active.isEmpty()) return 0.0
        var sum = 0.0
        var weight = 0.0
        active.forEach { grade ->
            val w = grade.weight.takeIf { it > 0.0 } ?: 1.0
            sum += grade.value * w
            weight += w
        }
        return if (weight == 0.0) 0.0 else sum / weight
    }

    fun periods(): Flow<List<Period>> = accountFlow { guid ->
        db.periodDao().observeAll(guid).map { list -> list.map { it.toDomain() } }
    }

    fun periodTotals(): Flow<List<PeriodTotal>> = accountFlow { guid ->
        db.periodTotalDao().observeAll(guid).map { list -> list.map { it.toDomain() } }
    }

    fun bells(): Flow<List<BellTime>> = accountFlow { guid ->
        db.bellDao().observeAll(guid).map { list -> list.map { it.toDomain() } }
    }

    fun homeworkStates(): Flow<Map<String, HomeworkStateEntity>> =
        auth.activeAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyMap())
            } else {
                db.homeworkStateDao().observeAll(account.guid)
                    .map { list -> list.associateBy { it.lessonId } }
            }
        }

    private fun <T> accountFlow(block: (String) -> Flow<List<T>>): Flow<List<T>> =
        auth.activeAccount.flatMapLatest { account ->
            if (account == null) flowOf(emptyList()) else block(account.guid)
        }

    suspend fun markGradesSeen() {
        val account = account() ?: return
        db.gradeDao().markAllSeen(account.guid)
    }

    suspend fun setHomework(
        lesson: Lesson,
        status: HomeworkStatus,
        note: String = lesson.homeworkNote,
        photoUri: String = lesson.homeworkPhoto,
    ) {
        val account = account() ?: return
        db.homeworkStateDao().upsert(
            HomeworkStateEntity(
                lessonId = lesson.id,
                accountId = account.guid,
                status = status.code,
                note = note,
                photoUri = photoUri,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveHomeworkNote(lesson: Lesson, note: String, photoUri: String = lesson.homeworkPhoto) {
        setHomework(lesson, lesson.status, note, photoUri)
    }

    suspend fun addCustomLesson(
        date: String,
        number: Int,
        subject: String,
        cabinet: String,
        timeBegin: String,
        timeEnd: String,
        homework: String,
    ): Boolean {
        val account = account() ?: return false
        val id = "custom-${UUID.randomUUID()}"
        db.lessonDao().upsert(
            LessonEntity(
                id = id,
                accountId = account.guid,
                date = date,
                number = number,
                timeBegin = timeBegin,
                timeEnd = timeEnd,
                subject = subject,
                teacher = "",
                cabinet = cabinet,
                topic = "",
                homework = homework,
                previousHomework = "",
                journalGuid = "",
                subjectGuid = "custom-${subject.hashCode()}",
                teacherGuid = "",
                gradeType = "",
                marks = "",
                absences = "",
                notes = "",
                controlWork = false,
                isCustom = true,
                changed = true,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    suspend fun removeCustomLesson(id: String) {
        db.lessonDao().deleteCustom(id)
    }

    /**
     * Тема урока для оценки: ищем урок того же предмета в тот же день.
     * Если день ещё не загружен в локальный кэш, один раз пробуем
     * обновить его через портал (только когда есть сеть).
     */
    suspend fun lessonTopicForGrade(grade: Grade): String? {
        val account = account() ?: return null
        findTopic(account.guid, grade)?.let { return it }
        if (account.guid == DemoConfig.GUID || !network.online.value) return null
        val date = DateTools.parseDate(grade.date) ?: return null
        runCatching { refreshDayInternal(date) }
        return findTopic(account.guid, grade)
    }

    private suspend fun findTopic(accountId: String, grade: Grade): String? =
        db.lessonDao().day(accountId, grade.date)
            .filter { it.topic.isNotBlank() && matchesGrade(it, grade) }
            .maxByOrNull { lesson ->
                var score = 0
                if (grade.subjectGuid.isNotBlank() && lesson.subjectGuid == grade.subjectGuid) score += 4
                if (grade.journalGuid.isNotBlank() && lesson.journalGuid == grade.journalGuid) score += 2
                if (lesson.subject.equals(grade.subject, ignoreCase = true)) score += 1
                if (grade.typeName.isNotBlank() &&
                    lesson.gradeType.equals(grade.typeName, ignoreCase = true)
                ) {
                    score += 1
                }
                score
            }
            ?.topic
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    private fun matchesGrade(lesson: LessonEntity, grade: Grade): Boolean =
        (grade.subjectGuid.isNotBlank() && lesson.subjectGuid == grade.subjectGuid) ||
            (grade.journalGuid.isNotBlank() && lesson.journalGuid == grade.journalGuid) ||
            lesson.subject.equals(grade.subject, ignoreCase = true)

    suspend fun refreshDay(date: String): Boolean =
        refreshDayInternal(DateTools.parseDate(date) ?: LocalDate.now())

    private suspend fun refreshDayInternal(date: LocalDate): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true
        val key = DateTools.format(date)
        return try {
            val response = api.diaryDay(
                buildJsonObject {
                    put("apikey", JsonPrimitive(account.apikey.ifBlank { AppConfig.PUBLIC_API_KEY }))
                    put("guid", JsonPrimitive(account.guid))
                    put("date", JsonPrimitive(key))
                },
            )
            if (!response.success) return false
            val lessons = response.data.orEmpty().map { it.toEntity(account.guid, key) }
            val custom = db.lessonDao().day(account.guid, key).filter { it.isCustom }
            db.lessonDao().deleteRemoteDay(account.guid, key)
            db.lessonDao().upsertAll(lessons + custom)
            touch("day:$key")
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * ДЗ, заданное К следующему уроку того же предмета.
     *
     * В портале `HOMEWORK` урока — это задание к следующему уроку, но иногда
     * оно пустое. Тогда берём `HOMEWORK_PREVIOUS` следующего урока: именно
     * это задание должно быть выполнено к нему.
     *
     * 1. ищем ближайший урок в уже загруженной неделе;
     * 2. точечно обновляем `journals/diaryday` на дату этого урока;
     * 3. если в неделе следующего урока нет — фоном проверяем следующие дни
     *    (до двух недель), пока не найдём тот же предмет.
     *
     * Возвращает текст ДЗ. Пустая строка означает «урок найден, но ДЗ нет»;
     * `null` — следующий урок не найден (или не удалось определить).
     */
    suspend fun findNextHomework(lesson: Lesson, week: List<Lesson>): String? {
        val account = account() ?: return null
        val cacheKey = "${account.guid}|${lesson.id}|${lesson.date}|${lesson.number}"
        nextHomeworkCacheMutex.withLock {
            if (nextHomeworkCache.containsKey(cacheKey)) return nextHomeworkCache[cacheKey]
        }
        val result = computeNextHomework(account, lesson, week)
        nextHomeworkCacheMutex.withLock { nextHomeworkCache[cacheKey] = result }
        return result
    }

    private suspend fun computeNextHomework(
        account: Account,
        lesson: Lesson,
        week: List<Lesson>,
    ): String? {
        val currentDate = DateTools.parseDate(lesson.date) ?: return null
        val known = week.asSequence()
            .filter { it.id != lesson.id }
            .filter { sameSubject(it, lesson) }
            .filter { candidate ->
                val date = DateTools.parseDate(candidate.date) ?: return@filter false
                date.isAfter(currentDate) ||
                    (date == currentDate && candidate.number > lesson.number)
            }
            .minWithOrNull(
                compareBy(
                    { DateTools.parseDate(it.date) ?: LocalDate.MAX },
                    { it.number },
                ),
            )

        if (known != null) {
            val date = DateTools.parseDate(known.date) ?: return known.previousHomework
            // Точечный запрос именно на дату следующего урока: в кэше недели
            // ДЗ могло устареть или отсутствовать.
            if (account.guid != DemoConfig.GUID) refreshDayInternal(date)
            val fresh = db.lessonDao().day(account.guid, DateTools.format(date))
                .filter { sameSubject(it, lesson) }
                .filter { it.number > lesson.number || date.isAfter(currentDate) }
                .minByOrNull { it.number }
            return fresh?.previousHomework ?: known.previousHomework
        }

        if (account.guid == DemoConfig.GUID) return null

        // Следующего урока нет в загруженной неделе — проверяем дни вперёд.
        var date = currentDate.plusDays(1)
        repeat(NEXT_HOMEWORK_LOOKAHEAD_DAYS) {
            refreshDayInternal(date)
            val next = db.lessonDao().day(account.guid, DateTools.format(date))
                .filter { sameSubject(it, lesson) }
                .minByOrNull { it.number }
            if (next != null) return next.previousHomework
            date = date.plusDays(1)
        }
        return null
    }

    private fun sameSubject(candidate: Lesson, lesson: Lesson): Boolean =
        if (lesson.subjectGuid.isNotBlank() && candidate.subjectGuid.isNotBlank()) {
            candidate.subjectGuid == lesson.subjectGuid
        } else {
            candidate.subject.equals(lesson.subject, ignoreCase = true)
        }

    private fun sameSubject(candidate: LessonEntity, lesson: Lesson): Boolean =
        if (lesson.subjectGuid.isNotBlank() && candidate.subjectGuid.isNotBlank()) {
            candidate.subjectGuid == lesson.subjectGuid
        } else {
            candidate.subject.equals(lesson.subject, ignoreCase = true)
        }

    private suspend fun refreshTeacherScheduleInternal(date: LocalDate): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true
        if (account.role != Role.TEACHER) return false
        val key = DateTools.format(date)
        return try {
            val response = api.teacherScheduleDay(
                buildJsonObject {
                    put("apikey", JsonPrimitive(account.apikey.ifBlank { AppConfig.PUBLIC_API_KEY }))
                    put("guid", JsonPrimitive(account.guid))
                    put("date", JsonPrimitive(key))
                },
            )
            if (!response.success) return false
            val lessons = mutableListOf<LessonEntity>()
            response.data.orEmpty().forEach { day ->
                day.lessonTimes.forEach { time ->
                    time.lessons.forEachIndexed { index, lesson ->
                        lessons += LessonEntity(
                            id = "ts-$key-${time.number}-$index-${lesson.lessonGuid}",
                            accountId = account.guid,
                            date = key,
                            number = time.number,
                            timeBegin = time.timeBegin,
                            timeEnd = time.timeEnd,
                            subject = lesson.subject,
                            teacher = lesson.teacher,
                            cabinet = lesson.cabinet,
                            topic = lesson.journalName,
                            homework = "",
                            previousHomework = "",
                            journalGuid = lesson.journalGuid,
                            subjectGuid = lesson.subject.ifBlank { lesson.lessonGuid },
                            teacherGuid = lesson.teacherGuid,
                            gradeType = "",
                            marks = lesson.grades.joinToString("|") { it.name },
                            absences = "",
                            notes = "",
                            controlWork = false,
                            isCustom = false,
                            changed = false,
                            updatedAt = System.currentTimeMillis(),
                        )
                    }
                }
            }
            db.lessonDao().upsertAll(lessons)
            touch("day:$key")
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun refreshMarks(
        from: LocalDate = DateTools.academicYearStart(),
        to: LocalDate = DateTools.academicYearEnd(),
    ): Boolean = refreshMarksInternal(from, to)

    /**
     * Оценки строго за выбранный период. Даты берём из `allperiods`
     * (DATE_BEGIN / DATE_END), а не «последние N дней». Если период
     * сохранился с пустыми/битыми датами — падаем на текущий учебный год.
     */
    suspend fun refreshMarksForPeriod(period: Period): Boolean {
        val from = DateTools.parseDate(period.dateBegin) ?: DateTools.academicYearStart()
        val to = DateTools.parseDate(period.dateEnd) ?: DateTools.academicYearEnd()
        return refreshMarksInternal(from, to)
    }

    /**
     * Основной путь экрана «Оценки»: один запрос `journals/marksbyperiod`
     * строго за выбранную четверть.
     *
     * Порядок важен:
     * 1. Заново читаем `journals/allperiods`, чтобы взять СВЕЖИЕ `DATE_BEGIN`
     *    и `DATE_END` (в кэше могли остаться даты прошлого года — из-за них
     *    часть предметов выглядела пустой).
     * 2. Запрашиваем `marksbyperiod` с `apikey`, `guid`, `from`, `to`
     *    в формате `dd.MM.yyyy`.
     * 3. Сохраняем только актуальные MARKS и удаляем из этого диапазона
     *    отметки, которых в свежем ответе больше нет.
     *
     * `periodmarks` здесь не участвует: он отдаёт лишь итоговые MARK/AVERAGE
     * и закэширован сервером (`actuality`), поэтому для списка оценок негоден.
     */
    suspend fun loadPeriodMarks(
        period: Period,
        refreshPeriods: Boolean = true,
    ): PeriodMarksLoad {
        val account = account() ?: return PeriodMarksLoad(false, message = "Нет аккаунта")
        if (account.guid == DemoConfig.GUID) return PeriodMarksLoad(true)

        // 1. Свежие границы периода (если вызывающий уже обновил allperiods —
        // не дублируем сетевой запрос).
        if (refreshPeriods) refreshPeriodsInternal()
        val fresh = db.periodDao().all(account.guid).firstOrNull { stored ->
            stored.sysGuid == period.sysGuid ||
                (period.periodGuid.isNotBlank() && stored.periodGuid == period.periodGuid) ||
                stored.name.equals(period.name, ignoreCase = true)
        }
        val from = DateTools.parseDate(fresh?.dateBegin ?: period.dateBegin)
            ?: DateTools.academicYearStart()
        val to = DateTools.parseDate(fresh?.dateEnd ?: period.dateEnd)
            ?: DateTools.academicYearEnd()

        val fromText = DateTools.format(from)
        val toText = DateTools.format(to)
        DebugLogManager.log(
            "Оценки/запрос",
            buildString {
                appendLine("marksbyperiod для «${period.name.ifBlank { "период" }}»")
                appendLine("Выбранный период: ${period.dateBegin}..${period.dateEnd}")
                appendLine(
                    if (fresh != null) {
                        "allperiods: ${fresh.dateBegin}..${fresh.dateEnd} (sysGuid=${fresh.sysGuid})"
                    } else {
                        "allperiods: период не найден, используем даты выбранного"
                    },
                )
                appendLine("В запрос: from=$fromText, to=$toText")
            },
        )

        // 2. Текущие оценки за четверть.
        val parsed = fetchMarks(account, from, to)
            ?: return PeriodMarksLoad(
                success = false,
                from = fromText,
                to = toText,
                message = "marksbyperiod недоступен",
            )
        val fetchedMarks = parsed.sumOf { it.marks.size }

        // 3. Сохраняем ответ и запоминаем ID ровно этих отметок.
        val savedIds = try {
            persistMarks(account, parsed, from, to)
        } catch (error: Exception) {
            Log.e("API_DEBUG", "Не удалось сохранить оценки периода", error)
            DebugLogManager.log("Оценки/ошибка", "Не удалось сохранить оценки периода: ${error.message}")
            return PeriodMarksLoad(
                success = false,
                from = fromText,
                to = toText,
                message = "Не удалось сохранить оценки",
            )
        }

        return PeriodMarksLoad(
            success = true,
            subjects = parsed.size,
            marks = fetchedMarks,
            from = fromText,
            to = toText,
            periodSysGuid = period.sysGuid,
            markIds = savedIds,
        )
    }

    /**
     * «Год» — это НЕ один длинный запрос `marksbyperiod`, а объединение
     * ответов по периодам учебного года.
     *
     * Официальный клиент тоже никогда не просит отметки за весь год сразу:
     * он запрашивает `journals/marksbyperiod` строго за `DATE_BEGIN..DATE_END`
     * каждого периода (`SubjMarksFragment.showPeriodMarks`). Длинный диапазон
     * сервер может вернуть неполным, и тогда «Год» показывал меньше оценок,
     * чем сумма четвертей.
     */
    suspend fun refreshAllMarks(refreshPeriods: Boolean = true): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true
        if (refreshPeriods) refreshPeriodsInternal()

        val yearFrom = DateTools.academicYearStart()
        val yearTo = DateTools.academicYearEnd()
        val periods = db.periodDao().all(account.guid)
            .map { it.toDomain() }
            .filter { it.kind() != PeriodKind.YEAR }
            .filter { period ->
                val begin = DateTools.parseDate(period.dateBegin) ?: return@filter false
                val end = DateTools.parseDate(period.dateEnd) ?: return@filter false
                !end.isBefore(yearFrom) && !begin.isAfter(yearTo)
            }
            .distinctBy { it.sysGuid.ifBlank { it.periodGuid.ifBlank { it.name } } }
            .sortedBy { DateTools.parseDate(it.dateBegin) ?: LocalDate.MAX }

        // Четверти не пересекаются. Полугодия дублируют те же отметки,
        // поэтому берём их только если четвертей/триместров нет.
        val quarters = periods.filter { it.kind() == PeriodKind.QUARTER }
        val chosen = quarters
            .ifEmpty { periods.filter { it.kind() == PeriodKind.SEMESTER } }
            .ifEmpty { periods }

        var success = false
        var subjects = 0
        var marks = 0
        val collected = mutableListOf<SubjectMarksDto>()
        chosen.forEach { period ->
            val from = DateTools.parseDate(period.dateBegin) ?: return@forEach
            val to = DateTools.parseDate(period.dateEnd) ?: return@forEach
            val parsed = fetchMarks(account, from, to) ?: return@forEach
            if (parsed.isEmpty()) return@forEach
            subjects += parsed.size
            marks += parsed.sumOf { it.marks.size }
            collected += parsed
        }

        // Пишем ОДНИМ батчем за весь год: так средний балл предмета
        // считается по всем отметкам, а не по последней четверти.
        if (collected.isNotEmpty()) {
            success = runCatching {
                persistMarks(account, MarksParser.mergeSubjects(collected), yearFrom, yearTo)
            }.onFailure { error ->
                Log.e("API_DEBUG", "Не удалось сохранить оценки за учебный год", error)
                DebugLogManager.log(
                    "Оценки/ошибка",
                    "Не удалось сохранить оценки за год: ${error.message}",
                )
            }.isSuccess
        }

        DebugLogManager.log(
            "Оценки/год",
            buildString {
                appendLine(
                    "«Год» = сумма периодов: ${chosen.size} " +
                        "(${chosen.joinToString { it.name.ifBlank { it.sysGuid } }})",
                )
                appendLine("Предметов: $subjects, оценок: $marks")
                append("Записано успешно: ${if (success) "да" else "нет"}")
            },
        )

        if (!success) {
            // Страховка: периодов нет или они битые — один запрос за год.
            success = refreshMarksInternal(yearFrom, yearTo)
        }
        return success
    }

    private suspend fun refreshMarksInternal(from: LocalDate, to: LocalDate): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true

        // Основной запрос — за переданный диапазон (четверть или год).
        val primary = fetchMarks(account, from, to) ?: return false

        // Диагностика и самолечение: если сервер вернул предметы, но ни
        // одной отметки, повторяем запрос строго за текущий учебный год.
        // Это отсекает ошибки в DATE_BEGIN/DATE_END из allperiods.
        val yearFrom = DateTools.academicYearStart()
        val yearTo = DateTools.academicYearEnd()
        val fallback = if (
            primary.none { it.marks.isNotEmpty() } &&
            (from != yearFrom || to != yearTo)
        ) {
            if (BuildConfig.DEBUG) {
                Log.d(
                    "API_DEBUG",
                    "marksbyperiod: 0 marks for ${DateTools.format(from)}..${DateTools.format(to)}, " +
                        "retry ${DateTools.format(yearFrom)}..${DateTools.format(yearTo)}",
                )
            }
            fetchMarks(account, yearFrom, yearTo)
        } else {
            null
        }

        val useFallback = fallback != null &&
            (fallback.any { it.marks.isNotEmpty() } || primary.isEmpty())
        val parsed = if (useFallback) fallback.orEmpty() else primary
        val rangeFrom = if (useFallback) yearFrom else from
        val rangeTo = if (useFallback) yearTo else to

        return try {
            persistMarks(account, parsed, rangeFrom, rangeTo)
            true
        } catch (error: Exception) {
            Log.e("API_DEBUG", "Не удалось сохранить оценки", error)
            false
        }
    }

    /**
     * Один запрос `journals/marksbyperiod`. Возвращает null только при
     * сетевой/серверной ошибке; пустой список — валидный ответ.
     */
    private suspend fun fetchMarks(
        account: Account,
        from: LocalDate,
        to: LocalDate,
    ): List<SubjectMarksDto>? {
        val body = buildJsonObject {
            put("apikey", JsonPrimitive(account.apikey.ifBlank { AppConfig.PUBLIC_API_KEY }))
            put("guid", JsonPrimitive(account.guid))
            put("from", JsonPrimitive(DateTools.format(from)))
            put("to", JsonPrimitive(DateTools.format(to)))
        }
        if (BuildConfig.DEBUG) {
            Log.d("API_DEBUG", "URL: ${AppConfig.BASE_URL}journals/marksbyperiod")
            Log.d("API_DEBUG", "Body: ${maskSensitiveData(body.toString())}")
        }
        DebugLogManager.log(
            "Оценки/запрос",
            "marksbyperiod: from=${DateTools.format(from)}, to=${DateTools.format(to)}",
        )
        return try {
            val root = api.marksByPeriodRaw(body)
            if (BuildConfig.DEBUG) {
                Log.d("API_DEBUG", "Response: ${maskSensitiveData(root.toString())}")
            }
            val parsed = MarksParser.parseMarksResponse(root)
            val subjects = parsed?.size ?: 0
            val marks = parsed?.sumOf { it.marks.size } ?: 0
            if (BuildConfig.DEBUG) {
                Log.d(
                    "API_DEBUG",
                    "Parsed: subjects=$subjects, marks=$marks",
                )
            }
            val breakdown = parsed.orEmpty()
                .filter { it.marks.isNotEmpty() }
                .take(15)
                .joinToString("; ") { subject ->
                    "${subject.subject.ifBlank { subject.subjectGuid }}: ${subject.marks.size}"
                }
            DebugLogManager.log(
                "Оценки/ответ",
                buildString {
                    appendLine(
                        "Пришло до фильтрации: предметов=$subjects, оценок=$marks " +
                            "(${DateTools.format(from)}..${DateTools.format(to)})",
                    )
                    if (breakdown.isNotBlank()) append("По предметам: $breakdown")
                }.trimEnd(),
            )
            parsed
        } catch (error: Exception) {
            Log.e(
                "API_DEBUG",
                "marksbyperiod failed for ${DateTools.format(from)}..${DateTools.format(to)}",
                error,
            )
            DebugLogManager.log(
                "Оценки/ошибка",
                "marksbyperiod ${DateTools.format(from)}..${DateTools.format(to)}: " +
                    (error.message ?: error.javaClass.simpleName),
            )
            null
        }
    }

    /**
     * Сериализация записи оценок.
     *
     * При холодном старте оценки пишут два пути одновременно: `syncEverything`
     * (WorkManager/старт приложения) и `ensureLoaded` экрана «Оценки». Раньше
     * оба читали пустую таблицу, не видели конкурента и вставляли один и тот
     * же список — каждая оценка появлялась дважды. Мьютекс + транзакция
     * убирают эту гонку, а стабильные ID (см. `mapGrades`) не дают одному и
     * тому же ответу за год и за четверть создать разные строки.
     */
    private val marksPersistMutex = Mutex()

    private suspend fun persistMarks(
        account: Account,
        parsed: List<SubjectMarksDto>,
        from: LocalDate,
        to: LocalDate,
    ): Set<String> = marksPersistMutex.withLock {
        // Запрос за четверть не должен затирать средний балл за год.
        val coversYear = to.toEpochDay() - from.toEpochDay() >= 180
        val now = System.currentTimeMillis()
        db.withTransaction {
            // Читаем таблицу ВНУТРИ транзакции: иначе параллельная запись
            // между чтением и вставкой снова порождает дубликаты.
            val existingRows = db.gradeDao().all(account.guid)
            val existing = existingRows.associateBy { it.id }
            val existingSubjects = db.subjectDao().all(account.guid).associateBy { it.subjectGuid }
            val grades = mutableListOf<GradeEntity>()
            val subjects = mutableListOf<SubjectEntity>()
            // Один аллокатор на весь батч: счётчик копий НЕ сбрасывается
            // между предметами/журналами.
            val ids = GradeIdAllocator(account.guid)
            val matchedOldIds = mutableSetOf<String>()
            val correctedOldIds = mutableSetOf<String>()
            parsed.forEach { subject ->
                // Диагностика: сколько отметок реально пришло в парсер ДО
                // записи в Room. Если в сыром ответе 14, а здесь 6 — проблема
                // в разборе API, а не в фильтре/БД.
                DebugLogManager.log(
                    "Оценки/запись",
                    "Из API «${subject.subject.ifBlank { subject.subjectGuid }}»: " +
                        "${subject.marks.size} шт. = ${subject.marks.map { it.value }}, " +
                        "даты = ${subject.marks.map { it.date }}",
                )
                grades += mapGrades(
                    accountId = account.guid,
                    subject = subject,
                    existing = existing,
                    existingRows = existingRows,
                    matchedOldIds = matchedOldIds,
                    correctedOldIds = correctedOldIds,
                    now = now,
                    ids = ids,
                )
                if (subject.subjectGuid.isNotBlank()) {
                    val average = weightedAverage(subject.marks)
                    val previous = existingSubjects[subject.subjectGuid]
                    subjects += SubjectEntity(
                        id = account.guid + "-" + subject.subjectGuid,
                        accountId = account.guid,
                        subjectGuid = subject.subjectGuid,
                        name = subject.subject.ifBlank { subject.journalName }.ifBlank {
                            previous?.name ?: "Предмет"
                        },
                        journalGuid = subject.journalGuid,
                        teacher = subject.teacher.ifBlank { previous?.teacher.orEmpty() },
                        average = if (subject.marks.isNotEmpty() && (previous == null || coversYear)) {
                            average
                        } else {
                            previous?.average ?: 0.0
                        },
                        serverMark = previous?.serverMark,
                        periodName = previous?.periodName.orEmpty(),
                        updatedAt = now,
                    )
                }
            }
            if (grades.isNotEmpty()) {
                // 1. Проверка коллизий ДО записи. При правильном аллокаторе
                //    их быть не должно; если появились — показываем, какие
                //    именно оценки «слиплись».
                val collisions = GradeIdAllocator.duplicates(grades.map { it.id })
                if (collisions.isNotEmpty()) {
                    DebugLogManager.log(
                        "Оценки/коллизии",
                        buildString {
                            appendLine("ДО записи: ${collisions.size} ID встречаются повторно")
                            grades.filter { it.id in collisions }
                                .take(40)
                                .forEach { grade ->
                                    appendLine(
                                        "  ${grade.id} → ${grade.subject} " +
                                            "${grade.date} = ${grade.value}",
                                    )
                                }
                        }.trimEnd(),
                    )
                }
                // 2. Страховка: даже при коллизии не теряем строку — второй
                //    экземпляр получает суффикс. В норме не срабатывает.
                val uniqueGrades = dedupeById(grades)
                if (uniqueGrades.size != grades.size) {
                    DebugLogManager.log(
                        "Оценки/коллизии",
                        "Разведено суффиксом: ${grades.size - uniqueGrades.size}",
                    )
                }
                // 3. Обновляем/добавляем ровно то, что вернул сервер.
                db.gradeDao().upsertAll(uniqueGrades)
                // 4. Убираем оценки периода, которых сервер больше не отдаёт:
                //    оценку могли удалить на портале. Без этого строка жила в
                //    кэше до ручной очистки. Пустой ответ не чистим — это
                //    может быть сбой сети, а не удаление всех оценок.
                // Старые отметки, ошибочно помеченные новыми прошлыми
                // версиями, считаем просмотренными: иначе бейдж «новых»
                // и красные точки висят неделями.
                db.gradeDao().markOldSeen(
                    account.guid,
                    DateTools.format(LocalDate.now().minusDays(7)),
                )
                if (uniqueGrades.isNotEmpty()) {
                    val keepIds = uniqueGrades.mapTo(HashSet()) { it.id }
                    val staleRows = existingRows.filter { row ->
                        val date = DateTools.parseDate(row.date)
                        date != null && !date.isBefore(from) && !date.isAfter(to) && row.id !in keepIds
                    }
                    // Исправленные оценки: старую строку убираем совсем, чтобы
                    // она не выглядела как «удалённая». Новая строка уже
                    // содержит previousValue и пометку «новая».
                    staleRows.filter { it.id in correctedOldIds }.forEach { stale ->
                        db.gradeDao().delete(stale.id)
                    }
                    // Оценку убрали из дневника: не удаляем строку, а
                    // помечаем isDeleted = true — она останется в «Новых
                    // оценках» с бейджем «Убрана» и в истории.
                    staleRows
                        .filter { it.id !in correctedOldIds && !it.isDeleted }
                        .forEach { stale ->
                            db.gradeDao().upsertAll(
                                listOf(
                                    stale.copy(
                                        isDeleted = true,
                                        isNew = true,
                                        seen = false,
                                        previousValue = stale.value,
                                    ),
                                ),
                            )
                            db.gradeHistoryDao().insert(
                                GradeHistoryEntity(
                                    id = "hist-del-${stale.id}-${now}",
                                    accountId = account.guid,
                                    subject = stale.subject,
                                    oldValue = stale.value,
                                    newValue = 0,
                                    action = "Оценка убрана",
                                    at = now,
                                ),
                            )
                        }
                }
                // 4. Проверка ПОСЛЕ записи: все ли ID реально лежат в Room.
                val savedIds = db.gradeDao().all(account.guid).mapTo(HashSet()) { it.id }
                val missing = uniqueGrades.filter { it.id !in savedIds }
                DebugLogManager.log(
                    "Оценки/запись",
                    buildString {
                        appendLine(
                            "Пришло оценок: ${uniqueGrades.size}, " +
                                "уникальных ID: ${uniqueGrades.map { it.id }.toSet().size}, " +
                                "было в базе: ${existingRows.size}",
                        )
                        appendLine(
                            "Сохранено в Room: ${uniqueGrades.size - missing.size}, " +
                                "не найдено после записи: ${missing.size}",
                        )
                        missing.take(20).forEach { grade ->
                            appendLine(
                                "  ПОТЕРЯНО: ${grade.id} → ${grade.subject} " +
                                    "${grade.date} = ${grade.value}",
                            )
                        }
                    }.trimEnd(),
                )
                // 5. Убираем дубликаты, оставшиеся от старой схемы ID.
                //    Оценки, которых нет в ответе, удаляются только внутри
                //    диапазона запроса (см. шаг 4 выше).
                val removed = removeLegacyDuplicates(existingRows, uniqueGrades, from, to)
                DebugLogManager.log(
                    "Оценки/запись",
                    "Удалено старых дубликатов: $removed",
                )
                grades.clear()
                grades.addAll(uniqueGrades)
            }
            if (subjects.isNotEmpty()) db.subjectDao().upsertAll(subjects)
            recountSubjectAverages(account.guid, now)
            grades
        }.also { touch("marks") }.mapTo(mutableSetOf()) { it.id }
    }

    /**
     * Пересчитывает средний балл предметов по всем оценкам в базе.
     *
     * Раньше средний брался из ответа сервера и обновлялся только при первой
     * загрузке или при запросе за год. Поэтому на главной («Мои предметы» и
     * «Сводка») средний был старым, а в «Оценках» — верным: тот экран считает
     * балл сам по оценкам.
     */
    private suspend fun recountSubjectAverages(accountId: String, now: Long) {
        db.gradeDao().all(accountId)
            .filter { !it.isDeleted && it.subjectGuid.isNotBlank() }
            .groupBy { it.subjectGuid }
            .forEach { (guid, list) ->
                var sum = 0.0
                var weight = 0.0
                list.forEach { grade ->
                    val w = grade.weight.takeIf { it > 0.0 } ?: 1.0
                    sum += grade.value * w
                    weight += w
                }
                if (weight > 0.0) {
                    db.subjectDao().setAverage(accountId, guid, (sum / weight * 100).toInt() / 100.0, now)
                }
            }
    }

    /**
     * Страховка от совпавших ID: второй и последующие экземпляры получают
     * суффикс `#2`, `#3`… Порядок ответа сервера стабилен, поэтому ID
     * остаются воспроизводимыми между запросами.
     */
    private fun dedupeById(items: List<GradeEntity>): List<GradeEntity> {
        val used = HashSet<String>(items.size)
        return items.map { item ->
            if (used.add(item.id)) {
                item
            } else {
                var suffix = 2
                var candidate = "${item.id}#$suffix"
                while (!used.add(candidate)) {
                    suffix++
                    candidate = "${item.id}#$suffix"
                }
                item.copy(id = candidate)
            }
        }
    }

    /**
     * Чистит старые дубликаты одной и той же отметки.
     *
     * Пока ID содержал позицию в ответе, загрузка за год и за четверть
     * создавала для одной оценки разные строки. Теперь ID стабильный, и при
     * совпадении содержимого (`subjectGuid|date|value`) старые строки с
     * другим ID можно безопасно удалить — но только если сервер вернул
     * не меньше копий, чем лежит в базе. Если сервер вернул меньше, ничего
     * не удаляем: лучше показать лишнюю копию, чем потерять оценку.
     */
    private suspend fun removeLegacyDuplicates(
        existing: List<GradeEntity>,
        fresh: List<GradeEntity>,
        from: LocalDate,
        to: LocalDate,
    ): Int {
        if (existing.isEmpty() || fresh.isEmpty()) return 0
        var removed = 0
        val freshIds = fresh.mapTo(HashSet()) { it.id }
        val freshByContent = fresh.groupBy { it.contentKey() }
        val existingInRange = existing.filter { row ->
            val date = DateTools.parseDate(row.date) ?: return@filter false
            !date.isBefore(from) && !date.isAfter(to)
        }
        existingInRange.groupBy { it.contentKey() }.forEach { (key, oldRows) ->
            val freshRows = freshByContent[key] ?: return@forEach
            if (freshRows.size < oldRows.size) return@forEach
            oldRows.forEach { old ->
                if (old.id !in freshIds) {
                    db.gradeDao().delete(old.id)
                    removed++
                }
            }
        }
        return removed
    }

    private fun GradeEntity.contentKey(): String = "$subjectGuid|$date|$value"

    /**
     * Разбор `journals/marksbyperiod`. Портал отдаёт `data` массивом, словарём
     * по GUID, объектом с вложенным `subjects`/`journals`, иногда — плоским
     * списком отметок. Обходим весь ответ рекурсивно и возвращаем ВСЕ
     * предметы: никаких `data.first()` или `data[0]`.
     */
    private suspend fun mapGrades(
        accountId: String,
        subject: SubjectMarksDto,
        existing: Map<String, GradeEntity>,
        existingRows: List<GradeEntity>,
        matchedOldIds: MutableSet<String>,
        correctedOldIds: MutableSet<String>,
        now: Long,
        ids: GradeIdAllocator,
    ): List<GradeEntity> {
        val result = mutableListOf<GradeEntity>()
        subject.marks.forEach { mark ->
            val value = mark.value.takeIf { it > 0 } ?: mark.shortName.trim().toIntOrNull() ?: return@forEach
            val date = mark.date.takeIf { it.isNotBlank() }
                ?.let { raw -> DateTools.parseDate(raw)?.let(DateTools::format) ?: raw }
                ?: DateTools.todayString()
            // Диагностика нестандартных/пустых дат: именно из-за них оценка
            // могла «пропасть» в четверти, оставаясь видимой в «Годе».
            if (mark.date.isBlank()) {
                DebugLogManager.log(
                    "Оценки/дата",
                    "Пустая дата у «${subject.subject.ifBlank { subject.subjectGuid }}», " +
                        "значение $value — сохранена как сегодняшняя ($date)",
                )
            } else if (DateTools.parseDate(mark.date) == null) {
                DebugLogManager.log(
                    "Оценки/дата",
                    "Нераспознанная дата «${mark.date}» у «" +
                        subject.subject.ifBlank { subject.subjectGuid } +
                        "», значение ${mark.value}. Сохранена как есть.",
                )
            }
            // ID обязан быть уникальным для КАЖДОЙ отметки и стабильным между
            // запросами за разные диапазоны. Аллокатор один на весь батч
            // (`persistMarks`), поэтому счётчик копий не сбрасывается между
            // предметами/журналами и коллизий PK в `@Upsert` не возникает.
            val guid = mark.sysGuid.trim().ifBlank { subject.subjectGuid }
            val allocated = ids.allocate(guid, date, value)
            val id = allocated.id
            // Совместимость: строка могла быть сохранена старой версией с ID
            // без accountId. Ищем и её, чтобы не потерять seen/createdAt.
            var previous = existing[id]
                ?: existing[GradeIdAllocator.legacyId(guid, date, value, allocated.occurrence)]
            val typeValue = mark.longName.ifBlank { mark.gradeTypeName }
            // Исправление оценки: ID содержит значение (2 → 3), поэтому
            // ищем прежнюю строку по связке предмет + дата + тип работы.
            if (previous == null || previous.value != value) {
                val candidate = existingRows.firstOrNull { row ->
                    !row.isDeleted &&
                        row.id !in matchedOldIds &&
                        row.subjectGuid == subject.subjectGuid &&
                        row.date == date &&
                        row.value != value &&
                        row.typeName == typeValue
                }
                if (candidate != null) {
                    previous = candidate
                    matchedOldIds += candidate.id
                    correctedOldIds += candidate.id
                }
            }
            val previousValue = previous?.value?.takeIf { it != value }
            val corrected = previousValue != null
            val gradeDate = DateTools.parseDate(mark.date)
            val recent = gradeDate != null && gradeDate >= LocalDate.now().minusDays(7)
            val firstLoad = existing.isEmpty()
            val isNew = when {
                corrected -> true
                previous != null -> (mark.isNew && !previous.isNew) ||
                    (previous.isNew && !previous.seen) ||
                    previous.isDeleted
                firstLoad -> false
                else -> recent
            }
            if (previous == null && isNew) {
                db.gradeHistoryDao().insert(
                    GradeHistoryEntity(
                        id = "hist-$id",
                        accountId = accountId,
                        subject = subject.subject,
                        oldValue = 0,
                        newValue = value,
                        action = "Добавлена оценка",
                        at = now,
                    ),
                )
            } else if (corrected) {
                db.gradeHistoryDao().insert(
                    GradeHistoryEntity(
                        id = "hist-$id-${now}",
                        accountId = accountId,
                        subject = subject.subject,
                        oldValue = previousValue ?: 0,
                        newValue = value,
                        action = "Оценка исправлена",
                        at = now,
                    ),
                )
            }
            result += GradeEntity(
                id = id,
                accountId = accountId,
                subject = subject.subject,
                subjectGuid = subject.subjectGuid,
                journalGuid = subject.journalGuid,
                teacher = subject.teacher,
                date = date,
                value = value,
                weight = mark.weight.takeIf { it > 0.0 } ?: 1.0,
                typeName = typeValue,
                comment = "",
                isNew = isNew,
                seen = if (isNew) false else previous?.seen ?: false,
                createdAt = previous?.createdAt ?: now,
                previousValue = previousValue,
                isDeleted = false,
            )
        }
        return result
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

    suspend fun refreshTotals(): Boolean = refreshTotalsInternal()

    private suspend fun refreshTotalsInternal(): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true
        return try {
            val response = api.periodMarks(
                buildJsonObject {
                    put("apikey", JsonPrimitive(account.apikey.ifBlank { AppConfig.PUBLIC_API_KEY }))
                    put("guid", JsonPrimitive(account.guid))
                },
            )
            if (!response.success) return false
            val items = mutableListOf<PeriodTotalEntity>()
            response.data.orEmpty().forEach { subject ->
                subject.periods.forEachIndexed { index, period ->
                    items += PeriodTotalEntity(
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
            // Полная замена итогов: `periodmarks` кэшируется сервером
            // (`actuality`), поэтому старые строки прошлых периодов не нужны.
            if (response.data != null) db.periodTotalDao().deleteAccount(account.guid)
            if (items.isNotEmpty()) db.periodTotalDao().upsertAll(items)
            touch("totals")
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun refreshPeriods(): Boolean = refreshPeriodsInternal()

    private suspend fun refreshPeriodsInternal(): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true
        return try {
            val response = api.allPeriods(
                buildJsonObject {
                    put("apikey", JsonPrimitive(account.apikey.ifBlank { AppConfig.PUBLIC_API_KEY }))
                    put("guid", JsonPrimitive(account.guid))
                },
            )
            if (!response.success) return false
            val items = response.data.orEmpty().map { period ->
                PeriodEntity(
                    id = "${account.guid}-${period.sysGuid}",
                    accountId = account.guid,
                    sysGuid = period.sysGuid,
                    periodGuid = period.periodGuid,
                    name = period.name,
                    dateBegin = period.dateBegin,
                    dateEnd = period.dateEnd,
                    gradeTypeGuid = period.gradeTypeGuid,
                )
            }
            // Диагностика: ровно то, что вернул allperiods. По этим датам
            // затем строится from/to для marksbyperiod.
            if (items.isNotEmpty()) {
                DebugLogManager.log(
                    "Периоды/allperiods",
                    items.joinToString("\n") { period ->
                        "${period.name}: ${period.dateBegin}..${period.dateEnd}"
                    },
                )
            }
            // Полная синхронизация списка: убираем периоды, которых больше
            // нет в ответе (например, прошлый учебный год), но не трогаем
            // существующие строки — индексы выбранного периода не «прыгают».
            if (response.data != null) {
                if (items.isEmpty()) {
                    db.periodDao().deleteAccount(account.guid)
                } else {
                    db.periodDao().deleteExcept(account.guid, items.map { it.sysGuid })
                }
                db.periodDao().upsertAll(items)
            }
            touch("periods")
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun refreshBells(): Boolean = refreshBellsInternal()

    private suspend fun refreshBellsInternal(): Boolean {
        val account = account() ?: return false
        if (account.guid == DemoConfig.GUID) return true
        return try {
            // `get-lesson-times` принимает ТОЛЬКО guid ученика из DataStore.
            // schoolGuid/год здесь дают 403: сервер не находит пользователя.
            val response = api.lessonTimes(
                buildJsonObject {
                    put("apikey", JsonPrimitive(account.apikey.ifBlank { AppConfig.PUBLIC_API_KEY }))
                    put("guid", JsonPrimitive(account.guid))
                },
            )
            if (!response.success) return false
            val items = response.data.orEmpty().mapIndexed { index, bell ->
                val number = bell.numberName.filter { it.isDigit() }.toIntOrNull() ?: (index + 1)
                BellEntity(
                    accountId = account.guid,
                    number = number,
                    name = bell.numberName,
                    start = "",
                    end = "",
                )
            }
            db.bellDao().upsertAll(items)
            touch("bells")
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun syncEverything(): SyncResult {
        val account = account()
            ?: return SyncResult(false, true, "Нет активного аккаунта")
        if (account.guid == DemoConfig.GUID) {
            val now = System.currentTimeMillis()
            setMeta("last_sync", now.toString())
            _syncState.value = SyncState(
                lastSyncAt = now,
                lastGradesSyncAt = now,
                lastScheduleSyncAt = now,
                online = true,
                message = "",
                syncing = false,
            )
            return SyncResult(true, false, "Демо-данные актуальны", now)
        }
        _syncState.value = _syncState.value.copy(syncing = true, message = "Обновление…")
        val today = LocalDate.now()
        var success = false
        _syncState.value = _syncState.value.copy(syncing = true)
        val days = listOf(today.minusDays(1), today, today.plusDays(1), today.plusDays(2))
        days.forEach { date ->
            success = refreshDayInternal(date) || success
            if (account.role == Role.TEACHER) {
                success = refreshTeacherScheduleInternal(date) || success
            }
        }
        success = refreshPeriodsInternal() || success
        // Оценки тянем строго за текущий учебный год (01.09 — 31.05).
        // `min..max` по всем периодам в базе нельзя: если в кэше остались
        // прошлогодние периоды, диапазон пересекает два учебных года и
        // сервер отдаёт пустой `data`.
        val yearFrom = DateTools.academicYearStart(today)
        val yearTo = DateTools.academicYearEnd(today)
        if (BuildConfig.DEBUG) {
            Log.d(
                "API_DEBUG",
                "sync marks range: ${DateTools.format(yearFrom)}..${DateTools.format(yearTo)}",
            )
        }
        // «Год» = сумма периодов (см. refreshAllMarks), периоды уже обновлены.
        success = refreshAllMarks(refreshPeriods = false) || success
        success = refreshTotalsInternal() || success
        success = refreshBellsInternal() || success
        val now = System.currentTimeMillis()
        if (success) {
            setMeta("last_sync", now.toString())
            _syncState.value = SyncState(
                lastSyncAt = now,
                lastGradesSyncAt = now,
                lastScheduleSyncAt = now,
                online = true,
                message = "",
                syncing = false,
            )
        } else {
            val cachedAt = lastSyncAt()
            _syncState.value = SyncState(
                lastSyncAt = cachedAt,
                lastGradesSyncAt = cachedAt,
                lastScheduleSyncAt = cachedAt,
                online = false,
                message = if (network.online.value) "Сервер недоступен" else "Нет подключения к интернету",
                syncing = false,
            )
        }
        return SyncResult(success, !success, _syncState.value.message, now)
    }

    suspend fun loadSyncState() {
        val cached = lastSyncAt()
        _syncState.value = SyncState(
            lastSyncAt = cached,
            lastGradesSyncAt = cached,
            lastScheduleSyncAt = cached,
            online = network.online.value,
            message = "",
            syncing = false,
        )
    }

    suspend fun lastSyncAt(): Long = db.syncMetaDao().byKey(account()?.guid ?: "", "last_sync")
        ?.value?.toLongOrNull() ?: 0L

    private suspend fun touch(key: String) {
        setMeta("touch:$key", System.currentTimeMillis().toString())
    }

    private suspend fun setMeta(key: String, value: String) {
        val account = account() ?: return
        db.syncMetaDao().upsert(
            SyncMetaEntity(
                id = "${account.guid}-$key",
                accountId = account.guid,
                key = key,
                value = value,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Диагностика сети для экрана «Проблемы с сетью?». */
    suspend fun diagnostics(): List<ru.csho.diary.domain.model.DiagnosticStep> {
        val account = account()
        if (account?.guid == DemoConfig.GUID) {
            return listOf(
                ru.csho.diary.domain.model.DiagnosticStep(
                    "Демо-режим",
                    true,
                    "Локальные данные из assets/demo, сеть не используется",
                ),
                ru.csho.diary.domain.model.DiagnosticStep(
                    "Аккаунт",
                    true,
                    "${account.name} • ${account.grade}",
                ),
                ru.csho.diary.domain.model.DiagnosticStep(
                    "Локальный кэш",
                    lastSyncAt() > 0,
                    "Последняя синхронизация: ${DateTools.humanDateTime(lastSyncAt())}",
                ),
            )
        }
        val steps = mutableListOf<ru.csho.diary.domain.model.DiagnosticStep>()
        steps += ru.csho.diary.domain.model.DiagnosticStep(
            "Интернет",
            network.online.value,
            if (network.online.value) "Соединение активно" else "Нет активного соединения",
        )
        steps += ru.csho.diary.domain.model.DiagnosticStep(
            "Аккаунт",
            account != null,
            account?.let { "${it.name} • ${it.grade}" } ?: "Не выполнен вход",
        )
        if (account != null) {
            val started = System.currentTimeMillis()
            val result = runCatching {
                api.diaryDay(
                    buildJsonObject {
                        put("apikey", JsonPrimitive(account.apikey))
                        put("guid", JsonPrimitive(account.guid))
                        put("date", JsonPrimitive(DateTools.todayString()))
                    },
                )
            }
            val elapsed = System.currentTimeMillis() - started
            steps += ru.csho.diary.domain.model.DiagnosticStep(
                "Дневник",
                result.isSuccess && result.getOrNull()?.success == true,
                if (result.isSuccess) "${elapsed} мс • ${result.getOrNull()?.message.orEmpty()}" else
                    (result.exceptionOrNull()?.message ?: "Ошибка"),
            )
        }
        steps += ru.csho.diary.domain.model.DiagnosticStep(
            "Локальный кэш",
            lastSyncAt() > 0,
            "Последняя синхронизация: ${DateTools.humanDateTime(lastSyncAt())}",
        )
        return steps
    }

    private fun LessonDto.toEntity(accountId: String, dateKey: String): LessonEntity {
        val numberValue = number.filter { it.isDigit() }.toIntOrNull() ?: 0
        val marksJoined = marks.mapNotNull { mark ->
            mark.shortName.ifBlank { mark.value.takeIf { it > 0 }?.toString().orEmpty() }
                .takeIf { it.isNotBlank() }
        }.joinToString("|")
        val absencesJoined = absences.mapNotNull { it.shortName.takeIf { value -> value.isNotBlank() } }
            .joinToString("|")
        val notesJoined = notes.filter { it.isNotBlank() }.joinToString("|")
        val homeworkText = homework.ifBlank { "" }
        val control = listOf(gradeType, topic).any { value ->
            value.contains("контроль", ignoreCase = true) ||
                value.contains("самостоятельн", ignoreCase = true) ||
                value.contains("диктант", ignoreCase = true)
        }
        return LessonEntity(
            id = journalGuid.ifBlank { "d-$dateKey-$numberValue-$subjectGuid" } + "-" + dateKey,
            accountId = accountId,
            date = dateKey,
            number = numberValue,
            timeBegin = timeBegin,
            timeEnd = timeEnd,
            subject = subject,
            teacher = teacher,
            cabinet = cabinet,
            topic = topic,
            homework = homeworkText,
            previousHomework = previousHomework?.homework.orEmpty(),
            journalGuid = journalGuid,
            subjectGuid = subjectGuid,
            teacherGuid = teacherGuid,
            gradeType = gradeType,
            marks = marksJoined,
            absences = absencesJoined,
            notes = notesJoined,
            controlWork = control,
            isCustom = false,
            changed = gradeType.isNotBlank(),
            updatedAt = System.currentTimeMillis(),
        )
    }
}

package ru.csho.diary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.csho.diary.AppGraph
import ru.csho.diary.core.DateTools
import ru.csho.diary.data.remote.DebugLogManager
import ru.csho.diary.data.repo.PeriodMarksLoad
import ru.csho.diary.domain.model.BellTime
import ru.csho.diary.data.local.toDomain
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.HomeworkStatus
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.NoteItem
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodGroup
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.PeriodTotal
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.domain.model.contains
import ru.csho.diary.domain.model.kind
import ru.csho.diary.domain.model.orderedPeriods
import ru.csho.diary.domain.model.periodGroups
import java.time.LocalDate

class ScheduleViewModel(private val graph: AppGraph) : ViewModel() {
    private val _anchor = MutableStateFlow(DateTools.today())
    val selectedDate = MutableStateFlow(DateTools.todayString())

    val week: StateFlow<List<Lesson>> = _anchor
        .flatMapLatest { graph.diary.weekFlow(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lessons: StateFlow<List<Lesson>> = selectedDate
        .flatMapLatest { graph.diary.lessonFlow(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bells: StateFlow<List<BellTime>> = graph.diary.bells()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** CSV закреплённых предметов из DataStore. Меняется без перезагрузки дня. */
    val pinned: StateFlow<String> = graph.settings.settings
        .map { it.pinnedLessons }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /** Закрепить/открепить предмет урока. Порядок сохраняется локально. */
    fun togglePin(lesson: Lesson) {
        val key = ru.csho.diary.domain.PinnedLessons.keyOf(lesson)
        viewModelScope.launch {
            val current = graph.settings.current().pinnedLessons
            graph.settings.setPinnedLessons(ru.csho.diary.domain.PinnedLessons.toggle(current, key))
        }
    }

    fun unpin(key: String) {
        viewModelScope.launch {
            val current = graph.settings.current().pinnedLessons
            graph.settings.setPinnedLessons(ru.csho.diary.domain.PinnedLessons.toggle(current, key))
        }
    }

    /**
     * ДЗ к следующему уроку для уроков, у которых не заполнено `HOMEWORK`:
     * `lesson.id -> текст` из `HOMEWORK_PREVIOUS` следующего урока.
     * Пустая строка — следующий урок найден, но ДЗ не задано.
     */
    private val _nextHomework = MutableStateFlow<Map<String, String>>(emptyMap())
    val nextHomework: StateFlow<Map<String, String>> = _nextHomework.asStateFlow()
    private var nextHomeworkJob: Job? = null

    /**
     * Подгружает «ДЗ к следующему уроку» точечными запросами `diaryday`.
     * Запускается из UI при смене дня/недели, сеть не блокирует список.
     * Нужен только как фолбэк, когда `HOMEWORK` урока пуст.
     */
    fun loadNextHomework(lessons: List<Lesson>, week: List<Lesson>) {
        nextHomeworkJob?.cancel()
        val pending = lessons.filter { it.homework.isBlank() }
        if (pending.isEmpty()) {
            _nextHomework.value = emptyMap()
            return
        }
        nextHomeworkJob = viewModelScope.launch(Dispatchers.IO) {
            val result = LinkedHashMap<String, String>()
            pending.forEach { lesson ->
                // `null` — следующий урок не найден, секцию не показываем.
                // Пустая строка — урок найден, но ДЗ не задано.
                graph.diary.findNextHomework(lesson, week)?.let { result[lesson.id] = it }
                _nextHomework.value = result.toMap()
            }
        }
    }

    fun select(date: LocalDate) {
        selectedDate.value = DateTools.format(date)
        _anchor.value = date
        viewModelScope.launch {
            graph.diary.refreshDay(DateTools.format(date))
        }
    }

    fun selectString(date: String) {
        DateTools.parseDate(date)?.let { select(it) }
    }

    fun shiftWeek(days: Long) {
        val current = DateTools.parseDate(selectedDate.value) ?: DateTools.today()
        select(current.plusDays(days))
    }

    fun refresh() {
        viewModelScope.launch { graph.diary.refreshDay(selectedDate.value) }
    }

    fun loadWeek() {
        val current = DateTools.parseDate(selectedDate.value) ?: DateTools.today()
        val monday = current.minusDays((current.dayOfWeek.value - 1).toLong())
        viewModelScope.launch {
            coroutineScope {
                (0..6).map { offset ->
                    async(Dispatchers.IO) {
                        graph.diary.refreshDay(DateTools.format(monday.plusDays(offset.toLong())))
                    }
                }.awaitAll()
            }
        }
    }

    fun setHomework(lesson: Lesson, status: HomeworkStatus) {
        viewModelScope.launch { graph.diary.setHomework(lesson, status) }
    }

    fun saveHomeworkNote(lesson: Lesson, note: String, photo: String) {
        viewModelScope.launch { graph.diary.saveHomeworkNote(lesson, note, photo) }
    }

    fun addLesson(
        number: Int,
        subject: String,
        cabinet: String,
        begin: String,
        end: String,
        homework: String,
    ) {
        viewModelScope.launch {
            graph.diary.addCustomLesson(selectedDate.value, number, subject, cabinet, begin, end, homework)
        }
    }

    fun removeLesson(id: String) {
        viewModelScope.launch { graph.diary.removeCustomLesson(id) }
    }
}

/**
 * Один предмет в дневнике: оценки выбранного периода, средний балл
 * именно за этот период и итоговая оценка, если она уже выставлена.
 */
data class SubjectSummary(
    val subject: Subject,
    val grades: List<Grade>,
    val average: Double,
    val periodMark: Int?,
)

data class GradesUiState(
    /** Все оценки за учебный год — нужны аналитике и поиску. */
    val all: List<Grade> = emptyList(),
    /** Оценки только выбранного периода. */
    val periodGrades: List<Grade> = emptyList(),
    val filtered: List<Grade> = emptyList(),
    val summaries: List<SubjectSummary> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val periods: List<Period> = emptyList(),
    val groups: List<PeriodGroup> = emptyList(),
    val totals: List<PeriodTotal> = emptyList(),
    val average: Double = 0.0,
    val predicted: Int = 0,
    val fives: Int = 0,
    val fours: Int = 0,
    val threes: Int = 0,
    val twos: Int = 0,
    val filter: Int = 0,
    /** Индекс в [periods]; -1 — весь год. */
    val periodIndex: Int = -1,
    val activeKind: Int = PeriodKind.YEAR,
    val selectedPeriod: Period? = null,
    val periodLabel: String = "весь год",
)

/** Состояние фильтров, собранное в отдельный combine. */
private data class Filters(
    val value: Int,
    val clearing: Boolean,
)

/** Какой период выбран сейчас: список, индекс и сам период. */
private data class PeriodResolution(
    val periods: List<Period>,
    val index: Int,
    val period: Period?,
)

/** Средневзвешенный балл: WEIGHT из API, null/0 считаем за 1. */
internal fun weightedAverageOf(grades: List<Grade>): Double {
    if (grades.isEmpty()) return 0.0
    var sum = 0.0
    var weight = 0.0
    grades.forEach { grade ->
        val w = grade.weight.takeIf { it > 0.0 } ?: 1.0
        sum += grade.value * w
        weight += w
    }
    return if (weight == 0.0) 0.0 else sum / weight
}

/** Ключ предмета: регистр, «ё» и лишние пробелы не должны плодить дубли. */
private fun normalizeSubjectName(name: String): String =
    name.trim().lowercase().replace('ё', 'е').replace(Regex("\\s+"), " ")

class GradesViewModel(private val graph: AppGraph) : ViewModel() {
    private val filter = MutableStateFlow(0)

    /** CSV закреплённых предметов: закреплённые идут первыми в списке. */
    val pinned: StateFlow<String> = graph.settings.settings
        .map { it.pinnedLessons }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /** Закрепить/открепить предмет на экране оценок. */
    fun togglePinnedKey(key: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            val current = graph.settings.current().pinnedLessons
            graph.settings.setPinnedLessons(ru.csho.diary.domain.PinnedLessons.toggle(current, key))
        }
    }

    /**
     * null — автоопределение текущего периода (по дате сегодня),
     * -1 — весь год, иначе индекс в отсортированном списке периодов.
     */
    private val periodIndex = MutableStateFlow<Int?>(null)

    /**
     * ВАЖНО: Eagerly, а не WhileSubscribed. Эту Flow никто не собирает в UI
     * (UI собирает отдельный `graph.diary.periods()`), поэтому при
     * WhileSubscribed снимок навсегда оставался emptyList(). Из-за этого
     * `selectKind(QUARTER)` видел пустой список и молча выходил — «Год»
     * включался, а вернуться на четверть было невозможно.
     */
    private val periodsSnapshot = graph.diary.periods()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Сохранённый тип периода из DataStore: первый же кадр показывает
     * выбранные пользователем четверти/полугодие/год, без «угадывания».
     */
    private val savedPeriodKind = graph.settings.settings
        .map { it.periodKind }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PeriodKind.QUARTER)

    val sync = graph.diary.syncState
    val online = graph.network.online

    private val _periodLoading = MutableStateFlow(false)
    val periodLoading: StateFlow<Boolean> = _periodLoading

    /**
     * Пока грузится новый период/идёт refresh, список предметов в UI
     * принудительно пуст: старые оценки не должны накладываться на новые.
     */
    private val clearing = MutableStateFlow(false)

    /** Последний ответ `marksbyperiod` за выбранную четверть. */
    private val _periodLoad = MutableStateFlow<PeriodMarksLoad?>(null)
    val periodLoad: StateFlow<PeriodMarksLoad?> = _periodLoad

    /** Подпись последнего UI-лога — чтобы не спамить Debug Screen. */
    private var lastUiLog: String? = null

    /** Первичная загрузка — ровно один раз и только из UI. */
    private var initialLoadStarted = false

    /**
     * Открытие экрана «Оценки».
     *
     * Порядок принципиален: сначала СВЕЖИЕ `allperiods`, затем выбор периода
     * и `marksbyperiod` строго за его from/to. Раньше init брал период из
     * старого Room-кэша (прошлый учебный год/другие границы), запрашивал
     * оценки за эти даты, а стейт фильтровал их уже по новым периодам —
     * поэтому до pull-to-refresh половина оценок «не находилась».
     */
    fun ensureLoaded() {
        if (initialLoadStarted) return
        initialLoadStarted = true
        // Сразу скрываем старый кэш: до прихода свежего ответа он может
        // относиться к другому периоду и выглядеть «неполным».
        clearing.value = true
        _periodLoading.value = true
        viewModelScope.launch {
            try {
                graph.diary.refreshPeriods()
                val periods = graph.diary.periods().first().orderedPeriods()
                val saved = graph.settings.current()
                val requestedKind = saved.periodKind
                val kind = if (periods.any { it.kind() == requestedKind }) {
                    requestedKind
                } else {
                    periods.firstOrNull { it.kind() != PeriodKind.YEAR }?.kind()
                        ?: PeriodKind.YEAR
                }

                if (kind == PeriodKind.YEAR) {
                    periodIndex.value = PeriodKind.ALL
                    persistSelection(PeriodKind.YEAR, "")
                    _periodLoad.value = null
                    // Периоды уже обновлены выше — не дублируем запрос.
                    graph.diary.refreshAllMarks(refreshPeriods = false)
                } else {
                    val candidates = periods.filter { it.kind() == kind }
                    val today = DateTools.today()
                    val target = candidates.firstOrNull { it.sysGuid == saved.periodSysGuid }
                        ?: candidates.firstOrNull { it.contains(today) }
                        ?: candidates.lastOrNull {
                            DateTools.parseDate(it.dateEnd)?.isBefore(today) == true
                        }
                        ?: candidates.firstOrNull()
                    if (target == null) {
                        periodIndex.value = PeriodKind.ALL
                        persistSelection(PeriodKind.YEAR, "")
                        _periodLoad.value = null
                        graph.diary.refreshAllMarks()
                    } else {
                        periodIndex.value = periods.indexOf(target)
                        persistSelection(kind, target.sysGuid)
                        _periodLoad.value = graph.diary.loadPeriodMarks(
                            target,
                            refreshPeriods = false,
                        )
                    }
                }
                graph.diary.refreshTotals()
            } finally {
                _periodLoading.value = false
                clearing.value = false
            }
        }
    }

    private suspend fun persistSelection(kind: Int, sysGuid: String) {
        val current = graph.settings.current()
        if (current.periodKind != kind) graph.settings.setPeriodKind(kind)
        if (current.periodSysGuid != sysGuid) graph.settings.setPeriodSysGuid(sysGuid)
    }

    /**
     * Лог прямо перед отдачей списка в UI: сколько оценок пришло из
     * хранилища/от сервера и сколько реально ушло в карточки предметов.
     * Если эти числа расходятся — значит по пути снова что-то отфильтровали.
     */
    private fun logUiGrades(
        received: List<Grade>,
        bySubject: Map<String, List<Grade>>,
        summaries: List<SubjectSummary>,
    ) {
        val signature = buildString {
            append(received.size)
            append('|').append(received.hashCode())
            append('|').append(summaries.hashCode())
        }
        if (signature == lastUiLog) return
        lastUiLog = signature
        DebugLogManager.log(
            "UI/отладка",
            "Пришло оценок: ${received.size}, ушло в UI: ${summaries.sumOf { it.grades.size }}",
        )
        summaries.forEach { summary ->
            val serverCount = bySubject[normalizeSubjectName(summary.subject.name)]?.size ?: 0
            DebugLogManager.log(
                "UI/отладка",
                "Предмет ${summary.subject.name}, пришло от сервера: $serverCount, " +
                    "ушло в UI: ${summary.grades.size}",
            )
        }
    }

    private suspend fun loadPeriodMarksInternal(
        period: Period,
        refreshPeriods: Boolean = true,
    ) {
        _periodLoading.value = true
        clearing.value = true
        try {
            _periodLoad.value = graph.diary.loadPeriodMarks(period, refreshPeriods)
            graph.diary.refreshTotals()
        } finally {
            _periodLoading.value = false
            clearing.value = false
        }
    }

    private suspend fun loadYearMarksInternal() {
        _periodLoading.value = true
        clearing.value = true
        // «Год» показывает все оценки — «белый список» четверти не нужен.
        _periodLoad.value = null
        try {
            graph.diary.refreshAllMarks()
            graph.diary.refreshTotals()
        } finally {
            _periodLoading.value = false
            clearing.value = false
        }
    }

    /**
     * Единственный источник ОЦЕНОК для карточек — `journals/marksbyperiod`
     * с `apikey`, `guid`, `from`, `to` (dd.MM.yyyy).
     * `periodmarks` вызывается отдельно только за итоговыми MARK.
     */
    private fun requestPeriodMarks(period: Period) {
        viewModelScope.launch { loadPeriodMarksInternal(period) }
    }

    /** Pull-to-refresh: перечитать текущий выбранный период. */
    fun refreshCurrentPeriod() {
        viewModelScope.launch {
            // Свежие границы периода, затем — оценки строго за них.
            graph.diary.refreshPeriods()
            val periods = graph.diary.periods().first().orderedPeriods()
            val saved = graph.settings.current()
            val target = if (saved.periodKind == PeriodKind.YEAR) {
                null
            } else {
                periods.firstOrNull { it.sysGuid == saved.periodSysGuid }
                    ?: periods.firstOrNull {
                        it.kind() == saved.periodKind && it.contains(DateTools.today())
                    }
                    ?: periods.lastOrNull {
                        it.kind() == saved.periodKind &&
                            DateTools.parseDate(it.dateEnd)?.isBefore(DateTools.today()) == true
                    }
                    ?: periods.firstOrNull { it.kind() == saved.periodKind }
            }
            if (target != null) {
                periodIndex.value = periods.indexOf(target)
                loadPeriodMarksInternal(target, refreshPeriods = false)
            } else {
                periodIndex.value = PeriodKind.ALL
                loadYearMarksInternal()
            }
        }
    }

    private fun requestYearMarks() {
        viewModelScope.launch { loadYearMarksInternal() }
    }

    /**
     * Какой период выбран: сохранённый тип из DataStore, внутри него —
     * период по сегодняшней дате (каникулы → последний завершившийся).
     * Вычисляется один раз и переиспользуется и для запроса оценок, и для UI.
     */
    private val resolution: Flow<PeriodResolution> = combine(
        graph.diary.periods(),
        periodIndex,
        savedPeriodKind,
    ) { rawPeriods, requestedIndex, savedKind ->
        val periods = rawPeriods.orderedPeriods()
        val today = DateTools.today()
        val resolvedIndex = when {
            requestedIndex == null -> {
                val candidates = periods.filter { it.kind() == savedKind }
                    .ifEmpty { periods.filter { it.kind() != PeriodKind.YEAR } }
                val auto = candidates.firstOrNull { it.contains(today) }
                    ?: candidates.lastOrNull {
                        DateTools.parseDate(it.dateEnd)?.isBefore(today) == true
                    }
                    ?: candidates.firstOrNull()
                if (auto != null) periods.indexOf(auto) else periods.lastIndex
            }
            requestedIndex >= periods.size -> -1
            else -> requestedIndex
        }
        PeriodResolution(
            periods = periods,
            index = resolvedIndex,
            period = periods.getOrNull(resolvedIndex).takeIf { resolvedIndex >= 0 },
        )
    }.distinctUntilChanged()

    /**
     * Оценки за выбранный период.
     *
     * Берём ВСЕ оценки из Room (`observeAll`), без SQL-фильтра по датам:
     * SQL-запрос через `substr(date, ...)` ломался на датах вида `9.11.2026`
     * и `2026-11-09T00:00:00` — такие строки не проходили `LIKE '__.__.____'`
     * и бесследно исчезали (в «Годе» их было видно, в четверти — нет).
     * Теперь фильтрация одна, в Kotlin, через `DateTools.parseDate`,
     * который понимает все форматы портала. Нераспознанную дату НЕ
     * выбрасываем: лучше показать лишнюю оценку, чем потерять реальную.
     */
    private val scopedGrades: Flow<Pair<List<Grade>, List<Grade>>> = combine(
        graph.diary.allGrades(),
        resolution,
    ) { all, res -> all to filterGradesByPeriod(all, res.period) }

    /** Только оценки выбранного периода — для экрана предмета. */
    private val periodGrades: Flow<List<Grade>> = scopedGrades.map { it.second }

    /** Подпись последнего лога фильтра — чтобы не спамить Debug Screen. */
    private var lastPeriodFilterLog: String? = null

    private fun filterGradesByPeriod(all: List<Grade>, period: Period?): List<Grade> {
        if (period == null) {
            logPeriodFilter("весь год", null, null, all, all, emptyList())
            return all
        }
        val start = DateTools.parseDate(period.dateBegin)
        val end = DateTools.parseDate(period.dateEnd)
        if (start == null || end == null) {
            // Границы не разобрали — показываем всё, чтобы ничего не потерять.
            logPeriodFilter(period.name, start, end, all, all, emptyList())
            return all
        }
        val kept = mutableListOf<Grade>()
        val dropped = mutableListOf<Grade>()
        all.forEach { grade ->
            val date = DateTools.parseDate(grade.date)
            val inside = date == null || (!date.isBefore(start) && !date.isAfter(end))
            if (inside) kept += grade else dropped += grade
        }
        logPeriodFilter(period.name, start, end, all, kept, dropped)
        return kept
    }

    private fun logPeriodFilter(
        label: String,
        start: LocalDate?,
        end: LocalDate?,
        all: List<Grade>,
        kept: List<Grade>,
        dropped: List<Grade>,
    ) {
        val signature = buildString {
            append(label).append('|')
            append(start).append('|').append(end).append('|')
            append(all.size).append('|').append(kept.size).append('|')
            append(dropped.hashCode())
        }
        if (signature == lastPeriodFilterLog) return
        lastPeriodFilterLog = signature
        DebugLogManager.log(
            "Оценки/фильтр",
            buildString {
                appendLine("Период: $label ($start..$end)")
                appendLine(
                    "В базе: ${all.size}, в периоде: ${kept.size}, " +
                        "отсеяно: ${dropped.size}",
                )
                if (dropped.isNotEmpty()) {
                    dropped.take(40).forEach { grade ->
                        appendLine("  отсеяно: ${grade.date} = ${grade.value} (${grade.subject})")
                    }
                }
                val valueCounts = kept.groupingBy { it.value }.eachCount()
                    .toSortedMap()
                appendLine("Значения в периоде: $valueCounts")
            }.trimEnd(),
        )
    }

    val state: StateFlow<GradesUiState> = combine(
        // Первый поток — пара «все оценки года + оценки выбранного периода».
        // Аналитика/поиск по-прежнему видят весь год, а карточки предметов —
        // ровно то, что попало в период. Фильтрация периода выполняется
        // ровно один раз, в `filterGradesByPeriod`.
        scopedGrades,
        graph.diary.subjects(),
        resolution,
        graph.diary.periodTotals(),
        combine(filter, clearing) { f, c -> Filters(f, c) },
    ) { gradesPair, subjects, res, totals, filters ->
        val allGrades = gradesPair.first
        val grades = gradesPair.second
        val (filterValue, isClearing) = filters
        val periods = res.periods
        val resolvedIndex = res.index
        val selectedPeriod = res.period

        // Смена периода / обновление: показываем пустой список, а не старые
        // данные. Переключатель периодов при этом остаётся на месте.
        if (isClearing) {
            return@combine GradesUiState(
                periods = periods,
                groups = periods.periodGroups(),
                filter = filterValue,
                periodIndex = if (resolvedIndex >= 0) resolvedIndex else -1,
                activeKind = selectedPeriod?.kind() ?: PeriodKind.YEAR,
                selectedPeriod = selectedPeriod,
                periodLabel = selectedPeriod?.name ?: "весь год",
            )
        }

        // Список уже отфильтрован по датам выбранного периода в
        // `filterGradesByPeriod` (Kotlin + DateTools). Здесь повторной
        // фильтрации нет — только пользовательские фильтры ниже.
        val inPeriod = grades
        // Удалённые учителем оценки не участвуют в средних и счётчиках,
        // но видны во вкладке «Новые» с бейджем «Убрана».
        val periodActiveGrades = inPeriod.filterNot { it.isDeleted }
        // Никакого отката на «весь год»: выбранная четверть показывает
        // ровно свои оценки, а пустые предметы честно получают «—».
        val effectivePeriod = selectedPeriod

        // Полный каталог предметов: таблица subjects + всё, что реально
        // пришло в оценках/итогах. Даже если сервер не прислал предмет в
        // справочнике, его карточка обязана быть в списке.
        val totalNameByGuid = totals
            .filter { it.subjectGuid.isNotBlank() }
            .associate { it.subjectGuid to it.subjectName }
        val allGradesBySubject = grades
            .filter { it.subjectGuid.isNotBlank() }
            .groupBy { it.subjectGuid }
        val allTotalsBySubject = totals
            .filter { it.subjectGuid.isNotBlank() }
            .groupBy { it.subjectGuid }
        val knownSubjects = subjects.associateBy { it.subjectGuid }
        val catalog = buildList {
            addAll(subjects)
            allGradesBySubject.forEach { (key, list) ->
                if (key in knownSubjects) return@forEach
                // Берём НЕ первую оценку, а первое непустое название: первая
                // по дате отметка может прийти без SUBJECT_NAME, и тогда весь
                // предмет получал имя «Предмет», а его оценки — отдельный
                // ключ, из-за чего часть отметок не попадала в карточку.
                val name = list.firstNotNullOfOrNull { grade ->
                    grade.subject.takeIf { it.isNotBlank() }
                } ?: totalNameByGuid[key]?.takeIf { it.isNotBlank() }
                    ?: "Предмет"
                val grade = list.firstOrNull()
                add(
                    Subject(
                        subjectGuid = key,
                        name = name,
                        journalGuid = grade?.journalGuid.orEmpty(),
                        teacher = grade?.teacher.orEmpty(),
                        average = 0.0,
                        serverMark = null,
                        periodName = "",
                        goal = 0,
                        hidden = false,
                        emoji = "",
                        shortName = "",
                        tag = "",
                        roomHint = "",
                    ),
                )
            }
            allTotalsBySubject.forEach { (key, list) ->
                if (key in knownSubjects || key in allGradesBySubject) return@forEach
                val total = list.firstOrNull()
                add(
                    Subject(
                        subjectGuid = key,
                        name = total?.subjectName?.takeIf { it.isNotBlank() } ?: "Предмет",
                        journalGuid = "",
                        teacher = "",
                        average = 0.0,
                        serverMark = null,
                        periodName = "",
                        goal = 0,
                        hidden = false,
                        emoji = "",
                        shortName = "",
                        tag = "",
                        roomHint = "",
                    ),
                )
            }
        }
        // Никаких distinctBy/distinct по оценкам: каждая отметка из ответа
        // сервера обязана дойти до UI, даже если значение и дата совпадают.
        // (Раньше здесь стоял distinctBy по subjectGuid — это дедупликация
        // предметов, а не оценок, и она больше не нужна.)

        // GUID может отличаться у старых и новых записей, поэтому склеиваем
        // карточки по нормализованному названию предмета. Дополнительно
        // добираем названия из оценок и итогов: агрегированный справочник
        // хранит только один GUID на название, и оценки «лишних» журналов
        // иначе выпадали из всех карточек.
        // Для каждого GUID берём самое частое НЕПУСТОЕ название среди его
        // оценок. Раньше имя бралось у первой отметки; если она приходила без
        // SUBJECT_NAME, GUID получал «Предмет», и часть отметок (например,
        // обе четвёрки) уходила в отдельный ключ и не попадала в карточку.
        val bestGradeNameByGuid = grades
            .filter { it.subjectGuid.isNotBlank() && it.subject.isNotBlank() }
            .groupBy { it.subjectGuid }
            .mapValues { (_, list) ->
                list.groupingBy { normalizeSubjectName(it.subject) }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                    .orEmpty()
            }
        val nameByGuid = buildMap<String, String> {
            catalog.forEach { put(it.subjectGuid, normalizeSubjectName(it.name)) }
            bestGradeNameByGuid.forEach { (guid, name) ->
                val current = this[guid]
                if (name.isNotBlank() && (current.isNullOrBlank() || current == "предмет")) {
                    put(guid, name)
                }
            }
            grades.forEach { grade ->
                val guid = grade.subjectGuid
                if (guid.isNotBlank() && guid !in this) {
                    val name = grade.subject.ifBlank { totalNameByGuid[guid].orEmpty() }
                    if (name.isNotBlank()) put(guid, normalizeSubjectName(name))
                }
            }
        }
        val gradesByName = grades.groupBy { grade ->
            normalizeSubjectName(nameByGuid[grade.subjectGuid] ?: grade.subject)
        }
        // AVERAGE от API игнорируем полностью: средний балл считаем по MARKS.
        val catalogSubjects = catalog
            .groupBy { normalizeSubjectName(it.name) }
            .map { (nameKey, group) ->
                val canonical = group.firstOrNull { it.subjectGuid in allGradesBySubject }
                    ?: group.firstOrNull { it.goal > 0 || it.shortName.isNotBlank() }
                    ?: group.first()
                canonical.copy(
                    average = weightedAverageOf(gradesByName[nameKey].orEmpty()),
                    hidden = group.any { it.hidden },
                )
            }

        // Скрытые предметы не должны попадать ни в баннер, ни в диаграмму.
        val hiddenNames = subjects
            .filter { it.hidden }
            .map { normalizeSubjectName(it.name) }
            .toSet()
        val visiblePeriodGrades = inPeriod.filterNot { grade ->
            val nameKey = normalizeSubjectName(nameByGuid[grade.subjectGuid] ?: grade.subject)
            nameKey in hiddenNames
        }
        val visibleActiveGrades = visiblePeriodGrades.filterNot { it.isDeleted }
        val activeByName = visibleActiveGrades.groupBy { grade ->
            normalizeSubjectName(nameByGuid[grade.subjectGuid] ?: grade.subject)
        }

        val filtered = when (filterValue) {
            1 -> visiblePeriodGrades.filter { it.isNew }
            2 -> visibleActiveGrades.filter { it.isBad }
            3 -> visibleActiveGrades.filter { it.isGood }
            else -> visibleActiveGrades
        }

        // Итоговые оценки берём только для выбранного периода. Для вкладки
        // «Год» — только годовые итоги, а не четвертные.
        val yearGuids = periods.filter { it.kind() == PeriodKind.YEAR }.map { it.periodGuid }.toSet()
        val yearNames = periods.filter { it.kind() == PeriodKind.YEAR }.map { it.name }.toSet()
        val periodTotals = if (effectivePeriod != null) {
            totals.filter {
                it.periodGuid == effectivePeriod.periodGuid ||
                    it.periodName.equals(effectivePeriod.name, ignoreCase = true)
            }
        } else {
            totals.filter {
                (yearGuids.isNotEmpty() && it.periodGuid in yearGuids) ||
                    (yearNames.isNotEmpty() && it.periodName in yearNames)
            }
        }
        val totalsByName = periodTotals.groupBy { normalizeSubjectName(it.subjectName) }
        val filteredByName = filtered.groupBy { grade ->
            normalizeSubjectName(nameByGuid[grade.subjectGuid] ?: grade.subject)
        }

        // Дневник: предметы по алфавиту, отметки строго по дате (старые → новые).
        // Показываем ВСЕ предметы, даже если в выбранной четверти по ним ещё
        // нет оценок: иначе кажется, что журнал «потерял» половину класса.
        //
        // Ключи карточек = объединение каталога и реальных групп оценок.
        // Раньше карточки строились ТОЛЬКО по каталогу, и если ключ названия
        // у оценки не совпадал ни с одним предметом каталога (например, из-за
        // пустого SUBJECT_NAME), эта оценка молча выпадала из всех карточек —
        // при этом в баннере и среднем балле она учитывалась.
        val catalogByKey = catalogSubjects
            .filterNot { it.hidden }
            .associateBy { normalizeSubjectName(it.name) }
        val summaryKeys = LinkedHashSet<String>().apply {
            addAll(catalogByKey.keys)
            addAll(filteredByName.keys)
        }

        val summaries = summaryKeys.mapNotNull { nameKey ->
            val subject = catalogByKey[nameKey] ?: run {
                val first = filteredByName[nameKey]?.firstOrNull()
                Subject(
                    subjectGuid = first?.subjectGuid.orEmpty(),
                    name = first?.subject?.takeIf { it.isNotBlank() } ?: "Предмет",
                    journalGuid = first?.journalGuid.orEmpty(),
                    teacher = first?.teacher.orEmpty(),
                    average = 0.0,
                    serverMark = null,
                    periodName = "",
                    goal = 0,
                    hidden = false,
                    emoji = "",
                    shortName = "",
                    tag = "",
                    roomHint = "",
                )
            }
            val list = filteredByName[nameKey].orEmpty()
                .sortedBy { DateTools.parseDate(it.date) ?: LocalDate.MIN }
            val total = totalsByName[nameKey]
                ?.firstOrNull { (it.mark ?: 0) > 0 }
                ?: totalsByName[nameKey]?.firstOrNull()
            val mark = total?.mark?.takeIf { it > 0 }
            if (list.isEmpty() && mark == null && filterValue != 0) return@mapNotNull null
            // Диагностика ровно перед созданием карточки: если здесь 5,
            // а на экране 3 — проблема в Compose/LazyRow, а не в маппинге.
            DebugLogManager.log(
                "Карточка/отладка",
                "Предмет ${subject.name}, оценки в карточке: ${list.map { it.value }}",
            )
            // Средний по предмету — строго за выбранный период, независимо
            // от пользовательского фильтра («Новые», «Проблемные» и т.д.).
            val subjectAverage = ru.csho.diary.domain.GradeCalculator.average(
                activeByName[nameKey].orEmpty(),
            )
            SubjectSummary(
                subject = subject.copy(average = subjectAverage),
                grades = list,
                average = subjectAverage,
                periodMark = mark,
            )
        }.sortedWith(compareBy { it.subject.name.lowercase() })

        // Страховка: ни одна оценка не должна исчезнуть между фильтром и UI.
        val summarizedIds = summaries.flatMapTo(HashSet()) { summary ->
            summary.grades.map { it.id }
        }
        val lost = filtered.filter { it.id !in summarizedIds }
        if (lost.isNotEmpty()) {
            DebugLogManager.log(
                "Карточка/отладка",
                "ПОТЕРЯНО перед UI: " + lost.joinToString { grade ->
                    "${grade.subject}/guid=${grade.subjectGuid}: " +
                        "${grade.date}=${grade.value}"
                },
            )
        }

        // Лог ровно перед отдачей в UI: если «пришло» и «ушло» не совпадают,
        // значит по пути всё ещё есть фильтрация.
        logUiGrades(grades, gradesByName, summaries)

        // Средний балл и счётчики — по всем оценкам выбранного периода,
        // тем же GradeCalculator, что на главной и в чипах периодов.
        val average = ru.csho.diary.domain.GradeCalculator.average(periodActiveGrades)
        val predicted = ru.csho.diary.domain.GradeCalculator.predicted(average)
        GradesUiState(
            all = allGrades,
            periodGrades = periodActiveGrades,
            filtered = filtered,
            summaries = summaries,
            subjects = catalogSubjects.sortedByDescending { it.average },
            periods = periods,
            groups = periods.periodGroups(),
            totals = totals,
            average = average,
            predicted = predicted,
            fives = periodActiveGrades.count { it.value == 5 },
            fours = periodActiveGrades.count { it.value == 4 },
            threes = periodActiveGrades.count { it.value == 3 },
            twos = periodActiveGrades.count { it.value <= 2 },
            filter = filterValue,
            periodIndex = if (effectivePeriod == null) -1 else resolvedIndex,
            activeKind = effectivePeriod?.kind() ?: PeriodKind.YEAR,
            selectedPeriod = effectivePeriod,
            periodLabel = effectivePeriod?.name ?: "весь год",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GradesUiState())

    fun setFilter(value: Int) {
        filter.value = value
    }

    fun setPeriod(index: Int) {
        if (index < 0) {
            periodIndex.value = PeriodKind.ALL
            viewModelScope.launch { persistSelection(PeriodKind.YEAR, "") }
            requestYearMarks()
            return
        }
        // Явный выбор четверти: marksbyperiod строго за её from/to.
        val periods = periodsSnapshot.value.orderedPeriods()
        val period = periods.getOrNull(index) ?: return
        periodIndex.value = index
        viewModelScope.launch { persistSelection(period.kind(), period.sysGuid) }
        requestPeriodMarks(period)
    }

    /** Переключение группы периодов: четверти/триместры, полугодия, год. */
    fun selectKind(kind: Int) {
        if (kind == PeriodKind.YEAR) {
            periodIndex.value = PeriodKind.ALL
            viewModelScope.launch { persistSelection(PeriodKind.YEAR, "") }
            requestYearMarks()
            return
        }
        val periods = periodsSnapshot.value.orderedPeriods()
        val candidates = periods.filter { it.kind() == kind }
        if (candidates.isEmpty()) return
        val today = DateTools.today()
        val target = candidates.firstOrNull { it.contains(today) }
            ?: candidates.lastOrNull { DateTools.parseDate(it.dateEnd)?.isBefore(today) == true }
            ?: candidates.first()
        periodIndex.value = periods.indexOf(target)
        viewModelScope.launch { persistSelection(kind, target.sysGuid) }
        requestPeriodMarks(target)
    }

    fun markSeen() {
        viewModelScope.launch { graph.diary.markGradesSeen() }
    }

    /** Принудительно перечитывает выбранный период (лечит старый кэш). */
    fun refreshMarks() {
        refreshCurrentPeriod()
    }

    fun saveSubject(
        subject: Subject,
        name: String,
        emoji: String,
        shortName: String,
        hidden: Boolean,
        target: Int,
        tag: String,
        roomHint: String,
    ) {
        viewModelScope.launch {
            graph.notes.saveSubjectConfig(subject, name, emoji, shortName, hidden, target, tag, roomHint)
        }
    }

    /**
     * Оценки предмета для экрана предмета.
     *
     * `from`/`to` приходят из выбранного периода на экране «Оценки».
     * Пустые значения означают «весь год» — именно это нужно, когда
     * пользователь открывает предмет из режима «Год». Раньше экран
     * предмета брал `periodGrades` из собственного ViewModel, который
     * заново определял период по сегодняшней дате и мог показать четверть
     * вместо года.
     */
    fun subjectGrades(
        subjectGuid: String,
        from: String = "",
        to: String = "",
    ): Flow<List<Grade>> {
        val rangeStart = DateTools.parseDate(from)
        val rangeEnd = DateTools.parseDate(to)
        return combine(graph.diary.allGrades(), graph.diary.subjects()) { all, subjects ->
            val scoped = if (rangeStart != null && rangeEnd != null) {
                val start = rangeStart
                val end = rangeEnd
                all.filter { grade ->
                    val date = DateTools.parseDate(grade.date)
                    // Нераспознанную дату не выбрасываем: лучше показать
                    // лишнюю оценку, чем потерять реальную.
                    date == null || (!date.isBefore(start) && !date.isAfter(end))
                }
            } else {
                all
            }
            // Один предмет мог сохраниться под старым и новым GUID, а часть
            // оценок — вообще без subject_name. Поэтому собираем ВСЕ GUID,
            // относящиеся к этому названию, и только потом фильтруем.
            val nameKey = normalizeSubjectName(
                subjects.firstOrNull { it.subjectGuid == subjectGuid }?.name
                    ?: scoped.firstOrNull { it.subjectGuid == subjectGuid }?.subject
                    ?: "",
            )
            val relatedGuids = buildSet {
                add(subjectGuid)
                if (nameKey.isNotBlank()) {
                    subjects.forEach { subject ->
                        if (normalizeSubjectName(subject.name) == nameKey) {
                            add(subject.subjectGuid)
                        }
                    }
                    scoped.forEach { grade ->
                        if (grade.subjectGuid.isNotBlank() &&
                            normalizeSubjectName(grade.subject) == nameKey
                        ) {
                            add(grade.subjectGuid)
                        }
                    }
                }
            }
            scoped.filter { grade ->
                !grade.isDeleted && (
                    grade.subjectGuid in relatedGuids ||
                        (nameKey.isNotBlank() &&
                            normalizeSubjectName(grade.subject) == nameKey)
                    )
            }
                .sortedBy { DateTools.parseDate(it.date) ?: LocalDate.MIN }
        }
    }

    fun subjectTotals(subjectGuid: String): Flow<List<PeriodTotal>> =
        graph.diary.periodTotals().map { list -> list.filter { it.subjectGuid == subjectGuid } }

    /** Итоги года: один раз догружаем оценки по всем периодам учебного года. */
    private var yearLoadStarted = false

    fun ensureYearLoaded() {
        if (yearLoadStarted) return
        yearLoadStarted = true
        viewModelScope.launch { graph.diary.refreshAllMarks() }
    }

    /** Тема урока, к которому относится оценка (для шторки деталей оценки). */
    suspend fun lessonTopicFor(grade: Grade): String? =
        graph.diary.lessonTopicForGrade(grade)

    /** Уроки за диапазон дат — для посещаемости на экране итогов. */
    fun lessonsRange(from: String, to: String): Flow<List<Lesson>> {
        val start = DateTools.parseDate(from)
        val end = DateTools.parseDate(to)
        if (start == null || end == null || end.isBefore(start)) {
            return kotlinx.coroutines.flow.flowOf(emptyList())
        }
        val dates = generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(end) }
            .map { DateTools.format(it) }
            .toList()
        return graph.diary.lessons(dates)
    }
}

class NotesViewModel(private val graph: AppGraph) : ViewModel() {
    private val kind = MutableStateFlow(0)
    val currentKind: StateFlow<Int> = kind

    val notes: StateFlow<List<NoteItem>> = kind
        .flatMapLatest { graph.notes.notes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allNotes: StateFlow<List<NoteItem>> = graph.notes.allNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val teachers = graph.notes.teacherNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history = graph.notes.history()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setKind(value: Int) {
        kind.value = value
    }

    fun save(
        id: String?,
        title: String,
        body: String,
        noteKind: Int,
        subjectGuid: String = "",
        subjectName: String = "",
    ) {
        viewModelScope.launch {
            graph.notes.saveNote(id, title, body, noteKind, subjectGuid, subjectName)
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { graph.notes.deleteNote(id) }
    }

    fun togglePin(note: NoteItem) {
        viewModelScope.launch { graph.notes.togglePin(note) }
    }

    fun saveTeacher(id: String?, name: String, subject: String, cabinet: String, note: String) {
        viewModelScope.launch { graph.notes.saveTeacherNote(id, name, subject, cabinet, note) }
    }

    fun deleteTeacher(id: String) {
        viewModelScope.launch { graph.notes.deleteTeacherNote(id) }
    }
}

data class SearchHit(
    val title: String,
    val subtitle: String,
    val kind: String,
    val route: String,
)

class ToolsViewModel(private val graph: AppGraph) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    val searchResults: StateFlow<List<SearchHit>> = _query
        .flatMapLatest { raw ->
            if (raw.length < 2) {
                kotlinx.coroutines.flow.flowOf(emptyList())
            } else {
                combine(
                    graph.diary.allGrades(),
                    graph.notes.allNotes(),
                    graph.diary.subjects(),
                ) { grades, notes, subjects ->
                    val q = raw.lowercase()
                    val fromSubjects = subjects.filter { it.name.lowercase().contains(q) }
                        .map { SearchHit(it.name, "Предмет • средний ${it.average}", "Предмет", "subject/${it.subjectGuid}") }
                    val fromNotes = notes.filter {
                        it.title.lowercase().contains(q) || it.body.lowercase().contains(q)
                    }.map {
                        SearchHit(it.title, it.body.take(80), "Заметка", "note/${it.id}")
                    }
                    val fromGrades = grades.filter {
                        it.subject.lowercase().contains(q) || it.typeName.lowercase().contains(q)
                    }.take(20).map {
                        SearchHit("${it.subject}: ${it.value}", it.typeName.ifBlank { it.date }, "Оценка", "grades")
                    }
                    (fromSubjects + fromNotes + fromGrades).take(40)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _lessonSearch = MutableStateFlow("")
    val lessonSearch: StateFlow<String> = _lessonSearch

    val lessonHits: StateFlow<List<Lesson>> = _lessonSearch
        .flatMapLatest { raw ->
            kotlinx.coroutines.flow.flow {
                if (raw.length < 2) {
                    emit(emptyList())
                    return@flow
                }
                val today = DateTools.today()
                val from = DateTools.format(today.minusDays(90))
                val to = DateTools.format(today.plusDays(30))
                val account = graph.auth.currentBlocking()
                val all = if (account == null) {
                    emptyList()
                } else {
                    graph.db.lessonDao().range(account.guid, from, to)
                }
                val q = raw.lowercase()
                emit(
                    all.filter {
                        it.subject.lowercase().contains(q) ||
                            it.homework.lowercase().contains(q) ||
                            it.topic.lowercase().contains(q)
                    }.map { it.toDomainLite() }.take(60),
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setLessonQuery(value: String) {
        _lessonSearch.value = value
    }

    private val _backupFiles = MutableStateFlow(graph.backup.listBackups())
    val backupFiles: StateFlow<List<java.io.File>> = _backupFiles

    fun refreshBackups() {
        _backupFiles.value = graph.backup.listBackups()
    }

    suspend fun exportBackupText(): String = graph.backup.exportJson()

    fun exportBackupFile(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val file = graph.backup.exportFile()
            refreshBackups()
            onDone(file?.name ?: "Не удалось создать резервную копию")
        }
    }

    fun importBackup(raw: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val result = graph.backup.importJson(raw)
            onDone(result.fold({ "Восстановлено записей: $it" }, { it.message ?: "Ошибка импорта" }))
        }
    }

    fun restoreFile(file: java.io.File, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val result = graph.backup.restoreFile(file)
            onDone(result.fold({ "Восстановлено записей: $it" }, { it.message ?: "Ошибка импорта" }))
        }
    }

    suspend fun counts(): Map<String, Int> = graph.notes.counts()

    fun clearCache(onDone: (String) -> Unit) {
        viewModelScope.launch {
            graph.notes.clearAccountData()
            onDone("Локальный кэш очищен")
        }
    }
}

private fun ru.csho.diary.data.local.LessonEntity.toDomainLite(): Lesson = Lesson(
    id = id,
    date = date,
    number = number,
    timeBegin = timeBegin,
    timeEnd = timeEnd,
    subject = subject,
    teacher = teacher,
    cabinet = cabinet,
    topic = topic,
    homework = homework,
    previousHomework = previousHomework,
    journalGuid = journalGuid,
    subjectGuid = subjectGuid,
    teacherGuid = teacherGuid,
    gradeType = gradeType,
    marks = marks.split("|").filter { it.isNotBlank() },
    absences = absences.split("|").filter { it.isNotBlank() },
    notes = notes.split("|").filter { it.isNotBlank() },
    controlWork = controlWork,
    isCustom = isCustom,
    changed = changed,
    status = HomeworkStatus.NONE,
    homeworkNote = "",
    homeworkPhoto = "",
    updatedAt = updatedAt,
)

class MoreViewModel(private val graph: AppGraph) : ViewModel() {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts

    val archive = graph.notes.archiveItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history = graph.notes.history()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun loadCounts() {
        viewModelScope.launch { _counts.value = graph.notes.counts() }
    }

    fun clearCache(onDone: (String) -> Unit) {
        viewModelScope.launch {
            graph.notes.clearAccountData()
            loadCounts()
            onDone("Кэш очищен")
        }
    }

    fun deleteArchive(id: String) {
        viewModelScope.launch { graph.notes.deleteArchive(id) }
    }

    fun makeSnapshot(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val account = graph.auth.currentBlocking() ?: return@launch
            val grades = graph.db.gradeDao().all(account.guid)
            val subjects = graph.db.subjectDao().all(account.guid)
            val payload = buildString {
                appendLine("Срез на ${ru.csho.diary.core.DateTools.todayString()}")
                appendLine("Аккаунт: ${account.name}")
                appendLine("Оценок: ${grades.size}")
                subjects.forEach { subject ->
                    val list = grades.filter { it.subjectGuid == subject.subjectGuid }
                    if (list.isNotEmpty()) {
                        val average = weightedAverageOf(list.map { it.toDomain() })
                        appendLine("${subject.name}: ${list.size} оценок, средний ${"%.2f".format(average)}")
                    }
                }
                appendLine()
                appendLine("Все оценки:")
                grades.sortedByDescending { it.date }.forEach {
                    appendLine("${it.date} • ${it.subject} • ${it.value} • ${it.typeName}")
                }
            }
            graph.notes.archive("Срез оценок ${ru.csho.diary.core.DateTools.todayString()}", payload)
            onDone("Срез сохранён")
        }
    }
}

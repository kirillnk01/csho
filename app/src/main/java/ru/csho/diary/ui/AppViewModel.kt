package ru.csho.diary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.csho.diary.AppGraph
import ru.csho.diary.core.AvatarStore
import ru.csho.diary.core.DateTools
import ru.csho.diary.domain.HolidayCalculator
import ru.csho.diary.domain.model.Account
import ru.csho.diary.domain.model.AppSettings
import ru.csho.diary.domain.model.BellTime
import ru.csho.diary.domain.model.DashboardData
import ru.csho.diary.domain.model.DiagnosticReport
import ru.csho.diary.domain.model.DiagnosticStep
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.HomeworkStatus
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.LoginOutcome
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodTotal
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.domain.model.SyncState
import ru.csho.diary.domain.model.SyncResult
import ru.csho.diary.ui.dashboard.DashboardCardType
import java.time.LocalTime

enum class UnlockResult { MAIN, DECOY, WRONG }

class AppViewModel(private val graph: AppGraph) : ViewModel() {
    val accounts: StateFlow<List<Account>> = graph.auth.accounts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeAccount: StateFlow<Account?> = graph.auth.activeAccount
        .stateIn(viewModelScope, SharingStarted.Eagerly, graph.auth.currentBlocking())

    val settings: StateFlow<AppSettings> = graph.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val online: StateFlow<Boolean> = graph.network.online
        .stateIn(viewModelScope, SharingStarted.Eagerly, graph.network.isCurrentlyOnline())

    /** true, когда DataStore и список профилей уже прочитаны: защищает от мигания онбординга. */
    val ready: StateFlow<Boolean> = combine(
        graph.settings.settings.map { true },
        graph.auth.accounts.map { true },
    ) { settingsReady, accountsReady -> settingsReady && accountsReady }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val syncState: StateFlow<SyncState> = graph.diary.syncState
        .stateIn(viewModelScope, SharingStarted.Eagerly, SyncState())

    /** Расписание звонков для виджета на главной. */
    val bells: StateFlow<List<BellTime>> = graph.diary.bells()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Учебные периоды из allperiods — нужны для автоматических каникул. */
    val periods: StateFlow<List<Period>> = graph.diary.periods()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _decoy = MutableStateFlow(false)
    val decoy: StateFlow<Boolean> = _decoy

    /**
     * Флаг блокировки. true на холодном старте — если PIN настроен, первый
     * экран всегда «Введите PIN». Сбрасывается после успешного входа и
     * выставляется при уходе приложения в фон (Lifecycle.ON_STOP).
     */
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked

    /**
     * false, пока DataStore не отдал реальное значение `hasPin`.
     *
     * Раньше решение «показывать замок или нет» принималось в composable по
     * `settings.hasPin`, а `settings` до чтения DataStore равен
     * `AppSettings()` с `hasPin = false`. Из-за гонки между `ready` и первым
     * значением настроек вызывался `markUnlocked()`, и холодный старт
     * открывался мимо PIN. Теперь блокировка решается ЗДЕСЬ, один раз.
     */
    private val _lockChecked = MutableStateFlow(false)
    val lockChecked: StateFlow<Boolean> = _lockChecked

    init {
        viewModelScope.launch {
            graph.settings.settings
                .map { it.hasPin }
                .distinctUntilChanged()
                .catch { emit(false) }
                .collect { hasPin ->
                    if (!_lockChecked.value) {
                        // Первое настоящее значение: только оно решает,
                        // заблокировано приложение или нет.
                        _locked.value = hasPin
                        _lockChecked.value = true
                    } else if (!hasPin) {
                        // PIN убрали в настройках — не держим пользователя
                        // на экране блокировки.
                        _locked.value = false
                    }
                    // PIN только что установили: не блокируем текущую сессию,
                    // замок появится при следующем ON_STOP.
                }
        }
    }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()

    private val _diagnostics = MutableStateFlow<List<DiagnosticStep>>(emptyList())
    val diagnostics: StateFlow<List<DiagnosticStep>> = _diagnostics

    private data class DashboardCore(
        val lessons: List<Lesson>,
        val tomorrow: List<Lesson>,
        val newGrades: List<Grade>,
        val subjects: List<Subject>,
        val totals: List<PeriodTotal>,
    )

    private val _homeDate = MutableStateFlow(DateTools.todayString())
    val homeDate: StateFlow<String> = _homeDate

    fun shiftHomeDate(days: Long) {
        val current = DateTools.parseDate(_homeDate.value) ?: DateTools.today()
        _homeDate.value = DateTools.format(current.plusDays(days))
    }

    fun goToday() {
        _homeDate.value = DateTools.todayString()
    }

    fun selectHomeDate(date: String) {
        if (DateTools.parseDate(date) != null) _homeDate.value = date
    }

    // --- Дашборд ------------------------------------------------------------

    fun moveDashboardCard(type: DashboardCardType, delta: Int) {
        val order = DashboardCardType.ordered(settings.value).toMutableList()
        val index = order.indexOf(type)
        if (index < 0) return
        val target = (index + delta).coerceIn(0, order.lastIndex)
        if (target == index) return
        order.add(target, order.removeAt(index))
        viewModelScope.launch {
            graph.settings.setDashboardOrder(order.map { it.id })
        }
    }

    fun toggleDashboardCard(type: DashboardCardType) {
        val hidden = DashboardCardType.hidden(settings.value).toMutableSet()
        if (!hidden.remove(type.id)) hidden.add(type.id)
        viewModelScope.launch {
            graph.settings.setDashboardConfigured(true)
            graph.settings.setDashboardHidden(hidden.sorted())
        }
    }

    /** Явное включение/выключение виджета из настроек главного экрана. */
    fun setDashboardCardVisible(type: DashboardCardType, visible: Boolean) {
        val hidden = DashboardCardType.hidden(settings.value).toMutableSet()
        if (visible) hidden.remove(type.id) else hidden.add(type.id)
        viewModelScope.launch {
            graph.settings.setDashboardConfigured(true)
            graph.settings.setDashboardHidden(hidden.sorted())
        }
    }

    /** Сохранить выбранные предметы для виджета «Мои предметы». */
    fun setTrackedSubjects(guids: List<String>) {
        viewModelScope.launch {
            graph.settings.setTrackedSubjects(guids.map { it.trim() }.filter { it.isNotBlank() }.joinToString(","))
        }
    }

    fun resetDashboard() {
        viewModelScope.launch {
            graph.settings.setDashboardConfigured(false)
            graph.settings.setDashboardOrder(emptyList())
            graph.settings.setDashboardHidden(emptyList())
        }
    }

    val dashboard: StateFlow<DashboardData> = combine(activeAccount, _homeDate) { account, date ->
        account to date
    }
        .flatMapLatest { (account, selectedDate) ->
            if (account == null) {
                flowOf(DashboardData())
            } else {
                val todayDate = DateTools.parseDate(selectedDate) ?: DateTools.today()
                val today = DateTools.format(todayDate)
                val tomorrow = DateTools.format(todayDate.plusDays(1))
                val core: Flow<DashboardCore> = combine(
                    graph.diary.lessonFlow(today),
                    graph.diary.lessonFlow(tomorrow),
                    graph.diary.newGrades(),
                    graph.diary.subjects(),
                    graph.diary.periodTotals(),
                ) { lessons, tomorrowLessons, grades, subjects, totals ->
                    DashboardCore(lessons, tomorrowLessons, grades, subjects, totals)
                }
                combine(core, graph.diary.periods(), settings) { data, periods, appSettings ->
                    val visibleSubjects = data.subjects.filterNot { it.hidden }
                    val averages = visibleSubjects.map { it.average }.filter { it > 0 }
                    val average = if (averages.isEmpty()) 0.0 else averages.average()
                    val today = DateTools.today()
                    val holiday = HolidayCalculator.currentOrNext(
                        today = today,
                        ranges = HolidayCalculator.ranges(
                            periods = periods,
                            today = today,
                            customStart = DateTools.parseDate(appSettings.holidayDate),
                            customName = appSettings.holidayName,
                        ),
                    )
                    val next = data.lessons.firstOrNull { lesson ->
                        DateTools.parseTime(lesson.timeBegin)?.let { it >= LocalTime.now() } ?: false
                    } ?: data.lessons.firstOrNull()
                    DashboardData(
                        account = account,
                        lessons = data.lessons,
                        tomorrow = data.tomorrow,
                        newGrades = data.newGrades,
                        homeworkLeft = (data.lessons + data.tomorrow)
                            .filter { it.homework.isNotBlank() && it.status != HomeworkStatus.DONE },
                        average = (average * 100).toInt() / 100.0,
                        subjects = visibleSubjects,
                        periodTotals = data.totals,
                        holidayDays = holiday?.days,
                        holidayName = holiday?.range?.name ?: appSettings.holidayName,
                        holidayRange = holiday?.range?.let { range ->
                            "${DateTools.formatShort(range.start)} – ${DateTools.formatShort(range.end)}"
                        }.orEmpty(),
                        holidayActive = holiday?.active == true,
                        nextLesson = next,
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardData())

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            graph.diary.syncEverything()
            if (!silent) {
                val state = graph.diary.syncState.value
                _events.emit(
                    when {
                        state.syncing -> "Обновляем…"
                        state.message.isNotBlank() -> state.message
                        else -> "Данные обновлены"
                    },
                )
            }
        }
    }

    fun refreshDay(date: String) {
        viewModelScope.launch {
            val ok = graph.diary.refreshDay(date)
            if (!ok) _events.emit("Не удалось загрузить день. Показаны сохранённые данные.")
        }
    }

    suspend fun loginWithSid(sid: String): LoginOutcome = graph.auth.loginWithSid(sid)

    suspend fun loginWithPassword(login: String, password: String): LoginOutcome =
        graph.auth.loginWithPassword(login, password)

    suspend fun loginManually(input: String, login: String = "", password: String = ""): LoginOutcome =
        graph.auth.loginManually(input, login, password)

    /** Локальный демо-вход: данные из assets/demo, сеть не нужна. */
    suspend fun loginDemoLocal(): LoginOutcome = runCatching {
        LoginOutcome(graph.demo.enterDemo())
    }.getOrElse {
        LoginOutcome(null, "Не удалось открыть демо-режим: ${it.message ?: "неизвестная ошибка"}")
    }

    /** Проверка реального демо-доступа на сервере (логин и пароль из задания). */
    suspend fun loginDemoServer(): LoginOutcome =
        graph.auth.loginWithPassword("000-000-001 12", "test")

    /**
     * Локальный демо-вход из UI. Выполняется в scope ViewModel, чтобы смена экрана
     * не отменяла заполнение демо-базы на середине.
     */
    fun startLocalDemo(onError: (String) -> Unit) {
        viewModelScope.launch {
            val outcome = loginDemoLocal()
            if (outcome.account == null) {
                onError(outcome.error ?: "Не удалось открыть демо-режим")
            }
        }
    }

    fun enterDemo() {
        viewModelScope.launch {
            runCatching { graph.demo.enterDemo() }
                .onSuccess {
                    _decoy.value = false
                    _events.emit("Демо-режим включён")
                }
                .onFailure { _events.emit(it.message ?: "Не удалось включить демо-режим") }
        }
    }

    fun exitDemo() {
        viewModelScope.launch {
            val account = graph.demo.exitDemo()
            _decoy.value = false
            _events.emit(
                if (account == null) "Вы вышли из демо-режима"
                else "Демо-режим выключен. Возвращён профиль «${account.shortName}»",
            )
            refresh(silent = true)
        }
    }

    fun resetDemo() {
        viewModelScope.launch {
            runCatching { graph.demo.resetDemo() }
                .onSuccess { _events.emit("Демо-данные сброшены") }
                .onFailure { _events.emit(it.message ?: "Не удалось сбросить демо-данные") }
        }
    }

    fun switchAccount(guid: String) {
        viewModelScope.launch {
            graph.auth.switchTo(guid)
            _events.emit("Профиль переключён")
            refresh(silent = true)
        }
    }

    fun logout() {
        viewModelScope.launch {
            if (graph.settings.current().demoMode) {
                val account = graph.demo.exitDemo()
                _decoy.value = false
                _events.emit(
                    if (account == null) "Вы вышли из демо-режима"
                    else "Возвращён профиль «${account.shortName}»",
                )
            } else {
                graph.auth.logoutEverywhere()
                _events.emit("Вы вышли из аккаунта. Кэш сохранён для офлайн-доступа.")
            }
        }
    }

    fun deleteAccount(guid: String) {
        viewModelScope.launch {
            graph.auth.delete(guid)
            _events.emit("Профиль удалён")
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            graph.settings.completeOnboarding()
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch { graph.settings.replayOnboarding() }
    }

    fun setHomework(lesson: Lesson, status: HomeworkStatus) {
        viewModelScope.launch {
            graph.diary.setHomework(lesson, status)
            if (graph.settings.current().haptics) {
                // Тактильный отклик обрабатывается на уровне UI.
            }
        }
    }

    fun saveHomeworkNote(lesson: Lesson, note: String, photoUri: String) {
        viewModelScope.launch {
            graph.diary.saveHomeworkNote(lesson, note, photoUri)
            _events.emit("Домашняя работа сохранена")
        }
    }

    fun addCustomLesson(
        date: String,
        number: Int,
        subject: String,
        cabinet: String,
        begin: String,
        end: String,
        homework: String,
    ) {
        viewModelScope.launch {
            graph.diary.addCustomLesson(date, number, subject, cabinet, begin, end, homework)
            _events.emit("Урок добавлен")
        }
    }

    fun removeCustomLesson(id: String) {
        viewModelScope.launch {
            graph.diary.removeCustomLesson(id)
            _events.emit("Урок удалён")
        }
    }

    fun markGradesSeen() {
        viewModelScope.launch { graph.diary.markGradesSeen() }
    }

    suspend fun unlock(pin: String): UnlockResult {
        val check = graph.settings.verifyPin(pin)
        return when (check) {
            ru.csho.diary.data.settings.PinCheck.MAIN -> {
                _decoy.value = false
                _locked.value = false
                UnlockResult.MAIN
            }
            ru.csho.diary.data.settings.PinCheck.DECOY -> {
                _decoy.value = true
                _locked.value = false
                UnlockResult.DECOY
            }
            else -> UnlockResult.WRONG
        }
    }

    fun unlockBiometric() {
        _decoy.value = false
        _locked.value = false
    }

    /** Блокировка при уходе в фон: вызывается из ON_STOP. */
    fun lockIfProtected() {
        if (settings.value.hasPin) _locked.value = true
    }

    /** PIN только что установлен или удалён — не показываем замок сразу. */
    fun markUnlocked() {
        _locked.value = false
    }

    /** Аватар из системной галереи: копируем файл и запоминаем путь. */
    fun setAvatar(uri: Uri) {
        viewModelScope.launch {
            val saved = AvatarStore.save(AppGraph.appContext, uri)
            if (saved == null) {
                _events.emit("Не удалось открыть изображение")
                return@launch
            }
            val previous = settings.value.avatarPath
            graph.settings.setAvatar(saved)
            if (previous.isNotBlank() && previous != saved) AvatarStore.delete(previous)
            _events.emit("Аватар обновлён")
        }
    }

    fun resetProtection() {
        viewModelScope.launch {
            graph.settings.clearPin()
            graph.settings.clearDecoyPin()
            graph.settings.setBiometric(false)
            graph.auth.logoutEverywhere()
            _decoy.value = false
            _locked.value = false
            _events.emit("Защита сброшена. Войдите заново.")
        }
    }

    fun panic() {
        _decoy.value = true
        _events.tryEmit("Безопасный режим включён")
    }

    fun exitDecoy() {
        _decoy.value = false
    }

    fun saveSettings(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
        }
    }

    /** Изменение настроек из UI: репозиторий передаётся, чтобы экраны не знали про AppGraph. */
    fun update(block: suspend (ru.csho.diary.data.settings.SettingsRepository) -> Unit) {
        viewModelScope.launch {
            runCatching { block(graph.settings) }
                .onFailure { _events.emit(it.message ?: "Не удалось сохранить настройку") }
        }
    }

    suspend fun runDiagnostics(): DiagnosticReport {
        val steps = graph.diary.diagnostics()
        _diagnostics.value = steps
        val offline = steps.firstOrNull { it.title == "Интернет" }?.ok == false ||
            steps.firstOrNull { it.title == "Дневник" }?.ok == false
        return DiagnosticReport(
            steps = steps,
            verdict = when {
                steps.any { it.title == "Интернет" && !it.ok } -> "Нет подключения к интернету"
                steps.any { it.title == "Дневник" && !it.ok } -> "Сервер дневника недоступен"
                else -> "Всё работает"
            },
            offlineRecommended = offline,
        )
    }

    fun toast(message: String) {
        _events.tryEmit(message)
    }
}

class AppVmFactory(private val graph: AppGraph) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(AppViewModel::class.java) -> AppViewModel(graph) as T
        modelClass.isAssignableFrom(ScheduleViewModel::class.java) -> ScheduleViewModel(graph) as T
        modelClass.isAssignableFrom(GradesViewModel::class.java) -> GradesViewModel(graph) as T
        modelClass.isAssignableFrom(NotesViewModel::class.java) -> NotesViewModel(graph) as T
        modelClass.isAssignableFrom(ToolsViewModel::class.java) -> ToolsViewModel(graph) as T
        modelClass.isAssignableFrom(MoreViewModel::class.java) -> MoreViewModel(graph) as T
        else -> error("Неизвестная ViewModel: ${modelClass.name}")
    }
}

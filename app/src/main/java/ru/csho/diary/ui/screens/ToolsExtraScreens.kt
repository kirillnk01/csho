package ru.csho.diary.ui.screens

import ru.csho.diary.ui.theme.pill
import ru.csho.diary.ui.components.PillButton
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.data.remote.NetworkLogStore
import ru.csho.diary.domain.model.DiagnosticReport
import ru.csho.diary.domain.model.DiagnosticStep
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.TeacherNote
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.GradesViewModel
import ru.csho.diary.ui.MoreViewModel
import ru.csho.diary.ui.NotesViewModel
import ru.csho.diary.ui.ToolsViewModel
import ru.csho.diary.ui.weightedAverageOf
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.BarChart
import ru.csho.diary.ui.components.DonutChart
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.components.SmallPill
import ru.csho.diary.ui.components.StatTile
import ru.csho.diary.ui.components.subjectIcon
import ru.csho.diary.widget.GradesWidgetReceiver
import ru.csho.diary.widget.ScheduleWidgetReceiver
import ru.csho.diary.widget.UpcomingWidgetReceiver
import java.text.SimpleDateFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@Composable
fun SearchScreen(vm: ToolsViewModel, navigateBack: () -> Unit, navigate: (String) -> Unit) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val lessonQuery by vm.lessonSearch.collectAsStateWithLifecycle()
    val lessonHits by vm.lessonHits.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf(0) }
    var openLesson by remember { mutableStateOf<Lesson?>(null) }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Поиск", navigateBack)
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text("Темы и ДЗ") },
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text("Всё") },
            )
        }
        OutlinedTextField(
            value = if (mode == 0) lessonQuery else query,
            onValueChange = { if (mode == 0) vm.setLessonQuery(it) else vm.setQuery(it) },
            label = { Text(if (mode == 0) "Тема, домашнее задание, предмет" else "Оценки, заметки, предметы") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            singleLine = true,
            shape = MaterialTheme.shapes.pill,
            // Залитая таблетка без обводки, как поле ввода на референсе.
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        )

        if (mode == 0) {
            if (lessonQuery.length < 2) {
                EmptyState(
                    title = "Начните вводить",
                    message = "Найдём уроки по теме, домашнему заданию или названию предмета за последние 90 дней.",
                )
            } else if (lessonHits.isEmpty()) {
                EmptyState("Ничего не найдено", "Попробуйте другое слово или обновите данные.")
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lessonHits, key = { it.id }) { lesson ->
                        AppCard(modifier = Modifier.fillMaxWidth(), onClick = { openLesson = lesson }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        lesson.subject,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "${lesson.date} • ${lesson.timeRange}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                SmallPill("урок ${lesson.number}")
                            }
                            if (lesson.topic.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(lesson.topic, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                            if (lesson.homework.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "ДЗ: ${lesson.homework}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (query.length < 2) {
                EmptyState(
                    title = "Начните вводить",
                    message = "Поиск по оценкам, заметкам и предметам в локальном кэше.",
                )
            } else if (results.isEmpty()) {
                EmptyState("Ничего не найдено", "Попробуйте другой запрос.")
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(results, key = { it.kind + it.title + it.subtitle }) { hit ->
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { navigate(hit.route) },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SmallPill(hit.kind)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    hit.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (hit.subtitle.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    hit.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    openLesson?.let { lesson ->
        AlertDialog(
            onDismissRequest = { openLesson = null },
            title = { Text(lesson.subject) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${lesson.date} • ${lesson.timeRange} • ${lesson.cabinet}")
                    if (lesson.topic.isNotBlank()) Text("Тема: ${lesson.topic}")
                    if (lesson.homework.isNotBlank()) Text("ДЗ: ${lesson.homework}")
                    Text(
                        listOfNotNull(lesson.teacher.takeIf { it.isNotBlank() }, lesson.gradeType.takeIf { it.isNotBlank() })
                            .joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(lesson.homework))
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Копировать ДЗ")
                }
            },
            dismissButton = { TextButton(onClick = { openLesson = null }) { Text("Закрыть") } },
        )
    }
}

@Composable
fun AnalyticsScreen(vm: GradesViewModel, navigateBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Аналитика считается только по выбранному полугодию/четверти/году.
    val grades: List<Grade> = state.periodGrades

    val months = (0..5).map { YearMonth.now().minusMonths(it.toLong()) }.reversed()
    val monthly = months.map { month ->
        val list = grades.filter { grade ->
            DateTools.parseDate(grade.date)?.let { YearMonth.from(it) == month } ?: false
        }
        month.format(DateTimeFormatter.ofPattern("LLL", Locale("ru"))) to
            weightedAverageOf(list)
    }
    val recentAvg = averageOf(grades.filter {
        DateTools.parseDate(it.date)?.let { date -> date >= DateTools.today().minusDays(30) } ?: false
    })
    val overallAverage = averageOf(grades)
    val overallPredicted = averageToMark(overallAverage)
    val previousAvg = averageOf(grades.filter {
        val date = DateTools.parseDate(it.date) ?: return@filter false
        date in DateTools.today().minusDays(60)..DateTools.today().minusDays(31)
    })
    val periodSubjects = state.summaries.map { it.subject to weightedAverageOf(it.grades) }
    val best = periodSubjects.filter { it.second > 0 }.maxByOrNull { it.second }
    val hardest = periodSubjects.filter { it.second > 0 }.minByOrNull { it.second }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Аналитика", navigateBack)
        PeriodSwitcher(
            state = state,
            onKind = vm::selectKind,
            onPeriod = vm::setPeriod,
        )
        Spacer(Modifier.height(12.dp))
        if (grades.isEmpty()) {
            EmptyState(
                title = "Мало данных",
                message = "Когда появятся оценки, здесь будет динамика, распределение и советы.",
            )
            return@Column
        }

        AnimatedContent(
            targetState = state.periodIndex,
            transitionSpec = {
                (
                    fadeIn(tween(220)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                    ) togetherWith fadeOut(tween(140))
            },
            label = "analyticsPeriod",
        ) { _ ->
        Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatTile(
                label = "Средний",
                value = FormatTools.number(overallAverage, 2),
                hint = "${grades.size} оценок • ${state.periodLabel}",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "30 дней",
                value = if (recentAvg > 0) FormatTools.number(recentAvg, 2) else "—",
                hint = trendHint(recentAvg, previousAvg),
                accent = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Прогноз",
                value = overallPredicted.takeIf { it > 0 }?.toString() ?: "—",
                hint = "итоговая",
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader(title = "Динамика по месяцам")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            BarChart(values = monthly, maxValue = 5.0)
        }

        SectionHeader(title = "Распределение оценок")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            DonutChart(
                segments = listOf(
                    "Пятёрки" to (state.fives to MaterialTheme.colorScheme.primary),
                    "Четвёрки" to (state.fours to MaterialTheme.colorScheme.secondary),
                    "Тройки" to (state.threes to MaterialTheme.colorScheme.tertiary),
                    "Двойки" to (state.twos to MaterialTheme.colorScheme.error),
                ),
                centerTitle = "всего",
                centerValue = grades.size.toString(),
            )
        }

        }
        }
        SectionHeader(title = "Инсайты")
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InsightCard(
                icon = Icons.Rounded.Insights,
                title = "Сильный предмет",
                text = best?.let { "${it.first.name} — средний ${FormatTools.number(it.second, 2)}. Держите планку." }
                    ?: "Пока недостаточно данных.",
            )
            InsightCard(
                icon = Icons.Rounded.ErrorOutline,
                title = "Требует внимания",
                text = hardest?.let { "${it.first.name} — средний ${FormatTools.number(it.second, 2)}. Стоит подтянуть до цели." }
                    ?: "Пока недостаточно данных.",
            )
            InsightCard(
                icon = Icons.Rounded.CalendarMonth,
                title = "Тренд",
                text = when {
                    recentAvg <= 0.0 -> "Нет оценок за последние 30 дней."
                    previousAvg <= 0.0 -> "Средний за 30 дней: ${FormatTools.number(recentAvg, 2)}."
                    recentAvg > previousAvg + 0.1 -> "Средний вырос на ${FormatTools.number(recentAvg - previousAvg, 2)} за месяц. Так держать!"
                    recentAvg < previousAvg - 0.1 -> "Средний упал на ${FormatTools.number(previousAvg - recentAvg, 2)} за месяц."
                    else -> "Средний стабилен: ${FormatTools.number(recentAvg, 2)}."
                },
            )
        }

        SectionHeader(title = "По предметам")
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.subjects.filterNot { it.hidden }.forEach { subject ->
                val count = grades.count { it.subjectGuid == subject.subjectGuid }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        subjectIcon(subject.name),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(subject.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$count оценок • ${subject.tag}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        FormatTools.number(subject.average, 2),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = averageColor(subject.average),
                    )
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun averageOf(list: List<Grade>): Double = weightedAverageOf(list)

private fun trendHint(recent: Double, previous: Double): String = when {
    recent <= 0.0 -> "нет оценок"
    previous <= 0.0 -> "средний"
    recent > previous + 0.1 -> "+${FormatTools.number(recent - previous, 2)}"
    recent < previous - 0.1 -> "−${FormatTools.number(previous - recent, 2)}"
    else -> "стабильно"
}

@Composable
private fun InsightCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    text: String,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ArchiveScreen(vm: MoreViewModel, navigateBack: () -> Unit) {
    val items by vm.archive.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Архив", onBack = navigateBack, action = {
            TextButton(onClick = { vm.makeSnapshot { message = it } }) { Text("Срез") }
        })
        if (message != null) {
            Text(
                message.orEmpty(),
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (items.isEmpty()) {
            EmptyState(
                title = "Архив пуст",
                message = "Сохраните срез оценок перед четвертью — потом сможете сравнить.",
                action = "Сохранить срез",
                onAction = { vm.makeSnapshot { message = it } },
            )
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { open = item.title to item.payload },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    DateTools.humanDateTime(item.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { deleteId = item.id }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить")
                            }
                        }
                    }
                }
            }
        }
    }

    open?.let { (title, payload) ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(title) },
            text = {
                Text(
                    payload,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .height(320.dp)
                        .verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { open = null }) { Text("Закрыть") } },
        )
    }
    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Удалить срез?") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteArchive(id)
                    deleteId = null
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Отмена") } },
        )
    }
}

@Composable
fun BackupScreen(vm: ToolsViewModel, navigateBack: () -> Unit) {
    val files by vm.backupFiles.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var importDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Резервная копия", navigateBack)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text("Экспорт", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Сохраняются настройки, заметки, статусы домашки, цели и свои уроки. " +
                        "Аккаунт и токены в копию не попадают.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                clipboard.setText(AnnotatedString(vm.exportBackupText()))
                                message = "JSON скопирован в буфер"
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("В буфер")
                    }
                    PillButton(
                        onClick = { vm.exportBackupFile { message = it } },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("В файл")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text("Импорт", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Вставьте JSON из буфера или выберите сохранённый файл ниже.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        onClick = {
                            val text = clipboard.getText()?.text
                            if (text.isNullOrBlank()) {
                                message = "Буфер пуст"
                            } else {
                                vm.importBackup(text) { message = it }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Из буфера")
                    }
                    PillButton(
                        onClick = {
                            importText = clipboard.getText()?.text.orEmpty()
                            importDialog = true
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Вставить")
                    }
                }
            }

            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    message.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            SectionHeader(title = "Файлы на устройстве", action = "Обновить", onAction = vm::refreshBackups)
            if (files.isEmpty()) {
                Text(
                    "Файлов пока нет. Создайте копию кнопкой «В файл».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                files.forEach { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            Text(
                                "${SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.ROOT).format(Date(file.lastModified()))} • ${file.length() / 1024} КБ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.restoreFile(file) { message = it } }) {
                            Icon(Icons.Rounded.Restore, contentDescription = "Восстановить")
                        }
                        IconButton(onClick = {
                            file.delete()
                            vm.refreshBackups()
                            message = "Файл удалён"
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить")
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Резервные копии хранятся в приватной папке приложения и не передаются в интернет.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (importDialog) {
        AlertDialog(
            onDismissRequest = { importDialog = false },
            title = { Text("Импорт из JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("JSON резервной копии") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    importDialog = false
                    vm.importBackup(importText) { message = it }
                }) { Text("Импортировать") }
            },
            dismissButton = { TextButton(onClick = { importDialog = false }) { Text("Отмена") } },
        )
    }
}

@Composable
fun DiagnosticsScreen(
    appVm: AppViewModel,
    toolsVm: ToolsViewModel,
    navigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var report by remember { mutableStateOf<DiagnosticReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val logs by NetworkLogStore.logs.collectAsStateWithLifecycle()

    fun run() {
        loading = true
        scope.launch {
            report = appVm.runDiagnostics()
            loading = false
        }
    }

    LaunchedEffect(Unit) { run() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Диагностика", navigateBack) {
            IconButton(onClick = ::run) {
                Icon(Icons.Rounded.Restore, contentDescription = "Повторить")
            }
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            if (loading) {
                LinearProgress()
            }
            val current = report
            if (current != null) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    container = if (current.offlineRecommended)
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                ) {
                    val onContainer = if (current.offlineRecommended) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    Text(
                        current.verdict,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onContainer,
                    )
                    Text(
                        if (current.offlineRecommended)
                            "Приложение продолжит работать с сохранёнными данными."
                        else "Сеть и авторизация в порядке.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onContainer.copy(alpha = 0.85f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                current.steps.forEach { step -> DiagnosticRow(step) }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            clipboard.setText(
                                AnnotatedString(
                                    buildString {
                                        appendLine("ЦШО • диагностика")
                                        appendLine(current.verdict)
                                        current.steps.forEach { appendLine("${it.title}: ${if (it.ok) "OK" else "ОШИБКА"} — ${it.detail}") }
                                        appendLine()
                                        logs.take(10).forEach { appendLine("${it.responseCode} ${it.url} ${it.durationMs} мс") }
                                    },
                                ),
                            )
                            message = "Отчёт скопирован"
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Копировать")
                    }
                    PillButton(onClick = ::run, modifier = Modifier.weight(1f)) {
                        Text("Повторить")
                    }
                }
            }

            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(message.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            SectionHeader(title = "Кэш и данные")
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Очистка удалит загруженные уроки, оценки и расписание звонков. Заметки, цели и настройки останутся.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                PillButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Очистить локальный кэш")
                }
            }

            SectionHeader(title = "Последние запросы", action = "Очистить", onAction = { NetworkLogStore.clear() })
            if (logs.isEmpty()) {
                Text(
                    "Журнал пуст. Он заполняется при сетевых запросах.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    logs.take(12).forEach { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (log.responseCode == 0) "ERR" else log.responseCode.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (log.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.width(36.dp),
                            )
                            Text(
                                log.url.substringAfter("/api/v2/").take(38),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${log.durationMs} мс",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Логи не содержат паролей и токенов: чувствительные поля маскируются.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить кэш?") },
            text = { Text("Данные будут загружены заново при следующем обновлении.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    toolsVm.clearCache { message = it }
                    run()
                }) { Text("Очистить") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun DiagnosticRow(step: DiagnosticStep) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (step.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (step.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(step.title, style = MaterialTheme.typography.titleSmall)
            Text(
                step.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LinearProgress() {
    androidx.compose.material3.LinearProgressIndicator(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    )
}

@Composable
fun WidgetsScreen(navigateBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }

    fun pin(receiver: Class<*>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            message = "Добавьте виджет вручную: долгое нажатие на рабочем столе → Виджеты."
            return
        }
        val manager = AppWidgetManager.getInstance(context)
        if (manager.isRequestPinAppWidgetSupported) {
            val component = ComponentName(context, receiver)
            manager.requestPinAppWidget(component, null, null)
        } else {
            message = "Добавьте виджет вручную: долгое нажатие на рабочем столе → Виджеты."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Виджеты", navigateBack)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                "Виджеты используют локальный кэш и не требуют открытия приложения.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            WidgetCard(
                icon = Icons.Rounded.CalendarMonth,
                title = "Расписание на сегодня",
                text = "Пять ближайших уроков с временем, кабинетом и домашкой.",
                onAdd = { pin(ScheduleWidgetReceiver::class.java) },
            )
            Spacer(Modifier.height(8.dp))
            WidgetCard(
                icon = Icons.Rounded.Insights,
                title = "Средний балл",
                text = "Средний по последним 20 оценкам и последняя оценка.",
                onAdd = { pin(GradesWidgetReceiver::class.java) },
            )
            Spacer(Modifier.height(8.dp))
            WidgetCard(
                icon = Icons.Rounded.CheckCircle,
                title = "Ближайшее важное",
                text = "Контрольная или невыполненная домашка на 4 дня вперёд.",
                onAdd = { pin(UpcomingWidgetReceiver::class.java) },
            )
            if (message != null) {
                Spacer(Modifier.height(10.dp))
                Text(message.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(16.dp))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text("Совет", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Виджеты обновляются каждые 30 минут через WorkManager. На некоторых прошивках нужно " +
                        "разрешить автозапуск приложения.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun WidgetCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    text: String,
    onAdd: () -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        PillButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Добавить на главный экран")
        }
    }
}

@Composable
fun TeachersScreen(vm: NotesViewModel, navigateBack: () -> Unit) {
    val teachers by vm.teachers.collectAsStateWithLifecycle()
    var edit by remember { mutableStateOf<TeacherNote?>(null) }
    var create by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<TeacherNote?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Учителя", navigateBack) {
            IconButton(onClick = { create = true }) {
                Icon(Icons.Rounded.Groups, contentDescription = "Добавить")
            }
        }
        if (teachers.isEmpty()) {
            EmptyState(
                title = "Список пуст",
                message = "Сохраните кабинеты и заметки об учителях, чтобы не искать их по всему дневнику.",
                action = "Добавить учителя",
                onAction = { create = true },
            )
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(teachers, key = { it.id }) { teacher ->
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { edit = teacher },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    teacher.name.split(" ").firstOrNull()?.firstOrNull()?.uppercase() ?: "У",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(teacher.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOfNotNull(
                                        teacher.subject.takeIf { it.isNotBlank() },
                                        teacher.cabinet.takeIf { it.isNotBlank() }?.let { "каб. $it" },
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { delete = teacher }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить")
                            }
                        }
                        if (teacher.note.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(teacher.note, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (create || edit != null) {
        val teacher = edit
        TeacherDialog(
            teacher = teacher,
            onDismiss = {
                create = false
                edit = null
            },
            onSave = { name, subject, cabinet, note ->
                vm.saveTeacher(teacher?.id, name, subject, cabinet, note)
                create = false
                edit = null
            },
        )
    }
    delete?.let { teacher ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("Удалить учителя?") },
            text = { Text(teacher.name) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteTeacher(teacher.id)
                    delete = null
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun TeacherDialog(
    teacher: TeacherNote?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember(teacher?.id) { mutableStateOf(teacher?.name.orEmpty()) }
    var subject by remember(teacher?.id) { mutableStateOf(teacher?.subject.orEmpty()) }
    var cabinet by remember(teacher?.id) { mutableStateOf(teacher?.cabinet.orEmpty()) }
    var note by remember(teacher?.id) { mutableStateOf(teacher?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (teacher == null) "Новый учитель" else "Учитель") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Имя") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Предмет") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = cabinet,
                    onValueChange = { cabinet = it },
                    label = { Text("Кабинет") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Заметка") },
                    minLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, subject, cabinet, note) },
                enabled = name.isNotBlank(),
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

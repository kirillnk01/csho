package ru.csho.diary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.csho.diary.core.DateTools
import ru.csho.diary.domain.PinnedLessons
import ru.csho.diary.domain.model.BellTime
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.ui.ScheduleViewModel
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.components.GradePill
import ru.csho.diary.ui.components.HomeworkSection
import ru.csho.diary.ui.components.LessonDetailSheet
import ru.csho.diary.ui.components.PinnedBadge
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.components.SmallPill
import ru.csho.diary.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    vm: ScheduleViewModel,
    navigate: (String) -> Unit,
    decoy: Boolean,
) {
    val selected by vm.selectedDate.collectAsStateWithLifecycle()
    val lessons by vm.lessons.collectAsStateWithLifecycle()
    val week by vm.week.collectAsStateWithLifecycle()
    val bells by vm.bells.collectAsStateWithLifecycle()
    val nextHomework by vm.nextHomework.collectAsStateWithLifecycle()
    val pinnedCsv by vm.pinned.collectAsStateWithLifecycle()
    val pinnedKeys = remember(pinnedCsv) { PinnedLessons.parse(pinnedCsv) }
    val selectedDate = DateTools.parseDate(selected) ?: DateTools.today()
    val monday = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())
    var detail by remember { mutableStateOf<Lesson?>(null) }
    var addDialog by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadWeek() }
    // Ключ — только уроки выбранного дня. Обновление `week` после фонового
    // запроса не должно перезапускать загрузку и отменять её на полпути.
    androidx.compose.runtime.LaunchedEffect(lessons) {
        vm.loadNextHomework(lessons, week)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                LargeTopAppBar(
                    title = {
                        Column {
                            Text(
                                "Дневник",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                "${DateTools.format(monday)} — ${DateTools.format(monday.plusDays(6))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { vm.shiftWeek(-7) }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Предыдущая неделя")
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.shiftWeek(7) }) {
                            Icon(Icons.Rounded.ArrowForward, contentDescription = "Следующая неделя")
                        }
                        IconButton(onClick = { navigate("search") }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Поиск")
                        }
                    },
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
            ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                (0..6).forEach { offset ->
                    val date = monday.plusDays(offset.toLong())
                    val active = date == selectedDate
                    val isToday = date == DateTools.today()
                    val dayLessons = week.filter { it.date == DateTools.format(date) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            )
                            .clickable { vm.select(date) }
                            .padding(vertical = Spacing.s),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            DateTools.shortWeekday(date),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                        if (isToday) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary,
                                    ),
                            )
                        } else if (dayLessons.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${DateTools.weekdayName(selectedDate)}, ${DateTools.format(selectedDate)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (selectedDate != DateTools.today()) {
                    TextButton(onClick = { vm.select(DateTools.today()) }) {
                        Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Сегодня")
                    }
                }
            }

            if (bells.isNotEmpty()) {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(bells, key = { it.number }) { bell ->
                        SmallBell(bell)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // Закреплённые предметы — отдельной полосой и первыми в списке.
            if (pinnedKeys.isNotEmpty()) {
                PinnedStrip(
                    keys = pinnedKeys,
                    nameOf = { key ->
                        (week + lessons).firstOrNull { PinnedLessons.keyOf(it) == key }?.subject
                            ?: key.removePrefix("g:").removePrefix("s:").substringBefore("|")
                    },
                    onUnpin = { key -> vm.unpin(key) },
                )
            }

            if (lessons.isEmpty()) {
                EmptyState(
                    title = "Уроков нет",
                    message = "На этот день нет уроков или данные ещё не загружены. Потяните экран обновления или добавьте урок вручную.",
                    action = "Добавить урок",
                    onAction = { addDialog = true },
                )
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PinnedLessons.orderFirst(lessons, pinnedCsv) { PinnedLessons.keyOf(it) }
                        .forEach { lesson ->
                            val key = PinnedLessons.keyOf(lesson)
                            LessonTimelineCard(
                                lesson = lesson,
                                decoy = decoy,
                                pinned = pinnedKeys.contains(key),
                                nextHomework = nextHomework[lesson.id],
                                onOpen = { detail = lesson },
                                onLongPress = { vm.togglePin(lesson) },
                                onTogglePin = { vm.togglePin(lesson) },
                            )
                        }
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeaderAction(
                    icon = Icons.Rounded.Add,
                    label = "Добавить урок",
                    modifier = Modifier.weight(1f),
                    onClick = { addDialog = true },
                )
                HeaderAction(
                    icon = Icons.Rounded.NotificationsActive,
                    label = "Напомнить",
                    modifier = Modifier.weight(1f),
                    onClick = { navigate("notifications") },
                )
            }
            Spacer(Modifier.height(28.dp))
            }
        }
    }

    detail?.let { lesson ->
        LessonDetailSheet(
            lesson = lesson,
            nextHomework = nextHomework[lesson.id],
            onDismiss = { detail = null },
            onSaveNote = { note, photo ->
                vm.saveHomeworkNote(lesson, note, photo)
            },
        )
    }

    if (addDialog) {
        AddLessonDialog(
            onDismiss = { addDialog = false },
            onAdd = { number, subject, cabinet, begin, end, homework ->
                vm.addLesson(number, subject, cabinet, begin, end, homework)
                addDialog = false
            },
        )
    }
}

@Composable
private fun SmallBell(bell: BellTime) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                bell.number.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                if (bell.start.isNotBlank() && bell.end.isNotBlank()) {
                    "${bell.start}–${bell.end}"
                } else {
                    bell.name.ifBlank { bell.start }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LessonTimelineCard(
    lesson: Lesson,
    decoy: Boolean,
    onOpen: () -> Unit,
    nextHomework: String? = null,
    pinned: Boolean = false,
    onLongPress: () -> Unit = {},
    onTogglePin: () -> Unit = {},
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
        onLongClick = onLongPress,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.width(48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    lesson.number.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    lesson.timeBegin.ifBlank { "—" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    lesson.timeEnd,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!decoy) {
                        lesson.markNumber?.let { GradePill(it, compact = true) }
                    }
                }
                val subtitle = listOfNotNull(
                    lesson.cabinet.takeIf { it.isNotBlank() }?.let { "каб. $it" },
                    lesson.teacher.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (lesson.topic.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        lesson.topic,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val today = lesson.previousHomework.trim().takeIf { it.isNotEmpty() }
                // `HOMEWORK` этого урока — это задание к следующему уроку.
                // Если портал его ещё не заполнил, подстрахуемся значением
                // `HOMEWORK_PREVIOUS` следующего урока того же предмета.
                val next = lesson.homework.trim()
                    .ifEmpty { nextHomework?.trim().orEmpty() }
                    .ifEmpty { "Пока ничего не задано" }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    today?.let {
                        HomeworkSection("Домашнее задание на сегодня", it, muted = true)
                    }
                    HomeworkSection("Домашнее задание на следующий урок", next)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (pinned) {
                        PinnedBadge(text = "урок")
                        Spacer(Modifier.width(6.dp))
                    }
                    if (lesson.isCustom) {
                        SmallPill(
                            "своё",
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = if (pinned) "Открепить" else "Закрепить",
                            tint = if (pinned) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Полоса закреплённых предметов над списком уроков. Нажатие на пилюлю
 * снимает закрепление: так список можно быстро вернуть к обычному виду.
 */
@Composable
private fun PinnedStrip(
    keys: List<String>,
    nameOf: (String) -> String,
    onUnpin: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Закреплённые",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${keys.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(keys, key = { it }) { key ->
                Surface(
                    onClick = { onUnpin(key) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Открепить",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            nameOf(key),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun HeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AddLessonDialog(
    onDismiss: () -> Unit,
    onAdd: (Int, String, String, String, String, String) -> Unit,
) {
    var number by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var cabinet by remember { mutableStateOf("") }
    var begin by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var homework by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Свой урок") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Урок сохранится только на устройстве и не отправится в школу.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it.filter(Char::isDigit).take(2) },
                        label = { Text("№") },
                        singleLine = true,
                        modifier = Modifier.width(80.dp),
                    )
                    OutlinedTextField(
                        value = cabinet,
                        onValueChange = { cabinet = it },
                        label = { Text("Кабинет") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Предмет") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = begin,
                        onValueChange = { begin = it.take(5) },
                        label = { Text("Начало") },
                        placeholder = { Text("08:30") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it.take(5) },
                        label = { Text("Конец") },
                        placeholder = { Text("09:10") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = homework,
                    onValueChange = { homework = it },
                    label = { Text("Домашнее задание") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(
                        number.toIntOrNull() ?: 0,
                        subject.ifBlank { "Свой урок" },
                        cabinet,
                        begin,
                        end,
                        homework,
                    )
                },
                enabled = subject.isNotBlank(),
            ) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

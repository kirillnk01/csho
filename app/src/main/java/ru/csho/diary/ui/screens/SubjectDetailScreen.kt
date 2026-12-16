package ru.csho.diary.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.csho.diary.core.FormatTools
import ru.csho.diary.data.remote.DebugLogManager
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.PeriodTotal
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.ui.GradesViewModel
import ru.csho.diary.ui.components.ActionPill
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.GlassPanel
import ru.csho.diary.ui.components.StickerBadge
import ru.csho.diary.ui.theme.GradeShapeMorph
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.components.ErrorState
import ru.csho.diary.ui.components.GradeBadge
import ru.csho.diary.ui.components.GradeChangeBadge
import ru.csho.diary.ui.components.GradeDetailSheet
import ru.csho.diary.ui.components.GradePill
import ru.csho.diary.ui.components.bounceClick
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.components.SkeletonList
import ru.csho.diary.ui.components.StatTile
import ru.csho.diary.ui.components.subjectIcon
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.pill
import ru.csho.diary.ui.weightedAverageOf
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    guid: String,
    vm: GradesViewModel,
    navigateBack: () -> Unit,
    from: String = "",
    to: String = "",
) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Один и тот же Flow на всю композицию: раньше subjectGrades(guid)
    // создавался заново при каждой рекомпозиции и коллектор перезапускался.
    // from/to — период, выбранный на экране «Оценки». Пустые значения
    // означают «весь год» (режим «Год»).
    val gradesFlow = remember(vm, guid, from, to) { vm.subjectGrades(guid, from, to) }
    // Список уже ограничен переданным периодом. Никакой повторной
    // фильтрации по датам здесь нет — иначе она снова «съедала» оценки,
    // которые сервер вернул для этого периода.
    val grades by gradesFlow.collectAsStateWithLifecycle(emptyList())
    // Лог ровно перед отрисовкой списка: что реально дошло до UI-слоя.
    LaunchedEffect(grades) {
        DebugLogManager.log("Оценки/UI", "Лог UI: Пришло оценок = ${grades.size}")
        DebugLogManager.log(
            "Оценки/UI",
            "Лог UI: ${grades.map { it.value }}",
        )
    }
    val totals by remember(vm, guid) { vm.subjectTotals(guid) }
        .collectAsStateWithLifecycle(emptyList())
    val sync by vm.sync.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    var detailGrade by remember { mutableStateOf<Grade?>(null) }
    val subject = state.subjects.firstOrNull { it.subjectGuid == guid }
        ?: state.all.firstOrNull { it.subjectGuid == guid }?.let { grade ->
            // Страховка: предмет есть в оценках, но не попал в каталог
            // (например, справочник subjects пуст). Не показываем «не найден».
            Subject(
                subjectGuid = grade.subjectGuid,
                name = grade.subject.ifBlank { "Предмет" },
                journalGuid = grade.journalGuid,
                teacher = grade.teacher,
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
    var edit by remember { mutableStateOf(false) }
    val loading = subject == null && sync.syncing

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        subject?.name ?: "Предмет",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(onClick = navigateBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                actions = {
                    if (subject != null) {
                        IconButton(onClick = { edit = true }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Настроить предмет")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                loading -> SkeletonList(rows = 5)

                subject == null -> {
                    if (!online) {
                        ErrorState(
                            message = "Предмет не найден в кэше, а сеть недоступна.",
                            onRetry = navigateBack,
                            title = "Нет данных",
                        )
                    } else {
                        EmptyState(
                            title = "Предмет не найден",
                            message = "Данные ещё не загружены или предмет скрыт.",
                        )
                    }
                }

                else -> {
                    // Средний балл — ТОЛЬКО локально по оценкам, которые
                    // видны на экране. AVERAGE/COUNT из periodmarks не
                    // используются (они закэшированы сервером).
                    val average = weightedAverageOf(grades)
                    val averageHint = if (grades.isNotEmpty()) {
                        "${grades.size} " +
                            FormatTools.plural(grades.size, "оценка", "оценки", "оценок")
                    } else {
                        "Нет оценок"
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("subject_detail"),
                        contentPadding = PaddingValues(bottom = Spacing.xxl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        item(key = "header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Spacing.screen),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StickerBadge(
                                    size = 72.dp,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Icon(
                                        subjectIcon(subject.name),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                Spacer(Modifier.width(Spacing.m))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        subject.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.4).sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        subject.teacher.ifBlank { subject.tag },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (subject.roomHint.isNotBlank()) {
                                        Text(
                                            "Кабинет: ${subject.roomHint}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        if (from.isBlank() || to.isBlank()) {
                                            "Оценки за весь год"
                                        } else {
                                            "Период: $from — $to"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        item(key = "stats") {
                            // Крупная метрика-«панель» как на референсах:
                            // средний балл цифрами, прогноз — фигурный бейдж.
                            GlassPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Spacing.screen),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Средний балл",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            if (average > 0) FormatTools.number(average, 2) else "—",
                                            style = MaterialTheme.typography.displayMedium,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        Text(
                                            averageHint,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(86.dp)
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                averageToMark(average).takeIf { it > 0 }?.toString() ?: "—",
                                                style = MaterialTheme.typography.headlineLarge,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "прогноз",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                ActionPill(
                                    text = if (subject.goal > 0) {
                                        "Цель ${subject.goal} · ${goalHint(average, subject.goal)}"
                                    } else {
                                        "Задать цель по предмету"
                                    },
                                    icon = Icons.Rounded.Settings,
                                    onClick = { edit = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        item(key = "totals_header") { SectionHeader(title = "Итоговые за периоды") }
                        if (totals.isEmpty()) {
                            item(key = "totals_empty") {
                                Text(
                                    "Итоговые оценки ещё не опубликованы.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = Spacing.screen),
                                )
                            }
                        } else {
                            itemsIndexed(totals) { _, total ->
                                PeriodTotalRow(
                                    total,
                                    Modifier.padding(horizontal = Spacing.screen),
                                )
                            }
                        }

                        item(key = "goal_header") { SectionHeader(title = "Калькулятор цели") }
                        item(key = "goal") {
                            GoalCalculator(subject = subject, grades = grades)
                        }

                        item(key = "grades_header") {
                            SectionHeader(title = "Все оценки", action = "${grades.size}")
                        }
                        if (grades.isEmpty()) {
                            item(key = "grades_empty") {
                                EmptyState(
                                    title = "Оценок пока нет",
                                    message = "По этому предмету пока не выставлено ни одной оценки.",
                                )
                            }
                        } else {
                            // Ключ — индекс: одинаковые SYS_GUID/даты не
                            // должны схлопывать оценки в Compose.
                            itemsIndexed(grades) { _, grade ->
                                GradeDetailRow(
                                    grade = grade,
                                    modifier = Modifier.padding(horizontal = Spacing.screen),
                                    onClick = { detailGrade = grade },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detailGrade?.let { grade ->
        GradeDetailSheet(
            grade = grade,
            onDismiss = { detailGrade = null },
            loadTopic = { vm.lessonTopicFor(grade) },
        )
    }

    if (edit && subject != null) {
        SubjectEditDialog(
            subject = subject,
            onDismiss = { edit = false },
            onSave = { name, emoji, shortName, hidden, target, tag, roomHint ->
                vm.saveSubject(subject, name, emoji, shortName, hidden, target, tag, roomHint)
                edit = false
            },
        )
    }
}

@Composable
private fun GradeDetailRow(
    grade: Grade,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .bounceClick(onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeChangeBadge(grade = grade, compact = false)
        Spacer(Modifier.width(Spacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                grade.typeName.ifBlank { "Оценка" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    grade.date,
                    if (grade.weight != 1.0) "вес ${FormatTools.number(grade.weight, 1)}" else null,
                ).joinToString(" • "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (grade.isNew) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary),
            )
        }
    }
}

@Composable
private fun PeriodTotalRow(total: PeriodTotal, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(total.periodName, style = MaterialTheme.typography.titleSmall)
            Text(
                if (total.mark != null && total.mark!! > 0) {
                    "итоговая оценка"
                } else {
                    "итог ещё не выставлен"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (total.mark != null && total.mark!! > 0) {
            GradeBadge(total.mark!!)
        } else {
            // AVERAGE/COUNT из periodmarks не показываем: средний балл
            // считается локально по актуальным оценкам периода.
            Text(
                "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GoalCalculator(subject: Subject, grades: List<Grade>) {
    var target by remember(subject.subjectGuid) {
        mutableIntStateOf(subject.goal.takeIf { it in 3..5 } ?: 5)
    }
    val virtual = remember(subject.subjectGuid) { mutableStateListOf<Int>() }

    val baseWeight = grades.sumOf { it.safeWeight() }
    val baseSum = grades.sumOf { it.value * it.safeWeight() }
    val current = if (baseWeight > 0.0) baseSum / baseWeight else 0.0
    val virtualWeight = virtual.size.toDouble()
    val predicted = if (baseWeight + virtualWeight > 0.0) {
        (baseSum + virtual.sum()) / (baseWeight + virtualWeight)
    } else {
        0.0
    }
    val threshold = target - 0.5
    // Сколько ещё оценок «target» нужно, чтобы средний балл дотянул до цели.
    // Считаем в оценках, а не в десятых балла: «осталось две четвёрки».
    val neededMarks = neededMarksToGoal(
        sum = baseSum + virtual.sumOf { it.toDouble() },
        weight = baseWeight + virtualWeight,
        target = target,
    )
    val predictedProgress by animateFloatAsState(
        targetValue = ((predicted - 2.0) / 3.0).coerceIn(0.0, 1.0).toFloat(),
        label = "goalPredicted",
    )
    val currentProgress by animateFloatAsState(
        targetValue = ((current - 2.0) / 3.0).coerceIn(0.0, 1.0).toFloat(),
        label = "goalCurrent",
    )

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Что нужно для цели",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (virtual.isNotEmpty()) {
                IconButton(onClick = { virtual.clear() }) {
                    Icon(
                        Icons.Outlined.RestartAlt,
                        contentDescription = "Сбросить виртуальные оценки",
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            listOf(5, 4, 3).forEach { mark ->
                FilterChip(
                    selected = target == mark,
                    onClick = { target = mark },
                    shape = MaterialTheme.shapes.pill,
                    label = { Text("Цель $mark") },
                )
            }
        }

        GoalScale(
            current = current,
            predicted = predicted,
            target = threshold,
            currentProgress = currentProgress,
            predictedProgress = predictedProgress,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            GoalLegend(
                color = MaterialTheme.colorScheme.primary,
                title = "Сейчас",
                value = if (current > 0) FormatTools.number(current, 2) else "—",
            )
            GoalLegend(
                color = MaterialTheme.colorScheme.tertiary,
                title = "Прогноз",
                value = if (virtual.isEmpty()) "—" else FormatTools.number(predicted, 2),
            )
            GoalLegend(
                color = MaterialTheme.colorScheme.secondary,
                title = "Цель",
                value = target.toString(),
            )
        }

        Text(
            "Симуляция: добавьте оценки кнопками ниже",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            contentPadding = PaddingValues(horizontal = Spacing.xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(listOf(5, 4, 3, 2), key = { it }) { mark ->
                FilterChip(
                    selected = false,
                    onClick = { virtual.add(mark) },
                    shape = MaterialTheme.shapes.pill,
                    label = {
                        Text(
                            "+ $mark",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                )
            }
        }

        if (virtual.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                virtual.forEach { mark ->
                    GradePill(
                        value = mark,
                        compact = true,
                        modifier = Modifier.alpha(0.5f),
                    )
                }
            }
            // Прогноз по нажатию: показываем, как изменится средний балл.
            val delta = predicted - current
            Text(
                buildString {
                    append("Прогноз: ")
                    append(if (current > 0) FormatTools.number(current, 2) else "—")
                    append(" → ")
                    append(FormatTools.number(predicted, 2))
                    if (current > 0 && delta != 0.0) {
                        append("  (")
                        append(if (delta > 0) "+" else "")
                        append(FormatTools.number(delta, 2))
                        append(")")
                    }
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Text(
            goalMessage(target = target, neededMarks = neededMarks),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (subject.goal > 0) {
            Text(
                "Текущая цель предмета: ${subject.goal}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Шкала 2.0–5.0: текущий балл, прогноз и отметка цели. */
@Composable
private fun GoalScale(
    current: Double,
    predicted: Double,
    target: Double,
    currentProgress: Float,
    predictedProgress: Float,
) {
    val scheme = MaterialTheme.colorScheme
    val targetProgress = ((target - 2.0) / 3.0).coerceIn(0.0, 1.0).toFloat()
    Column(Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            val trackHeight = 10.dp.toPx()
            val y = size.height / 2f
            val inset = 8.dp.toPx()
            val usable = (size.width - inset * 2).coerceAtLeast(1f)
            fun x(progress: Float) = inset + usable * progress

            drawLine(
                color = scheme.surfaceVariant,
                start = Offset(inset, y),
                end = Offset(inset + usable, y),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
            )
            // Прогнозируемая часть — полупрозрачная заливка.
            drawLine(
                color = scheme.tertiary.copy(alpha = 0.45f),
                start = Offset(inset, y),
                end = Offset(x(predictedProgress), y),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = scheme.primary,
                start = Offset(inset, y),
                end = Offset(x(currentProgress), y),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
            )
            // Отметка цели.
            drawLine(
                color = scheme.secondary,
                start = Offset(x(targetProgress), y - 14.dp.toPx()),
                end = Offset(x(targetProgress), y + 14.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (predicted > 0) {
                drawCircle(
                    color = scheme.tertiary,
                    radius = 6.dp.toPx(),
                    center = Offset(x(predictedProgress), y),
                )
            }
            if (current > 0) {
                drawCircle(
                    color = scheme.primary,
                    radius = 7.dp.toPx(),
                    center = Offset(x(currentProgress), y),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("2", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Text("3", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Text("4", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Text("5", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GoalLegend(color: Color, title: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Минимальное число оценок [target], которое нужно добавить, чтобы средний
 * балл стал не ниже `target - 0.5`. `null` — оценок ещё нет, `0` — цель уже
 * достигнута. Считаем именно количество оценок, а не «не хватает 0.25 балла».
 */
private fun neededMarksToGoal(sum: Double, weight: Double, target: Int): Int? {
    if (weight <= 0.0) return null
    val threshold = target - 0.5
    if (sum / weight >= threshold) return 0
    val step = target - threshold
    if (step <= 0.0) return null
    return ceil((threshold * weight - sum) / step).toInt().coerceAtLeast(1)
}

private fun goalMessage(target: Int, neededMarks: Int?): String = when {
    neededMarks == null -> "Добавьте хотя бы одну оценку — и посчитаем, сколько нужно до цели."
    neededMarks <= 0 -> "Цель достигнута! Средний балл уже тянет на $target."
    else -> "До цели $target осталось получить " +
        "${countWord(neededMarks)} ${markWord(target, neededMarks)}."
}

private fun countWord(count: Int): String = when (count) {
    1 -> "одну"
    2 -> "две"
    3 -> "три"
    4 -> "четыре"
    5 -> "пять"
    6 -> "шесть"
    7 -> "семь"
    8 -> "восемь"
    9 -> "девять"
    10 -> "десять"
    else -> count.toString()
}

private fun markWord(target: Int, count: Int): String {
    val forms = when (target) {
        5 -> Triple("пятёрку", "пятёрки", "пятёрок")
        4 -> Triple("четвёрку", "четвёрки", "четвёрок")
        3 -> Triple("тройку", "тройки", "троек")
        2 -> Triple("двойку", "двойки", "двоек")
        else -> Triple("оценку", "оценки", "оценок")
    }
    return FormatTools.plural(count, forms.first, forms.second, forms.third)
}

private fun Grade.safeWeight(): Double = weight.takeIf { it > 0.0 } ?: 1.0

@Composable
private fun SubjectEditDialog(
    subject: Subject,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, Int, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(subject.name) }
    var shortName by remember { mutableStateOf(subject.shortName) }
    var goal by remember { mutableStateOf(subject.goal) }
    var hidden by remember { mutableStateOf(subject.hidden) }
    var tag by remember { mutableStateOf(subject.tag) }
    var room by remember { mutableStateOf(subject.roomHint) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройка предмета") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = shortName,
                    onValueChange = { shortName = it.take(8) },
                    label = { Text("Короткое имя для графика") },
                    singleLine = true,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = Spacing.m, vertical = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        subjectIcon(name),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        "Иконка подбирается по названию предмета",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Text("Цель по предмету", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 4, 3).forEach { value ->
                        FilterChip(
                            selected = goal == value,
                            onClick = { goal = value },
                            label = { Text(if (value == 0) "Нет" else value.toString()) },
                        )
                    }
                }
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Категория") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Кабинет") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Скрыть в статистике", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Предмет останется в расписании",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ru.csho.diary.ui.components.BouncySwitch(checked = hidden, onCheckedChange = { hidden = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(name, subject.emoji, shortName, hidden, goal, tag, room)
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun goalHint(average: Double, goal: Int): String = when {
    goal <= 0 -> "не задана"
    average <= 0 -> "нет оценок"
    average >= goal - 0.5 -> "рядом"
    average >= goal - 1.0 -> "реально"
    else -> "нужно постараться"
}

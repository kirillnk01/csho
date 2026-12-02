package ru.csho.diary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.csho.diary.core.FormatTools
import ru.csho.diary.data.remote.DebugLogManager
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.shortTitle
import ru.csho.diary.ui.GradesUiState
import ru.csho.diary.ui.GradesViewModel
import ru.csho.diary.ui.SubjectSummary
import ru.csho.diary.ui.theme.GradeShapeMorph
import ru.csho.diary.ui.theme.MorphPolygonShape
import ru.csho.diary.ui.weightedAverageOf
import ru.csho.diary.ui.components.BarChart
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.components.ErrorState
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.components.SkeletonList
import ru.csho.diary.ui.components.SubjectCard
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.pill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(
    vm: GradesViewModel,
    navigate: (String) -> Unit,
    decoy: Boolean,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val periodLoading by vm.periodLoading.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose { vm.markSeen() }
    }

    // Первичная загрузка: свежие allperiods → сохранённый период →
    // marksbyperiod строго за его from/to. Пока идёт запрос, clearing
    // скрывает старый неполный кэш, поэтому «половина оценок» не мигает.
    LaunchedEffect(Unit) {
        vm.ensureLoaded()
    }

    val filterOptions = if (decoy) listOf(0 to "Все", 3 to "Хорошие")
    else listOf(0 to "Все", 1 to "Новые", 2 to "Проблемные", 3 to "Хорошие")

    // В безопасном режиме показываем только хорошие оценки, поэтому из
    // дневника исчезают и предметы, где других отметок нет.
    val summaries: List<SubjectSummary> = if (!decoy) {
        state.summaries
    } else {
        state.summaries.mapNotNull { summary ->
            val good = summary.grades.filter { it.value >= 4 }
            val mark = summary.periodMark?.takeIf { it >= 4 }
            if (good.isEmpty() && mark == null) null
            else summary.copy(
                grades = good,
                periodMark = mark,
            )
        }
    }

    // Лог ровно перед отрисовкой карточек: что реально дошло до UI.
    LaunchedEffect(summaries) {
        DebugLogManager.log(
            "Оценки/UI",
            "Лог UI: Пришло оценок = ${summaries.sumOf { it.grades.size }}",
        )
        summaries.forEach { summary ->
            DebugLogManager.log(
                "Оценки/UI",
                "Лог UI: ${summary.subject.name} = ${summary.grades.map { it.value }} " +
                    "(${summary.grades.joinToString { it.date }})",
            )
        }
    }

    val hasData = state.all.isNotEmpty() ||
        state.subjects.isNotEmpty() ||
        state.periods.isNotEmpty()
    val loading = !hasData && (sync.syncing || periodLoading)
    val failed = !hasData && !online && sync.lastSyncAt == 0L
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            MediumTopAppBar(
                title = {
                    Text(
                        "Оценки",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                },
                actions = {
                    IconButton(onClick = { navigate("search") }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Поиск")
                    }
                    IconButton(onClick = { navigate("analytics") }) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = "Аналитика")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.mediumTopAppBarColors(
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
                loading -> SkeletonList(rows = 6)

                failed -> ErrorState(
                    message = "Оценки ещё не загружались, а сеть недоступна.",
                    onRetry = { navigate("diagnostics") },
                )

                else -> PullToRefreshBox(
                    isRefreshing = periodLoading,
                    onRefresh = vm::refreshCurrentPeriod,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("grades_list"),
                        contentPadding = PaddingValues(bottom = Spacing.xxl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.m),
                    ) {
                    item(key = "hero") { GradesHero(state) }

                    item(key = "periods") {
                        PeriodSwitcher(
                            state = state,
                            onKind = vm::selectKind,
                            onPeriod = vm::setPeriod,
                        )
                    }

                    item(key = "filters") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = Spacing.screen),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                        ) {
                            items(filterOptions, key = { it.first }) { option ->
                                FilterChip(
                                    selected = state.filter == option.first,
                                    onClick = { vm.setFilter(option.first) },
                                    shape = MaterialTheme.shapes.pill,
                                    colors = gradeChipColors(),
                                    label = { Text(option.second) },
                                )
                            }
                        }
                    }

                    item(key = "subjects_header") {
                        SectionHeader(title = "Предметы")
                    }

                    if (summaries.isEmpty()) {
                        item(key = "subjects_empty") {
                            EmptyState(
                                title = "Оценок пока нет",
                                message = "За ${state.periodLabel} оценок нет. " +
                                    "Выберите другой период или проверьте, что дневник обновился.",
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = summaries,
                            // ВРЕМЕННО индекс вместо GUID: проверяем, не
                            // прячет ли LazyColumn карточки из-за пустых или
                            // совпадающих ключей предметов.
                            key = { index, _ -> index.toString() },
                        ) { _, summary ->
                            // Средний считаем ЛОКАЛЬНО только по оценкам,
                            // которые сейчас отрисованы в карточке.
                            val localAverage = weightedAverageOf(summary.grades)
                            // На экран предмета передаём даты выбранного
                            // периода: иначе он показывал оценки за весь год.
                            val period = state.selectedPeriod
                            val dateQuery = if (period != null) {
                                "?from=${period.dateBegin}&to=${period.dateEnd}"
                            } else {
                                ""
                            }
                            SubjectCard(
                                subject = summary.subject,
                                grades = summary.grades,
                                average = localAverage,
                                periodMark = summary.periodMark,
                                periodLabel = "итог",
                                onClick = {
                                    navigate(
                                        "subject/${summary.subject.subjectGuid}$dateQuery",
                                    )
                                },
                                modifier = Modifier.padding(horizontal = Spacing.screen),
                            )
                        }
                    }

                    val chartValues = summaries
                        .map { it.subject.name to weightedAverageOf(it.grades) }
                        .filter { it.second > 0 }
                    if (!decoy && chartValues.isNotEmpty()) {
                        item(key = "chart_header") {
                            SectionHeader(
                                title = "Средние баллы за период",
                                action = "Аналитика",
                                onAction = { navigate("analytics") },
                            )
                        }
                        item(key = "chart") {
                            val scheme = MaterialTheme.colorScheme
                            AppCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Spacing.screen),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Средние баллы",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Surface(
                                        shape = MaterialTheme.shapes.pill,
                                        color = scheme.surfaceVariant,
                                    ) {
                                        Text(
                                            "из 5",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = scheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                BarChart(values = chartValues)
                            }
                        }
                    }
                }
            }
        }
    }
}
}

/**
 * Переключатель периодов как в бумажном дневнике: сначала тип
 * (четверти/триместры, полугодия, год), затем конкретный период.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSwitcher(
    state: GradesUiState,
    onKind: (Int) -> Unit,
    onPeriod: (Int) -> Unit,
) {
    val groups = state.groups
    val kinds = buildList {
        groups.map { it.kind }.filter { it != PeriodKind.YEAR }.distinct().forEach(::add)
        // «Год» доступен всегда: это сводка по всем оценкам учебного года.
        add(PeriodKind.YEAR)
    }
    val group = groups.firstOrNull { it.kind == state.activeKind }

    Column {
        if (kinds.size > 1) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen),
            ) {
                kinds.forEachIndexed { index, kind ->
                    SegmentedButton(
                        selected = state.activeKind == kind,
                        onClick = { onKind(kind) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = kinds.size),
                        label = {
                            Text(
                                if (kind == PeriodKind.YEAR) "Год"
                                else groups.firstOrNull { it.kind == kind }?.title ?: "Период",
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.s))
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (state.activeKind == PeriodKind.YEAR) {
                item(key = "all_year") {
                    FilterChip(
                        selected = state.periodIndex == -1,
                        onClick = { onPeriod(-1) },
                        shape = MaterialTheme.shapes.pill,
                        colors = gradeChipColors(),
                        label = { Text("Весь год") },
                    )
                }
            }
            itemsIndexed(group?.periods.orEmpty()) { _, period ->
                val index = state.periods.indexOf(period)
                FilterChip(
                    selected = state.periodIndex == index,
                    onClick = { onPeriod(index) },
                    shape = MaterialTheme.shapes.pill,
                    colors = gradeChipColors(),
                    label = { Text(period.shortTitle()) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradesHero(state: GradesUiState) {
    val scheme = MaterialTheme.colorScheme
    val content = scheme.onPrimaryContainer
    val count = state.periodGrades.size
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(scheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(Spacing.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Средний балл",
                        style = MaterialTheme.typography.labelLarge,
                        color = content.copy(alpha = 0.78f),
                    )
                    Text(
                        if (state.average > 0) FormatTools.number(state.average, 2) else "—",
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = content,
                        maxLines = 1,
                    )
                    Text(
                        buildString {
                            append("за ${state.periodLabel}")
                            if (count > 0) {
                                append(" • ")
                                append(count)
                                append(" ")
                                append(FormatTools.plural(count, "оценка", "оценки", "оценок"))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = content.copy(alpha = 0.78f),
                        maxLines = 2,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Прогноз — та же выразительная фигура, что и плашки
                    // оценок: «печенька», чуть раскрытая в «цветочек».
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(MorphPolygonShape(GradeShapeMorph.morph, 0.65f))
                            .background(scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (state.predicted > 0) state.predicted.toString() else "—",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimary,
                        )
                    }
                    Spacer(Modifier.height(Spacing.s))
                    Text(
                        "прогноз",
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = 0.78f),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xl))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                CountChip("5", state.fives, content)
                CountChip("4", state.fours, content)
                CountChip("3", state.threes, content)
                CountChip("2", state.twos, content)
            }
        }
    }
}

@Composable
private fun CountChip(label: String, count: Int, contentColor: Color) {
    Surface(
        shape = MaterialTheme.shapes.pill,
        color = contentColor.copy(alpha = 0.13f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
            Spacer(Modifier.width(Spacing.xs))
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor.copy(alpha = 0.82f),
            )
        }
    }
}

fun averageToMark(average: Double): Int = when {
    average >= 4.5 -> 5
    average >= 3.5 -> 4
    average >= 2.5 -> 3
    average > 0 -> 2
    else -> 0
}

@Composable
fun averageColor(average: Double) = when {
    average >= 4.5 -> MaterialTheme.colorScheme.primary
    average >= 3.5 -> MaterialTheme.colorScheme.secondary
    average >= 2.5 -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun gradeChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
)

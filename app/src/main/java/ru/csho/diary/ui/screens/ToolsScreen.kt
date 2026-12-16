package ru.csho.diary.ui.screens

import ru.csho.diary.ui.components.PillButton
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.csho.diary.core.FormatTools
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.theme.pill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(navigate: (String) -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        "Инструменты",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                scrollBehavior = scrollBehavior,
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
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader(title = "Учёба")
        ToolRow(
            left = ToolSpec(Icons.Rounded.Calculate, "Калькулятор", "Что нужно до цели", "calculator"),
            right = ToolSpec(Icons.Rounded.Insights, "Итоги и табель", "Четверть, триместр и год", "tabel"),
            navigate = navigate,
        )
        ToolRow(
            left = ToolSpec(Icons.Rounded.Search, "Поиск", "Темы и домашка", "search"),
            right = ToolSpec(Icons.Rounded.EditNote, "Заметки", "Мысли и дела", "notes"),
            navigate = navigate,
        )
        ToolRow(
            left = ToolSpec(Icons.Rounded.Groups, "Учителя", "Заметки об учителях", "teachers"),
            right = ToolSpec(Icons.Rounded.Inventory2, "Архив", "Сохранённые срезы", "archive"),
            navigate = navigate,
        )

        SectionHeader(title = "Данные и настройки")
        ToolRow(
            left = ToolSpec(Icons.Rounded.Backup, "Резервная копия", "Экспорт и импорт", "backup"),
            right = ToolSpec(Icons.Rounded.Build, "Диагностика", "Сеть и логи", "diagnostics"),
            navigate = navigate,
        )
        ToolRow(
            left = ToolSpec(Icons.Rounded.Widgets, "Виджеты", "Расписание и оценки", "widgets"),
            right = ToolSpec(Icons.Rounded.CalendarMonth, "Каникулы", "Даты и обратный отсчёт", "holiday"),
            navigate = navigate,
        )

        Spacer(Modifier.height(12.dp))
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ) {
            Text(
                "Совет",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Долгое нажатие на аватар на главном экране открывает быстрые настройки приватности. " +
                    "Встряхните телефон, чтобы включить безопасный режим (если включено в настройках).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
        }
        Spacer(Modifier.height(28.dp))
        }
    }
}

private data class ToolSpec(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val route: String,
)

@Composable
private fun ToolRow(left: ToolSpec, right: ToolSpec? = null, navigate: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ToolCard(left, Modifier.weight(1f), wide = right == null) { navigate(left.route) }
        if (right != null) {
            ToolCard(right, Modifier.weight(1f)) { navigate(right.route) }
        }
    }
}

@Composable
private fun ToolCard(
    spec: ToolSpec,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    onClick: () -> Unit,
) {
    AppCard(modifier = modifier, onClick = onClick) {
        if (wide) {
            // Одиночная карточка — горизонтальная, как таблетки на референсе.
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                ru.csho.diary.ui.components.StickerBadge(
                    size = 46.dp,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        spec.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                androidx.compose.foundation.layout.Column {
                    Text(
                        spec.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        spec.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            return@AppCard
        }
        ru.csho.diary.ui.components.StickerBadge(
            size = 46.dp,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(
                spec.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            spec.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Text(
            spec.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

@Composable
fun CalculatorScreen(navigateBack: () -> Unit) {
    var marks by remember { mutableStateOf(listOf<Pair<Int, Double>>()) }
    var target by remember { mutableStateOf(4) }
    var weight by remember { mutableStateOf(1.0) }

    val sum = marks.sumOf { it.first * it.second }
    val weightSum = marks.sumOf { it.second }
    val average = if (weightSum > 0) sum / weightSum else 0.0
    val threshold = when (target) {
        5 -> 4.5
        4 -> 3.5
        3 -> 2.5
        else -> 1.0
    }
    val required = when {
        marks.isEmpty() -> 0.0
        else -> threshold * (weightSum + 1) - sum
    }
    val predicted = when {
        average >= 4.5 -> 5
        average >= 3.5 -> 4
        average >= 2.5 -> 3
        average > 0 -> 2
        else -> 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding(),
    ) {
        ScreenTopBar("Калькулятор оценок", navigateBack)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Средний балл", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (average > 0) FormatTools.number(average, 2) else "—",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (predicted > 0) predicted.toString() else "—",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        marks.isEmpty() -> "Добавьте оценки, чтобы посчитать средний балл."
                        required <= 1.0 -> "Для цели «$target» уже достаточно текущих оценок."
                        required > 5.0 -> "Одной оценки мало для цели «$target»: нужно ещё несколько пятёрок."
                        else -> "Для цели «$target» следующая оценка должна быть не ниже ${FormatTools.number(required, 2)}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 4, 3).forEach { value ->
                        FilterChip(
                            selected = target == value,
                            onClick = { target = value },
                            label = { Text("Цель $value") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Вес оценки", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1.0, 1.5, 2.0, 3.0).forEach { value ->
                    FilterChip(
                        selected = weight == value,
                        onClick = { weight = value },
                        label = { Text("×${FormatTools.number(value, 1)}") },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Добавить оценку", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (2..5).forEach { value ->
                    FilledTonalButton(
                        onClick = { marks = marks + (value to weight) },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(value.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (marks.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Текущие оценки", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    marks.forEachIndexed { index, (value, markWeight) ->
                        Row(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.pill)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "$value" + if (markWeight != 1.0) "×${FormatTools.number(markWeight, 1)}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Удалить",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { marks = marks.filterIndexed { i, _ -> i != index } },
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PillButton(
                    onClick = { marks = emptyList() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Очистить") }
            }

            Spacer(Modifier.height(16.dp))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
            ) {
                Text(
                    "Как считается",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Средний балл = сумма (оценка × вес) / сумма весов. " +
                        "Вес можно узнать у учителя: контрольные обычно весят больше.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTopBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    TopAppBar(
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            // Круглая тональная кнопка «назад» как на референсах.
            Box(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", modifier = Modifier.size(20.dp))
            }
        },
        actions = { action?.invoke() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            actionIconContentColor = MaterialTheme.colorScheme.onBackground,
        ),
        windowInsets = WindowInsets(0, 0, 0, 0),
    )
}

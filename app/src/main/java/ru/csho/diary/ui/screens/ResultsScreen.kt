package ru.csho.diary.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.csho.diary.R
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.domain.GradeCalculator
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.shortTitle
import ru.csho.diary.ui.GradesViewModel
import ru.csho.diary.ui.components.AnimatedNumber
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.BouncyFilterChip
import ru.csho.diary.ui.components.PillButton
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.pill
import java.io.File

private const val RESULT_PAGES = 5

private data class AttendanceStats(
    val total: Int = 0,
    val sick: Int = 0,
    val excused: Int = 0,
    val unexcused: Int = 0,
)

private fun attendanceOf(lessons: List<Lesson>): AttendanceStats {
    val codes = lessons
        .flatMap { it.absences }
        .map { it.trim().uppercase() }
        .filter { it.isNotBlank() }
    return AttendanceStats(
        total = codes.size,
        sick = codes.count { it.startsWith("Б") },
        excused = codes.count { it.startsWith("У") },
        unexcused = codes.count { it.startsWith("Н") || it.startsWith("П") && !it.startsWith("ПР") },
    )
}

/**
 * Экран «Итоги периода / Табель» в виде истории из экранов:
 * приветствие → сводка → посещаемость → предметы → табель.
 * Открывается из меню «Сервис», настроек и по диплинку chso://tabel.
 */
@Composable
fun ResultsScreen(
    vm: GradesViewModel,
    studentName: String,
    navigateBack: () -> Unit,
    studentClass: String = "",
    school: String = "",
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var message by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        vm.ensureLoaded()
        vm.ensureYearLoaded()
    }

    val quarterGroup = state.groups.firstOrNull { it.kind == PeriodKind.QUARTER }
    val semesterGroup = state.groups.firstOrNull { it.kind == PeriodKind.SEMESTER }
    val kindLabel = quarterGroup?.title ?: semesterGroup?.title ?: "Четверти"
    val sourcePeriods = quarterGroup?.periods?.ifEmpty { semesterGroup?.periods.orEmpty() }
        ?: semesterGroup?.periods.orEmpty()
    val periodsWithGrades = remember(state.periods, state.all, sourcePeriods) {
        sourcePeriods
            .filter { GradeCalculator.inPeriod(state.all, it).isNotEmpty() }
            .sortedBy { DateTools.parseDate(it.dateBegin)?.toEpochDay() ?: Long.MAX_VALUE }
    }

    val defaultKey = remember(periodsWithGrades) {
        val today = DateTools.today()
        periodsWithGrades.firstOrNull {
            (DateTools.parseDate(it.dateBegin)?.let { b -> !today.isBefore(b) } == true) &&
                (DateTools.parseDate(it.dateEnd)?.let { e -> !today.isAfter(e) } == true)
        }?.sysGuid
            ?: periodsWithGrades.lastOrNull()?.sysGuid
            ?: "YEAR"
    }
    var selectedKey by remember(periodsWithGrades) { mutableStateOf("AUTO") }
    val effectiveKey = if (selectedKey == "AUTO") defaultKey else selectedKey
    val selectedPeriod: Period? = periodsWithGrades.firstOrNull { it.sysGuid == effectiveKey }
    val scopeIsYear = selectedPeriod == null
    val periodName = selectedPeriod?.name ?: "Учебный год"

    val stats = remember(state.subjects, state.all, selectedPeriod) {
        GradeCalculator.statsFor(state.subjects, state.all, selectedPeriod)
    }

    val selectedIndex = periodsWithGrades.indexOfFirst { it.sysGuid == effectiveKey }
    val previousPeriod = if (selectedIndex > 0) periodsWithGrades[selectedIndex - 1] else null
    val previousAverage = remember(state.all, previousPeriod) {
        if (previousPeriod == null) 0.0
        else GradeCalculator.average(GradeCalculator.inPeriod(state.all, previousPeriod))
    }
    val delta = if (previousAverage > 0 && stats.average > 0) stats.average - previousAverage else null

    val from = selectedPeriod?.dateBegin ?: DateTools.format(DateTools.academicYearStart())
    val to = selectedPeriod?.dateEnd ?: DateTools.format(DateTools.academicYearEnd())
    val lessons by remember(vm, from, to) { vm.lessonsRange(from, to) }
        .collectAsStateWithLifecycle(emptyList())
    val attendance = remember(lessons) { attendanceOf(lessons) }

    val best = stats.subjects.filter { it.average > 0 }.sortedByDescending { it.average }.take(3)
    val attention = stats.subjects
        .filter { it.average > 0 }
        .sortedBy { it.average }
        .take(3)

    val pagerState = rememberPagerState(pageCount = { RESULT_PAGES })

    LaunchedEffect(effectiveKey) {
        if (pagerState.currentPage != 0) pagerState.scrollToPage(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Итоги и табель", navigateBack)

        LazyRow(
            modifier = Modifier.padding(top = Spacing.xs),
            contentPadding = PaddingValues(horizontal = Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            item(key = "year") {
                BouncyFilterChip(
                    selected = scopeIsYear,
                    onClick = { selectedKey = "YEAR" },
                    shape = MaterialTheme.shapes.pill,
                    label = { Text("Год") },
                )
            }
            items(periodsWithGrades, key = { it.sysGuid }) { period ->
                BouncyFilterChip(
                    selected = selectedPeriod?.sysGuid == period.sysGuid,
                    onClick = { selectedKey = period.sysGuid },
                    shape = MaterialTheme.shapes.pill,
                    label = { Text(period.shortTitle()) },
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen, vertical = 0.dp)
                    .padding(top = Spacing.m, bottom = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                when (page) {
                    0 -> ResultsIntroPage(
                        studentName = studentName,
                        periodName = periodName,
                        stats = stats,
                    )
                    1 -> ResultsSummaryPage(
                        periodName = periodName,
                        stats = stats,
                        delta = delta,
                        previousPeriodName = previousPeriod?.name,
                    )
                    2 -> ResultsAttendancePage(attendance = attendance)
                    3 -> ResultsSubjectsPage(best = best, attention = attention)
                    else -> ResultsTabelPage(
                        studentName = studentName,
                        studentClass = studentClass,
                        school = school,
                        periodName = periodName,
                        stats = stats,
                        kindLabel = kindLabel,
                        graphicsLayer = graphicsLayer,
                        message = message,
                        onDownload = {
                            scope.launch {
                                runCatching {
                                    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                                    val uri = saveResultImage(context, bitmap)
                                    shareResultImage(context, uri)
                                    message = "Табель готов — откройте меню «Поделиться / Сохранить»"
                                }.onFailure {
                                    message = "Не удалось сохранить табель: ${it.message ?: "ошибка"}"
                                }
                            }
                        },
                    )
                }
            }
        }

        // Нижняя навигация по экранам истории.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                },
                enabled = pagerState.currentPage > 0,
            ) { Text("Назад") }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(RESULT_PAGES) { index ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(8.dp)
                            .width(if (active) 26.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )
                }
            }

            if (pagerState.currentPage < RESULT_PAGES - 1) {
                PillButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    },
                ) { Text("Далее") }
            } else {
                PillButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                ) { Text("К началу") }
            }
        }
    }
}

@Composable
private fun ResultsIntroPage(
    studentName: String,
    periodName: String,
    stats: GradeCalculator.PeriodStats,
) {
    Spacer(Modifier.height(Spacing.l))
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_app_logo),
            contentDescription = "Иконка приложения Орбита",
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(26.dp)),
        )
        Spacer(Modifier.height(Spacing.m))
        Text(
            "Привет, это твои итоги",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            listOf(studentName.ifBlank { "Ученик" }, periodName)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.l))
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        container = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            "Средний балл · $periodName",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(Spacing.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            AnimatedNumber(
                value = GradeCalculator.format(stats.average),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(Spacing.s))
            if (stats.predicted > 0) {
                Text(
                    "прогноз ${stats.predicted}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }
        Text(
            "Оценок: ${stats.total} · 5: ${stats.fives} · 4: ${stats.fours} · 3: ${stats.threes} · 2: ${stats.twos}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
        )
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Что дальше",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            "Листай влево или нажимай «Далее»: покажем, как прошёл период, посещаемость, любимые и сложные предметы, а в конце — готовый табель.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultsSummaryPage(
    periodName: String,
    stats: GradeCalculator.PeriodStats,
    delta: Double?,
    previousPeriodName: String?,
) {
    Text(
        "Вот так прошёл период",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
    )
    Text(
        periodName,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedNumber(
                value = GradeCalculator.format(stats.average),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(Spacing.m))
            Column(modifier = Modifier.padding(bottom = Spacing.s)) {
                Text(
                    "средний балл",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (delta != null && previousPeriodName != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (delta >= 0) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = if (delta >= 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${if (delta >= 0) "+" else ""}${FormatTools.number(delta, 2)} к прошлому периоду",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (delta >= 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Text(
                        "прогноз ${stats.predicted}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ResultCounter("5", stats.fives)
            ResultCounter("4", stats.fours)
            ResultCounter("3", stats.threes)
            ResultCounter("2", stats.twos)
            ResultCounter("Прогноз", stats.predicted)
        }
        Text(
            "Всего оценок: ${stats.total}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        StatTile(
            label = "Пятёрок",
            value = stats.fives,
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = "Двоек",
            value = stats.twos,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier, container = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun ResultsAttendancePage(attendance: AttendanceStats) {
    Text(
        "Посещаемость",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
    )
    Text(
        "Все пропуски за период в одном месте",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        container = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.EventBusy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(Spacing.m))
            Column {
                AnimatedNumber(
                    value = attendance.total.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    "пропусков уроков",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        AttendanceRow(
            label = "Б — по болезни",
            value = attendance.sick,
            total = attendance.total,
            color = MaterialTheme.colorScheme.primary,
        )
        AttendanceRow(
            label = "УП — по уважительной причине",
            value = attendance.excused,
            total = attendance.total,
            color = MaterialTheme.colorScheme.secondary,
        )
        AttendanceRow(
            label = "Н — неуважительная",
            value = attendance.unexcused,
            total = attendance.total,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Text(
        "Данные берутся из отметок посещаемости в дневнике.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AttendanceRow(label: String, value: Int, total: Int, color: Color) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(Spacing.s))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (total > 0) value.toFloat() / total else 0f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Spacer(Modifier.height(Spacing.s))
    }
}

@Composable
private fun ResultsSubjectsPage(
    best: List<GradeCalculator.SubjectStat>,
    attention: List<GradeCalculator.SubjectStat>,
) {
    Text(
        "Предметы периода",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
    )
    Text(
        "Где всё отлично и где стоит поднажать",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (best.isEmpty()) {
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "Оценок за этот период пока нет.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (best.isNotEmpty()) {
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "Лучшие предметы",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            best.forEachIndexed { index, item ->
                ResultSubjectRow(index + 1, item.subject.name, item.average, highlight = true)
            }
        }
    }
    if (attention.isNotEmpty()) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                "Стоит обратить внимание",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            attention.forEachIndexed { index, item ->
                ResultSubjectRow(index + 1, item.subject.name, item.average, highlight = false)
            }
        }
    }
}

@Composable
private fun ResultsTabelPage(
    studentName: String,
    studentClass: String,
    school: String,
    periodName: String,
    stats: GradeCalculator.PeriodStats,
    kindLabel: String,
    graphicsLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    message: String,
    onDownload: () -> Unit,
) {
    Text(
        "Табель успеваемости",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
    )
    Text(
        "Готовый табель можно сохранить картинкой и поделиться им",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {
                graphicsLayer.record { this@drawWithContent.drawContent() }
                drawLayer(graphicsLayer)
            },
    ) {
        ReportTable(
            studentName = studentName,
            studentClass = studentClass,
            school = school,
            periodName = periodName,
            stats = stats,
        )
    }

    PillButton(
        onClick = onDownload,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.s))
        Text("Скачать табель")
    }
    if (message.isNotBlank()) {
        Text(
            message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Text(
        "Тип периодов: $kindLabel. В годовой табель попадают только периоды с оценками.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ResultCounter(
    label: String,
    value: Int,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedNumber(
            value = if (label == "Прогноз" && value <= 0) "—" else value.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultSubjectRow(index: Int, name: String, average: Double, highlight: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$index",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(22.dp),
        )
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            GradeCalculator.format(average),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ReportTable(
    studentName: String,
    studentClass: String,
    school: String,
    periodName: String,
    stats: GradeCalculator.PeriodStats,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(scheme.surfaceContainerLow)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(
            "Табель успеваемости",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            listOf(studentName.ifBlank { "Ученик" }, studentClass, school)
                .filter { it.isNotBlank() }
                .joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Text(
            periodName,
            style = MaterialTheme.typography.labelLarge,
            color = scheme.primary,
        )
        Spacer(Modifier.height(Spacing.xs))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(scheme.surfaceVariant)
                .padding(horizontal = Spacing.s, vertical = 6.dp),
        ) {
            Text(
                "Предмет",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Ср.",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(48.dp),
            )
            Text(
                "Итог",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(48.dp),
            )
        }
        val rows = stats.subjects.filter { it.grades.isNotEmpty() || it.average > 0 }
        if (rows.isEmpty()) {
            Text(
                "Оценок за этот период пока нет.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        rows.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    item.subject.name,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (item.average > 0) GradeCalculator.format(item.average) else "—",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(48.dp),
                )
                Text(
                    GradeCalculator.predicted(item.average).takeIf { it > 0 }?.toString() ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(48.dp),
                )
            }
            if (index < rows.lastIndex) {
                HorizontalDivider(
                    color = scheme.outlineVariant.copy(alpha = 0.4f),
                    thickness = 0.5.dp,
                )
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Средний балл",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                GradeCalculator.format(stats.average),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            "Всего оценок: ${stats.total}",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

private suspend fun saveResultImage(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "reports").apply { mkdirs() }
    val file = File(dir, "tabel-${System.currentTimeMillis()}.png")
    file.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
    FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

private fun shareResultImage(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Поделиться табелем"))
    }
}

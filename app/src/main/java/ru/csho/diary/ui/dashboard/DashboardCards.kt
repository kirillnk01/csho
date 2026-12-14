package ru.csho.diary.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.domain.model.BellTime
import ru.csho.diary.domain.model.DashboardData
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.components.GradeBadge
import ru.csho.diary.ui.components.SmallPill
import ru.csho.diary.ui.components.subjectIcon
import ru.csho.diary.ui.theme.Sizes
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.pill
import java.time.LocalTime

/** Маленькое действие виджета — тональная таблетка, как на референсах. */
@Composable
private fun WidgetAction(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** Общая рамка виджета: иконка, заголовок и произвольное содержимое. */
@Composable
fun DashboardWidget(
    type: DashboardCardType,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colored = container != scheme.surfaceContainerLow &&
        container != scheme.surfaceContainer &&
        container != scheme.surfaceVariant
    val headerColor = when (container) {
        scheme.primaryContainer -> scheme.onPrimaryContainer
        scheme.tertiaryContainer -> scheme.onTertiaryContainer
        scheme.secondaryContainer -> scheme.onSecondaryContainer
        scheme.errorContainer -> scheme.onErrorContainer
        else -> scheme.onSurface
    }
    val iconColor = if (colored) headerColor else accent
    AppCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        container = container,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Sizes.iconTile)
                    .clip(MaterialTheme.shapes.small)
                    .background(iconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    type.icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(Sizes.iconMd),
                )
            }
            Spacer(Modifier.width(Spacing.m))
            Text(
                type.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = headerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            action?.invoke()
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            content = content,
        )
    }
}

@Composable
fun NextLessonWidget(
    lesson: Lesson?,
    hasLessons: Boolean,
    onOpen: (Lesson) -> Unit,
    onSchedule: () -> Unit,
) {
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    val muted = content.copy(alpha = 0.76f)
    DashboardWidget(
        type = DashboardCardType.NEXT_LESSON,
        container = MaterialTheme.colorScheme.primaryContainer,
        accent = MaterialTheme.colorScheme.primary,
        onClick = if (lesson != null) ({ onOpen(lesson) }) else onSchedule,
    ) {
        if (lesson == null) {
            Text(
                if (hasLessons) "Уроки на этот день закончились" else "На этот день уроков нет",
                style = MaterialTheme.typography.titleMedium,
                color = content,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                if (hasLessons) "Можно проверить домашку и оценки." else "Загляните в расписание на другой день.",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
            return@DashboardWidget
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.pill,
            ) {
                Text(
                    lesson.timeRange.ifBlank { "Урок ${lesson.number}" },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Кабинет ${lesson.cabinet.ifBlank { "—" }}",
                style = MaterialTheme.typography.labelMedium,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(Spacing.s))
        Text(
            lesson.subject,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (lesson.teacher.isNotBlank() || lesson.topic.isNotBlank()) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                listOf(lesson.teacher, lesson.topic).filter { it.isNotBlank() }.joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (lesson.homework.isNotBlank()) {
            Spacer(Modifier.height(Spacing.s))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(Sizes.iconSm),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    lesson.homework,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(Spacing.s))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Открыть урок",
                style = MaterialTheme.typography.labelLarge,
                color = content,
            )
            Spacer(Modifier.width(Spacing.xs))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(Sizes.iconMd),
            )
        }
    }
}

@Composable
fun StatsWidget(
    average: Double,
    newGrades: Int,
    homeworkLeft: Int,
    onGrades: () -> Unit,
    onSchedule: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val onCard = scheme.onSecondaryContainer
    // Карточка-счётчик как «Available cash» на референсе: одна крупная
    // цифра сверху и маленькие таблетки-действия под ней.
    DashboardWidget(
        type = DashboardCardType.STATS,
        container = scheme.secondaryContainer,
        accent = onCard,
    ) {
        Text(
            "Средний балл",
            style = MaterialTheme.typography.labelLarge,
            color = onCard.copy(alpha = 0.78f),
        )
        Text(
            if (average > 0) FormatTools.number(average, 2) else "—",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Black,
            color = onCard,
            maxLines = 1,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            MiniPill(
                text = "$newGrades новых",
                container = onCard.copy(alpha = 0.16f),
                content = onCard,
                onClick = onGrades,
            )
            MiniPill(
                text = "$homeworkLeft домашки",
                container = onCard.copy(alpha = 0.16f),
                content = onCard,
                onClick = onSchedule,
            )
        }
    }
}

/** Маленькая таблетка внутри цветной карточки. */
@Composable
private fun MiniPill(
    text: String,
    container: Color,
    content: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        contentColor = content,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun Metric(
    label: String,
    value: String,
    hint: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    muted: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column(
        modifier = modifier.padding(horizontal = Spacing.m),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
        )
        Text(
            hint,
            style = MaterialTheme.typography.labelSmall,
            color = muted,
            maxLines = 1,
        )
    }
}

@Composable
fun TomorrowHomeworkWidget(
    today: List<Lesson>,
    tomorrow: List<Lesson>,
    onOpen: (Lesson) -> Unit,
    onSchedule: () -> Unit,
) {
    // Сначала домашка на сегодня, потом на завтра: так видно, что делать сейчас.
    val entries = buildList {
        today.filter { it.homework.isNotBlank() }.forEach { add(it to "сегодня") }
        tomorrow.filter { it.homework.isNotBlank() }.forEach { add(it to "завтра") }
    }
    DashboardWidget(
        type = DashboardCardType.TOMORROW_HOMEWORK,
        action = {
            WidgetAction("Дневник", onSchedule)
        },
    ) {
        if (entries.isEmpty()) {
            Text(
                "Домашки нет ни на сегодня, ни на завтра",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@DashboardWidget
        }
        entries.take(6).forEachIndexed { index, (lesson, dayLabel) ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = Spacing.s),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            }
            HomeworkRow(
                lesson = lesson,
                dayLabel = dayLabel,
                onOpen = { onOpen(lesson) },
            )
        }
    }
}

@Composable
private fun HomeworkRow(lesson: Lesson, dayLabel: String, onOpen: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onOpen)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.Rounded.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(Spacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    lesson.subject,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(Spacing.xs))
                SmallPill(dayLabel)
            }
            Spacer(Modifier.height(2.dp))
            // Домашка крупнее и целиком: её читают чаще всего.
            Text(
                lesson.homework,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = {
                clipboard.setText(AnnotatedString(lesson.homework))
            },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "Скопировать домашнее задание",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun RecentGradesWidget(
    grades: List<Grade>,
    onOpen: () -> Unit,
) {
    DashboardWidget(
        type = DashboardCardType.RECENT_GRADES,
        action = {
            WidgetAction("Все", onOpen)
        },
    ) {
        if (grades.isEmpty()) {
            Text(
                "Новых оценок нет",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@DashboardWidget
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            contentPadding = PaddingValues(end = Spacing.xs),
        ) {
            items(grades.take(10), key = { it.id }) { grade ->
                Surface(
                    onClick = onOpen,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GradeBadge(grade.value, isNew = grade.isNew, compact = false)
                        Spacer(Modifier.width(Spacing.s))
                        Column(modifier = Modifier.width(128.dp)) {
                            Text(
                                grade.subject,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                grade.date,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodayScheduleWidget(
    lessons: List<Lesson>,
    onOpen: (Lesson) -> Unit,
    onSchedule: () -> Unit,
) {
    DashboardWidget(
        type = DashboardCardType.TODAY_SCHEDULE,
        action = {
            WidgetAction("Неделя", onSchedule)
        },
    ) {
        if (lessons.isEmpty()) {
            EmptyState(
                title = "Уроков нет",
                message = "На выбранный день расписание не опубликовано.",
            )
            return@DashboardWidget
        }
        lessons.forEachIndexed { index, lesson ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = Spacing.xs),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            }
            CompactLessonRow(lesson = lesson, onClick = { onOpen(lesson) })
        }
    }
}

/**
 * Виджет «Мои предметы»: пользователь выбирает предметы, а виджет
 * показывает только их средний балл. Выбор хранится в DataStore.
 */
@Composable
fun TrackedSubjectsWidget(
    tracked: String,
    subjects: List<Subject>,
    onPick: () -> Unit,
    onOpenGrades: () -> Unit,
) {
    val keys = tracked.split(",").map { it.trim() }.filter { it.isNotBlank() }
    val chosen = keys.mapNotNull { key -> subjects.firstOrNull { it.subjectGuid == key } }
    val scheme = MaterialTheme.colorScheme
    DashboardWidget(
        type = DashboardCardType.TRACKED,
        onClick = onOpenGrades,
        action = {
            WidgetAction(if (chosen.isEmpty()) "Выбрать" else "Изменить", onPick)
        },
    ) {
        if (chosen.isEmpty()) {
            Text(
                "Выберите предметы — виджет будет следить только за их средним баллом.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            return@DashboardWidget
        }
        chosen.take(6).forEach { subject ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(Sizes.iconTile)
                        .clip(MaterialTheme.shapes.small)
                        .background(scheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        subjectIcon(subject.name),
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(Sizes.iconMd),
                    )
                }
                Spacer(Modifier.width(Spacing.m))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        subject.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subject.teacher.ifBlank { "Средний балл" },
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(Spacing.s))
                Text(
                    if (subject.average > 0) FormatTools.number(subject.average, 2) else "—",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
            }
        }
    }
}

/**
 * Виджет закреплённых предметов: те же ключи, что в дневнике (DataStore),
 * поэтому закрепление в дневнике сразу видно на главной.
 */
@Composable
fun PinnedLessonsWidget(
    pinned: String,
    lessons: List<Lesson>,
    onOpen: (Lesson) -> Unit,
    onSchedule: () -> Unit,
) {
    val keys = ru.csho.diary.domain.PinnedLessons.parse(pinned)
    val scheme = MaterialTheme.colorScheme
    DashboardWidget(
        type = DashboardCardType.PINNED,
        container = scheme.secondaryContainer,
        action = {
            WidgetAction("Дневник", onSchedule)
        },
    ) {
        if (keys.isEmpty()) {
            Text(
                "Удерживайте урок в дневнике, чтобы закрепить предмет. Он появится здесь.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
            return@DashboardWidget
        }
        keys.take(6).forEach { key ->
            val lesson = lessons.firstOrNull { ru.csho.diary.domain.PinnedLessons.keyOf(it) == key }
            val name = lesson?.subject
                ?: key.removePrefix("g:").removePrefix("s:").substringBefore("|")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(enabled = lesson != null) { lesson?.let(onOpen) }
                    .padding(vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(Sizes.iconTile)
                        .clip(MaterialTheme.shapes.small)
                        .background(scheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(Sizes.iconSm + 2.dp),
                    )
                }
                Spacer(Modifier.width(Spacing.m))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (lesson != null) {
                            buildString {
                                append("${lesson.number} урок")
                                if (lesson.timeBegin.isNotBlank()) append(" • ${lesson.timeBegin}")
                                if (lesson.cabinet.isNotBlank()) append(" • каб. ${lesson.cabinet}")
                            }
                        } else {
                            "Нет урока в расписании"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSecondaryContainer.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactLessonRow(lesson: Lesson, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                lesson.number.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (lesson.timeRange.isNotBlank()) {
                Text(
                    lesson.timeRange,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(Spacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                lesson.subject,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.School,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    listOf(lesson.cabinet, lesson.teacher).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (lesson.homework.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        lesson.homework,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val mark = lesson.markNumber
        if (mark != null) {
            Spacer(Modifier.width(Spacing.s))
            GradeBadge(mark)
        }
    }
}

@Composable
fun BellsWidget(bells: List<BellTime>) {
    DashboardWidget(type = DashboardCardType.BELLS) {
        if (bells.isEmpty()) {
            Text(
                "Расписание звонков ещё не загружено",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@DashboardWidget
        }
        val now = LocalTime.now()
        val nextIndex = bells.indexOfFirst { bell ->
            DateTools.parseTime(bell.start)?.let { now.isBefore(it) } == true
        }
        bells.forEachIndexed { index, bell ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                )
            }
            val start = DateTools.parseTime(bell.start)
            val end = DateTools.parseTime(bell.end)
            val current = start != null && end != null && !now.isBefore(start) && now.isBefore(end)
            val next = index == nextIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (current) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent,
                    )
                    .padding(horizontal = Spacing.s, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (current) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        bell.number.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (current) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(Spacing.m))
                Text(
                    bell.name.ifBlank { "${bell.number} урок" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (current) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${bell.start}–${bell.end}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (current) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (current) {
                    Spacer(Modifier.width(Spacing.xs))
                    SmallPill("сейчас")
                } else if (next) {
                    Spacer(Modifier.width(Spacing.xs))
                    SmallPill(
                        "далее",
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun HolidayWidget(
    name: String,
    range: String,
    days: Long?,
    active: Boolean,
    onOpen: () -> Unit,
) {
    val container = if (active) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val brand = if (active) MaterialTheme.colorScheme.onTertiaryContainer
    else MaterialTheme.colorScheme.onSurface
    val muted = if (active) {
        MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    // «Осенние каникулы» -> «Осенние», чтобы строка была компактной.
    val shortName = name.removeSuffix(" каникулы").trim().ifBlank { "Каникулы" }

    DashboardWidget(
        type = DashboardCardType.HOLIDAY,
        container = container,
        accent = MaterialTheme.colorScheme.tertiary,
        onClick = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Каникулы",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = brand,
                modifier = Modifier.weight(1f),
            )
            if (active) {
                SmallPill(
                    "сейчас",
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.14f),
                    contentColor = brand,
                )
            }
        }
        Spacer(Modifier.height(Spacing.xs))

        if (days == null && range.isBlank()) {
            Text(
                "Даты не заданы",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
            Text(
                "Укажите каникулы в настройках — здесь появятся даты.",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
            return@DashboardWidget
        }

        if (active) {
            Text(
                "Сейчас идут каникулы!",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = brand,
            )
        } else {
            Text(
                if (range.isNotBlank()) "$shortName: $range" else name.ifBlank { "Каникулы" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = brand,
            )
        }
        if (active && range.isNotBlank()) {
            Text(
                "$shortName: $range",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
        days?.let { left ->
            Text(
                if (active) {
                    "Ещё $left ${FormatTools.plural(left.toInt(), "день", "дня", "дней")} отдыха"
                } else {
                    "До начала $left ${FormatTools.plural(left.toInt(), "день", "дня", "дней")}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = muted,
            )
        }
    }
}

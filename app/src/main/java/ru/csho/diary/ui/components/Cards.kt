package ru.csho.diary.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.csho.diary.core.FormatTools
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.iconBox

@Composable
fun GradeBadge(
    value: Int,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    compact: Boolean = true,
    stateKey: Any? = null,
    strikethrough: Boolean = false,
    onClick: (() -> Unit)? = null,
) = GradePill(
    value = value,
    modifier = modifier,
    isNew = isNew,
    compact = compact,
    stateKey = stateKey,
    strikethrough = strikethrough,
    onClick = onClick,
)

/**
 * Плашка оценки с историей: исправленная показывается как ~~2~~ → 3,
 * удалённая — зачёркнутой с бейджем «Убрана».
 */
@Composable
fun GradeChangeBadge(
    grade: Grade,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    if (grade.isDeleted) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GradeBadge(
                value = grade.value,
                compact = compact,
                stateKey = grade.id,
                strikethrough = true,
                isNew = grade.isNew,
                onClick = onClick,
            )
            SmallPill(
                text = "Убрана",
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    } else if (grade.previousValue != null) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                grade.previousValue.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
            )
            Text(
                "→",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GradeBadge(
                value = grade.value,
                compact = compact,
                stateKey = grade.id,
                isNew = grade.isNew,
                onClick = onClick,
            )
        }
    } else {
        GradeBadge(
            value = grade.value,
            modifier = modifier,
            compact = compact,
            isNew = grade.isNew,
            stateKey = grade.id,
            onClick = onClick,
        )
    }
}

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) =
    KeyValueRow(label = label, value = value, modifier = modifier)

@Composable
fun DemoChip(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = Spacing.s, vertical = 3.dp),
    ) {
        Text(
            "ДЕМО",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

/**
 * Секция домашнего задания в карточке урока.
 *
 * Портал отдаёт два независимых поля: `HOMEWORK_PREVIOUS` (что было задано
 * к этому уроку) и `HOMEWORK` (что задали сейчас). Показываем их разными
 * секциями, чтобы прошлое задание не терялось среди текущего. Заголовки —
 * `labelMedium`, как в Material 3 Typography.
 */
@Composable
fun HomeworkSection(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    bold: Boolean = false,
    maxLines: Int = 3,
) {
    if (text.isBlank()) return
    val color = if (muted) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Column(modifier = modifier) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = if (muted) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LessonCard(
    lesson: Lesson,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDate: Boolean = false,
    nextHomework: String? = null,
) {
    AppCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lesson_card_${lesson.id}"),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.width(72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    lesson.number.toString(),
                    style = MaterialTheme.typography.titleLarge,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (lesson.marks.isNotEmpty() || lesson.markNumber != null) {
                        Spacer(Modifier.width(Spacing.s))
                        GradeBadge(lesson.markNumber ?: 0, compact = true)
                    }
                }
                if (showDate) {
                    Text(
                        lesson.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (lesson.teacher.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.School,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(Spacing.xs))
                        Text(
                            lesson.teacher,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (lesson.topic.isNotBlank()) {
                    Text(
                        lesson.topic,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                val today = lesson.previousHomework.trim().takeIf { it.isNotEmpty() }
                // `HOMEWORK` урока — задание к следующему уроку. Если пусто,
                // используем `HOMEWORK_PREVIOUS` следующего урока.
                val next = lesson.homework.trim()
                    .ifEmpty { nextHomework?.trim().orEmpty() }
                    .ifEmpty { "Пока ничего не задано" }
                Column(
                    modifier = Modifier.padding(top = Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    today?.let {
                        HomeworkSection("Домашнее задание на сегодня", it, bold = true)
                    }
                    HomeworkSection("Домашнее задание на следующий урок", next)
                }
            }
        }
    }
}

@Composable
fun SubjectCard(
    subject: Subject,
    grades: List<Grade>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    average: Double = subject.average,
    periodMark: Int? = null,
    periodLabel: String = "",
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onGradeClick: ((Grade) -> Unit)? = null,
) {
    AppCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("subject_card_${subject.subjectGuid}"),
        onClick = onClick,
        container = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.iconBox)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    subjectIcon(subject.name),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    subject.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subject.teacher.ifBlank { subject.tag }.ifBlank { " " },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Spacing.s))
            // Справа: итоговая оценка периода, если она уже выставлена,
            // иначе — средний балл, посчитанный ЛОКАЛЬНО по видимым MARKS.
            // Никаких AVERAGE/COUNT из API здесь нет.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (periodMark != null) {
                    GradePill(value = periodMark, compact = false)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        periodLabel.ifBlank { "итог" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        if (average > 0) FormatTools.number(average, 2) else "—",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        if (average > 0) "средний" else "Нет оценок",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (onTogglePin != null) {
                Spacer(Modifier.width(Spacing.xs))
                IconButton(onClick = onTogglePin, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = if (pinned) "Открепить предмет" else "Закрепить предмет",
                        tint = if (pinned) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (grades.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.m))
            // ВСЕ оценки предмета. Ключ — индекс: одинаковые SYS_GUID
            // (например, все четвёрки) не должны схлопываться в одну.
            // Явная минимальная высота: LazyRow с одной-двумя отметками
            // не должен схлопываться в 0 при переиспользовании карточки.
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.Top,
            ) {
                itemsIndexed(grades) { _, grade ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GradeChangeBadge(
                            grade = grade,
                            compact = false,
                            onClick = onGradeClick?.let { click -> { click(grade) } },
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            grade.date.take(5),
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

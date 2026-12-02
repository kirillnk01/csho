package ru.csho.diary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import ru.csho.diary.CshoApp
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.domain.model.HomeworkStatus

// Цвета берём из GlanceTheme (Material You), а не из статичных hex:
// виджеты автоматически подхватывают системную палитру.

class ScheduleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val lessons = loadLessons(context)
        provideContent { WidgetFrame(title = "Сегодня", subtitle = DateTools.weekdayName(DateTools.today())) {
            if (lessons.isEmpty()) {
                WidgetLine("Нет уроков или данные ещё не загружены", GlanceTheme.colors.onSurfaceVariant)
            } else {
                lessons.forEach { lesson ->
                    Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(
                            lesson.first,
                            style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.padding(end = 8.dp),
                        )
                        Column {
                            Text(
                                lesson.second,
                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                maxLines = 1,
                            )
                            Text(
                                lesson.third,
                                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        } }
    }

    private suspend fun loadLessons(context: Context): List<Triple<String, String, String>> {
        val graph = CshoApp.graph ?: return emptyList()
        val account = graph.auth.currentBlocking() ?: return emptyList()
        return graph.db.lessonDao().day(account.guid, DateTools.todayString()).take(5).map { lesson ->
            Triple(
                lesson.timeBegin.ifBlank { "${lesson.number}." },
                lesson.subject,
                listOfNotNull(
                    lesson.cabinet.takeIf { it.isNotBlank() },
                    lesson.homework.takeIf { it.isNotBlank() }?.let { "ДЗ: ${it.take(32)}" },
                ).joinToString(" • "),
            )
        }
    }
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()
}

class GradesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadGrades(context)
        provideContent {
            WidgetFrame(title = "Средний балл", subtitle = "за последние оценки") {
                Text(
                    if (data.average > 0) FormatTools.number(data.average, 2) else "—",
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 30.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    data.latest,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                    maxLines = 2,
                )
            }
        }
    }

    private suspend fun loadGrades(context: Context): GradesSnapshot {
        val graph = CshoApp.graph ?: return GradesSnapshot(0.0, "")
        val account = graph.auth.currentBlocking() ?: return GradesSnapshot(0.0, "")
        val grades = graph.db.gradeDao().all(account.guid)
        if (grades.isEmpty()) return GradesSnapshot(0.0, "Оценок пока нет")
        val recent = grades.take(20)
        val weight = recent.sumOf { if (it.weight > 0.0) it.weight else 1.0 }
        val average = if (weight > 0.0) {
            recent.sumOf { it.value * (if (it.weight > 0.0) it.weight else 1.0) } / weight
        } else {
            0.0
        }
        val latest = recent.firstOrNull()?.let { "${it.subject}: ${it.value}" }.orEmpty()
        return GradesSnapshot(average, latest)
    }
}

private data class GradesSnapshot(val average: Double, val latest: String)

class GradesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GradesWidget()
}

class UpcomingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val text = loadUpcoming(context)
        provideContent {
            WidgetFrame(title = "Скоро", subtitle = "контрольные и домашние") {
                WidgetLine(text.first, GlanceTheme.colors.primary)
                if (text.second.isNotBlank()) {
                    Text(
                        text.second,
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    private suspend fun loadUpcoming(context: Context): Pair<String, String> {
        val graph = CshoApp.graph ?: return "Нет данных" to ""
        val account = graph.auth.currentBlocking() ?: return "Войдите в аккаунт" to ""
        val today = DateTools.today()
        val dates = (0..3).map { DateTools.format(today.plusDays(it.toLong())) }
        val states = graph.db.homeworkStateDao().observeAll(account.guid)
        val lessons = graph.db.lessonDao().observeDays(account.guid, dates)
        val all = runCatching { lessons.first() }.getOrDefault(emptyList())
        val stateMap = runCatching {
            states.first().associateBy { it.lessonId }
        }.getOrDefault(emptyMap())
        val control = all.firstOrNull { it.controlWork }
        if (control != null) {
            return "Контрольная: ${control.subject}" to
                "${control.date} • ${control.cabinet.ifBlank { "кабинет не указан" }}"
        }
        val pending = all.firstOrNull { lesson ->
            lesson.homework.isNotBlank() &&
                (stateMap[lesson.id]?.status ?: 0) != HomeworkStatus.DONE.code
        }
        return if (pending != null) "ДЗ: ${pending.subject}" to pending.homework.take(64)
        else "Всё спокойно" to "Нет срочных работ"
    }
}

class UpcomingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingWidget()
}

@Composable
private fun WidgetFrame(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    GlanceTheme {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.background)
                .padding(12.dp),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    subtitle,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun WidgetLine(text: String, color: ColorProvider) {
    Text(
        text,
        style = TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        maxLines = 2,
    )
}

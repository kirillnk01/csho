package ru.csho.diary.ui.dashboard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import ru.csho.diary.domain.model.AppSettings

/**
 * Модульные карточки главного экрана. Порядок и видимость хранятся в DataStore.
 */
enum class DashboardCardType(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
) {
    NEXT_LESSON(
        id = "next_lesson",
        title = "Следующий урок",
        description = "Ближайший урок, кабинет, учитель и домашнее задание",
        icon = Icons.Rounded.PlayArrow,
    ),
    STATS(
        id = "stats",
        title = "Сводка",
        description = "Средний балл, новые оценки и остаток домашки",
        icon = Icons.Rounded.Insights,
    ),
    TOMORROW_HOMEWORK(
        id = "tomorrow_homework",
        title = "ДЗ на сегодня",
        description = "Домашка на сегодня и на завтра, с копированием",
        icon = Icons.Rounded.EditNote,
    ),
    RECENT_GRADES(
        id = "recent_grades",
        title = "Новые оценки",
        description = "Свежие отметки по предметам",
        icon = Icons.Rounded.Grade,
    ),
    TODAY_SCHEDULE(
        id = "today_schedule",
        title = "Расписание на день",
        description = "Все уроки выбранного дня",
        icon = Icons.Rounded.Today,
    ),
    BELLS(
        id = "bells",
        title = "Расписание звонков",
        description = "Время начала и конца уроков",
        icon = Icons.Rounded.NotificationsActive,
    ),
    HOLIDAY(
        id = "holiday",
        title = "Баннер каникул",
        description = "Сколько дней осталось до отдыха и плашка «Ура, каникулы!»",
        icon = Icons.Rounded.WbSunny,
    ),
    PINNED(
        id = "pinned",
        title = "Закреплённые уроки",
        description = "Предметы, закреплённые в дневнике: время, кабинет и домашка",
        icon = Icons.Rounded.PushPin,
    ),
    TRACKED(
        id = "tracked",
        title = "Мои предметы",
        description = "Средний балл по выбранным предметам — следите только за ними",
        icon = Icons.Rounded.Star,
    ),
    ;

    companion object {
        /** По умолчанию на главной показываются все виджеты. */
        val defaultHidden: Set<String>
            get() = emptySet()

        /** Полный порядок карточек с учётом сохранённых настроек. */
        fun ordered(settings: AppSettings): List<DashboardCardType> {
            val saved = settings.dashboardOrder
                .split(',')
                .mapNotNull { id -> entries.firstOrNull { it.id == id.trim() } }
            return (saved + entries).distinct()
        }

        /** Множество id скрытых карточек. */
        fun hidden(settings: AppSettings): Set<String> {
            if (!settings.dashboardConfigured &&
                settings.dashboardHidden.isBlank() &&
                settings.dashboardOrder.isBlank()
            ) {
                return defaultHidden
            }
            return settings.dashboardHidden
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    }
}

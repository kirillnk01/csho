package ru.csho.diary.domain

import ru.csho.diary.core.DateTools
import ru.csho.diary.domain.model.Period
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit

/** Период каникул: человекочитаемое название и границы включительно. */
data class HolidayRange(
    val name: String,
    val start: LocalDate,
    val end: LocalDate,
) {
    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    fun daysUntil(date: LocalDate): Long = ChronoUnit.DAYS.between(date, start)

    fun daysLeft(date: LocalDate): Long = ChronoUnit.DAYS.between(date, end)
}

/** Текущие или ближайшие каникулы и количество дней до/после них. */
data class HolidayInfo(
    val range: HolidayRange,
    val active: Boolean,
    val days: Long,
)

/**
 * Локальный расчёт школьных каникул.
 *
 * API не отдаёт каникулы напрямую, поэтому:
 * 1. приоритет — разрывы между четвертями из `allperiods`;
 * 2. если разрывов нет — стандартные даты учебного года;
 * 3. ручная дата из настроек всегда важнее автоматики.
 */
object HolidayCalculator {

    /** Стандартные каникулы для учебного года, начинающегося 1 сентября [academicYearStart]. */
    fun standard(academicYearStart: Int): List<HolidayRange> = listOf(
        HolidayRange(
            name = "Осенние каникулы",
            start = LocalDate.of(academicYearStart, 10, 26),
            end = LocalDate.of(academicYearStart, 11, 4),
        ),
        HolidayRange(
            name = "Зимние каникулы",
            start = LocalDate.of(academicYearStart, 12, 28),
            end = LocalDate.of(academicYearStart + 1, 1, 9),
        ),
        HolidayRange(
            name = "Весенние каникулы",
            start = LocalDate.of(academicYearStart + 1, 3, 23),
            end = LocalDate.of(academicYearStart + 1, 3, 31),
        ),
        HolidayRange(
            name = "Летние каникулы",
            start = LocalDate.of(academicYearStart + 1, 6, 1),
            end = LocalDate.of(academicYearStart + 1, 8, 31),
        ),
    )

    /** Разрывы между учебными периодами (четвертями/семестрами) из `allperiods`. */
    fun fromPeriods(periods: List<Period>): List<HolidayRange> {
        val parsed = periods.mapNotNull { period ->
            val start = DateTools.parseDate(period.dateBegin) ?: return@mapNotNull null
            val end = DateTools.parseDate(period.dateEnd) ?: return@mapNotNull null
            if (end.isBefore(start)) null else start to end
        }.distinct().sortedBy { it.first }

        return parsed.zipWithNext().mapNotNull { (current, next) ->
            val gapStart = current.second.plusDays(1)
            val gapEnd = next.first.minusDays(1)
            if (ChronoUnit.DAYS.between(gapStart, gapEnd) < 3) {
                null
            } else {
                HolidayRange(nameFor(gapStart), gapStart, gapEnd)
            }
        }
    }

    /**
     * Итоговый список каникул: ручная дата (если задана) + автоматические периоды.
     * Список отсортирован по дате начала.
     */
    fun ranges(
        periods: List<Period>,
        today: LocalDate,
        customStart: LocalDate?,
        customName: String,
    ): List<HolidayRange> {
        val year = academicYearStart(today)
        val automatic = fromPeriods(periods)
            .ifEmpty { standard(year) + standard(year + 1) }
            .sortedBy { it.start }

        val custom = customStart?.let {
            HolidayRange(
                name = customName.ifBlank { "Каникулы" },
                start = it,
                end = it.plusDays(7),
            )
        }
        return (listOfNotNull(custom) + automatic)
            .distinctBy { it.start }
            .sortedBy { it.start }
    }

    /** Текущие каникулы, если они идут, иначе ближайшие будущие. */
    fun currentOrNext(today: LocalDate, ranges: List<HolidayRange>): HolidayInfo? {
        ranges.firstOrNull { it.contains(today) }?.let { active ->
            return HolidayInfo(active, active = true, days = active.daysLeft(today))
        }
        val next = ranges
            .filter { it.start.isAfter(today) }
            .minByOrNull { it.start }
            ?: return null
        return HolidayInfo(next, active = false, days = next.daysUntil(today))
    }

    /** Учебный год начинается в сентябре. */
    fun academicYearStart(today: LocalDate): Int =
        if (today.monthValue >= 9) today.year else today.year - 1

    private fun nameFor(date: LocalDate): String = when (date.month) {
        Month.OCTOBER, Month.NOVEMBER -> "Осенние каникулы"
        Month.DECEMBER, Month.JANUARY -> "Зимние каникулы"
        Month.MARCH, Month.APRIL -> "Весенние каникулы"
        Month.JUNE, Month.JULY, Month.AUGUST -> "Летние каникулы"
        else -> "Каникулы"
    }
}

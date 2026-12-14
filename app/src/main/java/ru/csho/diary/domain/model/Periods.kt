package ru.csho.diary.domain.model

import ru.csho.diary.core.DateTools
import java.time.LocalDate

/**
 * Тип учебного периода. Портал отдаёт четверти, триместры, полугодия и год
 * одним плоским списком `allperiods`, а признак типа лежит в `GRADE_TYPE_GUID`.
 *
 * Официальное приложение трактует значения так:
 * 1..4 — четверти, 5..6 — полугодия, всё остальное — год. Дополнительно
 * страхуемся по названию периода: в разных школах GUID может быть uuid.
 */
object PeriodKind {
    const val QUARTER = 0
    const val SEMESTER = 1
    const val YEAR = 2

    const val ALL = -1
}

fun Period.kind(): Int = when (gradeTypeGuid.trim()) {
    "1", "2", "3", "4" -> PeriodKind.QUARTER
    "5", "6" -> PeriodKind.SEMESTER
    else -> {
        val lower = name.lowercase()
        when {
            lower.contains("полугод") -> PeriodKind.SEMESTER
            lower.contains("год") -> PeriodKind.YEAR
            lower.contains("тримест") -> PeriodKind.QUARTER
            lower.contains("четверт") -> PeriodKind.QUARTER
            // Неизвестный формат: считаем учебным периодом, а не годом,
            // иначе четверти перестанут фильтроваться.
            else -> PeriodKind.QUARTER
        }
    }
}

/** Человеческое название группы периодов для переключателя. */
fun List<Period>.groupTitle(kind: Int): String = when (kind) {
    PeriodKind.SEMESTER -> "Полугодия"
    PeriodKind.YEAR -> "Год"
    else -> if (any { it.name.contains("тримест", ignoreCase = true) }) "Триместры" else "Четверти"
}

/** Короткое имя периода для чипа: «I четверть», «1 триместр», «Год». */
fun Period.shortTitle(): String {
    val clean = name.trim()
    if (clean.isEmpty()) return "Период"
    if (clean.length <= 14) return clean
    return clean
        .replace("четверть", "четв.", ignoreCase = true)
        .replace("полугодие", "полугод.", ignoreCase = true)
}

fun Period.contains(date: LocalDate): Boolean {
    val begin = DateTools.parseDate(dateBegin) ?: return false
    val end = DateTools.parseDate(dateEnd) ?: return false
    return !date.isBefore(begin) && !date.isAfter(end)
}

/** Периоды в стабильном порядке: сначала четверти/триместры, затем полугодия, затем год. */
fun List<Period>.orderedPeriods(): List<Period> = sortedWith(
    compareBy<Period>(
        { it.kind() },
        { DateTools.parseDate(it.dateBegin) ?: LocalDate.MAX },
        { it.name.lowercase() },
    ),
)

data class PeriodGroup(
    val kind: Int,
    val title: String,
    val periods: List<Period>,
)

fun List<Period>.periodGroups(): List<PeriodGroup> {
    val ordered = orderedPeriods()
    return listOf(PeriodKind.QUARTER, PeriodKind.SEMESTER, PeriodKind.YEAR).mapNotNull { kind ->
        val items = ordered.filter { it.kind() == kind }
        if (items.isEmpty()) null
        else PeriodGroup(kind = kind, title = ordered.groupTitle(kind), periods = items)
    }
}

package ru.csho.diary.domain

import ru.csho.diary.core.DateTools
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodGroup
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.domain.model.contains
import ru.csho.diary.domain.model.kind
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Единый источник истины для всех расчётов оценок.
 *
 * Любой экран (главная, «Мои предметы», «Оценки», чипы периодов, итоги)
 * обязан брать средний балл, счётчики и средние по предметам только отсюда.
 * Это гарантирует одинаковые числа и одинаковое округление до сотых.
 */
object GradeCalculator {

    /** Округление ровно до сотых (как в «%.2f»). */
    fun round2(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0

    /** Форматирование среднего балла: всегда два знака после точки. */
    fun format(value: Double): String =
        if (value > 0.0) String.format(Locale.US, "%.2f", round2(value)) else "—"

    /** Средневзвешенный балл: вес null/0 считается за 1. Удалённые оценки не считаются. */
    fun average(grades: List<Grade>): Double {
        val active = grades.filterNot { it.isDeleted }
        if (active.isEmpty()) return 0.0
        var sum = 0.0
        var weight = 0.0
        active.forEach { grade ->
            val w = grade.weight.takeIf { it > 0.0 } ?: 1.0
            sum += grade.value * w
            weight += w
        }
        return if (weight == 0.0) 0.0 else round2(sum / weight)
    }

    /** Прогнозная итоговая оценка по среднему баллу. */
    fun predicted(avg: Double): Int = when {
        avg >= 4.5 -> 5
        avg >= 3.5 -> 4
        avg >= 2.5 -> 3
        avg > 0.0 -> 2
        else -> 0
    }

    /**
     * Активный период: выбранный пользователем, иначе текущий по дате,
     * иначе последний завершившийся, иначе первый. Для главного экрана
     * передавайте [preferQuarter] = true, чтобы «Год» не подменял четверть.
     */
    fun activePeriod(
        periods: List<Period>,
        today: LocalDate = DateTools.today(),
        savedKind: Int = PeriodKind.QUARTER,
        savedSysGuid: String = "",
        preferQuarter: Boolean = false,
    ): Period? {
        if (periods.isEmpty()) return null
        if (savedSysGuid.isNotBlank()) {
            periods.firstOrNull { it.sysGuid == savedSysGuid }?.let { saved ->
                if (!preferQuarter || saved.kind() != PeriodKind.YEAR) return saved
            }
        }
        val kind = if (preferQuarter) {
            when {
                periods.any { it.kind() == PeriodKind.QUARTER } -> PeriodKind.QUARTER
                periods.any { it.kind() == PeriodKind.SEMESTER } -> PeriodKind.SEMESTER
                else -> savedKind
            }
        } else {
            savedKind
        }
        val candidates = periods
            .filter { it.kind() == kind }
            .ifEmpty { periods.filter { it.kind() != PeriodKind.YEAR } }
            .ifEmpty { periods }
            .sortedBy { DateTools.parseDate(it.dateBegin) ?: LocalDate.MAX }
        return candidates.firstOrNull { it.contains(today) }
            ?: candidates.lastOrNull {
                DateTools.parseDate(it.dateEnd)?.isBefore(today) == true
            }
            ?: candidates.lastOrNull()
    }

    /** Оценки строго за период. Если период null — весь год. Удалённые не входят. */
    fun inPeriod(grades: List<Grade>, period: Period?): List<Grade> {
        if (period == null) return grades.filterNot { it.isDeleted }
        val start = DateTools.parseDate(period.dateBegin)
        val end = DateTools.parseDate(period.dateEnd)
        if (start == null || end == null) return grades.filterNot { it.isDeleted }
        return grades.filter { grade ->
            if (grade.isDeleted) return@filter false
            val date = DateTools.parseDate(grade.date)
            date == null || (!date.isBefore(start) && !date.isAfter(end))
        }
    }

    fun normalizeSubject(name: String): String =
        name.trim().lowercase().replace('ё', 'е').replace(Regex("\\s+"), " ")

    data class SubjectStat(
        val subject: Subject,
        val grades: List<Grade>,
        val average: Double,
    )

    data class PeriodStats(
        val average: Double,
        val total: Int,
        val fives: Int,
        val fours: Int,
        val threes: Int,
        val twos: Int,
        val predicted: Int,
        val subjects: List<SubjectStat>,
    )

    /**
     * Полная сводка за период: общий средний, счётчики и средние по предметам.
     * Средний по предмету считается по тем же оценкам периода, что и общий.
     */
    fun statsFor(subjects: List<Subject>, allGrades: List<Grade>, period: Period?): PeriodStats {
        val scoped = inPeriod(allGrades, period)
        val byGuid = scoped.filter { it.subjectGuid.isNotBlank() }.groupBy { it.subjectGuid }
        val byName = scoped.filter { it.subject.isNotBlank() }.groupBy { normalizeSubject(it.subject) }
        val hiddenNames = subjects.filter { it.hidden }.map { normalizeSubject(it.name) }.toSet()

        val stats = subjects
            .filterNot { it.hidden }
            .groupBy { normalizeSubject(it.name) }
            .map { (nameKey, group) ->
                val canonical = group.firstOrNull { it.subjectGuid in byGuid } ?: group.first()
                val list = group
                    .flatMap { byGuid[it.subjectGuid].orEmpty() }
                    .ifEmpty { byName[nameKey].orEmpty() }
                    .distinctBy { it.id }
                    .sortedBy { DateTools.parseDate(it.date) ?: LocalDate.MIN }
                SubjectStat(
                    subject = canonical.copy(
                        average = average(list),
                        hidden = group.any { it.hidden },
                    ),
                    grades = list,
                    average = average(list),
                )
            }
            .sortedBy { it.subject.name.lowercase() }

        val avg = average(scoped)
        return PeriodStats(
            average = avg,
            total = scoped.size,
            fives = scoped.count { it.value == 5 },
            fours = scoped.count { it.value == 4 },
            threes = scoped.count { it.value == 3 },
            twos = scoped.count { it.value <= 2 },
            predicted = predicted(avg),
            subjects = stats,
        )
    }

    /** Средний балл по каждому периоду из групп — для чипов в шапке «Оценок». */
    fun periodAverages(
        groups: List<PeriodGroup>,
        allGrades: List<Grade>,
        kinds: Set<Int>? = null,
    ): List<Pair<String, Double>> {
        val ordered = groups.flatMap { it.periods }
        return ordered
            .filter { kinds == null || it.kind() in kinds }
            .mapNotNull { period ->
                val scoped = inPeriod(allGrades, period)
                if (scoped.isEmpty()) null
                else period.name.trim().ifBlank { "Период" } to average(scoped)
            }
    }
}

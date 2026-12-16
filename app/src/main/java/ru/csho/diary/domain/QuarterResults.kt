package ru.csho.diary.domain

import ru.csho.diary.core.DateTools
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.kind
import java.time.LocalDate

/** Готовые итоги четверти: что показать в баннере и уведомлении. */
data class QuarterResultsInfo(
    val period: Period,
    val title: String,
    val text: String,
    val url: String,
)

/**
 * Автоматические итоги четверти.
 *
 * Портал выставляет дату окончания четверти в `allperiods` (обычно конец
 * октября, декабря, марта и мая — около 30-го числа). Как только до этой даты
 * остаётся [LEAD_DAYS] дней или прошло не больше [TAIL_DAYS] дней после неё,
 * приложение показывает баннер на главной и один раз присылает уведомление
 * «Итоги четверти готовы» со ссылкой на табель.
 */
object QuarterResults {
    const val LEAD_DAYS = 3L
    const val TAIL_DAYS = 14L
    const val URL = "chso://tabel"

    fun current(periods: List<Period>, today: LocalDate = DateTools.today()): QuarterResultsInfo? {
        val active = periods
            .filter { it.kind() == PeriodKind.QUARTER }
            .mapNotNull { period ->
                val start = DateTools.parseDate(period.dateBegin) ?: return@mapNotNull null
                val end = DateTools.parseDate(period.dateEnd) ?: return@mapNotNull null
                if (end.isBefore(start)) return@mapNotNull null
                if (today.isBefore(end.minusDays(LEAD_DAYS))) return@mapNotNull null
                if (today.isAfter(end.plusDays(TAIL_DAYS))) return@mapNotNull null
                period to end
            }
            .sortedBy { it.second }
            .lastOrNull()
            ?: return null
        val period = active.first
        val name = period.name.trim().ifBlank { "четверть" }
        return QuarterResultsInfo(
            period = period,
            title = "Итоги четверти готовы",
            text = "Итоги четверти ($name) готовы — откройте табель.",
            url = URL,
        )
    }
}

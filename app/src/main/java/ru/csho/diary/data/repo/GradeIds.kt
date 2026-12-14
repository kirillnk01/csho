package ru.csho.diary.data.repo

/**
 * Раздаёт ID оценкам в пределах одного батча записи.
 *
 * Раньше счётчик копий (`occurrence`) жил внутри `mapGrades`, то есть
 * сбрасывался на каждом предмете/журнале. Если одинаковый набор
 * `SYS_GUID + дата + значение` встречался у двух предметов (или у одного
 * предмета в двух журналах), две разные оценки получали ОДИН ID, а Room
 * `@Upsert` при совпадении первичного ключа молча обновлял строку вместо
 * вставки. Именно так «14 оценок» превращались в 6.
 *
 * Теперь:
 *  * счётчик один на весь батч `persistMarks`;
 *  * `accountId` входит в ключ, поэтому ID не может «переехать» между
 *    аккаунтами (PK в Room глобальный, а не в рамках accountId);
 *  * каждая оценка гарантированно получает свой `...|0`, `...|1`, `...|2`.
 */
class GradeIdAllocator(private val accountId: String) {

    data class Allocated(val id: String, val occurrence: Int)

    private val counters = HashMap<String, Int>()

    fun allocate(guid: String, date: String, value: Int): Allocated {
        val key = "$accountId|$guid|$date|$value"
        val occurrence = counters[key] ?: 0
        counters[key] = occurrence + 1
        return Allocated(id = "$key|$occurrence", occurrence = occurrence)
    }

    companion object {
        /**
         * Формат ID до этой правки. Нужен только для того, чтобы при первом
         * запуске новой версии найти прежнюю строку и не пометить старую
         * оценку как «новую» и не потерять её `createdAt`/`seen`.
         */
        fun legacyId(guid: String, date: String, value: Int, occurrence: Int): String =
            "$guid-$date-$value-$occurrence"

        /** Диагностика: какие ID встретились в батче больше одного раза. */
        fun duplicates(ids: List<String>): Map<String, Int> =
            ids.groupingBy { it }.eachCount().filterValues { it > 1 }
    }
}

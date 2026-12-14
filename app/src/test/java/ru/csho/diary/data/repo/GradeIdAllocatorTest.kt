package ru.csho.diary.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверка, что генератор ID не схлопывает оценки.
 *
 * Раньше счётчик копий сбрасывался на каждом предмете, и две отметки
 * «один GUID + одна дата + одно значение» получали одинаковый первичный
 * ключ. Room `@Upsert` во втором `INSERT` ловил конфликт и делал `UPDATE`,
 * то есть одна строка бесследно исчезала.
 */
class GradeIdAllocatorTest {

    @Test
    fun `same day same value marks get different ids`() {
        val allocator = GradeIdAllocator("acc-1")
        // 14 отметок: пары «одинаковый день + одинаковое значение»,
        // пустые даты, разные предметы с одинаковым SYS_GUID.
        val marks = listOf(
            Triple("g-math", "21.11.2026", 5),
            Triple("g-math", "21.11.2026", 5),
            Triple("g-math", "21.11.2026", 4),
            Triple("g-math", "22.11.2026", 5),
            Triple("g-rus", "21.11.2026", 5),
            Triple("g-rus", "21.11.2026", 5),
            Triple("g-rus", "", 4),
            Triple("g-rus", "", 4),
            Triple("g-phys", "2026-11-21T00:00:00", 3),
            Triple("g-phys", "2026-11-21T00:00:00", 3),
            Triple("g-chem", "21.11.26", 5),
            Triple("g-chem", "21/11/2026", 5),
            Triple("g-chem", "21.11.2026г.", 2),
            Triple("g-chem", "21.11.2026 14:35:00", 2),
        )

        val ids = marks.map { (guid, date, value) ->
            allocator.allocate(guid, date, value).id
        }

        println("=== ПРОВЕРКА КОЛЛИЗИЙ ID ===")
        marks.forEachIndexed { index, (guid, date, value) ->
            println(
                "[%02d] %-8s %-24s %d -> %s".format(
                    index,
                    guid,
                    if (date.isBlank()) "<пустая>" else date,
                    value,
                    ids[index],
                ),
            )
        }
        val collisions = GradeIdAllocator.duplicates(ids)
        println("Всего отметок: ${marks.size}")
        println("Уникальных ID: ${ids.toSet().size}")
        println("Коллизии: ${if (collisions.isEmpty()) "нет" else collisions}")
        println("=== КОНЕЦ ===")

        assertTrue("Коллизии ID: $collisions", collisions.isEmpty())
        assertEquals(marks.size, ids.toSet().size)
    }

    @Test
    fun `account id is part of grade id`() {
        val a = GradeIdAllocator("acc-A").allocate("g", "21.11.2026", 5).id
        val b = GradeIdAllocator("acc-B").allocate("g", "21.11.2026", 5).id
        assertTrue("ID не должен совпадать у разных аккаунтов: $a / $b", a != b)
    }

    @Test
    fun `legacy id keeps old format`() {
        assertEquals(
            "g-21.11.2026-5-0",
            GradeIdAllocator.legacyId("g", "21.11.2026", 5, 0),
        )
    }
}

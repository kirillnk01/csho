package ru.csho.diary.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * Дата отметки приходит с портала в разных видах. Если `parseDate` её не
 * понимает, оценка получает «сегодня» (или сырую строку) и уезжает не в тот
 * период. Здесь зафиксированы все реальные варианты.
 */
class DateToolsParseTest {

    @Test
    fun `parses all portal date formats`() {
        val expected = LocalDate.of(2026, 11, 21)
        val samples = listOf(
            "21.11.2026",
            "21.11.26",
            "21/11/2026",
            "21/11/26",
            "21-11-2026",
            "2026-11-21",
            "2026-11-21T00:00:00",
            "2026-11-21T00:00:00.000Z",
            "2026-11-21 14:35:00",
            "21.11.2026 14:35:00",
            "21.11.2026г.",
            "21.11.2026 г.",
            " 21.11.2026 ",
        )
        samples.forEach { sample ->
            val parsed = DateTools.parseDate(sample)
            println("%-28s -> %s".format(sample, parsed))
            assertEquals("Не разобрана дата «$sample»", expected, parsed)
        }
    }

    @Test
    fun `single digit day and month`() {
        assertEquals(LocalDate.of(2026, 9, 1), DateTools.parseDate("1.9.2026"))
        assertEquals(LocalDate.of(2026, 9, 1), DateTools.parseDate("01.09.26"))
        assertEquals(LocalDate.of(2026, 9, 1), DateTools.parseDate("1/9/2026"))
    }

    @Test
    fun `garbage and empty are null`() {
        assertNull(DateTools.parseDate(null))
        assertNull(DateTools.parseDate(""))
        assertNull(DateTools.parseDate("   "))
        assertNull(DateTools.parseDate("нет даты"))
        assertNull(DateTools.parseDate("31.02.2026"))
    }
}

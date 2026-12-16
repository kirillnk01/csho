package ru.csho.diary.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ru.csho.diary.domain.model.Period
import java.time.LocalDate

class QuarterResultsTest {
    private fun period(
        name: String,
        begin: String,
        end: String,
        guid: String = name,
        type: String = "1",
    ) = Period(
        sysGuid = guid,
        periodGuid = guid,
        name = name,
        dateBegin = begin,
        dateEnd = end,
        gradeTypeGuid = type,
    )

    private val year = listOf(
        period("I четверть", "01.09.2026", "30.10.2026", "q1"),
        period("II четверть", "09.11.2026", "30.12.2026", "q2"),
        period("III четверть", "11.01.2027", "30.03.2027", "q3"),
        period("IV четверть", "12.04.2027", "30.05.2027", "q4"),
    )

    @Test
    fun `does not show in the middle of a quarter`() {
        assertNull(QuarterResults.current(year, LocalDate.of(2026, 12, 15)))
        assertNull(QuarterResults.current(year, LocalDate.of(2026, 11, 20)))
    }

    @Test
    fun `shows around the 30th of the last month`() {
        val dec27 = QuarterResults.current(year, LocalDate.of(2026, 12, 27))
        assertNotNull(dec27)
        assertEquals("q2", dec27!!.period.sysGuid)
        assertEquals("chso://tabel", dec27.url)
        assertNotNull(QuarterResults.current(year, LocalDate.of(2026, 12, 30)))
        assertNotNull(QuarterResults.current(year, LocalDate.of(2027, 1, 13)))
        // Октябрь, март и май — тоже конец четверти.
        assertEquals("q1", QuarterResults.current(year, LocalDate.of(2026, 10, 30))!!.period.sysGuid)
        assertEquals("q3", QuarterResults.current(year, LocalDate.of(2027, 3, 30))!!.period.sysGuid)
        assertEquals("q4", QuarterResults.current(year, LocalDate.of(2027, 5, 30))!!.period.sysGuid)
    }

    @Test
    fun `hides after two weeks since quarter end`() {
        assertNull(QuarterResults.current(year, LocalDate.of(2027, 1, 14)))
        assertNull(QuarterResults.current(listOfNotNull(year[1]), LocalDate.of(2027, 2, 1)))
    }

    @Test
    fun `ignores semesters and year`() {
        val other = listOf(
            period("I полугодие", "01.09.2026", "30.12.2026", "s1", type = "5"),
            period("Учебный год", "01.09.2026", "30.12.2026", "y", type = "9"),
        )
        assertNull(QuarterResults.current(other, LocalDate.of(2026, 12, 30)))
    }

    @Test
    fun `handles broken dates safely`() {
        val broken = listOf(
            period("I четверть", "", "30.12.2026", "b1"),
            period("II четверть", "01.12.2026", "нет даты", "b2"),
            period("III четверть", "30.12.2026", "01.12.2026", "b3"),
        )
        assertNull(QuarterResults.current(broken, LocalDate.of(2026, 12, 30)))
    }
}

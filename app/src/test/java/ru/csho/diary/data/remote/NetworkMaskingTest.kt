package ru.csho.diary.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkMaskingTest {

    @Test
    fun masksSensitiveJsonFields() {
        val raw = """
            {"apikey":"f1xp-secret","guid":"1234-abcd","sid":"sid-value","password":"qwerty"}
        """.trimIndent()

        val masked = maskSensitiveData(raw)

        assertTrue(masked.contains("\"apikey\": \"***\""))
        assertTrue(masked.contains("\"guid\": \"***\""))
        assertTrue(masked.contains("\"sid\": \"***\""))
        assertTrue(masked.contains("\"password\": \"***\""))
        assertFalse(masked.contains("f1xp-secret"))
        assertFalse(masked.contains("1234-abcd"))
        assertFalse(masked.contains("sid-value"))
        assertFalse(masked.contains("qwerty"))
    }

    @Test
    fun keepsSubjectGuidsForDebugging() {
        val raw = """
            {"SUBJECT_SYS_GUID":"subject-1","JOURNAL_SYS_GUID":"journal-1","MARKS":[]}
        """.trimIndent()

        val masked = maskSensitiveData(raw)

        assertTrue(masked.contains("\"SUBJECT_SYS_GUID\":\"subject-1\""))
        assertTrue(masked.contains("\"JOURNAL_SYS_GUID\":\"journal-1\""))
    }

    @Test
    fun masksQueryString() {
        val url = "https://mp.edu.orb.ru/api/v2/journals/marksbyperiod?apikey=f1xp-secret&sid=abc"

        val masked = maskSensitiveData(url)

        assertFalse(masked.contains("f1xp-secret"))
        assertFalse(masked.contains("abc"))
        assertTrue(masked.contains("apikey=***"))
        assertTrue(masked.contains("sid=***"))
    }

    @Test
    fun masksBearerHeader() {
        val header = "Authorization: Bearer abcdef123456"

        val masked = maskSensitiveData(header)

        assertEquals("Authorization: Bearer ***", masked)
    }

    @Test
    fun leavesOrdinaryFieldsUntouched() {
        val raw = """{"DATE":"01.09.2026","VALUE":5,"WEIGHT":2.0}"""

        assertEquals(raw, maskSensitiveData(raw))
    }
}

package ru.csho.diary.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Версия из GitHub: тег бывает нечисловым («БЕТА»), тогда номер берётся
 * из названия релиза («14.02.05»). Эти случаи и проверяем.
 */
class UpdateVersionTest {

    @Test
    fun `числовой тег и префикс v распознаются`() {
        assertEquals("14.02.05", UpdateRepository.normalize("v14.02.05"))
        assertEquals("14.02.05", UpdateRepository.normalize("14.02.05"))
        assertEquals("2.1", UpdateRepository.normalize("release-2.1-beta"))
    }

    @Test
    fun `нечисловой тег не даёт версию`() {
        assertEquals("", UpdateRepository.normalize("БЕТА"))
    }

    @Test
    fun `одинаковые версии не считаются новее`() {
        assertFalse(UpdateRepository.isNewer("14.02.05", "14.02.05"))
        assertFalse(UpdateRepository.isNewer("v14.2.5", "14.02.05"))
    }

    @Test
    fun `более новая версия определяется по частям`() {
        assertTrue(UpdateRepository.isNewer("14.02.06", "14.02.05"))
        assertTrue(UpdateRepository.isNewer("14.3.0", "14.02.05"))
        assertTrue(UpdateRepository.isNewer("15.0.0", "14.99.99"))
    }

    @Test
    fun `пустая удалённая версия не обновляет`() {
        assertFalse(UpdateRepository.isNewer("", "14.02.05"))
    }
}

package ru.csho.diary.domain

import ru.csho.diary.domain.model.Lesson

/**
 * Локальный список закреплённых уроков/предметов.
 *
 * Хранится строкой CSV в DataStore (`pinned_lessons`), поэтому не требует
 * миграции Room и не зависит от сети. Ключ урока строится по предмету, а не
 * по `lesson.id`: идентификатор содержит дату, и закрепление «пропадало» бы
 * на следующий день. Порядок ключей = порядок закрепления, новые — в начало.
 */
object PinnedLessons {

    private const val SEPARATOR = ","

    fun parse(csv: String): List<String> = csv
        .split(SEPARATOR)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

    fun format(keys: List<String>): String = keys
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(SEPARATOR)

    /** Устойчивый ключ предмета: guid, а если его нет — название с учителем. */
    fun keyOf(lesson: Lesson): String = when {
        lesson.subjectGuid.isNotBlank() -> "g:" + lesson.subjectGuid
        else -> "s:" + lesson.subject.trim().lowercase() + "|" + lesson.teacher.trim().lowercase()
    }

    fun isPinned(csv: String, key: String): Boolean = key.isNotBlank() && parse(csv).contains(key)

    /** Закрепляет предмет в начало списка или снимает закрепление. */
    fun toggle(csv: String, key: String): String {
        if (key.isBlank()) return csv
        val current = parse(csv)
        return if (current.contains(key)) {
            format(current - key)
        } else {
            format(listOf(key) + current)
        }
    }

    /** Порядок отображения: закреплённые идут первыми, остальной порядок сохраняется. */
    fun <T> orderFirst(items: List<T>, csv: String, keyOf: (T) -> String): List<T> {
        val keys = parse(csv)
        if (keys.isEmpty()) return items
        val pinned = items.filter { keys.contains(keyOf(it)) }
        val rest = items.filterNot { keys.contains(keyOf(it)) }
        return pinned + rest
    }
}

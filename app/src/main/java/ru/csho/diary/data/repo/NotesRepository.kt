package ru.csho.diary.data.repo

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ru.csho.diary.data.local.ArchiveEntity
import ru.csho.diary.data.local.CshoDatabase
import ru.csho.diary.data.local.NoteEntity
import ru.csho.diary.data.local.SubjectConfigEntity
import ru.csho.diary.data.local.TeacherNoteEntity
import ru.csho.diary.data.local.toDomain
import ru.csho.diary.domain.model.GradeHistoryItem
import ru.csho.diary.domain.model.NoteItem
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.domain.model.TeacherNote
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class NotesRepository(
    private val db: CshoDatabase,
    private val auth: AuthRepository,
) {
    fun notes(kind: Int): Flow<List<NoteItem>> = accountListFlow { guid ->
        db.noteDao().observe(guid, kind).map { list -> list.map { it.toDomain() } }
    }

    fun allNotes(): Flow<List<NoteItem>> = accountListFlow { guid ->
        db.noteDao().observeAll(guid).map { list -> list.map { it.toDomain() } }
    }

    fun teacherNotes(): Flow<List<TeacherNote>> = accountListFlow { guid ->
        db.teacherNoteDao().observeAll(guid).map { list -> list.map { it.toDomain() } }
    }

    fun history(): Flow<List<GradeHistoryItem>> = accountListFlow { guid ->
        db.gradeHistoryDao().observe(guid).map { list -> list.map { it.toDomain() } }
    }

    fun archiveItems(): Flow<List<ArchiveEntity>> = accountListFlow { guid ->
        db.archiveDao().observeAll(guid)
    }

    private fun <T> accountListFlow(block: (String) -> Flow<List<T>>): Flow<List<T>> =
        auth.activeAccount.flatMapLatest { account ->
            if (account == null) flowOf(emptyList()) else block(account.guid)
        }

    suspend fun saveNote(
        id: String?,
        title: String,
        body: String,
        kind: Int,
        subjectGuid: String = "",
        subjectName: String = "",
        pinned: Boolean = false,
    ) {
        val account = auth.currentBlocking() ?: return
        val existing = id?.let { db.noteDao().byId(it) }
        val now = System.currentTimeMillis()
        db.noteDao().upsert(
            NoteEntity(
                id = id ?: UUID.randomUUID().toString(),
                accountId = account.guid,
                title = title.ifBlank { "Без названия" },
                body = body,
                subjectGuid = subjectGuid,
                subjectName = subjectName,
                kind = kind,
                pinned = pinned || existing?.pinned == true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
    }

    suspend fun togglePin(note: NoteItem) {
        val account = auth.currentBlocking() ?: return
        db.noteDao().upsert(
            NoteEntity(
                id = note.id,
                accountId = account.guid,
                title = note.title,
                body = note.body,
                subjectGuid = note.subjectGuid,
                subjectName = note.subjectName,
                kind = note.kind,
                pinned = !note.pinned,
                createdAt = note.createdAt,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteNote(id: String) = db.noteDao().delete(id)

    suspend fun saveTeacherNote(id: String?, name: String, subject: String, cabinet: String, note: String) {
        val account = auth.currentBlocking() ?: return
        db.teacherNoteDao().upsert(
            TeacherNoteEntity(
                id = id ?: UUID.randomUUID().toString(),
                accountId = account.guid,
                name = name,
                subject = subject,
                cabinet = cabinet,
                note = note,
            ),
        )
    }

    suspend fun deleteTeacherNote(id: String) {
        val account = auth.currentBlocking() ?: return
        val existing = db.teacherNoteDao().byId(id) ?: return
        db.teacherNoteDao().upsert(existing.copy(note = ""))
    }

    suspend fun saveSubjectConfig(
        subject: Subject,
        name: String,
        emoji: String,
        shortName: String,
        hidden: Boolean,
        target: Int,
        tag: String,
        roomHint: String,
    ) {
        val account = auth.currentBlocking() ?: return
        db.subjectConfigDao().upsert(
            SubjectConfigEntity(
                id = "${account.guid}-${subject.subjectGuid}",
                accountId = account.guid,
                subjectGuid = subject.subjectGuid,
                name = name,
                emoji = emoji,
                shortName = shortName,
                hidden = hidden,
                target = target,
                tag = tag,
                roomHint = roomHint,
            ),
        )
    }

    suspend fun archive(title: String, payload: String) {
        val account = auth.currentBlocking() ?: return
        db.archiveDao().upsert(
            ArchiveEntity(
                id = UUID.randomUUID().toString(),
                accountId = account.guid,
                title = title,
                payload = payload,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun archiveItem(id: String): ArchiveEntity? = db.archiveDao().byId(id)

    suspend fun deleteArchive(id: String) = db.archiveDao().delete(id)

    suspend fun clearAccountData() {
        val account = auth.currentBlocking() ?: return
        clearAccountData(account.guid)
    }

    /** Полная очистка локальных данных конкретного профиля (не только кэша). */
    suspend fun clearAccountData(guid: String) {
        if (guid.isBlank()) return
        db.lessonDao().deleteAccount(guid)
        db.gradeDao().deleteAccount(guid)
        db.subjectDao().deleteAccount(guid)
        db.periodDao().deleteAccount(guid)
        db.periodTotalDao().deleteAccount(guid)
        db.homeworkStateDao().deleteAccount(guid)
        db.gradeHistoryDao().deleteAccount(guid)
        db.bellDao().deleteAccount(guid)
        db.syncMetaDao().deleteAccount(guid)
        db.noteDao().deleteAccount(guid)
        db.teacherNoteDao().deleteAccount(guid)
        db.subjectConfigDao().deleteAccount(guid)
        db.archiveDao().deleteAccount(guid)
    }

    suspend fun counts(): Map<String, Int> {
        val account = auth.currentBlocking() ?: return emptyMap()
        val guid = account.guid
        return mapOf(
            "Уроки" to db.lessonDao().range(guid, "01.01.2000", "31.12.2100").size,
            "Оценки" to db.gradeDao().all(guid).size,
            "Предметы" to db.subjectDao().all(guid).size,
            "Заметки" to db.noteDao().observeAll(guid).first().size,
            "Учителя" to db.teacherNoteDao().all(guid).size,
            "Архив" to db.archiveDao().observeAll(guid).first().size,
        )
    }
}

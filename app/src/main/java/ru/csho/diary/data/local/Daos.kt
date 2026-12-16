package ru.csho.diary.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY addedAt")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE active = 1 LIMIT 1")
    fun observeActive(): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE active = 1 LIMIT 1")
    suspend fun active(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE guidHash = :guidHash LIMIT 1")
    suspend fun byGuidHash(guidHash: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE guidHash = :guidHash LIMIT 1")
    fun observeByGuidHash(guidHash: String): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts ORDER BY addedAt")
    suspend fun all(): List<AccountEntity>

    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Query("UPDATE accounts SET active = (guidHash = :guidHash)")
    suspend fun makeActiveByHash(guidHash: String)

    @Query("UPDATE accounts SET active = 0")
    suspend fun clearActive()

    @Query("DELETE FROM accounts WHERE guidHash = :guidHash")
    suspend fun deleteByHash(guidHash: String)

    /** Удаление по физическому значению первичного ключа — нужно только миграции. */
    @Query("DELETE FROM accounts WHERE guid = :storedGuid")
    suspend fun deleteRaw(storedGuid: String)

    @Query("UPDATE accounts SET sid = :sid, sessionId = :sessionId WHERE guidHash = :guidHash")
    suspend fun updateSessionByHash(guidHash: String, sid: String, sessionId: String)

    @Query("UPDATE accounts SET name = :name, grade = :grade, school = :school WHERE guidHash = :guidHash")
    suspend fun updateProfileByHash(guidHash: String, name: String, grade: String, school: String)
}

@Dao
interface LessonDao {
    @Query("SELECT * FROM lessons WHERE accountId = :accountId AND date = :date ORDER BY number")
    fun observeDay(accountId: String, date: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE accountId = :accountId AND date IN (:dates) ORDER BY date, number")
    fun observeDays(accountId: String, dates: List<String>): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE accountId = :accountId ORDER BY date DESC, number LIMIT :limit")
    fun observeRecent(accountId: String, limit: Int): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE accountId = :accountId ORDER BY date DESC, number")
    fun observeAll(accountId: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE accountId = :accountId AND date = :date ORDER BY number")
    suspend fun day(accountId: String, date: String): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE accountId = :accountId AND date = :date AND number >= :fromNumber ORDER BY number")
    suspend fun dayFrom(accountId: String, date: String, fromNumber: Int): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE accountId = :accountId AND date >= :from AND date <= :to ORDER BY date, number")
    suspend fun range(accountId: String, from: String, to: String): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): LessonEntity?

    @Upsert
    suspend fun upsertAll(items: List<LessonEntity>)

    @Upsert
    suspend fun upsert(item: LessonEntity)

    @Query("DELETE FROM lessons WHERE accountId = :accountId AND date = :date AND isCustom = 0")
    suspend fun deleteRemoteDay(accountId: String, date: String)

    @Query("DELETE FROM lessons WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustom(id: String)

    @Query("DELETE FROM lessons WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)

    @Query("UPDATE lessons SET changed = :changed WHERE id = :id")
    suspend fun setChanged(id: String, changed: Boolean)
}

@Dao
interface GradeDao {
    @Query("SELECT * FROM grades WHERE accountId = :accountId ORDER BY date DESC, createdAt DESC")
    fun observeAll(accountId: String): Flow<List<GradeEntity>>

    @Query("SELECT * FROM grades WHERE accountId = :accountId ORDER BY date DESC, createdAt DESC")
    suspend fun all(accountId: String): List<GradeEntity>

    @Query("SELECT * FROM grades WHERE accountId = :accountId AND isNew = 1 AND seen = 0 ORDER BY date DESC")
    fun observeNew(accountId: String): Flow<List<GradeEntity>>

    @Query("SELECT COUNT(*) FROM grades WHERE accountId = :accountId AND seen = 0")
    suspend fun unseenCount(accountId: String): Int

    @Query("SELECT * FROM grades WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): GradeEntity?

    @Upsert
    suspend fun upsertAll(items: List<GradeEntity>)

    @Query("UPDATE grades SET seen = 1 WHERE accountId = :accountId")
    suspend fun markAllSeen(accountId: String)

    /** Оценки старше даты не могут быть новыми: снимаем флаг и точку. */
    @Query("UPDATE grades SET isNew = 0, seen = 1 WHERE accountId = :accountId AND date < :before")
    suspend fun markOldSeen(accountId: String, before: String)

    @Query("DELETE FROM grades WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM grades WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects WHERE accountId = :accountId ORDER BY name")
    fun observeAll(accountId: String): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE accountId = :accountId AND subjectGuid = :guid LIMIT 1")
    suspend fun byGuid(accountId: String, guid: String): SubjectEntity?

    @Query("SELECT * FROM subjects WHERE accountId = :accountId")
    suspend fun all(accountId: String): List<SubjectEntity>

    @Upsert
    suspend fun upsertAll(items: List<SubjectEntity>)

    /** Средний балл пересчитывается по оценкам, а не берётся из ответа API. */
    @Query("UPDATE subjects SET average = :average, updatedAt = :at WHERE accountId = :accountId AND subjectGuid = :guid")
    suspend fun setAverage(accountId: String, guid: String, average: Double, at: Long)

    @Upsert
    suspend fun upsert(item: SubjectEntity)

    @Query("DELETE FROM subjects WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface PeriodDao {
    @Query("SELECT * FROM periods WHERE accountId = :accountId ORDER BY dateBegin")
    fun observeAll(accountId: String): Flow<List<PeriodEntity>>

    @Query("SELECT * FROM periods WHERE accountId = :accountId ORDER BY dateBegin")
    suspend fun all(accountId: String): List<PeriodEntity>

    @Upsert
    suspend fun upsertAll(items: List<PeriodEntity>)

    @Query("DELETE FROM periods WHERE accountId = :accountId AND sysGuid NOT IN (:keep)")
    suspend fun deleteExcept(accountId: String, keep: List<String>)

    @Query("DELETE FROM periods WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface PeriodTotalDao {
    @Query("SELECT * FROM period_totals WHERE accountId = :accountId ORDER BY subjectName")
    fun observeAll(accountId: String): Flow<List<PeriodTotalEntity>>

    @Query("SELECT * FROM period_totals WHERE accountId = :accountId ORDER BY subjectName")
    suspend fun all(accountId: String): List<PeriodTotalEntity>

    @Upsert
    suspend fun upsertAll(items: List<PeriodTotalEntity>)

    @Query("DELETE FROM period_totals WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface HomeworkStateDao {
    @Query("SELECT * FROM homework_states WHERE accountId = :accountId")
    fun observeAll(accountId: String): Flow<List<HomeworkStateEntity>>

    @Query("SELECT * FROM homework_states WHERE lessonId = :lessonId LIMIT 1")
    suspend fun byLesson(lessonId: String): HomeworkStateEntity?

    @Upsert
    suspend fun upsert(state: HomeworkStateEntity)

    @Query("DELETE FROM homework_states WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE accountId = :accountId AND kind = :kind ORDER BY pinned DESC, updatedAt DESC")
    fun observe(accountId: String, kind: Int): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE accountId = :accountId ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(accountId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): NoteEntity?

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM notes WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface TeacherNoteDao {
    @Query("SELECT * FROM teacher_notes WHERE accountId = :accountId ORDER BY name")
    fun observeAll(accountId: String): Flow<List<TeacherNoteEntity>>

    @Query("SELECT * FROM teacher_notes WHERE accountId = :accountId")
    suspend fun all(accountId: String): List<TeacherNoteEntity>

    @Query("SELECT * FROM teacher_notes WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): TeacherNoteEntity?

    @Upsert
    suspend fun upsert(note: TeacherNoteEntity)

    @Query("DELETE FROM teacher_notes WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface SubjectConfigDao {
    @Query("SELECT * FROM subject_configs WHERE accountId = :accountId")
    fun observeAll(accountId: String): Flow<List<SubjectConfigEntity>>

    @Query("SELECT * FROM subject_configs WHERE accountId = :accountId")
    suspend fun all(accountId: String): List<SubjectConfigEntity>

    @Query("SELECT * FROM subject_configs WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): SubjectConfigEntity?

    @Upsert
    suspend fun upsert(config: SubjectConfigEntity)

    @Query("DELETE FROM subject_configs WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface GradeHistoryDao {
    @Query("SELECT * FROM grade_history WHERE accountId = :accountId ORDER BY at DESC LIMIT 300")
    fun observe(accountId: String): Flow<List<GradeHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: GradeHistoryEntity)

    @Query("DELETE FROM grade_history WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface BellDao {
    @Query("SELECT * FROM bells WHERE accountId = :accountId ORDER BY number")
    fun observeAll(accountId: String): Flow<List<BellEntity>>

    @Query("SELECT * FROM bells WHERE accountId = :accountId ORDER BY number")
    suspend fun all(accountId: String): List<BellEntity>

    @Upsert
    suspend fun upsertAll(items: List<BellEntity>)

    @Query("DELETE FROM bells WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface SyncMetaDao {
    @Query("SELECT * FROM sync_meta WHERE accountId = :accountId")
    fun observeAll(accountId: String): Flow<List<SyncMetaEntity>>

    @Query("SELECT * FROM sync_meta WHERE accountId = :accountId AND key = :key LIMIT 1")
    suspend fun byKey(accountId: String, key: String): SyncMetaEntity?

    @Upsert
    suspend fun upsert(meta: SyncMetaEntity)

    @Query("DELETE FROM sync_meta WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

@Dao
interface ArchiveDao {
    @Query("SELECT * FROM archive WHERE accountId = :accountId ORDER BY createdAt DESC")
    fun observeAll(accountId: String): Flow<List<ArchiveEntity>>

    @Query("SELECT * FROM archive WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): ArchiveEntity?

    @Upsert
    suspend fun upsert(item: ArchiveEntity)

    @Query("DELETE FROM archive WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM archive WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)
}

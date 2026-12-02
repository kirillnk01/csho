package ru.csho.diary.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import ru.csho.diary.core.AppConfig

@Database(
    entities = [
        AccountEntity::class,
        LessonEntity::class,
        GradeEntity::class,
        SubjectEntity::class,
        PeriodEntity::class,
        PeriodTotalEntity::class,
        HomeworkStateEntity::class,
        NoteEntity::class,
        TeacherNoteEntity::class,
        SubjectConfigEntity::class,
        GradeHistoryEntity::class,
        BellEntity::class,
        SyncMetaEntity::class,
        ArchiveEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class CshoDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun lessonDao(): LessonDao
    abstract fun gradeDao(): GradeDao
    abstract fun subjectDao(): SubjectDao
    abstract fun periodDao(): PeriodDao
    abstract fun periodTotalDao(): PeriodTotalDao
    abstract fun homeworkStateDao(): HomeworkStateDao
    abstract fun noteDao(): NoteDao
    abstract fun teacherNoteDao(): TeacherNoteDao
    abstract fun subjectConfigDao(): SubjectConfigDao
    abstract fun gradeHistoryDao(): GradeHistoryDao
    abstract fun bellDao(): BellDao
    abstract fun syncMetaDao(): SyncMetaDao
    abstract fun archiveDao(): ArchiveDao

    companion object {
        fun build(context: Context): CshoDatabase =
            Room.databaseBuilder(context, CshoDatabase::class.java, AppConfig.DB_NAME)
                .fallbackToDestructiveMigration()
                .build()
    }
}

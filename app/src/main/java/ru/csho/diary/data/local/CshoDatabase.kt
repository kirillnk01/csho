package ru.csho.diary.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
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
        /**
         * 1 -> 2: в `grades` добавлены `previousValue` и `isDeleted`.
         * Пересоздаём таблицу, чтобы схема совпала со свежей (без DEFAULT).
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grades_new` (
                        `id` TEXT NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `subjectGuid` TEXT NOT NULL,
                        `journalGuid` TEXT NOT NULL,
                        `teacher` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `value` INTEGER NOT NULL,
                        `weight` REAL NOT NULL,
                        `typeName` TEXT NOT NULL,
                        `comment` TEXT NOT NULL,
                        `isNew` INTEGER NOT NULL,
                        `seen` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `previousValue` INTEGER,
                        `isDeleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `grades_new` (
                        `id`, `accountId`, `subject`, `subjectGuid`, `journalGuid`,
                        `teacher`, `date`, `value`, `weight`, `typeName`, `comment`,
                        `isNew`, `seen`, `createdAt`, `previousValue`, `isDeleted`
                    )
                    SELECT
                        `id`, `accountId`, `subject`, `subjectGuid`, `journalGuid`,
                        `teacher`, `date`, `value`, `weight`, `typeName`, `comment`,
                        `isNew`, `seen`, `createdAt`, NULL, 0
                    FROM `grades`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `grades`")
                db.execSQL("ALTER TABLE `grades_new` RENAME TO `grades`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_grades_accountId_subjectGuid` " +
                        "ON `grades` (`accountId`, `subjectGuid`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_grades_accountId_date` " +
                        "ON `grades` (`accountId`, `date`)",
                )
            }
        }

        /**
         * 2 -> 3: у аккаунтов появляется `guidHash` для поиска по зашифрованному
         * `guid`. Сами значения перешифровываются в [AccountStore.ensureMigrated]
         * при первом чтении, поэтому здесь только добавляем колонку и индекс.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `accounts_new` (
                        `guid` TEXT NOT NULL,
                        `guidHash` TEXT NOT NULL,
                        `apikey` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `grade` TEXT NOT NULL,
                        `school` TEXT NOT NULL,
                        `schoolGuid` TEXT NOT NULL,
                        `schoolId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `sex` TEXT NOT NULL,
                        `sid` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`guid`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `accounts_new` (
                        `guid`, `guidHash`, `apikey`, `name`, `grade`, `school`,
                        `schoolGuid`, `schoolId`, `role`, `sex`, `sid`, `sessionId`,
                        `active`, `addedAt`
                    )
                    SELECT
                        `guid`, '', `apikey`, `name`, `grade`, `school`,
                        `schoolGuid`, `schoolId`, `role`, `sex`, `sid`, `sessionId`,
                        `active`, `addedAt`
                    FROM `accounts`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `accounts`")
                db.execSQL("ALTER TABLE `accounts_new` RENAME TO `accounts`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_accounts_guidHash` " +
                        "ON `accounts` (`guidHash`)",
                )
            }
        }

        fun build(context: Context): CshoDatabase =
            Room.databaseBuilder(context, CshoDatabase::class.java, AppConfig.DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

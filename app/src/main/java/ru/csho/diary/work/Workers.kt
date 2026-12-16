package ru.csho.diary.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import ru.csho.diary.CshoApp
import ru.csho.diary.core.AppConfig
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.core.Notifications
import ru.csho.diary.data.local.toDomain
import ru.csho.diary.domain.QuarterResults
import ru.csho.diary.domain.model.HomeworkStatus
import java.time.LocalTime
import java.util.concurrent.TimeUnit

private val networkConstraint = Constraints.Builder()
    .setRequiredNetworkType(NetworkType.CONNECTED)
    .build()

object WorkScheduler {
    fun scheduleAll(context: Context) {
        val manager = WorkManager.getInstance(context)

        val grades = PeriodicWorkRequestBuilder<GradesWorker>(15, TimeUnit.MINUTES)
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()
        manager.enqueueUniquePeriodicWork(AppConfig.WORK_GRADES, ExistingPeriodicWorkPolicy.KEEP, grades)

        val homework = PeriodicWorkRequestBuilder<HomeworkWorker>(6, TimeUnit.HOURS)
            .setConstraints(networkConstraint)
            .build()
        manager.enqueueUniquePeriodicWork(AppConfig.WORK_HOMEWORK, ExistingPeriodicWorkPolicy.UPDATE, homework)

        val schedule = PeriodicWorkRequestBuilder<ScheduleWorker>(12, TimeUnit.HOURS)
            .setConstraints(networkConstraint)
            .build()
        manager.enqueueUniquePeriodicWork(AppConfig.WORK_SCHEDULE, ExistingPeriodicWorkPolicy.UPDATE, schedule)

        val results = PeriodicWorkRequestBuilder<QuarterResultsWorker>(12, TimeUnit.HOURS)
            .build()
        manager.enqueueUniquePeriodicWork(AppConfig.WORK_RESULTS, ExistingPeriodicWorkPolicy.UPDATE, results)
        // Сразу проверяем итоги четверти при запуске: если окно уже открыто,
        // уведомление придёт без ожидания периодического воркера.
        manager.enqueueUniqueWork(
            "${AppConfig.WORK_RESULTS}-now",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<QuarterResultsWorker>().build(),
        )

        val backup = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
            .build()
        manager.enqueueUniquePeriodicWork(AppConfig.WORK_BACKUP, ExistingPeriodicWorkPolicy.KEEP, backup)
    }

    fun runGradesNow(context: Context) {
        WorkManager.getInstance(context).enqueue(
            androidx.work.OneTimeWorkRequestBuilder<GradesWorker>()
                .setConstraints(networkConstraint)
                .build(),
        )
    }

    fun runBackupNow(context: Context) {
        WorkManager.getInstance(context).enqueue(
            androidx.work.OneTimeWorkRequestBuilder<BackupWorker>().build(),
        )
    }
}

class GradesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = CshoApp.graph ?: return Result.success()
        if (graph.auth.currentBlocking() == null) return Result.success()
        if (!graph.network.isCurrentlyOnline()) return Result.success()
        val settings = graph.settings.current()
        if (!settings.notificationsEnabled) return Result.success()
        val now = LocalTime.now()
        if (now.hour < settings.gradeNotifyHour ||
            (now.hour == settings.gradeNotifyHour && now.minute < settings.gradeNotifyMinute)
        ) {
            return Result.success()
        }
        val before = graph.diary.allGrades().first()
        val beforeById = before.associateBy { it.id }
        val result = graph.diary.syncEverything()
        if (!result.success) return Result.success()
        val after = graph.diary.allGrades().first()
        val newMarks = after.filter { grade ->
            val old = beforeById[grade.id]
            when {
                old == null -> grade.isNew
                old.isDeleted != grade.isDeleted -> true
                old.value != grade.value -> true
                old.previousValue != grade.previousValue -> true
                else -> false
            }
        }
        if (newMarks.isNotEmpty()) {
            graph.auth.currentBlocking()?.let { account ->
                graph.settings.markGradesNotified(account.guid, newMarks.last().id)
            }
            // Время жизни — из настроек; уникальный id у каждой оценки, чтобы
            // несколько новых отметок не перезаписывали друг друга.
            Notifications.notifyGrades(applicationContext, newMarks, settings.gradeNotificationTimeoutSec)
        }
        return Result.success()
    }
}

/**
 * Уведомление «Итоги четверти готовы» в конце четверти (около 30-го числа).
 * Приходит один раз за период на аккаунт.
 */
class QuarterResultsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = CshoApp.graph ?: return Result.success()
        val account = graph.auth.currentBlocking() ?: return Result.success()
        val settings = graph.settings.current()
        val periods = graph.db.periodDao().observeAll(account.guid).first().map { it.toDomain() }
        val info = QuarterResults.current(periods, DateTools.today()) ?: return Result.success()
        if (graph.settings.resultsNotified(account.guid, info.period.sysGuid)) return Result.success()
        if (!settings.notificationsEnabled) return Result.success()
        Notifications.quarterResults(applicationContext, info)
        graph.settings.markResultsNotified(account.guid, info.period.sysGuid)
        return Result.success()
    }
}

class HomeworkWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = CshoApp.graph ?: return Result.success()
        val account = graph.auth.currentBlocking() ?: return Result.success()
        val settings = graph.settings.current()
        if (!settings.remindHomework) return Result.success()
        if (!graph.network.isCurrentlyOnline()) return Result.success()
        val result = graph.diary.syncEverything()
        if (!result.success) return Result.success()

        val today = DateTools.todayString()
        val tomorrow = DateTools.format(DateTools.tomorrow())
        val lessons = graph.db.lessonDao().range(account.guid, today, tomorrow)
        val states = graph.db.homeworkStateDao().observeAll(account.guid).first().associateBy { it.lessonId }
        val pending = lessons.filter { lesson ->
            lesson.homework.isNotBlank() &&
                (states[lesson.id]?.status ?: 0) != HomeworkStatus.DONE.code
        }
        if (pending.isEmpty()) return Result.success()
        val now = LocalTime.now()
        if (now.hour < settings.remindHour) return Result.success()
        val preview = pending.take(4).joinToString("\n") { lesson ->
            "${lesson.subject}: ${lesson.homework.take(80)}"
        }
        Notifications.homework(applicationContext, pending.size, preview)
        return Result.success()
    }
}

class ScheduleWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = CshoApp.graph ?: return Result.success()
        val account = graph.auth.currentBlocking() ?: return Result.success()
        val settings = graph.settings.current()
        if (!graph.network.isCurrentlyOnline()) return Result.success()
        graph.diary.syncEverything()

        val today = DateTools.todayString()
        val lessons = graph.db.lessonDao().day(account.guid, today)
        if (lessons.isEmpty()) return Result.success()

        val first = lessons.firstOrNull()
        val text = buildString {
            append("${lessons.size} ${FormatTools.plural(lessons.size, "урок", "урока", "уроков")}")
            if (first != null) {
                append(" • первый в ${first.timeBegin.ifBlank { "—" }}: ${first.subject}")
            }
            if (settings.holidayName.isNotBlank() && settings.holidayDate.isNotBlank()) {
                DateTools.parseDate(settings.holidayDate)?.let { date ->
                    val days = DateTools.daysBetween(java.time.LocalDate.now(), date)
                    if (days in 0..30) {
                        append("\nДо ${settings.holidayName.lowercase()}: $days дн.")
                    }
                }
            }
        }
        Notifications.schedule(applicationContext, text)
        return Result.success()
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = CshoApp.graph ?: return Result.success()
        if (graph.settings.current().autoBackup) {
            graph.backup.autoBackup()
        }
        return Result.success()
    }
}

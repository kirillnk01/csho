package ru.csho.diary.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.csho.diary.MainActivity
import ru.csho.diary.R
import ru.csho.diary.domain.model.Grade

object Notifications {

    /** Сводка группы оценок. Отдельный id, чтобы не затирать сами отметки. */
    private const val GRADES_SUMMARY_ID = 1001

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            Triple(AppConfig.NOTIFICATION_CHANNEL_GRADES, "Новые оценки", "Уведомления о новых оценках"),
            Triple(
                AppConfig.NOTIFICATION_CHANNEL_GRADES_V2,
                "Новые оценки",
                "Каждая новая отметка отдельным уведомлением",
            ),
            Triple(AppConfig.NOTIFICATION_CHANNEL_HOMEWORK, "Домашние задания", "Напоминания о домашней работе"),
            Triple(AppConfig.NOTIFICATION_CHANNEL_SCHEDULE, "Расписание", "Изменения расписания и первый урок"),
            Triple(AppConfig.NOTIFICATION_CHANNEL_REMINDERS, "Напоминания", "Личные напоминания и дедлайны"),
        ).forEach { (id, name, description) ->
            // Канал оценок делаем HIGH: иначе Android показывает только
            // последнюю отметку в шторке без всплывающего уведомления.
            val importance = if (id == AppConfig.NOTIFICATION_CHANNEL_GRADES_V2) {
                NotificationManager.IMPORTANCE_HIGH
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }
            val channel = NotificationChannel(id, name, importance).apply {
                this.description = description
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun notify(
        context: Context,
        channel: String,
        id: Int,
        title: String,
        text: String,
        bigText: String = text,
        timeoutSec: Int = 0,
        group: String? = null,
        deepLink: String = "chso://grades",
    ) {
        if (!canPost(context)) return
        val pending = contentIntent(context, id, deepLink)
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (timeoutSec > 0) {
            // `0` означает «не скрывать»: вызывать setTimeoutAfter(0) нельзя.
            builder.setTimeoutAfter(timeoutSec * 1000L)
        }
        if (group != null) builder.setGroup(group)
        runCatching {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        }
    }

    /**
     * Оценки: каждый новый балл — своё уведомление со своим id, объединённые
     * в группу. Раньше все оценки шли с одним id 1001 и перезаписывали друг
     * друга, поэтому из двух и более новых оценок оставалась одна.
     */
    fun notifyGrades(context: Context, grades: List<Grade>, timeoutSec: Int) {
        if (grades.isEmpty() || !canPost(context)) return
        val manager = NotificationManagerCompat.from(context)
        val shown = grades.takeLast(8)
        shown.forEach { grade ->
            val title: String
            val shortText: String
            val content = when {
                grade.isDeleted -> {
                    title = "Оценка убрана"
                    shortText = "${grade.subject}: оценка ${grade.value} была убрана"
                    buildString {
                        append(shortText)
                        if (grade.date.isNotBlank()) append("\n").append(grade.date)
                    }
                }
                grade.previousValue != null -> {
                    title = "Оценка исправлена"
                    shortText = "${grade.subject}: оценка исправлена с ${grade.previousValue} на ${grade.value}"
                    buildString {
                        append(shortText)
                        if (grade.date.isNotBlank()) append("\n").append(grade.date)
                    }
                }
                else -> {
                    title = "Новая оценка: ${grade.value}"
                    shortText = "${grade.subject} · ${grade.date}"
                    buildString {
                        append(grade.subject)
                        append(" — ")
                        append(grade.value)
                        if (grade.date.isNotBlank()) append("\n").append(grade.date)
                    }
                }
            }
            val builder = NotificationCompat.Builder(context, AppConfig.NOTIFICATION_CHANNEL_GRADES_V2)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(shortText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setContentIntent(contentIntent(context, gradeNotificationId(grade)))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setGroup(AppConfig.NOTIFICATION_GROUP_GRADES)
            if (timeoutSec > 0) builder.setTimeoutAfter(timeoutSec * 1000L)
            runCatching { manager.notify(gradeNotificationId(grade), builder.build()) }
        }
        // Сводка группы: в свёрнутом виде показывает «N новых оценок», сами
        // отметки остаются отдельными строками и не затираются.
        val summaryText = shown.takeLast(3).joinToString(" · ") { grade ->
            when {
                grade.isDeleted -> "${grade.subject}: ${grade.value} убрана"
                grade.previousValue != null -> "${grade.subject}: ${grade.previousValue} → ${grade.value}"
                else -> "${grade.subject}: ${grade.value}"
            }
        }
        val summary = NotificationCompat.Builder(context, AppConfig.NOTIFICATION_CHANNEL_GRADES_V2)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(
                if (shown.size == 1) "Новая оценка" else "Новые оценки: ${shown.size}",
            )
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText))
            .setGroup(AppConfig.NOTIFICATION_GROUP_GRADES)
            .setGroupSummary(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, GRADES_SUMMARY_ID))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (timeoutSec > 0) summary.setTimeoutAfter(timeoutSec * 1000L)
        runCatching { manager.notify(GRADES_SUMMARY_ID, summary.build()) }
    }

    /** Стабильный, но разный для каждой оценки id (в пределах int). */
    fun gradeNotificationId(grade: Grade): Int {
        val raw = (grade.id + "|" + grade.subject + "|" + grade.date).hashCode()
        return 3000 + (raw and 0x3FFFFFFF)
    }

    fun homework(context: Context, count: Int, preview: String) {
        notify(
            context,
            AppConfig.NOTIFICATION_CHANNEL_HOMEWORK,
            1002,
            "Домашняя работа: $count",
            preview,
            preview,
        )
    }

    fun schedule(context: Context, text: String) {
        notify(
            context,
            AppConfig.NOTIFICATION_CHANNEL_SCHEDULE,
            1003,
            "Расписание на сегодня",
            text,
            text,
        )
    }

    fun reminder(context: Context, id: Int, title: String, text: String) {
        notify(context, AppConfig.NOTIFICATION_CHANNEL_REMINDERS, 2000 + id, title, text, text)
    }

    /** Итоги четверти: один раз за период, ссылка ведёт на экран «Итоги и табель». */
    fun quarterResults(context: Context, info: ru.csho.diary.domain.QuarterResultsInfo) {
        notify(
            context,
            AppConfig.NOTIFICATION_CHANNEL_REMINDERS,
            1004,
            info.title,
            info.text,
            info.text,
            deepLink = info.url,
        )
    }

    /** Есть ли разрешение на уведомления (Android 13+). */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun contentIntent(context: Context, id: Int, deepLink: String = "chso://grades"): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = android.net.Uri.parse(deepLink)
        }
        return PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

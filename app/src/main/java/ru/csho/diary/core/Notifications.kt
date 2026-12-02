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

object Notifications {
    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            Triple(AppConfig.NOTIFICATION_CHANNEL_GRADES, "Новые оценки", "Уведомления о новых оценках"),
            Triple(AppConfig.NOTIFICATION_CHANNEL_HOMEWORK, "Домашние задания", "Напоминания о домашней работе"),
            Triple(AppConfig.NOTIFICATION_CHANNEL_SCHEDULE, "Расписание", "Изменения расписания и первый урок"),
            Triple(AppConfig.NOTIFICATION_CHANNEL_REMINDERS, "Напоминания", "Личные напоминания и дедлайны"),
        ).forEach { (id, name, description) ->
            val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                this.description = description
                enableVibration(true)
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
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    fun grades(context: Context, count: Int, latest: String) {
        notify(
            context,
            AppConfig.NOTIFICATION_CHANNEL_GRADES,
            1001,
            if (count == 1) "Новая оценка" else "Новые оценки: $count",
            latest,
            latest,
        )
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
}

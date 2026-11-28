package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.RoutineItem
import java.time.LocalDate
import java.time.LocalTime

private const val REMINDER_CHANNEL_ID = "mewtime_class_reminders"

object ReminderScheduler {
    private val notifiedKeys = mutableSetOf<String>()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Checks whether any class for today starts in `remindMinutes` and returns the alert message if newly triggered.
     */
    fun checkDueReminder(
        context: Context,
        routines: List<RoutineItem>,
        remindMinutes: Long,
    ): String? {
        val today = LocalDate.now()
        val dow = today.dayOfWeek.toMewIndex().toLong()
        val dateKey = today.toString()
        val now = LocalTime.now()
        val nowMin = now.hour * 60 + now.minute

        for (r in routines) {
            if (r.dayOfWeek != dow) continue
            val parts = r.startTime.split(":")
            if (parts.size != 2) continue
            val h = parts[0].toIntOrNull() ?: continue
            val m = parts[1].toIntOrNull() ?: continue
            val alertAt = (((h * 60 + m - remindMinutes.toInt()) % 1440) + 1440) % 1440
            if (nowMin != alertAt) continue

            val key = "$dateKey:${r.id}:$remindMinutes"
            if (!notifiedKeys.add(key)) continue

            val msg = "${r.subject} starts at ${formatTime12h(r.startTime)} ($remindMinutes min left)"
            postNotificationIfAllowed(context, r.id.hashCode(), msg)
            return msg
        }
        return null
    }

    private fun postNotificationIfAllowed(context: Context, notifId: Int, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MewTime 🐱")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }
}

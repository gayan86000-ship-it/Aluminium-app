package com.example

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.example.data.local.BusinessReminderEntity

object ReminderNotificationScheduler {
    private const val CHANNEL_ID = "bizflow_business_reminders"

    fun schedule(context: Context, reminder: BusinessReminderEntity) {
        if (reminder.isCompleted || reminder.dueAtMillis <= System.currentTimeMillis()) {
            cancel(context, reminder.id)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = alarmIntent(context, reminder)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.dueAtMillis, pendingIntent)
    }

    fun cancel(context: Context, reminderId: Long) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            data = Uri.parse(reminderPendingIntentData(reminderId))
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun alarmIntent(context: Context, reminder: BusinessReminderEntity): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            data = Uri.parse(reminderPendingIntentData(reminder.id))
            putExtra("reminder_id", reminder.id)
            putExtra("reminder_title", reminder.title)
            putExtra("reminder_description", reminder.description)
            putExtra("business_id", reminder.businessId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun channelId() = CHANNEL_ID
}

/**
 * PendingIntent identity includes Intent data. Long.hashCode() alone can collide
 * for distinct reminder IDs, causing one reminder to replace or cancel another.
 */
internal fun reminderPendingIntentData(reminderId: Long): String =
    "bizflow-reminder://reminder/$reminderId"

/**
 * SQLite-generated reminder IDs remain within the Int range in normal app use.
 * Using the low 32 bits avoids the much more frequent XOR collisions from Long.hashCode().
 */
internal fun reminderNotificationId(reminderId: Long): Int = reminderId.toInt()

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    ReminderNotificationScheduler.channelId(),
                    "Business reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Notifications for scheduled BizFlow business reminders." }
            )
        }

        val title = intent.getStringExtra("reminder_title").orEmpty().ifBlank { "Business reminder" }
        val description = intent.getStringExtra("reminder_description").orEmpty()
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, ReminderNotificationScheduler.channelId())
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(description.ifBlank { "You have a scheduled business reminder." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(description.ifBlank { "You have a scheduled business reminder." }))
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        NotificationManagerCompat.from(context).notify(reminderNotificationId(intent.getLongExtra("reminder_id", 0L)), notification)
    }
}

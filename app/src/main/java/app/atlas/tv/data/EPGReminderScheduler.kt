package app.atlas.tv.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.atlas.tv.MainActivity
import app.atlas.tv.R

object EPGReminderScheduler {
    private const val CHANNEL_ID = "atlas_epg_reminders"
    private const val EXTRA_CHANNEL = "channel_name"
    private const val EXTRA_PROGRAMME = "programme_title"

    fun schedule(context: Context, reminder: EPGReminder) {
        if (reminder.id.isBlank() || reminder.startUnix <= 0L) return
        val programmeStart = reminder.startUnix * 1000L
        val now = System.currentTimeMillis()
        if (programmeStart <= now) return
        val triggerAt = (programmeStart - 5 * 60 * 1000L).coerceAtLeast(now + 1_000L)
        val intent = Intent(context, EPGReminderReceiver::class.java).apply {
            putExtra(EXTRA_CHANNEL, reminder.channelName)
            putExtra(EXTRA_PROGRAMME, reminder.programmeTitle)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
    }

    fun cancel(context: Context, reminderId: String) {
        if (reminderId.isBlank()) return
        val intent = Intent(context, EPGReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pending)
        pending.cancel()
    }

    internal fun showNotification(context: Context, channelName: String, programmeTitle: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Atlas TV Reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Yaklaşan program")
            .setContentText("$channelName • $programmeTitle 5 dakika içinde başlayacak")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$channelName kanalında $programmeTitle yaklaşık 5 dakika içinde başlayacak."))
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify((channelName + programmeTitle).hashCode(), notification) }
    }
}

class EPGReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val channel = intent.getStringExtra("channel_name").orEmpty()
        val programme = intent.getStringExtra("programme_title").orEmpty()
        if (channel.isNotBlank() && programme.isNotBlank()) {
            EPGReminderScheduler.showNotification(context, channel, programme)
        }
    }
}

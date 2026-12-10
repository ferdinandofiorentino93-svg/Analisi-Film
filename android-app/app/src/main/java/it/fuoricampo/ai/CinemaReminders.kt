package it.fuoricampo.ai

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * A reminder for a screening selected by the user. Times are stored as epoch
 * milliseconds in the phone's local timezone; no cinema location is uploaded.
 */
data class CinemaReminder(
    val id: String,
    val filmTitle: String,
    val cinemaName: String,
    val startsAtMillis: Long,
    val notifyAtMillis: Long
) {
    val minutesBefore: Int
        get() = ((startsAtMillis - notifyAtMillis) / 60_000L).toInt().coerceAtLeast(0)
}

class CinemaReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarms = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(reminder: CinemaReminder) {
        val now = System.currentTimeMillis()
        if (reminder.startsAtMillis <= now) return
        // If Android was rebooted after the reminder time but before the screening,
        // notify as soon as possible instead of silently losing the reminder.
        val fireAt = maxOf(reminder.notifyAtMillis, now + 5_000L)
        val pendingIntent = reminderPendingIntent(appContext, reminder)
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            fireAt,
            pendingIntent
        )
    }

    fun cancel(reminder: CinemaReminder) {
        val intent = Intent(appContext, CinemaReminderReceiver::class.java)
            .putExtra(EXTRA_REMINDER_ID, reminder.id)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarms.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    companion object {
        const val CHANNEL_ID = "alfred_cinema_reminders"
        const val PREFS_NAME = "fuori_campo_ai"
        const val PREFS_KEY = "cinema_reminders"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_FILM_TITLE = "film_title"
        const val EXTRA_CINEMA_NAME = "cinema_name"
        const val EXTRA_STARTS_AT = "starts_at"
        const val EXTRA_MINUTES_BEFORE = "minutes_before"

        private fun reminderPendingIntent(
            context: Context,
            reminder: CinemaReminder
        ): PendingIntent {
            val intent = Intent(context, CinemaReminderReceiver::class.java).apply {
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(EXTRA_FILM_TITLE, reminder.filmTitle)
                putExtra(EXTRA_CINEMA_NAME, reminder.cinemaName)
                putExtra(EXTRA_STARTS_AT, reminder.startsAtMillis)
                putExtra(EXTRA_MINUTES_BEFORE, reminder.minutesBefore)
            }
            return PendingIntent.getBroadcast(
                context,
                reminder.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun encode(reminders: List<CinemaReminder>): String = JSONArray().apply {
            reminders.forEach { reminder ->
                put(
                    JSONObject()
                        .put("id", reminder.id)
                        .put("filmTitle", reminder.filmTitle)
                        .put("cinemaName", reminder.cinemaName)
                        .put("startsAtMillis", reminder.startsAtMillis)
                        .put("notifyAtMillis", reminder.notifyAtMillis)
                )
            }
        }.toString()

        fun decode(raw: String?): List<CinemaReminder> = try {
            val array = JSONArray(raw ?: "[]")
            (0 until array.length()).mapNotNull { index ->
                val row = array.optJSONObject(index) ?: return@mapNotNull null
                val id = row.optString("id")
                val title = row.optString("filmTitle")
                val cinema = row.optString("cinemaName")
                val startsAt = row.optLong("startsAtMillis")
                val notifyAt = row.optLong("notifyAtMillis")
                if (id.isBlank() || title.isBlank() || cinema.isBlank() || startsAt <= 0L) {
                    null
                } else {
                    CinemaReminder(id, title, cinema, startsAt, notifyAt)
                }
            }.filter { it.startsAtMillis > System.currentTimeMillis() }
        } catch (_: Exception) {
            emptyList()
        }

        fun rescheduleSaved(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            decode(prefs.getString(PREFS_KEY, "[]")).forEach {
                CinemaReminderScheduler(context).schedule(it)
            }
        }

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Promemoria cinema",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avvisi per le proiezioni salvate in Alfred."
            }
            manager.createNotificationChannel(channel)
        }
    }
}

class CinemaReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        CinemaReminderScheduler.createNotificationChannel(context)
        val filmTitle = intent.getStringExtra(CinemaReminderScheduler.EXTRA_FILM_TITLE).orEmpty()
        val cinemaName = intent.getStringExtra(CinemaReminderScheduler.EXTRA_CINEMA_NAME).orEmpty()
        val startAt = intent.getLongExtra(CinemaReminderScheduler.EXTRA_STARTS_AT, 0L)
        val minutesBefore = intent.getIntExtra(CinemaReminderScheduler.EXTRA_MINUTES_BEFORE, 0)
        if (filmTitle.isBlank() || cinemaName.isBlank() || startAt <= 0L) return

        val notificationId = intent.getStringExtra(CinemaReminderScheduler.EXTRA_REMINDER_ID)?.hashCode()
            ?: filmTitle.hashCode()
        val openApp = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val timeText = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALY)
            .format(java.util.Date(startAt))
        val lead = if (minutesBefore > 0) "Tra $minutesBefore minuti" else "È il momento"
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CinemaReminderScheduler.CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("$lead: $filmTitle")
            .setContentText("$cinemaName · inizio alle $timeText")
            .setStyle(
                Notification.BigTextStyle().bigText(
                    "$lead: $filmTitle al $cinemaName. La proiezione è prevista alle $timeText."
                )
            )
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }
}

class CinemaReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            CinemaReminderScheduler.rescheduleSaved(context)
        }
    }
}

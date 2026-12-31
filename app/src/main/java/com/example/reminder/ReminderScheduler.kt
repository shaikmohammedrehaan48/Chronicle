package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import com.example.data.local.JournalEntryEntity
import com.example.data.model.MoneyDirection

object ReminderScheduler {
    const val CHANNEL_ID = "chronicle_reminders_channel"
    const val EXTRA_ENTRY_ID = "extra_entry_id"
    const val EXTRA_DATE_EPOCH_DAY = "extra_date_epoch_day"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_ENTRY_TYPE = "extra_entry_type"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val existing = manager.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.reminder_channel_name),
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = context.getString(R.string.reminder_channel_desc)
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }
    }

    fun schedule(context: Context, entry: JournalEntryEntity) {
        val triggerAt = entry.reminderAtMillis ?: return
        if (!entry.isReminderActive || triggerAt <= System.currentTimeMillis()) {
            cancel(context, entry.id)
            return
        }
        runCatching {
            ensureChannel(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = buildPendingIntent(context, entry)

            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
            } else {
                true
            }
            try {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            } catch (_: SecurityException) {
                runCatching {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            }
        }
    }

    fun cancel(context: Context, entryId: Long) {
        runCatching {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCodeFor(entryId),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, entry: JournalEntryEntity): PendingIntent {
        val snippet = buildString {
            if (entry.moneyAmount != null && entry.moneyDirection != null) {
                val verb = if (entry.moneyDirection == MoneyDirection.RECEIVED) "Received" else "Spent"
                append(verb)
                append(" ")
                append(com.example.util.DateUtils.formatCurrency(entry.moneyAmount))
                if (entry.body.isNotBlank()) append(", ")
            }
            if (entry.body.isNotBlank()) {
                append(entry.body.take(120))
            }
        }
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ENTRY_ID, entry.id)
            putExtra(EXTRA_DATE_EPOCH_DAY, entry.dateEpochDay)
            putExtra(EXTRA_TITLE, entry.title.ifBlank { entry.type.label })
            putExtra(EXTRA_BODY, snippet)
            putExtra(EXTRA_ENTRY_TYPE, entry.type.label)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(entry.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun requestCodeFor(entryId: Long): Int = (entryId xor (entryId ushr 32)).toInt()
}

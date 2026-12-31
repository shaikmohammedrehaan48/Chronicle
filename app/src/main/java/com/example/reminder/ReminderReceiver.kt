package com.example.reminder

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ChronicleDatabase
import com.example.data.model.RecurrenceRule
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entryId = intent.getLongExtra(ReminderScheduler.EXTRA_ENTRY_ID, -1L)
        val dateEpochDay = intent.getLongExtra(ReminderScheduler.EXTRA_DATE_EPOCH_DAY, -1L)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: context.getString(R.string.app_name)
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY).orEmpty()
        val entryType = intent.getStringExtra(ReminderScheduler.EXTRA_ENTRY_TYPE) ?: "Reminder"

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            ReminderScheduler.ensureChannel(context)

            val requestCode = ReminderScheduler.requestCodeFor(entryId)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ReminderScheduler.EXTRA_DATE_EPOCH_DAY, dateEpochDay)
                putExtra(ReminderScheduler.EXTRA_ENTRY_ID, entryId)
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                requestCode,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val displayBody = body.ifBlank { "$entryType reminder from your calendar" }
            val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_reminder)
                .setContentTitle("$entryType: $title")
                .setContentText(displayBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val notificationId = if (entryId > 0L) requestCode else System.currentTimeMillis().toInt()
            manager?.notify(notificationId, notification)
        }

        // Advance recurring reminders to their next occurrence, or deactivate one-shot reminders
        if (entryId > 0L) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching {
                        val dao = ChronicleDatabase.getInstance(appContext).chronicleDao()
                        val now = System.currentTimeMillis()
                        val entry = dao.getEntryEntityById(entryId)
                        val currentTrigger = entry?.reminderAtMillis
                        if (entry != null && entry.isReminderActive &&
                            entry.recurrence != RecurrenceRule.NONE && currentTrigger != null
                        ) {
                            val nextTrigger = DateUtils.nextOccurrenceMillis(currentTrigger, entry.recurrence, now)
                            if (nextTrigger != null) {
                                dao.updateReminderSchedule(entryId, nextTrigger, now)
                                ReminderScheduler.schedule(
                                    appContext,
                                    entry.copy(reminderAtMillis = nextTrigger, isReminderActive = true)
                                )
                                return@runCatching
                            }
                        }
                        dao.deactivateReminder(entryId, now)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

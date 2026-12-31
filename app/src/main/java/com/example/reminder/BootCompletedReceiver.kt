package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.ChronicleDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    val dao = ChronicleDatabase.getInstance(appContext).chronicleDao()
                    val upcoming = dao.getUpcomingReminders(System.currentTimeMillis())
                    upcoming.forEach { entry ->
                        ReminderScheduler.schedule(appContext, entry)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

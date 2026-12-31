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
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = ChronicleDatabase.getInstance(context).chronicleDao()
                val upcoming = dao.getUpcomingReminders(System.currentTimeMillis())
                upcoming.forEach { entry ->
                    ReminderScheduler.schedule(context, entry)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

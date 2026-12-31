package com.example

import android.app.Application
import com.example.data.local.ChronicleDatabase
import com.example.data.preferences.SecurityPreferences
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.EntryRepository
import com.example.data.security.LocalCrashLog
import com.example.reminder.ReminderScheduler
import com.example.work.OrphanCleanupWorker

class ChronicleApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching { LocalCrashLog.install(this) }
        runCatching { ReminderScheduler.ensureChannel(this) }
        container = AppContainer(this)
        runCatching { OrphanCleanupWorker.schedulePeriodic(this) }
    }
}

class AppContainer(app: Application) {
    private val database: ChronicleDatabase by lazy { ChronicleDatabase.getInstance(app) }
    val entryRepository: EntryRepository by lazy { EntryRepository(app, database.chronicleDao()) }
    val themePreferences: ThemePreferences by lazy { ThemePreferences(app) }
    val securityPreferences: SecurityPreferences by lazy { SecurityPreferences(app) }
}

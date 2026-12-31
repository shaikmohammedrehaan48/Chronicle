package com.example

import android.app.Application
import com.example.data.local.ChronicleDatabase
import com.example.data.preferences.SecurityPreferences
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.EntryRepository
import com.example.reminder.ReminderScheduler

class ChronicleApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureChannel(this)
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    private val database: ChronicleDatabase = ChronicleDatabase.getInstance(app)
    val entryRepository: EntryRepository = EntryRepository(app, database.chronicleDao())
    val themePreferences: ThemePreferences = ThemePreferences(app)
    val securityPreferences: SecurityPreferences = SecurityPreferences(app)
}

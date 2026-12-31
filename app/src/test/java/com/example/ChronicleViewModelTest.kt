package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChronicleDatabase
import com.example.data.model.EntryType
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import com.example.data.preferences.SecurityPreferences
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.EntryRepository
import com.example.ui.ChronicleViewModel
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChronicleViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: ChronicleDatabase
    private lateinit var repository: EntryRepository
    private lateinit var themePrefs: ThemePreferences
    private lateinit var secFile: File
    private lateinit var secScope: CoroutineScope
    private lateinit var securityPrefs: SecurityPreferences
    private lateinit var viewModel: ChronicleViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ChronicleDatabase::class.java)
            .allowMainThreadQueries()
            .setTransactionExecutor { it.run() }
            .setQueryExecutor { it.run() }
            .build()
        repository = EntryRepository(context, db.chronicleDao())
        themePrefs = ThemePreferences(context)
        secFile = File.createTempFile("chronicle_vm_sec_", ".preferences_pb")
        secScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = secScope) { secFile }
        securityPrefs = SecurityPreferences(context, store)
        viewModel = ChronicleViewModel(repository, themePrefs, securityPrefs)
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        secScope.cancel()
        db.close()
        secFile.delete()
        Dispatchers.resetMain()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: suspend () -> Boolean) {
        withTimeout(timeoutMs) {
            while (!predicate()) {
                kotlinx.coroutines.delay(15)
            }
        }
    }

    @Test
    fun `saveComposer validates empty entry, invalid money amount, and past reminder`() {
        viewModel.openNewEntry(EntryType.NOTE)
        viewModel.saveComposer()
        assertNotNull(viewModel.composerState.value?.errorMessage)

        viewModel.openNewEntry(EntryType.MONEY)
        viewModel.updateComposer { it.copy(moneyAmountText = "0", moneyDirection = MoneyDirection.SPENT) }
        viewModel.saveComposer()
        assertNotNull(viewModel.composerState.value?.errorMessage)

        val yesterday = DateUtils.todayEpochDay() - 1
        viewModel.openNewEntry(EntryType.TASK)
        viewModel.updateComposer {
            it.copy(
                title = "Past alert",
                hasReminder = true,
                reminderEpochDay = yesterday,
                reminderHour = 9,
                reminderMinute = 0,
                recurrence = RecurrenceRule.DAILY
            )
        }
        viewModel.saveComposer()
        assertNotNull(viewModel.composerState.value?.errorMessage)
    }

    @Test
    fun `photo-only entry saves cleanly and undoLastDelete restores it`() = runBlocking {
        viewModel.openNewEntry(EntryType.MEMORY)
        viewModel.updateComposer { it.copy(attachmentPath = "/tmp/fake-photo.jpg") }
        viewModel.saveComposer()

        assertNull(viewModel.composerState.value)
        awaitCondition { repository.observeAllEntries().first().size == 1 }
        val saved = repository.observeAllEntries().first().single().entry
        assertEquals("Photo memory", saved.title)
        assertEquals("/tmp/fake-photo.jpg", saved.attachmentPath)

        viewModel.deleteEntry(saved.id)
        awaitCondition { repository.observeAllEntries().first().isEmpty() }

        viewModel.undoLastDelete()
        awaitCondition { repository.observeAllEntries().first().size == 1 }
        assertEquals("Photo memory", repository.observeAllEntries().first().single().entry.title)
    }

    @Test
    fun `PIN lock workflow sets, locks, rejects wrong PIN, and unlocks with matching PIN`() = runBlocking {
        awaitCondition { viewModel.isSecurityLoaded.value }

        viewModel.setAppPin("2580")
        awaitCondition { viewModel.securityState.value.isPinEnabled && viewModel.isUnlocked.value }

        viewModel.lockNowIfEnabled()
        assertFalse(viewModel.isUnlocked.value)

        var wrongResult: Boolean? = null
        viewModel.unlockWithPin("1111") { wrongResult = it }
        awaitCondition { wrongResult != null }
        assertEquals(false, wrongResult)
        assertFalse(viewModel.isUnlocked.value)

        var rightResult: Boolean? = null
        viewModel.unlockWithPin("2580") { rightResult = it }
        awaitCondition { rightResult != null }
        assertEquals(true, rightResult)
        assertTrue(viewModel.isUnlocked.value)

        viewModel.disableAppPin()
        awaitCondition { !viewModel.securityState.value.isPinEnabled }
    }

    @Test
    fun `search filter toggles and clearSearchFilters reset state`() {
        viewModel.updateSearchQuery("rent")
        viewModel.toggleSearchType(EntryType.MONEY)
        viewModel.toggleSearchReminderOnly()
        assertEquals("rent", viewModel.searchFilter.value.query)
        assertEquals(EntryType.MONEY, viewModel.searchFilter.value.type)
        assertTrue(viewModel.searchFilter.value.onlyWithReminder)

        viewModel.clearSearchFilters()
        assertEquals("", viewModel.searchFilter.value.query)
        assertNull(viewModel.searchFilter.value.type)
        assertFalse(viewModel.searchFilter.value.onlyWithReminder)
    }
}

package io.github.mhdzli.jooje.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.CalendarChoice
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.data.JoojeDatabase
import io.github.mhdzli.jooje.data.Prefs
import io.github.mhdzli.jooje.domain.BackupCodec
import io.github.mhdzli.jooje.domain.BackupData
import io.github.mhdzli.jooje.domain.growth.GrowthReference
import io.github.mhdzli.jooje.domain.growth.GrowthTables
import io.github.mhdzli.jooje.reminders.Reminders
import io.github.mhdzli.jooje.ui.format.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReminderSettings(val enabled: Boolean, val intervalMinutes: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = JoojeDatabase.get(app)
    private val prefs = Prefs(app)

    /** WHO tables, loaded from assets on first use and then cached. */
    val growthTables = GrowthTables { path -> app.assets.open(path) }

    /** Null until the first database read finishes, so "no babies yet" is not shown while loading. */
    val babies: StateFlow<List<Baby>?> = db.babyDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val selectedId = MutableStateFlow(prefs.selectedBabyId)

    val baby: StateFlow<Baby?> = combine(babies, selectedId) { list, id ->
        list?.firstOrNull { it.id == id } ?: list?.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** All events of the selected baby, newest first. */
    val events: StateFlow<List<Event>> = baby.flatMapLatest { b ->
        if (b == null) flowOf(emptyList()) else db.eventDao().observeForBaby(b.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Growth measurements of the selected baby, oldest first. */
    val growth: StateFlow<List<Growth>> = baby.flatMapLatest { b ->
        if (b == null) flowOf(emptyList()) else db.growthDao().observeForBaby(b.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _reminders = MutableStateFlow(ReminderSettings(prefs.remindersEnabled, prefs.reminderIntervalMinutes))
    val reminders: StateFlow<ReminderSettings> = _reminders.asStateFlow()

    private val _correctedAge = MutableStateFlow(prefs.correctedAge)
    val correctedAge: StateFlow<Boolean> = _correctedAge.asStateFlow()

    private val _growthReference = MutableStateFlow(prefs.growthReference)
    val growthReference: StateFlow<GrowthReference> = _growthReference.asStateFlow()

    fun setGrowthReference(reference: GrowthReference) {
        prefs.growthReference = reference
        _growthReference.value = reference
    }

    private val _calendar = MutableStateFlow(prefs.calendar)
    val calendar: StateFlow<CalendarChoice> = _calendar.asStateFlow()

    fun setCalendar(choice: CalendarChoice) {
        prefs.calendar = choice
        _calendar.value = choice
        Fmt.calendar = choice
    }

    init {
        Fmt.calendar = prefs.calendar
        // Alarms may be missing after a force-stop or an update; setting them is cheap.
        viewModelScope.launch { reschedule() }
    }

    private suspend fun reschedule() = withContext(Dispatchers.IO) { Reminders.rescheduleAll(getApplication()) }

    fun selectBaby(id: Long) {
        prefs.selectedBabyId = id
        selectedId.value = id
    }

    // --- Babies ---

    fun saveBaby(baby: Baby) = viewModelScope.launch {
        if (baby.id == 0L) {
            selectBaby(db.babyDao().insert(baby))
        } else {
            db.babyDao().update(baby)
        }
    }

    fun deleteBaby(baby: Baby) = viewModelScope.launch {
        Reminders.cancel(getApplication(), baby.id)
        db.babyDao().delete(baby)
    }

    // --- Events ---

    fun saveEvent(event: Event) = viewModelScope.launch {
        if (event.id == 0L) db.eventDao().insert(event) else db.eventDao().update(event)
        if (event.type.isFeed) reschedule()
    }

    fun deleteEvent(event: Event) = viewModelScope.launch {
        db.eventDao().delete(event)
        if (event.type.isFeed) reschedule()
    }

    fun stopTimer(event: Event) = saveEvent(event.copy(endTime = maxOf(System.currentTimeMillis(), event.startTime)))

    // --- Growth ---

    fun saveGrowth(growth: Growth) = viewModelScope.launch {
        if (growth.id == 0L) db.growthDao().insert(growth) else db.growthDao().update(growth)
    }

    fun deleteGrowth(growth: Growth) = viewModelScope.launch { db.growthDao().delete(growth) }

    fun setCorrectedAge(on: Boolean) {
        prefs.correctedAge = on
        _correctedAge.value = on
    }

    // --- Reminders ---

    fun setReminders(enabled: Boolean, intervalMinutes: Int = _reminders.value.intervalMinutes) {
        prefs.remindersEnabled = enabled
        prefs.reminderIntervalMinutes = intervalMinutes
        _reminders.value = ReminderSettings(enabled, intervalMinutes)
        viewModelScope.launch { reschedule() }
    }

    // --- Backup ---

    suspend fun exportBackup(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val data = BackupData(db.babyDao().getAll(), db.eventDao().getAll(), db.growthDao().getAll())
            val json = BackupCodec.encode(data, System.currentTimeMillis())
            val out = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                ?: error("Cannot open file")
            out.bufferedWriter().use { it.write(json) }
            data.events.size
        }
    }

    /** Replaces all data. The file is fully parsed and validated before anything is deleted. */
    suspend fun importBackup(uri: Uri): Result<BackupData> = withContext(Dispatchers.IO) {
        runCatching {
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: error("Cannot open file")
            val data = BackupCodec.decode(input.bufferedReader().use { it.readText() })
            db.babyDao().getAll().forEach { Reminders.cancel(getApplication(), it.id) }
            db.backupDao().replaceAll(data.babies, data.events, data.growth)
            data.babies.firstOrNull()?.let { selectBaby(it.id) }
            Reminders.rescheduleAll(getApplication())
            data
        }
    }
}

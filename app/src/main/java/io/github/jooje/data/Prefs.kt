package io.github.jooje.data

import android.content.Context
import androidx.core.content.edit
import io.github.jooje.domain.ReminderPlanner

/** Small settings kept outside the database (so a backup import does not change them). */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("jooje", Context.MODE_PRIVATE)

    var selectedBabyId: Long
        get() = sp.getLong(KEY_BABY, 0L)
        set(v) = sp.edit { putLong(KEY_BABY, v) }

    var remindersEnabled: Boolean
        get() = sp.getBoolean(KEY_REMINDERS, false)
        set(v) = sp.edit { putBoolean(KEY_REMINDERS, v) }

    var reminderIntervalMinutes: Int
        get() = sp.getInt(KEY_INTERVAL, ReminderPlanner.DEFAULT_INTERVAL)
            .takeIf { it in ReminderPlanner.INTERVALS } ?: ReminderPlanner.DEFAULT_INTERVAL
        set(v) = sp.edit { putInt(KEY_INTERVAL, v) }

    var correctedAge: Boolean
        get() = sp.getBoolean(KEY_CORRECTED, true)
        set(v) = sp.edit { putBoolean(KEY_CORRECTED, v) }

    private companion object {
        const val KEY_BABY = "selected_baby"
        const val KEY_REMINDERS = "reminders_enabled"
        const val KEY_INTERVAL = "reminder_interval_minutes"
        const val KEY_CORRECTED = "corrected_age"
    }
}

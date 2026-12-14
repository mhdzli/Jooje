package io.github.mhdzli.jooje.data

import android.content.Context
import androidx.core.content.edit
import io.github.mhdzli.jooje.domain.ReminderPlanner
import io.github.mhdzli.jooje.domain.growth.GrowthReference

/** Which calendar dates are shown in. AUTO means Persian when the phone's language is Persian. */
enum class CalendarChoice { AUTO, GREGORIAN, PERSIAN }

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

    var calendar: CalendarChoice
        get() = runCatching { CalendarChoice.valueOf(sp.getString(KEY_CALENDAR, null)!!) }.getOrDefault(CalendarChoice.AUTO)
        set(v) = sp.edit { putString(KEY_CALENDAR, v.name) }

    var growthReference: GrowthReference
        get() = runCatching { GrowthReference.valueOf(sp.getString(KEY_REFERENCE, null)!!) }.getOrDefault(GrowthReference.WHO)
        set(v) = sp.edit { putString(KEY_REFERENCE, v.name) }

    private companion object {
        const val KEY_BABY = "selected_baby"
        const val KEY_REMINDERS = "reminders_enabled"
        const val KEY_INTERVAL = "reminder_interval_minutes"
        const val KEY_CORRECTED = "corrected_age"
        const val KEY_CALENDAR = "calendar"
        const val KEY_REFERENCE = "growth_reference"
    }
}

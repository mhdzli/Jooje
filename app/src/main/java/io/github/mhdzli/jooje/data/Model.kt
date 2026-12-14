package io.github.mhdzli.jooje.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Sex is needed to pick the right WHO growth reference. */
enum class Sex { MALE, FEMALE }

/**
 * Kinds of log entries. [timed] types have a start and an end; an event of a
 * timed type whose endTime is null is a running timer.
 *
 * Room stores enums by name, so constants may be added but never renamed.
 */
enum class EventType(val timed: Boolean) {
    BREAST(timed = true),
    BOTTLE(timed = false),
    SOLID(timed = false),
    PUMP(timed = false),
    DIAPER(timed = false),
    SLEEP(timed = true),
    TEMPERATURE(timed = false),
    MEDICINE(timed = false),
    NOTE(timed = false);

    /** Milk feeds: these drive "time since last feed" and feeding reminders. */
    val isFeed: Boolean get() = this == BREAST || this == BOTTLE

    val hasAmount: Boolean get() = this == BOTTLE || this == PUMP
}

enum class Side { LEFT, RIGHT, BOTH }

enum class DiaperKind { WET, DIRTY, BOTH }

@Entity(tableName = "baby")
data class Baby(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Date of birth as epoch day (days since 1970-01-01). */
    val birthDate: Long,
    val sex: Sex,
    /** Expected date of delivery as epoch day; set for premature babies. */
    val dueDate: Long? = null,
)

@Entity(
    tableName = "event",
    foreignKeys = [
        ForeignKey(
            entity = Baby::class,
            parentColumns = ["id"],
            childColumns = ["babyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("babyId", "startTime")],
)
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val babyId: Long,
    val type: EventType,
    /** Epoch milliseconds. */
    val startTime: Long,
    /** Epoch milliseconds; null for instant events and for running timers. */
    val endTime: Long? = null,
    /** Bottle or pump volume, always stored in millilitres. */
    val amountMl: Double? = null,
    val side: Side? = null,
    val diaperKind: DiaperKind? = null,
    /** Type-specific number; for TEMPERATURE it is degrees Celsius. */
    val value: Double? = null,
    val note: String = "",
) {
    val isRunning: Boolean get() = type.timed && endTime == null
}

@Entity(
    tableName = "growth",
    foreignKeys = [
        ForeignKey(
            entity = Baby::class,
            parentColumns = ["id"],
            childColumns = ["babyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("babyId", "date")],
)
data class Growth(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val babyId: Long,
    /** Measurement date as epoch day. */
    val date: Long,
    val weightKg: Double? = null,
    /** Recumbent length before 2 years, standing height after (as WHO measures). */
    val heightCm: Double? = null,
    val headCm: Double? = null,
    /** A short name or note, e.g. "2-month check-up". Added in database version 2. */
    @ColumnInfo(defaultValue = "")
    val note: String = "",
)

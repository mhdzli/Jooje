package io.github.jooje.domain

import io.github.jooje.data.Baby
import io.github.jooje.data.DiaperKind
import io.github.jooje.data.Event
import io.github.jooje.data.EventType
import io.github.jooje.data.Growth
import io.github.jooje.data.Sex
import io.github.jooje.data.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {
    private val data = BackupData(
        babies = listOf(
            Baby(id = 1, name = "Zoë \"Bean\" Ó'Brien 🐣", birthDate = 20500, sex = Sex.FEMALE, dueDate = 20530),
            Baby(id = 7, name = "Sam", birthDate = 19000, sex = Sex.MALE),
        ),
        events = listOf(
            Event(id = 1, babyId = 1, type = EventType.BREAST, startTime = 1_771_000_000_000, endTime = 1_771_000_900_000, side = Side.BOTH),
            Event(id = 2, babyId = 1, type = EventType.SLEEP, startTime = 1_771_001_000_000), // running timer
            Event(id = 3, babyId = 1, type = EventType.BOTTLE, startTime = 1_771_002_000_000, amountMl = 92.5, note = "line 1\nline 2"),
            Event(id = 4, babyId = 7, type = EventType.DIAPER, startTime = 1_771_003_000_000, diaperKind = DiaperKind.BOTH),
            Event(id = 5, babyId = 7, type = EventType.TEMPERATURE, startTime = 1_771_004_000_000, value = 37.8),
        ),
        growth = listOf(
            Growth(id = 1, babyId = 1, date = 20510, weightKg = 3.456, heightCm = 51.2, headCm = null),
            Growth(id = 2, babyId = 7, date = 19100, weightKg = null, heightCm = null, headCm = 40.0),
        ),
    )

    @Test
    fun roundTrip() {
        val json = BackupCodec.encode(data, exportedAt = 123)
        assertEquals(data, BackupCodec.decode(json))
    }

    @Test
    fun roundTripOfEmptyDatabase() {
        val empty = BackupData(emptyList(), emptyList(), emptyList())
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty, 0)))
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("""{"hello": 1}""") }
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("not json") }
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("") }
    }

    @Test
    fun rejectsNewerVersion() {
        val json = BackupCodec.encode(data, 0).replace("\"version\": 1", "\"version\": 99")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json) }
    }

    @Test
    fun rejectsUnknownEnumAndDanglingBaby() {
        val badType = BackupCodec.encode(data, 0).replace("\"TEMPERATURE\"", "\"SPACESHIP\"")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(badType) }
        val orphan = BackupCodec.encode(data.copy(babies = data.babies.take(1)), 0)
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(orphan) }
    }
}

package io.github.mhdzli.jooje.domain

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.DiaperKind
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.data.Sex
import io.github.mhdzli.jooje.data.Side
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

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
            Growth(id = 1, babyId = 1, date = 20510, weightKg = 3.456, heightCm = 51.2, headCm = null, note = "Check-up \"2 m\""),
            Growth(id = 2, babyId = 7, date = 19100, weightKg = null, heightCm = null, headCm = 40.0),
        ),
    )

    @Test
    fun roundTrip() {
        val json = BackupCodec.encode(data, exportedAt = 123)
        assertEquals(data, BackupCodec.decode(json))
    }

    @Test
    fun measurementWithoutNoteFromOlderBackupGetsEmptyNote() {
        val old = """{"format":"jooje-backup","version":1,"babies":[{"id":1,"name":"A","birthDate":20000,"sex":"MALE"}],
            "events":[],"growth":[{"id":5,"babyId":1,"date":20010,"weightKg":3.9}]}"""
        assertEquals("", BackupCodec.decode(old).growth.single().note)
    }

    @Test
    fun datesAndTimesAreWrittenReadably() {
        val json = JSONObject(BackupCodec.encode(data, exportedAt = 1_765_700_000_000))
        assertEquals(2, json.getInt("version"))
        assertEquals("2025-12-14T08:13:20Z", json.getString("exportedAt"))
        val growth = json.getJSONArray("growth").getJSONObject(0)
        assertEquals(LocalDate.ofEpochDay(20510).toString(), growth.getString("date"))
        val event = json.getJSONArray("events").getJSONObject(0)
        assertEquals(Instant.ofEpochMilli(data.events[0].startTime).toString(), event.getString("startTime"))
    }

    @Test
    fun version1FilesWithNumericDatesStillImport() {
        val v1 = """{"format":"jooje-backup","version":1,"exportedAt":0,
            "babies":[{"id":1,"name":"A","birthDate":20000,"sex":"FEMALE","dueDate":20030}],
            "events":[{"id":2,"babyId":1,"type":"SLEEP","startTime":1728000000000,"endTime":1728003600000,"note":""}],
            "growth":[{"id":3,"babyId":1,"date":20010,"headCm":35.5}]}"""
        val d = BackupCodec.decode(v1)
        assertEquals(20000L, d.babies[0].birthDate)
        assertEquals(20030L, d.babies[0].dueDate)
        assertEquals(1_728_003_600_000L, d.events[0].endTime)
        assertEquals(20010L, d.growth[0].date)
        // Written again as version 2, it reads back the same.
        assertEquals(d, BackupCodec.decode(BackupCodec.encode(d, 0)))
    }

    @Test
    fun rejectsBadDate() {
        val json = BackupCodec.encode(data, 0).replace("\"2026-", "\"2026-13-")
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(json) }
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
        val json = BackupCodec.encode(data, 0).replace("\"version\": 2", "\"version\": 99")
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

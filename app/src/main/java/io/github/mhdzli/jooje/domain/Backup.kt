package io.github.mhdzli.jooje.domain

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.DiaperKind
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.data.Sex
import io.github.mhdzli.jooje.data.Side
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate

data class BackupData(
    val babies: List<Baby>,
    val events: List<Event>,
    val growth: List<Growth>,
)

class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The JSON backup format, version 2:
 *
 * ```
 * { "format": "jooje-backup", "version": 2, "exportedAt": "2026-12-14T08:30:00Z",
 *   "babies": [{ "id": 1, "name": "…", "birthDate": "2026-09-01", "sex": "FEMALE", … }],
 *   "events": [{ "id": 1, "babyId": 1, "type": "BOTTLE", "startTime": "2026-12-14T05:10:00Z", … }],
 *   "growth": [{ "id": 1, "babyId": 1, "date": "2026-11-01", "weightKg": 4.2, "note": "…" }] }
 * ```
 *
 * Field names match the database columns; absent optional values are omitted.
 * Dates are ISO 8601 calendar dates (always Gregorian, whatever calendar the app
 * shows). Times are ISO 8601 instants in UTC ("Z"), so a file means the same in
 * any time zone.
 *
 * Version 1 stored dates as days since 1970-01-01 and times as milliseconds since
 * 1970; such files still import.
 */
object BackupCodec {
    const val FORMAT = "jooje-backup"
    const val VERSION = 2

    fun encode(data: BackupData, exportedAt: Long): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", Instant.ofEpochMilli(exportedAt).toString())
            .put("babies", JSONArray(data.babies.map { it.toJson() }))
            .put("events", JSONArray(data.events.map { it.toJson() }))
            .put("growth", JSONArray(data.growth.map { it.toJson() }))
        return root.toString(1)
    }

    /** Parses and validates the whole file before anything is written to the database. */
    fun decode(text: String): BackupData {
        try {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT) throw BackupFormatException("Not a Jooje backup")
            val version = root.optInt("version", -1)
            if (version < 1 || version > VERSION) throw BackupFormatException("Unsupported backup version $version")
            val r = Reader(version)
            val babies = root.getJSONArray("babies").objects().map { r.baby(it) }
            val events = root.getJSONArray("events").objects().map { r.event(it) }
            val growth = root.getJSONArray("growth").objects().map { r.growth(it) }
            val ids = babies.map { it.id }.toSet()
            if (ids.size != babies.size) throw BackupFormatException("Duplicate baby id")
            (events.map { it.babyId } + growth.map { it.babyId }).firstOrNull { it !in ids }?.let {
                throw BackupFormatException("Entry refers to unknown baby $it")
            }
            return BackupData(babies, events, growth)
        } catch (e: JSONException) {
            throw BackupFormatException("Damaged backup file: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("Invalid value: ${e.message}", e)
        } catch (e: DateTimeException) {
            throw BackupFormatException("Invalid date: ${e.message}", e)
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.optDoubleOrNull(key: String): Double? = if (isNull(key)) null else getDouble(key)
    private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.putOpt(key: String, value: Any?): JSONObject =
        if (value == null) this else put(key, value)

    private fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).toString()
    private fun time(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()

    private fun Baby.toJson() = JSONObject()
        .put("id", id).put("name", name).put("birthDate", day(birthDate)).put("sex", sex.name)
        .putOpt("dueDate", dueDate?.let(::day))

    private fun Event.toJson() = JSONObject()
        .put("id", id).put("babyId", babyId).put("type", type.name).put("startTime", time(startTime))
        .putOpt("endTime", endTime?.let(::time)).putOpt("amountMl", amountMl).putOpt("side", side?.name)
        .putOpt("diaperKind", diaperKind?.name).putOpt("value", value)
        .put("note", note)

    private fun Growth.toJson() = JSONObject()
        .put("id", id).put("babyId", babyId).put("date", day(date))
        .putOpt("weightKg", weightKg).putOpt("heightCm", heightCm).putOpt("headCm", headCm)
        .put("note", note)

    /** Reads entries of a given format version: v1 has numeric dates and times, v2 ISO strings. */
    private class Reader(private val version: Int) {
        private fun JSONObject.day(key: String): Long =
            if (version == 1) getLong(key) else LocalDate.parse(getString(key)).toEpochDay()

        private fun JSONObject.dayOrNull(key: String): Long? = if (isNull(key)) null else day(key)

        private fun JSONObject.time(key: String): Long =
            if (version == 1) getLong(key) else Instant.parse(getString(key)).toEpochMilli()

        private fun JSONObject.timeOrNull(key: String): Long? = if (isNull(key)) null else time(key)

        fun baby(o: JSONObject) = Baby(
            id = o.getLong("id"),
            name = o.getString("name"),
            birthDate = o.day("birthDate"),
            sex = Sex.valueOf(o.getString("sex")),
            dueDate = o.dayOrNull("dueDate"),
        )

        fun event(o: JSONObject) = Event(
            id = o.getLong("id"),
            babyId = o.getLong("babyId"),
            type = EventType.valueOf(o.getString("type")),
            startTime = o.time("startTime"),
            endTime = o.timeOrNull("endTime"),
            amountMl = o.optDoubleOrNull("amountMl"),
            side = o.optStringOrNull("side")?.let { Side.valueOf(it) },
            diaperKind = o.optStringOrNull("diaperKind")?.let { DiaperKind.valueOf(it) },
            value = o.optDoubleOrNull("value"),
            note = o.optString("note", ""),
        )

        fun growth(o: JSONObject) = Growth(
            id = o.getLong("id"),
            babyId = o.getLong("babyId"),
            date = o.day("date"),
            weightKg = o.optDoubleOrNull("weightKg"),
            heightCm = o.optDoubleOrNull("heightCm"),
            headCm = o.optDoubleOrNull("headCm"),
            note = o.optString("note", ""),
        )
    }
}

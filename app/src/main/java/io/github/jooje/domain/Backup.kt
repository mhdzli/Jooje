package io.github.jooje.domain

import io.github.jooje.data.Baby
import io.github.jooje.data.DiaperKind
import io.github.jooje.data.Event
import io.github.jooje.data.EventType
import io.github.jooje.data.Growth
import io.github.jooje.data.Sex
import io.github.jooje.data.Side
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupData(
    val babies: List<Baby>,
    val events: List<Event>,
    val growth: List<Growth>,
)

class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The JSON backup format. Version 1:
 *
 * ```
 * { "format": "jooje-backup", "version": 1, "exportedAt": <epoch ms>,
 *   "babies": [...], "events": [...], "growth": [...] }
 * ```
 *
 * Field names match the database columns. Absent optional values are omitted.
 * Dates are epoch days and times are epoch milliseconds, so files are independent
 * of the phone's time zone.
 */
object BackupCodec {
    const val FORMAT = "jooje-backup"
    const val VERSION = 1

    fun encode(data: BackupData, exportedAt: Long): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", exportedAt)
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
            val babies = root.getJSONArray("babies").objects().map { it.toBaby() }
            val events = root.getJSONArray("events").objects().map { it.toEvent() }
            val growth = root.getJSONArray("growth").objects().map { it.toGrowth() }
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
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.optLongOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.optDoubleOrNull(key: String): Double? = if (isNull(key)) null else getDouble(key)
    private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.putOpt(key: String, value: Any?): JSONObject =
        if (value == null) this else put(key, value)

    private fun Baby.toJson() = JSONObject()
        .put("id", id).put("name", name).put("birthDate", birthDate).put("sex", sex.name)
        .putOpt("dueDate", dueDate)

    private fun JSONObject.toBaby() = Baby(
        id = getLong("id"),
        name = getString("name"),
        birthDate = getLong("birthDate"),
        sex = Sex.valueOf(getString("sex")),
        dueDate = optLongOrNull("dueDate"),
    )

    private fun Event.toJson() = JSONObject()
        .put("id", id).put("babyId", babyId).put("type", type.name).put("startTime", startTime)
        .putOpt("endTime", endTime).putOpt("amountMl", amountMl).putOpt("side", side?.name)
        .putOpt("diaperKind", diaperKind?.name).putOpt("value", value)
        .put("note", note)

    private fun JSONObject.toEvent() = Event(
        id = getLong("id"),
        babyId = getLong("babyId"),
        type = EventType.valueOf(getString("type")),
        startTime = getLong("startTime"),
        endTime = optLongOrNull("endTime"),
        amountMl = optDoubleOrNull("amountMl"),
        side = optStringOrNull("side")?.let { Side.valueOf(it) },
        diaperKind = optStringOrNull("diaperKind")?.let { DiaperKind.valueOf(it) },
        value = optDoubleOrNull("value"),
        note = optString("note", ""),
    )

    private fun Growth.toJson() = JSONObject()
        .put("id", id).put("babyId", babyId).put("date", date)
        .putOpt("weightKg", weightKg).putOpt("heightCm", heightCm).putOpt("headCm", headCm)

    private fun JSONObject.toGrowth() = Growth(
        id = getLong("id"),
        babyId = getLong("babyId"),
        date = getLong("date"),
        weightKg = optDoubleOrNull("weightKg"),
        heightCm = optDoubleOrNull("heightCm"),
        headCm = optDoubleOrNull("headCm"),
    )
}

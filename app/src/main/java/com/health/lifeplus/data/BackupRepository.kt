package com.health.lifeplus.data

import com.health.lifeplus.data.local.HabitNoteEntity
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.local.SessionEntity
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.security.BackupCrypto
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class BackupRepository @Inject constructor(
    private val database: LifePlusDatabase,
) {
    suspend fun exportEncryptedJsonV1(output: OutputStream, passphrase: CharArray) {
        val buffer = java.io.ByteArrayOutputStream()
        exportJsonV1(buffer)
        output.write(BackupCrypto.encrypt(buffer.toByteArray(), passphrase))
    }

    suspend fun importEncryptedJsonV1(input: InputStream, passphrase: CharArray, merge: Boolean) {
        val encrypted = input.readBytes()
        val plain = BackupCrypto.decrypt(encrypted, passphrase)
        importJsonV1(plain.inputStream(), merge)
    }

    suspend fun exportJsonV1(output: OutputStream) {
        val profiles = database.profiles().observeAll().first()
        val root = JSONObject()
        root.put("version", 1)
        root.put("profiles", JSONArray(profiles.map { it.toJson() }))
        root.put("tracking_items", JSONArray(loadAllItems().map { it.toJson() }))
        root.put("records", JSONArray(loadAllRecords().map { it.toJson() }))
        root.put("sessions", JSONArray(loadAllSessions().map { it.toJson() }))
        root.put("reminders", JSONArray(database.reminders().all().map { it.toJson() }))
        root.put("habit_notes", JSONArray(loadAllNotes().map { it.toJson() }))
        OutputStreamWriter(output, Charsets.UTF_8).use { it.write(root.toString(2)) }
    }

    suspend fun importJsonV1(input: InputStream, merge: Boolean) {
        val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(text)
        require(root.optInt("version") == 1) { "Unsupported backup version" }
        if (!merge) {
            clearAllUserData()
        }
        root.getJSONArray("profiles").let { arr ->
            for (i in 0 until arr.length()) {
                database.profiles().insert(arr.getJSONObject(i).toProfile())
            }
        }
        root.optJSONArray("tracking_items")?.let { arr ->
            for (i in 0 until arr.length()) {
                database.items().insertAll(listOf(arr.getJSONObject(i).toItem()))
            }
        }
        root.optJSONArray("records")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (merge && recordExists(o)) continue
                database.records().insert(o.toRecord())
            }
        }
        root.optJSONArray("sessions")?.let { arr ->
            for (i in 0 until arr.length()) {
                database.sessions().insert(arr.getJSONObject(i).toSession())
            }
        }
        root.optJSONArray("reminders")?.let { arr ->
            for (i in 0 until arr.length()) {
                database.reminders().insert(arr.getJSONObject(i).toReminder())
            }
        }
        root.optJSONArray("habit_notes")?.let { arr ->
            for (i in 0 until arr.length()) {
                database.notes().insert(arr.getJSONObject(i).toNote())
            }
        }
    }

    suspend fun exportCsvForProfile(profileId: Long, output: OutputStream) {
        val items = database.items().observeCatalog(profileId).first().associateBy { it.id }
        val records = loadAllRecords().filter { it.profileId == profileId }
        OutputStreamWriter(output, Charsets.UTF_8).use { writer ->
            writer.write("date,time,item_id,title,value,unit,source\n")
            for (record in records) {
                val title = items[record.itemId]?.title?.replace(',', ' ') ?: record.itemId.toString()
                writer.write(
                    "${record.localDate},${record.localTime},${record.itemId},$title," +
                        "${record.value},${record.unitSnapshot},${record.source}\n",
                )
            }
        }
    }

    private suspend fun clearAllUserData() {
        database.profiles().observeAll().first().forEach { database.profiles().delete(it.id) }
    }

    private suspend fun recordExists(o: JSONObject): Boolean {
        val profileId = o.getLong("profileId")
        val itemId = o.getLong("itemId")
        val date = o.getString("localDate")
        val time = o.getString("localTime")
        val value = o.getDouble("value")
        return database.records().forItemDay(profileId, date, itemId).any {
            it.localTime == time && it.value == value
        }
    }

    private suspend fun loadAllItems(): List<TrackingItemEntity> {
        val profiles = database.profiles().observeAll().first()
        return profiles.flatMap { database.items().observeCatalog(it.id).first() }
    }

    private suspend fun loadAllRecords(): List<RecordEntity> {
        val profiles = database.profiles().observeAll().first()
        return profiles.flatMap { profile ->
            database.records().observeRange(profile.id, "1970-01-01", "2999-12-31").first()
        }
    }

    private suspend fun loadAllSessions(): List<SessionEntity> {
        val profiles = database.profiles().observeAll().first()
        return profiles.flatMap { database.sessions().allForProfile(it.id) }
    }

    private suspend fun loadAllNotes(): List<HabitNoteEntity> {
        val profiles = database.profiles().observeAll().first()
        return profiles.flatMap { database.notes().allForProfile(it.id) }
    }
}

private fun ProfileEntity.toJson() = JSONObject().apply {
    put("name", name)
    put("gender", gender)
    put("birthDate", birthDate)
    put("heightCm", heightCm)
    put("weightKg", weightKg)
    put("bloodGroup", bloodGroup)
    put("metric", metric)
}

private fun JSONObject.toProfile() = ProfileEntity(
    name = getString("name"),
    gender = optString("gender").ifEmpty { null },
    birthDate = optString("birthDate").ifEmpty { null },
    heightCm = if (has("heightCm") && !isNull("heightCm")) getDouble("heightCm") else null,
    weightKg = if (has("weightKg") && !isNull("weightKg")) getDouble("weightKg") else null,
    bloodGroup = optString("bloodGroup").ifEmpty { null },
    metric = optBoolean("metric", true),
)

private fun TrackingItemEntity.toJson() = JSONObject().apply {
    put("profileId", profileId)
    put("title", title)
    put("iconKey", iconKey)
    put("colorKey", colorKey)
    put("category", category)
    put("type", type)
    put("aggregation", aggregation)
    put("unitLabel", unitLabel)
    put("step", step)
    put("goal", goal)
    put("goalMax", goalMax)
    put("goalType", goalType)
    put("minValue", minValue)
    put("maxValue", maxValue)
    put("decimals", decimals)
    put("sortOrder", sortOrder)
    put("enabled", enabled)
    put("archived", archived)
    put("showOnWidget", showOnWidget)
    put("includeInAnalytics", includeInAnalytics)
    put("notes", notes)
    put("fallbackMaxMinutes", fallbackMaxMinutes)
    put("builtInKey", builtInKey)
    put("groupedNumbers", groupedNumbers)
}

private fun JSONObject.toItem() = TrackingItemEntity(
    profileId = getLong("profileId"),
    title = getString("title"),
    iconKey = getString("iconKey"),
    colorKey = getString("colorKey"),
    category = getString("category"),
    type = getString("type"),
    aggregation = getString("aggregation"),
    unitLabel = getString("unitLabel"),
    step = getDouble("step"),
    goal = if (has("goal") && !isNull("goal")) getDouble("goal") else null,
    goalMax = if (has("goalMax") && !isNull("goalMax")) getDouble("goalMax") else null,
    goalType = getString("goalType"),
    minValue = getDouble("minValue"),
    maxValue = if (has("maxValue") && !isNull("maxValue")) getDouble("maxValue") else null,
    decimals = getInt("decimals"),
    sortOrder = getInt("sortOrder"),
    enabled = getBoolean("enabled"),
    archived = getBoolean("archived"),
    showOnWidget = getBoolean("showOnWidget"),
    includeInAnalytics = getBoolean("includeInAnalytics"),
    notes = optString("notes", ""),
    fallbackMaxMinutes = if (has("fallbackMaxMinutes") && !isNull("fallbackMaxMinutes")) getInt("fallbackMaxMinutes") else null,
    builtInKey = optString("builtInKey").ifEmpty { null },
    groupedNumbers = getBoolean("groupedNumbers"),
)

private fun RecordEntity.toJson() = JSONObject().apply {
    put("profileId", profileId)
    put("itemId", itemId)
    put("localDate", localDate)
    put("localTime", localTime)
    put("timeZone", timeZone)
    put("value", value)
    put("secondValue", secondValue)
    put("unitSnapshot", unitSnapshot)
    put("source", source)
    put("estimated", estimated)
    put("note", note)
    put("sessionId", sessionId)
}

private fun JSONObject.toRecord() = RecordEntity(
    profileId = getLong("profileId"),
    itemId = getLong("itemId"),
    localDate = getString("localDate"),
    localTime = getString("localTime"),
    timeZone = getString("timeZone"),
    value = getDouble("value"),
    secondValue = if (has("secondValue") && !isNull("secondValue")) getDouble("secondValue") else null,
    unitSnapshot = getString("unitSnapshot"),
    source = getString("source"),
    estimated = getBoolean("estimated"),
    note = optString("note").ifEmpty { null },
    sessionId = if (has("sessionId") && !isNull("sessionId")) getLong("sessionId") else null,
)

private fun SessionEntity.toJson() = JSONObject().apply {
    put("profileId", profileId)
    put("itemId", itemId)
    put("startEpochMillis", startEpochMillis)
    put("endEpochMillis", endEpochMillis)
    put("timeZone", timeZone)
    put("estimated", estimated)
    put("needsConfirmation", needsConfirmation)
}

private fun JSONObject.toSession() = SessionEntity(
    profileId = getLong("profileId"),
    itemId = getLong("itemId"),
    startEpochMillis = getLong("startEpochMillis"),
    endEpochMillis = if (has("endEpochMillis") && !isNull("endEpochMillis")) getLong("endEpochMillis") else null,
    timeZone = getString("timeZone"),
    estimated = getBoolean("estimated"),
    needsConfirmation = getBoolean("needsConfirmation"),
)

private fun ReminderEntity.toJson() = JSONObject().apply {
    put("profileId", profileId)
    put("itemId", itemId)
    put("label", label)
    put("hour", hour)
    put("minute", minute)
    put("weekdayMask", weekdayMask)
    put("enabled", enabled)
}

private fun JSONObject.toReminder() = ReminderEntity(
    profileId = getLong("profileId"),
    itemId = if (has("itemId") && !isNull("itemId")) getLong("itemId") else null,
    label = getString("label"),
    hour = getInt("hour"),
    minute = getInt("minute"),
    weekdayMask = getInt("weekdayMask"),
    enabled = getBoolean("enabled"),
)

private fun HabitNoteEntity.toJson() = JSONObject().apply {
    put("profileId", profileId)
    put("localDate", localDate)
    put("text", text)
    put("updatedAtEpochMillis", updatedAtEpochMillis)
    put("timeZone", timeZone)
}

private fun JSONObject.toNote() = HabitNoteEntity(
    profileId = getLong("profileId"),
    localDate = getString("localDate"),
    text = getString("text"),
    updatedAtEpochMillis = getLong("updatedAtEpochMillis"),
    timeZone = getString("timeZone"),
)
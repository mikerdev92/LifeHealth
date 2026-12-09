package com.health.lifeplus.data

import androidx.room.withTransaction
import com.health.lifeplus.data.local.HabitNoteEntity
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.ProfileEntity
import com.health.lifeplus.data.local.RecordEntity
import com.health.lifeplus.data.local.ReminderEntity
import com.health.lifeplus.data.local.SessionEntity
import com.health.lifeplus.data.local.TrackingItemEntity
import com.health.lifeplus.data.preferences.PreferencesRepository
import com.health.lifeplus.security.BackupCrypto
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : IllegalArgumentException(message)

class BackupPassphraseException : IllegalArgumentException("passphrase")

@Singleton
class BackupRepository @Inject constructor(
    private val database: LifePlusDatabase,
    private val preferences: PreferencesRepository,
) {
    suspend fun exportEncryptedJsonV1(output: OutputStream, passphrase: CharArray, profileIds: Set<Long>) {
        val buffer = java.io.ByteArrayOutputStream()
        exportJsonV1(buffer, profileIds)
        output.write(BackupCrypto.encrypt(buffer.toByteArray(), passphrase))
    }

    suspend fun importEncryptedJsonV1(input: InputStream, passphrase: CharArray) {
        val encrypted = input.readBytes()
        val plain = try {
            BackupCrypto.decrypt(encrypted, passphrase)
        } catch (_: Exception) {
            throw BackupPassphraseException()
        }
        importJsonV1(plain.inputStream())
    }

    suspend fun exportJsonV1(output: OutputStream, profileIds: Set<Long>) {
        val profiles = database.profiles().observeAll().first().filter { it.id in profileIds }
        if (profiles.isEmpty()) throw BackupFormatException("No profiles selected")
        val ids = profiles.map { it.id }.toSet()
        val root = JSONObject()
        root.put("version", 1)
        root.put("profiles", JSONArray(profiles.map { it.toJson() }))
        root.put("tracking_items", JSONArray(loadAllItems().filter { it.profileId in ids }.map { it.toJson() }))
        root.put("records", JSONArray(loadAllRecords().filter { it.profileId in ids }.map { it.toJson() }))
        root.put("sessions", JSONArray(loadAllSessions().filter { it.profileId in ids }.map { it.toJson() }))
        root.put("reminders", JSONArray(database.reminders().all().filter { it.profileId in ids }.map { it.toJson() }))
        root.put("habit_notes", JSONArray(loadAllNotes().filter { it.profileId in ids }.map { it.toJson() }))
        OutputStreamWriter(output, Charsets.UTF_8).use { it.write(root.toString(2)) }
    }

    suspend fun importJsonV1(input: InputStream) {
        val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val payload = try {
            parseBackup(text)
        } catch (e: BackupFormatException) {
            throw e
        } catch (_: JSONException) {
            throw BackupFormatException("Invalid backup file")
        } catch (_: Exception) {
            throw BackupFormatException("Invalid backup file")
        }
        val activeId = database.withTransaction {
            database.profiles().allIds().forEach { database.profiles().delete(it) }
            restorePayload(payload)
        }
        preferences.setActiveProfileId(activeId)
    }

    suspend fun exportCsv(profileIds: Set<Long>, output: OutputStream) {
        val profiles = database.profiles().observeAll().first().filter { it.id in profileIds }
        if (profiles.isEmpty()) throw BackupFormatException("No profiles selected")
        OutputStreamWriter(output, Charsets.UTF_8).use { writer ->
            writer.write("profile,date,time,item_id,title,value,unit,source\n")
            for (profile in profiles) {
                val items = database.items().allForProfile(profile.id).associateBy { it.id }
                val records = loadAllRecords().filter { it.profileId == profile.id }
                val profileName = profile.name.replace(',', ' ')
                for (record in records) {
                    val title = items[record.itemId]?.title?.replace(',', ' ') ?: record.itemId.toString()
                    writer.write(
                        "$profileName,${record.localDate},${record.localTime},${record.itemId},$title," +
                            "${record.value},${record.unitSnapshot},${record.source}\n",
                    )
                }
            }
        }
    }

    private suspend fun restorePayload(payload: ParsedBackup): Long {
        val profileMap = mutableMapOf<Long, Long>()
        val insertedProfiles = payload.profiles.map { profile ->
            val newId = database.profiles().insert(profile)
            if (profile.id > 0) profileMap[profile.id] = newId
            newId
        }
        if (insertedProfiles.isEmpty()) throw BackupFormatException("No profiles in this backup")
        fun remapProfile(old: Long): Long {
            profileMap[old]?.let { return it }
            if (insertedProfiles.size == 1) return insertedProfiles.first()
            throw BackupFormatException("Backup profile link is missing")
        }
        val itemMap = mutableMapOf<Long, Long>()
        val insertedItems = payload.items.map { item ->
            val saved = database.items().insert(
                item.copy(profileId = remapProfile(item.profileId)),
            )
            if (item.id > 0) itemMap[item.id] = saved
            saved
        }
        fun remapItem(old: Long): Long {
            itemMap[old]?.let { return it }
            if (insertedItems.size == 1) return insertedItems.first()
            throw BackupFormatException("Backup habit link is missing")
        }
        val sessionMap = mutableMapOf<Long, Long>()
        payload.sessions.forEach { session ->
            val saved = database.sessions().insert(
                session.copy(
                    profileId = remapProfile(session.profileId),
                    itemId = remapItem(session.itemId),
                ),
            )
            if (session.id > 0) sessionMap[session.id] = saved
        }
        payload.records.forEach { record ->
            database.records().insert(
                record.copy(
                    profileId = remapProfile(record.profileId),
                    itemId = remapItem(record.itemId),
                    sessionId = record.sessionId?.let { sessionMap[it] },
                ),
            )
        }
        payload.reminders.forEach { reminder ->
            database.reminders().insert(
                reminder.copy(
                    profileId = remapProfile(reminder.profileId),
                    itemId = reminder.itemId?.let { id ->
                        itemMap[id] ?: if (insertedItems.size == 1) insertedItems.first() else null
                    },
                ),
            )
        }
        payload.notes.forEach { note ->
            database.notes().insert(note.copy(profileId = remapProfile(note.profileId)))
        }
        return insertedProfiles.first()
    }

    private suspend fun loadAllItems(): List<TrackingItemEntity> {
        val profiles = database.profiles().observeAll().first()
        return profiles.flatMap { database.items().allForProfile(it.id) }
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

private data class ParsedBackup(
    val profiles: List<ProfileEntity>,
    val items: List<TrackingItemEntity>,
    val records: List<RecordEntity>,
    val sessions: List<SessionEntity>,
    val reminders: List<ReminderEntity>,
    val notes: List<HabitNoteEntity>,
)

private fun parseBackup(text: String): ParsedBackup {
    val root = JSONObject(text)
    if (root.optInt("version") != 1) throw BackupFormatException("Unsupported backup version")
    val profiles = root.optJSONArray("profiles").toEntities { it.toProfile() }
    if (profiles.isEmpty()) throw BackupFormatException("No profiles in this backup")
    return ParsedBackup(
        profiles = profiles,
        items = root.optJSONArray("tracking_items").toEntities { it.toItem() },
        records = root.optJSONArray("records").toEntities { it.toRecord() },
        sessions = root.optJSONArray("sessions").toEntities { it.toSession() },
        reminders = root.optJSONArray("reminders").toEntities { it.toReminder() },
        notes = root.optJSONArray("habit_notes").toEntities { it.toNote() },
    )
}

private inline fun <T> JSONArray?.toEntities(map: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            add(map(getJSONObject(index)))
        }
    }
}

private fun ProfileEntity.toJson() = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("gender", gender)
    put("birthDate", birthDate)
    put("heightCm", heightCm)
    put("weightKg", weightKg)
    put("bloodGroup", bloodGroup)
    put("metric", metric)
    put("avatarKey", avatarKey)
}

private fun JSONObject.toProfile() = ProfileEntity(
    id = optLong("id", 0L),
    name = getString("name"),
    gender = optString("gender").ifEmpty { null },
    birthDate = optString("birthDate").ifEmpty { null },
    heightCm = if (has("heightCm") && !isNull("heightCm")) getDouble("heightCm") else null,
    weightKg = if (has("weightKg") && !isNull("weightKg")) getDouble("weightKg") else null,
    bloodGroup = optString("bloodGroup").ifEmpty { null },
    metric = optBoolean("metric", true),
    avatarKey = optString("avatarKey").ifEmpty { null },
)

private fun TrackingItemEntity.toJson() = JSONObject().apply {
    put("id", id)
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
    id = optLong("id", 0L),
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
    put("id", id)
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
    id = optLong("id", 0L),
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
    put("id", id)
    put("profileId", profileId)
    put("itemId", itemId)
    put("startEpochMillis", startEpochMillis)
    put("endEpochMillis", endEpochMillis)
    put("timeZone", timeZone)
    put("estimated", estimated)
    put("needsConfirmation", needsConfirmation)
}

private fun JSONObject.toSession() = SessionEntity(
    id = optLong("id", 0L),
    profileId = getLong("profileId"),
    itemId = getLong("itemId"),
    startEpochMillis = getLong("startEpochMillis"),
    endEpochMillis = if (has("endEpochMillis") && !isNull("endEpochMillis")) getLong("endEpochMillis") else null,
    timeZone = getString("timeZone"),
    estimated = getBoolean("estimated"),
    needsConfirmation = getBoolean("needsConfirmation"),
)

private fun ReminderEntity.toJson() = JSONObject().apply {
    put("id", id)
    put("profileId", profileId)
    put("itemId", itemId)
    put("label", label)
    put("hour", hour)
    put("minute", minute)
    put("weekdayMask", weekdayMask)
    put("enabled", enabled)
}

private fun JSONObject.toReminder() = ReminderEntity(
    id = optLong("id", 0L),
    profileId = getLong("profileId"),
    itemId = if (has("itemId") && !isNull("itemId")) getLong("itemId") else null,
    label = getString("label"),
    hour = getInt("hour"),
    minute = getInt("minute"),
    weekdayMask = getInt("weekdayMask"),
    enabled = getBoolean("enabled"),
)

private fun HabitNoteEntity.toJson() = JSONObject().apply {
    put("id", id)
    put("profileId", profileId)
    put("localDate", localDate)
    put("text", text)
    put("updatedAtEpochMillis", updatedAtEpochMillis)
    put("timeZone", timeZone)
}

private fun JSONObject.toNote() = HabitNoteEntity(
    id = optLong("id", 0L),
    profileId = getLong("profileId"),
    localDate = getString("localDate"),
    text = getString("text"),
    updatedAtEpochMillis = getLong("updatedAtEpochMillis"),
    timeZone = getString("timeZone"),
)
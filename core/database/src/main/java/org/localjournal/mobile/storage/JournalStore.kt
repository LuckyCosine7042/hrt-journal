package org.localjournal.mobile.storage

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.localjournal.mobile.security.BackupCipher
import org.localjournal.mobile.security.DeviceJournalKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.time.LocalDate
import java.time.ZoneId

// Keep the previous table contract so installing this update never erases existing local data.
// The active experience screens and DAO use the upstream 11.9 database.
@Entity(tableName = "experience", indices = [Index(value = ["sortAt", "id"])])
internal data class ExperienceRow(
    @PrimaryKey val id: String,
    val title: ByteArray,
    val body: ByteArray,
    val createdAt: Long,
    val sortAt: Long,
    val favorite: Boolean = false
)

@Database(entities = [ExperienceRow::class, MedicationRow::class, MedicationEventRow::class], version = 2, exportSchema = true)
internal abstract class JournalDatabase : RoomDatabase() {
    abstract fun medications(): MedicationDao
}

internal val migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS medication (id TEXT NOT NULL PRIMARY KEY, encryptedDrug BLOB NOT NULL, minute INTEGER, createdAt INTEGER NOT NULL, scheduleFrom INTEGER NOT NULL, active INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS medication_event (medicationId TEXT NOT NULL, occurrence TEXT NOT NULL, dueAt INTEGER NOT NULL, recordedAt INTEGER NOT NULL, status TEXT NOT NULL, PRIMARY KEY(medicationId, occurrence), FOREIGN KEY(medicationId) REFERENCES medication(id) ON UPDATE NO ACTION ON DELETE NO ACTION)")
    }
}

class MedicationRepository private constructor(private val db: JournalDatabase) {
    private val key = DeviceJournalKey()
    private val meds = db.medications()

    private fun MedicationRow.publicRow() = PersonalMedication(id, key.open(encryptedDrug, id + "/drug"), minute, scheduleFrom, active)
    val medications = meds.observe().map { rows -> rows.map { it.publicRow() } }.flowOn(Dispatchers.IO)
    val history = meds.observeEvents().map { rows ->
        rows.map { MedicationEvent(it.medicationId, it.occurrence, it.dueAt, it.recordedAt, it.status) }
    }
    suspend fun allMedications(): List<PersonalMedication> = withContext(Dispatchers.IO) { meds.all().map { it.publicRow() } }

    suspend fun setDailyReminder(drug: String, minute: Int?) = withContext(Dispatchers.IO) {
        require(drug.isNotBlank() && (minute == null || minute in 0..1439))
        db.withTransaction {
            val matching = meds.all().filter { it.publicRow().drug == drug }
            val existing = matching.firstOrNull { it.active } ?: matching.lastOrNull()
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            when {
                minute == null && existing?.active == true -> {
                    settle(existing, now, zone)
                    meds.update(existing.copy(active = false))
                }
                minute == null -> Unit
                existing == null -> {
                    val id = UUID.randomUUID().toString()
                    meds.insert(MedicationRow(id, key.seal(drug, id + "/drug"), minute, now, now, true))
                }
                !existing.active || existing.minute != minute -> {
                    if (existing.active) settle(existing, now, zone)
                    meds.update(existing.copy(minute = minute, scheduleFrom = now, active = true))
                }
            }
        }
    }

    suspend fun pauseMedication(id: String) = db.withTransaction {
        val row = meds.find(id)
        if (row != null && row.active) {
            settle(row, System.currentTimeMillis(), ZoneId.systemDefault())
            meds.update(row.copy(active = false))
        }
    }

    suspend fun recordMedication(id: String, occurrence: String, status: String): Boolean = db.withTransaction {
        require(status == "TAKEN" || status == "MISSED")
        val row = meds.find(id) ?: return@withTransaction false
        if (!row.active) return@withTransaction false
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val date = LocalDate.parse(occurrence)
        if (date != dateOf(now, zone)) return@withTransaction false
        val scheduled = row.minute?.let { due(date, it, zone) }?.takeIf { it >= row.scheduleFrom }
        if (status == "MISSED" && (scheduled == null || scheduled > now)) {
            return@withTransaction false
        }
        meds.insertEvent(MedicationEventRow(id, occurrence, scheduled ?: now, now, status)) != -1L
    }

    suspend fun isUnrecorded(id: String, occurrence: String): Boolean = meds.event(id, occurrence) == null

    suspend fun settleMissed() = db.withTransaction {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        meds.all().filter { it.active }.forEach { settle(it, now, zone) }
    }

    private suspend fun settle(row: MedicationRow, now: Long, zone: ZoneId) {
        val minute = row.minute ?: return
        val today = dateOf(now, zone)
        // Bound restart reconciliation to the latest 90 calendar days.
        var date = maxOf(dateOf(row.scheduleFrom, zone), today.minusDays(90))
        while (date < today) {
            val scheduled = due(date, minute, zone)
            if (scheduled >= row.scheduleFrom) {
                meds.insertEvent(MedicationEventRow(row.id, date.toString(), scheduled, now, "MISSED"))
            }
            date = date.plusDays(1)
        }
    }

    suspend fun encryptedSnapshot(password: CharArray): ByteArray = withContext(Dispatchers.IO) {
        val (drugs, history) = db.withTransaction { meds.all() to meds.allEvents() }
        val medications = JSONArray()
        for (row in drugs) {
            medications.put(JSONObject().put("id", row.id).put("drug", row.publicRow().drug)
                .put("minute", row.minute ?: JSONObject.NULL).put("createdAt", row.createdAt)
                .put("scheduleFrom", row.scheduleFrom).put("active", row.active))
        }
        val events = JSONArray()
        for (row in history) {
            events.put(JSONObject().put("medicationId", row.medicationId).put("occurrence", row.occurrence)
                .put("dueAt", row.dueAt).put("recordedAt", row.recordedAt).put("status", row.status))
        }
        val bytes = JSONObject().put("formatVersion", 3)
            .put("medications", medications).put("history", events).toString().toByteArray(Charsets.UTF_8)
        try { BackupCipher().encrypt(bytes, password) } finally { bytes.fill(0) }
    }

    suspend fun prepareRestore(blob: ByteArray, password: CharArray): RestorePreview = withContext(Dispatchers.IO) {
        require(blob.size <= 16 * 1024 * 1024)
        val bytes = BackupCipher().decrypt(blob, password)
        try { decodeRestore(JSONObject(bytes.toString(Charsets.UTF_8))) } finally { bytes.fill(0) }
    }

    suspend fun restore(preview: RestorePreview): Int = withContext(Dispatchers.IO) {
        val restoredMedications = preview.medications.map { row ->
            MedicationRow(row.id, key.seal(row.drug, row.id + "/drug"), row.minute,
                row.createdAt, row.scheduleFrom, row.active)
        }
        db.withTransaction {
            var inserted = 0
            val matched = mutableMapOf<String, MedicationRow>()
            val activeByDrug = meds.all().filter { it.active }.associateByTo(mutableMapOf()) { it.publicRow().drug }
            for (row in restoredMedications) {
                val drug = row.publicRow().drug
                val existing = meds.find(row.id)
                if (existing != null) {
                    require(existing.publicRow().drug == drug) { "Conflicting medication identifier" }
                    matched[row.id] = existing
                } else {
                    // Duplicate active plans are imported as inactive so restore never adds two reminders for the same drug.
                    val imported = if (row.active && drug in activeByDrug) row.copy(active = false) else row
                    if (meds.insert(imported) != -1L) inserted++
                    matched[row.id] = imported
                    if (imported.active) activeByDrug[drug] = imported
                }
            }
            for (event in preview.events) {
                val target = checkNotNull(matched[event.medicationId])
                if (meds.insertEvent(event.copy(medicationId = target.id)) != -1L) inserted++
            }
            inserted
        }
    }

    companion object {
        @Volatile private var instance: MedicationRepository? = null
        fun open(context: Context): MedicationRepository = instance ?: synchronized(this) {
            instance ?: MedicationRepository(Room.databaseBuilder(context.applicationContext,
                JournalDatabase::class.java, "journal-v1.db").addMigrations(migration1To2).build()).also { instance = it }
        }
    }
}

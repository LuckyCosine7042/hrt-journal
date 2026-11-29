package org.localjournal.mobile.storage

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Entity(tableName = "medication")
internal data class MedicationRow(
    @PrimaryKey val id: String,
    val encryptedDrug: ByteArray,
    val minute: Int?,
    val createdAt: Long,
    val scheduleFrom: Long,
    val active: Boolean
)

@Entity(
    tableName = "medication_event", primaryKeys = ["medicationId", "occurrence"],
    foreignKeys = [ForeignKey(entity = MedicationRow::class, parentColumns = ["id"], childColumns = ["medicationId"])]
)
internal data class MedicationEventRow(
    val medicationId: String, val occurrence: String, val dueAt: Long, val recordedAt: Long, val status: String
)

@Dao
internal interface MedicationDao {
    @Query("SELECT * FROM medication ORDER BY createdAt, id") fun observe(): Flow<List<MedicationRow>>
    @Query("SELECT * FROM medication ORDER BY createdAt, id") suspend fun all(): List<MedicationRow>
    @Query("SELECT * FROM medication WHERE id = :id") suspend fun find(id: String): MedicationRow?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(row: MedicationRow): Long
    @Update suspend fun update(row: MedicationRow)
    @Query("SELECT * FROM medication_event ORDER BY dueAt DESC, occurrence") fun observeEvents(): Flow<List<MedicationEventRow>>
    @Query("SELECT * FROM medication_event") suspend fun allEvents(): List<MedicationEventRow>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertEvent(row: MedicationEventRow): Long
    @Query("SELECT * FROM medication_event WHERE medicationId = :id AND occurrence = :occurrence")
    suspend fun event(id: String, occurrence: String): MedicationEventRow?
}

data class PersonalMedication(val id: String, val drug: String, val minute: Int?, val scheduleFrom: Long, val active: Boolean)
data class MedicationEvent(val medicationId: String, val occurrence: String, val dueAt: Long, val recordedAt: Long, val status: String)

internal fun due(date: LocalDate, minute: Int, zone: ZoneId): Long =
    date.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()

internal fun dateOf(time: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

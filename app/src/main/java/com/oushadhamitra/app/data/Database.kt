package com.oushadhamitra.app.data

import androidx.room.*
import java.util.UUID
import kotlinx.coroutines.flow.Flow

fun uid() = UUID.randomUUID().toString()

@Entity(foreignKeys = [], indices = [])
data class Patient(@PrimaryKey val id: String, val name: String)

@Entity(foreignKeys = [], indices = [])
data class Prescription(@PrimaryKey val id: String, val path: String, val original: String)

@Entity(
    foreignKeys =
        [ForeignKey(entity = Patient::class, parentColumns = ["id"], childColumns = ["patient"])],
    indices = [Index(value = ["patient"])],
)
data class Medicine(
    @PrimaryKey val id: String,
    val patient: String,
    val name: String,
    val dosage: String,
    val instructions: String,
    val photo: String,
    val doc: String,
    val voice: String,
    val active: Boolean,
)

@Entity(
    foreignKeys =
        [ForeignKey(entity = Medicine::class, parentColumns = ["id"], childColumns = ["medicine"])],
    indices = [Index(value = ["medicine"])],
)
data class Schedule(
    @PrimaryKey val id: String,
    val medicine: String,
    val mode: String,
    val start: String,
    val end: String,
    val times: String,
    val extra: String,
    val firstTaken: Boolean,
    val zone: String,
    val created: Long,
    val active: Boolean,
)

@Entity(
    foreignKeys =
        [ForeignKey(entity = Schedule::class, parentColumns = ["id"], childColumns = ["plan"])],
    indices = [Index(value = ["plan"])],
)
data class ScheduleTime(@PrimaryKey val id: String, val plan: String, val time: String)

@Entity(
    foreignKeys =
        [ForeignKey(entity = Schedule::class, parentColumns = ["id"], childColumns = ["plan"])],
    indices =
        [
            Index(value = ["plan"]),
            Index(value = ["status", "due"]),
            Index(value = ["plan", "original"], unique = true),
        ],
)
data class ReminderOccurrence(
    @PrimaryKey val id: String,
    val plan: String,
    val original: Long,
    val due: Long,
    val status: String,
    val label: String,
    val repeats: Int,
)

@Entity(
    foreignKeys =
        [
            ForeignKey(
                entity = ReminderOccurrence::class,
                parentColumns = ["id"],
                childColumns = ["occurrence"],
            )
        ],
    indices = [Index(value = ["occurrence"])],
)
data class MedicationLog(
    @PrimaryKey val id: String,
    val occurrence: String,
    val status: String,
    val at: Long,
)

@Entity(foreignKeys = [], indices = [])
data class VoiceRecording(@PrimaryKey val id: String, val name: String, val path: String)

@Entity(
    foreignKeys =
        [
            ForeignKey(
                entity = Prescription::class,
                parentColumns = ["id"],
                childColumns = ["document"],
            ),
            ForeignKey(
                entity = Medicine::class,
                parentColumns = ["id"],
                childColumns = ["medicine"],
            ),
        ],
    indices = [Index(value = ["document"]), Index(value = ["medicine"])],
)
data class PdfHighlight(
    @PrimaryKey val id: String,
    val document: String,
    val medicine: String,
    val page: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val color: Int,
    val reference: String,
)

@Entity(
    foreignKeys =
        [ForeignKey(entity = Medicine::class, parentColumns = ["id"], childColumns = ["medicine"])],
    indices = [Index(value = ["medicine"])],
)
data class MedicineStock(@PrimaryKey val id: String, val medicine: String, val count: Int)

@Entity(
    foreignKeys =
        [ForeignKey(entity = Medicine::class, parentColumns = ["id"], childColumns = ["medicine"])],
    indices = [Index(value = ["medicine"])],
)
data class StockTransaction(
    @PrimaryKey val id: String,
    val medicine: String,
    val delta: Int,
    val at: Long,
)

@Entity(foreignKeys = [], indices = [])
data class AuditLog(@PrimaryKey val id: String, val detail: String, val at: Long)

@Dao
interface Store {
    @Upsert suspend fun put(item: Patient)

    @Query("SELECT * FROM Patient") fun watchPatient(): Flow<List<Patient>>

    @Query("SELECT * FROM Patient WHERE id=:key") suspend fun getPatient(key: String): Patient?

    @Upsert suspend fun put(item: Prescription)

    @Query("SELECT * FROM Prescription") fun watchPrescription(): Flow<List<Prescription>>

    @Query("SELECT * FROM Prescription WHERE id=:key")
    suspend fun getPrescription(key: String): Prescription?

    @Upsert suspend fun put(item: Medicine)

    @Query("SELECT * FROM Medicine") fun watchMedicine(): Flow<List<Medicine>>

    @Query("SELECT * FROM Medicine WHERE id=:key") suspend fun getMedicine(key: String): Medicine?

    @Upsert suspend fun put(item: Schedule)

    @Query("SELECT * FROM Schedule") fun watchSchedule(): Flow<List<Schedule>>

    @Query("SELECT * FROM Schedule WHERE id=:key") suspend fun getSchedule(key: String): Schedule?

    @Upsert suspend fun put(item: ScheduleTime)

    @Query("SELECT * FROM ScheduleTime") fun watchScheduleTime(): Flow<List<ScheduleTime>>

    @Query("SELECT * FROM ScheduleTime WHERE id=:key")
    suspend fun getScheduleTime(key: String): ScheduleTime?

    @Upsert suspend fun put(item: ReminderOccurrence)

    @Query("SELECT * FROM ReminderOccurrence")
    fun watchReminderOccurrence(): Flow<List<ReminderOccurrence>>

    @Query("SELECT * FROM ReminderOccurrence WHERE id=:key")
    suspend fun getReminderOccurrence(key: String): ReminderOccurrence?

    @Upsert suspend fun put(item: MedicationLog)

    @Query("SELECT * FROM MedicationLog") fun watchMedicationLog(): Flow<List<MedicationLog>>

    @Query("SELECT * FROM MedicationLog WHERE id=:key")
    suspend fun getMedicationLog(key: String): MedicationLog?

    @Upsert suspend fun put(item: VoiceRecording)

    @Query("SELECT * FROM VoiceRecording") fun watchVoiceRecording(): Flow<List<VoiceRecording>>

    @Query("SELECT * FROM VoiceRecording WHERE id=:key")
    suspend fun getVoiceRecording(key: String): VoiceRecording?

    @Upsert suspend fun put(item: PdfHighlight)

    @Query("SELECT * FROM PdfHighlight") fun watchPdfHighlight(): Flow<List<PdfHighlight>>

    @Query("SELECT * FROM PdfHighlight WHERE id=:key")
    suspend fun getPdfHighlight(key: String): PdfHighlight?

    @Upsert suspend fun put(item: MedicineStock)

    @Query("SELECT * FROM MedicineStock") fun watchMedicineStock(): Flow<List<MedicineStock>>

    @Query("SELECT * FROM MedicineStock WHERE id=:key")
    suspend fun getMedicineStock(key: String): MedicineStock?

    @Upsert suspend fun put(item: StockTransaction)

    @Query("SELECT * FROM StockTransaction")
    fun watchStockTransaction(): Flow<List<StockTransaction>>

    @Query("SELECT * FROM StockTransaction WHERE id=:key")
    suspend fun getStockTransaction(key: String): StockTransaction?

    @Upsert suspend fun put(item: AuditLog)

    @Query("SELECT * FROM AuditLog") fun watchAuditLog(): Flow<List<AuditLog>>

    @Query("SELECT * FROM AuditLog WHERE id=:key") suspend fun getAuditLog(key: String): AuditLog?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<ReminderOccurrence>)

    @Query(
        "SELECT * FROM ReminderOccurrence WHERE status IN ('SCHEDULED','SNOOZED','TRIGGERED') ORDER BY due"
    )
    suspend fun pending(): List<ReminderOccurrence>

    @Query(
        "SELECT * FROM ReminderOccurrence WHERE status='TRIGGERED' OR (status IN ('SCHEDULED','SNOOZED') AND due<=:now)"
    )
    suspend fun due(now: Long): List<ReminderOccurrence>

    @Query("SELECT MIN(due) FROM ReminderOccurrence WHERE status IN ('SCHEDULED','SNOOZED')")
    suspend fun nextTime(): Long?

    @Query("SELECT * FROM Schedule WHERE active=1") suspend fun active(): List<Schedule>

    @Query("DELETE FROM PdfHighlight WHERE id=:key") suspend fun removeMark(key: String)

    @Query("DELETE FROM VoiceRecording WHERE id=:key") suspend fun removeVoice(key: String)
}

@Database(
    entities =
        [
            Patient::class,
            Prescription::class,
            Medicine::class,
            Schedule::class,
            ScheduleTime::class,
            ReminderOccurrence::class,
            MedicationLog::class,
            VoiceRecording::class,
            PdfHighlight::class,
            MedicineStock::class,
            StockTransaction::class,
            AuditLog::class,
        ],
    version = 2,
    exportSchema = false,
)
abstract class Db : RoomDatabase() {
    abstract fun store(): Store

    companion object {
        val migration =
            object : androidx.room.migration.Migration(1, 2) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS AuditLog (id TEXT NOT NULL PRIMARY KEY,detail TEXT NOT NULL,at INTEGER NOT NULL)"
                    )
                }
            }
    }
}

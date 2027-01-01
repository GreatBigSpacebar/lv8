package za.org.ecdoe.elevate.data.local

import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

@Entity(tableName = "cached_profiles")
data class CachedProfileEntity(
    @PrimaryKey val userId: String,
    val username: String,
    val email: String,
    val fullName: String,
    val designation: String,
    val jurisdiction: String,
    val schoolEmis: String?,
    val saceNumber: String?,
    val saceVerification: String,
    val persalNumber: String?,
    val persalVerification: String,
    val status: String,
    val syncedAtEpoch: Long,
)

@Entity(tableName = "cached_awards")
data class CachedAwardEntity(
    @PrimaryKey val awardId: String,
    val userId: String,
    val kind: String,
    val code: String,
    val title: String,
    val points: Int,
    val status: String,
    val verificationCode: String,
    val issuedAtEpoch: Long,
    val revokedAtEpoch: Long?,
)

@Entity(tableName = "cached_materials")
data class CachedMaterialEntity(
    @PrimaryKey val programmeId: String,
    val code: String,
    val title: String,
    val description: String,
    val certificateCode: String,
    val cptdPoints: Int,
    val durationDays: Int,
    val saceEndorsed: Boolean,
    val syncedAtEpoch: Long,
)

@Entity(tableName = "offline_action_queue")
data class OfflineActionEntity(
    @PrimaryKey val clientRequestId: String,
    val kind: String, // "checkin" or "evidence"
    val sessionId: String?,
    val checkInCode: String?,
    val enrollmentId: String?,
    val title: String?,
    val reflection: String?,
    val syncStatus: String, // "queued", "synced", "rejected"
    val lastMessage: String?,
    val createdAtEpoch: Long,
)

@Dao
interface ElevateCacheDao {
    @Query("SELECT * FROM cached_profiles WHERE userId = :userId")
    suspend fun getProfile(userId: String): CachedProfileEntity?

    @Query("SELECT * FROM cached_profiles ORDER BY fullName ASC")
    suspend fun listProfiles(): List<CachedProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(items: List<CachedProfileEntity>)

    @Query("SELECT * FROM cached_awards WHERE userId = :userId ORDER BY issuedAtEpoch DESC")
    suspend fun listAwardsForUser(userId: String): List<CachedAwardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAwards(items: List<CachedAwardEntity>)

    @Query("SELECT * FROM cached_materials ORDER BY title ASC")
    suspend fun listMaterials(): List<CachedMaterialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaterials(items: List<CachedMaterialEntity>)

    @Query("SELECT * FROM offline_action_queue WHERE syncStatus = 'queued' ORDER BY createdAtEpoch ASC")
    suspend fun listQueuedActions(): List<OfflineActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueAction(action: OfflineActionEntity)

    @Query("UPDATE offline_action_queue SET syncStatus = :status, lastMessage = :message WHERE clientRequestId = :clientRequestId")
    suspend fun markActionStatus(clientRequestId: String, status: String, message: String?)

    @Query("DELETE FROM offline_action_queue WHERE syncStatus = 'synced'")
    suspend fun clearSyncedActions()
}

@Database(
    entities = [
        CachedProfileEntity::class,
        CachedAwardEntity::class,
        CachedMaterialEntity::class,
        OfflineActionEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(ElevateLocalDatabaseConstructor::class)
abstract class ElevateLocalDatabase : RoomDatabase() {
    abstract fun cacheDao(): ElevateCacheDao
}

@Suppress("KotlinNoActualForExpect")
expect object ElevateLocalDatabaseConstructor : RoomDatabaseConstructor<ElevateLocalDatabase> {
    override fun initialize(): ElevateLocalDatabase
}

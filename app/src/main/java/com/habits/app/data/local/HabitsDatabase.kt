package com.habits.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName COLLATE NOCASE ASC, packageName ASC")
    fun observeAll(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAll(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppRuleEntity)

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun delete(packageName: String)

    @Query("UPDATE app_rules SET preventedCount = preventedCount + 1 WHERE packageName = :packageName")
    suspend fun incrementPrevented(packageName: String)

    @Query("UPDATE app_rules SET emergencyOverrideUntilMs = :untilMs WHERE packageName = :packageName")
    suspend fun setOverrideUntil(packageName: String, untilMs: Long)
}

@Dao
interface FocusScheduleDao {
    @Query("SELECT * FROM focus_schedules ORDER BY id ASC")
    fun observeAll(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules WHERE isEnabled = 1")
    suspend fun getEnabled(): List<FocusScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: FocusScheduleEntity): Long

    @Query("UPDATE focus_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM focus_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DailyUsageSnapshotDao {
    @Query("SELECT * FROM daily_usage_snapshots WHERE epochDay BETWEEN :startDay AND :endDay")
    suspend fun getRange(startDay: Long, endDay: Long): List<DailyUsageSnapshotEntity>

    @Query("SELECT epochDay, SUM(foregroundMs) AS totalMs FROM daily_usage_snapshots WHERE epochDay >= :fromDay GROUP BY epochDay")
    suspend fun getDailyTotalsSince(fromDay: Long): List<DailyTotalRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DailyUsageSnapshotEntity>)

    @Query("DELETE FROM daily_usage_snapshots WHERE epochDay < :keepFromDay")
    suspend fun pruneOlderThan(keepFromDay: Long)
}

data class DailyTotalRow(
    val epochDay: Long,
    val totalMs: Long
)

@Database(
    entities = [
        AppRuleEntity::class,
        FocusScheduleEntity::class,
        DailyUsageSnapshotEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HabitsDatabase : RoomDatabase() {
    abstract fun appRuleDao(): AppRuleDao
    abstract fun focusScheduleDao(): FocusScheduleDao
    abstract fun snapshotDao(): DailyUsageSnapshotDao

    companion object {
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_rules ADD COLUMN notifPolicyName TEXT NOT NULL DEFAULT 'AUTO'")
                // Clear pre-fix snapshots so UsageRepository backfills deduplicated INTERVAL_DAILY values.
                db.execSQL("DELETE FROM daily_usage_snapshots")
            }
        }
    }
}

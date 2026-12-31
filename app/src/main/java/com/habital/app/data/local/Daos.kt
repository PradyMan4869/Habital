package com.habital.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY sortOrder ASC, createdAtDate ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY sortOrder ASC, createdAtDate ASC")
    suspend fun getAll(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<HabitEntity>)

    @Update
    suspend fun update(entity: HabitEntity)

    @Query("UPDATE habits SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}

@Dao
interface ScheduleRuleDao {
    @Query("SELECT * FROM schedule_rules ORDER BY habitId ASC, version ASC")
    fun observeAll(): Flow<List<ScheduleRuleEntity>>

    @Query("SELECT * FROM schedule_rules ORDER BY habitId ASC, version ASC")
    suspend fun getAll(): List<ScheduleRuleEntity>

    @Query("SELECT * FROM schedule_rules WHERE habitId = :habitId ORDER BY version DESC LIMIT 1")
    suspend fun getLatestForHabit(habitId: String): ScheduleRuleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ScheduleRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ScheduleRuleEntity>)

    @Query("DELETE FROM schedule_rules WHERE habitId = :habitId")
    suspend fun deleteByHabitId(habitId: String): Int

    @Query("DELETE FROM schedule_rules")
    suspend fun deleteAll()
}

@Dao
interface CompletionEventDao {
    @Query("SELECT * FROM completion_events ORDER BY logicalDate ASC, completedAtEpochMs ASC")
    fun observeAll(): Flow<List<CompletionEventEntity>>

    @Query("SELECT * FROM completion_events ORDER BY logicalDate ASC, completedAtEpochMs ASC")
    suspend fun getAll(): List<CompletionEventEntity>

    @Query("SELECT * FROM completion_events WHERE habitId = :habitId AND logicalDate = :logicalDate LIMIT 1")
    suspend fun getForHabitOnDate(habitId: String, logicalDate: String): CompletionEventEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CompletionEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CompletionEventEntity>)

    @Query("DELETE FROM completion_events WHERE habitId = :habitId AND logicalDate = :logicalDate")
    suspend fun deleteForHabitOnDate(habitId: String, logicalDate: String): Int

    @Query("DELETE FROM completion_events WHERE habitId = :habitId")
    suspend fun deleteByHabitId(habitId: String): Int

    @Query("DELETE FROM completion_events")
    suspend fun deleteAll()
}

@Dao
interface PausePeriodDao {
    @Query("SELECT * FROM pause_periods ORDER BY startDate ASC")
    fun observeAll(): Flow<List<PausePeriodEntity>>

    @Query("SELECT * FROM pause_periods ORDER BY startDate ASC")
    suspend fun getAll(): List<PausePeriodEntity>

    @Query("SELECT * FROM pause_periods WHERE habitId IS NULL AND endDate IS NULL LIMIT 1")
    suspend fun getActiveGlobalPause(): PausePeriodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PausePeriodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<PausePeriodEntity>)

    @Query("UPDATE pause_periods SET endDate = :endDate WHERE id = :id")
    suspend fun closePause(id: String, endDate: String)

    @Query("DELETE FROM pause_periods WHERE habitId = :habitId")
    suspend fun deleteByHabitId(habitId: String): Int

    @Query("DELETE FROM pause_periods")
    suspend fun deleteAll()
}

@Dao
interface SrhiResponseDao {
    @Query("SELECT * FROM srhi_responses ORDER BY logicalDate ASC")
    fun observeAll(): Flow<List<SrhiResponseEntity>>

    @Query("SELECT * FROM srhi_responses ORDER BY logicalDate ASC")
    suspend fun getAll(): List<SrhiResponseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SrhiResponseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SrhiResponseEntity>)

    @Query("DELETE FROM srhi_responses WHERE habitId = :habitId")
    suspend fun deleteByHabitId(habitId: String): Int

    @Query("DELETE FROM srhi_responses")
    suspend fun deleteAll()
}

@Dao
interface CampaignStateDao {
    @Query("SELECT * FROM campaign_states ORDER BY startDate ASC")
    fun observeAll(): Flow<List<CampaignStateEntity>>

    @Query("SELECT * FROM campaign_states WHERE campaignId = :campaignId LIMIT 1")
    fun observeById(campaignId: String): Flow<CampaignStateEntity?>

    @Query("SELECT * FROM campaign_states ORDER BY startDate ASC")
    suspend fun getAll(): List<CampaignStateEntity>

    @Query("SELECT * FROM campaign_states WHERE campaignId = :campaignId LIMIT 1")
    suspend fun getById(campaignId: String): CampaignStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CampaignStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CampaignStateEntity>)

    @Query("DELETE FROM campaign_states")
    suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, createdAtDate DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, createdAtDate DESC")
    suspend fun getAll(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM tasks WHERE linkedHabitId = :habitId")
    suspend fun deleteByLinkedHabitId(habitId: String): Int

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface SubTaskDao {
    @Query("SELECT * FROM sub_tasks ORDER BY taskId ASC, sortOrder ASC")
    fun observeAll(): Flow<List<SubTaskEntity>>

    @Query("SELECT * FROM sub_tasks ORDER BY taskId ASC, sortOrder ASC")
    suspend fun getAll(): List<SubTaskEntity>

    @Query("SELECT * FROM sub_tasks WHERE taskId = :taskId ORDER BY sortOrder ASC")
    suspend fun getForTask(taskId: String): List<SubTaskEntity>

    @Query("SELECT * FROM sub_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SubTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SubTaskEntity>)

    @Query("DELETE FROM sub_tasks WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM sub_tasks WHERE taskId = :taskId")
    suspend fun deleteByTaskId(taskId: String): Int

    @Query("DELETE FROM sub_tasks")
    suspend fun deleteAll()
}

package com.pulsefit.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.pulsefit.core.data.local.entity.BodyMetricEntity
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.RoutineExerciseEntity
import com.pulsefit.core.data.local.entity.RoutineExerciseWithDetails
import com.pulsefit.core.data.local.entity.SetLogEntity
import com.pulsefit.core.data.local.entity.WorkoutLogEntity
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY id ASC")
    fun observeAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY id ASC")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun countExercises(): Int

    @Query("SELECT * FROM exercises WHERE muscleGroup = :muscleGroup AND id != :excludeId")
    suspend fun getAlternativesByMuscleGroup(muscleGroup: String, excludeId: Long): List<ExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: ExerciseEntity): Long

    @Query("UPDATE exercises SET name = :name, muscleGroup = :muscleGroup, description = :description WHERE id = :id")
    suspend fun updateExerciseMetadata(id: Long, name: String, muscleGroup: String, description: String)
}

@Dao
interface WorkoutPlanDao {
    @Query("SELECT * FROM workout_plans ORDER BY activePlan DESC, id DESC")
    fun observeWorkoutPlans(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plans ORDER BY id ASC")
    suspend fun getAllWorkoutPlans(): List<WorkoutPlanEntity>

    @Query("SELECT * FROM workout_plans WHERE activePlan = 1 LIMIT 1")
    fun observeActivePlan(): Flow<WorkoutPlanEntity?>

    @Query("SELECT * FROM workout_plans WHERE activePlan = 1 LIMIT 1")
    suspend fun getActivePlan(): WorkoutPlanEntity?

    @Query("SELECT COUNT(*) FROM workout_plans")
    suspend fun countPlans(): Int

    @Transaction
    @Query("SELECT * FROM routine_exercises WHERE planId = :planId ORDER BY orderIndex ASC, exerciseId ASC")
    fun observeRoutineExercisesForPlan(planId: Long): Flow<List<RoutineExerciseWithDetails>>

    @Transaction
    @Query("SELECT * FROM routine_exercises WHERE planId = :planId ORDER BY orderIndex ASC, exerciseId ASC")
    suspend fun getRoutineExercisesForPlan(planId: Long): List<RoutineExerciseWithDetails>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: WorkoutPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercises(items: List<RoutineExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercise(item: RoutineExerciseEntity)

    @Query("DELETE FROM routine_exercises WHERE planId = :planId")
    suspend fun deleteRoutineExercisesForPlan(planId: Long)

    @Query("DELETE FROM workout_plans WHERE generatedByAI = 1")
    suspend fun deleteAllAiPlans()

    @Query("DELETE FROM routine_exercises WHERE planId NOT IN (SELECT id FROM workout_plans)")
    suspend fun deleteOrphanRoutineExercises()

    @Query("DELETE FROM workout_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    @Query("UPDATE workout_plans SET activePlan = CASE WHEN id = :planId THEN 1 ELSE 0 END")
    suspend fun setActivePlan(planId: Long)
}

@Dao
interface WorkoutLogDao {
    @Query("SELECT * FROM workout_logs ORDER BY date DESC")
    fun observeWorkoutLogs(): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_logs WHERE date >= :sinceTimestamp ORDER BY date DESC")
    suspend fun getLogsSince(sinceTimestamp: Long): List<WorkoutLogEntity>

    @Query("DELETE FROM workout_logs WHERE planId IN (:planIds)")
    suspend fun deleteLogsForPlans(planIds: List<Long>)

    @Query("DELETE FROM workout_logs WHERE id = :id")
    suspend fun deleteWorkoutLogById(id: Long)

    @Query("DELETE FROM workout_logs")
    suspend fun deleteAllWorkoutLogs()

    @Query("SELECT * FROM set_logs WHERE workoutLogId = :workoutLogId")
    suspend fun getSetsForWorkout(workoutLogId: Long): List<SetLogEntity>

    @Query("SELECT * FROM set_logs ORDER BY id DESC")
    suspend fun getAllSetLogs(): List<SetLogEntity>

    @Query("SELECT COUNT(*) FROM set_logs WHERE workoutLogId = :workoutLogId")
    suspend fun countSetsForWorkout(workoutLogId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutLog(log: WorkoutLogEntity): Long

    @Update
    suspend fun updateWorkoutLog(log: WorkoutLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLog(setLog: SetLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLogs(setLogs: List<SetLogEntity>)

    @Query("DELETE FROM set_logs WHERE workoutLogId = :workoutLogId")
    suspend fun deleteSetsForWorkout(workoutLogId: Long)

    @Query("DELETE FROM set_logs")
    suspend fun deleteAllSetLogs()

    @Query("UPDATE workout_logs SET planId = :newPlanId WHERE planId = :oldPlanId")
    suspend fun reassignLogsPlanId(oldPlanId: Long, newPlanId: Long)

    @Query("UPDATE set_logs SET exerciseId = :newExerciseId WHERE workoutLogId = :workoutLogId AND exerciseId = :oldExerciseId")
    suspend fun updateSetExerciseIdForWorkout(workoutLogId: Long, oldExerciseId: Long, newExerciseId: Long)
}

@Dao
interface BodyMetricDao {
    @Query("SELECT * FROM body_metrics ORDER BY date DESC")
    fun observeBodyMetrics(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM body_metrics ORDER BY date DESC LIMIT 10")
    suspend fun getRecentMetrics(): List<BodyMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetric(metric: BodyMetricEntity): Long

    @RawQuery
    suspend fun checkpointWal(query: SupportSQLiteQuery): Int
}

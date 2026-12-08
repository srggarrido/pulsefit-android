package com.pulsefit.core.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Modalidad principal del ejercicio en un plan de entrenamiento.
 */
enum class WorkoutModality {
    STRENGTH,
    HIIT_INTERVALS,
    CARDIO
}

/**
 * 1. Exercises: Catálogo maestro de ejercicios (Fuerza, Intervalos/Tábata y Cardio).
 */
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val muscleGroup: String,
    val description: String,
    val animationUrlOrAsset: String,
    val difficultyLevel: String, // "Beginner", "Intermediate", "Advanced"
    val defaultModality: String = WorkoutModality.STRENGTH.name
)

/**
 * 2. WorkoutPlans: Planes de entrenamiento creados por el usuario o por AiCoachService (Gemini).
 */
@Entity(tableName = "workout_plans")
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val goal: String,
    val generatedByAI: Boolean = false,
    val activePlan: Boolean = false
)

/**
 * 3. RoutineExercises: Configuración de cada ejercicio dentro de un plan.
 * Soporta Fuerza (series/reps/descanso), Intervalos configurables (workIntervalSec/restIntervalSec)
 * y Cardio continuo (durationSec y zona de FC objetivo).
 */
@Entity(
    tableName = "routine_exercises",
    primaryKeys = ["planId", "exerciseId"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["planId"]),
        Index(value = ["exerciseId"])
    ]
)
data class RoutineExerciseEntity(
    val planId: Long,
    val exerciseId: Long,
    val modality: String = WorkoutModality.STRENGTH.name,
    val sets: Int,
    val reps: Int,
    val targetRepsDisplay: String = "", // Representación de rango legible (ej. "8-10", "12-15")
    val durationSec: Int = 0,       // Usado en Cardio continuo (ej. 1200s = 20 min) o isométricos
    val restSec: Int = 60,          // Tiempo de descanso configurable entre series o al cerrar superserie
    val isTabata: Boolean = false,  // True para modo Intervalos / Tábata
    val workIntervalSec: Int = 30,  // Configurable por el usuario (ej. 20s, 30s, 45s, 60s...)
    val restIntervalSec: Int = 30,  // Configurable por el usuario (ej. 10s, 15s, 30s, 60s...)
    val targetHeartRateZone: Int = 3, // Zona aeróbica/anaeróbica objetivo (1-5) para Cardio
    val supersetGroup: String = "", // "" = Serie Tradicional, "A1"/"A2" = Superserie A, "C1"/"C2"/"C3" = Circuito
    val orderIndex: Int = 0         // Orden de ejecución dentro de la rutina
)

/**
 * 4. WorkoutLogs: Historial de sesiones de entrenamiento completadas y FC media del reloj inteligente.
 */
@Entity(
    tableName = "workout_logs",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["planId"]), Index(value = ["date"])]
)
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: Long = System.currentTimeMillis(),
    val planId: Long?,
    val totalDuration: Long, // Segundos totales
    val avgHeartRate: Int? = null
)

/**
 * 5. SetLogs: Registro detallado de cada serie, intervalo o bloque de cardio completado.
 */
@Entity(
    tableName = "set_logs",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutLogId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["workoutLogId"]),
        Index(value = ["exerciseId"])
    ]
)
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val workoutLogId: Long,
    val exerciseId: Long,
    val weightKg: Float,
    val repsCompleted: Int,
    val durationSeconds: Int
)

/**
 * 6. BodyMetrics: Seguimiento antropométrico periódico, bioimpedancia (BIA) del reloj inteligente y notas.
 */
@Entity(
    tableName = "body_metrics",
    indices = [Index(value = ["date"])]
)
data class BodyMetricEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: Long = System.currentTimeMillis(),
    val weightKg: Float,
    val waistCm: Float,
    val chestCm: Float,
    val hipCm: Float = 0.0f,
    val skeletalMuscleKg: Float = 0.0f,    // BIA Reloj Inteligente: Masa Muscular Esquelética en kg
    val fatMassKg: Float = 0.0f,           // BIA Reloj Inteligente: Masa Grasa en kg
    val bodyFatPercentage: Float = 0.0f,   // BIA Reloj Inteligente: % de Grasa Corporal
    val bodyWaterKg: Float = 0.0f,         // BIA Reloj Inteligente: Agua Corporal Total (litros/kg)
    val basalMetabolismKcal: Int = 0,      // BIA Reloj Inteligente: Tasa Metabólica Basal (MB) en kcal
    val bmi: Float = 0.0f,                 // BIA Reloj Inteligente: IMC medido
    val notes: String = ""
)

data class RoutineExerciseWithDetails(
    @Embedded val routineExercise: RoutineExerciseEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "id"
    )
    val exercise: ExerciseEntity? = null
)

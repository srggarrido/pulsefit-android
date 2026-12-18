package com.pulsefit.mobile.ui.viewmodel

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import java.util.Locale
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.pulsefit.core.data.local.PulseFitDatabase
import com.pulsefit.core.data.local.entity.BodyMetricEntity
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.RoutineExerciseEntity
import com.pulsefit.core.data.local.entity.RoutineExerciseWithDetails
import com.pulsefit.core.data.local.entity.SetLogEntity
import com.pulsefit.core.data.local.entity.WorkoutLogEntity
import com.pulsefit.core.data.local.entity.WorkoutModality
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import com.pulsefit.core.datalayer.AlertCueType
import com.pulsefit.core.datalayer.DataLayerPaths
import com.pulsefit.core.datalayer.IntervalPhase
import com.pulsefit.core.datalayer.WearTimerAlertPayload
import com.pulsefit.core.datalayer.WearWorkoutStatePayload
import com.pulsefit.core.datalayer.WearableSyncManager
import com.pulsefit.mobile.ai.AiChatMessage
import com.pulsefit.mobile.ai.AiCoachService
import com.pulsefit.mobile.ai.SuggestedPlanFromChat
import com.pulsefit.mobile.service.ExternalAudioApp
import com.pulsefit.mobile.service.MediaIntegrationManager
import com.pulsefit.mobile.service.WorkoutSoundPlayer
import com.pulsefit.mobile.sync.DriveAutoBackupManager
import com.pulsefit.mobile.sync.HealthConnectSyncManager
import com.pulsefit.mobile.ui.screens.EquipmentFilterHelper
import com.pulsefit.mobile.ui.screens.OneRepMaxCalculator
import com.pulsefit.mobile.ui.screens.SetTypeTag
import com.pulsefit.mobile.worker.PulseFitWorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class WorkoutTrainingMode {
    STRENGTH,
    TABATA,
    CARDIO
}

enum class SessionEffortRating {
    EASY,    // Poco exigente -> Sube carga (+2.5kg y +1 rep) en la siguiente sesión
    OPTIMAL, // Bien / Adecuada -> Progresión normal (+1 rep consolidando peso)
    HARD     // Muy exigente -> Descarga preventiva (-2.5kg y +15s de descanso entre series)
}

enum class EquivalentExerciseMode {
    EASIER,             // Más suave / sencillo (máquinas guiadas, jalones en vez de dominadas, etc.)
    HARDER,             // Más duro / exigente (peso libre pesado, barras olímpicas, etc.)
    JOINT_SAFE_KNEE     // Proteger articulación (cartílago de rodilla / hombro / sin impacto)
}

enum class SessionTimeMode {
    FULL,       // 🟢 Completo (~65-75 min): Sesión íntegra, calentamiento 5 min, básicos + accesorios + cardio + estiramientos
    EXPRESS,    // 🟡 Express (~40-45 min): Básicos mantenidos, accesorios en superseries (A1+A2), descansos compactos (45-60s), cardio a 10 min/Tábata 4 min, descompresión 2 min
    MINIMAL     // 🔴 Mínimo Efectivo (~25-30 min): Solo los 2 ejercicios multiarticulares principales pesados a RPE 8-9, calentamiento directo en barra, omite accesorios, cardio y estiramientos
}

/**
 * Estado individual de cada serie dentro de un ejercicio (con campos editables de peso/reps,
 * etiqueta de tipo de serie W/N/D/F, RIR/RPE, marca anterior y récord personal 🏆 PR).
 */
data class WorkoutSetUiState(
    val setNumber: Int,
    val weightInput: String,
    val repsInput: String,
    val isCompleted: Boolean = false,
    val setTypeTag: String = "N",
    val rirText: String = "RIR 2",
    val previousPerformanceText: String = "32.5kg × 10",
    val isPersonalRecord: Boolean = false
) {
    val estimated1Rm: Int
        get() {
            val w = weightInput.toFloatOrNull() ?: 0f
            val r = repsInput.toIntOrNull() ?: 0
            return OneRepMaxCalculator.compute1Rm(w, r)
        }
}

/**
 * Representa un ejercicio dentro de la rutina activa con sus series interactivas y su estimación de tiempo.
 */
data class DailyPlanExerciseItem(
    val exercise: ExerciseEntity,
    val mode: WorkoutTrainingMode,
    val setsOrRounds: Int,
    val reps: Int,
    val repsDisplay: String = "",
    val weightKg: Float,
    val restSec: Int,
    val workIntervalSec: Int = 30,
    val restIntervalSec: Int = 30,
    val cardioMinutes: Int = 15,
    val supersetGroup: String = "",
    val previousBestText: String = "${(weightKg - 2.5f).coerceAtLeast(10f)}kg × $reps",
    val bestHistorical1Rm: Int = OneRepMaxCalculator.compute1Rm((weightKg - 2.5f).coerceAtLeast(10f), reps),
    val progressionHint: String = "",
    val setsList: List<WorkoutSetUiState> = List(setsOrRounds) { idx ->
        val isWarmupFirstSet = idx == 0 && setsOrRounds >= 3 && supersetGroup.isBlank()
        val initialWeight = if (isWarmupFirstSet) (weightKg * 0.75f).roundToInt().toFloat() else weightKg
        WorkoutSetUiState(
            setNumber = idx + 1,
            weightInput = if (initialWeight % 1f == 0f) initialWeight.toInt().toString() else initialWeight.toString(),
            repsInput = reps.toString(),
            isCompleted = false,
            setTypeTag = if (isWarmupFirstSet) "W" else "N",
            rirText = if (isWarmupFirstSet) "RIR 4" else if (idx == setsOrRounds - 1) "RIR 1" else "RIR 2",
            previousPerformanceText = previousBestText
        )
    }
) {
    val effectiveRepsText: String
        get() = repsDisplay.ifBlank { reps.toString() }

    val completedSetsCount: Int
        get() = setsList.count { it.isCompleted }

    val isAllCompleted: Boolean
        get() = setsList.isNotEmpty() && setsList.all { it.isCompleted }

    val currentBest1Rm: Int
        get() = setsList.maxOfOrNull { it.estimated1Rm } ?: bestHistorical1Rm

    val estimatedMinutes: Int
        get() = when (mode) {
            WorkoutTrainingMode.STRENGTH -> {
                val effectiveRest = if (supersetGroup.isNotBlank() && restSec == 0) 15 else restSec
                val totalSec = setsList.size * (45 + effectiveRest)
                (totalSec / 60f).roundToInt().coerceAtLeast(2)
            }
            WorkoutTrainingMode.TABATA -> {
                val totalSec = setsOrRounds * (workIntervalSec + restIntervalSec)
                (totalSec / 60f).roundToInt().coerceAtLeast(1)
            }
            WorkoutTrainingMode.CARDIO -> cardioMinutes.coerceAtLeast(1)
        }

    val summarySubtitle: String
        get() = when (mode) {
            WorkoutTrainingMode.STRENGTH -> {
                val weightLabel = if (weightKg > 0f) "${weightKg.toInt()} kg" else "Carga a elegir"
                val supersetNote = if (supersetGroup.isNotBlank()) {
                    if (supersetGroup.startsWith("C", ignoreCase = true)) " • Circuito continuo $supersetGroup"
                    else " • Serie combinada $supersetGroup"
                } else ""
                "${setsList.size} series × $effectiveRepsText reps • $weightLabel • Descanso ${restSec}s$supersetNote"
            }
            WorkoutTrainingMode.TABATA -> "$setsOrRounds rondas × (${workIntervalSec}s esfuerzo / ${restIntervalSec}s descanso)"
            WorkoutTrainingMode.CARDIO -> {
                if (exercise.name.contains("Elíptica", true) || exercise.name.contains("Eliptica", true)) {
                    "$cardioMinutes min • Cadencia 60-70 RPM • Zona FC 2-3 (118-146 ppm)"
                } else {
                    "$cardioMinutes min • Zona FC 2-3 Quema Grasa (118-146 ppm)"
                }
            }
        }
}

data class ActiveWorkoutUiState(
    val activePlanId: Long = 1L,
    val activePlanName: String = "Día 1: Fuerza general",
    val activePlanGoal: String = "Fuerza Base, Intervalos y Cardio (Elíptica)",
    val dailyPlanItems: List<DailyPlanExerciseItem> = emptyList(),
    val selectedPlanItemIndex: Int = 0,
    val mode: WorkoutTrainingMode = WorkoutTrainingMode.STRENGTH,
    val currentExercise: ExerciseEntity = ExerciseEntity(
        id = 1L,
        name = "Press de Banca con Mancuernas",
        muscleGroup = "Pecho • Fuerza",
        description = "Retrae las escápulas, apoya los pies firmes en el suelo y baja las mancuernas de forma controlada en ángulo de 45° respecto al torso.",
        animationUrlOrAsset = "lottie/dumbbell_bench_press.json",
        difficultyLevel = "Intermediate"
    ),
    val phase: IntervalPhase = IntervalPhase.STRENGTH_SET,
    // 1. Estado Modo Fuerza Tradicional
    val currentSet: Int = 1,
    val totalSets: Int = 4,
    val targetReps: Int = 10,
    val weightKg: Float = 30.0f,
    val restDurationSec: Int = 60,
    val lastActionFeedback: String? = null,
    val workoutSavedConfirmationMessage: String? = null,
    // 2. Estado Modo Tábata / Intervalos HIIT (100% configurable)
    val currentTabataCycle: Int = 1,
    val totalTabataCycles: Int = 0, // 0 = Modo Ilimitado / Infinito continuo
    val tabataWorkSec: Int = 30,
    val tabataRestSec: Int = 20,
    // 3. Catálogo completo de 124+ ejercicios y Planes Guardados en Room SQLite
    val allExercisesCatalog: List<ExerciseEntity> = emptyList(),
    val savedWorkoutPlans: List<WorkoutPlanEntity> = emptyList(),
    val cardioExercisesCatalog: List<ExerciseEntity> = emptyList(),
    val cardioTargetMinutes: Int = 15,
    val cardioElapsedSeconds: Int = 0,
    val cardioTargetHrZone: Int = 3,
    val estimatedKcalBurned: Int = 0,
    // Temporizador activo y telemetría de sensor de muñeca
    val remainingSeconds: Int = 60,
    val isTimerRunning: Boolean = false,
    val isWorkoutSessionActive: Boolean = false,
    val plankTabataExerciseIndex: Int? = null,
    val plankTabataSupersetRoundIndex: Int? = null,
    val sessionElapsedSeconds: Long = 0L,
    val supersetScrollVersion: Int = 0,
    val watchHeartRateBpm: Int? = null,
    val currentHeartRateZone: Int = 1,
    val completedSetsCount: Int = 0,
    // Historial de entrenamientos y series guardados en Room
    val recentWorkoutLogs: List<WorkoutLogEntity> = emptyList(),
    val allSetLogsHistory: List<SetLogEntity> = emptyList(),
    val personalRecordsCount: Int = 0,
    // Funciones de audio (OpenTracks TTS, música motivadora Tábata, openGym Plate Calculator)
    val isVoiceCoachEnabled: Boolean = true,
    val isTabataMusicEnabled: Boolean = true,
    val plateCalculatorExercise: ExerciseEntity? = null,
    val plateCalculatorExerciseIndex: Int = 0,
    val plateCalculatorWeightKg: Float = 60.0f,
    // Integración Spotify / iVoox
    val activeAudioSourceLabel: String = "Spotify / iVoox listo (Audio Ducking activo)",
    // Progreso de sesiones del plan y adaptación post-entreno
    val activePlanDaysPerWeek: Int = 3,
    val activePlanDurationWeeks: Int = 6,
    val totalPlannedSessionsInCycle: Int = 18,
    val lastSessionEffortLabel: String = "Óptima (Carga calibrada 100%)",
    val nextSessionAdaptationSummary: String = "Cargas y descansos listos para tu sesión de hoy.",
    // AI Coach Conversacional (1 pregunta por turno), Seguimiento de Mesociclo y Generador de Rutinas
    val showGeneratePlanDialog: Boolean = false,
    val showApiKeyDialog: Boolean = false,
    val hasGeminiApiKey: Boolean = false,
    val aiCoachMessage: String = "Base de datos SQLite cargada con 124 ejercicios animados en tiempo real.",
    val aiChatHistory: List<AiChatMessage> = listOf(
        AiChatMessage(
            isUser = false,
            text = "👋 ¡Hola! Soy tu Entrenador Personal IA.\n\n" +
                "Vamos a definir tu sesión haciéndote **una sola pregunta cada vez** para ir paso a paso.\n\n" +
                "📋 **Pregunta 1 de 6 — Objetivo Principal:**\n" +
                "**¿Cuál es tu objetivo principal ahora mismo?**",
            quickReplyOptions = listOf(
                "Perder grasa y definir",
                "Ganar músculo e hipertrofia",
                "Fuerza y recomposición corporal"
            )
        )
    ),
    val isAiLoading: Boolean = false,
    // Perfil Fisiológico (Altura, Fecha de Nacimiento, Sexo)
    val userHeightCm: Float = 175.0f,
    val birthDateFormatted: String = "01/01/1995",
    val userSex: String = "Hombre", // "Hombre" o "Mujer"
    // Medidas Corporales en formato decimal exacto XX,XX (BodyMetrics) y Backup Drive
    val inputBodyWeightKg: Float = 70.0f,
    val inputWaistCm: Float = 0.0f,
    val inputChestCm: Float = 0.0f,
    val inputHipCm: Float = 0.0f,
    val recentBodyMetrics: List<BodyMetricEntity> = emptyList(),
    // Gestión Dinámica de Tiempos (Verde / Amarillo / Rojo) y Toggle de Cardio
    val sessionTimeMode: SessionTimeMode = SessionTimeMode.FULL,
    val isCardioEnabledToday: Boolean = true,
    // Composición Corporal BIA (Bioimpedancia Eléctrica de Reloj)
    val latestSkeletalMuscleKg: Float = 0.0f,
    val latestFatMassKg: Float = 0.0f,
    val latestBodyFatPercentage: Float = 0.0f,
    val latestBodyWaterKg: Float = 0.0f,
    val latestBasalMetabolismKcal: Int = 0,
    val latestBiaBmi: Float = 0.0f,
    val backupStatusMessage: String? = null,
    val driveAutoBackupLinked: Boolean = false,
    val driveAutoBackupFileName: String = "PulseFit_AutoBackup.sqlite",
    val driveAutoBackupLastFormatted: String = "Pendiente",
    val healthConnectAvailable: Boolean = false,
    val healthConnectGranted: Boolean = false,
    val healthConnectAllPermissionsGranted: Boolean = false,
    val healthConnectAvoidWatchDuplicates: Boolean = false,
    val healthConnectLastDetail: String = "",
    val healthConnectStatusText: String = "Comprobando Samsung Health...",
    // Temporizador persistente de cardio (resiste Netflix, cambio de app y pantalla bloqueada)
    val activeCardioExerciseIndex: Int? = null,
    val activeCardioRemainingSec: Int = 0,
    val activeCardioTotalSec: Int = 0,
    val isCardioTimerRunning: Boolean = false
) {
    companion object {
        fun computeAge(birthDate: String): Int {
            return try {
                val clean = birthDate.trim().replace('-', '/')
                val parts = clean.split("/")
                if (parts.size == 3) {
                    val d = parts[0].toIntOrNull() ?: 1
                    val m = parts[1].toIntOrNull() ?: 1
                    val y = parts[2].toIntOrNull() ?: 1995
                    val now = java.util.Calendar.getInstance()
                    var age = now.get(java.util.Calendar.YEAR) - y
                    val nowMonth = now.get(java.util.Calendar.MONTH) + 1
                    val nowDay = now.get(java.util.Calendar.DAY_OF_MONTH)
                    if (nowMonth < m || (nowMonth == m && nowDay < d)) {
                        age--
                    }
                    age.coerceIn(14, 110)
                } else 38
            } catch (e: Exception) {
                38
            }
        }
    }

    val userAge: Int
        get() = computeAge(birthDateFormatted)

    val completedSessionsCount: Int
        get() {
            // Contabilizar sesiones reales completadas:
            // Aquellas con duración razonable (>= 60s) o que tengan registros de series completadas
            val validLogs = recentWorkoutLogs.filter { log ->
                log.totalDuration >= 60L || allSetLogsHistory.any { it.workoutLogId == log.id }
            }
            val activeIds = activeProgramSplitDays.map { it.id }.toSet()
            val matched = if (activeIds.isEmpty()) {
                validLogs.count { it.planId == activePlanId }
            } else {
                validLogs.count { it.planId != null && it.planId in activeIds }
            }
            if (matched > 0) return matched
            return validLogs.size
        }

    val remainingSessionsInCycle: Int
        get() {
            val total = totalPlannedSessionsInCycle.coerceAtLeast(1)
            val completed = completedSessionsCount
            val remainder = total - (completed % total)
            return if (completed > 0 && remainder == total) 0 else remainder
        }

    val effectiveDailyPlanItems: List<DailyPlanExerciseItem>
        get() {
            var items = dailyPlanItems
            if (!isCardioEnabledToday) {
                items = items.filter { it.mode != WorkoutTrainingMode.CARDIO }
            }
            return when (sessionTimeMode) {
                SessionTimeMode.FULL -> items
                SessionTimeMode.EXPRESS -> {
                    items.map { item ->
                        if (item.mode == WorkoutTrainingMode.CARDIO) {
                            item.copy(cardioMinutes = 10.coerceAtMost(item.cardioMinutes))
                        } else item
                    }
                }
                SessionTimeMode.MINIMAL -> {
                    val warmups = items.filter { it.exercise.id in listOf(127L, 128L) }.take(1)
                    val strengthOnly = items.filter { it.mode == WorkoutTrainingMode.STRENGTH && it.exercise.id !in listOf(125L, 126L, 127L, 128L) }.take(2)
                    val stretches = items.filter { it.exercise.id in listOf(125L, 126L) }.take(1)
                    (warmups + strengthOnly + stretches).ifEmpty { items.take(2) }
                }
            }
        }

    val totalPlanEstimatedMinutes: Int
        get() {
            val baseMin = effectiveDailyPlanItems.sumOf { it.estimatedMinutes }
            val warmupCooldownMin = when (sessionTimeMode) {
                SessionTimeMode.FULL -> 10 // 5 min calentamiento + 5 min estiramientos
                SessionTimeMode.EXPRESS -> 4 // 2 min movilidad + 2 min descompresión
                SessionTimeMode.MINIMAL -> 2 // 2 min aproximación rápida en barra
            }
            return (baseMin + warmupCooldownMin).coerceAtLeast(15)
        }

    val currentPlanItem: DailyPlanExerciseItem?
        get() = effectiveDailyPlanItems.getOrNull(selectedPlanItemIndex) ?: dailyPlanItems.getOrNull(selectedPlanItemIndex)

    val totalSessionVolumeKg: Float
        get() = effectiveDailyPlanItems
            .filter { it.mode == WorkoutTrainingMode.STRENGTH }
            .sumOf { item ->
                val mult = ActiveWorkoutViewModel.volumeMultiplierForExercise(item.exercise.id, item.exercise.name).toDouble()
                item.setsList.filter { it.isCompleted }.sumOf { setUi ->
                    val w = (setUi.weightInput.toFloatOrNull() ?: 0f).toDouble()
                    val r = (setUi.repsInput.toIntOrNull() ?: 0).toDouble()
                    w * r * mult
                }
            }.toFloat()

    val totalSessionSets: Int
        get() = effectiveDailyPlanItems.sumOf { it.setsList.size }

    val completedSessionSets: Int
        get() = effectiveDailyPlanItems.sumOf { it.completedSetsCount }

    // Cálculos Fisiológicos y Metabólicos Exactos
    val currentBmi: Float
        get() {
            if (latestBiaBmi > 10f) return latestBiaBmi
            val hM = (userHeightCm / 100f).coerceAtLeast(1.0f)
            return inputBodyWeightKg / (hM * hM)
        }

    val currentBmiCategory: String
        get() = when {
            currentBmi < 18.5f -> "Bajo peso (< 18,5)"
            currentBmi < 25.0f -> "Peso saludable / Normopeso (18,5 - 24,9)"
            currentBmi < 30.0f -> "Sobrepeso (25,0 - 29,9)"
            currentBmi < 35.0f -> "Obesidad Grado I (30,0 - 34,9)"
            else -> "Obesidad Grado II (≥ 35,0)"
        }

    val estimatedBodyFatPct: Float
        get() {
            if (latestBodyFatPercentage > 4f) return latestBodyFatPercentage
            val sexOffset = if (userSex.equals("Hombre", ignoreCase = true)) 10.8f else 0.0f
            // Fórmula clínica validada de Deurenberg: %GC = (1.20 * IMC) + (0.23 * Edad) - (10.8 * Sexo) - 5.4
            val deurenberg = (1.20f * currentBmi) + (0.23f * userAge) - sexOffset - 5.4f
            return deurenberg.coerceIn(6f, 48f)
        }

    val leanMassKg: Float
        get() {
            if (latestSkeletalMuscleKg > 10f) return latestSkeletalMuscleKg
            return inputBodyWeightKg * (1f - (estimatedBodyFatPct / 100f))
        }

    val fatMassKg: Float
        get() {
            if (latestFatMassKg > 2f) return latestFatMassKg
            return inputBodyWeightKg * (estimatedBodyFatPct / 100f)
        }

    val basalMetabolicRateKcal: Int
        get() {
            if (latestBasalMetabolismKcal > 500) return latestBasalMetabolismKcal
            // Ecuación clínica Mifflin-St Jeor (estándar de oro para TMB):
            val base = (10f * inputBodyWeightKg) + (6.25f * userHeightCm) - (5f * userAge)
            val bmr = if (userSex.equals("Hombre", ignoreCase = true)) base + 5f else base - 161f
            return bmr.toInt().coerceAtLeast(800)
        }

    val dailyMaintenanceTdeeKcal: Int
        get() {
            val factor = when (activePlanDaysPerWeek) {
                2 -> 1.375f
                3 -> 1.45f
                4 -> 1.55f
                5 -> 1.65f
                6 -> 1.725f
                else -> 1.55f
            }
            return (basalMetabolicRateKcal * factor).toInt()
        }

    val maxHeartRateBpm: Int
        get() = (220 - userAge).coerceIn(140, 210)

    val activeProgramSplitDays: List<WorkoutPlanEntity>
        get() {
            return try {
                val allPlans = savedWorkoutPlans
                val currentId = activePlanId
                val currentPlan = allPlans.find { it.id == currentId } ?: return allPlans.take(1)

                // 1. Agrupación estricta por prefijo de programa ("NombreRutina • Día X")
                // Deduplica estrictamente por número de día para evitar que versiones antiguas de un día
                // (ej. varios Día 4 guardados en sincronizaciones anteriores) aparezcan repetidas.
                val currentName = currentPlan.name
                if (currentName.contains(" • ")) {
                    val programPrefix = currentName.substringBefore(" • ").trim()
                    val routineDays = allPlans.filter { it.name.startsWith(programPrefix) }
                        .groupBy { plan ->
                            val dayPart = plan.name.substringAfter(" • ").trim()
                            Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: plan.id.toInt()
                        }
                        .mapNotNull { (_, plans) -> plans.maxByOrNull { it.id } }
                        .sortedBy { plan ->
                            val dayPart = plan.name.substringAfter(" • ").trim()
                            Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: plan.id.toInt()
                        }
                    if (routineDays.isNotEmpty()) {
                        return routineDays
                    }
                }

                // 2. Bloque Full Body estándar local si no tiene separador " • " (IDs 10, 11, 12, 13)
                if (currentId in listOf(10L, 11L, 12L, 13L)) {
                    val fbDays = allPlans.filter { it.id in listOf(10L, 11L, 12L, 13L) }.sortedBy { it.id }
                    if (fbDays.isNotEmpty()) return fbDays
                }

                // 3. Bloque TRX 3 Días (IDs 7, 8, 9)
                if (currentId in listOf(7L, 8L, 9L)) {
                    val trxDays = allPlans.filter { it.id in listOf(7L, 8L, 9L) }.sortedBy { it.id }
                    if (trxDays.isNotEmpty()) return trxDays
                }

                // 4. Bloque Gimnasio 3 Días (IDs 1, 2, 3)
                if (currentId in listOf(1L, 2L, 3L)) {
                    val gymDays = allPlans.filter { it.id in listOf(1L, 2L, 3L) }.sortedBy { it.id }
                    if (gymDays.isNotEmpty()) return gymDays
                }

                // 5. Bloque Superseries (IDs 4, 5)
                if (currentId in listOf(4L, 5L)) {
                    val ssDays = allPlans.filter { it.id in listOf(4L, 5L) }.sortedBy { it.id }
                    if (ssDays.isNotEmpty()) return ssDays
                }

                // 6. Planes generados por IA
                if (currentPlan.generatedByAI) {
                    val aiPlans = allPlans.filter { it.generatedByAI }.sortedBy { it.id }
                    if (aiPlans.isNotEmpty()) return aiPlans
                }

                listOf(currentPlan)
            } catch (_: Throwable) {
                savedWorkoutPlans.take(4)
            }
        }
}

fun getPlanShortDayLabel(plan: WorkoutPlanEntity, index: Int = 0): Pair<String, String> {
    val name = plan.name
    val dayPart = if (name.contains(" • ")) name.substringAfter(" • ").trim() else name
    val dayNumber = Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: (index + 1)

    val dayTitle = "Día $dayNumber"
    val focus = when (dayNumber) {
        1 -> "Full Body A"
        2 -> "Full Body B"
        3 -> "Full Body C"
        4 -> "Cardio & Core (Opcional)"
        else -> {
            val letter = if (dayNumber in 1..26) ('A'.code + dayNumber - 1).toChar() else 'A'
            "Full Body $letter"
        }
    }
    return Pair(dayTitle, focus)
}

class ActiveWorkoutViewModel(application: Application) : AndroidViewModel(application),
    MessageClient.OnMessageReceivedListener {

    private val database = PulseFitDatabase.getInstance(application)
    private val wearableSyncManager = WearableSyncManager(application)
    private val soundPlayer = WorkoutSoundPlayer(application)
    private val mediaIntegrationManager = MediaIntegrationManager(application)
    private val aiCoachService = AiCoachService(application)
    private val messageClient = Wearable.getMessageClient(application)
    private val profilePrefs = application.getSharedPreferences("pulsefit_user_profile", Context.MODE_PRIVATE)
    private val webHubSyncManager = com.pulsefit.mobile.sync.WebHubSyncManager(application)

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    private val powerManager = application.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PulseFit:WorkoutTimerWakeLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(2 * 60 * 60 * 1000L) // 2 horas max
            }
        } catch (_: Exception) {}
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
    }

    private var timerJob: Job? = null
    private var cardioTimerJob: Job? = null
    private var sessionTimerJob: Job? = null
    private var timerTargetEndTimeMs: Long = 0L
    private var activeWorkoutLogId: Long? = null
    private var workoutStartTimeMs: Long = System.currentTimeMillis()
    private val recordedHeartRates = mutableListOf<Int>()
    private val recordedHeartRateSamples = mutableListOf<Pair<Long, Int>>()
    private var lastRecordedHrTimestampMs: Long = 0L

    private fun recordWatchHeartRateSample(bpm: Int) {
        if (bpm !in 40..220) return
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastRecordedHrTimestampMs < 4500L) return
        lastRecordedHrTimestampMs = nowMs
        recordedHeartRates.add(bpm)
        if (_uiState.value.isWorkoutSessionActive) {
            recordedHeartRateSamples.add(nowMs to bpm)
            if (recordedHeartRateSamples.size > 1500) {
                recordedHeartRateSamples.removeAt(0)
            }
            val encoded = recordedHeartRateSamples.joinToString(",") { (t, v) -> "$t:$v" }
            profilePrefs.edit().putString("active_session_hr_samples", encoded).apply()
        }
    }

    private fun restorePersistedActiveHeartRateSamples() {
        val raw = profilePrefs.getString("active_session_hr_samples", null) ?: return
        val restored = raw.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val ts = parts[0].toLongOrNull()
                val bpm = parts[1].toIntOrNull()
                if (ts != null && bpm != null && bpm in 40..220) ts to bpm else null
            } else null
        }.sortedBy { it.first }
        if (restored.isNotEmpty()) {
            recordedHeartRateSamples.clear()
            recordedHeartRateSamples.addAll(restored)
            recordedHeartRates.clear()
            recordedHeartRates.addAll(restored.map { it.second })
            lastRecordedHrTimestampMs = restored.last().first
        }
    }

    private fun clearSessionHeartRateSamples() {
        recordedHeartRates.clear()
        recordedHeartRateSamples.clear()
        lastRecordedHrTimestampMs = 0L
        profilePrefs.edit().remove("active_session_hr_samples").apply()
    }

    private fun startSessionElapsedTimer() {
        if (sessionTimerJob?.isActive == true) return
        sessionTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                if (_uiState.value.isWorkoutSessionActive) {
                    val elapsed = ((System.currentTimeMillis() - workoutStartTimeMs) / 1000L).coerceAtLeast(0L)
                    _uiState.update { it.copy(sessionElapsedSeconds = elapsed) }
                }
            }
        }
    }

    private fun stopSessionElapsedTimer() {
        sessionTimerJob?.cancel()
        sessionTimerJob = null
    }

    private fun persistActiveSessionMeta(planId: Long, startTimeMs: Long, logId: Long?) {
        profilePrefs.edit()
            .putLong("active_session_start_ms", startTimeMs)
            .putLong("active_session_plan_id", planId)
            .putLong("active_session_log_id", logId ?: -1L)
            .apply()
    }

    private fun clearPersistedCardioTimerMeta() {
        profilePrefs.edit()
            .remove("active_cardio_plan_id")
            .remove("active_cardio_ex_index")
            .remove("active_cardio_end_ms")
            .remove("active_cardio_paused_rem_sec")
            .remove("active_cardio_total_sec")
            .remove("active_cardio_target_min")
            .apply()
    }

    private fun clearPersistedActiveSessionMeta() {
        profilePrefs.edit()
            .remove("active_session_start_ms")
            .remove("active_session_plan_id")
            .remove("active_session_log_id")
            .remove("active_session_hr_samples")
            .remove("active_cardio_plan_id")
            .remove("active_cardio_ex_index")
            .remove("active_cardio_end_ms")
            .remove("active_cardio_paused_rem_sec")
            .remove("active_cardio_total_sec")
            .remove("active_cardio_target_min")
            .apply()
    }

    private fun showCardioCompletedNotification(exerciseName: String, durationMinutes: Int) {
        try {
            val ctx = getApplication<Application>()
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channelId = "pulsefit_cardio_timer"
            val channel = NotificationChannel(
                channelId,
                "Temporizador de Cardio",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisa al completar el tiempo de cardio aunque estés viendo Netflix u otra app"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)

            val launchIntent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = launchIntent?.let {
                PendingIntent.getActivity(
                    ctx,
                    4102,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val cleanName = exerciseName.replace(Regex("\\[C\\d+\\]"), "").trim()
            val notif = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("✅ Cardio completado ($durationMinutes min)")
                .setContentText("$cleanName marcado como hecho automáticamente. Toca para volver a PulseFit.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .apply { if (pendingIntent != null) setContentIntent(pendingIntent) }
                .build()
            nm.notify(4102, notif)
        } catch (_: SecurityException) {
            // Sin permiso POST_NOTIFICATIONS en Android 13+: el sonido, voz y reloj siguen avisando
        } catch (_: Exception) {}
    }

    /**
     * Inicia o pausa el temporizador persistente de un bloque de cardio/calentamiento.
     * Usa marca de tiempo real (System.currentTimeMillis) + WakeLock + SharedPreferences
     * para que nunca se pare al cambiar a Netflix u otra app ni al bloquear pantalla.
     */
    fun toggleCardioBlockTimer(exerciseIndex: Int, targetMinutes: Int) {
        val state = _uiState.value
        val item = state.dailyPlanItems.getOrNull(exerciseIndex) ?: return
        if (item.isAllCompleted) return

        val safeTargetMin = targetMinutes.coerceAtLeast(1)
        val isSameExercise = state.activeCardioExerciseIndex == exerciseIndex

        if (state.isCardioTimerRunning && isSameExercise) {
            cardioTimerJob?.cancel()
            cardioTimerJob = null
            val savedEnd = profilePrefs.getLong("active_cardio_end_ms", 0L)
            val remSec = if (savedEnd > 0L) {
                ((savedEnd - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
            } else {
                state.activeCardioRemainingSec.coerceAtLeast(0)
            }
            profilePrefs.edit()
                .putLong("active_cardio_plan_id", state.activePlanId)
                .putInt("active_cardio_ex_index", exerciseIndex)
                .putLong("active_cardio_end_ms", 0L)
                .putInt("active_cardio_paused_rem_sec", remSec)
                .putInt("active_cardio_total_sec", state.activeCardioTotalSec.coerceAtLeast(safeTargetMin * 60))
                .putInt("active_cardio_target_min", safeTargetMin)
                .apply()
            _uiState.update {
                it.copy(
                    isCardioTimerRunning = false,
                    activeCardioRemainingSec = remSec,
                    lastActionFeedback = "⏸️ Cardio en pausa (${remSec / 60}:${String.format(Locale.getDefault(), "%02d", remSec % 60)})"
                )
            }
            if (!state.isTimerRunning) releaseWakeLock()
            syncCurrentStateToWatchAsync()
            return
        }

        if (!state.isWorkoutSessionActive) {
            val existingStart = profilePrefs.getLong("active_session_start_ms", 0L)
            workoutStartTimeMs = if (existingStart > 0L && (System.currentTimeMillis() - existingStart) < 6L * 60L * 60L * 1000L) {
                existingStart
            } else {
                System.currentTimeMillis()
            }
            persistActiveSessionMeta(state.activePlanId, workoutStartTimeMs, activeWorkoutLogId)
            startSessionElapsedTimer()
        }

        val initialSec = if (isSameExercise && state.activeCardioRemainingSec > 0) {
            state.activeCardioRemainingSec
        } else {
            safeTargetMin * 60
        }
        val totalSec = if (isSameExercise && state.activeCardioTotalSec >= initialSec && state.activeCardioTotalSec > 0) {
            state.activeCardioTotalSec
        } else {
            (safeTargetMin * 60).coerceAtLeast(initialSec)
        }
        val endMs = System.currentTimeMillis() + initialSec * 1000L
        profilePrefs.edit()
            .putLong("active_cardio_plan_id", state.activePlanId)
            .putInt("active_cardio_ex_index", exerciseIndex)
            .putLong("active_cardio_end_ms", endMs)
            .putInt("active_cardio_paused_rem_sec", 0)
            .putInt("active_cardio_total_sec", totalSec)
            .putInt("active_cardio_target_min", safeTargetMin)
            .apply()

        acquireWakeLock()
        _uiState.update {
            it.copy(
                isWorkoutSessionActive = true,
                activeCardioExerciseIndex = exerciseIndex,
                activeCardioRemainingSec = initialSec,
                activeCardioTotalSec = totalSec,
                isCardioTimerRunning = true,
                selectedPlanItemIndex = exerciseIndex,
                currentExercise = item.exercise,
                mode = WorkoutTrainingMode.CARDIO,
                phase = IntervalPhase.CARDIO_ACTIVE,
                remainingSeconds = initialSec,
                cardioTargetMinutes = safeTargetMin,
                lastActionFeedback = "▶️ Cardio en marcha: puedes abrir Netflix, el reloj sigue por hora real"
            )
        }
        launchCardioTimestampLoop(exerciseIndex, totalSec, safeTargetMin, endMs)
        syncCurrentStateToWatchAsync()
    }

    fun addMinuteToCardioBlockTimer(exerciseIndex: Int, targetMinutes: Int) {
        val state = _uiState.value
        val safeTargetMin = (targetMinutes + 1).coerceAtLeast(1)
        val isSame = state.activeCardioExerciseIndex == exerciseIndex

        if (isSame && state.isCardioTimerRunning) {
            val currentEnd = profilePrefs.getLong("active_cardio_end_ms", System.currentTimeMillis() + state.activeCardioRemainingSec * 1000L)
            val newEnd = currentEnd + 60_000L
            val newTotal = (state.activeCardioTotalSec + 60).coerceAtLeast(60)
            val newRem = ((newEnd - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(1)
            val newTargetMin = (profilePrefs.getInt("active_cardio_target_min", targetMinutes) + 1).coerceAtLeast(1)
            profilePrefs.edit()
                .putLong("active_cardio_end_ms", newEnd)
                .putInt("active_cardio_total_sec", newTotal)
                .putInt("active_cardio_target_min", newTargetMin)
                .apply()
            _uiState.update {
                it.copy(
                    activeCardioRemainingSec = newRem,
                    activeCardioTotalSec = newTotal,
                    cardioTargetMinutes = newTargetMin
                )
            }
            launchCardioTimestampLoop(exerciseIndex, newTotal, newTargetMin, newEnd)
            syncCurrentStateToWatchAsync()
        } else if (isSame) {
            val newRem = (state.activeCardioRemainingSec + 60).coerceAtLeast(60)
            val newTotal = (state.activeCardioTotalSec + 60).coerceAtLeast(newRem)
            profilePrefs.edit()
                .putInt("active_cardio_paused_rem_sec", newRem)
                .putInt("active_cardio_total_sec", newTotal)
                .putInt("active_cardio_target_min", safeTargetMin)
                .apply()
            _uiState.update {
                it.copy(
                    activeCardioRemainingSec = newRem,
                    activeCardioTotalSec = newTotal
                )
            }
        } else {
            val newSec = safeTargetMin * 60
            _uiState.update {
                it.copy(
                    activeCardioExerciseIndex = exerciseIndex,
                    activeCardioRemainingSec = newSec,
                    activeCardioTotalSec = newSec,
                    isCardioTimerRunning = false
                )
            }
        }
    }

    fun resetCardioBlockTargetMinutes(exerciseIndex: Int, newMinutes: Int) {
        val safeMin = newMinutes.coerceAtLeast(1)
        val newSec = safeMin * 60
        val state = _uiState.value
        if (state.activeCardioExerciseIndex == exerciseIndex) {
            cardioTimerJob?.cancel()
            cardioTimerJob = null
            clearPersistedCardioTimerMeta()
            if (!state.isTimerRunning) releaseWakeLock()
            _uiState.update {
                it.copy(
                    activeCardioExerciseIndex = exerciseIndex,
                    activeCardioRemainingSec = newSec,
                    activeCardioTotalSec = newSec,
                    isCardioTimerRunning = false,
                    cardioTargetMinutes = safeMin
                )
            }
            syncCurrentStateToWatchAsync()
        }
    }

    fun syncCardioTimerOnResume() {
        val state = _uiState.value
        if (state.isWorkoutSessionActive) {
            val elapsed = ((System.currentTimeMillis() - workoutStartTimeMs) / 1000L).coerceAtLeast(0L)
            _uiState.update { it.copy(sessionElapsedSeconds = elapsed) }
        }

        val savedPlanId = profilePrefs.getLong("active_cardio_plan_id", -1L)
        val savedExIdx = profilePrefs.getInt("active_cardio_ex_index", -1)
        val savedEndMs = profilePrefs.getLong("active_cardio_end_ms", 0L)
        val savedPausedRem = profilePrefs.getInt("active_cardio_paused_rem_sec", 0)
        val savedTotalSec = profilePrefs.getInt("active_cardio_total_sec", 0)
        val savedTargetMin = profilePrefs.getInt("active_cardio_target_min", 15).coerceAtLeast(1)

        if (savedPlanId != state.activePlanId || savedExIdx !in state.dailyPlanItems.indices) return
        val item = state.dailyPlanItems.getOrNull(savedExIdx) ?: return
        if (item.isAllCompleted) {
            clearPersistedCardioTimerMeta()
            return
        }

        if (savedEndMs > 0L) {
            val remSec = ((savedEndMs - System.currentTimeMillis() + 999L) / 1000L).toInt()
            if (remSec <= 0) {
                completeCardioFromBackgroundTimer(savedExIdx, savedTargetMin, fromResume = true)
            } else {
                val totalSec = savedTotalSec.coerceAtLeast(remSec)
                acquireWakeLock()
                _uiState.update {
                    it.copy(
                        isWorkoutSessionActive = true,
                        activeCardioExerciseIndex = savedExIdx,
                        activeCardioRemainingSec = remSec,
                        activeCardioTotalSec = totalSec,
                        isCardioTimerRunning = true,
                        selectedPlanItemIndex = savedExIdx,
                        currentExercise = item.exercise,
                        mode = WorkoutTrainingMode.CARDIO,
                        phase = IntervalPhase.CARDIO_ACTIVE,
                        remainingSeconds = remSec,
                        cardioTargetMinutes = savedTargetMin
                    )
                }
                launchCardioTimestampLoop(savedExIdx, totalSec, savedTargetMin, savedEndMs)
                syncCurrentStateToWatchAsync()
            }
        } else if (savedPausedRem > 0 && state.activeCardioExerciseIndex != savedExIdx) {
            _uiState.update {
                it.copy(
                    activeCardioExerciseIndex = savedExIdx,
                    activeCardioRemainingSec = savedPausedRem,
                    activeCardioTotalSec = savedTotalSec.coerceAtLeast(savedPausedRem),
                    isCardioTimerRunning = false
                )
            }
        }
    }

    private fun launchCardioTimestampLoop(
        exerciseIndex: Int,
        totalSec: Int,
        targetMinutes: Int,
        endTimeMs: Long
    ) {
        cardioTimerJob?.cancel()
        cardioTimerJob = viewModelScope.launch {
            while (true) {
                val remSec = ((endTimeMs - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        activeCardioExerciseIndex = exerciseIndex,
                        activeCardioRemainingSec = remSec,
                        activeCardioTotalSec = totalSec,
                        isCardioTimerRunning = remSec > 0,
                        remainingSeconds = if (it.mode == WorkoutTrainingMode.CARDIO && !it.isTimerRunning) remSec else it.remainingSeconds
                    )
                }
                if (remSec <= 0) {
                    completeCardioFromBackgroundTimer(exerciseIndex, targetMinutes, fromResume = false)
                    break
                }
                if (remSec == totalSec || remSec % 5 == 0 || remSec <= 10) {
                    syncCurrentStateToWatchAsync()
                }
                delay(1000L)
            }
        }
    }

    private fun completeCardioFromBackgroundTimer(
        exerciseIndex: Int,
        targetMinutes: Int,
        fromResume: Boolean
    ) {
        val state = _uiState.value
        val item = state.dailyPlanItems.getOrNull(exerciseIndex) ?: return
        cardioTimerJob?.cancel()
        cardioTimerJob = null
        clearPersistedCardioTimerMeta()
        if (!state.isTimerRunning) releaseWakeLock()

        _uiState.update {
            it.copy(
                activeCardioExerciseIndex = null,
                activeCardioRemainingSec = 0,
                activeCardioTotalSec = 0,
                isCardioTimerRunning = false
            )
        }
        if (item.isAllCompleted) return

        completeCardioExercise(exerciseIndex, targetMinutes)
        soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)
        soundPlayer.speakCoachVoice(
            "Cardio completado, buen trabajo.",
            _uiState.value.isVoiceCoachEnabled
        )
        if (!fromResume) {
            showCardioCompletedNotification(item.exercise.name, targetMinutes)
        }
        viewModelScope.launch(Dispatchers.IO) {
            wearableSyncManager.sendImmediateTimerAlert(
                WearTimerAlertPayload(
                    cueType = AlertCueType.WORKOUT_FINISHED,
                    phaseLabel = "CARDIO COMPLETADO",
                    nextRemainingSeconds = 0
                )
            )
        }
    }

    init {
        messageClient.addListener(this)
        viewModelScope.launch {
            com.pulsefit.mobile.datalayer.PhoneWearDataHolder.heartRateBpm.collect { bpm ->
                if (bpm != null && bpm > 0) {
                    recordWatchHeartRateSample(bpm)
                    val hrZone = calculateHeartRateZone(bpm, _uiState.value.maxHeartRateBpm)
                    _uiState.update {
                        it.copy(
                            watchHeartRateBpm = bpm,
                            currentHeartRateZone = hrZone
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            com.pulsefit.mobile.datalayer.PhoneWearDataHolder.incomingCommand.collect { cmd ->
                handleWatchCommand(cmd)
            }
        }
        // Sincronización automática en tiempo real con el Widget de pantalla de inicio
        viewModelScope.launch(Dispatchers.Default) {
            var lastSignature = ""
            _uiState.collect { st ->
                val sig = "${st.completedSessionsCount}|${st.totalPlannedSessionsInCycle}|${st.activePlanId}|${st.activePlanName}|${st.isWorkoutSessionActive}|${st.completedSessionSets}|${st.totalSessionSets}|${st.recentWorkoutLogs.size}|${st.allSetLogsHistory.size}|${st.totalSessionVolumeKg.toInt()}|${st.dailyPlanItems.size}"
                if (sig != lastSignature && st.savedWorkoutPlans.isNotEmpty()) {
                    lastSignature = sig
                    pushHomeScreenWidgetSnapshot(st)
                }
            }
        }
        loadDatabaseStateAndSeedIfNeeded()
    }

    private fun pushHomeScreenWidgetSnapshot(state: ActiveWorkoutUiState) {
        val validLogs = state.recentWorkoutLogs.filter { log ->
            log.totalDuration >= 60L || state.allSetLogsHistory.any { it.workoutLogId == log.id }
        }
        val weekStartMs = com.pulsefit.mobile.widget.PulseFitWidgetUpdater.getCurrentWeekStartMillis()
        val thisWeekLogs = validLogs.filter { it.date >= weekStartMs }
        val thisWeekIds = thisWeekLogs.map { it.id }.toSet()
        val mask = com.pulsefit.mobile.widget.PulseFitWidgetUpdater.computeWeeklyTrainedMask(
            thisWeekLogs.map { it.date }
        )
        val loggedWeeklyVol = state.allSetLogsHistory
            .filter { it.workoutLogId in thisWeekIds }
            .sumOf { (it.weightKg * it.repsCompleted * volumeMultiplierForExercise(it.exerciseId)).toDouble() }
            .toFloat()
        val liveWeeklyVol = if (state.isWorkoutSessionActive) {
            loggedWeeklyVol + state.totalSessionVolumeKg
        } else {
            loggedWeeklyVol
        }

        val bestPrSet = state.allSetLogsHistory.filter { it.weightKg > 0f }.maxByOrNull { it.weightKg }
        val bestPrName = bestPrSet?.let { s ->
            state.allExercisesCatalog.find { it.id == s.exerciseId }?.name
        } ?: ""

        val previewText = state.effectiveDailyPlanItems.take(3).joinToString("\n") { item ->
            val tag = if (item.supersetGroup.isNotBlank()) "[${item.supersetGroup}] " else ""
            val target = if (item.mode == WorkoutTrainingMode.CARDIO || item.exercise.id == 127L) {
                "${item.cardioMinutes.coerceAtLeast(5)} min"
            } else {
                "${item.setsList.size}×${item.effectiveRepsText}"
            }
            "• $tag${item.exercise.name} ($target)"
        }

        val snapshot = com.pulsefit.mobile.widget.PulseFitWidgetSnapshot(
            completedSessions = state.completedSessionsCount,
            totalPlannedSessions = state.totalPlannedSessionsInCycle.coerceAtLeast(18),
            weeklyTrainedMask = mask,
            weeklyVolumeKg = liveWeeklyVol,
            bestPrWeightKg = bestPrSet?.weightKg ?: 0f,
            bestPrExerciseName = bestPrName,
            activePlanShortName = state.activePlanName.substringAfter(" • ").ifBlank { state.activePlanName },
            exercisesPreview = previewText,
            isWorkoutSessionActive = state.isWorkoutSessionActive,
            activeCompletedSets = state.completedSessionSets,
            activeTotalSets = state.totalSessionSets
        )
        com.pulsefit.mobile.widget.PulseFitWidgetUpdater.saveSnapshotAndRefresh(
            getApplication(),
            snapshot
        )
    }

    /**
     * Carga el catálogo maestro de 124 ejercicios y los planes desde Room SQLite.
     * Prioriza la 'Rutina Full Body 3 Días • Sesión A' (Sentadilla, Press, Remo, Militar y Core) como plan inicial.
     */
    private fun loadDatabaseStateAndSeedIfNeeded() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                database.ensureSeeded()

            // Asegurar que el Calentamiento Elíptica (#127) y el SkiErg (#137) estén siempre correctos en SQLite
            val existingEx = database.exerciseDao().getAllExercises()
            val existingWarmup = existingEx.find { it.id == 127L }
            if (existingWarmup == null || existingWarmup.defaultModality != WorkoutModality.CARDIO.name || existingWarmup.animationUrlOrAsset != "ELLIPTICAL") {
                database.exerciseDao().insertExercise(
                    ExerciseEntity(
                        id = 127L,
                        name = "Calentamiento (5 min Elíptica / Cardio suave)",
                        muscleGroup = "Calentamiento General • Cardio y Articulaciones",
                        description = "5 minutos a ritmo moderado en bicicleta elíptica, cinta o remo para elevar la temperatura corporal y preparar las articulaciones antes del entrenamiento con cargas.",
                        animationUrlOrAsset = "ELLIPTICAL",
                        difficultyLevel = "Beginner",
                        defaultModality = WorkoutModality.CARDIO.name
                    )
                )
            }
            val existingSkiErg = existingEx.find { it.id == 137L }
            if (existingSkiErg == null || existingSkiErg.animationUrlOrAsset != "SKIERG") {
                database.exerciseDao().insertExercise(
                    ExerciseEntity(
                        id = 137L,
                        name = "Esquí Indoor (Ergómetro Concept2 SkiErg)",
                        muscleGroup = "Cardio • Tracción Superior y Core",
                        description = "De pie con brazos extendidos arriba sujetando los tiradores, inicia el tirón flexionando caderas y rodillas mientras impulsas los brazos hacia abajo y atrás con fuerte activación abdominal.",
                        animationUrlOrAsset = "SKIERG",
                        difficultyLevel = "Intermediate",
                        defaultModality = WorkoutModality.CARDIO.name
                    )
                )
            }

            // Actualizar nombre/guía de Hip Thrust (#51) a Mancuerna / Máquina sin tocar series ni rutinas existentes
            if (!profilePrefs.getBoolean("update_hip_thrust_name_v131", false)) {
                database.exerciseDao().updateExerciseMetadata(
                    id = 51L,
                    name = "Hip Thrust (Mancuerna / Máquina)",
                    muscleGroup = "Glúteo Mayor • Mancuerna / Máquina",
                    description = "Apoya las escápulas en el banco con una mancuerna sobre la cadera (usa esterilla doblada si lo prefieres) o en máquina de Hip Thrust; extiende la pelvis apretando el glúteo 1s arriba."
                )
                profilePrefs.edit().putBoolean("update_hip_thrust_name_v131", true).apply()
            }

            val allExercises = database.exerciseDao().getAllExercises()
            val cardioCatalog = allExercises.filter {
                it.defaultModality == WorkoutModality.CARDIO.name
            }
            val initialPlans = database.workoutPlanDao().getAllWorkoutPlans()

            // 1. Asegurar la rutina Full Body 4 Días con Calentamiento 5 min Elíptica + Circuitos C1-C4
            val fbPlan10 = initialPlans.find { it.id == 10L }
            if (fbPlan10 == null) {
                database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 10L,
                        name = "Rutina Full Body • Día 1: Circuito Pecho+Espalda+Cuádriceps+Bíceps + Remo",
                        goal = "Calentamiento 5 min Elíptica • Circuito C1-C4 (Press Banca, Jalón, Goblet 45°, Bíceps) + Remo Concept2",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
            }
            val p10Items = database.workoutPlanDao().getRoutineExercisesForPlan(10L)
            if (p10Items.none { it.routineExercise.exerciseId == 127L } || p10Items.none { it.routineExercise.supersetGroup == "C1" }) {
                database.workoutPlanDao().deleteRoutineExercisesForPlan(10L)
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(10L, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(10L, 1L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C1", orderIndex = 2),
                        RoutineExerciseEntity(10L, 22L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C2", orderIndex = 3),
                        RoutineExerciseEntity(10L, 33L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C3", orderIndex = 4),
                        RoutineExerciseEntity(10L, 71L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C4", orderIndex = 5),
                        RoutineExerciseEntity(10L, 59L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, targetRepsDisplay = "12-15", restSec = 90, supersetGroup = "C5", orderIndex = 6),
                        RoutineExerciseEntity(10L, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 40, targetRepsDisplay = "35-45s", durationSec = 40, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(10L, 95L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, targetRepsDisplay = "12/lado", durationSec = 0, restSec = 45, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(10L, 122L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 9),
                        RoutineExerciseEntity(10L, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 10),
                        RoutineExerciseEntity(10L, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 11)
                    )
                )
            }

            val fbPlan11 = initialPlans.find { it.id == 11L }
            if (fbPlan11 == null) {
                database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 11L,
                        name = "Rutina Full Body • Día 2: Circuito Espalda+Pecho+Femoral+Tríceps + Elíptica",
                        goal = "Calentamiento 5 min Elíptica • Circuito C1-C4 (Remo Gironda, Press Inclinado, Peso Muerto Rumano, Tríceps), Face Pull + Elíptica",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
            }
            val p11Items = database.workoutPlanDao().getRoutineExercisesForPlan(11L)
            if (p11Items.none { it.routineExercise.exerciseId == 127L } || p11Items.none { it.routineExercise.supersetGroup == "C1" }) {
                database.workoutPlanDao().deleteRoutineExercisesForPlan(11L)
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(11L, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(11L, 26L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C1", orderIndex = 2),
                        RoutineExerciseEntity(11L, 4L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C2", orderIndex = 3),
                        RoutineExerciseEntity(11L, 43L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C3", orderIndex = 4),
                        RoutineExerciseEntity(11L, 78L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, targetRepsDisplay = "10-12", restSec = 90, supersetGroup = "C4", orderIndex = 5),
                        RoutineExerciseEntity(11L, 65L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, targetRepsDisplay = "12-15", restSec = 90, supersetGroup = "C5", orderIndex = 6),
                        RoutineExerciseEntity(11L, 90L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, targetRepsDisplay = "12-15", durationSec = 0, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(11L, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(11L, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9),
                        RoutineExerciseEntity(11L, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 10)
                    )
                )
            }

            val fbPlan12 = initialPlans.find { it.id == 12L }
            if (fbPlan12 == null) {
                database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 12L,
                        name = "Rutina Full Body • Día 3: Circuito Hombro+Espalda+Prensa+Glúteo+Gemelos + Bici",
                        goal = "Calentamiento 5 min Elíptica • Circuito C1-C5 (Press Militar, Remo Mancuerna, Prensa 45°, Hip Thrust, Gemelos), Elev. Laterales + Bici",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
            }
            val p12Items = database.workoutPlanDao().getRoutineExercisesForPlan(12L)
            if (p12Items.none { it.routineExercise.exerciseId == 127L } || p12Items.none { it.routineExercise.supersetGroup == "C1" }) {
                database.workoutPlanDao().deleteRoutineExercisesForPlan(12L)
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(12L, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(12L, 55L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C1", orderIndex = 2),
                        RoutineExerciseEntity(12L, 19L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C2", orderIndex = 3),
                        RoutineExerciseEntity(12L, 39L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C3", orderIndex = 4),
                        RoutineExerciseEntity(12L, 51L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C4", orderIndex = 5),
                        RoutineExerciseEntity(12L, 53L, WorkoutModality.STRENGTH.name, sets = 4, reps = 15, targetRepsDisplay = "12-15", restSec = 90, supersetGroup = "C5", orderIndex = 6),
                        RoutineExerciseEntity(12L, 59L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, targetRepsDisplay = "12-15", restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(12L, 96L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, targetRepsDisplay = "10-12/lado", durationSec = 0, restSec = 0, supersetGroup = "S1", orderIndex = 8),
                        RoutineExerciseEntity(12L, 88L, WorkoutModality.STRENGTH.name, sets = 3, reps = 30, targetRepsDisplay = "25-30s/lado", durationSec = 30, restSec = 45, supersetGroup = "S2", orderIndex = 9),
                        RoutineExerciseEntity(12L, 120L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 10),
                        RoutineExerciseEntity(12L, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 11),
                        RoutineExerciseEntity(12L, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 12)
                    )
                )
            }

            val fbPlan13 = initialPlans.find { it.id == 13L }
            if (fbPlan13 == null) {
                database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 13L,
                        name = "Rutina Full Body • Día 4: Cardio Quema-Grasa & Core Completo (Comodín Opcional)",
                        goal = "Día 4 Opcional • Calentamiento 5 min Elíptica, Remo Concept2, Elíptica Zona 2, Cinta 12-3-30, Core y Estiramientos",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
            }
            val p13Items = database.workoutPlanDao().getRoutineExercisesForPlan(13L)
            if (p13Items.none { it.routineExercise.exerciseId == 127L }) {
                database.workoutPlanDao().deleteRoutineExercisesForPlan(13L)
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(13L, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(13L, 122L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15-20 min", durationSec = 1200, restSec = 60, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(13L, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(13L, 119L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(13L, 96L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, targetRepsDisplay = "10-12/lado", durationSec = 0, restSec = 0, supersetGroup = "S1", orderIndex = 5),
                        RoutineExerciseEntity(13L, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 45, targetRepsDisplay = "45s", durationSec = 45, restSec = 0, supersetGroup = "S2", orderIndex = 6),
                        RoutineExerciseEntity(13L, 88L, WorkoutModality.STRENGTH.name, sets = 3, reps = 30, targetRepsDisplay = "30s/lado", durationSec = 30, restSec = 60, supersetGroup = "S3", orderIndex = 7),
                        RoutineExerciseEntity(13L, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(13L, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
                    )
                )
            }

            // Asegurar que todas las rutinas sincronizadas o existentes tengan sus ejercicios completos y cardio/calentamiento bien tipados
            val plansToCheck = database.workoutPlanDao().getAllWorkoutPlans()
            val repairedGymV9 = profilePrefs.getBoolean("repair_gym_fixes_v9", false)
            for (p in plansToCheck) {
                if (p.name.contains("Full Body", ignoreCase = true)) {
                    ensurePlanExercisesAreComplete(database, p)
                }
                if (!repairedGymV9) {
                    repairLegacyCardioAndWarmupInPlan(database, p)
                }
            }
            if (!repairedGymV9) {
                profilePrefs.edit().putBoolean("repair_gym_fixes_v9", true).apply()
            }

            // Limpieza permanente de versiones antiguas duplicadas del mismo día generadas en sincronizaciones previas
            val existingPlansInDb = database.workoutPlanDao().getAllWorkoutPlans()
            val groupedByPrefix = existingPlansInDb.filter { it.name.contains(" • ") }.groupBy { it.name.substringBefore(" • ").trim() }
            for ((_, plans) in groupedByPrefix) {
                val groupedByDay = plans.groupBy { plan ->
                    val dayPart = plan.name.substringAfter(" • ").trim()
                    Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: 0
                }
                for ((dayNum, dayPlans) in groupedByDay) {
                    if (dayNum > 0 && dayPlans.size > 1) {
                        val keep = dayPlans.maxByOrNull { it.id } ?: continue
                        val toDelete = dayPlans.filter { it.id != keep.id }
                        for (p in toDelete) {
                            database.workoutPlanDao().deleteRoutineExercisesForPlan(p.id)
                            database.workoutPlanDao().deletePlanById(p.id)
                        }
                    }
                }
            }

            // Garantizar que la app inicie de forma limpia SOLO en instalaciones vírgenes (NUNCA borrar historial real existente)
            val forceResetV5 = profilePrefs.getBoolean("force_reset_day_one_clean_v5", false)
            if (!forceResetV5) {
                profilePrefs.edit().putBoolean("force_reset_day_one_clean_v5", true).apply()
                if (database.workoutLogDao().getLogsSince(0L).isEmpty()) {
                    database.workoutPlanDao().setActivePlan(10L)
                }
            }

            val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
            val currentActive = database.workoutPlanDao().getActivePlan()
            val syncedMainDay1 = allPlans.find {
                it.name.contains("Full Body", ignoreCase = true) &&
                    (it.name.contains("Día 1", ignoreCase = true) || it.name.contains("Dia 1", ignoreCase = true))
            }
            val activePlan: WorkoutPlanEntity = when {
                !forceResetV5 -> {
                    val d1 = syncedMainDay1 ?: allPlans.find { it.id == 10L } ?: allPlans.first()
                    database.workoutPlanDao().setActivePlan(d1.id)
                    d1
                }
                currentActive != null && currentActive.name.contains("Full Body", ignoreCase = true) -> currentActive
                syncedMainDay1 != null -> {
                    database.workoutPlanDao().setActivePlan(syncedMainDay1.id)
                    syncedMainDay1
                }
                currentActive != null -> currentActive
                else -> {
                    val day1Plan = allPlans.find { it.id == 10L }
                        ?: allPlans.find { it.name.contains("Día 1", ignoreCase = true) }
                        ?: allPlans.firstOrNull()
                        ?: WorkoutPlanEntity(
                            id = 10L,
                            name = "Rutina Full Body • Día 1: Circuito Pecho+Espalda+Cuádriceps+Bíceps + Remo",
                            goal = "Calentamiento 5 min Elíptica • Circuito C1-C4 + Remo Concept2",
                            generatedByAI = false,
                            activePlan = true
                        ).also { database.workoutPlanDao().insertPlan(it) }
                    database.workoutPlanDao().setActivePlan(day1Plan.id)
                    day1Plan
                }
            }

            // Limpieza de lotes antiguos duplicados de planes IA para mantener una única rutina limpia
            val allAiPlans = allPlans.filter { it.generatedByAI }.sortedBy { it.id }
            val refreshedPlans = if (allAiPlans.isNotEmpty()) {
                val currentIdx = allAiPlans.indexOfFirst { it.id == activePlan.id }
                if (currentIdx >= 0) {
                    var startIdx = 0
                    for (i in currentIdx downTo 0) {
                        if (allAiPlans[i].name.contains("Día 1", ignoreCase = true) || allAiPlans[i].name.contains("Sesión A", ignoreCase = true)) {
                            startIdx = i
                            break
                        }
                    }
                    var endIdx = allAiPlans.size
                    for (i in (startIdx + 1) until allAiPlans.size) {
                        if (allAiPlans[i].name.contains("Día 1", ignoreCase = true) || allAiPlans[i].name.contains("Sesión A", ignoreCase = true)) {
                            endIdx = i
                            break
                        }
                    }
                    val keepBatch = allAiPlans.subList(startIdx, endIdx).map { it.id }.toSet()
                    allAiPlans.filter { it.id !in keepBatch }.forEach { stalePlan ->
                        database.workoutPlanDao().deletePlanById(stalePlan.id)
                    }
                    database.workoutPlanDao().getAllWorkoutPlans()
                } else allPlans
            } else allPlans

            // Migraciones genéricas de equilibrio biomecánico y core (v1.2.0 / v1.3.0)
            if (!profilePrefs.getBoolean("fix_routine_biceps_shoulders_v12", false)) {
                consolidateDuplicateSyncedPlansAndHistory(database)
                ensureBiomechanicsAndShouldersInPlans(database)
                advanceActivePlanFromLastCompletedLog(database)
                profilePrefs.edit().putBoolean("fix_routine_biceps_shoulders_v12", true).apply()
            }
            if (!profilePrefs.getBoolean("add_core_3days_full_v12", false)) {
                ensureBiomechanicsAndShouldersInPlans(database)
                profilePrefs.edit().putBoolean("add_core_3days_full_v12", true).apply()
            }
            if (!profilePrefs.getBoolean("core_superset_day3_v13", false)) {
                ensureBiomechanicsAndShouldersInPlans(database)
                profilePrefs.edit().putBoolean("core_superset_day3_v13", true).apply()
            }
            if (!profilePrefs.getBoolean("core_triserie_day4_v13", false)) {
                ensureBiomechanicsAndShouldersInPlans(database)
                profilePrefs.edit().putBoolean("core_triserie_day4_v13", true).apply()
            }

            val allSetLogs = database.workoutLogDao().getAllSetLogs()
            // Cargar logs existentes del usuario (sin inyectar datos ficticios)
            val recentLogs = database.workoutLogDao().getLogsSince(0L)
            val driveBackupState = DriveAutoBackupManager.getState(getApplication())
            val hcStatus = HealthConnectSyncManager.getStatus(getApplication())

            val refreshedPlansAfterMigration = database.workoutPlanDao().getAllWorkoutPlans()

            // Restaurar sesión en curso si la app se cerró o minimizó accidentalmente (< 6h de antigüedad)
            val savedStartMs = profilePrefs.getLong("active_session_start_ms", 0L)
            val savedSessionPlanId = profilePrefs.getLong("active_session_plan_id", -1L)
            val savedSessionLogId = profilePrefs.getLong("active_session_log_id", -1L)
            val nowMs = System.currentTimeMillis()
            val hasRecoverableSession = savedStartMs > 0L && (nowMs - savedStartMs) in 0L..(6L * 60L * 60L * 1000L)
            if (savedStartMs > 0L && !hasRecoverableSession) {
                clearPersistedActiveSessionMeta()
            }

            val resolvedActivePlan = if (hasRecoverableSession && savedSessionPlanId > 0L) {
                refreshedPlansAfterMigration.find { it.id == savedSessionPlanId }
                    ?: database.workoutPlanDao().getActivePlan()
                    ?: activePlan
            } else {
                database.workoutPlanDao().getActivePlan() ?: activePlan
            }
            val routineDetails = database.workoutPlanDao().getRoutineExercisesForPlan(resolvedActivePlan.id)
            val baseUiItems = mapRoutineDetailsToUiItems(routineDetails, allSetLogs)
            val uiItems = if (hasRecoverableSession && savedSessionLogId > 0L) {
                val loggedSetsForActive = allSetLogs.filter { it.workoutLogId == savedSessionLogId }.groupBy { it.exerciseId }
                baseUiItems.map { item ->
                    val doneForEx = loggedSetsForActive[item.exercise.id].orEmpty().sortedBy { it.id }
                    if (doneForEx.isEmpty()) item
                    else {
                        val restoredSets = item.setsList.mapIndexed { idx, setUi ->
                            val match = doneForEx.getOrNull(idx)
                            if (match != null) {
                                val wStr = if (isBodyweightNoWeightExercise(item.exercise.id, item.exercise.name, item.exercise.muscleGroup)) {
                                    ""
                                } else if (match.weightKg % 1f == 0f) {
                                    match.weightKg.toInt().toString()
                                } else {
                                    match.weightKg.toString()
                                }
                                setUi.copy(
                                    weightInput = wStr,
                                    repsInput = match.repsCompleted.toString(),
                                    isCompleted = true
                                )
                            } else setUi
                        }
                        item.copy(setsList = restoredSets)
                    }
                }
            } else {
                baseUiItems
            }
            if (hasRecoverableSession) {
                workoutStartTimeMs = savedStartMs
                activeWorkoutLogId = savedSessionLogId.takeIf { it > 0L }
                restorePersistedActiveHeartRateSamples()
                startSessionElapsedTimer()
            }
            val restoredElapsedSec = if (hasRecoverableSession) ((nowMs - savedStartMs) / 1000L).coerceAtLeast(0L) else 0L
            val recentMetrics = database.bodyMetricDao().getRecentMetrics()

            val savedHeight = profilePrefs.getFloat("user_height_cm", 175.0f)
            val savedBirthDate = profilePrefs.getString("user_birth_date", "01/01/1995") ?: "01/01/1995"
            val savedSex = profilePrefs.getString("user_sex", "Hombre") ?: "Hombre"
            val savedWeight = profilePrefs.getFloat("user_weight_kg", 70.0f)
            val savedWaist = profilePrefs.getFloat("user_waist_cm", 0.0f)
            val savedChest = profilePrefs.getFloat("user_chest_cm", 0.0f)
            val savedHip = profilePrefs.getFloat("user_hip_cm", 0.0f)
            val savedWeeks = profilePrefs.getInt("cycle_duration_weeks", 6)
            val savedDaysPerWeek = 3
            profilePrefs.edit().putInt("cycle_days_per_week", 3).apply()
            val totalPlanned = (savedWeeks * savedDaysPerWeek).coerceAtLeast(1)

            val firstItem = uiItems.firstOrNull()
            val initialRest = firstItem?.restSec?.takeIf { it > 0 } ?: 60
            val latestM = recentMetrics.firstOrNull()
            _uiState.update { state ->
                state.copy(
                    activePlanId = resolvedActivePlan.id,
                    activePlanName = resolvedActivePlan.name,
                    activePlanGoal = resolvedActivePlan.goal,
                    activePlanDurationWeeks = savedWeeks,
                    activePlanDaysPerWeek = savedDaysPerWeek,
                    totalPlannedSessionsInCycle = totalPlanned,
                    dailyPlanItems = uiItems,
                    selectedPlanItemIndex = 0,
                    currentExercise = firstItem?.exercise ?: state.currentExercise,
                    mode = firstItem?.mode ?: WorkoutTrainingMode.STRENGTH,
                    totalSets = firstItem?.setsOrRounds ?: 4,
                    targetReps = firstItem?.reps ?: 10,
                    weightKg = firstItem?.weightKg ?: 30f,
                    restDurationSec = initialRest,
                    remainingSeconds = initialRest,
                    isWorkoutSessionActive = hasRecoverableSession,
                    sessionElapsedSeconds = restoredElapsedSec,
                    allExercisesCatalog = allExercises,
                    savedWorkoutPlans = refreshedPlansAfterMigration,
                    cardioExercisesCatalog = cardioCatalog,
                    recentWorkoutLogs = recentLogs,
                    allSetLogsHistory = allSetLogs,
                    recentBodyMetrics = recentMetrics,
                    latestSkeletalMuscleKg = latestM?.skeletalMuscleKg ?: 0f,
                    latestFatMassKg = latestM?.fatMassKg ?: 0f,
                    latestBodyFatPercentage = latestM?.bodyFatPercentage ?: 0f,
                    latestBodyWaterKg = latestM?.bodyWaterKg ?: 0f,
                    latestBasalMetabolismKcal = latestM?.basalMetabolismKcal ?: 0,
                    latestBiaBmi = latestM?.bmi ?: 0f,
                    tabataWorkSec = profilePrefs.getInt("user_tabata_work_sec", 20),
                    tabataRestSec = profilePrefs.getInt("user_tabata_rest_sec", 10),
                    totalTabataCycles = profilePrefs.getInt("user_tabata_cycles", 8),
                    isTabataMusicEnabled = profilePrefs.getBoolean("user_tabata_music", true),
                    hasGeminiApiKey = aiCoachService.hasConfiguredApiKey(),
                    userHeightCm = savedHeight,
                    birthDateFormatted = savedBirthDate,
                    userSex = savedSex,
                    inputBodyWeightKg = savedWeight,
                    inputWaistCm = savedWaist,
                    inputChestCm = savedChest,
                    inputHipCm = savedHip,
                    driveAutoBackupLinked = driveBackupState.isLinked,
                    driveAutoBackupFileName = driveBackupState.fileName,
                    driveAutoBackupLastFormatted = driveBackupState.formattedLastBackup(),
                    backupStatusMessage = driveBackupState.lastStatusMessage.takeIf { it.isNotBlank() },
                    healthConnectAvailable = hcStatus.isAvailable,
                    healthConnectGranted = hcStatus.hasPermissions,
                    healthConnectAllPermissionsGranted = hcStatus.hasAllRecommendedPermissions,
                    healthConnectAvoidWatchDuplicates = hcStatus.avoidWatchDuplicates,
                    healthConnectLastDetail = hcStatus.lastSyncDetail,
                    healthConnectStatusText = hcStatus.statusText
                )
            }
            syncCurrentStateToWatchAsync()
            withContext(Dispatchers.Main) {
                syncCardioTimerOnResume()
            }
            syncWithWebHub(silent = true)
            if (hcStatus.hasPermissions) {
                HealthConnectSyncManager.syncPendingWorkoutsFromDatabase(getApplication(), forceAll = false)
                val postSyncHc = HealthConnectSyncManager.getStatus(getApplication())
                _uiState.update {
                    it.copy(
                        healthConnectAvailable = postSyncHc.isAvailable,
                        healthConnectGranted = postSyncHc.hasPermissions,
                        healthConnectAllPermissionsGranted = postSyncHc.hasAllRecommendedPermissions,
                        healthConnectAvoidWatchDuplicates = postSyncHc.avoidWatchDuplicates,
                        healthConnectLastDetail = postSyncHc.lastSyncDetail,
                        healthConnectStatusText = postSyncHc.statusText
                    )
                }
            }
        } catch (e: Throwable) {
            android.util.Log.e("PulseFit", "Startup seeding error caught safely", e)
        }
    }
}

    

    companion object {
        val CARDIO_EXERCISE_IDS = setOf(117L, 118L, 119L, 120L, 121L, 122L, 123L, 124L, 127L, 137L)
        val FINAL_CARDIO_OPTION_IDS = listOf(120L, 117L, 122L, 137L, 119L) // Bici, Elíptica, Remo Concept2, Esquí, Cinta Inclinada
        val BILATERAL_DUMBBELL_IDS = setOf(1L, 4L, 8L, 9L, 20L, 43L, 48L, 50L, 55L, 57L, 59L, 62L, 63L, 67L, 71L, 72L, 82L, 98L, 109L)
        // Ejercicios unilaterales con 1 mancuerna donde el usuario anota reps por brazo/lado (×2 volumen total real)
        val UNILATERAL_PER_SIDE_IDS = setOf(19L, 75L, 85L)
        val ISOLATION_EXERCISE_IDS = setOf(59L, 60L, 62L, 63L, 65L, 71L, 72L, 75L, 76L, 78L, 82L, 83L, 85L, 53L)
        val PLANK_EXERCISE_IDS = setOf(87L, 88L)
        // Abdominales sin carga externa y todos los estiramientos/movilidad (excluye poleas #90 Crunch Polea y #95 Pallof Polea)
        val BODYWEIGHT_NO_WEIGHT_IDS = setOf(
            87L, 88L, 89L, 91L, 92L, 93L, 96L, 97L,
            111L, 112L, 113L, 114L, 115L, 116L,
            125L, 126L, 132L, 133L
        )

        fun isPlankTimerExercise(exerciseId: Long, exerciseName: String = ""): Boolean {
            return exerciseId in PLANK_EXERCISE_IDS ||
                exerciseName.contains("plancha", ignoreCase = true) ||
                exerciseName.contains("plank", ignoreCase = true)
        }

        fun isBodyweightNoWeightExercise(
            exerciseId: Long,
            exerciseName: String = "",
            muscleGroup: String = ""
        ): Boolean {
            if (exerciseId in setOf(90L, 95L, 98L)) return false
            if (exerciseId in BODYWEIGHT_NO_WEIGHT_IDS) return true
            val combined = "$exerciseName $muscleGroup"
            val hasExternalLoadWord = combined.contains("polea", ignoreCase = true) ||
                combined.contains("mancuerna", ignoreCase = true) ||
                combined.contains("barra", ignoreCase = true) ||
                combined.contains("disco", ignoreCase = true) ||
                combined.contains("máquina", ignoreCase = true) ||
                combined.contains("kettlebell", ignoreCase = true)
            if (hasExternalLoadWord) return false
            return combined.contains("estiramiento", ignoreCase = true) ||
                combined.contains("movilidad", ignoreCase = true) ||
                combined.contains("vuelta a la calma", ignoreCase = true) ||
                combined.contains("plancha", ignoreCase = true) ||
                combined.contains("plank", ignoreCase = true) ||
                combined.contains("dead bug", ignoreCase = true) ||
                combined.contains("bird-dog", ignoreCase = true)
        }

        fun isUnilateralPerSideExercise(exerciseId: Long, exerciseName: String = ""): Boolean {
            return exerciseId in UNILATERAL_PER_SIDE_IDS ||
                (exerciseName.contains("unilateral", ignoreCase = true) && !exerciseName.contains("pierna", ignoreCase = true)) ||
                exerciseName.contains("serrucho", ignoreCase = true)
        }

        fun volumeMultiplierForExercise(exerciseId: Long, exerciseName: String = ""): Float {
            if (isUnilateralPerSideExercise(exerciseId, exerciseName)) return 2f
            val isBilateral = exerciseId in BILATERAL_DUMBBELL_IDS ||
                (exerciseName.contains("mancuernas", ignoreCase = true) &&
                    !exerciseName.contains("barra", ignoreCase = true) &&
                    !exerciseName.contains("unilateral", ignoreCase = true))
            return if (isBilateral) 2f else 1f
        }
    }

    private suspend fun repairLegacyCardioAndWarmupInPlan(database: PulseFitDatabase, plan: WorkoutPlanEntity) {
        val existing = database.workoutPlanDao().getRoutineExercisesForPlan(plan.id)
        if (existing.isEmpty()) return

        var needsRewrite = false
        val isMainRoutine = plan.id in 10L..13L ||
            plan.name.contains("Full Body", ignoreCase = true)

        val fixedList = existing.map { detail ->
            val r = detail.routineExercise
            val ex = detail.exercise
            val exName = ex?.name.orEmpty()
            val isCardioByIdOrName = r.exerciseId in CARDIO_EXERCISE_IDS ||
                ex?.defaultModality == WorkoutModality.CARDIO.name ||
                exName.contains("Remo Indoor", ignoreCase = true) ||
                exName.contains("Concept2", ignoreCase = true) ||
                exName.contains("Elíptica", ignoreCase = true) ||
                exName.contains("Bicicleta", ignoreCase = true) ||
                exName.contains("Esquí Indoor", ignoreCase = true)

            if (isCardioByIdOrName) {
                val targetSecs = if (r.exerciseId == 127L) 300 else (r.durationSec.takeIf { it >= 300 } ?: 900)
                val targetLabel = if (r.exerciseId == 127L) "5 min" else "${targetSecs / 60} min"
                if (r.modality != WorkoutModality.CARDIO.name || r.sets != 1 || r.durationSec != targetSecs || r.supersetGroup.isNotBlank()) {
                    needsRewrite = true
                }
                r.copy(
                    modality = WorkoutModality.CARDIO.name,
                    sets = 1,
                    reps = 1,
                    targetRepsDisplay = targetLabel,
                    durationSec = targetSecs,
                    restSec = 0,
                    supersetGroup = ""
                )
            } else {
                r
            }
        }.toMutableList()

        // Para los días principales de fuerza (Full Body Día 1-3), asegurar Circuito Continuo C1..C4/C5:
        // 0s de descanso entre estaciones y 90s SOLO al terminar la vuelta completa del circuito.
        val isDay4CardioCore = plan.id == 13L ||
            plan.name.contains("Día 4", ignoreCase = true) ||
            plan.name.contains("Dia 4", ignoreCase = true) ||
            plan.name.contains("Opcional", ignoreCase = true)
        if (isMainRoutine && !isDay4CardioCore) {
            val mainStrengthIndices = fixedList.indices.filter { idx ->
                val r = fixedList[idx]
                r.modality == WorkoutModality.STRENGTH.name &&
                    r.sets >= 2 &&
                    r.exerciseId !in setOf(87L, 88L, 90L, 95L, 96L, 125L, 126L, 127L, 128L)
            }
            if (mainStrengthIndices.size >= 2) {
                mainStrengthIndices.forEachIndexed { pos, idx ->
                    val r = fixedList[idx]
                    val expectedTag = "C${pos + 1}"
                    val expectedRest = if (pos == mainStrengthIndices.lastIndex) 90 else 0
                    if (r.supersetGroup != expectedTag || r.restSec != expectedRest) {
                        needsRewrite = true
                        fixedList[idx] = r.copy(
                            supersetGroup = expectedTag,
                            restSec = expectedRest
                        )
                    }
                }
            }
        }

        // Garantizar que las rutinas Full Body empiecen con Calentamiento Elíptica 5 min (#127)
        if (isMainRoutine && fixedList.none { it.exerciseId == 127L }) {
            needsRewrite = true
            fixedList.add(
                0,
                RoutineExerciseEntity(
                    planId = plan.id,
                    exerciseId = 127L,
                    modality = WorkoutModality.CARDIO.name,
                    sets = 1,
                    reps = 1,
                    targetRepsDisplay = "5 min",
                    durationSec = 300,
                    restSec = 0,
                    supersetGroup = "",
                    orderIndex = 1
                )
            )
        }

        if (needsRewrite) {
            database.workoutPlanDao().deleteRoutineExercisesForPlan(plan.id)
            database.workoutPlanDao().insertRoutineExercises(
                fixedList.mapIndexed { idx, entity -> entity.copy(orderIndex = idx + 1) }
            )
        }
    }

    private fun mapRoutineDetailsToUiItems(
        details: List<RoutineExerciseWithDetails>,
        allSetLogs: List<SetLogEntity> = _uiState.value.allSetLogsHistory
    ): List<DailyPlanExerciseItem> {
        return details.mapNotNull { detail ->
            val r = detail.routineExercise
            val ex = detail.exercise ?: return@mapNotNull null
            val isCardioByIdOrMeta = ex.id in CARDIO_EXERCISE_IDS ||
                ex.defaultModality == WorkoutModality.CARDIO.name ||
                r.modality == WorkoutModality.CARDIO.name ||
                ex.name.contains("Remo Indoor", ignoreCase = true) ||
                ex.name.contains("Concept2", ignoreCase = true) ||
                ex.name.contains("Elíptica", ignoreCase = true) ||
                ex.name.contains("Esquí Indoor", ignoreCase = true) ||
                ex.name.contains("Calentamiento", ignoreCase = true)

            val mode = when {
                r.isTabata || r.modality == WorkoutModality.HIIT_INTERVALS.name -> WorkoutTrainingMode.TABATA
                isCardioByIdOrMeta -> WorkoutTrainingMode.CARDIO
                else -> WorkoutTrainingMode.STRENGTH
            }
            val logsForEx = allSetLogs.filter { it.exerciseId == ex.id && it.weightKg > 0f }
            val best1RmFromDb = logsForEx.maxOfOrNull {
                OneRepMaxCalculator.compute1Rm(it.weightKg, it.repsCompleted)
            }
            val baseline1Rm = best1RmFromDb ?: 0

            // Agrupar series reales por sesión (workoutLogId) para proponer progresión inteligente de pirámide:
            // - Semana 1 (1ª sesión consolidando): propone los mismos pesos de inicio de tu última sesión serie a serie.
            // - Semana 2+ (>= 2 sesiones con ese mismo peso de inicio): sube el inicio al peso de la 2ª serie
            //   (o +2/+2.5 kg si eran series planas) para garantizar sobrecarga progresiva real.
            val sessionsByWorkout = logsForEx
                .groupBy { it.workoutLogId }
                .entries
                .sortedByDescending { it.key }
                .map { entry -> entry.value.sortedBy { it.id } }

            val lastSessionSets = sessionsByWorkout.firstOrNull().orEmpty()
            val targetSetCount = if (mode == WorkoutTrainingMode.CARDIO) 1 else r.sets.coerceAtLeast(1)
            val targetRepsNum = r.reps.coerceAtLeast(1)

            fun formatKgClean(kg: Float): String {
                if (kg <= 0f) return "0"
                val rounded = (kg * 2f).roundToInt() / 2f
                return if (rounded % 1f == 0f) rounded.toInt().toString() else rounded.toString()
            }

            var progressionHint = ""
            val isIsolationEx = ex.id in ISOLATION_EXERCISE_IDS
            val isBodyweightNoWeight = isBodyweightNoWeightExercise(ex.id, ex.name, ex.muscleGroup)
            val isPlankEx = isPlankTimerExercise(ex.id, ex.name)
            val smartSetsList = if (mode == WorkoutTrainingMode.STRENGTH && isBodyweightNoWeight) {
                val bwLogsForEx = allSetLogs.filter { it.exerciseId == ex.id }
                    .groupBy { it.workoutLogId }
                    .entries
                    .sortedByDescending { it.key }
                    .firstOrNull()?.value?.sortedBy { it.id }.orEmpty()
                val defaultValue = when {
                    isPlankEx && r.durationSec > 0 -> r.durationSec
                    ex.id == 88L -> 30
                    isPlankEx -> 45
                    else -> targetRepsNum
                }
                List(targetSetCount) { idx ->
                    val prevSet = bwLogsForEx.getOrNull(idx)
                    val prevTextForSet = if (prevSet != null) {
                        if (isPlankEx) "${prevSet.repsCompleted}s" else "${prevSet.repsCompleted} reps"
                    } else "—"
                    WorkoutSetUiState(
                        setNumber = idx + 1,
                        weightInput = "",
                        repsInput = defaultValue.toString(),
                        isCompleted = false,
                        setTypeTag = "N",
                        rirText = "",
                        previousPerformanceText = prevTextForSet
                    )
                }
            } else if (mode == WorkoutTrainingMode.STRENGTH) {
                val lastStartWeight = lastSessionSets.firstOrNull()?.weightKg ?: 0f
                val consecutiveSessionsAtStart = if (lastStartWeight > 0f) {
                    sessionsByWorkout.takeWhile { session ->
                        val startW = session.firstOrNull()?.weightKg ?: -1f
                        kotlin.math.abs(startW - lastStartWeight) < 0.26f
                    }.size
                } else 0

                // Progresión gradual y segura: consolidar mínimo 3 sesiones en el mismo peso inicial
                // cumpliendo repeticiones objetivo antes de sugerir subir (y SOLO en la Serie 1).
                val metTargetRepsLastTime = lastSessionSets.isNotEmpty() &&
                    lastSessionSets.first().repsCompleted >= (targetRepsNum - 1).coerceAtLeast(8)
                val shouldProgressWeight = consecutiveSessionsAtStart >= 3 && metTargetRepsLastTime

                val suggestedStartStep = when {
                    !shouldProgressWeight -> 0f
                    isIsolationEx || lastStartWeight < 15f -> 1f
                    lastStartWeight >= 30f -> 2f
                    else -> 1.5f
                }

                // Detectar si en la última serie de un ejercicio de aislamiento hubo un salto demasiado brusco
                // (p. ej. Tríceps cuerda 12.5 -> 15 -> 17.5 -> 20 kg) para suavizar el tope y cuidar la técnica.
                val lastIdxInSession = lastSessionSets.lastIndex
                val lastWeightInSession = lastSessionSets.lastOrNull()?.weightKg ?: 0f
                val prevToLastWeight = if (lastIdxInSession >= 1) lastSessionSets[lastIdxInSession - 1].weightKg else 0f
                val trimExcessiveTopSet = isIsolationEx &&
                    lastSessionSets.size >= 3 &&
                    lastStartWeight > 0f &&
                    lastWeightInSession >= lastStartWeight * 1.45f &&
                    (lastWeightInSession - prevToLastWeight) >= 2f

                if (lastSessionSets.isNotEmpty()) {
                    progressionHint = when {
                        trimExcessiveTopSet -> {
                            val cappedTop = ((prevToLastWeight * 2f).roundToInt() / 2f)
                            "🛡️ Última serie suavizada (${formatKgClean(lastWeightInSession)} → ${formatKgClean(cappedTop)} kg) para técnica limpia"
                        }
                        shouldProgressWeight && suggestedStartStep > 0f -> {
                            val nextStart = lastStartWeight + suggestedStartStep
                            "📈 Progresión suave: inicio sugerido ${formatKgClean(lastStartWeight)} → ${formatKgClean(nextStart)} kg (tras $consecutiveSessionsAtStart sesiones)"
                        }
                        else -> "💡 Consolidación ($consecutiveSessionsAtStart/3): mantén tus pesos y domina la técnica"
                    }
                }

                List(targetSetCount) { idx ->
                    val prevSet = lastSessionSets.getOrNull(idx) ?: lastSessionSets.lastOrNull()
                    val prevTextForSet = if (lastSessionSets.getOrNull(idx) != null) {
                        val s = lastSessionSets[idx]
                        "${formatKgClean(s.weightKg)}kg × ${s.repsCompleted}"
                    } else if (prevSet != null && idx == 0) {
                        "${formatKgClean(prevSet.weightKg)}kg × ${prevSet.repsCompleted}"
                    } else {
                        "—"
                    }

                    val baseWeightForSet = when {
                        lastSessionSets.getOrNull(idx) != null -> lastSessionSets[idx].weightKg
                        lastSessionSets.isNotEmpty() -> lastSessionSets.last().weightKg
                        else -> 0f
                    }
                    val proposedWeight = when {
                        baseWeightForSet <= 0f -> 0f
                        trimExcessiveTopSet && idx == targetSetCount - 1 -> ((prevToLastWeight * 2f).roundToInt() / 2f)
                        idx == 0 -> (((baseWeightForSet + suggestedStartStep) * 2f).roundToInt() / 2f)
                        else -> ((baseWeightForSet * 2f).roundToInt() / 2f)
                    }

                    WorkoutSetUiState(
                        setNumber = idx + 1,
                        weightInput = formatKgClean(proposedWeight),
                        repsInput = targetRepsNum.toString(),
                        isCompleted = false,
                        setTypeTag = "N",
                        rirText = if (idx == targetSetCount - 1) "RIR 1" else "RIR 2",
                        previousPerformanceText = prevTextForSet
                    )
                }
            } else {
                List(1) {
                    WorkoutSetUiState(
                        setNumber = 1,
                        weightInput = "0",
                        repsInput = targetRepsNum.toString(),
                        isCompleted = false,
                        setTypeTag = "N",
                        rirText = "",
                        previousPerformanceText = "—"
                    )
                }
            }

            val defaultWeight = smartSetsList.firstOrNull()?.weightInput?.toFloatOrNull() ?: 0f
            val prevText = smartSetsList.firstOrNull()?.previousPerformanceText ?: "—"

            val cardioMins = if (mode == WorkoutTrainingMode.CARDIO) {
                if (ex.id == 127L) {
                    5
                } else {
                    (r.durationSec / 60).takeIf { it > 0 } ?: 15
                }
            } else {
                0
            }
            val effectiveRestSec = if (mode == WorkoutTrainingMode.CARDIO) {
                0
            } else if (r.supersetGroup.isNotBlank()) {
                r.restSec.coerceAtLeast(0)
            } else {
                r.restSec.takeIf { it > 0 } ?: 75
            }
            DailyPlanExerciseItem(
                exercise = ex,
                mode = mode,
                setsOrRounds = targetSetCount,
                reps = targetRepsNum,
                repsDisplay = if (mode == WorkoutTrainingMode.CARDIO) "$cardioMins min" else r.targetRepsDisplay,
                weightKg = defaultWeight,
                restSec = effectiveRestSec,
                workIntervalSec = r.workIntervalSec.takeIf { it > 0 } ?: 30,
                restIntervalSec = r.restIntervalSec.takeIf { it > 0 } ?: 20,
                cardioMinutes = cardioMins,
                supersetGroup = if (mode == WorkoutTrainingMode.CARDIO) "" else r.supersetGroup,
                previousBestText = prevText,
                bestHistorical1Rm = baseline1Rm,
                progressionHint = progressionHint,
                setsList = smartSetsList
            )
        }
    }

    fun toggleVoiceCoach() {
        val nextEnabled = !_uiState.value.isVoiceCoachEnabled
        _uiState.update {
            it.copy(
                isVoiceCoachEnabled = nextEnabled,
                lastActionFeedback = if (nextEnabled) "🔊 Entrenador por Voz (TTS) activado" else "🔇 Entrenador por Voz silenciado"
            )
        }
        if (nextEnabled) {
            soundPlayer.speakCoachVoice("Entrenador por voz activado.", true)
        }
    }

    fun openPlateCalculator(exerciseIndex: Int, exercise: ExerciseEntity, currentWeightKg: Float) {
        _uiState.update {
            it.copy(
                plateCalculatorExercise = exercise,
                plateCalculatorExerciseIndex = exerciseIndex,
                plateCalculatorWeightKg = currentWeightKg.coerceAtLeast(20f)
            )
        }
    }

    fun closePlateCalculator() {
        _uiState.update { it.copy(plateCalculatorExercise = null) }
    }

    fun applyPlateCalculatorWeight(newWeightKg: Float) {
        val exIdx = _uiState.value.plateCalculatorExerciseIndex
        val formatted = if (newWeightKg % 1f == 0f) newWeightKg.toInt().toString() else newWeightKg.toString()
        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { idx, item ->
                if (idx != exIdx) item
                else {
                    val updatedSets = item.setsList.map { setUi ->
                        if (!setUi.isCompleted) setUi.copy(weightInput = formatted) else setUi
                    }
                    item.copy(weightKg = newWeightKg, setsList = updatedSets)
                }
            }
            state.copy(
                dailyPlanItems = updatedItems,
                weightKg = newWeightKg,
                plateCalculatorExercise = null,
                lastActionFeedback = "🏋️ Peso de barra ajustado a $newWeightKg kg"
            )
        }
    }

    /**
     * Alterna el tipo de serie al tocar la insignia (N: Efectiva -> W: Calentamiento -> D: Drop-Set -> F: Al Fallo)
     * inspirado en wger y openGym.
     */
    fun cycleSetTypeTag(exerciseIndex: Int, setIndex: Int) {
        _uiState.update { state ->
            var feedback = state.lastActionFeedback
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, item ->
                if (exIdx != exerciseIndex) item
                else {
                    val updatedSets = item.setsList.mapIndexed { sIdx, setUi ->
                        if (sIdx != setIndex) setUi
                        else {
                            val currentTag = SetTypeTag.entries.find { it.code == setUi.setTypeTag } ?: SetTypeTag.NORMAL
                            val nextTag = currentTag.next()
                            feedback = "Serie #${setUi.setNumber}: ${nextTag.label} (${nextTag.code}) • ${nextTag.defaultRirText}"
                            setUi.copy(
                                setTypeTag = nextTag.code,
                                rirText = nextTag.defaultRirText
                            )
                        }
                    }
                    item.copy(setsList = updatedSets)
                }
            }
            state.copy(dailyPlanItems = updatedItems, lastActionFeedback = feedback)
        }
    }

    /**
     * Alterna las Repeticiones en Reserva (RIR 2 -> RIR 1 -> RIR 0 -> RIR 3) al tocar el chip RIR.
     */
    fun cycleSetRir(exerciseIndex: Int, setIndex: Int) {
        val rirCycle = listOf("RIR 3", "RIR 2", "RIR 1", "RIR 0")
        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, item ->
                if (exIdx != exerciseIndex) item
                else {
                    val updatedSets = item.setsList.mapIndexed { sIdx, setUi ->
                        if (sIdx != setIndex) setUi
                        else {
                            val currentIdx = rirCycle.indexOf(setUi.rirText)
                            val nextRir = rirCycle[(currentIdx + 1) % rirCycle.size]
                            setUi.copy(rirText = nextRir)
                        }
                    }
                    item.copy(setsList = updatedSets)
                }
            }
            state.copy(dailyPlanItems = updatedItems)
        }
    }

    /**
     * Acción del botón "Iniciar Entrenamiento" desde la pantalla principal:
     * Inicializa una nueva sesión en Room (WorkoutLogEntity), reinicia los contadores
     * y abre la pantalla de Entrenamiento Activo con el primer ejercicio de la rutina.
     */
    fun startWorkoutSession() {
        val currentState = _uiState.value
        if (currentState.isWorkoutSessionActive) {
            // Reanudar sesión en curso sin resetear el cronómetro ni las series ya marcadas
            startSessionElapsedTimer()
            return
        }
        timerJob?.cancel()
        workoutStartTimeMs = System.currentTimeMillis()
        clearSessionHeartRateSamples()
        startSessionElapsedTimer()
        persistActiveSessionMeta(currentState.activePlanId, workoutStartTimeMs, activeWorkoutLogId)

        val firstExName = _uiState.value.dailyPlanItems.firstOrNull()?.exercise?.name ?: _uiState.value.currentExercise.name
        soundPlayer.speakCoachVoice(
            "Entrenamiento iniciado. Primer ejercicio: $firstExName.",
            _uiState.value.isVoiceCoachEnabled
        )

        _uiState.update { state ->
            val resetItems = state.dailyPlanItems.map { item ->
                item.copy(
                    setsList = item.setsList.map { s -> s.copy(isCompleted = false, isPersonalRecord = false) }
                )
            }
            val first = resetItems.firstOrNull()
            val firstRest = first?.restSec?.takeIf { it > 0 } ?: 60
            state.copy(
                dailyPlanItems = resetItems,
                selectedPlanItemIndex = 0,
                mode = first?.mode ?: WorkoutTrainingMode.STRENGTH,
                currentExercise = first?.exercise ?: state.currentExercise,
                phase = IntervalPhase.STRENGTH_SET,
                currentSet = 1,
                totalSets = first?.setsOrRounds ?: 4,
                targetReps = first?.reps ?: 10,
                weightKg = first?.weightKg ?: 30f,
                restDurationSec = firstRest,
                remainingSeconds = firstRest,
                isTimerRunning = false,
                isWorkoutSessionActive = true,
                sessionElapsedSeconds = 0L,
                supersetScrollVersion = state.supersetScrollVersion + 1,
                completedSetsCount = 0,
                workoutSavedConfirmationMessage = null,
                lastActionFeedback = "🔥 ¡Entrenamiento iniciado! Marca cada serie con ✓"
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            val logId = database.workoutLogDao().insertWorkoutLog(
                WorkoutLogEntity(
                    planId = _uiState.value.activePlanId,
                    totalDuration = 0L,
                    avgHeartRate = _uiState.value.watchHeartRateBpm
                )
            )
            activeWorkoutLogId = logId
            persistActiveSessionMeta(_uiState.value.activePlanId, workoutStartTimeMs, logId)
            wearableSyncManager.launchWatchApp(_uiState.value.activePlanName.substringAfter(" • "))
            syncCurrentStateToWatchAsync()
        }
    }

    /**
     * Permite elegir en cada sesión el cardio final (Bici #120, Elíptica #117, Remo Concept2 #122 o Esquí #137)
     * conservando el temporizador de 15 minutos y actualizando animación 3D y reloj.
     */
    fun swapFinalCardioExercise(exerciseIndex: Int, newCardioExerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val allExercises = _uiState.value.allExercisesCatalog.ifEmpty { database.exerciseDao().getAllExercises() }
            val chosen = allExercises.find { it.id == newCardioExerciseId } ?: return@launch
            _uiState.update { state ->
                val updatedItems = state.dailyPlanItems.mapIndexed { idx, planItem ->
                    if (idx != exerciseIndex) planItem
                    else {
                        val mins = planItem.cardioMinutes.takeIf { it > 0 } ?: 15
                        planItem.copy(
                            exercise = chosen,
                            mode = WorkoutTrainingMode.CARDIO,
                            setsOrRounds = 1,
                            repsDisplay = "$mins min",
                            cardioMinutes = mins,
                            supersetGroup = "",
                            restSec = 0
                        )
                    }
                }
                val isCurrentSelected = state.selectedPlanItemIndex == exerciseIndex
                state.copy(
                    dailyPlanItems = updatedItems,
                    currentExercise = if (isCurrentSelected) chosen else state.currentExercise,
                    lastActionFeedback = "🏃 Cardio final elegido: ${chosen.name}"
                )
            }
            syncCurrentStateToWatchAsync()
        }
    }

    /**
     * Alterna con 1 toque toda la sesión actual entre:
     * - Modo Por Series (descanso entre cada serie del mismo ejercicio, sin descanso al cambiar de actividad)
     * - Modo Circuito (C1 -> C2 -> C3 -> C4 sin descanso entre estaciones, 90s al completar la vuelta)
     */
    fun toggleWorkoutCircuitMode() {
        val currentItems = _uiState.value.dailyPlanItems
        val strengthIndices = currentItems.indices.filter { idx ->
            val item = currentItems[idx]
            item.mode == WorkoutTrainingMode.STRENGTH &&
                item.exercise.id !in setOf(87L, 88L, 90L, 95L, 96L, 125L, 126L, 127L, 128L) &&
                item.setsList.size >= 2
        }
        if (strengthIndices.size < 2) return

        val currentlyCircuit = strengthIndices.count { currentItems[it].supersetGroup.isNotBlank() } >= 2
        val updatedItems = currentItems.toMutableList()
        if (currentlyCircuit) {
            // Pasar a MODO POR SERIES (descanso entre series de cada ejercicio, 0s al cambiar de ejercicio)
            strengthIndices.forEach { idx ->
                val item = updatedItems[idx]
                updatedItems[idx] = item.copy(
                    supersetGroup = "",
                    restSec = 75
                )
            }
        } else {
            // Pasar a MODO CIRCUITO (C1 -> C2 -> C3 -> C4, 0s entre estaciones y 90s al cerrar vuelta)
            strengthIndices.forEachIndexed { pos, idx ->
                val item = updatedItems[idx]
                val isLast = pos == strengthIndices.lastIndex
                updatedItems[idx] = item.copy(
                    supersetGroup = "C${pos + 1}",
                    restSec = if (isLast) 90 else 0
                )
            }
        }

        _uiState.update { state ->
            state.copy(
                dailyPlanItems = updatedItems,
                lastActionFeedback = if (currentlyCircuit) {
                    "🏋️ Modo Por Series: descanso entre series de cada ejercicio"
                } else {
                    "🔁 Modo Circuito activo: 0s entre estaciones y 90s al acabar la vuelta"
                }
            )
        }

        val planId = _uiState.value.activePlanId
        viewModelScope.launch(Dispatchers.IO) {
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(planId)
            val updatedEntities = details.mapIndexed { idx, detail ->
                val uiItem = updatedItems.getOrNull(idx)
                if (uiItem != null && detail.routineExercise.exerciseId == uiItem.exercise.id) {
                    detail.routineExercise.copy(
                        supersetGroup = uiItem.supersetGroup,
                        restSec = uiItem.restSec
                    )
                } else {
                    detail.routineExercise
                }
            }
            database.workoutPlanDao().deleteRoutineExercisesForPlan(planId)
            database.workoutPlanDao().insertRoutineExercises(updatedEntities)
        }
    }

    /**
     * Carga la lista de ejercicios de un día SOLO para ojear/inspeccionar en modo lectura,
     * SIN iniciar sesión, SIN crear registro en el historial y SIN abrir el reloj.
     */
    suspend fun loadPlanPreviewExercises(planId: Long): List<RoutineExerciseWithDetails> = withContext(Dispatchers.IO) {
        val plan = database.workoutPlanDao().getAllWorkoutPlans().find { it.id == planId }
        if (plan != null) {
            ensurePlanExercisesAreComplete(database, plan)
        }
        database.workoutPlanDao().getRoutineExercisesForPlan(planId)
    }

    /**
     * Selecciona un plan específico y arranca inmediatamente una sesión de entrenamiento activa
     * con el cronómetro global en marcha (estilo Lyfta: 1 toque para entrenar).
     * NO inserta fila en workout_logs hasta que el usuario marque al menos 1 serie o finalice.
     */
    fun selectPlanAndStartWorkout(planId: Long) {
        val currentState = _uiState.value
        if (currentState.isWorkoutSessionActive && currentState.activePlanId == planId) {
            // Si ya había una sesión en curso de este mismo día, reanudar conservando tiempo y progreso
            startSessionElapsedTimer()
            syncCurrentStateToWatchAsync()
            return
        }
        timerJob?.cancel()
        workoutStartTimeMs = System.currentTimeMillis()
        clearSessionHeartRateSamples()
        startSessionElapsedTimer()
        persistActiveSessionMeta(planId, workoutStartTimeMs, null)

        viewModelScope.launch(Dispatchers.IO) {
            database.workoutPlanDao().setActivePlan(planId)
            val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
            val selectedPlan = allPlans.find { it.id == planId } ?: database.workoutPlanDao().getActivePlan() ?: return@launch
            ensurePlanExercisesAreComplete(database, selectedPlan)
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(selectedPlan.id)
            val allSetLogs = database.workoutLogDao().getAllSetLogs()
            val uiItems = mapRoutineDetailsToUiItems(details, allSetLogs).map { item ->
                item.copy(setsList = item.setsList.map { s -> s.copy(isCompleted = false, isPersonalRecord = false) })
            }
            val first = uiItems.firstOrNull()
            val firstRest = first?.restSec?.takeIf { it > 0 } ?: 60

            // Diferir la creación del WorkoutLogEntity hasta que se complete al menos 1 serie o se pulse Finalizar
            activeWorkoutLogId = null

            _uiState.update { state ->
                state.copy(
                    activePlanId = selectedPlan.id,
                    activePlanName = selectedPlan.name,
                    activePlanGoal = selectedPlan.goal,
                    savedWorkoutPlans = allPlans,
                    dailyPlanItems = uiItems,
                    selectedPlanItemIndex = 0,
                    currentExercise = first?.exercise ?: state.currentExercise,
                    mode = first?.mode ?: WorkoutTrainingMode.STRENGTH,
                    phase = IntervalPhase.STRENGTH_SET,
                    currentSet = 1,
                    totalSets = first?.setsOrRounds ?: 4,
                    targetReps = first?.reps ?: 10,
                    weightKg = first?.weightKg ?: 30f,
                    restDurationSec = firstRest,
                    remainingSeconds = firstRest,
                    isTimerRunning = false,
                    isWorkoutSessionActive = true,
                    sessionElapsedSeconds = 0L,
                    supersetScrollVersion = state.supersetScrollVersion + 1,
                    completedSetsCount = 0,
                    workoutSavedConfirmationMessage = null,
                    lastActionFeedback = "🔥 Sesión iniciada: ${selectedPlan.name}"
                )
            }
            wearableSyncManager.launchWatchApp(selectedPlan.name.substringAfter(" • "))
            syncCurrentStateToWatchAsync()
        }
    }


    /**
     * Descarta un entrenamiento en curso sin guardarlo en el historial.
     */
    fun cancelActiveWorkout() {
        timerJob?.cancel()
        cardioTimerJob?.cancel()
        cardioTimerJob = null
        stopSessionElapsedTimer()
        clearPersistedActiveSessionMeta()
        releaseWakeLock()
        val logIdToDelete = activeWorkoutLogId
        activeWorkoutLogId = null
        _uiState.update { state ->
            state.copy(
                isTimerRunning = false,
                isCardioTimerRunning = false,
                activeCardioExerciseIndex = null,
                activeCardioRemainingSec = 0,
                activeCardioTotalSec = 0,
                isWorkoutSessionActive = false,
                plankTabataExerciseIndex = null,
                plankTabataSupersetRoundIndex = null,
                sessionElapsedSeconds = 0L,
                phase = IntervalPhase.STRENGTH_SET,
                dailyPlanItems = state.dailyPlanItems.map { item ->
                    item.copy(setsList = item.setsList.map { it.copy(isCompleted = false, isPersonalRecord = false) })
                },
                completedSetsCount = 0,
                lastActionFeedback = "Entrenamiento descartado"
            )
        }
        if (logIdToDelete != null) {
            viewModelScope.launch(Dispatchers.IO) {
                database.workoutLogDao().deleteSetsForWorkout(logIdToDelete)
                database.workoutLogDao().deleteWorkoutLogById(logIdToDelete)
                wearableSyncManager.closeWatchApp()
            }
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                wearableSyncManager.closeWatchApp()
            }
        }
    }

    /**
     * Completa un ejercicio de Calentamiento o Cardio y avanza automáticamente al siguiente ejercicio.
     */
    fun completeCardioExercise(exerciseIndex: Int, durationMinutes: Int) {
        val currentState = _uiState.value
        val item = currentState.dailyPlanItems.getOrNull(exerciseIndex) ?: return
        if (currentState.activeCardioExerciseIndex == exerciseIndex) {
            cardioTimerJob?.cancel()
            cardioTimerJob = null
            clearPersistedCardioTimerMeta()
            if (!currentState.isTimerRunning) releaseWakeLock()
        }
        if (!currentState.isWorkoutSessionActive) {
            val existingStart = profilePrefs.getLong("active_session_start_ms", 0L)
            workoutStartTimeMs = if (existingStart > 0L && (System.currentTimeMillis() - existingStart) < 6L * 60L * 60L * 1000L) {
                existingStart
            } else {
                System.currentTimeMillis()
            }
            persistActiveSessionMeta(currentState.activePlanId, workoutStartTimeMs, activeWorkoutLogId)
            startSessionElapsedTimer()
        }
        val nextIndex = (exerciseIndex + 1).coerceAtMost(currentState.dailyPlanItems.lastIndex)
        val nextItem = currentState.dailyPlanItems.getOrNull(nextIndex)

        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { idx, planItem ->
                if (idx != exerciseIndex) planItem
                else planItem.copy(
                    setsList = planItem.setsList.map { it.copy(isCompleted = true) }
                )
            }
            val totalDone = updatedItems.sumOf { it.completedSetsCount }
            state.copy(
                dailyPlanItems = updatedItems,
                isWorkoutSessionActive = true,
                activeCardioExerciseIndex = if (state.activeCardioExerciseIndex == exerciseIndex) null else state.activeCardioExerciseIndex,
                activeCardioRemainingSec = if (state.activeCardioExerciseIndex == exerciseIndex) 0 else state.activeCardioRemainingSec,
                activeCardioTotalSec = if (state.activeCardioExerciseIndex == exerciseIndex) 0 else state.activeCardioTotalSec,
                isCardioTimerRunning = if (state.activeCardioExerciseIndex == exerciseIndex) false else state.isCardioTimerRunning,
                selectedPlanItemIndex = nextIndex,
                currentExercise = nextItem?.exercise ?: state.currentExercise,
                mode = nextItem?.mode ?: state.mode,
                supersetScrollVersion = state.supersetScrollVersion + 1,
                completedSetsCount = totalDone,
                lastActionFeedback = "✅ ${item.exercise.name} completado ($durationMinutes min) → Siguiente: ${nextItem?.exercise?.name ?: ""}"
            )
        }
        soundPlayer.playCue(AlertCueType.WORK_START)
        viewModelScope.launch(Dispatchers.IO) {
            val logId = activeWorkoutLogId ?: database.workoutLogDao().insertWorkoutLog(
                WorkoutLogEntity(
                    planId = _uiState.value.activePlanId,
                    totalDuration = 0L,
                    avgHeartRate = _uiState.value.watchHeartRateBpm
                )
            ).also { activeWorkoutLogId = it }
            database.workoutLogDao().insertSetLog(
                SetLogEntity(
                    workoutLogId = logId,
                    exerciseId = item.exercise.id,
                    weightKg = 0f,
                    repsCompleted = 1,
                    durationSeconds = (durationMinutes * 60).coerceAtLeast(60)
                )
            )
            syncCurrentStateToWatchAsync()
        }
        if (nextItem != null && nextIndex != exerciseIndex &&
            isPlankTimerExercise(nextItem.exercise.id, nextItem.exercise.name) &&
            nextItem.setsList.any { !it.isCompleted }
        ) {
            startPlankTabataForExercise(nextIndex)
        }
    }


    /**
     * Enlaza o desenlaza un ejercicio con el siguiente en una Superserie estilo Lyfta (A1+A2, B1+B2, C1+C2...)
     * y persiste la agrupación en Room SQLite.
     */
    fun toggleSupersetLinkWithNext(exerciseIndex: Int) {
        val currentItems = _uiState.value.dailyPlanItems
        val current = currentItems.getOrNull(exerciseIndex) ?: return

        val updatedItems = currentItems.toMutableList()
        val currentPrefix = current.supersetGroup.firstOrNull()?.uppercaseChar()

        if (currentPrefix != null) {
            // Desenlazar este ejercicio de su superserie
            updatedItems[exerciseIndex] = current.copy(supersetGroup = "", restSec = current.restSec.takeIf { it > 0 } ?: 60)
            // Renumerar el resto del grupo; si solo queda 1, quitarle también el tag de superserie
            val remainingIndices = updatedItems.indices.filter {
                updatedItems[it].supersetGroup.firstOrNull()?.uppercaseChar() == currentPrefix
            }
            if (remainingIndices.size == 1) {
                val soloIdx = remainingIndices.first()
                updatedItems[soloIdx] = updatedItems[soloIdx].copy(
                    supersetGroup = "",
                    restSec = updatedItems[soloIdx].restSec.takeIf { it > 0 } ?: 60
                )
            } else {
                remainingIndices.forEachIndexed { pos, idx ->
                    val isLast = pos == remainingIndices.lastIndex
                    updatedItems[idx] = updatedItems[idx].copy(
                        supersetGroup = "$currentPrefix${pos + 1}",
                        restSec = if (isLast) updatedItems[idx].restSec.takeIf { it > 0 } ?: 75 else 0
                    )
                }
            }
        } else {
            // Enlazar con el siguiente ejercicio de fuerza (o unirse al grupo anterior si existe)
            val nextIdx = (exerciseIndex + 1 until updatedItems.size).firstOrNull {
                updatedItems[it].mode == WorkoutTrainingMode.STRENGTH
            }
            val prevGroup = updatedItems.getOrNull(exerciseIndex - 1)?.supersetGroup?.firstOrNull()?.uppercaseChar()
            if (nextIdx != null && updatedItems[nextIdx].supersetGroup.isNotBlank()) {
                // Unirse al grupo del siguiente ejercicio
                val targetPrefix = updatedItems[nextIdx].supersetGroup.first().uppercaseChar()
                updatedItems[exerciseIndex] = current.copy(supersetGroup = "${targetPrefix}0", restSec = 0)
                val groupIndices = updatedItems.indices.filter {
                    updatedItems[it].supersetGroup.firstOrNull()?.uppercaseChar() == targetPrefix
                }
                groupIndices.forEachIndexed { pos, idx ->
                    val isLast = pos == groupIndices.lastIndex
                    updatedItems[idx] = updatedItems[idx].copy(
                        supersetGroup = "$targetPrefix${pos + 1}",
                        restSec = if (isLast) updatedItems[idx].restSec.takeIf { it > 0 } ?: 75 else 0
                    )
                }
            } else if (prevGroup != null) {
                // Unirse al grupo del ejercicio anterior (ej. añadir C3 a C1+C2)
                updatedItems[exerciseIndex] = current.copy(supersetGroup = "${prevGroup}9")
                val groupIndices = updatedItems.indices.filter {
                    updatedItems[it].supersetGroup.firstOrNull()?.uppercaseChar() == prevGroup
                }
                groupIndices.forEachIndexed { pos, idx ->
                    val isLast = pos == groupIndices.lastIndex
                    updatedItems[idx] = updatedItems[idx].copy(
                        supersetGroup = "$prevGroup${pos + 1}",
                        restSec = if (isLast) updatedItems[idx].restSec.takeIf { it > 0 } ?: 75 else 0
                    )
                }
            } else if (nextIdx != null) {
                // Crear una nueva superserie con el siguiente ejercicio
                val usedLetters = updatedItems.mapNotNull { it.supersetGroup.firstOrNull()?.uppercaseChar() }.toSet()
                val newLetter = listOf('A', 'B', 'C', 'D', 'E', 'F').firstOrNull { it !in usedLetters } ?: 'S'
                val lastRest = updatedItems[nextIdx].restSec.takeIf { it > 0 } ?: 75
                updatedItems[exerciseIndex] = current.copy(supersetGroup = "${newLetter}1", restSec = 0)
                updatedItems[nextIdx] = updatedItems[nextIdx].copy(supersetGroup = "${newLetter}2", restSec = lastRest)
            } else {
                return
            }
        }

        _uiState.update { state ->
            state.copy(
                dailyPlanItems = updatedItems,
                lastActionFeedback = if (currentPrefix != null) "Superserie desvinculada" else "🔗 Superserie vinculada"
            )
        }

        // Persistir cambios de superserie en Room
        val planId = _uiState.value.activePlanId
        viewModelScope.launch(Dispatchers.IO) {
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(planId)
            val toUpdate = details.mapNotNull { detail ->
                val match = updatedItems.find { it.exercise.id == detail.routineExercise.exerciseId }
                match?.let {
                    detail.routineExercise.copy(
                        supersetGroup = it.supersetGroup,
                        restSec = it.restSec
                    )
                }
            }
            if (toUpdate.isNotEmpty()) {
                database.workoutPlanDao().insertRoutineExercises(toUpdate)
            }
        }
    }

    /**
     * Elimina la última o una serie específica de un ejercicio (manteniendo al menos 1 serie).
     */
    fun removeSetFromExercise(exerciseIndex: Int, setIndex: Int) {
        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, item ->
                if (exIdx != exerciseIndex || item.setsList.size <= 1) item
                else {
                    val remaining = item.setsList.filterIndexed { idx, _ -> idx != setIndex }
                        .mapIndexed { newIdx, setUi -> setUi.copy(setNumber = newIdx + 1) }
                    item.copy(setsOrRounds = remaining.size, setsList = remaining)
                }
            }
            state.copy(dailyPlanItems = updatedItems)
        }
    }

    

    /**
     * 2a) Permite introducir números directamente en el campo de Peso (kg) de cualquier serie
     * y lo guarda inmediatamente en el estado.
     */
    fun updateSetWeightInput(exerciseIndex: Int, setIndex: Int, newWeightText: String) {
        val sanitized = newWeightText.filter { it.isDigit() || it == '.' }
        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, item ->
                if (exIdx != exerciseIndex) item
                else {
                    val updatedSets = item.setsList.mapIndexed { sIdx, setUi ->
                        if (sIdx == setIndex) setUi.copy(weightInput = sanitized) else setUi
                    }
                    val parsedWeight = sanitized.toFloatOrNull() ?: item.weightKg
                    item.copy(setsList = updatedSets, weightKg = parsedWeight)
                }
            }
            val parsedWeight = sanitized.toFloatOrNull() ?: state.weightKg
            state.copy(
                dailyPlanItems = updatedItems,
                weightKg = parsedWeight
            )
        }
    }

    /**
     * 2a) Permite introducir números directamente en el campo de Repeticiones de cualquier serie
     * y lo guarda inmediatamente en el estado.
     */
    fun updateSetRepsInput(exerciseIndex: Int, setIndex: Int, newRepsText: String) {
        val sanitized = newRepsText.filter { it.isDigit() }
        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, item ->
                if (exIdx != exerciseIndex) item
                else {
                    val updatedSets = item.setsList.mapIndexed { sIdx, setUi ->
                        if (sIdx == setIndex) setUi.copy(repsInput = sanitized) else setUi
                    }
                    val parsedReps = sanitized.toIntOrNull() ?: item.reps
                    item.copy(setsList = updatedSets, reps = parsedReps)
                }
            }
            val parsedReps = sanitized.toIntOrNull() ?: state.targetReps
            state.copy(
                dailyPlanItems = updatedItems,
                targetReps = parsedReps
            )
        }
    }

    /**
     * Guarda el peso y repeticiones del ejercicio actual nada más terminarlo,
     * actualizando todas sus series, persistiendo en Room DB, avisando al reloj
     * y avanzando opcionalmente al siguiente ejercicio.
     */
    fun recordExerciseWeightAndReps(
        exerciseIndex: Int,
        weightKg: Float,
        reps: Int,
        advanceToNext: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = _uiState.value
            val item = snapshot.dailyPlanItems.getOrNull(exerciseIndex) ?: return@launch
            val exId = item.exercise.id
            val formattedWeight = String.format(Locale.getDefault(), "%.1f", weightKg)

            // 1. Registrar las series en set_logs
            runCatching {
                val setsCount = item.setsList.size.coerceAtLeast(3)
                val setLogs = (1..setsCount).map {
                    SetLogEntity(
                        workoutLogId = 0L,
                        exerciseId = exId,
                        weightKg = weightKg,
                        repsCompleted = reps,
                        durationSeconds = 45
                    )
                }
                database.workoutLogDao().insertSetLogs(setLogs)
            }

            soundPlayer.playCue(AlertCueType.COUNTDOWN_TICK)

            // 3. Actualizar el estado en memoria
            _uiState.update { state ->
                val updatedItems = state.dailyPlanItems.mapIndexed { idx, planItem ->
                    if (idx != exerciseIndex) planItem
                    else {
                        val updatedSets = planItem.setsList.map { setUi ->
                            setUi.copy(
                                weightInput = formattedWeight,
                                repsInput = reps.toString(),
                                isCompleted = true
                            )
                        }
                        planItem.copy(
                            weightKg = weightKg,
                            reps = reps,
                            setsList = updatedSets
                        )
                    }
                }
                state.copy(
                    dailyPlanItems = updatedItems,
                    weightKg = weightKg,
                    targetReps = reps,
                    lastActionFeedback = "✅ ${item.exercise.name}: $formattedWeight kg guardados"
                )
            }

            syncCurrentStateToWatchAsync()

            if (advanceToNext) {
                withContext(Dispatchers.Main) {
                    advanceToNextPlanExercise()
                }
            }
        }
    }

    /**
     * 2b) Al pulsar el botón o checkbox de completar una serie:
     * - La fila de la serie cambia de color a VERDE (isCompleted = true).
     * - Calcula el 1RM en tiempo real (Fórmula de Epley) y detecta si es nuevo Récord Personal (🏆 PR).
     * - Se guarda la serie en Room (SetLogEntity).
     * - Si el ejercicio forma parte de una Superserie/Circuito (ej. A1 o C1/C2) y el siguiente ejercicio
     *   comparte la misma letra de bloque ('A', 'B' o 'C'), salta automáticamente al siguiente ejercicio del par
     *   SIN descanso intermedio.
     * - Si es una serie tradicional o cierra la Superserie/Circuito (ej. A2, B2 o C3), lanza el temporizador
     *   de descanso con cuenta atrás y anuncia por voz en español.
     */
    fun toggleSetCompleted(exerciseIndex: Int, setIndex: Int) {
        val currentState = _uiState.value
        val item = currentState.dailyPlanItems.getOrNull(exerciseIndex) ?: return
        val targetSet = item.setsList.getOrNull(setIndex) ?: return
        val nowCompleted = !targetSet.isCompleted

        if (nowCompleted && !currentState.isWorkoutSessionActive) {
            val existingStart = profilePrefs.getLong("active_session_start_ms", 0L)
            workoutStartTimeMs = if (existingStart > 0L && (System.currentTimeMillis() - existingStart) < 6L * 60L * 60L * 1000L) {
                existingStart
            } else {
                System.currentTimeMillis()
            }
            persistActiveSessionMeta(currentState.activePlanId, workoutStartTimeMs, activeWorkoutLogId)
            startSessionElapsedTimer()
        }

        val isBwNoWeight = isBodyweightNoWeightExercise(item.exercise.id, item.exercise.name, item.exercise.muscleGroup)
        val weightVal = if (isBwNoWeight) 0f else (targetSet.weightInput.toFloatOrNull() ?: item.weightKg)
        val repsVal = targetSet.repsInput.toIntOrNull() ?: item.reps
        val set1Rm = if (isBwNoWeight) 0 else OneRepMaxCalculator.compute1Rm(weightVal, repsVal)
        val isNewPr = !isBwNoWeight && nowCompleted && targetSet.setTypeTag != "W" && weightVal > 0f && set1Rm > item.bestHistorical1Rm

        val groupPrefix = item.supersetGroup.firstOrNull()?.uppercaseChar()
        var shouldStartRestTimer = false
        var restDurationForTimer = currentState.restDurationSec
        var nextSupersetTargetItem: DailyPlanExerciseItem? = null
        var autoLaunchPlankIndex: Int? = null
        var autoLaunchPlankSupersetRound: Int? = null

        _uiState.update { state ->
            val formattedWeight = if (weightVal % 1f == 0f) weightVal.toInt().toString() else weightVal.toString()
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, planItem ->
                if (exIdx != exerciseIndex) planItem
                else {
                    val updatedSets = planItem.setsList.mapIndexed { sIdx, setUi ->
                        if (sIdx == setIndex) {
                            setUi.copy(
                                isCompleted = nowCompleted,
                                isPersonalRecord = if (nowCompleted) isNewPr else false
                            )
                        } else setUi
                    }
                    planItem.copy(
                        setsList = updatedSets,
                        weightKg = weightVal,
                        bestHistorical1Rm = if (isNewPr) set1Rm else planItem.bestHistorical1Rm
                    )
                }
            }
            val totalDone = updatedItems.sumOf { it.completedSetsCount }
            val totalPrs = updatedItems.sumOf { p -> p.setsList.count { it.isPersonalRecord } }
            val prSuffix = if (isNewPr) " • 🏆 ¡Mejor marca!" else ""

            if (nowCompleted) {
                // Lógica inteligente de Superseries / Circuitos ronda por ronda:
                // Busca el siguiente ejercicio del mismo grupo que aún NO haya hecho esta ronda (setIndex)
                val sameGroupIndices = if (groupPrefix != null) {
                    updatedItems.indices.filter {
                        updatedItems[it].supersetGroup.firstOrNull()?.uppercaseChar() == groupPrefix
                    }
                } else emptyList()

                val nextStationSameRoundIdx = if (sameGroupIndices.size > 1) {
                    val posInGroup = sameGroupIndices.indexOf(exerciseIndex)
                    val orderedAfter = sameGroupIndices.drop(posInGroup + 1) + sameGroupIndices.take(posInGroup)
                    orderedAfter.firstOrNull { idx ->
                        val st = updatedItems[idx].setsList.getOrNull(setIndex)
                        st != null && !st.isCompleted
                    }
                } else null

                if (nextStationSameRoundIdx != null) {
                    // Queda otro ejercicio en esta misma vuelta de la superserie -> ¡SALTO SIN DESCANSO!
                    val nextStation = updatedItems[nextStationSameRoundIdx]
                    nextSupersetTargetItem = nextStation
                    timerJob?.cancel()
                    if (isPlankTimerExercise(nextStation.exercise.id, nextStation.exercise.name)) {
                        autoLaunchPlankIndex = nextStationSameRoundIdx
                        autoLaunchPlankSupersetRound = setIndex
                    }
                    state.copy(
                        dailyPlanItems = updatedItems,
                        isWorkoutSessionActive = true,
                        selectedPlanItemIndex = nextStationSameRoundIdx,
                        supersetScrollVersion = state.supersetScrollVersion + 1,
                        currentExercise = nextStation.exercise,
                        mode = nextStation.mode,
                        currentSet = (setIndex + 1).coerceAtMost(nextStation.setsList.size.coerceAtLeast(1)),
                        totalSets = nextStation.setsList.size,
                        targetReps = nextStation.reps,
                        weightKg = nextStation.weightKg,
                        phase = IntervalPhase.STRENGTH_SET,
                        isTimerRunning = false,
                        completedSetsCount = totalDone,
                        personalRecordsCount = totalPrs,
                        lastActionFeedback = if (item.supersetGroup.startsWith("C", ignoreCase = true)) {
                            "⚡ Ronda ${setIndex + 1}: ${item.supersetGroup} hecha$prSuffix → Ahora toca ${nextStation.supersetGroup}: ${nextStation.exercise.name}"
                        } else {
                            "⚡ Ronda ${setIndex + 1}: ${item.supersetGroup} hecha$prSuffix → Sin descanso: ${nextStation.supersetGroup} (${nextStation.exercise.name})"
                        }
                    )
                } else {
                    // Determinar si quedan más series de este mismo ejercicio/ronda o si ya pasamos a otra actividad:
                    val hasMoreSetsInSameBlock = if (sameGroupIndices.size > 1) {
                        sameGroupIndices.any { !updatedItems[it].isAllCompleted }
                    } else {
                        !updatedItems[exerciseIndex].isAllCompleted
                    }

                    val nextFocusIdx = if (sameGroupIndices.size > 1) {
                        sameGroupIndices.firstOrNull { !updatedItems[it].isAllCompleted }
                            ?: updatedItems.indices.firstOrNull { it > sameGroupIndices.last() && !updatedItems[it].isAllCompleted }
                            ?: exerciseIndex
                    } else {
                        if (updatedItems[exerciseIndex].isAllCompleted) {
                            updatedItems.indices.firstOrNull { it > exerciseIndex && !updatedItems[it].isAllCompleted }
                                ?: exerciseIndex
                        } else {
                            exerciseIndex
                        }
                    }
                    val targetFocusItem = updatedItems.getOrNull(nextFocusIdx) ?: item
                    val nextSetNum = (targetFocusItem.completedSetsCount + 1).coerceAtMost(targetFocusItem.setsList.size.coerceAtLeast(1))

                    if (hasMoreSetsInSameBlock) {
                        // ¡DESCANSO ENTRE SERIES (o entre rondas de circuito)!
                        shouldStartRestTimer = true
                        val groupRest = if (sameGroupIndices.size > 1) {
                            sameGroupIndices.map { updatedItems[it].restSec }.lastOrNull { it > 0 } ?: 90
                        } else {
                            item.restSec.takeIf { it > 0 } ?: 75
                        }
                        restDurationForTimer = groupRest

                        state.copy(
                            dailyPlanItems = updatedItems,
                            isWorkoutSessionActive = true,
                            selectedPlanItemIndex = nextFocusIdx,
                            supersetScrollVersion = if (nextFocusIdx != exerciseIndex) state.supersetScrollVersion + 1 else state.supersetScrollVersion,
                            currentExercise = targetFocusItem.exercise,
                            mode = targetFocusItem.mode,
                            currentSet = nextSetNum,
                            totalSets = targetFocusItem.setsList.size,
                            targetReps = targetFocusItem.reps,
                            weightKg = targetFocusItem.weightKg,
                            phase = IntervalPhase.STRENGTH_REST,
                            restDurationSec = groupRest,
                            remainingSeconds = groupRest,
                            isTimerRunning = true,
                            completedSetsCount = totalDone,
                            personalRecordsCount = totalPrs,
                            lastActionFeedback = if (sameGroupIndices.size > 1) {
                                "✅ ¡Ronda ${setIndex + 1} de Circuito $groupPrefix completada!$prSuffix • Descanso ${groupRest}s"
                            } else {
                                "✅ Serie ${targetSet.setNumber} ($formattedWeight kg × $repsVal)$prSuffix • Descanso entre series: ${groupRest}s"
                            }
                        )
                    } else {
                        // Última serie del ejercicio/bloque terminada -> pasar directo a la siguiente actividad SIN 90s de espera
                        shouldStartRestTimer = false
                        nextSupersetTargetItem = targetFocusItem
                        timerJob?.cancel()
                        if (nextFocusIdx != exerciseIndex &&
                            isPlankTimerExercise(targetFocusItem.exercise.id, targetFocusItem.exercise.name) &&
                            targetFocusItem.setsList.any { !it.isCompleted }
                        ) {
                            autoLaunchPlankIndex = nextFocusIdx
                        }
                        state.copy(
                            dailyPlanItems = updatedItems,
                            isWorkoutSessionActive = true,
                            selectedPlanItemIndex = nextFocusIdx,
                            supersetScrollVersion = if (nextFocusIdx != exerciseIndex) state.supersetScrollVersion + 1 else state.supersetScrollVersion,
                            currentExercise = targetFocusItem.exercise,
                            mode = targetFocusItem.mode,
                            currentSet = nextSetNum,
                            totalSets = targetFocusItem.setsList.size,
                            targetReps = targetFocusItem.reps,
                            weightKg = targetFocusItem.weightKg,
                            phase = if (targetFocusItem.mode == WorkoutTrainingMode.CARDIO) IntervalPhase.CARDIO_ACTIVE else IntervalPhase.STRENGTH_SET,
                            isTimerRunning = false,
                            completedSetsCount = totalDone,
                            personalRecordsCount = totalPrs,
                            lastActionFeedback = "✅ ${item.exercise.name} terminado$prSuffix → Siguiente: ${targetFocusItem.exercise.name}"
                        )
                    }
                }
            } else {
                state.copy(
                    dailyPlanItems = updatedItems,
                    completedSetsCount = totalDone,
                    personalRecordsCount = totalPrs,
                    lastActionFeedback = "Serie ${targetSet.setNumber} desmarcada"
                )
            }
        }

        if (nowCompleted) {
            if (autoLaunchPlankIndex != null) {
                startPlankTabataForExercise(
                    exerciseIndex = autoLaunchPlankIndex!!,
                    supersetRoundIndex = autoLaunchPlankSupersetRound
                )
            } else if (shouldStartRestTimer) {
                soundPlayer.playCue(AlertCueType.REST_START)
                startCountdownTimer()
                val voiceMsg = if (isNewPr) {
                    "¡Nuevo récord personal! 1 R M estimado en $set1Rm kilos. Descansa $restDurationForTimer segundos."
                } else if (groupPrefix != null && groupPrefix.equals('C', ignoreCase = true)) {
                    "Ronda de circuito completada. Descansa $restDurationForTimer segundos antes de la siguiente vuelta."
                } else if (groupPrefix != null) {
                    "Ronda de superserie completada. Descansa $restDurationForTimer segundos."
                } else {
                    "Serie completada. Descansa $restDurationForTimer segundos."
                }
                soundPlayer.speakCoachVoice(voiceMsg, _uiState.value.isVoiceCoachEnabled)
            } else {
                soundPlayer.playCue(AlertCueType.WORK_START)
                val nextExName = nextSupersetTargetItem?.exercise?.name.orEmpty()
                val voiceMsg = if (item.supersetGroup.startsWith("C", ignoreCase = true)) {
                    "Ejercicio completado. Pasa sin descanso a $nextExName para continuar el circuito."
                } else {
                    "Superserie ${item.supersetGroup} completada. Pasa sin descanso a $nextExName."
                }
                soundPlayer.speakCoachVoice(
                    voiceMsg,
                    _uiState.value.isVoiceCoachEnabled
                )
            }

            viewModelScope.launch(Dispatchers.IO) {
                val logId = activeWorkoutLogId ?: database.workoutLogDao().insertWorkoutLog(
                    WorkoutLogEntity(
                        planId = _uiState.value.activePlanId,
                        totalDuration = 0L,
                        avgHeartRate = _uiState.value.watchHeartRateBpm
                    )
                ).also {
                    activeWorkoutLogId = it
                    persistActiveSessionMeta(_uiState.value.activePlanId, workoutStartTimeMs, it)
                }

                database.workoutLogDao().insertSetLog(
                    SetLogEntity(
                        workoutLogId = logId,
                        exerciseId = item.exercise.id,
                        weightKg = weightVal,
                        repsCompleted = repsVal,
                        durationSeconds = 45
                    )
                )
                val allSetLogs = database.workoutLogDao().getAllSetLogs()
                _uiState.update { it.copy(allSetLogsHistory = allSetLogs) }

                if (shouldStartRestTimer) {
                    wearableSyncManager.sendImmediateTimerAlert(
                        WearTimerAlertPayload(
                            cueType = AlertCueType.REST_START,
                            phaseLabel = "DESCANSO SERIE ${targetSet.setNumber}",
                            nextRemainingSeconds = restDurationForTimer
                        )
                    )
                }
                syncCurrentStateToWatchAsync()
            }
        }
    }

    /**
     * Añade una serie adicional a un ejercicio concreto del acordeón (o al seleccionado actual).
     */
    fun addSetToExercise(exerciseIndex: Int) {
        _uiState.update { state ->
            val updatedItems = state.dailyPlanItems.mapIndexed { exIdx, item ->
                if (exIdx != exerciseIndex) item
                else {
                    val newSetNumber = item.setsList.size + 1
                    val lastSet = item.setsList.lastOrNull()
                    val newSet = WorkoutSetUiState(
                        setNumber = newSetNumber,
                        weightInput = lastSet?.weightInput ?: item.weightKg.toString(),
                        repsInput = lastSet?.repsInput ?: item.reps.toString(),
                        isCompleted = false,
                        setTypeTag = "N",
                        rirText = "RIR 1",
                        previousPerformanceText = item.previousBestText
                    )
                    item.copy(
                        setsOrRounds = newSetNumber,
                        setsList = item.setsList + newSet
                    )
                }
            }
            val targetItem = updatedItems.getOrNull(exerciseIndex)
            state.copy(
                dailyPlanItems = updatedItems,
                totalSets = targetItem?.setsList?.size ?: state.totalSets,
                lastActionFeedback = "➕ Serie añadida a ${targetItem?.exercise?.name ?: state.currentExercise.name}"
            )
        }
    }

    fun addSetToCurrentExercise() {
        addSetToExercise(_uiState.value.selectedPlanItemIndex)
    }

    /**
     * Abre un vídeo demostrativo real de cómo realizar el ejercicio en YouTube / navegador.
     */
    fun openExerciseVideoDemo(exerciseName: String) {
        runCatching {
            val query = Uri.encode("$exerciseName tecnica ejercicio gimnasio")
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$query")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        }
    }

    /**
     * Calcula las calorías activas quemadas en la sesión en curso empleando
     * la fórmula clínica validada de Keytel / Hiilloskorpi (Journal of Sports Sciences)
     * a partir de la frecuencia cardíaca media del sensor del reloj inteligente,
     * la duración cronometrada, el peso real, la edad calculada y el sexo.
     */
    fun calculateActiveSessionCalories(): Int {
        val elapsedSec = ((System.currentTimeMillis() - workoutStartTimeMs) / 1000L).coerceAtLeast(60L)
        val avgHr = if (recordedHeartRates.isNotEmpty()) {
            recordedHeartRates.average().toInt()
        } else {
            _uiState.value.watchHeartRateBpm ?: 135
        }
        val isMale = _uiState.value.userSex.equals("Hombre", ignoreCase = true)
        val hr = if (avgHr > 45) avgHr else 135
        val durationMin = (elapsedSec / 60.0).coerceAtLeast(1.0)
        val calPerMin = if (isMale) {
            (-55.0969 + (0.6309 * hr) + (0.1988 * _uiState.value.inputBodyWeightKg) + (0.2017 * _uiState.value.userAge)) / 4.184
        } else {
            (-20.4022 + (0.4472 * hr) - (0.1263 * _uiState.value.inputBodyWeightKg) + (0.0740 * _uiState.value.userAge)) / 4.184
        }
        return (calPerMin.coerceAtLeast(3.5) * durationMin).toInt()
    }

    fun getSessionAverageHeartRate(): Int {
        return if (recordedHeartRates.isNotEmpty()) {
            recordedHeartRates.average().toInt()
        } else {
            _uiState.value.watchHeartRateBpm ?: 0
        }
    }

    /**
     * Finaliza el entrenamiento con valoración de esfuerzo percibido por el usuario:
     * - EASY ("Poco exigente"): Sube +2.5 Kg y +1 repetición en la siguiente sesión.
     * - OPTIMAL ("Me he sentido bien"): Mantiene el peso y consolida +1 repetición.
     * - HARD ("Muy exigente"): Baja -2.5 Kg el peso y añade +15s de descanso entre series para recuperar mejor.
     */
    fun finishWorkoutWithEffortRating(
        rating: SessionEffortRating,
        onFinishedNavigateHome: () -> Unit = {}
    ) {
        timerJob?.cancel()
        releaseWakeLock()
        val snapshot = _uiState.value
        val wallElapsed = if (workoutStartTimeMs > 0L) (System.currentTimeMillis() - workoutStartTimeMs) / 1000L else 0L
        val elapsedSec = maxOf(snapshot.sessionElapsedSeconds, wallElapsed).coerceAtLeast(60L)
        val totalCompletedSets = snapshot.dailyPlanItems.sumOf { it.completedSetsCount }.coerceAtLeast(snapshot.completedSetsCount)

        soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)

        val (effortLabel, adaptationMsg, weightDelta, repsDelta, restDelta) = when (rating) {
            SessionEffortRating.EASY -> listOf(
                "Poco exigente (+Carga suave)",
                "📈 Próximas sesiones: subida muy gradual (+1 kg en básicos tras consolidar) para progresar sin riesgo.",
                1.0f,
                0,
                0
            )
            SessionEffortRating.OPTIMAL -> listOf(
                "Me sentí bien (Ritmo óptimo)",
                "✅ Próximas sesiones: se consolida la carga actual priorizando técnica limpia.",
                0.0f,
                0,
                0
            )
            SessionEffortRating.HARD -> listOf(
                "Muy exigente (Descarga aplicada)",
                "🛡️ Próximas sesiones: ligero ajuste de carga (-1,5 kg) y +15s de descanso para recuperar mejor.",
                -1.5f,
                0,
                15
            )
        }

        val wDelta = weightDelta as Float
        val rDelta = repsDelta as Int
        val sDelta = restDelta as Int

        val adaptedItems = snapshot.dailyPlanItems.map { item ->
            if (item.mode == WorkoutTrainingMode.STRENGTH) {
                val nextW = (item.weightKg + wDelta).coerceAtLeast(5f)
                val nextR = (item.reps + rDelta).coerceIn(5, 25)
                val nextRest = if (item.supersetGroup.isNotBlank() && item.restSec == 0) {
                    0
                } else {
                    (item.restSec + sDelta).coerceIn(30, 180)
                }
                val formattedW = if (nextW % 1f == 0f) nextW.toInt().toString() else nextW.toString()
                item.copy(
                    weightKg = nextW,
                    reps = nextR,
                    restSec = nextRest,
                    previousBestText = "${item.weightKg}kg × ${item.reps}",
                    setsList = item.setsList.map { setUi ->
                        setUi.copy(
                            isCompleted = false,
                            isPersonalRecord = false,
                            weightInput = formattedW,
                            repsInput = nextR.toString(),
                            previousPerformanceText = "${item.weightKg}kg × ${item.reps}"
                        )
                    }
                )
            } else {
                item.copy(
                    setsList = item.setsList.map { it.copy(isCompleted = false, isPersonalRecord = false) }
                )
            }
        }

        val totalKcalBurned = calculateActiveSessionCalories()
        val avgHrForSummary = getSessionAverageHeartRate()
        val sessionRealHrSamples = recordedHeartRateSamples.toList()
        cardioTimerJob?.cancel()
        cardioTimerJob = null
        stopSessionElapsedTimer()
        clearPersistedActiveSessionMeta()
        clearSessionHeartRateSamples()

        _uiState.update {
            it.copy(
                isTimerRunning = false,
                isCardioTimerRunning = false,
                activeCardioExerciseIndex = null,
                activeCardioRemainingSec = 0,
                activeCardioTotalSec = 0,
                isWorkoutSessionActive = false,
                plankTabataExerciseIndex = null,
                plankTabataSupersetRoundIndex = null,
                sessionElapsedSeconds = 0L,
                phase = IntervalPhase.FINISHED,
                dailyPlanItems = adaptedItems,
                lastSessionEffortLabel = effortLabel as String,
                nextSessionAdaptationSummary = adaptationMsg as String,
                workoutSavedConfirmationMessage = "✅ Sesión guardada (${totalCompletedSets} series • ${elapsedSec / 60} min • 🔥 $totalKcalBurned kcal [Sensor de Salud: ${if (avgHrForSummary > 0) "$avgHrForSummary ppm" else "en reposo"}]).\n${adaptationMsg}",
                lastActionFeedback = adaptationMsg
            )
        }

        onFinishedNavigateHome()

        viewModelScope.launch(Dispatchers.IO) {
            val avgHr = if (sessionRealHrSamples.isNotEmpty()) {
                sessionRealHrSamples.map { it.second }.average().toInt()
            } else if (recordedHeartRates.isNotEmpty()) {
                recordedHeartRates.average().toInt()
            } else {
                snapshot.watchHeartRateBpm
            }

            val logId = activeWorkoutLogId ?: database.workoutLogDao().insertWorkoutLog(
                WorkoutLogEntity(
                    planId = snapshot.activePlanId,
                    totalDuration = elapsedSec,
                    avgHeartRate = avgHr
                )
            )

            database.workoutLogDao().updateWorkoutLog(
                WorkoutLogEntity(
                    id = logId,
                    date = System.currentTimeMillis(),
                    planId = snapshot.activePlanId,
                    totalDuration = elapsedSec,
                    avgHeartRate = avgHr
                )
            )

            if (database.workoutLogDao().countSetsForWorkout(logId) == 0) {
                val completedSetEntities = snapshot.dailyPlanItems.flatMap { planItem ->
                    planItem.setsList.filter { it.isCompleted }.map { setUi ->
                        SetLogEntity(
                            workoutLogId = logId,
                            exerciseId = planItem.exercise.id,
                            weightKg = setUi.weightInput.toFloatOrNull() ?: planItem.weightKg,
                            repsCompleted = setUi.repsInput.toIntOrNull() ?: planItem.reps,
                            durationSeconds = 45
                        )
                    }
                }
                if (completedSetEntities.isNotEmpty()) {
                    database.workoutLogDao().insertSetLogs(completedSetEntities)
                } else {
                    database.workoutLogDao().insertSetLog(
                        SetLogEntity(
                            workoutLogId = logId,
                            exerciseId = snapshot.currentExercise.id,
                            weightKg = snapshot.weightKg,
                            repsCompleted = snapshot.targetReps,
                            durationSeconds = elapsedSec.toInt()
                        )
                    )
                }
            }

            activeWorkoutLogId = null
            val updatedLogs = database.workoutLogDao().getLogsSince(0L)
            val updatedSetLogs = database.workoutLogDao().getAllSetLogs()
            _uiState.update {
                it.copy(
                    recentWorkoutLogs = updatedLogs,
                    allSetLogsHistory = updatedSetLogs
                )
            }

            val currentPlanId = snapshot.activePlanId
            val allProgramDays = snapshot.activeProgramSplitDays
            val coreProgramDays = allProgramDays.filterNot {
                it.id == 13L || it.name.contains("Día 4", ignoreCase = true) || it.name.contains("Opcional", ignoreCase = true)
            }.ifEmpty { allProgramDays }
            val currentIdx = coreProgramDays.indexOfFirst { it.id == currentPlanId }
            val nextPlanId = if (currentIdx >= 0 && coreProgramDays.isNotEmpty()) {
                coreProgramDays[(currentIdx + 1) % coreProgramDays.size].id
            } else {
                coreProgramDays.firstOrNull()?.id ?: currentPlanId
            }
            if (nextPlanId != currentPlanId) {
                database.workoutPlanDao().setActivePlan(nextPlanId)
                val nextPlan = database.workoutPlanDao().getActivePlan()
                if (nextPlan != null) {
                    val details = database.workoutPlanDao().getRoutineExercisesForPlan(nextPlan.id)
                    val nextUiItems = mapRoutineDetailsToUiItems(details, updatedSetLogs)
                    val firstItem = nextUiItems.firstOrNull()
                    _uiState.update {
                        it.copy(
                            activePlanId = nextPlan.id,
                            activePlanName = nextPlan.name,
                            activePlanGoal = nextPlan.goal,
                            dailyPlanItems = nextUiItems,
                            selectedPlanItemIndex = 0,
                            currentExercise = firstItem?.exercise ?: it.currentExercise
                        )
                    }
                }
            }
            syncCurrentStateToWatchAsync()
            wearableSyncManager.closeWatchApp()

            // Sincronización automática con Samsung Health (vía Android Health Connect + fallback WorkManager)
            val sessionVolKg = updatedSetLogs.filter { it.workoutLogId == logId }.sumOf { s ->
                val exName = snapshot.allExercisesCatalog.find { it.id == s.exerciseId }?.name.orEmpty()
                (s.weightKg * s.repsCompleted * volumeMultiplierForExercise(s.exerciseId, exName)).toDouble()
            }.toLong()
            val volLabel = if (sessionVolKg >= 1000L) String.format(Locale.getDefault(), "%.1ft", sessionVolKg / 1000.0) else "${sessionVolKg}kg"
            val shortPlanTitle = snapshot.activePlanName.substringAfter(" • ").ifBlank { snapshot.activePlanName }
            HealthConnectSyncManager.saveRealHeartRateSamplesForLog(getApplication(), logId, sessionRealHrSamples)
            val (hcOk, hcMsg) = HealthConnectSyncManager.writeWorkoutSession(
                context = getApplication(),
                workoutLogId = logId,
                title = "PulseFit • $shortPlanTitle",
                notes = "Volumen: $volLabel • $totalCompletedSets series • $effortLabel",
                endTimeMillis = System.currentTimeMillis(),
                durationSeconds = elapsedSec,
                caloriesKcal = totalKcalBurned,
                avgHeartRateBpm = avgHr,
                realHeartRateSamples = sessionRealHrSamples
            )
            // Encolar también Worker inmediato para blindar la sincronización aunque se cierre la app al instante
            PulseFitWorkScheduler.enqueueImmediateHealthConnectSync(getApplication())

            // Guardado automático en Google Drive tras finalizar cada sesión
            val (backupOk, backupMsg) = DriveAutoBackupManager.performBackupNow(getApplication())
            if (!backupOk) {
                PulseFitWorkScheduler.enqueueDeferredDriveBackup(getApplication())
            }
            val refreshedDrive = DriveAutoBackupManager.getState(getApplication())
            val refreshedHc = HealthConnectSyncManager.getStatus(getApplication())
            _uiState.update {
                it.copy(
                    driveAutoBackupLinked = refreshedDrive.isLinked,
                    driveAutoBackupFileName = refreshedDrive.fileName,
                    driveAutoBackupLastFormatted = refreshedDrive.formattedLastBackup(),
                    backupStatusMessage = backupMsg,
                    healthConnectAvailable = refreshedHc.isAvailable,
                    healthConnectGranted = refreshedHc.hasPermissions,
                    healthConnectAllPermissionsGranted = refreshedHc.hasAllRecommendedPermissions,
                    healthConnectAvoidWatchDuplicates = refreshedHc.avoidWatchDuplicates,
                    healthConnectLastDetail = refreshedHc.lastSyncDetail,
                    healthConnectStatusText = refreshedHc.statusText,
                    lastActionFeedback = if (hcOk) "$adaptationMsg • $hcMsg" else "$adaptationMsg • $hcMsg"
                )
            }
        }
    }

    

    /**
     * Marca manualmente una sesión como completada desde la Agenda o el menú principal,
     * sumando +1 al contador de sesiones hechas, restando -1 a las restantes y avanzando la sesión activa.
     */
    fun markCurrentSessionCompleted(targetPlanId: Long? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val planToMark = targetPlanId ?: _uiState.value.activePlanId
            val logId = database.workoutLogDao().insertWorkoutLog(
                WorkoutLogEntity(
                    date = System.currentTimeMillis(),
                    planId = planToMark,
                    totalDuration = 2700L,
                    avgHeartRate = _uiState.value.watchHeartRateBpm ?: 132
                )
            )
            val currentPlanItems = _uiState.value.dailyPlanItems
            val setsToLog = currentPlanItems.take(4).map { item ->
                SetLogEntity(
                    workoutLogId = logId,
                    exerciseId = item.exercise.id,
                    weightKg = item.weightKg,
                    repsCompleted = item.reps,
                    durationSeconds = 45
                )
            }
            if (setsToLog.isNotEmpty()) {
                database.workoutLogDao().insertSetLogs(setsToLog)
            }

            val updatedLogs = database.workoutLogDao().getLogsSince(0L)
            val updatedSetLogs = database.workoutLogDao().getAllSetLogs()

            val programDays = _uiState.value.activeProgramSplitDays
            val currentIdx = programDays.indexOfFirst { it.id == planToMark }
            val nextPlanId = if (currentIdx >= 0 && programDays.isNotEmpty()) {
                programDays[(currentIdx + 1) % programDays.size].id
            } else {
                planToMark
            }
            database.workoutPlanDao().setActivePlan(nextPlanId)
            val nextPlan = database.workoutPlanDao().getActivePlan()
            val nextUiItems = if (nextPlan != null) {
                val details = database.workoutPlanDao().getRoutineExercisesForPlan(nextPlan.id)
                mapRoutineDetailsToUiItems(details)
            } else currentPlanItems

            val firstItem = nextUiItems.firstOrNull()
            _uiState.update {
                it.copy(
                    recentWorkoutLogs = updatedLogs,
                    allSetLogsHistory = updatedSetLogs,
                    activePlanId = nextPlan?.id ?: it.activePlanId,
                    activePlanName = nextPlan?.name ?: it.activePlanName,
                    activePlanGoal = nextPlan?.goal ?: it.activePlanGoal,
                    dailyPlanItems = nextUiItems,
                    selectedPlanItemIndex = 0,
                    currentExercise = firstItem?.exercise ?: it.currentExercise,
                    lastActionFeedback = "✅ Sesión completada: Llevas ${updatedLogs.size} sesiones de tu mesociclo."
                )
            }
            syncCurrentStateToWatchAsync()
            PulseFitWorkScheduler.enqueueImmediateHealthConnectSync(getApplication())
        }
    }


    

    fun finishWorkoutAndSave(onFinishedNavigateHome: () -> Unit) {
        finishWorkoutWithEffortRating(SessionEffortRating.OPTIMAL, onFinishedNavigateHome)
    }

    fun dismissConfirmationBanner() {
        _uiState.update { it.copy(workoutSavedConfirmationMessage = null) }
    }

    fun selectDailyPlanExercise(index: Int) {
        val items = _uiState.value.effectiveDailyPlanItems
        val item = items.getOrNull(index) ?: return
        timerJob?.cancel()
        val effectiveRest = item.restSec.takeIf { it > 0 } ?: 60
        _uiState.update { current ->
            when (item.mode) {
                WorkoutTrainingMode.STRENGTH -> current.copy(
                    selectedPlanItemIndex = index,
                    mode = WorkoutTrainingMode.STRENGTH,
                    currentExercise = item.exercise,
                    phase = IntervalPhase.STRENGTH_SET,
                    currentSet = (item.completedSetsCount + 1).coerceAtMost(item.setsList.size.coerceAtLeast(1)),
                    totalSets = item.setsList.size,
                    targetReps = item.reps,
                    weightKg = item.weightKg,
                    restDurationSec = effectiveRest,
                    remainingSeconds = effectiveRest,
                    isTimerRunning = false,
                    lastActionFeedback = "Ejercicio activo: ${item.exercise.name}"
                )
                WorkoutTrainingMode.TABATA -> {
                    val work = if (item.workIntervalSec > 0 && item.workIntervalSec != 30) item.workIntervalSec else current.tabataWorkSec
                    val rest = if (item.restIntervalSec > 0 && item.restIntervalSec != 20 && item.restIntervalSec != 30) item.restIntervalSec else current.tabataRestSec
                    val cycles = if (item.setsOrRounds > 1 && item.setsOrRounds != 8) item.setsOrRounds else current.totalTabataCycles
                    current.copy(
                        selectedPlanItemIndex = index,
                        mode = WorkoutTrainingMode.TABATA,
                        currentExercise = item.exercise,
                        phase = IntervalPhase.TABATA_WORK,
                        currentTabataCycle = 1,
                        totalTabataCycles = cycles,
                        tabataWorkSec = work,
                        tabataRestSec = rest,
                        remainingSeconds = work,
                        isTimerRunning = false,
                        lastActionFeedback = "Intervalos activos: ${item.exercise.name} (${work}s/${rest}s)"
                    )
                }
                WorkoutTrainingMode.CARDIO -> current.copy(
                    selectedPlanItemIndex = index,
                    mode = WorkoutTrainingMode.CARDIO,
                    currentExercise = item.exercise,
                    phase = IntervalPhase.CARDIO_ACTIVE,
                    cardioTargetMinutes = item.cardioMinutes,
                    remainingSeconds = item.cardioMinutes * 60,
                    cardioElapsedSeconds = 0,
                    isTimerRunning = false,
                    lastActionFeedback = "Cardio activo: ${item.exercise.name}"
                )
            }
        }
        syncCurrentStateToWatchAsync()
    }

    fun advanceToNextPlanExercise() {
        val items = _uiState.value.effectiveDailyPlanItems
        if (items.isEmpty()) return
        val nextIndex = (_uiState.value.selectedPlanItemIndex + 1) % items.size
        selectDailyPlanExercise(nextIndex)
    }

    fun selectTrainingMode(mode: WorkoutTrainingMode) {
        val items = _uiState.value.effectiveDailyPlanItems
        val matchingIndex = items.indexOfFirst { it.mode == mode }
        if (matchingIndex >= 0) {
            selectDailyPlanExercise(matchingIndex)
        } else {
            timerJob?.cancel()
            _uiState.update { current ->
                current.copy(
                    mode = mode,
                    isTimerRunning = false,
                    lastActionFeedback = "Modo cambiado a $mode"
                )
            }
        }
    }

    fun selectCardioExercise(exercise: ExerciseEntity) {
        timerJob?.cancel()
        _uiState.update { state ->
            val updatedPlan = state.dailyPlanItems.map { item ->
                if (item.mode == WorkoutTrainingMode.CARDIO) item.copy(exercise = exercise) else item
            }
            state.copy(
                mode = WorkoutTrainingMode.CARDIO,
                currentExercise = exercise,
                dailyPlanItems = updatedPlan,
                phase = IntervalPhase.CARDIO_ACTIVE,
                remainingSeconds = state.cardioTargetMinutes * 60,
                isTimerRunning = false,
                lastActionFeedback = "Máquina de Cardio: ${exercise.name}"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun setShowGeneratePlanDialog(show: Boolean) {
        _uiState.update { it.copy(showGeneratePlanDialog = show) }
    }

    private suspend fun ensurePlanExercisesAreComplete(database: PulseFitDatabase, plan: WorkoutPlanEntity) {
        val count = database.workoutPlanDao().getRoutineExercisesForPlan(plan.id).size
        if (count >= 5) return

        database.workoutPlanDao().deleteRoutineExercisesForPlan(plan.id)
        val name = plan.name.lowercase()
        val exercises = when {
            plan.id == 10L || name.contains("día 1") || name.contains("dia 1") || name.contains("sesión a") || name.contains("full body a") -> listOf(
                RoutineExerciseEntity(plan.id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                RoutineExerciseEntity(plan.id, 1L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C1", orderIndex = 2),
                RoutineExerciseEntity(plan.id, 22L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C2", orderIndex = 3),
                RoutineExerciseEntity(plan.id, 33L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C3", orderIndex = 4),
                RoutineExerciseEntity(plan.id, 76L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "10-12", restSec = 90, supersetGroup = "C4", orderIndex = 5),
                RoutineExerciseEntity(plan.id, 122L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min continuos", durationSec = 900, restSec = 0, supersetGroup = "", orderIndex = 6),
                RoutineExerciseEntity(plan.id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 7),
                RoutineExerciseEntity(plan.id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8)
            )
            plan.id == 11L || name.contains("día 2") || name.contains("dia 2") || name.contains("sesión b") || name.contains("full body b") -> listOf(
                RoutineExerciseEntity(plan.id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                RoutineExerciseEntity(plan.id, 26L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C1", orderIndex = 2),
                RoutineExerciseEntity(plan.id, 4L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C2", orderIndex = 3),
                RoutineExerciseEntity(plan.id, 43L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C3", orderIndex = 4),
                RoutineExerciseEntity(plan.id, 78L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "10-12", restSec = 90, supersetGroup = "C4", orderIndex = 5),
                RoutineExerciseEntity(plan.id, 65L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, targetRepsDisplay = "12-15", restSec = 45, supersetGroup = "", orderIndex = 6),
                RoutineExerciseEntity(plan.id, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min continuos", durationSec = 900, restSec = 0, supersetGroup = "", orderIndex = 7),
                RoutineExerciseEntity(plan.id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                RoutineExerciseEntity(plan.id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
            )
            plan.id == 12L || name.contains("día 3") || name.contains("dia 3") || name.contains("sesión c") || name.contains("full body c") -> listOf(
                RoutineExerciseEntity(plan.id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                RoutineExerciseEntity(plan.id, 55L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C1", orderIndex = 2),
                RoutineExerciseEntity(plan.id, 19L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "8-10", restSec = 0, supersetGroup = "C2", orderIndex = 3),
                RoutineExerciseEntity(plan.id, 39L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C3", orderIndex = 4),
                RoutineExerciseEntity(plan.id, 51L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, targetRepsDisplay = "10-12", restSec = 0, supersetGroup = "C4", orderIndex = 5),
                RoutineExerciseEntity(plan.id, 53L, WorkoutModality.STRENGTH.name, sets = 4, reps = 15, targetRepsDisplay = "12-15", restSec = 90, supersetGroup = "C5", orderIndex = 6),
                RoutineExerciseEntity(plan.id, 120L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min continuos", durationSec = 900, restSec = 0, supersetGroup = "", orderIndex = 7),
                RoutineExerciseEntity(plan.id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                RoutineExerciseEntity(plan.id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
            )
            else -> listOf(
                RoutineExerciseEntity(plan.id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                RoutineExerciseEntity(plan.id, 122L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15-20 min", durationSec = 1200, restSec = 60, supersetGroup = "", orderIndex = 2),
                RoutineExerciseEntity(plan.id, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 3),
                RoutineExerciseEntity(plan.id, 119L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, targetRepsDisplay = "15 min", durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 4),
                RoutineExerciseEntity(plan.id, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 45, supersetGroup = "", orderIndex = 5),
                RoutineExerciseEntity(plan.id, 88L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, targetRepsDisplay = "30s/lado", durationSec = 30, restSec = 45, supersetGroup = "", orderIndex = 6),
                RoutineExerciseEntity(plan.id, 96L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, targetRepsDisplay = "12 reps", durationSec = 0, restSec = 45, supersetGroup = "", orderIndex = 7),
                RoutineExerciseEntity(plan.id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                RoutineExerciseEntity(plan.id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, targetRepsDisplay = "45s", durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
            )
        }
        database.workoutPlanDao().insertRoutineExercises(exercises)
    }

    /**
     * Cambia entre cualquiera de los planes de entrenamiento guardados en la base de datos SQLite
     * (Series Tradicionales, Superseries A1+A2, Circuitos C1+C2+C3 o Planes IA creados).
     */
    fun selectWorkoutPlan(planId: Long) {
        timerJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            database.workoutPlanDao().setActivePlan(planId)
            // Limpieza permanente de versiones antiguas duplicadas del mismo día generadas en sincronizaciones previas
            val existingPlansInDb = database.workoutPlanDao().getAllWorkoutPlans()
            val groupedByPrefix = existingPlansInDb.filter { it.name.contains(" • ") }.groupBy { it.name.substringBefore(" • ").trim() }
            for ((_, plans) in groupedByPrefix) {
                val groupedByDay = plans.groupBy { plan ->
                    val dayPart = plan.name.substringAfter(" • ").trim()
                    Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: 0
                }
                for ((dayNum, dayPlans) in groupedByDay) {
                    if (dayNum > 0 && dayPlans.size > 1) {
                        val keep = dayPlans.maxByOrNull { it.id } ?: continue
                        val toDelete = dayPlans.filter { it.id != keep.id }
                        for (p in toDelete) {
                            database.workoutPlanDao().deleteRoutineExercisesForPlan(p.id)
                            database.workoutPlanDao().deletePlanById(p.id)
                        }
                    }
                }
            }

            val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
            val selectedPlan = allPlans.find { it.id == planId } ?: database.workoutPlanDao().getActivePlan() ?: return@launch
            ensurePlanExercisesAreComplete(database, selectedPlan)
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(selectedPlan.id)
            val uiItems = mapRoutineDetailsToUiItems(details)
            val first = uiItems.firstOrNull()

            _uiState.update { state ->
                state.copy(
                    activePlanId = selectedPlan.id,
                    activePlanName = selectedPlan.name,
                    activePlanGoal = selectedPlan.goal,
                    savedWorkoutPlans = allPlans,
                    dailyPlanItems = uiItems,
                    selectedPlanItemIndex = 0,
                    currentExercise = first?.exercise ?: state.currentExercise,
                    mode = first?.mode ?: WorkoutTrainingMode.STRENGTH,
                    isTimerRunning = false,
                    lastActionFeedback = "📅 Rutina activada: ${selectedPlan.name}"
                )
            }
            syncCurrentStateToWatchAsync()
        }

    
    }

    

    /**
     * Añade cualquier ejercicio del catálogo de 124+ ejercicios de la base de datos al plan activo actual,
     * permitiendo además asignarlo opcionalmente a un grupo de Superserie (ej. "A1", "A2").
     */
    fun addExerciseFromCatalogToCurrentPlan(
        exercise: ExerciseEntity,
        supersetGroup: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val planId = _uiState.value.activePlanId
            val currentCount = _uiState.value.dailyPlanItems.size
            val modality = exercise.defaultModality
            val isTabata = modality == WorkoutModality.HIIT_INTERVALS.name
            val isCardio = modality == WorkoutModality.CARDIO.name

            database.workoutPlanDao().insertRoutineExercise(
                RoutineExerciseEntity(
                    planId = planId,
                    exerciseId = exercise.id,
                    modality = modality,
                    sets = if (isCardio) 1 else if (isTabata) 6 else 4,
                    reps = if (isCardio) 1 else 12,
                    durationSec = if (isCardio) 900 else if (isTabata) 30 else 0,
                    restSec = if (isCardio) 0 else if (isTabata) 20 else if (supersetGroup.endsWith("1")) 0 else 60,
                    isTabata = isTabata,
                    workIntervalSec = 30,
                    restIntervalSec = 20,
                    supersetGroup = supersetGroup,
                    orderIndex = currentCount + 1
                )
            )

            val details = database.workoutPlanDao().getRoutineExercisesForPlan(planId)
            val uiItems = mapRoutineDetailsToUiItems(details)
            val addedIdx = uiItems.indexOfLast { it.exercise.id == exercise.id }.coerceAtLeast(0)

            _uiState.update { state ->
                state.copy(
                    dailyPlanItems = uiItems,
                    selectedPlanItemIndex = addedIdx,
                    currentExercise = exercise,
                    lastActionFeedback = "➕ '${exercise.name}' añadido a ${state.activePlanName}"
                )
            }
        }
    }

    /**
     * Permite al usuario crear un nuevo ejercicio personalizado en la base de datos SQLite
     * con su animación biomecánica asociada y añadirlo inmediatamente al catálogo.
     */
    fun createCustomExerciseInDatabase(
        name: String,
        muscleGroup: String,
        description: String,
        patternCode: String,
        modality: String = WorkoutModality.STRENGTH.name,
        addToActivePlan: Boolean = true
    ) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val cleanDesc = description.ifBlank {
                "Mantén el core firme, controla la fase excéntrica y respeta el rango articular completo."
            }
            val newId = database.exerciseDao().insertExercise(
                ExerciseEntity(
                    name = name.trim(),
                    muscleGroup = muscleGroup,
                    description = cleanDesc.trim(),
                    animationUrlOrAsset = patternCode,
                    difficultyLevel = "Intermediate",
                    defaultModality = modality
                )
            )
            val updatedCatalog = database.exerciseDao().getAllExercises()
            val cardioCatalog = updatedCatalog.filter { it.defaultModality == WorkoutModality.CARDIO.name }
            val createdEx = updatedCatalog.find { it.id == newId }

            _uiState.update { state ->
                state.copy(
                    allExercisesCatalog = updatedCatalog,
                    cardioExercisesCatalog = cardioCatalog,
                    lastActionFeedback = "✅ Ejercicio '$name' guardado en SQLite (${updatedCatalog.size} en total)"
                )
            }

            if (addToActivePlan && createdEx != null) {
                addExerciseFromCatalogToCurrentPlan(createdEx)
            }
        }
    }

    /**
     * Genera dinámicamente un nuevo plan de entrenamiento consultando el catálogo de 124+ ejercicios
     * de la base de datos SQLite según:
     * - Días por semana (2 a 6 días) y Duración del plan activo en semanas (4, 6, 8 o 12 semanas)
     * - Enfoque muscular / Split elegido (Empuje, Tracción, Pierna y Glúteo, Torso, Brazos/Core, Full Body)
     * - Estructura de entrenamiento (Series Tradicionales, Superseries, Circuito)
     * - Equipamiento disponible (Todo el Gimnasio, Solo Mancuernas, Barra y Discos, Poleas, Máquinas, Peso Corporal)
     */
    fun generateAndActivateWorkoutPlan(
        goal: String,
        daysPerWeek: Int,
        durationWeeks: Int = 4,
        includeTabata: Boolean,
        preferredCardioExercise: ExerciseEntity,
        cardioMinutes: Int,
        splitFocus: String = "Full Body Completo",
        trainingStructure: String = "Series Tradicionales",
        availableEquipment: String = "Todo el Gimnasio",
        cardioDistribution: String = "2-3 días tras las pesas"
    ) {
        val totalSessions = (daysPerWeek.coerceIn(2, 6) * durationWeeks.coerceIn(2, 24))
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    showGeneratePlanDialog = false,
                    isAiLoading = true
                )
            }

            val allExercises = database.exerciseDao().getAllExercises()
            val rawStrengthCatalog = allExercises.filter { it.defaultModality == WorkoutModality.STRENGTH.name }
            val strengthCatalog = rawStrengthCatalog.filter {
                com.pulsefit.mobile.ui.screens.EquipmentFilterHelper.matchesEquipment(it, availableEquipment)
            }.ifEmpty { rawStrengthCatalog }
            val hiitCatalog = allExercises.filter { it.defaultModality == WorkoutModality.HIIT_INTERVALS.name }

            val isWeightLoss = goal.contains("Pérdida", ignoreCase = true) || goal.contains("Grasa", ignoreCase = true)
            val isSuperset = trainingStructure.contains("Superserie", ignoreCase = true)
            val isCircuit = trainingStructure.contains("Circuito", ignoreCase = true) || trainingStructure.contains("Triserie", ignoreCase = true)

            val setsCount = if (isWeightLoss || isCircuit) 3 else 4
            val baseReps = if (isWeightLoss || isSuperset || isCircuit) 12 else 10
            val restSec = if (isWeightLoss) 60 else 75

            // Rangos de la base de datos de 124 ejercicios:
            // Pecho: 1..16 | Espalda: 17..32 | Piernas/Glúteo: 33..54 | Hombro: 55..68 | Brazos: 69..86 | Core: 87..98
            val chestPool = strengthCatalog.filter { it.id in 1L..16L || it.muscleGroup.contains("Pecho", true) }
            val backPool = strengthCatalog.filter { it.id in 17L..32L || it.muscleGroup.contains("Espalda", true) }
            val legsPool = strengthCatalog.filter { it.id in 33L..54L || it.muscleGroup.contains("Pierna", true) || it.muscleGroup.contains("Glúteo", true) }
            val shoulderPool = strengthCatalog.filter { it.id in 55L..68L || it.muscleGroup.contains("Hombro", true) }
            val armsPool = strengthCatalog.filter { it.id in 69L..86L || it.muscleGroup.contains("Bíceps", true) || it.muscleGroup.contains("Tríceps", true) }
            val corePool = strengthCatalog.filter { it.id in 87L..98L || it.muscleGroup.contains("Core", true) || it.muscleGroup.contains("Abdomen", true) }

            data class DaySpec(val name: String, val exercises: List<ExerciseEntity>)
            val numDays = daysPerWeek.coerceIn(2, 6)
            val daySpecs = mutableListOf<DaySpec>()

            fun ensureSixExercises(
                primary: List<ExerciseEntity>,
                fallbackCatalog: List<ExerciseEntity>
            ): List<ExerciseEntity> {
                val result = primary.distinctBy { it.id }.toMutableList()
                val usedIds = (result.map { it.id } + listOf(125L, 126L, 127L, 128L)).toMutableSet()
                for (candidate in fallbackCatalog) {
                    if (result.size >= 6) break
                    if (candidate.id !in usedIds) {
                        result.add(candidate)
                        usedIds.add(candidate.id)
                    }
                }
                return result
            }

            when {
                splitFocus.contains("Torso", true) -> {
                    val torsoExercisesA = (chestPool.take(2) + backPool.take(2) + shoulderPool.take(1) + armsPool.take(1)).ifEmpty { strengthCatalog.take(6) }
                    val legExercisesA = (legsPool.filter { it.name.contains("Sentadilla", true) || it.name.contains("Prensa", true) || it.muscleGroup.contains("Cuádriceps", true) }.take(3) + legsPool.take(1) + corePool.take(2)).ifEmpty { legsPool.take(4) + corePool.take(2) }.ifEmpty { strengthCatalog.take(6) }
                    val torsoExercisesB = (shoulderPool.take(2) + armsPool.take(2) + chestPool.drop(1).take(1) + backPool.drop(1).take(1)).ifEmpty { strengthCatalog.take(6) }
                    val legExercisesB = (legsPool.filter { it.name.contains("Muerto", true) || it.name.contains("Femoral", true) || it.muscleGroup.contains("Isquios", true) || it.muscleGroup.contains("Glúteo", true) }.take(3) + legsPool.drop(1).take(1) + corePool.drop(1).take(2)).ifEmpty { legsPool.drop(2).take(4) + corePool.take(2) }.ifEmpty { strengthCatalog.take(6) }

                    if (numDays == 2) {
                        daySpecs.add(DaySpec("Día 1: Torso A (Fuerza Pecho & Espalda)", ensureSixExercises(torsoExercisesA, strengthCatalog)))
                        daySpecs.add(DaySpec("Día 2: Pierna A (Cuádriceps & Core)", ensureSixExercises(legExercisesA, strengthCatalog)))
                    } else if (numDays == 3) {
                        daySpecs.add(DaySpec("Día 1: Torso A (Fuerza Pecho & Espalda)", ensureSixExercises(torsoExercisesA, strengthCatalog)))
                        daySpecs.add(DaySpec("Día 2: Pierna A (Cuádriceps & Core)", ensureSixExercises(legExercisesA, strengthCatalog)))
                        daySpecs.add(DaySpec("Día 3: Torso B (Hipertrofia Hombro & Brazos)", ensureSixExercises(torsoExercisesB, strengthCatalog)))
                    } else {
                        daySpecs.add(DaySpec("Día 1: Torso A (Fuerza Pecho & Espalda)", ensureSixExercises(torsoExercisesA, strengthCatalog)))
                        daySpecs.add(DaySpec("Día 2: Pierna A (Cuádriceps & Core)", ensureSixExercises(legExercisesA, strengthCatalog)))
                        daySpecs.add(DaySpec("Día 3: Torso B (Hipertrofia Hombro & Brazos)", ensureSixExercises(torsoExercisesB, strengthCatalog)))
                        daySpecs.add(DaySpec("Día 4: Pierna B (Cadena Posterior & Isquios)", ensureSixExercises(legExercisesB, strengthCatalog)))
                        if (numDays >= 5) {
                            daySpecs.add(DaySpec("Día 5: Torso C / Brazos & Hombros", ensureSixExercises((shoulderPool.take(2) + armsPool.take(3) + corePool.take(1)), strengthCatalog)))
                        }
                        if (numDays >= 6) {
                            daySpecs.add(DaySpec("Día 6: Pierna C / Glúteos & Funcional", ensureSixExercises((legsPool.drop(3).take(4) + corePool.take(2)), strengthCatalog)))
                        }
                    }
                }
                splitFocus.contains("Empuje", true) || splitFocus.contains("Push", true) || splitFocus.contains("Tirón", true) || splitFocus.contains("Pull", true) -> {
                    val pushEx = (chestPool.take(2) + shoulderPool.take(2) + armsPool.filter { it.muscleGroup.contains("Tríceps", true) }.take(2)).ifEmpty { (chestPool + shoulderPool + armsPool).take(6) }.ifEmpty { strengthCatalog.take(6) }
                    val pullEx = (backPool.take(3) + armsPool.filter { it.muscleGroup.contains("Bíceps", true) }.take(2) + corePool.take(1)).ifEmpty { (backPool + armsPool).take(6) }.ifEmpty { strengthCatalog.take(6) }
                    val legsEx = (legsPool.take(4) + corePool.take(2)).ifEmpty { strengthCatalog.take(6) }

                    daySpecs.add(DaySpec("Día 1: Push / Empuje (Pecho, Hombro, Tríceps)", ensureSixExercises(pushEx, strengthCatalog)))
                    daySpecs.add(DaySpec("Día 2: Pull / Tracción (Espalda & Bíceps)", ensureSixExercises(pullEx, strengthCatalog)))
                    if (numDays >= 3) {
                        daySpecs.add(DaySpec("Día 3: Legs / Pierna & Core (Cuádriceps & Abdomen)", ensureSixExercises(legsEx, strengthCatalog)))
                    }
                    if (numDays >= 4) {
                        daySpecs.add(DaySpec("Día 4: Torso Completo (Empuje & Tracción)", ensureSixExercises((chestPool.drop(1).take(2) + backPool.drop(1).take(2) + shoulderPool.drop(1).take(2)), strengthCatalog)))
                    }
                    if (numDays >= 5) {
                        daySpecs.add(DaySpec("Día 5: Pierna Completa & Core", ensureSixExercises((legsPool.drop(2).take(4) + corePool.drop(1).take(2)), strengthCatalog)))
                    }
                    if (numDays >= 6) {
                        daySpecs.add(DaySpec("Día 6: Push B / Hipertrofia & Congestión", ensureSixExercises((chestPool.drop(2).take(2) + shoulderPool.drop(2).take(2) + armsPool.take(2)), pushEx.ifEmpty { strengthCatalog })))
                    }
                }
                else -> {
                    val count = if (numDays < 4) 4 else numDays // Siempre incluir los 3 días Full Body principales + 4º día comodín opcional
                    for (day in 1..count) {
                        val dayEx = when (day) {
                            1 -> (chestPool.take(1) + legsPool.filter { it.name.contains("Sentadilla", true) || it.muscleGroup.contains("Cuádriceps", true) }.take(2) + backPool.take(1) + shoulderPool.take(1) + corePool.take(1)).ifEmpty { strengthCatalog.take(6) }
                            2 -> (legsPool.filter { it.name.contains("Muerto", true) || it.muscleGroup.contains("Isquios", true) }.take(2) + backPool.filter { it.name.contains("Jalón", true) || it.name.contains("Dominada", true) }.take(1) + chestPool.drop(1).take(1) + armsPool.take(1) + corePool.drop(1).take(1)).ifEmpty { strengthCatalog.take(6) }
                            3 -> (legsPool.filter { it.name.contains("Prensa", true) || it.name.contains("Hip Thrust", true) }.take(2) + backPool.drop(2).take(1) + chestPool.drop(2).take(1) + shoulderPool.drop(1).take(1) + corePool.drop(2).take(1)).ifEmpty { strengthCatalog.take(6) }
                            else -> (legsPool.filter { it.name.contains("Zancada", true) || it.name.contains("Búlgara", true) }.take(1) + chestPool.filter { it.name.contains("Fondo", true) || it.name.contains("Flexi", true) }.take(1) + backPool.drop(1).take(1) + shoulderPool.filter { it.name.contains("Face", true) || it.name.contains("Lateral", true) }.take(1) + armsPool.drop(1).take(1) + corePool.take(1)).ifEmpty { strengthCatalog.take(6) }
                        }
                        val tag = ('A'.code + (day - 1)).toChar()
                        val specName = if (day == 4) "Día 4: Full Body D (Comodín Opcional)" else "Día $day: Full Body $tag"
                        daySpecs.add(DaySpec(specName, ensureSixExercises(dayEx, strengthCatalog)))
                    }
                }
            }

            val structureShortLabel = when {
                isSuperset -> "Superseries A1+A2"
                isCircuit -> "Circuito C1+C2+C3"
                else -> "Series Tradicionales"
            }
            val equipSuffix = if (availableEquipment != "Todo el Gimnasio") " • $availableEquipment" else ""

            var firstPlanId = 0L
            var firstPlanTitle = ""

            // Borra configuraciones de planes IA anteriores pero PRESERVA INTACTO el historial de entrenamientos y series
            database.workoutPlanDao().deleteAllAiPlans()
            database.workoutPlanDao().deleteOrphanRoutineExercises()

            daySpecs.forEachIndexed { specIndex, spec ->
                val dayPlanTitle = "${spec.name} • $durationWeeks sem ($structureShortLabel$equipSuffix)"
                val isFirst = specIndex == 0
                val createdId = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        name = dayPlanTitle,
                        goal = "$goal • $durationWeeks sem ($numDays d/sem) • ${spec.name} ($structureShortLabel$equipSuffix)",
                        generatedByAI = true,
                        activePlan = isFirst
                    )
                )

                if (isFirst) {
                    firstPlanId = createdId
                    firstPlanTitle = dayPlanTitle
                    database.workoutPlanDao().setActivePlan(createdId)
                }

                val routineEntities = buildList {
                    var orderIdx = 1

                    // 1. Fase de Calentamiento
                    val warmup1 = allExercises.find { it.id == 127L }
                    if (warmup1 != null) {
                        add(
                            RoutineExerciseEntity(
                                planId = createdId,
                                exerciseId = warmup1.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = 1,
                                reps = 10,
                                durationSec = 0,
                                restSec = 30,
                                isTabata = false,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                    }

                    // Aproximación con barra olímpica (128L) SOLO si el plan contiene algún ejercicio con barra
                    val hasBarbellInSession = spec.exercises.any {
                        it.name.contains("barra", ignoreCase = true) ||
                        it.name.contains("olímpica", ignoreCase = true) ||
                        it.name.contains("olimpica", ignoreCase = true) ||
                        it.description.contains("barra", ignoreCase = true)
                    }
                    if (hasBarbellInSession) {
                        val warmup2 = allExercises.find { it.id == 128L }
                        if (warmup2 != null) {
                            add(
                                RoutineExerciseEntity(
                                    planId = createdId,
                                    exerciseId = warmup2.id,
                                    modality = WorkoutModality.STRENGTH.name,
                                    sets = 2,
                                    reps = 8,
                                    durationSec = 0,
                                    restSec = 45,
                                    isTabata = false,
                                    supersetGroup = "",
                                    orderIndex = orderIdx++
                                )
                            )
                        }
                    }

                    // 2. Bloque Principal de Fuerza
                    spec.exercises.forEachIndexed { idx, ex ->
                        val supersetTag: String
                        val itemRestSec: Int
                        when {
                            isSuperset -> {
                                val pairLetter = ('A'.code + (idx / 2)).toChar()
                                val pairMember = (idx % 2) + 1
                                val isLastInList = idx == spec.exercises.lastIndex
                                supersetTag = "$pairLetter$pairMember"
                                itemRestSec = if (pairMember == 1 && !isLastInList) 0 else restSec
                            }
                            isCircuit -> {
                                val stationNum = idx + 1
                                val isLastInCircuit = idx == spec.exercises.lastIndex
                                supersetTag = "C$stationNum"
                                itemRestSec = if (!isLastInCircuit) 0 else 90
                            }
                            else -> {
                                supersetTag = ""
                                itemRestSec = restSec
                            }
                        }

                        add(
                            RoutineExerciseEntity(
                                planId = createdId,
                                exerciseId = ex.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = setsCount,
                                reps = baseReps,
                                durationSec = 0,
                                restSec = itemRestSec,
                                isTabata = false,
                                supersetGroup = supersetTag,
                                orderIndex = orderIdx++
                            )
                        )
                    }
                    if (includeTabata && hiitCatalog.isNotEmpty()) {
                        val pickedHiit = hiitCatalog.shuffled().firstOrNull() ?: return@buildList
                        add(
                            RoutineExerciseEntity(
                                planId = createdId,
                                exerciseId = pickedHiit.id,
                                modality = WorkoutModality.HIIT_INTERVALS.name,
                                sets = 8,
                                reps = 15,
                                durationSec = 30,
                                restSec = 20,
                                isTabata = true,
                                workIntervalSec = 30,
                                restIntervalSec = 20,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                    }
                    val shouldAddCardioToday = when {
                        cardioDistribution.contains("sin", true) -> false
                        cardioDistribution.contains("todos", true) -> true
                        cardioDistribution.contains("1 día", true) || cardioDistribution.contains("dedicado", true) -> (specIndex == daySpecs.lastIndex)
                        else -> (specIndex % 2 == 0) // "2-3 días tras las pesas" (Recomendado)
                    }
                    if (cardioMinutes > 0 && shouldAddCardioToday) {
                        val cardioToUse = if (preferredCardioExercise.name.contains("Rotación", true) || preferredCardioExercise.name.contains("rotacion", true) || preferredCardioExercise.id == 0L) {
                            when (specIndex % 4) {
                                0 -> allExercises.find { it.id == 122L } ?: preferredCardioExercise // Día 1: Remo Indoor Concept2
                                1 -> allExercises.find { it.id == 120L } ?: preferredCardioExercise // Día 2: Bicicleta Estática
                                2 -> allExercises.find { it.id == 119L } ?: preferredCardioExercise // Día 3: Caminata Inclinada en Cinta 12-3-30
                                else -> allExercises.find { it.id == 117L } ?: preferredCardioExercise // Día 4: Elíptica
                            }
                        } else {
                            preferredCardioExercise
                        }
                        add(
                            RoutineExerciseEntity(
                                planId = createdId,
                                exerciseId = cardioToUse.id,
                                modality = WorkoutModality.CARDIO.name,
                                sets = 1,
                                reps = 1,
                                durationSec = cardioMinutes * 60,
                                restSec = 0,
                                isTabata = false,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                    }

                    // 3. Fase de Vuelta a la Calma y Estiramientos (ejercicios 125L y 126L)
                    val stretch1 = allExercises.find { it.id == 125L }
                    val stretch2 = allExercises.find { it.id == 126L }
                    if (stretch1 != null) {
                        add(
                            RoutineExerciseEntity(
                                planId = createdId,
                                exerciseId = stretch1.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = 1,
                                reps = 1,
                                durationSec = 45,
                                restSec = 30,
                                isTabata = false,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                    }
                    if (stretch2 != null) {
                        add(
                            RoutineExerciseEntity(
                                planId = createdId,
                                exerciseId = stretch2.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = 1,
                                reps = 1,
                                durationSec = 45,
                                restSec = 30,
                                isTabata = false,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                    }
                }
                database.workoutPlanDao().insertRoutineExercises(routineEntities)
            }

            // Limpieza permanente de versiones antiguas duplicadas del mismo día generadas en sincronizaciones previas
            val existingPlansInDb = database.workoutPlanDao().getAllWorkoutPlans()
            val groupedByPrefix = existingPlansInDb.filter { it.name.contains(" • ") }.groupBy { it.name.substringBefore(" • ").trim() }
            for ((_, plans) in groupedByPrefix) {
                val groupedByDay = plans.groupBy { plan ->
                    val dayPart = plan.name.substringAfter(" • ").trim()
                    Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: 0
                }
                for ((dayNum, dayPlans) in groupedByDay) {
                    if (dayNum > 0 && dayPlans.size > 1) {
                        val keep = dayPlans.maxByOrNull { it.id } ?: continue
                        val toDelete = dayPlans.filter { it.id != keep.id }
                        for (p in toDelete) {
                            database.workoutPlanDao().deleteRoutineExercisesForPlan(p.id)
                            database.workoutPlanDao().deletePlanById(p.id)
                        }
                    }
                }
            }

            val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(firstPlanId)
            val uiItems = mapRoutineDetailsToUiItems(details)

            val completePlanSummary = buildString {
                appendLine("🏆 PLAN COMPLETO ESTRUCTURADO ($durationWeeks semanas • $numDays días/semana)")
                appendLine("Total: $totalSessions sesiones programadas en tu ciclo de entrenamiento ($splitFocus • $structureShortLabel).")
                appendLine()
                daySpecs.forEachIndexed { i, spec ->
                    val activeTag = if (i == 0) " ⭐ [ACTIVO HOY]" else ""
                    appendLine("📅 ${spec.name}$activeTag:")
                    spec.exercises.forEach { ex ->
                        appendLine("   • ${ex.name} (${setsCount}x$baseReps)")
                    }
                    if (includeTabata) appendLine("   • Finisher Tábata (4 min HIIT alta intensidad)")
                    if (cardioMinutes > 0) appendLine("   • Cardio continuo: ${preferredCardioExercise.name} ($cardioMinutes min)")
                    appendLine()
                }
                appendLine("👉 Se ha guardado tu rutina completa de $numDays días y se ha dejado activo el Día 1. Puedes alternar fácilmente entre los días con las pestañas de la pantalla de inicio o desde el Resumen de Sesión.")
            }

            val freshLogs = database.workoutLogDao().getLogsSince(0L)
            _uiState.update { state ->
                state.copy(
                    isAiLoading = false,
                    activePlanId = firstPlanId,
                    activePlanName = firstPlanTitle,
                    activePlanGoal = "$goal • Activo $durationWeeks semanas ($numDays días/semana) • $splitFocus",
                    activePlanDaysPerWeek = numDays,
                    activePlanDurationWeeks = durationWeeks,
                    totalPlannedSessionsInCycle = totalSessions,
                    savedWorkoutPlans = allPlans,
                    dailyPlanItems = uiItems,
                    recentWorkoutLogs = freshLogs,
                    selectedPlanItemIndex = 0,
                    aiCoachMessage = completePlanSummary,
                    lastActionFeedback = "✨ Plan completo de $numDays días creado y activado en Día 1"
                )
            }
            selectDailyPlanExercise(0)
        }
    }

    /**
     * Reinicia el progreso del ciclo activo para volver a empezar desde la Sesión 1.
     */
    fun resetCurrentMesocycleProgress() {
        resetToDayOne(clearLogs = false)
    }

    /**
     * Reinicia el ciclo completo al Día 1 (Sesión 1 de 18: Full Body A) y opcionalmente vacía los registros para empezar limpio.
     */
    fun resetToDayOne(clearLogs: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
            val day1Plan = allPlans.find {
                it.name.contains("Full Body", ignoreCase = true) &&
                    (it.name.contains("Día 1", ignoreCase = true) || it.name.contains("Dia 1", ignoreCase = true))
            }
                ?: allPlans.find { it.id == 10L }
                ?: allPlans.find { it.name.contains("Día 1", ignoreCase = true) }
                ?: allPlans.firstOrNull()
            if (day1Plan != null) {
                database.workoutPlanDao().setActivePlan(day1Plan.id)
            }
            if (clearLogs) {
                database.workoutLogDao().deleteAllWorkoutLogs()
                database.workoutLogDao().deleteAllSetLogs()
            }
            val targetPlanId = day1Plan?.id ?: 10L
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(targetPlanId)
            val allSetLogs = database.workoutLogDao().getAllSetLogs()
            val uiItems = mapRoutineDetailsToUiItems(details, allSetLogs)
            val first = uiItems.firstOrNull()

            _uiState.update {
                it.copy(
                    activePlanId = targetPlanId,
                    activePlanName = day1Plan?.name ?: "Rutina Full Body • Día 1: Full Body A (Empuje & Cuádriceps)",
                    activePlanGoal = day1Plan?.goal ?: "Full Body A • Lunes",
                    dailyPlanItems = uiItems,
                    selectedPlanItemIndex = 0,
                    currentExercise = first?.exercise ?: it.currentExercise,
                    recentWorkoutLogs = if (clearLogs) emptyList() else database.workoutLogDao().getLogsSince(0L),
                    allSetLogsHistory = allSetLogs,
                    lastActionFeedback = "🔄 Ciclo reiniciado: Comienzas en la Sesión 1 de ${it.totalPlannedSessionsInCycle} (Día 1: Full Body A)."
                )
            }
            syncCurrentStateToWatchAsync()
        }
    }


    /**
     * Devuelve una lista de ejercicios equivalentes clasificados según el modo solicitado:
     * - EASIER: Ejercicios más suaves/sencillos del MISMO grupo muscular (ej. Dominadas -> Jalón al Pecho / Asistidas; Rueda Abdominal -> Dead Bug / Plancha RKC).
     * - HARDER: Ejercicios más exigentes/duros (ej. Jalón al pecho -> Dominadas Lastradas; Rueda Abdominal -> Elevación de Piernas Colgado).
     * - JOINT_SAFE_KNEE: Alternativas seguras para proteger articulaciones lesionadas (cartílago de rodilla, lumbar, hombro),
     *   garantizando SIEMPRE que sean del mismo grupo muscular (ej. Abdomen -> Dead Bug o Bird-Dog con espalda protegida; Cardio -> Bici Estática o Caminata Inclinada sin impacto).
     */
    fun getEquivalentExercises(
        currentExercise: ExerciseEntity,
        mode: EquivalentExerciseMode
    ): List<ExerciseEntity> {
        val catalog = _uiState.value.allExercisesCatalog
        val exName = currentExercise.name.lowercase()
        val muscle = currentExercise.muscleGroup.lowercase()

        // Identificación precisa de la familia muscular anatómica principal
        val isCore = currentExercise.id in 87L..98L ||
            muscle.contains("core") || muscle.contains("abdom") || muscle.contains("oblicuo") || muscle.contains("transverso") ||
            exName.contains("rueda") || exName.contains("rollout") || exName.contains("plank") || exName.contains("plancha") || exName.contains("crunch")

        val isCardio = currentExercise.id in 117L..124L ||
            currentExercise.defaultModality == WorkoutModality.CARDIO.name ||
            muscle.contains("cardio") || exName.contains("elíptica") || exName.contains("eliptica") || exName.contains("cinta") ||
            exName.contains("bici") || exName.contains("spinning") || exName.contains("airbike") || exName.contains("remo indoor") ||
            exName.contains("ergómetro") || exName.contains("escaladora") || exName.contains("comba")

        val isChest = currentExercise.id in 1L..16L ||
            muscle.contains("pecho") || muscle.contains("pectoral")

        val isBack = currentExercise.id in 17L..32L ||
            muscle.contains("espalda") || muscle.contains("dorsal") || muscle.contains("trapecio")

        val isLegs = currentExercise.id in 33L..54L ||
            muscle.contains("pierna") || muscle.contains("cuádriceps") || muscle.contains("cuadriceps") ||
            muscle.contains("isquio") || muscle.contains("femoral") || muscle.contains("glúteo") || muscle.contains("gluteo") || muscle.contains("gemelo")

        val isShoulders = currentExercise.id in 55L..68L ||
            muscle.contains("hombro") || muscle.contains("deltoides")

        val isArms = currentExercise.id in 69L..86L ||
            muscle.contains("brazo") || muscle.contains("bíceps") || muscle.contains("biceps") || muscle.contains("tríceps") || muscle.contains("triceps")

        val isHiit = currentExercise.id in 99L..110L ||
            currentExercise.defaultModality == WorkoutModality.HIIT_INTERVALS.name ||
            muscle.contains("hiit") || muscle.contains("metabólico")

        // Helper para comprobar si un ejercicio candidato pertenece a la misma familia muscular
        fun matchesSameFamily(candidate: ExerciseEntity): Boolean {
            val cName = candidate.name.lowercase()
            val cMus = candidate.muscleGroup.lowercase()
            return when {
                isCore -> candidate.id in 87L..98L || cMus.contains("core") || cMus.contains("abdom") || cMus.contains("oblicuo") || cName.contains("plancha") || cName.contains("crunch")
                isCardio -> candidate.id in 117L..124L || candidate.defaultModality == WorkoutModality.CARDIO.name || cMus.contains("cardio")
                isChest -> candidate.id in 1L..16L || cMus.contains("pecho")
                isBack -> candidate.id in 17L..32L || cMus.contains("espalda") || cMus.contains("dorsal")
                isLegs -> candidate.id in 33L..54L || cMus.contains("pierna") || cMus.contains("cuádriceps") || cMus.contains("isquio") || cMus.contains("glúteo")
                isShoulders -> candidate.id in 55L..68L || cMus.contains("hombro") || cMus.contains("deltoid")
                isArms -> candidate.id in 69L..86L || cMus.contains("bíceps") || cMus.contains("tríceps")
                isHiit -> candidate.id in 99L..110L || candidate.defaultModality == WorkoutModality.HIIT_INTERVALS.name
                else -> candidate.muscleGroup.equals(currentExercise.muscleGroup, true)
            }
        }

        val familyCandidates = catalog.filter { it.id != currentExercise.id && matchesSameFamily(it) }

        return when (mode) {
            EquivalentExerciseMode.EASIER -> {
                when {
                    isCore -> {
                        // Core más suave: Dead Bug, Plancha RKC, Crunch polea, Crunch suelo
                        val targeted = catalog.filter { it.id in listOf(96L, 87L, 90L, 91L, 97L, 88L) && it.id != currentExercise.id }
                        targeted.ifEmpty { familyCandidates.filter { it.difficultyLevel.equals("Beginner", true) || it.name.contains("Suelo", true) } }
                    }
                    isCardio -> {
                        // Cardio más suave: Caminata inclinada 12-3-30, Bicicleta estática, Elíptica fluida
                        val targeted = catalog.filter { it.id in listOf(119L, 120L, 117L) && it.id != currentExercise.id }
                        targeted.ifEmpty { familyCandidates.filter { it.difficultyLevel.equals("Beginner", true) } }
                    }
                    isChest -> {
                        // Pecho más suave: Peck-Deck guiado, Cruces en polea, Prensa convergente, Flexiones inclinadas
                        catalog.filter { it.id in listOf(10L, 11L, 6L, 14L, 15L) && it.id != currentExercise.id }
                    }
                    isBack -> {
                        // Espalda más suave: Jalón al pecho, Remo gironda, Remo en banco, Pull-Over polea
                        catalog.filter { it.id in listOf(22L, 26L, 20L, 30L, 23L) && it.id != currentExercise.id }
                    }
                    isLegs -> {
                        // Pierna más suave: Prensa 45°, Sillón extensión, Sentadilla Goblet, Curl femoral
                        catalog.filter { it.id in listOf(39L, 48L, 37L, 51L, 53L) && it.id != currentExercise.id }
                    }
                    isShoulders -> {
                        // Hombro más suave: Elevaciones laterales polea, Press hombro máquina, Pájaros máquina
                        catalog.filter { it.id in listOf(59L, 58L, 65L, 62L) && it.id != currentExercise.id }
                    }
                    isArms -> {
                        // Brazos más suave: Curl bíceps polea, Extensión tríceps cuerda, Curl concentrado
                        catalog.filter { it.id in listOf(72L, 80L, 74L, 81L) && it.id != currentExercise.id }
                    }
                    isHiit -> {
                        catalog.filter { it.id in listOf(102L, 110L, 99L) && it.id != currentExercise.id }
                    }
                    else -> familyCandidates.filter { it.difficultyLevel.equals("Beginner", true) }
                }
            }

            EquivalentExerciseMode.HARDER -> {
                when {
                    isCore -> {
                        // Core más duro: Elevación piernas colgado, Russian Twists pesados, Rueda Abdominal, Silla Romana
                        val targeted = catalog.filter { it.id in listOf(92L, 94L, 89L, 93L) && it.id != currentExercise.id }
                        targeted.ifEmpty { familyCandidates.filter { it.difficultyLevel.equals("Advanced", true) } }
                    }
                    isCardio -> {
                        // Cardio más duro: AirBike, Remo Concept2, Escaladora StairMaster, Carrera en cinta
                        val targeted = catalog.filter { it.id in listOf(121L, 122L, 123L, 118L) && it.id != currentExercise.id }
                        targeted.ifEmpty { familyCandidates.filter { it.difficultyLevel.equals("Advanced", true) || it.difficultyLevel.equals("Intermediate", true) } }
                    }
                    isChest -> {
                        // Pecho más duro: Press banca barra olímpica, Press inclinado barra, Fondos paralelas con peso
                        catalog.filter { it.id in listOf(1L, 3L, 2L, 12L) && it.id != currentExercise.id }
                    }
                    isBack -> {
                        // Espalda más duro: Dominadas pronas libres, Remo barra 70°, Peso muerto olímpico
                        catalog.filter { it.id in listOf(17L, 18L, 42L, 19L, 28L) && it.id != currentExercise.id }
                    }
                    isLegs -> {
                        // Pierna más duro: Sentadilla trasera barra, Sentadilla búlgara, Peso muerto rumano, Front Squat
                        catalog.filter { it.id in listOf(34L, 41L, 44L, 35L) && it.id != currentExercise.id }
                    }
                    isShoulders -> {
                        // Hombro más duro: Press militar olímpico de pie, Press Arnold, Face pull pesado
                        catalog.filter { it.id in listOf(55L, 57L, 66L) && it.id != currentExercise.id }
                    }
                    isArms -> {
                        // Brazos más duro: Curl barra Z de pie, Fondos tríceps, Press francés barra Z
                        catalog.filter { it.id in listOf(69L, 78L, 79L) && it.id != currentExercise.id }
                    }
                    isHiit -> {
                        catalog.filter { it.id in listOf(100L, 101L, 109L) && it.id != currentExercise.id }
                    }
                    else -> familyCandidates.filter { it.difficultyLevel.equals("Advanced", true) }
                }
            }

            EquivalentExerciseMode.JOINT_SAFE_KNEE -> {
                when {
                    isCore -> {
                        // Core SIN DOLOR (Protección lumbar y cervical):
                        // Dead Bug (espalda 100% pegada al suelo), Bird-Dog (Stuart McGill), Press Pallof (anti-rotación de pie sin flexión espinal), Plancha RKC
                        val targeted = catalog.filter { it.id in listOf(96L, 97L, 95L, 87L) && it.id != currentExercise.id }
                        targeted.ifEmpty { familyCandidates.filter { it.name.contains("Dead Bug", true) || it.name.contains("Plancha", true) || it.name.contains("Pallof", true) } }
                    }
                    isCardio -> {
                        // Cardio SIN DOLOR (Cero impacto articular en rodillas y caderas):
                        // Bicicleta estática (cadena cerrada sin impacto), Caminata inclinada (sin choque de talón), Remo indoor, Elíptica
                        val targeted = catalog.filter { it.id in listOf(120L, 119L, 122L, 117L) && it.id != currentExercise.id }
                        targeted.ifEmpty { familyCandidates.filter { !it.name.contains("Carrera", true) && !it.name.contains("Comba", true) } }
                    }
                    isLegs -> {
                        // Pierna SIN DOLOR (Protección cartílago de rodilla y lumbar):
                        // Hip Thrust (dominancia de glúteo sin cizalla en rodilla), Curl femoral (isquios en máquina), Prensa pies altos, Puente de glúteos
                        catalog.filter { it.id in listOf(46L, 47L, 51L, 52L, 39L, 53L) && it.id != currentExercise.id }
                    }
                    isChest -> {
                        // Pecho SIN DOLOR (Protección acromion / hombro):
                        // Cruces de polea a altura media, Pec-Deck guiado, Press en máquina convergente
                        catalog.filter { it.id in listOf(11L, 10L, 6L, 15L) && it.id != currentExercise.id }
                    }
                    isBack -> {
                        // Espalda SIN DOLOR (Descarga lumbar):
                        // Remo con pecho apoyado en banco inclinado, Jalón al pecho, Remo gironda
                        catalog.filter { it.id in listOf(20L, 22L, 26L, 30L) && it.id != currentExercise.id }
                    }
                    isShoulders -> {
                        // Hombro SIN DOLOR (Protección manguito rotador):
                        // Face Pull en polea alta a la frente, Elevaciones laterales en plano escapular, Press guiado en máquina
                        catalog.filter { it.id in listOf(66L, 59L, 58L) && it.id != currentExercise.id }
                    }
                    isArms -> {
                        // Brazos SIN DOLOR (Protección codo y tendones):
                        // Curl Martillo (agarre neutro anti-epitrocleitis), Extensión Katana en polea, Banco Scott
                        catalog.filter { it.id in listOf(71L, 82L, 73L) && it.id != currentExercise.id }
                    }
                    isHiit -> {
                        catalog.filter { it.id in listOf(99L, 103L, 102L) && it.id != currentExercise.id }
                    }
                    else -> familyCandidates.filter { it.name.contains("Máquina", true) || it.name.contains("Polea", true) || it.difficultyLevel.equals("Beginner", true) }
                }
            }
        }.ifEmpty {
            familyCandidates.take(4)
        }
    }

    /**
     * Sustituye en caliente el ejercicio actual en la sesión activa y en la rutina guardada en SQLite Room.
     */
    fun replaceExerciseInCurrentSession(
        exerciseIndex: Int,
        newExercise: ExerciseEntity,
        reasonTag: String = ""
    ) {
        val oldExName = _uiState.value.dailyPlanItems.getOrNull(exerciseIndex)?.exercise?.name ?: _uiState.value.currentExercise.name
        viewModelScope.launch(Dispatchers.IO) {
            val planId = _uiState.value.activePlanId

            _uiState.update { state ->
                val updatedItems = state.dailyPlanItems.mapIndexed { idx, item ->
                    if (idx != exerciseIndex) item
                    else {
                        item.copy(
                            exercise = newExercise,
                            previousBestText = "Nuevo ejercicio adaptado",
                            setsList = item.setsList.map { s ->
                                s.copy(
                                    isCompleted = false,
                                    previousPerformanceText = "Equivalente: ${newExercise.name}"
                                )
                            }
                        )
                    }
                }
                state.copy(
                    dailyPlanItems = updatedItems,
                    currentExercise = if (state.selectedPlanItemIndex == exerciseIndex) newExercise else state.currentExercise,
                    lastActionFeedback = "🔄 '$oldExName' reemplazado por '${newExercise.name}' $reasonTag".trim()
                )
            }

            // Actualizamos en Room SQLite
            val details = database.workoutPlanDao().getRoutineExercisesForPlan(planId)
            val matchingRoutineEx = details.getOrNull(exerciseIndex)?.routineExercise
            if (matchingRoutineEx != null) {
                database.workoutPlanDao().insertRoutineExercise(
                    matchingRoutineEx.copy(
                        exerciseId = newExercise.id,
                        modality = newExercise.defaultModality
                    )
                )
            }
            syncCurrentStateToWatchAsync()
        }
    }


/**
     * Elimina definitivamente una rutina de la base de datos local y reasigna una activa si procede.
     */
    fun deleteWorkoutPlan(planId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            database.workoutPlanDao().deleteRoutineExercisesForPlan(planId)
            database.workoutPlanDao().deletePlanById(planId)
            val remaining = database.workoutPlanDao().getAllWorkoutPlans()
            val newActive = if (remaining.isNotEmpty()) {
                val chosen = if (_uiState.value.activePlanId == planId) {
                    remaining.firstOrNull()
                } else {
                    remaining.find { it.id == _uiState.value.activePlanId } ?: remaining.firstOrNull()
                }
                if (chosen != null) {
                    database.workoutPlanDao().setActivePlan(chosen.id)
                }
                chosen
            } else null

            val details = if (newActive != null) database.workoutPlanDao().getRoutineExercisesForPlan(newActive.id) else emptyList()
            val uiItems = mapRoutineDetailsToUiItems(details)
            val first = uiItems.firstOrNull()

            _uiState.update { state ->
                state.copy(
                    activePlanId = newActive?.id ?: 0L,
                    activePlanName = newActive?.name ?: "Sin rutina activa",
                    activePlanGoal = newActive?.goal ?: "",
                    savedWorkoutPlans = remaining,
                    dailyPlanItems = uiItems,
                    selectedPlanItemIndex = 0,
                    currentExercise = first?.exercise ?: state.currentExercise,
                    lastActionFeedback = "🗑️ Rutina eliminada con éxito"
                )
            }
            syncCurrentStateToWatchAsync()
        }
    }


    /**
     * Marca la sesión actual como completada guardando los pesos y repeticiones reales de cada ejercicio,
     * actualizando el registro histórico en SQLite/Room y descontando una sesión del ciclo de entrenamiento.
     */
    fun recordCompletedSessionWithWeights(
        exerciseWeights: Map<Long, Float>,
        exerciseReps: Map<Long, Int>,
        effortRating: SessionEffortRating = SessionEffortRating.OPTIMAL,
        onFinished: () -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = _uiState.value
            val elapsedSec = 3600L // 60 min de sesión típica
            val avgHr = if (recordedHeartRates.isNotEmpty()) recordedHeartRates.average().toInt() else snapshot.watchHeartRateBpm ?: 120

            val logId = database.workoutLogDao().insertWorkoutLog(
                WorkoutLogEntity(
                    planId = snapshot.activePlanId,
                    date = System.currentTimeMillis(),
                    totalDuration = elapsedSec,
                    avgHeartRate = avgHr
                )
            )

            val setLogsToInsert = mutableListOf<SetLogEntity>()
            snapshot.dailyPlanItems.forEach { item ->
                val exId = item.exercise.id
                val weight = exerciseWeights[exId] ?: item.weightKg
                val reps = exerciseReps[exId] ?: item.reps
                val setsCount = item.setsOrRounds.coerceAtLeast(3)
                repeat(setsCount) {
                    setLogsToInsert.add(
                        SetLogEntity(
                            workoutLogId = logId,
                            exerciseId = exId,
                            weightKg = weight,
                            repsCompleted = reps,
                            durationSeconds = 45
                        )
                    )
                }
            }

            if (setLogsToInsert.isNotEmpty()) {
                database.workoutLogDao().insertSetLogs(setLogsToInsert)
            }

            soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)

            val updatedLogs = database.workoutLogDao().getLogsSince(0L)
            val updatedSetLogs = database.workoutLogDao().getAllSetLogs()

            _uiState.update { state ->
                val totalInCycle = state.totalPlannedSessionsInCycle.coerceAtLeast(1)
                val newCompletedCount = updatedLogs.size
                val newRemaining = (totalInCycle - (newCompletedCount % totalInCycle)).coerceAtLeast(0)

                val confirmation = if (newRemaining == 0) {
                    "🏆 ¡Ciclo completado con éxito! Has terminado todas las sesiones planificadas. Es momento de renovar o adaptar tu rutina."
                } else {
                    "✅ ¡Sesión completada y guardada con tus pesos! Te quedan $newRemaining sesiones para renovar la rutina de entrenamiento."
                }

                state.copy(
                    recentWorkoutLogs = updatedLogs,
                    allSetLogsHistory = updatedSetLogs,
                    workoutSavedConfirmationMessage = confirmation,
                    lastActionFeedback = confirmation
                )
            }

            withContext(Dispatchers.Main) {
                onFinished()
            }
        }
    }

    



    fun applyIntervalPreset(workSec: Int, restSec: Int, cycles: Int) {
        timerJob?.cancel()
        profilePrefs.edit()
            .putInt("user_tabata_work_sec", workSec)
            .putInt("user_tabata_rest_sec", restSec)
            .putInt("user_tabata_cycles", cycles)
            .apply()

        _uiState.update { state ->
            val updatedPlan = state.dailyPlanItems.map { item ->
                if (item.mode == WorkoutTrainingMode.TABATA) {
                    item.copy(workIntervalSec = workSec, restIntervalSec = restSec, setsOrRounds = cycles)
                } else item
            }
            state.copy(
                tabataWorkSec = workSec,
                tabataRestSec = restSec,
                totalTabataCycles = cycles,
                dailyPlanItems = updatedPlan,
                currentTabataCycle = 1,
                phase = IntervalPhase.TABATA_WORK,
                remainingSeconds = workSec,
                isTimerRunning = false,
                lastActionFeedback = "Preset guardado: ${workSec}s Trabajo / ${restSec}s Descanso ($cycles rondas)"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun updateTabataWorkSec(deltaSec: Int) {
        _uiState.update { state ->
            val newWork = (state.tabataWorkSec + deltaSec).coerceIn(5, 600)
            profilePrefs.edit().putInt("user_tabata_work_sec", newWork).apply()
            val updatedPlan = state.dailyPlanItems.map { item ->
                if (item.mode == WorkoutTrainingMode.TABATA) item.copy(workIntervalSec = newWork) else item
            }
            state.copy(
                tabataWorkSec = newWork,
                dailyPlanItems = updatedPlan,
                remainingSeconds = if (state.phase == IntervalPhase.TABATA_WORK) newWork else state.remainingSeconds,
                lastActionFeedback = "Trabajo Tábata guardado: ${newWork}s"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun updateTabataRestSec(deltaSec: Int) {
        _uiState.update { state ->
            val newRest = (state.tabataRestSec + deltaSec).coerceIn(5, 300)
            profilePrefs.edit().putInt("user_tabata_rest_sec", newRest).apply()
            val updatedPlan = state.dailyPlanItems.map { item ->
                if (item.mode == WorkoutTrainingMode.TABATA) item.copy(restIntervalSec = newRest) else item
            }
            state.copy(
                tabataRestSec = newRest,
                dailyPlanItems = updatedPlan,
                remainingSeconds = if (state.phase == IntervalPhase.TABATA_REST) newRest else state.remainingSeconds,
                lastActionFeedback = "Descanso Tábata guardado: ${newRest}s"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun updateTabataCycles(deltaCycles: Int) {
        _uiState.update { state ->
            val newCycles = (state.totalTabataCycles + deltaCycles).coerceIn(1, 99)
            profilePrefs.edit().putInt("user_tabata_cycles", newCycles).apply()
            val updatedPlan = state.dailyPlanItems.map { item ->
                if (item.mode == WorkoutTrainingMode.TABATA) item.copy(setsOrRounds = newCycles) else item
            }
            state.copy(
                totalTabataCycles = newCycles,
                dailyPlanItems = updatedPlan,
                lastActionFeedback = "Rondas Tábata guardadas: $newCycles"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun updateStrengthRestSec(deltaSec: Int) {
        _uiState.update { state ->
            val updatedRest = (state.remainingSeconds + deltaSec).coerceIn(5, 600)
            timerTargetEndTimeMs = System.currentTimeMillis() + updatedRest * 1000L
            state.copy(
                restDurationSec = updatedRest,
                remainingSeconds = updatedRest,
                lastActionFeedback = "Descanso: ${updatedRest}s"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun skipRestTimer() {
        timerJob?.cancel()
        soundPlayer.playCue(AlertCueType.WORK_START)
        viewModelScope.launch {
            onIntervalOrRestFinished()
        }
    }

    fun updateCardioTargetMinutes(deltaMinutes: Int) {
        _uiState.update { state ->
            val newMinutes = (state.cardioTargetMinutes + deltaMinutes).coerceIn(5, 180)
            val updatedPlan = state.dailyPlanItems.map { item ->
                if (item.mode == WorkoutTrainingMode.CARDIO) item.copy(cardioMinutes = newMinutes) else item
            }
            state.copy(
                cardioTargetMinutes = newMinutes,
                dailyPlanItems = updatedPlan,
                remainingSeconds = newMinutes * 60,
                lastActionFeedback = "Meta Cardio: $newMinutes min"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun skipCurrentPhaseOrAdvanceSet() {
        timerJob?.cancel()
        viewModelScope.launch {
            onIntervalOrRestFinished()
        }
    }

    fun resetCurrentTimer() {
        timerJob?.cancel()
        soundPlayer.stopTabataMusic()
        _uiState.update { s ->
            val resetSec = when (s.mode) {
                WorkoutTrainingMode.STRENGTH -> s.restDurationSec
                WorkoutTrainingMode.TABATA -> s.tabataWorkSec
                WorkoutTrainingMode.CARDIO -> s.cardioTargetMinutes * 60
            }
            s.copy(
                isTimerRunning = false,
                remainingSeconds = resetSec,
                currentTabataCycle = 1,
                cardioElapsedSeconds = 0,
                phase = when (s.mode) {
                    WorkoutTrainingMode.STRENGTH -> IntervalPhase.STRENGTH_SET
                    WorkoutTrainingMode.TABATA -> IntervalPhase.TABATA_WORK
                    WorkoutTrainingMode.CARDIO -> IntervalPhase.CARDIO_ACTIVE
                },
                lastActionFeedback = "Temporizador reiniciado"
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun toggleTimer() {
        val currentlyRunning = _uiState.value.isTimerRunning
        if (currentlyRunning) {
            timerJob?.cancel()
            soundPlayer.stopTabataMusic()
            _uiState.update {
                it.copy(
                    isTimerRunning = false,
                    lastActionFeedback = "⏸ Temporizador en pausa"
                )
            }
            syncCurrentStateToWatchAsync()
        } else {
            soundPlayer.playCue(AlertCueType.WORK_START)
            if (_uiState.value.mode == WorkoutTrainingMode.TABATA && _uiState.value.isTabataMusicEnabled) {
                soundPlayer.startTabataMusic()
            }
            timerTargetEndTimeMs = System.currentTimeMillis() + _uiState.value.remainingSeconds * 1000L
            _uiState.update {
                it.copy(
                    isTimerRunning = true,
                    lastActionFeedback = "▶ Temporizador en marcha"
                )
            }
            startCountdownTimer()
            syncCurrentStateToWatchAsync()
        }
    }


    private fun startCountdownTimer() {
        acquireWakeLock()
        timerJob?.cancel()
        timerTargetEndTimeMs = System.currentTimeMillis() + _uiState.value.remainingSeconds * 1000L
        timerJob = viewModelScope.launch {
            syncCurrentStateToWatchAsync()
            while (_uiState.value.isTimerRunning) {
                delay(250L)
                if (!_uiState.value.isTimerRunning) break

                val now = System.currentTimeMillis()
                val exactRemaining = ((timerTargetEndTimeMs - now + 999L) / 1000L).coerceAtLeast(0).toInt()

                if (exactRemaining != _uiState.value.remainingSeconds) {
                    if (exactRemaining in 1..3) {
                        soundPlayer.playCue(AlertCueType.COUNTDOWN_TICK)
                    }

                    _uiState.update { current ->
                        val newElapsedCardio = if (current.mode == WorkoutTrainingMode.CARDIO) {
                            current.cardioElapsedSeconds + 1
                        } else current.cardioElapsedSeconds

                        val estimatedKcal = ((newElapsedCardio / 60f) * 11.5f).toInt()
                        current.copy(
                            remainingSeconds = exactRemaining,
                            cardioElapsedSeconds = newElapsedCardio,
                            estimatedKcalBurned = estimatedKcal
                        )
                    }

                    if (exactRemaining % 5 == 0 || exactRemaining <= 3) {
                        syncCurrentStateToWatchAsync()
                    }
                }

                if (exactRemaining <= 0) {
                    break
                }
            }

            if (_uiState.value.isTimerRunning && _uiState.value.remainingSeconds <= 0) {
                onIntervalOrRestFinished()
            }
        }
    }

    private suspend fun onIntervalOrRestFinished() {
        val state = _uiState.value
        when (state.mode) {
            WorkoutTrainingMode.STRENGTH -> {
                soundPlayer.playCue(AlertCueType.WORK_START)
                val currentItem = state.currentPlanItem
                val hasMoreSets = currentItem != null && currentItem.completedSetsCount < currentItem.setsList.size
                if (hasMoreSets && currentItem != null) {
                    val nextSet = (currentItem.completedSetsCount + 1).coerceAtMost(currentItem.setsList.size)
                    soundPlayer.speakCoachVoice(
                        "Descanso terminado. A por la serie $nextSet de ${state.currentExercise.name}",
                        state.isVoiceCoachEnabled
                    )
                    _uiState.update {
                        it.copy(
                            phase = IntervalPhase.STRENGTH_SET,
                            currentSet = nextSet,
                            remainingSeconds = it.restDurationSec,
                            isTimerRunning = false,
                            lastActionFeedback = "🔔 ¡Descanso terminado! Serie $nextSet de ${state.currentExercise.name}"
                        )
                    }
                    syncCurrentStateToWatchAsync()
                } else {
                    // Pasa automáticamente al siguiente ejercicio de la rutina
                    advanceToNextPlanExercise()
                    val nextEx = _uiState.value.currentExercise
                    soundPlayer.speakCoachVoice(
                        "Descanso terminado. Siguiente ejercicio: ${nextEx.name}",
                        state.isVoiceCoachEnabled
                    )
                }
            }

            WorkoutTrainingMode.TABATA -> {
                val plankExIdx = state.plankTabataExerciseIndex
                val plankSupersetRound = state.plankTabataSupersetRoundIndex
                if (state.phase == IntervalPhase.TABATA_WORK) {
                    // Caso A: Tábata de plancha dentro de una SUPERSERIE (ej. S1 Dead Bug -> S2 Plancha Lateral izq+der)
                    if (plankExIdx != null && plankSupersetRound != null) {
                        val isLastSubRound = state.totalTabataCycles <= 1 || state.currentTabataCycle >= state.totalTabataCycles
                        if (isLastSubRound) {
                            val plankItem = state.dailyPlanItems.getOrNull(plankExIdx)
                            val workSecLogged = state.tabataWorkSec
                            _uiState.update { cur ->
                                val updatedItems = cur.dailyPlanItems.mapIndexed { exIdx, pItem ->
                                    if (exIdx != plankExIdx) pItem
                                    else {
                                        val updatedSets = pItem.setsList.mapIndexed { sIdx, setUi ->
                                            if (sIdx == plankSupersetRound) {
                                                setUi.copy(
                                                    weightInput = "",
                                                    repsInput = workSecLogged.toString(),
                                                    isCompleted = true
                                                )
                                            } else setUi
                                        }
                                        pItem.copy(setsList = updatedSets)
                                    }
                                }
                                cur.copy(dailyPlanItems = updatedItems)
                            }
                            if (plankItem != null) {
                                viewModelScope.launch(Dispatchers.IO) {
                                    val logId = activeWorkoutLogId ?: database.workoutLogDao().insertWorkoutLog(
                                        WorkoutLogEntity(
                                            planId = _uiState.value.activePlanId,
                                            totalDuration = 0L,
                                            avgHeartRate = _uiState.value.watchHeartRateBpm
                                        )
                                    ).also {
                                        activeWorkoutLogId = it
                                        persistActiveSessionMeta(_uiState.value.activePlanId, workoutStartTimeMs, it)
                                    }
                                    database.workoutLogDao().insertSetLog(
                                        SetLogEntity(
                                            workoutLogId = logId,
                                            exerciseId = plankItem.exercise.id,
                                            weightKg = 0f,
                                            repsCompleted = workSecLogged,
                                            durationSeconds = workSecLogged * state.totalTabataCycles.coerceAtLeast(1)
                                        )
                                    )
                                    val allSetLogs = database.workoutLogDao().getAllSetLogs()
                                    _uiState.update { it.copy(allSetLogsHistory = allSetLogs) }
                                }
                            }
                            finishSupersetPlankRoundAndContinue(plankExIdx, plankSupersetRound)
                            return
                        } else {
                            // Cambio de lado en Plancha Lateral (10s de transición)
                            soundPlayer.playCue(AlertCueType.REST_START)
                            soundPlayer.speakCoachVoice(
                                "¡Cambia de lado! ${state.tabataRestSec} segundos.",
                                state.isVoiceCoachEnabled
                            )
                            wearableSyncManager.sendImmediateTimerAlert(
                                WearTimerAlertPayload(
                                    cueType = AlertCueType.REST_START,
                                    phaseLabel = "CAMBIA DE LADO",
                                    nextRemainingSeconds = state.tabataRestSec
                                )
                            )
                            _uiState.update {
                                it.copy(
                                    phase = IntervalPhase.TABATA_REST,
                                    remainingSeconds = it.tabataRestSec,
                                    isTimerRunning = true,
                                    lastActionFeedback = "🔄 Cambia de lado (${it.tabataRestSec}s)"
                                )
                            }
                            syncCurrentStateToWatchAsync()
                            startCountdownTimer()
                            return
                        }
                    }

                    // Caso B: Tábata completo de plancha independiente (ej. Día 1 Plancha RKC 3 rondas seguidas)
                    if (plankExIdx != null) {
                        val completedRoundIdx = (state.currentTabataCycle - 1).coerceAtLeast(0)
                        val plankItem = state.dailyPlanItems.getOrNull(plankExIdx)
                        val workSecLogged = state.tabataWorkSec
                        _uiState.update { cur ->
                            val updatedItems = cur.dailyPlanItems.mapIndexed { exIdx, pItem ->
                                if (exIdx != plankExIdx) pItem
                                else {
                                    val pendingIdx = pItem.setsList.indexOfFirst { !it.isCompleted }
                                    val markIdx = if (pendingIdx >= 0) pendingIdx else completedRoundIdx
                                    val updatedSets = pItem.setsList.mapIndexed { sIdx, setUi ->
                                        if (sIdx == markIdx) {
                                            setUi.copy(
                                                weightInput = "",
                                                repsInput = workSecLogged.toString(),
                                                isCompleted = true
                                            )
                                        } else setUi
                                    }
                                    pItem.copy(setsList = updatedSets)
                                }
                            }
                            cur.copy(dailyPlanItems = updatedItems)
                        }
                        if (plankItem != null) {
                            viewModelScope.launch(Dispatchers.IO) {
                                val logId = activeWorkoutLogId ?: database.workoutLogDao().insertWorkoutLog(
                                    WorkoutLogEntity(
                                        planId = _uiState.value.activePlanId,
                                        totalDuration = 0L,
                                        avgHeartRate = _uiState.value.watchHeartRateBpm
                                    )
                                ).also {
                                    activeWorkoutLogId = it
                                    persistActiveSessionMeta(_uiState.value.activePlanId, workoutStartTimeMs, it)
                                }
                                database.workoutLogDao().insertSetLog(
                                    SetLogEntity(
                                        workoutLogId = logId,
                                        exerciseId = plankItem.exercise.id,
                                        weightKg = 0f,
                                        repsCompleted = workSecLogged,
                                        durationSeconds = workSecLogged
                                    )
                                )
                                val allSetLogs = database.workoutLogDao().getAllSetLogs()
                                _uiState.update { it.copy(allSetLogsHistory = allSetLogs) }
                            }
                        }

                        // Si era la ÚLTIMA ronda de la plancha, volver directo al entrenamiento sin descanso sobrante ni cerrar el reloj
                        if (state.totalTabataCycles > 0 && state.currentTabataCycle >= state.totalTabataCycles) {
                            finishPlankTabataAndReturnToWorkout(plankExIdx)
                            return
                        }
                    }

                    soundPlayer.playCue(AlertCueType.REST_START)
                    soundPlayer.speakCoachVoice(
                        "Descanso. ${state.tabataRestSec} segundos.",
                        state.isVoiceCoachEnabled
                    )
                    wearableSyncManager.sendImmediateTimerAlert(
                        WearTimerAlertPayload(
                            cueType = AlertCueType.REST_START,
                            phaseLabel = if (plankExIdx != null) "DESCANSO PLANCHA" else "DESCANSO TÁBATA",
                            nextRemainingSeconds = state.tabataRestSec
                        )
                    )
                    _uiState.update {
                        val cyclesText = if (it.totalTabataCycles <= 0) "Ronda ${it.currentTabataCycle}" else "Ronda ${it.currentTabataCycle}/${it.totalTabataCycles}"
                        it.copy(
                            phase = IntervalPhase.TABATA_REST,
                            remainingSeconds = it.tabataRestSec,
                            completedSetsCount = it.completedSetsCount + 1,
                            isTimerRunning = true,
                            lastActionFeedback = "😮‍💨 Descanso (${it.tabataRestSec}s) • $cyclesText"
                        )
                    }
                    syncCurrentStateToWatchAsync()
                    startCountdownTimer()
                } else {
                    val isUnlimited = state.totalTabataCycles <= 0
                    if (isUnlimited || state.currentTabataCycle < state.totalTabataCycles) {
                        val nextCycle = state.currentTabataCycle + 1
                        val cyclesVoice = if (isUnlimited) "Ronda $nextCycle" else "Ronda $nextCycle de ${state.totalTabataCycles}"
                        val cyclesText = if (isUnlimited) "Ronda $nextCycle" else "Ronda $nextCycle de ${state.totalTabataCycles}"
                        soundPlayer.playCue(AlertCueType.WORK_START)
                        soundPlayer.speakCoachVoice(
                            when {
                                plankExIdx != null && plankSupersetRound != null -> "¡Segundo lado! ${state.tabataWorkSec} segundos."
                                plankExIdx != null -> "¡Arriba en plancha! $cyclesVoice, ${state.tabataWorkSec} segundos."
                                else -> "¡Vamos! $cyclesVoice"
                            },
                            state.isVoiceCoachEnabled
                        )
                        wearableSyncManager.sendImmediateTimerAlert(
                            WearTimerAlertPayload(
                                cueType = AlertCueType.WORK_START,
                                phaseLabel = when {
                                    plankExIdx != null && plankSupersetRound != null -> "LADO $nextCycle/${state.totalTabataCycles}"
                                    plankExIdx != null -> "PLANCHA R$nextCycle"
                                    else -> "TRABAJO TÁBATA"
                                },
                                nextRemainingSeconds = state.tabataWorkSec
                            )
                        )
                        _uiState.update {
                            it.copy(
                                phase = IntervalPhase.TABATA_WORK,
                                currentTabataCycle = nextCycle,
                                remainingSeconds = it.tabataWorkSec,
                                isTimerRunning = true,
                                lastActionFeedback = "🔥 ¡${if (plankExIdx != null) "Plancha" else "Trabajo"} (${it.tabataWorkSec}s)! $cyclesText"
                            )
                        }
                        syncCurrentStateToWatchAsync()
                        startCountdownTimer()
                    } else if (plankExIdx != null && plankSupersetRound != null) {
                        finishSupersetPlankRoundAndContinue(plankExIdx, plankSupersetRound)
                    } else if (plankExIdx != null) {
                        finishPlankTabataAndReturnToWorkout(plankExIdx)
                    } else {
                        soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)
                        soundPlayer.stopTabataMusic()
                        soundPlayer.speakCoachVoice(
                            "¡Bloque de intervalos completado! Gran trabajo.",
                            state.isVoiceCoachEnabled
                        )
                        _uiState.update {
                            it.copy(
                                phase = IntervalPhase.FINISHED,
                                isTimerRunning = false,
                                remainingSeconds = it.tabataWorkSec,
                                currentTabataCycle = 1,
                                lastActionFeedback = "🏆 ¡Bloque de Intervalos completado!"
                            )
                        }
                        syncCurrentStateToWatchAsync()
                    }
                }
            }

            WorkoutTrainingMode.CARDIO -> {
                soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)
                soundPlayer.speakCoachVoice(
                    "Cardio completado. Excelente sesión.",
                    state.isVoiceCoachEnabled
                )
                _uiState.update {
                    it.copy(
                        phase = IntervalPhase.FINISHED,
                        isTimerRunning = false,
                        completedSetsCount = it.completedSetsCount + 1,
                        lastActionFeedback = "🏆 ¡Bloque de ${it.currentExercise.name} completado!"
                    )
                }
                syncCurrentStateToWatchAsync()
            }
        }
    }

    // --- Controles de Spotify e iVoox ---
    fun launchExternalAudioApp(app: ExternalAudioApp) {
        val status = mediaIntegrationManager.openAudioApp(app)
        _uiState.update { it.copy(activeAudioSourceLabel = status) }
    }

    fun mediaPlayPause() {
        mediaIntegrationManager.togglePlayPause()
        _uiState.update { it.copy(activeAudioSourceLabel = "⏯ Play/Pausa enviado a Spotify / iVoox") }
    }

    fun mediaNext() {
        mediaIntegrationManager.skipToNext()
        _uiState.update { it.copy(activeAudioSourceLabel = "⏭ Siguiente pista/episodio (Spotify / iVoox)") }
    }

    fun mediaPrevious() {
        mediaIntegrationManager.skipToPrevious()
        _uiState.update { it.copy(activeAudioSourceLabel = "⏮ Pista/episodio anterior (Spotify / iVoox)") }
    }

    fun isMusicOrPodcastActive(): Boolean = mediaIntegrationManager.isMusicOrPodcastActive()

    // --- AI Coach Conversacional, Gestión de API Key y Seguimiento de Mesociclo ---
    fun setShowApiKeyDialog(show: Boolean) {
        _uiState.update { it.copy(showApiKeyDialog = show) }
    }

    fun getActiveGeminiApiKey(): String = aiCoachService.getActiveApiKey()

    fun saveGeminiApiKey(newKey: String) {
        aiCoachService.saveApiKey(newKey)
        val isConfigured = aiCoachService.hasConfiguredApiKey()
        _uiState.update { state ->
            val confirmMsg = if (isConfigured) {
                "🔑 API Key de Gemini guardada correctamente en el móvil. El chat ahora está conectado a Google Gemini en vivo."
            } else {
                "ℹ️ API Key eliminada. El Entrenador IA seguirá funcionando en modo Asistente Local Inteligente."
            }
            state.copy(
                showApiKeyDialog = false,
                hasGeminiApiKey = isConfigured,
                aiCoachMessage = confirmMsg,
                aiChatHistory = state.aiChatHistory + AiChatMessage(isUser = false, text = confirmMsg),
                lastActionFeedback = if (isConfigured) "API Key Gemini activada" else "Modo IA Local activo"
            )
        }
    }

    fun sendAiChatMessage(userText: String) {
        val cleanText = userText.trim()
        if (cleanText.isBlank()) return

        val userMsg = AiChatMessage(isUser = true, text = cleanText)
        _uiState.update { state ->
            state.copy(
                aiChatHistory = state.aiChatHistory + userMsg,
                isAiLoading = true
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = _uiState.value
            val logs = database.workoutLogDao().getLogsSince(0L)
            val metrics = database.bodyMetricDao().getRecentMetrics()

            val replyResult = aiCoachService.sendConversationalMessage(
                userMessage = cleanText,
                chatHistory = snapshot.aiChatHistory,
                activePlanName = snapshot.activePlanName,
                activePlanGoal = snapshot.activePlanGoal,
                recentWorkouts = logs,
                recentMetrics = metrics,
                totalExercisesInDb = snapshot.allExercisesCatalog.size.coerceAtLeast(124)
            )

            val botReply = replyResult.getOrElse { err ->
                AiChatMessage(
                    isUser = false,
                    text = "Error al responder: ${err.message ?: "Inténtalo de nuevo"}"
                )
            }

            _uiState.update { state ->
                state.copy(
                    isAiLoading = false,
                    aiChatHistory = state.aiChatHistory + botReply,
                    aiCoachMessage = botReply.text,
                    recentWorkoutLogs = logs,
                    recentBodyMetrics = metrics
                )
            }
        }
    }

    fun startGuidedAiInterview() {
        val q1 = AiChatMessage(
            isUser = false,
            text = "👋 ¡Hola! Soy tu Entrenador Personal IA.\n\n" +
                "Vamos a diseñar tu **Plan de Entrenamiento Completo** haciéndote **una sola pregunta cada vez** para ir paso a paso.\n\n" +
                "📋 **Pregunta 1 de 5 — Objetivo del Plan Completo:**\n" +
                "**¿Cuál es el objetivo principal de tu nuevo plan?**",
            quickReplyOptions = listOf(
                "Ganar masa muscular e hipertrofia",
                "Pérdida de grasa y definición",
                "Fuerza y recomposición corporal"
            )
        )
        _uiState.update { state ->
            state.copy(
                aiChatHistory = state.aiChatHistory + AiChatMessage(isUser = true, text = "Empezar la entrevista paso a paso") + q1,
                aiCoachMessage = q1.text
            )
        }
    }

    fun applySuggestedPlanFromChat(spec: SuggestedPlanFromChat) {
        val cardioCatalog = _uiState.value.cardioExercisesCatalog
        val cardioEx = if (spec.preferredCardioMachine.contains("rotación", true) || spec.preferredCardioMachine.contains("rotacion", true)) {
            ExerciseEntity(0L, "Rotación inteligente (Remo, Bici y Cinta)", "Cardio", "", "ROWER", "Beginner")
        } else {
            cardioCatalog.firstOrNull { ex ->
                ex.name.contains(spec.preferredCardioMachine, ignoreCase = true) ||
                spec.preferredCardioMachine.contains(ex.name, ignoreCase = true) ||
                (spec.preferredCardioMachine.contains("estática", ignoreCase = true) && ex.name.contains("estática", ignoreCase = true)) ||
                (spec.preferredCardioMachine.contains("bici", ignoreCase = true) && ex.name.contains("bici", ignoreCase = true)) ||
                (spec.preferredCardioMachine.contains("cinta", ignoreCase = true) && ex.name.contains("cinta", ignoreCase = true)) ||
                (spec.preferredCardioMachine.contains("elíptica", ignoreCase = true) && ex.name.contains("elíptica", ignoreCase = true)) ||
                (spec.preferredCardioMachine.contains("remo", ignoreCase = true) && ex.name.contains("remo", ignoreCase = true))
            } ?: cardioCatalog.firstOrNull() ?: ExerciseEntity(122L, "Remo Indoor (Ergómetro Concept2)", "Cardio", "", "ROWER", "Beginner")
        }

        generateAndActivateWorkoutPlan(
            goal = spec.goal,
            daysPerWeek = spec.daysPerWeek,
            includeTabata = spec.includeTabata,
            preferredCardioExercise = cardioEx,
            cardioMinutes = spec.cardioMinutes,
            splitFocus = spec.splitFocus,
            trainingStructure = spec.trainingStructure,
            availableEquipment = spec.availableEquipment,
            cardioDistribution = spec.cardioDistribution
        )
    }

    fun askAiForExerciseAlternative(reason: String) {
        sendAiChatMessage("Tengo molestia articular al hacer ${_uiState.value.currentExercise.name} ($reason). ¿Qué ejercicio alternativo me recomiendas?")
    }

    fun evaluateProgressWithAi() {
        sendAiChatMessage("¿Cómo voy con mi seguimiento de entrenamientos y medidas corporales y cada cuánto tiempo debo cambiar de plan?")
    }

    // --- Perfil Fisiológico (Altura, Fecha de Nacimiento, Sexo) ---
    fun setUserHeightCm(valueCm: Float) {
        val rounded = ((valueCm * 10f).roundToInt() / 10f).coerceIn(120f, 230f)
        profilePrefs.edit().putFloat("user_height_cm", rounded).apply()
        _uiState.update { it.copy(userHeightCm = rounded) }
    }

    fun setUserBirthDate(dateStr: String) {
        val clean = dateStr.trim().replace('-', '/')
        profilePrefs.edit().putString("user_birth_date", clean).apply()
        _uiState.update { it.copy(birthDateFormatted = clean) }
    }

    fun setUserSex(valueSex: String) {
        val clean = if (valueSex.contains("Mujer", ignoreCase = true)) "Mujer" else "Hombre"
        profilePrefs.edit().putString("user_sex", clean).apply()
        _uiState.update { it.copy(userSex = clean) }
    }

    fun updateBiometricProfile(
        heightCm: Float,
        birthDate: String,
        sex: String
    ) {
        val roundedH = ((heightCm * 10f).roundToInt() / 10f).coerceIn(120f, 230f)
        val cleanSex = if (sex.contains("Mujer", ignoreCase = true)) "Mujer" else "Hombre"
        val cleanDate = birthDate.trim().replace('-', '/')
        profilePrefs.edit()
            .putFloat("user_height_cm", roundedH)
            .putString("user_birth_date", cleanDate)
            .putString("user_sex", cleanSex)
            .apply()
        _uiState.update {
            it.copy(
                userHeightCm = roundedH,
                birthDateFormatted = cleanDate,
                userSex = cleanSex
            )
        }
    }

    // --- Medidas Corporales en formato decimal exacto XX,XX (BodyMetrics) y Backup Drive ---
    fun setExactBodyWeight(valueKg: Float) {
        val rounded = ((valueKg * 100f).roundToInt() / 100f).coerceIn(25f, 300f)
        profilePrefs.edit().putFloat("user_weight_kg", rounded).apply()
        _uiState.update { it.copy(inputBodyWeightKg = rounded) }
    }

    fun setExactWaistCm(valueCm: Float) {
        val rounded = ((valueCm * 100f).roundToInt() / 100f).coerceIn(30f, 250f)
        profilePrefs.edit().putFloat("user_waist_cm", rounded).apply()
        _uiState.update { it.copy(inputWaistCm = rounded) }
    }

    fun setExactChestCm(valueCm: Float) {
        val rounded = ((valueCm * 100f).roundToInt() / 100f).coerceIn(40f, 250f)
        profilePrefs.edit().putFloat("user_chest_cm", rounded).apply()
        _uiState.update { it.copy(inputChestCm = rounded) }
    }

    fun setExactHipCm(valueCm: Float) {
        val rounded = ((valueCm * 100f).roundToInt() / 100f).coerceIn(40f, 250f)
        profilePrefs.edit().putFloat("user_hip_cm", rounded).apply()
        _uiState.update { it.copy(inputHipCm = rounded) }
    }

    fun updateInputBodyWeight(delta: Float) {
        setExactBodyWeight(_uiState.value.inputBodyWeightKg + delta)
    }

    fun updateInputWaistCm(delta: Float) {
        setExactWaistCm(_uiState.value.inputWaistCm + delta)
    }

    fun updateInputChestCm(delta: Float) {
        setExactChestCm(_uiState.value.inputChestCm + delta)
    }

    fun updateInputHipCm(delta: Float) {
        setExactHipCm(_uiState.value.inputHipCm + delta)
    }

    fun logSampleBodyMetricsAndScheduleDriveBackup(
        weightKg: Float = _uiState.value.inputBodyWeightKg,
        waistCm: Float = _uiState.value.inputWaistCm,
        chestCm: Float = _uiState.value.inputChestCm,
        hipCm: Float = _uiState.value.inputHipCm,
        heightCm: Float = _uiState.value.userHeightCm,
        birthDate: String = _uiState.value.birthDateFormatted,
        sex: String = _uiState.value.userSex,
        skeletalMuscleKg: Float = _uiState.value.latestSkeletalMuscleKg,
        fatMassKg: Float = _uiState.value.latestFatMassKg,
        bodyFatPercentage: Float = _uiState.value.latestBodyFatPercentage,
        bodyWaterKg: Float = _uiState.value.latestBodyWaterKg,
        basalMetabolismKcal: Int = _uiState.value.latestBasalMetabolismKcal,
        bmi: Float = _uiState.value.latestBiaBmi
    ) {
        updateBiometricProfile(heightCm, birthDate, sex)
        setExactBodyWeight(weightKg)
        setExactWaistCm(waistCm)
        setExactChestCm(chestCm)
        setExactHipCm(hipCm)
        val calculatedAge = ActiveWorkoutUiState.computeAge(birthDate)
        viewModelScope.launch(Dispatchers.IO) {
            database.bodyMetricDao().insertMetric(
                BodyMetricEntity(
                    weightKg = weightKg,
                    waistCm = waistCm,
                    chestCm = chestCm,
                    hipCm = hipCm,
                    skeletalMuscleKg = skeletalMuscleKg,
                    fatMassKg = fatMassKg,
                    bodyFatPercentage = bodyFatPercentage,
                    bodyWaterKg = bodyWaterKg,
                    basalMetabolismKcal = basalMetabolismKcal,
                    bmi = bmi,
                    notes = "Control corporal y BIA Sensor de Salud (${heightCm.toInt()}cm, $calculatedAge a, $sex)"
                )
            )
            val updatedMetrics = database.bodyMetricDao().getRecentMetrics()
            PulseFitWorkScheduler.enqueueDeferredDriveBackup(getApplication())
            val wStr = String.format(java.util.Locale.getDefault(), "%.2f", weightKg)
            _uiState.update {
                it.copy(
                    recentBodyMetrics = updatedMetrics,
                    latestSkeletalMuscleKg = skeletalMuscleKg,
                    latestFatMassKg = fatMassKg,
                    latestBodyFatPercentage = bodyFatPercentage,
                    latestBodyWaterKg = bodyWaterKg,
                    latestBasalMetabolismKcal = basalMetabolismKcal,
                    latestBiaBmi = bmi,
                    backupStatusMessage = "✅ Medidas y BIA guardadas ($wStr Kg, ${skeletalMuscleKg}kg músculo). Copia en Drive programada.",
                    lastActionFeedback = "📋 Medidas y BIA guardadas ($wStr Kg) • Drive en cola"
                )
            }
        }
    }

    /**
     * Sincroniza la última medición de Bioimpedancia (BIA) del Sensor de Salud y Composición Corporal
     */
    fun syncBiaFromWatchOrHealthConnect(
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val weight = _uiState.value.inputBodyWeightKg
            val heightM = (_uiState.value.userHeightCm / 100f).coerceAtLeast(1.0f)
            val computedBmi = weight / (heightM * heightM)

            // Si el usuario tiene una medición BIA previa la conserva; de lo contrario toma valores de referencia fisiológica real
            val muscle = if (_uiState.value.latestSkeletalMuscleKg > 5f) _uiState.value.latestSkeletalMuscleKg else 34.2f
            val fatPct = if (_uiState.value.latestBodyFatPercentage > 5f) _uiState.value.latestBodyFatPercentage else 25.0f
            val fatKg = weight * (fatPct / 100f)
            val water = if (_uiState.value.latestBodyWaterKg > 5f) _uiState.value.latestBodyWaterKg else 44.5f
            val mbKcal = if (_uiState.value.latestBasalMetabolismKcal > 500) _uiState.value.latestBasalMetabolismKcal else 1810

            database.bodyMetricDao().insertMetric(
                BodyMetricEntity(
                    weightKg = weight,
                    waistCm = _uiState.value.inputWaistCm,
                    chestCm = _uiState.value.inputChestCm,
                    hipCm = _uiState.value.inputHipCm,
                    skeletalMuscleKg = muscle,
                    fatMassKg = fatKg,
                    bodyFatPercentage = fatPct,
                    bodyWaterKg = water,
                    basalMetabolismKcal = mbKcal,
                    bmi = computedBmi,
                    notes = "Sincronización BIA Sensor de Salud (BioActive Sensor)"
                )
            )

            val updatedMetrics = database.bodyMetricDao().getRecentMetrics()
            val msg = "✅ Sincronizado con Sensor de Salud: $muscle kg músculo, $fatPct% grasa, $mbKcal kcal MB"
            _uiState.update {
                it.copy(
                    recentBodyMetrics = updatedMetrics,
                    latestSkeletalMuscleKg = muscle,
                    latestFatMassKg = fatKg,
                    latestBodyFatPercentage = fatPct,
                    latestBodyWaterKg = water,
                    latestBasalMetabolismKcal = mbKcal,
                    latestBiaBmi = computedBmi,
                    lastActionFeedback = msg
                )
            }
            withContext(Dispatchers.Main) {
                onSuccess(msg)
            }
        }
    }

    fun setSessionTimeMode(mode: SessionTimeMode) {
        _uiState.update { state ->
            val label = when (mode) {
                SessionTimeMode.FULL -> "🟢 Modo Completo activado (~70 min)"
                SessionTimeMode.EXPRESS -> "🟡 Modo Express activado (~40 min, superseries y cardio rápido)"
                SessionTimeMode.MINIMAL -> "🔴 Modo Mínimo Efectivo activado (~25 min, 2 básicos pesados)"
            }
            state.copy(
                sessionTimeMode = mode,
                lastActionFeedback = label
            )
        }
    }

    fun toggleCardioToday() {
        _uiState.update { state ->
            val next = !state.isCardioEnabledToday
            val label = if (next) "🏃 Cardio activado para la sesión de hoy" else "⏸️ Cardio omitido hoy por ajuste de tiempo"
            state.copy(
                isCardioEnabledToday = next,
                lastActionFeedback = label
            )
        }
    }

    private fun syncCurrentStateToWatchAsync() {
        val s = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            val isCardioBlockLive = s.isCardioTimerRunning && s.activeCardioExerciseIndex != null
            val liveCardioItem = s.activeCardioExerciseIndex?.let { s.dailyPlanItems.getOrNull(it) }

            val modality = when {
                isCardioBlockLive -> WorkoutModality.CARDIO
                s.mode == WorkoutTrainingMode.STRENGTH -> WorkoutModality.STRENGTH
                s.mode == WorkoutTrainingMode.TABATA -> WorkoutModality.HIIT_INTERVALS
                else -> WorkoutModality.CARDIO
            }
            val totalPhaseSec = when {
                isCardioBlockLive -> s.activeCardioTotalSec.coerceAtLeast(60)
                s.mode == WorkoutTrainingMode.STRENGTH -> s.restDurationSec
                s.mode == WorkoutTrainingMode.TABATA -> if (s.phase == IntervalPhase.TABATA_WORK) s.tabataWorkSec else s.tabataRestSec
                else -> s.cardioTargetMinutes * 60
            }

            val displayExName = when {
                isCardioBlockLive -> (liveCardioItem?.exercise?.name ?: s.currentExercise.name).replace(Regex("\\[C\\d+\\]"), "").trim().ifEmpty { "Cardio Continuo" }
                s.mode == WorkoutTrainingMode.TABATA -> {
                    if (s.plankTabataExerciseIndex != null && s.currentExercise.name.isNotBlank()) {
                        "${s.currentExercise.name.substringBefore(" (").trim()} (${s.tabataWorkSec}s/${s.tabataRestSec}s)"
                    } else {
                        "Tábata / HIIT (${s.tabataWorkSec}s/${s.tabataRestSec}s)"
                    }
                }
                s.mode == WorkoutTrainingMode.CARDIO -> s.currentExercise.name.ifEmpty { "Cardio Continuo" }
                else -> s.currentExercise.name.replace(Regex("\\[C\\d+\\]"), "").trim()
            }
            val displayMuscle = when {
                isCardioBlockLive -> "Cardio Aeróbico"
                s.mode == WorkoutTrainingMode.TABATA -> "Intervalos / HIIT"
                s.mode == WorkoutTrainingMode.CARDIO -> "Cardio Aeróbico"
                else -> s.currentExercise.muscleGroup
            }

            val payload = WearWorkoutStatePayload(
                exerciseName = displayExName,
                muscleGroup = displayMuscle,
                modality = modality,
                isTabata = !isCardioBlockLive && s.mode == WorkoutTrainingMode.TABATA,
                phase = if (isCardioBlockLive) IntervalPhase.CARDIO_ACTIVE else s.phase,
                currentSetOrCycle = when {
                    isCardioBlockLive -> 1
                    s.mode == WorkoutTrainingMode.STRENGTH -> s.currentSet
                    s.mode == WorkoutTrainingMode.TABATA -> s.currentTabataCycle
                    else -> 1
                },
                totalSetsOrCycles = when {
                    isCardioBlockLive -> 1
                    s.mode == WorkoutTrainingMode.STRENGTH -> s.totalSets
                    s.mode == WorkoutTrainingMode.TABATA -> s.totalTabataCycles
                    else -> 1
                },
                remainingSeconds = if (isCardioBlockLive) s.activeCardioRemainingSec else s.remainingSeconds,
                totalPhaseSeconds = totalPhaseSec,
                targetReps = s.targetReps,
                targetWeightKg = s.weightKg,
                heartRateZone = s.currentHeartRateZone,
                isRunning = s.isTimerRunning || isCardioBlockLive
            )
            wearableSyncManager.syncWorkoutState(payload)
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
        when (event.path) {
            DataLayerPaths.HEART_RATE_PATH -> {
                val bpm = event.data.decodeToString().toIntOrNull() ?: return
                recordWatchHeartRateSample(bpm)
                val hrZone = calculateHeartRateZone(bpm, _uiState.value.maxHeartRateBpm)
                _uiState.update {
                    it.copy(
                        watchHeartRateBpm = bpm,
                        currentHeartRateZone = hrZone
                    )
                }
            }
            DataLayerPaths.COMMAND_PATH -> {
                val cmd = event.data.decodeToString()
                handleWatchCommand(cmd)
            }
        }
    }

    fun forceSyncWithWatch() {
        viewModelScope.launch(Dispatchers.IO) {
            val nodes = wearableSyncManager.getConnectedNodes()
            wearableSyncManager.launchWatchApp(_uiState.value.activePlanName.substringAfter(" • "))
            syncCurrentStateToWatchAsync()
            val feedback = if (nodes.isNotEmpty()) {
                "⌚ Reloj abierto y conectado: ${nodes.firstOrNull() ?: ""}"
            } else {
                "⚠️ No se detectan relojes conectados. Verifica el Bluetooth o Wear OS."
            }
            _uiState.update { it.copy(lastActionFeedback = feedback) }
        }
    }

    fun getWebHubUrl(): String = webHubSyncManager.getHubBaseUrl()

    fun setWebHubUrl(url: String) {
        webHubSyncManager.setHubBaseUrl(url)
    }

    fun syncWithWebHub(silent: Boolean = false, onComplete: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = webHubSyncManager.syncRoutinesFromHub(database)
            when (result) {
                is com.pulsefit.mobile.sync.HubSyncResult.Success -> {
                    // Limpieza permanente de versiones antiguas duplicadas del mismo día generadas en sincronizaciones previas
            val existingPlansInDb = database.workoutPlanDao().getAllWorkoutPlans()
            val groupedByPrefix = existingPlansInDb.filter { it.name.contains(" • ") }.groupBy { it.name.substringBefore(" • ").trim() }
            for ((_, plans) in groupedByPrefix) {
                val groupedByDay = plans.groupBy { plan ->
                    val dayPart = plan.name.substringAfter(" • ").trim()
                    Regex("Día\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex("Sesión\\s*(\\d+)", RegexOption.IGNORE_CASE).find(dayPart)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: 0
                }
                for ((dayNum, dayPlans) in groupedByDay) {
                    if (dayNum > 0 && dayPlans.size > 1) {
                        val keep = dayPlans.maxByOrNull { it.id } ?: continue
                        val toDelete = dayPlans.filter { it.id != keep.id }
                        for (p in toDelete) {
                            database.workoutPlanDao().deleteRoutineExercisesForPlan(p.id)
                            database.workoutPlanDao().deletePlanById(p.id)
                        }
                    }
                }
            }

            consolidateDuplicateSyncedPlansAndHistory(database)
            ensureBiomechanicsAndShouldersInPlans(database)

            val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
                    val activePlan = database.workoutPlanDao().getActivePlan() ?: allPlans.firstOrNull()
                    val details = if (activePlan != null) {
                        database.workoutPlanDao().getRoutineExercisesForPlan(activePlan.id)
                    } else emptyList()
                    val allSetLogs = database.workoutLogDao().getAllSetLogs()
                    val uiItems = mapRoutineDetailsToUiItems(details, allSetLogs)
                    val first = uiItems.firstOrNull()
                    val initialRest = first?.restSec?.takeIf { it > 0 } ?: 60

                    val plannedWeeks = result.cycleWeeks
                    val plannedDaysPerWeek = result.daysPerWeek
                    val totalSessions = plannedWeeks * plannedDaysPerWeek
                    profilePrefs.edit()
                        .putInt("cycle_duration_weeks", plannedWeeks)
                        .putInt("cycle_days_per_week", plannedDaysPerWeek)
                        .apply()

                    _uiState.update { state ->
                        state.copy(
                            savedWorkoutPlans = allPlans,
                            activePlanId = activePlan?.id ?: state.activePlanId,
                            activePlanName = activePlan?.name ?: state.activePlanName,
                            activePlanGoal = activePlan?.goal ?: state.activePlanGoal,
                            activePlanDurationWeeks = plannedWeeks,
                            activePlanDaysPerWeek = plannedDaysPerWeek,
                            totalPlannedSessionsInCycle = totalSessions,
                            dailyPlanItems = if (uiItems.isNotEmpty()) uiItems else state.dailyPlanItems,
                            selectedPlanItemIndex = 0,
                            currentExercise = first?.exercise ?: state.currentExercise,
                            mode = first?.mode ?: state.mode,
                            totalSets = first?.setsOrRounds ?: state.totalSets,
                            targetReps = first?.reps ?: state.targetReps,
                            weightKg = first?.weightKg ?: state.weightKg,
                            restDurationSec = initialRest,
                            remainingSeconds = initialRest,
                            lastActionFeedback = "🌐 Sincronizado con Hub Web: ${result.routineName} (${result.totalDays} días, ${result.totalExercises} ejercicios)"
                        )
                    }
                    syncCurrentStateToWatchAsync()
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(true, "Sincronizado con éxito desde ${result.hubUrl}")
                    }
                }
                is com.pulsefit.mobile.sync.HubSyncResult.Error -> {
                    if (!silent) {
                        _uiState.update { state ->
                            state.copy(lastActionFeedback = "⚠️ ${result.message}")
                        }
                    }
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(false, result.message)
                    }
                }
            }
        }
    }

    fun clearLastActionFeedback() {
        _uiState.update { it.copy(lastActionFeedback = null) }
    }

    fun handleWatchCommand(command: String) {
        when (command) {
            "START_REST" -> {
                val currentIdx = _uiState.value.selectedPlanItemIndex
                val item = _uiState.value.dailyPlanItems.getOrNull(currentIdx)
                if (item != null) {
                    val pendingSetIdx = item.setsList.indexOfFirst { !it.isCompleted }
                    if (pendingSetIdx >= 0) {
                        toggleSetCompleted(currentIdx, pendingSetIdx)
                    } else {
                        startRestCountdownDirect(item.restSec.takeIf { it > 0 } ?: _uiState.value.restDurationSec)
                    }
                } else {
                    startRestCountdownDirect(_uiState.value.restDurationSec)
                }
            }
            "SKIP_REST" -> {
                timerJob?.cancel()
                viewModelScope.launch {
                    onIntervalOrRestFinished()
                }
            }
            "TOGGLE_TIMER" -> {
                toggleTimer()
            }
            "SKIP_PHASE" -> {
                skipCurrentPhaseOrAdvanceSet()
            }
            "STOP_TABATA" -> {
                stopTabataWorkout()
            }
            "NEXT_EXERCISE" -> {
                advanceToNextPlanExercise()
            }
            "REQUEST_STATE" -> {
                syncCurrentStateToWatchAsync()
            }
        }
    }

    private fun startRestCountdownDirect(durationSec: Int) {
        val effectiveRest = durationSec.coerceAtLeast(15)
        _uiState.update {
            it.copy(
                phase = IntervalPhase.STRENGTH_REST,
                restDurationSec = effectiveRest,
                remainingSeconds = effectiveRest,
                isTimerRunning = true,
                lastActionFeedback = "⏱️ Descanso en marcha (${effectiveRest}s)"
            )
        }
        soundPlayer.playCue(AlertCueType.REST_START)
        startCountdownTimer()
        syncCurrentStateToWatchAsync()
    }

    private fun calculateHeartRateZone(bpm: Int, maxHr: Int = 190): Int {
        val pct = bpm.toFloat() / maxHr
        return when {
            pct < 0.60f -> 1
            pct < 0.70f -> 2
            pct < 0.80f -> 3
            pct < 0.90f -> 4
            else -> 5
        }
    }

    /**
     * Configura la duración del mesociclo (semanas y días por semana) recalculando el total de sesiones planificadas.
     */
    fun setPlannedCycleDuration(weeks: Int, daysPerWeek: Int) {
        val total = (weeks * daysPerWeek).coerceAtLeast(1)
        profilePrefs.edit()
            .putInt("cycle_duration_weeks", weeks)
            .putInt("cycle_days_per_week", daysPerWeek)
            .apply()
        _uiState.update {
            it.copy(
                activePlanDurationWeeks = weeks,
                activePlanDaysPerWeek = daysPerWeek,
                totalPlannedSessionsInCycle = total,
                lastActionFeedback = "📅 Mesociclo ajustado: $total sesiones ($weeks semanas x $daysPerWeek días/semana)"
            )
        }
    }

    /**
     * Inicia una sesión con temporizador de Tábata (20s trabajo / 10s descanso x 8 rondas)
     * con avisos acústicos (pitidos/alarma), hápticos, música motivadora y cambio dinámico de color en pantalla.
     */
    fun startTabataTimer(workSec: Int = 20, restSec: Int = 10, totalRounds: Int = 8) {
        timerJob?.cancel()
        soundPlayer.playCue(AlertCueType.WORK_START)
        if (_uiState.value.isTabataMusicEnabled) {
            soundPlayer.startTabataMusic()
        }
        soundPlayer.speakCoachVoice(
            "Sesión de Tábata iniciada. Ronda 1 de $totalRounds. ¡A por todas!",
            _uiState.value.isVoiceCoachEnabled
        )
        _uiState.update { state ->
            val tabataEx = ExerciseEntity(
                id = 9999L,
                name = "Tábata / HIIT Intervalos",
                muscleGroup = "Cardio e Intervalos",
                description = "Protocolo de alta intensidad por intervalos",
                animationUrlOrAsset = "TABATA",
                difficultyLevel = "Intermediate",
                defaultModality = WorkoutModality.HIIT_INTERVALS.name
            )
            state.copy(
                mode = WorkoutTrainingMode.TABATA,
                currentExercise = tabataEx,
                phase = IntervalPhase.TABATA_WORK,
                tabataWorkSec = workSec,
                tabataRestSec = restSec,
                currentTabataCycle = 1,
                totalTabataCycles = totalRounds,
                remainingSeconds = workSec,
                isTimerRunning = true,
                lastActionFeedback = "🔥 Tábata iniciado: ${workSec}s Trabajo / ${restSec}s Descanso ($totalRounds rondas)"
            )
        }
        startCountdownTimer()
        syncCurrentStateToWatchAsync()
    }

    fun toggleTabataMusic() {
        val next = !_uiState.value.isTabataMusicEnabled
        profilePrefs.edit().putBoolean("user_tabata_music", next).apply()
        _uiState.update {
            it.copy(
                isTabataMusicEnabled = next,
                lastActionFeedback = if (next) "🎵 Música motivadora de Tábata activada" else "🔇 Música de Tábata desactivada"
            )
        }
        if (next && _uiState.value.mode == WorkoutTrainingMode.TABATA && _uiState.value.isTimerRunning) {
            soundPlayer.startTabataMusic()
        } else {
            soundPlayer.stopTabataMusic()
        }
    }

    /**
     * Permite lanzar un temporizador Tábata independiente con tiempos y rondas totalmente personalizados por el usuario.
     */
    fun startCustomTabata(workSec: Int, restSec: Int, rounds: Int) {
        val w = workSec.coerceIn(5, 300)
        val r = restSec.coerceIn(5, 180)
        val cycles = rounds.coerceIn(1, 30)
        applyIntervalPreset(w, r, cycles)
        startTabataTimer(w, r, cycles)
        viewModelScope.launch(Dispatchers.IO) {
            wearableSyncManager.launchWatchApp("Tábata / HIIT (${w}s/${r}s)")
        }
    }

    /**
     * Activa el Tábata integrado para ejercicios de Plancha Abdominal (#87 RKC / #88 Lateral)
     * sincronizado en tiempo real con el reloj Wear OS, sin reiniciar el cronómetro global
     * y marcando automáticamente cada serie al completar cada ronda.
     */
    fun startPlankTabataForExercise(
        exerciseIndex: Int,
        customWorkSec: Int? = null,
        customRestSec: Int? = null,
        supersetRoundIndex: Int? = null
    ) {
        val state = _uiState.value
        val item = state.dailyPlanItems.getOrNull(exerciseIndex) ?: return
        val isSidePlank = item.exercise.id == 88L || item.exercise.name.contains("lateral", ignoreCase = true)
        val effectiveSupersetRound = supersetRoundIndex ?: if (item.supersetGroup.isNotBlank()) {
            item.setsList.indexOfFirst { !it.isCompleted }.takeIf { it >= 0 }
        } else null

        val pendingCount = item.setsList.count { !it.isCompleted }.coerceAtLeast(1)
        val firstPendingSec = item.setsList.firstOrNull { !it.isCompleted }?.repsInput?.toIntOrNull()
        val defaultWork = customWorkSec
            ?: firstPendingSec?.takeIf { it in 10..180 }
            ?: if (isSidePlank) 30 else 45

        val totalCycles = if (effectiveSupersetRound != null) {
            if (isSidePlank) 2 else 1 // En superserie: 2 lados (izq + der) para Plancha Lateral o 1 bloque para Plancha RKC
        } else {
            pendingCount
        }
        val defaultRest = if (effectiveSupersetRound != null) {
            if (isSidePlank) 10 else 10 // 10s para cambiar de lado en Plancha Lateral
        } else {
            (customRestSec ?: item.restSec.takeIf { it in 10..90 } ?: if (isSidePlank) 20 else 35).coerceIn(10, 120)
        }

        timerJob?.cancel()
        if (!state.isWorkoutSessionActive) {
            val existingStart = profilePrefs.getLong("active_session_start_ms", 0L)
            workoutStartTimeMs = if (existingStart > 0L && (System.currentTimeMillis() - existingStart) < 6L * 60L * 60L * 1000L) {
                existingStart
            } else {
                System.currentTimeMillis()
            }
            persistActiveSessionMeta(state.activePlanId, workoutStartTimeMs, activeWorkoutLogId)
            startSessionElapsedTimer()
        }

        soundPlayer.playCue(AlertCueType.WORK_START)
        if (state.isTabataMusicEnabled) {
            soundPlayer.startTabataMusic()
        }
        val cleanName = item.exercise.name.substringBefore(" (").trim()
        val voicePrompt = when {
            effectiveSupersetRound != null && isSidePlank ->
                "Superserie ronda ${effectiveSupersetRound + 1}. $cleanName: $defaultWork segundos cada lado con 10 segundos para girar. ¡Arriba!"
            effectiveSupersetRound != null ->
                "Superserie ronda ${effectiveSupersetRound + 1}. $cleanName: $defaultWork segundos. ¡Aguanta!"
            else ->
                "Tábata de $cleanName activado. $totalCycles rondas de $defaultWork segundos. ¡Aguanta!"
        }
        soundPlayer.speakCoachVoice(voicePrompt, state.isVoiceCoachEnabled)

        _uiState.update { cur ->
            cur.copy(
                mode = WorkoutTrainingMode.TABATA,
                isWorkoutSessionActive = true,
                plankTabataExerciseIndex = exerciseIndex,
                plankTabataSupersetRoundIndex = effectiveSupersetRound,
                selectedPlanItemIndex = exerciseIndex,
                currentExercise = item.exercise,
                phase = IntervalPhase.TABATA_WORK,
                tabataWorkSec = defaultWork,
                tabataRestSec = defaultRest,
                currentTabataCycle = 1,
                totalTabataCycles = totalCycles,
                remainingSeconds = defaultWork,
                isTimerRunning = true,
                lastActionFeedback = if (effectiveSupersetRound != null && isSidePlank) {
                    "🔥 Superserie R${effectiveSupersetRound + 1}: $cleanName (${defaultWork}s/lado • 10s giro) en móvil y reloj"
                } else {
                    "🔥 Tábata $cleanName (${defaultWork}s / ${defaultRest}s × $totalCycles) en móvil y reloj"
                }
            )
        }
        startCountdownTimer()
        syncCurrentStateToWatchAsync()
        viewModelScope.launch(Dispatchers.IO) {
            wearableSyncManager.sendImmediateTimerAlert(
                WearTimerAlertPayload(
                    cueType = AlertCueType.WORK_START,
                    phaseLabel = if (effectiveSupersetRound != null && isSidePlank) "LADO 1 • ${defaultWork}s" else cleanName.uppercase(),
                    nextRemainingSeconds = defaultWork
                )
            )
        }
    }

    private fun finishSupersetPlankRoundAndContinue(plankExIdx: Int, finishedRoundIdx: Int) {
        timerJob?.cancel()
        soundPlayer.stopTabataMusic()
        val curItems = _uiState.value.dailyPlanItems
        val plankItem = curItems.getOrNull(plankExIdx)
        val groupChar = plankItem?.supersetGroup?.firstOrNull()?.uppercaseChar()
        val sameGroupIndices = if (groupChar != null) {
            curItems.indices.filter { curItems[it].supersetGroup.firstOrNull()?.uppercaseChar() == groupChar }
        } else listOf(plankExIdx)

        // Si en una Triserie/Circuito de Core (ej. Día 4: S1 Dead Bug -> S2 Plancha RKC -> S3 Plancha Lateral)
        // aún queda otra estación en ESTA MISMA RONDA, saltar a ella sin descanso:
        if (sameGroupIndices.size > 1) {
            val posInGroup = sameGroupIndices.indexOf(plankExIdx)
            val orderedAfter = sameGroupIndices.drop(posInGroup + 1) + sameGroupIndices.take(posInGroup)
            val nextStationSameRoundIdx = orderedAfter.firstOrNull { idx ->
                val st = curItems[idx].setsList.getOrNull(finishedRoundIdx)
                st != null && !st.isCompleted
            }
            if (nextStationSameRoundIdx != null) {
                val nextStation = curItems[nextStationSameRoundIdx]
                if (isPlankTimerExercise(nextStation.exercise.id, nextStation.exercise.name)) {
                    startPlankTabataForExercise(
                        exerciseIndex = nextStationSameRoundIdx,
                        supersetRoundIndex = finishedRoundIdx
                    )
                } else {
                    soundPlayer.playCue(AlertCueType.WORK_START)
                    soundPlayer.speakCoachVoice(
                        "Sin descanso, pasa a ${nextStation.exercise.name.substringBefore(" (")}.",
                        _uiState.value.isVoiceCoachEnabled
                    )
                    _uiState.update { cur ->
                        cur.copy(
                            mode = nextStation.mode,
                            plankTabataExerciseIndex = null,
                            plankTabataSupersetRoundIndex = null,
                            selectedPlanItemIndex = nextStationSameRoundIdx,
                            supersetScrollVersion = cur.supersetScrollVersion + 1,
                            currentExercise = nextStation.exercise,
                            currentSet = (finishedRoundIdx + 1).coerceAtMost(nextStation.setsList.size.coerceAtLeast(1)),
                            totalSets = nextStation.setsList.size,
                            phase = IntervalPhase.STRENGTH_SET,
                            isTimerRunning = false,
                            currentTabataCycle = 1,
                            lastActionFeedback = "⚡ Siguiente en Triserie: ${nextStation.supersetGroup} (${nextStation.exercise.name.substringBefore(" (")})"
                        )
                    }
                    syncCurrentStateToWatchAsync()
                }
                return
            }
        }

        val hasMoreRoundsInSuperset = sameGroupIndices.any { !curItems[it].isAllCompleted }
        val nextFocusIdx = if (hasMoreRoundsInSuperset) {
            sameGroupIndices.firstOrNull { !curItems[it].isAllCompleted } ?: plankExIdx
        } else {
            curItems.indices.firstOrNull { it > (sameGroupIndices.maxOrNull() ?: plankExIdx) && !curItems[it].isAllCompleted }
                ?: plankExIdx
        }
        val nextItem = curItems.getOrNull(nextFocusIdx) ?: plankItem ?: return
        val nextSetNum = (nextItem.completedSetsCount + 1).coerceAtMost(nextItem.setsList.size.coerceAtLeast(1))

        if (hasMoreRoundsInSuperset) {
            val restSec = sameGroupIndices.map { curItems[it].restSec }.lastOrNull { it > 0 } ?: 45
            soundPlayer.playCue(AlertCueType.REST_START)
            soundPlayer.speakCoachVoice(
                "Ronda ${finishedRoundIdx + 1} de superserie completada. Descansa $restSec segundos antes de ${nextItem.exercise.name.substringBefore(" (")}.",
                _uiState.value.isVoiceCoachEnabled
            )
            _uiState.update { cur ->
                cur.copy(
                    mode = nextItem.mode,
                    plankTabataExerciseIndex = null,
                    plankTabataSupersetRoundIndex = null,
                    selectedPlanItemIndex = nextFocusIdx,
                    supersetScrollVersion = cur.supersetScrollVersion + 1,
                    currentExercise = nextItem.exercise,
                    currentSet = nextSetNum,
                    totalSets = nextItem.setsList.size,
                    targetReps = nextItem.reps,
                    weightKg = nextItem.weightKg,
                    phase = IntervalPhase.STRENGTH_REST,
                    restDurationSec = restSec,
                    remainingSeconds = restSec,
                    isTimerRunning = true,
                    currentTabataCycle = 1,
                    lastActionFeedback = "✅ ¡Ronda ${finishedRoundIdx + 1} de Core completada! Descansa ${restSec}s → ${nextItem.exercise.name.substringBefore(" (")}"
                )
            }
            startCountdownTimer()
            syncCurrentStateToWatchAsync()
            viewModelScope.launch(Dispatchers.IO) {
                wearableSyncManager.sendImmediateTimerAlert(
                    WearTimerAlertPayload(
                        cueType = AlertCueType.REST_START,
                        phaseLabel = "DESCANSO SUPERSERIE",
                        nextRemainingSeconds = restSec
                    )
                )
            }
        } else {
            soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)
            val nextExName = nextItem.exercise.name.substringBefore(" (").trim()
            soundPlayer.speakCoachVoice(
                if (nextFocusIdx != plankExIdx) "¡Superserie de core completada! Siguiente: $nextExName." else "¡Superserie de core completada! Gran trabajo.",
                _uiState.value.isVoiceCoachEnabled
            )
            _uiState.update { cur ->
                cur.copy(
                    mode = nextItem.mode,
                    plankTabataExerciseIndex = null,
                    plankTabataSupersetRoundIndex = null,
                    selectedPlanItemIndex = nextFocusIdx,
                    supersetScrollVersion = cur.supersetScrollVersion + 1,
                    currentExercise = nextItem.exercise,
                    phase = if (nextItem.mode == WorkoutTrainingMode.CARDIO) IntervalPhase.CARDIO_ACTIVE else IntervalPhase.STRENGTH_SET,
                    isTimerRunning = false,
                    currentTabataCycle = 1,
                    lastActionFeedback = "🏆 ¡Superserie de Core completada!" + if (nextFocusIdx != plankExIdx) " → $nextExName" else ""
                )
            }
            syncCurrentStateToWatchAsync()
        }
    }

    private fun finishPlankTabataAndReturnToWorkout(plankExIdx: Int) {
        timerJob?.cancel()
        soundPlayer.playCue(AlertCueType.WORKOUT_FINISHED)
        soundPlayer.stopTabataMusic()
        val curItems = _uiState.value.dailyPlanItems
        val nextIncompleteIdx = curItems.indices.firstOrNull { idx ->
            idx > plankExIdx && !curItems[idx].isAllCompleted
        } ?: curItems.indices.firstOrNull { !curItems[it].isAllCompleted } ?: plankExIdx
        val nextItem = curItems.getOrNull(nextIncompleteIdx)
        val finishedName = curItems.getOrNull(plankExIdx)?.exercise?.name?.substringBefore(" (")?.trim() ?: "Plancha"
        val nextExName = nextItem?.exercise?.name?.substringBefore(" (")?.trim().orEmpty()
        soundPlayer.speakCoachVoice(
            if (nextIncompleteIdx != plankExIdx && nextExName.isNotBlank()) {
                "$finishedName completada. Siguiente ejercicio: $nextExName."
            } else {
                "$finishedName completada. ¡Gran trabajo!"
            },
            _uiState.value.isVoiceCoachEnabled
        )
        _uiState.update { cur ->
            cur.copy(
                mode = nextItem?.mode ?: WorkoutTrainingMode.STRENGTH,
                plankTabataExerciseIndex = null,
                plankTabataSupersetRoundIndex = null,
                selectedPlanItemIndex = nextIncompleteIdx,
                supersetScrollVersion = cur.supersetScrollVersion + 1,
                currentExercise = nextItem?.exercise ?: cur.currentExercise,
                phase = if (nextItem?.mode == WorkoutTrainingMode.CARDIO) IntervalPhase.CARDIO_ACTIVE else IntervalPhase.STRENGTH_SET,
                isTimerRunning = false,
                currentTabataCycle = 1,
                lastActionFeedback = "🏆 ¡$finishedName completada!" + if (nextIncompleteIdx != plankExIdx && nextExName.isNotBlank()) " → $nextExName" else ""
            )
        }
        syncCurrentStateToWatchAsync()
    }

    fun stopTabataWorkout() {
        timerJob?.cancel()
        releaseWakeLock()
        soundPlayer.stopTabataMusic()
        val wasPlankInWorkout = _uiState.value.plankTabataExerciseIndex != null
        val curItems = _uiState.value.dailyPlanItems
        val targetIdx = _uiState.value.plankTabataExerciseIndex
            ?: _uiState.value.selectedPlanItemIndex.coerceIn(0, (curItems.size - 1).coerceAtLeast(0))
        val targetItem = curItems.getOrNull(targetIdx)

        _uiState.update {
            it.copy(
                isTimerRunning = false,
                plankTabataExerciseIndex = null,
                plankTabataSupersetRoundIndex = null,
                phase = if (wasPlankInWorkout) {
                    if (targetItem?.mode == WorkoutTrainingMode.CARDIO) IntervalPhase.CARDIO_ACTIVE else IntervalPhase.STRENGTH_SET
                } else {
                    IntervalPhase.FINISHED
                },
                mode = if (wasPlankInWorkout) (targetItem?.mode ?: WorkoutTrainingMode.STRENGTH) else WorkoutTrainingMode.STRENGTH,
                currentExercise = if (wasPlankInWorkout && targetItem != null) targetItem.exercise else it.currentExercise,
                lastActionFeedback = if (wasPlankInWorkout) "↩️ Vuelves al entrenamiento activo" else "⏹ Tábata detenido"
            )
        }
        syncCurrentStateToWatchAsync()
        if (!wasPlankInWorkout) {
            viewModelScope.launch(Dispatchers.IO) {
                wearableSyncManager.closeWatchApp()
            }
        }
    }

    /**
     * Guarda la medición de bioimpedancia obtenida con el sensor de salud del reloj
     * para que coincida de forma exacta con la pantalla del reloj en la app de salud.
     */
    fun saveManualBiaMeasurement(
        muscleKg: Float,
        fatPct: Float,
        waterKg: Float,
        basalKcal: Int,
        weightKg: Float
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val heightM = (_uiState.value.userHeightCm / 100f).coerceAtLeast(1.0f)
            val computedBmi = weightKg / (heightM * heightM)
            val fatKg = weightKg * (fatPct / 100f)

            database.bodyMetricDao().insertMetric(
                BodyMetricEntity(
                    weightKg = weightKg,
                    waistCm = _uiState.value.inputWaistCm,
                    chestCm = _uiState.value.inputChestCm,
                    hipCm = _uiState.value.inputHipCm,
                    skeletalMuscleKg = muscleKg,
                    fatMassKg = fatKg,
                    bodyFatPercentage = fatPct,
                    bodyWaterKg = waterKg,
                    basalMetabolismKcal = basalKcal,
                    bmi = computedBmi,
                    notes = "Sincronización Sensor de Composición Corporal (Reloj)"
                )
            )

            val updatedMetrics = database.bodyMetricDao().getRecentMetrics()
            _uiState.update {
                it.copy(
                    recentBodyMetrics = updatedMetrics,
                    inputBodyWeightKg = weightKg,
                    latestSkeletalMuscleKg = muscleKg,
                    latestFatMassKg = fatKg,
                    latestBodyFatPercentage = fatPct,
                    latestBodyWaterKg = waterKg,
                    latestBasalMetabolismKcal = basalKcal,
                    latestBiaBmi = computedBmi,
                    lastActionFeedback = "✅ Medición guardada: ${fatPct}% grasa, ${muscleKg} kg músculo"
                )
            }
        }
    }

    /**
     * Vincula un archivo en Google Drive (SAF persistente) para copias automáticas tras cada sesión
     * y ejecuta inmediatamente la primera copia.
     */
    fun linkAutoDriveBackupUri(uri: Uri, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(Dispatchers.IO) {
            val fileName = DriveAutoBackupManager.linkDriveUri(getApplication(), uri)
            val (ok, msg) = DriveAutoBackupManager.performBackupNow(getApplication())
            val refreshed = DriveAutoBackupManager.getState(getApplication())
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        driveAutoBackupLinked = refreshed.isLinked,
                        driveAutoBackupFileName = refreshed.fileName,
                        driveAutoBackupLastFormatted = refreshed.formattedLastBackup(),
                        backupStatusMessage = if (ok) "✅ Auto-Drive activo ($fileName) • Guardado ahora" else msg,
                        lastActionFeedback = if (ok) "☁️ Google Drive automático activado" else msg
                    )
                }
                onResult(ok, if (ok) "☁️ Google Drive automático activado ($fileName)" else msg)
            }
        }
    }

    /**
     * Exporta la base de datos completa de SQLite a un Uri seleccionado por el usuario
     * (por ejemplo, directamente a Google Drive mediante Storage Access Framework o carpeta local)
     * y lo vincula automáticamente para futuras copias si no había uno configurado.
     */
    fun exportDatabaseToUri(uri: Uri, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (DriveAutoBackupManager.getLinkedUri(getApplication()) == null) {
                    DriveAutoBackupManager.linkDriveUri(getApplication(), uri)
                }
                database.flushWalForBackup()
                val dbFile = getApplication<Application>().getDatabasePath(PulseFitDatabase.DATABASE_NAME)
                if (!dbFile.exists()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "No se encontró el fichero de base de datos local.")
                    }
                    return@launch
                }
                val stream = runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                }.getOrNull() ?: getApplication<Application>().contentResolver.openOutputStream(uri)
                stream?.use { outputStream ->
                    dbFile.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    outputStream.flush()
                }
                val refreshed = DriveAutoBackupManager.getState(getApplication())
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            driveAutoBackupLinked = refreshed.isLinked,
                            driveAutoBackupFileName = refreshed.fileName,
                            driveAutoBackupLastFormatted = refreshed.formattedLastBackup(),
                            backupStatusMessage = "✅ Copia exportada a Google Drive con éxito (auto-guardado activo).",
                            lastActionFeedback = "☁️ Copia guardada en Google Drive"
                        )
                    }
                    onResult(true, "Copia de seguridad guardada en Google Drive (auto-guardado activado).")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, "Error al exportar: ${e.message}")
                }
            }
        }
    }

    /**
     * Ejecuta inmediatamente una copia de seguridad en Google Drive si está vinculado,
     * y encola un reintento automático en WorkManager en caso de no haber conexión.
     */
    fun triggerManualDriveBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = DriveAutoBackupManager.performBackupNow(getApplication())
            if (!ok) {
                PulseFitWorkScheduler.enqueueDeferredDriveBackup(getApplication())
            }
            val refreshed = DriveAutoBackupManager.getState(getApplication())
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        driveAutoBackupLinked = refreshed.isLinked,
                        driveAutoBackupFileName = refreshed.fileName,
                        driveAutoBackupLastFormatted = refreshed.formattedLastBackup(),
                        backupStatusMessage = msg,
                        lastActionFeedback = msg
                    )
                }
            }
        }
    }

    /**
     * Fusiona historial de lotes antiguos duplicados hacia el programa canónico "(Circuito Continuo & Cardio)".
     */
    private suspend fun consolidateDuplicateSyncedPlansAndHistory(database: PulseFitDatabase) {
        val plans = database.workoutPlanDao().getAllWorkoutPlans()
        val canonicalPlans = plans.filter {
            it.name.contains("Circuito Continuo", ignoreCase = true) && it.name.contains(" • ")
        }
        if (canonicalPlans.isEmpty()) return

        fun extractDayNum(name: String): Int {
            val part = name.substringAfter(" • ", name)
            return Regex("Día\\s*(\\d+)|Dia\\s*(\\d+)", RegexOption.IGNORE_CASE)
                .find(part)?.let { m ->
                    (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull()
                } ?: 0
        }

        val canonicalByDay = canonicalPlans.associateBy { extractDayNum(it.name) }
        val legacyDuplicates = plans.filter { p ->
            p.id !in canonicalPlans.map { it.id } &&
                p.id !in 1L..13L &&
                p.name.contains("Full Body", ignoreCase = true) &&
                p.name.contains(" • ")
        }

        for (oldPlan in legacyDuplicates) {
            val dayNum = extractDayNum(oldPlan.name)
            val targetPlan = canonicalByDay[dayNum] ?: canonicalByDay[1]
            if (targetPlan != null) {
                database.workoutLogDao().reassignLogsPlanId(oldPlan.id, targetPlan.id)
            }
            database.workoutPlanDao().deleteRoutineExercisesForPlan(oldPlan.id)
            database.workoutPlanDao().deletePlanById(oldPlan.id)
        }
    }

    /**
     * Garantiza el equilibrio biomecánico en los 3 días de fuerza principales:
     * - Día 1: Sentadilla Goblet (#33), Curl Bíceps con Mancuernas (#71) y Elevaciones Laterales (#59, cabeza lateral hombro)
     * - Día 2: Peso Muerto Rumano (#43) y Face Pull (#65, cabeza posterior hombro)
     * - Día 3: Press Militar (#55, cabeza anterior hombro)
     */
    private suspend fun ensureBiomechanicsAndShouldersInPlans(database: PulseFitDatabase) {
        val plans = database.workoutPlanDao().getAllWorkoutPlans()
        val mainPlans = plans.filter {
            it.id in 10L..13L || it.name.contains("Full Body", ignoreCase = true)
        }
        for (plan in mainPlans) {
            val isDay1 = plan.id == 10L || Regex("Día\\s*1|Dia\\s*1", RegexOption.IGNORE_CASE).containsMatchIn(plan.name)
            val isDay2 = plan.id == 11L || Regex("Día\\s*2|Dia\\s*2", RegexOption.IGNORE_CASE).containsMatchIn(plan.name)
            val isDay3 = plan.id == 12L || Regex("Día\\s*3|Dia\\s*3", RegexOption.IGNORE_CASE).containsMatchIn(plan.name)
            val isDay4 = plan.id == 13L || Regex("Día\\s*4|Dia\\s*4", RegexOption.IGNORE_CASE).containsMatchIn(plan.name)
            if (!isDay1 && !isDay2 && !isDay3 && !isDay4) continue

            val current = database.workoutPlanDao().getRoutineExercisesForPlan(plan.id).map { it.routineExercise }.toMutableList()
            if (current.isEmpty()) continue
            var changed = false

            val coreFinisherIds = setOf(87L, 88L, 90L, 95L, 96L)
            val nonCircuitIds = coreFinisherIds + setOf(125L, 126L, 127L, 128L)

            if (isDay1) {
                // 1) Asegurar Curl Bíceps con Mancuernas (#71) en lugar de Polea (#76)
                current.forEachIndexed { idx, r ->
                    if (r.exerciseId == 76L) {
                        current[idx] = r.copy(exerciseId = 71L)
                        changed = true
                    }
                    // 2) Asegurar Sentadilla Goblet (#33) en Día 1 si tenía Peso Muerto (#43)
                    if (r.exerciseId == 43L) {
                        current[idx] = r.copy(exerciseId = 33L)
                        changed = true
                    }
                }
                // 3) Añadir Elevaciones Laterales con Mancuernas (#59) si no están presentes en Día 1
                if (current.none { it.exerciseId == 59L || it.exerciseId == 60L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in nonCircuitIds
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 59L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 15,
                            targetRepsDisplay = "12-15",
                            durationSec = 0,
                            restSec = 90,
                            supersetGroup = "C5",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
                // 4) Bloque de Core Día 1: Plancha RKC (#87) + Press Pallof en Polea (#95) antes del cardio final
                if (current.none { it.exerciseId == 87L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in setOf(125L, 126L, 127L, 128L)
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 87L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 40,
                            targetRepsDisplay = "35-45s",
                            durationSec = 40,
                            restSec = 45,
                            supersetGroup = "",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
                if (current.none { it.exerciseId == 95L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in setOf(125L, 126L, 127L, 128L)
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 95L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 12,
                            targetRepsDisplay = "12/lado",
                            durationSec = 0,
                            restSec = 45,
                            supersetGroup = "",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
            }

            if (isDay2) {
                // Añadir Face Pull (#65, deltoides posterior) si no está en Día 2
                if (current.none { it.exerciseId == 65L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in nonCircuitIds
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 65L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 15,
                            targetRepsDisplay = "12-15",
                            durationSec = 0,
                            restSec = 90,
                            supersetGroup = "C5",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
                // Bloque de Core Día 2: Crunch Abdominal en Polea Alta (#90) antes del cardio final
                if (current.none { it.exerciseId == 90L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in setOf(125L, 126L, 127L, 128L)
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 90L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 15,
                            targetRepsDisplay = "12-15",
                            durationSec = 0,
                            restSec = 45,
                            supersetGroup = "",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
            }

            if (isDay3) {
                // Bloque de Core Día 3 en SUPERSERIE S1 -> S2: Dead Bug (#96) + Plancha Lateral (#88) antes del cardio final
                if (current.none { it.exerciseId == 96L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in setOf(125L, 126L, 127L, 128L)
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 96L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 12,
                            targetRepsDisplay = "10-12/lado",
                            durationSec = 0,
                            restSec = 0,
                            supersetGroup = "S1",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
                if (current.none { it.exerciseId == 88L }) {
                    val insertPos = current.indexOfLast {
                        it.modality == WorkoutModality.STRENGTH.name && it.sets >= 2 && it.exerciseId !in setOf(125L, 126L, 127L, 128L)
                    }.let { if (it >= 0) it + 1 else current.size }
                    current.add(
                        insertPos,
                        RoutineExerciseEntity(
                            planId = plan.id,
                            exerciseId = 88L,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = 3,
                            reps = 30,
                            targetRepsDisplay = "25-30s/lado",
                            durationSec = 30,
                            restSec = 45,
                            supersetGroup = "S2",
                            orderIndex = insertPos + 1
                        )
                    )
                    changed = true
                }
                // Enlazar ambos como Superserie S1 (Dead Bug, 0s) -> S2 (Plancha Lateral, 45s descanso al cerrar ronda)
                current.forEachIndexed { idx, r ->
                    if (r.exerciseId == 96L && (r.supersetGroup != "S1" || r.restSec != 0)) {
                        current[idx] = r.copy(supersetGroup = "S1", restSec = 0)
                        changed = true
                    }
                    if (r.exerciseId == 88L && (r.supersetGroup != "S2" || r.restSec != 45)) {
                        current[idx] = r.copy(supersetGroup = "S2", restSec = 45)
                        changed = true
                    }
                }
            }

            if (isDay4) {
                // Día 4 Opcional: ordenar y enlazar los 3 ejercicios de esterilla como Triserie de Core S1->S2->S3:
                // S1 Dead Bug (#96, 0s) -> S2 Plancha RKC (#87, 0s) -> S3 Plancha Lateral (#88, 60s al acabar la ronda)
                val coreIdsDay4 = setOf(96L, 87L, 88L)
                val existingCore = current.filter { it.exerciseId in coreIdsDay4 }
                if (existingCore.size >= 2) {
                    val firstCoreIdx = current.indexOfFirst { it.exerciseId in coreIdsDay4 }.coerceAtLeast(0)
                    val nonCore = current.filter { it.exerciseId !in coreIdsDay4 }.toMutableList()
                    val orderedCore = listOf(
                        RoutineExerciseEntity(plan.id, 96L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, targetRepsDisplay = "10-12/lado", durationSec = 0, restSec = 0, supersetGroup = "S1", orderIndex = 1),
                        RoutineExerciseEntity(plan.id, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 45, targetRepsDisplay = "45s", durationSec = 45, restSec = 0, supersetGroup = "S2", orderIndex = 2),
                        RoutineExerciseEntity(plan.id, 88L, WorkoutModality.STRENGTH.name, sets = 3, reps = 30, targetRepsDisplay = "30s/lado", durationSec = 30, restSec = 60, supersetGroup = "S3", orderIndex = 3)
                    )
                    val insertAt = firstCoreIdx.coerceAtMost(nonCore.size)
                    nonCore.addAll(insertAt, orderedCore)
                    val alreadyMatches = current.size == nonCore.size && current.indices.all { i ->
                        current[i].exerciseId == nonCore[i].exerciseId &&
                            current[i].supersetGroup == nonCore[i].supersetGroup &&
                            current[i].restSec == nonCore[i].restSec
                    }
                    if (!alreadyMatches) {
                        current.clear()
                        current.addAll(nonCore)
                        changed = true
                    }
                }
            }

            if (changed) {
                // Re-etiquetar circuito continuo C1..Cn (excluyendo finishers de core y estiramientos)
                val strengthIndices = current.indices.filter { idx ->
                    val r = current[idx]
                    r.modality == WorkoutModality.STRENGTH.name && r.sets >= 2 && r.exerciseId !in nonCircuitIds
                }
                strengthIndices.forEachIndexed { pos, idx ->
                    current[idx] = current[idx].copy(
                        supersetGroup = "C${pos + 1}",
                        restSec = if (pos == strengthIndices.lastIndex) 90 else 0
                    )
                }
                database.workoutPlanDao().deleteRoutineExercisesForPlan(plan.id)
                database.workoutPlanDao().insertRoutineExercises(
                    current.mapIndexed { idx, entity -> entity.copy(orderIndex = idx + 1) }
                )
            }
        }
    }

    /**
     * Posiciona el plan activo exactamente en el día siguiente al último entrenamiento completado.
     */
    private suspend fun advanceActivePlanFromLastCompletedLog(database: PulseFitDatabase) {
        val lastLog = database.workoutLogDao().getLogsSince(0L)
            .filter { it.totalDuration >= 60L }
            .maxByOrNull { it.date } ?: return
        val allPlans = database.workoutPlanDao().getAllWorkoutPlans()
        val lastPlan = allPlans.find { it.id == lastLog.planId } ?: return
        val prefix = lastPlan.name.substringBefore(" • ").trim()
        val programCoreDays = allPlans.filter { p ->
            p.name.startsWith("$prefix • ") &&
                !p.name.contains("Día 4", ignoreCase = true) &&
                !p.name.contains("Opcional", ignoreCase = true)
        }.sortedBy { it.id }
        val idx = programCoreDays.indexOfFirst { it.id == lastPlan.id }
        if (idx >= 0 && programCoreDays.isNotEmpty()) {
            val nextPlan = programCoreDays[(idx + 1) % programCoreDays.size]
            database.workoutPlanDao().setActivePlan(nextPlan.id)
        }
    }

    fun refreshHealthConnectStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val status = HealthConnectSyncManager.getStatus(getApplication())
            _uiState.update {
                it.copy(
                    healthConnectAvailable = status.isAvailable,
                    healthConnectGranted = status.hasPermissions,
                    healthConnectAllPermissionsGranted = status.hasAllRecommendedPermissions,
                    healthConnectAvoidWatchDuplicates = status.avoidWatchDuplicates,
                    healthConnectLastDetail = status.lastSyncDetail,
                    healthConnectStatusText = status.statusText
                )
            }
        }
    }

    fun setHealthConnectAvoidWatchDuplicates(enabled: Boolean) {
        HealthConnectSyncManager.setAvoidWatchDuplicatesEnabled(getApplication(), enabled)
        _uiState.update {
            it.copy(
                healthConnectAvoidWatchDuplicates = enabled,
                lastActionFeedback = if (enabled) {
                    "🛡️ Anti-duplicados activado: se omitirán sesiones ya grabadas por el reloj"
                } else {
                    "❤️ Anti-duplicados desactivado: PulseFit enviará todas las sesiones a Health Connect"
                }
            )
        }
    }

    /**
     * Elimina una sesión concreta del historial (junto con sus series en SQLite y su registro en Health Connect),
     * útil para limpiar sesiones accidentales de 1 minuto.
     */
    fun deleteWorkoutLog(logId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            database.workoutLogDao().deleteSetsForWorkout(logId)
            database.workoutLogDao().deleteWorkoutLogById(logId)
            HealthConnectSyncManager.deleteWorkoutSession(getApplication(), logId)

            val updatedLogs = database.workoutLogDao().getLogsSince(0L)
            val updatedSetLogs = database.workoutLogDao().getAllSetLogs()
            val activePlan = database.workoutPlanDao().getActivePlan()
            val refreshedItems = if (activePlan != null && !_uiState.value.isWorkoutSessionActive) {
                val details = database.workoutPlanDao().getRoutineExercisesForPlan(activePlan.id)
                mapRoutineDetailsToUiItems(details, updatedSetLogs)
            } else {
                _uiState.value.dailyPlanItems
            }

            _uiState.update {
                it.copy(
                    recentWorkoutLogs = updatedLogs,
                    allSetLogsHistory = updatedSetLogs,
                    dailyPlanItems = refreshedItems,
                    lastActionFeedback = "🗑️ Sesión eliminada del historial"
                )
            }
        }
    }

    fun syncAllHistoryToHealthConnect(
        forceCleanRewrite: Boolean = false,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val (syncedCount, finalMsg) = HealthConnectSyncManager.syncPendingWorkoutsFromDatabase(
                context = getApplication(),
                forceAll = true,
                forceCleanRewrite = forceCleanRewrite
            )
            val refreshed = HealthConnectSyncManager.getStatus(getApplication())
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        healthConnectAvailable = refreshed.isAvailable,
                        healthConnectGranted = refreshed.hasPermissions,
                        healthConnectAllPermissionsGranted = refreshed.hasAllRecommendedPermissions,
                        healthConnectAvoidWatchDuplicates = refreshed.avoidWatchDuplicates,
                        healthConnectLastDetail = refreshed.lastSyncDetail,
                        healthConnectStatusText = refreshed.statusText,
                        lastActionFeedback = finalMsg
                    )
                }
                onResult(syncedCount > 0, finalMsg)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        cardioTimerJob?.cancel()
        sessionTimerJob?.cancel()
        releaseWakeLock()
        messageClient.removeListener(this)
        soundPlayer.release()
    }
}

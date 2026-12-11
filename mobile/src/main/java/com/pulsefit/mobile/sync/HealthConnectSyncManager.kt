package com.pulsefit.mobile.sync

import android.content.Context
import android.content.Intent
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import com.pulsefit.core.data.local.PulseFitDatabase
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

data class HealthConnectStatus(
    val isAvailable: Boolean = false,
    val hasPermissions: Boolean = false,
    val statusText: String = "Comprobando..."
)

/**
 * Integración oficial con Android Health Connect para sincronizar automáticamente
 * entrenamientos, calorías y pulso cardíaco con Samsung Health (y Google Fit).
 *
 * v1.3.0:
 * - Usa EXERCISE_TYPE_WEIGHTLIFTING para que Samsung Health lo muestre como Pesas/Gimnasio
 *   en lugar de «Otro entrenamiento».
 * - Usa clientRecordVersion incremental para forzar notificación de cambios hacia Samsung Health.
 * - Incluye sincronización automática de sesiones pendientes (usada por WorkManager y al arrancar).
 */
object HealthConnectSyncManager {

    private const val PREFS_NAME = "pulsefit_hc_sync_prefs"
    private const val KEY_SYNCED_SIGNATURES = "synced_workout_signatures"

    val REQUIRED_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class)
    )

    fun isSdkAvailable(context: Context): Boolean {
        return runCatching {
            HealthConnectClient.getSdkStatus(context.applicationContext) == HealthConnectClient.SDK_AVAILABLE
        }.getOrDefault(false)
    }

    suspend fun getStatus(context: Context): HealthConnectStatus {
        val appCtx = context.applicationContext
        val status = runCatching { HealthConnectClient.getSdkStatus(appCtx) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)
        if (status != HealthConnectClient.SDK_AVAILABLE) {
            return HealthConnectStatus(
                isAvailable = false,
                hasPermissions = false,
                statusText = "Health Connect no disponible en este dispositivo"
            )
        }
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appCtx)
            val granted = client.permissionController.getGrantedPermissions()
            val allGranted = granted.containsAll(REQUIRED_PERMISSIONS)
            HealthConnectStatus(
                isAvailable = true,
                hasPermissions = allGranted,
                statusText = if (allGranted) {
                    "Conectado • Sincronización automática activa con Samsung Health"
                } else {
                    "Pulsa Conectar para enviar entrenamientos automáticamente a Samsung Health"
                }
            )
        }.getOrElse {
            HealthConnectStatus(
                isAvailable = false,
                hasPermissions = false,
                statusText = "Error comprobando Health Connect"
            )
        }
    }

    fun openHealthConnectSettings(context: Context) {
        runCatching {
            val intent = Intent("android.health.connect.action.HEALTH_HOME_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val fallback = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
        }
    }

    private fun signatureFor(workoutLogId: Long, durationSeconds: Long): String {
        return "${workoutLogId}_${durationSeconds}_v13_wl"
    }

    private fun markSignatureSynced(context: Context, signature: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SYNCED_SIGNATURES, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(signature)
        prefs.edit().putStringSet(KEY_SYNCED_SIGNATURES, current).apply()
    }

    fun clearSyncedMarker(context: Context, workoutLogId: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SYNCED_SIGNATURES, emptySet())
            ?.filterNot { it.startsWith("${workoutLogId}_") }
            ?.toSet() ?: emptySet()
        prefs.edit().putStringSet(KEY_SYNCED_SIGNATURES, current).apply()
    }

    private fun isSignatureSynced(context: Context, signature: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SYNCED_SIGNATURES, emptySet())?.contains(signature) == true
    }

    /**
     * Escribe una sesión completa de entrenamiento en Android Health Connect (visible en Samsung Health).
     * Usa `clientRecordId` estable + `clientRecordVersion` actual para actualizar en sitio sin duplicados.
     */
    suspend fun writeWorkoutSession(
        context: Context,
        workoutLogId: Long,
        title: String,
        notes: String,
        endTimeMillis: Long,
        durationSeconds: Long,
        caloriesKcal: Int,
        avgHeartRateBpm: Int?
    ): Pair<Boolean, String> {
        val appCtx = context.applicationContext
        if (!isSdkAvailable(appCtx)) {
            return false to "Health Connect no disponible"
        }
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appCtx)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(REQUIRED_PERMISSIONS)) {
                return false to "Falta conceder permisos en Health Connect (Perfil)"
            }

            val safeDuration = durationSeconds.coerceAtLeast(60L)
            val endInstant = Instant.ofEpochMilli(endTimeMillis)
            val startInstant = endInstant.minusSeconds(safeDuration)
            val zoneOffset = ZoneId.systemDefault().rules.getOffset(endInstant)
            val recordVersion = System.currentTimeMillis()

            val records = mutableListOf<androidx.health.connect.client.records.Record>()

            records.add(
                ExerciseSessionRecord(
                    startTime = startInstant,
                    startZoneOffset = zoneOffset,
                    endTime = endInstant,
                    endZoneOffset = zoneOffset,
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
                    title = title,
                    notes = notes,
                    metadata = Metadata(
                        clientRecordId = "pulsefit_workout_$workoutLogId",
                        clientRecordVersion = recordVersion
                    )
                )
            )

            if (caloriesKcal > 0) {
                records.add(
                    TotalCaloriesBurnedRecord(
                        startTime = startInstant,
                        startZoneOffset = zoneOffset,
                        endTime = endInstant,
                        endZoneOffset = zoneOffset,
                        energy = Energy.kilocalories(caloriesKcal.toDouble()),
                        metadata = Metadata(
                            clientRecordId = "pulsefit_kcal_$workoutLogId",
                            clientRecordVersion = recordVersion
                        )
                    )
                )
            }

            if (avgHeartRateBpm != null && avgHeartRateBpm in 40..220) {
                val midInstant = startInstant.plusSeconds(safeDuration / 2L)
                records.add(
                    HeartRateRecord(
                        startTime = startInstant,
                        startZoneOffset = zoneOffset,
                        endTime = endInstant,
                        endZoneOffset = zoneOffset,
                        samples = listOf(
                            HeartRateRecord.Sample(time = startInstant, beatsPerMinute = avgHeartRateBpm.toLong()),
                            HeartRateRecord.Sample(time = midInstant, beatsPerMinute = avgHeartRateBpm.toLong()),
                            HeartRateRecord.Sample(time = endInstant, beatsPerMinute = avgHeartRateBpm.toLong())
                        ),
                        metadata = Metadata(
                            clientRecordId = "pulsefit_hr_$workoutLogId",
                            clientRecordVersion = recordVersion
                        )
                    )
                )
            }

            client.insertRecords(records)
            markSignatureSynced(appCtx, signatureFor(workoutLogId, safeDuration))
            true to "❤️ Sincronizado automáticamente con Samsung Health"
        }.getOrElse { e ->
            false to "⚠️ No se pudo sincronizar con Health Connect: ${e.message ?: "error"}"
        }
    }

    /**
     * Elimina de Health Connect los registros asociados a una sesión borrada del historial.
     */
    suspend fun deleteWorkoutSession(context: Context, workoutLogId: Long) {
        val appCtx = context.applicationContext
        clearSyncedMarker(appCtx, workoutLogId)
        if (!isSdkAvailable(appCtx)) return
        runCatching {
            val client = HealthConnectClient.getOrCreate(appCtx)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(REQUIRED_PERMISSIONS)) return
            client.deleteRecords(
                recordType = ExerciseSessionRecord::class,
                recordIdsList = emptyList(),
                clientRecordIdsList = listOf("pulsefit_workout_$workoutLogId")
            )
            client.deleteRecords(
                recordType = TotalCaloriesBurnedRecord::class,
                recordIdsList = emptyList(),
                clientRecordIdsList = listOf("pulsefit_kcal_$workoutLogId")
            )
            client.deleteRecords(
                recordType = HeartRateRecord::class,
                recordIdsList = emptyList(),
                clientRecordIdsList = listOf("pulsefit_hr_$workoutLogId")
            )
        }
    }

    /**
     * Sincroniza automáticamente todas las sesiones de Room pendientes (o todas si forceAll = true).
     * Llamado por WorkManager en segundo plano, al finalizar sesión y al abrir la app.
     */
    suspend fun syncPendingWorkoutsFromDatabase(
        context: Context,
        forceAll: Boolean = false
    ): Pair<Int, String> {
        val appCtx = context.applicationContext
        val status = getStatus(appCtx)
        if (!status.isAvailable || !status.hasPermissions) {
            return 0 to status.statusText
        }

        val db = PulseFitDatabase.getInstance(appCtx)
        val logs = db.workoutLogDao().getLogsSince(0L).filter { it.totalDuration >= 60L }
        if (logs.isEmpty()) return 0 to "No hay sesiones completadas para sincronizar aún"

        val allSets = db.workoutLogDao().getAllSetLogs()
        val allPlans = db.workoutPlanDao().getAllWorkoutPlans()
        val allEx = db.exerciseDao().getAllExercises()

        var syncedCount = 0
        var lastError = ""

        for (log in logs) {
            val sig = signatureFor(log.id, log.totalDuration)
            if (!forceAll && isSignatureSynced(appCtx, sig)) continue

            val sets = allSets.filter { it.workoutLogId == log.id }
            val volKg = sets.sumOf { s ->
                val name = allEx.find { it.id == s.exerciseId }?.name.orEmpty()
                (s.weightKg * s.repsCompleted * ActiveWorkoutViewModel.volumeMultiplierForExercise(s.exerciseId, name)).toDouble()
            }.toLong()
            val volLabel = if (volKg >= 1000L) String.format(Locale.getDefault(), "%.1ft", volKg / 1000.0) else "${volKg}kg"
            val planTitle = allPlans.find { it.id == log.planId }?.name?.substringAfter(" • ") ?: "Entrenamiento"
            val estKcal = ((log.totalDuration / 60.0) * 6.5).roundToInt().coerceAtLeast(80)

            val (ok, msg) = writeWorkoutSession(
                context = appCtx,
                workoutLogId = log.id,
                title = "PulseFit • $planTitle",
                notes = "Volumen: $volLabel • ${sets.size} series",
                endTimeMillis = log.date,
                durationSeconds = log.totalDuration,
                caloriesKcal = estKcal,
                avgHeartRateBpm = log.avgHeartRate
            )
            if (ok) syncedCount++ else lastError = msg
        }

        val msg = when {
            syncedCount > 0 -> "❤️ $syncedCount ${if (syncedCount == 1) "sesión sincronizada" else "sesiones sincronizadas"} con Samsung Health"
            lastError.isNotBlank() -> lastError
            else -> "❤️ Todas tus sesiones ya están sincronizadas con Samsung Health"
        }
        return syncedCount to msg
    }
}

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
import java.time.Instant
import java.time.ZoneId

data class HealthConnectStatus(
    val isAvailable: Boolean = false,
    val hasPermissions: Boolean = false,
    val statusText: String = "Comprobando..."
)

/**
 * Integración oficial con Android Health Connect para sincronizar automáticamente
 * entrenamientos, calorías y pulso cardíaco con Samsung Health (y Google Fit).
 */
object HealthConnectSyncManager {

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
                    "Conectado • Sincroniza automáticamente con Samsung Health"
                } else {
                    "Pulsa Conectar para enviar entrenamientos a Samsung Health"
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

    /**
     * Escribe una sesión completa de entrenamiento en Android Health Connect (visible en Samsung Health).
     * Usa `clientRecordId` estable por workoutLogId para evitar duplicados al resincronizar.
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

            val records = mutableListOf<androidx.health.connect.client.records.Record>()

            records.add(
                ExerciseSessionRecord(
                    startTime = startInstant,
                    startZoneOffset = zoneOffset,
                    endTime = endInstant,
                    endZoneOffset = zoneOffset,
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                    title = title,
                    notes = notes,
                    metadata = Metadata(clientRecordId = "pulsefit_workout_$workoutLogId")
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
                        metadata = Metadata(clientRecordId = "pulsefit_kcal_$workoutLogId")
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
                        metadata = Metadata(clientRecordId = "pulsefit_hr_$workoutLogId")
                    )
                )
            }

            client.insertRecords(records)
            true to "❤️ Sincronizado con Samsung Health (Health Connect)"
        }.getOrElse { e ->
            false to "⚠️ No se pudo sincronizar con Health Connect: ${e.message ?: "error"}"
        }
    }
}

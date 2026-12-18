package com.pulsefit.mobile.sync

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import com.pulsefit.core.data.local.PulseFitDatabase
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

data class HealthConnectStatus(
    val isAvailable: Boolean = false,
    val hasPermissions: Boolean = false,
    val hasAllRecommendedPermissions: Boolean = false,
    val verifiedSessionsCount: Int = 0,
    val avoidWatchDuplicates: Boolean = false,
    val lastSyncDetail: String = "",
    val statusText: String = "Comprobando..."
)

/**
 * Integración oficial con Android Health Connect para sincronizar automáticamente
 * entrenamientos, calorías activas/totales y pulso cardíaco con Samsung Health.
 *
 * v1.3.3:
 * - Usa Metadata completo con `Device` + `RECORDING_METHOD_ACTIVELY_RECORDED` (exigido por Health Connect 1.1+ / Samsung Health).
 * - Escribe `ExerciseSessionRecord` por separado de `ActiveCaloriesBurnedRecord`, `TotalCaloriesBurnedRecord` y `HeartRateRecord`
 *   para que un fallo o permiso ausente en un dato secundario NUNCA bloquee la sesión principal.
 * - Usa `READ_EXERCISE` para verificar cuántas sesiones de PulseFit existen realmente en Health Connect
 *   y detectar/evitar duplicados con entrenamientos auto-detectados por Galaxy Watch / Samsung Health.
 * - Incluye modo «Reenviar historial limpio» que limpia IDs heredados (`pulsefit_workout_*`) y reescribe
 *   con `pulsefit_session_v2_*` para destrabar el puente Health Connect -> Samsung Health.
 */
object HealthConnectSyncManager {

    private const val TAG = "PulseFitHC"
    private const val PREFS_NAME = "pulsefit_hc_sync_prefs"
    private const val KEY_SYNCED_SIGNATURES = "synced_workout_signatures"
    private const val KEY_AVOID_WATCH_DUPLICATES = "avoid_watch_duplicates"
    private const val KEY_LAST_SYNC_DETAIL = "last_sync_detail"
    private const val KEY_HR_SAMPLES_PREFIX = "hr_samples_log_"

    fun saveRealHeartRateSamplesForLog(context: Context, workoutLogId: Long, samples: List<Pair<Long, Int>>) {
        if (samples.size < 3) return
        val encoded = samples
            .filter { (_, bpm) -> bpm in 40..220 }
            .sortedBy { it.first }
            .joinToString(",") { (ts, bpm) -> "$ts:$bpm" }
        if (encoded.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_HR_SAMPLES_PREFIX$workoutLogId", encoded).apply()
    }

    fun loadRealHeartRateSamplesForLog(context: Context, workoutLogId: Long): List<Pair<Long, Int>> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_HR_SAMPLES_PREFIX$workoutLogId", null) ?: return emptyList()
        return raw.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val ts = parts[0].toLongOrNull()
                val bpm = parts[1].toIntOrNull()
                if (ts != null && bpm != null && bpm in 40..220) ts to bpm else null
            } else null
        }.sortedBy { it.first }
    }

    fun deleteRealHeartRateSamplesForLog(context: Context, workoutLogId: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("$KEY_HR_SAMPLES_PREFIX$workoutLogId").apply()
    }

    val CORE_REQUIRED_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class)
    )

    val REQUIRED_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class)
    )

    fun isSdkAvailable(context: Context): Boolean {
        return runCatching {
            HealthConnectClient.getSdkStatus(context.applicationContext) == HealthConnectClient.SDK_AVAILABLE
        }.getOrDefault(false)
    }

    fun isAvoidWatchDuplicatesEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AVOID_WATCH_DUPLICATES, false)
    }

    fun setAvoidWatchDuplicatesEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AVOID_WATCH_DUPLICATES, enabled).apply()
    }

    private fun saveLastSyncDetail(context: Context, detail: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_SYNC_DETAIL, detail).apply()
    }

    private fun getLastSyncDetail(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_SYNC_DETAIL, "") ?: ""
    }

    private fun buildMetadata(clientRecordId: String, recordVersion: Long): Metadata {
        return Metadata(
            clientRecordId = clientRecordId,
            clientRecordVersion = recordVersion,
            device = Device(
                manufacturer = Build.MANUFACTURER.ifBlank { "Android" },
                model = Build.MODEL.ifBlank { "Phone" },
                type = Device.TYPE_PHONE
            ),
            recordingMethod = Metadata.RECORDING_METHOD_ACTIVELY_RECORDED
        )
    }

    suspend fun getStatus(context: Context): HealthConnectStatus {
        val appCtx = context.applicationContext
        val avoidDup = isAvoidWatchDuplicatesEnabled(appCtx)
        val lastDetail = getLastSyncDetail(appCtx)
        val status = runCatching { HealthConnectClient.getSdkStatus(appCtx) }
            .getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)
        if (status != HealthConnectClient.SDK_AVAILABLE) {
            return HealthConnectStatus(
                isAvailable = false,
                hasPermissions = false,
                hasAllRecommendedPermissions = false,
                avoidWatchDuplicates = avoidDup,
                lastSyncDetail = lastDetail,
                statusText = "Health Connect no disponible en este dispositivo"
            )
        }
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appCtx)
            val granted = client.permissionController.getGrantedPermissions()
            val hasCore = granted.containsAll(CORE_REQUIRED_PERMISSIONS)
            val hasAll = granted.containsAll(REQUIRED_PERMISSIONS)
            val canReadExercise = granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))

            val verifiedCount = if (hasCore && canReadExercise) {
                runCatching {
                    val now = Instant.now()
                    val resp = client.readRecords(
                        ReadRecordsRequest(
                            recordType = ExerciseSessionRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(now.minus(120, ChronoUnit.DAYS), now)
                        )
                    )
                    resp.records.count { it.metadata.dataOrigin.packageName == appCtx.packageName }
                }.getOrDefault(0)
            } else {
                0
            }

            val statusLabel = when {
                !hasCore -> "Pulsa Conectar para enviar entrenamientos a Samsung Health"
                !hasAll -> "Conectado (faltan permisos de lectura/calorías activas — pulsa Actualizar permisos)"
                verifiedCount > 0 -> "Conectado • $verifiedCount ${if (verifiedCount == 1) "sesión verificada" else "sesiones verificadas"} en Health Connect"
                else -> "Conectado • Pulsa «Sincronizar» o «Reenviar todo» para subir tus sesiones"
            }

            HealthConnectStatus(
                isAvailable = true,
                hasPermissions = hasCore,
                hasAllRecommendedPermissions = hasAll,
                verifiedSessionsCount = verifiedCount,
                avoidWatchDuplicates = avoidDup,
                lastSyncDetail = lastDetail,
                statusText = statusLabel
            )
        }.getOrElse { e ->
            Log.e(TAG, "Error getting Health Connect status", e)
            HealthConnectStatus(
                isAvailable = false,
                hasPermissions = false,
                hasAllRecommendedPermissions = false,
                avoidWatchDuplicates = avoidDup,
                lastSyncDetail = e.message ?: "",
                statusText = "Error comprobando Health Connect: ${e.message ?: "desconocido"}"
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
        return "${workoutLogId}_${durationSeconds}_v135_realhr"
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

    private fun clearAllSyncedMarkers(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_SYNCED_SIGNATURES).apply()
    }

    private fun isSignatureSynced(context: Context, signature: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SYNCED_SIGNATURES, emptySet())?.contains(signature) == true
    }

    /**
     * Comprueba si ya existe una sesión externa (p. ej. auto-detectada por Galaxy Watch / Samsung Health)
     * que se solape significativamente con el rango [startInstant, endInstant].
     */
    private suspend fun findOverlappingExternalWorkout(
        client: HealthConnectClient,
        ownPackageName: String,
        startInstant: Instant,
        endInstant: Instant
    ): ExerciseSessionRecord? {
        return runCatching {
            val resp = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        startInstant.minus(5, ChronoUnit.MINUTES),
                        endInstant.plus(5, ChronoUnit.MINUTES)
                    )
                )
            )
            val sessionSec = ChronoUnit.SECONDS.between(startInstant, endInstant).coerceAtLeast(60L)
            resp.records.firstOrNull { ext ->
                if (ext.metadata.dataOrigin.packageName == ownPackageName) return@firstOrNull false
                val overlapStart = maxOf(startInstant, ext.startTime)
                val overlapEnd = minOf(endInstant, ext.endTime)
                val overlapSec = ChronoUnit.SECONDS.between(overlapStart, overlapEnd)
                overlapSec >= 600L || overlapSec >= (sessionSec * 0.35).toLong()
            }
        }.getOrNull()
    }

    /**
     * Escribe una sesión completa de entrenamiento en Android Health Connect (visible en Samsung Health).
     * Escribe primero el ExerciseSessionRecord con Metadata oficial y después calorías/pulso en llamadas
     * independientes para que ningún error secundario bloquee el entrenamiento.
     */
    suspend fun writeWorkoutSession(
        context: Context,
        workoutLogId: Long,
        title: String,
        notes: String,
        endTimeMillis: Long,
        durationSeconds: Long,
        caloriesKcal: Int,
        avgHeartRateBpm: Int?,
        realHeartRateSamples: List<Pair<Long, Int>> = emptyList(),
        forceCleanRewrite: Boolean = false
    ): Pair<Boolean, String> {
        val appCtx = context.applicationContext
        if (!isSdkAvailable(appCtx)) {
            return false to "Health Connect no disponible"
        }
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appCtx)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(CORE_REQUIRED_PERMISSIONS)) {
                val err = "Falta permiso de Ejercicio en Health Connect (Perfil → Conectar)"
                saveLastSyncDetail(appCtx, err)
                return false to err
            }

            val safeDuration = durationSeconds.coerceAtLeast(60L)
            val nowInstant = Instant.now().minusSeconds(1)
            val rawEnd = Instant.ofEpochMilli(endTimeMillis)
            val endInstant = if (rawEnd.isAfter(nowInstant)) nowInstant else rawEnd
            val startInstant = endInstant.minusSeconds(safeDuration)
            val zoneOffset = ZoneId.systemDefault().rules.getOffset(endInstant)
            val recordVersion = System.currentTimeMillis()

            val canReadExercise = granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))
            val overlappingExternal = if (canReadExercise) {
                findOverlappingExternalWorkout(client, appCtx.packageName, startInstant, endInstant)
            } else null

            if (overlappingExternal != null && isAvoidWatchDuplicatesEnabled(appCtx)) {
                markSignatureSynced(appCtx, signatureFor(workoutLogId, safeDuration))
                val msg = "⏭️ Sesión omitida para evitar duplicado (ya registrada por el reloj/Samsung Health)"
                saveLastSyncDetail(appCtx, msg)
                return true to msg
            }

            // Limpiar posibles registros antiguos con el ID heredado de v1.2/v1.3.0 para evitar bloqueos o duplicados
            runCatching {
                client.deleteRecords(
                    recordType = ExerciseSessionRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = listOf("pulsefit_workout_$workoutLogId")
                )
                if (forceCleanRewrite) {
                    client.deleteRecords(
                        recordType = ExerciseSessionRecord::class,
                        recordIdsList = emptyList(),
                        clientRecordIdsList = listOf("pulsefit_session_v2_$workoutLogId")
                    )
                }
            }

            // 1. Sesión principal (OBLIGATORIA)
            val sessionRecord = ExerciseSessionRecord(
                startTime = startInstant,
                startZoneOffset = zoneOffset,
                endTime = endInstant,
                endZoneOffset = zoneOffset,
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
                title = title,
                notes = notes,
                metadata = buildMetadata("pulsefit_session_v2_$workoutLogId", recordVersion)
            )
            client.insertRecords(listOf(sessionRecord))

            // 2. Calorías activas (Samsung Health suma Active + Total si se envían ambos, duplicando kcal)
            val hasActiveKcalPerm = granted.contains(HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class))
            val hasTotalKcalPerm = granted.contains(HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class))
            if (caloriesKcal > 0 && hasActiveKcalPerm) {
                // Borrar posibles TotalCaloriesBurnedRecord antiguos para evitar que Samsung Health los sume (×2)
                if (hasTotalKcalPerm) {
                    runCatching {
                        client.deleteRecords(
                            recordType = TotalCaloriesBurnedRecord::class,
                            recordIdsList = emptyList(),
                            clientRecordIdsList = listOf("pulsefit_kcal_$workoutLogId", "pulsefit_kcal_v2_$workoutLogId")
                        )
                    }
                }
                runCatching {
                    client.insertRecords(
                        listOf(
                            ActiveCaloriesBurnedRecord(
                                startTime = startInstant,
                                startZoneOffset = zoneOffset,
                                endTime = endInstant,
                                endZoneOffset = zoneOffset,
                                energy = Energy.kilocalories(caloriesKcal.toDouble()),
                                metadata = buildMetadata("pulsefit_act_kcal_v2_$workoutLogId", recordVersion)
                            )
                        )
                    )
                }.onFailure { Log.w(TAG, "ActiveCalories write skipped: ${it.message}") }
            } else if (caloriesKcal > 0 && hasTotalKcalPerm) {
                // Fallback solo si el usuario no concedió permiso de calorías activas
                runCatching {
                    client.insertRecords(
                        listOf(
                            TotalCaloriesBurnedRecord(
                                startTime = startInstant,
                                startZoneOffset = zoneOffset,
                                endTime = endInstant,
                                endZoneOffset = zoneOffset,
                                energy = Energy.kilocalories(caloriesKcal.toDouble()),
                                metadata = buildMetadata("pulsefit_kcal_v2_$workoutLogId", recordVersion)
                            )
                        )
                    )
                }.onFailure { Log.w(TAG, "TotalCalories write skipped: ${it.message}") }
            }

            // 3. Pulso cardíaco: SOLO escribir muestras REALES con timestamp real del reloj.
            // Nunca inventar ni repetir una línea plana de avgHeartRate (que falsea media y máxima en Samsung Health).
            if (granted.contains(HealthPermission.getWritePermission(HeartRateRecord::class))) {
                runCatching {
                    val sourceSamples = if (realHeartRateSamples.isNotEmpty()) {
                        realHeartRateSamples
                    } else {
                        loadRealHeartRateSamplesForLog(appCtx, workoutLogId)
                    }
                    val validRealSamples = sourceSamples
                        .filter { (ts, bpm) ->
                            bpm in 40..220 &&
                                !Instant.ofEpochMilli(ts).isBefore(startInstant) &&
                                !Instant.ofEpochMilli(ts).isAfter(endInstant)
                        }
                        .sortedBy { it.first }
                        .distinctBy { it.first / 1000L }
                        .map { (ts, bpm) ->
                            HeartRateRecord.Sample(
                                time = Instant.ofEpochMilli(ts),
                                beatsPerMinute = bpm.toLong()
                            )
                        }

                    // Limpiar siempre registros sintéticos antiguos
                    client.deleteRecords(
                        recordType = HeartRateRecord::class,
                        recordIdsList = emptyList(),
                        clientRecordIdsList = listOf("pulsefit_hr_$workoutLogId", "pulsefit_hr_v2_$workoutLogId")
                    )

                    if (validRealSamples.size >= 5) {
                        client.insertRecords(
                            listOf(
                                HeartRateRecord(
                                    startTime = startInstant,
                                    startZoneOffset = zoneOffset,
                                    endTime = endInstant,
                                    endZoneOffset = zoneOffset,
                                    samples = validRealSamples,
                                    metadata = buildMetadata("pulsefit_hr_v2_$workoutLogId", recordVersion)
                                )
                            )
                        )
                    }
                }.onFailure { Log.w(TAG, "HeartRate write skipped: ${it.message}") }
            }

            markSignatureSynced(appCtx, signatureFor(workoutLogId, safeDuration))
            val overlapNote = if (overlappingExternal != null) {
                " (⚠️ el reloj también grabó una sesión a esa hora)"
            } else ""
            val okMsg = "❤️ Guardado en Health Connect$overlapNote"
            saveLastSyncDetail(appCtx, okMsg)
            true to okMsg
        }.getOrElse { e ->
            Log.e(TAG, "Health Connect writeWorkoutSession failed", e)
            val errMsg = "⚠️ Error Health Connect: ${e.javaClass.simpleName}: ${e.message ?: "fallo de escritura"}"
            saveLastSyncDetail(appCtx, errMsg)
            false to errMsg
        }
    }

    /**
     * Elimina de Health Connect los registros asociados a una sesión borrada del historial.
     */
    suspend fun deleteWorkoutSession(context: Context, workoutLogId: Long) {
        val appCtx = context.applicationContext
        clearSyncedMarker(appCtx, workoutLogId)
        deleteRealHeartRateSamplesForLog(appCtx, workoutLogId)
        if (!isSdkAvailable(appCtx)) return
        runCatching {
            val client = HealthConnectClient.getOrCreate(appCtx)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(CORE_REQUIRED_PERMISSIONS)) return
            runCatching {
                client.deleteRecords(
                    recordType = ExerciseSessionRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = listOf("pulsefit_workout_$workoutLogId", "pulsefit_session_v2_$workoutLogId")
                )
            }
            runCatching {
                client.deleteRecords(
                    recordType = ActiveCaloriesBurnedRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = listOf("pulsefit_act_kcal_v2_$workoutLogId")
                )
            }
            runCatching {
                client.deleteRecords(
                    recordType = TotalCaloriesBurnedRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = listOf("pulsefit_kcal_$workoutLogId", "pulsefit_kcal_v2_$workoutLogId")
                )
            }
            runCatching {
                client.deleteRecords(
                    recordType = HeartRateRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = listOf("pulsefit_hr_$workoutLogId", "pulsefit_hr_v2_$workoutLogId")
                )
            }
        }
    }

    /**
     * Sincroniza todas las sesiones de Room pendientes (o todas si forceAll = true).
     * Cuando `forceCleanRewrite = true` limpia las firmas y reescribe cada sesión con ID v2 limpio.
     */
    suspend fun syncPendingWorkoutsFromDatabase(
        context: Context,
        forceAll: Boolean = false,
        forceCleanRewrite: Boolean = false
    ): Pair<Int, String> {
        val appCtx = context.applicationContext
        val status = getStatus(appCtx)
        if (!status.isAvailable || !status.hasPermissions) {
            return 0 to status.statusText
        }

        if (forceCleanRewrite) {
            clearAllSyncedMarkers(appCtx)
        }

        val db = PulseFitDatabase.getInstance(appCtx)
        val logs = db.workoutLogDao().getLogsSince(0L).filter { it.totalDuration >= 60L }
        if (logs.isEmpty()) return 0 to "No hay sesiones completadas para sincronizar aún"

        val allSets = db.workoutLogDao().getAllSetLogs()
        val allPlans = db.workoutPlanDao().getAllWorkoutPlans()
        val allEx = db.exerciseDao().getAllExercises()

        var syncedCount = 0
        var skippedOverlapCount = 0
        var lastError = ""

        for (log in logs) {
            val sig = signatureFor(log.id, log.totalDuration)
            if (!forceAll && !forceCleanRewrite && isSignatureSynced(appCtx, sig)) continue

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
                avgHeartRateBpm = log.avgHeartRate,
                realHeartRateSamples = loadRealHeartRateSamplesForLog(appCtx, log.id),
                forceCleanRewrite = forceCleanRewrite
            )
            if (ok) {
                if (msg.startsWith("⏭️")) skippedOverlapCount++ else syncedCount++
            } else {
                lastError = msg
            }
        }

        val msg = when {
            syncedCount > 0 && skippedOverlapCount > 0 ->
                "❤️ $syncedCount sincronizadas en Health Connect ($skippedOverlapCount omitidas por duplicado del reloj)"
            syncedCount > 0 ->
                "❤️ $syncedCount ${if (syncedCount == 1) "sesión enviada" else "sesiones enviadas"} a Health Connect (Samsung Health)"
            skippedOverlapCount > 0 ->
                "⏭️ $skippedOverlapCount sesiones ya estaban cubiertas por tu reloj (anti-duplicados activo)"
            lastError.isNotBlank() -> lastError
            else -> "❤️ Todas tus sesiones (${logs.size}) ya están sincronizadas en Health Connect"
        }
        saveLastSyncDetail(appCtx, msg)
        return syncedCount to msg
    }
}

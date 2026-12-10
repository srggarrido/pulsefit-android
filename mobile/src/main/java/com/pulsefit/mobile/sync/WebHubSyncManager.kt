package com.pulsefit.mobile.sync

import android.content.Context
import android.util.Log
import com.pulsefit.core.data.local.PulseFitDatabase
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.RoutineExerciseEntity
import com.pulsefit.core.data.local.entity.WorkoutModality
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

sealed class HubSyncResult {
    data class Success(
        val routineName: String,
        val totalDays: Int,
        val totalExercises: Int,
        val hubUrl: String,
        val cycleWeeks: Int = 6,
        val daysPerWeek: Int = 3
    ) : HubSyncResult()

    data class Error(val message: String) : HubSyncResult()
}

class WebHubSyncManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "PulseFitHubSync"
        private const val PREFS_NAME = "pulsefit_hub_sync_prefs"
        private const val KEY_HUB_URL = "web_hub_url"
        const val DEFAULT_PRIMARY_HUB_URL = ""
        const val DEFAULT_FALLBACK_HUB_URL = ""
    }

    fun getHubBaseUrl(): String {
        val saved = prefs.getString(KEY_HUB_URL, null)?.trim()
        if (!saved.isNullOrBlank()) return normalizeUrl(saved)
        return DEFAULT_PRIMARY_HUB_URL
    }

    fun setHubBaseUrl(url: String) {
        val normalized = normalizeUrl(url)
        prefs.edit().putString(KEY_HUB_URL, normalized).apply()
    }

    private fun normalizeUrl(raw: String): String {
        var u = raw.trim()
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://$u"
        }
        return u.removeSuffix("/")
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 4000): String {
        val url = URL(urlStr)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "PulseFit-Mobile-Android")

        val responseCode = conn.responseCode
        if (responseCode in 200..299) {
            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val sb = StringBuilder()
            var line: String? = reader.readLine()
            while (line != null) {
                sb.append(line)
                line = reader.readLine()
            }
            reader.close()
            return sb.toString()
        } else {
            throw java.io.IOException("HTTP $responseCode: ${conn.responseMessage}")
        }
    }

    /**
     * Sincroniza todas las rutinas creadas en un Hub Web personal opcional
     * e inserta o actualiza los planes y ejercicios en la base de datos Room SQLite local del móvil.
     */
    suspend fun syncRoutinesFromHub(database: PulseFitDatabase): HubSyncResult = withContext(Dispatchers.IO) {
        val configuredUrl = getHubBaseUrl()
        val urlsToTry = mutableListOf(configuredUrl)
        if (configuredUrl == DEFAULT_PRIMARY_HUB_URL) {
            urlsToTry.add(DEFAULT_FALLBACK_HUB_URL)
        } else if (configuredUrl == DEFAULT_FALLBACK_HUB_URL) {
            urlsToTry.add(DEFAULT_PRIMARY_HUB_URL)
        }

        var lastException: Exception? = null
        for (candidateUrl in urlsToTry) {
            try {
                Log.d(TAG, "Intentando sincronizar rutinas con Hub Web en: $candidateUrl")
                val result = performSync(candidateUrl, database)
                // Guardar la URL funcional si la primera falló
                if (candidateUrl != configuredUrl) {
                    setHubBaseUrl(candidateUrl)
                }
                return@withContext result
            } catch (e: Exception) {
                Log.w(TAG, "Fallo al conectar con $candidateUrl: ${e.message}")
                lastException = e
            }
        }

        val errMsg = lastException?.localizedMessage ?: "Error de conexión de red"
        HubSyncResult.Error("No se pudo conectar al Hub Web en $configuredUrl ($errMsg). Verifica que estés conectado a la Wi-Fi.")
    }

    private suspend fun performSync(hubUrl: String, database: PulseFitDatabase): HubSyncResult {
        // 1. Obtener la lista de rutinas del Hub
        val routinesJsonStr = httpGet("$hubUrl/api/routines")
        val routinesArray = JSONArray(routinesJsonStr)
        if (routinesArray.length() == 0) {
            return HubSyncResult.Error("El Hub Web no tiene rutinas registradas todavía.")
        }

        // Catálogo local maestro para mapear ejercicios por ID o nombre
        val catalogExercises = database.exerciseDao().getAllExercises()
        val allExistingPlans = database.workoutPlanDao().getAllWorkoutPlans()

        var activeRoutineName = ""
        var activeDay1PlanId: Long? = null
        var activeCycleWeeks = 6
        var activeDaysPerWeek = 3
        var totalDaysCount = 0
        var totalExercisesCount = 0

        for (i in 0 until routinesArray.length()) {
            val rObj = routinesArray.getJSONObject(i)
            val routineId = rObj.getLong("id")
            val isRoutineActive = rObj.optInt("active", 0) == 1

            // 2. Obtener detalle completo de la rutina (días y ejercicios)
            val detailJsonStr = httpGet("$hubUrl/api/routines/$routineId")
            val detailObj = JSONObject(detailJsonStr)
            val routineName = detailObj.getString("name")
            val routineGoal = detailObj.optString("goal", "Rutina sincronizada desde Hub Web")
            val daysArray = detailObj.optJSONArray("days") ?: JSONArray()

            if (isRoutineActive) {
                activeRoutineName = routineName
                activeCycleWeeks = detailObj.optInt("cycleWeeks", rObj.optInt("cycleWeeks", 6))
                activeDaysPerWeek = detailObj.optInt("daysPerWeek", rObj.optInt("daysPerWeek", 3))
            }

            for (d in 0 until daysArray.length()) {
                val dayObj = daysArray.getJSONObject(d)
                val dayIndex = dayObj.optInt("dayIndex", d + 1)
                val dayName = dayObj.optString("dayName", "Día $dayIndex")
                val planName = "$routineName • $dayName"

                // Comprobar si ya existe un plan para esta misma rutina y este mismo número de día
                val existingPlan = allExistingPlans.find { 
                    it.name.startsWith("$routineName • ") && (
                        it.name == planName || 
                        it.name.contains("Día $dayIndex", ignoreCase = true) ||
                        it.name.contains("Dia $dayIndex", ignoreCase = true)
                    )
                }
                val planId = if (existingPlan != null) {
                    // Actualizar nombre y objetivo del plan existente (evita duplicar días si cambia el título)
                    database.workoutPlanDao().insertPlan(
                        existingPlan.copy(name = planName, goal = routineGoal, generatedByAI = false)
                    )
                    existingPlan.id
                } else {
                    database.workoutPlanDao().insertPlan(
                        WorkoutPlanEntity(
                            name = planName,
                            goal = routineGoal,
                            generatedByAI = false,
                            activePlan = false
                        )
                    )
                }

                if (isRoutineActive && (dayIndex == 1 || activeDay1PlanId == null)) {
                    activeDay1PlanId = planId
                }

                totalDaysCount++

                // 3. Reemplazar ejercicios de este día
                database.workoutPlanDao().deleteRoutineExercisesForPlan(planId)
                val exercisesArray = dayObj.optJSONArray("exercises") ?: JSONArray()
                val rawParsed = mutableListOf<Triple<ExerciseEntity, JSONObject, Boolean>>()

                for (e in 0 until exercisesArray.length()) {
                    val exObj = exercisesArray.getJSONObject(e)
                    val rawExId = exObj.optLong("exerciseId", 0L)
                    val rawExName = exObj.optString("exerciseName", "")
                    val resolvedExercise = resolveCatalogExercise(rawExId, rawExName, catalogExercises)
                    val cardioCatalogIds = setOf(117L, 118L, 119L, 120L, 121L, 122L, 123L, 124L, 137L)
                    val isCardio = resolvedExercise.id in cardioCatalogIds ||
                            resolvedExercise.defaultModality == WorkoutModality.CARDIO.name ||
                            rawExName.contains("Cardio", ignoreCase = true) ||
                            rawExName.contains("Bici", ignoreCase = true) ||
                            rawExName.contains("Elíptica", ignoreCase = true) ||
                            rawExName.contains("Eliptica", ignoreCase = true) ||
                            rawExName.contains("Concept2", ignoreCase = true) ||
                            rawExName.contains("SkiErg", ignoreCase = true) ||
                            rawExName.contains("Esquí", ignoreCase = true) ||
                            rawExName.contains("Esqui", ignoreCase = true) ||
                            (rawExName.contains("Remo", ignoreCase = true) && (rawExName.contains("Indoor", ignoreCase = true) || rawExName.contains("Concept", ignoreCase = true)))

                    rawParsed.add(Triple(resolvedExercise, exObj, isCardio))
                }

                val routineExercisesToInsert = mutableListOf<RoutineExerciseEntity>()
                var orderIdx = 1

                // A. Calentamiento (solo si la rutina del Hub lo incluye explícitamente)
                val warmupList = rawParsed.filter {
                    it.first.id in listOf(127L, 128L) ||
                    it.first.name.contains("Calentamiento", ignoreCase = true) ||
                    it.first.name.contains("Movilidad", ignoreCase = true)
                }
                if (warmupList.isNotEmpty()) {
                    warmupList.forEach { (warmupEx, exObj, _) ->
                        routineExercisesToInsert.add(
                            RoutineExerciseEntity(
                                planId = planId,
                                exerciseId = warmupEx.id,
                                modality = WorkoutModality.CARDIO.name,
                                sets = exObj.optInt("sets", 1).coerceAtLeast(1),
                                reps = parseRepsToInt(exObj.optString("reps", "5")),
                                targetRepsDisplay = exObj.optString("reps", "5 min"),
                                durationSec = 300,
                                restSec = exObj.optInt("restSec", 30).coerceAtLeast(15),
                                isTabata = false,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                        totalExercisesCount++
                    }
                }

                // B. Separar Fuerza vs Cardio vs Estiramientos
                val strengthList = rawParsed.filter { 
                    !it.third && 
                    it !in warmupList && 
                    it.first.id !in listOf(125L, 126L, 127L, 128L) 
                }
                val cardioList = rawParsed.filter { 
                    it.third && 
                    it !in warmupList 
                }
                val explicitCooldown = rawParsed.filter { 
                    it.first.id in listOf(125L, 126L) || 
                    it.first.name.contains("Estiramiento", ignoreCase = true) 
                }

                // Organizar los ejercicios de fuerza en MODO CIRCUITO COMPLETO (C1 -> C2 -> C3 -> C4...)
                // 0s entre estaciones dentro de la vuelta, y 90s SOLO al terminar el último ejercicio del circuito
                val isSingleExercise = strengthList.size == 1
                strengthList.forEachIndexed { sIdx, (resolvedExercise, exObj, _) ->
                    val rawSets = exObj.optInt("sets", 4).coerceAtLeast(1)
                    val rawRepsStr = exObj.optString("reps", "8-10").trim()
                    val reps = parseRepsToInt(rawRepsStr)
                    val defaultRest = exObj.optInt("restSec", 90).takeIf { it in 45..180 } ?: 90
                    val isLastInCircuit = sIdx == strengthList.lastIndex
                    val circuitTag = if (isSingleExercise) "" else "C${sIdx + 1}"
                    val restSec = if (isLastInCircuit) defaultRest else 0

                    routineExercisesToInsert.add(
                        RoutineExerciseEntity(
                            planId = planId,
                            exerciseId = resolvedExercise.id,
                            modality = WorkoutModality.STRENGTH.name,
                            sets = rawSets,
                            reps = reps,
                            targetRepsDisplay = rawRepsStr,
                            durationSec = 0,
                            restSec = restSec,
                            targetHeartRateZone = 2,
                            supersetGroup = circuitTag,
                            orderIndex = orderIdx++
                        )
                    )
                    totalExercisesCount++
                }

                // C. Bloque de Cardio Continuo (15-20 min continuos en zona quema grasa)
                cardioList.forEach { (resolvedExercise, exObj, _) ->
                    val rawRepsStr = exObj.optString("reps", "15 min").trim()
                    val mins = Regex("(\\d+)").find(rawRepsStr)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 5..90 } ?: 15
                    routineExercisesToInsert.add(
                        RoutineExerciseEntity(
                            planId = planId,
                            exerciseId = resolvedExercise.id,
                            modality = WorkoutModality.CARDIO.name,
                            sets = 1,
                            reps = 1,
                            targetRepsDisplay = "$mins min continuos",
                            durationSec = mins * 60,
                            restSec = 0,
                            targetHeartRateZone = 3,
                            supersetGroup = "",
                            orderIndex = orderIdx++
                        )
                    )
                    totalExercisesCount++
                }

                // D. Fase de Vuelta a la Calma y Estiramientos
                if (explicitCooldown.isEmpty()) {
                    val stretch1 = catalogExercises.find { it.id == 125L }
                    val stretch2 = catalogExercises.find { it.id == 126L }
                    if (stretch1 != null) {
                        routineExercisesToInsert.add(
                            RoutineExerciseEntity(
                                planId = planId,
                                exerciseId = stretch1.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = 1,
                                reps = 1,
                                targetRepsDisplay = "45s",
                                durationSec = 45,
                                restSec = 30,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                        totalExercisesCount++
                    }
                    if (stretch2 != null) {
                        routineExercisesToInsert.add(
                            RoutineExerciseEntity(
                                planId = planId,
                                exerciseId = stretch2.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = 1,
                                reps = 1,
                                targetRepsDisplay = "45s",
                                durationSec = 45,
                                restSec = 30,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                        totalExercisesCount++
                    }
                } else {
                    explicitCooldown.forEach { (resolvedEx, _, _) ->
                        routineExercisesToInsert.add(
                            RoutineExerciseEntity(
                                planId = planId,
                                exerciseId = resolvedEx.id,
                                modality = WorkoutModality.STRENGTH.name,
                                sets = 1,
                                reps = 1,
                                targetRepsDisplay = "45s",
                                durationSec = 45,
                                restSec = 30,
                                supersetGroup = "",
                                orderIndex = orderIdx++
                            )
                        )
                        totalExercisesCount++
                    }
                }

                if (routineExercisesToInsert.isNotEmpty()) {
                    database.workoutPlanDao().insertRoutineExercises(routineExercisesToInsert)
                }
            }
        }

        // Mantener el día de entrenamiento adecuado sin resetear ni forzar jamás un día concreto
        val currentActivePlan = database.workoutPlanDao().getActivePlan()
        val allUpdated = database.workoutPlanDao().getAllWorkoutPlans()
        val routinePlans = allUpdated.filter { it.name.startsWith(activeRoutineName) }.sortedBy { it.id }
        val coreRoutinePlans = routinePlans.filterNot {
            it.name.contains("Día 4", ignoreCase = true) || it.name.contains("Opcional", ignoreCase = true)
        }.ifEmpty { routinePlans }

        if (routinePlans.isNotEmpty()) {
            val targetPlan = when {
                currentActivePlan != null && routinePlans.any { it.id == currentActivePlan.id } -> currentActivePlan
                else -> {
                    val lastLog = database.workoutLogDao().getLogsSince(0L)
                        .filter { it.totalDuration >= 60L }
                        .maxByOrNull { it.date }
                    val lastIdx = coreRoutinePlans.indexOfFirst { it.id == lastLog?.planId }
                    if (lastIdx >= 0) {
                        coreRoutinePlans[(lastIdx + 1) % coreRoutinePlans.size]
                    } else {
                        coreRoutinePlans.firstOrNull()
                    }
                }
            }
            if (targetPlan != null) {
                database.workoutPlanDao().setActivePlan(targetPlan.id)
            }
        }

        return HubSyncResult.Success(
            routineName = if (activeRoutineName.isNotBlank()) activeRoutineName else "Rutinas Hub Web",
            totalDays = totalDaysCount,
            totalExercises = totalExercisesCount,
            hubUrl = hubUrl,
            cycleWeeks = activeCycleWeeks,
            daysPerWeek = activeDaysPerWeek
        )
    }

    private fun resolveCatalogExercise(
        rawId: Long,
        rawName: String,
        catalog: List<ExerciseEntity>
    ): ExerciseEntity {
        val cleanName = rawName.lowercase().trim()

        // 1. Coincidencia por nombre exacto o normalizado (SIEMPRE prevalece sobre rawId)
        if (cleanName.isNotBlank()) {
            val byExactName = catalog.find { it.name.lowercase().trim() == cleanName }
            if (byExactName != null) return byExactName

            // Coincidencia inteligente por palabras clave de biomecánica
            val keywordMatch = when {
                cleanName.contains("12-3-30") || (cleanName.contains("caminata") && cleanName.contains("inclinada")) -> catalog.find { it.id == 119L }
                cleanName.contains("caminata") -> catalog.find { it.id == 119L }
                cleanName.contains("dead bug") -> catalog.find { it.id == 96L }
                cleanName.contains("plancha lateral") -> catalog.find { it.id == 88L }
                cleanName.contains("plancha") && (cleanName.contains("rkc") || cleanName.contains("abdominal") || cleanName.contains("isométrica") || cleanName.contains("isometrica")) -> catalog.find { it.id == 87L }
                cleanName.contains("estiramiento") && cleanName.contains("dorsal") -> catalog.find { it.id == 125L }
                cleanName.contains("estiramiento") && (cleanName.contains("cuadriceps") || cleanName.contains("cuádriceps")) -> catalog.find { it.id == 126L }
                cleanName.contains("calentamiento") || cleanName.contains("rotadores") || cleanName.contains("movilidad") -> catalog.find { it.id == 127L }
                cleanName.contains("rumano") && cleanName.contains("mancuerna") -> catalog.find { it.id == 43L }
                cleanName.contains("rumano") -> catalog.find { it.id == 42L || it.id == 43L }
                cleanName.contains("biceps") || cleanName.contains("bíceps") -> {
                    if (cleanName.contains("polea")) catalog.find { it.id == 76L } else catalog.find { it.id == 69L }
                }
                cleanName.contains("triceps") || cleanName.contains("tríceps") -> {
                    if (cleanName.contains("cuerda")) catalog.find { it.id == 78L } else catalog.find { it.id == 78L || it.id == 79L }
                }
                cleanName.contains("concept2") && (cleanName.contains("esqui") || cleanName.contains("esquí") || cleanName.contains("ski")) -> catalog.find { it.id == 137L }
                cleanName.contains("skierg") || cleanName.contains("esquí") || cleanName.contains("esqui") -> catalog.find { it.id == 137L }
                cleanName.contains("concept2") || (cleanName.contains("remo") && cleanName.contains("indoor")) -> catalog.find { it.id == 122L }
                cleanName.contains("elíptica") || cleanName.contains("eliptica") -> catalog.find { it.id == 117L }
                cleanName.contains("bici") || cleanName.contains("spinning") -> catalog.find { it.id == 120L }
                cleanName.contains("hip thrust") -> catalog.find { it.id == 51L }
                cleanName.contains("talones") || cleanName.contains("gemelos") -> catalog.find { it.id == 53L || it.id == 54L }
                cleanName.contains("prensa") && cleanName.contains("45") -> catalog.find { it.id == 39L }
                cleanName.contains("prensa") -> catalog.find { it.id == 39L || it.id == 40L }
                cleanName.contains("militar") -> catalog.find { it.id == 55L }
                cleanName.contains("press plano") || (cleanName.contains("press") && cleanName.contains("plano")) -> catalog.find { it.id == 1L }
                cleanName.contains("press inclinado") || (cleanName.contains("inclinado") && cleanName.contains("mancuerna")) -> catalog.find { it.id == 4L }
                cleanName.contains("jalon") || cleanName.contains("jalón") -> catalog.find { it.id == 22L }
                cleanName.contains("remo") && cleanName.contains("polea") -> catalog.find { it.id == 26L }
                cleanName.contains("remo") && cleanName.contains("mancuerna") -> catalog.find { it.id == 19L }
                else -> null
            }
            if (keywordMatch != null) return keywordMatch

            // Coincidencia parcial por subcadenas
            val byPartial = catalog.find {
                val catClean = it.name.lowercase().trim()
                catClean.contains(cleanName) || cleanName.contains(catClean)
            }
            if (byPartial != null) return byPartial
        }

        // 2. Coincidencia por ID directo (solo si el nombre no descarta ese ID)
        if (rawId > 0) {
            val byId = catalog.find { it.id == rawId }
            if (byId != null) {
                // Verificar que no sea un disparate (ej. rawId=100 que es Burpees cuando el nombre dice Remo/Cardio)
                val idClean = byId.name.lowercase()
                if (!(idClean.contains("burpee") && !cleanName.contains("burpee"))) {
                    return byId
                }
            }
        }

        // 3. Fallback seguro garantizado (primer ejercicio del catálogo)
        return catalog.firstOrNull() ?: ExerciseEntity(
            id = 1L,
            name = "Press de Banca con Mancuernas",
            muscleGroup = "Pecho • Fuerza",
            description = "Ejercicio básico",
            animationUrlOrAsset = "BENCH_PRESS",
            difficultyLevel = "Beginner"
        )
    }

    private fun parseRepsToInt(repsStr: String): Int {
        val trimmed = repsStr.trim()
        val direct = trimmed.toIntOrNull()
        if (direct != null) return direct.coerceIn(1, 100)

        // Rango tipo "8-10" o "10-12"
        val parts = trimmed.split("-", "/", "a", "ó")
        val upper = parts.lastOrNull()?.trim()?.toIntOrNull()
        if (upper != null) return upper.coerceIn(1, 100)

        return 10
    }
}

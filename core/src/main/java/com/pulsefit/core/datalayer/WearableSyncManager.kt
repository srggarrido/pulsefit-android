package com.pulsefit.core.datalayer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.concurrent.futures.await
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.pulsefit.core.data.local.entity.WorkoutModality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object DataLayerPaths {
    const val WORKOUT_STATE_PATH = "/pulsefit/workout_state"
    const val TIMER_ALERT_PATH = "/pulsefit/timer_alert"
    const val HEART_RATE_PATH = "/pulsefit/heart_rate"
    const val COMMAND_PATH = "/pulsefit/command"
    const val LAUNCH_WATCH_APP_PATH = "/pulsefit/launch_watch_app"
    const val CLOSE_WATCH_APP_PATH = "/pulsefit/close_watch_app"

    const val KEY_PAYLOAD_JSON = "payload_json"
    const val KEY_TIMESTAMP = "timestamp"
}

enum class IntervalPhase {
    IDLE,
    STRENGTH_SET,
    STRENGTH_REST,
    TABATA_WORK,
    TABATA_REST,
    CARDIO_ACTIVE,
    FINISHED
}

enum class AlertCueType {
    WORK_START,
    REST_START,
    COUNTDOWN_TICK,
    WORKOUT_FINISHED
}

@Serializable
data class WearWorkoutStatePayload(
    val exerciseName: String,
    val muscleGroup: String,
    val modality: WorkoutModality = WorkoutModality.STRENGTH,
    val isTabata: Boolean = false,
    val phase: IntervalPhase,
    val currentSetOrCycle: Int,
    val totalSetsOrCycles: Int,
    val remainingSeconds: Int,
    val totalPhaseSeconds: Int = 90,
    val targetReps: Int,
    val targetWeightKg: Float,
    val heartRateZone: Int = 2,
    val isRunning: Boolean
)

@Serializable
data class WearTimerAlertPayload(
    val cueType: AlertCueType,
    val phaseLabel: String,
    val nextRemainingSeconds: Int
)

/**
 * Gestor asíncrono no bloqueante (Dispatchers.IO + timeout corto) para sincronizar con el
 * reloj inteligente sin penalizar jamás la fluidez de la UI del móvil aunque el reloj no esté conectado.
 */
class WearableSyncManager(context: Context) {

    private val appContext = context.applicationContext
    private val dataClient by lazy { Wearable.getDataClient(appContext) }
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }
    private val nodeClient by lazy { Wearable.getNodeClient(appContext) }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(appContext) }
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun getAllReachableNodeIds(): Set<String> {
        val nodeIds = mutableSetOf<String>()
        runCatching {
            nodeClient.connectedNodes.await().forEach { nodeIds.add(it.id) }
        }
        runCatching {
            val wearCap = capabilityClient.getCapability("pulsefit_wear_app", com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE).await()
            wearCap.nodes.forEach { nodeIds.add(it.id) }
        }
        runCatching {
            val mobCap = capabilityClient.getCapability("pulsefit_mobile_app", com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE).await()
            mobCap.nodes.forEach { nodeIds.add(it.id) }
        }
        return nodeIds
    }

    suspend fun syncWorkoutState(state: WearWorkoutStatePayload) = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000L) {
            runCatching {
                val stateJson = json.encodeToString(state)
                val request = PutDataMapRequest.create(DataLayerPaths.WORKOUT_STATE_PATH).apply {
                    dataMap.putString(DataLayerPaths.KEY_PAYLOAD_JSON, stateJson)
                    dataMap.putLong(DataLayerPaths.KEY_TIMESTAMP, System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()

                dataClient.putDataItem(request).await()

                // Envío directo como mensaje a todos los nodos conectados para recepción inmediata
                val nodeIds = getAllReachableNodeIds()
                val payloadBytes = stateJson.encodeToByteArray()
                nodeIds.forEach { nodeId ->
                    messageClient.sendMessage(nodeId, DataLayerPaths.WORKOUT_STATE_PATH, payloadBytes).await()
                }
            }
        }
    }

    suspend fun sendImmediateTimerAlert(alert: WearTimerAlertPayload) = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000L) {
            runCatching {
                val payloadBytes = json.encodeToString(alert).encodeToByteArray()
                val nodeIds = getAllReachableNodeIds()
                nodeIds.forEach { nodeId ->
                    messageClient.sendMessage(nodeId, DataLayerPaths.TIMER_ALERT_PATH, payloadBytes).await()
                }
            }
        }
    }

    suspend fun sendHeartRateToMobile(bpm: Int) = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000L) {
            runCatching {
                val nodeIds = getAllReachableNodeIds()
                val bytes = bpm.toString().encodeToByteArray()
                nodeIds.forEach { nodeId ->
                    messageClient.sendMessage(nodeId, DataLayerPaths.HEART_RATE_PATH, bytes).await()
                }
            }
        }
    }

    suspend fun sendCommandToMobile(command: String) = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000L) {
            runCatching {
                val bytes = command.encodeToByteArray()
                val nodeIds = getAllReachableNodeIds()
                nodeIds.forEach { nodeId ->
                    messageClient.sendMessage(nodeId, DataLayerPaths.COMMAND_PATH, bytes).await()
                }
            }
        }
    }

    /**
     * Abre automáticamente WearMainActivity en el reloj Wear OS (compatible con Wear OS 3, 4 y 5 / Galaxy Watch 7):
     * 1) Usa la API oficial RemoteActivityHelper.startRemoteActivity con deep link BROWSABLE ("pulsefit://workout"),
     *    que cuenta con privilegios de sistema en Wear OS 5 para evitar bloqueos de apertura en segundo plano (BAL).
     * 2) Envía además el mensaje DataLayer LAUNCH_WATCH_APP_PATH para vibración inmediata y despertar la pantalla.
     */
    suspend fun launchWatchApp(sessionTitle: String = "Entrenamiento iniciado"): Boolean = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000L) {
            val nodeIds = getAllReachableNodeIds()
            if (nodeIds.isEmpty()) return@withTimeoutOrNull false

            val remoteHelper = RemoteActivityHelper(appContext, Dispatchers.IO.asExecutor())
            val deepLinkIntent = Intent(Intent.ACTION_VIEW)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setData(Uri.parse("pulsefit://workout"))

            var launchedAny = false
            nodeIds.forEach { nodeId ->
                // Canal 1: Mensaje DataLayer (despierta pantalla + vibración háptica + notificación respaldo)
                runCatching {
                    val bytes = sessionTitle.encodeToByteArray()
                    messageClient.sendMessage(nodeId, DataLayerPaths.LAUNCH_WATCH_APP_PATH, bytes).await()
                    launchedAny = true
                }
                // Canal 2: API oficial RemoteActivityHelper (abre directamente la Activity en Wear OS 4/5)
                runCatching {
                    remoteHelper.startRemoteActivity(deepLinkIntent, nodeId).await()
                    launchedAny = true
                }
            }
            launchedAny
        } ?: false
    }

    /**
     * Envía una señal redundante (MessageClient + DataItem) al reloj Wear OS para cerrar automáticamente
     * WearMainActivity, apagar el sensor cardíaco y liberar la pantalla al finalizar o descartar una sesión.
     */
    suspend fun closeWatchApp() = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5000L) {
            val nowTs = System.currentTimeMillis()
            // Canal 1: DataItem persistente (se entrega incluso si hubo un microcorte Bluetooth)
            runCatching {
                val request = PutDataMapRequest.create(DataLayerPaths.CLOSE_WATCH_APP_PATH).apply {
                    dataMap.putLong("close_ts", nowTs)
                }.asPutDataRequest().setUrgent()
                dataClient.putDataItem(request).await()
            }
            // Canal 2: Mensaje directo inmediato (con reintento breve por fiabilidad)
            runCatching {
                val nodeIds = getAllReachableNodeIds()
                val bytes = nowTs.toString().encodeToByteArray()
                nodeIds.forEach { nodeId ->
                    runCatching {
                        messageClient.sendMessage(nodeId, DataLayerPaths.CLOSE_WATCH_APP_PATH, bytes).await()
                    }
                }
                kotlinx.coroutines.delay(350L)
                nodeIds.forEach { nodeId ->
                    runCatching {
                        messageClient.sendMessage(nodeId, DataLayerPaths.CLOSE_WATCH_APP_PATH, bytes).await()
                    }
                }
            }
        }
    }

    suspend fun getConnectedNodes(): List<String> = withContext(Dispatchers.IO) {
        withTimeoutOrNull(3000L) {
            runCatching {
                val direct = nodeClient.connectedNodes.await().map { "${it.displayName} (${it.id})" }
                if (direct.isNotEmpty()) direct
                else {
                    val nodeIds = getAllReachableNodeIds()
                    nodeIds.map { "Dispositivo $it" }
                }
            }.getOrNull()
        } ?: emptyList()
    }
}

package com.pulsefit.wear.datalayer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.pulsefit.core.datalayer.AlertCueType
import com.pulsefit.core.datalayer.DataLayerPaths
import com.pulsefit.core.datalayer.IntervalPhase
import com.pulsefit.core.datalayer.WearTimerAlertPayload
import com.pulsefit.core.datalayer.WearWorkoutStatePayload
import com.pulsefit.wear.R
import com.pulsefit.wear.presentation.WearMainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * Estado compartido en memoria en el reloj para actualizar la UI circular inmediatamente
 * cuando llega un DataItem o MessageEvent desde el teléfono móvil.
 */
object WearWorkoutStateHolder {
    private val _workoutState = MutableStateFlow(
        WearWorkoutStatePayload(
            exerciseName = "PulseFit",
            muscleGroup = "Listo para entrenar",
            isTabata = false,
            phase = IntervalPhase.IDLE,
            currentSetOrCycle = 0,
            totalSetsOrCycles = 0,
            remainingSeconds = 0,
            totalPhaseSeconds = 0,
            targetReps = 0,
            targetWeightKg = 0f,
            isRunning = false
        )
    )
    val workoutState: StateFlow<WearWorkoutStatePayload> = _workoutState.asStateFlow()

    private val _lastAlertBanner = MutableStateFlow<String?>(null)
    val lastAlertBanner: StateFlow<String?> = _lastAlertBanner.asStateFlow()

    private val _closeWatchRequest = MutableStateFlow(0L)
    val closeWatchRequest: StateFlow<Long> = _closeWatchRequest.asStateFlow()

    fun updateState(newState: WearWorkoutStatePayload) {
        _workoutState.value = newState
    }

    fun updateBanner(banner: String?) {
        _lastAlertBanner.value = banner
    }

    fun requestCloseWatch() {
        _closeWatchRequest.value = System.currentTimeMillis()
    }
}

/**
 * Servicio en segundo plano de Wear OS que escucha sincronizaciones de rutina,
 * despierta/abre automáticamente WearMainActivity cuando comienza una sesión en el móvil
 * y dispara vibración háptica al cambiar de intervalo o acabar descanso.
 */
class WearWorkoutListenerService : WearableListenerService() {

    companion object {
        const val LAUNCH_CHANNEL_ID = "pulsefit_watch_autolaunch"
        const val LAUNCH_NOTIFICATION_ID = 4201
    }

    private val json = Json { ignoreUnknownKeys = true }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        super.onDataChanged(dataEvents)
        dataEvents.forEach { event ->
            when (event.dataItem.uri.path) {
                DataLayerPaths.WORKOUT_STATE_PATH -> {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val payloadJson = dataMap.getString(DataLayerPaths.KEY_PAYLOAD_JSON) ?: return@forEach
                    runCatching {
                        val state = json.decodeFromString<WearWorkoutStatePayload>(payloadJson)
                        WearWorkoutStateHolder.updateState(state)
                        if (state.phase == com.pulsefit.core.datalayer.IntervalPhase.FINISHED) {
                            closeWatchNow()
                        }
                    }
                }
                DataLayerPaths.CLOSE_WATCH_APP_PATH -> {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val closeTs = dataMap.getLong("close_ts", 0L)
                    // Solo cerrar si la señal es reciente (< 30s) para no cerrar una sesión recién abierta
                    if (closeTs == 0L || kotlin.math.abs(System.currentTimeMillis() - closeTs) < 30_000L) {
                        closeWatchNow()
                    }
                }
            }
        }
    }

    private fun closeWatchNow() {
        WearHapticAndToneHelper.triggerWatchCue(applicationContext, AlertCueType.WORKOUT_FINISHED)
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(LAUNCH_NOTIFICATION_ID)
        }
        WearWorkoutStateHolder.requestCloseWatch()
        WearMainActivity.finishIfRunning()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        when (messageEvent.path) {
            DataLayerPaths.LAUNCH_WATCH_APP_PATH -> {
                val sessionTitle = runCatching {
                    messageEvent.data.decodeToString().ifBlank { "Entrenamiento iniciado" }
                }.getOrDefault("Entrenamiento iniciado")
                launchWatchActivityNow(sessionTitle)
            }
            DataLayerPaths.CLOSE_WATCH_APP_PATH -> {
                closeWatchNow()
            }
            DataLayerPaths.TIMER_ALERT_PATH -> {
                runCatching {
                    val alert = json.decodeFromString<WearTimerAlertPayload>(
                        messageEvent.data.decodeToString()
                    )
                    WearWorkoutStateHolder.updateBanner(alert.phaseLabel)
                    WearHapticAndToneHelper.triggerWatchCue(applicationContext, alert.cueType)
                }
            }
            DataLayerPaths.WORKOUT_STATE_PATH -> {
                runCatching {
                    val payloadJson = messageEvent.data.decodeToString()
                    val state = json.decodeFromString<WearWorkoutStatePayload>(payloadJson)
                    WearWorkoutStateHolder.updateState(state)
                    if (state.phase == com.pulsefit.core.datalayer.IntervalPhase.FINISHED) {
                        closeWatchNow()
                    }
                }
            }
        }
    }

    /**
     * Abre automáticamente WearMainActivity con doble mecanismo compatible con Wear OS 3, 4 y 5:
     * 1) Enciende la pantalla brevemente, vibra y lanza startActivity directamente.
     * 2) Publica una notificación de alta prioridad con FullScreenIntent como respaldo en Wear OS 4/5
     *    (se cierra automáticamente en WearMainActivity.onResume en cuanto aparece en pantalla).
     */
    private fun launchWatchActivityNow(sessionTitle: String) {
        // 1. Despertar pantalla y dar feedback háptico inmediato
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            @Suppress("DEPRECATION")
            val wl = pm?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "pulsefit:watch_autolaunch_wake"
            )
            wl?.acquire(5000L)
        }
        WearHapticAndToneHelper.triggerWatchCue(applicationContext, AlertCueType.WORK_START)

        val launchIntent = Intent(applicationContext, WearMainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra("extra_launched_from_phone", true)
        }

        // 2. Intento directo de apertura en primer plano
        runCatching {
            startActivity(launchIntent)
        }

        // 3. Respaldo FullScreenIntent para Wear OS 4 / 5 con restricciones BAL estrictas
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return@runCatching
            val channel = NotificationChannel(
                LAUNCH_CHANNEL_ID,
                "Inicio automático de entrenamiento",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Abre PulseFit en el reloj automáticamente al empezar una sesión en el móvil"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)

            val pendingIntent = PendingIntent.getActivity(
                applicationContext,
                LAUNCH_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(applicationContext, LAUNCH_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("PulseFit • Entrenando")
                .setContentText(sessionTitle)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setFullScreenIntent(pendingIntent, true)
                .setTimeoutAfter(15000L)
                .build()

            nm.notify(LAUNCH_NOTIFICATION_ID, notification)
        }
    }
}

object WearHapticAndToneHelper {

    fun triggerWatchCue(context: Context, cueType: AlertCueType) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        when (cueType) {
            AlertCueType.WORK_START -> {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 220, 80, 260), -1)
                )
            }
            AlertCueType.REST_START -> {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 350), -1)
                )
            }
            AlertCueType.COUNTDOWN_TICK -> {
                vibrator?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
            }
            AlertCueType.WORKOUT_FINISHED -> {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 180, 70, 180, 70, 450), -1)
                )
            }
        }
    }
}

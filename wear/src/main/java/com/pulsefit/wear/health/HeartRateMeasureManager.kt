package com.pulsefit.wear.health

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DeltaDataType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Gestor robusto de lectura de frecuencia cardíaca en tiempo real para reloj inteligente.
 * Emplea como fuente primaria el hardware SensorManager (Sensor.TYPE_HEART_RATE, estándar Android)
 * y Health Services MeasureClient como fuente complementaria/secundaria, garantizando
 * telemetría continua de pulsaciones en directo sin caídas.
 */
class HeartRateMeasureManager(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val hrSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_HEART_RATE)

    fun hasHeartRateCapability(): Boolean {
        return hrSensor != null
    }

    fun heartRateBpmFlow(): Flow<Int> = callbackFlow {
        // 1. Escuchador de hardware directo mediante SensorManager de Android (Tipo 21)
        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event?.sensor?.type == Sensor.TYPE_HEART_RATE) {
                    val bpm = event.values.firstOrNull()?.toInt() ?: 0
                    if (bpm in 35..240) {
                        Log.d("PulseFitHR", "SensorManager hardware BPM: $bpm")
                        trySend(bpm)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (hrSensor != null) {
            val registered = sensorManager?.registerListener(
                sensorListener,
                hrSensor,
                SensorManager.SENSOR_DELAY_UI
            ) ?: false
            Log.d("PulseFitHR", "SensorManager registerListener status: $registered")
        }

        // 2. Health Services MeasureClient como proveedor alternativo
        var healthCallback: MeasureCallback? = null
        val healthServicesClient = runCatching {
            HealthServices.getClient(context.applicationContext)
        }.getOrNull()
        val measureClient = healthServicesClient?.measureClient

        if (measureClient != null) {
            val callback = object : MeasureCallback {
                override fun onAvailabilityChanged(
                    dataType: DeltaDataType<*, *>,
                    availability: Availability
                ) = Unit

                override fun onDataReceived(data: DataPointContainer) {
                    val heartRatePoints = data.getData(DataType.HEART_RATE_BPM)
                    val bpm = heartRatePoints.lastOrNull()?.value?.toInt()
                    if (bpm != null && bpm in 35..240) {
                        Log.d("PulseFitHR", "HealthServices BPM: $bpm")
                        trySend(bpm)
                    }
                }
            }
            healthCallback = callback
            runCatching {
                measureClient.registerMeasureCallback(DataType.HEART_RATE_BPM, callback)
            }.onFailure {
                Log.w("PulseFitHR", "HealthServices callback registration skipped: ${it.message}")
            }
        }

        awaitClose {
            Log.d("PulseFitHR", "Unregistering heart rate sensors")
            hrSensor?.let { sensorManager?.unregisterListener(sensorListener, it) }
            healthCallback?.let { cb ->
                runCatching {
                    measureClient?.unregisterMeasureCallbackAsync(DataType.HEART_RATE_BPM, cb)
                }
            }
        }
    }
}

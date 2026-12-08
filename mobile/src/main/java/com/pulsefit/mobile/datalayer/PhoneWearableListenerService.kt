package com.pulsefit.mobile.datalayer

import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.pulsefit.core.datalayer.DataLayerPaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Almacén en memoria del estado de telemetría recibido del reloj inteligente.
 * Expone un StateFlow que actualiza inmediatamente la UI del móvil con pulsaciones reales.
 */
object PhoneWearDataHolder {
    private val _heartRateBpm = MutableStateFlow<Int?>(null)
    val heartRateBpm: StateFlow<Int?> = _heartRateBpm.asStateFlow()

    private val _incomingCommand = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 20)
    val incomingCommand: kotlinx.coroutines.flow.SharedFlow<String> = _incomingCommand.asSharedFlow()

    fun updateHeartRate(bpm: Int) {
        if (bpm > 0) {
            _heartRateBpm.value = bpm
        }
    }

    fun postCommand(cmd: String) {
        _incomingCommand.tryEmit(cmd)
    }
}

/**
 * Servicio en segundo plano registrado en el AndroidManifest del móvil.
 * Google Play Services Wearable invoca este servicio cada vez que el reloj inteligente
 * envía un paquete con las pulsaciones leídas por su sensor óptico de muñeca o un comando de control.
 */
class PhoneWearableListenerService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        when (messageEvent.path) {
            DataLayerPaths.HEART_RATE_PATH -> {
                val rawStr = messageEvent.data.decodeToString()
                val bpm = rawStr.toIntOrNull()
                if (bpm != null && bpm > 0) {
                    PhoneWearDataHolder.updateHeartRate(bpm)
                    Log.d("PulseFitWear", "Recibido pulso real del reloj: $bpm BPM")
                }
            }
            DataLayerPaths.COMMAND_PATH -> {
                val cmd = messageEvent.data.decodeToString()
                Log.d("PulseFitWear", "Recibido comando desde el reloj: $cmd")
                PhoneWearDataHolder.postCommand(cmd)
            }
        }
    }
}

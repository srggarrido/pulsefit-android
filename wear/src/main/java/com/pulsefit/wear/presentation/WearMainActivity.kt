package com.pulsefit.wear.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import com.pulsefit.core.datalayer.DataLayerPaths
import com.pulsefit.core.datalayer.IntervalPhase
import com.pulsefit.core.datalayer.WearTimerAlertPayload
import com.pulsefit.core.datalayer.WearWorkoutStatePayload
import com.pulsefit.core.datalayer.WearableSyncManager
import com.pulsefit.wear.datalayer.WearHapticAndToneHelper
import com.pulsefit.wear.datalayer.WearWorkoutStateHolder
import com.pulsefit.wear.health.HeartRateMeasureManager
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class WearMainActivity : ComponentActivity() {

    companion object {
        @Volatile
        private var currentActivityRef: java.lang.ref.WeakReference<WearMainActivity>? = null

        fun finishIfRunning() {
            val act = currentActivityRef?.get() ?: return
            act.runOnUiThread {
                runCatching {
                    act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    act.releaseWatchWakeLock()
                    act.finishAndRemoveTask()
                }
            }
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentActivityRef = java.lang.ref.WeakReference(this)

        // Observador a nivel de Activity (funciona incluso en modo ambiente / pantalla atenuada)
        val createdAtCloseSignal = WearWorkoutStateHolder.closeWatchRequest.value
        lifecycleScope.launch {
            WearWorkoutStateHolder.closeWatchRequest.collectLatest { signal ->
                if (signal > createdAtCloseSignal) {
                    finishIfRunning()
                }
            }
        }
        lifecycleScope.launch {
            var sawActivePhase = false
            WearWorkoutStateHolder.workoutState.collectLatest { state ->
                if (state.phase != IntervalPhase.FINISHED) {
                    sawActivePhase = true
                } else if (sawActivePhase) {
                    finishIfRunning()
                }
            }
        }

        setContent {
            MaterialTheme {
                WearWorkoutApp(
                    onCloseApp = {
                        finishIfRunning()
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Mantener pantalla encendida SOLO mientras la app del reloj esté visible entrenando
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        acquireWatchWakeLock()
    }

    override fun onResume() {
        super.onResume()
        // Limpiar cualquier notificación de auto-lanzamiento en cuanto la app ya está visible
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            nm?.cancel(com.pulsefit.wear.datalayer.WearWorkoutListenerService.LAUNCH_NOTIFICATION_ID)
        }
    }

    override fun onStop() {
        super.onStop()
        // Ahorro total de batería: si el usuario pulsa Inicio o sale de la app, liberar pantalla y WakeLock
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        releaseWatchWakeLock()
    }

    override fun onDestroy() {
        if (currentActivityRef?.get() === this) {
            currentActivityRef = null
        }
        super.onDestroy()
        releaseWatchWakeLock()
    }

    private fun acquireWatchWakeLock() {
        runCatching {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (wakeLock == null) {
                @Suppress("DEPRECATION")
                wakeLock = powerManager?.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "pulsefit:wear_active_workout"
                )
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(90 * 60 * 1000L)
            }
        }
    }

    private fun releaseWatchWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }
}

@Composable
fun WearWorkoutApp(
    onCloseApp: () -> Unit = {}
) {
    val context = LocalContext.current
    val workoutState by WearWorkoutStateHolder.workoutState.collectAsState()
    val closeWatchSignal by WearWorkoutStateHolder.closeWatchRequest.collectAsState()
    val initialCloseSignal = remember { closeWatchSignal }
    val syncManager = remember { WearableSyncManager(context) }

    // Cierre automático limpio al finalizar o descartar el entrenamiento en el móvil
    LaunchedEffect(closeWatchSignal) {
        if (closeWatchSignal > initialCloseSignal) {
            onCloseApp()
        }
    }
    val heartRateManager = remember { HeartRateMeasureManager(context) }
    val coroutineScope = rememberCoroutineScope()

    var currentBpm by remember { mutableIntStateOf(0) }

    // Estado local reactivo autónomo (responde al instante sin depender de la latencia de red)
    var localPhase by remember { mutableStateOf(workoutState.phase) }
    var localExerciseName by remember { mutableStateOf(workoutState.exerciseName) }
    var localSetOrCycle by remember { mutableIntStateOf(if (workoutState.currentSetOrCycle > 0) workoutState.currentSetOrCycle else 1) }
    var localTotalSets by remember { mutableIntStateOf(if (workoutState.totalSetsOrCycles > 0) workoutState.totalSetsOrCycles else 4) }
    var localRemainingSeconds by remember { mutableIntStateOf(if (workoutState.remainingSeconds > 0) workoutState.remainingSeconds else 60) }
    var localTotalPhaseSec by remember { mutableIntStateOf(if (workoutState.totalPhaseSeconds > 0) workoutState.totalPhaseSeconds else 60) }
    var localIsRunning by remember { mutableStateOf(workoutState.isRunning) }
    var localIsTabata by remember { mutableStateOf(workoutState.isTabata || workoutState.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.TABATA_REST)) }

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun vibrateCue(pattern: LongArray) {
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    fun vibrateTick() {
        vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    // Permisos y lectura de pulso cardíaco + notificaciones para auto-lanzamiento desde el móvil
    val permissionsToRequest = remember {
        val list = mutableListOf(Manifest.permission.BODY_SENSORS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            list.add("android.permission.health.READ_HEART_RATE")
        }
        list.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    val dataClient = remember { Wearable.getDataClient(context) }
    val messageClient = remember { Wearable.getMessageClient(context) }
    val jsonSerializer = remember { Json { ignoreUnknownKeys = true } }

    DisposableEffect(Unit) {
        val dataListener = DataClient.OnDataChangedListener { dataEvents ->
            dataEvents.forEach { event ->
                if (event.dataItem.uri.path == DataLayerPaths.WORKOUT_STATE_PATH) {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val payloadJson = dataMap.getString(DataLayerPaths.KEY_PAYLOAD_JSON) ?: return@forEach
                    runCatching {
                        val state = jsonSerializer.decodeFromString<WearWorkoutStatePayload>(payloadJson)
                        WearWorkoutStateHolder.updateState(state)
                    }
                }
            }
        }

        val messageListener = MessageClient.OnMessageReceivedListener { messageEvent ->
            when (messageEvent.path) {
                DataLayerPaths.WORKOUT_STATE_PATH -> {
                    runCatching {
                        val payloadJson = messageEvent.data.decodeToString()
                        val state = jsonSerializer.decodeFromString<WearWorkoutStatePayload>(payloadJson)
                        WearWorkoutStateHolder.updateState(state)
                    }
                }
                DataLayerPaths.CLOSE_WATCH_APP_PATH -> {
                    vibrateCue(longArrayOf(0, 180, 70, 180, 70, 350))
                    onCloseApp()
                }
                DataLayerPaths.TIMER_ALERT_PATH -> {
                    runCatching {
                        val alert = jsonSerializer.decodeFromString<WearTimerAlertPayload>(
                            messageEvent.data.decodeToString()
                        )
                        WearWorkoutStateHolder.updateBanner(alert.phaseLabel)
                        WearHapticAndToneHelper.triggerWatchCue(context, alert.cueType)
                    }
                }
            }
        }

        dataClient.addListener(dataListener)
        messageClient.addListener(messageListener)

        onDispose {
            dataClient.removeListener(dataListener)
            messageClient.removeListener(messageListener)
        }
    }

    LaunchedEffect(Unit) {
        val missing = permissionsToRequest.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }

        // 1. Cargar el estado almacenado en DataLayer inmediatamente si existe
        dataClient.getDataItems(android.net.Uri.parse("wear://*${DataLayerPaths.WORKOUT_STATE_PATH}"))
            .addOnSuccessListener { buffer ->
                try {
                    buffer.firstOrNull()?.let { item ->
                        val dataMap = DataMapItem.fromDataItem(item).dataMap
                        val payloadJson = dataMap.getString(DataLayerPaths.KEY_PAYLOAD_JSON)
                        if (payloadJson != null) {
                            val st = jsonSerializer.decodeFromString<WearWorkoutStatePayload>(payloadJson)
                            WearWorkoutStateHolder.updateState(st)
                        }
                    }
                } finally {
                    buffer.release()
                }
            }

        // 2. Pedir al móvil el estado activo maestro
        syncManager.sendCommandToMobile("REQUEST_STATE")
    }

    // Sensor óptico de pulso activo SOLO mientras la app está visible (se apaga al instante en onStop)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (heartRateManager.hasHeartRateCapability()) {
                heartRateManager.heartRateBpmFlow().collectLatest { bpm ->
                    currentBpm = bpm
                    syncManager.sendHeartRateToMobile(bpm)
                }
            }
        }
    }

    // Sincronización cuando llegan nuevos datos del móvil
    LaunchedEffect(workoutState) {
        if (workoutState.exerciseName.isNotBlank()) {
            localPhase = workoutState.phase
            localExerciseName = workoutState.exerciseName
            localSetOrCycle = if (workoutState.currentSetOrCycle > 0) workoutState.currentSetOrCycle else localSetOrCycle
            localTotalSets = if (workoutState.totalSetsOrCycles > 0) workoutState.totalSetsOrCycles else localTotalSets
            localRemainingSeconds = workoutState.remainingSeconds
            localTotalPhaseSec = if (workoutState.totalPhaseSeconds > 0) workoutState.totalPhaseSeconds else 60
            localIsRunning = workoutState.isRunning
            localIsTabata = workoutState.isTabata || workoutState.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.TABATA_REST)
        }
    }

    // Cuenta atrás local suave en el reloj
    LaunchedEffect(localIsRunning, localRemainingSeconds, localPhase) {
        if (localIsRunning && localRemainingSeconds > 0) {
            while (localIsRunning && localRemainingSeconds > 0) {
                delay(1000L)
                localRemainingSeconds = (localRemainingSeconds - 1).coerceAtLeast(0)

                // Pulso táctil en los últimos 3 segundos (3, 2, 1)
                if (localRemainingSeconds in 1..3) {
                    vibrateTick()
                }

                // Al llegar a cero
                if (localRemainingSeconds == 0) {
                    vibrateCue(longArrayOf(0, 200, 80, 250))
                    // La app del móvil gestiona la transición de fase maestra y la sincroniza al reloj.
                    // El reloj solo avisa con vibración y espera el estado maestro para evitar dobles saltos desfasados.
                    break
                }
            }
        }
    }

    val isRest = localPhase in listOf(IntervalPhase.TABATA_REST, IntervalPhase.STRENGTH_REST)
    val isWork = localPhase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.STRENGTH_SET, IntervalPhase.CARDIO_ACTIVE)

    // Colores de pantalla completa: VERDE en descanso (exacto a la app móvil 0xFF2E7D32), ROJO en trabajo Tábata, NEGRO en serie normal
    val screenBgColor = when {
        isRest -> Color(0xFF2E7D32) // Tono idéntico de verde PulseFit de la app móvil
        localIsTabata && isWork -> Color(0xFFB71C1C) // Rojo intenso de trabajo
        else -> Color(0xFF121212) // Fondo oscuro en serie
    }

    val maxSec = localTotalPhaseSec.coerceAtLeast(1).toFloat()
    val progress = (localRemainingSeconds / maxSec).coerceIn(0f, 1f)

    Scaffold(
        timeText = { TimeText() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(screenBgColor),
            contentAlignment = Alignment.Center
        ) {
            // Anillo circular de progreso visible durante descansos o Tábata
            if (isRest || localIsTabata) {
                CircularProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    indicatorColor = if (isRest) Color(0xFFA5D6A7) else Color(0xFFFF5252),
                    trackColor = Color(0x33FFFFFF),
                    strokeWidth = 5.dp
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 1. Cabecera superior compacta: Fase + Pulso Cardíaco
                Row(
                    modifier = Modifier.fillMaxWidth(0.9f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (localIsTabata) {
                            if (isRest) "😮‍💨 DESCANSO" else "🔥 TRABAJO"
                        } else if (isRest) {
                            "😮‍💨 DESCANSO"
                        } else {
                            "SERIE $localSetOrCycle/$localTotalSets"
                        },
                        style = MaterialTheme.typography.caption3,
                        color = if (isRest) Color(0xFFA5D6A7) else Color(0xFFFF8A80),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )

                    // Pulso en tiempo real medido por el sensor del reloj
                    Text(
                        text = if (currentBpm > 0) "♥ $currentBpm" else "♥ --",
                        style = MaterialTheme.typography.caption3,
                        color = Color(0xFFFF5252),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                // Nombre del ejercicio activo (toca para forzar sincronización con el móvil)
                Text(
                    text = localExerciseName,
                    style = MaterialTheme.typography.title3,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .clickable {
                            vibrateTick()
                            coroutineScope.launch {
                                syncManager.sendCommandToMobile("REQUEST_STATE")
                            }
                        }
                )

                Spacer(modifier = Modifier.height(4.dp))

                // 2. CONTENIDO SEGÚN LA FASE

                if (localIsTabata) {
                    // ==============================
                    // MODO TÁBATA INTERACTIVO
                    // ==============================
                    Text(
                        text = "Ronda $localSetOrCycle de $localTotalSets",
                        style = MaterialTheme.typography.caption2,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )

                    Text(
                        text = "%02d:%02d".format(localRemainingSeconds / 60, localRemainingSeconds % 60),
                        style = MaterialTheme.typography.display1,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Controles táctiles del Tábata: Pausar/Reanudar, Saltar, Salir
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Botón Reproducir / Pausar
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f))
                                .clickable {
                                    vibrateTick()
                                    localIsRunning = !localIsRunning
                                    coroutineScope.launch {
                                        syncManager.sendCommandToMobile("TOGGLE_TIMER")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (localIsRunning) "⏸" else "▶",
                                color = Color.White,
                                fontSize = 16.sp
                            )
                        }

                        // Botón Saltar Fase
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f))
                                .clickable {
                                    vibrateTick()
                                    if (localPhase == IntervalPhase.TABATA_WORK) {
                                        localPhase = IntervalPhase.TABATA_REST
                                    } else {
                                        localPhase = IntervalPhase.TABATA_WORK
                                        localSetOrCycle += 1
                                    }
                                    coroutineScope.launch {
                                        syncManager.sendCommandToMobile("SKIP_PHASE")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "⏭",
                                color = Color.White,
                                fontSize = 16.sp
                            )
                        }

                        // Botón Detener Tábata
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE53935))
                                .clickable {
                                    vibrateTick()
                                    localIsRunning = false
                                    localIsTabata = false
                                    localPhase = IntervalPhase.STRENGTH_SET
                                    coroutineScope.launch {
                                        syncManager.sendCommandToMobile("STOP_TABATA")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "⏹",
                                color = Color.White,
                                fontSize = 16.sp
                            )
                        }
                    }

                } else if (isRest) {
                    // ============================================
                    // MODO DESCANSO: PANTALLA COMPLETA EN VERDE
                    // ============================================
                    Text(
                        text = "%02d:%02d".format(localRemainingSeconds / 60, localRemainingSeconds % 60),
                        style = MaterialTheme.typography.display1,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Botón centrado para saltar el descanso
                    Button(
                        onClick = {
                            vibrateTick()
                            localPhase = IntervalPhase.STRENGTH_SET
                            localIsRunning = false
                            if (localSetOrCycle < localTotalSets) {
                                localSetOrCycle += 1
                            } else {
                                localSetOrCycle = 1
                            }
                            coroutineScope.launch {
                                syncManager.sendCommandToMobile("SKIP_REST")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = Color(0xFF2E7D32),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(36.dp)
                    ) {
                        Text(
                            text = "⏭ Saltar",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }

                } else {
                    // ============================================
                    // MODO SERIE NORMAL (EN EJERCICIO)
                    // ============================================
                    Text(
                        text = "Completa tus repeticiones",
                        style = MaterialTheme.typography.caption2,
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Botón Principal: Pone la pantalla en verde e inicia descanso
                    Button(
                        onClick = {
                            vibrateCue(longArrayOf(0, 180))
                            // Transición INMEDIATA a pantalla verde con cronómetro
                            localPhase = IntervalPhase.STRENGTH_REST
                            localIsRunning = true
                            localRemainingSeconds = if (workoutState.remainingSeconds > 0) workoutState.remainingSeconds else 60
                            localTotalPhaseSec = localRemainingSeconds
                            coroutineScope.launch {
                                syncManager.sendCommandToMobile("START_REST")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = Color(0xFF2E7D32),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(38.dp)
                    ) {
                        Text(
                            text = "⏱️ Descanso",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Botón Secundario: Pasar al siguiente ejercicio + Botón rápido ✕ Salir (ahorro batería)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.15f))
                                .clickable {
                                    vibrateTick()
                                    localSetOrCycle = 1
                                    coroutineScope.launch {
                                        syncManager.sendCommandToMobile("NEXT_EXERCISE")
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⏭ Sig.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFEEEEEE)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x55EF4444))
                                .clickable {
                                    vibrateTick()
                                    onCloseApp()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✕ Salir",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFCDD2)
                            )
                        }
                    }
                }
            }
        }
    }
}

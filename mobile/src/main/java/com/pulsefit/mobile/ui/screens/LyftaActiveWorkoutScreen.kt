package com.pulsefit.mobile.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.ScreenRotation
import com.pulsefit.mobile.LocalManualOrientationController
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.datalayer.IntervalPhase
import com.pulsefit.mobile.service.ExternalAudioApp
import com.pulsefit.mobile.ui.theme.LyftaColors
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutUiState
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import com.pulsefit.mobile.ui.viewmodel.DailyPlanExerciseItem
import com.pulsefit.mobile.ui.viewmodel.SessionEffortRating
import com.pulsefit.mobile.ui.viewmodel.WorkoutSetUiState
import com.pulsefit.mobile.ui.viewmodel.WorkoutTrainingMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Pantalla de Entrenamiento Activo estilo Lyfta:
 * - Cabecera fija con Duración en vivo, Volumen total (kg) y Series completadas.
 * - GPS de Superseries / Circuitos ("AHORA TOCA"): marca siempre qué ejercicio y serie corresponde
 *   y salta + hace scroll automático al siguiente ejercicio de la superserie al marcar ✓.
 * - Tabla limpia de series estilo Lyfta (SERIE | ANTERIOR | KG | REPS | ✓) con guardado instantáneo en Room.
 * - Miniaturas animadas 3D reales en cada ejercicio (toca para abrir animación completa + YouTube).
 * - Barra flotante de Descanso en vivo (sincronizada con Wear OS) y controles rápidos de Spotify/iVoox.
 */
@Composable
fun LyftaActiveWorkoutScreen(
    viewModel: ActiveWorkoutViewModel,
    onWorkoutFinishedNavigateHome: () -> Unit,
    onMinimizeToHub: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioDialog by rememberSaveable { mutableStateOf(false) }
    var inspectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    // Al volver de Netflix u otra app en segundo plano, sincronizar al instante el temporizador real de cardio
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncCardioTimerOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Mantener la pantalla encendida durante la sesión
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Auto-scroll suave cuando una superserie/circuito o calentamiento avanza al siguiente ejercicio
    LaunchedEffect(state.supersetScrollVersion) {
        if (state.supersetScrollVersion > 0) {
            val targetIdx = state.selectedPlanItemIndex.coerceIn(0, (state.effectiveDailyPlanItems.size - 1).coerceAtLeast(0))
            runCatching {
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    // El botón Atrás minimiza la sesión sin perder ni el cronómetro ni el progreso
    BackHandler {
        if (state.plankTabataExerciseIndex != null) {
            viewModel.stopTabataWorkout()
        } else {
            onMinimizeToHub()
        }
    }

    // Modo Tábata dedicado si está activo
    val isTabataActive = state.mode == WorkoutTrainingMode.TABATA &&
        (state.isTimerRunning || state.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.TABATA_REST))

    if (isTabataActive) {
        val isPlankInActiveWorkout = state.plankTabataExerciseIndex != null
        DedicatedTabataWorkoutScreen(
            state = state,
            viewModel = viewModel,
            onCloseOrFinish = {
                viewModel.stopTabataWorkout()
                if (!isPlankInActiveWorkout) {
                    onMinimizeToHub()
                }
            }
        )
        return
    }

    // Calculadora de discos
    val plateCalcEx = state.plateCalculatorExercise
    if (plateCalcEx != null) {
        PlateCalculatorDialog(
            initialTargetWeightKg = state.plateCalculatorWeightKg,
            exerciseName = plateCalcEx.name,
            onDismiss = { viewModel.closePlateCalculator() },
            onApplyWeightToCurrentExercise = { newW -> viewModel.applyPlateCalculatorWeight(newW) }
        )
    }

    // Modal de Animación Anatómica 3D + YouTube
    inspectedExercise?.let { ex ->
        LyftaExerciseAnimationDialog(
            exercise = ex,
            onOpenYouTube = { viewModel.openExerciseVideoDemo(ex.name) },
            onDismiss = { inspectedExercise = null }
        )
    }

    // Modal de Spotify / iVoox
    if (showAudioDialog) {
        LyftaAudioControlDialog(
            state = state,
            viewModel = viewModel,
            onDismiss = { showAudioDialog = false }
        )
    }

    // Diálogo de Finalizar Entrenamiento
    if (showFinishDialog) {
        LyftaFinishWorkoutDialog(
            planName = state.activePlanName.substringAfter(" • "),
            durationSeconds = state.sessionElapsedSeconds,
            totalVolumeKg = state.totalSessionVolumeKg,
            completedSets = state.completedSessionSets,
            avgBpm = viewModel.getSessionAverageHeartRate(),
            caloriesBurned = viewModel.calculateActiveSessionCalories(),
            onSelectRating = { rating ->
                showFinishDialog = false
                viewModel.finishWorkoutWithEffortRating(rating) {
                    onWorkoutFinishedNavigateHome()
                }
            },
            onDismiss = { showFinishDialog = false }
        )
    }

    // Diálogo de Descartar Entrenamiento
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = LyftaColors.CardDark,
            title = {
                Text(
                    text = "¿Descartar entrenamiento?",
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "Se cerrará la sesión actual sin contabilizarla en el historial.",
                    color = LyftaColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        viewModel.cancelActiveWorkout()
                        onMinimizeToHub()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Red)
                ) {
                    Text("Descartar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Seguir entrenando", color = LyftaColors.TextSecondary)
                }
            }
        )
    }

    val items = state.effectiveDailyPlanItems

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LyftaColors.BgDark)
    ) {
        // =========================================================================
        // 1. CABECERA FIJA ESTILO LYFTA (Minimizar, Título, Audio, Reloj, Finalizar)
        // =========================================================================
        Surface(
            color = LyftaColors.CardDark,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onMinimizeToHub) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Minimizar entrenamiento",
                                tint = LyftaColors.TextPrimary
                            )
                        }
                        Text(
                            text = state.activePlanName.substringAfter(" • ").ifBlank { state.activePlanName },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Reloj BPM compacto
                        Surface(
                            color = if (state.watchHeartRateBpm != null) LyftaColors.RedSoft else LyftaColors.CardElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.clickable { viewModel.forceSyncWithWatch() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = "BPM",
                                    tint = if (state.watchHeartRateBpm != null) LyftaColors.Red else LyftaColors.TextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = state.watchHeartRateBpm?.toString() ?: "--",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LyftaColors.TextPrimary
                                )
                            }
                        }

                        // Girar pantalla manualmente (giroscopio desactivado)
                        val orientationController = LocalManualOrientationController.current
                        IconButton(
                            onClick = { orientationController.toggleOrientation() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = if (orientationController.isLandscape) "Volver a vertical" else "Girar a horizontal",
                                tint = if (orientationController.isLandscape) LyftaColors.Blue else LyftaColors.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Audio rápido (Spotify / iVoox)
                        IconButton(
                            onClick = { showAudioDialog = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Audio",
                                tint = LyftaColors.SpotifyGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Botón Finalizar estilo Lyfta
                        Button(
                            onClick = { showFinishDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LyftaColors.Green,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = "Finalizar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // Tira de 3 métricas en tiempo real (Duración • Volumen • Series)
                val hrs = state.sessionElapsedSeconds / 3600
                val mins = (state.sessionElapsedSeconds % 3600) / 60
                val secs = state.sessionElapsedSeconds % 60
                val durationLabel = if (hrs > 0) {
                    String.format(Locale.getDefault(), "%d:%02d:%02d", hrs, mins, secs)
                } else {
                    String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
                }
                val volFormatted = if (state.totalSessionVolumeKg >= 1000f) {
                    String.format(Locale.getDefault(), "%,.0f kg", state.totalSessionVolumeKg)
                } else {
                    "${state.totalSessionVolumeKg.toInt()} kg"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LyftaLiveMetricCell(label = "Duración", value = durationLabel, valueColor = LyftaColors.Blue)
                    LyftaLiveMetricCell(label = "Volumen", value = volFormatted, valueColor = LyftaColors.TextPrimary)
                    LyftaLiveMetricCell(
                        label = "Series",
                        value = "${state.completedSessionSets}/${state.totalSessionSets}",
                        valueColor = if (state.completedSessionSets > 0) LyftaColors.Green else LyftaColors.TextPrimary
                    )
                }

                HorizontalDivider(color = LyftaColors.BorderSubtle, thickness = 1.dp)
            }
        }

        // =========================================================================
        // 2. GPS FIJO DE SUPERSERIES / CIRCUITO ("AHORA TOCA")
        // =========================================================================
        val activeIdx = state.selectedPlanItemIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val activeItem = items.getOrNull(activeIdx)
        if (activeItem != null) {
            LyftaActiveSupersetGuideBanner(
                allItems = items,
                activeIndex = activeIdx,
                activeItem = activeItem,
                onJumpToIndex = { targetIdx ->
                    viewModel.selectDailyPlanExercise(targetIdx)
                    scope.launch {
                        runCatching { listState.animateScrollToItem(targetIdx) }
                    }
                },
                onOpenAnimation = { inspectedExercise = activeItem.exercise },
                onToggleCircuitMode = { viewModel.toggleWorkoutCircuitMode() }
            )
        }

        // =========================================================================
        // 3. LISTADO SCROLLABLE DE EJERCICIOS ESTILO LYFTA (CON BARRAS DE SUPERSERIE)
        // =========================================================================
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(
                items = items,
                key = { idx, item -> "${item.exercise.id}_$idx" }
            ) { exIndex, item ->
                val isCurrentActive = exIndex == activeIdx
                val isTrueCardioOrWarmup = item.mode == WorkoutTrainingMode.CARDIO ||
                    item.exercise.id in ActiveWorkoutViewModel.CARDIO_EXERCISE_IDS

                LyftaExerciseCard(
                    exerciseIndex = exIndex,
                    item = item,
                    isActiveExercise = isCurrentActive,
                    isTrueCardioOrWarmup = isTrueCardioOrWarmup,
                    onSelectAsActive = { viewModel.selectDailyPlanExercise(exIndex) },
                    onOpenAnimation = { inspectedExercise = item.exercise },
                    onToggleSupersetLink = { viewModel.toggleSupersetLinkWithNext(exIndex) },
                    onOpenPlateCalculator = {
                        viewModel.openPlateCalculator(exIndex, item.exercise, item.weightKg)
                    },
                    onWeightChange = { setIdx, text ->
                        viewModel.updateSetWeightInput(exIndex, setIdx, text)
                    },
                    onRepsChange = { setIdx, text ->
                        viewModel.updateSetRepsInput(exIndex, setIdx, text)
                    },
                    onCycleSetType = { setIdx ->
                        viewModel.cycleSetTypeTag(exIndex, setIdx)
                    },
                    onToggleSetDone = { setIdx ->
                        viewModel.toggleSetCompleted(exIndex, setIdx)
                    },
                    onAddSet = {
                        viewModel.addSetToExercise(exIndex)
                    },
                    onCompleteCardio = { mins ->
                        viewModel.completeCardioExercise(exIndex, mins)
                    },
                    onSelectFinalCardioMachine = { newCardioId ->
                        viewModel.swapFinalCardioExercise(exIndex, newCardioId)
                    },
                    cardioTimerRunning = state.isCardioTimerRunning && state.activeCardioExerciseIndex == exIndex,
                    cardioTimerRemainingSec = if (state.activeCardioExerciseIndex == exIndex) state.activeCardioRemainingSec else null,
                    onToggleCardioTimer = { targetMins ->
                        viewModel.toggleCardioBlockTimer(exIndex, targetMins)
                    },
                    onAddCardioMinute = { targetMins ->
                        viewModel.addMinuteToCardioBlockTimer(exIndex, targetMins)
                    },
                    onChangeCardioTargetMinutes = { newMins ->
                        viewModel.resetCardioBlockTargetMinutes(exIndex, newMins)
                    },
                    onStartPlankTabata = { workSec, restSec ->
                        viewModel.startPlankTabataForExercise(exIndex, workSec, restSec)
                    }
                )
            }

            // Botones finales de la sesión
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showFinishDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LyftaColors.Green,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Finalizar y Guardar Entrenamiento",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black
                        )
                    }

                    TextButton(
                        onClick = { showDiscardDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Descartar entrenamiento",
                            color = LyftaColors.Red,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // =========================================================================
        // 4. BARRA INFERIOR FIJA: TEMPORIZADOR DE DESCANSO O MINI-PLAYER SPOTIFY/IVOOX
        // =========================================================================
        if (state.isTimerRunning) {
            LyftaFloatingRestTimerBar(
                remainingSeconds = state.remainingSeconds,
                totalSeconds = state.restDurationSec.coerceAtLeast(1),
                onMinus15 = { viewModel.updateStrengthRestSec(-15) },
                onPlus15 = { viewModel.updateStrengthRestSec(15) },
                onSkip = { viewModel.skipRestTimer() }
            )
        } else {
            LyftaBottomMediaMiniBar(
                onSpotify = { viewModel.launchExternalAudioApp(ExternalAudioApp.SPOTIFY) },
                onIvoox = { viewModel.launchExternalAudioApp(ExternalAudioApp.IVOOX) },
                onPrev = { viewModel.mediaPrevious() },
                onPlayPause = { viewModel.mediaPlayPause() },
                onNext = { viewModel.mediaNext() }
            )
        }
    }
}

@Composable
private fun LyftaLiveMetricCell(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LyftaColors.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

/**
 * Banner GPS siempre visible en la parte superior del entrenamiento:
 * - Si el ejercicio pertenece a una Superserie (A1+A2) o Circuito (C1+C2+C3+C4),
 *   muestra la ronda actual, las fichas interactivas de cada estación ([✓ C1] → [▶ C2] → [C3])
 *   y exactamente qué ejercicio corresponde ahora.
 * - Si es un ejercicio individual, muestra qué serie toca y botón directo para saltar a él.
 */
@Composable
private fun LyftaActiveSupersetGuideBanner(
    allItems: List<DailyPlanExerciseItem>,
    activeIndex: Int,
    activeItem: DailyPlanExerciseItem,
    onJumpToIndex: (Int) -> Unit,
    onOpenAnimation: () -> Unit,
    onToggleCircuitMode: () -> Unit
) {
    val hasAnyCircuit = allItems.count { it.supersetGroup.isNotBlank() } >= 2
    val groupChar = activeItem.supersetGroup.firstOrNull()?.uppercaseChar()
    val groupStations = if (groupChar != null) {
        allItems.mapIndexedNotNull { idx, it ->
            if (it.supersetGroup.firstOrNull()?.uppercaseChar() == groupChar) idx to it else null
        }
    } else emptyList()

    val isSuperset = groupStations.size > 1
    val accentColor = if (isSuperset) LyftaColors.supersetColor(activeItem.supersetGroup) else LyftaColors.Blue
    val bgTint = if (isSuperset) LyftaColors.supersetBgColor(activeItem.supersetGroup) else LyftaColors.BlueSoft

    val nextIncompleteSetIdx = activeItem.setsList.indexOfFirst { !it.isCompleted }.takeIf { it >= 0 }
        ?: (activeItem.setsList.size - 1).coerceAtLeast(0)
    val currentRound = nextIncompleteSetIdx + 1
    val totalRounds = activeItem.setsList.size.coerceAtLeast(1)

    Surface(
        color = bgTint,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = accentColor,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (isSuperset) {
                                val label = if (groupChar == 'C') "CIRCUITO" else "SUPERSERIE $groupChar"
                                "$label • R$currentRound/$totalRounds"
                            } else {
                                "AHORA TOCA"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (accentColor == LyftaColors.Amber) Color.Black else Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeItem.exercise.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = LyftaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Alternar entre Por Series (descanso entre series) y Circuito (0s entre estaciones)
                    Surface(
                        color = if (hasAnyCircuit) LyftaColors.AmberSoft else LyftaColors.CardElevated,
                        border = BorderStroke(1.dp, if (hasAnyCircuit) LyftaColors.Amber else LyftaColors.BorderSubtle),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable { onToggleCircuitMode() }
                    ) {
                        Text(
                            text = if (hasAnyCircuit) "🔁 Circuito" else "🏋️ Series",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAnyCircuit) LyftaColors.Amber else LyftaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = LyftaColors.CardElevated,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable { onOpenAnimation() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircleOutline,
                                contentDescription = "Ver técnica",
                                tint = LyftaColors.TextPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Guía",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextPrimary
                            )
                        }
                    }

                    Surface(
                        color = accentColor.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable { onJumpToIndex(activeIndex) }
                    ) {
                        Text(
                            text = "Ir ↓",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Fichas interactivas de cada estación de la superserie/circuito en la ronda actual
            if (isSuperset) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    groupStations.forEachIndexed { pos, (stationIdx, stationItem) ->
                        val isStationActive = stationIdx == activeIndex
                        val doneThisRound = stationItem.setsList.getOrNull(nextIncompleteSetIdx)?.isCompleted == true
                        Surface(
                            color = when {
                                isStationActive -> accentColor
                                doneThisRound -> LyftaColors.GreenSoft
                                else -> LyftaColors.CardDark
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isStationActive -> accentColor
                                    doneThisRound -> LyftaColors.Green
                                    else -> LyftaColors.BorderSubtle
                                }
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.clickable { onJumpToIndex(stationIdx) }
                        ) {
                            Text(
                                text = when {
                                    doneThisRound -> "✓ ${stationItem.supersetGroup}"
                                    isStationActive -> "▶ ${stationItem.supersetGroup}: ${stationItem.exercise.name.take(14)}"
                                    else -> "${stationItem.supersetGroup}: ${stationItem.exercise.name.take(10)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isStationActive) FontWeight.Black else FontWeight.SemiBold,
                                color = when {
                                    isStationActive && accentColor == LyftaColors.Amber -> Color.Black
                                    isStationActive -> Color.White
                                    doneThisRound -> LyftaColors.Green
                                    else -> LyftaColors.TextSecondary
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (pos < groupStations.lastIndex) {
                            Text("→", color = LyftaColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de Ejercicio estilo Lyfta:
 * - Barra vertical izquierda de color si pertenece a una superserie/circuito.
 * - Miniatura 3D animada (toca para abrir animación + YouTube).
 * - Tabla limpia de series (SERIE | ANTERIOR | KG | REPS | ✓) o Temporizador de Calentamiento/Cardio.
 */
@Composable
private fun LyftaExerciseCard(
    exerciseIndex: Int,
    item: DailyPlanExerciseItem,
    isActiveExercise: Boolean,
    isTrueCardioOrWarmup: Boolean,
    onSelectAsActive: () -> Unit,
    onOpenAnimation: () -> Unit,
    onToggleSupersetLink: () -> Unit,
    onOpenPlateCalculator: () -> Unit,
    onWeightChange: (Int, String) -> Unit,
    onRepsChange: (Int, String) -> Unit,
    onCycleSetType: (Int) -> Unit,
    onToggleSetDone: (Int) -> Unit,
    onAddSet: () -> Unit,
    onCompleteCardio: (Int) -> Unit,
    onSelectFinalCardioMachine: (Long) -> Unit,
    cardioTimerRunning: Boolean = false,
    cardioTimerRemainingSec: Int? = null,
    onToggleCardioTimer: (Int) -> Unit = {},
    onAddCardioMinute: (Int) -> Unit = {},
    onChangeCardioTargetMinutes: (Int) -> Unit = {},
    onStartPlankTabata: (Int, Int) -> Unit
) {
    val hasSuperset = item.supersetGroup.isNotBlank()
    val supersetColor = if (hasSuperset) LyftaColors.supersetColor(item.supersetGroup) else LyftaColors.Blue
    val isAllDone = item.isAllCompleted
    val isBodyweightNoWeight = ActiveWorkoutViewModel.isBodyweightNoWeightExercise(
        item.exercise.id,
        item.exercise.name,
        item.exercise.muscleGroup
    )
    val isPlankExercise = ActiveWorkoutViewModel.isPlankTimerExercise(item.exercise.id, item.exercise.name)

    val borderColor = when {
        isActiveExercise -> supersetColor
        isAllDone -> LyftaColors.Green.copy(alpha = 0.5f)
        else -> LyftaColors.BorderSubtle
    }

    Surface(
        color = LyftaColors.CardDark,
        border = BorderStroke(if (isActiveExercise) 1.5.dp else 1.dp, borderColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectAsActive() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Barra vertical izquierda estilo Lyfta para agrupar visualmente Superseries / Circuitos
            if (hasSuperset) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(supersetColor)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cabecera del Ejercicio (Miniatura 3D + Título + Acciones)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Miniatura 3D animada real (toca para abrir guía completa + YouTube)
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable { onOpenAnimation() }
                    ) {
                        ExerciseAnatomicalThumbnail(
                            exerciseId = item.exercise.id,
                            exerciseName = item.exercise.name,
                            patternCode = item.exercise.animationUrlOrAsset,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (hasSuperset) {
                                Surface(
                                    color = supersetColor.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = item.supersetGroup,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = supersetColor,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isActiveExercise) {
                                Surface(
                                    color = supersetColor,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "▶ AHORA",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = if (supersetColor == LyftaColors.Amber) Color.Black else Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            } else if (isAllDone) {
                                Surface(
                                    color = LyftaColors.GreenSoft,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "✓ HECHO",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = LyftaColors.Green,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = item.exercise.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isActiveExercise) supersetColor else LyftaColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val isUnilateralSide = !isBodyweightNoWeight &&
                            ActiveWorkoutViewModel.isUnilateralPerSideExercise(item.exercise.id, item.exercise.name)
                        val isBilateralDb = !isBodyweightNoWeight && !isUnilateralSide &&
                            ActiveWorkoutViewModel.volumeMultiplierForExercise(item.exercise.id, item.exercise.name) == 2f
                        val isCalves = item.exercise.id == 53L
                        Text(
                            text = when {
                                isPlankExercise -> "${item.exercise.muscleGroup} • Tábata automático móvil + reloj"
                                isBodyweightNoWeight -> "${item.exercise.muscleGroup} • peso corporal (sin carga)"
                                isCalves -> "${item.exercise.muscleGroup} • por pierna (escalón sin peso o máquina)"
                                isUnilateralSide -> "${item.exercise.muscleGroup} • por lado (×2 vol.)"
                                isBilateralDb -> "${item.exercise.muscleGroup} • peso por mancuerna (×2 vol.)"
                                else -> item.exercise.muscleGroup
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LyftaColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Botones rápidos: Superserie (🔗) + Calculadora discos (🏋️) + Animación/YouTube (▶)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!isTrueCardioOrWarmup) {
                            IconButton(
                                onClick = onToggleSupersetLink,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasSuperset) Icons.Default.LinkOff else Icons.Default.Link,
                                    contentDescription = if (hasSuperset) "Quitar de superserie" else "Unir en superserie",
                                    tint = if (hasSuperset) supersetColor else LyftaColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (!isBodyweightNoWeight) {
                                IconButton(
                                    onClick = onOpenPlateCalculator,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FitnessCenter,
                                        contentDescription = "Calculadora de discos",
                                        tint = LyftaColors.TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenAnimation,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircleOutline,
                                contentDescription = "Animación y YouTube",
                                tint = LyftaColors.Blue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // =========================================================================
                // CUERPO: CARDIO / CALENTAMIENTO vs TABLA DE SERIES LYFTA
                // =========================================================================
                if (isTrueCardioOrWarmup) {
                    val isWarmup = item.exercise.id == 127L
                    LyftaCardioWarmupBody(
                        exerciseId = item.exercise.id,
                        targetMinutes = item.cardioMinutes.takeIf { it > 0 } ?: (if (isWarmup) 5 else 15),
                        isCompleted = isAllDone,
                        isFinalCardio = !isWarmup,
                        isTimerRunning = cardioTimerRunning,
                        externalRemainingSec = cardioTimerRemainingSec,
                        onToggleTimer = onToggleCardioTimer,
                        onAddMinute = onAddCardioMinute,
                        onChangeTargetMinutes = onChangeCardioTargetMinutes,
                        onSelectCardioMachine = onSelectFinalCardioMachine,
                        onComplete = onCompleteCardio
                    )
                } else {
                    if (isPlankExercise) {
                        val defaultPlankWork = item.setsList.firstOrNull()?.repsInput?.toIntOrNull()?.takeIf { it in 10..180 }
                            ?: if (item.exercise.id == 88L) 30 else 45
                        val defaultPlankRest = if (item.exercise.id == 88L) 20 else 35
                        var plankWorkSec by rememberSaveable(item.exercise.id) { mutableIntStateOf(defaultPlankWork) }
                        val pendingRounds = item.setsList.count { !it.isCompleted }.coerceAtLeast(1)

                        Surface(
                            color = Color(0xFF2B1418),
                            border = BorderStroke(1.dp, LyftaColors.Red.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val isSidePlankSuperset = hasSuperset &&
                                        (item.exercise.id == 88L || item.exercise.name.contains("lateral", ignoreCase = true))
                                    Text(
                                        text = if (isSidePlankSuperset) {
                                            "🔥 Tábata Superserie (Móvil + Reloj)"
                                        } else {
                                            "🔥 Tábata Plancha (Móvil + Reloj)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFFF8A80)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 3.dp)
                                    ) {
                                        Surface(
                                            color = LyftaColors.InputDark,
                                            shape = RoundedCornerShape(5.dp),
                                            modifier = Modifier.clickable {
                                                plankWorkSec = (plankWorkSec - 5).coerceIn(15, 120)
                                            }
                                        ) {
                                            Text("-5s", color = LyftaColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                        Text(
                                            text = if (isSidePlankSuperset) {
                                                "${plankWorkSec}s/lado • 10s giro"
                                            } else {
                                                "${plankWorkSec}s / ${defaultPlankRest}s × $pendingRounds"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = LyftaColors.TextPrimary
                                        )
                                        Surface(
                                            color = LyftaColors.InputDark,
                                            shape = RoundedCornerShape(5.dp),
                                            modifier = Modifier.clickable {
                                                plankWorkSec = (plankWorkSec + 5).coerceIn(15, 120)
                                            }
                                        ) {
                                            Text("+5s", color = LyftaColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onStartPlankTabata(plankWorkSec, defaultPlankRest) },
                                    colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Red),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("▶ Tábata", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }

                    if (!isBodyweightNoWeight && item.progressionHint.isNotBlank()) {
                        Surface(
                            color = if (item.progressionHint.startsWith("📈")) LyftaColors.GreenSoft else LyftaColors.BlueSoft,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = item.progressionHint,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (item.progressionHint.startsWith("📈")) LyftaColors.Green else LyftaColors.Blue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Cabecera de columnas estilo Lyfta (sin columna KG en abdominales sin peso ni estiramientos)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SERIE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(38.dp)
                        )
                        Text(
                            text = "ANTERIOR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isBodyweightNoWeight) {
                            val isUnilateralHdr = ActiveWorkoutViewModel.isUnilateralPerSideExercise(item.exercise.id, item.exercise.name)
                            val isBilateralDumbbellHeader = !isUnilateralHdr &&
                                ActiveWorkoutViewModel.volumeMultiplierForExercise(item.exercise.id, item.exercise.name) == 2f
                            Text(
                                text = when {
                                    isUnilateralHdr -> "KG/LADO"
                                    isBilateralDumbbellHeader -> "KG/MANC"
                                    else -> "KG"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isBilateralDumbbellHeader || isUnilateralHdr) LyftaColors.Blue else LyftaColors.TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(72.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (isPlankExercise) "SEG" else "REPS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(if (isBodyweightNoWeight) 82.dp else 60.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "✓",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(40.dp)
                        )
                    }

                    val nextIncompleteIdx = item.setsList.indexOfFirst { !it.isCompleted }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.setsList.forEachIndexed { setIndex, setUi ->
                            val isNextTargetRow = isActiveExercise && setIndex == nextIncompleteIdx
                            LyftaSetRow(
                                setUi = setUi,
                                isNextTargetRow = isNextTargetRow,
                                hideWeightColumn = isBodyweightNoWeight,
                                accentColor = supersetColor,
                                onCycleSetType = { onCycleSetType(setIndex) },
                                onCopyPrevious = {
                                    if (isBodyweightNoWeight) {
                                        val bwNum = Regex("([0-9]+)").find(setUi.previousPerformanceText)?.groupValues?.getOrNull(1)
                                        if (bwNum != null) onRepsChange(setIndex, bwNum)
                                    } else {
                                        // Extrae "30kg × 10" para rellenar rápido al tocar
                                        val regex = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*kg\\s*[×x]\\s*([0-9]+)", RegexOption.IGNORE_CASE)
                                        val match = regex.find(setUi.previousPerformanceText)
                                        if (match != null) {
                                            onWeightChange(setIndex, match.groupValues[1])
                                            onRepsChange(setIndex, match.groupValues[2])
                                        }
                                    }
                                },
                                onWeightChange = { onWeightChange(setIndex, it) },
                                onRepsChange = { onRepsChange(setIndex, it) },
                                onToggleDone = { onToggleSetDone(setIndex) }
                            )
                        }
                    }

                    // Botón sutil "+ Añadir Serie" estilo Lyfta
                    Surface(
                        color = LyftaColors.CardElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAddSet() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = LyftaColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Añadir Serie",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyftaSetRow(
    setUi: WorkoutSetUiState,
    isNextTargetRow: Boolean,
    hideWeightColumn: Boolean = false,
    accentColor: Color,
    onCycleSetType: () -> Unit,
    onCopyPrevious: () -> Unit,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onToggleDone: () -> Unit
) {
    val rowBg = when {
        setUi.isCompleted -> LyftaColors.GreenSoft
        isNextTargetRow -> accentColor.copy(alpha = 0.14f)
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Número de serie o tipo (1, 2, W, D, F)
            val badgeText = if (setUi.setTypeTag == "N" || setUi.setTypeTag.isBlank()) {
                "${setUi.setNumber}"
            } else {
                setUi.setTypeTag
            }
            val badgeColor = when (setUi.setTypeTag) {
                "W" -> LyftaColors.Amber
                "D" -> LyftaColors.Purple
                "F" -> LyftaColors.Red
                else -> if (isNextTargetRow) accentColor else LyftaColors.TextPrimary
            }

            Surface(
                color = if (setUi.isCompleted) LyftaColors.Green.copy(alpha = 0.2f) else LyftaColors.InputDark,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .width(34.dp)
                    .height(34.dp)
                    .clickable { onCycleSetType() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                        color = if (setUi.isCompleted) LyftaColors.Green else badgeColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Marca Anterior (toca para copiar)
            val cleanPrev = if (setUi.previousPerformanceText.length > 16 || setUi.previousPerformanceText.contains("determinar", ignoreCase = true)) {
                "—"
            } else {
                setUi.previousPerformanceText.ifBlank { "—" }
            }
            Text(
                text = cleanPrev,
                style = MaterialTheme.typography.labelSmall,
                color = LyftaColors.TextMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onCopyPrevious() }
                    .padding(horizontal = 2.dp)
            )

            // Campo KG (oculto en abdominales con peso corporal y estiramientos)
            if (!hideWeightColumn) {
                Surface(
                    color = if (setUi.isCompleted) Color(0xFF0A221B) else LyftaColors.InputDark,
                    border = BorderStroke(
                        1.dp,
                        if (isNextTargetRow) accentColor.copy(alpha = 0.6f) else Color.Transparent
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .width(72.dp)
                        .height(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BasicTextField(
                            value = setUi.weightInput,
                            onValueChange = onWeightChange,
                            textStyle = TextStyle(
                                color = LyftaColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(LyftaColors.Blue),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
            }

            // Campo REPS / SEG (estilo Lyfta)
            Surface(
                color = if (setUi.isCompleted) Color(0xFF0A221B) else LyftaColors.InputDark,
                border = BorderStroke(
                    1.dp,
                    if (isNextTargetRow) accentColor.copy(alpha = 0.6f) else Color.Transparent
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .width(if (hideWeightColumn) 82.dp else 60.dp)
                    .height(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = setUi.repsInput,
                        onValueChange = onRepsChange,
                        textStyle = TextStyle(
                            color = LyftaColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(LyftaColors.Blue),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Botón Checkmark ✓ (marca serie como completada, guarda en Room y avanza superserie!)
            Surface(
                color = if (setUi.isCompleted) LyftaColors.Green else LyftaColors.InputDark,
                border = BorderStroke(
                    1.dp,
                    when {
                        setUi.isCompleted -> LyftaColors.Green
                        isNextTargetRow -> accentColor
                        else -> LyftaColors.BorderBright
                    }
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .width(40.dp)
                    .height(36.dp)
                    .clickable { onToggleDone() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completar serie",
                        tint = if (setUi.isCompleted) Color.Black else LyftaColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (setUi.isPersonalRecord) {
            Text(
                text = "🏆 ¡Mejor marca! ${setUi.weightInput} kg × ${setUi.repsInput} (máx. est. 1 rep: ${setUi.estimated1Rm} kg)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = LyftaColors.Gold,
                modifier = Modifier.padding(start = 40.dp, top = 3.dp)
            )
        }
    }
}

/**
 * Bloque compacto para Calentamiento y Cardio (con selector rápido Bici / Elíptica / Remo C2 / Esquí / Cinta en cardio final,
 * y controles de minutos, velocidad km/h e inclinación % cuando se elige Cinta).
 */
@Composable
private fun LyftaCardioWarmupBody(
    exerciseId: Long,
    targetMinutes: Int,
    isCompleted: Boolean,
    isFinalCardio: Boolean,
    isTimerRunning: Boolean,
    externalRemainingSec: Int?,
    onToggleTimer: (Int) -> Unit,
    onAddMinute: (Int) -> Unit,
    onChangeTargetMinutes: (Int) -> Unit,
    onSelectCardioMachine: (Long) -> Unit,
    onComplete: (Int) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cardioPrefs = remember { context.getSharedPreferences("pulsefit_profile_prefs", android.content.Context.MODE_PRIVATE) }
    val isTreadmill = exerciseId == 119L

    var treadmillMinutes by rememberSaveable {
        mutableIntStateOf(cardioPrefs.getInt("treadmill_minutes", targetMinutes.coerceAtLeast(15)))
    }
    var treadmillSpeedKmh by rememberSaveable {
        mutableStateOf(cardioPrefs.getFloat("treadmill_speed_kmh", 4.5f))
    }
    var treadmillInclinePct by rememberSaveable {
        mutableIntStateOf(cardioPrefs.getInt("treadmill_incline_pct", 6))
    }

    val effectiveTargetMinutes = if (isTreadmill && isFinalCardio) treadmillMinutes else targetMinutes
    val secondsLeft = externalRemainingSec?.takeIf { it > 0 || isTimerRunning } ?: (effectiveTargetMinutes * 60)
    val running = isTimerRunning

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60
    val cardioChoices = listOf(
        120L to "🚴 Bici",
        117L to "🏃 Elíptica",
        122L to "🚣 Remo C2",
        137L to "⛷️ Esquí",
        119L to "🚶 Cinta"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isFinalCardio) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cardioChoices.forEach { (id, label) ->
                    val selected = exerciseId == id
                    Surface(
                        color = if (selected) LyftaColors.Blue else LyftaColors.CardElevated,
                        border = BorderStroke(1.dp, if (selected) LyftaColors.Blue else LyftaColors.BorderSubtle),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { onSelectCardioMachine(id) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else LyftaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Panel específico para Cinta Inclinada (minutos, velocidad km/h e inclinación %)
        if (isFinalCardio && isTreadmill) {
            Surface(
                color = LyftaColors.CardElevated,
                border = BorderStroke(1.dp, LyftaColors.Blue.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🚶 Caminata Inclinada (Cinta)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(15, 20, 30).forEach { presetMin ->
                                val active = treadmillMinutes == presetMin
                                Surface(
                                    color = if (active) LyftaColors.Blue else LyftaColors.InputDark,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.clickable {
                                        treadmillMinutes = presetMin
                                        onChangeTargetMinutes(presetMin)
                                        cardioPrefs.edit().putInt("treadmill_minutes", presetMin).apply()
                                    }
                                ) {
                                    Text(
                                        text = "${presetMin}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else LyftaColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Velocidad (km/h)
                        Surface(
                            color = LyftaColors.InputDark,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "−",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = LyftaColors.Blue,
                                    modifier = Modifier
                                        .clickable {
                                            val next = ((treadmillSpeedKmh - 0.2f).coerceIn(2.5f, 9.0f) * 10f).toInt() / 10f
                                            treadmillSpeedKmh = next
                                            cardioPrefs.edit().putFloat("treadmill_speed_kmh", next).apply()
                                        }
                                        .padding(horizontal = 6.dp)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = String.format(Locale.getDefault(), "%.1f km/h", treadmillSpeedKmh),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black,
                                        color = LyftaColors.TextPrimary
                                    )
                                    Text(
                                        text = "Velocidad",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = LyftaColors.TextMuted
                                    )
                                }
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = LyftaColors.Blue,
                                    modifier = Modifier
                                        .clickable {
                                            val next = ((treadmillSpeedKmh + 0.2f).coerceIn(2.5f, 9.0f) * 10f).toInt() / 10f
                                            treadmillSpeedKmh = next
                                            cardioPrefs.edit().putFloat("treadmill_speed_kmh", next).apply()
                                        }
                                        .padding(horizontal = 6.dp)
                                )
                            }
                        }

                        // Inclinación (%)
                        Surface(
                            color = LyftaColors.InputDark,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "−",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = LyftaColors.Amber,
                                    modifier = Modifier
                                        .clickable {
                                            val next = (treadmillInclinePct - 1).coerceIn(0, 15)
                                            treadmillInclinePct = next
                                            cardioPrefs.edit().putInt("treadmill_incline_pct", next).apply()
                                        }
                                        .padding(horizontal = 6.dp)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${treadmillInclinePct}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black,
                                        color = LyftaColors.TextPrimary
                                    )
                                    Text(
                                        text = "Inclinación",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = LyftaColors.TextMuted
                                    )
                                }
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = LyftaColors.Amber,
                                    modifier = Modifier
                                        .clickable {
                                            val next = (treadmillInclinePct + 1).coerceIn(0, 15)
                                            treadmillInclinePct = next
                                            cardioPrefs.edit().putInt("treadmill_incline_pct", next).apply()
                                        }
                                        .padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }

                    val reached12330 = treadmillMinutes >= 30 && treadmillSpeedKmh >= 4.75f && treadmillInclinePct >= 12
                    Surface(
                        color = if (reached12330) LyftaColors.GreenSoft else LyftaColors.BlueSoft,
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (reached12330) {
                                "🏆 ¡Objetivo 12-3-30 alcanzado! (30 min • 4,8 km/h • 12% sin agarrarte)"
                            } else {
                                "🎯 Meta final (Método 12-3-30): 30 min • 4,8 km/h • 12% inclinación sin agarrarte a las barras"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (reached12330) LyftaColors.Green else LyftaColors.Blue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isCompleted) LyftaColors.GreenSoft else LyftaColors.CardElevated)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isTreadmill && isFinalCardio) {
                        "$effectiveTargetMinutes min • ${String.format(Locale.getDefault(), "%.1f", treadmillSpeedKmh)} km/h • ${treadmillInclinePct}%"
                    } else {
                        "Tiempo objetivo: $effectiveTargetMinutes min"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LyftaColors.TextSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = if (running) LyftaColors.Green else LyftaColors.TextPrimary
                    )
                    Surface(
                        color = LyftaColors.InputDark,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable { onAddMinute(effectiveTargetMinutes) }
                    ) {
                        Text(
                            text = "+1m",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onToggleTimer(effectiveTargetMinutes) },
                    border = BorderStroke(1.dp, LyftaColors.BorderBright),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (running) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = LyftaColors.TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (running) "Pausar" else "Iniciar",
                        color = LyftaColors.TextPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        onComplete(effectiveTargetMinutes)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCompleted) LyftaColors.GreenSoft else LyftaColors.Green,
                        contentColor = if (isCompleted) LyftaColors.Green else Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isCompleted) "Hecho" else "Completar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        if (running) {
            Text(
                text = "📺 Puedes abrir Netflix o bloquear pantalla: el reloj sigue por hora real, se ve en tu reloj y se marca ✓ solo al terminar.",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                color = LyftaColors.Green,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

/**
 * Barra flotante de descanso estilo Lyfta en la parte inferior de la pantalla.
 */
@Composable
private fun LyftaFloatingRestTimerBar(
    remainingSeconds: Int,
    totalSeconds: Int,
    onMinus15: () -> Unit,
    onPlus15: () -> Unit,
    onSkip: () -> Unit
) {
    val m = remainingSeconds / 60
    val s = remainingSeconds % 60
    val progress = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = LyftaColors.CardDark,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = LyftaColors.Blue,
                trackColor = LyftaColors.InputDark
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⏳ DESCANSO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.Blue
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d", m, s),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.TextPrimary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = LyftaColors.InputDark,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onMinus15() }
                    ) {
                        Text(
                            text = "-15s",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    Surface(
                        color = LyftaColors.InputDark,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onPlus15() }
                    ) {
                        Text(
                            text = "+15s",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    Button(
                        onClick = onSkip,
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Saltar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Barra mini-reproductor compacta para Spotify e iVoox en la parte inferior del entrenamiento.
 */
@Composable
private fun LyftaBottomMediaMiniBar(
    onSpotify: () -> Unit,
    onIvoox: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = LyftaColors.CardDark,
        border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = LyftaColors.SpotifyGreen.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onSpotify() }
                ) {
                    Text(
                        text = "🎵 Spotify",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LyftaColors.SpotifyGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = LyftaColors.IvooxOrange.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onIvoox() }
                ) {
                    Text(
                        text = "🎙️ iVoox",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LyftaColors.IvooxOrange,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = LyftaColors.CardElevated,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { onPrev() }
                ) {
                    Text("⏮", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontSize = 13.sp)
                }
                Surface(
                    color = LyftaColors.Blue,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { onPlayPause() }
                ) {
                    Text("⏯", color = Color.White, modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp), fontSize = 13.sp)
                }
                Surface(
                    color = LyftaColors.CardElevated,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { onNext() }
                ) {
                    Text("⏭", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun LyftaFinishWorkoutDialog(
    planName: String,
    durationSeconds: Long,
    totalVolumeKg: Float,
    completedSets: Int,
    avgBpm: Int,
    caloriesBurned: Int,
    onSelectRating: (SessionEffortRating) -> Unit,
    onDismiss: () -> Unit
) {
    val mins = (durationSeconds / 60).coerceAtLeast(1)
    val durationDisplay = if (mins >= 60) {
        val h = mins / 60
        val m = mins % 60
        if (m == 0L) "${h}h" else "${h}h ${m}m"
    } else "${mins}m"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LyftaColors.CardDark,
        title = {
            Column {
                Text(
                    text = "🏆 ¡Entrenamiento Completado!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = LyftaColors.Green
                )
                Text(
                    text = planName,
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = LyftaColors.CardElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(durationDisplay, fontWeight = FontWeight.Black, color = LyftaColors.TextPrimary)
                            Text("Tiempo", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${totalVolumeKg.toInt()} kg", fontWeight = FontWeight.Black, color = LyftaColors.Blue)
                            Text("Volumen", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$completedSets", fontWeight = FontWeight.Black, color = LyftaColors.Green)
                            Text("Series", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                        }
                        if (avgBpm > 0) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$avgBpm", fontWeight = FontWeight.Black, color = LyftaColors.Red)
                                Text("BPM", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                            }
                        }
                    }
                }

                if (caloriesBurned > 0) {
                    Text(
                        text = "🔥 Calorías estimadas: ~$caloriesBurned kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = LyftaColors.Amber,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "¿Cómo sentiste el esfuerzo? PulseFit adaptará las cargas de la siguiente sesión:",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary
                )

                Button(
                    onClick = { onSelectRating(SessionEffortRating.OPTIMAL) },
                    colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Green, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("💪 Bien / Ritmo Óptimo (Guardar)", fontWeight = FontWeight.Black)
                }

                OutlinedButton(
                    onClick = { onSelectRating(SessionEffortRating.EASY) },
                    border = BorderStroke(1.dp, LyftaColors.Blue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("⚡ Fácil (+2.5kg próxima sesión)", color = LyftaColors.Blue, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onSelectRating(SessionEffortRating.HARD) },
                    border = BorderStroke(1.dp, LyftaColors.Amber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🥵 Muy Exigente (Ajustar descanso)", color = LyftaColors.Amber, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Seguir entrenando", color = LyftaColors.TextSecondary)
            }
        }
    )
}

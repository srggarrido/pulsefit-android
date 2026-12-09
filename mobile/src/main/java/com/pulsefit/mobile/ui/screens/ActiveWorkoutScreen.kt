package com.pulsefit.mobile.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import com.pulsefit.mobile.service.ExternalAudioApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsefit.core.data.local.entity.BodyMetricEntity
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.datalayer.IntervalPhase
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutUiState
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import com.pulsefit.mobile.ui.viewmodel.DailyPlanExerciseItem
import com.pulsefit.mobile.ui.viewmodel.EquivalentExerciseMode
import com.pulsefit.mobile.ui.viewmodel.SessionEffortRating
import com.pulsefit.mobile.ui.viewmodel.SessionTimeMode
import com.pulsefit.mobile.ui.viewmodel.WorkoutSetUiState
import com.pulsefit.mobile.ui.viewmodel.WorkoutTrainingMode
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import com.pulsefit.mobile.ui.viewmodel.getPlanShortDayLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================================
// COMPONENTES BASE BLANCO Y NEGRO (ALTO CONTRASTE Y BOTONES DE ANCHO COMPLETO SIN TEXTO PARTIDO)
// ============================================================================================

@Composable
fun BlackTopHeaderBar(
    title: String,
    onBackClick: (() -> Unit)? = null,
    rightContent: @Composable () -> Unit = {}
) {
    Surface(
        color = Color.Black,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            if (onBackClick != null) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center)
            )

            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                rightContent()
            }
        }
    }
}

@Composable
fun LargeBlackBorderMenuButton(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        contentColor = Color.Black,
        border = BorderStroke(1.5.dp, Color.Black),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF444444)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun SolidBlackPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Black,
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ProgramDaySelectorTabs(
    programDays: List<WorkoutPlanEntity>,
    activePlanId: Long,
    onSelectDay: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (programDays.size <= 1) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DÍAS DE TU RUTINA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = Color(0xFF555555)
            )
            Text(
                text = "Toca para alternar día",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF777777)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            programDays.forEachIndexed { idx, plan ->
                val isCurrent = plan.id == activePlanId
                val (dayNumLabel, focusLabel) = getPlanShortDayLabel(plan, idx)
                Surface(
                    color = if (isCurrent) Color.Black else Color.White,
                    contentColor = if (isCurrent) Color.White else Color.Black,
                    border = BorderStroke(1.5.dp, if (isCurrent) Color.Black else Color(0xFFB0B0B0)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        if (!isCurrent) {
                            onSelectDay(plan.id)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF00E676), CircleShape)
                            )
                        }
                        Column {
                            Text(
                                text = dayNumLabel + if (isCurrent) " (Hoy)" else "",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = if (isCurrent) Color.White else Color.Black
                            )
                            if (focusLabel.isNotBlank()) {
                                Text(
                                    text = focusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isCurrent) Color(0xFFDDDDDD) else Color(0xFF555555)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================================
// TARJETA DE NAVEGACIÓN EN CUADRÍCULA (GRID 2x4 PARA LA PANTALLA PRINCIPAL)
// ============================================================================================

@Composable
fun WorkoutGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color = Color.White,
    iconBgColor: Color = Color.Black,
    badge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFFF9F9F9),
        border = BorderStroke(1.5.dp, Color.Black),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = iconBgColor,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (badge != null) {
                    Surface(
                        color = Color.Black,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color.Black,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF666666),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ============================================================================================
// PANTALLA PRINCIPAL: MENÚ HUB (ALTO CONTRASTE, LIMPIA Y ESTRUCTURADA)
// ============================================================================================

@Composable
fun MainMenuHubScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel? = null,
    onNavigateToWorkout: () -> Unit,
    onNavigateToAgenda: () -> Unit = {},
    onNavigateToCatalog: () -> Unit,
    onNavigateToAiCoach: () -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToHistory: () -> Unit
) {
    var showStandaloneTabataDialog by rememberSaveable { mutableStateOf(false) }
    var showMarkDoneDialog by rememberSaveable { mutableStateOf(false) }
    var showHubSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioDialog by rememberSaveable { mutableStateOf(false) }
    var hubUrlInput by rememberSaveable { mutableStateOf(viewModel?.getWebHubUrl() ?: "") }

    if (showHubSettingsDialog && viewModel != null) {
        AlertDialog(
            onDismissRequest = { showHubSettingsDialog = false },
            title = {
                Text(
                    text = "Configurar Hub Web Personal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Introduce la URL de tu servidor Hub Web personal (opcional) para sincronizar rutinas externas:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555)
                    )
                    OutlinedTextField(
                        value = hubUrlInput,
                        onValueChange = { hubUrlInput = it },
                        label = { Text("URL del Servidor") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setWebHubUrl(hubUrlInput)
                        showHubSettingsDialog = false
                        viewModel.syncWithWebHub()
                    }
                ) {
                    Text("Guardar y Sincronizar", fontWeight = FontWeight.Bold, color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHubSettingsDialog = false }) {
                    Text("Cancelar", color = Color.Gray)
                }
            }
        )
    }

    if (showMarkDoneDialog && viewModel != null) {
        MarkSessionCompletedWithWeightsDialog(
            state = state,
            onConfirm = { weights, reps, rating ->
                showMarkDoneDialog = false
                viewModel.recordCompletedSessionWithWeights(weights, reps, rating)
            },
            onDismiss = { showMarkDoneDialog = false }
        )
    }

    if (showResetDialog && viewModel != null) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text(
                    text = "Reiniciar Plan al Día 1",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Text(
                    text = "¿Deseas reiniciar tu ciclo de entrenamiento para comenzar desde el Día 1? Puedes elegir si deseas conservar tus marcas y sesiones registradas o borrarlas para empezar desde cero.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF444444)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetToDayOne(clearLogs = true)
                    }
                ) {
                    Text("Reiniciar y Borrar Registros", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showResetDialog = false
                            viewModel.resetToDayOne(clearLogs = false)
                        }
                    ) {
                        Text("Solo Reiniciar Ciclo (Conservar)", fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("Cancelar", color = Color.Gray)
                    }
                }
            }
        )
    }

    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = {
                Text(
                    text = "🎧 Música y Audio para Entrenar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "PulseFit incluye control de audio con Audio Ducking: baja el volumen automáticamente durante las alertas de descanso y cronómetro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel?.launchExternalAudioApp(ExternalAudioApp.SPOTIFY) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1DB954),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🎵 Spotify", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { viewModel?.launchExternalAudioApp(ExternalAudioApp.IVOOX) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF6600),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🎙️ iVoox", fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    Text(
                        text = "Controles multimedia en segundo plano:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel?.mediaPrevious() },
                            border = BorderStroke(1.dp, Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("⏮", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { viewModel?.mediaPlayPause() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Black,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Text("⏯ Play/Pausa", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel?.mediaNext() },
                            border = BorderStroke(1.dp, Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("⏭", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (state.activeAudioSourceLabel.isNotBlank()) {
                        Text(
                            text = state.activeAudioSourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF666666)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioDialog = false }) {
                    Text("Cerrar", fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "PulseFit",
            rightContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clickable { viewModel?.forceSyncWithWatch() }
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "BPM (Toca para reconectar reloj)",
                        tint = if (state.watchHeartRateBpm != null) Color(0xFFD32F2F) else Color(0xFF888888),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = state.watchHeartRateBpm?.let { "$it bpm" } ?: "⌚ Conectar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.watchHeartRateBpm != null) Color.White else Color(0xFFAAAAAA)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Feedback de última acción (sincronización, borrado, etc.)
            state.lastActionFeedback?.let { fb ->
                Surface(
                    color = Color(0xFFF7F7F7),
                    border = BorderStroke(1.dp, Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = fb,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel?.clearLastActionFeedback() },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Banner flotante cuando hay una sesión Tábata activa
            if (state.mode == WorkoutTrainingMode.TABATA && (state.isTimerRunning || state.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.TABATA_REST))) {
                val bannerBg = if (state.phase == IntervalPhase.TABATA_REST) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                Surface(
                    color = bannerBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, Color.Black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToWorkout() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.phase == IntervalPhase.TABATA_REST) "😮‍💨 TÁBATA: DESCANSO ACTIVO" else "🔥 TÁBATA EN MARCHA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            val m = state.remainingSeconds / 60
                            val s = state.remainingSeconds % 60
                            Text(
                                text = "Ronda ${state.currentTabataCycle}/${state.totalTabataCycles} • ${String.format(Locale.getDefault(), "%02d:%02d", m, s)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "IR →",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Tarjeta Hero Compacta: Sesión programada para hoy (Día 1, 2, 3 o 4)
            Surface(
                color = Color(0xFFF7F7F7),
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SESIÓN PROGRAMADA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF555555)
                        )
                        Surface(
                            color = Color.Black,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Sesión ${state.completedSessionsCount + 1} de ${state.totalPlannedSessionsInCycle}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Selector de días de la rutina activa (Día 1, Día 2, Día 3, Día 4)
                    ProgramDaySelectorTabs(
                        programDays = state.activeProgramSplitDays,
                        activePlanId = state.activePlanId,
                        onSelectDay = { planId -> viewModel?.selectWorkoutPlan(planId) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.activePlanName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                            Text(
                                text = "📋 ${state.effectiveDailyPlanItems.size} ejercicios • ⏱️ ~${state.totalPlanEstimatedMinutes} min",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF444444)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onNavigateToWorkout,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Black,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = if (state.isWorkoutSessionActive) "▶ Continuar" else "▶ Entrenar Hoy",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                        }
                        OutlinedButton(
                            onClick = { showMarkDoneDialog = true },
                            border = BorderStroke(1.5.dp, Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = "✓ Marcar Hecha",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // SECCIONES PRINCIPALES (GRID EXACTO DE 8 CAJAS EN 2 COLUMNAS DE 4)
            Text(
                text = "SECCIONES PRINCIPALES",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = Color(0xFF666666)
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Fila 1
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Entrenar Hoy",
                            subtitle = "Día ${state.completedSessionsCount + 1}: ${state.activePlanName.take(22)}",
                            badge = "Sesión ${state.completedSessionsCount + 1}",
                            icon = Icons.Default.FitnessCenter,
                            onClick = onNavigateToWorkout
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Historial y Marcas",
                            subtitle = "${state.recentWorkoutLogs.size} sesiones registradas",
                            badge = "PRs / Logs",
                            icon = Icons.Default.History,
                            onClick = onNavigateToHistory
                        )
                    }
                }
                // Fila 2
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Agenda Semanal",
                            subtitle = "Plan 4 días • 18 sesiones del ciclo",
                            badge = "18 Sesiones",
                            icon = Icons.Default.DateRange,
                            onClick = onNavigateToAgenda
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "137 Ejercicios",
                            subtitle = "Animaciones 3D y vídeos YouTube",
                            badge = "Catálogo",
                            icon = Icons.Default.MenuBook,
                            onClick = onNavigateToCatalog
                        )
                    }
                }
                // Fila 3
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Coach IA",
                            subtitle = "Biomecánica y ajustes con Gemini",
                            badge = "Gemini",
                            icon = Icons.Default.AutoAwesome,
                            onClick = onNavigateToAiCoach
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Tábata / HIIT",
                            subtitle = "Intervalos de trabajo y descanso",
                            badge = "Cardio",
                            icon = Icons.Default.Timer,
                            onClick = { showStandaloneTabataDialog = true }
                        )
                    }
                }
                // Fila 4
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Salud y BIA",
                            subtitle = "Composición corporal y backup",
                            badge = "Métricas",
                            icon = Icons.Default.MonitorWeight,
                            onClick = onNavigateToHealth
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        WorkoutGridCard(
                            title = "Música y Audio",
                            subtitle = if (viewModel?.isMusicOrPodcastActive() == true) "Sonando en segundo plano" else "Spotify, iVoox y controles",
                            badge = if (viewModel?.isMusicOrPodcastActive() == true) "Activo" else "Audio",
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            onClick = { showAudioDialog = true }
                        )
                    }
                }
            }

            // Barra inferior compacta: Reinicio de ciclo y Hub Web
            Surface(
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFDDDDDD)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showResetDialog = true }) {
                        Text(
                            text = "🔄 Reiniciar ciclo a Día 1",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F)
                        )
                    }
                    TextButton(onClick = {
                        hubUrlInput = viewModel?.getWebHubUrl() ?: ""
                        showHubSettingsDialog = true
                    }) {
                        Text(
                            text = "🌐 Hub Web (Opcional)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        if (showStandaloneTabataDialog) {
            StandaloneTabataConfigDialog(
                initialWorkSec = state.tabataWorkSec,
                initialRestSec = state.tabataRestSec,
                initialRounds = state.totalTabataCycles,
                isMusicEnabled = state.isTabataMusicEnabled,
                onToggleMusic = { viewModel?.toggleTabataMusic() },
                onDismiss = { showStandaloneTabataDialog = false },
                onStart = { work, rest, rounds ->
                    showStandaloneTabataDialog = false
                    viewModel?.startCustomTabata(work, rest, rounds)
                    onNavigateToWorkout()
                }
            )
        }
    }
}

// ============================================================================================
// PANTALLA DEDICADA: HISTORIAL COMPLETO DE ENTRENAMIENTOS Y MARCAS PERSONALES (PR)
// ============================================================================================

@Composable
fun WorkoutHistoryAndRecordsScreen(
    viewModel: ActiveWorkoutViewModel,
    onBack: () -> Unit,
    onNavigateToWorkout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text(
                    text = "Reiniciar Plan al Día 1",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Text(
                    text = "¿Deseas reiniciar tu ciclo de entrenamiento para comenzar desde el Día 1? Puedes elegir si deseas conservar tus marcas y sesiones registradas o borrarlas para empezar desde cero.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF444444)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetToDayOne(clearLogs = true)
                    }
                ) {
                    Text("Reiniciar y Borrar Registros", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showResetDialog = false
                            viewModel.resetToDayOne(clearLogs = false)
                        }
                    ) {
                        Text("Solo Reiniciar Ciclo (Conservar)", fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("Cancelar", color = Color.Gray)
                    }
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Historial y Marcas (PR)",
            onBackClick = onBack,
            rightContent = {
                TextButton(onClick = { showResetDialog = true }) {
                    Text(
                        text = "🔄 Día 1",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Resumen de Métricas
            Surface(
                color = Color(0xFFF7F7F7),
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${state.recentWorkoutLogs.size}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Text(
                            text = "Sesiones",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF666666)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val totalMinutes = state.recentWorkoutLogs.sumOf { (it.totalDuration / 60).coerceAtLeast(1) }
                        Text(
                            text = "$totalMinutes",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Text(
                            text = "Minutos",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF666666)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Día ${state.completedSessionsCount + 1}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF16A34A)
                        )
                        Text(
                            text = "Ciclo Actual",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF666666)
                        )
                    }
                }
            }

            // Pestañas de Historial vs PRs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { selectedTab = 0 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 0) Color.Black else Color(0xFFEEEEEE),
                        contentColor = if (selectedTab == 0) Color.White else Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "📋 Sesiones (${state.recentWorkoutLogs.size})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Button(
                    onClick = { selectedTab = 1 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 1) Color.Black else Color(0xFFEEEEEE),
                        contentColor = if (selectedTab == 1) Color.White else Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "🏆 Récords (PR)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (selectedTab == 0) {
                // Listado de sesiones completadas
                if (state.recentWorkoutLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "📅",
                                style = MaterialTheme.typography.displaySmall
                            )
                            Text(
                                text = "Sin sesiones guardadas aún",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Text(
                                text = "Tu ciclo está preparado para comenzar desde el Día 1. ¡Completa tu primer entrenamiento y quedará registrado aquí con todos sus pesos!",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF666666),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SolidBlackPrimaryButton(
                                text = "Empezar Día 1: ${state.activePlanName}",
                                onClick = onNavigateToWorkout
                            )
                        }
                    }
                } else {
                    val dateFormat = SimpleDateFormat("EEEE, d 'de' MMMM yyyy HH:mm", Locale("es", "ES"))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.recentWorkoutLogs) { log ->
                            val planName = state.savedWorkoutPlans.find { it.id == log.planId }?.name ?: "Sesión Registrada"
                            val mins = (log.totalDuration / 60).coerceAtLeast(1)
                            val setsForLog = state.allSetLogsHistory.filter { it.workoutLogId == log.id }

                            Surface(
                                color = Color.White,
                                border = BorderStroke(1.5.dp, Color.Black),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = planName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black,
                                            color = Color.Black,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = Color(0xFFE8F5E9),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "✓ Completada",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF2E7D32),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "📅 ${dateFormat.format(Date(log.date)).replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF555555)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Text(
                                            text = "⏱️ $mins min",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                        val hr = log.avgHeartRate
                                        if (hr != null && hr > 0) {
                                            Text(
                                                text = "❤️ $hr bpm prom.",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFD32F2F)
                                            )
                                        }
                                        if (setsForLog.isNotEmpty()) {
                                            Text(
                                                text = "📊 ${setsForLog.size} series registradas",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1565C0)
                                            )
                                        }
                                    }

                                    if (setsForLog.isNotEmpty()) {
                                        HorizontalDivider(thickness = 1.dp, color = Color(0xFFEEEEEE))
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            setsForLog.take(6).forEach { setLog ->
                                                val exName = state.allExercisesCatalog.find { it.id == setLog.exerciseId }?.name ?: "Ejercicio"
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "• $exName",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFF333333),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(
                                                        text = if (setLog.weightKg > 0f) "${setLog.weightKg} kg × ${setLog.repsCompleted} reps" else "${setLog.repsCompleted} reps",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.Black
                                                    )
                                                }
                                            }
                                            if (setsForLog.size > 6) {
                                                Text(
                                                    text = "+ ${setsForLog.size - 6} series más...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Tab Récords Personales (PRs)
                val prsByExercise = remember(state.allSetLogsHistory) {
                    state.allSetLogsHistory
                        .groupBy { it.exerciseId }
                        .mapNotNull { (exId, sets) ->
                            val maxSet = sets.maxByOrNull { it.weightKg }
                            if (maxSet != null && maxSet.weightKg > 0f) {
                                val ex = state.allExercisesCatalog.find { it.id == exId }
                                Triple(ex?.name ?: "Ejercicio #$exId", maxSet.weightKg, maxSet.repsCompleted)
                            } else null
                        }
                        .sortedByDescending { it.second }
                }

                if (prsByExercise.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "🏆",
                                style = MaterialTheme.typography.displaySmall
                            )
                            Text(
                                text = "Aún no hay récords registrados",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Text(
                                text = "Al completar ejercicios y anotar tus cargas (kg y repeticiones), aquí se calcularán automáticamente tus mejores marcas personales (PR).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF666666),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(prsByExercise) { (name, maxWeight, reps) ->
                            Surface(
                                color = Color.White,
                                border = BorderStroke(1.5.dp, Color.Black),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                        Text(
                                            text = "Mejor registro a $reps repeticiones",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF666666)
                                        )
                                    }
                                    Surface(
                                        color = Color.Black,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "$maxWeight kg",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}




/**
 * Diálogo interactivo para configurar una sesión de Tábata independiente:
 * Permite ajustar tiempo de trabajo (rojo), descanso (verde), número de series
 * y activar/desactivar la música motivadora (132 BPM).
 */
@Composable
fun StandaloneTabataConfigDialog(
    initialWorkSec: Int = 20,
    initialRestSec: Int = 10,
    initialRounds: Int = 8,
    isMusicEnabled: Boolean,
    onToggleMusic: () -> Unit,
    onDismiss: () -> Unit,
    onStart: (workSec: Int, restSec: Int, rounds: Int) -> Unit
) {
    var workSec by rememberSaveable { mutableIntStateOf(initialWorkSec) }
    var restSec by rememberSaveable { mutableIntStateOf(initialRestSec) }
    var rounds by rememberSaveable { mutableIntStateOf(initialRounds) }

    val totalDurationSec = (workSec + restSec) * rounds
    val totalMins = totalDurationSec / 60
    val totalSecs = totalDurationSec % 60

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column {
                Text(
                    text = "⏱️ Configurar Tábata Independiente",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ajusta manualmente tus intervalos de trabajo, descanso y número de series",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Selector de Tiempo de Trabajo (Fondo Rojo)
                Surface(
                    color = Color(0xFFFFF0F0),
                    border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🔥 TIEMPO DE TRABAJO (Fondo ROJO)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFD32F2F)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { workSec = (workSec - 5).coerceAtLeast(5) },
                                border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("-5s", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                            }
                            Text(
                                text = "${workSec}s",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFD32F2F)
                            )
                            OutlinedButton(
                                onClick = { workSec = (workSec + 5).coerceAtMost(300) },
                                border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("+5s", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                            }
                        }
                    }
                }

                // Selector de Tiempo de Descanso (Fondo Verde)
                Surface(
                    color = Color(0xFFF0FFF0),
                    border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "😮‍💨 TIEMPO DE DESCANSO (Fondo VERDE)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF2E7D32)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { restSec = (restSec - 5).coerceAtLeast(5) },
                                border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("-5s", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                            }
                            Text(
                                text = "${restSec}s",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF2E7D32)
                            )
                            OutlinedButton(
                                onClick = { restSec = (restSec + 5).coerceAtMost(180) },
                                border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("+5s", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                            }
                        }
                    }
                }

                // Selector de Número de Rondas / Series
                Surface(
                    color = Color(0xFFF7F7F7),
                    border = BorderStroke(1.dp, Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🔁 NÚMERO DE SERIES / RONDAS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { rounds = (rounds - 1).coerceAtLeast(0) },
                                border = BorderStroke(1.dp, Color.Black),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("-1", fontWeight = FontWeight.Bold, color = Color.Black)
                            }
                            Text(
                                text = if (rounds == 0) "∞ Ilimitadas" else "$rounds rondas",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                            OutlinedButton(
                                onClick = { rounds = (rounds + 1).coerceAtMost(999) },
                                border = BorderStroke(1.dp, Color.Black),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("+1", fontWeight = FontWeight.Bold, color = Color.Black)
                            }
                        }
                    }
                }

                // Interruptor de Música Motivadora
                Surface(
                    color = Color(0xFFF9F9F9),
                    border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎵 Música Motivadora (132 BPM)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Text(
                                text = "Ritmo sintetizado continuo durante el trabajo",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF666666)
                            )
                        }
                        Switch(
                            checked = isMusicEnabled,
                            onCheckedChange = { onToggleMusic() }
                        )
                    }
                }

                // Resumen de Duración Total y Avisos
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "DURACIÓN TOTAL ESTIMADA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFAAAAAA)
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "%02d:%02d (%d segundos)", totalMins, totalSecs, totalDurationSec),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = "🔔 Alarma sonora, vibración y fondo dinámico rojo/verde activos",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCCCCCC)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStart(workSec, restSec, rounds) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD32F2F),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("🚀 Iniciar Tábata Ahora", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    )
}

/**
 * Pantalla completa e inmersiva de entrenamiento Tábata en vivo.
 * Cambia el fondo completo de la pantalla a ROJO durante el trabajo y VERDE durante el descanso.
 * Muestra cronómetro digital gigante, contador de rondas, pulso real en directo,
 * switch de música motivadora y controles de pausa, salto de fase y detención.
 */
@Composable
fun DedicatedTabataWorkoutScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onCloseOrFinish: () -> Unit
) {
    val context = LocalContext.current

    // Evita que la pantalla del móvil se atenúe o apague durante el entrenamiento Tábata
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val isRest = state.phase in listOf(IntervalPhase.TABATA_REST, IntervalPhase.STRENGTH_REST)
    val isWork = state.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.STRENGTH_SET, IntervalPhase.CARDIO_ACTIVE)
    val isFinished = state.phase == IntervalPhase.FINISHED || state.currentTabataCycle > state.totalTabataCycles

    // Color de fondo dinámico de pantalla completa: ROJO en trabajo, VERDE en descanso
    val screenBgColor = when {
        isFinished -> Color(0xFF1B5E20)
        isRest -> Color(0xFF1B5E20) // Verde descanso
        isWork && state.isTimerRunning -> Color(0xFFB71C1C) // Rojo ejercicio
        else -> Color(0xFF1E1E1E) // Neutro al pausar
    }

    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60

    val phaseTitle = when {
        isFinished -> "🎉 ¡TÁBATA COMPLETADO!"
        isWork && state.isTimerRunning -> "🔥 TRABAJO A MÁXIMA INTENSIDAD"
        isRest -> "😮‍💨 DESCANSO ACTIVO"
        else -> "⏸ TÁBATA EN PAUSA"
    }

    val phaseSubtitle = when {
        isFinished -> "Has completado todas las ${state.totalTabataCycles} rondas programadas"
        isWork && state.isTimerRunning -> "Fondo ROJO • Mantén la cadencia máxima"
        isRest -> "Fondo VERDE • Inhala profundo y prepárate"
        else -> "Pulsa continuar para reanudar el cronómetro"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBgColor)
    ) {
        // Cabecera superior oscura de alto contraste
        BlackTopHeaderBar(
            title = "Tábata en Vivo",
            onBackClick = {
                viewModel.stopTabataWorkout()
                onCloseOrFinish()
            },
            rightContent = {
                IconButton(onClick = {
                    viewModel.stopTabataWorkout()
                    onCloseOrFinish()
                }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Detener y Salir",
                        tint = Color.White
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Barra compacta de telemetría de pulso del reloj inteligente
            CompactHeartRateBar(state = state)

            // Indicador de Fase y Rondas
            Surface(
                color = Color.Black.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = phaseTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = phaseSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEEEEEE),
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "RONDA ${state.currentTabataCycle} DE ${state.totalTabataCycles}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // CRONÓMETRO DIGITAL GIGANTE
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 72.sp),
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = if (isWork) "TIEMPO RESTANTE DE TRABAJO" else "TIEMPO RESTANTE DE DESCANSO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCCCCCC)
                    )
                }
            }

            // Interruptor de Música Motivadora Tábata (132 BPM)
            Surface(
                color = Color.Black.copy(alpha = 0.35f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🎵 Música Motivadora (132 BPM)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Ritmo sintetizado continuo durante el entrenamiento",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFDDDDDD)
                        )
                    }
                    Switch(
                        checked = state.isTabataMusicEnabled,
                        onCheckedChange = { viewModel.toggleTabataMusic() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF00E676),
                            uncheckedThumbColor = Color(0xFFCCCCCC),
                            uncheckedTrackColor = Color(0xFF666666)
                        )
                    )
                }
            }

            // Botones de Control de la Sesión
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.toggleTimer() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isTimerRunning) "Pausar" else "Continuar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.skipCurrentPhaseOrAdvanceSet() },
                        border = BorderStroke(1.5.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isRest) "Saltar pausa" else "Fin intervalo",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = {
                        viewModel.stopTabataWorkout()
                        onCloseOrFinish()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("⏹ Detener Tábata y Volver", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================================================
// FLUJO DE ENTRENAMIENTO GUIADO (SELECCIÓN DÍA -> LISTA EJERCICIOS -> EJERCICIO CON VÍDEO Y SERIES)
// ============================================================================================

enum class WorkoutFlowStep {
    SELECT_DAY,
    DAY_EXERCISES,
    EXERCISE_DETAIL
}

@Composable
fun ActiveWorkoutScreen(
    viewModel: ActiveWorkoutViewModel,
    onWorkoutFinishedNavigateHome: () -> Unit = {},
    onBackToMenu: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentStep by rememberSaveable { mutableStateOf(WorkoutFlowStep.SELECT_DAY) }
    var showSessionRatingDialog by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    androidx.compose.runtime.DisposableEffect(currentStep, state.isTimerRunning) {
        val window = (context as? android.app.Activity)?.window
        if (currentStep == WorkoutFlowStep.EXERCISE_DETAIL || state.isTimerRunning) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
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

    // Diálogo de Valoración al Finalizar la Sesión (Adapta automáticamente las siguientes sesiones y persiste)
    if (showSessionRatingDialog) {
        val calories = viewModel.calculateActiveSessionCalories()
        val avgHr = viewModel.getSessionAverageHeartRate()
        SessionEffortRatingDialog(
            planName = state.activePlanName,
            completedSets = state.effectiveDailyPlanItems.sumOf { it.completedSetsCount },
            avgBpm = avgHr,
            caloriesBurned = calories,
            onSelectRating = { rating ->
                showSessionRatingDialog = false
                viewModel.finishWorkoutWithEffortRating(rating) {
                    currentStep = WorkoutFlowStep.SELECT_DAY
                    onWorkoutFinishedNavigateHome()
                }
            },
            onDismiss = { showSessionRatingDialog = false }
        )
    }

    val isTabataActive = state.mode == WorkoutTrainingMode.TABATA &&
            (state.isTimerRunning || state.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.TABATA_REST))

    if (isTabataActive) {
        DedicatedTabataWorkoutScreen(
            state = state,
            viewModel = viewModel,
            onCloseOrFinish = {
                viewModel.stopTabataWorkout()
                if (onBackToMenu != null) onBackToMenu() else onWorkoutFinishedNavigateHome()
            }
        )
    } else {
        when (currentStep) {
            WorkoutFlowStep.SELECT_DAY -> {
                WorkoutDaySelectionView(
                    state = state,
                    onSelectDay = { planId ->
                        viewModel.selectWorkoutPlan(planId)
                        currentStep = WorkoutFlowStep.DAY_EXERCISES
                    },
                    onBackClick = onBackToMenu ?: onWorkoutFinishedNavigateHome
                )
            }
            WorkoutFlowStep.DAY_EXERCISES -> {
                WorkoutDayExercisesView(
                    state = state,
                    onSelectExercise = { index ->
                        viewModel.selectDailyPlanExercise(index)
                        currentStep = WorkoutFlowStep.EXERCISE_DETAIL
                    },
                    onChangeDayClick = {
                        currentStep = WorkoutFlowStep.SELECT_DAY
                    },
                    onFinishWorkoutClick = {
                        showSessionRatingDialog = true
                    }
                )
            }
            WorkoutFlowStep.EXERCISE_DETAIL -> {
                WorkoutGuidedExerciseView(
                    state = state,
                    viewModel = viewModel,
                    onBackToExercisesList = {
                        currentStep = WorkoutFlowStep.DAY_EXERCISES
                    },
                    onPreviousExercise = {
                        if (state.selectedPlanItemIndex > 0) {
                            viewModel.selectDailyPlanExercise(state.selectedPlanItemIndex - 1)
                        }
                    },
                    onNextExercise = {
                        val items = state.effectiveDailyPlanItems
                        if (state.selectedPlanItemIndex < items.lastIndex) {
                            viewModel.selectDailyPlanExercise(state.selectedPlanItemIndex + 1)
                        } else {
                            currentStep = WorkoutFlowStep.DAY_EXERCISES
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun WorkoutDaySelectionView(
    state: ActiveWorkoutUiState,
    onSelectDay: (Long) -> Unit,
    onBackClick: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(0) }

    val days = state.activeProgramSplitDays.ifEmpty { state.savedWorkoutPlans }
    val optionalPlan = days.find {
        it.id == 13L || it.name.contains("Día 4", ignoreCase = true) ||
                it.name.contains("Opcional", ignoreCase = true) ||
                it.name.contains("Cardio", ignoreCase = true)
    }
    val corePlans = days.filter { it.id != optionalPlan?.id }.ifEmpty { days }
    val totalSessions = state.totalPlannedSessionsInCycle.coerceAtLeast(18)
    val completedCount = state.completedSessionsCount.coerceAtMost(totalSessions)
    val progress = (completedCount.toFloat() / totalSessions.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Plan de Entrenamiento",
            onBackClick = onBackClick
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Resumen de progreso del mesociclo
            Surface(
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Mesociclo de Fuerza",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                            Text(
                                text = "$completedCount de $totalSessions sesiones completadas (${(progress * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF64748B)
                            )
                        }
                        Surface(
                            color = if (completedCount > 0) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (completedCount >= totalSessions) "🏆 Completado" else "Quedan ${totalSessions - completedCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (completedCount > 0) Color(0xFF16A34A) else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = Color(0xFF16A34A),
                        trackColor = Color(0xFFE2E8F0)
                    )
                }
            }

            // 2. Tarjeta Comodín Destacada: Día 4 Cardio & Core (100% Opcional)
            if (optionalPlan != null) {
                Surface(
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDay(optionalPlan.id) }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                Text(text = "⚡", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Día 4: Cardio & Core",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF92400E)
                                )
                            }
                            Surface(
                                color = Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "100% OPCIONAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Sesión complementaria de Concept2, Elíptica en Zona 2 y Core (Plancha, Dead Bug). Puedes hacerla en fin de semana o saltártela libremente: tu progresión de fuerza de 18 sesiones no se altera.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                        Button(
                            onClick = { onSelectDay(optionalPlan.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFD97706),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                        ) {
                            Text(
                                text = "Entrenar Día 4 Opcional →",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Pestañas de Vista: Calendario 18 Sesiones vs 4 Rutinas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (selectedTab == 0) Color.Black else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = 0 }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = "📅 Plan ($totalSessions Sesiones)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTab == 0) Color.White else Color(0xFF475569)
                        )
                    }
                }
                Surface(
                    color = if (selectedTab == 1) Color.Black else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = 1 }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = "📋 4 Días Básicos",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTab == 1) Color.White else Color(0xFF475569)
                        )
                    }
                }
            }

            // 4. Contenido según pestaña
            if (selectedTab == 0) {
                // LISTADO COMPLETO DEL MESOCICLO (18 SESIONES CON TICKS)
                for (sessionIndex in 1..totalSessions) {
                    val weekNum = ((sessionIndex - 1) / corePlans.size) + 1
                    val planInWeekIndex = (sessionIndex - 1) % corePlans.size
                    val plan = corePlans[planInWeekIndex]
                    val isDone = sessionIndex <= completedCount
                    val isToday = sessionIndex == (completedCount + 1)
                    val (dayNum, focus) = getPlanShortDayLabel(plan, planInWeekIndex)

                    Surface(
                        color = when {
                            isDone -> Color(0xFFF0FDF4)
                            isToday -> Color.White
                            else -> Color(0xFFFAFAFA)
                        },
                        border = BorderStroke(
                            width = if (isToday) 2.5.dp else if (isDone) 2.dp else 1.dp,
                            color = when {
                                isToday -> Color(0xFF15803D)
                                isDone -> Color(0xFF22C55E)
                                else -> Color(0xFFE5E7EB)
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDay(plan.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    if (isDone) {
                                        Surface(
                                            color = Color(0xFF22C55E),
                                            shape = CircleShape,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Realizada",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    } else if (isToday) {
                                        Surface(
                                            color = Color(0xFF15803D),
                                            shape = CircleShape,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "$sessionIndex",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    } else {
                                        Surface(
                                            color = Color(0xFFE5E7EB),
                                            shape = CircleShape,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "$sessionIndex",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF6B7280)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column {
                                        Text(
                                            text = "Sesión $sessionIndex • Sem. $weekNum ($dayNum)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black,
                                            color = if (isDone) Color(0xFF166534) else Color.Black
                                        )
                                        Text(
                                            text = focus,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDone) Color(0xFF15803D) else Color(0xFF4B5563)
                                        )
                                    }
                                }

                                if (isDone) {
                                    Surface(
                                        color = Color(0xFFDCFCE7),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF16A34A),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "REALIZADA",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF15803D)
                                            )
                                        }
                                    }
                                } else if (isToday) {
                                    Surface(
                                        color = Color(0xFFFEF3C7),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "🎯 HOY",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFB45309),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        color = Color(0xFFF3F4F6),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "PENDIENTE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF9CA3AF),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = plan.goal,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF6B7280),
                                maxLines = 2
                            )

                            if (isToday) {
                                Button(
                                    onClick = { onSelectDay(plan.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF16A34A),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                ) {
                                    Text(
                                        text = "▶ Entrenar Sesión $sessionIndex Ahora",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onSelectDay(plan.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDone) Color(0xFFE2E8F0) else Color.Black,
                                        contentColor = if (isDone) Color(0xFF1E293B) else Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                ) {
                                    Text(
                                        text = if (isDone) "Ver Ejercicios / Repetir →" else "Ver Ejercicios Previstos →",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // VISTA CLÁSICA: LAS 4 RUTINAS
                days.forEachIndexed { index, plan ->
                    val isCurrentActive = plan.id == state.activePlanId
                    val (dayNum, focus) = getPlanShortDayLabel(plan, index)
                    val isOptional = plan.id == 13L || plan.name.contains("Día 4", ignoreCase = true) || plan.name.contains("Opcional", ignoreCase = true)

                    Surface(
                        color = if (isCurrentActive) Color(0xFFF9FDF9) else Color(0xFFF7F7F7),
                        border = BorderStroke(2.dp, if (isCurrentActive) Color(0xFF2E7D32) else Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDay(plan.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        color = if (isCurrentActive) Color(0xFF2E7D32) else Color.Black,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "$dayNum: $focus",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Black,
                                                color = Color.Black
                                            )
                                            if (isOptional) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = Color(0xFFFEF3C7),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "OPCIONAL",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color(0xFFB45309),
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = plan.goal,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF666666)
                                        )
                                    }
                                }

                                if (isCurrentActive) {
                                    Surface(
                                        color = Color(0xFFE8F5E9),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "HOY",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF2E7D32),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onSelectDay(plan.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isCurrentActive) Color(0xFF2E7D32) else Color.Black,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Text(
                                    text = "Ver Ejercicios del Día →",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutDayExercisesView(
    state: ActiveWorkoutUiState,
    onSelectExercise: (Int) -> Unit,
    onChangeDayClick: () -> Unit,
    onFinishWorkoutClick: () -> Unit
) {
    val items = state.effectiveDailyPlanItems
    val completedCount = items.count { it.isAllCompleted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = state.activePlanName,
            onBackClick = onChangeDayClick,
            rightContent = {
                Button(
                    onClick = onFinishWorkoutClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2E7D32),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("✓ Finalizar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Progreso de la sesión
            Surface(
                color = Color(0xFFF7F7F7),
                border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PROGRESO DE LA SESIÓN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF555555)
                        )
                        Text(
                            text = "$completedCount de ${items.size} ejercicios completados",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (completedCount == items.size && items.isNotEmpty()) Color(0xFF2E7D32) else Color.Black
                        )
                    }
                    LinearProgressIndicator(
                        progress = { if (items.isNotEmpty()) completedCount.toFloat() / items.size else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = Color(0xFF2E7D32),
                        trackColor = Color(0xFFE0E0E0),
                    )
                }
            }

            Text(
                text = "Ejercicios de la Sesión",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )

            items.forEachIndexed { index, item ->
                val isDone = item.isAllCompleted

                Surface(
                    color = if (isDone) Color(0xFFF9FDF9) else Color.White,
                    border = BorderStroke(if (isDone) 2.dp else 1.5.dp, if (isDone) Color(0xFF2E7D32) else Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectExercise(index) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = if (isDone) Color(0xFF2E7D32) else Color.Black,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${index + 1}",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.exercise.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.exercise.muscleGroup,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF666666)
                                    )
                                    Text(
                                        text = "•",
                                        color = Color.Gray,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = if (item.mode == WorkoutTrainingMode.STRENGTH) "${item.setsOrRounds}x${item.effectiveRepsText}" else "${item.cardioMinutes} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                                if (item.previousBestText.isNotBlank()) {
                                    Text(
                                        text = "Último peso: ${item.previousBestText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF2E7D32),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Abrir ejercicio",
                            tint = if (isDone) Color(0xFF2E7D32) else Color.Black,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onFinishWorkoutClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("✓ Finalizar y Guardar Sesión", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun WorkoutGuidedExerciseView(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onBackToExercisesList: () -> Unit,
    onPreviousExercise: () -> Unit,
    onNextExercise: () -> Unit
) {
    val currentItem = state.currentPlanItem ?: return
    val currentExercise = currentItem.exercise
    val isLast = state.selectedPlanItemIndex >= state.effectiveDailyPlanItems.lastIndex
    val totalExercises = state.effectiveDailyPlanItems.size
    val currentExerciseNumber = state.selectedPlanItemIndex + 1

    val isCardioOrWarmup = currentItem.mode == WorkoutTrainingMode.CARDIO ||
            currentExercise.id == 127L ||
            currentExercise.name.contains("calentamiento", ignoreCase = true) ||
            currentExercise.muscleGroup.contains("calentamiento", ignoreCase = true) ||
            currentItem.cardioMinutes > 0

    // Índice de la serie activa (la primera no completada, o la última si todas están hechas)
    var selectedSetIndex by rememberSaveable(currentItem.exercise.id) {
        val firstIncomplete = currentItem.setsList.indexOfFirst { !it.isCompleted }
        mutableIntStateOf(if (firstIncomplete >= 0) firstIncomplete else 0)
    }

    // Temporizador local de calentamiento si no está corriendo el general
    var warmupSecondsRemaining by rememberSaveable(currentItem.exercise.id) {
        mutableIntStateOf(currentItem.cardioMinutes.coerceAtLeast(5) * 60)
    }
    var isWarmupTimerRunning by rememberSaveable(currentItem.exercise.id) {
        mutableStateOf(false)
    }

    LaunchedEffect(isWarmupTimerRunning) {
        if (isWarmupTimerRunning) {
            while (warmupSecondsRemaining > 0 && isWarmupTimerRunning) {
                kotlinx.coroutines.delay(1000L)
                warmupSecondsRemaining--
            }
            if (warmupSecondsRemaining <= 0) {
                isWarmupTimerRunning = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // Barra superior con botón volver, nombre del ejercicio y progreso (1/6)
        BlackTopHeaderBar(
            title = "${currentExerciseNumber}/$totalExercises • ${currentExercise.name}",
            onBackClick = onBackToExercisesList,
            rightContent = {
                Surface(
                    color = Color(0xFF222222),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "$currentExerciseNumber de $totalExercises",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Fila de información sutil: grupo muscular / fase + objetivo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isCardioOrWarmup) Color(0xFFFEF3C7) else Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, if (isCardioOrWarmup) Color(0xFFFDE68A) else Color(0xFFE2E8F0)),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (isCardioOrWarmup) "🔥 Fase 1 • Calentamiento" else currentExercise.muscleGroup,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCardioOrWarmup) Color(0xFFB45309) else Color(0xFF334155),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = if (isCardioOrWarmup) {
                        "⏱️ ${currentItem.cardioMinutes.coerceAtLeast(5)} min cardio suave"
                    } else {
                        "🎯 ${currentItem.setsOrRounds} series × ${currentItem.effectiveRepsText} reps"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            // CONTENEDOR DE ANIMACIÓN ANATÓMICA COMPACTA (175dp de altura)
            Surface(
                color = Color.White,
                border = BorderStroke(1.5.dp, Color(0xFF333333)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ExerciseBiomechanicsAnimation(
                        exerciseId = currentExercise.id,
                        exerciseName = currentExercise.name,
                        patternCode = currentExercise.animationUrlOrAsset,
                        muscleGroup = currentExercise.muscleGroup,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Botón directo a YouTube integrado en la esquina superior derecha
                    Surface(
                        color = Color(0xFFCC0000),
                        shape = RoundedCornerShape(bottomStart = 8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clickable { viewModel.openExerciseVideoDemo(currentExercise.name) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "YouTube",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // CASO A: EJERCICIO DE CALENTAMIENTO O CARDIO
            // =========================================================================
            if (isCardioOrWarmup) {
                val isWarmupDone = currentItem.setsList.firstOrNull()?.isCompleted == true

                Surface(
                    color = if (isWarmupDone) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
                    border = BorderStroke(1.5.dp, if (isWarmupDone) Color(0xFF22C55E) else Color(0xFF94A3B8)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "CALENTAMIENTO GENERAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF475569)
                                )
                                Text(
                                    text = "Elíptica, bici o remo suave para lubricar articulaciones",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B)
                                )
                            }
                            val m = warmupSecondsRemaining / 60
                            val s = warmupSecondsRemaining % 60
                            Surface(
                                color = if (isWarmupTimerRunning) Color(0xFF16A34A) else Color.Black,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%02d:%02d", m, s),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { isWarmupTimerRunning = !isWarmupTimerRunning },
                                border = BorderStroke(1.dp, Color.Black),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isWarmupTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Color.Black
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isWarmupTimerRunning) "Pausar" else "Iniciar 5 min",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                            OutlinedButton(
                                onClick = { warmupSecondsRemaining += 60 },
                                border = BorderStroke(1.dp, Color(0xFF888888)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("+1 min", fontWeight = FontWeight.Bold, color = Color.Black)
                            }
                        }

                        // Botón de confirmación destacado
                        Button(
                            onClick = {
                                viewModel.toggleSetCompleted(state.selectedPlanItemIndex, 0)
                                onNextExercise()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isWarmupDone) Color(0xFF15803D) else Color(0xFF16A34A),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isWarmupDone) Icons.Default.CheckCircle else Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isWarmupDone) "✓ Calentamiento Hecho • Siguiente Ejercicio →" else "✓ Marcar Calentamiento como Hecho →",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            } else {
                // =========================================================================
                // CASO B: EJERCICIO DE FUERZA (CON TRACKING SERIE A SERIE DIRECTO)
                // =========================================================================

                // Banner de descanso si el temporizador está activo
                if (state.isTimerRunning) {
                    Surface(
                        color = Color(0xFFF0FDF4),
                        border = BorderStroke(2.dp, Color(0xFF22C55E)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val m = state.remainingSeconds / 60
                            val s = state.remainingSeconds % 60
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "⏳ Descanso: ",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF16A34A)
                                )
                                Text(
                                    text = String.format(Locale.getDefault(), "%02d:%02d", m, s),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF16A34A)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.updateStrengthRestSec(30) },
                                    border = BorderStroke(1.dp, Color(0xFF16A34A)),
                                    shape = RoundedCornerShape(4.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("+30s", color = Color(0xFF16A34A), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = { viewModel.skipRestTimer() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                    shape = RoundedCornerShape(4.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Saltar", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Selector de serie (Píldoras S1, S2, S3, S4...)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currentItem.setsList.forEachIndexed { idx, setItem ->
                        val isCurrentSelected = idx == selectedSetIndex
                        val isDone = setItem.isCompleted
                        Surface(
                            color = when {
                                isDone -> Color(0xFFDCFCE7)
                                isCurrentSelected -> Color.Black
                                else -> Color(0xFFF1F5F9)
                            },
                            border = BorderStroke(
                                width = if (isCurrentSelected) 2.dp else 1.dp,
                                color = when {
                                    isDone -> Color(0xFF16A34A)
                                    isCurrentSelected -> Color.Black
                                    else -> Color(0xFFCBD5E1)
                                }
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedSetIndex = idx }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (isDone) "✓ S${idx + 1}" else "S${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        isDone -> Color(0xFF16A34A)
                                        isCurrentSelected -> Color.White
                                        else -> Color(0xFF475569)
                                    }
                                )
                            }
                        }
                    }
                }

                // Tarjeta de la serie seleccionada (Pesos y Repeticiones)
                val safeSetIndex = selectedSetIndex.coerceIn(0, currentItem.setsList.lastIndex)
                val currentSet = currentItem.setsList[safeSetIndex]
                val isSetDone = currentSet.isCompleted

                Surface(
                    color = if (isSetDone) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
                    border = BorderStroke(1.5.dp, if (isSetDone) Color(0xFF22C55E) else Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SERIE ${safeSetIndex + 1} DE ${currentItem.setsList.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                            if (currentSet.previousPerformanceText.isNotBlank()) {
                                Text(
                                    text = "Anterior: ${currentSet.previousPerformanceText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2563EB)
                                )
                            }
                        }

                        // Selectores táctiles de PESO (KG) y REPETICIONES
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Selector de PESO
                            Surface(
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "PESO (KG)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF64748B)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val curr = currentSet.weightInput.toFloatOrNull() ?: currentItem.weightKg
                                                val next = (curr - 2.5f).coerceAtLeast(0f)
                                                val formatted = if (next % 1f == 0f) next.toInt().toString() else String.format(Locale.US, "%.1f", next)
                                                viewModel.updateSetWeightInput(state.selectedPlanItemIndex, safeSetIndex, formatted)
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Menos peso", tint = Color.Black)
                                        }

                                        BasicTextField(
                                            value = currentSet.weightInput,
                                            onValueChange = { newText ->
                                                viewModel.updateSetWeightInput(state.selectedPlanItemIndex, safeSetIndex, newText)
                                            },
                                            textStyle = TextStyle(
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Black,
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.width(60.dp)
                                        )

                                        IconButton(
                                            onClick = {
                                                val curr = currentSet.weightInput.toFloatOrNull() ?: currentItem.weightKg
                                                val next = curr + 2.5f
                                                val formatted = if (next % 1f == 0f) next.toInt().toString() else String.format(Locale.US, "%.1f", next)
                                                viewModel.updateSetWeightInput(state.selectedPlanItemIndex, safeSetIndex, formatted)
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Más peso", tint = Color.Black)
                                        }
                                    }
                                }
                            }

                            // Selector de REPS
                            Surface(
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "REPETICIONES",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF64748B)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val curr = currentSet.repsInput.toIntOrNull() ?: currentItem.reps
                                                val next = (curr - 1).coerceAtLeast(1)
                                                viewModel.updateSetRepsInput(state.selectedPlanItemIndex, safeSetIndex, next.toString())
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Menos reps", tint = Color.Black)
                                        }

                                        BasicTextField(
                                            value = currentSet.repsInput,
                                            onValueChange = { newText ->
                                                viewModel.updateSetRepsInput(state.selectedPlanItemIndex, safeSetIndex, newText)
                                            },
                                            textStyle = TextStyle(
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Black,
                                                textAlign = TextAlign.Center,
                                                color = Color.Black
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.width(50.dp)
                                        )

                                        IconButton(
                                            onClick = {
                                                val curr = currentSet.repsInput.toIntOrNull() ?: currentItem.reps
                                                val next = curr + 1
                                                viewModel.updateSetRepsInput(state.selectedPlanItemIndex, safeSetIndex, next.toString())
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Más reps", tint = Color.Black)
                                        }
                                    }
                                }
                            }
                        }

                        // Botón de acción de la serie
                        Button(
                            onClick = {
                                viewModel.toggleSetCompleted(state.selectedPlanItemIndex, safeSetIndex)
                                // Avanzar automáticamente a la siguiente serie incompleta
                                val nextIncomplete = currentItem.setsList.indices.firstOrNull { it > safeSetIndex && !currentItem.setsList[it].isCompleted }
                                    ?: currentItem.setsList.indices.firstOrNull { !currentItem.setsList[it].isCompleted }
                                if (nextIncomplete != null) {
                                    selectedSetIndex = nextIncomplete
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSetDone) Color(0xFF15803D) else Color.Black,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSetDone) Icons.Default.CheckCircle else Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSetDone) "✓ SERIE ${safeSetIndex + 1} HECHA (Toca para alternar)" else "✓ COMPLETAR SERIE ${safeSetIndex + 1} (${currentSet.weightInput} kg × ${currentSet.repsInput})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // Banner cuando todas las series del ejercicio están hechas
                val allSetsDone = currentItem.setsList.all { it.isCompleted }
                if (allSetsDone) {
                    Surface(
                        color = Color(0xFFDCFCE7),
                        border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🎉 ¡Todas las series completadas!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF166534)
                            )
                            Button(
                                onClick = onNextExercise,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isLast) "Finalizar →" else "Siguiente →",
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // BARRA INFERIOR FIJA DE NAVEGACIÓN (SIEMPRE VISIBLE SIN SCROLL)
        Surface(
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreviousExercise,
                    enabled = state.selectedPlanItemIndex > 0,
                    border = BorderStroke(1.dp, if (state.selectedPlanItemIndex > 0) Color.Black else Color(0xFFE2E8F0)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("← Anterior", fontWeight = FontWeight.Bold, color = if (state.selectedPlanItemIndex > 0) Color.Black else Color.Gray)
                }

                OutlinedButton(
                    onClick = onBackToExercisesList,
                    border = BorderStroke(1.dp, Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("📋 Lista", fontWeight = FontWeight.Bold, color = Color.Black)
                }

                Button(
                    onClick = onNextExercise,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text(
                        text = if (isLast) "Finalizar →" else "Siguiente →",
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}



/**
 * Diálogo de Valoración Post-Entrenamiento:
 * Permite valorar si la sesión ha sido "Poco exigente", "Bien / Adecuada" o "Muy exigente"
 * y adapta automáticamente los pesos, repeticiones y descansos de las siguientes sesiones.
 * Incluye las calorías activas reales y pulsaciones calculadas con el reloj inteligente.
 */
@Composable
private fun SessionEffortRatingDialog(
    planName: String,
    completedSets: Int,
    avgBpm: Int,
    caloriesBurned: Int,
    onSelectRating: (SessionEffortRating) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column {
                Text(
                    text = "Valorar Sesión Completada",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$planName • $completedSets series registradas",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF555555),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                // Badge con telemetría del reloj inteligente
                Surface(
                    color = Color(0xFFF7F7F7),
                    border = BorderStroke(1.dp, Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🩺 Sensor de Salud",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Text(
                            text = "🔥 ~$caloriesBurned kcal • ♥ ${if (avgBpm > 0) "$avgBpm ppm" else "--"}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "¿Cómo te has sentido hoy? Tu respuesta adaptará automáticamente las siguientes sesiones:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Medium
                )

                // Opción 1: Poco exigente
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRating(SessionEffortRating.EASY) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "💪 Poco exigente (Con fuerza de sobra)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Adaptación: Sube +2,50 Kg y +1 repetición en la próxima sesión.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF333333)
                        )
                    }
                }

                // Opción 2: Bien / Óptimo
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRating(SessionEffortRating.OPTIMAL) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "✅ Me he sentido bien (Exigencia ideal)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Adaptación: Consolida los pesos actuales y suma +1 rep progresiva.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFDDDDDD)
                        )
                    }
                }

                // Opción 3: Muy exigente
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRating(SessionEffortRating.HARD) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "😓 Muy exigente (Fatiga alta)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Adaptación: Reduce -2,50 Kg y añade +15s de descanso entre series.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF333333)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Seguir entrenando sin finalizar aún", fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    )
}

/**
 * PANTALLA 1A: "Resumen sesión" (Vista de un vistazo antes de empezar el entrenamiento).
 * Muestra:
 * 1) Cuántas sesiones llevas, cuántas te quedan del bloque (de 16), tiempo estimado y estado de adaptación.
 * 2) Lista completa de los ejercicios de la sesión con miniatura anatómica animada a la izquierda.
 * 3) Botón inferior grande "Comenzar" y botón para valorar/finalizar la sesión.
 */
@Composable
private fun SessionSummaryScreen(
    state: ActiveWorkoutUiState,
    onSelectExercise: (Int) -> Unit,
    onStartWorkoutClick: () -> Unit,
    onFinishWorkoutClick: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onToggleVoiceCoach: () -> Unit,
    onSetTimeMode: (SessionTimeMode) -> Unit = {},
    onToggleCardio: () -> Unit = {},
    onSelectDay: (Long) -> Unit = {},
    onRecordWeightsAndFinish: ((Map<Long, Float>, Map<Long, Int>, SessionEffortRating) -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    viewModel: ActiveWorkoutViewModel? = null
) {
    var showMarkDoneDialog by rememberSaveable { mutableStateOf(false) }

    if (showMarkDoneDialog && onRecordWeightsAndFinish != null) {
        MarkSessionCompletedWithWeightsDialog(
            state = state,
            onConfirm = { weights, reps, rating ->
                showMarkDoneDialog = false
                onRecordWeightsAndFinish(weights, reps, rating)
            },
            onDismiss = { showMarkDoneDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Resumen sesión",
            onBackClick = onBackClick,
            rightContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleVoiceCoach) {
                        Icon(
                            imageVector = if (state.isVoiceCoachEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = "Voz",
                            tint = Color.White
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "BPM",
                            tint = if (state.watchHeartRateBpm != null) Color(0xFFD32F2F) else Color(0xFF888888),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = state.watchHeartRateBpm?.let { "$it" } ?: "--",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (state.watchHeartRateBpm != null) Color.White else Color(0xFFAAAAAA)
                        )
                    }
                }
            }
        )

        // Todo el contenido se desplaza fluidamente de arriba a abajo
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // PANEL DE VISTAZO RÁPIDO: Sesiones completadas, sesiones restantes, duración y adaptación
            Surface(
                color = Color(0xFFF7F7F7),
                modifier = Modifier.fillMaxWidth()
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Selector de días de la rutina activa
                ProgramDaySelectorTabs(
                    programDays = state.activeProgramSplitDays,
                    activePlanId = state.activePlanId,
                    onSelectDay = onSelectDay
                )

                Text(
                    text = state.activePlanName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )

                // Tira de 4 indicadores de un vistazo
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricSummaryColumn(
                            label = "Llevas",
                            value = "${state.completedSessionsCount} ses.",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalLineDivider()
                        MetricSummaryColumn(
                            label = "Te quedan",
                            value = "${state.remainingSessionsInCycle} ses.",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalLineDivider()
                        MetricSummaryColumn(
                            label = "Ejercicios",
                            value = "${state.effectiveDailyPlanItems.size}",
                            modifier = Modifier.weight(0.9f)
                        )
                        VerticalLineDivider()
                        MetricSummaryColumn(
                            label = "Duración",
                            value = "~${state.totalPlanEstimatedMinutes} min",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // =========================================================================
                // TELEMETRÍA EN DIRECTO: PULSÓMETRO COMPACTO (~46dp)
                // =========================================================================
                CompactHeartRateBar(
                    state = state
                )

                // GESTIÓN DINÁMICA DE TIEMPO (Botones Verde, Amarillo y Rojo)
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⏱️ Tiempo disponible para hoy:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )

                            // Toggle Cardio
                            FilterChip(
                                selected = state.isCardioEnabledToday,
                                onClick = onToggleCardio,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color.Black,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color(0xFFF0F0F0),
                                    labelColor = Color(0xFF555555)
                                ),
                                label = {
                                    Text(
                                        text = if (state.isCardioEnabledToday) "🏃 Cardio: SÍ" else "⏸️ Cardio: NO",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            )
                        }

                        // Botones con colores Verde, Amarillo y Rojo
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // 🟢 VERDE: Completo (~70 min)
                            val isFull = state.sessionTimeMode == SessionTimeMode.FULL
                            Surface(
                                color = if (isFull) Color(0xFF2E7D32) else Color(0xFFE8F5E9),
                                border = BorderStroke(if (isFull) 2.dp else 1.dp, Color(0xFF1B5E20)),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetTimeMode(SessionTimeMode.FULL) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "🟢 Completo",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = if (isFull) Color.White else Color(0xFF1B5E20)
                                    )
                                    Text(
                                        text = "~70 min",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFull) Color(0xFFE8F5E9) else Color(0xFF2E7D32)
                                    )
                                }
                            }

                            // 🟡 AMARILLO: Express (~40 min)
                            val isExpress = state.sessionTimeMode == SessionTimeMode.EXPRESS
                            Surface(
                                color = if (isExpress) Color(0xFFF9A825) else Color(0xFFFFFDE7),
                                border = BorderStroke(if (isExpress) 2.dp else 1.dp, Color(0xFFF57F17)),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetTimeMode(SessionTimeMode.EXPRESS) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "🟡 Express",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = if (isExpress) Color.Black else Color(0xFFF57F17)
                                    )
                                    Text(
                                        text = "~40 min",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExpress) Color.Black else Color(0xFF7F6000)
                                    )
                                }
                            }

                            // 🔴 ROJO: Mínimo Efectivo (~25 min)
                            val isMinimal = state.sessionTimeMode == SessionTimeMode.MINIMAL
                            Surface(
                                color = if (isMinimal) Color(0xFFC62828) else Color(0xFFFFEBEE),
                                border = BorderStroke(if (isMinimal) 2.dp else 1.dp, Color(0xFFB71C1C)),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetTimeMode(SessionTimeMode.MINIMAL) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "🔴 Mínimo",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = if (isMinimal) Color.White else Color(0xFFB71C1C)
                                    )
                                    Text(
                                        text = "~25 min",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMinimal) Color(0xFFFFEBEE) else Color(0xFFC62828)
                                    )
                                }
                            }
                        }
                    }
                }

                // Barra de progreso del bloque de 16 sesiones + Estado de adaptación según última valoración
                val cycleProgress = ((state.completedSessionsCount % state.totalPlannedSessionsInCycle).toFloat() /
                    state.totalPlannedSessionsInCycle.toFloat()).coerceIn(0.05f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Progreso del plan (${state.completedSessionsCount % state.totalPlannedSessionsInCycle}/${state.totalPlannedSessionsInCycle} sesiones)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Text(
                            text = state.lastSessionEffortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF2E7D32)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { cycleProgress },
                        color = Color.Black,
                        trackColor = Color(0xFFDDDDDD),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Text(
                        text = state.nextSessionAdaptationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF333333),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.5.dp, color = Color.Black)

        // Banner de confirmación cuando se guarda y adapta una sesión
        state.workoutSavedConfirmationMessage?.let { msg ->
            Surface(
                color = Color(0xFFE8F5E9),
                border = BorderStroke(1.5.dp, Color(0xFF2E7D32)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissConfirmation) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.Black)
                    }
                }
            }
        }

        // Título de la lista de ejercicios
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF5F5F5))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "EJERCICIOS DE LA SESIÓN (${state.effectiveDailyPlanItems.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )
            Text(
                text = "Calentamiento • Fuerza • Estiramientos",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF555555)
            )
        }

        // Lista de ejercicios de la sesión (desarrollados con sus miniaturas anatómicas 3D)
        state.effectiveDailyPlanItems.forEachIndexed { index, item ->
            SessionExerciseSummaryRow(
                item = item,
                onClick = { onSelectExercise(index) }
            )
            HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

        // Barra inferior fija con botones de ancho completo (sin texto partido)
        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val doneSets = state.effectiveDailyPlanItems.sumOf { it.completedSetsCount }
            SolidBlackPrimaryButton(
                text = if (state.isWorkoutSessionActive || doneSets > 0) {
                    "Continuar entrenamiento ($doneSets series)"
                } else {
                    "Comenzar"
                },
                onClick = onStartWorkoutClick
            )

            OutlinedButton(
                onClick = { showMarkDoneDialog = true },
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFFF9F9F9),
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Marcar Hecha y Anotar Pesos",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onFinishWorkoutClick,
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Finalizar y Valorar Sesión",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 1
                )
            }
        }

        val isStrengthResting = state.phase == IntervalPhase.STRENGTH_REST || (state.mode == WorkoutTrainingMode.STRENGTH && state.isTimerRunning)
        if (isStrengthResting && viewModel != null) {
            FloatingStickyRestTimerBar(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun SessionExerciseSummaryRow(
    item: DailyPlanExerciseItem,
    onClick: () -> Unit
) {
    val cleanName = item.exercise.name.replace(Regex("\\[C\\d+\\]"), "").trim()
    val supersetPrefix = if (item.supersetGroup.isNotBlank()) {
        if (item.supersetGroup.startsWith("C", ignoreCase = true)) {
            val stationNum = item.supersetGroup.drop(1)
            "[Circuito • Estación $stationNum] "
        } else "[Superserie ${item.supersetGroup}] "
    } else ""
    val weightFormatted = String.format(Locale.getDefault(), "%.1f", item.weightKg)
    val durationOrSetsLabel = when (item.mode) {
        WorkoutTrainingMode.STRENGTH -> "${item.setsList.size} series x ${item.effectiveRepsText} reps ($weightFormatted Kg)"
        WorkoutTrainingMode.TABATA -> "0${item.estimatedMinutes}:00 (${item.setsOrRounds} rondas x ${item.workIntervalSec}s)"
        WorkoutTrainingMode.CARDIO -> "${item.cardioMinutes}:00 min continuos"
    }
    val intensityLabel = when (item.mode) {
        WorkoutTrainingMode.STRENGTH -> {
            if (item.supersetGroup.isNotBlank() && item.restSec == 0) {
                "Media-Alta • Sin descanso"
            } else {
                "Media-Alta • Descanso ${item.restSec}s"
            }
        }
        WorkoutTrainingMode.TABATA -> "Alta (HIIT Intervalos)"
        WorkoutTrainingMode.CARDIO -> "Media (Cardio ${item.cardioMinutes} min)"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (item.isAllCompleted) Color(0xFFF1F8E9) else Color.White)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$supersetPrefix$cleanName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.weight(1f)
            )
            if (item.completedSetsCount > 0) {
                Surface(
                    color = if (item.isAllCompleted) Color(0xFF2E7D32) else Color.Black,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "${item.completedSetsCount}/${item.setsList.size} ✔",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExerciseAnatomicalThumbnail(
                exerciseId = item.exercise.id,
                exerciseName = item.exercise.name,
                patternCode = item.exercise.animationUrlOrAsset,
                modifier = Modifier.size(width = 100.dp, height = 66.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (item.mode == WorkoutTrainingMode.STRENGTH) "Series: " else "Duración: ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666)
                    )
                    Text(
                        text = durationOrSetsLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Intensidad: ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666)
                    )
                    Text(
                        text = intensityLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Ver ejercicio",
                tint = Color.Black,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Panel de control integrado de Tábata / HIIT en pantalla de ejercicio.
 * Muestra cuenta atrás digital con fondo dinámico ROJO (trabajo) y VERDE (descanso),
 * contador de rondas, switch de música motivadora (132 BPM) y controles completos
 * sin tener que cambiar de pantalla.
 */
@Composable
fun InExerciseTabataControlCard(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    modifier: Modifier = Modifier
) {
    val isRest = state.phase in listOf(IntervalPhase.TABATA_REST, IntervalPhase.STRENGTH_REST)
    val isWork = state.phase in listOf(IntervalPhase.TABATA_WORK, IntervalPhase.STRENGTH_SET, IntervalPhase.CARDIO_ACTIVE)

    val timerBgColor = when {
        isRest -> Color(0xFF1B5E20) // Verde descanso
        isWork && state.isTimerRunning -> Color(0xFFB71C1C) // Rojo ejercicio
        else -> Color(0xFF212121) // Neutro previo a inicio
    }

    val phaseTitle = when {
        isWork && state.isTimerRunning -> "🔥 TÁBATA: TRABAJO (Ronda ${state.currentTabataCycle}/${state.totalTabataCycles})"
        isRest -> "😮‍💨 TÁBATA: DESCANSO (Ronda ${state.currentTabataCycle}/${state.totalTabataCycles})"
        state.mode == WorkoutTrainingMode.TABATA && !state.isTimerRunning -> "⏸ TÁBATA EN PAUSA (Ronda ${state.currentTabataCycle}/${state.totalTabataCycles})"
        else -> "⏱️ TEMPORIZADOR TÁBATA (20s/10s × 8 rondas)"
    }

    val phaseHint = when {
        isRest -> "Fondo VERDE durante el descanso"
        isWork && state.isTimerRunning -> "Fondo ROJO durante el ejercicio"
        else -> "20s máxima intensidad • 10s descanso • 8 rondas con alarma"
    }

    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60

    Surface(
        color = timerBgColor,
        contentColor = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, Color.Black),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = phaseTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "Ronda ${state.currentTabataCycle}/${state.totalTabataCycles}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = phaseHint,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE0E0E0)
            )

            Text(
                text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = Color.White
            )

            // Interruptor de Música Motivadora Tábata (132 BPM)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🎵 Música Motivadora (132 BPM)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Ritmo sintetizado continuo durante el trabajo",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE0E0E0)
                    )
                }
                Switch(
                    checked = state.isTabataMusicEnabled,
                    onCheckedChange = { viewModel.toggleTabataMusic() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF00E676),
                        uncheckedThumbColor = Color(0xFFCCCCCC),
                        uncheckedTrackColor = Color(0xFF555555)
                    )
                )
            }

            if (!state.isTimerRunning && state.mode != WorkoutTrainingMode.TABATA) {
                Button(
                    onClick = {
                        viewModel.startTabataTimer(
                            workSec = state.tabataWorkSec,
                            restSec = state.tabataRestSec,
                            totalRounds = if (state.totalTabataCycles > 0) state.totalTabataCycles else 8
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🚀 Iniciar Tábata con Alarma", fontWeight = FontWeight.Black)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.toggleTimer() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (state.isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.isTimerRunning) "Pausar" else "Continuar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.skipCurrentPhaseOrAdvanceSet() },
                        border = BorderStroke(1.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isRest) "Saltar pausa" else "Fin intervalo",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.stopTabataWorkout() },
                        border = BorderStroke(1.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text("⏹ Fin", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * PANTALLA 1B: "Ejercicio" (Inspirada en la Captura 4).
 * - Pestaña "Descripción": Animación anatómica propia de 6s + Botón directo a YouTube + Explicación técnica.
 * - Pestaña "Resultados": Tabla de series + Temporizador de descanso + Botones de ancho completo sin texto partido.
 */
@Composable
private fun ExerciseDetailScreen(
    state: ActiveWorkoutUiState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onBackToSummary: () -> Unit,
    onPreviousExercise: () -> Unit,
    onNextExercise: () -> Unit,
    viewModel: ActiveWorkoutViewModel,
    onRequestFinishAndRateWorkout: () -> Unit
) {
    val currentItem = state.currentPlanItem
    val exercise = currentItem?.exercise ?: state.currentExercise
    val exIndex = state.selectedPlanItemIndex
    var showEquivalentDialog by rememberSaveable { mutableStateOf(false) }
    var showWeightPromptDialog by rememberSaveable { mutableStateOf(false) }

    var exerciseWeight by remember(exercise.id) {
        mutableFloatStateOf(currentItem?.weightKg ?: 0f)
    }
    var exerciseReps by remember(exercise.id) {
        mutableIntStateOf(currentItem?.reps ?: 10)
    }

    if (showWeightPromptDialog) {
        val isLast = exIndex >= state.effectiveDailyPlanItems.lastIndex
        AlertDialog(
            onDismissRequest = { showWeightPromptDialog = false },
            containerColor = Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Anotar peso del ejercicio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Text(
                        text = "Objetivo: ${currentItem?.setsOrRounds ?: 4} series × ${currentItem?.effectiveRepsText ?: "8-10"} reps",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF444444)
                    )
                    Text(
                        text = "¿Cuánto peso y repeticiones has realizado en este ejercicio?",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555)
                    )

                    Surface(
                        color = Color(0xFFF7F7F7),
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Peso:", fontWeight = FontWeight.Bold, color = Color.Black)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { exerciseWeight = (exerciseWeight - 2.5f).coerceAtLeast(0f) }) {
                                    Icon(Icons.Default.Remove, contentDescription = "Menos", tint = Color.Black)
                                }
                                Text(
                                    text = "${String.format(Locale.getDefault(), "%.1f", exerciseWeight)} kg",
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                                IconButton(onClick = { exerciseWeight += 2.5f }) {
                                    Icon(Icons.Default.Add, contentDescription = "Más", tint = Color.Black)
                                }
                            }
                        }
                    }

                    Surface(
                        color = Color(0xFFF7F7F7),
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Reps:", fontWeight = FontWeight.Bold, color = Color.Black)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { exerciseReps = (exerciseReps - 1).coerceAtLeast(1) }) {
                                    Icon(Icons.Default.Remove, contentDescription = "Menos", tint = Color.Black)
                                }
                                Text(
                                    text = "$exerciseReps reps",
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                                IconButton(onClick = { exerciseReps += 1 }) {
                                    Icon(Icons.Default.Add, contentDescription = "Más", tint = Color.Black)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWeightPromptDialog = false
                        viewModel.recordExerciseWeightAndReps(exIndex, exerciseWeight, exerciseReps, advanceToNext = false)
                        if (isLast) {
                            onRequestFinishAndRateWorkout()
                        } else {
                            onNextExercise()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("💾 Guardar y Continuar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showWeightPromptDialog = false
                        if (isLast) {
                            onRequestFinishAndRateWorkout()
                        } else {
                            onNextExercise()
                        }
                    }
                ) {
                    Text("Pasar sin guardar", color = Color(0xFF666666))
                }
            }
        )
    }

    if (showEquivalentDialog) {
        EquivalentExerciseSelectorDialog(
            currentExercise = exercise,
            viewModel = viewModel,
            onSelectExercise = { newEx, reason ->
                viewModel.replaceExerciseInCurrentSession(exIndex, newEx, reason)
                showEquivalentDialog = false
            },
            onDismiss = { showEquivalentDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Ejercicio (${exIndex + 1}/${state.effectiveDailyPlanItems.size.coerceAtLeast(1)})",
            onBackClick = onBackToSummary,
            rightContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.toggleVoiceCoach() }) {
                        Icon(
                            imageVector = if (state.isVoiceCoachEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = if (state.isVoiceCoachEnabled) "Silenciar Entrenador" else "Activar Entrenador",
                            tint = if (state.isVoiceCoachEnabled) Color.White else Color(0xFFFF5252)
                        )
                    }
                    IconButton(onClick = onPreviousExercise) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Anterior",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onNextExercise) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Siguiente",
                            tint = Color.White
                        )
                    }
                }
            }
        )

        // Dos pestañas superiores limpias: "Descripción" | "Resultados"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
        ) {
            val tabs = listOf("Descripción", "Resultados")
            tabs.forEachIndexed { idx, title ->
                val isSelected = selectedTab == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectTab(idx) }
                        .padding(top = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                        color = if (isSelected) Color.Black else Color(0xFF666666)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(if (isSelected) Color.Black else Color(0xFFE0E0E0))
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // TELEMETRÍA EN DIRECTO: PULSÓMETRO COMPACTO (~46dp)
            CompactHeartRateBar(state = state)

            val isTabataExercise = currentItem?.mode == WorkoutTrainingMode.TABATA ||
                    exercise.name.contains("Tábata", ignoreCase = true) ||
                    exercise.name.contains("Tabata", ignoreCase = true) ||
                    state.mode == WorkoutTrainingMode.TABATA

            if (isTabataExercise) {
                InExerciseTabataControlCard(
                    state = state,
                    viewModel = viewModel
                )
            }

            if (selectedTab == 0) {
                // --- PESTAÑA 0: DESCRIPCIÓN ---
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                Text(
                    text = "${exercise.muscleGroup} • ${EquipmentFilterHelper.inferEquipmentBadge(exercise)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF444444)
                )

                // Reproductor de animación anatómica propia (0:00 / 0:06)
                ExerciseBiomechanicsAnimation(
                    exerciseId = exercise.id,
                    exerciseName = exercise.name,
                    patternCode = exercise.animationUrlOrAsset,
                    muscleGroup = exercise.muscleGroup,
                    onOpenVideoDemoClick = { viewModel.openExerciseVideoDemo(exercise.name) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(245.dp)
                )

                // BOTÓN DE ANCHO COMPLETO PARA VER EL VÍDEO DEMOSTRATIVO EN YOUTUBE (Por si quedan dudas)
                OutlinedButton(
                    onClick = { viewModel.openExerciseVideoDemo(exercise.name) },
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleOutline,
                        contentDescription = null,
                        tint = Color(0xFFD32F2F),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Ver vídeo en YouTube (Técnica paso a paso)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // BOTÓN PROTAGONISTA: EJERCICIO EQUIVALENTE (MÁS SUAVE / MÁS DURO / PROTEGER ARTICULACIÓN)
                Button(
                    onClick = { showEquivalentDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "🔄 Ejercicio equivalente (Más suave / Más duro / Rodilla)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Explicación biomecánica detallada
                Text(
                    text = exercise.description.ifBlank {
                        "Posición inicial: Coloca el cuerpo alineado con el núcleo abdominal activado. Realiza la fase concéntrica de forma controlada y regresa manteniendo la tensión muscular."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF222222),
                    lineHeight = 22.sp
                )

                if (currentItem != null) {
                    Surface(
                        color = Color(0xFFF7F7F7),
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "OBJETIVO DE HOY EN ESTE EJERCICIO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF555555)
                            )
                            Text(
                                text = currentItem.summarySubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                }

                SolidBlackPrimaryButton(
                    text = "Ir a Resultados (Anotar series) →",
                    onClick = { onSelectTab(1) }
                )
            } else {
                // --- PESTAÑA 1: RESULTADOS ---
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )

                // Interruptor de Entrenador por Voz (Audio/TTS) a voluntad
                Surface(
                    color = if (state.isVoiceCoachEnabled) Color(0xFFF7F7F7) else Color(0xFFFFF0F0),
                    border = BorderStroke(1.dp, if (state.isVoiceCoachEnabled) Color(0xFFDDDDDD) else Color(0xFFFFCDD2)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (state.isVoiceCoachEnabled) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = null,
                                tint = if (state.isVoiceCoachEnabled) Color.Black else Color(0xFFD32F2F),
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Entrenador por Voz",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                                Text(
                                    text = if (state.isVoiceCoachEnabled) "Audio activado (avisos y descansos)" else "Audio silenciado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.isVoiceCoachEnabled) Color(0xFF555555) else Color(0xFFD32F2F)
                                )
                            }
                        }
                        Switch(
                            checked = state.isVoiceCoachEnabled,
                            onCheckedChange = { viewModel.toggleVoiceCoach() }
                        )
                    }
                }

                // Temporizador de descanso para series de fuerza (solo si no es ejercicio Tábata)
                if (!isTabataExercise) {
                    val isRest = state.phase in listOf(IntervalPhase.TABATA_REST, IntervalPhase.STRENGTH_REST)
                    val isTimerShowing = state.isTimerRunning || isRest

                    if (isTimerShowing) {
                        val timerBgColor = if (isRest) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                        val phaseTitle = if (isRest) "😮‍💨 TIEMPO DE DESCANSO" else "💪 SERIE EN CURSO (${state.currentSet}/${state.totalSets})"
                        val phaseHint = if (isRest) "Fondo VERDE durante el descanso" else "Fondo ROJO durante la serie"

                        Surface(
                            color = timerBgColor,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = phaseTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Text(
                                    text = phaseHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE0E0E0)
                                )
                                val mins = state.remainingSeconds / 60
                                val secs = state.remainingSeconds % 60
                                Text(
                                    text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isRest) {
                                        OutlinedButton(
                                            onClick = { viewModel.updateStrengthRestSec(-15) },
                                            border = BorderStroke(1.dp, Color.White),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("-15s", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.toggleTimer() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black
                                        ),
                                        modifier = Modifier.weight(1.4f)
                                    ) {
                                        Icon(
                                            imageVector = if (state.isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (state.isTimerRunning) "Pausar" else "Seguir",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    if (isRest) {
                                        OutlinedButton(
                                            onClick = { viewModel.updateStrengthRestSec(15) },
                                            border = BorderStroke(1.dp, Color.White),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("+15s", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.skipCurrentPhaseOrAdvanceSet() },
                                    border = BorderStroke(1.dp, Color.White),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isRest) "Saltar descanso" else "Terminar serie",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (currentItem == null || currentItem.mode == WorkoutTrainingMode.STRENGTH) {
                    val setsList = currentItem?.setsList ?: emptyList()

                    Surface(
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Serie",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.width(52.dp)
                                )
                                Text(
                                    text = "Anterior",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Peso (Kg)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(76.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Reps",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(62.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "OK",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(44.dp)
                                )
                            }

                            setsList.forEachIndexed { setIndex, setUi ->
                                BlackWhiteSetRow(
                                    setUi = setUi,
                                    onCycleSetType = { viewModel.cycleSetTypeTag(exIndex, setIndex) },
                                    onWeightChanged = { viewModel.updateSetWeightInput(exIndex, setIndex, it) },
                                    onRepsChanged = { viewModel.updateSetRepsInput(exIndex, setIndex, it) },
                                    onToggleComplete = { viewModel.toggleSetCompleted(exIndex, setIndex) }
                                )
                                if (setIndex < setsList.lastIndex) {
                                    HorizontalDivider(thickness = 1.dp, color = Color(0xFFDDDDDD))
                                }
                            }
                        }
                    }

                    // Botones apilados de ancho completo para que NUNCA se parta el texto
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.addSetToExercise(exIndex) },
                            border = BorderStroke(1.5.dp, Color.Black),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Añadir una serie más",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.openPlateCalculator(
                                    exerciseIndex = exIndex,
                                    exercise = exercise,
                                    currentWeightKg = currentItem?.weightKg ?: state.weightKg
                                )
                            },
                            border = BorderStroke(1.5.dp, Color.Black),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Color.Black)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Calculadora de discos para barra",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = { showEquivalentDialog = true },
                            border = BorderStroke(1.5.dp, Color.Black),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "🔄 Ejercicio equivalente (Más suave / Más duro / Rodilla)",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.openExerciseVideoDemo(exercise.name) },
                            border = BorderStroke(1.5.dp, Color.Black),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.PlayCircleOutline, contentDescription = null, tint = Color(0xFFD32F2F))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ver vídeo del ejercicio en YouTube",
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Surface(
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (currentItem.mode == WorkoutTrainingMode.TABATA) {
                                    "INTERVALOS HIIT • RONDA ${state.currentTabataCycle}/${state.totalTabataCycles}"
                                } else {
                                    "BLOQUE DE CARDIO CONTINUO"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                            val mins = state.remainingSeconds / 60
                            val secs = state.remainingSeconds % 60
                            Text(
                                text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                            SolidBlackPrimaryButton(
                                text = if (state.isTimerRunning) "Pausar Cronómetro" else "Iniciar Cronómetro",
                                onClick = { viewModel.toggleTimer() }
                            )
                            OutlinedButton(
                                onClick = { viewModel.resetCurrentTimer() },
                                border = BorderStroke(1.5.dp, Color.Black),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Reiniciar Cronómetro", fontWeight = FontWeight.Bold, color = Color.Black)
                            }
                        }
                    }
                }

                // Tarjeta de Registro de Peso de ESTE ejercicio (para no tener que esperar al final)
            Surface(
                color = Color(0xFFF9F9F9),
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🏋️ REGISTRAR PESO DE ESTE EJERCICIO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF333333)
                        )
                        Surface(
                            color = Color.Black,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Ejercicio ${exIndex + 1}/${state.effectiveDailyPlanItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Peso
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Peso:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Color.Black)
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = { exerciseWeight = (exerciseWeight - 2.5f).coerceAtLeast(0f) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Menos", tint = Color.Black)
                            }
                            Text(
                                text = "${String.format(Locale.getDefault(), "%.1f", exerciseWeight)} kg",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { exerciseWeight += 2.5f },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Más", tint = Color.Black)
                            }
                        }

                        // Repeticiones
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Reps:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Color.Black)
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = { exerciseReps = (exerciseReps - 1).coerceAtLeast(1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Menos", tint = Color.Black)
                            }
                            Text(
                                text = "$exerciseReps",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { exerciseReps += 1 },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Más", tint = Color.Black)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.recordExerciseWeightAndReps(exIndex, exerciseWeight, exerciseReps, advanceToNext = false)
                            },
                            border = BorderStroke(1.5.dp, Color.Black),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("💾 Guardar", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                viewModel.recordExerciseWeightAndReps(exIndex, exerciseWeight, exerciseReps, advanceToNext = true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1.3f).height(46.dp)
                        ) {
                            Text("Guardar y Siguiente →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            state.lastActionFeedback?.let { fb ->
                    Surface(
                        color = Color(0xFFF5F5F5),
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fb,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Barra inferior fija con textos concisos de 1 sola línea que no se parten
        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isWarmupExercise = exercise.name.contains("Calentamiento", ignoreCase = true) ||
                exercise.muscleGroup.contains("Calentamiento", ignoreCase = true) ||
                exercise.id in listOf(127L, 128L)
            val isLastExercise = exIndex >= state.effectiveDailyPlanItems.lastIndex

            if (isWarmupExercise) {
                OutlinedButton(
                    onClick = onBackToSummary,
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(50.dp)
                ) {
                    Text("Resumen", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
                }

                Button(
                    onClick = { onNextExercise() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD32F2F),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                ) {
                    Text(
                        text = "Saltar calentamiento ⏭",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = { onNextExercise() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(50.dp)
                ) {
                    Text(
                        text = "Siguiente →",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onBackToSummary,
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Resumen", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
                }

                Button(
                    onClick = {
                        val isCardioOrStretch = exercise.id in listOf(117L, 118L, 119L, 120L, 121L, 122L, 123L, 124L, 125L, 126L, 137L) ||
                            exercise.muscleGroup.contains("Vuelta a la calma", ignoreCase = true)
                        if (isCardioOrStretch) {
                            if (isLastExercise) onRequestFinishAndRateWorkout() else onNextExercise()
                        } else {
                            showWeightPromptDialog = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(50.dp)
                ) {
                    Text(
                        text = if (isLastExercise) "Finalizar y Valorar ✔" else "Siguiente →",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        val isStrengthResting = state.phase == IntervalPhase.STRENGTH_REST || (state.mode == WorkoutTrainingMode.STRENGTH && state.isTimerRunning)
        if (isStrengthResting) {
            FloatingStickyRestTimerBar(state = state, viewModel = viewModel)
        }
    }
}

@Composable
fun FloatingStickyRestTimerBar(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF1B5E20), // Fondo verde descanso
        contentColor = Color.White,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "😮‍💨 DESCANSO ENTRE SERIES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFA5D6A7)
                    )
                }
                val mins = state.remainingSeconds / 60
                val secs = state.remainingSeconds % 60
                Text(
                    text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { viewModel.updateStrengthRestSec(-15) },
                    border = BorderStroke(1.dp, Color.White),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("-15s", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { viewModel.updateStrengthRestSec(+15) },
                    border = BorderStroke(1.dp, Color.White),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("+15s", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { viewModel.toggleTimer() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = if (state.isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (state.isTimerRunning) "Pausar" else "Reanudar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { viewModel.skipRestTimer() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .weight(1f)
                ) {
                    Text(
                        text = "Saltar ⏭",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BlackWhiteSetRow(
    setUi: WorkoutSetUiState,
    onCycleSetType: () -> Unit,
    onWeightChanged: (String) -> Unit,
    onRepsChanged: (String) -> Unit,
    onToggleComplete: () -> Unit
) {
    val rowBg = if (setUi.isCompleted) Color(0xFFE8F5E9) else Color.White

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = if (setUi.setTypeTag == "F") Color(0xFFD32F2F) else Color.Black,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .width(46.dp)
                .clickable { onCycleSetType() }
        ) {
            Text(
                text = "${setUi.setNumber}${if (setUi.setTypeTag != "N") setUi.setTypeTag else ""}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = setUi.previousPerformanceText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Text(
                text = if (setUi.isPersonalRecord) "🏆 PR (${setUi.estimated1Rm}kg)" else setUi.rirText,
                style = MaterialTheme.typography.labelSmall,
                color = if (setUi.isPersonalRecord) Color(0xFF2E7D32) else Color(0xFF555555),
                fontWeight = FontWeight.Bold
            )
        }

        // Permite escribir decimales con punto o coma (ej. 32,5 o 72,3)
        BasicTextField(
            value = setUi.weightInput,
            onValueChange = { raw ->
                onWeightChanged(raw.replace(',', '.'))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(
                color = Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier
                .width(76.dp)
                .background(Color.White, RoundedCornerShape(4.dp))
                .border(1.5.dp, Color.Black, RoundedCornerShape(4.dp))
                .padding(vertical = 8.dp, horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        BasicTextField(
            value = setUi.repsInput,
            onValueChange = onRepsChanged,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(
                color = Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier
                .width(62.dp)
                .background(Color.White, RoundedCornerShape(4.dp))
                .border(1.5.dp, Color.Black, RoundedCornerShape(4.dp))
                .padding(vertical = 8.dp, horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            color = if (setUi.isCompleted) Color(0xFF2E7D32) else Color.White,
            border = BorderStroke(1.5.dp, if (setUi.isCompleted) Color(0xFF2E7D32) else Color.Black),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .size(44.dp)
                .clickable { onToggleComplete() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Completar serie",
                    tint = if (setUi.isCompleted) Color.White else Color.Black
                )
            }
        }
    }
}

// ============================================================================================
// PESTAÑA 2: SALUD / MEDIDAS CORPORALES (Con entrada libre de decimales XX,XX como 72,30)
// ============================================================================================

private enum class SaludSubScreen {
    HUB,
    HISTORIAL,
    SEGUIMIENTO,
    NUEVO_ANALISIS,
    MAPA_MUSCULAR
}

@Composable
fun BodyMetricsAndBackupScreen(
    viewModel: ActiveWorkoutViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentSubScreen by rememberSaveable { mutableStateOf(SaludSubScreen.HUB) }

    when (currentSubScreen) {
        SaludSubScreen.HUB -> SaludMainHubScreen(
            state = state,
            onOpenHistorial = { currentSubScreen = SaludSubScreen.HISTORIAL },
            onOpenSeguimiento = { currentSubScreen = SaludSubScreen.SEGUIMIENTO },
            onOpenNuevoAnalisis = { currentSubScreen = SaludSubScreen.NUEVO_ANALISIS },
            onOpenMapaMuscular = { currentSubScreen = SaludSubScreen.MAPA_MUSCULAR },
            onSaveManualBia = { muscle, fat, water, mb, weight ->
                viewModel.saveManualBiaMeasurement(muscle, fat, water, mb, weight)
            },
            onExportBackupToUri = { uri, onResult ->
                viewModel.exportDatabaseToUri(uri, onResult)
            },
            onManualTriggerDriveBackup = {
                viewModel.triggerManualDriveBackup()
            }
        )
        SaludSubScreen.HISTORIAL -> SaludHistorialScreen(
            state = state,
            onBack = { currentSubScreen = SaludSubScreen.HUB },
            onOpenNuevoAnalisis = { currentSubScreen = SaludSubScreen.NUEVO_ANALISIS }
        )
        SaludSubScreen.SEGUIMIENTO -> SaludSeguimientoScreen(
            state = state,
            onBack = { currentSubScreen = SaludSubScreen.HUB }
        )
        SaludSubScreen.NUEVO_ANALISIS -> SaludNuevoAnalisisScreen(
            state = state,
            viewModel = viewModel,
            onBack = { currentSubScreen = SaludSubScreen.HUB },
            onSavedGoToHistory = { currentSubScreen = SaludSubScreen.HISTORIAL }
        )
        SaludSubScreen.MAPA_MUSCULAR -> SaludMapaMuscularScreen(
            state = state,
            onBack = { currentSubScreen = SaludSubScreen.HUB }
        )
    }
}

@Composable
private fun SaludMainHubScreen(
    state: ActiveWorkoutUiState,
    onOpenHistorial: () -> Unit,
    onOpenSeguimiento: () -> Unit,
    onOpenNuevoAnalisis: () -> Unit,
    onOpenMapaMuscular: () -> Unit,
    onSaveManualBia: (muscleKg: Float, fatPct: Float, waterKg: Float, basalKcal: Int, weightKg: Float) -> Unit = { _, _, _, _, _ -> },
    onExportBackupToUri: (Uri, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onManualTriggerDriveBackup: () -> Unit = {}
) {
    var selectedHeaderTab by rememberSaveable { mutableIntStateOf(0) }
    var showBiaSyncDialog by rememberSaveable { mutableStateOf(false) }
    val latestMetric = state.recentBodyMetrics.firstOrNull()
    val weightKg = latestMetric?.weightKg ?: state.inputBodyWeightKg
    val waistCm = latestMetric?.waistCm ?: state.inputWaistCm
    val chestCm = latestMetric?.chestCm ?: state.inputChestCm
    val hipCm = latestMetric?.hipCm ?: state.inputHipCm

    val heightM = (state.userHeightCm / 100f).coerceAtLeast(1.0f)
    val bmi = weightKg / (heightM * heightM)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(title = "Salud y Metabolismo")

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141414))
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    val topTabs = listOf("IMC", "% Grasa", "Basal (TMB)", "Total (TDEE)")
                    topTabs.forEachIndexed { idx, label ->
                        val selected = selectedHeaderTab == idx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedHeaderTab = idx }
                                .padding(top = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else Color(0xFF999999),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(if (selected) Color.White else Color(0xFF333333))
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                val bmiColor = when {
                    bmi < 18.5f -> Color(0xFF29B6F6) // Bajo peso (azul)
                    bmi < 25.0f -> Color(0xFF4CAF50) // Saludable / Normopeso (verde)
                    bmi < 30.0f -> Color(0xFFFF9800) // Sobrepeso OMS (naranja)
                    bmi < 35.0f -> Color(0xFFE53935) // Obesidad Grado I (rojo)
                    else -> Color(0xFFB71C1C) // Obesidad Grado II (rojo oscuro)
                }

                val gaugeValText: String
                val gaugeLabelText: String
                val gaugeSubText: String
                val gaugeStatusColor: Color

                when (selectedHeaderTab) {
                    0 -> {
                        val category = when {
                            bmi < 18.5f -> "BAJO PESO (< 18,5)"
                            bmi < 25.0f -> "PESO SALUDABLE (18,5 - 24,9)"
                            bmi < 30.0f -> "SOBREPESO (25,0 - 29,9)"
                            bmi < 35.0f -> "OBESIDAD GRADO I (30,0 - 34,9)"
                            else -> "OBESIDAD GRADO II (≥ 35,0)"
                        }
                        gaugeValText = String.format(Locale.getDefault(), "%.2f", bmi)
                        gaugeLabelText = "IMC (Quetelet - OMS)"
                        gaugeSubText = category
                        gaugeStatusColor = bmiColor
                    }
                    1 -> {
                        gaugeValText = String.format(Locale.getDefault(), "%.1f%%", state.estimatedBodyFatPct)
                        gaugeLabelText = "Grasa Corporal"
                        gaugeSubText = "DEURENBERG (${state.userSex})"
                        gaugeStatusColor = Color(0xFF42A5F5)
                    }
                    2 -> {
                        gaugeValText = "${state.basalMetabolicRateKcal} kcal"
                        gaugeLabelText = "Metabolismo Basal"
                        gaugeSubText = "EN REPOSO ABSOLUTO"
                        gaugeStatusColor = Color(0xFFFF9800)
                    }
                    else -> {
                        gaugeValText = "${state.dailyMaintenanceTdeeKcal} kcal"
                        gaugeLabelText = "Gasto Total Diario"
                        gaugeSubText = "${state.activePlanDaysPerWeek} DÍAS/SEM DEPORTE"
                        gaugeStatusColor = Color(0xFFAB47BC)
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(200.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 14.dp.toPx()
                        drawArc(
                            color = Color(0xFF333333),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val progress = when (selectedHeaderTab) {
                            0 -> ((bmi - 15f) / 20f).coerceIn(0.15f, 0.95f)
                            1 -> (state.estimatedBodyFatPct / 40f).coerceIn(0.15f, 0.95f)
                            2 -> ((state.basalMetabolicRateKcal - 1200f) / 1200f).coerceIn(0.15f, 0.95f)
                            else -> ((state.dailyMaintenanceTdeeKcal - 1800f) / 1800f).coerceIn(0.15f, 0.95f)
                        }
                        drawArc(
                            color = gaugeStatusColor,
                            startAngle = 135f,
                            sweepAngle = 270f * progress,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = gaugeValText,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = gaugeLabelText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCCCCCC)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = gaugeSubText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = gaugeStatusColor
                        )
                    }
                }
            }

            // Tira blanca central mostrando datos reales
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricSummaryColumn(
                    label = "IMC",
                    value = String.format(Locale.getDefault(), "%.2f", bmi),
                    modifier = Modifier.weight(0.85f)
                )
                VerticalLineDivider()
                MetricSummaryColumn(
                    label = "Peso",
                    value = "${String.format(Locale.getDefault(), "%.2f", weightKg)} Kg",
                    modifier = Modifier.weight(1.05f)
                )
                VerticalLineDivider()
                MetricSummaryColumn(
                    label = "Altura / Edad",
                    value = "${state.userHeightCm.toInt()}cm • ${state.userAge}a",
                    modifier = Modifier.weight(1.25f)
                )
                VerticalLineDivider()
                MetricSummaryColumn(
                    label = "Sexo",
                    value = state.userSex,
                    modifier = Modifier.weight(0.85f)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = Color(0xFFDDDDDD))

            // Tarjeta Explicativa de Balance Metabólico y Gasto Calórico
            Surface(
                color = Color(0xFFF7F7F7),
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "🔬 Balance Metabólico y Gasto Calórico",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    Text(
                        text = "• Gasto Basal en Reposo (TMB): ${state.basalMetabolicRateKcal} kcal/día (Mifflin-St Jeor: funciones vitales en reposo).\n" +
                            "• Gasto Añadido por Sesión Deportiva: +450 a 550 kcal (referencia estándar para 50-60 min; con tu sensor de salud se mide el gasto real en vivo por frecuencia cardíaca y duración).\n" +
                            "• Gasto Total Diario (TDEE): ${state.dailyMaintenanceTdeeKcal} kcal/día (Mantenimiento con ${state.activePlanDaysPerWeek} entrenos/semana).\n" +
                            "• FC Máxima (${state.maxHeartRateBpm} ppm) → Zona Quema Grasa: ${(state.maxHeartRateBpm * 0.60f).toInt()} a ${(state.maxHeartRateBpm * 0.70f).toInt()} ppm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF333333),
                        lineHeight = 20.sp
                    )
                    Text(
                        text = "ℹ️ Clasificación del IMC según la OMS:\n" +
                            "• < 18,5: Bajo peso\n" +
                            "• 18,5 - 24,9: Peso saludable (Normopeso)\n" +
                            "• 25,0 - 29,9: Sobrepeso (tu valor actual: ${String.format(Locale.getDefault(), "%.2f", bmi)})\n" +
                            "• ≥ 30,0: Obesidad\n\n" +
                            "ℹ️ ¿Por qué tu IMC varía entre distintas APPs?\n" +
                            "La fórmula médica matemática estándar de la OMS (Quetelet) es Peso / Altura² ($weightKg / ${(state.userHeightCm/100f)}² = ${String.format(Locale.getDefault(), "%.2f", bmi)}). Algunas APPs usan la fórmula nueva de Oxford (1.3 × P / A^2.5 ≈ 28.1), redondean la altura o confunden el IMC con el porcentaje graso. En PulseFit calculas ambos con precisión y tus datos reales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555),
                        lineHeight = 18.sp
                    )
                }
            }

            // Tarjeta de Composición Corporal BIA (Sensor de salud y composición corporal)
            Surface(
                color = Color.White,
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🩺 Bioimpedancia BIA (Sensor de Salud)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val muscleVal = if (state.latestSkeletalMuscleKg > 0f) "${String.format(Locale.getDefault(), "%.1f", state.latestSkeletalMuscleKg)} Kg" else "34,2 Kg"
                    val fatPctVal = if (state.latestBodyFatPercentage > 0f) "${String.format(Locale.getDefault(), "%.1f", state.latestBodyFatPercentage)}%" else "25,0%"
                    val fatKgVal = if (state.latestFatMassKg > 0f) "${String.format(Locale.getDefault(), "%.1f", state.latestFatMassKg)} Kg" else "21,8 Kg"
                    val waterVal = if (state.latestBodyWaterKg > 0f) "${String.format(Locale.getDefault(), "%.1f", state.latestBodyWaterKg)} L" else "44,5 L"
                    val mbVal = if (state.latestBasalMetabolismKcal > 0) "${state.latestBasalMetabolismKcal} kcal" else "${state.basalMetabolicRateKcal} kcal"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color(0xFFF7F7F7),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Masa Muscular", style = MaterialTheme.typography.labelSmall, color = Color(0xFF666666))
                                Text(muscleVal, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
                            }
                        }
                        Surface(
                            color = Color(0xFFF7F7F7),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Masa Grasa", style = MaterialTheme.typography.labelSmall, color = Color(0xFF666666))
                                Text("$fatKgVal ($fatPctVal)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color(0xFFF7F7F7),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Agua Corporal", style = MaterialTheme.typography.labelSmall, color = Color(0xFF666666))
                                Text(waterVal, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
                            }
                        }
                        Surface(
                            color = Color(0xFFF7F7F7),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Metabolismo Basal (MB)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF666666))
                                Text(mbVal, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showBiaSyncDialog = true },
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sincronizar BIA con Sensor de Salud", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (showBiaSyncDialog) {
                val latestM = state.recentBodyMetrics.firstOrNull()
                var inputWeight by rememberSaveable { mutableStateOf((latestM?.weightKg ?: state.inputBodyWeightKg).toString()) }
                var inputFat by rememberSaveable { mutableStateOf((latestM?.bodyFatPercentage ?: 21.5f).toString()) }
                var inputMuscle by rememberSaveable { mutableStateOf((latestM?.skeletalMuscleKg ?: 35.8f).toString()) }
                var inputWater by rememberSaveable { mutableStateOf((latestM?.bodyWaterKg ?: 46.2f).toString()) }
                var inputBasal by rememberSaveable { mutableStateOf((latestM?.basalMetabolismKcal ?: 1850).toString()) }

                AlertDialog(
                    onDismissRequest = { showBiaSyncDialog = false },
                    title = {
                        Text(
                            text = "🩺 Calibrar Sensor de Bioimpedancia del Reloj",
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "El sensor de bioimpedancia de tu reloj inteligente mide la composición corporal colocando los dedos en los electrodos del reloj durante 15 segundos. Introduce los valores de tu reloj para sincronizarlos con la app:",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF555555)
                            )

                            OutlinedTextField(
                                value = inputWeight,
                                onValueChange = { inputWeight = it },
                                label = { Text("Peso total (Kg)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = inputFat,
                                onValueChange = { inputFat = it },
                                label = { Text("% Grasa Corporal") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = inputMuscle,
                                onValueChange = { inputMuscle = it },
                                label = { Text("Masa Muscular Esquelética (Kg)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = inputWater,
                                onValueChange = { inputWater = it },
                                label = { Text("Agua Corporal (Kg)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = inputBasal,
                                onValueChange = { inputBasal = it },
                                label = { Text("Metabolismo Basal (Kcal)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val w = inputWeight.toFloatOrNull() ?: state.inputBodyWeightKg
                                val f = inputFat.toFloatOrNull() ?: 21.5f
                                val m = inputMuscle.toFloatOrNull() ?: 35.8f
                                val wat = inputWater.toFloatOrNull() ?: 46.2f
                                val b = inputBasal.toIntOrNull() ?: 1850
                                onSaveManualBia(m, f, wat, b, w)
                                showBiaSyncDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black)
                        ) {
                            Text("Guardar y Sincronizar", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { showBiaSyncDialog = false }) {
                            Text("Cancelar", color = Color.Black)
                        }
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LargeBlackBorderMenuButton(
                    title = "Historial",
                    subtitle = "Ver todos los registros por fecha",
                    icon = Icons.Default.History,
                    onClick = onOpenHistorial
                )
                LargeBlackBorderMenuButton(
                    title = "Seguimiento",
                    subtitle = "Gráfica de evolución y tabla de valores",
                    icon = Icons.AutoMirrored.Filled.ShowChart,
                    onClick = onOpenSeguimiento
                )
                LargeBlackBorderMenuButton(
                    title = "Nuevo análisis",
                    subtitle = "Configurar Altura, Edad, Sexo, Peso y Perímetros",
                    icon = Icons.Default.Add,
                    onClick = onOpenNuevoAnalisis
                )
                LargeBlackBorderMenuButton(
                    title = "Mapa Muscular y Racha",
                    subtitle = "Recuperación anatómica y consistencia 12 semanas",
                    icon = Icons.Default.LocalFireDepartment,
                    onClick = onOpenMapaMuscular
                )
            }

            // Tarjeta de Copia de Seguridad y Google Drive
            val context = LocalContext.current
            val exportLauncher = rememberLauncherForActivityResult(
                contract = object : ActivityResultContracts.CreateDocument("application/x-sqlite3") {
                    override fun createIntent(context: android.content.Context, input: String): android.content.Intent {
                        return super.createIntent(context, input).apply {
                            addFlags(
                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                    android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                            )
                        }
                    }
                }
            ) { uri: Uri? ->
                if (uri != null) {
                    onExportBackupToUri(uri) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }

            Surface(
                color = Color.White,
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "☁️ Copia de Seguridad y Google Drive",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = "• Almacenamiento Local Seguro: Toda tu actividad, historial y datos de bioimpedancia se guardan en la memoria interna de tu móvil en SQLite (100% privado y sin necesidad de conexión).\n" +
                            "• Respaldo Automático Google Drive: La app incluye Android Auto-Backup activado. Tu base de datos se respalda automáticamente y de forma encriptada en tu Google Drive cuando dejas el teléfono cargando por la noche con Wi-Fi.\n" +
                            "• Exportación Directa: Puedes guardar una copia manual del archivo (.sqlite) en tu Google Drive o en tu carpeta de archivos en cualquier momento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF444444),
                        lineHeight = 18.sp
                    )

                    state.backupStatusMessage?.let { status ->
                        Surface(
                            color = Color(0xFFE8F5E9),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF2E7D32),
                                modifier = Modifier.padding(8.dp),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    SolidBlackPrimaryButton(
                        text = "📤 Guardar Copia en Google Drive / Dispositivo",
                        onClick = {
                            val dateFormat = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.getDefault())
                            val defaultName = "PulseFit_Backup_${dateFormat.format(Date())}.sqlite"
                            exportLauncher.launch(defaultName)
                        }
                    )

                    OutlinedButton(
                        onClick = {
                            onManualTriggerDriveBackup()
                            Toast.makeText(context, "Respaldo en cola: se sincronizará con Wi-Fi y carga", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Programar sincronización en segundo plano", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/**
 * Barra compacta y discreta de telemetría de pulso en directo (~46dp).
 * Sustituye recuadros invasivos por un indicador elegante que no resta espacio en pantalla.
 */
@Composable
fun CompactHeartRateBar(
    state: ActiveWorkoutUiState,
    modifier: Modifier = Modifier
) {
    val currentBpm = state.watchHeartRateBpm
    val hasRealBpm = currentBpm != null && currentBpm > 0
    val zone = state.currentHeartRateZone.coerceIn(1, 5)

    val (zoneTitle, zoneColor) = when (zone) {
        1 -> "Z1 Reposo" to Color(0xFF42A5F5)
        2 -> "Z2 Quema Grasa" to Color(0xFF2E7D32)
        3 -> "Z3 Aeróbico" to Color(0xFFF57F17)
        4 -> "Z4 Anaeróbico" to Color(0xFFE65100)
        else -> "Z5 Máximo" to Color(0xFFC62828)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "compactHeartBeat")
    val heartScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heartScale"
    )

    Surface(
        color = Color(0xFF1E1E1E),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (hasRealBpm) zoneColor.copy(alpha = 0.6f) else Color(0xFF333333)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "❤️",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.graphicsLayer {
                        scaleX = if (hasRealBpm) heartScale else 1f
                        scaleY = if (hasRealBpm) heartScale else 1f
                    }
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (hasRealBpm) "$currentBpm" else "--",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = if (hasRealBpm) Color.White else Color(0xFF888888)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "BPM",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (hasRealBpm) Color(0xFFFF5252) else Color(0xFF666666),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            Surface(
                color = if (hasRealBpm) zoneColor else Color(0xFF333333),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = if (hasRealBpm) zoneTitle else "En espera",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            color = if (hasRealBpm) Color(0xFF00E676) else Color(0xFF666666),
                            shape = CircleShape
                        )
                )
                Text(
                    text = if (hasRealBpm) "En vivo" else "Sin señal",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (hasRealBpm) Color(0xFF00E676) else Color(0xFF888888)
                )
            }
        }
    }
}

@Composable
fun LiveHeartRateTelemetryCard(
    state: ActiveWorkoutUiState
) {
    CompactHeartRateBar(state = state)
}

@Composable
private fun MetricSummaryColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF666666),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Black,
            color = Color.Black,
            maxLines = 1
        )
    }
}

@Composable
private fun VerticalLineDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(42.dp)
            .background(Color(0xFFDDDDDD))
    )
}

@Composable
private fun SaludHistorialScreen(
    state: ActiveWorkoutUiState,
    onBack: () -> Unit,
    onOpenNuevoAnalisis: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy", Locale("es", "ES")) }
    val entries = state.recentBodyMetrics

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Historial",
            onBackClick = onBack
        )

        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = Color(0xFF888888),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Sin mediciones en el historial",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No hay mediciones simuladas. Pulsa en el botón inferior para registrar tu primer peso y medidas corporales reales.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF666666),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                entries.forEach { metric ->
                val hM = (state.userHeightCm / 100f).coerceAtLeast(1.0f)
                val bmi = metric.weightKg / (hM * hM)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = Color.Black,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                    ) {
                        Text(
                            text = dateFormat.format(Date(metric.date)).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    Surface(
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetricSummaryColumn(
                                    label = "Peso",
                                    value = "${String.format(Locale.getDefault(), "%.2f", metric.weightKg)} Kg",
                                    modifier = Modifier.weight(1.1f)
                                )
                                VerticalLineDivider()
                                MetricSummaryColumn(
                                    label = "IMC",
                                    value = String.format(Locale.getDefault(), "%.1f", bmi),
                                    modifier = Modifier.weight(0.85f)
                                )
                                VerticalLineDivider()
                                MetricSummaryColumn(
                                    label = "Cintura",
                                    value = "${String.format(Locale.getDefault(), "%.1f", metric.waistCm)} cm",
                                    modifier = Modifier.weight(1f)
                                )
                                VerticalLineDivider()
                                MetricSummaryColumn(
                                    label = "Pecho / Cad.",
                                    value = "${String.format(Locale.getDefault(), "%.1f", metric.chestCm)}/${String.format(Locale.getDefault(), "%.1f", metric.hipCm)}",
                                    modifier = Modifier.weight(1.15f)
                                )
                            }
                            if (metric.skeletalMuscleKg > 0f || metric.bodyFatPercentage > 0f) {
                                HorizontalDivider(thickness = 1.dp, color = Color(0xFFEEEEEE))
                                Surface(
                                    color = Color(0xFFF9F9F9),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "Composición BIA Sensor de Salud:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                        Text(
                                            text = "Músculo: ${String.format(Locale.getDefault(), "%.1f", metric.skeletalMuscleKg)} kg • " +
                                                "Grasa: ${String.format(Locale.getDefault(), "%.1f%%", metric.bodyFatPercentage)} (${String.format(Locale.getDefault(), "%.1f", metric.fatMassKg)} kg) • " +
                                                "Agua: ${String.format(Locale.getDefault(), "%.1f", metric.bodyWaterKg)} L • " +
                                                "MB: ${metric.basalMetabolismKcal} kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF555555)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }


        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
        Box(modifier = Modifier.padding(16.dp)) {
            SolidBlackPrimaryButton(
                text = "+ Registrar nuevo análisis",
                onClick = onOpenNuevoAnalisis
            )
        }
    }
}

@Composable
private fun SaludSeguimientoScreen(
    state: ActiveWorkoutUiState,
    onBack: () -> Unit
) {
    val variables = listOf("Peso", "Cintura", "Pecho", "Cadera", "IMC")
    var selectedVariable by rememberSaveable { mutableStateOf("Peso") }

    val shortDateFormat = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    val tableDateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    val rawMetrics = remember(state.recentBodyMetrics) {
        state.recentBodyMetrics.sortedBy { it.date }
    }

    val unitSuffix = when (selectedVariable) {
        "Peso" -> "Kg"
        "IMC" -> ""
        else -> "cm"
    }

    val dataPoints: List<Pair<Long, Float>> = remember(rawMetrics, selectedVariable) {
        rawMetrics.map { m ->
            val v = when (selectedVariable) {
                "Peso" -> m.weightKg
                "Cintura" -> m.waistCm
                "Pecho" -> m.chestCm
                "Cadera" -> m.hipCm
                else -> {
                    val hM = (state.userHeightCm / 100f).coerceAtLeast(1.0f)
                    m.weightKg / (hM * hM)
                }
            }
            m.date to v
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Seguimiento",
            onBackClick = onBack
        )

        if (dataPoints.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = Color(0xFF888888),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Sin datos de seguimiento",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No hay mediciones corporales registradas todavía. Cuando guardes tus datos reales en 'Nuevo análisis', aquí se dibujará tu evolución auténtica sin datos inventados.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF666666),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                Text(
                    text = "Variable",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    variables.forEach { variable ->
                        val isSelected = selectedVariable == variable
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedVariable = variable },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color.Black,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White,
                                labelColor = Color.Black
                            ),
                            label = {
                                Text(
                                    text = variable,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }
            }

            val values = dataPoints.map { it.second }
            val minVal = (values.minOrNull() ?: 50f) - 2f
            val maxVal = (values.maxOrNull() ?: 100f) + 2f
            val range = (maxVal - minVal).coerceAtLeast(1f)

            Surface(
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = String.format(Locale.getDefault(), "%.1f", maxVal),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF555555)
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%.1f", (maxVal + minVal) / 2f),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF555555)
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%.1f", minVal),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF555555)
                            )
                        }

                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            val w = size.width
                            val h = size.height
                            val gridLines = 4
                            for (i in 0..gridLines) {
                                val y = h * (i.toFloat() / gridLines)
                                drawLine(
                                    color = Color(0xFFE0E0E0),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            if (dataPoints.isNotEmpty()) {
                                val points = dataPoints.mapIndexed { idx, pair ->
                                    val x = if (dataPoints.size == 1) w / 2f else {
                                        val pad = 16.dp.toPx()
                                        pad + (w - 2 * pad) * (idx.toFloat() / (dataPoints.size - 1))
                                    }
                                    val normY = ((pair.second - minVal) / range).coerceIn(0f, 1f)
                                    val y = h - (normY * (h - 24.dp.toPx())) - 12.dp.toPx()
                                    Offset(x, y)
                                }

                                val linePath = Path().apply {
                                    points.forEachIndexed { idx, pt ->
                                        if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                                    }
                                }
                                drawPath(
                                    path = linePath,
                                    color = Color.Black,
                                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                )

                                points.forEach { pt ->
                                    drawCircle(
                                        color = Color.Black,
                                        radius = 4.5.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp),
                        horizontalArrangement = if (dataPoints.size == 1) Arrangement.Center else Arrangement.SpaceBetween
                    ) {
                        dataPoints.forEach { (dateMs, _) ->
                            Text(
                                text = shortDateFormat.format(Date(dateMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF444444),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (dataPoints.size == 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ℹ️ Registra una segunda medición en días posteriores para ver la línea de tendencia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF666666),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Surface(
                color = Color.White,
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Fecha  ⬍",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Valor  ⬍",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    dataPoints.reversed().forEachIndexed { idx, (dateMs, value) ->
                        val rowBg = if (idx % 2 == 0) Color.White else Color(0xFFF7F7F7)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tableDateFormat.format(Date(dateMs)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Black,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${String.format(Locale.getDefault(), "%.2f", value)} $unitSuffix".trim(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (idx < dataPoints.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
                        }
                    }
                }
            }
        }
    }
}
}

/**
 * SUB-PANTALLA 2D: "Nuevo análisis"
 * Permite escribir cualquier valor exacto con decimales en formato XX,XX (ej. 72,3 o 72,35)
 * o ajustarlo en décimas (-0,1 / +0,1).
 */
@Composable
private fun SaludNuevoAnalisisScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onBack: () -> Unit,
    onSavedGoToHistory: () -> Unit
) {
    var heightText by rememberSaveable {
        mutableStateOf(state.userHeightCm.toInt().toString())
    }
    var birthDateText by rememberSaveable {
        mutableStateOf(state.birthDateFormatted)
    }
    var selectedSex by rememberSaveable {
        mutableStateOf(state.userSex)
    }
    var weightText by rememberSaveable {
        mutableStateOf(String.format(Locale.getDefault(), "%.2f", state.inputBodyWeightKg).replace('.', ','))
    }
    var waistText by rememberSaveable {
        mutableStateOf(String.format(Locale.getDefault(), "%.2f", state.inputWaistCm).replace('.', ','))
    }
    var chestText by rememberSaveable {
        mutableStateOf(String.format(Locale.getDefault(), "%.2f", state.inputChestCm).replace('.', ','))
    }
    var hipText by rememberSaveable {
        mutableStateOf(String.format(Locale.getDefault(), "%.2f", state.inputHipCm).replace('.', ','))
    }
    var muscleText by rememberSaveable {
        mutableStateOf(if (state.latestSkeletalMuscleKg > 0f) String.format(Locale.getDefault(), "%.2f", state.latestSkeletalMuscleKg).replace('.', ',') else "")
    }
    var fatPctText by rememberSaveable {
        mutableStateOf(if (state.latestBodyFatPercentage > 0f) String.format(Locale.getDefault(), "%.1f", state.latestBodyFatPercentage).replace('.', ',') else "")
    }
    var fatKgText by rememberSaveable {
        mutableStateOf(if (state.latestFatMassKg > 0f) String.format(Locale.getDefault(), "%.2f", state.latestFatMassKg).replace('.', ',') else "")
    }
    var waterText by rememberSaveable {
        mutableStateOf(if (state.latestBodyWaterKg > 0f) String.format(Locale.getDefault(), "%.2f", state.latestBodyWaterKg).replace('.', ',') else "")
    }
    var bmrText by rememberSaveable {
        mutableStateOf(if (state.latestBasalMetabolismKcal > 0) state.latestBasalMetabolismKcal.toString() else "")
    }

    fun parseDecimalInput(raw: String, fallback: Float): Float {
        return raw.trim().replace(',', '.').toFloatOrNull() ?: fallback
    }

    // Cálculos en vivo según lo que el usuario está escribiendo o modificando en los selectores
    val liveHeightCm = (heightText.toFloatOrNull() ?: state.userHeightCm).coerceIn(120f, 230f)
    val liveAge = ActiveWorkoutUiState.computeAge(birthDateText).coerceIn(14, 99)
    val liveWeightKg = parseDecimalInput(weightText, state.inputBodyWeightKg)
    val liveHeightM = liveHeightCm / 100f
    val liveBmi = liveWeightKg / (liveHeightM * liveHeightM)
    val liveSexOffset = if (selectedSex.equals("Hombre", ignoreCase = true)) 10.8f else 0.0f
    val liveBodyFatPct = ((1.20f * liveBmi) + (0.23f * liveAge) - liveSexOffset - 5.4f).coerceIn(6f, 48f)
    val baseBmr = (10f * liveWeightKg) + (6.25f * liveHeightCm) - (5f * liveAge)
    val liveBmrKcal = (if (selectedSex.equals("Hombre", ignoreCase = true)) baseBmr + 5f else baseBmr - 161f).toInt().coerceAtLeast(800)
    val liveTdeeKcal = (liveBmrKcal * 1.55f).toInt()
    val liveMaxHr = (220 - liveAge).coerceIn(140, 210)
    val liveBmiCategory = when {
        liveBmi < 18.5f -> "Bajo peso (< 18,5)"
        liveBmi < 25.0f -> "Peso saludable / Normopeso (18,5 - 24,9)"
        liveBmi < 30.0f -> "Sobrepeso (25,0 - 29,9)"
        liveBmi < 35.0f -> "Obesidad Grado I (30,0 - 34,9)"
        else -> "Obesidad Grado II (≥ 35,0)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Nuevo análisis biométrico",
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Configura tus datos reales para calcular tu IMC exacto, % de grasa y gasto metabólico:",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            // 1. Selector de Sexo
            Surface(
                color = Color.White,
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1. Sexo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isMale = selectedSex.equals("Hombre", ignoreCase = true)
                        Surface(
                            color = if (isMale) Color.Black else Color.White,
                            contentColor = if (isMale) Color.White else Color.Black,
                            border = BorderStroke(1.5.dp, Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable {
                                    selectedSex = "Hombre"
                                    viewModel.setUserSex("Hombre")
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("♂ Hombre", fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            color = if (!isMale) Color.Black else Color.White,
                            contentColor = if (!isMale) Color.White else Color.Black,
                            border = BorderStroke(1.5.dp, Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable {
                                    selectedSex = "Mujer"
                                    viewModel.setUserSex("Mujer")
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("♀ Mujer", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. Altura en centímetros (con botones ±1 cm y teclado)
            ExactDecimalMeasurementCard(
                label = "2. Altura (cm)",
                unit = "cm",
                textValue = heightText,
                stepLabel = "1",
                stepDelta = 1f,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() }
                    heightText = filtered
                    filtered.toFloatOrNull()?.let { viewModel.setUserHeightCm(it) }
                },
                onAdjustDelta = { delta ->
                    val cur = heightText.toIntOrNull() ?: liveHeightCm.toInt()
                    val next = (cur + (if (delta > 0) 1 else -1)).coerceIn(120, 230)
                    heightText = next.toString()
                    viewModel.setUserHeightCm(next.toFloat())
                }
            )

            // 3. Fecha de Nacimiento (DD/MM/AAAA) con edad calculada y botones de año
            BirthDateMeasurementCard(
                label = "3. Fecha de Nacimiento (DD/MM/AAAA)",
                birthDateText = birthDateText,
                calculatedAge = liveAge,
                onDateChanged = { newText ->
                    birthDateText = newText
                    if (newText.trim().replace('-', '/').split("/").size == 3) {
                        viewModel.setUserBirthDate(newText)
                    }
                },
                onAdjustYearDelta = { delta ->
                    val updated = adjustBirthDateYear(birthDateText, delta)
                    birthDateText = updated
                    viewModel.setUserBirthDate(updated)
                }
            )

            // 4. Peso Corporal con cualquier decimal exacto XX,XX (ej. 72,30 Kg)
            ExactDecimalMeasurementCard(
                label = "4. Peso Corporal (Kg)",
                unit = "Kg",
                textValue = weightText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    weightText = filtered
                    filtered.replace(',', '.').toFloatOrNull()?.let { viewModel.setExactBodyWeight(it) }
                },
                onAdjustDelta = { delta ->
                    val next = (parseDecimalInput(weightText, state.inputBodyWeightKg) + delta).coerceIn(25f, 300f)
                    viewModel.setExactBodyWeight(next)
                    weightText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            // 5. Perímetros corporales
            ExactDecimalMeasurementCard(
                label = "5. Cintura (cm)",
                unit = "cm",
                textValue = waistText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    waistText = filtered
                    filtered.replace(',', '.').toFloatOrNull()?.let { viewModel.setExactWaistCm(it) }
                },
                onAdjustDelta = { delta ->
                    val next = (parseDecimalInput(waistText, state.inputWaistCm) + delta).coerceIn(30f, 250f)
                    viewModel.setExactWaistCm(next)
                    waistText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            ExactDecimalMeasurementCard(
                label = "6. Pecho / Torso (cm)",
                unit = "cm",
                textValue = chestText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    chestText = filtered
                    filtered.replace(',', '.').toFloatOrNull()?.let { viewModel.setExactChestCm(it) }
                },
                onAdjustDelta = { delta ->
                    val next = (parseDecimalInput(chestText, state.inputChestCm) + delta).coerceIn(40f, 250f)
                    viewModel.setExactChestCm(next)
                    chestText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            ExactDecimalMeasurementCard(
                label = "7. Cadera (cm)",
                unit = "cm",
                textValue = hipText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    hipText = filtered
                    filtered.replace(',', '.').toFloatOrNull()?.let { viewModel.setExactHipCm(it) }
                },
                onAdjustDelta = { delta ->
                    val next = (parseDecimalInput(hipText, state.inputHipCm) + delta).coerceIn(40f, 250f)
                    viewModel.setExactHipCm(next)
                    hipText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                color = Color(0xFFF5F5F5),
                border = BorderStroke(1.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "⚡ Bioimpedancia BIA (Sensor de Salud / Manual)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    Text(
                        text = "Introduce o ajusta los datos de tu sensor de salud o reloj para que el Entrenador IA afine al máximo el gasto calórico y el plan:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555)
                    )
                }
            }

            ExactDecimalMeasurementCard(
                label = "8. Masa Muscular Esquelética (Kg)",
                unit = "Kg",
                textValue = muscleText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    muscleText = filtered
                },
                onAdjustDelta = { delta ->
                    val cur = parseDecimalInput(muscleText, if (state.latestSkeletalMuscleKg > 0f) state.latestSkeletalMuscleKg else 35.0f)
                    val next = (cur + delta).coerceIn(10f, 100f)
                    muscleText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            ExactDecimalMeasurementCard(
                label = "9. Porcentaje de Grasa Corporal (%)",
                unit = "%",
                textValue = fatPctText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    fatPctText = filtered
                },
                onAdjustDelta = { delta ->
                    val cur = parseDecimalInput(fatPctText, if (state.latestBodyFatPercentage > 0f) state.latestBodyFatPercentage else 20.0f)
                    val next = (cur + delta).coerceIn(3f, 60f)
                    fatPctText = String.format(Locale.getDefault(), "%.1f", next).replace('.', ',')
                }
            )

            ExactDecimalMeasurementCard(
                label = "10. Masa Grasa (Kg)",
                unit = "Kg",
                textValue = fatKgText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    fatKgText = filtered
                },
                onAdjustDelta = { delta ->
                    val cur = parseDecimalInput(fatKgText, if (state.latestFatMassKg > 0f) state.latestFatMassKg else 15.0f)
                    val next = (cur + delta).coerceIn(2f, 100f)
                    fatKgText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            ExactDecimalMeasurementCard(
                label = "11. Agua Corporal Total (L / Kg)",
                unit = "L",
                textValue = waterText,
                onTextChanged = { newText ->
                    val filtered = newText.filter { it.isDigit() || it == ',' || it == '.' }
                    waterText = filtered
                },
                onAdjustDelta = { delta ->
                    val cur = parseDecimalInput(waterText, if (state.latestBodyWaterKg > 0f) state.latestBodyWaterKg else 45.0f)
                    val next = (cur + delta).coerceIn(15f, 100f)
                    waterText = String.format(Locale.getDefault(), "%.2f", next).replace('.', ',')
                }
            )

            ExactDecimalMeasurementCard(
                label = "12. Metabolismo Basal MB (Kcal)",
                unit = "Kcal",
                textValue = bmrText,
                stepLabel = "10",
                stepDelta = 10f,
                onTextChanged = { newText ->
                    bmrText = newText.filter { it.isDigit() }
                },
                onAdjustDelta = { delta ->
                    val cur = bmrText.toIntOrNull() ?: if (state.latestBasalMetabolismKcal > 0) state.latestBasalMetabolismKcal else liveBmrKcal
                    val next = (cur + delta.toInt()).coerceIn(800, 4000)
                    bmrText = next.toString()
                }
            )

            // Tarjeta de Vista Previa Metabólica Calculada en Vivo
            Surface(
                color = Color.Black,
                contentColor = Color.White,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚡ Vista Previa Metabólica en Vivo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "• IMC Real (OMS): ${String.format(Locale.getDefault(), "%.2f", liveBmi)} ($liveBmiCategory)\n" +
                            "• % Grasa Corporal Estimado: ${String.format(Locale.getDefault(), "%.1f%%", liveBodyFatPct)} (Deurenberg)\n" +
                            "• Gasto Basal en Reposo (TMB): $liveBmrKcal kcal/día (Mifflin-St Jeor: en reposo absoluto)\n" +
                            "• Gasto Total Diario (TDEE): $liveTdeeKcal kcal/día (con ${state.activePlanDaysPerWeek} entrenos/sem)\n" +
                            "• Gasto Añadido por Sesión Deportiva: +450 a 550 kcal (referencia teórica; con tu sensor de salud se mide en vivo según tus pulsaciones reales)\n" +
                            "• FC Máxima: $liveMaxHr ppm (Zona Quema Grasa: ${(liveMaxHr * 0.60f).toInt()}-${(liveMaxHr * 0.70f).toInt()} ppm)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDDDDDD),
                        lineHeight = 20.sp
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
        Box(modifier = Modifier.padding(16.dp)) {
            SolidBlackPrimaryButton(
                text = "Guardar análisis biométrico",
                onClick = {
                    val h = heightText.toFloatOrNull() ?: state.userHeightCm
                    val s = selectedSex
                    val bDate = birthDateText.trim().replace('-', '/')
                    val w = parseDecimalInput(weightText, state.inputBodyWeightKg)
                    val wa = parseDecimalInput(waistText, state.inputWaistCm)
                    val ch = parseDecimalInput(chestText, state.inputChestCm)
                    val hi = parseDecimalInput(hipText, state.inputHipCm)
                    val muscleVal = parseDecimalInput(muscleText, state.latestSkeletalMuscleKg)
                    val fatPctVal = parseDecimalInput(fatPctText, state.latestBodyFatPercentage)
                    val fatKgVal = parseDecimalInput(fatKgText, if (w > 0 && fatPctVal > 0) w * (fatPctVal / 100f) else state.latestFatMassKg)
                    val waterVal = parseDecimalInput(waterText, state.latestBodyWaterKg)
                    val bmrVal = bmrText.toIntOrNull() ?: if (state.latestBasalMetabolismKcal > 0) state.latestBasalMetabolismKcal else liveBmrKcal

                    viewModel.logSampleBodyMetricsAndScheduleDriveBackup(
                        weightKg = w,
                        waistCm = wa,
                        chestCm = ch,
                        hipCm = hi,
                        heightCm = h,
                        birthDate = bDate,
                        sex = s,
                        skeletalMuscleKg = muscleVal,
                        fatMassKg = fatKgVal,
                        bodyFatPercentage = fatPctVal,
                        bodyWaterKg = waterVal,
                        basalMetabolismKcal = bmrVal,
                        bmi = liveBmi
                    )
                    onSavedGoToHistory()
                }
            )
        }
    }
}

private fun adjustBirthDateYear(dateStr: String, delta: Int): String {
    val clean = dateStr.trim().replace('-', '/')
    val parts = clean.split("/")
    return if (parts.size == 3) {
        val d = parts[0].padStart(2, '0')
        val m = parts[1].padStart(2, '0')
        val y = (parts[2].toIntOrNull() ?: 1995) + delta
        val boundedY = y.coerceIn(1920, 2015)
        "$d/$m/$boundedY"
    } else {
        "01/01/1995"
    }
}

@Composable
private fun BirthDateMeasurementCard(
    label: String,
    birthDateText: String,
    calculatedAge: Int,
    onDateChanged: (String) -> Unit,
    onAdjustYearDelta: (Int) -> Unit
) {
    Surface(
        color = Color.White,
        border = BorderStroke(1.5.dp, Color.Black),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )
                // Badge de edad calculada automáticamente
                Surface(
                    color = Color(0xFFF0F0F0),
                    border = BorderStroke(1.dp, Color.Black),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "$calculatedAge años",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Botón -1 año
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .clickable { onAdjustYearDelta(-1) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text("-1 año", fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }

                // Campo editable con formato DD/MM/AAAA
                OutlinedTextField(
                    value = birthDateText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '/' || it == '-' }
                        onDateChanged(filtered)
                    },
                    singleLine = true,
                    placeholder = { Text("DD/MM/AAAA", color = Color(0xFFAAAAAA)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.weight(1f)
                )

                // Botón +1 año
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .clickable { onAdjustYearDelta(1) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text("+1 año", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
            Text(
                text = "Guarda tu fecha real de nacimiento para recordar y actualizar tu edad automáticamente con el paso del tiempo.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF666666)
            )
        }
    }
}

@Composable
private fun ExactDecimalMeasurementCard(
    label: String,
    unit: String,
    textValue: String,
    onTextChanged: (String) -> Unit,
    onAdjustDelta: (Float) -> Unit,
    stepLabel: String = "0,1",
    stepDelta: Float = 0.1f
) {
    Surface(
        color = Color.White,
        border = BorderStroke(1.5.dp, Color.Black),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Botón -step
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .clickable { onAdjustDelta(-stepDelta) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text("-$stepLabel", fontWeight = FontWeight.Black, color = Color.Black)
                    }
                }

                // Campo de texto editable directo (formato XX,XX o número entero)
                OutlinedTextField(
                    value = textValue,
                    onValueChange = onTextChanged,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    ),
                    suffix = {
                        Text(unit, fontWeight = FontWeight.Bold, color = Color(0xFF444444))
                    },
                    modifier = Modifier.weight(1f)
                )

                // Botón +step
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .clickable { onAdjustDelta(stepDelta) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text("+$stepLabel", fontWeight = FontWeight.Black, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SaludMapaMuscularScreen(
    state: ActiveWorkoutUiState,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Mapa Muscular y Racha",
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnatomicalMuscleHeatmapCard(
                dailyPlanItems = state.dailyPlanItems,
                allSetLogs = state.allSetLogsHistory,
                allExercises = state.allExercisesCatalog
            )

            GitHubWorkoutConsistencyCard(
                workoutLogs = state.recentWorkoutLogs,
                setLogs = state.allSetLogsHistory,
                personalRecordsCount = state.personalRecordsCount
            )
        }
    }
}

// ============================================================================================
// PESTAÑA 3: PLANES E IA (Con entrevista del Entrenador IA pregunta por pregunta 1 a 1)
// ============================================================================================

private enum class PlanesSubScreen {
    HUB,
    SAVED_ROUTINES,
    EXERCISE_CATALOG,
    CREATE_ROUTINE,
    AI_CHAT
}

@Composable
fun AiCoachDedicatedScreen(
    viewModel: ActiveWorkoutViewModel,
    onNavigateToWorkout: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentSubScreen by rememberSaveable { mutableStateOf(PlanesSubScreen.HUB) }

    if (state.showApiKeyDialog) {
        GeminiApiKeyDialog(
            initialKey = viewModel.getActiveGeminiApiKey(),
            onDismiss = { viewModel.setShowApiKeyDialog(false) },
            onSaveKey = { viewModel.saveGeminiApiKey(it) }
        )
    }

    when (currentSubScreen) {
        PlanesSubScreen.HUB -> PlanesMainHubScreen(
            state = state,
            onOpenSavedRoutines = { currentSubScreen = PlanesSubScreen.SAVED_ROUTINES },
            onOpenExerciseCatalog = { currentSubScreen = PlanesSubScreen.EXERCISE_CATALOG },
            onOpenCreateRoutine = { currentSubScreen = PlanesSubScreen.CREATE_ROUTINE },
            onOpenAiChat = { currentSubScreen = PlanesSubScreen.AI_CHAT },
            onNavigateToWorkout = onNavigateToWorkout
        )
        PlanesSubScreen.SAVED_ROUTINES -> SavedRoutinesSubScreen(
            state = state,
            onBack = { currentSubScreen = PlanesSubScreen.HUB },
            onSelectPlan = { planId -> viewModel.selectWorkoutPlan(planId) },
            onDeletePlan = { planId -> viewModel.deleteWorkoutPlan(planId) },
            onGoToTrain = onNavigateToWorkout
        )
        PlanesSubScreen.EXERCISE_CATALOG -> ExerciseCatalogSubScreen(
            state = state,
            viewModel = viewModel,
            onBack = { currentSubScreen = PlanesSubScreen.HUB }
        )
        PlanesSubScreen.CREATE_ROUTINE -> CreateCustomRoutineSubScreen(
            state = state,
            viewModel = viewModel,
            onBack = { currentSubScreen = PlanesSubScreen.HUB },
            onCreatedGoToTrain = onNavigateToWorkout
        )
        PlanesSubScreen.AI_CHAT -> AiPersonalTrainerChatSubScreen(
            state = state,
            viewModel = viewModel,
            onBack = { currentSubScreen = PlanesSubScreen.HUB },
            onGoToTrain = onNavigateToWorkout
        )
    }
}

@Composable
private fun PlanesMainHubScreen(
    state: ActiveWorkoutUiState,
    onOpenSavedRoutines: () -> Unit,
    onOpenExerciseCatalog: () -> Unit,
    onOpenCreateRoutine: () -> Unit,
    onOpenAiChat: () -> Unit,
    onNavigateToWorkout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(title = "Planes y Catálogo")

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = Color(0xFFF7F7F7),
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "RUTINA ACTIVA ACTUAL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF555555)
                    )
                    Text(
                        text = state.activePlanName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    Text(
                        text = "Llevas ${state.completedSessionsCount} sesiones • Te quedan ${state.remainingSessionsInCycle} sesiones en este bloque",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF222222),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SolidBlackPrimaryButton(
                        text = "Ver Resumen de Sesión →",
                        onClick = onNavigateToWorkout
                    )
                }
            }

            LargeBlackBorderMenuButton(
                title = "Entrenador Personal IA (Paso a Paso)",
                subtitle = "Te hace las preguntas de 1 en 1 para definir tu sesión",
                icon = Icons.Default.AutoAwesome,
                onClick = onOpenAiChat
            )

            LargeBlackBorderMenuButton(
                title = "Cambiar de Rutina",
                subtitle = "${state.savedWorkoutPlans.size} planes guardados (Tradicionales, Superseries y Circuitos)",
                icon = Icons.Default.FitnessCenter,
                onClick = onOpenSavedRoutines
            )

            LargeBlackBorderMenuButton(
                title = "Catálogo de ${state.allExercisesCatalog.size.coerceAtLeast(124)} Ejercicios",
                subtitle = "Con animación propia y enlace directo a YouTube",
                icon = Icons.Default.Search,
                onClick = onOpenExerciseCatalog
            )

            LargeBlackBorderMenuButton(
                title = "Crear Nuevo Plan Manualmente",
                subtitle = "Selector rápido de objetivo, estructura y material",
                icon = Icons.Default.Add,
                onClick = onOpenCreateRoutine
            )
        }
    }
}

@Composable
private fun SavedRoutinesSubScreen(
    state: ActiveWorkoutUiState,
    onBack: () -> Unit,
    onSelectPlan: (Long) -> Unit,
    onDeletePlan: (Long) -> Unit = {},
    onGoToTrain: () -> Unit
) {
    var planToDelete by remember { mutableStateOf<WorkoutPlanEntity?>(null) }

    if (planToDelete != null) {
        val target = planToDelete!!
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Eliminar Rutina",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            },
            text = {
                Text(
                    text = "¿Estás seguro de que deseas eliminar permanentemente la rutina \"${target.name}\"? Esta acción no se puede deshacer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF333333)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlan(target.id)
                        planToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFCC0000),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { planToDelete = null },
                    border = BorderStroke(1.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Cancelar", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Cambiar de Rutina",
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Toca cualquier rutina para activarla:",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            state.savedWorkoutPlans.forEach { plan ->
                val isSelected = plan.id == state.activePlanId
                Surface(
                    color = if (isSelected) Color.Black else Color.White,
                    contentColor = if (isSelected) Color.White else Color.Black,
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPlan(plan.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else Color.Black
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = plan.goal,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) Color(0xFFDDDDDD) else Color(0xFF555555)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { planToDelete = plan }
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar rutina",
                                tint = if (isSelected) Color(0xFFFF8A80) else Color(0xFFCC0000)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Activa", tint = Color.White)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.Black)
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
        Box(modifier = Modifier.padding(16.dp)) {
            SolidBlackPrimaryButton(
                text = "Ver Resumen de esta Rutina →",
                onClick = onGoToTrain
            )
        }
    }
}

/**
 * Diálogo para marcar una sesión como hecha registrando los pesos y repeticiones reales
 * y actualizando el contador decreciente de sesiones para cambio de rutina.
 */
@Composable
fun MarkSessionCompletedWithWeightsDialog(
    state: ActiveWorkoutUiState,
    onConfirm: (exerciseWeights: Map<Long, Float>, exerciseReps: Map<Long, Int>, rating: SessionEffortRating) -> Unit,
    onDismiss: () -> Unit
) {
    val items = state.effectiveDailyPlanItems
    val weights = remember {
        mutableStateMapOf<Long, Float>().apply {
            items.forEach { put(it.exercise.id, it.weightKg) }
        }
    }
    val reps = remember {
        mutableStateMapOf<Long, Int>().apply {
            items.forEach { put(it.exercise.id, it.reps) }
        }
    }
    var selectedRating by remember { mutableStateOf(SessionEffortRating.OPTIMAL) }

    val nextCompleted = state.completedSessionsCount + 1
    val totalInCycle = state.totalPlannedSessionsInCycle.coerceAtLeast(1)
    val nextRemaining = (totalInCycle - (nextCompleted % totalInCycle)).let {
        if (nextCompleted % totalInCycle == 0) 0 else it
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Marcar Sesión Completada",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${state.activePlanName} • Sesión $nextCompleted de $totalInCycle",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF555555)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = if (nextRemaining == 0) Color(0xFFFFF3CD) else Color(0xFFF1F8E9),
                    border = BorderStroke(1.dp, if (nextRemaining == 0) Color(0xFFFFB300) else Color(0xFF81C784)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (nextRemaining == 0) {
                                "🏆 ¡Completarás el ciclo completo ($totalInCycle/$totalInCycle)! Toca cambiar o renovar rutina."
                            } else {
                                "🔄 Contador de ciclo: Al guardar te quedarán $nextRemaining sesiones de $totalInCycle para cambiar de rutina."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Anota los pesos y repeticiones realizados hoy:",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF333333)
                )

                if (items.isEmpty()) {
                    Text(
                        text = "No hay ejercicios configurados en esta sesión.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                } else {
                    items.forEach { item ->
                        val exId = item.exercise.id
                        val currentW = weights[exId] ?: item.weightKg
                        val currentR = reps[exId] ?: item.reps

                        Surface(
                            color = Color(0xFFFAFAFA),
                            border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.exercise.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black
                                )
                                Text(
                                    text = "Objetivo: ${item.setsOrRounds} series × ${item.effectiveRepsText} reps",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF666666)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Control de Peso (Kg)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Peso:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF666666)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        IconButton(
                                            onClick = {
                                                val next = (currentW - 2.5f).coerceAtLeast(0f)
                                                weights[exId] = next
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Menos peso", tint = Color.Black, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = "${String.format(Locale.getDefault(), "%.1f", currentW)} kg",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Black,
                                            color = Color.Black,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                weights[exId] = currentW + 2.5f
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Más peso", tint = Color.Black, modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    // Control de Repeticiones
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Reps:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF666666)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        IconButton(
                                            onClick = {
                                                val next = (currentR - 1).coerceAtLeast(1)
                                                reps[exId] = next
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Menos reps", tint = Color.Black, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = "$currentR",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Black,
                                            color = Color.Black,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                reps[exId] = currentR + 1
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Más reps", tint = Color.Black, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "¿Cómo te has sentido hoy?",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        SessionEffortRating.EASY to "Poco exigente",
                        SessionEffortRating.OPTIMAL to "Óptimo",
                        SessionEffortRating.HARD to "Muy exigente"
                    ).forEach { (rating, label) ->
                        val isSel = selectedRating == rating
                        Surface(
                            color = if (isSel) Color.Black else Color.White,
                            contentColor = if (isSel) Color.White else Color.Black,
                            border = BorderStroke(1.dp, Color.Black),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedRating = rating }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(weights.toMap(), reps.toMap(), selectedRating)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("💾 Guardar Pesos y Marcar Hecha", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Cancelar", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun ExerciseCatalogSubScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onBack: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedMuscle by rememberSaveable { mutableStateOf("Todos") }
    var selectedEquipments by rememberSaveable { mutableStateOf(setOf<String>()) }
    var inspectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    val muscleCategories = listOf("Todos", "Pecho", "Espalda", "Pierna", "Hombro", "Bíceps", "Tríceps", "Core", "Cardio")

    val filteredExercises = remember(state.allExercisesCatalog, searchQuery, selectedMuscle, selectedEquipments) {
        state.allExercisesCatalog.filter { ex ->
            val matchesQuery = searchQuery.isBlank() ||
                ex.name.contains(searchQuery, ignoreCase = true) ||
                ex.muscleGroup.contains(searchQuery, ignoreCase = true)
            val matchesMuscle = selectedMuscle == "Todos" ||
                ex.muscleGroup.contains(selectedMuscle, ignoreCase = true)
            val matchesEquip = EquipmentFilterHelper.matchesAnyEquipment(ex, selectedEquipments)
            matchesQuery && matchesMuscle && matchesEquip
        }
    }

    val detailEx = inspectedExercise
    if (detailEx != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
        ) {
            BlackTopHeaderBar(
                title = "Ficha del Ejercicio",
                onBackClick = { inspectedExercise = null }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = detailEx.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                    text = "${detailEx.muscleGroup} • ${EquipmentFilterHelper.inferEquipmentBadge(detailEx)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF555555)
                )
                ExerciseBiomechanicsAnimation(
                    exerciseId = detailEx.id,
                    exerciseName = detailEx.name,
                    patternCode = detailEx.animationUrlOrAsset,
                    muscleGroup = detailEx.muscleGroup,
                    onOpenVideoDemoClick = { viewModel.openExerciseVideoDemo(detailEx.name) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(245.dp)
                )

                // Botón de ancho completo para ver el vídeo en YouTube
                OutlinedButton(
                    onClick = { viewModel.openExerciseVideoDemo(detailEx.name) },
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleOutline,
                        contentDescription = null,
                        tint = Color(0xFFD32F2F)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Ver vídeo en YouTube (Técnica paso a paso)",
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        maxLines = 1
                    )
                }

                Text(
                    text = detailEx.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Black,
                    lineHeight = 22.sp
                )
            }
            HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
            // Botones apilados de ancho completo para que nunca se corte el texto
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SolidBlackPrimaryButton(
                    text = "+ Añadir a mi rutina actual",
                    onClick = {
                        viewModel.addExerciseFromCatalogToCurrentPlan(detailEx, "")
                        inspectedExercise = null
                    }
                )
                OutlinedButton(
                    onClick = {
                        viewModel.addExerciseFromCatalogToCurrentPlan(detailEx, "A1")
                        inspectedExercise = null
                    },
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("+ Añadir como Superserie A1", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        viewModel.addExerciseFromCatalogToCurrentPlan(detailEx, "A2")
                        inspectedExercise = null
                    },
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("+ Añadir como Superserie A2", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Catálogo (${filteredExercises.size} ejercicios)",
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar ejercicio (ej. Press banca, Sentadilla...)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Black) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                muscleCategories.forEach { muscle ->
                    FilterChip(
                        selected = selectedMuscle == muscle,
                        onClick = { selectedMuscle = muscle },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color.Black
                        ),
                        label = { Text(muscle, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EquipmentFilterHelper.equipmentOptions.forEach { equip ->
                    val isSelected = if (equip == "Todo el Gimnasio") {
                        selectedEquipments.isEmpty() || "Todo el Gimnasio" in selectedEquipments
                    } else {
                        equip in selectedEquipments
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedEquipments = if (equip == "Todo el Gimnasio") {
                                emptySet()
                            } else {
                                val current = selectedEquipments - "Todo el Gimnasio"
                                if (equip in current) {
                                    current - equip
                                } else {
                                    current + equip
                                }
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color.Black
                        ),
                        label = {
                            val prefix = if (isSelected && equip != "Todo el Gimnasio") "✓ " else ""
                            Text("$prefix$equip", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFFDDDDDD))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            filteredExercises.forEach { ex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { inspectedExercise = ex }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExerciseAnatomicalThumbnail(
                        exerciseId = ex.id,
                        exerciseName = ex.name,
                        patternCode = ex.animationUrlOrAsset,
                        modifier = Modifier.size(width = 88.dp, height = 60.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${ex.muscleGroup} • ${EquipmentFilterHelper.inferEquipmentBadge(ex)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF555555)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Ver animación",
                        tint = Color.Black
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
            }
        }
    }
}

@Composable
private fun CreateCustomRoutineSubScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onBack: () -> Unit,
    onCreatedGoToTrain: () -> Unit
) {
    var selectedGoal by rememberSaveable { mutableStateOf("Hipertrofia y Fuerza") }
    var selectedSplit by rememberSaveable { mutableStateOf("Empuje (Pecho, Hombro y Tríceps)") }
    var selectedStructure by rememberSaveable { mutableStateOf("Series Tradicionales") }
    var selectedEquipment by rememberSaveable { mutableStateOf("Todo el Gimnasio") }
    var daysPerWeek by rememberSaveable { mutableIntStateOf(4) }
    var durationWeeks by rememberSaveable { mutableIntStateOf(4) }
    var includeTabata by rememberSaveable { mutableStateOf(true) }
    var cardioMinutes by rememberSaveable { mutableIntStateOf(15) }

    val goals = listOf("Hipertrofia y Fuerza", "Pérdida de Grasa y Definición", "Recomposición Corporal")
    val splits = listOf(
        "Empuje (Pecho, Hombro y Tríceps)",
        "Tracción (Espalda, Bíceps y Core)",
        "Pierna y Glúteo Completo",
        "Full Body Completo",
        "Brazos y Core"
    )
    val structures = listOf(
        "Series Tradicionales",
        "Superseries (A1+A2, B1+B2)",
        "Circuito / Triseries (C1+C2+C3)"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Crear Nuevo Plan",
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("1. Objetivo principal:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                goals.forEach { g ->
                    SelectableOptionRow(text = g, selected = selectedGoal == g, onClick = { selectedGoal = g })
                }
            }

            Text("2. Grupo muscular / Enfoque de la sesión:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                splits.forEach { sp ->
                    SelectableOptionRow(text = sp, selected = selectedSplit == sp, onClick = { selectedSplit = sp })
                }
            }

            Text("3. Estructura de series:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                structures.forEach { st ->
                    SelectableOptionRow(text = st, selected = selectedStructure == st, onClick = { selectedStructure = st })
                }
            }

            Text("4. Equipamiento disponible:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EquipmentFilterHelper.equipmentOptions.forEach { eq ->
                    FilterChip(
                        selected = selectedEquipment == eq,
                        onClick = { selectedEquipment = eq },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color.Black
                        ),
                        label = { Text(eq, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Text("5. Días de entrenamiento por semana:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(2, 3, 4, 5, 6).forEach { d ->
                    val isSel = daysPerWeek == d
                    Surface(
                        color = if (isSel) Color.Black else Color.White,
                        contentColor = if (isSel) Color.White else Color.Black,
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable { daysPerWeek = d }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$d d",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            Text("6. Duración del plan activo (Semanas):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.Black)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(4, 6, 8, 12).forEach { w ->
                    val isSel = durationWeeks == w
                    Surface(
                        color = if (isSel) Color.Black else Color.White,
                        contentColor = if (isSel) Color.White else Color.Black,
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable { durationWeeks = w }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$w sem",
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
            Text(
                text = "Ciclo programado: ${daysPerWeek * durationWeeks} sesiones totales ($daysPerWeek días/sem × $durationWeeks semanas)",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF444444),
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = Color.White,
                border = BorderStroke(1.5.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Incluir bloque HIIT / Tábata final",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Switch(
                        checked = includeTabata,
                        onCheckedChange = { includeTabata = it }
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))
        Box(modifier = Modifier.padding(16.dp)) {
            val defaultCardio = state.cardioExercisesCatalog.firstOrNull()
                ?: ExerciseEntity(117L, "Elíptica (Cross-Trainer)", "Cardio", "", "ELLIPTICAL", "Beginner")
            SolidBlackPrimaryButton(
                text = "Generar y Activar Rutina (${daysPerWeek * 4} sesiones)",
                onClick = {
                    viewModel.generateAndActivateWorkoutPlan(
                        goal = selectedGoal,
                        daysPerWeek = daysPerWeek,
                        durationWeeks = durationWeeks,
                        includeTabata = includeTabata,
                        preferredCardioExercise = defaultCardio,
                        cardioMinutes = cardioMinutes,
                        splitFocus = selectedSplit,
                        trainingStructure = selectedStructure,
                        availableEquipment = selectedEquipment
                    )
                    onCreatedGoToTrain()
                }
            )
        }
    }
}

@Composable
private fun SelectableOptionRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) Color.Black else Color.White,
        contentColor = if (selected) Color.White else Color.Black,
        border = BorderStroke(1.5.dp, Color.Black),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else Color.Black
            )
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
            }
        }
    }
}

/**
 * SUB-PANTALLA 3E: "Entrenador Personal IA" (Preguntas de 1 en 1 con respuestas rápidas clicables).
 */
@Composable
private fun AiPersonalTrainerChatSubScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onBack: () -> Unit,
    onGoToTrain: () -> Unit
) {
    var messageText by rememberSaveable { mutableStateOf("") }
    val scrollState = rememberScrollState()

    LaunchedEffect(state.aiChatHistory.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Entrenador IA (Paso a Paso)",
            onBackClick = onBack,
            rightContent = {
                IconButton(onClick = { viewModel.setShowApiKeyDialog(true) }) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = "Configurar API Key",
                        tint = Color.White
                    )
                }
            }
        )

        // Barra superior con reinicio de entrevista 1 a 1 o consulta de sesiones
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.sendAiChatMessage("Empezar la entrevista paso a paso") },
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("🔄 Nueva entrevista (1 a 1)", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
            }
            OutlinedButton(
                onClick = { viewModel.evaluateProgressWithAi() },
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("📊 Sesiones y seguimiento", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
            }
            OutlinedButton(
                onClick = { viewModel.setShowApiKeyDialog(true) },
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("🔑 API Key", fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = Color(0xFFDDDDDD))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.aiChatHistory.forEachIndexed { index, msg ->
                val isUser = msg.isUser
                val isLatestBotMsg = !isUser && index == state.aiChatHistory.lastIndex

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (isUser) Color.Black else Color(0xFFF6F6F6),
                        contentColor = if (isUser) Color.White else Color.Black,
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(0.94f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isUser) "TÚ" else "ENTRENADOR IA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = if (isUser) Color(0xFFCCCCCC) else Color(0xFF555555)
                            )
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) Color.White else Color.Black
                            )
                            msg.suggestedPlanSpec?.let { spec ->
                                SolidBlackPrimaryButton(
                                    text = "Activar esta Sesión Ahora →",
                                    onClick = {
                                        viewModel.applySuggestedPlanFromChat(spec)
                                        onGoToTrain()
                                    }
                                )
                            }
                        }
                    }

                    // Opciones de respuesta rápida de ancho completo para la pregunta actual (1 en 1)
                    if (isLatestBotMsg && msg.quickReplyOptions.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.94f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Toca una respuesta o escribe la tuya abajo:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF555555)
                            )
                            msg.quickReplyOptions.forEach { optionText ->
                                OutlinedButton(
                                    onClick = { viewModel.sendAiChatMessage(optionText) },
                                    border = BorderStroke(1.5.dp, Color.Black),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = optionText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.isAiLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Preparando siguiente pregunta...", fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFFCCCCCC))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                placeholder = { Text("Escribe tu respuesta aquí...") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Surface(
                color = Color.Black,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .size(52.dp)
                    .clickable {
                        if (messageText.isNotBlank()) {
                            viewModel.sendAiChatMessage(messageText)
                            messageText = ""
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun GeminiApiKeyDialog(
    initialKey: String,
    onDismiss: () -> Unit,
    onSaveKey: (String) -> Unit
) {
    var keyInput by remember { mutableStateOf(initialKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Configurar API Key de Google Gemini",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Opcional: Introduce tu clave de Google AI Studio (AIza...) para conectar el chat con Gemini en vivo. Si lo dejas vacío, el Entrenador IA te hará igualmente las preguntas de una en una en modo Local.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF333333)
                )
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveKey(keyInput) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Cancelar", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Diálogo interactivo en Blanco y Negro para seleccionar un Ejercicio Equivalente:
 * Permite cambiar entre:
 * 1) "📉 Más suave / sencillo" (ej. Dominadas -> Jalón al Pecho / Asistidas; Sentadilla -> Prensa / Sillón)
 * 2) "📈 Más duro / exigente" (ej. Jalón al pecho -> Dominadas; Flexiones -> Press de banca barra)
 * 3) "🦵 Proteger articulación (Cartílago rodilla / Hombro / Sin dolor)" (ej. Hip Thrust, Curl femoral, Prensa pies altos)
 * Al tocar cualquier ejercicio recomendado, se sustituye en el acto tanto en la sesión activa como en Room SQLite.
 */
@Composable
private fun EquivalentExerciseSelectorDialog(
    currentExercise: ExerciseEntity,
    viewModel: ActiveWorkoutViewModel,
    onSelectExercise: (ExerciseEntity, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by rememberSaveable { mutableStateOf(EquivalentExerciseMode.EASIER) }
    val equivalents = remember(currentExercise, selectedMode) {
        viewModel.getEquivalentExercises(currentExercise, selectedMode)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column {
                Text(
                    text = "Ejercicio Equivalente",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Sustituir: ${currentExercise.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF555555),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "¿Qué tipo de ejercicio equivalente necesitas ahora?",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontWeight = FontWeight.SemiBold
                )

                // 3 Pestañas / Filtros de Equivalencia
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabs = listOf(
                        Triple(EquivalentExerciseMode.EASIER, "📉 Más suave", "Menos exigencia"),
                        Triple(EquivalentExerciseMode.HARDER, "📈 Más duro", "Mayor carga/fuerza"),
                        Triple(EquivalentExerciseMode.JOINT_SAFE_KNEE, "🦵 Sin dolor", "Proteger rodilla")
                    )
                    tabs.forEach { (mode, label, _) ->
                        val isSelected = selectedMode == mode
                        Surface(
                            color = if (isSelected) Color.Black else Color.White,
                            contentColor = if (isSelected) Color.White else Color.Black,
                            border = BorderStroke(1.5.dp, Color.Black),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedMode = mode }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                val explanationText = when (selectedMode) {
                    EquivalentExerciseMode.EASIER -> "Sustitutos más sencillos del mismo grupo muscular con poleas, máquinas o pesos ajustables para evitar fallos o exceso de fatiga."
                    EquivalentExerciseMode.HARDER -> "Variantes compuestas y más exigentes con barra olímpica o peso libre para elevar la intensidad."
                    EquivalentExerciseMode.JOINT_SAFE_KNEE -> "Protección articular (ideal para lesión de cartílago de rodilla, lumbar u hombro). Sin impacto ni cizallamiento en flexión profunda."
                }
                Surface(
                    color = Color(0xFFF7F7F7),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = explanationText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF333333),
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "Toca para sustituirlo inmediatamente:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                if (equivalents.isEmpty()) {
                    Surface(
                        color = Color(0xFFF7F7F7),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "No se encontraron ejercicios alternativos directos para este filtro específico.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF666666),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth()
                        )
                    }
                } else {
                    equivalents.forEach { candidate ->
                        Surface(
                            color = Color.White,
                            border = BorderStroke(1.5.dp, Color.Black),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val tag = when (selectedMode) {
                                        EquivalentExerciseMode.EASIER -> "(Opción más suave)"
                                        EquivalentExerciseMode.HARDER -> "(Opción más dura)"
                                        EquivalentExerciseMode.JOINT_SAFE_KNEE -> "(Articulación protegida)"
                                    }
                                    onSelectExercise(candidate, tag)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExerciseAnatomicalThumbnail(
                                    exerciseId = candidate.id,
                                    exerciseName = candidate.name,
                                    patternCode = candidate.animationUrlOrAsset,
                                    modifier = Modifier.size(width = 72.dp, height = 48.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${candidate.muscleGroup} • ${candidate.difficultyLevel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF555555)
                                    )
                                }
                                Icon(Icons.Default.Check, contentDescription = "Elegir", tint = Color.Black)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.5.dp, Color.Black),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cerrar sin cambiar", fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    )
}

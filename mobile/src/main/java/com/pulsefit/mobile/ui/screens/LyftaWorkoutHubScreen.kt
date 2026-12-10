package com.pulsefit.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import com.pulsefit.core.data.local.entity.RoutineExerciseWithDetails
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import com.pulsefit.mobile.service.ExternalAudioApp
import com.pulsefit.mobile.ui.theme.LyftaColors
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutUiState
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import com.pulsefit.mobile.ui.viewmodel.getPlanShortDayLabel
import java.util.Locale

/**
 * Pantalla Principal "Entrenar" inspirada en Lyfta:
 * Limpia, directa al grano, sin scroll innecesario ni cajas redundantes.
 * - Cabecera compacta con pulso del reloj (Wear OS), acceso rápido a Spotify/iVoox y Hub Web.
 * - Banner de reanudación si hay una sesión en curso.
 * - Progreso del mesociclo (18 sesiones con ticks verdes expandibles).
 * - Selector rápido de programa (Full Body, Superseries, Circuito, TRX o Hub Web).
 * - Tarjetas limpias por día listas para arrancar con 1 toque ("Iniciar Entrenamiento").
 */
@Composable
fun LyftaWorkoutHubScreen(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onStartWorkout: () -> Unit,
    onResumeWorkout: () -> Unit,
    onNavigateToAiCoach: () -> Unit
) {
    var showAudioDialog by rememberSaveable { mutableStateOf(false) }
    var showTabataDialog by rememberSaveable { mutableStateOf(false) }
    var showHubSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showCycleChecklist by rememberSaveable { mutableStateOf(false) }
    var hubUrlInput by rememberSaveable { mutableStateOf(viewModel.getWebHubUrl()) }
    var previewPlanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var previewPlanTitle by rememberSaveable { mutableStateOf("") }
    var previewExercises by remember { mutableStateOf<List<RoutineExerciseWithDetails>>(emptyList()) }

    LaunchedEffect(previewPlanId) {
        val pid = previewPlanId
        previewExercises = if (pid != null) viewModel.loadPlanPreviewExercises(pid) else emptyList()
    }

    // Agrupar todas las rutinas por prefijo de programa para cambiar entre ellas fácilmente
    val programGroups = remember(state.savedWorkoutPlans) {
        val grouped = linkedMapOf<String, MutableList<WorkoutPlanEntity>>()
        state.savedWorkoutPlans.forEach { plan ->
            val groupName = when {
                plan.name.contains(" • ") -> plan.name.substringBefore(" • ").trim()
                plan.name.contains("Superseries", ignoreCase = true) -> "Superseries (A1+A2)"
                plan.name.contains("Circuito", ignoreCase = true) -> "Circuito Metabólico"
                else -> "Otras Rutinas"
            }
            grouped.getOrPut(groupName) { mutableListOf() }.add(plan)
        }
        grouped
    }

    val activeProgramName = remember(state.activePlanName) {
        when {
            state.activePlanName.contains(" • ") -> state.activePlanName.substringBefore(" • ").trim()
            state.activePlanName.contains("Superseries", ignoreCase = true) -> "Superseries (A1+A2)"
            state.activePlanName.contains("Circuito", ignoreCase = true) -> "Circuito Metabólico"
            else -> programGroups.keys.firstOrNull() ?: "Rutina Full Body"
        }
    }

    var selectedProgramGroup by remember(activeProgramName) { mutableStateOf(activeProgramName) }
    val visiblePlans = programGroups[selectedProgramGroup] ?: state.activeProgramSplitDays.ifEmpty { state.savedWorkoutPlans }

    val optionalPlan = visiblePlans.find {
        it.id == 13L || it.name.contains("Día 4", ignoreCase = true) ||
            it.name.contains("Opcional", ignoreCase = true)
    }
    val corePlans = visiblePlans.filter { it.id != optionalPlan?.id }.ifEmpty { visiblePlans }
    val totalSessions = state.totalPlannedSessionsInCycle.coerceAtLeast(18)
    val completedCount = state.completedSessionsCount.coerceAtMost(totalSessions)
    val progressFraction = (completedCount.toFloat() / totalSessions.toFloat()).coerceIn(0f, 1f)

    if (previewPlanId != null) {
        val pid = previewPlanId!!
        LyftaPlanPreviewDialog(
            title = previewPlanTitle,
            exercises = previewExercises,
            onDismiss = { previewPlanId = null },
            onStartWorkout = {
                previewPlanId = null
                viewModel.selectPlanAndStartWorkout(pid)
                onStartWorkout()
            }
        )
    }

    if (showAudioDialog) {
        LyftaAudioControlDialog(
            state = state,
            viewModel = viewModel,
            onDismiss = { showAudioDialog = false }
        )
    }

    if (showHubSettingsDialog) {
        LyftaWebHubDialog(
            initialUrl = hubUrlInput,
            onUrlChange = { hubUrlInput = it },
            onSync = {
                viewModel.setWebHubUrl(hubUrlInput)
                showHubSettingsDialog = false
                viewModel.syncWithWebHub()
            },
            onDismiss = { showHubSettingsDialog = false }
        )
    }

    if (showTabataDialog) {
        StandaloneTabataConfigDialog(
            initialWorkSec = state.tabataWorkSec,
            initialRestSec = state.tabataRestSec,
            initialRounds = state.totalTabataCycles,
            isMusicEnabled = state.isTabataMusicEnabled,
            onToggleMusic = { viewModel.toggleTabataMusic() },
            onDismiss = { showTabataDialog = false },
            onStart = { work, rest, rounds ->
                showTabataDialog = false
                viewModel.startCustomTabata(work, rest, rounds)
                onStartWorkout()
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LyftaColors.BgDark)
    ) {
        // Cabecera limpia estilo Lyfta
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Entrenar",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = "Sesión ${completedCount + 1} de $totalSessions • Mesociclo activo",
                    style = MaterialTheme.typography.labelSmall,
                    color = LyftaColors.TextSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pill del Reloj Wear OS (BPM en vivo)
                Surface(
                    color = if (state.watchHeartRateBpm != null) LyftaColors.RedSoft else LyftaColors.CardElevated,
                    border = BorderStroke(1.dp, if (state.watchHeartRateBpm != null) LyftaColors.Red else LyftaColors.BorderSubtle),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable { viewModel.forceSyncWithWatch() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Reloj BPM",
                            tint = if (state.watchHeartRateBpm != null) LyftaColors.Red else LyftaColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = state.watchHeartRateBpm?.let { "$it" } ?: "Reloj",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary
                        )
                    }
                }

                // Girar pantalla manualmente (giroscopio desactivado)
                val orientationController = LocalManualOrientationController.current
                Surface(
                    color = if (orientationController.isLandscape) LyftaColors.BlueSoft else LyftaColors.CardElevated,
                    border = BorderStroke(1.dp, if (orientationController.isLandscape) LyftaColors.Blue else LyftaColors.BorderSubtle),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable { orientationController.toggleOrientation() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ScreenRotation,
                            contentDescription = if (orientationController.isLandscape) "Volver a vertical" else "Girar a horizontal",
                            tint = if (orientationController.isLandscape) LyftaColors.Blue else LyftaColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Acceso rápido Spotify / iVoox
                Surface(
                    color = LyftaColors.CardElevated,
                    border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable { showAudioDialog = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Spotify / iVoox",
                            tint = LyftaColors.SpotifyGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Sincronizar Hub Web
                Surface(
                    color = LyftaColors.CardElevated,
                    border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable {
                            hubUrlInput = viewModel.getWebHubUrl()
                            showHubSettingsDialog = true
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sincronizar Hub Web",
                            tint = LyftaColors.Blue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Feedback de última acción (ej. sincronización o sesión guardada)
            state.lastActionFeedback?.let { fb ->
                item {
                    Surface(
                        color = LyftaColors.BlueSoft,
                        border = BorderStroke(1.dp, LyftaColors.Blue.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = fb,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = LyftaColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearLastActionFeedback() },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = LyftaColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Banner destacado si hay un entrenamiento en curso
            if (state.isWorkoutSessionActive) {
                item {
                    val mins = state.sessionElapsedSeconds / 60
                    val secs = state.sessionElapsedSeconds % 60
                    Surface(
                        color = LyftaColors.GreenSoft,
                        border = BorderStroke(1.5.dp, LyftaColors.Green),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResumeWorkout() }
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
                                    text = "ENTRENAMIENTO EN CURSO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = LyftaColors.Green
                                )
                                Text(
                                    text = state.activePlanName.substringAfter(" • "),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LyftaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "⏱️ ${String.format(Locale.getDefault(), "%02d:%02d", mins, secs)} • ${state.completedSessionSets}/${state.totalSessionSets} series • ${state.totalSessionVolumeKg.toInt()} kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LyftaColors.TextSecondary
                                )
                            }
                            Surface(
                                color = LyftaColors.Green,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Volver →",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Tarjeta compacta de Progreso del Mesociclo (18 sesiones expandible con ticks verdes ✓)
            item {
                Surface(
                    color = LyftaColors.CardDark,
                    border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCycleChecklist = !showCycleChecklist },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Progreso del Plan ($completedCount/$totalSessions sesiones)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LyftaColors.TextPrimary
                                )
                                Text(
                                    text = if (completedCount >= totalSessions) "¡Ciclo completado! Hora de renovar rutina" else "Toca para ver las $totalSessions sesiones con ticks verdes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LyftaColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (showCycleChecklist) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Expandir sesiones",
                                tint = LyftaColors.TextSecondary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = LyftaColors.Green,
                            trackColor = LyftaColors.InputDark
                        )

                        AnimatedVisibility(visible = showCycleChecklist) {
                            Column(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (sessionIndex in 1..totalSessions) {
                                    val planIdx = (sessionIndex - 1) % corePlans.size
                                    val sessionPlan = corePlans[planIdx]
                                    val isDone = sessionIndex <= completedCount
                                    val isNext = sessionIndex == completedCount + 1
                                    val weekNum = ((sessionIndex - 1) / corePlans.size.coerceAtLeast(1)) + 1
                                    val (_, focus) = getPlanShortDayLabel(sessionPlan, planIdx)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isDone -> LyftaColors.GreenSoft
                                                    isNext -> LyftaColors.BlueSoft
                                                    else -> LyftaColors.CardElevated
                                                }
                                            )
                                            .clickable {
                                                viewModel.selectPlanAndStartWorkout(sessionPlan.id)
                                                onStartWorkout()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isDone -> LyftaColors.Green
                                                            isNext -> LyftaColors.Blue
                                                            else -> LyftaColors.InputDark
                                                        }
                                                    )
                                            ) {
                                                if (isDone) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Hecha",
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = "$sessionIndex",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "S$weekNum • $focus",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LyftaColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = when {
                                                isDone -> "✓ Hecha"
                                                isNext -> "▶ HOY"
                                                else -> "Pendiente"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isDone -> LyftaColors.Green
                                                isNext -> LyftaColors.Blue
                                                else -> LyftaColors.TextMuted
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selector horizontal de Programas (Full Body, Superseries A1+A2, Circuito, TRX, Hub Web...)
            if (programGroups.size > 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MIS RUTINAS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = LyftaColors.TextMuted,
                            letterSpacing = 1.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            programGroups.keys.forEach { groupName ->
                                val isSelected = groupName == selectedProgramGroup
                                Surface(
                                    color = if (isSelected) LyftaColors.Blue else LyftaColors.CardElevated,
                                    border = BorderStroke(1.dp, if (isSelected) LyftaColors.Blue else LyftaColors.BorderSubtle),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.clickable { selectedProgramGroup = groupName }
                                ) {
                                    Text(
                                        text = groupName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else LyftaColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tarjetas limpias estilo Lyfta para cada día del programa seleccionado
            val hasActiveInCore = corePlans.any { it.id == state.activePlanId }
            itemsIndexed(corePlans) { idx, plan ->
                val isRecommendedNext = if (hasActiveInCore) {
                    plan.id == state.activePlanId
                } else {
                    (completedCount % corePlans.size.coerceAtLeast(1)) == idx
                }
                val displayTitle = plan.name.substringAfter(" • ").ifBlank { plan.name }
                val isSupersetPlan = plan.name.contains("Superserie", ignoreCase = true) ||
                    plan.name.contains("Circuito", ignoreCase = true) ||
                    plan.goal.contains("Sin descanso", ignoreCase = true)

                LyftaRoutineCard(
                    title = displayTitle,
                    subtitle = plan.goal,
                    badgeText = when {
                        isRecommendedNext -> "SIGUIENTE"
                        isSupersetPlan -> "SUPERSERIES"
                        else -> "DÍA ${idx + 1}"
                    },
                    badgeColor = when {
                        isRecommendedNext -> LyftaColors.Blue
                        isSupersetPlan -> LyftaColors.Amber
                        else -> LyftaColors.TextMuted
                    },
                    isHighlighted = isRecommendedNext,
                    onPreviewClick = {
                        previewPlanTitle = displayTitle
                        previewPlanId = plan.id
                    },
                    onStartClick = {
                        viewModel.selectPlanAndStartWorkout(plan.id)
                        onStartWorkout()
                    }
                )
            }

            // Tarjeta Día 4 Opcional (claramente separada para poder saltarla sin alterar el plan)
            if (optionalPlan != null) {
                item {
                    val optTitle = optionalPlan.name.substringAfter(" • ").ifBlank { optionalPlan.name }
                    LyftaRoutineCard(
                        title = optTitle,
                        subtitle = optionalPlan.goal,
                        badgeText = "OPCIONAL • FINDE",
                        badgeColor = LyftaColors.Amber,
                        isHighlighted = false,
                        accentBorderColor = LyftaColors.Amber.copy(alpha = 0.5f),
                        onPreviewClick = {
                            previewPlanTitle = optTitle
                            previewPlanId = optionalPlan.id
                        },
                        onStartClick = {
                            viewModel.selectPlanAndStartWorkout(optionalPlan.id)
                            onStartWorkout()
                        }
                    )
                }
            }

            // Accesos rápidos compactos (Tábata HIIT + Coach IA)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = LyftaColors.CardDark,
                        border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showTabataDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LyftaColors.RedSoft)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Tábata",
                                    tint = LyftaColors.Red,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Tábata / HIIT",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = LyftaColors.TextPrimary
                                )
                                Text(
                                    text = "Intervalos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LyftaColors.TextSecondary
                                )
                            }
                        }
                    }

                    Surface(
                        color = LyftaColors.CardDark,
                        border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToAiCoach() }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LyftaColors.PurpleSoft)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Coach IA",
                                    tint = LyftaColors.Purple,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Coach IA",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = LyftaColors.TextPrimary
                                )
                                Text(
                                    text = "Crear / Dudas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LyftaColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LyftaRoutineCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    isHighlighted: Boolean,
    accentBorderColor: Color? = null,
    onPreviewClick: () -> Unit,
    onStartClick: () -> Unit
) {
    Surface(
        color = LyftaColors.CardDark,
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = accentBorderColor ?: if (isHighlighted) LyftaColors.Blue else LyftaColors.BorderSubtle
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPreviewClick() }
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
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LyftaColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPreviewClick,
                    border = BorderStroke(1.dp, LyftaColors.BorderBright),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Ojear ejercicios",
                        tint = LyftaColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Ver",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = LyftaColors.TextPrimary
                    )
                }

                Button(
                    onClick = onStartClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isHighlighted) LyftaColors.Blue else LyftaColors.CardElevated,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Iniciar Entrenamiento",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Vista previa de solo lectura de los ejercicios de un día: permite ojear toda la sesión
 * SIN iniciar cronómetro, SIN crear registro y SIN abrir la app del reloj.
 */
@Composable
private fun LyftaPlanPreviewDialog(
    title: String,
    exercises: List<RoutineExerciseWithDetails>,
    onDismiss: () -> Unit,
    onStartWorkout: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LyftaColors.CardDark,
        titleContentColor = LyftaColors.TextPrimary,
        textContentColor = LyftaColors.TextSecondary,
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = "Vista previa • No inicia sesión ni reloj",
                    style = MaterialTheme.typography.labelSmall,
                    color = LyftaColors.Green
                )
            }
        },
        text = {
            if (exercises.isEmpty()) {
                Text(
                    text = "Cargando ejercicios...",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextMuted
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(exercises) { idx, detail ->
                        val ex = detail.exercise
                        val r = detail.routineExercise
                        val isCardio = r.modality == "CARDIO" || (ex?.id in ActiveWorkoutViewModel.CARDIO_EXERCISE_IDS)
                        val metaLabel = if (isCardio) {
                            val mins = (r.durationSec / 60).takeIf { it > 0 } ?: if (ex?.id == 127L) 5 else 15
                            "$mins min continuos"
                        } else {
                            "${r.sets} × ${r.targetRepsDisplay.ifBlank { "${r.reps}" }}"
                        }
                        Surface(
                            color = LyftaColors.CardElevated,
                            border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = if (r.supersetGroup.isNotBlank()) LyftaColors.AmberSoft else LyftaColors.BlueSoft,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = r.supersetGroup.ifBlank { "${idx + 1}" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = if (r.supersetGroup.isNotBlank()) LyftaColors.Gold else LyftaColors.Blue,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex?.name ?: "Ejercicio #${r.exerciseId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = LyftaColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = metaLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LyftaColors.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onStartWorkout,
                colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Iniciar ahora", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = LyftaColors.TextMuted)
            }
        }
    )
}

/**
 * Diálogo limpio de Música y Podcasts (Spotify e iVoox) reutilizable desde cualquier pantalla.
 */
@Composable
fun LyftaAudioControlDialog(
    state: ActiveWorkoutUiState,
    viewModel: ActiveWorkoutViewModel,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LyftaColors.CardDark,
        titleContentColor = LyftaColors.TextPrimary,
        textContentColor = LyftaColors.TextSecondary,
        title = {
            Text(
                text = "🎧 Spotify e iVoox",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LyftaColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Audio Ducking activo: el volumen baja suavemente durante las alertas de descanso y vuelve a subir solo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.launchExternalAudioApp(ExternalAudioApp.SPOTIFY) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LyftaColors.SpotifyGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Spotify", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.launchExternalAudioApp(ExternalAudioApp.IVOOX) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LyftaColors.IvooxOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("iVoox", fontWeight = FontWeight.Bold)
                    }
                }
                HorizontalDivider(color = LyftaColors.BorderSubtle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.mediaPrevious() },
                        border = BorderStroke(1.dp, LyftaColors.BorderBright),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("⏮", color = LyftaColors.TextPrimary, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.mediaPlayPause() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LyftaColors.Blue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Text("⏯ Play/Pausa", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { viewModel.mediaNext() },
                        border = BorderStroke(1.dp, LyftaColors.BorderBright),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("⏭", color = LyftaColors.TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                if (state.activeAudioSourceLabel.isNotBlank()) {
                    Text(
                        text = state.activeAudioSourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = LyftaColors.TextMuted
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = LyftaColors.Blue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Diálogo de Configuración y Sincronización con Hub Web Personal (Opcional).
 */
@Composable
fun LyftaWebHubDialog(
    initialUrl: String,
    onUrlChange: (String) -> Unit,
    onSync: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LyftaColors.CardDark,
        titleContentColor = LyftaColors.TextPrimary,
        textContentColor = LyftaColors.TextSecondary,
        title = {
            Text(
                text = "🌐 Hub Web Personal (Opcional)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LyftaColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sincroniza tus rutinas y superseries desde un servidor Hub Web personal (opcional):",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary
                )
                OutlinedTextField(
                    value = initialUrl,
                    onValueChange = onUrlChange,
                    label = { Text("URL del Servidor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSync,
                colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue)
            ) {
                Text("Sincronizar ahora", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = LyftaColors.TextSecondary)
            }
        }
    )
}

/**
 * Modal de Animación Anatómica 3D + Técnica + Enlace directo a YouTube (estilo Lyfta Exercise Guide).
 */
@Composable
fun LyftaExerciseAnimationDialog(
    exercise: ExerciseEntity,
    onOpenYouTube: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LyftaColors.CardDark,
        titleContentColor = LyftaColors.TextPrimary,
        textContentColor = LyftaColors.TextSecondary,
        title = {
            Column {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = exercise.muscleGroup,
                    style = MaterialTheme.typography.labelSmall,
                    color = LyftaColors.Blue
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    ExerciseBiomechanicsAnimation(
                        exerciseId = exercise.id,
                        exerciseName = exercise.name,
                        patternCode = exercise.animationUrlOrAsset,
                        muscleGroup = exercise.muscleGroup,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (exercise.description.isNotBlank()) {
                    Text(
                        text = exercise.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = LyftaColors.TextSecondary
                    )
                }

                Button(
                    onClick = onOpenYouTube,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LyftaColors.YouTubeRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ver técnica en YouTube", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = LyftaColors.Blue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

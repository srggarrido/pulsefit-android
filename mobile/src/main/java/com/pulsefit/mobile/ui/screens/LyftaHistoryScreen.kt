package com.pulsefit.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsefit.mobile.ui.theme.LyftaColors
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pestaña 2: Historial y Récords Personales (PR) con estética oscura moderna estilo Lyfta.
 */
@Composable
fun LyftaHistoryScreen(
    viewModel: ActiveWorkoutViewModel,
    onStartWorkout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = LyftaColors.CardDark,
            title = {
                Text(
                    text = "Reiniciar ciclo al Día 1",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "¿Quieres reiniciar tu mesociclo para volver a empezar desde el Día 1? Puedes conservar tus marcas anteriores o empezar de cero.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetToDayOne(clearLogs = true)
                    }
                ) {
                    Text("Borrar historial y empezar de cero", color = LyftaColors.Red, fontWeight = FontWeight.Bold)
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
                        Text("Solo Día 1 (Conservar)", color = LyftaColors.Blue, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("Cancelar", color = LyftaColors.TextMuted)
                    }
                }
            }
        )
    }

    val totalVolumeAllTime = remember(state.allSetLogsHistory) {
        state.allSetLogsHistory.sumOf {
            (it.weightKg * it.repsCompleted * ActiveWorkoutViewModel.volumeMultiplierForExercise(it.exerciseId)).toDouble()
        }.toLong()
    }
    val totalMinutesAllTime = remember(state.recentWorkoutLogs) {
        state.recentWorkoutLogs.sumOf { (it.totalDuration / 60).coerceAtLeast(1) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LyftaColors.BgDark)
    ) {
        // Cabecera
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Historial",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = "Registro de sesiones y récords personales",
                    style = MaterialTheme.typography.labelSmall,
                    color = LyftaColors.TextSecondary
                )
            }

            Surface(
                color = LyftaColors.CardElevated,
                border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.clickable { showResetDialog = true }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reiniciar Día 1",
                        tint = LyftaColors.Blue,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Día 1",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LyftaColors.TextPrimary
                    )
                }
            }
        }

        // Tarjeta de Resumen Global (estilo Lyfta)
        Surface(
            color = LyftaColors.CardDark,
            border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.recentWorkoutLogs.size}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.TextPrimary
                    )
                    Text("Sesiones", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${totalMinutesAllTime}m",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.Blue
                    )
                    Text("Tiempo", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val volLabel = if (totalVolumeAllTime >= 1000) {
                        String.format(Locale.getDefault(), "%.1ft", totalVolumeAllTime / 1000.0)
                    } else {
                        "${totalVolumeAllTime}kg"
                    }
                    Text(
                        text = volLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.Green
                    )
                    Text("Volumen", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selector de pestañas (Sesiones vs Récords PR)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (selectedTab == 0) LyftaColors.Blue else LyftaColors.CardElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { selectedTab = 0 }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                ) {
                    Text(
                        text = "Sesiones (${state.recentWorkoutLogs.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedTab == 0) Color.White else LyftaColors.TextSecondary
                    )
                }
            }

            Surface(
                color = if (selectedTab == 1) LyftaColors.Blue else LyftaColors.CardElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { selectedTab = 1 }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                ) {
                    Text(
                        text = "🏆 Récords (PR)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedTab == 1) Color.White else LyftaColors.TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedTab == 0) {
            if (state.recentWorkoutLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = LyftaColors.TextMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Aún no hay sesiones registradas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary
                        )
                        Text(
                            text = "Cuando completes tu primer entrenamiento, aquí verás tu volumen levantado, marcas por ejercicio y duración.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LyftaColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onStartWorkout,
                            colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Ir a Entrenar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val dateFormat = remember { SimpleDateFormat("EEE, d MMM yyyy • HH:mm", Locale("es", "ES")) }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.recentWorkoutLogs, key = { it.id }) { log ->
                        val planName = state.savedWorkoutPlans.find { it.id == log.planId }?.name
                            ?.substringAfter(" • ") ?: "Sesión Registrada"
                        val mins = (log.totalDuration / 60).coerceAtLeast(1)
                        val setsForLog = state.allSetLogsHistory.filter { it.workoutLogId == log.id }
                        val logVol = setsForLog.sumOf {
                            (it.weightKg * it.repsCompleted * ActiveWorkoutViewModel.volumeMultiplierForExercise(it.exerciseId)).toDouble()
                        }.toInt()

                        Surface(
                            color = LyftaColors.CardDark,
                            border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                            shape = RoundedCornerShape(14.dp),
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
                                        fontWeight = FontWeight.Bold,
                                        color = LyftaColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = LyftaColors.GreenSoft,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "✓ Hecha",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = LyftaColors.Green,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = dateFormat.format(Date(log.date)).replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LyftaColors.TextMuted
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⏱️ ${mins}m", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LyftaColors.TextSecondary)
                                    if (logVol > 0) {
                                        Text("🏋️ $logVol kg", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LyftaColors.Blue)
                                    }
                                    val hr = log.avgHeartRate
                                    if (hr != null && hr > 0) {
                                        Text("❤️ $hr bpm", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LyftaColors.Red)
                                    }
                                }

                                if (setsForLog.isNotEmpty()) {
                                    HorizontalDivider(color = LyftaColors.BorderSubtle)
                                    val groupedByEx = setsForLog.groupBy { it.exerciseId }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        groupedByEx.entries.take(6).forEach { (exId, exSets) ->
                                            val exName = state.allExercisesCatalog.find { it.id == exId }?.name ?: "Ejercicio"
                                            val bestSet = exSets.maxByOrNull { it.weightKg * it.repsCompleted }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${exSets.size}× $exName",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = LyftaColors.TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (bestSet != null && bestSet.weightKg > 0f) {
                                                    val wStr = if (bestSet.weightKg % 1f == 0f) bestSet.weightKg.toInt().toString() else bestSet.weightKg.toString()
                                                    Text(
                                                        text = "Mejor: ${wStr}kg × ${bestSet.repsCompleted}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = LyftaColors.TextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        } else {
            // Pestaña de Récords Personales (PR)
            val prsByExercise = remember(state.allSetLogsHistory, state.allExercisesCatalog) {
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
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = LyftaColors.Gold,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Sin récords todavía",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary
                        )
                        Text(
                            text = "A medida que anotes kilos y repeticiones en tus series, aquí aparecerán automáticamente tus mejores marcas (PR).",
                            style = MaterialTheme.typography.bodySmall,
                            color = LyftaColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(prsByExercise) { (name, maxWeight, reps) ->
                        val wStr = if (maxWeight % 1f == 0f) maxWeight.toInt().toString() else maxWeight.toString()
                        Surface(
                            color = LyftaColors.CardDark,
                            border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                            shape = RoundedCornerShape(12.dp),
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
                                        color = LyftaColors.TextPrimary
                                    )
                                    Text(
                                        text = "Mejor serie: $reps repeticiones",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LyftaColors.TextMuted
                                    )
                                }
                                Surface(
                                    color = LyftaColors.AmberSoft,
                                    border = BorderStroke(1.dp, LyftaColors.Gold.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "🏆 $wStr kg",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Black,
                                        color = LyftaColors.Gold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

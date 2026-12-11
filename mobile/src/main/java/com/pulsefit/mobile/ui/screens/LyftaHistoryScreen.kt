package com.pulsefit.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsefit.core.data.local.entity.SetLogEntity
import com.pulsefit.core.data.local.entity.WorkoutLogEntity
import com.pulsefit.mobile.ui.theme.LyftaColors
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class HistoryScope(val label: String) {
    CYCLE("Este ciclo"),
    MONTH("Este mes"),
    ALL("Total")
}

private data class SessionPeriodGroup(
    val key: String,
    val headerTitle: String,
    val logs: List<WorkoutLogEntity>,
    val totalVolumeKg: Long
)

private data class ChartPoint(
    val dateLabel: String,
    val value: Float,
    val valueLabel: String,
    val subtitle: String = ""
)

private fun formatDurationHm(totalSeconds: Long): String {
    val totalMins = (totalSeconds / 60L).coerceAtLeast(1L)
    return if (totalMins >= 60L) {
        val h = totalMins / 60L
        val m = totalMins % 60L
        if (m == 0L) "${h}h" else "${h}h ${m}m"
    } else {
        "${totalMins}m"
    }
}

private fun formatVolumeCompact(volumeKg: Long): String {
    return if (volumeKg >= 1000L) {
        String.format(Locale.getDefault(), "%.1ft", volumeKg / 1000.0)
    } else {
        "${volumeKg}kg"
    }
}

private fun formatWeightClean(w: Float): String {
    return if (w % 1f == 0f) w.toInt().toString() else String.format(Locale.getDefault(), "%.1f", w)
}

/**
 * Pestaña 2: Historial, Gráficas de Evolución (kg/volumen) y Récords Personales (PR).
 * - Selector superior: «Este ciclo» / «Este mes» / «Total».
 * - Tiempo formateado en `Xh Ym` a partir de 60 minutos.
 * - Última sesión desplegada por defecto; anteriores compactas en 1 línea desplegables al tocar,
 *   agrupadas por Mes y Semana.
 * - Gráficas nativas de evolución de Volumen por Sesión y Peso Máximo (kg) por Ejercicio.
 */
@Composable
fun LyftaHistoryScreen(
    viewModel: ActiveWorkoutViewModel,
    onStartWorkout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedScope by rememberSaveable { mutableStateOf(HistoryScope.CYCLE) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Sesiones, 1 = Gráficas, 2 = Récords
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var logPendingDelete by remember { mutableStateOf<WorkoutLogEntity?>(null) }

    logPendingDelete?.let { pendingLog ->
        val delDate = remember(pendingLog.id) {
            SimpleDateFormat("EEE, d MMM yyyy • HH:mm", Locale("es", "ES")).format(Date(pendingLog.date))
        }
        AlertDialog(
            onDismissRequest = { logPendingDelete = null },
            containerColor = LyftaColors.CardDark,
            title = {
                Text(
                    text = "¿Eliminar esta sesión?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "Se eliminará permanentemente del historial ($delDate • ${formatDurationHm(pendingLog.totalDuration)}) y de las gráficas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idToDel = pendingLog.id
                        logPendingDelete = null
                        viewModel.deleteWorkoutLog(idToDel)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Red)
                ) {
                    Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { logPendingDelete = null }) {
                    Text("Cancelar", color = LyftaColors.TextMuted)
                }
            }
        )
    }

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

    // Mapa rápido workoutLogId -> sets y catálogo de nombres
    val setsByLogId = remember(state.allSetLogsHistory) {
        state.allSetLogsHistory.groupBy { it.workoutLogId }
    }
    val exerciseNameMap = remember(state.allExercisesCatalog) {
        state.allExercisesCatalog.associate { it.id to it.name }
    }

    fun volumeForLog(logId: Long): Long {
        val sets = setsByLogId[logId].orEmpty()
        return sets.sumOf {
            val name = exerciseNameMap[it.exerciseId].orEmpty()
            (it.weightKg * it.repsCompleted * ActiveWorkoutViewModel.volumeMultiplierForExercise(it.exerciseId, name)).toDouble()
        }.toLong()
    }

    // Filtrado por alcance: Este ciclo / Este mes / Total
    val scopedLogs = remember(state.recentWorkoutLogs, selectedScope, state.totalPlannedSessionsInCycle, state.completedSessionsCount) {
        val sortedDesc = state.recentWorkoutLogs.sortedByDescending { it.date }
        when (selectedScope) {
            HistoryScope.ALL -> sortedDesc
            HistoryScope.MONTH -> {
                val nowCal = Calendar.getInstance()
                val curYear = nowCal.get(Calendar.YEAR)
                val curMonth = nowCal.get(Calendar.MONTH)
                val cal = Calendar.getInstance()
                sortedDesc.filter { log ->
                    cal.timeInMillis = log.date
                    cal.get(Calendar.YEAR) == curYear && cal.get(Calendar.MONTH) == curMonth
                }
            }
            HistoryScope.CYCLE -> {
                val cycleCap = state.totalPlannedSessionsInCycle.coerceAtLeast(18)
                sortedDesc.take(cycleCap)
            }
        }
    }

    val scopedLogIds = remember(scopedLogs) { scopedLogs.map { it.id }.toSet() }
    val scopedSetLogs = remember(state.allSetLogsHistory, scopedLogIds) {
        state.allSetLogsHistory.filter { it.workoutLogId in scopedLogIds }
    }

    val totalDurationSecScope = remember(scopedLogs) {
        scopedLogs.sumOf { it.totalDuration.coerceAtLeast(60L) }
    }
    val totalVolumeScope = remember(scopedSetLogs, exerciseNameMap) {
        scopedSetLogs.sumOf {
            val name = exerciseNameMap[it.exerciseId].orEmpty()
            (it.weightKg * it.repsCompleted * ActiveWorkoutViewModel.volumeMultiplierForExercise(it.exerciseId, name)).toDouble()
        }.toLong()
    }

    // Estado de tarjetas desplegadas: SOLO la última sesión desplegada por defecto
    var expandedLogIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val latestLogId = scopedLogs.firstOrNull()?.id
    LaunchedEffect(latestLogId, selectedScope) {
        expandedLogIds = if (latestLogId != null) setOf(latestLogId) else emptySet()
    }

    // Agrupación por Mes y Semana manteniendo orden descendente
    val groupedByMonthWeek = remember(scopedLogs, setsByLogId, exerciseNameMap) {
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
        val cal = Calendar.getInstance(Locale("es", "ES")).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        val orderedMap = linkedMapOf<String, MutableList<WorkoutLogEntity>>()
        val titleMap = mutableMapOf<String, String>()

        scopedLogs.forEach { log ->
            cal.timeInMillis = log.date
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val week = cal.get(Calendar.WEEK_OF_YEAR)
            val key = "$year-$month-$week"
            if (!titleMap.containsKey(key)) {
                val monthName = monthFormat.format(Date(log.date)).replaceFirstChar { it.uppercase() }
                titleMap[key] = "$monthName • Semana $week"
            }
            orderedMap.getOrPut(key) { mutableListOf() }.add(log)
        }

        orderedMap.map { (key, logs) ->
            val groupVol = logs.sumOf { volumeForLog(it.id) }
            SessionPeriodGroup(
                key = key,
                headerTitle = titleMap[key].orEmpty(),
                logs = logs,
                totalVolumeKg = groupVol
            )
        }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    text = "Sesiones, evolución y récords personales",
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

        // Selector de periodo: Este ciclo | Este mes | Total
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HistoryScope.entries.forEach { scope ->
                val isSelected = selectedScope == scope
                Surface(
                    color = if (isSelected) LyftaColors.BlueSoft else LyftaColors.CardDark,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) LyftaColors.Blue else LyftaColors.BorderSubtle
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedScope = scope }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 7.dp)
                    ) {
                        Text(
                            text = scope.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) LyftaColors.Blue else LyftaColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tarjeta de Resumen Global (filtrada por el alcance seleccionado)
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
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${scopedLogs.size}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.TextPrimary
                    )
                    Text("Sesiones", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (scopedLogs.isEmpty()) "0m" else formatDurationHm(totalDurationSecScope),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.Blue
                    )
                    Text("Tiempo", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatVolumeCompact(totalVolumeScope),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = LyftaColors.Green
                    )
                    Text("Volumen", style = MaterialTheme.typography.labelSmall, color = LyftaColors.TextMuted)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Selector de 3 subpestañas: Sesiones | Gráficas | Récords
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tabs = listOf("Sesiones (${scopedLogs.size})", "📊 Gráficas", "🏆 Récords")
            tabs.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Surface(
                    color = if (active) LyftaColors.Blue else LyftaColors.CardElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = idx }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 9.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else LyftaColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                // ===================== SUBPESTAÑA 1: SESIONES AGRUPADAS Y DESPLEGABLES =====================
                if (scopedLogs.isEmpty()) {
                    HistoryEmptyState(
                        title = if (state.recentWorkoutLogs.isEmpty()) "Aún no hay sesiones registradas" else "Sin sesiones en «${selectedScope.label}»",
                        subtitle = if (state.recentWorkoutLogs.isEmpty()) {
                            "Cuando completes tu primer entrenamiento, aquí verás tu volumen levantado, marcas por ejercicio y duración."
                        } else {
                            "Prueba a cambiar el filtro superior a «Total» para ver todo tu historial."
                        },
                        showTrainButton = state.recentWorkoutLogs.isEmpty(),
                        onStartWorkout = onStartWorkout,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    val fullDateFormat = remember { SimpleDateFormat("EEE, d MMM yyyy • HH:mm", Locale("es", "ES")) }
                    val shortDateFormat = remember { SimpleDateFormat("d MMM", Locale("es", "ES")) }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        groupedByMonthWeek.forEach { group ->
                            item(key = "hdr_${group.key}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.headerTitle.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = LyftaColors.TextMuted,
                                        letterSpacing = 0.6.sp
                                    )
                                    Text(
                                        text = "${group.logs.size} ${if (group.logs.size == 1) "sesión" else "sesiones"} • ${formatVolumeCompact(group.totalVolumeKg)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = LyftaColors.Green
                                    )
                                }
                            }

                            items(group.logs, key = { it.id }) { log ->
                                val rawPlanName = state.savedWorkoutPlans.find { it.id == log.planId }?.name
                                    ?.substringAfter(" • ") ?: "Sesión Registrada"
                                val shortDayLabel = Regex("Día\\s*\\d+|Sesión\\s*\\d+", RegexOption.IGNORE_CASE)
                                    .find(rawPlanName)?.value ?: rawPlanName.substringBefore(":").trim()
                                val durText = formatDurationHm(log.totalDuration)
                                val setsForLog = setsByLogId[log.id].orEmpty()
                                val logVol = volumeForLog(log.id)
                                val isExpanded = log.id in expandedLogIds
                                val isLatest = log.id == latestLogId

                                Surface(
                                    color = LyftaColors.CardDark,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLatest && isExpanded) LyftaColors.Blue.copy(alpha = 0.55f) else LyftaColors.BorderSubtle
                                    ),
                                    shape = RoundedCornerShape(13.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedLogIds = if (isExpanded) {
                                                expandedLogIds - log.id
                                            } else {
                                                expandedLogIds + log.id
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
                                        if (!isExpanded) {
                                            // Vista compacta de 1 línea: eliminar a la izquierda del todo (lejos de la flecha), fecha, día, duración, volumen + chevron
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Eliminar sesión",
                                                    tint = LyftaColors.Red.copy(alpha = 0.8f),
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clickable { logPendingDelete = log }
                                                )
                                                Text(
                                                    text = shortDateFormat.format(Date(log.date)),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LyftaColors.TextMuted
                                                )
                                                Text(
                                                    text = shortDayLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LyftaColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "⏱️ $durText",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = LyftaColors.TextSecondary
                                                )
                                                if (logVol > 0L) {
                                                    Text(
                                                        text = formatVolumeCompact(logVol),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Black,
                                                        color = LyftaColors.Green
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.ExpandMore,
                                                    contentDescription = "Desplegar sesión",
                                                    tint = LyftaColors.TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else {
                                            // Vista desplegada completa
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = rawPlanName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LyftaColors.TextPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = LyftaColors.GreenSoft,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (isLatest) "★ Última" else "✓ Hecha",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = LyftaColors.Green,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.ExpandLess,
                                                    contentDescription = "Plegar sesión",
                                                    tint = LyftaColors.TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = fullDateFormat.format(Date(log.date)).replaceFirstChar { it.uppercase() },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LyftaColors.TextMuted
                                            )

                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("⏱️ $durText", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LyftaColors.TextSecondary)
                                                if (logVol > 0L) {
                                                    Text("🏋️ ${formatVolumeCompact(logVol)} ($logVol kg)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LyftaColors.Blue)
                                                }
                                                val hr = log.avgHeartRate
                                                if (hr != null && hr > 0) {
                                                    Text("❤️ $hr bpm", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LyftaColors.Red)
                                                }
                                            }

                                            AnimatedVisibility(
                                                visible = setsForLog.isNotEmpty(),
                                                enter = expandVertically(),
                                                exit = shrinkVertically()
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    HorizontalDivider(color = LyftaColors.BorderSubtle)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    val groupedByEx = setsForLog.groupBy { it.exerciseId }
                                                    groupedByEx.entries.forEach { (exId, exSets) ->
                                                        val exName = exerciseNameMap[exId] ?: "Ejercicio"
                                                        val isUnilateral = ActiveWorkoutViewModel.isUnilateralPerSideExercise(exId, exName)
                                                        val isBilateral = !isUnilateral && ActiveWorkoutViewModel.volumeMultiplierForExercise(exId, exName) > 1f
                                                        val bestSet = exSets.maxByOrNull { it.weightKg * it.repsCompleted }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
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
                                                                val wStr = formatWeightClean(bestSet.weightKg)
                                                                val unitSuffix = when {
                                                                    isUnilateral -> "kg/lado"
                                                                    isBilateral -> "kg/m"
                                                                    else -> "kg"
                                                                }
                                                                Text(
                                                                    text = "Mejor: ${wStr}$unitSuffix × ${bestSet.repsCompleted}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = LyftaColors.TextPrimary
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.Start
                                            ) {
                                                Surface(
                                                    color = LyftaColors.RedSoft,
                                                    shape = RoundedCornerShape(7.dp),
                                                    modifier = Modifier.clickable { logPendingDelete = log }
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Eliminar sesión",
                                                            tint = LyftaColors.Red,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "Eliminar sesión",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = LyftaColors.Red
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
            }

            1 -> {
                // ===================== SUBPESTAÑA 2: GRÁFICAS DE EVOLUCIÓN (KG / VOLUMEN) =====================
                HistoryEvolutionChartsTab(
                    scopedLogs = scopedLogs,
                    setsByLogId = setsByLogId,
                    exerciseNameMap = exerciseNameMap,
                    volumeForLog = ::volumeForLog,
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                // ===================== SUBPESTAÑA 3: RÉCORDS PERSONALES (PR) =====================
                val prsByExercise = remember(scopedSetLogs, exerciseNameMap) {
                    scopedSetLogs
                        .groupBy { it.exerciseId }
                        .mapNotNull { (exId, sets) ->
                            val maxSet = sets.maxByOrNull { it.weightKg }
                            if (maxSet != null && maxSet.weightKg > 0f) {
                                val name = exerciseNameMap[exId] ?: "Ejercicio #$exId"
                                val isBilateral = ActiveWorkoutViewModel.volumeMultiplierForExercise(exId, name) > 1f
                                Triple(name, maxSet, isBilateral)
                            } else null
                        }
                        .sortedByDescending { it.second.weightKg }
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
                                text = "Sin récords en «${selectedScope.label}»",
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
                        items(prsByExercise) { (name, maxSet, isBilateral) ->
                            val wStr = formatWeightClean(maxSet.weightKg)
                            val est1Rm = if (maxSet.repsCompleted > 1) {
                                (maxSet.weightKg * (1f + maxSet.repsCompleted / 30f)).roundToInt()
                            } else maxSet.weightKg.roundToInt()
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
                                            text = "Mejor serie: ${maxSet.repsCompleted} reps • máx. est. 1 rep: $est1Rm kg" +
                                                if (isBilateral) " (por mancuerna)" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LyftaColors.TextMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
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
}

@Composable
private fun HistoryEmptyState(
    title: String,
    subtitle: String,
    showTrainButton: Boolean,
    onStartWorkout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LyftaColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LyftaColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            if (showTrainButton) {
                Button(
                    onClick = onStartWorkout,
                    colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Ir a Entrenar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HistoryEvolutionChartsTab(
    scopedLogs: List<WorkoutLogEntity>,
    setsByLogId: Map<Long, List<SetLogEntity>>,
    exerciseNameMap: Map<Long, String>,
    volumeForLog: (Long) -> Long,
    modifier: Modifier = Modifier
) {
    if (scopedLogs.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ShowChart,
                    contentDescription = null,
                    tint = LyftaColors.Blue,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Sin datos para graficar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = "Completa tus sesiones y aquí verás la curva de volumen por sesión y tu progresión de kilos en cada ejercicio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyftaColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val shortDateFmt = remember { SimpleDateFormat("d MMM", Locale("es", "ES")) }
    val logsAsc = remember(scopedLogs) { scopedLogs.sortedBy { it.date } }

    // 1. Puntos de evolución de Volumen por Sesión
    val volumePoints = remember(logsAsc, setsByLogId, exerciseNameMap) {
        logsAsc.mapNotNull { log ->
            val v = volumeForLog(log.id)
            if (v > 0L) {
                ChartPoint(
                    dateLabel = shortDateFmt.format(Date(log.date)),
                    value = v.toFloat(),
                    valueLabel = formatVolumeCompact(v),
                    subtitle = formatDurationHm(log.totalDuration)
                )
            } else null
        }
    }

    // 2. Ejercicios con registros de fuerza en el periodo
    val trackedExercises = remember(logsAsc, setsByLogId, exerciseNameMap) {
        val counts = mutableMapOf<Long, Int>()
        logsAsc.forEach { log ->
            setsByLogId[log.id].orEmpty()
                .filter { it.weightKg > 0f }
                .map { it.exerciseId }
                .distinct()
                .forEach { exId -> counts[exId] = (counts[exId] ?: 0) + 1 }
        }
        counts.entries
            .sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { exerciseNameMap[it.key].orEmpty() })
            .map { it.key to (exerciseNameMap[it.key] ?: "Ejercicio #${it.key}") }
    }

    var selectedExerciseId by remember(trackedExercises) {
        mutableStateOf(trackedExercises.firstOrNull()?.first)
    }

    val selectedExerciseName = trackedExercises.find { it.first == selectedExerciseId }?.second.orEmpty()
    val isSelectedBilateral = remember(selectedExerciseId, selectedExerciseName) {
        selectedExerciseId != null && ActiveWorkoutViewModel.volumeMultiplierForExercise(selectedExerciseId!!, selectedExerciseName) > 1f
    }

    val exercisePoints = remember(logsAsc, setsByLogId, selectedExerciseId) {
        val exId = selectedExerciseId ?: return@remember emptyList()
        logsAsc.mapNotNull { log ->
            val sets = setsByLogId[log.id].orEmpty().filter { it.exerciseId == exId && it.weightKg > 0f }
            val maxSet = sets.maxByOrNull { it.weightKg }
            if (maxSet != null) {
                ChartPoint(
                    dateLabel = shortDateFmt.format(Date(log.date)),
                    value = maxSet.weightKg,
                    valueLabel = "${formatWeightClean(maxSet.weightKg)}kg",
                    subtitle = "${sets.size} series • Mejor: ${formatWeightClean(maxSet.weightKg)}kg × ${maxSet.repsCompleted}"
                )
            } else null
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // TARJETA 1: EVOLUCIÓN DE VOLUMEN TOTAL POR SESIÓN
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📈 Evolución de Volumen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = LyftaColors.TextPrimary
                            )
                            Text(
                                text = "Carga total levantada por sesión (×2 en mancuernas)",
                                style = MaterialTheme.typography.labelSmall,
                                color = LyftaColors.TextMuted
                            )
                        }
                        if (volumePoints.isNotEmpty()) {
                            val avgVol = volumePoints.map { it.value }.average().toLong()
                            Surface(
                                color = LyftaColors.GreenSoft,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Media: ${formatVolumeCompact(avgVol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LyftaColors.Green,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    EvolutionLineChart(
                        points = volumePoints,
                        lineColor = LyftaColors.Green,
                        emptyText = "Anota pesos en tus series para graficar el volumen."
                    )

                    if (volumePoints.size == 1) {
                        Text(
                            text = "Punto base registrado (${volumePoints.first().valueLabel}). En tu próxima sesión verás crecer la curva.",
                            style = MaterialTheme.typography.labelSmall,
                            color = LyftaColors.TextMuted
                        )
                    }
                }
            }
        }

        // TARJETA 2: EVOLUCIÓN DE PESO MÁXIMO (KG) POR EJERCICIO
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🏋️ Evolución de Kilos por Ejercicio",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = LyftaColors.TextPrimary
                            )
                            Text(
                                text = if (isSelectedBilateral) "Peso máximo por mancuerna en cada sesión" else "Peso máximo levantado en cada sesión",
                                style = MaterialTheme.typography.labelSmall,
                                color = LyftaColors.TextMuted
                            )
                        }
                        if (exercisePoints.size >= 2) {
                            val delta = exercisePoints.last().value - exercisePoints.first().value
                            val sign = if (delta >= 0f) "+" else ""
                            Surface(
                                color = if (delta >= 0f) LyftaColors.GreenSoft else LyftaColors.AmberSoft,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "$sign${formatWeightClean(delta)} kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (delta >= 0f) LyftaColors.Green else LyftaColors.Gold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (trackedExercises.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(trackedExercises, key = { it.first }) { (exId, exName) ->
                                val selected = exId == selectedExerciseId
                                Surface(
                                    color = if (selected) LyftaColors.Blue else LyftaColors.CardElevated,
                                    border = BorderStroke(1.dp, if (selected) LyftaColors.Blue else LyftaColors.BorderSubtle),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.clickable { selectedExerciseId = exId }
                                ) {
                                    Text(
                                        text = exName.substringBefore("(").trim(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else LyftaColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    EvolutionLineChart(
                        points = exercisePoints,
                        lineColor = LyftaColors.Blue,
                        emptyText = "Selecciona un ejercicio con peso registrado."
                    )

                    if (exercisePoints.isNotEmpty()) {
                        HorizontalDivider(color = LyftaColors.BorderSubtle)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            exercisePoints.asReversed().take(5).forEach { pt ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = pt.dateLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = LyftaColors.TextMuted
                                    )
                                    Text(
                                        text = pt.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LyftaColors.TextPrimary
                                    )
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

@Composable
private fun EvolutionLineChart(
    points: List<ChartPoint>,
    lineColor: Color,
    emptyText: String
) {
    if (points.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(LyftaColors.CardElevated, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.labelSmall,
                color = LyftaColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val visiblePoints = points.takeLast(12)
    val maxVal = visiblePoints.maxOf { it.value }
    val minVal = visiblePoints.minOf { it.value }
    val yTop = (maxVal * 1.15f).coerceAtLeast(10f)
    val yBottom = if (visiblePoints.size == 1 || maxVal == minVal) 0f else (minVal * 0.85f).coerceAtLeast(0f)
    val ySpan = (yTop - yBottom).coerceAtLeast(1f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Fila superior con valor máximo y último valor
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Máx: ${visiblePoints.maxBy { it.value }.valueLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = LyftaColors.TextMuted
            )
            Text(
                text = "Último: ${visiblePoints.last().valueLabel}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = lineColor
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(LyftaColors.CardElevated, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                // Rejilla horizontal (3 líneas)
                for (step in 0..2) {
                    val y = h * (step / 2f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                val coords = visiblePoints.mapIndexed { idx, pt ->
                    val x = if (visiblePoints.size == 1) {
                        w * 0.5f
                    } else {
                        (idx.toFloat() / (visiblePoints.size - 1).toFloat()) * w
                    }
                    val norm = ((pt.value - yBottom) / ySpan).coerceIn(0.08f, 0.94f)
                    val y = h - (norm * h)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val areaPath = Path().apply {
                        moveTo(coords.first().x, h)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, h)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent)
                        )
                    )

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                } else if (coords.size == 1) {
                    // Línea guía horizontal suave cuando solo hay 1 punto
                    drawLine(
                        color = lineColor.copy(alpha = 0.35f),
                        start = Offset(0f, coords[0].y),
                        end = Offset(w, coords[0].y),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                coords.forEachIndexed { idx, pt ->
                    val isLast = idx == coords.lastIndex
                    drawCircle(
                        color = lineColor.copy(alpha = 0.25f),
                        radius = if (isLast) 9.dp.toPx() else 6.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = lineColor,
                        radius = if (isLast) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = Color(0xFF141821),
                        radius = if (isLast) 2.dp.toPx() else 1.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        // Etiquetas de fechas en eje X (hasta 4 distribuidas para que nunca se solapen)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (visiblePoints.size == 1) Arrangement.Center else Arrangement.SpaceBetween
        ) {
            val labelsToShow = when {
                visiblePoints.size <= 4 -> visiblePoints
                else -> listOf(
                    visiblePoints.first(),
                    visiblePoints[visiblePoints.size / 3],
                    visiblePoints[(visiblePoints.size * 2) / 3],
                    visiblePoints.last()
                )
            }
            labelsToShow.forEach { pt ->
                Text(
                    text = "${pt.dateLabel} (${pt.valueLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = LyftaColors.TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

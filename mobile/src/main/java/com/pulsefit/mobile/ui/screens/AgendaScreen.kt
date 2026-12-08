package com.pulsefit.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutUiState
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel

/**
 * Pestaña "Agenda" que permite visualizar:
 * 1. El mesociclo actual y el número exacto de sesiones completadas vs restantes antes de cambiar de plan.
 * 2. El calendario completo de sesiones futuras y pasadas con sus ejercicios desglosados.
 * 3. Actualización en tiempo real del contador al marcar una sesión como realizada.
 */
@Composable
fun AgendaScreen(
    viewModel: ActiveWorkoutViewModel,
    onNavigateToTrain: () -> Unit,
    onNavigateToAiCoach: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        BlackTopHeaderBar(
            title = "Agenda de Entrenamientos",
            rightContent = {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, Color(0xFFDDDDDD))
                ) {
                    Text(
                        text = "${state.completedSessionsCount}/${state.totalPlannedSessionsInCycle} ses.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Feedback de última acción (reinicio de mesociclo, etc.)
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
                            onClick = { viewModel.clearLastActionFeedback() },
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

            // =========================================================================
            // 1. TARJETA DE CONTROL DEL MESOCICLO Y CONTADOR DE SESIONES
            // =========================================================================
            MesocycleProgressControlCard(
                state = state,
                onMarkTodayDone = { viewModel.markCurrentSessionCompleted() },
                onResetCycle = { viewModel.resetCurrentMesocycleProgress() },
                onSetCycleDuration = { weeks, days -> viewModel.setPlannedCycleDuration(weeks, days) },
                onNavigateToAiCoach = onNavigateToAiCoach
            )

            // =========================================================================
            // 2. DESGLOSE DEL CALENDARIO DE SESIONES (SEMANA A SEMANA)
            // =========================================================================
            Text(
                text = "🗓️ Calendario del Bloque Actual",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )

            Text(
                text = "Revisa los ejercicios de cada día, tus sesiones ya completadas y los próximos entrenamientos programados.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF666666)
            )

            // Obtenemos los planes asociados a este split
            val splitPlans = resolveSplitPlansForActive(state)

            // Separamos los 3 días estructurales Full Body examinando exclusivamente la parte tras " • "
            // para no confundir la palabra "Cardio" del título general de la rutina
            val corePlans = splitPlans.filterNot { plan ->
                val dayPart = if (plan.name.contains(" • ")) plan.name.substringAfter(" • ").trim() else plan.name
                dayPart.contains("Día 4", ignoreCase = true) || 
                dayPart.contains("Dia 4", ignoreCase = true) || 
                dayPart.contains("Opcional", ignoreCase = true)
            }.ifEmpty { splitPlans.take(3) }

            val optionalCardioPlan = splitPlans.find { plan ->
                val dayPart = if (plan.name.contains(" • ")) plan.name.substringAfter(" • ").trim() else plan.name
                dayPart.contains("Día 4", ignoreCase = true) || 
                dayPart.contains("Dia 4", ignoreCase = true) || 
                dayPart.contains("Opcional", ignoreCase = true)
            }

            // Tarjeta comodín única para la sesión opcional de fin de semana (aparece 1 sola vez)
            if (optionalCardioPlan != null) {
                AgendaOptionalCardioItemCard(
                    plan = optionalCardioPlan,
                    onSelectAndTrain = {
                        viewModel.selectWorkoutPlan(optionalCardioPlan.id)
                        onNavigateToTrain()
                    }
                )
            }

            val daysPerWeek = 3 // Estrictamente 3 días por semana en el ciclo de fuerza
            val totalSessions = state.totalPlannedSessionsInCycle.coerceAtLeast(1)

            for (sessionIndex in 1..totalSessions) {
                val coreIndex = (sessionIndex - 1) % corePlans.size
                val planForDay = corePlans.getOrNull(coreIndex)
                    ?: state.savedWorkoutPlans.firstOrNull()

                val isCompleted = sessionIndex <= state.completedSessionsCount
                val isToday = sessionIndex == (state.completedSessionsCount + 1)
                val isUpcoming = sessionIndex > (state.completedSessionsCount + 1)

                val weekNumber = ((sessionIndex - 1) / daysPerWeek) + 1
                val dayOfWeekIndex = ((sessionIndex - 1) % daysPerWeek) + 1
                val dayName = when (dayOfWeekIndex) {
                    1 -> "Lunes"
                    2 -> "Miércoles"
                    3 -> "Viernes"
                    else -> "Día $dayOfWeekIndex"
                }

                AgendaSessionItemCard(
                    sessionNumber = sessionIndex,
                    weekNumber = weekNumber,
                    dayLabel = "$dayName • Semana $weekNumber",
                    plan = planForDay,
                    isCompleted = isCompleted,
                    isToday = isToday,
                    isUpcoming = isUpcoming,
                    onSelectAndTrain = {
                        planForDay?.let { viewModel.selectWorkoutPlan(it.id) }
                        onNavigateToTrain()
                    },
                    onMarkCompleted = {
                        viewModel.markCurrentSessionCompleted(planForDay?.id)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Resuelve los planes que forman el split de días del programa activo (Gimnasio, TRX, Full Body o Generados por IA)
 */
private fun resolveSplitPlansForActive(state: ActiveWorkoutUiState): List<WorkoutPlanEntity> {
    return state.activeProgramSplitDays.ifEmpty { state.savedWorkoutPlans.take(3) }
}

@Composable
private fun MesocycleProgressControlCard(
    state: ActiveWorkoutUiState,
    onMarkTodayDone: () -> Unit,
    onResetCycle: () -> Unit = {},
    onSetCycleDuration: (weeks: Int, daysPerWeek: Int) -> Unit,
    onNavigateToAiCoach: () -> Unit
) {
    val completed = state.completedSessionsCount
    val total = state.totalPlannedSessionsInCycle.coerceAtLeast(1)
    val remaining = (total - completed).coerceAtLeast(0)
    val progress = (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val isCycleFinished = completed >= total

    Surface(
        color = Color(0xFFF9F9F9),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, Color.Black),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PLAN ACTIVO EN EL MESOCICLO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF666666)
                    )
                    Text(
                        text = state.activePlanName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                }

                var showResetConfirmDialog by rememberSaveable { mutableStateOf(false) }

                if (showResetConfirmDialog) {
                    AlertDialog(
                        onDismissRequest = { showResetConfirmDialog = false },
                        title = {
                            Text("¿Reiniciar Ciclo?", fontWeight = FontWeight.Black)
                        },
                        text = {
                            Text(
                                "El contador de sesiones completadas se pondrá a 0 y comenzarás de nuevo en la Sesión 1 (Día 1) de tu ciclo.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showResetConfirmDialog = false
                                    onResetCycle()
                                }
                            ) {
                                Text("Sí, Reiniciar a Sesión 1", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showResetConfirmDialog = false }) {
                                Text("Cancelar", color = Color.Gray)
                            }
                        }
                    )
                }

                Surface(
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.clickable { showResetConfirmDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar ciclo",
                            modifier = Modifier.size(14.dp),
                            tint = Color(0xFF666666)
                        )
                        Text(
                            text = "Reiniciar a Sesión 1",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF444444)
                        )
                    }
                }
            }

            // Tira de contadores
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFFDDDDDD)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Llevas hechas",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF666666)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$completed ses.",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF2E7D32)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(Color(0xFFDDDDDD))
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Te quedan",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF666666)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$remaining ses.",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = if (remaining <= 2) Color(0xFFD32F2F) else Color.Black
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(Color(0xFFDDDDDD))
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Bloque total",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF666666)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$total ses.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF444444)
                        )
                    }
                }
            }

            // Barra de progreso visual
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Progreso del mesociclo: ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF444444)
                    )
                    Text(
                        text = if (isCycleFinished) "¡Ciclo completado!" else "Faltan $remaining sesiones para renovar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCycleFinished) Color(0xFF2E7D32) else Color(0xFF666666)
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = if (isCycleFinished) Color(0xFF2E7D32) else Color.Black,
                    trackColor = Color(0xFFE0E0E0)
                )
            }

            // Alerta de ciclo finalizado para consultar al entrenador IA
            if (isCycleFinished) {
                Surface(
                    color = Color(0xFFE8F5E9),
                    border = BorderStroke(1.5.dp, Color(0xFF2E7D32)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "🏆 ¡Felicidades! Has completado el bloque de $total sesiones.",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF1B5E20)
                        )
                        Text(
                            text = "Tus músculos se han adaptado a este estímulo. Es el momento perfecto para renovar ejercicios, aumentar intensidades o cambiar el enfoque con el Entrenador IA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF2E7D32)
                        )
                        Button(
                            onClick = onNavigateToAiCoach,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1B5E20),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pedir nuevo plan al Entrenador IA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Botón rápido para marcar sesión de hoy como realizada directamente
                Button(
                    onClick = onMarkTodayDone,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Marcar sesión de hoy como hecha (+1 al contador)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Selector de duración del mesociclo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ajustar tamaño del bloque:",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF666666)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val currentWeeks = state.activePlanDurationWeeks
                    listOf(4 to 12, 6 to 18, 8 to 24).forEach { (w, totalSess) ->
                        val isSelected = total == totalSess
                        Surface(
                            color = if (isSelected) Color.Black else Color.White,
                            border = BorderStroke(1.dp, if (isSelected) Color.Black else Color(0xFFCCCCCC)),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.clickable {
                                onSetCycleDuration(w, 3)
                            }
                        ) {
                            Text(
                                text = "${w} sem (${totalSess})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Normal,
                                color = if (isSelected) Color.White else Color.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaSessionItemCard(
    sessionNumber: Int,
    weekNumber: Int,
    dayLabel: String,
    plan: WorkoutPlanEntity?,
    isCompleted: Boolean,
    isToday: Boolean,
    isUpcoming: Boolean,
    onSelectAndTrain: () -> Unit,
    onMarkCompleted: () -> Unit
) {
    var isExpanded by rememberSaveable { mutableStateOf(isToday) }

    val borderColor = when {
        isToday -> Color.Black
        isCompleted -> Color(0xFF4CAF50)
        else -> Color(0xFFDDDDDD)
    }

    val borderWidth = if (isToday) 2.dp else 1.dp

    val bgColor = when {
        isToday -> Color(0xFFFFFDE7) // Amarillo sutil para destacar la sesión activa de hoy
        isCompleted -> Color(0xFFFAFAFA)
        else -> Color.White
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Badge de número de sesión
                    Surface(
                        color = when {
                            isToday -> Color.Black
                            isCompleted -> Color(0xFF2E7D32)
                            else -> Color(0xFF757575)
                        },
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "S$sessionNumber",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Column {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF666666),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = plan?.name ?: "Sesión programada",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = if (isCompleted) Color(0xFF555555) else Color.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Estado visual
                    Surface(
                        color = when {
                            isToday -> Color.Black
                            isCompleted -> Color(0xFFE8F5E9)
                            else -> Color(0xFFF0F0F0)
                        },
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = when {
                                isToday -> "▶️ HOY"
                                isCompleted -> "✅ HECHA"
                                else -> "⏳ PENDIENTE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = when {
                                isToday -> Color.White
                                isCompleted -> Color(0xFF1B5E20)
                                else -> Color(0xFF757575)
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expandir",
                        tint = Color.Black
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = plan?.goal ?: "Objetivo del entrenamiento",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF555555)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSelectAndTrain,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isToday) Color.Black else Color(0xFF333333),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isToday) "Entrenar Hoy" else "Cargar y Entrenar",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        if (!isCompleted) {
                            OutlinedButton(
                                onClick = onMarkCompleted,
                                border = BorderStroke(1.dp, Color.Black),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Hecha", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaOptionalCardioItemCard(
    plan: WorkoutPlanEntity?,
    onSelectAndTrain: () -> Unit
) {
    Surface(
        color = Color(0xFFF0FDF4),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0xFF86EFAC)),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = Color(0xFF16A34A),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "OPCIONAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "Sábado o Domingo (Comodín Libre)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF15803D),
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "SESIÓN LIBRE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF166534),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = plan?.name ?: "Día 4: Cardio Quema-Grasa & Core Completo (Comodín Opcional)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )

            Text(
                text = "Sesión regenerativa: Remo Concept2, Elíptica en Zona 2, Caminata Inclinada en Cinta 12-3-30, Plancha RKC, Plancha Lateral isométrica y Dead Bug profundo. Puedes realizarla los días que dispongas de tiempo extra sin desfasar tu rotación de fuerza de 3 días.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF374151)
            )

            Button(
                onClick = onSelectAndTrain,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF16A34A),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Entrenar Día 4 Cardio & Core (Opcional)", fontWeight = FontWeight.Black)
            }
        }
    }
}

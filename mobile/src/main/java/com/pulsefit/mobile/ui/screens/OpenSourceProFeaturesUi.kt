package com.pulsefit.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.SetLogEntity
import com.pulsefit.core.data.local.entity.WorkoutLogEntity
import com.pulsefit.mobile.ui.viewmodel.DailyPlanExerciseItem
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Etiquetas de Tipo de Serie inspiradas en wger (⭐7.1k) y openGym (⭐6.2k):
 * - N: Serie Normal / Efectiva
 * - W: Serie de Calentamiento (Warm-up)
 * - D: Serie Descendente (Drop-Set)
 * - F: Serie llevada al Fallo Muscular (Failure)
 */
enum class SetTypeTag(
    val code: String,
    val label: String,
    val badgeColor: Color,
    val defaultRirText: String
) {
    NORMAL("N", "Efectiva", Color.Black, "RIR 2"),
    WARMUP("W", "Calentamiento", Color(0xFF555555), "RIR 4+"),
    DROP_SET("D", "Drop-Set", Color(0xFF222222), "RIR 0-1"),
    FAILURE("F", "Al Fallo", Color(0xFFD32F2F), "RIR 0");

    fun next(): SetTypeTag = when (this) {
        NORMAL -> WARMUP
        WARMUP -> DROP_SET
        DROP_SET -> FAILURE
        FAILURE -> NORMAL
    }
}

/**
 * Clasificador de equipamiento inspirado en workout.cool / workout-lol (⭐3.5k) y free-exercise-db (⭐1.9k).
 */
object EquipmentFilterHelper {
    val equipmentOptions = listOf(
        "Todo el Gimnasio",
        "Barra y Discos",
        "Solo Mancuernas",
        "TRX / Suspensión",
        "Poleas / Cables",
        "Máquinas Guiadas",
        "Casa / Peso Corporal"
    )

    fun matchesEquipment(exercise: ExerciseEntity, selectedEquipment: String): Boolean {
        if (selectedEquipment == "Todo el Gimnasio" || selectedEquipment == "Todos") return true
        val n = exercise.name.lowercase()
        val p = exercise.animationUrlOrAsset.uppercase()
        val d = exercise.description.lowercase()
        val m = exercise.muscleGroup.lowercase()
        return when (selectedEquipment) {
            "Barra y Discos" -> n.contains("barra") || n.contains("peso muerto") || n.contains("sentadilla trasera") || n.contains("sentadilla frontal") || n.contains("hip thrust") || n.contains("press militar") || n.contains("pendlay") || n.contains("punta t") || n.contains("landmine") || n.contains("francés") || n.contains("frances") || n.contains("buenos días") || n.contains("buenos dias") || d.contains("barra")
            "Solo Mancuernas" -> n.contains("mancuerna") || n.contains("goblet") || n.contains("kettlebell") || n.contains("arnold") || n.contains("martillo") || n.contains("zottman") || n.contains("concentrado") || n.contains("pájaros") || n.contains("pajaros") || n.contains("elevaciones laterales") || d.contains("mancuerna")
            "TRX / Suspensión" -> n.contains("trx") || n.contains("suspensión") || n.contains("suspension") || n.contains("anillas") || n.contains("correas") || n.contains("australian") || d.contains("trx") || d.contains("suspensión") || d.contains("anillas") || d.contains("correas") || m.contains("trx") || m.contains("suspensión") || exercise.id in listOf(13L, 14L, 30L, 48L, 87L, 89L, 93L, 129L, 130L, 131L, 132L, 133L, 134L, 135L, 136L)
            "Poleas / Cables" -> n.contains("polea") || n.contains("jalón") || n.contains("jalon") || n.contains("gironda") || n.contains("face pull") || n.contains("cuerda") || n.contains("cruce") || n.contains("woodchopper") || n.contains("pallof") || d.contains("polea") || d.contains("cable")
            "Máquinas Guiadas" -> n.contains("máquina") || n.contains("maquina") || n.contains("prensa") || n.contains("hack") || n.contains("multipower") || n.contains("smith") || n.contains("pec deck") || n.contains("convergente") || n.contains("asistid") || n.contains("camilla") || n.contains("abductor") || n.contains("aductor") || n.contains("elíptica") || n.contains("eliptica") || n.contains("cinta") || n.contains("bici") || n.contains("remo ergómetro") || n.contains("remo ergometro") || n.contains("concept2") || n.contains("escaladora")
            "Casa / Peso Corporal" -> n.contains("flexiones") || n.contains("dominadas") || n.contains("fondos") || n.contains("plancha") || n.contains("crunch") || n.contains("elevación de piernas") || n.contains("elevacion de piernas") || n.contains("puente de glúteo") || n.contains("puente de gluteo") || n.contains("zancadas") || n.contains("búlgara") || n.contains("bulgara") || n.contains("burpee") || n.contains("climber") || n.contains("jumping") || n.contains("box jump") || n.contains("comba") || p == "MOBILITY_STRETCH" || m.contains("calistenia")
            else -> true
        }
    }

    fun matchesAnyEquipment(exercise: ExerciseEntity, selectedEquipments: Set<String>): Boolean {
        if (selectedEquipments.isEmpty() || "Todo el Gimnasio" in selectedEquipments || "Todos" in selectedEquipments) return true
        return selectedEquipments.any { equip -> matchesEquipment(exercise, equip) }
    }

    fun inferEquipmentBadge(exercise: ExerciseEntity): String {
        return when {
            matchesEquipment(exercise, "TRX / Suspensión") -> "🪢 TRX / Suspensión"
            matchesEquipment(exercise, "Solo Mancuernas") -> "🏋️ Mancuernas"
            matchesEquipment(exercise, "Barra y Discos") -> "🏋️‍♂️ Barra Olímpica"
            matchesEquipment(exercise, "Poleas / Cables") -> "⛓️ Polea/Cable"
            matchesEquipment(exercise, "Máquinas Guiadas") -> "⚙️ Máquina"
            else -> "🤸 Peso Corporal"
        }
    }
}

/**
 * Calculadora de 1RM Estimado (Fórmula de Epley usada en openGym y wger):
 * 1RM = Peso * (1 + Reps / 30.0)
 */
object OneRepMaxCalculator {
    fun compute1Rm(weightKg: Float, reps: Int): Int {
        if (weightKg <= 0f || reps <= 0) return 0
        if (reps == 1) return weightKg.roundToInt()
        return (weightKg * (1f + reps.coerceAtMost(30) / 30f)).roundToInt()
    }
}

data class OlympicPlateSpec(
    val weightKg: Float,
    val label: String,
    val color: Color,
    val heightFraction: Float
)

/**
 * CALCULADORA VISUAL DE DISCOS DE GIMNASIO (Diseño Blanco y Negro de Alto Contraste)
 */
@Composable
fun PlateCalculatorDialog(
    initialTargetWeightKg: Float,
    exerciseName: String,
    onDismiss: () -> Unit,
    onApplyWeightToCurrentExercise: ((Float) -> Unit)? = null
) {
    var targetWeightKg by remember { mutableFloatStateOf(initialTargetWeightKg.coerceAtLeast(20f)) }
    var barWeightKg by remember { mutableFloatStateOf(20f) }

    val availablePlates = remember {
        listOf(
            OlympicPlateSpec(25f, "25", Color(0xFFD32F2F), 0.92f),
            OlympicPlateSpec(20f, "20", Color(0xFF1976D2), 0.90f),
            OlympicPlateSpec(15f, "15", Color(0xFFFBC02D), 0.80f),
            OlympicPlateSpec(10f, "10", Color(0xFF388E3C), 0.70f),
            OlympicPlateSpec(5f, "5", Color(0xFF212121), 0.58f),
            OlympicPlateSpec(2.5f, "2.5", Color(0xFF616161), 0.48f),
            OlympicPlateSpec(1.25f, "1.25", Color(0xFF9E9E9E), 0.38f)
        )
    }

    val platesPerSide = remember(targetWeightKg, barWeightKg) {
        var remainingPerSide = ((targetWeightKg - barWeightKg) / 2f).coerceAtLeast(0f)
        val result = mutableListOf<OlympicPlateSpec>()
        for (plate in availablePlates) {
            while (remainingPerSide >= plate.weightKg - 0.01f && result.size < 8) {
                result.add(plate)
                remainingPerSide -= plate.weightKg
            }
        }
        result
    }

    val exactLoadedWeight = barWeightKg + (platesPerSide.sumOf { it.weightKg.toDouble() }.toFloat() * 2f)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column {
                Text(
                    text = "Calculadora de Discos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.Black
                )
                Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF444444)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = Color(0xFFF6F6F6),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = { targetWeightKg = (targetWeightKg - 2.5f).coerceAtLeast(barWeightKg) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "-2.5kg")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "PESO TOTAL EN BARRA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF555555)
                            )
                            Text(
                                text = "$exactLoadedWeight kg",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                        }
                        FilledTonalIconButton(
                            onClick = { targetWeightKg = (targetWeightKg + 2.5f).coerceAtMost(350f) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "+2.5kg")
                        }
                    }
                }

                Text(
                    text = "Peso de la barra vacía:",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(20f to "Olímpica 20kg", 15f to "Técnica 15kg", 10f to "EZ 10kg").forEach { (w, label) ->
                        FilterChip(
                            selected = barWeightKg == w,
                            onClick = {
                                barWeightKg = w
                                if (targetWeightKg < w) targetWeightKg = w
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color.Black,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White,
                                labelColor = Color.Black
                            ),
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                Surface(
                    color = Color(0xFFF8F8F8),
                    border = BorderStroke(1.dp, Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        val cy = size.height / 2f
                        drawRoundRect(
                            color = Color(0xFF424242),
                            topLeft = Offset(10f, cy - 6f),
                            size = Size(size.width - 20f, 12f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        val collarX = size.width * 0.28f
                        drawRoundRect(
                            color = Color.Black,
                            topLeft = Offset(collarX, cy - 18f),
                            size = Size(10f, 36f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )

                        var currentX = collarX + 14f
                        val plateWidth = 22f
                        platesPerSide.forEach { plate ->
                            val plateH = size.height * plate.heightFraction
                            drawRoundRect(
                                color = plate.color,
                                topLeft = Offset(currentX, cy - plateH / 2f),
                                size = Size(plateWidth, plateH),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            currentX += plateWidth + 5f
                        }
                    }
                }

                Text(
                    text = "CARGAR EN CADA LADO DE LA BARRA:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF444444)
                )
                if (platesPerSide.isEmpty()) {
                    Text(
                        text = "Solo la barra vacía ($barWeightKg kg) sin discos adicionales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                } else {
                    val grouped = platesPerSide.groupBy { it.weightKg }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        grouped.forEach { (_, list) ->
                            val spec = list.first()
                            Surface(
                                color = Color.White,
                                border = BorderStroke(1.5.dp, Color.Black),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${list.size} × ${spec.label} kg",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (onApplyWeightToCurrentExercise != null) {
                Button(
                    onClick = {
                        onApplyWeightToCurrentExercise(exactLoadedWeight)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Usar $exactLoadedWeight kg", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Cerrar", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (onApplyWeightToCurrentExercise != null) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.5.dp, Color.Black),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Cerrar", fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

/**
 * MAPA DE CALOR MUSCULAR ANATÓMICO (FRONTAL Y POSTERIOR) EN FONDO BLANCO
 */
@Composable
fun AnatomicalMuscleHeatmapCard(
    dailyPlanItems: List<DailyPlanExerciseItem>,
    allSetLogs: List<SetLogEntity>,
    allExercises: List<ExerciseEntity>,
    modifier: Modifier = Modifier
) {
    var selectedMuscleGroup by remember { mutableStateOf("Pecho") }

    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }

    val muscleSeriesVolume = remember(dailyPlanItems, allSetLogs, exerciseMap) {
        val counts = mutableMapOf(
            "Pecho" to 0,
            "Hombros" to 0,
            "Bíceps" to 0,
            "Core" to 0,
            "Cuádriceps" to 0,
            "Espalda" to 0,
            "Tríceps" to 0,
            "Glúteo" to 0,
            "Isquios" to 0,
            "Gemelos" to 0
        )

        dailyPlanItems.forEach { item ->
            val doneOrPlanned = item.completedSetsCount.takeIf { it > 0 } ?: item.setsList.size
            val mg = item.exercise.muscleGroup
            when {
                mg.contains("Pecho", true) -> counts["Pecho"] = (counts["Pecho"] ?: 0) + doneOrPlanned
                mg.contains("Hombro", true) || mg.contains("Trapecio", true) -> counts["Hombros"] = (counts["Hombros"] ?: 0) + doneOrPlanned
                mg.contains("Bíceps", true) || mg.contains("Antebrazo", true) -> counts["Bíceps"] = (counts["Bíceps"] ?: 0) + doneOrPlanned
                mg.contains("Tríceps", true) -> counts["Tríceps"] = (counts["Tríceps"] ?: 0) + doneOrPlanned
                mg.contains("Espalda", true) -> counts["Espalda"] = (counts["Espalda"] ?: 0) + doneOrPlanned
                mg.contains("Core", true) -> counts["Core"] = (counts["Core"] ?: 0) + doneOrPlanned
                mg.contains("Glúteo", true) -> counts["Glúteo"] = (counts["Glúteo"] ?: 0) + doneOrPlanned
                mg.contains("Isquio", true) -> counts["Isquios"] = (counts["Isquios"] ?: 0) + doneOrPlanned
                mg.contains("Gemelo", true) -> counts["Gemelos"] = (counts["Gemelos"] ?: 0) + doneOrPlanned
                mg.contains("Pierna", true) || mg.contains("Cuádriceps", true) -> {
                    counts["Cuádriceps"] = (counts["Cuádriceps"] ?: 0) + doneOrPlanned
                    counts["Glúteo"] = (counts["Glúteo"] ?: 0) + (doneOrPlanned / 2).coerceAtLeast(1)
                }
            }
        }

        allSetLogs.take(45).forEach { log ->
            val mg = exerciseMap[log.exerciseId]?.muscleGroup.orEmpty()
            when {
                mg.contains("Pecho", true) -> counts["Pecho"] = (counts["Pecho"] ?: 0) + 1
                mg.contains("Hombro", true) -> counts["Hombros"] = (counts["Hombros"] ?: 0) + 1
                mg.contains("Bíceps", true) -> counts["Bíceps"] = (counts["Bíceps"] ?: 0) + 1
                mg.contains("Tríceps", true) -> counts["Tríceps"] = (counts["Tríceps"] ?: 0) + 1
                mg.contains("Espalda", true) -> counts["Espalda"] = (counts["Espalda"] ?: 0) + 1
                mg.contains("Core", true) -> counts["Core"] = (counts["Core"] ?: 0) + 1
                mg.contains("Glúteo", true) -> counts["Glúteo"] = (counts["Glúteo"] ?: 0) + 1
                mg.contains("Isquio", true) -> counts["Isquios"] = (counts["Isquios"] ?: 0) + 1
                mg.contains("Pierna", true) || mg.contains("Cuádriceps", true) -> counts["Cuádriceps"] = (counts["Cuádriceps"] ?: 0) + 1
            }
        }
        counts
    }

    fun colorForVolume(sets: Int): Color = when {
        sets >= 8 -> Color(0xFFD32F2F) // Rojo anatómico intenso: Alta carga
        sets >= 4 -> Color(0xFFF57C00) // Naranja: Carga moderada
        else -> Color(0xFFD0D5DD)      // Gris claro anatómico: Músculo fresco
    }

    fun statusLabelForVolume(sets: Int): String = when {
        sets >= 8 -> "Alta Carga ($sets series) • Recuperando (descansar 48h)"
        sets >= 4 -> "Carga Moderada ($sets series) • En Recuperación Activa (24h)"
        else -> "Músculo Fresco ($sets series) • Listo para Máximo Esfuerzo"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, Color.Black),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Mapa Anatómico de Carga y Recuperación",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                LegendDot(color = Color(0xFFD0D5DD), text = "Fresco")
                LegendDot(color = Color(0xFFF57C00), text = "Moderado 24h")
                LegendDot(color = Color(0xFFD32F2F), text = "Alta Carga 48h")
            }

            Surface(
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp)
            ) {
                val chestCol = colorForVolume(muscleSeriesVolume["Pecho"] ?: 0)
                val shoulderCol = colorForVolume(muscleSeriesVolume["Hombros"] ?: 0)
                val bicepCol = colorForVolume(muscleSeriesVolume["Bíceps"] ?: 0)
                val coreCol = colorForVolume(muscleSeriesVolume["Core"] ?: 0)
                val quadCol = colorForVolume(muscleSeriesVolume["Cuádriceps"] ?: 0)

                val backCol = colorForVolume(muscleSeriesVolume["Espalda"] ?: 0)
                val tricepCol = colorForVolume(muscleSeriesVolume["Tríceps"] ?: 0)
                val gluteCol = colorForVolume(muscleSeriesVolume["Glúteo"] ?: 0)
                val hamCol = colorForVolume(muscleSeriesVolume["Isquios"] ?: 0)
                val calfCol = colorForVolume(muscleSeriesVolume["Gemelos"] ?: 0)

                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        val frontCx = size.width * 0.27f
                        val backCx = size.width * 0.73f
                        val outlineStroke = Stroke(width = 2.5f)

                        // --- SILUETA FRONTAL ---
                        drawCircle(color = Color.Black, radius = 15f, center = Offset(frontCx, 22f), style = outlineStroke)
                        drawCircle(color = shoulderCol, radius = 13f, center = Offset(frontCx - 34f, 52f))
                        drawCircle(color = shoulderCol, radius = 13f, center = Offset(frontCx + 34f, 52f))
                        drawRoundRect(
                            color = chestCol,
                            topLeft = Offset(frontCx - 24f, 42f),
                            size = Size(22f, 24f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = chestCol,
                            topLeft = Offset(frontCx + 2f, 42f),
                            size = Size(22f, 24f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = bicepCol,
                            topLeft = Offset(frontCx - 44f, 66f),
                            size = Size(14f, 34f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = bicepCol,
                            topLeft = Offset(frontCx + 30f, 66f),
                            size = Size(14f, 34f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = coreCol,
                            topLeft = Offset(frontCx - 18f, 69f),
                            size = Size(36f, 42f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = quadCol,
                            topLeft = Offset(frontCx - 24f, 116f),
                            size = Size(20f, 50f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = quadCol,
                            topLeft = Offset(frontCx + 4f, 116f),
                            size = Size(20f, 50f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = calfCol,
                            topLeft = Offset(frontCx - 21f, 170f),
                            size = Size(14f, 30f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        drawRoundRect(
                            color = calfCol,
                            topLeft = Offset(frontCx + 7f, 170f),
                            size = Size(14f, 30f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )

                        // --- SILUETA POSTERIOR ---
                        drawCircle(color = Color.Black, radius = 15f, center = Offset(backCx, 22f), style = outlineStroke)
                        drawCircle(color = shoulderCol, radius = 13f, center = Offset(backCx - 34f, 52f))
                        drawCircle(color = shoulderCol, radius = 13f, center = Offset(backCx + 34f, 52f))
                        drawRoundRect(
                            color = backCol,
                            topLeft = Offset(backCx - 25f, 42f),
                            size = Size(50f, 52f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawRoundRect(
                            color = tricepCol,
                            topLeft = Offset(backCx - 44f, 66f),
                            size = Size(14f, 34f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = tricepCol,
                            topLeft = Offset(backCx + 30f, 66f),
                            size = Size(14f, 34f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = gluteCol,
                            topLeft = Offset(backCx - 23f, 97f),
                            size = Size(46f, 24f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawRoundRect(
                            color = hamCol,
                            topLeft = Offset(backCx - 23f, 124f),
                            size = Size(19f, 42f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = hamCol,
                            topLeft = Offset(backCx + 4f, 124f),
                            size = Size(19f, 42f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = calfCol,
                            topLeft = Offset(backCx - 20f, 170f),
                            size = Size(15f, 30f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = calfCol,
                            topLeft = Offset(backCx + 5f, 170f),
                            size = Size(15f, 30f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("FRONTAL", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Black)
                        Text("POSTERIOR", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Black)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                muscleSeriesVolume.keys.forEach { muscle ->
                    val vol = muscleSeriesVolume[muscle] ?: 0
                    FilterChip(
                        selected = selectedMuscleGroup == muscle,
                        onClick = { selectedMuscleGroup = muscle },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color.Black
                        ),
                        label = { Text("$muscle ($vol)", fontWeight = FontWeight.Bold) }
                    )
                }
            }

            val selectedVol = muscleSeriesVolume[selectedMuscleGroup] ?: 0
            Surface(
                color = Color(0xFFF5F5F5),
                border = BorderStroke(1.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$selectedMuscleGroup: ${statusLabelForVolume(selectedVol)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold)
    }
}

/**
 * CUADRÍCULA DE RACHA Y CONSISTENCIA EN BLANCO Y NEGRO
 */
@Composable
fun GitHubWorkoutConsistencyCard(
    workoutLogs: List<WorkoutLogEntity>,
    setLogs: List<SetLogEntity>,
    personalRecordsCount: Int,
    modifier: Modifier = Modifier
) {
    val totalTonnageKg = remember(setLogs) {
        setLogs.sumOf { (it.weightKg * it.repsCompleted).toDouble() }.roundToInt()
    }

    val daySquares = remember(workoutLogs) {
        val cal = Calendar.getInstance()
        val workoutDayKeys = workoutLogs.map { log ->
            val c = Calendar.getInstance().apply { timeInMillis = log.date }
            "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
        }.toSet()

        List(84) { offsetFromOldest ->
            val dayOffset = 83 - offsetFromOldest
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -dayOffset) }
            val key = "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
            workoutDayKeys.contains(key) || (dayOffset == 0 && workoutLogs.isNotEmpty())
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, Color.Black),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color.Black
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Consistencia y Volumen (Últimas 12 Semanas)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.Black
                    )
                    Text(
                        text = "Cada cuadro negro representa un día entrenado",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF555555)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatMiniPill(
                    title = "Sesiones",
                    value = "${workoutLogs.size}",
                    modifier = Modifier.weight(1f)
                )
                StatMiniPill(
                    title = "Volumen Total",
                    value = "$totalTonnageKg kg",
                    modifier = Modifier.weight(1f)
                )
                StatMiniPill(
                    title = "Récords (PR)",
                    value = "$personalRecordsCount",
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = Color(0xFFF8F8F8),
                border = BorderStroke(1.dp, Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (week in 0 until 12) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (day in 0 until 7) {
                                val idx = week * 7 + day
                                val trained = daySquares.getOrElse(idx) { false }
                                Box(
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (trained) Color.Black else Color(0xFFE0E0E0)
                                        )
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
private fun StatMiniPill(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        border = BorderStroke(1.dp, Color.Black),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF555555),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = Color.Black
            )
        }
    }
}

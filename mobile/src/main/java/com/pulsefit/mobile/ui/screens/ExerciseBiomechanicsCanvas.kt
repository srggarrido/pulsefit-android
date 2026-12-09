package com.pulsefit.mobile.ui.screens

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsefit.mobile.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Paleta Anatómica sobre Fondo Blanco (estilo capturas de referencia)
private val SkinToneColor = Color(0xFFDDA78D)
private val SkinShadowColor = Color(0xFFC2886E)
private val MuscleRedColor = Color(0xFFD32F2F)
private val MuscleDeepRedColor = Color(0xFF9A0007)
private val SportswearBlack = Color(0xFF1A1A1A)
private val EquipmentDarkGray = Color(0xFF2B2B2B)
private val EquipmentLightGray = Color(0xFF9E9E9E)

fun getExercise3dDrawableRes(exerciseId: Long, exerciseName: String): Int {
    val name = exerciseName.lowercase()
    return when {
        name.contains("esquí") || name.contains("esqui") || name.contains("skierg") || name.contains("ski") || exerciseId == 137L -> R.drawable.img_ex_concept2_skierg
        exerciseId == 127L || (name.contains("calentamiento") && !name.contains("barra") && !name.contains("aproximación") && !name.contains("aproximacion")) || name.contains("elíptica") || name.contains("eliptica") -> R.drawable.img_ex_elliptical
        name.contains("aproximación") || name.contains("aproximacion") || (name.contains("barra") && name.contains("calentamiento")) -> R.drawable.img_ex_warmup_barbell
        name.contains("inclinado") || name.contains("incline") -> R.drawable.img_ex_incline_dumbbell_press
        name.contains("remo indoor") || (name.contains("remo") && name.contains("concept2")) || (name.contains("remo") && name.contains("ergómetro")) || (name.contains("remo") && name.contains("ergometro")) -> R.drawable.img_ex_concept2_rower
        name.contains("estática") || name.contains("estatica") || name.contains("spinning") || name.contains("bici") || name.contains("cycling") -> R.drawable.img_ex_stationary_bike
        name.contains("cinta") || name.contains("treadmill") || name.contains("12-3-30") || name.contains("carrera") || name.contains("caminar") -> R.drawable.img_ex_treadmill_incline
        name.contains("jalón") || name.contains("pulldown") || name.contains("dominada") -> R.drawable.img_ex_lat_pulldown
        name.contains("rueda") || name.contains("rollout") -> R.drawable.img_ex_ab_wheel
        name.contains("devil") || (name.contains("burpee") && name.contains("mancuerna")) -> R.drawable.img_ex_devil_press
        name.contains("cuadrupedia") || name.contains("estiramiento de dorsal") || name.contains("estiramiento dorsal") || name.contains("cat-cow") || name.contains("rotador") || name.contains("movilidad") -> R.drawable.img_ex_quadruped_stretch
        name.contains("cuádriceps desde rodilla") || name.contains("cuadriceps desde rodilla") || name.contains("estiramiento de cuádriceps") || name.contains("estiramiento cuadriceps") || name.contains("psoas") -> R.drawable.img_ex_quad_stretch
        name.contains("kettlebell") || name.contains("swing") || name.contains("balanceo") -> R.drawable.img_ex_kettlebell_swing
        name.contains("sentadilla") || name.contains("squat") || name.contains("prensa") || name.contains("zancada") || name.contains("pierna") -> R.drawable.img_ex_goblet_squat
        name.contains("elíptica") || name.contains("eliptica") -> R.drawable.img_ex_elliptical
        name.contains("remo") || name.contains("espalda") -> R.drawable.img_ex_barbell_row
        else -> R.drawable.img_ex_bench_press
    }
}

/**
 * Reproductor de Animación Anatómica Propia sobre Fondo Blanco:
 * - Fondo blanco puro con figura anatómica humana y músculos implicados coloreados en rojo (#D32F2F).
 * - Movimiento cinemático funcional real que reproduce las fases excéntrica y concéntrica de la repetición.
 * - Botón central visible ÚNICAMENTE en pausa para no tapar la vista del ejercicio durante la reproducción.
 * - Barra inferior con temporizador (0:00 / 0:06), barra de progreso y botón de pausa/reanudación discreto.
 */
@Composable
fun ExerciseBiomechanicsAnimation(
    exerciseId: Long,
    exerciseName: String,
    patternCode: String = "",
    muscleGroup: String = "",
    onShowTechniqueClick: (() -> Unit)? = null,
    onOpenVideoDemoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember { mutableStateOf(true) }
    var isExpandedHeight by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "AnatomicalPlayerLoop")

    // Ciclo de 1 repetición biomecánica (subida y bajada suave en 2.0s)
    val animatedRep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AnimatedRep"
    )

    // Progreso de vídeo de 6 segundos (0:00 a 0:06)
    val clipProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ClipProgress6s"
    )

    // Ángulo continuo para ejercicios cíclicos de cardio (bici, cinta, elíptica)
    val animatedAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ContinuousAngle"
    )

    val repProgress = if (isPlaying) animatedRep else 0.65f
    val continuousAngle = if (isPlaying) animatedAngle else 1.1f
    val currentSec = if (isPlaying) (clipProgress * 6f).toInt().coerceIn(0, 6) else 2
    val scrubberFraction = if (isPlaying) clipProgress else 0.35f

    val resolvedPattern = resolveMovementPattern(exerciseId, exerciseName, patternCode)

    // Cálculo cinemático real del movimiento según el patrón del ejercicio
    val isVerticalPressOrSquat = resolvedPattern in listOf("BENCH_PRESS", "INCLINE_PRESS", "GOBLET_SQUAT", "BACK_SQUAT", "OVERHEAD_PRESS", "THRUSTER", "DIP_PUSHUP", "PUSH_UP")
    val isHorizontalRowOrPull = resolvedPattern in listOf("BARBELL_ROW", "ROW", "SEATED_ROW", "LAT_PULLDOWN", "PULL_UP", "BICEP_CURL", "ROWER")
    val isCoreExtension = resolvedPattern in listOf("AB_WHEEL", "CORE_PLANK", "CRUNCH")
    val isContinuousCardio = resolvedPattern in listOf("CYCLING", "ELLIPTICAL", "TREADMILL", "MOUNTAIN_CLIMBER")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (isExpandedHeight) 320.dp else 235.dp)
            .background(Color.White)
            .border(BorderStroke(1.dp, Color(0xFF757575)))
            .clickable { isPlaying = !isPlaying }
    ) {
        val context = LocalContext.current
        val imageLoader = remember(context) {
            ImageLoader.Builder(context)
                .components {
                    if (Build.VERSION.SDK_INT >= 28) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .build()
        }
        val assetUri = "file:///android_asset/exercises/ex_${exerciseId}.gif"
        val drawableFallback = getExercise3dDrawableRes(exerciseId, exerciseName)

        val imageRequest = remember(exerciseId, isPlaying) {
            ImageRequest.Builder(context)
                .data(assetUri)
                .placeholder(drawableFallback)
                .error(drawableFallback)
                .fallback(drawableFallback)
                .crossfade(false)
                .build()
        }

        // Renderizado de la animación anatómica 3D real en bucle desde assets (100% Offline)
        AsyncImage(
            model = imageRequest,
            imageLoader = imageLoader,
            contentDescription = exerciseName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp, horizontal = 12.dp)
        )

        // Etiqueta superior izquierda: Grupo muscular y Fase de la repetición
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (muscleGroup.isNotBlank()) {
                Surface(
                    color = Color(0xFFF5F5F5),
                    border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MuscleRedColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = muscleGroup,
                            color = Color(0xFF212121),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Indicador de fase de repetición en vivo
            Surface(
                color = if (repProgress > 0.6f) MuscleRedColor else Color(0xFF222222),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = if (repProgress > 0.6f) "🔥 Contracción" else "⚡ Recorrido",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        // Botón central: VISIBLE ÚNICAMENTE CUANDO ESTÁ EN PAUSA (desaparece durante el juego para no tapar)
        if (!isPlaying) {
            Surface(
                color = Color.White.copy(alpha = 0.92f),
                shape = CircleShape,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(64.dp)
                    .align(Alignment.Center)
                    .clickable { isPlaying = true }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Reanudar animación",
                        tint = Color.Black,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        // Sombra degradada inferior con controles de reproductor (0:00 / 0:06 + barra deslizante)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.55f),
                            Color.Black.copy(alpha = 0.88f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { isPlaying = !isPlaying }
                    )
                    Text(
                        text = "0:0$currentSec / 0:06",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Ampliar",
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { isExpandedHeight = !isExpandedHeight }
                    )
                    if (onOpenVideoDemoClick != null) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Más opciones",
                            tint = Color.White,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onOpenVideoDemoClick() }
                        )
                    }
                }
            }

            // Barra de progreso blanca con círculo indicador (scrubber de la Captura 4)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            ) {
                val trackY = size.height / 2f
                // Pista gris clara
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(6f, trackY),
                    end = Offset(size.width - 6f, trackY),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val thumbX = 6f + (size.width - 12f) * scrubberFraction
                // Tramo recorrido en blanco
                drawLine(
                    color = Color.White,
                    start = Offset(6f, trackY),
                    end = Offset(thumbX, trackY),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Punto circular blanco
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = Offset(thumbX, trackY)
                )
            }
        }
    }
}

/**
 * Miniatura Anatómica Animada sobre Fondo Blanco para las filas de "Resumen sesión" (Captura 5)
 * y el listado del catálogo de ejercicios.
 */
@Composable
fun ExerciseAnatomicalThumbnail(
    exerciseId: Long,
    exerciseName: String,
    patternCode: String = "",
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ThumbnailLoop_$exerciseId")
    val repProgress by transition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ThumbRep"
    )
    val continuousAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ThumbAngle"
    )

    val resolvedPattern = resolveMovementPattern(exerciseId, exerciseName, patternCode)

    val context = LocalContext.current
    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
    val assetUri = "file:///android_asset/exercises/ex_${exerciseId}.gif"
    val drawableFallback = getExercise3dDrawableRes(exerciseId, exerciseName)
    val thumbRequest = remember(exerciseId, drawableFallback) {
        ImageRequest.Builder(context)
            .data(assetUri)
            .placeholder(drawableFallback)
            .error(drawableFallback)
            .fallback(drawableFallback)
            .crossfade(false)
            .build()
    }

    Box(
        modifier = modifier
            .background(Color.White)
            .padding(2.dp)
    ) {
        AsyncImage(
            model = thumbRequest,
            imageLoader = imageLoader,
            contentDescription = exerciseName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun DrawScope.drawExercisePatternOnCanvas(
    resolvedPattern: String,
    repProgress: Float,
    continuousAngle: Float
) {
    when (resolvedPattern) {
        "BENCH_PRESS" -> drawBenchPressAnimation(repProgress, inclineDeg = 0f)
        "INCLINE_PRESS" -> drawBenchPressAnimation(repProgress, inclineDeg = 28f)
        "CHEST_FLY" -> drawChestFlyAnimation(repProgress)
        "DIP_PUSHUP" -> drawDipsAnimation(repProgress)
        "PUSH_UP" -> drawPushUpAnimation(repProgress)
        "BARBELL_ROW", "ROW" -> drawBarbellRowAnimation(repProgress)
        "LAT_PULLDOWN" -> drawLatPulldownAnimation(repProgress)
        "PULL_UP" -> drawPullUpAnimation(repProgress)
        "SEATED_ROW" -> drawSeatedCableRowAnimation(repProgress)
        "GOBLET_SQUAT", "SQUAT" -> drawGobletSquatAnimation(repProgress)
        "BACK_SQUAT" -> drawBackSquatAnimation(repProgress)
        "SEATED_LEG_CURL" -> drawSeatedLegCurlAnimation(repProgress)
        "LYING_LEG_CURL" -> drawLyingLegCurlAnimation(repProgress)
        "LEG_EXTENSION" -> drawLegExtensionAnimation(repProgress)
        "LEG_PRESS" -> drawLegPressAnimation(repProgress)
        "ROMANIAN_DEADLIFT", "DEADLIFT_RDL" -> drawRomanianDeadliftAnimation(repProgress)
        "LUNGE" -> drawBulgarianLungeAnimation(repProgress)
        "HIP_THRUST" -> drawHipThrustAnimation(repProgress)
        "CALF_RAISE" -> drawCalfRaiseAnimation(repProgress)
        "OVERHEAD_PRESS" -> drawOverheadPressAnimation(repProgress, withSquat = false)
        "THRUSTER" -> drawOverheadPressAnimation(repProgress, withSquat = true)
        "LATERAL_RAISE" -> drawLateralRaiseAnimation(repProgress)
        "BICEP_CURL" -> drawBicepCurlAnimation(repProgress)
        "TRICEP_PUSHDOWN", "TRICEP_EXTENSION" -> drawTricepPushdownAnimation(repProgress)
        "CORE_PLANK", "PLANK_CORE" -> drawPlankAnimation(repProgress)
        "AB_WHEEL" -> drawAbWheelAnimation(repProgress)
        "CRUNCH" -> drawCrunchAnimation(repProgress)
        "MOUNTAIN_CLIMBER" -> drawMountainClimberAnimation(continuousAngle)
        "KETTLEBELL_SWING" -> drawKettlebellSwingAnimation(repProgress)
        "MOBILITY_STRETCH" -> drawQuadrupedLatStretchAnimation(repProgress)
        "BURPEE", "BURPEE_HIIT", "JUMPING_JACK" -> drawJumpingJackBurpeeAnimation(repProgress)
        "ELLIPTICAL" -> drawEllipticalAnimation(continuousAngle)
        "CYCLING" -> drawCyclingAnimation(continuousAngle)
        "ROWER" -> drawRowerCardioAnimation(repProgress)
        "SKIERG" -> drawSkiErgAnimation(repProgress)
        else -> drawTreadmillRunningAnimation(continuousAngle)
    }
}

private fun resolveMovementPattern(
    exerciseId: Long,
    exerciseName: String,
    patternCode: String
): String {
    val name = exerciseName.lowercase()
    return when {
        exerciseId == 127L || (name.contains("calentamiento") && !name.contains("barra") && !name.contains("aproximación") && !name.contains("aproximacion")) || name.contains("elíptica") || name.contains("eliptica") -> "ELLIPTICAL"
        name.contains("estiramiento") || name.contains("movilidad") || name.contains("cuadrupedia") || name.contains("gato") || name.contains("dislocacion") || patternCode == "MOBILITY_STRETCH" -> "MOBILITY_STRETCH"
        name.contains("kettlebell") || name.contains("swing") || name.contains("balanceo") -> "KETTLEBELL_SWING"
        // Curl femoral sentado vs tumbado
        name.contains("femoral sentado") || name.contains("curl sentado") -> "SEATED_LEG_CURL"
        name.contains("femoral tumbado") || name.contains("femoral acostado") || name.contains("femoral") || name.contains("isquio") -> "LYING_LEG_CURL"
        name.contains("extensión de cuádriceps") || name.contains("extension de cuadriceps") || name.contains("sillón") || name.contains("sillon") -> "LEG_EXTENSION"
        name.contains("prensa") -> "LEG_PRESS"
        name.contains("inclinado") -> "INCLINE_PRESS"
        name.contains("apertura") || name.contains("fly") || name.contains("pec deck") || name.contains("cruce") -> "CHEST_FLY"
        name.contains("fondo") || name.contains("dip") -> "DIP_PUSHUP"
        name.contains("flexion") || name.contains("push") -> "PUSH_UP"
        name.contains("banca") || name.contains("francés") || name.contains("press pecho") -> "BENCH_PRESS"
        name.contains("jalón") || name.contains("pulldown") || name.contains("pull-over") -> "LAT_PULLDOWN"
        name.contains("dominada") || name.contains("colgado") -> "PULL_UP"
        name.contains("polea baja") || name.contains("gironda") || name.contains("face pull") -> "SEATED_ROW"
        name.contains("remo") && !name.contains("indoor") && !name.contains("ergómetro") -> "BARBELL_ROW"
        name.contains("rumano") || name.contains("peso muerto") || name.contains("buenos días") -> "ROMANIAN_DEADLIFT"
        name.contains("zancada") || name.contains("búlgara") || name.contains("step-up") -> "LUNGE"
        name.contains("hip thrust") || name.contains("glúteo") || name.contains("patada") || name.contains("abducción") -> "HIP_THRUST"
        name.contains("gemelo") || name.contains("sóleo") -> "CALF_RAISE"
        name.contains("goblet") || name.contains("sissy") -> "GOBLET_SQUAT"
        name.contains("sentadilla") || name.contains("hack") -> "BACK_SQUAT"
        name.contains("thruster") || name.contains("wall ball") -> "THRUSTER"
        name.contains("militar") || name.contains("arnold") || name.contains("hombro") -> "OVERHEAD_PRESS"
        name.contains("lateral") || name.contains("pájaro") || name.contains("frontal") || name.contains("encogimiento") -> "LATERAL_RAISE"
        name.contains("bíceps") || name.contains("biceps") || name.contains("martillo") || name.contains("predicador") -> "BICEP_CURL"
        name.contains("tríceps") || name.contains("triceps") || name.contains("cuerda") || name.contains("katana") -> "TRICEP_PUSHDOWN"
        name.contains("rueda") || name.contains("rollout") || patternCode == "AB_WHEEL" -> "AB_WHEEL"
        name.contains("plancha") || name.contains("plank") || name.contains("pallof") -> "CORE_PLANK"
        name.contains("crunch") || name.contains("abdom") || name.contains("sit-up") || name.contains("russian") || name.contains("leñador") -> "CRUNCH"
        name.contains("climber") || name.contains("escalador") || name.contains("sprint") -> "MOUNTAIN_CLIMBER"
        name.contains("burpee") || name.contains("jumping") || name.contains("box jump") || name.contains("comba") || name.contains("battle") -> "BURPEE"
        name.contains("elíptica") || name.contains("escaladora") -> "ELLIPTICAL"
        name.contains("bici") || name.contains("spinning") || name.contains("airbike") -> "CYCLING"
        name.contains("skierg") || name.contains("esquí") || name.contains("esqui") || name.contains("ski") || patternCode == "SKIERG" -> "SKIERG"
        name.contains("indoor") || name.contains("ergómetro") -> "ROWER"
        name.contains("cinta") || name.contains("carrera") -> "TREADMILL"
        patternCode.isNotBlank() && !patternCode.startsWith("lottie/") -> patternCode
        else -> "GOBLET_SQUAT"
    }
}

/**
 * Dibuja un segmento anatómico realista (piel + vientre muscular rojo anatómico #D32F2F cuando es el músculo objetivo)
 * sobre fondo blanco, idéntico al estilo de las capturas 4 y 5.
 */
private fun DrawScope.drawAnatomicalLimb(
    start: Offset,
    end: Offset,
    thickness: Float,
    color: Color = SkinToneColor,
    isTargetMuscle: Boolean = false,
    isClothingSegment: Boolean = false
) {
    val baseLimbColor = when {
        isClothingSegment -> SportswearBlack
        else -> SkinToneColor
    }

    // Contorno suave de piel/sombra
    drawLine(
        color = if (isClothingSegment) SportswearBlack else SkinShadowColor,
        start = start,
        end = end,
        strokeWidth = thickness + 2.5f,
        cap = StrokeCap.Round
    )

    // Segmento base de piel o ropa deportiva negra
    drawLine(
        color = baseLimbColor,
        start = start,
        end = end,
        strokeWidth = thickness,
        cap = StrokeCap.Round
    )

    // Si es el músculo trabajado, superponemos el vientre muscular en rojo anatómico (#D32F2F)
    if (isTargetMuscle) {
        val midStart = Offset(
            start.x + (end.x - start.x) * 0.16f,
            start.y + (end.y - start.y) * 0.16f
        )
        val midEnd = Offset(
            start.x + (end.x - start.x) * 0.84f,
            start.y + (end.y - start.y) * 0.84f
        )
        drawLine(
            color = MuscleDeepRedColor,
            start = midStart,
            end = midEnd,
            strokeWidth = thickness * 0.92f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = MuscleRedColor,
            start = midStart,
            end = midEnd,
            strokeWidth = thickness * 0.72f,
            cap = StrokeCap.Round
        )
    }

    // Articulación suave
    drawCircle(color = SkinToneColor, radius = thickness * 0.36f, center = end)
}

private fun DrawScope.drawAnatomicalHead(center: Offset, radius: Float = 12.5f) {
    // Cabello / moño deportivo negro (como en las capturas 4 y 5)
    drawCircle(
        color = SportswearBlack,
        radius = radius * 0.45f,
        center = Offset(center.x - radius * 0.75f, center.y - radius * 0.45f)
    )
    // Sombra cabeza
    drawCircle(color = SkinShadowColor, radius = radius + 1.2f, center = center)
    // Piel cabeza
    drawCircle(color = SkinToneColor, radius = radius, center = center)
    // Casquete superior de pelo
    drawArc(
        color = SportswearBlack,
        startAngle = 165f,
        sweepAngle = 190f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f)
    )
}

private fun DrawScope.drawAthleticShorts(hip: Offset, radius: Float = 11f) {
    drawCircle(color = SportswearBlack, radius = radius, center = hip)
}

/**
 * 1 & 2. Press de Banca Plano / Inclinado (30°).
 */
private fun DrawScope.drawBenchPressAnimation(t: Float, inclineDeg: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    val benchY = size.height * 0.62f

    // Suelo sutil
    drawLine(EquipmentLightGray, Offset(size.width * 0.1f, floorY), Offset(size.width * 0.9f, floorY), strokeWidth = 2.5f)

    val rad = (inclineDeg * PI / 180f).toFloat()
    val hip = Offset(cx + 35f, benchY - 10f)
    val shoulder = Offset(
        hip.x - cos(rad) * 86f,
        hip.y - sin(rad) * 86f
    )
    val head = Offset(
        shoulder.x - cos(rad) * 24f,
        shoulder.y - sin(rad) * 24f - 3f
    )

    // Estructura metálica del banco
    drawLine(
        color = EquipmentDarkGray,
        start = Offset(head.x - 10f, head.y + 12f),
        end = Offset(hip.x + 22f, hip.y + 10f),
        strokeWidth = 10f,
        cap = StrokeCap.Round
    )
    drawLine(EquipmentLightGray, Offset(shoulder.x, shoulder.y + 12f), Offset(shoulder.x, floorY), strokeWidth = 5f)
    drawLine(EquipmentLightGray, Offset(hip.x + 10f, hip.y + 10f), Offset(hip.x + 10f, floorY), strokeWidth = 5f)

    // Piernas apoyadas
    val knee = Offset(hip.x + 40f, hip.y + 4f)
    val foot = Offset(hip.x + 46f, floorY - 2f)
    drawAnatomicalLimb(hip, knee, 12f, isClothingSegment = true)
    drawAnatomicalLimb(knee, foot, 10f)

    // Torso con Pectoral Mayor en rojo anatómico
    drawAnatomicalLimb(shoulder, hip, 16f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)

    // Brazo empujando verticalmente
    val handY = (shoulder.y - 16f) - (t * 64f)
    val elbowX = shoulder.x + 18f * (1f - t)
    val elbowY = (shoulder.y + 20f) - (t * 40f)
    val elbow = Offset(elbowX, elbowY)
    val hand = Offset(shoulder.x + 2f, handY)

    drawAnatomicalLimb(shoulder, elbow, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, hand, 9f, isTargetMuscle = true)

    // Barra y discos negros
    drawRoundRect(
        color = EquipmentDarkGray,
        topLeft = Offset(hand.x - 22f, hand.y - 7f),
        size = Size(44f, 14f),
        cornerRadius = CornerRadius(4f, 4f)
    )
}

/**
 * 3. Aperturas Pectorales (Chest Fly).
 */
private fun DrawScope.drawChestFlyAnimation(t: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.56f)
    drawRoundRect(
        color = EquipmentLightGray,
        topLeft = Offset(center.x - 20f, center.y - 52f),
        size = Size(40f, 104f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawAnatomicalHead(Offset(center.x, center.y - 38f), 13f)
    // Torso con pectorales en rojo
    drawCircle(MuscleRedColor, radius = 21f, center = center)

    val spreadAngle = (1f - t) * 1.15f
    val armReach = 70f
    val leftShoulder = Offset(center.x - 19f, center.y - 6f)
    val rightShoulder = Offset(center.x + 19f, center.y - 6f)

    val leftHand = Offset(
        leftShoulder.x - sin(spreadAngle) * armReach,
        leftShoulder.y - cos(spreadAngle) * armReach
    )
    val rightHand = Offset(
        rightShoulder.x + sin(spreadAngle) * armReach,
        rightShoulder.y - cos(spreadAngle) * armReach
    )
    val leftElbow = Offset((leftShoulder.x + leftHand.x) * 0.5f - 12f, (leftShoulder.y + leftHand.y) * 0.5f + 10f)
    val rightElbow = Offset((rightShoulder.x + rightHand.x) * 0.5f + 12f, (rightShoulder.y + rightHand.y) * 0.5f + 10f)

    drawAnatomicalLimb(leftShoulder, leftElbow, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(leftElbow, leftHand, 9f)
    drawAnatomicalLimb(rightShoulder, rightElbow, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(rightElbow, rightHand, 9f)

    drawCircle(EquipmentDarkGray, radius = 9f, center = leftHand)
    drawCircle(EquipmentDarkGray, radius = 9f, center = rightHand)
}

/**
 * 4. Fondos en Paralelas (Dips).
 */
private fun DrawScope.drawDipsAnimation(t: Float) {
    val cx = size.width * 0.5f
    val barY = size.height * 0.50f
    drawLine(EquipmentDarkGray, Offset(cx - 52f, barY), Offset(cx + 52f, barY), strokeWidth = 7f, cap = StrokeCap.Round)
    drawLine(EquipmentLightGray, Offset(cx - 42f, barY), Offset(cx - 42f, size.height * 0.84f), strokeWidth = 5f)
    drawLine(EquipmentLightGray, Offset(cx + 42f, barY), Offset(cx + 42f, size.height * 0.84f), strokeWidth = 5f)

    val dipOffset = (1f - t) * 32f
    val hand = Offset(cx, barY)
    val shoulder = Offset(cx + 8f, barY - 34f + dipOffset)
    val elbow = Offset(cx - 16f * (1f - t) - 6f, (hand.y + shoulder.y) * 0.5f - 6f)
    val hip = Offset(cx - 10f, shoulder.y + 50f)
    val knee = Offset(hip.x - 6f, hip.y + 36f)
    val foot = Offset(knee.x - 14f, knee.y + 20f)
    val head = Offset(shoulder.x + 6f, shoulder.y - 18f)

    drawAnatomicalLimb(hip, knee, 11f, isClothingSegment = true)
    drawAnatomicalLimb(knee, foot, 9f)
    drawAnatomicalLimb(shoulder, hip, 15f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, elbow, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, hand, 9f, isTargetMuscle = true)
}

/**
 * 5. Flexiones Atléticas (Push-Ups).
 */
private fun DrawScope.drawPushUpAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.78f
    drawLine(EquipmentLightGray, Offset(size.width * 0.12f, floorY), Offset(size.width * 0.88f, floorY), strokeWidth = 3f)

    val foot = Offset(cx - 84f, floorY - 4f)
    val shoulderHeight = 20f + t * 42f
    val shoulder = Offset(cx + 50f, floorY - shoulderHeight)
    val hip = Offset((foot.x + shoulder.x) * 0.5f, (foot.y + shoulder.y) * 0.5f)
    val head = Offset(shoulder.x + 18f, shoulder.y - 8f)
    val hand = Offset(cx + 52f, floorY - 4f)
    val elbow = Offset(cx + 34f - (1f - t) * 14f, (shoulder.y + hand.y) * 0.5f)

    drawAnatomicalLimb(foot, hip, 11f)
    drawAnatomicalLimb(hip, shoulder, 15f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 11.5f)
    drawAnatomicalLimb(shoulder, elbow, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, hand, 9f)
}

/**
 * 6. Remo con Barra Prono / Serrucho.
 */
private fun DrawScope.drawBarbellRowAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f
    drawLine(EquipmentLightGray, Offset(size.width * 0.15f, floorY), Offset(size.width * 0.85f, floorY), strokeWidth = 3f)

    val ankle = Offset(cx - 10f, floorY - 4f)
    val knee = Offset(cx + 12f, floorY - 42f)
    val hip = Offset(cx - 26f, floorY - 80f)
    val shoulder = Offset(cx + 24f, hip.y - 34f)
    val head = Offset(shoulder.x + 16f, shoulder.y - 10f)

    drawAnatomicalLimb(ankle, knee, 10f)
    drawAnatomicalLimb(knee, hip, 12f, isClothingSegment = true)
    drawAnatomicalLimb(hip, shoulder, 16f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)

    val handX = shoulder.x + 6f - (t * 22f)
    val handY = (shoulder.y + 58f) - (t * 36f)
    val elbowX = shoulder.x - (t * 26f)
    val elbowY = shoulder.y + 28f - (t * 22f)

    drawAnatomicalLimb(shoulder, Offset(elbowX, elbowY), 10f, isTargetMuscle = true)
    drawAnatomicalLimb(Offset(elbowX, elbowY), Offset(handX, handY), 9f)

    drawCircle(EquipmentDarkGray, radius = 15f, center = Offset(handX, handY))
    drawCircle(Color.White, radius = 4f, center = Offset(handX, handY))
}

/**
 * 7. Jalón al Pecho en Polea Alta (Lat Pulldown).
 * Representación biomecánicamente realista:
 * - Torre con placas, polea superior y cable.
 * - Asiento con rodillos acolchados donde los muslos quedan fijados.
 * - Barra ancha dorsal (wide curved lat bar) sujeta con ambas manos.
 * - Descenso fluido hasta la parte alta del esternón/clavículas,
 *   con retracción escapular y activación del dorsal ancho (lats) en rojo vivo.
 */
private fun DrawScope.drawLatPulldownAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f

    // Suelo
    drawLine(EquipmentLightGray, Offset(size.width * 0.08f, floorY), Offset(size.width * 0.92f, floorY), strokeWidth = 3f)

    // Máquina: Torre de carga a la derecha
    val towerX = cx + 70f
    val topPulley = Offset(cx + 15f, size.height * 0.12f)
    // Columna vertical y brazo superior inclinado hacia el atleta
    drawLine(EquipmentDarkGray, Offset(towerX, floorY), Offset(towerX, topPulley.y), strokeWidth = 7f)
    drawLine(EquipmentDarkGray, Offset(towerX, topPulley.y), topPulley, strokeWidth = 5f)
    // Rueda de la polea en la cima
    drawCircle(EquipmentLightGray, radius = 6f, center = topPulley)
    drawCircle(Color.Black, radius = 2.5f, center = topPulley)

    // Asiento (banco acolchado horizontal con poste de suelo)
    val seatY = floorY - 36f
    drawLine(EquipmentDarkGray, Offset(cx - 20f, floorY), Offset(cx - 20f, seatY), strokeWidth = 5f)
    drawRoundRect(
        color = Color(0xFF333333),
        topLeft = Offset(cx - 42f, seatY - 5f),
        size = androidx.compose.ui.geometry.Size(40f, 8f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
    )

    // Rodillos fijadores de muslos (Thigh hold-down pads)
    val padPos = Offset(cx + 8f, seatY - 14f)
    drawLine(EquipmentDarkGray, Offset(cx + 8f, floorY), padPos, strokeWidth = 4f)
    drawCircle(Color(0xFF222222), radius = 7f, center = padPos)

    // Atleta sentado:
    // Cadera en el asiento
    val hip = Offset(cx - 24f, seatY - 6f)
    // Rodilla debajo del rodillo fijador
    val knee = Offset(cx + 6f, seatY - 6f)
    val foot = Offset(cx + 6f, floorY - 3f)

    // Tronco con ligera inclinación biomecánica hacia atrás (~12°)
    val shoulder = Offset(cx - 30f, hip.y - 48f)
    val head = Offset(shoulder.x + 2f, shoulder.y - 16f)

    // Recorrido de la barra dorsal (t = 0 brazos arriba en extensión, t = 1 barra en clavículas)
    val barStartY = topPulley.y + 18f
    val barEndY = shoulder.y + 6f
    val currentBarY = barStartY + t * (barEndY - barStartY)
    val barCenterX = cx - 4f
    val barCenter = Offset(barCenterX, currentBarY)

    // Cable de acero que baja desde la polea hasta el centro de la barra
    drawLine(EquipmentLightGray, topPulley, barCenter, strokeWidth = 2.5f)

    // Barra ancha dorsal curvada (wide lat pulldown bar)
    val barHalfWidth = 36f
    val leftGrip = Offset(barCenterX - barHalfWidth, currentBarY - 3f + t * 4f)
    val rightGrip = Offset(barCenterX + barHalfWidth, currentBarY - 3f + t * 4f)
    // Barra principal con extremos ligeramente inclinados hacia abajo
    drawLine(
        color = EquipmentDarkGray,
        start = Offset(leftGrip.x - 6f, leftGrip.y + 6f),
        end = leftGrip,
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = EquipmentDarkGray,
        start = leftGrip,
        end = rightGrip,
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = EquipmentDarkGray,
        start = rightGrip,
        end = Offset(rightGrip.x + 6f, rightGrip.y + 6f),
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )

    // Piernas del atleta
    drawAnatomicalLimb(hip, knee, 13f, isClothingSegment = true)
    drawAnatomicalLimb(knee, foot, 11f)
    drawAthleticShorts(hip, 12f)

    // Tronco y espalda dorsal (resaltado en rojo anatómico #D32F2F que se ilumina con la tracción)
    drawAnatomicalLimb(hip, shoulder, 16f, isTargetMuscle = true)
    drawAnatomicalHead(head, 12f)

    // Brazos tirando de la barra:
    // A t=0, codos abiertos altos hacia la barra; a t=1, codos bajando al costado del torso
    val elbowX = shoulder.x - 8f + (1f - t) * 6f
    val elbowY = shoulder.y + 12f + t * 26f
    val elbow = Offset(elbowX, elbowY)

    // Brazo y antebrazo
    drawAnatomicalLimb(shoulder, elbow, 11f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, barCenter, 9.5f)

    // Manos sujetando la barra
    drawCircle(Color(0xFFE0BB9B), radius = 4f, center = Offset(barCenter.x - 14f, barCenter.y))
    drawCircle(Color(0xFFE0BB9B), radius = 4f, center = Offset(barCenter.x + 14f, barCenter.y))
}

/**
 * 8. Dominadas Pronas (Pull-Ups).
 */
private fun DrawScope.drawPullUpAnimation(t: Float) {
    val cx = size.width * 0.5f
    val barY = size.height * 0.22f
    drawLine(EquipmentDarkGray, Offset(cx - 58f, barY), Offset(cx + 58f, barY), strokeWidth = 6f, cap = StrokeCap.Round)

    val pullOffset = (1f - t) * 42f
    val handL = Offset(cx - 26f, barY)
    val handR = Offset(cx + 26f, barY)
    val shoulderY = barY + 12f + pullOffset
    val shoulderL = Offset(cx - 16f, shoulderY)
    val shoulderR = Offset(cx + 16f, shoulderY)
    val head = Offset(cx, shoulderY - 16f)
    val hip = Offset(cx, shoulderY + 50f)
    val foot = Offset(cx, hip.y + 48f)

    val elbowL = Offset(cx - 30f, (barY + shoulderY) * 0.5f + 10f * (1f - t))
    val elbowR = Offset(cx + 30f, (barY + shoulderY) * 0.5f + 10f * (1f - t))

    drawAnatomicalLimb(hip, foot, 12f)
    drawAnatomicalLimb(Offset(cx, shoulderY), hip, 17f, isTargetMuscle = true)
    drawAthleticShorts(hip, 12f)
    drawAnatomicalHead(head, 12f)

    drawAnatomicalLimb(shoulderL, elbowL, 9f, isTargetMuscle = true)
    drawAnatomicalLimb(elbowL, handL, 8f)
    drawAnatomicalLimb(shoulderR, elbowR, 9f, isTargetMuscle = true)
    drawAnatomicalLimb(elbowR, handR, 8f)
}

/**
 * 9. Remo Sentado en Polea Baja.
 */
private fun DrawScope.drawSeatedCableRowAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.78f
    drawLine(EquipmentLightGray, Offset(cx - 82f, floorY), Offset(cx + 82f, floorY), strokeWidth = 4f)

    val pulley = Offset(cx + 72f, floorY - 26f)
    val hip = Offset(cx - 34f, floorY - 12f)
    val knee = Offset(cx + 4f, floorY - 18f)
    val foot = Offset(cx + 42f, floorY - 10f)
    val shoulder = Offset(hip.x - 4f * t + 6f * (1f - t), hip.y - 52f)
    val head = Offset(shoulder.x, shoulder.y - 18f)

    val handle = Offset(shoulder.x + (1f - t) * 44f + 8f, shoulder.y + 22f)
    val elbow = Offset(handle.x - 20f * t, handle.y + 6f)

    drawLine(EquipmentDarkGray, pulley, handle, strokeWidth = 2.5f)
    drawAnatomicalLimb(hip, knee, 11f, isClothingSegment = true)
    drawAnatomicalLimb(knee, foot, 10f)
    drawAnatomicalLimb(hip, shoulder, 16f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, elbow, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, handle, 9f)
}

/**
 * 10. Sentadilla Goblet Profunda.
 */
private fun DrawScope.drawGobletSquatAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f
    drawLine(EquipmentLightGray, Offset(size.width * 0.2f, floorY), Offset(size.width * 0.8f, floorY), strokeWidth = 3f)

    val squatDepth = (1f - t) * 46f
    val ankle = Offset(cx, floorY - 4f)
    val knee = Offset(cx + 24f * (1f - t) + 6f, floorY - 42f + squatDepth * 0.35f)
    val hip = Offset(cx - 22f * (1f - t), floorY - 84f + squatDepth)
    val shoulder = Offset(cx + 8f, hip.y - 50f)
    val head = Offset(shoulder.x + 4f, shoulder.y - 18f)

    drawAnatomicalLimb(ankle, knee, 11f)
    drawAnatomicalLimb(knee, hip, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)

    val elbow = Offset(shoulder.x + 18f, shoulder.y + 22f)
    val hands = Offset(shoulder.x + 24f, shoulder.y + 4f)
    drawAnatomicalLimb(shoulder, elbow, 9f)
    drawAnatomicalLimb(elbow, hands, 8f)
    drawCircle(EquipmentDarkGray, radius = 11f, center = Offset(hands.x + 6f, hands.y))
}

/**
 * 11. Sentadilla Trasera con Barra Olímpica.
 */
private fun DrawScope.drawBackSquatAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f
    drawLine(EquipmentLightGray, Offset(size.width * 0.2f, floorY), Offset(size.width * 0.8f, floorY), strokeWidth = 3f)

    val squatDepth = (1f - t) * 48f
    val ankle = Offset(cx, floorY - 4f)
    val knee = Offset(cx + 26f * (1f - t) + 4f, floorY - 42f + squatDepth * 0.35f)
    val hip = Offset(cx - 24f * (1f - t), floorY - 84f + squatDepth)
    val shoulder = Offset(cx + 6f, hip.y - 50f)
    val head = Offset(shoulder.x + 4f, shoulder.y - 18f)

    drawAnatomicalLimb(ankle, knee, 11f)
    drawAnatomicalLimb(knee, hip, 15f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalHead(head, 12f)

    drawCircle(EquipmentDarkGray, radius = 15f, center = shoulder)
    drawCircle(Color.White, radius = 4.5f, center = shoulder)
}

/**
 * 11b. Curl Femoral Sentado en Máquina (Isquiosurales - flexión de rodilla hacia abajo/atrás en sillón de máquina con rodillo).
 */
private fun DrawScope.drawSeatedLegCurlAnimation(t: Float) {
    val cx = size.width * 0.48f
    val floorY = size.height * 0.82f
    drawLine(EquipmentLightGray, Offset(size.width * 0.15f, floorY), Offset(size.width * 0.85f, floorY), strokeWidth = 3f)

    // Estructura de la máquina (asiento y respaldo a 90°-100°)
    val seatBackTop = Offset(cx - 36f, floorY - 96f)
    val seatCorner = Offset(cx - 32f, floorY - 38f)
    val seatFront = Offset(cx + 20f, floorY - 38f)
    drawLine(EquipmentDarkGray, seatBackTop, seatCorner, strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(EquipmentDarkGray, seatCorner, seatFront, strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(EquipmentLightGray, seatCorner, Offset(seatCorner.x, floorY), strokeWidth = 5f)
    drawLine(EquipmentLightGray, seatFront, Offset(seatFront.x, floorY), strokeWidth = 5f)

    // Atleta sentado
    val hip = Offset(cx - 24f, floorY - 48f)
    val shoulder = Offset(cx - 28f, floorY - 92f)
    val head = Offset(shoulder.x - 2f, shoulder.y - 18f)
    val knee = Offset(cx + 22f, floorY - 48f)

    // Cojín fijador sobre los muslos (almohadilla superior fija)
    drawRoundRect(
        color = EquipmentDarkGray,
        topLeft = Offset(knee.x - 22f, knee.y - 18f),
        size = Size(26f, 10f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // Movimiento: rodilla flexiona llevando el rodillo desde casi horizontal (extensión t=0) hacia atrás bajo el asiento (flexión t=1)
    val curlAngle = (0.05f + t * 0.55f) * PI.toFloat() // de ~10° a ~100° hacia abajo/atrás
    val shinLength = 46f
    val ankle = Offset(
        knee.x + cos(curlAngle) * shinLength * 0.5f - sin(curlAngle) * shinLength * 0.3f,
        knee.y + sin(curlAngle) * shinLength
    )

    // Muslo horizontal apoyado con isquiotibiales en rojo anatómico (#D32F2F)
    drawAnatomicalLimb(hip, knee, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, ankle, 11f, isTargetMuscle = false)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalHead(head, 12f)

    // Manos sujetando las empuñaduras del asiento
    val hand = Offset(hip.x + 16f, hip.y + 4f)
    drawAnatomicalLimb(shoulder, hand, 9f)

    // Rodillo móvil acolchado detrás del tendón de Aquiles
    drawCircle(EquipmentDarkGray, radius = 9f, center = ankle)
    drawCircle(Color.White, radius = 3f, center = ankle)
}

/**
 * 11c. Curl Femoral Tumbado en Máquina (Isquiosurales - boca abajo en banco inclinado curvando talones hacia glúteos).
 */
private fun DrawScope.drawLyingLegCurlAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    drawLine(EquipmentLightGray, Offset(size.width * 0.12f, floorY), Offset(size.width * 0.88f, floorY), strokeWidth = 3f)

    // Banco en ángulo angulado para acomodar la cadera
    val benchHead = Offset(cx - 70f, floorY - 36f)
    val benchApex = Offset(cx - 10f, floorY - 44f)
    val benchKnee = Offset(cx + 45f, floorY - 40f)
    drawLine(EquipmentDarkGray, benchHead, benchApex, strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(EquipmentDarkGray, benchApex, benchKnee, strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(EquipmentLightGray, benchApex, Offset(benchApex.x, floorY), strokeWidth = 5f)

    // Atleta tumbado prono
    val hip = Offset(cx - 10f, floorY - 54f)
    val shoulder = Offset(cx - 56f, floorY - 48f)
    val head = Offset(shoulder.x - 16f, shoulder.y - 8f)
    val knee = Offset(cx + 42f, floorY - 50f)

    // Flexión de rodilla levantando talones hacia arriba/glúteo (de casi extendido t=0 a 90°-100° t=1)
    val flexDeg = 15f + t * 85f
    val rad = (flexDeg * PI / 180f).toFloat()
    val shinLen = 44f
    val ankle = Offset(
        knee.x - sin(rad) * shinLen * 0.45f + cos(rad) * shinLen * 0.1f,
        knee.y - sin(rad) * shinLen + (1f - t) * 36f
    )

    // Isquiotibiales en rojo anatómico vivo
    drawAnatomicalLimb(hip, knee, 13f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, ankle, 10f)
    drawAnatomicalLimb(shoulder, hip, 14f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 11.5f)

    // Brazos sujetando manerales frontales
    drawAnatomicalLimb(shoulder, Offset(shoulder.x - 10f, floorY - 40f), 8.5f)

    // Rodillo móvil detrás del tobillo
    drawCircle(EquipmentDarkGray, radius = 9f, center = ankle)
    drawCircle(Color.White, radius = 3f, center = ankle)
}

/**
 * 11d. Extensión de Cuádriceps en Máquina (Sillón - cuádriceps en rojo anatómico extendiendo piernas hacia el frente).
 */
private fun DrawScope.drawLegExtensionAnimation(t: Float) {
    val cx = size.width * 0.48f
    val floorY = size.height * 0.82f
    drawLine(EquipmentLightGray, Offset(size.width * 0.15f, floorY), Offset(size.width * 0.85f, floorY), strokeWidth = 3f)

    // Asiento y respaldo
    val seatBack = Offset(cx - 36f, floorY - 96f)
    val seatCorner = Offset(cx - 32f, floorY - 38f)
    val seatFront = Offset(cx + 18f, floorY - 38f)
    drawLine(EquipmentDarkGray, seatBack, seatCorner, strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(EquipmentDarkGray, seatCorner, seatFront, strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(EquipmentLightGray, seatCorner, Offset(seatCorner.x, floorY), strokeWidth = 5f)

    val hip = Offset(cx - 24f, floorY - 48f)
    val shoulder = Offset(cx - 28f, floorY - 92f)
    val head = Offset(shoulder.x - 2f, shoulder.y - 18f)
    val knee = Offset(cx + 20f, floorY - 48f)

    // Movimiento: extensión desde abajo (90° rodilla) hasta casi horizontal al frente
    val extAngle = (0.50f * PI - t * 0.44f * PI).toFloat()
    val shinLen = 46f
    val ankle = Offset(
        knee.x + cos(extAngle) * shinLen,
        knee.y + sin(extAngle) * shinLen
    )

    // Cuádriceps (frontal del muslo) en rojo anatómico brillante (#D32F2F)
    drawAnatomicalLimb(hip, knee, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, ankle, 11f)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalHead(head, 12f)

    val hand = Offset(hip.x + 14f, hip.y + 4f)
    drawAnatomicalLimb(shoulder, hand, 9f)

    // Rodillo sobre el empeine
    drawCircle(EquipmentDarkGray, radius = 9f, center = Offset(ankle.x + 2f, ankle.y - 4f))
}

/**
 * 11e. Prensa de Piernas Inclinada a 45° (Leg Press).
 */
private fun DrawScope.drawLegPressAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    drawLine(EquipmentLightGray, Offset(size.width * 0.12f, floorY), Offset(size.width * 0.88f, floorY), strokeWidth = 3f)

    // Riel a 45 grados y plataforma
    val railBottom = Offset(cx - 40f, floorY - 20f)
    val railTop = Offset(cx + 60f, floorY - 110f)
    drawLine(EquipmentLightGray, railBottom, railTop, strokeWidth = 7f)

    // Asiento reclinado
    val hip = Offset(cx - 46f, floorY - 44f)
    val shoulder = Offset(cx - 74f, floorY - 68f)
    val head = Offset(shoulder.x - 14f, shoulder.y - 12f)
    drawLine(EquipmentDarkGray, Offset(shoulder.x - 6f, shoulder.y), Offset(hip.x + 4f, hip.y + 10f), strokeWidth = 9f, cap = StrokeCap.Round)

    // Desplazamiento del trineo / plataforma (empuje desde flexión t=0 hasta extensión t=1)
    val sledDist = 20f + t * 40f
    val foot = Offset(railBottom.x + sledDist * 0.7f + 20f, railBottom.y - sledDist * 0.7f - 10f)
    val knee = Offset(hip.x + 24f * (1f - t) + 18f, (hip.y + foot.y) * 0.5f - 18f)

    // Plataforma de la prensa
    drawLine(EquipmentDarkGray, Offset(foot.x - 8f, foot.y - 20f), Offset(foot.x + 12f, foot.y + 16f), strokeWidth = 8f, cap = StrokeCap.Round)

    drawAnatomicalLimb(hip, knee, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, foot, 12f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalHead(head, 12f)
}

/**
 * 12. Peso Muerto Rumano (RDL).
 */
private fun DrawScope.drawRomanianDeadliftAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f
    drawLine(EquipmentLightGray, Offset(size.width * 0.18f, floorY), Offset(size.width * 0.82f, floorY), strokeWidth = 3f)

    val hinge = 1f - t
    val ankle = Offset(cx - 10f, floorY - 4f)
    val knee = Offset(cx - 4f, floorY - 42f)
    val hip = Offset(cx - 32f * hinge - 8f, floorY - 82f + 10f * hinge)
    val shoulder = Offset(hip.x + 12f + 42f * hinge, hip.y - 50f + 36f * hinge)
    val head = Offset(shoulder.x + 14f * hinge, shoulder.y - 16f + 8f * hinge)
    val barPos = Offset(cx + 8f, hip.y + 12f + 38f * hinge)

    drawAnatomicalLimb(ankle, knee, 10f)
    drawAnatomicalLimb(knee, hip, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 15f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, barPos, 9f)
    drawCircle(EquipmentDarkGray, radius = 15f, center = barPos)
    drawCircle(Color.White, radius = 4f, center = barPos)
}

/**
 * 13. Zancadas Búlgaras (como en las miniaturas de pierna).
 */
private fun DrawScope.drawBulgarianLungeAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f
    drawLine(EquipmentLightGray, Offset(size.width * 0.15f, floorY), Offset(size.width * 0.85f, floorY), strokeWidth = 3f)

    val rearFoot = Offset(cx - 54f, floorY - 32f)
    drawRoundRect(
        color = EquipmentLightGray,
        topLeft = Offset(rearFoot.x - 16f, rearFoot.y),
        size = Size(28f, 32f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    val depth = (1f - t) * 34f
    val frontFoot = Offset(cx + 32f, floorY - 4f)
    val hip = Offset(cx - 2f, floorY - 82f + depth)
    val frontKnee = Offset(cx + 34f, hip.y + 12f)
    val rearKnee = Offset(cx - 22f, hip.y + 30f)
    val shoulder = Offset(hip.x + 4f, hip.y - 50f)
    val head = Offset(shoulder.x + 2f, shoulder.y - 18f)

    drawAnatomicalLimb(rearFoot, rearKnee, 9f)
    drawAnatomicalLimb(rearKnee, hip, 12f, isTargetMuscle = true)
    drawAnatomicalLimb(frontFoot, frontKnee, 10f)
    drawAnatomicalLimb(frontKnee, hip, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 14f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
}

/**
 * 14. Hip Thrust con Barra (Glúteo Mayor).
 */
private fun DrawScope.drawHipThrustAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f
    drawLine(EquipmentLightGray, Offset(size.width * 0.12f, floorY), Offset(size.width * 0.88f, floorY), strokeWidth = 3f)

    val shoulder = Offset(cx - 52f, floorY - 42f)
    drawRoundRect(
        color = EquipmentLightGray,
        topLeft = Offset(shoulder.x - 22f, shoulder.y + 4f),
        size = Size(34f, 38f),
        cornerRadius = CornerRadius(6f, 6f)
    )

    val hipY = (floorY - 14f) - (t * 30f)
    val hip = Offset(cx - 4f, hipY)
    val knee = Offset(cx + 44f, floorY - 42f)
    val foot = Offset(cx + 46f, floorY - 4f)
    val head = Offset(shoulder.x - 14f, shoulder.y - 8f)

    drawAnatomicalLimb(foot, knee, 10f)
    drawAnatomicalLimb(knee, hip, 14f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawCircle(MuscleRedColor, radius = 12f, center = hip)
    drawAnatomicalHead(head, 11.5f)
    drawCircle(EquipmentDarkGray, radius = 14f, center = Offset(hip.x, hip.y - 6f))
}

/**
 * 15. Elevación de Gemelos de Pie.
 */
private fun DrawScope.drawCalfRaiseAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    drawLine(EquipmentLightGray, Offset(size.width * 0.25f, floorY), Offset(size.width * 0.75f, floorY), strokeWidth = 3f)

    val lift = t * 20f
    val toe = Offset(cx + 12f, floorY - 4f)
    val ankle = Offset(cx - 4f, floorY - 8f - lift)
    val knee = Offset(cx, ankle.y - 40f)
    val hip = Offset(cx - 4f, knee.y - 42f)
    val shoulder = Offset(cx, hip.y - 50f)
    val head = Offset(cx, shoulder.y - 18f)

    drawAnatomicalLimb(toe, ankle, 9f)
    drawAnatomicalLimb(ankle, knee, 13f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, hip, 13f)
    drawAnatomicalLimb(hip, shoulder, 14f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
}

/**
 * 16. Press Militar / Thrusters.
 */
private fun DrawScope.drawOverheadPressAnimation(t: Float, withSquat: Boolean) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    drawLine(EquipmentLightGray, Offset(size.width * 0.2f, floorY), Offset(size.width * 0.8f, floorY), strokeWidth = 3f)

    val squatOffset = if (withSquat) (1f - t) * 32f else 0f
    val ankle = Offset(cx, floorY - 4f)
    val knee = Offset(cx + 12f * (if (withSquat) (1f - t) else 0.1f), floorY - 40f + squatOffset * 0.4f)
    val hip = Offset(cx - 10f * (if (withSquat) (1f - t) else 0.1f), floorY - 80f + squatOffset)
    val shoulder = Offset(cx, hip.y - 46f)
    val head = Offset(cx, shoulder.y - 18f)

    val handY = (shoulder.y - 6f) - (t * 50f)
    val elbowL = Offset(cx - 26f, shoulder.y + 12f * (1f - t) - 20f * t)
    val elbowR = Offset(cx + 26f, shoulder.y + 12f * (1f - t) - 20f * t)
    val handL = Offset(cx - 20f, handY)
    val handR = Offset(cx + 20f, handY)

    drawAnatomicalLimb(ankle, knee, 10f)
    drawAnatomicalLimb(knee, hip, 13f, isTargetMuscle = withSquat)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)

    drawAnatomicalLimb(Offset(cx - 14f, shoulder.y), elbowL, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(elbowL, handL, 8f)
    drawAnatomicalLimb(Offset(cx + 14f, shoulder.y), elbowR, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(elbowR, handR, 8f)

    drawCircle(EquipmentDarkGray, radius = 8f, center = handL)
    drawCircle(EquipmentDarkGray, radius = 8f, center = handR)
}

/**
 * 17. Elevaciones Laterales de Hombro.
 */
private fun DrawScope.drawLateralRaiseAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    val shoulderY = floorY - 118f
    val hipY = floorY - 68f

    drawAnatomicalLimb(Offset(cx - 11f, hipY), Offset(cx - 13f, floorY - 4f), 11f)
    drawAnatomicalLimb(Offset(cx + 11f, hipY), Offset(cx + 13f, floorY - 4f), 11f)
    drawAnatomicalLimb(Offset(cx, hipY), Offset(cx, shoulderY), 16f, isClothingSegment = true)
    drawAthleticShorts(Offset(cx, hipY), 12f)
    drawAnatomicalHead(Offset(cx, shoulderY - 18f), 12f)

    val angle = (0.15f + t * 0.82f) * (PI.toFloat() / 2f)
    val len = 50f
    val shL = Offset(cx - 15f, shoulderY)
    val shR = Offset(cx + 15f, shoulderY)
    val handL = Offset(shL.x - sin(angle) * len, shL.y + cos(angle) * len)
    val handR = Offset(shR.x + sin(angle) * len, shR.y + cos(angle) * len)

    drawCircle(MuscleRedColor, radius = 9f, center = shL)
    drawCircle(MuscleRedColor, radius = 9f, center = shR)
    drawAnatomicalLimb(shL, handL, 9f, isTargetMuscle = true)
    drawAnatomicalLimb(shR, handR, 9f, isTargetMuscle = true)
    drawCircle(EquipmentDarkGray, radius = 7f, center = handL)
    drawCircle(EquipmentDarkGray, radius = 7f, center = handR)
}

/**
 * 18. Curl de Bíceps.
 */
private fun DrawScope.drawBicepCurlAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    val hip = Offset(cx - 6f, floorY - 74f)
    val shoulder = Offset(cx - 4f, hip.y - 50f)
    val head = Offset(cx, shoulder.y - 18f)
    val elbow = Offset(shoulder.x + 4f, shoulder.y + 30f)

    val flexAngle = (-0.42f * PI + t * 0.82f * PI).toFloat()
    val hand = Offset(
        elbow.x + cos(flexAngle) * 32f,
        elbow.y - sin(flexAngle) * 32f
    )

    drawAnatomicalLimb(hip, Offset(cx - 4f, floorY - 4f), 12f)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, elbow, 11f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, hand, 9f)
    drawCircle(EquipmentDarkGray, radius = 10f, center = hand)
}

/**
 * 19. Extensión de Tríceps en Polea.
 */
private fun DrawScope.drawTricepPushdownAnimation(t: Float) {
    val cx = size.width * 0.46f
    val floorY = size.height * 0.82f
    val topPulley = Offset(cx + 44f, size.height * 0.16f)

    drawLine(EquipmentLightGray, Offset(topPulley.x + 14f, floorY), Offset(topPulley.x + 14f, topPulley.y), strokeWidth = 6f)
    drawLine(EquipmentLightGray, Offset(topPulley.x + 14f, topPulley.y), topPulley, strokeWidth = 6f)

    val hip = Offset(cx - 8f, floorY - 72f)
    val shoulder = Offset(cx, hip.y - 48f)
    val head = Offset(cx + 4f, shoulder.y - 18f)
    val elbow = Offset(shoulder.x + 6f, shoulder.y + 28f)

    val extAngle = (0.35f * PI - t * 0.72f * PI).toFloat()
    val hand = Offset(
        elbow.x + cos(extAngle) * 32f,
        elbow.y - sin(extAngle) * 32f
    )

    drawLine(EquipmentDarkGray, topPulley, hand, strokeWidth = 2.5f)
    drawAnatomicalLimb(hip, Offset(cx - 6f, floorY - 4f), 12f)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, elbow, 11f, isTargetMuscle = true)
    drawAnatomicalLimb(elbow, hand, 9f)
}

/**
 * 20. Plancha Abdominal RKC.
 */
private fun DrawScope.drawPlankAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.76f
    drawLine(EquipmentLightGray, Offset(size.width * 0.12f, floorY), Offset(size.width * 0.88f, floorY), strokeWidth = 3f)

    val breath = sin(t * PI.toFloat()) * 3f
    val foot = Offset(cx - 82f, floorY - 4f)
    val hip = Offset(cx - 12f, floorY - 32f - breath)
    val shoulder = Offset(cx + 48f, floorY - 36f - breath)
    val elbow = Offset(cx + 48f, floorY - 4f)
    val hand = Offset(cx + 72f, floorY - 4f)
    val head = Offset(shoulder.x + 18f, shoulder.y - 4f)

    drawAnatomicalLimb(foot, hip, 11f)
    drawAnatomicalLimb(hip, shoulder, 15f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 11.5f)
    drawAnatomicalLimb(shoulder, elbow, 9f)
    drawAnatomicalLimb(elbow, hand, 8f)
}

/**
 * 20B. Rueda Abdominal (Ab Wheel Rollout).
 * Movimiento realista de rodillas en colchoneta desplegando la rueda hacia delante
 * con extensión controlada del torso y activación máxima del recto abdominal.
 */
private fun DrawScope.drawAbWheelAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f

    // Suelo y colchoneta acolchada para rodillas
    drawLine(EquipmentLightGray, Offset(size.width * 0.08f, floorY), Offset(size.width * 0.92f, floorY), strokeWidth = 3f)
    drawRoundRect(
        color = Color(0xFF424242),
        topLeft = Offset(cx - 95f, floorY - 5f),
        size = androidx.compose.ui.geometry.Size(65f, 6f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
    )

    // Despliegue de la rueda hacia delante (de recogido a extensión casi horizontal)
    val wheelRadius = 15f
    val startWheelX = cx - 22f
    val maxWheelX = cx + 72f
    val currentWheelX = startWheelX + t * (maxWheelX - startWheelX)
    val wheelCenter = Offset(currentWheelX, floorY - wheelRadius)

    // Rodillas fijas en la colchoneta
    val knee = Offset(cx - 65f, floorY - 6f)
    val ankle = Offset(cx - 92f, floorY - 4f)

    // Cadera se desplaza hacia delante y desciende
    val hipX = cx - 48f + t * 30f
    val hipY = floorY - 42f + t * 24f
    val hip = Offset(hipX, hipY)

    // Hombro avanza acompañando los brazos hacia la rueda
    val shoulderX = hipX + 38f + t * 35f
    val shoulderY = floorY - 46f + t * 28f
    val shoulder = Offset(shoulderX, shoulderY)

    // Cabeza alineada con el tronco
    val head = Offset(shoulder.x + 14f, shoulder.y - 10f)

    // Manos sobre los mangos de la rueda
    val hand = Offset(wheelCenter.x, wheelCenter.y - 2f)
    val elbow = Offset((shoulder.x + hand.x) * 0.5f - 4f, (shoulder.y + hand.y) * 0.5f - 3f)

    // Piernas (pantorrilla apoyada y muslo hasta la cadera)
    drawAnatomicalLimb(ankle, knee, 10f)
    drawAnatomicalLimb(knee, hip, 13f)
    drawAthleticShorts(hip, 11f)

    // Torso con vientre abdominal en tensión (rojo anatómico que se intensifica)
    drawAnatomicalLimb(hip, shoulder, 16f, isTargetMuscle = true)
    drawAnatomicalHead(head, 11.5f)

    // Brazos guiando la rueda
    drawAnatomicalLimb(shoulder, elbow, 10f)
    drawAnatomicalLimb(elbow, hand, 9f)

    // Rueda Abdominal (Rueda doble exterior con neumático oscuro y llanta con eje y mangos)
    drawCircle(EquipmentDarkGray, radius = wheelRadius, center = wheelCenter)
    drawCircle(Color(0xFFE0E0E0), radius = wheelRadius * 0.65f, center = wheelCenter)
    drawCircle(EquipmentDarkGray, radius = wheelRadius * 0.28f, center = wheelCenter)
    // Mango ergonómico horizontal de agarre
    drawLine(
        color = Color.Black,
        start = Offset(wheelCenter.x - 12f, wheelCenter.y),
        end = Offset(wheelCenter.x + 12f, wheelCenter.y),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )
}

/**
 * 21. Crunch Abdominal.
 */
private fun DrawScope.drawCrunchAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.78f
    drawLine(EquipmentLightGray, Offset(size.width * 0.15f, floorY), Offset(size.width * 0.85f, floorY), strokeWidth = 3f)

    val hip = Offset(cx, floorY - 8f)
    val knee = Offset(cx + 36f, floorY - 40f)
    val foot = Offset(cx + 62f, floorY - 4f)
    val shoulder = Offset(cx - 48f + t * 22f, floorY - 12f - t * 28f)
    val head = Offset(shoulder.x - 12f + t * 8f, shoulder.y - 12f)

    drawAnatomicalLimb(hip, knee, 11f)
    drawAnatomicalLimb(knee, foot, 10f)
    drawAnatomicalLimb(hip, shoulder, 15f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 11.5f)
}

/**
 * 22. Mountain Climbers (Escaladores HIIT).
 */
private fun DrawScope.drawMountainClimberAnimation(angle: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.78f
    drawLine(EquipmentLightGray, Offset(size.width * 0.12f, floorY), Offset(size.width * 0.88f, floorY), strokeWidth = 3f)

    val hip = Offset(cx - 18f, floorY - 44f)
    val shoulder = Offset(cx + 46f, floorY - 50f)
    val hand = Offset(cx + 50f, floorY - 4f)
    val head = Offset(shoulder.x + 16f, shoulder.y - 6f)

    val kneeDrive = sin(angle) * 32f
    val knee1 = Offset(cx + kneeDrive, floorY - 22f)
    val foot1 = Offset(knee1.x - 26f, floorY - 4f)

    drawAnatomicalLimb(hip, knee1, 11f, isTargetMuscle = true)
    drawAnatomicalLimb(knee1, foot1, 9f)
    drawAnatomicalLimb(hip, shoulder, 14f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalLimb(shoulder, hand, 9f)
    drawAnatomicalHead(head, 11.5f)
}

/**
 * 23. Balanceo con Kettlebell (Kettlebell Swing - idéntico a la Captura 4 con músculos rojos en muslos y glúteo).
 */
private fun DrawScope.drawKettlebellSwingAnimation(t: Float) {
    val cx = size.width * 0.48f
    val floorY = size.height * 0.82f

    val ankleL = Offset(cx - 16f, floorY - 4f)
    val ankleR = Offset(cx + 18f, floorY - 4f)
    val kneeL = Offset(cx - 12f + 8f * (1f - t), floorY - 42f)
    val kneeR = Offset(cx + 16f + 8f * (1f - t), floorY - 40f)
    val hip = Offset(cx - 18f * (1f - t), floorY - 82f + (1f - t) * 14f)
    val shoulder = Offset(hip.x + 28f * (1f - t) + 6f, hip.y - 50f + (1f - t) * 18f)
    val head = Offset(shoulder.x + 8f * (1f - t) + 4f, shoulder.y - 16f)

    // Pierna trasera y delantera con cuádriceps/isquios y gemelos en rojo anatómico (#D32F2F) como en la Captura 4
    drawAnatomicalLimb(ankleL, kneeL, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(kneeL, hip, 13f, isTargetMuscle = true)
    drawAnatomicalLimb(ankleR, kneeR, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(kneeR, hip, 14f, isTargetMuscle = true)

    drawAnatomicalLimb(hip, shoulder, 15f, isTargetMuscle = true)
    drawAthleticShorts(hip, 12f)
    drawAnatomicalHead(head, 12.5f)

    // Brazos sujetando la Kettlebell negra
    val swingAngle = (-0.42f * PI + t * 0.82f * PI).toFloat()
    val armLen = 48f
    val hands = Offset(
        shoulder.x + cos(swingAngle) * armLen,
        shoulder.y - sin(swingAngle) * armLen * 0.55f + (1f - t) * 32f
    )
    drawAnatomicalLimb(shoulder, hands, 9f)

    // Asa y bola negra de la Kettlebell
    val kbCenter = Offset(hands.x + 6f * t, hands.y + 10f)
    drawCircle(EquipmentDarkGray, radius = 7f, center = hands, style = Stroke(width = 3.5f))
    drawCircle(EquipmentDarkGray, radius = 13f, center = kbCenter)
}

/**
 * 24. Estiramiento / Movilidad en Cuadrupedia (como en la Captura 5 "Estiramiento de dorsal desde cuadrupedia").
 */
private fun DrawScope.drawQuadrupedLatStretchAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.78f

    val knee = Offset(cx - 28f, floorY - 6f)
    val foot = Offset(cx - 62f, floorY - 4f)
    val hip = Offset(cx - 24f - t * 14f, floorY - 42f + t * 8f)
    val shoulder = Offset(cx + 32f, floorY - 46f + t * 10f)
    val hand = Offset(cx + 38f + t * 12f, floorY - 6f)
    val head = Offset(shoulder.x + 16f, shoulder.y + 2f)

    drawAnatomicalLimb(foot, knee, 10f)
    drawAnatomicalLimb(knee, hip, 13f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 16f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalLimb(shoulder, hand, 9f)
    drawAnatomicalHead(head, 11.5f)
}

/**
 * 25. Burpees / Jumping Jacks.
 */
private fun DrawScope.drawJumpingJackBurpeeAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f
    val jumpOffset = t * 22f
    val hip = Offset(cx, floorY - 66f - jumpOffset)
    val shoulder = Offset(cx, hip.y - 46f)
    val head = Offset(cx, shoulder.y - 18f)

    val legSpread = 12f + t * 24f
    val footL = Offset(cx - legSpread, floorY - 4f - jumpOffset * 0.6f)
    val footR = Offset(cx + legSpread, floorY - 4f - jumpOffset * 0.6f)

    val armAngle = (0.2f + t * 1.4f) * (PI.toFloat() / 2f)
    val handL = Offset(shoulder.x - sin(armAngle) * 44f, shoulder.y + cos(armAngle) * 44f)
    val handR = Offset(shoulder.x + sin(armAngle) * 44f, shoulder.y + cos(armAngle) * 44f)

    drawAnatomicalLimb(hip, footL, 11f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, footR, 11f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 15f, isClothingSegment = true)
    drawAthleticShorts(hip, 11.5f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, handL, 9f, isTargetMuscle = true)
    drawAnatomicalLimb(shoulder, handR, 9f, isTargetMuscle = true)
}

/**
 * 26. Elíptica (Cross-Trainer).
 */
private fun DrawScope.drawEllipticalAnimation(angle: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f

    drawLine(EquipmentLightGray, Offset(cx - 88f, floorY), Offset(cx + 88f, floorY), strokeWidth = 5f)
    val wheelCenter = Offset(cx - 50f, floorY - 26f)
    drawCircle(EquipmentDarkGray, radius = 24f, center = wheelCenter, style = Stroke(width = 5f))

    val footX = cx - 14f + cos(angle) * 26f
    val footY = floorY - 20f + sin(angle) * 12f
    val hip = Offset(cx - 10f, floorY - 90f + sin(angle * 2f) * 4f)
    val knee = Offset(cx + 12f + cos(angle) * 14f, (hip.y + footY) * 0.5f)
    val shoulder = Offset(hip.x + 8f, hip.y - 48f)
    val head = Offset(shoulder.x + 4f, shoulder.y - 18f)

    val handleTop = Offset(cx + 38f + cos(angle) * 20f, shoulder.y - 8f)
    val handlePivot = Offset(cx + 44f, floorY - 4f)
    drawLine(EquipmentDarkGray, handlePivot, handleTop, strokeWidth = 5f, cap = StrokeCap.Round)

    drawAnatomicalLimb(hip, knee, 12f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, Offset(footX, footY), 10f)
    drawAnatomicalLimb(hip, shoulder, 14f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, handleTop, 9f)
}

/**
 * 27. Carrera en Cinta.
 */
private fun DrawScope.drawTreadmillRunningAnimation(angle: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f

    drawRoundRect(
        color = EquipmentDarkGray,
        topLeft = Offset(cx - 88f, floorY - 8f),
        size = Size(176f, 12f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawLine(EquipmentLightGray, Offset(cx + 66f, floorY - 8f), Offset(cx + 48f, floorY - 104f), strokeWidth = 6f)

    val bounce = abs(sin(angle)) * -6f
    val hip = Offset(cx - 8f, floorY - 84f + bounce)
    val shoulder = Offset(hip.x + 10f, hip.y - 46f)
    val head = Offset(shoulder.x + 6f, shoulder.y - 18f)

    val stride1 = sin(angle) * 26f
    val foot1 = Offset(cx + stride1, floorY - 12f - cos(angle).coerceAtLeast(0f) * 14f)
    val knee1 = Offset((hip.x + foot1.x) * 0.5f + 12f, (hip.y + foot1.y) * 0.5f)

    drawAnatomicalLimb(hip, knee1, 12f, isTargetMuscle = true)
    drawAnatomicalLimb(knee1, foot1, 10f, isTargetMuscle = true)
    drawAnatomicalLimb(hip, shoulder, 14f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)

    val hand = Offset(shoulder.x - stride1 * 0.7f, shoulder.y + 24f)
    drawAnatomicalLimb(shoulder, hand, 9f)
}

/**
 * 28. Bicicleta Estática.
 */
private fun DrawScope.drawCyclingAnimation(angle: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.80f

    val pedalCenter = Offset(cx, floorY - 32f)
    drawCircle(EquipmentDarkGray, radius = 24f, center = Offset(cx + 54f, floorY - 28f), style = Stroke(width = 5f))
    drawLine(EquipmentLightGray, Offset(cx - 50f, floorY), Offset(cx + 70f, floorY), strokeWidth = 5f)

    val foot = Offset(pedalCenter.x + cos(angle) * 18f, pedalCenter.y + sin(angle) * 18f)
    val hip = Offset(cx - 30f, floorY - 88f)
    val knee = Offset((hip.x + foot.x) * 0.5f + 16f, (hip.y + foot.y) * 0.5f - 10f)
    val shoulder = Offset(cx + 8f, hip.y - 36f)
    val head = Offset(shoulder.x + 12f, shoulder.y - 16f)
    val handlebar = Offset(cx + 40f, hip.y - 12f)

    drawAnatomicalLimb(hip, knee, 12f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, foot, 10f)
    drawAnatomicalLimb(hip, shoulder, 14f, isClothingSegment = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, handlebar, 9f)
}

/**
 * 29. Remo Indoor (Ergómetro).
 */
private fun DrawScope.drawRowerCardioAnimation(t: Float) {
    val cx = size.width * 0.5f
    val railY = size.height * 0.76f

    drawLine(EquipmentLightGray, Offset(cx - 90f, railY), Offset(cx + 88f, railY), strokeWidth = 5f)
    val flywheel = Offset(cx + 70f, railY - 22f)
    drawCircle(EquipmentDarkGray, radius = 22f, center = flywheel, style = Stroke(width = 5f))

    val hipX = (cx + 16f) - (t * 64f)
    val hip = Offset(hipX, railY - 12f)
    val foot = Offset(cx + 40f, railY - 6f)
    val knee = Offset((hip.x + foot.x) * 0.5f, railY - 36f * (1f - t * 0.65f))
    val shoulder = Offset(hip.x - 14f * t + 10f * (1f - t), hip.y - 46f)
    val head = Offset(shoulder.x, shoulder.y - 18f)
    val hands = Offset(shoulder.x + (1f - t) * 42f, shoulder.y + 18f)

    drawLine(EquipmentDarkGray, flywheel, hands, strokeWidth = 2.5f)
    drawAnatomicalLimb(hip, knee, 12f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, foot, 10f)
    drawAnatomicalLimb(hip, shoulder, 14f, isTargetMuscle = true)
    drawAthleticShorts(hip, 11f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, hands, 9f)
}

private fun DrawScope.drawSkiErgAnimation(t: Float) {
    val cx = size.width * 0.5f
    val floorY = size.height * 0.82f

    // 1. Estructura vertical del SkiErg Concept2 (columna, volante inferior y poleas superiores)
    val frameX = cx + 55f
    val frameTop = Offset(frameX, size.height * 0.20f)
    val frameBottom = Offset(frameX, floorY)
    drawLine(EquipmentDarkGray, frameTop, frameBottom, strokeWidth = 8f)
    // Base de suelo
    drawLine(EquipmentLightGray, Offset(frameX - 60f, floorY), Offset(frameX + 25f, floorY), strokeWidth = 5f)
    // Volante de inercia circular en la parte inferior
    val flywheel = Offset(frameX, floorY - 32f)
    drawCircle(EquipmentDarkGray, radius = 24f, center = flywheel, style = Stroke(width = 5f))
    drawCircle(EquipmentLightGray, radius = 10f, center = flywheel)
    // Poleas superiores con manerales
    val pulley = Offset(frameX - 22f, size.height * 0.22f)
    drawCircle(EquipmentDarkGray, radius = 6f, center = pulley)

    // 2. Cinemática del esquiador: fase de extensión alta (t=0) a tirón profundo con flexión de cadera/rodillas (t=1)
    val foot = Offset(cx - 24f, floorY)
    val kneeX = (cx - 20f) + (t * 12f)
    val kneeY = (floorY - 50f) + (t * 15f)
    val knee = Offset(kneeX, kneeY)

    val hipX = (cx - 24f) - (t * 26f) // Cadera se retrasa en bisagra
    val hipY = (floorY - 100f) + (t * 22f) // Baja el centro de gravedad
    val hip = Offset(hipX, hipY)

    val shoulderX = (cx - 12f) - (t * 10f)
    val shoulderY = (floorY - 150f) + (t * 36f) // Torso flexiona al frente
    val shoulder = Offset(shoulderX, shoulderY)

    val head = Offset(shoulder.x + 8f, shoulder.y - 18f)

    // Brazos: de extensión completa arriba cerca de las poleas a tirón abajo pasando las caderas
    val handsX = (cx + 20f) - (t * 54f)
    val handsY = (size.height * 0.24f) + (t * (hip.y + 12f - size.height * 0.24f))
    val hands = Offset(handsX, handsY)

    // Cuerdas de tracción desde la polea hasta las manos
    drawLine(EquipmentDarkGray, pulley, hands, strokeWidth = 2.5f)

    // Segmentos anatómicos (Dorsal, core y piernas activados con vientre rojo de tensión)
    drawAnatomicalLimb(hip, knee, 13f, isTargetMuscle = true)
    drawAnatomicalLimb(knee, foot, 11f)
    drawAnatomicalLimb(hip, shoulder, 15f, isTargetMuscle = true) // Core y dorsal
    drawAthleticShorts(hip, 12f)
    drawAnatomicalHead(head, 12f)
    drawAnatomicalLimb(shoulder, hands, 10f, isTargetMuscle = true) // Brazos y tríceps
}

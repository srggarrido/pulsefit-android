package com.pulsefit.mobile.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import com.pulsefit.mobile.sync.HealthConnectSyncManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.mobile.service.ExternalAudioApp
import com.pulsefit.mobile.ui.theme.LyftaColors
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel
import java.util.Locale

/**
 * Pestaña 3: Biblioteca de 137 Ejercicios estilo Lyfta con búsqueda instantánea,
 * filtros por grupo muscular, miniaturas 3D animadas y modal con técnica + YouTube.
 */
@Composable
fun LyftaExerciseLibraryScreen(
    viewModel: ActiveWorkoutViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("Todos") }
    var selectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    val filters = listOf("Todos", "Pecho", "Espalda", "Pierna", "Hombro", "Brazos", "Core", "Cardio", "TRX")

    val filteredExercises = remember(state.allExercisesCatalog, searchQuery, selectedFilter) {
        state.allExercisesCatalog.filter { ex ->
            val matchesQuery = searchQuery.isBlank() ||
                ex.name.contains(searchQuery, ignoreCase = true) ||
                ex.muscleGroup.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                "Todos" -> true
                "Pierna" -> ex.muscleGroup.contains("Pierna", true) || ex.muscleGroup.contains("Cuádriceps", true) ||
                    ex.muscleGroup.contains("Glúteo", true) || ex.muscleGroup.contains("Isquio", true)
                "Brazos" -> ex.muscleGroup.contains("Bíceps", true) || ex.muscleGroup.contains("Tríceps", true) ||
                    ex.muscleGroup.contains("Brazo", true)
                "Core" -> ex.muscleGroup.contains("Core", true) || ex.muscleGroup.contains("Abdom", true)
                else -> ex.muscleGroup.contains(selectedFilter, true) || ex.name.contains(selectedFilter, true)
            }
            matchesQuery && matchesFilter
        }
    }

    selectedExercise?.let { ex ->
        LyftaExerciseAnimationDialog(
            exercise = ex,
            onOpenYouTube = { viewModel.openExerciseVideoDemo(ex.name) },
            onDismiss = { selectedExercise = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LyftaColors.BgDark)
    ) {
        // Cabecera
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ejercicios",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = "${filteredExercises.size} ejercicios",
                    style = MaterialTheme.typography.labelMedium,
                    color = LyftaColors.TextSecondary
                )
            }

            // Buscador limpio estilo Lyfta
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar ejercicio o músculo...", color = LyftaColors.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LyftaColors.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = LyftaColors.CardDark,
                    unfocusedContainerColor = LyftaColors.CardDark,
                    focusedBorderColor = LyftaColors.Blue,
                    unfocusedBorderColor = LyftaColors.BorderSubtle,
                    focusedTextColor = LyftaColors.TextPrimary,
                    unfocusedTextColor = LyftaColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Filtros horizontales por músculo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { f ->
                    val active = f == selectedFilter
                    Surface(
                        color = if (active) LyftaColors.Blue else LyftaColors.CardElevated,
                        border = BorderStroke(1.dp, if (active) LyftaColors.Blue else LyftaColors.BorderSubtle),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.clickable { selectedFilter = f }
                    ) {
                        Text(
                            text = f,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else LyftaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredExercises, key = { it.id }) { ex ->
                Surface(
                    color = LyftaColors.CardDark,
                    border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedExercise = ex }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                        ) {
                            ExerciseAnatomicalThumbnail(
                                exerciseId = ex.id,
                                exerciseName = ex.name,
                                patternCode = ex.animationUrlOrAsset,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ex.muscleGroup,
                                style = MaterialTheme.typography.labelSmall,
                                color = LyftaColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.PlayCircleOutline,
                            contentDescription = "Ver animación",
                            tint = LyftaColors.Blue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

/**
 * Pestaña 4: Perfil, Reloj Wear OS, Spotify/iVoox, Coach IA, Salud BIA y Hub Web.
 * Mantiene el resto de la app libre de ruido agrupando aquí todos los ajustes e integraciones.
 */
@Composable
fun LyftaProfileAndToolsScreen(
    viewModel: ActiveWorkoutViewModel,
    onNavigateToAiCoach: () -> Unit,
    onNavigateToHealth: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showHubDialog by rememberSaveable { mutableStateOf(false) }
    var hubUrlInput by rememberSaveable { mutableStateOf(viewModel.getWebHubUrl()) }

    if (showHubDialog) {
        LyftaWebHubDialog(
            initialUrl = hubUrlInput,
            onUrlChange = { hubUrlInput = it },
            onSync = {
                viewModel.setWebHubUrl(hubUrlInput)
                showHubDialog = false
                viewModel.syncWithWebHub()
            },
            onDismiss = { showHubDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LyftaColors.BgDark)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Perfil y Conexiones",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = LyftaColors.TextPrimary
        )

        // 1. Reloj Wear OS y Voz Coach
        Surface(
            color = LyftaColors.CardDark,
            border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LyftaColors.RedSoft)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = LyftaColors.Red,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Reloj Wear OS",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextPrimary
                            )
                            Text(
                                text = state.watchHeartRateBpm?.let { "Conectado • $it bpm (Zona ${state.currentHeartRateZone})" }
                                    ?: "Esperando señal de pulso...",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.watchHeartRateBpm != null) LyftaColors.Green else LyftaColors.TextMuted
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.forceSyncWithWatch() },
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Conectar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = LyftaColors.BorderSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Entrenador por Voz (TTS)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyftaColors.TextPrimary
                        )
                        Text(
                            text = "Avisa los cambios de ejercicio en superseries y descansos",
                            style = MaterialTheme.typography.labelSmall,
                            color = LyftaColors.TextMuted
                        )
                    }
                    Switch(
                        checked = state.isVoiceCoachEnabled,
                        onCheckedChange = { viewModel.toggleVoiceCoach() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = LyftaColors.Blue
                        )
                    )
                }
            }
        }

        // 2. Música y Podcasts: Spotify e iVoox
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = LyftaColors.SpotifyGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Música y Podcasts (Audio Ducking)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = LyftaColors.TextPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.launchExternalAudioApp(ExternalAudioApp.SPOTIFY) },
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.SpotifyGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🎵 Spotify", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Button(
                        onClick = { viewModel.launchExternalAudioApp(ExternalAudioApp.IVOOX) },
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.IvooxOrange),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🎙️ iVoox", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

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
                        Text("⏮ Anterior", color = LyftaColors.TextPrimary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { viewModel.mediaPlayPause() },
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.CardElevated),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("⏯ Play/Pausa", color = LyftaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { viewModel.mediaNext() },
                        border = BorderStroke(1.dp, LyftaColors.BorderBright),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Siguiente ⏭", color = LyftaColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        // 3. Copia Automática en Google Drive (SAF persistente + auto-guardado tras cada sesión)
        val profileContext = LocalContext.current
        val driveCreateContract = remember {
            object : ActivityResultContracts.CreateDocument("application/x-sqlite3") {
                override fun createIntent(context: Context, input: String): Intent {
                    return super.createIntent(context, input).apply {
                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                        )
                    }
                }
            }
        }
        val driveLinkLauncher = rememberLauncherForActivityResult(contract = driveCreateContract) { uri: Uri? ->
            if (uri != null) {
                viewModel.linkAutoDriveBackupUri(uri) { _, msg ->
                    Toast.makeText(profileContext, msg, Toast.LENGTH_LONG).show()
                }
            }
        }

        Surface(
            color = LyftaColors.CardDark,
            border = BorderStroke(
                1.dp,
                if (state.driveAutoBackupLinked) LyftaColors.Green.copy(alpha = 0.55f) else LyftaColors.BorderSubtle
            ),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (state.driveAutoBackupLinked) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = if (state.driveAutoBackupLinked) LyftaColors.Green else LyftaColors.Blue,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Copia Automática en Google Drive",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextPrimary
                            )
                            Text(
                                text = if (state.driveAutoBackupLinked) {
                                    "${state.driveAutoBackupFileName} • Última: ${state.driveAutoBackupLastFormatted}"
                                } else {
                                    "Vincula 1 archivo en tu Drive y se guardará solo al acabar cada entreno"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.driveAutoBackupLinked) LyftaColors.Green else LyftaColors.TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (state.driveAutoBackupLinked) {
                        Surface(
                            color = LyftaColors.GreenSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "AUTO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = LyftaColors.Green,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (state.driveAutoBackupLinked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.triggerManualDriveBackup()
                                Toast.makeText(profileContext, "☁️ Guardando copia en Google Drive...", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Green),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Text("☁️ Guardar ahora", color = Color(0xFF042115), fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { driveLinkLauncher.launch("PulseFit_AutoBackup.sqlite") },
                            border = BorderStroke(1.dp, LyftaColors.BorderBright),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cambiar archivo", color = LyftaColors.TextPrimary, fontSize = 12.sp)
                        }
                    }
                } else {
                    Button(
                        onClick = { driveLinkLauncher.launch("PulseFit_AutoBackup.sqlite") },
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "☁️ Activar guardado automático en Google Drive",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 4. Sincronización con Samsung Health (vía Android Health Connect)
        val hcPermissionLauncher = rememberLauncherForActivityResult(
            contract = PermissionController.createRequestPermissionResultContract()
        ) { granted ->
            viewModel.refreshHealthConnectStatus()
            if (granted.containsAll(HealthConnectSyncManager.CORE_REQUIRED_PERMISSIONS)) {
                viewModel.syncAllHistoryToHealthConnect(forceCleanRewrite = true) { _, msg ->
                    Toast.makeText(profileContext, msg, Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(profileContext, "Concede al menos el permiso de Ejercicio en Health Connect", Toast.LENGTH_LONG).show()
            }
        }

        Surface(
            color = LyftaColors.CardDark,
            border = BorderStroke(
                1.dp,
                if (state.healthConnectGranted) LyftaColors.Red.copy(alpha = 0.5f) else LyftaColors.BorderSubtle
            ),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = if (state.healthConnectGranted) LyftaColors.Red else LyftaColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Samsung Health (Health Connect)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextPrimary
                            )
                            Text(
                                text = state.healthConnectStatusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.healthConnectGranted) LyftaColors.Green else LyftaColors.TextMuted,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (state.healthConnectGranted) {
                        Surface(
                            color = LyftaColors.GreenSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "ACTIVO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = LyftaColors.Green,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (state.healthConnectLastDetail.isNotBlank()) {
                    Text(
                        text = state.healthConnectLastDetail,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = if (state.healthConnectLastDetail.startsWith("⚠️")) LyftaColors.Red else LyftaColors.TextSecondary
                    )
                }

                if (state.healthConnectGranted) {
                    if (!state.healthConnectAllPermissionsGranted) {
                        Button(
                            onClick = {
                                hcPermissionLauncher.launch(HealthConnectSyncManager.REQUIRED_PERMISSIONS)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Blue),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🔓 Actualizar permisos HC (lectura + kcal activas)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Evitar duplicados con el reloj",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = LyftaColors.TextPrimary
                            )
                            Text(
                                text = "Omite subir sesiones si tu Galaxy Watch ya grabó un entreno a esa hora",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                color = LyftaColors.TextMuted
                            )
                        }
                        Switch(
                            checked = state.healthConnectAvoidWatchDuplicates,
                            onCheckedChange = { viewModel.setHealthConnectAvoidWatchDuplicates(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = LyftaColors.Green
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.syncAllHistoryToHealthConnect(forceCleanRewrite = false) { _, msg ->
                                    Toast.makeText(profileContext, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Red),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1.1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("❤️ Sincronizar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.syncAllHistoryToHealthConnect(forceCleanRewrite = true) { _, msg ->
                                    Toast.makeText(profileContext, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            border = BorderStroke(1.dp, LyftaColors.Blue.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1.1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("🔄 Reenviar todo", color = LyftaColors.Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { HealthConnectSyncManager.openHealthConnectSettings(profileContext) },
                            border = BorderStroke(1.dp, LyftaColors.BorderBright),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(0.8f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text("Ajustes", color = LyftaColors.TextPrimary, fontSize = 12.sp)
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            if (state.healthConnectAvailable) {
                                hcPermissionLauncher.launch(HealthConnectSyncManager.REQUIRED_PERMISSIONS)
                            } else {
                                HealthConnectSyncManager.openHealthConnectSettings(profileContext)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LyftaColors.Red),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "❤️ Conectar con Samsung Health",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 5. Herramientas Avanzadas (Coach IA + Salud BIA + Hub Web)
        Text(
            text = "HERRAMIENTAS Y SERVIDOR",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = LyftaColors.TextMuted,
            letterSpacing = 1.sp
        )

        LyftaProfileActionRow(
            title = "Coach IA (Gemini)",
            subtitle = "Consultas biomecánicas y generador de rutinas",
            icon = Icons.Default.AutoAwesome,
            iconTint = LyftaColors.Purple,
            iconBg = LyftaColors.PurpleSoft,
            onClick = onNavigateToAiCoach
        )

        val weightStr = String.format(Locale.getDefault(), "%.1f kg", state.inputBodyWeightKg)
        val bmiStr = String.format(Locale.getDefault(), "IMC %.1f", state.currentBmi)
        LyftaProfileActionRow(
            title = "Salud, BIA y Backup",
            subtitle = "$weightStr • $bmiStr • Bioimpedancia y copia de seguridad",
            icon = Icons.Default.MonitorWeight,
            iconTint = LyftaColors.Green,
            iconBg = LyftaColors.GreenSoft,
            onClick = onNavigateToHealth
        )

        LyftaProfileActionRow(
            title = "Hub Web Personal (Opcional)",
            subtitle = viewModel.getWebHubUrl().ifBlank { "No configurado • Todo en local" },
            icon = Icons.Default.Refresh,
            iconTint = LyftaColors.Blue,
            iconBg = LyftaColors.BlueSoft,
            onClick = {
                hubUrlInput = viewModel.getWebHubUrl()
                showHubDialog = true
            }
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun LyftaProfileActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit
) {
    Surface(
        color = LyftaColors.CardDark,
        border = BorderStroke(1.dp, LyftaColors.BorderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = LyftaColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = LyftaColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = LyftaColors.TextMuted
            )
        }
    }
}

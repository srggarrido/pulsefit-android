package com.pulsefit.mobile.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulsefit.mobile.ui.screens.AiCoachDedicatedScreen
import com.pulsefit.mobile.ui.screens.BodyMetricsAndBackupScreen
import com.pulsefit.mobile.ui.screens.LyftaActiveWorkoutScreen
import com.pulsefit.mobile.ui.screens.LyftaExerciseLibraryScreen
import com.pulsefit.mobile.ui.screens.LyftaHistoryScreen
import com.pulsefit.mobile.ui.screens.LyftaProfileAndToolsScreen
import com.pulsefit.mobile.ui.screens.LyftaWorkoutHubScreen
import com.pulsefit.mobile.ui.theme.LyftaColors
import com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel

sealed class PulseFitScreen(val route: String, val title: String) {
    data object WorkoutHub : PulseFitScreen("workout_hub", "Entrenar")
    data object WorkoutHistory : PulseFitScreen("workout_history", "Historial")
    data object ExerciseCatalog : PulseFitScreen("exercise_catalog", "Ejercicios")
    data object ProfileTools : PulseFitScreen("profile_tools", "Perfil")

    // Pantallas enfocadas sin barra inferior (estilo Lyfta)
    data object ActiveWorkout : PulseFitScreen("active_workout", "Sesión")
    data object AiCoachPlans : PulseFitScreen("ai_coach", "Coach IA")
    data object BodyMetrics : PulseFitScreen("body_metrics", "Salud")
}

@Composable
fun PulseFitNavHost(
    workoutViewModel: ActiveWorkoutViewModel = viewModel(),
    widgetActionTrigger: Pair<String, Long>? = null,
    onWidgetActionConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val uiState by workoutViewModel.uiState.collectAsStateWithLifecycle()

    // Procesa accesos directos desde el Widget de pantalla de inicio (esperando a que Room cargue)
    LaunchedEffect(widgetActionTrigger, uiState.savedWorkoutPlans.isNotEmpty()) {
        val action = widgetActionTrigger?.first ?: return@LaunchedEffect
        if (uiState.savedWorkoutPlans.isEmpty()) return@LaunchedEffect
        when (action) {
            com.pulsefit.mobile.widget.PulseFitWidgetUpdater.ACTION_START_OR_RESUME_WORKOUT -> {
                if (!workoutViewModel.uiState.value.isWorkoutSessionActive) {
                    workoutViewModel.startWorkoutSession()
                }
                navController.navigate(PulseFitScreen.ActiveWorkout.route) {
                    launchSingleTop = true
                }
            }
            com.pulsefit.mobile.widget.PulseFitWidgetUpdater.ACTION_OPEN_HISTORY -> {
                navController.navigate(PulseFitScreen.WorkoutHistory.route) {
                    popUpTo(PulseFitScreen.WorkoutHub.route) {
                        inclusive = false
                    }
                    launchSingleTop = true
                }
            }
        }
        onWidgetActionConsumed()
    }
    val bottomTabs = listOf(
        PulseFitScreen.WorkoutHub,
        PulseFitScreen.WorkoutHistory,
        PulseFitScreen.ExerciseCatalog,
        PulseFitScreen.ProfileTools
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute != PulseFitScreen.ActiveWorkout.route

    Scaffold(
        containerColor = LyftaColors.BgDark,
        bottomBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = LyftaColors.BorderSubtle)
                    NavigationBar(
                        containerColor = LyftaColors.CardDark,
                        tonalElevation = 0.dp
                    ) {
                        bottomTabs.forEach { screen ->
                            val isSelected = currentRoute == screen.route ||
                                (screen == PulseFitScreen.ProfileTools && currentRoute in listOf(
                                    PulseFitScreen.AiCoachPlans.route,
                                    PulseFitScreen.BodyMetrics.route
                                ))
                            NavigationBarItem(
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LyftaColors.Blue,
                                    selectedTextColor = LyftaColors.Blue,
                                    indicatorColor = LyftaColors.BlueSoft,
                                    unselectedIconColor = LyftaColors.TextMuted,
                                    unselectedTextColor = LyftaColors.TextMuted
                                ),
                                icon = {
                                    val icon = when (screen) {
                                        PulseFitScreen.WorkoutHub -> Icons.Default.FitnessCenter
                                        PulseFitScreen.WorkoutHistory -> Icons.Default.History
                                        PulseFitScreen.ExerciseCatalog -> Icons.AutoMirrored.Filled.MenuBook
                                        PulseFitScreen.ProfileTools -> Icons.Default.Person
                                        else -> Icons.Default.FitnessCenter
                                    }
                                    Icon(icon, contentDescription = screen.title)
                                },
                                label = {
                                    Text(
                                        text = screen.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                selected = isSelected,
                                onClick = {
                                    if (screen == PulseFitScreen.WorkoutHub) {
                                        val popped = navController.popBackStack(
                                            PulseFitScreen.WorkoutHub.route,
                                            inclusive = false
                                        )
                                        if (!popped) {
                                            navController.navigate(PulseFitScreen.WorkoutHub.route) {
                                                launchSingleTop = true
                                            }
                                        }
                                    } else {
                                        navController.navigate(screen.route) {
                                            popUpTo(PulseFitScreen.WorkoutHub.route) {
                                                inclusive = false
                                            }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = PulseFitScreen.WorkoutHub.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(PulseFitScreen.WorkoutHub.route) {
                val state by workoutViewModel.uiState.collectAsStateWithLifecycle()
                LyftaWorkoutHubScreen(
                    state = state,
                    viewModel = workoutViewModel,
                    onStartWorkout = {
                        navController.navigate(PulseFitScreen.ActiveWorkout.route) {
                            launchSingleTop = true
                        }
                    },
                    onResumeWorkout = {
                        navController.navigate(PulseFitScreen.ActiveWorkout.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToAiCoach = {
                        navController.navigate(PulseFitScreen.AiCoachPlans.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(PulseFitScreen.ActiveWorkout.route) {
                LyftaActiveWorkoutScreen(
                    viewModel = workoutViewModel,
                    onWorkoutFinishedNavigateHome = {
                        navController.navigate(PulseFitScreen.WorkoutHistory.route) {
                            popUpTo(PulseFitScreen.WorkoutHub.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onMinimizeToHub = {
                        navController.navigate(PulseFitScreen.WorkoutHub.route) {
                            popUpTo(PulseFitScreen.WorkoutHub.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(PulseFitScreen.WorkoutHistory.route) {
                LyftaHistoryScreen(
                    viewModel = workoutViewModel,
                    onStartWorkout = {
                        val popped = navController.popBackStack(
                            PulseFitScreen.WorkoutHub.route,
                            inclusive = false
                        )
                        if (!popped) {
                            navController.navigate(PulseFitScreen.WorkoutHub.route) {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }

            composable(PulseFitScreen.ExerciseCatalog.route) {
                LyftaExerciseLibraryScreen(viewModel = workoutViewModel)
            }

            composable(PulseFitScreen.ProfileTools.route) {
                LyftaProfileAndToolsScreen(
                    viewModel = workoutViewModel,
                    onNavigateToAiCoach = {
                        navController.navigate(PulseFitScreen.AiCoachPlans.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToHealth = {
                        navController.navigate(PulseFitScreen.BodyMetrics.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(PulseFitScreen.BodyMetrics.route) {
                BodyMetricsAndBackupScreen(viewModel = workoutViewModel)
            }

            composable(PulseFitScreen.AiCoachPlans.route) {
                AiCoachDedicatedScreen(
                    viewModel = workoutViewModel,
                    onNavigateToWorkout = {
                        workoutViewModel.startWorkoutSession()
                        navController.navigate(PulseFitScreen.ActiveWorkout.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}

package com.pulsefit.mobile.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.pulsefit.core.data.local.PulseFitDatabase
import com.pulsefit.mobile.MainActivity
import com.pulsefit.mobile.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

data class PulseFitWidgetSnapshot(
    val completedSessions: Int = 0,
    val totalPlannedSessions: Int = 18,
    val weeklyTrainedMask: Int = 0, // Bit 0 = Lunes .. Bit 6 = Domingo
    val weeklyVolumeKg: Float = 0f,
    val bestPrWeightKg: Float = 0f,
    val bestPrExerciseName: String = "",
    val activePlanShortName: String = "Día 1: Full Body A",
    val exercisesPreview: String = "• Calentamiento (5 min)\n• Sentadilla Trasera 4×8\n• Press de Banca 4×8",
    val isWorkoutSessionActive: Boolean = false,
    val activeCompletedSets: Int = 0,
    val activeTotalSets: Int = 0
)

object PulseFitWidgetUpdater {
    const val EXTRA_WIDGET_ACTION = "pulsefit_widget_action"
    const val ACTION_START_OR_RESUME_WORKOUT = "START_OR_RESUME_WORKOUT"
    const val ACTION_OPEN_HISTORY = "OPEN_HISTORY"

    private const val PREFS_NAME = "pulsefit_widget_snapshot_prefs"
    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun saveSnapshotAndRefresh(context: Context, snapshot: PulseFitWidgetSnapshot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("completed_sessions", snapshot.completedSessions)
            .putInt("total_planned", snapshot.totalPlannedSessions)
            .putInt("weekly_mask", snapshot.weeklyTrainedMask)
            .putFloat("weekly_volume", snapshot.weeklyVolumeKg)
            .putFloat("best_pr_weight", snapshot.bestPrWeightKg)
            .putString("best_pr_name", snapshot.bestPrExerciseName)
            .putString("active_plan_name", snapshot.activePlanShortName)
            .putString("exercises_preview", snapshot.exercisesPreview)
            .putBoolean("is_session_active", snapshot.isWorkoutSessionActive)
            .putInt("active_done_sets", snapshot.activeCompletedSets)
            .putInt("active_total_sets", snapshot.activeTotalSets)
            .apply()

        pushUpdateToAllWidgets(context, snapshot)
    }

    fun loadSavedSnapshot(context: Context): PulseFitWidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return PulseFitWidgetSnapshot(
            completedSessions = prefs.getInt("completed_sessions", 0),
            totalPlannedSessions = prefs.getInt("total_planned", 18).coerceAtLeast(1),
            weeklyTrainedMask = prefs.getInt("weekly_mask", 0),
            weeklyVolumeKg = prefs.getFloat("weekly_volume", 0f),
            bestPrWeightKg = prefs.getFloat("best_pr_weight", 0f),
            bestPrExerciseName = prefs.getString("best_pr_name", "") ?: "",
            activePlanShortName = prefs.getString("active_plan_name", "Día 1: Full Body A") ?: "Día 1: Full Body A",
            exercisesPreview = prefs.getString(
                "exercises_preview",
                "• Calentamiento (5 min)\n• Sentadilla Trasera 4×8\n• Press de Banca 4×8"
            ) ?: "",
            isWorkoutSessionActive = prefs.getBoolean("is_session_active", false),
            activeCompletedSets = prefs.getInt("active_done_sets", 0),
            activeTotalSets = prefs.getInt("active_total_sets", 0)
        )
    }

    /**
     * Lee directamente Room SQLite en segundo plano (ideal tras reinicio del móvil o actualización periódica)
     * y refresca todos los widgets activos.
     */
    fun refreshFromDatabaseAsync(context: Context, onFinished: (() -> Unit)? = null) {
        val appContext = context.applicationContext
        widgetScope.launch {
            try {
                val db = PulseFitDatabase.getInstance(appContext)
                db.ensureSeeded()
                val logs = db.workoutLogDao().getLogsSince(0L)
                val setLogs = db.workoutLogDao().getAllSetLogs()
                val exercises = db.exerciseDao().getAllExercises()
                val activePlan = db.workoutPlanDao().getActivePlan()
                    ?: db.workoutPlanDao().getAllWorkoutPlans().firstOrNull()

                val validLogs = logs.filter { log ->
                    log.totalDuration >= 60L || setLogs.any { it.workoutLogId == log.id }
                }

                // Calcular inicio de la semana actual (Lunes 00:00)
                val weekStartMs = getCurrentWeekStartMillis()
                var mask = 0
                val thisWeekLogIds = mutableSetOf<Long>()
                validLogs.forEach { log ->
                    if (log.date >= weekStartMs) {
                        thisWeekLogIds.add(log.id)
                        val dayBit = getMondayBasedDayIndex(log.date)
                        mask = mask or (1 shl dayBit)
                    }
                }

                val weeklyVol = setLogs
                    .filter { it.workoutLogId in thisWeekLogIds }
                    .sumOf {
                        (it.weightKg * it.repsCompleted * com.pulsefit.mobile.ui.viewmodel.ActiveWorkoutViewModel.volumeMultiplierForExercise(it.exerciseId)).toDouble()
                    }
                    .toFloat()

                val bestPrSet = setLogs.filter { it.weightKg > 0f }.maxByOrNull { it.weightKg }
                val bestPrExName = bestPrSet?.let { s ->
                    exercises.find { it.id == s.exerciseId }?.name
                } ?: ""

                val previewLines = if (activePlan != null) {
                    val details = db.workoutPlanDao().getRoutineExercisesForPlan(activePlan.id)
                    details.take(3).mapNotNull { d ->
                        val ex = d.exercise ?: return@mapNotNull null
                        val r = d.routineExercise
                        val tag = if (r.supersetGroup.isNotBlank()) "[${r.supersetGroup}] " else ""
                        val target = if (r.modality == "CARDIO" || ex.id == 127L) {
                            "${(r.durationSec / 60).coerceAtLeast(5)} min"
                        } else {
                            "${r.sets}×${r.targetRepsDisplay.ifBlank { r.reps.toString() }}"
                        }
                        "• $tag${ex.name} ($target)"
                    }.joinToString("\n")
                } else ""

                val prevSaved = loadSavedSnapshot(appContext)
                val profilePrefs = appContext.getSharedPreferences("pulsefit_profile_prefs", Context.MODE_PRIVATE)
                val totalPlanned = (profilePrefs.getInt("cycle_duration_weeks", 6) * 3).coerceAtLeast(18)

                val freshSnapshot = PulseFitWidgetSnapshot(
                    completedSessions = validLogs.size,
                    totalPlannedSessions = totalPlanned,
                    weeklyTrainedMask = mask,
                    weeklyVolumeKg = weeklyVol,
                    bestPrWeightKg = bestPrSet?.weightKg ?: 0f,
                    bestPrExerciseName = bestPrExName,
                    activePlanShortName = activePlan?.name?.substringAfter(" • ")?.ifBlank { activePlan.name }
                        ?: prevSaved.activePlanShortName,
                    exercisesPreview = previewLines.ifBlank { prevSaved.exercisesPreview },
                    isWorkoutSessionActive = prevSaved.isWorkoutSessionActive,
                    activeCompletedSets = prevSaved.activeCompletedSets,
                    activeTotalSets = prevSaved.activeTotalSets
                )
                saveSnapshotAndRefresh(appContext, freshSnapshot)
            } catch (_: Exception) {
                pushUpdateToAllWidgets(appContext, loadSavedSnapshot(appContext))
            } finally {
                onFinished?.invoke()
            }
        }
    }

    fun computeWeeklyTrainedMask(logDates: List<Long>): Int {
        val weekStartMs = getCurrentWeekStartMillis()
        var mask = 0
        logDates.forEach { ts ->
            if (ts >= weekStartMs) {
                val bit = getMondayBasedDayIndex(ts)
                mask = mask or (1 shl bit)
            }
        }
        return mask
    }

    fun getCurrentWeekStartMillis(): Long {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun getMondayBasedDayIndex(timestampMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    fun pushUpdateToAllWidgets(context: Context, snapshot: PulseFitWidgetSnapshot) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, PulseFitMotivationWidgetProvider::class.java)
        val appWidgetIds = manager.getAppWidgetIds(component)
        if (appWidgetIds.isEmpty()) return

        appWidgetIds.forEach { widgetId ->
            val options = manager.getAppWidgetOptions(widgetId)
            val views = buildRemoteViews(context, snapshot, options)
            manager.updateAppWidget(widgetId, views)
        }
    }

    fun buildRemoteViews(
        context: Context,
        snapshot: PulseFitWidgetSnapshot,
        options: Bundle?
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_pulsefit_motivation)

        val todayIdx = getMondayBasedDayIndex()
        val trainedThisWeekCount = Integer.bitCount(snapshot.weeklyTrainedMask)
        val trainedToday = (snapshot.weeklyTrainedMask and (1 shl todayIdx)) != 0
        val completedClamped = snapshot.completedSessions.coerceAtMost(snapshot.totalPlannedSessions)
        val pct = ((completedClamped.toFloat() / snapshot.totalPlannedSessions.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)

        // 1. Cabecera dinámica motivacional
        views.setTextViewText(R.id.widget_title, "PulseFit")

        val motivationalSubtitle = when {
            snapshot.isWorkoutSessionActive ->
                "🔥 Entreno en curso • ${snapshot.activeCompletedSets}/${snapshot.activeTotalSets} series"
            trainedToday ->
                "✅ ¡Entreno de hoy completado! Gran trabajo"
            trainedThisWeekCount >= 3 ->
                "🔥 ¡Semana top! $trainedThisWeekCount entrenos hechos"
            trainedThisWeekCount in 1..2 ->
                "💪 $trainedThisWeekCount esta semana • ¡Sigue la racha!"
            else ->
                "⚡ Próxima: ${snapshot.activePlanShortName}"
        }
        views.setTextViewText(R.id.widget_subtitle, motivationalSubtitle)

        if (snapshot.isWorkoutSessionActive) {
            views.setTextViewText(R.id.widget_status_pill, "● EN CURSO")
            views.setTextColor(R.id.widget_status_pill, Color.parseColor("#10B981"))
            views.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.widget_pill_green)
        } else {
            views.setTextViewText(
                R.id.widget_status_pill,
                "Sesión ${(snapshot.completedSessions + 1).coerceAtMost(snapshot.totalPlannedSessions)}/${snapshot.totalPlannedSessions}"
            )
            views.setTextColor(R.id.widget_status_pill, Color.parseColor("#2F80ED"))
            views.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.widget_pill_blue)
        }

        // 2. Tira Semanal (L M X J V S D)
        val dayViewIds = intArrayOf(
            R.id.widget_day_mon,
            R.id.widget_day_tue,
            R.id.widget_day_wed,
            R.id.widget_day_thu,
            R.id.widget_day_fri,
            R.id.widget_day_sat,
            R.id.widget_day_sun
        )
        val dayLetters = arrayOf("L", "M", "X", "J", "V", "S", "D")

        for (i in 0..6) {
            val isDone = (snapshot.weeklyTrainedMask and (1 shl i)) != 0
            val isToday = i == todayIdx
            val id = dayViewIds[i]
            when {
                isDone -> {
                    views.setTextViewText(id, "✓")
                    views.setTextColor(id, Color.parseColor("#0F1115"))
                    views.setInt(id, "setBackgroundResource", R.drawable.widget_day_done)
                }
                isToday -> {
                    views.setTextViewText(id, dayLetters[i])
                    views.setTextColor(id, Color.WHITE)
                    views.setInt(id, "setBackgroundResource", R.drawable.widget_day_today)
                }
                else -> {
                    views.setTextViewText(id, dayLetters[i])
                    views.setTextColor(id, Color.parseColor("#64748B"))
                    views.setInt(id, "setBackgroundResource", R.drawable.widget_day_idle)
                }
            }
        }

        // 3. Tres Métricas Clave (Ciclo | Volumen Semanal | Último PR)
        views.setTextViewText(
            R.id.widget_stat_sessions,
            "${snapshot.completedSessions}/${snapshot.totalPlannedSessions}"
        )

        val volText = when {
            snapshot.weeklyVolumeKg >= 1000f ->
                String.format(Locale.getDefault(), "%.1f t", snapshot.weeklyVolumeKg / 1000f)
            else ->
                "${snapshot.weeklyVolumeKg.toInt()} kg"
        }
        views.setTextViewText(R.id.widget_stat_volume, volText)

        if (snapshot.bestPrWeightKg > 0f) {
            val wStr = if (snapshot.bestPrWeightKg % 1f == 0f) {
                snapshot.bestPrWeightKg.toInt().toString()
            } else {
                String.format(Locale.US, "%.1f", snapshot.bestPrWeightKg)
            }
            views.setTextViewText(R.id.widget_stat_pr, "🏆 $wStr kg")
            val shortEx = snapshot.bestPrExerciseName.ifBlank { "RÉCORD PR" }.take(14)
            views.setTextViewText(R.id.widget_stat_pr_label, shortEx.uppercase(Locale.getDefault()))
        } else {
            views.setTextViewText(R.id.widget_stat_pr, "🏆 ¡A por PR!")
            views.setTextViewText(R.id.widget_stat_pr_label, "RÉCORD PR")
        }

        // 4. Sección Expandible Automática cuando se redimensiona a 4x3 o mayor altura (>= 195dp)
        val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val showExpanded = minHeightDp >= 195
        views.setViewVisibility(R.id.widget_expanded_section, if (showExpanded) View.VISIBLE else View.GONE)
        if (showExpanded) {
            views.setTextViewText(R.id.widget_next_plan_title, "Hoy: ${snapshot.activePlanShortName}")
            views.setTextViewText(R.id.widget_cycle_pct, "$pct%")
            views.setProgressBar(R.id.widget_cycle_progress, 100, pct, false)
            views.setTextViewText(
                R.id.widget_exercises_preview,
                snapshot.exercisesPreview.ifBlank { "• Abre PulseFit para ver tu sesión" }
            )
        }

        // 5. Botón Principal Dinámico (Entrenar hoy vs Volver a sesión en curso)
        if (snapshot.isWorkoutSessionActive) {
            views.setTextViewText(
                R.id.widget_btn_primary,
                "▶ Volver a la sesión (${snapshot.activeCompletedSets}/${snapshot.activeTotalSets})"
            )
            views.setTextColor(R.id.widget_btn_primary, Color.parseColor("#0F1115"))
            views.setInt(R.id.widget_btn_primary, "setBackgroundResource", R.drawable.widget_btn_green)
        } else {
            val shortPlan = snapshot.activePlanShortName.substringBefore("(").trim().take(20)
            views.setTextViewText(R.id.widget_btn_primary, "▶ Entrenar • $shortPlan")
            views.setTextColor(R.id.widget_btn_primary, Color.WHITE)
            views.setInt(R.id.widget_btn_primary, "setBackgroundResource", R.drawable.widget_btn_blue)
        }

        // PendingIntents de navegación directa
        val startWorkoutIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WIDGET_ACTION, ACTION_START_OR_RESUME_WORKOUT)
        }
        val startPendingIntent = PendingIntent.getActivity(
            context,
            1001,
            startWorkoutIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_primary, startPendingIntent)

        val historyIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WIDGET_ACTION, ACTION_OPEN_HISTORY)
        }
        val historyPendingIntent = PendingIntent.getActivity(
            context,
            1002,
            historyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_history, historyPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_pr_card, historyPendingIntent)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            1003,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

        return views
    }
}

class PulseFitMotivationWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // Primero pinta inmediatamente el snapshot cacheado para respuesta instantánea
        val cached = PulseFitWidgetUpdater.loadSavedSnapshot(context)
        appWidgetIds.forEach { widgetId ->
            val options = appWidgetManager.getAppWidgetOptions(widgetId)
            val views = PulseFitWidgetUpdater.buildRemoteViews(context, cached, options)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
        // Y en segundo plano refresca datos frescos desde Room SQLite
        val pendingResult = goAsync()
        PulseFitWidgetUpdater.refreshFromDatabaseAsync(context) {
            runCatching { pendingResult.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val snapshot = PulseFitWidgetUpdater.loadSavedSnapshot(context)
        val views = PulseFitWidgetUpdater.buildRemoteViews(context, snapshot, newOptions)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}

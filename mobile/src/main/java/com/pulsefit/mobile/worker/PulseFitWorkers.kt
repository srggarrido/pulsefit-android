package com.pulsefit.mobile.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.pulsefit.mobile.sync.DriveAutoBackupManager
import com.pulsefit.mobile.sync.HealthConnectSyncManager
import java.util.concurrent.TimeUnit

/**
 * 5a) Worker periódico para recordar al usuario pesarse y registrar sus medidas (BodyMetrics).
 */
class BodyMetricsReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Recordatorios de Medidas Corporales",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos periódicos para registrar peso, cintura y pecho en PulseFit"
        }
        notificationManager.createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Control corporal PulseFit")
            .setContentText("Es momento de pesarte y registrar tus medidas de cintura y pecho para que el AI Coach evalúe tu progreso.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "pulsefit_body_metrics_periodic_reminder"
        private const val CHANNEL_ID = "pulsefit_body_metrics_channel"
        private const val NOTIFICATION_ID = 7001
    }
}

/**
 * 5b) Worker diferido para respaldar la base de datos SQLite en Google Drive.
 */
class GoogleDriveBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val (ok, msg) = DriveAutoBackupManager.performBackupNow(applicationContext)
            if (ok) {
                Result.success(
                    workDataOf(
                        "status" to msg,
                        "timestamp" to System.currentTimeMillis()
                    )
                )
            } else {
                if (runAttemptCount < 3) Result.retry() else Result.failure(workDataOf("error" to msg))
            }
        }.getOrElse {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "pulsefit_google_drive_periodic_backup"
        const val UNIQUE_ONETIME_WORK_NAME = "pulsefit_google_drive_onetime_backup"
    }
}

/**
 * 5c) Worker automático para sincronizar sesiones pendientes con Samsung Health (vía Android Health Connect)
 * incluso si el usuario cierra PulseFit nada más terminar el entrenamiento.
 */
class HealthConnectSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val (count, msg) = HealthConnectSyncManager.syncPendingWorkoutsFromDatabase(
                context = applicationContext,
                forceAll = false
            )
            if (count == 0 && msg.startsWith("⚠️") && runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.success(
                    workDataOf(
                        "synced_count" to count,
                        "status" to msg
                    )
                )
            }
        }.getOrElse {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "pulsefit_health_connect_periodic_sync"
        const val UNIQUE_ONETIME_WORK_NAME = "pulsefit_health_connect_onetime_sync"
    }
}

/**
 * Orquestador central de tareas en segundo plano de WorkManager para PulseFit.
 */
object PulseFitWorkScheduler {

    /**
     * Configura recordatorios periódicos de BodyMetrics, respaldo automático en Google Drive
     * y sincronización automática con Samsung Health (Health Connect).
     */
    fun scheduleAllBackgroundTasks(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)

        // a) Recordatorio periódico cada 7 días para registrar peso y medidas corporales
        val metricsReminderRequest = PeriodicWorkRequestBuilder<BodyMetricsReminderWorker>(
            repeatInterval = 7,
            repeatIntervalTimeUnit = TimeUnit.DAYS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            BodyMetricsReminderWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            metricsReminderRequest
        )

        // b) Respaldo periódico automático en Google Drive (solo requiere conexión a internet)
        val driveBackupConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val drivePeriodicBackupRequest = PeriodicWorkRequestBuilder<GoogleDriveBackupWorker>(
            repeatInterval = 24,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(driveBackupConstraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            GoogleDriveBackupWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            drivePeriodicBackupRequest
        )

        // c) Sincronización automática periódica con Samsung Health (Health Connect) cada 6 horas
        val hcPeriodicSyncRequest = PeriodicWorkRequestBuilder<HealthConnectSyncWorker>(
            repeatInterval = 6,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            HealthConnectSyncWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            hcPeriodicSyncRequest
        )
    }

    /**
     * Encola un respaldo inmediato en Google Drive.
     */
    fun enqueueDeferredDriveBackup(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<GoogleDriveBackupWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            GoogleDriveBackupWorker.UNIQUE_ONETIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    /**
     * Encola sincronización inmediata en segundo plano con Samsung Health (Health Connect),
     * garantizando que la sesión se escriba aunque se cierre la app tras pulsar Finalizar.
     */
    fun enqueueImmediateHealthConnectSync(context: Context) {
        val request = OneTimeWorkRequestBuilder<HealthConnectSyncWorker>().build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            HealthConnectSyncWorker.UNIQUE_ONETIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}

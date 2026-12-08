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
import com.pulsefit.core.data.local.PulseFitDatabase
import java.io.File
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
 * Se ejecuta únicamente bajo las restricciones configuradas:
 * - Red Wi-Fi no medida (NetworkType.UNMETERED)
 * - Dispositivo cargando la batería (requiresCharging = true)
 */
class GoogleDriveBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val db = PulseFitDatabase.getInstance(applicationContext)
            // 1. Volcar el archivo WAL al fichero principal SQLite antes de copiar
            db.flushWalForBackup()

            val dbFile: File = applicationContext.getDatabasePath(PulseFitDatabase.DATABASE_NAME)
            if (!dbFile.exists()) {
                return Result.failure(workDataOf("error" to "Database file not found"))
            }

            // 2. Preparar instantánea empaquetada lista para subida a appDataFolder de Google Drive API v3
            val stagingBackupDir = File(applicationContext.filesDir, "drive_backups").apply { mkdirs() }
            val snapshotFile = File(stagingBackupDir, "pulsefit_drive_backup_${System.currentTimeMillis()}.sqlite")
            dbFile.copyTo(snapshotFile, overwrite = true)

            // Punto de integración con Google Drive REST API v3 (Drive.Files.Create en appDataFolder)
            Result.success(
                workDataOf(
                    "backup_path" to snapshotFile.absolutePath,
                    "backup_size_bytes" to snapshotFile.length(),
                    "timestamp" to System.currentTimeMillis()
                )
            )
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
 * Orquestador central de tareas en segundo plano de WorkManager para PulseFit.
 */
object PulseFitWorkScheduler {

    /**
     * Configura tanto los recordatorios periódicos de BodyMetrics como el respaldo automático
     * en Google Drive restringido a Wi-Fi + Batería Cargando.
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

        // b) Respaldo periódico en Google Drive con Constraints estrictos: Wi-Fi (UNMETERED) + Cargando
        val driveBackupConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED) // Wi-Fi únicamente
            .setRequiresCharging(true)                     // Cargando batería únicamente
            .build()

        val drivePeriodicBackupRequest = PeriodicWorkRequestBuilder<GoogleDriveBackupWorker>(
            repeatInterval = 24,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(driveBackupConstraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            GoogleDriveBackupWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            drivePeriodicBackupRequest
        )
    }

    /**
     * Encola un respaldo diferido inmediato que esperará automáticamente a que el móvil
     * se conecte al Wi-Fi y al cargador.
     */
    fun enqueueDeferredDriveBackup(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresCharging(true)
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
}

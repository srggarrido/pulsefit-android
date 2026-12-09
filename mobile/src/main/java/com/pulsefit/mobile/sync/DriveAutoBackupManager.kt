package com.pulsefit.mobile.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.pulsefit.core.data.local.PulseFitDatabase
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DriveAutoBackupState(
    val isLinked: Boolean = false,
    val fileName: String = "",
    val lastBackupTimestamp: Long = 0L,
    val lastStatusMessage: String = ""
) {
    fun formattedLastBackup(): String {
        if (lastBackupTimestamp <= 0L) return "Pendiente"
        val fmt = SimpleDateFormat("d MMM • HH:mm", Locale("es", "ES"))
        return fmt.format(Date(lastBackupTimestamp))
    }
}

/**
 * Gestor de copia de seguridad automática en Google Drive mediante Storage Access Framework (SAF)
 * con permisos persistentes (`takePersistableUriPermission`).
 *
 * El usuario selecciona UNA sola vez el archivo destino en su Google Drive (p. ej. `PulseFit_AutoBackup.sqlite`).
 * A partir de ese momento, cada vez que termina un entrenamiento, guarda medidas corporales o se ejecuta
 * el Worker periódico en segundo plano, PulseFit sobrescribe ese archivo automáticamente y Google Drive
 * lo sincroniza en la nube sin intervención manual.
 */
object DriveAutoBackupManager {
    private const val PREFS_NAME = "pulsefit_profile_prefs"
    private const val KEY_DRIVE_URI = "auto_backup_drive_uri"
    private const val KEY_DRIVE_NAME = "auto_backup_drive_name"
    private const val KEY_LAST_TS = "auto_backup_last_ts"
    private const val KEY_LAST_STATUS = "auto_backup_last_status"

    fun getState(context: Context): DriveAutoBackupState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uri = prefs.getString(KEY_DRIVE_URI, "").orEmpty()
        val name = prefs.getString(KEY_DRIVE_NAME, "PulseFit_AutoBackup.sqlite").orEmpty()
        val ts = prefs.getLong(KEY_LAST_TS, 0L)
        val status = prefs.getString(KEY_LAST_STATUS, "").orEmpty()
        return DriveAutoBackupState(
            isLinked = uri.isNotBlank(),
            fileName = name.ifBlank { "PulseFit_AutoBackup.sqlite" },
            lastBackupTimestamp = ts,
            lastStatusMessage = status
        )
    }

    fun getLinkedUri(context: Context): Uri? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DRIVE_URI, "").orEmpty()
        return if (raw.isNotBlank()) runCatching { Uri.parse(raw) }.getOrNull() else null
    }

    fun linkDriveUri(context: Context, uri: Uri): String {
        val appCtx = context.applicationContext
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            appCtx.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val displayName = resolveDisplayName(appCtx, uri) ?: "PulseFit_AutoBackup.sqlite"
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DRIVE_URI, uri.toString())
            .putString(KEY_DRIVE_NAME, displayName)
            .apply()
        return displayName
    }

    fun unlinkDriveUri(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_DRIVE_URI)
            .remove(KEY_DRIVE_NAME)
            .apply()
    }

    /**
     * Realiza una copia completa y atómica de la base de datos SQLite (con WAL checkpoint):
     * 1) Guarda una instantánea local rotativa (últimas 5 copias).
     * 2) Si hay un archivo de Google Drive vinculado, lo actualiza automáticamente.
     */
    suspend fun performBackupNow(context: Context): Pair<Boolean, String> {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return try {
            val db = PulseFitDatabase.getInstance(appCtx)
            db.flushWalForBackup()

            val dbFile = appCtx.getDatabasePath(PulseFitDatabase.DATABASE_NAME)
            if (!dbFile.exists()) {
                val msg = "No se encontró la base de datos local."
                prefs.edit().putString(KEY_LAST_STATUS, msg).apply()
                return false to msg
            }

            // 1. Instantánea local rotativa (máx. 5 archivos)
            val stagingDir = File(appCtx.filesDir, "drive_backups").apply { mkdirs() }
            val snapshotFile = File(stagingDir, "pulsefit_backup_${System.currentTimeMillis()}.sqlite")
            dbFile.copyTo(snapshotFile, overwrite = true)
            stagingDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".sqlite") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(5)
                ?.forEach { it.delete() }

            // 2. Escritura automática directa al archivo vinculado en Google Drive (SAF)
            val linkedUri = getLinkedUri(appCtx)
            if (linkedUri != null) {
                val stream = runCatching {
                    appCtx.contentResolver.openOutputStream(linkedUri, "wt")
                }.getOrNull() ?: appCtx.contentResolver.openOutputStream(linkedUri, "w")

                if (stream == null) {
                    val msg = "⚠️ No se pudo abrir el archivo de Google Drive. Vuelve a vincularlo en Perfil."
                    prefs.edit().putString(KEY_LAST_STATUS, msg).apply()
                    return false to msg
                }

                stream.use { out ->
                    dbFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                    out.flush()
                }

                val now = System.currentTimeMillis()
                val fileName = prefs.getString(KEY_DRIVE_NAME, "PulseFit_AutoBackup.sqlite").orEmpty()
                val msg = "☁️ Guardado automático en Google Drive ($fileName)"
                prefs.edit()
                    .putLong(KEY_LAST_TS, now)
                    .putString(KEY_LAST_STATUS, msg)
                    .apply()
                true to msg
            } else {
                val now = System.currentTimeMillis()
                val msg = "💾 Copia local guardada. Vincula Google Drive en Perfil para subida automática."
                prefs.edit()
                    .putLong(KEY_LAST_TS, now)
                    .putString(KEY_LAST_STATUS, msg)
                    .apply()
                true to msg
            }
        } catch (e: SecurityException) {
            val msg = "⚠️ Permiso de Google Drive caducado. Pulsa 'Cambiar archivo' para revincular."
            prefs.edit().putString(KEY_LAST_STATUS, msg).apply()
            false to msg
        } catch (e: Exception) {
            val msg = "⚠️ Error en copia automática: ${e.message ?: "desconocido"}"
            prefs.edit().putString(KEY_LAST_STATUS, msg).apply()
            false to msg
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}

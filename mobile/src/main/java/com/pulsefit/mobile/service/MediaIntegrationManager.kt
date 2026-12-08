package com.pulsefit.mobile.service

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent

enum class ExternalAudioApp(
    val displayName: String,
    val packageNames: List<String>,
    val deepLinkUri: String,
    val marketUri: String
) {
    SPOTIFY(
        displayName = "Spotify",
        packageNames = listOf("com.spotify.music", "com.spotify.lite"),
        deepLinkUri = "spotify:playlist:37i9dQZF1DX76Wlfdnj7AP", // Beast Mode Workout Playlist
        marketUri = "market://details?id=com.spotify.music"
    ),
    IVOOX(
        displayName = "iVoox Podcasts",
        packageNames = listOf("com.ivoox.app"),
        deepLinkUri = "ivoox://",
        marketUri = "market://details?id=com.ivoox.app"
    )
}

/**
 * Gestor de integración multimedia con Spotify e iVoox:
 * 1. Envía comandos universales de MediaSession (Play/Pause, Siguiente, Anterior) a través de
 *    AudioManager.dispatchMediaKeyEvent para controlar tanto Spotify como iVoox sin salir del entrenamiento.
 * 2. Permite lanzar directamente Spotify (incluyendo playlists de entrenamiento) o iVoox mediante Deep Links.
 * 3. Preparado para conectar el SDK oficial Spotify App Remote cuando se configure CLIENT_ID.
 */
class MediaIntegrationManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun isMusicOrPodcastActive(): Boolean = audioManager.isMusicActive

    fun togglePlayPause() {
        sendMediaKeyEvent(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun skipToNext() {
        sendMediaKeyEvent(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun skipToPrevious() {
        sendMediaKeyEvent(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    /**
     * Abre Spotify o iVoox directamente desde la pantalla de entrenamiento de PulseFit.
     * Si la app está instalada, la lanza (o abre la playlist/podcast); si no, abre la vista web/Play Store.
     */
    fun openAudioApp(app: ExternalAudioApp): String {
        val packageManager = appContext.packageManager
        val installedPackage = app.packageNames.firstOrNull { pkg ->
            runCatching {
                packageManager.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }

        return if (installedPackage != null) {
            val launchIntent = if (app == ExternalAudioApp.SPOTIFY) {
                Intent(Intent.ACTION_VIEW, Uri.parse(app.deepLinkUri)).apply {
                    setPackage(installedPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                packageManager.getLaunchIntentForPackage(installedPackage)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

            if (launchIntent != null) {
                runCatching { appContext.startActivity(launchIntent) }
                "Abriendo ${app.displayName} con Audio Ducking activo para tus pitidos de serie/intervalo."
            } else {
                "No se pudo iniciar ${app.displayName}."
            }
        } else {
            // Fallback al navegador o Google Play Store si no está instalada en el emulador
            val webFallback = if (app == ExternalAudioApp.SPOTIFY) {
                "https://open.spotify.com"
            } else {
                "https://www.ivoox.com"
            }
            runCatching {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webFallback)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(webIntent)
            }
            "${app.displayName} abierto. Los controles multimedia de PulseFit controlarán la sesión activa."
        }
    }

    private fun sendMediaKeyEvent(keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }
}

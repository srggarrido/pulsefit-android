package com.pulsefit.mobile

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import com.pulsefit.mobile.navigation.PulseFitNavHost
import com.pulsefit.mobile.ui.theme.PulseFitTheme
import com.pulsefit.mobile.widget.PulseFitWidgetUpdater
import com.pulsefit.mobile.worker.PulseFitWorkScheduler

@Immutable
data class ManualOrientationController(
    val isLandscape: Boolean = false,
    val toggleOrientation: () -> Unit = {}
)

val LocalManualOrientationController = compositionLocalOf { ManualOrientationController() }

class MainActivity : ComponentActivity() {
    private val pendingWidgetAction = mutableStateOf<Pair<String, Long>?>(null)
    private val isManualLandscape = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Desactivar giro automático por giroscopio: bloqueado en vertical salvo que el usuario pulse girar
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0F1115")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#171A21"))
        )

        // Programa los recordatorios periódicos de medidas corporales y el backup en Google Drive (Wi-Fi + Carga)
        PulseFitWorkScheduler.scheduleAllBackgroundTasks(applicationContext)

        handleWidgetIntent(intent)

        setContent {
            val orientationController = ManualOrientationController(
                isLandscape = isManualLandscape.value,
                toggleOrientation = {
                    val nextLandscape = !isManualLandscape.value
                    isManualLandscape.value = nextLandscape
                    requestedOrientation = if (nextLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }
            )
            CompositionLocalProvider(LocalManualOrientationController provides orientationController) {
                PulseFitTheme {
                    PulseFitNavHost(
                        widgetActionTrigger = pendingWidgetAction.value,
                        onWidgetActionConsumed = { pendingWidgetAction.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val action = intent?.getStringExtra(PulseFitWidgetUpdater.EXTRA_WIDGET_ACTION)
        if (!action.isNullOrBlank()) {
            pendingWidgetAction.value = action to System.currentTimeMillis()
            intent.removeExtra(PulseFitWidgetUpdater.EXTRA_WIDGET_ACTION)
        }
    }
}

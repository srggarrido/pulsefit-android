# PulseFit — Android + Wear OS

Aplicación nativa de entrenamiento inteligente para **Android** (`mobile`) y **Wear OS** (`wear`) diseñada en Jetpack Compose con estética oscura de alto contraste, GPS de superseries/circuitos, 137 ejercicios con animaciones 3D, seguimiento de récords personales (PR), widget motivacional de escritorio y sincronización en tiempo real con reloj Wear OS.

> **Privacidad e inicio limpio:** Esta versión comienza completamente desde cero (sin métricas personales precargadas, sin historial previo y sin claves ni direcciones de servidor privadas). Todos tus datos se guardan en local (SQLite Room) en tu propio dispositivo.

## Características principales

- **App Móvil Android (`mobile`):**
  - Navegación en 4 pestañas: **Entrenar**, **Historial y Récords (PR)**, **137 Ejercicios (GIF 3D + YouTube)** y **Perfil**.
  - **Entrenamiento activo:** tabla de series (`SERIE | ANTERIOR | KG | REPS | ✓`), detección de récords PR en tiempo real, enlace rápido de superseries (`🔗`), **GPS de Superseries y Circuitos** con auto-scroll, calentamiento/cardio con cronómetro y barra flotante de descanso.
  - **Widget de escritorio redimensionable** («PulseFit • Constancia y Marcas») con racha semanal, progreso del ciclo, volumen y botón directo `▶ Entrenar`.
  - **Tábata / HIIT** con soporte en segundo plano (`WakeLock`) y sincronización con el reloj.
  - **Coach IA opcional** (local por entrevista guiada o conectado a tu propia API Key de Google Gemini).
- **App de Reloj Wear OS (`wear`):**
  - Sensor óptico de pulso (BPM) en tiempo real y temporizadores de descanso/Tábata sincronizados vía Wearable DataLayer.
  - **Auto-arranque y auto-cierre** desde el móvil al iniciar o finalizar la sesión para ahorrar batería (el sensor óptico y la pantalla activa se detienen automáticamente en `onStop()`).

## Instalación rápida (APKs precompilados)

Descarga los APKs limpios desde la sección **[Releases](../../releases)**:
1. **`PulseFit-mobile.apk`**: instálalo en tu teléfono Android.
2. **`PulseFit-wear.apk`**: instálalo en tu reloj Wear OS (vía ADB / Depuración inalámbrica o app de transferencia).

## Compilación desde código fuente

Requiere JDK 17 y Android SDK (API 35):

```bash
# Crea local.properties apuntando a tu Android SDK
echo "sdk.dir=/ruta/a/tu/Android/sdk" > local.properties

# Compila ambas APKs (móvil y reloj)
./gradlew :mobile:assembleDebug :wear:assembleDebug
```

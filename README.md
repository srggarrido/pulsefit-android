# PulseFit — Android + Wear OS

Aplicación nativa de entrenamiento inteligente para **Android** (`mobile`) y **Wear OS** (`wear`) diseñada en Jetpack Compose con estética oscura de alto contraste, GPS de superseries/circuitos, 137 ejercicios con animaciones 3D, seguimiento de récords personales (PR), widget motivacional de escritorio y sincronización en tiempo real con reloj Wear OS.

> **Privacidad e inicio limpio:** Esta versión comienza completamente desde cero (sin métricas personales precargadas, sin historial previo y sin claves ni direcciones de servidor privadas). Todos tus datos se guardan en local (SQLite Room) en tu propio dispositivo.

## Características principales

- **App Móvil Android (`mobile` — v1.1.0):**
  - Navegación en 4 pestañas: **Entrenar**, **Historial y Récords (PR)**, **137 Ejercicios (GIF 3D + YouTube)** y **Perfil**.
  - **Historial inteligente + Gráficas (`v1.1.0`):** selector superior **«Este ciclo / Este mes / Total»**, tiempo formateado en **`Xh Ym`**, última sesión desplegada y anteriores compactas en 1 línea (desplegables al tocar, agrupadas por Mes/Semana), más pestaña **`📊 Gráficas`** con evolución de **Volumen por sesión** y **Peso máximo (kg) por ejercicio**.
  - **Guardado automático en Google Drive (`v1.1.0`):** vincula una sola vez un archivo en tu Google Drive desde **Perfil** (`PulseFit_AutoBackup.sqlite`) y PulseFit respaldará tu base de datos automáticamente tras cada entrenamiento y en segundo plano vía WorkManager.
  - **Entrenamiento activo:** tabla de series (`SERIE | ANTERIOR | KG / KG/MANC | REPS | ✓`), **progresión semanal inteligente en pirámide** según tus registros anteriores, detección clara de mejores marcas (`🏆 ¡Mejor marca!`), enlace rápido de superseries (`🔗`), **modo Circuito Continuo (0s entre estaciones, 90s al completar vuelta)** con interruptor rápido `🔁 Circuito / 🏋️ Series`, calentamiento en elíptica 5 min y **selector rápido de cardio final** (Bici, Elíptica, Remo Concept2 o Esquí Concept2 de 15 min).
  - **Volumen real en mancuernas bilaterales:** en ejercicios con dos mancuernas introduces el peso de una sola mancuerna (`KG/MANC`) y el volumen total multiplica automáticamente ×2 (sin duplicar ejercicios de 1 mancuerna como Goblet o Serrucho).
  - **Rotación manual sin giroscopio:** orientación vertical bloqueada para evitar giros accidentales en el gimnasio, con botón superior para rotar a horizontal a voluntad.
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

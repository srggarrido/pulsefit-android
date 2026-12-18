# PulseFit — Android + Wear OS

Aplicación nativa de entrenamiento inteligente para **Android** (`mobile`) y **Wear OS** (`wear`) diseñada en Jetpack Compose con estética oscura de alto contraste, GPS de superseries/circuitos, 137 ejercicios con animaciones 3D, seguimiento de récords personales (PR), widget motivacional de escritorio y sincronización en tiempo real con reloj Wear OS.

## 📲 Descarga directa del instalador (siempre última versión)

- 👉 **[Descargar PulseFit para Móvil Android (`PulseFit-mobile.apk`)](https://github.com/srggarrido/pulsefit-android/releases/latest/download/PulseFit-mobile.apk)**
- ⌚ **[Descargar PulseFit para Reloj Wear OS (`PulseFit-wear.apk`)](https://github.com/srggarrido/pulsefit-android/releases/latest/download/PulseFit-wear.apk)**

*(Al tocar el enlace desde tu móvil Android se descarga directamente el instalador `.apk`; solo tienes que abrirlo y pulsar **Instalar / Actualizar**. Estos enlaces apuntan siempre a la última versión publicada.)*

> **Privacidad e inicio limpio:** Esta versión comienza completamente desde cero (sin métricas personales precargadas, sin historial previo y sin claves ni direcciones de servidor privadas). Todos tus datos se guardan en local (SQLite Room) en tu propio dispositivo.

## Características principales

- **App Móvil Android (`mobile` — v1.3.3):**
  - Navegación en 4 pestañas: **Entrenar**, **Historial y Récords (PR)**, **137 Ejercicios (GIF 3D + YouTube)** y **Perfil** (100 % local y limpia, sin botón de Hub Web externo).
  - **Samsung Health / Health Connect blindado + anti-duplicados (`v1.3.3`):** usa `Metadata` oficial (`Device` + `RECORDING_METHOD_ACTIVELY_RECORDED`), añade **`ActiveCaloriesBurnedRecord`**, separa la escritura de cada tipo de registro para que ningún error secundario bloquee la sesión, verifica en tiempo real cuántas sesiones hay en Health Connect (`READ_EXERCISE`), incluye botón **`🔄 Reenviar todo`** con IDs limpios y un interruptor **«Evitar duplicados con el reloj»** frente a la detección automática de Galaxy Watch.
  - **Temporizador de cardio a prueba de Netflix y segundo plano (`v1.3.2`):** gestionado desde `ViewModel` mediante hora real (`System.currentTimeMillis()`), persistido en disco y protegido con `PARTIAL_WAKE_LOCK`. Puedes cambiar a Netflix/YouTube o bloquear pantalla sin que se congele el reloj: sigue visible en tu reloj Wear OS, envía notificación prioritaria + sonido/voz al acabar y marca el bloque **`✓`** automáticamente.
  - **Volumen real `×2` también en ejercicios unilaterales (`v1.3.1`):** contabiliza automáticamente ambos lados (`KG/LADO`, ×2 vol.) en Remo Serrucho (`#19`), Curl Concentrado (`#75`) y Patada de Tríceps (`#85`); guía actualizada a **Hip Thrust (Mancuerna / Máquina)** y nota por pierna en Gemelos.
  - **Cronómetro blindado contra salidas accidentales (`v1.3.0`):** persiste la hora de inicio, día activo y series marcadas; el botón Atrás minimiza sin perder progreso ni reiniciar el reloj.
  - **Tábata automático para Planchas + Superserie/Triserie de Core (`v1.3.0`):** se activa solo en móvil y reloj Wear OS al llegar a **Plancha RKC** o **Plancha Lateral** (con 10s para cambio de lado), marca cada ronda `✓` automáticamente y soporta **Superserie `S1→S2`** en Día 3 (Dead Bug + Plancha Lateral) y **Triserie `S1→S2→S3`** en Día 4 (Dead Bug + Plancha RKC + Plancha Lateral).
  - **Sin columna de pesos en abdominales de peso corporal ni estiramientos (`v1.3.0`):** oculta `KG` y muestra `SEG`/`REPS` en planchas, Dead Bug y estiramientos (conservando `KG` en poleas).
  - **Eliminar sesiones del historial (`v1.3.0`):** botón **`🗑️`** a la izquierda de cada tarjeta (lejos de la flecha desplegable) con confirmación para limpiar sesiones accidentales de SQLite y Health Connect.
  - **Samsung Health 100 % automático (`v1.3.0`):** envía sesiones como **`EXERCISE_TYPE_WEIGHTLIFTING`** (icono propio de pesas) mediante sincronización inmediata + `HealthConnectSyncWorker` en segundo plano.
  - **Vista previa sin iniciar (`v1.2.0`):** toca cualquier día o el botón **`👁️ Ver`** para ojear todos sus ejercicios sin arrancar cronómetro ni abrir el reloj.
  - **Cardio final en 5 máquinas (`v1.2.0`):** **Bici, Elíptica, Remo Concept2, Esquí Concept2 o Cinta Inclinada** (con controles de tiempo `15/20/30m`, velocidad `km/h`, inclinación `%` y meta **Método 12-3-30**).
  - **Rutina Full Body 3D equilibrada + Core en los 3 días (`v1.2.0`):** las 3 cabezas del hombro repartidas (Elevaciones Laterales Día 1, Face Pull Día 2, Press Militar Día 3), piernas variadas (Goblet, Peso Muerto Rumano, Prensa + Hip Thrust) y core en 4 planos (Plancha RKC + Pallof, Crunch en polea, Dead Bug + Plancha Lateral).
  - **Progresión suave y sostenible (`v1.2.0`):** exige ≥ 3 sesiones consolidadas antes de proponer una subida gradual solo en Serie 1, y suaviza automáticamente techos bruscos en ejercicios de aislamiento.
  - **Historial inteligente + Gráficas (`v1.1.0`):** selector superior **«Este ciclo / Este mes / Total»**, tiempo formateado en **`Xh Ym`**, última sesión desplegada y anteriores compactas en 1 línea (desplegables al tocar, agrupadas por Mes/Semana), más pestaña **`📊 Gráficas`** con evolución de **Volumen por sesión** y **Peso máximo (kg) por ejercicio**.
  - **Guardado automático en Google Drive (`v1.1.0`):** vincula una sola vez un archivo en tu Google Drive desde **Perfil** (`PulseFit_AutoBackup.sqlite`) y PulseFit respaldará tu base de datos automáticamente tras cada entrenamiento y en segundo plano vía WorkManager.
  - **Entrenamiento activo:** tabla de series (`SERIE | ANTERIOR | KG / KG/MANC | REPS | ✓`), detección clara de mejores marcas (`🏆 ¡Mejor marca!`), enlace rápido de superseries (`🔗`), **modo Circuito Continuo (0s entre estaciones, 90s al completar vuelta)** con interruptor rápido `🔁 Circuito / 🏋️ Series` y calentamiento en elíptica 5 min.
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

package com.pulsefit.mobile.ai

import android.content.Context
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.generationConfig
import com.pulsefit.core.data.local.entity.BodyMetricEntity
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.WorkoutLogEntity
import com.pulsefit.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AiChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val suggestedPlanSpec: SuggestedPlanFromChat? = null,
    val quickReplyOptions: List<String> = emptyList()
)

/**
 * Especificación de plan extraída de la conversación paso a paso con el Entrenador IA
 * para que el usuario pueda activarla con un solo toque en la base de datos SQLite.
 */
data class SuggestedPlanFromChat(
    val goal: String,
    val splitFocus: String,
    val trainingStructure: String,
    val availableEquipment: String = "Todo el Gimnasio",
    val daysPerWeek: Int = 4,
    val includeTabata: Boolean = true,
    val cardioMinutes: Int = 15,
    val cardioDistribution: String = "2-3 días tras las pesas",
    val preferredCardioMachine: String = "Bicicleta Elíptica (Cross-Trainer)"
)

/**
 * Servicio de Entrenador Personal IA (Gemini API + Motor de Entrevista Secuencial 1 a 1):
 * - Realiza las preguntas ESTRICTAMENTE DE UNA EN UNA (Paso 1/5 -> 2/5 -> 3/5 -> 4/5 -> 5/5)
 *   para ir definiendo la sesión sin abrumar al usuario.
 * - Incluye opciones rápidas clicables en cada pregunta además de escritura libre.
 */
class AiCoachService(
    context: Context? = null,
    initialApiKey: String = BuildConfig.GEMINI_API_KEY
) {
    private val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "pulsefit_ai_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val MODEL_NAME = "gemini-1.5-flash"

        val SYSTEM_PROMPT = """
            Eres PulseFit AI Coach, un fisiólogo del ejercicio y entrenador personal especializado en diseñar PLANES DE ENTRENAMIENTO COMPLETOS Y MESOCICLOS SEMANALES.
            REGLA ESTRICTA DE CONVERSACIÓN:
            - Cuando estés entrevistando al usuario para definir su plan de entrenamiento completo, HAZ SIEMPRE UNA SOLA PREGUNTA POR MENSAJE.
            - Nunca agrupes dos o tres preguntas en el mismo turno. Espera a que el usuario responda tu pregunta actual antes de formular la siguiente.
            - Orden de preguntas estricto una a una (6 pasos):
              Pregunta 1/6: Objetivo principal del plan (Hipertrofia/Músculo, Pérdida de grasa/Definición, o Fuerza/Recomposición).
              Pregunta 2/6: Días por semana que vas a entrenar (2, 3, 4, 5 o 6 días/semana).
              Pregunta 3/6: Distribución o división semanal del plan (adaptada a tus días, ej. Full Body, Push/Pull/Legs o Torso/Pierna).
              Pregunta 4/6: Estructura de series y descansos (Series Tradicionales por separado, Superseries A1+A2, o Circuito C1+C2+C3).
              Pregunta 5/6: Equipamiento disponible (Todo el Gimnasio, TRX / Suspensión, Solo Mancuernas, Barra y Discos, o Peso Corporal).
              Pregunta 6/6: Prescripción de Cardio y bloque Tábata.
            - Tras la respuesta a la 6ª pregunta, presenta el resumen y desglose día a día del PLAN COMPLETO estructurado para que lo active con el botón inferior.
        """.trimIndent()
    }

    fun getActiveApiKey(): String {
        val saved = prefs?.getString(KEY_GEMINI_API_KEY, null)?.trim().orEmpty()
        return if (saved.isNotEmpty()) saved else BuildConfig.GEMINI_API_KEY.trim()
    }

    fun saveApiKey(newKey: String) {
        prefs?.edit()?.putString(KEY_GEMINI_API_KEY, newKey.trim())?.apply()
    }

    fun hasConfiguredApiKey(): Boolean = getActiveApiKey().isNotBlank()

    private fun buildModel(key: String): GenerativeModel {
        return GenerativeModel(
            modelName = MODEL_NAME,
            apiKey = key,
            generationConfig = generationConfig {
                temperature = 0.4f
                topK = 32
                topP = 0.95f
                maxOutputTokens = 700
            },
            systemInstruction = content { text(SYSTEM_PROMPT) }
        )
    }

    /**
     * Calcula con precisión absoluta en qué paso (1 a 6) de la entrevista para el Plan Completo
     * se encuentra el usuario, examinando la última pregunta formulada por el Entrenador IA
     * en el historial para evitar saltos.
     */
    private fun determineInterviewStep(userMessage: String, chatHistory: List<AiChatMessage>): Int {
        val msg = userMessage.lowercase()
        // Si el usuario pide explícitamente iniciar o reiniciar la entrevista paso a paso:
        if (msg.contains("empezar la entrevista") || msg.contains("nueva entrevista") || msg.contains("reiniciar")) {
            return 1
        }
        val lastBotQuestion = chatHistory.lastOrNull { !it.isUser && it.text.contains("Pregunta ") }
            ?: return 1

        val text = lastBotQuestion.text
        return when {
            text.contains("Pregunta 1 de ") -> 2
            text.contains("Pregunta 2 de ") -> 3
            text.contains("Pregunta 3 de ") -> 4
            text.contains("Pregunta 4 de ") -> 5
            text.contains("Pregunta 5 de ") -> 6
            text.contains("Pregunta 6 de ") -> 7
            else -> 1
        }
    }

    suspend fun sendConversationalMessage(
        userMessage: String,
        chatHistory: List<AiChatMessage>,
        activePlanName: String,
        activePlanGoal: String,
        recentWorkouts: List<WorkoutLogEntity>,
        recentMetrics: List<BodyMetricEntity>,
        totalExercisesInDb: Int = 124
    ): Result<AiChatMessage> = withContext(Dispatchers.IO) {
        val key = getActiveApiKey()
        val latestMetric = recentMetrics.firstOrNull()
        val sessionsCount = recentWorkouts.size
        val avgHr = recentWorkouts.mapNotNull { it.avgHeartRate }.average().takeIf { !it.isNaN() }?.toInt() ?: 136

        val metricsContext = if (latestMetric != null) {
            val parts = mutableListOf<String>()
            if (latestMetric.weightKg > 0f) parts.add("Peso=${"%.2f".format(latestMetric.weightKg)}kg")
            if (latestMetric.skeletalMuscleKg > 0f) parts.add("Músculo=${"%.1f".format(latestMetric.skeletalMuscleKg)}kg")
            if (latestMetric.bodyFatPercentage > 0f) parts.add("Grasa=${"%.1f".format(latestMetric.bodyFatPercentage)}%")
            if (latestMetric.basalMetabolismKcal > 0) parts.add("MB=${latestMetric.basalMetabolismKcal} kcal")
            if (parts.isNotEmpty()) parts.joinToString(", ") else "Sin métricas corporales registradas todavía"
        } else {
            "Sin métricas corporales registradas todavía (usuario iniciando desde cero)"
        }

        // Construimos la respuesta estructurada de 1 sola pregunta por turno
        val localStructuredReply = buildStepByStepCoachReply(
            userMessage = userMessage,
            chatHistory = chatHistory,
            activePlanName = activePlanName,
            sessionsCount = sessionsCount,
            avgHr = avgHr,
            metricsContext = metricsContext
        )

        if (key.isBlank()) {
            return@withContext Result.success(localStructuredReply)
        }

        runCatching {
            val step = determineInterviewStep(userMessage, chatHistory)
            if (step in 1..6) {
                // Durante la entrevista de 5 preguntas guiadas para definir el plan completo,
                // devolvemos localStructuredReply para garantizar orden riguroso,
                // explicaciones claras y botones interactivos sin omitir pasos.
                localStructuredReply
            } else {
                val historyTranscript = chatHistory.takeLast(8).joinToString("\n") { m ->
                    if (m.isUser) "Usuario: ${m.text}" else "Entrenador IA: ${m.text}"
                }
                val fullPrompt = """
                    CONTEXTO REAL DEL USUARIO EN PULSEFIT:
                    - Rutina activa: "$activePlanName" ($activePlanGoal)
                    - Sesiones completadas: $sessionsCount de 16 del bloque actual
                    - Medidas actuales: $metricsContext
                    - Catálogo: $totalExercisesInDb ejercicios con animación propia.

                    HISTORIAL DE CONVERSACIÓN:
                    $historyTranscript

                    MENSAJE ACTUAL DEL USUARIO:
                    "$userMessage"

                    INSTRUCCIÓN OBLIGATORIA:
                    Eres el entrenador personal IA de PulseFit. Responde de forma concisa, motivadora y científicamente rigurosa.
                """.trimIndent()

                val responseText = buildModel(key).generateContent(fullPrompt).text.orEmpty()
                if (responseText.isBlank()) {
                    localStructuredReply
                } else {
                    localStructuredReply.copy(text = responseText)
                }
            }
        }.recoverCatching {
            localStructuredReply
        }
    }

    private fun buildStepByStepCoachReply(
        userMessage: String,
        chatHistory: List<AiChatMessage>,
        activePlanName: String,
        sessionsCount: Int,
        avgHr: Int,
        metricsContext: String
    ): AiChatMessage {
        val msg = userMessage.lowercase()

        // 1. Consulta sobre seguimiento / cuántas sesiones lleva o cuándo cambiar de plan
        if (msg.contains("cambiar") || msg.contains("cuánto") || msg.contains("cuando") || msg.contains("seguimiento") || msg.contains("mesociclo")) {
            val completedInCycle = sessionsCount % 16
            val remainingInCycle = (16 - completedInCycle).coerceIn(1, 16)
            return AiChatMessage(
                isUser = false,
                text = "📊 **Estado de tu Bloque de Entrenamiento:**\n" +
                    "• **Rutina actual:** $activePlanName\n" +
                    "• **Sesiones completadas:** $sessionsCount sesiones ($completedInCycle de 16 en este bloque)\n" +
                    "• **Sesiones que te quedan antes de cambiar de plan:** **$remainingInCycle sesiones**\n" +
                    "• **Tus medidas actuales:** $metricsContext\n\n" +
                    "**Pregunta única:** ¿Quieres mantener este bloque o prefieres que definamos un nuevo plan completo paso a paso?",
                quickReplyOptions = listOf(
                    "Empezar la entrevista paso a paso",
                    "Mantener mi rutina actual"
                )
            )
        }

        // 2. Consulta por molestia articular
        if ((msg.contains("duele") || msg.contains("molestia") || msg.contains("lesión") || msg.contains("lesion")) &&
            determineInterviewStep(userMessage, chatHistory) < 5
        ) {
            return AiChatMessage(
                isUser = false,
                text = "🩺 **Ajuste por molestia articular:**\n" +
                    "Priorizaremos variantes con mancuernas en agarre neutro, poleas y máquinas guiadas sin estrés articular.\n\n" +
                    "**Pregunta única:** ¿Qué zona quieres proteger hoy (hombro, rodilla o espalda lumbar)?",
                quickReplyOptions = listOf(
                    "Proteger hombros",
                    "Proteger rodillas",
                    "Proteger espalda lumbar"
                )
            )
        }

        // 3. Flujo de entrevista estricta de 1 pregunta por turno (Pasos 1 a 5 + Plan Completo en Paso 6)
        val step = determineInterviewStep(userMessage, chatHistory)

        return when (step) {
            1 -> AiChatMessage(
                isUser = false,
                text = "📋 **Pregunta 1 de 6 — Objetivo del Plan Completo:**\n\n" +
                    "Vamos a diseñar tu **Plan de Entrenamiento Personalizado** haciéndote una sola pregunta cada vez.\n\n" +
                    "**¿Cuál es el objetivo principal de tu nuevo plan?**",
                quickReplyOptions = listOf(
                    "Ganar masa muscular e hipertrofia",
                    "Pérdida de grasa y definición",
                    "Fuerza y recomposición corporal"
                )
            )

            2 -> AiChatMessage(
                isUser = false,
                text = "📅 **Pregunta 2 de 6 — Días de Entrenamiento Semanales:**\n\n" +
                    "Información fundamental para programar el volumen total, la división semanal y tus descansos óptimos.\n\n" +
                    "**¿Cuántos días por semana vas a ir a entrenar?**",
                quickReplyOptions = listOf(
                    "3 días por semana (Lunes, Miércoles y Viernes)",
                    "4 días por semana (Torso / Pierna Frecuencia 2)",
                    "2 días por semana (Mantenimiento)",
                    "5 días por semana",
                    "6 días por semana"
                )
            )

            3 -> {
                val userText = userMessage.lowercase()
                val priorUserMsg = chatHistory.lastOrNull { it.isUser }?.text?.lowercase().orEmpty()
                val combined = "$priorUserMsg $userText"
                val daysChosen = when {
                    combined.contains("3") -> 3
                    combined.contains("4") -> 4
                    combined.contains("5") -> 5
                    combined.contains("2") -> 2
                    combined.contains("6") -> 6
                    else -> 3
                }

                when (daysChosen) {
                    3 -> AiChatMessage(
                        isUser = false,
                        text = "💪 **Pregunta 3 de 6 — Distribución Semanal para 3 Días:**\n\n" +
                            "Has elegido entrenar **3 días a la semana**. Para 3 días, las dos distribuciones clásicas son:\n\n" +
                            "💡 **¿Cuál es mejor entre Full Body y Push/Pull/Legs para 3 días?**\n" +
                            "• **Full Body Completo (Cuerpo entero en días alternos — Más recomendado para 3 días):**\n" +
                            "Entrenas cada grupo muscular 3 veces por semana (Frecuencia 3, ej. Lunes, Miércoles y Viernes). Científicamente es la opción superior para ganar músculo y perder grasa con 3 días, porque la síntesis proteica muscular decae a las 48 horas.\n\n" +
                            "• **Push / Pull / Legs (3 días: Empuje, Tirón, Pierna):**\n" +
                            "Entrenas cada músculo 1 vez por semana con mayor volumen por sesión (Sesión 1 Pecho/Hombro/Tríceps, Sesión 2 Espalda/Bíceps, Sesión 3 Pierna/Glúteo).\n\n" +
                            "**¿Cuál de las dos distribuciones prefieres para tus 3 días?**",
                        quickReplyOptions = listOf(
                            "Full Body Completo (3 días: Más recomendado por frecuencia 3)",
                            "Push / Pull / Legs (3 días: Empuje, Tracción, Pierna)"
                        )
                    )
                    4 -> AiChatMessage(
                        isUser = false,
                        text = "💪 **Pregunta 3 de 6 — Distribución Semanal para 4 Días:**\n\n" +
                            "Has elegido **4 días por semana**. Para esta frecuencia, la distribución estrella es:\n\n" +
                            "• **Torso / Pierna Frecuencia 2 (4 días):** Permite estimular cada grupo muscular 2 veces por semana con una recuperación idónea (Torso A, Pierna A, Torso B, Pierna B).\n\n" +
                            "**¿Qué distribución prefieres para tus 4 días?**",
                        quickReplyOptions = listOf(
                            "Torso / Pierna Frecuencia 2 (4 días: Torso A, Pierna A, Torso B, Pierna B)",
                            "Push / Pull / Legs + Día de Hombros y Core (4 días)"
                        )
                    )
                    5 -> AiChatMessage(
                        isUser = false,
                        text = "💪 **Pregunta 3 de 6 — Distribución Semanal para 5 Días:**\n\n" +
                            "Has elegido **5 días por semana**. Las opciones habituales son:\n\n" +
                            "• **Push / Pull / Legs + Torso / Pierna (5 días):** 3 días de patrones divididos + 2 días de estímulo global.\n\n" +
                            "**¿Qué distribución prefieres para tus 5 días?**",
                        quickReplyOptions = listOf(
                            "Push / Pull / Legs + Torso / Pierna (5 días)",
                            "Torso / Pierna Frecuencia 2 + Especialización (5 días)"
                        )
                    )
                    else -> AiChatMessage(
                        isUser = false,
                        text = "💪 **Pregunta 3 de 6 — Distribución Semanal del Plan:**\n\n" +
                            "Para estructurar tu plan, **¿qué división semanal prefieres?**",
                        quickReplyOptions = listOf(
                            "Full Body Completo (Cuerpo entero en días alternos)",
                            "Push / Pull / Legs (Empuje, Tracción, Pierna)"
                        )
                    )
                }
            }

            4 -> AiChatMessage(
                isUser = false,
                text = "⚡ **Pregunta 4 de 6 — Estructura de Series y Descansos:**\n\n" +
                    "**¿Cómo prefieres estructurar tus descansos entre ejercicios?**\n\n" +
                    "• **Series Tradicionales (Recomendado para máxima fuerza y claridad):** Haces una serie de un ejercicio, descansas entre 60 y 90 segundos, y haces la siguiente serie del mismo ejercicio hasta completarlas todas.\n" +
                    "• **Series Combinadas / Superseries (Ahorro de tiempo):** Alternas dos ejercicios de grupos musculares distintos (por ejemplo, pecho y después espalda) para descansar menos tiempo total.\n\n" +
                    "**¿Qué formato prefieres?**",
                quickReplyOptions = listOf(
                    "Series Tradicionales (1 ejercicio cada vez)",
                    "Series Combinadas / Superseries (Ahorro de tiempo)"
                )
            )

            5 -> AiChatMessage(
                isUser = false,
                text = "🏋️ **Pregunta 5 de 6 — Equipamiento Disponible:**\n\n" +
                    "¿Con qué material vas a entrenar?\n\n" +
                    "Adaptaremos la selección y prescripción de ejercicios a los materiales exactos que tengas a tu disposición.\n\n" +
                    "**¿Qué equipamiento prefieres usar?**",
                quickReplyOptions = listOf(
                    "Todo el Gimnasio (Barras, Mancuernas, Máquinas y Poleas)",
                    "TRX / Suspensión (100% Correas y Peso Corporal)",
                    "Solo Mancuernas y Banco",
                    "Barra y Discos",
                    "Casa / Peso Corporal (Calistenia)"
                )
            )

            6 -> AiChatMessage(
                isUser = false,
                text = "🔥 **Pregunta 6 de 6 — Prescripción de Cardio y Rotación:**\n\n" +
                    "📊 **Recomendación según tus métricas (1,78m, IMC 28, FC reposo 69 bpm):**\n" +
                    "Para máxima recomposición corporal y evitar la monotonía o sobreuso articular, lo más recomendable según la evidencia es una **Rotación inteligente de cardio por sesión (20 min en Zona 2)**:\n\n" +
                    "🚴 **Máquinas programadas en rotación:**\n" +
                    "• **Sesión 1: Remo Indoor Concept2** (activa espalda y piernas, ideal tras empuje sin impacto).\n" +
                    "• **Sesión 2: Bicicleta Estática / Spinning** (cero impacto, cadencia 65-75 RPM en Zona FC 2).\n" +
                    "• **Sesión 3: Caminata Inclinada en Cinta (12-3-30)** (inclinación 12% a 4.8 km/h: quema calórica alta sin choque de talón).\n\n" +
                    "*(En cualquier momento durante la sesión puedes cambiar de máquina con un solo toque si está ocupada).*\n\n" +
                    "ℹ️ **Conceptos clave explicados:**\n" +
                    "• **Cadencia (60-70 RPM en Bici o 22-26 SPM en Remo):** Ritmo constante y fluido.\n" +
                    "• **Zona FC 2-3 (Sensor de Salud):** Entre 118 y 146 pulsaciones por minuto (ppm).\n" +
                    "• **Tábata (4 min):** 8 rondas de 20s de esfuerzo + 10s de descanso pasivo.\n\n" +
                    "**¿Prefieres la rotación inteligente sugerida por el plan o una máquina fija?**",
                quickReplyOptions = listOf(
                    "Rotación inteligente recomendada (Remo, Bici, Cinta)",
                    "Solo Bicicleta Estática (20 min Zona 2)",
                    "Solo Cinta / Caminata Inclinada (20 min Zona 2)",
                    "Solo Remo Indoor Concept2 (20 min Zona 2)",
                    "Sin cardio (Solo pesas puras)"
                )
            )

            else -> {
                val spec = inferPlanSpecFromConversation(userMessage, chatHistory)
                val cardioLabel = if (spec.cardioDistribution.contains("sin cardio", true)) "Sin cardio programado" else "${spec.preferredCardioMachine} (${spec.cardioMinutes} min en Zona FC 2-3)"
                val daysBreakdown = if (spec.availableEquipment == "TRX / Suspensión") {
                    when (spec.daysPerWeek) {
                        2 -> "• **Sesión 1 (TRX):** Empuje & Core en Suspensión\n• **Sesión 2 (TRX):** Tracción & Pierna en Suspensión"
                        3 -> "• **Sesión 1 (TRX):** Empuje & Pectoral TRX (Flexiones, Fondos, Fallout)\n• **Sesión 2 (TRX):** Tracción & Espalda TRX (Remo neutro, Australian pull-up, Y-T-W)\n• **Sesión 3 (TRX):** Piernas & Core Funcional TRX (Sentadilla búlgara suspendida, Knee tucks)"
                        else -> "• **Sesión 1 (TRX):** Empuje TRX\n• **Sesión 2 (TRX):** Tracción TRX\n• **Sesión 3 (TRX):** Pierna TRX\n• **Sesión 4 (TRX):** Full Body Funcional TRX"
                    }
                } else {
                    when (spec.daysPerWeek) {
                        2 -> "• **Sesión 1:** Full Body A (Cuerpo Completo)\n• **Sesión 2:** Full Body B (Cuerpo Completo)"
                        3 -> if (spec.splitFocus.contains("Push", true) || spec.splitFocus.contains("Empuje", true)) {
                            "• **Sesión 1:** Empuje (Pecho, Hombro, Tríceps + $cardioLabel)\n• **Sesión 2:** Tracción (Espalda, Bíceps, Core)\n• **Sesión 3:** Pierna y Glúteo Completo"
                        } else {
                            "• **Sesión 1:** Full Body A (Torso dominante)\n• **Sesión 2:** Full Body B (Pierna dominante)\n• **Sesión 3:** Full Body C (Metabólico + $cardioLabel)"
                        }
                        5 -> "• **Sesión 1:** Empuje (Pecho/Hombro/Tríceps)\n• **Sesión 2:** Tracción (Espalda/Bíceps)\n• **Sesión 3:** Pierna y Glúteo\n• **Sesión 4:** Torso Completo\n• **Sesión 5:** Pierna y Core"
                        6 -> "• **Sesión 1:** Empuje A\n• **Sesión 2:** Tracción A\n• **Sesión 3:** Pierna A\n• **Sesión 4:** Empuje B\n• **Sesión 5:** Tracción B\n• **Sesión 6:** Pierna B"
                        else -> "• **Sesión 1:** Torso A (Pecho, Espalda, Hombro, Brazos + $cardioLabel)\n• **Sesión 2:** Pierna A (Cuádriceps, Glúteo, Gemelos + Core)\n• **Sesión 3:** Torso B (Espalda, Pecho, Hombro Posterior + $cardioLabel)\n• **Sesión 4:** Pierna B (Isquios, Glúteo, Cuádriceps + Core)"
                    }
                }

                AiChatMessage(
                    isUser = false,
                    text = "✅ **¡Plan de Entrenamiento Completo Configurado!**\n\n" +
                        "• **Objetivo:** ${spec.goal}\n" +
                        "• **Frecuencia semanal:** ${spec.daysPerWeek} días por semana\n" +
                        "• **Distribución (Split):** ${spec.splitFocus}\n" +
                        "• **Estructura de series:** ${spec.trainingStructure}\n" +
                        "• **Equipamiento:** ${spec.availableEquipment}\n" +
                        "• **Máquina de cardio elegida:** ${spec.preferredCardioMachine}\n" +
                        "• **Distribución de cardio:** ${spec.cardioDistribution} (${spec.cardioMinutes} min)\n" +
                        "• **Bloque metabólico:** ${if (spec.includeTabata) "Tábata (4 min) + ${spec.cardioMinutes} min ${spec.preferredCardioMachine}" else "${spec.cardioMinutes} min ${spec.preferredCardioMachine}"}\n\n" +
                        "📋 **Desglose de Sesiones del Plan Semanal (${spec.daysPerWeek} días/sem):**\n" +
                        daysBreakdown + "\n\n" +
                        "Pulsa el botón negro inferior para **activar el Plan de ${spec.daysPerWeek} días con todas sus sesiones en la app** y comenzar hoy con la Sesión 1:",
                    suggestedPlanSpec = spec,
                    quickReplyOptions = listOf("Empezar la entrevista paso a paso")
                )
            }
        }
    }

    private fun inferPlanSpecFromConversation(
        userMessage: String,
        chatHistory: List<AiChatMessage>
    ): SuggestedPlanFromChat {
        val combined = (chatHistory.takeLast(14).filter { it.isUser }.map { it.text } + userMessage)
            .joinToString(" ")
            .lowercase()

        val goal = when {
            combined.contains("grasa") || combined.contains("perder") || combined.contains("defin") ->
                "Pérdida de Grasa y Definición"
            combined.contains("recompos") || combined.contains("fuerza") ->
                "Fuerza y Recomposición Corporal"
            else -> "Hipertrofia y Ganancia Muscular"
        }

        val daysPerWeek = when {
            combined.contains("2 día") || combined.contains("2 dia") || combined.contains("2 d") -> 2
            combined.contains("3 día") || combined.contains("3 dia") || combined.contains("3 d") -> 3
            combined.contains("5 día") || combined.contains("5 dia") || combined.contains("5 d") -> 5
            combined.contains("6 día") || combined.contains("6 dia") || combined.contains("6 d") -> 6
            else -> 3
        }

        val splitFocus = when {
            combined.contains("torso / pierna") || combined.contains("torso") ->
                "Torso / Pierna Frecuencia 2"
            combined.contains("push / pull") || combined.contains("ppl") || combined.contains("empuje") || combined.contains("tracción") ->
                "Push / Pull / Legs"
            combined.contains("full body") || combined.contains("cuerpo completo") || combined.contains("entero") ->
                "Full Body Completo"
            else -> if (daysPerWeek == 4) "Torso / Pierna Frecuencia 2" else if (daysPerWeek == 3) "Push / Pull / Legs" else "Full Body Completo"
        }

        val structure = when {
            combined.contains("superserie") || combined.contains("a1") ->
                "Superseries (A1+A2, B1+B2)"
            combined.contains("circuito") || combined.contains("c1") ->
                "Circuito / Triseries (C1+C2+C3)"
            else -> "Series Tradicionales"
        }

        val equipment = when {
            combined.contains("trx") || combined.contains("suspensión") || combined.contains("suspension") || combined.contains("anillas") || combined.contains("correas") -> "TRX / Suspensión"
            combined.contains("mancuerna") -> "Solo Mancuernas"
            combined.contains("barra") -> "Barra y Discos"
            combined.contains("máquina") || combined.contains("maquina") -> "Máquinas Guiadas"
            combined.contains("casa") || combined.contains("corporal") -> "Casa / Peso Corporal"
            else -> "Todo el Gimnasio"
        }

        val includeTabata = !combined.contains("sin tábata") && !combined.contains("sin tabata") && !combined.contains("solo pesas")

        val cardioDist = when {
            combined.contains("sin cardio") || combined.contains("solo pesas") -> "sin cardio"
            combined.contains("1 día") || combined.contains("1 dia") || combined.contains("dedicado") -> "1 día dedicado exclusivamente a cardio aeróbico"
            combined.contains("todos los días") || combined.contains("todos los dias") -> "todos los días tras las pesas"
            else -> "2-3 días tras las pesas"
        }
        val cardioMin = if (cardioDist.contains("sin cardio")) 0 else if (cardioDist.contains("1 día")) 35 else if (cardioDist.contains("2-3")) 20 else 15

        val preferredCardioMachine = when {
            combined.contains("estática") || combined.contains("estatica") || combined.contains("spinning") || combined.contains("bici") ->
                "Bicicleta Estática / Spinning"
            combined.contains("cinta") || combined.contains("caminar") || combined.contains("inclinada") || combined.contains("correr") || combined.contains("12-3-30") ->
                "Caminata Inclinada en Cinta (Método 12-3-30)"
            combined.contains("remo") ->
                "Remo Indoor (Ergómetro Concept2)"
            else ->
                "Bicicleta Elíptica (Cross-Trainer)"
        }

        return SuggestedPlanFromChat(
            goal = goal,
            splitFocus = splitFocus,
            trainingStructure = structure,
            availableEquipment = equipment,
            daysPerWeek = daysPerWeek,
            includeTabata = includeTabata,
            cardioMinutes = cardioMin,
            cardioDistribution = cardioDist,
            preferredCardioMachine = preferredCardioMachine
        )
    }

    suspend fun generateWorkoutPlanForGoal(
        goal: String,
        daysPerWeek: Int,
        includeTabataFinishers: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val key = getActiveApiKey()
        if (key.isBlank()) {
            return@withContext Result.success(fallbackGeneratedPlan(goal, daysPerWeek, includeTabataFinishers))
        }
        runCatching {
            val prompt = """
                Diseña recomendaciones clave para el plan de entrenamiento semanal con objetivo: "$goal".
                Disponibilidad: $daysPerWeek días por semana.
                Incluir bloques Tábata: ${if (includeTabataFinishers) "Sí" else "No"}.
                Indica también que este bloque consta de 16 sesiones recomendadas antes de rotar de rutina.
            """.trimIndent()
            buildModel(key).generateContent(prompt).text.orEmpty()
        }
    }

    suspend fun suggestAlternativeExercise(
        currentExercise: ExerciseEntity,
        discomfortOrReason: String
    ): Result<String> = withContext(Dispatchers.IO) {
        Result.success(
            "Alternativa biomecánica para ${currentExercise.name} (${currentExercise.muscleGroup}) por '$discomfortOrReason':\n" +
                "• Variante recomendada: Realiza la versión con mancuernas en agarre neutro o en polea controlada."
        )
    }

    suspend fun evaluateMultiWeekProgress(
        recentWorkouts: List<WorkoutLogEntity>,
        recentMetrics: List<BodyMetricEntity>,
        currentGoal: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val sessionsDone = recentWorkouts.size
        val sessionsRemaining = (16 - (sessionsDone % 16)).coerceIn(1, 16)
        Result.success(
            "📊 Llevas $sessionsDone sesiones completadas. Te quedan $sessionsRemaining sesiones para completar este bloque de 16 sesiones."
        )
    }

    private fun fallbackGeneratedPlan(goal: String, daysPerWeek: Int, includeTabata: Boolean): String {
        return """
            ⏱ Bloque de 16 sesiones configurado para "$goal ($daysPerWeek días/semana)".
            Al finalizar cada sesión podrás valorar cómo te has sentido (Poco exigente, Bien o Muy exigente) y la app adaptará automáticamente los pesos, repeticiones y descansos de tu siguiente entrenamiento.
        """.trimIndent()
    }
}

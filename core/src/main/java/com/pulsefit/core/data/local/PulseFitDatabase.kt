package com.pulsefit.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pulsefit.core.data.local.dao.BodyMetricDao
import com.pulsefit.core.data.local.dao.ExerciseDao
import com.pulsefit.core.data.local.dao.WorkoutLogDao
import com.pulsefit.core.data.local.dao.WorkoutPlanDao
import com.pulsefit.core.data.local.entity.BodyMetricEntity
import com.pulsefit.core.data.local.entity.ExerciseEntity
import com.pulsefit.core.data.local.entity.RoutineExerciseEntity
import com.pulsefit.core.data.local.entity.SetLogEntity
import com.pulsefit.core.data.local.entity.WorkoutLogEntity
import com.pulsefit.core.data.local.entity.WorkoutModality
import com.pulsefit.core.data.local.entity.WorkoutPlanEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutPlanEntity::class,
        RoutineExerciseEntity::class,
        WorkoutLogEntity::class,
        SetLogEntity::class,
        BodyMetricEntity::class
    ],
    version = 15,
    exportSchema = false
)
abstract class PulseFitDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutPlanDao(): WorkoutPlanDao
    abstract fun workoutLogDao(): WorkoutLogDao
    abstract fun bodyMetricDao(): BodyMetricDao

    suspend fun flushWalForBackup() {
        bodyMetricDao().checkpointWal(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)"))
    }

    /**
     * Garantiza que la base de datos SQLite tenga cargado el catálogo maestro completo de 137 ejercicios
     * (peso libre, poleas, máquinas, calistenia, bandas, movilidad, HIIT, cardio, ergómetros Concept2 y TRX)
     * y los 9 planes base (incluyendo Rutina Gimnasio 3 Días, Rutina TRX 3 Días, Superseries y Circuitos).
     */
    suspend fun ensureSeeded() {
        try {
            val count = exerciseDao().countExercises()
            if (count < 137 || workoutPlanDao().countPlans() < 9) {
                seedInitialData(this)
            } else {
                val all = exerciseDao().getAllExercises()
                if (all.none { it.id == 135L } || all.none { it.id == 136L } || all.none { it.id == 137L }) {
                    seedInitialData(this)
                }
                val ex127 = all.find { it.id == 127L }
                if (ex127 != null && !ex127.name.contains("Elíptica")) {
                    exerciseDao().insertExercise(
                        ex(127L, "Calentamiento (5 min Elíptica / Cardio suave)", "Calentamiento General • Cardio y Articulaciones", "5 minutos a ritmo moderado en bicicleta elíptica, cinta o remo para elevar la temperatura corporal y preparar las articulaciones antes del entrenamiento con cargas.", "ELLIPTICAL", "Beginner", WorkoutModality.CARDIO)
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("PulseFit", "Error in ensureSeeded: ${e.message}")
        }
    }

    companion object {
        const val DATABASE_NAME = "pulsefit_db.sqlite"

        val MIGRATION_11_15 = object : Migration(11, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE routine_exercises ADD COLUMN targetRepsDisplay TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_12_15 = object : Migration(12, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE routine_exercises ADD COLUMN targetRepsDisplay TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_13_15 = object : Migration(13, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE routine_exercises ADD COLUMN targetRepsDisplay TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE routine_exercises ADD COLUMN targetRepsDisplay TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE routine_exercises ADD COLUMN targetRepsDisplay TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
            }
        }

        @Volatile
        private var INSTANCE: PulseFitDatabase? = null

        fun getInstance(context: Context): PulseFitDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): PulseFitDatabase {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            return Room.databaseBuilder(
                context,
                PulseFitDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_11_15, MIGRATION_12_15, MIGRATION_13_15, MIGRATION_14_15, MIGRATION_13_14)
                .fallbackToDestructiveMigration()
                .fallbackToDestructiveMigrationOnDowngrade()
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        scope.launch {
                            getInstance(context).ensureSeeded()
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        scope.launch {
                            getInstance(context).ensureSeeded()
                        }
                    }
                })
                .build()
        }

        private fun ex(
            id: Long,
            name: String,
            muscleGroup: String,
            description: String,
            pattern: String,
            difficulty: String = "Intermediate",
            modality: WorkoutModality = WorkoutModality.STRENGTH
        ) = ExerciseEntity(
            id = id,
            name = name,
            muscleGroup = muscleGroup,
            description = description,
            animationUrlOrAsset = pattern,
            difficultyLevel = difficulty,
            defaultModality = modality.name
        )

        internal suspend fun seedInitialData(database: PulseFitDatabase) {
            val exercises = listOf(
                // =========================================================================
                // 1. PECHO (CHEST — 16 EJERCICIOS: Mancuernas, Barra, Máquinas, Poleas, Calistenia)
                // =========================================================================
                ex(1L, "Press de Banca Plano con Mancuernas", "Pecho • Peso Libre", "Retrae las escápulas sobre el banco plano, apoya los pies firmes y baja las mancuernas en ángulo de 45° respecto al torso.", "BENCH_PRESS"),
                ex(2L, "Press de Banca Plano con Barra Olímpica", "Pecho • Peso Libre", "Agarra la barra ligeramente más ancho que los hombros, realiza arco lumbar natural y empuja verticalmente.", "BENCH_PRESS"),
                ex(3L, "Press Inclinado con Barra (30°)", "Pecho Superior • Peso Libre", "En banco inclinado a 30°, desciende la barra hacia la clavícula alta controlando la fase excéntrica.", "INCLINE_PRESS"),
                ex(4L, "Press Inclinado con Mancuernas", "Pecho Superior • Peso Libre", "En banco a 30-45°, baja las mancuernas estirando el haz clavicular del pectoral y junta arriba sin chocar.", "INCLINE_PRESS"),
                ex(5L, "Press Declinado con Barra / Mancuernas", "Pecho Inferior • Peso Libre", "En banco declinado, lleva la carga hacia la línea baja del esternón enfatizando las fibras costales.", "BENCH_PRESS"),
                ex(6L, "Press de Pecho en Máquina Convergente (Hammer)", "Pecho • Máquina", "Ajusta el asiento para que los agarres queden a mitad del pecho y extiende los brazos manteniendo los hombros atrás.", "BENCH_PRESS", "Beginner"),
                ex(7L, "Press de Pecho en Multipower (Máquina Smith)", "Pecho • Máquina Guiada", "Aprovecha la estabilidad del riel guiado para exprimir la tensión mecánica sobre el pectoral con máxima seguridad.", "BENCH_PRESS", "Beginner"),
                ex(8L, "Aperturas Planas con Mancuernas", "Pecho • Aislamiento", "Con ligera flexión fija en los codos, abre los brazos en arco amplio sintiendo el estiramiento pectoral.", "CHEST_FLY", "Beginner"),
                ex(9L, "Aperturas Inclinadas con Mancuernas", "Pecho Superior • Aislamiento", "En banco a 30°, abre los brazos en semicírculo y cierra proyectando los codos hacia dentro.", "CHEST_FLY", "Beginner"),
                ex(10L, "Contractora de Pecho en Máquina (Pec Deck)", "Pecho • Máquina", "Mantén la espalda pegada al respaldo y junta los brazos frente al esternón sosteniendo 1 segundo la contracción.", "CHEST_FLY", "Beginner"),
                ex(11L, "Cruce de Poleas Altas (Cable Crossover)", "Pecho Inferior • Polea", "Da un paso al frente e inclina ligeramente el torso, llevando las manos desde arriba hacia abajo frente al abdomen.", "CHEST_FLY"),
                ex(12L, "Cruce de Poleas Bajas (Ascendente)", "Pecho Superior • Polea", "Con las poleas abajo, eleva los brazos en arco ascendente hasta la altura de la barbilla para aislar el pecho superior.", "CHEST_FLY"),
                ex(13L, "Fondos en Paralelas para Pecho (Dips)", "Pecho Inferior y Tríceps • Calistenia", "Inclina el torso 30° hacia delante, baja hasta pasar los 90° en el codo y empuja con fuerza.", "DIP_PUSHUP", "Advanced"),
                ex(14L, "Flexiones Atléticas Clásicas (Push-Ups)", "Pecho y Core • Calistenia", "Cuerpo en línea recta, abdomen compacto y pecho rozando el suelo con codos a 45°.", "PUSH_UP", "Beginner"),
                ex(15L, "Flexiones Inclinadas (Manos en Banco/Cajón)", "Pecho Inferior y Core • Calistenia", "Apoya las manos en un banco o cajón elevado manteniendo el cuerpo en plancha para realizar flexiones controladas.", "PUSH_UP", "Beginner"),
                ex(16L, "Pull-Over con Mancuerna en Banco", "Pecho y Dorsal • Peso Libre", "Tumbado transversalmente, lleva la mancuerna detrás de la cabeza con codos semirrígidos expandiendo la caja torácica.", "BENCH_PRESS"),

                // =========================================================================
                // 2. ESPALDA (BACK — 16 EJERCICIOS: Barra, Poleas, Máquinas, Dominadas)
                // =========================================================================
                ex(17L, "Remo con Barra Prono a 45°", "Espalda • Peso Libre", "Inclina el torso a 45° con columna neutra y tracciona la barra hacia la parte baja del abdomen.", "BARBELL_ROW"),
                ex(18L, "Remo Pendlay con Barra desde el Suelo", "Espalda y Dorsal • Peso Libre", "Con torso paralelo al suelo, inicia cada repetición desde el piso tirando de la barra con potencia al abdomen.", "BARBELL_ROW"),
                ex(19L, "Remo Unilateral con Mancuerna (Serrucho)", "Espalda Media • Peso Libre", "Apoya rodilla y mano en banco, lleva la mancuerna en arco hacia tu cadera manteniendo la espalda plana.", "BARBELL_ROW", "Beginner"),
                ex(20L, "Remo con Mancuernas Inclinado (Dumbbell Row)", "Espalda Alta • Peso Libre", "Torso flexionado hacia adelante con espalda neutra, rema con ambas mancuernas juntando escápulas.", "BARBELL_ROW", "Beginner"),
                ex(21L, "Remo en Punta (Barra T / Landmine)", "Espalda Densidad • Máquina/Barra", "Mantén las rodillas flexionadas y el pecho alto mientras tiras del agarre neutro hacia el esternón.", "BARBELL_ROW"),
                ex(22L, "Jalón al Pecho en Polea Alta (Agarre Ancho)", "Espalda (Dorsales) • Polea", "Deprime las escápulas y lleva la barra hacia la clavícula proyectando los codos hacia abajo.", "LAT_PULLDOWN", "Beginner"),
                ex(23L, "Jalón al Pecho con Agarre Neutro / Triángulo", "Espalda (Dorsal Ancho) • Polea", "Utiliza el agarre cerrado en V e inclínate levemente atrás llevando el maneral al esternón.", "LAT_PULLDOWN", "Beginner"),
                ex(24L, "Jalón en Polea con Agarre Supino", "Dorsales y Bíceps • Polea", "Agarre a la anchura de los hombros con palmas hacia ti, bajando los codos pegados al costado.", "LAT_PULLDOWN", "Beginner"),
                ex(25L, "Pull-Over en Polea Alta con Cuerda/Barra", "Dorsales (Aislamiento) • Polea", "Con brazos casi extendidos e inclinado al frente, lleva la barra en arco desde la frente hasta los muslos.", "TRICEP_PUSHDOWN"),
                ex(26L, "Remo en Polea Baja Sentado (Gironda)", "Espalda Media • Polea", "Torso erguido, tira del agarre hacia el abdomen y retrae las escápulas al máximo durante 1 segundo.", "SEATED_ROW", "Beginner"),
                ex(27L, "Remo en Máquina Convergente (Hammer Strength)", "Espalda • Máquina", "Apoya el pecho en la almohadilla de la máquina y tracciona de forma unilateral o bilateral.", "SEATED_ROW", "Beginner"),
                ex(28L, "Dominadas Pronas Lastradas / Libres (Pull-Ups)", "Espalda y Bíceps • Calistenia", "Parte de extensión completa colgado y sube hasta superar la barra con la barbilla sin balanceo.", "PULL_UP", "Advanced"),
                ex(29L, "Dominadas Supinas / Neutras (Chin-Ups)", "Espalda y Bíceps • Calistenia", "Con palmas enfrentadas o hacia ti, tracciona acercando el pecho a la barra.", "PULL_UP"),
                ex(30L, "Remo Invertido en Barra / TRX (Australian Pull-Up)", "Espalda y Core • Calistenia", "Cuerpo recto colgado bajo barra baja o anillas, tira del pecho hacia la barra juntando escápulas.", "SEATED_ROW", "Beginner"),
                ex(31L, "Hiperextensiones Lumbares / Glúteo en Banco 45°", "Erectores Espinales y Glúteo • Máquina", "Flexiona desde la cadera manteniendo la columna neutra y sube apretando glúteos sin hiperextender.", "ROMANIAN_DEADLIFT", "Beginner"),
                ex(32L, "Remo Meadows en Landmine", "Espalda Superior y Dorsal • Peso Libre", "Colócate perpendicular al extremo de la barra y rema proyectando el codo alto para máximo estiramiento.", "BARBELL_ROW", "Advanced"),

                // =========================================================================
                // 3. PIERNAS Y GLÚTEO (LEGS & GLUTES — 22 EJERCICIOS: Libres, Prensa, Máquinas)
                // =========================================================================
                ex(33L, "Sentadilla Goblet Profunda con Mancuerna/Kettlebell", "Piernas y Glúteo • Peso Libre", "Sujeta la pesa pegada al esternón, mantén el torso erguido y desciende rompiendo el paralelo.", "GOBLET_SQUAT", "Beginner"),
                ex(34L, "Sentadilla Trasera con Barra Olímpica (Back Squat)", "Piernas (Cuádriceps/Glúteo) • Peso Libre", "Apoya la barra sobre trapecios, activa el core (bracing) y desciende con control empujando el suelo al subir.", "BACK_SQUAT"),
                ex(35L, "Sentadilla Frontal con Barra (Front Squat)", "Cuádriceps y Core • Peso Libre", "Barra apoyada sobre los deltoides anteriores con codos altos para mantener el torso totalmente vertical.", "GOBLET_SQUAT", "Advanced"),
                ex(36L, "Sentadilla en Multipower (Máquina Smith)", "Piernas y Glúteo • Máquina Guiada", "Adelanta ligeramente los pies para focalizar cuádriceps y glúteo manteniendo la espalda estable.", "BACK_SQUAT", "Beginner"),
                ex(37L, "Sentadilla Hack con Barra (Trasera)", "Cuádriceps y Glúteo • Peso Libre", "Sujeta la barra por detrás de los muslos con agarre prono y desciende verticalmente con espalda neutra.", "BACK_SQUAT"),
                ex(38L, "Sentadilla Sumo con Mancuerna", "Aductores y Glúteo • Peso Libre", "Separa los pies con punteras a 45° y desciende verticalmente sujetando la mancuerna entre las piernas.", "GOBLET_SQUAT", "Beginner"),
                ex(39L, "Prensa de Piernas Inclinada 45°", "Cuádriceps y Glúteo • Máquina", "Sacro siempre pegado al asiento, baja hasta 90° de flexión y empuja sin bloquear las rodillas.", "BACK_SQUAT", "Beginner"),
                ex(40L, "Prensa de Piernas Horizontal en Máquina", "Piernas • Máquina", "Ideal para trabajar con seguridad articular; empuja con toda la planta del pie de forma fluida.", "BACK_SQUAT", "Beginner"),
                ex(41L, "Extensión de Cuádriceps en Máquina (Sillón)", "Cuádriceps (Aislamiento) • Máquina", "Ajusta el rodillo sobre el empeine, extiende las piernas por completo y aguanta 1 segundo arriba.", "GOBLET_SQUAT", "Beginner"),
                ex(42L, "Peso Muerto Rumano con Barra (RDL)", "Isquiosurales y Glúteo • Peso Libre", "Lleva la cadera hacia atrás deslizando la barra pegada a los muslos hasta sentir estiramiento en isquios.", "ROMANIAN_DEADLIFT"),
                ex(43L, "Peso Muerto Rumano con Mancuernas", "Isquiosurales y Glúteo • Peso Libre", "Bisagra pura de cadera con rodillas semirrígidas y mancuernas rozando las espinillas.", "ROMANIAN_DEADLIFT", "Beginner"),
                ex(44L, "Peso Muerto Convencional con Barra", "Cadena Posterior Total • Peso Libre", "Pies bajo la barra, pecho alto, toma aire abdominal y empuja el suelo subiendo hombros y cadera a la vez.", "ROMANIAN_DEADLIFT", "Advanced"),
                ex(45L, "Peso Muerto Sumo con Barra", "Glúteo, Aductores y Espalda • Peso Libre", "Postura ancha con brazos por dentro de las rodillas, torso más vertical y empuje potente de cadera.", "ROMANIAN_DEADLIFT"),
                ex(46L, "Curl Femoral Tumbado en Máquina", "Isquiosurales • Máquina", "Mantén la pelvis pegada al banco al flexionar las rodillas llevando el rodillo hacia los glúteos.", "HIP_THRUST", "Beginner"),
                ex(47L, "Curl Femoral Sentado en Máquina", "Isquiosurales • Máquina", "Aprovecha el mayor estiramiento en flexión de cadera para contraer los isquios con máximo rango.", "SEATED_ROW", "Beginner"),
                ex(48L, "Zancadas Búlgaras con Mancuernas", "Piernas y Glúteo Unilateral • Peso Libre", "Empeine trasero en banco; desciende verticalmente y empuja con el talón de la pierna delantera.", "LUNGE"),
                ex(49L, "Zancadas Caminando / Estáticas (Lunges)", "Piernas y Glúteo • Peso Libre", "Da un paso largo al frente y flexiona ambas rodillas a 90° manteniendo el tronco erguido.", "LUNGE", "Beginner"),
                ex(50L, "Subida al Cajón con Mancuernas (Step-Up)", "Glúteo y Cuádriceps • Peso Libre", "Sube al banco impulsándote exclusivamente con el talón de la pierna apoyada arriba sin saltar con la de abajo.", "LUNGE"),
                ex(51L, "Hip Thrust (Mancuerna / Máquina)", "Glúteo Mayor • Mancuerna / Máquina", "Apoya las escápulas en el banco con una mancuerna sobre la cadera (usa esterilla doblada si lo prefieres) o en máquina de Hip Thrust; extiende la pelvis apretando el glúteo 1s arriba.", "HIP_THRUST"),
                ex(52L, "Abductores de Cadera en Máquina (Glúteo Medio)", "Glúteo Medio y Cadera • Máquina", "Abre las piernas contra las almohadillas de forma controlada y sostén 1 segundo en máxima apertura.", "HIP_THRUST", "Beginner"),
                ex(53L, "Elevación de Gemelos de Pie en Máquina/Multipower", "Gemelos (Gastrocnemio) • Máquina", "Estira el talón abajo durante 1 segundo y sube hasta máxima contracción sobre la puntera.", "CALF_RAISE", "Beginner"),
                ex(54L, "Elevación de Gemelos Sentado (Sóleo)", "Sóleo y Tobillo • Máquina", "Con las rodillas a 90°, realiza el recorrido completo del tobillo para aislar el músculo sóleo.", "CALF_RAISE", "Beginner"),

                // =========================================================================
                // 4. HOMBROS Y TRAPECIO (SHOULDERS — 14 EJERCICIOS)
                // =========================================================================
                ex(55L, "Press Militar con Mancuernas Sentado", "Hombros (Deltoides) • Peso Libre", "Con espalda apoyada y codos a 30° en plano escapular, empuja las mancuernas sobre la cabeza.", "OVERHEAD_PRESS"),
                ex(56L, "Press Militar Sentado con Barra", "Hombros y Tríceps • Peso Libre", "Sentado en banco con respaldo erguido, empuja la barra desde la clavícula verticalmente sobre la cabeza.", "OVERHEAD_PRESS"),
                ex(57L, "Press Arnold con Mancuernas", "Hombros (3 Cabezas) • Peso Libre", "Inicia con palmas hacia ti a la altura del mentón y gira las muñecas mientras empujas hacia arriba.", "OVERHEAD_PRESS"),
                ex(58L, "Press Landmine Angular de Hombro", "Hombros y Core • Peso Libre", "Sujeta el extremo de la barra landmine y empuja diagonalmente hacia arriba con gran estabilidad articular.", "OVERHEAD_PRESS", "Beginner"),
                ex(59L, "Elevaciones Laterales con Mancuernas", "Hombro Lateral • Aislamiento", "Eleva los brazos hacia los lados liderando con los codos hasta la línea de los hombros.", "LATERAL_RAISE", "Beginner"),
                ex(60L, "Elevaciones Laterales Unilaterales en Polea Baja", "Hombro Lateral • Polea", "Tensión constante desde el inicio del recorrido cruzando el cable por delante o detrás del cuerpo.", "LATERAL_RAISE"),
                ex(61L, "Elevaciones Laterales en Máquina", "Hombro Lateral • Máquina", "Apoya los antebrazos en las almohadillas y eleva los codos hasta los 90°.", "LATERAL_RAISE", "Beginner"),
                ex(62L, "Elevaciones Frontales con Mancuernas / Disco", "Deltoides Anterior • Aislamiento", "Eleva la carga al frente hasta la altura de los ojos sin balancear la cadera.", "BICEP_CURL", "Beginner"),
                ex(63L, "Pájaros con Mancuernas (Deltoides Posterior)", "Hombro Posterior • Aislamiento", "Con el torso inclinado, abre los brazos hacia los lados enfocando la parte posterior del hombro.", "LATERAL_RAISE", "Beginner"),
                ex(64L, "Deltoides Posterior en Máquina (Pec Deck Inverso)", "Hombro Posterior • Máquina", "Siéntate mirando al respaldo y lleva los brazos hacia atrás manteniendo los codos a la altura del hombro.", "SEATED_ROW", "Beginner"),
                ex(65L, "Face Pull en Polea Alta con Cuerda", "Hombro Posterior y Manguito • Polea", "Tira de la cuerda hacia la frente separando las manos en rotación externa de hombros.", "SEATED_ROW", "Beginner"),
                ex(66L, "Remo al Mentón con Barra Z / Polea (Agarre Medio)", "Hombro Lateral y Trapecio • Peso Libre", "Eleva la barra pegada al cuerpo liderando con los codos hasta la altura del esternón.", "LATERAL_RAISE"),
                ex(67L, "Encogimientos de Trapecio con Mancuernas (Shrugs)", "Trapecio Superior • Peso Libre", "Eleva los hombros en línea recta hacia las orejas y mantén la contracción 2 segundos arriba.", "CALF_RAISE", "Beginner"),
                ex(68L, "Encogimientos de Trapecio con Barra", "Trapecio Superior • Peso Libre", "Con brazos extendidos, encoge los trapecios de forma controlada sin rotar los hombros.", "CALF_RAISE", "Beginner"),

                // =========================================================================
                // 5. BRAZOS: BÍCEPS, TRÍCEPS Y ANTEBRAZO (ARMS — 18 EJERCICIOS)
                // =========================================================================
                ex(69L, "Curl de Bíceps con Barra Z de Pie", "Bíceps • Peso Libre", "Codos fijos a los costados, flexiona hasta máxima contracción y desciende en 2-3 segundos.", "BICEP_CURL", "Beginner"),
                ex(70L, "Curl de Bíceps con Barra Recta", "Bíceps (Cabeza Corta/Larga) • Peso Libre", "Supinación completa de muñecas para máxima activación del bíceps braquial.", "BICEP_CURL", "Beginner"),
                ex(71L, "Curl Alterno con Mancuernas y Supinación", "Bíceps • Peso Libre", "Gira la palma hacia arriba al pasar los 90° de flexión apretando el bíceps en el punto alto.", "BICEP_CURL", "Beginner"),
                ex(72L, "Curl Martillo con Mancuernas (Hammer Curl)", "Bíceps y Braquial • Peso Libre", "Agarre neutro durante todo el recorrido para desarrollar el braquial y el braquiorradial.", "BICEP_CURL", "Beginner"),
                ex(73L, "Curl de Bíceps en Banco Inclinado 45°", "Bíceps (Cabeza Larga) • Peso Libre", "Deja caer los brazos detrás del torso para estirar al máximo la cabeza larga del bíceps.", "BICEP_CURL"),
                ex(74L, "Curl Predicador en Banco Scott (Barra Z / Máquina)", "Bíceps (Pico/Aislamiento) • Máquina", "Tríceps apoyados en el cojín para impedir cualquier impulso de los hombros.", "BICEP_CURL", "Beginner"),
                ex(75L, "Curl Concentrado con Mancuerna Sentado", "Bíceps • Aislamiento", "Apoya el codo en la cara interna del muslo y flexiona aislando por completo el bíceps.", "BICEP_CURL", "Beginner"),
                ex(76L, "Curl de Bíceps en Polea Baja (Barra o Cuerda)", "Bíceps • Polea", "Aprovecha la tensión continua del cable durante todo el rango de flexión.", "BICEP_CURL", "Beginner"),
                ex(77L, "Curl Spider en Banco Inclinado", "Bíceps • Aislamiento", "Apoya el pecho en el banco inclinado dejando colgar los brazos verticalmente al frente.", "BICEP_CURL"),
                ex(78L, "Extensión de Tríceps en Polea Alta con Cuerda", "Tríceps • Polea", "Codos pegados a las costillas, extiende hacia abajo y separa las puntas de la cuerda al final.", "TRICEP_PUSHDOWN", "Beginner"),
                ex(79L, "Extensión de Tríceps en Polea con Barra Recta/V", "Tríceps (Cabeza Lateral) • Polea", "Empuja el maneral hacia abajo manteniendo las muñecas firmes y los hombros bajos.", "TRICEP_PUSHDOWN", "Beginner"),
                ex(80L, "Extensión de Tríceps Tras Nuca en Polea (Overhead)", "Tríceps (Cabeza Larga) • Polea", "De espaldas a la polea, extiende los brazos por encima de la cabeza estirando la cabeza larga.", "OVERHEAD_PRESS"),
                ex(81L, "Press Francés con Barra Z (Rompecráneos)", "Tríceps • Peso Libre", "Tumbado en banco, flexiona los codos llevando la barra hacia la frente y extiende.", "BENCH_PRESS"),
                ex(82L, "Press Francés con Mancuernas (Agarre Neutro)", "Tríceps • Peso Libre", "Menos estrés en muñecas y codos bajando las mancuernas a ambos lados de la cabeza.", "BENCH_PRESS"),
                ex(83L, "Extensión de Tríceps con Mancuerna a Dos Manos (Copa)", "Tríceps (Cabeza Larga) • Peso Libre", "Sentado o de pie, sujeta una mancuerna vertical tras la nuca y extiende los codos al techo.", "OVERHEAD_PRESS", "Beginner"),
                ex(84L, "Press de Banca con Agarre Cerrado para Tríceps", "Tríceps y Pecho • Peso Libre", "Manos a la anchura de los hombros y codos pegados al cuerpo durante la bajada.", "BENCH_PRESS"),
                ex(85L, "Patada de Tríceps con Mancuerna / Polea (Kickback)", "Tríceps • Aislamiento", "Torso paralelo al suelo, brazo pegado al costado y extensión completa del antebrazo.", "BARBELL_ROW", "Beginner"),
                ex(86L, "Curl de Muñeca y Antebrazo con Barra/Mancuernas", "Antebrazos y Agarre • Aislamiento", "Apoya los antebrazos en el banco y flexiona/extiende las muñecas de forma controlada.", "BICEP_CURL", "Beginner"),

                // =========================================================================
                // 6. CORE Y ABDOMINALES (CORE — 12 EJERCICIOS)
                // =========================================================================
                ex(87L, "Plancha Abdominal RKC (Plank)", "Core y Transverso • Estabilidad", "Antebrazos en suelo, contrae glúteos y abdomen fuertemente sin hundir la cadera.", "CORE_PLANK", "Beginner"),
                ex(88L, "Plancha Lateral Isométrica (Side Plank)", "Oblicuos y Core • Estabilidad", "Alinea tobillo, cadera y hombro apoyado sobre un antebrazo activando el oblicuo inferior.", "CORE_PLANK", "Beginner"),
                ex(89L, "Rueda Abdominal (Ab Wheel Rollout)", "Core Completo • Avanzado", "Rueda hacia delante manteniendo retroversión pélvica y regresa tirando desde el abdomen.", "PUSH_UP", "Advanced"),
                ex(90L, "Crunch Abdominal en Polea Alta Arrodillado", "Recto Abdominal • Polea", "Sujeta la cuerda junto a la cabeza y enrolla el torso acercando las costillas a la pelvis.", "CRUNCH"),
                ex(91L, "Crunch Abdominal Clásico en Suelo", "Recto Abdominal • Core", "Eleva las escápulas del suelo exhalando todo el aire sin tirar del cuello.", "CRUNCH", "Beginner"),
                ex(92L, "Elevación de Piernas Colgado en Barra", "Abdomen Inferior • Core", "Eleva las piernas realizando retroversión pélvica y controla la bajada sin balanceo.", "PULL_UP", "Advanced"),
                ex(93L, "Elevación de Rodillas en Silla Romana / Paralelas", "Abdomen Inferior • Core", "Lleva las rodillas hacia el pecho enrollando la pelvis al final de la subida.", "DIP_PUSHUP", "Beginner"),
                ex(94L, "Russian Twists (Giros Rusos con Disco/Balón)", "Oblicuos • Core", "Sentado con torso a 45°, gira los hombros de lado a lado manteniendo el abdomen compacto.", "CRUNCH", "Beginner"),
                ex(95L, "Press Pallof Anti-Rotación en Polea", "Core Anti-Rotación • Polea", "Extiende los brazos frente al esternón resistiendo la tracción lateral del cable.", "SEATED_ROW", "Beginner"),
                ex(96L, "Dead Bug (Bicho Muerto Controlado)", "Core Profundo y Lumbar • Salud", "Tumbado boca arriba con zona lumbar pegada al suelo, extiende brazo y pierna contraria.", "CRUNCH", "Beginner"),
                ex(97L, "Bird-Dog (Cuadrupedia Contralateral)", "Estabilidad Lumbar y Glúteo • Salud", "En cuadrupedia, extiende brazo y pierna opuesta manteniendo la pelvis paralela al suelo.", "CORE_PLANK", "Beginner"),
                ex(98L, "Paseo del Granjero con Mancuernas/Kettlebells", "Core, Agarre y Trapecio • Funcional", "Camina erguido sujetando cargas pesadas a los lados sin dejar que el torso se incline.", "CALF_RAISE"),

                // =========================================================================
                // 7. HIIT / TÁBATA / FUNCIONAL / CROSSFIT (12 EJERCICIOS)
                // =========================================================================
                ex(99L, "Kettlebell Swings (Bisagra Explosiva)", "Cadena Posterior • Intervalos HIIT", "Impulsa la pesa rusa desde la cadera hasta la altura de los hombros manteniendo el core firme.", "KETTLEBELL_SWING", "Intermediate", WorkoutModality.HIIT_INTERVALS),
                ex(100L, "Burpees Atléticos Completos", "Full Body Metabólico • Intervalos HIIT", "Baja a flexión, recoge los pies de un salto y salta verticalmente dando una palmada arriba.", "BURPEE", "Advanced", WorkoutModality.HIIT_INTERVALS),
                ex(101L, "Thrusters con Mancuernas / Barra", "Pierna y Hombro • Intervalos HIIT", "Sentadilla profunda fluida encadenada con un empuje vertical sobre la cabeza.", "THRUSTER", "Intermediate", WorkoutModality.HIIT_INTERVALS),
                ex(102L, "Mountain Climbers (Escaladores Rápidos)", "Core y Cardio • Intervalos HIIT", "En plancha alta con manos bajo los hombros, alterna las rodillas al pecho a máxima cadencia.", "MOUNTAIN_CLIMBER", "Beginner", WorkoutModality.HIIT_INTERVALS),
                ex(103L, "Battle Ropes (Olas con Cuerdas de Batalla)", "Tren Superior y Cardio • Intervalos HIIT", "En semisentadilla atlética, genera olas continuas y explosivas con ambas cuerdas.", "KETTLEBELL_SWING", "Intermediate", WorkoutModality.HIIT_INTERVALS),
                ex(104L, "Box Jumps (Saltos Explosivos al Cajón)", "Potencia de Piernas • Intervalos HIIT", "Salta sobre el cajón aterrizando suavemente en semisentadilla y extiende la cadera arriba.", "GOBLET_SQUAT", "Intermediate", WorkoutModality.HIIT_INTERVALS),
                ex(105L, "Wall Balls (Lanzamiento de Balón Medicinal)", "Piernas, Hombros y Cardio • Intervalos HIIT", "Realiza sentadilla profunda y lanza el balón medicinal hacia la diana alta.", "THRUSTER", "Intermediate", WorkoutModality.HIIT_INTERVALS),
                ex(106L, "Medicine Ball Slams (Golpeo de Balón al Suelo)", "Core y Dorsal Explosivo • Intervalos HIIT", "Eleva el balón sobre la cabeza en triple extensión y estréllalo contra el suelo usando el abdomen.", "KETTLEBELL_SWING", "Beginner", WorkoutModality.HIIT_INTERVALS),
                ex(107L, "Jumping Jacks Atléticos", "Cardio Metabólico • Intervalos HIIT", "Salta abriendo piernas y brazos sobre la cabeza manteniendo ritmo constante.", "JUMPING_JACK", "Beginner", WorkoutModality.HIIT_INTERVALS),
                ex(108L, "Squat Jumps (Sentadillas con Salto)", "Potencia Cuádriceps/Glúteo • Intervalos HIIT", "Desciende en sentadilla y salta verticalmente amortiguando la caída puntera-talón.", "GOBLET_SQUAT", "Intermediate", WorkoutModality.HIIT_INTERVALS),
                ex(109L, "Devil Press con Mancuernas (Burpee + Elevación)", "Full Body Extremo • Intervalos HIIT", "Realiza un burpee apoyando las manos en dos mancuernas. Al incorporarte con un salto, balancea y eleva ambas mancuernas por encima de la cabeza en un solo movimiento fluido y continuo.", "BURPEE", "Advanced", WorkoutModality.HIIT_INTERVALS),
                ex(110L, "Skipping Alto / Sprints en Sitio (High Knees)", "Cardio Explosivo • Intervalos HIIT", "Eleva las rodillas a la altura de la cadera a máxima velocidad acompañando con el braceo.", "TREADMILL", "Beginner", WorkoutModality.HIIT_INTERVALS),

                // =========================================================================
                // 8. MOVILIDAD Y PREHABILITACIÓN ARTICULAR (6 EJERCICIOS)
                // =========================================================================
                ex(111L, "Movilidad Torácica (Cat-Cow & Open Book)", "Movilidad Columna y Escápulas", "Alterna flexión/extensión suave de columna y rotaciones torácicas respirando profundo.", "CORE_PLANK", "Beginner"),
                ex(112L, "Movilidad de Cadera 90/90 Dinámica", "Movilidad de Cadera y Glúteo", "Sentado con rodillas a 90°, rota internamente y externamente ambas caderas con torso erguido.", "CRUNCH", "Beginner"),
                ex(113L, "Dislocaciones y Activación de Hombro con Banda", "Movilidad de Hombro y Manguito", "Con banda elástica, realiza pases suaves y tracciones escapulares para calentar el manguito rotador.", "LATERAL_RAISE", "Beginner"),
                ex(114L, "Sentadilla Profunda de Movilidad (Prying Squat)", "Movilidad Tobillo y Cadera", "Mantén la posición baja de sentadilla empujando suavemente las rodillas hacia fuera con los codos.", "GOBLET_SQUAT", "Beginner"),
                ex(115L, "Estiramiento Dinámico de Psoas e Isquios", "Movilidad Tren Inferior", "En posición de caballero, adelanta la pelvis activando el glúteo trasero para liberar el flexor de cadera.", "LUNGE", "Beginner"),
                ex(116L, "Elevaciones Escapulares Y-T-W en Banco", "Salud Escapular y Postura", "Tumbado boca abajo en banco inclinado, forma las letras Y, T y W con los brazos sin carga o con pesas de 1-2 kg.", "LATERAL_RAISE", "Beginner"),

                // =========================================================================
                // 9. CARDIO CONTINUO Y MÁQUINAS METABÓLICAS (8 EJERCICIOS)
                // =========================================================================
                ex(117L, "Bicicleta Elíptica (Cross-Trainer)", "Cardio de Bajo Impacto • Cuerpo Completo", "Pedalea a ritmo constante (60-70 RPM = aprox. 1 zancada por segundo) apoyando toda la planta del pie. Acompaña con el braceo de empuje y tracción. Mantén tus pulsaciones en Zona FC 2-3 (118-146 ppm en tu reloj: ritmo cómodo donde puedes hablar sin ahogarte pero no cantar).", "ELLIPTICAL", "Beginner", WorkoutModality.CARDIO),
                ex(118L, "Carrera en Cinta", "Cardiovascular • Impacto Medio", "Inclina la cinta al 1-2%, mantén zancadas cortas bajo tu centro de gravedad y controla tu Zona FC.", "TREADMILL", "Intermediate", WorkoutModality.CARDIO),
                ex(119L, "Caminata Inclinada en Cinta (Método 12-3-30)", "Quema de Grasa • Bajo Impacto", "Cinta al 10-12% de inclinación a paso vivo (4.5-5 km/h) sin sujetarte de las barras para máxima oxidación de grasas.", "TREADMILL", "Beginner", WorkoutModality.CARDIO),
                ex(120L, "Bicicleta Estática / Spinning", "Cardio • Tren Inferior", "Ajusta el sillín a la cadera y pedalea entre 80-95 RPM con resistencia moderada.", "CYCLING", "Beginner", WorkoutModality.CARDIO),
                ex(121L, "AirBike / Assault Bike", "Cardio de Alta Intensidad • Full Body", "Empuja y tira de los brazos mientras pedaleas contra la resistencia progresiva del ventilador.", "CYCLING", "Advanced", WorkoutModality.CARDIO),
                ex(122L, "Remo Indoor (Ergómetro Concept2)", "Cardio • Tracción Total", "Secuencia: empuje de piernas (60%), cadera (20%) y tirón de brazos al esternón (20%).", "ROWER", "Intermediate", WorkoutModality.CARDIO),
                ex(123L, "Escaladora Infinita (StairMaster)", "Cardio y Glúteo • Impacto Bajo", "Da pasos completos apoyando todo el pie sin volcar tu peso sobre los pasamanos.", "TREADMILL", "Intermediate", WorkoutModality.CARDIO),
                ex(124L, "Salto a la Comba Continuo (Jump Rope)", "Cardio y Coordinación • Gemelos", "Salta a baja altura sobre el metatarso girando la cuerda desde las muñecas.", "JUMPING_JACK", "Intermediate", WorkoutModality.CARDIO),

                // =========================================================================
                // 10. CALENTAMIENTO ESPECÍFICO Y VUELTA A LA CALMA (FASES DE SESIÓN)
                // =========================================================================
                ex(125L, "Estiramiento de dorsal desde cuadrupedia", "Espalda y Hombros • Vuelta a la calma", "En cuatro apoyos sobre esterilla, extiende los brazos hacia adelante y desciende la cadera sintiendo la tracción y descompresión del dorsal.", "MOBILITY_STRETCH", "Beginner"),
                ex(126L, "Estiramiento de cuádriceps desde rodillas", "Piernas y Cadera • Vuelta a la calma", "En media rodilla sobre esterilla, sujeta el empeine trasero acercando el talón al glúteo con pelvis neutra.", "MOBILITY_STRETCH", "Beginner"),
                ex(127L, "Calentamiento (5 min Elíptica / Cardio suave)", "Calentamiento General • Cardio y Articulaciones", "5 minutos a ritmo moderado en bicicleta elíptica, cinta o remo para elevar la temperatura corporal y preparar las articulaciones antes del entrenamiento con cargas.", "ELLIPTICAL", "Beginner", WorkoutModality.CARDIO),
                ex(128L, "Aproximación progresiva (Calentamiento articular)", "Sistema Nervioso • Calentamiento", "1-2 series de 8-10 repeticiones con peso corporal o carga muy ligera (mancuerna o barra) preparando el patrón de movimiento sin fatiga.", "SQUAT", "Beginner"),

                // =========================================================================
                // 11. ENTRENAMIENTO EN SUSPENSIÓN / TRX (8 EJERCICIOS ESPECÍFICOS)
                // =========================================================================
                ex(129L, "Flexiones en Suspensión TRX (Suspended Push-Up)", "Pecho y Core • TRX / Suspensión", "Sujeta los agarres de las correas con brazos extendidos, desciende con el cuerpo alineado y empuja controlando la inestabilidad.", "PUSH_UP", "Intermediate"),
                ex(130L, "Sentadilla Búlgara en TRX (Suspended Split Squat)", "Piernas y Glúteo • TRX / Suspensión", "Engancha un empeine en el estribo de la correa trasera y desciende la rodilla en ángulo de 90° con torso firme.", "LUNGE", "Intermediate"),
                ex(131L, "Fondos en Suspensión / Anillas (Suspended Dips)", "Tríceps y Pectoral • TRX / Suspensión", "Apóyate sobre los agarres suspendidos manteniendo los codos pegados, desciende hasta 90° y empuja con potencia.", "DIP_PUSHUP", "Advanced"),
                ex(132L, "Extensión Abdominal en TRX (Suspended Fallout)", "Core y Transverso • TRX / Suspensión", "De rodillas o de pie sujetando las correas al frente, rueda los brazos hacia adelante alineando el cuerpo y regresa contrayendo el abdomen.", "CORE_PLANK", "Intermediate"),
                ex(133L, "Crunch Invertido en TRX (Suspended Reverse Crunch / Knee Tuck)", "Abdomen Inferior y Oblicuos • TRX / Suspensión", "Con los pies introducidos en los estribos en posición de plancha alta, flexiona las rodillas acercándolas al pecho elevando ligeramente la cadera.", "CRUNCH", "Intermediate"),
                ex(134L, "Remo Invertido con Correas TRX (Inverted Row Straps)", "Espalda Media y Bíceps • TRX / Suspensión", "Sujeta las correas en agarre neutro con talones apoyados e inclinación corporal, tracciona llevando los codos pegados a los costados.", "SEATED_ROW", "Beginner"),
                ex(135L, "Aperturas en Suspensión TRX (Suspended Chest Fly)", "Pecho y Deltoides Anterior • TRX / Suspensión", "De pie frente al anclaje con cuerpo inclinado hacia adelante, abre los brazos lateralmente con codos ligeramente flexionados sintiendo la tensión pectoral y junta las manos al frente controlando la inestabilidad.", "CHEST_FLY", "Intermediate"),
                ex(136L, "Sentadilla Pistol Asistida en TRX (Suspended Pistol Squat)", "Piernas, Cuádriceps y Glúteo • TRX / Suspensión", "Sujeta los agarres con brazos flexionados a la altura del pecho, eleva una pierna estirada al frente y desciende en sentadilla profunda unipodal con la otra, usando las correas para equilibrar y asistir la fase concéntrica.", "SQUAT", "Intermediate"),
                ex(137L, "Esquí Indoor (Ergómetro Concept2 SkiErg)", "Cardio • Tracción Superior y Core", "De pie con brazos extendidos arriba sujetando los tiradores, inicia el tirón flexionando caderas y rodillas mientras impulsas los brazos hacia abajo y atrás con fuerte activación abdominal.", "SKIERG", "Intermediate", WorkoutModality.CARDIO)
            )
            database.exerciseDao().insertAll(exercises)

            // Si aún no hay planes creados, insertamos las rutinas completas preconfiguradas
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 1L }) {
                // 1. RUTINA GIMNASIO 3 DÍAS: SESIÓN 1 - EMPUJE
                val plan1Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 1L,
                        name = "Rutina Gimnasio 3 Días • 1. Empuje (Pecho, Hombro, Tríceps)",
                        goal = "Push • Lunes: Series tradicionales + Elíptica",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan1Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan1Id, 128L, WorkoutModality.STRENGTH.name, sets = 2, reps = 8, restSec = 45, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan1Id, 1L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan1Id, 3L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan1Id, 10L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan1Id, 55L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 60, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan1Id, 59L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan1Id, 78L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 45, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan1Id, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 900, targetHeartRateZone = 3, orderIndex = 9),
                        RoutineExerciseEntity(plan1Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 10),
                        RoutineExerciseEntity(plan1Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 11)
                    )
                )

                // 2. RUTINA GIMNASIO 3 DÍAS: SESIÓN 2 - TRACCIÓN
                val plan2Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 2L,
                        name = "Rutina Gimnasio 3 Días • 2. Tracción (Espalda, Bíceps, Core)",
                        goal = "Pull • Miércoles: Espalda, hombro posterior, bíceps y transverso",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan2Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan2Id, 128L, WorkoutModality.STRENGTH.name, sets = 2, reps = 8, restSec = 45, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan2Id, 17L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan2Id, 22L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan2Id, 26L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan2Id, 65L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan2Id, 69L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan2Id, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, durationSec = 45, restSec = 45, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan2Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9),
                        RoutineExerciseEntity(plan2Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 10)
                    )
                )

                // 3. RUTINA GIMNASIO 3 DÍAS: SESIÓN 3 - PIERNA Y GLÚTEO
                val plan3Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 3L,
                        name = "Rutina Gimnasio 3 Días • 3. Pierna y Glúteo",
                        goal = "Legs • Viernes: Cuádriceps, isquios, glúteo y gemelos",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan3Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan3Id, 128L, WorkoutModality.STRENGTH.name, sets = 2, reps = 8, restSec = 45, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan3Id, 34L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 90, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan3Id, 39L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 75, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan3Id, 42L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan3Id, 48L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 60, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan3Id, 51L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan3Id, 53L, WorkoutModality.STRENGTH.name, sets = 4, reps = 15, restSec = 45, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan3Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9),
                        RoutineExerciseEntity(plan3Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 10)
                    )
                )

                // 4. SUPERSERIES TORSO AGONISTA-ANTAGONISTA (A1+A2, B1+B2)
                val plan4Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 4L,
                        name = "Superseries Torso Agonista-Antagonista (A1+A2)",
                        goal = "Sin descanso entre pares: Pecho + Espalda, Bíceps + Tríceps + Elíptica",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan4Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan4Id, 1L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 0, supersetGroup = "A1", orderIndex = 2),
                        RoutineExerciseEntity(plan4Id, 17L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "A2", orderIndex = 3),
                        RoutineExerciseEntity(plan4Id, 4L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 0, supersetGroup = "B1", orderIndex = 4),
                        RoutineExerciseEntity(plan4Id, 22L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 75, supersetGroup = "B2", orderIndex = 5),
                        RoutineExerciseEntity(plan4Id, 69L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 0, supersetGroup = "C1", orderIndex = 6),
                        RoutineExerciseEntity(plan4Id, 78L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 60, supersetGroup = "C2", orderIndex = 7),
                        RoutineExerciseEntity(plan4Id, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 900, targetHeartRateZone = 3, orderIndex = 8),
                        RoutineExerciseEntity(plan4Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9),
                        RoutineExerciseEntity(plan4Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 10)
                    )
                )

                // 5. SUPERSERIES PIERNA Y GLÚTEO (A1+A2)
                val plan5Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 5L,
                        name = "Superseries Pierna y Glúteo (A1+A2)",
                        goal = "Sin descanso entre pares: Cuádriceps + Isquios y Glúteo + Core",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan5Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan5Id, 33L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 0, supersetGroup = "A1", orderIndex = 2),
                        RoutineExerciseEntity(plan5Id, 43L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 75, supersetGroup = "A2", orderIndex = 3),
                        RoutineExerciseEntity(plan5Id, 51L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 0, supersetGroup = "B1", orderIndex = 4),
                        RoutineExerciseEntity(plan5Id, 48L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 75, supersetGroup = "B2", orderIndex = 5),
                        RoutineExerciseEntity(plan5Id, 41L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, restSec = 0, supersetGroup = "C1", orderIndex = 6),
                        RoutineExerciseEntity(plan5Id, 46L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, restSec = 60, supersetGroup = "C2", orderIndex = 7),
                        RoutineExerciseEntity(plan5Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan5Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
                    )
                )

                // 6. CIRCUITO FULL BODY METABÓLICO + TÁBATA HIIT
                val plan6Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 6L,
                        name = "Circuito Full Body Metabólico + HIIT (C1+C2+C3)",
                        goal = "Triserie continua sin descanso intermedio + Tábata quemagrasa",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan6Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan6Id, 14L, WorkoutModality.STRENGTH.name, sets = 4, reps = 15, restSec = 0, supersetGroup = "C1", orderIndex = 2),
                        RoutineExerciseEntity(plan6Id, 26L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 0, supersetGroup = "C2", orderIndex = 3),
                        RoutineExerciseEntity(plan6Id, 33L, WorkoutModality.STRENGTH.name, sets = 4, reps = 15, restSec = 75, supersetGroup = "C3", orderIndex = 4),
                        RoutineExerciseEntity(plan6Id, 99L, WorkoutModality.HIIT_INTERVALS.name, sets = 8, reps = 15, durationSec = 30, restSec = 20, isTabata = true, workIntervalSec = 30, restIntervalSec = 20, orderIndex = 5),
                        RoutineExerciseEntity(plan6Id, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 1200, targetHeartRateZone = 3, orderIndex = 6),
                        RoutineExerciseEntity(plan6Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan6Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8)
                    )
                )
            }

            // 7. RUTINA TRX 3 DÍAS: SESIÓN 1 - EMPUJE & CORE TRX
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 7L }) {
                val plan7Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 7L,
                        name = "Rutina TRX 3 Días • 1. Empuje & Core TRX",
                        goal = "Fuerza y estabilidad • Flexiones en suspensión, fondos y transverso",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan7Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan7Id, 129L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan7Id, 131L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 60, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan7Id, 15L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 45, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan7Id, 132L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 45, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan7Id, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, durationSec = 45, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan7Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan7Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8)
                    )
                )
            }

            // 8. RUTINA TRX 3 DÍAS: SESIÓN 2 - TRACCIÓN & ESPALDA TRX
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 8L }) {
                val plan8Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 8L,
                        name = "Rutina TRX 3 Días • 2. Tracción & Espalda TRX",
                        goal = "Dorsal, trapecio y bíceps en suspensión con correas",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan8Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan8Id, 134L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan8Id, 30L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 60, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan8Id, 29L, WorkoutModality.STRENGTH.name, sets = 3, reps = 8, restSec = 75, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan8Id, 116L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 45, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan8Id, 133L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan8Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan8Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8)
                    )
                )
            }

            // 9. RUTINA TRX 3 DÍAS: SESIÓN 3 - PIERNAS & CORE FUNCIONAL TRX
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 9L }) {
                val plan9Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 9L,
                        name = "Rutina TRX 3 Días • 3. Piernas & Core Funcional",
                        goal = "Sentadilla búlgara, cadera, fallout y knee tucks en suspensión",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan9Id, 127L, WorkoutModality.STRENGTH.name, sets = 1, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan9Id, 114L, WorkoutModality.STRENGTH.name, sets = 2, reps = 10, restSec = 30, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan9Id, 130L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 60, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan9Id, 33L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan9Id, 132L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 45, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan9Id, 133L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan9Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan9Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8)
                    )
                )
            }

            // 10. RUTINA FULL BODY: DÍA 1 - FULL BODY A (ÉNFASIS EMPUJE Y CUÁDRICEPS)
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 10L }) {
                val plan10Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 10L,
                        name = "Rutina Full Body • Día 1: Full Body A (Empuje & Cuádriceps)",
                        goal = "Full Body A • Lunes: Sentadilla trasera, press plano mancuernas, remo prono, militar y plancha",
                        generatedByAI = false,
                        activePlan = true
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan10Id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan10Id, 34L, WorkoutModality.STRENGTH.name, sets = 4, reps = 8, restSec = 90, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan10Id, 1L, WorkoutModality.STRENGTH.name, sets = 4, reps = 8, restSec = 90, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan10Id, 17L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan10Id, 55L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 60, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan10Id, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, durationSec = 45, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan10Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan10Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8)
                    )
                )
            }

            // 11. RUTINA FULL BODY: DÍA 2 - FULL BODY B (ÉNFASIS TRACCIÓN Y CADENA POSTERIOR)
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 11L }) {
                val plan11Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 11L,
                        name = "Rutina Full Body • Día 2: Full Body B (Tracción & Cadena Posterior)",
                        goal = "Full Body B • Miércoles: Peso muerto rumano, jalón al pecho, press inclinado, bíceps, tríceps, face pull (hombro posterior) y Concept2",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan11Id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan11Id, 43L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 90, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan11Id, 22L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan11Id, 4L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan11Id, 76L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 45, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan11Id, 78L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan11Id, 65L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan11Id, 122L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 600, restSec = 60, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan11Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
                    )
                )
            }

            // 12. RUTINA FULL BODY: DÍA 3 - FULL BODY C (ÉNFASIS HIPERTROFIA, GLÚTEO Y HOMBRO)
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 12L }) {
                val plan12Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 12L,
                        name = "Rutina Full Body • Día 3: Full Body C (Hipertrofia & Glúteos)",
                        goal = "Full Body C • Viernes: Prensa 45°, hip thrust, aperturas, remo polea y rueda abdominal",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan12Id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan12Id, 39L, WorkoutModality.STRENGTH.name, sets = 4, reps = 12, restSec = 75, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan12Id, 48L, WorkoutModality.STRENGTH.name, sets = 4, reps = 10, restSec = 75, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan12Id, 10L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan12Id, 26L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, restSec = 60, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan12Id, 59L, WorkoutModality.STRENGTH.name, sets = 3, reps = 15, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan12Id, 88L, WorkoutModality.STRENGTH.name, sets = 3, reps = 10, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan12Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan12Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
                    )
                )
            }

            // 13. RUTINA FULL BODY: DÍA 4 - CARDIO QUEMA-GRASA & CORE (COMODÍN OPCIONAL)
            if (database.workoutPlanDao().getAllWorkoutPlans().none { it.id == 13L }) {
                val plan13Id = database.workoutPlanDao().insertPlan(
                    WorkoutPlanEntity(
                        id = 13L,
                        name = "Rutina Full Body • Día 4: Cardio Quema-Grasa & Core (Comodín Opcional)",
                        goal = "Día 4 Opcional • Sesión 100% Cardio: Remo Concept2, Elíptica en Zona 2, Cinta Inclinada 12-3-30, Core y Estiramientos",
                        generatedByAI = false,
                        activePlan = false
                    )
                )
                database.workoutPlanDao().insertRoutineExercises(
                    listOf(
                        RoutineExerciseEntity(plan13Id, 127L, WorkoutModality.CARDIO.name, sets = 1, reps = 5, targetRepsDisplay = "5 min", durationSec = 300, restSec = 30, supersetGroup = "", orderIndex = 1),
                        RoutineExerciseEntity(plan13Id, 122L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 1200, restSec = 60, supersetGroup = "", orderIndex = 2),
                        RoutineExerciseEntity(plan13Id, 117L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 3),
                        RoutineExerciseEntity(plan13Id, 119L, WorkoutModality.CARDIO.name, sets = 1, reps = 1, durationSec = 900, restSec = 60, supersetGroup = "", orderIndex = 4),
                        RoutineExerciseEntity(plan13Id, 87L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, durationSec = 45, restSec = 45, supersetGroup = "", orderIndex = 5),
                        RoutineExerciseEntity(plan13Id, 88L, WorkoutModality.STRENGTH.name, sets = 3, reps = 1, durationSec = 30, restSec = 45, supersetGroup = "", orderIndex = 6),
                        RoutineExerciseEntity(plan13Id, 96L, WorkoutModality.STRENGTH.name, sets = 3, reps = 12, durationSec = 0, restSec = 45, supersetGroup = "", orderIndex = 7),
                        RoutineExerciseEntity(plan13Id, 125L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 8),
                        RoutineExerciseEntity(plan13Id, 126L, WorkoutModality.STRENGTH.name, sets = 1, reps = 1, durationSec = 45, restSec = 30, supersetGroup = "", orderIndex = 9)
                    )
                )
            }
        }
    }
}

package com.pulsefit.mobile.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.pulsefit.core.datalayer.AlertCueType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Motor acústico, háptico y de Voz (Text-To-Speech en español inspirado en OpenTracks)
 * totalmente asíncrono (Dispatchers.IO) con Audio Ducking sobre Spotify e iVoox.
 */
class WorkoutSoundPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var ttsReady = false
    private var textToSpeech: TextToSpeech? = null

    init {
        runCatching {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = textToSpeech?.setLanguage(Locale("es", "ES"))
                    ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
                    textToSpeech?.setSpeechRate(1.06f)
                }
            }
        }
    }

    private val audioFocusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .build()
    }

    private val toneGenerator: ToneGenerator? by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95) }.getOrNull()
    }

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun playCue(cueType: AlertCueType) {
        ioScope.launch {
            runCatching {
                when (cueType) {
                    AlertCueType.WORK_START -> {
                        playToneWithDucking(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 380)
                        vibratePattern(longArrayOf(0, 160, 70, 200))
                    }
                    AlertCueType.REST_START -> {
                        playToneWithDucking(ToneGenerator.TONE_PROP_BEEP2, 320)
                        vibratePattern(longArrayOf(0, 260))
                    }
                    AlertCueType.COUNTDOWN_TICK -> {
                        playToneWithDucking(ToneGenerator.TONE_PROP_BEEP, 110)
                    }
                    AlertCueType.WORKOUT_FINISHED -> {
                        playToneWithDucking(ToneGenerator.TONE_CDMA_CONFIRM, 550)
                        vibratePattern(longArrayOf(0, 150, 70, 150, 70, 320))
                    }
                }
            }
        }
    }

    /**
     * Canta por voz en español los cambios de serie, superseries, récords personales (PR)
     * y fin de descanso atenuando momentáneamente el volumen de Spotify o iVoox.
     */
    fun speakCoachVoice(text: String, enabled: Boolean = true) {
        if (!enabled || text.isBlank()) return
        ioScope.launch {
            runCatching {
                if (ttsReady) {
                    audioManager.requestAudioFocus(audioFocusRequest)
                    textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pulsefit_tts_${System.nanoTime()}")
                    delay(2800L)
                    audioManager.abandonAudioFocusRequest(audioFocusRequest)
                }
            }
        }
    }

    private suspend fun playToneWithDucking(toneType: Int, durationMs: Int) {
        audioManager.requestAudioFocus(audioFocusRequest)
        toneGenerator?.startTone(toneType, durationMs)
        delay(durationMs.toLong() + 100L)
        audioManager.abandonAudioFocusRequest(audioFocusRequest)
    }

    private fun vibratePattern(timings: LongArray) {
        vibrator?.let { vib ->
            if (vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createWaveform(timings, -1))
            }
        }
    }

    private var beatJob: Job? = null
    @Volatile
    private var isBeatPlaying = false
    private var beatAudioTrack: AudioTrack? = null

    /**
     * Sintetiza y reproduce en bucle un ritmo electrónico motivador de entrenamiento (132 BPM)
     * con bombo rítmico, charles a contratiempo y pulso de bajo sintetizado sin necesitar archivos MP3 ni internet.
     */
    fun startTabataMusic() {
        if (isBeatPlaying) return
        isBeatPlaying = true
        beatJob = ioScope.launch {
            runCatching {
                val sampleRate = 22050
                val bpm = 132
                val beatSamples = (sampleRate * 60) / bpm // ~10022 samples per beat
                val bufferSize = beatSamples * 4 // 1 compás (4 pulsos)
                val buffer = ShortArray(bufferSize)

                // Sintetiza 1 compás de ritmo electro-dance motivador para entrenar
                for (b in 0 until 4) {
                    val offset = b * beatSamples
                    for (i in 0 until beatSamples) {
                        val t = i.toFloat() / sampleRate
                        // Bombo en cada tiempo (Four-on-the-floor)
                        val kickEnv = kotlin.math.exp(-22.0 * t).toFloat()
                        val kickFreq = 140.0 * kotlin.math.exp(-30.0 * t) + 45.0
                        val kick = kotlin.math.sin(2.0 * Math.PI * kickFreq * t).toFloat() * kickEnv * 18000f

                        // Charles / Hi-Hat a contratiempo (en la segunda corchea)
                        val hatStart = beatSamples / 2
                        val hatVal = if (i >= hatStart) {
                            val hatT = (i - hatStart).toFloat() / sampleRate
                            val hatEnv = kotlin.math.exp(-65.0 * hatT).toFloat()
                            ((Math.random() * 2.0 - 1.0).toFloat() * hatEnv * 9000f)
                        } else 0f

                        // Pulso de bajo melódico enérgico
                        val bassFreq = if (b % 2 == 0) 55.0 else 65.4
                        val bassEnv = kotlin.math.sin(Math.PI * (i.toDouble() / beatSamples)).toFloat()
                        val bass = kotlin.math.sin(2.0 * Math.PI * bassFreq * t).toFloat() * bassEnv * 7500f

                        val mixed = (kick + hatVal + bass).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[offset + i] = mixed.toShort()
                    }
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, bufferSize)
                track.setLoopPoints(0, bufferSize, -1)
                track.play()
                beatAudioTrack = track

                while (isBeatPlaying) {
                    delay(500L)
                }
                track.stop()
                track.release()
                beatAudioTrack = null
            }
        }
    }

    fun stopTabataMusic() {
        isBeatPlaying = false
        beatJob?.cancel()
        runCatching {
            beatAudioTrack?.stop()
            beatAudioTrack?.release()
            beatAudioTrack = null
        }
    }

    fun release() {
        stopTabataMusic()
        ioScope.launch {
            runCatching {
                audioManager.abandonAudioFocusRequest(audioFocusRequest)
                toneGenerator?.release()
                textToSpeech?.stop()
                textToSpeech?.shutdown()
            }
        }
    }
}

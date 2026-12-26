package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "RootxSpeechListener"

enum class VoiceLanguage(val label: String, val bcp47: String) {
    AUTO("HI/EN", "hi-IN"),
    HINDI("हिंदी", "hi-IN"),
    ENGLISH("EN", "en-IN");

    fun next(): VoiceLanguage = when (this) {
        AUTO -> HINDI
        HINDI -> ENGLISH
        ENGLISH -> AUTO
    }
}

/**
 * Real continuous on-device SpeechRecognizer controller (no blocking popup dialog!).
 *
 * Features:
 * - Streams live partial transcripts while the user speaks
 * - Exposes normalized micAudioLevel (0f..1f) from RMS dB for the living 3D AI Orb
 * - Automatically restarts listening after silence/no-match while continuous mode is active
 * - Gracefully pauses on fatal errors (permission missing / mic busy / unavailable)
 */
class RootxSpeechListener(
    context: Context,
    private val onFinalResult: (String) -> Unit,
    private val onFatalError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var restartRunnable: Runnable? = null

    @Volatile
    private var autoRestartEnabled: Boolean = false
    @Volatile
    private var activeLanguage: VoiceLanguage = VoiceLanguage.AUTO
    private var consecutiveErrors: Int = 0

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _micAudioLevel = MutableStateFlow(0f)
    val micAudioLevel: StateFlow<Float> = _micAudioLevel.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun setLanguage(language: VoiceLanguage) {
        activeLanguage = language
        if (autoRestartEnabled) {
            // Restart seamlessly with the new language
            pauseListening()
            autoRestartEnabled = true
            scheduleRestart(180L)
        }
    }

    fun startListening(language: VoiceLanguage = activeLanguage) {
        activeLanguage = language
        autoRestartEnabled = true
        consecutiveErrors = 0
        _lastError.value = null
        mainHandler.post { beginRecognitionInternal() }
    }

    /** Temporarily halts microphone capture (e.g., while AI thinks/speaks) without ending voice mode. */
    fun pauseListening() {
        autoRestartEnabled = false
        cancelPendingRestart()
        mainHandler.post {
            _isListening.value = false
            _micAudioLevel.value = 0f
            _partialText.value = ""
            runCatching { recognizer?.cancel() }
        }
    }

    /** Fully stops and releases recognizer resources. */
    fun stopAndRelease() {
        autoRestartEnabled = false
        cancelPendingRestart()
        mainHandler.post {
            _isListening.value = false
            _micAudioLevel.value = 0f
            _partialText.value = ""
            destroyRecognizerInternal()
        }
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun scheduleRestart(delayMs: Long) {
        cancelPendingRestart()
        if (!autoRestartEnabled) return
        val runnable = Runnable {
            if (autoRestartEnabled) {
                beginRecognitionInternal()
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun beginRecognitionInternal() {
        cancelPendingRestart()
        if (!isAvailable) {
            autoRestartEnabled = false
            _isListening.value = false
            val msg = "Is device par Speech Recognition service available nahi hai."
            _lastError.value = msg
            onFatalError(msg)
            return
        }

        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(listener)
                }
            } else {
                runCatching { recognizer?.cancel() }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage.bcp47)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguage.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
            }

            _partialText.value = ""
            _micAudioLevel.value = 0.08f
            _isListening.value = true
            recognizer?.startListening(intent)
        } catch (t: Throwable) {
            Log.e(TAG, "startListening failed", t)
            _isListening.value = false
            _micAudioLevel.value = 0f
            destroyRecognizerInternal()
            if (consecutiveErrors < 2 && autoRestartEnabled) {
                consecutiveErrors++
                scheduleRestart(600L)
            } else {
                autoRestartEnabled = false
                val msg = "Mic start nahi ho paya. Dobara tap karke try karein."
                _lastError.value = msg
                onFatalError(msg)
            }
        }
    }

    private fun destroyRecognizerInternal() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            _isListening.value = true
            _lastError.value = null
        }

        override fun onBeginningOfSpeech() {
            _isListening.value = true
            _micAudioLevel.value = 0.25f
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Typical speech RMS ranges roughly from -2 dB (quiet) to +10 dB (loud)
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
            _micAudioLevel.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _micAudioLevel.value = 0.06f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _micAudioLevel.value = 0f

            if (!autoRestartEnabled) return

            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // Normal silence in hands-free mode — silently keep listening!
                    _partialText.value = ""
                    scheduleRestart(260L)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT -> {
                    consecutiveErrors++
                    destroyRecognizerInternal()
                    if (consecutiveErrors <= 4) {
                        scheduleRestart(550L)
                    } else {
                        autoRestartEnabled = false
                        val msg = "Mic busy hai. Tap karke dubara start karein."
                        _lastError.value = msg
                        onFatalError(msg)
                    }
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    consecutiveErrors++
                    _lastError.value = "Network slow hai — retry kar raha hoon..."
                    if (consecutiveErrors <= 4) {
                        scheduleRestart(1200L)
                    } else {
                        autoRestartEnabled = false
                        onFatalError("Internet connection check karein aur dubara start karein.")
                    }
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    autoRestartEnabled = false
                    val msg = "Microphone permission allow karein Voice Assistant ke liye."
                    _lastError.value = msg
                    onFatalError(msg)
                }
                SpeechRecognizer.ERROR_AUDIO -> {
                    autoRestartEnabled = false
                    val msg = "Mic audio capture error. Koi aur app mic use kar raha hoga."
                    _lastError.value = msg
                    onFatalError(msg)
                }
                else -> {
                    consecutiveErrors++
                    if (consecutiveErrors <= 3) {
                        scheduleRestart(700L)
                    } else {
                        autoRestartEnabled = false
                        val msg = "Voice service temporarily unavailable ($error)."
                        _lastError.value = msg
                        onFatalError(msg)
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _micAudioLevel.value = 0f
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            _partialText.value = ""

            if (best.isNotEmpty()) {
                consecutiveErrors = 0
                // Pause auto-restart until ViewModel finishes thinking + speaking, then it restarts!
                autoRestartEnabled = false
                onFinalResult(best)
            } else if (autoRestartEnabled) {
                scheduleRestart(250L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) {
                _partialText.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}

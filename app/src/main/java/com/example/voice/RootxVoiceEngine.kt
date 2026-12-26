package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

private const val TAG = "RootxVoiceEngine"

/**
 * Echo-canceller-friendly Android TextToSpeech voice engine:
 * - Uses USAGE_VOICE_COMMUNICATION + CONTENT_TYPE_SPEECH so device AEC detects speaker output
 * - Supports MODE_IN_COMMUNICATION + loudspeaker routing with safe restore to MODE_NORMAL
 * - Exposes smooth live audioLevel (0f..1f) so the 3D AI Orb reacts dynamically while speaking
 * - Fires an utterance-scoped onFinished callback on the main thread for continuous voice loops
 */
class RootxVoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var levelJob: Job? = null

    @Volatile
    private var activeUtteranceId: String? = null
    @Volatile
    private var activeOnFinished: (() -> Unit)? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isReady = true
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == activeUtteranceId) {
                                _isSpeaking.value = true
                                startSpeakingEnvelope()
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            finishUtterance(utteranceId, notifyCallback = true)
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            finishUtterance(utteranceId, notifyCallback = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            finishUtterance(utteranceId, notifyCallback = true)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            finishUtterance(utteranceId, notifyCallback = true)
                        }
                    })
                } else {
                    Log.w(TAG, "TTS initialization returned status=$status")
                }
            }
        }.onFailure {
            Log.e(TAG, "Unable to initialize TextToSpeech", it)
        }
    }

    private fun finishUtterance(utteranceId: String?, notifyCallback: Boolean) {
        if (utteranceId != null && activeUtteranceId != null && utteranceId != activeUtteranceId) {
            return
        }
        val callback = activeOnFinished
        activeUtteranceId = null
        activeOnFinished = null
        stopSpeakingEnvelope()
        if (notifyCallback && callback != null) {
            mainHandler.post(callback)
        }
    }

    private fun startSpeakingEnvelope() {
        levelJob?.cancel()
        levelJob = scope.launch {
            var t = 0.0
            while (_isSpeaking.value) {
                val wave = abs(sin(t)) * 0.62 + abs(sin(t * 2.3 + 0.7)) * 0.25 + abs(sin(t * 3.9)) * 0.13
                _audioLevel.value = (0.24f + (wave.toFloat() * 0.76f)).coerceIn(0f, 1f)
                t += 0.34
                delay(42L)
            }
        }
    }

    private fun stopSpeakingEnvelope() {
        levelJob?.cancel()
        levelJob = null
        _isSpeaking.value = false
        _audioLevel.value = 0f
    }

    /** Routes voice output cleanly through speaker with hardware echo canceller awareness. */
    fun setCommunicationSpeakerEnabled(enabled: Boolean) {
        val am = audioManager ?: return
        runCatching {
            if (enabled) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) am.setCommunicationDevice(speaker)
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = true
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                }
                am.mode = AudioManager.MODE_NORMAL
            }
        }.onFailure {
            Log.w(TAG, "Communication audio routing update failed", it)
        }
    }

    fun speak(
        text: String,
        speechRate: Float = 1.0f,
        pitch: Float = 1.0f,
        onFinished: (() -> Unit)? = null
    ) {
        val clean = sanitizeForSpeech(text)
        if (clean.isEmpty() || !isReady) {
            if (onFinished != null) mainHandler.post(onFinished)
            return
        }
        val engine = tts ?: run {
            if (onFinished != null) mainHandler.post(onFinished)
            return
        }

        val hasDevanagari = clean.any { it in '\u0900'..'\u097F' }
        val targetLocale = if (hasDevanagari) Locale("hi", "IN") else Locale("en", "IN")
        val utteranceId = UUID.randomUUID().toString()
        activeUtteranceId = utteranceId
        activeOnFinished = onFinished

        runCatching {
            val langResult = engine.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.getDefault())
            }
            engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.6f))
            engine.setPitch(pitch.coerceIn(0.6f, 1.5f))
            val result = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                finishUtterance(utteranceId, notifyCallback = true)
            }
        }.onFailure {
            Log.e(TAG, "TTS speak failed", it)
            finishUtterance(utteranceId, notifyCallback = true)
        }
    }

    fun stop() {
        activeUtteranceId = null
        activeOnFinished = null
        runCatching { tts?.stop() }
        stopSpeakingEnvelope()
    }

    fun release() {
        setCommunicationSpeakerEnabled(false)
        activeUtteranceId = null
        activeOnFinished = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
        stopSpeakingEnvelope()
        scope.cancel()
    }

    companion object {
        /** Removes noisy markdown symbols and code fences so spoken replies sound natural. */
        fun sanitizeForSpeech(raw: String): String {
            var s = raw
                .replace(Regex("```[\\s\\S]*?```"), " Code file ready hai. ")
                .replace(Regex("`([^`]*)`"), "$1")
                .replace(Regex("\\*\\*|__|~~"), "")
                .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
                .replace(Regex("https?://\\S+"), "")
                .replace(Regex("[•▪▸►◦]"), ", ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (s.length > 900) {
                s = s.take(900).substringBeforeLast('.').ifBlank { s.take(900) }
            }
            return s
        }
    }
}

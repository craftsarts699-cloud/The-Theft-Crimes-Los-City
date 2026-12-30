package com.ultragames.loscity.bridge

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class LosCityNativeBridge(
    private val context: Context,
    private val onRequestFullscreen: () -> Unit,
    private val onOpenApkShare: () -> Unit = {}
) : TextToSpeech.OnInitListener {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var tts: TextToSpeech? = null
    private val ttsReady = AtomicBoolean(false)

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val langResult = tts?.setLanguage(Locale.US)
            val supported = langResult != TextToSpeech.LANG_MISSING_DATA &&
                langResult != TextToSpeech.LANG_NOT_SUPPORTED
            ttsReady.set(supported)
        }
    }

    @JavascriptInterface
    fun isTtsAvailable(): Boolean = ttsReady.get()

    @JavascriptInterface
    fun speakVoice(text: String, pitch: Float, rate: Float): Boolean {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || !ttsReady.get()) return false
        val engine = tts ?: return false
        return runCatching {
            engine.setPitch(pitch.coerceIn(0.6f, 1.6f))
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
            engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
            true
        }.getOrDefault(false)
    }

    @JavascriptInterface
    fun stopVoice() {
        runCatching { tts?.stop() }
    }

    @JavascriptInterface
    fun vibrate(durationMs: Long) {
        val clamped = durationMs.coerceIn(5L, 250L)
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(clamped, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(clamped)
            }
        }
    }

    @JavascriptInterface
    fun saveData(key: String, value: String) {
        if (key.isBlank() || key.length > 128) return
        prefs.edit().putString(key, value).apply()
    }

    @JavascriptInterface
    fun loadData(key: String): String {
        if (key.isBlank() || key.length > 128) return ""
        return prefs.getString(key, "") ?: ""
    }

    @JavascriptInterface
    fun requestFullscreenLandscape() {
        onRequestFullscreen()
    }

    @JavascriptInterface
    fun openApkShare() {
        onOpenApkShare()
    }

    fun release() {
        ttsReady.set(false)
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    companion object {
        const val JS_OBJECT_NAME = "LosCityNative"
        private const val PREFS_NAME = "loscity_native_store"
        private const val UTTERANCE_ID = "loscity_voice_line"
    }
}

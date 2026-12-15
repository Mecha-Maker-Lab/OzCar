package com.ozcar.feature.car.stream

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * الإدخال الصوتي (C): التعرف على الكلام بلغة الواجهة ثم لصق النص في الحقل المركّز.
 * يُنشأ المعرّف ويُستخدم على الخيط الرئيسي كما تتطلب واجهة Android.
 * الميكروفون: مصدر الإدخال الافتراضي للنظام (Android Auto يوجّهه لميكروفون السيارة عند توفره).
 */
class VoiceInput(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val onText: (String) -> Unit,
) {
    enum class Start { STARTED, NO_PERMISSION, UNAVAILABLE }

    private var recognizer: SpeechRecognizer? = null

    fun start(): Start {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) return Start.NO_PERMISSION
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return Start.UNAVAILABLE
        scope.launch {
            val chosen = settings.settings.first().language
            // لغة التعرف: المختارة، أو لغة الهاتف إن كانت "حسب النظام"
            val arabic = chosen == AppLanguage.ARABIC || (chosen == AppLanguage.SYSTEM && java.util.Locale.getDefault().language == "ar")
            val language = if (arabic) "ar-SA" else "en-US"
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(listener)
                startListening(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language),
                )
            }
        }
        return Start.STARTED
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onText)
            release()
        }

        override fun onError(error: Int) = release()
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun release() {
        recognizer?.destroy()
        recognizer = null
    }
}

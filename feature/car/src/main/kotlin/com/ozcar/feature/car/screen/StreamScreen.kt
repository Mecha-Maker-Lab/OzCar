package com.ozcar.feature.car.screen

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.lifecycleScope
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.touch.NavKey
import com.ozcar.designsystem.R as DsR
import com.ozcar.feature.car.CarDependencies
import com.ozcar.feature.car.R
import com.ozcar.feature.car.stream.StreamController
import com.ozcar.feature.car.stream.StreamPhase
import com.ozcar.feature.car.stream.StreamState
import com.ozcar.feature.car.stream.VoiceInput
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * شاشة البث: قالب الملاحة يعطي سطحًا حرًا تعرض فيه الشاشة الافتراضية التطبيقَ المفتوح.
 * شريط التنقل: رجوع (يُحقن في التطبيق)، الرئيسية (شبكة المفضلة)، الأخيرة، والميكروفون إن كان الإدخال الصوتي مفعّلًا.
 * عند التجمد أو الانقطاع تظهر رسالة مع زر "إعادة التشغيل".
 */
class StreamScreen(carContext: CarContext, private val deps: CarDependencies, private val controller: StreamController) : Screen(carContext) {
    private var state = StreamState()
    private var voiceEnabled = false
    private val voice = VoiceInput(carContext, deps.settings, lifecycleScope) { text -> controller.pasteText(text) }

    init {
        lifecycleScope.launch {
            controller.state.combine(deps.settings.settings) { s, settings -> s to (InputMethod.VOICE in settings.inputMethods) }
                .collectLatest { (s, voiceOn) ->
                    val changed = s.phase != state.phase || voiceOn != voiceEnabled || s.error != state.error
                    state = s
                    voiceEnabled = voiceOn
                    if (changed) invalidate()
                }
        }
    }

    override fun onGetTemplate(): Template {
        val strip = ActionStrip.Builder()
        val needsRestart = state.phase in setOf(StreamPhase.APP_STOPPED, StreamPhase.STREAM_LOST, StreamPhase.ERROR)
        if (needsRestart) {
            strip.addAction(carContext.iconAction(DsR.drawable.ic_restart_alt, R.string.car_restart) { controller.restart() })
        } else {
            strip.addAction(carContext.iconAction(DsR.drawable.ic_arrow_back, R.string.car_back) { controller.nav(NavKey.BACK) })
        }
        strip.addAction(carContext.iconAction(DsR.drawable.ic_home, R.string.car_home) { screenManager.popToRoot() })
        strip.addAction(
            carContext.iconAction(DsR.drawable.ic_view_carousel, R.string.car_recents) {
                screenManager.push(RecentsScreen(carContext, deps, controller))
            },
        )
        if (voiceEnabled && !needsRestart) {
            strip.addAction(carContext.iconAction(DsR.drawable.ic_mic, R.string.car_voice) { startVoice() })
        }
        val builder = NavigationTemplate.Builder().setActionStrip(strip.build())
        message()?.let { builder.setNavigationInfo(MessageInfo.Builder(it).build()) }
        return builder.build()
    }

    /** نص الرسالة فوق السطح حسب المرحلة؛ null أثناء التشغيل الطبيعي. */
    private fun message(): String? = when (state.phase) {
        StreamPhase.STARTING -> carContext.getString(R.string.car_starting)
        StreamPhase.APP_STOPPED -> carContext.getString(R.string.car_app_stopped)
        StreamPhase.STREAM_LOST -> carContext.getString(R.string.car_stream_lost)
        StreamPhase.ERROR -> carContext.errorText(state.error)
        StreamPhase.IDLE, StreamPhase.RUNNING -> null
    }

    private fun startVoice() {
        when (voice.start()) {
            VoiceInput.Start.STARTED -> CarToast.makeText(carContext, R.string.car_listening, CarToast.LENGTH_SHORT).show()
            VoiceInput.Start.NO_PERMISSION -> CarToast.makeText(carContext, R.string.car_voice_permission, CarToast.LENGTH_LONG).show()
            VoiceInput.Start.UNAVAILABLE -> CarToast.makeText(carContext, R.string.car_voice_unavailable, CarToast.LENGTH_LONG).show()
        }
    }
}

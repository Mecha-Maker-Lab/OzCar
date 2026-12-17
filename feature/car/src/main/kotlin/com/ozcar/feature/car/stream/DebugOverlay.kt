package com.ozcar.feature.car.stream

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.designsystem.R as DsR
import com.ozcar.feature.car.R
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * طبقة التصحيح على شاشة السيارة: نافذة صغيرة فوق التطبيق المفتوح تعرض
 * معدل تحديث الشاشة الافتراضية الفعلي (FPS)، الدقة، ومعرّف الشاشة، بخط Plex Mono.
 * تظهر فقط عند تفعيلها من الإعدادات وأثناء البث.
 */
class DebugOverlay(
    private val context: Context,
    private val controller: StreamController,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null
    private var view: TextView? = null
    private var windowManager: WindowManager? = null
    private var shownOn: Int? = null
    private var frames = 0
    private var windowStart = 0L
    private var fps = 0f

    fun start() {
        job = scope.launch {
            controller.state.combine(settings.settings) { s, cfg -> Triple(cfg.debugOverlay, s.displayId, s) }
                .collectLatest { (enabled, displayId, s) ->
                    val spec = s.spec.takeIf { s.phase == StreamPhase.RUNNING }
                    if (enabled && displayId != null && spec != null) {
                        show(displayId)
                        update(displayId, spec.width, spec.height)
                    } else {
                        hide()
                    }
                }
        }
    }

    fun stop() {
        job?.cancel()
        hide()
    }

    private fun show(displayId: Int) {
        if (shownOn == displayId) return
        hide()
        if (!Settings.canDrawOverlays(context)) return
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(displayId) ?: return
        val displayContext = context.createDisplayContext(display)
        val wm = displayContext.getSystemService(WindowManager::class.java)
        val tv = TextView(displayContext).apply {
            typeface = ResourcesCompat.getFont(context, DsR.font.ibm_plex_mono_regular)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP)
            setTextColor(OVERLAY_TEXT)
            setBackgroundColor(OVERLAY_BACKGROUND)
            setPadding(PADDING, PADDING / 2, PADDING, PADDING / 2)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching { wm.addView(tv, params) }.onSuccess {
            view = tv
            windowManager = wm
            shownOn = displayId
            windowStart = System.nanoTime()
            frames = 0
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    /** نعدّ إطارات Choreographer للنافذة على هذه الشاشة: يساوي معدل تحديث الشاشة الافتراضية. */
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (view == null) return
            frames++
            val elapsed = frameTimeNanos - windowStart
            if (elapsed >= ONE_SECOND_NS) {
                fps = frames * ONE_SECOND_NS.toFloat() / elapsed
                frames = 0
                windowStart = frameTimeNanos
                controller.state.value.let { s -> s.spec?.let { update(s.displayId ?: return@let, it.width, it.height) } }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun update(displayId: Int, width: Int, height: Int) {
        // الأرقام لاتينية دائمًا: نمرر Locale.ROOT صراحة
        val fpsText = String.format(Locale.ROOT, "%.1f", fps)
        view?.text = String.format(Locale.ROOT, context.getString(R.string.car_debug_overlay_format), fpsText, width, height, displayId)
    }

    private fun hide() {
        view?.let { v -> runCatching { windowManager?.removeView(v) } }
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        view = null
        windowManager = null
        shownOn = null
    }

    private companion object {
        const val TEXT_SP = 12f
        const val PADDING = 16
        const val ONE_SECOND_NS = 1_000_000_000L
        const val OVERLAY_TEXT = 0xFFFFFDF7.toInt()
        const val OVERLAY_BACKGROUND = 0xCC16161A.toInt()
    }
}

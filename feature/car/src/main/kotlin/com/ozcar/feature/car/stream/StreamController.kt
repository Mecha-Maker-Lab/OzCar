package com.ozcar.feature.car.stream

import com.ozcar.core.domain.display.DisplaySpecCalculator
import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.SurfaceSpec
import com.ozcar.core.domain.policy.StreamHealth
import com.ozcar.core.domain.policy.StreamWatchdog
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SettingsRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.touch.NavKey
import com.ozcar.core.domain.touch.TouchCommand
import com.ozcar.core.domain.touch.TouchTranslator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** مرحلة البث على شاشة السيارة. */
enum class StreamPhase { IDLE, STARTING, RUNNING, APP_STOPPED, STREAM_LOST, ERROR }

/** حالة البث كما تعرضها شاشة السيارة (حالة واحدة غير قابلة للتعديل). */
data class StreamState(
    val phase: StreamPhase = StreamPhase.IDLE,
    val packageName: String? = null,
    val displayId: Int? = null,
    val spec: DisplaySpec? = null,
    val error: AppError? = null,
    val recents: List<String> = emptyList(),
)

/**
 * يدير دورة حياة البث لجلسة سيارة واحدة:
 * سطح السيارة → شاشة افتراضية آمنة (root) → تشغيل التطبيق عليها → ترجمة اللمس وحقنه → مراقبة الصحة،
 * وعند انقطاع Android Auto يعيد التطبيق إلى شاشة الهاتف الرئيسية.
 *
 * كل الأوامر تمر بقناة واحدة بالترتيب، فلا تصل حركة قبل ضغطتها. الكائن يعيش بعمر الجلسة.
 */
class StreamController(
    private val root: RootGateway,
    private val settings: SettingsRepository,
    private val calculator: DisplaySpecCalculator,
    private val scope: CoroutineScope,
    private val selfPackage: String,
    private val watchdogIntervalMs: Long = WATCHDOG_INTERVAL_MS,
) {
    private val _state = MutableStateFlow(StreamState())
    val state: StateFlow<StreamState> = _state.asStateFlow()

    private var surface: Any? = null
    private var surfaceSpec: SurfaceSpec? = null
    private var translator: TouchTranslator? = null
    private val commands = Channel<TouchCommand>(capacity = Channel.BUFFERED)
    private var dragEndJob: Job? = null
    private var watchdogJob: Job? = null
    private var startJob: Job? = null

    init {
        scope.launch {
            for (command in commands) {
                val id = _state.value.displayId ?: continue
                root.inject(id, command)
            }
        }
    }

    /** يصل سطح السيارة: نبدأ البث إن كان هناك تطبيق مطلوب. */
    fun onSurfaceAvailable(surface: Any, width: Int, height: Int, dpi: Int) {
        this.surface = surface
        surfaceSpec = SurfaceSpec(width, height, dpi)
        _state.value.packageName?.let { start(it) }
    }

    /** اختفى السطح (تبديل قالب أو انقطاع): نحرر الشاشة ونعرض رسالة "إعادة التشغيل". */
    fun onSurfaceDestroyed() {
        surface = null
        val wasActive = _state.value.phase == StreamPhase.RUNNING || _state.value.phase == StreamPhase.STARTING
        scope.launch {
            releaseDisplay(moveAppToPhone = false)
            if (wasActive) _state.update { it.copy(phase = StreamPhase.STREAM_LOST) }
        }
    }

    /** فتح تطبيق من الشبكة أو من "الأخيرة". */
    fun open(packageName: String) {
        _state.update { s -> s.copy(packageName = packageName, recents = (listOf(packageName) + s.recents).distinct().take(MAX_RECENTS)) }
        if (surface != null) start(packageName)
    }

    /** زر "إعادة التشغيل" بعد تجمد أو انقطاع. */
    fun restart() {
        val pkg = _state.value.packageName ?: return
        scope.launch {
            releaseDisplay(moveAppToPhone = false)
            if (surface != null) start(pkg) else _state.update { it.copy(phase = StreamPhase.STREAM_LOST) }
        }
    }

    private fun start(packageName: String) {
        val s = surface ?: return
        val surfaceSpec = surfaceSpec ?: return
        startJob?.cancel()
        startJob = scope.launch {
            _state.update { it.copy(phase = StreamPhase.STARTING, error = null) }
            val existing = _state.value.displayId
            val displayId = existing ?: createDisplay(s, surfaceSpec) ?: return@launch
            when (val r = root.launch(packageName, displayId)) {
                is Outcome.Failure -> fail(r.error)
                is Outcome.Success -> {
                    _state.update { it.copy(phase = StreamPhase.RUNNING) }
                    startWatchdog()
                }
            }
        }
    }

    private suspend fun createDisplay(surface: Any, surfaceSpec: SurfaceSpec): Int? {
        val ready = root.ensureRunning()
        if (ready is Outcome.Failure) return fail(ready.error)
        val spec = calculator.calculate(surfaceSpec)
        val imeLocal = InputMethod.CAR_KEYBOARD in settings.settings.first().inputMethods
        return when (val r = root.createDisplay(surface, spec, imeLocal)) {
            is Outcome.Failure -> fail(r.error)
            is Outcome.Success -> {
                translator = TouchTranslator(surfaceSpec.width, surfaceSpec.height, spec.width, spec.height)
                if (settings.settings.first().debugOverlay) root.grantOverlayPermission(selfPackage)
                _state.update { it.copy(displayId = r.value, spec = spec) }
                r.value
            }
        }
    }

    private fun fail(error: AppError): Nothing? {
        _state.update { it.copy(phase = StreamPhase.ERROR, error = error) }
        return null
    }

    /** يتحقق كل ثانيتين أن التطبيق ما زال يعمل وأن الشاشة والسطح موجودان. */
    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive) {
                delay(watchdogIntervalMs)
                val s = _state.value
                val pkg = s.packageName ?: break
                if (s.phase != StreamPhase.RUNNING) break
                val health = StreamWatchdog.evaluate(
                    surfaceAvailable = surface != null,
                    displayAlive = s.displayId != null,
                    processAlive = root.isProcessAlive(pkg),
                )
                when (health) {
                    StreamHealth.OK -> Unit
                    StreamHealth.APP_STOPPED -> _state.update { it.copy(phase = StreamPhase.APP_STOPPED) }
                    StreamHealth.STREAM_LOST -> _state.update { it.copy(phase = StreamPhase.STREAM_LOST) }
                }
            }
        }
    }

    // --- اللمس: ترجمة إيماءات السيارة إلى أوامر مرتبة ---

    fun onClick(x: Float, y: Float) = send(translator?.onClick(x, y))

    fun onScroll(distanceX: Float, distanceY: Float) {
        send(translator?.onScroll(distanceX, distanceY))
        dragEndJob?.cancel()
        dragEndJob = scope.launch {
            delay(TouchTranslator.DRAG_IDLE_TIMEOUT_MS)
            send(translator?.endDrag())
        }
    }

    fun onFling(velocityX: Float, velocityY: Float) {
        dragEndJob?.cancel()
        send(translator?.onFling(velocityX, velocityY))
    }

    fun onScale(focusX: Float, focusY: Float, factor: Float) = send(translator?.onScale(focusX, focusY, factor))

    fun nav(key: NavKey) = send(listOf(TouchCommand.Key(key)))

    private fun send(list: List<TouchCommand>?) {
        if (_state.value.phase != StreamPhase.RUNNING) return
        list?.forEach { commands.trySend(it) }
    }

    /** إدخال نص (صوت أو لوحة مفاتيح السيارة) في الحقل المركّز. */
    fun pasteText(text: String) {
        val id = _state.value.displayId ?: return
        if (text.isBlank()) return
        scope.launch { root.pasteText(id, text) }
    }

    /** انقطع Android Auto: نعيد التطبيق المفتوح إلى الهاتف ثم نحرر الشاشة. */
    suspend fun onDisconnect() {
        watchdogJob?.cancel()
        releaseDisplay(moveAppToPhone = true)
        _state.update { it.copy(phase = StreamPhase.IDLE) }
    }

    private suspend fun releaseDisplay(moveAppToPhone: Boolean) {
        watchdogJob?.cancel()
        val s = _state.value
        val id = s.displayId ?: return
        if (moveAppToPhone) s.packageName?.let { root.moveToPhone(it, id) }
        root.releaseDisplay(id)
        translator = null
        _state.update { it.copy(displayId = null) }
    }

    companion object {
        const val WATCHDOG_INTERVAL_MS = 2_000L
        const val MAX_RECENTS = 8
    }
}

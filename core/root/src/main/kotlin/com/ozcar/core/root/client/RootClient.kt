package com.ozcar.core.root.client

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import com.ozcar.core.domain.di.IoDispatcher
import com.ozcar.core.domain.di.MainDispatcher
import com.ozcar.core.domain.model.AccessMode
import com.ozcar.core.domain.model.DisplaySpec
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.touch.NavKey
import com.ozcar.core.domain.touch.TouchCommand
import com.ozcar.core.root.IOzRootService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * تنفيذ [RootGateway]: يشغّل العملية المميّزة (root أو Shizuku) عند الحاجة ويمرر الأوامر إليها عبر Binder.
 * كل استدعاء Binder يتم خارج الخيط الرئيسي، وكل استثناء يتحول إلى [AppError].
 */
@Singleton
class RootClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val su: SuLauncher,
    private val shizuku: ShizukuLauncher,
    @IoDispatcher private val io: CoroutineDispatcher,
    @MainDispatcher private val main: CoroutineDispatcher,
) : RootGateway {
    private val _state = MutableStateFlow(RootState.UNKNOWN)
    override val state: Flow<RootState> = _state.asStateFlow()
    private val _mode = MutableStateFlow<AccessMode?>(null)
    override val mode: Flow<AccessMode?> = _mode.asStateFlow()
    private val startLock = Mutex()

    override suspend fun ensureRunning(): Outcome<Unit> = withContext(io) {
        startLock.withLock {
            if (RootConnection.service.value?.asBinder()?.isBinderAlive == true) {
                _state.value = RootState.GRANTED
                return@withLock Outcome.Success(Unit)
            }
            _state.value = RootState.CHECKING
            RootConnection.clear()
            // root أولًا (يعرض التطبيقات المحمية)، ثم Shizuku كبديل بلا root
            val rootGrant = su.requestGrant()
            if (rootGrant == SuLauncher.Grant.GRANTED) {
                if (!su.startDaemon(context)) return@withLock fail(RootState.DENIED, AppError.RootDaemonLost)
                return@withLock awaitAttach(AccessMode.ROOT) { su.stop() }
            }
            when (shizuku.status()) {
                ShizukuLauncher.Status.NOT_RUNNING -> return@withLock if (rootGrant == SuLauncher.Grant.DENIED) {
                    fail(RootState.DENIED, AppError.RootDenied)
                } else {
                    fail(RootState.UNAVAILABLE, AppError.RootUnavailable)
                }

                ShizukuLauncher.Status.NEEDS_PERMISSION -> if (!withContext(main) { shizuku.requestPermission() }) {
                    return@withLock fail(RootState.DENIED, AppError.RootDenied)
                }

                ShizukuLauncher.Status.READY -> Unit
            }
            if (!shizuku.start(context)) return@withLock fail(RootState.DENIED, AppError.RootDaemonLost)
            awaitAttach(AccessMode.SHIZUKU) { shizuku.stop() }
        }
    }

    /** ينتظر وصول الـ Binder من العملية المميّزة، أو يوقفها عند انتهاء المهلة. */
    private suspend fun awaitAttach(mode: AccessMode, stop: () -> Unit): Outcome<Unit> {
        val attached = withTimeoutOrNull(ATTACH_TIMEOUT_MS) { RootConnection.service.filterNotNull().first() }
        return if (attached == null) {
            stop()
            fail(RootState.GRANTED, AppError.RootDaemonLost)
        } else {
            _mode.value = mode
            _state.value = RootState.GRANTED
            Outcome.Success(Unit)
        }
    }

    private fun fail(state: RootState, error: AppError): Outcome<Nothing> {
        _state.value = state
        _mode.value = null
        return Outcome.Failure(error)
    }

    /** ينفّذ استدعاءً على الخدمة، ويحوّل انقطاع العملية أو أي خطأ إلى نتيجة فاشلة. */
    private suspend fun <T> withService(onError: AppError = AppError.RootDaemonLost, block: (IOzRootService) -> T): Outcome<T> = withContext(io) {
        val service = RootConnection.service.value ?: return@withContext Outcome.Failure(AppError.RootDaemonLost)
        try {
            Outcome.Success(block(service))
        } catch (e: android.os.RemoteException) {
            RootConnection.clear()
            Outcome.Failure(onError)
        } catch (e: SecurityException) {
            Outcome.Failure(onError)
        }
    }

    override suspend fun createDisplay(surface: Any, spec: DisplaySpec, imeOnDisplay: Boolean): Outcome<Int> {
        val s = surface as? Surface ?: return Outcome.Failure(AppError.DisplayFailed)
        val result = withService(AppError.DisplayFailed) {
            it.createDisplay(s, DISPLAY_NAME, spec.width, spec.height, spec.dpi, spec.fps, imeOnDisplay)
        }
        return if (result is Outcome.Success && result.value < 0) Outcome.Failure(AppError.DisplayFailed) else result
    }

    override suspend fun releaseDisplay(displayId: Int): Outcome<Unit> = withService { it.releaseDisplay(displayId) }

    override suspend fun launch(packageName: String, displayId: Int): Outcome<Unit> {
        val component = context.packageManager.getLaunchIntentForPackage(packageName)?.component
            ?: return Outcome.Failure(AppError.AppNotInstalled(packageName))
        val ok = withService(AppError.LaunchFailed(packageName)) { it.launch(component.flattenToString(), displayId) }
        return when {
            ok is Outcome.Failure -> ok
            (ok as Outcome.Success).value -> Outcome.Success(Unit)
            else -> Outcome.Failure(AppError.LaunchFailed(packageName))
        }
    }

    override suspend fun inject(displayId: Int, command: TouchCommand): Outcome<Unit> = withService { s ->
        when (command) {
            is TouchCommand.Tap -> s.tap(displayId, command.x, command.y)
            is TouchCommand.Down -> s.touch(displayId, MotionEvent.ACTION_DOWN, command.x, command.y)
            is TouchCommand.Move -> s.touch(displayId, MotionEvent.ACTION_MOVE, command.x, command.y)
            is TouchCommand.Up -> s.touch(displayId, MotionEvent.ACTION_UP, command.x, command.y)
            is TouchCommand.Pinch -> s.pinch(displayId, command.centerX, command.centerY, command.startSpan, command.endSpan, command.durationMs)
            is TouchCommand.Key -> s.key(displayId, keyCode(command.key))
        }
    }

    override suspend fun moveToPhone(packageName: String, displayId: Int): Outcome<Unit> {
        val moved = withService { it.moveTaskToDisplay(packageName, MAIN_DISPLAY) }
        if (moved is Outcome.Success && moved.value) return Outcome.Success(Unit)
        // البديل: نشغّل التطبيق على الهاتف من جديد فيظهر في المقدمة
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Outcome.Failure(AppError.AppNotInstalled(packageName))
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Outcome.Success(Unit)
        }.getOrElse { Outcome.Failure(AppError.LaunchFailed(packageName)) }
    }

    override suspend fun isProcessAlive(packageName: String): Boolean = (withService { it.isProcessAlive(packageName) } as? Outcome.Success)?.value ?: false

    /** نضع النص في الحافظة ثم نحقن مفتاح اللصق في الحقل المركّز (يدعم العربية بخلاف أمر input text). */
    override suspend fun pasteText(displayId: Int, text: String): Outcome<Unit> {
        withContext(main) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("OzCar", text))
        }
        return withService { it.key(displayId, KeyEvent.KEYCODE_PASTE) }
    }

    override suspend fun enableAndroidAutoDeveloperSettings(): Outcome<Unit> {
        val r = withService { it.enableAndroidAutoDeveloperSettings() }
        return if (r is Outcome.Success && r.value) Outcome.Success(Unit) else Outcome.Failure(AppError.Unexpected("aa-dev-settings"))
    }

    override suspend fun exemptFromBatteryOptimization(packageName: String): Outcome<Unit> {
        val r = withService { it.exemptFromBatteryOptimization(packageName) }
        return if (r is Outcome.Success && r.value) Outcome.Success(Unit) else Outcome.Failure(AppError.Unexpected("battery"))
    }

    override suspend fun grantOverlayPermission(packageName: String): Outcome<Unit> {
        val r = withService { it.grantOverlayPermission(packageName) }
        return if (r is Outcome.Success && r.value) Outcome.Success(Unit) else Outcome.Failure(AppError.Unexpected("overlay"))
    }

    private companion object {
        const val ATTACH_TIMEOUT_MS = 10_000L
        const val MAIN_DISPLAY = 0
        const val DISPLAY_NAME = "OzCar"

        fun keyCode(key: NavKey) = when (key) {
            NavKey.BACK -> KeyEvent.KEYCODE_BACK
            NavKey.HOME -> KeyEvent.KEYCODE_HOME
            NavKey.RECENTS -> KeyEvent.KEYCODE_APP_SWITCH
            NavKey.ENTER -> KeyEvent.KEYCODE_ENTER
            NavKey.DEL -> KeyEvent.KEYCODE_DEL
        }
    }
}

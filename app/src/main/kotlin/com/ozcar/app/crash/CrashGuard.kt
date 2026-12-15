package com.ozcar.app.crash

import android.content.Context
import androidx.work.WorkManager
import com.ozcar.core.domain.di.ApplicationScope
import com.ozcar.core.domain.policy.SafeModePolicy
import com.ozcar.core.domain.repository.AppStateRepository
import com.ozcar.core.domain.repository.CrashLogRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * حارس الأعطال: يسجّل أي عطل محليًا (بيانات تقنية فقط) ثم يمرره لمعالج النظام/Crashlytics،
 * ويعدّ الأعطال المتتالية عند البدء. بعد عطلين متتاليين يدخل الوضع الآمن: لا إعلانات ولا مزامنة.
 */
@Singleton
class CrashGuard @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crashLog: CrashLogRepository,
    private val appState: AppStateRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _safeMode = MutableStateFlow<Boolean?>(null)

    /** null حتى نقرأ الحالة عند البدء. */
    val safeMode: StateFlow<Boolean?> = _safeMode

    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { crashLog.record(error) }
            previous?.uncaughtException(thread, error)
        }
    }

    // عند كل بدء: نقرأ عدد الأعطال السابقة، نزيد العداد، ثم نصفّره إن بقي التطبيق مستقرًا 10 ثوانٍ
    fun onAppStart() {
        scope.launch {
            val before = appState.state.first().consecutiveStartupCrashes
            val safe = SafeModePolicy.isSafeMode(before)
            _safeMode.value = safe
            if (safe) WorkManager.getInstance(context).cancelAllWork()
            appState.update { it.copy(consecutiveStartupCrashes = it.consecutiveStartupCrashes + 1, sessionCount = it.sessionCount + 1) }
            delay(STABLE_AFTER_MS)
            appState.update { it.copy(consecutiveStartupCrashes = 0) }
        }
    }

    private companion object {
        const val STABLE_AFTER_MS = 10_000L
    }
}

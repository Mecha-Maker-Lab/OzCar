package com.ozcar.core.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.result.AppError
import com.ozcar.core.domain.result.Outcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * جدولة المزامنة عبر WorkManager بشرط وجود شبكة: بعد كل تغيير (مؤجلة 15 ثانية ودمج التغييرات
 * المتتالية في عمل واحد) وعند فتح التطبيق. لا يوجد أي عمل خلفي آخر.
 */
@Singleton
class SyncScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    fun scheduleDebounced() = enqueue(DEBOUNCE_SEC)

    fun scheduleNow() = enqueue(0)

    private fun enqueue(delaySec: Long) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInitialDelay(delaySec, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SEC, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private companion object {
        const val WORK_NAME = "ozcar-sync"
        const val DEBOUNCE_SEC = 15L
        const val BACKOFF_SEC = 60L
    }
}

/** عامل المزامنة: يعيد المحاولة عند انقطاع الشبكة فقط؛ الأخطاء الأخرى تُعرض في الإعدادات. */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sync: SyncRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (val r = sync.syncNow()) {
        is Outcome.Success -> Result.success()
        is Outcome.Failure -> if (r.error == AppError.Offline) Result.retry() else Result.failure()
    }
}

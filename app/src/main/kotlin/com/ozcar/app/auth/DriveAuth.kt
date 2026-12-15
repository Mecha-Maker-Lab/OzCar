package com.ozcar.app.auth

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.ozcar.core.data.sync.AccessTokenProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * صلاحية Drive بأضيق نطاق ممكن (drive.appdata): مجلد مخفي خاص بالتطبيق فقط،
 * فلا نرى أي ملف آخر للمستخدم. الرمز لا يُخزَّن عندنا؛ Google Play Services تديره.
 */
@Singleton
class DriveAuth @Inject constructor(@ApplicationContext private val context: Context) : AccessTokenProvider {
    private val request = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DRIVE_APPDATA)))
        .build()

    /** نتيجة الطلب: رمز جاهز، أو نية يلزم عرضها للمستخدم للموافقة. */
    sealed interface Step {
        data class Token(val value: String) : Step
        data class NeedsConsent(val intent: PendingIntent) : Step
        data object Failed : Step
    }

    suspend fun authorize(): Step = runCatching {
        val result = Identity.getAuthorizationClient(context).authorize(request).await()
        val pending = result.pendingIntent
        when {
            result.hasResolution() && pending != null -> Step.NeedsConsent(pending)
            result.accessToken != null -> Step.Token(result.accessToken!!)
            else -> Step.Failed
        }
    }.getOrDefault(Step.Failed)

    fun tokenFromConsent(data: Intent?): String? = runCatching {
        val result: AuthorizationResult = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
        result.accessToken
    }.getOrNull()

    // للعمل في الخلفية: إن احتاج الأمر موافقة جديدة نعيد null فتظهر "إعادة الربط" في الإعدادات
    override suspend fun token(): String? = (authorize() as? Step.Token)?.value

    private companion object {
        const val DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    }
}

/** انتظار مهمة Play Services داخل coroutine. */
internal suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWith(Result.failure(it)) }
    addOnCanceledListener { cont.cancel() }
}
